package pt.upcacare.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import pt.upcacare.app.repositories.AtualizarTomasWorker
import pt.upcacare.app.repositories.AuditoriaRepository
import pt.upcacare.app.repositories.AlarmesTomas
import pt.upcacare.app.repositories.NotificacoesHelper
import pt.upcacare.app.repositories.NotificacoesWorker
import pt.upcacare.app.ui.alertas.AlertasView
import pt.upcacare.app.ui.assistente.AssistenteView
import pt.upcacare.app.ui.assistente.AtalhoAssistente
import pt.upcacare.app.ui.calendario.CalendarioView
import pt.upcacare.app.ui.components.MyTopBar
import pt.upcacare.app.ui.exames.ExamesView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import pt.upcacare.app.ui.home.HomeView
import pt.upcacare.app.ui.home.HomeViewModel
import pt.upcacare.app.ui.login.AssistantIcon
import pt.upcacare.app.ui.login.LoginView
import pt.upcacare.app.ui.medicamentos.AdicionarMedicamentoView
import pt.upcacare.app.ui.medicamentos.MedicamentosView
import pt.upcacare.app.ui.profile.ProfileView
import pt.upcacare.app.ui.register.RegisterView
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaCareTheme
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted

const val TAG = "UpcaCare"

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val protecao by lazy { Protecao(this) }

    override fun onStop() {
        if (!isChangingConfigurations) protecao.bloquear()
        super.onStop()
    }

    override fun onStart() {
        super.onStart()
        protecao.verificar()
        AtualizarTomasWorker.agendar(this)
        NotificacoesWorker.agendar(this)
        // Se o utilizador acabou de dar a permissão de alarmes exatos, volta a agendar os alarmes
        AlarmesTomas.reagendar(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            if (protecao.bloqueada) {
                UpcaCareTheme { protecao.Desbloquear() }
            }
            val navController = rememberNavController()
            val pagerState = rememberPagerState(initialPage = 0) { ITENS_NAVEGACAO.size }
            val uiScope = rememberCoroutineScope()
            var title by remember { mutableStateOf("UpcaCare") }
            var isBaseScreen by remember { mutableStateOf(true) }
            var rotaComVoltar by rememberSaveable { mutableStateOf<String?>(null) }
            var topBarActions by remember { mutableStateOf<@Composable () -> Unit>({}) }
            var acoesPrincipais by remember { mutableStateOf<@Composable () -> Unit>({}) }

            // Se já há sessão iniciada, arranca diretamente na Home
            val startDestination = remember {
                if (Firebase.auth.currentUser != null) Screen.Home.route else Screen.Login.route
            }

            val entradaAtual by navController.currentBackStackEntryAsState()
            val rotaAtual = entradaAtual?.destination?.route
            val ecraAutenticacao = rotaAtual == Screen.Login.route || rotaAtual == Screen.Register.route

            UpcaCareTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = UpcaBackground,
                    bottomBar = {
                        // Barra de navegação inferior nos ecrãs principais (depois do login)
                        if (ITENS_NAVEGACAO.any { it.screen.route == rotaAtual }) {
                            Column {
                                HorizontalDivider(thickness = 1.dp, color = UpcaBorder)
                                NavigationBar(
                                    containerColor = Color.White,
                                    tonalElevation = 0.dp
                                ) {
                                    ITENS_NAVEGACAO.forEachIndexed { index, item ->
                                        val selecionado = if (rotaAtual == Screen.Home.route) {
                                            pagerState.currentPage == index
                                        } else {
                                            rotaAtual == item.screen.route
                                        }
                                        NavigationBarItem(
                                            selected = selecionado,
                                            onClick = {
                                                rotaComVoltar = null
                                                if (item.screen == Screen.Medicamentos) {
                                                    AtualizarTomasWorker.agendar(this@MainActivity)
                                                }
                                                if (rotaAtual == Screen.Home.route) {
                                                    if (pagerState.currentPage != index) {
                                                        uiScope.launch { pagerState.animateScrollToPage(index) }
                                                    }
                                                } else {
                                                    if (!navController.popBackStack(Screen.Home.route, false)) {
                                                        navController.navigate(Screen.Home.route) { launchSingleTop = true }
                                                    }
                                                    uiScope.launch { pagerState.scrollToPage(index) }
                                                }
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = UpcaBlue,
                                                selectedTextColor = UpcaBlue,
                                                indicatorColor = UpcaBlueSoft,
                                                unselectedIconColor = UpcaMuted,
                                                unselectedTextColor = UpcaMuted
                                            ),
                                            icon = { Icon(item.icone, contentDescription = item.rotulo) },
                                            label = {
                                                Text(
                                                    item.rotulo,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (selecionado) FontWeight.SemiBold else FontWeight.Medium
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    topBar = {
                        if (!ecraAutenticacao) {
                            val mostrarAcoesPrincipais = ITENS_NAVEGACAO.any { it.screen.route == rotaAtual }
                            MyTopBar(
                                navController = navController,
                                title = title,
                                isBaseScreen = isBaseScreen,
                                showBrand = rotaAtual == Screen.Home.route && pagerState.currentPage == 0,
                                actions = if (mostrarAcoesPrincipais) acoesPrincipais else topBarActions
                            )
                        }
                    },
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = if (ecraAutenticacao) Modifier else Modifier.padding(innerPadding)
                    ) {
                        composable(route = Screen.Home.route) {
                            isBaseScreen = true
                            title = "UpcaCare"
                            // Toque no widget dos passos: abre logo a página de detalhes
                            LaunchedEffect(Unit) {
                                if (intent.getStringExtra("abrir_rota") == "mais/saude" && Firebase.auth.currentUser != null) {
                                    intent.removeExtra("abrir_rota")
                                    navController.navigate("mais/saude")
                                }
                            }
                            val homeViewModel: HomeViewModel = hiltViewModel()
                            val homeState by homeViewModel.estado.collectAsState()
                            val alertasPorLer = homeState.alertasPorLer
                            LaunchedEffect(Unit) {
                                rotaComVoltar = null
                                protecao.verificar()
                            }
                            // Android 13+: pede a permissão para mostrar notificações (RF19, RF20, RF21).
                            val pedirNotificacoes = rememberLauncherForActivityResult(
                                ActivityResultContracts.RequestPermission()
                            ) { }
                            // Android 14+: permissão para os avisos de toma aparecerem em ecrã inteiro
                            var pedirEcraInteiro by remember { mutableStateOf(false) }
                            // Permissão "aparecer sobre outras aplicações": o aviso abre como um despertador, mesmo com o telemóvel em uso
                            var pedirSobrepor by remember { mutableStateOf(false) }
                            // Android 12+: permissão para os alarmes tocarem à hora exata
                            var pedirAlarmeExato by remember { mutableStateOf(false) }
                            LaunchedEffect(protecao.bloqueada) {
                                if (protecao.bloqueada) return@LaunchedEffect
                                val uid = Firebase.auth.currentUser?.uid
                                val usarSobreposicao = uid == null || NotificacoesHelper.sobreposicaoAtiva(this@MainActivity, uid)
                                if (!AlarmesTomas.podeAgendarExatos(this@MainActivity)) {
                                    pedirAlarmeExato = true
                                }
                                if (usarSobreposicao) {
                                    if (!NotificacoesHelper.podeUsarEcraInteiro(this@MainActivity)) {
                                        pedirEcraInteiro = true
                                    } else if (!Settings.canDrawOverlays(this@MainActivity)) {
                                        pedirSobrepor = true
                                    }
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !NotificacoesHelper.temPermissao(this@MainActivity)
                                ) {
                                    pedirNotificacoes.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            if (pedirAlarmeExato && !protecao.bloqueada) {
                                AlertDialog(
                                    onDismissRequest = { pedirAlarmeExato = false },
                                    title = { Text("Alarmes à hora certa") },
                                    text = {
                                        Text("Para o aviso do medicamento tocar à hora exata, permita \"Alarmes e lembretes\" à UpcaCare nas definições.")
                                    },
                                    confirmButton = {
                                        Button(onClick = {
                                            pedirAlarmeExato = false
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                startActivity(
                                                    Intent(
                                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                        Uri.parse("package:$packageName")
                                                    )
                                                )
                                            }
                                        }) { Text("Abrir definições") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { pedirAlarmeExato = false }) { Text("Agora não") }
                                    }
                                )
                            }
                            if (pedirEcraInteiro && !protecao.bloqueada) {
                                AlertDialog(
                                    onDismissRequest = {
                                        pedirEcraInteiro = false
                                        pedirSobrepor = !Settings.canDrawOverlays(this@MainActivity)
                                    },
                                    title = { Text("Avisos em ecrã inteiro") },
                                    text = {
                                        Text("Para o aviso do medicamento aparecer em ecrã inteiro, mesmo com o telemóvel bloqueado, permita \"Notificações em ecrã inteiro\" nas definições da aplicação.")
                                    },
                                    confirmButton = {
                                        Button(onClick = {
                                            pedirEcraInteiro = false
                                            pedirSobrepor = !Settings.canDrawOverlays(this@MainActivity)
                                            if (Build.VERSION.SDK_INT >= 34) {
                                                startActivity(
                                                    Intent(
                                                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                                        Uri.parse("package:$packageName")
                                                    )
                                                )
                                            }
                                        }) { Text("Abrir definições") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = {
                                            pedirEcraInteiro = false
                                            pedirSobrepor = !Settings.canDrawOverlays(this@MainActivity)
                                        }) { Text("Agora não") }
                                    }
                                )
                            }
                            if (pedirSobrepor && !protecao.bloqueada) {
                                AlertDialog(
                                    onDismissRequest = { pedirSobrepor = false },
                                    title = { Text("Aviso como despertador") },
                                    text = {
                                        Text("Para o aviso do medicamento abrir sozinho, como um despertador, mesmo quando está a usar o telemóvel, permita \"Aparecer sobre outras aplicações\" à UpcaCare.")
                                    },
                                    confirmButton = {
                                        Button(onClick = {
                                            pedirSobrepor = false
                                            startActivity(
                                                Intent(
                                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                    Uri.parse("package:$packageName")
                                                )
                                            )
                                        }) { Text("Abrir definições") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { pedirSobrepor = false }) { Text("Agora não") }
                                    }
                                )
                            }
                            val homeActions: @Composable () -> Unit = {
                                IconButton(
                                    onClick = { navController.navigate(Screen.Assistente.route) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = AssistantIcon,
                                        contentDescription = "Assistente virtual",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { navController.navigate(Screen.Alertas.route) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Notifications,
                                            contentDescription = "Alertas e lembretes",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (alertasPorLer > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 3.dp, y = (-2).dp)
                                                    .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                                                    .background(UpcaError, CircleShape)
                                                    .border(1.dp, UpcaBlue, CircleShape)
                                                    .padding(horizontal = 3.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (alertasPorLer > 99) "99+" else alertasPorLer.toString(),
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    lineHeight = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { navController.navigate("mais") },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = "Mais",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            LaunchedEffect(alertasPorLer) {
                                acoesPrincipais = homeActions
                            }
                            LaunchedEffect(pagerState.currentPage) {
                                isBaseScreen = true
                                topBarActions = {}
                                when (pagerState.currentPage) {
                                    0 -> title = "UpcaCare"
                                    1 -> {
                                        title = "Medicamentos"
                                        AtualizarTomasWorker.agendar(this@MainActivity)
                                    }
                                    2 -> title = "Calendário"
                                    3 -> title = "Exames"
                                    4 -> title = "O meu perfil"
                                }
                            }
                            BackHandler(enabled = pagerState.currentPage != 0) {
                                uiScope.launch { pagerState.animateScrollToPage(0) }
                            }
                            val realizarLogout: () -> Unit = {
                                uiScope.launch {
                                    // RF03 – regista o logout na auditoria antes de terminar a sessão.
                                    Firebase.auth.currentUser?.uid?.let { uid ->
                                        withTimeoutOrNull(3000) {
                                            AuditoriaRepository(FirebaseFirestore.getInstance())
                                                .registar(uid, "logout", "users", uid)
                                        }
                                    }
                                    Firebase.auth.signOut()
                                    rotaComVoltar = null
                                    pagerState.scrollToPage(0)
                                    pt.upcacare.app.widget.WidgetTomas.limpar(this@MainActivity)
                                    navController.navigate(Screen.Login.route) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize()
                            ) { pagina ->
                                when (pagina) {
                                    0 -> HomeView(
                                        onStock = { navController.navigate("mais/stock") },
                                        onSaude = { navController.navigate("mais/saude") },
                                        onReceitas = { navController.navigate("mais/receitas") },
                                        onExames = {
                                            rotaComVoltar = Screen.Exames.route
                                            navController.navigate(Screen.Exames.route)
                                        },
                                        onMedicamentos = {
                                            rotaComVoltar = Screen.Medicamentos.route
                                            AtualizarTomasWorker.agendar(this@MainActivity)
                                            navController.navigate(Screen.Medicamentos.route)
                                        },
                                        onCalendario = { uiScope.launch { pagerState.animateScrollToPage(2) } },
                                        onAlertas = { navController.navigate(Screen.Alertas.route) },
                                        onPerfil = { uiScope.launch { pagerState.animateScrollToPage(4) } }
                                    )
                                    1 -> MedicamentosView(
                                        onAdicionar = { navController.navigate(Screen.AdicionarMedicamento.route) }
                                    )
                                    2 -> CalendarioView()
                                    3 -> ExamesView()
                                    4 -> ProfileView(onLogout = realizarLogout)
                                }
                            }
                        }
                        composable("mais") {
                            title = "Mais"
                            isBaseScreen = false
                            topBarActions = {}
                            Mais(protecao) { navController.navigate(it) }
                        }
                        ferramentas.forEach { ferramenta ->
                            composable("mais/" + ferramenta.rota) {
                                title = ferramenta.titulo
                                isBaseScreen = false
                                topBarActions = {}
                                ferramenta.conteudo()
                            }
                        }
                        composable(route = Screen.Assistente.route) {
                            title = "Assistente virtual"
                            isBaseScreen = false
                            topBarActions = {}
                            AssistenteView(
                                onAtalho = { atalho ->
                                    when (atalho) {
                                        AtalhoAssistente.MEDICAMENTOS -> {
                                            rotaComVoltar = Screen.Medicamentos.route
                                            AtualizarTomasWorker.agendar(this@MainActivity)
                                            navController.navigate(Screen.Medicamentos.route)
                                        }
                                        AtalhoAssistente.EXAMES -> {
                                            rotaComVoltar = Screen.Exames.route
                                            navController.navigate(Screen.Exames.route)
                                        }
                                        AtalhoAssistente.CALENDARIO -> navController.navigate(Screen.Calendario.route)
                                        AtalhoAssistente.ALERTAS -> navController.navigate(Screen.Alertas.route)
                                        AtalhoAssistente.STOCK -> navController.navigate("mais/stock")
                                        AtalhoAssistente.RECEITAS -> navController.navigate("mais/receitas")
                                        AtalhoAssistente.ESTATISTICAS -> navController.navigate("mais/adesao")
                                    }
                                }
                            )
                        }
                        composable(route = Screen.Calendario.route) {
                            isBaseScreen = true
                            title = "Calendário"
                            topBarActions = {}
                            CalendarioView()
                        }
                        composable(route = Screen.Exames.route) {
                            isBaseScreen = rotaComVoltar != Screen.Exames.route
                            title = "Exames"
                            topBarActions = {}
                            ExamesView()
                        }
                        composable(route = Screen.Medicamentos.route) {
                            isBaseScreen = rotaComVoltar != Screen.Medicamentos.route
                            title = "Medicamentos"
                            topBarActions = {}
                            MedicamentosView(onAdicionar = { navController.navigate(Screen.AdicionarMedicamento.route) })
                        }
                        composable(route = Screen.AdicionarMedicamento.route) {
                            isBaseScreen = false
                            title = "Adicionar medicamento"
                            topBarActions = {}
                            AdicionarMedicamentoView(
                                onGuardado = {
                                    AtualizarTomasWorker.agendar(this@MainActivity)
                                    navController.popBackStack()
                                }
                            )
                        }
                        composable(route = Screen.Alertas.route) {
                            isBaseScreen = false
                            title = "Alertas e lembretes"
                            topBarActions = {}
                            AlertasView()
                        }
                        composable(route = Screen.Profile.route) {
                            isBaseScreen = true
                            title = "O meu perfil"
                            topBarActions = {}
                            val scope = rememberCoroutineScope()
                            ProfileView(
                                onLogout = {
                                    scope.launch {
                                        // RF03 – regista o logout na auditoria antes de terminar a sessão.
                                        Firebase.auth.currentUser?.uid?.let { uid ->
                                            withTimeoutOrNull(3000) {
                                                AuditoriaRepository(FirebaseFirestore.getInstance())
                                                    .registar(uid, "logout", "users", uid)
                                            }
                                        }
                                        Firebase.auth.signOut()
                                        rotaComVoltar = null
                                        pt.upcacare.app.widget.WidgetTomas.limpar(this@MainActivity)
                                        navController.navigate(Screen.Login.route) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                }
                            )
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
    object AdicionarMedicamento : Screen("adicionar-medicamento")
    object Profile : Screen("profile")
    object Alertas : Screen("alertas")
    object Assistente : Screen("assistente")
    object Calendario : Screen("calendario")
}

private data class ItemNavegacao(val screen: Screen, val rotulo: String, val icone: ImageVector)

private val ITENS_NAVEGACAO = listOf(
    ItemNavegacao(Screen.Home, "Início", Icons.Filled.Home),
    ItemNavegacao(Screen.Medicamentos, "Medicamentos", Icons.Filled.Favorite),
    ItemNavegacao(Screen.Calendario, "Calendário", Icons.Filled.DateRange),
    ItemNavegacao(Screen.Exames, "Exames", Icons.Filled.Info),
    ItemNavegacao(Screen.Profile, "Perfil", Icons.Filled.Person)
)