# FMS 2×3 — acabamentos

Gerado por `node blockbench/fms-module-2x3/variants/finishes.mjs`. Só `brass` e `andesite` (o padrão já é
ferro). A carcaça padrão recorta `create:block/industrial_iron_block` (textura `#1`); o acabamento troca
`#1` por uma `fms_housing.png` 16×16 própria, pintada nas mesmas UVs: no topo 10×14, o motivo de casing do
Create (aro de 1 px, linha clara interna, miolo de tábuas); nas laterais de 2 px, uma faixa no tom médio do
aro. O atlas `fms_module` (tela com moldura de latão, knobs e teclas: a peça funcional) é o do padrão.

| Acabamento | Aro | Linha interna | Miolo |
| --- | --- | --- | --- |
| `brass` | `#9E6947`/`#724731`/`#592424` (contorno escuro separa a moldura de latão da tela; laterais `#CEA05A`) | `#F7CB6C`, sombra `#CEA05A` | madeira escura em tábuas horizontais (brass casing) |
| `andesite` | `#A8B3AB`/`#9AA49D`/`#60635F`/`#505351` | `#A8B3AB`, sombra `#828784` | madeira média em tábuas verticais (andesite casing) |

Arquivos: `textures/block/variants/<id>/fms_housing.png`, `models/block/variants/<id>/fms_module_2x3.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
