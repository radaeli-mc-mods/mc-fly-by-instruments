// Junta mockup.js e a fonte em index.html, a página única que se abre no navegador.
// Uso: node build.mjs <pasta com @fontsource/vt323/files>
import {readFileSync as r, writeFileSync as w} from 'node:fs';
const here = new URL('.', import.meta.url), dir = process.argv[2];
const font = s => r(`${dir}/vt323-${s}-400-normal.woff2`).toString('base64');
const page = r(new URL('index.src.html', here), 'utf8')
  .replace('@@FONT@@', () => font('latin')).replace('@@FONTX@@', () => font('latin-ext'))
  .replace('@@JS@@', () => r(new URL('mockup.js', here), 'utf8'));
w(new URL('index.html', here), page);
