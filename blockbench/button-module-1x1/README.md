# Módulo de botão 1×1 — fonte visual (v2.1)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 9 (módulos da mesa).
Mesma família da [lâmpada 1×1](../lamp-module-1x1/README.md) e do [buzzer 1×1](../buzzer-module-1x1/README.md): metal escuro com aro de latão.

## Identidade

- **Carcaça** quadrada `4×4×2` de metal escuro com moldura de latão de 1 px.
- **Botão** `2×2×2` na rampa redstone: escuro em repouso (`_cap_off`) e aceso brilhante ao pressionar (`_cap_on`), descendo 1 unidade para dentro da carcaça.

## Peças

| Elemento | Volume | Grupo |
| --- | --- | --- |
| `housing` | `[6,0,6]–[10,2,10]` | `housing` |
| `button_cap` | `[7,2,7]–[9,4,9]` | `cap` |

## Textura (1 texel = 1 unidade, 16×16)

- `button_module.png` e `button_module_on.png`, opacas, 100% na paleta (`metal escuro`, `latão`, `redstone`).

## Exportação

```powershell
node blockbench/button-module-1x1/export-assets.mjs
node blockbench/button-module-1x1/render-preview.mjs
```
