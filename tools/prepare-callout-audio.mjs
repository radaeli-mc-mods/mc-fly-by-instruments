#!/usr/bin/env node
// Turns the raw TTS callouts (ElevenLabs MP3s) into the OGGs that tools/install-callout-audio.mjs installs.
//
//   node tools/prepare-callout-audio.mjs [rawFolder] [outFolder] [--dry-run]
//
// Defaults: rawFolder = temp/raw-audios, outFolder = temp/callout-ogg. Needs ffmpeg and ffprobe on PATH.
// Chain per file (docs/callout-audio.md, "Formato"):
//   1. optional gap fix (GAP_FIX below): shortens the pause between the spoken words;
//   2. trims the silence before and after the phrase (the start must be immediate);
//   3. radio voice: band-pass 300 Hz-3.4 kHz, light compression, soft saturation;
//   4. peak-normalizes to -1 dBFS, so no callout is louder than another;
//   5. mono, 44.1 kHz, OGG Vorbis.
// Afterwards run:  node tools/install-callout-audio.mjs <outFolder>

import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, readdirSync } from 'node:fs';
import { basename, dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');

// Raw file name (without extension) -> callout id, for names that differ from the id.
const ALIASES = { minimuns: 'minimums' };

// Callouts whose pause between words is too long. `gap` is the pause (seconds) kept between the words.
const GAP_FIX = {
  terrain_terrain: { gap: 0.2 },
  too_low_terrain: { gap: 0.08 },
};

const SILENCE_DB = -40; // what counts as silence when looking for the pause between words
const TRIM_DB = -45; // what counts as silence at the edges of the phrase
const HEAD_KEEP = 0.005; // seconds of lead-in kept before the first sound
const TAIL_KEEP = 0.03; // seconds of tail kept after the last sound
const PEAK_DB = -1;

const args = process.argv.slice(2);
const dryRun = args.includes('--dry-run');
const [rawArg, outArg] = args.filter((arg) => !arg.startsWith('--'));
const rawFolder = resolve(rawArg ?? join(root, 'temp', 'raw-audios'));
const outFolder = resolve(outArg ?? join(root, 'temp', 'callout-ogg'));

if (!existsSync(rawFolder)) {
  console.error(`Folder not found: ${rawFolder}`);
  process.exit(2);
}

function run(cmd, cmdArgs) {
  const result = spawnSync(cmd, cmdArgs, { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 });
  if (result.error) {
    console.error(`Could not run ${cmd}: ${result.error.message}`);
    process.exit(1);
  }
  return result;
}

const ffmpeg = (inputArgs) => run('ffmpeg', ['-hide_banner', '-nostdin', ...inputArgs]);

function duration(file) {
  const result = run('ffprobe', ['-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', file]);
  return parseFloat(result.stdout);
}

// Longest silence strictly inside the file (not the lead-in or the tail): the pause between the words.
function innerPause(file) {
  const total = duration(file);
  const log = ffmpeg(['-i', file, '-af', `silencedetect=noise=${SILENCE_DB}dB:d=0.04`, '-f', 'null', '-']).stderr;
  const starts = [...log.matchAll(/silence_start: (-?[\d.]+)/g)].map((m) => Math.max(0, parseFloat(m[1])));
  const ends = [...log.matchAll(/silence_end: ([\d.]+)/g)].map((m) => parseFloat(m[1]));
  let best = null;
  starts.forEach((start, i) => {
    const end = ends[i];
    if (end === undefined || start < 0.05 || end > total - 0.05) return;
    if (!best || end - start > best.end - best.start) best = { start, end };
  });
  return best;
}

const trimHead = `silenceremove=start_periods=1:start_threshold=${TRIM_DB}dB:start_silence=${HEAD_KEEP}`;
const trimmed = [
  trimHead,
  'areverse',
  `silenceremove=start_periods=1:start_threshold=${TRIM_DB}dB:start_silence=${TAIL_KEEP}`,
  'areverse',
].join(',');
// Radio/avionics voice: band-pass, compression, soft saturation.
const radio = [
  'highpass=f=300:poles=2',
  'lowpass=f=3400:poles=2',
  'acompressor=threshold=-22dB:ratio=3:attack=5:release=60:makeup=4',
  'asoftclip=type=tanh:threshold=0.85',
].join(',');

function graph(file, pause, gain) {
  const parts = [];
  let input = '[0:a]';
  if (pause) {
    const keep = GAP_FIX[pause.id].gap / 2;
    const cutA = pause.start + keep;
    const cutB = pause.end - keep;
    parts.push(
      `[0:a]atrim=end=${cutA.toFixed(4)},asetpts=PTS-STARTPTS[a]`,
      `[0:a]atrim=start=${cutB.toFixed(4)},asetpts=PTS-STARTPTS[b]`,
      '[a][b]concat=n=2:v=0:a=1[joined]',
    );
    input = '[joined]';
  }
  const chain = [trimmed, 'aformat=channel_layouts=mono', radio];
  if (gain !== undefined) chain.push(`volume=${gain.toFixed(2)}dB`, `alimiter=limit=${(10 ** (PEAK_DB / 20)).toFixed(4)}:level=disabled`);
  parts.push(`${input}${chain.join(',')}[out]`);
  return parts.join(';');
}

const files = readdirSync(rawFolder).filter((name) => name.toLowerCase().endsWith('.mp3')).sort();
if (files.length === 0) {
  console.error(`No .mp3 files in ${rawFolder}`);
  process.exit(2);
}
if (!dryRun) mkdirSync(outFolder, { recursive: true });

const report = [];
for (const name of files) {
  const raw = basename(name, '.mp3');
  const id = ALIASES[raw] ?? raw;
  const input = join(rawFolder, name);
  const output = join(outFolder, `${id}.ogg`);

  let pause = null;
  if (GAP_FIX[id]) {
    pause = innerPause(input);
    if (pause) pause.id = id;
    else console.warn(`${id}: no pause between words found, leaving the timing as is`);
  }

  // Pass 1: measure the peak after the chain; pass 2: apply the gain that puts it at PEAK_DB.
  const measureGraph = `${graph(input, pause)};[out]volumedetect[measured]`;
  const measure = ffmpeg(['-i', input, '-filter_complex', measureGraph, '-map', '[measured]', '-f', 'null', '-']);
  const peak = measure.stderr.match(/max_volume: (-?[\d.]+) dB/);
  if (measure.status !== 0 || !peak) {
    console.error(`${id}: measuring failed\n${measure.stderr.split('\n').slice(-8).join('\n')}`);
    process.exit(1);
  }
  const gain = PEAK_DB - parseFloat(peak[1]);

  const note = `${pause ? ` pause ${(pause.end - pause.start).toFixed(2)}s -> ${GAP_FIX[id].gap}s,` : ''} gain ${gain.toFixed(1)} dB`;
  if (dryRun) {
    report.push({ id, seconds: NaN, note });
    console.log(`[dry run] ${name} -> ${id}.ogg,${note}`);
    continue;
  }
  const encode = ffmpeg([
    '-y', '-i', input, '-filter_complex', graph(input, pause, gain), '-map', '[out]',
    '-ar', '44100', '-ac', '1', '-c:a', 'libvorbis', '-q:a', '5', '-map_metadata', '-1', output,
  ]);
  if (encode.status !== 0) {
    console.error(`${id}: encoding failed\n${encode.stderr.split('\n').slice(-8).join('\n')}`);
    process.exit(1);
  }
  const seconds = duration(output);
  report.push({ id, seconds, note });
  console.log(`${name} -> ${id}.ogg  ${seconds.toFixed(2)}s (${Math.ceil(seconds * 20)} ticks),${note}`);
}

if (!dryRun) {
  console.log(`\n${report.length} files in ${outFolder}`);
  console.log('Durations for sound/CalloutDurations.java (ticks, rounded up):');
  for (const { id, seconds } of report) console.log(`  ${id}: ${Math.ceil(seconds * 20)}`);
  console.log(`Next: node tools/install-callout-audio.mjs ${outFolder}`);
}
