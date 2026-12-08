// Smoke checks for this consumer: actual Chromium exports, portable paths and preview layout.
import assert from "node:assert/strict";
import fs from "node:fs/promises";
import path from "node:path";
import os from "node:os";
import { createRequire } from "node:module";
import { spawnSync } from "node:child_process";
import { kitRoot, localRoot } from "./shared.mjs";

const require = createRequire(path.join(kitRoot, "package.json"));
const { chromium } = require("playwright");
const sharp = require("sharp");
const cache = path.join(localRoot, ".cache", "verification");
const output = path.resolve(localRoot, "../../docs/gallery/media-kit");
const manifest = JSON.parse(
  await fs.readFile(path.join(localRoot, "manifests/mod.json"), "utf8"),
);
const ids = [
  "logo",
  "sensors",
  "instruments",
  "controls",
  "customization",
  "system",
  "computer-craft",
];
assert.deepEqual(Object.keys(manifest.sections), ids);
await fs.mkdir(cache, { recursive: true });

function run(args, expected = 0) {
  const result = spawnSync(
    process.execPath,
    [path.join(localRoot, "cli.mjs"), "render", ...args],
    {
      cwd: os.tmpdir(),
      encoding: "utf8",
      env: { ...process.env, MEDIA_KIT_HOME: kitRoot },
    },
  );
  assert.equal(result.status, expected, result.stderr || result.error?.message);
  return result;
}
run([
  "--section",
  "logo",
  "--width",
  "1200",
  "--scale",
  "1.5",
  "--set",
  "sections.logo.title=Custom flight panel",
  "--output-dir",
  cache,
]);
const custom = await sharp(path.join(cache, "logo.png")).metadata();
assert.equal(
  custom.width,
  1800,
  "Width/scale options must reach the shared engine",
);
assert.match(
  run(["--section", "missing", "--output-dir", cache], 1).stderr,
  /Unknown section/,
);
assert.match(
  run(
    [
      "--section",
      "logo",
      "--set",
      "sections.logo.image=missing.png",
      "--output-dir",
      cache,
    ],
    1,
  ).stderr,
  /Missing image/,
);

const browser = await chromium.launch();
try {
  const page = await browser.newPage();
  const preview = await fs.readFile(path.join(output, "preview.html"), "utf8");
  assert.ok(
    !/<(?:img|link|script)[^>]+(?:src|href)=["']https?:/i.test(preview),
    "Preview must work offline",
  );
  await page.setContent(preview);
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all([...document.images].map((i) => i.decode()));
  });
  assert.equal(await page.locator("section.card").count(), ids.length);
  assert.equal(await page.locator("article").count(), 19);
  assert.ok(
    await page.evaluate(() => document.fonts.check("800 60px Montserrat")),
  );
  assert.equal(
    await page
      .locator("section")
      .first()
      .evaluate((e) => getComputedStyle(e).backgroundColor),
    "rgb(23, 70, 109)",
  );
  for (const width of [1648, 848, 480]) {
    await page.setViewportSize({ width, height: 1000 });
    const overflow = await page.evaluate(() =>
      [...document.querySelectorAll("section, article, h1, h2, p, li")]
        .filter((e) => e.scrollWidth > e.clientWidth + 1)
        .map((e) => e.tagName + ": " + e.textContent.slice(0, 70)),
    );
    assert.deepEqual(overflow, [], `Preview overflow at ${width}px`);
    assert.ok(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
      `Page overflow at ${width}px`,
    );
  }
  await page
    .locator("section")
    .first()
    .screenshot({ path: path.join(cache, "mobile-logo.png") });
  const strips = [];
  for (const id of ids) {
    const file = path.join(output, `${id}.png`);
    const meta = await sharp(file).metadata();
    assert.equal(meta.width, 1600, `${id}: expected full-size export`);
    assert.ok(meta.height > 300, `${id}: empty export`);
    const thumb = await sharp(file).resize({ width: 800 }).toBuffer();
    await fs.writeFile(path.join(cache, `${id}-800.png`), thumb);
    strips.push({
      input: thumb,
      height: (await sharp(thumb).metadata()).height,
    });
    console.log(`${id}: ${meta.width} × ${meta.height}`);
  }
  let top = 0;
  const layers = strips.map(({ input, height }) => {
    const layer = { input, left: 0, top };
    top += height + 16;
    return layer;
  });
  await sharp({
    create: {
      width: 800,
      height: top - 16,
      channels: 4,
      background: "#0b2035",
    },
  })
    .composite(layers)
    .png()
    .toFile(path.join(cache, "contact-sheet.png"));
} finally {
  await browser.close();
}
console.log(
  "Passed: exports, customization, external working directory, MEDIA_KIT_HOME, failure paths, offline preview, fonts and desktop/mobile overflow. Reduced previews: tools/media-kit/.cache/verification.",
);
