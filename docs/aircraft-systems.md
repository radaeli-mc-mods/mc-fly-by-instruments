# Sistemas da aeronave: System Probe, Speedometer/Stressometer e Gauge Module

Desde a `v0.5.0-beta.4` a rede aviônica monitora a **saúde interna da aeronave**,
separada do GPWS: carga cinética do Create, fluidos e energia de qualquer mod que
exponha as Capabilities padrão do NeoForge. O [Avionics Computer](avionics-computer.md)
gera alertas **Systems**, as lâmpadas e o buzzer da [mesa](modular-table.md) os
indicam e o **Gauge Module** mostra uma leitura como barra iluminada.

## Fontes na rede

| Fonte | Tipo na rede | Canais | Como ligar |
| --- | --- | --- | --- |
| Create Speedometer | `create_speedometer` | `kinetic.rpm` | Wire Connector numa face do medidor |
| Create Stressometer | `create_stressometer` | `kinetic.stress_used`, `kinetic.stress_capacity`, `kinetic.stress_ratio`, `kinetic.overstressed` | Wire Connector numa face do medidor |
| System Probe | `system_probe` | `system.fluid_ratio`, `system.fluid_amount`, `system.fluid_capacity`, `system.energy_ratio`, `system.energy_stored`, `system.energy_capacity`, `system.probe_severity` | O próprio probe é o conector: o Avionics Wire termina na tampa dele |

Os medidores do Create não mudam: o `AvionicsEndpoints` os adapta (`KineticGaugeEndpoint`),
como já fazia com o Velocity Sensor do Simulated. O Speedometer normaliza a rotação
contra 256 RPM (qualquer sentido). Uma fonte em outra aeronave (outro sublevel)
conta como ausente: uma nave nunca alerta pelos tanques de outra.

## System Probe

Sensor compacto montado em **qualquer face** de um tanque ou bateria. Ele lê o bloco
atrás da face de montagem por `Capabilities.FluidHandler.BLOCK` e
`Capabilities.EnergyStorage.BLOCK`, somando todos os tanques do handler. Funciona
sem código específico com Fluid Tanks do Create e com tanques e acumuladores de
addons (Diesel Generators, Crafts & Additions, New Age, TFMG etc.). Um tanque
construído ou quebrado atrás do probe é lido na hora; fora isso a leitura segue o
intervalo de varredura dos sensores (`sensorScanIntervalTicks`).

O probe é também o seu **próprio Wire Connector**: com o Avionics Wire na mão,
clique nele para começar ou terminar um fio, que encaixa no núcleo cinza da tampa
(até 4 fios, como um conector). Não é preciso, nem possível, montar um Wire
Connector nele. Como um conector, ele precisa de um bloco atrás e cai se esse
bloco for removido; quebrar o probe corta os fios e devolve o cabo.

Clique direito abre a configuração (aplica na hora):

- **Nome** do alerta, editável: padrão `Fuel` para fluido e `Battery` para energia
  (FE). Até 24 caracteres; **Default** volta ao padrão do tipo lido. Probes com o
  mesmo nome compartilham um alerta, e o Gauge Module soma o conteúdo deles. Dê
  nomes diferentes (`Fuel L`, `Fuel R`, `Steam`, `Aux`) para alertas separados.
- **Modo:** `Auto` (fluido se houver, senão energia), `Fluid` ou `Energy`.
- **Limites:** `Caution` (padrão 20%) e `Warning` (padrão 5%), em passos de 5%.
  O modo **invertido** alerta quando o tanque está *cheio* (resíduo, carga), e aí
  exige caution < warning.
- **Redstone:** o probe emite redstone pelas faces, com força proporcional ao
  nível (1 a 15; 0 vazio ou sem leitura), como um comparador num tanque.

Estados da leitura: `ok`, `no_target` (o bloco atrás não tem tanque ou bateria do
tipo pedido) e `unavailable` (chunk não carregado ou ainda não amostrado).

## Alertas Systems no Avionics Computer

A tela do computador ganhou a seção **Systems**, separada do GPWS, com três grupos
que podem ser inibidos de forma independente:

| Grupo | Fonte | Caution | Warning |
| --- | --- | --- | --- |
| `overstress` | Stressometers | carga ≥ 90% | sobrecarga |
| `low_fluid` | System Probes de fluido | limite caution do probe | limite warning do probe |
| `low_energy` | System Probes de energia | limite caution do probe | limite warning do probe |
| `low_items` | System Probes de inventário (modo Items) | limite caution do probe | limite warning do probe |

Cada **nome** de probe vira um alerta próprio (`probe:<nome>`), agrupado em
`low_fluid`, `low_energy` ou `low_items`; o grupo assume a pior severidade dos seus probes.
Um grupo sem fonte na rede fica `unavailable`; inibido, fica `inhibited` e não
dispara nada.

## Lâmpadas e buzzer

Indicações novas das lâmpadas (tela do módulo; as quatro primeiras também no
ciclo da Wrench):

| Indicação | Acende quando | Cor |
| --- | --- | --- |
| Systems warning (`system_warning`) | Algum alerta Systems em warning | Vermelho |
| Systems caution (`system_caution`) | Algum alerta Systems em caution ou acima | Âmbar |
| Grupo (`system:overstress`, `system:low_fluid`, `system:low_energy`, `system:low_items`) | O grupo ativo | Âmbar; vermelho em warning |
| Probe (`probe:<nome>`) | O alerta daquele nome ativo | Âmbar; vermelho em warning |
| GPWS e Systems (`all_warning`, `all_caution`) | Qualquer alerta GPWS ou Systems | Vermelho / Âmbar |

A lista de probes mostra os nomes presentes na rede da mesa. O **buzzer** responde
a GPWS, Systems ou ambos, em caution ou só warning (`caution`, `warning`,
`system_caution`, `system_warning`, `all_caution`, `all_warning`).

## Gauge Module (2×1)

Módulo de mesa `gauge` com barra iluminada horizontal. Ocupa 2×1 ou, girado, 1×2,
em qualquer célula onde caiba, e funciona em mesas de chão, parede e teto (as seis
faces, quatro rotações).

- **Fonte:** `Auto` (a primeira fonte da rede: probes por nome, depois
  Stressometers, depois Speedometers) ou uma escolha fixa na tela (clique direito no módulo): um nome de
  probe (soma todos os probes com esse nome), um Stressometer ou um Speedometer
  pela posição. A escolha é salva no módulo.
- **Cor:** latão normal, âmbar em caution, vermelho em warning, pelos limites da
  própria fonte. Sem dados, a barra some e aparecem traços.
- O rótulo sob a mira mostra a leitura e a fonte. Wrench remove como os outros
  módulos.

O visual é mínimo e será redesenhado no futuro; fonte editável em
[Blockbench: gauge 2×1](../blockbench/gauge-module-2x1/README.md).

## Create Display Link

Duas fontes novas (ver [display-link.md](display-link.md)): **System Probe**
(`Fuel: 42%`, compacto `42`) e **Systems Status** no Avionics Computer (estado e
alertas Systems ativos).

## CC:Tweaked

### `system_probe`

| Método | Retorno |
| --- | --- |
| `getReading()` | `{label, status, kind, unit, gameTime, amount?, capacity?, ratio?, percent?, severity, redstone}` |
| `getConfiguration()` | `{label, mode, caution, warning, inverted}` |
| `setLabel(name)` | Muda o nome; `""` volta ao padrão |
| `setMode("auto"\|"fluid"\|"energy")` | |
| `setThresholds(caution, warning)` | Erro se a ordem não bate com o modo invertido |
| `setInverted(bool)` | |

Eventos: `system_probe_reading` e `system_probe_configuration`, com o nome do
anexo e o mesmo snapshot dos getters.

### `avionics_computer`

| Método | Retorno |
| --- | --- |
| `getSystems()` | `{state, groups = {overstress = {state, severity}, ...}, alerts = {{id, label, group, severity}, ...}, sources = {...}}` |
| `setSystemInhibited(grupo \| "all", bool)` | `true` se mudou |
| `getSystemInhibited()` | `{overstress, low_fluid, low_energy, low_items}` |

`state` é `none` (nenhuma fonte), `normal`, `caution` ou `warning`. O evento
`system_alert_changed` traz `(anexo, id, severidadeAnterior, severidadeAtual)` a
cada transição de um alerta (`overstress` ou `probe:<nome>`).

```lua
local fmc = peripheral.find("avionics_computer")
while true do
    local _, _, id, before, now = os.pullEvent("system_alert_changed")
    print(id, before, "->", now)
end
```

## Ponder

Com PonderJS, as cenas **Monitorando tanques e baterias** e **Lendo níveis no Gauge Module** abrem
pelo System Probe e pelo Gauge Module. Alertas e a barra do gauge são escritos pela própria cena
(o nível do Ponder não roda rede). A cena de instalação dos fios mostra Speedometer e Stressometer
ligados por conector. Veja [ponder.md](ponder.md).

## Código e validação

- Lógica pura: `systems/SystemProbeConfig`, `SystemProbeReading`, `SystemAlerts`,
  `GaugeModuleLogic`, `KineticGaugeEndpoint`.
- Testes unitários: `SystemProbeLogicTest`, `SystemAlertsEngineTest`,
  `KineticGaugeEndpointTest`, `GaugeModuleLogicTest`, `GaugeModuleTest`,
  `SystemProbeAssetsTest`, `LampIndicationTest`.
- Game tests (`-PtableGameTests`): gauge colocado, aberto e removido em todas as
  faces, rotações e células; escolha de fonte persistida; System Probe lendo um
  Fluid Tank do Create por todas as faces e nada em pedra.
