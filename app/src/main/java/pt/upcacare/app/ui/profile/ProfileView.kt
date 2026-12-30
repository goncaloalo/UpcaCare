package pt.upcacare.app.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaSectionLabel
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.login.CalendarIcon
import pt.upcacare.app.ui.login.UserIcon
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaPlaceholder
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileView(
    modifier: Modifier = Modifier,
    onLogout: (() -> Unit)? = null,
    onContaEliminada: (() -> Unit)? = null,
    onGerirDoencas: (() -> Unit)? = null,
    onAbrirCronicas: (() -> Unit)? = null
) {

    val viewModel: ProfileViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    var showDatePicker by remember { mutableStateOf(false) }
    var mostrarAlterarPassword by remember { mutableStateOf(false) }
    var mostrarEliminarConta by remember { mutableStateOf(false) }
    // O calendário devolve a data em UTC, por isso formatamos também em UTC
    val formatoData = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.dataNascimento,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= System.currentTimeMillis()
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateDataNascimento(datePickerState.selectedDateMillis)
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (uiState.isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(UpcaBackground),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = UpcaBlue)
        }
        return
    }

    val fieldColors = upcaTextFieldColors()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            UpcaIconBadge(
                icon = UserIcon,
                tint = UpcaBlue,
                containerColor = UpcaBlueSoft,
                size = 56.dp,
                iconSize = 24.dp,
                cornerRadius = 16.dp
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Informação pessoal", style = MaterialTheme.typography.headlineSmall, color = UpcaTitle)
                Text(
                    "Atualize os seus dados de contacto e identificação.",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
            }
        }

        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = uiState.nome,
                    label = { Text("Nome") },
                    onValueChange = { viewModel.updateNome(it) },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = uiState.email,
                    label = { Text("Email") },
                    onValueChange = { viewModel.updateEmail(it) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                if (uiState.emailAlterado) {
                    Text(
                        "Para alterar o email, confirme com a sua password atual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                    OutlinedTextField(
                        value = uiState.passwordAtual,
                        label = { Text("Password atual") },
                        onValueChange = { viewModel.updatePasswordAtual(it) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = uiState.telefone,
                    label = { Text("Telefone") },
                    onValueChange = { viewModel.updateTelefone(it) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    UpcaSectionLabel("Data de nascimento")
                    Spacer(Modifier.height(6.dp))
                    val textoData = uiState.dataNascimento?.let { formatoData.format(it) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(UpcaFieldBackground, RoundedCornerShape(14.dp))
                            .border(1.dp, UpcaBorder, RoundedCornerShape(14.dp))
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = textoData ?: "Escolher data de nascimento",
                            fontSize = 14.sp,
                            color = if (textoData == null) UpcaPlaceholder else UpcaTitle,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            CalendarIcon,
                            contentDescription = null,
                            tint = UpcaPlaceholder,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = uiState.numeroUtente,
                    label = { Text("Nº de utente") },
                    onValueChange = { viewModel.updateNumeroUtente(it) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        uiState.message?.let {
            Text(it, color = UpcaSuccess, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        }
        uiState.error?.let {
            Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        }

        UpcaPrimaryButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { viewModel.save() },
            enabled = !uiState.isSaving
        ) {
            if (uiState.isSaving) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text("Guardar alterações", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }

        if (onGerirDoencas != null) {
            UpcaCard(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Doenças crónicas", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                    Text(
                        if (uiState.doencasCronicas.isEmpty()) {
                            "Nenhuma doença crónica indicada. Indique as suas condições para ativar registos diários dedicados."
                        } else {
                            uiState.doencasCronicas.joinToString(", ")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                    UpcaSecondaryButton(
                        modifier = Modifier.fillMaxWidth(),
                        contentColor = UpcaBlue,
                        borderColor = UpcaBlue.copy(alpha = 0.35f),
                        enabled = !uiState.isSaving && !uiState.isUpdatingSecurity,
                        onClick = onGerirDoencas
                    ) {
                        Text(
                            if (uiState.doencasCronicas.isEmpty()) "Indicar doenças crónicas"
                            else "Alterar doenças crónicas",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (uiState.doencasCronicas.isNotEmpty() && onAbrirCronicas != null) {
                        TextButton(
                            enabled = !uiState.isSaving && !uiState.isUpdatingSecurity,
                            onClick = onAbrirCronicas,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Abrir acompanhamento diário",
                                color = UpcaBlue,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Segurança da conta", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                UpcaSecondaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    contentColor = UpcaBlue,
                    borderColor = UpcaBlue.copy(alpha = 0.35f),
                    enabled = !uiState.isSaving && !uiState.isUpdatingSecurity,
                    onClick = {
                        viewModel.limparEstadoSeguranca()
                        mostrarAlterarPassword = true
                    }
                ) {
                    Text("Alterar palavra-passe", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                if (onContaEliminada != null) {
                    TextButton(
                        enabled = !uiState.isSaving && !uiState.isUpdatingSecurity,
                        onClick = {
                            viewModel.limparEstadoSeguranca()
                            mostrarEliminarConta = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Eliminar conta e dados", color = UpcaError, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        if (onLogout != null) {
            OutlinedButton(
                onClick = onLogout,
                enabled = !uiState.isSaving && !uiState.isUpdatingSecurity,
                shape = UpcaControlShape,
                border = BorderStroke(1.5.dp, UpcaError.copy(alpha = 0.4f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = UpcaErrorSoft,
                    contentColor = UpcaError
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Terminar sessão", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (mostrarAlterarPassword) {
        var pwAtual by remember { mutableStateOf("") }
        var pwNova by remember { mutableStateOf("") }
        var pwConfirmar by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { if (!uiState.isUpdatingSecurity) mostrarAlterarPassword = false },
            title = { Text("Alterar palavra-passe", style = MaterialTheme.typography.titleLarge, color = UpcaTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pwAtual,
                        onValueChange = { pwAtual = it },
                        label = { Text("Palavra-passe atual") },
                        singleLine = true,
                        enabled = !uiState.isUpdatingSecurity,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pwNova,
                        onValueChange = { pwNova = it },
                        label = { Text("Nova palavra-passe") },
                        singleLine = true,
                        enabled = !uiState.isUpdatingSecurity,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pwConfirmar,
                        onValueChange = { pwConfirmar = it },
                        label = { Text("Confirmar nova palavra-passe") },
                        singleLine = true,
                        enabled = !uiState.isUpdatingSecurity,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    uiState.securityError?.let {
                        Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                UpcaPrimaryButton(
                    enabled = !uiState.isUpdatingSecurity,
                    onClick = {
                        viewModel.alterarPassword(pwAtual, pwNova, pwConfirmar) {
                            mostrarAlterarPassword = false
                        }
                    }
                ) { Text(if (uiState.isUpdatingSecurity) "A guardar…" else "Guardar") }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isUpdatingSecurity,
                    onClick = { mostrarAlterarPassword = false }
                ) { Text("Cancelar", color = UpcaMuted) }
            }
        )
    }

    if (mostrarEliminarConta && onContaEliminada != null) {
        var pwConfirmacao by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { if (!uiState.isUpdatingSecurity) mostrarEliminarConta = false },
            title = { Text("Eliminar conta", style = MaterialTheme.typography.titleLarge, color = UpcaError) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Esta ação é irreversível. Apaga o perfil pessoal, sinais vitais, tomas pendentes, exames, alertas, fotos e cofre neste dispositivo. Mantemos a auditoria, o histórico de tomas e os medicamentos marcados como removidos. Se a operação for interrompida, volte a tentar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                    OutlinedTextField(
                        value = pwConfirmacao,
                        onValueChange = { pwConfirmacao = it },
                        label = { Text("Confirme com a palavra-passe atual") },
                        singleLine = true,
                        enabled = !uiState.isUpdatingSecurity,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    uiState.securityError?.let {
                        Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                UpcaPrimaryButton(
                    enabled = !uiState.isUpdatingSecurity,
                    containerColor = UpcaError,
                    onClick = {
                        viewModel.eliminarConta(pwConfirmacao) {
                            mostrarEliminarConta = false
                            onContaEliminada()
                        }
                    }
                ) { Text(if (uiState.isUpdatingSecurity) "A eliminar…" else "Eliminar conta") }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isUpdatingSecurity,
                    onClick = { mostrarEliminarConta = false }
                ) { Text("Cancelar", color = UpcaMuted) }
            }
        )
    }
}
