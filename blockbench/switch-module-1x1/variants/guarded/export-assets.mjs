// Mechanical export of the saved switch_module_1x1_guarded.bbmodel (no regeneration).
// Writes models/block/variants/guarded/switch_module_1x1_{off,on,lever,indicator,item}.json and
// textures/block/variants/guarded/switch_module{,_on}.png. The guard belongs to the housing (_off/_on).
import { exportShapeVariant } from '../../../_tools/shape-variants.mjs';

const lit = { switch_module: 'switch_module_on' };
const report = exportShapeVariant({
  projectUrl: new URL('switch_module_1x1_guarded.bbmodel', import.meta.url),
  variant: 'guarded',
  models: {
    switch_module_1x1_off: { groups: ['housing'] },
    switch_module_1x1_on: { groups: ['housing'], swap: lit },
    switch_module_1x1_lever: { groups: ['lever'] },
    switch_module_1x1_indicator: { groups: ['indicator'] },
    switch_module_1x1_item: { groups: ['housing', 'lever'] },
  },
});
for (const [name, { cubes }] of Object.entries(report)) console.log(`Exported variants/guarded/${name}: ${cubes} cubes.`);
