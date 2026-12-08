// Blueprint layouts for the shared media-kit engine (see ../media-kit/README.md).
//
// showcase: header, optional stage image, then a grid of panels.
//   section: title, description, stage?, stageAlt?, stageHeight?, columns (default 2), note?
//   entry:   title, description, image, alt, size? ("feature" | "compact"), tag?, chips?[], card?
//   A feature panel stacks the render above its text; a compact one puts it beside the text.
//   card ("stack" | "row") overrides that per entry; span (default 1) widens a panel over grid columns.
// banner:   one wide panel with an image beside the text, optional chips and a code panel.
//   section: title, description, image, alt, chips?[], code?{ title, lines[] }, imageSize?, pixelated?
//   pixelated scales a small source image with hard pixel edges, at the art size.

const list = (value, id) => {
  if (value === undefined) return [];
  if (!Array.isArray(value)) throw Error(`${id} must be an array`);
  return value;
};

async function picture(src, alt, { data, esc }, cls = "") {
  return `<img class="${cls}" src="${await data(src)}" alt="${esc(alt)}">`;
}

function chips(values, id, { rich }) {
  const items = list(values, id);
  return items.length
    ? `<ul class="chips">${items.map((c) => `<li>${rich(c)}</li>`).join("")}</ul>`
    : "";
}

function header(s, { rich }) {
  return `<header><h1>${rich(s.title)}</h1>${s.description ? `<p class="lede">${rich(s.description)}</p>` : ""}</header>`;
}

// Minimal Lua colouring for the code panel: strings, comments, keywords and numbers.
const LUA =
  /("(?:[^"\\]|\\.)*")|(--.*$)|\b(local|function|end|if|then|else|elseif|while|do|for|in|return|not|and|or|nil|true|false)\b|\b(\d+(?:\.\d+)?)\b/gm;
function lua(source, esc) {
  let out = "",
    last = 0;
  for (const m of source.matchAll(LUA)) {
    out += esc(source.slice(last, m.index));
    const cls = m[1] ? "str" : m[2] ? "com" : m[3] ? "kw" : "num";
    out += `<span class="${cls}">${esc(m[0])}</span>`;
    last = m.index + m[0].length;
  }
  return out + esc(source.slice(last));
}

export default {
  async showcase(s, id, h) {
    if (typeof s.title !== "string") throw Error(`${id}.title must be a string`);
    const entries = list(s.entries, `${id}.entries`);
    if (!entries.length) throw Error(`${id}.entries must be nonempty`);
    const stage = s.stage
      ? `<figure class="stage">${await picture(s.stage, s.stageAlt ?? "", h)}</figure>`
      : "";
    const panels = await Promise.all(
      entries.map(async (e, i) => {
        const at = `${id}.entries.${i}`;
        if (typeof e.title !== "string" || !e.image)
          throw Error(`${at}: title and image required`);
        const size = e.size ?? "feature";
        if (!["feature", "compact"].includes(size))
          throw Error(`${at}.size is invalid`);
        const card = e.card ?? (size === "feature" ? "stack" : "row");
        if (!["row", "stack"].includes(card)) throw Error(`${at}.card is invalid`);
        // Stacked panels carry the tag (a footprint such as 2×3) in the slot corner, row panels beside the name.
        const tag = e.tag ? `<span class="tag">${h.esc(e.tag)}</span>` : "";
        const stacked = card === "stack";
        const span = Number(e.span ?? 1);
        if (!Number.isInteger(span) || span < 1) throw Error(`${at}.span is invalid`);
        const spanStyle = span > 1 ? ` style="--span:${span}"` : "";
        return `<article class="panel ${card} ${size}"${spanStyle}><div class="slot">${stacked ? tag : ""}${await picture(e.image, e.alt ?? e.title, h)}</div><div class="body"><div class="name"><h2>${h.rich(e.title)}</h2>${stacked ? "" : tag}</div><p>${h.rich(e.description)}</p>${chips(e.chips, `${at}.chips`, h)}</div></article>`;
      }),
    );
    const stageHeight = s.stageHeight
      ? ` style="--stage-height:${h.esc(s.stageHeight)}"`
      : "";
    return `<section class="card showcase"${stageHeight}>${header(s, h)}${stage}<div class="grid" style="--columns:${Number(s.columns ?? 2)}">${panels.join("")}</div>${s.note ? `<footer>${h.rich(s.note)}</footer>` : ""}</section>`;
  },

  async banner(s, id, h) {
    if (typeof s.title !== "string" || !s.image)
      throw Error(`${id}: title and image required`);
    const code = s.code
      ? `<figure class="code"><figcaption>${h.esc(s.code.title ?? "")}</figcaption><pre>${lua(list(s.code.lines, `${id}.code.lines`).join("\n"), h.esc)}</pre></figure>`
      : "";
    return `<section class="card banner${code ? " with-code" : ""}"><div class="art" style="--art:${h.esc(s.imageSize ?? "380px")}">${await picture(s.image, s.alt ?? s.title, h, s.pixelated ? "pixelated" : "")}</div><div class="copy"><h1>${h.rich(s.title)}</h1>${s.description ? `<p class="lede">${h.rich(s.description)}</p>` : ""}${chips(s.chips, `${id}.chips`, h)}</div>${code}</section>`;
  },
};
