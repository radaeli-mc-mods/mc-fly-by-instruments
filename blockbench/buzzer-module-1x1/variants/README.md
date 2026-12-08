# Buzzer 1×1 — acabamentos

Gerado por `node blockbench/buzzer-module-1x1/variants/finishes.mjs` a partir do `buzzer_module.png`.
Carcaça (laterais e base) e aro do topo mudam; a tampa com a grade pintada (peça funcional) fica de metal
escuro, e passa a ler ainda mais como alto-falante sobre carcaça clara.

| Acabamento | Carcaça | Aro |
| --- | --- | --- |
| `brass` | Latão `#E4B763`/`#CEA05A` em cima, `#9E6947`/`#724731` embaixo | Latão escuro `#9E6947` alto/esquerda, `#724731`/`#592424` baixo/direita (o inverso do padrão: QA beta 6) |
| `andesite` | Andesito `#9AA49D`/`#8F9691`/`#828784` | `#A8B3AB` com sombra `#60635F`/`#505351` |
| `industrial` | Ferro industrial `#757171`/`#676161`/`#595858` | `#757171` com sombra `#3F3E42`/`#353438` |

Arquivos: `textures/block/variants/<id>/buzzer_module.png`, `models/block/variants/<id>/buzzer_module_1x1.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
