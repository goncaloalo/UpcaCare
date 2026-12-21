const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");

const apiKey = defineSecret("MYHEALTHBOX_API_KEY");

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

    const produtos = await procurar(parcial, "barcode");
    const registos = [...new Set(produtos.flatMap(produto => {
      const match = /^pt_hum_([0-9]{7})$/.exec(produto?.nman_code || "");
      if (!match || !match[1].startsWith(parcial)) return [];
      const codigos = String(produto.barcode || "").match(/\b\d{7}\b/g) || [];
      return codigos.includes(match[1]) ? [match[1]] : [];
    }))];

    return { registo: registos.length === 1 ? registos[0] : null };
  }

  const codigo = request.data?.ean;
  const gtin = normalizarGtin(codigo);
  if (!gtin || ![8, 13].includes(codigo.length)) {
    throw new HttpsError("invalid-argument", "EAN inválido.");
  }

  let produtos = await procurar(codigo, "barcode");
  let registos = [...new Set(produtos.map(produto => registoDeProduto(produto, gtin)).filter(Boolean))];

  // Alguns produtos têm o GTIN em ean_code; a pesquisa geral também o pode encontrar.
  if (registos.length === 0) {
    produtos = await procurar(codigo, null);
    registos = [...new Set(produtos.map(produto => registoDeProduto(produto, gtin)).filter(Boolean))];
  }

  return { registo: registos.length === 1 ? registos[0] : null };
});
