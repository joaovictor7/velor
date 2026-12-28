# core:database

Room 3 em `mobileMain`; na Web o módulo compila vazio. Só o `core:data` depende dele.

- Sem chave estrangeira, e saldo nunca é gravado. Datas em texto `AAAA-MM-DD`, instantes em milissegundos UTC, enums
  pela chave estável, dinheiro em centavos.
- Toda gravação local marca a linha como pendente (`pending_seq`). Só `upsertFromServer` grava sem marcar.
- `pending_seq` é contador, não booleano: a confirmação só o zera se a linha não mudou desde a leitura.
- `upsert` preserva `version` e `deleted_at`; a exclusão é lógica (`softDelete`).
- Android cifra com SQLCipher; iOS usa a proteção de arquivo do sistema.
- O banco está na versão 1. Depois do lançamento, toda mudança de esquema sobe a versão e traz migração com teste;
  `fallbackToDestructiveMigration` é proibido.

```bash
./gradlew :core:database:iosSimulatorArm64Test
./gradlew :core:database:connectedAndroidDeviceTest   # precisa de emulador
```

Detalhe: `docs/database.md`.
