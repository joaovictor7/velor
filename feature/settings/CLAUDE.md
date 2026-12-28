# feature:settings

Ajustes, Sincronização e exportar e importar dados.

- Linhas de outras features chegam por `SettingsEntryProvider`, ordenadas por `order`. Ajustes não as conhece.
- O valor de uma preferência vem sempre de `observe()`, nunca otimista: se a gravação falha, o anterior continua.
- Com `FinanceStorage.keepsDataOnDevice` falso (Web), use os textos `*_web`.
- Sair com pendências enviáveis abre `SignOutPrompt`; "Sincronizar e sair" só sai se nada foi recusado.
- Exportar e importar: formato e mesclagem são do domínio (`finance.exchange`). Importar nunca apaga o que falta no
  arquivo, e troca de usuário descarta arquivo e prévia.

Detalhe: `docs/shell-and-settings.md`, `docs/sync.md`, `docs/data-exchange.md`.
