# Protótipo de layout do Velor

Fonte do protótipo interativo das telas do app (v1). Esta pasta é a referência: as mudanças
de layout são feitas aqui e depois levadas ao canvas.

## Estrutura

- `canvas.json`: posição e título de cada quadro no canvas.
- `App.dc.html`: o protótipo inteiro. As telas, o estado e as regras de produto ficam neste
  arquivo. A propriedade `start` escolhe a tela inicial (por exemplo `login`, `extrato` ou
  `parcelado`), e `dark` e `palette` definem o tema.
- `AppEscuro.dc.html` e os demais quadros de 390 × 844: atalhos que abrem o `App` já numa tela
  específica, com `start` definido.
- `Main.dc.html` e `Navegacao.dc.html`: estudos de paleta e de navegação. As opções escolhidas
  estão marcadas.

## Conceito

- Livro-razão: números em Spline Sans Mono, textos em Schibsted Grotesk, linhas finas no lugar
  de cartões com sombra e siglas de duas letras para as categorias.
- Azul-tinta (`#0B2545`) como cor principal, com tema claro e escuro.
- Gastos em cor neutra; só as entradas são coloridas.
- Navegação em régua central: Início · Extrato · [+] · Análises · Contas.
