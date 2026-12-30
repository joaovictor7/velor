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

## Uma sessão por assunto

- Cada assunto tem uma sessão própria, que cuida do app, do `velor-bff` e do `velor-core`. Quem a abre é o usuário, com
  `topic <branch>`, que cria um worktree de cada repositório.
- Só o `topic` cria e apaga worktrees. Eles duram apenas a sessão e são sempre excluídos por completo no fim.
- Toda sessão termina com um review completo, sem esperar novo pedido: com o assunto implementado e antes dos PRs, revise
  todo o diff da branch contra a `main` nos três repositórios, inclusive a compatibilidade entre os contratos. Corrija os
  problemas confirmados e revise as correções. Código alterado depois do review pede outro, do que mudou.
- Assunto com mudança no backend: um PR por repositório, na ordem core, BFF, app. Contrato ainda não publicado entra no
  build com `-Pvelor.bff.path` (`docs/bff.md`).
- Contrato, esquema do banco e sincronização: um assunto por vez.

## Layout e UI/UX

- O agente `design` (`.claude/agents/design.md`) é o guardião do layout e do UI/UX. Só ele altera `design/prototype`, o
  canvas e o `core:designsystem`. As telas em `feature/*` são do agente `dev`, que segue o que o `design` definiu.
- Mudança visual ou de interação passa por ele antes de ser implementada, e ele confere o resultado depois.
- Toda alteração no protótipo é apresentada ao usuário, com as decisões e os motivos, e só é implementada depois que ele
  aprovar. Mudança de decisão no meio do caminho, inclusive por correção do review, pede nova aprovação.
- O protótipo e o canvas mostram sempre o app como ele é: mudança visual entra no app e no protótipo no mesmo PR, e o
  `design` confere isso antes de abri-lo.
- Precisou de componente, token ou ajuste no design system? Peça ao `design`, sem criar um equivalente na feature.
- O review de fim de sessão inclui a conferência dele quando alguma tela mudou.

## Documentação

Leia só o necessário: os arquivos de `docs/` têm linhas longas, uma por tópico. Liste os tópicos com
`grep -noE '^ *- \*\*[^*]+\*\*' docs/<arquivo>.md` e abra apenas a linha que interessa (`sed -n '<n>p'`).
"Seção N" e "§N" no texto se resolvem pela tabela abaixo. Seção nova recebe o próximo número livre e uma linha nela.

| Seção | Assunto | Arquivo |
|---|---|---|
| 1 a 9, 15 | Stack, módulos, source sets, plugins, Koin, navegação, MVI, recursos, criar feature | `docs/architecture.md` |
| 10 | Firebase e App Check | `docs/firebase-app-check.md` |
| 11 | Segundo plano e biometria | `docs/background-and-biometrics.md` |
| 12, 14 | Build de Android e iOS, assinatura e versão | `docs/build-and-signing.md` |
| 12 | Web, seus contornos e o Google na Web | `docs/web.md` |
| 13 | Testes e cobertura | `docs/testing.md` |
| 16, 17 | Checklist externo, CI/CD e publicação | `docs/ci-cd.md` |
| 18 | Contrato do BFF, hosts, cliente HTTP e erros | `docs/bff.md` |
| 18 | Login, sessão, Google e aceite dos termos | `docs/auth.md` |
| 19, 22 | Tokens e componentes do design system | `docs/design-system.md` |
| 20 | Regras financeiras | `docs/finance-domain.md` |
| 21 | Banco local, chave, recuperação, memória da Web | `docs/database.md` |
| 21 | Sincronização | `docs/sync.md` |
| 22 | Casco, abas, privacidade, tema e Ajustes | `docs/shell-and-settings.md` |
| 22 | Contas, instituições e categorias | `docs/accounts-and-categories.md` |
| 23 | Lançar | `docs/transaction-entry.md` |
| 24 | Extrato e detalhe do lançamento | `docs/ledger.md` |
| 25 | Lançamento por texto | `docs/quick-entry.md` |
| 26 | Início | `docs/home.md` |
| 27 | Exportar e importar | `docs/data-exchange.md` |
| 28 | Perfil e conta | `docs/profile.md` |
| 29 | Análises | `docs/insights.md` |
| 30 | Notificações locais | `docs/notifications.md` |
| | Protótipo das telas | `design/prototype/README.md` |
