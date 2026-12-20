package pt.upcacare.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import pt.upcacare.app.ui.theme.UpcaCareTheme

@Composable
fun HomeView(
    modifier: Modifier = Modifier,
    onExames: () -> Unit = {},
    onMedicamentos: () -> Unit = {},
    onAlertas: () -> Unit = {},
    onPerfil: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Sessão iniciada",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(4.dp)
        )
        Text(
            Firebase.auth.currentUser?.email ?: "",
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Button(
            onClick = onExames,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text("Exames")
        }
        Button(
            onClick = onMedicamentos,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text("Medicamentos")
        }
        Button(
            onClick = onAlertas,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text("Alertas e lembretes")
        }
        OutlinedButton(
            onClick = onPerfil,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text("O meu perfil")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeViewPreview() {
    UpcaCareTheme {
        HomeView()
    }
}