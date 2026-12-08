# Copycat Modular Table — fonte visual (v0.5.0-beta.6, vazia em andesito)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seções 9.1 (espessura) e 9.3 (CTM
compacto). Plano: [v0.5, beta 6, seção 2](../../docs/v0.5-implementation-plan.md). Referências: os copycats do
Create (`create:block/copycat_base`, `copycat_base/panel.json`) e a [base da mesa](../modular-table-base/README.md).

Abra `copycat_modular_table.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado, resolução 32×32,
texturas de 16 px com UVs dobradas). Modelado voltado para cima; o blockstate gira para chão, parede e teto.

![Vazia: mesa sozinha (item) e um L de cinco mesas unidas](preview.png)
![O mesmo L com aro = industrial iron block e tampo = stripped oak; a mesa sozinha só com aro](preview-materials.png)

`preview-top.png` mostra o L de cima: o X vira treliça contínua nas emendas, e o aro contorna o conjunto.

> **Estado:** base gerada pelo bootstrap em 2026-12-08, sem refino no Blockbench nem conferência no jogo. O visual
> com materiais é desenhado pelo `CopycatTableModel` (código), que ainda não existe; `render-preview.mjs` simula o
> contrato abaixo.

## Identidade

- **Mesma geometria da base:** um cubo `[0,0,0]–[16,4,16]` (`PanelCoordinates.SURFACE = 4`), o Wire Connector `SLIM`
  continua encaixando na borda.
- **Visual vazio = nosso copycat base**, na rampa de andesito (a mais próxima do cinza-esverdeado do Create), **opaco**:
  moldura de 2 px com X no miolo, como `create:block/copycat_base`, mas sem o miolo transparente (a mesa não pode
  ficar vazada sob os módulos nem em sublevel). A textura do Create não é usada: o miolo dela é transparente e a
  moldura dela não emenda entre mesas unidas.
- **Aro vazio:** lábio de 1 px (claro em cima/esquerda, sombreado embaixo/direita) + sulco escuro de 1 px; tiras sem
  arremate nas pontas. **Cantos:** cantoneiras 2×2 iguais nos quatro cantos (guia §3), que leem bem com ou sem
  emenda, então o canto não depende do estado dos vizinhos.
- **Tampo vazio:** X claro com vizinhos de luz e sombra, função só do pixel (período 16, como a madeira da base):
  quadrados de tampo vazio de mesas diferentes emendam sem costura e viram treliça.

## Texturas (16×16, 100% andesito)

| Textura | Papel |
| --- | --- |
| `copycat_modular_table` | Face da frente vazia: aro + tampo. Item, partícula e fallback do aro na frente |
| `copycat_modular_table_top` | Só o tampo (treliça). Fallback do TOP; fundo do modelo estático |
| `copycat_modular_table_side` | Faixa lateral (lábio, rebites, pé escuro) repetida a cada 4 linhas; o modelo usa as linhas 12–16 |

O miolo `2..13` de `copycat_modular_table` é idêntico ao de `copycat_modular_table_top` (o teste confere).

## Contrato com o código: partição da face (CopycatTableModel)

Modelo estático `copycat_modular_table.json`, FACING = UP: `up` = `copycat_modular_table` UV `[0,0,16,16]`;
`north/south/east/west` = `copycat_modular_table_side` UV `[0,12,16,16]`; `down` = `copycat_modular_table_top` UV
`[0,0,16,16]` com `cullface: down`. O blockstate só gira esse modelo, então o modelo dinâmico recebe os quads já
girados e classifica pela direção: `quad.getDirection() == facing` é a **frente**, `== facing.getOpposite()` é o
**fundo**, as outras quatro são **laterais**.

**Frente** — 9 regiões. Coordenadas da face em UV da frente (u = x e v = z em FACING = UP, 0–16; é o mesmo espaço
dos quartos de `ModularTableModels.split`): o vizinho de cada borda é a direção de mundo de −u, +u, −v, +v,
obtida dos cantos do quad como em `split` (vale para todas as rotações):

| Região | Caixa UV `[u0,v0,u1,v1]` | Volume (FACING = UP) | Material |
| --- | --- | --- | --- |
| centro | `[2,2,14,14]` | `x 2–14, z 2–14, y = 4` | **TOP** sempre |
| tira −v (norte em UP) | `[2,0,14,2]` | `x 2–14, z 0–2` | TOP se `joined(−v)`, senão **RIM** |
| tira +v (sul) | `[2,14,14,16]` | `x 2–14, z 14–16` | TOP se `joined(+v)`, senão RIM |
| tira −u (oeste) | `[0,2,2,14]` | `x 0–2, z 2–14` | TOP se `joined(−u)`, senão RIM |
| tira +u (leste) | `[14,2,16,14]` | `x 14–16, z 2–14` | TOP se `joined(+u)`, senão RIM |
| canto −u−v | `[0,0,2,2]` | `x 0–2, z 0–2` | TOP só se `joined(−u) && joined(−v) && joined(−u−v)`; senão RIM |
| canto +u−v | `[14,0,16,2]` | `x 14–16, z 0–2` | TOP só se `+u`, `−v` e a diagonal `+u−v` |
| canto −u+v | `[0,14,2,16]` | `x 0–2, z 14–16` | TOP só se `−u`, `+v` e a diagonal `−u+v` |
| canto +u+v | `[14,14,16,16]` | `x 14–16, z 14–16` | TOP só se `+u`, `+v` e a diagonal `+u+v` |

`joined` = `TableConnections.joined(mask, …)`, com o mesmo `mask` da base (mesas normais e copycat se unem se o
`FACING` for igual). Isso reproduz os cinco estados de `TableConnections.tile` por quarto: o aro da base também tem
2 px (contorno + bisel), sem arremate nas pontas, e o canto côncavo (`INNER`) é exatamente o quadrado 2×2 de aro
que sobra quando as duas bordas se unem e a diagonal falta.

**Laterais** (`16×4`): somem quando há mesa unida naquela direção (como na base); senão, RIM inteiro, UV
`[0,12,16,16]`. **Fundo:** RIM inteiro, UV `[0,0,16,16]`.

**Como amostrar.** Cada região é um sub-quad do quad original, com a mesma interpolação de posição e UV que
`split` usa, e a UV da região relativa ao sprite (`u/16`, `v/16`):

- com material: o sprite do quad do material na mesma direção de mundo (como o `CopycatModel` do Create), nas
  mesmas coordenadas relativas da região — o tampo de carvalho na região `[2,2,14,14]` usa `[2,2,14,14]` do sprite
  de carvalho, e assim emenda com o vizinho; laterais usam `[0,12,16,16]`, a UV padrão de um cubo `y 0–4`;
- **RIM vazio:** o próprio quad estático recortado (sprite `copycat_modular_table` na frente,
  `copycat_modular_table_side` nas laterais, `copycat_modular_table_top` no fundo);
- **TOP vazio:** sprite `copycat_modular_table_top` nas coordenadas da região.

Sem material em nenhuma das partes e sem vizinho, o resultado é o quad estático intacto (a frente inteira é
`copycat_modular_table`). Tint: os quads de cada parte herdam o `tintIndex` do quad do material, separado por faixa
de RIM e TOP como no plano §2.3; os quads vazios não têm tint.

## Exportação

```powershell
node blockbench/copycat-modular-table/create-base-model.mjs   # só enquanto não houver refino
node blockbench/copycat-modular-table/export-assets.mjs
node blockbench/copycat-modular-table/render-preview.mjs
```

O export grava `models/block/copycat_modular_table.json` (com `cullface: down` no fundo, como a base), os três PNGs,
`blockstates/copycat_modular_table.json` (a mesma estrutura de `modular_table_base.json`: seis `facing`) e
`models/item/copycat_modular_table.json`. Os mapas de pixel ficam em `copycat-textures.mjs`. `render-preview.mjs`
porta a tabela acima (`copycatTable`) e serve de referência executável para o modelo Java.

Mudou a geometria? Ela precisa continuar igual à de `modular_table_base` (`CopycatModularTableAssetsTest` compara
os dois). Mudou a partição? Atualize este README, `render-preview.mjs` e o teste.

## Pendente

- Refino de pixels no Blockbench e conferência do `.bbmodel` aberto nele.
- Código: `CopycatTableModel` (a partição acima), tint, render types e o destaque da zona alvo.
- Validação no jogo: mesa vazia, com aro e tampo de blocos variados (opacos, cutout, translúcidos, tingidos), unida a
  mesas copycat e normais, em chão, parede e teto e em sublevel.
- Mesa normal unida a uma copycat: cada uma desenha o próprio aro/tampo; a emenda entre o latão da base e o
  material da copycat é esperada (não há aro na junta, como entre duas mesas normais).
