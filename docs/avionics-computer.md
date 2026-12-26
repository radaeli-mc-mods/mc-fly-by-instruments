# Avionics Computer

O Avionics Computer (antigo GPWS Computer, renomeado em 2026-10-28) é o ponto
central de uma aeronave: lê todos os sensores da rede de aviônicos, atribui
um papel a cada um, roda a função GPWS sobre as leituras que eles já produziram
e é o gateway CC:Tweaked da rede inteira. Não dispara raycasts próprios, não
carrega chunks e avalia na mesma cadência configurável dos sensores. Leituras
com mais de dois intervalos de amostragem são consideradas obsoletas.

A disponibilidade do sensor é independente da leitura: cada bloco informa se
continua operante mesmo sem conseguir medir. O altímetro mantém a última
leitura válida. Se ela estava nos 10% finais do alcance e os retornos somem,
o GPWS considera **sem terreno abaixo** enquanto o sensor continuar respondendo.
Não usa o Y absoluto, nem transforma a leitura antiga em altitude atual. Quando
o terreno reaparece, o cálculo de tendência recomeça para evitar uma falsa queda.
Sem histórico próximo do limite, a função informa **SEM DADOS**; isso, por si
só, não dispara GPWS INOP. Falha de aquisição, falta do sensor, perda da
confirmação de funcionamento ou rede incompleta continuam indicando INOP.

Princípio: **configura uma vez, depois só funciona**. Como num GPWS real, não há
armar, perfis nem limites editáveis: o computador fica ativo enquanto estiver no
mundo, os envelopes são fixos e o jogador só escolhe a sensibilidade e inibe
funções. A única chave a mais é o **voo baixo**, para quem voa rente ao terreno
de propósito. O raciocínio e o histórico das decisões estão no
[plano](avionics-computer-plan.md).

## Uso no jogo

Conecte o computador e os sensores ao mesmo cabo. O gabinete (v2.1, ferro
industrial com latão) tem na frente uma tela no estilo do CC:Tweaked e o botão de
teste:

- **Tela do bloco:** cursor piscando em operação normal; `!` âmbar piscando em
  atenção; `!` vermelho piscando em alerta ou autoteste; `x` âmbar fixo em GPWS
  INOP. Um computador recém-colocado mostra INOP até a primeira avaliação.
- **Botão de teste:** clicar nele roda o autoteste (3 s com todas as funções em
  `WARNING`). Clicar no resto do bloco abre a tela.
- O cabo conecta em qualquer face. A fonte editável fica em
  [Blockbench](../blockbench/avionics-computer/README.md).

A tela segue a linguagem visual das telas do mod (guia, seção 12) e se atualiza a
cada meio segundo:

- **Cabeçalho:** sensibilidade atual e o estado que importa agora: `NORMAL`,
  `ATENÇÃO · <função>`, `ALERTA · <função>`, `GPWS INOP` (com o motivo de rede,
  quando é o caso) ou `AUTOTESTE`.
- **Sensores:** cada sensor com o papel atribuído e a leitura ao vivo, ou o
  problema ("sem leitura recente", "outra aeronave",
  "varredura parcial", "lado não definido").
- **Funções:** cada função `ativa`, em atenção/alerta, `SEM DADOS: <motivo>`, `INOP: <motivo>` ou
  `inibida`. Clicar numa função alterna a inibição (GPWS INOP não pode ser
  inibido).
- **Voo baixo:** primeira linha das funções; clicar liga ou desliga o
  [modo voo baixo](#modo-voo-baixo). Enquanto está ligado, as funções que ele
  segura aparecem como `voo baixo` e não são clicáveis.
- **Rodapé:** `Sensibilidade` cicla baixa → normal → alta; `Testar` roda o autoteste.

### Papéis dos sensores

Atribuídos a cada avaliação:

| Sensor | Papel |
|---|---|
| Radar Altimeter com a menor altura válida | Altímetro principal |
| Outros Radar Altimeters | Altímetro secundário |
| Terrain Scanner | O lado escolhido na tela do próprio scanner: frontal, traseiro, lateral E ou lateral D |
| Terrain Scanner sem lado escolhido | `Scanner` com o aviso "lado não definido" |

**O lado é sempre manual.** Nada é deduzido da direção dos blocos. Ao colocar um
Terrain Scanner, abra a tela dele e escolha para qual lado da aeronave ele olha
(**Olha para**: frente, traseira, lado esquerdo, lado direito). O lado fica salvo
no scanner e o computador só o lê.

**Nariz da aeronave.** O computador tira o nariz dos scanners com lado escolhido:
o nariz fica para onde olha um scanner frontal, oposto a um traseiro, e a 90° de
um lateral. Havendo vários, vale o frontal, depois traseiro, esquerdo e direito,
cada grupo por posição. Esse nariz orienta o cone do `PULL UP` e o `BANK ANGLE`.
Sem nenhum scanner com lado, nenhum contato conta como "à frente" para o `PULL UP`
(ele usa só o tempo até o solo) e o `BANK ANGLE` usa a frente do computador como
eixo, o único caso em que a direção de um bloco ainda entra.

Uma varredura frontal completa vale dentro da abertura escolhida, inclusive
30° ou 35°. Abertura menor reduz o campo observado, sem indicar falha ou INOP.
O `PULL UP` também pode usar o tempo até o solo pelo altímetro quando um scanner
instalado não fornece cobertura frontal completa.

### Terreno e trajetória

`TERRAIN` e o ramo de obstáculos do `PULL UP` avaliam os contatos em relação à
trajetória projetada pela velocidade mundial no ponto do scanner. Em voo
nivelado, retornos do chão abaixo dessa trajetória não disparam esses alertas.
Uma margem de um bloco abaixo da face do sensor continua protegida. Durante a
descida, contatos que alcançam a trajetória voltam a contar; paredes e terreno
elevado à frente continuam podendo alertar. Sem movimento horizontal, a
comparação usa a altura do sensor; em descida vertical, mantém os contatos de
solo como possíveis ameaças.

### Look-ahead de terreno

Os raios do scanner veem só 128 blocos à frente e ainda podem deixar passar algo
fino entre eles. Com um scanner **frontal** válido na rede, o computador também
caminha pelo mapa de alturas (`MOTION_BLOCKING`) dos chunks carregados ao longo da
trajetória projetada, a partir da face desse scanner: até 24 s no ritmo atual,
limitado a `terrainLookaheadMaxDistance` (padrão 256 blocos), um bloco por passo,
num corredor de meia largura `2 + 0,1 × distância` blocos. A primeira coluna que
chega à trajetória (com a mesma margem de um bloco de *Terreno e trajetória*) vira
um contato à frente, que ameaça a trajetória e se aproxima na velocidade da
aeronave; daí em diante valem os mesmos limites de tempo de `TERRAIN` e `PULL UP`.

- Não carrega chunk: a busca para na primeira faixa do corredor com chunk não
  carregado. Isso não marca a cobertura como parcial (o horizonte quase sempre
  passa dos chunks carregados); o scanner continua sendo quem decide a cobertura.
- Abaixo de 0,5 bloco/s não há trajetória e o look-ahead não roda.
- O mapa de alturas não vê contraptions, tetos nem vãos sob arcos; para isso
  continuam os raios do scanner, cujos contatos somam com o do look-ahead.
- `terrainLookaheadMaxDistance = 0` desliga.

As leituras brutas do scanner e suas saídas de redstone continuam incluindo o
chão observado. `TOO LOW`, `SINK RATE` e o tempo até o solo usam suas próprias
regras; esta filtragem não desativa a proteção de baixa altura ou descida.

## Funções e envelopes

As fases de voo (`GROUND`, `TAKEOFF`, `CLIMB`, `CRUISE`, `DESCENT`, `APPROACH`,
`UNKNOWN`) continuam internas: só escolhem o envelope e suprimem alertas no solo.
A velocidade vertical é a da própria aeronave, no centro de rotação, em blocos
por segundo: morro, árvore ou buraco passando por baixo não contam como subida
nem descida. Fora de uma aeronave (computador no mundo) ela é estimada pelo
histórico do menor clearance válido. `GROUND` exige AGL ≤ 1,5 bloco e velocidade vertical absoluta
≤ 0,5 bloco/s durante 20 ticks; enquanto isso é confirmado, os canais de risco
ficam quietos.

Os valores abaixo são parâmetros de gameplay em blocos, blocos por segundo,
segundos e graus, não limites aeronáuticos reais.

| Função (canal) | Modo real | Comportamento |
|---|---|---|
| Terrain ahead (`terrain`) | FLTA | `CAUTION` com contato que ameaça a trajetória a ≤20 s de distância no ritmo atual (em aproximação, ≤5 s). Ver *Tempo até o contato* abaixo. |
| Pull up (`pull_up`) | 2 | `WARNING` imediato para contato que ameaça a trajetória a ≤10 s de distância no ritmo atual no cone frontal de 45° (em aproximação, ≤3 s), ou tempo até o solo ≤2 s em descida. |
| Sink rate (`sink_rate`) | 1 | `CAUTION` a partir de 6 blocos/s de descida; `WARNING` a partir de 12. |
| Don't sink (`dont_sink`) | 3 | Só na **saída do chão**: `WARNING` por perda ≥4 blocos frente ao pico recente na decolagem/subida (janela de 5 s). Ver *Saída do chão* abaixo. |
| Too low (`too_low`) | 4 | Fora do solo: `CAUTION` a ≤8 blocos AGL, `WARNING` a ≤3; em aproximação, ≤3 e ≤1. Em decolagem/subida (fase `TAKEOFF`/`CLIMB`, velocidade vertical > 0,5 bloco/s) fica quieto: subir não é estar baixo demais. Nivelar baixo volta a alertar; perder altura logo após decolar é do `dont_sink`. |
| Bank angle (`bank_angle`) | 6 | `CAUTION` a partir de 30°, `WARNING` a partir de 45°, pela pose do sublevel e o nariz da aeronave. |
| GPWS INOP (`sensor_fail`) | — | `CAUTION` se a rede não está completa, falta o Radar Altimeter ou uma fonte instalada falhou/está obsoleta. |

**Saída do chão.** O `dont_sink` só é armado por uma aeronave que esteve no chão:
fase `GROUND` confirmada, ou parada (≤0,5 bloco/s) com o altímetro a ≤4 blocos,
para trem de pouso alto. A saída termina ao chegar a 24 blocos acima do ponto de
partida, ou 30 s depois de deixar o chão. Subir e mergulhar em voo não arma de
novo, e uma arremetida sem pousar também não.

**Tempo até o contato.** Terrain e Pull up não usam mais uma distância fixa: o
computador calcula a velocidade de aproximação de cada contato (a velocidade da
aeronave projetada na linha de visada até ele, em blocos/s; o terreno é
estático) e o tempo até o contato é `distância ÷ velocidade de aproximação`. Uma
aeronave rápida é avisada de mais longe que uma lenta, e quem está parado ou se
afastando (aproximação < 0,5 bloco/s) não gera alerta por aquele contato. O
alcance do scanner (128 blocos) continua limitando a antecedência: a 20 blocos/s
o aviso de 10 s só chega quando o contato está a 128 blocos ou menos. Sem
velocidade conhecida (scanner fora de uma aeronave) vale o limite antigo de
distância: Pull up a ≤8 blocos e Terrain a ≤32 (≤8 em aproximação).

A sensibilidade desloca os limites em 20%: limites de distância crescem em
`alta`; limites de descida, perda de altitude e bank diminuem em `alta`. Há 10%
de histerese; as funções exigem duas amostras para ativar e duas para limpar,
exceto `PULL UP`, que ativa na primeira.

Prioridade (uma por vez, a mais urgente primeiro): Pull up > Terrain ahead > Too
low > Sink rate > Don't sink > Bank angle; alertas antes de atenções; GPWS INOP
só aparece sem alerta de risco.

### Modo voo baixo

Para voar rente ao terreno de propósito (acrobacia, avião pequeno e ágil). Liga
pela tela do computador, por uma **Toggle Switch** no modo *Voo baixo* ou pelo
Lua (`setLowAltitude`). Começa desligado e fica salvo no computador.

- `dont_sink`, `too_low` e `bank_angle` ficam `inhibited`: sem voz, sem lâmpada
  e sem buzzer. Os callouts de altura também param.
- `pull_up`, `terrain`, `sink_rate`, minimums e o chime de Master Caution
  continuam como antes.
- A lâmpada com a indicação **Voo baixo** fica acesa enquanto o modo está
  ligado, para ninguém esquecer a chave.
- Sem Terrain Scanner de frente, terreno subindo à frente num voo nivelado não
  gera PULL UP (não há descida para medir): quem avisava isso era o `too_low`,
  que o modo desliga.

A chave e a tela/Lua são fontes separadas, como na inibição: desligar a chave não
desliga o que foi ligado pela tela ou pelo Lua; desligar pela tela ou pelo Lua
vale para as duas.

**INOP com motivo:** uma função sem entrada utilizável fica `unavailable` e diz
por quê: `no_altimeter`, `no_scanner`, `no_front_scanner`, `partial_coverage`,
`no_attitude` ou `settling` (esperando a segunda amostra do altímetro). Cobertura
parcial sem contato nunca é tratada como caminho livre.

## Canais na rede

O computador publica `gpws.<canal>` (severidade 0–3, ou `unavailable`) para cada
função e `gpws.any` com a maior severidade. A mesa modular lê esses canais pelas
indicações das lâmpadas ([mesa](modular-table.md)).

## Peripheral CC:Tweaked

Tipo do peripheral: `avionics_computer`. Os sensores continuam com peripherals
próprios para fluxos que usam um único sensor; a [Network Bridge](avionics-network.md)
continua sendo a ferramenta de topologia do cabo.

| Método | Resultado/efeito |
|---|---|
| `getStatus()` | `state` (`normal`, `caution`, `warning`, `inop`, `test`), `alert` (canal), `testing`, `sensitivity`, `flightPhase`, rede (`networkStatus`, `networkComplete`, `endpointCount`), `sensorCount`, `lowAltitude`, e `clearance`, `verticalSpeed` e `bankAngle` com status/unidade/tempo. |
| `getSensors()` | Lista de `{type, role, x, y, z, status, unit, value?, issue?}`; coordenadas relativas ao computador. Um Velocity Sensor aparece com papel `auxiliary`, em `blocks/s`, e não entra no GPWS. |
| `getAlerts()` | Tabela por canal com `state` (`inactive`, `active`, `unavailable`, `inhibited`), `severity`, `gameTime` e `reason` quando INOP. |
| `getConfiguration()` | `{sensitivity, inhibited, lowAltitude}`. |
| `test()` | Roda o autoteste; `false` se já está em teste. |
| `setSensitivity(value)` | `low`, `normal` ou `high`. |
| `setLowAltitude(bool)` | Liga ou desliga o [modo voo baixo](#modo-voo-baixo). |
| `setInhibited(function, bool)` | Inibe ou reativa uma função (ou `"all"` para todas as funções inibíveis); `sensor_fail` não pode ser inibido. A Toggle Switch de inhibit é uma fonte à parte: desligá-la não reativa o que foi inibido pelo computer ou por Lua; reativar pelo computer ou por Lua vale para as duas fontes. |
| `playCallout(name)` | Fala um callout do catálogo (`pull_up`, `altitude_50`, `minimums`, `master_caution`, ...) pelo Aural Warning Module que fala na rede, com a menor prioridade. `false` sem módulo ou com a fila cheia; erro para nome desconhecido. |
| `getInhibited([function])` | Sem argumento, retorna tabela `{terrain, pull_up, sink_rate, dont_sink, too_low, bank_angle}` com booleanos; com nome de função ou `"all"`, retorna `boolean`. |

Eventos de snapshot (com o nome da attachment e uma tabela):
`avionics_alert_changed` (canais que mudaram de estado/severidade),
`avionics_sensors_changed` (lista de sensores quando muda papel, saúde ou
composição; leituras sozinhas não disparam), `avionics_status_changed` (estado
geral) e `avionics_configuration_changed`.

Eventos diretos de transição GPWS (sem repetição a cada tick):
- `gpws_state_changed(side, previousState, currentState)` — transições entre `normal`, `caution`, `warning`, `inop` e `test`.
- `gpws_alert_changed(side, functionId, previousSeverity, currentSeverity)` — transições de severidade efetiva (`none`, `advisory`, `caution`, `warning`) de uma função.
- `callout_played(side, name)` — um callout começou a tocar (motor ou `playCallout`).

```lua
local avionics = assert(peripheral.find("avionics_computer"), "Avionics Computer não encontrado")

for _, sensor in ipairs(avionics.getSensors()) do
  print(sensor.role, sensor.status, sensor.value or "-")
end

while true do
  local event, name, data = os.pullEvent()
  if event == "avionics_status_changed" then
    print("Estado:", data.state, data.alert)
  end
end
```

## Callouts de voz

O computador é o dono do motor de callouts (`sound/CalloutEngine`), que roda no
tick dele e fala por meio do [Aural Warning Module](modular-table.md#aural-warning-module)
eleito na rede. A cada avaliação (o intervalo de varredura do servidor) ele
recebe as funções GPWS **ativas** (e quais estão em `WARNING`), a altura do
Radar Altimeter e os alertas Systems; entre avaliações só cuida da fila e da
repetição do PULL UP.

A voz fala uma vez e não insiste: só o PULL UP se repete. Os outros alertas
falam de novo se piorarem (de `CAUTION` para `WARNING`) ou se voltarem depois de
10 s sem estar ativos. Lâmpadas e buzzers não mudam: seguem o alerta enquanto
ele durar.

| Callout | Gatilho | Repetição |
| --- | --- | --- |
| PULL UP | `pull_up` ativo | a cada 1,5 s enquanto ativo |
| TERRAIN, TERRAIN | `terrain` | ao entrar; de novo se piorar |
| TOO LOW, TERRAIN | `too_low` | ao entrar; de novo se piorar |
| SINK RATE / DON'T SINK | `sink_rate` / `dont_sink` | ao entrar; de novo se piorar |
| BANK ANGLE, BANK ANGLE | `bank_angle` | ao entrar; de novo se piorar |
| APPROACHING MINIMUMS / MINIMUMS | AGL desce a minimums + 10 / a minimums | uma vez por aproximação; rearma acima de minimums + 15 |
| 100 … 5 | AGL desce à marca | uma vez; rearma ao subir marca + 5, e a mesma marca não se repete em menos de 30 s; nenhuma no modo voo baixo |
| Chime de Master Caution | alerta Systems novo | uma vez por alerta novo |
| GPWS TEST OK | fim do autoteste | — |

- **Fila com prioridade:** PULL UP > TERRAIN > TOO LOW > SINK RATE > DON'T SINK >
  BANK ANGLE > minimums > altura > chime/TEST OK > `playCallout` do Lua. Um callout
  de prioridade maior interrompe o que está tocando (o cliente recebe um *stop*);
  um de prioridade menor espera a duração do atual (`CalloutDurations`). Um
  alerta cortado no meio é dito de novo quando a voz fica livre, se ainda valer.
- Callouts de altura e minimums com mais de 1 s de atraso são descartados; se
  várias marcas passam na mesma amostra, só a mais baixa fala; MINIMUMS substitui
  a marca da mesma amostra. A primeira leitura só arma as marcas abaixo da altura
  atual: aeronave parada não fala nada.
- **Sensor Fail nunca fala.** Funções inibidas (uma a uma ou `all`) não ficam
  ativas, então não falam. Durante o autoteste nenhum alerta fala; no fim vem
  GPWS TEST OK.
- **Silêncio do painel** do módulo que fala cala os alertas GPWS (menos PULL UP,
  salvo `calloutSilenceMutesPullUp = true`); um alerta que começou durante o
  silêncio é anunciado quando ele acaba.
- **Um computador fala por rede:** com vários computadores no mesmo cabo, só o
  de menor posição de bloco fala. O som é posicional no módulo e acompanha a
  mesa no sublevel; os pacotes saem só no início e na interrupção de cada fala,
  para os jogadores dentro do alcance.

## Mundos antigos

O ID `gpws_computer` é um alias de `avionics_computer`: blocos e itens de mundos
antigos carregam como Avionics Computer. Das configurações antigas, só a
sensibilidade é mantida; perfis, modos, fase manual e regras por canal/fase são
descartados. Scripts que usavam o peripheral `gpws` precisam trocar para
`avionics_computer`.
