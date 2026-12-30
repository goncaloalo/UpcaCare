package pt.upcacare.app.ui.assistente

import android.content.Context
import com.google.firebase.Timestamp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import pt.upcacare.app.models.Exame
import pt.upcacare.app.models.ORIGEM_PREPARACAO_CATALOGO
import pt.upcacare.app.models.ORIGEM_PREPARACAO_MANUAL
import pt.upcacare.app.repositories.AtualizarTomasWorker
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.LembretesExames
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.NotificacoesRepository
import pt.upcacare.app.repositories.ResultWrapper
import pt.upcacare.app.repositories.Toma
import pt.upcacare.app.repositories.TomaAcoes
import pt.upcacare.app.repositories.encontrarDuplicado
import pt.upcacare.app.ui.cronic.DoencaCronica
import pt.upcacare.app.ui.cronic.DoencasCronicasRepository
import pt.upcacare.app.ui.cronic.nomesDoencasCronicas
import pt.upcacare.app.ui.cronic.normalizarIdsDoencas
import pt.upcacare.app.ui.exames.encontrarExameCatalogo
import pt.upcacare.app.ui.medicamentos.DIAS_SEMANA_AGENDA
import pt.upcacare.app.ui.medicamentos.ModoAgenda
import pt.upcacare.app.ui.medicamentos.adicionarDias
import pt.upcacare.app.ui.medicamentos.gerarRotuloFrequencia
import pt.upcacare.app.ui.medicamentos.inicioDoDiaLocal
import pt.upcacare.app.ui.saude.OBJETIVO_PASSOS_MAX
import pt.upcacare.app.ui.saude.OBJETIVO_PASSOS_MIN
import pt.upcacare.app.ui.saude.formatarNumeroPassos
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.SinaisVitaisRepository
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.sinais.formatarValorSinal
import pt.upcacare.app.ui.sinais.validarRegistoSinal
import pt.upcacare.app.ui.stock.ReceitasRepository
import pt.upcacare.app.ui.stock.StockRepository
import pt.upcacare.app.ui.stock.lerDataReceita
import pt.upcacare.app.ui.theme.EscalaTexto
import pt.upcacare.app.ui.theme.ModoTema
import pt.upcacare.app.ui.theme.PreferenciasAparencia
import pt.upcacare.app.widget.WidgetPassos
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class ResultadoAcaoAssistente(
    val sucesso: Boolean,
    val resumo: String,
    val abrirEcra: AtalhoAssistente? = null
)

sealed interface AcaoAssistente {
    data class RegistarSinalVital(
        val tipo: TipoSinalVital,
        val valorPrincipal: Double,
        val valorSecundario: Double?,
        val pulso: Int?,
        val nota: String,
        val momento: String? = null
    ) : AcaoAssistente

    data class AdicionarMedicamento(
        val nome: String,
        val principioAtivo: String,
        val dosagem: String,
        val horarios: List<String>,
        val diasSemana: List<Int>,
        val intervaloDias: Int,
        val duracaoDias: Int?,
        val sos: Boolean
    ) : AcaoAssistente

    data class RegistarToma(
        val medicamentoNome: String?,
        val realizada: Boolean
    ) : AcaoAssistente

    data class AdiarToma(
        val medicamentoNome: String?,
        val minutos: Int?,
        val hora: String?
    ) : AcaoAssistente

    data class AdicionarExame(
        val nome: String,
        val data: String,
        val hora: String,
        val local: String,
        val preparacao: String
    ) : AcaoAssistente

    data class AtualizarStock(
        val medicamentoNome: String,
        val quantidade: Long,
        val limite: Long?
    ) : AcaoAssistente

    data class AtualizarReceita(
        val medicamentoNome: String,
        val validade: String
    ) : AcaoAssistente

    data object MarcarAlertasLidos : AcaoAssistente

    data class DefinirTema(val tema: ModoTema) : AcaoAssistente

    data class DefinirEscalaTexto(val escala: EscalaTexto) : AcaoAssistente

    data class DefinirObjetivoPassos(val objetivo: Int) : AcaoAssistente

    data class AtualizarDoencasCronicas(
        val adicionar: List<String>,
        val remover: List<String>
    ) : AcaoAssistente

    data class AbrirEcra(val ecra: AtalhoAssistente) : AcaoAssistente
}

private val REGEX_HORA = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

internal fun normalizarBuscaAssistente(texto: String): String =
    Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

internal fun extrairAcoesAssistente(raw: Any?): List<AcaoAssistente> {
    val lista = raw as? List<*> ?: return emptyList()
    return lista.take(5).mapNotNull { item ->
        val mapa = item as? Map<*, *> ?: return@mapNotNull null
        val tipo = (mapa["tipo"] as? String)?.trim()?.uppercase(Locale.ROOT) ?: return@mapNotNull null
        when (tipo) {
            "REGISTAR_SINAL_VITAL" -> {
                val sinalTipo = TipoSinalVital.deChave(mapa["sinalTipo"] as? String) ?: return@mapNotNull null
                val valorPrincipal = (mapa["valorPrincipal"] as? Number)?.toDouble() ?: return@mapNotNull null
                val valorSecundario = (mapa["valorSecundario"] as? Number)?.toDouble()
                if (sinalTipo == TipoSinalVital.TENSAO_ARTERIAL && valorSecundario == null) return@mapNotNull null
                val pulso = (mapa["pulso"] as? Number)?.toInt()
                val nota = (mapa["nota"] as? String)?.trim().orEmpty().take(200)
                val momento = if (sinalTipo == TipoSinalVital.GLICEMIA) {
                    (mapa["momento"] as? String)?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
                } else {
                    null
                }
                AcaoAssistente.RegistarSinalVital(sinalTipo, valorPrincipal, valorSecundario, pulso, nota, momento)
            }
            "ADICIONAR_MEDICAMENTO" -> {
                val nome = (mapa["nome"] as? String)?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                val sos = mapa["sos"] as? Boolean ?: false
                val horariosBrutos = mapa["horarios"] as? List<*>
                val horariosValidados = horariosBrutos?.mapNotNull { (it as? String)?.trim()?.takeIf(REGEX_HORA::matches) }
                val horarios = horariosValidados?.distinct()?.sorted().orEmpty()
                if (!sos && (horariosBrutos == null || horarios.isEmpty() || horariosValidados?.size != horariosBrutos.size)) {
                    return@mapNotNull null
                }
                val diasBrutos = mapa["diasSemana"] as? List<*>
                val diasValidados = diasBrutos?.mapNotNull { (it as? Number)?.toInt()?.takeIf { d -> d in 1..7 } }
                val diasSemana = diasValidados?.distinct()?.sorted().orEmpty()
                val intervalo = (mapa["intervaloDias"] as? Number)?.toInt()?.takeIf { it in 2..90 } ?: 1
                if (!sos && ((diasBrutos != null && diasValidados?.size != diasBrutos.size) ||
                        (diasSemana.isNotEmpty() && intervalo > 1))) return@mapNotNull null
                val duracao = (mapa["duracaoDias"] as? Number)?.toInt()?.takeIf { it in 1..365 }
                AcaoAssistente.AdicionarMedicamento(
                    nome = nome,
                    principioAtivo = (mapa["principioAtivo"] as? String)?.trim().orEmpty().take(160),
                    dosagem = (mapa["dosagem"] as? String)?.trim().orEmpty().take(120),
                    horarios = if (sos) emptyList() else horarios,
                    diasSemana = diasSemana,
                    intervaloDias = intervalo,
                    duracaoDias = duracao,
                    sos = sos
                )
            }
            "REGISTAR_TOMA" -> {
                val realizada = mapa["realizada"] as? Boolean ?: return@mapNotNull null
                val nomeMed = (mapa["medicamentoNome"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                AcaoAssistente.RegistarToma(nomeMed, realizada)
            }
            "ADIAR_TOMA" -> {
                val nomeMed = (mapa["medicamentoNome"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                val minutos = (mapa["minutos"] as? Number)?.toInt()
                    ?.takeIf { min -> TomaAcoes.OPCOES_ADIAR.any { it.first == min } }
                val hora = (mapa["hora"] as? String)?.trim()?.takeIf(REGEX_HORA::matches)
                if (minutos == null && hora == null) return@mapNotNull null
                AcaoAssistente.AdiarToma(nomeMed, minutos, hora)
            }
            "ADICIONAR_EXAME" -> {
                val nome = (mapa["nome"] as? String)?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                val data = (mapa["data"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val hora = (mapa["hora"] as? String)?.trim()?.takeIf(REGEX_HORA::matches) ?: return@mapNotNull null
                AcaoAssistente.AdicionarExame(
                    nome = nome,
                    data = data,
                    hora = hora,
                    local = (mapa["local"] as? String)?.trim().orEmpty().take(160),
                    preparacao = (mapa["preparacao"] as? String)?.trim().orEmpty().take(1000)
                )
            }
            "ATUALIZAR_STOCK" -> {
                val medNome = (mapa["medicamentoNome"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                val qtd = (mapa["quantidade"] as? Number)?.toLong()?.takeIf { it in 0L..10_000L }
                    ?: return@mapNotNull null
                val lim = (mapa["limite"] as? Number)?.toLong()?.takeIf { it in 0L..1_000L }
                AcaoAssistente.AtualizarStock(medNome, qtd, lim)
            }
            "ATUALIZAR_RECEITA" -> {
                val medNome = (mapa["medicamentoNome"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                val validade = (mapa["validade"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                AcaoAssistente.AtualizarReceita(medNome, validade)
            }
            "MARCAR_ALERTAS_LIDOS" -> AcaoAssistente.MarcarAlertasLidos
            "DEFINIR_TEMA" -> {
                val nomeTema = (mapa["tema"] as? String)?.trim()?.uppercase(Locale.ROOT)
                val tema = ModoTema.entries.firstOrNull { it.name == nomeTema } ?: return@mapNotNull null
                AcaoAssistente.DefinirTema(tema)
            }
            "DEFINIR_ESCALA_TEXTO" -> {
                val nomeEscala = (mapa["escalaTexto"] as? String)?.trim()?.uppercase(Locale.ROOT)
                val escala = EscalaTexto.entries.firstOrNull { it.name == nomeEscala } ?: return@mapNotNull null
                AcaoAssistente.DefinirEscalaTexto(escala)
            }
            "DEFINIR_OBJETIVO_PASSOS" -> {
                val obj = (mapa["objetivoPassos"] as? Number)?.toInt()
                    ?.takeIf { it in OBJETIVO_PASSOS_MIN..OBJETIVO_PASSOS_MAX }
                    ?: return@mapNotNull null
                AcaoAssistente.DefinirObjetivoPassos(obj)
            }
            "ATUALIZAR_DOENCAS_CRONICAS" -> {
                fun lerDoencas(rawLista: Any?): List<String>? {
                    if (rawLista == null) return emptyList()
                    val lista = rawLista as? List<*> ?: return null
                    val validas = lista.mapNotNull { item ->
                        val id = (item as? String)?.trim()?.lowercase(Locale.ROOT)
                        DoencaCronica.deId(id)?.id
                    }
                    if (validas.size != lista.size) return null
                    return normalizarIdsDoencas(validas)
                }
                val adicionar = lerDoencas(mapa["doencasAdicionar"]) ?: return@mapNotNull null
                val remover = lerDoencas(mapa["doencasRemover"]) ?: return@mapNotNull null
                if (adicionar.isEmpty() && remover.isEmpty()) return@mapNotNull null
                AcaoAssistente.AtualizarDoencasCronicas(adicionar, remover)
            }
            "ABRIR_ECRA" -> {
                val ecra = atalhoDeNome(mapa["ecra"] as? String) ?: return@mapNotNull null
                AcaoAssistente.AbrirEcra(ecra)
            }
            else -> null
        }
    }
}

internal fun encontrarMedicamentoPorNome(
    nomeConsulta: String?,
    medicamentos: List<Medicamento>
): Medicamento? {
    val alvo = nomeConsulta?.let(::normalizarBuscaAssistente)?.takeIf { it.isNotEmpty() } ?: return null
    val ativos = medicamentos.filter { it.ativo }
    val exatos = ativos.filter { normalizarBuscaAssistente(it.nome) == alvo }
    if (exatos.isNotEmpty()) return exatos.singleOrNull()
    return ativos.singleOrNull {
        val n = normalizarBuscaAssistente(it.nome)
        val p = normalizarBuscaAssistente(it.principioAtivo)
        alvo.length >= 4 && (n.contains(alvo) || p == alvo)
    }
}

internal fun encontrarTomaPendenteAlvo(
    medicamentoNome: String?,
    dados: DadosAssistente,
    agoraMillis: Long = System.currentTimeMillis()
): Pair<Toma, Medicamento>? {
    val medsPorId = dados.medicamentos.filter { it.ativo }.associateBy { it.id }
    val medEspecifico = if (!medicamentoNome.isNullOrBlank()) {
        encontrarMedicamentoPorNome(medicamentoNome, dados.medicamentos) ?: return null
    } else null

    val candidatas = dados.tomas.filter { toma ->
        toma.estado == "pendente" &&
            toma.prevista != null &&
            medsPorId.containsKey(toma.medicamentoId) &&
            (medEspecifico == null || toma.medicamentoId == medEspecifico.id)
    }
    if (candidatas.isEmpty()) return null

    // Prefere a toma pendente mais próxima do momento atual (dentro de 24h) ou a próxima futura.
    val janela24h = 24L * 60L * 60L * 1000L
    // Uma toma vencida recentemente tem prioridade sobre uma futura.
    val escolhida = candidatas
        .filter { it.prevista!! in (agoraMillis - janela24h)..agoraMillis }
        .maxByOrNull { it.prevista!! }
        ?: candidatas.filter { it.prevista!! >= agoraMillis }.minByOrNull { it.prevista!! }
        ?: candidatas.maxByOrNull { it.prevista!! }
        ?: return null

    val med = medsPorId[escolhida.medicamentoId] ?: return null
    return escolhida to med
}

internal fun combinarDataHoraExame(dataDdMmYyyy: String, horaHhMm: String): Date? {
    val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).apply { isLenient = false }
    return runCatching { formato.parse("$dataDdMmYyyy $horaHhMm") }.getOrNull()
}

class AssistenteAcoesExecutor @Inject constructor(
    private val sinaisVitaisRepository: SinaisVitaisRepository,
    private val doencasCronicasRepository: DoencasCronicasRepository,
    private val medicamentosRepository: MedicamentosRepository,
    private val exameRepository: ExameRepository,
    private val stockRepository: StockRepository,
    private val receitasRepository: ReceitasRepository,
    private val notificacoesRepository: NotificacoesRepository,
    @param:ApplicationContext private val context: Context
) {
    suspend fun executar(
        uid: String,
        acao: AcaoAssistente,
        dados: DadosAssistente
    ): ResultadoAcaoAssistente = try {
        when (acao) {
            is AcaoAssistente.RegistarSinalVital -> executarSinalVital(uid, acao)
            is AcaoAssistente.AdicionarMedicamento -> executarAdicionarMedicamento(uid, acao, dados)
            is AcaoAssistente.RegistarToma -> executarRegistarToma(uid, acao, dados)
            is AcaoAssistente.AdiarToma -> executarAdiarToma(uid, acao, dados)
            is AcaoAssistente.AdicionarExame -> executarAdicionarExame(acao)
            is AcaoAssistente.AtualizarStock -> executarAtualizarStock(uid, acao, dados)
            is AcaoAssistente.AtualizarReceita -> executarAtualizarReceita(uid, acao, dados)
            AcaoAssistente.MarcarAlertasLidos -> {
                notificacoesRepository.marcarTodasComoLidas(uid)
                ResultadoAcaoAssistente(true, "Todos os alertas foram marcados como lidos")
            }
            is AcaoAssistente.DefinirTema -> {
                PreferenciasAparencia.definirModoTema(context, acao.tema)
                ResultadoAcaoAssistente(true, "Tema alterado para ${acao.tema.rotulo}")
            }
            is AcaoAssistente.DefinirEscalaTexto -> {
                PreferenciasAparencia.definirEscalaTexto(context, acao.escala)
                ResultadoAcaoAssistente(true, "Tamanho do texto alterado para ${acao.escala.rotulo}")
            }
            is AcaoAssistente.DefinirObjetivoPassos -> {
                context.getSharedPreferences("objetivo_passos", Context.MODE_PRIVATE)
                    .edit()
                    .putInt(uid, acao.objetivo)
                    .apply()
                WidgetPassos.atualizar(context)
                ResultadoAcaoAssistente(
                    true,
                    "Objetivo diário atualizado para ${formatarNumeroPassos(acao.objetivo.toLong())} passos"
                )
            }
            is AcaoAssistente.AtualizarDoencasCronicas -> executarAtualizarDoencasCronicas(uid, acao)
            is AcaoAssistente.AbrirEcra -> ResultadoAcaoAssistente(
                sucesso = true,
                resumo = "A abrir ${acao.ecra.rotulo.lowercase()}",
                abrirEcra = acao.ecra
            )
        }
    } catch (cancelamento: CancellationException) {
        throw cancelamento
    } catch (erro: Exception) {
        ResultadoAcaoAssistente(
            sucesso = false,
            resumo = erro.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Não foi possível concluir a ação."
        )
    }

    private suspend fun executarSinalVital(
        uid: String,
        acao: AcaoAssistente.RegistarSinalVital
    ): ResultadoAcaoAssistente {
        val registo = RegistoSinalVital(
            tipo = acao.tipo,
            valorPrincipal = acao.valorPrincipal,
            valorSecundario = acao.valorSecundario,
            pulso = acao.pulso,
            dataHora = System.currentTimeMillis(),
            nota = acao.nota,
            momento = acao.momento
        )
        validarRegistoSinal(registo)?.let { erroValidacao ->
            return ResultadoAcaoAssistente(false, erroValidacao)
        }
        sinaisVitaisRepository.adicionar(uid, registo)
        return ResultadoAcaoAssistente(
            true,
            "${acao.tipo.rotulo} registado: ${formatarValorSinal(registo)}"
        )
    }

    private suspend fun executarAtualizarDoencasCronicas(
        uid: String,
        acao: AcaoAssistente.AtualizarDoencasCronicas
    ): ResultadoAcaoAssistente {
        val atuais = doencasCronicasRepository.observar(uid).first()
        val atualizadas = normalizarIdsDoencas((atuais + acao.adicionar) - acao.remover.toSet())
        doencasCronicasRepository.guardar(uid, atualizadas)
        val nomes = nomesDoencasCronicas(atualizadas)
        val resumo = if (nomes.isEmpty()) {
            "Doenças crónicas removidas do perfil."
        } else {
            "Doenças crónicas atualizadas: ${nomes.joinToString(", ")}"
        }
        return ResultadoAcaoAssistente(true, resumo)
    }

    private suspend fun executarAdicionarMedicamento(
        uid: String,
        acao: AcaoAssistente.AdicionarMedicamento,
        dados: DadosAssistente
    ): ResultadoAcaoAssistente {
        val duplicado = encontrarDuplicado(dados.medicamentos.filter { it.ativo }, acao.nome, acao.principioAtivo)
        if (duplicado != null) {
            return ResultadoAcaoAssistente(
                false,
                "Já existe um medicamento ativo semelhante («${duplicado.nome}») — não foi duplicado."
            )
        }

        val modo = when {
            acao.sos -> ModoAgenda.SOS
            acao.intervaloDias > 1 -> ModoAgenda.INTERVALO
            acao.diasSemana.isNotEmpty() -> ModoAgenda.SEMANA
            else -> ModoAgenda.DIARIO
        }
        val frequencia = gerarRotuloFrequencia(
            modo = modo,
            horarios = acao.horarios,
            diasSemana = acao.diasSemana,
            intervaloDias = acao.intervaloDias,
            horariosPorDia = emptyMap()
        )
        val inicioMillis = inicioDoDiaLocal(System.currentTimeMillis())
        val fimDate = acao.duracaoDias?.let { Date(adicionarDias(inicioMillis, it - 1)) }

        medicamentosRepository.adicionar(
            uid = uid,
            nome = acao.nome,
            principioAtivo = acao.principioAtivo,
            dosagem = acao.dosagem,
            frequencia = frequencia,
            horarios = acao.horarios,
            dataInicio = Date(inicioMillis),
            dataFim = fimDate,
            diasSemana = acao.diasSemana,
            intervaloDias = acao.intervaloDias
        )
        AtualizarTomasWorker.agendar(context)

        val detalheDias = when {
            acao.sos -> "SOS"
            acao.intervaloDias > 1 -> "a cada ${acao.intervaloDias} dias"
            acao.diasSemana.isNotEmpty() -> DIAS_SEMANA_AGENDA
                .filter { it.first in acao.diasSemana }
                .joinToString(", ") { it.second }
            else -> acao.horarios.joinToString(", ")
        }
        return ResultadoAcaoAssistente(true, "Medicamento adicionado: ${acao.nome} ($detalheDias)")
    }

    private suspend fun executarRegistarToma(
        uid: String,
        acao: AcaoAssistente.RegistarToma,
        dados: DadosAssistente
    ): ResultadoAcaoAssistente {
        val alvo = encontrarTomaPendenteAlvo(acao.medicamentoNome, dados)
            ?: return ResultadoAcaoAssistente(
                false,
                if (acao.medicamentoNome != null) {
                    "Não encontrei nenhuma toma pendente de «${acao.medicamentoNome}»."
                } else {
                    "Não encontrei nenhuma toma pendente para registar."
                }
            )
        val (toma, med) = alvo
        if (pt.upcacare.app.repositories.RegistoTomaPendente.aguardaSincronizacao(context, uid, toma.id)) {
            return ResultadoAcaoAssistente(false, "Já existe um registo em sincronização para esta toma.")
        }
        TomaAcoes.registar(context, uid, toma.id, acao.realizada)
        val estadoTexto = if (acao.realizada) "tomada" else "não tomada"
        return ResultadoAcaoAssistente(true, "Pedido em fila para ${med.nome} ($estadoTexto). Aguarda sincronização.")
    }

    private suspend fun executarAdiarToma(
        uid: String,
        acao: AcaoAssistente.AdiarToma,
        dados: DadosAssistente
    ): ResultadoAcaoAssistente {
        val alvo = encontrarTomaPendenteAlvo(acao.medicamentoNome, dados)
            ?: return ResultadoAcaoAssistente(false, "Não encontrei nenhuma toma pendente para adiar.")
        val (toma, med) = alvo
        return if (acao.hora != null) {
            val partes = acao.hora.split(":")
            TomaAcoes.adiarParaHora(context, uid, toma.id, partes[0].toInt(), partes[1].toInt())
            ResultadoAcaoAssistente(true, "Toma de ${med.nome} adiada para as ${acao.hora}")
        } else {
            val mins = acao.minutos ?: return ResultadoAcaoAssistente(false, "Tempo de adiamento inválido.")
            TomaAcoes.adiar(context, uid, toma.id, mins)
            ResultadoAcaoAssistente(true, "Toma de ${med.nome} adiada $mins min")
        }
    }

    private suspend fun executarAdicionarExame(
        acao: AcaoAssistente.AdicionarExame
    ): ResultadoAcaoAssistente {
        val dataHora = combinarDataHoraExame(acao.data, acao.hora)
            ?: return ResultadoAcaoAssistente(false, "Data ou hora do exame inválida.")
        val catalogo = encontrarExameCatalogo(acao.nome)
        val prepInformada = acao.preparacao.trim()
        val preparacaoFinal = prepInformada.ifEmpty { catalogo?.preparacao.orEmpty() }
        val origemPrep = when {
            prepInformada.isNotEmpty() -> ORIGEM_PREPARACAO_MANUAL
            catalogo != null -> ORIGEM_PREPARACAO_CATALOGO
            else -> null
        }
        val avisos = catalogo?.lembretesSugeridosMinutos ?: listOf(1440L)
        val exame = Exame(
            nome = acao.nome,
            dataHora = Timestamp(dataHora),
            local = acao.local,
            preparacao = preparacaoFinal,
            origemPreparacao = origemPrep,
            lembrete = true,
            lembretesMinutos = avisos
        )
        val resultado = exameRepository.addExame(exame).first { it !is ResultWrapper.Loading }
        return when (resultado) {
            is ResultWrapper.Success -> {
                resultado.data?.let { id -> LembretesExames.agendar(context, id, dataHora.time, avisos) }
                val sufixoPrep = if (origemPrep == ORIGEM_PREPARACAO_CATALOGO) " · preparação habitual preenchida" else ""
                ResultadoAcaoAssistente(true, "Exame agendado: ${acao.nome} (${acao.data} às ${acao.hora})$sufixoPrep")
            }
            is ResultWrapper.Error -> ResultadoAcaoAssistente(
                false,
                resultado.message ?: "Não foi possível agendar o exame."
            )
            is ResultWrapper.Loading -> ResultadoAcaoAssistente(false, "Não foi possível agendar o exame.")
        }
    }

    private suspend fun executarAtualizarStock(
        uid: String,
        acao: AcaoAssistente.AtualizarStock,
        dados: DadosAssistente
    ): ResultadoAcaoAssistente {
        val med = encontrarMedicamentoPorNome(acao.medicamentoNome, dados.medicamentos)
            ?: return ResultadoAcaoAssistente(false, "Não encontrei o medicamento «${acao.medicamentoNome}».")
        val limiteAtual = dados.stock.firstOrNull { it.id == med.id }?.limite ?: 3L
        val limiteFinal = acao.limite ?: limiteAtual
        stockRepository.guardar(uid, med.id, acao.quantidade, limiteFinal)
        return ResultadoAcaoAssistente(true, "Stock de ${med.nome} atualizado para ${acao.quantidade} doses")
    }

    private suspend fun executarAtualizarReceita(
        uid: String,
        acao: AcaoAssistente.AtualizarReceita,
        dados: DadosAssistente
    ): ResultadoAcaoAssistente {
        val med = encontrarMedicamentoPorNome(acao.medicamentoNome, dados.medicamentos)
            ?: return ResultadoAcaoAssistente(false, "Não encontrei o medicamento «${acao.medicamentoNome}».")
        val dia = lerDataReceita(acao.validade)
            ?: return ResultadoAcaoAssistente(false, "Data de validade inválida (${acao.validade}).")
        receitasRepository.guardar(uid, med.id, dia)
        return ResultadoAcaoAssistente(true, "Validade da receita de ${med.nome} definida até ${acao.validade}")
    }
}
