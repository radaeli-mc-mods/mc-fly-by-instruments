// Mechanical export of the saved button_module_1x1_mushroom.bbmodel (no regeneration).
// Writes models/block/variants/mushroom/button_module_1x1_{housing,cap_off,cap_on,item}.json and
// textures/block/variants/mushroom/button_module{,_on}.png.
import { exportShapeVariant } from '../../../_tools/shape-variants.mjs';

const report = exportShapeVariant({
  projectUrl: new URL('button_module_1x1_mushroom.bbmodel', import.meta.url),
  variant: 'mushroom',
  models: {
    button_module_1x1_housing: { groups: ['housing'] },
    button_module_1x1_cap_off: { groups: ['cap'] },
    button_module_1x1_cap_on: { groups: ['cap'], swap: { button_module: 'button_module_on' } },
    button_module_1x1_item: { groups: ['housing', 'cap'] },
  },
});
for (const [name, { cubes }] of Object.entries(report)) console.log(`Exported variants/mushroom/${name}: ${cubes} cubes.`);
