// Review renders of the ball joint (flat-lit, no AO): a floor table on one holder tilted 0, 25 and 45 degrees, and a
// two-holder panel tilted 30 degrees across its holders (rods lean and telescope). The part models are drawn the
// way ModularTableRenderer.renderJoint draws them (PanelTiltFrame, one holder: the pivot is the ball's centre).
//   node blockbench/table-holder/render-tilt.mjs
// preview-tilt.png        side view (tilt about X, seen from the west)
// preview-tilt-below.png  the same from below
// preview-tilt-pair.png   two holders under a 1x3 row, its north end raised
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const BALL = 12 / 16, FOOT_TOP = 8 / 16;
const part = (model, at) => modelQuads({ model: `table_holder_${model}`, at });

// Rodrigues rotation of p about the unit axis k through the point o by a degrees.
function turn(p, k, a, o) {
  const r = a * Math.PI / 180, c = Math.cos(r), s = Math.sin(r);
  const v = [p[0] - o[0], p[1] - o[1], p[2] - o[2]];
  const d = k[0] * v[0] + k[1] * v[1] + k[2] * v[2];
  const x = [k[1] * v[2] - k[2] * v[1], k[2] * v[0] - k[0] * v[2], k[0] * v[1] - k[1] * v[0]];
  return [0, 1, 2].map(i => v[i] * c + x[i] * s + k[i] * d * (1 - c) + o[i]);
}
const moved = (quads, f) => quads.map(q => ({ ...q, corners: q.corners.map(f) }));
const add = (a, b) => a.map((v, i) => v + b[i]);
const sub = (a, b) => a.map((v, i) => v - b[i]);

/** The rotation taking the unit vector a onto the unit vector b, as [axis, degrees]. */
function between(a, b) {
  const x = [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  const s = Math.hypot(...x), c = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
  if (s < 1e-9) return [[1, 0, 0], 0];
  return [x.map(v => v / s), Math.atan2(s, c) * 180 / Math.PI];
}

/**
 * One floor panel: tables at y = 1 over the `tables` z positions (x = 0), holders under the `holders` z positions,
 * tilted `angle` degrees about X (the north end rises for positive angles), placed at `shift`.
 */
function scene(tables, holders, angle, shift = [0, 0, 0]) {
  const k = [1, 0, 0];
  const balls = holders.map(z => [0.5, BALL, z + 0.5]);
  const pivot = balls.reduce((a, b) => add(a, b)).map(v => v / balls.length);
  // Lift along the normal so that no ball sinks below its rest height (PanelTiltFrame).
  const rise = Math.max(0, ...balls.map(b => b[1] - turn(b, k, angle, pivot)[1]));
  const apply = p => add(turn(p, k, angle, pivot), [0, rise, 0]);
  const quads = [];
  for (const z of tables) quads.push(...moved(modelQuads({ model: 'modular_table_base', at: [0, 1, z] }), apply));
  for (const z of holders) {
    const rest = [0.5, BALL, z + 0.5], ball = apply(rest), foot = [0.5, FOOT_TOP, z + 0.5];
    const rod = sub(ball, foot);
    const [axis, lean] = between([0, 1, 0], rod.map(v => v / Math.hypot(...rod)));
    const onRod = p => add(turn(p, axis, lean, rest), sub(ball, rest));
    quads.push(...part('foot', [0, 0, z]));
    quads.push(...moved(part('head', [0, 0, z]), apply));
    quads.push(...moved(part('ball', [0, 0, z]), onRod));
    quads.push(...moved(part('sleeve', [0, 0, z]), p => turn(p, axis, lean, foot)));
    quads.push(...moved(part('rod', [0, 0, z]), onRod));
  }
  return moved(quads, p => add(p, shift));
}

const save = (name, quads, view) => {
  const img = render(quads, view);
  writeFileSync(new URL(name, import.meta.url), toPng(img));
  console.log(`Wrote blockbench/table-holder/${name} (${img[0].length} x ${img.length}).`);
};

const single = [0, 25, 45].flatMap((angle, i) => scene([0], [0], angle, [i * 2.2, 0, 0]));
save('preview-tilt.png', single, { yaw: 300, pitch: 12, scale: 128 });
save('preview-tilt-below.png', single, { yaw: 240, pitch: -20, scale: 128 });
// Two holders two blocks apart under a 1x3 row: both balls rise, the rods telescope and lean.
save('preview-tilt-pair.png', scene([-1, 0, 1], [-1, 1], 25), { yaw: 270, pitch: 10, scale: 96 });
