# Altimeter Module 2×2 e Vertical Speed Indicator 2×2 (v1)

Os instrumentos do [1×1](../altimeter-module-1x1/README.md) na carcaça do Attitude Indicator / Navigation Display
2×2 (2026-12-16). Segue o guia visual v2.1, §9.2 a §9.5. Geometria e pintura em `housing.mjs` (cópia do script do
Navigation Display, que é o Attitude v3 com outra lente); o VSI 2×2 usa a mesma carcaça
([pasta](../vertical-speed-indicator-module-2x2/)).

## Modelos

| Modelo | Montagem | Forma |
| --- | --- | --- |
| `altimeter_2x2_desk` / `vertical_speed_indicator_2x2_desk` | mesa de chão | cunha 10×12×10 de 5 cubos (plinto, caixa, tampo a 22,5°, tela sólida, viseira) |
| `altimeter_2x2_wall` / `vertical_speed_indicator_2x2_wall` | parede, teto | placa 10×3×10 de 2 cubos |

- Atlas 32×32 por módulo (`altimeter_2x2_module`, `altimeter_2x2_module_alert`, `vertical_speed_indicator_2x2_module`),
  100% paleta: ferro pintado e latão polido como no Attitude.
- Lente 8×8: mostrador apagado (anel fraco, cubo central, reflexo azul); o altímetro marca o bug em latão no aro, o VSI
  o zero às 9 h. O renderer desenha a tela por cima (`AltitudeDisplayRenderer.Lens.DESK_2X2` em z 13,02, centro y 7;
  `PLATE_2X2` em y 3,02).
- LED de alerta do altímetro: 2 px na fileira clara da face sul do plinto (cunha) ou da caixa (placa), região
  `front` do atlas, pixels (26, 21) e (27, 21); `_alert` só troca a textura. O VSI tem a face lisa.
- Item: medidor de bolso próprio ([altitude-instrument-items](../altitude-instrument-items/README.md)), com os
  acabamentos gerados aqui. `custom_model_data`: 1 placa, 2 cunha, 3 placa acesa, 4 cunha acesa (VSI: 1 e 2).

![Cunhas: altímetro aceso e VSI](preview.png) ![Perfil](preview-side.png) ![Placas](preview-plate.png)

| Chão | Parede | Teto |
| --- | --- | --- |
| ![chão](preview-floor.png) | ![parede](preview-wall.png) | ![teto](preview-ceiling.png) |

Os renders mostram só a lente pintada; a tela (quadro `DETAILED`) está na prancha do 1×1.

## Acabamentos

`variants/finishes.mjs`: latão e andesito pela regra do Attitude/ND (ferro para a rampa do acabamento, acentos de latão
para o aro, madeira no tampo e nas costas), preservando a lente e o LED (apagado e aceso).

![Acabamentos](variants/preview-finishes.png)

## Exportação

```powershell
node blockbench/altimeter-module-2x2/create-base-model.mjs                  # só para recriar do zero
node blockbench/vertical-speed-indicator-module-2x2/create-base-model.mjs   # idem
node blockbench/altimeter-module-2x2/export-assets.mjs
node blockbench/vertical-speed-indicator-module-2x2/export-assets.mjs
node blockbench/altimeter-module-2x2/variants/finishes.mjs
node blockbench/_tools/variant-item-overrides.mjs
node blockbench/altimeter-module-2x2/render-preview.mjs
```

Testes: `AltitudeInstrumentAssetsTest` (geometria, densidade, lente, paridade `_alert`, overrides do item) e
`ModuleVariantAssetsTest` (acabamentos).

## Pendências

- Gerado pelo script, sem refino no Blockbench; falta abrir os `.bbmodel` no Blockbench e validar no jogo.
