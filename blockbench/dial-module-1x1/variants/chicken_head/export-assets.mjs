// Mechanical export of the saved dial_module_1x1_chicken_head.bbmodel (no regeneration).
// Writes models/block/variants/chicken_head/dial_module_1x1_{housing,knob,item}.json and
// textures/block/variants/chicken_head/dial_module.png.
import { exportShapeVariant } from '../../../_tools/shape-variants.mjs';

const report = exportShapeVariant({
  projectUrl: new URL('dial_module_1x1_chicken_head.bbmodel', import.meta.url),
  variant: 'chicken_head',
  models: {
    dial_module_1x1_housing: { groups: ['housing'] },
    dial_module_1x1_knob: { groups: ['knob'] },
    dial_module_1x1_item: { groups: ['housing', 'knob'] },
  },
});
for (const [name, { cubes }] of Object.entries(report)) console.log(`Exported variants/chicken_head/${name}: ${cubes} cubes.`);
