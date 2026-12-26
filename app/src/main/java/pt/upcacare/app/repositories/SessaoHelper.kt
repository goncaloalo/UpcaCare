package pt.upcacare.app.repositories

import android.content.Context
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import kotlinx.coroutines.withTimeoutOrNull
import pt.upcacare.app.ui.assistente.HistoricoAssistenteStore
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
        HistoricoAssistenteStore.limpar()
        AlarmesTomas.cancelarTodos(app)
        app.getSystemService(android.app.NotificationManager::class.java).cancelAll()
        WidgetTomas.limpar(app)
        runCatching { File(app.cacheDir, "relatorios").deleteRecursively() }
        runCatching { File(app.cacheDir, "camara").deleteRecursively() }
    }

    fun limparDadosLocaisConta(context: Context, uid: String) {
        val app = context.applicationContext
        app.getSharedPreferences("objetivo_passos", Context.MODE_PRIVATE).edit().remove(uid).apply()
        val widget = app.getSharedPreferences("widget_passos", Context.MODE_PRIVATE)
        if (widget.getString("uid", null) == uid) widget.edit().clear().apply()
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        runCatching { File(app.noBackupFilesDir, "fotos_medicamentos/$hash").deleteRecursively() }
        runCatching { File(app.noBackupFilesDir, "cofre/$hash").deleteRecursively() }
        runCatching { File(app.cacheDir, "relatorios").deleteRecursively() }
        runCatching { File(app.cacheDir, "camara").deleteRecursively() }
        runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val alias = "upcacare.cofre.v1.$hash"
            if (ks.containsAlias(alias)) ks.deleteEntry(alias)
        }
        runCatching { app.getSharedPreferences("emergencia_$uid", Context.MODE_PRIVATE).edit().clear().apply() }
        runCatching { app.getSharedPreferences("bloqueio_local", Context.MODE_PRIVATE).edit().remove(uid).apply() }
        runCatching {
            app.getSharedPreferences("preferencias_notificacoes", Context.MODE_PRIVATE).edit()
                .remove("notificacoes_ativas_$uid")
                .remove("sobreposicao_alarme_$uid")
                .remove("falar_alarme_$uid")
                .apply()
        }
        runCatching {
            app.getSharedPreferences("sincronizacao_tomas_falhas", Context.MODE_PRIVATE).edit()
                .remove("falhas_ocultas_$uid")
                .apply()
        }
        runCatching { WorkManager.getInstance(app).cancelAllWorkByTag("registos-toma-utente:$uid") }
        HistoricoAssistenteStore.limpar()
        AlarmesTomas.cancelarTodos(app)
        app.getSystemService(android.app.NotificationManager::class.java).cancelAll()
        WidgetTomas.limpar(app)
    }
}
