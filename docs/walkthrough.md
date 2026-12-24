# Walkthrough — Fase 0: Correção de Erros e Estabilidade (UpcaCare)

## Alterações Realizadas

### 1. Fiabilidade de Alarmes e Sessão
- **[BootReceiver.kt](../app/src/main/java/pt/upcacare/app/repositories/BootReceiver.kt)** & **[AlarmesTomas.kt](../app/src/main/java/pt/upcacare/app/repositories/AlarmesTomas.kt)**:
  - Adicionado `goAsync()` no `BootReceiver` com chamada a `AlarmesTomas.reagendarAposReinicio(app)` (timeout de 8s, com fallback para `Source.CACHE`), garantindo que os alarmes exatos das tomas voltam a ser agendados após reiniciar o telemóvel antes do processo terminar.
  - Exposto `AlarmesTomas.cancelarTodos(context)` para limpeza imediata no logout.
- **[SessaoHelper.kt](../app/src/main/java/pt/upcacare/app/repositories/SessaoHelper.kt)** (novo) & **[Protecao.kt](../app/src/main/java/pt/upcacare/app/Protecao.kt)**:
  - Centralizada a lógica de logout (`AuditoriaRepository` com timeout + `FirebaseAuth.signOut()` + `AlarmesTomas.cancelarTodos()` + `WidgetTomas.limpar()`), eliminando duplicação e garantindo que o logout no ecrã de bloqueio biométrico limpa o widget e regista auditoria.
  - Atualizado `BiometricPrompt.Builder` em `Protecao.kt` para usar `setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)` na API 30+, substituindo a API deprecated `setDeviceCredentialAllowed(true)`.

### 2. Offline, Firestore e Regras de Segurança
- **[HomeViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/home/HomeViewModel.kt)**:
  - Unificado o registo de tomas `pendente` na página inicial para delegar em `RegistoTomaPendente.guardar(...)` (WorkManager offline), ficando consistente com `MedicamentosView` e com as notificações.
- **[NotificacoesRepository.kt](../app/src/main/java/pt/upcacare/app/repositories/NotificacoesRepository.kt)**:
  - `marcarTodasComoLidas()` agora divide as atualizações em lotes de 450 (`chunked(450)`), evitando falhas acima do limite de 500 operações por `WriteBatch` do Firestore.
- **[firestore.rules](../firestore.rules)**:
  - Adicionada regra explícita *append-only* para `users/{uid}/auditoria/{registoId}` (`allow read, create`; `allow update, delete: if false`).

### 3. Correções de UI, Login e Arquitetura
- **[LoginViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/login/LoginViewModel.kt)**: removido `.trim()` da password ao autenticar (alinhado com `RegisterViewModel`).
- **[LoginView.kt](../app/src/main/java/pt/upcacare/app/ui/login/LoginView.kt)**: corrigido o texto `"UPCARE"` para `"UpcaCare"`.
- **[ExamesView.kt](../app/src/main/java/pt/upcacare/app/ui/exames/ExamesView.kt)**: adicionado diálogo de confirmação antes de remover um exame.
- **[MainActivity.kt](../app/src/main/java/pt/upcacare/app/MainActivity.kt)**: removidas mutações de `title`/`isBaseScreen`/`topBarActions` durante a composição (agora derivados reativamente de `rotaAtual`, `pagerState.currentPage` e `rotaComVoltar`) e unificada a ação de logout com `SessaoHelper.terminarSessao`.

### 4. Build, Warnings e Cloud Functions
- **[app/build.gradle.kts](../app/build.gradle.kts)**: removido `annotationProcessor("androidx.room:room-compiler:2.8.4")` (eliminando o warning do `javac` com opções Hilt), mantendo `room-runtime:2.8.4` para fixar a dependência transitiva do WorkManager em builds `--offline`.
- **[EmergenciaViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/emergencia/EmergenciaViewModel.kt)**, **[ExamesViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/exames/ExamesViewModel.kt)** e **[MedicamentosViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/medicamentos/MedicamentosViewModel.kt)**: adicionado `@param:ApplicationContext`, eliminando todos os warnings `KT-73255`.
- **[functions/index.js](../functions/index.js)**: adicionada cache em memória limitada (500 entradas, TTL 24h) para consultas de EAN e CNP parcial, reduzindo consumo de quota na API `myHealthbox`.

---

## Validação Executada

| Verificação | Comando | Resultado |
|---|---|---|
| Sintaxe Cloud Functions | `node --check functions/index.js` | **Passou** (exit 0) |
| Testes unitários Android | `.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon` | **Passou** (18 suites, 0 falhas) |
| Compilação Debug + Warnings | `.\gradlew.bat :app:assembleDebug --offline --no-daemon` | **BUILD SUCCESSFUL** (0 warnings Kotlin/Java) |
