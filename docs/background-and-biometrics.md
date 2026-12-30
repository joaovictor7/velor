# Segundo plano e biometria

## 11. Background e biometria

**Background** (`BackgroundScheduler`, em `core:data`)
- O contrato fica no `commonMain`; o mapeamento para o kmpworkmanager fica em `mobileMain` (`KmpBackgroundScheduler`).
- Android: `BackgroundApplicationRunner` inicializa o `KmpWorkManager` com `KoinAndroidWorkerFactory` (o `WorkManagerInitializer` padrão é removido no manifest do módulo).
- iOS: `KoinIosWorkerFactory` + inicialização no `AppDelegate`, com handlers de `BGTask` registrados em Swift (`handleMasterDispatcherTask` e `handleChainExecutorTask`). O `Info.plist` declara `BGTaskSchedulerPermittedIdentifiers` e `UIBackgroundModes` (processing e fetch).
- Web: `UnsupportedBackgroundScheduler` (resultado "não suportado").
- Sincronização em segundo plano (bloco S3): `SyncBackgroundWorker` (chave `velor_sync_worker`, `core:data` `mobileMain`) registrado no Koin por `named(SYNC_WORKER_KEY)`, agendado por `SyncBackgroundSchedule` como tarefa periódica `velor_sync_periodic` a cada 8 h, exigindo rede, política KEEP e primeira execução só depois de um intervalo (`BackgroundTrigger.Periodic.initialDelay`). Agendada quando há usuário logado com e-mail verificado e cancelada em qualquer outro estado já resolvido da sessão (sair, apagar a conta, e-mail não verificado). O worker frio espera a sessão restaurada e o banco aberto, roda o `SyncNowUseCase` e desiste em 20 s (o executor do iOS corta em 25 s; o que não coube continua pendente). Sessão ausente, e-mail não verificado, banco ilegível, 429, atualização obrigatória e sessão inválida terminam em sucesso sem nova tentativa; rede, erro do servidor e banco indisponível pedem nova tentativa.
- `BackgroundTrigger.Once` é uma execução única, agendada com a política REPLACE (um pedido novo substitui o pendente); as periódicas usam KEEP.
- Avisos (Android): `AlertReplanWorker` (chave `velor_alert_replan_worker`, `core:data` `androidMain`), pedido por `AlertReplanSchedule` como tarefa única `velor_alert_replan` depois de reiniciar, atualizar o app ou mudar hora e fuso. Espera a sessão e o banco, replaneja e desiste em 20 s; sessão ausente, e-mail não verificado e banco ilegível terminam em sucesso, e falha de abertura do banco ou do replanejamento pede nova tentativa (seção 30).
- iOS, escolha do mecanismo: o master dispatcher da biblioteca (`kmp_master_dispatcher_task`, já no `Info.plist` e no `AppDelegate`), e não um BGAppRefresh com identificador próprio. Pela fonte do kmpworkmanager 3.5.0, uma tarefa cujo id não está no `Info.plist` entra na fila dinâmica e o dispatcher a executa dentro de um `BGProcessingTaskRequest` (minutos de orçamento, `requiresNetworkConnectivity` honrado pelo sistema, orçamento de 3 min por lote) e reagenda a periódica com correção de deriva; um id próprio viraria `BGAppRefreshTaskRequest` (teto de cerca de 30 s, sem rede exigida pelo sistema) e exigiria `Info.plist` e handler novos no `AppDelegate`. Em ambos os caminhos o executor corta cada worker em 25 s, por isso o limite de 20 s. O horário não é garantido: o iOS decide quando acordar o app.

**Biometria e Google** (`core:security`)
- Contrato no `commonMain`: `BiometricAuthenticator`, `BiometricAvailabilityProvider`, `BiometricPromptInfo`, `BiometricResult` e `expect @Composable rememberBiometricAuthenticator()`.
- Android: `BiometricPrompt` (a Activity é um `AppCompatActivity`); `CipherProvider` existe só aqui.
- iOS: `LAContext` (`deviceOwnerAuthenticationWithBiometrics`, ou `deviceOwnerAuthentication` quando permite credencial do aparelho), com `LAError` mapeado. Exige `NSFaceIDUsageDescription` no `Info.plist`.
- Web: implementação "não suportada" (`BiometricErrorReason.UNSUPPORTED`).
- Google: `rememberGoogleCredentialRequester()` e `GoogleSignInSupport` seguem o mesmo desenho (Credential Manager no Android, GoogleSignIn-iOS no iOS; na Web, o botão oficial do Google Identity Services). Detalhes na seção 18.
