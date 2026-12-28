# core:designsystem

Tema, tokens e componentes. Antes de criar um componente, procure em `component/*`: quase todo padrão já existe.

Quem altera este módulo é o agente `design`; os testes são do agente `test`.

## Tokens

- `VelorTheme.spacing`, `sizing`, `radius`, `stroke`, `elevation` e `opacity`. Escolha pela função, não pelo número.
- Se nenhum token serve, a escala muda, não a tela. Exceções com `dp` literal: pontos de corte de largura, colunas da
  tabela do Extrato, placeholders de esqueleto e `@Preview`.
- Componente não define espaço externo. O espaço do cabeçalho é só do `ContentContainer(header = ...)`.

## Componentes

- Recebem textos e valores prontos e devolvem eventos; regra financeira fica no `core:domain`.
- Cores: entrada verde, saída laranja, transferência azul; vermelho só para vencido e excluir, âmbar para hoje.
- Valor em dinheiro passa por `MoneyText`. Descrição falada ou rótulo com valor respeita `LocalPrivacy`.
- Animação respeita `LocalReduceMotion`.
- Alvo de toque mínimo: `sizing.controlMd` (48 dp).
- Campo de texto: a caixa das letras é só aparência (`OutputTransformation`); quem grava aplica a regra. Mudar o texto
  durante a composição do teclado duplica letras na Web.
- Campo de valor: os dígitos entram sempre pela direita (`AmountInputTransformation`).
- Lista longa em `AdaptiveSheet`: `scrollable = false` e `Modifier.weight(1f, fill = false)`, sem altura fixa.
- Mudou um componente que tem esqueleto, ajuste o esqueleto: os dois têm as mesmas medidas.

Testes de tela em `src/wasmJsTest` (`*UiTest.kt`): espere o nó com `awaitNode`, porque os textos carregam depois.

Detalhe: `docs/design-system.md`.
