# UpcaCare

Aplicação Android para gestão de medicação, lembretes e acompanhamento de doenças crónicas por utentes e cuidadores.

## Tecnologias

Kotlin, Jetpack Compose (Material 3), MVVM com Hilt, Navigation Compose, Firebase Authentication, Cloud Firestore, WorkManager e ML Kit Code Scanner. As sugestões de medicamentos vêm do INFOMED.

## Funcionalidades implementadas

- Registo de conta, login, logout e edição do perfil (com auditoria de criar conta, login, logout e editar perfil).
- Medicamentos: registo com sugestões do INFOMED e leitura do código da embalagem, verificação de duplicados (RN07), edição, exclusão, agenda de tomas e registo de tomas.
- Exames: registo, listagem e remoção, com indicador de lembrete.
- Notificações Android: hora da toma, alerta de toma pendente (30 minutos depois) e lembrete de exame (nas 24 horas anteriores). A verificação corre a cada 15 minutos com o WorkManager.
- Alertas e lembretes: histórico de notificações e preferências (notificações ativas e alertas de toma pendente).

## Executar

Abrir a raiz deste repositório no Android Studio, com a plataforma Android SDK 37 instalada. Usar o JDK integrado do Android Studio, sincronizar o Gradle e executar o módulo `app` num dispositivo ou emulador com Android 7.0 (API 24) ou superior. No Android 13 ou superior a aplicação pede permissão para mostrar notificações.

Para compilar no terminal, configurar o Android SDK e executar `gradlew.bat :app:assembleDebug` em Windows ou `./gradlew :app:assembleDebug` em macOS/Linux.

## Firebase

A configuração está em `app/google-services.json`. As regras de segurança recomendadas para o Cloud Firestore estão em `firestore.rules` (cada utilizador só acede aos seus dados); devem ser publicadas na consola do Firebase, em Firestore Database > Regras.

## Por implementar

Acompanhamento de doenças crónicas e valores de saúde, simplificação das instruções de exames com IA (a chave do fornecedor ficará apenas no servidor), edição de exames e testes de interface.
