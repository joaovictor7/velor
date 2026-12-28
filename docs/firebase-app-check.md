# Firebase e App Check

## 10. Firebase condicional e NoOps

O app **funciona sem Firebase**: quando a plataforma não tem configuração, o Analytics vira uma implementação NoOp e o Crashlytics deixa de reportar.

| Plataforma | Como habilita | Sem configuração |
|---|---|---|
| Android | `google-services.json` na raiz do módulo ou em `androidApp/src/<flavor>/` (`develop`, `production`); o plugin google-services e o Crashlytics só são aplicados se o arquivo existir | NoOp; `FirebaseAvailability` consulta `Firebase.apps(context)` |
| iOS | `GoogleService-Info.plist` presente no bundle; o Firebase é configurado quando `FirebaseAvailability` é criada (na thread principal) | NoOp |
| Web | propriedades `velor.firebase.web.*` (abaixo); Analytics; Crashlytics é sempre NoOp | NoOp |

`FirebaseAvailability` (`core:common`) decide, em Koin, entre `FirebaseAnalyticsDataSource` e `NoOpAnalyticsDataSource`. Um flavor Android sem `google-services.json` de release desliga o upload de mapping do Crashlytics.

No Android, o manifesto do app remove as permissões de ID de publicidade e de atribuição (`AD_ID`, `ACCESS_ADSERVICES_*`) trazidas pelo Analytics e a `SCHEDULE_EXACT_ALARM` do kmpworkmanager (a sincronização só usa trabalho periódico do WorkManager; agendar com `TaskTrigger.Exact` seria recusado), e desliga a coleta do ID de publicidade (`google_analytics_adid_collection_enabled`).

**Propriedades do Firebase Web** (todas opcionais; **nunca** commite valores). Defina em `~/.gradle/gradle.properties`, em um `gradle.properties` local não versionado, via `-P` ou por variável de ambiente:

| Propriedade | Variável de ambiente | Obrigatória para habilitar |
|---|---|---|
| `velor.firebase.web.apiKey` | `VELOR_FIREBASE_WEB_API_KEY` | sim |
| `velor.firebase.web.applicationId` | `VELOR_FIREBASE_WEB_APPLICATION_ID` | sim |
| `velor.firebase.web.projectId` | `VELOR_FIREBASE_WEB_PROJECT_ID` | não |
| `velor.firebase.web.measurementId` | `VELOR_FIREBASE_WEB_MEASUREMENT_ID` | não (Analytics) |

A task `generateEnvironmentConfig` (em `core:domain`) gera `WebFirebaseConfig` em `build/generated` e `webFirebaseOptions()` devolve `null` se `apiKey` ou `applicationId` faltarem.

**Projetos Firebase.** Há dois: `velor-dev-app` (develop, uso local) e `velor-82437` (production, usado pela CI), cada um com seus apps Android, iOS e Web. As propriedades `velor.firebase.web.*` são uma só configuração, não por ambiente. Por convenção, o `~/.gradle/gradle.properties` local guarda a configuração do app Web de develop; para um build Web de produção, passe os valores do app Web de produção com `-P`. A propriedade Gradle (`-P` ou `gradle.properties`) tem precedência sobre a variável de ambiente, que só vale quando a propriedade não está definida; por isso, com a configuração de develop no `~/.gradle/gradle.properties`, a variável de ambiente não a substitui.

O Analytics (nas três plataformas) depende de o projeto Firebase estar vinculado a uma propriedade do Google Analytics; os dois projetos já estão. A configuração Web traz o `measurementId`.

### App Check (Android)

O BFF recebe em `X-Firebase-AppCheck` um token que atesta a instância do app. No Android ele vem do SDK oficial do Firebase App Check, em `core:security` (pacote `appcheck`: o provedor em `commonMain`, a chamada ao SDK em `androidMain`); o iOS e a Web são descritos em "App Check (iOS)" e "App Check (Web)". Sem Firebase configurado o provedor devolve `null`. A fábrica de atestação é instalada uma única vez, na primeira obtenção de token (inclusive quando quem pede é a sincronização em segundo plano, sem Activity).

| Flavor | Provedor | Como é escolhido |
|---|---|---|
| `production` | Play Integrity | padrão do `core:security` quando não há `AppCheckProviderFactory` no Koin |
| `develop` (debug e release) | depuração | `androidApp/src/develop` registra o `DebugAppCheckProviderFactory` no `appCheckModule`; a biblioteca entra só por `developImplementation` |

A biblioteca de depuração não existe no classpath de `production` (o `appCheckModule` de `androidApp/src/production` é vazio), e um flavor novo sem `appCheckModule` não compila. **Não** declare `firebase-appcheck-debug` com `implementation` nem em módulo KMP. A versão vem do `firebase-bom` (`firebaseAndroidBom` no version catalog), que pode ser mais novo que o BOM trazido pelo GitLive (o Gradle resolve a versão maior).

O provedor só é instalado na primeira chamada ao BFF. Por isso, **não** ative a exigência (enforcement) de App Check em produtos do Firebase, como o Authentication, sem antes mover a instalação para a abertura do app.

**Configuração de `develop`** (projeto `velor-dev-app`, app `app.velor.develop`)

1. Instale o app no aparelho ou emulador (`./gradlew :androidApp:installDevelopDebug`), abra-o e faça uma ação que chame o BFF, como entrar na conta.
2. Copie o token de depuração do logcat (`adb logcat | grep DebugAppCheckProvider`): é o identificador da mensagem que pede para incluí-lo na lista de permissões.
3. No [console do Firebase](https://console.firebase.google.com), no projeto `velor-dev-app`, abra **Security > App Check > Apps**, escolha o app `app.velor.develop`, abra o menu de três pontos, selecione **Manage debug tokens** e cadastre o token. O guia do provedor de depuração pede só o token, sem SHA-256. Se o console exigir que o app seja registrado num provedor antes, registre-o com **Play Integrity** informando o SHA-256 do keystore de depuração (`./gradlew :androidApp:signingReport`).

O token de depuração é um **segredo**: quem o tiver passa pela verificação sem um aparelho íntegro. Não o commite nem o cole em PR, card, chat ou log compartilhado, e apague-o no mesmo menu se ele vazar. Se o logcat mostrar um token diferente do cadastrado (por exemplo, em outro aparelho ou após uma reinstalação), cadastre o novo.

**Configuração de `production`** (projeto `velor-82437`, app `app.velor.finance`). Cobre o App Check (Play Integrity) e o login com Google, e depende da primeira versão já enviada à Play (seção 17), porque é ela que cria a chave de assinatura do app.

1. Na [Play Console](https://play.google.com/console), abra **Protected with Play** e, em **Play Integrity API**, use **Link Cloud project** para vincular o projeto `velor-82437` (o guia do Firebase chama o caminho de **Release > App integrity**). É preciso ser proprietário (Owner) do projeto, diretamente e não só por um grupo.
2. Em **Protected with Play > Play Store protection > Manage Play app signing**, copie o SHA-1 e o SHA-256 dos **dois** certificados: o da **chave de assinatura do app** (a que o Google guarda) e o da **chave de upload**.
3. No console do Firebase, em **Project settings > Your apps > app.velor.finance**, cadastre as quatro impressões (**Add fingerprint**). O login com Google depende delas.
4. Em **Authentication > Sign-in method**, habilite o provedor **Google**.
5. Em **Security > App Check > Apps**, registre o app `app.velor.finance` com o provedor **Play Integrity**, informando o SHA-256 da **chave de assinatura do app** (a Play reassina o app; o da chave de upload não serve aqui). O TTL do token é de 1 hora por padrão.
6. Baixe de novo o `google-services.json` (depois dos passos 3 e 4) e atualize o secret `GOOGLE_SERVICES_JSON_BASE64` nos environments `beta` e `production`.
7. Copie o **client ID web** do provedor Google para a variável `VELOR_GOOGLE_WEB_CLIENT_ID_PROD` (iOS e Web; o Android o lê do `google-services.json`).
8. Informe ao BFF de produção os App IDs do `velor-82437` (**Project settings > Your apps**, formato `1:123:android:abc`) dos apps cujo App Check ele deve aceitar.

Com as opções avançadas padrão, o app precisa ser reconhecido pela Play (`PLAY_RECOGNIZED`): builds de `production` instalados por fora da Play (gerados localmente ou pela CI) não recebem token. Teste por uma faixa de teste da Play (por exemplo, o teste interno). A cota padrão da Play Integrity é de 10.000 requisições por dia.

Referências: [Play Integrity](https://firebase.google.com/docs/app-check/android/play-integrity-provider), [provedor de depuração](https://firebase.google.com/docs/app-check/android/debug-provider), [backend próprio](https://firebase.google.com/docs/app-check/android/custom-resource), [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) e [configuração da Play Integrity API](https://developer.android.com/google/play/integrity/setup).

### App Check (iOS)

O token vem do produto `FirebaseAppCheck` do `firebase-ios-sdk`, ligado ao `core:security` por `swiftPMDependencies` (mesmo pacote que o GitLive usa, portanto uma só cópia do Firebase). A porta, o header e a falha aberta são os mesmos do Android, e a classe `AppCheckTokenProviderImpl` (`commonMain`) atende as três plataformas. Sem Firebase configurado o token é `null`.

| `VELOR_ENVIRONMENT` | Provedor |
|---|---|
| exatamente `develop` (debug e release) | depuração (`AppCheckDebugProviderFactory`) |
| `production` ou qualquer outro valor, inclusive ausente | App Attest (`AppAttestProviderFactory`) |

A fábrica precisa ser definida **antes** de `FirebaseApp.configure()`: o componente do App Check é criado junto com o app Firebase e, sem fábrica, o SDK registra um erro e devolve `nil`; o que já tiver consultado o App Check nesse momento segue sem token. Por isso a ordem vem do grafo do Koin: o `FirebaseAvailabilityImpl` do iOS (`core:data`) recebe a porta `FirebasePreconfiguration` (`core:common`), registrada pelo `core:security`, e a executa antes de `Firebase.initialize()`. Não chame `Firebase.initialize()` nem `FirebaseApp.configure()` em outro lugar.

Diferenças em relação ao Android:

- O provedor de depuração **vai dentro do binário de produção** (o SDK é um só e a escolha é em tempo de execução). Sem um token de depuração cadastrado no `velor-82437` ele não obtém nada: **nunca cadastre token de depuração em produção**.
- A instalação acontece na abertura do app, não na primeira chamada ao BFF.
- A escolha pelo ambiente só aceita `develop` exato; a depuração nunca é o padrão.

**Configuração de `develop`** (projeto `velor-dev-app`, app `app.velor.develop`)

1. Rode o scheme **Velor Dev** pelo Xcode, no simulador ou no iPhone, com o `GoogleService-Info.plist` de desenvolvimento.
2. No console do Xcode, procure a linha `Firebase App Check debug token:` e copie o UUID. Se ela não aparecer, adicione `-FIRDebugEnabled` em **Edit Scheme > Run > Arguments** apenas na sua máquina (sem commitar o scheme) e rode de novo.
3. No [console do Firebase](https://console.firebase.google.com), abra **Security > App Check > Apps**, escolha o app `app.velor.develop`, abra o menu de três pontos, selecione **Manage debug tokens** e cadastre o token.

O simulador e o iPhone geram tokens diferentes: cadastre um para cada, com nomes que os identifiquem. Reinstalar o app gera um token novo. No simulador, o SDK 13.3 também aceita um token criado pela Firebase CLI (`firebase appcheck:debugtokens:create`), que o guarda em `~/.config/configstore/firebase-appcheck.json`, fora do repositório. O token é um **segredo**, com os mesmos cuidados do Android: nada de commit, PR, card, chat, captura de tela ou log compartilhado; se vazar, apague-o em **Manage debug tokens**.

**Configuração de `production`** (projeto `velor-82437`, app `app.velor`), pendente até haver conta paga do Apple Developer Program:

1. No Xcode, adicione a capability **App Attest** ao target (**Signing & Capabilities**), para o app `app.velor`.
2. No arquivo de entitlements usado só pelas configurações de produção, defina `com.apple.developer.devicecheck.appattest-environment` como `production`. O App Check não aceita atestações do ambiente de sandbox. O projeto ainda não tem esse entitlement, então hoje um build de `production` não obtém token e as chamadas seguem sem o header.
3. No console do Firebase, no projeto `velor-82437`, abra **Security > App Check > Apps** e registre o app `app.velor` com o provedor **App Attest**. O TTL padrão do token é de 1 hora.

No simulador não há atestação válida de produção: use o ambiente de desenvolvimento. Só ative a exigência (enforcement) depois que os builds de produção obtiverem token.

Referências: [App Attest](https://firebase.google.com/docs/app-check/ios/app-attest-provider), [provedor de depuração no iOS](https://firebase.google.com/docs/app-check/ios/debug-provider).

### App Check (Web)

O token vem do `firebase/app-check` do Firebase JS SDK, declarado como `external` em `core:security` (`wasmJsMain`, pacote `appcheck`) e aplicado ao mesmo app Firebase que o GitLive inicializa (`Firebase.app.js`), com uma só cópia do SDK no bundle. A porta, o header, a falha aberta e a classe `AppCheckTokenProviderImpl` são os mesmos do Android e do iOS. Sem Firebase configurado o token é `null`.

| `velor.env` | Provedor | Chave do site |
|---|---|---|
| `develop` (padrão) | depuração (`self.FIREBASE_APPCHECK_DEBUG_TOKEN = true`) | opcional; sem ela o SDK recebe um provedor vazio e o script do reCAPTCHA não é carregado |
| `production` | reCAPTCHA Enterprise | obrigatória; sem ela o App Check não é instalado e a chamada segue sem o header |

A depuração só é ligada quando o ambiente do build é exatamente `develop`. O build nunca recebe nem embute um token de depuração: o SDK gera um por navegador e o guarda no IndexedDB daquela origem.

O App Check é instalado uma única vez, na primeira obtenção de token e depois da inicialização do Firebase. A renovação automática fica desligada (`isTokenAutoRefreshEnabled: false`), porque cada renovação gasta uma avaliação do reCAPTCHA; o token em cache é reutilizado enquanto vale e um novo é pedido sob demanda. Como no Android, **não** ative a exigência (enforcement) em produtos do Firebase, como o Authentication, sem antes mover a instalação para a abertura do app.

**Propriedades** (opcionais; mesma ordem de busca das demais propriedades `velor.*`: `-P`/`gradle.properties`, `local.properties`, ambiente):

| Propriedade | Variável de ambiente |
|---|---|
| `velor.appcheck.recaptchaSiteKey.dev` | `VELOR_APPCHECK_RECAPTCHA_SITE_KEY_DEV` |
| `velor.appcheck.recaptchaSiteKey.prod` | `VELOR_APPCHECK_RECAPTCHA_SITE_KEY_PROD` |

A chave do site é pública (vai no bundle). A task `generateEnvironmentConfig` a grava em `WebAppCheckConfig` (`core:domain`, `wasmJs`). A configuração `velor.firebase.web.*` e o ambiente precisam ser do mesmo projeto Firebase.

**Configuração de `develop`** (projeto `velor-dev-app`, app Web)

1. No [console do Firebase](https://console.firebase.google.com), abra **Security > App Check > Apps** e confira o app Web. Se o console exigir um provedor registrado antes de aceitar tokens de depuração, registre-o com **reCAPTCHA Enterprise** (passos 1 e 2 de `production`, no projeto `velor-dev-app`) e informe a chave em `velor.appcheck.recaptchaSiteKey.dev`, incluindo nos domínios o endereço usado no desenvolvimento. Essa chave não pode ser a de produção.
2. Rode o app (`./gradlew :webApp:wasmJsBrowserDevelopmentRun`), abra-o com o console do navegador visível e faça uma ação que chame o BFF, como entrar na conta.
3. Copie o UUID da linha `Firebase App Check debug token:`, que o próprio SDK imprime no console.
4. Em **Security > App Check > Apps**, abra o menu de três pontos do app Web, selecione **Manage debug tokens** e cadastre o token.

Cada navegador, perfil ou origem (porta incluída) gera um token próprio, e limpar os dados do site gera outro. O token é um **segredo**, com os mesmos cuidados do Android: nada de commit, PR, card, chat, captura de tela ou log compartilhado; se vazar, apague-o em **Manage debug tokens**. Não publique um build de `develop` em endereço aberto.

**Configuração de `production`** (projeto `velor-82437`, app Web)

1. No console do Google Cloud do projeto `velor-82437`, abra **Google Cloud Fraud Defense** (reCAPTCHA), ative a reCAPTCHA Enterprise API se for pedido e, em **Keys > Create key**, escolha **Application type: Web**, do tipo por pontuação (score-based, sem desafio de caixa de seleção). Mantenha a verificação de domínio ligada e cadastre só os domínios em que o app de produção é publicado. **Nunca** inclua `localhost` na chave de produção: qualquer pessoa poderia obter token rodando o app na própria máquina.
2. No console do Firebase, em **Security > App Check > Apps**, registre o app Web com o provedor **reCAPTCHA Enterprise** e informe a chave do site. O TTL padrão do token é de 1 hora e a pontuação mínima padrão é 0,5.
3. Gere o build com `-Pvelor.env=production`, a configuração `velor.firebase.web.*` de produção e `velor.appcheck.recaptchaSiteKey.prod` (ou `VELOR_APPCHECK_RECAPTCHA_SITE_KEY_PROD`).

**Cota.** O reCAPTCHA é gratuito até 10.000 avaliações por mês, somadas em toda a organização. Sem faturamento ativo no projeto, o que passar disso é recusado com erro `429` até o mês seguinte: a Web deixa de obter token e as chamadas seguem sem o header (o que o BFF recusa se exigir App Check). Com faturamento ativo, o excedente é cobrado.

Referências: [reCAPTCHA Enterprise na Web](https://firebase.google.com/docs/app-check/web/recaptcha-enterprise-provider), [provedor de depuração na Web](https://firebase.google.com/docs/app-check/web/debug-provider), [criar chave](https://docs.cloud.google.com/recaptcha/docs/create-key-website), [faixas e preços](https://docs.cloud.google.com/recaptcha/docs/compare-tiers) e [faturamento](https://docs.cloud.google.com/recaptcha/docs/billing-information).
