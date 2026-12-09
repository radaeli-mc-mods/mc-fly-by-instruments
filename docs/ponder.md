# Ponder tutorials

Install **PonderJS 1.21.1-2.4.0** on your client to enable the optional tutorials. The mod works without PonderJS. The scenes come with Fly by Instruments; no script installation is needed.

Hover a supported item in your inventory and hold the **Ponder** key shown by Create (W by default). Select a scene and use Ponder’s pause, replay and chapter controls. Change Minecraft’s language to switch between English and Brazilian Portuguese. Wiring View instructions show your configured key.

## Tutorials

| Scene | Open from |
| --- | --- |
| Measuring height above terrain | Radar Altimeter |
| Detecting obstacles ahead | Terrain Scanner |
| Separating front, left and right | Advanced Terrain Scanner |
| Bringing readings into the cockpit | Any of the three sensors |
| Installing the avionics network | Avionics Wire, Wire Connector, Wire Support, Create Speedometer, Create Stressometer |
| Inspecting and repairing wires | Avionics Wire, Wire Connector, Wire Support |
| Building your first GPWS protection | Avionics Computer, Modular Table |
| Expanding protection with scanners | Avionics Computer, either Terrain Scanner |
| Building a modular cockpit panel | Modular Table, lamps, buzzer, FMS |
| Operating the aircraft from the panel | Toggle Switch, Pushbutton, Dial Knob |
| Holding tables with a Table Holder | Table Holder, Modular Table |
| Dressing a Copycat Modular Table | Copycat Modular Table, Modular Table |
| Understanding and silencing alerts | Avionics Computer, lamps, buzzer |
| Navigating with waypoints | FMS, FMS Compass |
| Setting the aircraft frame | Attitude Reference Unit |
| Reading the artificial horizon | Attitude Indicator, Attitude Reference Unit, Modular Table |
| Sources, tapes and ATT flags | Attitude Indicator, Attitude Reference Unit, Radar Altimeter |
| Showing readings on Create displays | Radar Altimeter, either Terrain Scanner, Avionics Computer, Attitude Reference Unit, Modular Table |
| Monitoring tanks and batteries | System Probe, Gauge Module |
| Reading levels on the Gauge Module | System Probe, Gauge Module |

For a first cockpit, watch the wire installation scene, then **Building your first GPWS protection**. Add the scanner expansion and panel tutorials as your cockpit grows. For navigation, follow the FMS tutorial through linking the compass and inserting it into an Aeronautics Navigation Table.

For an artificial horizon, follow the three attitude scenes in order: **Setting the aircraft frame** (the Attitude Reference Unit: Nose, Up, level calibration, damping), **Reading the artificial horizon** (installing the Attitude Indicator on a table and reading pitch and bank) and **Sources, tapes and ATT flags** (the Radar Altimeter altitude tape and what each flag means). The scenes wire the unit straight to the table with a single wire between two Wire Connectors: the table is itself an endpoint of the avionics network, so an Avionics Computer is not needed for an artificial horizon.

For fuel and batteries, watch **Monitoring tanks and batteries** (the System Probe, its own wire connector, names, limits and Systems alerts) and then **Reading levels on the Gauge Module**. The wire installation scene also shows Create Speedometers and Stressometers joining the network with a connector. See [aircraft-systems.md](aircraft-systems.md).

To read instruments without redstone or a computer, watch **Showing readings on Create displays** ([display-link.md](display-link.md)). The text on the diorama's signs and Nixie Tubes is written by the scene.

The dioramas illustrate sensor and alert behaviour with controlled demonstrations. They do not pilot a ship; the horizon on the diorama's Attitude Indicator is driven by the scene, not by a real unit. CC:Tweaked and the creative-only Network Bridge are covered by the written guides.

## If the Ponder prompt is missing

Check that PonderJS is installed for Minecraft 1.21.1 / NeoForge, restart the client, and hover one of the listed items. Create’s Controls settings determine the Ponder key.

---

# Tutoriais Ponder

Instale **PonderJS 1.21.1-2.4.0** no cliente para habilitar os tutoriais opcionais. O mod funciona sem PonderJS. As cenas acompanham Fly by Instruments; não é preciso instalar scripts.

Passe o mouse sobre um item compatível no inventário e segure a tecla **Ponder** indicada pelo Create (W por padrão). Escolha uma cena e use os controles de pausa, repetição e capítulos. Mude o idioma do Minecraft para alternar entre inglês e português brasileiro. As instruções de Wiring View exibem a tecla configurada.

## Tutoriais

| Cena | Abrir pelo item |
| --- | --- |
| Medindo a altura sobre o terreno | Radar Altimeter |
| Detectando obstáculos à frente | Terrain Scanner |
| Separando frente, esquerda e direita | Advanced Terrain Scanner |
| Levando leituras até o cockpit | Qualquer um dos três sensores |
| Instalando a rede de aviônicos | Avionics Wire, Wire Connector, Wire Support, Speedometer e Stressometer do Create |
| Inspecionando e corrigindo fios | Avionics Wire, Wire Connector, Wire Support |
| Montando sua primeira proteção GPWS | Avionics Computer, Modular Table |
| Ampliando a proteção com scanners | Avionics Computer, qualquer Terrain Scanner |
| Construindo um painel modular | Modular Table, lâmpadas, buzzer, FMS |
| Operando a aeronave pelo painel | Chave, Botão, Dial Knob |
| Segurando mesas com o Suporte de Mesa | Table Holder, Modular Table |
| Vestindo uma Mesa Modular Copycat | Copycat Modular Table, Modular Table |
| Entendendo e silenciando alertas | Avionics Computer, lâmpadas, buzzer |
| Navegando com waypoints | FMS, FMS Compass |
| Definindo o referencial da aeronave | Unidade de Referência de Atitude |
| Lendo o horizonte artificial | Indicador de Atitude, Unidade de Referência de Atitude, Modular Table |
| Fontes, fitas e bandeiras ATT | Indicador de Atitude, Unidade de Referência de Atitude, Radar Altimeter |
| Mostrando leituras em telas do Create | Radar Altimeter, qualquer Terrain Scanner, Avionics Computer, Unidade de Referência de Atitude, Modular Table |
| Monitorando tanques e baterias | System Probe, Gauge Module |
| Lendo níveis no Gauge Module | System Probe, Gauge Module |

Para a primeira cabine, assista à instalação dos fios e depois a **Montando sua primeira proteção GPWS**. Acrescente os tutoriais de scanners e painel conforme a cabine crescer. Para navegação, siga o tutorial do FMS até vincular a bússola e inseri-la numa Navigation Table do Aeronautics.

Para um horizonte artificial, siga as três cenas de atitude em ordem: **Definindo o referencial da aeronave** (a Unidade de Referência de Atitude: Nariz, Acima, calibração de nível, amortecimento), **Lendo o horizonte artificial** (instalar o Indicador de Atitude numa mesa e ler pitch e bank) e **Fontes, fitas e bandeiras ATT** (a fita de altitude do Radar Altimeter e o que cada bandeira significa). As cenas ligam a unidade direto à mesa, com um único fio entre dois Wire Connectors: a mesa já é um ponto da rede de aviônicos, então um horizonte artificial não precisa de Avionics Computer.

Para combustível e baterias, assista a **Monitorando tanques e baterias** (o System Probe, que é o próprio conector, nomes, limites e alertas Systems) e depois a **Lendo níveis no Gauge Module**. A cena de instalação dos fios também mostra Speedometers e Stressometers do Create entrando na rede com um conector. Veja [aircraft-systems.md](aircraft-systems.md).

Para ler os instrumentos sem redstone nem computador, assista a **Mostrando leituras em telas do Create** ([display-link.md](display-link.md)). O texto das placas e dos Nixie Tubes do diorama é escrito pela cena.

Os dioramas ilustram sensores e alertas com demonstrações controladas. Eles não pilotam uma aeronave; o horizonte do Indicador de Atitude no diorama é conduzido pela cena, não por uma unidade real. CC:Tweaked e a Network Bridge exclusiva do criativo são explicados nos guias escritos.

## Se a indicação de Ponder não aparecer

Confira se o PonderJS está instalado para Minecraft 1.21.1 / NeoForge, reinicie o cliente e passe o mouse sobre um dos itens da lista. A configuração dos Controles do Create determina a tecla de Ponder.
