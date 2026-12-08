# Attitude Indicator 2×2 — acabamentos

Gerado por `node blockbench/attitude-indicator-module/variants/finishes.mjs`. Só `brass` e `andesite` (o
padrão já é ferro pintado). O ferro pintado do atlas vira a rampa do acabamento tom a tom
(`#353438`…`#757171` → `#724731`…`#E4B763`, um tom abaixo dos acentos (QA beta 6: rebites `#FFEB8C` e lábio continuam visíveis) ou `#505351`…`#9AA49D`), e os acentos de latão (lábio da lente,
rebites, viseira) viram o aro do acabamento (latão polido ou andesito claro). O tampo inclinado, a traseira da
tela e a traseira da caixa ganham miolo de tábuas (motivo de casing). Ficam iguais: a lente escura, a
veneziana e, no item, o horizonte pintado com a aeronave de latão. As laterais do item (antes
`create:block/industrial_iron_block`) usam `create:block/brass_casing` / `create:block/andesite_casing`,
referenciadas pelo id, como a partícula dos modelos de mesa.

Arquivos: `textures/block/variants/<id>/attitude_indicator_{module,item}.png`, `models/block/variants/<id>/attitude_indicator_{desk,wall,item}.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
