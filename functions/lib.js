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

module.exports = {
  normalizarGtin,
  registoDeProduto,
  criarCacheTtl,
  ATALHOS_ASSISTENTE,
  SCHEMA_RESPOSTA_ASSISTENTE,
  validarPedidoAssistente,
  extrairRespostaAssistente,
  statusDeErroGemini
};
