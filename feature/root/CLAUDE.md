# feature:root

Casco do app logado: abas, botão de lançar e estado do banco.

- São quatro lugares fixos (`RootTabSlot`), e cada um precisa de um `RootFeatureNavGraph`; faltando um, o casco falha.
- A pilha do casco guarda só raízes de aba (`RootTabNavigator`). Tela cheia vai na pilha principal.
- O casco não conhece as features: a tela de lançar vem de `launchNavKey(kind)`.
- `recoverUnreadable()` só depois de confirmação explícita da pessoa.
- A cada `Ready`, a semeadura das categorias e o completador de repetições rodam de novo; os dois são idempotentes.

Detalhe: `docs/shell-and-settings.md`.
