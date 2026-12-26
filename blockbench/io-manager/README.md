# I/O Manager — fonte visual (v1, beta 6)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 7 (família latão,
o tier "smart"). Referências diretas: brass casing e stock ticker do Create.

Abra `io_manager.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado, resolução
32×32). Modelado de frente para o norte; a blockstate gira pelo yaw.

![I/O Manager](preview.png)

## Identidade

| Pista | Leitura |
| --- | --- |
| Material | latão na frente e no topo, andesito nas laterais |
| Peça funcional | tela escura com uma lista (marcador azul e linha de pergaminho) |
| Redstone | nenhum: o bloco só mostra |
| Traseira | socket de dados 4×4 |
| Tampa | `create:block/brass_casing` |

## Peças

| Elemento | Volume | Material |
| --- | --- | --- |
| `body` | `[0,0,0]–[16,16,16]` | cubo cheio |

## Texturas

`io_manager.png`, 32×32: frente `0,0–16,16`, lateral `16,0–32,16`, traseira `0,16–16,32`, fundo
`16,16–32,32`. O topo usa `create:block/brass_casing`; para o Blockbench mostrá-la, extraia uma
cópia local em `reference/create-textures/brass_casing.png` (fora do git).

## Exportação

```powershell
node blockbench/io-manager/create-base-model.mjs   # só para recriar do zero
node blockbench/io-manager/export-assets.mjs        # .bbmodel -> JSON + PNG do mod
node blockbench/io-manager/render-preview.mjs      # preview.png
```

## Mudou a geometria?

O bloco usa a forma de cubo cheio; ajuste `IoManagerBlock` se deixar de ser e rode `IoAssetsTest`.

## Pendente

Preview renderizado localmente; o `.bbmodel` foi escrito por script e ainda não foi aberto no app
do Blockbench. Falta validação no jogo.
