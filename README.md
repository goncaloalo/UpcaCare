# UpcaCare

Aplicação Android para gestão de medicação, lembretes e acompanhamento de doenças crónicas por utentes e cuidadores.

## Executar a base Android

Abrir a raiz deste repositório no Android Studio, com a plataforma Android SDK 37 instalada. Usar o JDK integrado do Android Studio, sincronizar o Gradle e executar o módulo `app` num dispositivo ou emulador com Android 7.0 (API 24) ou superior.

Para compilar no terminal, configurar o Android SDK e executar `gradlew.bat :app:assembleDebug` em Windows ou `./gradlew :app:assembleDebug` em macOS/Linux.

## Primeira demonstração

A aplicação apresenta uma toma fictícia. Confirmar a toma, fechar a aplicação e voltar a abri-la para verificar a persistência local em Room. O botão **Reiniciar demonstração** repõe o estado inicial. A demonstração funciona sem conta e sem internet.

## Próxima etapa

Implementar autenticação com Supabase e autorização em PostgreSQL para os perfis de utente, cuidador e profissional. A associação a cada utente e as permissões profissionais devem ser validadas pelo servidor. A equipa precisa de confirmar com o docente os atos permitidos a cada perfil.

O agendamento de notificações, a sincronização entre dispositivos e a simplificação de instruções de exames com Gemini pertencem às etapas seguintes. A chave do fornecedor de IA ficará exclusivamente no servidor.
