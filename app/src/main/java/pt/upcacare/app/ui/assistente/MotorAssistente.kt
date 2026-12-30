package pt.upcacare.app.ui.assistente

import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.Alerta
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.Toma
import pt.upcacare.app.ui.calendario.chaveDoDia
import pt.upcacare.app.ui.estatisticas.PeriodoAdesao
import pt.upcacare.app.ui.estatisticas.resumirAdesao
import pt.upcacare.app.ui.sinais.PeriodoSinais
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.sinais.calcularMediaSinais
import pt.upcacare.app.ui.sinais.classificarSinal
import pt.upcacare.app.ui.sinais.filtrarSinaisPorPeriodo
import pt.upcacare.app.ui.sinais.formatarMediaSinal
import pt.upcacare.app.ui.sinais.formatarValorSinal
import pt.upcacare.app.ui.stock.ReceitaMedicamento
import pt.upcacare.app.ui.stock.StockMedicamento
import pt.upcacare.app.ui.stock.ValidadeReceita
import pt.upcacare.app.ui.stock.estadoReceita
import pt.upcacare.app.ui.stock.formatarDataReceita
import java.text.Normalizer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class AtalhoAssistente(val rotulo: String) {
    HOME("Ir para o início"),
    MEDICAMENTOS("Ver medicamentos"),
    ADICIONAR_MEDICAMENTO("Adicionar medicamento"),
    EXAMES("Ver exames"),
    CALENDARIO("Abrir calendário"),
    PERFIL("Abrir perfil"),
    ALERTAS("Ver alertas"),
    STOCK("Ver stock"),
    RECEITAS("Ver receitas"),
    ESTATISTICAS("Ver estatísticas"),
    HISTORICO("Ver histórico"),
    SINAIS_VITAIS("Ver sinais vitais"),
    DOENCAS_CRONICAS("Ver doenças crónicas"),
    RELATORIO("Abrir relatório PDF"),
    PASSOS("Ver passos e atividade"),
    CARTAO_EMERGENCIA("Cartão de emergência"),
    COFRE("Cofre de documentos"),
    FOTOS("Fotografias das embalagens"),
    FARMACIAS("Procurar farmácias"),
    DIGITALIZAR("Digitalizar receita/exame"),
    MAIS("Abrir Mais")
}

data class DadosAssistente(
    val nome: String? = null,
    val medicamentos: List<Medicamento> = emptyList(),
    val tomas: List<Toma> = emptyList(),
    val exames: List<Exame> = emptyList(),
    val alertas: List<Alerta> = emptyList(),
    val stock: List<StockMedicamento> = emptyList(),
    val receitas: List<ReceitaMedicamento> = emptyList(),
    val sinaisVitais: List<RegistoSinalVital> = emptyList(),
    val doencasCronicas: List<String> = emptyList(),
    val aCarregar: Boolean = true,
    val erro: String? = null
)

data class RespostaAssistente(
    val texto: String,
    val atalho: AtalhoAssistente? = null,
    val reconhecida: Boolean = true
)

internal fun atalhoDeNome(nome: String?): AtalhoAssistente? =
    nome?.trim()?.uppercase(Locale.ROOT)?.let { chave ->
        AtalhoAssistente.entries.firstOrNull { it.name == chave }
    }

internal val SUGESTOES_ASSISTENTE = listOf(
    "Tomas de hoje",
    "Próxima toma",
    "Próximos exames",
    "Sinais vitais",
    "Resumo geral",
    "Stock baixo",
    "Receitas",
    "Adesão da semana",
    "Alertas por ler"
)

internal fun mensagemBoasVindas(nome: String?): String {
    val saudacao = if (!nome.isNullOrBlank()) "Olá, $nome!" else "Olá!"
    return "$saudacao Sou o assistente da UpcaCare.\n\n" +
        "Posso responder sobre os seus dados e também executar ações na app: registar sinais vitais (ex.: peso ou tensão), " +
        "adicionar medicamentos ou exames, marcar/adiar tomas, atualizar stock ou receitas, ajustar tema/passos e abrir qualquer ecrã."
}

internal fun diaLocalDe(instanteMillis: Long, fuso: TimeZone = TimeZone.getDefault()): Long {
    val local = Calendar.getInstance(fuso).apply { timeInMillis = instanteMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis / 86_400_000L
}

private fun normalizar(texto: String): String {
    val semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    return semAcentos
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\s-]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun contemAlgum(texto: String, vararg termos: String): Boolean =
    termos.any { termo ->
        if (termo.contains(' ')) texto.contains(termo)
        else texto.split(' ').any { it == termo || (termo.length >= 5 && it.startsWith(termo)) }
    }

private val TERMOS_CLINICOS_RESTRITOS = arrayOf(
    "dor no peito", "falta de ar", "desmaio", "emergencia", "urgencia",
    "posso tomar", "devo tomar", "dobrar dose", "aumentar dose", "diminuir dose",
    "trocar medicamento", "diagnostico", "sintoma", "febre", "efeito secundario",
    "efeitos secundarios", "overdose", "tomei demais", "reacao alergica"
)

internal fun ehPerguntaClinicaRestrita(pergunta: String): Boolean {
    val texto = normalizar(pergunta)
    return texto.isNotBlank() && contemAlgum(texto, *TERMOS_CLINICOS_RESTRITOS)
}

internal fun responderPergunta(
    pergunta: String,
    dados: DadosAssistente,
    agora: Long = System.currentTimeMillis(),
    fuso: TimeZone = TimeZone.getDefault()
): RespostaAssistente {
    val texto = normalizar(pergunta)
    if (texto.isBlank()) {
        return RespostaAssistente("Escreva uma pergunta ou escolha uma das sugestões abaixo.")
    }

    // Segurança clínica: nunca faz diagnósticos nem altera doses
    if (contemAlgum(texto, *TERMOS_CLINICOS_RESTRITOS)) {
        return RespostaAssistente(
            "Não posso fazer diagnósticos, recomendar medicamentos nem ajustar doses.\n\n" +
                "• Para dúvidas sobre medicação ou sintomas, fale com o seu médico ou farmacêutico.\n" +
                "• Aconselhamento de saúde: SNS 24 (808 24 24 24).\n" +
                "• Emergência: ligue 112."
        )
    }

    if (contemAlgum(texto, "ola", "oi", "bom dia", "boa tarde", "boa noite", "ajuda", "o que sabes", "o que podes", "comandos")) {
        return RespostaAssistente(mensagemBoasVindas(dados.nome))
    }

    if (dados.aCarregar) {
        return RespostaAssistente("Ainda estou a carregar os seus dados. Tente novamente daqui a um instante.")
    }
    if (dados.erro != null) {
        return RespostaAssistente("Não consegui ler todos os seus dados neste momento: ${dados.erro}")
    }

    val formatoHora = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-PT")).apply { timeZone = fuso }
    val formatoDataHora = SimpleDateFormat("dd/MM 'às' HH:mm", Locale.forLanguageTag("pt-PT")).apply { timeZone = fuso }
    val formatoDataCompleta = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-PT")).apply { timeZone = fuso }
    val nomesMed = dados.medicamentos.associate { it.id to it.nome }
    val tomasAtivas = dados.tomas.filter { it.estado != "cancelada" && it.prevista != null && nomesMed.containsKey(it.medicamentoId) }

    fun diaRelativo(millis: Long): String {
        val chaveHoje = chaveDoDia(agora)
        val calAmanha = Calendar.getInstance(fuso).apply {
            timeInMillis = agora
            add(Calendar.DAY_OF_MONTH, 1)
        }
        return when (chaveDoDia(millis)) {
            chaveHoje -> "hoje às ${formatoHora.format(Date(millis))}"
            chaveDoDia(calAmanha.timeInMillis) -> "amanhã às ${formatoHora.format(Date(millis))}"
            else -> formatoDataHora.format(Date(millis))
        }
    }

    // Resumo geral
    if (contemAlgum(texto, "resumo", "visao geral", "como estou", "tudo")) {
        return responderResumoGeral(dados, tomasAtivas, nomesMed, agora, fuso, formatoHora, formatoDataHora)
    }

    // Próxima toma
    if (contemAlgum(texto, "proxima toma", "proximo medicamento", "proximo remedio", "quando tomo", "a que horas")) {
        val medEspecifico = procurarMedicamento(texto, dados.medicamentos)
        val candidatas = tomasAtivas
            .filter { it.estado == "pendente" && it.prevista!! >= agora && (medEspecifico == null || it.medicamentoId == medEspecifico.id) }
            .sortedBy { it.prevista }
        val proxima = candidatas.firstOrNull()
        if (proxima != null) {
            val med = dados.medicamentos.firstOrNull { it.id == proxima.medicamentoId }
            val nome = med?.nome ?: nomesMed.getValue(proxima.medicamentoId)
            val dosagem = med?.dosagem?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            val notaAdiada = if (proxima.adiada) " [adiada]" else ""
            return RespostaAssistente(
                "A próxima toma é $nome$dosagem, ${diaRelativo(proxima.prevista!!)}$notaAdiada.",
                AtalhoAssistente.MEDICAMENTOS
            )
        }
        return RespostaAssistente(
            if (medEspecifico != null) "Não tem tomas futuras agendadas para ${medEspecifico.nome}."
            else "Não tem tomas futuras agendadas neste momento.",
            AtalhoAssistente.MEDICAMENTOS
        )
    }

    // Tomas adiadas
    if (contemAlgum(texto, "adiada", "adiado", "adiadas", "adiados")) {
        val adiadas = tomasAtivas
            .filter { it.estado == "pendente" && it.adiada }
            .sortedBy { it.prevista }
        if (adiadas.isEmpty()) {
            return RespostaAssistente("Não tem nenhuma toma adiada neste momento.")
        }
        val linhas = adiadas.take(6).joinToString("\n") { toma ->
            "• ${nomesMed.getValue(toma.medicamentoId)} — ${diaRelativo(toma.prevista!!)}"
        }
        return RespostaAssistente("Tomas adiadas:\n$linhas", AtalhoAssistente.MEDICAMENTOS)
    }

    // Tomas em falta / não tomadas / atrasadas
    if (contemAlgum(texto, "falhei", "nao tomei", "nao tomada", "em falta", "esqueci", "atrasada", "atrasadas", "perdida")) {
        val hoje = chaveDoDia(agora)
        val falhadasHoje = tomasAtivas
            .filter {
                chaveDoDia(it.prevista!!) == hoje &&
                    (it.estado == "nao_realizada" || (it.estado == "pendente" && it.prevista < agora))
            }
            .sortedBy { it.prevista }
        if (falhadasHoje.isEmpty()) {
            return RespostaAssistente("Não tem tomas em falta ou não tomadas hoje. Bom trabalho!")
        }
        val linhas = falhadasHoje.joinToString("\n") { toma ->
            "• ${formatoHora.format(Date(toma.prevista!!))} — ${nomesMed.getValue(toma.medicamentoId)}"
        }
        return RespostaAssistente(
            "Tomas não tomadas ou atrasadas hoje (${falhadasHoje.size}):\n$linhas",
            AtalhoAssistente.MEDICAMENTOS
        )
    }

    // Amanhã
    if (contemAlgum(texto, "amanha")) {
        val calAmanha = Calendar.getInstance(fuso).apply {
            timeInMillis = agora
            add(Calendar.DAY_OF_MONTH, 1)
        }
        val chaveAmanha = chaveDoDia(calAmanha.timeInMillis)
        val tomasAmanha = tomasAtivas.filter { chaveDoDia(it.prevista!!) == chaveAmanha }.sortedBy { it.prevista }
        val examesAmanha = dados.exames.filter {
            it.estado == "agendado" && it.dataHora?.toDate()?.time?.let(::chaveDoDia) == chaveAmanha
        }.sortedBy { it.dataHora?.toDate()?.time }
        if (tomasAmanha.isEmpty() && examesAmanha.isEmpty()) {
            return RespostaAssistente("Não tem tomas nem exames registados para amanhã.", AtalhoAssistente.CALENDARIO)
        }
        val partes = mutableListOf<String>()
        if (tomasAmanha.isNotEmpty()) {
            val linhas = tomasAmanha.take(8).joinToString("\n") {
                "• ${formatoHora.format(Date(it.prevista!!))} — ${nomesMed.getValue(it.medicamentoId)}"
            }
            partes += "Tomas de amanhã (${tomasAmanha.size}):\n$linhas"
        }
        if (examesAmanha.isNotEmpty()) {
            val linhas = examesAmanha.joinToString("\n") { exame ->
                val hora = exame.dataHora?.toDate()?.let { formatoHora.format(it) } ?: "-"
                val local = exame.local?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                "• $hora — ${exame.nome ?: "Exame"}$local"
            }
            partes += "Exames de amanhã:\n$linhas"
        }
        return RespostaAssistente(partes.joinToString("\n\n"), AtalhoAssistente.CALENDARIO)
    }

    // Pergunta sobre um medicamento específico
    val medEspecifico = procurarMedicamento(texto, dados.medicamentos)
    if (medEspecifico != null) {
        return responderMedicamento(medEspecifico, tomasAtivas, dados.stock, dados.receitas, agora, fuso, ::diaRelativo)
    }

    // Doenças crónicas
    if (contemAlgum(texto, "doenca cronica", "doencas cronicas", "minhas doencas", "condicoes cronicas")) {
        return if (dados.doencasCronicas.isEmpty()) {
            RespostaAssistente(
                "Ainda não indicou doenças crónicas no seu perfil. Pode configurá-las em Doenças crónicas ou no Perfil.",
                AtalhoAssistente.DOENCAS_CRONICAS
            )
        } else {
            RespostaAssistente(
                "Doenças crónicas indicadas no perfil (${dados.doencasCronicas.size}):\n" +
                    dados.doencasCronicas.joinToString("\n") { "• $it" },
                AtalhoAssistente.DOENCAS_CRONICAS
            )
        }
    }

    // Sinais vitais
    if (contemAlgum(texto, "sinais vitais", "sinal vital", "registos de saude")) {
        return responderResumoSinaisVitais(dados.sinaisVitais, agora, fuso, formatoDataHora)
    }
    if (contemAlgum(texto, "tensao", "arterial", "sistolica", "diastolica", "pulso")) {
        return responderSinalVital(TipoSinalVital.TENSAO_ARTERIAL, dados.sinaisVitais, agora, fuso, formatoDataHora)
    }
    if (contemAlgum(texto, "glicemia", "acucar", "diabetes")) {
        return responderSinalVital(TipoSinalVital.GLICEMIA, dados.sinaisVitais, agora, fuso, formatoDataHora)
    }
    if (contemAlgum(texto, "peso", "quilos")) {
        return responderSinalVital(TipoSinalVital.PESO, dados.sinaisVitais, agora, fuso, formatoDataHora)
    }
    if (contemAlgum(texto, "temperatura")) {
        return responderSinalVital(TipoSinalVital.TEMPERATURA, dados.sinaisVitais, agora, fuso, formatoDataHora)
    }
    if (contemAlgum(texto, "frequencia cardiaca", "batimentos", "bpm")) {
        return responderSinalVital(TipoSinalVital.FREQUENCIA_CARDIACA, dados.sinaisVitais, agora, fuso, formatoDataHora)
    }
    if (contemAlgum(texto, "saturacao", "oxigenio", "spo2")) {
        return responderSinalVital(TipoSinalVital.SATURACAO_OXIGENIO, dados.sinaisVitais, agora, fuso, formatoDataHora)
    }
    if (contemAlgum(texto, "debito expiratorio", "debito", "pef")) {
        return responderSinalVital(TipoSinalVital.DEBITO_EXPIRATORIO, dados.sinaisVitais, agora, fuso, formatoDataHora)
    }

    // Tomas de hoje
    if (contemAlgum(texto, "hoje", "toma", "tomas", "para tomar")) {
        return responderTomasHoje(tomasAtivas, nomesMed, agora, formatoHora)
    }

    // Exames com jejum
    if (contemAlgum(texto, "jejum")) {
        val comJejum = dados.exames
            .filter {
                it.estado == "agendado" &&
                    (it.dataHora?.toDate()?.time ?: 0L) >= agora &&
                    (normalizar(it.preparacao.orEmpty()).contains("jejum") ||
                        normalizar(it.preparacaoSimplificada.orEmpty()).contains("jejum"))
            }
            .sortedBy { it.dataHora?.toDate()?.time }
        if (comJejum.isEmpty()) {
            return RespostaAssistente("Não tem exames futuros com indicação de jejum registada.", AtalhoAssistente.EXAMES)
        }
        val linhas = comJejum.take(5).joinToString("\n") { exame ->
            val data = exame.dataHora?.toDate()?.let { formatoDataCompleta.format(it) } ?: "Sem data"
            val textoPrep = exame.preparacaoSimplificada?.takeIf { it.isNotBlank() } ?: exame.preparacao.orEmpty()
            "• ${exame.nome ?: "Exame"} — $data\n  $textoPrep"
        }
        return RespostaAssistente("Exames futuros com jejum (${comJejum.size}):\n$linhas", AtalhoAssistente.EXAMES)
    }

    // Exames
    if (contemAlgum(texto, "exame", "exames", "consulta", "consultas", "preparacao")) {
        val proximos = dados.exames
            .filter { it.estado == "agendado" && (it.dataHora?.toDate()?.time ?: 0L) >= agora }
            .sortedBy { it.dataHora?.toDate()?.time }
        if (proximos.isEmpty()) {
            return RespostaAssistente("Não tem exames futuros agendados.", AtalhoAssistente.EXAMES)
        }
        val linhas = proximos.take(5).joinToString("\n") { exame ->
            val data = exame.dataHora?.toDate()?.let { formatoDataCompleta.format(it) } ?: "Sem data"
            val local = exame.local?.takeIf { it.isNotBlank() }?.let { "\n  Local: $it" } ?: ""
            val prepTexto = exame.preparacaoSimplificada?.takeIf { it.isNotBlank() } ?: exame.preparacao
            val prep = prepTexto?.takeIf { it.isNotBlank() }?.let { "\n  Preparação: $it" } ?: ""
            "• ${exame.nome ?: "Exame"} — $data$local$prep"
        }
        return RespostaAssistente("Próximos exames (${proximos.size}):\n$linhas", AtalhoAssistente.EXAMES)
    }

    // Previsão de duração do stock
    if (contemAlgum(texto, "quando acaba", "quantos dias", "dura o stock", "duracao do stock")) {
        val horariosPorId = dados.medicamentos.associate { it.id to consumoDiario(it) }
        val previsoes = dados.stock.mapNotNull { item ->
            val disponivel = item.disponivel ?: return@mapNotNull null
            val porDia = horariosPorId[item.id] ?: 0.0
            if (porDia <= 0) return@mapNotNull null
            val dias = (disponivel / porDia).toLong()
            val rotuloDias = when (dias) {
                0L -> "menos de 1 dia"
                1L -> "~1 dia"
                else -> "~$dias dias"
            }
            "• ${item.nome}: $disponivel doses ($rotuloDias, média de ${String.format(Locale.ROOT, "%.2f", porDia)}/dia)"
        }
        if (previsoes.isEmpty()) {
            return RespostaAssistente(
                "Não há medicamentos com stock e horários diários configurados para calcular a duração.",
                AtalhoAssistente.STOCK
            )
        }
        return RespostaAssistente("Estimativa de duração do stock:\n${previsoes.joinToString("\n")}", AtalhoAssistente.STOCK)
    }

    // Stock
    if (contemAlgum(texto, "stock", "estoque", "acabar", "repor", "comprimido", "comprimidos", "dose", "doses")) {
        if (dados.stock.isEmpty()) {
            return RespostaAssistente("Ainda não tem medicamentos com stock registado.", AtalhoAssistente.STOCK)
        }
        val repor = dados.stock.filter { it.repor }
        val registados = dados.stock.filter { it.disponivel != null }
        val textoResp = when {
            repor.isNotEmpty() -> {
                val linhas = repor.joinToString("\n") {
                    val d = it.disponivel ?: 0L
                    "• ${it.nome}: ${if (d == 1L) "1 dose" else "$d doses"} (limite: ${it.limite})"
                }
                "Medicamentos com stock baixo (${repor.size}):\n$linhas"
            }
            registados.isEmpty() -> "Ainda não registou a quantidade disponível dos seus medicamentos."
            else -> {
                val linhas = registados.take(6).joinToString("\n") {
                    val d = it.disponivel ?: 0L
                    "• ${it.nome}: ${if (d == 1L) "1 dose" else "$d doses"}"
                }
                "Todo o stock registado está acima do limite de alerta:\n$linhas"
            }
        }
        return RespostaAssistente(textoResp, AtalhoAssistente.STOCK)
    }

    // Receitas
    if (contemAlgum(texto, "receita", "receitas", "validade", "expirar", "expirada", "renovar", "renovacao")) {
        val hojeLocal = diaLocalDe(agora, fuso)
        val comProblema = dados.receitas.filter {
            val e = estadoReceita(it.validade, hojeLocal)
            e == ValidadeReceita.EXPIRADA || e == ValidadeReceita.A_EXPIRAR
        }
        val registadas = dados.receitas.filter { it.validade != null }
        val textoResp = when {
            comProblema.isNotEmpty() -> {
                val linhas = comProblema.joinToString("\n") { r ->
                    val estado = if (estadoReceita(r.validade, hojeLocal) == ValidadeReceita.EXPIRADA) "expirada" else "a expirar"
                    "• ${r.nome} — $estado (${formatarDataReceita(r.validade!!)})"
                }
                "Receitas a precisar de atenção (${comProblema.size}):\n$linhas"
            }
            registadas.isEmpty() -> "Ainda não registou a validade de nenhuma receita."
            else -> {
                val linhas = registadas.take(6).joinToString("\n") {
                    "• ${it.nome} — válida até ${formatarDataReceita(it.validade!!)}"
                }
                "Todas as receitas registadas estão válidas:\n$linhas"
            }
        }
        return RespostaAssistente(textoResp, AtalhoAssistente.RECEITAS)
    }

    // Adesão / estatísticas
    if (contemAlgum(texto, "adesao", "estatistica", "estatisticas", "progresso", "percentagem", "desempenho")) {
        val periodo = when {
            contemAlgum(texto, "trimestre", "90") -> PeriodoAdesao.TRIMESTRE
            contemAlgum(texto, "mes", "30") -> PeriodoAdesao.MES
            else -> PeriodoAdesao.SEMANA
        }
        val resumo = resumirAdesao(dados.tomas, periodo, agora, fuso)
        val pct = resumo.adesao?.let { NumberFormat.getPercentInstance(Locale.forLanguageTag("pt-PT")).format(it) }
        val textoResp = if (resumo.total == 0 || pct == null) {
            "Sem tomas previstas nos últimos ${periodo.dias} dias."
        } else {
            "Adesão nos últimos ${periodo.dias} dias: $pct\n" +
                "• Tomadas: ${resumo.tomadas}\n" +
                "• Não tomadas: ${resumo.naoTomadas}\n" +
                "• Sem registo: ${resumo.semRegisto}"
        }
        return RespostaAssistente(textoResp, AtalhoAssistente.ESTATISTICAS)
    }

    // Alertas e notificações
    if (contemAlgum(texto, "alerta", "alertas", "lembrete", "lembretes", "notificacao", "notificacoes", "aviso", "avisos")) {
        val naoLidos = dados.alertas.filter { !it.lida }
        if (naoLidos.isEmpty()) {
            return RespostaAssistente("Não tem alertas por ler neste momento.", AtalhoAssistente.ALERTAS)
        }
        val linhas = naoLidos.take(4).joinToString("\n") { "• ${it.mensagem}" }
        val extra = if (naoLidos.size > 4) "\n… e mais ${naoLidos.size - 4}." else ""
        return RespostaAssistente(
            "Tem ${if (naoLidos.size == 1) "1 alerta" else "${naoLidos.size} alertas"} por ler:\n$linhas$extra",
            AtalhoAssistente.ALERTAS
        )
    }

    // Lista geral de medicamentos
    if (contemAlgum(texto, "medicamento", "medicamentos", "remedio", "remedios", "medicacao", "lista")) {
        val ativos = dados.medicamentos.filter { it.ativo }
        if (ativos.isEmpty()) {
            return RespostaAssistente("Ainda não tem medicamentos ativos registados.", AtalhoAssistente.MEDICAMENTOS)
        }
        val linhas = ativos.joinToString("\n") { med ->
            val detalhe = listOfNotNull(
                med.dosagem.takeIf { it.isNotBlank() },
                horarioAssistente(med)
            ).joinToString(" · ")
            if (detalhe.isBlank()) "• ${med.nome}" else "• ${med.nome} ($detalhe)"
        }
        return RespostaAssistente(
            "Medicamentos ativos (${ativos.size}):\n$linhas",
            AtalhoAssistente.MEDICAMENTOS
        )
    }

    return RespostaAssistente(
        texto = "Não percebi bem essa pergunta, mas posso consultar rapidamente os seus dados.\n" +
            "Experimente perguntar sobre:\n" +
            "• Tomas de hoje ou de amanhã\n" +
            "• Próxima toma ou um medicamento específico\n" +
            "• Próximos exames e preparação\n" +
            "• Stock baixo, receitas, alertas ou adesão",
        reconhecida = false
    )
}

internal fun perguntaPassosHoje(pergunta: String): Boolean {
    val termos = normalizarBuscaAssistente(pergunta).split(" ")
    val termosExcluidos = setOf(
        "ontem", "semana", "mes", "amanha", "dias",
        "alterar", "mudar", "definir", "atualizar", "define", "muda", "altera",
        "recomendado", "recomendados", "beneficios", "idosos", "idoso", "saudavel", "devo"
    )
    return "passos" in termos && termos.none {
        it in termosExcluidos || it.any(Char::isDigit)
    } && !ehPerguntaClinicaRestrita(pergunta)
}

internal fun resumoPassosHoje(passos: Long, objetivo: Int): String {
    val total = pt.upcacare.app.ui.saude.formatarNumeroPassos(passos)
    val meta = pt.upcacare.app.ui.saude.formatarNumeroPassos(objetivo.toLong())
    val falta = objetivo - passos
    val progresso = when {
        falta <= 0 -> "Já atingiu a meta!"
        falta == 1L -> "Falta 1 passo."
        else -> "Faltam ${pt.upcacare.app.ui.saude.formatarNumeroPassos(falta)} passos."
    }
    return "Hoje deu $total ${if (passos == 1L) "passo" else "passos"}. Meta diária: $meta. $progresso"
}

internal fun consumoDiario(med: Medicamento): Double = when {
    med.horariosPorDia.isNotEmpty() -> med.horariosPorDia.values.sumOf { it.size } / 7.0
    med.diasSemana.isNotEmpty() -> med.horarios.size * med.diasSemana.size / 7.0
    else -> med.horarios.size.toDouble() / med.intervaloDias.coerceAtLeast(1)
}

private fun horarioAssistente(med: Medicamento): String? {
    val regra = pt.upcacare.app.ui.medicamentos.formatarResumoAgendaMedicamento(med)
    if (med.horariosPorDia.isNotEmpty()) return regra
    return med.horarios.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let {
        listOfNotNull(it, regra).joinToString(" · ")
    }
}

internal fun construirContextoAssistente(
    dados: DadosAssistente,
    agora: Long = System.currentTimeMillis(),
    fuso: TimeZone = TimeZone.getDefault()
): String {
    val localePt = Locale.forLanguageTag("pt-PT")
    val formatoHora = SimpleDateFormat("HH:mm", localePt).apply { timeZone = fuso }
    val formatoDataHora = SimpleDateFormat("dd/MM/yyyy HH:mm", localePt).apply { timeZone = fuso }
    val nomesMed = dados.medicamentos.associate { it.id to it.nome }
    val tomasAtivas = dados.tomas.filter {
        it.estado != "cancelada" && it.prevista != null && nomesMed.containsKey(it.medicamentoId)
    }

    val linhas = mutableListOf<String>()
    linhas += "Data e hora atual: ${formatoDataHora.format(Date(agora))}"
    dados.nome?.takeIf { it.isNotBlank() }?.let { linhas += "Utente: $it" }
    if (dados.doencasCronicas.isNotEmpty()) {
        linhas += "Doenças crónicas: ${dados.doencasCronicas.joinToString(", ")}"
    }

    val ativos = dados.medicamentos.filter { it.ativo }
    if (ativos.isEmpty()) {
        linhas += "Medicamentos ativos: nenhum."
    } else {
        linhas += "Medicamentos ativos (${ativos.size}):"
        ativos.take(20).forEach { med ->
            val detalhes = listOfNotNull(
                med.dosagem.takeIf { it.isNotBlank() },
                med.principioAtivo.takeIf { it.isNotBlank() }?.let { "princípio ativo: $it" },
                med.frequencia.takeIf { it.isNotBlank() },
                horarioAssistente(med)?.let { "horários: $it" }
            ).joinToString("; ")
            linhas += if (detalhes.isBlank()) "- ${med.nome}" else "- ${med.nome} ($detalhes)"
        }
    }

    val hoje = chaveDoDia(agora)
    val tomasHoje = tomasAtivas.filter { chaveDoDia(it.prevista!!) == hoje }.sortedBy { it.prevista }
    if (tomasHoje.isEmpty()) {
        linhas += "Tomas de hoje: nenhuma prevista."
    } else {
        linhas += "Tomas de hoje (${tomasHoje.size}):"
        tomasHoje.take(15).forEach { toma ->
            val estado = when {
                toma.estado == "realizada" -> "tomada"
                toma.estado == "nao_realizada" || (toma.estado == "pendente" && toma.prevista!! < agora) -> "não tomada"
                toma.estado == "pendente" && toma.adiada -> "adiada"
                else -> "por confirmar"
            }
            linhas += "- ${formatoHora.format(Date(toma.prevista!!))} ${nomesMed.getValue(toma.medicamentoId)} [$estado]"
        }
    }

    val calAmanha = Calendar.getInstance(fuso).apply {
        timeInMillis = agora
        add(Calendar.DAY_OF_MONTH, 1)
    }
    val chaveAmanha = chaveDoDia(calAmanha.timeInMillis)
    val tomasAmanha = tomasAtivas.filter { chaveDoDia(it.prevista!!) == chaveAmanha }.sortedBy { it.prevista }
    if (tomasAmanha.isNotEmpty()) {
        linhas += "Tomas de amanhã (${tomasAmanha.size}):"
        tomasAmanha.take(10).forEach { toma ->
            linhas += "- ${formatoHora.format(Date(toma.prevista!!))} ${nomesMed.getValue(toma.medicamentoId)}"
        }
    }

    val proximosExames = dados.exames
        .filter { it.estado == "agendado" && (it.dataHora?.toDate()?.time ?: 0L) >= agora }
        .sortedBy { it.dataHora?.toDate()?.time }
    if (proximosExames.isEmpty()) {
        linhas += "Próximos exames: nenhum agendado."
    } else {
        linhas += "Próximos exames (${proximosExames.size}):"
        proximosExames.take(6).forEach { exame ->
            val data = exame.dataHora?.toDate()?.let { formatoDataHora.format(it) } ?: "sem data"
            val local = exame.local?.takeIf { it.isNotBlank() }?.let { " | Local: $it" } ?: ""
            val prep = (exame.preparacaoSimplificada?.takeIf { it.isNotBlank() } ?: exame.preparacao)
                ?.takeIf { it.isNotBlank() }
                ?.replace('\n', ' ')
                ?.take(220)
                ?.let { " | Preparação: $it" }
                ?: ""
            linhas += "- ${exame.nome ?: "Exame"} em $data$local$prep"
        }
    }

    val stockRegistado = dados.stock.filter { it.disponivel != null }
    if (stockRegistado.isNotEmpty()) {
        val horariosPorId = dados.medicamentos.associate { it.id to consumoDiario(it) }
        linhas += "Stock:"
        stockRegistado.take(15).forEach { item ->
            val disp = item.disponivel ?: 0L
            val porDia = horariosPorId[item.id] ?: 0.0
            val duracao = if (porDia > 0) ", ~${(disp / porDia).toLong()} dias" else ""
            val alerta = if (item.repor) " [STOCK BAIXO, limite ${item.limite}]" else ""
            linhas += "- ${item.nome}: $disp doses$duracao$alerta"
        }
    }

    val hojeLocal = diaLocalDe(agora, fuso)
    val receitasRegistadas = dados.receitas.filter { it.validade != null }
    if (receitasRegistadas.isNotEmpty()) {
        linhas += "Receitas:"
        receitasRegistadas.take(15).forEach { r ->
            val estado = when (estadoReceita(r.validade, hojeLocal)) {
                ValidadeReceita.EXPIRADA -> "expirada"
                ValidadeReceita.A_EXPIRAR -> "a expirar"
                else -> "válida"
            }
            linhas += "- ${r.nome}: $estado (${formatarDataReceita(r.validade!!)})"
        }
    }

    val naoLidos = dados.alertas.filter { !it.lida }
    if (naoLidos.isNotEmpty()) {
        linhas += "Alertas por ler (${naoLidos.size}):"
        naoLidos.take(6).forEach { linhas += "- ${it.mensagem}" }
    }

    val resumo7d = resumirAdesao(dados.tomas, PeriodoAdesao.SEMANA, agora, fuso)
    resumo7d.adesao?.let { taxa ->
        val pct = NumberFormat.getPercentInstance(localePt).format(taxa)
        linhas += "Adesão (últimos 7 dias): $pct (${resumo7d.tomadas} tomadas, ${resumo7d.naoTomadas} não tomadas, ${resumo7d.semRegisto} sem registo)"
    }

    if (dados.sinaisVitais.isNotEmpty()) {
        val tiposPresentes = TipoSinalVital.entries.mapNotNull { tipo ->
            val doTipo = dados.sinaisVitais.filter { it.tipo == tipo }
            if (doTipo.isEmpty()) null else tipo to doTipo
        }
        if (tiposPresentes.isNotEmpty()) {
            linhas += "Sinais vitais:"
            tiposPresentes.forEach { (tipo, doTipo) ->
                val ultimo = doTipo.maxByOrNull { it.dataHora } ?: return@forEach
                val nivel = classificarSinal(ultimo)?.rotulo?.let { ", $it" }.orEmpty()
                val momento = ultimo.momento?.takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()
                val dataUltimo = formatoDataHora.format(Date(ultimo.dataHora))
                val media7d = calcularMediaSinais(
                    filtrarSinaisPorPeriodo(doTipo, tipo, PeriodoSinais.SETE_DIAS, agora, fuso)
                )?.let { "; média 7d: ${formatarMediaSinal(tipo, it)}" }.orEmpty()
                linhas += "- ${tipo.rotulo}: último ${formatarValorSinal(ultimo)} ($dataUltimo$nivel$momento)$media7d"
            }
        }
    }

    return linhas.joinToString("\n").take(5800)
}

private fun procurarMedicamento(textoNormalizado: String, medicamentos: List<Medicamento>): Medicamento? =
    medicamentos
        .sortedByDescending { it.nome.length }
        .firstOrNull { med ->
            val nome = normalizar(med.nome)
            val principio = normalizar(med.principioAtivo)
            (nome.length >= 3 && textoNormalizado.contains(nome)) ||
                (principio.length >= 4 && textoNormalizado.contains(principio))
        }

private fun responderTomasHoje(
    tomasAtivas: List<Toma>,
    nomesMed: Map<String, String>,
    agora: Long,
    formatoHora: SimpleDateFormat
): RespostaAssistente {
    val hoje = chaveDoDia(agora)
    val tomasHoje = tomasAtivas.filter { chaveDoDia(it.prevista!!) == hoje }.sortedBy { it.prevista }
    if (tomasHoje.isEmpty()) {
        return RespostaAssistente("Não tem tomas previstas para hoje.", AtalhoAssistente.MEDICAMENTOS)
    }
    val feitas = tomasHoje.count { it.estado == "realizada" }
    val linhas = tomasHoje.take(10).joinToString("\n") { toma ->
        val hora = formatoHora.format(Date(toma.prevista!!))
        val estado = when {
            toma.estado == "realizada" -> "tomada"
            toma.estado == "nao_realizada" || (toma.estado == "pendente" && toma.prevista < agora) -> "não tomada"
            toma.estado == "pendente" && toma.adiada -> "adiada"
            else -> "por confirmar"
        }
        "• $hora — ${nomesMed.getValue(toma.medicamentoId)} ($estado)"
    }
    return RespostaAssistente(
        "Tomas de hoje: $feitas de ${tomasHoje.size} tomadas.\n$linhas",
        AtalhoAssistente.MEDICAMENTOS
    )
}

private fun responderMedicamento(
    med: Medicamento,
    tomasAtivas: List<Toma>,
    stock: List<StockMedicamento>,
    receitas: List<ReceitaMedicamento>,
    agora: Long,
    fuso: TimeZone,
    diaRelativo: (Long) -> String
): RespostaAssistente {
    val partes = mutableListOf(med.nome)
    if (med.principioAtivo.isNotBlank()) partes += "Princípio ativo: ${med.principioAtivo}"
    if (med.dosagem.isNotBlank()) partes += "Dosagem: ${med.dosagem}"
    if (med.frequencia.isNotBlank()) partes += "Frequência: ${med.frequencia}"
    if (med.horarios.isNotEmpty()) partes += "Horários: ${horarioAssistente(med)}"

    val proxima = tomasAtivas
        .filter { it.medicamentoId == med.id && it.estado == "pendente" && it.prevista!! >= agora }
        .minByOrNull { it.prevista!! }
    partes += if (proxima != null) "Próxima toma: ${diaRelativo(proxima.prevista!!)}"
    else "Próxima toma: sem tomas futuras agendadas"

    stock.firstOrNull { it.id == med.id }?.disponivel?.let { disp ->
        val aviso = if (disp <= (stock.first { it.id == med.id }.limite)) " (repor stock)" else ""
        partes += "Stock: ${if (disp == 1L) "1 dose" else "$disp doses"}$aviso"
    }

    receitas.firstOrNull { it.id == med.id }?.validade?.let { valMs ->
        val aviso = when (estadoReceita(valMs, diaLocalDe(agora, fuso))) {
            ValidadeReceita.EXPIRADA -> " (expirada)"
            ValidadeReceita.A_EXPIRAR -> " (a expirar)"
            else -> ""
        }
        partes += "Receita válida até ${formatarDataReceita(valMs)}$aviso"
    }

    return RespostaAssistente(partes.joinToString("\n"), AtalhoAssistente.MEDICAMENTOS)
}

private fun responderResumoGeral(
    dados: DadosAssistente,
    tomasAtivas: List<Toma>,
    nomesMed: Map<String, String>,
    agora: Long,
    fuso: TimeZone,
    formatoHora: SimpleDateFormat,
    formatoDataHora: SimpleDateFormat
): RespostaAssistente {
    val hoje = chaveDoDia(agora)
    val tomasHoje = tomasAtivas.filter { chaveDoDia(it.prevista!!) == hoje }
    val feitas = tomasHoje.count { it.estado == "realizada" }
    val proxima = tomasAtivas.filter { it.estado == "pendente" && it.prevista!! >= agora }.minByOrNull { it.prevista!! }
    val proximoExame = dados.exames
        .filter { it.estado == "agendado" && (it.dataHora?.toDate()?.time ?: 0L) >= agora }
        .minByOrNull { it.dataHora?.toDate()?.time ?: Long.MAX_VALUE }
    val alertasNaoLidos = dados.alertas.count { !it.lida }
    val stockBaixo = dados.stock.count { it.repor }
    val hojeLocal = diaLocalDe(agora, fuso)
    val receitasAtencao = dados.receitas.count {
        val e = estadoReceita(it.validade, hojeLocal)
        e == ValidadeReceita.EXPIRADA || e == ValidadeReceita.A_EXPIRAR
    }
    val adesaoSemana = resumirAdesao(dados.tomas, PeriodoAdesao.SEMANA, agora, fuso).adesao?.let {
        NumberFormat.getPercentInstance(Locale.forLanguageTag("pt-PT")).format(it)
    }

    val linhas = mutableListOf<String>()
    linhas += "Resumo da sua área de saúde:"
    linhas += if (tomasHoje.isEmpty()) "• Tomas de hoje: nenhuma prevista"
    else "• Tomas de hoje: $feitas de ${tomasHoje.size} tomadas"
    proxima?.let {
        linhas += "• Próxima toma: ${nomesMed.getValue(it.medicamentoId)} às ${formatoHora.format(Date(it.prevista!!))}"
    }
    proximoExame?.let {
        val data = it.dataHora?.toDate()?.let { d -> formatoDataHora.format(d) } ?: ""
        linhas += "• Próximo exame: ${it.nome ?: "Exame"}${if (data.isNotBlank()) " ($data)" else ""}"
    }
    linhas += "• Alertas por ler: $alertasNaoLidos"
    if (stockBaixo > 0) linhas += "• Stock baixo: $stockBaixo medicamento(s)"
    if (receitasAtencao > 0) linhas += "• Receitas a expirar/expiradas: $receitasAtencao"
    if (adesaoSemana != null) linhas += "• Adesão (7 dias): $adesaoSemana"
    if (dados.doencasCronicas.isNotEmpty()) {
        linhas += "• Doenças crónicas: ${dados.doencasCronicas.joinToString(", ")}"
    }
    dados.sinaisVitais.maxByOrNull { it.dataHora }?.let { ultimo ->
        linhas += "• Último sinal vital: ${ultimo.tipo.rotulo} — ${formatarValorSinal(ultimo)}"
    }

    return RespostaAssistente(linhas.joinToString("\n"))
}

private fun responderSinalVital(
    tipo: TipoSinalVital,
    sinais: List<RegistoSinalVital>,
    agora: Long,
    fuso: TimeZone,
    formatoDataHora: SimpleDateFormat
): RespostaAssistente {
    val doTipo = sinais.filter { it.tipo == tipo }
    val ultimo = doTipo.maxByOrNull { it.dataHora }
        ?: return RespostaAssistente(
            "Ainda não tem registos de ${tipo.rotulo.lowercase()}.",
            AtalhoAssistente.SINAIS_VITAIS
        )

    val nivel = classificarSinal(ultimo)?.rotulo?.let { " ($it)" }.orEmpty()
    val momentoTexto = ultimo.momento?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
    val partes = mutableListOf(
        "${tipo.rotulo}: último registo ${formatarValorSinal(ultimo)}$nivel$momentoTexto em ${formatoDataHora.format(Date(ultimo.dataHora))}."
    )
    val seteDias = filtrarSinaisPorPeriodo(doTipo, tipo, PeriodoSinais.SETE_DIAS, agora, fuso)
    calcularMediaSinais(seteDias)?.takeIf { it.contagem > 1 }?.let { media ->
        partes += "Média dos últimos 7 dias (${media.contagem} medições): ${formatarMediaSinal(tipo, media)}."
    }
    if (ultimo.nota.isNotBlank()) {
        partes += "Nota: ${ultimo.nota}"
    }
    partes += "Valores meramente informativos; não substituem avaliação médica."
    return RespostaAssistente(partes.joinToString("\n"), AtalhoAssistente.SINAIS_VITAIS)
}

private fun responderResumoSinaisVitais(
    sinais: List<RegistoSinalVital>,
    agora: Long,
    fuso: TimeZone,
    formatoDataHora: SimpleDateFormat
): RespostaAssistente {
    if (sinais.isEmpty()) {
        return RespostaAssistente("Ainda não tem sinais vitais registados.", AtalhoAssistente.SINAIS_VITAIS)
    }
    val linhas = TipoSinalVital.entries.mapNotNull { tipo ->
        val doTipo = sinais.filter { it.tipo == tipo }
        val ultimo = doTipo.maxByOrNull { it.dataHora } ?: return@mapNotNull null
        val nivel = classificarSinal(ultimo)?.rotulo?.let { " ($it)" }.orEmpty()
        val media7d = calcularMediaSinais(
            filtrarSinaisPorPeriodo(doTipo, tipo, PeriodoSinais.SETE_DIAS, agora, fuso)
        )?.takeIf { it.contagem > 1 }?.let { " · média 7d: ${formatarMediaSinal(tipo, it)}" }.orEmpty()
        "• ${tipo.rotulo}: ${formatarValorSinal(ultimo)}$nivel — ${formatoDataHora.format(Date(ultimo.dataHora))}$media7d"
    }
    return RespostaAssistente(
        "Últimos sinais vitais registados:\n${linhas.joinToString("\n")}\n\nValores meramente informativos.",
        AtalhoAssistente.SINAIS_VITAIS
    )
}
