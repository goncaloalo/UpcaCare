package pt.upcacare.app.ui.exames

import java.text.Normalizer
import java.util.Locale

data class ExameCatalogo(
    val id: String,
    val nome: String,
    val resumoCurto: String,
    val sinonimos: List<String>,
    val preparacao: String,
    val lembretesSugeridosMinutos: List<Long>
)

val CATALOGO_EXAMES_PT: List<ExameCatalogo> = listOf(
    ExameCatalogo(
        id = "analises_sangue",
        nome = "Análises de sangue",
        resumoCurto = "Jejum de 8 a 12 h",
        sinonimos = listOf(
            "analises",
            "analises clinicas",
            "analises de sangue",
            "analises ao sangue",
            "analise de sangue",
            "colheita de sangue",
            "hemograma",
            "bioquimica",
            "perfil lipidico",
            "colesterol",
            "glicemia em jejum"
        ),
        preparacao = listOf(
            "• Fazer jejum de 8 a 12 horas antes da colheita (não comer nem beber café, chá ou sumos).",
            "• Pode beber água simples em pequenas quantidades.",
            "• Evitar exercício físico intenso e bebidas alcoólicas nas 24 horas anteriores.",
            "• Levar Cartão de Cidadão, cartão de utente/seguro e a requisição médica.",
            "• Confirme com o laboratório se alguma análise específica exige regras diferentes."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(720L, 1440L)
    ),
    ExameCatalogo(
        id = "ptgo",
        nome = "Prova de tolerância à glicose (PTGO)",
        resumoCurto = "Jejum de 8 a 12 h · ~2 h no local",
        sinonimos = listOf(
            "ptgo",
            "prova de tolerancia a glicose",
            "tolerancia a glicose",
            "curva de glicemia",
            "teste de glicose",
            "sobrecarga de glicose"
        ),
        preparacao = listOf(
            "• Fazer jejum de 8 a 12 horas antes do exame (pode beber apenas água simples).",
            "• Reservar cerca de 2 a 3 horas disponíveis no laboratório, pois serão feitas várias colheitas.",
            "• Permanecer em repouso durante a prova e não comer nem fumar até terminar.",
            "• Levar a requisição médica e documento de identificação."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(720L, 1440L)
    ),
    ExameCatalogo(
        id = "analise_urina",
        nome = "Análise de urina",
        resumoCurto = "1.ª urina da manhã · jato médio",
        sinonimos = listOf(
            "analise de urina",
            "analise a urina",
            "analises de urina",
            "urina tipo ii",
            "urina tipo 2",
            "urocultura",
            "exame de urina",
            "colheita de urina"
        ),
        preparacao = listOf(
            "• Colher preferencialmente a 1.ª urina da manhã num frasco estéril próprio.",
            "• Fazer higiene íntima prévia com água e sabão neutro e secar bem.",
            "• Desprezar o primeiro jato na sanita e recolher o jato intermédio no frasco.",
            "• Entregar a amostra no laboratório o mais cedo possível (ou manter no frio se indicado)."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "ecografia_abdominal",
        nome = "Ecografia abdominal",
        resumoCurto = "Jejum de 6 a 8 h",
        sinonimos = listOf(
            "ecografia abdominal",
            "eco abdominal",
            "ecografia ao abdomen",
            "ecografia hepatica",
            "ecografia do figado",
            "ecografia da vesicula",
            "ultrassom abdominal"
        ),
        preparacao = listOf(
            "• Fazer jejum de 6 a 8 horas antes do exame (não comer nem beber bebidas com gás, leite ou café).",
            "• Pode beber um pouco de água simples para tomar a medicação habitual, salvo indicação contrária.",
            "• Evitar pastilhas elásticas e fumar nas horas anteriores ao exame.",
            "• Levar ecografias anteriores e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(480L, 1440L)
    ),
    ExameCatalogo(
        id = "ecografia_pelvica_vesical",
        nome = "Ecografia pélvica / vesical (renal e bexiga)",
        resumoCurto = "Bexiga cheia (1 h antes)",
        sinonimos = listOf(
            "ecografia pelvica",
            "ecografia vesical",
            "ecografia renal",
            "ecografia renal e vesical",
            "ecografia renal e bexiga",
            "ecografia da bexiga",
            "ecografia prostatica",
            "ecografia ginecologica",
            "eco pelvica",
            "eco vesical",
            "eco renal"
        ),
        preparacao = listOf(
            "• Ir com a bexiga cheia: beber cerca de 500 ml a 1 litro de água 1 hora antes do exame.",
            "• Não urinar até à realização do exame.",
            "• Não é necessário jejum, a menos que faça também ecografia abdominal no mesmo dia.",
            "• Levar exames anteriores e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(120L, 1440L)
    ),
    ExameCatalogo(
        id = "ecografia_tiroideia",
        nome = "Ecografia tiroideia / partes moles",
        resumoCurto = "Sem jejum",
        sinonimos = listOf(
            "ecografia tiroideia",
            "ecografia da tiroide",
            "ecografia tiroide",
            "eco tiroide",
            "ecografia cervical",
            "ecografia mamaria",
            "ecografia partes moles",
            "ecografia articular",
            "ecografia do ombro",
            "ecografia do joelho",
            "ecografia testicular"
        ),
        preparacao = listOf(
            "• Não é necessário jejum nem preparação especial.",
            "• Vestir roupa confortável e fácil de abrir na zona a examinar (retirar colares se for ao pescoço).",
            "• Levar ecografias ou relatórios anteriores relacionados e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "tac_com_contraste",
        nome = "TAC com contraste",
        resumoCurto = "Jejum de 4 a 6 h · hidratar bem",
        sinonimos = listOf(
            "tac com contraste",
            "tac contraste",
            "tc com contraste",
            "tomografia com contraste",
            "angiotac",
            "angio tac",
            "tac abdominal com contraste",
            "tac toracica com contraste"
        ),
        preparacao = listOf(
            "• Fazer jejum habitual de 4 a 6 horas antes do exame (confirme o tempo exato com a clínica).",
            "• Hidratar-se bem antes (conforme indicação) e depois do exame para ajudar a eliminar o contraste.",
            "• Avisar previamente a clínica se tiver alergias, asma, doença renal ou se tomar metformina.",
            "• Confirme com o seu médico se precisa de análises recentes à função renal ou de ajustar alguma medicação.",
            "• Levar exames anteriores, requisição médica e documento de identificação."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(480L, 1440L)
    ),
    ExameCatalogo(
        id = "tac_sem_contraste",
        nome = "TAC sem contraste",
        resumoCurto = "Sem preparação especial",
        sinonimos = listOf(
            "tac sem contraste",
            "tac",
            "tomografia",
            "tomografia computorizada",
            "tac craniana",
            "tac coluna",
            "tac torax",
            "tac pulmonar"
        ),
        preparacao = listOf(
            "• Regra geral não exige jejum (confirme com a clínica se o seu exame requer contraste).",
            "• Vestir roupa confortável sem fechos, botões ou objetos metálicos na zona a examinar.",
            "• Retirar joias, óculos, relógio ou próteses removíveis antes do exame.",
            "• Levar exames anteriores e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "ressonancia_magnetica",
        nome = "Ressonância magnética",
        resumoCurto = "Retirar metais · avisar implantes",
        sinonimos = listOf(
            "ressonancia magnetica",
            "ressonancia",
            "rmn",
            "rm cranio",
            "rm coluna",
            "rm joelho",
            "rm ombro",
            "rm cerebral"
        ),
        preparacao = listOf(
            "• Retirar todos os objetos metálicos (joias, relógio, moedas, chaves, telemóvel e próteses removíveis).",
            "• Informar obrigatoriamente a clínica se tiver pacemaker, desfibrilhador, implantes ou próteses metálicas.",
            "• Se o exame levar contraste ou for abdominal, confirme com a clínica se é necessário jejum.",
            "• Avisar previamente em caso de claustrofobia e levar exames anteriores."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "endoscopia_digestiva_alta",
        nome = "Endoscopia digestiva alta",
        resumoCurto = "Jejum de 8 h · ir acompanhado",
        sinonimos = listOf(
            "endoscopia digestiva alta",
            "endoscopia alta",
            "endoscopia digestiva",
            "endoscopia",
            "gastroscopia",
            "eda"
        ),
        preparacao = listOf(
            "• Fazer jejum absoluto de pelo menos 8 horas antes do exame (sem sólidos nem líquidos nas últimas horas).",
            "• Se o exame for feito com sedação, ir acompanhado e não conduzir no resto do dia.",
            "• Confirme com o seu médico se precisa de ajustar anticoagulantes ou medicação para a diabetes.",
            "• Levar exames anteriores, lista de medicação atual e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(720L, 1440L)
    ),
    ExameCatalogo(
        id = "colonoscopia",
        nome = "Colonoscopia",
        resumoCurto = "Dieta + preparado (1–2 dias antes)",
        sinonimos = listOf(
            "colonoscopia",
            "colonoscopia total",
            "endoscopia baixa",
            "retossigmoidoscopia"
        ),
        preparacao = listOf(
            "• Seguir rigorosamente a dieta pobre em resíduos nos 2 dias anteriores (evitar sementes, verduras e cascas).",
            "• Tomar o preparado intestinal prescrito pela clínica nos horários exatos indicados.",
            "• Cumprir o jejum indicado nas horas finais antes do exame.",
            "• Se houver sedação, ir obrigatoriamente acompanhado e não conduzir após o exame.",
            "• Confirme com o seu médico se precisa de ajustar medicação habitual (ex.: anticoagulantes ou ferro)."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L, 2880L)
    ),
    ExameCatalogo(
        id = "raio_x",
        nome = "Raio-X (radiografia)",
        resumoCurto = "Sem preparação · retirar metais",
        sinonimos = listOf(
            "raio x",
            "raiox",
            "rx torax",
            "rx coluna",
            "radiografia",
            "radiografia ao torax",
            "radiografia de torax",
            "ortopantomografia"
        ),
        preparacao = listOf(
            "• Não é necessário jejum nem preparação especial.",
            "• Vestir roupa confortável e retirar joias, cintos ou objetos metálicos na zona a examinar.",
            "• Informar sempre a equipa técnica em caso de gravidez ou suspeita de gravidez.",
            "• Levar radiografias anteriores da mesma zona e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "eletrocardiograma",
        nome = "Eletrocardiograma (ECG)",
        resumoCurto = "Sem jejum · sem cremes no peito",
        sinonimos = listOf(
            "eletrocardiograma",
            "electrocardiograma",
            "ecg"
        ),
        preparacao = listOf(
            "• Não é necessário jejum.",
            "• Não aplicar cremes hidratantes, loções ou óleos no peito, braços ou pernas no dia do exame.",
            "• Vestir roupa confortável de duas peças para facilitar o acesso ao tórax e tornozelos.",
            "• Levar ECG anteriores e a lista da medicação habitual."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "ecocardiograma",
        nome = "Ecocardiograma",
        resumoCurto = "Sem jejum · roupa duas peças",
        sinonimos = listOf(
            "ecocardiograma",
            "ecocardiografia",
            "eco cardiaco",
            "ecodoppler cardiaco",
            "doppler cardiaco"
        ),
        preparacao = listOf(
            "• Não é necessário jejum (se for ecocardiograma transesofágico, confirme o jejum na convocatória).",
            "• Vestir roupa confortável de duas peças para facilitar o acesso ao tórax.",
            "• Evitar aplicar cremes ou óleos no peito no dia do exame.",
            "• Levar exames cardíacos anteriores e a lista da medicação atual."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "prova_esforco",
        nome = "Prova de esforço",
        resumoCurto = "Roupa desportiva · refeição leve 2 h antes",
        sinonimos = listOf(
            "prova de esforco",
            "teste de esforco",
            "ergometria",
            "eletrocardiograma de esforco"
        ),
        preparacao = listOf(
            "• Vestir roupa confortável e calçado desportivo adequado para caminhar/correr.",
            "• Fazer uma refeição leve cerca de 2 horas antes (evitar refeições pesadas, café e tabaco).",
            "• Não aplicar cremes ou óleos no peito no dia do exame.",
            "• Confirme com o seu médico se deve manter ou pausar alguma medicação cardíaca antes da prova."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(180L, 1440L)
    ),
    ExameCatalogo(
        id = "mamografia",
        nome = "Mamografia",
        resumoCurto = "Sem desodorizante nem cremes",
        sinonimos = listOf(
            "mamografia",
            "mamografia bilateral",
            "tomossintese mamaria"
        ),
        preparacao = listOf(
            "• No dia do exame não aplicar desodorizante, talco, perfume, creme ou loção nas axilas e no peito.",
            "• Vestir roupa confortável de duas peças.",
            "• Levar mamografias e ecografias mamárias anteriores para comparação.",
            "• Levar a requisição médica e documento de identificação."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "densitometria_ossea",
        nome = "Densitometria óssea",
        resumoCurto = "Sem metais · confirmar cálcio",
        sinonimos = listOf(
            "densitometria ossea",
            "densitometria",
            "dexa",
            "dmo"
        ),
        preparacao = listOf(
            "• Não é necessário jejum.",
            "• Vestir roupa confortável sem botões, fechos ou adornos metálicos na zona da cintura e anca.",
            "• Confirme com a clínica se deve evitar suplementos de cálcio nas 24 horas anteriores.",
            "• Levar densitometrias anteriores para comparar a evolução."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "espirometria",
        nome = "Espirometria",
        resumoCurto = "Evitar café/tabaco · confirmar inaladores",
        sinonimos = listOf(
            "espirometria",
            "provas funcionais respiratorias",
            "prova respiratoria",
            "funcao respiratoria",
            "pfr"
        ),
        preparacao = listOf(
            "• Evitar refeições pesadas nas 2 horas anteriores e não fumar nem consumir café/álcool antes do exame.",
            "• Vestir roupa larga e confortável que não aperte o peito nem o abdómen.",
            "• Confirme com o seu médico ou clínica se precisa de pausar inaladores antes do exame.",
            "• Levar a lista da medicação respiratória e exames anteriores."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(180L, 1440L)
    ),
    ExameCatalogo(
        id = "holter_24h",
        nome = "Holter 24h (ECG contínuo)",
        resumoCurto = "Sem cremes · não molhar o aparelho",
        sinonimos = listOf(
            "holter",
            "holter 24h",
            "holter cardiaco",
            "ecg 24h"
        ),
        preparacao = listOf(
            "• Não é necessário jejum.",
            "• Tomar banho antes da colocação e não aplicar cremes, óleos ou loções no peito.",
            "• Vestir roupa confortável e larga de duas peças.",
            "• Não tomar banho nem molhar o aparelho durante as 24 horas de registo.",
            "• Registar os sintomas e atividades relevantes num diário conforme indicação da clínica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "mapa_24h",
        nome = "MAPA 24h (tensão arterial)",
        resumoCurto = "Manga larga · não molhar o aparelho",
        sinonimos = listOf(
            "mapa",
            "mapa 24h",
            "monitorizacao tensao arterial",
            "monitorizacao ambulatoria pressao arterial"
        ),
        preparacao = listOf(
            "• Não é necessário jejum.",
            "• Tomar banho antes do exame, pois não poderá molhar o aparelho durante 24 horas.",
            "• Vestir camisola de manga curta ou larga que permita colocar facilmente a braçadeira.",
            "• Manter a medicação habitual salvo indicação expressa do seu médico.",
            "• Manter o braço quieto e esticado sempre que a braçadeira insuflar."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "ecodoppler_vascular",
        nome = "Ecodoppler vascular (membros / carótidas)",
        resumoCurto = "Sem jejum · roupa larga",
        sinonimos = listOf(
            "ecodoppler",
            "doppler",
            "ecodoppler venoso",
            "ecodoppler arterial",
            "ecodoppler carotidas",
            "doppler carotidas",
            "doppler membros inferiores",
            "doppler pernas"
        ),
        preparacao = listOf(
            "• Não é necessário jejum nem preparação especial.",
            "• Vestir roupa confortável e larga, fácil de arregaçar ou retirar na zona a avaliar.",
            "• Evitar aplicar cremes ou óleos na zona a examinar no dia do exame.",
            "• Levar exames vasculares anteriores e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "analise_fezes",
        nome = "Análise de fezes (PSOF / coprocultura)",
        resumoCurto = "Recipiente próprio · sem misturar urina",
        sinonimos = listOf(
            "analise de fezes",
            "analises de fezes",
            "exame de fezes",
            "psof",
            "pesquisa de sangue oculto",
            "coprocultura",
            "parasitologico fezes"
        ),
        preparacao = listOf(
            "• Colher uma pequena amostra de fezes num recipiente próprio, evitando misturar com urina ou água da sanita.",
            "• Identificar o frasco e entregar no laboratório no prazo indicado (ou manter no frio se orientado).",
            "• Confirme com o laboratório se precisa de recolher amostras em mais do que um dia ou seguir dieta prévia."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "citologia_papanicolau",
        nome = "Citologia (Papanicolau)",
        resumoCurto = "Fora da menstruação · 48 h sem cremes",
        sinonimos = listOf(
            "citologia",
            "papanicolau",
            "citologia cervical",
            "rastreio colo do utero"
        ),
        preparacao = listOf(
            "• Realizar preferencialmente fora do período menstrual.",
            "• Nas 48 horas anteriores, evitar relações sexuais, cremes ou óvulos vaginais e duches vaginais.",
            "• Levar resultados de citologias anteriores e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L, 2880L)
    ),
    ExameCatalogo(
        id = "cintigrafia_ossea",
        nome = "Cintigrafia óssea",
        resumoCurto = "Hidratar bem · reservar várias horas",
        sinonimos = listOf(
            "cintigrafia",
            "cintigrafia ossea",
            "medicina nuclear"
        ),
        preparacao = listOf(
            "• Não é necessário jejum.",
            "• Beber bastante água (cerca de 1 a 1,5 litros) entre a administração do fármaco e as imagens, urinando com frequência.",
            "• Reservar várias horas disponíveis no serviço de medicina nuclear.",
            "• Seguir as indicações da equipa sobre cuidados de contacto com grávidas ou crianças pequenas após o exame.",
            "• Levar exames de imagem anteriores e a requisição médica."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "eletromiografia",
        nome = "Eletromiografia (EMG)",
        resumoCurto = "Sem cremes na pele · avisar anticoagulantes",
        sinonimos = listOf(
            "eletromiografia",
            "electromiografia",
            "emg",
            "estudo conducao nervosa"
        ),
        preparacao = listOf(
            "• Não é necessário jejum.",
            "• No dia do exame não aplicar cremes, óleos ou loções hidratantes na pele.",
            "• Vestir roupa larga e fácil de arregaçar nos braços ou pernas.",
            "• Avisar a equipa se tomar anticoagulantes ou se tiver pacemaker.",
            "• Levar exames neurológicos anteriores e lista da medicação atual."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    ),
    ExameCatalogo(
        id = "polissonografia",
        nome = "Polissonografia (estudo do sono)",
        resumoCurto = "Sem cafeína/álcool · levar pijama",
        sinonimos = listOf(
            "polissonografia",
            "estudo do sono",
            "prova do sono",
            "exame do sono"
        ),
        preparacao = listOf(
            "• Evitar café, chá preto, bebidas energéticas, álcool e sestas no dia do exame.",
            "• Lavar o cabelo antes sem aplicar gel, laca ou cremes hidratantes na pele.",
            "• Levar pijama confortável de duas peças e artigos de higiene pessoal.",
            "• Confirme com o médico se deve manter toda a medicação habitual na noite do exame."
        ).joinToString("\n"),
        lembretesSugeridosMinutos = listOf(1440L)
    )
)

private val IDS_EXAMES_FREQUENTES = listOf(
    "analises_sangue",
    "ecografia_abdominal",
    "raio_x",
    "eletrocardiograma",
    "ressonancia_magnetica"
)

internal fun normalizarTextoExame(texto: String): String =
    Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

private fun contemEmLimitesDePalavra(textoNormalizado: String, termoNormalizado: String): Boolean {
    if (textoNormalizado.isEmpty() || termoNormalizado.isEmpty()) return false
    return " $textoNormalizado ".contains(" $termoNormalizado ")
}

fun sugerirExamesCatalogo(consulta: String, limite: Int = 8): List<ExameCatalogo> {
    if (limite <= 0) return emptyList()
    val q = normalizarTextoExame(consulta)
    if (q.isEmpty()) {
        val porId = CATALOGO_EXAMES_PT.associateBy { it.id }
        return IDS_EXAMES_FREQUENTES.mapNotNull { porId[it] }.take(limite)
    }

    val tokensConsulta = q.split(' ').filter { it.length >= 2 }

    return CATALOGO_EXAMES_PT.mapNotNull { item ->
        val termos = (listOf(item.nome) + item.sinonimos).map(::normalizarTextoExame).distinct()
        val pontuacao = when {
            termos.any { it == q } -> 100
            termos.any { it.startsWith(q) } -> 80
            termos.any { termo -> termo.split(' ').any { it.startsWith(q) } } -> 70
            q.length >= 2 && termos.any { it.contains(q) } -> 60
            termos.any { it.length >= 3 && contemEmLimitesDePalavra(q, it) } -> {
                val maior = termos.filter { it.length >= 3 && contemEmLimitesDePalavra(q, it) }
                    .maxOf { it.length }
                50 + maior.coerceAtMost(25)
            }
            tokensConsulta.isNotEmpty() && tokensConsulta.all { tok ->
                termos.any { it.contains(tok) }
            } -> 40
            else -> 0
        }
        if (pontuacao > 0) item to pontuacao else null
    }
        .sortedByDescending { it.second }
        .map { it.first }
        .take(limite)
}

fun encontrarExameCatalogo(nome: String): ExameCatalogo? {
    val q = normalizarTextoExame(nome)
    if (q.length < 3) return null

    // Desambiguação específica para TAC com contraste quando o utente escreve a região no meio
    // (ex.: "TAC ao tórax com contraste").
    if (contemEmLimitesDePalavra(q, "contraste") &&
        !q.contains("sem contraste") &&
        (contemEmLimitesDePalavra(q, "tac") ||
            contemEmLimitesDePalavra(q, "tomografia") ||
            contemEmLimitesDePalavra(q, "tc"))
    ) {
        return CATALOGO_EXAMES_PT.firstOrNull { it.id == "tac_com_contraste" }
    }

    // 1. Correspondência exata por nome ou sinónimo.
    CATALOGO_EXAMES_PT.firstOrNull { item ->
        normalizarTextoExame(item.nome) == q ||
            item.sinonimos.any { normalizarTextoExame(it) == q }
    }?.let { return it }

    // 2. Correspondência por sinónimo/nome contido com fronteiras de palavra (prefere a mais específica).
    val candidato = CATALOGO_EXAMES_PT.mapNotNull { item ->
        val termos = (listOf(item.nome) + item.sinonimos).map(::normalizarTextoExame).distinct()
        val melhor = termos
            .filter { termo -> termo.length >= 3 && contemEmLimitesDePalavra(q, termo) }
            .maxByOrNull { it.length }
        melhor?.let { item to it.length }
    }.maxByOrNull { it.second }

    return candidato?.first
}

fun extrairPassosPreparacao(texto: String?): List<String> {
    if (texto.isNullOrBlank()) return emptyList()
    return texto
        .replace("\r\n", "\n")
        .split('\n')
        .map { linha ->
            linha.trim()
                .replace(Regex("^(?:[•\\-*–—]|\\d+[.)])\\s*"), "")
                .trim()
        }
        .filter { it.isNotEmpty() }
}
