package pt.upcacare.app.repositories

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.withTimeoutOrNull
import pt.upcacare.app.widget.WidgetTomas

object SessaoHelper {
    suspend fun terminarSessao(context: Context) {
        val app = context.applicationContext
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.uid?.let { uid ->
            withTimeoutOrNull(3_000) {
                AuditoriaRepository(FirebaseFirestore.getInstance())
                    .registar(uid, "logout", "users", uid)
            }
        }
        auth.signOut()
        AlarmesTomas.cancelarTodos(app)
        WidgetTomas.limpar(app)
    }
}
