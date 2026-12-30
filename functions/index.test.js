const test = require("node:test");
const assert = require("node:assert/strict");
const {
  normalizarGtin,
  registoDeProduto,
  criarCacheTtl,
  validarPedidoAssistente,
  sanitizarAcaoAssistente,
  extrairRespostaAssistente,
  statusDeErroGemini,
  erroQuotaZeroFreeTier,
  MAX_BYTES_DOCUMENTO,
  validarPedidoDocumento,
  extrairDocumentoMedico,
  validarPedidoSugestaoExame,
  normalizarSugestaoPreparacao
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

test("validarPedidoAssistente valida pergunta, limita contexto e sanitiza historico e previousInteractionId", () => {
  assert.ok(validarPedidoAssistente({ pergunta: "   " }).erro);
  assert.ok(validarPedidoAssistente({ pergunta: "x".repeat(501) }).erro);

  const ok = validarPedidoAssistente({
    pergunta: "  O que tenho amanhã de manhã?  ",
    contexto: "  Resumo do utente  ",
    previousInteractionId: "int_123-abc",
    historico: [
      { autor: "utilizador", texto: "Olá" },
      { autor: "assistente", texto: "Olá! Como posso ajudar?" },
      { autor: "utilizador", texto: "   " }
    ]
  });
  assert.equal(ok.erro, undefined);
  assert.equal(ok.pergunta, "O que tenho amanhã de manhã?");
  assert.equal(ok.contexto, "Resumo do utente");
  assert.equal(ok.previousInteractionId, "int_123-abc");
  assert.deepEqual(ok.historico, [
    { autor: "utilizador", texto: "Olá" },
    { autor: "assistente", texto: "Olá! Como posso ajudar?" }
  ]);

  const invalidoPrev = validarPedidoAssistente({
    pergunta: "Preciso de repor algum medicamento?",
    previousInteractionId: "id invalido com espacos"
  });
  assert.equal(invalidoPrev.previousInteractionId, null);
});

test("extrairRespostaAssistente interpreta JSON estruturado com acoes e faz fallback para texto simples", () => {
  assert.deepEqual(
    extrairRespostaAssistente(JSON.stringify({
      resposta: "Registei 70 kg nos seus sinais vitais.",
      atalho: "SINAIS_VITAIS",
      acoes: [
        { tipo: "REGISTAR_SINAL_VITAL", sinalTipo: "peso", valorPrincipal: 70, nota: "Em jejum" },
        { tipo: "TIPO_INVALIDO" }
      ]
    })),
    {
      resposta: "Registei 70 kg nos seus sinais vitais.",
      atalho: "SINAIS_VITAIS",
      acoes: [
        {
          tipo: "REGISTAR_SINAL_VITAL",
          sinalTipo: "peso",
          valorPrincipal: 70,
          valorSecundario: null,
          pulso: null,
          momento: null,
          nota: "Em jejum"
        }
      ]
    }
  );
  assert.deepEqual(
    extrairRespostaAssistente(JSON.stringify({ resposta: "Sem alertas.", atalho: "DESCONHECIDO", acoes: [] })),
    { resposta: "Sem alertas.", atalho: null, acoes: [] }
  );
  assert.deepEqual(
    extrairRespostaAssistente("Resposta simples sem JSON"),
    { resposta: "Resposta simples sem JSON", atalho: null, acoes: [] }
  );
  assert.equal(extrairRespostaAssistente("   "), null);
});

test("sanitizarAcaoAssistente valida todos os tipos suportados e rejeita incompletos", () => {
  assert.equal(sanitizarAcaoAssistente({ tipo: "REGISTAR_SINAL_VITAL", sinalTipo: "tensao_arterial", valorPrincipal: 120 }), null);
  assert.deepEqual(
    sanitizarAcaoAssistente({ tipo: "REGISTAR_SINAL_VITAL", sinalTipo: "tensao_arterial", valorPrincipal: 120, valorSecundario: 80, pulso: 70 }),
    { tipo: "REGISTAR_SINAL_VITAL", sinalTipo: "tensao_arterial", valorPrincipal: 120, valorSecundario: 80, pulso: 70, momento: null, nota: null }
  );
  assert.deepEqual(
    sanitizarAcaoAssistente({ tipo: "REGISTAR_SINAL_VITAL", sinalTipo: "glicemia", valorPrincipal: 98, momento: "Em jejum" }),
    { tipo: "REGISTAR_SINAL_VITAL", sinalTipo: "glicemia", valorPrincipal: 98, valorSecundario: null, pulso: null, momento: "Em jejum", nota: null }
  );
  assert.deepEqual(
    sanitizarAcaoAssistente({ tipo: "REGISTAR_SINAL_VITAL", sinalTipo: "saturacao", valorPrincipal: 98 }),
    { tipo: "REGISTAR_SINAL_VITAL", sinalTipo: "saturacao", valorPrincipal: 98, valorSecundario: null, pulso: null, momento: null, nota: null }
  );
  assert.deepEqual(
    sanitizarAcaoAssistente({ tipo: "ABRIR_ECRA", ecra: "doencas_cronicas" }),
    { tipo: "ABRIR_ECRA", ecra: "DOENCAS_CRONICAS" }
  );
  assert.deepEqual(
    sanitizarAcaoAssistente({ tipo: "ATUALIZAR_DOENCAS_CRONICAS", doencasAdicionar: ["diabetes", "asma", "diabetes"], doencasRemover: ["obesidade"] }),
    { tipo: "ATUALIZAR_DOENCAS_CRONICAS", doencasAdicionar: ["diabetes", "asma"], doencasRemover: ["obesidade"] }
  );
  assert.equal(
    sanitizarAcaoAssistente({ tipo: "ATUALIZAR_DOENCAS_CRONICAS", doencasAdicionar: [], doencasRemover: [] }),
    null
  );
  assert.equal(
    sanitizarAcaoAssistente({ tipo: "ATUALIZAR_DOENCAS_CRONICAS", doencasAdicionar: ["desconhecida"] }),
    null
  );
  assert.deepEqual(
    sanitizarAcaoAssistente({ tipo: "ADICIONAR_MEDICAMENTO", nome: "Ben-u-ron", horarios: ["8:00", "20:00", "08:00"], diasSemana: [5, 1, 5] }),
    {
      tipo: "ADICIONAR_MEDICAMENTO",
      nome: "Ben-u-ron",
      principioAtivo: "",
      dosagem: "",
      horarios: ["08:00", "20:00"],
      diasSemana: [1, 5],
      intervaloDias: 1,
      duracaoDias: null,
      sos: false
    }
  );
  assert.equal(
    sanitizarAcaoAssistente({ tipo: "ADICIONAR_MEDICAMENTO", nome: "Ben-u-ron", horarios: ["08:00"], diasSemana: [1, 9] }),
    null
  );
  assert.deepEqual(
    sanitizarAcaoAssistente({ tipo: "DEFINIR_OBJETIVO_PASSOS", objetivoPassos: 10000 }),
    { tipo: "DEFINIR_OBJETIVO_PASSOS", objetivoPassos: 10000 }
  );
  assert.equal(sanitizarAcaoAssistente({ tipo: "DEFINIR_OBJETIVO_PASSOS", objetivoPassos: 50 }), null);
  assert.deepEqual(
    sanitizarAcaoAssistente({ tipo: "ABRIR_ECRA", ecra: "passos" }),
    { tipo: "ABRIR_ECRA", ecra: "PASSOS" }
  );
});

test("statusDeErroGemini e erroQuotaZeroFreeTier identificam erros HTTP e limit 0", () => {
  assert.equal(statusDeErroGemini({ status: 429 }), 429);
  assert.equal(statusDeErroGemini({ statusCode: 404 }), 404);
  assert.equal(statusDeErroGemini({ cause: { status: 402 } }), 402);
  assert.equal(statusDeErroGemini(new Error("sem codigo")), null);
  assert.equal(erroQuotaZeroFreeTier({ status: 429, message: "Rate limit exceeded (limit: 0 input tokens)" }), true);
  assert.equal(erroQuotaZeroFreeTier({ status: 429, message: "Too many requests" }), false);
});

test("validarPedidoDocumento aceita JPEG, PNG, WEBP e PDF dentro do limite de 6 MB", () => {
  const amostra = Buffer.from("%PDF-1.4\nconteudo").toString("base64");
  for (const mime of ["image/jpeg", "image/png", "image/webp", "application/pdf"]) {
    const res = validarPedidoDocumento({ mimeType: mime, dadosBase64: amostra });
    assert.equal(res.erro, undefined);
    assert.equal(res.mimeType, mime);
    assert.equal(res.base64, amostra);
  }

  const comPrefixo = validarPedidoDocumento({
    mimeType: " IMAGE/JPEG ",
    dadosBase64: `data:image/jpeg;base64,${amostra}`
  });
  assert.equal(comPrefixo.erro, undefined);
  assert.equal(comPrefixo.mimeType, "image/jpeg");
  assert.equal(comPrefixo.base64, amostra);

  const limiteExato = Buffer.alloc(MAX_BYTES_DOCUMENTO, 1).toString("base64");
  const okLimite = validarPedidoDocumento({
    mimeType: "application/pdf",
    dadosBase64: limiteExato
  });
  assert.equal(okLimite.erro, undefined);
});

test("validarPedidoDocumento rejeita MIME invalido, base64 vazio/malformado e ficheiro acima de 6 MB", () => {
  const amostra = Buffer.from("abc").toString("base64");

  assert.ok(validarPedidoDocumento({ mimeType: "text/plain", dadosBase64: amostra }).erro);
  assert.ok(validarPedidoDocumento({ mimeType: "", dadosBase64: amostra }).erro);
  assert.ok(validarPedidoDocumento({ mimeType: "image/jpeg", dadosBase64: "" }).erro);
  assert.ok(validarPedidoDocumento({ mimeType: "image/jpeg", dadosBase64: "   " }).erro);
  assert.ok(validarPedidoDocumento({ mimeType: "image/jpeg", dadosBase64: null }).erro);
  assert.ok(validarPedidoDocumento({ mimeType: "image/jpeg", dadosBase64: "nao_e_base64!!!" }).erro);
  assert.ok(validarPedidoDocumento({ mimeType: "image/jpeg", dadosBase64: "==" }).erro);

  const acimaDoLimite = Buffer.alloc(MAX_BYTES_DOCUMENTO + 1, 1).toString("base64");
  assert.ok(
    validarPedidoDocumento({
      mimeType: "application/pdf",
      dadosBase64: acimaDoLimite
    }).erro
  );
});

test("extrairDocumentoMedico interpreta JSON valido, blocos markdown e normaliza campos", () => {
  const payload = {
    tipoDocumento: "MISTO",
    validadeReceita: "29/02/2024",
    medicamentos: [
      {
        nome: "  Metformina 850 mg  ",
        principioAtivo: " Metformina ",
        dosagem: "850 mg",
        frequencia: "2x por dia",
        horariosSugeridos: ["08:00", "25:00", "20:00", "08:00", "9:00"],
        duracaoDias: 30
      },
      {
        nome: "   ",
        principioAtivo: "Ignorar",
        dosagem: "",
        frequencia: "",
        horariosSugeridos: [],
        duracaoDias: 10
      },
      {
        nome: "Paracetamol",
        principioAtivo: "",
        dosagem: "1 g",
        frequencia: "SOS",
        horariosSugeridos: null,
        duracaoDias: 500
      }
    ],
    exames: [
      {
        nome: " Ecografia abdominal ",
        data: "15/05/2026",
        hora: "09:30",
        local: " Hospital da Luz ",
        preparacao: "Jejum de 8 horas.",
        preparacaoSimplificada: "• Não comer durante 8 horas antes do exame."
      },
      {
        nome: "Análises clínicas",
        data: "31/02/2026",
        hora: "9:30",
        local: "",
        preparacao: "",
        preparacaoSimplificada: ""
      }
    ]
  };

  const resultado = extrairDocumentoMedico("```json\n" + JSON.stringify(payload) + "\n```");
  assert.deepEqual(resultado, {
    tipoDocumento: "MISTO",
    validadeReceita: "29/02/2024",
    medicamentos: [
      {
        nome: "Metformina 850 mg",
        principioAtivo: "Metformina",
        dosagem: "850 mg",
        frequencia: "2x por dia",
        horariosSugeridos: ["08:00", "20:00"],
        duracaoDias: 30
      },
      {
        nome: "Paracetamol",
        principioAtivo: "",
        dosagem: "1 g",
        frequencia: "SOS",
        horariosSugeridos: [],
        duracaoDias: null
      }
    ],
    exames: [
      {
        nome: "Ecografia abdominal",
        data: "15/05/2026",
        hora: "09:30",
        local: "Hospital da Luz",
        preparacao: "Jejum de 8 horas.",
        preparacaoSimplificada: "• Não comer durante 8 horas antes do exame."
      },
      {
        nome: "Análises clínicas",
        data: null,
        hora: null,
        local: "",
        preparacao: "",
        preparacaoSimplificada: ""
      }
    ]
  });
});

test("extrairDocumentoMedico sanitiza tipoDocumento/datas invalidas, limita a 20 itens e rejeita payloads invalidos", () => {
  const muitosMeds = Array.from({ length: 25 }, (_, i) => ({
    nome: `Med ${i + 1}`,
    principioAtivo: "",
    dosagem: "",
    frequencia: "",
    horariosSugeridos: [],
    duracaoDias: 0
  }));

  const sanitizado = extrairDocumentoMedico(
    JSON.stringify({
      tipoDocumento: "TIPO_INVENTADO",
      validadeReceita: "29/02/2025",
      medicamentos: muitosMeds,
      exames: []
    })
  );

  assert.equal(sanitizado.tipoDocumento, "DESCONHECIDO");
  assert.equal(sanitizado.validadeReceita, null);
  assert.equal(sanitizado.medicamentos.length, 20);
  assert.equal(sanitizado.medicamentos[0].duracaoDias, null);

  assert.equal(extrairDocumentoMedico(""), null);
  assert.equal(extrairDocumentoMedico("   "), null);
  assert.equal(extrairDocumentoMedico(null), null);
  assert.equal(extrairDocumentoMedico("nao e json"), null);
  assert.equal(extrairDocumentoMedico("[]"), null);
});
test("Não inventa horários nem descarta horas inválidas", () => {
  const med = { tipo: "ADICIONAR_MEDICAMENTO", nome: "Exemplo" };
  assert.equal(sanitizarAcaoAssistente(med), null);
  assert.equal(sanitizarAcaoAssistente({...med, horarios:["12:00", "25:00"]}), null);
  assert.deepEqual(sanitizarAcaoAssistente({...med, sos:true}).horarios, []);
});

test("validarPedidoSugestaoExame e normalizarSugestaoPreparacao validam e formatam pontos", () => {
  assert.ok(validarPedidoSugestaoExame({ nomeExame: "ab" }).erro);
  assert.ok(validarPedidoSugestaoExame({}).erro);
  assert.deepEqual(
    validarPedidoSugestaoExame({ nomeExame: "  Broncoscopia flexível  " }),
    { nomeExame: "Broncoscopia flexível" }
  );

  const normalizada = normalizarSugestaoPreparacao(
    "Aqui estão os cuidados:\n- **Jejum** de 6 horas.\n2. Ir acompanhado.\n• Confirmar medicação com o médico."
  );
  assert.equal(
    normalizada,
    "• Jejum de 6 horas.\n• Ir acompanhado.\n• Confirmar medicação com o médico."
  );

  assert.equal(normalizarSugestaoPreparacao("   "), null);
  assert.equal(normalizarSugestaoPreparacao(null), null);
});
