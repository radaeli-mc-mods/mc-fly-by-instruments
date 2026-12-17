# Navigation Display 2×2 (módulo da mesa)

**v1 (2026-12-13, v0.6.0-beta.2).** Display de navegação (HSI/mapa) que forma par com o
[Attitude Indicator 2×2](../attitude-indicator-module/README.md). Escolha de design em
[`proposals/`](proposals/README.md): carcaça **A "Gêmeo do Attitude"** e tela **A2 "Cantos"**. Plano:
[v0.6, fase beta.2](../../docs/v0.6-implementation-plan.md#fase-v060-beta2--navigation-display--hsi).

## Identidade

- **Mesma carcaça do Attitude 2×2 v3**, cubo por cubo e UV por UV (o `NavigationDisplayAssetsTest` compara os
  JSON): ferro industrial pintado, rebites e veneziana nas laterais, moldura e viseira de latão polido.
  - Cunha (mesa de chão) 10×12×10, placa (parede e teto) 10×3×10, lente 8×8.
  - Troca por `custom_model_data` como o Attitude: 2 = cunha, 1 = placa. O ícone do 2×2 é o medidor de
    bolso **redondo** dos instrumentos pequenos (índice de proa de latão, marcas cardeais e aeronave vista de cima), em
    [altitude-instrument-items](../altitude-instrument-items/README.md) (2026-12-17); o do 3×3 é o medidor quadrado com a mesma pintura.
- **Só a pintura da lente muda:** anel de bússola tênue (`#333846`), marca de proa de latão no alto (`#CEA05A`) e
  um ponto de aeronave no centro. Identifica o ND no inventário e de longe; no jogo o display aceso cobre a lente.
- Atlas 32×32 (`navigation_display_module.png`), 100% na paleta; partícula `create:block/industrial_iron_block` por id.

![Cunha](preview.png) ![Placa](preview-wall.png)

## Acabamentos

`variants/finishes.mjs`: `brass` e `andesite`, mesma regra do Attitude (ferro → rampa do acabamento, acentos de
latão → aro do acabamento, tábuas no tampo e nas traseiras). A lente inteira, inclusive a marca de latão, fica igual.

![Acabamentos](variants/preview-finishes.png)

## O display

`NavDisplayLayout` (client), puro e testável, no molde do `AttitudeDisplayLayout` (mesma fonte 5×7, moldura e
mistura dia/noite). Grade de **DP constante**: 48×48 DP no 2×2 e 72×60 DP no 3×3.

- **ROSE**: rosa do tamanho da lente girando com a proa, números de pé a cada 30° (N/E/S/W nos cardeais), seta de
  curso + barra do CDI em latão contornado em chumbo (5 pontos por lado), losango de bearing na borda, triângulo fixo
  e proa digital numa caixa logo abaixo, aeronave creme no centro, nome do waypoint abaixo dela.
- **ARC**: aeronave na base, arco de 96°, anel tracejado na metade da escala com o valor, waypoints em escala
  (ativo em latão com nome, os demais vazados) e a linha do curso capturado em latão.
  **North Up**: aeronave no centro de uma rosa fixa, girada para a proa; índice de latão na proa.
- **Cantos** (caixas escuras): GS (`b/s`), ETA, distância (`b`) e escala.
- Sem proa: bandeira vermelha `HDG`, proa `---` em âmbar e rosa sem marcas. Sem FMS: só a rosa e `---` nos cantos.

![Display: 2×2 dia e noite, 3×3 dia e noite (ROSE, ARC, North Up, sem dados)](display-preview.png)

```powershell
$env:FBI_WRITE_ND_PREVIEW = "$PWD\blockbench\navigation-display-module\display-preview.png"
.\gradlew.bat test --tests "*NavDisplayLayoutTest"
```

## Exportação

```powershell
node blockbench/navigation-display-module/create-base-model.mjs   # só para recriar do zero
node blockbench/navigation-display-module/export-assets.mjs
node blockbench/navigation-display-module/render-preview.mjs
node blockbench/navigation-display-module/variants/finishes.mjs
node blockbench/_tools/variant-item-overrides.mjs
```

**Não rode o `create-base-model.mjs` sobre uma fonte já refinada no Blockbench.** Mudou a geometria do Attitude?
Regere esta carcaça também (o teste de assets exige que sejam iguais).

## Pendente

- Gerado pelo script; não foi aberto nem refinado no Blockbench.
- Validação no jogo: cunha e placa em todas as faces, display de dia e de noite, legibilidade dos cantos em 0,5 DP a
  1 bloco, com e sem shader.
- A seta de curso passa por baixo da caixa de proa quando curso ≈ proa (como no estudo); avaliar no jogo.
