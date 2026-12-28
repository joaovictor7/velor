# core

- `common`: contratos e utilitários sem plataforma (`ApplicationRunner`, `DispatcherProvider`, `NetworkProvider`,
  `Messenger`, `velorJson`). Não depende de nenhum outro módulo do app.
- `router`: `NavGraph`, `RootFeatureNavGraph`, `SettingsEntryProvider` e as `NavKey` compartilhadas. Chave é
  `@Serializable`, só com `String`, enum ou tipos simples; nunca `StringResource`.
- `ui`: base do MVI (`BaseViewModel`, `UiState`, `UiEvent`, `Intent`, `IntentReceiver`, `FormStatus`) e a troca de
  arquivos (`FileExchange`).
- `analytic`: `AnalyticSender`, `NonFatalReporter` e `sanitizedForReport()`. Só tipos que implementam
  `ReportableMessage` mantêm a mensagem no relatório; o texto deles é fixo, sem dado do usuário.
- `testing`: `BaseTest` e fakes compartilhados. Não aplique `velor.kmp.test` nele. `src/uiTest` é a base dos testes
  de tela da Web.

Cada módulo com DI expõe um único módulo Koin público. Código por plataforma entra por
`internal expect val core<X>PlatformModule`, com um `actual` por alvo.

Dependência de `mobileMain` se declara com
`matching { it.name == "mobileMain" }.configureEach { dependencies { ... } }`.

Detalhe: `docs/architecture.md`.
