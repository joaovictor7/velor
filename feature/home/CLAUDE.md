# feature:home

Aba Início. Só apresenta o que o `Ledger` calcula: saldo, resumo do mês, livre por dia, ritmo, régua e "A resolver".

- O recorte de "Saiu" é o mesmo de Análises (`Ledger.countedEntries`); os dois números precisam bater.
- Os valores são só da moeda principal; contas em outras moedas aparecem à parte.
- Duas colunas só em `WindowWidthClass.Expanded`, com as mesmas funções de seção e uma rolagem só.
- O atalho de Ajustes aparece no cabeçalho apenas no compacto.
- O olho grava `AppPreferencesRepository.setHideValues`, a mesma preferência de Ajustes.

Detalhe: `docs/home.md`.
