package pt.upcacare.app.ui.medicamentos

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pt.upcacare.app.repositories.EstadoRegistoToma
import pt.upcacare.app.repositories.FalhaSincronizacaoToma
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import pt.upcacare.app.repositories.InfomedSugestoes
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.RegistoMedicamentos
import pt.upcacare.app.repositories.RegistoTomaPendente
import pt.upcacare.app.repositories.SincronizacaoTomas
import pt.upcacare.app.ui.fotos.FotosLocais
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class MedicamentosViewModel @Inject constructor(
    private val repositorio: MedicamentosRepository,
    private val infomedSugestoes: InfomedSugestoes,
    private val auth: FirebaseAuth,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    private val utenteId = auth.currentUser?.uid
    private val fotosLocais = FotosLocais(context)
    val temSessao = utenteId != null
    internal val sincronizacao = utenteId?.let { RegistoTomaPendente.observar(context, it) }
        ?: flowOf(SincronizacaoTomas())
    val registo = utenteId?.let(repositorio::observar)?.catch {
        emit(RegistoMedicamentos(erro = "Não foi possível carregar o registo. Volte a abrir Medicamentos para tentar novamente."))
    } ?: flowOf(RegistoMedicamentos())

    suspend fun sugerirMedicamentos(termo: String): List<String> =
        infomedSugestoes.pesquisar(termo)

    suspend fun consultarApresentacoesInfomed(termo: String, porRegisto: Boolean) =
        infomedSugestoes.consultarApresentacoes(termo, porRegisto)

    suspend fun pesquisarRegistoCodigo(codigo: String, ean: Boolean): String? {
        sessaoAtual()
        val parametro = if (ean) "ean" else "registoParcial"
        val resultado = FirebaseFunctions.getInstance("europe-west1")
            .getHttpsCallable("consultaMedicamentoEan")
            .call(mapOf(parametro to codigo))
            .await()
        return ((resultado.getData() as? Map<*, *>)?.get("registo") as? String)
            ?.takeIf { it.matches(Regex("[0-9]{7}")) }
    }

    suspend fun adicionar(
        nome: String,
        principioAtivo: String,
        dosagem: String,
        frequencia: String,
        horarios: List<String>,
        dataInicio: Date,
        dataFim: Date?,
        diasSemana: List<Int> = emptyList(),
        intervaloDias: Int = 1,
        horariosPorDia: Map<Int, List<String>> = emptyMap()
    ): String {
        require(nome.isNotBlank())
        return repositorio.adicionar(
            uid = sessaoAtual(),
            nome = nome.trim(),
            principioAtivo = principioAtivo.trim(),
            dosagem = dosagem.trim(),
            frequencia = frequencia.trim(),
            horarios = horarios.map { it.trim() }.filter { it.isNotBlank() },
            dataInicio = dataInicio,
            dataFim = dataFim,
            diasSemana = diasSemana,
            intervaloDias = intervaloDias,
            horariosPorDia = horariosPorDia
        )
    }

    suspend fun guardarFoto(medicamentoId: String, uri: Uri) = withContext(Dispatchers.IO) {
        val uid = sessaoAtual()
        fotosLocais.guardar(uid, medicamentoId, uri) {
            ensureActive()
            sessaoAtual()
        }
    }

    suspend fun lerFoto(medicamentoId: String): Bitmap? = withContext(Dispatchers.IO) {
        val uid = sessaoAtual()
        try {
            fotosLocais.ler(uid, medicamentoId)
        } catch (cancelamento: CancellationException) {
            throw cancelamento
        } catch (_: Exception) {
            null
        }
    }

    suspend fun procurarDuplicado(nome: String, principioAtivo: String): Medicamento? =
        repositorio.procurarDuplicado(sessaoAtual(), nome.trim(), principioAtivo.trim())

    suspend fun editar(
        medicamento: Medicamento,
        nome: String,
        principioAtivo: String,
        dosagem: String,
        frequencia: String,
        horarios: List<String>,
        diasSemana: List<Int> = medicamento.diasSemana,
        intervaloDias: Int = medicamento.intervaloDias,
        horariosPorDia: Map<Int, List<String>> = medicamento.horariosPorDia
    ) {
        require(nome.isNotBlank())
        repositorio.editar(
            uid = sessaoAtual(),
            medicamentoId = medicamento.id,
            nome = nome.trim(),
            principioAtivo = principioAtivo.trim(),
            dosagem = dosagem.trim(),
            frequencia = frequencia.trim(),
            horarios = horarios.map { it.trim() }.filter { it.isNotBlank() },
            diasSemana = diasSemana,
            intervaloDias = intervaloDias,
            horariosPorDia = horariosPorDia
        )
    }

    suspend fun registarToma(
        medicamento: Medicamento,
        tomaPendenteId: String?,
        dataHoraRealizada: Date = Date(),
        realizada: Boolean = true
    ) {
        RegistoTomaPendente.guardar(
            context = context,
            uid = sessaoAtual(),
            tomaPendenteId = tomaPendenteId,
            medicamentoId = medicamento.id,
            instanteMillis = dataHoraRealizada.time,
            estado = if (realizada) EstadoRegistoToma.REALIZADA else EstadoRegistoToma.NAO_REALIZADA
        )
    }

    suspend fun excluir(medicamento: Medicamento) {
        repositorio.excluir(sessaoAtual(), medicamento.id)
    }

    internal fun descartarFalhaSincronizacao(workId: String) {
        RegistoTomaPendente.descartarFalha(context, sessaoAtual(), workId)
    }

    internal fun descartarTodasFalhasSincronizacao(workIds: Collection<String>) {
        RegistoTomaPendente.descartarTodasFalhas(context, sessaoAtual(), workIds)
    }

    internal suspend fun retentarSincronizacao(falha: FalhaSincronizacaoToma) {
        RegistoTomaPendente.retentar(context, sessaoAtual(), falha)
    }

    private fun sessaoAtual(): String {
        check(utenteId != null && auth.currentUser?.uid == utenteId)
        return utenteId
    }
}
