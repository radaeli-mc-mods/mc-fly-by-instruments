# Chave 1×1 — acabamentos

Gerado por `node blockbench/switch-module-1x1/variants/finishes.mjs` a partir de `switch_module.png` e
`switch_module_on.png`. Carcaça (laterais, faixas norte/sul, base) e aro do topo mudam. Ficam iguais ao
padrão: as fendas de redstone (apagadas e acesas, inclusive o overlay emissivo), o furo do pivô e a alavanca
(haste de ferro, pá de latão). No latão, a pá continua mais clara e mais alta que a carcaça.

Mesmas tabelas de cor do [buzzer](../../buzzer-module-1x1/variants/README.md).

Arquivos: `textures/block/variants/<id>/switch_module{,_on}.png`, `models/block/variants/<id>/switch_module_1x1_{off,on,lever,indicator,item}.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
