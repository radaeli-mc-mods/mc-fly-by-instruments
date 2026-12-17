# EICAS Screen Tile — estudo da carcaça (2026-12-17)

Estudo pedido no [plano do EICAS](../../../docs/eicas-plan.md#11-itens-a-modelar-e-texturizar), §11: três direções
para a carcaça da tela fundida, vistas como tile 1×1, tela 3×2 numa mesa e tela 6×4 em quatro mesas unidas, ao lado do
Navigation Display e do Attitude Indicator, de dia e de noite. A lente leva um esboço do display (painéis, arcos,
barras e linhas de CAS sem texto); o estilo dos widgets foi estudado no próprio `EicasDisplayLayout`
([prancha](../display-preview.png)).

```powershell
node blockbench/eicas-screen-tile/proposals/build-proposals.mjs
```

| Direção | Ideia | Leitura |
| --- | --- | --- |
| **A · Aro de latão contínuo** (escolhida) | O altímetro 1×1 crescido: aro de latão de 1 px em volta da lente com cantos mais claros, faixa de latão nas laterais sobre a base de metal escuro | Irmã do ND e do Attitude (mesmo aro claro sobre carcaça escura); a tela fundida e o tile 1×1 leem como a mesma peça |
| B · Moldura de ferro rebitada | Aro de ferro industrial com rebite de latão a cada 8 unidades | Lê como FMS, não como display; os rebites viram ruído em telas grandes |
| C · Bezel escuro fino | O aro é a borda escura da lente, só um pino de latão nos cantos | Some contra a lente escura e a madeira da mesa: a tela perde o contorno a 2 blocos |

![Comparação 6×4: A, B e C de dia (em cima) e de noite](renders/compare-6x4.png)

Renders individuais em `renders/` (`*_3x2`, `*_6x4`, `*_night`, `*_corner`, e o atlas de cada direção).
