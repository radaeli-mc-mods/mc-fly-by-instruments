# Attitude Indicator 3×3 — acabamentos

Gerado por `node blockbench/attitude-indicator-3x3-module/variants/finishes.mjs`. Só `brass` e `andesite`.
Mesma regra do [2×2](../../attitude-indicator-module/variants/README.md) sobre o atlas 64×64: ferro pintado
para a rampa do acabamento, acentos de latão para o aro, tábuas no tampo inclinado, na traseira da tela e na
traseira da caixa; lente e veneziana iguais ao padrão. O item usa a placa de parede.

Arquivos: `textures/block/variants/<id>/attitude_indicator_3x3_module.png`, `models/block/variants/<id>/attitude_indicator_3x3_{desk,wall}.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
