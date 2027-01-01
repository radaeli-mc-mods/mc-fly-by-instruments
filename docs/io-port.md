# I/O Port e I/O Manager

Os dois são marcados **Experimental** no nome (com receita).

A **I/O Port** ("Terminal I/O") se encosta num bloco, lê o que aquele bloco sabe dizer e, se você quiser, o comanda com
redstone. O **I/O Manager** ("Gerenciador I/O") lista todas as portas do cabo numa tela só. O desenho completo e o que
vem na beta.7 estão no [plano](io-plan.md).

## Usar

1. Coloque a porta numa face do bloco. Se o bloco reage ao clique (alavanca, volante), **agache**. Ela só entra em faces
   do catálogo ou em faces cheias, e afunda nos blocos que não são um cubo. Ao colocar, uma mensagem diz **qual bloco
   ela lê**: no chão ao lado de uma alavanca, ela lê o chão, não a alavanca.
2. Clique nela com a mão vazia: nome, bloco encostado, todas as leituras ao vivo, rótulos e saída.
3. Ligue o `Avionics Wire` na própria porta.

**Rótulos** têm até 32 caracteres e são únicos na rede, sem diferenciar maiúsculas. Se duas redes com rótulos iguais
forem unidas, o Manager marca as duas e a consulta por rótulo responde "ambígua".

**Saída** (desligada por padrão): 0 a 15 no bloco encostado, como uma alavanca presa nele. O valor vem da tela ou de um
computador; se o computador desconecta, a porta vai para o **valor seguro** (0 por padrão).

Um **fluxo** do I/O Manager também comanda a saída, e enquanto ele roda o valor é dele: [io-flow.md](io-flow.md).

Num schematic impresso em survival, a porta leva nome, rótulos e saída. Os fios não vão junto.

Uma leitura com rótulo e valor numérico vira fonte do `Gauge Module` e do EICAS (`io:<rótulo>`). Um `Display Link` na
porta escreve as leituras rotuladas (ou todas, se nenhuma tiver rótulo).

## Canais

Cada bloco tem os seus (ângulo, posição, altura, stress...; a lista por bloco está no §5 do [plano](io-plan.md)). Três
são genéricos: `redstone_out` (o que o bloco dá para a porta), `redstone_in` (o que chega nele, sem contar a porta) e
`comparator`. `output` é a saída da própria porta. Na rede, cada canal é publicado como `io.<canal>`, com o rótulo nos
metadados.

### Table Holder

A porta encosta no pé do suporte (nas laterais ou embaixo; na flange e na junta, não) e lê a inclinação ajustada do
painel que ele carrega, a mesma do `getPanelTilt()`:

| Canal | Valor |
| :--- | :--- |
| `tilt` | ângulo total, em graus |
| `tilt_x` | para a direita (negativo: esquerda) |
| `tilt_y` | para cima, ou norte em mesa de chão ou teto (negativo: o contrário) |
| `tilt_max` | limite da configuração; dá a escala às barras |

Sem mesa no suporte, os três primeiros ficam indisponíveis. É só leitura: a porta ainda não inclina o painel.

## CC:Tweaked

```lua
local port = peripheral.find("io_port")
for _, channel in ipairs(port.getChannels()) do
    print(channel.channel, channel.label, channel.value, channel.unit)
end
port.setLabel("angle", "roll")
print(port.read("roll"))        -- pelo id do canal ou pelo rótulo

port.setOutput(12)              -- assume a saída (precisa estar ligada na tela)
port.pulse(10)                  -- 15 por 10 ticks
port.releaseOutput()            -- devolve ao valor da tela
```

| Método | O que faz |
| :--- | :--- |
| `getName()`, `setName(nome)` | nome da porta |
| `getHost()` | `{block, face}` |
| `getChannels()` | `{channel, label, unit, available, value}` de cada canal |
| `read(canal ou rótulo)` | o valor, ou `nil` se o bloco não sabe dizer |
| `setLabel(canal, rótulo?)` | rotula; sem rótulo, apaga |
| `getOutput()` | `{enabled, value, source, manual, safe}` |
| `setOutput(n)`, `pulse(ticks, n?)`, `releaseOutput()` | comandam a saída |

Eventos: `io_port_reading` e `io_port_output`.

Um computador encostado no `io_manager` alcança a aeronave inteira: `list()`, `read(rótulo)`, `write(rótulo, n)` e
`release(rótulo)`. Para escrever, o rótulo precisa estar no canal `output` de uma porta.

O `io_manager` também liga fluxos e troca variáveis com eles: [io-flow.md](io-flow.md#cctweaked).

## Encaixe

A tabela por bloco, estado e face é o data map `io_mount` (`data/aeronautics_fly_by_instruments/data_maps/block/`),
gerado por `tools/io-mounts/generate.py` a partir dos modelos dos jars:

```powershell
python -I tools/io-mounts/generate.py --jar <create.jar> --jar <aeronautics-bundled.jar> --jar <minecraft-client.jar>
```

A porta apoia no ponto mais alto sob o pé. Quando só uma saliência fina segura a porta longe do bloco, o gerador a
desce até 4 px, até a superfície de trás, para não sobrar fresta vista de lado.

Rode de novo quando o Create ou o Aeronautics mudarem de versão. `IoAssetsTest` confere que todo bloco e estado da
tabela existe, e o game test lê o catálogo em cada um deles.

## Pendente

Falta validação em jogo: encaixe de cada bloco, luz nas peças afundadas, Sodium e shaders, colisão em sublevel e
multiplayer.
