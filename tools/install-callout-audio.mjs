#!/usr/bin/env node
// Installs the Aural Warning Module voice files in one step (see docs/callout-audio.md).
//
//   node tools/install-callout-audio.mjs <folder> [--dry-run]
//
// <folder> holds one OGG per callout, named after its id: pull_up.ogg, altitude_50.ogg, ...
// Each file found is copied to assets/aeronautics_fly_by_instruments/sounds/callout/<id>.ogg and its
// sounds.json entry is switched from the vanilla placeholder to that file (the subtitle stays).
// Callouts without a file keep their current entry. Run from the repository root or from anywhere:
// paths are resolved from this script's location.

import { copyFileSync, existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { basename, dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const NAMESPACE = 'aeronautics_fly_by_instruments';
const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const assets = join(root, 'src', 'main', 'resources', 'assets', NAMESPACE);
const soundsJson = join(assets, 'sounds.json');
const target = join(assets, 'sounds', 'callout');

const args = process.argv.slice(2);
const dryRun = args.includes('--dry-run');
const source = args.find((arg) => !arg.startsWith('--'));
if (!source) {
  console.error('Usage: node tools/install-callout-audio.mjs <folder-with-oggs> [--dry-run]');
  process.exit(2);
}
const folder = resolve(source);
if (!existsSync(folder)) {
  console.error(`Folder not found: ${folder}`);
  process.exit(2);
}

const sounds = JSON.parse(readFileSync(soundsJson, 'utf8'));
const ids = Object.keys(sounds).filter((key) => key.startsWith('callout.')).map((key) => key.slice('callout.'.length));
const installed = [];
const missing = [];

for (const id of ids) {
  const file = join(folder, `${id}.ogg`);
  if (!existsSync(file)) {
    missing.push(id);
    continue;
  }
  if (!dryRun) {
    mkdirSync(target, { recursive: true });
    copyFileSync(file, join(target, `${id}.ogg`));
  }
  // "stream" stays false: callouts are short and must start at once.
  sounds[`callout.${id}`].sounds = [{ name: `${NAMESPACE}:callout/${id}` }];
  installed.push(id);
}

const known = new Set(ids.map((id) => `${id}.ogg`));
const unknown = readdirSync(folder).filter((name) => name.toLowerCase().endsWith('.ogg') && !known.has(name));

if (!dryRun && installed.length > 0) writeFileSync(soundsJson, `${JSON.stringify(sounds, null, 2)}\n`, 'utf8');

console.log(`${dryRun ? '[dry run] ' : ''}Installed ${installed.length} of ${ids.length} callouts${
  installed.length ? `: ${installed.join(', ')}` : ''}`);
if (missing.length) console.log(`Still on the placeholder (no file): ${missing.join(', ')}`);
if (unknown.length) console.log(`Ignored (not a callout id): ${unknown.map((name) => basename(name)).join(', ')}`);
console.log('Remember to update the durations in sound/CalloutDurations.java (docs/callout-audio.md).');
