package pt.upcacare.app.repositories

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

// Ações sobre uma toma feitas a partir da notificação / ecrã inteiro: marcar como tomada ou adiar.
object TomaAcoes {
    // Tempos de adiamento oferecidos ao utente (em minutos)
    val OPCOES_ADIAR: List<Pair<Int, String>> = listOf(
        5 to "5 minutos",
        10 to "10 minutos",
        15 to "15 minutos",
        30 to "30 minutos",
        60 to "1 hora"
    )

    fun idNotificacao(tomaId: String): Int = tomaId.hashCode()

    suspend fun registar(context: Context, uid: String, tomaId: String, realizada: Boolean) {
        RegistoTomaPendente.guardar(
            context, uid, tomaId,
            if (realizada) EstadoRegistoToma.REALIZADA else EstadoRegistoToma.NAO_REALIZADA
        )
    }

    suspend fun adiar(context: Context, uid: String, tomaId: String, minutos: Int) {
        check(FirebaseAuth.getInstance().currentUser?.uid == uid)
        require(OPCOES_ADIAR.any { it.first == minutos })
        check(!RegistoTomaPendente.aguardaSincronizacao(context, uid, tomaId))
        val db = FirebaseFirestore.getInstance()
        val user = db.collection("users").document(uid)
        val ref = user.collection("tomas").document(tomaId)
        val agora = Timestamp.now()
        val ate = Timestamp(java.util.Date(agora.toDate().time + minutos * 60_000L))
        db.runTransaction { transacao ->
            val toma = transacao.get(ref)
            check(toma.getString("estado") == "pendente")
            val campos = mutableMapOf<String, Any>(
                "dataHoraPrevista" to ate,
                "notificadaEm" to FieldValue.delete(),
                "alertaEm" to FieldValue.delete(),
                "adiadaAte" to FieldValue.delete()
            )
            if (toma.getTimestamp("dataHoraOriginal") == null) {
                toma.getTimestamp("dataHoraPrevista")?.let { campos["dataHoraOriginal"] = it }
            }
            transacao.update(ref, campos)
            transacao.set(user.collection("auditoria").document(), mapOf(
                "dataHora" to FieldValue.serverTimestamp(),
                "acao" to "toma adiada $minutos min",
                "entidade" to "tomas",
                "idEntidade" to tomaId
            ))
            Unit
        }.await()
        NotificationManagerCompat.from(context).cancel(idNotificacao(tomaId))
    }

    fun proximoInstanteParaHora(
        hora: Int,
        minuto: Int,
        agoraMillis: Long = System.currentTimeMillis()
    ): Long {
        val alvo = java.util.Calendar.getInstance().apply {
            timeInMillis = agoraMillis
            set(java.util.Calendar.HOUR_OF_DAY, hora.coerceIn(0, 23))
            set(java.util.Calendar.MINUTE, minuto.coerceIn(0, 59))
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        if (alvo.timeInMillis <= agoraMillis) {
            alvo.add(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        return alvo.timeInMillis
    }

    suspend fun adiarParaHora(context: Context, uid: String, tomaId: String, hora: Int, minuto: Int) {
        check(FirebaseAuth.getInstance().currentUser?.uid == uid)
        check(!RegistoTomaPendente.aguardaSincronizacao(context, uid, tomaId))
        val db = FirebaseFirestore.getInstance()
        val user = db.collection("users").document(uid)
        val ref = user.collection("tomas").document(tomaId)
        val ate = Timestamp(java.util.Date(proximoInstanteParaHora(hora, minuto)))
        val horaTexto = String.format(java.util.Locale.ROOT, "%02d:%02d", hora.coerceIn(0, 23), minuto.coerceIn(0, 59))
        db.runTransaction { transacao ->
            val toma = transacao.get(ref)
            check(toma.getString("estado") == "pendente")
            val campos = mutableMapOf<String, Any>(
                "dataHoraPrevista" to ate,
                "notificadaEm" to FieldValue.delete(),
                "alertaEm" to FieldValue.delete(),
                "adiadaAte" to FieldValue.delete()
            )
            if (toma.getTimestamp("dataHoraOriginal") == null) {
                toma.getTimestamp("dataHoraPrevista")?.let { campos["dataHoraOriginal"] = it }
            }
            transacao.update(ref, campos)
            transacao.set(user.collection("auditoria").document(), mapOf(
                "dataHora" to FieldValue.serverTimestamp(),
                "acao" to "toma adiada até $horaTexto",
                "entidade" to "tomas",
                "idEntidade" to tomaId
            ))
            Unit
        }.await()
        NotificationManagerCompat.from(context).cancel(idNotificacao(tomaId))
    }

    // Chamado quando o alarme dispara: marca a toma como avisada e guarda o aviso no histórico (RF23).
    suspend fun registarAviso(uid: String, tomaId: String, mensagem: String) {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
        val user = FirebaseFirestore.getInstance().collection("users").document(uid)
        val ref = user.collection("tomas").document(tomaId)
        val doc = ref.get().await()
        if (!doc.exists() || doc.getString("estado") != "pendente") return
        val estavaAdiada = doc.getTimestamp("adiadaAte") != null
        // Se já foi avisada por outra via (verificação periódica), não duplica
        if (!estavaAdiada && doc.getTimestamp("notificadaEm") != null) return
        val campos = mutableMapOf<String, Any>(
            "notificadaEm" to Timestamp.now(),
            "adiadaAte" to FieldValue.delete()
        )
        if (estavaAdiada) campos["alertaEm"] = Timestamp.now()
        val batch = ref.firestore.batch()
        batch.update(ref, campos)
        batch.set(user.collection("notificacoes").document(),
            mapOf(
                "mensagem" to mensagem,
                "tipo" to "toma",
                "referenciaId" to tomaId,
                "dataCriacao" to FieldValue.serverTimestamp(),
                "dataLeitura" to null,
                "estado" to "nao_lida"
            )
        )
        batch.commit().await()
    }
}
