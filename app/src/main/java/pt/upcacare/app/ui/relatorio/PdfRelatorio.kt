package pt.upcacare.app.ui.relatorio

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.classificarSinal
import pt.upcacare.app.ui.sinais.formatarValorSinal
import java.io.ByteArrayOutputStream

private const val LARGURA = 595
private const val ALTURA = 842
private const val MARGEM = 42

internal fun gerarPdf(periodo: PeriodoRelatorio, linhas: List<LinhaRelatorio>): ByteArray {
    val saida = ByteArrayOutputStream()
    val documento = PdfDocument()
    try {
        val corpo = criarTexto(11f)
        val titulo = criarTexto(20f, negrito = true)
        val subtitulo = criarTexto(14f, negrito = true)
        var numeroPagina = 0

        fun novaPagina() = documento.startPage(
            PdfDocument.PageInfo.Builder(LARGURA, ALTURA, ++numeroPagina).create()
        ).apply {
            canvas.drawText("UpcaCare · Relatório de saúde", MARGEM.toFloat(), 51f, titulo)
            val inicio = formatarData(periodo.inicio)
            val fim = formatarData(periodo.fimExclusivo - 1)
            canvas.drawText("Período de $inicio a $fim", MARGEM.toFloat(), 73f, corpo)
            canvas.drawText("Página $numeroPagina", MARGEM.toFloat(), ALTURA - 28f, corpo)
        }

        var pagina = novaPagina()
        var y = 94

        fun escrever(texto: String, estilo: TextPaint, reservarDepois: Int = 0) {
            val layout = StaticLayout.Builder.obtain(texto, 0, texto.length, estilo, LARGURA - 2 * MARGEM)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
            if (layout.height + reservarDepois <= ALTURA - MARGEM - 94 &&
                y + layout.height + reservarDepois > ALTURA - MARGEM
            ) {
                documento.finishPage(pagina)
                pagina = novaPagina()
                y = 94
            }
            for (indice in 0 until layout.lineCount) {
                val topo = layout.getLineTop(indice)
                val altura = layout.getLineBottom(indice) - topo
                if (y + altura > ALTURA - MARGEM) {
                    documento.finishPage(pagina)
                    pagina = novaPagina()
                    y = 94
                }
                val canvas = pagina.canvas
                canvas.save()
                canvas.translate(MARGEM.toFloat(), (y - topo).toFloat())
                canvas.clipRect(0, topo, LARGURA - 2 * MARGEM, topo + altura)
                layout.draw(canvas)
                canvas.restore()
                y += altura
            }
            y += 6
        }

        val tomas = linhas.filterIsInstance<LinhaRelatorio.Toma>()
        escrever("Tomas de medicamentos (${tomas.size})", subtitulo, reservarDepois = 22)
        if (tomas.isEmpty()) escrever("Sem tomas neste período.", corpo)
        for (toma in tomas) {
            val estado = when (toma.estado) {
                "realizada" -> "Tomada"
                "nao_realizada" -> "Não tomada"
                "pendente" -> "Por confirmar"
                "cancelada" -> "Cancelada"
                else -> "Estado por indicar"
            }
            val prevista = toma.prevista?.let { "Prevista: ${formatarData(it, "dd/MM/yyyy HH:mm")}" }
            val realizada = toma.realizada?.let { "Realizada: ${formatarData(it, "dd/MM/yyyy HH:mm")}" }
            escrever(listOfNotNull(toma.nome, estado, prevista, realizada).joinToString(" · "), corpo)
        }

        y += 12
        val exames = linhas.filterIsInstance<LinhaRelatorio.Exame>()
        escrever("Exames (${exames.size})", subtitulo, reservarDepois = 22)
        if (exames.isEmpty()) escrever("Sem exames neste período.", corpo)
        for (exame in exames) {
            val estado = exame.estado?.takeIf { it.isNotBlank() }?.replace('_', ' ')
            escrever(
                listOfNotNull(formatarData(exame.data, "dd/MM/yyyy HH:mm"), exame.nome, exame.local, estado)
                    .joinToString(" · "),
                corpo
            )
        }

        y += 12
        val sinais = linhas.filterIsInstance<LinhaRelatorio.SinalVital>()
        escrever("Sinais vitais (${sinais.size})", subtitulo, reservarDepois = 22)
        if (sinais.isEmpty()) escrever("Sem sinais vitais neste período.", corpo)
        for (sinal in sinais) {
            val registo = RegistoSinalVital(
                tipo = sinal.tipo,
                valorPrincipal = sinal.valorPrincipal,
                valorSecundario = sinal.valorSecundario,
                pulso = sinal.pulso,
                dataHora = sinal.data,
                nota = sinal.nota
            )
            val nivel = classificarSinal(registo)?.rotulo
            val nota = sinal.nota.takeIf { it.isNotBlank() }
            escrever(
                listOfNotNull(
                    formatarData(sinal.data, "dd/MM/yyyy HH:mm"),
                    sinal.tipo.rotulo,
                    formatarValorSinal(registo),
                    nivel,
                    nota
                ).joinToString(" · "),
                corpo
            )
        }

        documento.finishPage(pagina)
        documento.writeTo(saida)
    } finally {
        documento.close()
    }
    return saida.toByteArray()
}

private fun criarTexto(tamanho: Float, negrito: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.BLACK
    textSize = tamanho
    typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
}
