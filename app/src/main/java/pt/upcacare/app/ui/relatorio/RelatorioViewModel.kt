package pt.upcacare.app.ui.relatorio

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.util.Date
import java.util.TimeZone
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.Toma
import pt.upcacare.app.ui.cronic.nomesDoencasCronicas
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.SinaisVitaisRepository
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.stock.ValidadeReceita
import pt.upcacare.app.ui.stock.calcularStock
import pt.upcacare.app.ui.stock.diaLocal
import pt.upcacare.app.ui.stock.estadoReceita

internal data class EstadoRelatorio(
    val ocupado: Boolean = false,
    val nomeFicheiro: String? = null,
    val ficheiroPartilha: File? = null,
    val resumoCuidadorParaPartilha: String? = null,
    val mensagem: String? = null
)

@HiltViewModel
class RelatorioViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val sinaisVitaisRepository: SinaisVitaisRepository
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoRelatorio())
    internal val estado = _estado.asStateFlow()
    private var pdf: ByteArray? = null
    private var uidPdf: String? = null

    internal fun preparar(periodo: PeriodoRelatorio) {
        if (_estado.value.ocupado) return
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _estado.value = EstadoRelatorio(mensagem = "Sessão não iniciada.")
            return
        }
        _estado.value = EstadoRelatorio(ocupado = true)
        viewModelScope.launch {
            try {
                pdf = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val cabecalho = async { lerCabecalho(uid) }
                        val linhas = async { lerLinhas(uid, periodo) }
                        gerarPdf(periodo, linhas.await(), cabecalho.await())
                    }
                }
                uidPdf = uid
                val inicio = formatarData(periodo.inicio, "yyyy-MM-dd")
                val fim = formatarData(periodo.fimExclusivo - 1, "yyyy-MM-dd")
                _estado.value = EstadoRelatorio(ocupado = true, nomeFicheiro = "UpcaCare_${inicio}_${fim}.pdf")
            } catch (erro: CancellationException) {
                throw erro
            } catch (_: Exception) {
                _estado.value = EstadoRelatorio(mensagem = "Não foi possível preparar o relatório.")
            }
        }
    }

    internal fun prepararPartilha(periodo: PeriodoRelatorio, cacheDir: File) {
        if (_estado.value.ocupado) return
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _estado.value = EstadoRelatorio(mensagem = "Sessão não iniciada.")
            return
        }
        _estado.value = EstadoRelatorio(ocupado = true)
        viewModelScope.launch {
            try {
                val ficheiro = withContext(Dispatchers.IO) {
                    val bytes = coroutineScope {
                        val cabecalho = async { lerCabecalho(uid) }
                        val linhas = async { lerLinhas(uid, periodo) }
                        gerarPdf(periodo, linhas.await(), cabecalho.await())
                    }
                    val inicio = formatarData(periodo.inicio, "yyyy-MM-dd")
                    val fim = formatarData(periodo.fimExclusivo - 1, "yyyy-MM-dd")
                    val nomeFicheiro = "UpcaCare_${inicio}_${fim}.pdf"
                    val pasta = File(cacheDir, "relatorios").apply { mkdirs() }
                    pasta.listFiles()?.filter { it.isFile && it.name != nomeFicheiro }?.forEach { it.delete() }
                    File(pasta, nomeFicheiro).apply { writeBytes(bytes) }
                }
                _estado.value = EstadoRelatorio(ocupado = false, ficheiroPartilha = ficheiro)
            } catch (erro: CancellationException) {
                throw erro
            } catch (_: Exception) {
                _estado.value = EstadoRelatorio(mensagem = "Não foi possível preparar o relatório para partilha.")
            }
        }
    }

    internal fun prepararResumoCuidador() {
        if (_estado.value.ocupado) return
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _estado.value = EstadoRelatorio(mensagem = "Sessão não iniciada.")
            return
        }
        _estado.value = EstadoRelatorio(ocupado = true)
        viewModelScope.launch {
            try {
                val resumo = withContext(Dispatchers.IO) {
                    gerarResumoCuidadorParaUid(uid)
                }
                _estado.value = EstadoRelatorio(ocupado = false, resumoCuidadorParaPartilha = resumo)
            } catch (erro: CancellationException) {
                throw erro
            } catch (_: Exception) {
                _estado.value = EstadoRelatorio(mensagem = "Não foi possível preparar o resumo de hoje.")
            }
        }
    }

    internal fun abrirSeletor() {
        _estado.value = _estado.value.copy(nomeFicheiro = null)
    }

    internal fun consumirPartilhaPdf() {
        _estado.value = _estado.value.copy(ficheiroPartilha = null)
    }

    internal fun consumirResumoCuidador() {
        _estado.value = _estado.value.copy(resumoCuidadorParaPartilha = null)
    }

    internal fun definirMensagem(mensagem: String) {
        _estado.value = _estado.value.copy(ocupado = false, mensagem = mensagem)
    }

    internal fun cancelar(mensagem: String? = null) {
        pdf = null
        uidPdf = null
        _estado.value = EstadoRelatorio(mensagem = mensagem)
    }

    internal fun guardar(destino: Uri, resolver: ContentResolver) {
        val conteudo = pdf
        if (conteudo == null || uidPdf != auth.currentUser?.uid) {
            cancelar("Prepara novamente o relatório.")
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(resolver.openOutputStream(destino, "wt")).use { it.write(conteudo) }
                }
                cancelar("Relatório guardado.")
            } catch (erro: CancellationException) {
                throw erro
            } catch (_: Exception) {
                cancelar("Não foi possível guardar o relatório.")
            }
        }
    }

    private suspend fun lerCabecalho(uid: String): DadosCabecalhoRelatorio = coroutineScope {
        val user = db.collection("users").document(uid)
        val userDoc = async { user.get().await() }
        val medsDocs = async {
            user.collection("medicamentos").whereEqualTo("estado", "ativo").get().await().documents
        }
        val perfil = userDoc.await()
        val doencasIds = (perfil.get("doencasCronicas") as? List<*>).orEmpty().filterIsInstance<String>()
        val medicamentosAtivos = medsDocs.await()
            .mapNotNull(::paraMedicamentoAtivo)
            .sortedBy { it.nome.lowercase() }
        DadosCabecalhoRelatorio(
            nomeUtente = perfil.getString("nome")?.takeIf { it.isNotBlank() },
            numeroUtente = perfil.getString("numeroUtente")?.takeIf { it.isNotBlank() },
            doencasCronicas = nomesDoencasCronicas(doencasIds),
            medicamentosAtivos = medicamentosAtivos
        )
    }

    private suspend fun gerarResumoCuidadorParaUid(uid: String): String = coroutineScope {
        val agora = System.currentTimeMillis()
        val fuso = TimeZone.getDefault()
        val hojePeriodo = criarPeriodo(agora, agora, fuso)
        val hojeDia = diaLocal()
        val user = db.collection("users").document(uid)

        val userDoc = async { user.get().await() }
        val medsDocs = async {
            user.collection("medicamentos").whereEqualTo("estado", "ativo").get().await().documents
        }
        val tomasPrevistasHoje = async {
            user.collection("tomas").noPeriodo("dataHoraPrevista", hojePeriodo).get().await().documents
        }
        val tomasRealizadasHoje = async {
            user.collection("tomas").noPeriodo("dataHoraRealizada", hojePeriodo).get().await().documents
        }
        val tomasPendentesDocs = async {
            user.collection("tomas").whereEqualTo("estado", "pendente").get().await().documents
        }
        val ultimoSinalDocs = async {
            user.collection("registosSaude")
                .orderBy("dataHora", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
                .documents
        }

        val medsDocumentos = medsDocs.await()
        val medicamentosAtivos = medsDocumentos
            .mapNotNull(::paraMedicamentoAtivo)
            .sortedBy { it.nome.lowercase() }

        val temStockConfigurado = medsDocumentos.any { doc ->
            (doc.get("stockQuantidade") as? Number)?.toLong()?.let { it >= 0 } == true &&
                doc.getTimestamp("stockDataInventario") != null
        }
        val tomasRealizadasPorMed = if (temStockConfigurado) {
            user.collection("tomas")
                .whereEqualTo("estado", "realizada")
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    val medId = doc.getString("medicamentoId") ?: return@mapNotNull null
                    val data = doc.getTimestamp("dataHoraRealizada") ?: return@mapNotNull null
                    medId to data
                }
                .groupBy({ it.first }, { it.second })
        } else {
            emptyMap()
        }

        val alertasStock = mutableListOf<String>()
        val alertasReceitas = mutableListOf<String>()
        for (doc in medsDocumentos) {
            val nome = doc.getString("nome")?.takeIf { it.isNotBlank() } ?: continue
            val quantidade = (doc.get("stockQuantidade") as? Number)?.toLong()?.takeIf { it >= 0 }
            val desde = doc.getTimestamp("stockDataInventario")
            val limite = (doc.get("stockLimite") as? Number)?.toLong()?.takeIf { it >= 0 } ?: 3L
            if (quantidade != null && desde != null) {
                val disponivel = calcularStock(quantidade, desde, tomasRealizadasPorMed[doc.id].orEmpty())
                if (disponivel <= limite) {
                    val unidade = if (disponivel == 1L) "1 dose" else "$disponivel doses"
                    alertasStock += "$nome ($unidade)"
                }
            }
            val validadeDia = (doc.get("receitaValidadeDia") as? Number)?.toLong()
            when (estadoReceita(validadeDia, hojeDia)) {
                ValidadeReceita.EXPIRADA -> alertasReceitas += "$nome · expirada"
                ValidadeReceita.A_EXPIRAR -> alertasReceitas += "$nome · a expirar"
                else -> Unit
            }
        }

        val tomasHoje = (tomasPrevistasHoje.await() + tomasRealizadasHoje.await())
            .distinctBy { it.id }
            .mapNotNull(::paraToma)
            .filter { toma ->
                val instante = instanteDaToma(toma.prevista, toma.realizada)
                toma.estado != "cancelada" && instante != null && instante in hojePeriodo
            }

        val proximaToma = tomasPendentesDocs.await()
            .mapNotNull(::paraToma)
            .filter { it.prevista != null && it.prevista >= agora }
            .minByOrNull { it.prevista!! }

        val ultimoSinalVital = ultimoSinalDocs.await().firstOrNull()?.let(::paraSinalVital)
        val perfilCuidador = userDoc.await()
        val doencasCuidador = (perfilCuidador.get("doencasCronicas") as? List<*>)
            .orEmpty()
            .filterIsInstance<String>()

        gerarResumoCuidador(
            ResumoCuidadorDados(
                nomeUtente = perfilCuidador.getString("nome")?.takeIf { it.isNotBlank() },
                doencasCronicas = nomesDoencasCronicas(doencasCuidador),
                medicamentosAtivos = medicamentosAtivos,
                tomasHoje = tomasHoje,
                proximaToma = proximaToma,
                alertasStock = alertasStock,
                alertasReceitas = alertasReceitas,
                ultimoSinalVital = ultimoSinalVital,
                agoraMillis = agora,
                fuso = fuso
            )
        )
    }

    private suspend fun lerLinhas(uid: String, periodo: PeriodoRelatorio): List<LinhaRelatorio> =
        coroutineScope {
            val user = db.collection("users").document(uid)
            val tomas = user.collection("tomas")
            val previstas = async { tomas.noPeriodo("dataHoraPrevista", periodo).get().await().documents }
            val realizadas = async { tomas.noPeriodo("dataHoraRealizada", periodo).get().await().documents }
            val exames = async { user.collection("exames").noPeriodo("dataHora", periodo).get().await().documents }
            val sinais = async {
                sinaisVitaisRepository.listarNoPeriodo(uid, periodo.inicio, periodo.fimExclusivo)
            }

            val linhasTomas = (previstas.await() + realizadas.await()).distinctBy { it.id }.mapNotNull { doc ->
                val prevista = doc.getTimestamp("dataHoraPrevista")?.toDate()?.time
                val realizada = doc.getTimestamp("dataHoraRealizada")?.toDate()?.time
                val data = instanteDaToma(prevista, realizada) ?: return@mapNotNull null
                if (data !in periodo) return@mapNotNull null
                LinhaRelatorio.Toma(
                    doc.getString("medicamentoNome")?.takeIf { it.isNotBlank() } ?: "Medicamento",
                    prevista,
                    realizada,
                    doc.getString("estado"),
                    data
                )
            }
            val linhasExames = exames.await().mapNotNull { doc ->
                val data = doc.getTimestamp("dataHora")?.toDate()?.time ?: return@mapNotNull null
                LinhaRelatorio.Exame(
                    doc.getString("nome")?.takeIf { it.isNotBlank() } ?: "Exame",
                    doc.getString("local")?.takeIf { it.isNotBlank() },
                    doc.getString("estado"),
                    data
                )
            }
            val linhasSinais = sinais.await().map { sinal ->
                LinhaRelatorio.SinalVital(
                    tipo = sinal.tipo,
                    valorPrincipal = sinal.valorPrincipal,
                    valorSecundario = sinal.valorSecundario,
                    pulso = sinal.pulso,
                    nota = sinal.nota,
                    data = sinal.dataHora,
                    momento = sinal.momento
                )
            }
            (linhasTomas + linhasExames + linhasSinais).sortedBy { it.data }
        }

    private fun paraMedicamentoAtivo(doc: DocumentSnapshot): Medicamento? {
        val dados = doc.data.orEmpty()
        val nome = dados["nome"] as? String ?: return null
        val horarios = (dados["horarios"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val diasSemana = (dados["diasSemana"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?.filter { it in 1..7 }
            ?.distinct()
            ?.sorted()
            .orEmpty()
        val intervaloDias = (dados["intervaloDias"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
        return Medicamento(
            id = doc.id,
            nome = nome,
            dosagem = dados["dosagem"] as? String ?: "",
            ativo = true,
            principioAtivo = dados["principioAtivo"] as? String ?: "",
            frequencia = dados["frequencia"] as? String ?: "",
            horarios = horarios,
            dataInicio = (dados["dataInicio"] as? Timestamp)?.toDate()?.time,
            dataFim = (dados["dataFim"] as? Timestamp)?.toDate()?.time,
            diasSemana = diasSemana,
            horariosPorDia = pt.upcacare.app.repositories.lerHorariosPorDia(dados["horariosPorDia"]),
            intervaloDias = intervaloDias
        )
    }

    private fun paraToma(doc: DocumentSnapshot): Toma? {
        val dados = doc.data.orEmpty()
        val medicamentoId = dados["medicamentoId"] as? String ?: return null
        val estado = dados["estado"] as? String ?: return null
        return Toma(
            id = doc.id,
            medicamentoId = medicamentoId,
            prevista = (dados["dataHoraPrevista"] as? Timestamp)?.toDate()?.time,
            realizada = (dados["dataHoraRealizada"] as? Timestamp)?.toDate()?.time,
            estado = estado,
            medicamentoNome = dados["medicamentoNome"] as? String,
            adiada = dados["dataHoraOriginal"] != null
        )
    }

    private fun paraSinalVital(doc: DocumentSnapshot): RegistoSinalVital? {
        val tipo = TipoSinalVital.deChave(doc.getString("tipo")) ?: return null
        val valorPrincipal = (doc.get("valorPrincipal") as? Number)?.toDouble() ?: return null
        val dataHora = doc.getTimestamp("dataHora")?.toDate()?.time ?: return null
        val valorSecundario = if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
            (doc.get("valorSecundario") as? Number)?.toDouble()
        } else {
            null
        }
        val pulso = if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
            (doc.get("pulso") as? Number)?.toInt()
        } else {
            null
        }
        val momento = if (tipo == TipoSinalVital.GLICEMIA) {
            doc.getString("momento")?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        return RegistoSinalVital(
            id = doc.id,
            tipo = tipo,
            valorPrincipal = valorPrincipal,
            valorSecundario = valorSecundario,
            pulso = pulso,
            dataHora = dataHora,
            nota = doc.getString("nota").orEmpty(),
            momento = momento
        )
    }

    private fun CollectionReference.noPeriodo(campo: String, periodo: PeriodoRelatorio) =
        whereGreaterThanOrEqualTo(campo, Timestamp(Date(periodo.inicio)))
            .whereLessThan(campo, Timestamp(Date(periodo.fimExclusivo)))
}
