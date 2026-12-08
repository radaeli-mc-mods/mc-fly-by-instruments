# Botão 1×1 — acabamentos

Gerado por `node blockbench/button-module-1x1/variants/finishes.mjs` a partir de `button_module.png` e
`button_module_on.png`. Carcaça e moldura do topo mudam; a tampa de redstone (apagada e pressionada) fica
igual ao padrão.

Mesmas tabelas de cor do [buzzer](../../buzzer-module-1x1/variants/README.md).

Arquivos: `textures/block/variants/<id>/button_module{,_on}.png`, `models/block/variants/<id>/button_module_1x1_{housing,cap_off,cap_on,item}.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
