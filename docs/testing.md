# Testes e cobertura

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
- **Testes de tela**: `runSkikoComposeUiTest` (`org.jetbrains.compose.ui:ui-test`) no navegador, sem emulador nem Robolectric. Ficam em `src/wasmJsTest` (arquivos `*UiTest.kt`) de `core:designsystem`, `feature:transactions` e `feature:insights`, rodam no job `Web` da CI e não entram na cobertura.
  ```bash
  ./gradlew :core:designsystem:wasmJsBrowserTest :feature:transactions:wasmJsBrowserTest :feature:insights:wasmJsBrowserTest
  ```
  - Precisam do Chrome; se ele não for encontrado, aponte `CHROME_BIN` para o executável. A tarefa roda também os testes comuns do módulo.
  - `core/testing/src/uiTest` tem o que é comum: `phoneUiTest` (janela de 360x800 dp, com a escala de fonte), `setThemedContent` e `awaitNode`. Os textos vêm dos recursos (`getString`) no idioma do navegador, e carregam de forma assíncrona: espere o nó com `awaitNode` antes de usá-lo.
  - Para levar a outro módulo: `wasmJs { binaries.executable() }`, o `srcDir` e a dependência `cmp.ui.test` no `wasmJsTest` (copie de `feature/transactions/build.gradle.kts`) e o arquivo `karma.config.d/composeResources.js`, que serve os recursos ao Karma.
  - O "voltar" é simulado por `DirectNavigationEventInput`; gestos próprios do Android e do iOS continuam manuais.
- Testes de ida e volta do `SavedStateConfiguration` rodam em `iosTest` (o host test Android sem Robolectric falha em `Bundle`).
- **Cobertura**: `velor.kover` gera HTML por módulo em `kover/<módulo>` (`koverHtmlReport`; o `androidApp` usa a variante fixa `developDebug`, `koverHtmlReportAll`). A raiz também aplica o plugin e agrega, na variante `all`, todos os módulos que o aplicam (testes no host Android; `core:testing` e `webApp` ficam fora):
  ```bash
  ./gradlew :koverHtmlReportAll :koverXmlReportAll   # total: kover/Velor e build/reports/kover/reportAll.xml
  ./gradlew koverXmlReportAll                        # total e um XML por módulo
  ```
  Não há porcentagem mínima. Na CI, o total e a tabela por módulo aparecem no resumo do job e num único comentário do PR, atualizado a cada execução (só PRs do próprio repositório); o HTML fica no artefato `coverage-report` por 7 dias. A linha de cada módulo considera só os testes dele; o total considera todos.
