# Buzzer 1×1 — forma `horn` (corneta)

Forma do [buzzer 1×1](../../README.md) (guia visual §9.6, contrato em
[module-variants.md](../../../../docs/module-variants.md)): corneta pequena de latão sobre a carcaça. Modelo
estático, desenhado pelo item como o buzzer padrão.

![Vista do piloto (sul) e do lado oposto](preview.png)

![Na mesa: buzzer padrão à esquerda, cornetas ao lado](preview-on-table.png)

## Identidade

- **Placa** baixa `4×4×1` de metal escuro com aro de latão de 1 px.
- **Garganta** de latão `2×2×2` atrás (norte, lado longe do piloto) e **campana** `4×3×2` na frente, com a **boca
  virada para o piloto** (sul): lábio de latão claro em volta de um furo escuro `2×2`.
- A boca é a única face escura grande do conjunto, e a silhueta em degrau (garganta baixa, campana alta) lê como
  corneta, contra a caixa de grade do buzzer padrão.

## Peças

| Elemento | Volume | Faces |
| --- | --- | --- |
| `plate` | `[6,0,6]–[10,1,10]` | todas |
| `throat` | `[7,1,6]–[9,3,8]` | sem `down` e sem `south` (dentro da campana) |
| `bell` | `[6,1,8]–[10,4,10]` | sem `down`; `south` = boca |

Três cubos, coordenadas inteiras, altura 4.

## Textura

`textures/block/variants/horn/buzzer_module.png` (16×16, opaca, 100% na paleta: metal escuro e latão).

## Modelos exportados

`models/block/variants/horn/buzzer_module_1x1.json`.

## Pipeline

```powershell
node blockbench/buzzer-module-1x1/variants/horn/create-base-model.mjs   # só para recriar do zero
node blockbench/buzzer-module-1x1/variants/horn/export-assets.mjs
node blockbench/buzzer-module-1x1/variants/horn/render-preview.mjs
```

## Pendente

- Refino no Blockbench; validação no jogo. O emissor de som de `PanelSpatial` usa o topo da tampa padrão (3
  unidades); a corneta tem 4 de altura, sem efeito prático no som.
