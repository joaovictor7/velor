# Velor — Documentação Técnica do Projeto

> Velor é um app Kotlin Multiplatform com Compose Multiplatform para **Android**, **iOS** e **Web** (Kotlin/Wasm, beta). Toda a UI, a navegação, o estado e a camada de dados vivem em código comum; cada plataforma só traz o casco de entrada e as implementações que dependem do sistema.

## Índice

1. [Visão geral](#1-visão-geral)
2. [Stack](#2-stack)
3. [Estrutura de módulos](#3-estrutura-de-módulos)
4. [Source sets](#4-source-sets)
5. [Plugins de convenção (`build-logic`)](#5-plugins-de-convenção-build-logic)
6. [Injeção de dependência (Koin)](#6-injeção-de-dependência-koin)
7. [Navegação (Navigation3)](#7-navegação-navigation3)
8. [Padrão MVI e analytics](#8-padrão-mvi-e-analytics)
9. [Recursos (Compose Resources)](#9-recursos-compose-resources)
10. [Firebase condicional e NoOps](#10-firebase-condicional-e-noops)
11. [Background e biometria](#11-background-e-biometria)
12. [Build e execução por plataforma](#12-build-e-execução-por-plataforma)
13. [Testes e cobertura](#13-testes-e-cobertura)
14. [Assinatura (signing)](#14-assinatura-signing)
15. [Passo a passo: criar uma feature](#15-passo-a-passo-criar-uma-feature)
16. [Checklist externo ao repositório](#16-checklist-externo-ao-repositório)
17. [CI/CD](#17-cicd)
18. [BFF](#18-bff)
19. [Design system: tokens de dimensão](#19-design-system-tokens-de-dimensão)
20. [Domínio financeiro](#20-domínio-financeiro)
21. [Banco local (`core:database`)](#21-banco-local-coredatabase)
22. [Casco do app logado e Ajustes](#22-casco-do-app-logado-e-ajustes)
23. [Lançar (`feature:transactions`)](#23-lançar-featuretransactions)
24. [Extrato e detalhe do lançamento (`feature:transactions`)](#24-extrato-e-detalhe-do-lançamento-featuretransactions)
25. [Lançamento por texto: regras (`feature:transactions`)](#25-lançamento-por-texto-regras-featuretransactions)
26. [Início (`feature:home`)](#26-início-featurehome)
27. [Exportar e importar dados](#27-exportar-e-importar-dados-coredomain-financeexchange-e-telas-em-featuresettings)
28. [Perfil e conta (`feature:profile`)](#28-perfil-e-conta-featureprofile)
29. [Análises (`feature:insights`)](#29-análises-featureinsights)

---

## 1. Visão geral

- **Alvos**: Android (`minSdk` 31, Android 12), iOS (`iosArm64` e `iosSimulatorArm64`, deployment target 17) e Web (`wasmJs`, navegador). Não há alvo desktop nem `js`.
- **Ambientes**: apenas `develop` e `production`. O `develop` usa o sufixo `.develop` no identificador, o nome "Velor Dev" e fica como padrão quando nada é informado.
- **Identificadores**: pacote base, `applicationId` e bundle ID de produção são `app.velor`; o `develop` é `app.velor.develop`. Os namespaces seguem o caminho do módulo (`:core:data` vira `app.velor.core.data`).
- **Arquitetura**: módulos pequenos e desacoplados. Features não enxergam features; tudo é amarrado por interfaces e pela DI (Koin) no módulo `shared`.
- **Offline**: a Web é somente online (sem banco local); Android e iOS guardam preferências em DataStore.

---

## 2. Stack

| Área | Tecnologia | Versão |
|---|---|---|
| Linguagem | Kotlin | 2.5.0 |
| Build | Android Gradle Plugin / Gradle / JDK | 9.5.3 / 9.9.4 / 25 |
| UI | Compose Multiplatform (+ Material3) | 1.13.0 |
| Ciclo de vida e ViewModel | JetBrains lifecycle | 2.11.0 |
| Navegação | Navigation3 (runtime AndroidX / UI JetBrains) | 1.2.2 / 1.2.0 |
| Back (navigationevent) | navigationevent-compose | 1.1.0 |
| DI | Koin (BOM) | 4.2.2 |
| Rede | Ktor (engines OkHttp, Darwin e Js) | 3.6.3 |
| Imagens | Coil 3 | 3.7.0 |
| Persistência | DataStore Preferences + Okio | 1.3.0 / 3.18.2 |
| Firebase | GitLive (Analytics, Crashlytics, Remote Config) | 3.0.0 |
| Background | kmpworkmanager (Android e iOS) | 3.5.0 |
| Serialização | kotlinx.serialization | 1.13.0 |
| Tempo | kotlinx-datetime | 0.8.0 |
| Logs | Kermit | 2.2.1 |
| Testes | kotlin-test, coroutines-test, Turbine, Mokkery | 1.11.0 / 1.2.1 / 3.7.0 |
| Cobertura | Kover (com JaCoCo) | 0.9.11 |

As versões ficam em `gradle/libs.versions.toml`.

---

## 3. Estrutura de módulos

```
androidApp/   app Android (com.android.application): VelorApplication, MainActivity, recursos nativos
iosApp/       projeto Xcode (não é módulo Gradle)
webApp/       app Web (Kotlin/Wasm): main() + ComposeViewport
shared/       biblioteca KMP: App(), MainViewModel, Koin, initKoin/initApp, framework iOS "Shared"
core/
  common      contratos e utilitários sem plataforma
  domain      modelos, enums e interfaces de repositório
  testing     BaseTest e helpers de teste
  network     cliente HTTP (Ktor) e tratamento de erros
  auth        login via BFF, sessão, token, conta e casos de uso de autenticação
  data        repositórios, DataStore, background, disponibilidade do Firebase
  database    banco local (Room 3): entidades, DAOs, abertura por usuário; só mobileMain
  analytic    eventos, sender e fontes (Firebase ou NoOp)
  router      NavGraph, NavKeys e back stack
  ui          base de MVI (BaseViewModel, Intent, UiState...)
  designsystem tema, tokens e componentes
  security    biometria (e Cipher no Android)
feature/
  login       fluxo de entrada: boas-vindas, login, cadastro em 3 passos, verificação de e-mail, indisponível e servidor (dev)
  root        casco do app logado: abas, botão de lançar e estado do banco
  settings    Ajustes: tema, privacidade, versão, servidor (dev) e sair da conta
  insights    Análises: total, variação, ranking por categoria, fluxo de 3 meses e detalhe da categoria
```

| Módulo | Conteúdo |
|---|---|
| `core:common` | `ApplicationRunner`, `DispatcherProvider`, `NetworkProvider`, `FirebaseAvailability`, extensions de data e texto, `formatCountdown` (m:ss) |
| `core:domain` | `BuildConfigModel`/`BuildConfigProvider`, `Flavor` (DEVELOP, PRODUCTION), `BuildType`, `Theme`, `RemoteConfigRepository`, `SystemBarsThemeRepository`, `AppPreferencesRepository`, `BffEndpointRepository` e `BffHealthRepository` (com `BffHealthResult`); domínio financeiro em `finance` (modelos, portas e regras puras, seção 20); `util` com `BffBaseUrl` e as validações de e-mail e nome (`isValidEmail`, `isValidDisplayName`, mesma regra do BFF) |
| `core:testing` | `BaseTest` (troca o dispatcher Main e silencia o Kermit) |
| `core:network` | `HttpClientBuilder`, `expect createPlatformHttpClient`, `ApiSetting`, `ApiError`, utilitários de chamada, `BffClient` e `BffHealthRepositoryImpl` (seção 18). O log do Ktor só liga quando o build não é release |
| `core:auth` | `SessionManager` (implementa `AuthTokenProvider`), `AuthRepository`/`AccountRepository`, armazenamento seguro da sessão e do resumo do último acesso (`LastAccessSnapshotRepositoryImpl`), casos de uso de autenticação, `passwordRequirements` (requisitos da senha segundo a `PasswordPolicy`) e `ResolveStartDestinationUseCase` (seção 18) |
| `core:data` | `PreferenceDataSource`, `AppPreferencesRepositoryImpl` (tema e privacidade no DataStore), `RemoteConfigRepository` (Firebase ou NoOp), `BackgroundScheduler`, DataStore por plataforma, `NetworkProvider` por plataforma; `IdGenerator` e `FinanceClock`; no celular (`mobileMain`), as 4 portas financeiras, `FinanceStorage` e o provedor do banco do usuário (seção 21) |
| `core:database` | Room 3 em `mobileMain`: `VelorDatabase` (4 tabelas), DAOs, `openUserDatabase` (um arquivo por usuário) e escritas atômicas (seção 21); a web não tem banco |
| `core:analytic` | `AnalyticSender`, `AnalyticsDataSource` (Firebase ou NoOp), `NonFatalReporter` (Crashlytics ou NoOp), eventos e `ScreenAnalytic` |
| `core:router` | `NavGraph`, `RootFeatureNavGraph` (abas e tela do botão de lançar), `SettingsEntryProvider`/`SettingsEntry` (linhas que uma feature acrescenta em Ajustes), `RootTabSlot`, `RootTab`, `RootNavKey`, `SettingsNavKey`, `SimpleDialogNavKey`, `rememberNavGraphBackStack` |
| `core:ui` | `BaseViewModel`, `UiState`, `UiEvent`, `Intent`, `IntentReceiver`, `AsyncTaskUtils` |
| `core:designsystem` | `VelorTheme`, tokens (`Spacing`, `Sizing`, `Radius`, `Stroke`, `Elevation`), componentes (incluindo `ToastCenter`/`ToastProvider`, `ConfirmDialog`, `ListRow` e `SwitchRow`), `NavGraph` dos diálogos e `LocalReduceMotion` (preferência de reduzir movimento lida por plataforma; animações decorativas de entrada ficam estáticas quando ativa) |
| `core:security` | `BiometricAuthenticator`, `rememberBiometricAuthenticator()`; `CipherProvider` só no Android, com um alias para a sessão e outro para a chave do banco |
| `feature:login` | `Welcome`, `SignIn`, `SignUpName`, `SignUpPassword`, `CheckEmail`, `Unavailable` e `DevServer` (`isOverrideAllowed`); `LoginLayout` (herói curto com VELOR, barra de 3 passos e título; no largo, timeline e gráfico à esquerda e formulário à direita), `LastAccessPreview` e `LastAccessViewModel` (último acesso via `LastAccessSnapshotRepository`, seção 20; sem resumo guardado mostra um exemplo fixo) |
| `feature:root` | `RootScreen`: `AppScaffold` com barra inferior, botão de lançar, destinos provisórios e estados do banco (seção 22) |
| `feature:accounts` | Aba Contas (`AccountsNavKey`), detalhe (`AccountDetailNavKey`) e formulário (`AccountEditNavKey`): lista com totais, saldo e previsto, ajuste de saldo, arquivar e excluir com Desfazer (seção 22) |
| `feature:categories` | Lista por fluxo (`CategoriesNavKey`) e formulário de criar, editar e excluir (`CategoryEditNavKey`), aberta por Ajustes (seção 22) |
| `feature:settings` | `SettingsScreen` (seção 22) |
| `feature:profile` | `ProfileScreen` e as folhas de nome, e-mail, senha, redefinição e exclusão (seção 28) |
| `feature:insights` | Aba Análises (`InsightsTabNavKey`), a mesma tela com voltar (`InsightsNavKey`) e o detalhe da categoria (`CategoryInsightNavKey`), seção 29; o nome evita `feature:analytics`, que se confunde com `core:analytic` |
| `shared` | `App()`, `MainScreen`, `MainViewModel`, `GetAppThemeUseCase`, `sharedModules`, `platformModules`, `initKoin`, `initApp` |

Dependências entre módulos usam os accessors tipados (`projects.core.data`). Quando uma API pública de um módulo expõe tipos de outro, a dependência é `api`.

---

## 4. Source sets

```
commonMain ── mobileMain ── androidMain
           │            └── iosMain (iosArm64Main, iosSimulatorArm64Main)
           └── wasmJsMain
```

- **`commonMain`**: tudo que é independente de plataforma, incluindo UI Compose, ViewModels e contratos. Usa `expect`/`actual` quando precisa de algo do sistema (dispatcher de IO, DataStore, `NetworkProvider`, biometria, esquema de cor dinâmica).
- **`mobileMain`** (Android + iOS): criado pelo plugin `velor.kmp.library` em todo módulo. Hoje guarda o mapeamento do kmpworkmanager (`KmpBackgroundScheduler`), os DAOs do `core:database` e as implementações das portas financeiras do `core:data`. Dependências dele se declaram com `matching { it.name == "mobileMain" }.configureEach { dependencies { ... } }`.
- **`androidMain`**, **`iosMain`**, **`wasmJsMain`**: implementações por plataforma.
- **Testes**: `commonTest`, `androidHostTest`, `iosTest` e `wasmJsTest`.

Na Web, `wasmJsMain` usa `js("...")` apenas com `@OptIn(ExperimentalWasmJsInterop::class)`.

---

## 5. Plugins de convenção (`build-logic`)

O `build-logic/convention` é um build incluído (`includeBuild`) que registra os plugins `velor.*`. Cada plugin é uma classe em `build-logic/convention/src/main/kotlin`, registrada em `build-logic/convention/build.gradle.kts` e exposta no catálogo (`libs.plugins.velor.*`).

| Plugin | Aplica |
|---|---|
| `velor.kmp.library` | Kotlin Multiplatform + Android KMP library + serialization; alvos Android, `iosArm64`, `iosSimulatorArm64` e `wasmJs { browser() }`; namespace derivado do caminho; `compileSdk` 37.1, `minSdk` 31; host test do Android; hierarquia com `mobileMain`; `coroutines-core` e `kotlinx-datetime` como `api` |
| `velor.kmp.compose` | Compose Multiplatform + compiler; runtime, foundation, ui, material3, previews, lifecycle e `components-resources` no `commonMain`; `Res` pública no pacote `<namespace>.resources` (só gerada se existir `src/commonMain/composeResources`) |
| `velor.kmp.test` | Mokkery, `velor.kover` e, no `commonTest`, kotlin-test, coroutines-test, Turbine e `:core:testing` |
| `velor.kover` | Kover (JaCoCo) com relatório HTML em `kover/<módulo>`; filtros por `app.velor.*` (Provider, Utils, Extensions, ViewModel, UseCase, Repository) |
| `velor.android.application` | `com.android.application` + compiler Compose; flavors `develop`/`production` (dimensão `environment`); release com R8 e `shrinkResources`; signing; Firebase condicional |
| `velor.web.application` | Kotlin Multiplatform só com `wasmJs` executável (`webApp.js`) + Compose |
| `velor.web.buildconfig` | Gera o `WebBuildConfig` a partir de `-Pvelor.env` (aplicado em `shared`) |
| `velor.environment.config` | Gera o `EnvironmentConfig` (hosts do BFF de develop e production) em `commonMain` (aplicado em `core:domain`) |
| `velor.web.firebase` | Gera o `WebFirebaseConfig` a partir de propriedades opcionais (aplicado em `core:data`) |

Helpers em `build-logic`: `AppConfig` (versões de SDK, `CODE_VERSION`, `NAME_VERSION`, `APP_NAME`, `APPLICATION_ID`, JDK), `Flavor` (DEVELOP/PRODUCTION), `GoogleServices.kt` (detecção do `google-services.json`), `Signing.kt` (assinatura) e `WebGeneratedSources.kt` (tasks geradoras da Web).

---

## 6. Injeção de dependência (Koin)

- Cada módulo expõe **um** módulo Koin público: `coreDataModule`, `coreAnalyticModule`, `coreAuthModule`, `coreDesignSystemModule`, `coreNetworkModule`, `coreSecurityModule`, `featureLoginModule`, `featureRootModule`, `sharedModule` (interno).
- `coreDataModule` registra `IdGenerator` e `FinanceClock` em todas as plataformas; as portas financeiras, `FinanceStorage` e `SeedDefaultCategoriesUseCase` ficam no `coreDataMobileModule` (`mobileMain`), incluído só pelos módulos de plataforma de Android e iOS (a web não tem banco na v1 e não registra nada disso). Cada plataforma registra o seu `UserDatabaseGateway`.
- Módulos com código por plataforma incluem um `internal expect val core<X>PlatformModule: Module`, com um `actual` por plataforma (ex.: `coreDataModule = module { includes(coreDataCommonModule, coreDataPlatformModule) }`). O módulo comum precisa ser declarado antes do `val` que o inclui.
- `shared` agrega tudo:

```kotlin
val sharedModules: List<Module> = listOf(
    sharedModule, coreAnalyticModule, coreAuthModule, coreDataModule, coreDesignSystemModule,
    coreNetworkModule, coreSecurityModule, featureLoginModule, featureRootModule,
)
expect val platformModules: List<Module>
```

  `coreAnalyticModule` resolve a guarda do Firebase a partir de `coreDataModule`, e `coreNetworkModule` recebe o `AuthTokenProvider` do `coreAuthModule`; cada par sempre vai junto.
- `platformModules`: Android é vazio (o `BuildConfigProvider` fica no `androidApp`); iOS traz `IosBuildConfigProvider`; Web traz `WebBuildConfigProvider`.
- **`NavGraph` nomeados**: cada módulo registra o seu grafo com qualifier (`factory<NavGraph>(named("designsystem"))`, `factory<NavGraph>(named("feature_login"))`, `factory<NavGraph>(named("feature_root"))`), então `getAll<NavGraph>()` devolve todos sem "override". Features do dock fazem bind **somente** como `RootFeatureNavGraph`.
- **Ponto de entrada**:
  - `initKoin(declaration)` (`shared`) faz `startKoin { declaration(); modules(sharedModules + platformModules) }` e lança se o Koin já foi iniciado.
  - `initApp()` roda uma única vez (idempotente), define a severidade do Kermit (`Warn` em release, `Debug` caso contrário), executa todos os `ApplicationRunner` e reporta falhas ao Crashlytics/analytics. Deve ser chamado depois do Koin, na thread principal.
  - Android: `VelorApplication` chama `initKoin { androidLogger (só debug); androidContext; modules(appModule) }` e `initApp()`. iOS: `doInitKoin()` e `doInitApp()` no `AppDelegate`. Web: `initKoin { }` e `initApp()` em `main()`.
- **Verificação**: `AppModulesVerifyTest` (`androidApp`) usa `verify()` do Koin; `IosModulesResolutionTest` e `WasmModulesResolutionTest` (`shared`) resolvem as definições principais em iOS e Web.

---

## 7. Navegação (Navigation3)

- **`NavKey`** é um destino serializável (`@Serializable`), com argumentos como campos da própria chave. Chaves de diálogo usam `String`/enums do `core:router` (ex.: `SimpleDialogNavKey(type, dismissButton, confirmButton)`), nunca `StringResource`.
- **`NavGraph`** (`core:router`) tem duas funções que **toda** feature implementa:

```kotlin
interface NavGraph {
    fun EntryProviderScope<NavKey>.registerEntries()
    fun PolymorphicModuleBuilder<NavKey>.registerNavKeys()
}
```

  `registerNavKeys()` registra o serializer polimórfico de cada `NavKey` (`subclass(RootNavKey::class, RootNavKey.serializer())`). Esquecer uma chave só falha ao salvar o estado (mudança de configuração ou morte do processo), não na primeira navegação.
- `rememberNavGraphBackStack(navGraphs, vararg elements)` monta o back stack com o `SavedStateConfiguration` polimórfico a partir de todos os grafos injetados com `getAll()`.
- `NavigationModel(navKey, navigationMode)` e `NavigationMode` descrevem a transição; extensions em `NavBackStackExtensions.kt` aplicam a navegação.
- **Back**: `BackButton(onClick)` não conhece o sistema; as top bars recebem `onClickBack` e só mostram o botão quando ele existe. O `RootScreen` não instala back handler próprio: o `NavDisplay` desfaz a última aba escolhida e, na aba inicial, o sistema trata o back.
- **Gate de autenticação**: o `MainViewModel` (`shared`) resolve o destino inicial com `ResolveStartDestinationUseCase` e depois observa o `AuthState`, navegando sozinho e limpando a pilha (`REMOVE_ALL_SCREENS_STACK`): `SignedOut` → `WelcomeNavKey`, `SignedIn` com e-mail não verificado → `CheckEmailNavKey`, verificado → `RootNavKey`. As telas do login **não** navegam para esses destinos: cadastro, login, confirmação e saída só mudam o `AuthState`.
- **Casco**: `feature:root` hospeda os `RootFeatureNavGraph` num `NavDisplay` próprio cuja pilha guarda só raízes de aba (seção 22). Telas cheias (Ajustes, servidor, lançar) ficam na pilha principal (`LocalMainNavBackStack`).

---

## 8. Padrão MVI e analytics

Peças de `core:ui`:

```kotlin
interface UiState<T>          { val uiState: StateFlow<T> }
interface UiEvent<T>          { val uiEvent: SharedFlow<T> }
interface Intent<R>           { fun execute(intentReceiver: R) }
interface IntentReceiver<R>   { val intentReceiver: R; fun executeIntent(intent: Intent<R>) }
```

1. `UiState` é uma `data class` imutável com métodos baseados em `copy`.
2. `Intent` é uma `sealed interface`; cada caso chama um método do `IntentReceiver`.
3. O `ViewModel` estende `BaseViewModel` e implementa `UiState`, `UiEvent` e o receiver; é registrado com `viewModel { }` do Koin.
4. A tela é stateless: recebe `uiState`, o fluxo de `uiEvent` e `onExecuteIntent`.
5. A entrada em um `NavGraph` usa `koinViewModel<...>()` e `collectAsStateWithLifecycle()`.

Exemplo real: `MainViewModel` (`shared`) e `RootViewModel` (`feature:root`).

**Analytics**: cada módulo declara uma base `ModuleAnalytic : ScreenAnalytic` (nome da feature) e objetos por tela; eventos implementam `AnalyticEvent`. O envio passa por `AnalyticSender` (via `AsyncTaskUtils`), que enriquece o evento com versão, ambiente e plataforma. O `ViewModel` sobrescreve `sendOpenScreenAnalytic()` para o evento de abertura de tela.

---

## 9. Recursos (Compose Resources)

- Cada módulo com UI guarda recursos em `src/commonMain/composeResources/{drawable,values,values-pt}` e publica `app.velor.<módulo>.resources.Res`.
- Uso: `stringResource(Res.string.nome)`, `painterResource(Res.drawable.nome)` (sem `id =`). Quando dois `Res` entram no mesmo arquivo, use alias: `import app.velor.core.ui.resources.Res as UiRes`.
- APIs públicas recebem `StringResource` e `DrawableResource` (não mais ids inteiros).
- **Strings**: sem escapes `\'` e `\"` (o plugin não desescapa) e sem `@string/`; só `\n`, `\t`, `\\` e `\uXXXX`. Textos em português ficam em `values-pt`.
- **Vetores**: sem `@android:color/...` nem `?attr/...`; use cor literal.
- Recursos exclusivos do Android (ícone do app, splash, `colors.xml`, `themes.xml`) ficam em `androidApp/src/main/res`; o `production` tem `src/production/res`.
- Módulos sem recursos (ex.: `core:router`) não geram `Res` (`generateResClass = never`).

---

## 10. Firebase condicional e NoOps

O app **funciona sem Firebase**: quando a plataforma não tem configuração, Analytics e Remote Config viram implementações NoOp e o Crashlytics deixa de reportar.

| Plataforma | Como habilita | Sem configuração |
|---|---|---|
| Android | `google-services.json` na raiz do módulo ou em `androidApp/src/<flavor>/` (`develop`, `production`); o plugin google-services e o Crashlytics só são aplicados se o arquivo existir | NoOp; `FirebaseAvailability` consulta `Firebase.apps(context)` |
| iOS | `GoogleService-Info.plist` presente no bundle; o Firebase é configurado quando `FirebaseAvailability` é criada (na thread principal) | NoOp |
| Web | propriedades `velor.firebase.web.*` (abaixo); Analytics e Remote Config; Crashlytics é sempre NoOp | NoOp |

`FirebaseAvailability` (`core:common`) decide, em Koin, entre `FirebaseAnalyticsDataSource`/`RemoteConfigRepositoryImpl` e `NoOpAnalyticsDataSource`/`NoOpRemoteConfigRepository`. Um flavor Android sem `google-services.json` de release desliga o upload de mapping do Crashlytics.

**Propriedades do Firebase Web** (todas opcionais; **nunca** commite valores). Defina em `~/.gradle/gradle.properties`, em um `gradle.properties` local não versionado, via `-P` ou por variável de ambiente:

| Propriedade | Variável de ambiente | Obrigatória para habilitar |
|---|---|---|
| `velor.firebase.web.apiKey` | `VELOR_FIREBASE_WEB_API_KEY` | sim |
| `velor.firebase.web.applicationId` | `VELOR_FIREBASE_WEB_APPLICATION_ID` | sim |
| `velor.firebase.web.projectId` | `VELOR_FIREBASE_WEB_PROJECT_ID` | não |
| `velor.firebase.web.measurementId` | `VELOR_FIREBASE_WEB_MEASUREMENT_ID` | não (Analytics) |

A task `generateWebFirebaseConfig` (em `core:data`) gera `WebFirebaseConfig` em `build/generated` e `webFirebaseOptions()` devolve `null` se `apiKey` ou `applicationId` faltarem.

**Projetos Firebase.** Há dois: `velor-dev-app` (develop, uso local) e `velor-82437` (production, usado pela CI), cada um com seus apps Android, iOS e Web. As propriedades `velor.firebase.web.*` são uma só configuração, não por ambiente. Por convenção, o `~/.gradle/gradle.properties` local guarda a configuração do app Web de develop; para um build Web de produção, passe os valores do app Web de produção com `-P`. A propriedade Gradle (`-P` ou `gradle.properties`) tem precedência sobre a variável de ambiente, que só vale quando a propriedade não está definida; por isso, com a configuração de develop no `~/.gradle/gradle.properties`, a variável de ambiente não a substitui.

O Analytics (nas três plataformas) depende de o projeto Firebase estar vinculado a uma propriedade do Google Analytics; os dois projetos já estão. A configuração Web traz o `measurementId`.

---

## 11. Background e biometria

**Background** (`BackgroundScheduler`, em `core:data`)
- O contrato fica no `commonMain`; o mapeamento para o kmpworkmanager fica em `mobileMain` (`KmpBackgroundScheduler`).
- Android: `BackgroundApplicationRunner` inicializa o `KmpWorkManager` com `KoinAndroidWorkerFactory` (o `WorkManagerInitializer` padrão é removido no manifest do módulo).
- iOS: `KoinIosWorkerFactory` + inicialização no `AppDelegate`, com handlers de `BGTask` registrados em Swift (`handleMasterDispatcherTask` e `handleChainExecutorTask`). O `Info.plist` declara `BGTaskSchedulerPermittedIdentifiers` e `UIBackgroundModes` (processing e fetch).
- Web: `UnsupportedBackgroundScheduler` (resultado "não suportado").

**Biometria** (`core:security`)
- Contrato no `commonMain`: `BiometricAuthenticator`, `BiometricAvailabilityProvider`, `BiometricPromptInfo`, `BiometricResult` e `expect @Composable rememberBiometricAuthenticator()`.
- Android: `BiometricPrompt` (a Activity é um `AppCompatActivity`); `CipherProvider` existe só aqui.
- iOS: `LAContext` (`deviceOwnerAuthenticationWithBiometrics`, ou `deviceOwnerAuthentication` quando permite credencial do aparelho), com `LAError` mapeado. Exige `NSFaceIDUsageDescription` no `Info.plist`.
- Web: implementação "não suportada" (`BiometricErrorReason.UNSUPPORTED`).

---

## 12. Build e execução por plataforma

### Android

```bash
./gradlew :androidApp:assembleDevelopDebug
./gradlew :androidApp:installDevelopDebug
./gradlew :androidApp:assembleProductionRelease   # R8 + shrinkResources; assinatura veja a seção 14
```

`allowBackup` é `false`. O `proguard-rules.pro` do `androidApp` guarda as regras de release; valide o release em um aparelho antes de publicar.

### iOS

1. Uma vez (e sempre que mudarem as bibliotecas Firebase do GitLive), gere o pacote SwiftPM de ligação, com caminho absoluto:
   ```bash
   XCODEPROJ_PATH=$PWD/iosApp/iosApp.xcodeproj ./gradlew :shared:integrateLinkagePackage
   ```
2. Crie `iosApp/Configuration/Local.xcconfig` (ignorado pelo git) com o Team ID:
   ```
   DEVELOPMENT_TEAM = XXXXXXXXXX
   ```
3. Abra `iosApp/iosApp.xcodeproj` e use os schemes **Velor Dev** (`Debug-Develop`/`Release-Develop`) ou **Velor** (`Debug-Production`/`Release-Production`), ou pela linha de comando:
   ```bash
   xcodebuild -project iosApp/iosApp.xcodeproj -scheme "Velor Dev" \
     -configuration Debug-Develop -destination 'platform=iOS Simulator,name=<simulador>' build
   ```

A fase "Compile Kotlin Framework" executa `:shared:embedAndSignAppleFrameworkForXcode`. O framework `Shared` é estático e exporta o kmpworkmanager. As configurações vêm de `iosApp/Configuration/{Base,Develop,Production}.xcconfig` (bundle ID, nome, ícone, `VELOR_ENVIRONMENT`, tipo de build do Kotlin). As configurações Develop usam `iosApp/Info-Develop.plist`, que acrescenta `NSAllowsLocalNetworking` e `NSLocalNetworkUsageDescription`; as de Production usam `Info.plist`, sem acesso à rede local. Os dois arquivos devem ser mantidos em sincronia nas demais chaves. O host do BFF não vem mais do Xcode: é o `EnvironmentConfig` gerado pelo Gradle (seção "Host por ambiente"), e a geração roda dentro da própria compilação do framework (`embedAndSign` e `linkDebugFramework`). Sem `GoogleService-Info.plist` o app abre com Firebase desligado. A fase "Copy Firebase Config" copia `iosApp/Firebase/<develop|production>/GoogleService-Info.plist` (ignorado pelo git) para o bundle quando o arquivo existe. `MARKETING_VERSION` e `CURRENT_PROJECT_VERSION` do `Base.xcconfig` são os padrões locais; a CI os sobrescreve por argumento do `xcodebuild`.

### Web

```bash
./gradlew :webApp:wasmJsBrowserDevelopmentRun -Pvelor.env=develop
./gradlew :webApp:wasmJsBrowserDistribution -Pvelor.env=production
```

- `-Pvelor.env=develop|production` (padrão `develop`; outro valor falha o build) define o `WebBuildConfig` gerado em `shared`: `ENVIRONMENT`, `IS_DEBUG` (falso em produção), `APPLICATION_ID` (`app.velor` ou `app.velor.develop`), `VERSION_NAME` e `VERSION_CODE`.
- A saída de distribuição fica em `webApp/build/dist/wasmJs/productionExecutable`, com `index.html` e `webApp.js`.
- O `main()` do `webApp` faz `initKoin { }`, `initApp()` e `ComposeViewport(document.body!!) { App() }`.
- Como o `settings.gradle.kts` usa `RepositoriesMode.FAIL_ON_PROJECT_REPOS`, os downloads do Node, do Yarn e do Binaryen vêm de repositórios ivy declarados no próprio `settings.gradle.kts`, e o `build.gradle.kts` da raiz zera o `downloadBaseUrl` desses ambientes (assim o KGP não adiciona repositório de projeto).
- O navegador precisa de WebGL2. **CORS** é responsabilidade do backend: libere a origem em que o app Web for publicado.

---

## 13. Testes e cobertura

- **Ferramentas**: kotlin-test, `kotlinx-coroutines-test`, Turbine e **Mokkery** (mocks só de interfaces e classes abertas; para classes finais use fakes). O código comum só usa bibliotecas multiplataforma de teste. O `androidApp` usa JUnit 4 via `kotlin-test-junit`.
- **`core:testing`**: `BaseTest` (Main dispatcher de teste + `Logger.setLogWriters()` vazio).
- **Habilitar em um módulo**: aplique `alias(libs.plugins.velor.kmp.test)` (não aplique em `core:testing`).
- **Comandos**:
  ```bash
  ./gradlew :core:data:testAndroidHostTest          # host test Android do módulo
  ./gradlew :shared:iosSimulatorArm64Test           # iOS (simulador)
  ./gradlew :shared:wasmJsBrowserTest               # Web (precisa de Chrome)
  ./gradlew :androidApp:testDevelopDebugUnitTest    # inclui AppModulesVerifyTest
  ```
  O alvo `wasmJs` usa `kotlin-js-store/` (lockfile do Yarn) versionado.
- Testes de ida e volta do `SavedStateConfiguration` rodam em `iosTest` (o host test Android sem Robolectric falha em `Bundle`).
- **Cobertura**: `velor.kover` gera HTML em `kover/<módulo>`; o `androidApp` usa a variante fixa `developDebug`.

---

## 14. Assinatura (signing)

O `release` do `androidApp` só recebe `signingConfig` quando há keystore e senhas completos. Fontes, em ordem:

1. Variáveis de ambiente: `VELOR_SIGNING_STORE_FILE` (caminho absoluto ou relativo à raiz), `VELOR_SIGNING_STORE_PASSWORD`, `VELOR_SIGNING_KEY_ALIAS`, `VELOR_SIGNING_KEY_PASSWORD`.
2. Arquivos locais ignorados pelo git: `signing-keys/release/key` (keystore) e `app-properties/release/signing-key.properties` (ou `app-properties/signing-key.properties`).

Se algo faltar, o build avisa quais itens estão ausentes e gera o release sem assinatura.

**Versão**: `versionName` e `versionCode` do Android e `VERSION_NAME`/`VERSION_CODE` do `WebBuildConfig` vêm de `-Pvelor.versionName` e `-Pvelor.versionCode` (ou das variáveis `VELOR_VERSION_NAME` e `VELOR_VERSION_CODE`); sem eles valem os padrões do `AppConfig`. **Nunca** commite keystore, senhas ou `google-services.json`.

---

## 15. Passo a passo: criar uma feature

1. **Módulo**: crie `feature/<nome>/build.gradle.kts` com `velor.kmp.library`, `velor.kmp.compose` e `velor.kmp.test`; inclua `include(":feature:<nome>")` no `settings.gradle.kts` e dependências em `core:*` por `projects.core.*`.
2. **NavKey**: crie um `@Serializable data object/class XNavKey : NavKey` (no módulo da feature, ou no `core:router` se outros módulos precisarem navegar até ela).
3. **MVI**: `XUiState`, `XIntent`, `XIntentReceiver`, `XUiEvent` e `XViewModel : BaseViewModel(), UiState<...>, UiEvent<...>, XIntentReceiver`.
4. **Tela**: composable stateless em `presentation/ui/<nome>`; textos em `composeResources/values` e `values-pt`.
5. **NavGraph**: implemente `NavGraph` (ou `RootFeatureNavGraph` para registrar uma aba no casco) com `registerEntries()` e `registerNavKeys()`.
6. **Koin**: `val featureXModule = module { factory<NavGraph>(named("feature_x")) { NavGraphImpl() }; viewModel { XViewModel(...) } }` (use `factory<RootFeatureNavGraph>` para abas, sem bind em `NavGraph`).
7. **Plugue**: adicione `featureXModule` em `sharedModules` e `implementation(projects.feature.x)` em `shared/build.gradle.kts`.
8. **Analytics**: crie `XModuleAnalytic` e os `ScreenAnalytic` das telas.
9. **Plataforma**: se precisar de API do sistema, defina um contrato no `commonMain` e implemente por source set (`expect`/`actual` ou módulo Koin de plataforma).

---

## 16. Checklist externo ao repositório

- **Firebase** (plano Spark, feito): projeto de produção `velor-82437` (apps Android e iOS `app.velor` e Web "Velor Web") e projeto de develop `velor-dev-app` (apps Android e iOS `app.velor.develop` e Web "Velor Dev Web"), ambos com Google Analytics ligado. Configs locais (não versionadas) já baixadas: `androidApp/src/develop/google-services.json`, `iosApp/Firebase/develop/GoogleService-Info.plist` e `iosApp/Firebase/production/GoogleService-Info.plist`; o `google-services.json` de produção chega pela CI em `androidApp/src/production/` (secret `GOOGLE_SERVICES_JSON_BASE64`) e o plist de produção, pelo secret `GOOGLE_SERVICE_INFO_PLIST_BASE64` já cadastrado. Web: `~/.gradle/gradle.properties` com as propriedades `velor.firebase.web.*` do app Web de develop; para build Web de produção, passe as do app Web de produção com `-P` (seção 10).
- **iOS**: Team ID em `Local.xcconfig` (pendente, depende da conta Apple Developer); App IDs na Apple Developer com Background Modes; ícones reais em `Assets.xcassets` (`AppIcon` e `AppIcon-Develop`); o `GoogleService-Info.plist` por configuração já está em `iosApp/Firebase/<develop|production>/` (o build phase copia o do `VELOR_ENVIRONMENT`); falta o script de upload de dSYM do Crashlytics.
- **Android**: ícones do launcher e do Play Store; Play Console; keystore de release e senhas (seção 14).
- **Web**: hospedagem e CORS do backend para a origem publicada.
- **Backend**: ambientes `develop` e `production` correspondentes aos do app.
- **CI/CD**: itens da seção 17.

---

## 17. CI/CD

GitHub Actions + fastlane. Nada de segredo é versionado: tudo chega por GitHub Secrets e Variables. O ambiente **develop** existe só para uso local: a CI nunca o distribui. Betas e releases usam sempre **production** (`app.velor`, scheme "Velor", flavor `production`, Firebase de produção).

### Fluxo de disparos

| Evento | Workflow | O que faz |
|---|---|---|
| Pull request para `main` | `ci.yml` | Android (`testDevelopDebugUnitTest`, host tests de `core:data` e `core:analytic`, `assembleDevelopDebug`), iOS (`iosSimulatorArm64Test` de `shared` e `core:router` + `xcodebuild` do "Velor Dev" para o simulador, sem assinatura) e Web (`wasmJsBrowserDistribution` + `wasmJsBrowserTest` com o Chrome do runner). |
| Push/merge na `main` | `ci.yml` | Os mesmos jobs. Não publica nada. |
| PR **mergeado** na `main` com o label `beta` | `beta.yml` | Espera o check `CI OK` do commit de merge ficar verde (falha se não passar ou em 67 minutos) e publica o beta desse commit: Android production (APK release assinado) no Firebase App Distribution e iOS "Velor" (Release-Production) no TestFlight. |
| Tag `v*` (ex.: `v1.2.3`) | `release.yml` | Valida a tag (`vX.Y.Z` e commit na `main`), pede aprovação do environment `production` e publica o Android production (AAB) no Google Play e o iOS production no App Store Connect, sem enviar para revisão. |

Detalhes:
- **Merge só com CI verde**: o `ci.yml` sempre roda; um job `Changes` (dorny/paths-filter) pula os jobs pesados quando o PR só altera `*.md`, e o job agregador `CI OK` passa nesse caso. A proteção da `main` exige o check `CI OK`, PR e branch atualizada (veja "Configurar o repositório").
- **Beta por label**: o label `beta` pode ser posto antes do merge (o beta sai no merge) ou depois (o beta sai ao pôr o label). Outros labels não disparam nada. O workflow usa `pull_request` (o GitHub bloqueia `pull_request_target` em repositório público): só PRs do próprio repositório publicam beta, pois PRs de fork não recebem segredos. O checkout é do commit de merge (já na `main`). Como o `ref` da execução é o do PR, não restrinja o environment `beta` a branches. Quem pode pôr label (triage ou superior) pode disparar um beta.
- PRs cancelam execuções antigas do mesmo PR. Beta e release nunca são cancelados (`concurrency` em fila).
- Runners: `ubuntu-latest` (Android e Web) e `macos-26` (iOS) com Xcode 26.6 (`CI_XCODE_VERSION` nos workflows). Os minutos de macOS são gratuitos em repositório público.
- Caches: Gradle (`gradle/actions/setup-gradle`, gravação só na `main`), `~/.konan` e pacotes SwiftPM (`build/SourcePackages`).

### Versionamento

`.github/scripts/version.sh` define, para o Gradle, o fastlane e o `xcodebuild`:
- `VELOR_VERSION_NAME`: numa tag `v1.2.3` vale `1.2.3`. No beta vale a **próxima versão de correção** da última tag `v*` (última `v1.2.3` gera beta `1.2.4`), porque o App Store Connect fecha a versão já lançada para novos builds; sem tag, vale o padrão do `AppConfig` (`1.0.0`).
- `VELOR_VERSION_CODE` (Android `versionCode`, iOS `CURRENT_PROJECT_VERSION`): minutos desde a época Unix. É um número único e crescente entre beta e release, que compartilham o mesmo app nas lojas (um contador por workflow colidiria). Reexecutar um job gera um código novo.
- O Web usa o mesmo `versionName`/`versionCode` no `WebBuildConfig`.
- O APK de beta é assinado com a chave de upload, não com a do Play App Signing: quem tiver a versão da loja instalada precisa desinstalá-la antes de instalar o beta.

### Criar uma release

```bash
git switch main && git pull
git tag v1.2.3
git push origin v1.2.3
```

Depois aprove o deploy em Actions > Release (environment `production`). Um clique aprova Android e iOS. Com `PLAY_TRACK=production` e `PLAY_ROLLOUT=0.1`, o Android sai em rollout de 10%; a promoção para 100% e o envio do iOS para revisão são feitos nos consoles.

### Configurar o repositório

Depois de criar o repositório (e com `gh` autenticado como administrador), rode uma vez:

```bash
PRODUCTION_REVIEWER=<login-github> .github/scripts/setup-repo.sh joaovictor7/velor
```

O script:
- cria o label `beta`;
- cria o environment `beta` (sem revisores) e o `production` (com o revisor informado em `PRODUCTION_REVIEWER`, se houver);
- protege a `main` com `gh api -X PUT repos/<repo>/branches/main/protection`: check obrigatório `CI OK` com branch atualizada (`strict`), PR obrigatório (0 aprovações, para uso solo), histórico linear, conversas resolvidas, sem force push nem exclusão, regras valendo também para administradores (`ENFORCE_ADMINS=false` para liberar o admin).

Os checks só podem ser exigidos depois que o `CI OK` rodou ao menos uma vez no repositório; se a API reclamar, abra um PR de teste antes.

### Environments

- `beta`: sem revisores. Guarda os segredos de distribuição do beta (sem as credenciais do Play).
- `production`: **required reviewers**. Guarda os segredos de release, inclusive o do Play.

Os segredos ficam nos environments (não no repositório) para que workflows de PR não os enxerguem. Os valores compartilhados (keystore, App Store Connect, config do Firebase de produção) são cadastrados nos dois.

### Secrets

| Nome | Environment | Para que serve / como gerar |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | beta, production | Keystore de upload em base64: `base64 -i upload.jks \| pbcopy`. |
| `ANDROID_KEYSTORE_PASSWORD` | beta, production | Senha do keystore (`VELOR_SIGNING_STORE_PASSWORD`). |
| `ANDROID_KEY_ALIAS` | beta, production | Alias da chave (`VELOR_SIGNING_KEY_ALIAS`). |
| `ANDROID_KEY_PASSWORD` | beta, production | Senha da chave (`VELOR_SIGNING_KEY_PASSWORD`). |
| `GOOGLE_SERVICES_JSON_BASE64` | beta, production | `google-services.json` do app `app.velor` (Firebase de produção) em base64; escrito em `androidApp/src/production/`. Opcional: sem ele o build sai sem Firebase. |
| `GOOGLE_SERVICE_INFO_PLIST_BASE64` | beta, production | `GoogleService-Info.plist` do app iOS de produção em base64; escrito em `iosApp/Firebase/production/`. Opcional. |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | beta | Conteúdo JSON de uma service account com o papel "Firebase App Distribution Admin" no projeto `velor-82437`. |
| `PLAY_SERVICE_ACCOUNT_JSON` | production | Conteúdo JSON da service account com acesso ao app no Play Console (Users and permissions, permissão de release; a API Google Play Android Developer precisa estar habilitada no projeto do Cloud). |
| `ASC_KEY_BASE64` | beta, production | Chave `.p8` da App Store Connect API em base64 (`base64 -i AuthKey_XXXX.p8`). Gere em App Store Connect > Users and Access > Integrations, com o papel **Admin** (exigido para o Xcode criar o certificado de distribuição gerenciado na nuvem). |
| `IOS_DIST_CERT_BASE64` | beta, production | Opcional. Certificado "Apple Distribution" `.p12` em base64. Só use se a assinatura automática pela chave da API não bastar. |
| `IOS_DIST_CERT_PASSWORD` | beta, production | Senha do `.p12` (obrigatória se `IOS_DIST_CERT_BASE64` existir). |

### Variables

| Nome | Environment | Para que serve |
|---|---|---|
| `IOS_TEAM_ID` | beta, production | Team ID da Apple (10 caracteres); escrito em `iosApp/Configuration/Local.xcconfig` no runner. |
| `ASC_KEY_ID` | beta, production | ID da chave da API do App Store Connect. |
| `ASC_ISSUER_ID` | beta, production | Issuer ID da API do App Store Connect. |
| `FIREBASE_APP_ID_ANDROID` | beta | ID do app Android `app.velor` no Firebase (`1:123:android:abc`). |
| `FIREBASE_TESTER_GROUPS` | beta | Opcional. Grupos de testadores (aliases separados por vírgula). |
| `PLAY_TRACK` | production | Trilha do Google Play. Padrão no workflow: `production`; use `internal` enquanto o app não estiver publicado. |
| `PLAY_ROLLOUT` | production | Opcional. Fração do rollout (ex.: `0.1`). Vazio = 100%. |
| `IOS_DELIVERY_ENABLED` | repositório | `true` liga os jobs iOS do beta e da release; sem ela (ou diferente de `true`) eles são pulados. |

O iOS fica desligado até a conta Apple Developer existir; para ativar: `gh variable set IOS_DELIVERY_ENABLED --body true`.

### Assinatura iOS

Assinatura automática: o `xcodebuild` roda com `-allowProvisioningUpdates` e a chave da API do App Store Connect (`-authenticationKeyPath/ID/IssuerID`), tanto no archive quanto no export. O fastlane cria um keychain temporário (`setup_ci`). Se o Xcode não conseguir obter o certificado de distribuição só pela chave, importe um `.p12` com `IOS_DIST_CERT_BASE64`/`IOS_DIST_CERT_PASSWORD`.

### Lanes

`bundle exec fastlane android beta | android release | ios beta | ios release`. As lanes leem os segredos das variáveis de ambiente listadas acima; para testar localmente exporte-as (inclusive `VELOR_VERSION_CODE`).

### Fora do repositório

- App Store Connect: um só app, `app.velor`, com o App ID e o Background Modes; o `Info.plist` declara `ITSAppUsesNonExemptEncryption = false`: o app usa apenas criptografia isenta (HTTPS/TLS e APIs do sistema); reveja a chave se o app passar a usar criptografia própria.
- Firebase: só o projeto de produção (`velor-82437`) é usado pela CI, com os apps Android e iOS `app.velor`, App Distribution habilitado e um grupo de testadores.
- Google Play Console: app `app.velor` criado e com a primeira versão enviada manualmente (a API não cria o app), Play App Signing ativo, service account convidada.
- GitHub: executar `.github/scripts/setup-repo.sh` (label, environments e proteção da `main`).

---

## 18. BFF

O app fala com o BFF (Ktor) pelo contrato publicado `app.velor:contract` (rotas, headers, `MeResponse`, `ErrorResponse` e `ApiErrorCode`). O `core:network` expõe o contrato como `api`.

- **Dependência e credencial**: o repositório Maven (GitHub Packages, `joaovictor7/velor-bff`) está em `dependencyResolutionManagement` no `settings.gradle.kts`, restrito ao grupo `app.velor`. A leitura usa `gpr.user` e `gpr.key` (token com `read:packages`) em `~/.gradle/gradle.properties`, ou `GITHUB_ACTOR` e `PACKAGES_READ_TOKEN` na CI. O `GITHUB_TOKEN` do workflow não serve: o pacote Maven pertence ao repositório `velor-bff`, e a permissão de leitura segue a do repositório que publica, então o token do repositório do app recebe "Could not find app.velor:contract". O secret de repositório `PACKAGES_READ_TOKEN` é um token classic com escopo `read:packages`; quando ele vencer ou for revogado, a CI volta a falhar com esse erro até o secret ser renovado. A credencial nunca vai para o repositório. A versão do contrato fica em `velorContract` no catálogo; o Android consome o artefato `jvm`.
- **Host por ambiente**: fonte única nas propriedades do Gradle `velor.bff.devUrl` e `velor.bff.prodUrl`, lidas nesta ordem: `-P` ou `~/.gradle/gradle.properties`, `local.properties` da raiz do projeto (ignorado pelo git) e as variáveis `VELOR_BFF_DEV_URL` e `VELOR_BFF_PROD_URL`. O plugin `velor.environment.config` (em `core:domain`) gera `EnvironmentConfig` em `commonMain` com `DEVELOP_BFF_URL` (padrão `http://localhost:8080`) e `PRODUCTION_BFF_URL` (padrão vazio), e `BffEndpointRepositoryImpl` escolhe um deles pelo `flavor` em runtime. O mesmo valor serve a Android, iOS e Web; `BuildConfigModel` não tem mais `bffBaseUrl`, e `BuildConfig.BFF_URL`, `VELOR_BFF_URL` (xcconfig e `Info.plist`) e o campo próprio do `WebBuildConfig` foram removidos.

| Plataforma | Como o ambiente é escolhido em runtime |
|---|---|
| Android | flavor `develop` ou `production` |
| iOS | `VELOR_ENVIRONMENT` do xcconfig, lido de `VelorEnvironment` no `Info.plist` (ausente ou inválido vira production) |
| Web | `-Pvelor.env=develop\|production` (padrão `develop`), gravado no `WebBuildConfig` |

  No emulador Android o `localhost` do padrão não alcança o computador: use `adb reverse tcp:8080 tcp:8080` ou defina `velor.bff.devUrl=http://10.0.2.2:8080`. No iPhone físico, defina `velor.bff.devUrl` com o IP do computador (por exemplo `http://192.168.0.10:8080`). Sem URL de produção definida, o cliente falha com `ApiError.EndpointNotConfigured`.
- **Override no develop**: `BffEndpointRepository` (contrato em `core:domain`, implementação em `core:data` sobre o `PreferenceDataSource`) permite `setOverride(url)` e `clearOverride()` só quando o flavor não é production; em production o override é ignorado. A URL é validada por `BffBaseUrl.normalize` (http/https, host e porta opcional, sem caminho). `BffClient` lê a base a cada request, então a troca vale sem reiniciar o app. `BffHealthRepository` (contrato em `core:domain`, implementação `BffHealthRepositoryImpl` em `core:network`) faz `GET {base}/health` (sem credencial, timeout de 5 s) e aceita uma URL candidata para testar antes de salvar; o `feature:login` depende só do contrato.
- **Plugin do cliente** (`BffPlugin`, instalado no `BffClient` e no `BffPublicClient`; só o primeiro recebe o `AuthTokenProvider` e o `SessionEvents`): aplica a base URL, `X-Request-Id` (UUID) e `Authorization: Bearer` quando o `AuthTokenProvider` devolve token (implementado pelo `SessionManager` do `core:auth`). Em `401 TOKEN_EXPIRED`, pede `getIdToken(forceRefresh = true)` e repete a requisição uma vez; em `401 UNAUTHENTICATED`, emite `SessionEvent(rejectedToken)` em `SessionEvents` (`core:domain`), com o token que o servidor recusou. O log do Ktor fora de release não registra `/v1/auth/` nem `/v1/me` (corpos com senha, e-mail e tokens). Outros códigos não são repetidos. O Bearer padrão do `ktor-client-auth` não é usado porque renovaria em todo 401.
- **Erros**: `ApiHandlerUtils.errorHandler` converte a resposta de erro em `ApiError.Server` (`httpStatus`, `code: ApiErrorCode?`, `requestId`, `details`, `retryAfterSeconds` no 429 e `retryable`). Código desconhecido cai no status HTTP. Falha de conectividade vira `ApiError.Network`. O `message` do servidor não é exposto: a UI traduz pelo `code`. `CancellationException` é sempre repassada.

### Login, sessão e conta

O login inteiro passa pelo BFF; o app **não** usa o SDK do Firebase Auth. Rotas (`ApiRoutes.AUTH_*`), DTOs (`app.velor.contract.auth`: `SignUpRequest`, `SignInRequest`, `GoogleSignInRequest`, `RefreshRequest`, `PasswordResetRequest`, `AuthSessionResponse`, `AuthUserDto`), `PasswordPolicy`, `ClientPlatform` e os códigos de erro (`INVALID_CREDENTIALS`, `INVALID_REFRESH_TOKEN`, `EMAIL_ALREADY_IN_USE`, `WEAK_PASSWORD`, além de `RATE_LIMITED` para excesso de tentativas) vêm do contrato 0.3.0 (`velorContract`, que acrescenta `CURRENT_PASSWORD_INCORRECT`, `PASSWORD_NOT_SET` e `PASSWORD_CHANGED_SIGN_IN_REQUIRED`); o `core:auth` não tem DTOs nem rotas próprios e os códigos são lidos pelo enum `ApiErrorCode`. O login com Google (`AUTH_GOOGLE`) já existe no contrato, mas ainda não é consumido pelo app.

- **Clientes**: `BffClient` (rotas com Bearer: `/v1/me`, `/v1/auth/verification`, `/v1/auth/sign-out`) e `BffPublicClient` (sem credencial: `sign-in`, `sign-up`, `refresh`, `password-reset`). Os dois usam o `BffPlugin`, que manda `ApiHeaders.CLIENT` (`X-Velor-Client`, com o `headerValue` do `ClientPlatform` resolvido de `BuildConfigModel.platform` por `ClientPlatform.fromHeader`; na Web também é a proteção CSRF) e `X-Request-Id` em toda chamada. O header é obrigatório em sign-up, sign-in, google, refresh e sign-out; sem ele o BFF responde `400 MALFORMED_REQUEST`. A separação evita a dependência circular entre o `SessionManager` e o cliente.
- **Rotas**: `POST /v1/auth/sign-up` (201), `sign-in`, `google`, `refresh`, `verification` (204, Bearer, 1 por 60 s), `password-reset` (204 sempre) e `sign-out` (204, Bearer). Cadastro e login devolvem `AuthSessionResponse` (`idToken`, `expiresIn`, `refreshToken` nulo na Web, `user`). O `/v1/me` continua usando o `idToken` como Bearer e responde `401` para token revogado ou usuário removido.
- **`SessionManager`** (`core:auth`, implementa `AuthTokenProvider`): guarda `idToken` e expiração em memória, renova com um único refresh em andamento (`Mutex`) quando o token expira em menos de 60 s ou quando o plugin pede `forceRefresh` (`TOKEN_EXPIRED`), e expõe `AuthState` (`Loading`, `SignedOut`, `SignedIn(user)`). `INVALID_REFRESH_TOKEN` limpa tudo e emite `SignedOut`; um `SessionEvent` só limpa se o token recusado ainda for o da sessão atual (`invalidateRejected`) e nenhuma troca de credencial estiver em andamento. Falha de rede ou erro de servidor no refresh não desloga: `getIdToken` repassa o erro.
- **Armazenamento** (`SecureStringStore`): guarda o refresh token e o `AuthUser` em cache (JSON) para o estado inicial offline.

| Plataforma | Onde fica | Refresh |
|---|---|---|
| Android | `SharedPreferences` (`velor_session`) cifrado com o `CipherProvider` do `core:security` (AES no Keystore) | corpo `{ refreshToken }` |
| iOS | Keychain (`kSecClassGenericPassword`, `AfterFirstUnlockThisDeviceOnly`) | corpo `{ refreshToken }` |
| Web | só memória; o refresh token é o cookie `velor_refresh` (HttpOnly, `Path=/v1/auth`, `SameSite=Lax`) do BFF, apagado em `INVALID_REFRESH_TOKEN` | sem corpo; o engine Js manda os cookies (`fetchOptions { credentials = INCLUDE }` em `BffPlatformRequest.wasmJs.kt`) |

- **Abertura do app**: `SessionApplicationRunner` (um `ApplicationRunner`, então roda em `initApp()`) chama `SessionManager.restore()`: com refresh token (mobile) ou sempre (Web), tenta o refresh; `INVALID_REFRESH_TOKEN` leva a `SignedOut`; falha de rede com usuário em cache leva a `SignedIn` (offline). O mesmo runner escuta `SessionEvents` e chama `SessionManager.invalidateRejected(rejectedToken)`.
- **Casos de uso** (`core:auth`): `SignInUseCase`, `SignUpUseCase` (valida o `PasswordPolicy` do contrato: 8+ caracteres, uma letra e um número; em `SERVICE_UNAVAILABLE` a conta pode já existir no Firebase, então tenta o sign-in com as mesmas credenciais e, se falhar, devolve o erro original do cadastro), `ResendEmailVerificationUseCase`, `ConfirmEmailVerifiedUseCase` (refresh e leitura de `emailVerified`), `SendPasswordResetUseCase`, `SignOutUseCase` (chama `/sign-out` e limpa a sessão local mesmo se falhar), `DeleteUserAccountUseCase` (§28), `ObserveAuthStateUseCase` e `SyncAccountUseCase` (`GET /v1/me`). Os erros chegam como `AuthError` (`InvalidCredentials`, `EmailAlreadyInUse`, `WeakPassword`, `TooManyRequests(retryAfterSeconds)`, `InvalidSession`, `CurrentPasswordIncorrect`, `PasswordNotSet`, `PasswordChangedSignInRequired`, `Network`, `EndpointNotConfigured`, `ServiceUnavailable`, `Unknown`).
- **Conta após a autenticação**: `SignInUseCase` e `SignUpUseCase` chamam `SyncAccountBestEffortUseCase` (`GET /v1/me`) depois de estabelecer a sessão, e a tela `CheckEmail` chama o mesmo caso de uso quando o e-mail é confirmado. Ele roda em `NonCancellable`, porque a mudança do `AuthState` destrói a tela que iniciou o login; falha é ignorada (uma sessão recusada é encerrada pelos eventos de sessão, que comparam o token recusado).
- **Gate de entrada** (`ResolveStartDestinationUseCase`, devolve `StartDestination`; a navegação é da feature): sem URL do BFF → `UNAVAILABLE`; espera o fim do `Loading`; `SignedOut` → `LOGIN`; `SignedIn` com e-mail de senha não verificado → `CHECK_EMAIL`; verificado → `HOME`, sem esperar a rede. O `SessionManager` publica o usuário em cache assim que lê o armazenamento e renova o token em segundo plano; depois do restore, o `SessionApplicationRunner` chama o `SyncAccountBestEffortUseCase`, e `InvalidSession` vira `SignedOut`, que o `MainViewModel` leva à `Welcome`.

### Telas e fluxo do login (`feature:login`)

Todas usam o `LoginLayout` (herói em cima no compacto, duas colunas no largo) e o padrão MVI da seção 8; os erros de `AuthError` viram texto inline na tela ou toast.

| Tela (`NavKey`) | Comportamento |
|---|---|
| `WelcomeNavKey` | Herói com os últimos lançamentos (valores borrados) e o gráfico dos dias do mês; "Entrar", Google e Facebook (desabilitados, só o nome), "Criar conta" e "Termos · Privacidade"; no develop, servidor de desenvolvimento |
| `SignInNavKey` | E-mail e senha e "Esqueci a senha"; voltar pela seta |
| `SignUpNameNavKey` (passo 1/3) | Nome (2+ caracteres) e e-mail válido habilitam "Continuar", que abre `SignUpPasswordNavKey(displayName, email)`; a volta é pela seta |
| `SignUpPasswordNavKey` (passo 2/3) | Senha (voltar pela seta mantém o que foi digitado no passo 1) com três barras de força, descritas só para leitor de tela (fraca: vermelho; boa: acento; forte, com 12+ caracteres ou símbolo: receita) e os três requisitos do `PasswordPolicy` do contrato marcados em tempo real numa linha. "Criar conta" chama `SignUpUseCase`; erros: e-mail já usado (com botão "Entrar"), senha fraca, muitas tentativas (com `retryAfterSeconds`), rede e desconhecido. No sucesso nada é navegado: o gate leva a `CheckEmailNavKey` |
| `CheckEmailNavKey` (passo 3/3) | E-mail da sessão e "Toque no link que enviamos". "Já confirmei" renova a sessão (`ConfirmEmailVerifiedUseCase`); se ainda não verificado, mostra aviso inline, e se verificado o gate leva à raiz. "Reenviar e-mail" fica desabilitado por 60 s ("Reenviar em 0:42") e usa o `retryAfterSeconds` de `TooManyRequests`. "Usar outro e-mail" faz `SignOutUseCase` e o gate leva a `WelcomeNavKey` |
| `UnavailableNavKey` / `DevServerNavKey` | Sem URL do BFF; ajuste do endereço do servidor no develop |

O indicador de passos é o parâmetro `step` do `LoginLayout` (`StepProgress`): no compacto são três barras no herói; no largo, as barras ficam acima do título do formulário (até 360 dp), com a timeline e o gráfico do último acesso centralizados à esquerda em todos os passos. A saída da conta fica em Ajustes (com confirmação) e nas telas de problema do banco do `feature:root`.

---

## 19. Design system: tokens de dimensão

Telas e componentes **não usam `dp` avulso**: toda medida vem dos tokens de `VelorTheme` (`core:designsystem`). Valores do protótipo são arredondados para o token mais próximo (empate sobe, exceto em raios de controle e bordas).

| Acesso | Tokens (dp) | Quando usar |
|---|---|---|
| `VelorTheme.spacing` | `xxs` 4, `xs` 8, `sm` 12, `md` 16, `lg` 24, `xl` 32, `xxl` 48 | padding, margem e `spacedBy`; também alturas decorativas (barras, marcadores) |
| `VelorTheme.sizing` (ícones) | `iconSm` 16, `iconMd` 20, `iconLg` 24 | ícones e glifos |
| `VelorTheme.sizing` (controles) | `controlXs` 32, `controlSm` 40, `controlMd` 48, `controlLg` 56 | altura/largura de botões, campos, chips, avatares, áreas de toque; `controlMd` é o alvo de toque mínimo |
| `VelorTheme.sizing` (layout) | `barHeight` 80, `sideNavWidth` 256, `navRailWidth` 80 | barra superior e navegação lateral |
| `VelorTheme.sizing` (larguras máximas) | `maxWidthForm` 400, `maxWidthContent` 480, `maxWidthWide` 560 | `widthIn(max = ...)` de formulários, conteúdo e layouts largos |
| `VelorTheme.radius` | `tiny` 4, `small` 8, `medium` 12, `large` 16, `card` 20, `hero` 24, `sheet` 32, `full` | formas |
| `VelorTheme.stroke` | `hairline` 1, `regular` 2 | bordas, divisores, anel de foco |
| `VelorTheme.elevation` | `raised` 8 | sombra de toast |

Regras:
- Escolha o token pela função (espaço entre elementos, tamanho de controle, ícone), não só pelo número. Se nenhum token serve, a escala é que deve mudar, não a tela.
- Constantes `private val` em arquivos de componente são aceitas apenas como apelido de token (`private val rowGap = VelorTheme.spacing.xs`).
- Exceções que mantêm `dp` literal: pontos de corte de largura (`WindowWidthClass`, `LedgerTableLevel`), larguras de coluna da tabela do ledger, dimensões de placeholder dos skeletons (imitam o conteúdo) e funções de `@Preview`. Tamanhos de fonte seguem `Typography` (`sp`).
- **Componente não define espaço externo.** Nenhum componente (`ScreenHeader`, `ScreenHeaderSkeleton`, linhas, cartões) põe margem ao redor de si: quem posiciona é o contêiner da tela. O espaço do cabeçalho é de um lugar só, `ContentContainer(header = ...)` / `HeaderSlot` (`core:designsystem`, `scaffold/ContentContainer.kt`): `spacing.sm` acima e `spacing.md` entre o cabeçalho e o conteúdo, igual com o cabeçalho fixo (`AppScaffold(topBar = { ContentContainer(header = ...) })`, o corpo vem depois sem espaço superior), dentro da rolagem (`ContentContainer(modifier = ...verticalScroll(...), header = ...)`, `rememberHeaderInScroll`: `HeaderSlot` dentro da rolagem) e nas abas sem `AppScaffold` (Início, Extrato, Contas, Análises). A tela não repete esse espaço no conteúdo (só `padding(bottom = ...)` ou nada) nem dobra o do esqueleto, do estado vazio ou de erro; o Extrato não põe o espaço como item da lista, para o índice de "hoje" não mudar.

---

## 20. Domínio financeiro

Vive em `core:domain`, pacote `app.velor.core.domain.finance`, em Kotlin puro (`commonMain`, sem banco, tela ou plataforma). Subpacotes: `model` (modelos, enums, `FinanceError`, `FinanceResult`), `repository` (portas), `provider` (`IdGenerator`, `FinanceClock`) e `rule` (regras puras).

- **Modelos:** `FinancialAccount` (com `institutionIspb` opcional: 8 caracteres, dígitos ou letras maiúsculas), `Category`, `FinancialTransaction`, `TransactionSeries` (parcelas ou repetição mensal) e `DefaultCategory` (as 13 categorias padrão, com chave estável; o nome exibido vem dos recursos de quem faz a semeadura). `Account` e `AccountRepository` continuam sendo a conta de login.
- **Dinheiro e datas:** centavos `Long` com sinal (saída e transferência negativas, entrada positiva); data do lançamento em `LocalDate`; instantes em `Instant`. Nenhuma regra lê o relógio: "hoje" entra como parâmetro (`Ledger.today`; `FinanceClock` para quem chama).
- **Criação:** `validated()` de cada modelo normaliza (espaços, sigla em maiúsculas) e devolve `FinanceResult` com `FinanceError` tipado; `planNewSeries` valida a série e gera todas as linhas. `CreateSeriesUseCase(SeriesDraft)` cria parcelas (só saída; o valor do rascunho é o total) ou repetição mensal (saída ou entrada; o valor é o de cada ocorrência) numa gravação atômica (`SeriesWrite`) e devolve `SavedSeries` (a escrita e a que a desfaz); só a primeira linha pode vir paga, e não quando cai na fatura de uma conta que liquida parcelas (`settlesInstallmentOn`); `UndoCreateSeriesUseCase` apaga a série e tudo o que ela tem, inclusive ocorrências geradas depois. Transferência não repete: `TransactionSeries` não tem conta de destino.
- **Invariantes:**
  - Lançamento: valor diferente de zero; categoria só em saída e entrada; destino só em transferência e diferente da origem; parcela só em saída.
  - Parcelas: 2 a 99, só em saída, soma exata (o resto de centavos vai nas primeiras) e datas no dia da série, usando o último dia em mês curto.
  - Efetivada: tem data de pagamento, ou é parcela com `autoSettle` numa conta cuja opção "parcelas no dia 1" vale desde o mês da parcela até o mês atual (status "na fatura").
  - Saldo da conta: saldo inicial mais lançamentos efetivados, menos as transferências efetivadas em que ela é destino. Saldo total e previsto total: só contas marcadas para somar e não arquivadas.
  - Entrou/saiu: uma regra só, `Ledger.countedEntries(range, includePending)`, usada por `monthSummary`, Análises, Fluxo e detalhe da categoria (confirmado vale até o fim do mês quando o período chega a hoje, mesmo datado depois: parcela na fatura, pago adiantado; pendente só até o fim do período). Só `INCOME` e `EXPENSE` efetivados, não "fora dos cálculos", em contas marcadas para somar, arquivadas incluídas (arquivar não apaga o histórico do mês). Previsto: saldo mais pendentes até o fim do mês, vencidas incluídas. Livre por dia: sobra do mês com pendentes dividida pelos dias que faltam; negativo vira zero com aviso. "A resolver": pendentes até o fim do mês atual, vencidas incluídas, sem as da fatura.
  - Repetição mensal: o app gera do mês de início da série até o mês atual mais 11, respeitando o fim da série, e sempre ao menos a ocorrência do mês de início (início além da janela gera só ela, e o completador segue quando a janela chegar); o início não pode ser anterior a `earliestMonthlyStart` (`FinanceLimits.MONTHLY_START_MAX_MONTHS_BACK` = 60 meses antes do mês atual; `planNewSeries` devolve `MonthlyStartTooOld`) e `overdueOnMonthlyCreation` conta as vencidas que a criação deixa em "A resolver" (as do passado, menos a primeira quando nasce paga), para a tela avisar antes de salvar. O ID da ocorrência é derivado de série e mês (`insertMissing` ignora as que já existem, inclusive excluídas). IDs das categorias padrão também são derivados da chave. `CompleteMonthlyOccurrencesUseCase` completa o que falta (idempotente, não traz de volta ocorrência excluída) para todas as séries mensais, as encerradas também: com o app meses fechado, as ocorrências até o fim da série passam a existir. Ele chama `TransactionSeriesRepository.completeMonthly`, que numa única transação do banco relê as séries mensais vivas, busca numa consulta só os meses que cada uma já tem (excluídos incluídos) e insere o que o domínio devolve; por isso série excluída, parada ou editada antes nunca recebe ocorrência velha e duas execuções nunca se sobrepõem. Uma série com linha inválida é pulada sem impedir as outras. O casco chama ao ficar `Ready` e a cada virada de mês (`FinanceClock.observeToday()`).
  - Editar ou excluir série: "só esta", "esta e as próximas" ou (só na exclusão) "série inteira" (`SeriesScope.WHOLE_SERIES`). Lançamento pago (efetivado ou "na fatura", que conta como pago) aceita corrigir só descrição e categoria; valor, dia, conta, "fora dos cálculos" e o estado de pagamento nunca mudam nele, e as anteriores à escolhida nunca mudam. "Só esta" numa paga com qualquer outro campo falha com `OccurrenceSettled`; em "esta e as próximas" cada campo vale no seu alcance (descrição e categoria também nas pagas do alcance, o resto só nas pendentes), então uma mudança só de valor, de dia ou de conta não toca nas pagas (em série de parcelas toda paga isso falha com `OccurrenceSettled`, porque não há o que gravar) e uma mista aplica cada campo ao seu alcance (`OccurrenceEdit.touchesPaid`). `planOccurrenceEdit` muda descrição, categoria, conta, "fora dos cálculos", valor (só repetição mensal: parcela mantém valor e quantidade) e dia do mês (`OccurrenceEdit.dayOfMonth`: cada lançamento muda de dia dentro do próprio mês, mês curto usa o último dia). Todos os campos de `OccurrenceEdit` são anuláveis e só os não nulos são gravados, nas pendentes alcançadas e, em "esta e as próximas", também na série (as ocorrências geradas depois usam os valores novos); nulo mantém o que cada lançamento e a série têm, então um campo que a pessoa não tocou (a categoria excluída que o formulário mostra como "Outros", por exemplo) nunca é sobrescrito. "Esta e as próximas" sobrescreve, nas pendentes alcançadas, só os campos alterados, inclusive o que uma edição anterior de "só esta" mudou nesses campos; a contagem da folha já inclui essas. `installmentsMovingToStatement` conta as parcelas pendentes alcançadas que passariam à fatura da conta escolhida (a tela avisa). `planOccurrenceDeletion` (com `WHOLE_SERIES` apaga a série e todas as linhas, pagas incluídas, numa gravação só; `planOccurrenceEdit` recusa esse escopo com `InvalidSeriesLink`; o completador mensal só lê séries não excluídas, então nada é recriado, e o Desfazer restaura série e linhas com pagamento, `endDate` e ocorrências geradas até ali) e `planStopRepeating` ("Parar de repetir": mantém a ocorrência escolhida e as anteriores, aplica a exclusão "esta e as próximas" à ocorrência seguinte, que fixa o `endDate`; sem seguinte, a série termina no mês da escolhida; só repetição mensal; `NoChange` se nada mudaria). `seriesImpact` conta o que cada escolha alcança (`SeriesImpact`: alvo pendente (`thisOnly`, vale só para excluir só esta), pendentes alcançadas, pagas no alcance, pendentes depois, se pode parar, total de lançamentos e de pagos da série e `balanceChangeIfDeletedCents`, quanto o saldo total muda se a série inteira sai). `SeriesImpact.editReach(scope, edit)` e `fullReach(scope)` devolvem `SeriesEditReach(full, descriptionAndCategory)`: as pendentes que mudam por inteiro e as pagas que mudam só descrição e categoria; é o que o aviso do formulário e a folha mostram. Casos de uso: `EditSeriesOccurrenceUseCase`, `DeleteSeriesOccurrenceUseCase` e `StopSeriesRepeatingUseCase` gravam atomicamente (`SeriesWrite`) e devolvem `SavedSeries`; `UndoSeriesChangeUseCase` aplica a escrita inversa sob a mesma trava (`exclusively`) das mudanças (série com o `endDate` anterior, valores e datas de pagamento anteriores, excluídas de volta), toda carimbada com a hora do Desfazer (`SeriesWrite.stampedAt`), e não a da mudança. Os três casos de uso de gravação partem de `SeriesChangeRunner` (carga do lançamento, da série, dos membros e das contas, gravação e escrita inversa). Ocorrências geradas pelo completador entre a mudança e o Desfazer não são tocadas.
  - Categoria excluída: só ela é marcada; os lançamentos aparecem em "Outros" do mesmo fluxo. Conta com lançamentos só é arquivada.
- **Portas:** `FinancialAccountRepository`, `CategoryRepository`, `FinancialTransactionRepository` e `TransactionSeriesRepository` (gravação atômica de série e lançamentos por `SeriesWrite`); `FinancialAccountRepository.applyInstallmentSettlement` grava a conta e as parcelas liquidadas juntas; nenhuma expõe tipos de banco. `TransactionSeriesRepository.completeMonthly` completa as séries mensais não excluídas, as encerradas também (podem faltar ocorrências até o fim), numa única operação atômica. `TransactionSeriesRepository.exclusively` serializa o completador de ocorrências e o `SeriesChangeRunner` (ler, planejar e gravar uma alteração de série nunca se intercala com a abertura do app ou a virada do mês); o completador pula série inválida e mês que não consegue ler, sem derrubar as outras.
- **Banco do usuário:** `FinanceStorage` expõe `state` (`NoUser`, `Opening`, `Ready`, `Unreadable`, `Failed`), `retry()` e `recoverUnreadable()`. Leituras em `Flow` das portas não emitem enquanto o estado não é `Ready` e seguem o usuário atual; chamadas `suspend` esperam o fim de `Opening` e lançam `FinanceStorageUnavailableException` nos outros estados. A tela trata o estado (sem usuário, ilegível: oferecer recuperar, falha: tentar de novo).
- **Restauração:** `upsert` nunca traz de volta uma linha excluída (preserva `deleted_at`); a volta é explícita: `restore(id, restoredAt)` em contas, categorias e lançamentos. `SeriesWrite` também carrega `restoreSeries` e `restoredTransactionIds`, e `SeriesWrite.inverse(previousSeries, previousTransactions, at)` monta, de forma atômica, o desfazer de uma gravação (apagadas voltam, criadas são excluídas, alteradas recebem o conteúdo anterior, inclusive o `endDate` da série). É a base do "Desfazer" e da importação, em que registro excluído volta.
- **Ledger compartilhado:** `ObserveLedgerUseCase` é um `single` por sessão do app: contas e lançamentos são lidos uma vez e um `Ledger` é montado por mudança, qualquer que seja o número de telas coletando (Contas, Extrato, detalhes, e a Início). A leitura para `idleTimeout` (5 s) depois que o último coletor sai e o resultado é descartado (voltar à aba nesse intervalo não mostra carregamento). `FinanceStorage.generation` cresce a cada mudança de `state` (a ordem em `UserDatabaseProvider.publish` é: estado, depois geração): cada leitura leva a geração em que nasceu e um coletor só recebe o que tem a geração atual, então sair da conta ou trocar de usuário nunca entrega o `Ledger` do anterior, mesmo que `state` mostre `Ready` antes e depois. Erro de leitura vira um valor lançado a cada coletor (a tela mostra "Tentar de novo"); coletar de novo, com o erro ainda guardado, refaz a leitura sem derrubar o escopo. A virada do dia (`FinanceClock.observeToday()`) entra na mesma leitura. Medido com 5 mil lançamentos e três coletores (Contas, Extrato e um detalhe): antes, cada gravação refazia a leitura e o `Ledger` uma vez por coletor (3 por gravação no banco real); depois, 1.
- **Último acesso:** a tela de entrada mostra, para quem já usou o aparelho, os 5 lançamentos mais recentes do mês (dia, sigla da conta, descrição e o tipo: entrada, saída ou transferência) e o gráfico dos dias do mês com o gasto confirmado de cada dia. Nunca há saldo, nome da pessoa nem valor: `LastAccessSnapshot` guarda só o mês, o dia de hoje, esses cinco itens e a parcela de cada dia sobre o maior (0 a 100); o valor da linha é um texto fixo desfocado (ou "••••" com "ocultar valores") e o leitor de tela lê "Entrada", "Saída" ou "Transferência" e "Valor oculto" (resumo gravado antes do tipo existir vale como entrada ou saída pelo campo antigo). Fora do mês guardado, o dia de hoje não é destacado (`forMonth`). `RecordLastAccessUseCase` (iniciado pelo `RootViewModel` enquanto o banco está `Ready`) grava 1 s depois de cada mudança do `Ledger` compartilhado; `discardOfOtherUsers()` (iniciado pelo `RootViewModel` ao entrar, sem esperar o banco) apaga o resumo de outro usuário assim que alguém diferente entra, mesmo que o banco dele falhe. Na tela de entrada, `LastAccessState` separa "lendo" (nada é desenhado), "sem resumo" (dados de exemplo) e "resumo gravado". Fica no `SecureStringStore` do `core:auth` numa segunda instância (Android: preferências cifradas pelo `CipherProvider`; iOS: Keychain com serviço próprio; web: memória, então o exemplo reaparece ao recarregar). Sair da conta e sessão expirada mantêm o resumo (é para ele que a tela existe); `LastAccessSnapshotRepository.clear()` é para a exclusão de conta (bloco 12).
- **Semeadura:** `SeedDefaultCategoriesUseCase(nameOf)` insere as categorias padrão por `insertMissing`; pode ser chamado a cada abertura (`Ready`), não muda as existentes nem traz de volta as excluídas. O nome vem de quem chama (recursos de texto da interface).

---

## 21. Banco local (`core:database`)

- **Versões:** Room 3.0.3 (`androidx.room3`), KSP 2.3.16, `androidx.sqlite` 2.7.1 (SQLite embutido, só no iOS) e SQLCipher `net.zetetic:sqlcipher-android` 4.22.0 (só no Android). O código fica em `mobileMain`; `wasmJs` compila o módulo vazio. As features nunca dependem dele: `core:data` implementa as portas de `core:domain`.
- **Esquema:** `accounts`, `categories`, `transactions` e `transaction_series`, com `id`, `created_at`, `updated_at`, `deleted_at` e `version` (0 = nunca enviado). Sem chave estrangeira, saldo nunca gravado, centavos `Long`, datas em texto `AAAA-MM-DD`, `occurrence_month` em `AAAA-MM`, instantes em milissegundos UTC e enums pela chave estável. `accounts` tem `institution_ispb` (texto, nulo). Os índices existem só para as consultas das portas (`transactions`: `date`, `account_id + date`, `counter_account_id + date`, `series_id`). O esquema é exportado em `core/database/schemas/` e versionado.
- **Escrita local:** `upsert` preserva `version` e `deleted_at` já gravados; `rawUpsert` grava a linha como veio (para dados do servidor). `insertMissing` ignora os ids que já existem, excluídos inclusive, e devolve quantos entraram. A exclusão é lógica (`softDelete`). `applySeriesChange` e `applyInstallmentSettlement` gravam várias linhas na mesma transação.
- **Abertura:** `openUserDatabase` devolve `DatabaseOpenResult` (`Opened`, `Unreadable` ou `Failed`). O arquivo se chama `velor-<32 hex do SHA-256 do userId>.db`, sem expor e-mail. Nenhum código apaga ou recria um arquivo ilegível; quem decide é a camada acima.
- **Android:** a chave chega pronta de `core:data` (próximo item); o arquivo vai em `databases/` do app, cifrado pelo SQLCipher. A biblioteca nativa atende páginas de 16 KB e soma cerca de 2,1 MB (arm64-v8a) ao app; o R8 usa as regras que a própria biblioteca traz.
- **iOS:** sem SQLCipher. O arquivo fica em `Application Support/Velor/` (fora de cache; entra no backup do iCloud, que serve de rede de segurança). A pasta recebe a proteção `NSFileProtectionCompleteUntilFirstUserAuthentication`: legível depois do primeiro desbloqueio, o que mantém as tarefas em segundo plano funcionando com o aparelho bloqueado; classes mais fortes (`Complete`, `CompleteUnlessOpen`) bloqueariam o SQLite com o aparelho bloqueado. Não verificável no simulador.
- **Chave do banco (Android, `core:data`):** `DatabaseKeyResolver` gera 32 bytes com `SecureRandom` por usuário, cifra o valor (hex) com o `CipherProvider` de alias próprio (`velor_database_key_alias`, separado do `aes_key_alias` da sessão; o qualificador é `DATABASE_CIPHER_QUALIFIER`) e grava em `SharedPreferences` próprio (`velor_database_keys`), separado da sessão: sair da conta não a apaga. A chave só é entregue depois de gravada (`commit`) e conferida (relida e decifrada), sempre antes de o arquivo existir. Com o arquivo já existente: chave ausente, ou que não decifra de forma definitiva (`BadPaddingException`, `KeyPermanentlyInvalidatedException`, `CipherKeyMissingException`, `UnrecoverableKeyException` sem `android.security.KeyStoreException` na cadeia, ou conteúdo inválido), vira `Unreadable` e nenhuma chave nova é gerada; qualquer outra falha do keystore vira `Failed` (pode passar; nada é tratado como perda). Sem arquivo, a chave perdida é guardada à parte (`.unreadable-lost-<ms>`) e uma nova é criada; sem arquivo e com a chave já guardada, ela é regravada e só vira `Found` se a gravação em disco for confirmada (um `commit` que falhou deixa o valor só na memória). No `CipherProvider`, decifrar nunca cria chave e cifrar só cria quando o keystore garante que o alias não existe (`containsAlias`); uma falha passageira nunca troca a chave mestra.
- **Provedor do banco (`core:data`, `mobileMain`):** `UserDatabaseProvider` observa `AuthRepository.authState`: abre o arquivo ao entrar, troca ao mudar o usuário (publica `Opening` e fecha o anterior antes de abrir o novo), fecha ao sair sem apagar e não reabre quando a sessão repete o mesmo usuário. Abertura, fechamento e recuperação rodam sob um único `Mutex`. Só a troca de usuário (o `userId`, não cada emissão da sessão) reabre; um banco ilegível não é aberto de novo sozinho. Abrir e preservar não são cancelados no meio (o banco aberto sempre tem dono). Ao trocar, o banco anterior só fecha depois das chamadas `suspend` em curso (até 3 s); uma chamada que falha depois da troca vira `FinanceStorageUnavailableException`. A causa de `Unreadable` e `Failed` vai ao relatório de erros só como tipos de exceção (`AnalyticUserDatabaseFailureReporter`), sem caminho, `userId` nem mensagem.
- **Recuperação:** `FinanceStorage.recoverUnreadable()` só age em `Unreadable`: move o arquivo, `-wal`, `-shm` e `-journal` para `velor-<hash>.unreadable-<ms>.db` (o principal por último; falha se o destino existir) e, no Android, a chave para `.unreadable-<ms>`; depois abre um banco novo. Nunca é automática e nunca apaga.
- **IDs:** `IdGeneratorImpl` gera UUIDv7 (`kotlin.uuid`) e deriva os IDs de categoria padrão e de ocorrência mensal como UUID v5 (SHA-1, namespace fixo do Velor, nomes `category:<chave>` e `occurrence:<série>:<AAAA-MM>`), iguais em todas as plataformas.
- **Migrações:** nunca destrutivas. Não se usa `fallbackToDestructiveMigration`; cada mudança de esquema sobe `version`, exporta o novo JSON e traz a migração escrita (automática ou manual) com teste. Ler o arquivo de um usuário nunca o apaga.
- **Testes:** `core:data` testa o mapeamento, o provedor (com fakes), a regra da chave (`androidHostTest`) e os IDs; `FinanceDatabaseContract` (`src/mobileTest`) roda no simulador iOS (`:core:database:iosSimulatorArm64Test`) e em emulador Android (`:core:database:connectedAndroidDeviceTest`, com `ANDROID_SERIAL` se houver mais de um aparelho); o Android também confere que o arquivo e o `-wal` não têm texto claro. O contrato inclui a recuperação (arquivo movido com conteúdo e banco novo vazio).

---

## 22. Casco do app logado e Ajustes

- **Abas.** O casco (`feature:root`) conhece só os quatro lugares do protótipo (`RootTabSlot`: Início, Extrato, Análises, Contas; ícones e rótulos são dele). Cada feature registra a raiz da sua aba com um `RootFeatureNavGraph` (`tabs = listOf(RootTab(slot, navKey))`, bind só como `RootFeatureNavGraph`, `registerNavKeys()` com a chave). O lugar que nenhum grafo reivindica mostra um destino provisório ("Em breve"); reivindicar o lugar o substitui sem mexer no casco. Só raízes de aba entram na pilha do casco (`RootTabNavigator`): escolher uma aba a leva ao topo sem repetir, escolher qualquer aba, inclusive a inicial, a leva ao topo sem tirar as outras da pilha (o estado de cada aba visitada é guardado pelos decoradores do `NavDisplay`) e o back volta à aba anterior; os atalhos 1 a 4 escolhem a aba (`keyboardShortcuts` no casco). Telas cheias não ficam nessa pilha: vão na pilha principal, sem barra inferior.
- **Botão de lançar.** `RootFeatureNavGraph.launchNavKey` indica a tela aberta pelo botão central (registrada num `NavGraph` da pilha principal). Sem nenhum grafo que a declare, o botão não aparece (`AppScaffold` e a barra aceitam ação nula). Barra inferior no compacto, rail no médio e painel lateral no expandido; Ajustes fica no rodapé do rail e do painel e, no compacto, no cabeçalho do destino de Início (a feature de Início deve repetir esse atalho com `SettingsNavKey`).
- **Barra inferior e troca de aba.** Cada aba da `NavBar` tem uma pílula 64x32 atrás do ícone: selecionada, `primary` a 16% de opacidade, que cresce na largura a partir do centro com fade (200 ms) e sai só com fade; o toque faz o ripple recortado na pílula (a célula inteira continua clicável, com `interactionSource` compartilhado) e reduz o ícone a 0,92 com mola. Com `LocalReduceMotion` só a cor troca. O botão central fica centrado na altura do conjunto. `NavRail` e `NavItem` (painel lateral) já recortam o realce na forma do item. As abas são irmãs: o `NavDisplay` do casco usa fade through nas três transições (a que sai some em 90 ms, só depois a que entra aparece em 200 ms, sem deslize nem escurecimento; com `LocalReduceMotion`, troca imediata). Sem isso valia a transição padrão do iOS (desliza e escurece a que sai) e, como as telas das abas não tinham fundo, uma aparecia através da outra. `rememberOpaqueNavEntryDecorator` (`designsystem`) dá fundo `bg` opaco a cada entrada e é usado nos dois `NavDisplay` (casco e principal); o deslize do sistema na pilha principal continua. O estado de cada aba (filtro, rolagem) segue guardado pelos decoradores e o Voltar continua levando ao Início.
- **Estado do banco.** `RootViewModel` observa `FinanceStorage.state` (opcional: na web não há banco e o casco já nasce pronto). `Opening` e `NoUser` mostram carregamento; `Failed` mostra "tentar de novo"; `Unreadable` explica e só chama `recoverUnreadable()` depois de confirmação explícita (o texto diz que o arquivo antigo fica guardado e que o app começa vazio). Em ambos, "Sair da conta" continua disponível. A cada transição para `Ready` o `SeedDefaultCategoriesUseCase` roda com os nomes vindos de recursos (`root_category_*`), de forma idempotente, e o `CompleteMonthlyOccurrencesUseCase` completa as ocorrências mensais ao abrir e a cada virada de mês (o trabalho para quando o banco deixa de estar `Ready`).
- **Toast com Desfazer.** `ToastCenter` (singleton do `core:designsystem`) é a porta: qualquer ViewModel chama `show(message, kind, actionLabel, onAction)`. O estado (`ToastCenter.state`) e a execução da ação ficam no singleton, não na composição: `ToastProvider` (no `MainScreen`) só o entrega ao `ToastState` que todo `AppScaffold` usa por padrão (`LocalToastState`), acima da barra inferior. Um toast novo SUBSTITUI o anterior (não há fila), fecha por id e a ação roda uma única vez, no escopo do `ToastCenter` (sobrevive à recriação da activity e à saída da tela do emissor); erro na ação registra só o tipo e mostra um toast de falha. `MainViewModel` chama `bindSession(userId)` a cada mudança de usuário: limpa o toast, cancela ações em andamento e recusa as criadas para o usuário anterior.
- **Privacidade.** `AppPreferencesRepository.hideValues` (DataStore) alimenta o `PrivacyProvider` no `MainScreen`; `MainUiState.hideValues` começa `true` para nunca piscar valores antes da leitura; a splash só sai (e o tema só é desenhado) depois da primeira leitura do tema, e Ajustes só mostra o interruptor e o tema depois da primeira leitura das preferências. `MoneyText` mascara o texto e expõe "Valor oculto" ao leitor de tela. Quem montar `contentDescription` ou rótulos com valores (gráficos, linhas) deve respeitar `LocalPrivacy`. A feature de Início usa a mesma porta para o olho.
- **Tema.** `AppPreferencesRepository.theme` (Sistema, Claro, Escuro) entra em `GetAppThemeUseCase`, que o combina com o override das barras do sistema; sem override, as barras seguem o tema escolhido.
- **Ajustes (`feature:settings`, `SettingsNavKey`, pilha principal).** Modo privacidade, Aparência, Servidor de desenvolvimento (só quando `BffEndpointRepository.isOverrideAllowed`, abre o `DevServerNavKey`), Versão e Sair da conta com confirmação. As linhas de outras features entram por `SettingsEntryProvider` (bind com qualifier próprio, `getAll()` no `SettingsViewModel`, ordenadas por `order`): Ajustes não conhece as features, e uma feature que não está disponível (por exemplo, sem banco na web) devolve lista vazia, sem linha morta. Categorias e Exportar/Importar dados (a própria `feature:settings`, §27) já usam; Perfil (§28) entra pela linha de menor `order`. Não implementados por falta de base ou de sentido hoje: "Abrir com valores ocultos" (a privacidade já persiste), Moeda principal, Rever boas-vindas e Ver carregamento (demonstrações do protótipo). O protótipo não tem bloqueio por biometria nem notificações.
- **Voltar.** Na raiz de qualquer aba que não seja o Início, voltar leva ao Início; no Início, sai do app. Dentro de detalhe e formulário, voltar fecha a tela (formulário alterado pede confirmação de descarte; durante o salvamento voltar é consumido).
- **Contas (`feature:accounts`).** Fala só com portas do `core:domain` (`ObserveLedgerUseCase`, `SaveAccountUseCase`, `DeleteAccountUseCase`, `AdjustAccountBalanceUseCase`, `InstitutionRepository`). A porta de instituições é `InstitutionRepository.observeCatalog()`; hoje o `core:data` liga `UnavailableInstitutionRepository` em `CoreDataModule` (sem catálogo, o campo Instituição não aparece e o formulário funciona à mão): quando o catálogo do BFF existir, basta trocar essa ligação, sem mexer na feature. Mensagens (toast com Desfazer) saem por `Messenger<AccountMessage>` (`core:common`), implementado por `ToastCenterMessenger` (`designsystem`, sobre `ToastCenter`; a mensagem implementa `ToastMessage`); nos testes, `RecordingMessenger` (`core:testing`); fechar a tela é estado (`closed`), nunca evento. A data do saldo é informativa na v1 (não muda o cálculo) e não aceita data futura. A sigla é sugerida pelo nome (`suggestedSigla`, a mesma de categorias) enquanto a pessoa não a edita: ignora ligações (de, da, do, das, dos, e, of, the, and) e acentos (`Banco do Brasil` → BB) e, se a sugestão já é de outra conta ativa, troca a segunda letra pelas seguintes do nome (`Inter` com IN ocupada → IT); sigla repetida só avisa, não bloqueia. Editar conta existente não muda a sigla sozinho, e apagar a sigla por completo devolve a sugestão na próxima mudança do nome. Escolher instituição sugere a sigla dela quando a sigla não foi tocada.
- **Categorias (`feature:categories`).** Lista com abas Saídas/Entradas (sigla e nome; "Outros" por último) e formulário único para criar, editar e excluir. Fala só com portas e casos de uso do `core:domain`: `CategoryRepository`, `SaveCategoryUseCase` (sigla repetida em qualquer fluxo BLOQUEIA com `DuplicateSigla`; o fluxo só muda se a categoria não for protegida nem tiver lançamentos ou séries, senão `FlowLocked`), `DeleteCategoryUseCase` (protegidas e inexistentes devolvem `false`) e `GetCategoryUsageUseCase` (`FinancialTransactionRepository.countByCategory` e séries). Os lançamentos de uma categoria excluída passam a ser exibidos em "Outros" do mesmo fluxo por `resolveCategory` (nada é regravado); a confirmação conta os lançamentos afetados lendo o número quando abre, e o Desfazer chama `CategoryRepository.restore`. A sigla é sugerida pelo nome (`suggestedSigla`, que também recebe as siglas em uso, pois o conflito bloqueia o salvar) até a pessoa editá-la; apagá-la por completo devolve a sugestão na próxima mudança do nome. Divergência do protótipo: sem contagem e valor do mês por categoria nem ordenação por uso (dependem de análises, bloco 13); a lista ordena por nome. A linha em Ajustes só existe com banco (`FinanceStorageAvailability`), então não aparece na web.
- **Componentes compartilhados de formulário.** `FormScaffold` (`designsystem`: cabeçalho com Salvar, `BackInterceptor`, efeito de fechar e diálogo de descarte) com `FormStatus` (`core:ui`: `saving`, `saved`, `closed`, `discardConfirmVisible` e as transições de salvar, fechar e descartar, usadas por contas e categorias) e `NameSiglaFields` (nome e sigla de 2 letras com erros), `Field`/`FieldError` (rótulo e erro por semântica), `AmountEntry` com `AmountInput`/`AmountKey` do `core:domain` (primeiro dígito substitui o pré-preenchido, que fica mascarado com a privacidade ligada; toque longo em apagar limpa; sinal opcional e tecla "00"), `textLimit` (limite de texto por `InputTransformation`), `DiscardChangesDialog`, `DateDialog(maxDate)`, `Text(shrinkToFit)` e `MoneyText` (encolhe a fonte, nunca corta dígito; `formatBrl` usa espaço não separável) e folhas que rolam o corpo e mantêm os botões inteiros.
- **Ajustes dos componentes compartilhados (correções do bloco 5).** `FormScaffold` e `FormCloseGuard` têm `busy`: outra gravação em andamento também consome o voltar, e o ViewModel ignora `requestClose` nela (tela sem formulário usa `BackInterceptor(enabled = busy)`). `Field(showError = false)` quando o erro é desenhado em outro lugar. `rememberSyncedTextFieldState` não sobrescreve digitação mais nova com o eco do ViewModel. `AmountInput.press` ignora estouro de `FinanceLimits.MAX_AMOUNT_CENTS` e só descarta o sinal do valor pré-preenchido se o "±" não foi tocado (`signChosen`). `TextField` rola de novo a cada abertura do teclado, com folga `spacing.sm`. `Sigla` só pinta fundo branco com a imagem carregada e `AsyncImage` recusa imagem acima de 1 MB. `ToastMessage` tem `args`. `FinanceClock.observeToday()` renova na virada do dia e `recheckToday()` confere a data ao voltar ao primeiro plano; `ObserveLedgerUseCase` já combina com ele. `AccountDraft.creating` gera o id uma vez por formulário.
- **Teclado.** `Modifier.dismissKeyboardOnOutsideTouch()` (`designsystem`) tira o foco, e com isso fecha o teclado virtual, quando um toque termina sem que ninguém o consuma e sem arrasto, e quando o usuário rola na vertical (a rolagem só fecha ao soltar o dedo, para o layout não mudar sob o arrasto; rolagem programática, como a do `bringIntoView`, não conta). Nunca consome evento nem cria semântica e só age com `WindowInsets.ime > 0`, lido sob demanda, sem recompor. Fica na raiz (`NavDisplay` do `MainScreen`) e dentro do que abre em janela ou popup próprio (`BottomSheet`, `SideSheet`, `DateDialog`); o fundo escurecido da `BottomSheet` é do Material e continua fechando a folha direto, enquanto o do `SideSheet` primeiro fecha o teclado. A lógica de decisão é `TouchDismissTracker`. `TextField` e `PasswordTextField` escondem o teclado em `ImeAction.Done` e `Search` depois de rodar a ação do chamador. Campos numéricos (dia da série e número de parcelas do Lançar) não têm tecla de concluir no iPhone: fecham tocando fora ou rolando.
- **Testes.** `RootTabNavigatorTest`, `RootViewModelTest` (estado do banco, recuperação, semeadura, abas), `SettingsViewModelTest` (inclui as linhas de outras features), `AppPreferencesRepositoryImplTest` e `GetAppThemeUseCaseTest` (este roda em `:shared:iosSimulatorArm64Test`; `shared` não tem alvo host).

---

## 23. Lançar (`feature:transactions`)

- **Tela.** Tela cheia aberta pelo botão central do casco (`launchNavKey` devolve uma `TransactionEditNavKey` nova, com `entryId`, a cada toque: o casco lê a chave de novo ao tocar, então reabrir durante a saída nunca reaproveita o ViewModel já salvo). A mesma chave edita (`transactionId`), duplica (`duplicateOfId`) e recebe conta e tipo pré-selecionados (`accountId`, `kind`); o detalhe da conta usa esses dois últimos nos atalhos Lançar e Transferir (Transferir só com duas contas ativas). Ajuste de saldo não abre aqui (mensagem). Lançamento de série abre com `seriesScope` (`SeriesEditScope`: só este ou este e os próximos), vindo da folha do detalhe; sem escopo mostra a mesma mensagem; duplicar um lançamento de série abre um lançamento novo e simples (sem Repetir ligado). Sem conta ativa, a tela leva a criar uma conta. O texto está no fim desta seção; o extrato e o detalhe estão na seção 24.
- **Regras no domínio.** `TransactionEntryRules` (sinal pelo tipo, hoje/pago/pendente, conta padrão, contas selecionáveis), `SaveTransactionUseCase` (uma gravação; valida conta ativa, fluxo da categoria e pago em data futura; preserva `createdAt`, moeda, "fora dos cálculos" e "liquidar na fatura" na edição) e `UndoSaveTransactionUseCase` (criação: exclusão lógica; edição: regrava o anterior). `GetDefaultEntryAccountUseCase` escolhe a última conta usada enquanto ativa, senão a primeira por nome; a porta responde com `lastUsedAccountId(among)` (uma consulta com `LIMIT 1`, sem ajustes e sem ocorrências de série), sem ler o histórico. O lançamento novo grava a moeda da conta; `settledOnForEntry` dá a data do pagamento: pago na criação = data do lançamento, pendente marcado como pago = hoje, e a data de pagamento só acompanha a correção da data quando as duas eram iguais. A tela nunca monta `Ledger`.
- **Valores iniciais.** Data de hoje (`FinanceClock`), "já paguei" ligado para hoje ou passado e desligado para data futura (que não pode ser marcada como paga). Mudar a data nunca liga "já paguei" sozinho num lançamento existente; num novo, volta à última escolha da pessoa (`settledChoice`). Transferência: o destino só vem preenchido quando há exatamente duas contas ativas; senão fica vazio e obrigatório. O Aplicar de um texto que vira Transferência sem o destino escrito (`saquei 200`, `depositei 300`) deixa o destino vazio e obrigatório mesmo com duas contas ativas (o texto não disse para onde foi). A duplicação troca conta e destino não selecionáveis pelo padrão e mantém "fora dos cálculos". Trocar o tipo mantém valor, descrição, data e conta; cada fluxo guarda a sua categoria.
- **Categoria.** Toda categoria mostrada passa por `resolveCategory` (categoria excluída aparece como "Outros"; ao salvar o lançamento mantém o id original). "Nova categoria" abre `CategoryEditNavKey(newCategoryId = ...)` com o id gerado pelo Lançar; ao voltar, o ViewModel seleciona a categoria assim que ela existe no repositório. Não há mecanismo de devolução de resultado.
- **Editar série.** Mesmo formulário, sem tipo, sem Repetir e sem "já paguei" (pagar e despagar ficam no detalhe); no lugar da data vem "Dia do mês" (1 a 31; 29 a 31 avisa que meses curtos usam o último dia) e um aviso diz o alcance: só este, ou este e os próximos com as contagens (`SeriesEditReach`: "N pendentes mudam por inteiro" e "M pagos mudam só descrição e categoria", ou "M pagos ficam como estão" quando a mudança não toca descrição nem categoria; sem alteração mostra o alcance máximo). Lançamento pago aberto em "só esta" (`SeriesEditInfo.paidOnly`) deixa editar só descrição e categoria: valor, dia e conta aparecem como leitura com a razão ("não mudam em lançamento pago") e "mais opções" some. Repetição mensal muda valor, descrição, categoria, conta, "fora dos cálculos" e dia; parcela mostra o valor como leitura, com a razão (mantém valor e quantidade; para mudar, exclui a série e cria de novo). Em "esta e as próximas" o formulário abre com os dados da série (conta, descrição, categoria, "fora dos cálculos", valor e dia; só a parcela mostra o valor da própria parcela) e em "só esta" com os do lançamento; o aviso de qual escopo vale fica no topo, e um segundo aviso diz quando o lançamento aberto tem valores próprios que a série não tem (`SeriesEditInfo.differsFromSeries`: o formulário mostra os da série, e só o que a pessoa muda é gravado neste). Só vai para o domínio o que a pessoa alterou em relação ao formulário inicial (`EntryForm.toOccurrenceEdit`), então o valor, o dia ou a descrição própria de uma ocorrência nunca são sobrescritos por uma edição que não os tocou. Salvar sem ter mudado nada (`OccurrenceEdit.isEmpty`) fecha a tela sem gravar nem carimbar `updatedAt`. Em parcela, trocar para uma conta que liquida parcelas na fatura mostra quantas pendentes alcançadas passam à fatura (`installmentsMovingToStatement`). `EditSeriesOccurrenceUseCase` valida conta (arquivada só se o lançamento já a usava) e fluxo da categoria; o toast é "Lançamento salvo" (só este) ou "Lançamentos salvos", com Desfazer por `UndoSeriesChangeUseCase`.
- **Estado do formulário.** O ViewModel mantém o formulário (sobrevive à rotação e à recriação da tela, não à morte do processo: o app recomeça do Início, então não há rascunho em `SavedStateHandle`). `EntryFormFactory` monta o `EntryForm` (novo, edição, duplicação) e `EntryForm.toDraft` o converte para `TransactionDraft`; um campo novo (repetição, parcelas) entra no `EntryForm`, na fábrica e no `toDraft`, sem tocar nos demais. `rememberSyncedTextFieldState` deixa o valor do ViewModel prevalecer sobre o texto da tela.
- **Repetir (lançamento novo ou duplicado, nunca edição).** Não repete, Parcelar (só saída) e Todo mês (saída e entrada; transferência não repete). Parcelar: campo de 2 a 99 parcelas (só dígitos, até 3; fora da faixa mostra o erro e o Salvar não grava), "Valor total" ou "Valor da parcela" (total = valor x parcelas) e a prévia exata, vinda de `splitInstallments` e `dateInMonth` (100,00 em 3 = 33,34 + 33,33 + 33,33, com o total e a data da última; a partir de 5 parcelas a prévia agrupa os valores). Todo mês: "Repete todo dia N, até você encerrar." (sem fim; dia 29 a 31 avisa que meses curtos usam o último dia). "Já paguei" vale só para a primeira parcela ou ocorrência. Todo mês com início no passado avisa quantas vencidas serão criadas em "A resolver" (`overdueOnMonthlyCreation`) e o seletor de data não deixa passar de 60 meses atrás (`DateDialog(minDate)`; a tela também bloqueia o Salvar se a data já estava escolhida). Com valores ocultos, a prévia das parcelas de um lançamento duplicado também aparece mascarada. Compra em andamento não tem campo: a pessoa cadastra só as parcelas que faltam. Conta com "parcelas no dia 1": se a primeira parcela cai na fatura (`settlesInstallmentOn`), a tela diz "Parcela de <mês>: na fatura" e o interruptor fica ligado e travado. Os campos novos vivem no `EntryForm` (`repeat`, `installmentCount`, `installmentMode`), a gravação é `CreateSeriesUseCase` com `SeriesDraft` (`EntryForm.toSeriesDraft`); o id da série nasce com o formulário.
- **Mais opções.** "Fora dos cálculos" (`excludedFromTotals`: conta no saldo, não nas entradas e saídas do mês); a linha abre sozinha quando o lançamento já tem a marca. Não aparece em transferência.
- **Toast.** "Lançamento salvo" com Desfazer, sem valor na mensagem, pelo `ToastCenter` (`ToastCenterMessenger`). Parcelas ("Parcelas salvas") e repetição mensal ("Lançamento mensal salvo") têm Desfazer que apaga a série e tudo o que ela criou (`UndoCreateSeriesUseCase`).
- **Lançar por texto (só lançamento novo).** O campo de texto é o próprio campo Descrição (lançamento novo: nunca edição nem duplicação, nem série). Enquanto a pessoa digita, `InterpretQuickEntryUseCase` roda a cada tecla sobre o `QuickEntryContext` e, se entendeu algo, o `ParseCard` (`designsystem`: "Entendi", peças e "Aplicar") aparece abaixo do campo, sempre com o tipo (Saída, Entrada ou Transferência) entre as peças, também quando é o padrão, e lido pelo leitor de tela com os valores ocultos, com os avisos em texto simples; **só tocar em Aplicar escreve no formulário**, a tecla nunca muda nada (spec: a pessoa confere e aplica). O contexto vem de `GetQuickEntryContextUseCase`, coletado pelo ViewModel só a partir do primeiro texto não vazio (abrir o Lançar e não escrever nada não lê os lançamentos) e enquanto a tela existe. Aplicar usa o mesmo `EntryForm` e o mesmo Salvar (validações, parcelas, Desfazer): não há segundo caminho de gravação. A lógica do texto vive em `QuickEntryText` (contexto, interpretação, toques e Aplicar sobre o mesmo `MutableStateFlow` do estado, testável sem o ViewModel) e em `QuickEntryState` (`touched`, `seeded`, o formulário de antes do primeiro Aplicar e os campos que o texto escreveu). A mescla é a função pura `mergeQuickEntry(form, rascunho, estado)` em `QuickEntryMerge.kt`, que também monta as peças (o cartão mostra o que Aplicar vai escrever, não o texto digitado). **Cada Aplicar parte do formulário como estava antes do primeiro texto, mais o que a pessoa mudou à mão:** o que uma aplicação anterior escreveu (tipo, valor, parcelas, data, conta, destino, categoria) e a pessoa não tocou volta ao original antes de aplicar o texto novo, então o segundo texto não herda nada do primeiro. Campo mexido à mão (`touched`: valor, tipo, data, conta, destino, categoria, quantidade ou modo das parcelas; tocar em Parcelar sem mudar quantidade nem modo não conta) nunca é escrito; conta e tipo que vieram da navegação (`seeded`) só cedem ao que o texto escreveu (`WRITTEN`), nunca a histórico ou palavra-chave; origem `DEFAULT` (tipo saída e data de hoje) nunca escreve; a categoria só entra no fluxo do tipo resultante; a data usa a mesma regra de `setDate`. **Valor da parcela e parcelas são uma peça só:** com "3x de 300", ou aplica os dois ou nenhum (valor ou parcelas mexidos à mão, tipo que não é saída), com o aviso `InstallmentValueNotApplied` no cartão. Transferência vinda do texto com uma conta só limpa a outra ponta (a pessoa escolhe; Salvar mostra "Escolha a conta de origem" ou "Escolha a conta de destino"), sem mexer em conta que ela já tocou. No modo Transferência, uma conta só no texto entra pela marca do rascunho (`QuickEntryAccountRole`): "para X" vira o destino, "de X" a origem, sem marca nada é aplicado. Com o valor mexido à mão e maior que zero (apagar o dígito volta a ler o valor do texto), o texto é lido com `QuickEntryHints(amountKnown)`: nenhum número vira valor e todos ficam na descrição ("iPhone 15"); os números que já estavam na descrição aplicada (`appliedDescription`) também nunca viram valor ("2 pizzas" + "grandes"); o cartão só aparece se houver peça além da descrição ou aviso. A descrição do formulário vira a sobra (ou o nome da categoria); com ela igual ao texto já aplicado o cartão some. Limpar o texto some com o cartão e deixa o formulário como está. Com valores ocultos a peça do valor aparece como "••••" (e "Valor oculto" para o leitor de tela); o cartão não é região viva, então o leitor não o lê a cada tecla (as peças e os avisos formam um só item, o Aplicar é um botão à parte). O texto digitado fica fora de log, analytics e `toString` (`QuickEntryState`, `QuickEntryMerge`, `EntryForm` e as intenções têm `toString` fixo). O estado do texto, o rascunho e o campo têm `toString` fixo. Avisos: um texto por `QuickEntryWarning` (`when` exaustivo; os da mescla vêm em `QuickEntryMerge.warnings`), em português e inglês; o vocabulário interpretado é só português, então em inglês a interface (cartão, avisos, rótulos) é traduzida mas palavras como "ontem" e "inter" só valem em português (o exemplo do campo fica neutro em inglês).
- **Layout.** `FormCloseGuard` (`designsystem`) reúne fechar, `BackInterceptor` e diálogo de descarte e é usado pelo `FormScaffold` e pelo Lançar. Em altura menor que `Sizing.maxHeightList` (paisagem) o cabeçalho cabe numa linha e o Salvar rola com o conteúdo; com o teclado aberto nessa altura o cabeçalho também rola com o conteúdo (`rememberHeaderInScroll`, usado pelo Lançar e pelo `FormScaffold`). Com o teclado numérico aberto o botão fixo é "Continuar" (recolhe o teclado e mostra data, categoria e contas); "Salvar" só aparece com as linhas visíveis, e o erro de validação rola até o campo. Sem conta ativa, "Nova conta" abre `AccountEditNavKey(newAccountId = ...)` por cima do Lançar e, ao voltar, o formulário abre com a conta criada.

---

## 24. Extrato e detalhe do lançamento (`feature:transactions`)

- **Extrato.** Aba do casco (`TransactionsTabNavGraph`, bind `RootFeatureNavGraph` com `named("feature_transactions_tab")`, chave `LedgerTabNavKey`) e tela cheia `LedgerNavKey(month, day, filter)` na pilha principal, para a Início abrir em um mês, dia ou filtro (`month` é "yyyy-MM"; com `day` a lista começa naquele dia ou no mais próximo antes dele). As duas usam o mesmo `LedgerViewModel` e `LedgerScreen`; a pilha principal só acrescenta o botão voltar. Mês com navegação, "Saldo atual" (`Ledger.totalBalance`), "Resultado do mês" (só confirmados, `monthSummary`) com o "previsto" separado, filtros Tudo, A resolver, Entradas e Saídas, grupos por dia em ordem decrescente e o divisor "Hoje" (mesmo vazio, com "Nada lançado hoje.") com o saldo.
- **Regras no domínio.** `Statement.kt`: `StatementFilter`, `Ledger.statementDays(month, filter, search)` e `TransactionSearch`. "A resolver" é `Ledger.toResolve()` (pendentes até o fim do mês de hoje, com as vencidas de meses anteriores e sem as parcelas "na fatura"), então não depende do mês escolhido; Entradas e Saídas listam só `INCOME` e `EXPENSE` (transferência e ajuste aparecem em Tudo e A resolver). A busca olha descrição, nome da categoria mostrada (a "Outros" no lugar de uma excluída), nome das duas contas e valor (`1.234,56` e `1234,56`), sem acento nem caixa, em todos os meses e junto com o filtro; com busca a tela avisa "Em todos os meses". Nada é recalculado na tela: o ViewModel monta tudo em `flowOn(Dispatchers.Default)` a partir de `ObserveLedgerUseCase`, categorias e séries. O filtro por mês da porta não basta (saldo, "a resolver" e busca precisam de todos os lançamentos), então o extrato lê tudo uma vez (o `Ledger` compartilhado da seção 20) e o `LazyColumn` usa chaves estáveis (`day-<dia>`, `tx-<id>`).
- **Posição.** O estado carrega um `ScrollRequest(id, alvo)`; a tela guarda o último `id` atendido com `rememberSaveable`, então só a partida a frio (ViewModel novo) rola para hoje: voltar do detalhe, trocar de aba e girar a tela mantêm a posição. Mudar mês, filtro ou busca volta ao topo (os controles ficam à vista); tocar de novo na aba (`TabReselections`, evento genérico do casco entregue por `LocalTabReselections`, que qualquer aba pode ouvir) volta a hoje no mês atual, sem filtro nem busca. A pílula "Hoje ↑/↓" aparece quando o divisor sai da janela.
- **Linha de lançamento compartilhada.** `core:designsystem` `LedgerEntry` + `LedgerEntryFactory(ledger, categories, installmentCounts).create(transaction, perspectiveAccountId)` convertem um lançamento (status pago, pendente, vencido, na fatura; transferência neutra e sem sinal, ou com o efeito na conta da visão da conta; ajuste; parcela n/total; "fora dos cálculos"; categoria excluída como "Outros") e `LedgerEntryRow` desenha com `LedgerRow`. Extrato e detalhe da conta usam a mesma e a Início deve usá-la. O botão de pagar só aparece em pendente, vencido e sem data futura.
- **Marcar pago.** `PayEntryUseCase` (`core:domain`) é o caminho único das linhas do Extrato, do detalhe da conta e da Início: trava o toque repetido por lançamento, chama `SetTransactionSettledUseCase` e devolve `Paid(income, undo)`, `Unchanged`, `InProgress` ou `Failed`; cada tela só traduz o resultado no toast. `SetTransactionSettledUseCase` (pago = `settledOnForEntry`, pendente = limpa a data; recusa ajuste e data futura) e `UndoSaveTransactionUseCase` para o Desfazer; vale também para parcelas e repetições (a data de pagamento só muda nelas). Parcela paga à mão numa conta que liquida na fatura, marcada como pendente, sai da fatura (`markPending` põe `autoSettle` em falso): fica mesmo pendente e o toast "Marcado como pendente" é verdadeiro. Parcela que já está na fatura mostra "Tirar da fatura" (mesma regra; toast "Parcela fora da fatura" com Desfazer).
- **Detalhe.** `TransactionDetailNavKey(transactionId)`, tela cheia (divergência do protótipo, que usa uma folha: a pilha principal mostra só a tela do topo). Status, data, conta (de/para na transferência), categoria e repetição; marcar pago ou pendente (fecha a tela e o toast leva o Desfazer), Editar e Duplicar e Excluir (com Desfazer por `restore`) para lançamento simples; ajuste só exclui. Lançamento de série mostra a repetição, marcar pago, pendente e "Tirar da fatura", Duplicar (cria um lançamento simples) e, Editar e Excluir também quando o lançamento aberto é pago (Editar corrige descrição e categoria; Excluir oferece "Excluir a série inteira"; só some se a série não existe mais); em repetição mensal que ainda pode terminar, "Parar de repetir".
- **Folha de escolha da série.** `SeriesScopeSheet` (uma só, para Editar, Excluir e Parar de repetir): "Só esta" e "Esta e as próximas", com a contagem em plural do que será alterado ou excluído e das pagas do alcance. Em Editar, "Só esta" fica sempre habilitada (numa paga diz que só descrição e categoria mudam) e "Esta e as próximas" conta as pendentes (mudam por inteiro) e as pagas (mudam só descrição e categoria). Em Excluir, "Só esta" fica atenuada, com a razão, quando o lançamento já está pago ou na fatura, "Esta e as próximas" apaga só as pendentes (as pagas ficam como estão; desabilitada sem pendentes) e, por último e sem destaque (linha comum, sem cor de alerta), vem "Excluir a série inteira", também quando o lançamento aberto é pago: ela fecha a folha e abre o `ConfirmDialog` (botão "Excluir tudo", destrutivo) com o total que sai, quantos já estão pagos e o que acontece com o saldo: "O saldo muda (valor)" quando o saldo total muda (`balanceChangeIfDeletedCents`), "O saldo da conta muda (valor); o saldo total não muda" quando só mudam contas fora do total ou arquivadas (`balanceChangeOutsideTotalCents`) e "O saldo não muda" quando nada muda; o valor vira "valor oculto" quando os valores estão ocultos (assim o leitor de tela não lê o valor nem os pontos); só a confirmação grava (`DeleteSeriesOccurrenceUseCase` com `WHOLE_SERIES`), fecha o detalhe e o toast "Lançamentos excluídos" leva o Desfazer. Parar de repetir mostra uma única opção que diz que este e os anteriores ficam e quantos próximos pendentes saem. Excluir e Parar rodam no mesmo toque, fecham o detalhe e o toast leva o Desfazer (`UndoSeriesChangeUseCase`: série, `endDate`, valores e excluídas voltam como estavam); Editar abre o formulário com o escopo. Parcela na fatura de conta que liquida parcelas conta como paga: segue as mesmas regras das pagas.
- **Detalhe da conta.** Lista os lançamentos do mês da conta (`LedgerEntryFactory` com a visão da conta, `LazyColumn`) e o "No mês" (`Ledger.accountMonthSummary`); Lançar e Transferir agora levam `entryId` novo (`IdGenerator`).

---

## 25. Lançamento por texto: regras (`feature:transactions`)

- **Onde.** Pacote `app.velor.feature.transactions.domain.quickentry`, sem dependência de banco (a tela e o registro no Koin estão na seção 23). `InterpretQuickEntryUseCase(texto, contexto)` é puro (não salva, não lê relógio, nunca lança, lê só os 1.000 primeiros caracteres) e devolve `QuickEntryDraft?` (nulo = nada entendido). `GetQuickEntryContextUseCase` monta o `QuickEntryContext` por `Flow` (contas, categorias, lançamentos e hoje) e `buildQuickEntryContext` faz o trabalho pesado uma vez: contas ativas e categorias tokenizadas e o histórico (descrição e cada palavra → categoria e conta do lançamento mais recente, por fluxo). Interpretar a cada tecla só consulta esses índices.
- **Ordem fixa.** Cada reconhecedor consome o trecho que entendeu (e até duas preposições soltas antes dele): parcelas → data → valor → contas e transferência → tipo → descrição (a sobra, na grafia original, sem preposições e pontuação nas pontas, 1ª letra maiúscula, até 120 caracteres) → categoria (não consome texto). Sem valor maior que zero, ou só o valor sem mais nada, nada é entendido.
- **Princípio.** Em dinheiro, tipo e parcelas, na dúvida, aviso ou campo vazio; nunca palpite calado. A regra geral é corrigida, não a frase; o vocabulário continua só como dados.
- **Valor.** `160`, `160,30`, `160.30`, `1.200`, `1.200,50`, `R$160`, `R$ 160`, `160 reais`, `50 centavos`. Ponto com três dígitos depois é milhar; vírgula com três dígitos (`1,500`), `1.2.3` e acima do limite não são valor. Vários números: vence o marcado (R$, reais, centavos); sem marcado, o maior; sempre com o aviso `AmbiguousAmount` e os outros ficam na descrição. Número colado a letras (`mp3`, `99pay`) não é valor. `mil`, `k` e `pau` multiplicam o número anterior (`2 mil`, `1,5k`, `1 pau`, `2 mil reais`, `30mil`); `N mil e M` (`2 mil e 500`) e `N pau e meio` somam a parte seguinte; `pila` e `conto` valem reais. `k` e `pau` nunca vencem calados: com outro número sem marca no texto (`monitor 4k por 1800`) os dois disputam, vence o maior e vem `AmbiguousAmount`; `pau` e `paus` só são mil com número até 9 (`2 paus`, `1 pau e meio`), de 10 para cima valem reais, com o mesmo aviso (`50 paus` = R$ 50,00). `milhão` ou outra combinação não dá valor e vem o aviso `UnsupportedAmount` (os números ligados saem da disputa); depois dele só um número marcado (R$, reais, centavos, mil) vira valor, nunca um número solto como o `12` de `apto 12`. Sem valor, o cartão aparece só com o aviso (`QuickEntryDraft.applicable = false`) e sem "Aplicar". Com `QuickEntryHints.amountKnown` nenhum número é valor; `ignoredNumbers` nunca são.
- **Parcelas.** `3x`, `3 x`, `3 vezes`, `3 parcelas`, também com o número por extenso de 2 a 99 (`duas vezes de 600`, `vinte e quatro vezes`), antes de `vezes`, `parcelas`, `prestações` ou `pagamentos`,, e `dividido em 5` / `parcelado em 8 vezes` (verbo de parcelar antes do número; sem `x`, `vezes` ou `parcelas` depois do número, só vale com `em` ou `por` entre o verbo e o número, então `dividi 50 com joão` e `jantar dividido 80` são valor, sem parcelas); de 2 a 99. `N x valor` sem "de" nem "cada" (`celular 3x 900`, `sofá 10 x 189,90`) = total (`TOTAL`), com o aviso `InstallmentValueUnclear` (não dá para saber se o valor é o total ou de cada parcela); `4,40 x2` fica na descrição com `InstallmentsUnclear`; `3x de 300` = cada parcela (`PER_INSTALLMENT`), também com palavras antes do "de" (`3x fixas de 100`, `3 parcelas iguais de 100`) e com "cada" ou "por mês" depois do valor (`10x 150 cada`, `12x 200 por mês`). `Nx` no começo seguido de palavra que não é valor (`2x coxinha 12`) e `vezes` seguida de no/na/ao/em/por (`fui 2 vezes no mercado 50`) são quantidade: ficam na descrição, sem parcelar, com o aviso `InstallmentsUnclear`; palavra desconhecida antes de `vezes` com um valor no texto (`várias vezes de 600`) também vem com `InstallmentsUnclear`. Só saída: em entrada ou transferência, ou quando `splitInstallments` recusa, o texto é lido de novo sem parcelas e vem o aviso.
- **Data.** `hoje`, `ontem`, `anteontem`, `amanhã`, `depois de amanhã`, `dia 10` (mês de hoje), `dia 10 de janeiro` e `10 de janeiro` (com ano opcional), `10/12` (sem ano, a data mais próxima de hoje: em 5 de janeiro, `28/12` é o de dezembro passado), `10/12/2026` e `10/12/26`, dia da semana (o mais recente, hoje incluso: sexta dita numa sexta é hoje; `sexta que vem` e `próxima sexta` vão para a próxima, `sexta passada` para a anterior). `n/m` depois de "parcela" e dia da semana seguido de "parcela", "via" ou "vez" (`segunda parcela`) não são data. `que vem`, `próximo` ou `passado` que a regra não entende (`mês que vem`, `semana passada`) tiram a data e vêm com o aviso `UnrecognizedDate`. Data inválida ou duas datas diferentes ficam na descrição, com aviso. Sem data: hoje (`DEFAULT`). Hoje ou passado = pago; futuro = pendente.
- **Conta.** Nome completo (várias palavras) ou sigla, palavra inteira, sem acento; o trecho mais longo vence. Sigla igual a palavra comum do vocabulário é ignorada. Conta de uma palavra seguida de "de/do/da" e outra palavra que não é conta fica na descrição (`caixa de som`, `inter do mercado`). Uma conta só no texto leva a marca de origem ou destino no rascunho (`QuickEntryAccountRole`). Duas contas num lançamento comum, ou nomes repetidos, deixam a conta vazia com aviso. Sem conta no texto, vale a do histórico da descrição (se ativa); senão a tela mantém a dela. Transferência com as duas contas escritas ("transferi" ou "de X para Y"); "do/da" marca a origem e "para/pra/pro" o destino; sem marca nenhuma, o sentido fica vazio. Verbos e nomes de saque (`saquei`, `saque`, `resgatei`, `resgate`, `retirei`, `retirada`...) e de depósito (`depositei`, `depósito`, `guardei`, `aportei`, `aporte`...) com uma conta ou nenhuma viram Transferência (os nomes `depósito`, `retirada`, `aporte` e `resgate` só com uma conta escrita: sem conta o tipo continua o padrão, com `AmbiguousType`, como em `depósito do aluguel 1500`) com a conta no lado do verbo (saque: origem; depósito: destino) e a outra vazia, com o aviso `TransferNeedsTwoAccounts`; com duas contas valem as marcas. Verbos de gasto comuns (`passei`, `tirei`, `botei`, `mandei`...) só viram transferência com duas contas escritas; com uma só vem `AmbiguousType`.
- **Tipo e categoria.** Entrada por `recebi`, `receber`, `recebido`, `recebida`, `vendi`, `ganhei`, `me` + verbo de receber (`me pagou`, `me devolveram`...), `entrada` (só quando não vem seguida de de/do/da/no/na: `entrada do cinema` é saída) ou categoria de entrada (`cashback`, `décimo terceiro`, `13o`, reembolso, estorno, ressarcimento, restituição, bonificação, bônus, comissão, mesada...); `me ressarciu` também; `paguei`, `gastei` e `comprei` fixam saída (com palavra de entrada junto vem `AmbiguousType`); padrão saída. `adiantamento` sozinho, verbo de enviar ou pagar na 3ª pessoa sem "me" (`mãe mandou`) e sobra feita só de palavras genéricas (`pix 70`) vêm com `AmbiguousType`. `não`, `nem`, `nunca` ou `jamais` até duas palavras antes de um verbo de gasto, entrada ou movimentação, e `deixei de` ou `cancelei` em qualquer lugar: nada é entendido. `é` (igual a `e` sem acento) só anula na palavra logo depois da negação (`isso não é gasto 50`), e `deu` e `deram` só depois de `me` (`não me deu 50`); `ração não transgênica e areia 80` e `não deu tempo de cozinhar, ifood 45` são lidos. Histórico parecido nunca decide o tipo, nem para esconder a palavra-chave de entrada: o tipo sai só de categoria escrita, histórico idêntico ou palavra-chave; o parecido só escolhe categoria e conta depois do tipo. `juros` não é palavra de entrada; `pix`, `conta`, `compra` e verbos de gasto não contam na semelhança com o histórico. Categoria: nome escrito > histórico idêntico > histórico parecido (palavra inteira) > palavra-chave (palavra inteira, resolvida pelo `systemKey` da categoria padrão, então sobrevive a renomear). Dois candidatos diferentes no mesmo nível deixam a categoria vazia, com aviso. Cada campo traz a origem (`WRITTEN`, `HISTORY`, `KEYWORD`, `DEFAULT`) e os trechos do texto.
- **Vocabulário.** `PortugueseQuickEntryVocabulary.kt` (dados puros: preposições, palavras comuns, datas, valor, parcelas, tipo e palavras-chave por categoria padrão). É onde se acrescenta uma palavra; as regras não mudam. Sem cadastro de palavras pelo usuário na v1 (o histórico aprende com as correções) e só português: outro idioma é outro `QuickEntryVocabulary`.

---

## 26. Início (`feature:home`)

- **Aba.** `HomeTabNavGraph` (bind `RootFeatureNavGraph` com `named("feature_home_tab")`, chave `HomeNavKey` do `core:router`) reivindica o lugar `HOME` do casco só quando há banco (`FinanceStorageAvailability`); na web o espaço reservado continua, com o atalho de Ajustes. Fala só com portas e casos de uso do `core:domain`: `ObserveLedgerUseCase` (o `Ledger` compartilhado: um coletor a mais quase não custa e o erro de leitura chega a cada coletor, como em Contas e Extrato), `CategoryRepository`, `TransactionSeriesRepository`, `InstitutionRepository`, `AppPreferencesRepository` e `PayEntryUseCase`. Não depende de outra feature: abre `LedgerNavKey`, `TransactionDetailNavKey`, `TransactionEditNavKey`, `AccountDetailNavKey`, `AccountEditNavKey` e `SettingsNavKey` pelos NavKeys do router.
- **O que mostra.** Cabeçalho (`ContentContainer(header = ...)`, seção 19) com o mês (`fullMonthName`), o olho de ocultar valores e, só no compacto, o atalho de Ajustes (nas outras larguras ele fica no rail e no painel). `BalanceHero` com saldo (`Ledger.totalBalance`), Entrou e Saiu (`monthSummary`, só confirmados; "Maior gasto do mês" usa o mesmo recorte e o mesmo "Saiu", seção 29), livre por dia (`freePerDay`, com a sobra prevista e `daysLeftInMonth` no texto; negativo mostra zero e o aviso "as saídas previstas passam das entradas"; com valores ocultos o texto não leva valor) e a `MonthRuler`. "A resolver": os 3 primeiros de `Ledger.toResolve()` com "Ver todos (N)" abrindo o extrato filtrado, "vence hoje", "vencida · 05/12" ou "vence 20/12" no lugar da categoria (parâmetro `note` de `LedgerEntryRow`) e o botão de marcar pago; vazio: "Tudo em dia.". Contas ativas (conta fora do total leva a etiqueta "fora do total" e nunca entra no saldo) e "Últimos lançamentos" (5, `Ledger.latestTransactions`, sem ajustes e sem datas futuras) com "Ver todos".
- **Régua.** A altura de cada dia é `Ledger.dailySpendingShares()`, a mesma regra do resumo do login (`toLastAccess`): gasto confirmado, sem "fora dos cálculos" e sem conta fora do fluxo do mês; o ponto é um dia do mês atual com pendência (`Ledger.dueDays()`, o mesmo conjunto de `toResolve`). Tocar na régua abre `LedgerNavKey(day)`: o extrato já cai no dia mais próximo. Para o leitor de tela ela age como botão que abre hoje e o rótulo diz isso ("Régua do mês: abrir o extrato de hoje", com a quantidade de dias com pendência, sem valor). A régua e o "Saiu" usam a mesma regra interna (`Ledger.countsInTotals`).
- **Estados.** Carregando (esqueletos do hero e das linhas), erro com "Tentar de novo" (`retry` refaz a coleta), sem conta ativa (explicação e "Nova conta"), conta sem lançamentos (hero zerado, "Tudo em dia." e "Lançar" em "Últimos lançamentos"), mês vazio, virada do dia e do mês (o `Ledger` já renova com `FinanceClock.observeToday()`), valores longos (`MoneyText` encolhe) e negativos. Tocar de novo na aba rola para o topo (`LocalTabReselections`).
- **Marcar pago.** Igual ao extrato: `PayEntryUseCase` (a trava do toque repetido por lançamento é dele), toast "Marcado como pago/recebido" por `Messenger<HomeMessage>` com o Desfazer que vem no resultado (`Paid.undo`).
- **O olho.** Grava `AppPreferencesRepository.setHideValues` (a mesma preferência de Ajustes); o estado visual vem de `LocalPrivacy`.
- **Fora do Início (adiado no plano).** investimentos e lembretes (o "Maior gasto do mês" existe: seção 29). Divergências do protótipo de celular: as listas de contas e de últimos lançamentos vêm do protótipo da web e do pedido do bloco; a altura da régua usa só gasto confirmado (o protótipo soma os pendentes); Entrou e Saiu não levam "+" e "−".
- **Barra de status.** O topo escuro do login (cabeçalho `hero` no layout compacto) pede ícones claros também no tema claro: `LoginLayout` chama `DarkStatusBars`, que liga `SystemBarsThemeRepository.setStatusBarsTheme(Theme.DARK)` enquanto o layout está na composição, com contagem para a troca entre telas do login não soltar o ajuste. No Android só a barra de status segue esse ajuste (a de navegação segue o tema do app); no iOS ele não é tratado: o `overrideUserInterfaceStyle` do controlador segue só o tema do app, e `UIApplication.statusBarStyle` não tem efeito em app ligado ao SDK 27 (cabeçalho do UIKit); no simulador do iOS 27 o sistema já pinta os ícones claros sobre o topo escuro, no tema claro e no escuro. O Início tem o cabeçalho sobre o fundo da tela, sem topo escuro: não precisa do ajuste.

---

## 27. Exportar e importar dados (`core:domain` `finance.exchange` e telas em `feature:settings`)

Formato, regras e gravação, só no celular (a web não tem banco). As telas estão no fim desta seção.

- **Arquivo.** Um `.zip` (`velor-AAAA-MM-DD.zip`) com quatro CSV: `contas.csv`, `categorias.csv`, `lancamentos.csv` e `repeticoes.csv` (parcelas e repetição mensal). É um backup, não uma planilha para editar. Não é criptografado (`ExportedData.encrypted` é sempre `false`; a tela avisa e pede para não salvar o arquivo por cima de uma planilha). O zip sai sem compressão, com data fixa: os mesmos dados dão os mesmos bytes. Não leva usuário, e-mail nem identificador do aparelho.
- **CSV.** UTF-8 com BOM (o Excel em português só abre acentos assim), separador `;`, fim de linha CRLF, aspas duplas em todo campo com separador, aspas ou quebra de linha, primeira linha com os nomes das colunas. Cada linha tem a coluna `format` (hoje `1`); versão maior é recusada com `UnsupportedFormatVersion` e o número encontrado.
- **Colunas** (nomes estáveis, em inglês, iguais aos do banco):
  - `contas.csv`: `format;id;name;sigla;kind;currency;opening_balance_cents;opening_date;include_in_total;settle_installments_from;institution_ispb;archived_at;created_at;updated_at`
  - `categorias.csv`: `format;id;name;sigla;flow;system_key;created_at;updated_at`
  - `lancamentos.csv`: `format;id;type;amount_cents;date;settled_on;account_id;counter_account_id;category_id;currency;description;excluded_from_totals;series_id;installment_number;occurrence_month;auto_settle;created_at;updated_at;deleted_at`. Uma linha com `deleted_at` é um registro de exclusão: só `format`, `id`, `series_id`, `occurrence_month` e `deleted_at`, sem valor, descrição, conta nem categoria (ver "Exclusões").
  - `repeticoes.csv`: `format;id;kind;description;account_id;category_id;excluded_from_totals;amount_cents;currency;installments;start_date;end_date;day_of_month;created_at;updated_at`
- **Valores.** Dinheiro em centavos inteiros com sinal (`amount_cents`, `opening_balance_cents`): nada de ponto flutuante nem de vírgula decimal. Datas `AAAA-MM-DD` e mês `AAAA-MM`, só nesse formato (data com barra é `InvalidDate`: o Excel regrava `2026-03-05` como `3/5/2026`, e ler isso como dia/mês trocaria dia e mês sem avisar); instantes ISO em UTC com milissegundos (`2026-12-19T12:00:00.000Z`); booleanos `true`/`false`; tipos e fluxos pelo nome do enum. Campo vazio é nulo.
- **Fórmulas.** Todo texto livre (nome, sigla, descrição, ids, ISPB) que começa com `=`, `+`, `-`, `@`, tab ou CR sai com um `'` na frente, e o mesmo vale para quem já começa com `'` seguido de um desses (`'=x` sai `''=x`); a importação tira exatamente um `'` nesses casos e o texto volta idêntico. Colunas numéricas nunca levam o prefixo (`-1234` é número) e são lidas só como inteiros.
- **Texto.** Na exportação e na comparação, caractere de controle (tab, tabulação vertical, NUL...) vira espaço (nas descrições ficam `\n`, `\r` e `\t`) e metade de um par substituto (emoji cortado) sai, para o que o app guarda e o que o arquivo traz serem iguais ao reler; na leitura o mesmo tratamento vale para o texto do arquivo.
- **Exportar** (`ExportFinanceDataUseCase`): todas as linhas vivas, mais os registros de exclusão, num retrato único (uma transação de leitura, com o completador mensal e a edição de séries esperando por `TransactionSeriesRepository.exclusively`). Antes de entregar, o caso de uso relê o próprio zip contra um banco vazio e compara linha a linha com o que exportou: se algo não voltar igual (ou o zip passar de 16 MiB, cerca de 50 a 70 mil lançamentos), devolve `ExportResult.Failed` (arquivo, linha, coluna e motivo, sem texto) e nenhum arquivo sai; senão, `ExportResult.Ready(ExportedData)`.
- **Exclusões.** Uma ocorrência de repetição mensal excluída ("só esta", ou o mês inicial) sai como registro de exclusão, só com id, série, mês e `deleted_at`: o dado apagado não vai para um arquivo sem criptografia. Sem isso o completador a recriaria no aparelho novo. Na importação, o registro só entra, já excluído, se o id e o par (série, mês) não existirem no banco (nunca apaga linha viva), e fica fora das contagens de lançamentos (`ImportSummary.deletedOccurrences`, `ExportedData.deletedOccurrences`). Qualquer outra exclusão que o app precise lembrar usa este mesmo mecanismo.
- **Importar em dois passos.** `PrepareFinanceImportUseCase(bytes)` lê, valida e devolve `ImportPreview` (contagens por tipo: novos, atualizados, que voltam, ignorados por serem mais antigos, iguais; `systemCategoriesMapped`; `repeatedSiglas` (aviso: linhas gravadas cuja sigla repete a de outra linha viva); `deletedOccurrences`; `issues` com arquivo, linha, coluna e motivo; `ignoredEntries` e `ignoredColumns`) sem gravar; a prévia guarda de qual banco foi lida (`StorageOwner`, que nunca imprime o id do usuário). `ApplyFinanceImportUseCase(preview)` grava dentro de `exclusively`, numa única transação que confere, dentro da mesma posse do banco, que o banco aberto ainda é o da prévia (senão `ImportResult.Rejected` com `StorageChanged` e nada é lido nem gravado), refaz a leitura do banco e o plano (`changedSincePreview` avisa que a contagem mudou) e, depois, chama `CompleteMonthlyOccurrencesUseCase`. Qualquer erro, na prévia ou no recálculo, não grava nada (`ImportResult.Rejected`). Erros nunca levam texto do arquivo; a linha é o número da linha da planilha (cabeçalho = 1).
- **Regras de mesclagem** (por `id`). Importar nunca apaga o que não está no arquivo. Linha igual (todos os campos, menos `created_at` e `updated_at`, e com o texto já tratado como em "Texto") fica como está; com conteúdo diferente vale o `updated_at` mais recente (grava o conteúdo do arquivo com o `updated_at` dele; o `created_at` guardado é mantido) e o mais antigo é ignorado; mesmo `updated_at` com conteúdo diferente é erro (`SameTimestampDifferentContent`), porque não há como saber qual vale. Categoria do sistema guardada e nunca editada (`created_at` igual a `updated_at`, o caso da recém-semeada num aparelho novo) perde para a do arquivo, qualquer que seja a data. Registro excluído no app que está no arquivo volta (`restore`) com o conteúdo do arquivo e `updated_at` igual ao momento da importação; exceção, num ponto só (`endedBefore`): ocorrência pendente de repetição mensal que voltaria depois do `end_date` que vale após a importação não volta e conta como ignorada (encerrar a repetição é decisão mais recente que o backup); a mesma regra vale para a ocorrência que não existe no banco, quando a série que vale é a guardada (importar um backup antigo depois do mais novo não refaz as ocorrências posteriores ao fim). O `version` guardado nunca muda. Categoria padrão excluída no aparelho antigo reaparece no novo (o app a recria na abertura) e os lançamentos dela voltam para ela.
- **Categorias do sistema.** Têm id derivado da chave, então a mesma categoria padrão de outra instalação já é a mesma linha. Quando o arquivo traz `system_key` com id diferente do guardado para a mesma chave, o arquivo não cria outra: usa a guardada (voltando se estiver excluída) e as referências do arquivo são redirecionadas (`systemCategoriesMapped`). `system_key` desconhecida ou repetida no arquivo é erro; o fluxo não é comparado com o do padrão, porque o app deixa trocá-lo numa categoria padrão sem uso.
- **Coerência.** Cada linha passa pelo `validated()` do domínio (nome, sigla, moeda, sinal, categoria só em entrada e saída, destino só em transferência, vínculo de série, 2 a 99 parcelas, dia do mês) e por: valor até `FinanceLimits.MAX_AMOUNT_CENTS`; datas entre 1900 e 2100 (o seletor do app não tem mínimo); `created_at`/`updated_at`/`archived_at`/`deleted_at` a partir de 1900, e um instante no futuro vira "agora" (relógio adiantado de quem exportou nunca recusa o arquivo, nem o de quem importa); `kind`, `type` e `flow` conhecidos (nunca "outros" por palpite); "parcelas no dia 1" só em tipo que permite. Referências: conta, conta de destino e série têm de existir no arquivo ou no banco vivo; categoria sem linha é aceita (é o estado do app com categoria excluída: aparece em "Outros"), mas o fluxo da categoria conhecida tem de bater com o tipo e com o sinal da série; parcelas e ocorrências mensais não repetem o par (série, parcela) nem (série, mês), nem contra linhas excluídas; mudar o fluxo de uma categoria que lançamentos guardados usam é erro. Sigla repetida não é erro (o banco a tolera, e o resgate não pode ser mais duro que o app): vira o aviso `repeatedSiglas` na prévia. `MonthlyStartTooOld` é regra de criação e não vale na importação.
- **Arquivo de outro usuário.** O arquivo não identifica o dono, então não há como recusá-lo: é dado a mesclar. Os ids são UUID e aleatórios; só as categorias padrão repetem entre instalações (por desenho) e nada do banco do usuário aparece na prévia além de contagens.
- **Só backup, não planilha.** O arquivo abre numa planilha para leitura, mas editar ou salvar por cima não é um caminho que funcione: o Excel em português troca `2026-03` por `mar/26`, `00000000` (ISPB) por `0`, `10/12` por `10/dez` e `007` por `7`, e um arquivo regravado assim é recusado pela data (nenhum arquivo tem linha sem data). A leitura aceita, sem palpite: separador `;`, `,` ou tab (o que fizer a primeira linha ter todas as colunas; mais de um assim é `DelimiterAmbiguous`), BOM ou não, CRLF, LF ou CR, ordem qualquer das colunas, colunas a mais (ignoradas, contadas), nomes de coluna sem diferença de caixa, linhas em branco e `true/false`, `1/0`, `sim/não`, `verdadeiro/falso`. Falta de coluna, coluna repetida, linha com número de células diferente do cabeçalho, UTF-8 inválido (arquivo salvo como ANSI), aspas mal fechadas, instante sem fuso ou sem hora e número com separador de milhar ou decimal são erros claros. Os quatro arquivos são obrigatórios.
- **Segurança do zip.** O zip é dado não confiável: arquivo até 16 MiB, até 32 entradas, soma dos tamanhos declarados até 32 MiB e inflado nunca além do declarado (tamanho e CRC conferidos); linhas por arquivo até 100 mil (lançamentos) ou 5 mil; texto até 4 mil caracteres; criptografia, zip64 e vários discos são recusados. O leitor é Kotlin puro (`Inflate`, `Zip`): sem dependência nova, nada é gravado em disco e o nome da entrada nunca vira caminho (vale o último trecho do nome, sem diferenciar caixa; duas entradas para o mesmo arquivo são erro; as outras são ignoradas e contadas). Nenhum conteúdo vai a log, analytics ou `toString` (`FinanceSnapshot`, `ImportPreview`, `ExportedData` e afins só imprimem contagens).
- **Camadas.** `core:domain`: `FinanceDataRepository` (`readSnapshot()`, que traz o `StorageOwner`, e `importData(owner, decide)`, que devolve nulo sem ler nem gravar quando o banco aberto não é o do dono), modelos públicos (`ImportPreview`, `ImportIssue`, `ImportResult`, `ExportResult`, `ExportedData`) e as três funções acima; `core:database`: `readSnapshot` (transação de leitura) e `importInTransaction` (uma transação de escrita que lê, chama a decisão pura e grava, restaurando antes de regravar e marcando como excluída a linha que vem com `deletedAt`); `core:data`: `FinanceDataRepositoryImpl` (a identidade vem do usuário do banco aberto, lida dentro do `useOwned`) e o registro no Koin. A feature recebe os casos de uso pelo Koin e checa `FinanceStorageAvailability`. Testes: `ExchangeReviewTest` (cenários do review e "aparelho novo" em memória, com o completador real) e `RealDatabaseExchangeContract` em `core:data` (o mesmo cenário no banco real, Android e iOS; cenário compartilhado em `core:testing`, `ExchangeScenario`).
- **Lançamento com categoria de outro fluxo.** Quando a categoria do arquivo existe (no arquivo ou no banco, já com a regra de mesclagem aplicada) com o fluxo oposto ao do lançamento, o lançamento entra sem categoria (aparece em "Outros") e a prévia conta o aviso (`ImportSummary.uncategorizedTransactions`), em vez de recusar tudo. A troca vem antes da comparação com o banco, então reimportar o mesmo arquivo continua igual. Repetição (série) com categoria de outro fluxo não recusa o arquivo: a série exige categoria, então vai para a categoria padrão "Outros" do fluxo dela (antes da comparação com o banco) e a prévia conta o aviso (`ImportSummary.movedSeries`). `CategoryFlowMismatch` só sobra se essa categoria não existir. Corrigir o fluxo da categoria depois e importar o mesmo arquivo liga a categoria de volta ao lançamento sem categoria: com o mesmo `updated_at`, a única diferença ser o guardado estar sem categoria (e o arquivo ter uma) conta como atualizado, não como `SameTimestampDifferentContent`.
- **Telas (`feature:settings`).** Duas linhas em Ajustes, entregues pelo próprio módulo como `SettingsEntryProvider` (`settings_entries_data_exchange`, só com banco, então a web não as mostra) e duas telas cheias (`ExportDataNavKey`, `ImportDataNavKey`, no `core:router`). Falam só com `ExportFinanceDataUseCase`, `PrepareFinanceImportUseCase`, `ApplyFinanceImportUseCase` e `FinanceStorage`.
  - **Exportar** (`ExportViewModel`): aviso de que o arquivo não é criptografado e é backup, não planilha; gerar; contagens; "Salvar em..." (seletor do sistema) ou "Compartilhar". `ExportResult.Failed` lista arquivo, linha e motivo e não entrega arquivo. O arquivo vive só na memória do ViewModel; o pedido de salvar/compartilhar é estado (`DeliveryRequest`), executado pela tela por `FileExchange`, e um segundo pedido enquanto um está aberto é ignorado.
  - **Importar** (`ImportViewModel`): escolher arquivo, prévia por tipo (novos, atualizados, voltam, ignorados por serem mais antigos, iguais) e avisos (siglas repetidas, lançamentos sem categoria, categorias padrão ligadas, exclusões registradas, arquivos e colunas a mais), confirmação (antes, a tela avisa que o excluído que está no arquivo volta, que a importação não se desfaz e que o arquivo de outra pessoa mistura os dados; um backup antigo não desfaz alteração mais nova, e o estado "nada novo" mostra as contagens quando o arquivo só tem versões mais antigas), progresso e resultado; os botões de ação ficam fixos no rodapé, fora da rolagem. Estados próprios: nada novo, erros (arquivo, linha, motivo e total; até 100 listados), arquivo inválido (erro do zip em si), arquivo grande demais (acima de `FinanceExchange.MAX_ARCHIVE_BYTES`, barrado antes de ler tudo), arquivo ilegível, banco trocado (`StorageChanged`), banco indisponível e falha de gravação (a prévia fica e dá para tentar de novo). Cancelar o seletor não muda nada, nem a prévia que já estava na tela. Confirmar usa `compareAndSet` (toque duplo grava uma vez), voltar é consumido durante a gravação e a gravação roda em `NonCancellable`: sair da tela não a interrompe no meio (a transação é atômica) e o resultado é descartado.
  - **Troca de usuário.** Os dois ViewModels observam `FinanceStorage.generation`; qualquer mudança descarta arquivo, prévia e bytes (menos durante a gravação, que a posse do banco em `importData` já recusa com `StorageChanged`). Nada do arquivo vai a estado salvo, log ou analytics: o estado só guarda a prévia em memória, e os erros do domínio não carregam texto do arquivo.
  - **Porta de arquivos (`core:ui`, `app.velor.core.ui.file.FileExchange`, `rememberFileExchange()`).** Genérica (o perfil pode usar depois): `pick(mimeTypes, maxBytes)` devolve `Picked`, `TooLarge`, `Cancelled` ou `Unreadable`; `save` e `share` devolvem `HandOffResult` (`Incomplete`: a gravação começou e falhou, então o arquivo escolhido pode estar vazio ou cortado; a tela avisa para apagá-lo). O app nunca apaga um arquivo escolhido pela pessoa: um resultado do seletor sem pedido pendente é ignorado, e a falha ao gravar não remove o documento. Aparelho sem seletor de documentos (`ActivityNotFoundException`) vira `Unreadable` ou `Failed`, sem derrubar o app. Android: Activity Result (`OpenDocument`, `ACTION_CREATE_DOCUMENT`) com content URI, sem permissão de armazenamento; o tamanho vem de `OpenableColumns.SIZE` e a leitura para no limite; compartilhar grava uma cópia em `cache/velor-share` e entrega por `FileProvider` (`<applicationId>.velor.files`, declarado no manifesto do `androidApp`). iOS: `UIDocumentPickerViewController` para abrir (com acesso security-scoped), para salvar (exportar com cópia) e `UIActivityViewController` para compartilhar, com âncora no iPad (`popoverPresentationController`; sem âncora, o rodapé da tela); a cópia temporária em `tmp/velor-exports` sai ao fim do uso. A tela de exportar apaga qualquer cópia ao abrir e ao sair (a cópia do Android precisa durar enquanto o app de destino a lê, por isso não é apagada logo após o `chooser`). Web: implementação "não suportada" (a entrada nem aparece). Comparada com uma biblioteca de seletor de arquivos: o custo próprio é pequeno (cerca de 200 linhas por plataforma) e evita dependência nova.
  - **Bloqueio do app.** O app não tem bloqueio por biometria (`BiometricAuthenticator` existe em `core:security`, mas nada o chama), então não há nada a fazer ao voltar do seletor. Se o bloqueio vier, a volta do seletor e da folha de compartilhar precisa ser tratada como volta ao primeiro plano.
  - **Testes.** `ExportViewModelTest` e `ImportViewModelTest` usam os casos de uso reais com um repositório de dados em memória (`FakeFinanceData`) e o cenário `ExchangeScenario`; `ExchangeReviewTest` cobre a categoria de outro fluxo.

---

## 28. Perfil e conta (`feature:profile`)

Contrato 0.3.0 (`ApiRoutes.ME` com `PATCH`, `ME_EMAIL`, `ME_PASSWORD` e `ME_DELETION`; `DELETE /v1/me` saiu). Tudo passa pelo BFF; o app não tem o SDK do Firebase Auth.

- **Dados (`core:auth`, `core:domain`).** `AccountRepository` ganhou `updateDisplayName`, `changeEmail`, `changePassword` e `deleteAccount(currentPassword?)`; falham com `AuthError`. `X-Velor-Client` sai do `BffPlugin` em toda chamada. `DeleteAccountRequest(null)` serializa `{}` (conta só social).
- **Troca de senha.** `SessionManager.replaceSessionAfter` marca a troca em andamento, chama o servidor sem segurar o mutex (o plugin pede o token dentro da requisição) e aplica `idToken` e `refreshToken` novos na hora, em `NonCancellable`. Enquanto a troca roda, uma recusa ou um refresh recusado não derruba a sessão; depois dela, `invalidateRejected` compara o token recusado com o atual e ignora o antigo. A mesma regra vale para o login e qualquer outra chamada. `PASSWORD_CHANGED_SIGN_IN_REQUIRED` marca o aviso, limpa a sessão e lança `PasswordChangedSignInRequired`. `CURRENT_PASSWORD_INCORRECT` (403) e `PASSWORD_NOT_SET` (409) nunca derrubam a sessão. `SERVICE_UNAVAILABLE`, falha de rede e erro desconhecido na troca de senha e na exclusão são resultado incerto: o texto não afirma que a senha antiga vale nem que nada mudou no servidor.
- **Avisos do login (`AccountNoticeRepository`, `core:domain`; `AccountNoticeRepositoryImpl`, `core:auth`).** Guarda a troca de e-mail pendente (usuário e novo endereço) e o aviso "senha alterada" num `SecureStringStore` próprio (`core_auth_notices_store`: Keystore no Android, Keychain no iOS, memória na Web), protegido como a sessão. A tela de entrar mostra um texto neutro (a app não sabe se o link foi aberto). A troca pendente guarda a data e vale por 3 dias (hipótese: o link do Firebase tem validade parecida); entrar com sucesso limpa os avisos de senha e a troca pendente quando o e-mail entrado é o novo ou quando a sessão é de outro usuário. Cadastrar também limpa o aviso de senha. Troca de senha cuja própria chamada volta `InvalidSession` (token revogado) chama `invalidateRejected` com o token usado, depois de desmarcar a troca, e grava o aviso "sua senha pode ter sido alterada"; `SignInUseCase` e o trecho de `establish` do repositório rodam em `NonCancellable`. O texto de e-mail diz "se o endereço estiver disponível, enviamos um link": a resposta é 204 mesmo com o endereço em uso.
- **Exclusão (`DeleteUserAccountUseCase`, `AccountDataCleanup`, `core:auth`).** Roda inteira em `NonCancellable` (sair da tela não a interrompe). Antes do POST grava, no mesmo armazenamento protegido dos avisos, o marcador "exclusão pedida" (só o `userId` e o estágio: `InFlight`, `Uncertain`, `Confirmed`). Recusa certa do servidor (senha errada, limite, conta sem senha) remove o marcador e não apaga nada. Resposta incerta (rede, 503, erro desconhecido) deixa o marcador `Uncertain` e não apaga nada na hora. Só depois do 204: `AccountDataCleanup.eraseAll(userId)`, o ponto único de limpeza (o sinal futuro de "conta inexistente" do servidor deve chamar o mesmo ponto): marca `Confirmed`, chama `UserDataEraser.erase(userId)` (no mobile para o gravador do último acesso daquele usuário, apaga a chave no Android e depois o banco com `-wal`/`-shm`/`-journal` e as cópias `.unreadable-*`, e o resumo do último acesso), limpa os avisos do usuário e só então remove o marcador; depois `invalidateSession()` (nunca `signOut()`). Se a limpeza falhar no meio, o marcador fica `Confirmed` e `SessionApplicationRunner` a refaz na abertura seguinte (`resumePending`), antes da restauração da sessão e portanto antes de o login aparecer. Com o marcador `Uncertain`, uma recusa REAL da sessão (`SessionManager.refusedUsers`: renovação com `INVALID_REFRESH_TOKEN` ou 401, ou evento de sessão com o token recusado; nunca falta de rede nem 5xx) chama `onSessionRefused` e apaga sozinha os dados daquele usuário, sem pergunta. Prova de que a conta vive remove o marcador `Uncertain`: renovação de sessão, `GET /v1/me` ou login com sucesso, desde que a chamada tenha COMEÇADO depois do fim da tentativa (`confirmAlive`). Sem marcador, sessão recusada não apaga nada. Um marcador `InFlight` deixado por processo morto vira `Uncertain` na abertura. Um 401 com código que o contrato instalado não conhece vira `AuthError.InvalidSession` (renovação e `BffPlugin`): encerra a sessão, e só apaga dados se houver marcador. Falha de gravar o marcador não é detectável (o armazenamento nunca lança): nesse caso uma resposta incerta se comporta como antes, sem apagar.
- **Telas.** `ProfileNavKey` (`core:router`), aberta pela linha "Perfil" de Ajustes (`SettingsEntryProvider`, ordem 0). Nome, e-mail e provedores; o cartão "Aguardando confirmação" só mostra a troca pendente e permite ocultar o aviso (não há rota para reenviar sem senha). Folhas: nome; e-mail (novo endereço e senha atual); senha (atual e nova, com `PasswordTextField` e `passwordRequirements`); redefinir por e-mail; excluir (conta com senha pede a senha; conta só social confirma num diálogo; "Exportar dados antes" abre `ExportDataNavKey` e só existe com `FinanceStorageAvailability`). Linhas de e-mail e senha só em conta com provedor de senha. As senhas ficam em `TextFieldState` de `remember` (nunca no estado salvo, na UiState, no analytics ou em `toString`); os `Intent` com segredo têm `toString` fixo. Toque duplo: as folhas usam `AdaptiveSheet(dismissEnabled = !submitting)` (gesto, toque fora, Esc e Voltar não fecham durante o envio: `BottomSheet` veta `Hidden` em `confirmValueChange`) e o ViewModel trava com `submitting` e só aceita a ação da folha aberta, então um segundo toque depois do sucesso não gasta tentativa do limite de 5 por 15 minutos (que soma as três rotas; o `Retry-After` aparece em minutos). Foto fica fora da v1.
- **Testes.** `AccountRepositoryImplTest`, `TokenRaceTest` (plugin e `SessionManager` reais com `ktor-client-mock`: recusa do token antigo depois e durante a troca, `TOKEN_EXPIRED` com refresh recusado, recusa legítima, renovação normal) e `DeleteUserAccountUseCaseTest` em `core:auth`; `ProfileViewModelTest` em `feature:profile`.

---

## 29. Análises (`feature:insights`)

- **Módulo e rotas.** `feature:insights` (o plano chamava `feature:analytics`; o nome evita confusão com `core:analytic`). Plugins atuais, só portas do `core:domain` (`ObserveLedgerUseCase`, `CategoryRepository`, `TransactionSeriesRepository`) e NavKeys do `core:router`: `InsightsTabNavKey` (aba, `RootTabSlot.ANALYTICS`, só com banco), `InsightsNavKey` (a mesma tela na pilha principal, com voltar, aberta pelo "Maior gasto do mês" da Início) e `CategoryInsightNavKey(categoryId, start, end, accountIds, includePending)` (o período e os filtros da lista chegam ao detalhe, para o total aberto bater com a linha tocada). Registros Koin com `named()` próprios (`feature_insights_tab`, `feature_insights`).
- **Regras no domínio (`core:domain` `finance.rule.Insights.kt`, extensões de `Ledger`).** A "conta no mês" é uma regra só, `Ledger.countedEntries` (a mesma de `monthSummary`, Início e Extrato): só `EXPENSE`/`INCOME` que contam nos totais (`countsInTotals`: fora os "fora dos cálculos", transferência, ajuste e conta fora do total). O confirmado (`Ledger.isSettled`, inclui "na fatura") conta até o fim do mês quando o período chega a hoje, mesmo datado depois (parcela na fatura, pago adiantado); o pendente só até hoje e só com `includePending`. O padrão é só confirmados: "Saiu" e "Entrou" de Início, Extrato e Análises (e o "Maior gasto do mês") dão o mesmo número; "Com pendentes" é opção no filtro, com o chip visível. Gasto por categoria agrupa pela categoria resolvida (a excluída entra em "Outros"). Sem contas marcadas valem todas; um id de conta que não existe mais sai do filtro.
- **Períodos (`InsightsFilter.periods(today)`).** Este mês (do dia 1 até hoje), mês passado, últimos 3 meses (este mais os 2 anteriores, até hoje), este ano (1º de janeiro até hoje) e datas livres (limitadas a hoje). Os períodos abertos são comparados com os MESMOS DIAS do anterior (31/03 contra 28/02; 29/02 contra 28/02; os 3 meses antes com o último cortado no mesmo dia); no último dia do mês o mês anterior entra inteiro. Mês passado compara com o mês anterior inteiro e datas livres, com os mesmos dias imediatamente antes. A tela diz o que está sendo comparado ("De 01/12/26 a 18/12/26, contra 01/11/26 a 18/11/26.").
- **Variação.** `variationOf`: período anterior zerado é `New` ("novo"), nunca infinito; sem os dois, `None`; igual, `Flat`; senão `Change(percent)` com no mínimo 1%, no máximo 999% e, se ainda sobrou gasto, no máximo -99% (só zerar dá -100%). A variação, "O que mudou" e a maior alta e queda comparam só o que tem data até hoje, dos dois lados (o total mostrado pode ter confirmados com data futura). "O que mudou" aparece só com período anterior diferente de zero; o texto diz "maior queda" (gastar menos não prova economia) e o leitor de tela recebe "subiu 12% em relação a 01/11/26 a 18/11/26" (`deltaDescription` do `RankingBar`). Percentuais do ranking por maior resto (`roundedShares`): somam exatamente 100, e o detalhe usa o mesmo cálculo.
- **Detalhe da categoria (`categoryDetail(categoryId, range, ...)`).** Recebe o período da linha tocada (início e fim na chave): total, `%` de tudo o que saiu nesse período com os mesmos filtros (o mesmo percentual do ranking), os 6 meses até o mês em que o período termina (o aberto vai até hoje) e os lançamentos do período, do mais novo ao mais antigo. A média conta só meses fechados, do primeiro mês com qualquer lançamento no app (mês sem gasto depois disso vale zero); sem mês fechado ela não aparece. A tela mostra o período ("Saiu em dezembro" quando é o mês inteiro, "Saiu de 10/11/26 a 20/11/26" nos outros) e os filtros ativos (siglas das contas, "com pendentes"). O lápis abre `CategoryEditNavKey` (não aparece em "Outros", protegida).
- **Fluxo (`monthlyFlow`).** Entrou, saiu e sobrou (ou faltou) dos 3 últimos meses, pela mesma regra do mês (o atual bate com o "Entrou" e o "Saiu" da Início); respeita contas e pendentes, ignora o período (o botão de período some nessa aba).
- **"Não aparece todo mês".** Fora: o protótipo usa causas fixas e não há regra simples e verdadeira para dizer isso de um lançamento.
- **Maior gasto do mês (Início).** `Ledger.biggestSpending`: primeira linha do ranking com o filtro padrão (só confirmados, o mesmo recorte do "Saiu"); mostra nome, valor (só o nome com valores ocultos) e `%`. A aba e o atalho abrem as Análises no mesmo filtro padrão.
- **Componentes.** `RankingBar` e `SegmentedControl` do designsystem; novos e genéricos: `BarChart` (colunas agrupadas, sem número; recebe a descrição para leitor de tela) e `RemovableChip`, mais `ic_filter`. Valores ocultos: nenhuma frase leva valor (os textos têm ramo próprio) e a descrição dos gráficos diz "valores ocultos".
- **Estados.** Carregando (esqueletos), erro com "Tentar de novo", sem lançamentos, mês sem gastos, só entradas, fluxo sem movimento e categoria não encontrada.
- **Analytics.** Só `OpenScreen` por tela (`insights`, `category_insight`) e os erros do `AsyncTaskUtils`; nada leva valor, descrição ou nome.
