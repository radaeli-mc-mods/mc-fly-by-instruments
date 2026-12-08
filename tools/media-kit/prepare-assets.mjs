// Local, deterministic scene renders. No Minecraft launch or model edits.
// Requires JDK 21+ for the original, pure-Java AttitudeDisplayLayout snapshot.
import fs from "node:fs/promises";
import { existsSync, readFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { createRequire } from "node:module";
import { createHash } from "node:crypto";
import { execFileSync } from "node:child_process";
import {
  modelQuads,
  render,
  toPng,
  texture,
} from "../../blockbench/_tools/render-scene.mjs";
import { wireQuads } from "../../blockbench/_tools/wire-scene.mjs";
import { kitRoot, localRoot } from "./shared.mjs";

const require = createRequire(path.join(kitRoot, "package.json"));
const sharp = require("sharp");
const { unzipSync } = require("fflate");
const project = fileURLToPath(new URL("../../", import.meta.url));
const out = path.join(localRoot, "assets");
const cache = path.join(localRoot, ".cache", "display");
const ns = "aeronautics_fly_by_instruments";
const resource = `src/main/resources/assets/${ns}`;
const sources = new Set([
  "tools/media-kit/prepare-assets.mjs",
  "tools/media-kit/DisplaySnapshot.java",
  "blockbench/_tools/render-scene.mjs",
  "blockbench/_tools/wire-scene.mjs",
  "blockbench/_tools/bbtools.mjs",
]);
const outputs = [];
await fs.mkdir(out, { recursive: true });
await fs.mkdir(cache, { recursive: true });

function strictTexture(id) {
  const result = texture(id);
  if (!result) throw Error(`Required texture missing: ${id}`);
  const [namespace, name] = id.split(":");
  sources.add(
    namespace === ns
      ? `${resource}/textures/${name}.png`
      : `reference/${namespace === "create" ? "create" : "minecraft"}-textures/${name.split("/").pop()}.png`,
  );
  return result;
}
// Variant models are often only a parent plus swapped textures: follow the chain inside this mod.
function modelJson(name) {
  const file = `${resource}/models/block/${name}.json`;
  sources.add(file);
  const json = JSON.parse(readFileSync(path.join(project, file), "utf8"));
  if (json.elements || !json.parent?.startsWith(`${ns}:block/`)) return json;
  const parent = modelJson(json.parent.slice(`${ns}:block/`.length));
  return { ...parent, textures: { ...parent.textures, ...json.textures } };
}
function model(options) {
  return modelQuads({ ...options, json: modelJson(options.model), lookup: strictTexture });
}
// A module model in a finish or shape (docs/module-variants.md), falling back to the default one.
function variantModel(variant, name) {
  if (!variant || variant === "default") return name;
  const candidate = `variants/${variant}/${name}`;
  return existsSync(
    path.join(project, resource, "models/block", `${candidate}.json`),
  )
    ? candidate
    : name;
}
async function save(name, quads, view = {}) {
  const bytes = toPng(
    render(quads, { yaw: 205, pitch: 30, scale: 320, margin: 10, ...view }),
  );
  await fs.writeFile(path.join(out, `${name}.png`), bytes);
  const { width, height } = await sharp(bytes).metadata();
  outputs.push({ file: `${name}.png`, width, height, sha256: hash(bytes) });
  console.log(`Prepared ${name} (${width} × ${height})`);
}
const hash = (bytes) => createHash("sha256").update(bytes).digest("hex");

// Compile only the two dependency-free display classes and this small snapshot helper.
// The snapshot prints both lenses: { square: 2x2 module, wide: 3x3 module }.
const client = "src/main/java/com/radaeli/aeronauticsflybyinstruments/client";
const javaSources = [
  "AttitudeDisplayLayout.java",
  "AttitudeDisplayState.java",
].map((name) => `${client}/${name}`);
javaSources.forEach((file) => sources.add(file));
execFileSync(
  "javac",
  [
    "--release",
    "21",
    "-d",
    cache,
    ...javaSources.map((file) => path.join(project, file)),
    path.join(localRoot, "DisplaySnapshot.java"),
  ],
  { stdio: "pipe" },
);
const attitude = JSON.parse(
  execFileSync(
    "java",
    [
      "-cp",
      cache,
      "com.radaeli.aeronauticsflybyinstruments.client.DisplaySnapshot",
    ],
    { encoding: "utf8" },
  ),
);

// Flat colour polygons have their own depth per layer, so they cover the lens and each other.
function flat(points, color, map, layer = 0) {
  const tex = {
    width: 1,
    height: 1,
    data: [(color >> 16) & 255, (color >> 8) & 255, color & 255, 255],
  };
  const quads = [];
  for (let i = 1; i < points.length - 1; i += 2) {
    const corners = [
      points[0],
      points[i],
      points[i + 1],
      points[Math.min(i + 2, points.length - 1)],
    ].map((p) => map(p, layer));
    quads.push({
      corners,
      texture: tex,
      uvs: [
        [0, 0],
        [1, 0],
        [1, 1],
        [0, 1],
      ],
      twoSided: true,
      glow: 1,
    });
  }
  return quads;
}
const surface = 4 / 16;
function moduleOffset(column, row, width = 1, height = 1) {
  return [
    (column + width / 2) / 3 - 0.5,
    surface,
    (row + height / 2) / 3 - 0.5,
  ];
}
// Attitude lens per module size, as AttitudeDisplayRenderer.Lens places it on the desk wedge.
const LENSES = {
  square: { model: "attitude_indicator_desk", scale: 8 / 12, centreY: 7, face: 13.02 },
  wide: { model: "attitude_indicator_3x3_desk", scale: 10 / 12, centreY: 6, face: 15.02 },
};
function indicator(at = [0, 0, 0], offset = [0, 0, 0], { size = "square", variant } = {}) {
  const lens = LENSES[size];
  const quads = model({ model: variantModel(variant, lens.model), at, offset });
  attitude[size].forEach((p, layer) => {
    const points = Array.from({ length: p.xy.length / 2 }, (_, i) =>
      p.xy.slice(i * 2, i * 2 + 2),
    );
    quads.push(
      ...flat(
        points,
        p.color,
        ([x, y], n) => [
          (8 + x * lens.scale) / 16 + at[0] + offset[0],
          (lens.centreY + y * lens.scale) / 16 + at[1] + offset[1],
          (lens.face + n * 0.0005) / 16 + at[2] + offset[2],
        ],
        layer,
      ),
    );
  });
  return quads;
}

// Static FMS compass card, a port of FmsCompassRenderer (v2, beta 5) at full intro and depth 1:
// slate lens in a recessed rim, dark card, cream ticks and letters, cream ownship, brass waypoint bug.
sources.add(`${client}/FmsCompass.java`);
sources.add(`${client}/FmsCompassRenderer.java`);
const COMPASS = {
  lens: 0x333846, card: 0x20232a, rim: 0x13161d, cream: 0xf6edd8, brass: 0xe4b763, outline: 0x2b2d33,
};
function fms(at = [0, 0, 0], offset = [0, 0, 0], { variant, heading = 30, bearing = 70 } = {}) {
  const quads = model({ model: variantModel(variant, "fms_module_2x3"), at, offset });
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

// Gauge Module bar (GaugeModuleRenderer): brass fill, quarter marks over the empty part.
sources.add(`${client}/GaugeModuleRenderer.java`);
function gauge(at = [0, 0, 0], offset = [0, 0, 0], { variant, ratio = 0.7, color = 0xe4b763 } = {}) {
  const quads = model({ model: variantModel(variant, "gauge_module_2x1"), at, offset });
  let layer = 0;
  const box = (x0, z0, x1, z1, c) =>
    quads.push(
      ...flat(
        [[x0, z0], [x1, z0], [x1, z1], [x0, z1]],
        c,
        ([x, z], n) => [
          x / 16 + at[0] + offset[0],
          (2.02 + n * 0.0005) / 16 + at[1] + offset[1],
          z / 16 + at[2] + offset[2],
        ],
        layer++,
      ),
    );
  if (variant === "needle") {
    const a = ((-65 + 130 * ratio) * Math.PI) / 180, dx = Math.sin(a), dz = -Math.cos(a);
    const px = (-dz * 0.5) / 2, pz = (dx * 0.5) / 2, tx = 8 + dx * 2.4, tz = 9.4 + dz * 2.4;
    quads.push(
      ...flat(
        [[8 - px, 9.4 - pz], [8 + px, 9.4 + pz], [tx + px, tz + pz], [tx - px, tz - pz]],
        0x2b2b2b,
        ([x, z]) => [x / 16 + at[0] + offset[0], 2.02 / 16 + at[1] + offset[1], z / 16 + at[2] + offset[2]],
      ),
    );
    return quads;
  }
  const length = 8 * ratio;
  box(4, 7, 4 + length, 9, color);
  for (let mark = 1; mark < 4; mark++) {
    const x = 4 + mark * 2;
    if (x > 4 + length) box(x - 0.1, 7, x + 0.1, 7.6, 0x949188);
  }
  return quads;
}

await save("radar-altimeter", model({ model: "radar_altimeter" }), {
  yaw: 210,
  pitch: -25,
});
await save("terrain-scanner", model({ model: "terrain_scanner" }), { yaw: 30 });
await save(
  "advanced-terrain-scanner",
  model({ model: "terrain_scanner_advanced" }),
  { yaw: 25 },
);
sources.add(`${resource}/blockstates/attitude_reference_unit.json`);
const blockstate = JSON.parse(
  await fs.readFile(
    path.join(project, resource, "blockstates/attitude_reference_unit.json"),
  ),
);
const aru = [];
const state = { nose: "north", up: "up", status: "ok" };
for (const part of blockstate.multipart) {
  if (
    part.when &&
    Object.entries(part.when).some(([key, value]) => state[key] !== value)
  )
    continue;
  const name = part.apply.model.split("/").pop();
  aru.push(...model({ model: name, x: part.apply.x, y: part.apply.y }));
  if (name.includes("_airplane"))
    aru.push(
      ...model({
        model: "attitude_reference_unit_propeller",
        x: part.apply.x,
        y: part.apply.y,
      }),
    );
}
await save("attitude-reference-unit", aru, { yaw: 160, pitch: 35 });
await save(
  "attitude-indicator",
  [
    ...indicator([0, 0, 0], [0, 0, 0], { size: "wide" }),
    ...indicator([1.05, 0, 0.25]),
  ],
  { yaw: 200, pitch: 22, scale: 380 },
);
await save(
  "fms",
  [...fms(), ...model({ model: "fms_navigator_linked", at: [0.9, 0, 0] })],
  { yaw: 195, pitch: 45, scale: 350 },
);
await save(
  "warning-lamps",
  [
    ...model({ model: "lamp_module_1x1_on", at: [0, 0, 0] }),
    ...model({ model: "lamp_module_1x1_amber_on", at: [0.6, 0, 0] }),
    ...model({ model: "lamp_module_2x1_amber_on", at: [0.3, 0, 0.65] }),
  ],
  { yaw: 200, pitch: 30, scale: 330 },
);
await save("buzzer", model({ model: "buzzer_module_1x1" }), { scale: 640 });
await save(
  "gauge-module",
  [
    ...gauge([0, 0, 0], [0, 0, 0], { ratio: 0.35, color: 0xffeb8c }),
    ...gauge([0, 0, 0.5], [0, 0, 0], { ratio: 0.15, color: 0xfd0000 }),
  ],
  { yaw: 200, pitch: 40, scale: 520 },
);
await save("system-probe", model({ model: "system_probe" }), {
  yaw: 210,
  pitch: 28,
  scale: 520,
});
await save("modular-table", model({ model: "modular_table_base" }), {
  scale: 400,
});
await save(
  "avionics-computer",
  model({ model: "avionics_computer_warning", y: 180 }),
  { scale: 320 },
);

// Interactive controls, posed the way ModularTableRenderer draws them (lever tilt, knob turn).
sources.add(`${client}/ModularTableRenderer.java`);
const spin = (p, axis, degrees, origin) => {
  const r = (degrees * Math.PI) / 180,
    c = Math.cos(r),
    s = Math.sin(r);
  const [x, y, z] = p.map((v, i) => v - origin[i]);
  const q =
    axis === "x"
      ? [x, y * c - z * s, y * s + z * c]
      : [x * c + z * s, y, -x * s + z * c];
  return q.map((v, i) => v + origin[i]);
};
const posed = (quads, axis, degrees, origin) =>
  quads.map((q) => ({
    ...q,
    corners: q.corners.map((p) => spin(p, axis, degrees, origin)),
  }));
const pivot = (at, offset, y) => [
  0.5 + at[0] + offset[0],
  y + at[1] + offset[1],
  0.5 + at[2] + offset[2],
];
function toggleSwitch(at = [0, 0, 0], offset = [0, 0, 0], on = true, variant) {
  const place = { at, offset };
  const m = (name) => variantModel(variant, name);
  return [
    ...model({ model: m(on ? "switch_module_1x1_on" : "switch_module_1x1_off"), ...place }),
    ...(on
      ? model({ model: m("switch_module_1x1_indicator"), ...place }).map((q) => ({ ...q, glow: 1 }))
      : []),
    ...posed(
      model({ model: m("switch_module_1x1_lever"), ...place }),
      "x",
      on ? -28 : 28,
      pivot(at, offset, 2 / 16),
    ),
  ];
}
function pushButton(at = [0, 0, 0], offset = [0, 0, 0], variant) {
  return [
    ...model({ model: variantModel(variant, "button_module_1x1_housing"), at, offset }),
    ...model({ model: variantModel(variant, "button_module_1x1_cap_off"), at, offset }),
  ];
}
function dialKnob(at = [0, 0, 0], offset = [0, 0, 0], step = 3, steps = 5, variant) {
  const angle = -135 + (270 * step) / steps;
  return [
    ...model({ model: variantModel(variant, "dial_module_1x1_housing"), at, offset }),
    ...posed(
      model({ model: variantModel(variant, "dial_module_1x1_knob"), at, offset }),
      "y",
      -angle,
      pivot(at, offset, 0),
    ),
  ];
}
const control = { yaw: 205, pitch: 34, scale: 1100 };
await save("switch", toggleSwitch(), control);
await save("push-button", pushButton(), control);
await save("dial", dialKnob(), control);

const table = (at) => model({ model: "modular_table_base", at });
const module = (name, at, c, r, w = 1, h = 1, variant) =>
  model({ model: variantModel(variant, name), at, offset: moduleOffset(c, r, w, h) });
const left = [0, 0, 0],
  middle = [1, 0, 0],
  right = [2, 0, 0];
await save(
  "cockpit",
  [
    ...table(left),
    ...table(middle),
    ...table(right),
    ...indicator(left, moduleOffset(0, 0, 3, 3), { size: "wide" }),
    ...fms(middle, moduleOffset(0, 0, 2, 3)),
    ...toggleSwitch(middle, moduleOffset(2, 0)),
    ...pushButton(middle, moduleOffset(2, 1)),
    ...dialKnob(middle, moduleOffset(2, 2)),
    ...module("lamp_module_1x1_on", right, 0, 0),
    ...module("lamp_module_1x1_amber_off", right, 1, 0),
    ...module("buzzer_module_1x1", right, 2, 0),
    ...module("lamp_module_2x1_amber_on", right, 0, 1, 2, 1),
    ...module("lamp_module_1x1_off", right, 2, 1),
    ...gauge(right, moduleOffset(0, 2, 2, 1), { ratio: 0.7 }),
    ...module("lamp_module_1x1_amber_off", right, 2, 2),
  ],
  { yaw: 200, pitch: 34, scale: 460 },
);

// Module models (beta 6): the four finishes on one control, and the shapes on a cockpit.
await save(
  "model-finishes",
  ["default", "brass", "andesite", "industrial"].flatMap((variant, i) =>
    toggleSwitch([i * 0.42, 0, 0], [0, 0, 0], i % 2 === 0, variant),
  ),
  { yaw: 195, pitch: 30, scale: 560 },
);
await save(
  "model-shapes",
  [
    ...table(left),
    ...table(middle),
    ...indicator(left, moduleOffset(0, 0, 2, 2), { variant: "brass" }),
    ...module("lamp_module_1x1_on", left, 2, 0, 1, 1, "jewel"),
    ...module("lamp_module_1x1_amber_on", left, 2, 1, 1, 1, "jewel"),
    ...module("lamp_module_2x1_amber_on", left, 0, 2, 2, 1, "annunciator"),
    ...module("buzzer_module_1x1", left, 2, 2, 1, 1, "horn"),
    ...toggleSwitch(middle, moduleOffset(0, 0), true, "guarded"),
    ...pushButton(middle, moduleOffset(1, 0), "mushroom"),
    ...dialKnob(middle, moduleOffset(2, 0), 3, 5, "chicken_head"),
    ...gauge(middle, moduleOffset(0, 1, 2, 1), { variant: "needle", ratio: 0.65 }),
    ...module("lamp_module_1x1_off", middle, 2, 1, 1, 1, "jewel"),
    ...gauge(middle, moduleOffset(0, 2, 2, 1), { variant: "brass", ratio: 0.45 }),
    ...toggleSwitch(middle, moduleOffset(2, 2), false, "andesite"),
  ],
  { yaw: 200, pitch: 36, scale: 420 },
);

// Copycat Modular Table: the empty table in Create's copycat base, and one dressed like CopycatTableModel does:
// every face samples the material at the same point of the plane (planar UVs), the 12x12 top in its own material.
sources.add(`${client}/CopycatTableModel.java`);
const planar = (json, material) => ({
  textures: { m: material },
  elements: json.elements.map((e) => ({
    ...e,
    faces: Object.fromEntries(
      Object.entries(e.faces).map(([side, f]) => [side, { ...f, uv: undefined, texture: "#m" }]),
    ),
  })),
});
const copycat = modelJson("copycat_modular_table");
const dressed = (at, rim, top) => [
  ...modelQuads({ json: planar(copycat, rim), at, lookup: strictTexture }),
  ...modelQuads({
    json: {
      textures: { m: top },
      elements: [
        { from: [2, 4, 2], to: [14, 4.002, 14], faces: { up: { texture: "#m" } } },
      ],
    },
    at,
    lookup: strictTexture,
  }),
];
await save(
  "copycat-table",
  [
    ...model({ model: "copycat_modular_table", at: [0, 0, 0] }),
    ...dressed([1.15, 0, 0], "minecraft:block/stripped_oak_log", "create:block/industrial_iron_block"),
    ...module("lamp_module_1x1_on", [1.15, 0, 0], 2, 0, 1, 1, "brass"),
    ...module("buzzer_module_1x1", [1.15, 0, 0], 2, 1, 1, 1, "brass"),
  ],
  { yaw: 200, pitch: 32, scale: 300 },
);

// Table Holder: a pedestal under one table, the joined table beside it held over empty space.
await save(
  "table-holder",
  [
    ...model({ model: "table_holder", at: [0, 0, 0] }),
    ...table([0, 1, 0]),
    ...table([1, 1, 0]),
    ...module("lamp_module_1x1_amber_on", [0, 1, 0], 0, 1),
    ...gauge([0, 1, 0], moduleOffset(1, 1, 2, 1), { ratio: 0.3, color: 0xffeb8c }),
    ...toggleSwitch([1, 1, 0], moduleOffset(0, 1)),
    ...pushButton([1, 1, 0], moduleOffset(1, 1)),
    ...dialKnob([1, 1, 0], moduleOffset(2, 1)),
  ],
  { yaw: 200, pitch: 24, scale: 260 },
);

const rotations = { up: {}, east: { x: 90, y: 90 }, west: { x: 90, y: 270 } };
const node = (name, at, facing) =>
  model({ model: name, at, ...rotations[facing] });
const anchors = [
  { at: [0, 0, 0], facing: "up", connector: true },
  { at: [1, 0, 0], facing: "up" },
  { at: [2, 0, 0], facing: "up", connector: true },
];
strictTexture(`${ns}:entity/avionics_wire`);
await save(
  "wire-nodes",
  [
    ...node("wire_connector", [0, 0, 0], "up"),
    ...node("wire_support", [1, 0, 0], "up"),
    ...node("wire_connector", [2, 0, 0], "up"),
    ...wireQuads(anchors),
  ],
  { yaw: 200, pitch: 30, scale: 200 },
);
await save(
  "wiring",
  [
    ...model({ model: "avionics_computer_warning", at: [0, 0, 0], y: 180 }),
    ...model({ model: "terrain_scanner", at: [6, 0, 0], y: 90 }),
    ...node("wire_connector", [1, 0, 0], "east"),
    ...node("wire_support", [3, 0, 0], "up"),
    ...node("wire_support", [4, 0, 0], "up"),
    ...node("wire_connector", [5, 0, 0], "west"),
    ...wireQuads([
      { at: [1, 0, 0], facing: "east", connector: true },
      { at: [3, 0, 0], facing: "up" },
      { at: [4, 0, 0], facing: "up" },
      { at: [5, 0, 0], facing: "west", connector: true },
    ]),
  ],
  { yaw: 200, pitch: 22, scale: 175 },
);

// CC:Tweaked's own artwork, read from the existing local dependency JAR.
const jarPath = "libs/cc-tweaked-1.21.1-neoforge-1.120.0.jar";
const jar = await fs.readFile(path.join(project, jarPath));
sources.add(jarPath);
const zip = unzipSync(jar, {
  filter: (entry) => entry.name.startsWith("assets/computercraft/"),
});
const readJson = (name) =>
  JSON.parse(
    Buffer.from(
      zip[`assets/computercraft/models/block/${name}.json`],
    ).toString(),
  );
const cc = readJson("computer_advanced_blinking"),
  base = readJson("computer_on");
const ccTextures = new Map();
for (const id of Object.values(cc.textures)) {
  const bytes = zip[`assets/computercraft/textures/${id.split(":")[1]}.png`];
  if (!bytes) throw Error(`Missing CC:Tweaked texture: ${id}`);
  const { data, info } = await sharp(bytes)
    .ensureAlpha()
    .raw()
    .toBuffer({ resolveWithObject: true });
  ccTextures.set(id, {
    width: info.width,
    height: Math.min(info.height, info.width),
    data,
  });
}
const ccModel = {
  ...base,
  textures: cc.textures,
  elements: [base.elements[0]],
};
const ccQuads = modelQuads({
  json: ccModel,
  lookup: (id) => ccTextures.get(id),
});
const cursor = structuredClone(base.elements[1]);
cursor.from[2] -= 0.02;
ccQuads.push(
  ...modelQuads({
    json: { elements: [cursor], textures: cc.textures },
    lookup: (id) => ccTextures.get(id),
    glow: 1,
  }),
);
await save("computer-craft", ccQuads, { yaw: 25, pitch: 25, scale: 340 });

const provenance = {
  renderer:
    "Project model rasterizer; FMS compass ported from FmsCompassRenderer; original Java attitude layout (2x2 and 3x3)",
  sample: {
    pitchDegrees: 4,
    rollDegrees: 18,
    altitudeBlocks: 128,
    speed: 24,
    fmsHeadingDegrees: 30,
    waypointBearingDegrees: 70,
  },
  artwork:
    "Project models belong to this mod. Create/Minecraft textures and CC:Tweaked artwork belong to their respective authors. Source JARs and third-party texture copies are not bundled.",
  sources: await Promise.all(
    [...sources].sort().map(async (file) => ({
      file,
      sha256: hash(await fs.readFile(path.join(project, file))),
    })),
  ),
  outputs,
};
await fs.writeFile(
  path.join(out, "provenance.json"),
  JSON.stringify(provenance, null, 2) + "\n",
);
console.log(
  "Prepared all media-kit inputs. Static display values are illustrative snapshots of the actual layout.",
);
