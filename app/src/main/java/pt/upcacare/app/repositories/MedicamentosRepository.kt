package pt.upcacare.app.repositories

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import javax.inject.Inject

data class Medicamento(
    val id: String,
    val nome: String,
    val dosagem: String,
    val ativo: Boolean,
    val principioAtivo: String = "",
    val frequencia: String = "",
    val horarios: List<String> = emptyList(),
    val dataInicio: Long? = null,
    val dataFim: Long? = null,
    val diasSemana: List<Int> = emptyList(),
    val intervaloDias: Int = 1,
    val horariosPorDia: Map<Int, List<String>> = emptyMap()
)

data class Toma(
    val id: String,
    val medicamentoId: String,
    val prevista: Long?,
    val realizada: Long?,
    val estado: String,
    val medicamentoNome: String? = null,
    val adiada: Boolean = false
)

data class RegistoMedicamentos(
    val medicamentos: List<Medicamento> = emptyList(),
    val tomas: List<Toma> = emptyList(),
    val erro: String? = null
)

class MedicamentosRepository @Inject constructor(private val db: FirebaseFirestore) {
    private fun utente(uid: String) = db.collection("users").document(uid)

    fun observar(uid: String) = combine(
        observarColecao(utente(uid).collection("medicamentos")) { documento ->
            val dados = documento.data.orEmpty()
            val estado = dados["estado"] as? String
            if (estado == "removido" || estado == "inativo") return@observarColecao null
            val nome = dados["nome"] as? String ?: return@observarColecao null
            val horarios = (dados["horarios"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val diasSemana = (dados["diasSemana"] as? List<*>)
                ?.mapNotNull { (it as? Number)?.toInt() }
                ?.filter { it in 1..7 }
                ?.distinct()
                ?.sorted()
                ?: emptyList()
            val intervaloDias = (dados["intervaloDias"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
            val horariosPorDia = lerHorariosPorDia(dados["horariosPorDia"])
            Medicamento(
                id = documento.id,
                nome = nome,
                dosagem = dados["dosagem"] as? String ?: "",
                ativo = estado != "concluido",
                principioAtivo = dados["principioAtivo"] as? String ?: "",
                frequencia = dados["frequencia"] as? String ?: "",
                horarios = horarios,
                dataInicio = (dados["dataInicio"] as? Timestamp)?.toDate()?.time,
                dataFim = (dados["dataFim"] as? Timestamp)?.toDate()?.time,
                diasSemana = diasSemana,
                intervaloDias = intervaloDias,
                horariosPorDia = horariosPorDia
            )
        },
        observarColecao(utente(uid).collection("tomas")) { documento ->
            val dados = documento.data.orEmpty()
            val medicamentoId = dados["medicamentoId"] as? String ?: return@observarColecao null
            val estado = dados["estado"] as? String ?: return@observarColecao null
            Toma(
                documento.id,
                medicamentoId,
                (dados["dataHoraPrevista"] as? Timestamp)?.toDate()?.time,
                (dados["dataHoraRealizada"] as? Timestamp)?.toDate()?.time,
                estado,
                dados["medicamentoNome"] as? String,
                dados["dataHoraOriginal"] != null
            )
        }
    ) { medicamentos, tomas ->
        RegistoMedicamentos(
            medicamentos.sortedBy { it.nome.lowercase() },
            tomas.sortedByDescending { it.realizada ?: it.prevista }
        )
    }

    suspend fun adicionar(
        uid: String,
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
        val mapaLimpo = limparHorariosPorDia(horariosPorDia)
        val horariosEfetivos = if (mapaLimpo.isNotEmpty()) {
            mapaLimpo.values.flatten().distinct().sorted()
        } else {
            horarios.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        }
        val diasLimpos = if (mapaLimpo.isNotEmpty()) {
            mapaLimpo.keys.sorted()
        } else {
            diasSemana.filter { it in 1..7 }.distinct().sorted()
        }
        val intervaloLimpo = if (mapaLimpo.isNotEmpty()) 1 else intervaloDias.coerceAtLeast(1)
        val user = utente(uid)
        val medRef = user.collection("medicamentos").document()
        val fuso = TimeZone.getDefault()
        val datas = gerarDatasDasTomas(
            horarios = horariosEfetivos,
            dataInicio = dataInicio,
            dataFim = dataFim,
            fuso = fuso,
            diasSemana = diasLimpos,
            intervaloDias = intervaloLimpo,
            horariosPorDia = mapaLimpo
        )
        val batch = db.batch()
        batch.set(medRef, mapOf(
            "nome" to nome,
            "principioAtivo" to principioAtivo,
            "dosagem" to dosagem,
            "frequencia" to frequencia,
            "horarios" to horariosEfetivos,
            "dataInicio" to Timestamp(dataInicio),
            "dataFim" to dataFim?.let(::Timestamp),
            "diasSemana" to diasLimpos,
            "intervaloDias" to intervaloLimpo,
            "horariosPorDia" to mapaLimpo.mapKeys { it.key.toString() },
            "tomasGeradasAte" to datas.lastOrNull()?.let(::Timestamp),
            "fusoHorario" to fuso.id,
            "estado" to "ativo"
        ))
        for (data in datas) {
            batch.set(user.collection("tomas").document(), tomaPendente(medRef.id, nome, data))
        }
        batch.commit().await()
        return medRef.id
    }

    internal suspend fun sincronizarToma(
        uid: String,
        tomaId: String,
        medicamentoId: String?,
        independente: Boolean,
        instanteMillis: Long,
        estado: EstadoRegistoToma
    ): Boolean {
        val user = utente(uid)
        val tomaRef = user.collection("tomas").document(tomaId)
        val instante = Timestamp(Date(instanteMillis))
        return db.runTransaction { transacao ->
            val toma = transacao.get(tomaRef)
            val medicamentoDaToma = toma.getString("medicamentoId")
            val id = (if (independente) medicamentoId else medicamentoDaToma)
                ?: return@runTransaction false
            if (medicamentoId != null && id != medicamentoId) return@runTransaction false
            if (independente && toma.exists() && medicamentoDaToma != id) return@runTransaction false
            when (decidirRegistoToma(toma.getString("estado"), estado, independente)) {
                DecisaoRegistoToma.JA_REGISTADA -> return@runTransaction true
                DecisaoRegistoToma.RECUSAR -> return@runTransaction false
                DecisaoRegistoToma.GRAVAR -> Unit
            }
            if (independente && toma.exists()) return@runTransaction false

            val medRef = user.collection("medicamentos").document(id)
            val med = transacao.get(medRef)
            if (!med.exists() || med.getString("estado") in listOf("removido", "inativo", "concluido")) {
                return@runTransaction false
            }

            val realizadaEm = instante.takeIf { estado == EstadoRegistoToma.REALIZADA }
            if (independente) {
                transacao.set(tomaRef, mapOf(
                    "medicamentoId" to id,
                    "medicamentoNome" to med.getString("nome"),
                    "dataHoraPrevista" to null,
                    "dataHoraRealizada" to realizadaEm,
                    "estado" to estado.valor
                ))
            } else {
                transacao.update(tomaRef, mapOf(
                    "dataHoraRealizada" to realizadaEm,
                    "estado" to estado.valor,
                    "adiadaAte" to FieldValue.delete()
                ))
                transacao.update(medRef, "revisaoTomas", FieldValue.increment(1L))
            }
            transacao.set(user.collection("auditoria").document("registo-toma-$tomaId"), mapOf(
                "dataHora" to FieldValue.serverTimestamp(),
                "acao" to if (estado == EstadoRegistoToma.REALIZADA) "toma confirmada" else "toma não realizada",
                "entidade" to "tomas",
                "idEntidade" to tomaId
            ))
            true
        }.await()
    }

    suspend fun atualizarAgenda(uid: String) {
        val user = utente(uid)
        val medicamentos = user.collection("medicamentos").whereEqualTo("estado", "ativo")
            .get(Source.SERVER).await()
        for (medicamento in medicamentos.documents) {
            val agora = System.currentTimeMillis()
            val datasExistentes = if (medicamento.getTimestamp("tomasGeradasAte") == null) {
                user.collection("tomas").whereEqualTo("medicamentoId", medicamento.id)
                    .get(Source.SERVER).await().documents.mapNotNull {
                        it.getTimestamp("dataHoraPrevista")?.toDate()?.time
                    }.toSet()
            } else {
                emptySet()
            }

            do {
                val continuar = db.runTransaction { transacao ->
                    val atual = transacao.get(medicamento.reference)
                    if (atual.getString("estado") != "ativo") return@runTransaction false
                    val nome = atual.getString("nome") ?: return@runTransaction false
                    val inicio = atual.getTimestamp("dataInicio")?.toDate() ?: return@runTransaction false
                    val fim = atual.getTimestamp("dataFim")?.toDate()
                    val horarios = (atual.get("horarios") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    val fuso = atual.getString("fusoHorario")?.let(TimeZone::getTimeZone) ?: TimeZone.getDefault()
                    val diasSemana = (atual.get("diasSemana") as? List<*>)
                        ?.mapNotNull { (it as? Number)?.toInt() }
                        ?.filter { it in 1..7 }
                        ?.distinct()
                        ?.sorted()
                        ?: emptyList()
                    val intervaloDias = (atual.get("intervaloDias") as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
                    val horariosPorDia = lerHorariosPorDia(atual.get("horariosPorDia"))
                    val cursor = atual.getTimestamp("tomasGeradasAte")?.toDate()?.time
                    val datas = gerarDatasDasTomas(
                        horarios, inicio, fim, agora, cursor?.plus(1) ?: agora, fuso, diasSemana, intervaloDias, horariosPorDia
                    )
                    if (datas.isEmpty()) return@runTransaction false

                    for (data in datas) {
                        if (data.time !in datasExistentes) {
                            transacao.set(
                                user.collection("tomas").document(),
                                tomaPendente(medicamento.id, nome, data)
                            )
                        }
                    }
                    transacao.update(
                        medicamento.reference,
                        "tomasGeradasAte", Timestamp(datas.last()),
                        "fusoHorario", fuso.id
                    )
                    datas.size == TOMAS_POR_LOTE
                }.await()
            } while (continuar)
        }
    }

    // RN07 – procura um medicamento ativo igual (mesmo nome) ou com o mesmo princípio ativo.
    suspend fun procurarDuplicado(uid: String, nome: String, principioAtivo: String): Medicamento? {
        val ativos = utente(uid).collection("medicamentos").whereEqualTo("estado", "ativo")
            .get().await().documents.mapNotNull { documento ->
                Medicamento(
                    id = documento.id,
                    nome = documento.getString("nome") ?: return@mapNotNull null,
                    dosagem = documento.getString("dosagem") ?: "",
                    ativo = true,
                    principioAtivo = documento.getString("principioAtivo") ?: ""
                )
            }
        return encontrarDuplicado(ativos, nome, principioAtivo)
    }

    // RF13 – edita os dados do medicamento e volta a gerar as tomas futuras com os novos horários.
    suspend fun editar(
        uid: String,
        medicamentoId: String,
        nome: String,
        principioAtivo: String,
        dosagem: String,
        frequencia: String,
        horarios: List<String>,
        diasSemana: List<Int> = emptyList(),
        intervaloDias: Int = 1,
        horariosPorDia: Map<Int, List<String>> = emptyMap()
    ) {
        val mapaLimpo = limparHorariosPorDia(horariosPorDia)
        val horariosEfetivos = if (mapaLimpo.isNotEmpty()) {
            mapaLimpo.values.flatten().distinct().sorted()
        } else {
            horarios.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        }
        val diasLimpos = if (mapaLimpo.isNotEmpty()) {
            mapaLimpo.keys.sorted()
        } else {
            diasSemana.filter { it in 1..7 }.distinct().sorted()
        }
        val intervaloLimpo = if (mapaLimpo.isNotEmpty()) 1 else intervaloDias.coerceAtLeast(1)
        val user = utente(uid)
        val medRef = user.collection("medicamentos").document(medicamentoId)
        val agora = System.currentTimeMillis()

        // 1. Ler estado atual e calcular as novas tomas futuras.
        val antes = medRef.get(Source.SERVER).await()
        check(antes.exists() && antes.getString("estado") == "ativo")
        val existentes = user.collection("tomas").whereEqualTo("medicamentoId", medicamentoId)
            .get(Source.SERVER).await().documents
        val futuras = existentes.filter {
            it.getString("estado") == "pendente" &&
                (it.getTimestamp("dataHoraPrevista")?.toDate()?.time ?: 0L) > agora
        }
        val manter = existentes.filter { it.getString("estado") != "pendente" }
            .mapNotNull { it.getTimestamp("dataHoraPrevista")?.toDate()?.time }.toSet()
        val inicio = checkNotNull(antes.getTimestamp("dataInicio")).toDate()
        val fuso = antes.getString("fusoHorario")?.let(TimeZone::getTimeZone) ?: TimeZone.getDefault()
        val datas = gerarDatasDasTomas(
            horariosEfetivos, inicio, antes.getTimestamp("dataFim")?.toDate(),
            agora, agora + 1, fuso, diasLimpos, intervaloLimpo, mapaLimpo
        )
        val datasNovas = datas.filterNot { it.time in manter }
        val camposBase = mapOf(
            "nome" to nome,
            "principioAtivo" to principioAtivo,
            "dosagem" to dosagem,
            "frequencia" to frequencia,
            "horarios" to horariosEfetivos,
            "diasSemana" to diasLimpos,
            "intervaloDias" to intervaloLimpo,
            "horariosPorDia" to mapaLimpo.mapKeys { it.key.toString() },
            "revisaoTomas" to FieldValue.increment(1L)
        )

        // O Firestore limita cada transação a 500 escritas.
        // Para agendas até 450 operações totais, substitui tudo atomicamente numa única transação;
        // para tratamentos longos, limpa o cursor primeiro (recuperável) e apaga/gera em lotes seguros.
        if (futuras.size + datasNovas.size + 1 <= 450) {
            db.runTransaction { transacao ->
                val atual = transacao.get(medRef)
                check(
                    atual.getString("estado") == "ativo" &&
                        atual.getLong("revisaoTomas") == antes.getLong("revisaoTomas") &&
                        atual.getTimestamp("tomasGeradasAte") == antes.getTimestamp("tomasGeradasAte")
                )
                futuras.forEach { doc ->
                    check(transacao.get(doc.reference).getString("estado") == "pendente")
                }
                futuras.forEach { transacao.delete(it.reference) }
                datasNovas.forEach {
                    transacao.set(user.collection("tomas").document(), tomaPendente(medicamentoId, nome, it))
                }
                transacao.update(
                    medRef,
                    camposBase + ("tomasGeradasAte" to datas.lastOrNull()?.let(::Timestamp))
                )
                Unit
            }.await()

            if (datas.size == TOMAS_POR_LOTE) {
                try {
                    atualizarAgenda(uid)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("Agenda", "O trabalhador periódico completará os lotes restantes", e)
                }
            }
        } else {
            // 1) Atualiza o medicamento e limpa tomasGeradasAte ANTES de apagar, garantindo recuperação.
            db.runTransaction { transacao ->
                val atual = transacao.get(medRef)
                check(atual.exists() && atual.getString("estado") == "ativo")
                transacao.update(medRef, camposBase + ("tomasGeradasAte" to null))
                Unit
            }.await()

            // 2) Apaga as tomas futuras pendentes em lotes seguros (< 500 escritas).
            futuras.chunked(TOMAS_POR_LOTE).forEach { lote ->
                val batch = db.batch()
                lote.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            // 3) Regenera todas as tomas futuras a partir do cursor limpo.
            try {
                atualizarAgenda(uid)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Agenda", "O trabalhador periódico completará os lotes restantes", e)
            }
        }
    }

    suspend fun excluir(uid: String, medicamentoId: String) {
        val user = utente(uid)
        val medRef = user.collection("medicamentos").document(medicamentoId)

        do {
            val antes = medRef.get(Source.SERVER).await()
            val pendentes = user.collection("tomas")
                .whereEqualTo("medicamentoId", medicamentoId)
                .get(Source.SERVER).await()
                .documents
                .filter { it.getString("estado") == "pendente" }

            val removido = db.runTransaction { transacao ->
                val atual = transacao.get(medRef)
                if (!atual.exists()) return@runTransaction true
                // Repetir a consulta se outro dispositivo gerou ou confirmou tomas.
                if (atual.getTimestamp("tomasGeradasAte") != antes.getTimestamp("tomasGeradasAte") ||
                    atual.getLong("revisaoTomas") != antes.getLong("revisaoTomas")
                ) return@runTransaction false

                pendentes.take(TOMAS_POR_LOTE).forEach {
                    transacao.update(it.reference, "estado", "cancelada")
                }

                val ultimoLote = pendentes.size <= TOMAS_POR_LOTE
                val atualizacoes = mutableMapOf<String, Any>(
                    "revisaoTomas" to FieldValue.increment(1L)
                )
                if (ultimoLote) atualizacoes["estado"] = "removido"
                transacao.update(medRef, atualizacoes)
                ultimoLote
            }.await()
        } while (!removido)
    }

    private fun tomaPendente(medicamentoId: String, nome: String, data: Date) = mapOf(
        "medicamentoId" to medicamentoId,
        "medicamentoNome" to nome,
        "dataHoraPrevista" to Timestamp(data),
        "dataHoraRealizada" to null,
        "estado" to "pendente"
    )

    private fun <T : Any> observarColecao(
        colecao: CollectionReference,
        converter: (DocumentSnapshot) -> T?
    ) = callbackFlow {
        val listener = colecao.addSnapshotListener { snapshot, erro ->
            if (erro != null) {
                close(erro)
            } else {
                trySend(snapshot?.documents.orEmpty().mapNotNull(converter))
            }
        }
        awaitClose { listener.remove() }
    }
}

private const val TOMAS_POR_LOTE = 400

internal fun encontrarDuplicado(
    ativos: List<Medicamento>,
    nome: String,
    principioAtivo: String
): Medicamento? {
    val nomeNorm = nome.trim().lowercase()
    val principioNorm = principioAtivo.trim().lowercase()
    return ativos.firstOrNull { existente ->
        existente.nome.trim().lowercase() == nomeNorm ||
            (principioNorm.isNotEmpty() && existente.principioAtivo.trim().lowercase() == principioNorm)
    }
}

private fun diaCalendarioUtc(millis: Long, fuso: TimeZone): Long {
    val local = Calendar.getInstance(fuso).apply { timeInMillis = millis }
    val utcMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
    return utcMillis / 86_400_000L
}

internal fun lerHorariosPorDia(raw: Any?): Map<Int, List<String>> {
    val mapa = raw as? Map<*, *> ?: return emptyMap()
    val resultado = sortedMapOf<Int, List<String>>()
    for ((chave, valor) in mapa.entries) {
        val dia = when (chave) {
            is Number -> chave.toInt()
            is String -> chave.toIntOrNull()
            else -> null
        }?.takeIf { it in 1..7 } ?: continue
        val lista = (valor as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { h -> h.isNotEmpty() } }
            ?.distinct()
            ?.sorted()
            .orEmpty()
        if (lista.isNotEmpty()) resultado[dia] = lista
    }
    return resultado
}

internal fun limparHorariosPorDia(horariosPorDia: Map<Int, List<String>>): Map<Int, List<String>> {
    val resultado = sortedMapOf<Int, List<String>>()
    for ((dia, lista) in horariosPorDia) {
        if (dia !in 1..7) continue
        val limpa = lista.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        if (limpa.isNotEmpty()) resultado[dia] = limpa
    }
    return resultado
}

private fun extrairHorasMinutos(horarios: List<String>): List<Pair<Int, Int>> =
    horarios.mapNotNull { horario ->
        val partes = horario.trim().split(":")
        if (partes.size != 2) return@mapNotNull null
        val hora = partes[0].toIntOrNull() ?: return@mapNotNull null
        val minuto = partes[1].toIntOrNull() ?: return@mapNotNull null
        if (hora !in 0..23 || minuto !in 0..59) return@mapNotNull null
        hora to minuto
    }.distinct()

internal fun gerarDatasDasTomas(
    horarios: List<String>,
    dataInicio: Date,
    dataFim: Date?,
    agoraMillis: Long = System.currentTimeMillis(),
    desdeMillis: Long = agoraMillis,
    fuso: TimeZone = TimeZone.getDefault(),
    diasSemana: List<Int> = emptyList(),
    intervaloDias: Int = 1,
    horariosPorDia: Map<Int, List<String>> = emptyMap()
): List<Date> {
    val mapaHorasPorDia = horariosPorDia.mapNotNull { (dia, lista) ->
        if (dia !in 1..7) return@mapNotNull null
        val hm = extrairHorasMinutos(lista)
        if (hm.isEmpty()) null else dia to hm
    }.toMap()

    val horasMinutosPadrao = extrairHorasMinutos(horarios)
    if (mapaHorasPorDia.isEmpty() && horasMinutosPadrao.isEmpty()) return emptyList()

    val diasValidos = if (mapaHorasPorDia.isNotEmpty()) {
        mapaHorasPorDia.keys
    } else {
        diasSemana.filter { it in 1..7 }.toSet()
    }
    val intervalo = if (mapaHorasPorDia.isNotEmpty()) 1 else intervaloDias.coerceAtLeast(1)
    val inicioDiaUtc = diaCalendarioUtc(dataInicio.time, fuso)

    val desde = maxOf(desdeMillis, dataInicio.time)
    val dia = Calendar.getInstance(fuso).apply {
        timeInMillis = desde
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val fim = Calendar.getInstance(fuso).apply {
        timeInMillis = dataFim?.time ?: maxOf(agoraMillis, dataInicio.time)
        if (dataFim == null) add(Calendar.DAY_OF_MONTH, 13)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    val tomas = mutableListOf<Date>()
    while (dia.timeInMillis <= fim) {
        val diaIso = ((dia.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1
        val diasDesdeInicio = diaCalendarioUtc(dia.timeInMillis, fuso) - inicioDiaUtc
        val diaPermitido = (diasValidos.isEmpty() || diaIso in diasValidos) &&
            (intervalo <= 1 || (diasDesdeInicio >= 0L && diasDesdeInicio % intervalo == 0L))

        if (diaPermitido) {
            val horasDoDia = if (mapaHorasPorDia.isNotEmpty()) {
                mapaHorasPorDia[diaIso].orEmpty()
            } else {
                horasMinutosPadrao
            }
            val instantes = horasDoDia.map { (hora, minuto) ->
                (dia.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, hora)
                    set(Calendar.MINUTE, minuto)
                }.timeInMillis
            }.distinct().sorted()
            for (instante in instantes) {
                if (instante in desde..fim) {
                    tomas.add(Date(instante))
                    if (tomas.size == TOMAS_POR_LOTE) return tomas
                }
            }
        }
        dia.add(Calendar.DAY_OF_MONTH, 1)
    }
    return tomas
}
