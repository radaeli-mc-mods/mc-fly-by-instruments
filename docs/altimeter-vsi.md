# Altímetro e Indicador de Velocidade Vertical (v0.6.0-beta.3)

Dois instrumentos da mesa modular, cada um em `1×1` e `2×2`, que leem a **Attitude Reference Unit (ARU)** mais próxima da rede de cabos:

| Módulo | Id do tipo | Item | Lê |
| :--- | :--- | :--- | :--- |
| Altimeter Module / Altímetro | `altimeter` | `altimeter_module` | altitude na referência escolhida, altitude selecionada e alerta |
| Vertical Speed Indicator / Indicador de Velocidade Vertical | `vertical_speed_indicator` | `vertical_speed_indicator_module` | velocidade vertical em blocos/s ou blocos/min |
| Altimeter Module 2×2 / Altímetro 2×2 | `altimeter_2x2` | `altimeter_2x2_module` | o mesmo do altímetro, com a altitude selecionada em números |
| Vertical Speed Indicator 2×2 | `vertical_speed_indicator_2x2` | `vertical_speed_indicator_2x2_module` | o mesmo do VSI, com leitura digital |

Os dois tamanhos compartilham dados (`AltitudeModuleData`), feed, tela de configuração, alerta, dial e CC
(`PanelCoordinates.isAltimeter` / `isVsi`); o tamanho só muda o modelo e o quadro da tela. Um 2×2 clicado em
qualquer célula usa a célula de origem.

Receitas: Altimeter = `BGB / PTP` (`create:brass_sheet`, `minecraft:glass_pane`, `create:precision_mechanism`, `create:electron_tube`); VSI = `BGB / STS` (`create:brass_sheet`, `minecraft:glass_pane`, `create:iron_sheet`, `minecraft:compass`). Os 2×2 partem do 1×1: `BGB / GAG / BPB` (`create:brass_sheet`, `minecraft:glass_pane`, o módulo 1×1, `create:precision_mechanism`). Todos aparecem na aba criativa e têm tooltip Create.

## Altitude na ARU

`AttitudeReading` ganhou `altitude`: o **Y do mundo** do centro do bloco da ARU (pela pose do sub-level quando está numa aeronave, então não muda com a inclinação). Vale em `VALID`, `DEGRADED` e `GROUND`; `NaN` quando desconhecida (leitura antiga, `UNAVAILABLE`). O zero **não** fica na ARU, fica em quem consome (cada módulo escolhe a própria referência).

- CC (`attitude_reference_unit`): `getAltitude()` → status, altitude acima do mar, altitude bruta (Y), nível do mar, tempo; `getVerticalSpeed()` → status, velocidade (blocos/s), tempo.
- Display Link (fonte de atitude): conteúdo `ALTITUDE` (`ALT 100`) e `VERTICAL_SPEED` (`VS +2.5`), acima do nível do mar, `---` sem leitura e `INOP` com o sensor parado.

## Dados do módulo (`AltitudeModuleData`)

| Campo | Padrão | NBT (dentro de `"AltitudeData"` da mesa, por célula) |
| :--- | :--- | :--- |
| `reference` | `sea` (`sea` / `field` / `raw` / `agl`) | `Reference` |
| `fieldElevation` | `0` | `FieldElevation` |
| `selectedAltitude` | `0` (limite ±10000) | `SelectedAltitude` |
| `alertEnabled` | `true` | `AlertEnabled` |
| `unit` | `bps` (`bps` / `bpm`) | `Unit` |
| `displayMode` | `auto` | `DisplayMode` |

Saves antigos não têm `AltitudeData`; tag ausente ou valor desconhecido volta ao padrão. O acessor é `ModularTableBlockEntity.altitudeModuleAt(column, row)`. A altitude mostrada é `Y - zero`, com zero = nível do mar da dimensão (`SEA`), a elevação do campo (`FIELD`) ou 0 (`RAW`). Em `AGL` a altitude é a altura do **Radar Altimeter** da rede (o menor valor, como na fita do Attitude Indicator), sem precisar de ARU; com o solo fora de alcance o mostrador exibe traços sem a bandeira `INOP`, e a velocidade vertical só aparece se houver ARU. Para a fita barométrica, `AGL` conta como nível do mar. O botão "campo aqui" da tela grava o Y arredondado da ARU como elevação do campo.

## Alerta de altitude (`AltitudeAlert`)

Máquina de estados pura, uma por Altimeter Module, sem persistência (recomeça desarmada ao carregar o mundo):

- Nasce **desarmada** (o padrão `0` numa pista não acende nada). Arma ao **mudar a altitude selecionada** ou ao ficar a **mais de 60 blocos** dela (isso também solta uma captura).
- Armado, a **20 blocos** ou menos: `APPROACHING` (pisca a 2 Hz). A **10 blocos** ou menos: capturada, apaga.
- Capturada e a **mais de 10 blocos**: `DEVIATION` (fixo). Voltar a 10 blocos encerra.
- Alerta desligado ou sem altitude: apagado, mantendo o estado.

### Canal de lâmpada `alt_alert`

Indicação de lâmpada (não de buzzer) "Altitude alert", severidade 1 = aproximando (pisca), 2 = desvio (fixo), somada ao mapa de severidades do painel em `sampleGpwsAlerts` (independe do Avionics Computer). Não gera callout do Aural Warning Module.

### Dial

`DialAction.SELECTED_ALTITUDE`: 41 posições (0–400 blocos, passos de 10) aplicadas a **todos os Altimeter Modules do painel**, cada um na própria referência.

## Rede

`NetworkProtocol.VERSION` = `9`; `15` com a referência `AGL`.

| Payload | Sentido | Conteúdo |
| :--- | :--- | :--- |
| `AltitudeDisplayPayload` (`altitude_display`) | servidor → cliente | feed ao vivo (status, altitude, velocidade vertical, referência, selecionada, alerta, unidade); 10 Hz só em mudança, repetição a cada 1 s |
| `AltitudeModuleScreenPayload` (`altitude_module_screen`) | servidor → cliente | abre/atualiza a tela (`position, column, row, interactionToken, kind, status, attitude, altitude, verticalSpeed, reference, fieldElevation, selectedAltitude, alertEnabled, alert, unit, displayMode, variant`) |
| `AltitudeModuleActionPayload` (`altitude_module_action`) | cliente → servidor | `action` + `value` |

Ações: `reference` (0 mar, 1 campo, 2 bruta, 3 solo), `field_elevation`, `field_here`, `selected_altitude`, `alert` (0/1), `unit` (0 bps, 1 bpm), `display_auto|day|night`, `refresh`. O servidor valida célula, chunk, alcance, token da instalação e presença do módulo, e responde com uma tela nova. Cliente: `AltitudeModuleNetwork.sendAction(screen, action, value)`.

## Fita de altitude do Attitude Indicator

Nova opção `AltitudeSource` (`radio` padrão para saves antigos, `baro`, `auto`) em `AttitudeIndicatorData` (NBT `AltitudeSource`):

- `radio`: altura sobre o solo do Radar Altimeter (legenda `AGL`), como antes.
- `baro`: altitude da ARU na referência do primeiro Altimeter Module do painel (nível do mar sem um); só precisa da ARU (legenda `ALT`).
- `auto`: rádio abaixo de 100 blocos acima do solo, baro acima ou sem solo.

O feed leva `baro` (`AttitudeDisplayPayload`, `AttitudeDisplayState`) para a legenda. Tela: seção "Altitude tape source"; ação `source_radio|baro|auto`. CC: `getAttitudeAltitudeSource(x, y)` / `setAttitudeAltitudeSource(x, y, "radio"|"baro"|"auto")`.

## CC:Tweaked (`TablePeripheral`, células 1-based)

- `getAltimeter(x, y)`: `reference`, `fieldElevation`, `selectedAltitude`, `alertEnabled`, `alert`, `display`, `status` e, com leitura, `altitude`, `raw`, `verticalSpeed`.
- `getVsi(x, y)`: `unit`, `display`, `status` e, com leitura, `verticalSpeed` (blocos/s) e `verticalSpeedShown` (na unidade).
- `setSelectedAltitude(x, y, altitude)`, `setAltitudeReference(x, y, "sea"|"field"|"raw"|"agl", [fieldY])`, `setAltitudeAlert(x, y, enabled)`, `setVsiUnit(x, y, "bps"|"bpm")`; retornam se algo mudou.

## Interação

Clique direito (com ou sem agachar) no módulo instalado abre a tela. Todos giram como os displays de instrumento
(`PanelCoordinates.turnsLikeDisplay`): na mesa de chão a cunha olha para quem colocou; em parede e teto a tela fica
com o topo para cima. Volume de seleção (`PanelCoordinates.moduleTop`) só na mesa de chão: 2×2 até o topo do bloco
(como o Attitude), 1×1 até 5 px acima da mesa (`SMALL_WEDGE_TOP`). Variantes: 1×1 só `default`; 2×2 `default`,
`brass`, `andesite` ([module-variants.md](module-variants.md)).

## Visual

Proposta A "Vidro do Attitude" (2026-12-15), escolhida no
[studio](../blockbench/altimeter-module-1x1/proposals/studio.html); detalhes no
[README do modelo](../blockbench/altimeter-module-1x1/README.md) e no guia visual §9.4/§9.5.

- **Modelos 1×1:** em parede e teto, o plano: base de metal escuro 4×4×1 + bloco de vidro 4×4×1 com aro de latão e
  lente 4×4 no topo (4×4×2, 2 cubos). Na mesa de chão, a **cunha** (2026-12-16): base, caixa 4×3×3 atrás e bloco de
  tela sólido 4×4×1 de pé, com a frente inteira de lente voltada para +Z (4×5×4, 3 cubos). Mesmo atlas 16×16. O
  altímetro tem o LED de 2 px na face sul da base, aceso por troca de textura (`_alert`); o VSI tem a face lisa.
- **Modelos 2×2** ([README](../blockbench/altimeter-module-2x2/README.md)): a cunha 10×12×10 e a placa 10×3×10 do
  Attitude Indicator / Navigation Display, com lente 8×8 de mostrador e, no altímetro, o LED de 2 px na frente do
  plinto (cunha) ou da caixa (placa). Atlas 32×32 por módulo.
- **Itens** ([README](../blockbench/altitude-instrument-items/README.md), 2026-12-16): medidores de bolso próprios
  com o mostrador pintado (altímetro: um ponteiro diagonal para 1–2 h sobre o tambor centrado; VSI: só as setas de subida/descida, centradas),
  redondos no 1×1 e quadrados no 2×2. Não herdam mais o modelo da mesa, cuja lente é lisa.
- **`custom_model_data`** (`ModularTableRenderer.altitudeStack`, igual no 1×1 e no 2×2): 1 plano/placa, 2 cunha, e
  no altímetro 3 plano/placa aceso, 4 cunha acesa. O 0 é o ícone do item.
- **Lentes** (`AltitudeDisplayRenderer.Lens`): `FLAT_1X1` (y 2), `DESK_1X1` (z 10, centro y 3), `PLATE_2X2` (y 3),
  `DESK_2X2` (z 13, centro y 7), sempre com a grade de 48 `DP`.
- **Tela:** `AltitudeDisplayRenderer` desenha `AltimeterDisplayLayout` / `VsiDisplayLayout` num passe plano e sem luz
  sobre a lente (grade de 48 `DP`, cores dia/noite do Attitude). Altímetro: mostrador de 100 b por volta, tambor de
  4 dígitos com o último rolando, bug de latão, referência `SEA`/`FLD`/`RAW`; alerta aceso = anel âmbar + bandeira
  `ALT` + LED (pisca a 2 Hz aproximando, fixo no desvio). VSI: zero às 9 h, escala não linear 0/1/2/5/10/20 b/s,
  números em b/s ou centenas de b/min (`x100`). Sem dados: bandeira `INOP` vermelha, sem ponteiro.
  **Quadro 2×2** (`Frame.DETAILED`), um extra por instrumento, para não virar um 3×3: o altímetro mostra a altitude
  selecionada em números de latão numa caixa entre o 4 e o 6 (é ajuste, aparece mesmo sem dados); o VSI, a leitura
  digital com sinal no quadrante de baixo à direita, na mesma unidade da escala (`b/s`, ou centenas de b/min sob o
  mesmo `x100`), escondida sem dados.
- **Tela de configuração:** `AltitudeModuleScreen` (leitura, ligação com o ARU, referência e elevação do campo com
  "usar a altitude atual", altitude selecionada em passos de 10/100 com Shift, alerta, unidade do VSI, Auto/Dia/Noite).
- **Attitude Indicator:** com a fonte barométrica, a fita mostra `ALT` em vez de `AGL` e aceita valores negativos.
