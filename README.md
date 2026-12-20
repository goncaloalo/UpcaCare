# UpcaCare

Aplicação Android para gestão de medicação, lembretes e acompanhamento de doenças crónicas pelo próprio utente.

## Tecnologias

Kotlin, Jetpack Compose (Material 3), MVVM com Hilt, Navigation Compose, Firebase Authentication, Cloud Firestore, WorkManager e ML Kit Code Scanner. As sugestões de medicamentos vêm do INFOMED.

## Funcionalidades implementadas

- Registo de conta, login, logout e edição do perfil (com auditoria de criar conta, login, logout e editar perfil).
- Medicamentos: registo com sugestões do INFOMED e leitura do código da embalagem, verificação de duplicados (RN07), edição, exclusão, agenda de tomas e registo de tomas.
- Exames: registo, edição e remoção, com vários avisos à escolha (5, 10, 15 e 30 minutos, 1, 2 e 3 horas, 1 e 2 dias e 1 semana antes).
- Página inicial com o resumo do dia (tomas, próximos exames e alertas) e barra de navegação inferior (Início, Medicamentos, Calendário, Exames e Perfil).
- Calendário mensal com as tomas e os exames, com filtro: todos, só medicamentos ou só exames.
- Aviso de toma em ecrã inteiro, pensado para idosos: letras grandes, não se pode dispensar e permite registar, recusar ou adiar a toma (5, 10, 15, 30 minutos ou 1 hora). Toca à hora exata como um despertador (alarmes do Android, mesmo com a aplicação fechada ou o telemóvel reiniciado) e aparece por cima do ecrã de bloqueio; no Android 14+ é preciso permitir "Notificações em ecrã inteiro" e, para abrir mesmo com o telemóvel em uso, "Aparecer sobre outras aplicações".
- Notificações Android: hora da toma, alerta de toma pendente (30 minutos depois) e avisos de exame nas antecedências escolhidas. Cada aviso de exame é agendado com o WorkManager, e uma verificação periódica de 15 em 15 minutos serve de reforço.
- Alertas e lembretes: histórico de notificações e preferências (notificações ativas e alertas de toma pendente).

## Executar

Abrir a raiz deste repositório no Android Studio, com a plataforma Android SDK 37 instalada. Usar o JDK integrado do Android Studio, sincronizar o Gradle e executar o módulo `app` num dispositivo ou emulador com Android 7.0 (API 24) ou superior. No Android 13 ou superior a aplicação pede permissão para mostrar notificações.

Para compilar no terminal, configurar o Android SDK e executar `gradlew.bat :app:assembleDebug` em Windows ou `./gradlew :app:assembleDebug` em macOS/Linux.

## Firebase

A configuração está em `app/google-services.json`. As regras de segurança recomendadas para o Cloud Firestore estão em `firestore.rules` (cada utilizador só acede aos seus dados); devem ser publicadas na consola do Firebase, em Firestore Database > Regras.

## Por implementar

Simplificação das instruções de exames com IA (a chave do fornecedor ficará apenas no servidor), testes de interface.

## Funcionalidades em Início → Mais

- **Stock e receitas** — registe o número de doses disponíveis e o limite de reposição. Cada toma confirmada após o inventário desconta uma dose. Se tomar dois comprimidos de cada vez, converta o stock em doses. A validade da receita é indicada manualmente. Os avisos surgem no início quando faltam até sete dias ou a receita expirou.
- **Fotografias** — associe uma imagem local a cada embalagem. As imagens ficam neste dispositivo, por conta.
- **Adesão e histórico** — acompanhe as tomas confirmadas entre as previstas já vencidas nos últimos 7, 30 ou 90 dias. Uma toma sem registo não prova que não tenha sido tomada. Os cancelamentos identificados como tal e os registos avulsos ficam fora do cálculo. Versões anteriores podem ter registado cancelamentos como não tomadas.
- **Relatório** — escolha um intervalo e o destino do PDF de tomas e exames. O PDF exportado fica fora da proteção da aplicação.
- **Cartão de emergência e cofre** — o cartão é local e a apresentação da medicação é opcional. O cofre aceita imagens e PDF até 20 MB por ficheiro, com cifra AES-GCM e chave no Android Keystore. Guarde os originais, pois desinstalar a aplicação ou limpar os dados pode eliminar estes ficheiros e as chaves.
- **Farmácias** — consulta externa pelo Google Maps ou pelo portal Farmácias de Serviço. A aplicação não pede acesso à localização.
- **Health Connect** — no Android 14 ou superior, com autorização, consulta o total de passos do dia sem o enviar para o Firebase.
- **Bloqueio local** — opcional a partir do Android 9, por conta e dispositivo. Protege a interface principal. As notificações e os alarmes continuam acessíveis fora dela. O widget apresenta até três horários, sem nomes de medicamentos.

## Sincronização e validação

Com uma sessão iniciada, os dados já carregados podem ser consultados na cache do Firestore. Os registos de toma ficam em fila no WorkManager até existir rede e a conta correspondente estar ativa. O adiamento precisa de ligação. Confirme o estado de sincronização em Medicamentos antes de interpretar o stock, o histórico ou os relatórios.

Execute `gradlew.bat --offline :app:testDebugUnitTest :app:assembleDebug` se as dependências já estiverem disponíveis localmente. Para validar num dispositivo de teste com dados fictícios:

1. Criar uma toma futura, configurar stock de duas doses com limite de uma e uma receita a expirar em sete dias. Confirmar o aviso de validade.
2. Desligar a rede, confirmar a toma e voltar a ligar a rede. Verificar que houve um único desconto de stock, que a toma desapareceu da lista pendente e que o aviso de reposição surgiu.
3. Testar as ações da notificação e verificar os horários do widget antes e depois do logout.
4. Exportar um PDF com várias páginas. Importar uma cópia no cofre, exportá-la e comparar os conteúdos. Verificar o isolamento ao trocar de conta.
5. Testar o bloqueio ao regressar à aplicação, o seletor de imagens, a recusa de permissões e o Health Connect num dispositivo compatível.
