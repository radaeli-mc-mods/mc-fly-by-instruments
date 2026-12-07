# Create Display Link: leituras dos instrumentos

A partir da `v0.5.0-beta.3`, o **Display Link** do Create lê os instrumentos do mod
e escreve em **placas**, **Display Boards**, **Nixie Tubes** e nos demais destinos
do Create. Não usa redstone, fios nem CC:Tweaked.

## Montagem

1. Com o Display Link na mão, clique no **destino** (placa, Display Board, Nixie Tube).
2. Coloque o link **encostado no instrumento**.
3. Abra o link para escolher a primeira linha do destino e as opções da fonte.

Numa Modular Table, o clique com o Display Link na mão coloca o link, sem acionar o
módulo que está embaixo. Valem as regras do Create para alcance, Display Boards
(precisam de rotação) e Nixie Tubes. Em uma aeronave, mantenha o instrumento e o
destino na mesma aeronave.

O texto é atualizado a cada 10 ticks.

## Fontes

| Bloco | Fonte no link | Opções |
| --- | --- | --- |
| Radar Altimeter | Height Above Terrain | Format, rótulo |
| Terrain Scanner (básico e avançado) | Obstacle Distance | Format, rótulo |
| Attitude Reference Unit | Aircraft Attitude | Reading, Format |
| Avionics Computer | GPWS Status | Format |
| Modular Table (com FMS) | FMS Navigation | Content, Format |
| Avionics Computer | Systems Status | Format |
| System Probe | System Probe | Format |

**Format** tem duas opções: texto completo ou **compacto** (somente o valor), pensado
para Nixie Tubes. Cada bloco de Nixie Tube mostra dois caracteres.

### Radar Altimeter

| Situação | Completo | Compacto |
| --- | --- | --- |
| Leitura válida | `AGL: 48 m` | `48` |
| Sem solo no alcance | `AGL: ---` | `---` |
| Sensor parado, com falha ou leitura velha | `AGL: INOP` | `INOP` |

### Terrain Scanner

| Situação (básico) | Completo | Compacto |
| --- | --- | --- |
| Obstáculo | `OBS: 34 m` | `34` |
| Varredura completa sem contato | `OBS: CLEAR` | `CLR` |
| Sem leitura, ou cobertura parcial sem contato | `OBS: ---` | `---` |
| Sensor parado, com falha ou leitura velha | `OBS: INOP` | `INOP` |

O scanner avançado escreve um valor por setor (esquerda, frente, direita):
`L: -- F: 22m R: 45m`, ou `L-- F22 R45` quando o destino é estreito (placas), e
`-- 22 45` no modo compacto. `--` é setor sem contato; `??` é setor **não
verificado** (cobertura parcial, ou laterais com abertura de 50° ou menos). Um
setor não verificado nunca aparece como livre.

### Attitude Reference Unit

**Reading** escolhe proa, pitch e roll, ou tudo:

| Leitura | Completo | Compacto |
| --- | --- | --- |
| Proa | `HDG 045°` | `045` |
| Pitch e roll | `P +04° R -12°` | `+04 -12` |
| Tudo | as duas linhas (juntas num destino de uma linha) | `045 +04 -12` |

- **Degradada** (nariz quase vertical): proa e roll, que a unidade mantém no último
  valor, aparecem como `---`.
- **No solo**: voo nivelado.
- **Sem dados**: `---`.
- **Unidade parada ou leitura velha**: `ATT INOP` (ou `HDG INOP` ao ler só a proa).

### Avionics Computer

A primeira linha é o alerta mais urgente: `GPWS: NORMAL`, `CAUTION: TERRAIN`,
`WARNING: PULL UP`, `GPWS: INOP` ou `GPWS: TEST`. No modo compacto:
`OK`, `CAUT`, `WARN`, `INOP`, `TEST`.

Em destinos com várias linhas, o link ocupa até **4 linhas**: os outros alertas
ativos e depois a saúde dos sensores (`SENSORS: 2 OK`, ou `SENSORS: 1/2 FAULT`
seguido de cada sensor com falha, como `ALTIMETER: STALE`). O que não couber é
contado em `+N MORE`. Durante o self-test os alertas forçados não são listados.
Um computador sem atualização recente aparece como INOP.

### Modular Table com FMS

| Content | Completo | Compacto |
| --- | --- | --- |
| Destino + rota | `DST: Airfield` / `312 m · 045°` | `312 045` |
| Distância | `312 m` (`1.5 km` a partir de 1000 blocos) | `312` |
| Rumo | `045°`, ou `045° R` no modo relativo ao nariz | `045`, ou `+045` / `-045` |

Sem waypoint selecionado aparece `NO DEST`; sem FMS no painel, `NO FMS` (`---` no
compacto). Um waypoint em outra dimensão mostra `---`. O link considera os FMS de
todo o painel: prefere um com destino e, entre eles, o da mesa onde está encostado.

### System Probe

Completo: `Fuel: 42%` (o nome configurado no probe); compacto: `42`. Sem tanque ou
bateria atrás, `Fuel: ---`; probe sem atualização recente, `Fuel: INOP`.

### Systems Status (Avionics Computer)

A primeira linha é o alerta Systems mais urgente (`WARNING: Fuel`,
`CAUTION: OVERSTRESS`), as seguintes os demais, com `+N MORE` no que não couber.
Sem alerta: `SYSTEMS: NORMAL`. Detalhes dos alertas em
[aircraft-systems.md](aircraft-systems.md).

## Estados e idioma

`---` significa que não há leitura; `INOP`, que o instrumento deixou de responder.
Todas as linhas do bloco são reescritas a cada atualização, então um valor antigo
não permanece quando a situação muda. Os textos existem em `en_us` e `pt_br`; os
exemplos desta página são os em inglês.

## Ponder

Com PonderJS, a cena **Showing readings on Create displays** abre pelo Radar
Altimeter, pelos dois scanners, pelo Avionics Computer, pela Attitude Reference Unit
e pela Modular Table. O texto das telas do diorama é escrito
pela própria cena, não por um Display Link em funcionamento. Veja [ponder.md](ponder.md).

## Código e validação

- Fontes em `integration/display/`, registradas por `ModDisplaySources` e vinculadas
  por block entity (`DisplaySource.BY_BLOCK_ENTITY`).
- Testes unitários de formatação por fonte em `src/test/.../integration/display/`.
- Game tests com Display Links reais em servidor (`DisplayLinkGameTests`, com
  `runGameTestServer -PtableGameTests`): placas, Nixie Tube, Display Board motorizado
  e FMS num painel unido. Os blocos ficam no mundo de teste, **não num sublevel**.
- Pendente de validação em jogo: a tela de configuração do link e o comportamento
  numa aeronave montada (sublevel do Sable) em voo.
