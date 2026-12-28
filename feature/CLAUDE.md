# feature

Uma feature nunca importa outra. Para conversar com o resto do app:

- navegar: `NavKey` em `core:router`;
- trocar de aba: `LocalTabSelector`;
- pôr uma linha em Ajustes: `SettingsEntryProvider`;
- avisar depois que a tela fecha: `Messenger<XMessage>`, ligado ao `ToastCenter`.

## Estrutura

`analytic/`, `di/`, `navigation/`, `presentation/{mapper,message,ui/<tela>/viewmodel}`.

- `XUiState` é `data class` imutável. `XIntent` é `sealed interface`, e cada caso chama um método do
  `XIntentReceiver`. `XViewModel` estende `BaseViewModel`.
- A tela não guarda estado de negócio: recebe `uiState`, `uiEvent` e `onExecuteIntent`. O `koinViewModel()` fica no
  `NavGraph`.

## Armadilhas

- Registre cada `NavKey` em `registerEntries()` **e** em `registerNavKeys()`. Sem o segundo, a falha só aparece ao
  salvar o estado (rotação ou morte do processo).
- Raiz de aba faz bind **só** como `RootFeatureNavGraph`; tela cheia, só como `NavGraph`. Os dois com `named(...)`.
- Módulo novo entra em `settings.gradle.kts`, em `sharedModules` e em `shared/build.gradle.kts`.
- O catálogo de instituições entra no `combine` já com valor vazio: a tela nunca espera por ele.
- Em formulário, falha na leitura contínua vira aviso único. Trocar para a tela de erro perderia o que foi digitado.
- Mostrar só o que o `Ledger` calcula. Totais usam a moeda principal; as outras aparecem à parte.
- Estados a cobrir: carregando (esqueleto com a forma do conteúdo), erro com "Tentar de novo", vazio e valores ocultos.
- Largura: decida por `WindowWidthClass` ou pelo espaço disponível, com os componentes que já fazem isso
  (`ListDetailLayout`, `AdaptiveSheet`).
- Teste de ViewModel estende `BaseTest` e usa os fakes de `core:testing`. Mokkery só simula interfaces e classes abertas.

Passo a passo de uma feature nova: seção 15 em `docs/architecture.md`.
