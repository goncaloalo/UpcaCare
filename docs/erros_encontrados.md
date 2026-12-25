# UpcaCare — Relatório de Erros Encontrados no Código Atual

Este documento lista os **11 erros e problemas técnicos** identificados na auditoria completa ao repositório **UpcaCare** (todos já corrigidos e validados na Fase 0). Muitos destes erros são subtis e só se manifestam em cenários específicos (reinício do telemóvel, falta de rede, >500 alertas, ou uso do bloqueio biométrico), razão pela qual passam facilmente despercebidos em testes manuais habituais.

---

## Erros de Severidade Alta / Crítica

### 1. Alarmes de medicação perdidos após reiniciar o telemóvel
- **Onde estava**: [BootReceiver.kt](../app/src/main/java/pt/upcacare/app/repositories/BootReceiver.kt) e [AlarmesTomas.kt](../app/src/main/java/pt/upcacare/app/repositories/AlarmesTomas.kt)
- **Qual era o erro**: Quando o Android reinicia, apaga todos os alarmes agendados no `AlarmManager`. O `BootReceiver` apenas iniciava um listener assíncrono do Firestore sem usar `goAsync()`. Assim que `onReceive()` terminava (em milissegundos), o Android podia encerrar o processo antes do Firestore devolver as tomas — deixando o utente sem alarmes até voltar a abrir a app.
- **Porque passava despercebido**: Só acontece quando o telemóvel reinicia e o utilizador não abre a app antes da hora da toma seguinte.
- **Correção aplicada**: Adicionado `goAsync()` no `BootReceiver` com `AlarmesTomas.reagendarAposReinicio()` (timeout de 8s e fallback para `Source.CACHE`).

### 2. Confirmar/recusar tomas na Home falhava sem internet
- **Onde estava**: [HomeViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/home/HomeViewModel.kt)
- **Qual era o erro**: Em `MedicamentosView` e nas notificações, confirmar uma toma usa a fila offline (`RegistoTomaPendente` / `SincronizarTomaWorker`). Porém, na `HomeView`, `atualizarEstadoToma()` fazia uma transação Firestore direta (`db.runTransaction`), que falhava imediatamente quando o telemóvel estava offline.
- **Porque passava despercebido**: Em testes com Wi-Fi ou dados móveis ligados funcionava sempre.
- **Correção aplicada**: Tomas ainda `pendente` na `HomeViewModel` passam agora a delegar em `RegistoTomaPendente.guardar(...)`, ficando 100% consistentes offline com o resto da app.

### 3. Logout no ecrã de bloqueio biométrico não limpava o widget nem registava auditoria
- **Onde estava**: [Protecao.kt](../app/src/main/java/pt/upcacare/app/Protecao.kt)
- **Qual era o erro**: O botão *"Terminar sessão"* no ecrã de bloqueio chamava apenas `FirebaseAuth.getInstance().signOut()` e fechava a app, sem registar `"logout"` na auditoria, sem cancelar os alarmes e sem limpar o widget (`WidgetTomas.limpar`), podendo deixar horários visíveis no ecrã inicial após terminar sessão.
- **Porque passava despercebido**: Só acontece ao terminar sessão especificamente a partir do ecrã de bloqueio biométrico com o widget ativo.
- **Correção aplicada**: Criado [SessaoHelper.kt](../app/src/main/java/pt/upcacare/app/repositories/SessaoHelper.kt) para unificar o logout em toda a app (`MainActivity` + `Protecao`).

### 4. "Marcar todas como lidas" falhava acima de 500 alertas
- **Onde estava**: [NotificacoesRepository.kt](../app/src/main/java/pt/upcacare/app/repositories/NotificacoesRepository.kt)
- **Qual era o erro**: `marcarTodasComoLidas()` adicionava todas as notificações não lidas num único `db.batch()`. O Firestore tem um limite rígido de **500 operações por batch**; acima disso, a operação lançava exceção permanentemente.
- **Porque passava despercebido**: Em contas de teste raramente existem mais de 500 notificações por ler ao mesmo tempo.
- **Correção aplicada**: Os documentos são agora divididos em lotes com `.chunked(450)` antes de cada `batch.commit()`.

### 5. Registos de auditoria podiam ser alterados ou apagados no Firestore
- **Onde estava**: [firestore.rules](../firestore.rules)
- **Qual era o erro**: A regra genérica `match /{documento=**} { allow read, write: ... }` permitia ao próprio cliente editar ou apagar documentos em `users/{uid}/auditoria`, quebrando a integridade do histórico de auditoria.
- **Porque passava despercebido**: A interface da app não tem botões para apagar auditoria, mas a segurança no servidor não bloqueava a operação.
- **Correção aplicada**: Definida regra explícita *append-only* (`allow read, create`; `allow update, delete: if false`) para `users/{uid}/auditoria/{registoId}`.

---

## Erros de Severidade Média e Desempenho / Qualidade

### 6. Login falhava em passwords com espaços no início ou fim
- **Onde estava**: [LoginViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/login/LoginViewModel.kt)
- **Qual era o erro**: O login fazia `password.trim()`, mas o registo (`RegisterViewModel`) guardava a password sem `.trim()`. Quem criasse uma password com espaço no início/fim não conseguia voltar a entrar.
- **Correção aplicada**: Removido `.trim()` da password no login.

### 7. Mutação de estado da TopBar durante composição Compose (mais leve e fluido)
- **Onde estava**: [MainActivity.kt](../app/src/main/java/pt/upcacare/app/MainActivity.kt)
- **Qual era o erro**: `title`, `isBaseScreen` e `topBarActions` eram reatribuídos diretamente dentro dos blocos `composable(...)`, o que em Jetpack Compose dispara recomposições extra em cada mudança de ecrã e pode causar estados desfasados em transições. Além disso, a lógica de logout estava duplicada.
- **Correção aplicada**: `title` e `isBaseScreen` passam a ser derivados reativamente de `(rotaAtual, pagerState.currentPage, rotaComVoltar)` com `remember(...)`, e o logout passou a usar `SessaoHelper.terminarSessao`.

### 8. Remoção acidental de exames sem diálogo de confirmação
- **Onde estava**: [ExamesView.kt](../app/src/main/java/pt/upcacare/app/ui/exames/ExamesView.kt)
- **Qual era o erro**: Um toque acidental em *"Remover"* apagava imediatamente o exame e os seus avisos (ao contrário de `MedicamentosView`, que pedia confirmação).
- **Correção aplicada**: Adicionado `AlertDialog` de confirmação antes de apagar o exame.

### 9. Nome da marca inconsistente no ecrã de autenticação
- **Onde estava**: [LoginView.kt](../app/src/main/java/pt/upcacare/app/ui/login/LoginView.kt)
- **Qual era o erro**: O cabeçalho exibia `"Bem-vindo à UPCARE"` e `"Criar conta na UPCARE"` em vez de **UpcaCare**.
- **Correção aplicada**: Uniformizado para `"UpcaCare"`.

### 10. API biométrica deprecated e warnings de compilação / processador morto
- **Onde estava**: [Protecao.kt](../app/src/main/java/pt/upcacare/app/Protecao.kt), [app/build.gradle.kts](../app/build.gradle.kts) e ViewModels ([EmergenciaViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/emergencia/EmergenciaViewModel.kt), [ExamesViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/exames/ExamesViewModel.kt), [MedicamentosViewModel.kt](../app/src/main/java/pt/upcacare/app/ui/medicamentos/MedicamentosViewModel.kt))
- **Qual era o erro**: `setDeviceCredentialAllowed(true)` deprecated na API 30+; `annotationProcessor("androidx.room:room-compiler")` a correr sem utilidade e a gerar warnings no `javac`; 3 warnings Kotlin `KT-73255` em `@ApplicationContext`.
- **Correção aplicada**: Atualizado `BiometricPrompt` para `setAllowedAuthenticators` na API 30+, removido `room-compiler` e adicionado `@param:ApplicationContext` nos 3 ViewModels (**build com 0 warnings**).

### 11. Consultas EAN/CNP repetidas sem cache na Cloud Function
- **Onde estava**: [functions/index.js](../functions/index.js)
- **Qual era o erro**: Ler a mesma embalagem várias vezes chamava sempre a API externa `myHealthbox`, aumentando a latência e gastando quota (risco de erro `402/429`).
- **Correção aplicada**: Adicionada cache em memória limitada (500 entradas, TTL 24h) para consultas repetidas em instâncias quentes.
