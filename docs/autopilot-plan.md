# Plano — v0.7 "Autoflight": autopilot modular por mapeamento de controles

> Documento de design (2026-12-15). Nada aqui está implementado. Nomes de blocos,
> canais e APIs são propostas e podem mudar antes da beta.1.

## Objetivo

O mod já mede quase tudo de que um autopilot precisa: atitude, proa, taxa de curva,
velocidade vertical e altitude MSL da [ARU](attitude-reference-unit-plan.md), altura sobre o
solo do [Radar Altimeter](radar-altimeter.md), velocidade do Velocity Sensor, waypoint e curso
direct-to do [FMS](fms-plan.md) (CDI do Navigation Display), altitude selecionada do
[Altímetro](altimeter-vsi.md) e controles na [mesa](modular-table.md). Falta **agir**.

A v0.7 fecha essa malha sem quebrar a identidade do mod: **o autopilot não move a aeronave
sozinho; ele opera os controles que o jogador construiu.** O fluxo é:

1. o jogador constrói a aeronave e os controles manuais (Linked Typewriter, Throttle Lever,
   Redstone Links ligados a Analog Transmission, Swivel Bearing, Adjustable Burner, hélices);
2. no nosso sistema, ele informa **o que cada canal de redstone faz** ("esta frequência leva a
   pitch up", "esta é o throttle");
3. o autopilot passa a acionar esses mesmos inputs reais.

O sistema precisa servir para aeronaves diferentes: avião/jato, quad/multicóptero, dirigível,
helicóptero e VTOL.

### Relação com o PRD

O PRD mantém "autopilot completo" fora do objetivo: um bloco que voa a aeronave sem os
controles do jogador. O autopilot por mapeamento é outra coisa: um instrumento que aciona
controles montados e configurados pelo jogador, como o GPWS acende lâmpadas que o jogador
instalou.

### Arcade primeiro

O caminho básico deve caber em poucos passos: colocar o computador e uma I/O Port por controle,
escolher um preset de aeronave, ensinar cada controle apertando a tecla real, rodar a checagem
de controles e engajar. PID, mixer manual e Lua são camadas opcionais.

## 1. Eixos abstratos

O autopilot pensa em eixos, nunca em blocos:

| Eixo | Avião | Quad | Dirigível | Helicóptero |
|---|---|---|---|---|
| `PITCH` | profundor | inclinação frente/trás | (opcional) lastro, hélice vertical | cíclico longitudinal |
| `ROLL` | aileron | inclinação lateral | — | cíclico lateral |
| `YAW` | leme | torque diferencial | leme, empuxo lateral | rotor de cauda |
| `THROTTLE` | potência | — | hélice de avanço | — |
| `LIFT` | — | coletivo | burner, levitite | coletivo |
| `STRAFE` | — | (via `ROLL`) | hélices laterais | — |

O comando de cada eixo é um número de −1 a 1 (`THROTTLE` e `LIFT` de 0 a 1), produzido pelas
leis de controle (§4) ou pelo Lua (§7). A tradução de comando para redstone é do mapa (§2).

## 2. Mapa de controles

> **Já existe (2026-12-31), no pacote `io.axis`:** `AxisMap` comanda qualquer bloco da rede de fluxos como dono `AUTOPILOT`
> e o devolve ao sair; `AxisOutput` faz nível, meio a meio, pulsado e liga/desliga; `PilotWatch` percebe o piloto. Com isso o
> transporte pode ser uma I/O Port ou um comando direto, além de Redstone Link e faces. Faltam o bloco, as leis e a tela.

Cada **saída mapeada** é: eixo, sentido, tipo de sinal, transporte e faixa.

### Tipos de sinal

| Tipo | Uso típico | Como o comando vira redstone |
|---|---|---|
| Par digital (+/−) | teclas W/S do Typewriter | duas frequências; ciclo de trabalho (PWM em ticks) proporcional ao comando |
| Par analógico | dois Analog Transmission opostos | força 0–15 em cada lado, um lado por vez |
| Centrado | diferencial com Analog Transmission | um canal 0–15 com neutro configurável (ex.: 7) |
| Unipolar | throttle, burner | 0–15 proporcional |
| Liga/desliga | destravar Swivel Bearing, trem | limiar sobre o comando |

### Transporte

- **Redstone Link do Create**: o mesmo par de itens de frequência que o jogador já usa no
  Typewriter e no Throttle Lever. O autopilot vira mais um transmissor na mesma frequência e
  os atuadores não mudam. Reaproveita o modo `LINK` de `sensor/SensorOutputController` /
  `SensorOutputConfig` e `panel/PanelLinkBridge`.
- **Faces**: redstone direto no bloco vizinho (modo `FACES`).

### Resolução

Redstone tem 16 níveis. A saída usa **dithering temporal**: um comando de 7,4 alterna 7 e 8
para que a média siga o valor pedido. Em pares digitais, o mesmo princípio vira PWM.

## 3. Peças físicas

### 3.1 Autoflight Computer

Bloco endpoint da rede aviônica e cérebro do autopilot: guarda modos, alvos, ganhos, preset,
estado de engajamento e o resultado da checagem de controles. Separado do
[Avionics Computer](avionics-computer.md) (o GPWS continua independente), mas aceita uma mesa
acoplada pelo mesmo padrão "docked". As leis rodam no servidor a 20 Hz. Lê os sensores pela
rede (`avionics/NetworkAccess`, `NetworkDiscovery`), com a mesma regra de "mais próximo vence"
dos outros consumidores.

### 3.2 I/O Port como atuador

Decisão de 2026-12-26: não existe um bloco `Control Servo`. Quem aciona os controles é a [I/O Port](io-plan.md) em modo
de saída, **uma linha do mapa cada**. O mapa (eixo, sentido, tipo de sinal, faixa) é editado na tela do Autoflight
Computer e aponta para as portas pela label.

- Modular: um quad usa 4 portas (uma por motor), um avião 4–5, um dirigível 3.
- Aparece na Wiring View e em `getConnectedDevices()`; quebrar uma porta tira aquele controle, e o computador reporta o
  eixo como sem saída.
- Portas em outra aeronave (outro sublevel) não contam, como as demais fontes.
- Além de redstone e Redstone Link, a porta comanda o próprio controle (volante, alavanca) a partir da beta.7 da v0.6.

### 3.3 Aprender o controle (teach-in)

Na linha do mapa: "Pitch up → Aprender". O jogador aperta a tecla do Typewriter ou move a
alavanca; a porta detecta qual rede de Redstone Link mudou ao alcance e captura a frequência.
Assim o jogador não precisa descobrir quais itens de frequência estão em cada tecla.

### 3.4 Checagem de controles

Como o check de superfícies antes da decolagem. Com a aeronave pairando ou em voo, o computador
aplica um pulso curto em cada eixo e mede a resposta na ARU (taxa de pitch, roll e yaw, VS,
velocidade):

- confirma o **sinal**: pega mapeamento invertido ("PITCH UP fez o nariz descer");
- estima **ganho e atraso** do eixo e sugere ganhos para as malhas (auto-tune leve);
- mostra o resultado com ✓/✗ por eixo na tela do computador e no Lua.

É isso que permite o mesmo autopilot servir a um quad e a um jato sem o jogador entender PID.
Só roda com o autopilot desengajado e aborta se a atitude sair do envelope.

### 3.5 Mixer

Para aeronaves sem "um canal de pitch", como um quad com 4 motores: cada porta recebe pesos por
eixo (motor dianteiro esquerdo = `+LIFT +PITCH −ROLL +YAW`). A saída é a soma ponderada dos
comandos, limitada à faixa da porta. Presets: Quad X, Quad +, Hexa, Bimotor diferencial,
Tiltrotor. Sem mixer, a porta usa peso 1 no seu eixo.

### 3.6 Presets de aeronave

O preset define quais leis usam quais eixos e os ganhos iniciais:

| Preset | Altitude | Velocidade | Rumo | Extras |
|---|---|---|---|---|
| Avião | `PITCH` | `THROTTLE` | bank coordenado (`ROLL` + yaw damper) | — |
| Quad / multicóptero | `LIFT` | inclinação (`PITCH`) | `YAW` | HOVER nativo |
| Dirigível | `LIFT` (atraso alto, ganhos baixos) | `THROTTLE` | `YAW` | HOVER |
| Helicóptero | `LIFT` | `PITCH` | `YAW` | HOVER |
| Custom | escolha do jogador por modo | | | |

## 4. Leis de controle

Malhas em cascata, todas puras e testáveis fora do jogo:

1. **Malha interna (estabilidade)**: segura atitude e amortece taxas com
   `attitude.pitch`, `attitude.roll`, `attitude.turn_rate` e `attitude.slip`. Wing leveler,
   yaw damper, auto-nivelamento do quad.
2. **Modos** (geram alvos para a malha interna):

   | Modo | Alvo | Fonte |
   |---|---|---|
   | `HDG SEL` / `HDG HOLD` | proa selecionada ou atual | ARU `attitude.heading` |
   | `ALT HOLD` / `ALT SEL` | altitude atual ou a **selecionada do Altimeter Module** | ARU `attitude.altitude`, `AltitudeModuleData` |
   | `VS` | velocidade vertical alvo | ARU `attitude.vertical_speed` |
   | `SPD` (autothrottle) | velocidade alvo | Velocity Sensor `velocity.axial` |
   | `NAV` | curso direct-to do FMS e desvio do CDI | `fms/NavMath`, `FmsMountedPose`, `panel/NavDisplaySampler` |
   | `HOVER` / `POS HOLD` | velocidade horizontal zero, opcionalmente no waypoint | variação da pose, FMS |

3. **PID** com anti-windup, deadband, limitador de taxa (slew) e limites de envelope: bank
   máximo, pitch máximo, VS máxima e altitude mínima sobre o solo pelo Radar Altimeter.
4. **Engajar suave**: ao engajar, captura atitude, proa e altitude atuais como alvos, sem tranco.

## 5. Cockpit

- **Primeiro passo (barato)**: novas ações nos controles existentes (`panel/PanelInputActions`).
  Pushbutton: `AP engage/disc`, `HDG`, `ALT`, `VS`, `SPD`, `NAV`, `HOVER`. Dial: proa
  selecionada, VS alvo, velocidade alvo (a altitude selecionada já existe).
- **Módulos dedicados (MCP)**: botão de modo com luz de anunciação e knob com janela numérica
  2×1, modelados pelo [guia visual](visual-design-guide.md) §9.
- **FMA e Flight Director** no Attitude Indicator: faixa de modos ativos (`HDG | ALT | SPD`) e
  barras de comando. O FD funciona sem autopilot engajado, como guia para voo manual.
- **Bugs**: proa selecionada no Navigation Display, VS alvo no VSI, velocidade alvo na fita.
- **Indicador de comandos**: tela que mostra o comando por eixo e por porta, para depurar o mapa.
- **Lâmpadas**: indicações `ap_engaged`, `ap_disconnect` e `ap_mode:<modo>`.

## 6. Segurança e desconexão

O autopilot desconecta por:

- botão `AP DISC`;
- **override do piloto**: força na frequência da porta maior que a enviada pela própria porta
  (o piloto apertou a tecla), ou comparador atrás de um Steering Wheel em uso;
- ARU indisponível ou rede incompleta;
- atitude fora do envelope;
- computador e portas em sublevels diferentes;
- overstress (opcional, pelos alertas Systems);
- GPWS `PULL UP`: configurável entre desconectar e, numa fase futura, manobra de escape.

A desconexão é sempre anunciada: callout no Aural Warning Module (`sound/CalloutEngine`),
lâmpada AP piscando até o reconhecimento e entrada no Master Caution. No solo (`FlightPhase`
`GROUND`) o autopilot fica inibido, salvo um modo de decolagem futuro.

## 7. CC:Tweaked

Peripheral `autoflight_computer`, nascendo junto com cada beta:

| Método | Função |
|---|---|
| `engage()` / `disengage()` | Engaja ou desconecta |
| `getModes()` / `setMode(eixo, modo)` | Modos ativos e armados |
| `setTarget("heading"\|"altitude"\|"vs"\|"speed", valor)` | Alvos |
| `getControlMap()` | Portas, eixos, tipos e transporte |
| `getOutputs()` | Comando por eixo e saída por porta |
| `getGains()` / `setGains(malha, p, i, d)` | Ganhos |
| `runControlCheck()` / `getControlCheck()` | Checagem de controles |
| `setExternal(bool)` / `setAxis(eixo, comando)` | Modo externo |

Eventos: `ap_mode_changed`, `ap_disconnected(reason)`, `ap_control_check`.

**Modo externo**: o script escreve comandos por eixo (−1 a 1) e o computador cuida de mapa,
mixer, limites e desconexão. O mesmo `heading_hold.lua` serve para quad e avião.

Display Link: modos ativos e alvos.

## 8. Fases

| Beta | Entrega |
|---|---|
| `v0.7.0-beta.1` | Autoflight Computer sobre as I/O Ports, eixos e tipos de sinal, teach-in, checagem de controles (só sinal), modo externo Lua. Sem malha fechada. |
| `v0.7.0-beta.2` | Malha interna (wing leveler, yaw damper, auto-nível), PID, presets de aeronave, engajar/desconectar, override do piloto, callout e lâmpadas. |
| `v0.7.0-beta.3` | Modos `HDG`, `ALT HOLD/SEL`, `VS`, `SPD`; ações no Pushbutton e no Dial; FMA e Flight Director; bugs no ND e no VSI. |
| `v0.7.0-beta.4` | `NAV` acoplado ao curso do FMS, `HOVER` / `POS HOLD`; auto-tune pela checagem de controles. |
| `v0.7.0-beta.5` | Mixer com presets (Quad X/+, Hexa, diferencial, tiltrotor) e módulos MCP dedicados. |

Cada beta traz receitas, lang `en_us` e `pt_br`, Ponder, documentação, testes unitários e game
tests, como nas versões anteriores. Depois, a v0.8 "IFR & Navigation" acrescenta `LNAV` (rota
multi-waypoint) e `APP` (Localizer e Glideslope do ILS) como modos do autopilot.

## 9. Riscos e decisões em aberto

- **Redstone Link fica com o sinal mais forte**: o autopilot não consegue reduzir um sinal que o
  piloto mantém. Pares +/− contornam isso, e a mesma regra permite detectar override. Conferir na
  API do Create (`RedstoneLinkNetworkHandler`) como ler a força da rede sem o próprio transmissor.
- **Teach-in**: confirmar que dá para observar mudanças nas redes de Redstone Link ao alcance sem
  varrer todas as frequências a cada tick.
- **Controles cinéticos**: um Steering Wheel girando um Swivel Bearing por eixo não é redstone, e o
  autopilot não o aciona. Documentar padrões "AP-ready" (Analog Transmission, Directional Gearshift,
  Swivel Bearing com redstone) em Ponder.
- **Atraso e resolução**: dirigíveis respondem devagar e redstone tem 16 níveis; dithering e
  ganhos baixos nos presets.
- **Custo**: uma malha por computador a 20 Hz; portas não fazem raycast. Medir com várias
  aeronaves engajadas.
- **Nomes**: "Autoflight Computer" antes de modelar.

## 10. Verificação prevista

- Testes unitários: eixos, tipos de sinal, dithering/PWM, mixer, PID (anti-windup, slew,
  limites), modos e checagem de controles contra uma planta simulada.
- Game tests: porta nas seis faces e em Link, teach-in, desconexão por override.
- Validação em jogo com três aeronaves de referência (avião, quad, dirigível), cada uma com
  `HDG` + `ALT` engajados e desconexão por override, em sublevel e em multiplayer.
