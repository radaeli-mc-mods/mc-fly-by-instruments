'use strict'; {
/* ===== 1. Básico ===== */
const $ = i => document.getElementById(i), J = JSON.stringify, cp = o => JSON.parse(J(o));
const esc = s => String(s).replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
const plain = s => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
const cl = (v, a, b) => Math.min(b, Math.max(a, v));
const TN = {exec: 'Execução', num: 'Número', bool: 'Sim/Não', opt: 'Opção', text: 'Texto'};
const SH = {exec: 'M1 0L8 4.5L1 9Z', num: 'M4.5 .5A4 4 0 1 1 4.49 .5Z', bool: 'M4.5 0L9 4.5L4.5 9L0 4.5Z', opt: 'M2.5 .5H6.5L9 4.5L6.5 8.5H2.5L0 4.5Z', text: 'M.5 .5H8.5V8.5H.5Z'};
const shape = (t, full = true) => `<svg class="ic" viewBox="0 0 9 9"><path d="${SH[t]}" fill="${full ? `var(--${t})` : '#1B1B1E'}" stroke="var(--${t})" stroke-width="1.3"/></svg>`;
// Ícones de 9×9, um por categoria
const IC = {
  trig: ['#CEA05A', '..#####..', '.#.....#.', '#...#...#', '#...#...#', '#...###.#', '#.......#', '#.......#', '.#.....#.', '..#####..'],
  sens: ['#9CC2F0', '.........', '..#####..', '.#..#..#.', '#...#...#', '#..#....#', '#.##....#', '#.......#', '#########', '.........'],
  port: ['#E09A7C', '#####....', '#####....', '#####.##.', '########.', '#########', '########.', '#####.##.', '#####....', '#####....'],
  math: ['#CEC4B5', '......#..', '.######..', '......#..', '.........', '.........', '..#......', '..######.', '..#......', '.........'],
  flow: ['#F6EDD8', '......###', '....##.#.', '...#.....', '####..###', '...#.....', '....##.#.', '......###', '.........', '.........'],
  note: ['#E0D2AE', '########.', '#......#.', '#.####.#.', '#......#.', '#.####.#.', '#......#.', '#.##.###.', '#....#...', '######...'],
  frame: ['#CEA05A', '###...###', '#.......#', '#.......#', '.........', '.........', '.........', '#.......#', '#.......#', '###...###']};
const icon = k => { const [c, ...r] = IC[k]; return `<svg class="ic" viewBox="0 0 9 9" shape-rendering="crispEdges" fill="${c}">${r.map((l, y) => [...l].map((p, x) => p === '#' ? `<rect x="${x}" y="${y}" width="1" height="1"/>` : '').join('')).join('')}</svg>`; };
const CAT = {interval: 'trig', sensor: 'sens', port: 'port', remap: 'math', seq: 'flow', note: 'note', frame: 'frame'};

/* ===== 2. Aeronave simulada e contexto de cada dispositivo ===== */
const c = (id, l, t, u = '', min, max, main) => ({id, l, t, u, min, max, main});
const COMMON = [c('valid', 'Leitura válida', 'bool'), c('status', 'Situação', 'opt'), c('operating', 'Operando', 'bool'), c('age', 'Idade', 'num', 'ticks')];
const RED = [c('redstone_out', 'Redstone que sai', 'num', '', 0, 15), c('redstone_in', 'Redstone que chega', 'num', '', 0, 15)];
const KIN = [c('rpm', 'Rotação', 'num', 'RPM', -256, 256), c('overstressed', 'Sobrecarregado', 'bool')];
const W0 = () => ({fuel: 92.4, water: 41, thr: 9, autoThr: true, agl: 14, vs: 0, stress: 62, autoStress: true, roll: 0, spd: 8, yaw: 40, takeN: false, cutF: false, noAgl: false, swap: false, tick: 0});
let W = W0();
const B = {   // bloco: nome, comandos em redstone, leituras próprias, valores
  nixie: {n: 'Nixie Tube', cmd: [c('value', 'Valor mostrado', 'num', '', 0, 15)], rd: [c('text', 'Texto', 'text', '', 0, 0, 1), c('strength', 'Força', 'num', '', 0, 15)], s: d => ({text: String(d.out.value || 0), strength: d.out.value || 0})},
  throttle: {n: 'Throttle Lever', cmd: [], rd: [c('position', 'Posição', 'num', '', 0, 15, 1), c('inverted', 'Invertida', 'bool')], s: () => ({position: W.thr, inverted: false})},
  burner: {n: 'Hot Air Burner', cmd: [c('strength', 'Força', 'num', '', 0, 15)], rd: [c('balloon_volume', 'Balão', 'num', 'm³', 0, 0, 1), c('gas', 'Gás', 'num', 'm³'), c('balloon_capacity', 'Capacidade', 'num', 'm³'), c('balloon_lift', 'Sustentação', 'num', 'pN')], s: d => ({balloon_volume: 812, gas: 400 + 27 * (d.out.strength || 0), balloon_capacity: 1024, balloon_lift: 310 * (d.out.strength || 0)})},
  clutch: {n: 'Clutch', cmd: [c('powered', 'Desacoplar', 'bool')], rd: [c('is_powered', 'Desacoplada', 'bool', '', 0, 0, 1), ...KIN], s: d => ({is_powered: !!d.out.powered, rpm: d.out.powered ? 0 : 64, overstressed: W.stress > 100})},
  lamp: {n: 'Redstone Lamp', cmd: [c('lit', 'Acender', 'bool')], rd: [c('is_lit', 'Acesa', 'bool', '', 0, 0, 1)], s: d => ({is_lit: !!d.out.lit})},
  wheel: {n: 'Steering Wheel', cmd: [], rd: [c('angle', 'Ângulo', 'num', '°', -180, 180, 1), c('angle_limit', 'Limite', 'num', '°', 1, 360), c('in_use', 'Em uso', 'bool')], s: () => ({angle: W.yaw, angle_limit: 180, in_use: Math.abs(W.yaw) > 5})},
  mount: {n: 'Wheel Mount', cmd: [c('steer', 'Direção', 'num', '', 0, 15)], rd: [c('extension', 'Suspensão', 'num', 'm', -.45, .65, 1), c('tyre', 'Pneu', 'text')], s: () => ({extension: .12, tyre: 'Large Tire'})},
  brake: {n: 'Wheel Mount', cmd: [c('brake', 'Freio', 'num', '', 0, 15)], rd: [c('extension', 'Suspensão', 'num', 'm', -.45, .65, 1), c('tyre', 'Pneu', 'text')], s: () => ({extension: .1, tyre: 'Large Tire'})},
  chain: {n: 'Adjustable Chain Gearshift', cmd: [c('speed', 'Velocidade', 'num', '', 0, 15)], rd: [c('is_powered', 'Energizada', 'bool', '', 0, 0, 1), ...KIN], s: d => ({is_powered: d.out.speed > 0, rpm: 32 + 2 * (d.out.speed || 0), overstressed: false})},
  dock: {n: 'Docking Connector', cmd: [c('dock', 'Acoplar', 'bool')], rd: [c('docked', 'Acoplado', 'bool', '', 0, 0, 1)], s: d => ({docked: !!d.out.dock})},
  probe: {n: 'System Probe', cat: 'Combustível', rd: [c('percent', 'Nível', 'num', '%', 0, 100, 1), c('amount', 'Quantidade', 'num', 'mB', 0, 16000, 1), c('severity', 'Severidade', 'opt', '', 0, 0, 1), c('capacity', 'Capacidade', 'num', 'mB'), c('free', 'Livre', 'num', 'mB', 0, 16000), c('kind', 'Conteúdo', 'opt'), c('signal', 'Sinal', 'num', '', 0, 15), c('caution', 'Limite de atenção', 'num', '%', 0, 100), c('warning', 'Limite de alerta', 'num', '%', 0, 100), c('inverted', 'Alerta ao encher', 'bool'), c('mode', 'Modo', 'opt'), c('label', 'Nome', 'text')],
    s: d => { const p = W[d.k]; return {percent: p, amount: p * 160, severity: p < 10 ? 'Alerta' : p < 25 ? 'Atenção' : 'Normal', capacity: 16000, free: 16000 - p * 160, kind: 'Fluido', signal: Math.floor(p * .15), caution: 25, warning: 10, inverted: false, mode: 'Auto', label: d.name}; }},
  radar: {n: 'Radar Altimeter', rd: [c('altitude', 'Altura', 'num', 'bl', 0, 128, 1), c('signal', 'Sinal', 'num', '', 0, 15), c('last_altitude', 'Última altura válida', 'num', 'bl', 0, 128), c('signal_min', 'Início da faixa', 'num', 'bl', 0, 128), c('signal_max', 'Fim da faixa', 'num', 'bl', 0, 128), c('output_mode', 'Modo da saída', 'opt')],
    s: () => W.noAgl ? {altitude: null, signal: 0, last_altitude: W.agl, signal_min: 0, signal_max: 32, output_mode: 'Faces'} : {altitude: W.agl, signal: cl(Math.round(15 - W.agl / 32 * 15), 0, 15), last_altitude: W.agl, signal_min: 0, signal_max: 32, output_mode: 'Faces'}},
  aru: {n: 'Attitude Reference Unit', rd: [c('pitch', 'Arfagem', 'num', '°', -90, 90, 1), c('roll', 'Inclinação', 'num', '°', -180, 180, 1), c('heading', 'Proa', 'num', '°', 0, 360, 1), c('vertical_speed', 'Vel. vertical', 'num', 'bl/s', -20, 20, 1), c('turn_rate', 'Curva', 'num', '°/s', -45, 45), c('slip', 'Derrapagem', 'num', '°', -45, 45), c('altitude', 'Altitude', 'num', 'bl', -64, 320), c('altitude_raw', 'Y do mundo', 'num'), c('sea_level', 'Nível do mar', 'num'), c('on_ground', 'Fora de aeronave', 'bool'), c('pitch_offset', 'Ajuste de arfagem', 'num', '°'), c('roll_offset', 'Ajuste de inclinação', 'num', '°'), c('damping', 'Amortecimento', 'opt')],
    s: () => ({pitch: W.vs * 4, roll: W.roll, heading: 127, vertical_speed: W.vs, turn_rate: W.roll / 6, slip: .4, altitude: 38 + W.agl, altitude_raw: 101 + W.agl, sea_level: 63, on_ground: false, pitch_offset: 0, roll_offset: 0, damping: 'Médio'})},
  scan: {n: 'Terrain Scanner', contact: 1, rd: [c('nearest', 'Mais próximo', 'num', 'bl', 0, 128, 1), c('contacts', 'Contatos', 'num', '', 0, 0, 1), c('contact_distance', 'Distância do contato', 'num', 'bl', 0, 128, 1), c('contact_exists', 'Contato existe', 'bool'), c('contact_x', 'Direção X', 'num', '', -1, 1), c('contact_y', 'Direção Y', 'num', '', -1, 1), c('contact_z', 'Direção Z', 'num', '', -1, 1), c('contact_age', 'Idade do contato', 'num', 'ticks'), c('contact_ray', 'Raio', 'num'), c('coverage', 'Cobertura', 'num', '%', 0, 100), c('sampled_rays', 'Raios medidos', 'num'), c('total_rays', 'Raios no total', 'num'), c('side', 'Lado', 'opt'), c('opening_angle', 'Abertura', 'num', '°', 30, 180), c('signal_front', 'Sinal frontal', 'num', '', 0, 15), c('range_front_min', 'Início da faixa', 'num', 'bl', 0, 128), c('range_front_max', 'Fim da faixa', 'num', 'bl', 0, 128)],
    s: (d, n) => { const k = Math.round(n?.p.contact || 1), D = 22 + 6 * Math.sin(W.tick / 90), ok = k >= 1 && k <= 7; return {nearest: D, contacts: 7, contact_exists: ok, contact_distance: ok ? D + (k - 1) * 4.3 : null, contact_x: ok ? .1 * k : null, contact_y: ok ? -.2 : null, contact_z: ok ? .97 : null, contact_age: ok ? 3 : null, contact_ray: ok ? 40 + k : null, coverage: 100, sampled_rays: 256, total_rays: 256, side: 'Frente', opening_angle: 90, signal_front: cl(Math.round(15 - D / 8.6), 0, 15), range_front_min: 0, range_front_max: 128}; }},
  vel: {n: 'Velocity Sensor', rd: [c('speed', 'Velocidade', 'num', 'bl/s', -50, 50, 1), c('speed_max', 'Máximo', 'num', 'bl/s', 1, 50), c('signal', 'Sinal', 'num', '', 0, 15)], s: () => ({speed: W.spd, speed_max: 50, signal: Math.round(W.spd * .3)})},
  stress: {n: 'Stressometer', rd: [c('stress_percent', 'Uso', 'num', '%', 0, 100, 1), c('overstressed', 'Sobrecarregado', 'bool', '', 0, 0, 1), c('stress', 'Carga', 'num', 'su'), c('stress_capacity', 'Capacidade', 'num', 'su'), c('stress_free', 'Folga', 'num', 'su'), c('rpm', 'Rotação', 'num', 'RPM', -256, 256), c('rpm_abs', 'Rotação sem sinal', 'num', 'RPM', 0, 256), c('direction', 'Sentido', 'num', '', -1, 1)],
    s: () => ({stress_percent: W.stress, overstressed: W.stress > 100, stress: W.stress * 40.96, stress_capacity: 4096, stress_free: 4096 - W.stress * 40.96, rpm: 64, rpm_abs: 64, direction: 1})}};
const D = {}, dev = (id, b, name, pos, port, x = {}) => D[id] = {id, b, name, pos, port, out: {}, on: port && !!B[b].cmd.length && x.on !== 0, ...x};
const devs = () => { for (const k in D) delete D[k];
  dev('fuel', 'probe', 'Combustível', '3, 0, −2', 0, {k: 'fuel'}); dev('water', 'probe', 'Água', '5, 0, −2', 0, {k: 'water'}); dev('radar', 'radar', 'Radar Altimeter', '0, −3, 4', 0); dev('aru', 'aru', 'Attitude Reference Unit', '1, 1, 0', 0); dev('scan', 'scan', 'Terrain Scanner', '0, −1, 9', 0); dev('vel', 'vel', 'Velocity Sensor', '0, 2, 8', 0); dev('str', 'stress', 'Stressometer', '−4, 0, −6', 0);
  dev('nx1', 'nixie', 'Nixie do painel', '2, 1, 3', 1, {on: 0}); dev('nx2', 'nixie', 'Nixie da água', '3, 1, 3', 1); dev('nx3', 'nixie', 'Nixie da carga', '4, 1, 3', 1);
  dev('thr', 'throttle', 'Manete', '1, 1, 3', 1); dev('b1', 'burner', 'Burner principal', '0, 6, 0', 1, {on: 0}); dev('b2', 'burner', 'Burner de proa', '0, 6, 5', 1); dev('b3', 'burner', 'Burner de popa', '0, 6, −5', 1);
  dev('cl', 'clutch', 'Embreagem', '−3, 0, −6', 1); dev('lmp', 'lamp', 'Luz de carga', '2, 2, 3', 1); dev('lm2', 'lamp', 'Luz de solo', '3, 2, 3', 1); dev('whl', 'wheel', 'Volante', '0, 1, 3', 1);
  dev('wm1', 'mount', 'Roda esquerda', '−2, −3, 5', 1); dev('wm2', 'mount', 'Roda direita', '2, −3, 5', 1); dev('brk', 'brake', 'Freio', '0, −3, −4', 1); dev('chn', 'chain', 'Hélices', '−3, 1, −7', 1); dev('dck', 'dock', 'Engate', '0, −2, −8', 1, {on: 0}); };
devs();
const blk = d => B[d.id === 'b1' && W.swap ? 'lamp' : d.b];
const reads = d => [...blk(d).rd, ...(d.port ? RED : COMMON)];
const cmds = d => d.port ? blk(d).cmd : [];
const gone = d => !d || d.id === 'fuel' && W.cutF || $('st').value === 'net' && ['b2', 'b3', 'str'].includes(d.id);
function sample(d, ch, n) {
  if (gone(d)) return {v: null, why: 'Fora da rede'};
  const s = blk(d).s(d, n), bad = d.id === 'radar' && W.noAgl;
  const x = {valid: !bad, status: bad ? 'Sem leitura' : 'Válida', operating: true, age: 1, redstone_out: 0, redstone_in: 0, ...s}[ch];
  return x === undefined ? {v: null, why: 'O bloco atual não tem esta leitura'} : x === null ? {v: null, why: d.id === 'radar' ? 'Sem solo no alcance' : 'Contato não existe'} : {v: x};
}
function world() {
  W.tick++; const t = W.tick;
  W.fuel = Math.max(0, W.fuel - .002);
  if (W.autoThr) W.thr = Math.round(8 + 6 * Math.sin(t / 60));
  if (W.autoStress) W.stress = D.cl.out.powered ? 40 : 82 + 24 * Math.sin(t / 110);
  W.roll = 14 * Math.sin(t / 130); W.yaw = Math.round(70 * Math.sin(t / 100)); W.spd = 12 + 5 * Math.sin(t / 170);
  const lift = D.b1.port && (D.b1.out.strength ?? 7.5);
  W.vs = cl(W.vs + (lift - 7.5) * .004 - W.vs * .02, -4, 4); W.agl = cl(W.agl + W.vs / 20, 0, 128); if (W.agl <= 0) W.vs = 0;
}

/* ===== 3. Documento: nodes, pinos, regras ===== */
const HD = 26, RH = 13, GRID = 8;
let doc, applied, on = true, sel = new Set(), wsel = null, hist = [], undo = [], redo = [], view = {x: 40, y: 40, z: 1}, tab = 'flow', rtab = 'node', scen = 'nixie';
const N = (id, d = doc) => d.nodes.find(n => n.id === id);
const WI = {interval: 112, sensor: 140, port: 140, remap: 128, seq: 84};
const isBox = n => n.type !== 'note' && n.type !== 'frame';
function pins(n) {
  const e = (id, l = '') => c(id, l, 'exec');
  if (n.type === 'interval') return {i: [], o: [e('then')]};
  if (n.type === 'seq') { const u = doc && doc.nodes.includes(n) ? doc : applied || doc; let k = 1; for (const w of (u?.wires || [])) if (w.a[0] === n.id) k = Math.max(k, +w.a[1].slice(1) + 1); return {i: [e('run')], o: Array.from({length: Math.max(2, k)}, (_, i) => e('s' + (i + 1), String(i + 1)))}; }
  if (n.type === 'remap') return {i: [c('value', 'Valor', 'num')], o: [c('result', 'Resultado', 'num')]};
  const d = D[n.dev];
  if (n.type === 'port') return {i: [e('run'), ...cmds(d)], o: [e('then'), ...reads(d)]};
  if (n.type === 'sensor') return {i: blk(d).contact ? [c('contact', 'Contato nº', 'num', '', 1, 99)] : [], o: reads(d)};
  return {i: [], o: []};
}
const pin = (n, p, side) => pins(n)[side].find(x => x.id === p);
const winto = (n, p, d = doc) => d.wires.find(w => w.b[0] === n && w.b[1] === p);
const wfrom = (n, p, d = doc) => d.wires.filter(w => w.a[0] === n && w.a[1] === p);
const wk = w => w.a.join('|') + '>' + w.b.join('|');
const wt = w => { const a = N(w.a[0]), b = N(w.b[0]); return (a && pin(a, w.a[1], 'o') || b && pin(b, w.b[1], 'i') || {t: 'num'}).t; };
const title = n => n.name || (n.dev ? D[n.dev].name : {interval: `A cada ${n.p.ticks} ticks`, remap: 'Remapear', seq: 'Sequência', note: 'Anotação', frame: 'Moldura'}[n.type]);
const subt = n => n.dev ? (blk(D[n.dev]).n === title(n) ? 'Sensor' : blk(D[n.dev]).n) : {interval: 'Gatilho', remap: 'Muda a escala', seq: 'Em ordem'}[n.type];
function rows(n) {      // cada linha: {i,o: pino, l, f: campo}
  const p = pins(n), R = [], has = x => winto(n.id, x), out = x => wfrom(n.id, x).length;
  if (n.type === 'interval') return [{f: 'ticks', l: 'Intervalo'}];
  if (n.type === 'seq') return p.o.map(o => ({o, l: ''}));
  if (n.type === 'remap') return n.view === 'compact' ? [{i: p.i[0], l: 'Valor'}, {o: p.o[0], l: 'Resultado'}] : [{i: p.i[0], l: 'Valor'}, {f: 'in', l: 'De'}, {f: 'out', l: 'Para'}, {o: p.o[0], l: 'Resultado'}];
  for (const i of p.i) if (i.t !== 'exec' && (n.view !== 'compact' || has(i.id) || n.p[i.id] != null)) R.push({i, l: i.l});
  let hid = 0; const old = id => Object.values(B).flatMap(b => [...(b.cmd || []), ...b.rd]).find(q => q.id === id)?.l || id, lost = (side, id, t) => ({[side]: {...c(id, old(id), t), miss: 1}, l: old(id)});
  for (const w of doc.wires) if (w.b[0] === n.id && w.b[1] !== 'run' && !p.i.some(x => x.id === w.b[1])) R.push(lost('i', w.b[1], wt(w)));
  for (const o of p.o) if (o.t !== 'exec') if (n.view === 'all' || out(o.id) || n.view !== 'compact' && o.main) R.push({o, l: o.l}); else hid++;
  for (const w of doc.wires) if (w.a[0] === n.id && w.a[1] !== 'then' && !p.o.some(x => x.id === w.a[1]) && !R.some(r => r.o?.id === w.a[1])) R.push(lost('o', w.a[1], wt(w)));
  if (n.view !== 'compact' && (hid || n.view === 'all')) R.push({more: hid});
  return R;
}
function foot(n) {
  const d = D[n.dev];
  if (d && gone(d)) return ['', '⚠ Ausente · <a data-act="repoint">Apontar…</a>'];
  if (n.type === 'port' && d.id === 'nx1' && W.takeN) return ['', '⚠ A tela comanda'];
  if (rows(n).some(r => (r.i || r.o)?.miss)) return ['', '⚠ O bloco mudou'];
  const e = problems().find(q => q.id === n.id && q.l === 'aviso'); if (e && !/rede|bloco/.test(e.m)) return ['', '⚠ ' + esc(e.s)];
  if (draft.has(n.id)) return ['d', 'Não aplicado'];
  return null;
}
const size = n => isBox(n) ? [WI[n.type], HD + rows(n).length * RH + 4 + (foot(n) ? RH : 0)] : [n.w, n.h];
function pinXY(n, id, side) {
  const [w] = size(n), x = side === 'i' ? 0 : w; if (id === 'run' || id === 'then') return [n.x + x, n.y + 13];
  const k = rows(n).findIndex(r => r[side]?.id === id); return [n.x + x, n.y + HD + (k < 0 ? 0 : k) * RH + RH / 2 + 1];
}
const execPins = n => ({i: n.type === 'port' || n.type === 'seq', o: n.type === 'port' || n.type === 'interval'});
const comp = (o, i) => o === i || o === 'bool' && i === 'num' || o === 'opt' && i === 'text';
const why = (o, i) => o === 'exec' || i === 'exec' ? 'Execução e dado não se misturam' : `${TN[o]} não entra em ${TN[i]}` + (o === 'num' && i === 'bool' ? '. O node Comparar chega na beta seguinte' : o === 'text' ? '. O tradutor de texto vem depois' : '');
function cyc(a, b) { const seen = new Set(), go = x => x === a || !seen.has(x) && (seen.add(x), doc.wires.some(w => w.a[0] === x && go(w.b[0]))); return go(b); }
const add = o => { const n = {id: doc.next++, x: 0, y: 0, p: {}, view: 'open', ...cp(o)}; doc.nodes.push(n); return n; };
const refuse = (a, b) => { const o = pin(N(a[0]), a[1], 'o'), i = pin(N(b[0]), b[1], 'i'); return a[0] === b[0] ? 'É o mesmo node' : !o || !i ? 'Pino ausente' : !comp(o.t, i.t) ? why(o.t, i.t) : cyc(a[0], b[0]) ? 'Isso fecharia um ciclo' : ''; };
const rng = q => q && q.t === 'bool' ? [0, 1] : q && q.max > q.min ? [q.min, q.max] : null;
function connect(a, b) {
  const r = refuse(a, b); if (r) return toast(r), false;
  const A = N(a[0]), Bn = N(b[0]), o = pin(A, a[1], 'o'), i = pin(Bn, b[1], 'i');
  doc.wires = doc.wires.filter(w => !(w.b[0] === b[0] && w.b[1] === b[1]));
  if (o.t === 'exec') { const old = wfrom(...a)[0];
    if (old && A.type === 'seq') a = [a[0], pins(A).o.find(q => !wfrom(a[0], q.id).length).id];
    else if (old) { const tgt = N(old.b[0]), s = add({type: 'seq'}); [s.x, s.y] = [snap(A.x + size(A)[0] + 40), snap(A.y)];
      doc.wires = doc.wires.filter(w => w !== old); doc.wires.push({a, b: [s.id, 'run']}, {a: [s.id, 's1'], b: old.b}, {a: [s.id, 's2'], b}); room(s); toast('Uma saída leva a um só destino: criei uma Sequência, que roda na ordem 1, 2…'); return true; } }
  doc.wires.push({a, b});
  if (Bn.type === 'remap' && rng(o)) [Bn.p.inMin, Bn.p.inMax] = rng(o);
  if (A.type === 'remap' && rng(i)) [A.p.outMin, A.p.outMax] = rng(i);
  const x = rng(o), y = rng(i);
  if (o.t === 'num' && Bn.type === 'port' && A.type !== 'remap' && x && y && (x[0] !== y[0] || x[1] !== y[1])) {
    const w = {a, b}; toast(`${o.l} vai de ${x.join(' a ')}; ${i.l} aceita ${y.join(' a ')}.`, 'Inserir Remapear', () => edit(() => { const q = doc.wires.find(z => wk(z) === wk(w)); q && insertOn(q, {type: 'remap', p: {...RM}}); })); }
  return true;
}
const RM = {inMin: 0, inMax: 100, outMin: 0, outMax: 15, clamp: true};
function insertOn(w, o) {
  const A = N(w.a[0]), Z = N(w.b[0]), n = add(o), t = wt(w), P = pins(n), i = P.i.find(q => comp(t, q.t)), u = P.o.find(q => comp(q.t, pin(Z, w.b[1], 'i').t));
  const [ax, ay] = pinXY(A, w.a[1], 'o'), [bx, by] = pinXY(Z, w.b[1], 'i'), gap = bx - ax, wide = size(n)[0];
  [n.x, n.y] = [snap(ax + Math.max(32, (gap - wide) / 2)), snap(t === 'exec' ? ay - 13 : (ay + by) / 2 - 30)];
  doc.wires = doc.wires.filter(q => q !== w); if (i) connect(w.a, [n.id, i.id]); if (u) connect([n.id, u.id], w.b); room(n); sel = new Set([n.id]);
}
const fkids = (f, d = doc) => d.nodes.filter(n => n !== f && n.x >= f.x && n.y >= f.y && n.x < f.x + f.w && n.y < f.y + f.h);
let kids = new Map();
const keep = () => { kids = new Map(doc.nodes.filter(n => n.type === 'frame').map(f => [f.id, fkids(f).map(n => n.id)])); };
function refit() { for (const [f, k] of kids) { const F = N(f), m = k.map(i => N(i)).filter(Boolean); if (F && m.length) Object.assign(F, around(m)); } }
const around = m => { const x = Math.min(...m.map(n => n.x)) - 16, y = Math.min(...m.map(n => n.y)) - 14; return {x, y, w: Math.max(...m.map(n => n.x + size(n)[0])) + 28 - x, h: Math.max(...m.map(n => n.y + size(n)[1])) + 14 - y}; };
// abre espaço: se o node novo caiu sobre outros, empurra para a direita tudo o que vem depois
function room(n) { const [w, h] = size(n), hit = doc.nodes.filter(m => m !== n && isBox(m) && m.x < n.x + w + 24 && m.x + size(m)[0] > n.x && m.y < n.y + h + 8 && m.y + size(m)[1] > n.y); if (!hit.length) return; const x0 = Math.min(...hit.map(m => m.x)), d = snap(n.x + w + 40 - x0); for (const m of doc.nodes) if (m !== n && isBox(m) && m.x >= x0) m.x += d; refit(); }
const snap = v => Math.round(v / GRID) * GRID;
function remove(ids) {
  for (const id of ids) { const i = winto(id, 'run'), o = wfrom(id, 'then')[0]; doc.nodes = doc.nodes.filter(n => n.id !== id); doc.wires = doc.wires.filter(w => w.a[0] !== id && w.b[0] !== id); if (i && o && N(i.a[0]) && N(o.b[0])) doc.wires.push({a: i.a, b: o.b}); }
}
let pmemo = null;
function problems() {
  if (pmemo) return pmemo; const P = [], put = {}; pmemo = P;
  const q = (n, m, s, l = 'aviso') => P.push({id: n.id, m, s, l});
  for (const n of doc.nodes) { const d = D[n.dev];
    if (d && gone(d)) q(n, `${title(n)} está fora da rede`, 'Fora da rede');
    if (n.type === 'interval' && !wfrom(n.id, 'then').length) q(n, 'O gatilho não leva a nada', 'Sem destino');
    if (n.type === 'remap' && !winto(n.id, 'value')) q(n, 'Remapear sem valor de entrada', 'Falta o valor');
    if (n.type === 'remap' && n.p.inMin === n.p.inMax) q(n, 'A faixa de entrada tem tamanho zero', 'Faixa vazia', 'erro');
    if (n.type === 'port') { const live = reach(n.id), cs = cmds(d).filter(x => winto(n.id, x.id) || n.p[x.id] != null);
      if (cs.length && !live) q(n, `${title(n)} tem comando, mas nenhum gatilho chega nela`, 'Nenhum gatilho');
      if (!cs.length && winto(n.id, 'run')) q(n, `${title(n)} é executada sem nenhum comando`, 'Nada para comandar');
      if (live) for (const x of cs) { const k = d.id + x.id; if (put[k]) q(n, `${title(n)} recebe ${x.l} em dois lugares; vale o último`, 'Comando repetido'); put[k] = 1; }
      if (doc.wires.some(w => w.b[0] === n.id && !pin(n, w.b[1], 'i') || w.a[0] === n.id && !pin(n, w.a[1], 'o'))) q(n, `O bloco de ${title(n)} mudou e um pino sumiu`, 'O bloco mudou'); } }
  return P;
}
const reach = id => { const seen = new Set(), up = x => { if (seen.has(x)) return false; seen.add(x); const n = N(x); if (!n) return false; if (n.type === 'interval') return true; const w = winto(x, 'run'); return !!w && up(w.a[0]); }; return up(id); };

/* ===== 4. Rascunho, aplicado e motor ===== */
let draft = new Set(), nchg = 0;
const sig = (n, d) => J([n.type, n.dev, n.p, d.wires.filter(w => w.b[0] === n.id).map(wk).sort()]);
function diff() { draft = new Set(); nchg = 0; for (const n of doc.nodes) if (isBox(n)) { const o = N(n.id, applied); if (!o || sig(o, applied) !== sig(n, doc)) { draft.add(n.id); nchg++; } } for (const o of applied.nodes) if (isBox(o) && !N(o.id)) nchg++; }
let vals = {}, fired = {}, used = {};
function evalIn(n, p, m) { const w = winto(n.id, p, applied); if (!w) return n.p[p] != null ? {v: n.p[p]} : null; used[wk(w)] = W.tick; const a = N(w.a[0], applied); return evalOut(a, w.a[1], m); }
function evalOut(n, p, m) {
  const k = n.id + '|' + p; if (m[k]) return m[k]; let r;
  if (n.type === 'remap') { const i = evalIn(n, 'value', m) || {v: null, why: 'Falta o valor'}; vals[n.id + '|value'] = i; const q = n.p, x = i.v === null ? null : +i.v;
    if (x === null) r = i; else if (q.inMin === q.inMax) r = {v: null, why: 'Faixa de entrada vazia'}; else { const u = (x - q.inMin) / (q.inMax - q.inMin); r = {v: q.outMin + (q.clamp ? cl(u, 0, 1) : u) * (q.outMax - q.outMin)}; } }
  else { if (n.dev === 'scan') { const ct = evalIn(n, 'contact', m); r = sample(D[n.dev], p, {p: {contact: ct?.v ?? 1}}); } else r = sample(D[n.dev], p, n); }
  return m[k] = vals[k] = r;
}
function run(id, m, depth = 0) {
  const n = N(id, applied); if (!n || depth > 60) return; const next = p => { for (const w of wfrom(id, p, applied)) { fired[wk(w)] = W.tick; run(w.b[0], m, depth + 1); } };
  if (n.type === 'seq') { for (let i = 1; i < 20; i++) next('s' + i); return; }
  if (n.type === 'port') { const d = D[n.dev]; for (const x of cmds(d)) { const r = evalIn(n, x.id, m); if (!r) continue; const k = n.id + '|' + x.id; let v = r.v, raw = v;
    if (v !== null) { if (x.t === 'num') { raw = +v; v = cl(Math.round(raw), x.min, x.max); } d.nul = 0; } else d.nul = (d.nul || 0) + 1;
    vals[k] = {v, raw, why: r.why}; if (gone(d)) vals[k] = {v: null, why: 'Fora da rede'}; else if (d.id === 'nx1' && W.takeN) d.out[x.id] = 7; else if (v !== null) d.out[x.id] = v; else if (d.nul > 3) d.out[x.id] = 0; } }
  next('then');
}
function tick() { world(); if (on) { const m = {}; for (const n of applied.nodes) if (n.type === 'interval' && W.tick % n.p.ticks === 0) { fired['t' + n.id] = W.tick; run(n.id, m); } } }
const safe = keepIds => { for (const k in D) if (!keepIds?.has(k)) D[k].out = {}; };
const driven = d => new Set(d.nodes.filter(n => n.type === 'port' && cmds(D[n.dev]).some(x => winto(n.id, x.id, d) || n.p[x.id] != null)).map(n => n.dev));
const now = () => new Date().toLocaleTimeString('pt-BR', {hour: '2-digit', minute: '2-digit'});
const snapDoc = k => { hist.unshift({k, h: now(), n: doc.nodes.filter(isBox).length, d: cp(k === 'Aplicado' ? applied : doc)}); let a = 0, r = 0; hist = hist.filter(x => x.k === 'Aplicado' ? ++a <= 3 : ++r <= 5); };
function apply(force) {
  const er = problems().filter(q => q.l === 'erro'); if (er.length) { rtab = 'prob'; R.classList.remove('shut'); all(); return toast(`${er.length} erro impede aplicar`); }
  const need = [...driven(doc)].filter(k => !D[k].on), av = problems().length;
  if (!force && (need.length || av)) return modal(`<h3>Aplicar o fluxo</h3>${need.length ? `<p>A saída destas portas está desligada e será ligada:</p>${need.map(k => `<p>  ▸ ${esc(D[k].name)} <span class="mut">${blk(D[k]).n} em ${D[k].pos}</span></p>`).join('')}` : ''}${av ? `<p class="wc">⚠ ${av} aviso${av > 1 ? 's' : ''}. O fluxo roda mesmo assim.</p>` : ''}<div class="bt"><button data-act="mclose">Voltar</button><button class="pri" data-act="doapply">Aplicar</button></div>`);
  need.forEach(k => D[k].on = true); applied = cp(doc); vals = {}; fired = {}; used = {}; safe(driven(applied)); snapDoc('Aplicado'); on = true; all(); toast('Aplicado. O fluxo novo já está rodando.');
}
function edit(f) { if (ro()) return toast('Só leitura: Alex está editando'); const b = J(doc); keep(); f(); if (J(doc) === b) return all(); undo.push(b); if (undo.length > 100) undo.shift(); redo = []; all(); }
const ro = () => $('st').value === 'other';
const time = (a, b) => { if (!a.length || ro()) return; b.push(J(doc)); doc = JSON.parse(a.pop()); sel = new Set([...sel].filter(i => N(i))); wsel = null; all(); };

/* ===== 5. Auto-organizar ===== */
function layout(ids) {
  const S = doc.nodes.filter(n => isBox(n) && (!ids || ids.has(n.id))), I = new Set(S.map(n => n.id)), ws = doc.wires.filter(w => I.has(w.a[0]) && I.has(w.b[0])); if (!S.length) return;
  const ox = Math.min(...S.map(n => n.x)), oy = Math.min(...S.map(n => n.y)), gp = {}, find = i => gp[i] === i ? i : gp[i] = find(gp[i]); I.forEach(i => gp[i] = i);
  ws.forEach(w => gp[find(w.a[0])] = find(w.b[0]));
  for (const k of kids.values()) k.filter(i => I.has(i)).forEach((i, _, a) => gp[find(i)] = find(a[0]));
  const G = {}; S.forEach(n => (G[find(n.id)] ||= []).push(n)); const boxes = [];
  for (const g of Object.values(G)) {
    const L = {}, depth = i => L[i] ??= Math.max(-1, ...ws.filter(w => w.b[0] === i).map(w => depth(w.a[0]))) + 1; g.forEach(n => depth(n.id));
    const ex = n => ws.some(w => (w.a[0] === n.id || w.b[0] === n.id) && wt(w) === 'exec');
    for (let k = 0; k < 8; k++) for (const n of g) if (!ex(n)) { const o = ws.filter(w => w.a[0] === n.id).map(w => L[w.b[0]]); if (o.length) L[n.id] = Math.min(...o) - 1; }
    const cols = []; g.forEach(n => (cols[L[n.id]] ||= []).push(n)); const cur = []; let x = 0;
    const src = n => { const w = ws.find(w => w.b[0] === n.id && w.b[1] === 'run'); return w ? pinXY(N(w.a[0]), w.a[1], 'o')[1] : 0; };
    cols.forEach((cc, l) => { const e = cc.filter(ex); e.forEach(n => n.y = 0); e.sort((a, b) => src(a) - src(b)); let y = 0; for (const n of e) { n.y = snap(Math.max(y, l && e.length > 1 ? src(n) - 13 : 0)); y = n.y + size(n)[1] + 24; } cur[l] = y; });
    // nenhum dado fica no caminho de um fio de execução que atravessa a coluna
    for (const w of ws) if (wt(w) === 'exec') for (let l = L[w.a[0]] + 1; l < L[w.b[0]]; l++) cur[l] = Math.max(cur[l] || 0, pinXY(N(w.a[0]), w.a[1], 'o')[1] + 27, pinXY(N(w.b[0]), 'run', 'i')[1] + 27);
    // os dados descem para perto de quem os usa, da direita para a esquerda
    for (let l = cols.length - 1; l >= 0; l--) { const want = n => { const o = ws.filter(w => w.a[0] === n.id); return o.length ? Math.min(...o.map(w => pinXY(N(w.b[0]), w.b[1], 'i')[1])) - HD - 6 : 0; }; const dd = (cols[l] || []).filter(n => !ex(n)).sort((a, b) => want(a) - want(b)); let y = cur[l] || 0; for (const n of dd) { n.y = snap(Math.max(y, want(n))); y = n.y + size(n)[1] + 16; } }
    cols.forEach(cc => { const w = Math.max(...cc.map(n => size(n)[0])); cc.forEach(n => n.x = snap(x + (ex(n) ? w - size(n)[0] : 0))); x += w + 40; });
    const a = around(g); boxes.push({g, ...a});
  }
  const area = boxes.reduce((s, b) => s + b.w * b.h, 0), maxW = Math.max(Math.sqrt(area * 1.9), ...boxes.map(b => b.w)); boxes.sort((a, b) => b.h - a.h); let X = 0, Y = 0, h = 0;
  for (const b of boxes) { if (X && X + b.w > maxW) { X = 0; Y += h + 48; h = 0; } const dx = snap(ox + X - b.x - 16), dy = snap(oy + Y - b.y - 14); b.g.forEach(n => { n.x += dx; n.y += dy; }); X += b.w + 32; h = Math.max(h, b.h); }
  refit();
}

/* ===== 6. Cenários ===== */
const mk = f => { doc = {name: '', nodes: [], wires: [], next: 1}; const n = (type, o = {}) => add({type, ...o, p: {...(type === 'remap' ? RM : type === 'interval' ? {ticks: 10} : {}), ...o.p}}).id, w = (a, p, b, q) => doc.wires.push({a: [a, p], b: [b, q]}); const fr = (t, ids, a) => { const id = add({type: 'frame', name: t, w: 9, h: 9}).id; frs.push([id, ids]); }; const frs = []; f(n, w, fr); kids = new Map(frs); layout(); return doc; };
const rm = (n, a, b, x = 0, y = 15) => n('remap', {p: {inMin: a, inMax: b, outMin: x, outMax: y}});
const SC = {
  nixie: ['1 · Tanque no Nixie', () => mk((n, w) => { doc.name = 'Combustível no painel'; const t = n('interval'), f = n('sensor', {dev: 'fuel'}), r = rm(n, 0, 100), x = n('port', {dev: 'nx1'}); w(t, 'then', x, 'run'); w(f, 'percent', r, 'value'); w(r, 'result', x, 'value'); })],
  manete: ['2 · Manete no burner', () => mk((n, w) => { doc.name = 'Manete'; const t = n('interval', {p: {ticks: 2}}), a = n('port', {dev: 'thr'}), b = n('port', {dev: 'b1'}); w(t, 'then', b, 'run'); w(a, 'position', b, 'strength'); })],
  agl: ['3 · Altura no burner', () => mk((n, w) => { doc.name = 'Segurar altura'; const t = n('interval', {p: {ticks: 5}}), a = n('sensor', {dev: 'radar'}), r = rm(n, 0, 30, 15, 0), b = n('port', {dev: 'b1'}); w(t, 'then', b, 'run'); w(a, 'altitude', r, 'value'); w(r, 'result', b, 'strength'); })],
  stress: ['4 · Carga na embreagem', () => { mk((n, w) => { doc.name = 'Proteger a transmissão'; const t = n('interval', {p: {ticks: 100}}), s = n('sensor', {dev: 'str'}), k = n('port', {dev: 'cl'}), l = n('port', {dev: 'lmp'}); w(t, 'then', k, 'run'); w(k, 'then', l, 'run'); w(s, 'overstressed', k, 'powered'); w(s, 'overstressed', l, 'lit'); }); const b = Math.max(...doc.nodes.map(n => n.y + size(n)[1])); add({type: 'note', x: 208, y: b + 24, w: 216, h: 48, name: 'Sem memória, a embreagem religa sozinha quando a carga cai. Por isso o intervalo longo.'}); return doc; }],
  big: ['5 · Fluxo grande, 40 nodes', () => mk((n, w, fr) => { doc.name = 'Aeronave inteira';
    const P = d => n('port', {dev: d}), S = d => n('sensor', {dev: d}), V = k => n('interval', {p: {ticks: k}}), Q = () => n('seq');
    { const t = V(10), q = Q(), a = S('fuel'), b = S('water'), r = rm(n, 0, 100), s = rm(n, 0, 100), x = P('nx1'), y = P('nx2'); w(t, 'then', q, 'run'); w(q, 's1', x, 'run'); w(q, 's2', y, 'run'); w(a, 'percent', r, 'value'); w(b, 'percent', s, 'value'); w(r, 'result', x, 'value'); w(s, 'result', y, 'value'); fr('Tanques', [t, q, a, b, r, s, x, y]); }
    { const t = V(2), q = Q(), h = P('thr'), g = S('radar'), r = rm(n, 0, 30, 15, 0), x = P('b1'), y = P('b2'), z = P('b3'); w(t, 'then', q, 'run'); w(q, 's1', x, 'run'); w(q, 's2', y, 'run'); w(q, 's3', z, 'run'); w(g, 'altitude', r, 'value'); w(r, 'result', x, 'strength'); w(h, 'position', y, 'strength'); w(h, 'position', z, 'strength'); fr('Sustentação', [t, q, h, g, r, x, y, z]); }
    { const t = V(2), q = Q(), v = P('whl'), r = rm(n, -180, 180), s = rm(n, -180, 180, 15, 0), x = P('wm1'), y = P('wm2'); w(t, 'then', q, 'run'); w(q, 's1', x, 'run'); w(q, 's2', y, 'run'); w(v, 'angle', r, 'value'); w(v, 'angle', s, 'value'); w(r, 'result', x, 'steer'); w(s, 'result', y, 'steer'); fr('Rodas', [t, q, v, r, s, x, y]); }
    { const t = V(100), q = Q(), a = S('str'), r = rm(n, 0, 100), k = P('cl'), l = P('lmp'), x = P('nx3'); w(t, 'then', q, 'run'); w(q, 's1', k, 'run'); w(q, 's2', l, 'run'); w(q, 's3', x, 'run'); w(a, 'overstressed', k, 'powered'); w(a, 'overstressed', l, 'lit'); w(a, 'stress_percent', r, 'value'); w(r, 'result', x, 'value'); fr('Transmissão', [t, q, a, r, k, l, x]); }
    { const t = V(10), q = Q(), v = S('vel'), g = S('scan'), a = S('aru'), r = rm(n, 0, 50), s = rm(n, 0, 128, 15, 0), x = P('brk'), y = P('chn'), l = n('port', {dev: 'lm2'}); w(t, 'then', q, 'run'); w(q, 's1', x, 'run'); w(q, 's2', y, 'run'); w(q, 's3', l, 'run'); w(v, 'speed', r, 'value'); w(r, 'result', y, 'speed'); w(g, 'nearest', s, 'value'); w(s, 'result', x, 'brake'); w(a, 'on_ground', l, 'lit'); fr('Aproximação', [t, q, v, g, a, r, s, x, y, l]); } })],
  states: ['Estados na tela', () => mk((n, w) => { doc.name = 'Estados'; Object.assign(W, {takeN: true, cutF: true, swap: true, noAgl: true}); const t = n('interval'), q = n('seq'), f = n('sensor', {dev: 'fuel'}), r = rm(n, 0, 100), x = n('port', {dev: 'nx1'}), g = n('sensor', {dev: 'radar'}), b = n('port', {dev: 'b1'}), a = n('sensor', {dev: 'scan'}), z = n('port', {dev: 'nx3'}); w(t, 'then', q, 'run'); w(q, 's1', x, 'run'); w(q, 's2', b, 'run'); w(q, 's3', z, 'run'); w(f, 'percent', r, 'value'); w(r, 'result', x, 'value'); w(g, 'altitude', b, 'strength'); w(a, 'nearest', z, 'value'); })],
  empty: ['Tela vazia', () => mk(() => { doc.name = 'Fluxo novo'; })]};
function load(k) {
  scen = k; W = W0(); W.tick = 159; devs(); $('st').value = ''; applied = {nodes: [], wires: []}; draft = new Set(); pmemo = null; SC[k][1](); if (k !== 'states' && k !== 'empty') for (let i = 0; i < 40; i++) world();
  applied = cp(doc); vals = {}; fired = {}; used = {}; undo = []; redo = []; hist = []; sel = new Set(); wsel = null; on = true; tab = 'flow';
  if (k !== 'nixie' && k !== 'manete') driven(doc).forEach(d => D[d].on = true); else driven(doc).forEach(d => D[d].on = true); snapDoc('Aplicado');
  if (k === 'states') { const t = N(1); t.p.ticks = 4; }
  $('sc').value = k; tick(); all(); fit(); drawSim();
}

/* ===== 7. Desenho ===== */
let U = 1, SW = 960, SH_ = 540; const cv = $('cv'), wl = $('world'), Lp = $('L'), R = $('R');
function resize() {
  const g = $('game').getBoundingClientRect(), m = $('us').value; U = m ? +m : Math.max(1, Math.floor(Math.min(g.width / 900, g.height / 500) * 4) / 4);
  SW = Math.floor(g.width / U); SH_ = Math.floor(g.height / U); const s = $('stage').style; s.width = SW + 'px'; s.height = SH_ + 'px'; s.transform = `scale(${U})`; $('dim').textContent = `tela de ${SW}×${SH_} unidades`;
  const small = SW < 640; if (small !== !!resize.small) { Lp.classList.toggle('shut', small); R.classList.toggle('shut', small); resize.small = small; folds(); } cvr = null; mini();
}
const nf = v => v.toLocaleString('pt-BR', {maximumFractionDigits: Math.abs(v) >= 1000 ? 0 : 1}).replace('-', '−');
const fmt = (r, q) => !r ? ['—', 'no', ''] : r.v === null ? ['—', 'no', r.why || 'Sem leitura'] : [r.v === true ? 'Sim' : r.v === false ? 'Não' : typeof r.v === 'number' ? (q?.t === 'bool' ? r.v ? 'Sim' : 'Não' : nf(r.v)) + (q?.u ? ' ' + q.u : '') : String(r.v), r.raw != null && typeof r.v === 'number' && Math.abs(r.raw - r.v) > .5 ? 'cl' : '', r.raw != null && typeof r.v === 'number' && Math.abs(r.raw - r.v) > .5 ? `Calculado ${nf(r.raw)}, limitado a ${nf(r.v)}` : ''];
function live(id, p, side) {
  const n = N(+id); if (!n) return ['—', 'no', '']; const q = pin(n, p, side), d = D[n.dev];
  if (!q) return ['—', 'no', 'O bloco atual não tem este pino'];
  if (d && side === 'o') return fmt(sample(d, p, n), q);
  if (side === 'i' && !winto(n.id, p)) return n.p[p] == null ? ['—', 'no', 'Sem comando. Ligue um fio ou clique para fixar um valor'] : fmt({v: n.p[p]}, q);
  if (draft.has(n.id)) return ['—', 'no', 'Rascunho: aplique para calcular']; if (!on) return ['—', 'no', 'Fluxo desligado'];
  return fmt(vals[id + '|' + p], q);
}
const fv = (n, k, v) => `<span class="ar" data-step="${k}|-1">‹</span><span class="fd" data-field="${k}">${nf(v)}</span><span class="ar" data-step="${k}|1">›</span>`;
const pn = (n, q, side, y, w) => `<div class="pn" data-pin="${n.id}|${esc(q.id)}|${side}" style="left:${side === 'i' ? -8 : w - 9}px;top:${y}px">${shape(q.t, side === 'i' ? !!winto(n.id, q.id) : !!wfrom(n.id, q.id).length)}</div>`;
function nodeHtml(n) {
  if (n.type === 'note') return `<div class="nt${sel.has(n.id) ? ' sel' : ''}" data-n="${n.id}" style="left:${n.x}px;top:${n.y}px;width:${n.w}px;height:${n.h}px">${esc(n.name)}<div class="gr" data-gr="${n.id}"></div></div>`;
  const [w, h] = size(n), R = rows(n), f = foot(n), P = pins(n), e = execPins(n), d = D[n.dev], bad = d && gone(d); let s = '';
  R.forEach((r, k) => { const y = HD + k * RH;
    if (r.more != null) return s += `<div class="more" data-act="more" data-id="${n.id}">${r.more ? `+ ${r.more} leituras` : 'mostrar menos'}</div>`;
    const q = r.i || r.o; if (r.i) s += pn(n, r.i, 'i', y, w); if (r.o) s += pn(n, r.o, 'o', y, w);
    if (r.f === 'ticks') return s += `<div class="rw">${fv(n, 'ticks', n.p.ticks)}<span class="sp"></span><span class="lb">${nf(n.p.ticks / 20)} s</span></div>`;
    if (r.f) return s += `<div class="rw"><span class="lb">${r.l}</span><span class="sp"></span><span class="fd" data-field="${r.f}Min">${nf(n.p[r.f + 'Min'])}</span><span class="mut">a</span><span class="fd" data-field="${r.f}Max">${nf(n.p[r.f + 'Max'])}</span></div>`;
    if (q.t === 'exec') return s += `<div class="rw r"><span class="lb">${q.l}</span></div>`;
    const V = `<span class="vl${r.i && n.type !== 'remap' && !winto(n.id, q.id) ? ' fd' : ''}" data-v="${n.id}|${esc(q.id)}|${r.i ? 'i' : 'o'}"${r.i && n.type !== 'remap' && !winto(n.id, q.id) ? ` data-field="${q.id}"` : ''}></span>`;
    s += `<div class="rw${q.miss ? ' gone' : ''}"><span class="lb">${esc(r.l)}</span><span class="sp"></span>${V}</div>`; });
  if (e.i) s += pn(n, P.i[0], 'i', 6, w); if (e.o) s += pn(n, P.o[0], 'o', 6, w);
  const fx = P.o.find(o => o.t === 'exec' && !wfrom(n.id, o.id).length); if (fx && !ro()) { const y = fx.id === 'then' ? 7 : pinXY(n, fx.id, 'o')[1] - n.y - 5; s += `<div class="pl" data-act="plus" data-id="${n.id}" data-k="${fx.id}" data-tip="Adicionar o próximo passo" style="left:${w + 15}px;top:${y}px">+</div>`; }
  const er = problems().some(q => q.id === n.id && q.l === 'erro');
  return `<div class="nd${sel.has(n.id) ? ' sel' : ''}${bad ? ' miss' : ''}${er ? ' er' : ''}" data-n="${n.id}" style="left:${n.x}px;top:${n.y}px;width:${w}px;height:${h}px"><div class="hd">${icon(CAT[n.type])}<div class="tt" style="--c:${h > 54 ? 2 : 1}"><div>${esc(title(n))}</div><div>${subt(n)}</div></div>${d ? `<span class="sock ${bad ? 'o' : ''}" data-sock="${d.id}"></span>` : ''}</div>${s}${f ? `<div class="ft ${f[0]}" data-id="${n.id}">${f[1]}</div>` : ''}</div>`;
}
const curve = ([x, y], [X, Y]) => { const k = X >= x ? cl((X - x) / 2, 16, 90) : cl((x - X) / 2, 40, 140); return [x, y, x + k, y, X - k, Y, X, Y]; };
const pth = q => `M${q[0]} ${q[1]}C${q.slice(2).join(' ')}`;
const ends = w => [pinXY(N(w.a[0]), w.a[1], 'o'), pinXY(N(w.b[0]), w.b[1], 'i')];
const midp = q => [0, 1].map(i => (q[i] + 3 * q[i + 2] + 3 * q[i + 4] + q[i + 6]) / 8);
function wires() {
  $('ws').innerHTML = doc.wires.map(w => { const t = wt(w), k = wk(w), q = curve(...ends(w)), bad = !pin(N(w.a[0]), w.a[1], 'o') || !pin(N(w.b[0]), w.b[1], 'i'), dr = !applied.wires.some(z => wk(z) === k); return `<g class="w1${dr ? ' draft' : ''}${bad ? ' bad' : ''}${wsel === k ? ' sel' : ''}" data-w="${esc(k)}"><path class="wh" d="${pth(q)}"/><path class="wv${t === 'exec' ? ' x' : ''}" d="${pth(q)}" stroke="var(--${t})" stroke-width="${t === 'exec' ? 3 : 1.5}"/></g>`; }).join(''); lights();
}
function lights() { for (const g of $('ws').children) { const k = g.dataset.w, f = fired[k], u = used[k] ?? f; g.classList.toggle('used', on && u != null && W.tick - u < 240); g.classList.toggle('fire', on && f != null && W.tick - f < 6); } }
function upd() {
  for (const e of document.querySelectorAll('#stage [data-v]')) { const [t, k, tip] = live(...e.dataset.v.split('|')); if (e.textContent !== t) e.textContent = t; e.classList.toggle('no', k === 'no'); e.classList.toggle('cl', k === 'cl'); e.dataset.tip = tip; }
  for (const e of document.querySelectorAll('#stage [data-dv]')) { const [d, h] = e.dataset.dv.split('|'), q = reads(D[d]).find(x => x.id === h), t = fmt(sample(D[d], h), q)[0]; if (e.textContent !== t) e.textContent = t; }
  lights();
}
function nodes() { $('frs').innerHTML = doc.nodes.filter(n => n.type === 'frame').map(n => `<div class="fr${sel.has(n.id) ? ' sel' : ''}" data-f="${n.id}" style="left:${n.x}px;top:${n.y}px;width:${n.w}px;height:${n.h}px"><div class="ti" data-n="${n.id}">${esc(title(n))}</div><div class="gr" data-gr="${n.id}"></div></div>`).join(''); $('nds').innerHTML = doc.nodes.filter(n => n.type !== 'frame').map(nodeHtml).join(''); }
function cam() { wl.style.transform = `translate(${view.x}px,${view.y}px) scale(${view.z})`; wl.classList.toggle('far', view.z < .5); const g = 16 * (Math.max(1, view.z)); cv.style.backgroundImage = 'radial-gradient(#3B3B3C 1px,transparent 1.2px)'; cv.style.backgroundSize = `${g}px ${g}px`; cv.style.backgroundPosition = `${view.x}px ${view.y}px`; tools(); mini(); }
const tools = () => { $('tools').innerHTML = `<button data-act="zo" data-tip="Afastar (roda do mouse)">−</button><button data-act="z1" data-tip="Voltar a 100%">${view.z * 100}%</button><button data-act="zi" data-tip="Aproximar">+</button><button data-act="fit" data-tip="Enquadrar tudo (1)">Enquadrar</button><button data-act="lay" data-tip="Auto-organizar (Shift+Alt+T)">Organizar</button><button data-act="keys" data-tip="Atalhos (?)">?</button>`; };
function select() { for (const e of wl.querySelectorAll('[data-n]')) { const b = sel.has(+e.dataset.n), x = e.closest('.fr') || e; x.classList.toggle('sel', b); } for (const g of $('ws').children) g.classList.toggle('sel', g.dataset.w === wsel); inspector(); }
let cvr; const cr = () => { if (!cvr) { const a = cv.getBoundingClientRect(); cvr = {x: a.left, y: a.top, w: a.width / U, h: a.height / U}; } return cvr; };
const bounds = ns => { const a = ns.map(n => [n.x, n.y, n.x + size(n)[0], n.y + size(n)[1]]); return [Math.min(...a.map(b => b[0])), Math.min(...a.map(b => b[1])), Math.max(...a.map(b => b[2])), Math.max(...a.map(b => b[3]))]; };
const ZS = [.25, .5, 1, 1.5, 2];
function fit(ns = doc.nodes) { cvr = null; const {w, h} = cr(); if (!ns.length) { view = {x: 40, y: 40, z: 1}; return cam(); } const b = bounds(ns), z = [...ZS].reverse().find(z => z <= 1 && (b[2] - b[0] + 44) * z <= w && (b[3] - b[1] + 48) * z <= h) || .25; view = {z, x: Math.round((w - (b[2] - b[0]) * z) / 2 - b[0] * z), y: Math.round((h - (b[3] - b[1]) * z) / 2 - b[1] * z)}; cam(); }
function zoom(d, px = cr().w / 2, py = cr().h / 2) { const z = ZS[cl(ZS.indexOf(view.z) + d, 0, ZS.length - 1)], k = z / view.z; view = {z, x: Math.round(px - (px - view.x) * k), y: Math.round(py - (py - view.y) * k)}; cam(); }
let mmT;
function mini() {
  const m = $('mm'), {w, h} = cr(), v = [-view.x / view.z, -view.y / view.z, (w - view.x) / view.z, (h - view.y) / view.z]; if (!doc?.nodes.length || w < 330) return m.hidden = true;
  const b = bounds(doc.nodes); m.hidden = b[0] >= v[0] && b[1] >= v[1] && b[2] <= v[2] && b[3] <= v[3]; if (m.hidden) return;
  const q = [Math.min(b[0], v[0]), Math.min(b[1], v[1]), Math.max(b[2], v[2]), Math.max(b[3], v[3])], s = Math.min(108 / (q[2] - q[0]), 66 / (q[3] - q[1])), ox = 1 + (108 - (q[2] - q[0]) * s) / 2, oy = 1 + (66 - (q[3] - q[1]) * s) / 2; mmT = {q, s, ox, oy};
  const K = 3, g = (m.width = 112 * K, m.height = 70 * K, m.getContext('2d')); g.scale(K, K); const X = x => ox + (x - q[0]) * s, Y = y => oy + (y - q[1]) * s;
  for (const n of [...doc.nodes].sort((a, b) => (b.type === 'frame') - (a.type === 'frame'))) { const [nw, nh] = size(n); if (n.type === 'frame') { g.strokeStyle = '#724731'; g.lineWidth = .7; g.strokeRect(X(n.x), Y(n.y), nw * s, nh * s); } else { g.fillStyle = sel.has(n.id) ? '#F7CB6C' : IC[CAT[n.type]][0]; g.fillRect(X(n.x), Y(n.y), Math.max(1.5, nw * s), Math.max(1.5, nh * s)); } }
  g.strokeStyle = '#F6EDD8'; g.lineWidth = 1; g.strokeRect(X(v[0]), Y(v[1]), (v[2] - v[0]) * s, (v[3] - v[1]) * s);
}
/* paleta */
const ITEMS = () => { const inUse = new Set(doc.nodes.map(n => n.dev)); const dv = Object.values(D).map(d => ({cat: d.port ? 'Portas' : 'Sensores', l: d.name, s: blk(d).n, ic: d.port ? 'port' : 'sens', d: d.id, used: inUse.has(d.id), o: {type: d.port ? 'port' : 'sensor', dev: d.id}})).sort((a, b) => (a.cat < b.cat) - (a.cat > b.cat) || a.used - b.used);
  return [{cat: 'Gatilhos', l: 'A cada X ticks', s: '', ic: 'trig', o: {type: 'interval', p: {ticks: 10}}}, ...dv, {cat: 'Valores', l: 'Remapear', s: 'escala', ic: 'math', o: {type: 'remap', p: {...RM}}}, {cat: 'Ordem', l: 'Sequência', s: 'execução', ic: 'flow', o: {type: 'seq'}}, {cat: 'Organização', l: 'Moldura', s: 'grupo', ic: 'frame', o: {type: 'frame', name: 'Moldura', w: 240, h: 140}}, {cat: 'Organização', l: 'Anotação', s: 'texto', ic: 'note', o: {type: 'note', name: 'Escreva aqui', w: 128, h: 48}}]; };
const match = (it, q) => { const t = plain(it.l + ' ' + it.s + ' ' + (it.d ? reads(D[it.d]).map(r => r.l).join(' ') : '')); return plain(q).split(/\s+/).every(w => t.includes(w)); };
let palI = [];
function palette() { let last = ''; palI = ITEMS().filter(i => match(i, $('pq').value)); $('pal').innerHTML = palI.map((i, k) => `${i.cat !== last ? `<h3>${last = i.cat}</h3>` : ''}<div class="it" data-pal="${k}" data-tip="${i.d ? `${esc(blk(D[i.d]).n)} em ${D[i.d].pos}${i.used ? '. Já está na tela' : ''}` : 'Clique ou arraste para a tela'}">${i.d ? `<span class="sock ${gone(D[i.d]) ? 'o' : ''}"></span>` : ''}${icon(i.ic)}<span class="n${i.used ? ' mut' : ''}">${esc(i.l)}</span></div>`).join('') || '<div class="mut">Nada encontrado.</div>'; }
/* painel direito */
function inspector(force) {
  if (!force && $('ins').contains(document.activeElement) && document.activeElement.tagName === 'INPUT') return;
  const P = problems(); $('rt').innerHTML = [['node', 'Node'], ['prob', `Avisos${P.length ? ' ' + P.length : ''}`], ['hist', 'Histórico']].map(([k, l]) => `<button style="flex:1;padding:0 2px" aria-selected="${rtab === k}" data-act="rtab" data-k="${k}">${l}</button>`).join('');
  let h = ''; const S = [...sel].map(i => N(i)).filter(Boolean), n = S[0];
  if (rtab === 'prob') h = P.length ? P.map(q => `<div class="it" style="align-items:flex-start" data-act="goto" data-id="${q.id}"><span class="${q.l === 'erro' ? 'ec' : 'wc'}">⚠</span><span style="flex:1">${esc(q.m)}</span></div>`).join('') : '<div class="mut">Nenhum problema.</div>';
  else if (rtab === 'hist') h = `<h3>Rodando</h3>` + hist.filter(x => x.k === 'Aplicado').map(hrow).join('') + `<h3>Rascunhos guardados</h3>` + (hist.filter(x => x.k !== 'Aplicado').map(hrow).join('') || '<div class="mut">Nenhum ainda. Uma cópia é guardada antes de descartar ou restaurar, e a cada 5 minutos de edição.</div>');
  else if (S.length > 1) h = `<h3>${S.length} selecionados</h3><div style="display:grid;gap:4px"><button data-act="frame">Pôr numa moldura</button><button data-act="dup">Duplicar</button><button data-act="lay">Organizar a seleção</button><button class="warn" data-act="del">Excluir</button></div>`;
  else if (!n) h = `<h3>${esc(doc.name)}</h3><div class="kv"><span class="k">Nodes</span>${doc.nodes.filter(isBox).length}</div><div class="kv"><span class="k">Fios</span>${doc.wires.length}</div><div class="kv"><span class="k">Portas comandadas</span>${driven(doc).size}</div><h3>Tipos de fio</h3>${Object.keys(TN).map(t => `<div class="kv">${shape(t)}<span class="k" style="color:var(--ink)">${TN[t]}</span></div>`).join('')}<h3>Para começar</h3><div class="mut">Clique num node para ver tudo o que ele tem. Clique direito na tela adiciona outro.</div>`;
  else { const d = D[n.dev], pr = P.filter(q => q.id === n.id), kv = (k, v) => `<div class="kv"><span class="k">${k}</span><span class="vl">${v}</span></div>`;
    h = `<h3>${d ? 'Nome da porta ou sensor' : n.type === 'note' ? 'Texto' : 'Nome'}</h3><input data-name="${n.id}" aria-label="Nome" maxlength="${n.type === 'note' ? 200 : 32}" value="${esc(title(n))}">${pr.map(q => `<div class="${q.l === 'erro' ? 'ec' : 'wc'}" style="margin-top:3px">⚠ ${esc(q.m)}</div>`).join('')}`;
    if (d) h += `<h3>Dispositivo</h3>${kv('Bloco', esc(blk(d).n))}${kv('Posição', d.pos)}${cmds(d).length ? kv('Quem comanda', d.id === 'nx1' && W.takeN ? '<span class="wc">Tela da porta</span>' : on && driven(applied).has(d.id) ? 'Este fluxo' : 'Ninguém') : ''}<button data-act="repoint" data-id="${n.id}" style="width:100%;margin-top:2px">Apontar para outro…</button>`;
    if (n.type === 'interval') h += `<h3>Disparo</h3><div class="kv"><span class="k">Intervalo</span><span data-n="${n.id}">${fv(n, 'ticks', n.p.ticks)}</span></div>${kv('Em segundos', nf(n.p.ticks / 20) + ' s')}`;
    if (n.type === 'remap') h += `<h3>Faixas</h3>${[['in', 'De'], ['out', 'Para']].map(([k, l]) => `<div class="kv" data-n="${n.id}"><span class="k">${l}</span><span class="fd" data-field="${k}Min">${nf(n.p[k + 'Min'])}</span>a<span class="fd" data-field="${k}Max">${nf(n.p[k + 'Max'])}</span></div>`).join('')}<div class="kv"><span class="k">Limitar à faixa</span><button class="flat" data-act="clamp" data-id="${n.id}">${n.p.clamp ? 'Sim' : 'Não'}</button></div><h3>Agora</h3>${kv('Valor', `<span class="vl" data-v="${n.id}|value|i"></span>`)}${kv('Resultado', `<span class="vl" data-v="${n.id}|result|o"></span>`)}`;
    if (d) { const cm = pins(n).i.filter(q => q.t !== 'exec'); if (cm.length) h += `<h3>${n.type === 'port' ? 'Comandos' : 'Entrada'}</h3>` + cm.map(q => `<div class="kv" data-n="${n.id}">${shape(q.t, !!winto(n.id, q.id))}<span class="k">${q.l}</span><span class="vl${winto(n.id, q.id) ? '' : ' fd'}" data-v="${n.id}|${q.id}|i"${winto(n.id, q.id) ? '' : ` data-field="${q.id}"`}></span></div>`).join('');
      h += `<h3>Leituras</h3>` + reads(d).map(q => `<div class="kv">${shape(q.t, !!wfrom(n.id, q.id).length)}<span class="k" data-tip="${esc(q.l)}${q.max > q.min ? `, de ${nf(q.min)} a ${nf(q.max)}` : ''}">${q.l}</span><span class="vl" data-v="${n.id}|${q.id}|o"></span></div>`).join(''); } }
  $('ins').innerHTML = h;
}
const hrow = x => `<div class="kv"><span class="k" style="color:var(--ink)">${x.h}<span class="mut"> · ${x.n} nodes</span></span><button data-act="restore" data-k="${hist.indexOf(x)}">Restaurar</button></div>`;
function ports() { $('ports').innerHTML = Object.values(D).filter(d => d.port).map(d => `<div class="pc"><div class="kv"><span class="sock ${gone(d) ? 'o' : ''}"></span><span style="flex:1">${esc(d.name)}</span><span class="mut">${blk(d).n}</span></div>${reads(d).slice(0, 3).map(q => `<div class="kv"><span class="k">${q.l}</span><span class="vl" data-dv="${d.id}|${q.id}"></span></div>`).join('')}${cmds(d).length ? `<div class="kv"><span class="k">Saída</span><span class="${d.on ? '' : 'mut'}">${d.on ? on && driven(applied).has(d.id) ? 'fluxo “' + esc(applied.name) + '”' : 'ligada' : 'desligada'}</span></div>` : ''}</div>`).join(''); }
function all() {
  pmemo = null; diff(); pmemo = null; nodes(); wires(); palette(); inspector(true); hovW = null; $('mid2')?.remove();
  $('fname').textContent = doc.name; for (const b of document.querySelectorAll('#top [data-act=tab]')) b.setAttribute('aria-selected', b.dataset.k === tab);
  const flow = tab === 'flow'; Lp.style.display = R.style.display = cv.style.display = flow ? '' : 'none'; $('ports').hidden = flow; if (!flow) ports();
  $('state').innerHTML = nchg ? `<span class="wc">${nchg} ${nchg > 1 ? 'alterações' : 'alteração'}</span>` : `<span class="mut">Em dia</span>`; $('sock').className = 'sock' + (problems().length ? ' w' : ''); $('onoff').textContent = on ? 'Ligado' : 'Desligado'; $('onoff').dataset.tip = on ? 'Desligar: as portas vão ao valor seguro' : 'Ligar: o fluxo retoma';
  $('ba').disabled = !nchg || ro(); $('bd').disabled = !nchg || ro(); $('bd').textContent = 'Descartar'; $('bd').className = ''; $('bu').disabled = !undo.length || ro(); $('br').disabled = !redo.length || ro();
  $('strip').textContent = ro() ? 'Alex está editando este fluxo. Você está assistindo ao vivo.' : $('st').value === 'net' ? 'Rede incompleta: parte do cabo está numa área não carregada. 3 dispositivos aguardando.' : '';
  $('empty').hidden = !!doc.nodes.length; cvr = null; cam(); upd();
}

/* ===== 8. Buscador, menus, avisos ===== */
let pk = null, tt;
const inStage = (el, x, y) => { $('stage').append(el); el.style.left = cl(x, 2, Math.max(2, SW - el.offsetWidth - 4)) + 'px'; el.style.top = cl(y, 2, Math.max(2, SH_ - el.offsetHeight - 4)) + 'px'; };
const closePop = () => { document.querySelectorAll('.pop').forEach(e => e.remove()); pk = null; ghost(); };
function pick(x, y, opt) {    // opt: {from:[n,pin], side} | {wire} | {repoint}
  if (ro()) return toast('Só leitura: Alex está editando'); closePop(); pk = {...opt, at: opt.at, i: 0, L: []}; const el = document.createElement('div'); el.className = 'pop'; el.id = 'pick'; el.innerHTML = `<input id="pkq" placeholder="${opt.repoint ? 'buscar dispositivo…' : 'buscar node, porta, leitura…'}" aria-label="Buscar" autocomplete="off"><div class="ls"></div>`; inStage(el, x, y); pkl(); inStage(el, x, y); $('pkq').focus({preventScroll: true});
}
const probe = o => { const n = {id: -1, x: 0, y: 0, p: {}, view: 'open', ...o}; return pins(n); };
function pkl() {
  const q = $('pkq').value; let L = ITEMS();
  if (pk.repoint) { const d = D[N(pk.repoint).dev]; L = L.filter(i => i.d && i.d !== d.id && !!D[i.d].port === !!d.port && (d.port || D[i.d].b === d.b)); }
  else if (pk.from) { const t = pin(N(pk.from[0]), pk.from[1], pk.side).t; L = L.filter(i => i.o.type !== 'note' && i.o.type !== 'frame'); L.forEach(i => { const P = probe(i.o); i.m = pk.side === 'o' ? P.i.find(z => comp(t, z.t)) : P.o.find(z => comp(z.t, t) && (z.t === 'exec' || !q || plain(z.l).includes(plain(q)))) || (P.o.find(z => comp(z.t, t))); }); L = L.filter(i => i.m); }
  else if (pk.wire) { const w = pk.wire, t = wt(w), u = pin(N(w.b[0]), w.b[1], 'i')?.t || t; L = L.filter(i => { const P = probe(i.o); return i.o.type !== 'sensor' && P.i.some(z => comp(t, z.t)) && P.o.some(z => comp(z.t, u)) && (t === 'exec' || i.o.type !== 'port'); }); }
  L = L.filter(i => match(i, q)); if (q) L.sort((a, b) => plain(b.l).startsWith(plain(q)) - plain(a.l).startsWith(plain(q))); pk.L = L; pk.i = cl(pk.i, 0, Math.max(0, L.length - 1)); let last = '';
  document.querySelector('#pick .ls').innerHTML = L.map((i, k) => `${!q && i.cat !== last ? `<h3>${last = i.cat}</h3>` : ''}<div class="it${k === pk.i ? ' on' : ''}" data-pk="${k}">${icon(i.ic)}<span class="n">${esc(i.l)}</span><span class="s">${i.m && i.m.t !== 'exec' ? '→ ' + i.m.l : i.s}</span></div>`).join('') || `<div class="mut">Nada encaixa aqui${q ? ' com esse nome' : ''}.</div>`; document.querySelector('#pick .on')?.scrollIntoView({block: 'nearest'});
}
function choose(k) {
  const it = pk.L[k], P = pk; if (!it) return; closePop(); cv.focus({preventScroll: true});
  edit(() => {
    if (P.repoint) { const n = N(P.repoint); n.dev = it.d; delete n.name; return toast(`Agora aponta para ${it.l}. Os fios com pino igual continuam ligados.`); }
    if (P.wire) return insertOn(P.wire, it.o);
    const n = add(it.o); let [x, y] = P.at; if (P.from) { const s = N(P.from[0]); if (P.side === 'i') x -= size(n)[0]; y -= it.m.t === 'exec' ? 13 : pinXY(n, it.m.id, P.side === 'o' ? 'i' : 'o')[1] - n.y; } n.x = snap(x); n.y = snap(y); if (n.type === 'frame') doc.nodes.unshift(doc.nodes.pop());
    if (P.from) P.side === 'o' ? connect(P.from, [n.id, it.m.id]) : connect([n.id, it.m.id], P.from); sel = new Set([n.id]);
  }); rtab = 'node'; select(); upd();
}
function menu(x, y, L) { closePop(); const el = document.createElement('div'); el.className = 'pop menu'; el.innerHTML = L.map(([l, k, , off], i) => `<div class="it${off ? ' off' : ''}" data-m="${i}"${off ? ` data-tip="${off}"` : ''}><span class="n">${l}</span><b>${k || ''}</b></div>`).join(''); inStage(el, x, y); el.onclick = e => { const m = e.target.closest('[data-m]'); if (!m) return; const [, , f, off] = L[m.dataset.m]; if (!off) { closePop(); f(); } }; }
let tact; function toast(m, a, f) { const t = $('toast'); t.innerHTML = `<span>${esc(m)}</span>${a ? `<button data-act="tact">${a}</button>` : ''}`; t.hidden = false; tact = f; clearTimeout(tt); tt = setTimeout(() => t.hidden = true, a ? 9000 : 4200); }
const modal = h => { $('ov').innerHTML = `<div role="dialog">${h}</div>`; $('ov').hidden = false; $('ov').querySelector('.pri,button')?.focus(); };
const KEYS = [['Mover a tela', 'botão do meio, ou espaço e arrastar'], ['Zoom', 'roda do mouse'], ['Somar à seleção', 'Shift + clique'], ['Selecionar área', 'arrastar no vazio'], ['Adicionar node', 'clique direito ou Tab'], ['Desfazer / refazer', 'Ctrl+Z / Ctrl+Y'], ['Copiar / recortar / colar', 'Ctrl+C / X / V'], ['Duplicar', 'Ctrl+D'], ['Excluir', 'Delete'], ['Moldura', 'Ctrl+G'], ['Organizar', 'Shift+Alt+T'], ['Enquadrar tudo / seleção', '1 / 2'], ['Compactar node', 'C'], ['Painéis', '[ e ]'], ['Mover seleção', 'setas']];

/* ===== 9. Edição de campos ===== */
const lim = {ticks: [1, 1200]};
function setF(n, k, v) { const q = pin(n, k, 'i'); if (lim[k]) v = cl(Math.round(v), ...lim[k]); else if (q && q.t === 'num' && q.max > q.min) v = cl(Math.round(v), q.min, q.max); n.p[k] = v; }
function field(el) {
  if (ro()) return toast('Só leitura: Alex está editando'); const n = N(+el.closest('[data-n]').dataset.n), k = el.dataset.field, q = pin(n, k, 'i');
  if (q?.t === 'bool') { const f = v => () => edit(() => v == null ? delete n.p[k] : n.p[k] = v), r = el.getBoundingClientRect(), g = $('stage').getBoundingClientRect(); return menu((r.left - g.left) / U, (r.bottom - g.top) / U, [['Sim', '', f(true)], ['Não', '', f(false)], ['Sem comando', '', f(null)]]); }
  const r = el.getBoundingClientRect(), g = $('stage').getBoundingClientRect(), i = document.createElement('input'); i.className = 'pop'; i.inputMode = 'decimal'; i.value = n.p[k] ?? ''; i.setAttribute('aria-label', q?.l || k); i.style.cssText = `width:${Math.max(44, r.width / U + 8)}px;text-align:center`; inStage(i, (r.left - g.left) / U - 3, (r.top - g.top) / U - 1); i.focus({preventScroll: true}); i.select(); let done;
  const end = ok => { if (done) return; done = 1; const s = i.value.trim().replace(',', '.'); i.remove(); if (ok) edit(() => { if (!s && q) delete n.p[k]; else if (s && isFinite(s)) setF(n, k, +s); else if (s) toast('Escreva um número'); }); cv.focus({preventScroll: true}); };
  i.onblur = () => end(true); i.onkeydown = e => { e.stopPropagation(); if (e.key === 'Enter') end(true); if (e.key === 'Escape') end(false); };
}
const step = (el, m = 1) => { const [k, s] = el.dataset.step.split('|'), n = N(+el.closest('[data-n]').dataset.n); edit(() => setF(n, k, (n.p[k] || 0) + s * m)); };

/* ===== 10. Mouse e teclado ===== */
let drag = null, space = false, hovW = null, clip = null, mouse = [80, 80];
const pt = e => { const r = cr(); return [(e.clientX - r.x) / U, (e.clientY - r.y) / U]; }, w2 = ([x, y]) => [(x - view.x) / view.z, (y - view.y) / view.z];
const sp = e => { const g = $('stage').getBoundingClientRect(); return [(e.clientX - g.left) / U, (e.clientY - g.top) / U]; };
function ghost(a, b, t) { $('gh').innerHTML = a ? `<path class="wv" d="${pth(curve(a, b))}" stroke="var(--${t})" stroke-width="${t === 'exec' ? 3 : 1.5}" stroke-dasharray="4 2"/>` : ''; if (!a) for (const p of wl.querySelectorAll('.pn')) p.classList.remove('no', 'ok', 'mag'); $('ws').parentNode.classList.toggle('dim', !!a); }
function startWire(e, el) {
  let [n, p, side] = el.dataset.pin.split('|'); n = +n; const w = side === 'i' && winto(n, p); let gonew = null;
  if (w) { gonew = w; [n, p] = w.a; side = 'o'; }
  const q = pin(N(n), p, side); if (!q) return; drag = {k: 'wire', from: [n, p], side, t: q.t, gonew, m: [e.clientX, e.clientY]};
  for (const o of wl.querySelectorAll('.pn')) { const [N2, P2, S2] = o.dataset.pin.split('|'), ok = S2 !== side && (gonew && +N2 === gonew.b[0] && P2 === gonew.b[1] || !(side === 'o' ? refuse([n, p], [+N2, P2]) : refuse([+N2, P2], [n, p]))); o.classList.add(ok ? 'ok' : 'no'); }
  if (!w) el.classList.remove('no');
}
cv.addEventListener('pointerdown', e => {
  if (e.target.closest('#mm,#toast,#tools,#empty')) return; closePop(); if (document.activeElement !== cv) document.activeElement?.blur?.(); cv.focus({preventScroll: true}); if (e.button === 2) return; hideTip();
  const T = e.target, P = pt(e), touch = e.pointerType === 'touch';
  if (e.button === 1 || space) { e.preventDefault(); drag = {k: 'pan', P, v: {...view}}; cv.classList.add('pan'); return cv.setPointerCapture(e.pointerId); }
  if (T.closest('[data-act],[data-step],[data-field],.mid')) return;
  const pe = T.closest('[data-pin]'), ne = T.closest('[data-n]'), we = T.closest('[data-w]'), gr = T.closest('[data-gr]'); cv.setPointerCapture(e.pointerId);
  if (pe && !ro()) return startWire(e, pe);
  if (gr && !ro()) { const n = N(+gr.dataset.gr); drag = {k: 'size', n, P, w: n.w, h: n.h, b: J(doc)}; return; }
  if (ne) { const id = +ne.dataset.n; wsel = null; if (e.shiftKey) sel.has(id) ? sel.delete(id) : sel.add(id); else if (!sel.has(id)) sel = new Set([id]); rtab = 'node'; select(); upd(); if (ro()) return; const mv = new Set(sel); for (const i of sel) if (N(i).type === 'frame') fkids(N(i)).forEach(k => mv.add(k.id)); drag = {k: 'move', P, b: J(doc), S: [...mv].map(i => ({n: N(i), x: N(i).x, y: N(i).y}))}; return; }
  if (we) { wsel = we.dataset.w; sel.clear(); return select(); }
  wsel = null; if (touch) drag = {k: 'pan', P, v: {...view}}; else drag = {k: 'lasso', P, s: e.shiftKey ? new Set(sel) : new Set()}; if (!e.shiftKey) sel.clear(); select(); upd();
});
cv.addEventListener('pointermove', e => {
  const P = pt(e); mouse = P; const g = drag;
  if (!g) { const w = e.target.closest?.('[data-w]'); if (w && w.dataset.w !== hovW && !ro()) hoverWire(w); return; }
  const dx = (P[0] - g.P?.[0]) / view.z, dy = (P[1] - g.P?.[1]) / view.z;
  if (g.k === 'pan') { view.x = Math.round(g.v.x + P[0] - g.P[0]); view.y = Math.round(g.v.y + P[1] - g.P[1]); cam(); }
  else if (g.k === 'move') { if (!g.on && Math.hypot(P[0] - g.P[0], P[1] - g.P[1]) < 3) return; g.on = 1; for (const s of g.S) { s.n.x = snap(s.x + dx); s.n.y = snap(s.y + dy); } place(); }
  else if (g.k === 'size') { g.n.w = Math.max(64, snap(g.w + dx)); g.n.h = Math.max(32, snap(g.h + dy)); place(); }
  else if (g.k === 'lasso') { const [x, y, X, Y] = [Math.min(P[0], g.P[0]), Math.min(P[1], g.P[1]), Math.max(P[0], g.P[0]), Math.max(P[1], g.P[1])], a = w2([x, y]), b = w2([X, Y]); $('laz').style.cssText = `display:block;left:${x}px;top:${y}px;width:${X - x}px;height:${Y - y}px`; sel = new Set(g.s); for (const n of doc.nodes) { const [w, h] = size(n); if (n.type === 'frame' ? n.x > a[0] && n.y > a[1] && n.x + w < b[0] && n.y + h < b[1] : n.x < b[0] && n.y < b[1] && n.x + w > a[0] && n.y + h > a[1]) sel.add(n.id); } for (const q of wl.querySelectorAll('[data-n]')) (q.closest('.fr') || q).classList.toggle('sel', sel.has(+q.dataset.n)); }
  else if (g.k === 'wire') { if (!g.on && Math.hypot(e.clientX - g.m[0], e.clientY - g.m[1]) < 4) return; g.on = 1; const at = w2(P); let best = null, bd = 16 / Math.min(1, view.z); g.to = null;
    for (const o of wl.querySelectorAll('.pn.ok')) { const [n, p, s] = o.dataset.pin.split('|'), q = pinXY(N(+n), p, s), d = Math.hypot(q[0] - at[0], q[1] - at[1]); if (d < bd) { bd = d; best = [o, [+n, p], q]; } }
    wl.querySelectorAll('.mag').forEach(o => o.classList.remove('mag')); if (best) { best[0].classList.add('mag'); g.to = best[1]; } const s = pinXY(N(g.from[0]), g.from[1], g.side), z = best ? best[2] : at; g.side === 'o' ? ghost(s, z, g.t) : ghost(z, s, g.t);
    const u = document.elementFromPoint(e.clientX, e.clientY)?.closest?.('.pn.no'); if (u && !best) { const [n, p, sd] = u.dataset.pin.split('|'); tip(sd === g.side ? (sd === 'o' ? 'Saída não liga em saída' : 'Entrada não liga em entrada') : g.side === 'o' ? refuse(g.from, [+n, p]) : refuse([+n, p], g.from), e); } else hideTip(); }
});
function place() { for (const e of wl.querySelectorAll('[data-n],[data-f]')) { const n = N(+(e.dataset.f || e.dataset.n)); if (e.classList.contains('ti')) continue; e.style.left = n.x + 'px'; e.style.top = n.y + 'px'; if (!isBox(n)) { e.style.width = n.w + 'px'; e.style.height = n.h + 'px'; } } wires(); mini(); }
const drop = e => {
  const g = drag; drag = null; cv.classList.remove('pan'); $('laz').style.display = 'none'; if (!g) return; hideTip();
  if ((g.k === 'move' || g.k === 'size') && J(doc) !== g.b) { undo.push(g.b); redo = []; all(); }
  if (g.k === 'lasso') { select(); upd(); }
  if (g.k === 'wire') {
    if (!g.on) return ghost(); const cut = () => { if (g.gonew) doc.wires = doc.wires.filter(w => wk(w) !== wk(g.gonew)); }, link = to => edit(() => { if (g.gonew && to[0] === g.gonew.b[0] && to[1] === g.gonew.b[1]) return; cut(); g.side === 'o' ? connect(g.from, to) : connect(to, g.from); });
    if (g.to) { ghost(); return link(g.to); } const el = document.elementFromPoint(e.clientX, e.clientY), body = el?.closest?.('.nd');
    if (body) { ghost(); const n = N(+body.dataset.n), side = g.side === 'o' ? 'i' : 'o', all_ = pins(n)[side], ok = q => !(g.side === 'o' ? refuse(g.from, [n.id, q.id]) : refuse([n.id, q.id], g.from)); if (n.id === g.from[0]) return; const q = all_.find(q => ok(q) && (side === 'o' || !winto(n.id, q.id))) || all_.find(ok); return q ? link([n.id, q.id]) : toast(all_.length ? (g.side === 'o' ? refuse(g.from, [n.id, (all_.find(z => z.t !== 'exec') || all_[0]).id]) : refuse([n.id, (all_.find(z => z.t !== 'exec') || all_[0]).id], g.from)) : 'Este node não tem entradas'); }
    if (g.gonew) { ghost(); return edit(cut); } const P = pt(e); if (P[0] < 0 || P[1] < 0) return ghost(); const keepG = $('gh').innerHTML; pick(...sp(e), {from: g.from, side: g.side, at: w2(P)}); $('gh').innerHTML = keepG;
  }
};
cv.addEventListener('pointerup', drop); cv.addEventListener('pointercancel', () => { drag = null; ghost(); all(); });
function hoverWire(g) { $('mid2')?.remove(); hovW = g.dataset.w; const w = doc.wires.find(z => wk(z) === hovW); if (!w || view.z < .5) return; document.querySelectorAll('.hov').forEach(x => x.classList.remove('hov')); g.classList.add('hov'); const [x, y] = midp(curve(...ends(w))), d = document.createElement('div'); d.className = 'mid'; d.id = 'mid2'; d.style.left = x + 'px'; d.style.top = y + 'px'; d.innerHTML = `<i data-act="wadd" data-tip="Inserir um node no fio">+</i><i data-act="wdel" data-tip="Remover o fio">×</i>`; $('nds').append(d);
  const chk = () => setTimeout(() => { if (!d.isConnected) return; if (d.matches(':hover') || g.matches(':hover')) return chk(); d.remove(); g.classList.remove('hov'); if (hovW === g.dataset.w) hovW = null; }, 350); chk(); }
cv.addEventListener('wheel', e => { e.preventDefault(); if (e.target.closest('.pop')) return; const f = e.target.closest('.sel [data-field=ticks]'); if (f) return step({dataset: {step: `ticks|${e.deltaY < 0 ? 1 : -1}`}, closest: s => f.closest(s)}); const n = Date.now(); if (n - (zoom.t || 0) < 90) return; zoom.t = n; zoom(e.deltaY < 0 ? 1 : -1, ...pt(e)); }, {passive: false});
$('stage').addEventListener('contextmenu', e => { e.preventDefault(); if (!e.target.closest('#cv') || e.target.closest('#mm,#tools')) return; const n = e.target.closest('[data-n]'), at = w2(pt(e)); if (!n) return pick(...sp(e), {at}); const id = +n.dataset.n; if (!sel.has(id)) { sel = new Set([id]); select(); upd(); } const N1 = N(id), r = ro() && 'Outra pessoa está editando';
  menu(...sp(e), [...(isBox(N1) && N1.type !== 'seq' && N1.type !== 'interval' ? [[N1.view === 'compact' ? 'Abrir' : 'Compactar', 'C', () => act.compact()]] : []), ...(N1.dev ? [['Apontar para…', '', () => pick(...sp(e), {repoint: id}), r]] : []), ['Renomear', '', () => { rtab = 'node'; R.classList.remove('shut'); inspector(); $('ins').querySelector('input')?.select(); }, r], ['Pôr numa moldura', 'Ctrl+G', () => act.frame(), r], ['Copiar', 'Ctrl+C', copy], ['Duplicar', 'Ctrl+D', () => act.dup(), r], ['Excluir', 'Del', () => act.del(), r]]); });
$('mm').addEventListener('pointerdown', e => { $('mm').setPointerCapture(e.pointerId); mmgo(e); }); $('mm').addEventListener('pointermove', e => { if (e.buttons) mmgo(e); });
const mmgo = e => { const r = $('mm').getBoundingClientRect(), T = mmT, x = ((e.clientX - r.left) / U - 1 - T.ox) / T.s + T.q[0], y = ((e.clientY - r.top) / U - 1 - T.oy) / T.s + T.q[1], {w, h} = cr(); view.x = Math.round(w / 2 - x * view.z); view.y = Math.round(h / 2 - y * view.z); cam(); };
const copy = () => { const S = doc.nodes.filter(n => sel.has(n.id)); if (S.length) { clip = cp({n: S, w: doc.wires.filter(w => sel.has(w.a[0]) && sel.has(w.b[0]))}); toast(`${S.length} copiado${S.length > 1 ? 's' : ''}`); } };
function paste(c0, at) { if (!c0) return; edit(() => { const m = {}, x = Math.min(...c0.n.map(n => n.x)), y = Math.min(...c0.n.map(n => n.y)); sel = new Set(); for (const o of c0.n) { const {id, ...r} = o, n = add(r); n.x = snap(o.x - x + at[0]); n.y = snap(o.y - y + at[1]); m[id] = n.id; sel.add(n.id); } for (const w of c0.w) doc.wires.push({a: [m[w.a[0]], w.a[1]], b: [m[w.b[0]], w.b[1]]}); }); }
const smooth = f => { const nd = new Map([...wl.querySelectorAll('.nd,.fr,.nt')].map(e => [e.dataset.n || 'f' + e.dataset.f, [e.style.left, e.style.top]])); f(); const E = [...wl.querySelectorAll('.nd,.fr,.nt')], to = E.map(e => [e.style.left, e.style.top]); E.forEach(e => { const o = nd.get(e.dataset.n || 'f' + e.dataset.f); if (o) [e.style.left, e.style.top] = o; }); wl.offsetWidth; wl.classList.add('an'); E.forEach((e, i) => [e.style.left, e.style.top] = to[i]); $('ws').style.opacity = 0; setTimeout(() => { wl.classList.remove('an'); $('ws').style.opacity = ''; }, 220); };
const act = {
  tab: b => { tab = b.dataset.k; all(); }, rtab: b => { rtab = b.dataset.k; inspector(true); upd(); }, foldL: () => { Lp.classList.toggle('shut'); folds(); }, foldR: () => { R.classList.toggle('shut'); folds(); },
  undo: () => time(undo, redo), redo: () => time(redo, undo), zi: () => zoom(1), zo: () => zoom(-1), z1: () => zoom(ZS.indexOf(1) - ZS.indexOf(view.z)), fit: () => fit(), keys: () => modal(`<h3>Atalhos</h3>${KEYS.map(([a, b]) => `<div class="kv"><span class="k" style="color:var(--ink)">${a}</span><span class="mut">${b}</span></div>`).join('')}<div class="bt"><button data-act="mclose">Fechar</button></div>`),
  mclose: () => { $('ov').hidden = true; cv.focus({preventScroll: true}); }, apply: () => apply(), doapply: () => { act.mclose(); apply(true); }, tact: () => { $('toast').hidden = true; tact?.(); },
  discard: b => { if (b.className !== 'warn') { b.className = 'warn'; b.textContent = 'Confirmar'; return; } snapDoc('Rascunho'); const pos = new Map(doc.nodes.map(n => [n.id, n])); edit(() => { doc = {...cp(applied), next: doc.next}; }); sel.clear(); all(); toast('Rascunho descartado. A cópia está no Histórico.'); },
  onoff: () => { if (ro()) return toast('Só leitura: Alex está editando'); on = !on; if (!on) { safe(); vals = {}; } all(); }, restore: b => { const h = hist[b.dataset.k]; if (nchg) snapDoc('Rascunho'); edit(() => { doc = {...cp(h.d), next: Math.max(doc.next, h.d.next || 1)}; }); toast('Voltou como rascunho. Aplique para rodar.'); },
  goto: b => { const n = N(+b.dataset.id); sel = new Set([n.id]); const {w, h} = cr(), z = Math.max(view.z, 1); view = {z, x: Math.round(w / 2 - (n.x + size(n)[0] / 2) * z), y: Math.round(h / 2 - (n.y + size(n)[1] / 2) * z)}; cam(); select(); upd(); },
  more: b => { const n = N(+b.dataset.id); n.view = n.view === 'all' ? 'open' : 'all'; all(); }, compact: () => { for (const i of sel) { const n = N(i); if (isBox(n)) n.view = n.view === 'compact' ? 'open' : 'compact'; } all(); },
  plus: (b, e) => { const n = N(+b.dataset.id), k = b.dataset.k, q = pinXY(n, k, 'o'); pick(...sp(e), {from: [n.id, k], side: 'o', at: [q[0] + 56, q[1]]}); }, repoint: (b, e) => pick(...sp(e), {repoint: +(b.dataset.id || b.closest('[data-n]').dataset.n)}),
  wadd: (b, e) => { const w = doc.wires.find(z => wk(z) === hovW); w && pick(...sp(e), {wire: w}); }, wdel: () => edit(() => { doc.wires = doc.wires.filter(z => wk(z) !== hovW); }),
  lay: () => smooth(() => { edit(() => layout(sel.size > 1 ? sel : null)); if (sel.size < 2) fit(); }), dup: () => { const S = doc.nodes.filter(n => sel.has(n.id)); if (S.length) paste(cp({n: S, w: doc.wires.filter(w => sel.has(w.a[0]) && sel.has(w.b[0]))}), [Math.min(...S.map(n => n.x)) + 24, Math.min(...S.map(n => n.y)) + 24]); },
  del: () => { const k = wsel; edit(() => { if (k) doc.wires = doc.wires.filter(w => wk(w) !== k); remove([...sel]); }); sel.clear(); wsel = null; select(); mini(); }, clamp: b => edit(() => { const n = N(+b.dataset.id); n.p.clamp = !n.p.clamp; }),
  frame: () => { const S = doc.nodes.filter(n => sel.has(n.id)); if (S.length) edit(() => { const f = add({type: 'frame', name: 'Moldura', ...around(S)}); doc.nodes.unshift(doc.nodes.pop()); sel = new Set([f.id]); }); },
  fname: () => { if (ro()) return; modal(`<h3>Nome do fluxo</h3><input id="fni" maxlength="32" value="${esc(doc.name)}"><div class="bt"><button data-act="mclose">Voltar</button><button class="pri" data-act="fnok">Concluir</button></div>`); $('fni').select(); }, fnok: () => { const v = $('fni').value.trim(); act.mclose(); if (v) edit(() => { doc.name = v; }); },
  ex: b => { const k = b.dataset.k; edit(() => { const nm = doc.name; doc = cp(SC[k][1]()); }); fit(); toast('Exemplo inserido como rascunho. Aplique para rodar.'); }};
const folds = () => { Lp.querySelector('i').textContent = Lp.classList.contains('shut') ? '›' : '‹'; R.querySelector('i').textContent = R.classList.contains('shut') ? '‹' : '›'; cvr = null; mini(); };
$('stage').addEventListener('click', e => { const s = e.target.closest('[data-step]'), f = e.target.closest('[data-field]'), a = e.target.closest('[data-act]'), k = e.target.closest('[data-pk]'); if (k) return choose(+k.dataset.pk); if (s) return step(s, e.shiftKey ? 10 : 1); if (f) return field(f); if (a) { if (a.dataset.act !== 'discard' && $('bd').className === 'warn') all(); act[a.dataset.act](a, e); } if (!e.target.closest('#cv,.pop,[data-act]')) closePop(); });
$('pal').addEventListener('pointerdown', e => { const p = e.target.closest('[data-pal]'); if (!p || e.button) return; const it = palI[p.dataset.pal], s = [e.clientX, e.clientY]; let g;
  const mv = q => { if (!g && Math.hypot(q.clientX - s[0], q.clientY - s[1]) > 5) { g = document.createElement('div'); g.className = 'pop'; g.style.cssText = 'padding:3px 6px;pointer-events:none'; g.innerHTML = esc(it.l); } if (g) inStage(g, ...sp(q).map(v => v + 4)); }, put = (x, y) => { edit(() => { const n = add(it.o); n.x = snap(x); n.y = snap(y); if (n.type === 'frame') doc.nodes.unshift(doc.nodes.pop()); sel = new Set([n.id]); }); };
  const up = q => { removeEventListener('pointermove', mv); removeEventListener('pointerup', up); g?.remove(); const P = pt(q), {w, h} = cr(); if (g) { if (P[0] > 0 && P[1] > 0 && P[0] < w && P[1] < h) put(...w2(P)); } else if (q.target.closest?.('[data-pal]')) { let [x, y] = w2([w / 2 - 60, h / 2 - 40]); while (doc.nodes.some(n => isBox(n) && x < n.x + size(n)[0] + 8 && x + 150 > n.x && y < n.y + size(n)[1] + 8 && y + 70 > n.y)) y += 24; put(x, y); } };
  addEventListener('pointermove', mv); addEventListener('pointerup', up); });
$('pq').oninput = () => { palette(); };
$('stage').addEventListener('input', e => { if (e.target.id === 'pkq') { pk.i = 0; pkl(); } });
$('stage').addEventListener('change', e => { const i = e.target.dataset.name; if (i) { const v = e.target.value.trim(), n = N(+i); if (!v) return; if (n.dev) { if (Object.values(D).some(d => d.id !== n.dev && plain(d.name) === plain(v))) return toast('Já existe um dispositivo com esse nome'); D[n.dev].name = v; all(); } else edit(() => { n.name = v; }); } });
$('stage').addEventListener('keydown', e => {
  if (e.target.id === 'pkq') { e.stopPropagation(); if (e.key === 'Escape') { closePop(); cv.focus(); } else if (e.key === 'Enter') choose(pk.i); else if (e.key === 'ArrowDown' || e.key === 'ArrowUp' || e.key === 'Tab') { pk.i = (pk.i + (e.key === 'ArrowUp' || e.shiftKey ? -1 : 1) + pk.L.length) % (pk.L.length || 1); pkl(); } else return; return e.preventDefault(); }
  if (e.target.id === 'fni' && e.key === 'Enter') return act.fnok(); if (e.key === 'Escape') { if (!$('ov').hidden) return act.mclose(); closePop(); sel.clear(); wsel = null; return select(), upd(); }
  if (e.target.tagName === 'INPUT') { if (e.key === 'Enter') e.target.blur(); return; } if (!$('ov').hidden || tab !== 'flow') return;
  const k = e.key.toLowerCase(), m = e.ctrlKey || e.metaKey, go = f => { e.preventDefault(); f(); };
  if (e.key === ' ' && e.target === cv) return go(() => { space = true; });
  if (m) { if (k === 'z') return go(e.shiftKey ? act.redo : act.undo); if (k === 'y') return go(act.redo); if (k === 'c') return go(copy); if (k === 'x') return go(() => { copy(); act.del(); }); if (k === 'v') return go(() => paste(clip, w2(mouse))); if (k === 'd') return go(act.dup); if (k === 'g') return go(act.frame); if (k === 'a') return go(() => { sel = new Set(doc.nodes.map(n => n.id)); select(); upd(); }); return; }
  if (e.shiftKey && e.altKey && e.code === 'KeyT') return go(act.lay); if (e.target !== cv && e.key === 'Tab') return;
  if (e.key === 'Tab' && !e.shiftKey) return go(() => { const r = $('stage').getBoundingClientRect(), c2 = cr(); pick(mouse[0] + (c2.x - r.left) / U, mouse[1] + (c2.y - r.top) / U, {at: w2(mouse)}); });
  if (k === 'delete' || k === 'backspace') return go(act.del); if (k === '1') return go(() => fit()); if (k === '2') return go(() => sel.size && fit(doc.nodes.filter(n => sel.has(n.id)))); if (k === 'c') return go(act.compact); if (k === '[') return go(act.foldL); if (k === ']') return go(act.foldR); if (k === '?') return go(act.keys);
  const A = {arrowleft: [-1, 0], arrowright: [1, 0], arrowup: [0, -1], arrowdown: [0, 1]}[k]; if (A && sel.size) go(() => edit(() => { for (const i of sel) { N(i).x += A[0] * GRID; N(i).y += A[1] * GRID; } }));
});
addEventListener('keyup', e => { if (e.key === ' ') space = false; }); addEventListener('blur', () => { space = false; });
/* dica: só depois de um instante parado */
let tipT; const hideTip = () => { clearTimeout(tipT); $('tip').hidden = true; };
function tip(t, e) { const el = $('tip'); el.textContent = t; el.hidden = false; const [x, y] = sp(e); el.style.left = cl(x + 9, 2, SW - el.offsetWidth - 4) + 'px'; el.style.top = cl(y + 11, 2, SH_ - el.offsetHeight - 4) + 'px'; }
$('stage').addEventListener('pointerover', e => { if (drag || e.pointerType === 'touch') return; hideTip(); const p = e.target.closest('[data-pin]'), t = e.target.closest('[data-tip]'); let s = t?.dataset.tip; if (p) { const [n, id, sd] = p.dataset.pin.split('|'), q = pin(N(+n), id, sd); s = q ? `${q.l || (sd === 'i' ? 'Entra' : 'Segue')} · ${TN[q.t]}${q.max > q.min ? `, de ${nf(q.min)} a ${nf(q.max)}` : ''}` : 'Pino ausente: o bloco mudou'; } if (s) tipT = setTimeout(() => tip(s, e), 350); });

/* ===== 11. Faixa do mockup ===== */
$('sc').innerHTML = Object.entries(SC).map(([k, v]) => `<option value="${k}">${v[0]}</option>`).join('');
$('sc').onchange = e => load(e.target.value); $('st').onchange = () => { closePop(); all(); }; $('us').onchange = () => { resize(); fit(); }; $('cvd').onchange = e => $('stage').style.filter = e.target.value ? `url(#f-${e.target.value})` : '';
$('simb').onclick = () => { const s = $('sim'); s.hidden = !s.hidden; $('simb').setAttribute('aria-expanded', !s.hidden); drawSim(); };
const SIM = [['fuel', 'Combustível', 0, 100, '%'], ['thr', 'Posição da manete', 0, 15, '', 'autoThr'], ['agl', 'Altura sobre o solo', 0, 128, ' bl'], ['stress', 'Carga na transmissão', 0, 130, '%', 'autoStress']], SW2 = [['takeN', 'Assumir o Nixie pela tela da porta'], ['cutF', 'Tirar a sonda de combustível da rede'], ['noAgl', 'Radar Altimeter sem solo no alcance'], ['swap', 'Trocar o burner principal por uma lâmpada']];
function drawSim() { if ($('sim').hidden) return; $('sim').innerHTML = `<p>Mexa na aeronave para ver o fluxo reagir. Nada disto aparece no jogo.</p>${SIM.map(([k, l, a, b, u]) => `<label>${l}<span id="so-${k}"></span><input type="range" id="s-${k}" min="${a}" max="${b}" value="${W[k]}"></label>`).join('')}${SW2.map(([k, l]) => `<label class="c"><input type="checkbox" id="s-${k}" ${W[k] ? 'checked' : ''}>${l}</label>`).join('')}`; SIM.forEach(([k, , , , , au]) => $('s-' + k).oninput = e => { W[k] = +e.target.value; if (au) W[au] = false; if (k === 'agl') W.vs = 0; }); SW2.forEach(([k]) => $('s-' + k).onchange = e => { W[k] = e.target.checked; all(); }); simv(); }
const simv = () => { if (!$('sim').hidden) SIM.forEach(([k, , , , u]) => { $('so-' + k).textContent = nf(W[k]) + u; if (document.activeElement !== $('s-' + k)) $('s-' + k).value = W[k]; }); };
let rz; addEventListener('resize', () => { clearTimeout(rz); rz = setTimeout(() => { resize(); fit(); }, 80); });

let started; const start = d => { if (started) return; started = 1; resize(); load(SC[d?.scen] ? d.scen : 'nixie'); if (d?.doc) { doc = d.doc; applied = d.applied; all(); fit(); } folds();
  setInterval(tick, 50); setInterval(() => { if (nchg) snapDoc('Rascunho'); }, 3e5); setInterval(() => { if (!drag || drag.k !== 'move') upd(); simv(); }, 200); };
const hot = window.claude?.hot; hot?.snapshot?.(() => ({scen, doc, applied})); hot?.ready ? hot.ready(start) : start(hot?.data);
window.mock = {get doc() { return doc; }, get applied() { return applied; }, get D() { return D; }, get W() { return W; }, get view() { return view; }, get sel() { return sel; }, get undo() { return undo; }, nchg: () => nchg, problems, size, pinXY, load};
}
