# feature:categories

Lista por fluxo e formulário de categoria, abertos por Ajustes. Também a tela Tags e o formulário de tag.

- "Outros" é protegida: não é excluída nem muda de fluxo, e fica no fim da lista.
- O fluxo só muda sem lançamentos nem séries (`FlowLocked`).
- Excluir não regrava lançamentos: `resolveCategory` os mostra em "Outros".
- O ícone vem só de `resolveCategoryIcon`. Chave desconhecida é preservada ao editar.
- Na interface, categoria usa `CategoryBadge`; `Sigla` é de conta.

Detalhe: `docs/accounts-and-categories.md`.
