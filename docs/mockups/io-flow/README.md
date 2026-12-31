# Mockup do editor de fluxos (F0)

Página clicável que decide a aparência e os gestos do editor do I/O Manager antes do código Java. As medidas dela viram a
especificação da F2 do [plano](../../io-flow-plan.md). Abra `index.html` no navegador.

- `index.src.html` e `mockup.js`: as fontes. `index.html` é gerado, com a fonte embutida.
- Gerar: `npm i @fontsource/vt323` numa pasta qualquer e `node build.mjs <pasta>/node_modules/@fontsource/vt323/files`.
- Os valores vêm de uma aeronave simulada na própria página; nada é lido do mod.
- A fonte é a VT323 (licença OFL), num tamanho que dá a mesma largura média da fonte do jogo. As letras do jogo são outras.

## Medidas

Em unidades de tela (em 1080p, 1 unidade = 2 pixels).

| Item | Medida |
| :--- | :--- |
| Largura do node | gatilho 112, sensor e porta 140, Remapear 128, Sequência 84 |
| Cabeçalho, linha, rodapé | 26, 13, 13 |
| Pino | 9 desenhado, 15×13 de clique, ímã a 16 |
| Fio | execução 3, dado 1,5 |
| Painéis | esquerdo 142, direito 162, recolhido 15 |
| Encaixe, pontos da grade | 8, 16 |
| Entre colunas, entre nodes (auto-organizar) | 40, 16 a 24 |
| Zoom | 25, 50, 100, 150 e 200%; a 25% só ícone e título |

## Cores dos fios

Diferença mínima entre duas cores quaisquer (OKLab × 100), na visão comum e nas três simulações de daltonismo: **12,3**. As
cores da primeira proposta do plano davam 4,4.

| Execução | Número | Sim/Não | Opção | Texto |
| :--- | :--- | :--- | :--- | :--- |
| `#F6EDD8` | `#4F8FE0` | `#D67B5B` | `#A9D66B` | `#E7A6D8` |

O cobre de Sim/Não chega perto do vermelho de erro para quem não vê bem o vermelho (3,5). Por isso erro nunca é só cor: o fio
fica pontilhado e o node ganha `⚠`.
