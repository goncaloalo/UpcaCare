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
  erroQuotaZeroFreeTier,
  SCHEMA_DOCUMENTO_MEDICO,
  validarPedidoDocumento,
  extrairDocumentoMedico,
  validarPedidoSugestaoExame,
  normalizarSugestaoPreparacao
} = require("./lib");

const apiKey = defineSecret("MYHEALTHBOX_API_KEY");
const geminiApiKey = defineSecret("GEMINI_API_KEY");

// Modelos compatíveis com Free Tier e baixa latência (evita modelos com limit: 0).
const MODELOS_GEMINI = [
  { model: "gemini-4-hydrogen", thinkingLevel: "low", timeoutMs: 12_000 },
  { model: "gemini-3.5-flash-lite", thinkingLevel: "minimal", timeoutMs: 10_000 },
  { model: "gemini-3.1-flash-lite", thinkingLevel: "minimal", timeoutMs: 10_000 }
];

// Cache curta em memória para saltar imediatamente modelos sem quota (limit: 0) em instâncias quentes.
const modelosIndisponiveis = criarCacheTtl(16, 60 * 60 * 1000);

function criarClienteGemini() {
  return new GoogleGenAI({ apiKey: geminiApiKey.value().trim() });
}

function deveTentarProximoModelo(erro) {
  const status = statusDeErroGemini(erro);
  if (status === 400 || status === 404 || status === 429 || status === 500 || status === 502 || status === 503 || status === 504) {
    return true;
  }
  const nome = String(erro?.name || "");
  const msg = String(erro?.message || "").toLowerCase();
  return nome.includes("Timeout") || msg.includes("timed out") || msg.includes("high demand") || msg.includes("fetch failed");
}

function erroFoiTimeout(erro) {
  const status = statusDeErroGemini(erro);
  const nome = String(erro?.name || "");
  const msg = String(erro?.message || "").toLowerCase();
  return status === 504 || nome.includes("Timeout") || msg.includes("timed out") || msg.includes("aborted due to timeout");
}

async function criarInteracaoComFallback(
  client,
  baseParams,
  etiqueta,
  timeoutMsOverride = null,
  prazoTotalMs = null
) {
  let ultimoErro;
  let tentouAlgum = false;
  const limiteFinal = prazoTotalMs ? Date.now() + prazoTotalMs : null;

  for (let i = 0; i < MODELOS_GEMINI.length; i++) {
    const cfg = MODELOS_GEMINI[i];
    if (modelosIndisponiveis.ler(cfg.model) && i < MODELOS_GEMINI.length - 1) {
      continue;
    }
    let timeoutAtual = timeoutMsOverride ?? cfg.timeoutMs;
    if (limiteFinal !== null) {
      const restante = limiteFinal - Date.now();
      if (restante < 3_000) {
        if (!ultimoErro) {
          const erroPrazo = new Error("Request timed out: prazo total excedido");
          erroPrazo.name = "TimeoutError";
          ultimoErro = erroPrazo;
        }
        break;
      }
      timeoutAtual = Math.min(timeoutAtual, restante);
    }
    tentouAlgum = true;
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
          timeout_ms: timeoutAtual,
          retries: { strategy: "none" }
        }
      );
    } catch (erro) {
      ultimoErro = erro;
      const status = statusDeErroGemini(erro);
      console.error(`${etiqueta} [${cfg.model}] error:`, status, erro?.message || erro);
      if (erroQuotaZeroFreeTier(erro)) {
        modelosIndisponiveis.guardar(cfg.model, true);
      }
      if (i < MODELOS_GEMINI.length - 1 && deveTentarProximoModelo(erro)) {
        continue;
      }
      throw erro;
    }
  }

  if (!tentouAlgum) {
    throw new Error("Nenhum modelo Gemini disponível.");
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
    if (erroFoiTimeout(erro)) {
      throw new HttpsError("deadline-exceeded", "A simplificação demorou demasiado tempo.");
    }
    throw new HttpsError("unavailable", "Não foi possível contactar o serviço de simplificação.");
  }

  if (!texto) {
    throw new HttpsError("unavailable", "Não foi possível gerar uma versão simplificada.");
  }

  guardarCache(chaveCache, texto);
  return { simplificada: texto };
});

exports.sugerirPreparacaoExame = onCall({
  region: "europe-west1",
  secrets: [geminiApiKey],
  timeoutSeconds: 45,
  maxInstances: 2
}, async request => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Inicie sessão para obter sugestões de preparação.");
  }

  const validado = validarPedidoSugestaoExame(request.data);
  if (validado.erro) {
    throw new HttpsError("invalid-argument", validado.erro);
  }

  const chaveCache = `sugestao_exame:${validado.nomeExame.toLowerCase()}`;
  const emCache = lerCache(chaveCache);
  if (emCache !== undefined) {
    return { preparacao: emCache };
  }

  const promptSistema =
    "És um assistente clínico português que indica a preparação habitual de exames médicos em português europeu simples e claro, " +
    "pensado para utentes idosos em Portugal. Regras obrigatórias:\n" +
    "- Devolve entre 3 e 5 pontos práticos e curtos começados por '• '.\n" +
    "- Indica os cuidados típicos do exame (ex.: horas de jejum quando aplicável, hidratação, roupa confortável, retirar metais, levar exames anteriores ou ir acompanhado se houver sedação).\n" +
    "- Se o exame normalmente não exigir preparação especial, diz isso claramente no primeiro ponto.\n" +
    "- NUNCA faças diagnósticos e NUNCA mandes suspender ou alterar medicação habitual: inclui sempre um ponto curto a recordar para confirmar com o médico ou clínica eventuais instruções específicas ou ajustes de medicação.\n" +
    "- Devolve apenas a lista de pontos começados por '• ', sem título, sem introduções e sem asteriscos markdown.";

  const promptUtilizador = `Qual é a preparação habitual para o exame: ${validado.nomeExame}?`;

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
          max_output_tokens: 768
        }
      },
      "sugerirPreparacaoExame",
      null,
      30_000
    );
    texto = normalizarSugestaoPreparacao(interaction.output_text);
  } catch (erro) {
    const status = statusDeErroGemini(erro);
    if (status === 402 || status === 429) {
      throw new HttpsError("resource-exhausted", "Limite de sugestões atingido. Tente mais tarde.");
    }
    if (erroFoiTimeout(erro)) {
      throw new HttpsError("deadline-exceeded", "A sugestão de preparação demorou demasiado tempo.");
    }
    throw new HttpsError("unavailable", "Não foi possível obter a sugestão de preparação agora.");
  }

  if (!texto) {
    throw new HttpsError("unavailable", "Não foi possível gerar uma sugestão de preparação para este exame.");
  }

  guardarCache(chaveCache, texto);
  return { preparacao: texto };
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
    "És o assistente inteligente e agente da aplicação UpcaCare. Conversas de forma natural, empática, clara e útil em português europeu.\n" +
    "PODES EXECUTAR AÇÕES REAIS na aplicação através do array JSON 'acoes' sempre que o utilizador pedir para registar, adicionar, atualizar, marcar, adiar, configurar ou abrir algo:\n" +
    "1. REGISTAR_SINAL_VITAL: sinalTipo ('tensao_arterial' | 'glicemia' | 'peso' | 'temperatura' | 'frequencia_cardiaca' | 'saturacao' | 'debito_expiratorio'), valorPrincipal (número; ex.: 70 para peso, 125 para sistólica, 105 para glicemia, 37.2 para temperatura, 72 para frequência cardíaca, 97 para saturação SpO2, 400 para débito expiratório), valorSecundario (diastólica obrigatória em tensao_arterial, null nos outros), pulso (opcional inteiro em tensao_arterial), momento (opcional em glicemia: 'Em jejum', 'Antes da refeição', 'Depois da refeição' ou 'Ao deitar'), nota (opcional).\n" +
    "2. ADICIONAR_MEDICAMENTO: nome (obrigatório), principioAtivo, dosagem, horarios (array 'HH:mm', ex.: ['08:00','20:00']; obrigatório se não for SOS, nunca inventes horários), diasSemana (opcional 1=Seg..7=Dom), intervaloDias (opcional >=2), duracaoDias (opcional 1..365), sos (true se SOS).\n" +
    "3. REGISTAR_TOMA: medicamentoNome (nome do medicamento ou null para próxima/atual toma pendente), realizada (true=tomei, false=não tomei).\n" +
    "4. ADIAR_TOMA: medicamentoNome (ou null), minutos (5, 10, 15, 30 ou 60) OU hora ('HH:mm').\n" +
    "5. ADICIONAR_EXAME: nome, data ('dd/MM/yyyy' calculada a partir da data atual no contexto), hora ('HH:mm'), local, preparacao.\n" +
    "6. ATUALIZAR_STOCK: medicamentoNome, quantidade (inteiro >= 0), limite (opcional).\n" +
    "7. ATUALIZAR_RECEITA: medicamentoNome, validade ('dd/MM/yyyy').\n" +
    "8. MARCAR_ALERTAS_LIDOS: marca todas as notificações como lidas.\n" +
    "9. DEFINIR_TEMA: tema ('SISTEMA' | 'CLARO' | 'ESCURO').\n" +
    "10. DEFINIR_ESCALA_TEXTO: escalaTexto ('NORMAL' | 'GRANDE' | 'MUITO_GRANDE').\n" +
    "11. DEFINIR_OBJETIVO_PASSOS: objetivoPassos (inteiro 100..100000).\n" +
    "12. ATUALIZAR_DOENCAS_CRONICAS: doencasAdicionar (array opcional de IDs: 'diabetes' | 'hipertensao' | 'insuficiencia_cardiaca' | 'asma' | 'dpoc' | 'doenca_renal' | 'obesidade'), doencasRemover (array opcional dos mesmos IDs). Usa sempre que o utilizador pedir para adicionar, indicar ou remover doenças crónicas do perfil (ex.: 'adiciona diabetes', 'tenho hipertensão e asma', 'remove obesidade').\n" +
    "13. ABRIR_ECRA: ecra (HOME, MEDICAMENTOS, ADICIONAR_MEDICAMENTO, EXAMES, CALENDARIO, PERFIL, ALERTAS, STOCK, RECEITAS, ESTATISTICAS, HISTORICO, SINAIS_VITAIS, DOENCAS_CRONICAS, RELATORIO, PASSOS, CARTAO_EMERGENCIA, COFRE, FOTOS, FARMACIAS, DIGITALIZAR, MAIS).\n" +
    "Regras obrigatórias:\n" +
    "- Emite ações em 'acoes' APENAS quando o utilizador pedir explicitamente para fazer essa alteração ou abrir um ecrã, e só quando tiveres os dados mínimos obrigatórios (ex.: ADICIONAR_EXAME exige nome + data + hora; tensao_arterial exige sistólica e diastólica). Se faltar algum dado obrigatório, pergunta ao utilizador sem emitir ação incompleta.\n" +
    "- Nunca digas que não consegues adicionar/alterar quando existe uma ação suportada acima — propõe a ação para confirmação. Nunca afirmes que já foi executada.\n" +
    "- Para ações irreversíveis não suportadas (ex.: eliminar conta ou apagar medicamento), explica que devem ser confirmadas manualmente no ecrã respetivo e define 'atalho'.\n" +
    "- Para sintomas, quedas ou dúvidas clínicas, sê empático, dá orientações práticas seguras e sugere médico, SNS 24 (808 24 24 24) ou 112 em sinais de gravidade (sem diagnósticos definitivos nem alterar doses).\n" +
    "- Evita markdown com asteriscos; usa frases claras ou pontos com '• '.\n" +
    "- Responde diretamente à pergunta com os dados disponíveis. Nunca digas que estás a abrir uma página. A navegação é sempre opcional através de um botão. Em 'atalho', indica o ecrã mais relevante da UpcaCare (ex.: 'SINAIS_VITAIS' após registar peso) ou null.";

  const partesEntrada = [];
  if (validado.contexto) {
    partesEntrada.push(`Dados atuais do utente:\n${validado.contexto}`);
  }
  if (validado.historico.length > 0) {
    const linhasHist = validado.historico.map(
      m => `${m.autor === "utilizador" ? "Utente" : "Assistente"}: ${m.texto}`
    );
    partesEntrada.push(`Conversa recente nesta sessão:\n${linhasHist.join("\n")}`);
  }
  partesEntrada.push(`Mensagem atual do utente:\n${validado.pergunta}`);
  const entrada = partesEntrada.join("\n\n");

  const client = criarClienteGemini();
  let interaction;
  try {
    interaction = await criarInteracaoComFallback(
      client,
      {
        system_instruction: promptSistema,
        input: entrada,
        store: false,
        response_format: {
          type: "text",
          mime_type: "application/json",
          schema: SCHEMA_RESPOSTA_ASSISTENTE
        },
        generation_config: {
          max_output_tokens: 1500
        }
      },
      "perguntarAssistente",
      null,
      36_000
    );
  } catch (erro) {
    const status = statusDeErroGemini(erro);
    console.error("perguntarAssistente Gemini error:", status, erro?.message || erro);
    if (status === 402 || status === 429) {
      throw new HttpsError("resource-exhausted", "Limite temporário de perguntas à IA atingido. Tente novamente dentro de 1 minuto.");
    }
    if (erroFoiTimeout(erro)) {
      throw new HttpsError("deadline-exceeded", "O assistente demorou demasiado a responder. Tente novamente.");
    }
    throw new HttpsError("unavailable", "O assistente inteligente está temporariamente indisponível. Tente novamente dentro de segundos.");
  }

  const parsed = extrairRespostaAssistente(interaction?.output_text);
  if (!parsed) {
    throw new HttpsError("unavailable", "Não foi possível interpretar a resposta do assistente neste momento.");
  }

  return {
    resposta: parsed.resposta,
    atalho: parsed.atalho,
    acoes: parsed.acoes,
    interactionId: null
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
      24_000,
      52_000
    );
  } catch (erro) {
    const status = statusDeErroGemini(erro);
    if (status === 402 || status === 429) {
      throw new HttpsError("resource-exhausted", "Limite de análises atingido. Tente mais tarde.");
    }
    if (erroFoiTimeout(erro)) {
      throw new HttpsError("deadline-exceeded", "A análise do documento demorou demasiado tempo.");
    }
    throw new HttpsError("unavailable", "Não foi possível analisar o documento neste momento.");
  }

  const resultado = extrairDocumentoMedico(interaction?.output_text);
  if (!resultado) {
    throw new HttpsError("unavailable", "Não foi possível interpretar o resultado da análise do documento.");
  }

  return resultado;
});
