# Turn Coordinator — plano técnico (v0.6.0-beta.4)

**Estado:** levantamento (2026-12-16). Nada implementado. Base: fase `beta.4` do
[plano da v0.6](v0.6-implementation-plan.md#fase-v060-beta4--turn-coordinator) e o pipeline do
[Altímetro + VSI](altimeter-vsi.md), que é o análogo mais próximo (instrumento redondo da mesa que lê o ARU).

## 1. Resumo

O Turn Coordinator é **o terceiro membro da família "instrumento redondo da mesa"**: mesma carcaça, mesmo feed do
ARU, mesma tela de configuração, mesmas regras de giro e seleção do Altímetro/VSI. O que muda é o mostrador
(avião em miniatura + inclinômetro) e um detalhe de dados: o ARU já calcula `turnRate` e `slip`, mas por diferença
finita de um tick, sem filtro. Antes de desenhar a agulha é preciso medir esse ruído no jogo.

| Item | Valor |
| :--- | :--- |
| Módulos | `Turn Coordinator` 1×1 (`turn_coordinator`) e 2×2 (`turn_coordinator_2x2`) |
| Itens | `turn_coordinator_module`, `turn_coordinator_2x2_module` |
| Fonte de dados | ARU mais próxima da rede de cabos, na mesma nave (igual ao altímetro) |
| Sensor novo | nenhum |
| Protocolo de rede | `NetworkProtocol.VERSION` 9 → 10 |

### Divergências do plano da v0.6 (decidir antes de começar)

1. **Tamanhos:** o plano prevê só o 1×1. A família da altitude saiu em 1×1 + 2×2 com variantes no 2×2. Proposta:
   entregar os dois tamanhos pelo mesmo motivo (o 1×1 é pequeno demais para ler a bola de longe).
2. **Lua:** o plano pede `getTurnRate()` / `getSlip()` no ARU "se ainda não expostos". Já estão: `getRates()`
   devolve `turnRate`, `verticalSpeed` e `slip`. Não é preciso criar funções novas no ARU.
3. **Bandeira `DC` com ARU `DEGRADED`:** no `DEGRADED` (nariz perto da vertical) o ARU zera o `turnRate`. Mostrar o
   avião nivelado ali seria um valor falso. Proposta: bandeira âmbar `ATT` e avião **escondido**, com a bola ainda
   visível (o slip continua calculado). `INOP` vermelho continua para "sem ARU".

## 2. O que já existe

| Peça | Onde | Observação |
| :--- | :--- | :--- |
| `turnRate` (°/s, + à direita) | `AttitudeReferenceUnitBlockEntity.updateRates` | `shortestDelta(rumo anterior, rumo) × 20`; 0 em `DEGRADED`, no chão e no primeiro tick |
| `slip` (graus, + = força para a direita = bola à esquerda) | `AttitudeReferenceUnitBlockEntity.slip(...)` | `atan2(lateral, vertical)` da força específica; aceleração por 2ª diferença da posição do sub-level |
| Canais da rede | `attitude.turn_rate`, `attitude.slip` | já publicados (o autopilot vai consumir os mesmos) |
| CC | `AttitudeReferencePeripheral.getRates()` | pronto |
| Seleção do ARU | `AttitudeIndicatorSampler.unitSource`, `AttitudeIndicatorFeed.AttitudeSource` | reaproveitar como no `AltitudeModuleSampler` |
| Carcaça 1×1 e 2×2 | `blockbench/altimeter-module-1x1/housing.mjs`, `altimeter-module-2x2/housing.mjs` | `FRONT.plain` (sem LED) e `LENS.<instrumento>` no 2×2 |
| Display redondo em grade de 48 `DP`, dia/noite, `INOP` | `AltimeterDisplayLayout`, `VsiDisplayLayout`, `AltitudeDisplayRenderer` | modelo de layout puro e testável |
| Suavização no cliente | `AltitudeLiveFeed` | modelo para o `TurnLiveFeed` |
| Teste de slip | `AttitudeSlipTest` | sinal e casos básicos já cobertos |

## 3. Lógica

### 3.1 Qualidade do sinal no ARU (primeiro passo, bloqueante)

Os dois valores saem de diferenças finitas de um tick, sem filtro, e o `damping` do ARU só age em pitch, roll e
rumo:

- `turnRate` amplifica ×20 qualquer tremor do rumo entre ticks.
- `slip` usa a **segunda** diferença da posição (×400): qualquer jitter da física do Sable vira bola dançando.
- A posição é a da pose do sub-level (origem), não a do ARU: uma guinada pura em torno da origem não gera força
  lateral no ARU. Para um indicador de cabine é uma simplificação aceitável; anotar no doc final.

Plano:

1. **Medir:** log de debug (ou script CC lendo `getRates()` a cada tick) em voo reto, curva plana e curva
   inclinada, numa nave do Create Aeronautics. Registrar amplitude do ruído de `turnRate` e `slip`.
2. **Filtrar no ARU**, não no módulo: o ARU é o único lugar que vê todos os ticks, e o autopilot também precisa de
   taxas limpas. Proposta: EMA fixa e sempre ligada nas taxas (independente do `damping`, que continua sendo do
   piloto), com constantes escolhidas pela medição. Ponto de partida: `turnRate` τ ≈ 0,25 s, `slip` τ ≈ 0,5 s.
   Vale para os canais da rede, o CC e o Display Link (mudança de comportamento, entra no changelog da feature).
3. Teste unitário do filtro (degrau, rampa, reinício do histórico num salto do sub-level).

### 3.2 Avião em miniatura (taxa de curva → ângulo)

Função pura `TurnCoordinatorMath.wingAngle(turnRate, standardRate)`:

- `ângulo = turnRate / standardRate × STANDARD_MARK_DEGREES`, com `STANDARD_MARK_DEGREES = 20` (marca `L`/`R`, como
  no instrumento real).
- Satura em **2× a curva padrão** (±40°): além disso o avião para encostado num batente, nunca dá a volta.
- Sinal: taxa positiva (curva à direita) baixa a asa direita.
- `NaN` → sem avião (bandeira).

**Turn coordinator × turn indicator:** o instrumento real tem o giroscópio inclinado e responde também à taxa de
rolagem (antecipa a curva). Proposta para a v1: só taxa de guinada (`turnRate`), porque aeronaves do Create quase
não inclinam para curvar. Deixar uma constante `ROLL_RATE_LEAD = 0` documentada para ligar depois, se o feedback
pedir (exigiria publicar `rollRate` no `AttitudeReading`).

### 3.3 Inclinômetro (slip → bola)

Função pura `TurnCoordinatorMath.ballOffset(slip)`:

- Deslocamento `= -slip / BALL_FULL_SCALE_DEGREES`, limitado a ±1 (fim do tubo). Sinal: slip positivo (força para a
  direita) leva a bola para a **esquerda**, como no instrumento real; uma curva plana à direita (derrapagem) põe a
  bola para fora da curva.
- Proposta: `BALL_FULL_SCALE_DEGREES = 15` (bola no batente com 15° de força lateral). Ajustar pela medição.
- A bola desenha sobre um arco (tubo curvo), não numa reta: posição = ângulo no arco proporcional ao deslocamento.

### 3.4 Suavização no cliente (`TurnLiveFeed`)

Igual ao `AltitudeLiveFeed` (puro, sem relógio, recebe o tempo do quadro; snap no primeiro dado, após perda de
dados e após 3 s sem pacote):

- **Avião:** primeira ordem, τ ≈ 0,3 s (inércia de giroscópio).
- **Bola:** segunda ordem (massa-mola-amortecedor), ζ ≈ 0,7, ωn ≈ 6 rad/s, para imitar o líquido: a bola passa um
  pouco do ponto e volta, sem oscilar.

### 3.5 Dados por módulo (`TurnCoordinatorData`)

| Campo | Padrão | Faixa | NBT (dentro de `"TurnData"` da mesa, por célula) |
| :--- | :--- | :--- | :--- |
| `standardRate` | `3.0` °/s | 1,5–6,0 em passos de 0,5 | `StandardRate` |
| `displayMode` | `auto` | `auto` / `day` / `night` | `DisplayMode` |

Tag ausente ou valor fora da faixa volta ao padrão (saves antigos não têm `TurnData`).

### 3.6 Feed no servidor

- `TurnCoordinatorSampler`: cópia do `AltitudeModuleSampler` (mesmo filtro de rede, chunk e nave).
- `TurnCoordinatorFeed.resolve(...)`, puro: ARU mais próxima **usável**; `Status` = `OK`, `DEGRADED` (ARU em
  `DEGRADED`: só a bola), `NO_DATA`. `GROUND` conta como `OK` (mesa fora de nave: avião nivelado, bola no centro).
- Envio a 10 Hz só em mudança (`turnRate` ≥ 0,1 °/s, `slip` ≥ 0,25°, status, configuração) e repetição a cada 1 s,
  como o altímetro.

### 3.7 Rede (`VERSION` 10)

| Payload | Sentido | Conteúdo |
| :--- | :--- | :--- |
| `TurnCoordinatorDisplayPayload` | servidor → cliente | posição, célula, status, `turnRate`, `slip`, `standardRate` |
| `TurnCoordinatorScreenPayload` | servidor → cliente | abre/atualiza a tela (token da instalação, status, link do ARU, leituras, `standardRate`, `displayMode`, variante) |
| `TurnCoordinatorActionPayload` | cliente → servidor | `standard_rate` (valor), `display_auto|day|night`, `refresh` |

O servidor valida célula, chunk, alcance, token e presença do módulo, como no `AltitudeModuleNetwork`.

### 3.8 Integrações

- **CC (`TablePeripheral`):** `getTurnCoordinator(x, y)` → `standardRate`, `display`, `status` e, com leitura,
  `turnRate`, `slip`, `wingAngle`, `ball`; `setStandardRate(x, y, rate)` → se mudou.
- **Display Link (fonte de atitude do ARU):** conteúdos novos `TURN_RATE` (`TURN R2.5`) e `SLIP` (`SLIP L3`).
  Opcional, barato.
- **Attitude Indicator, indicador de slip (opcional):** pendência antiga da fase 4 do ARU. Barra trapezoidal sob o
  triângulo de rolagem (estilo glass cockpit), liga/desliga na tela (`AttitudeIndicatorData.slipIndicator`, padrão
  desligado para saves antigos). Exige levar `slip` no `AttitudeDisplayPayload`. Pode virar um commit próprio
  dentro da beta.
- **Dial / lâmpadas / callouts:** nenhum. Não há alerta de curva na v1.

### 3.9 Pontos de registro (checklist, espelhando o commit `950ad49`)

`PanelCoordinates` (tipos + `isTurnCoordinator`, `turnsLikeDisplay`, `moduleTop` com `SMALL_WEDGE_TOP` no 1×1),
`ModuleRotation` (giro e tamanho 2×2), `ModuleVariants` (1×1 só `default`; 2×2 `default`/`brass`/`andesite`),
`ModBlocks` (itens), `TurnCoordinatorModuleItem` (ou generalizar `AltitudeModuleItem` para "instrumento redondo"),
`TableInteraction`, `ModularTableBaseBlock` (clique abre a tela; drop do item), `ModularTableBlockEntity` (mapa de
dados, envio, limpeza ao remover, save/load com validação de tamanho), `ModularTableRenderer` (pilha por
`custom_model_data` + passe do display + fantasma), `ModuleVariantModels`, `ModuleVariantPreview(Spec)`,
`ModuleVariantNetwork`, `ModCreativeTabs`, `ItemTooltips`, `AeronauticsFlyByInstruments` (payloads, logout do
cliente), lang `en_us` + `pt_br`, receitas, `docs/README.md`, `CHANGELOG.md` (uma entrada para a feature).

**Refatoração opcional:** muito do `AltitudeModule*` é igual (sampler, rede, tela, renderer de lente). Extrair uma
base "instrumento redondo" antes de copiar reduz duplicação, mas toca código entregue e ainda não validado no jogo.
Proposta: copiar agora e unificar depois da validação da beta.3.

### 3.10 Receitas (proposta)

- 1×1: `BGB / ECE` (`create:brass_sheet`, `minecraft:glass_pane`, `create:electron_tube`, `minecraft:compass`).
  Precisa ser diferente das receitas do altímetro (`BGB / PTP`) e do VSI (`BGB / STS`).
- 2×2: `BGB / GTG / BPB` (o 1×1 no centro), como os outros 2×2.

## 4. Modelos e texturas

Seguir o guia visual v2.1 (§9.2, §9.4 "Instrumento redondo 1×1", §10) e começar pelos scripts de bootstrap que já
existem. **A carcaça não muda:** a tela é desenhada pelo renderer, então os modelos da mesa reaproveitam o housing do
altímetro com a frente lisa do VSI.

| # | Peça | Fonte (Blockbench) | Export | Trabalho |
| :--- | :--- | :--- | :--- | :--- |
| 1 | Carcaça 1×1 plana (parede/teto) | `blockbench/turn-coordinator-module-1x1/turn_coordinator_module_1x1.bbmodel` | `models/block/turn_coordinator_module_1x1.json` | bootstrap de `altimeter-module-1x1/housing.mjs` com `FRONT.plain`, 2 cubos |
| 2 | Cunha 1×1 (mesa de chão) | `…/turn_coordinator_module_1x1_desk.bbmodel` | `…_1x1_desk.json` | mesmo housing (`deskElements`), 3 cubos |
| 3 | Atlas 1×1 | dentro dos `.bbmodel` | `textures/block/turn_coordinator_module.png` (16×16) | igual ao do VSI hoje; atlas próprio para o tipo poder ganhar variantes |
| 4 | Cunha 2×2 | `blockbench/turn-coordinator-module-2x2/turn_coordinator_2x2_desk.bbmodel` | `…_2x2_desk.json` | `altimeter-module-2x2/housing.mjs` com **`LENS.turn` novo** e `FRONT.plain` |
| 5 | Placa 2×2 (parede/teto) | `…/turn_coordinator_2x2_wall.bbmodel` | `…_2x2_wall.json` | idem |
| 6 | Atlas 2×2 | dentro dos `.bbmodel` | `textures/block/turn_coordinator_2x2_module.png` (32×32) | pintar `LENS.turn`: lente 8×8 apagada coerente com as outras |
| 7 | Acabamentos 2×2 latão e andesito | `altimeter-module-2x2/variants/finishes.mjs` (adicionar o tipo) | `models/block/variants/{brass,andesite}/turn_coordinator_2x2_{desk,wall,item}.json` + texturas | gerado |
| 8 | Item 1×1 (redondo) | `blockbench/altitude-instrument-items/turn_coordinator_item.bbmodel` | `models/block/turn_coordinator_item.json`, `textures/block/turn_coordinator_item.png` (32×32) | **pintura nova**: mostrador próprio (ver abaixo) |
| 9 | Item 2×2 (quadrado) | `…/turn_coordinator_2x2_item.bbmodel` | `…_2x2_item.json` (mesmo atlas) + variantes | mesma pintura, silhueta quadrada com rebites |
| 10 | Modelos de item | — | `models/item/turn_coordinator_module.json`, `…_2x2_module.json` + variantes | `custom_model_data` 1 plano/placa, 2 cunha (sem 3/4: não há LED) |

**Mostrador pintado do item** (lente 10×10, rampa da lente escura com reflexo azul, só paleta): avião em
miniatura visto de trás em pergaminho claro, nivelado, atravessando a lente na altura do meio; marcas curtas de
nível e de curva padrão (`L`/`R` viram dois traços inclinados de cada lado, sem letras); embaixo, o tubo do
inclinômetro em lente mais clara com a **bola escura** no centro. Tem que ler diferente do altímetro (ponteiros +
tambor) e do VSI (agulha às 9 h) já no ícone de 16 px.

A pasta `altitude-instrument-items` passa a ter seis itens; renomear para `round-instrument-items` é opcional (mexe
em README, scripts e testes; não fazer no mesmo commit).

**Display ao vivo** (não é Blockbench, é código: `TurnCoordinatorDisplayLayout`, grade de 48 `DP`, cores dia/noite
do Attitude, passe plano sem luz):

- Mostrador redondo com bezel e anel `#20232A`, como o altímetro.
- Marcas fixas: nível (9 h e 3 h) e curva padrão (±20° abaixo do nível), mais largas.
- Avião em miniatura em latão `#E4B763` contornado em chumbo (1 `DP`), girando em torno do centro pelo ângulo de §3.2.
- Inclinômetro: arco de tubo `#282C37` sob o avião, duas linhas de referência no centro, bola creme (noite) ou
  chumbo (dia) pelo deslocamento de §3.3.
- Bandeiras: `INOP` vermelha (sem ARU, nada desenhado além do mostrador); `ATT` âmbar (`DEGRADED`, sem avião).
- **Extra do 2×2** (`Frame.DETAILED`, um só, como nos outros): leitura digital da taxa em °/s com `L`/`R`
  (`R2.5`), escondida sem dados. Alternativa: tempo para 360° (`2:00`). Proposta: °/s, que é o que o CC e o
  autopilot usam.
- Lentes no `…DisplayRenderer.Lens`: as quatro do altímetro (`FLAT_1X1`, `DESK_1X1`, `PLATE_2X2`, `DESK_2X2`) servem
  sem mudança, porque a carcaça é a mesma.

Previews obrigatórios (§10): render local de parede, teto, chão, cunha de lado e prévia do display, mais o item
em 32 px e 16 px ao lado dos itens do altímetro e do VSI.

**Colisão:** sem bloco novo. O volume de seleção vem de `PanelCoordinates.moduleTop` (1×1 até 5 px acima da mesa na
mesa de chão; 2×2 até o topo do bloco), com o mesmo teste de `PanelCoordinatesTest`.

## 5. Testes

| Teste | Cobre |
| :--- | :--- |
| `AttitudeRateFilterTest` (novo) | filtro das taxas no ARU: degrau, rampa, reinício após salto |
| `TurnCoordinatorMathTest` | taxa → ângulo (sinal, marca padrão em ±20°, saturação em 2×), slip → bola (sinal, batente) |
| `TurnLiveFeedTest` | snap inicial, suavização do avião, sobressinal limitado da bola, `INOP` após 3 s |
| `TurnCoordinatorDataTest` | padrões, faixa e passo da curva padrão, save/load, tag ausente |
| `TurnCoordinatorFeedTest` | ARU mais próxima, `DEGRADED`, `GROUND`, outra nave, rede incompleta, `differsFrom` |
| `TurnCoordinatorPayloadTest` | ida e volta dos três payloads |
| `TurnCoordinatorDisplayLayoutTest` | avião na marca com a taxa padrão, bola no centro com slip 0, bandeiras, extra do 2×2 |
| `TurnCoordinatorAssetsTest` | modelos 1×1/2×2, densidade 1:1, `custom_model_data`, item redondo × quadrado, mostrador diferente dos outros itens |
| Existentes a estender | `PanelCoordinatesTest`, `ModuleRotationTest`, `ModuleVariantsTest`, `ModularTableBlockEntityTest`, `TablePeripheralTest`, `ModuleVariantPickerScreenTest`, `AttitudeDisplaySourceTest` |

**Validação no jogo** (critérios do plano da v0.6): curva de 360° em ~2 min com o avião na marca (3 °/s);
derrapagem visível ao guinar sem inclinar; bola parada em voo reto; `INOP` ao cortar o cabo; `ATT` com o nariz
na vertical.

## 6. Ordem sugerida

1. Medir o ruído de `turnRate` e `slip` (§3.1) e decidir as constantes do filtro.
2. Filtro no ARU + testes.
3. `TurnCoordinatorMath`, `TurnCoordinatorData`, feed, sampler e payloads (lógica pura primeiro, com testes).
4. Modelos da mesa (bootstrap dos housings) e itens no Blockbench; exportação e `TurnCoordinatorAssetsTest`.
5. Display, `TurnLiveFeed`, tela de configuração, registro em mesa, renderer e variantes.
6. CC, Display Link, receitas, lang, tooltip, docs (`docs/turn-coordinator.md` substitui este plano) e changelog.
7. Opcional: indicador de slip no Attitude Indicator.

## 7. Decisões em aberto

- Entregar 1×1 + 2×2 (proposta) ou só 1×1, como diz o plano da v0.6.
- Filtro das taxas no ARU sempre ligado (proposta) ou só quando o `damping` está ligado.
- Só taxa de guinada (proposta) ou guinada + avanço pela taxa de rolagem.
- Extra do 2×2: taxa em °/s (proposta) ou tempo para 360°.
- Indicador de slip no Attitude Indicator nesta beta ou depois.
- Copiar o pipeline do altímetro agora (proposta) ou extrair antes uma base "instrumento redondo".
