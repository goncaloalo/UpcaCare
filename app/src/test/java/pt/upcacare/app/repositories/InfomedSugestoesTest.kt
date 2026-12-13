package pt.upcacare.app.repositories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InfomedSugestoesTest {

    @Test
    fun extraiSessaoEViewStateDeHtmlDoInfomed() {
        val html = """
            <form id="mainForm" name="mainForm" method="post" action="/INFOMED-fo/index.xhtml;jsessionid=ABC123.fo1">
                <input type="hidden" name="javax.faces.ViewState" id="j_id1:javax.faces.ViewState:0" value="12345:-67890" />
            </form>
        """.trimIndent()

        val sessao = extrairSessaoInfomed(html)
        assertEquals(
            SessaoFormularioInfomed("/INFOMED-fo/index.xhtml;jsessionid=ABC123.fo1", "12345:-67890"),
            sessao
        )
    }

    @Test
    fun rejeitaActionForaDoInfomed() {
        val html = """
            <form id="mainForm" action="https://evil.example/steal">
                <input type="hidden" name="javax.faces.ViewState" value="123" />
            </form>
        """.trimIndent()

        assertNull(extrairSessaoInfomed(html))
    }

    @Test
    fun extraiEDescodificaSugestoesDoXml() {
        val xml = """
            <?xml version='1.0' encoding='UTF-8'?>
            <partial-response id="j_id1"><changes><update id="mainForm:acMinLength"><![CDATA[
            <table><tbody>
            <tr data-item-value="Ácido acetilsalicílico &amp; Cafeína"><td>Ácido</td></tr>
            <tr data-item-value="Ben-U-Ron"><td>Ben-U-Ron</td></tr>
            <tr data-item-value="Ben-U-Ron"><td>Duplicado</td></tr>
            </tbody></table>
            ]]></update></changes></partial-response>
        """.trimIndent()

        assertEquals(
            listOf("Ácido acetilsalicílico & Cafeína", "Ben-U-Ron"),
            extrairSugestoesInfomed(xml)
        )
    }

    @Test
    fun detetaRedirecionamentoDeSessaoExpirada() {
        val xml = """
            <?xml version='1.0' encoding='UTF-8'?>
            <partial-response id="j_id1"><redirect url="/INFOMED-fo/error/commonException.xhtml"></redirect></partial-response>
        """.trimIndent()

        assertNull(extrairSugestoesInfomed(xml))
    }

    @Test
    fun ordenaPrefixosEInicioDePalavraPrimeiro() {
        val itens = listOf(
            "Albendazol",
            "Paracetamol ben-u-ron",
            "Ácido salicílico + Nicotinato de benzilo",
            "Ben-U-Ron",
            "Ben-u-gripe"
        )

        val ordenados = ordenarSugestoesInfomed(itens, "ben")
        assertEquals(
            listOf(
                "Ben-u-gripe",
                "Ben-U-Ron",
                "Ácido salicílico + Nicotinato de benzilo",
                "Paracetamol ben-u-ron",
                "Albendazol"
            ),
            ordenados
        )
    }

    @Test
    fun ignoraAcentosAoOrdenarSugestoes() {
        val itens = listOf("Paracetamol", "Ácido fólico", "Ciprofloxacina")
        val ordenados = ordenarSugestoesInfomed(itens, "aci")
        assertEquals(listOf("Ácido fólico", "Ciprofloxacina", "Paracetamol"), ordenados)
    }
}
