# Módulo de chave seletora 1×1 — fonte visual (v2.1)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 9 (módulos da mesa).
Mesma família da [lâmpada 1×1](../lamp-module-1x1/README.md) e do [buzzer 1×1](../buzzer-module-1x1/README.md): metal escuro com aro de latão.

## Identidade

- **Carcaça** quadrada `4×4×2` de metal escuro com aro de latão e fenda de status em redstone de 2 px nas bordas norte e sul, cópias giradas em 180° para o estado ser lido dos dois lados da alavanca (`_off` apagada, `_on` acesa).
- **Indicador emissivo**: grupo `indicator` (`switch_module_1x1_indicator.json`) desenhado no passe `LampRenderTypes.EMISSIVE` com `LightTexture.FULL_BRIGHT` quando ligado, mantendo brilho visível em shaders.
- **Alavanca** separada em dois cubos: haste de ferro industrial (`7..9, 1..3, 7..9`, descendo até dentro da carcaça para inclinar `±28°` sem frestas) e barra superior de latão polido (`6..10, 3..4, 7..9`).

## Peças

| Elemento | Volume | Grupo |
| --- | --- | --- |
| `housing` | `[6,0,6]–[10,2,10]` | `housing` |
| `lever_stem` | `[7,1,7]–[9,3,9]` | `lever` |
| `lever_paddle` | `[6,3,7]–[10,4,9]` | `lever` |
| `indicator_glow` | `[7,1,6]–[9,2,7]` | `indicator` |
| `indicator_glow_south` | `[7,1,9]–[9,2,10]` | `indicator` |

## Textura (1 texel = 1 unidade, 16×16)

- `switch_module.png` e `switch_module_on.png`, opacas, 100% na paleta (`metal escuro`, `latão`, `ferro industrial`, `redstone`).

## Exportação

```powershell
node blockbench/switch-module-1x1/export-assets.mjs
node blockbench/switch-module-1x1/render-preview.mjs
```
