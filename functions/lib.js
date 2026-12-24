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

module.exports = {
  normalizarGtin,
  registoDeProduto,
  criarCacheTtl
};
