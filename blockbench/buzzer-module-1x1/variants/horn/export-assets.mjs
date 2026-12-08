// Mechanical export of the saved buzzer_module_1x1_horn.bbmodel (no regeneration).
// Writes models/block/variants/horn/buzzer_module_1x1.json and textures/block/variants/horn/buzzer_module.png.
import { exportShapeVariant } from '../../../_tools/shape-variants.mjs';

const report = exportShapeVariant({
  projectUrl: new URL('buzzer_module_1x1_horn.bbmodel', import.meta.url),
  variant: 'horn',
  models: { buzzer_module_1x1: { groups: ['buzzer'] } },
});
for (const [name, { cubes }] of Object.entries(report)) console.log(`Exported variants/horn/${name}: ${cubes} cubes.`);
