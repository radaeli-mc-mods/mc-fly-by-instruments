# I/O Port — fonte visual (v1, beta 6)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 8 (receita dos
sensores). Referência direta: [System Probe](../system-probe/README.md), de quem é irmão menor.

Abra `io_port.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado, resolução
32×32). Modelado montado num piso (`facing=up`): a blockstate gira para as outras cinco faces
(down x180; north x90; south x90 y180; west x90 y270; east x90 y90).

![I/O Port](preview.png)

## Identidade

| Pista | Leitura |
| --- | --- |
| Material | flange de latão, corpo de andesito, tampa de latão |
| Peça funcional | fenda de redstone nas quatro laterais e núcleo 2×2 na tampa |
| Redstone | apagados com a saída em 0, acesos quando a porta emite |
| Traseira | a face que encosta no bloco lido |
| Tampa | é onde o Avionics Wire encaixa (a porta é o próprio conector) |

## Peças

| Elemento | Volume | Material |
| --- | --- | --- |
| `flange` | `[4,0,4]–[12,1,12]` | latão |
| `body` | `[5,1,5]–[11,4,11]` | andesito com fenda |
| `cap` | `[6,4,6]–[10,5,10]` | latão |

Três cubos, coordenadas inteiras, sem rotação, 8×5×8 no total (menor que o System Probe para
caber em faces estreitas).

## Texturas

`io_port.png` e `io_port_powered.png`, 32×32, 1 texel = 1 unidade. Regiões: flange topo
`0,0–8,8`, flange fundo `8,0–16,8`, corpo topo `16,0–22,6`, corpo lado `16,6–22,9`, flange lado
`0,8–8,9`, tampa topo `8,8–12,12`, tampa lado `12,8–16,9`. Só os pixels de redstone mudam.

## Encaixe

O bloco não gira o modelo à mão: `depth` (0 a 5 px) afunda a porta e `shift` (4 px) a desloca na
face. O exportador gera um modelo por combinação em `models/block/io_port/`; os valores por bloco
e por face vêm de `tools/io-mounts/generate.py`, que grava o data map `io_mount.json`.

## Exportação

```powershell
node blockbench/io-port/create-base-model.mjs   # só para recriar do zero
node blockbench/io-port/export-assets.mjs        # .bbmodel -> JSON + PNG do mod
node blockbench/io-port/render-preview.mjs      # preview.png
```

## Mudou a geometria?

Atualize `IoPortBlock.BOXES` e `WIRE_MOUTH`, rode o exportador e o gerador de encaixe (a tabela
depende do pé de 8×8) e os testes `IoAssetsTest`.

## Pendente

Preview renderizado localmente; o `.bbmodel` foi escrito por script e ainda não foi aberto no app
do Blockbench. Falta validação no jogo.
