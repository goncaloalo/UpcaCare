function normalizarGtin(codigo) {
  if (typeof codigo !== "string" || !/^\d{8}$|^\d{12,14}$/.test(codigo)) return null;

  const digitos = codigo.split("").map(Number);
  const controlo = digitos.pop();
  const soma = digitos.reverse().reduce((total, digito, indice) => {
    return total + digito * (indice % 2 === 0 ? 3 : 1);
  }, 0);

  if ((10 - soma % 10) % 10 !== controlo) return null;
  return codigo.padStart(14, "0");
}

function registoDeProduto(produto, gtin) {
  // O NMAN português da fonte INFOMED identifica uma apresentação pelo CNP.
  const registo = /^pt_hum_([0-9]{7})$/.exec(produto.nman_code || "");
  if (!registo) return null;

  const codigos = [produto.ean_code, produto.barcode]
    .flatMap(valor => String(valor || "").match(/\b\d{8,14}\b/g) || []);
  if (!codigos.some(codigo => normalizarGtin(codigo) === gtin)) return null;

  return registo[1];
}

function criarCacheTtl(maxEntradas = 500, ttlMs = 24 * 60 * 60 * 1000) {
  const mapa = new Map();
  return {
    ler(chave, agora = Date.now()) {
      const entrada = mapa.get(chave);
      if (!entrada) return undefined;
      if (agora > entrada.expiraEm) {
        mapa.delete(chave);
        return undefined;
      }
      return entrada.valor;
    },
    guardar(chave, valor, agora = Date.now()) {
      if (mapa.size >= maxEntradas) {
        const maisAntiga = mapa.keys().next().value;
        if (maisAntiga !== undefined) mapa.delete(maisAntiga);
      }
      mapa.set(chave, { valor, expiraEm: agora + ttlMs });
    },
    get tamanho() {
      return mapa.size;
    }
  };
}

const ATALHOS_ASSISTENTE = [
  "MEDICAMENTOS",
  "EXAMES",
  "CALENDARIO",
  "ALERTAS",
  "STOCK",
  "RECEITAS",
  "ESTATISTICAS"
];

const SCHEMA_RESPOSTA_ASSISTENTE = {
  type: "object",
  properties: {
    resposta: {
      type: "string",
      description: "Resposta clara e curta em português europeu simples, sem markdown com asteriscos."
    },
    atalho: {
      type: ["string", "null"],
      enum: [...ATALHOS_ASSISTENTE, null],
      description: "Secção da aplicação mais relevante para o utente abrir, ou null."
    }
  },
  required: ["resposta", "atalho"],
  additionalProperties: false
};

function validarPedidoAssistente(data) {
  const pergunta = typeof data?.pergunta === "string" ? data.pergunta.trim() : "";
  if (pergunta.length < 2 || pergunta.length > 400) {
    return { erro: "A pergunta deve ter entre 2 e 400 caracteres." };
  }

  const contexto = typeof data?.contexto === "string" ? data.contexto.trim().slice(0, 6000) : "";
  const rawPrev = typeof data?.previousInteractionId === "string" ? data.previousInteractionId.trim() : "";
  const previousInteractionId =
    rawPrev && rawPrev.length <= 200 && /^[A-Za-z0-9_.:/-]+$/.test(rawPrev) ? rawPrev : null;

  return { pergunta, contexto, previousInteractionId };
}

function extrairRespostaAssistente(rawText) {
  if (typeof rawText !== "string") return null;
  const limpo = rawText.trim();
  if (!limpo) return null;

  try {
    const parsed = JSON.parse(limpo);
    if (parsed && typeof parsed.resposta === "string" && parsed.resposta.trim()) {
      const atalho =
        typeof parsed.atalho === "string" && ATALHOS_ASSISTENTE.includes(parsed.atalho)
          ? parsed.atalho
          : null;
      return { resposta: parsed.resposta.trim(), atalho };
    }
  } catch {
    // Caso o modelo devolva texto simples, usa-o diretamente sem atalho.
  }

  return { resposta: limpo, atalho: null };
}

function statusDeErroGemini(erro) {
  const status = Number(erro?.status ?? erro?.statusCode ?? erro?.cause?.status);
  return Number.isFinite(status) ? status : null;
}

const MIME_DOCUMENTO_PERMITIDOS = [
  "image/jpeg",
  "image/png",
  "image/webp",
  "application/pdf"
];

const MAX_BYTES_DOCUMENTO = 6 * 1024 * 1024; // 6 MiB (6_291_456 bytes)

const TIPOS_DOCUMENTO_MEDICO = [
  "RECEITA_MEDICA",
  "CONVOCATORIA_EXAME",
  "MISTO",
  "DESCONHECIDO"
];

const SCHEMA_DOCUMENTO_MEDICO = {
  type: "object",
  properties: {
    tipoDocumento: {
      type: "string",
      enum: TIPOS_DOCUMENTO_MEDICO,
      description: "Classificação do documento médico analisado."
    },
    validadeReceita: {
      type: ["string", "null"],
      description: "Data de validade da receita no formato dd/MM/yyyy, ou null se não existir."
    },
    medicamentos: {
      type: "array",
      description: "Lista de medicamentos prescritos encontrados no documento.",
      items: {
        type: "object",
        properties: {
          nome: { type: "string" },
          principioAtivo: { type: "string" },
          dosagem: { type: "string" },
          frequencia: { type: "string" },
          horariosSugeridos: {
            type: "array",
            items: { type: "string" }
          },
          duracaoDias: { type: ["integer", "null"] }
        },
        required: [
          "nome",
          "principioAtivo",
          "dosagem",
          "frequencia",
          "horariosSugeridos",
          "duracaoDias"
        ],
        additionalProperties: false
      }
    },
    exames: {
      type: "array",
      description: "Lista de exames ou consultas de diagnóstico encontrados no documento.",
      items: {
        type: "object",
        properties: {
          nome: { type: "string" },
          data: { type: ["string", "null"] },
          hora: { type: ["string", "null"] },
          local: { type: "string" },
          preparacao: { type: "string" },
          preparacaoSimplificada: { type: "string" }
        },
        required: [
          "nome",
          "data",
          "hora",
          "local",
          "preparacao",
          "preparacaoSimplificada"
        ],
        additionalProperties: false
      }
    }
  },
  required: ["tipoDocumento", "validadeReceita", "medicamentos", "exames"],
  additionalProperties: false
};

function validarPedidoDocumento(data) {
  const mimeType = typeof data?.mimeType === "string" ? data.mimeType.trim().toLowerCase() : "";
  if (!MIME_DOCUMENTO_PERMITIDOS.includes(mimeType)) {
    return {
      erro: "Formato de documento não suportado. Utilize JPEG, PNG, WEBP ou PDF."
    };
  }

  if (typeof data?.dadosBase64 !== "string") {
    return { erro: "Conteúdo do documento em falta ou inválido." };
  }

  const semPrefixo = data.dadosBase64.trim().replace(/^data:[^;,]+;base64,/i, "");
  const semEspacos = semPrefixo.replace(/\s+/g, "");
  if (!semEspacos || semEspacos.length % 4 !== 0 || !/^[A-Za-z0-9+/]+={0,2}$/.test(semEspacos)) {
    return { erro: "Conteúdo do documento inválido." };
  }

  const buffer = Buffer.from(semEspacos, "base64");
  if (buffer.length < 1 || buffer.length > MAX_BYTES_DOCUMENTO) {
    return { erro: "O documento deve ter entre 1 byte e 6 MB." };
  }

  return {
    base64: buffer.toString("base64"),
    mimeType
  };
}

function normalizarDataDdMmYyyy(valor) {
  if (typeof valor !== "string") return null;
  const limpo = valor.trim();
  const match = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(limpo);
  if (!match) return null;

  const dia = Number(match[1]);
  const mes = Number(match[2]);
  const ano = Number(match[3]);
  if (ano < 1900 || ano > 2100 || mes < 1 || mes > 12 || dia < 1 || dia > 31) {
    return null;
  }

  const dataUtc = new Date(Date.UTC(ano, mes - 1, dia));
  if (
    dataUtc.getUTCFullYear() !== ano ||
    dataUtc.getUTCMonth() !== mes - 1 ||
    dataUtc.getUTCDate() !== dia
  ) {
    return null;
  }

  return limpo;
}

function normalizarHoraHhMm(valor) {
  if (typeof valor !== "string") return null;
  const limpo = valor.trim();
  return /^([01]\d|2[0-3]):[0-5]\d$/.test(limpo) ? limpo : null;
}

function extrairDocumentoMedico(rawText) {
  if (typeof rawText !== "string") return null;
  let limpo = rawText.trim();
  if (!limpo) return null;

  const fenceMatch = /^```(?:json)?\s*\r?\n?([\s\S]*?)\r?\n?```$/i.exec(limpo);
  if (fenceMatch) {
    limpo = fenceMatch[1].trim();
  }

  let parsed;
  try {
    parsed = JSON.parse(limpo);
  } catch {
    return null;
  }

  if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
    return null;
  }

  const tipoDocumento =
    typeof parsed.tipoDocumento === "string" &&
    TIPOS_DOCUMENTO_MEDICO.includes(parsed.tipoDocumento.trim())
      ? parsed.tipoDocumento.trim()
      : "DESCONHECIDO";

  const validadeReceita = normalizarDataDdMmYyyy(parsed.validadeReceita);

  const medicamentos = Array.isArray(parsed.medicamentos)
    ? parsed.medicamentos
        .slice(0, 20)
        .filter(item => item && typeof item === "object" && typeof item.nome === "string" && item.nome.trim().length > 0)
        .map(item => {
          const horariosBrutos = Array.isArray(item.horariosSugeridos) ? item.horariosSugeridos : [];
          const horariosSugeridos = [
            ...new Set(
              horariosBrutos
                .map(normalizarHoraHhMm)
                .filter(Boolean)
            )
          ].slice(0, 10);

          const duracaoDias =
            Number.isInteger(item.duracaoDias) &&
            item.duracaoDias >= 1 &&
            item.duracaoDias <= 365
              ? item.duracaoDias
              : null;

          return {
            nome: item.nome.trim().slice(0, 160),
            principioAtivo: typeof item.principioAtivo === "string" ? item.principioAtivo.trim().slice(0, 160) : "",
            dosagem: typeof item.dosagem === "string" ? item.dosagem.trim().slice(0, 80) : "",
            frequencia: typeof item.frequencia === "string" ? item.frequencia.trim().slice(0, 120) : "",
            horariosSugeridos,
            duracaoDias
          };
        })
    : [];

  const exames = Array.isArray(parsed.exames)
    ? parsed.exames
        .slice(0, 20)
        .filter(item => item && typeof item === "object" && typeof item.nome === "string" && item.nome.trim().length > 0)
        .map(item => ({
          nome: item.nome.trim().slice(0, 160),
          data: normalizarDataDdMmYyyy(item.data),
          hora: normalizarHoraHhMm(item.hora),
          local: typeof item.local === "string" ? item.local.trim().slice(0, 160) : "",
          preparacao: typeof item.preparacao === "string" ? item.preparacao.trim().slice(0, 2000) : "",
          preparacaoSimplificada:
            typeof item.preparacaoSimplificada === "string"
              ? item.preparacaoSimplificada.trim().slice(0, 1500)
              : ""
        }))
    : [];

  return {
    tipoDocumento,
    validadeReceita,
    medicamentos,
    exames
  };
}

module.exports = {
  normalizarGtin,
  registoDeProduto,
  criarCacheTtl,
  ATALHOS_ASSISTENTE,
  SCHEMA_RESPOSTA_ASSISTENTE,
  validarPedidoAssistente,
  extrairRespostaAssistente,
  statusDeErroGemini,
  MIME_DOCUMENTO_PERMITIDOS,
  MAX_BYTES_DOCUMENTO,
  TIPOS_DOCUMENTO_MEDICO,
  SCHEMA_DOCUMENTO_MEDICO,
  validarPedidoDocumento,
  extrairDocumentoMedico
};
