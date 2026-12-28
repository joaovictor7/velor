# shared

`App()`, `MainScreen`, `MainViewModel`, a lista `sharedModules` e o framework iOS `Shared` (estático).

- `initKoin()` vem antes de `initApp()`, que roda uma vez, na thread principal, e executa os `ApplicationRunner`.
- O `MainViewModel` é o único que navega por causa do `AuthState`. Ele limpa a pilha, salvo ao retomar o mesmo usuário
  depois da morte do processo no Android.
- `coreAnalyticModule`, `coreSecurityModule`, `coreDataModule`, `coreNetworkModule` e `coreAuthModule` dependem uns dos
  outros no Koin e vão sempre juntos.
- Mudou o Koin: `ModulesRegistrationTest` (comum), `IosModulesResolutionTest`, `WasmModulesResolutionTest` e, no
  `androidApp`, `AppModulesVerifyTest`.
- Testes: `:shared:testAndroidHostTest`, `:shared:iosSimulatorArm64Test` e `:shared:wasmJsBrowserTest`.

Detalhe: seções 6 e 7 em `docs/architecture.md`.
