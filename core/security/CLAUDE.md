# core:security

Biometria, credencial do Google, App Check e, só no Android, o `CipherProvider`.

- App Check falha aberto: sem token, a chamada segue sem o header. Não transforme a falha em bloqueio.
- No iOS, a fábrica do App Check precisa existir antes de o Firebase iniciar; a ordem vem de
  `FirebasePreconfiguration`. Não chame `FirebaseApp.configure()`.
- Sessão e chave do banco usam aliases diferentes no Keystore; não os unifique.
- O nonce enviado ao Google é o SHA-256 (`GoogleNonce.hashed`); ao BFF vai o bruto.
- Na Web, o token do Google só vem do botão oficial (`GoogleOfficialButton`), um elemento HTML sempre acima do canvas.
- Mudou uma dependência SwiftPM daqui, rode `:shared:integrateLinkagePackage` (comando em `iosApp/CLAUDE.md`).

Detalhe: `docs/firebase-app-check.md`, `docs/background-and-biometrics.md` e, para o Google, `docs/auth.md` e
`docs/web.md`.
