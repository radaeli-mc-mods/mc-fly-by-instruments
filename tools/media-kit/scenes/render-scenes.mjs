// Media kit scenes: modules as they sit on a floor Modular Table, with their real screens, and the cockpit of
// the hero. The screens come from the mod's own display layouts (Snapshot.java, one simulated flight); the
// blocks from blockbench/_tools/render-scene.mjs. Output: 1024 x 1024 RGBA PNGs in tools/media-kit/assets/renders/,
// framed like the engine's renders (visible side 1024 x 0.88), plus scenes.provenance.json.
// cli.mjs runs this after the engine's prepare-assets; alone: node tools/media-kit/scenes/render-scenes.mjs
import { execFileSync } from "node:child_process";
import { createHash } from "node:crypto";
import { existsSync, readFileSync } from "node:fs";
import fs from "node:fs/promises";
import { createRequire } from "node:module";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { modelQuads, render } from "../../../blockbench/_tools/render-scene.mjs";
import { findKitRoot } from "../shared.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const kit = path.resolve(here, "..");
const repo = path.resolve(kit, "../..");
const ns = "aeronautics_fly_by_instruments";
const resources = path.join(kit, ".cache/resources/assets", ns);
const out = path.join(kit, "assets/renders");
const cache = path.join(kit, ".cache/snapshot");
const sharp = createRequire(path.join(findKitRoot(), "package.json"))("sharp");

const SIZE = 1024; // visible side: size x 0.88, as the engine frames its renders
// The engine's GUI shading (prepare-assets SHADING.gui), so scenes and single renders match.
const lighting = ([x, y, z]) => x * x * 0.62 + z * z * 0.8 + y * y * (y > 0 ? 1 : 0.5);
const VIEW = { yaw: 200, pitch: 30, lighting };

// --- screens --------------------------------------------------------------------------------
const java = "src/main/java/com/radaeli/aeronauticsflybyinstruments";
await fs.rm(cache, { recursive: true, force: true });
execFileSync("javac", ["--release", "21", "-nowarn", "-d", cache, "-sourcepath", path.join(repo, "src/main/java"),
  path.join(here, "Snapshot.java")], { stdio: "pipe" });
const screens = JSON.parse(execFileSync("java", ["-cp", cache, `com.radaeli.aeronauticsflybyinstruments.client.Snapshot`],
  { encoding: "utf8" }));

// Flat colour polygons on an upright desk lens (+Z face), one depth layer each so later ones cover earlier ones.
function screen(name, place) {
  const { scale, centre, face, polygons } = screens[name];
  const quads = [];
  polygons.forEach(({ color, xy }, layer) => {
    const tex = { width: 1, height: 1, data: [(color >> 16) & 255, (color >> 8) & 255, color & 255, 255] };
    const pts = Array.from({ length: xy.length / 2 }, (_, i) => [xy[i * 2], xy[i * 2 + 1]]);
    const map = ([x, y]) => place([(8 + x * scale) / 16, (centre + y * scale) / 16, (face + layer * 0.0005) / 16]);
    for (let i = 1; i < pts.length - 1; i += 2)
      quads.push({ corners: [pts[0], pts[i], pts[i + 1], pts[Math.min(i + 2, pts.length - 1)]].map(map),
        texture: tex, uvs: [[0, 0], [1, 0], [1, 1], [0, 1]], twoSided: true, glow: 1 });
  });
  return quads;
}

// --- blocks ---------------------------------------------------------------------------------
// Variant models are often a parent plus swapped textures: follow the chain inside this mod.
function modelJson(name) {
  const json = JSON.parse(readFileSync(path.join(resources, "models/block", `${name}.json`), "utf8"));
  if (json.elements || !json.parent?.startsWith(`${ns}:block/`)) return json;
  const parent = modelJson(json.parent.slice(`${ns}:block/`.length));
  return { ...parent, textures: { ...parent.textures, ...json.textures } };
}
const model = (name, options = {}) => modelQuads({ ...options, json: modelJson(name) });
const variant = (shape, name) =>
  shape && existsSync(path.join(resources, "models/block/variants", shape, `${name}.json`)) ? `variants/${shape}/${name}` : name;

// Cell centre of a module on a table, in blocks (the table's corner is `at`) (a 3 x 3 grid on the 4 px base).
const SURFACE = 4 / 16;
const cell = (at, column, row, w = 1, h = 1) => [at[0] + (column + w / 2) / 3, at[1] + SURFACE, at[2] + (row + h / 2) / 3];
const shift = (offset) => (p) => [p[0] + offset[0], p[1] + offset[1], p[2] + offset[2]];

// A floor table; joined sides drop their rim and the top quarters next to a neighbour use the joined tile
// (TableConnections: a quarter joined only along X shows modular_table_top_horizontal).
function table(at, { west = false, east = false } = {}) {
  const json = modelJson("modular_table_base");
  const quads = modelQuads({ json, at, lookup: (id) => ({ id, ...lookupTexture(id) }) });
  const result = [];
  for (const q of quads) {
    const xs = q.corners.map((c) => c[0]), ys = q.corners.map((c) => c[1]);
    const flatX = Math.max(...xs) - Math.min(...xs) < 1e-6, top = Math.max(...ys) - Math.min(...ys) < 1e-6 && ys[0] > at[1] + 0.1;
    if (flatX && q.texture?.id?.endsWith("modular_table_side")) {
      const x = xs[0] - at[0];
      if ((x < 0.01 && west) || (x > 0.99 && east)) continue;
    }
    if (top && q.texture?.id?.endsWith("modular_table_top") && (west || east)) {
      result.push(...quarters(q, { west, east }));
      continue;
    }
    result.push(q);
  }
  return result;
}
function lookupTexture(id) {
  return modelQuads({ json: { textures: { t: id }, elements: [{ from: [0, 0, 0], to: [1, 1, 1], faces: { up: { texture: "#t" } } }] } })[0].texture;
}
function quarters(q, { west, east }) {
  const plain = q.texture, joined = lookupTexture(`${ns}:block/modular_table_top_horizontal`);
  const lerp = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
  const [c0, c1, c2, c3] = q.corners, [u0, u1, u2, u3] = q.uvs;
  const result = [];
  for (const [s0, s1] of [[0, 0.5], [0.5, 1]])
    for (const [t0, t1] of [[0, 0.5], [0.5, 1]]) {
      const at = (s, t) => lerp(lerp(c0, c1, s), lerp(c3, c2, s), t);
      const uv = (s, t) => lerp(lerp(u0, u1, s), lerp(u3, u2, s), t);
      const mid = at((s0 + s1) / 2, 0.5)[0] - Math.min(c0[0], c1[0], c2[0], c3[0]);
      const towards = mid < 0.5 ? west : east;
      result.push({ ...q, texture: towards ? joined : plain,
        corners: [at(s0, t0), at(s1, t0), at(s1, t1), at(s0, t1)], uvs: [uv(s0, t0), uv(s1, t0), uv(s1, t1), uv(s0, t1)] });
    }
  return result;
}

// Module models are centred on their footprint: shift a block-sized model so its centre sits on the cell centre.
const place = (name, centre) => model(name, { offset: [centre[0] - 0.5, centre[1], centre[2] - 0.5] });
const placeAt = (centre) => shift([centre[0] - 0.5, centre[1], centre[2] - 0.5]);

const DESK = {
  attitude_2x2: "attitude_indicator_desk", attitude_3x3: "attitude_indicator_3x3_desk",
  nav_2x2: "navigation_display_desk", nav_3x3: "navigation_display_3x3_desk",
  altimeter_1x1: "altimeter_module_1x1_desk", altimeter_2x2: "altimeter_2x2_desk",
  vsi_1x1: "vertical_speed_indicator_module_1x1_desk", vsi_2x2: "vertical_speed_indicator_2x2_desk",
  turn_1x1: "turn_coordinator_module_1x1_desk", turn_2x2: "turn_coordinator_2x2_desk",
};
function instrument(name, centre) {
  return [...place(DESK[name], centre), ...screen(name, placeAt(centre))];
}

// Controls posed as ModularTableRenderer draws them.
const spin = (p, degrees, origin) => {
  const r = (degrees * Math.PI) / 180, c = Math.cos(r), s = Math.sin(r);
  const [x, y, z] = p.map((v, i) => v - origin[i]);
  return [x + origin[0], y * c - z * s + origin[1], y * s + z * c + origin[2]];
};
function toggleSwitch(centre, on) {
  const pivot = [centre[0], centre[1] + 2 / 16, centre[2]];
  return [
    ...place(on ? "switch_module_1x1_on" : "switch_module_1x1_off", centre),
    ...(on ? place("switch_module_1x1_indicator", centre).map((q) => ({ ...q, glow: 1 })) : []),
    ...place("switch_module_1x1_lever", centre).map((q) => ({ ...q, corners: q.corners.map((p) => spin(p, on ? -28 : 28, pivot)) })),
  ];
}
const pushbutton = (centre) => [...place("button_module_1x1_housing", centre), ...place("button_module_1x1_cap_off", centre)];
const lit = (quads) => quads.map((q) => ({ ...q, glow: 1 }));


// Flat colour polygon in block space, one depth layer each (the FMS compass port below draws with it).
function flat(points, color, map, layer = 0) {
  const tex = { width: 1, height: 1, data: [(color >> 16) & 255, (color >> 8) & 255, color & 255, 255] };
  const quads = [];
  for (let i = 1; i < points.length - 1; i += 2)
    quads.push({ corners: [points[0], points[i], points[i + 1], points[Math.min(i + 2, points.length - 1)]].map((p) => map(p, layer)),
      texture: tex, uvs: [[0, 0], [1, 0], [1, 1], [0, 1]], twoSided: true, glow: 1 });
  return quads;
}

// FMS compass card: a port of FmsCompassRenderer (flat lens on the 2x3 module), heading and bearing of the flight.
const COMPASS = {
  lens: 0x333846, card: 0x20232a, rim: 0x13161d, cream: 0xf6edd8, brass: 0xe4b763, outline: 0x2b2d33,
};
function fms(centre, { heading = 352, bearing = 8 } = {}) {
  const at = [0, 0, 0], offset = [centre[0] - 0.5, centre[1], centre[2] - 0.5];
  const quads = place("fms_module_2x3", centre);
  const cx = 8, cz = 6, half = 3, radius = 2.45, bezel = 0.12;
  let layer = 0;
  // Points in lens space (x right, y up from the card centre); screen up is -Z.
  const poly = (points, color) =>
    quads.push(
      ...flat(
        points,
        color,
        ([x, y], n) => [
          (cx + x) / 16 + at[0] + offset[0],
          (3.02 + n * 0.0005) / 16 + at[1] + offset[1],
          (cz - y) / 16 + at[2] + offset[2],
        ],
        layer++,
      ),
    );
  const stroke = (x0, y0, x1, y1, width, color) => {
    const dx = x1 - x0, dy = y1 - y0, length = Math.hypot(dx, dy);
    const ux = ((dx / length) * width) / 2, uy = ((dy / length) * width) / 2;
    const nx = -uy, ny = ux;
    poly([
      [x0 - ux + nx, y0 - uy + ny],
      [x0 - ux - nx, y0 - uy - ny],
      [x1 + ux - nx, y1 + uy - ny],
      [x1 + ux + nx, y1 + uy + ny],
    ], color);
  };
  const box = (x0, y0, x1, y1, color) => poly([[x0, y0], [x1, y0], [x1, y1], [x0, y1]], color);
  box(-half, -half, half, half, COMPASS.rim);
  box(-half + bezel, -half + bezel, half - bezel, half - bezel, COMPASS.lens);
  poly(
    Array.from({ length: 48 }, (_, i) => [
      radius * Math.cos((i * Math.PI) / 24),
      radius * Math.sin((i * Math.PI) / 24),
    ]),
    COMPASS.card,
  );
  const h = (heading * Math.PI) / 180;
  for (let degrees = 0; degrees < 360; degrees += 5) {
    const point = degrees % 45 === 0;
    if (degrees % 10 && !point) continue;
    const a = (degrees * Math.PI) / 180 - h, inner = 1 - (point ? 0.2 : 0.065);
    const x = Math.sin(a), y = Math.cos(a);
    stroke(x * radius, y * radius, x * radius * inner, y * radius * inner,
      (point ? 0.045 : 0.028) * radius, COMPASS.cream);
  }
  // Fixed heading index above the ring.
  poly([[-0.17, radius + 0.4], [0, radius + 0.08], [0.17, radius + 0.4]], COMPASS.cream);
  // Brass bearing line and bug, outlined in lead.
  const rel = ((bearing - heading) * Math.PI) / 180, s = Math.sin(rel), c = Math.cos(rel);
  stroke(s * 0.42 * radius, c * 0.42 * radius, s * 0.76 * radius, c * 0.76 * radius, 0.04 * radius, COMPASS.brass);
  const bug = (grow, color) => {
    const base = radius + grow, tip = 0.76 * radius - grow, w = 0.13 * radius + grow;
    poly([
      [s * tip, c * tip],
      [s * base - c * w, c * base + s * w],
      [s * base + c * w, c * base - s * w],
    ], color);
  };
  bug(0.035 * radius, COMPASS.outline);
  bug(0, COMPASS.brass);
  const aircraft = [
    [-0.05, -0.34, 0.05, 0.36],
    [-0.32, 0.02, 0.32, 0.12],
    [-0.14, -0.34, 0.14, -0.26],
  ];
  const g = 0.035;
  for (const [x0, y0, x1, y1] of aircraft)
    box((x0 - g) * radius, (y0 - g) * radius, (x1 + g) * radius, (y1 + g) * radius, COMPASS.outline);
  for (const [x0, y0, x1, y1] of aircraft)
    box(x0 * radius, y0 * radius, x1 * radius, y1 * radius, COMPASS.cream);
  const glyphs = [
    ["X...X", "XX..X", "X.X.X", "X..XX", "X...X", "X...X", "X...X"],
    ["XXXXX", "X....", "XXXX.", "X....", "X....", "X....", "XXXXX"],
    [".XXXX", "X....", ".XXX.", "....X", "....X", "X...X", ".XXX."],
    ["X...X", "X...X", "X...X", "X.X.X", "X.X.X", "XX.XX", "X...X"],
  ];
  const pixel = 0.5 / 7;
  glyphs.forEach((rows, index) => {
    const a = (index * Math.PI) / 2 - h, ox = Math.sin(a), oy = Math.cos(a);
    const rx = oy, ry = -ox, mx = ox * 1.5, my = oy * 1.5;
    const pt = (u, v) => [mx + rx * u + ox * v, my + ry * u + oy * v];
    rows.forEach((row, y) =>
      [...row].forEach((value, x) => {
        if (value !== "X") return;
        const u0 = (x - 2.5) * pixel, v0 = (3.5 - y) * pixel;
        poly([pt(u0, v0), pt(u0, v0 - pixel), pt(u0 + pixel, v0 - pixel), pt(u0 + pixel, v0)], COMPASS.cream);
      }),
    );
  });
  return quads;
}


const GAUGE_SURFACE = 2.02; // GaugeModuleRenderer.SURFACE
// Gauge Module, needle shape: GaugeModuleRenderer draws the needle (pivot 8; 9.4, radius 2.4, -65 to +65 degrees).
function needleGauge(centre, ratio = 0.68) {
  const quads = place(variant("needle", "gauge_module_2x1"), centre);
  const a = ((-65 + 130 * ratio) * Math.PI) / 180, dx = Math.sin(a), dz = -Math.cos(a);
  const px = (-dz * 0.5) / 2, pz = (dx * 0.5) / 2, tx = 8 + dx * 2.4, tz = 9.4 + dz * 2.4;
  const o = placeAt(centre);
  quads.push(...flat([[8 - px, 9.4 - pz], [8 + px, 9.4 + pz], [tx + px, tz + pz], [tx - px, tz - pz]], 0x2b2b2b,
    ([x, z]) => o([x / 16, GAUGE_SURFACE / 16, z / 16])));
  return quads;
}

// --- scenes ---------------------------------------------------------------------------------
const T = [0, 0, 0];
const SCENES = {
  // Instruments on a single floor table, only the big size. Smaller than 3x3: front right, as a pilot sets it.
  attitude_on_table: [...table(T), ...instrument("attitude_3x3", cell(T, 0, 0, 3, 3))],
  nav_on_table: [...table(T), ...instrument("nav_3x3", cell(T, 0, 0, 3, 3))],
  altimeter_on_table: [...table(T), ...instrument("altimeter_2x2", cell(T, 1, 1, 2, 2))],
  vsi_on_table: [...table(T), ...instrument("vsi_2x2", cell(T, 1, 1, 2, 2))],
  fms_on_table: [...table(T), ...fms(cell(T, 1, 0, 2, 3))],
  turn_on_table: [...table(T), ...instrument("turn_2x2", cell(T, 1, 1, 2, 2))],
  // Loose module with what its renderer draws on it.
  gauge_needle: { quads: needleGauge([0.5, 0, 0.5]), view: { pitch: 60 } },
  // Hero: three joined tables on one floor Table Holder, the panel level. Twice the size: the hero is exported
  // at 2x and this is its only piece.
  cockpit: {
    size: 2048,
    quads: (() => {
      const L = [0, 1, 0], M = [1, 1, 0], R = [2, 1, 0];
      return [
        ...model("table_holder", { at: [1, 0, 0] }),
        ...table(L, { east: true }), ...table(M, { west: true, east: true }), ...table(R, { west: true }),
        ...instrument("nav_3x3", cell(L, 0, 0, 3, 3)),
        // Middle: the tall pieces at the back, one dial, the controls in reach at the front.
        // (the left column is partly behind the Navigation Display: only low pieces there).
        ...place("buzzer_module_1x1", cell(M, 0, 0)), ...instrument("altimeter_1x1", cell(M, 1, 0)),
        ...place("aural_warning_module_1x1", cell(M, 2, 0)),
        ...lit(place("lamp_module_1x1_on", cell(M, 2, 1))),
        ...toggleSwitch(cell(M, 0, 2), true), ...toggleSwitch(cell(M, 1, 2), false), ...pushbutton(cell(M, 2, 2)),
        ...instrument("attitude_3x3", cell(R, 0, 0, 3, 3)),
      ];
    })(),
  },
};

// --- output ---------------------------------------------------------------------------------
async function save(name, scene) {
  const { quads, view: own, size = SIZE } = Array.isArray(scene) ? { quads: scene } : scene;
  const view = { ...VIEW, ...own };
  const VISIBLE = Math.round(size * (1 - 2 * 0.06));
  const probe = render(quads, { ...view, scale: 100, margin: 0 });
  // Scale by the drawn pixels, not the projected box: measure once and correct.
  const drawn = (g) => {
    let [x0, y0, x1, y1] = [Infinity, Infinity, -1, -1];
    g.forEach((row, y) => row.forEach((hex, x) => {
      if (hex.endsWith("00")) return;
      x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
    }));
    return Math.max(x1 - x0, y1 - y0) + 1;
  };
  let scale = (100 * VISIBLE) / drawn(probe);
  let grid = render(quads, { ...view, scale, margin: 0 });
  scale *= VISIBLE / drawn(grid);
  grid = render(quads, { ...view, scale, margin: 0 });
  const [h, w] = [grid.length, grid[0].length];
  const raw = Buffer.alloc(w * h * 4);
  grid.forEach((row, y) => row.forEach((hex, x) => raw.writeUInt32BE(parseInt(hex.slice(1), 16), (y * w + x) * 4)));
  const bytes = await sharp({ create: { width: size, height: size, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
    .composite([{ input: raw, raw: { width: w, height: h, channels: 4 }, left: Math.floor((size - w) / 2), top: Math.floor((size - h) / 2) }])
    .png().toBuffer();
  await fs.writeFile(path.join(out, `${name}.png`), bytes);
  console.log(`Scene ${name} (${w} x ${h} in ${size})`);
  return { id: name, size, sha256: createHash("sha256").update(bytes).digest("hex") };
}

await fs.mkdir(out, { recursive: true });
const records = [];
for (const [name, scene] of Object.entries(SCENES)) records.push(await save(name, scene));
await fs.writeFile(path.join(out, "scenes.provenance.json"), JSON.stringify({ flight: "Snapshot.java", scenes: records }, null, 2) + "\n");
