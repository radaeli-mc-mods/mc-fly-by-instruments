// Forwards prepare-assets and render to the shared engine with this mod's manifest.
// prepare-assets first stages the mod's resources (see stage-resources.mjs), then the engine renders the
// single pieces and scenes/render-scenes.mjs the modules placed on tables with their real screens.
// render: a section with "scale" (2 for a sharper hero) is exported again at that pixel density.
import { spawnSync } from "node:child_process";
import { existsSync, readFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { findKitRoot } from "./shared.mjs";
import { stage } from "./stage-resources.mjs";

const args = process.argv.slice(2);
if (!args.includes("--manifest"))
  args.push("--manifest", fileURLToPath(new URL("./manifests/media-kit.json", import.meta.url)));
const manifestFile = args[args.indexOf("--manifest") + 1];

// The engine runs in its own process, one call after another (its main is not awaited on import).
function engine(list) {
  const result = spawnSync(process.execPath, [path.join(findKitRoot(), "cli.mjs"), ...list], { stdio: "inherit" });
  if (result.status !== 0) throw Error(`engine ${list[0]} failed`);
}

try {
  if (args[0] === "prepare-assets") await stage();
  engine(args);
  const scenes = new URL("./scenes/render-scenes.mjs", import.meta.url);
  if (args[0] === "prepare-assets" && existsSync(scenes)) await import(scenes.href);
  if (args[0] === "render" && !args.includes("--scale")) {
    const { sections } = JSON.parse(readFileSync(manifestFile, "utf8"));
    const only = args.includes("--section") ? args[args.indexOf("--section") + 1] : null;
    for (const [id, section] of Object.entries(sections))
      if (section.scale > 1 && (args.includes("--all") || only === id))
        engine(["render", "--manifest", manifestFile, "--section", id, "--scale", String(section.scale)]);
  }
} catch (error) {
  console.error(`Media kit: ${error.message}`);
  process.exitCode = 1;
}
