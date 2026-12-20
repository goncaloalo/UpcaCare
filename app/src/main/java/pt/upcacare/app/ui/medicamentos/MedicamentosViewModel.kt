package pt.upcacare.app.ui.medicamentos

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import pt.upcacare.app.repositories.InfomedSugestoes
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.RegistoMedicamentos
import pt.upcacare.app.repositories.TomaAcoes
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class MedicamentosViewModel @Inject constructor(
    private val repositorio: MedicamentosRepository,
    private val infomedSugestoes: InfomedSugestoes,
    private val auth: FirebaseAuth,
    @ApplicationContext private val context: Context
) : ViewModel() {
    private val utenteId = auth.currentUser?.uid
    val temSessao = utenteId != null
    val registo = utenteId?.let(repositorio::observar)?.catch {
        emit(RegistoMedicamentos(erro = "Não foi possível carregar o registo. Volte a abrir Medicamentos para tentar novamente."))
    } ?: flowOf(RegistoMedicamentos())

    suspend fun sugerirMedicamentos(termo: String): List<String> =
        infomedSugestoes.pesquisar(termo)

    suspend fun adicionar(
        nome: String,
        principioAtivo: String,
        dosagem: String,
        frequencia: String,
        horarios: List<String>,
        dataInicio: Date,
        dataFim: Date?
    ) {
        require(nome.isNotBlank())
        repositorio.adicionar(
            uid = sessaoAtual(),
            nome = nome.trim(),
            principioAtivo = principioAtivo.trim(),
            dosagem = dosagem.trim(),
            frequencia = frequencia.trim(),
            horarios = horarios.map { it.trim() }.filter { it.isNotBlank() },
            dataInicio = dataInicio,
            dataFim = dataFim
        )
    }

    suspend fun procurarDuplicado(nome: String, principioAtivo: String): Medicamento? =
        repositorio.procurarDuplicado(sessaoAtual(), nome.trim(), principioAtivo.trim())

    suspend fun editar(
        medicamento: Medicamento,
        nome: String,
        principioAtivo: String,
        dosagem: String,
        frequencia: String,
        horarios: List<String>
    ) {
        require(nome.isNotBlank())
        repositorio.editar(
            uid = sessaoAtual(),
            medicamentoId = medicamento.id,
            nome = nome.trim(),
            principioAtivo = principioAtivo.trim(),
            dosagem = dosagem.trim(),
            frequencia = frequencia.trim(),
            horarios = horarios.map { it.trim() }.filter { it.isNotBlank() }
        )
    }

    suspend fun registarToma(
        medicamento: Medicamento,
        tomaPendenteId: String?,
        dataHoraRealizada: Date = Date(),
        realizada: Boolean = true
    ) {
        repositorio.registarToma(sessaoAtual(), medicamento, tomaPendenteId, dataHoraRealizada, realizada)
        // Se havia aviso em ecrã inteiro para esta toma, deixa de fazer sentido
        tomaPendenteId?.let { NotificationManagerCompat.from(context).cancel(TomaAcoes.idNotificacao(it)) }
    }

    suspend fun excluir(medicamento: Medicamento) {
        repositorio.excluir(sessaoAtual(), medicamento.id)
    }

    private fun sessaoAtual(): String {
        check(utenteId != null && auth.currentUser?.uid == utenteId)
        return utenteId
    }
}
