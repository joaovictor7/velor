# feature:login

Boas-vindas, entrada, cadastro em 3 passos, verificação de e-mail, aceite dos termos, indisponível e servidor (dev).

- As telas **não** navegam para o destino depois do login: mudam o `AuthState`, e o `MainViewModel` decide.
- Ordem do gate: e-mail não verificado, aceite pendente, raiz.
- Todas usam `LoginLayout`. Erros: texto na tela ou toast por `Messenger<LoginMessage>`.
- Cancelar o login do Google não mostra erro.
- O resumo do último acesso nunca mostra saldo, valor nem nome da pessoa.

Detalhe: `docs/auth.md`.
