# Turn Coordinator (v0.6.0-beta.4)

Instrumento da mesa modular, em `1×1` e `2×2`, que lê a **Attitude Reference Unit (ARU)** mais próxima da rede de cabos e mostra a **taxa de curva** (avião em miniatura) e a **derrapagem** (bola do inclinômetro). É o terceiro instrumento redondo da mesa, depois do Altímetro e do VSI; o pipeline é uma cópia deliberada do deles (não há base compartilhada: unificar só depois da validação in-game).

| Módulo | Id do tipo | Item | Lê |
| :--- | :--- | :--- | :--- |
| Turn Coordinator / Coordenador de Curva | `turn_coordinator` | `turn_coordinator_module` | taxa de curva e slip |
| Turn Coordinator 2×2 | `turn_coordinator_2x2` | `turn_coordinator_2x2_module` | o mesmo, com a taxa em °/s em números |

Os dois tamanhos compartilham dados (`TurnCoordinatorData`), feed, tela de configuração e CC (`PanelCoordinates.isTurnCoordinator`; `isTurnCoordinator2x2` para o tamanho). `isAltitudeModule` **não** inclui o Turn Coordinator: ele se junta à família só onde o comportamento de display vale (`turnsLikeDisplay`, `moduleTop`). Um 2×2 clicado em qualquer célula usa a célula de origem.

Receitas: 1×1 = `BGB / ECE` (`create:brass_sheet`, `minecraft:glass_pane`, `create:electron_tube`, `minecraft:compass`); 2×2 = `BGB / GTG / BPB` (T = o 1×1, P = `create:precision_mechanism`). Os dois aparecem na aba criativa (depois do VSI) e têm tooltip Create.

## Sinal no ARU (filtro)

`AttitudeReading.turnRate` e `slip` já existiam, mas saíam de diferenças finitas de **um tick** (taxa = passo da proa × 20; slip = 2ª diferença da posição × 400), então qualquer tremor da física virava agulha tremendo e bola dançando. O ARU agora aplica um **filtro EMA sempre ligado** (`AttitudeRateFilter`), independente do `damping` do piloto (que só age em pitch, roll e proa):

| Taxa | Constante de tempo τ | Peso por tick (`α = 1 − e^(−1/(20·τ))`) |
| :--- | :--- | :--- |
| `turnRate` | 0,25 s | ≈ 0,181 |
| `slip` | 0,5 s | ≈ 0,095 |

**A validar no jogo:** os valores são o ponto de partida do plano; a medição de ruído (voo reto, curva plana, curva inclinada) não foi feita. Ajustar `TURN_RATE_TAU_SECONDS` / `SLIP_TAU_SECONDS` conforme o feedback.

- O histórico reinicia (como a velocidade) no primeiro tick, sem host (`GROUND`) e num salto do sub-level (velocidade acima de 400 b/s). O tick logo depois de um reinício é **descartado** (`SETTLE_TICKS = 1`): o slip precisa de duas velocidades, e a primeira diferença é um pico. O valor seguinte entra como está.
- Vale para os canais da rede (`attitude.turn_rate`, `attitude.slip`), o CC e o Display Link: é uma mudança de comportamento das taxas do ARU (mais suaves e com ~0,25 s / ~0,5 s de atraso).
- Simplificação conhecida: a posição usada no slip é a da pose do sub-level (origem), não a do ARU; uma guinada pura em torno da origem não gera força lateral no ARU. Aceitável para um indicador de cabine.

## Matemática (`TurnCoordinatorMath`)

Funções puras, usadas pelo feed do cliente, pelo CC e pelo layout:

- `wingAngle(turnRate, standardRate) = turnRate / standardRate × 20°` (a marca `L`/`R`), saturado em **2× a curva padrão** (±40°); sinal positivo = curva à direita = asa direita baixa. `NaN` sem taxa → sem avião.
- `ballOffset(slip) = −slip / 15°`, limitado a ±1 (fim do tubo). Slip positivo (força para a direita) leva a bola para a **esquerda**, como no instrumento real.
- Somente taxa de guinada (`turnRate`); sem avanço pela taxa de rolagem (as aeronaves do Create quase não inclinam para curvar).
- `clampStandardRate`: curva padrão de 1,5 a 6 °/s em passos de 0,5; padrão 3 (um círculo em 2 min).

## Dados do módulo (`TurnCoordinatorData`)

| Campo | Padrão | NBT (dentro de `"TurnData"` da mesa, por célula) |
| :--- | :--- | :--- |
| `standardRate` | `3.0` °/s (1,5–6 em passos de 0,5) | `StandardRate` |
| `displayMode` | `auto` | `DisplayMode` |

Saves antigos não têm `TurnData`; tag ausente ou valor fora da faixa volta ao padrão. A tabela valida o tamanho da pegada ao carregar (1×1 ou 2×2, também girado). O acessor é `ModularTableBlockEntity.turnCoordinatorAt(column, row)`.

## Feed no servidor

`TurnCoordinatorSampler` (cópia do `AltitudeModuleSampler`: mesmo filtro de rede, chunk e nave) alimenta `TurnCoordinatorFeed.resolve`, puro: a ARU mais próxima, na mesma nave, com leitura fresca. `Status`:

- `OK`: `turnRate` e `slip` válidos. `GROUND` (mesa fora de nave) conta como `OK`: avião nivelado, bola no centro.
- `DEGRADED`: a ARU está `DEGRADED` (nariz perto da vertical, onde zera o `turnRate`). Só a bola é válida (`turnRate` = `NaN`); o avião some e aparece a bandeira âmbar `ATT`.
- `NO_DATA`: sem ARU, rede incompleta, outra nave ou leitura velha; bandeira `INOP`.

Envio a 10 Hz só em mudança (`turnRate` ≥ 0,1 °/s, `slip` ≥ 0,25°, status, ligação, curva padrão) e repetição a cada 1 s.

## Rede

`NetworkProtocol.VERSION` = `10`.

| Payload | Sentido | Conteúdo |
| :--- | :--- | :--- |
| `TurnCoordinatorDisplayPayload` (`turn_coordinator_display`) | servidor → cliente | feed ao vivo (status, `turnRate`, `slip`, `standardRate`) |
| `TurnCoordinatorScreenPayload` (`turn_coordinator_screen`) | servidor → cliente | abre/atualiza a tela (`position, column, row, interactionToken, status, attitude, turnRate, slip, standardRate, displayMode, variant`) |
| `TurnCoordinatorActionPayload` (`turn_coordinator_action`) | cliente → servidor | `action` + `value` |

Ações: `standard_rate` (valor em décimos de °/s, múltiplo de 5, de 15 a 60), `display_auto|day|night`, `refresh`. O servidor valida célula, chunk, alcance, token da instalação e presença do módulo (`TurnCoordinatorNetwork`), e responde com uma tela nova. Cliente: `TurnCoordinatorNetwork.sendAction(screen, action, value)`.

## Cliente

- `TurnLiveFeed` (puro, sem relógio): o avião suaviza em 1ª ordem (τ ≈ 0,3 s, inércia de giroscópio); a bola é um massa-mola-amortecedor de 2ª ordem (ζ = 0,7, ωn = 6 rad/s, sobressinal de ~5%, para imitar o líquido). Snap no primeiro dado, após perda de dados e após 3 s sem pacote (então `INOP`). Calcula `wingAngle` e `ball` com `TurnCoordinatorMath` a partir de `turnRate`, `slip` e `standardRate`.
- `TurnCoordinatorDisplayClient`: guarda um `TurnLiveFeed` por módulo e limpa tudo ao sair do mundo; abre ou atualiza a `TurnCoordinatorScreen`.
- `TurnCoordinatorScreen`: leitura (taxa de curva, slip, ligação com a ARU), curva padrão com passos de 0,5 °/s, Auto/Day/Night e o botão de modelo (só no 2×2, que tem acabamentos).

## CC:Tweaked (`TablePeripheral`, células 1-based)

- `getTurnCoordinator(x, y)`: `standardRate`, `display`, `status` (`ok`, `degraded`, `no_data`) e, com leitura, `turnRate` (°/s, + à direita), `slip` (°), `wingAngle` (°) e `ball` (−1 a 1). Leituras desconhecidas ficam de fora.
- `setStandardRate(x, y, rate)`: 1,5 a 6 °/s, ajustado ao passo de 0,5; erro Lua fora da faixa; retorna se mudou.
- O ARU já expunha `getRates()` (`turnRate`, `verticalSpeed`, `slip`); nada novo lá.

## Display Link

Fonte de atitude do ARU, dois conteúdos novos: `TURN_RATE` (`TURN R2.5`, °/s com o lado da curva; `---` com o ARU `DEGRADED`) e `SLIP` (`SLIP L3`, graus, lado da bola). `INOP` com o sensor parado; compacto escreve só `R2.5` / `L3`.

## Interação

Clique direito (com ou sem agachar) no módulo instalado abre a tela. Gira como os instrumentos redondos (`PanelCoordinates.turnsLikeDisplay`) e o volume de seleção é o mesmo do Altímetro/VSI (`PanelCoordinates.moduleTop`): 2×2 até o topo do bloco na mesa de chão, 1×1 até 5 px acima da mesa (`SMALL_WEDGE_TOP`). Variantes ([module-variants.md](module-variants.md)): 1×1 só `default`; 2×2 `default`, `brass`, `andesite`.

## Visual

Terceiro instrumento redondo da mesa (guia visual §9.4); detalhes nos READMEs do
[1×1](../blockbench/turn-coordinator-module-1x1/README.md), do [2×2](../blockbench/turn-coordinator-module-2x2/README.md)
e dos [itens](../blockbench/altitude-instrument-items/README.md).

- **Modelos da mesa:** as carcaças do altímetro com a frente lisa do VSI (sem LED). 1×1: plano 4×4×2 (parede e teto)
  e cunha 4×5×4 (mesa de chão), atlas 16×16 `turn_coordinator_module`. 2×2: cunha 10×12×10 e placa 10×3×10 do
  Attitude, atlas 32×32 `turn_coordinator_2x2_module` com lente própria (asas e tubo pintados); acabamentos latão e
  andesito.
- **`custom_model_data`** (`ModularTableRenderer.turnStack`, igual nos dois tamanhos): 1 plano/placa, 2 cunha; 0 é o
  ícone.
- **Itens:** medidores de bolso no padrão do altímetro e do VSI (ferro industrial + aro de latão), redondo no 1×1 e
  quadrado no 2×2, com o avião nivelado sobre o inclinômetro pintado no mostrador 10×10.
- **Lentes** (`TurnCoordinatorDisplayRenderer.Lens`): as quatro do altímetro (`FLAT_1X1`, `DESK_1X1`, `PLATE_2X2`,
  `DESK_2X2`), escolhidas por `Lens.of(2×2, mesa de chão)`.
- **Mostrador** (`TurnCoordinatorDisplayLayout`, grade de 48 `DP`, passe plano sem luz, cores dia/noite do Attitude):
  marcas de nível e de curva padrão (20° abaixo) com `L`/`R`; avião em miniatura visto de trás em latão contornado
  em chumbo; inclinômetro em tubo curvo de vidro com dois fios e bola (escura de dia, creme à noite). `INOP`
  vermelha sem dados; `ATT` âmbar com o ARU degradado (só a bola). O 2×2 acrescenta a taxa em °/s (`R2.5`).
  Prévia: [display-preview.png](../blockbench/turn-coordinator-module-1x1/display-preview.png).

## Pendências

- Validação in-game (critérios da beta.4): curva de 360° em ~2 min com o avião na marca (3 °/s); derrapagem visível ao guinar sem inclinar; bola parada em voo reto; `INOP` ao cortar o cabo; `ATT` com o nariz na vertical; constantes do filtro (τ de 0,25 s e 0,5 s) e da bola (15° de fundo de escala).
- Fora desta beta: indicador de slip no Attitude Indicator (pendência da fase 4 do ARU); avanço pela taxa de rolagem; base comum "instrumento redondo".
