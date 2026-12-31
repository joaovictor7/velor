# webApp

Entrada Kotlin/Wasm. Só online: os dados financeiros ficam na memória da aba.

```bash
./gradlew :webApp:wasmJsBrowserDevelopmentRun -Pvelor.env=develop       # http://localhost:8082
./gradlew :webApp:wasmJsBrowserDistribution -Pvelor.env=production
```

- O Compose monta em `<div id="app">`, nunca no `body`, onde fica o elemento do reCAPTCHA.
- A porta 8082 é fixa: está nas origens do Google e no CORS do BFF.
- `navigator.onLine` mente em alguns navegadores: só classifica uma chamada que já falhou.
- Não há fontes de reserva: emoji e outros alfabetos aparecem como quadrados.
- Contornos temporários, com a condição de remoção em `docs/web.md`: `webpack.config.d/safari-tail-call.js`, só na build
  de produção, `keyboard-flicker.js` e `NoExtraListItems`, no `Main.kt`. O servidor de desenvolvimento não tem o
  contorno do Safari.
- `firebase.json` define cache, CSP e o repasse ao BFF. Script novo na página precisa respeitar a CSP.

Detalhe: `docs/web.md`; publicação em `docs/ci-cd.md`, "Web em produção".
