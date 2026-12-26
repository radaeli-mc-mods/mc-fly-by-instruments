# I/O Manager — fonte visual (v2, beta 6)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 7 (família andesito).
Referências diretas: andesite casing e andesite alloy do Create.

Abra `io_manager.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado, resolução
32×32). Modelado de frente para o norte; a blockstate gira pelo yaw.

![I/O Manager](preview.png)

## Identidade

| Pista | Leitura |
| --- | --- |
| Material | um só, andesito; o latão aparece apenas na moldura da tela |
| Peça funcional | tela escura com uma lista (marcador azul e linha de pergaminho) |
| Laterais e traseira | três fileiras de terminais; a traseira soma o socket de dados |
| Tampa | painel rebaixado com quatro cravos |
| Redstone | nenhum: o bloco só mostra |

Na v1 o bloco misturava latão e andesito, e a mistura não funcionou. As fileiras de terminais também
separam o Manager do Network Bridge, que tem laterais lisas e grade de latão no topo.

## Peças

| Elemento | Volume | Material |
| --- | --- | --- |
| `body` | `[0,0,0]–[16,16,16]` | cubo cheio |

## Texturas

`io_manager.png`, 32×32, a única textura do bloco: frente `0,0–16,16`, lateral `16,0–32,16`, traseira
`0,16–16,32`, topo e fundo `16,16–32,32`.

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
