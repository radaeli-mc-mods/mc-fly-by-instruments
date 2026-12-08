# Chave 1×1 — forma `guarded` (com guarda)

Forma da [chave 1×1](../../README.md) (guia visual §9.6, contrato em
[module-variants.md](../../../../docs/module-variants.md)): a alavanca entre as abas fixas de um guarda em U.

![Desligada, ligada (com o overlay aceso) e o modelo de item](preview.png)

![Na mesa: chave padrão à esquerda, chaves com guarda ao lado](preview-on-table.png)

## Identidade

- **Carcaça** igual à padrão (`4×4×2`, metal escuro, aro de latão, fendas de redstone norte e sul).
- **Guarda** fixo, parte dos modelos `_off`/`_on`: duas abas `1×2×4` de metal escuro com topo de metal escuro claro (QA beta 6: o latão fica só na ponta da alavanca), nas
  laterais leste e oeste, ao longo do curso da alavanca. Com a carcaça, formam o U visto pelo piloto.
- **Alavanca** com o **mesmo pivô** `(8, 2, 8)` e o **mesmo curso** (±28° em X) da padrão: haste de ferro
  industrial igual e ponta de latão polido `2×1×2`.
- **Overlay emissivo** igual ao padrão (`indicator_glow` e `indicator_glow_south`, mesmas UVs), com o atlas aceso
  da variante; as fendas ficam visíveis entre as abas.

## Divergência da brief: ponta da alavanca com 2 de largura

A pá padrão tem 4 de largura (`x 6..10`), a largura inteira da carcaça. Girando ±28° em torno de `(8, 2, 8)`, ela
varre todo o footprint `4×4` a partir de Y ≈ 2,4 (canto de baixo da pá em `z 6,65`, `y 2,41`), e o footprint 1×1
não pode passar de `6..10` (§9.2). Com coordenadas inteiras, **nenhum guarda cabe dentro do footprint sem cruzar
o arco da pá padrão**. A ponta foi estreitada para `x 7..9`; as abas ficam em `x 6..7` e `9..10`, fora do arco em
qualquer ângulo (`ModuleFormAssetsTest` varre o arco de grau em grau). O pivô, o curso, a haste e a altura são os da
padrão, e o modelo `switch_module_1x1_lever` da variante é próprio.

## Peças

| Elemento | Volume | Modelo |
| --- | --- | --- |
| `housing` | `[6,0,6]–[10,2,10]` | `_off`, `_on`, `_item` |
| `guard_west` | `[6,2,6]–[7,4,10]` (sem `down`) | `_off`, `_on`, `_item` |
| `guard_east` | `[9,2,6]–[10,4,10]` (sem `down`) | `_off`, `_on`, `_item` |
| `lever_stem` | `[7,1,7]–[9,3,9]` (só laterais) | `_lever`, `_item` |
| `lever_tip` | `[7,3,7]–[9,4,9]` (sem `down`) | `_lever`, `_item` |
| `indicator_glow` | `[7,1,6]–[9,2,7]` | `_indicator` |
| `indicator_glow_south` | `[7,1,9]–[9,2,10]` | `_indicator` |

A face interna das abas (`x = 7` e `x = 9`) encosta, de costas, na lateral da alavanca: faces opostas, nunca
visíveis juntas (sem z-fighting).

## Texturas

`textures/block/variants/guarded/switch_module.png` e `switch_module_on.png` (16×16, opacas, 100% na paleta). As
regiões comuns com a padrão mantêm as mesmas UVs; só a fenda de redstone troca entre os dois.

## Modelos exportados

`models/block/variants/guarded/switch_module_1x1_{off,on,lever,indicator,item}.json`.

## Pipeline

```powershell
node blockbench/switch-module-1x1/variants/guarded/create-base-model.mjs   # só para recriar do zero
node blockbench/switch-module-1x1/variants/guarded/export-assets.mjs
node blockbench/switch-module-1x1/variants/guarded/render-preview.mjs
```

## Pendente

- Refino no Blockbench; validação no jogo (overlay com shaders, mesa de parede e teto, fantasma de colocação).
