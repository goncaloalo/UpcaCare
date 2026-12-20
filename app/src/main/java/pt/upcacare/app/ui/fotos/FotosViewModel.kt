package pt.upcacare.app.ui.fotos

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.RegistoMedicamentos
import javax.inject.Inject

@HiltViewModel
class FotosViewModel @Inject constructor(
    medicamentos: MedicamentosRepository,
    private val auth: FirebaseAuth,
    @ApplicationContext context: Context
) : ViewModel() {
    internal val uid = auth.currentUser?.uid
    private val fotos = FotosLocais(context)
    internal val registo = uid?.let(medicamentos::observar)?.catch {
        emit(RegistoMedicamentos(erro = "Não foi possível carregar os medicamentos."))
    } ?: flowOf(RegistoMedicamentos())

    internal suspend fun ler(medicamentoId: String): Bitmap? = withContext(Dispatchers.IO) {
        fotos.ler(sessaoAtual(), medicamentoId)
    }

    internal suspend fun guardar(utenteId: String, medicamentoId: String, uri: Uri) =
        withContext(Dispatchers.IO) {
            check(sessaoAtual() == utenteId)
            fotos.guardar(utenteId, medicamentoId, uri) {
                ensureActive()
                sessaoAtual()
            }
        }

    internal suspend fun remover(medicamentoId: String) = withContext(Dispatchers.IO) {
        fotos.remover(sessaoAtual(), medicamentoId)
    }

    private fun sessaoAtual(): String {
        val atual = auth.currentUser?.uid
        check(atual != null && atual == uid)
        return atual
    }
}
