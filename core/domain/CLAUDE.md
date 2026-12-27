# core:domain

Kotlin puro em `commonMain`: sem banco, tela, HTTP ou plataforma. Pacote financeiro: `app.velor.core.domain.finance`.

- `model`: modelos e `FinanceError`. `validated()` normaliza e devolve `FinanceResult` tipado.
- `rule`: regras puras, quase todas extensões de `Ledger`. Procure aqui antes de escrever uma conta nova.
- `usecase`, `repository` (portas), `provider`, `sync` (junção e portas da sincronização) e `exchange` (CSV e zip).

## Regras que têm dono único

- O que conta no mês: `Ledger.countedEntries`, usada por Início, Extrato e Análises.
- Mês e vencimento de parcela: `countingMonth`, `dueDate` e `Ledger.isOverdue`, por causa da próxima fatura.
- Marcar pago ou pendente: `SettleEntryUseCase`. Ele recebe o estado desejado, nunca alterna.
- Como nasce a 1ª parcela: `planInstallmentStart`, chamada pela tela e pelo criador da série.
- Ícone de categoria: `resolveCategoryIcon`. Sigla sugerida: `suggestedSigla`.
- Saldo e resumos já separados por moeda: `Ledger`. A tela não soma.

## Cuidados

- O lançamento tem uma data só (`date`) e a marca `settled`. Parcela "na fatura" tem `settled` falso e ainda assim
  conta como paga: use `Ledger.isSettled`, não o campo.
- Exclusão é lógica, e `upsert` não traz linha excluída de volta. A volta é `restore`, e o desfazer de série é
  `SeriesWrite.inverse`.
- Total e início de uma compra parcelada são derivados das parcelas (`withInstallmentTotals`).
- Repetição mensal e anual seguem as mesmas regras (`SeriesKind.isRecurring`); só o intervalo muda.
- Campo novo num modelo passa por: banco, armazenamento em memória, sincronização, exportação e importação.
- `EnvironmentConfig` é gerado pelo plugin `velor.environment.config`; não edite `build/generated`.

Detalhe: `docs/finance-domain.md`, `docs/sync.md` (motor) e `docs/data-exchange.md` (CSV e zip).
