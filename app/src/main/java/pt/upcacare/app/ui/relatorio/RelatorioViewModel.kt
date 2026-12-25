package pt.upcacare.app.ui.relatorio

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Date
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
import pt.upcacare.app.ui.sinais.SinaisVitaisRepository

internal data class EstadoRelatorio(
    val ocupado: Boolean = false,
    val nomeFicheiro: String? = null,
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
                pdf = withContext(Dispatchers.IO) { gerarPdf(periodo, lerLinhas(uid, periodo)) }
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

    internal fun abrirSeletor() {
        _estado.value = _estado.value.copy(nomeFicheiro = null)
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
                    data = sinal.dataHora
                )
            }
            (linhasTomas + linhasExames + linhasSinais).sortedBy { it.data }
        }

    private fun CollectionReference.noPeriodo(campo: String, periodo: PeriodoRelatorio) =
        whereGreaterThanOrEqualTo(campo, Timestamp(Date(periodo.inicio)))
            .whereLessThan(campo, Timestamp(Date(periodo.fimExclusivo)))
}
