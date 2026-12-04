# Módulo seletor rotativo 1×1 — fonte visual (v2.1)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 9 (módulos da mesa).
Mesma família da [lâmpada 1×1](../lamp-module-1x1/README.md) e do [buzzer 1×1](../buzzer-module-1x1/README.md): metal escuro, latão e mostrador em pergaminho.

## Identidade

- **Carcaça** quadrada `4×4×2` de metal escuro com cantos de latão e mostrador superior em **pergaminho** com marcações cinza de escala (`P/X`).
- **Botão rotativo (knob)** `2×2×2` em latão com entalhe indicador de metal escuro na face norte/topo para leitura imediata do ângulo.

## Peças

| Elemento | Volume | Grupo |
| --- | --- | --- |
| `housing` | `[6,0,6]–[10,2,10]` | `housing` |
| `dial_knob` | `[7,2,7]–[9,4,9]` | `knob` |

## Textura (1 texel = 1 unidade, 16×16)

- `dial_module.png`, opaca, 100% na paleta (`metal escuro`, `latão`, `pergaminho`).

## Exportação

```powershell
node blockbench/dial-module-1x1/export-assets.mjs
node blockbench/dial-module-1x1/render-preview.mjs
```
