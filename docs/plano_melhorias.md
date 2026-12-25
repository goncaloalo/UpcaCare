# UpcaCare — Auditoria de Erros & Plano de Melhorias e Novas Funcionalidades

## 1. Visão Geral e Estado Atual

O repositório **UpcaCare** (branch `goncalosbranch`) encontra-se num estado funcionalmente rico e bem estruturado:
- **Testes unitários existentes**: `:app:testDebugUnitTest --offline` passou a **100%** (18 suites de testes de lógica pura).
- **Arquitetura atual**: Android Kotlin, Jetpack Compose (Material 3), MVVM + Hilt, Navigation Compose, Firebase Auth / Firestore / Cloud Functions (`europe-west1`), WorkManager, CameraX + ML Kit, Jsoup (INFOMED), Keystore AES-GCM (Cofre) e Health Connect.

> [!IMPORTANT]
> **Estratégia recomendada**: começar pela **Fase 0 (Correção de Erros e Estabilidade)** no código já implementado, garantindo uma base sem bugs antes de avançar para as **Fases 1 a 5 (Novas Funcionalidades)**.

```mermaid
flowchart LR
    F0["Fase 0: Correção de Erros\n(Bugs atuais + Warnings)"] --> F1["Fase 1: IA nos Exames\n(Cloud Function + UI)"]
    F1 --> F2["Fase 2: Auth & Conta\n(Reset PW, Erros PT, Perfil)"]
    F2 --> F3["Fase 3: Modo Escuro\n(Tokens + Seletor)"]
    F3 --> F4["Fase 4: UX & Acessibilidade\n(Permissões + Texto Grande)"]
    F4 --> F5["Fase 5: Assistente & Testes\n(Evolução + UI/Functions Tests)"]
```

---

## 2. Fase 0 — Auditoria de Erros no Código Já Implementado

Foram identificados **11 problemas concretos** (5 de severidade alta/crítica e 6 de severidade média) na revisão completa do código:

### 2.1 Severidade Alta / Crítica

#### [MODIFY] [BootReceiver.kt](../app/src/main/java/pt/upcacare/app/repositories/BootReceiver.kt) e [AlarmesTomas.kt](../app/src/main/java/pt/upcacare/app/repositories/AlarmesTomas.kt)
- **Problema**: Após reiniciar o telemóvel, o Android apaga todos os alarmes do `AlarmManager`. O `BootReceiver.onReceive()` apenas chama `AlarmesTomas.iniciar(context)` de forma assíncrona (sem `goAsync()` nem `WorkManager`). O sistema pode encerrar o processo mal `onReceive()` retorna, antes do snapshot do Firestore chegar — deixando o utente **sem alarmes de medicação após reboot** até abrir a app manualmente.
- **Correção**: Usar `goAsync()` com timeout seguro (ou agendar um `OneTimeWorkRequest` expedito com leitura da cache local do Firestore via `get(Source.CACHE)` + fallback servidor) para garantir o reagendamento determinístico dos alarmes das próximas 72h após reinício.

#### [MODIFY] [HomeViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/home/HomeViewModel.kt)
- **Problema**: Comportamento **inconsistente em modo offline**. Em `MedicamentosView` e nas notificações, confirmar/recusar uma toma passa pela fila offline `RegistoTomaPendente` (`SincronizarTomaWorker`). Porém, em `HomeViewModel.atualizarEstadoToma()`, executa-se uma transação Firestore direta (`db.runTransaction`), que falha imediatamente quando o telemóvel está sem rede.
- **Correção**: Unificar o registo de tomas pendentes passadas na `HomeView` para delegar em `RegistoTomaPendente` quando a toma ainda está `pendente` (mantendo a transação direta apenas para alterações retroativas de tomas já `realizada`/`nao_realizada`, com mensagem clara quando offline).

#### [MODIFY] [Protecao.kt](../app/src/main/java/pt/upcacare/app/Protecao.kt)
- **Problema**: O botão **"Terminar sessão"** no ecrã de bloqueio biométrico chama `FirebaseAuth.getInstance().signOut()` e `activity.finishAffinity()` **sem** registar o evento `"logout"` em `AuditoriaRepository` e **sem** chamar `WidgetTomas.limpar(activity)` — podendo deixar horários visíveis no widget do ecrã inicial. Além disso, usa `setDeviceCredentialAllowed(true)` (deprecated na API 30+).
- **Correção**: Centralizar a lógica de logout num único helper (auditoria com timeout + `signOut()` + `WidgetTomas.limpar()` + cancelamento de alarmes) reutilizado por `MainActivity` e `Protecao`, e atualizar `BiometricPrompt.Builder` para usar `setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)` na API 30+.

#### [MODIFY] [NotificacoesRepository.kt](../app/src/main/java/pt/upcacare/app/repositories/NotificacoesRepository.kt)
- **Problema**: `marcarTodasComoLidas()` coloca todos os documentos `nao_lida` num único `db.batch()`. O Firestore rejeita qualquer batch com mais de **500 operações** — se um utilizador acumular mais de 500 notificações por ler, a ação falha sempre.
- **Correção**: Partir `naoLidas.documents.chunked(450)` e fazer commit por lotes.

#### [MODIFY] [firestore.rules](../firestore.rules)
- **Problema**: `match /{documento=**} { allow read, write: ... }` permite que o cliente apague ou altere documentos na subcoleção `users/{uid}/auditoria`, violando o princípio de trilho de auditoria íntegro.
- **Correção**: Definir regra explícita *append-only* para `users/{uid}/auditoria`:
  ```javascript
  match /auditoria/{registoId} {
    allow read, create: if request.auth != null && request.auth.uid == uid;
    allow update, delete: if false;
  }
  ```

---

### 2.2 Severidade Média / Qualidade Técnica

#### [MODIFY] [LoginViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/login/LoginViewModel.kt)
- **Problema**: Faz `_uiState.value.password.trim()` ao autenticar, enquanto `RegisterViewModel` regista a password **sem** `.trim()`. Um utilizador com espaço no início/fim da password consegue registar-se mas nunca consegue fazer login.
- **Correção**: Remover `.trim()` da password em `LoginViewModel.login()`.

#### [MODIFY] [LoginView.kt](../app/src/main/java/pt/upcacare/app/ui/login/LoginView.kt)
- **Problema**: Textos de boas-vindas dizem `"Bem-vindo à UPCARE"` e `"Criar conta na UPCARE"` (inconsistente com o nome da app **UpcaCare**).
- **Correção**: Uniformizar para `"Bem-vindo à UpcaCare"` e `"Criar conta na UpcaCare"`.

#### [MODIFY] [MainActivity.kt](../app/src/main/java/pt/upcacare/app/MainActivity.kt)
- **Problema**:
  1. Mutação de `title`, `isBaseScreen` e `topBarActions` diretamente no corpo de `composable(...)` durante composição (anti-padrão Compose que gera recomposições desnecessárias e estados desfasados em animações).
  2. Duplicação da lógica de logout em dois blocos distintos (`Screen.Home` e `Screen.Profile`).
- **Correção**: Derivar `title`, `isBaseScreen` e `showBrand` de forma reativa a partir de `(rotaAtual, pagerState.currentPage)` sem efeitos colaterais na composição, e extrair `realizarLogout` para uma função única.

#### [MODIFY] [app/build.gradle.kts](../app/build.gradle.kts) e ViewModels com warning KT-73255
- **Problema**:
  1. `annotationProcessor("androidx.room:room-compiler:2.8.4")` está declarado sem uso (gera warning no `compileDebugJavaWithJavac` com opções do Hilt).
  2. Warnings de compilação Kotlin (`KT-73255`) em [EmergenciaViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/emergencia/EmergenciaViewModel.kt), [ExamesViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/exames/ExamesViewModel.kt) e [MedicamentosViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/medicamentos/MedicamentosViewModel.kt) por `@ApplicationContext` sem target `@param:`.
  3. Falta configuração de `buildTypes { release { isMinifyEnabled = true; ... } }`.
- **Correção**: Remover `room-compiler`, adicionar `@param:ApplicationContext` nos 3 ViewModels (0 warnings de build) e preparar `proguard-rules.pro` para release.

#### [MODIFY] [ExamesView.kt](../app/src/main/java/pt/upcacare/app/ui/exames/ExamesView.kt)
- **Problema**: O botão **"Remover"** no cartão de exame apaga o exame imediatamente sem diálogo de confirmação (ao contrário de `MedicamentosView`, que pede confirmação antes de excluir).
- **Correção**: Adicionar `AlertDialog` de confirmação antes de remover um exame.

#### [MODIFY] [index.js](../functions/index.js)
- **Problema**: Cada leitura de EAN/CNP chama sempre a API externa `myHealthbox`, consumindo quota mesmo para medicamentos já consultados anteriormente.
- **Correção**: Adicionar cache em memória (TTL 24h) para reduzir latência e evitar erros `402/429`.

---

## 3. Roadmap de Novas Funcionalidades (Fases 1 a 5)

### Fase 1 — Simplificação das Instruções de Exames com IA (Servidor)
*Feature explicitamente pendente no `README.md`.*

- **Backend ([functions/index.js](../functions/index.js))**:
  - Nova Cloud Function callable `simplificarPreparacaoExame` (`region: "europe-west1"`, autenticação obrigatória, secret da chave de IA guardado via `defineSecret`, limite de tamanho de texto e rate limiting básico).
  - Prompt clínico seguro em português europeu: converte instruções técnicas de preparação de exames numa lista clara por pontos (ex.: jejum, líquidos, medicação habitual, o que levar), **sem nunca diagnosticar nem alterar prescrições**, e devolve aviso de confirmação com o médico/clínica.
- **Modelo e Persistência ([Exame.kt](../app/src/main/java/pt/upcacare/app/models/Exame.kt), [ExamRepository.kt](../app/src/main/java/pt/upcacare/app/repositories/ExamRepository.kt))**:
  - Adicionar campo opcional `preparacaoSimplificada: String? = null` ao modelo `Exame` (limpo automaticamente se o utilizador editar o texto original `preparacao`).
  - Persistir o resultado no documento do exame para funcionar **offline** após a primeira simplificação.
- **UI ([ExamesView.kt](../app/src/main/java/pt/upcacare/app/ui/exames/ExamesView.kt), [ExamesViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/exames/ExamesViewModel.kt))**:
  - No cartão de exame (quando `preparacao` não está vazia), botão **"Simplificar instruções"** com estado de carregamento.
  - Alternância limpa entre **"Versão simplificada"** e **"Instruções originais"**, acompanhada de nota discreta: *"Resumo automático para facilitar a leitura. Confirme sempre com a clínica ou médico."*

---

### Fase 2 — Recuperação de Password, Erros em Português & Gestão de Conta

- **Mensagens de erro amigáveis em PT-PT**:
  - Novo mapper central `AuthErrorMapper.kt` para traduzir exceções do Firebase Auth para português claro e acessível.
  - Aplicado em `LoginRepository`, `RegisterRepository` e `ProfileRepository`.
- **Recuperação de password ([LoginView.kt](../app/src/main/java/pt/upcacare/app/ui/login/LoginView.kt), [LoginViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/login/LoginViewModel.kt))**:
  - Link **"Esqueci-me da palavra-passe"** abaixo do campo de password.
  - Diálogo pré-preenchido com o email digitado que chama `auth.sendPasswordResetEmail(email)` com feedback claro (sem revelar se a conta existe por segurança).
- **Gestão de conta no Perfil ([ProfileView.kt](../app/src/main/java/pt/upcacare/app/ui/profile/ProfileView.kt), [ProfileRepository.kt](../app/src/main/java/pt/upcacare/app/repositories/ProfileRepository.kt))**:
  - **Alterar palavra-passe**: diálogo com password atual (reautenticação), nova password e confirmação + registo na auditoria.
  - **Eliminar conta (RGPD)**: fluxo com dupla confirmação + reautenticação, limpeza de dados locais (fotos, cofre, SharedPreferences, alarmes, widget) e eliminação dos documentos Firestore e utilizador no Auth.

---

### Fase 3 — Modo Escuro Completo

- **Preferência de tema persistida**:
  - Novo `TemaPreferencia` (`SISTEMA`, `CLARO`, `ESCURO`) guardado em `SharedPreferences`, configurável em `Mais` → secção **Aparência**.
  - Atualização de `UpcaCareTheme` em [Theme.kt](../app/src/main/java/pt/upcacare/app/ui/theme/Theme.kt) e `SystemBarStyle` em `MainActivity.kt` para adaptar barra de estado e navegação.
- **Migração de cores hardcoded**:
  - Criar `LocalUpcaColors` (`CompositionLocal` com paleta clara e escura para cores semânticas como `blueSoft`, `successSoft`, `warningSoft`, `errorSoft`, `cardBackground`, `fieldBackground`, `border`, `title`, `muted`).
  - Substituir referências diretas a `Color.White`, `UpcaBackground`, `UpcaSurface`, `UpcaTitle` em [UpcaComponents.kt](../app/src/main/java/pt/upcacare/app/ui/components/UpcaComponents.kt) e nas Views principais.

---

### Fase 4 — UX & Acessibilidade (Foco em Idosos)

- **Assistente de Permissões Unificado**:
  - Substituir os 3 `AlertDialog` empilhados no arranque do `MainActivity.kt` (`pedirAlarmeExato`, `pedirEcraInteiro`, `pedirSobrepor`) por um **banner compacto na Home** ou um **ecrã/checklist guiado "Configurar alarmes"** (acessível também em `Alertas`), onde o utente vê o estado de cada permissão (verde/pendente) e ativa uma a uma sem sobrecarga cognitiva.
- **Modo Texto Grande / Alto Contraste**:
  - Opção em `Mais` → **Aparência e Acessibilidade** para aumentar a escala de tipografia (`LocalDensity` / `fontScale` ajustável: Normal / Grande / Muito Grande) e aumentar área mínima de toque, beneficiando utentes idosos em toda a app (não apenas no ecrã de alarme).
- **Pesquisa rápida de medicamentos**:
  - Campo de pesquisa/filtro rápido em `MedicamentosView.kt` para listas com muitos medicamentos.

---

### Fase 5 — Evolução do Assistente Virtual & Qualidade (Testes)

- **Assistente Virtual ([MotorAssistente.kt](../app/src/main/java/pt/upcacare/app/ui/assistente/MotorAssistente.kt), [AssistenteView.kt](../app/src/main/java/pt/upcacare/app/ui/assistente/AssistenteView.kt))**:
  - Manter o motor local determinístico e instantâneo (offline-first) como camada base, expandindo intenções úteis (ex.: *"Que exames têm jejum?"*, *"Quando acaba o meu stock de X?"*, *"Histórico da última semana"*).
  - Opcionalmente, adicionar fallback inteligente via Cloud Function (com consentimento explícito e anonimização) apenas quando a pergunta não corresponde às intenções locais.
- **Cobertura de Testes e CI**:
  - Testes unitários para novos componentes (`AuthErrorMapper`, lógica de chunking de batches, `BootReceiver`/reagendamento, simplificação de exames).
  - Testes unitários nas Cloud Functions (`functions/` com `node:test`).
  - Testes instrumentados de UI Compose (fluxos críticos: Login, Adicionar Medicamento, Exames, Alarme).
  - Workflow GitHub Actions (`.github/workflows/ci.yml`) para correr `:app:testDebugUnitTest`, `:app:lintDebug` e testes das Functions em cada push/PR.

---

## 4. Plano de Verificação

### Testes Automatizados
- Android unit tests:
  ```powershell
  .\gradlew.bat :app:testDebugUnitTest --offline --no-daemon
  ```
- Compilação Debug & Lint:
  ```powershell
  .\gradlew.bat :app:assembleDebug :app:lintDebug --no-daemon
  ```
- Cloud Functions:
  ```powershell
  node --check functions/index.js
  ```
