# I/O Port e I/O Manager: plano técnico (v0.6.0-beta.7 em diante)

**Estado:** aprovado com ajustes (2026-12-26). A primeira parte da `v0.6.0-beta.7` está implementada e passa nos testes;
falta a validação em jogo. Base: o `System Probe`, a rede de cabos
(com o relay entre faces do PR #24, limitado aos blocos do mod) e o [plano do autopilot](autopilot-plan.md).

## 1. Resumo

A **I/O Port** é uma peça pequena, parecida com o System Probe, que se encosta num bloco. Ela **lê** informações
específicas daquele bloco (o ângulo do Steering Wheel, a posição do Throttle Lever, o stress do Stressometer) e pode
**escrever** um sinal nele. Cada informação ganha uma label. O **I/O Manager** é um bloco da rede que mostra todas as
portas, suas labels e valores numa tela só.

| Item | Decisão |
| :--- | :--- |
| Peça | `I/O Port` (`io_port`, "Terminal I/O"), ela mesma é o conector do cabo, como o System Probe |
| Central | `I/O Manager` (`io_manager`, "Gerenciador I/O"), endpoint com tela |
| Leitura | catálogo feito à mão, bloco a bloco; nada de despejar NBT |
| `v0.6.0-beta.7` (implementado) | porta, Manager, labels, catálogo de leitura inteiro, saída em **redstone**, CC, Gauge/EICAS, Display Link, Ponder |
| `v0.6.0-beta.7` (a fazer) | saída por Redstone Link e **comando direto**: todas as interações do bloco, por qualquer face (§6.2 e §6.3) |
| Encaixe | a peça afunda até a superfície do bloco, por uma tabela medida por face |
| Autopilot | a porta substitui o `Control Servo` (§10) |

## 2. O que já existe e é reaproveitado

| Peça | Onde | Uso aqui |
| :--- | :--- | :--- |
| Bloco que é o próprio conector | `wire/WireNodeBlock`, `systems/SystemProbeBlock` | a porta estende `WireNodeBlock`; 6 faces, submersível |
| Deslocamento do conector | `WireNodeBlock.ownWireOffset` | move juntos a hitbox e a ponta do cabo; o encaixe entra aqui |
| Estado que depende do host | `WireNodeBlock.withHost` | recalcula o encaixe quando o bloco encostado muda de estado |
| Canais de dados na rede | `AvionicsSignalProvider`, `AvionicsDataChannel` | cada informação lida vira um canal |
| Tela, payloads e validação | `SystemProbeNetwork`, `PanelSpatial.canReach` | tela da porta |
| Redstone Link sem itens no mundo | `panel/PanelLinkBridge`, `sensor/SensorOutputController` | saída por Link (fase 2) |
| Peripherals opcionais | integração CC:Tweaked | `io_port` e `io_manager` |

## 3. I/O Port

### 3.1 Como funciona

1. O jogador coloca a porta numa face do bloco (agachado, se o bloco reage ao clique). Ela reconhece o bloco sozinha.
2. Um clique com a mão vazia abre a tela: nome da porta, bloco encostado, **todas** as informações que ele expõe, com
   valor ao vivo e um campo de label em cada uma, e o controle da saída.
3. O cabo liga direto na porta. Ela publica as informações na rede.

```
┌ I/O Port: [ Manche esquerdo        ] ────────────────┐
│ Encostada em: Steering Wheel                         │
│                                                      │
│ Ângulo        -37,5 °     label [ roll_cmd        ]  │
│ Limite         180 °      label [                 ]  │
│ ▸ genéricas (redstone que sai, que entra, comparador)│
│                                                      │
│ Saída: [ desligada ▾ ]   valor [ 0 ]                 │
└──────────────────────────────────────────────────────┘
```

Não há seleção do que ler: a porta lê tudo, como você definiu. Cada bloco pode ter até 6 portas (uma por face).

### 3.2 Encaixe em blocos com recuo

O Minecraft divide o bloco em 16 × 16 × 16 pixels, e muitos blocos do Create não chegam até a borda. A porta continua
na célula vizinha, mas o **modelo dela é deslocado para dentro** da célula do bloco encostado até tocar a superfície.

Duas propriedades no blockstate da porta:

- `depth` (0 a 5): quantos pixels o modelo afunda na direção do bloco.
- `shift` (nenhum ou um dos lados): desloca 4 px dentro da face, para blocos baixos. Num Throttle Lever no chão, o
  centro da face lateral é ar; a porta desce e encosta na base.

Os dois saem de uma **tabela por bloco, estado e face**, um data map (`data_maps/block/io_mount.json`, em
`data/aeronautics_fly_by_instruments/`) que um datapack pode ajustar. Ela é **gerada** por
`tools/io-mounts/generate.py`, que mede os modelos dos jars (138 blocos, 908 estados) e é a fonte de verdade: os
números do §5 são a estimativa do plano. O valor entra em `ownWireOffset`, então hitbox e cabo acompanham. Os modelos
das variantes são exportados de um único `.bbmodel`. Não precisa de renderer próprio, e funciona em Ponder e schematics.

Regras:

- `depth` = recuo da superfície de apoio sob a base da porta, arredondado para cima (1,95 px vira 2). A peça entra no
  máximo 0,05 px no bloco, o que não se vê.
- **Z-fighting** só existe entre faces coplanares, viradas para o mesmo lado e sobrepostas. A base da porta encontra o
  bloco com a normal oposta, e nenhuma face da porta usa `cullface`. O caso de risco é uma saliência estreita sob a
  base, com a mesma largura dela: ajusta-se o `depth` daquela face.
- Superfície em degraus: apoia no ponto mais alto sob a base. Texels transparentes não contam como apoio.
- Sem fresta: se uma saliência fina (tubo, poste, aba) deixa duas ou mais linhas do pé afastadas do bloco, a porta
  desce até 4 px, até a superfície de trás, e a saliência entra nela (laterais do Portable Engine e do Altitude Sensor,
  Navigation Table, Directional Gearshift, fundo do funil).
- Uma porta com menos da metade do pé apoiada se desloca (`shift`), se isso ganhar apoio sem afundar mais.
- Face proibida: onde há peça móvel (prato de bearing, volante, pás, alavanca, ponteiro) ou não há superfície. A
  colocação é recusada com uma mensagem.
- Bloco fora do catálogo: aceita em qualquer face **cheia**, com `depth 0`, e mostra só as informações genéricas.

A porta tem regra própria de sobrevivência, porque a do conector exige colisão no host e a alavanca vanilla não tem.

**O que a medição mudou em relação ao §5:**

- Throttle Lever, Analog Lever e a alavanca vanilla aceitam a porta só nas **duas laterais**: o cabo varre a frente, o
  topo e as costas.
- Botões vanilla ficaram fora (a porta não cabe sem cobrir o botão).
- A janela do Fluid Tank foi medida como parede sólida, então o tanque é cubo cheio em todas as formas.

### 3.3 Modelo

Menor que o System Probe (10 × 10 px de flange, 6 de altura), para caber em faces estreitas: flange 8 × 8 × 1, corpo
6 × 6 × 3, bota do cabo 4 × 4 × 1, altura 5. A fenda das laterais e o núcleo da tampa ficam vermelhos quando a porta
emite (no guia visual, vermelho é estado de saída). Modelagem no Blockbench, em `blockbench/io-port/`, seguindo o
[guia visual](visual-design-guide.md) e a receita dos sensores.

## 4. Camada técnica de leitura

A leitura é um **adaptador por bloco**, escrito à mão:

```java
interface IoAdapter {
    List<IoChannel> channels(BlockState state);           // id, unidade, tipo, faixa
    void read(IoContext context, IoSink values);          // só no servidor
}
```

- Registro por id do bloco, mais duas **famílias**: cinética (todo bloco do Create com eixo: `rpm`, `overstressed`) e
  genérica (todo bloco: redstone que sai para a porta, redstone que chega no bloco sem contar a própria porta, e
  comparador quando existir).
- Tipos de valor: número com unidade e faixa, sim/não, texto e opção.
- A tela e o Manager recebem uma amostra a cada `sensorScanIntervalTicks` (5). Quem controlar algo (autopilot) lê na
  hora, a cada tick: são chamadas de getter, baratas.
- Erro num adaptador vira "indisponível" naquele canal e é logado uma vez, sem derrubar o servidor.
- **Fragilidade.** 🟢 método público ou blockstate; 🟡 campo público de outro mod; 🔴 campo privado (precisa de
  accessor mixin). Nada da fase 1 precisa de 🔴. Um game test coloca cada bloco do catálogo e confere os canais, então
  uma atualização do Create ou do Simulated que renomeie algo falha no teste, não no seu mundo.
- **Limite:** porta montada numa contraption do Create (num Mechanical Bearing, por exemplo) não atualiza, porque o
  Create não executa block entities ali. Em sublevel do Sable funciona.

## 5. Mapa dos blocos

**Como foi medido.** Script sobre os modelos dos jars (Create 6.0.10, Aeronautics 1.3.2, Minecraft 1.21.1), pegada de
8 × 8 px no centro da face. São os modelos **estáticos**; peça animada só foi considerada onde a tabela diz. Os dados
vêm do código descompilado. Nada foi conferido dentro do jogo: os números de encaixe são o ponto de partida da tabela,
e a validação visual ajusta.

**Legenda do encaixe** (px afundados): C cima, B baixo, F frente, T trás, L lados. ✕ não permite. ↓ com `shift` para a
base. "Apoio" é a face onde o bloco já está preso. Todas as linhas entram na beta.6, menos as marcadas "(fora)".
O que se pode escrever em cada bloco está no §6.

### 5.1 Create Aeronautics: controles

| Bloco | Informações | Fonte no código | Encaixe |
| :--- | :--- | :--- | :--- |
| Steering Wheel | **ângulo** (°, ±limite), **limite** (1–360); extra: em uso | `getAngle()` 🟢, `angleInput.getValue()` 🟡, `held` 🟡 | chão: C 0, T 2, L 2, F ✕ (volante). Teto: B 0, T 2, L 2, F ✕ |
| Throttle Lever | posição (0–15), invertido | `getState()` 🟢, blockstate 🟢 | L 4 ↓, F/T 3 ↓, C ✕ (alavanca) |
| Linked Typewriter | teclas pressionadas, em uso | `getPressedKeys()`, `isInUse()` 🟢 | T 0–3, L 0, C ✕ (teclas); irregular |
| Physics Assembler | montado | a confirmar | F/T 2–5, L 2, C ✕ |

### 5.2 Create Aeronautics: sensores

| Bloco | Informações | Fonte no código | Encaixe |
| :--- | :--- | :--- | :--- |
| Altitude Sensor | altura (blocos), pressão, sinal (0–15), faixa mín/máx | `getWorldHeight()`, `getAirPressure()`, `getSignal()` 🟢; `lowSignal`, `highSignal` 🟡 | C 0 (topo curvo), F 4, T 2, L 1 (variante radial no chão) |
| Velocity Sensor | velocidade (m/s), máximo, sinal | `getAdjustedVelocity()`, `getMaxSpeed()`, `getRedstoneStrength()` 🟢 | grades 3, demais 0 (conferir a hélice interna) |
| Gimbal Sensor | ângulo X e Z (°) | `getXAngle()`, `getZAngle()` 🟢 (radianos) | L 0, C ✕ (giroscópio) |
| Navigation Table | ângulo relativo (0–360°), distância, item | `getRelativeAngle()`, `distanceToTarget()`, `getHeldItem()` 🟢 | L 1, C ✕ (ponteiro) |
| Optical Sensor | detectou, distância, bloco, alcance | `hasHit()`, `getRayDistance()`, `getHitBlock()`, `getRange()` 🟢 | lente ✕, demais 0 (uma saliência de 2 px embaixo) |
| Laser Sensor | potência recebida, distância | `currentPower`, `closestHitDistance` 🟡 | 0 em todas |
| Laser Pointer | potência, comprimento do raio | `getPower()`, `getRaycastLength()` 🟢 | L 0, lente ✕ |
| Receivers (directional, modulating) (fora) | sinal recebido | `getReceivedSignal()` 🟢 | só a base |

### 5.3 Create Aeronautics: mecanismos

| Bloco | Informações | Fonte no código | Encaixe |
| :--- | :--- | :--- | :--- |
| Swivel Bearing | ângulo **comandado** (°), montado, travado | `getTargetAngleDegrees()`, `isAssembled()` 🟢, blockstate | face do prato ✕, oposta 1, L 0 ↓ |
| Portable Engine | combustão restante e total (s), superaquecido, infinito | `getCurrentBurnTime()`, `getTotalBurnTime()`, `isSuperHeated()`, `isCurrentFuelInfinite()` 🟢 | C 2, B 0, F/T 1, L 3 (saliência estreita) |
| Torsion Spring | ângulo, limite | `getAngle()` 🟢, `angleInput` 🟡 | L 0 ↓, C ✕ |
| Analog Transmission | sinal, relação de transmissão | `getRotationModifier()` 🟢 | L 0, pontas 1 |
| Directional Gearshift | sentido (-1, 0, +1) | blockstate 🟢 | C/B 0, F/T 1, eixos ✕ |
| Rope Winch | comprimento da corda, máximo, velocidade | `getCurrentValue()`, `getMaxValue()`, `getMovementSpeed()` 🟢 | B 0, F/T 1, tambor ✕ |
| Docking Connector | estado, acoplado | `getOtherConnector()` 🟢, `state` 🔴 | L 0, face de acoplamento ✕ |
| Redstone Accumulator, Inductor | só genéricas | redstone | L 4 ↓; peça fina, as outras faces não encaixam |
| Redstone Magnet | só genéricas | blockstate | 0 em todas |
| Spring (fora) | comprimento | `desiredLength` 🔴 | sem superfície lateral |
| Handles, Nameplates, Sails, Rope Connector, Envelopes, Levitite (fora) | nada útil para voo |  |  |

### 5.4 Create Aeronautics: propulsão, sustentação e Offroad

| Bloco | Informações | Fonte no código | Encaixe |
| :--- | :--- | :--- | :--- |
| Propeller Bearing | empuxo, fluxo de ar, ativo, RPM, potência das velas | `getThrust()`, `getAirflow()`, `isActive()` 🟢, `totalSailPower` 🟡 | face do prato ✕, oposta 1, L 0 |
| Hot Air Burner | força (0–15), gás (m³); do balão: capacidade, volume, empuxo | `getSignalStrength()`, `getGasOutput()`, `getBalloon()` 🟢 | L 0, C ✕ (chama) |
| Steam Vent | força, gás; balão | `signalStrength` 🟡, `getGasOutput()` 🟢 | L 2, C ✕ (jato) |
| Gyroscopic Propeller Bearing | como o Propeller Bearing; inclinação | idem; `tiltVector` 🔴 | face do prato ✕, oposta 2, L 0–3 (ajustar) |
| Andesite e Wooden Propeller | empuxo, fluxo, ativo, RPM | `getThrust()`, `getAirflow()`, `isActive()` 🟢 | pás ✕, oposta 1, L ↓ (conferir as pás) |
| Smart Propeller | idem, ângulo da dobradiça | `hingeAngle` 🟡 | 1–3 (conferir as pás) |
| Mounted Potato Cannon | bloqueado (munição fica com o System Probe) | `isBlocked()` 🟢 | L 1, F/T 1, cano ✕ |
| Wheel Mount (Offroad) | suspensão (-0,45 a 0,65), direção (±30°), pneu, RPM | `getLerpedExtension()`, `getHeldItem()`, `getSpeed()` 🟢; direção pelo redstone | C 0, L 0–1, B ✕ (molas), roda ✕ (confirmar a face) |
| Borehead Bearing (Offroad) | ativo, travado, velocidade da broca | `isActive()`, `isStalled()`, `getRotationSpeed()` 🟢 | face da broca ✕, demais 0–1 |

### 5.5 Create

| Bloco | Informações | Fonte no código | Encaixe |
| :--- | :--- | :--- | :--- |
| Stressometer (no chão) | stress usado e capacidade (su), uso (%), sobrecarga, RPM | `getNetworkStress()`, `getNetworkCapacity()`, `isOverStressed()` 🟢 | C 2, lados de eixo 1, lados com mostrador 0 (cobre o mostrador) |
| Stressometer (na parede) | idem | idem | F 0 (mostrador), C/B 1, L 2 |
| Speedometer | RPM | `getSpeed()` 🟢 | como o Stressometer |
| Mechanical e Windmill Bearing | **ângulo** (0–360°), girando | `getInterpolatedAngle(0)`, `isRunning()` 🟢 | face do prato ✕, oposta 1, L 0 |
| Rotation Speed Controller | RPM de entrada e alvo (-256 a 256) | `targetSpeed` 🟡 | C 2, L 0 |
| Analog Lever | posição (0–15) | `getState()` 🟢 | L 5 ↓, F/T 4 ↓, C ✕ |
| Clockwork Bearing | ângulos dos ponteiros | a confirmar | como o Mechanical Bearing |
| Mechanical Piston | extensão (blocos), movendo | `offset`, `running` 🟡 | C ✕, F/T 1, L 0 |
| Rope e Elevator Pulley | comprimento, velocidade | `getCurrentValue()`, `getMovementSpeed()` 🟢 | lados 1; corda e faces abertas ✕ |
| Gantry Carriage | só cinéticas | família | C 0, L 0–1 |
| Sequenced Gearshift | parado, passo atual (0–5) | `isIdle()` 🟢, blockstate | 0; eixos 1 |
| Gearshift, Clutch, Chain Gearshift | ligado, RPM | blockstate 🟢 | 0–1 |
| Stockpile Switch | nível, mínimo, máximo | `getStockLevel()`, `getMinLevel()`, `getMaxLevel()` 🟢 | 0 em todas |
| Nixie Tube | texto, força | `getDisplayedStrings()`, `getRedstoneStrength()` 🟢 | C 4, F/T 1, L 5 |
| Redstone Link | só genéricas | redstone | lados ↓ 1–2 |
| Blaze Burner | nível de calor, tempo restante (s) | `getHeatLevelFromBlock()`, `getRemainingBurnTime()` 🟢 | L 1, C ✕ |
| Fluid Tank e Steam Engine (caldeira) | calor, água, motores | `BoilerData` 🟡 | tanque 0; motor C 1, F/T 3, L 1 |
| Demais cinéticos (Fan, Pump, Press, Mixer, Millstone, Drill, Saw, Deployer, Gearbox, Water Wheel, Creative Motor, Flywheel, Hand Crank, Valve Handle) | RPM, sobrecarga | família cinética | por bloco, 0–4; Flywheel só nas pontas; manivelas quase sem superfície |
| Sticker, Copper Backtank, Content Observer, Contraption Controls, Repeater e Latch | estendido, ar, observando; senão só genéricas | blockstate, `getAirLevel()` 🟢 | por bloco; os finos só na base |

Vault, Basin, Depot, Drain, Spout, baús e barris guardam itens ou fluidos, que o System Probe já lê; a porta mostra só as
genéricas. Os blocos do próprio mod já publicam na rede e não precisam de porta.

### 5.6 Vanilla

Tudo vem do blockstate ou do comparador, API estável (🟢).

| Bloco | Informação | Encaixe |
| :--- | :--- | :--- |
| Lever | ligado | duas laterais ↓ |
| Repeater, Comparator | ligado, atraso ou modo, sinal | lados ↓ |
| Daylight Detector | luz (0–15), invertido | L 0 ↓, C ✕ |
| Composter, Cauldron | nível | L 0 |
| Beehive, Respawn Anchor, Note Block, Jukebox | mel, cargas, nota, tocando | 0 em todas |
| Furnace (e variantes) | aceso, comparador | 0 em todas |
| Sculk Sensor | fase, força, frequência (comparador) | L 0–1, C ✕ |
| Observer, Target, Lamp, Piston, Door, Trapdoor, Hopper | ligado, aberto, estendido | face cheia: 0 |
| Pó de redstone, placas de pressão, trilho detector (fora) | força | sem onde encostar: ler pela porta no bloco de baixo |

### 5.7 Este mod

| Bloco | Informação | Encaixe |
| :--- | :--- | :--- |
| Table Holder | inclinação do painel (total, X, Y) e limite; só leitura, escrever fica para depois | pé: laterais ↓, embaixo 0; lado da junta ✕ |

## 6. Saída

### 6.1 Beta.6: redstone

- **Desligada por padrão.** Ler não interfere em nada; escrever é uma escolha por porta.
- **Sinais:** analógico 0–15, liga/desliga (0 ou 15) e pulso.
- **Destino:** o bloco encostado, como uma alavanca presa nele (energiza também através de bloco sólido).
- **Quem comanda:** um valor fixo na tela da porta, ou um computador do CC:Tweaked.
- **Arbitragem:** o programa que assume a saída tem prioridade sobre o valor da tela. Se o computador se desconecta, a
  saída volta ao valor seguro da porta (0 por padrão).
- **Lado importa na beta.6:** em blocos que leem o lado do sinal (Wheel Mount, Directional Gearshift), a face onde a
  porta está escolhe a função. Na beta.7 o comando direto tira essa restrição.
- Onde o bloco lê redstone de qualquer face (Clutch, Hot Air Burner, travas, pistões), a beta.6 já controla tudo.

### 6.2 Beta.7: Redstone Link e comando direto

Regra pedida por você: em modo direto, a porta manipula **todas as interações que o bloco permite, a partir de qualquer
face**. Se o bloco já expõe método, usamos o método; se a função só existe por redstone numa face específica, um mixin
resolve (§6.3).

| Bloco | O que a porta manipula | Como |
| :--- | :--- | :--- |
| Steering Wheel | ângulo, limite | API: `targetAngleToUpdate`, `angleInput` |
| Throttle Lever | posição 0–15, inverter | API: `setSignal()` |
| Analog Lever | posição 0–15 | API: `changeState()` |
| Linked Typewriter | pressionar e soltar as teclas já configuradas | API: `pressKey()`, `releaseKey()` |
| Wheel Mount | **esquerda, direita, freio** | **mixin** |
| Directional Gearshift | **esquerda, direita** | **mixin** |
| Redstone Accumulator | **somar, subtrair**; atraso | **mixin**; atraso por API |
| Redstone Inductor | **entrada** | **mixin** |
| Hot Air Burner, Steam Vent | força; quantidade de gás | redstone; API (valor de rolagem) |
| Speed Controller, Creative Motor | RPM | API (valor de rolagem) |
| Torsion Spring | limite; liberar | API; redstone |
| Velocity, Optical e Altitude Sensor | máximo, alcance, faixa mín/máx | API |
| Propeller e Gyroscopic Bearing | empurrar ou puxar; no giroscópio, o redstone nivela o disco | API; redstone |
| Swivel Bearing | travar; montar e desmontar | redstone; API: `assemble()`, `disassemble()` |
| Mechanical, Windmill, Clockwork e Borehead Bearing | montar e desmontar, modo | API |
| Piston, Pulley, Gantry | modo, desmontar | API |
| Physics Assembler | montar e desmontar a aeronave | API: `assembleOrDisassemble()` |
| Sequenced Gearshift | disparar, rodar um passo | redstone; API: `run()` |
| Hand Crank, Valve Handle | girar | API: `turn()`, `activate()` |
| Nixie Tube | texto | API: `displayCustomText()` |
| Clutch, Gearshift, Chain Gearshift, Analog Transmission, Deployer, Sticker, Docking Connector, Redstone Magnet, Laser Pointer, Potato Cannon, Redstone Link | a função de redstone de cada um | redstone, qualquer face (já na beta.6) |
| Lever (vanilla) | acionar | API: `pull()` |
| Porta, alçapão, portão, lâmpada, pistão, funil, dispenser, note block | abrir, acender, disparar | redstone (já na beta.6) |
| Daylight Detector, Repeater, Comparator | inverter, atraso, modo | blockstate |
| Rope Winch, Spring, Portable Engine, sensores restantes | não têm entrada de controle | |

Ficam de fora as interações que pedem um item na mão (chave inglesa, corante, colocar item): são de construção, não de
pilotagem.

### 6.3 Casos que exigem mixin (destaque pedido)

Todos são para a beta.7. Cada mixin faz o bloco ler o **maior** valor entre o redstone real e o da porta, então o
circuito que você já montou continua funcionando.

| Bloco | O que o mixin altera | Risco |
| :--- | :--- | :--- |
| **Wheel Mount** (Offroad) | a direção lida em `getSteeringSignal()` (faces esquerda e direita) e o freio (face de cima, lido em dois pontos: física e giro da roda) | **Alto.** Fica dentro da física das rodas; uma atualização do Offroad pode mudar esses métodos, e um freio preso estraga o pouso |
| **Directional Gearshift** (Simulated) | os sinais esquerdo e direito em `getPoweredState()`. O bloco só recalcula quando um vizinho muda, então a porta também o avisa | Médio. Método pequeno e isolado |
| **Redstone Accumulator** (Simulated) | as entradas de somar (traseira) e subtrair (laterais) em `getUpdatedBlockstate()` | Baixo |
| **Redstone Inductor** (Simulated) | a entrada única em `getBackSignal()` | Baixo |
| Repeater e Comparator (vanilla), **não recomendado** | entradas lateral e traseira em `DiodeBlock`, código do Minecraft usado por todo circuito | Alto para pouco ganho |

Proteção: cada mixin é opcional na carga (`require = 0`) e tem um game test que prova que entrou. Se o Simulated ou o
Offroad mudarem, o teste falha e a porta mostra a ação como indisponível, em vez de derrubar o jogo.

## 7. Labels

- Nome na porta e label opcional em cada informação, até 32 caracteres, editados só na tela da porta.
- **Única na rede** (decisão de 2026-12-26), sem diferenciar maiúsculas. O servidor recusa a repetida e diz qual porta já a usa.
- Se duas redes forem unidas depois e houver repetidas, o Manager marca as duas e a consulta por label responde
  "ambígua". Nunca escolhe uma em silêncio.
- Por dentro, cada porta tem um id estável. A lógica futura aponta para (porta, informação); renomear não quebra nada.
- As labels ficam salvas na porta e sobrevivem à montagem em sublevel.

## 8. I/O Manager

Bloco endpoint com tela, ligado por Wire Connector como o Avionics Computer.

```
┌ I/O Manager ─ 4 portas ───────────────── [ buscar ] ─┐
│ ● Manche esquerdo      Steering Wheel     2 m à frente│
│     roll_cmd        -37,5 °     Limite     180 °      │
│ ● Motor principal      Portable Engine    5 m atrás   │
│     fuel_left       412 s       rpm        128        │
│ ● Flaps  ⇧ saída 7     Analog Transmission            │
│ ⚠ Porta 4              sem bloco                      │
└───────────────────────────────────────────────────────┘
```

- Somente leitura, como você pediu: centraliza, busca e mostra labels, valores, saída e problemas.
- Passar o mouse numa porta destaca o bloco no mundo.
- As portas funcionam sem ele. A lógica de fluxos, quando vier, mora aqui.

## 9. Rede e CC:Tweaked

- A porta é o próprio conector e, como bloco do mod, repassa a rede entre os cabos ligados nela.
- **Ler um bloco não junta redes.** Só blocos do mod retransmitem entre faces (decisão de 2026-12-26), então um bloco do
  Create, do Aeronautics ou vanilla nunca serve de ponte. A porta também não conta como conector do bloco encostado.
- `io_port`: `getHost()`, `getChannels()`, `read(canal ou label)`, `setLabel()`, `setOutput(n)`, `pulse(ticks)`,
  `releaseOutput()`.
- `io_manager`: `list()`, `read(label)`, `write(label, n)`. Um computador encostado nele alcança a aeronave inteira.

## 10. O que muda no autopilot

Decidido em 2026-12-26: a porta substitui o `Control Servo`. O [plano do autopilot](autopilot-plan.md) já foi atualizado.

| Antes | Com a I/O Port |
| :--- | :--- |
| §3.2 bloco `Control Servo`, uma linha do mapa cada | a porta em modo de saída; uma peça a menos para modelar |
| §2 mapa configurado na tela do servo | mapa na tela do Autoflight Computer, apontando para portas pela label |
| §2 transportes: Link e faces | mais o comando direto |
| §3.3 aprender frequência (teach-in) | continua só para Link |
| §3.4 checagem de controles pela ARU | também confere o ângulo real do volante e dos bearings |
| §6 override por força de sinal ou comparador | volante em uso (`held`) e alavanca mexida pelo jogador |
| §9 "o autopilot não aciona controles cinéticos" | o volante aceita um ângulo por código, se o teste em jogo confirmar |
| §8 beta.1 entrega computador e servo | entrega o computador sobre portas que já existem |

Limite a considerar: o Steering Wheel gira a 16 RPM (cerca de 96° por segundo) e só aceita um alvo novo quando termina o
movimento anterior, então uma malha que passe por ele fica em torno de 6 correções por segundo, e não 20. O ângulo do
Swivel Bearing é o comandado; o físico pode atrasar.

## 11. Testes

- **Unitários:** leitura e validação da tabela de encaixe, rotação de faces, unicidade de label, arbitragem da saída.
- **Game tests** (rodam no meu ambiente): cada bloco do catálogo com a porta em cada face permitida (encaixe e canais),
  saída chegando ao bloco, porta sem contar o próprio sinal, redes que não se juntam.
- **Prancha de encaixe:** imagens de cada bloco com a porta, geradas dos modelos, para você aprovar antes do jogo.
- **Em jogo (você):** encaixe, luz nas peças afundadas, Sodium e shaders, colisão em sublevel, multiplayer.

## 12. Fases

| Versão | Entrega |
| :--- | :--- |
| `v0.6.0-beta.7` (implementado) | Porta e Manager com receitas e lang `en_us`/`pt_br`; encaixe `depth`/`shift`; todo o catálogo de leitura; labels; saída 0–15, liga e pulso em redstone, por tela e CC; portas como fonte do Gauge e do EICAS (`io:<label>`); Display Link; Ponder; documentação e testes. |
| `v0.6.0-beta.7` (a fazer) | Saída por Redstone Link e comando direto, com os mixins do §6.3. Junto com o que a beta.7 já previa (shaders e configuração). |
| `v0.7` | Autopilot sobre as portas. |

**Riscos:** modelo deslocado para fora da célula pode iluminar errado ou colidir de forma estranha em sublevel (o Sable
monta colisores próprios); comando direto e mixins dependem de código interno do Simulated e do Offroad.

## 13. Decisões (2026-12-26)

1. Nomes: `I/O Port` ("Terminal I/O") e `I/O Manager` ("Gerenciador I/O").
2. Tudo na beta.6, com o ajuste do item 3.
3. Beta.6 só com saída em redstone; o resto fica para a beta.7, e o modo direto manipula todas as interações do bloco por
   qualquer face (§6.2).
4. A porta substitui o `Control Servo`.
5. Blocos do catálogo e qualquer face cheia, inclusive faces com mostrador.
6. Label única por rede.

**Em aberto para a beta.7** (não travam a beta.6):

- Montar e desmontar (Physics Assembler e bearings) pela porta. Recomendo incluir, atrás de uma chave "liberar montagem"
  desligada por padrão, porque um comando errado em voo destrói a aeronave.
- Mixin em Repeater e Comparator. Recomendo não fazer.
