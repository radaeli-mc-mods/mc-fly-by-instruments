# Gauge Module 2×1 — fonte visual (v1 mínima, Beta 4)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 9 (módulos da
mesa). Visual **provisório**: o gauge será redesenhado; esta versão só precisa ler como
instrumento da família dos módulos (metal escuro com aro de latão).

Abra `gauge_module_2x1.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado,
resolução 16×16). Modelado com a mesa voltada para cima: apoio em Y = 0, centro em X/Z = 8.
Footprint 2×1 (10×4); girado, a mesa o usa como 1×2.

![Gauge v1](preview.png)

![Na mesa](preview-on-table.png)

## Peças

| Elemento | Volume | Faces |
| --- | --- | --- |
| `housing` | `[3,0,6]–[13,2,10]` | laterais 10×2 e 4×2, topo 10×4 (aro de latão em volta da lente 8×2), fundo 10×4 |

A barra de leitura **não** faz parte do modelo: o `GaugeModuleRenderer` a desenha sobre a
lente (x 4..12, z 7..9, y 2,02) como display aceso (guia, seção 9.4), em latão `#E4B763`,
âmbar `#FFEB8C` em caution e vermelho `#FD0000` em warning, com marcas de quarto; traços
sem dados.

## Pipeline

```powershell
node blockbench/gauge-module-2x1/create-base-model.mjs   # só para recriar do zero
node blockbench/gauge-module-2x1/export-assets.mjs        # .bbmodel -> JSON + PNG do mod
node blockbench/gauge-module-2x1/render-preview.mjs      # preview.png e preview-on-table.png
```

Não rode `create-base-model.mjs` sobre uma fonte refinada no Blockbench. Exporta
`models/block/gauge_module_2x1.json` (modelo standalone da mesa, também usado pelo item
`gauge_module`) e a textura `gauge_module.png`.

## Estado

Previews renderizados localmente; falta validação no jogo (todas as faces da mesa,
display aceso à noite e com shaders).
