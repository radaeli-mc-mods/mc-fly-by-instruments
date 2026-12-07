// Bootstrap of the Gauge Module 2x1 (minimal v1, Beta 4). Writes gauge_module_2x1.bbmodel.
// One dark-metal housing with a 1 px brass rim around a dark lens window; the fill bar is not part of the model:
// the table renderer draws it over the lens as a lit display (guide §9.4, animated screen content).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 10 x 4 footprint, 2 high (guide §9.2).
// The visual is a placeholder to be redesigned later; refine in Blockbench, do NOT rerun over a refined source.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

// --- One 16 x 16 atlas, 1 texel = 1 unit ----------------------------------------------------
const MAPS = {
  // Brass rim lit from the top-left around the 8 x 2 lens (z 7..9, x 4..12).
  housingTop: checkMap('housing top', ['6666666665', '6LLLLLLLL4', '5MMMMMMMM4', '5444444443'], 10, 4),
  housingBottom: checkMap('housing bottom', ['wxxxxxxxxw', 'xyyyyyyyyx', 'xyyyyyyyyx', 'wxxxxxxxxw'], 10, 4),
  sideLong: checkMap('long side', ['zzzzzzzzzy', 'xxxxxxxxxw'], 10, 2),
  sideShort: checkMap('short side', ['zzzy', 'xxxw'], 4, 2),
};
const UV = {
  housingTop: [0, 0, 10, 4], housingBottom: [0, 4, 10, 8], sideLong: [0, 8, 10, 10], sideShort: [10, 0, 14, 2],
};
const atlas = canvas(16, 16, 'w');
for (const [key, map] of Object.entries(MAPS)) blit(atlas, map, UV[key][0], UV[key][1]);

const textures = [texture('gauge_module', 16, { source: atlas, particle: true })];
const uv = region => px(16, UV[region]);
const elements = [
  cube('housing', [3, 0, 6], [13, 2, 10], {
    north: face(uv('sideLong'), 0), south: face(uv('sideLong'), 0),
    east: face(uv('sideShort'), 0), west: face(uv('sideShort'), 0),
    up: face(uv('housingTop'), 0), down: face(uv('housingBottom'), 0),
  }, 1),
];
const groups = [group('gauge', [8, 0, 8], elements)];
writeProject(new URL('gauge_module_2x1.bbmodel', import.meta.url),
  { name: 'gauge_module_2x1', elements, groups, textures });
console.log(`Wrote gauge_module_2x1.bbmodel: ${elements.length} cubes, ${textures.length} texture.`);
