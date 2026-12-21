package pt.upcacare.app.ui.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTitle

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
    UpcaCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = UpcaError.copy(alpha = 0.3f)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UpcaIconBadge(icon = Icons.Filled.Warning, tint = UpcaError, containerColor = UpcaErrorSoft)
                Text(titulo, color = UpcaError, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onAbrir, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(atalho, color = UpcaBlue, fontWeight = FontWeight.SemiBold)
                }
            }
            avisos.take(3).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = UpcaTitle) }
            val restantes = avisos.size - 3
            if (restantes > 0) {
                Text(
                    if (restantes == 1) "Mais 1 aviso" else "Mais $restantes avisos",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
            }
        }
    }
}
