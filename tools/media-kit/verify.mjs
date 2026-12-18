// Acceptance checks for a mod-branding media kit (template from the mod-branding skill).
// Reads the manifest, the renders, the exported PNGs and preview.html; changes nothing.
// Usage (repository root): node tools/media-kit/verify.mjs
import { createHash } from "node:crypto";
import { readdir, readFile } from "node:fs/promises";
import { createRequire } from "node:module";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { findKitRoot } from "./shared.mjs";

// Copy limits: images carry a name and a short player-facing line; numbers and lists go in the README.
const LIMITS = {
  cardTitle: 24,
  cardDescription: 90, // 3 columns or fewer
  cardDescriptionNarrow: 60, // 4 or 5 columns
  cardSentences: 2,
  heroDescription: 90,
  heroAside: 40,
};
// Mod-specific words that must stay out of the images (stats, tiers, ranges). Edit per mod.
const FORBIDDEN = ["blocks per", "range", "tier"];

const here = path.dirname(fileURLToPath(import.meta.url));
const failures = [];
const warnings = [];
const check = (ok, message) => ok || failures.push(message);
const warn = (ok, message) => ok || warnings.push(message);

async function renders(sharp, manifest, manifestDir) {
  const defaults = manifest.blockAssetDefaults ?? {};
  const provenanceFile = manifest.provenanceFile
    ? path.resolve(manifestDir, manifest.provenanceFile)
    : null;
  const provenance = provenanceFile
    ? JSON.parse(await readFile(provenanceFile, "utf8"))
    : [];
  const engine = new Set();
  for (const asset of manifest.blockAssets ?? []) {
    const file = path.resolve(manifestDir, asset.output);
    engine.add(file);
    await framed(sharp, file, asset.id, asset.size ?? defaults.size ?? 1024, asset.margin ?? defaults.margin ?? 0.06);
    if (provenanceFile) {
      const record = provenance.find((entry) => entry.id === asset.id);
      check(
        record?.files?.length && record.files.every((f) => /^[0-9a-f]{64}$/.test(f.sha256)),
        `render ${asset.id}: no files[].sha256 in provenance`,
      );
    }
  }
  // Renders made by the mod's own scripts (scenes): framed like the engine's and listed, with the sha256 of
  // the current file, in a *.provenance.json next to them ({ scenes: [{ id, sha256, size? }] }).
  for (const file of sectionImages(manifest, manifestDir)) {
    if (engine.has(file)) continue;
    const id = path.basename(file, ".png");
    const records = await sidecars(path.dirname(file), provenanceFile);
    const record = records.find((entry) => entry.id === id);
    const bytes = await readFile(file);
    check(
      record?.sha256 === createHash("sha256").update(bytes).digest("hex"),
      `render ${id}: not from the engine and missing or stale in a *.provenance.json next to it`,
    );
    await framed(sharp, file, id, record?.size ?? defaults.size ?? 1024, defaults.margin ?? 0.06);
  }
}

function sectionImages(manifest, manifestDir) {
  const files = new Set();
  for (const section of Object.values(manifest.sections ?? {}))
    for (const item of [...(section.lineup ?? []), ...(section.entries ?? [])])
      for (const image of [item.image, item.backdrop])
        if (typeof image === "string") files.add(path.resolve(manifestDir, image));
  return files;
}

async function sidecars(dir, provenanceFile) {
  const records = [];
  for (const name of await readdir(dir)) {
    const file = path.join(dir, name);
    if (!name.endsWith(".provenance.json") || file === provenanceFile) continue;
    records.push(...(JSON.parse(await readFile(file, "utf8")).scenes ?? []));
  }
  return records;
}

async function framed(sharp, file, id, size, margin) {
  {
    const asset = { id };
    const meta = await sharp(file).metadata();
    check(
      meta.width === size && meta.height === size && meta.channels === 4,
      `render ${asset.id}: ${meta.width}x${meta.height}, ${meta.channels} channels (expected ${size}x${size} RGBA)`,
    );
    const alpha = await sharp(file).extractChannel("alpha").raw().toBuffer();
    let minX = meta.width, minY = meta.height, maxX = -1, maxY = -1;
    for (let i = 0; i < alpha.length; i++) {
      if (!alpha[i]) continue;
      const x = i % meta.width, y = Math.floor(i / meta.width);
      minX = Math.min(minX, x); maxX = Math.max(maxX, x);
      minY = Math.min(minY, y); maxY = Math.max(maxY, y);
    }
    const side = Math.max(maxX - minX, maxY - minY) + 1;
    const expected = Math.round(size * (1 - 2 * margin));
    check(
      Math.abs(side - expected) <= 3,
      `render ${asset.id}: visible side ${side}px, expected ~${expected}px`,
    );
  }
}

async function exports(sharp, manifest, theme, outputDir) {
  const width = theme.width;
  for (const [id, section] of Object.entries(manifest.sections)) {
    const meta = await sharp(path.join(outputDir, `${id}.png`)).metadata();
    // A section with "scale" is exported at that pixel density (the README still shows it at the theme width).
    const scale = section.scale ?? 1;
    check(meta.width === width * scale, `${id}.png is ${meta.width} px wide, expected ${width * scale}`);
    if (section.layout === "hero-group") {
      const height = parseFloat(section.tokens?.["hero-height"] ?? theme.tokens["hero-height"]) * scale;
      check(meta.height === height, `${id}.png is ${meta.height} px tall, expected ${height}`);
    }
    console.log(`${id}.png: ${meta.width}x${meta.height}`);
  }
}

function sentences(text) {
  return text.split(/[.!?]+(?:\s|$)/).filter((s) => s.trim()).length;
}

function copy(manifest) {
  const heroes = Object.values(manifest.sections).filter((s) => s.layout === "hero-group");
  check(heroes.length <= 1, `expected at most one hero, found ${heroes.length}`);
  for (const [id, s] of Object.entries(manifest.sections)) {
    if (s.layout === "hero-group") {
      check(!s.description || s.description.length <= LIMITS.heroDescription,
        `${id}.description has ${s.description?.length} chars (max ${LIMITS.heroDescription})`);
      check(!s.aside || s.aside.length <= LIMITS.heroAside,
        `${id}.aside has ${s.aside?.length} chars (max ${LIMITS.heroAside})`);
    }
    if (s.layout === "showcase") {
      check(!s.columns || (Number.isInteger(s.columns) && s.columns >= 1 && s.columns <= 5),
        `${id}.columns must be 1 to 5`);
      s.entries.forEach((e, i) => {
        const at = `${id}.entries.${i}`;
        check(e.title.length <= LIMITS.cardTitle, `${at}.title has ${e.title.length} chars (max ${LIMITS.cardTitle})`);
        if (!e.description) return;
        const max = (s.columns ?? 3) >= 4 ? LIMITS.cardDescriptionNarrow : LIMITS.cardDescription;
        check(e.description.length <= max, `${at}.description has ${e.description.length} chars (max ${max})`);
        check(sentences(e.description) <= LIMITS.cardSentences,
          `${at}.description has more than ${LIMITS.cardSentences} sentences`);
        warn(!/\d/.test(e.description), `${at}.description has a number; numbers belong in the README`);
      });
    }
  }
}

// Text a reader or screen reader gets: CSS, markup and embedded files are not copy.
function visibleText(html) {
  const alts = [...html.matchAll(/\balt="([^"]*)"/g)].map((m) => m[1]);
  const text = html.replace(/<style[\s\S]*?<\/style>/g, " ").replace(/<[^>]*>/g, " ");
  return [text, ...alts].join(" ").toLowerCase();
}

function structure(manifest, html) {
  const sections = html.match(/<section\b[\s\S]*?<\/section>/g) ?? [];
  const expected = Object.keys(manifest.sections).length;
  check(sections.length === expected, `preview.html has ${sections.length} sections, expected ${expected}`);
  const text = visibleText(html);
  for (const term of FORBIDDEN)
    check(!text.includes(term.toLowerCase()), `forbidden term "${term}" in the images`);
}

function luminance(hex) {
  const [r, g, b] = [1, 3, 5].map((at) => {
    const c = parseInt(hex.slice(at, at + 2), 16) / 255;
    return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrast(manifest, theme) {
  for (const [id, section] of Object.entries(manifest.sections)) {
    const tokens = { ...theme.tokens, ...section.tokens };
    const [light, dark] = [luminance(tokens["cream-edge"]), luminance(tokens["ink-soft"])].sort((a, b) => b - a);
    const ratio = (light + 0.05) / (dark + 0.05);
    check(ratio >= 4.5, `${id}: ink-soft on cream-edge is ${ratio.toFixed(2)}:1 (min 4.5)`);
  }
}

try {
  const sharp = createRequire(path.join(findKitRoot(), "package.json"))("sharp");
  const manifestFile = path.join(here, "manifests/media-kit.json");
  const manifestDir = path.dirname(manifestFile);
  const manifest = JSON.parse(await readFile(manifestFile, "utf8"));
  const theme = JSON.parse(await readFile(path.resolve(manifestDir, manifest.theme, "theme.json"), "utf8"));
  const outputDir = path.resolve(manifestDir, manifest.outputDir);
  const html = await readFile(path.join(outputDir, "preview.html"), "utf8");
  copy(manifest);
  await renders(sharp, manifest, manifestDir);
  await exports(sharp, manifest, theme, outputDir);
  structure(manifest, html);
  contrast(manifest, theme);
} catch (error) {
  failures.push(error.message);
}

for (const w of warnings) console.warn(`warning: ${w}`);
if (failures.length) {
  console.error(failures.join("\n"));
  process.exitCode = 1;
} else console.log("Media kit verified.");
