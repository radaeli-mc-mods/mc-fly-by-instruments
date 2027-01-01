# Mesa modular — montagem e interações

A base mantém espessura de 4/16 de bloco, com moldura de latão e tampo de
madeira escura. Mesas vizinhas no mesmo plano e na mesma face formam um painel
contínuo: a moldura contorna o conjunto (texturas conectadas, veja a
[fonte visual da base](../blockbench/modular-table-base/README.md)).
Sua face exposta é dividida em 3 colunas × 3 linhas: cada célula tem
16/3 pixels de largura e profundidade. Ela pode ser montada em qualquer face
sólida, inclusive no teto do cockpit. As lâmpadas 1×1 e 2×1 têm modelos próprios
com carcaça opaca, vidro translúcido **vermelho ou âmbar** e emissão visual por
módulo. A mesa emite luz de bloco conforme a lâmpada mais forte acesa. Veja
[emissão e teste dos módulos](lamp-emission.md).

## Indicações

Cada lâmpada ou buzzer escolhe **o que indica**, numa lista curta, como os
anunciadores de um cockpit real. A cor da lente vem da indicação, e a lente
mantém a cor mesmo apagada.

| Indicação | Acende quando | Cor |
| --- | --- | --- |
| Alerta GPWS | Qualquer função do [Avionics Computer](avionics-computer.md) em `WARNING` | Vermelho |
| Atenção GPWS (padrão) | Qualquer função em `CAUTION` ou acima | Âmbar |
| GPWS INOP | O computador reporta INOP, ou nenhum computador responde numa rede completa | Âmbar |
| Função específica | Uma função (Terrain ahead, Pull up, Sink rate, Don't sink, Too low, Bank angle) | Âmbar apagada e em atenção; vermelho em alerta |
| Redstone Link | Par de frequências do Create Redstone Link com força ≥ limiar mínimo | Escolhida pelo jogador (vermelho ou âmbar) |
| Systems warning / caution | Algum alerta Systems (Overstress, probes) em warning / caution ou acima | Vermelho / Âmbar |
| Grupo ou probe Systems | `system:overstress`, `system:low_fluid`, `system:low_energy`, `system:low_items` ou o nome de um System Probe da rede | Âmbar; vermelho em warning |
| GPWS e Systems | Qualquer alerta dos dois (`all_warning`, `all_caution`) | Vermelho / Âmbar |
| Voo baixo (`low_altitude`, só lâmpada) | O [modo voo baixo](avionics-computer.md#modo-voo-baixo) do computador está ligado | Âmbar |
| Lua | Estado comandado por `setLampState` via CC:Tweaked (sólido, pisca lento ou rápido, brilho 0–15) | Definida via Lua (vermelho ou âmbar) |

O buzzer escolhe a quem responde: GPWS (padrão), Systems ou ambos, em atenção
(todo alerta) ou só alerta (vermelhos), mais o volume. Os alertas Systems estão em
[aircraft-systems.md](aircraft-systems.md). O bip é rápido em alerta e lento em
atenção.

- **Clique direito numa lâmpada apagada** ou num buzzer em silêncio: abre a
  configuração do módulo. As escolhas aplicam na hora, sem Salvar.
- **Clique direito numa lâmpada acesa ou num buzzer tocando:** reconhece o alerta,
  como uma Master Warning: silencia os buzzers do painel. O silêncio segura
  enquanto os alertas vão e voltam: o som só retorna depois de 10 s sem nenhum
  alerta, com um alerta GPWS mais grave que os ouvidos nesse intervalo (um
  `WARNING` depois de só `CAUTION`), ou com um alerta Systems novo ou mais grave.
- **Wrench + scroll sobre o módulo:** troca a indicação no mundo (Alerta GPWS ↔
  Atenção GPWS ↔ Systems warning ↔ Systems caution ↔ Redstone Link ↔ Lua) ou, no buzzer, o volume em passos de 10%. Um rótulo ao lado da
  mira mostra a indicação atual e a próxima. Função específica e GPWS INOP ficam
  só na tela.
- **Célula vazia:** painel geral com o estado do computador, módulos acesos, a
  lista das lâmpadas acesas e os botões Testar painel e Silenciar.

O módulo de buzzer `buzzer` ocupa uma célula 1×1 e tem carcaça quadrada de
metal escuro de 4×4×3 unidades, com aro de latão e tampa em degrau com grade de
furos pintada (guia visual v2.1). O som acompanha a posição do módulo no mundo,
inclusive quando montado em avião/sublevel. Volume individual de 0 a 100%
controla também o alcance: até 16 blocos a 100%, reduzindo proporcionalmente.
Sua fonte
editável está em [Blockbench: buzzer 1×1](../blockbench/buzzer-module-1x1/README.md).

## Controles: Chave, Botão e Dial

Três módulos 1×1 deixam o piloto operar a aeronave pela mesa. Clique direito
aciona; Shift + clique direito abre a configuração (as escolhas aplicam na hora).
Os três funcionam em qualquer face da mesa e em painéis unidos.

| Módulo | Ação ao acionar | Modos |
| --- | --- | --- |
| **Toggle Switch** (`switch`) | Alterna ON ↔ OFF | **Redstone Link** (15 ligado, 0 desligado; pode ser invertido), **Inibir GPWS** (uma função, como `too_low`, ou `all`, no Avionics Computer da rede da mesa), **Voo baixo** (ligado = [modo voo baixo](avionics-computer.md#modo-voo-baixo)), **Lua** (só estado e evento) |
| **Pushbutton** (`button`) | Pressiona e volta sozinho | **Silenciar painel** (padrão), **Autoteste GPWS** (ou teste do painel sem computador), **FMS: próximo waypoint**, **FMS: limpar destino**, **Pulso de Redstone Link** (5–40 ticks), **Lua** |
| **Dial Knob** (`dial`) | Avança um passo (volta a 0 depois do último); scroll mirando nele gira nos dois sentidos | **Redstone Link analógico** (valor do passo, 2–15 passos), **Sensibilidade GPWS** (0 LOW, 1 NORMAL, 2 HIGH), **Minimums** (16 posições, 0–75 blocos, 5 por clique, lido pelos [Aural Warning Modules](#aural-warning-module) do painel que seguem um dial), **Lua** |

- O Redstone Link usa o mesmo par de itens de frequência do Create que os
  sensores; o transmissor some da rede quando o módulo é removido, trocado de
  modo ou a mesa é descarregada.
- Inibir GPWS, Voo baixo e Sensibilidade agem no Avionics Computer ligado à mesa (por fio,
  Table Holder ou acoplado). Sem computador, a ação não faz nada; o Autoteste
  testa só o painel.
- Os eventos e leituras Lua estão em [CC:Tweaked](#cctweaked)
  (`getInputs`, `getInputState`, `modular_table_switch_toggled`,
  `modular_table_button_pressed`, `modular_table_dial_changed`).
- A troca de modelo (`guarded`, `mushroom`, `chicken_head` e acabamentos) não
  muda a configuração; veja [variantes dos módulos](module-variants.md).
- Cena Ponder: **Operando a aeronave pelo painel**. Game tests:
  `PanelInputGameTests` (Redstone Link real nos três, inibição e sensibilidade
  num computador acoplado, troca de variante preservando a configuração).

## Montagem

A mesa vai em qualquer face sólida. Também pode ir em qualquer face do Avionics
Computer, inclusive nas laterais recuadas: aí fica **acoplada** e entra na rede
do computador sem cabo nem fio ([rede](avionics-network.md)).

### Table Holder e balanço

O **Table Holder** (Suporte de Mesa) é um pedestal estrutural com junta esférica: pé
de ferro com assento de latão, luva de ferro, esfera de latão e, sob a mesa, o copo do soquete e a
flange de ferro que giram com ela (fonte visual em
[Blockbench: Table Holder](../blockbench/table-holder/README.md)). `FACING` aponta
para a mesa que ele segura: com `FACING = UP`, a mesa fica no bloco de cima, com o
mesmo `FACING`. Vai em qualquer orientação (chão, parede, teto) e **sem bloco
atrás**; para colocá-lo logo abaixo de uma mesa, clique na **face de trás** dela.
A Wrench gira o suporte (clique numa face gira em torno do eixo dela; no eixo do
próprio `FACING`, inverte) e, com Shift, o recolhe. Receita: 3 Iron Sheet, 1 Brass
Sheet e 1 Industrial Iron Block.

Regras de sobrevivência da mesa (`TableSupport`):

1. **Apoio direto:** Avionics Computer, **Table Holder com o mesmo `FACING`** ou
   qualquer bloco com face sólida (`isFaceSturdy`) voltada para a mesa. A flange do
   suporte não é face sólida: a mesa se sustenta pela regra explícita do suporte.
2. **Apoio indireto (balanço):** sem apoio direto, a mesa sobrevive enquanto **qualquer
   mesa unida a ela no plano**, a qualquer distância pela cadeia de mesas unidas,
   estiver sobre um Table Holder. A busca é em largura, limitada por
   `TablePanel.MAX_TABLES` (256). O que não dá para saber conta como apoiado: um chunk
   descarregado na fronteira, ou um painel maior que o limite.
3. **Cascata:** além do bloco de baixo, a mesa reavalia quando muda um vizinho **no
   próprio plano**: uma mesa que caiu pode ter sido a raiz do balanço.

```text
T - T - T                T - T - T
AIR - H - AIR            STONE - H - STONE
```

- `T-T-T` sobre `AIR-H-AIR`: quebrar `H` derruba a mesa central, que derruba as
  laterais, e o painel inteiro cai com os módulos devolvidos uma vez só (com a variante).
- `T-T-T` sobre `STONE-H-STONE`: quebrar `H` derruba só a mesa central; as laterais
  têm apoio sólido próprio.
- Um segundo suporte sob qualquer mesa do painel mantém o painel inteiro.

Ao clicar na **lateral** de uma mesa para estendê-la, a nova mesa herda o `FACING`
dela. Com a regra de balanço, dá para estender `T - T - T` sobre o vazio a partir da
mesa que está sobre o suporte. A base deixou de ser `final`: a
[Copycat Modular Table](#copycat-modular-table) estende `ModularTableBaseBlock` e
entra nos mesmos painéis, apoios e na mesma rede, inclusive em painéis mistos.

O suporte **não é um dispositivo** da rede: um Wire Connector assenta nos soquetes
de suas faces livres e, nesse caso, **um único fio no suporte liga o painel
multimesa inteiro** ([rede](avionics-network.md#table-holder)). O soquete lateral fica
a 4 px da base do pé; na face da flange (onde a mesa assenta) fica o centro dela.

### Inclinação (junta esférica do Table Holder)

Desde a v0.6.0-beta.2 o suporte é uma **junta esférica**: com a **mão vazia**, clique
direito no suporte abre a tela de inclinação do painel que ele carrega. O mesmo item e
o mesmo bloco de antes; painéis já montados ficam em 0°.

- **Disco:** o centro é 0°; arraste o ponto em qualquer direção dos 360°, em **passos
  de 5°**, até o limite do servidor (`tableTiltMaxDegrees`, padrão 45°, ver
  [configuração](configuration.md)). A face do painel vira para onde o ponto aponta,
  vista de frente: para cima é o céu numa parede e o norte numa mesa de chão ou teto.
  As setas do teclado andam 5° e Enter aplica.
- **Prévia 3D ao vivo** do painel inteiro, com todos os suportes, acompanhando o ponto
  (animada; arrastar gira a vista). A linha de status diz se o servidor aceitaria; o
  bloco no caminho aparece em vermelho. **Aplicar** envia; **Nivelar** volta a 0°.
- **O painel inteiro** (todas as mesas unidas) inclina como uma peça, e **todos os
  suportes do painel** seguem o mesmo ângulo: mudar em um muda em todos. O pivô é o centro
  das esferas; com mais de um suporte, o painel sobe o mínimo para nenhuma esfera afundar
  e a haste telescópica de cada um sai da luva (até 12 px) e se inclina (até 30°).
- **Recusado** quando: nenhuma mesa está num suporte (`no_holder`), uma mesa do painel
  apoia num bloco, inclusive o Avionics Computer (`resting`; Wire Connector, Wire Support,
  System Probe e o Redstone Link do Create são exceções, por serem baixos, mas a folga abaixo ainda vale para eles), passa do limite
  (`too_steep`), uma haste não alcança (`rods`), o painel inclinado encostaria em
  qualquer bloco (`blocked`, com 1 px de folga) ou parte do espaço não está carregada
  (`unloaded`).
- **Ajuste automático:** ao mudar o painel (mesa ou suporte colocado, removido ou girado,
  painéis unidos), o painel inteiro **mantém o ângulo** se ele ainda couber: a mesa nova
  sobe do repouso, animada, até o ângulo do painel. Se não couber mais, um bloco for
  colocado no caminho ou o limite do servidor baixar, o painel **se nivela**, também
  animado. O líder do painel confere a cada segundo.
- **Funcionamento:** os módulos funcionam igual. Instalar, remover, girar, a Wrench, o
  fantasma do módulo e a prévia de rotação funcionam no painel inclinado: o clique é
  levado ao quadro do painel em repouso (`TiltPicking`, um mixin no fim de
  `GameRenderer.pick`, também dentro de sublevels do Sable).
- **Desenho e colisão:** com o painel inclinado, a mesa e o suporte entram no estado
  `tilted`: o modelo do bloco da mesa some e o do suporte fica só com o pé; o renderer
  da mesa desenha mesa, módulos e a junta (o copo do soquete e a flange giram com o painel em
  torno do centro da esfera, com o aro do copo nesse centro para a esfera nunca soltar; a
  esfera fica na ponta da haste; luva e haste vão do pé à esfera), em ~0,5 s de transição suave. O servidor
  envia só o ângulo final; cada cliente anima a partir do que está desenhando (`TiltMotion`), no
  `AnimationClock` da R-UI Lib, que as correções de hora do servidor não movem. Ao nivelar, o estado `tilted`
  dura 1,5 s (`PanelTilt.SETTLE_TICKS`), para a animação terminar em todos os clientes. A colisão
  da mesa inclinada é a parte da laje inclinada dentro do próprio bloco (16 caixas).
- **Fios:** prefira o soquete do suporte; um Wire Connector na borda da mesa fica no
  bloco vizinho e impede inclinar para esse lado.

Todas as operações físicas, o preview e a rotação usam **somente a mão principal**.
A secundária não instala nem remove módulos, mesmo quando a principal está vazia.

| Mão principal / ação | Alvo | Resultado |
| --- | --- | --- |
| Qualquer, exceto Wrench, clique direito | Lâmpada apagada ou buzzer em silêncio | Configuração individual |
| Qualquer, exceto Wrench, clique direito | Lâmpada acesa ou buzzer tocando | Reconhecer o alerta (silenciar buzzers) |
| Qualquer, exceto Wrench, clique direito | Switch, Button ou Dial | Acionar o controle |
| Qualquer, exceto Wrench, clique direito | Gauge Module | Escolher a fonte da barra |
| Qualquer, exceto Wrench, clique direito | Qualquer célula coberta pelo FMS | Interface do mesmo FMS |
| Qualquer, exceto Wrench, clique direito | Attitude Indicator | Tela do instrumento |
| Qualquer, exceto Wrench, Shift + clique direito | Lâmpada acesa ou buzzer tocando | Configuração individual |
| Qualquer, exceto Wrench, Shift + clique direito | Switch, Button ou Dial | Configuração do controle |
| Qualquer, exceto Wrench, Shift + clique direito | Outro módulo | Painel geral, inclusive com grid cheio |
| Vazia, clique direito, com ou sem Shift | Célula vazia na face exposta | Painel geral |
| Wrench, scroll | Lâmpada ou buzzer | Trocar a indicação / o volume |
| Qualquer, exceto módulo, scroll | Dial | Ajustar o passo |
| Módulo, scroll | Face exposta | Girar o módulo antes de instalar |
| Módulo, clique direito, com ou sem Shift | Footprint livre na face exposta | Instalar uma unidade |
| Módulo, clique direito | Célula livre com sobreposição ou footprint fora do grid | Rejeitar sem consumir nem abrir tela |
| Wrench, clique direito | Módulo instalado | Remover o módulo inteiro |
| Wrench, clique direito | Célula vazia | Nenhuma ação ou interface |
| Wrench, Shift + clique direito | Mesa | Recolher pela ação nativa do Create; devolver conteúdo uma vez |
| Outro item | Célula vazia, bordas ou traseira | Não abrir interface; preservar uso do item |
| Bloco válido, clique direito (só na Copycat) | Área livre (sem módulo) | Vestir o aro ou o tampo mirado; ver [Copycat Modular Table](#copycat-modular-table) |
| Wrench, clique direito (só na Copycat) | Área livre com a parte mirada vestida | Tirar o material daquela parte e devolver o item; módulos ficam |

Clicar num módulo instalado nunca usa o item segurado: um bloco não é colocado e
um módulo na mão não é consumido. Para usar o item, mire fora dos módulos.

O topo e as laterais do volume de seleção do módulo permitem abrir ou remover
o módulo inteiro. A instalação exige a face exposta. Traseira e bordas da base
não abrem interfaces. Um item devolvido que não cabe no inventário cai no mundo,
inclusive no criativo. Quebra, recolhimento e perda do suporte devolvem o conteúdo
sem duplicar. UUID, waypoints e destino do FMS acompanham seu item.

Nas configurações individuais, **Save** aplica o rascunho; **Cancel** descarta.
Fechar com ESC aplica o rascunho válido. **Test sound** usa o volume do rascunho
para um beep imediato, sem salvar esse volume. A lista do painel geral abre a
configuração correspondente, incluindo o FMS.

As mensagens das telas exigem mesa carregada, mesmo mundo e alcance global de
oito blocos (posição transformada no Sable). Tokens temporários distinguem a mesa
e cada instalação: uma tela antiga não modifica um módulo removido/reinstalado
nem uma mesa substituída. Não há alteração do formato persistido ou da API Lua.

1. Fabrique a Base da Mesa Modular e os módulos de lâmpada ou buzzer na bancada de trabalho ou pegue-os na aba Aeronautics: Fly by Instruments.
2. Coloque a base sobre uma face sólida, incluindo a parte inferior de um bloco.
3. Segure um módulo na mão principal e mire na face exposta: o grid mostra o
   contorno do footprint e uma prévia translúcida do próprio módulo, na posição
   em que ficará. Verde indica que ele cabe; vermelho indica colisão ou borda.
4. Role o scroll mirando na mesa para girar o módulo em quartos de volta (ver
   [Rotação](#rotação)).
5. Clique com o botão direito para instalar. Em sobrevivência, uma unidade do
   item é consumida; no criativo, o item é mantido.
6. Segure a Wrench do Create e clique com o botão direito em um módulo para
   removê-lo. O item retorna ao inventário ou cai se não houver espaço.

```mcfunction
/give @s aeronautics_fly_by_instruments:modular_table_base
/give @s aeronautics_fly_by_instruments:lamp_module
/give @s aeronautics_fly_by_instruments:lamp_module_2x1
/give @s aeronautics_fly_by_instruments:buzzer_module
```

O highlight mostra todo o footprint. É possível instalar até nove lâmpadas 1×1
ou combinar módulos que ocupem duas células. Não há sobreposição nem footprints
compartilhados entre mesas vizinhas. Módulos são devolvidos ao quebrar a mesa;
salvar/reabrir o mundo preserva sua ocupação.

## Rotação

Todo módulo pode ser girado antes de instalar: com ele na mão principal e a mira
na face exposta de uma mesa, o scroll gira um quarto de volta (para cima,
horário) em vez de trocar o item da hotbar. Fora da face exposta, a hotbar
funciona normalmente.

- A escolha é guardada por jogador e **por tipo de módulo**, vale para as
  próximas instalações e sobrevive a morte e relog.
- Em footprints não quadrados o giro de 90° troca largura e altura: a lâmpada
  2×1 vira 1×2 e o FMS 2×3 vira 3×2.
- No Attitude Indicator, o giro soma à orientação automática (na mesa de piso a
  lente continua virada para quem instala).
- Para girar um módulo já instalado, remova com a Wrench e instale de novo.
- Módulos de geometria simétrica (lâmpada 1×1, botão e buzzer) quase não mudam
  de aparência ao girar.

A rotação é salva no módulo (`Rotation`, 0–3, anti-horário visto da face
exposta). Mundos anteriores mantêm a aparência: sem o campo, a lâmpada 1×2 é
lida como girada e o resto como sem giro.

## Regras de footprint

As coordenadas internas são zero-based. Um módulo é descrito por tipo, coluna
e linha de origem e footprint retangular (largura × altura). Todas as células
do footprint pertencem ao mesmo módulo. A inserção só ocorre se o retângulo
estiver inteiramente dentro do grid do painel (uma mesa sozinha ou várias unidas,
veja abaixo) e todas as células estiverem livres.
Uma operação de remoção sobre qualquer célula coberta retira o módulo inteiro.

O módulo `lamp` ocupa 1×1. O `lamp_2x1` ocupa 2×1 por padrão e vira 1×2 quando
girado; seu modelo é um tubo horizontal com as mesmas texturas da 1×1 e gira
junto com o footprint.
Ambos os footprints são persistidos e expostos pelas dimensões do módulo na API.
O `buzzer` ocupa sempre 1×1 e segue as mesmas regras de ocupação e remoção.
O `fms` ocupa 2 células de largura × 3 de altura (2×3, ou 3×2 girado), preenchendo
toda a altura (ou largura) da mesa e podendo começar em uma das duas colunas. Ele mantém UUID, waypoints e destino selecionado; ao remover
o módulo ou quebrar a mesa, tudo é gravado no item `fms_module` e acompanha o
módulo até sua próxima instalação.

Seu modelo (v2.1) tem carcaça de ferro industrial, tela escura numa moldura
de latão na parte de cima e, embaixo, dois knobs de latão e duas teclas. Com um waypoint selecionado, a tela mostra uma bússola que gira com a proa e marca o waypoint;
sem destino, fica escura.
Fonte editável: [Blockbench FMS 2×3](../blockbench/fms-module-2x3/README.md).

O `attitude_indicator` (item `attitude_indicator_module`, com receita) ocupa **2×2**
células, numa mesa ou atravessando mesas unidas. Em mesa de chão (`FACING == UP`) o modelo é uma
cunha de 12 de altura com a tela de pé voltada para +Z (o topo da tela encosta no topo do bloco); em parede e teto,
uma placa reta. Seu volume de seleção para na altura do bloco
(`PanelCoordinates.moduleTop`). Fonte: [Blockbench Attitude Indicator](../blockbench/attitude-indicator-module/README.md).

O `attitude_indicator_3x3` (item `attitude_indicator_3x3_module`, receita a partir do 2×2) ocupa a mesa inteira,
**3×3**, com os mesmos dados e a mesma tela: cunha de 12 com tela 14×12 e lente mais larga, ou placa 14×14. A lente
larga mostra a escada a cada 5° com números. Fonte: [Blockbench Attitude Indicator 3×3](../blockbench/attitude-indicator-3x3-module/README.md).

O `altimeter` e o `vertical_speed_indicator` (1×1) e seus irmãos `altimeter_2x2` e `vertical_speed_indicator_2x2`
leem a altitude barométrica da ARU ([altimeter-vsi.md](altimeter-vsi.md)). Seguem a regra de montagem do Attitude:
cunha com a tela de pé na mesa de chão (5 px de altura no 1×1, a cunha de 12 do Attitude no 2×2) e modelo plano em
parede e teto. O `turn_coordinator` (1×1) e o `turn_coordinator_2x2` seguem a mesma regra e leem a taxa de curva e o
slip da ARU ([turn-coordinator.md](turn-coordinator.md)).

### Attitude Indicator: dados e tela

- **Fontes (servidor):** a rede de cabos do painel (a do líder, ou a primeira completa de uma mesa unida,
  como no GPWS). Vale o **ARU mais próximo** da origem da rede que esteja na mesma aeronave da mesa e com
  leitura recente, e o **Radar Altimeter de menor folga** (a regra do altímetro primário do Computer). Sem
  rede completa ou sem ARU utilizável, o display mostra a bandeira vermelha **ATT**; `DEGRADED` (nariz perto
  da vertical) mostra o ATT âmbar pequeno. Falha do altímetro nunca apaga o horizonte: só a fita mostra `----`.
- **Sincronização:** `ModularTableBlockEntity` amostra a cada 2 ticks (10 Hz) e manda `AttitudeDisplayPayload`
  aos jogadores que rastreiam o chunk só quando algo muda (0,25° de pitch/roll, 0,5 bloco de altura, status ou
  fonte), com repetição a cada 1 s para quem acabou de entrar. O cliente (`AttitudeDisplayFeed`) suaviza entre as
  amostras (constante de 0,08 s), toma a primeira amostra como está, anima a fita em 0,25 s e vai para ATT se
  ficar 3 s sem notícia.
- **Configuração por módulo** (`AttitudeIndicatorData`, no NBT do módulo como `AttitudeData`): fita de altitude
  ligada/desligada (padrão ligada). A fita só aparece com a opção ligada **e** um Radar Altimeter na rede. A fita
  de velocidade segue a mesma regra com um Velocity Sensor na rede (ver [velocity-sensor-plan.md](velocity-sensor-plan.md)).
  **Modo de display** (`DisplayMode`, salvo como `DisplayMode`): `auto` (padrão; segue o ciclo do dia, e saves
  antigos carregam assim), `day` ou `night`, que fixam a paleta.
- **Tela** (`AttitudeIndicatorScreen`, clique direito, sneak abre o painel geral): atitude ao vivo,
  estado de cada fonte na rede (`ok`, `no_network`, `none`, `other_vessel`, `stale`), o botão da fita e a escolha
  Auto/Dia/Noite. Ações
  levam o token do módulo, como no FMS, e a tela pede o estado de novo a cada meio segundo.
- **Ponder:** com PonderJS, três cenas abrem pelo item do módulo, pela Attitude Reference Unit, pelo Radar
  Altimeter e pela mesa: *Setting the aircraft frame*, *Reading the artificial horizon* e *Sources, tapes and ATT flags*
  ([ponder.md](ponder.md)). No diorama o módulo é real, mas o horizonte vem da cena (`AttitudeDisplayClient.demo`), não
  da rede; esses feeds ficam separados dos do servidor.

## Copycat Modular Table

A **Copycat Modular Table** (`copycat_modular_table`) é a mesa vestida de blocos, como
os copycats do Create, com **dois materiais independentes**: o **aro** e o **tampo**.
Receita: Modular Table Base + Copycat Panel do Create (sem forma, na bancada). Vazia, ela
tem o visual de andesito do README da
[fonte visual](../blockbench/copycat-modular-table/README.md): o miolo é opaco (diferente
do `copycat_base` do Create), para a mesa não ficar vazada sob os módulos.

Em tudo que não é visual, ela **é** a mesa: o mesmo `BlockEntity` (`modular_table`,
com os dois blocos na lista de válidos), a mesma geometria (cubo de 4 px, o Wire
Connector `SLIM` encaixa na borda) e as mesmas regras de `TableConnections`,
`TableSupport` e `TablePanel`. Ela se une a mesas normais e a outras copycats no mesmo
`FACING` num **painel misto**, assenta no Table Holder e no Avionics Computer, entra na
rede por um fio em qualquer mesa unida (ou no suporte), serve de peripheral
(`getNetworkSignals` incluso) e de Display Source, e leva as variantes dos módulos. Não
há lógica duplicada: as checagens são `instanceof ModularTableBaseBlock`.

### Partes e zonas

O **aro** (`RIM`) é a faixa de 2 px das bordas **sem mesa unida**, as quatro laterais de
4 px e a face de baixo. O **tampo** (`TOP`) é o miolo de 12×12 e, onde há mesa unida, a
faixa da borda e o canto: o tampo continua pela junta. Os nove retângulos da face da
frente (`CopycatPartition`, mesma tabela do README e do modelo):

| Região | Material |
| --- | --- |
| Centro `[2,2,14,14]` | sempre tampo |
| Quatro tiras de 2 px | tampo se há mesa unida naquela borda; senão aro |
| Quatro cantos 2×2 | tampo só se as duas bordas e a **diagonal** estão unidas; senão aro |

Isso reproduz os cinco estados do CTM da base (`TableConnections.tile`): o canto côncavo
de um L é o quadrado 2×2 de aro que sobra quando as duas bordas se unem e a diagonal
falta. As laterais somem onde há mesa unida.

### Interações (prioridade)

`CopycatModularTableBlock.useItemOn`, só na mão principal:

1. **Módulo sob o cursor:** o clique é do módulo, com qualquer item (como em toda mesa).
   Nunca aplica nem tira material.
2. **Bloco na mão, em área livre:** veste a parte mirada (`CopycatPartition.zoneAt`: lateral
   e face de baixo = aro; na frente, a região sob o cursor). O item anterior daquela parte
   volta ao inventário e **1 é consumido** em sobrevivência (no criativo, nada é gasto
   nem devolvido). O bloco **não é colocado**. O mesmo bloco de novo não custa nada.
   Agachado, o Minecraft pula o uso do bloco e o item é colocado normalmente.
3. **Wrench em área livre:** tira o material da **parte mirada** e devolve o item; a outra
   parte e **todos os módulos ficam**. Parte já vazia: nada acontece. Wrench + Shift recolhe
   a mesa inteira como em qualquer mesa.
4. **Quebrar / recolher / perder o apoio:** cai a mesa (loot table própria), todos os
   módulos (com a variante, uma vez só) e os **itens dos dois materiais**
   (`onRemove`). Quebrar no criativo não devolve blocos.

Blocos aceitos seguem as regras dos copycats do Create (`CopycatMaterialRules`): blocos
inteiros, sem `BlockEntity` e sem escadas, fora de `create:copycat_deny`, mais
`create:copycat_allow`; blocos de forma parcial (lajes, cercas) são recusados, e também
a própria mesa, os copycats do Create e o Table Holder. Um item recusado cai no uso
normal dele. Eixo e orientação (troncos, pilares) seguem a face clicada.

Com um bloco válido na mão mirando uma copycat (ou com a Wrench sobre uma parte vestida), o
`ModularTableRenderer` desenha um contorno discreto das regiões da parte mirada (verde para
vestir, vermelho para tirar), exceto sobre módulos.

### Dados e persistência

`CopycatTableData(rimMaterial, rimItem, topMaterial, topItem)` é imutável e fica em
`ModularTableBlockEntity` (`EMPTY` nas mesas normais). NBT: `CopycatRim`/`CopycatTop`
(`NbtUtils.writeBlockState`) e `CopycatRimItem`/`CopycatTopItem`, escritos só para a parte
com material, então saves de mesas normais e antigos ficam idênticos. Sai no
`getUpdateTag`. Uma mudança chama `setChanged`, `sendBlockUpdated` e, no cliente,
`requestModelDataUpdate` (o redesenho da seção do chunk). Um bloco que deixou de existir
(mod removido) deixa a parte sem material.

### Modelo (cliente)

`CopycatTableModel` embrulha o modelo de `copycat_modular_table` (como o `TableModel` da
base, em `ModelEvent.ModifyBakingResult`). Recebe tudo pelo `ModelData`: `MASK` (vizinhos
unidos, `TableConnections.mask`), `RIM_MATERIAL` e `TOP_MATERIAL`; não lê o mundo depois
disso, então vale também num sublevel do Sable. Cada região vira um sub-quad cuja textura
vem do quad do bloco-material na mesma direção, no mesmo ponto do plano (a UV relativa do
README, `CopycatQuadMath`); parte vazia usa os sprites da própria mesa. `getRenderTypes` é a
união dos tipos da base e dos dois materiais (opaco, cutout e translúcido). O `tintIndex`
do aro é mantido e o do tampo soma `CopycatTableModel.TOP_TINT` (256); o `BlockColor` da
mesa separa as duas faixas, então grama no aro e folhas no tampo são tingidas cada uma
pelo seu bloco. A partícula é a do aro.

## Mesas unidas (painel)

Mesas lado a lado no mesmo plano e montadas na mesma face (todas no chão, todas
na mesma parede ou no teto) formam um **painel**: um grid único com o total das
células das mesas unidas. Vizinhas só na diagonal não se unem. O limite é de 256
mesas por painel (`TablePanel.MAX_TABLES`).

- **Colocação:** a célula clicada é o canto de cima à esquerda do módulo, que pode
  atravessar a borda para a mesa seguinte (à direita ou abaixo no referencial do
  painel), por exemplo uma lâmpada 2×1 sobre duas mesas ou um FMS 2×3 sobre quatro.
  Todas as células precisam estar sobre mesas unidas e livres.
- **Interface:** clicar em qualquer mesa abre o mesmo painel geral, listando os
  módulos de todas as mesas com coordenadas do painel (contadas a partir da mesa de
  cima à esquerda). Teste, mudo e setup básico valem para o painel inteiro.
- **GPWS:** um fio da rede aviônica em qualquer mesa alimenta os módulos de todas.
  A mesa líder do painel faz a leitura e distribui; o mudo cai junto em todas quando
  surge um alerta novo.
- **Armazenamento:** cada módulo continua salvo na mesa que tem a sua célula de
  origem. Unir ou separar mesas não move dados, e mundos antigos carregam como antes.
- **Quebra:** ao quebrar uma mesa, caem os módulos dela e os das mesas vizinhas que
  passavam por ela; os outros continuam no lugar. O painel restante se reorganiza
  sozinho. Se uma mesa sumir sem passar pela quebra normal (comando, por exemplo), a
  dona do módulo o derruba no tick seguinte. Mesas em chunk ainda não carregado
  nunca contam como ausentes.
- **CC:Tweaked:** cada mesa continua sendo um peripheral com o próprio grid 3×3
  (módulos ancorados nela). `setMuted`, `testPanel`, `applyBasicSetup` e
  `setTestSignal` agem sobre o painel inteiro.

## Gauge Module

O módulo `gauge` é uma barra iluminada 2×1 (ou 1×2 girado) que mostra uma fonte
de sistemas da rede da mesa: um nome de System Probe (soma os probes com esse
nome), um Stressometer ou um Speedometer do Create, ou `Auto`. Cor latão, âmbar
em caution e vermelha em warning; traços sem dados. Clique direito abre a escolha
da fonte, salva no módulo. Monta em qualquer face, rotação e célula onde caiba,
como os outros módulos. Detalhes em [aircraft-systems.md](aircraft-systems.md).

## Aural Warning Module

O módulo `aural_warning` (1×1) é o alto-falante do cockpit: fala os alertas em
voz de rádio. A lógica (o que falar, quando e em que ordem) roda no
[Avionics Computer](avionics-computer.md#callouts-de-voz); o módulo só escolhe o
que ouvir e de onde sai o som. Sem Avionics Computer na rede ele não fala; sem
Radar Altimeter não há callouts de altura nem minimums.

Clique direito ou Shift + clique direito abre a configuração (as escolhas
aplicam na hora e ficam salvas no módulo; um save da v0.5 sem esses dados abre
com os padrões):

| Ajuste | Padrão | Faixa |
| --- | --- | --- |
| Volume | 100% | 0–100%, passo 10 (0 = o módulo nunca fala nem é eleito) |
| Alcance | 24 blocos | 8–64, passo 4 (ganho cai linear até o alcance, medido da posição do jogador no mundo) |
| Callouts de altura | 50, 40, 30, 20, 10 | cada marca de `100, 50, 40, 30, 20, 10, 5` liga/desliga |
| Minimums | 0 (desligado) | 0–100 blocos AGL, passo 5; ou **seguir um Dial Knob** em modo Minimums no mesmo painel (o primeiro, em ordem de painel); sem dial, vale o valor digitado; `setMinimums` pelo Lua |
| GPWS | ligado | PULL UP, TERRAIN, TOO LOW, SINK RATE, DON'T SINK |
| Bank Angle | ligado | BANK ANGLE |
| Systems | só chime | chime de Master Caution a cada alerta Systems novo, ou desligado |

- **Um falante por rede.** Com vários módulos na mesma rede só um fala: o mais
  perto do Avionics Computer (distância no mundo); empate vai para a mesa de
  menor posição de bloco e depois para o módulo mais acima/à esquerda. Módulos
  com volume 0 ficam fora. A tela mostra `falando` ou `em espera`.
- **Silêncio do painel** (Pushbutton, lâmpada acesa, Lua) cala os alertas GPWS
  no módulo que fala, mas não o PULL UP (veja
  `calloutSilenceMutesPullUp` em [configuration.md](configuration.md)). Altura,
  minimums e chime continuam. O silêncio acaba como o do buzzer (ver
  [Indicações](#indicações)): 10 s sem alertas, um alerta GPWS mais grave ou um
  alerta Systems novo.
- O botão **Testar voz** fala "MINIMUMS" só neste módulo, fora da fila.
- Modelo por montagem, como o Attitude Indicator: na mesa de chão, uma caixa de
  latão em pé com a grade voltada para o piloto; na parede e no teto, a mesma
  caixa deitada, com a grade olhando para fora. O LED da faixa da frente acende
  enquanto o módulo fala ([fonte visual](../blockbench/aural-warning-module-1x1/README.md)).
  Sem acabamentos por enquanto (sem botão Modelo).
- Áudio: um `SoundEvent` por callout, hoje com sons vanilla provisórios; como
  gravar e instalar as vozes em [callout-audio.md](callout-audio.md).

## Navigation Display: terreno (TAWS)

A página `ARC` do Navigation Display (Heading Up ou North Up) pode mostrar o terreno
sob o mapa, como o TAWS de um avião real, que usa uma base de dados de terreno em
vez de radar. Aqui a base é o mapa de alturas (`MOTION_BLOCKING`) dos chunks que o
cliente já tem carregados: nada é calculado no servidor nem enviado pela rede além
de três bits por display.

- **Requisito:** um Terrain Scanner na rede de cabos da aeronave da mesa. Sem
  scanner, a opção fica desabilitada com uma dica; com o simples, o mapa sai com
  metade da resolução (24 células por lado; 48 com o Advanced).
- **Cores** pela folga em relação à altura da mesa: **vermelho** no nível ou acima,
  **âmbar** a menos de 20 blocos abaixo, **verde** a menos de 50 abaixo (pontilhado
  mais esparso); mais baixo que isso ou sem chunk carregado, sem cor. Cada célula
  usa a coluna mais alta das amostras dentro dela (no máximo a cada 2 blocos), para
  um pico estreito não sumir entre amostras.
- O cliente refaz a grade 4 vezes por segundo só para displays com o terreno ligado
  (ou em alerta), com um teto de 24 000 leituras por grade; entre uma grade e outra
  o mapa só gira e desliza com a aeronave. Chunks não são carregados: o mapa cobre
  o que está ao alcance de renderização.
- **Escala 125** blocos (nova, a menor): escalas 125 / 250 / 500 / 1000 / 2000.
- **Alerta:** com `TERRAIN` ou `PULL UP` ativos no Avionics Computer da rede e um
  scanner presente, o display mostra o mapa mesmo desligado, vai para `ARC` na
  escala 125 e pisca o bezel em vermelho. Isso é só visual: a página e a escala
  salvas voltam quando o alerta acaba.
- **Controles:** `Terreno (TAWS)` na tela do display; a ação `ND terrain (TAWS)` do
  Pushbutton, que liga o terreno de todos os NDs do painel (ou desliga, se todos já
  estão ligados); e `setNavTerrain` no CC:Tweaked.

## Create Display Link

Um **Display Link** encostado na mesa escreve a navegação do **FMS** do painel
(destino, distância e rumo) em placas, Display Boards e Nixie Tubes. Com o link na
mão, o clique na mesa coloca o bloco em vez de acionar o módulo embaixo. Textos,
opções e estados em [display-link.md](display-link.md).

## CC:Tweaked

Conecte um computador ou modem cabeado diretamente à mesa. O tipo de peripheral
é `modular_table`, exposto nas seis faces. A mesa também pode ser ligada à
rede de aviônicos; `getNetworkSignals()` consulta canais publicados por
endpoints na rede física completa, sem carregar chunks. Os sinais de módulos
virtuais incluem `module_column` e `module_row` para distinguir módulos no mesmo
endpoint.

As coordenadas Lua são **1-based**, de 1 a 3. Colunas seguem o eixo horizontal
local da face e linhas seguem seu eixo vertical local. A origem permanece
consistente com o grid e a orientação da base.

| Método | Retorno |
| --- | --- |
| `getGridSize()` | `{columns = 3, rows = 3}` |
| `getModules()` | Lista dos módulos instalados |
| `getSlot(column, row)` | Estado da célula e, se ocupada, descrição do módulo |
| `canFit(column, row, width, height)` | Se o footprint cabe e está livre |
| `configureModule(column, row, channel, threshold)` | Configura uma lâmpada para sinais de teste locais (compatibilidade Lua) |
| `getAvailableChannels()` | Lista `gpws.any`, os sete canais do GPWS e `mode.low_altitude` |
| `setIndication(column, row, indication)` | Escolhe a indicação: `warning`, `caution`, `inop`, `redstone_link`, `lua`, `function:<canal>` ou `low_altitude` (buzzer: `caution` ou `warning`) |
| `getIndications(moduleType)` | Indicações oferecidas para `lamp` ou `buzzer`, incluindo `probe:<nome>` dos System Probes da rede |
| `setLampState(column, row, lit [, color [, blink [, intensity]]])` | Controla uma lâmpada em modo `lua`: cor (`amber`/`red`), pisca (`solid`/`slow`/`fast`) e brilho (`0..15`). Lança erro se a lâmpada não estiver em modo `lua` |
| `clearLampState(column, row)` | Desliga a lâmpada em modo `lua` e restaura o estado inicial |
| `getLampState(column, row)` | Retorna `{lit, color, blink, intensity, indication}` da lâmpada instalada na célula |
| `getInputs()` | Lista os controles físicos (`switch`, `button`, `dial`) com `{type, column, row, mode, state/value, maxSteps?}` |
| `getInputState(column, row)` | Retorna `boolean` (`switch`/`button`) ou `number` (`dial`) do controle instalado na célula |
| `configureAlertModule(column, row, source, channel, minimumSeverity)` | Forma antiga: lâmpada ou buzzer por canal e severidade; source é `gpws` ou `test`, severidade `advisory`, `caution` ou `warning` |
| `setBuzzerVolume(column, row, percent)` | Define volume e alcance do buzzer, de 0 a 100 |
| `getCalloutConfig()` | Configuração do primeiro Aural Warning Module do painel: `{column, row, volume, range, marks, minimums, minimumsSet, minimumsSource ("set"/"dial"), gpws, bankAngle, systems ("chime"/"off")}`; `minimums` é a altura em uso. `nil` sem módulo |
| `setMinimums(blocks)` | Define os minimums (0–100 blocos, 0 desliga) de todos os Aural Warning Modules do painel e para de seguir o dial; retorna quantos módulos aceitaram |
| `applyBasicSetup()` | Volta todas as lâmpadas e buzzers para a indicação padrão (Atenção GPWS); retorna quantos módulos configurou |
| `testPanel()` | Acende lâmpadas e exercita buzzers por 3 segundos |
| `setMuted(muted)` | Silencia/reativa os buzzers da mesa sem desligar lâmpadas |
| `getPanelStatus()` | Retorna `status` do computador (`ok`, `inop`, `no_gpws` ou o estado da rede), rede, mute e contagem de módulos ativos |
| `setTestSignal(channel, value)` | Define o valor simulado do canal |
| `getPanelTilt()` | Inclinação do painel pela junta esférica: `{x, y, angle, max}` em graus (`x` vira a face para a direita, `y` para cima, vista de frente) |
| `setPanelTilt(x, y)` | Inclina o painel inteiro (passos de 5°, animado); retorna `true`, ou `false` e o motivo: `no_holder`, `resting`, `too_steep`, `rods`, `blocked` ou `unloaded` |
| `getOutputs()` | Lista módulos, sinal recebido e estado ativo |
| `getAttitudeDisplayMode(column, row)` | `auto`, `day` ou `night` do Attitude Indicator (2×2 ou 3×3) que cobre a célula; erro se não houver |
| `setAttitudeDisplayMode(column, row, mode)` | Escolhe `auto`, `day` ou `night` (sem diferenciar maiúsculas); retorna `false` se já estava assim |
| `getNavDisplay(column, row)` | Navigation Display (2×2 ou 3×3) que cobre a célula: `mode` (`rose`/`arc`), `range`, `orientation`, `cdiScale`, `display`, `status`, `fms` e, quando conhecidos, `heading`, `waypoint`, `distance`, `bearing`, `eta` (s), `crossTrack` (blocos, positivo à direita do `course`) e `groundSpeed`; também `terrain` (boolean), `terrainSource` (`none`/`basic`/`advanced`) e `terrainAlert` (`none`/`caution`/`warning`); leituras desconhecidas ficam fora da tabela; erro se não houver display |
| `setNavMode(column, row, mode)` | Escolhe `rose` ou `arc`; retorna `false` se já estava assim |
| `setNavRange(column, row, blocks)` | Escolhe a escala do mapa: 125, 250, 500, 1000 ou 2000 blocos; retorna `false` se já estava assim |
| `setNavTerrain(column, row, on)` | Liga ou desliga o mapa de terreno (TAWS); retorna `false` se já estava assim. Ligar sem scanner é aceito, mas nada aparece até haver um |
| `setLampTestIntensity(column, row, level)` | Sobreposição visual temporária 0–15 para uma lâmpada 1×1 ou 2×1 |
| `clearLampTestIntensity(column, row)` | Remove a sobreposição e restaura o estado do sinal/threshold |
| `getFmsWaypoints(column, row)` | Lista waypoints com UUID, nome, dimensão, coordenadas e seleção |
| `createWaypoint(column, row, name, x, y, z)` | Cria waypoint na dimensão atual |
| `updateWaypoint(column, row, id, name, x, y, z)` | Edita nome e coordenadas de um waypoint |
| `deleteWaypoint(column, row, id)` | Exclui waypoint e limpa o destino se necessário |
| `selectWaypoint(column, row, id)` / `clearWaypointSelection(column, row)` | Seleciona ou limpa o destino ativo |
| `getFmsSignals(column, row)` | Lê os canais do módulo indicado |
| `getNetworkSignals()` | Lê canais tipados de endpoints na rede de aviônicos conectada ao painel (um cabo em qualquer mesa unida, ou no Table Holder sob uma delas, serve); `x`, `y`, `z` são relativos a esta mesa |

Módulos também incluem `source`, `alertChannel`, `minimumSeverity`, `buzzerVolume` e `variant` (id do visual, `default` no padrão; somente leitura, ver [módulos: variantes](module-variants.md)) na descrição e em `getOutputs()`; `getOutputs()` traz ainda `indication` e, nas lâmpadas, `color` (`red` ou `amber`). `signal` continua representando o sinal numérico local anterior; `severity` informa a severidade GPWS ativa. Módulo: `{occupied = true, type = "lamp", column = 1, row = 1, width = 1, height = 1, channel = "test", threshold = 0.5, source = "gpws", alertChannel = "gpws.any", minimumSeverity = 2, buzzerVolume = 100}`.
Uma célula livre retorna `{occupied = false, column = ..., row = ...}`.
Coordenadas ou dimensões fora de 1–3 geram erro Lua; um footprint válido que
ultrapasse a borda retorna `false`. `canFit` só consulta: não instala módulos.
Instalação e remoção são físicas. Métodos executam na thread principal.

Os métodos de intensidade funcionam com lâmpadas 1×1 e 2×1 e são apenas para teste visual: não alteram sinais,
thresholds ou dados persistidos da mesa. A luz de bloco da mesa acompanha o nível de teste.
O programa [lamp-emission-test.lua](examples/lamp-emission-test.lua) percorre
cada lâmpada instalada nos níveis 0 a 15, com meio segundo por nível.

O buzzer e o FMS também aparecem em `getModules()` e `getSlot()`. O FMS tem
footprint 2×3; seus métodos Lua validam que a célula inicial aponta para o FMS.
O canal `waypoint_selected` retorna uma leitura booleana `VALID`, verdadeira
quando existe um alvo escolhido. `distance_to_waypoint` retorna distância
horizontal X/Z em blocos; sem alvo ou em outra dimensão, seu estado é
`unavailable`. A distância usa a pose lógica/global do Sable sublevel. Eventos
`modular_table_fms_waypoint_changed` e `modular_table_fms_signal_changed`
notificam alterações confirmadas no servidor e atualizações do canal.

O `fms_navigator` (FMS Compass) é vinculado ao módulo exato pelo botão
**Link compass** da tela do FMS, que usa a primeira bússola do inventário; o item
não é consumido. Se ela já aponta para outro FMS, o botão vira **Relink to this
FMS** e o clique vale como confirmação. Na Navigation Table do Aeronautics, ele
segue o waypoint ativo no mesmo mundo: sem limite na mesma contraption e até 256
blocos fora dela. Sem FMS/target compatível, não fornece um
alvo; não carrega chunks. A API do FMS não injeta alertas no GPWS.

As coordenadas de waypoint são salvas em blocos inteiros. Valores fracionários,
incluindo os recebidos pela API Lua, são convertidos para o bloco que contém a
posição (floor, também para coordenadas negativas); waypoints fracionários de
saves antigos são normalizados ao serem carregados.

```lua
local tablePeripheral = assert(peripheral.find("modular_table"))
local waypoints = tablePeripheral.getFmsWaypoints(1, 1)
local signals = tablePeripheral.getFmsSignals(1, 1)
local connected = tablePeripheral.getNetworkSignals()
print(textutils.serialize(waypoints))
print(textutils.serialize(signals))
print(textutils.serialize(connected))
```

As indicações são gravadas nos mesmos campos de antes (`source`,
`alertChannel`, `minimumSeverity`), então saves e scripts antigos continuam
valendo: Alerta GPWS = `gpws.any` ≥ 3, Atenção GPWS = `gpws.any` ≥ 2, GPWS INOP =
`gpws.sensor_fail`, função específica = `gpws.<canal>` ≥ 2. O `gpws.any` combina
os alertas ativos; se mais de um computador estiver conectado, prevalece a maior
severidade por canal. `Advisory`, `Caution` e `Warning` correspondem a 1, 2 e 3.
Envelopes de voo ficam no computador; o painel só escolhe a indicação.

O estado dos alertas é enviado ao cliente junto com a mesa (antes não era, e as
lâmpadas ligadas ao GPWS não acendiam para o jogador). Ele não é salvo em disco.

Sinais de teste locais continuam disponíveis só para scripts: `configureModule` em
uma lâmpada ou `configureAlertModule(..., "test", ...)` selecionam essa fonte, e a
tela mostra "Sinal de teste (Lua)".

Cada buzzer toca a partir da posição espacial do módulo. A posição da mesa é
transformada pela pose lógica do Sable; distância e ouvintes são calculados no
mundo global, para jogadores a bordo ou fora do avião. O mute cobre os alertas
atuais; alerta novo ou escalada reativa o som. Teste e mute não são persistidos.

Eventos de estado e atuação: `modular_table_alert_outputs_changed` para atuação e
`modular_table_panel_state_changed` para mute/teste. Eventos dos módulos de input:
- `modular_table_switch_toggled(side, column, row, state)`
- `modular_table_button_pressed(side, column, row)`
- `modular_table_dial_changed(side, column, row, value, maxSteps)` (dispara apenas quando o valor ou número de passos muda de fato)

Veja o exemplo completo em [interactive-cockpit.lua](examples/interactive-cockpit.lua). Eventos existentes de
alterações, sinais de teste e FMS permanecem disponíveis.

Evento `modular_table_changed`: nome do peripheral, ação (`placed`, `removed`
ou `configured`) e descrição do módulo. Evento `modular_table_signal_changed`:
nome do peripheral, canal e valor. Só são emitidos após alterações confirmadas
no servidor; carregamento e sincronização não geram eventos.

```lua
local tablePeripheral = assert(peripheral.find("modular_table"), "Mesa não encontrada")
print(textutils.serialize(tablePeripheral.getGridSize()))
print(textutils.serialize(tablePeripheral.getModules()))
print("Cabe FMS 2x3:", tablePeripheral.canFit(1, 0, 2, 3))
tablePeripheral.configureModule(1, 1, "terrain", 30)
tablePeripheral.setTestSignal("terrain", 42)
print(textutils.serialize(tablePeripheral.getOutputs()))

while true do
    local _, name, action, module = os.pullEvent("modular_table_changed")
    print(name, action, module.type, module.column, module.row)
end
```

O sinal de teste é numérico e local à mesa: o módulo fica ativo quando
`signal >= threshold`. Valores e configuração persistem após salvar e reabrir o
mundo. Esses sinais não representam leituras da rede de aviônicos nem
alertas GPWS. Os canais do FMS continuam publicados separadamente pelos
endpoints da mesa.

## Validação

Testes automatizados cobrem também roteamento por severidade, defaults, limites
de volume/alcance e compatibilidade de sinais locais. Ainda falta validar no
jogo o som espacial em voo/sublevels, instalação/remoção, conexão Lua real e
interação com múltiplos jogadores.
