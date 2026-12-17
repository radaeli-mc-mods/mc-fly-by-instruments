# EICAS Modular: tiles, telas, widgets e páginas

Desde a `v0.6.0-beta.5`, marcado **Experimental** no nome (com receita). Plano técnico e decisões em [eicas-plan.md](eicas-plan.md); estudo visual do tile em
[`blockbench/eicas-screen-tile/`](../blockbench/eicas-screen-tile/README.md) e regra de módulos de tamanho variável no
[guia visual, §9.7](visual-design-guide.md#97-módulo-de-tamanho-variável).

## Tile e fusão

O **EICAS Screen Tile** é um módulo `1×1` da [mesa modular](modular-table.md). Tiles do **mesmo acabamento**
(`default`, `brass`, `andesite`) lado a lado se fundem em retângulos de até `eicasMaxScreenCells` × `eicasMaxScreenCells`
células (padrão 6), atravessando mesas vizinhas do mesmo painel. Acabamentos diferentes nunca se fundem: é assim que se
mantêm duas telas encostadas. A fusão é gulosa e determinística (`systems/eicas/EicasFusion`): o maior retângulo a partir
do canto superior esquerdo livre; o que sobra vira outras telas.

- **Mestre:** o tile do canto superior esquerdo guarda o layout (`EicasScreenData`, NBT `EicasScreens` da mesa). Os outros
  tiles só desenham a carcaça.
- **Refluxo:** quando a fusão muda, a nova tela herda o layout do mestre antigo (chaves `stress:`/`speed:` rebaseadas pelo
  deslocamento entre mesas); o mestre que deixou de ser mestre guarda o seu layout, dormente, e o recupera se voltar a ser.
- **Contorno:** mirando numa tela fundida, o contorno de seleção envolve a tela inteira, não cada tile.
- **Quebra:** quebrar o mestre derruba o item com o componente `eicas_layout`; colocado como mestre de uma tela sem dados,
  ele restaura o layout.
- **Orientação:** colocar um tile que forma ou aumenta uma tela fundida vira a tela inteira para quem o colocou (o topo
  do display aponta para longe do jogador); a tela de um tile só segue a direção de quando ele foi colocado.
- **Rotação:** o botão `⟳ Turn` do editor (com as mudanças aplicadas) ou `Wrench` + `Sneak` + clique direito em qualquer
  tile gira o conteúdo em quartos de volta (o clique simples
  com a Wrench remove módulos, como em toda a mesa). A carcaça nunca gira; em 90° e 270° a grade de slots troca largura e
  altura. Em mesas de piso o conteúdo segue a vista, como os outros displays.

### Visual

A carcaça da tela fundida é um 9-slice gerado em código (`client/EicasFrameMesh`) a partir do atlas `eicas_frame` (32×32,
1 texel = 1 unidade): aro de latão contínuo, lente escura, sem emendas entre tiles. A carcaça mede o maior par ≤ 16N/3 − 0,5
unidades (N=1→4, 2→10, 3→14, 4→20, 5→26, 6→30) e a lente é a carcaça menos 2. O tile sozinho usa o modelo do item de mesa
(`eicas_tile`, cubo 4×4×2). O display é desenhado por `client/EicasDisplayLayout` (12 DP por unidade, fonte 5×7), com dia,
noite e Auto como os outros displays.

## Widgets

A tela tem 2 slots por célula em cada eixo (`EicasLayout.slots`). Widgets ocupam retângulos de slots sem sobreposição.

| Widget | Mínimo | Padrão | Fontes | Mostra |
| --- | --- | --- | --- | --- |
| Barra (`bar`) | 1×1 | 1×2 | 1 | barra vertical ou horizontal com marcas de caution/warning e o valor |
| Arco (`arc`) | 2×2 | 2×2 | 1 | arco estilo N1 (210°) com ponteiro de latão e caixa digital |
| Leitura (`readout`) | 1×1 | 2×1 | 1 | rótulo e valor |
| Grupo de barras (`bar_group`) | 2×1 | 4×2 | até 8 | barras lado a lado com rótulos curtos (até 4 letras) |
| Lista CAS (`cas`) | 2×2 | 4×4 | — | alertas do Avionics Computer, warnings primeiro, `+N` quando não cabem |
| Rótulo (`label`) | 1×1 | 2×1 | — | texto fixo (até 12) ou, vazio, uma linha divisória |

- **Fontes:** as mesmas do Gauge Module (`SystemSources.gather`): Speedometer, Stressometer e System Probe na rede de cabos.
  Probes com o mesmo nome somam. Sem fonte, ou com fonte ausente, o widget mostra `INOP`.
- **Unidades:** `auto` (a da fonte), `%`, `B` (baldes) e `kFE`, conforme o tipo; 0, 1 ou 2 casas; K/M compactam valores
  grandes.
- **Faixas:** `From source` (as do probe, ou as do Stressometer) ou `Custom` (caution, warning e o lado ruim: baixo ou
  alto). Speedometers começam com faixas próprias altas (80% / 95%).
- **Tamanho do texto:** em `Auto`, texto e marcas crescem com o widget (até 2,5× quando ele é maior que o tamanho
  padrão do tipo; a leitura ocupa o espaço livre, e a unidade acompanha o valor). A lista CAS ganha linhas em vez de
  crescer. No editor, `Text size` fixa um tamanho próprio de 50% a 300% (passos de 25%); campo `scale` no NBT e no
  CC:Tweaked (0 = auto).
- Widgets que não cabem (tela menor, rotação) ficam **ocultos**, não apagados; o editor os lista para recolocar.

## Páginas

Até `eicasMaxPages` páginas (padrão 6) de até `eicasMaxWidgetsPerPage` widgets (padrão 32), com nome de até 6 letras. Com
duas páginas ou mais e altura suficiente, a tela mostra abas no topo; clicar numa aba (clique direito, sem Sneak) troca a
página. Em telas baixas, o indicador de página no canto superior direito avança para a próxima.

## Editor

`Sneak` + clique direito em qualquer tile abre o editor da tela (até 12 blocos de distância):

- **Topo:** abas das páginas e `+`, Auto-page e o modo Auto / Day / Night.
- **Esquerda:** paleta com miniaturas desenhadas pelo próprio display; arraste para a tela. Abaixo, modelos (`Engines`,
  `Fuel`, `Electrical`, `Auto`) que montam páginas a partir das fontes da rede e substituem todas as páginas.
- **Centro:** a tela no tamanho e rotação reais, com leituras de exemplo e a grade de slots. Arraste para mover, arraste um
  canto para redimensionar; o fantasma fica vermelho onde não cabe. `Delete` remove, setas ajustam, `Ctrl+Z` desfaz.
- **Direita:** propriedades do widget selecionado (rótulo, fontes, unidade, casas, faixas, orientação, GPWS na CAS) ou, sem
  seleção, da página (nome, ordem, remover).
- **Fontes no mundo:** passar o mouse numa fonte contorna o bloco em latão no mundo; segure `Alt` para esconder o editor e
  olhar.
- **Aplicar:** nada chega à mesa até `Apply`. O servidor valida de novo (alcance, token do tile, limites) e responde com o
  layout aceito ou o motivo da recusa.

## CAS e alertas

Os alertas vêm **só** do [Avionics Computer](avionics-computer.md) da rede (`systemEvaluation()`), o mesmo que acende
lâmpadas e o buzzer. Sem computador, barras e leituras seguem funcionando e a lista CAS mostra `NO COMPUTER`. A opção GPWS
da lista inclui as mensagens do GPWS (TERRAIN, PULL UP etc.).

### Reconhecimento

Um alerta Systems novo entra na CAS em vídeo inverso piscando. Reconhecer apaga o pisca de **todos** os alertas ativos
naquele instante, que ficam listados, fixos: Pushbutton em `Silence panel`, clique numa lâmpada acesa ou no buzzer soando,
ou `setMuted(true)` no CC:Tweaked. O reconhecimento vive no Avionics Computer (`systems/SystemAlertLatch`, sem NBT): um
alerta que some sai da trava e, se voltar, volta novo. Mensagens do GPWS nunca ficam reconhecidas na lista.

### Auto-page

Com `Auto-page` ligado, quando surge um alerta novo (não reconhecido) a tela vai para a primeira página com um widget
visível que lê a fonte do alerta (`probe:<Nome>` do probe, ou os Stressometers sobrecarregados); sem nenhuma, para a
primeira página com uma lista CAS; sem nenhuma, fica. Vários alertas novos ao mesmo tempo: decide o mais urgente que tem
página. Só a transição troca a página, então uma troca manual depois nunca é desfeita; ligar o auto-page não pula por
alertas que já estavam ativos. Sem computador não há auto-page.

### Pushbutton e Dial

- **Pushbutton `EICAS next page`:** todas as telas EICAS do painel vão para a próxima página, voltando à primeira.
- **Dial `EICAS page`:** seis posições; a posição *n* mostra a página *n* em todas as telas. Uma tela com menos páginas
  ignora a posição e fica onde está.

## CC:Tweaked

Na mesa (`TablePeripheral`). `x, y` são 1-based e relativos ao canto superior esquerdo **desta** mesa, como nas outras
funções; qualquer célula da tela serve, e uma tela que atravessa mesas tem células fora de 1..3. Páginas e índices de
widget também são 1-based. Uma célula sem tela lança `There is no EICAS screen at that cell`.

| Função | Retorno |
| --- | --- |
| `getEicasScreens()` | lista `{column, row, width, height, page, pages, autoPage}` de todas as telas do painel |
| `getEicasLayout(x, y)` | o layout (abaixo) |
| `setEicasLayout(x, y, layout)` | `true`, ou `false, motivo`; mesma validação do editor; `activePage`, `autoPage` e `mode` ausentes mantêm os atuais |
| `setEicasPage(x, y, page)` | `true` se trocou, `false` se já estava; fora da faixa lança `Page must be between 1 and N` |
| `getEicasReadings(x, y)` | lista `{index, type, readings}` dos widgets visíveis da página ativa que leem fontes; cada leitura `{status, kind, label?, ratio, value?, capacity?, unit, severity}`, `severity` = `none`, `caution` ou `warning` |

Layout: `{version, activePage, autoPage, mode = "auto"|"day"|"night", pages = {{name, widgets = {...}}}}`; widget:
`{type, x, y, w, h, sources, label, unit, decimals, vertical, ranges = {mode, caution, warning, inverted}, includeGpws,
text, subLabels, hidden, scale}` (`scale` 0 = auto, ou 50 a 300). `setEicasLayout(x, y, getEicasLayout(x, y))` devolve o mesmo layout.

Evento `modular_table_eicas_page_changed(attachment, column, row, page, cause)`, só quando a página muda de fato, com
`cause` = `player` (clique no cabeçalho), `input` (Pushbutton ou Dial), `lua` ou `auto`. Vai para o periférico de cada mesa
do painel, com `column, row` no referencial daquela mesa.

## Rede e servidor

- O servidor amostra só telas com jogador perto, no intervalo dos sensores, e envia leituras (`EicasReadingsPayload`) só
  quando mudam de forma visível; o layout (`EicasLayoutPayload`) vai sob demanda, quando a revisão do cliente difere.
- O update tag da mesa leva só `{Cell, Revision}` por tela; o layout fica no disco.
- `NetworkProtocol` 12.

## Configuração (servidor)

| Chave | Padrão | Faixa |
| --- | --- | --- |
| `eicasMaxScreenCells` | 6 | 1–6 |
| `eicasMaxPages` | 6 | 1–6 |
| `eicasMaxWidgetsPerPage` | 32 | 1–64 |

## Receita

Chapas de latão nos cantos, vidro em cima, chapas de ferro dos lados, válvula eletrônica no centro e mecanismo de precisão
embaixo: 1 tile.
