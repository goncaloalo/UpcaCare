package pt.upcacare.app.ui.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

@Composable
fun AlertasStockEReceitas(onStock: () -> Unit, onReceitas: () -> Unit) {
    val stockViewModel: StockViewModel = hiltViewModel()
    val receitasViewModel: ReceitasViewModel = hiltViewModel()
    val stock by stockViewModel.estado.collectAsState(initial = null)
    val receitas by receitasViewModel.estado.collectAsState(initial = null)
    val hoje = diaLocal()
    val reposicoes = stock?.medicamentos.orEmpty().filter { it.repor }
    val validades = receitas?.receitas.orEmpty()
        .mapNotNull { receita ->
            val aviso = when (estadoReceita(receita.validade, hoje)) {
                ValidadeReceita.EXPIRADA -> "expirada"
                ValidadeReceita.A_EXPIRAR -> "a expirar"
                else -> return@mapNotNull null
            }
            "${receita.nome} · $aviso"
        }

    if (reposicoes.isNotEmpty()) {
        CartaoAvisos("Repor stock", reposicoes.map { it.nome }, "Ver stock", onStock)
    }
    if (validades.isNotEmpty()) {
        CartaoAvisos("Validade das receitas", validades, "Ver receitas", onReceitas)
    }
}

@Composable
private fun CartaoAvisos(titulo: String, avisos: List<String>, atalho: String, onAbrir: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titulo, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
            avisos.take(3).forEach { Text(it) }
            val restantes = avisos.size - 3
            if (restantes > 0) {
                Text(if (restantes == 1) "Mais 1 aviso" else "Mais $restantes avisos")
            }
            TextButton(onClick = onAbrir) { Text(atalho) }
        }
    }
}
