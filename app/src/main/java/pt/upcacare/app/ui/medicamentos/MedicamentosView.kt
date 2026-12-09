package pt.upcacare.app.ui.medicamentos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.upcacare.app.ui.theme.UpcaCareTheme

// Ecrã vazio: a funcionalidade de medicamentos será implementada mais tarde.
@Composable
fun MedicamentosView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Medicamentos",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(8.dp)
        )
        Text("Ainda não existem medicamentos.", modifier = Modifier.padding(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
fun MedicamentosViewPreview() {
    UpcaCareTheme {
        MedicamentosView()
    }
}
