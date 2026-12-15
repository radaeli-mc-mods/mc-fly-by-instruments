// Three design directions for the two new 1x1 table modules of v0.6.0-beta.3: the Altimeter Module and the
// Vertical Speed Indicator. Each direction draws both modules in the same language, so they read as a pair, and
// tells them apart by the physical altitude-alert LED (altimeter only) and by what the screen draws.
// For each proposal and module: a bootstrap .bbmodel per mount, the 16x16 atlas (LED off and on for the altimeter),
// static renders, and the data of the interactive studio (studio.html).
//   node blockbench/altimeter-module-1x1/proposals/build-proposals.mjs
// Guide: docs/visual-design-guide.md §9 (1x1 housing 4x4, 2-4 high, 2-5 cubes, one 16x16 atlas, 100% palette,
// screen content drawn by the renderer, §9.4). Modelled with the table facing up: rests on Y 0, centred on X/Z 8.
// Z low (north) is the panel's far side; the pilot looks from the south. Light from the north-west, outer edges in
// the dark end of each ramp. Nothing here is exported to src/main/resources.
import { writeFileSync, readFileSync, mkdirSync } from 'node:fs';
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap, PALETTE } from '../../_tools/bbtools.mjs';
import { modelQuads, texture as sceneTexture, render, toPng } from '../../_tools/render-scene.mjs';

const HERE = new URL('./', import.meta.url);
const SURFACE = 4 / 16; // PanelCoordinates.SURFACE
const KINDS = { alt: 'altimeter_module', vsi: 'vertical_speed_indicator_module' };

// --- proposals -----------------------------------------------------------------------------------------------
// maps: shared regions; alt / vsi: regions that differ per module; ledOn: altimeter regions with the LED lit.
// models.floor / models.flat: cubes for the floor table and for wall + ceiling (same list when one model serves all).
// display: per mount, the face the renderer draws on and the part of it, in face fractions (u0, v0, u1, v1).
const PROPOSALS = [
  {
    id: 'a_attitude_glass',
    letter: 'A',
    title: 'A · Vidro do Attitude',
    tag: 'Lente plana, tela acesa',
    pitch: 'A mesma tela do Attitude Indicator e do Navigation Display, em miniatura: lente 4×4 em todo o topo, mostrador redondo desenhado pelo renderer.',
    notes: [
      '<b>Carcaça</b> base de metal escuro 4×4×1 + bloco de vidro 4×4×1 com aro de latão na faixa das laterais (como o seletor 1×1); a lente ocupa o topo inteiro.',
      '<b>Tela</b> cores do <code>AttitudeDisplayLayout</code>: azul de schematic de dia, ardósia à noite, marcas chumbo/creme, latão só no ponteiro e no bug.',
      '<b>Altímetro</b> mostrador de 100 b por volta, janela de tambor com o valor completo, bug da altitude selecionada, LED âmbar de alerta na base.',
      '<b>VSI</b> zero às 9 h, escala 0 / 2 / 5 / 10 / 20 b/s em arco, sobe por cima e desce por baixo.',
      '<b>Montagem</b> um modelo só para chão, parede e teto; na mesa de chão conta com a inclinação do Table Holder.',
    ],
    lens: { alt: [4, 4], vsi: [4, 4] },
    uv: {
      baseNW: [0, 0, 4, 1], baseE: [4, 0, 8, 1], baseS: [8, 0, 12, 1], rimNW: [0, 1, 4, 2], rimSE: [4, 1, 8, 2],
      lens: [0, 2, 4, 6], bottom: [4, 2, 8, 6],
    },
    maps: {
      baseNW: ['zyyx'], baseE: ['yxxw'], rimNW: ['6554'], rimSE: ['5443'],
      // Dark lens: mid-tone rim, light top-left, one blue glint (guide §8.3). The renderer draws over it.
      lens: ['VQON', 'QYNM', 'ONML', 'NMLL'],
      bottom: ['wxxw', 'xyyx', 'xyyx', 'wxxw'],
    },
    alt: { baseS: ['xMNw'] },
    vsi: { baseS: ['yxxw'] },
    ledOn: { baseS: ['x78w'] },
    models: {
      floor: f => [
        cube('base', [6, 0, 6], [10, 1, 10], {
          north: f('baseNW'), west: f('baseNW'), east: f('baseE'), south: f('baseS'), down: f('bottom'),
        }, 1),
        cube('glass', [6, 1, 6], [10, 2, 10], {
          north: f('rimNW'), west: f('rimNW'), east: f('rimSE'), south: f('rimSE'), up: f('lens'),
        }, 2),
      ],
    },
    display: { floor: { element: 'glass', side: 'up', rect: [0, 0, 1, 1] } },
  },
  {
    id: 'b_parchment_gauge',
    letter: 'B',
    title: 'B · Mostrador de pergaminho',
    tag: 'Gauge do Create, ponteiro do renderer',
    pitch: 'Mostrador de pergaminho pintado com marcas cinza (cor de leitura, §6) e ponteiro desenhado pelo renderer, como a forma needle do Gauge 2×1.',
    notes: [
      '<b>Carcaça</b> caixa de latão em pé voltada para o piloto, escorada por um calço atrás (mesa de chão); na parede e no teto, base escura + placa de latão deitada.',
      '<b>Mostrador</b> pergaminho 4×4 pintado no atlas, luz do noroeste; o ponteiro de metal escuro (0,5 de largura) e o bug vêm do renderer, como no Gauge <code>needle</code>.',
      '<b>Altímetro</b> marcas em 0, 25 e 75; janela escura 2×1 embaixo com os dígitos acesos; LED âmbar no topo da caixa.',
      '<b>VSI</b> zero às 9 h, vão de metal escuro às 3 h onde o ponteiro não chega (como o seletor 1×1); bandeira OFF vermelha sem leitura.',
      '<b>Leitura</b> pergaminho é iluminado pelo mundo: some à noite. Os dígitos da janela são display aceso.',
    ],
    lens: { alt: [2, 1], vsi: [4, 4] },
    uv: {
      dial: [0, 0, 4, 4], boxBack: [4, 0, 8, 4], boxSide: [8, 0, 11, 4], boxTop: [11, 0, 15, 3],
      braceTop: [0, 4, 4, 5], braceBack: [4, 4, 8, 6], braceSide: [8, 4, 9, 6],
      fbaseNW: [0, 5, 4, 6], fbaseE: [0, 6, 4, 7], fbaseS: [4, 6, 8, 7], frimNW: [9, 4, 13, 5], frimSE: [9, 5, 13, 6],
      bottom: [12, 6, 16, 10],
    },
    maps: {
      boxBack: ['5443', '4332', '4332', '3221'],
      boxSide: ['654', '543', '543', '432'],
      braceTop: ['5665'], braceBack: ['4332', '3221'], braceSide: ['4', '3'],
      fbaseNW: ['zyyx'], fbaseE: ['yxxw'], frimNW: ['7665'], frimSE: ['5443'],
      bottom: ['wxxw', 'xyyx', 'xyyx', 'wxxw'],
    },
    alt: {
      // Parchment lit from the north-west; dark mark at 0 (top), light marks at 25 and 75; drum window at the bottom.
      dial: ['KPPJ', 'XJIX', 'XIHX', 'HNMG'],
      boxTop: ['6776', '5665', '4MN4'],
      fbaseS: ['xMNw'],
    },
    vsi: {
      // Zero mark at 9 o'clock (west), dark-metal gap at 3 o'clock where the needle never goes (as on the dial 1x1).
      dial: ['KJJI', 'PJIy', 'PIHy', 'IHHG'],
      boxTop: ['6776', '5665', '4554'],
      fbaseS: ['yxxw'],
    },
    ledOn: { boxTop: ['6776', '5665', '4784'], fbaseS: ['x78w'] },
    models: {
      floor: f => [
        cube('box', [6, 0, 7], [10, 4, 10], {
          south: f('dial'), north: f('boxBack'), west: f('boxSide'), east: f('boxSide', true), up: f('boxTop'),
        }, 1),
        cube('brace', [6, 0, 6], [10, 2, 7], {
          up: f('braceTop'), north: f('braceBack'), west: f('braceSide'), east: f('braceSide', true),
        }, 2),
      ],
      flat: f => [
        cube('base', [6, 0, 6], [10, 1, 10], {
          north: f('fbaseNW'), west: f('fbaseNW'), east: f('fbaseE'), south: f('fbaseS'), down: f('bottom'),
        }, 1),
        cube('dial_plate', [6, 1, 6], [10, 2, 10], {
          north: f('frimNW'), west: f('frimNW'), east: f('frimSE'), south: f('frimSE'), up: f('dial'),
        }, 2),
      ],
    },
    display: {
      floor: { element: 'box', side: 'south', rect: [0, 0, 1, 1] },
      flat: { element: 'dial_plate', side: 'up', rect: [0, 0, 1, 1] },
    },
  },
  {
    id: 'c_drum_cabin',
    letter: 'C',
    title: 'C · Tambor de cabine',
    tag: 'Números primeiro, tela de pé',
    pitch: 'Leitura arcade: o número grande manda. Tela de pé 4×3 voltada para o piloto, na silhueta já aprovada do Aural Warning (base + caixa em pé), com fundo escuro de tambor a qualquer hora.',
    notes: [
      '<b>Carcaça</b> base de metal escuro 4×4×1 + caixa escura 4×3×3 em pé nas três fileiras de trás, aro de latão nas laterais e lábio de latão pintado na borda de cima da tela; na parede e no teto, a mesma caixa deitada (4×4×3).',
      '<b>Sem viseira</b> uma viseira de 1 unidade sobre 3 de tela escondia ⅓ dela vista de cima; o lábio fica pintado no topo da caixa.',
      '<b>Tela</b> lente 4×3 (48×36 DP), fundo de tambor <code>#20232A</code> de dia e de noite, dígitos creme, latão no bug e no ponteiro.',
      '<b>Altímetro</b> quatro dígitos de tambor em 1,5 DP (o último rola), fita curta de ±50 b com o bug, referência e altitude selecionada embaixo; LED âmbar na faixa da frente da base, como o Aural Warning.',
      '<b>VSI</b> fita vertical não linear (0 / 2 / 5 / 10 / 20) à esquerda e valor digital grande à direita.',
      '<b>Diverge do plano</b> troca o mostrador redondo por tambor e fita: mais legível em 4 unidades, menos “relógio”.',
    ],
    lens: { alt: [4, 3], vsi: [4, 3] },
    uv: {
      baseSide: [0, 0, 4, 1], baseTop: [4, 0, 8, 4], bottom: [8, 0, 12, 4], screen: [0, 1, 4, 4],
      boxBack: [12, 0, 16, 3], boxSide: [12, 3, 15, 6], boxTop: [0, 4, 4, 7],
      plateN: [4, 4, 8, 6], plateS: [8, 4, 12, 6], plateEW: [4, 6, 7, 8],
    },
    maps: {
      baseSide: ['zyyx'],
      bottom: ['wxxw', 'xyyx', 'xyyx', 'wxxw'],
      // Dark lens, mid-tone rim, light top-left, one blue glint; the renderer draws over it.
      screen: ['VYON', 'QNML', 'NMLL'],
      boxBack: ['zyyx', 'yxxw', 'xwww'],
      boxSide: ['655', 'zyy', 'yxw'],
      // Brass lip along the south edge, over the screen (the Attitude Indicator's lip, without an overhang).
      boxTop: ['zyyx', 'yxxw', '6776'],
      plateN: ['6554', 'zyyx'], plateS: ['5443', 'yxxw'], plateEW: ['654', 'yyx'],
    },
    // Base top: rows 0-2 sit under the box; row 3 is the strip in front of it (LED on the altimeter).
    alt: { baseTop: ['wxxw', 'xyyx', 'xyyx', '4MN2'] },
    vsi: { baseTop: ['wxxw', 'xyyx', 'xyyx', '5443'] },
    ledOn: { baseTop: ['wxxw', 'xyyx', 'xyyx', '4782'] },
    models: {
      floor: f => [
        cube('base', [6, 0, 6], [10, 1, 10], {
          north: f('baseSide'), south: f('baseSide'), east: f('baseSide'), west: f('baseSide'),
          up: f('baseTop'), down: f('bottom'),
        }, 1),
        cube('box', [6, 1, 6], [10, 4, 9], {
          south: f('screen'), north: f('boxBack'), west: f('boxSide'), east: f('boxSide', true), up: f('boxTop'),
        }, 2),
      ],
      flat: f => [
        cube('base', [6, 0, 6], [10, 1, 10], {
          north: f('baseSide'), south: f('baseSide'), east: f('baseSide'), west: f('baseSide'),
          up: f('baseTop'), down: f('bottom'),
        }, 1),
        cube('plate', [6, 1, 6], [10, 3, 9], {
          up: f('screen'), north: f('plateN'), south: f('plateS'), west: f('plateEW'), east: f('plateEW', true),
        }, 2),
      ],
    },
    display: {
      floor: { element: 'box', side: 'south', rect: [0, 0, 1, 1] },
      flat: { element: 'plate', side: 'up', rect: [0, 0, 1, 1] },
    },
  },
];

// --- atlas -----------------------------------------------------------------------------------------------------
function atlasOf(p, kind, lit) {
  const atlas = canvas(16, 16, 'w');
  const maps = { ...p.maps, ...p[kind], ...(kind === 'alt' && lit ? p.ledOn : {}) };
  for (const [key, map] of Object.entries(maps)) {
    const [u0, v0, u1, v1] = p.uv[key];
    checkMap(`${p.id} ${kind} ${key}`, map, u1 - u0, v1 - v0);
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
// Pixels the model actually shows (atlas regions), for the palette check of the studio.
function stats(p, kind) {
  const atlas = atlasOf(p, kind, false), palette = new Set(Object.values(PALETTE));
  const used = new Map();
  for (const [u0, v0, u1, v1] of Object.values(p.uv)) for (let y = v0; y < v1; y++) for (let x = u0; x < u1; x++) {
    const hex = atlas[y][x]; used.set(hex, (used.get(hex) ?? 0) + 1);
  }
  const total = [...used.values()].reduce((a, b) => a + b, 0);
  const inPalette = [...used].filter(([hex]) => palette.has(hex)).reduce((a, [, n]) => a + n, 0);
  return { colours: used.size, pixels: total, palette: Math.round(100 * inPalette / total) };
}

// Face helper: uv in atlas units (16) for the model JSON; the .bbmodel uses px(16, ...).
const faceMaker = (p, scale) => (region, mirrored = false) => {
  let [u0, v0, u1, v1] = p.uv[region];
  if (mirrored) [u0, u1] = [u1, u0];
  return face(scale ? px(16, [u0, v0, u1, v1]) : [u0, v0, u1, v1], 0);
};
const modelsOf = p => ({ floor: p.models.floor, flat: p.models.flat ?? p.models.floor });
const jsonOf = elements => ({
  textures: { 0: 'proposal:atlas', particle: 'proposal:atlas' },
  elements: elements.map(e => ({
    from: e.from, to: e.to, name: e.name,
    faces: Object.fromEntries(Object.entries(e.faces).filter(([, f]) => f.texture !== null)
      .map(([side, f]) => [side, { uv: f.uv, texture: '#0' }])),
  })),
});

// --- studio data -----------------------------------------------------------------------------------------------
const studio = { textures: [], proposals: [], scene: {} };
const textureIndex = new Map();
const texId = t => {
  if (!t) return -1;
  if (!textureIndex.has(t)) {
    textureIndex.set(t, studio.textures.length);
    studio.textures.push({ w: t.width, h: t.height, rgba: Buffer.from(t.data.buffer, t.data.byteOffset, t.data.byteLength).toString('base64') });
  }
  return textureIndex.get(t);
};
const round = v => +v.toFixed(5);
// tags: per quad (same order as modelQuads: elements, then faces), the display tag or null.
const pack = (quads, tags = []) => quads.map((q, i) => ({
  c: q.corners.map(p => p.map(round)), uv: q.uvs.map(p => p.map(round)), t: texId(q.texture),
  ...(tags[i] ? { d: tags[i] } : {}),
}));
const displayTags = (json, display, kind) => json.elements.flatMap(e => Object.keys(e.faces)
  .map(side => (display && e.name === display.element && side === display.side) ? { k: kind, r: display.rect } : null));
const atCell = (column, row) => [(column + 0.5) / 3 - 0.5, SURFACE, (row + 0.5) / 3 - 0.5];

// Neighbours of the table scene: the Attitude Indicator (2x2, its own model per mount), the dial knob that sets the
// selected altitude, and an amber lamp on the alt_alert channel. Packed already placed; the proposals are placed by
// the studio at cells (2,0) and (2,1).
studio.scene = {
  cells: { alt: atCell(2, 0), vsi: atCell(2, 1) },
  base: pack(modelQuads({ model: 'modular_table_base' })),
  floor: pack([
    ...modelQuads({ model: 'attitude_indicator_desk', offset: atCell(0.5, 0.5) }),
    ...modelQuads({ model: 'dial_module_1x1_housing', offset: atCell(2, 2) }),
    ...modelQuads({ model: 'dial_module_1x1_knob', offset: atCell(2, 2) }),
  ]),
  flat: pack([
    ...modelQuads({ model: 'attitude_indicator_wall', offset: atCell(0.5, 0.5), yaw: 180 }),
    ...modelQuads({ model: 'dial_module_1x1_housing', offset: atCell(2, 2) }),
    ...modelQuads({ model: 'dial_module_1x1_knob', offset: atCell(2, 2) }),
  ]),
  lampOff: pack(modelQuads({ model: 'lamp_module_1x1_amber_off', offset: atCell(0, 2) })),
  lampOn: pack(modelQuads({ model: 'lamp_module_1x1_amber_on', offset: atCell(0, 2) })),
};

// --- outputs ---------------------------------------------------------------------------------------------------
mkdirSync(new URL('renders/', HERE), { recursive: true });
const MOUNTS = { floor: p => p, wall: ([x, y, z]) => [x, z, 1 - y], ceiling: ([x, y, z]) => [x, 1 - y, 1 - z] };
const mounted = (mount, quads) => quads.map(q => ({ ...q, corners: q.corners.map(MOUNTS[mount]) }));
const save = (name, quads, view) => writeFileSync(new URL(`renders/${name}`, HERE),
  toPng(render(quads, { yaw: 205, pitch: 32, scale: 128, ...view })));

for (const p of PROPOSALS) {
  const entry = { id: p.id, letter: p.letter, title: p.title, tag: p.tag, pitch: p.pitch, notes: p.notes,
    lens: p.lens, uv: p.uv, models: {}, atlas: {}, tex: {}, stats: {}, cubes: {} };
  const single = !p.models.flat;
  for (const kind of Object.keys(KINDS)) {
    const atlases = { off: atlasOf(p, kind, false), on: atlasOf(p, kind, kind === 'alt') };
    const images = { off: decoded(atlases.off), on: decoded(atlases.on) };
    entry.tex[kind] = { off: texId(images.off), on: texId(images.on) };
    entry.atlas[kind] = Object.fromEntries(Object.entries(atlases).map(([k, a]) => [k, `data:image/png;base64,${toPng(a).toString('base64')}`]));
    writeFileSync(new URL(`renders/${p.id}_${kind}_atlas.png`, HERE), toPng(atlases.off));
    if (kind === 'alt') writeFileSync(new URL(`renders/${p.id}_${kind}_atlas_alert.png`, HERE), toPng(atlases.on));
    entry.stats[kind] = stats(p, kind);
    entry.models[kind] = {};
    entry.cubes[kind] = {};
    for (const [mount, build] of Object.entries(modelsOf(p))) {
      // .bbmodel bootstrap with the LED-off atlas (the lit atlas only swaps the LED pixels).
      const bb = build(faceMaker(p, true));
      const suffix = single ? '' : `_${mount}`;
      if (!(single && mount === 'flat')) {
        writeProject(new URL(`${p.id}_${KINDS[kind]}${suffix}.bbmodel`, HERE), {
          name: `${KINDS[kind]}_1x1_${p.id}${suffix}`, elements: bb, groups: [group(kind, [8, 0, 8], bb)],
          textures: [texture(KINDS[kind], 16, { source: atlases.off, particle: true })],
        });
      }
      const json = jsonOf(build(faceMaker(p, false)));
      const display = p.display[mount] ?? p.display.floor;
      entry.models[kind][mount] = pack(modelQuads({ json, lookup: () => images.off }), displayTags(json, display, kind));
      entry.cubes[kind][mount] = { count: bb.length, height: Math.max(...bb.map(e => e.to[1])) };
      for (const [name, lit] of [['', false], ['_alert', true]]) {
        if (lit && kind !== 'alt') continue;
        const lookup = () => (lit ? images.on : images.off);
        const solo = modelQuads({ json, lookup });
        if (mount === 'floor') save(`${p.id}_${kind}${name}.png`, solo, { scale: 1024 });
      }
    }
  }
  // Table renders: floor and wall, both modules (LED off), with the neighbours.
  for (const mount of ['floor', 'wall']) {
    const model = mount === 'floor' ? 'floor' : 'flat';
    const quads = [
      ...modelQuads({ model: 'modular_table_base' }),
      ...modelQuads({ model: mount === 'floor' ? 'attitude_indicator_desk' : 'attitude_indicator_wall', offset: atCell(0.5, 0.5), yaw: mount === 'floor' ? 0 : 180 }),
      ...modelQuads({ model: 'dial_module_1x1_housing', offset: atCell(2, 2) }),
      ...modelQuads({ model: 'dial_module_1x1_knob', offset: atCell(2, 2) }),
      ...modelQuads({ model: 'lamp_module_1x1_amber_off', offset: atCell(0, 2) }),
    ];
    for (const kind of Object.keys(KINDS)) {
      const build = modelsOf(p)[model];
      const image = decoded(atlasOf(p, kind, false));
      // Display instruments turn 180 degrees on wall tables (PanelCoordinates.attitudeTurn): the screen's top points up.
      quads.push(...modelQuads({ json: jsonOf(build(faceMaker(p, false))), lookup: () => image, offset: studio.scene.cells[kind],
        yaw: mount === 'floor' ? 0 : 180 }));
    }
    save(`${p.id}_on_table_${mount}.png`, mounted(mount, quads), mount === 'floor'
      ? { scale: 384 } : { scale: 384, yaw: 20, pitch: 15 });
  }
  studio.proposals.push(entry);
  console.log(`${p.id}: ${Object.entries(entry.cubes.alt).map(([m, c]) => `${m} ${c.count} cubes, ${c.height} high`).join('; ')}; `
    + `palette ${entry.stats.alt.palette}% / ${entry.stats.vsi.palette}%.`);
}

const template = readFileSync(new URL('studio.template.html', HERE), 'utf8');
writeFileSync(new URL('studio.html', HERE), template.replace('/*__STUDIO_DATA__*/null', JSON.stringify(studio)));
console.log('Wrote blockbench/altimeter-module-1x1/proposals/studio.html, the .bbmodel bootstraps and renders/.');
