# Lâmpada 1×1 — acabamentos

Gerado por `node blockbench/lamp-module-1x1/variants/finishes.mjs` a partir do `lamp_socket.png` exportado.
Só o soquete muda; vidro e filamento usam os mesmos sprites do padrão (`lamp_glass_*`, `lamp_filament_*`),
porque o `LampModuleRenderer` separa lente e emissor pelo nome do sprite. O xadrez do soquete visto pelo
vidro continua de metal escuro. O `lamp_socket` de cada acabamento é compartilhado com a lâmpada 2×1.

| Acabamento | Soquete (laterais) | Aro do topo |
| --- | --- | --- |
| `brass` | Faixa uniforme `#F7CB6C` | Latão escuro `#9E6947` no alto e à esquerda, `#724731`/`#592424` embaixo e à direita |
| `andesite` | Faixa uniforme `#A8B3AB` | Andesito claro `#A8B3AB` com sombra `#60635F`/`#505351` |
| `industrial` | Faixa uniforme `#757171` | Ferro claro `#757171` com sombra `#3F3E42`/`#353438` |

QA beta 6: a lateral do soquete (1 px) é o único lugar em que o acabamento aparece sob o vidro; uma faixa
uniforme no tom mais claro da família lê a 2 blocos, a rampa da carcaça não lia (o latão parecia o padrão).

Arquivos: `textures/block/variants/<id>/lamp_socket.png`, `models/block/variants/<id>/lamp_module_1x1_{off,on,amber_off,amber_on}.json`.

Regras comuns (guia §9.6, contrato em `docs/module-variants.md`): a geometria é a do padrão (cada modelo de
variante é filho do padrão e só troca texturas), a peça funcional e as cores com função não mudam, 100% das
cores na paleta (o script falha se sair). Helpers em `blockbench/_tools/finish-tools.mjs`; overrides de item
em `blockbench/_tools/variant-item-overrides.mjs`. `preview-finishes.png`: padrão e acabamentos lado a lado,
de perto (cerca de 1 bloco) e na mesa com o casing do Create da família atrás (2 a 3 blocos); render plano
do `render-scene.mjs`, não do jogo.

Pendente: validação no jogo (mesa de chão, parede e teto; com e sem shader).
