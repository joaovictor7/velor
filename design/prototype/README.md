# Protótipo de layout do Velor

Fonte do protótipo interativo das telas do app (v1). Esta pasta é a referência: as mudanças
de layout são feitas aqui e depois levadas ao canvas.

## Estrutura

- `canvas.json`: página, seção, posição e título de cada quadro no canvas (ver Organização).
- `App.dc.html`: o protótipo inteiro. As telas, o estado e as regras de produto ficam neste
  arquivo. A propriedade `start` escolhe a tela inicial (por exemplo `login`, `extrato` ou
  `parcelado`), e `dark` e `palette` definem o tema.
- `AppEscuro.dc.html` e os demais quadros de 390 × 844: atalhos que abrem o `App` já numa tela
  específica, com `start` definido.
- `Main.dc.html` e `Navegacao.dc.html`: estudos de paleta e de navegação. As opções escolhidas
  estão marcadas.

## Organização do canvas

- **Páginas:** Celular, Web e tablet, e Fundamentos (paletas, ícones, estudo de navegação e o
  `Web.dc.html`, base dos quadros web).
- **Seções:** seguem o caminho no app e têm o mesmo número no celular e na web: 1 Acesso,
  2 Boas-vindas, 3 Início, 4 Extrato, 5 Lançar, 6 Análises, 7 Contas, 8 Ajustes, 9 Perfil.
  As boas-vindas só têm quadros no celular, por isso a web pula o 2.
- **Dentro da seção:** primeiro a tela principal, depois as telas que saem dela, e os estados
  (escuro, carregando, tablet) por último, ou logo depois da tela a que pertencem.
- **Título:** `Tela` ou `Tela · estado`, sem repetir o nome da página.
- **Quadro novo:** entra na seção do assunto, não no fim do canvas. Espaço de 80 entre quadros,
  80 de margem na seção e 160 entre seções.

## Conceito

- Livro-razão: números em Spline Sans Mono, textos em Schibsted Grotesk, linhas finas no lugar
  de cartões com sombra. Categorias usam ícone; contas usam o logo do
  banco, do catálogo de instituições, e a sigla sobre fundo neutro quando não há logo.
- **Situação com símbolo:** relógio (a pagar, a receber), cartão (na fatura), alerta (vencida) e check
  (pago). Âmbar é para hoje; vermelho só para o que venceu e para excluir. Um círculo vazio na linha
  marca como pago. Repetição é um símbolo; parcela é uma barra pequena com 4/10.
- **Editar lançamento:** tudo do próprio lançamento muda, pago ou não. Em série, uma folha pergunta "Só esta" ou "Esta e
  as próximas" e mostra quais mudam; as já pagas só mudam em "Só esta". O formulário mostra a posição da parcela e o total
  da compra, que vira a nova soma. Quantidade de parcelas e tipo são da compra e não mudam.
- Lançamento avulso tem "Repetir" no mesmo lugar do lançamento novo e, ao virar parcelado, passa a ser a 1ª parcela. No
  ajuste de saldo mudam valor, data e descrição; a conta fica apagada.
- **Escolher mês:** tocar no nome do mês abre o ano com os 12 meses (folha no celular, janela junto do botão na web). O mês
  aberto fica preenchido e o atual, contornado. Fora do mês atual aparece o botão para voltar. As setas continuam iguais.
- **Livre por dia:** o cartão diz só "por 14 dias". Ao tocar, uma folha (no computador, uma janela) mostra a conta: o que
  entrou, falta receber, saiu e falta pagar no mês, a sobra prevista e a divisão pelos dias, contando hoje. O saldo das
  contas não entra.
- **Ritmo do mês:** o livre por dia é comparado com o gasto médio por dia até hoje (gasto do mês
  dividido pelos dias já passados, contando hoje; não por 31). Igual ou maior é
  "Tranquilo", a partir da metade é "Atenção" e abaixo disso é "Apertado". Some com os valores ocultos.
- **Comparação com o mês anterior:** triângulo com a porcentagem e um traço na barra, no ponto do mês
  anterior. Gasto que sobe é laranja, que cai é verde. Com filtro ativo, a comparação some.
- **Contas:** a barra mostra o peso da conta no total e o triângulo mostra quanto o saldo muda até o
  fim do mês. Cada tipo de conta tem um ícone. O peso conta só os saldos positivos, para não passar
  de 100% quando há conta negativa.
- **Valores ocultos:** além dos números, somem as proporções (barras vazias, régua do mês sem
  altura, sem porcentagem do total) e a direção das variações em dinheiro (sem triângulo, em tom neutro).
- **Configuração inicial:** bancos em grade com logo, e um calendário pequeno mostra a diferença entre
  as duas formas de pagar parcelas. O texto digitado vira etiquetas com símbolo (valor, categoria,
  conta, data).
- **Ajustes:** cada linha tem ícone, e texto de apoio só onde o nome não basta. A sigla da conta só
  aparece quando o banco não tem logo.
- Azul-tinta (`#0B2545`) como cor principal, com tema claro e escuro.
- Tipo de movimento tem símbolo e cor fixos (`typeIcons`, `tin`, `tout`, `ttr`): entrada é seta
  para baixo num círculo, verde; saída é seta para cima, laranja; transferência são duas setas,
  azul. A cor do tipo aparece no Lançar e nos totais. Nas listas, gastos ficam neutros e só as
  entradas são coloridas. Variação de gasto usa triângulo, nunca a seta do tipo. Vermelho fica para
  vencido e excluir.
- Lançar numa tela só: tipo, valor, categorias mais usadas, conta, data, descrição, opções e
  teclado. A categoria sugerida ou escolhida em "Todas" vem para a frente; tocar num ícone não muda
  a ordem. Com o teclado numérico aberto, o valor fica sempre visível e o resto rola entre ele e o
  teclado. Quando a altura que sobra é pouca (tela baixa ou celular deitado), o teclado vem logo abaixo
  do valor, antes das categorias, e o conteúdo todo rola. Quem decide é a altura que sobra, não o
  tamanho da tela. Com data futura, a tela diz que o lançamento fica pendente também com o teclado
  aberto. Com o teclado do sistema aberto (descrição), em qualquer tamanho de tela ficam só o valor, a
  descrição e Salvar. O protótipo não desenha o teclado do sistema nem a versão de tela baixa.
- Parcelas se escolhem numa lista de 2× a 99×, sem digitar. Cada linha mostra o valor da parcela, ou o
  total quando o valor digitado é o da parcela.
- **Fechamento da fatura:** um dia do mês na conta, opcional e só para compras parceladas. O calendário pinta os dias
  cuja compra entra na fatura do mês, até a véspera; compra no próprio dia do fechamento já vai para a próxima. É uma
  previsão: em mês curto vale o último dia. Conta que já usava as parcelas no
  dia 1 continua igual, com o mesmo selo, até a pessoa escolher um dia. Nada cobra o preenchimento, e conta sem fatura
  não tem selo.
- No Extrato, tocar no check de um item pago o devolve para pendente, com Desfazer. Ajuste de saldo não mostra check.
- Ao lançar, a data muda no próprio campo: cada seta anda um dia ("Ontem", "Hoje", "Amanhã" ou "Seg, 28/12") e tocar na
  data abre direto o calendário. Não há folha só para escolher entre hoje, ontem e outra data.
- Parcelas seguem a mesma ideia: "−" e "+" ao lado de "10×"; tocar no número abre a lista inteira.
- Conta, De e Para continuam na folha, porque podem ser muitas.
- Ao parcelar, o interruptor "Primeira parcela nesta fatura" já vem ligado ou desligado conforme o dia da compra e o
  fechamento; mudar conta ou data recalcula. Desligado, a data não muda, mas cada parcela só conta no mês seguinte.
- Parcela da próxima fatura fica no Extrato na data dela, apagada e com o selo "fatura de jan". Não entra nas somas nem em
  "A resolver" até o mês da fatura e nunca se paga sozinha: a pessoa marca como paga.
  Depois de paga, conta no mês da fatura; no mês da compra continua apagada, com o mesmo selo e o visto verde.
- No mês da fatura, essas parcelas vêm num grupo no topo do Extrato, "Compras de novembro", com o total à direita, a data
  da compra ("28 nov") na linha de apoio (no celular, no lugar da categoria, que o ícone já mostra), o valor normal e o
  círculo de pagar.
- No detalhe da parcela, as setas trocam só a fatura desta e das próximas, com Desfazer; a data não muda. A seta sem
  destino fica apagada.
- **Várias moedas, sem conversão:** o app nunca soma moedas diferentes. Os totais usam só a moeda principal
  (em Ajustes). Em Contas, cada outra moeda tem o seu grupo, com o total quando há mais de uma conta; no Início
  aparece uma etiqueta por moeda com "fora do total"; nas Análises, "Só contas em R$". Quem só tem contas na
  moeda principal não vê nada disso. Símbolos: R$, US$, €, £, C$, A$, CHF e AR$.
- A moeda é escolhida ao criar a conta e ganha um cadeado, com o motivo escrito embaixo, depois do primeiro lançamento,
  mesmo que ele seja excluído. No Extrato, o total
  do dia mostra cada moeda em separado.
- Transferência entre moedas pede dois valores: o que saiu, no topo, e "Entrou em Wise", logo abaixo das contas.
- Transferência mostra o saldo de hoje e o de depois nas duas contas. Se ela for pendente ou futura,
  uma linha com relógio diz quando os saldos mudam e o valor de depois fica em tom neutro. Conta
  ainda não escolhida aparece como "Escolher conta".
- Navegação em régua central: Início · Extrato · [+] · Análises · Contas.
- **Análises por categoria:** a barra é a parte de cada categoria no total do período e bate com a porcentagem ao lado
  do nome; o traço é o gasto do período anterior na mesma escala. Abaixo do total, uma linha diz o que a variação
  compara ("Variação de 1 a 18 de dez contra 1 a 18 de nov."). Sem gastos no período anterior, essa linha vira
  "Sem gastos de 1 a 18 de nov para comparar." e somem variação, traços e "O que mudou"; uma categoria sem gasto
  antes mostra "nada antes". Gasto já pago com data depois de hoje entra no total, fora da variação, com o aviso
  "O total inclui R$ … já pagos com data depois de hoje."
