# EICAS Screen Tile (v1)

Direção A "aro de latão contínuo", escolhida no [estudo](proposals/README.md) em 2026-12-17. Segue o guia visual v2.1,
§9.2 a §9.4, e a regra de **módulo de tamanho variável** (§9.7). Plano técnico: [eicas-plan.md](../../docs/eicas-plan.md).

## Peças

| Peça | Fonte | Forma |
| --- | --- | --- |
| Tile sozinho (`eicas_tile`) | `eicas_tile.bbmodel` | 1 cubo `[6,0,6]` → `[10,2,10]`: a lente 4×4 ocupa o topo inteiro, faixa de latão sobre a base de metal escuro nas laterais (a família do altímetro 1×1) |
| Carcaça fundida (2+ células) | `frame.mjs` → `EicasFrameMesh` | gerada pelo renderer: placa de 2 de altura, aro de latão de 1 unidade em volta da lente, cantos mais claros |
| Item (`eicas_screen_tile`) | `eicas_screen_tile_item.bbmodel` | deitado (§9.5): placa de ferro 14×1×10 e tela 12×1×8 com aro de latão; a lente pinta duas barras e duas linhas de CAS (vermelho sobre âmbar) |

Uma textura só, `eicas_frame` (32×32), serve o tile e a carcaça fundida; o item tem a sua (`eicas_screen_tile_item`,
16×16). Mesa de chão, parede e teto usam a mesma placa: na mesa de chão o jogador inclina o painel pelo Table Holder
(divergência 3 do plano).

### Atlas `eicas_frame` (1 texel = 1 unidade)

| Região (u, v, w, h) | Uso |
| --- | --- |
| `(0, 0, 10, 10)` | anel do topo da tela fundida: cantos 1×1, bordas de 8 (repetidas) e o primeiro ladrilho 8×8 da lente, com o reflexo |
| `(10, 8, 8, 8)` | ladrilho liso da lente, repetido no resto |
| `(10, 0, 8, 8)` | fundo, metal escuro, repetido |
| `(0, 10, 8, 2)` | laterais norte e oeste (iluminadas): faixa de latão `6` em cima, base `y` embaixo |
| `(0, 12, 8, 2)` | laterais sul e leste: latão `4`, base `x` |

O tile sozinho usa o reflexo recortado `(1, 1, 4, 4)` como lente e as faixas laterais `(0, 10, 4, 2)` / `(0, 12, 4, 2)`.

### Medidas da carcaça fundida

Carcaça = maior par `≤ 16N/3 − 0,5` por eixo: 1 → 4, 2 → 10, 3 → 14, 4 → 20, 5 → 26, 6 → 30; lente = carcaça − 2.
A carcaça fica centrada no retângulo de células (folga de 0,33 a 1 até a borda, a dos outros módulos). Bordas, lente,
laterais e fundo são ladrilhos de até 8 unidades, cada face com 1 texel por unidade (`EicasFrameMeshTest`). A carcaça
nunca gira: uma tela de 3×2 células é sempre 3×2 na mesa; só o conteúdo gira com o Wrench.

![Tile sozinho e telas fundidas 2×2 e 1×2 na mesa](preview.png)

| Item (topo) | Item (3/4) | Item 16 px |
| --- | --- | --- |
| ![topo](item-top.png) | ![3/4](item-3q.png) | ![16 px](item-small.png) |

## Acabamentos

`default`, `brass`, `andesite` (`variants/finishes.mjs`): a base, o fundo, o anel e a faixa lateral mudam; a lente
fica. O item troca a placa e o aro e mantém a tela pintada. Sem `industrial`: segue os displays (Attitude, ND), não o
Gauge.

![Acabamentos](variants/preview-finishes.png)

## Tela (renderer)

`EicasDisplayLayout` desenha a tela num passe plano e sem luz do mundo sobre a lente (y 2,02), com o topo para −Z
girado pelas voltas do mestre. Grade de 12 `DP` por unidade (a do altímetro 1×1): um tile 1×1 tem 48×48 `DP`, e todo
tamanho de tela tem slots de 24 a 28 `DP`, então o texto (0,5 / 0,75 / 1 `DP` por pixel da fonte 5×7) lê igual em todos.

- Fundo: a lente da família do Attitude (azul de schematic de dia, ardósia à noite) aparece só como a fresta de 1 `DP`
  entre os widgets, que ficam em painéis `#20232A` dentro de um bezel `#13161D`.
- `readout`: rótulo pequeno em cinza, valor grande à direita, unidade embaixo; caution/warning em âmbar/vermelho
  dentro de uma caixa.
- `bar` e `bar_group`: trilho `#333846`, preenchimento creme, âmbar ou vermelho; faixas `CUSTOM` marcadas por traços
  nos lados; stress acima de 1 ganha a tampa vermelha.
- `arc`: estilo N1, 210° das 8 h às 3 h, setor preenchido até o valor, ponteiro de latão contornado em chumbo, caixa
  digital à direita do eixo; faixas `CUSTOM` por fora do trilho, e a linha vermelha em 1,0 numa escala de stress.
- `cas`: GPWS em cima (quando incluído), depois as mensagens; nova = vídeo invertido piscando a 2 Hz, reconhecida =
  texto fixo; `+N` quando não cabem. Sem Avionics Computer: bandeira `NO COMPUTER`.
- `label`: texto creme centrado, ou uma linha divisória quando vazio.
- Páginas: abas na faixa de cima (ativa em latão) com 2+ páginas e tela de 2+ células de altura, `AUTO` com o
  auto-page; nas telas baixas, indicador `1/3` no canto.
- Sem dados: bandeira `INOP` vermelha, nunca um valor congelado.

![Telas de dia e de noite: 1×1, 3×2, 2×2 sem computador, 6×4 e as miniaturas da paleta](display-preview.png)

```powershell
$env:FBI_WRITE_EICAS_PREVIEW = "$PWD\blockbench\eicas-screen-tile\display-preview.png"
.\gradlew.bat test --tests "*EicasDisplayLayoutTest"
```

## Exportação

```powershell
node blockbench/eicas-screen-tile/create-base-model.mjs     # só para recriar do zero
node blockbench/eicas-screen-tile/export-assets.mjs
node blockbench/eicas-screen-tile/variants/finishes.mjs
node blockbench/eicas-screen-tile/render-preview.mjs
```

## Verificado

- Exportador verde (1 texel por unidade, coordenadas inteiras), `EicasTileAssetsTest`, `EicasFrameMeshTest`,
  `EicasDisplayLayoutTest`; 100% paleta nos acabamentos (`checkPalette`).
- Renders locais (sem AO nem shader) da carcaça, do item e dos acabamentos; prancha do display.

## Pendente

- Refino no Blockbench e validação no jogo: de dia, de noite, com e sem shader, a 1 e 2 blocos; mesa de chão
  inclinada, parede e teto; telas que atravessam a junção de mesas.
