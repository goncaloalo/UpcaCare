package pt.upcacare.app.repositories

import android.content.Context
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.models.rotuloAntecedencia
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

data class Alerta(
    val id: String,
    val mensagem: String,
    val tipo: String,
    val data: Long?,
    val lida: Boolean
)

data class PreferenciasAlertas(
    val notificacoesAtivas: Boolean = true,
    val alertasPendentes: Boolean = true
)

// Dados de uma toma para o aviso em ecrã inteiro
data class DadosToma(val id: String, val nome: String, val hora: Long, val medicamentoId: String? = null)

data class RegistoAlertas(
    val alertas: List<Alerta> = emptyList(),
    val preferencias: PreferenciasAlertas = PreferenciasAlertas(),
    val erro: String? = null
)

// RF19, RF20, RF21 e RF23 – gera notificações de toma, de toma pendente e de exame, e gere as preferências.
class NotificacoesRepository @Inject constructor(private val db: FirebaseFirestore) {
    private fun utente(uid: String) = db.collection("users").document(uid)
    private fun preferencias(uid: String) = utente(uid).collection("preferenciasNotificacao").document("config")

    fun observar(uid: String): Flow<RegistoAlertas> = combine(
        callbackFlow<List<Alerta>> {
            val listener = utente(uid).collection("notificacoes")
                .orderBy("dataCriacao", Query.Direction.DESCENDING)
                .limit(100)
                .addSnapshotListener { snapshot, erro ->
                    if (erro != null) {
                        close(erro)
                    } else {
                        trySend(snapshot?.documents.orEmpty().mapNotNull { d ->
                            val mensagem = d.getString("mensagem") ?: return@mapNotNull null
                            Alerta(
                                id = d.id,
                                mensagem = mensagem,
                                tipo = d.getString("tipo") ?: "",
                                data = d.getTimestamp("dataCriacao")?.toDate()?.time,
                                lida = d.getString("estado") == "lida"
                            )
                        })
                    }
                }
            awaitClose { listener.remove() }
        },
        callbackFlow<PreferenciasAlertas> {
            val listener = preferencias(uid).addSnapshotListener { snapshot, erro ->
                if (erro != null) {
                    close(erro)
                } else {
                    val ativas = snapshot?.getBoolean("notificacoesAtivas") ?: true
                    trySend(
                        PreferenciasAlertas(
                            notificacoesAtivas = ativas,
                            alertasPendentes = ativas && (snapshot?.getBoolean("alertasPendentes") ?: true)
                        )
                    )
                }
            }
            awaitClose { listener.remove() }
        }
    ) { alertas, prefs -> RegistoAlertas(alertas, prefs) }

    suspend fun atualizarPreferencias(uid: String, notificacoesAtivas: Boolean, alertasPendentes: Boolean) {
        val alertasEfetivos = notificacoesAtivas && alertasPendentes
        preferencias(uid).set(
            mapOf(
                "notificacoesAtivas" to notificacoesAtivas,
                "alertasPendentes" to alertasEfetivos
            ),
            com.google.firebase.firestore.SetOptions.merge()
        ).await()
    }

    suspend fun marcarComoLida(uid: String, id: String) {
        utente(uid).collection("notificacoes").document(id).update(
            "estado", "lida",
            "dataLeitura", FieldValue.serverTimestamp()
        ).await()
    }

    suspend fun marcarTodasComoLidas(uid: String) {
        val naoLidas = utente(uid).collection("notificacoes").whereEqualTo("estado", "nao_lida").get().await()
        if (naoLidas.isEmpty) return
        // O Firestore limita cada WriteBatch a 500 operações.
        naoLidas.documents.chunked(450).forEach { lote ->
            val batch = db.batch()
            lote.forEach {
                batch.update(it.reference, "estado", "lida", "dataLeitura", FieldValue.serverTimestamp())
            }
            batch.commit().await()
        }
    }

    suspend fun apagar(uid: String, id: String) {
        utente(uid).collection("notificacoes").document(id).delete().await()
    }

    suspend fun apagarTodas(uid: String) {
        val todas = utente(uid).collection("notificacoes").get().await()
        if (todas.isEmpty) return
        todas.documents.chunked(450).forEach { lote ->
            val batch = db.batch()
            lote.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    /**
     * Chamado periodicamente pelo NotificacoesWorker. Procura tomas que chegaram à hora (RF19),
     * tomas por confirmar passado algum tempo (RF20) e exames com lembrete nas próximas 24 horas (RF21).
     * Cada aviso é enviado uma única vez (campos notificadaEm, alertaEm e lembreteEnviadoEm).
     */
    suspend fun verificar(context: Context, uid: String) {
        val user = utente(uid)
        val prefs = preferencias(uid).get().await()
        val ativas = prefs.getBoolean("notificacoesAtivas") ?: true
        val alertas = ativas && (prefs.getBoolean("alertasPendentes") ?: true)
        NotificacoesHelper.definirNotificacoesAtivas(context, uid, ativas)
        if (!ativas) {
            NotificacoesHelper.definirSobreposicaoAtiva(context, uid, false)
            return
        }

        val agora = System.currentTimeMillis()
        val formatoHora = DateFormat.getTimeInstance(DateFormat.SHORT)
        val formatoDataHora = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)

        // --- Tomas ---
        val pendentes = user.collection("tomas").whereEqualTo("estado", "pendente").get().await()
        NotificacoesHelper.limparTomasResolvidas(context, pendentes.documents.map { TomaAcoes.idNotificacao(it.id) }.toSet())
        for (toma in pendentes.documents) {
            val prevista = toma.getTimestamp("dataHoraPrevista")?.toDate()?.time ?: continue
            if (prevista > agora || agora - prevista > JANELA_TOMAS_MS) continue
            if (RegistoTomaPendente.aguardaSincronizacao(context, uid, toma.id)) continue
            val nome = toma.getString("medicamentoNome") ?: "medicamento"
            val medicamentoId = toma.getString("medicamentoId")
            val hora = formatoHora.format(Date(prevista))
            val avisos = user.collection("notificacoes")

            // Toma adiada pelo utente: só volta a avisar quando o adiamento termina
            val adiadaAte = toma.getTimestamp("adiadaAte")?.toDate()?.time
            if (adiadaAte != null) {
                if (agora >= adiadaAte) {
                    val mensagem = "Já pode tomar $nome (das $hora)."
                    emitir(context, avisos, toma.id.hashCode(), "Hora da toma", mensagem, "toma", toma.id, DadosToma(toma.id, nome, prevista, medicamentoId))
                    toma.reference.update(
                        "adiadaAte", FieldValue.delete(),
                        "notificadaEm", Timestamp.now(),
                        "alertaEm", Timestamp.now()
                    ).await()
                }
                continue
            }

            if (toma.getTimestamp("notificadaEm") == null) {
                val mensagem = "Está na hora de tomar $nome ($hora)."
                emitir(context, avisos, toma.id.hashCode(), "Hora da toma", mensagem, "toma", toma.id, DadosToma(toma.id, nome, prevista, medicamentoId))
                toma.reference.update("notificadaEm", Timestamp.now()).await()
            }
            if (alertas && agora - prevista >= ATRASO_ALERTA_MS && toma.getTimestamp("alertaEm") == null) {
                val mensagem = "Ainda não confirmou a toma de $nome das $hora."
                emitir(context, avisos, toma.id.hashCode(), "Toma pendente", mensagem, "toma_pendente", toma.id, DadosToma(toma.id, nome, prevista, medicamentoId))
                toma.reference.update("alertaEm", Timestamp.now()).await()
            }
        }

        // --- Exames: cada exame pode ter vários avisos (ex.: 1 dia, 2 horas e 30 minutos antes) ---
        val exames = user.collection("exames").whereEqualTo("estado", "agendado").get().await()
        for (exame in exames.documents) {
            val dataHora = exame.getTimestamp("dataHora")?.toDate()?.time ?: continue
            if (dataHora <= agora) continue
            val lista = (exame.get("lembretesMinutos") as? List<*>)?.mapNotNull { (it as? Number)?.toLong() }
            val minutos = lista ?: if (exame.getBoolean("lembrete") == true) listOf(1440L) else emptyList()
            if (minutos.isEmpty()) continue
            val enviados = ((exame.get("lembretesEnviados") as? List<*>)?.mapNotNull { (it as? Number)?.toLong() }
                .orEmpty()).toMutableSet()
            if (lista == null && exame.getTimestamp("lembreteEnviadoEm") != null) enviados.add(1440L)

            val nome = exame.getString("nome") ?: "Exame"
            val local = exame.getString("local")?.takeIf { it.isNotBlank() }?.let { " em $it" } ?: ""
            val preparacao = exame.getString("preparacao")?.takeIf { it.isNotBlank() }?.let { " Preparação: $it" } ?: ""
            for (m in minutos.sorted()) {
                if (m in enviados) continue
                val alvo = dataHora - m * 60_000L
                // Só avisa na altura certa (com tolerância); avisos cuja hora já passou não são enviados.
                if (agora < alvo || agora - alvo > TOLERANCIA_AVISO_EXAME_MS) continue
                val mensagem = "$nome daqui a ${rotuloAntecedencia(m)}, a ${formatoDataHora.format(Date(dataHora))}$local.$preparacao"
                emitir(
                    context, user.collection("notificacoes"),
                    (exame.id + "-" + m).hashCode(), "Exame em breve", mensagem, "exame", exame.id
                )
                exame.reference.update("lembretesEnviados", FieldValue.arrayUnion(m)).await()
                enviados.add(m)
            }
        }
    }

    private suspend fun emitir(
        context: Context,
        notificacoes: com.google.firebase.firestore.CollectionReference,
        idNotificacao: Int,
        titulo: String,
        mensagem: String,
        tipo: String,
        referenciaId: String,
        toma: DadosToma? = null
    ) {
        if (toma != null) {
            val uid = notificacoes.parent?.id ?: return
            NotificacoesHelper.mostrarToma(
                context,
                uid,
                toma.id,
                toma.nome,
                toma.hora,
                titulo,
                mensagem,
                toma.medicamentoId
            )
        } else {
            NotificacoesHelper.mostrar(context, idNotificacao, titulo, mensagem)
        }
        notificacoes.add(
            mapOf(
                "mensagem" to mensagem,
                "tipo" to tipo,
                "referenciaId" to referenciaId,
                "dataCriacao" to FieldValue.serverTimestamp(),
                "dataLeitura" to null,
                "estado" to "nao_lida"
            )
        ).await()
    }

    private companion object {
        const val ATRASO_ALERTA_MS = 30L * 60 * 1000
        const val JANELA_TOMAS_MS = 24L * 60 * 60 * 1000
        const val TOLERANCIA_AVISO_EXAME_MS = 60L * 60 * 1000
    }
}
