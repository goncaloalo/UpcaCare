package pt.upcacare.app.ui.medicamentos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.gerarDatasDasTomas
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaSegmentedTabs
import pt.upcacare.app.ui.components.UpcaSmallShape
import pt.upcacare.app.ui.components.upcaSwitchColors
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal enum class ModoAgenda(val rotulo: String) {
    DIARIO("Diário"),
    SEMANA("Semana"),
    INTERVALO("Intervalo"),
    SOS("SOS")
}

internal val DIAS_SEMANA_AGENDA = listOf(
    1 to "Seg",
    2 to "Ter",
    3 to "Qua",
    4 to "Qui",
    5 to "Sex",
    6 to "Sáb",
    7 to "Dom"
)

internal val PREDEFINICOES_VEZES_DIA: List<Pair<Int, List<String>>> = listOf(
    1 to listOf("08:00"),
    2 to listOf("08:00", "20:00"),
    3 to listOf("08:00", "14:00", "20:00"),
    4 to listOf("08:00", "12:00", "16:00", "20:00")
)

internal val INTERVALOS_SUGERIDOS = listOf(2, 3, 7, 14)

private const val INTERVALO_MIN = 2
private const val INTERVALO_MAX = 90

internal data class AgendaMedicamentoParaGuardar(
    val frequencia: String,
    val horarios: List<String>,
    val diasSemana: List<Int>,
    val intervaloDias: Int,
    val horariosPorDia: Map<Int, List<String>>
)

internal data class EstadoAgendaMedicamento(
    val modo: ModoAgenda = ModoAgenda.DIARIO,
    val horariosComuns: List<String> = listOf("08:00"),
    val diasSemana: List<Int> = listOf(1, 3, 5),
    val intervaloDias: Int = 2,
    val horasPorDiaAtivo: Boolean = false,
    val horariosPorDia: Map<Int, List<String>> = emptyMap()
) {
    val diasAtivosParaMapa: List<Int>
        get() = when (modo) {
            ModoAgenda.DIARIO -> (1..7).toList()
            ModoAgenda.SEMANA -> diasSemana.filter { it in 1..7 }.distinct().sorted()
            else -> emptyList()
        }

    val mensagemErro: String?
        get() = when (modo) {
            ModoAgenda.SOS -> null
            ModoAgenda.SEMANA -> when {
                diasSemana.isEmpty() -> "Escolha pelo menos um dia da semana."
                horasPorDiaAtivo && diasAtivosParaMapa.all { horariosDoDia(it).isEmpty() } ->
                    "Defina pelo menos um horário."
                !horasPorDiaAtivo && horariosComuns.isEmpty() -> "Adicione pelo menos um horário."
                else -> null
            }
            ModoAgenda.DIARIO -> when {
                horasPorDiaAtivo && diasAtivosParaMapa.all { horariosDoDia(it).isEmpty() } ->
                    "Defina pelo menos um horário."
                !horasPorDiaAtivo && horariosComuns.isEmpty() -> "Adicione pelo menos um horário."
                else -> null
            }
            ModoAgenda.INTERVALO -> when {
                intervaloDias < INTERVALO_MIN -> "Indique um intervalo de pelo menos 2 dias."
                horariosComuns.isEmpty() -> "Adicione pelo menos um horário."
                else -> null
            }
        }

    val ehValida: Boolean get() = mensagemErro == null

    fun horariosDoDia(dia: Int): List<String> =
        horariosPorDia[dia]?.takeIf { it.isNotEmpty() }
            ?: horariosComuns.ifEmpty { listOf("08:00") }

    fun paraGuardar(): AgendaMedicamentoParaGuardar {
        if (modo == ModoAgenda.SOS) {
            return AgendaMedicamentoParaGuardar(
                frequencia = "SOS",
                horarios = emptyList(),
                diasSemana = emptyList(),
                intervaloDias = 1,
                horariosPorDia = emptyMap()
            )
        }

        if ((modo == ModoAgenda.DIARIO || modo == ModoAgenda.SEMANA) && horasPorDiaAtivo) {
            val mapaFinal = sortedMapOf<Int, List<String>>()
            diasAtivosParaMapa.forEach { dia ->
                val lista = horariosDoDia(dia).distinct().sorted()
                if (lista.isNotEmpty()) mapaFinal[dia] = lista
            }
            val todosIguais = mapaFinal.values.distinct().size == 1
            val todasSemana = mapaFinal.keys.size == 7
            return if (todosIguais && mapaFinal.isNotEmpty()) {
                val horas = mapaFinal.values.first()
                val dias = if (todasSemana) emptyList() else mapaFinal.keys.sorted()
                AgendaMedicamentoParaGuardar(
                    frequencia = gerarRotuloFrequencia(
                        modo = if (todasSemana) ModoAgenda.DIARIO else ModoAgenda.SEMANA,
                        horarios = horas,
                        diasSemana = dias,
                        intervaloDias = 1,
                        horariosPorDia = emptyMap()
                    ),
                    horarios = horas,
                    diasSemana = dias,
                    intervaloDias = 1,
                    horariosPorDia = emptyMap()
                )
            } else {
                val horariosFlattened = mapaFinal.values.flatten().distinct().sorted()
                val dias = mapaFinal.keys.sorted()
                AgendaMedicamentoParaGuardar(
                    frequencia = gerarRotuloFrequencia(
                        modo = modo,
                        horarios = horariosFlattened,
                        diasSemana = dias,
                        intervaloDias = 1,
                        horariosPorDia = mapaFinal
                    ),
                    horarios = horariosFlattened,
                    diasSemana = dias,
                    intervaloDias = 1,
                    horariosPorDia = mapaFinal
                )
            }
        }

        val horas = horariosComuns.distinct().sorted()
        val dias = if (modo == ModoAgenda.SEMANA) diasSemana.filter { it in 1..7 }.distinct().sorted() else emptyList()
        val intervalo = if (modo == ModoAgenda.INTERVALO) intervaloDias.coerceIn(INTERVALO_MIN, INTERVALO_MAX) else 1
        return AgendaMedicamentoParaGuardar(
            frequencia = gerarRotuloFrequencia(modo, horas, dias, intervalo, emptyMap()),
            horarios = horas,
            diasSemana = dias,
            intervaloDias = intervalo,
            horariosPorDia = emptyMap()
        )
    }

    fun comHorasPorDia(ativo: Boolean): EstadoAgendaMedicamento {
        if (!ativo) {
            val primeiraLista = diasAtivosParaMapa
                .firstNotNullOfOrNull { horariosPorDia[it]?.takeIf { l -> l.isNotEmpty() } }
                ?: horariosComuns.ifEmpty { listOf("08:00") }
            return copy(horasPorDiaAtivo = false, horariosComuns = primeiraLista.distinct().sorted())
        }
        val base = horariosComuns.ifEmpty { listOf("08:00") }.distinct().sorted()
        val novoMapa = horariosPorDia.toMutableMap()
        diasAtivosParaMapa.forEach { dia ->
            if (novoMapa[dia].isNullOrEmpty()) novoMapa[dia] = base
        }
        return copy(horasPorDiaAtivo = true, horariosPorDia = novoMapa.toSortedMap())
    }

    fun alternarDiaSemana(dia: Int): EstadoAgendaMedicamento {
        if (dia !in 1..7) return this
        val novosDias = if (dia in diasSemana) {
            diasSemana - dia
        } else {
            (diasSemana + dia).sorted()
        }
        val novoMapa = if (horasPorDiaAtivo && dia !in diasSemana) {
            val base = horariosComuns.ifEmpty { listOf("08:00") }.distinct().sorted()
            horariosPorDia + (dia to (horariosPorDia[dia]?.takeIf { it.isNotEmpty() } ?: base))
        } else {
            horariosPorDia
        }
        return copy(diasSemana = novosDias, horariosPorDia = novoMapa)
    }

    fun selecionarDiasSemana(dias: List<Int>): EstadoAgendaMedicamento {
        val limpos = dias.filter { it in 1..7 }.distinct().sorted()
        val base = horariosComuns.ifEmpty { listOf("08:00") }.distinct().sorted()
        val novoMapa = if (horasPorDiaAtivo) {
            val m = horariosPorDia.toMutableMap()
            limpos.forEach { d -> if (m[d].isNullOrEmpty()) m[d] = base }
            m.toSortedMap()
        } else {
            horariosPorDia
        }
        return copy(diasSemana = limpos, horariosPorDia = novoMapa)
    }

    fun atualizarHorarioDoDia(dia: Int, indice: Int?, novoHorario: String): EstadoAgendaMedicamento {
        val atual = horariosDoDia(dia)
        val atualizada = if (indice == null) {
            (atual + novoHorario).distinct().sorted()
        } else {
            atual.mapIndexed { i, h -> if (i == indice) novoHorario else h }.distinct().sorted()
        }
        return copy(horariosPorDia = (horariosPorDia + (dia to atualizada)).toSortedMap())
    }

    fun removerHorarioDoDia(dia: Int, indice: Int): EstadoAgendaMedicamento {
        val atual = horariosDoDia(dia)
        if (atual.size <= 1) return this
        val atualizada = atual.filterIndexed { i, _ -> i != indice }
        return copy(horariosPorDia = (horariosPorDia + (dia to atualizada)).toSortedMap())
    }

    companion object {
        fun deMedicamento(medicamento: Medicamento): EstadoAgendaMedicamento {
            if (medicamento.horarios.isEmpty() && medicamento.horariosPorDia.isEmpty() &&
                medicamento.frequencia.equals("SOS", ignoreCase = true)
            ) {
                return EstadoAgendaMedicamento(modo = ModoAgenda.SOS)
            }
            if (medicamento.horariosPorDia.isNotEmpty()) {
                val dias = medicamento.horariosPorDia.keys.sorted()
                val todosOsDias = dias.size == 7
                return EstadoAgendaMedicamento(
                    modo = if (todosOsDias) ModoAgenda.DIARIO else ModoAgenda.SEMANA,
                    horariosComuns = medicamento.horariosPorDia.values.firstOrNull().orEmpty().ifEmpty { listOf("08:00") },
                    diasSemana = dias,
                    horasPorDiaAtivo = true,
                    horariosPorDia = medicamento.horariosPorDia.toSortedMap()
                )
            }
            val horas = medicamento.horarios.ifEmpty { listOf("08:00") }.distinct().sorted()
            return when {
                medicamento.intervaloDias > 1 -> EstadoAgendaMedicamento(
                    modo = ModoAgenda.INTERVALO,
                    horariosComuns = horas,
                    intervaloDias = medicamento.intervaloDias.coerceIn(INTERVALO_MIN, INTERVALO_MAX)
                )
                medicamento.diasSemana.isNotEmpty() -> EstadoAgendaMedicamento(
                    modo = ModoAgenda.SEMANA,
                    horariosComuns = horas,
                    diasSemana = medicamento.diasSemana.sorted()
                )
                else -> EstadoAgendaMedicamento(
                    modo = ModoAgenda.DIARIO,
                    horariosComuns = horas
                )
            }
        }
    }
}

internal fun gerarRotuloFrequencia(
    modo: ModoAgenda,
    horarios: List<String>,
    diasSemana: List<Int>,
    intervaloDias: Int,
    horariosPorDia: Map<Int, List<String>>
): String = when (modo) {
    ModoAgenda.SOS -> "SOS"
    ModoAgenda.INTERVALO -> {
        val base = "A cada $intervaloDias dias"
        if (horarios.size > 1) "$base (${horarios.size}x)" else base
    }
    ModoAgenda.SEMANA -> {
        if (horariosPorDia.isNotEmpty()) {
            "Horários por dia"
        } else {
            val nomes = DIAS_SEMANA_AGENDA.filter { it.first in diasSemana }.joinToString(", ") { it.second }
            val sufixo = if (horarios.size > 1) " (${horarios.size}x)" else ""
            if (nomes.isNotEmpty()) "$nomes$sufixo" else "${horarios.size}x por dia"
        }
    }
    ModoAgenda.DIARIO -> {
        if (horariosPorDia.isNotEmpty()) {
            "Horários por dia"
        } else {
            "${horarios.size.coerceAtLeast(1)}x por dia"
        }
    }
}

internal fun formatarResumoAgendaMedicamento(medicamento: Medicamento): String? {
    if (medicamento.horariosPorDia.isNotEmpty()) {
        val partes = DIAS_SEMANA_AGENDA.mapNotNull { (dia, nome) ->
            val horas = medicamento.horariosPorDia[dia]?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            "$nome ${horas.joinToString("/")}"
        }
        if (partes.isNotEmpty()) return partes.joinToString(" · ")
    }
    val partes = mutableListOf<String>()
    if (medicamento.diasSemana.isNotEmpty()) {
        val nomes = DIAS_SEMANA_AGENDA.filter { it.first in medicamento.diasSemana }.joinToString(", ") { it.second }
        if (nomes.isNotEmpty()) partes.add(nomes)
    }
    if (medicamento.intervaloDias > 1) {
        partes.add("A cada ${medicamento.intervaloDias} dias")
    }
    return partes.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

internal fun sugerirProximoHorario(existentes: List<String>): String {
    val candidatos = listOf("08:00", "20:00", "14:00", "12:00", "18:00", "22:00", "10:00", "16:00")
    return candidatos.firstOrNull { it !in existentes } ?: run {
        val ultimaHora = existentes.lastOrNull()?.split(":")?.firstOrNull()?.toIntOrNull() ?: 8
        String.format(Locale.ROOT, "%02d:00", (ultimaHora + 4) % 24)
    }
}

internal val EstadoAgendaSaver: Saver<EstadoAgendaMedicamento, Any> = listSaver(
    save = { e ->
        listOf(
            e.modo.name,
            ArrayList(e.horariosComuns),
            ArrayList(e.diasSemana),
            e.intervaloDias,
            e.horasPorDiaAtivo,
            e.horariosPorDia.entries.joinToString("|") { (dia, horas) ->
                "$dia=${horas.joinToString(",")}"
            }
        )
    },
    restore = { lista ->
        val modo = runCatching { ModoAgenda.valueOf(lista[0] as String) }.getOrDefault(ModoAgenda.DIARIO)
        val comuns = (lista[1] as? List<*>)?.filterIsInstance<String>().orEmpty().ifEmpty { listOf("08:00") }
        val dias = (lista[2] as? List<*>)?.filterIsInstance<Int>().orEmpty()
        val intervalo = (lista[3] as? Int)?.coerceIn(INTERVALO_MIN, INTERVALO_MAX) ?: 2
        val porDiaAtivo = (lista[4] as? Boolean) ?: false
        val mapaTexto = (lista[5] as? String).orEmpty()
        val mapa = sortedMapOf<Int, List<String>>()
        if (mapaTexto.isNotBlank()) {
            mapaTexto.split("|").forEach { entrada ->
                val partes = entrada.split("=", limit = 2)
                val dia = partes.getOrNull(0)?.toIntOrNull()
                val horas = partes.getOrNull(1)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                if (dia != null && dia in 1..7 && horas.isNotEmpty()) mapa[dia] = horas
            }
        }
        EstadoAgendaMedicamento(
            modo = modo,
            horariosComuns = comuns,
            diasSemana = dias,
            intervaloDias = intervalo,
            horasPorDiaAtivo = porDiaAtivo,
            horariosPorDia = mapa
        )
    }
)

private data class AlvoSeletorHora(
    val diaSemana: Int?, // null = horário comum; 1..7 = dia específico
    val indice: Int?,    // null = adicionar novo; >=0 = editar existente
    val horaInicial: String,
    val podeRemover: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SeletorAgendaMedicamento(
    estado: EstadoAgendaMedicamento,
    onEstadoChange: (EstadoAgendaMedicamento) -> Unit,
    dataInicioMillis: Long,
    dataFimMillis: Long?,
    modifier: Modifier = Modifier,
    mostrarPreviaProximasTomas: Boolean = true
) {
    var alvoHora by remember { mutableStateOf<AlvoSeletorHora?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Quando tomar", style = MaterialTheme.typography.labelLarge, color = UpcaTitle)

        UpcaSegmentedTabs(
            options = ModoAgenda.entries.map { it.rotulo },
            selectedIndex = ModoAgenda.entries.indexOf(estado.modo),
            onSelect = { idx ->
                val novoModo = ModoAgenda.entries[idx]
                val atualizado = when (novoModo) {
                    ModoAgenda.SEMANA -> estado.copy(
                        modo = novoModo,
                        diasSemana = estado.diasSemana.ifEmpty { listOf(1, 3, 5) }
                    )
                    ModoAgenda.INTERVALO -> estado.copy(
                        modo = novoModo,
                        horasPorDiaAtivo = false,
                        intervaloDias = estado.intervaloDias.coerceIn(INTERVALO_MIN, INTERVALO_MAX)
                    )
                    ModoAgenda.SOS -> estado.copy(modo = novoModo, horasPorDiaAtivo = false)
                    ModoAgenda.DIARIO -> estado.copy(modo = novoModo)
                }
                onEstadoChange(
                    if (atualizado.horasPorDiaAtivo) atualizado.comHorasPorDia(true) else atualizado
                )
            }
        )

        when (estado.modo) {
            ModoAgenda.SOS -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = UpcaFieldBackground,
                    border = BorderStroke(1.dp, UpcaBorder)
                ) {
                    Text(
                        "Toma apenas quando necessário (SOS). Não cria alarmes fixos — pode registar cada toma manualmente quando precisar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            ModoAgenda.INTERVALO -> {
                SeletorIntervaloDias(
                    intervalo = estado.intervaloDias,
                    onAlterar = { novo ->
                        onEstadoChange(estado.copy(intervaloDias = novo.coerceIn(INTERVALO_MIN, INTERVALO_MAX)))
                    }
                )

                SecaoHorariosComuns(
                    horarios = estado.horariosComuns,
                    rotuloFrequencia = "Quantas vezes no dia da toma",
                    onSelecionarPredefinicao = { horas ->
                        onEstadoChange(estado.copy(horariosComuns = horas))
                    },
                    onEditarHorario = { idx, hora ->
                        alvoHora = AlvoSeletorHora(
                            diaSemana = null,
                            indice = idx,
                            horaInicial = hora,
                            podeRemover = estado.horariosComuns.size > 1
                        )
                    },
                    onRemoverHorario = { idx ->
                        if (estado.horariosComuns.size > 1) {
                            onEstadoChange(
                                estado.copy(horariosComuns = estado.horariosComuns.filterIndexed { i, _ -> i != idx })
                            )
                        }
                    },
                    onAdicionarHorario = {
                        alvoHora = AlvoSeletorHora(
                            diaSemana = null,
                            indice = null,
                            horaInicial = sugerirProximoHorario(estado.horariosComuns),
                            podeRemover = false
                        )
                    }
                )
            }

            ModoAgenda.SEMANA -> {
                SeletorDiasSemanaCompacto(
                    selecionados = estado.diasSemana,
                    onAlternarDia = { dia -> onEstadoChange(estado.alternarDiaSemana(dia)) },
                    onSelecionarGrupo = { dias -> onEstadoChange(estado.selecionarDiasSemana(dias)) }
                )

                LinhaToggleHorasPorDia(
                    ativo = estado.horasPorDiaAtivo,
                    onToggle = { onEstadoChange(estado.comHorasPorDia(it)) }
                )

                AnimatedVisibility(visible = !estado.horasPorDiaAtivo) {
                    SecaoHorariosComuns(
                        horarios = estado.horariosComuns,
                        rotuloFrequencia = "Horários nos dias escolhidos",
                        onSelecionarPredefinicao = { horas ->
                            onEstadoChange(estado.copy(horariosComuns = horas))
                        },
                        onEditarHorario = { idx, hora ->
                            alvoHora = AlvoSeletorHora(
                                diaSemana = null,
                                indice = idx,
                                horaInicial = hora,
                                podeRemover = estado.horariosComuns.size > 1
                            )
                        },
                        onRemoverHorario = { idx ->
                            if (estado.horariosComuns.size > 1) {
                                onEstadoChange(
                                    estado.copy(horariosComuns = estado.horariosComuns.filterIndexed { i, _ -> i != idx })
                                )
                            }
                        },
                        onAdicionarHorario = {
                            alvoHora = AlvoSeletorHora(
                                diaSemana = null,
                                indice = null,
                                horaInicial = sugerirProximoHorario(estado.horariosComuns),
                                podeRemover = false
                            )
                        }
                    )
                }

                AnimatedVisibility(visible = estado.horasPorDiaAtivo) {
                    SecaoHorariosPorDia(
                        dias = estado.diasAtivosParaMapa,
                        obterHorarios = { dia -> estado.horariosDoDia(dia) },
                        onEditarHorario = { dia, idx, hora ->
                            alvoHora = AlvoSeletorHora(
                                diaSemana = dia,
                                indice = idx,
                                horaInicial = hora,
                                podeRemover = estado.horariosDoDia(dia).size > 1
                            )
                        },
                        onAdicionarHorario = { dia ->
                            alvoHora = AlvoSeletorHora(
                                diaSemana = dia,
                                indice = null,
                                horaInicial = sugerirProximoHorario(estado.horariosDoDia(dia)),
                                podeRemover = false
                            )
                        }
                    )
                }
            }

            ModoAgenda.DIARIO -> {
                LinhaToggleHorasPorDia(
                    ativo = estado.horasPorDiaAtivo,
                    onToggle = { onEstadoChange(estado.comHorasPorDia(it)) }
                )

                AnimatedVisibility(visible = !estado.horasPorDiaAtivo) {
                    SecaoHorariosComuns(
                        horarios = estado.horariosComuns,
                        rotuloFrequencia = "Horários por dia",
                        onSelecionarPredefinicao = { horas ->
                            onEstadoChange(estado.copy(horariosComuns = horas))
                        },
                        onEditarHorario = { idx, hora ->
                            alvoHora = AlvoSeletorHora(
                                diaSemana = null,
                                indice = idx,
                                horaInicial = hora,
                                podeRemover = estado.horariosComuns.size > 1
                            )
                        },
                        onRemoverHorario = { idx ->
                            if (estado.horariosComuns.size > 1) {
                                onEstadoChange(
                                    estado.copy(horariosComuns = estado.horariosComuns.filterIndexed { i, _ -> i != idx })
                                )
                            }
                        },
                        onAdicionarHorario = {
                            alvoHora = AlvoSeletorHora(
                                diaSemana = null,
                                indice = null,
                                horaInicial = sugerirProximoHorario(estado.horariosComuns),
                                podeRemover = false
                            )
                        }
                    )
                }

                AnimatedVisibility(visible = estado.horasPorDiaAtivo) {
                    SecaoHorariosPorDia(
                        dias = estado.diasAtivosParaMapa,
                        obterHorarios = { dia -> estado.horariosDoDia(dia) },
                        onEditarHorario = { dia, idx, hora ->
                            alvoHora = AlvoSeletorHora(
                                diaSemana = dia,
                                indice = idx,
                                horaInicial = hora,
                                podeRemover = estado.horariosDoDia(dia).size > 1
                            )
                        },
                        onAdicionarHorario = { dia ->
                            alvoHora = AlvoSeletorHora(
                                diaSemana = dia,
                                indice = null,
                                horaInicial = sugerirProximoHorario(estado.horariosDoDia(dia)),
                                podeRemover = false
                            )
                        }
                    )
                }
            }
        }

        estado.mensagemErro?.let { msg ->
            Text(msg, color = UpcaError, style = MaterialTheme.typography.bodySmall)
        }

        if (mostrarPreviaProximasTomas && estado.modo != ModoAgenda.SOS && estado.ehValida) {
            PreviaAgendaMedicamento(
                estado = estado,
                dataInicioMillis = dataInicioMillis,
                dataFimMillis = dataFimMillis
            )
        }
    }

    alvoHora?.let { alvo ->
        val partes = alvo.horaInicial.split(":")
        val hInicial = partes.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val mInicial = partes.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val estadoHora = rememberTimePickerState(
            initialHour = hInicial,
            initialMinute = mInicial,
            is24Hour = true
        )
        val nomeDia = alvo.diaSemana?.let { d -> DIAS_SEMANA_AGENDA.firstOrNull { it.first == d }?.second }
        val titulo = when {
            nomeDia != null && alvo.indice == null -> "Novo horário · $nomeDia"
            nomeDia != null -> "Alterar horário · $nomeDia"
            alvo.indice == null -> "Novo horário"
            else -> "Alterar horário"
        }

        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { alvoHora = null },
            title = { Text(titulo, style = MaterialTheme.typography.titleLarge, color = UpcaTitle) },
            text = { TimePicker(state = estadoHora) },
            confirmButton = {
                UpcaPrimaryButton(onClick = {
                    val formatado = String.format(Locale.ROOT, "%02d:%02d", estadoHora.hour, estadoHora.minute)
                    val dia = alvo.diaSemana
                    val atualizado = if (dia != null) {
                        estado.atualizarHorarioDoDia(dia, alvo.indice, formatado)
                    } else {
                        val lista = if (alvo.indice == null) {
                            (estado.horariosComuns + formatado).distinct().sorted()
                        } else {
                            estado.horariosComuns.mapIndexed { i, h ->
                                if (i == alvo.indice) formatado else h
                            }.distinct().sorted()
                        }
                        estado.copy(horariosComuns = lista)
                    }
                    onEstadoChange(atualizado)
                    alvoHora = null
                }) { Text("Confirmar") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (alvo.podeRemover && alvo.indice != null) {
                        TextButton(onClick = {
                            val dia = alvo.diaSemana
                            val atualizado = if (dia != null) {
                                estado.removerHorarioDoDia(dia, alvo.indice)
                            } else {
                                estado.copy(
                                    horariosComuns = estado.horariosComuns.filterIndexed { i, _ -> i != alvo.indice }
                                )
                            }
                            onEstadoChange(atualizado)
                            alvoHora = null
                        }) { Text("Remover", color = UpcaError) }
                    }
                    TextButton(onClick = { alvoHora = null }) { Text("Cancelar", color = UpcaMuted) }
                }
            }
        )
    }
}

@Composable
private fun SeletorIntervaloDias(
    intervalo: Int,
    onAlterar: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = UpcaFieldBackground,
            border = BorderStroke(1.dp, UpcaBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Repetir a cada",
                    style = MaterialTheme.typography.bodyMedium,
                    color = UpcaTitle,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BotaoPassoStepper(
                        texto = "−",
                        descricao = "Diminuir intervalo",
                        habilitado = intervalo > INTERVALO_MIN,
                        onClick = { onAlterar(intervalo - 1) }
                    )
                    Text(
                        "$intervalo dias",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = UpcaBlue,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    BotaoPassoStepper(
                        texto = "+",
                        descricao = "Aumentar intervalo",
                        habilitado = intervalo < INTERVALO_MAX,
                        onClick = { onAlterar(intervalo + 1) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            INTERVALOS_SUGERIDOS.forEach { dias ->
                val selecionado = intervalo == dias
                Surface(
                    onClick = { onAlterar(dias) },
                    modifier = Modifier.weight(1f),
                    shape = UpcaSmallShape,
                    color = if (selecionado) UpcaBlueSoft else UpcaFieldBackground,
                    border = BorderStroke(1.dp, if (selecionado) UpcaBlue else UpcaBorder)
                ) {
                    Text(
                        "$dias dias",
                        fontSize = 12.sp,
                        fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Medium,
                        color = if (selecionado) UpcaBlue else UpcaMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BotaoPassoStepper(
    texto: String,
    descricao: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = descricao },
        shape = CircleShape,
        color = if (habilitado) UpcaBlueSoft else UpcaFieldBackground,
        border = BorderStroke(1.dp, if (habilitado) UpcaBlue.copy(alpha = 0.4f) else UpcaBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = texto,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (habilitado) UpcaBlue else UpcaMuted.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun SeletorDiasSemanaCompacto(
    selecionados: List<Int>,
    onAlternarDia: (Int) -> Unit,
    onSelecionarGrupo: (List<Int>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DIAS_SEMANA_AGENDA.forEach { (num, nome) ->
                val ativo = num in selecionados
                Surface(
                    onClick = { onAlternarDia(num) },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (ativo) UpcaBlue else UpcaFieldBackground,
                    border = BorderStroke(1.dp, if (ativo) UpcaBlue else UpcaBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = nome,
                            fontSize = 11.sp,
                            fontWeight = if (ativo) FontWeight.Bold else FontWeight.Medium,
                            color = if (ativo) Color.White else UpcaTitle,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val grupos = listOf(
                "Dias úteis" to listOf(1, 2, 3, 4, 5),
                "Fim de semana" to listOf(6, 7),
                "Seg · Qua · Sex" to listOf(1, 3, 5)
            )
            grupos.forEach { (rotulo, dias) ->
                val ativo = selecionados == dias
                Surface(
                    onClick = { onSelecionarGrupo(dias) },
                    modifier = Modifier.weight(1f),
                    shape = UpcaSmallShape,
                    color = if (ativo) UpcaBlueSoft else UpcaFieldBackground,
                    border = BorderStroke(1.dp, if (ativo) UpcaBlue else UpcaBorder)
                ) {
                    Text(
                        rotulo,
                        fontSize = 11.sp,
                        fontWeight = if (ativo) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (ativo) UpcaBlue else UpcaMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LinhaToggleHorasPorDia(
    ativo: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(UpcaFieldBackground)
            .border(1.dp, UpcaBorder, RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch) { onToggle(!ativo) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                "Horas diferentes por dia",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = UpcaTitle
            )
            Text(
                if (ativo) "Defina a hora exata para cada dia da semana"
                else "Mesma hora em todos os dias escolhidos",
                style = MaterialTheme.typography.bodySmall,
                color = UpcaMuted
            )
        }
        Switch(
            checked = ativo,
            onCheckedChange = onToggle,
            colors = upcaSwitchColors()
        )
    }
}

@Composable
private fun SecaoHorariosComuns(
    horarios: List<String>,
    rotuloFrequencia: String,
    onSelecionarPredefinicao: (List<String>) -> Unit,
    onEditarHorario: (Int, String) -> Unit,
    onRemoverHorario: (Int) -> Unit,
    onAdicionarHorario: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(rotuloFrequencia, style = MaterialTheme.typography.labelMedium, color = UpcaMuted)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PREDEFINICOES_VEZES_DIA.forEach { (vezes, listaPadrao) ->
                val selecionado = horarios.size == vezes
                Surface(
                    onClick = { onSelecionarPredefinicao(listaPadrao) },
                    modifier = Modifier.weight(1f),
                    shape = UpcaSmallShape,
                    color = if (selecionado) UpcaBlueSoft else UpcaFieldBackground,
                    border = BorderStroke(1.dp, if (selecionado) UpcaBlue else UpcaBorder)
                ) {
                    Text(
                        "${vezes}x",
                        fontSize = 13.sp,
                        fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Medium,
                        color = if (selecionado) UpcaBlue else UpcaTitle,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 9.dp)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            horarios.forEachIndexed { index, horario ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(UpcaFieldBackground)
                        .border(1.dp, UpcaBorder, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onEditarHorario(index, horario) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "${index + 1}.ª toma",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )
                        Text(
                            horario,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = UpcaBlue
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Alterar horário $horario",
                            tint = UpcaMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        if (horarios.size > 1) {
                            IconButton(
                                onClick = { onRemoverHorario(index) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remover horário $horario",
                                    tint = UpcaError,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        UpcaSecondaryButton(
            onClick = onAdicionarHorario,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Adicionar outro horário", fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecaoHorariosPorDia(
    dias: List<Int>,
    obterHorarios: (Int) -> List<String>,
    onEditarHorario: (Int, Int, String) -> Unit,
    onAdicionarHorario: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Toque na hora de cada dia para alterar ou em + para acrescentar outra toma.",
            style = MaterialTheme.typography.bodySmall,
            color = UpcaMuted
        )

        dias.forEach { dia ->
            val nomeDia = DIAS_SEMANA_AGENDA.firstOrNull { it.first == dia }?.second ?: return@forEach
            val horas = obterHorarios(dia)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(UpcaFieldBackground)
                    .border(1.dp, UpcaBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = nomeDia,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = UpcaTitle,
                    modifier = Modifier.width(34.dp)
                )
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    horas.forEachIndexed { idx, hora ->
                        Surface(
                            onClick = { onEditarHorario(dia, idx, hora) },
                            shape = RoundedCornerShape(8.dp),
                            color = UpcaBlueSoft,
                            border = BorderStroke(1.dp, UpcaBlue.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = hora,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = UpcaBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Surface(
                    onClick = { onAdicionarHorario(dia) },
                    modifier = Modifier.size(32.dp),
                    shape = CircleShape,
                    color = UpcaSurface,
                    border = BorderStroke(1.dp, UpcaBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Adicionar horário em $nomeDia",
                            tint = UpcaBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviaAgendaMedicamento(
    estado: EstadoAgendaMedicamento,
    dataInicioMillis: Long,
    dataFimMillis: Long?
) {
    val dados = remember(estado) { estado.paraGuardar() }
    val agora = remember(estado, dataInicioMillis, dataFimMillis) { System.currentTimeMillis() }
    val proximas = remember(dados, dataInicioMillis, dataFimMillis, agora) {
        gerarDatasDasTomas(
            horarios = dados.horarios,
            dataInicio = Date(dataInicioMillis),
            dataFim = dataFimMillis?.let(::Date),
            agoraMillis = agora,
            desdeMillis = agora,
            diasSemana = dados.diasSemana,
            intervaloDias = dados.intervaloDias,
            horariosPorDia = dados.horariosPorDia
        ).take(3)
    }

    val formatoCurto = remember { SimpleDateFormat("EEE dd/MM 'às' HH:mm", Locale.forLanguageTag("pt-PT")) }
    val formatoHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    fun formatarProxima(data: Date): String {
        val calHoje = Calendar.getInstance()
        val calAlvo = Calendar.getInstance().apply { time = data }
        val mesmoDia = calHoje.get(Calendar.YEAR) == calAlvo.get(Calendar.YEAR) &&
            calHoje.get(Calendar.DAY_OF_YEAR) == calAlvo.get(Calendar.DAY_OF_YEAR)
        return if (mesmoDia) {
            "Hoje às ${formatoHora.format(data)}"
        } else {
            formatoCurto.format(data).replaceFirstChar { it.uppercase() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(UpcaBlueSoft.copy(alpha = 0.55f))
            .border(1.dp, UpcaBlue.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "Resumo: ${dados.frequencia}",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = UpcaBlue
        )
        HorizontalDivider(color = UpcaBlue.copy(alpha = 0.14f))
        Text(
            if (proximas.isEmpty()) {
                "Sem tomas previstas dentro do período selecionado."
            } else {
                "Próximas tomas: " + proximas.joinToString(" · ", transform = ::formatarProxima)
            },
            fontSize = 11.sp,
            color = UpcaTitle
        )
    }
}
