# androidApp

Entrada Android: `VelorApplication`, `MainActivity`, manifesto, ícones e regras do R8. Flavors `develop` e `production`.

- O `applicationId` de produção é `app.velor.finance`; o namespace e o código continuam em `app.velor`.
- Sem `google-services.json` o app compila e roda, com Firebase e login do Google desligados.
- O release usa R8 e `shrinkResources`: o que é lido por nome precisa de regra em `proguard-rules.pro` ou em
  `res/raw/keep.xml`.
- No emulador, o BFF local pede `adb reverse tcp:8080 tcp:8080`.
- Mudou a lista de módulos do Koin, rode `:androidApp:testDevelopDebugUnitTest` (`AppModulesVerifyTest`).

Detalhe: `docs/build-and-signing.md`, `docs/firebase-app-check.md`.
