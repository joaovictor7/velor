# CI/CD e publicação

## 16. Checklist externo ao repositório

- **Firebase** (plano Spark, feito): projeto de produção `velor-82437` (app Android `app.velor.finance`, app iOS `app.velor` e Web "Velor Web") e projeto de develop `velor-dev-app` (apps Android e iOS `app.velor.develop` e Web "Velor Dev Web"), ambos com Google Analytics ligado. Configs locais (não versionadas) já baixadas: `androidApp/src/develop/google-services.json`, `iosApp/Firebase/develop/GoogleService-Info.plist` e `iosApp/Firebase/production/GoogleService-Info.plist`; o `google-services.json` de produção chega pela CI em `androidApp/src/production/` (secret `GOOGLE_SERVICES_JSON_BASE64`) e o plist de produção, pelo secret `GOOGLE_SERVICE_INFO_PLIST_BASE64` já cadastrado. Web: `~/.gradle/gradle.properties` com as propriedades `velor.firebase.web.*` do app Web de develop; o build Web de produção lê outras, com sufixo `.prod` (seção 17, "Web em produção").
- **iOS**: Team ID em `Local.xcconfig` (pendente, depende da conta Apple Developer); App IDs na Apple Developer com Background Modes; ícones reais em `Assets.xcassets` (`AppIcon` e `AppIcon-Develop`); o `GoogleService-Info.plist` por configuração já está em `iosApp/Firebase/<develop|production>/` (o build phase copia o do `VELOR_ENVIRONMENT`); falta o script de upload de dSYM do Crashlytics.
- **Android**: ícones do launcher e do Play Store; Play Console (seção 17); keystore de release e senhas (seção 14); cadastro de produção no `velor-82437` (seção 10, "App Check (Android)").
- **Web**: publicação, cadastros e CORS do backend (seção 17, "Web em produção").
- **Backend**: ambientes `develop` e `production` correspondentes aos do app.
- **CI/CD**: itens da seção 17.


## 17. CI/CD

GitHub Actions + fastlane. Nada de segredo é versionado: tudo chega por GitHub Secrets e Variables. O ambiente **develop** existe só para uso local: a CI nunca o distribui. As entregas usam sempre **production** (`app.velor`, scheme "Velor", flavor `production`, Firebase de produção).

### Fluxo de disparos

| Evento | Workflow | O que faz |
|---|---|---|
| Pull request para `main` | `ci.yml` | **Android tests** (`testAndroidHostTest` de todos os módulos, `testDevelopDebugUnitTest` e cobertura Kover), **Android build** (`assembleDevelopDebug`, `assembleProductionRelease` com R8, sem segredos nem envio de mapping, e `lintDevelopDebug`), **iOS** (`iosSimulatorArm64Test` de `shared`, `core:router`, `core:domain`, `core:database`, `core:data` e `core:security`, onde rodam as migrações do banco, os metadados comuns de `core:database`, `core:data` e `shared`, e o `xcodebuild` do "Velor Dev" para o simulador, sem assinatura) e **Web** (`wasmJsBrowserDistribution` + `wasmJsBrowserTest` dos módulos com teste próprio da web, com o Chrome do runner). Cada job roda o Gradle com `--continue`, para mostrar todas as falhas de uma vez. Os metadados comuns rodam no job do iOS porque no Linux os alvos iOS ficam desligados e a tarefa poderia ser pulada sem aviso. O banco com SQLCipher no Android não roda na CI: exige aparelho ou emulador. |
| Push/merge na `main` | `ci.yml` | Os mesmos jobs. Não publica nada. |
| Manual (Actions > Deploy > Run workflow) | `deploy.yml` | Único workflow que publica. Entrega as plataformas marcadas, em qualquer combinação: `web` (Firebase Hosting, só da `main`, com aprovação do environment `production`), `android` (AAB production assinado, no teste interno do Google Play) e `ios` ("Velor", Release-Production, no TestFlight). Rodam ao mesmo tempo, e a falha de uma não para a outra. O celular sai da branch escolhida **sem esperar a CI** (dá para testar antes de mesclar). `notes` traz as novidades do Android; vazio monta as notas pelos PRs (ver "Notas da versão"). Sem nenhuma marcada, com `web` fora da `main` ou com `ios` desligado, falha antes de publicar qualquer uma. |
| Fim de uma execução de `CI` ou `Deploy` que falhou | `retry-missing-runner.yml` | Repete os jobs que o GitHub não conseguiu entregar a um runner (abaixo). |

Detalhes:
- **Merge só com CI verde**: o `ci.yml` sempre roda; um job `Changes` (dorny/paths-filter) pula os jobs pesados quando o PR só altera `*.md`, e o job agregador `CI OK` passa nesse caso. A proteção da `main` exige o check `CI OK`, PR e branch atualizada (veja "Configurar o repositório").
- **Quem publica o celular**: o disparo manual exige permissão de escrita e roda o código e o workflow da branch escolhida com os segredos do environment `beta`; por isso, não restrinja o environment `beta` a branches se quiser publicar antes do merge. Nada é publicado automaticamente ao mesclar.
- **iOS desligado**: sem `IOS_DELIVERY_ENABLED=true`, marcar `ios` faz o Deploy falhar com a explicação, sem publicar nada.
- **Aviso de entrega**: ao fim da entrega do celular, com sucesso ou falha, um comentário no PR ligado ao commit (e o resumo da execução) traz plataforma, versão, código e link. Reexecuções atualizam o mesmo comentário. Sem PR ligado à branch, fica só o resumo.
- **Falta de Mac**: quando todos os jobs com falha (fora o `CI OK`) não executaram nenhum passo e têm a anotação "The job was not acquired by Runner of type hosted", o `retry-missing-runner.yml` espera 2 minutos e reexecuta só os jobs falhos, até 8 tentativas; havendo qualquer falha real, não faz nada. Ele acompanha a execução em laço, porque eventos criados com o `GITHUB_TOKEN` não disparam novos workflows, e não insiste numa execução de PR já substituída por outra. Como todo `workflow_run`, só vale depois de estar na `main`.
- PRs cancelam execuções antigas do mesmo PR. O Deploy não cancela publicação em andamento (`concurrency` em fila, uma por plataforma; o GitHub mantém só a mais recente na fila).
- **iOS desligado por enquanto**: o job `iOS` do `ci.yml` está com `if: false`, porque a fila de Mac do GitHub segurava os PRs; pulado, ele não impede o `CI OK`. Enquanto isso, rode os testes de iOS e a build do simulador no Mac antes do merge. Para religar, volte a condição `needs.changes.outputs.code == 'true'`.
- Runners: `ubuntu-latest` (Android e Web) e `macos-26` (iOS) com Xcode 26.6 (fixado na action `setup-build`, que o seleciona com `xcode: 'true'`). Os minutos de macOS são gratuitos em repositório público.
- Os passos comuns das entregas do celular (Xcode, Ruby, versão, credenciais Android e plist do Firebase) ficam na action local `setup-build`, com entradas opcionais; o `GITHUB_ACTOR` já vem do runner e não é repassado nos passos.
- Caches: Gradle (`gradle/actions/setup-gradle`, gravação só na `main`), `~/.konan` e pacotes SwiftPM (`build/SourcePackages`).

### Dependabot

`.github/dependabot.yml` verifica Gradle, GitHub Actions e Bundler toda semana e agrupa as atualizações pequenas (minor e patch; nas Actions, todas) num PR por ecossistema. O contrato do BFF vem do GitHub Packages, então o Dependabot precisa do **seu próprio** segredo, com o mesmo nome, usado tanto na resolução das versões quanto na CI dos PRs dele:

```bash
gh secret set PACKAGES_READ_TOKEN --app dependabot --repo joaovictor7/velor
```

### Versionamento

`.github/scripts/version.sh` define, para o Gradle, o fastlane e o `xcodebuild`:
- `VELOR_VERSION_NAME`: publicando a partir da tag `v1.2.3` vale `1.2.3`. A partir de uma branch vale a **próxima versão de correção** da última tag `v*` (última `v1.2.3` gera `1.2.4`), porque o App Store Connect fecha a versão já lançada para novos builds; sem tag, vale o padrão do `AppConfig` (`1.0.0`).
- `VELOR_VERSION_CODE` (Android `versionCode`, iOS `CURRENT_PROJECT_VERSION`): minutos desde a época Unix. É um número único e crescente. Reexecutar um job gera um código novo.
- O Web usa o mesmo `versionName`/`versionCode` no `WebBuildConfig`.
- O Android vai pelo teste interno do Google Play, e não por APK avulso, porque o App Check com Play Integrity só atesta apps instalados pela Play.

### Notas da versão

Cada PR traz a seção "Notas da versão" (Novidades, Melhorias, Correções), escrita em português para quem usa o app. `.github/scripts/release-notes.py`, no job **Release notes**, junta os itens num texto de até 500 caracteres (limite do Google Play), sem repetidos; o que não couber vira "E outros ajustes.".

- PRs mesclados desde a última entrega manual do Android que deu certo, mais o PR aberto da branch publicada. Sem entrega anterior, só o PR mais recente. O campo `notes` preenchido substitui tudo.
- Sem itens, ou se a API do GitHub falhar (com aviso), vale "Melhorias de estabilidade e pequenos ajustes no app.".

O texto usado aparece no resumo da execução e no comentário do PR. O iOS ainda não recebe notas.

### Levar uma versão à produção

O Deploy para no teste interno do Google Play e no TestFlight. Daí em diante é nos consoles, com o mesmo pacote já testado:

- **Android:** promova a versão para o teste fechado e, depois, para produção, com a porcentagem de liberação desejada. Contas pessoais novas precisam de um teste fechado com ao menos 12 testadores por 14 dias seguidos antes de pedir o acesso à produção.
- **iOS:** escolha a versão do TestFlight no App Store Connect e envie para revisão.

Depois de lançar, crie a tag na `main` com o número lançado (`git tag v1.2.3 && git push origin v1.2.3`). Ela não publica nada: só faz a próxima entrega usar a versão seguinte.

Enquanto o app não estiver publicado (rascunho no console), a API pode recusar a entrega com "Only releases with status draft may be created on draft app". Nesse caso, defina `PLAY_RELEASE_STATUS=draft` no environment `beta`, lance o rascunho pelo console e apague a variável depois que o app for publicado.

### Valores de produção

O Deploy recebe os valores de produção por Variables, com os mesmos nomes das variáveis de ambiente lidas pelo Gradle. Antes de compilar, o fastlane exige `VELOR_BFF_PROD_URL` com `https` e host público, recusa links de Termos e Privacidade que não sejam `https` (obrigatórios em todas as entregas; opcionais só na lane `bundle`) e, no Android, exige o `google-services.json` de produção. A validação fica no fastlane, e não no Gradle, para não afetar builds de develop, PR e IDE. No Android, o fastlane repassa os valores ao Gradle como `-P`, que têm precedência sobre `gradle.properties` e `local.properties` da máquina.

### Configurar o repositório

Depois de criar o repositório (e com `gh` autenticado como administrador), rode uma vez:

```bash
PRODUCTION_REVIEWER=<login-github> .github/scripts/setup-repo.sh joaovictor7/velor
```

O script:
- cria o environment `beta` (sem revisores) e o `production` (com o revisor informado em `PRODUCTION_REVIEWER`, se houver);
- protege a `main` com `gh api -X PUT repos/<repo>/branches/main/protection`: check obrigatório `CI OK` com branch atualizada (`strict`), PR obrigatório (0 aprovações, para uso solo), histórico linear, conversas resolvidas, sem force push nem exclusão, regras valendo também para administradores (`ENFORCE_ADMINS=false` para liberar o admin).

Os checks só podem ser exigidos depois que o `CI OK` rodou ao menos uma vez no repositório; se a API reclamar, abra um PR de teste antes.

### Environments

- `beta`: sem revisores. Usado pelas entregas de Android e iOS; guarda os segredos de distribuição, inclusive o do Play.
- `production`: **required reviewers**. Usado pela publicação da web, que não precisa de segredo próprio.

Os segredos ficam nos environments (não no repositório) para que workflows de PR não os enxerguem.

### Secrets

| Nome | Environment | Para que serve / como gerar |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | beta | Keystore de upload em base64: `base64 -i upload.jks \| pbcopy`. |
| `ANDROID_KEYSTORE_PASSWORD` | beta | Senha do keystore (`VELOR_SIGNING_STORE_PASSWORD`). |
| `ANDROID_KEY_ALIAS` | beta | Alias da chave (`VELOR_SIGNING_KEY_ALIAS`). |
| `ANDROID_KEY_PASSWORD` | beta | Senha da chave (`VELOR_SIGNING_KEY_PASSWORD`). |
| `GOOGLE_SERVICES_JSON_BASE64` | beta | `google-services.json` do app `app.velor.finance` (Firebase de produção) em base64; escrito em `androidApp/src/production/`. Obrigatório para as entregas Android. |
| `GOOGLE_SERVICE_INFO_PLIST_BASE64` | beta | `GoogleService-Info.plist` do app iOS de produção em base64; escrito em `iosApp/Firebase/production/`. Obrigatório para as entregas iOS. |
| `PLAY_SERVICE_ACCOUNT_JSON` | beta | Conteúdo JSON de uma service account criada no Google Cloud (com a Google Play Android Developer API habilitada) e convidada no Play Console em **Users and permissions**, com permissão de release no app. |
| `PACKAGES_READ_TOKEN` | repositório (Actions e Dependabot) | Token classic com `read:packages` para o contrato do BFF (seção 18). O Gradle autentica com `gpr.user`/`gpr.key` ou `GITHUB_ACTOR`/`PACKAGES_READ_TOKEN`. |
| `ASC_KEY_BASE64` | beta | Chave `.p8` da App Store Connect API em base64 (`base64 -i AuthKey_XXXX.p8`). Gere em App Store Connect > Users and Access > Integrations, com o papel **Admin** (exigido para o Xcode criar o certificado de distribuição gerenciado na nuvem). |
| `IOS_DIST_CERT_BASE64` | beta | Opcional. Certificado "Apple Distribution" `.p12` em base64. Só use se a assinatura automática pela chave da API não bastar. |
| `IOS_DIST_CERT_PASSWORD` | beta | Senha do `.p12` (obrigatória se `IOS_DIST_CERT_BASE64` existir). |

### Variables

| Nome | Environment | Para que serve |
|---|---|---|
| `IOS_TEAM_ID` | beta | Team ID da Apple (10 caracteres); escrito em `iosApp/Configuration/Local.xcconfig` no runner. |
| `ASC_KEY_ID` | beta | ID da chave da API do App Store Connect. |
| `ASC_ISSUER_ID` | beta | Issuer ID da API do App Store Connect. |
| `PLAY_RELEASE_STATUS` | beta | Opcional. `draft` enquanto o app não for publicado, se a API exigir; vazio = `completed`. |
| `VELOR_BFF_PROD_URL` | repositório | **Obrigatória.** URL `https` do BFF de produção. |
| `VELOR_LEGAL_TERMS_URL_PROD` | repositório | Link `https` dos Termos. Obrigatório. |
| `VELOR_LEGAL_PRIVACY_URL_PROD` | repositório | Link `https` da Política de Privacidade. Obrigatório. |
| `VELOR_LEGAL_TERMS_VERSION_PROD` | repositório | Opcional. Versão dos Termos vigente no BFF; vazio = `2026-01`. |
| `VELOR_LEGAL_PRIVACY_VERSION_PROD` | repositório | Opcional. Versão da Privacidade vigente no BFF; vazio = `2026-01`. |
| `VELOR_GOOGLE_WEB_CLIENT_ID_PROD` | repositório | Client ID web do provedor Google do `velor-82437` (usado por iOS e Web). |
| `IOS_DELIVERY_ENABLED` | repositório | `true` permite marcar `ios` no Deploy; sem ela (ou diferente de `true`) o pedido é recusado. |

O `setup-repo.sh` cadastra as variáveis `VELOR_*` das entregas e da web (e `GCP_PROJECT_NUMBER`) que estiverem exportadas no terminal e, ao final, lista as variáveis do repositório e os nomes dos secrets de cada environment.

O iOS fica desligado até a conta Apple Developer existir; para ativar: `gh variable set IOS_DELIVERY_ENABLED --body true`.

### Web em produção

O `deploy.yml`, com `web` marcada e só na `main`, monta a web com `-Pvelor.env=production` num job só com leitura e publica,
em outro job (environment `production`, sem Gradle), no site `velorapp` (https://velorapp.web.app). O site `velor-82437`, dos Termos, não é tocado. A configuração
do Hosting está em `webApp/firebase.json`: repasse de `/v1/**` e `/health` (o aquecimento do servidor) ao Cloud Run `velor-bff`, cache longo (`immutable`) para o bundle
`webApp.<hash>.js` e os `.wasm` (nome com hash), de 7 dias para as fontes e
`no-cache` para `index.html`, `loading.js`, `keyboard-flicker.js` e os demais arquivos de `composeResources`, sem publicar `*.map`. O HSTS já vem do Hosting. A URL do BFF é a origem do próprio site.

A exceção é a sincronização (`/v1/sync/push` e `/v1/sync/pull`), que a web chama direto no Cloud Run, porque o repasse do
Hosting somava cerca de 0,3 s por chamada. O `web-build` passa a Variable `VELOR_BFF_PROD_URL` (a URL do Cloud Run, a
mesma do mobile) como `VELOR_BFF_PROD_SYNC_URL` e falha se a origem dela não estiver no `connect-src` da
`Content-Security-Policy-Report-Only` do `webApp/firebase.json`.

O build de produção falha se faltar uma propriedade `velor.firebase.web.*.prod`, a chave do reCAPTCHA de produção ou
`velor.bff.prodUrl` ou `velor.bff.prodSyncUrl` (esta só com `https`), ou se o projeto não for `velor-82437`, ou se a chave de API ou o app ID forem os de develop. As
propriedades sem sufixo continuam sendo as de develop.

**Variables do repositório** (as `VELOR_GOOGLE_WEB_CLIENT_ID_PROD` e `VELOR_LEGAL_*` já descritas acima também são usadas):

| Nome | Valor |
|---|---|
| `VELOR_FIREBASE_WEB_API_KEY_PROD` | `apiKey` do app "Velor Web" do `velor-82437` |
| `VELOR_FIREBASE_WEB_APPLICATION_ID_PROD` | `appId` do mesmo app |
| `VELOR_FIREBASE_WEB_PROJECT_ID_PROD` | `velor-82437` |
| `VELOR_FIREBASE_WEB_MEASUREMENT_ID_PROD` | `measurementId` do mesmo app |
| `VELOR_APPCHECK_RECAPTCHA_SITE_KEY_PROD` | chave de site do reCAPTCHA Enterprise |
| `GCP_PROJECT_NUMBER` | número do projeto `velor-82437` |

O secret `PACKAGES_READ_TOKEN` já existente vale aqui. Não há segredo novo.

**Cadastros, uma vez:**

1. reCAPTCHA Enterprise: criar a chave do tipo site para `velorapp.web.app`.
2. App Check: registrar o app "Velor Web" com essa chave.
3. Cliente OAuth web do Google: origem JavaScript `https://velorapp.web.app`.
4. Se a chave de API web tiver restrição de referenciador, incluir o mesmo endereço.
5. No projeto `velor-82437`: service account `velor-web-deploy` com os papéis Firebase Hosting Admin e Cloud Run Viewer;
   provedor OIDC `velor-app` no pool `velor-github`, com a condição
   `assertion.repository_id=='<id deste repositório>' && assertion.ref=='refs/heads/main'`; e
   `roles/iam.workloadIdentityUser` na service account para o `principalSet` desse `repository_id`.
6. Alerta de orçamento no projeto.

**Ordem:** publicar antes o BFF, com `https://velorapp.web.app` em `CORS_ALLOWED_ORIGINS` e o app ID web em
`APP_CHECK_APP_IDS` e `REFRESH_COOKIE_NAME=__session` (o `publicar.sh` do BFF já define; o Hosting só repassa esse
cookie); só depois rodar o Deploy com `web`.

**CSP.** `frame-ancestors`, `object-src` e `base-uri` já são impostos. A política completa vai como
`Content-Security-Policy-Report-Only`: depois de publicar, percorrer login por e-mail e Google, as telas com logos,
importar e exportar com o console do navegador aberto; sem violações, mover a política para `Content-Security-Policy`.

**Voltar à versão anterior:** console do Firebase > Hosting > site `velorapp` > histórico de versões > escolher a
versão anterior > **Reverter**. Não precisa de build.

### Assinatura iOS

Assinatura automática: o `xcodebuild` roda com `-allowProvisioningUpdates` e a chave da API do App Store Connect (`-authenticationKeyPath/ID/IssuerID`), tanto no archive quanto no export. O fastlane cria um keychain temporário (`setup_ci`). Se o Xcode não conseguir obter o certificado de distribuição só pela chave, importe um `.p12` com `IOS_DIST_CERT_BASE64`/`IOS_DIST_CERT_PASSWORD`.

### Lanes

`bundle exec fastlane android bundle | android beta | android release | ios beta | ios release`. O Deploy usa só as `beta`; as `release` ficam para uso local (no Android, a trilha vem de `PLAY_TRACK`, padrão `internal`, e a liberação parcial de `PLAY_ROLLOUT`). As lanes leem os valores das variáveis de ambiente listadas acima; para testar localmente exporte-as (inclusive `VELOR_VERSION_CODE` nas lanes iOS).

### Primeira versão enviada à mão

A API do Google Play não cria o app nem recebe o primeiro pacote.

1. Na Play Console, crie o app.
2. Coloque o `google-services.json` de produção em `androidApp/src/production/` e, no mesmo terminal, exporte as variáveis abaixo (digite as senhas sem deixá-las no histórico, por exemplo com `read -rs`):

   ```bash
   export VELOR_BFF_PROD_URL=https://...
   export VELOR_SIGNING_STORE_FILE=/caminho/upload.jks
   read -rs VELOR_SIGNING_STORE_PASSWORD && export VELOR_SIGNING_STORE_PASSWORD
   export VELOR_SIGNING_KEY_ALIAS=...
   read -rs VELOR_SIGNING_KEY_PASSWORD && export VELOR_SIGNING_KEY_PASSWORD
   export VELOR_VERSION_CODE=$(($(date +%s) / 60))
   bundle install && bundle exec fastlane android bundle
   ```

   Exporte também as demais variáveis `VELOR_*` da tabela que tiverem valor. O AAB sai em `androidApp/build/outputs/bundle/productionRelease/`.
3. Em **Testing > Internal testing**, crie a release, envie o AAB, aceite o Play App Signing e cadastre os testadores.
4. Faça o cadastro de produção no `velor-82437` (seção 10) e atualize o secret `GOOGLE_SERVICES_JSON_BASE64`. A próxima versão, já pela CI, leva o `google-services.json` novo.

### Fora do repositório

- App Store Connect: um só app, `app.velor`, com o App ID e o Background Modes; o `Info.plist` declara `ITSAppUsesNonExemptEncryption = false`: o app usa apenas criptografia isenta (HTTPS/TLS e APIs do sistema); reveja a chave se o app passar a usar criptografia própria.
- Firebase: só o projeto de produção (`velor-82437`) é usado pela CI, com o app Android `app.velor.finance` e o app iOS `app.velor`.
- Google Play Console: app `app.velor.finance` criado, primeira versão enviada manualmente, Play App Signing ativo, lista de testadores do teste interno e service account convidada.
- GitHub: executar `.github/scripts/setup-repo.sh` (environments e proteção da `main`).
