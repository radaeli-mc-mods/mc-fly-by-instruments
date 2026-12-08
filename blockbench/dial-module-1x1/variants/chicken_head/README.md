# Seletor 1×1 — forma `chicken_head` (bico de pato)

Forma do [seletor 1×1](../../README.md) (guia visual §9.6, contrato em
[module-variants.md](../../../../docs/module-variants.md)): knob "chicken-head" de rádio.

![Knob no mínimo (−135°), no meio (0°) e no máximo (+135°)](preview.png)

![Na mesa: seletor padrão à esquerda, bicos de pato em vários ângulos](preview-on-table.png)

![Vista de cima](preview-top.png)

## Identidade

- **Carcaça e mostrador** iguais aos da padrão (anel de pergaminho com marcas em mín. SW, meio N e máx. SE, vão
  escuro ao sul), numa cópia própria da textura.
- **Cabeça escura** (metal escuro): uma **coroa** `2×2×2` sobre o eixo, um **bico** `2×1×1` que desce um degrau
  para o norte e duas **asas** `1×1×1` atrás do eixo. De cima é uma seta (ponta estreita na frente, cauda larga
  atrás); de lado, um degrau. A silhueta mostra o ângulo (§9.4, regra do knob).
- **Linha de pergaminho** do topo da coroa até a ponta do bico (e a face da frente), como a linha branca do knob de
  rádio. O corpo escuro com linha clara separa a forma, num relance, da lâmina de latão da padrão.

## Peças

| Elemento | Volume | Modelo |
| --- | --- | --- |
| `housing` | `[6,0,6]–[10,2,10]` | `_housing`, `_item` |
| `knob_crown` | `[7,2,7]–[9,4,9]` (sem `down`) | `_knob`, `_item` |
| `knob_pointer` (bico) | `[7,2,6]–[9,3,7]` (sem `down` e `south`) | `_knob`, `_item` |
| `knob_wing_west` | `[6,2,8]–[7,3,9]` (sem `down` e `east`) | `_knob`, `_item` |
| `knob_wing_east` | `[9,2,8]–[10,3,9]` (sem `down` e `west`) | `_knob`, `_item` |

Cinco cubos no item (orçamento 1×1: até 5), altura 4. O knob gira em torno do eixo vertical em X/Z 8, como o padrão
(`ModularTableRenderer.turnKnob`, −135° a +135°); nenhum canto passa de 2,24 unidades do eixo (o mesmo alcance da
lâmina padrão), simétrico em X.

## Textura

`textures/block/variants/chicken_head/dial_module.png` (16×16, opaca, 100% na paleta).

## Modelos exportados

`models/block/variants/chicken_head/dial_module_1x1_{housing,knob,item}.json`.

## Pipeline

```powershell
node blockbench/dial-module-1x1/variants/chicken_head/create-base-model.mjs   # só para recriar do zero
node blockbench/dial-module-1x1/variants/chicken_head/export-assets.mjs
node blockbench/dial-module-1x1/variants/chicken_head/render-preview.mjs
```

## Pendente

- Refino no Blockbench; validação no jogo (giro com o valor, mesa de parede e teto).
