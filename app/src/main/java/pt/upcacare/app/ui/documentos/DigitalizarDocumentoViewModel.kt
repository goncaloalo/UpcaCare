package pt.upcacare.app.ui.documentos

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import pt.upcacare.app.models.Exame
import pt.upcacare.app.models.ORIGEM_PREPARACAO_CATALOGO
import pt.upcacare.app.models.ORIGEM_PREPARACAO_DOCUMENTO
import pt.upcacare.app.models.ORIGEM_PREPARACAO_MANUAL
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.LembretesExames
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.ResultWrapper
import pt.upcacare.app.ui.cofre.CofreLocal
import pt.upcacare.app.ui.cofre.LimiteCofreException
import pt.upcacare.app.ui.exames.encontrarExameCatalogo
import pt.upcacare.app.ui.medicamentos.inicioDoDiaLocal
import pt.upcacare.app.ui.stock.ReceitasRepository
import pt.upcacare.app.ui.stock.lerDataReceita
import java.io.File
import java.util.Date
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject

enum class EstadoDigitalizacao {
    IDLE,
    A_ANALISAR,
    REVISAO,
    A_GUARDAR,
    CONCLUIDO,
    ERRO
}

internal data class MedicamentoExtraidoEditavel(
    val idLocal: String,
    val selecionado: Boolean,
    val nome: String,
    val principioAtivo: String,
    val dosagem: String,
    val frequencia: String,
    val agenda: pt.upcacare.app.ui.medicamentos.EstadoAgendaMedicamento,
    val agendaConfirmada: Boolean = false,
    val duracaoDiasTexto: String,
    val duplicadoDe: String? = null,
    val guardado: Boolean = false
)

data class ExameExtraidoEditavel(
    val idLocal: String,
    val selecionado: Boolean,
    val nome: String,
    val dataTexto: String,
    val horaTexto: String,
    val local: String,
    val preparacao: String,
    val preparacaoSimplificada: String,
    val origemPreparacao: String? = null,
    val guardado: Boolean = false
)

internal data class EstadoDigitalizacaoUi(
    val estado: EstadoDigitalizacao = EstadoDigitalizacao.IDLE,
    val origemUri: Uri? = null,
    val tipoDocumento: String = "",
    val validadeReceita: String = "",
    val medicamentos: List<MedicamentoExtraidoEditavel> = emptyList(),
    val exames: List<ExameExtraidoEditavel> = emptyList(),
    val guardarNoCofre: Boolean = false,
    val erro: String? = null,
    val avisoSecundario: String? = null,
    val resumoGuardado: String? = null
)

@HiltViewModel
internal class DigitalizarDocumentoViewModel @Inject constructor(
    private val medicamentosRepository: MedicamentosRepository,
    private val receitasRepository: ReceitasRepository,
    private val exameRepository: ExameRepository,
    private val auth: FirebaseAuth,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(EstadoDigitalizacaoUi())
    val uiState: StateFlow<EstadoDigitalizacaoUi> = _uiState.asStateFlow()

    private var ficheiroCamaraTempPath: String? = null
    private var ficheiroCamaraPendentePath: String? = null
    private var cofreImportadoNaSessaoAtual: Boolean = false

    val temSessao: Boolean
        get() = auth.currentUser != null

    fun definirFicheiroCamaraPendente(path: String?) {
        ficheiroCamaraPendentePath?.takeIf { it != path && it != ficheiroCamaraTempPath }?.let {
            runCatching { File(it).delete() }
        }
        ficheiroCamaraPendentePath = path
    }

    fun descartarFicheiroCamaraPendente() {
        ficheiroCamaraPendentePath?.takeIf { it != ficheiroCamaraTempPath }?.let {
            runCatching { File(it).delete() }
        }
        ficheiroCamaraPendentePath = null
    }

    private fun substituirFicheiroCamaraConfirmado(novoPath: String?) {
        val antigo = ficheiroCamaraTempPath
        if (antigo != null && antigo != novoPath) {
            runCatching { File(antigo).delete() }
        }
        ficheiroCamaraTempPath = novoPath
        if (ficheiroCamaraPendentePath == novoPath) {
            ficheiroCamaraPendentePath = null
        }
    }

    private fun limparFicheirosTemporariosCamara() {
        ficheiroCamaraPendentePath?.let { runCatching { File(it).delete() } }
        ficheiroCamaraPendentePath = null
        ficheiroCamaraTempPath?.let { runCatching { File(it).delete() } }
        ficheiroCamaraTempPath = null
    }

    fun analisarDocumento(uri: Uri, ficheiroCamaraPath: String? = null) {
        val estadoAtual = _uiState.value.estado
        if (estadoAtual == EstadoDigitalizacao.A_ANALISAR || estadoAtual == EstadoDigitalizacao.A_GUARDAR) {
            return
        }

        val uid = auth.currentUser?.uid
        if (uid == null) {
            _uiState.value = EstadoDigitalizacaoUi(
                estado = EstadoDigitalizacao.ERRO,
                erro = "Inicie sessão para analisar documentos médicos."
            )
            return
        }

        substituirFicheiroCamaraConfirmado(ficheiroCamaraPath)
        cofreImportadoNaSessaoAtual = false
        _uiState.value = EstadoDigitalizacaoUi(
            estado = EstadoDigitalizacao.A_ANALISAR,
            origemUri = uri
        )

        viewModelScope.launch {
            try {
                val preparado = withContext(Dispatchers.IO) {
                    PreparacaoDocumento.preparar(context, uri)
                }

                val callable = FirebaseFunctions.getInstance("europe-west1")
                    .getHttpsCallable("analisarDocumentoMedico")
                callable.setTimeout(65, TimeUnit.SECONDS)

                val resposta = callable.call(
                    mapOf(
                        "dadosBase64" to preparado.dadosBase64,
                        "mimeType" to preparado.mimeType
                    )
                ).await()

                val dados = resposta.getData() as? Map<*, *>
                    ?: throw IllegalStateException("Resposta vazia do servidor.")

                val tipoDocumento = (dados["tipoDocumento"] as? String)?.trim().orEmpty()
                val validadeReceita = (dados["validadeReceita"] as? String)?.trim().orEmpty()

                val medsBrutos = (dados["medicamentos"] as? List<*>).orEmpty()
                    .mapNotNull { it as? Map<*, *> }

                val medsEditaveis = medsBrutos.mapNotNull { item ->
                    val nome = (item["nome"] as? String)?.trim().orEmpty()
                    if (nome.isEmpty()) return@mapNotNull null
                    val principioAtivo = (item["principioAtivo"] as? String)?.trim().orEmpty()
                    val dosagem = (item["dosagem"] as? String)?.trim().orEmpty()
                    val frequencia = (item["frequencia"] as? String)?.trim().orEmpty()
                    val horariosLista = (item["horariosSugeridos"] as? List<*>).orEmpty()
                        .mapNotNull { (it as? String)?.trim() }
                        .filter { it.isNotEmpty() }
                    val duracaoDias = (item["duracaoDias"] as? Number)?.toInt()
                        ?.takeIf { it in 1..365 }
                        ?.toString()
                        .orEmpty()

                    val duplicado = try {
                        medicamentosRepository.procurarDuplicado(uid, nome, principioAtivo)
                    } catch (c: CancellationException) {
                        throw c
                    } catch (_: Exception) {
                        null
                    }

                    MedicamentoExtraidoEditavel(
                        idLocal = UUID.randomUUID().toString(),
                        selecionado = duplicado == null,
                        nome = nome,
                        principioAtivo = principioAtivo,
                        dosagem = dosagem,
                        frequencia = frequencia,
                        agenda = pt.upcacare.app.ui.medicamentos.EstadoAgendaMedicamento(horariosComuns = horariosLista),
                        duracaoDiasTexto = duracaoDias,
                        duplicadoDe = duplicado?.nome,
                        guardado = false
                    )
                }

                val examesBrutos = (dados["exames"] as? List<*>).orEmpty()
                    .mapNotNull { it as? Map<*, *> }

                val examesEditaveis = examesBrutos.mapNotNull { item ->
                    val nome = (item["nome"] as? String)?.trim().orEmpty()
                    if (nome.isEmpty()) return@mapNotNull null
                    val data = (item["data"] as? String)?.trim().orEmpty()
                    val hora = (item["hora"] as? String)?.trim().orEmpty()
                    val local = (item["local"] as? String)?.trim().orEmpty()
                    val preparacaoDoc = (item["preparacao"] as? String)?.trim().orEmpty()
                    val preparacaoSimplificada =
                        (item["preparacaoSimplificada"] as? String)?.trim().orEmpty()
                    val catalogo = if (preparacaoDoc.isEmpty()) encontrarExameCatalogo(nome) else null
                    val preparacaoFinal = preparacaoDoc.ifEmpty { catalogo?.preparacao.orEmpty() }
                    val origemPrep = when {
                        preparacaoDoc.isNotEmpty() -> ORIGEM_PREPARACAO_DOCUMENTO
                        catalogo != null -> ORIGEM_PREPARACAO_CATALOGO
                        else -> null
                    }

                    ExameExtraidoEditavel(
                        idLocal = UUID.randomUUID().toString(),
                        selecionado = true,
                        nome = nome,
                        dataTexto = data,
                        horaTexto = hora,
                        local = local,
                        preparacao = preparacaoFinal,
                        preparacaoSimplificada = preparacaoSimplificada,
                        origemPreparacao = origemPrep,
                        guardado = false
                    )
                }

                _uiState.update { atual ->
                    atual.copy(
                        estado = EstadoDigitalizacao.REVISAO,
                        tipoDocumento = tipoDocumento,
                        validadeReceita = validadeReceita,
                        medicamentos = medsEditaveis,
                        exames = examesEditaveis,
                        guardarNoCofre = false,
                        erro = null,
                        avisoSecundario = null
                    )
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: PreparacaoDocumentoException) {
                _uiState.update {
                    it.copy(
                        estado = EstadoDigitalizacao.ERRO,
                        erro = e.message ?: "Não foi possível preparar o documento."
                    )
                }
            } catch (e: FirebaseFunctionsException) {
                _uiState.update {
                    it.copy(
                        estado = EstadoDigitalizacao.ERRO,
                        erro = mapearErroCloudFunction(e.code)
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        estado = EstadoDigitalizacao.ERRO,
                        erro = "Não foi possível analisar o documento. Tente novamente."
                    )
                }
            }
        }
    }

    fun atualizarValidadeReceita(valor: String) {
        _uiState.update { it.copy(validadeReceita = valor.take(10), erro = null) }
    }

    fun atualizarMedicamento(
        idLocal: String,
        transform: (MedicamentoExtraidoEditavel) -> MedicamentoExtraidoEditavel
    ) {
        _uiState.update { atual ->
            atual.copy(
                erro = null,
                medicamentos = atual.medicamentos.map { item ->
                    if (item.idLocal != idLocal || item.guardado) item else {
                        val novo = transform(item)
                        if (novo.copy(agendaConfirmada = item.agendaConfirmada) == item) novo
                        else novo.copy(agendaConfirmada = false)
                    }
                }
            )
        }
    }

    fun atualizarExame(
        idLocal: String,
        transform: (ExameExtraidoEditavel) -> ExameExtraidoEditavel
    ) {
        _uiState.update { atual ->
            atual.copy(
                erro = null,
                exames = atual.exames.map { item ->
                    if (item.idLocal == idLocal && !item.guardado) transform(item) else item
                }
            )
        }
    }

    fun alternarGuardarNoCofre(ativo: Boolean) {
        _uiState.update { it.copy(guardarNoCofre = ativo, erro = null) }
    }

    fun confirmarGuardar() {
        val atual = _uiState.value
        if (atual.estado == EstadoDigitalizacao.A_GUARDAR || atual.estado == EstadoDigitalizacao.A_ANALISAR) {
            return
        }

        val uid = auth.currentUser?.uid
        if (uid == null) {
            _uiState.update { it.copy(erro = "Sessão expirada. Inicie sessão novamente.") }
            return
        }

        val medsSelecionados = atual.medicamentos.filter { it.selecionado && !it.guardado }
        val examesSelecionados = atual.exames.filter { it.selecionado && !it.guardado }
        val importarCofreAgora = atual.guardarNoCofre && !cofreImportadoNaSessaoAtual && atual.origemUri != null

        if (medsSelecionados.isEmpty() && examesSelecionados.isEmpty() && !importarCofreAgora) {
            _uiState.update {
                it.copy(erro = "Selecione pelo menos um medicamento, um exame ou a opção de guardar no Cofre.")
            }
            return
        }

        val validadeTexto = atual.validadeReceita.trim()
        val validadeDia = if (validadeTexto.isNotEmpty() && medsSelecionados.isNotEmpty()) {
            lerDataReceita(validadeTexto) ?: run {
                _uiState.update {
                    it.copy(erro = "A validade da receita deve estar no formato DD/MM/AAAA.")
                }
                return
            }
        } else {
            null
        }

        for (med in medsSelecionados) {
            if (med.nome.isBlank()) {
                _uiState.update { it.copy(erro = "Preencha o nome de todos os medicamentos selecionados.") }
                return
            }
            if (!med.agenda.ehValida || !med.agendaConfirmada) {
                _uiState.update { it.copy(erro = "Reveja e confirme a agenda de ${med.nome}.") }
                return
            }
            if (!validarDuracaoDiasTexto(med.duracaoDiasTexto)) {
                _uiState.update {
                    it.copy(erro = "A duração em dias de \"${med.nome.trim()}\" deve estar entre 1 e 365.")
                }
                return
            }
        }

        for (exame in examesSelecionados) {
            if (exame.nome.isBlank()) {
                _uiState.update { it.copy(erro = "Preencha o nome de todos os exames selecionados.") }
                return
            }
            if (combinarDataDdMmYyyyEHoraLocalMillis(exame.dataTexto, exame.horaTexto) == null) {
                _uiState.update {
                    it.copy(erro = "Indique uma data válida (DD/MM/AAAA) e hora (HH:mm) em \"${exame.nome.trim()}\".")
                }
                return
            }
        }

        _uiState.update { it.copy(estado = EstadoDigitalizacao.A_GUARDAR, erro = null, avisoSecundario = null) }

        viewModelScope.launch {
            var medsGuardadosNestaTentativa = 0
            var examesGuardadosNestaTentativa = 0
            val avisos = mutableListOf<String>()

            try {
                val inicioDia = inicioDoDiaLocal(System.currentTimeMillis())

                val vistos = mutableListOf<pt.upcacare.app.repositories.Medicamento>()
                for (med in medsSelecionados) {
                    val duplicado = pt.upcacare.app.repositories.encontrarDuplicado(vistos, med.nome, med.principioAtivo)
                        ?: medicamentosRepository.procurarDuplicado(uid, med.nome, med.principioAtivo)
                    check(duplicado == null) { "${med.nome} coincide com ${duplicado?.nome}. Desmarque a linha duplicada ou corrija os dados." }
                    vistos += pt.upcacare.app.repositories.Medicamento(med.idLocal, med.nome, med.dosagem, true, med.principioAtivo)
                }
                for (med in medsSelecionados) {
                    val agenda = med.agenda.paraGuardar()
                    val duracaoDias = analisarDuracaoDias(med.duracaoDiasTexto)
                    val dataFim = duracaoDias?.let { Date(calcularDataFimInclusivaMillis(inicioDia, it)) }

                    val medId = medicamentosRepository.adicionar(
                        uid = uid,
                        nome = med.nome.trim(),
                        principioAtivo = med.principioAtivo.trim(),
                        dosagem = med.dosagem.trim(),
                        frequencia = agenda.frequencia,
                        horarios = agenda.horarios,
                        intervaloDias = agenda.intervaloDias,
                        diasSemana = agenda.diasSemana,
                        horariosPorDia = agenda.horariosPorDia,
                        dataInicio = Date(inicioDia),
                        dataFim = dataFim
                    )

                    _uiState.update { s ->
                        s.copy(
                            medicamentos = s.medicamentos.map { item ->
                                if (item.idLocal == med.idLocal) {
                                    item.copy(selecionado = false, guardado = true)
                                } else {
                                    item
                                }
                            }
                        )
                    }
                    medsGuardadosNestaTentativa++

                    if (validadeDia != null) {
                        try {
                            receitasRepository.guardar(uid, medId, validadeDia)
                        } catch (c: CancellationException) {
                            throw c
                        } catch (_: Exception) {
                            avisos += "Não foi possível associar a validade da receita a \"${med.nome.trim()}\"."
                        }
                    }
                }

                for (exame in examesSelecionados) {
                    val dataMillis = combinarDataDdMmYyyyEHoraLocalMillis(exame.dataTexto, exame.horaTexto)
                        ?: throw IllegalStateException("Data ou hora do exame inválida.")
                    val isFuturo = dataMillis > System.currentTimeMillis()
                    val prepLimpa = exame.preparacao.trim()
                    val origemPrep = if (prepLimpa.isEmpty()) {
                        null
                    } else {
                        exame.origemPreparacao ?: ORIGEM_PREPARACAO_MANUAL
                    }
                    val catalogoMatch = encontrarExameCatalogo(exame.nome)
                    val lembretes = if (isFuturo) {
                        catalogoMatch?.lembretesSugeridosMinutos ?: listOf(1440L)
                    } else {
                        emptyList()
                    }

                    val novoExame = Exame(
                        nome = exame.nome.trim(),
                        dataHora = Timestamp(Date(dataMillis)),
                        local = exame.local.trim(),
                        preparacao = prepLimpa,
                        preparacaoSimplificada = exame.preparacaoSimplificada.trim().ifBlank { null },
                        origemPreparacao = origemPrep,
                        lembrete = isFuturo,
                        lembretesMinutos = lembretes
                    )

                    val exameId = adicionarExameSequencial(novoExame)

                    _uiState.update { s ->
                        s.copy(
                            exames = s.exames.map { item ->
                                if (item.idLocal == exame.idLocal) {
                                    item.copy(selecionado = false, guardado = true)
                                } else {
                                    item
                                }
                            }
                        )
                    }
                    examesGuardadosNestaTentativa++

                    if (isFuturo) {
                        LembretesExames.agendar(context, exameId, dataMillis, lembretes)
                    }
                }

                val estadoPosFirestore = _uiState.value
                val uriOrigem = estadoPosFirestore.origemUri
                if (estadoPosFirestore.guardarNoCofre && !cofreImportadoNaSessaoAtual && uriOrigem != null) {
                    try {
                        withContext(Dispatchers.IO) {
                            CofreLocal(context, uid).importar(uriOrigem)
                        }
                        cofreImportadoNaSessaoAtual = true
                    } catch (c: CancellationException) {
                        throw c
                    } catch (_: LimiteCofreException) {
                        avisos += "Os dados foram guardados, mas o ficheiro excede o limite de 20 MB do Cofre."
                    } catch (_: Exception) {
                        avisos += "Os dados foram guardados, mas não foi possível guardar uma cópia no Cofre local."
                    }
                }

                limparFicheirosTemporariosCamara()

                val totalMedsGuardados = _uiState.value.medicamentos.count { it.guardado }
                val totalExamesGuardados = _uiState.value.exames.count { it.guardado }
                val partesResumo = buildList {
                    if (totalMedsGuardados > 0) {
                        add(
                            if (totalMedsGuardados == 1) "1 medicamento guardado"
                            else "$totalMedsGuardados medicamentos guardados"
                        )
                    }
                    if (totalExamesGuardados > 0) {
                        add(
                            if (totalExamesGuardados == 1) "1 exame guardado"
                            else "$totalExamesGuardados exames guardados"
                        )
                    }
                    if (cofreImportadoNaSessaoAtual) {
                        add("cópia guardada no Cofre local")
                    }
                }
                val resumo = if (partesResumo.isEmpty()) {
                    "Operação concluída."
                } else {
                    partesResumo.joinToString(" · ") + "."
                }

                _uiState.update {
                    it.copy(
                        estado = EstadoDigitalizacao.CONCLUIDO,
                        erro = null,
                        avisoSecundario = avisos.distinct().joinToString("\n").ifBlank { null },
                        resumoGuardado = resumo
                    )
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                val progresso = if (medsGuardadosNestaTentativa > 0 || examesGuardadosNestaTentativa > 0) {
                    " Alguns itens já foram guardados e foram desmarcados para evitar duplicações."
                } else {
                    ""
                }
                _uiState.update {
                    it.copy(
                        estado = EstadoDigitalizacao.REVISAO,
                        erro = (e.message ?: "Não foi possível guardar os dados selecionados.") + progresso,
                        avisoSecundario = avisos.distinct().joinToString("\n").ifBlank { null }
                    )
                }
            }
        }
    }

    private suspend fun adicionarExameSequencial(exame: Exame): String {
        var idGerado: String? = null
        var erroMsg: String? = null
        exameRepository.addExame(exame).collect { resultado ->
            when (resultado) {
                is ResultWrapper.Loading -> Unit
                is ResultWrapper.Success -> idGerado = resultado.data
                is ResultWrapper.Error -> erroMsg = resultado.message ?: "Não foi possível guardar o exame."
            }
        }
        if (erroMsg != null) throw IllegalStateException(erroMsg)
        return idGerado ?: throw IllegalStateException("Não foi possível guardar o exame.")
    }

    fun reiniciar() {
        val estadoAtual = _uiState.value.estado
        if (estadoAtual == EstadoDigitalizacao.A_ANALISAR || estadoAtual == EstadoDigitalizacao.A_GUARDAR) {
            return
        }
        limparFicheirosTemporariosCamara()
        cofreImportadoNaSessaoAtual = false
        _uiState.value = EstadoDigitalizacaoUi()
    }

    override fun onCleared() {
        limparFicheirosTemporariosCamara()
        super.onCleared()
    }

    private fun mapearErroCloudFunction(code: FirebaseFunctionsException.Code): String = when (code) {
        FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
            "Limite de análises atingido. Tente novamente mais tarde."
        FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
            "A análise demorou demasiado tempo. Tente novamente com uma imagem mais nítida."
        FirebaseFunctionsException.Code.UNAVAILABLE ->
            "Serviço temporariamente indisponível. Verifique a ligação à internet e tente novamente."
        FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
            "Documento inválido ou demasiado grande. Use uma foto (JPEG/PNG/WEBP) ou PDF até 6 MB."
        FirebaseFunctionsException.Code.UNAUTHENTICATED ->
            "Inicie sessão para analisar documentos médicos."
        else ->
            "Não foi possível analisar o documento neste momento. Tente novamente."
    }
}
