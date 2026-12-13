# Navigation Display 2×2 e 3×3 — propostas (v0.6.0-beta.4)

Estudos para o `Navigation Display` antes da modelagem. Guia: [visual v2.1](../../../docs/visual-design-guide.md),
seção 9 (carcaça 10×10 / 14×14, módulo de display de pé com 12 de altura, atlas 32×32 / 64×64) e §9.4 (conteúdo
de tela como display aceso, fonte do mod, latão só no que importa). Plano:
[v0.6, fase beta.4](../../../docs/v0.6-implementation-plan.md#fase-v060-beta4--navigation-display--hsi).

| Arquivo | Conteúdo |
| --- | --- |
| `studio.html` | Três direções de carcaça + tela: **A Gêmeo do Attitude**, B Bitácula de latão, C Vidro de mapa. Modelo voxel girável (mesa de chão e parede), displays animados 2×2 e 3×3, comparativo. |
| `studio-layouts.html` | Seis layouts de tela, dois por família (A1 Fitas finas, **A2 Cantos**, B1 Bitácula + tambores, B2 Meia-rosa, C1 Mapa + tiras, C2 Mapa + painel), com ROSE/ARC, TAWS, estados, grade de DP e orçamento de área e de campos. |

Abrir no navegador: páginas autocontidas, a simulação de voo e os waypoints (PISTA, TORRE, MINA, VILA) são de
exemplo. Só precisam de rede para a fonte do Google Fonts (cai para a fonte do sistema sem rede). Os modelos do
`studio.html` são volumes aproximados (tampo inclinado num plano, texturas pelas rampas da §5, sem refino do
Blockbench); nada foi validado no jogo.

## Escolha (2026-12-12)

- **Carcaça: proposta A, "Gêmeo do Attitude".** A mesma cunha de ferro pintado do Attitude Indicator na mesa de
  chão (2×2: 10×12×10; 3×3: 14×12×15 com viseira) e a placa na parede e no teto (10×3×10 / 14×3×14), lente
  8×8 / 12×10, troca de modelo por `custom_model_data` como o Attitude. B e C ficam como referência para formas
  alternativas (§9.6).
- **Tela: layout A2, "Cantos"**, nos dois tamanhos. Detalhes e pendências no plano da v0.6.
