# core:auth

Login pelo BFF; o SDK do Firebase Auth não é usado.

- `SessionManager` é o dono da sessão: um refresh por vez (`Mutex`) e `AuthState` como única fonte de verdade.
- Só `INVALID_REFRESH_TOKEN` e conta inexistente encerram a sessão. Falha de rede ou do servidor não desloga.
- Um `SessionEvent` só derruba a sessão se o token recusado ainda for o atual; preserve essa comparação.
- O que segue uma autenticação roda em `NonCancellable`: a mudança do `AuthState` destrói a tela que a iniciou.
- Refresh token: Keystore no Android, Keychain no iOS, cookie HttpOnly na Web (o app nunca o vê).
- Erros saem como `AuthError`. `toString` de credencial nunca mostra o token.
- Na Web, sair sem rede, outra aba e restauração com falha passageira têm regra própria em `wasmJsMain`; leia o item
  "Sessão na Web" antes de mexer.

Exclusão da conta e trocas de senha e e-mail: `docs/profile.md`. O resto: `docs/auth.md`.
