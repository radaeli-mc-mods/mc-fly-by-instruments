// Three design proposals for the Aural Warning Module 1x1 (v0.6.0-beta.1), for review before one is chosen.
// For each proposal: a bootstrap .bbmodel (idle texture), static renders (alone and on a table between the Buzzer
// and a lit lamp, idle and speaking) and the data of the interactive studio (studio.html).
//   node blockbench/aural-warning-module-1x1/proposals/build-proposals.mjs
// Guide: docs/visual-design-guide.md §9 (1x1 housing 4x4, 2-4 high, 2-5 cubes, one 16x16 atlas, 100% palette).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8. Z low (north) is the panel's far side; the
// pilot looks from the south. Light from the north-west, outer edges in the dark end of each ramp.
// Nothing here is exported to src/main/resources: the chosen proposal gets its own create-base-model.mjs.
import { writeFileSync, readFileSync, mkdirSync } from 'node:fs';
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../_tools/bbtools.mjs';
import { modelQuads, texture as sceneTexture, render, toPng } from '../../_tools/render-scene.mjs';

const HERE = new URL('./', import.meta.url);
const SURFACE = 4 / 16; // PanelCoordinates.SURFACE

// --- proposals -----------------------------------------------------------------------------------------------
// Each: maps (keyed regions of the 16x16 atlas), uv (atlas rectangles), led (regions whose speaking map differs),
// elements(uv) -> cubes with faces as [region, mirrored?].
const PROPOSALS = [
  {
    id: 'a_cabin_grille',
    title: 'A · Cabin Grille',
    pitch: 'Alto-falante de cabine voltado para o piloto: caixa de latão com duas fendas na face sul e LED rente à mesa, na frente.',
    notes: [
      'Base de metal escuro 4×4×1 + caixa de latão 4×3×3 recuada para o norte, com duas fendas escuras na face que olha para o piloto.',
      'LED âmbar de 2 px pintado na faixa sul do tampo da base, à frente da caixa (apagado em lente escura).',
      'Pistas contra o Buzzer: material dominante latão (Buzzer = metal escuro), grade vertical frontal (Buzzer = grade no topo), silhueta em degrau para trás, LED.',
      '2 cubos, 4×4×4, atlas 16×16.',
    ],
    maps: {
      baseSide: ['zyyx'],
      baseTop: ['wxxw', 'xyyx', 'xyyx', '4MN2'],
      baseBottom: ['wxxw', 'xyyx', 'xyyx', 'wxxw'],
      // Grille facing the pilot: two dark slots around a brass slat (the top face is the upper lip).
      grille: ['xyyx', '6556', 'wxxw'],
      grilleBack: ['5443', '4332', '3221'],
      grilleSide: ['654', '543', '432'],
      grilleTop: ['6776', '5665', '4554'],
    },
    speaking: { baseTop: ['wxxw', 'xyyx', 'xyyx', '4782'] },
    uv: {
      baseSide: [0, 0, 4, 1], baseTop: [4, 0, 8, 4], baseBottom: [8, 0, 12, 4],
      grille: [0, 4, 4, 7], grilleBack: [4, 4, 8, 7], grilleSide: [8, 4, 11, 7], grilleTop: [12, 4, 16, 7],
    },
    elements: f => [
      cube('base', [6, 0, 6], [10, 1, 10], {
        north: f('baseSide'), south: f('baseSide'), east: f('baseSide'), west: f('baseSide'),
        up: f('baseTop'), down: f('baseBottom'),
      }, 1),
      cube('grille', [6, 1, 6], [10, 4, 9], {
        south: f('grille'), north: f('grilleBack'), west: f('grilleSide'), east: f('grilleSide', true),
        up: f('grilleTop'),
      }, 2),
    ],
  },
  {
    id: 'b_brass_cone',
    title: 'B · Brass Cone',
    pitch: 'Alto-falante clássico visto de cima: cone escuro com cúpula de latão no centro, LED na frente.',
    notes: [
      'Carcaça 4×4×2 de metal escuro com faixa de latão no alto das laterais (o aro da família dos módulos).',
      'Cone pintado no tampo na rampa da lente escura, mais claro a noroeste; cúpula de latão 2×2×1 no centro.',
      'LED âmbar de 2 px na face sul (lado do piloto), lido de frente mesmo em mesa de parede.',
      'Pistas contra o Buzzer: cone escuro em anel (Buzzer = tampa xadrez), cúpula de latão brilhante, faixa de latão nas laterais, LED. 2 cubos, 4×4×3.',
    ],
    maps: {
      side: ['6554', 'xyyw'],
      front: ['6554', 'xNMw'],
      top: ['VQQO', 'Q..N', 'Q..M', 'ONML'],
      bottom: ['wxxw', 'xyyx', 'xyyx', 'wxxw'],
      capSide: ['64'],
      capTop: ['87', '75'],
    },
    speaking: { front: ['6554', 'x78w'] },
    uv: {
      side: [0, 0, 4, 2], front: [4, 0, 8, 2], top: [8, 0, 12, 4], bottom: [12, 0, 16, 4],
      capSide: [0, 4, 2, 5], capTop: [2, 4, 4, 6],
    },
    elements: f => [
      cube('housing', [6, 0, 6], [10, 2, 10], {
        north: f('side'), south: f('front'), east: f('side'), west: f('side'), up: f('top'), down: f('bottom'),
      }, 1),
      cube('dust_cap', [7, 2, 7], [9, 3, 9], {
        north: f('capSide'), south: f('capSide'), east: f('capSide'), west: f('capSide'), up: f('capTop'),
      }, 2),
    ],
  },
  {
    id: 'c_avionics_intercom',
    title: 'C · Avionics Intercom',
    pitch: 'Filhote do Avionics Computer: caixa de ferro industrial com fendas e uma barra de status de latão.',
    notes: [
      'Carcaça 4×4×2 de ferro industrial (família do Avionics Computer, dono do motor de callouts) com duas fendas escuras no tampo.',
      'Barra de latão 4×1×1 na borda norte com janela de LED de 2 px no topo e na face sul: aparece de cima e de frente.',
      'Pistas contra o Buzzer: material ferro (cinza quente), fendas horizontais, barra de status elevada atrás, LED duplo.',
      '2 cubos, 4×4×3, atlas 16×16.',
    ],
    maps: {
      side: ['vqqp', 'ponn'],
      top: ['qqqq', 'Wwwq', 'vqqp', 'qwwo'],
      bottom: ['nooo', 'oppo', 'oppo', 'nooo'],
      barTop: ['6NM4'],
      barFront: ['5NM3'],
      barSide: ['4'],
    },
    speaking: { barTop: ['6784'], barFront: ['5783'] },
    uv: {
      side: [0, 0, 4, 2], top: [4, 0, 8, 4], bottom: [8, 0, 12, 4],
      barTop: [0, 4, 4, 5], barFront: [0, 5, 4, 6], barSide: [4, 4, 5, 5],
    },
    elements: f => [
      cube('housing', [6, 0, 6], [10, 2, 10], {
        north: f('side'), south: f('side'), east: f('side'), west: f('side'), up: f('top'), down: f('bottom'),
      }, 1),
      cube('status_bar', [6, 2, 6], [10, 3, 7], {
        north: f('barFront'), south: f('barFront'), east: f('barSide'), west: f('barSide'), up: f('barTop'),
      }, 2),
    ],
  },
];

// --- build -----------------------------------------------------------------------------------------------------
const size = map => [map[0].length, map.length];
function atlasOf(proposal, speaking) {
  const atlas = canvas(16, 16, 'w');
  for (const [key, map] of Object.entries({ ...proposal.maps, ...(speaking ? proposal.speaking : {}) })) {
    const [u0, v0, u1, v1] = proposal.uv[key];
    checkMap(`${proposal.id} ${key}`, map, u1 - u0, v1 - v0);
    blit(atlas, map, u0, v0);
  }
  return atlas;
}
const decoded = atlas => {
  const data = new Uint8ClampedArray(16 * 16 * 4);
  atlas.forEach((row, y) => row.forEach((hex, x) => data.set([1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16))
    .concat(255), (y * 16 + x) * 4)));
  return { width: 16, height: 16, data };
};

// Face helper: uv in atlas units (16) for the model JSON; bbmodel uses px(16, ...).
const faceMaker = (proposal, scale) => (region, mirrored = false, rotation = 0) => {
  let [u0, v0, u1, v1] = proposal.uv[region];
  if (mirrored) [u0, u1] = [u1, u0];
  const uv = scale ? px(16, [u0, v0, u1, v1]) : [u0, v0, u1, v1];
  return rotation ? { ...face(uv, 0), rotation } : face(uv, 0);
};

const studio = { proposals: [], textures: [] };
const textureIndex = new Map();
const texId = t => {
  if (!t) return -1;
  if (!textureIndex.has(t)) {
    textureIndex.set(t, studio.textures.length);
    studio.textures.push({ w: t.width, h: t.height, rgba: Buffer.from(t.data.buffer, t.data.byteOffset, t.data.byteLength).toString('base64') });
  }
  return textureIndex.get(t);
};
const pack = quads => quads.map(q => ({
  c: q.corners.map(p => p.map(v => +v.toFixed(5))), uv: q.uvs.map(p => p.map(v => +v.toFixed(5))), t: texId(q.texture),
}));
const atCell = (column, row) => [(column + 0.5) / 3 - 0.5, SURFACE, (row + 0.5) / 3 - 0.5];

mkdirSync(new URL('renders/', HERE), { recursive: true });
const save = (name, quads, view) => writeFileSync(new URL(`renders/${name}`, HERE),
  toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));

for (const proposal of PROPOSALS) {
  // .bbmodel bootstrap (idle texture; the speaking atlas only swaps the LED pixels listed in `speaking`).
  const bbElements = proposal.elements(faceMaker(proposal, true));
  writeProject(new URL(`${proposal.id}.bbmodel`, HERE), {
    name: `aural_warning_module_1x1_${proposal.id}`, elements: bbElements,
    groups: [group('aural_warning', [8, 0, 8], bbElements)],
    textures: [texture('aural_warning_module', 16, { source: atlasOf(proposal, false), particle: true })],
  });
  writeFileSync(new URL(`renders/${proposal.id}_atlas_idle.png`, HERE), toPng(atlasOf(proposal, false)));
  writeFileSync(new URL(`renders/${proposal.id}_atlas_speaking.png`, HERE), toPng(atlasOf(proposal, true)));

  const json = {
    textures: { 0: 'proposal:atlas', particle: 'proposal:atlas' },
    elements: proposal.elements(faceMaker(proposal, false)).map(e => ({
      from: e.from, to: e.to,
      faces: Object.fromEntries(Object.entries(e.faces).filter(([, f]) => f.texture !== null)
        .map(([side, f]) => [side, { uv: f.uv, texture: '#0', ...(f.rotation ? { rotation: f.rotation } : {}) }])),
    })),
  };
  const states = {};
  for (const speaking of [false, true]) {
    const atlas = decoded(atlasOf(proposal, speaking));
    const lookup = id => id === 'proposal:atlas' ? atlas : sceneTexture(id);
    const solo = modelQuads({ json, lookup });
    const table = [
      ...modelQuads({ model: 'modular_table_base' }),
      ...modelQuads({ model: 'buzzer_module_1x1', offset: atCell(0, 1) }),
      ...modelQuads({ json, lookup, offset: atCell(1, 1) }),
      ...modelQuads({ model: speaking ? 'lamp_module_1x1_amber_on' : 'lamp_module_1x1_amber_off', offset: atCell(2, 1) }),
    ];
    const tag = speaking ? 'speaking' : 'idle';
    save(`${proposal.id}_${tag}.png`, solo, { scale: 1024 });
    save(`${proposal.id}_${tag}_front.png`, solo, { scale: 1024, yaw: 160, pitch: 20 });
    save(`${proposal.id}_${tag}_on_table.png`, table, { scale: 384 });
    states[tag] = { solo: pack(solo), table: pack(table) };
  }
  const cubes = bbElements.length;
  const height = Math.max(...bbElements.map(e => e.to[1]));
  studio.proposals.push({ id: proposal.id, title: proposal.title, pitch: proposal.pitch, notes: proposal.notes,
    stats: `${cubes} cubos · 4×4×${height} · atlas 16×16`, states,
    atlas: Object.fromEntries([['idle', false], ['speaking', true]].map(([k, on]) =>
      [k, `data:image/png;base64,${toPng(atlasOf(proposal, on)).toString('base64')}`])) });
  console.log(`${proposal.id}: ${cubes} cubes, ${height} high.`);
}

const template = readFileSync(new URL('studio.template.html', HERE), 'utf8');
writeFileSync(new URL('studio.html', HERE), template.replace('/*__STUDIO_DATA__*/null', JSON.stringify(studio)));
console.log('Wrote blockbench/aural-warning-module-1x1/proposals/studio.html and renders/.');
