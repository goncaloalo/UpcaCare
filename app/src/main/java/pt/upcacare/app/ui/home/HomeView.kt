package pt.upcacare.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import pt.upcacare.app.ui.theme.UpcaCareTheme

// Ecrã provisório: só confirma que o login/registo funcionou.
@Composable
fun HomeView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Sessão iniciada", modifier = Modifier.padding(8.dp))
        Text(Firebase.auth.currentUser?.email ?: "", modifier = Modifier.padding(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
fun HomeViewPreview() {
    UpcaCareTheme {
        HomeView()
    }
}
