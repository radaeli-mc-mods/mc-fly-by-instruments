# Seletor 1×1 — acabamentos

Gerado por `node blockbench/dial-module-1x1/variants/finishes.mjs` a partir do `dial_module.png`.
No seletor o aro fica na faixa de cima das laterais, e o topo é o anel de pergaminho com as marcas e o vão
escuro sem curso: o topo e o knob de ponteiro (peças funcionais) ficam iguais ao padrão. Mudam só a faixa do
aro (uma faixa contínua: andesito `#A8B3AB` e ferro `#757171` claros; no latão, contorno escuro `#724731` sobre carcaça `#E4B763`, o inverso do padrão, porque o aro padrão já é de latão: QA beta 6), a faixa da carcaça
embaixo dela e a base. A faixa da carcaça é uniforme porque as quatro laterais usam a mesma UV.

Arquivos: `textures/block/variants/<id>/dial_module.png`, `models/block/variants/<id>/dial_module_1x1_{housing,knob,item}.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
