package pt.upcacare.app.ui.stock

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockTest {
    @Test
    fun descontaApenasAsTomasPosterioresAoInventario() {
        val inventario = Timestamp(100L, 0)
        val tomas = listOf(Timestamp(98L, 0), inventario, Timestamp(100L, 1), Timestamp(101L, 0))
        assertEquals(2L, calcularStock(4L, inventario, tomas))
    }

    @Test
    fun mantemOStockEmZeroQuandoAsTomasExcedemOInventario() {
        assertEquals(0L, calcularStock(1L, Timestamp(100L, 0), listOf(Timestamp(101L, 0), Timestamp(102L, 0))))
    }

    @Test
    fun sugereReposicaoAoAtingirOLimite() {
        val stock = StockMedicamento("med", "Medicamento", "", 4L, 3L)
        assertFalse(stock.repor)
        assertFalse(stock.copy(disponivel = null).repor)
        assertTrue(stock.copy(disponivel = 3L).repor)
        assertTrue(stock.copy(disponivel = 0L).repor)
    }
}
