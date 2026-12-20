# UpcaCare

Aplicação Android para gestão de medicação, lembretes e acompanhamento de doenças crónicas por utentes e cuidadores.

## Tecnologias

Kotlin, Jetpack Compose (Material 3), MVVM com Hilt, Navigation Compose, Firebase Authentication, Cloud Firestore, WorkManager e ML Kit Code Scanner. As sugestões de medicamentos vêm do INFOMED.

## Funcionalidades implementadas

- Registo de conta, login, logout e edição do perfil (com auditoria de criar conta, login, logout e editar perfil).
- Medicamentos: registo com sugestões do INFOMED e leitura do código da embalagem, verificação de duplicados (RN07), edição, exclusão, agenda de tomas e registo de tomas.
- Exames: registo, edição e remoção, com vários avisos à escolha (5, 10, 15 e 30 minutos, 1, 2 e 3 horas, 1 e 2 dias e 1 semana antes).
- Página inicial com o resumo do dia (tomas, próximos exames e alertas) e barra de navegação inferior (Início, Medicamentos, Calendário, Exames e Perfil).
- Calendário mensal com as tomas e os exames, com filtro: todos, só medicamentos ou só exames.
- Aviso de toma em ecrã inteiro, pensado para idosos: letras grandes, não se pode dispensar e só tem duas opções, TOMADA ou ADIAR (5, 10, 15, 30 minutos ou 1 hora). Toca à hora exata como um despertador (alarmes do Android, mesmo com a aplicação fechada ou o telemóvel reiniciado) e aparece por cima do ecrã de bloqueio; no Android 14+ é preciso permitir "Notificações em ecrã inteiro" e, para abrir mesmo com o telemóvel em uso, "Aparecer sobre outras aplicações".
- Notificações Android: hora da toma, alerta de toma pendente (30 minutos depois) e avisos de exame nas antecedências escolhidas. Cada aviso de exame é agendado com o WorkManager, e uma verificação periódica de 15 em 15 minutos serve de reforço.
- Alertas e lembretes: histórico de notificações e preferências (notificações ativas e alertas de toma pendente).

## Executar

Abrir a raiz deste repositório no Android Studio, com a plataforma Android SDK 37 instalada. Usar o JDK integrado do Android Studio, sincronizar o Gradle e executar o módulo `app` num dispositivo ou emulador com Android 7.0 (API 24) ou superior. No Android 13 ou superior a aplicação pede permissão para mostrar notificações.

Para compilar no terminal, configurar o Android SDK e executar `gradlew.bat :app:assembleDebug` em Windows ou `./gradlew :app:assembleDebug` em macOS/Linux.

## Firebase

A configuração está em `app/google-services.json`. As regras de segurança recomendadas para o Cloud Firestore estão em `firestore.rules` (cada utilizador só acede aos seus dados); devem ser publicadas na consola do Firebase, em Firestore Database > Regras.

## Por implementar

Acompanhamento de doenças crónicas e valores de saúde, simplificação das instruções de exames com IA (a chave do fornecedor ficará apenas no servidor), testes de interface.
