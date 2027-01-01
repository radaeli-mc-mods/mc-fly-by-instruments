# Fluxos no I/O Manager

O **I/O Manager** roda **fluxos**: diagramas que leem os blocos da rede e dizem o que os outros fazem. Clique nele para
abrir o editor. O desenho completo está no [plano](io-flow-plan.md); cada leitura, comando e gatilho, no
[catálogo](io-flow-catalog.md).

## Montar um fluxo

1. Ligue ao Manager, com `Avionics Wire`, os sensores, a mesa, o Avionics Computer e as I/O Ports dos blocos.
2. Na tela vazia, escolha um exemplo ou arraste algo da lista da esquerda. O botão direito no canvas procura tudo.
3. Puxe um fio de um pino ao outro. Solto no vazio, ele abre a busca já filtrada pelo que encaixa. Se os tipos não
   combinam, o editor oferece o node que faz a ponte, como **Comparar** entre um número e um Sim/Não.
4. Clique em **Aplicar** (`Ctrl+S`). Até lá nada muda no mundo. O que você desenha fica salvo como rascunho.

Há dois tipos de fio. O **branco** diz *quando* (sai de um gatilho e passa de node em node). O **colorido** leva um
*valor*: número azul, Sim/Não laranja, opção verde, texto rosa. Um node sem fio branco chegando nunca roda, e o editor avisa.

`?` mostra todos os atalhos. `Ctrl+Z` desfaz, `Shift+Alt+T` organiza, `Esc` fecha (o rascunho fica).

## O que entra num fluxo

| Dispositivo | Precisa de porta? |
| :--- | :--- |
| Sensores da rede, System Probe, Velocity Sensor, Attitude Reference Unit | não |
| Chave, botão, dial, lâmpada, buzzer e FMS da mesa | não, basta a mesa na rede |
| Avionics Computer: fase do voo, alertas GPWS e de sistema | não |
| Qualquer bloco do Create, Simulated, Aeronautics, Offroad ou vanilla | uma I/O Port encostada |

A aba **Portas** lista tudo, com as leituras ao vivo, e é onde se dá nome à porta e rótulo às leituras. **Mostrar no mundo**
contorna o bloco por 10 segundos.

## Quem manda num bloco

- Um bloco obedece a **um dono por vez**. Se dois fluxos querem a mesma saída, ela fica com o primeiro; o outro espera,
  mostra no node quem está no comando e assume quando ela é liberada.
- **Assumir**, na tela da porta, tira a saída de qualquer fluxo até você devolver.
- Um valor ligado por um fluxo dura enquanto o fluxo o renova. Ao desligar, excluir ou quebrar o Manager, a saída volta ao
  **valor seguro** da porta e a lâmpada, à sua configuração.
- Aplicar lista as portas com a saída desligada que o fluxo vai ligar, e pede confirmação.
- Silenciar o painel também cala um buzzer tocado por fluxo.

## Variáveis, subfluxos e histórico

- **Variáveis** guardam um valor entre uma execução e outra, mesmo com o mundo fechado.
- **Transformar em subfluxo** (botão direito numa seleção) junta nodes num só, que pode ser usado várias vezes.
- **Histórico** guarda as versões aplicadas e cópias do rascunho. Voltar a uma delas cria um rascunho; nada muda até aplicar.
- **Copiar como texto** e **Colar** levam um fluxo para outro Manager. Onde o bloco não existe, o node pede que você aponte
  outro.

Só um jogador edita por vez; os outros veem o fluxo rodando.

## CC:Tweaked

Num computador encostado no `io_manager`:

| Método | O que faz |
| :--- | :--- |
| `getFlows()` | `{name, enabled, running}` de cada fluxo aplicado |
| `setFlowEnabled(nome, ligado)` | liga ou desliga um fluxo |
| `getVariables()` | todas as variáveis, por nome |
| `getVariable(nome)`, `setVariable(nome, valor)` | lê e grava uma; o tipo precisa combinar |

Eventos: `io_flow_switched` e `io_variable_changed`. Os métodos de rótulo (`list`, `read`, `write`, `release`) estão em
[io-port.md](io-port.md#cctweaked).

## Limites

`flowMaxNodes` (128) e `flowMaxStepsPerTick` (512), em [configuration.md](configuration.md). Um fluxo que passa do limite
de passos para naquele tick, e a barra do topo avisa.

Num schematic, os fluxos vão junto com o Manager; o histórico, não. Os fios não são copiados.

## Para quem programa

| Camada | Pacote | O que sabe |
| :--- | :--- | :--- |
| 1 | `io.catalog`, `io.device` | o que há na rede e o que cada coisa mede |
| 2 | `io.command` | o que cada bloco aceita, quem é o dono e até quando |
| 3 | `io.flow` | documento, motor e o que o Manager guarda |
| | `io.axis` | mapa de eixos do autopilot, sobre as camadas 1 e 2 |
| | `client.flow`, `network.FlowNetwork` | o editor |

Nenhuma camada conhece a de cima; `DeviceRulesTest` confere.
