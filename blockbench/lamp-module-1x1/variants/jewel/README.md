# Lâmpada 1×1 — forma `jewel` (lente joia)

Forma da [lâmpada 1×1](../../README.md) (guia visual §9.6, contrato em
[module-variants.md](../../../../docs/module-variants.md)): lente de piloto baixa para painéis rasos, no
acabamento padrão (metal escuro com aro de latão).

![Estados: vermelho apagado e aceso, âmbar apagado e aceso](preview.png)

![Na mesa: lâmpada padrão (linha de cima) e joias apagadas e acesas](preview-on-table.png)

## Identidade

- **Carcaça** `4×4×2` de metal escuro, como a chave, o botão e o seletor, com **bisel de latão** de 1 px no topo
  em volta do assento escuro da joia.
- **Joia** de vidro `2×2×2` (altura 2) sobre a carcaça: vidro com os alfas do tubo nixie (`0x80` no corpo, `0xB0` no brilho, `0x48` no canto oposto do topo; QA beta 6, antes `0xB0`–`0xD8`)
  para ler como gema colorida, com brilho no canto noroeste do topo e da lateral.
- **Filamento** como um disco `2×2` dentro da joia, na metade da altura (só a face de cima, Y = 3): aparece
  através do vidro, escuro apagado e em xadrez de redstone aceso, sem dividir plano com nenhuma face do vidro.
- Lê de longe como "ponto de luz num pedestal", contra o tubo alto `4×4×4` da padrão.

## Peças

| Elemento | Volume | Textura |
| --- | --- | --- |
| `socket` | `[6,0,6]–[10,2,10]` | `variants/jewel/lamp_socket` |
| `glass` | `[7,2,7]–[9,4,9]` (sem face `down`) | `variants/jewel/lamp_glass_red` / `lamp_glass_amber` |
| `filament` | `[7,2,7]–[9,3,9]` (só a face `up`, em Y 3) | `variants/jewel/lamp_filament_off` / `_on` / `_on_amber` |

Três cubos, coordenadas inteiras, sem rotação, altura 4 (dentro de `PanelCoordinates.MODULE_TOP`).

## Texturas (16×16, 1 texel = 1 unidade)

Em `textures/block/variants/jewel/`, com **os mesmos nomes de arquivo** da lâmpada padrão: o
`LampModuleRenderer` separa vidro (`lamp_glass_*`) e filamento (`lamp_filament_*`) pelo nome do sprite; o resto é
carcaça. O âmbar é o mapa vermelho com a troca R→5, S→6, T→7, U→8 e o mesmo alpha (guia §9.4). Só o vidro é
translúcido; todas as cores na paleta (§5).

## Modelos exportados

`models/block/variants/jewel/lamp_module_1x1_{off,on,amber_off,amber_on}.json` (`render_type` translúcido). `_on`
troca só o filamento; o âmbar troca o vidro e o filamento aceso. O item escolhe o estado por `custom_model_data`
(0 a 3) e a variante pelo predicado `variant` (os overrides do item são do artista de acabamentos).

## Pipeline

```powershell
node blockbench/lamp-module-1x1/variants/jewel/create-base-model.mjs   # só para recriar do zero
node blockbench/lamp-module-1x1/variants/jewel/export-assets.mjs       # .bbmodel -> JSON + PNG
node blockbench/lamp-module-1x1/variants/jewel/render-preview.mjs      # preview*.png
```

O exportador (`blockbench/_tools/shape-variants.mjs`) falha com rotação, coordenada fracionária, face fora de 1:1 ou
textura padrão incorporada que não bate com a exportada. Testes: `ModuleFormAssetsTest`.

## Pendente

- Abrir e refinar no Blockbench (a fonte é a do bootstrap).
- Validação no jogo: emissão de 0 a 15, mesa de chão, parede e teto, com e sem shader. Os previews são renders
  locais sem passe emissivo (o aceso é desenhado em luz plena).
