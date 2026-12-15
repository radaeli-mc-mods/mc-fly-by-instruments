# Altimeter Module + Vertical Speed Indicator 1×1 — propostas (v0.6.0-beta.3)

> **Escolhida em 2026-12-15: proposta A "Vidro do Attitude"**, modelada em [`../`](../README.md) e
> [`../../vertical-speed-indicator-module-1x1/`](../../vertical-speed-indicator-module-1x1/README.md). B e C ficam como
> candidatas a formas de variante (§9.6).

Três direções para os dois módulos 1×1 do par de altitude, antes da escolha. Cada direção desenha os **dois**
módulos na mesma linguagem; o altímetro se distingue pelo LED âmbar de alerta (`alt_alert`) e pelo que a tela
desenha. Os estudos do VSI vivem aqui junto com os do altímetro porque são escolhidos como par.

Guia: [visual v2.1](../../../docs/visual-design-guide.md), seção 9 (carcaça 4×4, 2–4 de altura, 2–5 cubos, atlas
16×16, 100% na paleta) e §9.4 (conteúdo de tela como display aceso, fonte do mod, latão só no que importa). Plano:
[v0.6, fase beta.3](../../../docs/v0.6-implementation-plan.md#fase-v060-beta3--altímetro-barométrico--vsi).

| Proposta | Ideia | Chão | Parede e teto |
| --- | --- | --- | --- |
| `a_attitude_glass` | Tela do Attitude Indicator em miniatura: lente 4×4 no topo inteiro, mostrador redondo + tambor, cores dia/noite do `AttitudeDisplayLayout` | base escura 4×4×1 + bloco de vidro 4×4×1 com aro de latão (2 cubos, 4×4×2) | o mesmo modelo |
| `b_parchment_gauge` | Mostrador de pergaminho pintado no atlas, ponteiro do renderer (precedente: forma `needle` do Gauge 2×1); janela escura 2×1 com os dígitos | caixa de latão 4×4×3 em pé + calço atrás (2 cubos, 4×4×4) | base escura + placa de latão deitada (2 cubos, 4×4×2) |
| `c_drum_cabin` | Números primeiro: tambor de 4 dígitos + fita curta (altímetro), fita vertical + valor digital (VSI), fundo escuro de tambor sempre | base 4×4×1 + caixa escura 4×3×3 em pé (silhueta do Aural Warning), lábio de latão pintado (2 cubos, 4×4×4) | a mesma caixa deitada (2 cubos, 4×4×3) |

```powershell
node blockbench/altimeter-module-1x1/proposals/build-proposals.mjs
```

Gera os `.bbmodel` de bootstrap (atlas com o LED apagado), `renders/` (cada módulo sozinho, com e sem alerta, os
atlas, e a mesa no chão e na parede ao lado do Attitude Indicator 2×2, do seletor 1×1 e de uma lâmpada âmbar) e
`studio.html`, o studio interativo (abrir no navegador; só usa a rede para a fonte do Google Fonts).

## Decisões tomadas durante o estudo

- **Meia-volta na parede e no teto.** Como o Attitude Indicator e o Navigation Display
  (`PanelCoordinates.attitudeTurn`), os dois módulos seriam instrumentos de display: giram 180° em mesas de parede e
  teto para o topo da tela apontar para cima. O studio e os renders de parede já aplicam a meia-volta; o LED e a
  faixa da frente ficam embaixo da tela na parede.
- **C sem viseira.** A primeira versão do C tinha uma viseira de latão de 1 unidade sobre uma tela de 3: vista de
  cima (piloto olhando a mesa de chão) ela escondia ⅓ da tela. Trocada pela silhueta do Aural Warning, com o lábio
  pintado no topo da caixa.
- **Marcas do pergaminho (B)**: só uma marca escura (zero do altímetro, zero do VSI); o resto em cinza claro ou no
  vão de metal escuro. Com mais marcas escuras o mostrador de 4×4 lia como xadrez.

## Limites do estudo

- Os modelos e atlas são o bootstrap gerado pelo script: nada refinado no Blockbench nem exportado para
  `src/main/resources`.
- A tela no studio é uma prévia em canvas do que um `AltimeterDisplayLayout` / `VsiDisplayLayout` desenharia; a fonte
  é a 5×7 do mod. Os `renders/*.png` mostram só a lente pintada (o rasterizador não desenha display).
- O alerta de altitude do studio segue uma regra provisória (pisca a ±20 b antes de capturar, contínuo além de ±10
  depois, rearma além de ±60 ou ao mudar a selecionada).
- Nada validado no jogo.

Depois da escolha: pastas `altimeter-module-1x1/` e `vertical-speed-indicator-module-1x1/` com
`create-base-model.mjs` + `export-assets.mjs` + `render-preview.mjs`, refino no Blockbench, export, `*AssetsTest`,
colisão, e §9.4/§9.5 do guia.
