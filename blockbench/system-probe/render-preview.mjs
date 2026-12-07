// Review render of the System Probe as mounted on a floor (flat-lit, no AO).
//   node blockbench/system-probe/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

writeFileSync(new URL('preview.png', import.meta.url),
  toPng(render(modelQuads({ model: 'system_probe' }), { yaw: 225, pitch: 30, scale: 512 })));
console.log('Wrote blockbench/system-probe/preview.png.');
