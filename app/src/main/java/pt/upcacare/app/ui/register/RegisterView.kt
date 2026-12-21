package pt.upcacare.app.ui.register

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import pt.upcacare.app.ui.login.AuthDateField
import pt.upcacare.app.ui.login.AuthErrorColor
import pt.upcacare.app.ui.login.AuthField
import pt.upcacare.app.ui.login.AuthPasswordField
import pt.upcacare.app.ui.login.AuthSubmitButton
import pt.upcacare.app.ui.login.LoginView
import pt.upcacare.app.ui.login.authTextStyle
import pt.upcacare.app.ui.theme.UpcaCareTheme
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun RegisterView(
    modifier: Modifier = Modifier,
    navController: NavController = rememberNavController()
) {
    LoginView(
        modifier = modifier,
        navController = navController,
        initialPage = 1
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterForm(
    uiState: RegisterViewState,
    onNomeChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onTelefoneChange: (String) -> Unit,
    onDataNascimentoChange: (Long?) -> Unit,
    onNumeroUtenteChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onRegister: () -> Unit,
    modifier: Modifier = Modifier
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    // O calendário devolve a data em UTC, por isso formatamos também em UTC
    val formatoData = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    val submit = { if (!uiState.isLoading) onRegister() }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.dataNascimento,
            selectableDates = object : SelectableDates {
                // Só permite datas até hoje
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= System.currentTimeMillis()
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onDataNascimentoChange(datePickerState.selectedDateMillis)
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

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            AuthField(
                label = "Nome",
                placeholder = "O seu nome completo",
                value = uiState.nome,
                onValueChange = onNomeChange,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(12.dp))
            AuthField(
                label = "Email",
                placeholder = "O seu email",
                value = uiState.email,
                onValueChange = onEmailChange,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(12.dp))
            AuthField(
                label = "Telefone",
                placeholder = "9 dígitos",
                value = uiState.telefone,
                onValueChange = onTelefoneChange,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(12.dp))
            AuthDateField(
                label = "Data de nascimento",
                placeholder = "Selecionar data de nascimento",
                value = uiState.dataNascimento?.let { formatoData.format(it) },
                onClick = { showDatePicker = true }
            )

            Spacer(Modifier.height(12.dp))
            AuthField(
                label = "Nº de utente",
                placeholder = "9 dígitos",
                value = uiState.numeroUtente,
                onValueChange = onNumeroUtenteChange,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(12.dp))
            AuthPasswordField(
                label = "Palavra-passe",
                placeholder = "Mínimo de 6 caracteres",
                value = uiState.password,
                onValueChange = onPasswordChange,
                visible = passwordVisible,
                onToggleVisible = { passwordVisible = !passwordVisible },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(12.dp))
            AuthPasswordField(
                label = "Confirmar palavra-passe",
                placeholder = "Repita a sua palavra-passe",
                value = uiState.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                visible = confirmPasswordVisible,
                onToggleVisible = { confirmPasswordVisible = !confirmPasswordVisible },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )

            if (uiState.error != null) {
                Spacer(Modifier.height(12.dp))
                Text(uiState.error, style = authTextStyle(12, AuthErrorColor))
            }
            Spacer(Modifier.height(16.dp))
        }

        AuthSubmitButton(
            text = "Criar conta",
            isLoading = uiState.isLoading,
            onClick = submit,
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 375, heightDp = 812)
@Composable
fun RegisterViewPreview() {
    UpcaCareTheme {
        RegisterForm(
            uiState = RegisterViewState(),
            onNomeChange = {},
            onEmailChange = {},
            onTelefoneChange = {},
            onDataNascimentoChange = {},
            onNumeroUtenteChange = {},
            onPasswordChange = {},
            onConfirmPasswordChange = {},
            onRegister = {}
        )
    }
}
