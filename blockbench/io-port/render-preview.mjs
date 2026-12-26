// Review render of the I/O Port, off and powered, as mounted on a floor (flat-lit, no AO).
//   node blockbench/io-port/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const quads = [...modelQuads({ model: 'io_port' }), ...modelQuads({ model: 'io_port_powered', at: [1, 0, -1] })];
writeFileSync(new URL('preview.png', import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 384 })));
console.log('Wrote blockbench/io-port/preview.png.');
