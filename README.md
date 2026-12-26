# UpcaCare

Aplicação Android para gestão de medicação, exames, sinais vitais e acompanhamento diário da saúde pelo próprio utente.

## Tecnologias

- **Android:** Kotlin, Jetpack Compose (Material 3), MVVM com Hilt, Navigation Compose, WorkManager, CameraX, ML Kit Barcode Scanning, Jsoup (INFOMED) e `TextToSpeech` / `RecognizerIntent` (`pt-PT`).
- **Backend & IA:** Firebase Authentication, Cloud Firestore, Cloud Functions for Firebase (Node 22, região `europe-west1`) e `@google/genai` (Gemini Interactions API com fallback automático `gemini-4-hydrogen` → `gemini-3.5-flash-lite` → `gemini-3.1-flash-lite`).

## Funcionalidades principais (V1 + V2)

### Gestão diária e medicação
- **Conta e segurança:** registo, login, recuperação de palavra-passe, edição de perfil, eliminação lógica/auditoria e bloqueio local opcional (biometria/PIN do dispositivo a partir do Android 9).
- **Medicamentos (V2.1):** registo com sugestões do INFOMED e leitura de código de barras/DataMatrix, verificação de duplicados (RN07), edição e exclusão lógica (`cancelada` nas tomas pendentes). Suporte opcional para **dias da semana** (`diasSemana`) e **intervalos em dias** (`intervaloDias`), mantendo *Todos os dias* como padrão.
- **Fotografia da embalagem (V2.1):** atalho opcional ao adicionar medicamento (câmara ou galeria) com `FotosLocais` (armazenamento local por conta) e exibição na lista de medicamentos e no ecrã de alarme.
- **Alarme de toma em ecrã inteiro:** letras grandes, sem dispensa acidental, ações de *Tomei*, *Não tomei* e *Adiar* (intervalos ou hora personalizada), funcionando mesmo com o dispositivo bloqueado ou após reinício.
- **Exames e calendário:** registo de exames com múltiplos avisos WorkManager, preparação simplificada com IA e calendário mensal filtrado.

### Sinais Vitais, Digitalização IA, Voz e Relatório Clínico
- **Sinais vitais (V2.2):** em *Início → Mais → Sinais vitais*, registo e consulta de Tensão Arterial (sistólica/diastólica + pulso opcional), Glicemia, Peso e Temperatura na subcoleção `users/{uid}/registosSaude`, com gráfico por período (`7`, `30` e `90` dias) compatível com Modo Escuro e integração no contexto do Assistente e no relatório PDF.
- **Digitalização multimodal IA de documentos (V2.3):** acessível a partir de *Exames*, *Adicionar medicamento* e *Renovação de receitas*. Aceita fotografia ou PDF até 6 MB, processa estritamente em memória (`store: false`, sem persistência no servidor) e apresenta ecrã de revisão editável com checkboxes, verificação de duplicados RN07, validade da receita, preparação simplificada e opção opcional de guardar cópia cifrada no Cofre local.
- **Acessibilidade por voz (V2.4):** leitura em voz alta (`TextToSpeech` `pt-PT`) das respostas do Assistente e da preparação dos Exames (*Ouvir* / *Parar*), ditado por microfone (`RecognizerIntent`) no Assistente e preferência opcional (desligada por defeito) em *Alertas* para ler o aviso da toma em voz alta quando o alarme dispara.
- **Relatório clínico PDF e resumo para cuidador (V2.5):** relatório A4 com cabeçalho UpcaCare, dados do utente, barra visual de adesão, medicação ativa, sinais vitais, tabelas de tomas/exames e paginação `Página X de Y`. Em *Início → Mais → Relatório em PDF*, permite exportar, **Partilhar PDF** via `FileProvider` e **Partilhar resumo de hoje por texto** para cuidadores.

### Outras ferramentas em *Início → Mais*
- **Stock e receitas:** inventário de doses, alerta de reposição e validade de receitas.
- **Adesão e histórico:** estatísticas de 7, 30 e 90 dias (excluindo tomas `cancelada`).
- **Cartão de emergência e Cofre local:** cifra AES-GCM com chave no Android Keystore (imagens e PDFs até 20 MB).
- **Farmácias e Health Connect:** pesquisa externa de farmácias e leitura local de passos/distância no Android 14+.

## Cloud Functions (`functions/`)

As Cloud Functions correm em `europe-west1` e requerem os segredos **`MYHEALTHBOX_API_KEY`** e **`GEMINI_API_KEY`** configurados no Firebase Secret Manager:

- `consultaMedicamentoEan`: consulta de registos INFOMED por GTIN/EAN ou número de registo parcial (`MYHEALTHBOX_API_KEY`).
- `simplificarPreparacaoExame`: reescrita simples de instruções de preparação de exames para utentes idosos (`GEMINI_API_KEY`).
- `perguntarAssistente`: assistente conversacional com base nos dados do utente, incluindo sinais vitais (`GEMINI_API_KEY`).
- `analisarDocumentoMedico`: extração multimodal estruturada (imagem ou PDF ≤ 6 MB em memória, `store: false`) de receitas e convocatórias de exames (`GEMINI_API_KEY`).

## Segurança e Regras Firestore (`firestore.rules`)

- Isolamento estrito por `request.auth.uid == uid` em todas as subcoleções do utilizador (`registosSaude`, `medicamentos`, `tomas`, `exames`, `lembretes`, `alergias`, `notificacoes`, `preferenciasNotificacao`, `auditoria` e `doencasCronicas`).
- Suporte ao estado `'cancelada'` em `tomas`, sincronização segura de `email` em `users/{uid}` quando coincide com `request.auth.token.email`, e auditoria append-only (`request.time`).

## Compilação, R8 e Testes

### Pré-requisitos
- Android Studio / Android SDK 37 (`minSdk = 24`, `targetSdk = 37`, Java 21) e `app/google-services.json`.
- Node.js 22 para as Cloud Functions.

### Testes e builds locais
- **Testes das Cloud Functions:**
  ```powershell
  Push-Location functions; node --check index.js; npm test; Pop-Location
  ```
- **Testes unitários Android e APK Debug:**
  ```powershell
  .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon
  ```
- **Build Release com R8 / ProGuard (`app/proguard-rules.pro`):**
  ```powershell
  .\gradlew.bat :app:assembleRelease --no-daemon
  ```
  (Gera o APK minificado em `app/build/outputs/apk/release/app-release-unsigned.apk` para assinatura de produção.)
- **Compilação e execução dos testes instrumentados de UI Compose (`androidTest`):**
  ```powershell
  .\gradlew.bat :app:compileDebugAndroidTestKotlin --no-daemon
  .\gradlew.bat :app:connectedDebugAndroidTest --no-daemon
  ```

## Deploy Firebase (projeto `upcacare`)

1. Confirmar ou definir os segredos no Firebase (caso ainda não estejam configurados):
   ```powershell
   npx firebase-tools functions:secrets:set MYHEALTHBOX_API_KEY --project upcacare
   npx firebase-tools functions:secrets:set GEMINI_API_KEY --project upcacare
   ```
2. Publicar Cloud Functions e regras do Cloud Firestore:
   ```powershell
   npx firebase-tools deploy --only functions,firestore:rules --project upcacare
   ```
