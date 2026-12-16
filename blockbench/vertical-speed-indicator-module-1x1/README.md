# Vertical Speed Indicator 1×1 (v1)

Mesma carcaça do [Altimeter Module](../altimeter-module-1x1/README.md) (proposta A "Vidro do Attitude", 2026-12-15):
base de metal escuro + bloco de vidro com aro de latão e lente 4×4 no topo, 4×4×2, 2 cubos, um modelo para todas as
montagens. A geometria e os mapas de pixel vêm de `../altimeter-module-1x1/housing.mjs`; a face sul é lisa (o VSI
não tem LED de alerta). Atlas `vertical_speed_indicator_module`, 16×16, 100% paleta.

A tela (`VsiDisplayLayout`) e os renders estão no README do altímetro.

```powershell
node blockbench/vertical-speed-indicator-module-1x1/create-base-model.mjs   # só para recriar do zero
node blockbench/vertical-speed-indicator-module-1x1/export-assets.mjs
```


Cunha da mesa de chão (2026-12-16): `vertical_speed_indicator_module_1x1_desk.bbmodel`, a mesma da do altímetro,
mesmo atlas; `custom_model_data` 1 (plano) e 2 (cunha) do item; o ícone é o [item próprio](../altitude-instrument-items/README.md).
