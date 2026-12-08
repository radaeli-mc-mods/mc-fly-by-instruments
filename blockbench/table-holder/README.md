# Table Holder — fonte visual (v0.5.0-beta.6, ferro industrial + latão)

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

> **Estado:** base gerada pelo bootstrap em 2026-12-08, sem refino no Blockbench nem conferência no jogo.

## Identidade

- **Pedestal em três camadas** (guia §3: base + corpo + tampa): pé largo de ferro, pescoço de latão, flange de
  montagem de ferro. Lê como "o suporte onde o painel é parafusado".
- **Flange de ferro logo abaixo da mesa**, recuada 2 px: uma linha escura separa a faixa de latão de 4 px da mesa do
  pescoço de latão. Uma flange de latão (primeira tentativa) emendava com a borda da mesa e lia como mesa mais grossa.
- **Sockets de dados** (§8.3, anel 4×4 com miolo 2×2 num bezel de 6×6) nas quatro laterais do pé e no fundo. O pé
  ocupa o bloco inteiro no plano, então todo socket fica **rente à face do bloco**, como nos sensores: a flange 6×6
  do Wire Connector assenta sem fresta e a haste dele entra 2 px no pé.
- Rebites de latão de 1 px nos cantos do pé e parafusos de latão na flange. Sem redstone, sem emissão, sem vidro.

## Peças

Partes quadradas e centradas no plano da face (`{min, max}` nos dois eixos do plano) e `low..high` ao longo de
FACING, exatamente como `WireNodeBlock.box`:

| Elemento | `{min, max, low, high}` | Volume (FACING = UP) | Material |
| --- | --- | --- | --- |
| `foot` | `{0, 16, 0, 8}` | `[0,0,0]–[16,8,16]` | Ferro industrial: moldura, rebites de latão, socket em cada lateral e no fundo |
| `neck` | `{4, 12, 8, 13}` | `[4,8,4]–[12,13,12]` | Latão, arestas em bisel; tampas desligadas (encostam no pé e na flange) |
| `head` | `{2, 14, 13, 16}` | `[2,13,2]–[14,16,14]` | Ferro: faixa com dois parafusos de latão; topo = chapa com parafusos e ressalto central |

3 cubos, coordenadas inteiras, sem rotação, sem `cullface` (`SensorModelChecks.assertGuideRules`).

## Texturas

`table_holder.png` (32×32, 1 texel = 1 unidade; 100% ferro industrial, metal escuro e latão):

| Região (px) | Face |
| --- | --- |
| `[0,0]–[16,16]` | topo do pé (o miolo 8×8 fica sob o pescoço; cordão de solda em volta) |
| `[0,16]–[16,32]` | fundo do pé, com o socket no meio |
| `[16,0]–[28,12]` | topo da flange; também a face de baixo dela (só os dois anéis externos aparecem em volta do pescoço) |
| `[16,12]–[32,20]` | lateral do pé, 16×8, socket com centro em `y = 4` |
| `[16,20]–[24,25]` | lateral do pescoço, 8×5 |
| `[16,25]–[28,28]` | lateral da flange, 12×3 |

## Contrato com o código (TableHolderBlock)

**Forma (colisão = seleção):** a união das três partes, com a mesma conversão de `WireNodeBlock.box(facing, min,
max, low, high)`. Em unidades 0–16:

| facing | VoxelShape |
| --- | --- |
| up | `box(0, 0, 0, 16, 8, 16)` ∪ `box(4, 8, 4, 12, 13, 12)` ∪ `box(2, 13, 2, 14, 16, 14)` |
| down | `box(0, 8, 0, 16, 16, 16)` ∪ `box(4, 3, 4, 12, 8, 12)` ∪ `box(2, 0, 2, 14, 3, 14)` |
| north | `box(0, 0, 8, 16, 16, 16)` ∪ `box(4, 4, 3, 12, 12, 8)` ∪ `box(2, 2, 0, 14, 14, 3)` |
| south | `box(0, 0, 0, 16, 16, 8)` ∪ `box(4, 4, 8, 12, 12, 13)` ∪ `box(2, 2, 13, 14, 14, 16)` |
| west | `box(8, 0, 0, 16, 16, 16)` ∪ `box(3, 4, 4, 8, 12, 12)` ∪ `box(0, 2, 2, 3, 14, 14)` |
| east | `box(0, 0, 0, 8, 16, 16)` ∪ `box(8, 4, 4, 13, 12, 12)` ∪ `box(13, 2, 2, 16, 14, 14)` |

Sugestão: `PARTS = {{0, 16, 0, 8}, {4, 12, 8, 13}, {2, 14, 13, 16}}` e `SOCKET_HEIGHT = 4` como constantes públicas
de `TableHolderBlock`; o `TableHolderAssetsTest` repete esses números e pode passar a ler as constantes.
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

O export grava `models/block/table_holder.json`, `textures/block/table_holder.png`, `blockstates/table_holder.json`
(seis `facing`, rotações de end rod via `_tools/wire-nodes.mjs`) e `models/item/table_holder.json` (herda o bloco,
display padrão de bloco cheio). `render-preview.mjs` usa `_tools/render-scene.mjs`: render plano, sem AO nem shader;
a regra dos sockets está portada nele (`socket()`), e as mesas unidas usam os quartos de `TableConnections`.

Mudou a geometria? Atualize as formas e os sockets de `TableHolderBlock` e rode `TableHolderAssetsTest`.

## Pendente

- Refino de pixels no Blockbench (a fonte é a do bootstrap) e conferência do `.bbmodel` aberto no Blockbench.
- Código entregue (`TableHolderBlock`, regras em `TableSupport`, rede, receita, lang, loot, Ponder `table_holder`); `TableHolderAssetsTest` e `TableHolderBlockTest` leem as constantes do bloco.
- Validação no jogo: chão, parede e teto, com mesa e conector, em sublevel do Aeronautics, de dia e de noite.
