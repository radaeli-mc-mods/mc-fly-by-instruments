# Ideias de Updates e Roadmap — Aeronautics: Fly by Instruments

> Documento de brainstorming estratégico com possibilidades de evolução para o mod a partir da base `v0.4.3` (rede física `Avionics Wire`, `Avionics Computer` com GPWS, sensores `Radar Altimeter`, `Terrain Scanner`, `Advanced Terrain Scanner`, `ARU`, `Velocity Sensor`, `FMS` + `FMS Compass`, `Modular Table` 3×3 e integração `CC: Tweaked`).

A identidade central do mod permanece: **instrumentos físicos, táteis e imersivos que auxiliam o piloto**, sem magia de piloto automático pronto fora da engenharia do jogador. O autopilot planejado para a v0.7 segue essa regra: ele só aciona os controles que o jogador construiu e mapeou ([plano](autopilot-plan.md)).

---

## 1. Novos Módulos de Cockpit (Expandindo a Modular Table)

Hoje a `Modular Table` tem foco em *saída visual/sonora* (Lamps, Buzzer, Attitude Indicator) e o FMS. Expandir para controle e instrumentação primária transforma a mesa em um cockpit completo:

* **Módulos de Input / Controle (Switches, Pushbuttons e Knobs — `1×1`)**
  * **Toggle Switch / Guarded Switch**: liga/desliga circuitos via Redstone Link, inibe funções do GPWS (ex.: *Terrain Inhibit* para pouso) ou corta sensores específicos da rede sem abrir GUI.
  * **Pushbutton / Master Caution dedicado**: silencia alarmes, dispara `GPWS Self-Test` ou avança o próximo waypoint do FMS com um clique no painel.
  * **Dial Knob / Selector**: ajusta valor de Redstone (0–15) ou seleciona modos (ex.: sensibilidade do GPWS ou frequência de rádio).
* **Attitude Indicator `3×3` + Modo Dia/Noite Manual**
  * **Variante `3×3` (`14×14`)**: versão ampliada do horizonte artificial para cockpits principais e aeronaves maiores, com leitura mais confortável das fitas de altitude/velocidade e escalas de pitch/bank.
  * **Controle Dia/Noite manual (`Auto / Day / Night`)**: opção na tela do módulo (e/ou via input/Lua) para fixar a paleta diurna ou noturna do display em vez de depender apenas do horário do mundo.
* **Navigation Display / HSI (`2×2` ou `2×3`)**
  * O par natural do `Attitude Indicator`. Mostra a bússola giratória (heading do `ARU`), seta de rumo para o waypoint do `FMS`, linha de desvio lateral (CDI), distância e ETA (usando o `Velocity Sensor`).
  * **Modo TAWS / Terrain Radar**: se houver um `Advanced Terrain Scanner` na rede, o display desenha o cone de obstáculos em mapa de calor (verde/âmbar/vermelho) direto no cockpit.
* **Altímetro Barométrico + Variômetro / VSI (`1×1` ou `2×1`)**
  * O `Radar Altimeter` mede AGL até 128 blocos — ótimo para pouso, mas em voo de cruzeiro alto (acima das nuvens) o piloto perde referência. Um sensor barométrico (altitude Y / MSL) + indicador de taxa de subida/descida (`VSI`) fecha o conjunto clássico de instrumentos primários.
* **Painel EICAS / Monitor de Sistemas (`2×1` ou `2×2`)**
  * Barras compactas de status da aeronave (RPM/Stress dos motores, combustível, carga elétrica) que mudam de cor e disparam alerta no `Avionics Computer`.

---

## 2. Navegação Avançada, Pouso por Instrumentos (IFR) e Solo

Expande o mod para fora da aeronave, incentivando infraestrutura de aviação (aeroportos, porta-aviões, torres):

* **Sistema ILS (Pouso por Instrumentos)**
  * Blocos de solo colocados na pista: **Localizer** (alinhamento lateral) e **Glideslope** (ângulo de descida), configurados com uma frequência/canal.
  * Ao sintonizar a frequência no cockpit, o `Attitude Indicator` (ou o `HSI`) exibe as barras de guia vertical e horizontal, permitindo pousar no nevoeiro, à noite ou em bases nas nuvens sem visibilidade da pista.
* **FMS v2: Planos de Voo e Cartão de Dados**
  * Suporte a **rotas com múltiplos waypoints** (A → B → C) com avanço automático ao cruzar o raio do ponto, altitude recomendada e cálculo de ETA.
  * **Flight Plan Cartridge / Data Card** (item físico): salva e copia rotas entre aeronaves — útil para frotas, rotas comerciais e multiplayer.
* **Callouts de Voz / Sintetizador GPWS**
  * Um módulo de áudio (ou upgrade do Buzzer) com alertas estilizados em tom de rádio/aviônica: *"50, 40, 30, 20, 10"*, *"PULL UP"*, *"TERRAIN"*, *"BANK ANGLE"*, *"MINIMUMS"*.
* **Caixa-Preta (Flight Data Recorder)**
  * Bloco blindado (resistente a explosões e quedas) conectado à rede aviônica que grava os últimos minutos de voo (altitude, pitch, roll, velocidade, alertas disparados).
  * Permite revisar o histórico do voo na tela ou exportar os dados para o `CC: Tweaked`.

---

## 3. Monitoramento de Sistemas (Ponte Create ↔ Avionics Network)

Expandir a rede aviônica do *ambiente externo* para a **saúde interna da aeronave** torna o painel útil durante todo o voo:

* **Mechanical / Engine Sensor (Create)**: mede RPM, carga de Stress (%) e detecta sobre-estresse em eixos/motores conectados.
* **Fluid & Energy Probe (NeoForge Capabilities)**: acoplado a qualquer tanque ou bateria, lê nível de combustível/vapor/energia via `IFluidHandler` / `IEnergyStorage`.
  * Usando as capabilities padrão do NeoForge, funciona automaticamente com **Create**, **Create: Diesel Generators**, **Create: Crafts & Additions**, **Create: New Age**, **TFMG**, etc.
* **Alertas de Sistema no Avionics Computer**: permite configurar lâmpadas na `Modular Table` para *"LOW FUEL"*, *"OVERSTRESS"*, *"ENGINE FAIL"* ou *"LOW POWER"*, integrados ao fluxo de *Master Caution* e silenciamento existente.

---

## 4. Multiplayer, Esquadrilhas e Controle de Tráfego Aéreo (ATC)

* **Transponder + TCAS (Anti-Colisão Aérea)**
  * O **Transponder** na rede transmite posição, altitude e *callsign* da aeronave.
  * O `Avionics Computer` (ou `HSI`) detecta outras aeronaves com transponder próximo e gera alertas de tráfego (*"TRAFFIC"*), além de mostrar a posição relativa no display.
* **Telemetria Solo-Ar (ATC Receiver)**
  * Receptor de solo para torres de controle que recebe dados dos transponders no alcance — permitindo construir radares de aeroporto com `Create Display Boards` ou monitores do `CC: Tweaked`.

---

## 5. Integrações Estratégicas com Outros Mods Populares

| Mod / Ecossistema | Ideia de Integração | Por que vale a pena |
| :--- | :--- | :--- |
| **Create (nativo)** | **Display Link Source** no `Avionics Computer`, `ARU`, `FMS` e sensores. | Permite jogar altitude, proa, waypoint, ETA e alertas direto em *Display Boards* e *Nixie Tubes* sem precisar de `CC: Tweaked`. |
| **CC: Tweaked** | Finalizar o modo **Lua** nas `Lamp Modules` (já marcado como *coming soon* no `en_us.json`), adicionar **eventos** (`gpws_alert`, `panel_button`, `fms_waypoint_reached`) e controle dos novos switches/displays. | Fecha o ciclo entre cockpit físico e automação/autopilot em Lua. |
| **Xaero's Minimap / JourneyMap** | Botão *"Importar Waypoints"* direto na tela do **FMS** (lado client). | Enorme ganho de qualidade de vida — evita redigitar coordenadas manualmente. |
| **Simple Voice Chat** | **Módulo de Rádio (COM1/COM2)** na `Modular Table` que cria/sintoniza grupos de voz por frequência (ex.: `118.5 MHz`) com efeito de rádio e alcance configurável. | Imersão em servidores SMP (piloto ↔ copiloto ↔ torre de controle). |
| **Addons de Combustível/Energia** (*Diesel Generators, New Age, C&A*) | Leitura via `IFluidHandler` / `IEnergyStorage` no novo sensor de sistemas. | Compatibilidade automática com o ecossistema industrial do Create. |

---

## 6. Identidade Visual, UX e Customização do Cockpit

Conjunto de melhorias visuais e ergonômicas (fora da `v0.5.0-beta.1`, planejadas para fases seguintes):

* **Retrabalho de Interface & Tema Custom do Mod**: criar um tema próprio (sobre `HudPanel` / `r-ui-lib`) com a identidade visual do mod (latão, ferro industrial, madeira escura e acentos de aviônica), substituindo o visual genérico em todas as telas de configuração.
* **Retrabalho de Render dos Displays (`Attitude Indicator` e `FMS`)**: refinar a renderização das telas em mundo dos módulos `Attitude Indicator` e `FMS` para alinhar ainda mais com os designs e materiais do mod (molduras, tipografia/traços, contraste e integração com a carcaça).
* **Novas Variantes Visuais da Mesa e dos Módulos**: variações estéticas de acabamento/material para a `Modular Table` e seus módulos de painel (ex.: variantes em andesito, ferro industrial e cobre, além do latão padrão) para combinar com diferentes estilos de aeronaves.
* **Copycat Modular Table**: versão estilo *Create Copycat* da mesa modular — permite aplicar qualquer bloco do jogador para copiar textura/material no tampo e laterais, mantendo intactos a grade 3×3, junção contínua de painéis (`TablePanel`) e acoplamento na rede de aviônicos.

---

## 7. Roadmap Sugerido por Updates Temáticos

1. **v0.5 — "Interactive Cockpit & Systems"**: Switches/Pushbuttons/Dials na `Modular Table` + Lamp Redstone Link (`beta.1`, concluída), modo Lua completo na mesa (`beta.2`), `Display Link` do Create (`beta.3`), sensores de Mecânica/Fluido/Energia (`beta.4`), tema custom de UI + retrabalho visual de telas/displays + Attitude `3×3` e Dia/Noite manual (`beta.5`), e variantes visuais + `Copycat Modular Table` (`beta.6`, opcionalmente expansível para `v0.6`).
2. **v0.6 — "Cockpit Instruments & Callouts"** ([plano](v0.6-implementation-plan.md)): callouts de voz (`beta.1`), altímetro + `VSI` com altitude MSL do `ARU` (`beta.2`), `Turn Coordinator` (`beta.3`), `Navigation Display / HSI` (`beta.4`), modo Terrain (TAWS) no ND (`beta.5`) e `EICAS` modular montado por tiles (`beta.6`).
3. **v0.7 — "Autoflight"** ([plano](autopilot-plan.md)): autopilot modular por mapeamento de controles. O jogador constrói os controles manuais e informa o que cada canal de redstone faz; o autopilot opera esses inputs reais. `Autoflight Computer` + `Control Servo` com teach-in e checagem de controles (`beta.1`), malha de estabilidade, presets e desconexão (`beta.2`), modos `HDG`/`ALT`/`VS`/`SPD` com Flight Director (`beta.3`), `NAV` no curso do FMS e `HOVER` (`beta.4`), mixer para multimotores e módulos MCP (`beta.5`).
4. **v0.8 — "IFR & Navigation"**: planos de voo multi-waypoint no `FMS` (+ importação Xaero/JourneyMap) e sistema de pouso **ILS** com beacons de pista, também acoplados ao autopilot (`LNAV` e `APP`).
5. **v0.9 — "Airspace & Safety"**: `Transponder` + `TCAS`, receptor de Torre de Controle (ATC), **Caixa-Preta** e opcionalmente rádio com `Simple Voice Chat`.
