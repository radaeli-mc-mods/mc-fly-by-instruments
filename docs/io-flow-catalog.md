# Catálogo dos fluxos: leituras, comandos, nodes e gatilhos

Anexo do [plano dos fluxos no I/O Manager](io-flow-plan.md). Aqui está **o que** cada node mostra; o plano diz **como** e
**quando**. Fases no formato `F5` apontam para a seção 9 do plano.

**De onde vêm os dados.** Leituras: código do mod (branch `release/v0.6`, 2026-12-30). Comandos: bytecode dos jars do Create
6.0.10, Simulated, Aeronautics e Offroad 1.3.2. Uma varredura nesses jars mostrou **quais** blocos leem redstone e se leem
nível (0–15) ou só ligado/desligado; é daí que sai a coluna de redstone, e "não lê" quer dizer que nenhuma leitura apareceu.
Nada foi testado em jogo: o **efeito** de cada sinal é conferido bloco a bloco pelos game tests da F6. *A confirmar* marca o
que o código não deixou claro.

## 1. Tipos de valor

| Tipo | Exemplos | Conversão automática |
| :--- | :--- | :--- |
| Número | altitude, RPM, sinal | nenhuma para outros tipos |
| Sim/Não | travado, em uso | → número: 1 ou 0. → sinal de redstone: 15 ou 0 |
| Opção | status da leitura, nível de calor, modo | → texto |
| Texto | item, texto do Nixie | nenhuma |
| Execução | "agora faça isto" | nunca se liga a um pino de dado |

Todo valor também pode estar **sem leitura**, com o motivo (fora da rede, sem alvo, falhou, divisão por zero). Sem leitura
nunca vira zero: a conta que o usa também fica sem leitura e o comando não é enviado.

## 2. Sensores da rede (nodes de leitura, F5)

Todo node de sensor tem, além do que está na tabela, os pinos comuns:

| Pino | Tipo | O que é |
| :--- | :--- | :--- |
| `valid` | Sim/Não | a leitura vale agora |
| `status` | Opção | `valid`, `unavailable`, `failed` (o ARU e o System Probe têm status próprios, abaixo) |
| `operating` | Sim/Não | o sensor está ligado e respondendo |
| `age` | Número, ticks | idade da leitura |

A coluna **Hoje** mostra onde o dado já existe: *rede* (canal publicado), *CC* (só no peripheral), *bloco* (só no código do
bloco). O que não está na rede é lido direto do bloco pelo diretório novo (plano, §3.2).

### 2.1 Radar Altimeter

| Pino | Tipo | Unidade e faixa | Hoje |
| :--- | :--- | :--- | :--- |
| `altitude` | Número | blocos, 0 a `radarAltimeterMaxRange` (128) | CC |
| `last_altitude` | Número | blocos; última leitura válida | bloco |
| `signal` | Número | 0–15, a saída de redstone do próprio sensor | CC |
| `signal_min`, `signal_max` | Número | blocos; faixa configurada (padrão 0–32) | CC |
| `output_mode` | Opção | modo da saída (faces ou Redstone Link) | CC |

### 2.2 Terrain Scanner e Advanced Terrain Scanner

| Pino | Tipo | Unidade e faixa | Hoje |
| :--- | :--- | :--- | :--- |
| `nearest` | Número | blocos até o contato mais próximo, 0 a `terrainScannerMaxRange` (128) | bloco |
| `contacts` | Número | quantos contatos | CC |
| `coverage` | Número | 0–100%, parte da varredura já feita | CC |
| `sampled_rays`, `total_rays` | Número | raios | CC |
| `side` | Opção | `unset`, `front`, `rear`, `left`, `right` | CC |
| `opening_angle` | Número | °; 90 fixo no básico, 30–180 no avançado | CC |
| `signal_front` | Número | 0–15 | CC |
| `signal_left`, `signal_right` | Número | 0–15, **só no avançado** com abertura acima de 50° | CC |
| `range_<canal>_min`, `range_<canal>_max` | Número | blocos; faixa de cada saída | CC |

**Lista de contatos inteira.** O node tem uma entrada `contact` (número, padrão 1 = o mais próximo) e devolve aquele contato:

| Pino | Tipo | Unidade |
| :--- | :--- | :--- |
| `contact_exists` | Sim/Não | há um contato com esse número |
| `contact_distance` | Número | blocos |
| `contact_x`, `contact_y`, `contact_z` | Número | direção do raio, −1 a 1, no mesmo referencial do `getScan()` |
| `contact_age` | Número | ticks |
| `contact_ray` | Número | índice do raio |

Assim 100% do que o scanner sabe é alcançável no MVP, sem criar um tipo "lista". Percorrer todos num laço fica para a F16.

### 2.3 Attitude Reference Unit

| Pino | Tipo | Unidade e faixa | Hoje |
| :--- | :--- | :--- | :--- |
| `pitch` | Número | °, −90 a 90, positivo com o nariz para cima | rede |
| `roll` | Número | °, −180 a 180, positivo com a asa direita para baixo | rede |
| `heading` | Número | °, 0–360, 0 = norte | rede |
| `turn_rate` | Número | °/s, positivo para a direita | rede |
| `vertical_speed` | Número | blocos/s, positivo subindo | rede |
| `slip` | Número | ° | rede |
| `altitude` | Número | blocos acima do nível do mar | CC |
| `altitude_raw`, `sea_level` | Número | Y do mundo | CC |
| `status` | Opção | `valid`, `degraded`, `ground`, `unavailable` | rede |
| `on_ground` | Sim/Não | bloco fora de uma aeronave em movimento (**não** significa "pousado") | derivado |
| `pitch_offset`, `roll_offset` | Número | °; calibração | CC |
| `damping`, `nose`, `up` | Opção | amortecimento e faces configuradas | CC |

O `altitude` não está nos canais da rede hoje, e o [plano do autopilot](autopilot-plan.md) §4 conta com ele.

### 2.4 System Probe

| Pino | Tipo | Unidade e faixa | Hoje |
| :--- | :--- | :--- | :--- |
| `percent` | Número | 0–100% | CC |
| `amount`, `capacity` | Número | mB, FE ou slots, conforme o conteúdo | rede |
| `free` | Número | capacidade − quantidade | derivado |
| `kind` | Opção | `none`, `fluid`, `energy`, `items` | CC |
| `status` | Opção | `ok`, `no_target`, `unavailable` | CC |
| `severity` | Opção | normal, atenção, alerta | rede |
| `signal` | Número | 0–15, a saída de redstone da sonda | CC |
| `caution`, `warning` | Número | %, limites configurados | CC |
| `inverted` | Sim/Não | alerta quando enche em vez de quando esvazia | CC |
| `mode` | Opção | `auto`, `fluid`, `energy`, `items` | CC |
| `label` | Texto | nome da sonda | CC |

A unidade muda com o conteúdo. O pino guarda a unidade atual e o editor avisa se ela mudou depois que o fluxo foi montado.
Sondas com o mesmo nome continuam sendo nodes diferentes: o fluxo aponta para a sonda, não para o nome.

### 2.5 Velocity Sensor (Simulated)

| Pino | Tipo | Unidade e faixa | Hoje |
| :--- | :--- | :--- | :--- |
| `speed` | Número | blocos/s, com sinal, no eixo do sensor | rede |
| `speed_max` | Número | 1–50, máximo configurado | I/O Port |
| `signal` | Número | 0–15 | I/O Port |

Fora de um sublevel não há leitura (não é zero).

### 2.6 Speedometer e Stressometer (Create)

| Pino | Speedometer | Stressometer | Unidade | Hoje |
| :--- | :--- | :--- | :--- | :--- |
| `rpm` | ✓ | ✓ | RPM, −256 a 256 | rede |
| `rpm_abs`, `direction` | ✓ | ✓ | RPM sem sinal; −1, 0 ou 1 | derivado |
| `overstressed` | ✓ | ✓ | Sim/Não | rede (Stressometer), bloco (Speedometer) |
| `stress`, `stress_capacity` |  | ✓ | su | rede |
| `stress_free` |  | ✓ | su, capacidade − uso | derivado |
| `stress_percent` |  | ✓ | 0–100% (pode passar de 100) | rede, como razão |

### 2.7 O que já está na rede e entra depois

| Dispositivo | Leituras | Fase |
| :--- | :--- | :--- |
| Avionics Computer | alertas GPWS (`terrain`, `pull_up`, `sink_rate`, `dont_sink`, `too_low`, `bank_angle`, `sensor_fail`), alertas de sistema (`overstress`, `low_fluid`, `low_energy`, `low_items`), low altitude, fase do voo | F13 |
| FMS | waypoint escolhido, distância | F13 |
| Toggle Switch, Pushbutton, Dial Knob | estado, clique, posição | F13 |

## 3. I/O Port: o contexto de cada bloco

O node da porta muda conforme o bloco em que ela está encostada. **Todo** bloco aceito pela porta
(`tools/io-mounts/generate.py`) está nas tabelas abaixo.

**Leituras comuns.** Todo bloco: `redstone_out` e `redstone_in` (0–15). Com comparador: `comparator` (0–15). Todo bloco
cinético: `rpm` (−256 a 256) e `overstressed`. As tabelas mostram só as leituras a mais. O estado do bloco também aparece
quando ele tem um: `powered`, `lit`, `inverted`; os rolamentos do Aeronautics e do Offroad ainda trazem `angle` e `running`.

**Saída em redstone (MVP).** É a mesma saída 0–15 que a porta já tem, mas com o **nome e o tipo certos para o bloco**: num
Clutch o pino se chama "Desacoplar" e é Sim/Não; num burner, "Força" e vai de 0 a 15. *Pela face* quer dizer que o bloco lê
o lado, então a função depende da face em que a porta está.

**Comandos diretos (F14).** Três tipos, que mudam o que acontece quando o fluxo para:

| Tipo | Como funciona | Quando o fluxo larga a porta |
| :--- | :--- | :--- |
| **M** manter | vale enquanto o fluxo renova | vai para o valor seguro |
| **D** definir | muda uma configuração do bloco | volta ao valor que estava antes |
| **A** disparar | acontece uma vez | nada a desfazer |

🔒 = comando de montagem, bloqueado por padrão e liberado porta a porta. 🧩 = precisa de mixin.

### 3.1 Controles do Simulated

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `steering_wheel` | `angle` (°, ±limite), `angle_limit` (°), `in_use` | não lê | **M** `angle` ° (campo `targetAngleToUpdate`); **D** `angle_limit` 1–360 (`angleInput`) |
| `throttle_lever` | `position` (0–15), `inverted` | não lê | **M** `position` 0–15 (`setSignal`); **D** `inverted` (blockstate) |
| `linked_typewriter` | `keys` (texto), `in_use` | não lê | **M** uma tecla por pino, das já configuradas (`pressKey`, `releaseKey`) |
| `physics_assembler` | `assembled` | não lê | **nenhum, por decisão sua (22)** |

- O volante gira a 16 RPM (cerca de 96°/s) e só aceita alvo novo ao fim do anterior: na prática, umas 6 correções por segundo.
- `setSignal` toca o som da alavanca e envia um pacote a cada chamada. A porta só escreve **quando o valor muda**.
- `in_use` é o sinal de que o piloto pegou no controle; o autopilot usa isso para se desconectar.

### 3.2 Sensores do Simulated (com a porta encostada)

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `altitude_sensor` | `altitude`, `air_pressure`, `signal`, `signal_low`, `signal_high` | não lê | **D** `signal_low`, `signal_high` (campos `lowSignal`, `highSignal`) |
| `velocity_sensor` | `speed`, `speed_max`, `signal` | não lê | **D** `speed_max` 1–50 |
| `gimbal_sensor` | `angle_x`, `angle_z` (°) | não lê | nenhum |
| `navigation_table` | `relative_angle` (0–360°), `distance`, `item` (texto) | não lê | nenhum |
| `optical_sensor` | `hit`, `distance`, `block` (texto), `range` | não lê | **D** `range` 1 até o máximo da config (`setRange`) |
| `laser_sensor` | `power`, `distance` | não lê | nenhum |
| `laser_pointer` | `power` (0–15), `beam_length` | **Potência** 0–15 | **D** `range` 1 até o máximo da config |

### 3.3 Mecanismos do Simulated

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `swivel_bearing` | `target_angle` (°), `assembled` | **Travar** Sim/Não, qualquer face | 🔒 **A** `assemble`, `disassemble` |
| `<cor>_portable_engine` | `burn_time`, `burn_time_total` (s), `super_heated`, `infinite_fuel` | não lê | nenhum |
| `torsion_spring` | `angle`, `angle_limit` (°) | **Liberar** Sim/Não | **D** `angle_limit` 1–360 |
| `analog_transmission` | `ratio` (0–1) | **Redução** 0–15, qualquer face; relação = 1 − (sinal + 1) ÷ 16 | nenhum: o redstone já faz tudo |
| `directional_gearshift` | `direction` (−1, 0, 1) | **Sentido**, pela face | 🧩 **M** `direction` −1, 0, 1 (`getPoweredState`) |
| `rope_winch` | `rope_length`, `rope_max` (m), `rope_speed` (m/s) | não lê | nenhum |
| `docking_connector` | `docked` | **Acoplar** Sim/Não | nenhum |
| `redstone_accumulator` | só as comuns | **Somar** ou **Subtrair**, pela face | 🧩 **M** `add`, `subtract` (`getUpdatedBlockstate`); **D** `delay` 2–72000 ticks |
| `redstone_inductor` | só as comuns | **Entrada** 0–15, pela face | 🧩 **M** `input` 0–15 (`getBackSignal`); **D** `delay` 0–72000 ticks |
| `redstone_magnet` | só as comuns | **Força** 0–15, qualquer face | nenhum |

### 3.4 Aeronautics e Offroad

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `adjustable_burner` (Hot Air Burner) | `strength` (0–15), `gas` (m³), `balloon_capacity`, `balloon_volume` (m³), `balloon_lift` | **Força** 0–15, qualquer face | **D** `gas_amount` (`hotAirAmountBehaviour`, faixa da config) |
| `steam_vent` | as mesmas | **Força** 0–15, qualquer face | **D** `gas_amount` (`steamAmountBehaviour`) |
| `propeller_bearing` | `thrust` (pN), `airflow` (m/s), `active`, `sail_power` | não lê | **D** `thrust_direction` empurrar/puxar (`thrustDirectionOption`); 🔒 **A** `assemble`, `disassemble` |
| `gyroscopic_propeller_bearing` | as mesmas | **Nivelar o disco** Sim/Não | as mesmas |
| `andesite_propeller`, `wooden_propeller` | `thrust`, `airflow`, `active` | não lê | nenhum |
| `smart_propeller` | as mesmas e `hinge_angle` (°) | não lê (a dobradiça segue o blockstate) | nenhum |
| `mounted_potato_cannon` | `blocked` | **Disparar** Sim/Não | nenhum |
| `wheel_mount` (Offroad) | `extension` (m, −0,45 a 0,65), `tyre` (texto) | **Direção** ou **Freio** 0–15, pela face | 🧩 **M** `steer` −15 a 15, `brake` 0–15 (`getSteeringSignal`) |
| `borehead_bearing` (Offroad) | `active`, `stalled`, `drill_speed` (RPM) | não lê | **D** `mode`; 🔒 **A** `assemble`, `disassemble` |

O mixin do Wheel Mount é o de **maior risco**: mexe na física das rodas, e um freio preso estraga um pouso.

### 3.5 Create: movimento e transmissão

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `mechanical_bearing`, `windmill_bearing`, `clockwork_bearing` | `angle` (0–360°), `running` | não lê | **D** `mode` (windmill: sentido); 🔒 **A** `assemble`, `disassemble` |
| `mechanical_piston`, `sticky_mechanical_piston` | `extension` (m), `moving` | não lê | **D** `mode`; 🔒 **A** `disassemble` |
| `gantry_carriage` | só as comuns (o bloco não guarda a posição) | não lê | **D** `mode`; 🔒 **A** `disassemble` |
| `rope_pulley`, `elevator_pulley` | `rope_length` (m), `moving`; o elevador também `rope_speed` | não lê | **D** `mode`; 🔒 **A** `disassemble` |
| `hose_pulley` | `rope_length` (m) | não lê | nenhum |
| `rotation_speed_controller` | `target_rpm` (−256 a 256) | não lê | **D** `target_rpm` (`targetSpeed`) |
| `creative_motor` | só as comuns | não lê | **D** `rpm` −256 a 256 (`generatedSpeed`) |
| `clutch` | `powered` | **Desacoplar** Sim/Não | nenhum |
| `gearshift` | `powered` | **Inverter** Sim/Não | nenhum |
| `adjustable_chain_gearshift` | `powered` | **Velocidade** 0–15 | nenhum |
| `sequenced_gearshift` | `idle`, `step` | **Iniciar a sequência** Sim/Não | **A** `run_step` (`run(int)`) |
| `gearbox`, `flywheel` | só as comuns | não lê | nenhum |
| `speedometer`, `stressometer` | `stress`, `stress_capacity` (su), `stress_percent` no segundo | não lê | nenhum |

### 3.6 Create: máquinas e fluidos

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `deployer` | só as comuns | **Pausar** Sim/Não | nenhum |
| `mechanical_press`, `mechanical_mixer`, `millstone`, `mechanical_drill`, `mechanical_saw`, `encased_fan`, `mechanical_pump` | só as comuns | não lê | nenhum |
| `blaze_burner` | `heat_level` (Opção), `remaining_time` (s) | não lê | nenhum |
| `fluid_tank`, `steam_engine` | `boiler_heat`, `boiler_water`, `boiler_engines` | não lê | nenhum |
| `copper_backtank`, `netherite_backtank` | `air` | não lê | nenhum |
| `basin`, `depot`, `item_drain`, `spout`, `item_vault` | só as comuns (o conteúdo é do System Probe) | não lê | nenhum |
| `portable_storage_interface` | só as comuns | **Desligar** Sim/Não (*efeito a confirmar*) | nenhum |

### 3.7 Create: redstone e controle

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `nixie_tube`, `<cor>_nixie_tube` | `text`, `strength` | **Valor mostrado** 0–15 | **M** `text` (`displayCustomText`), F15 |
| `analog_lever` | `position` (0–15) | não lê | **M** `position` 0–15 (`changeState` anda de 1 em 1) |
| `stockpile_switch` | `level`, `level_min`, `level_max` | não lê | **D** `level_min`, `level_max`, `inverted` |
| `redstone_link` | só as comuns | **Transmitir** 0–15 (com o bloco em modo transmissor) | nenhum |
| `pulse_repeater`, `pulse_extender`, `pulse_timer` | `powered` | **Entrada**, pela face | **D** `delay` (valor de rolagem) |
| `powered_latch`, `powered_toggle_latch` | `powered` | **Armar** ou **Soltar**, pela face | nenhum |
| `content_observer` | `powered` | não lê | nenhum |
| `contraption_controls` | só as comuns | **Desativar** Sim/Não (*efeito a confirmar*) | nenhum |
| `sticker` | `extended` | **Alternar** (pulso) | nenhum |

### 3.8 Vanilla

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `lever` | `powered` | não lê | **M** `powered` (`pull`) |
| `repeater` | `powered`, `locked`, `delay` | **Entrada** ou **Travar**, pela face | **D** `delay` 1–4 |
| `comparator` | `powered`, `mode` | **Entrada** ou **Lado**, pela face | **D** `mode` |
| `daylight_detector` | `power` (0–15), `inverted` | não lê | **D** `inverted` |
| `furnace`, `blast_furnace`, `smoker` | `lit` | não lê | nenhum |
| `composter`, `water_cauldron`, `powder_snow_cauldron` | `level` | não lê | nenhum |
| `cauldron`, `lava_cauldron` | só as comuns (o nível está em `comparator`) | não lê | nenhum |
| `beehive`, `bee_nest` | `honey` (0–5) | não lê | nenhum |
| `respawn_anchor` | `charges` (0–4) | não lê | nenhum |
| `jukebox` | `playing` | não lê | nenhum |
| `note_block` | `note` (0–24), `powered` | **Tocar** (pulso) | **D** `note` 0–24 |
| `observer`, `target` | `powered`, `power` | não lê | nenhum |
| `redstone_lamp` | `lit` | **Acender** Sim/Não | nenhum |
| `piston`, `sticky_piston` | `extended` | **Estender** Sim/Não | nenhum |
| `#doors`, `#trapdoors` | `open`, `powered` | **Abrir** Sim/Não | nenhum |
| `hopper` | `enabled` | **Travar** Sim/Não | nenhum |
| `sculk_sensor` | `phase` (Opção), `power`, `frequency` | não lê | nenhum |
| `calibrated_sculk_sensor` | as mesmas | **Filtro de frequência** 0–15, pela face | nenhum |

### 3.9 Deste mod

| Bloco | Leituras | Redstone (MVP) | Comandos diretos (F14) |
| :--- | :--- | :--- | :--- |
| `table_holder` | `tilt`, `tilt_x`, `tilt_y`, `tilt_max` (°) | não lê | **M** `tilt_x`, `tilt_y` até o limite (`PanelTiltControl.request`) |

### 3.10 Textos (F15)

No MVP o pino de texto aparece, com o valor na tela, mas só se liga a entradas de texto. Na F15 cada caso ganha um tradutor:

| Leitura | Vira |
| :--- | :--- |
| `heat_level` do Blaze Burner | Opção com os níveis conhecidos |
| `phase` do sculk, `mode` do comparador | Opção (já sai pronta do blockstate) |
| `keys` do Typewriter | um pino Sim/Não por tecla configurada |
| `block` do Optical Sensor | bloco: comparar com outro bloco ou com uma tag |
| `item` da Navigation Table, `tyre` do Wheel Mount | item: comparar com outro item ou com uma tag |
| `text` do Nixie | texto e, quando for só dígitos, número |

## 4. Nodes

| Node | Entradas | Saídas | Fase |
| :--- | :--- | :--- | :--- |
| **A cada X ticks** (gatilho) | intervalo 1–1200 | execução | F7 |
| **I/O Port** | execução, comandos do bloco | execução, leituras do bloco | F7 |
| **Sensor** (um por tipo da seção 2) | só o `contact` nos scanners | leituras | F7 |
| **Remapear** | valor, faixa de entrada, faixa de saída, limitar | valor | F7 |
| **Sequência** | execução | execução 1, 2, 3… em ordem | F7 |
| **Constante** | valor | valor | F10 |
| **Conta** (+ − × ÷ resto potência) | A, B… (cresce até 8) | resultado | F10 |
| **Mínimo, Máximo, Média** | A, B… | resultado | F10 |
| **Limitar, Arredondar, Módulo, Sinal** | valor | resultado | F10 |
| **Diferença de ângulo** | A, B (°) | −180 a 180, pelo caminho curto | F10 |
| **Comparar** (> ≥ < ≤ = ≠, entre) | A, B, tolerância | Sim/Não | F10 |
| **E, Ou, Não, Ou exclusivo** | A, B… | Sim/Não | F10 |
| **Se / senão se / senão** | execução, uma condição por linha (cresce) | uma execução por linha, `senão`, `sem leitura` (opcional) | F10 |
| **Escolher** | condição, valor se sim, valor se não | valor | F10 |
| **Conforme a opção** | execução, opção | uma execução por opção | F10 |
| **Com reserva** | valor, reserva | valor, ou a reserva quando não há leitura | F10 |
| **Esperar** | execução, ticks | execução | F11 |
| **Pulso** | execução, valor, ticks | execução ao terminar | F11 |
| **Suavizar** (rampa) | valor, máximo por segundo | valor | F11 |
| **Média no tempo** | valor, janela | valor | F11 |
| **Cronômetro** | iniciar, parar, zerar | segundos | F11 |
| **Ler variável, Gravar variável, Somar à variável** | conforme o tipo | conforme o tipo | F11 |
| **Lâmpada, Buzzer** | execução, estado | execução | F13 |
| **Tradutores de texto** (§3.10) | texto | conforme o caso | F15 |
| **Entrada e saída de subfluxo** | — | — | F16 |
| **Anotação** e **Moldura** (não executam) | — | — | F7 |

## 5. Gatilhos

### 5.1 Gerais

| Gatilho | Dispara quando | Fase |
| :--- | :--- | :--- |
| A cada X ticks | passa o intervalo | F7 |
| Mudou | um valor muda mais que a tolerância | F12 |
| Cruzou um limite | passa de um valor, subindo, descendo ou os dois, com folga | F12 |
| Entrou ou saiu da faixa | idem, com duas pontas | F12 |
| Ligou ou desligou | um Sim/Não muda | F12 |
| Perdeu ou voltou a leitura | o dispositivo some ou volta | F12 |
| Redstone no Manager | o sinal no próprio I/O Manager muda | F12 |
| Tecla | uma tecla de um Linked Typewriter da rede | F12 |
| Ao ligar o fluxo | uma vez, ao aplicar ou recarregar o mundo | F12 |
| Alerta GPWS ou de sistema | um alerta começa ou termina | F13 |
| Botão, chave ou dial da mesa | clique, mudança de posição | F13 |

Todos os de limite têm **folga** (para não disparar sem parar em volta do valor) e **intervalo mínimo** entre disparos.

### 5.2 Prontos por sensor (F12)

Os gatilhos contextuais são **gerados** da lista de leituras: todo número ganha "acima de", "abaixo de" e "entre"; todo
Sim/Não, "ligou" e "desligou"; toda opção, "passou a ser". Um sensor novo ganha os seus sem código extra. Sobre isso, os mais
úteis já vêm com nome e valor sugerido:

| Sensor | Gatilhos com nome |
| :--- | :--- |
| Radar Altimeter | **AGL abaixo de** (10), AGL acima de (30), perdeu o solo de vista |
| Terrain Scanner | obstáculo a menos de (32), caminho livre |
| Attitude Reference Unit | inclinação lateral acima de (30°), nariz acima ou abaixo de, subindo ou descendo mais rápido que, cruzou a altitude, proa entrou no setor, referência perdida |
| System Probe | **nível abaixo de** (20%), nível acima de, esvaziou, encheu, mudou de severidade |
| Velocity Sensor | acima de, abaixo de, parou, inverteu o sentido |
| Speedometer | RPM acima de, abaixo de, parou, inverteu |
| Stressometer | **sobrecarregou**, uso acima de (90%), voltou ao normal |
| Avionics Computer (F13) | cada alerta GPWS, cada alerta de sistema, mudou a fase do voo |
| FMS (F13) | waypoint a menos de, chegou, trocou de waypoint |
| I/O Port | os gerados, para o bloco em que ela está |
