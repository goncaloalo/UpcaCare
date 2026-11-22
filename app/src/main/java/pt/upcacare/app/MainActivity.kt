package pt.upcacare.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val database = DemoStore.database(applicationContext)
        setContent { MaterialTheme { DemoScreen(database.doses()) } }
    }
}

private object DemoStore {
    @Volatile private var instance: DemoDatabase? = null
    fun database(context: android.content.Context): DemoDatabase = instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(context, DemoDatabase::class.java, "demo.db").build()
            .also { instance = it }
    }
}

@Composable
private fun DemoScreen(doses: DemoDatabase.DoseDao) {
    var confirmed by remember { mutableStateOf<Boolean?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(doses) { confirmed = withContext(Dispatchers.IO) { doses.isConfirmed() } }
    Scaffold { padding ->
        Column(
            Modifier.padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("UpcaCare", style = MaterialTheme.typography.headlineLarge)
            Text("Demonstração com dados fictícios")
            Text("Toma de exemplo", style = MaterialTheme.typography.titleLarge)
            Text(when (confirmed) {
                true -> "Toma confirmada"
                false -> "Por confirmar"
                null -> "A carregar…"
            })
            Button(enabled = confirmed != null && !saving, onClick = {
                val next = confirmed == false
                saving = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            if (next) doses.confirm(DemoDatabase.DemoDose()) else doses.reset()
                        }
                        confirmed = next
                    } finally { saving = false }
                }
            }) { Text(if (confirmed == true) "Reiniciar demonstração" else "Confirmar toma") }
        }
    }
}
