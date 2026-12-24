const test = require("node:test");
const assert = require("node:assert/strict");
const { normalizarGtin, registoDeProduto, criarCacheTtl } = require("./lib");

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
