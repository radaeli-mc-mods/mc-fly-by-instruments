# Lâmpada 2×1 — forma `annunciator` (anunciador)

Forma da [lâmpada 2×1](../../README.md) (guia visual §9.6, contrato em
[module-variants.md](../../../../docs/module-variants.md)): lente plana estilo *master caution*, sem texto, no
acabamento padrão.

![Estados: vermelho apagado e aceso, âmbar apagado e aceso](preview.png)

![Na mesa: 2×1 padrão (linha de cima), anunciadores apagado e aceso e um âmbar aceso girado em 1×2](preview-on-table.png)

## Identidade

- **Moldura** `10×4×3` de quatro barras de metal escuro com **aro de latão** no topo e lábio de latão nas faces
  externas, em volta de uma **janela 8×2**.
- **Lente** plana de vidro `8×2`, rente ao topo da moldura, fosca (alpha uniforme `0x80` do nixie, brilho `0xB0`; QA beta 6, antes `0xA0`/`0xC0`) com uma linha de brilho
  na borda norte.
- **Fundo luminoso** (filamento) `8×2`, 1 unidade abaixo da lente: escuro apagado, xadrez de redstone aceso. Aceso,
  a janela inteira vira um painel de luz, como o anunciador de cockpit.
- Lê como "janela de alerta emoldurada", contra o tubo de vidro saliente da padrão.

## Peças

| Elemento | Volume | Textura |
| --- | --- | --- |
| `frame_north` | `[3,0,6]–[13,3,7]` | `variants/annunciator/lamp_socket` |
| `frame_south` | `[3,0,9]–[13,3,10]` | `lamp_socket` |
| `frame_west` | `[3,0,7]–[4,3,9]` | `lamp_socket` |
| `frame_east` | `[12,0,7]–[13,3,9]` | `lamp_socket` |
| `filament` | `[4,0,7]–[12,2,9]` (faces `up` e `down`) | `lamp_filament_*` em cima, `lamp_socket` embaixo |
| `glass` | `[4,2,7]–[12,3,9]` (só a face `up`) | `lamp_glass_red` / `lamp_glass_amber` |

Seis cubos (orçamento 2×1: até 8), coordenadas inteiras, altura 3. Vidro e filamento só têm as faces de cima: as
laterais cairiam sobre as faces internas da moldura (planos coincidentes).

## Texturas (16×16, 1 texel = 1 unidade)

Em `textures/block/variants/annunciator/`, com os mesmos nomes de arquivo da lâmpada padrão (contrato com o
`LampModuleRenderer`, que classifica pelo nome do sprite). Âmbar = mapa vermelho com R→5, S→6, T→7, U→8 e o mesmo
alpha. Só o vidro é translúcido; 100% na paleta.

## Modelos exportados

`models/block/variants/annunciator/lamp_module_2x1_{off,on,amber_off,amber_on}.json` (`render_type` translúcido),
modelados no eixo X; o renderer gira para 1×2.

## Pipeline

```powershell
node blockbench/lamp-module-2x1/variants/annunciator/create-base-model.mjs   # só para recriar do zero
node blockbench/lamp-module-2x1/variants/annunciator/export-assets.mjs
node blockbench/lamp-module-2x1/variants/annunciator/render-preview.mjs
```

## Pendente

- Refino no Blockbench; validação no jogo (emissão, shaders, mesa de parede e teto). Previews sem passe emissivo.
