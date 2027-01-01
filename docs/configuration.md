# Configuration

This reference applies to Fly by Instruments on Minecraft 1.21.1 / NeoForge.

## aeronautics_fly_by_instruments-server.toml

Format: TOML. The base file is generated in config/ in the instance or server directory. The world owner or server administrator edits it. A file with the same name in saves/&lt;world&gt;/serverconfig/ (singleplayer) or &lt;world&gt;/serverconfig/ (dedicated server) overrides the base configuration for that world. Server values apply to all connected players.

Close the world or stop the server before editing, then reopen/restart to apply the file. Keep values within the inclusive ranges below; NeoForge validates the configuration against this schema and corrects invalid entries during loading.

```toml
#Maximum cable and endpoint blocks visited while discovering one avionics network.
# Default: 4096
# Range: 1 ~ 1000000
maxAvionicsNetworkBlocks = 4096
#Ticks between server-side acquisition sensor scans.
# Default: 5
# Range: 1 ~ 1200
sensorScanIntervalTicks = 5
#Maximum Radar Altimeter range in blocks.
# Default: 128
# Range: 1 ~ 4096
radarAltimeterMaxRange = 128
#Maximum Terrain Scanner range in blocks.
# Default: 128
# Range: 1 ~ 4096
terrainScannerMaxRange = 128
#How long a Terrain Scanner remembers a contact its rotating rays saw, in ticks; 0 keeps only the
#latest scan.
# Default: 20
# Range: 0 ~ 100
terrainScannerMemoryTicks = 20
#Farthest the Avionics Computer looks along the flight path in the terrain heightmap, in blocks,
#when a front Terrain Scanner is on the network; 0 turns the look-ahead off.
# Default: 256
# Range: 0 ~ 1024
terrainLookaheadMaxDistance = 256
#Block light emitted by a modular table with a fully lit lamp; 0 disables it.
# Default: 5
# Range: 0 ~ 15
lampLightLevel = 5
#Longest Avionics Wire span between two consecutive connectors/supports, in blocks.
# Default: 24
# Range: 2 ~ 64
wireMaxSpan = 24
#Most connectors and supports a single Avionics Wire may pass through, ends included.
# Default: 32
# Range: 2 ~ 128
wireMaxPoints = 32
#Blocks of wire made from one Avionics Wire item (costs round up).
# Default: 8
# Range: 1 ~ 64
wireBlocksPerItem = 8
#Whether silencing a panel also mutes the spoken PULL UP of the Aural Warning Module.
#Real aircraft keep calling PULL UP while it holds, so the default is false.
calloutSilenceMutesPullUp = false
#Steepest tilt a Table Holder ball joint may give a panel, in degrees (floored to 5-degree steps).
# Default: 45
# Range: 0 ~ 75
tableTiltMaxDegrees = 45
#Most nodes the flows of one I/O Manager may run, counting the inside of each subflow where it is used.
# Default: 128
# Range: 1 ~ 512
flowMaxNodes = 128
#Most steps the flows of one I/O Manager run in a tick; a run that goes over it stops there.
# Default: 512
# Range: 16 ~ 8192
flowMaxStepsPerTick = 512
```

| Key | Type | Default | Accepted values (inclusive) | Effect |
| --- | --- | --- | --- | --- |
| `maxAvionicsNetworkBlocks` | Integer | 4096 | 1–1000000 | Maximum visited nodes/devices in one network discovery. |
| `sensorScanIntervalTicks` | Integer | 5 | 1–1200 | Ticks between sensor scans (20 ticks = 1 second at 20 TPS). |
| `radarAltimeterMaxRange` | Integer | 128 | 1–4096 | Maximum altitude measurement distance, in blocks. |
| `terrainScannerMaxRange` | Integer | 128 | 1–4096 | Maximum scan distance for both terrain scanners, in blocks. |
| `terrainScannerMemoryTicks` | Integer | 20 | 0–100 | How long a terrain scanner keeps the contacts of its rotating rays; 0 returns to the fixed pattern with no memory. See [terrain-scanner.md](terrain-scanner.md#varredura-rotativa-e-memória). |
| `terrainLookaheadMaxDistance` | Integer | 256 | 0–1024 | How far the Avionics Computer follows the flight path through the loaded terrain heightmap when a front scanner is present; 0 turns it off. |
| `lampLightLevel` | Integer | 5 | 0–15 | Maximum block light from a fully lit panel; 0 disables block light. |
| `wireMaxSpan` | Integer | 24 | 2–64 | Longest span between consecutive wire nodes, in blocks. |
| `wireMaxPoints` | Integer | 32 | 2–128 | Maximum points in a wire route, including both ends. |
| `wireBlocksPerItem` | Integer | 8 | 1–64 | Wire length per item, in blocks; item cost rounds up. |
| `calloutSilenceMutesPullUp` | Boolean | false | true/false | When true, silencing a panel also mutes the spoken PULL UP of its Aural Warning Module; by default PULL UP keeps speaking. |
| `tableTiltMaxDegrees` | Integer | 45 | 0–75 | Steepest tilt of a panel on Table Holders, in degrees; floored to 5-degree steps, 0 turns the ball joint off. A lower value levels panels tilted past it. |
| `flowMaxNodes` | Integer | 128 | 1–512 | Nodes the flows of one I/O Manager may run. |
| `flowMaxStepsPerTick` | Integer | 512 | 16–8192 | Steps the flows of one I/O Manager run in a tick. |

All keys are top-level integers except `calloutSilenceMutesPullUp`, a boolean. There are no groups, lists, string identifiers or enum values in this file. No separate client/common configuration file is registered by the mod.

Per-device ranges, frequencies, aperture, sensitivity, panel indications, callout settings (volume, altitude marks, minimums) and waypoints are saved with the devices, not in this file. Wiring View and Ponder keys are set in Minecraft Controls. See the [Ponder tutorials](ponder.md) and functional player guides.

---

# Configurações

Esta referência se aplica ao Fly by Instruments no Minecraft 1.21.1 / NeoForge.

## aeronautics_fly_by_instruments-server.toml

Formato: TOML. O arquivo base é gerado em config/ no diretório da instância ou servidor. O dono do mundo ou administrador edita o arquivo. Um arquivo de mesmo nome em saves/&lt;mundo&gt;/serverconfig/ (singleplayer) ou &lt;mundo&gt;/serverconfig/ (servidor dedicado) substitui a configuração base para esse mundo. Os valores do servidor valem para todos os jogadores conectados.

Feche o mundo ou pare o servidor antes de editar e reabra/reinicie para aplicar o arquivo. Respeite os limites inclusivos abaixo; o NeoForge valida a configuração contra este schema e corrige entradas inválidas durante o carregamento.

```toml
#Maximum cable and endpoint blocks visited while discovering one avionics network.
# Default: 4096
# Range: 1 ~ 1000000
maxAvionicsNetworkBlocks = 4096
#Ticks between server-side acquisition sensor scans.
# Default: 5
# Range: 1 ~ 1200
sensorScanIntervalTicks = 5
#Maximum Radar Altimeter range in blocks.
# Default: 128
# Range: 1 ~ 4096
radarAltimeterMaxRange = 128
#Maximum Terrain Scanner range in blocks.
# Default: 128
# Range: 1 ~ 4096
terrainScannerMaxRange = 128
#How long a Terrain Scanner remembers a contact its rotating rays saw, in ticks; 0 keeps only the
#latest scan.
# Default: 20
# Range: 0 ~ 100
terrainScannerMemoryTicks = 20
#Farthest the Avionics Computer looks along the flight path in the terrain heightmap, in blocks,
#when a front Terrain Scanner is on the network; 0 turns the look-ahead off.
# Default: 256
# Range: 0 ~ 1024
terrainLookaheadMaxDistance = 256
#Block light emitted by a modular table with a fully lit lamp; 0 disables it.
# Default: 5
# Range: 0 ~ 15
lampLightLevel = 5
#Longest Avionics Wire span between two consecutive connectors/supports, in blocks.
# Default: 24
# Range: 2 ~ 64
wireMaxSpan = 24
#Most connectors and supports a single Avionics Wire may pass through, ends included.
# Default: 32
# Range: 2 ~ 128
wireMaxPoints = 32
#Blocks of wire made from one Avionics Wire item (costs round up).
# Default: 8
# Range: 1 ~ 64
wireBlocksPerItem = 8
#Whether silencing a panel also mutes the spoken PULL UP of the Aural Warning Module.
#Real aircraft keep calling PULL UP while it holds, so the default is false.
calloutSilenceMutesPullUp = false
#Steepest tilt a Table Holder ball joint may give a panel, in degrees (floored to 5-degree steps).
# Default: 45
# Range: 0 ~ 75
tableTiltMaxDegrees = 45
#Most nodes the flows of one I/O Manager may run, counting the inside of each subflow where it is used.
# Default: 128
# Range: 1 ~ 512
flowMaxNodes = 128
#Most steps the flows of one I/O Manager run in a tick; a run that goes over it stops there.
# Default: 512
# Range: 16 ~ 8192
flowMaxStepsPerTick = 512
```

| Chave | Tipo | Padrão | Valores aceitos (inclusivos) | Efeito |
| --- | --- | --- | --- | --- |
| `maxAvionicsNetworkBlocks` | Inteiro | 4096 | 1–1000000 | Máximo de nós/dispositivos visitados na descoberta de uma rede. |
| `sensorScanIntervalTicks` | Inteiro | 5 | 1–1200 | Ticks entre varreduras dos sensores (20 ticks = 1 segundo a 20 TPS). |
| `radarAltimeterMaxRange` | Inteiro | 128 | 1–4096 | Distância máxima de medição do altímetro, em blocos. |
| `terrainScannerMaxRange` | Inteiro | 128 | 1–4096 | Distância máxima dos dois scanners de terreno, em blocos. |
| `terrainScannerMemoryTicks` | Inteiro | 20 | 0–100 | Quanto tempo um scanner guarda os contatos dos raios rotativos; 0 volta ao padrão fixo sem memória. Ver [terrain-scanner.md](terrain-scanner.md#varredura-rotativa-e-memória). |
| `terrainLookaheadMaxDistance` | Inteiro | 256 | 0–1024 | Até onde o Avionics Computer segue a trajetória pelo mapa de alturas carregado quando há scanner frontal; 0 desliga. |
| `lampLightLevel` | Inteiro | 5 | 0–15 | Luz máxima de bloco do painel totalmente aceso; 0 desativa a luz de bloco. |
| `wireMaxSpan` | Inteiro | 24 | 2–64 | Maior vão entre nós consecutivos do fio, em blocos. |
| `wireMaxPoints` | Inteiro | 32 | 2–128 | Máximo de pontos num fio, incluindo as duas extremidades. |
| `wireBlocksPerItem` | Inteiro | 8 | 1–64 | Comprimento de fio por item, em blocos; custo arredondado para cima. |
| `calloutSilenceMutesPullUp` | Booleano | false | true/false | Com true, silenciar um painel também cala o PULL UP falado do Aural Warning Module; no padrão o PULL UP continua falando. |
| `tableTiltMaxDegrees` | Inteiro | 45 | 0–75 | Inclinação máxima de um painel em Table Holders, em graus; arredondada para baixo em passos de 5°, 0 desliga a junta. Um valor menor nivela os painéis inclinados além dele. |
| `flowMaxNodes` | Inteiro | 128 | 1–512 | Nodes que os fluxos de um I/O Manager podem rodar. |
| `flowMaxStepsPerTick` | Inteiro | 512 | 16–8192 | Passos que os fluxos de um I/O Manager rodam por tick. |

Todas as chaves são inteiros no nível principal, menos `calloutSilenceMutesPullUp`, que é booleana. Não há grupos, listas, identificadores de texto ou enums neste arquivo. O mod não registra arquivo separado de configuração de cliente/comum.

Faixas, frequências, abertura, sensibilidade, indicações, ajustes de callouts (volume, marcas de altura, minimums) e waypoints são salvos nos dispositivos, não neste arquivo. As teclas Wiring View e Ponder são ajustadas nos Controles do Minecraft. Veja os [Tutoriais Ponder](ponder.md) e os guias funcionais.
