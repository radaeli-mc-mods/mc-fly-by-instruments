# Plano: fluxos no I/O Manager (editor de nodes)

> **Status:** F0 a F16 implementadas, com a R-UI Lib `0.17.0` (F1–F4 saíram na `0.16.0`). Da F17 estão prontos o dono
> `AUTOPILOT`, o mapa de eixos, os sinais alternados e a intervenção do piloto (`io.axis`); a 17.5 (nodes de modo e alvo)
> espera o bloco do autopilot existir. Como usar: [io-flow.md](io-flow.md). O que falta conferir em jogo está na seção 11.
>
> O contexto de cada sensor, de cada bloco da I/O Port, de cada node e de cada gatilho está no
> [catálogo](io-flow-catalog.md). Planos que este toca: [I/O Port](io-plan.md), [autopilot](autopilot-plan.md),
> [v0.6](v0.6-implementation-plan.md), [guia visual](visual-design-guide.md) §12.

## 0. Resumo

O I/O Manager ganha um editor de nodes no estilo do **n8n**. O jogador puxa sensores e I/O Ports da rede para uma tela com
grade, liga saídas a entradas e aperta **Aplicar**. O servidor roda o fluxo e comanda as portas.

Por baixo, três camadas não sabem que existe um editor: **o que há na rede e o que cada coisa mede**, **o que cada bloco
aceita e quem está no comando**, e **a hora de rodar**. O autopilot da v0.7 usa as mesmas três, sem nodes.

**O MVP está pronto quando estas duas cenas funcionam, em voo, depois de sair e voltar ao mundo:**

1. Um System Probe num tanque → **Remapear** (0–100% para 0–15) → I/O Port num Nixie Tube, a cada 10 ticks.
2. Uma I/O Port num Throttle Lever → I/O Port num Hot Air Burner, a cada 2 ticks.

**Ordem:** mockup (F0) → R-UI Lib (F1–F4) → fundação, motor e Manager no mod (F5–F8) → editor e beta.9 (F9) → lógica, tempo,
gatilhos, mesa, comandos diretos, textos, organização e autopilot (F10–F17).

## 1. Decisões

### 1.1 As suas

**S** = resposta sua. **R** = você aceitou a recomendação.

| # | Assunto | Decisão | |
| :--- | :--- | :--- | :--- |
| 1 | Escalas diferentes | node Remapear no MVP, já preenchido com a faixa conhecida | R |
| 2 | Saídas | **MVP só com redstone; o plano deixa pronto o contexto de saída de cada bloco da I/O Port** | S |
| 3 | Fios | dois tipos, execução e dado; nada roda sem gatilho | R |
| 4 | Node da porta | um por porta, comandos à esquerda e leituras à direita, pode repetir na tela | R |
| 5 | Quem manda | um dono por saída; o autopilot engajado tira do fluxo e devolve; a tela sempre retoma | R |
| 6 | Fluxo parou | a porta volta ao valor seguro sozinha | R |
| 7 | Salvar | **botão Aplicar, com snapshots do rascunho não salvo**; exceção à §12 do guia | S |
| 8 | Versão | beta.9 (era beta.8, que saiu antes), à frente do que resta da beta.7 | R |
| 9 | Sensores | **todos os atuais no MVP, com 100% do contexto de cada um** | S |
| 10 | Controles da mesa e lâmpadas | segunda leva | R |
| 11 | System Probe | ganha id fixo, como a porta | R |
| 12 | Sem leitura | não envia comando; depois de alguns ticks, valor seguro | R |
| 13 | Frequência | portas usadas no fluxo são lidas na hora do gatilho | R |
| 14 | Textos | **aparecem já; o tradutor de cada caso vem em fase própria** | S |
| 15 | Bloco da porta trocado | pinos antigos ficam como "ausentes"; nada é apagado | R |
| 16 | Porta fora da rede | node ausente, dá para apontar para outra porta e religar o que for igual | R |
| 17 | Node aberto e compacto | aberto mostra as leituras principais e as ligadas, com "+ N leituras" para o resto; compacto, só o que está ligado (revisto no mockup) | S |
| 18 | Escolher a porta | nome, bloco e labels, com destaque no mundo | R |
| 19 | Renomear | permitido no editor (muda a decisão de 2026-12-26) | R |
| 20 | Porta nova na rede | aparece na paleta, não na tela | R |
| 21 | Aplicar liga a saída das portas usadas | sim, e lista quais | R |
| 22 | Montagem | **Physics Assembler não será manipulado**; os outros, bloqueados e liberados porta a porta | S/R |
| 23 | Fora da faixa e fração | limita, arredonda e avisa no node; Sim = 15 em sinal, 1 em número | R |
| 24 | Gatilho de tempo | 1–1200 ticks, vários por fluxo | R |
| 25 | Entre gatilhos | a saída segura o último valor | R |
| 26 | Próximos gatilhos | **todos os citados e os de cada sensor, como "AGL abaixo de"** | S |
| 27–31 | Lógica | Se divide a execução; Escolher divide o dado; senão-se cresce no mesmo node; comparações junto; espera ignora novo disparo; ciclos recusados na hora de ligar | R |
| 32–33 | Variáveis e divisão por zero | persistem por Manager; divisão por zero vira "sem leitura" com erro no node | R |
| 34–36 | Escala | formato aceita vários fluxos e vários Managers, tela do MVP mostra um; liga/desliga com retomada; limites na config do servidor | R |
| 37–39 | Autopilot e CC | bloco próprio; nodes dele depois; CC controla fluxos depois do MVP | R |
| 40 | Referência | **n8n** | S |
| 41–45 | Tela | escala própria, zoom em degraus, fios curvos, seção nova no guia, gestos do meio, roda e arraste | R |
| 46 | Adicionar node | **paleta lateral recolhível com busca e clique direito no vazio** | S |
| 47 | Configurar | **no node e no painel recolhível** | S |
| 48 | Grupos | moldura com título agora, subfluxo depois | R |
| 49 | Extras do MVP | desfazer, multisseleção, copiar e colar, grade, **minimapa e auto-organizar** | S |
| 50–53 | Uso | valores ao vivo só com a tela aberta; lista atual vira a aba Portas; um edita por vez; quebrar o Manager guarda o fluxo no item | R |
| 54–55 | Cópia e formato | schematic leva o fluxo funcionando; formato versionado desde já; exportar texto depois | R |
| 56 | R-UI Lib | editor genérico lá, só acréscimos; **o merge da PR publica, ao concluir a fase dela** | S |
| 57 | Validação | **posso abrir o Minecraft**; mockup clicável antes do Java | S/R |

### 1.2 As que saíram do detalhamento (confira estas)

| # | Decisão | Por quê |
| :--- | :--- | :--- |
| A | "Todos os sensores" = Radar Altimeter, os dois Terrain Scanners, ARU, System Probe, Velocity Sensor, Speedometer e Stressometer. Avionics Computer e FMS entram na F13 | os dois últimos publicam na rede, mas não medem nada; o ganho deles é o gatilho de alerta |
| B | A lista de contatos do scanner é lida por número ("contato 1 = o mais próximo") | entrega 100% dos dados sem inventar um tipo "lista" no MVP |
| C | Uma saída de execução vai para **um** destino. Soltar um segundo fio nela cria o node **Sequência**, que entra no MVP | com dois destinos, a ordem seria invisível |
| D | Já no MVP, a saída de redstone tem o nome e o tipo do bloco: "Desacoplar" no Clutch, "Força" no burner | é a parte barata do contexto de saída e já deixa cada bloco com sentido |
| E | Se sem leitura não segue por nenhum lado; uma saída "sem leitura" opcional trata o caso | ir para o "senão" esconderia um sensor quebrado |
| F | Ao largar a porta, uma configuração alterada (RPM alvo, por exemplo) volta ao valor de antes | "valor seguro" não faz sentido para uma configuração |
| G | Entre computadores do CC continua valendo o último que escreveu; contra um fluxo, o computador é recusado e recebe o motivo | não muda script existente e segue a decisão 5 |
| H | Duas cópias com o mesmo id são separadas pela posição em relação ao Manager; nenhum id é trocado sozinho | trocar o id quebraria o fluxo da outra aeronave |

## 2. Vocabulário

| Termo | Significado |
| :--- | :--- |
| Dispositivo | qualquer coisa da rede que o fluxo lê ou comanda: sensor, sonda, I/O Port |
| Leitura, comando | um valor que o dispositivo mede; uma coisa que ele aceita |
| Contexto | a lista de leituras e comandos que um dispositivo oferece **agora** |
| Pino | ponto de ligação de um node |
| Rascunho, aplicado | o que está na tela; o que está rodando |
| Dono, prazo | quem comanda uma saída; por quantos ticks isso vale sem renovar |

## 3. Arquitetura

### 3.1 Camadas

```
                 ┌───────────────────┐      ┌──────────────────────┐
                 │  Fluxo (I/O Mgr)  │      │  Autopilot (v0.7)    │
                 │  grafo → plano    │      │  leis e PID, 20 Hz   │
                 └─────────┬─────────┘      └──────────┬───────────┘
                           │        mesma API          │
   ┌───────────────────────┴───────────────────────────┴──────────────────────┐
   │ 3 Hora de rodar   tick do servidor, foto das leituras no início do tick   │
   │ 2 Comandos        CommandSpec, dono, prazo, valor seguro, arredondamento  │
   │ 1 Dispositivos    DeviceDirectory, ChannelSpec, id fixo, amostra na hora  │
   └───────────────────────────────────┬──────────────────────────────────────┘
                                       │
              I/O Port · sensores do mod · sensores do Create e do Simulated
```

| Pacote (`com.radaeli.aeronauticsflybyinstruments`) | Conteúdo | Pode depender de |
| :--- | :--- | :--- |
| `io.device` | dispositivos, descrições de leitura, ids | rede, `io.catalog` |
| `io.command` | comandos, dono, prazo, arbitragem | `io.device` |
| `io.flow` | documento, validação, compilação, execução | os dois acima |
| `client.flow` | tela do editor | `io.flow`, R-UI Lib |

Um teste de arquitetura impede `io.device` e `io.command` de importar `io.flow`. É o que garante que o autopilot os use sem
carregar o editor junto.

### 3.2 Camada 1: dispositivos e contexto

```java
enum ValueType { NUMBER, BOOL, OPTION, TEXT }
record ChannelSpec(String id, ValueType type, String unit, @Nullable ValueRange range, List<String> options) {}
interface DeviceAdapter {
    List<ChannelSpec> reads(DeviceContext context);        // o que mede
    List<CommandSpec> commands(DeviceContext context);     // o que aceita
    DeviceSample sample(DeviceContext context);            // os valores agora
}
```

- **O contexto da I/O Port já está quase pronto.** Os leitores atuais (`io/catalog/*Readers`) declaram canal, unidade e tipo ao
  chamar `IoSink.number/flag/text`. Um segundo modo do `IoSink`, que **anota a chamada sem buscar o valor**, devolve a lista
  de pinos do bloco, inclusive quando o valor está vazio. Nenhum leitor é reescrito.
- **Faixas** vêm do `IoRanges` atual, com o que faltar numa tabela única. São elas que preenchem o Remapear.
- **Cada sensor** ganha um adaptador que lê direto do block entity. Os canais já publicados na rede não mudam, então EICAS,
  Gauge e CC continuam iguais.
- **Diretório:** `DeviceDirectory.of(level, origem)` lista os dispositivos da rede do Manager, refeito quando a rede muda.
- **Rede incompleta:** hoje um chunk vizinho não carregado esvazia a lista inteira. O diretório segura a última lista boa por
  40 ticks, só com os blocos ainda carregados, antes de declarar tudo ausente.
- **Amostra na hora:** ao disparar um gatilho, os dispositivos que aquele caminho usa são lidos **uma vez** e congelados. Todos
  os nodes do disparo enxergam os mesmos valores.

### 3.3 Identidade

| Dispositivo | Id |
| :--- | :--- |
| I/O Port | o `PortId` que já existe |
| Todos os outros, inclusive os do Create e do Simulated | um UUID num *data attachment* do NeoForge, criado quando o bloco entra num diretório pela primeira vez |

- O NeoForge grava attachments dentro do `saveAdditional` do block entity, e o `SmartBlockEntity` do Create chama esse método
  tanto no salvamento comum (`write`) quanto no de schematic (`writeSafe`). Visto no código das duas versões; falta o teste
  em jogo da montagem em sublevel (F5.13).
- A referência gravada no fluxo é **id + posição relativa ao Manager**. A busca é só na rede do Manager, então duas aeronaves
  iguais não se confundem. Se as duas se acoplarem, a posição desempata; se ainda houver dúvida, o node pede para escolher.
- A posição é regravada sempre que o id for único, o que cobre schematics giradas ou espelhadas.
- **Achado:** o Create só leva os dados de um bloco num schematic de survival se ele estiver na tag `create:safe_nbt` (ou
  implementar a interface dele). Nenhum bloco do mod estava, e a I/O Port perdia nome, labels e id. Corrigido na F5: a tag
  cobre o Manager e os sensores; a porta e a System Probe usam a interface, porque a tag copiaria também os fios, e cortar
  um fio copiado devolveria Avionics Wire que ninguém pagou.

### 3.4 Camada 2: comandos, dono e prazo

```java
enum CommandKind { HOLD, SETTING, EVENT }        // manter, definir, disparar
record CommandSpec(String id, CommandKind kind, ValueType type, String unit, @Nullable ValueRange range,
                   List<String> options, boolean locked) {}
record CommandOwner(Kind kind, UUID id, String name) {   // SCREEN, AUTOPILOT, FLOW, COMPUTER
}
```

O `OutputArbiter` substitui o inteiro `claimer` da porta e decide sozinho, em código puro e testável:

| Quem pede ↓ / quem tem → | Ninguém | Computador | Fluxo | Autopilot | Tela (assumida) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Computador | assume | assume (último vence) | recusado | recusado | recusado |
| Fluxo | assume | recusado | recusado se for outro | recusado, espera | recusado, espera |
| Autopilot engajado | assume | assume | assume, devolve ao sair | recusado se for outro | recusado, desconecta |
| Tela | assume | assume | assume | assume | — |

- **"Tela (assumida)"** é o botão **Assumir** na tela da porta. O valor fixo que a tela já tem hoje não é um dono: continua
  sendo o que a porta emite quando ninguém comanda, e um programa segue passando por cima dele.
- **Prazo:** fluxo e autopilot renovam a cada tick; sem renovação por **10 ticks**, a porta vai ao valor seguro. Isso cobre
  Manager quebrado, cabo cortado, chunk descarregado e fluxo desligado sem tratar cada caso. O computador fica como hoje: vale
  até se desconectar.
- **"Espera":** o node mostra quem está no comando e volta a enviar sozinho quando a saída é liberada.
- **Valor:** o comando viaja como número com casas decimais. Só o último passo arredonda para 0–15. O autopilot troca esse
  passo pelo *dithering* previsto no plano dele, sem mexer no resto.
- **Escrever só na mudança:** vale para todos. No Throttle Lever é obrigatório, porque cada escrita toca um som e envia pacote.
- **Contexto de saída:** no MVP o único transporte é o redstone, com nome e tipo por bloco (`RedstoneMeaning`). Os comandos
  diretos da F14 entram na mesma lista, e o fluxo salvo não muda de formato.

### 3.5 Camada 3 e motor do fluxo

```
documento ──valida──► problemas ──► compila ──► plano ──► roda no tick
  (JSON/NBT)          bloqueiam ou avisam       imutável     no Manager
```

Um disparo, no tick do servidor:

1. O gatilho vence. Vários no mesmo tick rodam na ordem da lista de gatilhos, sempre a mesma.
2. As leituras que o caminho usa são amostradas e congeladas.
3. A execução segue o fio de execução. Cada node pede os dados de que precisa; cada conta é feita uma vez por disparo.
4. Cada comando passa pela conversão, pela faixa e pelo árbitro.
5. O trajeto e os valores ficam guardados para quem estiver com a tela aberta.

Regras:

- **Falha não derruba o jogo.** Exceção em leitor ou comando vira erro no node, e o fluxo segue.
- **Sem leitura** por 20 ticks seguidos num comando: a saída vai ao valor seguro até a leitura voltar.
- **Limites** (config do servidor): `flowMaxNodes` 128 (1–512) e `flowMaxStepsPerTick` 512 por Manager. Passou do limite, o
  disparo para ali e o Manager mostra o erro.
- **Dois caminhos escrevendo na mesma saída** é permitido (vale o último) e gera aviso no editor.

### 3.6 Documento

```json
{ "format": 1, "flows": [ {
  "id": "…", "name": "Combustível no painel", "enabled": true,
  "nodes": [
    { "id": 1, "type": "fbi:interval", "x": 0, "y": 0, "params": { "ticks": 10 } },
    { "id": 2, "type": "fbi:system_probe", "x": 0, "y": 160,
      "device": { "id": "…", "offset": [3, 0, -2], "name": "Fuel" } },
    { "id": 3, "type": "fbi:remap", "x": 260, "y": 160, "params": { "inMax": 100, "outMax": 15 } },
    { "id": 4, "type": "fbi:io_port", "x": 520, "y": 0, "device": { "…": "…" }, "seen": ["redstone:number"] } ],
  "wires":  [ { "from": [1, "then"], "to": [4, "run"] }, { "from": [2, "percent"], "to": [3, "value"] },
              { "from": [3, "result"], "to": [4, "redstone"] } ],
  "frames": [ { "id": 1, "title": "Painel", "x": -16, "y": -24, "w": 760, "h": 300 } ] } ] }
```

- Pinos são citados **pelo nome**, nunca pela posição: acrescentar um pino não quebra fluxo salvo.
- `seen` guarda os pinos usados e o tipo de cada um. É o que desenha os pinos "ausentes" quando o bloco some ou é trocado.
- Node de tipo desconhecido (fluxo de versão mais nova) é preservado e mostrado apagado, nunca descartado.
- Mudança de formato passa por `FlowMigrations`, com arquivos de exemplo de cada versão guardados nos testes para sempre.

### 3.7 Rascunho, snapshots e Aplicar

| Momento | O que acontece |
| :--- | :--- |
| Editar | muda só o rascunho; o que está rodando não é tocado |
| 1 s sem mexer, ou ao fechar a tela | o rascunho é salvo no Manager, no servidor |
| **Snapshot do rascunho** | ao abrir com alterações pendentes, a cada 5 minutos de edição, antes de Descartar e antes de Restaurar |
| **Aplicar** | valida, guarda a versão, troca no começo do tick seguinte. Saída que continua em uso não passa pelo valor seguro; a que saiu vai para ele. Variáveis ficam; esperas pendentes são descartadas |
| Descartar | o rascunho volta ao que está rodando |
| Restaurar | um item do histórico volta **para o rascunho**, nunca direto para a execução |

O histórico guarda as 5 últimas cópias de rascunho e as 3 últimas versões aplicadas, com data, jogador e número de nodes.
Fica no Manager, fora dos pacotes de sincronização comuns, e **não** vai para o item (só o aplicado e o rascunho vão).

### 3.8 Rede entre cliente e servidor

| Pacote | Sentido | Conteúdo |
| :--- | :--- | :--- |
| `FlowOpen` | S→C | documento aplicado, rascunho, diretório com contextos, quem está editando |
| `FlowEditLease` | C→S e S→C | pedir, renovar e soltar a edição (cai sozinha em 15 s) |
| `FlowDraftSave` | C→S | rascunho inteiro, com número de revisão |
| `FlowApply`, `FlowResult` | C→S, S→C | aplicar uma revisão; aceito ou lista de problemas, e portas que tiveram a saída ligada |
| `FlowRestore`, `FlowSetEnabled` | C→S | histórico; ligar e desligar |
| `FlowDirectory` | S→C | mudança nos dispositivos ou no contexto de uma porta |
| `FlowLive` | S→C | valores e fios percorridos, só o que mudou, no máximo 5 por segundo, só para quem está com a tela aberta |

O servidor revalida tudo: alcance do jogador (`PanelSpatial.canReach`), dono da edição, tamanho e o próprio grafo. O cliente
nunca informa valores nem quais comandos existem. O limite do pacote do Minecraft (32 KiB) não é problema: o NeoForge divide
os maiores nos dois sentidos.

## 4. Editor

### 4.1 O que vem do n8n e o que é diferente

| Do n8n | Aqui |
| :--- | :--- |
| Cards sobre grade pontilhada, fios curvos | igual |
| `+` na ponta livre de um node abre o buscador | igual, já filtrado pelo que encaixa |
| `+` e lixeira ao passar o mouse no meio de um fio | igual |
| Buscador de nodes pelo teclado | igual, também pelo clique direito no vazio (decisão 46) |
| Caminho executado acende, com o valor em cada passo | igual, ao vivo |
| Painel de detalhes | recolhível à direita; o essencial também se edita no node |
| Tidy up, minimapa, notas | igual, mais molduras |
| **Um só tipo de fio, com os dados junto da execução** | **diferente:** execução e dado são fios separados, como nos Blueprints, porque um fluxo de voo lê muitos valores e age em poucos momentos |

### 4.2 Tela

```
┌ ● I/O Manager ─ Combustível no painel ──────────── 6 dispositivos ─┐
│ [ Fluxo ] [ Portas ]     Ligado ▣      ● 4 alterações   Descartar  [ Aplicar ] │
├───────────────┬────────────────────────────────────────┬───────────┤
│ buscar…     ‹ │  ·   ·   ·   ·   ·   ·   ·   ·   ·   · │ ›  NODE   │
│ GATILHOS      │  ┌ A cada 10 ticks ┐      ┌ Nixie ───┐ │ Nome      │
│  A cada X     │  │                 ▶━━━━━━▶          ▶ │ Porta     │
│ DISPOSITIVOS  │  └─────────────────┘   ╭─● Valor  14 │ │ Valor…    │
│  ● Fuel       │  ┌ Fuel ───────────┐   │ └──────────┘ │ ───────── │
│  ● Nixie      │  │ Nível  92,4 %   ●─╮ │              │ PROBLEMAS │
│  ○ Altímetro  │  └─────────────────┘ │ │  ┌ minimapa ┐│ HISTÓRICO │
│ ORGANIZAÇÃO   │      ┌ Remapear ───┐ │ │  │  ▪ ▪  ▫  ││           │
│  Moldura      │      ● 0–100 → 0–15 ●──╯  └──────────┘│           │
└───────────────┴────────────────────────────────────────┴───────────┘
```

- **Escala:** a tela segue a escala da interface do jogo e só diminui quando não caberiam 600×320 unidades na janela
  (`UiScreen.guiScaleWithRoom`). A primeira versão escolhia a escala pela janela e ficou minúscula no seu teste.
- **Paleta:** dispositivos com ponto de status; os que ainda não estão na tela vêm primeiro. Arrastar ou clicar adiciona.
- **Painel direito:** abas **Node**, **Problemas** e **Histórico**. Clicar num problema leva ao node.
- **Tela vazia:** três exemplos prontos para inserir ("Mostrar um tanque num Nixie", por exemplo).

### 4.3 Anatomia do node

```
        ┌───────────────────────────────────┐
        │ ▦  Burner principal            ●  │  ícone da categoria, nome, status
   ▶────┤    Hot Air Burner              ├────▶  execução: sempre no topo
        ├───────────────────────────────────┤
   ●────┤ Força         [ 11 ]              │  comandos: entram pela esquerda
        │                   Balão  812 m³   ├────●  leituras: saem pela direita
        │                   Força      11   ├────○  círculo vazio = não ligado
        ├───────────────────────────────────┤
        │ ⚠ Comandada pela tela da porta    │  rodapé só quando há aviso
        └───────────────────────────────────┘
```

**Regras de leitura, sem exceção:** entra pela esquerda, sai pela direita, execução sempre na primeira linha, dado sempre
abaixo dela, o valor atual ao lado do pino.

Forma **e** cor dizem o tipo, para não depender só de cor. As cores aprovadas são as do
[mockup](mockups/io-flow/README.md), que trocou estas porque execução, opção e texto se confundiam:

| Tipo | Forma | Fio | Primeira proposta |
| :--- | :--- | :--- | :--- |
| Execução | seta | grosso | latão `#F7CB6C` |
| Número | círculo | fino | gema azul, clareada para o fundo escuro |
| Sim/Não | losango | fino | cobre `#D67B5B` |
| Opção | hexágono | fino | lona `#CEC4B5` |
| Texto | quadrado | fino | pergaminho `#E0D2AE` |

Vermelho é só erro, âmbar é só aviso. Fio de dado sem uso no último disparo fica apagado.

### 4.4 Ligar pinos

- Ao puxar um fio, os pinos que servem acendem e os outros apagam. O fio gruda no pino mais próximo.
- Soltar **no corpo** de um node usa o primeiro pino livre que serve.
- Soltar **no vazio** abre o buscador só com nodes que encaixam, e o escolhido já nasce ligado.
- Pino incompatível explica o motivo ("Texto não entra em Número") e, quando existe, oferece o node que resolve.
- Uma entrada aceita um fio; uma saída de dado, quantos quiser; uma saída de execução, um (decisão C).
- Puxar um fio pela ponta de chegada o solta e permite religar. Ciclo é recusado na hora, com o caminho destacado.

### 4.5 Gestos e teclas

| Ação | Como |
| :--- | :--- |
| Mover a tela | botão do meio, ou espaço + arrastar |
| Zoom | roda, em volta do cursor; degraus de pixel inteiro, com texto sempre nítido; bem de longe, só título e ícone |
| Selecionar | clique, `Shift` para somar, arrastar no vazio |
| Adicionar | clique direito no vazio, `Tab`, `+`, paleta |
| Desfazer, refazer | `Ctrl+Z`, `Ctrl+Y` ou `Ctrl+Shift+Z` |
| Copiar, recortar, colar, duplicar | `Ctrl+C`, `Ctrl+X`, `Ctrl+V`, `Ctrl+D`; funciona entre Managers |
| Excluir | `Delete`; tirar um node do meio religa a execução |
| Agrupar | `Ctrl+G` cria uma moldura em volta da seleção; arrastar a moldura leva o conteúdo |
| Auto-organizar | `Shift+Alt+T`, a seleção ou tudo; um só passo no desfazer |
| Enquadrar | `1` tudo, `2` a seleção |
| Recolher node, painéis | `C`; `[` e `]` |
| Lista de atalhos | `?` |

### 4.6 Estados que a tela precisa mostrar

| Estado | Como aparece |
| :--- | :--- |
| Rodando, em dia | ponto claro, "Em dia" |
| Rascunho pendente | contador de alterações; nodes alterados com faixa "rascunho" e sem valor calculado, porque não estão rodando |
| Dispositivo ausente | node tracejado, última leitura apagada, botão "Apontar para…" |
| Pino ausente | pino oco com o nome riscado; o fio continua lá |
| Saída com outro dono | rodapé com quem manda |
| Sem leitura | "—" e o motivo na dica |
| Valor limitado | o valor enviado e, na dica, o calculado |
| Outra pessoa editando | faixa no topo com o nome; tela só de leitura, ao vivo |
| Rede incompleta | aviso no topo; o editor continua aberto |

### 4.7 Mudanças no guia visual

Entra uma **§12.2 "Editor de fluxos"**, proposta junto com o mockup. Ela abre três exceções à §12, só para esta tela: botão
Aplicar, um ícone por categoria de node e cor por tipo de fio. Todo o resto da §12 continua valendo (tema `FbiTheme`, cantos
retos, stepper em vez de slider, dica só em tooltip).

## 5. O que falta na R-UI Lib

Verificado no código da 0.15.0. Tudo entra como acréscimo: nada que os outros 10 projetos usam muda de assinatura.

| Falta | Por que importa | Fase |
| :--- | :--- | :--- |
| Recorte que acompanha a transformação | o `enableScissor` do Minecraft ignora o zoom; botão, label e lista recortariam no lugar errado | F1 |
| Escala própria por tela | §4.2 | F1 |
| Camada de sobreposição, menu de contexto, atalhos | só existe o popup do `Select` e o `Modal` | F1 |
| Desenho de fios em lote | hoje a curva do `CurveChart` é feita de retângulos; com 200 fios isso pesa | F1–F2 |
| Tela com mover e zoom, nodes, pinos, fios, molduras | não há | F2 |
| Seleção múltipla, desfazer, copiar e colar, buscador, painel lateral | não há | F3 |
| Minimapa, auto-organizar, detalhe por distância | não há | F4 |

**Campos dentro do node:** o node só *desenha* o valor. Ao clicar, o componente de verdade (texto, stepper, seletor) abre por
cima, alinhado ao campo. Assim nenhum componente existente precisa funcionar sob zoom.

**Quem manda no documento é o mod.** A lib recebe uma visão do grafo, desenha e devolve intenções ("ligar A em B", "mover
estes"). Ela não conhece sensor, porta nem redstone.

## 6. Casos de borda

| Caso | Comportamento |
| :--- | :--- |
| Aeronave monta ou desmonta (Physics Assembler do Simulated) | ids e fluxo acompanham os blocos; durante a troca, prazo e carência evitam solavanco |
| Mundo recarrega | as saídas começam no valor seguro; o fluxo ligado retoma no primeiro tick com a rede pronta |
| Manager num chunk e porta em outro que descarrega | carência de 40 ticks, depois ausente; a porta já foi ao seguro pelo prazo |
| Duas portas com o mesmo nome | o nome é só exibição; o seletor mostra também a posição |
| Porta encostada em outro bloco | o contexto muda ao vivo; pinos iguais continuam ligados |
| Dois Managers querem a mesma porta | o primeiro fica; o segundo mostra quem é o dono |
| Fluxo realimentado pela própria saída (porta lê o que escreve) | permitido: a leitura é a do início do tick, então não há laço no mesmo tick |
| Jogador se afasta com a tela aberta | a tela fecha e o rascunho é salvo |
| Dois jogadores | um edita, os outros assistem; se quem edita cai, a vez libera em 15 s |
| Versão antiga do mod abre fluxo novo | nodes desconhecidos ficam guardados e apagados |
| Schematic de survival | portas, Manager e sensores levam os dados; módulos da mesa **não** entram na tag, porque guardam itens de verdade |
| Porta numa contraption do Create | não roda: o Create não executa block entities ali (limite já documentado) |

## 7. Testes e validação

| Tipo | Cobre |
| :--- | :--- |
| Unitários (mod) | validação, compilação, execução, arbitragem, prazo, conversões, histórico, migração, ida e volta do formato |
| Unitários (lib) | transformação, geometria dos fios, seleção, desfazer, auto-organizar, busca |
| De catálogo | todo canal do `IoCatalog` tem tipo, faixa quando couber e tradução; todo bloco do `generate.py` tem saída declarada, mesmo que "nenhuma" |
| Game tests | as duas cenas do MVP; montar e desmontar; recarregar; schematic; ids repetidos; perda de cabo; cada bloco com saída de redstone reage ao sinal |
| Playground da lib | editor de demonstração, validação automática com capturas nas escalas 1–4, auditoria de layout, Forge e NeoForge |
| Em jogo, por mim | abro o cliente e percorro o roteiro da F9 |
| Em jogo, por você | sensação de uso, voo real, multiplayer, shaders |

## 8. Riscos

| Risco | O que fazer |
| :--- | :--- |
| O editor é a maior tela já feita nas duas bases | mockup aprovado antes; lib em quatro fases com demonstração no playground ao fim de cada uma |
| Desempenho com muitos fios | desenho em lote desde a F1; meta de 200 nodes e 400 fios medida na F4 |
| O recorte novo mexe por dentro de componentes usados por 10 projetos | sem transformação, o caminho é idêntico ao de hoje, com teste de igualdade |
| Attachment não sobreviver à montagem do Sable | resolvido: sobrevive na ida e na volta (game test da F5) |
| Fluxo ruim travar servidor | limites, sem ciclos, sem laço livre |
| Mixins da F14 quebrarem com atualização | opcionais na carga, com game test, ação indisponível em vez de travar |
| Escopo crescer antes da beta.9 | o que não está na F9 não entra na beta.9 |

## 9. Fases

```
F0 ─► F1 ─► F2 ─► F3 ─► F4 ─► (merge publica a lib 0.16.0) ─┐
 └──► F5 ─► F6 ─► F7 ─► F8 ─────────────────────────────────┴─► F9 = beta.9 ─► F10 … F17
```

F1–F4 são só na R-UI Lib; F5–F8, só no mod e só no servidor. As duas trilhas não tocam os mesmos arquivos e podem andar em
paralelo. Cada tarefa cabe num commit. Toda fase termina com build e testes verdes.

---

### F0 — Mockup clicável

**Objetivo:** decidir a aparência e a sensação antes de escrever Java.
**Fora:** qualquer código nos dois repositórios.

| # | Tarefa |
| :--- | :--- |
| 0.1 | Escrever 5 cenários de referência: as duas cenas do MVP, AGL → burner, stress → clutch, e um fluxo grande de 40 nodes |
| 0.2 | Página HTML com a tela da §4.2 em 960×540, tema latão e ferro, com uma fonte pixelada livre no lugar da do jogo |
| 0.3 | Mover, zoom em degraus, arrastar node, puxar fio com pinos acendendo |
| 0.4 | Clique direito, `+`, soltar no vazio, buscador com filtro |
| 0.5 | Os três tamanhos de node (aberto, compacto, longe) e os estados da §4.6 |
| 0.6 | Paletas recolhíveis, painel com Node, Problemas e Histórico, minimapa |
| 0.7 | Cores e formas dos cinco tipos, testadas em simulação de daltonismo; ícones por categoria |
| 0.8 | Rascunho da §12.2 do guia visual |
| 0.9 | Atualizar a tabela de betas da v0.6 com a decisão 8 |

**Pronto quando:** você aprovar o mockup. As medidas dele viram a especificação da F2.

---

### F1 — R-UI Lib: fundação

**Objetivo:** a lib saber desenhar e receber clique sob escala, e abrir coisas por cima.
**Fora:** qualquer node.

| # | Tarefa |
| :--- | :--- |
| 1.1 | Branch `feat/node-canvas` a partir da `main` remota; versão 0.16.0 em desenvolvimento |
| 1.2 | `UiTransform`: deslocar e escalar, ida e volta de ponto e retângulo, compor. Testes |
| 1.3 | `UiClip`: recorte que segue a transformação e se cruza com o recorte pai |
| 1.4 | Trocar os `enableScissor` internos por `UiClip`; teste de que, sem transformação, o resultado é idêntico |
| 1.5 | Escala própria por tela em `UiScreen`, desligada por padrão: mouse, tooltip, toast, modal e área do JEI |
| 1.6 | Desenho em lote de quadriláteros em `UiPlatform`, nos dois loaders (a API de vértices é diferente) |
| 1.7 | Camada de sobreposição no `UiHost`: pilha, fechar com clique fora e `Esc`, foco preso no topo |
| 1.8 | `Popover` ancorado, que vira de lado quando não cabe |
| 1.9 | `ContextMenu`: ícone, atalho à direita, item desligado com motivo, submenu, teclado |
| 1.10 | `ShortcutMap`: combinações, silêncio enquanto se digita, teste de conflito |
| 1.11 | Página "Overlays" no playground e casos na validação automática |

**Pronto quando:** o playground mostra menu, popover e recorte corretos nas escalas 1–4 em Forge e NeoForge, e as telas
antigas passam na validação sem diferença.

**Resultado (2026-12-31):** 49 testes unitários e 609 verificações no cliente passam em cada loader, com o JEI, nas
escalas 1–4 do jogo e 1–3 próprias. As 56 imagens dos layouts antigos (7 layouts, 2 temas, 4 escalas) saem idênticas às da
0.15.0. Ficou para a F4 conferir com o mouse de verdade; em português, idem.

---

### F2 — R-UI Lib: canvas, nodes e fios

**Objetivo:** ver e ligar um grafo.
**Fora:** desfazer, copiar, seleção múltipla.

| # | Tarefa |
| :--- | :--- |
| 2.1 | Pacote `ui.graph`: `GraphView` (nodes, pinos, fios, molduras) fornecido pelo mod e `GraphEdit` (intenções) devolvido |
| 2.2 | `NodeCanvas`: mover, grade pontilhada, conversão de coordenadas |
| 2.3 | Zoom em degraus de pixel inteiro em volta do cursor |
| 2.4 | Card do node: cabeçalho, ícone, status, linhas, rodapé; medida refeita só quando o conteúdo muda |
| 2.5 | Pinos nas cinco formas, cheios quando ligados, com área de clique de 12 unidades |
| 2.6 | `WireGeometry`: curva, divisão em segmentos conforme o zoom, distância até o cursor. Testes |
| 2.7 | `WirePainter` em lote; execução grossa, dado fino, estados aceso, apagado e erro |
| 2.8 | Ordem do clique: pino, campo, cabeçalho, corpo, fio, moldura, fundo |
| 2.9 | Puxar fio: fantasma, ímã, compatíveis acesos, motivo da recusa, soltar no corpo |
| 2.10 | Soltar e religar pela ponta; `+` e lixeira no meio do fio |
| 2.11 | Campos desenhados no node e o componente real por cima ao clicar |
| 2.12 | Molduras: título, cor, arrastar com o conteúdo, redimensionar |
| 2.13 | Só desenhar o que está na área visível |
| 2.14 | Página "Flow editor" no playground, com um grafo de mentira |

**Pronto quando:** no playground dá para montar a cena 1 do MVP com o mouse, em qualquer escala, com o visual do mockup.

**Resultado (2026-12-31):** a validação monta a cena 1 com cliques simulados, a partir da tela vazia, nas escalas 1–4 do jogo e
1–3 próprias, em Forge e NeoForge, com o JEI. Confere também campos, religar e soltar fio, molduras, só leitura e o modo
Preview do playground. Desempenho com 200 nodes fica para a F4, como previsto.

A anotação (7.6), que não tinha tarefa na lib, entrou na F3.

---

### F3 — R-UI Lib: edição

**Objetivo:** editar sem medo e rápido.

| # | Tarefa |
| :--- | :--- |
| 3.1 | Seleção: clique, `Shift`, laço, tudo; mover em grupo com encaixe de 8 unidades; setas do teclado |
| 3.2 | `UndoStack` genérica: agrupar um arraste inteiro num passo, limite de 100 |
| 3.3 | Copiar, recortar, colar, duplicar: ids novos, fios internos mantidos, cola no cursor |
| 3.4 | Excluir religando a execução |
| 3.5 | `NodePicker`: árvore com busca sem acento, recentes, teclado, filtro por pino |
| 3.6 | Clique direito no vazio, `Tab`, `+` e soltar no vazio abrem o `NodePicker` |
| 3.7 | `SidePanel` recolhível dos dois lados, com largura lembrada |
| 3.8 | Arrastar da paleta para o canvas, com os `DragSource` e `DropTarget` da 0.15 |
| 3.9 | Modo só leitura |
| 3.10 | Testes de cada `GraphEdit` com desfazer e refazer |

**Pronto quando:** a cena 1 pode ser montada **só com o teclado e o buscador**, e 50 passos de desfazer e refazer voltam ao
mesmo grafo.

**Resultado (2026-12-31):** a validação monta a cena 1 só com teclas simuladas, em todas as escalas, nos dois loaders. Um
teste desfaz e refaz cada tipo de `GraphEdit`, e outro volta e avança 50 passos sorteados. Além das tarefas: anotações,
`Enter` entra nos pinos do node, `Ctrl` + seta vai ao node vizinho, e o `Tab` também liga a um node que já está na tela.

---

### F4 — R-UI Lib: minimapa, auto-organizar e publicação

| # | Tarefa |
| :--- | :--- |
| 4.1 | `Minimap`: nodes na cor da categoria, área visível arrastável, some quando tudo cabe |
| 4.2 | `GraphLayout`: colunas pela ordem de execução, leituras à esquerda de quem as usa, menos cruzamentos, molduras preservadas. Código puro, com testes |
| 4.3 | Animar até a posição nova, em um só passo do desfazer; enquadrar tudo e a seleção |
| 4.4 | Detalhe por distância: completo, só ligados, só título e ícone |
| 4.5 | Fio percorrido aceso, respeitando a opção de menos animação |
| 4.6 | Medir 200 nodes e 400 fios; corrigir até ficar fluido na sua máquina |
| 4.7 | Validação automática nos dois loaders, escalas 1–4, português e inglês |
| 4.8 | Compilar contra a 0.16.0 os projetos da pasta que usam a lib |
| 4.9 | Exemplos na documentação da lib, changelog |
| 4.10 | **Você aprova no playground** |
| 4.11 | PR; com o seu ok, merge, que publica a 0.16.0; anotar o id do arquivo no CurseForge |

**Pronto quando:** a 0.16.0 está publicada.

**Resultado (2026-12-31):** 4.1 a 4.9 feitas; faltam 4.10 (a sua aprovação no playground) e 4.11 (publicar).

- 4.4: ficou como no mockup, completo ou só título e ícone. O "só ligados" é o node compacto, que é do mod (F9.5).
- 4.5: o fio não pisca para quem ligou "Ocultar relâmpagos" no jogo.
- 4.6: medido sem placa de vídeo, com até 72 dos 200 nodes à vista: até 20 ms por quadro. Falta sentir em um PC; no
  playground, `#` abre esse fluxo.
- 4.8: compilam contra a 0.16.0 este mod, Create RC, More Gyroscopes e Better Radio. Easy Pressure Curve precisa do jar
  local do Sable e não foi compilado. Da API da 0.15.0 nada saiu.

---

### F5 — Mod: dispositivos, contexto e identidade

**Objetivo:** o servidor sabe listar tudo na rede, com tipos, unidades, faixas e id fixo.

| # | Tarefa |
| :--- | :--- |
| 5.1 | `ValueType`, `ValueRange`, `ChannelSpec`, valor com motivo de "sem leitura" |
| 5.2 | Modo descritivo do `IoSink` e `IoCatalog.describe` |
| 5.3 | Faixas e opções que faltam no `IoRanges`; teste que cobra tipo e tradução de todo canal |
| 5.4 | `DeviceAdapter`, registro de adaptadores e adaptador da I/O Port |
| 5.5 | Radar Altimeter, com os pinos do catálogo §2.1 |
| 5.6 | Terrain Scanner e Advanced, com a entrada `contact` (§2.2) |
| 5.7 | Attitude Reference Unit (§2.3) |
| 5.8 | System Probe, com unidade que acompanha o conteúdo (§2.4) |
| 5.9 | Velocity Sensor, Speedometer, Stressometer (§2.5, §2.6) |
| 5.10 | Attachment de id, `DeviceRef` (id e posição) e a busca com desempate |
| 5.11 | `DeviceDirectory`: cache por Manager, refeito com a rede, carência de 40 ticks |
| 5.12 | Tag `create:safe_nbt` para porta, Manager, System Probe, Radar Altimeter, Terrain Scanners e ARU |
| 5.13 | Game tests: id após recarregar, montar e desmontar, e imprimir um schematic; duas cópias na mesma rede |
| 5.14 | Amostra na hora, no máximo uma vez por tick por dispositivo |

**Pronto quando:** um teste lista uma rede com todos os sensores e confere **cada pino** do catálogo.

**Resultado (2027-01-01):** 5.1 a 5.14 feitas. `DeviceGameTests` monta a rede com os nove tipos de dispositivo e confere cada
pino, tipo, faixa, opção e nome; o teste do catálogo da porta faz o mesmo em todos os estados de todos os blocos.

- 5.13: o id sobrevive a salvar e carregar, à montagem e à desmontagem em sublevel (feitas pelas funções do Sable e do
  Simulated, sem um Physics Assembler) e ao schematic. Duas cópias na mesma rede são separadas pela posição; se a posição
  não bate com nenhuma, a busca responde "ambígua".
- 5.12: porta e sonda ficaram fora da tag (§3.3).
- 5.14: a porta e a sonda medem na hora; Radar Altimeter e scanners entregam a última varredura, com a idade no pino `age`.
  A amostra é compartilhada entre todos os Managers do mundo no mesmo tick.
- A carência de 40 ticks é testada na regra (`DeviceRoster`), não com um chunk descarregado de verdade.
- Corrigido no caminho: `speed_max` do Velocity Sensor saía negativo (o sensor guarda o sentido no sinal) e o velocímetro
  ficava sem escala; `inverted` do Throttle Lever e `moving` do Elevator Pulley estavam no catálogo e não eram lidos.

---

### F6 — Mod: comandos, dono e prazo

**Objetivo:** toda saída tem um dono claro e volta ao seguro sozinha.

| # | Tarefa |
| :--- | :--- |
| 6.1 | `CommandSpec`, `CommandKind`, `CommandOwner` |
| 6.2 | `OutputArbiter` puro, com a tabela da §3.4 inteira em testes |
| 6.3 | A porta troca o `claimer` pelo árbitro; os testes atuais do CC passam sem mudança |
| 6.4 | Prazo de 10 ticks e volta ao valor seguro; comportamento ao recarregar |
| 6.5 | Conversão, limite e arredondamento no último passo, com aviso |
| 6.6 | `RedstoneMeaning`: nome, tipo e face de cada bloco do catálogo §3; teste que cobra todos os blocos do `generate.py` |
| 6.7 | Tela da porta: quem comanda, **Assumir** e **Devolver** |
| 6.8 | CC: motivo da recusa e `getOutputOwner()` |
| 6.9 | Game tests: cada bloco que lê redstone reage à porta, em cada face que importa |

**Pronto quando:** cortar o cabo, quebrar o Manager e descarregar o chunk levam a porta ao seguro em até 10 ticks, em teste.

---

### F7 — Mod: documento e motor

**Objetivo:** um fluxo escrito em arquivo roda, sem tela.

| # | Tarefa |
| :--- | :--- |
| 7.1 | `FlowDocument` imutável e codecs; ida e volta em NBT e JSON |
| 7.2 | Registro de tipos de node: parâmetros, pinos conforme o contexto |
| 7.3 | `FlowValidator`: o que bloqueia (tipo, ciclo, parâmetro, limite) e o que avisa (ausente, nunca executa, duas escritas) |
| 7.4 | `FlowCompiler`: documento para plano |
| 7.5 | `FlowRuntime`: gatilhos, foto das leituras, execução, memória por disparo, limite de passos, trajeto |
| 7.6 | Nodes do MVP: A cada X ticks, dispositivo, Remapear, Sequência; anotação e moldura |
| 7.7 | "Sem leitura" de ponta a ponta |
| 7.8 | `FlowMigrations`, arquivos de exemplo do formato 1, preservação do que é desconhecido |
| 7.9 | Medir um fluxo no limite de nodes disparando todo tick |

**Pronto quando:** as duas cenas do MVP passam como teste, sem tela.

---

### F8 — Mod: o Manager

**Objetivo:** o bloco guarda, roda e transmite o fluxo.

| # | Tarefa |
| :--- | :--- |
| 8.1 | Tick no `IoManagerBlockEntity`; aplicado, rascunho e ligado/desligado salvos |
| 8.2 | `FlowHistory`: quando gerar cópia, quantas guardar, restaurar |
| 8.3 | Fluxo no item ao quebrar, com limite de tamanho; tooltip com nome e número de nodes |
| 8.4 | Aplicar: validar, ligar saídas, trocar entre ticks, resposta com problemas |
| 8.5 | Pacotes da §3.8, com alcance, tamanho e revisão conferidos no servidor |
| 8.6 | Vez de edição, com espectadores |
| 8.7 | Valores ao vivo, só o que muda, só para quem olha |
| 8.8 | Config do servidor e entradas em `configuration.md` |
| 8.9 | Game tests: aplicar com o fluxo rodando, recarregar, quebrar e recolocar, dois Managers |

**Pronto quando:** num servidor dedicado, um fluxo aplicado por comando de teste sobrevive a reinício e a montar e desmontar.

---

### F9 — Mod: editor do MVP e beta.9

**Objetivo:** o jogador faz tudo isso pela tela.

| # | Tarefa |
| :--- | :--- |
| 9.1 | Subir para a R-UI Lib 0.16.0 (jar, faixa, id do CurseForge) e conferir as telas atuais |
| 9.2 | `FlowEditorScreen`: abas Fluxo e Portas, barra superior, escala própria |
| 9.3 | Ponte documento ↔ grafo da lib |
| 9.4 | Paleta com os dispositivos da rede, status e "ainda não usados" primeiro |
| 9.5 | Node de dispositivo: seletor com busca, destaque no mundo, aberto e compacto, ausente, apontar para outro |
| 9.6 | Campos no node e aba Node do painel |
| 9.7 | Renomear porta e labels, com a mesma regra de label única |
| 9.8 | Remapear preenchido ao ligar: faixa de origem e de destino vindas dos pinos |
| 9.9 | Sequência automática no segundo fio de execução |
| 9.10 | Aplicar, Descartar, lista de saídas que serão ligadas |
| 9.11 | Problemas e Histórico |
| 9.12 | Ao vivo: valores, caminho aceso, saída limitada, dono |
| 9.13 | Estados da §4.6, exemplos na tela vazia, lista de atalhos |
| 9.14 | Textos em inglês e português |
| 9.15 | Guia visual §12.2, `docs/io-flow.md`, `io-port.md`, README, changelog, cena de Ponder |
| 9.16 | Roteiro em jogo por mim: as duas cenas, voo, recarregar, GUI 1–4, dois jogadores |
| 9.17 | Seu teste, ajustes, beta.9 |

**Pronto quando:** as duas cenas da §0 funcionam em voo depois de sair e voltar ao mundo.

---

### F10 — Lógica e matemática

Nodes da coluna F10 do catálogo §4.

| # | Tarefa |
| :--- | :--- |
| 10.1 | Pinos que crescem (Conta, E/Ou, Se) no documento e no canvas |
| 10.2 | Constante, Conta, Mínimo/Máximo/Média, Limitar, Arredondar, Módulo, Sinal |
| 10.3 | Diferença de ângulo |
| 10.4 | Comparar com tolerância; E, Ou, Não, Ou exclusivo |
| 10.5 | Se / senão se / senão, com a saída opcional "sem leitura" |
| 10.6 | Escolher, Conforme a opção, Com reserva |
| 10.7 | "Oferecer o node que resolve" ao ligar tipos diferentes |
| 10.8 | Exemplo: segurar altitude com um burner, só com nodes |

**Pronto quando:** o exemplo 10.8 estabiliza um balão em jogo.

---

### F11 — Tempo e variáveis

| # | Tarefa |
| :--- | :--- |
| 11.1 | Esperar: um por caminho, ignora ou reinicia, descartado ao recarregar |
| 11.2 | Pulso, usando o que a porta já faz |
| 11.3 | Suavizar, Média no tempo, Cronômetro |
| 11.4 | Variáveis com nome e tipo, por Manager, com valor inicial; aba própria no painel |
| 11.5 | Ler, Gravar e Somar; renomear atualiza todos os usos |
| 11.6 | Persistência e retomada; o que fica ao aplicar uma versão nova |

**Pronto quando:** um contador e uma sequência de partida (esperar, ligar, esperar, ligar) sobrevivem a recarregar.

---

### F12 — Gatilhos por contexto

| # | Tarefa |
| :--- | :--- |
| 12.1 | Observador único por Manager: lê o necessário uma vez por tick para todos os gatilhos |
| 12.2 | Mudou, cruzou um limite, entrou ou saiu da faixa, ligou ou desligou, com folga e intervalo mínimo |
| 12.3 | Perdeu ou voltou a leitura; ao ligar o fluxo |
| 12.4 | Redstone no Manager; tecla do Typewriter |
| 12.5 | Geração automática a partir das leituras de cada dispositivo |
| 12.6 | Os gatilhos com nome do catálogo §5.2, com valores sugeridos |
| 12.7 | No editor: arrastar uma leitura para o vazio oferece também "quando isto…" |

**Pronto quando:** "AGL abaixo de 10" acende uma lâmpada **uma vez** por descida, mesmo oscilando em volta de 10.

---

### F13 — Mesa, Avionics Computer e FMS

| # | Tarefa |
| :--- | :--- |
| 13.1 | Id fixo por módulo da mesa |
| 13.2 | Chave, botão e dial como leituras e como gatilhos, sem tirar a função que já têm |
| 13.3 | Lâmpada e Buzzer como saídas, com dono e prazo |
| 13.4 | Avionics Computer: alertas GPWS e de sistema, fase do voo |
| 13.5 | FMS: waypoint, distância, chegada |

**Pronto quando:** um dial da mesa controla um burner e um alerta `PULL UP` dispara um fluxo.

---

### F14 — Comandos diretos

**Objetivo:** cada bloco do catálogo §3 com a coluna "comandos diretos" completa. É o §6.2 do [plano da I/O](io-plan.md).

| # | Tarefa |
| :--- | :--- |
| 14.1 | Transporte direto na porta, ligado porta a porta |
| 14.2 | **Definir** com volta ao valor anterior ao largar |
| 14.3 | Rolagem e API: Speed Controller, Creative Motor, Velocity, Optical, Altitude, Torsion Spring, burners, Laser Pointer |
| 14.4 | Controles: Steering Wheel, Throttle Lever, Analog Lever, Lever, Typewriter |
| 14.5 | Restante sem mixin: propeller (sentido), Sequenced Gearshift, Stockpile Switch, diodos, comparador, daylight, note block, Table Holder |
| 14.6 | Mixins, um por commit e com game test: Inductor, Accumulator, Directional Gearshift |
| 14.7 | Mixin do Wheel Mount, por último e isolado |
| 14.8 | Montagem 🔒: liberação por porta, confirmação, aviso no node. Physics Assembler fora |
| 14.9 | A porta como transmissor de Redstone Link |

**Pronto quando:** todo comando do catálogo §3 tem game test, e desinstalar o fluxo devolve cada bloco ao que era.

---

### F15 — Textos

| # | Tarefa |
| :--- | :--- |
| 15.1 | Tipos Bloco e Item, com comparação por tag |
| 15.2 | Um tradutor por linha do catálogo §3.10, com teste |
| 15.3 | Teclas do Typewriter como um pino por tecla |
| 15.4 | Montar e formatar texto; escrever no Nixie |

---

### F16 — Organização, compartilhamento e CC

| # | Tarefa |
| :--- | :--- |
| 16.1 | Vários fluxos por Manager na tela |
| 16.2 | Subfluxo: transformar uma seleção num node, com entradas e saídas |
| 16.3 | Exportar e importar texto, com reapontamento das portas |
| 16.4 | Laço sobre os contatos do scanner, com limite |
| 16.5 | CC:Tweaked: ligar e desligar fluxo, ler e gravar variável, eventos |

---

### F17 — Ganchos do autopilot (v0.7)

**Objetivo:** provar que as camadas 1 a 3 bastam para o autopilot, sem tocar em `io.flow`.

| # | Tarefa |
| :--- | :--- |
| 17.1 | Dono `AUTOPILOT` em uso real: tira do fluxo, devolve ao sair |
| 17.2 | *Dithering* e PWM como passo final alternativo |
| 17.3 | Mapa de eixos do autopilot sobre `DeviceRef` e `CommandSpec` |
| 17.4 | Sinais de intervenção do piloto (`in_use`, alavanca mexida) como desconexão |
| 17.5 | Nodes de modo e alvo do autopilot no editor |

As leis de controle, os modos e a tela dele seguem no [plano do autopilot](autopilot-plan.md).

## 10. Entregas

| Versão | Fases |
| :--- | :--- |
| R-UI Lib 0.16.0 | F1–F4 |
| **v0.6.0-beta.9** | F5–F9 |
| betas seguintes da v0.6 | F10, F11, F12, F13, na ordem; o que resta da beta.7 (shaders, tela de configuração) entra entre elas |
| depois, ainda na v0.6 ou já na v0.7 | F14, F15, F16 |
| v0.7 | F17 junto do Autoflight Computer |

A F14 precisa sair **antes** da F17: sem comando direto, o autopilot só alcança o que aceita redstone.

## 11. Ainda não verificado

- Em voo, com a aeronave montada: fluxo rodando e comando de ângulo do Steering Wheel (F14.4).
- Dois jogadores com o editor aberto em clientes reais, e um servidor dedicado.
- CC:Tweaked com um computador em jogo (os métodos e eventos só têm game test).
- Desempenho com fluxos perto do limite de 128 nodes.
