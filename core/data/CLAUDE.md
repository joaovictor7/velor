# core:data

Implementa as portas do `core:domain`. Três partes:

- `commonMain`: DataStore, preferências, catálogo de instituições, cliente e disparos da sincronização (`sync`) e o
  armazenamento em memória (`memory`), usado só pela Web.
- `mobileMain`: portas financeiras sobre o Room, abertura do banco por usuário, worker de segundo plano.
- `src/databaseTest`: contratos do banco, compartilhados por `androidDeviceTest` e `iosTest`.

## Cuidados

- Banco e memória implementam as mesmas portas com a mesma semântica. Mudou um, mude o outro.
- Koin: casos de uso financeiros e sincronização em `coreDataFinanceModule` (comum); portas sobre o banco em
  `coreDataMobileModule`; as da Web no `coreDataPlatformModule` de `wasmJsMain`.
- Nunca segure o banco durante uma chamada de rede. Leia, chame e grave com o `StorageOwner` lido no início: a
  escrita é recusada se o usuário mudou.
- Toda sincronização passa por `SyncNowUseCase`, uma execução por vez. Não crie outro caminho nem outra trava.
- Os disparos reagem só à alta de `observePendingStamp`; reagir à queda ou à igualdade cria laço.
- Um valor desconhecido vindo do servidor vira `UpdateRequired`, sem gravar a página nem avançar o cursor.
- Banco ilegível nunca é apagado nem recriado sozinho; só `recoverUnreadable()`, com confirmação da pessoa.
- Na Web, o arquivo do DataStore precisa ficar abaixo de 4 KB, senão é gravado vazio. Nada que cresça vai para lá.
- `Firebase.initialize()` só é chamado em `FirebaseAvailabilityImpl`.

Detalhe: `docs/database.md`, `docs/sync.md`, `docs/background-and-biometrics.md`.
