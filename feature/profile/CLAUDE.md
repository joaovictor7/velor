# feature:profile

Nome, e-mail, senha, redefinição e exclusão da conta. A lógica está em `core:auth`.

- Conta só com Google esconde e-mail, senha e redefinição; a exclusão confirma num diálogo, sem senha.
- A exclusão roda em `NonCancellable`, com marcador por `userId`. Nunca identifique a conta pelo e-mail.
- `AuthError.AccountNotFound` não é `InvalidSession`; os dois têm tratamento diferente.

Detalhe: `docs/profile.md`.
