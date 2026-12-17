# Variantes visuais dos módulos (v0.5.0-beta.6)

Catálogo aprovado em 2026-12-08. Este arquivo é o **contrato** entre código e assets: ids, números
de predicado e nomes de modelo. Design visual: [guia visual §9.6](visual-design-guide.md#96-variantes-visuais-dos-módulos).

## Dois eixos, uma lista

Cada módulo tem **uma** lista plana de variantes (`PanelGrid.Module.variant`). Há dois tipos:

- **Acabamento**: mesma geometria, só troca o material da carcaça e do aro (texturas).
- **Forma**: peça funcional alternativa (modelo próprio), sempre no acabamento padrão.

A cor com função (§6 do guia) nunca muda com a variante: redstone, âmbar, pergaminho e lente escura
são iguais em todas. A cor da lâmpada (vermelho/âmbar) continua sendo configuração, não variante.

## Ids e número global

O número global é o valor do predicado de item `aeronautics_fly_by_instruments:variant` e nunca muda.

| id | Número | Tipo | Nome (en_us / pt_br) |
| --- | --- | --- | --- |
| `default` | 0 | acabamento | Standard / Padrão |
| `brass` | 1 | acabamento | Classic Brass / Latão clássico |
| `andesite` | 2 | acabamento | Andesite / Andesito |
| `industrial` | 3 | acabamento | Industrial Iron / Ferro industrial |
| `jewel` | 10 | forma | Jewel Lens / Lente joia |
| `annunciator` | 11 | forma | Annunciator / Anunciador |
| `horn` | 12 | forma | Horn / Corneta |
| `guarded` | 13 | forma | Guarded / Com guarda |
| `mushroom` | 14 | forma | Mushroom / Cogumelo |
| `chicken_head` | 15 | forma | Chicken Head / Bico de pato |
| `needle` | 16 | forma | Needle Dial / Mostrador de ponteiro |

Chave de tradução: `variant.aeronautics_fly_by_instruments.<id>` (o nome é o mesmo em todos os módulos).

## Catálogo por tipo de módulo

A ordem é a ordem de exibição no seletor.

| Tipo (`module.type()`) | Variantes |
| --- | --- |
| `lamp` | `default`, `brass`, `andesite`, `industrial`, `jewel` |
| `lamp_2x1` | `default`, `brass`, `andesite`, `industrial`, `annunciator` |
| `buzzer` | `default`, `brass`, `andesite`, `industrial`, `horn` |
| `switch` | `default`, `brass`, `andesite`, `industrial`, `guarded` |
| `button` | `default`, `brass`, `andesite`, `industrial`, `mushroom` |
| `dial` | `default`, `brass`, `andesite`, `industrial`, `chicken_head` |
| `gauge` | `default`, `brass`, `andesite`, `industrial`, `needle` |
| `fms` | `default`, `brass`, `andesite` |
| `attitude_indicator` | `default`, `brass`, `andesite` |
| `attitude_indicator_3x3` | `default`, `brass`, `andesite` |
| `navigation_display`, `navigation_display_3x3` | `default`, `brass`, `andesite` |
| `altimeter_2x2`, `vertical_speed_indicator_2x2` | `default`, `brass`, `andesite` (o LED de alerta e a lente ficam) |
| `altimeter`, `vertical_speed_indicator` | `default` |
| `turn_coordinator_2x2` | `default`, `brass`, `andesite` |
| `turn_coordinator` | `default` |
| `eicas_tile` | `default`, `brass`, `andesite` (o acabamento também separa telas: só tiles iguais se fundem) |

FMS, Attitude, Navigation Display e os altímetro/VSI 2×2 já são de ferro no padrão, por isso não têm `industrial`.

## Nomes de arquivo (assets)

- **Modelo de bloco da variante:** `models/block/variants/<id>/<nome>.json`, com o **mesmo `<nome>`** do
  modelo padrão em `models/block/<nome>.json`. Toda peça que o módulo usa (carcaça, estados aceso/apagado,
  alavanca, tampa, knob, cunha, placa, modelo de item) existe na pasta da variante, mesmo que seja só um
  filho com `textures` trocadas.
- **Texturas da variante:** `textures/block/variants/<id>/...`.
- **Item:** o JSON de item existente (`models/item/<item>.json`) ganha overrides combinando
  `custom_model_data` (quando já existe) e `aeronautics_fly_by_instruments:variant`. Para a variante de
  número `N` e o `custom_model_data` `c`, o alvo é `block/variants/<id>/<o mesmo nome que o padrão usa para c>`; para `c = 0` (o ícone do
  inventário) o alvo é `item/variants/<id>/<item>`, um invólucro com esse modelo de bloco como `parent` e o
  mesmo `display` do item (o override troca o modelo inteiro: apontar direto para o bloco perde a escala da GUI).
  Overrides em ordem crescente de `N` e depois de `c` (vale o último que casar).
- **Fonte:** cada variante tem seu `.bbmodel` ou mapa de textura em `blockbench/<módulo>/variants/<id>/`, com
  README curto, e passa pelo mesmo export/preview do módulo.

O código resolve qualquer modelo por `(tipo, variante, nome)` tentando `block/variants/<id>/<nome>` e caindo
para `block/<nome>` se faltar.

## Contratos de forma com o renderer

| Forma | O que o código espera |
| --- | --- |
| `jewel`, `annunciator` | Mesma convenção de sprites da lâmpada (vidro, soquete e filamento em texturas separadas; o `LampModuleRenderer` classifica as faces pelo nome do arquivo do sprite, ignorando a pasta: `lamp_glass_red`, `lamp_glass_amber`, `lamp_filament_on`, `lamp_filament_off`, `lamp_filament_on_amber`) e os mesmos 4 estados (`_off`, `_on`, `_amber_off`, `_amber_on`). |
| `guarded` | Alavanca com o mesmo pivô e os mesmos limites de inclinação (±28°); o guarda faz parte da carcaça (`_off`/`_on`) e não pode cruzar o arco da alavanca. |
| `mushroom` | Tampa que afunda 1 px no estado `_cap_on`, como a padrão. |
| `chicken_head` | Knob girando no mesmo eixo vertical em (8, ·, 8) da padrão; a silhueta mostra o ângulo. |
| `needle` | Carcaça 10×4 com mostrador de pergaminho em arco; o ponteiro é desenhado pelo renderer. O README da forma declara centro do pivô, raio e ângulos mínimo e máximo, em unidades do modelo. |
| `horn` | Só modelo estático. |

## Contrato com o código

- **Persistência:** o módulo guarda o id em `PanelGrid.Module.variant` (NBT `Variant`, escrito só quando não é `default`).
  Um id que o tipo não oferece é lido como `default`. O item carrega o id no componente `aeronautics_fly_by_instruments:module_variant`
  (string; ausente no padrão, então itens padrão continuam empilhando).
- **Predicado de item:** `aeronautics_fly_by_instruments:variant` devolve o número global da tabela acima para qualquer item de módulo
  (0 sem componente). Os overrides combinam esse predicado com `custom_model_data`.
- **Resolução de modelos no cliente:** `ModuleVariantModels` registra, como modelos standalone, as peças padrão e cada peça de variante
  cujo JSON existir em `models/block/variants/<id>/<nome>.json`; o que faltar cai silenciosamente para `block/<nome>`. As peças
  usadas (nomes) estão em `ModuleVariantModels.PARTS`.
- **CC: Tweaked:** `getModules()`, `getSlot()` e `getOutputs()` trazem `variant` (somente leitura).
- **`needle`:** o renderer só desenha o ponteiro se `models/block/variants/needle/gauge_module_2x1.json` existir. Pivô, raio e
  ângulos estão em `GaugeModuleRenderer` (`NEEDLE_*`) e seguem o README da forma (pivô 8; 9,4, raio 2,4, −65° a +65°, 0° para o norte).
  Cor do ponteiro: `#2B2B2B` normal, `#724731` em caution, vermelho em warning.
