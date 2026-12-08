# Gauge 2×1 — acabamentos

Gerado por `node blockbench/gauge-module-2x1/variants/finishes.mjs` a partir do `gauge_module.png`.
Carcaça (laterais, pontas, base) e aro 10×4 em volta da lente mudam; a lente escura 8×2, onde o renderer
desenha a barra, fica igual. O `industrial` ganha dois rebites de 1 px (`#757171`) em cada lateral longa.
Tabelas de cor do [buzzer](../../buzzer-module-1x1/variants/README.md).

Arquivos: `textures/block/variants/<id>/gauge_module.png`, `models/block/variants/<id>/gauge_module_2x1.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
