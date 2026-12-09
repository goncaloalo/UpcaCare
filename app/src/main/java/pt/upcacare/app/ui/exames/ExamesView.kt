package pt.upcacare.app.ui.exames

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

// Ecrã vazio: a funcionalidade de exames será implementada mais tarde.
@Composable
fun ExamesView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Exames",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(8.dp)
        )
        Text("Ainda não existem exames.", modifier = Modifier.padding(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
fun ExamesViewPreview() {
    UpcaCareTheme {
        ExamesView()
    }
}
