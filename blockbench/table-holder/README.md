# Table Holder — fonte visual (v0.5.0-beta.6; junta esférica na v0.6.0-beta.2; ferro industrial + latão)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seções 7 (família), 8.3 (socket de
dados) e 9.1 (espessura da mesa). Plano: [v0.5, beta 6, seção 3](../../docs/v0.5-implementation-plan.md).
Referências diretas: Avionics Computer (ferro dominante, latão no acabamento), peças pesadas de ferro industrial
do Aeronautics, Wire Connector (socket flush e flange 6×6).

Abra `table_holder.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado, resolução 32×32, atlas
de 32 px 1:1). Modelado com **FACING = UP**: a mesa fica no bloco de cima, e `y = 16` é a face de baixo dela. O
blockstate gira como uma end rod (mesmas rotações dos nós de fio).

![Sozinho: teto, parede e chão](preview.png)
![Sob uma mesa de chão, Wire Connector no socket leste](preview-table.png)
![T-T-T sobre AR-H-AR, conector no socket norte](preview-cantilever.png)

Outras vistas: `preview-table-front.png` (de lado, mostra o empilhamento) e `preview-wall.png` (painel de parede
visto de trás: o holder entra na parede e mostra o socket da face oposta à mesa).

> **Estado:** base gerada pelo bootstrap em 2026-12-08; junta esférica gerada pelo bootstrap em 2026-12-13. Sem
> refino no Blockbench nem conferência no jogo.

## Identidade

- **Pedestal em camadas** (guia §3: base + corpo + tampa) com uma **junta esférica** no corpo: pé largo de ferro com
  um assento de latão em quadrados concêntricos, luva de ferro, esfera de latão, e o colar e a flange de montagem de
  ferro. Lê como "o suporte articulado onde o painel é parafusado".
- **Peça funcional = a esfera** (guia §3, partes móveis): latão polido com brilho à esquerda do centro, para ler
  redonda; o copo do soquete (`collar`, ferro) cobre a metade de cima dela, com o aro no centro
  da esfera: girando em torno desse centro, o copo nunca solta da esfera (o colar raso da primeira versão soltava a 45°).
- **Flange de ferro logo abaixo da mesa**, recuada 2 px: uma linha escura separa a faixa de latão de 4 px da mesa da
  esfera de latão. Uma flange de latão (primeira tentativa) emendava com a borda da mesa e lia como mesa mais grossa.
- **Sockets de dados** (§8.3, anel 4×4 com miolo 2×2 num bezel de 6×6) nas quatro laterais do pé e no fundo. O pé
  ocupa o bloco inteiro no plano, então todo socket fica **rente à face do bloco**, como nos sensores: a flange 6×6
  do Wire Connector assenta sem fresta e a haste dele entra 2 px no pé.
- Rebites de latão de 1 px nos cantos do pé e parafusos de latão na flange. Sem redstone, sem emissão, sem vidro.

## Peças

Partes quadradas e centradas no plano da face (`{min, max}` nos dois eixos do plano) e `low..high` ao longo de
FACING, exatamente como `WireNodeBlock.box`:

| Elemento | `{min, max, low, high}` | Volume (FACING = UP) | Material | Na inclinação |
| --- | --- | --- | --- | --- |
| `foot` | `{0, 16, 0, 8}` | `[0,0,0]–[16,8,16]` | Ferro industrial: moldura, rebites de latão, socket em cada lateral e no fundo; no topo, o assento de latão | Fica |
| `sleeve` | `{6, 10, 7, 12}` | `[6,7,6]–[10,12,10]` | Ferro; entra 1 px no pé (sem base coplanar) e o topo fica dentro da esfera | Inclina em torno do topo do pé (8 px) |
| `rod` | `{7, 9, 0, 12}` | `[7,0,7]–[9,12,9]` | Latão; só no modelo `table_holder_rod` (escondida no repouso) | Sai da luva até a esfera (12 px de curso) |
| `ball` | `{5, 11, 10, 14}` | `[5,10,5]–[11,14,11]` | Latão polido; centro a 12 px = pivô da junta | Na ponta da haste: segue o ponto da esfera do painel e inclina com a haste |
| `collar` | `{4, 12, 12, 15}` | `[4,12,4]–[12,15,12]` | Ferro: copo do soquete sobre a metade de cima da esfera, aro no centro dela | Gira com o painel em torno da esfera; o aro no centro mantém a esfera presa em qualquer ângulo |
| `flange` | `{2, 14, 15, 16}` | `[2,15,2]–[14,16,14]` | Ferro: borda com dois parafusos de latão; topo = chapa com parafusos e ressalto central | Gira com o painel |

6 cubos (5 no modelo do bloco), coordenadas inteiras, sem rotação, sem `cullface` (`SensorModelChecks.assertGuideRules`).
Tampas que ficam dentro de outra peça ficam desligadas.

### Modelos das peças (junta esférica)

O export corta o mesmo JSON em modelos avulsos, que o renderer da mesa desenha com o painel inclinado
(`TableHolderModels`, registrados em `ModelEvent.RegisterAdditional`):

| Modelo | Cubos | Uso |
| --- | --- | --- |
| `table_holder` | foot, sleeve, ball, collar, flange | Bloco em repouso (`tilted=false`) e item |
| `table_holder_foot` | foot | Bloco com o painel inclinado (`tilted=true`) e prévia da tela |
| `table_holder_head` | collar, flange | Gira com o painel (pivô no centro da esfera) |
| `table_holder_ball` | ball | Transladada para onde o painel leva a esfera |
| `table_holder_sleeve` | sleeve | Inclinada em torno do topo do pé |
| `table_holder_rod` | rod | Do centro da esfera para baixo, no eixo da luva |

O pivô (`PanelTiltFrame.BALL = 12/16`), o topo do pé (`FOOT_TOP = 8/16`) e o curso da haste (`MAX_EXTENSION = 12/16`)
são constantes do código; o `TableHolderAssetsTest` confere que batem com o modelo.

## Texturas

`table_holder.png` (32×32, 1 texel = 1 unidade; 100% ferro industrial, metal escuro e latão):

| Região (px) | Face |
| --- | --- |
| `[0,0]–[16,16]` | topo do pé: no miolo, o assento da esfera (aro de ferro, anel de latão, furo escuro da luva) |
| `[0,16]–[16,32]` | fundo do pé, com o socket no meio |
| `[16,0]–[28,12]` | topo da flange; também a face de baixo dela; o miolo `[18,2]–[26,10]` é a face de baixo do colar |
| `[16,12]–[32,20]` | lateral do pé, 16×8, socket com centro em `y = 4` |
| `[28,0]–[32,5]` | lateral da luva, 4×5 |
| `[28,5]–[32,9]` | topo da luva, 4×4, com o furo da haste |
| `[16,20]–[22,26]` | fundo da esfera, 6×6, com o furo |
| `[22,20]–[28,24]` | lateral da esfera, 6×4 |
| `[22,24]–[30,27]` | lateral do colar (copo do soquete), 8×3, lábio escuro no aro |
| `[16,28]–[28,29]` | lateral da flange, 12×1, com os parafusos |
| `[30,20]–[32,32]` | lateral da haste, 2×12 |

## Contrato com o código (TableHolderBlock)

**Forma (colisão = seleção):** a união das cinco partes de `PARTS` (pé, luva, esfera abaixo do copo, copo do soquete,
flange), com a mesma conversão de `WireNodeBlock.box(facing, min,
max, low, high)`. Em unidades 0–16:

| facing | VoxelShape |
| --- | --- |
| up | `box(0, 0, 0, 16, 8, 16)` ∪ `box(6, 8, 6, 10, 10, 10)` ∪ `box(5, 10, 5, 11, 12, 11)` ∪ `box(4, 12, 4, 12, 15, 12)` ∪ `box(2, 15, 2, 14, 16, 14)` |
| down | `box(0, 8, 0, 16, 16, 16)` ∪ `box(6, 6, 6, 10, 8, 10)` ∪ `box(5, 4, 5, 11, 6, 11)` ∪ `box(4, 1, 4, 12, 4, 12)` ∪ `box(2, 0, 2, 14, 1, 14)` |
| north | `box(0, 0, 8, 16, 16, 16)` ∪ `box(6, 6, 6, 10, 10, 8)` ∪ `box(5, 5, 4, 11, 11, 6)` ∪ `box(4, 4, 1, 12, 12, 4)` ∪ `box(2, 2, 0, 14, 14, 1)` |
| south | `box(0, 0, 0, 16, 16, 8)` ∪ `box(6, 6, 8, 10, 10, 10)` ∪ `box(5, 5, 10, 11, 11, 12)` ∪ `box(4, 4, 12, 12, 12, 15)` ∪ `box(2, 2, 15, 14, 14, 16)` |
| west | `box(8, 0, 0, 16, 16, 16)` ∪ `box(6, 6, 6, 8, 10, 10)` ∪ `box(4, 5, 5, 6, 11, 11)` ∪ `box(1, 4, 4, 4, 12, 12)` ∪ `box(0, 2, 2, 1, 14, 14)` |
| east | `box(0, 0, 0, 8, 16, 16)` ∪ `box(8, 6, 6, 10, 10, 10)` ∪ `box(10, 5, 5, 12, 11, 11)` ∪ `box(12, 4, 4, 15, 12, 12)` ∪ `box(15, 2, 2, 16, 14, 14)` |

`PARTS = {{0, 16, 0, 8}, {6, 10, 8, 10}, {5, 11, 10, 12}, {4, 12, 12, 15}, {2, 14, 15, 16}}` e `SOCKET_HEIGHT = 4` são
constantes públicas de `TableHolderBlock`. Com `tilted=true` a forma é só o pé (`footShape`): o resto se move com o
painel e é desenhado pelo renderer da mesa.
O bloco não é cheio: a oclusão precisa seguir a forma (o padrão de `Block`), e a face de cima da flange não é
`isFaceSturdy` (a mesa sobrevive pela regra explícita do holder, plano §3.2).

**Sockets (`CableSocketProvider.cableSocket`)**, em pixels (divida por 16), no plano da face do bloco, como nos
sensores. Regra: na face do eixo de FACING, o centro da face; nas outras quatro, o centro da face com a coordenada do
eixo de FACING a **4 px da base do pé** (`4` se FACING é positivo — up/south/east —, `12` se negativo):

| facing \ face | up | down | north | south | west | east |
| --- | --- | --- | --- | --- | --- | --- |
| up | — (mesa) | (8,0,8) | (8,4,0) | (8,4,16) | (0,4,8) | (16,4,8) |
| down | (8,16,8) | — (mesa) | (8,12,0) | (8,12,16) | (0,12,8) | (16,12,8) |
| north | (8,16,12) | (8,0,12) | — (mesa) | (8,8,16) | (0,8,12) | (16,8,12) |
| south | (8,16,4) | (8,0,4) | (8,8,0) | — (mesa) | (0,8,4) | (16,8,4) |
| west | (12,16,8) | (12,0,8) | (12,8,0) | (12,8,16) | — (mesa) | (16,8,8) |
| east | (4,16,8) | (4,0,8) | (4,8,0) | (4,8,16) | (0,8,8) | — (mesa) |

Na face da mesa (`face == facing`) devolva o centro da face (`(8,16,8)` em UP): sem mesa, um conector assenta no
centro da flange (12×12, a flange 6×6 dele cabe). Em código, o mesmo molde de `WireNodeBlock.tableEdgeSocket`:

```java
Vec3 centre = new Vec3(.5 + .5 * face.getStepX(), .5 + .5 * face.getStepY(), .5 + .5 * face.getStepZ());
if (face.getAxis() == facing.getAxis()) return centre;
double along = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 4 / 16.0 : 1 - 4 / 16.0;
return switch (facing.getAxis()) {
    case X -> new Vec3(along, centre.y, centre.z);
    case Y -> new Vec3(centre.x, along, centre.z);
    case Z -> new Vec3(centre.x, centre.y, along);
};
```

O Wire Connector no holder é o normal (com flange), não o `SLIM`: `SLIM` continua só para borda de mesa.

## Exportação

```powershell
node blockbench/table-holder/create-base-model.mjs   # só enquanto não houver refino
node blockbench/table-holder/export-assets.mjs
node blockbench/table-holder/render-preview.mjs
```

O export grava `models/block/table_holder.json` (sem a haste), os cinco modelos de peça, `textures/block/table_holder.png`,
`blockstates/table_holder.json` (seis `facing` × `tilted`, rotações de end rod via `_tools/wire-nodes.mjs`; `tilted=true`
usa `table_holder_foot`) e `models/item/table_holder.json` (herda o bloco,
display padrão de bloco cheio). `render-preview.mjs` usa `_tools/render-scene.mjs`: render plano, sem AO nem shader;
a regra dos sockets está portada nele (`socket()`), e as mesas unidas usam os quartos de `TableConnections`.

Mudou a geometria? Atualize as formas e os sockets de `TableHolderBlock` e rode `TableHolderAssetsTest`.

## Pendente

- Refino de pixels no Blockbench (a fonte é a do bootstrap) e conferência do `.bbmodel` aberto no Blockbench.
- Código entregue (`TableHolderBlock`, regras em `TableSupport`, rede, receita, lang, loot, Ponder `table_holder`); `TableHolderAssetsTest` e `TableHolderBlockTest` leem as constantes do bloco.
- Validação no jogo: chão, parede e teto, com mesa e conector, em sublevel do Aeronautics, de dia e de noite.
- Junta esférica: conferir no jogo a inclinação animada com 1 e 2 suportes, a haste saindo da luva, o colar girando
  sem frestas na esfera, e a prévia da tela de inclinação. `render-tilt.mjs` gera `preview-tilt*.png` (um suporte a 0/25/45°, de cima e de baixo, e dois suportes a 25°) com
  as mesmas transformações do renderer; os outros `preview*.png` mostram só o repouso.
