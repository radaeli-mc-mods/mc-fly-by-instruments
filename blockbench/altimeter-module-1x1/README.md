# Altimeter Module 1×1 (v1) e carcaça compartilhada com o VSI

Proposta A "Vidro do Attitude", escolhida em 2026-12-15 no [studio](proposals/studio.html) (as três propostas e
os limites delas estão em [proposals/README.md](proposals/README.md)). Segue o guia visual v2.1, §9.2 a §9.4.

## Modelo

Um só modelo para mesa de chão, parede e teto, 4×4×2, 2 cubos, centrado em X/Z 8, apoiado em Y 0:

| Cubo | De → até | Função |
| --- | --- | --- |
| `base` | `[6,0,6]` → `[10,1,10]` | metal escuro; na face sul (piloto) o LED de 2 px do alerta de altitude |
| `glass` | `[6,1,6]` → `[10,2,10]` | aro de latão nas laterais; o topo é a lente 4×4 onde o renderer desenha a tela |

- Atlas 16×16, 100% paleta (`housing.mjs`): laterais da base `zyyx`/`yxxw`, aro `6554`/`5443`, lente escura com um
  reflexo azul (`VQON`…), fundo `wxxw`. Luz do noroeste, bordas externas no tom escuro de cada rampa.
- `altimeter_module` (LED apagado, `xMNw`) e `altimeter_module_alert` (LED aceso em latão claro, `x78w`, âmbar de
  Caution da §9.4): a variante `_alert` só troca a textura.
- O [Vertical Speed Indicator](../vertical-speed-indicator-module-1x1/README.md) usa a mesma geometria e o mesmo
  atlas, com a face sul lisa (`xxxw`).
- Item: o próprio modelo do módulo, visto do lado do LED; `custom_model_data` 1 pede o modelo `_alert`.

![Altímetro apagado, altímetro em alerta e VSI](preview.png)

| Chão | Parede | Teto |
| --- | --- | --- |
| ![chão](preview-floor.png) | ![parede](preview-wall.png) | ![teto](preview-ceiling.png) |

Os renders mostram só a lente pintada: a tela é desenhada no jogo.

## Tela (renderer)

`AltitudeDisplayRenderer` desenha `AltimeterDisplayLayout` ou `VsiDisplayLayout` num passe plano e sem luz do mundo
sobre a lente (y 2,02), com o topo da tela para −Z, como a placa do Navigation Display. Grade de 48 `DP` na lente
de 4 unidades (a dos displays 2×2):

- **Altímetro:** mostrador de 100 b por volta, marcas a cada 5 b, números 0 2 4 6 8 a 0,75 `DP`; tambor de 4 dígitos
  a 1 `DP` com o último rolando; bug de altitude selecionada no aro; referência `SEA`/`FLD`/`RAW` acima do eixo.
  Alerta aceso: anel âmbar e bandeira `ALT` (e o LED do modelo). Sem dados: bandeira `INOP` vermelha, tambor `----`,
  sem ponteiro.
- **VSI:** zero às 9 h, subida no sentido horário; escala não linear 0/1/2/5/10/20 b/s (165° no fundo de escala,
  travado além); números em b/s ou, em b/min, centenas com `x100`.
- Dia/noite como o Attitude: lente `#9FB0E8` → `#464C5F`, marcas chumbo → creme no meio; ponteiro e bug em latão
  contornados em chumbo.

![Telas: altímetro, alerta, sem dados, VSI b/s e b/min; dia e noite](display-preview.png)

```powershell
$env:FBI_WRITE_ALT_PREVIEW = "$PWD\blockbench\altimeter-module-1x1\display-preview.png"
.\gradlew.bat test --tests "*AltitudeDisplayLayoutTest"
```

## Exportação

```powershell
node blockbench/altimeter-module-1x1/create-base-model.mjs                  # só para recriar do zero
node blockbench/vertical-speed-indicator-module-1x1/create-base-model.mjs   # idem
node blockbench/altimeter-module-1x1/export-assets.mjs
node blockbench/vertical-speed-indicator-module-1x1/export-assets.mjs
node blockbench/altimeter-module-1x1/render-preview.mjs
```

Testes: `AltitudeInstrumentAssetsTest` (geometria, densidade, lente, paridade da textura `_alert`, item) e
`AltitudeDisplayLayoutTest` (telas).

## Pendências

- Gerado pelo script, sem refino no Blockbench; falta abrir os `.bbmodel` no Blockbench e validar no jogo.
- Sem acabamentos (latão/andesito) por enquanto; B (`needle`) e C (`drum`) do studio são candidatas a formas (§9.6).
