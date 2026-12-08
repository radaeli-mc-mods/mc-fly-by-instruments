# Botão 1×1 — forma `mushroom` (cogumelo)

Forma do [botão 1×1](../../README.md) (guia visual §9.6, contrato em
[module-variants.md](../../../../docs/module-variants.md)): botão cogumelo de emergência.

![Solto e pressionado (1 unidade abaixo, aceso)](preview.png)

![Na mesa: botão padrão à esquerda, cogumelos ao lado](preview-on-table.png)

## Identidade

- **Placa** baixa `4×4×1` de metal escuro com aro de latão.
- **Pescoço** de metal escuro `2×2×2` sob uma **tampa redstone larga** `4×4×1`, com topo em domo pintado (brilho a
  noroeste, borda sudeste escura): escura em repouso, acesa pressionada.
- Pressionada, o renderer desce a tampa 1 unidade (como na padrão): o pescoço entra na placa e a tampa continua 1
  unidade acima dela, sem faces coincidentes, mantendo a silhueta de cogumelo.

## Peças

| Elemento | Volume | Modelo |
| --- | --- | --- |
| `housing` | `[6,0,6]–[10,1,10]` | `_housing`, `_item` |
| `button_neck` | `[7,1,7]–[9,3,9]` (só laterais) | `_cap_off`, `_cap_on`, `_item` |
| `button_cap` | `[6,3,6]–[10,4,10]` | `_cap_off`, `_cap_on`, `_item` |

Três cubos, coordenadas inteiras, altura 4.

## Texturas

`textures/block/variants/mushroom/button_module.png` (solto) e `button_module_on.png` (pressionado), 16×16,
opacas, 100% na paleta; só as regiões da tampa mudam.

## Modelos exportados

`models/block/variants/mushroom/button_module_1x1_{housing,cap_off,cap_on,item}.json`.

## Pipeline

```powershell
node blockbench/button-module-1x1/variants/mushroom/create-base-model.mjs   # só para recriar do zero
node blockbench/button-module-1x1/variants/mushroom/export-assets.mjs
node blockbench/button-module-1x1/variants/mushroom/render-preview.mjs
```

## Pendente

- Refino no Blockbench; validação no jogo (mesa de parede e teto: a face de baixo da tampa fica à vista).
