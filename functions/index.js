const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { GoogleGenAI } = require("@google/genai");
const {
  normalizarGtin,
  registoDeProduto,
  criarCacheTtl,
  SCHEMA_RESPOSTA_ASSISTENTE,
  validarPedidoAssistente,
  extrairRespostaAssistente,
  statusDeErroGemini,
  SCHEMA_DOCUMENTO_MEDICO,
  validarPedidoDocumento,
  extrairDocumentoMedico
} = require("./lib");

const apiKey = defineSecret("MYHEALTHBOX_API_KEY");
const geminiApiKey = defineSecret("GEMINI_API_KEY");
const MODELOS_GEMINI = [
  { model: "gemini-4-neon", thinkingLevel: "low", timeoutMs: 12_000 },
  { model: "gemini-4-hydrogen", thinkingLevel: "low", timeoutMs: 12_000 },
  { model: "gemini-3.5-flash-lite", thinkingLevel: "minimal", timeoutMs: 10_000 }
];

function criarClienteGemini() {
  return new GoogleGenAI({ apiKey: geminiApiKey.value().trim() });
}

function deveTentarProximoModelo(erro) {
  const status = statusDeErroGemini(erro);
  if (status === 429 || status === 500 || status === 502 || status === 503 || status === 504) {
    return true;
  }
  const nome = String(erro?.name || "");
  const msg = String(erro?.message || "").toLowerCase();
  return nome.includes("Timeout") || msg.includes("timed out") || msg.includes("high demand");
}

async function criarInteracaoComFallback(client, baseParams, etiqueta, timeoutMsOverride = null) {
  let ultimoErro;
  for (let i = 0; i < MODELOS_GEMINI.length; i++) {
    const cfg = MODELOS_GEMINI[i];
    try {
      return await client.interactions.create(
        {
          ...baseParams,
          model: cfg.model,
          automatic_continuation: false,
          generation_config: {
            ...(baseParams.generation_config || {}),
            thinking_level: cfg.thinkingLevel
          }
        },
        {
          timeout_ms: timeoutMsOverride ?? cfg.timeoutMs,
          retries: { strategy: "none" }
        }
      );
    } catch (erro) {
      ultimoErro = erro;
      const status = statusDeErroGemini(erro);
      console.error(`${etiqueta} [${cfg.model}] error:`, status, erro?.message || erro);
      if (i < MODELOS_GEMINI.length - 1 && deveTentarProximoModelo(erro)) {
        continue;
      }
      throw erro;
    }
  }
  throw ultimoErro;
}

// Cache limitada em memória para evitar chamadas repetidas em instâncias quentes.
const cacheRegistos = criarCacheTtl(500, 24 * 60 * 60 * 1000);
const lerCache = chave => cacheRegistos.ler(chave);
const guardarCache = (chave, valor) => cacheRegistos.guardar(chave, valor);

async function procurar(codigo, campo) {
  const url = new URL("https://api.myhealthbox.eu/fulltext");
  url.searchParams.set("q", codigo);
  url.searchParams.set("c", "pt");
  url.searchParams.set("l", "pt");
  url.searchParams.set("limit", "100");
  if (campo) url.searchParams.set("f", campo);

  let resposta;
  try {
    resposta = await fetch(url, {
      headers: {
        Authorization: "Bearer " + apiKey.value(),
        Accept: "application/json",
        "User-Agent": "UpcaCare"
      },
      redirect: "error",
      signal: AbortSignal.timeout(6000)
    });
  } catch {
    throw new HttpsError("unavailable", "Não foi possível contactar a myHealthbox.");
  }

  if ([402, 429].includes(resposta.status)) {
    throw new HttpsError("resource-exhausted", "Limite de consultas atingido.");
  }
  if (!resposta.ok) {
    throw new HttpsError("unavailable", "A pesquisa da myHealthbox está indisponível.");
  }

  const produtos = await resposta.json();
  if (!Array.isArray(produtos)) {
    throw new HttpsError("unavailable", "Resposta inesperada da myHealthbox.");
  }
  return produtos;
}

exports.consultaMedicamentoEan = onCall({
  region: "europe-west1",
  secrets: [apiKey],
  timeoutSeconds: 30,
  maxInstances: 2
}, async request => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Inicie sessão para pesquisar medicamentos.");
  }

  const parcial = request.data?.registoParcial;
  if (parcial !== undefined) {
    if (typeof parcial !== "string" || !/^\d{6}$/.test(parcial)) {
      throw new HttpsError("invalid-argument", "Número de registo parcial inválido.");
    }

    const chaveCache = `parcial:${parcial}`;
    const emCache = lerCache(chaveCache);
    if (emCache !== undefined) return { registo: emCache };

    const produtos = await procurar(parcial, "barcode");
    const registos = [...new Set(produtos.flatMap(produto => {
      const match = /^pt_hum_([0-9]{7})$/.exec(produto?.nman_code || "");
      if (!match || !match[1].startsWith(parcial)) return [];
      const codigos = String(produto.barcode || "").match(/\b\d{7}\b/g) || [];
      return codigos.includes(match[1]) ? [match[1]] : [];
    }))];

    const registo = registos.length === 1 ? registos[0] : null;
    guardarCache(chaveCache, registo);
    return { registo };
  }

  const codigo = request.data?.ean;
  const gtin = normalizarGtin(codigo);
  if (!gtin || ![8, 13].includes(codigo.length)) {
    throw new HttpsError("invalid-argument", "EAN inválido.");
  }

  const chaveCache = `gtin:${gtin}`;
  const emCache = lerCache(chaveCache);
  if (emCache !== undefined) return { registo: emCache };

  let produtos = await procurar(codigo, "barcode");
  let registos = [...new Set(produtos.map(produto => registoDeProduto(produto, gtin)).filter(Boolean))];

  // Alguns produtos têm o GTIN em ean_code; a pesquisa geral também o pode encontrar.
  if (registos.length === 0) {
    produtos = await procurar(codigo, null);
    registos = [...new Set(produtos.map(produto => registoDeProduto(produto, gtin)).filter(Boolean))];
  }

  const registo = registos.length === 1 ? registos[0] : null;
  guardarCache(chaveCache, registo);
  return { registo };
});

exports.simplificarPreparacaoExame = onCall({
  region: "europe-west1",
  secrets: [geminiApiKey],
  timeoutSeconds: 60,
  maxInstances: 2
}, async request => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Inicie sessão para simplificar instruções.");
  }

  const preparacao = typeof request.data?.preparacao === "string" ? request.data.preparacao.trim() : "";
  const nomeExame = typeof request.data?.nomeExame === "string" ? request.data.nomeExame.trim().slice(0, 160) : "";

  if (preparacao.length < 10 || preparacao.length > 3000) {
    throw new HttpsError("invalid-argument", "As instruções de preparação devem ter entre 10 e 3000 caracteres.");
  }

  const chaveCache = `exame:${nomeExame.toLowerCase()}|${preparacao.toLowerCase()}`;
  const emCache = lerCache(chaveCache);
  if (emCache !== undefined) {
    return { simplificada: emCache };
  }

  const promptSistema =
    "És um assistente que reescreve instruções de preparação de exames médicos em português europeu simples e claro, " +
    "pensado para utentes idosos. Regras obrigatórias:\n" +
    "- Usa frases curtas e uma lista de pontos simples começados por '• '.\n" +
    "- Mantém rigorosamente apenas a informação presente no texto original (horas de jejum, líquidos, documentos, horários).\n" +
    "- NUNCA inventes cuidados, NUNCA faças diagnósticos e NUNCA recomendes alterar ou suspender medicação salvo se o texto original o disser explicitamente.\n" +
    "- Devolve apenas a lista simplificada, sem introduções nem markdown com asteriscos.";

  const promptUtilizador = (nomeExame ? `Exame: ${nomeExame}\n` : "") + `Instruções originais:\n${preparacao}`;

  let texto;
  try {
    const client = criarClienteGemini();
    const interaction = await criarInteracaoComFallback(
      client,
      {
        system_instruction: promptSistema,
        input: promptUtilizador,
        store: false,
        generation_config: {
          max_output_tokens: 1024
        }
      },
      "simplificarPreparacaoExame"
    );
    texto = interaction.output_text?.trim();
  } catch (erro) {
    const status = statusDeErroGemini(erro);
    if (status === 402 || status === 429) {
      throw new HttpsError("resource-exhausted", "Limite de simplificações atingido. Tente mais tarde.");
    }
    throw new HttpsError("unavailable", "Não foi possível contactar o serviço de simplificação.");
  }

  if (!texto) {
    throw new HttpsError("unavailable", "Não foi possível gerar uma versão simplificada.");
  }

  guardarCache(chaveCache, texto);
  return { simplificada: texto };
});

exports.perguntarAssistente = onCall({
  region: "europe-west1",
  secrets: [geminiApiKey],
  timeoutSeconds: 60,
  maxInstances: 2
}, async request => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Inicie sessão para conversar com o assistente.");
  }

  const validado = validarPedidoAssistente(request.data);
  if (validado.erro) {
    throw new HttpsError("invalid-argument", validado.erro);
  }

  const promptSistema =
    "És o assistente inteligente da aplicação UpcaCare. Conversas de forma natural, empática, clara e útil em português europeu, " +
    "como um assistente de IA moderno e acessível.\n" +
    "Como deves ajudar:\n" +
    "- Responde de forma conversacional e verdadeiramente útil a qualquer pergunta do utilizador (rotina de saúde, primeiros socorros práticos, " +
    "dúvidas sobre medicamentos ou exames, bem-estar ou conversa do dia a dia).\n" +
    "- Tens acesso aos dados do utilizador na UpcaCare (medicamentos, horários, exames, stock, receitas, alertas e adesão) no contexto abaixo: " +
    "usa esses dados sempre que forem relevantes, sem inventar registos que não existam.\n" +
    "- Se o utilizador relatar um acidente (ex.: queda), dor ou sintoma, mostra empatia primeiro, dá orientações práticas e claras " +
    "(ex.: sinais de alerta a observar, cuidados imediatos seguros) e, de forma natural — nunca como uma resposta robótica ou seca — " +
    "sugere avaliação médica, SNS 24 (808 24 24 24) ou 112 se houver sinais de gravidade.\n" +
    "- Não faças diagnósticos definitivos nem prescrevas alterações de dose, mas explica sempre de forma útil e humana.\n" +
    "- Evita markdown pesado (sem asteriscos de negrito); usa parágrafos curtos ou listas simples com '• ' quando ajudar a ler.\n" +
    "- Define 'atalho' apenas quando abrir um ecrã específico da UpcaCare ajudar diretamente (caso contrário devolve null).";

  const entrada = validado.contexto
    ? `Dados atuais do utente:\n${validado.contexto}\n\nPergunta do utente:\n${validado.pergunta}`
    : validado.pergunta;

  const client = criarClienteGemini();
  const chamarGemini = previousId =>
    criarInteracaoComFallback(
      client,
      {
        system_instruction: promptSistema,
        input: entrada,
        ...(previousId ? { previous_interaction_id: previousId } : {}),
        response_format: {
          type: "text",
          mime_type: "application/json",
          schema: SCHEMA_RESPOSTA_ASSISTENTE
        },
        generation_config: {
          max_output_tokens: 1500
        }
      },
      "perguntarAssistente"
    );

  let interaction;
  try {
    interaction = await chamarGemini(validado.previousInteractionId);
  } catch (erro) {
    const status = statusDeErroGemini(erro);
    console.error("perguntarAssistente Gemini error:", status, erro?.message || erro);
    // Se a interação anterior expirou ou já não existe, tenta uma nova conversa limpa.
    if (validado.previousInteractionId && (status === 400 || status === 404)) {
      try {
        interaction = await chamarGemini(null);
      } catch (erroRetry) {
        const statusRetry = statusDeErroGemini(erroRetry);
        console.error("perguntarAssistente Gemini retry error:", statusRetry, erroRetry?.message || erroRetry);
        if (statusRetry === 402 || statusRetry === 429) {
          throw new HttpsError("resource-exhausted", "Limite de perguntas atingido. Tente mais tarde.");
        }
        throw new HttpsError("unavailable", "O assistente inteligente está temporariamente indisponível.");
      }
    } else if (status === 402 || status === 429) {
      throw new HttpsError("resource-exhausted", "Limite de perguntas atingido. Tente mais tarde.");
    } else {
      throw new HttpsError("unavailable", "Não foi possível contactar o assistente inteligente.");
    }
  }

  const parsed = extrairRespostaAssistente(interaction?.output_text);
  if (!parsed) {
    throw new HttpsError("unavailable", "Não foi possível gerar uma resposta neste momento.");
  }

  return {
    resposta: parsed.resposta,
    atalho: parsed.atalho,
    interactionId: interaction?.id || null
  };
});

exports.analisarDocumentoMedico = onCall({
  region: "europe-west1",
  secrets: [geminiApiKey],
  timeoutSeconds: 90,
  memory: "512MiB",
  maxInstances: 2
}, async request => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Inicie sessão para analisar documentos médicos.");
  }

  const validado = validarPedidoDocumento(request.data);
  if (validado.erro) {
    throw new HttpsError("invalid-argument", validado.erro);
  }

  const promptSistema =
    "És um assistente clínico que extrai informação estruturada de documentos médicos portugueses " +
    "(receitas médicas, guias de tratamento e convocatórias ou requisições de exames) para a aplicação UpcaCare.\n" +
    "Regras obrigatórias:\n" +
    "- Extrai apenas informação claramente visível no documento; nunca inventes medicamentos, dosagens, datas, horários ou exames.\n" +
    "- Classifica 'tipoDocumento' como 'RECEITA_MEDICA', 'CONVOCATORIA_EXAME', 'MISTO' ou 'DESCONHECIDO'.\n" +
    "- Em 'validadeReceita', usa exatamente 'dd/MM/yyyy' ou null se não constar no documento.\n" +
    "- Para cada medicamento, extrai nome, principioAtivo (se visível, senão ''), dosagem, frequencia, " +
    "horariosSugeridos no formato 'HH:mm' (array vazio se não houver horário explícito) e duracaoDias (inteiro 1..365 ou null).\n" +
    "- Para cada exame, extrai nome, data ('dd/MM/yyyy' ou null), hora ('HH:mm' ou null), local, preparacao original e " +
    "preparacaoSimplificada em português europeu simples e claro para utentes idosos (frases curtas começadas por '• ', sem asteriscos), " +
    "mantendo apenas o que estiver no documento ou '' se não houver instruções de preparação.\n" +
    "- Nunca faças diagnósticos nem recomendes alterar medicação.";

  const promptUtilizador =
    "Analisa este documento médico em anexo e devolve apenas o JSON estruturado segundo o esquema definido.";

  const mediaPart =
    validado.mimeType === "application/pdf"
      ? { type: "document", data: validado.base64, mime_type: "application/pdf" }
      : { type: "image", data: validado.base64, mime_type: validado.mimeType };

  const textPart = { type: "text", text: promptUtilizador };

  let interaction;
  try {
    const client = criarClienteGemini();
    interaction = await criarInteracaoComFallback(
      client,
      {
        system_instruction: promptSistema,
        input: [mediaPart, textPart],
        store: false,
        response_format: {
          type: "text",
          mime_type: "application/json",
          schema: SCHEMA_DOCUMENTO_MEDICO
        },
        generation_config: {
          max_output_tokens: 2048
        }
      },
      "analisarDocumentoMedico",
      25_000
    );
  } catch (erro) {
    const status = statusDeErroGemini(erro);
    if (status === 402 || status === 429) {
      throw new HttpsError("resource-exhausted", "Limite de análises atingido. Tente mais tarde.");
    }
    throw new HttpsError("unavailable", "Não foi possível analisar o documento neste momento.");
  }

  const resultado = extrairDocumentoMedico(interaction?.output_text);
  if (!resultado) {
    throw new HttpsError("unavailable", "Não foi possível interpretar o resultado da análise do documento.");
  }

  return resultado;
});
