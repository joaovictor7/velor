# Velor

App de finanças pessoais em Kotlin Multiplatform + Compose Multiplatform: Android, iOS e Web (`wasmJs`).
UI, navegação, estado e dados ficam em código comum; cada plataforma traz só a entrada e o que depende do sistema.

## Módulos

- `core/*`: contratos, domínio, dados, rede, autenticação, design system. `feature/*`: telas.
- `shared`: `App()`, `MainViewModel` e a lista de módulos do Koin. É o único lugar que junta as features.
- `androidApp`, `iosApp` (projeto Xcode, fora do Gradle) e `webApp`: entradas de cada plataforma.
- `build-logic`: plugins de convenção `velor.*`. Versões só em `gradle/libs.versions.toml`.

Os módulos principais têm o próprio `CLAUDE.md`, com as regras locais.

## Regras que valem em todo o código

- Uma feature nunca depende de outra. Destinos usados por mais de um módulo ficam em `core:router`.
- Feature fala com portas e casos de uso do `core:domain` (e do `core:auth`, para sessão e conta), nunca com
  `core:data`, `core:database` ou `core:network`.
- O app só conversa com o BFF, pelo contrato `app.velor:contract`. Exceção: o logo das instituições, baixado do link.
- Regra financeira mora em `core:domain` (`finance.rule`), num lugar só. A tela traduz o resultado, não recalcula.
- Dinheiro é `Long` em centavos com sinal, sem ponto flutuante. Moedas diferentes nunca são somadas nem convertidas.
- Regra não lê relógio: "hoje" entra por parâmetro ou por `FinanceClock`.
- Nada de valor, descrição, nome ou e-mail em log, analytics ou mensagem de erro. `Json` que lê resposta ou dado
  guardado é o `velorJson`.
- Medidas vêm dos tokens de `VelorTheme`, sem `dp` avulso.
- Texto de tela vai em `composeResources/values` (inglês) e `values-pt` (português), sempre nos dois.
- `CancellationException` é sempre repassada.
- Segredos, keystore, `google-services.json` e `GoogleService-Info.plist` nunca são versionados.
- O app ainda não foi lançado: o banco está na versão 1, sem migrações.

## Source sets

`commonMain` → `mobileMain` (Android + iOS) → `androidMain` e `iosMain`; `wasmJsMain` sai direto do `commonMain`.
O banco (Room) só existe em `mobileMain`; a Web guarda os dados em memória. Mudança em `expect` pede os três `actual`.

## Comandos

```bash
./gradlew :androidApp:assembleDevelopDebug                      # Android
./gradlew :webApp:wasmJsBrowserDevelopmentRun                   # Web em http://localhost:8082
./gradlew :core:domain:testAndroidHostTest                      # testes comuns de um módulo
./gradlew :core:domain:testAndroidHostTest --tests "*NomeTest"  # uma classe
./gradlew :shared:iosSimulatorArm64Test                         # testes de iOS
./gradlew :core:designsystem:wasmJsBrowserTest                  # testes de tela, precisa do Chrome
./gradlew :androidApp:testDevelopDebugUnitTest                  # inclui a verificação do Koin
./gradlew :androidApp:lintDevelopDebug
```

Rode só o módulo alterado. O job de iOS da CI está desligado (`if: false`): mudança em `iosMain`, `mobileMain` ou no
banco precisa dos testes de iOS no Mac antes do merge.

## Git e pull requests

- `main` é protegida: branch, PR e o check `CI OK`. Commits e títulos de PR em inglês, no imperativo.
- O corpo segue `.github/pull_request_template.md`. "Notas da versão" vai para a loja: português, para quem usa o app.
- Mudou o comportamento, atualize o arquivo do assunto em `docs/` no mesmo PR.

## Documentação

Leia só o necessário: os arquivos de `docs/` têm linhas longas, uma por tópico. Liste os tópicos com
`grep -noE '^ *- \*\*[^*]+\*\*' docs/<arquivo>.md` e abra apenas a linha que interessa (`sed -n '<n>p'`).
"Seção N" e "§N" no texto se resolvem pela tabela de `DOCUMENTATION.md`.

| Assunto | Arquivo |
|---|---|
| Módulos, Koin, navegação, MVI, criar feature | `docs/architecture.md` |
| Regras financeiras | `docs/finance-domain.md` |
| Banco local, chave, recuperação | `docs/database.md` |
| Sincronização | `docs/sync.md` |
| Cliente HTTP, contrato, hosts | `docs/bff.md` |
| Login, sessão, Google, aceite | `docs/auth.md` |
| Tokens e componentes | `docs/design-system.md` |
| Casco, abas, Ajustes, privacidade | `docs/shell-and-settings.md` |
| Telas | `docs/{home,ledger,transaction-entry,quick-entry,insights,accounts-and-categories,profile,data-exchange}.md` |
| Web, seus contornos e o Google na Web | `docs/web.md` |
| Build de Android e iOS, assinatura | `docs/build-and-signing.md` |
| Testes e cobertura | `docs/testing.md` |
| CI/CD e publicação | `docs/ci-cd.md` |
| Firebase e App Check | `docs/firebase-app-check.md` |
| Segundo plano e biometria | `docs/background-and-biometrics.md` |
| Protótipo das telas | `design/prototype/README.md` |
