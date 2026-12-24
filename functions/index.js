const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { normalizarGtin, registoDeProduto, criarCacheTtl } = require("./lib");

const apiKey = defineSecret("MYHEALTHBOX_API_KEY");
const geminiApiKey = defineSecret("GEMINI_API_KEY");
const GEMINI_MODEL = "gemini-2.5-flash";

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
  timeoutSeconds: 30,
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

  let resposta;
  try {
    resposta = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent`,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": geminiApiKey.value()
        },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: promptSistema }] },
          contents: [{ role: "user", parts: [{ text: promptUtilizador }] }],
          generationConfig: {
            temperature: 0.2,
            maxOutputTokens: 400
          }
        }),
        redirect: "error",
        signal: AbortSignal.timeout(15000)
      }
    );
  } catch {
    throw new HttpsError("unavailable", "Não foi possível contactar o serviço de simplificação.");
  }

  if ([402, 429].includes(resposta.status)) {
    throw new HttpsError("resource-exhausted", "Limite de simplificações atingido. Tente mais tarde.");
  }
  if (!resposta.ok) {
    throw new HttpsError("unavailable", "O serviço de simplificação está temporariamente indisponível.");
  }

  const json = await resposta.json();
  const texto = json?.candidates?.[0]?.content?.parts
    ?.map(parte => parte?.text || "")
    .join("")
    .trim();

  if (!texto) {
    throw new HttpsError("unavailable", "Não foi possível gerar uma versão simplificada.");
  }

  guardarCache(chaveCache, texto);
  return { simplificada: texto };
});
