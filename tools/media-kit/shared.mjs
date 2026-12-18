// Locates the shared media kit engine (see docs/MEDIA_KIT.md).
import { existsSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const SIBLINGS = ["../../../mc-mods-media-kit/", "../../../media-kit/"];

const hasCli = (dir) => existsSync(path.join(dir, "cli.mjs"));

export function findKitRoot() {
  const home = process.env.MEDIA_KIT_HOME;
  // An explicit location is never silently replaced by a sibling checkout.
  if (home) {
    const dir = path.resolve(home);
    if (hasCli(dir)) return dir;
    throw Error(`MEDIA_KIT_HOME has no cli.mjs: ${dir}`);
  }
  const candidates = SIBLINGS.map((relative) =>
    fileURLToPath(new URL(relative, import.meta.url)),
  );
  const found = candidates.find(hasCli);
  if (found) return found;
  throw Error(
    `Media kit engine not found. Tried:\n  MEDIA_KIT_HOME (not set)\n  ${candidates.join("\n  ")}`,
  );
}
