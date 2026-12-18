// Layouts of the mod-branding media kit theme (from Create: Horns & Whistles, forked from the engine's pastel theme).
//
// hero-group: title artwork and copy beside a group shot of up to six renders.
//   section: title (alt text of the artwork), titleImage, description?, aside?, lineup[1..6]
//   lineup: image, alt?, x (visible centre), floor (visible base), width (visible width),
//           row (0 back, 1 front), tint (#RRGGBB). Coordinates are in art-box pixels.
// showcase: rows of quiet cards on the hero's cream backdrop, with no header.
//   section: columns (cards per row, default 3; 1 = one full-width card), entries[]
//            A last row with fewer cards keeps the card width and is centred (5 at columns 3 = 3 + 2).
//   entry:   title, image, description?, alt?, backdrop?
//            backdrop: a second render (the item) drawn smaller behind the main one, top right; for scenes
//            where the main image shows the piece in place and the item is the extra.
import { readFileSync } from "node:fs";

const { tokens } = JSON.parse(
  readFileSync(new URL("./theme.json", import.meta.url), "utf8"),
);

// Labels, chips and range tags are deliberately not part of this theme.
const UNSUPPORTED = ["eyebrow", "tag", "chips", "badges", "stage", "span", "pre"];

function reject(value, at) {
  for (const field of UNSUPPORTED)
    if (value?.[field] !== undefined)
      throw Error(`${at}: ${field} is not supported by pastel`);
}

function requireTitle(s, id) {
  if (typeof s.title !== "string") throw Error(`${id}.title must be a string`);
}

const px = (n) => `${n.toFixed(1)}px`;

async function place(item, at, artWidth, { data, esc, imageBox }) {
  const { image, x, floor, width, row, tint } = item ?? {};
  if (typeof image !== "string") throw Error(`${at}.image is required`);
  for (const [field, value] of Object.entries({ x, floor, width }))
    if (!Number.isFinite(value) || (field === "width" && value <= 0))
      throw Error(`${at}.${field} is invalid`);
  if (row !== 0 && row !== 1) throw Error(`${at}.row must be 0 or 1`);
  if (!/^#[0-9a-f]{6}$/i.test(tint)) throw Error(`${at}.tint is invalid`);
  const source = await imageBox(image);
  const { box } = source;
  // Scale and anchor by the visible pixels, not by the transparent canvas.
  const size = (width / box.width) * source.width;
  const scale = size / source.width;
  const left = x - (box.left + box.width / 2) * scale;
  const top = floor - (box.top + box.height) * scale;
  // One pixel of slack absorbs the rounding of a render's visible width.
  if (left < -1 || left + size > artWidth + 1)
    throw Error(`${at} outside art box`);
  const height = box.height * scale;
  return {
    row,
    glow: `<i class="glow" style="--tint:${tint};left:${px(x - width * 0.6)};top:${px(floor - height)};width:${px(width * 1.2)};height:${px(height * 1.1)}"></i>`,
    figure: `<i class="contact" style="left:${px(x - width * 0.48)};top:${px(floor - 10)};width:${px(width * 0.96)}"></i><img src="${await data(image)}" alt="${esc(item.alt ?? "")}" style="left:${px(left)};top:${px(top)};width:${px(size)}">`,
  };
}

export default {
  async "hero-group"(s, id, h) {
    requireTitle(s, id);
    reject(s, id);
    if (typeof s.titleImage !== "string")
      throw Error(`${id}.titleImage is required`);
    if (s.format === "webp")
      throw Error(`${id}: hero-group does not support webp`);
    if (!Array.isArray(s.lineup) || !s.lineup.length || s.lineup.length > 6)
      throw Error(`${id}.lineup must have 1 to 6 items`);
    const artWidth = parseFloat(
      s.tokens?.["hero-art-width"] ?? tokens["hero-art-width"],
    );
    const items = (
      await Promise.all(
        s.lineup.map((item, i) =>
          place(item, `${id}.lineup.${i}`, artWidth, h),
        ),
      )
    ).sort((a, b) => a.row - b.row);
    const text = (tag, cls, value) =>
      value ? `<${tag} class="${cls}">${h.rich(value)}</${tag}>` : "";
    // All lights go under all renders, so a front light never veils a back model.
    return `<section class="card hero-group"><div class="copy"><h1><img class="title" src="${await h.data(s.titleImage)}" alt="${h.esc(s.title)}"></h1>${text("p", "lede", s.description)}${text("p", "aside", s.aside)}</div><div class="art">${items.map((i) => i.glow).join("")}${items.map((i) => i.figure).join("")}</div></section>`;
  },

  async showcase(s, id, h) {
    reject(s, id);
    for (const field of ["title", "description"])
      if (s[field] !== undefined)
        throw Error(`${id}.${field} is not shown by showcase; remove it`);
    if (!Array.isArray(s.entries) || !s.entries.length)
      throw Error(`${id}.entries must be nonempty`);
    const columns = s.columns ?? 3;
    if (!Number.isInteger(columns) || columns < 1)
      throw Error(`${id}.columns is invalid`);
    const panels = await Promise.all(
      s.entries.map(async (e, i) => {
        const at = `${id}.entries.${i}`;
        if (typeof e?.title !== "string" || !e.image)
          throw Error(`${at}: title and image required`);
        reject(e, at);
        const main = `<img src="${await h.data(e.image)}" alt="${h.esc(e.alt ?? e.title)}">`;
        const slot = e.backdrop
          ? `<div class="slot staged"><img class="backdrop" src="${await h.data(e.backdrop)}" alt="">${main}</div>`
          : `<div class="slot">${main}</div>`;
        return `<article class="panel">${slot}<div class="body"><h2>${h.rich(e.title)}</h2>${e.description ? `<p>${h.rich(e.description)}</p>` : ""}</div></article>`;
      }),
    );
    return `<section class="card showcase"><div class="grid" style="--columns:${columns}">${panels.join("")}</div></section>`;
  },
};
