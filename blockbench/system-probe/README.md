# System Probe — fonte visual (v1.1, Beta 4)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 8 (receita dos
sensores). Instrumento parafusado num tanque ou bateria, da família dos sensores.

Abra `system_probe.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado,
resolução 32×32). Modelado montado num piso (`facing=up`): a blockstate gira para as outras
cinco faces (down x180; north x90; south x90 y180; west x90 y270; east x90 y90).

![System Probe v1](preview.png)

## Peças

| Elemento | Volume | Leitura |
| --- | --- | --- |
| `flange` | `[3,0,3]–[13,1,13]` | flange de latão apoiada na face do tanque |
| `body` | `[4,1,4]–[12,5,12]` | corpo de ferro industrial com visor escuro e faixa de latão |
| `cap` | `[6,5,6]–[10,6,10]` | tampa de latão com núcleo cinza: é onde o Avionics Wire encaixa |

Três cubos, coordenadas inteiras, sem rotação. A v1.1 (2026-12-06) é cerca de 20% menor que a v1
(flange 10, corpo 8×4, altura total 6) e a tampa virou a boca do fio: o probe é o próprio conector
(`SystemProbeBlock.WIRE_MOUTH` = 6, topo da tampa). Os volumes precisam bater com
`SystemProbeBlock.BOXES` (colisão e seleção) e são conferidos por `SystemProbeAssetsTest`.

## Pipeline

```powershell
node blockbench/system-probe/create-base-model.mjs   # só para recriar do zero
node blockbench/system-probe/export-assets.mjs        # .bbmodel -> JSON + PNG do mod
node blockbench/system-probe/render-preview.mjs      # preview.png
```

## Estado

Preview renderizado localmente; falta validação no jogo nas seis faces.
