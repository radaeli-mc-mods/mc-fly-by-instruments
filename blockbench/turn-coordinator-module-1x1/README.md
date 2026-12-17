# Turn Coordinator 1×1 (v1, 2026-12-17)

Terceiro instrumento redondo da mesa, depois do [Altimeter Module](../altimeter-module-1x1/README.md) e do
[Vertical Speed Indicator](../vertical-speed-indicator-module-1x1/README.md). Guia visual v2.1, §9.2 e §9.4.

## Modelos

A carcaça é a do altímetro (`../altimeter-module-1x1/housing.mjs`) com a face sul lisa do VSI (`FRONT.plain`, sem
LED): o mostrador é desenhado pelo jogo, então a geometria não muda.

| Fonte | Export | Uso |
| --- | --- | --- |
| `turn_coordinator_module_1x1.bbmodel` | `models/block/turn_coordinator_module_1x1.json` | plano 4×4×2 (parede e teto), 2 cubos |
| `turn_coordinator_module_1x1_desk.bbmodel` | `models/block/turn_coordinator_module_1x1_desk.json` | cunha 4×5×4 (mesa de chão), 3 cubos |

Atlas `textures/block/turn_coordinator_module.png` (16×16, dono: a fonte plana; a cunha confere). Hoje tem os
mesmos pixels do VSI; é próprio para o tipo poder ganhar variantes sem mexer nos outros. O ícone é o
[item próprio](../altitude-instrument-items/README.md) (`custom_model_data` 1 plano, 2 cunha; 0 o ícone).

## Mostrador ao vivo

`TurnCoordinatorDisplayLayout` (puro, testado em `TurnCoordinatorDisplayLayoutTest`), sobre o `Dial` do altímetro
(grade de 48 `DP`, bezel, lente dia/noite e bandeiras), desenhado por `TurnCoordinatorDisplayRenderer` nas mesmas
quatro lentes do altímetro. Prévia: [display-preview.png](display-preview.png) (linhas: 1×1 dia, 1×1 noite, 2×2 dia,
2×2 noite; colunas: nivelado, curva padrão à direita com bola à direita, curva à esquerda saturada com bola à
esquerda, `DEGRADED`, sem dados).

- **Marcas:** nível às 9 h e 3 h; curva padrão 20° abaixo delas, mais largas; `L` e `R` sob as marcas, perto do aro
  (longe da ponta da asa mesmo no batente).
- **Avião em miniatura** visto de trás (asas, fuselagem redonda, deriva e estabilizador) em latão `#E4B763` com
  contorno chumbo; gira pelo ângulo de `TurnCoordinatorMath.wingAngle` (marca na curva padrão, batente em 2×).
- **Inclinômetro:** tubo curvo de vidro (claro de dia, ardósia à noite) com contorno chumbo e dois fios de
  referência; bola escura de dia, creme à noite, ao longo do arco por `TurnCoordinatorMath.ballOffset`, encostando
  no fim do tubo em ±1.
- **Bandeiras:** `INOP` vermelha sem dados (sem avião e sem bola); `ATT` âmbar com o ARU `DEGRADED` (só a bola:
  o ARU zera a taxa perto da vertical e um avião nivelado mentiria).
- **2×2** (`Frame.DETAILED`): um extra, a taxa de curva em °/s (`R2.5`, `L1.0`, `0`) numa caixa acima do avião,
  escondida sem taxa.

## Exportação

```powershell
node blockbench/turn-coordinator-module-1x1/export-assets.mjs
```

`create-base-model.mjs` é só o bootstrap: não o rode sobre uma fonte refinada no Blockbench. Testes:
`TurnCoordinatorAssetsTest`, `TurnCoordinatorDisplayLayoutTest`. A prévia do mostrador é gerada com
`FBI_WRITE_TURN_PREVIEW=<caminho>` ao rodar `TurnCoordinatorDisplayLayoutTest`.
