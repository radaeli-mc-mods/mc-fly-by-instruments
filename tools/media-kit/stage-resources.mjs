// Stages the mod's resources for prepare-assets: src/main/resources plus the models and textures of
// other mods that its block models point to (create:block/..., etc.), taken from the jars named by
// the *_jar keys of gradle.properties. Output: tools/media-kit/.cache/resources (keep it out of git).
// cli.mjs runs this before prepare-assets; it can also run alone: node tools/media-kit/stage-resources.mjs
import { existsSync, readFileSync } from "node:fs";
import fs from "node:fs/promises";
import { createRequire } from "node:module";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { findKitRoot } from "./shared.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const repo = path.resolve(here, "../..");
const source = path.join(repo, "src/main/resources");
const out = path.join(here, ".cache/resources");

async function files(dir) {
  const entries = await fs.readdir(dir, { withFileTypes: true, recursive: true });
  return entries
    .filter((e) => e.isFile())
    .map((e) => path.join(e.parentPath ?? e.path, e.name));
}

export async function stage() {
  await fs.rm(out, { recursive: true, force: true });
  await fs.cp(path.join(source, "assets"), path.join(out, "assets"), { recursive: true });

  const own = new Set(await fs.readdir(path.join(source, "assets")));
  const needed = new Set();
  for (const file of await files(path.join(source, "assets")))
    if (file.endsWith(".json") && file.includes(`${path.sep}models${path.sep}`))
      for (const [, ns] of readFileSync(file, "utf8").matchAll(/"([a-z0-9_.-]+):(?:block|item)\//g))
        if (ns !== "minecraft" && !own.has(ns)) needed.add(ns);
  if (!needed.size) return console.log("Staged resources (no other mods referenced).");

  const props = readFileSync(path.join(repo, "gradle.properties"), "utf8");
  const jars = [...props.matchAll(/^\s*[\w.-]+_jar\s*=\s*(.+?)\s*$/gm)]
    .map(([, value]) => path.resolve(repo, value))
    .filter(existsSync);
  const { unzipSync } = createRequire(path.join(findKitRoot(), "package.json"))("fflate");
  const found = new Set();
  for (const jar of jars) {
    const wanted = (name) =>
      [...needed].some(
        (ns) => name.startsWith(`assets/${ns}/textures/`) || name.startsWith(`assets/${ns}/models/`),
      );
    const entries = unzipSync(readFileSync(jar), { filter: (f) => wanted(f.name) });
    for (const [name, bytes] of Object.entries(entries)) {
      if (name.endsWith("/")) continue;
      found.add(name.split("/")[1]);
      const target = path.join(out, name);
      await fs.mkdir(path.dirname(target), { recursive: true });
      await fs.writeFile(target, bytes);
    }
  }
  const missing = [...needed].filter((ns) => !found.has(ns));
  if (missing.length)
    throw Error(
      `No jar in gradle.properties (*_jar) has assets for: ${missing.join(", ")}. Add the jar path or drop those references.`,
    );
  console.log(`Staged resources with ${[...found].join(", ")} assets.`);
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    await stage();
  } catch (error) {
    console.error(`Media kit: ${error.message}`);
    process.exitCode = 1;
  }
}
