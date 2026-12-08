// Mechanical export of the saved lamp_module_2x1_annunciator.bbmodel (no regeneration).
// Writes models/block/variants/annunciator/lamp_module_2x1_{off,on,amber_off,amber_on}.json and the variant's PNGs
// in textures/block/variants/annunciator/ (sprite file names = the default lamp's, a contract with LampModuleRenderer).
import { exportShapeVariant } from '../../../_tools/shape-variants.mjs';

const states = {
  lamp_module_2x1_off: {}, lamp_module_2x1_on: { lamp_filament_off: 'lamp_filament_on' },
  // Amber (Caution, GPWS INOP): only the glass and the lit filament change, as on the default lamp.
  lamp_module_2x1_amber_off: { lamp_glass_red: 'lamp_glass_amber' },
  lamp_module_2x1_amber_on: { lamp_glass_red: 'lamp_glass_amber', lamp_filament_off: 'lamp_filament_on_amber' },
};
const report = exportShapeVariant({
  projectUrl: new URL('lamp_module_2x1_annunciator.bbmodel', import.meta.url),
  variant: 'annunciator',
  renderType: 'minecraft:translucent',
  models: Object.fromEntries(Object.entries(states).map(([name, swap]) => [name, { groups: ['frame', 'lens'], swap }])),
});
for (const [name, { cubes }] of Object.entries(report)) console.log(`Exported variants/annunciator/${name}: ${cubes} cubes.`);
