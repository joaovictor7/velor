# iosApp

Projeto Xcode, fora do Gradle. Schemes: **Velor Dev** (develop) e **Velor** (production).

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme "Velor Dev" \
  -configuration Debug-Develop -destination 'platform=iOS Simulator,name=<simulador>' build
```

- `Info.plist` e `Info-Develop.plist` andam em sincronia; o de develop só acrescenta o acesso à rede local.
- `KotlinMultiplatformLinkedPackage` é gerado; não edite. Ao mudar uma dependência SwiftPM, regenere:
  `XCODEPROJ_PATH=$PWD/iosApp/iosApp.xcodeproj ./gradlew :shared:integrateLinkagePackage`
- O host do BFF não vem do Xcode, e sim do `EnvironmentConfig` gerado pelo Gradle.
- `Configuration/Local.xcconfig` (Team ID) e `Firebase/` são locais, fora do git.
- Tarefa em segundo plano usa o dispatcher da biblioteca; um identificador próprio exigiria `Info.plist` e handler novos.

Detalhe: `docs/build-and-signing.md`, `docs/background-and-biometrics.md`.
