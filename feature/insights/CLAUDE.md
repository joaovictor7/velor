# feature:insights

Aba Análises, a mesma tela com voltar, o detalhe da categoria e o relatório da tag. Não confundir com `core:analytic` (telemetria).

- As contas estão em `finance.rule` (`Insights.kt`). O que conta no mês é `Ledger.countedEntries`, a mesma regra da
  Início e do Extrato.
- O controle de mês não passa do mês atual. Um período que chega a hoje ainda conta o que está datado até o fim do
  mês; o corte é do domínio, não filtre por data na tela.
- Variação sem gasto anterior é "novo", nunca infinito. A comparação usa só o que tem data até hoje, dos dois lados.
- Em `Expanded` não há abas: ranking à esquerda, fluxo e categoria à direita.
- Com valores ocultos, nenhuma frase nem descrição de gráfico leva valor.

Detalhe: `docs/insights.md`.
