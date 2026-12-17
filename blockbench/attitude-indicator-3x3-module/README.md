# Attitude Indicator 3×3 (módulo da mesa)

**v1 (2026-12-07, beta 5).** Variante grande do [Attitude Indicator 2×2](../attitude-indicator-module/README.md):
ocupa a mesa inteira (3×3 células), usa os mesmos dados (`AttitudeIndicatorData`, inclusive o modo de display
`AUTO`/`DAY`/`NIGHT`) e a mesma tela. Modelo próprio, nunca o 2×2 esticado (guia §9.5).

## Identidade

- Mesma pintura do 2×2 v3, redesenhada nos tamanhos maiores: ferro pintado com bisel, rebites de latão e
  veneziana só nas laterais, moldura e viseira de latão polido.
- **Carcaça 14×14** (guia §9.2, eixo de 3 células), centrada em X/Z 8.
- **Cunha** (mesa de chão): 12 de altura, como o 2×2, para o topo da tela encostar no topo do bloco. O espaço a mais
  vai para a largura: tela 14×12, **lente 12×10** (X 2..14, Y 1..11, centro Y 6), face em z 15.
- **Placa** (parede e teto): 14×3×14, a mesma lente com 2 px de moldura acima e abaixo.
- O item é o medidor de bolso **quadrado** com o horizonte pintado do item do Attitude (céu, solo de madeira, linha de
  pergaminho e aeronave de latão), em [altitude-instrument-items](../altitude-instrument-items/README.md) (2026-12-17).

## Peças

| Cubo | De → até | Notas |
| --- | --- | --- |
| `base` | [1,0,1] → [15,2,13] | plinto sob a caixa; frente encostada na tela, sem face sul |
| `housing` | [1,2,1] → [15,7,13] | caixa atrás da tela |
| `housing_slope` | [2,3,1] → [14,7,14] | tampo, −22,5° em X na aresta de trás de cima (y 7, z 1); a ponta fica dentro da tela |
| `screen` | [1,0,13] → [15,12,15] | cubo sólido com moldura e lente pintadas na frente |
| `visor` | [1,11,15] → [15,12,16] | lábio de latão sobre a moldura |

Placa: `housing` [1,0,1] → [15,2,15] e `screen` [1,2,1] → [15,3,15].

## Texturas

Um atlas 64×64 (`attitude_indicator_3x3_module.png`), 100% na paleta (§5), compartilhado pela cunha e pela placa.
A partícula é `create:block/industrial_iron_block`, por id.

## O display

O mesmo `AttitudeDisplayLayout` do 2×2, na lente larga `Frame.WIDE` (1,2× a largura, mesma altura) e detalhada:
escada a cada 5° com números nas dezenas, que giram com o roll e só aparecem inteiros. No renderer,
`AttitudeDisplayRenderer.Lens.WIDE`.

![Display 3×3](display-preview.png)

```powershell
$env:FBI_WRITE_PREVIEW_3X3 = "$PWD\blockbench\attitude-indicator-3x3-module\display-preview.png"
.\gradlew.bat test --tests "*AttitudeDisplayLayoutTest"
```

## Exportação

```powershell
node blockbench/attitude-indicator-3x3-module/create-base-model.mjs   # só para recriar do zero
node blockbench/attitude-indicator-3x3-module/export-assets.mjs
node blockbench/attitude-indicator-3x3-module/render-preview.mjs
```

![Cunha](preview.png) ![Placa](preview-wall.png)

**Não rode o `create-base-model.mjs` sobre uma fonte já refinada no Blockbench.**

## Mudou a geometria?

`AttitudeDisplayRenderer.Lens.WIDE` (altura da lente, centro Y, face), `PanelCoordinates.moduleTop` e
`AttitudeIndicator3x3AssetsTest` / `AttitudeDisplayRendererTest`.

## Pendente

- Gerado pelo script; não foi aberto nem refinado no Blockbench.
- Validação no jogo: cunha e placa em todas as faces, display de dia e de noite, leitura a distância.
