import path from "node:path";
import { pathToFileURL } from "node:url";
import { kitRoot, localRoot, blueprintTheme } from "./shared.mjs";

if (!process.argv[2] || process.argv[2] === "help") {
  console.log(`Fly by Instruments media kit (Node.js 22+)

  node tools/media-kit/prepare-assets.mjs     Prepare model renders (JDK 21+)
  node tools/media-kit/cli.mjs render --all    Export all seven sections
  node tools/media-kit/cli.mjs render --section sensors
  node tools/media-kit/verify.mjs             Render and inspect the integration

Output: docs/gallery/media-kit (PNGs and a self-contained preview.html).
Uses ../media-kit by default; set MEDIA_KIT_HOME for another installation.
Install dependencies and Chromium in that shared engine, not in this project.
Prepared PNGs are reusable inputs; ordinary exports do not need Java or JARs.
Set PLAYWRIGHT_BROWSERS_PATH when Chromium uses a custom browser cache.
Supports the shared CLI's --width, --scale, --output-dir, --overrides,
--set, --manifest and --theme options. Local defaults work from any directory.`);
} else {
  if (!process.argv.includes("--manifest"))
    process.argv.push(
      "--manifest",
      path.join(localRoot, "manifests", "mod.json"),
    );
  if (!process.argv.includes("--theme"))
    process.argv.push("--theme", blueprintTheme);
  try {
    await import(pathToFileURL(path.join(kitRoot, "cli.mjs")).href);
  } catch (error) {
    console.error(
      `Media kit: could not load shared tool at ${kitRoot}: ${error.message}`,
    );
    process.exitCode = 1;
  }
}
