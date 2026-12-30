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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import pt.upcacare.app.repositories.AtualizarTomasWorker
import pt.upcacare.app.repositories.AlarmesTomas
import pt.upcacare.app.repositories.NotificacoesHelper
import pt.upcacare.app.repositories.NotificacoesWorker
import pt.upcacare.app.repositories.SessaoHelper
import pt.upcacare.app.ui.alertas.AlertasView
import pt.upcacare.app.ui.assistente.AssistenteView
import pt.upcacare.app.ui.assistente.AtalhoAssistente
import pt.upcacare.app.ui.calendario.CalendarioView
import pt.upcacare.app.ui.components.MyTopBar
import pt.upcacare.app.ui.cronic.CronicasView
import pt.upcacare.app.ui.documentos.DigitalizarDocumentoView
import pt.upcacare.app.ui.exames.ExamesView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.google.firebase.firestore.FirebaseFirestore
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
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle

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

            var temDoencas by remember { mutableStateOf(false) }
            LaunchedEffect(Firebase.auth.currentUser?.uid) {
                val uid = Firebase.auth.currentUser?.uid
                if (uid == null) {
                    temDoencas = false
                    return@LaunchedEffect
                }
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid)
                    .addSnapshotListener { snapshot, _ ->
                        val lista = (snapshot?.get("doencasCronicas") as? List<*>).orEmpty().filterIsInstance<String>()
                        temDoencas = lista.isNotEmpty()
                    }
            }

            val itensNavegacao = remember(temDoencas) {
                if (temDoencas) {
                    listOf(
                        ItemNavegacao(Screen.Home, "Início", Icons.Filled.Home),
                        ItemNavegacao(Screen.Medicamentos, "Medicamentos", Icons.Filled.Favorite),
                        ItemNavegacao(Screen.Cronicas, "Doenças", Icons.Filled.Info),
                        ItemNavegacao(Screen.Calendario, "Calendário", Icons.Filled.DateRange),
                        ItemNavegacao(Screen.Exames, "Exames", Icons.Filled.Info),
                        ItemNavegacao(Screen.Profile, "Perfil", Icons.Filled.Person)
                    )
                } else {
                    listOf(
                        ItemNavegacao(Screen.Home, "Início", Icons.Filled.Home),
                        ItemNavegacao(Screen.Medicamentos, "Medicamentos", Icons.Filled.Favorite),
                        ItemNavegacao(Screen.Calendario, "Calendário", Icons.Filled.DateRange),
                        ItemNavegacao(Screen.Exames, "Exames", Icons.Filled.Info),
                        ItemNavegacao(Screen.Profile, "Perfil", Icons.Filled.Person)
                    )
                }
            }

            val pagerState = rememberPagerState(initialPage = 0) { itensNavegacao.size }
            val uiScope = rememberCoroutineScope()
            var rotaComVoltar by rememberSaveable { mutableStateOf<String?>(null) }
            var acoesPrincipais by remember { mutableStateOf<@Composable () -> Unit>({}) }

            // Se já há sessão iniciada, arranca diretamente na Home
            val startDestination = remember {
                if (Firebase.auth.currentUser != null) Screen.Home.route else Screen.Login.route
            }

            val entradaAtual by navController.currentBackStackEntryAsState()
            val rotaAtual = entradaAtual?.destination?.route
            val ecraAutenticacao = rotaAtual == Screen.Login.route || rotaAtual == Screen.Register.route

            val title = remember(rotaAtual, pagerState.currentPage, temDoencas) {
                when (rotaAtual) {
                    Screen.Home.route -> {
                        val screen = itensNavegacao.getOrNull(pagerState.currentPage)?.screen
                        when (screen) {
                            Screen.Medicamentos -> "Medicamentos"
                            Screen.Cronicas -> "Doenças crónicas"
                            Screen.Calendario -> "Calendário"
                            Screen.Exames -> "Exames"
                            Screen.Profile -> "O meu perfil"
                            else -> "UpcaCare"
                        }
                    }
                    "mais" -> "Mais"
                    Screen.Assistente.route -> "Assistente virtual"
                    Screen.Calendario.route -> "Calendário"
                    Screen.Exames.route -> "Exames"
                    Screen.Medicamentos.route -> "Medicamentos"
                    Screen.Cronicas.route -> "Doenças crónicas"
                    Screen.AdicionarMedicamento.route -> "Adicionar medicamento"
                    Screen.DigitalizarDocumento.route -> "Digitalizar documento"
                    Screen.Alertas.route -> "Alertas e lembretes"
                    Screen.Profile.route -> "O meu perfil"
                    Screen.Login.route -> "Login"
                    Screen.Register.route -> "Registo"
                    else -> ferramentas.firstOrNull { "mais/${it.rota}" == rotaAtual }?.titulo ?: "UpcaCare"
                }
            }

            val isBaseScreen = remember(rotaAtual, rotaComVoltar) {
                when (rotaAtual) {
                    Screen.Home.route, Screen.Calendario.route, Screen.Profile.route, Screen.Cronicas.route, Screen.Login.route -> true
                    Screen.Exames.route -> rotaComVoltar != Screen.Exames.route
                    Screen.Medicamentos.route -> rotaComVoltar != Screen.Medicamentos.route
                    else -> false
                }
            }

            val irParaLogin: () -> Unit = {
                uiScope.launch {
                    rotaComVoltar = null
                    pagerState.scrollToPage(0)
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }

            val realizarLogout: () -> Unit = {
                uiScope.launch {
                    SessaoHelper.terminarSessao(this@MainActivity)
                    rotaComVoltar = null
                    pagerState.scrollToPage(0)
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }

            UpcaCareTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = UpcaBackground,
                    bottomBar = {
                        // Barra de navegação inferior nos ecrãs principais (depois do login)
                        if (itensNavegacao.any { it.screen.route == rotaAtual }) {
                            Column {
                                HorizontalDivider(thickness = 1.dp, color = UpcaBorder)
                                NavigationBar(
                                    containerColor = UpcaSurface,
                                    tonalElevation = 0.dp
                                ) {
                                    itensNavegacao.forEachIndexed { index, item ->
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
                            val mostrarAcoesPrincipais = itensNavegacao.any { it.screen.route == rotaAtual }
                            MyTopBar(
                                navController = navController,
                                title = title,
                                isBaseScreen = isBaseScreen,
                                showBrand = rotaAtual == Screen.Home.route && pagerState.currentPage == 0,
                                actions = if (mostrarAcoesPrincipais) acoesPrincipais else ({})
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
                            // Fluxo único de permissões necessárias para alarmes fiáveis (evita 3 diálogos seguidos)
                            var permissoesDispensadas by rememberSaveable { mutableStateOf(false) }
                            var faltaAlarmeExato by remember { mutableStateOf(false) }
                            var faltaEcraInteiro by remember { mutableStateOf(false) }
                            var faltaSobrepor by remember { mutableStateOf(false) }
                            LaunchedEffect(protecao.bloqueada) {
                                if (protecao.bloqueada) return@LaunchedEffect
                                val uid = Firebase.auth.currentUser?.uid
                                val usarSobreposicao = uid == null || NotificacoesHelper.sobreposicaoAtiva(this@MainActivity, uid)
                                faltaAlarmeExato = !AlarmesTomas.podeAgendarExatos(this@MainActivity)
                                faltaEcraInteiro = usarSobreposicao && !NotificacoesHelper.podeUsarEcraInteiro(this@MainActivity)
                                faltaSobrepor = usarSobreposicao && !Settings.canDrawOverlays(this@MainActivity)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !NotificacoesHelper.temPermissao(this@MainActivity)
                                ) {
                                    pedirNotificacoes.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            val mostrarPermissoes = !protecao.bloqueada && !permissoesDispensadas &&
                                (faltaAlarmeExato || faltaEcraInteiro || faltaSobrepor)
                            if (mostrarPermissoes) {
                                AlertDialog(
                                    containerColor = UpcaSurface,
                                    onDismissRequest = { permissoesDispensadas = true },
                                    title = { Text("Configurar alarmes e avisos", color = UpcaTitle) },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                "Para os avisos de medicação tocarem à hora exata mesmo com o telemóvel bloqueado, ative as permissões em falta:",
                                                color = UpcaMuted,
                                                fontSize = 13.sp
                                            )
                                            if (faltaAlarmeExato && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text("Alarmes exatos", fontWeight = FontWeight.SemiBold, color = UpcaTitle, fontSize = 14.sp)
                                                        Text("Tocar exatamente à hora da toma", color = UpcaMuted, fontSize = 12.sp)
                                                    }
                                                    TextButton(onClick = {
                                                        startActivity(
                                                            Intent(
                                                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                                Uri.parse("package:$packageName")
                                                            )
                                                        )
                                                    }) { Text("Ativar", color = UpcaBlue, fontWeight = FontWeight.SemiBold) }
                                                }
                                            }
                                            if (faltaEcraInteiro && Build.VERSION.SDK_INT >= 34) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text("Ecrã inteiro", fontWeight = FontWeight.SemiBold, color = UpcaTitle, fontSize = 14.sp)
                                                        Text("Mostrar aviso sobre o ecrã bloqueado", color = UpcaMuted, fontSize = 12.sp)
                                                    }
                                                    TextButton(onClick = {
                                                        startActivity(
                                                            Intent(
                                                                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                                                Uri.parse("package:$packageName")
                                                            )
                                                        )
                                                    }) { Text("Ativar", color = UpcaBlue, fontWeight = FontWeight.SemiBold) }
                                                }
                                            }
                                            if (faltaSobrepor) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text("Aviso como despertador", fontWeight = FontWeight.SemiBold, color = UpcaTitle, fontSize = 14.sp)
                                                        Text("Abrir mesmo com outras apps em uso", color = UpcaMuted, fontSize = 12.sp)
                                                    }
                                                    TextButton(onClick = {
                                                        startActivity(
                                                            Intent(
                                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                                Uri.parse("package:$packageName")
                                                            )
                                                        )
                                                    }) { Text("Ativar", color = UpcaBlue, fontWeight = FontWeight.SemiBold) }
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        Button(onClick = { permissoesDispensadas = true }) { Text("Concluído") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { permissoesDispensadas = true }) { Text("Agora não") }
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
                                if (pagerState.currentPage == 1) {
                                    AtualizarTomasWorker.agendar(this@MainActivity)
                                }
                            }
                            BackHandler(enabled = pagerState.currentPage != 0) {
                                uiScope.launch { pagerState.animateScrollToPage(0) }
                            }
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize()
                            ) { pagina ->
                                when (itensNavegacao.getOrNull(pagina)?.screen) {
                                    Screen.Home -> HomeView(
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
                                        onCalendario = {
                                            val idx = itensNavegacao.indexOfFirst { it.screen == Screen.Calendario }
                                            if (idx >= 0) uiScope.launch { pagerState.animateScrollToPage(idx) }
                                        },
                                        onAlertas = { navController.navigate(Screen.Alertas.route) },
                                        onPerfil = {
                                            val idx = itensNavegacao.indexOfFirst { it.screen == Screen.Profile }
                                            if (idx >= 0) uiScope.launch { pagerState.animateScrollToPage(idx) }
                                        }
                                    )
                                    Screen.Medicamentos -> MedicamentosView(
                                        onAdicionar = { navController.navigate(Screen.AdicionarMedicamento.route) }
                                    )
                                    Screen.Cronicas -> CronicasView()
                                    Screen.Calendario -> CalendarioView()
                                    Screen.Exames -> ExamesView(
                                        onDigitalizar = { navController.navigate(Screen.DigitalizarDocumento.route) }
                                    )
                                    Screen.Profile -> ProfileView(onLogout = realizarLogout, onContaEliminada = irParaLogin)
                                    else -> HomeView(
                                        onStock = { navController.navigate("mais/stock") },
                                        onSaude = { navController.navigate("mais/saude") },
                                        onReceitas = { navController.navigate("mais/receitas") },
                                        onExames = { navController.navigate(Screen.Exames.route) },
                                        onMedicamentos = { navController.navigate(Screen.Medicamentos.route) },
                                        onCalendario = { },
                                        onAlertas = { navController.navigate(Screen.Alertas.route) },
                                        onPerfil = { }
                                    )
                                }
                            }
                        }
                        composable("mais") {
                            Mais(protecao) { navController.navigate(it) }
                        }
                        ferramentas.forEach { ferramenta ->
                            composable("mais/" + ferramenta.rota) {
                                ferramenta.conteudo { rota -> navController.navigate(rota) }
                            }
                        }
                        composable(route = Screen.Assistente.route) {
                            AssistenteView(
                                onAtalho = { atalho ->
                                    when (atalho) {
                                        AtalhoAssistente.HOME -> {
                                            rotaComVoltar = null
                                            if (!navController.popBackStack(Screen.Home.route, false)) {
                                                navController.navigate(Screen.Home.route) { launchSingleTop = true }
                                            }
                                            uiScope.launch { pagerState.scrollToPage(0) }
                                        }
                                        AtalhoAssistente.MEDICAMENTOS -> {
                                            rotaComVoltar = Screen.Medicamentos.route
                                            AtualizarTomasWorker.agendar(this@MainActivity)
                                            navController.navigate(Screen.Medicamentos.route)
                                        }
                                        AtalhoAssistente.ADICIONAR_MEDICAMENTO ->
                                            navController.navigate(Screen.AdicionarMedicamento.route)
                                        AtalhoAssistente.EXAMES -> {
                                            rotaComVoltar = Screen.Exames.route
                                            navController.navigate(Screen.Exames.route)
                                        }
                                        AtalhoAssistente.CALENDARIO -> navController.navigate(Screen.Calendario.route)
                                        AtalhoAssistente.PERFIL -> navController.navigate(Screen.Profile.route)
                                        AtalhoAssistente.ALERTAS -> navController.navigate(Screen.Alertas.route)
                                        AtalhoAssistente.STOCK -> navController.navigate("mais/stock")
                                        AtalhoAssistente.RECEITAS -> navController.navigate("mais/receitas")
                                        AtalhoAssistente.ESTATISTICAS -> navController.navigate("mais/adesao")
                                        AtalhoAssistente.HISTORICO -> navController.navigate("mais/historico")
                                        AtalhoAssistente.SINAIS_VITAIS -> navController.navigate("mais/sinais")
                                        AtalhoAssistente.RELATORIO -> navController.navigate("mais/relatorio")
                                        AtalhoAssistente.PASSOS -> navController.navigate("mais/saude")
                                        AtalhoAssistente.CARTAO_EMERGENCIA -> navController.navigate("mais/cartao")
                                        AtalhoAssistente.COFRE -> navController.navigate("mais/cofre")
                                        AtalhoAssistente.FOTOS -> navController.navigate("mais/fotos")
                                        AtalhoAssistente.FARMACIAS -> navController.navigate("mais/farmacias")
                                        AtalhoAssistente.DIGITALIZAR ->
                                            navController.navigate(Screen.DigitalizarDocumento.route)
                                        AtalhoAssistente.MAIS -> navController.navigate("mais")
                                    }
                                }
                            )
                        }
                        composable(route = Screen.Calendario.route) {
                            CalendarioView()
                        }
                        composable(route = Screen.Exames.route) {
                            ExamesView(
                                onDigitalizar = { navController.navigate(Screen.DigitalizarDocumento.route) }
                            )
                        }
                        composable(route = Screen.Medicamentos.route) {
                            MedicamentosView(onAdicionar = { navController.navigate(Screen.AdicionarMedicamento.route) })
                        }
                        composable(route = Screen.AdicionarMedicamento.route) {
                            AdicionarMedicamentoView(
                                onGuardado = {
                                    AtualizarTomasWorker.agendar(this@MainActivity)
                                    navController.popBackStack()
                                },
                                onDigitalizar = { navController.navigate(Screen.DigitalizarDocumento.route) }
                            )
                        }
                        composable(route = Screen.DigitalizarDocumento.route) {
                            DigitalizarDocumentoView(
                                onConcluido = {
                                    AtualizarTomasWorker.agendar(this@MainActivity)
                                    navController.popBackStack()
                                }
                            )
                        }
                        composable(route = Screen.Alertas.route) {
                            AlertasView()
                        }
                        composable(route = Screen.Profile.route) {
                            ProfileView(onLogout = realizarLogout, onContaEliminada = irParaLogin)
                        }
                        composable(route = Screen.Cronicas.route) {
                            CronicasView()
                        }
                        composable(route = Screen.Login.route) {
                            LoginView(
                                navController = navController
                            )
                        }
                        composable(route = Screen.Register.route) {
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
    object DigitalizarDocumento : Screen("digitalizar-documento")
    object Profile : Screen("profile")
    object Alertas : Screen("alertas")
    object Assistente : Screen("assistente")
    object Calendario : Screen("calendario")
    object Cronicas : Screen("cronic")
}

private data class ItemNavegacao(val screen: Screen, val rotulo: String, val icone: ImageVector)