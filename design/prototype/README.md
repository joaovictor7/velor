# Protótipo de layout do Velor

Fonte do protótipo interativo das telas do app (v1). Esta pasta é a referência: as mudanças
de layout são feitas aqui e depois levadas ao canvas.

## Estrutura

- `canvas.json`: página, seção, posição e título de cada quadro no canvas (ver Organização).
- `App.dc.html`: o protótipo inteiro. As telas, o estado e as regras de produto ficam neste
  arquivo. A propriedade `start` escolhe a tela inicial (por exemplo `login`, `extrato` ou
  `parcelado`), e `dark` e `palette` definem o tema. `w` e `h` mudam o tamanho do aparelho, e `web`
  mostra a web aberta no celular. No `Web.dc.html`, `layout` em `medium` é o app em tablet.
- `AppEscuro.dc.html` e os demais quadros de 390 × 844: atalhos que abrem o `App` já numa tela
  específica, com `start` definido.
- `WebAbertura.dc.html`: base dos quadros da abertura da web, fora do `App`. `dark`, `w` e `h` definem o tema e o tamanho.
- `Main.dc.html` e `Navegacao.dc.html`: estudos de paleta e de navegação. As opções escolhidas
  estão marcadas.

## Organização do canvas

- **Páginas:** Celular, Web e tablet, e Fundamentos (paletas, ícones, estudo de navegação e o
  `Web.dc.html`, base dos quadros web).
- **Seções:** seguem o caminho no app e têm o mesmo número no celular e na web: 1 Acesso,
  2 Primeiro uso, 3 Início, 4 Extrato, 5 Lançar, 6 Análises, 7 Contas, 8 Ajustes, 9 Perfil.
  O primeiro uso só tem quadro no celular, por isso a web pula o 2. Sem contas, o Início mostra "Nenhuma conta ainda" e o
  botão "Nova conta".
- **Dentro da seção:** primeiro a tela principal, depois as telas que saem dela, e os estados
  (escuro, carregando, tablet) por último, ou logo depois da tela a que pertencem.
- **Título:** `Tela` ou `Tela · estado`, sem repetir o nome da página.
- **Quadro novo:** entra na seção do assunto, não no fim do canvas. Espaço de 80 entre quadros,
  80 de margem na seção e 160 entre seções.

## Conceito

- Livro-razão: números em Spline Sans Mono, textos em Schibsted Grotesk, linhas finas no lugar
  de cartões com sombra. Categorias usam ícone; contas usam o logo do
  banco, do catálogo de instituições, e a sigla sobre fundo neutro quando não há logo.
- **Situação com símbolo:** relógio (a pagar, a receber), cartão (na fatura e, em cinza, a parcela da fatura ainda a
  pagar), alerta (vencido) e check (pago). Âmbar é para hoje; vermelho só para o que venceu e para excluir. Um círculo
  vazio na linha marca como pago e, nos lançamentos futuros, é mais fino; o check cheio desmarca. A partir da data
  dela, a parcela na fatura conta como paga e tem o mesmo check: desmarcada, sai da fatura e fica pendente. Antes,
  está a pagar (ver "Parcela na fatura"). Pagar um lançamento futuro o leva para hoje, e Desfazer devolve a data; uma
  parcela mantém a data. Ao pagar um vencido, o app pergunta quando foi: na data dele, que não muda, ou hoje, e o
  lançamento passa para hoje. Parcela vencida não pergunta. Repetição é um símbolo; parcela é o número, "4/10", numa
  etiqueta com fundo, sempre no começo da linha de baixo: fica no mesmo lugar em todas as linhas e se acha descendo o
  olho. Se faltar espaço, a categoria é cortada, não a etiqueta. No detalhe da categoria, que tem uma linha só, ela
  vem depois do nome. A barra com todas as parcelas fica no detalhe do lançamento.
- **Trocar de mês:** no celular, título, mês e busca ficam fixos ao rolar o Extrato. Deslizar a lista troca o mês: para a
  direita, o anterior; para a esquerda, o próximo. Só a lista acompanha o dedo, e o mês vizinho aparece no espaço aberto,
  preenchido quando já dá para soltar. O gesto não começa nas bordas da tela, que são do voltar do sistema, e fica
  desligado na busca e em "A resolver". Ao chegar ao mês atual, a lista abre em hoje; nos outros, no topo. As setas e o
  calendário continuam. Com movimento reduzido, a troca é sem deslize.
- **Trocar de mês nas Análises:** o mesmo gesto do Extrato, com a mesma distância, a mesma dica do mês vizinho e as mesmas
  bordas (na tela com botão de voltar, a margem sem gesto nas laterais é o dobro). Vale em Categorias, no período de um
  mês. Pode começar em qualquer ponto da tela, mas só os números e a lista do mês acompanham o dedo; título, mês, filtros,
  abas e o aviso "Só contas em R$", que fica abaixo delas, não se movem para o lado e continuam rolando com a página.
  Trocar de mês volta ao topo. No mês atual, arrastar para a esquerda não move nada nem mostra dica, como a seta apagada:
  um espaço aberto ali sugeriria um mês que não existe. Desligado no Fluxo, em "Últimos 3 meses", "Este ano" e "Escolher
  datas", na janela larga em duas colunas, carregando e com erro. O arrasto nunca abre a categoria em que começou.
- **Busca no Extrato:** procura em todos os meses. Primeiro vem o que já aconteceu, do mais novo para o mais antigo, com a
  quantidade e o total na linha de cima. O que está por vir fica recolhido em "Por vir", com quantidade e total, e só
  abre sozinho quando não há nada antes. O resumo do mês e o seletor somem, e o botão da busca vira X.
- **"A resolver":** do mais antigo para o mais novo, com o vencido em cima, até o fim do mês atual.
- **Filtros do Extrato:** ficam logo abaixo do título e fixos com ele ao rolar. O resumo do mês vem depois e rola com a
  lista. Na tabela da web, o resumo fica parado acima dela.
- **Janela larga:** no computador (a partir de 1200 de largura), Início e Análises usam duas colunas; no tablet, uma. O
  conteúdo para de crescer em 1120 e fica no centro. No Início, "A resolver", o maior gasto e Contas ficam à direita.
  Nas Análises, as colunas rolam separadas, com título e filtros fixos; escolher uma categoria mostra os lançamentos
  dela à direita, e "Ver categoria", ao lado do título, abre a tela completa. No Extrato, o detalhe do lançamento abre ao lado da
  lista, sem escurecer, e clicar em outra linha troca o conteúdo. Marcar ou desmarcar como pago mantém o
  detalhe aberto e atualizado; ele fecha ao excluir ou quando o lançamento sai da lista. Onde não cabe ao lado, abre
  como folha. Se a tabela ficar estreita com o detalhe aberto, ela vira a lista do celular (o protótipo não faz a troca).
- **Web com o visual do celular:** os blocos são os mesmos do celular, sem cartões em volta e sem busca fixa no topo. Só
  Contas e a tabela do Extrato têm fundo próprio. O menu lateral tem Lançar, as quatro telas e Ajustes; ocultar valores
  fica no olho do Início. Lançar, Ajustes, Perfil e os formulários abrem em página própria, sem o menu, numa coluna de
  480 no centro. As escolhas (conta, data, categoria, repetição, moeda) abrem numa folha à direita. Detalhe da conta,
  detalhe da categoria, filtros, categorias, tags, relatório da tag e sincronização são iguais aos do celular e só estão
  desenhados lá.
- **Manter conectado:** só na web, nas boas-vindas, em Entrar e na senha do cadastro, logo acima do botão principal.
  É uma caixa de seleção, não uma chave: a escolha só vale ao entrar, e a linha não pode competir com o botão. A caixa é
  quadrada, na cor principal, a mesma dos filtros de Análises; o check redondo e verde é o de pago. O aviso de
  computador compartilhado fica embaixo do texto, e a linha inteira é clicável. Vem desmarcada, a escolha vale para as
  três telas e volta a desmarcada depois de cada login. No app, a caixa fica desabilitada durante o login (o protótipo
  não simula a espera).
- **Login no celular rola inteiro:** faixa azul, formulário e botões rolam juntos, em todas as telas de acesso, sem o
  efeito elástico. Só uma tira azul atrás da barra de status fica fixa, para os ícones claros não ficarem sobre fundo
  claro; na web não há essa tira. Quando tudo cabe, nada rola. Nas boas-vindas, na confirmação do e-mail e nos termos,
  os botões ficam embaixo. Nas boas-vindas, são 5 lançamentos e o gráfico em qualquer largura: como a página rola
  inteira, em tela baixa os botões que não couberem aparecem ao rolar. Em janela larga, a coluna azul fica parada e só o
  formulário rola. Quadros: `LoginPequeno` (360 × 640) e `LoginWebCelular` (375 × 560, com "Manter conectado").
- **Abertura da web:** a página abre com a marca no centro, sobre o fundo do tema do sistema, com o mesmo desenho, as
  mesmas cores e quase o mesmo tamanho da abertura do Android (96 × 128), sem nome, texto ou barra de progresso. O
  esqueleto da tela é o único "carregando". Depois de 4 s, só a barra verde da marca clareia e volta, devagar, para a
  espera longa não parecer travada; com movimento reduzido, nada se mexe. A marca sai de uma vez, sem animação, quando a
  primeira tela está desenhada. Quadros: `WebAbertura`, `WebAberturaEscuro` e `AberturaWebCelular`.
- **Teclado no computador:** N abre Lançar em Saída, 1 a 4 trocam de tela e Esc fecha o que está aberto. No Extrato e nas
  Análises, ← abre o mês anterior e → o próximo, em qualquer largura da web, sempre que as setas do mês estão na tela: a
  troca é direta, sem deslize, uma por toque, mesmo segurando a tecla. Não valem com Ctrl, Alt, Shift ou Command, nem com
  um campo em edição ou algo aberto por cima; nas Análises, → não passa do mês atual. Nos apps de celular nada muda. Só a
  partir de 1200 de largura, o formulário abre com o cursor no primeiro campo e Enter salva. Com sugestão do texto
  rápido pendente, o primeiro Enter aplica e o segundo salva.
- **Voltar do sistema:** com a busca aberta, fecha a busca; no Extrato, em Análises e em Contas, leva ao Início; no Início,
  sai do app. No iPhone nada muda, porque não há esse botão. Formulário aberto quando o sistema encerra o app volta com
  o que foi digitado (menos no iPhone); se o lançamento mudou em outro aparelho, um toast avisa que o rascunho foi
  descartado.
- **Animação dos gráficos:** as barras crescem quando os dados aparecem, como no login. Régua do Início, Fluxo e detalhe
  da categoria: de baixo para cima, uma logo depois da outra. Entrou, Saiu e o ranking de categorias: da esquerda, todas
  juntas. Os números aparecem na hora. No Início roda uma vez por abertura do app; em Análises, ao abrir e ao trocar de
  período ou de aba. Sem animação com valores ocultos ou movimento reduzido. O peso das contas e as parcelas do detalhe
  não animam.
- **Editar lançamento:** tudo do próprio lançamento muda, pago ou não. Editar abre sempre a mesma tela, sem pergunta antes.
  Em parcelada, mensal ou anual há o campo "Aplicar a", que começa em "Só esta" e abre a folha com "Esta e as
  anteriores", "Esta e as próximas" e "Todas", cada uma com a barra do que alcança.
- **"Aplicar a" logo abaixo do valor:** o valor vem primeiro, no mesmo lugar do lançamento novo, e o campo com o aviso
  vem em seguida, antes de categoria, conta e dia. Assim o alcance continua à vista com o teclado aberto e, ao trocá-lo,
  só mudam campos que estão abaixo; o valor pode ficar apagado, mas não muda de lugar. No topo, empurrava o valor para
  dar destaque a uma escolha que quase sempre é "Só esta"; no fim do formulário, o teclado o escondia.
- **Opção sem parcelas a alcançar não aparece:** a primeira não tem "Esta e as anteriores"; a última, ou a repetição
  encerrada sem próximas, não tem "Esta e as próximas". "Só esta" e "Todas" aparecem sempre. Uma opção que não pode ser
  escolhida só ocupava espaço na folha.
- **Já pagas na edição em lote:** valor, conta e dia nunca mudam nas já pagas, à mão ou na fatura; descrição, categoria,
  tags e "Fora dos cálculos" mudam em todas. A linha abaixo de "Aplicar a" diz isso: "Nas já pagas, valor, conta e dia não mudam".
  Se a própria parcela aberta já foi paga e há pendentes no alcance, é mais direta, porque o valor digitado não vale para
  ela: "Esta já foi paga: valor, conta e dia só mudam nas pendentes" em "Todas" e também em "Esta e as próximas" quando
  alguma das próximas já foi paga; se só a aberta foi paga, "só mudam nas próximas". Sem pagas no alcance, repete o
  apoio da opção ("6 parcelas", "Inclui as futuras"). Com todas já pagas, os três campos ficam apagados, com o que está
  gravado. Em entradas, "recebida" no lugar de "paga". O aviso ocupa sempre duas linhas, mesmo curto, para nada mudar de
  lugar ao trocar o alcance.
- **Repetição encerrada na edição em lote:** em mensal ou anual sem lançamentos a criar, "Esta e as próximas" e "Todas"
  mostram quantos alcançam, "1 lançamento" ou "3 lançamentos", porque não há futuras a incluir. Exemplo: "Academia".
- **Valores ocultos na edição:** o valor que já estava no lançamento aparece como "••••" até a pessoa digitar outro, e o
  total antigo riscado some, para não revelar a mudança.
- **Trocar "Aplicar a":** não apaga o que foi digitado. Fora de "Só esta" a data vira "Dia 21" e o pagamento some; ao
  voltar, os dois reaparecem como estavam. Vale o que está na tela ao salvar, e só o que a pessoa alterou: o resto de cada
  lançamento fica como está. Na mensal e na anual, os ainda não criados seguem os novos dados em "próximas" e "todas".
- **Total na edição:** a barra pinta as parcelas do alcance e o total da compra é a nova soma, sem mexer nas já pagas.
  Na mensal e na anual não há barra no formulário, porque não há total; ela fica só na folha. Quantidade de parcelas e
  tipo são da compra e não mudam.
- **Pagamento e repetição no lançamento:** abaixo da descrição há uma linha de campos, no estilo de conta e data: o
  pagamento, com o mesmo check do Extrato, e a repetição, que mostra a escolha atual ("Não repete", "Mensal", "10× de
  R$ 900,00") e abre a folha "Repetição", só com o que é da repetição. A repetição é um pouco mais larga; na transferência,
  "Já transferi" e "Inverter" dividem a linha ao meio.
- **Fora dos cálculos:** é o último campo do formulário, sozinho na linha, igual na saída e na entrada, no lançamento novo
  e na edição, inclusive de parcela. É um check, marcado direto, com "Conta só no saldo" embaixo do nome. Fica à vista
  porque a folha de repetição o escondia. Transferência e ajuste de saldo não têm.
- **Campos lado a lado não mudam de lugar:** com letra grande ou valor longo, o texto encolhe na mesma linha. Moeda e
  saldo inicial ficam um embaixo do outro, porque um valor em digitação não encolhe. Conta e data também, para o nome
  da conta caber inteiro com letra grande.
- Com repetição, o pagamento fala só da primeira: "Paguei a 1ª", "Paguei o 1º" ou "Recebi o 1º". O check serve só para
  pagamento: some quando a 1ª parcela é da fatura e a data dela já chegou, porque ela conta como paga sozinha, e vem
  desmarcado com data futura, quando seria pagar adiantado. A fatura se escolhe só ao lançar, na folha, em "Primeira
  parcela nesta fatura". Na edição de uma parcela ou repetição não há campo de repetição, e o pagamento ocupa a linha
  toda. Na transferência, no lugar da repetição vem "Inverter".
- **Períodos de repetição:** só mensal e anual, no mesmo seletor de "Uma vez" e "Parcelado". Vale o dia do lançamento ou o
  último dia de um mês mais curto. A mensal mostra o dia e o total por ano; a anual, a próxima data. Igual na web.
- Lançamento avulso tem o campo de repetição no mesmo lugar do lançamento novo e, ao virar parcelado, passa a ser a 1ª
  parcela. No ajuste de saldo mudam valor, data e descrição; a conta fica apagada.
- **Datas no extrato:** o número do dia é o elemento forte do cabeçalho, alinhado com os ícones; o dia da semana fica ao
  lado, alinhado com os nomes. Hoje tem o número preenchido, e "Hoje", "Ontem" e "Amanhã" aparecem por extenso. O
  cabeçalho do dia visível fica preso no topo ao rolar, no celular e na web.
- **Avisos do rodapé (toast):** têm a largura do texto, não a da tela, e um toque neles os fecha. À esquerda, o ícone diz
  o tipo: "i" para informação, check para o que deu certo e exclamação para erro. Confirmação sem ação dura 2 s; com
  Desfazer, informação ou erro, 4 s. Rolar ou tocar fora não fecha, para não perder o Desfazer.
- **"Já paguei" e "Já recebi" no lançamento:** só aparecem quando podem ser marcados. Com data futura somem, e o
  lançamento fica pendente; voltam quando a data é hoje ou passada. A 1ª parcela pode ser paga adiantada, então mantém.
- **Botões do detalhe:** a ação principal ocupa a linha toda; Editar, Duplicar e Excluir dividem a linha de baixo em três
  partes iguais, os dois primeiros preenchidos e Excluir só com contorno. "Parar de repetir" vem embaixo, preenchido e na
  largura toda, só no que se repete todo mês ou todo ano. Texto que não cabe diminui, sem quebrar nem cortar.
- **Separação entre os dias:** 24 de espaço antes de cada dia, menos do primeiro, e nenhuma linha embaixo do último
  lançamento do dia; as linhas só separam lançamentos do mesmo dia. O espaço rola com a lista e não faz parte do
  cabeçalho preso no topo. Igual na web e no grupo "Compras de" outro mês.
- **Mês ou período no cabeçalho (padrão do app):** quando a tela depende de um mês ou período, o controle fica na linha
  do título, antes das ações, como botão preenchido com ícone de calendário. Nunca ganha linha própria, a não ser que
  não caiba, nem no celular nem na janela larga. As setas só aparecem onde se anda mês a mês. Hoje: Extrato e Análises.
  O controle some na aba Fluxo, que já mostra vários meses, e na janela larga fica sempre. Em Análises, não se passa do
  mês atual (seta e meses seguintes apagados), e cada tela guarda o seu mês. Com "Últimos 3 meses", "Este ano" ou
  "Escolher datas" ativo, o botão mostra o período, sem setas, e abre os filtros; "Um mês" volta para o mês escolhido.
  Tela que só mostra o mês, sem trocar, usa o título. O período não vira chip nem conta no número do filtro: o botão já
  o mostra, e o "Limpar" da folha volta para o mês atual.
- **Entrada ou saída:** escolher o tipo usa sempre o seletor do Lançar, com a seta e a cor do tipo. Vale também para criar
  e editar categoria.
- **Escolher mês:** o mês é um botão preenchido com ícone de calendário, entre as setas. No celular fica na linha do
  título, abreviado ("Dez"; em outro ano, "Jan 2027"), e só desce para a própria linha se não couber. Tocar nele abre o
  ano com os 12 meses (folha no celular, janela junto do botão na web). O mês aberto fica preenchido e o atual,
  contornado. Fora do mês atual aparece o botão para voltar. As setas continuam iguais.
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
- **Conta:** o detalhe tem três ações numa linha (Lançar, Transferir e Ajustar saldo). Arquivar e Excluir ficam no fim da
  edição; Excluir só aparece se a conta não tem lançamentos. Na edição, o logo fica ao lado do nome, a sigla só aparece
  sem logo e o banco é escolhido numa grade, com Outro e Buscar no fim.
- **Telas de detalhe:** conta, categoria e tag não mostram a barra de navegação. O título é pequeno e centralizado, para o
  nome logo abaixo ser o destaque. Formulários fecham com X.
- **Lançamentos da categoria:** o dia fica no lugar do ícone, que seria sempre o mesmo, e o valor de um gasto vai sem sinal.
- **Contas arquivadas:** ficam recolhidas numa linha no fim de Contas, com a quantidade. O toque abre ali mesmo, em linhas
  só com logo, nome e saldo. Não entram no saldo nem na previsão. A lista continua aberta ao voltar de uma conta, começa
  fechada quando o app abre e já vem aberta se não houver nenhuma conta ativa.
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
- Lançar numa tela só: tipo, valor, categorias mais usadas, conta, data, descrição, opções e Salvar. A
  categoria sugerida ou escolhida em "Todas" vem para a frente; tocar num ícone não muda a ordem. Com data
  futura, a tela diz que o lançamento fica pendente também com o teclado aberto.
- **Valor com o teclado do sistema:** todo valor em dinheiro é um campo de texto comum, sem teclado próprio.
  - O teclado é o de números, com vírgula onde o sistema a mostra (o desenho não a mostra): os algarismos entram
    pelos centavos (`2550` vira R$ 25,50). Vírgula, ponto e cifrão digitados são ignorados, então colar "1.234,56"
    também funciona.
  - Lançamento novo abre com o cursor no valor. Ao editar, o primeiro número digitado
    substitui o valor antigo; "0" zera.
  - No celular, "×" e tipo dividem a linha do topo, sem título, e ficam fixos, como Salvar, logo acima do teclado. O valor
    e o resto rolam juntos entre eles, e o campo em foco vem para a vista. Por isso não há barra de "OK" no iPhone, cujo
    teclado de números não tem essa tecla. Rolar, tocar fora ou abrir uma folha fecha o teclado. Com o celular deitado,
    tudo rola.
  - Onde a tecla de ação existe, ela leva do valor para a descrição.
  - O "±" fica dentro do campo só onde o valor pode ser negativo: saldo inicial e ajuste de saldo. No teclado
    físico, o "-" faz o mesmo.
  - Na web, os números digitados entram direto no campo, com a mesma regra.
  - O protótipo desenha o teclado do iPhone só para mostrar o espaço que ele ocupa; o do Android muda conforme o
    aparelho. O teclado de letras não é desenhado.
- **Repetir lançamento:** com 2 letras ou mais na descrição, e sem número, até 2 cartões logo abaixo dela trazem lançamentos
  antigos, do mais novo para o mais velho: ícone, descrição, categoria, conta (origem → destino na transferência), data e
  valor. São a linha do Extrato dentro de um cartão, e o cartão inteiro é um botão só: toque, mouse e foco cobrem até a borda.
  Tocar só preenche: tipo, categoria, conta e descrição, e o valor quando ainda está vazio. Data, parcelas e repetição não
  mudam. Os cartões somem até a descrição ser editada de novo e não aparecem ao editar um lançamento. Vale igual na web.
- Parcelas se escolhem numa lista de 2× a 99×, sem digitar. Cada linha mostra o valor da parcela, ou o
  total quando o valor digitado é o da parcela.
- **Fechamento da fatura:** um dia do mês na conta, opcional e só para compras parceladas. O calendário pinta os dias
  cuja compra entra na fatura do mês, até a véspera; compra no próprio dia do fechamento já vai para a próxima. É uma
  previsão: em mês curto vale o último dia. Só conta com dia de fechamento tem fatura e selo; nas outras, cada parcela é
  marcada à mão. Nada cobra o preenchimento. O dia serve só para sugerir a próxima fatura numa compra nova e para o aviso
  da véspera: não paga nem devolve parcelas. No formulário da conta, uma linha embaixo do campo avisa o efeito de salvar só
  ao informar o dia, "Ao salvar, as parcelas deste mês em diante entram na fatura e contam como pagas na data de cada uma.",
  e ao tirá-lo, "Ao salvar, as parcelas já pagas continuam pagas e as próximas voltam a ser marcadas à mão.". Trocar um dia
  por outro não muda nenhuma parcela e não tem aviso.
- **Parcela na fatura:** em conta com dia de fechamento, cada parcela conta como paga na data dela, o próprio dia incluído,
  sem depender do fechamento: na conta que fecha dia 25, a parcela de 28/12 fica a pagar até 27/12 e já conta como paga em
  28/12. Até lá não atrasa e não entra em "A resolver", mas pode ser paga à mão. Nas listas e na etiqueta do detalhe, o
  cartão da fatura em cinza fica no lugar do relógio, ao lado de "a pagar", sem data; o círculo de pagar é o mesmo. No
  detalhe, o botão "Marcar como pago" continua, e a linha embaixo do valor diz "Na fatura, conta como paga em 28/12". Na
  data dela, o cartão passa à cor de destaque, com "na fatura" e o check cheio, e a linha diz "Na fatura, já conta como
  paga". O texto e o círculo mudam junto com a cor; o leitor de tela ouve "na fatura, a pagar". Parcela em conta sem
  fatura, paga à mão ou com pagamento manual, repetição e lançamento avulso não mudam.
- **Parcela fora da fatura:** em conta com fatura, a parcela que a pessoa tirou da fatura fica pendente até ser marcada como
  paga. O detalhe diz isso no lugar da linha da fatura, "Fora da fatura, você marca como paga", e mostra "Voltar para a
  fatura" logo abaixo de "Marcar como pago", que continua sendo o botão principal: são as duas formas de resolver a parcela.
  O botão usa o fundo neutro de Editar e o ícone de fatura. Não pede confirmação: a mensagem diz o que aconteceu, com
  Desfazer. Se a data dela já chegou, "De volta à fatura, já conta como paga"; se não, "De volta à fatura, conta como paga na
  data dela". No celular o detalhe fecha, como nas outras ações. Ele só continua aberto, já com a nova
  situação, quando está no painel encaixado do Extrato; aberto por outra tela em janela larga, é folha lateral e também
  fecha. A compra criada com pagamento manual não tem a linha nem o botão: ela nunca esteve na fatura, e o detalhe já
  diz "pagamento manual". As listas não mudam.
- No Extrato, tocar no check de um item pago o devolve para pendente, com Desfazer. Ajuste de saldo não mostra check.
- Ao lançar, a data muda no próprio campo: cada seta anda um dia ("Ontem", "Hoje", "Amanhã" ou "Seg, 28/12") e tocar na
  data abre direto o calendário. Não há folha só para escolher entre hoje, ontem e outra data.
- **Parcelas na conta:** o detalhe da conta tem o seletor de mês do Extrato ao lado de "Lançamentos". Em conta com dia de
  fechamento, um bloco acima da lista mostra "Parcelas na fatura", com a quantidade e o total do mês escolhido, e inclui
  as já pagas, as que ainda estão a pagar e as que estão fora dos cálculos. São só as parcelas, não a fatura inteira:
  uma compra à vista é gasto da conta, e o app não sabe se foi no crédito. Sem dia de fechamento ou sem parcelas, o bloco
  não aparece.
- **Categorias ao lançar:** no celular, "Todas" é o último item da faixa e rola com ela, para não tomar espaço das
  categorias; em janela larga fica fixo no fim, porque o mouse não rola a faixa. Tem só contorno, porque é um botão e não
  uma opção. Abre a grade de quatro colunas, em ordem alfabética, com busca no topo.
- **Dia do mês:** ao editar mais de um lançamento da série, o campo abaixo da conta mostra "Dia 21" e abre o calendário de 1 a 31,
  o mesmo do fechamento da fatura, sem os dias pintados. Dia nunca se digita. Em mês curto, vale o último dia.
- **Carregando:** cada tela tem o esqueleto do próprio layout: os mesmos blocos, tamanhos e espaços do conteúdo, para
  nada mudar de lugar quando os dados chegam. O que já se sabe aparece de verdade: título, abas, voltar e fechar.
- **Folha "Repetição":** fecha no "×", como as outras folhas, porque cada escolha vale na hora. O parcelamento mostra
  "3× de R$ 2,55" e o total na mesma linha, uma barra por parcela e o primeiro e o último mês. Quando sobram centavos, o destaque
  fica com o menor valor e uma linha logo abaixo diz só a diferença: "A 1ª é de R$ 33,34" ou "As 4 primeiras são de
  R$ 8,34". Com a divisão exata, em "Por parcela" ou com valores ocultos, a linha não aparece. As linhas só separam
  grupos: não há linha depois do último item. O fundo atrás de qualquer folha escurece nos dois temas.
- **Tipo da conta:** grade de quatro colunas com ícone e nome, o mesmo desenho das categorias no lançamento, alinhada
  com os bancos logo abaixo. Os nomes são curtos porque o título "Tipo" já diz o resto: "Corrente" e "Internacional".
  São sempre quatro colunas: com letra grande, o nome encolhe para caber.
- **Editar parcela:** o título, "Parcela 7 de 12", fica centralizado, como nos outros formulários. A descrição não tem rótulo
  visível, só para o leitor de tela. O resumo da compra fecha a tela, sem linha embaixo. Quando há o check de pagamento,
  não há texto dizendo que a data futura fica pendente: o check vazio já diz. Ao trocar para uma conta com fatura, uma linha
  embaixo do total da compra diz quantas parcelas pendentes entram nela: "2 parcelas pendentes entram na fatura de Nubank e
  contam como pagas na data de cada uma". Entre duas contas com fatura nada muda, e não há linha. Contam só as parcelas
  cuja fatura é até o mês atual. O exemplo tem uma parcela e usa o singular.
- Parcelas seguem a mesma ideia: "−" e "+" ao lado de "10×"; tocar no número abre a lista inteira.
- Conta, De e Para continuam na folha, porque podem ser muitas.
- Ao parcelar, o interruptor "Primeira parcela nesta fatura" já vem ligado ou desligado conforme o dia da compra e o
  fechamento; mudar conta ou data recalcula. Desligado, a data não muda, mas cada parcela só conta no mês seguinte.
- Logo abaixo, "Pagamento automático" vem ligado: vale a regra da fatura, sem mudança. Desligado, a compra inteira passa a
  pagamento manual: cada parcela fica pendente até a pessoa marcar e nunca se paga sozinha. O mês em que ela conta não
  muda. O campo "Paguei a 1ª" aparece já marcado, porque quem lança costuma ter pago a primeira; com data futura vem
  desmarcado. O detalhe diz "pagamento manual" ao lado da parcela.
  O interruptor só existe em conta com fatura; nas outras, as parcelas já são manuais.
- Parcela da próxima fatura fica no Extrato na data dela, apagada e com o selo "fatura de jan". Não entra nas somas nem em
  "A resolver". Antes da data dela fica pendente e pode ser paga adiantado; na própria data se paga sozinha, como as
  outras. O gasto conta no mês da fatura; no mês da compra continua apagada, com o mesmo selo e o visto verde. No mês da compra
  vale sempre o selo "fatura de jan", com o cartão de seta; o cartão cinza com "a pagar" só aparece no mês da fatura. No
  detalhe, o selo é o mesmo e a linha embaixo do valor traz a data dela: "Na fatura, conta como paga em 28/12".
- No mês da fatura, essas parcelas vêm num grupo no fim da lista do Extrato, "Compras de novembro", depois do primeiro
  dia do mês: o foco fica nos lançamentos do mês aberto. O grupo tem o total à direita, a data da compra ("28 nov") na
  linha de apoio (no celular, no lugar da categoria, que o ícone já mostra), o valor normal e a situação das outras
  parcelas: "na fatura" com o check cheio, porque a data já passou. Só num mês futuro ainda aparecem "a pagar", com o
  cartão cinza. Desmarcar tira da fatura e a parcela volta a pendente, com o círculo de pagar. No detalhe da conta
  também ficam no fim.
- **Várias moedas, sem conversão:** o app nunca soma moedas diferentes. Os totais usam só a moeda principal
  (em Ajustes). Em Contas, cada outra moeda tem o seu grupo, com o total quando há mais de uma conta; no Início
  aparece uma etiqueta por moeda com "fora do total", só quando ela tem saldo; "Só contas em R$" aparece nas Análises
  só com lançamento de outra moeda no período e no Extrato com lançamento de outra moeda na lista ou saldo em outra
  moeda. Quem só tem contas na moeda principal não vê nada disso. Símbolos: R$, US$, €, £, C$, A$, CHF e AR$.
- A moeda é escolhida ao criar a conta e ganha um cadeado, com o motivo escrito embaixo, depois do primeiro lançamento,
  mesmo que ele seja excluído. No Extrato, o total
  do dia mostra cada moeda em separado.
- Transferência entre moedas pede dois valores: o que saiu, no topo, e "Entrou em Wise", logo abaixo das contas.
- Transferência mostra o saldo de hoje e o de depois nas duas contas. Se ela for pendente ou futura,
  uma linha com relógio diz quando os saldos mudam e o valor de depois fica em tom neutro. Conta
  ainda não escolhida aparece como "Escolher conta".
- Navegação em régua central: Início · Extrato · [+] · Análises · Contas.
- **Escolher o tipo no "+":** tocar no "+" abre uma faixa fina com Saída, Entrada e Transferir logo acima da barra, só
  com a seta colorida e o nome, sem escurecer a tela, e o "+" vira "×". Só abre com toque. Com letra grande as opções
  quebram linha. O lançamento abre já no tipo, e o seletor do topo continua para trocar. Na web o menu abre ao lado de
  "Lançar", e a tecla N abre direto em Saída. "Lançar" e "Transferir" no detalhe da conta não passam por esse
  menu.
- **Quanto saiu em cada mês:** a aba Fluxo mostra os últimos 6 meses: o gráfico de Entrou e Saiu e, embaixo, a lista
  "Quanto saiu", do mês mais recente para o mais antigo, com o que sobrou (ou faltou) em letra menor. Tocar num mês abre
  Categorias naquele mês, com total, "O que mudou" e categorias dele; o detalhe da categoria segue o mesmo mês. Na
  janela larga, Fluxo e Categorias ficam lado a lado: tocar no mês troca a coluna de Categorias e deixa o mês marcado.
  "Maior gasto do mês", no Início, abre sempre o mês atual.
- **Resumo do Extrato:** Saiu e Resultado do mês escolhido. O saldo atual fica no Início e em Contas.
- **Análises por categoria:** a barra é a parte de cada categoria no total do período e bate com a porcentagem ao lado
  do nome; o traço é o gasto do período anterior na mesma escala. Abaixo do total, uma linha diz o que a variação
  compara ("Variação de 1 a 18 de dez contra 1 a 18 de nov.", ou "Variação de setembro contra agosto." num mês fechado).
  Sem gastos no período anterior, essa linha vira "Sem gastos de 1 a 18 de nov para comparar." e somem variação, traços
  e "O que mudou"; uma categoria sem gasto antes mostra "nada antes". Gasto já pago com data depois de hoje entra no
  total, fora da variação, com o aviso "O total inclui R$ … já pagos com data depois de hoje."
- **Telas internas:** seta de voltar e título à esquerda em Ajustes, Perfil, Categorias, Tags, Sincronização,
  Exportar e Importar. O sinal do valor vem colado à moeda ("−R$ 25,00"), também no total do dia.
- **Ajustes › Exportar e Importar:** telas próprias, com a ação fixa embaixo, no celular e na web. O backup é um .zip.
  Exportar gera o arquivo, mostra a contagem e só então salva; Importar mostra o resumo antes de confirmar.
- **Ajustes › Categorias:** só ícone e nome, em ordem alfabética; os totais do mês ficam em Análises.

## Tags

Marca que a pessoa põe em lançamentos escolhidos, para ver depois quanto custou uma viagem, uma obra ou um evento.

- **O que é:** só um nome, de até 40 caracteres, sem cor, ícone, sigla nem tipo. O símbolo é "#", igual para todas,
  porque a etiqueta já é das categorias. Só despesa e receita têm tags; transferência e ajuste de saldo, não.
- **Campo "Tags" ao lançar:** linha própria entre o pagamento e "Fora dos cálculos", que continua o último campo. Tem uma
  linha só e altura fixa, para nada mudar de lugar: "Sem tags", o nome quando é uma, ou "2 tags · Trabalho, Viagem…". A
  quantidade vem antes para nunca ser cortada, e o leitor de tela lê todos os nomes. Igual na edição.
- **Escolher e criar:** a folha "Tags" tem busca, lista em ordem alfabética e a caixa quadrada dos filtros de Análises.
  Cada toque vale na hora, e a folha fecha no "×". Digitar um nome novo mostra "Criar “Viagem Chile”", que cria, marca e
  limpa a busca; vem depois das tags parecidas, para não duplicar. Nome igual, sem contar maiúsculas e acentos, não
  oferece criar. A tag criada ali fica, mesmo que o
  lançamento seja descartado, como acontece com a categoria.
- **Séries:** ao criar, a tag vale para todas as ocorrências, e uma compra parcelada nasce marcada inteira. Ao editar, na
  parcelada, na mensal e na anual, a tag segue o "Aplicar a": em "Só esta" muda só aquela. Em lote, como a categoria,
  muda também nas já pagas, e os outros ficam com as mesmas tags do lançamento aberto. Sem mexer nas tags, cada um fica
  com as suas. Assim "As outras não mudam" vale para tudo o que está na tela.
- **Duplicar** leva as tags, que ficam à vista no campo. Os cartões de "Repetir lançamento" não levam: o lançamento
  parecido pode ser de outra viagem.
- **Detalhe do lançamento:** uma linha com "#" e uma etiqueta por tag, que quebra quando não cabe. O toque abre o
  relatório da tag. Nome maior que a linha termina em reticências. Sem tags, a linha não aparece.
- **Extrato:** a linha não mostra sinal de tag. Ela já tem parcela, categoria, conta e repetição.
- **Tela Tags:** o mesmo desenho de Categorias, sem as abas. "+" cria, e o toque abre o relatório, que é para que a tag
  existe; o lápis do relatório abre a edição, como na categoria. Chega-se por Ajustes, logo abaixo de Categorias, e por uma
  linha no fim da aba Categorias de Análises, fora da parte que desliza com o mês, porque a tag não depende do período.
  Em Análises, a linha só aparece quando existe alguma tag.
- **Formulário:** só o nome. Nome repetido mostra o erro no campo. Excluir pede confirmação, diz de quantos lançamentos a
  tag sai e tem Desfazer; os lançamentos continuam. Depois de excluir, volta para onde o relatório foi aberto.
- **Relatório:** todo o período, sem seletor de mês. "Saiu" e "Entrou" só contam o que já foi pago ou
  recebido, como em Análises, inclusive a parcela futura paga adiantada, que na lista continua em "Por vir". O
  que falta aparece embaixo, "a pagar" e "a receber", e não entra no número principal. "Fora dos cálculos" aparece na
  lista, apagado, e não entra em nenhum total. A divisão é "Saiu por categoria"; se a tag só tem entradas, "Entrou por
  categoria". As barras não têm toque nem comparação.
- **Lista do relatório:** do mais novo para o mais antigo, com a data no lugar da categoria. O que vem depois de hoje fica
  recolhido em "Por vir", com a quantidade. Não há check de pago; o toque abre o detalhe.
- **Várias moedas:** um bloco por moeda, com o cabeçalho de Contas, a principal primeiro. Nada é somado nem convertido.
  Com uma moeda só, não há cabeçalho.
- **Estados:** carregando (`CarregandoTags`, `CarregandoTag`), nenhuma tag, tag sem lançamentos, e erro com nova
  tentativa, igual ao de Categorias. Com valores ocultos, somem os valores, as porcentagens e as barras.
- **Limite e falhas:** cada lançamento tem até 20 tags. Ao passar disso, a folha mostra "Cada lançamento pode ter até 20
  tags." embaixo da busca e não marca nem cria. Falha ao criar aparece no mesmo lugar: "Não foi possível criar a tag.
  Tente de novo.". No formulário, falha ao salvar: "Não foi possível salvar. Tente novamente."; ao excluir, um aviso:
  "Não foi possível concluir. Tente novamente.". No relatório, "Não foi possível carregar a tag", com nova tentativa.
- **Fora desta entrega:** filtrar por tag no Extrato e em Análises.

## Sincronização (celular; a web não tem banco local)

- **Ajustes › Sincronização:** linha entre Moeda principal e Exportar dados, com subtítulo do estado. A tela mostra o
  estado (ícone, título e frase), "Última sincronização", "A enviar" e o botão "Sincronizar agora".
- **Estados:** sincronizado, alterações a enviar, sincronizando (ícone girando, botão desabilitado), sem internet
  (botão com a aparência normal; tocar só avisa), erro com o motivo, e "confirme o e-mail" (o botão vira "Confirmar e-mail" e abre o
  Perfil).
- **Ponto de atenção:** ponto de 8 px na cor de saída sobre o ícone de Ajustes (cabeçalho do Início no compacto; rodapé
  do rail ou do painel nos tamanhos maiores) e sobre o ícone da linha Sincronização. Só aparece com erro ou com
  alterações pendentes há muito tempo; sincronizado, nada. O nome acessível do botão passa a ser
  "Ajustes. A sincronização precisa de atenção".
- **Sair com alterações não enviadas:** diálogo com "Sincronizar e sair", "Sair mesmo assim" (cor de saída) e
  "Cancelar". Sem internet ou com e-mail não confirmado, "Sincronizar e sair" não aparece e o texto diz o motivo.
- **Dados ilegíveis:** "Começar vazio" vira "Restaurar da conta", com confirmação.
- **Item que ainda não foi para a conta:** um selo redondo de 18 px no canto inferior direito do ícone, com a nuvem
  riscada (12 px, cor de saída) sobre o fundo da tela. Vale igual para lançamentos (ícone da categoria; selo do dia em
  "A resolver"), contas (logo do banco, na lista e no detalhe), categorias (lista de Categorias) e tags (lista de
  Tags). A linha de baixo não muda. O nome acessível ganha ", ainda não foi para a sua conta". No detalhe do
  lançamento e da conta, uma linha "Ainda não foi para a sua conta" (no lançamento, com o link "Ver sincronização").
  Some quando sincroniza.
- **A enviar por tipo:** na tela de Sincronização, abaixo do total, a divisão "3 lançamentos · 1 conta · 1 categoria · 1 tag".
  Preferências (moeda principal, aparência) entram só na contagem, sem selo.
- **Novos dados de outro aparelho:** quando a sincronização traz algo que o aparelho não tinha (criado, editado ou excluído
  em outro aparelho ou na web), o toast comum avisa "Dados atualizados" por 4 s, sem botão. É um aviso só, no fim,
  com os números já trocados, em qualquer tela, inclusive Lançar e Editar, menos na de Sincronização, que fica como
  está. Se já houver um toast na tela, o aviso espera ele sair, para não apagar o Desfazer. Não aparece no primeiro
  download (esqueleto), nem sem novidade. Na web, vale com a página aberta; recarregar é primeiro download.
  Quadro `InicioNovosDados`: abre com o aviso parado, para dar tempo de ver; tocar nele o fecha, e cada troca de tela
  simula outra sincronização, com o aviso no tempo real. Na tela de Sincronização, os dados chegam sem aviso.

| Chave sugerida | pt | en |
|---|---|---|
| sync_title | Sincronização | Sync |
| sync_row_ok | Sincronizado %1$s | Synced %1$s |
| sync_row_pending | %1$d alterações a enviar | %1$d changes to send |
| sync_row_running | Sincronizando… | Syncing… |
| sync_row_offline | Sem internet | No internet |
| sync_row_error | Erro ao sincronizar | Sync failed |
| sync_row_email | Confirme o e-mail | Confirm your email |
| sync_ok_title / text | Tudo sincronizado / Seus dados estão salvos na sua conta. | All synced / Your data is saved to your account. |
| sync_pending_title / text | Alterações a enviar / %1$d alterações feitas neste aparelho ainda não foram para a sua conta. | Changes to send / %1$d changes made on this device have not reached your account yet. |
| sync_running_title / text | Sincronizando… / Pode continuar usando o app. | Syncing… / You can keep using the app. |
| sync_offline_title / text | Sem internet / As alterações ficam neste aparelho e vão para a sua conta quando a conexão voltar. | No internet / Your changes stay on this device and reach your account when you are back online. |
| sync_error_title | Não foi possível sincronizar | Could not sync |
| sync_error_server (exemplo de motivo) | O servidor não respondeu. Tente de novo em alguns minutos. | The server did not respond. Try again in a few minutes. |
| sync_email_title / text | Confirme o e-mail para sincronizar / Enquanto o e-mail não for confirmado, seus dados ficam só neste aparelho. | Confirm your email to sync / Until your email is confirmed, your data stays only on this device. |
| sync_last / sync_to_send / sync_nothing | Última sincronização / A enviar / Nada | Last sync / To send / Nothing |
| sync_breakdown (exemplo) | 3 lançamentos · 1 conta · 1 categoria · 1 tag | 3 entries · 1 account · 1 category · 1 tag |
| sync_entry_local / sync_entry_see | Ainda não foi para a sua conta / Ver sincronização | Not in your account yet / See sync |
| sync_now / sync_confirm_email | Sincronizar agora / Confirmar e-mail | Sync now / Confirm email |
| sync_footer | Seus dados ficam neste aparelho e uma cópia vai para a sua conta. Se trocar de aparelho, eles voltam. | Your data lives on this device and a copy goes to your account. If you change devices, it comes back. |
| sync_done / sync_offline_toast | Sincronizado / Sem internet. Tente quando a conexão voltar. | Synced / No internet. Try again when you are back online. |
| sync_data_updated | Dados atualizados | Data updated |
| settings_attention | Ajustes. A sincronização precisa de atenção | Settings. Sync needs attention |
| logout_pending_title | Sair sem enviar as alterações? | Sign out without sending your changes? |
| logout_pending_text | %1$d alterações feitas neste aparelho ainda não foram para a sua conta. Se sair agora, elas se perdem. | %1$d changes made on this device have not reached your account yet. If you sign out now, they will be lost. |
| logout_pending_offline / email | Você está sem internet. / Confirme o e-mail para poder enviá-las. | You are offline. / Confirm your email to send them. |
| logout_sync_and_exit / logout_anyway | Sincronizar e sair / Sair mesmo assim | Sync and sign out / Sign out anyway |
| root_database_unreadable_text | O arquivo pode estar danificado ou a chave de segurança foi perdida. O que já estava sincronizado volta da sua conta. O arquivo antigo fica guardado neste aparelho e não é apagado. | The file may be damaged or its security key was lost. Whatever was already synced comes back from your account. The old file stays saved on this device and is not deleted. |
| root_database_recover | Restaurar da conta | Restore from account |
| root_database_recover_confirm_title | Restaurar da sua conta? | Restore from your account? |
| root_database_recover_confirm_text | O app baixa da sua conta o que já foi sincronizado. Alterações que não chegaram a ser enviadas não voltam. O arquivo antigo fica guardado neste aparelho, mas não é usado. | The app downloads what was already synced to your account. Changes that were never sent do not come back. The old file stays saved on this device but is not used. |
| root_database_recover_confirm | Restaurar | Restore |
| root_database_restore_offline | Sem internet. Conecte-se para baixar seus dados. | No internet. Connect to download your data. |

Os textos com quantidade usam plural (1 alteração / %d alterações; "ainda não foi" / "foram"; "ela se perde" /
"elas se perdem").

## Notificações (Android e iOS; a web não tem)

São locais: o aparelho agenda e entrega, sem servidor.

- **Três avisos:** pagamento atrasado, uma vez, no dia seguinte ao vencimento; recebimento previsto, no próprio dia; e
  fechamento da fatura, um dia antes, só nas contas com dia de fechamento. O nome é "pagamento atrasado", e não "conta
  atrasada", porque no app "conta" é o Inter ou a Carteira.
- **Notificação do sistema:** vários itens do mesmo tipo no mesmo dia viram uma só, com até dois nomes e "e mais N". O
  total só aparece com uma moeda. A da fatura não tem valor, porque o app não sabe o total da fatura, e nunca diz que
  ela vence. A parcela que atrasa no fim do mês da fatura diz "fatura de novembro" no lugar de "venceu ontem".
- **Atalho:** sino no cabeçalho do Início, entre o olho e Ajustes, em todas as larguras. No tablet, onde Ajustes fica
  no menu lateral, o sino continua ao lado do olho. O ponto de não lida é de 8 px na cor de destaque; o laranja
  continua só para o que pede atenção, como a sincronização. Com três botões, o mês encolhe em vez de ser cortado.
- **A área é um histórico, não uma lista de tarefas:** os avisos ficam por dia de entrega, do mais novo para o mais
  antigo ("Hoje", "Ontem" e depois "15 de dezembro"), sem botão de pagar e sem total. O que falta resolver continua em
  "A resolver".
- **Uma linha por lançamento:** mesmo quando a notificação do sistema juntou vários. Assim cada linha tem o seu valor,
  na sua moeda, e abre o seu lançamento. Mostra o nome, a data do vencimento, da previsão ou do fechamento, e o valor.
  A data é dia e mês ("Venceu em 10/12"), porque "ontem" deixa de valer no dia seguinte. Em inglês, o valor segue o
  formato atual do app ("R$ 142,35").
- **Pago ou excluído:** pago ou recebido troca o ícone pelo check e diz isso no fim da linha. Excluído, ou com a conta
  excluída, o aviso some da área; o Desfazer da exclusão o traz de volta. O lançamento pendente que muda de data também
  sai: o aviso novo vem na data nova. Nome e valor são sempre os atuais.
- **Lida:** abrir a área marca tudo como lido. Os pontos das linhas continuam até sair dela, para mostrar o que é
  novo. Tocar na notificação do sistema marca só os avisos dela.
- **Histórico:** 90 dias, por usuário e só neste aparelho; não sincroniza.
- **Valores ocultos:** aviso e linha saem sem valor, com o nome e a data.
- **Permissão:** o pedido aparece uma vez, no Início, quando já há um lançamento pendente ou uma conta com dia de
  fechamento. Primeiro vem a explicação do app; só "Ativar" abre o pedido do sistema, que no iPhone só pode ser feito
  uma vez. Depois de "Agora não" ou da recusa, um cartão na área e em Ajustes › Notificações oferece ativar, pelo
  pedido do sistema ou pelos ajustes do aparelho. Sem permissão, a área continua recebendo os avisos.
- **Ajustes › Notificações:** linha entre Sincronização e Exportar dados. A tela tem uma chave por aviso, que vale
  para a notificação e para a área, e o horário, em horas cheias, numa folha igual à da moeda principal (padrão
  09:00). Com as três chaves desligadas, o horário fica apagado.
- **Ao tocar:** a notificação abre a tela que combina com ela. Sem sessão, passa pelo login e segue para o destino.
- **Voltar depois do toque:** com o app aberto pelo toque, ou só com as abas na tela, voltar leva ao Início. Com outra
  tela aberta, o destino abre por cima e voltar retorna a ela, com o que estava digitado.
- **Toque com algo em andamento:** quando o destino é a aba Contas (várias faturas ou conta que não existe mais) e há
  uma criação, edição ou importação aberta, o app não muda de tela e o aviso continua como não lido.

| Aviso | Notificação com um item | Notificação com vários | Linha da área |
|---|---|---|---|
| Pagamento atrasado | Detalhe do lançamento | Extrato em "A resolver" | Detalhe do lançamento |
| Recebimento previsto | Detalhe do lançamento | Extrato em "A resolver" | Detalhe do lançamento |
| Fechamento da fatura | Detalhe da conta | Aba Contas | Detalhe da conta |
| Lançamento excluído | Extrato | Extrato em "A resolver" | Não aparece |
| Conta excluída | Aba Contas | Aba Contas | Não aparece |

| Onde | Português | English |
|---|---|---|
| Atrasado, título | Pagamento atrasado / %d pagamentos atrasados | Overdue payment / %d overdue payments |
| Atrasado, um | Energia venceu ontem · R$ 142,35 | Electricity was due yesterday · R$ 142,35 |
| Atrasado, parcela na fatura | Geladeira, fatura de novembro · R$ 320,00 | Fridge, November statement · R$ 320,00 |
| Atrasado, um, sem descrição e sem categoria | Venceu ontem · R$ 142,35 | Was due yesterday · R$ 142,35 |
| Parcela na fatura, sem descrição e sem categoria | Fatura de novembro · R$ 320,00 | November statement · R$ 320,00 |
| Recebimento, título | Recebimento previsto para hoje / %d recebimentos previstos para hoje | Incoming payment expected today / %d incoming payments expected today |
| Recebimento, um | Salário · R$ 5.200,00 | Salary · R$ 5.200,00 |
| Recebimento, um, sem descrição e sem categoria | Previsto para hoje · R$ 5.200,00 | Expected today · R$ 5.200,00 |
| Vários, dois nomes | Energia e Internet · R$ 236,37 | Electricity and Internet · R$ 236,37 |
| Vários, três ou mais | Energia, Internet e mais %d · R$ 556,37 | Electricity, Internet and %d more · R$ 556,37 |
| Fatura, título | Fatura fecha amanhã / %d faturas fecham amanhã | Card statement closes tomorrow / %d card statements close tomorrow |
| Fatura, texto | Inter · compras de hoje ainda entram nela / nelas | Inter · purchases made today are still included |
| Canal do Android | Notificações | Notifications |
| Sino e título da área | Notificações | Notifications |
| Sino, leitor de tela | Notificações, %d não lida / %d não lidas | Notifications, %d unread |
| Linha, leitor de tela | não lida | unread |
| Linha, atrasado | Venceu em 10/12 | Was due on 10 Dec |
| Linha, parcela na fatura | Fatura de novembro | November statement |
| Linha, recebimento | Previsto para 15/12 | Expected on 15 Dec |
| Linha, fatura | Fechamento da fatura em 25/11 | Card statement closing on 25 Nov |
| Linha, situação | pago / recebido | paid / received |
| Vazio | Nenhuma notificação / Pagamentos atrasados, recebimentos previstos e faturas perto de fechar aparecem aqui. | No notifications / Overdue payments, expected income and card statements about to close show up here. |
| Erro | Não foi possível carregar suas notificações / Tente novamente em instantes. | Could not load your notifications / Try again in a moment. |
| Pedido, título | Ativar notificações? | Turn on notifications? |
| Pedido, texto | O Velor avisa quando um pagamento atrasa, no dia de um recebimento e um dia antes de a fatura fechar. Você pode mudar isso em Ajustes. | Velor lets you know when a payment is overdue, on the day you expect income and the day before a card statement closes. You can change this in Settings. |
| Pedido, botões | Ativar / Agora não | Turn on / Not now |
| Cartão sem permissão | Notificações desligadas neste aparelho / Sem elas, os avisos só aparecem dentro do app. / Ativar notificações | Notifications are off on this device / Without them, alerts only show up inside the app. / Turn on notifications |
| Ajustes, atrasado | Pagamento atrasado / No dia seguinte ao vencimento | Overdue payment / The day after it is due |
| Ajustes, recebimento | Recebimento previsto / No dia previsto | Expected income / On the expected day |
| Ajustes, fatura | Fechamento da fatura / Um dia antes, nas contas com dia de fechamento | Card statement closing / One day before, for accounts with a closing day |
| Ajustes, horário | Horário | Time |
