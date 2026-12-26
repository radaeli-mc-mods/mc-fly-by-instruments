# I/O Port e I/O Manager: plano técnico (v0.6.0-beta.6 em diante)

**Estado:** proposta (2026-12-26). Nada foi implementado. Base: o `System Probe`, a rede de cabos (com o relay entre faces
do PR #24, limitado aos blocos do mod) e o [plano do autopilot](autopilot-plan.md). Nomes provisórios, ver §13.

## 1. Resumo

A **I/O Port** é uma peça pequena, parecida com o System Probe, que se encosta num bloco. Ela **lê** informações
específicas daquele bloco (o ângulo do Steering Wheel, a posição do Throttle Lever, o stress do Stressometer) e pode
**escrever** um sinal nele. Cada informação ganha uma label. O **I/O Manager** é um bloco da rede que mostra todas as
portas, suas labels e valores numa tela só.

| Item | Proposta |
| :--- | :--- |
| Peça | `I/O Port` (`io_port`), ela mesma é o conector do cabo, como o System Probe |
| Central | `I/O Manager` (`io_manager`), endpoint com tela |
| Leitura | catálogo feito à mão, bloco a bloco; nada de despejar NBT |
| Saída (proposta minha) | redstone 0–15 no bloco encostado, comandado pela tela ou por CC:Tweaked |
| Encaixe | a peça afunda até a superfície do bloco, por uma tabela medida por face |
| Autopilot | a porta substitui o `Control Servo` do plano atual (§10) |

**Cabe na beta.6?** Inteiro, não. Cabe uma **fase 1** com a porta, o Manager, as labels, saída analógica e 14 blocos
prioritários (§12). O código dela é trabalho de poucas horas para mim. O que segura o prazo é a validação dentro do jogo
(encaixe visual, luz, sublevel), que só você faz, e a beta.6 já carrega mudanças ainda não testadas em jogo.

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

- `depth` (0 a 8): quantos pixels o modelo afunda na direção do bloco.
- `shift` (nenhum ou um dos lados): desloca 4 px dentro da face, para blocos baixos. Num Throttle Lever no chão, o
  centro da face lateral é ar; a porta desce e encosta na base.

Os dois saem de uma **tabela por bloco, estado e face**, em datapack (`data/.../io_mounts/<mod>/<bloco>.json`). O valor
entra em `ownWireOffset`, então hitbox e cabo acompanham. Os modelos das variantes são gerados por script a partir de um
único `.bbmodel`. Não precisa de renderer próprio, e funciona em Ponder e schematics.

Regras:

- `depth` = recuo da superfície de apoio sob a base da porta, arredondado para cima (1,95 px vira 2). A peça entra no
  máximo 0,05 px no bloco, o que não se vê.
- **Z-fighting** só existe entre faces coplanares, viradas para o mesmo lado e sobrepostas. A base da porta encontra o
  bloco com a normal oposta, e nenhuma face da porta usa `cullface`. O caso de risco é uma saliência estreita sob a
  base, com a mesma largura dela (acontece nas laterais do Portable Engine): ajusta-se o `depth` daquela face.
- Superfície em degraus: apoia no ponto mais alto sob a base.
- Face proibida: onde há peça móvel (prato de bearing, volante, pás, alavanca, ponteiro) ou não há superfície. A
  colocação é recusada com uma mensagem.
- Bloco fora do catálogo: aceita em qualquer face **cheia**, com `depth 0`, e mostra só as informações genéricas.

A regra atual de sobrevivência do conector exige colisão no host, e alavancas e botões vanilla não têm. A porta precisa
de regra própria para aceitar os blocos do catálogo.

### 3.3 Modelo

Menor que o System Probe (10 × 10 px de flange, 6 de altura), para caber em faces estreitas: flange 8 × 8 × 1, corpo
6 × 6 × 3, bota do cabo 4 × 4 × 1, altura 5. Um indicador pequeno fica vermelho quando a saída está ligada (no guia
visual, vermelho é estado de saída). Modelagem no Blockbench, em `blockbench/io-port/`, seguindo o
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
base. "Apoio" é a face onde o bloco já está preso. "Saída" diz se escrever faz sentido: `redstone` (o redstone no bloco
muda algo) ou `direto` (dá para escrever no próprio controle, fase 2). **Fase** 1 é o corte da beta.6.

### 5.1 Create Aeronautics: controles

| Bloco | Informações | Fonte no código | Encaixe | Saída | Fase |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Steering Wheel | **ângulo** (°, ±limite), **limite** (1–360); extra: em uso | `getAngle()` 🟢, `angleInput.getValue()` 🟡, `held` 🟡 | chão: C 0, T 2, L 2, F ✕ (volante). Teto: B 0, T 2, L 2, F ✕ | direto: `targetAngleToUpdate` 🟡 | 1 |
| Throttle Lever | posição (0–15), invertido | `getState()` 🟢, blockstate 🟢 | L 4 ↓, F/T 3 ↓, C ✕ (alavanca) | direto: `setSignal()` 🟢 | 1 |
| Linked Typewriter | teclas pressionadas, em uso | `getPressedKeys()`, `isInUse()` 🟢 | T 0–3, L 0, C ✕ (teclas); irregular | não | 2 |
| Physics Assembler | montado | a confirmar | F/T 2–5, L 2, C ✕ | não | 2 |

### 5.2 Create Aeronautics: sensores

| Bloco | Informações | Fonte no código | Encaixe | Saída | Fase |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Altitude Sensor | altura (blocos), pressão, sinal (0–15), faixa mín/máx | `getWorldHeight()`, `getAirPressure()`, `getSignal()` 🟢; `lowSignal`, `highSignal` 🟡 | C 0 (topo curvo), F 4, T 2, L 1 (variante radial no chão) | não | 1 |
| Velocity Sensor | velocidade (m/s), máximo, sinal | `getAdjustedVelocity()`, `getMaxSpeed()`, `getRedstoneStrength()` 🟢 | grades 3, demais 0 (conferir a hélice interna) | não | 1 |
| Gimbal Sensor | ângulo X e Z (°) | `getXAngle()`, `getZAngle()` 🟢 (radianos) | L 0, C ✕ (giroscópio) | não | 2 |
| Navigation Table | ângulo relativo (0–360°), distância, item | `getRelativeAngle()`, `distanceToTarget()`, `getHeldItem()` 🟢 | L 1, C ✕ (ponteiro) | não | 2 |
| Optical Sensor | detectou, distância, bloco, alcance | `hasHit()`, `getRayDistance()`, `getHitBlock()`, `getRange()` 🟢 | lente ✕, demais 0 (uma saliência de 2 px embaixo) | não | 2 |
| Laser Sensor | potência recebida, distância | `currentPower`, `closestHitDistance` 🟡 | 0 em todas | não | 2 |
| Laser Pointer | potência, comprimento do raio | `getPower()`, `getRaycastLength()` 🟢 | L 0, lente ✕ | redstone | 2 |
| Receivers (directional, modulating) | sinal recebido | `getReceivedSignal()` 🟢 | só a base; **não recomendado** | não | fora |

### 5.3 Create Aeronautics: mecanismos

| Bloco | Informações | Fonte no código | Encaixe | Saída | Fase |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Swivel Bearing | ângulo **comandado** (°), montado, travado | `getTargetAngleDegrees()`, `isAssembled()` 🟢, blockstate | face do prato ✕, oposta 1, L 0 ↓ | redstone (trava) | 1 |
| Portable Engine | combustão restante e total (s), superaquecido, infinito | `getCurrentBurnTime()`, `getTotalBurnTime()`, `isSuperHeated()`, `isCurrentFuelInfinite()` 🟢 | C 2, B 0, F/T 1, L 3 (saliência estreita) | não | 1 |
| Torsion Spring | ângulo, limite | `getAngle()` 🟢, `angleInput` 🟡 | L 0 ↓, C ✕ | direto (limite) | 2 |
| Analog Transmission | sinal, relação de transmissão | `getRotationModifier()` 🟢 | L 0, pontas 1 | redstone | 2 |
| Directional Gearshift | sentido (-1, 0, +1) | blockstate 🟢 | C/B 0, F/T 1, eixos ✕ | redstone (o lado importa) | 2 |
| Rope Winch | comprimento da corda, máximo, velocidade | `getCurrentValue()`, `getMaxValue()`, `getMovementSpeed()` 🟢 | B 0, F/T 1, tambor ✕ | redstone (a confirmar) | 2 |
| Docking Connector | estado, acoplado | `getOtherConnector()` 🟢, `state` 🔴 | L 0, face de acoplamento ✕ | redstone | 2 |
| Redstone Accumulator, Inductor | só genéricas | redstone | só a base; peça fina | redstone | fora |
| Redstone Magnet | só genéricas | blockstate | 0 em todas | redstone | 2 (genérica) |
| Spring | comprimento | `desiredLength` 🔴 | sem superfície lateral | não | fora |
| Handles, Nameplates, Sails, Rope Connector, Envelopes, Levitite | nada útil para voo | | | | fora |

### 5.4 Create Aeronautics: propulsão, sustentação e Offroad

| Bloco | Informações | Fonte no código | Encaixe | Saída | Fase |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Propeller Bearing | empuxo, fluxo de ar, ativo, RPM, potência das velas | `getThrust()`, `getAirflow()`, `isActive()` 🟢, `totalSailPower` 🟡 | face do prato ✕, oposta 1, L 0 | não | 1 |
| Hot Air Burner | força (0–15), gás (m³); do balão: capacidade, volume, empuxo | `getSignalStrength()`, `getGasOutput()`, `getBalloon()` 🟢 | L 0, C ✕ (chama) | redstone | 1 |
| Steam Vent | força, gás; balão | `signalStrength` 🟡, `getGasOutput()` 🟢 | L 2, C ✕ (jato) | redstone | 2 |
| Gyroscopic Propeller Bearing | como o Propeller Bearing; inclinação | idem; `tiltVector` 🔴 | face do prato ✕, oposta 2, L 0–3 (ajustar) | redstone | 2 |
| Andesite e Wooden Propeller | empuxo, fluxo, ativo, RPM | `getThrust()`, `getAirflow()`, `isActive()` 🟢 | pás ✕, oposta 1, L ↓ (conferir as pás) | não | 2 |
| Smart Propeller | idem, ângulo da dobradiça | `hingeAngle` 🟡 | 1–3 (conferir as pás) | redstone | 2 |
| Mounted Potato Cannon | bloqueado (munição fica com o System Probe) | `isBlocked()` 🟢 | L 1, F/T 1, cano ✕ | redstone | 2 |
| Wheel Mount (Offroad) | suspensão (-0,45 a 0,65), direção (±30°), pneu, RPM | `getLerpedExtension()`, `getHeldItem()`, `getSpeed()` 🟢; direção pelo redstone | C 0, L 0–1, B ✕ (molas), roda ✕ (confirmar a face) | redstone (esquerda/direita) | 2 |
| Borehead Bearing (Offroad) | ativo, travado, velocidade da broca | `isActive()`, `isStalled()`, `getRotationSpeed()` 🟢 | face da broca ✕, demais 0–1 | não | 2 |

### 5.5 Create

| Bloco | Informações | Fonte no código | Encaixe | Saída | Fase |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Stressometer (no chão) | stress usado e capacidade (su), uso (%), sobrecarga, RPM | `getNetworkStress()`, `getNetworkCapacity()`, `isOverStressed()` 🟢 | C 2, lados de eixo 1, lados com mostrador 0 (cobre o mostrador) | não | 1 |
| Stressometer (na parede) | idem | idem | F 0 (mostrador), C/B 1, L 2 | não | 1 |
| Speedometer | RPM | `getSpeed()` 🟢 | como o Stressometer | não | 1 |
| Mechanical e Windmill Bearing | **ângulo** (0–360°), girando | `getInterpolatedAngle(0)`, `isRunning()` 🟢 | face do prato ✕, oposta 1, L 0 | não | 1 |
| Rotation Speed Controller | RPM de entrada e alvo (-256 a 256) | `targetSpeed` 🟡 | C 2, L 0 | direto | 1 |
| Analog Lever | posição (0–15) | `getState()` 🟢 | L 5 ↓, F/T 4 ↓, C ✕ | direto | 1 |
| Clockwork Bearing | ângulos dos ponteiros | a confirmar | como o Mechanical Bearing | não | 2 |
| Mechanical Piston | extensão (blocos), movendo | `offset`, `running` 🟡 | C ✕, F/T 1, L 0 | não | 2 |
| Rope e Elevator Pulley | comprimento, velocidade | `getCurrentValue()`, `getMovementSpeed()` 🟢 | lados 1; corda e faces abertas ✕ | não | 2 |
| Gantry Carriage | só cinéticas | família | C 0, L 0–1 | não | 2 |
| Sequenced Gearshift | parado, passo atual (0–5) | `isIdle()` 🟢, blockstate | 0; eixos 1 | direto (`run`) | 2 |
| Gearshift, Clutch, Chain Gearshift | ligado, RPM | blockstate 🟢 | 0–1 | redstone | 2 |
| Stockpile Switch | nível, mínimo, máximo | `getStockLevel()`, `getMinLevel()`, `getMaxLevel()` 🟢 | 0 em todas | não | 2 |
| Nixie Tube | texto, força | `getDisplayedStrings()`, `getRedstoneStrength()` 🟢 | C 4, F/T 1, L 5 | redstone | 2 |
| Redstone Link | só genéricas | redstone | lados ↓ 1–2 | redstone | 2 |
| Blaze Burner | nível de calor, tempo restante (s) | `getHeatLevelFromBlock()`, `getRemainingBurnTime()` 🟢 | L 1, C ✕ | não | 2 |
| Fluid Tank e Steam Engine (caldeira) | calor, água, motores | `BoilerData` 🟡 | tanque 0; motor C 1, F/T 3, L 1 | não | 2 |
| Demais cinéticos (Fan, Pump, Press, Mixer, Millstone, Drill, Saw, Deployer, Gearbox, Water Wheel, Creative Motor, Flywheel, Hand Crank, Valve Handle) | RPM, sobrecarga | família cinética | por bloco, 0–4; Flywheel só nas pontas; manivelas quase sem superfície | conforme o bloco | 2 |
| Sticker, Copper Backtank, Content Observer, Contraption Controls, Repeater e Latch | estendido, ar, observando; senão só genéricas | blockstate, `getAirLevel()` 🟢 | por bloco; os finos só na base | conforme o bloco | 2 |

Vault, Basin, Depot, Drain, Spout, baús e barris guardam itens ou fluidos, que o System Probe já lê; a porta mostra só as
genéricas. Os blocos do próprio mod já publicam na rede e não precisam de porta.

### 5.6 Vanilla

Tudo vem do blockstate ou do comparador, API estável (🟢).

| Bloco | Informação | Encaixe | Saída | Fase |
| :--- | :--- | :--- | :--- | :--- |
| Lever, Button | ligado | lados ↓ | direto (acionar) | 2 |
| Repeater, Comparator | ligado, atraso ou modo, sinal | lados ↓ | não | 2 |
| Daylight Detector | luz (0–15), invertido | L 0 ↓, C ✕ | não | 2 |
| Composter, Cauldron | nível | L 0 | não | 2 |
| Beehive, Respawn Anchor, Note Block, Jukebox | mel, cargas, nota, tocando | 0 em todas | redstone em parte | 2 |
| Furnace (e variantes) | aceso, comparador | 0 em todas | não | 2 |
| Sculk Sensor | fase, força, frequência (comparador) | L 0–1, C ✕ | não | 2 |
| Observer, Target, Lamp, Piston, Door, Trapdoor, Hopper | ligado, aberto, estendido | face cheia: 0 | redstone | 2 (genérica) |
| Pó de redstone, placas de pressão, trilho detector | força | sem onde encostar: ler pela porta no bloco de baixo | | fora |

## 6. Saída (proposta minha, para você aprovar)

Seu pedido deixou a saída em aberto. Proponho:

- **Desligada por padrão.** Ler não interfere em nada; escrever é uma escolha por porta.
- **Sinais:** analógico 0–15, liga/desliga (0 ou 15) e pulso.
- **Destino na fase 1:** o bloco encostado, como uma alavanca presa nele (energiza também através de bloco sólido).
  Fase 2: **Redstone Link** (dois itens de frequência) e **comando direto** no controle: girar o Steering Wheel, mover o
  Throttle Lever, ajustar o Speed Controller, com o movimento aparecendo no mundo.
- **Quem comanda nesta versão:** você, por um valor fixo na tela da porta; e um computador do CC:Tweaked. O autopilot e
  a futura lógica por labels usam a mesma entrada.
- **Arbitragem:** o programa que assume a saída tem prioridade sobre o valor da tela. Se ele some (computador removido,
  cabo cortado), a saída volta ao valor seguro da porta (0 por padrão). Se o jogador segura o volante ou mexe na
  alavanca, o comando direto solta.
- **Lado importa:** em blocos que leem o lado do sinal (Wheel Mount, Directional Gearshift), a face onde a porta está
  escolhe a função.

## 7. Labels

- Nome na porta e label opcional em cada informação, até 32 caracteres, editados só na tela da porta.
- **Única na rede**, sem diferenciar maiúsculas. O servidor recusa a repetida e diz qual porta já a usa.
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

A porta é a peça que o [plano do autopilot](autopilot-plan.md) chama de `Control Servo`, com leitura junto. Proponho
não criar o servo. O plano do autopilot só é editado depois da sua aprovação.

| Plano atual | Com a I/O Port |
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

| Fase | Entrega |
| :--- | :--- |
| **1 (beta.6)** | Porta e Manager com receitas e lang `en_us`/`pt_br`; encaixe `depth`/`shift`; famílias genérica e cinética; os 14 blocos marcados "1"; labels; saída 0–15, liga e pulso no bloco, por tela e CC; documentação e testes. |
| **2 (depois da beta.6)** | Resto do catálogo, saída por Redstone Link, comando direto, portas como fonte do Gauge e do EICAS (`io:<label>`), Display Link, Ponder. |
| **3 (v0.7)** | Autopilot sobre as portas. |

A fase 2 não entra sozinha na beta.7, que o [plano da v0.6](v0.6-implementation-plan.md) já reserva para outra entrega.
Ponder ficou na fase 2 para encurtar a beta.6; as versões anteriores saíram com Ponder, então é um corte consciente.

**Riscos:** modelo deslocado para fora da célula pode iluminar errado ou colidir de forma estranha em sublevel (o Sable
monta colisores próprios); comando direto usa campos internos do Simulated; o nome do canal e a faixa de alguns blocos da
fase 2 ainda precisam ser confirmados.

## 13. Decisões que são suas

1. **Nomes.** Recomendo `I/O Port` ("Terminal I/O" em português, porque "Porta" lê como porta de casa) e `I/O Manager`
   ("Gerenciador I/O").
2. **Beta.6.** Recomendo segurar a beta.6 e incluir a fase 1. A alternativa é publicar a beta.6 como está e levar a I/O
   inteira para a versão seguinte, se o prazo pesar mais.
3. **Saída na fase 1.** Recomendo redstone no bloco encostado, comandado pela tela e por CC; Link e comando direto na
   fase 2. Se os seus controles de voo dependem de Redstone Link, ele sobe para a fase 1.
4. **Autopilot.** Recomendo trocar o `Control Servo` pela porta.
5. **Onde a porta pode ir.** Recomendo os blocos do catálogo mais qualquer face cheia, inclusive as laterais com
   mostrador dos medidores (a porta cobre o mostrador). A alternativa é proibir as faces com mostrador.
6. **Label repetida.** Recomendo única por rede, recusando na hora de renomear.
