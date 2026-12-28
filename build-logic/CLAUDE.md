# build-logic

Build incluído com os plugins `velor.*`. Cada plugin é uma classe em `convention/src/main/kotlin`, registrada em
`convention/build.gradle.kts` e exposta no catálogo (`libs.plugins.velor.*`).

- Prefira ampliar um plugin existente a criar outro ou repetir configuração no módulo.
- Versões de SDK, JDK e do app ficam em `AppConfig`; as das bibliotecas, em `gradle/libs.versions.toml`.
- O Gradle usa configuration cache: não leia `project` durante a execução da task.
- `FAIL_ON_PROJECT_REPOS` está ligado: repositório novo só no `settings.gradle.kts`.
- Propriedades `velor.*`: `-P` ou `gradle.properties`, depois `local.properties`, depois variável de ambiente.

Detalhe: seção 5 em `docs/architecture.md`.
