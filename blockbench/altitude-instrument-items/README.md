# Medidores de bolso (itens) — fonte visual (v1, ferro industrial + latão)

Itens `altimeter_module`, `vertical_speed_indicator_module`, `altimeter_2x2_module`,
`vertical_speed_indicator_2x2_module`, `turn_coordinator_module`, `turn_coordinator_2x2_module`,
`attitude_indicator_3x3_module`, `navigation_display_module` e `navigation_display_3x3_module` (2026-12-17) no inventário, na mão e no chão. Regra
da família: o tamanho menor de um instrumento que tem versão grande é **redondo**; o maior é **quadrado**. Guia obrigatório:
[guia visual v2.1](../../docs/visual-design-guide.md), seção 9. Segue a linguagem do
[item do Attitude Indicator](../attitude-indicator-item/README.md). Os modelos que a mesa desenha continuam em
[altimeter-module-1x1](../altimeter-module-1x1/README.md) e [altimeter-module-2x2](../altimeter-module-2x2/README.md)
(e nas pastas do VSI); estes são os objetos que o jogador carrega.

Abra os `.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado, resolução 32×32). Modelados
deitados: apoio em Y = 0, centrados em X/Z = 8, norte em Z baixo (topo do ícone).

| Altímetro 1×1 | VSI 1×1 | Turn Coordinator 1×1 | Altímetro 2×2 | VSI 2×2 | Turn Coordinator 2×2 |
| --- | --- | --- | --- | --- | --- |
| ![](altimeter_item-top.png) | ![](vertical_speed_indicator_item-top.png) | ![](turn_coordinator_item-top.png) | ![](altimeter_2x2_item-top.png) | ![](vertical_speed_indicator_2x2_item-top.png) | ![](turn_coordinator_2x2_item-top.png) |

## Por que existe

Os itens herdavam o modelo da mesa. A lente desses modelos é lisa porque a tela é desenhada no jogo, então no
inventário os quatro apareciam como o mesmo quadrado escuro de aro de latão, sem nada que dissesse qual instrumento
era (2026-12-16).

## Identidade

- **Mostrador pintado, um por instrumento** (lente 10×10, rampa da lente escura com o reflexo azul no canto):
  - **Altímetro** (revisto em 2026-12-17): um ponteiro de latão do centro para 1–2 h (diagonal, para não se confundir
    com as asas niveladas do Turn Coordinator) e o tambor contador de pergaminho centrado abaixo, sem marcas no aro.
  - **VSI** (revisto em 2026-12-17): sem ponteiro; só as setas de subida e descida em pergaminho, uma sobre a outra,
    com largura par (ponta 2 px, base 4 px) para ficarem exatamente no centro do mostrador (colunas 3–6, linhas 2–7).
  - **VSI:** uma agulha de latão logo acima do zero às 9 h (subindo), marcas pelo arco e as setas de subida e
    descida em pergaminho no vão da escala às 3 h, como no mostrador do jogo.
  - **Turn Coordinator** (revisto em 2026-12-17): o avião em miniatura visto de trás, nivelado e centrado (asas de
    pergaminho, cubo e deriva de latão), entre as marcas cinza de nível; sem o inclinômetro, que virava ruído.
  - **Attitude Indicator 3×3** (quadrado): o horizonte do [item do Attitude](../attitude-indicator-item/README.md),
    céu na rampa da lente sobre solo de madeira, linha de pergaminho e aeronave de latão.
  - **Navigation Display** (redondo no 2×2, quadrado no 3×3): índice de proa de latão no alto, marcas cardeais cinza
    e a aeronave creme vista de cima no centro.
- **Tamanho pela silhueta:** o 1×1 é **redondo** (caixa e aro octogonais em degraus); o 2×2 é **quadrado**, com
  rebites nos cantos do aro. O mostrador é o mesmo nos dois tamanhos.
- **Só paleta:** nenhum pixel fora das rampas do guia (§5). A carcaça usa `create:block/industrial_iron_block` por id.
- **No inventário** aparece chapado de cima (`gui_light: front`), como o Attitude Indicator e o FMS Compass.

## Peças

| Modelo | Cubos | Volume |
| --- | --- | --- |
| `altimeter_item`, `vertical_speed_indicator_item`, `turn_coordinator_item`, `navigation_display_item` | 5 placas de caixa (z 1–15, chanfro de 2 degraus) + 5 placas de aro | `[1,0,1]–[15,3,15]` |
| `altimeter_2x2_item`, `vertical_speed_indicator_2x2_item`, `turn_coordinator_2x2_item`, `attitude_indicator_3x3_item`, `navigation_display_3x3_item` | 3 placas de caixa (chanfro de 1) + aro 12×12 | `[1,0,1]–[15,3,15]` |

Coordenadas inteiras, sem rotação. A face de uma placa encostada numa vizinha pelo menos tão larga fica desativada.

## Texturas (1 texel = 1 unidade)

`altimeter_item.png`, `vertical_speed_indicator_item.png` e `turn_coordinator_item.png`, atlas **32×32** compartilhado pelo 1×1 e pelo 2×2:
topo da caixa redonda 14×14 em `[0,0]`, topo do aro redondo 12×12 em `[14,0]` (lente em `[15,1]`), topo da caixa
quadrada em `[0,14]`, topo do aro quadrado em `[14,14]` (lente em `[15,15]`), laterais do aro (claro e sombra) 12×1
em `[14,26]` e `[14,27]`. A fonte é o `.bbmodel` redondo; o quadrado precisa ter os mesmos pixels (o exportador
confere).

Os itens 2×2, o do Attitude 3×3 e os do Navigation Display têm acabamentos latão e andesito, gerados por
[`altimeter-module-2x2/variants/finishes.mjs`](../altimeter-module-2x2/variants/finishes.mjs): carcaça e aro mudam,
o mostrador fica. O 1×1 não tem variantes.

## Exportação

```powershell
node blockbench/altitude-instrument-items/export-assets.mjs
node blockbench/altimeter-module-2x2/variants/finishes.mjs
node blockbench/_tools/variant-item-overrides.mjs
node blockbench/altitude-instrument-items/render-preview.mjs
```

`models/item/<módulo>.json` herda o item e passa à mesa os modelos dela por `custom_model_data`
(`ModularTableRenderer.altitudeStack`, igual no 1×1 e no 2×2): **1** plano/placa, **2** cunha, **3** plano/placa
com alerta aceso, **4** cunha acesa (o VSI e o Turn Coordinator só têm 1 e 2). O 0 é o ícone e nunca vai para a mesa.
`create-base-model.mjs` é só o bootstrap: não o rode sobre uma fonte já refinada no Blockbench. Com nomes de modelo
como argumentos, escreve só esses (`node … create-base-model.mjs turn_coordinator_item turn_coordinator_2x2_item`).

Testes: `AltitudeInstrumentAssetsTest`, `TurnCoordinatorAssetsTest` (silhueta redonda × quadrada, densidade 1:1, mostradores diferentes,
overrides) e `ModuleVariantAssetsTest`.

Um mostrador pode ser um mapa só ou `{ round, square }`, quando os dois tamanhos precisarem de pinturas diferentes.
Os dois formatos continuam num único atlas por instrumento, cada um na sua área de lente. **Centralização:** o
mostrador tem 10 px (centro em 4,5); um símbolo central precisa de largura e altura pares para ficar no centro.
