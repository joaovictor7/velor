# .github

- `ci.yml` valida PR e `main`; `beta.yml`, `web.yml` e `deploy.yml` são manuais; `release.yml` roda na tag `v*`.
- O check obrigatório é `CI OK`. Job pulado passa: hoje o de iOS está com `if: false`.
- PR que só muda `*.md` pula os jobs pesados.
- Segredo de distribuição fica nos environments `beta` e `production`, nunca no repositório, para PR não o enxergar.
- `deploy.yml` chama `beta.yml` e `web.yml`; mudar as entradas de um pede ajuste no outro.
- Beta e release publicam sempre production. O develop é só local.
- Versão, notas e valores de produção vêm de `.github/scripts` e do fastlane, não do Gradle.
- `setup-repo.sh` cria environments e a proteção da `main`.

Detalhe: `docs/ci-cd.md`.
