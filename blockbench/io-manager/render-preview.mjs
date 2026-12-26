// Review render of the I/O Manager: front and back (flat-lit, no AO). The top needs Create's brass casing in
// reference/create-textures/ (outside git).
//   node blockbench/io-manager/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const quads = [...modelQuads({ model: 'io_manager' }), ...modelQuads({ model: 'io_manager', y: 180, at: [1.5, 0, -1.5] })];
writeFileSync(new URL('preview.png', import.meta.url), toPng(render(quads, { yaw: 215, pitch: 30, scale: 192 })));
console.log('Wrote blockbench/io-manager/preview.png.');
