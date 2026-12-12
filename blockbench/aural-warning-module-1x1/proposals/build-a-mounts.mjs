// Proposal A (Cabin Grille) refined for every table mount, the way the Attitude Indicator does it (guide §9.2):
//   floor table (facing up)       -> `floor`: the cabin box, grille standing on the pilot side;
//   wall and ceiling (any other)  -> `flat`:  the same speaker lying down, grille on the face that looks out.
// A box with a standing grille only works when the pilot looks across the table: on a wall the grille would face the
// ceiling, on a ceiling it would face sideways. Both models share one 16x16 atlas and the LED strip.
// Writes a_floor.bbmodel, a_flat.bbmodel, renders/a_*.png and studio-a.html (interactive, no network).
//   node blockbench/aural-warning-module-1x1/proposals/build-a-mounts.mjs
import { writeFileSync, readFileSync, mkdirSync } from 'node:fs';
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../_tools/bbtools.mjs';
import { modelQuads, texture as sceneTexture, render, toPng } from '../../_tools/render-scene.mjs';

const HERE = new URL('./', import.meta.url);
const SURFACE = 4 / 16; // PanelCoordinates.SURFACE

// --- one atlas for both models -------------------------------------------------------------------------------
// Light from the north-west; outer edges in the dark end of each ramp. LED: dark lens off, light brass on.
const MAPS = {
  baseSide: ['zyyx'],
  baseTop: ['wxxw', 'xyyx', 'xyyx', '4MN2'],
  baseBottom: ['wxxw', 'xyyx', 'xyyx', 'wxxw'],
  // The grille: two dark slots around a brass slat. Standing on the floor model, lying on the flat one.
  grille: ['xyyx', '6556', 'wxxw'],
  // Floor box: back, sides (z by y), top lip.
  boxBack: ['5443', '4332', '3221'],
  boxSide: ['654', '543', '432'],
  boxTop: ['6776', '5665', '4554'],
  // Flat plate: 2 high brass band around the lying grille; the north (far) edge lit, the south edge in shadow.
  plateSideNS: ['6665', '4332'],
  plateSideEW: ['654', '432'],
};
const SPEAKING = { baseTop: ['wxxw', 'xyyx', 'xyyx', '4782'] };
const UV = {
  baseSide: [0, 0, 4, 1], baseTop: [4, 0, 8, 4], baseBottom: [8, 0, 12, 4],
  grille: [0, 4, 4, 7], boxBack: [4, 4, 8, 7], boxSide: [8, 4, 11, 7], boxTop: [12, 4, 16, 7],
  plateSideNS: [0, 7, 4, 9], plateSideEW: [4, 7, 7, 9],
};

const base = f => cube('base', [6, 0, 6], [10, 1, 10], {
  north: f('baseSide'), south: f('baseSide'), east: f('baseSide'), west: f('baseSide'),
  up: f('baseTop'), down: f('baseBottom'),
}, 1);
const MODELS = {
  floor: {
    title: 'Mesa de chão',
    notes: 'Caixa de latão 4×3×3 em pé, grade voltada para o piloto, LED rente à mesa na frente. 2 cubos, 4×4×4.',
    elements: f => [base(f), cube('box', [6, 1, 6], [10, 4, 9], {
      south: f('grille'), north: f('boxBack'), west: f('boxSide'), east: f('boxSide', true), up: f('boxTop'),
    }, 2)],
  },
  flat: {
    title: 'Parede e teto',
    notes: 'A mesma caixa deitada: placa de latão 4×2×3 com a grade na face que olha para fora, LED na faixa da frente. 2 cubos, 4×4×3.',
    elements: f => [base(f), cube('plate', [6, 1, 6], [10, 3, 9], {
      up: f('grille'), north: f('plateSideNS'), south: f('plateSideNS'), west: f('plateSideEW'), east: f('plateSideEW', true),
    }, 2)],
  },
};

const atlasOf = speaking => {
  const atlas = canvas(16, 16, 'w');
  for (const [key, map] of Object.entries({ ...MAPS, ...(speaking ? SPEAKING : {}) })) {
    const [u0, v0, u1, v1] = UV[key];
    checkMap(key, map, u1 - u0, v1 - v0);
    blit(atlas, map, u0, v0);
  }
  return atlas;
};
const decoded = atlas => {
  const data = new Uint8ClampedArray(16 * 16 * 4);
  atlas.forEach((row, y) => row.forEach((hex, x) => data.set([1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16))
    .concat(255), (y * 16 + x) * 4)));
  return { width: 16, height: 16, data };
};
const faceMaker = scale => (region, mirrored = false) => {
  let [u0, v0, u1, v1] = UV[region];
  if (mirrored) [u0, u1] = [u1, u0];
  return face(scale ? px(16, [u0, v0, u1, v1]) : [u0, v0, u1, v1], 0);
};
const jsonOf = name => ({
  textures: { 0: 'proposal:atlas', particle: 'proposal:atlas' },
  elements: MODELS[name].elements(faceMaker(false)).map(e => ({
    from: e.from, to: e.to,
    faces: Object.fromEntries(Object.entries(e.faces).filter(([, f]) => f.texture !== null)
      .map(([side, f]) => [side, { uv: f.uv, texture: '#0' }])),
  })),
});

// --- mounts: PanelCoordinates.fromPanel (the table base too, so it matches ModularTableRenderer.orient) -------------------------------------------------
const MOUNTS = {
  floor: { title: 'Chão', facing: 'up', from: p => p, view: { yaw: 205, pitch: 32 } },
  wall: { title: 'Parede', facing: 'north', from: ([x, y, z]) => [x, z, 1 - y], view: { yaw: 20, pitch: 15 } },
  ceiling: { title: 'Teto', facing: 'down', from: ([x, y, z]) => [x, 1 - y, 1 - z], view: { yaw: 200, pitch: -38 } },
};
const atCell = (column, row) => [(column + 0.5) / 3 - 0.5, SURFACE, (row + 0.5) / 3 - 0.5];
const mounted = (mount, quads) => quads.map(q => ({ ...q, corners: q.corners.map(MOUNTS[mount].from) }));

function scene(mount, model, speaking) {
  const atlas = decoded(atlasOf(speaking));
  const lookup = id => id === 'proposal:atlas' ? atlas : sceneTexture(id);
  const json = jsonOf(model);
  const solo = mounted(mount, modelQuads({ json, lookup }));
  const table = [
    ...mounted(mount, [
      ...modelQuads({ model: 'modular_table_base' }),
      ...modelQuads({ model: 'buzzer_module_1x1', offset: atCell(0, 1) }),
      ...modelQuads({ json, lookup, offset: atCell(1, 1) }),
      ...modelQuads({ model: speaking ? 'lamp_module_1x1_amber_on' : 'lamp_module_1x1_amber_off', offset: atCell(2, 1) }),
    ]),
  ];
  return { solo, table };
}

// --- outputs ---------------------------------------------------------------------------------------------------
mkdirSync(new URL('renders/', HERE), { recursive: true });
for (const name of Object.keys(MODELS)) {
  const elements = MODELS[name].elements(faceMaker(true));
  writeProject(new URL(`a_${name}.bbmodel`, HERE), {
    name: `aural_warning_module_1x1_${name}`, elements, groups: [group('aural_warning', [8, 0, 8], elements)],
    textures: [texture('aural_warning_module', 16, { source: atlasOf(false), particle: true })],
  });
}
writeFileSync(new URL('renders/a_atlas_idle.png', HERE), toPng(atlasOf(false)));
writeFileSync(new URL('renders/a_atlas_speaking.png', HERE), toPng(atlasOf(true)));

const studio = { textures: [], mounts: [] };
const textureIndex = new Map();
const texId = t => {
  if (!t) return -1;
  if (!textureIndex.has(t)) {
    textureIndex.set(t, studio.textures.length);
    studio.textures.push({ w: t.width, h: t.height, rgba: Buffer.from(t.data.buffer, t.data.byteOffset, t.data.byteLength).toString('base64') });
  }
  return textureIndex.get(t);
};
const pack = quads => quads.map(q => ({ c: q.corners.map(p => p.map(v => +v.toFixed(5))), uv: q.uvs.map(p => p.map(v => +v.toFixed(5))), t: texId(q.texture) }));

for (const [mount, def] of Object.entries(MOUNTS)) {
  const refined = mount === 'floor' ? 'floor' : 'flat';
  const entry = { id: mount, title: def.title, view: def.view, refined, model: MODELS[refined].title, notes: MODELS[refined].notes, states: {} };
  for (const speaking of [false, true]) {
    const tag = speaking ? 'speaking' : 'idle';
    const now = scene(mount, refined, speaking), before = scene(mount, 'floor', speaking);
    entry.states[tag] = { refined: { solo: pack(now.solo), table: pack(now.table) }, before: { solo: pack(before.solo), table: pack(before.table) } };
    const save = (file, quads, scale) => writeFileSync(new URL(`renders/${file}`, HERE),
      toPng(render(quads, { ...def.view, scale })));
    save(`a_${mount}_${tag}.png`, now.solo, 1024);
    save(`a_${mount}_${tag}_on_table.png`, now.table, 384);
  }
  studio.mounts.push(entry);
}
studio.atlas = { idle: `data:image/png;base64,${toPng(atlasOf(false)).toString('base64')}`,
  speaking: `data:image/png;base64,${toPng(atlasOf(true)).toString('base64')}` };

const template = readFileSync(new URL('studio-a.template.html', HERE), 'utf8');
writeFileSync(new URL('studio-a.html', HERE), template.replace('/*__STUDIO_DATA__*/null', JSON.stringify(studio)));
console.log('Wrote a_floor.bbmodel, a_flat.bbmodel, renders/a_*.png and studio-a.html.');
