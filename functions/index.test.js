const test = require("node:test");
const assert = require("node:assert/strict");
const {
  normalizarGtin,
  registoDeProduto,
  criarCacheTtl,
  validarPedidoAssistente,
  extrairRespostaAssistente,
  statusDeErroGemini
} = require("./lib");

test("normalizarGtin valida EAN-13 e EAN-8 e rejeita digito de controlo errado", () => {
  assert.equal(normalizarGtin("5601234567892"), "05601234567892");
  assert.equal(normalizarGtin("5601234567890"), null);
  assert.equal(normalizarGtin("96385074"), "00000096385074");
  assert.equal(normalizarGtin("abc"), null);
});

test("registoDeProduto extrai CNP portugues quando o GTIN coincide", () => {
  const gtin = normalizarGtin("5601234567892");
  assert.equal(
    registoDeProduto({ nman_code: "pt_hum_1234567", ean_code: "5601234567892" }, gtin),
    "1234567"
  );
  assert.equal(
    registoDeProduto({ nman_code: "es_hum_1234567", ean_code: "5601234567892" }, gtin),
    null
  );
  assert.equal(
    registoDeProduto({ nman_code: "pt_hum_1234567", ean_code: "96385074" }, gtin),
    null
  );
});

test("criarCacheTtl respeita expiracao e limite maximo de entradas", () => {
  const cache = criarCacheTtl(2, 1000);
  cache.guardar("a", "1", 0);
  cache.guardar("b", "2", 0);
  assert.equal(cache.ler("a", 500), "1");
  assert.equal(cache.ler("a", 1500), undefined);

  cache.guardar("c", "3", 2000);
  cache.guardar("d", "4", 2000);
  assert.equal(cache.tamanho, 2);
  assert.equal(cache.ler("b", 2000), undefined);
  assert.equal(cache.ler("d", 2000), "4");
});

test("validarPedidoAssistente valida pergunta, limita contexto e sanitiza previousInteractionId", () => {
  assert.ok(validarPedidoAssistente({ pergunta: "a" }).erro);
  assert.ok(validarPedidoAssistente({ pergunta: "x".repeat(401) }).erro);

  const ok = validarPedidoAssistente({
    pergunta: "  O que tenho amanhã de manhã?  ",
    contexto: "  Resumo do utente  ",
    previousInteractionId: "int_123-abc"
  });
  assert.equal(ok.erro, undefined);
  assert.equal(ok.pergunta, "O que tenho amanhã de manhã?");
  assert.equal(ok.contexto, "Resumo do utente");
  assert.equal(ok.previousInteractionId, "int_123-abc");

  const invalidoPrev = validarPedidoAssistente({
    pergunta: "Preciso de repor algum medicamento?",
    previousInteractionId: "id invalido com espacos"
  });
  assert.equal(invalidoPrev.previousInteractionId, null);
});

test("extrairRespostaAssistente interpreta JSON estruturado e faz fallback para texto simples", () => {
  assert.deepEqual(
    extrairRespostaAssistente(JSON.stringify({ resposta: "Tem 2 tomas hoje.", atalho: "MEDICAMENTOS" })),
    { resposta: "Tem 2 tomas hoje.", atalho: "MEDICAMENTOS" }
  );
  assert.deepEqual(
    extrairRespostaAssistente(JSON.stringify({ resposta: "Sem alertas.", atalho: "DESCONHECIDO" })),
    { resposta: "Sem alertas.", atalho: null }
  );
  assert.deepEqual(
    extrairRespostaAssistente("Resposta simples sem JSON"),
    { resposta: "Resposta simples sem JSON", atalho: null }
  );
  assert.equal(extrairRespostaAssistente("   "), null);
});

test("statusDeErroGemini extrai codigo HTTP de diferentes formatos de erro", () => {
  assert.equal(statusDeErroGemini({ status: 429 }), 429);
  assert.equal(statusDeErroGemini({ statusCode: 404 }), 404);
  assert.equal(statusDeErroGemini({ cause: { status: 402 } }), 402);
  assert.equal(statusDeErroGemini(new Error("sem codigo")), null);
});
