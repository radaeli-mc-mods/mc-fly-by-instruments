# Aural Warning Module 1×1 — propostas (v0.6.0-beta.1)

Três propostas para o alto-falante dos callouts de voz, antes da escolha. Guia:
[visual v2.1](../../../docs/visual-design-guide.md), seção 9 (carcaça 4×4, 2–4 de altura, até 5 cubos, atlas
16×16, 100% na paleta). Cada uma tem um LED de "falando" (âmbar dos tons claros do latão; apagado em lente
escura) que só troca pixels do atlas, com a mesma geometria.

| Proposta | Ideia | Volume |
| --- | --- | --- |
| `a_cabin_grille` | Caixa de latão voltada para o piloto, duas fendas na face sul, LED rente à mesa na frente | 2 cubos, 4×4×4 |
| `b_brass_cone` | Cone escuro no tampo com cúpula de latão, faixa de latão nas laterais, LED na face sul | 2 cubos, 4×4×3 |
| `c_avionics_intercom` | Caixa de ferro industrial (família do Avionics Computer) com fendas e barra de status de latão com LED | 2 cubos, 4×4×3 |

```powershell
node blockbench/aural-warning-module-1x1/proposals/build-proposals.mjs
```

Gera os `.bbmodel` (bootstrap, textura silenciosa), `renders/` (sozinho, de frente e na mesa entre o Buzzer e uma
lâmpada âmbar; silencioso e falando) e `studio.html`, o studio interativo (abrir no navegador, sem rede).

Depois da escolha: a proposta vencedora vira `../create-base-model.mjs` + `export-assets.mjs` +
`render-preview.mjs`, com estados `_idle`/`_speaking`, export para `src/main/resources`, substituindo o modelo
provisório (que herda o Buzzer) e `AuralWarningModuleAssetsTest`. Renders locais simplificados, sem AO; nada
validado no Blockbench nem no jogo.

## Refino da proposta A (escolhida em 2026-12-11)

Uma caixa em pé só funciona quando o piloto olha por cima da mesa: na parede a grade ficaria virada para o teto
(na parede a borda de trás do painel fica embaixo, `PanelCoordinates.fromPanel`) e no teto, para o lado. Como o
Attitude Indicator, o módulo troca de modelo pela face da mesa, com o mesmo atlas 16×16:

| Modelo | Montagem | Peças |
| --- | --- | --- |
| `a_floor` | mesa de chão (`facing = up`) | base 4×4×1 + caixa de latão 4×3×3 em pé, grade na face sul, LED na faixa da frente; 4×4×4 |
| `a_flat` | parede e teto | base 4×4×1 + placa de latão 4×2×3 com a grade no topo (olha para fora), LED na faixa da frente; 4×4×3 |

```powershell
node blockbench/aural-warning-module-1x1/proposals/build-a-mounts.mjs
```

Gera `a_floor.bbmodel`, `a_flat.bbmodel`, `renders/a_*.png` e `studio-a.html` (chão, parede e teto, com o botão
"Antes" mostrando o modelo único em cada montagem). No código, o renderer pediria o modelo como faz com
`attitudeStack` (custom model data por montagem).
