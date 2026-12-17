# Navigation Display 3×3 (módulo da mesa)

**v1 (2026-12-13, v0.6.0-beta.2).** Variante grande do [Navigation Display 2×2](../navigation-display-module/README.md),
gêmea do [Attitude Indicator 3×3](../attitude-indicator-3x3-module/README.md): mesma carcaça cubo por cubo (cunha
14×12×15 com viseira, placa 14×3×14, lente 12×10, atlas 64×64), só a lente pintada com o anel de bússola e a marca
de proa de latão.

O display é o mesmo `NavDisplayLayout` no quadro `Frame.WIDE` de **72×60 DP** (DP constante, não o 2×2 ampliado):
rosa maior com números em 0,6 DP, cantos com rótulo 0,5 + valor 0,75 DP (GS, WPT, DIST, ETA) e nome de todos os
waypoints no mapa. Prévia, comandos e pendências no README do 2×2.

O ícone do item é o medidor de bolso **quadrado** com a pintura do ícone do 2×2 (índice de proa, marcas cardeais e
aeronave vista de cima), em [altitude-instrument-items](../altitude-instrument-items/README.md) (2026-12-17).

![Cunha](preview.png) ![Placa](preview-wall.png) ![Acabamentos](variants/preview-finishes.png)

```powershell
node blockbench/navigation-display-3x3-module/export-assets.mjs
node blockbench/navigation-display-3x3-module/render-preview.mjs
node blockbench/navigation-display-3x3-module/variants/finishes.mjs
```

Pendente: o Attitude 3×3 ainda amplia o quadro de 48 DP; deve migrar para 72×60 DP para os dois combinarem.
