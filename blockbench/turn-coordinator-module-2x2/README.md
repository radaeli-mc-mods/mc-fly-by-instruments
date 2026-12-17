# Turn Coordinator 2×2 (v1, 2026-12-17)

Mesma carcaça do [Altimeter Module 2×2](../altimeter-module-2x2/README.md) (`../altimeter-module-2x2/housing.mjs`),
com a lente própria (`LENS.turn`: asas de latão niveladas no meio e o tubo do inclinômetro embaixo, bola escura no
centro) e a face sul lisa, sem LED. É o que a lente mostra no inventário de variantes e antes do primeiro quadro; no
jogo o [mostrador ao vivo](../turn-coordinator-module-1x1/README.md#mostrador-ao-vivo) cobre a lente.

| Fonte | Export |
| --- | --- |
| `turn_coordinator_2x2_desk.bbmodel` | `models/block/turn_coordinator_2x2_desk.json` (cunha 10×12×10 do Attitude, 5 cubos) |
| `turn_coordinator_2x2_wall.bbmodel` | `models/block/turn_coordinator_2x2_wall.json` (placa 10×3×10, 2 cubos) |

Atlas `textures/block/turn_coordinator_2x2_module.png` (32×32, dono: a cunha). Difere do VSI 2×2 só nos pixels da
lente (o teste confere). Acabamentos latão e andesito gerados por
[`altimeter-module-2x2/variants/finishes.mjs`](../altimeter-module-2x2/variants/finishes.mjs) (cunha, placa e item
quadrado). O ícone é o [item próprio](../altitude-instrument-items/README.md) (`custom_model_data` 1 placa, 2 cunha).

Prévias: [preview.png](preview.png) (cunha ao lado do VSI 2×2), [preview-plate.png](preview-plate.png),
[preview-floor.png](preview-floor.png), [preview-wall.png](preview-wall.png), [preview-ceiling.png](preview-ceiling.png)
(2×2 e 1×1 numa mesa), [preview-side.png](preview-side.png).

```powershell
node blockbench/turn-coordinator-module-2x2/export-assets.mjs
node blockbench/altimeter-module-2x2/variants/finishes.mjs
node blockbench/_tools/variant-item-overrides.mjs
node blockbench/turn-coordinator-module-2x2/render-preview.mjs
```
