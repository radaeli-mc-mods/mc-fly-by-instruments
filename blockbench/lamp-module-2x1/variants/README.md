# Lâmpada 2×1 — acabamentos

Gerado por `node blockbench/lamp-module-2x1/variants/finishes.mjs`, que roda antes o script da 1×1: as duas
lâmpadas compartilham o atlas `lamp_socket` de cada acabamento (faixa 10×1 nas laterais longas, aro 10×4 no
topo). Mesmas tabelas de cor da [1×1](../../lamp-module-1x1/variants/README.md); vidro e filamento iguais ao padrão.

Arquivos: `models/block/variants/<id>/lamp_module_2x1_{off,on,amber_off,amber_on}.json` (texturas da 1×1).

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
