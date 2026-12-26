// Bootstrap of the I/O Port (v1, beta 6). Writes io_port.bbmodel.
// The sensor recipe (guide §8) in a smaller body than the System Probe, so it fits narrow faces: a brass mounting
// flange on the block it reads, an andesite body with a redstone slot on the four sides, and a brass cap with a
// 2 x 2 status core that is also where the Avionics Wire plugs in. Slot and core are dark while the output is off.
// Authored mounted on a floor (facing up); the blockstate turns it and the exporter seats it (depth and shift).
// Cuboids must match IoPortBlock.BOXES. Refine in Blockbench; do NOT rerun over a refined source.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

// --- One 32 x 32 atlas per state, 1 texel = 1 unit. Only the redstone pixels differ. ---------
const maps = powered => ({
  flangeTop: checkMap('flange top', ['66666665', '6wwwwww4', '6wwwwww4', '6wwwwww4', '6wwwwww4', '6wwwwww4',
    '6wwwwww4', '54444444'], 8, 8),
  flangeBottom: checkMap('flange bottom', ['wwwwwwww', 'wxxxxxxw', 'wx4xx4xw', 'wxxxxxxw', 'wxxxxxxw', 'wx4xx4xw',
    'wxxxxxxw', 'wwwwwwww'], 8, 8),
  flangeSide: checkMap('flange side', ['64555543'], 8, 1),
  bodyTop: checkMap('body top', ['FFFFFE', 'FDDDDC', 'FDDDDC', 'FDDDDC', 'FDDDDC', 'ECCCCB'], 6, 6),
  bodySide: checkMap('body side', ['FEEEED', powered ? 'DTUUTC' : 'DsrrsC', 'BBBBBA'], 6, 3),
  capSide: checkMap('cap side', ['5443'], 4, 1),
  capTop: checkMap('cap top', powered ? ['6554', '5UT3', '5TR3', '4332'] : ['6554', '5sr3', '5rs3', '4332'], 4, 4),
});
const UV = {
  flangeTop: [0, 0, 8, 8], flangeBottom: [8, 0, 16, 8], bodyTop: [16, 0, 22, 6], bodySide: [16, 6, 22, 9],
  flangeSide: [0, 8, 8, 9], capTop: [8, 8, 12, 12], capSide: [12, 8, 16, 9],
};
const atlas = powered => {
  const result = canvas(32, 32, 'w');
  for (const [key, map] of Object.entries(maps(powered))) blit(result, map, UV[key][0], UV[key][1]);
  return result;
};

const textures = [
  texture('io_port', 32, { source: atlas(false), particle: true }),
  texture('io_port_powered', 32, { source: atlas(true) }),
];
const uv = region => px(32, UV[region]);
const sides = region => Object.fromEntries(['north', 'south', 'east', 'west'].map(s => [s, face(uv(region), 0)]));
const elements = [
  cube('flange', [4, 0, 4], [12, 1, 12],
    { ...sides('flangeSide'), up: face(uv('flangeTop'), 0), down: face(uv('flangeBottom'), 0) }, 1),
  // No down face: it sits on the flange.
  cube('body', [5, 1, 5], [11, 4, 11], { ...sides('bodySide'), up: face(uv('bodyTop'), 0) }, 2),
  cube('cap', [6, 4, 6], [10, 5, 10], { ...sides('capSide'), up: face(uv('capTop'), 0) }, 3),
];
const groups = [group('io_port', [8, 0, 8], elements)];
writeProject(new URL('io_port.bbmodel', import.meta.url), { name: 'io_port', elements, groups, textures });
console.log(`Wrote io_port.bbmodel: ${elements.length} cubes, ${textures.length} textures.`);
