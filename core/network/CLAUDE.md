# core:network

Cliente Ktor do BFF. Rotas, headers, DTOs e códigos de erro vêm do contrato `app.velor:contract` (versão em
`velorContract`, no catálogo); não crie equivalentes aqui.

- `BffClient` leva o Bearer; `BffPublicClient` não leva credencial (login, cadastro, refresh, redefinição). A separação
  evita dependência circular com o `SessionManager`.
- O `BffPlugin` já cuida de base URL, `X-Request-Id`, `X-Velor-Client`, App Check e da repetição única em
  `TOKEN_EXPIRED` e `APP_CHECK_FAILED`. Não repita isso na chamada.
- O log só registra método, caminho sem query e status. O corpo só sai para as rotas de `LOGGED_BODY_PATHS`.
- Falha sem rede é `ApiError.Network`; com rede e servidor mudo, `ApiError.ServerUnreachable`. A tela traduz pelo
  `code`, nunca pelo `message` do servidor.
- `ApiError` não é `Exception`: um `catch (e: Exception)` não o captura.
- "Could not find app.velor:contract" é credencial do GitHub Packages ausente (`gpr.user` e `gpr.key` em
  `~/.gradle/gradle.properties`), não erro de versão.

Detalhe: `docs/bff.md`.
