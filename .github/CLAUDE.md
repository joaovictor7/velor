# .github

- `ci.yml` valida PR e `main`; `deploy.yml`, manual, é o único que publica (web, Android e iOS).
- O check obrigatório é `CI OK`. Job pulado passa: hoje o de iOS está com `if: false`.
- PR que só muda `*.md` pula os jobs pesados.
- Segredo de distribuição fica no environment `beta`, nunca no repositório, para PR não o enxergar. O `production` só dá a
  aprovação da web.
- `release-notes.py` acha a última entrega pelo nome do job do Android no `deploy.yml`: não o renomeie.
- O Deploy publica sempre production. O develop é só local.
- Versão, notas e valores de produção vêm de `.github/scripts` e do fastlane, não do Gradle.
- `setup-repo.sh` cria environments e a proteção da `main`.

Detalhe: `docs/ci-cd.md`.
