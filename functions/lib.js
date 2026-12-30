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
  "HOME",
  "MEDICAMENTOS",
  "ADICIONAR_MEDICAMENTO",
  "EXAMES",
  "CALENDARIO",
  "PERFIL",
  "ALERTAS",
  "STOCK",
  "RECEITAS",
  "ESTATISTICAS",
  "HISTORICO",
  "SINAIS_VITAIS",
  "DOENCAS_CRONICAS",
  "RELATORIO",
  "PASSOS",
  "CARTAO_EMERGENCIA",
  "COFRE",
  "FOTOS",
  "FARMACIAS",
  "DIGITALIZAR",
  "MAIS"
];

const TIPOS_ACAO_ASSISTENTE = [
  "REGISTAR_SINAL_VITAL",
  "ADICIONAR_MEDICAMENTO",
  "REGISTAR_TOMA",
  "ADIAR_TOMA",
  "ADICIONAR_EXAME",
  "ATUALIZAR_STOCK",
  "ATUALIZAR_RECEITA",
  "MARCAR_ALERTAS_LIDOS",
  "DEFINIR_TEMA",
  "DEFINIR_ESCALA_TEXTO",
  "DEFINIR_OBJETIVO_PASSOS",
  "ATUALIZAR_DOENCAS_CRONICAS",
  "ABRIR_ECRA"
];

const DOENCAS_CRONICAS_VALIDAS = [
  "diabetes",
  "hipertensao",
  "insuficiencia_cardiaca",
  "asma",
  "dpoc",
  "doenca_renal",
  "obesidade"
];

const TIPOS_SINAL_VITAL = [
  "tensao_arterial",
  "glicemia",
  "peso",
  "temperatura",
  "frequencia_cardiaca",
  "saturacao",
  "debito_expiratorio"
];
const TEMAS_APP = ["SISTEMA", "CLARO", "ESCURO"];
const ESCALAS_TEXTO_APP = ["NORMAL", "GRANDE", "MUITO_GRANDE"];

const SCHEMA_ACAO_ASSISTENTE = {
  type: "object",
  properties: {
    tipo: {
      type: "string",
      enum: TIPOS_ACAO_ASSISTENTE
    },
    sinalTipo: {
      type: ["string", "null"],
      enum: [...TIPOS_SINAL_VITAL, null]
    },
    valorPrincipal: { type: ["number", "null"] },
    valorSecundario: { type: ["number", "null"] },
    pulso: { type: ["integer", "null"] },
    momento: { type: ["string", "null"] },
    nota: { type: ["string", "null"] },
    nome: { type: ["string", "null"] },
    principioAtivo: { type: ["string", "null"] },
    dosagem: { type: ["string", "null"] },
    horarios: {
      type: ["array", "null"],
      items: { type: "string" }
    },
    diasSemana: {
      type: ["array", "null"],
      items: { type: "integer" }
    },
    intervaloDias: { type: ["integer", "null"] },
    duracaoDias: { type: ["integer", "null"] },
    sos: { type: ["boolean", "null"] },
    medicamentoNome: { type: ["string", "null"] },
    realizada: { type: ["boolean", "null"] },
    minutos: { type: ["integer", "null"] },
    data: { type: ["string", "null"] },
    hora: { type: ["string", "null"] },
    local: { type: ["string", "null"] },
    preparacao: { type: ["string", "null"] },
    quantidade: { type: ["integer", "null"] },
    limite: { type: ["integer", "null"] },
    validade: { type: ["string", "null"] },
    tema: {
      type: ["string", "null"],
      enum: [...TEMAS_APP, null]
    },
    escalaTexto: {
      type: ["string", "null"],
      enum: [...ESCALAS_TEXTO_APP, null]
    },
    objetivoPassos: { type: ["integer", "null"] },
    doencasAdicionar: {
      type: ["array", "null"],
      items: { type: "string", enum: DOENCAS_CRONICAS_VALIDAS }
    },
    doencasRemover: {
      type: ["array", "null"],
      items: { type: "string", enum: DOENCAS_CRONICAS_VALIDAS }
    },
    ecra: {
      type: ["string", "null"],
      enum: [...ATALHOS_ASSISTENTE, null]
    }
  },
  required: ["tipo"],
  additionalProperties: false
};

const SCHEMA_RESPOSTA_ASSISTENTE = {
  type: "object",
  properties: {
    resposta: {
      type: "string",
      description: "Resposta clara e natural em português europeu simples, sem markdown com asteriscos."
    },
    atalho: {
      type: ["string", "null"],
      enum: [...ATALHOS_ASSISTENTE, null],
      description: "Secção da aplicação mais relevante para o utente abrir, ou null."
    },
    acoes: {
      type: "array",
      description: "Lista de ações concretas a executar na app (vazia quando o utilizador apenas faz uma pergunta).",
      items: SCHEMA_ACAO_ASSISTENTE
    }
  },
  required: ["resposta", "atalho", "acoes"],
  additionalProperties: false
};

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
  const match = /^(\d{1,2}):(\d{2})$/.exec(limpo);
  if (!match) return null;
  const hora = Number(match[1]);
  const minuto = Number(match[2]);
  if (hora < 0 || hora > 23 || minuto < 0 || minuto > 59) return null;
  return `${String(hora).padStart(2, "0")}:${String(minuto).padStart(2, "0")}`;
}

function validarPedidoAssistente(data) {
  const pergunta = typeof data?.pergunta === "string" ? data.pergunta.trim() : "";
  if (pergunta.length < 1 || pergunta.length > 500) {
    return { erro: "A pergunta deve ter entre 1 e 500 caracteres." };
  }

  const contexto = typeof data?.contexto === "string" ? data.contexto.trim().slice(0, 6000) : "";
  const rawPrev = typeof data?.previousInteractionId === "string" ? data.previousInteractionId.trim() : "";
  const previousInteractionId =
    rawPrev && rawPrev.length <= 200 && /^[A-Za-z0-9_.:/-]+$/.test(rawPrev) ? rawPrev : null;

  const historicoBruto = Array.isArray(data?.historico) ? data.historico : [];
  const historico = historicoBruto
    .slice(-10)
    .filter(item => item && typeof item === "object" && typeof item.texto === "string" && item.texto.trim())
    .map(item => ({
      autor: item.autor === "utilizador" ? "utilizador" : "assistente",
      texto: item.texto.trim().slice(0, 450)
    }));

  return { pergunta, contexto, previousInteractionId, historico };
}

function sanitizarAcaoAssistente(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return null;
  const tipo = typeof raw.tipo === "string" ? raw.tipo.trim().toUpperCase() : "";
  if (!TIPOS_ACAO_ASSISTENTE.includes(tipo)) return null;

  const texto = (valor, max = 160) =>
    typeof valor === "string" && valor.trim() ? valor.trim().slice(0, max) : null;
  const numero = valor => (typeof valor === "number" && Number.isFinite(valor) ? valor : null);
  const inteiro = valor => (Number.isInteger(valor) ? valor : null);

  switch (tipo) {
    case "REGISTAR_SINAL_VITAL": {
      const sinalTipo = typeof raw.sinalTipo === "string" ? raw.sinalTipo.trim().toLowerCase() : "";
      const valorPrincipal = numero(raw.valorPrincipal);
      if (!TIPOS_SINAL_VITAL.includes(sinalTipo) || valorPrincipal === null) return null;
      const valorSecundario = sinalTipo === "tensao_arterial" ? numero(raw.valorSecundario) : null;
      if (sinalTipo === "tensao_arterial" && valorSecundario === null) return null;
      const pulso = sinalTipo === "tensao_arterial" ? inteiro(raw.pulso) : null;
      const momento = sinalTipo === "glicemia" ? texto(raw.momento, 40) : null;
      return {
        tipo,
        sinalTipo,
        valorPrincipal,
        valorSecundario,
        pulso,
        momento,
        nota: texto(raw.nota, 200)
      };
    }
    case "ADICIONAR_MEDICAMENTO": {
      const nome = texto(raw.nome, 160);
      if (!nome) return null;
      const sos = raw.sos === true;
      const horariosBrutos = Array.isArray(raw.horarios) ? raw.horarios : [];
      const horarios = [...new Set(horariosBrutos.map(normalizarHoraHhMm).filter(Boolean))].slice(0, 8);
      if (!sos && (!horarios.length || horariosBrutos.length > 8 ||
          horariosBrutos.some(h => !normalizarHoraHhMm(h)))) return null;
      const diasBrutos = Array.isArray(raw.diasSemana) ? raw.diasSemana : [];
      const diasSemana = [...new Set(diasBrutos.filter(d => Number.isInteger(d) && d >= 1 && d <= 7))].sort((a, b) => a - b);
      const intervaloDias =
        Number.isInteger(raw.intervaloDias) && raw.intervaloDias >= 2 && raw.intervaloDias <= 90
          ? raw.intervaloDias
          : 1;
      if (!sos && ((diasSemana.length && intervaloDias > 1) ||
          diasBrutos.some(d => !Number.isInteger(d) || d < 1 || d > 7) ||
          (raw.intervaloDias != null && raw.intervaloDias !== intervaloDias) ||
          (raw.duracaoDias != null && (!Number.isInteger(raw.duracaoDias) || raw.duracaoDias < 1 || raw.duracaoDias > 365)))) return null;
      const duracaoDias =
        Number.isInteger(raw.duracaoDias) && raw.duracaoDias >= 1 && raw.duracaoDias <= 365
          ? raw.duracaoDias
          : null;
      return {
        tipo,
        nome,
        principioAtivo: texto(raw.principioAtivo, 160) || "",
        dosagem: texto(raw.dosagem, 120) || "",
        horarios: sos ? [] : horarios,
        diasSemana,
        intervaloDias,
        duracaoDias,
        sos
      };
    }
    case "REGISTAR_TOMA": {
      if (typeof raw.realizada !== "boolean") return null;
      return {
        tipo,
        medicamentoNome: texto(raw.medicamentoNome, 160),
        realizada: raw.realizada
      };
    }
    case "ADIAR_TOMA": {
      const minutosValidos = [5, 10, 15, 30, 60];
      const minutos = inteiro(raw.minutos);
      const hora = normalizarHoraHhMm(raw.hora);
      if ((minutos === null || !minutosValidos.includes(minutos)) && !hora) return null;
      return {
        tipo,
        medicamentoNome: texto(raw.medicamentoNome, 160),
        minutos: minutos !== null && minutosValidos.includes(minutos) ? minutos : null,
        hora
      };
    }
    case "ADICIONAR_EXAME": {
      const nome = texto(raw.nome, 160);
      const data = normalizarDataDdMmYyyy(raw.data);
      const hora = normalizarHoraHhMm(raw.hora);
      if (!nome || !data || !hora) return null;
      return {
        tipo,
        nome,
        data,
        hora,
        local: texto(raw.local, 160) || "",
        preparacao: texto(raw.preparacao, 1000) || ""
      };
    }
    case "ATUALIZAR_STOCK": {
      const medicamentoNome = texto(raw.medicamentoNome, 160);
      const quantidade = inteiro(raw.quantidade);
      if (!medicamentoNome || quantidade === null || quantidade < 0 || quantidade > 10000) return null;
      const limite = inteiro(raw.limite);
      return {
        tipo,
        medicamentoNome,
        quantidade,
        limite: limite !== null && limite >= 0 && limite <= 1000 ? limite : null
      };
    }
    case "ATUALIZAR_RECEITA": {
      const medicamentoNome = texto(raw.medicamentoNome, 160);
      const validade = normalizarDataDdMmYyyy(raw.validade);
      if (!medicamentoNome || !validade) return null;
      return { tipo, medicamentoNome, validade };
    }
    case "MARCAR_ALERTAS_LIDOS":
      return { tipo };
    case "DEFINIR_TEMA": {
      const tema = typeof raw.tema === "string" ? raw.tema.trim().toUpperCase() : "";
      if (!TEMAS_APP.includes(tema)) return null;
      return { tipo, tema };
    }
    case "DEFINIR_ESCALA_TEXTO": {
      const escalaTexto = typeof raw.escalaTexto === "string" ? raw.escalaTexto.trim().toUpperCase() : "";
      if (!ESCALAS_TEXTO_APP.includes(escalaTexto)) return null;
      return { tipo, escalaTexto };
    }
    case "DEFINIR_OBJETIVO_PASSOS": {
      const objetivoPassos = inteiro(raw.objetivoPassos);
      if (objetivoPassos === null || objetivoPassos < 100 || objetivoPassos > 100000) return null;
      return { tipo, objetivoPassos };
    }
    case "ATUALIZAR_DOENCAS_CRONICAS": {
      const normalizarLista = valor => {
        if (valor == null) return [];
        if (!Array.isArray(valor)) return null;
        const limpos = valor.map(v => (typeof v === "string" ? v.trim().toLowerCase() : ""));
        if (limpos.some(id => !DOENCAS_CRONICAS_VALIDAS.includes(id))) return null;
        return [...new Set(limpos)];
      };
      const doencasAdicionar = normalizarLista(raw.doencasAdicionar);
      const doencasRemover = normalizarLista(raw.doencasRemover);
      if (doencasAdicionar === null || doencasRemover === null) return null;
      if (doencasAdicionar.length === 0 && doencasRemover.length === 0) return null;
      return { tipo, doencasAdicionar, doencasRemover };
    }
    case "ABRIR_ECRA": {
      const ecra = typeof raw.ecra === "string" ? raw.ecra.trim().toUpperCase() : "";
      if (!ATALHOS_ASSISTENTE.includes(ecra)) return null;
      return { tipo, ecra };
    }
    default:
      return null;
  }
}

function extrairRespostaAssistente(rawText) {
  if (typeof rawText !== "string") return null;
  let limpo = rawText.trim();
  if (!limpo) return null;

  const fenceMatch = /^```(?:json)?\s*\r?\n?([\s\S]*?)\r?\n?```$/i.exec(limpo);
  if (fenceMatch) {
    limpo = fenceMatch[1].trim();
  }

  try {
    const parsed = JSON.parse(limpo);
    if (parsed && typeof parsed.resposta === "string" && parsed.resposta.trim()) {
      const atalho =
        typeof parsed.atalho === "string" && ATALHOS_ASSISTENTE.includes(parsed.atalho.trim().toUpperCase())
          ? parsed.atalho.trim().toUpperCase()
          : null;
      const acoes = Array.isArray(parsed.acoes)
        ? parsed.acoes.slice(0, 5).map(sanitizarAcaoAssistente).filter(Boolean)
        : [];
      return { resposta: parsed.resposta.trim(), atalho, acoes };
    }
  } catch {
    // Caso o modelo devolva texto simples, usa-o diretamente sem atalho nem ações.
  }

  return { resposta: limpo, atalho: null, acoes: [] };
}

function statusDeErroGemini(erro) {
  const status = Number(erro?.status ?? erro?.statusCode ?? erro?.cause?.status);
  return Number.isFinite(status) ? status : null;
}

function erroQuotaZeroFreeTier(erro) {
  const status = statusDeErroGemini(erro);
  const msg = String(erro?.message || "").toLowerCase();
  return status === 429 && (msg.includes("limit: 0") || msg.includes("limit:0"));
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
                .map(h => (typeof h === "string" && /^([01]\d|2[0-3]):[0-5]\d$/.test(h.trim()) ? h.trim() : null))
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
          hora: typeof item.hora === "string" && /^([01]\d|2[0-3]):[0-5]\d$/.test(item.hora.trim()) ? item.hora.trim() : null,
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

function validarPedidoSugestaoExame(data) {
  const nomeExame = typeof data?.nomeExame === "string" ? data.nomeExame.trim().slice(0, 160) : "";
  if (nomeExame.length < 3) {
    return { erro: "Indique o nome do exame (pelo menos 3 caracteres)." };
  }
  return { nomeExame };
}

function normalizarSugestaoPreparacao(rawText) {
  if (typeof rawText !== "string") return null;
  let limpo = rawText.trim();
  if (!limpo) return null;

  const fenceMatch = /^```(?:\w+)?\s*\r?\n?([\s\S]*?)\r?\n?```$/i.exec(limpo);
  if (fenceMatch) {
    limpo = fenceMatch[1].trim();
  }

  const linhas = limpo
    .replace(/\r\n/g, "\n")
    .split("\n")
    .map(l => l.trim().replace(/\*\*|__/g, ""))
    .filter(Boolean);

  if (linhas.length === 0) return null;

  const pontosBrutos = linhas.filter(l => /^(?:[•\-*–—]|\d+[.)])\s*/.test(l));
  const escolhidas = (pontosBrutos.length > 0 ? pontosBrutos : linhas)
    .slice(0, 8)
    .map(l => {
      const semMarcador = l.replace(/^(?:[•\-*–—]|\d+[.)])\s*/, "").trim();
      return semMarcador ? `• ${semMarcador}` : null;
    })
    .filter(Boolean);

  if (escolhidas.length === 0) return null;
  const resultado = escolhidas.join("\n").slice(0, 1500).trim();
  return resultado || null;
}

module.exports = {
  normalizarGtin,
  registoDeProduto,
  criarCacheTtl,
  ATALHOS_ASSISTENTE,
  TIPOS_ACAO_ASSISTENTE,
  SCHEMA_RESPOSTA_ASSISTENTE,
  validarPedidoAssistente,
  sanitizarAcaoAssistente,
  extrairRespostaAssistente,
  statusDeErroGemini,
  erroQuotaZeroFreeTier,
  MIME_DOCUMENTO_PERMITIDOS,
  MAX_BYTES_DOCUMENTO,
  TIPOS_DOCUMENTO_MEDICO,
  SCHEMA_DOCUMENTO_MEDICO,
  validarPedidoDocumento,
  extrairDocumentoMedico,
  validarPedidoSugestaoExame,
  normalizarSugestaoPreparacao
};
