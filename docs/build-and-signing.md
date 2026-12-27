# Build, execução e assinatura

## 12. Build e execução por plataforma

### Android

```bash
./gradlew :androidApp:assembleDevelopDebug
./gradlew :androidApp:installDevelopDebug
./gradlew :androidApp:assembleProductionRelease   # R8 + shrinkResources; assinatura veja a seção 14
```

`allowBackup` é `false`. O `proguard-rules.pro` do `androidApp` guarda as regras de release; valide o release em um aparelho antes de publicar.

### iOS

1. Uma vez (e sempre que mudarem as bibliotecas Firebase do GitLive, o GoogleSignIn-iOS ou o `FirebaseAppCheck` do `core:security`), gere o pacote SwiftPM de ligação, com caminho absoluto:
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
## 14. Assinatura (signing)

O `release` do `androidApp` só recebe `signingConfig` quando há keystore e senhas completos. Fontes, em ordem:

1. Variáveis de ambiente: `VELOR_SIGNING_STORE_FILE` (caminho absoluto ou relativo à raiz), `VELOR_SIGNING_STORE_PASSWORD`, `VELOR_SIGNING_KEY_ALIAS`, `VELOR_SIGNING_KEY_PASSWORD`.
2. Arquivos locais ignorados pelo git: `signing-keys/release/key` (keystore) e `app-properties/release/signing-key.properties` (ou `app-properties/signing-key.properties`).

Se algo faltar, o build avisa quais itens estão ausentes e gera o release sem assinatura.

**Versão**: `versionName` e `versionCode` do Android e `VERSION_NAME`/`VERSION_CODE` do `WebBuildConfig` vêm de `-Pvelor.versionName` e `-Pvelor.versionCode` (ou das variáveis `VELOR_VERSION_NAME` e `VELOR_VERSION_CODE`); sem eles valem os padrões do `AppConfig`. **Nunca** commite keystore, senhas ou `google-services.json`.
