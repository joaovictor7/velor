# feature:transactions

Lançar (`ui/edit`), Extrato (`ui/ledger`), detalhe (`ui/detail`), folhas da série (`ui/series`) e o lançamento por
texto (`domain/quickentry`).

## Lançar

- Campo novo entra em `EntryForm`, em `EntryFormFactory`, em `toDraft` e no rascunho (`EntryDraft`).
- O rascunho vive no `SavedStateHandle`, nunca em disco. Salvar, descartar e fechar o apagam.
- Mudar a data nunca liga "já paguei" sozinho num lançamento existente.
- Em série, o tipo e a quantidade de parcelas não mudam. O alcance (`SeriesScope`: só esta, anteriores, próximas, todas)
  é do domínio, escolhido no próprio formulário; a tela usa `shownForm` para o que está desabilitado.

## Extrato

- `LedgerTabNavKey` (aba) e `LedgerNavKey` (tela cheia) usam o mesmo ViewModel e a mesma tela.
- A rolagem é pedida por `ScrollRequest(id, alvo)`; o ViewModel guarda o último `id` atendido
  (`LedgerUiState.scrollHandled`, avisado pelo intent `ScrollHandled`), para voltar do detalhe não mexer na posição.
- O espaço entre dias é padding do último item, não um item da lista: item extra desloca os índices da rolagem.
- Linha de lançamento sempre por `LedgerEntryFactory`.

## Lançamento por texto

- `InterpretQuickEntryUseCase` é puro. A ordem é fixa: parcelas, data, valor, contas, tipo, descrição, categoria.
- Na dúvida sobre dinheiro, tipo ou parcelas: aviso ou campo vazio, nunca palpite calado.
- Corrija a regra geral, não a frase. Palavra nova entra em `PortugueseQuickEntryVocabulary.kt`.

Testes de tela: `./gradlew :feature:transactions:wasmJsBrowserTest`.

Detalhe: `docs/transaction-entry.md`, `docs/ledger.md`, `docs/quick-entry.md`.
