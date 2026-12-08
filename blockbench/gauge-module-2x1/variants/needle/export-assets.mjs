// Mechanical export of the saved gauge_module_2x1_needle.bbmodel (no regeneration).
// Writes models/block/variants/needle/gauge_module_2x1.json and textures/block/variants/needle/gauge_module.png.
import { exportShapeVariant } from '../../../_tools/shape-variants.mjs';

const report = exportShapeVariant({
  projectUrl: new URL('gauge_module_2x1_needle.bbmodel', import.meta.url),
  variant: 'needle',
  models: { gauge_module_2x1: { groups: ['gauge'] } },
});
for (const [name, { cubes }] of Object.entries(report)) console.log(`Exported variants/needle/${name}: ${cubes} cubes.`);
