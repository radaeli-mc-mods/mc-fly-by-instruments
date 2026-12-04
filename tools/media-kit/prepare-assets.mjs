// Local, deterministic scene renders. No Minecraft launch or model edits.
// Requires JDK 21+ for the original, pure-Java AttitudeDisplayLayout snapshot.
import fs from "node:fs/promises";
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
function model(options) {
  sources.add(`${resource}/models/block/${options.model}.json`);
  return modelQuads({ ...options, lookup: strictTexture });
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
function indicator(at = [0, 0, 0], offset = [0, 0, 0]) {
  const quads = model({ model: "attitude_indicator_desk", at, offset });
  attitude.forEach((p, layer) => {
    const points = Array.from({ length: p.xy.length / 2 }, (_, i) =>
      p.xy.slice(i * 2, i * 2 + 2),
    );
    quads.push(
      ...flat(
        points,
        p.color,
        ([x, y], n) => [
          (8 + (x * 2) / 3) / 16 + at[0] + offset[0],
          (7 + (y * 2) / 3) / 16 + at[1] + offset[1],
          (13.02 + n * 0.0005) / 16 + at[2] + offset[2],
        ],
        layer,
      ),
    );
  });
  return quads;
}

// Static FMS compass, following FmsCompass/Renderer's tick and lens geometry.
sources.add(`${client}/FmsCompass.java`);
sources.add(`${client}/FmsCompassRenderer.java`);
function fms(at = [0, 0, 0], offset = [0, 0, 0]) {
  const quads = model({ model: "fms_module_2x3", at, offset });
  let layer = 0;
  const poly = (points, color = 0xf2f2ea) =>
    quads.push(
      ...flat(
        points,
        color,
        ([x, y], n) => [
          (8 + x) / 16 + at[0] + offset[0],
          (3.02 + n * 0.0005) / 16 + at[1] + offset[1],
          (6 - y) / 16 + at[2] + offset[2],
        ],
        layer++,
      ),
    );
  const line = (x0, y0, x1, y1, width) => {
    const dx = x1 - x0,
      dy = y1 - y0,
      length = Math.hypot(dx, dy);
    const ux = ((dx / length) * width) / 2,
      uy = ((dy / length) * width) / 2;
    poly([
      [x0 - ux - uy, y0 - uy + ux],
      [x0 - ux + uy, y0 - uy - ux],
      [x1 + ux + uy, y1 + uy - ux],
      [x1 + ux - uy, y1 + uy + ux],
    ]);
  };
  poly(
    [
      [-3, -3],
      [3, -3],
      [3, 3],
      [-3, 3],
    ],
    0,
  );
  const heading = Math.PI / 6,
    radius = 2.45;
  for (let degrees = 0; degrees < 360; degrees += 5) {
    const point = degrees % 45 === 0;
    if (degrees % 10 && !point) continue;
    const angle = (degrees * Math.PI) / 180 - heading;
    const x = Math.sin(angle),
      y = Math.cos(angle),
      inner = 1 - (point ? 0.2 : 0.065);
    line(
      x * radius,
      y * radius,
      x * radius * inner,
      y * radius * inner,
      (point ? 0.045 : 0.028) * radius,
    );
  }
  poly([
    [-0.17, 2.85],
    [0, 2.53],
    [0.17, 2.85],
  ]);
  line(0, 0.42, -0.26, -0.3, 0.07);
  line(0, 0.42, 0.26, -0.3, 0.07);
  line(-0.26, -0.3, 0.26, -0.3, 0.07);
  const glyphs = [
    ["X...X", "XX..X", "X.X.X", "X..XX", "X...X", "X...X", "X...X"],
    ["XXXXX", "X....", "XXXX.", "X....", "X....", "X....", "XXXXX"],
    [".XXXX", "X....", ".XXX.", "....X", "....X", "X...X", ".XXX."],
    ["X...X", "X...X", "X...X", "X.X.X", "X.X.X", "XX.XX", "X...X"],
  ];
  glyphs.forEach((rows, index) => {
    const angle = (index * Math.PI) / 2 - heading,
      sx = Math.sin(angle),
      sy = Math.cos(angle),
      pixel = 0.5 / 7;
    const point = (u, v) => [
      sx * 1.5 + sy * u + sx * v,
      sy * 1.5 - sx * u + sy * v,
    ];
    rows.forEach((row, y) =>
      [...row].forEach((value, x) => {
        if (value !== "X") return;
        const u = (x - 2.5) * pixel,
          v = (3.5 - y) * pixel;
        poly([
          point(u, v),
          point(u + pixel, v),
          point(u + pixel, v - pixel),
          point(u, v - pixel),
        ]);
      }),
    );
  });
  const bearing = (40 * Math.PI) / 180 - heading,
    ring = radius * (1 - 0.065 / 2);
  poly(
    Array.from({ length: 14 }, (_, i) => [
      Math.sin(bearing) * ring + 0.17 * Math.cos((i * Math.PI) / 7),
      Math.cos(bearing) * ring + 0.17 * Math.sin((i * Math.PI) / 7),
    ]),
    0xe4b763,
  );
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
await save("attitude-indicator", indicator(), {
  yaw: 205,
  pitch: 20,
  scale: 440,
});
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
function toggleSwitch(at = [0, 0, 0], offset = [0, 0, 0], on = true) {
  const place = { at, offset };
  return [
    ...model({ model: on ? "switch_module_1x1_on" : "switch_module_1x1_off", ...place }),
    ...(on
      ? model({ model: "switch_module_1x1_indicator", ...place }).map((q) => ({ ...q, glow: 1 }))
      : []),
    ...posed(
      model({ model: "switch_module_1x1_lever", ...place }),
      "x",
      on ? -28 : 28,
      pivot(at, offset, 2 / 16),
    ),
  ];
}
function pushButton(at = [0, 0, 0], offset = [0, 0, 0]) {
  return [
    ...model({ model: "button_module_1x1_housing", at, offset }),
    ...model({ model: "button_module_1x1_cap_off", at, offset }),
  ];
}
function dialKnob(at = [0, 0, 0], offset = [0, 0, 0], step = 3, steps = 5) {
  const angle = -135 + (270 * step) / steps;
  return [
    ...model({ model: "dial_module_1x1_housing", at, offset }),
    ...posed(
      model({ model: "dial_module_1x1_knob", at, offset }),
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
const module = (name, at, c, r, w = 1, h = 1) =>
  model({ model: name, at, offset: moduleOffset(c, r, w, h) });
const left = [0, 0, 0],
  right = [1, 0, 0];
await save(
  "cockpit",
  [
    ...table(left),
    ...table(right),
    ...indicator(left, moduleOffset(0, 0, 2, 2)),
    ...fms(right, moduleOffset(0, 0, 2, 3)),
    ...module("buzzer_module_1x1", left, 2, 0),
    ...module("lamp_module_1x1_amber_off", left, 2, 1),
    ...module("lamp_module_2x1_amber_on", left, 0, 2, 2, 1),
    ...module("lamp_module_1x1_on", left, 2, 2),
    ...toggleSwitch(right, moduleOffset(2, 0)),
    ...pushButton(right, moduleOffset(2, 1)),
    ...dialKnob(right, moduleOffset(2, 2)),
  ],
  { yaw: 205, pitch: 32, scale: 360 },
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
    "Project model rasterizer; FMS static geometry; original Java attitude layout",
  sample: {
    pitchDegrees: 4,
    rollDegrees: 18,
    altitudeBlocks: 128,
    fmsHeadingDegrees: 30,
    waypointBearingDegrees: 40,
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
