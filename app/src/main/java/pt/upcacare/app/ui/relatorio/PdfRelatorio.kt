package pt.upcacare.app.ui.relatorio

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.sinais.calcularMediaSinais
import pt.upcacare.app.ui.sinais.classificarSinal
import pt.upcacare.app.ui.sinais.formatarMediaSinal
import pt.upcacare.app.ui.sinais.formatarValorSinal
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val LARGURA = 595
private const val ALTURA = 842
private const val MARGEM = 42
private const val LARGURA_UTIL = LARGURA - 2 * MARGEM
private const val MARGEM_INFERIOR = 48
private const val LIMITE_CONTEUDO = ALTURA - MARGEM_INFERIOR

private val COR_MARCA = Color.rgb(0, 87, 184) // UpcaBrandBlue #0057B8
private val COR_TITULO = Color.rgb(16, 24, 40)
private val COR_TEXTO = Color.rgb(54, 65, 83)
private val COR_SUAVE = Color.rgb(106, 114, 130)
private val COR_BORDA = Color.rgb(229, 231, 235)
private val COR_CARTAO = Color.rgb(248, 250, 252)
private val COR_TABELA_CABECALHO = Color.rgb(243, 244, 246)
private val COR_SUCESSO = Color.rgb(5, 150, 105)
private val COR_ERRO = Color.rgb(217, 45, 32)
private val COR_CINZA_BARRA = Color.rgb(148, 163, 184)
private val COR_AVISO = Color.rgb(180, 83, 9)

private data class ColunaTabela(val largura: Int, val texto: String, val estilo: TextPaint)

internal fun gerarPdf(periodo: PeriodoRelatorio, linhas: List<LinhaRelatorio>): ByteArray =
    gerarPdf(periodo, linhas, DadosCabecalhoRelatorio())

internal fun gerarPdf(
    periodo: PeriodoRelatorio,
    linhas: List<LinhaRelatorio>,
    cabecalho: DadosCabecalhoRelatorio
): ByteArray {
    val saida = ByteArrayOutputStream()
    val documento = PdfDocument()
    try {
        val inicioTexto = formatarData(periodo.inicio)
        val fimTexto = formatarData(periodo.fimExclusivo - 1)
        val periodoTexto = "Período: de $inicioTexto a $fimTexto"
        val emissaoTexto = "Emitido em ${formatarData(System.currentTimeMillis())}"

        val corpo = criarTexto(9.5f, COR_TEXTO)
        val corpoNegrito = criarTexto(9.5f, COR_TITULO, negrito = true)
        val corpoSuave = criarTexto(9f, COR_SUAVE)
        val secaoPaint = criarTexto(12.5f, COR_TITULO, negrito = true)
        val tabelaCabecalhoPaint = criarTexto(8.5f, COR_TITULO, negrito = true)
        val bannerTituloPaint = criarTexto(17f, Color.WHITE, negrito = true)
        val bannerSubtituloPaint = criarTexto(10.5f, Color.argb(235, 255, 255, 255))
        val bannerMetaPaint = criarTexto(9.5f, Color.argb(215, 255, 255, 255))
        val percentagemPaint = criarTexto(17f, COR_MARCA, negrito = true)
        val rodapeEsquerdaPaint = criarTexto(8.5f, COR_SUAVE)
        val rodapeDireitaPaint = criarTexto(8.5f, COR_SUAVE).apply { textAlign = Paint.Align.RIGHT }

        val pacienteTexto = listOfNotNull(
            cabecalho.nomeUtente?.trim()?.takeIf { it.isNotEmpty() },
            cabecalho.numeroUtente?.trim()?.takeIf { it.isNotEmpty() }?.let { "Nº utente: $it" }
        ).joinToString(" · ")

        val paginasVirtuais = mutableListOf<MutableList<(Canvas) -> Unit>>()
        var comandosAtuais = mutableListOf<(Canvas) -> Unit>()
        var y = 0
        var topoAtual = 0

        fun novaPaginaVirtual() {
            comandosAtuais = mutableListOf()
            paginasVirtuais.add(comandosAtuais)
            val ehPrimeira = paginasVirtuais.size == 1
            if (ehPrimeira) {
                val alturaBanner = if (pacienteTexto.isNotEmpty()) 96f else 78f
                val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_MARCA }
                comandosAtuais.add { canvas ->
                    canvas.drawRect(0f, 0f, LARGURA.toFloat(), alturaBanner, bannerPaint)
                    canvas.drawText("UpcaCare · Relatório clínico", MARGEM.toFloat(), 32f, bannerTituloPaint)
                    if (pacienteTexto.isNotEmpty()) {
                        canvas.drawText(pacienteTexto, MARGEM.toFloat(), 52f, bannerSubtituloPaint)
                        canvas.drawText(periodoTexto, MARGEM.toFloat(), 72f, bannerMetaPaint)
                        val metaDireita = TextPaint(bannerMetaPaint).apply { textAlign = Paint.Align.RIGHT }
                        canvas.drawText(emissaoTexto, (LARGURA - MARGEM).toFloat(), 72f, metaDireita)
                    } else {
                        canvas.drawText(periodoTexto, MARGEM.toFloat(), 54f, bannerMetaPaint)
                        val metaDireita = TextPaint(bannerMetaPaint).apply { textAlign = Paint.Align.RIGHT }
                        canvas.drawText(emissaoTexto, (LARGURA - MARGEM).toFloat(), 54f, metaDireita)
                    }
                }
                topoAtual = alturaBanner.toInt() + 18
            } else {
                val alturaBarra = 36f
                val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_MARCA }
                val barraTextoPaint = criarTexto(9f, Color.WHITE, negrito = true)
                val barraPeriodoPaint = criarTexto(8.5f, Color.argb(225, 255, 255, 255)).apply {
                    textAlign = Paint.Align.RIGHT
                }
                comandosAtuais.add { canvas ->
                    canvas.drawRect(0f, 0f, LARGURA.toFloat(), alturaBarra, bannerPaint)
                    canvas.drawText("UpcaCare · Relatório clínico", MARGEM.toFloat(), 23f, barraTextoPaint)
                    canvas.drawText(periodoTexto, (LARGURA - MARGEM).toFloat(), 23f, barraPeriodoPaint)
                }
                topoAtual = 52
            }
            y = topoAtual
        }

        fun garantirEspaco(alturaNecessaria: Int) {
            if (y > topoAtual && y + alturaNecessaria > LIMITE_CONTEUDO) {
                novaPaginaVirtual()
            }
        }

        fun escreverTexto(texto: String, estilo: TextPaint, espacoDepois: Int = 5, x: Int = MARGEM, largura: Int = LARGURA_UTIL) {
            val layout = StaticLayout.Builder.obtain(texto, 0, texto.length, estilo, largura)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
            for (indice in 0 until layout.lineCount) {
                val topo = layout.getLineTop(indice)
                val altura = layout.getLineBottom(indice) - topo
                if (y > topoAtual && y + altura > LIMITE_CONTEUDO) {
                    novaPaginaVirtual()
                }
                val yLinha = y
                comandosAtuais.add { canvas ->
                    canvas.save()
                    canvas.translate(x.toFloat(), (yLinha - topo).toFloat())
                    canvas.clipRect(0, topo, largura, topo + altura)
                    layout.draw(canvas)
                    canvas.restore()
                }
                y += altura
            }
            y += espacoDepois
        }

        fun escreverSecao(titulo: String, espacoMinimoConteudo: Int = 44) {
            garantirEspaco(28 + espacoMinimoConteudo)
            val yInicio = y
            val acentoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_MARCA }
            val divisorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COR_BORDA
                strokeWidth = 1f
            }
            comandosAtuais.add { canvas ->
                canvas.drawRoundRect(
                    RectF(MARGEM.toFloat(), yInicio + 2f, MARGEM + 3.5f, yInicio + 16f),
                    2f,
                    2f,
                    acentoPaint
                )
                canvas.drawText(titulo, MARGEM + 10f, yInicio + 14f, secaoPaint)
                canvas.drawLine(
                    MARGEM.toFloat(),
                    yInicio + 22f,
                    (LARGURA - MARGEM).toFloat(),
                    yInicio + 22f,
                    divisorPaint
                )
            }
            y += 28
        }

        fun desenharLinhaTabela(
            colunas: List<ColunaTabela>,
            fundo: Int? = null,
            bordaInferior: Boolean = true,
            repetirCabecalhoAoQuebrar: (() -> Unit)? = null
        ) {
            val espacoEntreColunas = 8
            val layouts = colunas.map { col ->
                val larguraCol = max(16, col.largura - espacoEntreColunas)
                StaticLayout.Builder.obtain(col.texto, 0, col.texto.length, col.estilo, larguraCol)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(false)
                    .build()
            }
            val alturaTexto = layouts.maxOfOrNull { it.height } ?: 12
            val alturaLinha = alturaTexto + 10
            if (y > topoAtual && y + alturaLinha > LIMITE_CONTEUDO) {
                novaPaginaVirtual()
                repetirCabecalhoAoQuebrar?.invoke()
            }
            val yLinha = y
            val fundoPaint = fundo?.let { cor -> Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor } }
            val divisorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COR_BORDA
                strokeWidth = 0.8f
            }
            val offsetsX = buildList {
                var xAtual = MARGEM + 4
                for (col in colunas) {
                    add(xAtual)
                    xAtual += col.largura
                }
            }
            comandosAtuais.add { canvas ->
                if (fundoPaint != null) {
                    canvas.drawRect(
                        MARGEM.toFloat(),
                        yLinha.toFloat(),
                        (LARGURA - MARGEM).toFloat(),
                        (yLinha + alturaLinha).toFloat(),
                        fundoPaint
                    )
                }
                layouts.forEachIndexed { idx, layout ->
                    canvas.save()
                    canvas.translate(offsetsX[idx].toFloat(), (yLinha + 5).toFloat())
                    layout.draw(canvas)
                    canvas.restore()
                }
                if (bordaInferior) {
                    canvas.drawLine(
                        MARGEM.toFloat(),
                        (yLinha + alturaLinha).toFloat(),
                        (LARGURA - MARGEM).toFloat(),
                        (yLinha + alturaLinha).toFloat(),
                        divisorPaint
                    )
                }
            }
            y += alturaLinha
        }

        // Iniciar primeira página virtual
        novaPaginaVirtual()

        val tomas = linhas.filterIsInstance<LinhaRelatorio.Toma>()
        val exames = linhas.filterIsInstance<LinhaRelatorio.Exame>()
        val sinais = linhas.filterIsInstance<LinhaRelatorio.SinalVital>()

        // 1. Cartão de resumo de adesão
        val resumoAdesao = calcularResumoAdesaoRelatorio(tomas)
        val alturaCartaoAdesao = 92
        garantirEspaco(alturaCartaoAdesao + 12)
        val yCartao = y
        comandosAtuais.add { canvas ->
            val rect = RectF(
                MARGEM.toFloat(),
                yCartao.toFloat(),
                (LARGURA - MARGEM).toFloat(),
                (yCartao + alturaCartaoAdesao).toFloat()
            )
            val fundoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_CARTAO }
            val bordaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COR_BORDA
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(rect, 8f, 8f, fundoPaint)
            canvas.drawRoundRect(rect, 8f, 8f, bordaPaint)

            canvas.drawText("Resumo de adesão à medicação", MARGEM + 14f, yCartao + 22f, corpoNegrito)
            val subtituloAdesao = if (resumoAdesao.total == 0) {
                "Sem tomas previstas neste período (excluindo canceladas)."
            } else {
                "${resumoAdesao.total} tomas previstas (excluindo canceladas)"
            }
            canvas.drawText(subtituloAdesao, MARGEM + 14f, yCartao + 36f, corpoSuave)

            val pctTexto = resumoAdesao.percentagem?.let { "$it%" } ?: "—"
            val pctPaint = TextPaint(percentagemPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(pctTexto, (LARGURA - MARGEM - 14).toFloat(), yCartao + 29f, pctPaint)

            // Barra empilhada horizontal
            val barraEsquerda = MARGEM + 14f
            val barraDireita = (LARGURA - MARGEM - 14).toFloat()
            val barraTopo = yCartao + 46f
            val barraFundo = yCartao + 56f
            val larguraBarra = barraDireita - barraEsquerda
            val barraRect = RectF(barraEsquerda, barraTopo, barraDireita, barraFundo)

            canvas.save()
            val clipPath = Path().apply { addRoundRect(barraRect, 5f, 5f, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            if (resumoAdesao.total == 0) {
                canvas.drawRect(barraRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_BORDA })
            } else {
                val totalF = resumoAdesao.total.toFloat()
                val wTomadas = larguraBarra * (resumoAdesao.tomadas / totalF)
                val wNaoTomadas = larguraBarra * (resumoAdesao.naoTomadas / totalF)
                var xBarra = barraEsquerda
                if (wTomadas > 0f) {
                    canvas.drawRect(
                        xBarra,
                        barraTopo,
                        xBarra + wTomadas,
                        barraFundo,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_SUCESSO }
                    )
                    xBarra += wTomadas
                }
                if (wNaoTomadas > 0f) {
                    canvas.drawRect(
                        xBarra,
                        barraTopo,
                        xBarra + wNaoTomadas,
                        barraFundo,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_ERRO }
                    )
                    xBarra += wNaoTomadas
                }
                if (xBarra < barraDireita) {
                    canvas.drawRect(
                        xBarra,
                        barraTopo,
                        barraDireita,
                        barraFundo,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_CINZA_BARRA }
                    )
                }
            }
            canvas.restore()

            // Legenda
            val legendas = listOf(
                Triple(COR_SUCESSO, "Tomadas: ${resumoAdesao.tomadas}", MARGEM + 14f),
                Triple(COR_ERRO, "Não tomadas: ${resumoAdesao.naoTomadas}", MARGEM + 150f),
                Triple(COR_CINZA_BARRA, "Sem registo: ${resumoAdesao.semRegisto}", MARGEM + 305f)
            )
            val yLegenda = yCartao + 75f
            for ((cor, textoLegenda, xLegenda) in legendas) {
                canvas.drawCircle(xLegenda + 4f, yLegenda - 3.5f, 3.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor })
                canvas.drawText(textoLegenda, xLegenda + 12f, yLegenda, corpoSuave)
            }
        }
        y += alturaCartaoAdesao + 16

        // 1b. Doenças crónicas registadas no perfil (quando indicadas)
        val doencas = cabecalho.doencasCronicas.map(String::trim).filter(String::isNotEmpty)
        if (doencas.isNotEmpty()) {
            escreverSecao("Doenças crónicas (${doencas.size})", espacoMinimoConteudo = 24)
            escreverTexto(doencas.joinToString(", "), corpo, espacoDepois = 12)
        }

        // 2. Medicação ativa
        val medsAtivos = cabecalho.medicamentosAtivos
        escreverSecao("Medicação ativa (${medsAtivos.size})")
        if (medsAtivos.isEmpty()) {
            escreverTexto("Sem medicação ativa registada.", corpoSuave, espacoDepois = 12)
        } else {
            fun cabecalhoMeds() {
                desenharLinhaTabela(
                    listOf(
                        ColunaTabela(190, "Medicamento", tabelaCabecalhoPaint),
                        ColunaTabela(145, "Dosagem / Frequência", tabelaCabecalhoPaint),
                        ColunaTabela(LARGURA_UTIL - 335, "Horários e dias", tabelaCabecalhoPaint)
                    ),
                    fundo = COR_TABELA_CABECALHO
                )
            }
            cabecalhoMeds()
            for (med in medsAtivos) {
                val nomeComPrincipio = if (med.principioAtivo.isNotBlank()) {
                    "${med.nome}\n(${med.principioAtivo})"
                } else {
                    med.nome
                }
                val dosagemFreq = listOfNotNull(
                    med.dosagem.takeIf { it.isNotBlank() },
                    med.frequencia.takeIf { it.isNotBlank() }
                ).joinToString(" · ").ifBlank { "—" }
                val horarios = med.horarios.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "—"
                val regraDias = formatarRegraDiasRelatorio(med.diasSemana, med.intervaloDias)
                val esquema = if (med.horariosPorDia.isNotEmpty()) pt.upcacare.app.ui.medicamentos.formatarResumoAgendaMedicamento(med).orEmpty()
                else if (regraDias != null) "$horarios\n$regraDias" else horarios

                desenharLinhaTabela(
                    listOf(
                        ColunaTabela(190, nomeComPrincipio, corpoNegrito),
                        ColunaTabela(145, dosagemFreq, corpo),
                        ColunaTabela(LARGURA_UTIL - 335, esquema, corpo)
                    ),
                    repetirCabecalhoAoQuebrar = ::cabecalhoMeds
                )
            }
            y += 12
        }

        // 3. Sinais vitais
        escreverSecao("Sinais vitais (${sinais.size})")
        if (sinais.isEmpty()) {
            escreverTexto("Sem sinais vitais neste período.", corpoSuave, espacoDepois = 12)
        } else {
            val registosSinais = sinais.map { sinal ->
                sinal to RegistoSinalVital(
                    tipo = sinal.tipo,
                    valorPrincipal = sinal.valorPrincipal,
                    valorSecundario = sinal.valorSecundario,
                    pulso = sinal.pulso,
                    dataHora = sinal.data,
                    nota = sinal.nota
                )
            }
            val linhasMedias = TipoSinalVital.entries.mapNotNull { tipo ->
                val doTipo = registosSinais.filter { it.first.tipo == tipo }.map { it.second }
                val media = calcularMediaSinais(doTipo) ?: return@mapNotNull null
                val sufixo = if (media.contagem == 1) "1 registo" else "${media.contagem} registos"
                "• ${tipo.rotulo}: média ${formatarMediaSinal(tipo, media)} ($sufixo)"
            }
            if (linhasMedias.isNotEmpty()) {
                escreverTexto("Médias no período:", corpoNegrito, espacoDepois = 2)
                linhasMedias.forEach { escreverTexto(it, corpo, espacoDepois = 2) }
                y += 6
            }

            fun cabecalhoSinais() {
                desenharLinhaTabela(
                    listOf(
                        ColunaTabela(105, "Data / Hora", tabelaCabecalhoPaint),
                        ColunaTabela(115, "Sinal vital", tabelaCabecalhoPaint),
                        ColunaTabela(130, "Medição", tabelaCabecalhoPaint),
                        ColunaTabela(LARGURA_UTIL - 350, "Estado / Nota", tabelaCabecalhoPaint)
                    ),
                    fundo = COR_TABELA_CABECALHO
                )
            }
            cabecalhoSinais()
            for ((sinal, registo) in registosSinais) {
                val nivel = classificarSinal(registo)?.rotulo
                val detalhe = listOfNotNull(
                    nivel,
                    sinal.momento?.takeIf { it.isNotBlank() },
                    sinal.nota.takeIf { it.isNotBlank() }
                ).joinToString(" · ").ifBlank { "—" }
                desenharLinhaTabela(
                    listOf(
                        ColunaTabela(105, formatarData(sinal.data, "dd/MM/yyyy HH:mm"), corpo),
                        ColunaTabela(115, sinal.tipo.rotulo, corpoNegrito),
                        ColunaTabela(130, formatarValorSinal(registo), corpo),
                        ColunaTabela(LARGURA_UTIL - 350, detalhe, corpoSuave)
                    ),
                    repetirCabecalhoAoQuebrar = ::cabecalhoSinais
                )
            }
            y += 12
        }

        // 4. Tomas de medicamentos
        escreverSecao("Tomas de medicamentos (${tomas.size})")
        if (tomas.isEmpty()) {
            escreverTexto("Sem tomas neste período.", corpoSuave, espacoDepois = 12)
        } else {
            fun cabecalhoTomas() {
                desenharLinhaTabela(
                    listOf(
                        ColunaTabela(105, "Prevista", tabelaCabecalhoPaint),
                        ColunaTabela(175, "Medicamento", tabelaCabecalhoPaint),
                        ColunaTabela(115, "Estado", tabelaCabecalhoPaint),
                        ColunaTabela(LARGURA_UTIL - 395, "Realizada", tabelaCabecalhoPaint)
                    ),
                    fundo = COR_TABELA_CABECALHO
                )
            }
            cabecalhoTomas()
            for (toma in tomas) {
                val estadoTexto = when (toma.estado) {
                    "realizada" -> "Tomada"
                    "nao_realizada" -> "Não tomada"
                    "pendente" -> "Por confirmar"
                    "cancelada" -> "Cancelada"
                    else -> "Por indicar"
                }
                val previstaTexto = toma.prevista?.let { formatarData(it, "dd/MM/yyyy HH:mm") } ?: "Independente"
                val realizadaTexto = toma.realizada?.let { formatarData(it, "dd/MM/yyyy HH:mm") } ?: "—"
                val estiloEstado = when (toma.estado) {
                    "realizada" -> criarTexto(9.5f, COR_SUCESSO, negrito = true)
                    "nao_realizada" -> criarTexto(9.5f, COR_ERRO, negrito = true)
                    "cancelada" -> criarTexto(9.5f, COR_AVISO)
                    else -> corpoSuave
                }
                desenharLinhaTabela(
                    listOf(
                        ColunaTabela(105, previstaTexto, corpo),
                        ColunaTabela(175, toma.nome, corpoNegrito),
                        ColunaTabela(115, estadoTexto, estiloEstado),
                        ColunaTabela(LARGURA_UTIL - 395, realizadaTexto, corpo)
                    ),
                    repetirCabecalhoAoQuebrar = ::cabecalhoTomas
                )
            }
            y += 12
        }

        // 5. Exames
        escreverSecao("Exames (${exames.size})")
        if (exames.isEmpty()) {
            escreverTexto("Sem exames neste período.", corpoSuave, espacoDepois = 8)
        } else {
            fun cabecalhoExames() {
                desenharLinhaTabela(
                    listOf(
                        ColunaTabela(105, "Data / Hora", tabelaCabecalhoPaint),
                        ColunaTabela(175, "Exame", tabelaCabecalhoPaint),
                        ColunaTabela(135, "Local", tabelaCabecalhoPaint),
                        ColunaTabela(LARGURA_UTIL - 415, "Estado", tabelaCabecalhoPaint)
                    ),
                    fundo = COR_TABELA_CABECALHO
                )
            }
            cabecalhoExames()
            for (exame in exames) {
                val estadoTexto = exame.estado
                    ?.takeIf { it.isNotBlank() }
                    ?.replace('_', ' ')
                    ?.replaceFirstChar { it.uppercase() }
                    ?: "—"
                desenharLinhaTabela(
                    listOf(
                        ColunaTabela(105, formatarData(exame.data, "dd/MM/yyyy HH:mm"), corpo),
                        ColunaTabela(175, exame.nome, corpoNegrito),
                        ColunaTabela(135, exame.local?.takeIf { it.isNotBlank() } ?: "—", corpo),
                        ColunaTabela(LARGURA_UTIL - 415, estadoTexto, corpoSuave)
                    ),
                    repetirCabecalhoAoQuebrar = ::cabecalhoExames
                )
            }
        }

        // Segunda passagem: desenhar todas as páginas com "Página X de Y" exato
        val totalPaginas = paginasVirtuais.size
        val linhaRodapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COR_BORDA
            strokeWidth = 0.8f
        }
        paginasVirtuais.forEachIndexed { indice, comandos ->
            val numeroPagina = indice + 1
            val pagina = documento.startPage(
                PdfDocument.PageInfo.Builder(LARGURA, ALTURA, numeroPagina).create()
            )
            val canvas = pagina.canvas
            comandos.forEach { desenhar -> desenhar(canvas) }
            canvas.drawLine(
                MARGEM.toFloat(),
                (ALTURA - 38).toFloat(),
                (LARGURA - MARGEM).toFloat(),
                (ALTURA - 38).toFloat(),
                linhaRodapePaint
            )
            canvas.drawText(
                "UpcaCare · Informação meramente informativa",
                MARGEM.toFloat(),
                (ALTURA - 22).toFloat(),
                rodapeEsquerdaPaint
            )
            canvas.drawText(
                "Página $numeroPagina de $totalPaginas",
                (LARGURA - MARGEM).toFloat(),
                (ALTURA - 22).toFloat(),
                rodapeDireitaPaint
            )
            documento.finishPage(pagina)
        }

        documento.writeTo(saida)
    } finally {
        documento.close()
    }
    return saida.toByteArray()
}

private fun criarTexto(tamanho: Float, cor: Int, negrito: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = cor
    textSize = tamanho
    typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
}
