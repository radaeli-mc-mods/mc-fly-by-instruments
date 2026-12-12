# Aural Warning Module 1×1 — fonte visual (v1)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 9 (módulos da mesa). Proposta A
"Cabin Grille", escolhida em 2026-12-11 entre três ([propostas e studio](proposals/README.md)). Mesma família do
[Buzzer](../buzzer-module-1x1/README.md): metal escuro com latão, mas com o latão dominante e a grade em fendas.

Abra os `.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado, resolução 32×32). Modelados com a
mesa voltada para cima: apoio em Y = 0, centro em X/Z = 8, Z baixo (norte) é a borda de trás do painel.

![Mesa de chão, silencioso e falando](preview.png)

![Parede e teto, silencioso e falando](preview-flat.png)

| Chão | Parede | Teto |
| --- | --- | --- |
| ![](preview-floor.png) | ![](preview-wall.png) | ![](preview-ceiling.png) |

## Identidade

- **Modelo por montagem**, como o Attitude Indicator: uma caixa em pé só funciona com o piloto olhando por cima da
  mesa. Na parede a borda de trás do painel fica embaixo (`PanelCoordinates.fromPanel`) e a grade ficaria virada
  para o teto; no teto, para o lado. Por isso a parede e o teto usam a mesma caixa deitada.
- **Grade** de duas fendas escuras em volta de uma ripa de latão: em pé na face sul (chão), deitada no topo
  (parede e teto).
- **LED de "falando"**: 2 px na faixa da frente da base, lente escura apagado, latão claro aceso (âmbar de caution,
  guia §9.4). A caixa fica nas 3 fileiras de trás para o LED aparecer; peça fora do centro, como a garganta da
  variante `horn` do Buzzer.

## Peças

| Modelo | Montagem | Elementos | Volume |
| --- | --- | --- | --- |
| `aural_warning_module_1x1` | mesa de chão | `base` `[6,0,6]–[10,1,10]`, `box` `[6,1,6]–[10,4,9]` | 4×4×4 |
| `aural_warning_module_1x1_flat` | parede e teto | `base` `[6,0,6]–[10,1,10]`, `plate` `[6,1,6]–[10,3,9]` | 4×4×3 |

Cada um tem a variante `_speaking`, com a mesma geometria e o atlas aceso. O item herda o modelo de chão; a mesa
pede o modelo por `custom_model_data` (1 parede/teto, 2 chão, 3 e 4 os mesmos falando), como o
`ModularTableRenderer` faz com o Attitude Indicator. O emissor de som fica no topo da grade (`PanelSpatial`: 4
unidades no chão, 3 na parede e no teto).

## Textura (1 texel = 1 unidade, 16×16)

`aural_warning_module.png` e `aural_warning_module_speaking.png`, opacas, 100% na paleta (metal escuro, latão,
lente escura). Só os pixels (5,3) e (6,3) mudam entre elas.

| Região | UV |
| --- | --- |
| Lateral da base | `[0,0]–[4,1]` |
| Topo da base (LED na fileira de baixo) | `[4,0]–[8,4]` |
| Fundo da base | `[8,0]–[12,4]` |
| Grade | `[0,4]–[4,7]` |
| Traseira da caixa | `[4,4]–[8,7]` |
| Lateral da caixa | `[8,4]–[11,7]` |
| Topo da caixa | `[12,4]–[16,7]` |
| Laterais norte/sul da placa | `[0,7]–[4,9]` |
| Laterais leste/oeste da placa | `[4,7]–[7,9]` |

## Exportação

```powershell
node blockbench/aural-warning-module-1x1/export-assets.mjs
node blockbench/aural-warning-module-1x1/render-preview.mjs
```

A fonte de chão é dona das duas PNGs; o exportador confere que a fonte deitada tem os mesmos pixels.
`create-base-model.mjs` é só o bootstrap: não o rode sobre uma fonte já refinada no Blockbench. Mudou a geometria?
Rode `AuralWarningModuleAssetsTest` e ajuste `PanelSpatial.emitterHeight` e os limites do preview em
`ModuleVariantPreviewSpec`.

## Pendente

- Refino de pixels no Blockbench: as fontes atuais são as do bootstrap.
- Validação no jogo: mesa no chão, parede e teto, a 1 bloco, LED aceso durante a fala, transformações de item e
  shaders. Os `preview*.png` são renders locais simplificados, sem AO.
- O LED não emite luz (troca de textura apenas); um passe emissivo como o da chave 1×1 pode vir depois.
