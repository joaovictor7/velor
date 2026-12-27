# Velor — Documentação Técnica do Projeto

> Velor é um app Kotlin Multiplatform com Compose Multiplatform para **Android**, **iOS** e **Web** (Kotlin/Wasm, beta). Toda a UI, a navegação, o estado e a camada de dados vivem em código comum; cada plataforma só traz o casco de entrada e as implementações que dependem do sistema.

## Índice

A documentação fica em `docs/`, um arquivo por assunto. A numeração das seções é a original: uma citação como
"seção 21" ou "§28" se resolve pela tabela. As seções 12, 18, 21 e 22 estão divididas em mais de um arquivo.

| Seção | Arquivo | Conteúdo |
|---|---|---|
| 1, 2, 3, 4, 5, 6, 7, 8, 9, 15 | [docs/architecture.md](docs/architecture.md) | Alvos, stack, módulos, source sets, plugins de convenção, Koin, navegação, MVI e analytics, recursos e o passo a passo de uma feature nova |
| 10 | [docs/firebase-app-check.md](docs/firebase-app-check.md) | Firebase condicional, NoOps, propriedades e App Check por plataforma |
| 11 | [docs/background-and-biometrics.md](docs/background-and-biometrics.md) | Agendador, worker de sincronização, biometria |
| 12, 14 | [docs/build-and-signing.md](docs/build-and-signing.md) | Comandos de Android e iOS, assinatura e versão |
| 12 | [docs/web.md](docs/web.md) | Build da Web, dados em memória, voltar do navegador, contornos do Safari e do teclado, Google na Web |
| 13 | [docs/testing.md](docs/testing.md) | Ferramentas, comandos, testes de tela e cobertura |
| 16, 17 | [docs/ci-cd.md](docs/ci-cd.md) | Checklist externo, workflows, versão, notas, trilhas, segredos, variáveis e publicação da Web |
| 18 | [docs/bff.md](docs/bff.md) | Contrato, credencial, host por ambiente, plugin do cliente e erros |
| 18 | [docs/auth.md](docs/auth.md) | Sessão, armazenamento, Google, aceite dos termos, gate de entrada e telas do login |
| 19, 22 | [docs/design-system.md](docs/design-system.md) | Tokens de dimensão, toast, formulários, campos, teclado, gráficos, folhas, esqueletos e demais componentes |
| 20 | [docs/finance-domain.md](docs/finance-domain.md) | Modelos, invariantes, séries, fatura, saldos, moedas e portas |
| 21 | [docs/database.md](docs/database.md) | Room, esquema, chave, abertura, recuperação, estado de sincronia, armazenamento em memória e migrações |
| 21 | [docs/sync.md](docs/sync.md) | Junção, envio, cursor, motor, disparos, estado e telas |
| 22 | [docs/shell-and-settings.md](docs/shell-and-settings.md) | Abas, foco, botão de lançar, estado do banco, privacidade, tema e Ajustes |
| 22 | [docs/accounts-and-categories.md](docs/accounts-and-categories.md) | Contas, catálogo de instituições, logos e categorias |
| 23 | [docs/transaction-entry.md](docs/transaction-entry.md) | Formulário de lançamento, séries, repetição e rascunho |
| 24 | [docs/ledger.md](docs/ledger.md) | Lista, filtros, mês, marcar pago, detalhe e folhas da série |
| 25 | [docs/quick-entry.md](docs/quick-entry.md) | Ordem dos reconhecedores, regras e vocabulário |
| 26 | [docs/home.md](docs/home.md) | Saldo, régua, livre por dia, ritmo e "A resolver" |
| 27 | [docs/data-exchange.md](docs/data-exchange.md) | Formato do zip e dos CSV, mesclagem, validação e telas |
| 28 | [docs/profile.md](docs/profile.md) | Nome, e-mail, senha e exclusão da conta |
| 29 | [docs/insights.md](docs/insights.md) | Períodos, variação, ranking, fluxo e detalhe da categoria |

Ao mudar um comportamento, atualize o arquivo do assunto. Uma seção nova recebe o próximo número livre e uma linha
nesta tabela.
