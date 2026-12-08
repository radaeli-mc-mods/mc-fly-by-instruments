# Gauge 2×1 — forma `needle` (mostrador de ponteiro)

Forma do [Gauge 2×1](../../README.md) (guia visual §9.6, contrato em
[module-variants.md](../../../../docs/module-variants.md)): mostrador de pergaminho em arco, com o ponteiro
desenhado pelo `GaugeModuleRenderer`.

![Ponteiro no mínimo, no meio e no máximo: em cima em latão (cor de hoje), embaixo escuro/vermelho](preview.png)

![Na mesa: gauge padrão (lente escura) em cima, ponteiros embaixo](preview-on-table.png)

![Vista de cima](preview-top.png)

## Identidade

- **Carcaça** `10×4×2` de metal escuro com o mesmo aro de latão de 1 px da padrão, mas a janela `8×2` é de
  **pergaminho** com a escala pintada: marcas escuras nas pontas (mín. e máx.) e marca cinza clara no meio.
- **Cubo do pivô** de latão `2×1×1` no aro sul (lado do piloto), sobre o centro do ponteiro: esconde a raiz do
  ponteiro, como o eixo de um manômetro.

## Contrato do ponteiro (unidades do modelo)

| Grandeza | Valor |
| --- | --- |
| Plano do mostrador | **Y = 2** (topo da carcaça; desenhar em Y 2,02 como a barra) |
| Centro do pivô | **X = 8, Z = 9,4** (sob o cubo `needle_hub`, `[7,2,9]–[9,3,10]`) |
| Raio (pivô → ponta) | **2,4** |
| Ângulo mínimo | **−65°** (razão 0) |
| Ângulo máximo | **+65°** (razão 1) |
| Zero do ângulo | reto para o norte (−Z, a borda de cima do painel); positivo para leste (+X) |

Ponta em `(8 + 2,4·sen θ, 9,4 − 2,4·cos θ)`: no meio, `(8; 7,0)`, encostada no aro norte; nos extremos,
`(5,82; 8,39)` e `(10,18; 8,39)`, sobre as marcas escuras. Em todo o curso a parte visível (fora do cubo do pivô) tem
ao menos 1,3 de comprimento e só passa por pergaminho e marcas (`ModuleFormAssetsTest` confere de 5 em 5°).

A largura de 0,5 dos números provisórios do renderer serve. Esses números substituem os provisórios
(`NEEDLE_PIVOT_Z = 9,4` já bate; `NEEDLE_RADIUS = 3,6` passava da janela e da carcaça; `±62°` vira `±65°`).

**Recomendação para o renderer:** o latão `#E4B763` tem pouco contraste sobre o pergaminho (ver `preview.png`, linha
de cima). Para esta forma, um ponteiro escuro (`#2B2B2B`, metal escuro) lê melhor, com a severidade na cor só em
caution/warning (âmbar `#FFEB8C` ainda some no pergaminho; vermelho `#FD0000` lê bem).

## Peças

| Elemento | Volume | Faces |
| --- | --- | --- |
| `housing` | `[3,0,6]–[13,2,10]` | todas; topo = aro + mostrador |
| `needle_hub` | `[7,2,9]–[9,3,10]` | sem `down` |

Dois cubos, coordenadas inteiras, altura 3.

## Textura

`textures/block/variants/needle/gauge_module.png` (16×16, opaca, 100% na paleta: metal escuro, latão,
pergaminho e marcas cinza).

## Modelos exportados

`models/block/variants/needle/gauge_module_2x1.json` (o mesmo nome do modelo standalone padrão, também usado pelo
item).

## Pipeline

```powershell
node blockbench/gauge-module-2x1/variants/needle/create-base-model.mjs   # só para recriar do zero
node blockbench/gauge-module-2x1/variants/needle/export-assets.mjs
node blockbench/gauge-module-2x1/variants/needle/render-preview.mjs     # desenha o ponteiro com estes números
```

## Pendente

- Refino no Blockbench; validação no jogo (ponteiro do renderer com os números acima, mesa de parede e teto).
