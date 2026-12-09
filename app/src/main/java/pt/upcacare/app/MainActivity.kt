package pt.upcacare.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import dagger.hilt.android.AndroidEntryPoint
import pt.upcacare.app.ui.components.MyTopBar
import pt.upcacare.app.ui.exames.ExamesView
import pt.upcacare.app.ui.home.HomeView
import pt.upcacare.app.ui.login.LoginView
import pt.upcacare.app.ui.medicamentos.MedicamentosView
import pt.upcacare.app.ui.profile.ProfileView
import pt.upcacare.app.ui.register.RegisterView
import pt.upcacare.app.ui.theme.UpcaCareTheme

const val TAG = "UpcaCare"

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val navController = rememberNavController()
            var title by remember { mutableStateOf("UpcaCare") }
            var isBaseScreen by remember { mutableStateOf(true) }
            var topBarActions by remember { mutableStateOf<@Composable () -> Unit>({}) }

            // Se já há sessão iniciada, arranca diretamente na Home
            val startDestination = remember {
                if (Firebase.auth.currentUser != null) Screen.Home.route else Screen.Login.route
            }

            UpcaCareTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        MyTopBar(
                            navController = navController,
                            title = title,
                            isBaseScreen = isBaseScreen,
                            actions = topBarActions
                        )
                    },
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(route = Screen.Home.route) {
                            isBaseScreen = true
                            title = "Home"
                            topBarActions = {
                                Text(
                                    "Logout",
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .clickable {
                                            Firebase.auth.signOut()
                                            navController.navigate(Screen.Login.route) {
                                                popUpTo(Screen.Home.route) { inclusive = true }
                                            }
                                        }
                                )
                            }
                            HomeView(
                                onExames = { navController.navigate(Screen.Exames.route) },
                                onMedicamentos = { navController.navigate(Screen.Medicamentos.route) },
                                onPerfil = { navController.navigate(Screen.Profile.route) }
                            )
                        }
                        composable(route = Screen.Exames.route) {
                            isBaseScreen = false
                            title = "Exames"
                            topBarActions = {}
                            ExamesView()
                        }
                        composable(route = Screen.Medicamentos.route) {
                            isBaseScreen = false
                            title = "Medicamentos"
                            topBarActions = {}
                            MedicamentosView()
                        }
                        composable(route = Screen.Profile.route) {
                            isBaseScreen = false
                            title = "O meu perfil"
                            topBarActions = {}
                            ProfileView()
                        }
                        composable(route = Screen.Login.route) {
                            isBaseScreen = true
                            title = "Login"
                            topBarActions = {}
                            LoginView(
                                navController = navController
                            )
                        }
                        composable(route = Screen.Register.route) {
                            isBaseScreen = false
                            title = "Registo"
                            topBarActions = {}
                            RegisterView(
                                navController = navController
                            )
                        }
                    }
                }
            }
        }
    }
}

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Login : Screen("login")
    object Register : Screen("register")
    object Exames : Screen("exames")
    object Medicamentos : Screen("medicamentos")
    object Profile : Screen("profile")
}