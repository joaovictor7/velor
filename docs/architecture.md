# Arquitetura

## 1. Visão geral

- **Alvos**: Android (`minSdk` 31, Android 12), iOS (`iosArm64` e `iosSimulatorArm64`, deployment target 17) e Web (`wasmJs`, navegador). Não há alvo desktop nem `js`.
- **Ambientes**: apenas `develop` e `production`. O `develop` usa o sufixo `.develop` no identificador, o nome "Velor Dev" e fica como padrão quando nada é informado.
- **Identificadores**: pacote base e bundle ID de produção do iOS são `app.velor`; o `applicationId` Android de produção é `app.velor.finance` (`app.velor` já está em uso na Play); o `develop` é `app.velor.develop` no Android e no iOS. Os namespaces seguem o caminho do módulo (`:core:data` vira `app.velor.core.data`).
- **Arquitetura**: módulos pequenos e desacoplados. Features não enxergam features; tudo é amarrado por interfaces e pela DI (Koin) no módulo `shared`.
- **Offline**: a Web é somente online (sem banco local: os dados financeiros são baixados ao abrir e ficam só na memória da aba); Android e iOS guardam preferências em DataStore. Na Web, o arquivo do DataStore (`localStorage`) precisa ficar abaixo de 4 KB: a partir de 4096 bytes o DataStore 1.3.0 o grava vazio (o Okio devolve `SegmentedByteString`, e o `base64()` antigo que o DataStore chama codifica um vetor vazio), o que apaga tema, privacidade e moeda. Por isso a cópia do catálogo de instituições não é guardada ali (`InstitutionRepositoryImpl` com `FinanceStorage.keepsDataOnDevice` falso): o catálogo vem do servidor a cada abertura. Nada que cresça com o uso deve ser gravado nesse arquivo na Web.


## 2. Stack

| Área | Tecnologia | Versão |
|---|---|---|
| Linguagem | Kotlin | 2.5.0 |
| Build | Android Gradle Plugin / Gradle / JDK | 9.5.3 / 9.9.4 / 25 |
| UI | Compose Multiplatform (+ Material3) | 1.13.0 |
| Ciclo de vida e ViewModel | JetBrains lifecycle | 2.11.0 |
| Navegação | Navigation3 (runtime AndroidX / UI JetBrains) | 1.2.2 / 1.2.0 |
| Back (navigationevent) | navigationevent-compose | 1.1.0 |
| DI | Koin | 4.2.2 |
| Rede | Ktor (engines OkHttp, Darwin e Js) | 3.6.3 |
| Imagens | Coil 3 | 3.7.0 |
| Persistência | DataStore Preferences + Okio | 1.3.0 / 3.18.2 |
| Login com Google (Android) | androidx.credentials (+ play-services-auth) / googleid | 1.6.0 / 1.2.1 |
| Firebase | GitLive (Analytics, Crashlytics) | 3.0.0 |
| Background | kmpworkmanager (Android e iOS) | 3.5.0 |
| Serialização | kotlinx.serialization | 1.13.0 |
| Tempo | kotlinx-datetime | 0.9.1 |
| Logs | Kermit | 2.2.1 |
| Testes | kotlin-test, coroutines-test, Turbine, Mokkery | 1.11.0 / 1.2.1 / 3.7.0 |
| Cobertura | Kover (com JaCoCo) | 0.9.11 |

As versões ficam em `gradle/libs.versions.toml`.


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
  accounts    Contas: lista com totais, detalhe da conta e formulário de conta
  categories  Categorias: lista por fluxo e formulário de criar, editar e excluir
  home        Início: saldo, resumo do mês, recentes e "A resolver"
  insights    Análises: total, variação, ranking por categoria, fluxo de 6 meses e detalhe da categoria
  login       fluxo de entrada: boas-vindas, login, cadastro em 3 passos, verificação de e-mail, indisponível e servidor (dev)
  profile     Perfil e conta: nome, e-mail, senha, redefinição e exclusão da conta
  root        casco do app logado: abas, botão de lançar e estado do banco
  settings    Ajustes: tema, moeda principal, privacidade, versão, servidor (dev), exportar e importar e sair da conta
  transactions Lançar, Extrato e detalhe do lançamento
```

| Módulo | Conteúdo |
|---|---|
| `core:common` | `ApplicationRunner`, `DispatcherProvider`, `NetworkProvider`, `FirebaseAvailability`, `Messenger` (aviso que sobrevive à tela), `ReportableMessage`, `velorJson`, extensions de data e texto, `formatCountdown` (m:ss), `topViewController` (iOS: a tela no topo da janela principal) |
| `core:domain` | `BuildConfigModel`/`BuildConfigProvider`, `Flavor` (DEVELOP, PRODUCTION), `BuildType`, `Theme`, `SystemBarsThemeRepository`, `AppPreferencesRepository`, `BffEndpointRepository` e `BffHealthRepository` (com `BffHealthResult`); domínio financeiro em `finance` (modelos, portas e regras puras, seção 20); `util` com `BffBaseUrl` e as validações de e-mail e nome (`isValidEmail`, `isValidDisplayName`, mesma regra do BFF) |
| `core:testing` | `BaseTest` (troca o dispatcher Main e silencia o Kermit), `RecordingMessenger` e os fakes financeiros (`FakeFinanceClock`, `FakeFinanceRepositories`, `FakeLedgerReadingRepository`, `FakePrincipalCurrencyRepository`, `ExchangeScenario`) |
| `core:network` | `HttpClientBuilder`, `expect createPlatformHttpClient`, `ApiSetting`, `ApiError`, utilitários de chamada, `BffClient` e `BffHealthRepositoryImpl` (seção 18). O log HTTP (`RouteLogging`) só liga fora de release e registra apenas método, caminho sem query e status; o corpo só das rotas da lista `LOGGED_BODY_PATHS` (hoje `/health`) |
| `core:auth` | `SessionManager` (implementa `AuthTokenProvider`), `AuthRepository`/`AccountRepository`, armazenamento seguro da sessão e do resumo do último acesso (`LastAccessSnapshotRepositoryImpl`), casos de uso de autenticação, `passwordRequirements` (requisitos da senha segundo a `PasswordPolicy`) e `ResolveStartDestinationUseCase` (seção 18) |
| `core:data` | `PreferenceDataSource`, `AppPreferencesRepositoryImpl` (tema e privacidade no DataStore), `BackgroundScheduler`, DataStore por plataforma, `NetworkProvider` por plataforma; `IdGenerator` e `FinanceClock`; no celular (`mobileMain`), as 4 portas financeiras, `FinanceStorage` e o provedor do banco do usuário (seção 21) |
| `core:database` | Room 3 em `mobileMain`: `VelorDatabase` (4 tabelas), DAOs, `openUserDatabase` (um arquivo por usuário) e escritas atômicas (seção 21); a web não tem banco (usa o armazenamento em memória de `core:data`) |
| `core:analytic` | `AnalyticSender`, `AnalyticsDataSource` (Firebase ou NoOp), `NonFatalReporter` (Crashlytics ou NoOp), eventos e `ScreenAnalytic` |
| `core:router` | `NavGraph`, `RootFeatureNavGraph` (abas e tela do botão de lançar), `SettingsEntryProvider`/`SettingsEntry` (linhas que uma feature acrescenta em Ajustes), `RootTabSlot`, `RootTab`, `RootNavKey`, `SettingsNavKey`, `rememberNavGraphBackStack` |
| `core:ui` | `BaseViewModel`, `UiState`, `UiEvent`, `Intent`, `IntentReceiver`, `AsyncTaskUtils`, `FormStatus` |
| `core:designsystem` | `VelorTheme`, tokens (`Spacing`, `Sizing`, `Radius`, `Stroke`, `Elevation`), componentes (incluindo `ToastCenter`/`ToastProvider`, `ConfirmDialog`, `ListRow` e `SwitchRow`), `NavGraph` dos diálogos e `LocalReduceMotion` (preferência de reduzir movimento lida por plataforma; animações decorativas de entrada ficam estáticas quando ativa) |
| `core:security` | `BiometricAuthenticator`, `rememberBiometricAuthenticator()`; `rememberGoogleCredentialRequester()` e `GoogleSignInSupport` (Credential Manager no Android, GoogleSignIn-iOS no iOS, Google Identity Services com o botão oficial na Web); `CipherProvider` só no Android, com um alias para a sessão e outro para a chave do banco; registra o `AppCheckTokenProvider` (Firebase App Check nas três plataformas; sem provedor configurado, NoOp; seção 10) |
| `feature:login` | `WelcomeNavKey`, `SignInNavKey`, `SignUpNameNavKey`, `SignUpPasswordNavKey`, `CheckEmailNavKey`, `ConsentNavKey`, `UnavailableNavKey` e `DevServerNavKey` (`isOverrideAllowed`); avisos por `Messenger<LoginMessage>`; `LoginLayout` (herói curto com VELOR, barra de 3 passos e título, que no compacto rola junto com o formulário, e `footer` para as ações finais; no largo, timeline e gráfico à esquerda e formulário à direita), `KeepSignedInRow` (só na Web), `LastAccessPreview` (até 5 lançamentos em qualquer largura) e `LastAccessViewModel` (último acesso via `LastAccessSnapshotRepository`, seção 20; sem resumo guardado mostra um exemplo fixo) |
| `feature:root` | `RootScreen`: `AppScaffold` com barra inferior, botão de lançar, destinos provisórios e estados do banco (seção 22) |
| `feature:accounts` | Aba Contas (`AccountsNavKey`), detalhe (`AccountDetailNavKey`) e formulário (`AccountEditNavKey`): lista com totais, saldo e previsto, ajuste de saldo no detalhe, arquivar e excluir com Desfazer na edição (seção 22) |
| `feature:categories` | Lista por fluxo (`CategoriesNavKey`) e formulário de criar, editar e excluir (`CategoryEditNavKey`), aberta por Ajustes (seção 22); tela Tags (`TagsNavKey`) e formulário de tag (`TagEditNavKey`) |
| `feature:home` | Aba Início (`HomeNavKey`, `HomeTabNavGraph`), só com banco (seção 26) |
| `feature:settings` | `SettingsScreen` (seção 22) |
| `feature:transactions` | Lançar (`TransactionEditNavKey`, seção 23), Extrato (`LedgerTabNavKey` e `LedgerNavKey`) e detalhe do lançamento (`TransactionDetailNavKey`), seções 24 e 25 |
| `feature:profile` | `ProfileScreen` e as folhas de nome, e-mail, senha, redefinição e exclusão (seção 28) |
| `feature:insights` | Aba Análises (`InsightsTabNavKey`), a mesma tela com voltar (`InsightsNavKey`), o detalhe da categoria (`CategoryInsightNavKey`) e o relatório da tag (`TagReportNavKey`), seção 29; o nome evita `feature:analytics`, que se confunde com `core:analytic` |
| `shared` | `App()`, `MainScreen`, `MainViewModel`, `GetAppThemeUseCase`, `sharedModules`, `platformModules`, `initKoin`, `initApp` |

Dependências entre módulos usam os accessors tipados (`projects.core.data`). Quando uma API pública de um módulo expõe tipos de outro, a dependência é `api`.


## 4. Source sets

```
commonMain ── mobileMain ── androidMain
           │            └── iosMain (iosArm64Main, iosSimulatorArm64Main)
           └── wasmJsMain
```

- **`commonMain`**: tudo que é independente de plataforma, incluindo UI Compose, ViewModels e contratos. Usa `expect`/`actual` quando precisa de algo do sistema (dispatcher de IO, DataStore, `NetworkProvider`, biometria, esquema de cor dinâmica).
- **`mobileMain`** (Android + iOS): criado pelo plugin `velor.kmp.library` em todo módulo. Hoje guarda o mapeamento do kmpworkmanager (`KmpBackgroundScheduler`), os DAOs do `core:database` e as implementações das portas financeiras do `core:data`. Dependências dele se declaram com `matching { it.name == "mobileMain" }.configureEach { dependencies { ... } }`.
- **`androidMain`**, **`iosMain`**, **`wasmJsMain`**: implementações por plataforma.
- **Testes**: `commonTest`, `mobileTest`, `androidHostTest`, `androidDeviceTest`, `iosTest` e `wasmJsTest`. Em `core:data` e `core:database`, `src/databaseTest` é um diretório comum a `androidDeviceTest` e `iosTest` (contratos do banco).

Na Web, `wasmJsMain` usa `js("...")` apenas com `@OptIn(ExperimentalWasmJsInterop::class)`.


## 5. Plugins de convenção (`build-logic`)

O `build-logic/convention` é um build incluído (`includeBuild`) que registra os plugins `velor.*`. Cada plugin é uma classe em `build-logic/convention/src/main/kotlin`, registrada em `build-logic/convention/build.gradle.kts` e exposta no catálogo (`libs.plugins.velor.*`).

| Plugin | Aplica |
|---|---|
| `velor.kmp.library` | Kotlin Multiplatform + Android KMP library + serialization; alvos Android, `iosArm64`, `iosSimulatorArm64` e `wasmJs { browser() }`; namespace derivado do caminho; `compileSdk` 37.1, `minSdk` 31; host test do Android; hierarquia com `mobileMain`; `coroutines-core` e `kotlinx-datetime` como `api` |
| `velor.kmp.compose` | Compose Multiplatform + compiler; runtime, foundation, ui, material3, previews, lifecycle e `components-resources` no `commonMain`; `Res` pública no pacote `<namespace>.resources` (só gerada se existir `src/commonMain/composeResources`) |
| `velor.kmp.test` | Mokkery, `velor.kover` e, no `commonTest`, `:core:testing` (que expõe kotlin-test, coroutines-test e Turbine) |
| `velor.kover` | Kover (JaCoCo) com relatório HTML em `kover/<módulo>`; filtros por `app.velor.*` (Provider, Utils, Extensions, ViewModel, UseCase, Repository, Impl) e pelo pacote `app.velor.core.domain.finance` |
| `velor.android.application` | `com.android.application` + compiler Compose; `namespace` e `applicationId` do `AppConfig`; flavors `develop`/`production` (dimensão `environment`); release com R8 e `shrinkResources`; signing; Firebase condicional |
| `velor.web.application` | Kotlin Multiplatform só com `wasmJs` executável (`webApp.js`, com hash no nome em produção, escrito no `index.html` da distribuição) + Compose |
| `velor.environment.config` | Aplicado em `core:domain` depois do `velor.kmp.library` (que traz o Kotlin Multiplatform; sem ele a configuração falha com mensagem clara); a task `generateEnvironmentConfig` gera `EnvironmentConfig` (hosts do BFF de develop e production) em `commonMain` e `WebBuildConfig` (a partir de `-Pvelor.env`) e `WebFirebaseConfig` (a partir de propriedades opcionais) em `wasmJsMain`, todos no pacote `app.velor.core.domain.config` |

Helpers em `build-logic`: `AppConfig` (versões de SDK, `CODE_VERSION`, `NAME_VERSION`, `APP_NAME`, `APPLICATION_ID`, JDK), `Flavor` (DEVELOP/PRODUCTION), `CompileSdk.kt` (`velorCompileSdk`, usada pelo app e pelas bibliotecas), `ComposeResources.kt` (`configureComposeResources`, usada pelo Compose e pela web), `GoogleServices.kt` (detecção do `google-services.json`), `Signing.kt` (assinatura), `Versioning.kt` (versão por `-P` ou ambiente), `BffEndpoint.kt` (hosts do BFF), `ProjectProperties.kt` (leitura de `-P`, `local.properties` e variáveis de ambiente), `ProjectExtensions.kt` e `EnvironmentConfigSources.kt` (task geradora). Os plugins do Kotlin serialization, google-services e Crashlytics vêm como dependências do `build-logic`; o `build.gradle.kts` da raiz só declara um `velor.*` para carregar o plugin uma vez.


## 6. Injeção de dependência (Koin)

- Cada módulo expõe **um** módulo Koin público: `coreAnalyticModule`, `coreAuthModule`, `coreDataModule`, `coreDesignSystemModule`, `coreNetworkModule`, `coreSecurityModule`, `featureAccountsModule`, `featureCategoriesModule`, `featureHomeModule`, `featureInsightsModule`, `featureLoginModule`, `featureProfileModule`, `featureRootModule`, `featureSettingsModule`, `featureTransactionsModule` e `sharedModule` (interno). `core:router`, `core:domain`, `core:common`, `core:ui` e `core:database` não têm módulo Koin.
- `coreDataModule` registra `IdGenerator` e `FinanceClock` em todas as plataformas; os casos de uso financeiros (entre eles `SeedDefaultCategoriesUseCase`) e a sincronização ficam no `coreDataFinanceModule` (`commonMain`); as portas financeiras e `FinanceStorage` sobre o banco ficam no `coreDataMobileModule` (`mobileMain`), incluído pelos módulos de plataforma de Android e iOS, que registram cada um o seu `UserDatabaseGateway`; na web o `coreDataPlatformModule` as registra sobre o armazenamento em memória. Os dois incluem o `coreDataFinanceModule`.
- Módulos com código por plataforma incluem um `internal expect val core<X>PlatformModule: Module`, com um `actual` por plataforma (ex.: `coreDataModule = module { includes(coreDataCommonModule, coreDataPlatformModule) }`). O módulo comum precisa ser declarado antes do `val` que o inclui.
- `shared` agrega tudo:

```kotlin
val sharedModules: List<Module> = listOf(
    sharedModule, coreAnalyticModule, coreAuthModule, coreDataModule, coreDesignSystemModule,
    coreNetworkModule, coreSecurityModule, featureAccountsModule, featureCategoriesModule,
    featureHomeModule, featureInsightsModule, featureLoginModule, featureProfileModule,
    featureRootModule, featureSettingsModule, featureTransactionsModule,
)
expect val platformModules: List<Module>
```

  `coreAnalyticModule` e `coreSecurityModule` resolvem a guarda do Firebase a partir de `coreDataModule` (que no iOS recebe do `coreSecurityModule` a `FirebasePreconfiguration`), e `coreNetworkModule` recebe o `AuthTokenProvider` do `coreAuthModule` e o `AppCheckTokenProvider` do `coreSecurityModule`; esses módulos sempre vão juntos.
- `platformModules`: Android é vazio (o `BuildConfigProvider` fica no `androidApp`, cujo `appModule` também inclui o `appCheckModule` do flavor); iOS traz `IosBuildConfigProvider`; Web traz `WebBuildConfigProvider`.
- **`NavGraph` nomeados**: cada módulo registra o seu grafo com qualifier (`factory<NavGraph>(named("feature_login"))`, `factory<NavGraph>(named("feature_settings"))`), então `getAll<NavGraph>()` devolve todos sem "override". A raiz de cada aba faz bind **somente** como `RootFeatureNavGraph` (`named("feature_x_tab")`); as telas cheias da mesma feature ficam num `NavGraph` próprio (`named("feature_x")`).
- **Ponto de entrada**:
  - `initKoin(modules, declaration)` (`shared`) faz `startKoin { declaration(); modules(modules) }` (por padrão, `sharedModules + platformModules`) e lança se o Koin já foi iniciado.
  - `initApp()` roda uma única vez (idempotente), define a severidade do Kermit (`Warn` em release, `Debug` caso contrário), executa todos os `ApplicationRunner` e reporta falhas ao Crashlytics/analytics. Deve ser chamado depois do Koin, na thread principal.
  - Android: `VelorApplication` chama `initKoin(appModules) { androidLogger (só debug); androidContext }` (a mesma lista que o `AppModulesVerifyTest` confere) e `initApp()`. iOS: `doInitKoin()` e `doInitApp()` no `AppDelegate`. Web: `initKoin { }` e `initApp()` em `main()`.
- **Verificação**: `ModulesRegistrationTest` (`shared/commonTest`, Android e iOS) monta o grafo sem override; `AppModulesVerifyTest` (`androidApp`) usa `verify()` do Koin; `IosModulesResolutionTest` e `WasmModulesResolutionTest` (`shared`) resolvem as definições principais em iOS e Web. O da Web também resolve as portas, os casos de uso financeiros e os `ViewModel` das telas financeiras.


## 7. Navegação (Navigation3)

- **`NavKey`** é um destino serializável (`@Serializable`), com argumentos como campos da própria chave. Chaves nunca levam `StringResource`: usam `String` ou enums do `core:router`.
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
- **Back**: `BackButton(onClick)` não conhece o sistema; as top bars recebem `onClickBack` e só mostram o botão quando ele existe. Onde o back é botão ou gesto do sistema (Android) ou o Voltar do navegador (Web), `systemBackStepsWithinScreens` (`core:router`) é verdadeiro: com a busca do Extrato aberta, o back a fecha; em outra aba, leva ao Início (sem tirar as abas da pilha, que guardam o estado); no Início, sai. Os dois handlers só ficam ativos com a sua tela no topo da pilha principal. No iOS o gesto de borda não age nas abas.
- **Gate de autenticação**: o `MainViewModel` (`shared`) resolve o destino inicial com `ResolveStartDestinationUseCase` e depois observa o `AuthState`, navegando sozinho e limpando a pilha (`REMOVE_ALL_SCREENS_STACK`): `SignedOut` → `WelcomeNavKey`, `SignedIn` com e-mail não verificado → `CheckEmailNavKey`, verificado com aceite pendente → `ConsentNavKey`, senão `RootNavKey` (a decisão é `AuthUser.startDestination`, a mesma do `ResolveStartDestinationUseCase`). As telas do login **não** navegam para esses destinos: cadastro, login, confirmação e saída só mudam o `AuthState`.
- **Morte do processo (Android)**: a pilha principal, as abas e o estado salvo das telas voltam. O `MainViewModel` guarda o id do usuário no `SavedStateHandle` e, se o mesmo usuário continua logado e o destino é o `RootNavKey`, emite `Resume` (a pilha restaurada fica); em qualquer outro caso limpa a pilha, o que descarta o que era do usuário anterior. Na Web, recarregar recomeça; no iOS o sistema não guarda esse estado.
- **Casco**: `feature:root` hospeda os `RootFeatureNavGraph` num `NavDisplay` próprio cuja pilha guarda só raízes de aba (seção 22). Telas cheias (Ajustes, servidor, lançar) ficam na pilha principal (`LocalMainNavBackStack`).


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

**Relatório de erros**: nenhum erro sai com a mensagem original. `sanitizedForReport()` (`core:analytic`) troca cada exceção, suas causas e os `suppressed` por uma `SanitizedException` com o nome do tipo e a pilha (Android copia a pilha; iOS leva os quadros na mensagem; web não envia pilha) e só mantém a mensagem de tipos que implementam `ReportableMessage` (`core:common`, texto fixo sem dado de resposta, usuário ou valores: `ApiError.Network`, `EndpointNotConfigured`, `Server` e a falha de armazenamento do banco). A regra é por tipo, não por nome de classe, então vale com o R8. Vale para o Crashlytics, para o parâmetro `message` do evento e para o log local do `AsyncTaskUtils`. Na origem, todo `Json` que lê resposta ou dado guardado é o `velorJson` (`core:common`), com `exceptionsWithDebugInfo = false`: uma falha de decodificação não leva trecho do JSON.

**Comportamento repetido nas telas (um lugar só)**:
- *Pagar e despagar pela lista:* `SettleEntryUseCase` (domínio) guarda a trava contra toque duplo; `settleWithMessage` (`core:designsystem`, `SettleEntryMessages.kt`) transforma o resultado em aviso com Desfazer e é o que Extrato, Início e conta usam, cada um com o seu `SettleMessages` (as mensagens apontam para os textos únicos `toast_marked_*` e `toast_action_failed` do design system). O detalhe do lançamento usa os mesmos textos.
- *Logos das instituições:* `InstitutionRepository.observeByIspb()` e `observeLogos()` (domínio) entregam o mapa pronto para o `combine` da tela: começa vazio (a tela nunca espera o catálogo) e uma falha do catálogo só deixa o mapa como está. Como entram no `combine`, "Tentar de novo" os religa em todas as telas. Edição de conta, que precisa do catálogo inteiro, continua com `observeCatalog()`.
- *Mês e data:* `DateLabels.kt` (`core:designsystem`) tem o único jeito de escrever o mês dentro da frase (`monthInSentence`: "em dezembro", "in December") e as datas numéricas por idioma (`dayMonthText`: "12/12" em português, "12 Dec" em inglês; `dayMonthYearText`, com ano). Os formatos ficam nos recursos (`date_*`), então um idioma novo não mexe nas telas. O CSV e o que a pessoa digita não passam por aí.
- *Moeda principal e as outras:* `CurrencyAmount` é só o do domínio (`finance.rule`); `splitByPrincipal` separa o total da moeda principal dos demais. A busca por valor ignora o símbolo de qualquer moeda de `SupportedCurrencies` (que guarda os códigos e os símbolos).
- *Falha da leitura contínua em formulário (Lançar e edição de conta):* a tela não troca para erro (perderia o que foi digitado): o aviso `ReadFailed` aparece uma vez e o formulário continua.


## 9. Recursos (Compose Resources)

- Cada módulo com UI guarda recursos em `src/commonMain/composeResources/{drawable,values,values-pt}` e publica `app.velor.<módulo>.resources.Res`.
- Uso: `stringResource(Res.string.nome)`, `painterResource(Res.drawable.nome)` (sem `id =`). Quando dois `Res` entram no mesmo arquivo, use alias: `import app.velor.core.ui.resources.Res as UiRes`.
- APIs públicas recebem `StringResource` e `DrawableResource` (não mais ids inteiros).
- **Strings**: sem escapes `\'` e `\"` (o plugin não desescapa) e sem `@string/`; só `\n`, `\t`, `\\` e `\uXXXX`. Textos em português ficam em `values-pt`.
- **Vetores**: sem `@android:color/...` nem `?attr/...`; use cor literal.
- Recursos exclusivos do Android (ícone do app, splash, `colors.xml`, `themes.xml`) ficam em `androidApp/src/main/res`; o `production` tem `src/production/res`.
- Módulos sem recursos (ex.: `core:router`) não geram `Res` (`generateResClass = never`).

## 15. Passo a passo: criar uma feature

1. **Módulo**: crie `feature/<nome>/build.gradle.kts` com `velor.kmp.library`, `velor.kmp.compose` e `velor.kmp.test`; inclua `include(":feature:<nome>")` no `settings.gradle.kts` e dependências em `core:*` por `projects.core.*`.
2. **NavKey**: crie um `@Serializable data object/class XNavKey : NavKey` (no módulo da feature, ou no `core:router` se outros módulos precisarem navegar até ela). Tela com trabalho em andamento que uma navegação externa não pode descartar (criar, editar, importar) usa `OngoingWorkNavKey` no lugar de `NavKey`.
3. **MVI**: `XUiState`, `XIntent`, `XIntentReceiver`, `XUiEvent` e `XViewModel : BaseViewModel(), UiState<...>, UiEvent<...>, XIntentReceiver`.
4. **Tela**: composable stateless em `presentation/ui/<nome>`; textos em `composeResources/values` e `values-pt`.
5. **NavGraph**: implemente `NavGraph` (ou `RootFeatureNavGraph` para registrar uma aba no casco) com `registerEntries()` e `registerNavKeys()`.
6. **Koin**: `val featureXModule = module { factory<NavGraph>(named("feature_x")) { NavGraphImpl() }; viewModel { XViewModel(...) } }` (use `factory<RootFeatureNavGraph>` para abas, sem bind em `NavGraph`).
7. **Plugue**: adicione `featureXModule` em `sharedModules` e `implementation(projects.feature.x)` em `shared/build.gradle.kts`.
8. **Analytics**: crie `XModuleAnalytic` e os `ScreenAnalytic` das telas.
9. **Plataforma**: se precisar de API do sistema, defina um contrato no `commonMain` e implemente por source set (`expect`/`actual` ou módulo Koin de plataforma).
