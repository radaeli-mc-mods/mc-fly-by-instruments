# Media kit

Gera o hero e as vitrines da página do mod (`docs/gallery/media-kit/`) a partir dos modelos do próprio repositório, com o tema padrão dos mods Radaeli (skill `mod-branding`, derivado do Create: Horns & Whistles). Não roda o jogo nem altera o mod.

## Pré-requisitos

- Node 22 ou mais novo no `PATH`.
- O motor [`mc-mods-media-kit`](https://github.com/radaeli-mc-mods/mc-mods-media-kit) clonado ao lado deste repositório (`../mc-mods-media-kit/` ou `../media-kit/`) ou em `MEDIA_KIT_HOME`, com `npm ci` e `npx playwright install chromium` executados nele.

O mod não tem `node_modules` próprio: as dependências vêm do motor.

## Comandos

Na raiz do repositório:

```sh
node tools/media-kit/cli.mjs prepare-assets   # renders 1024x1024 + provenance.json
node tools/media-kit/cli.mjs render --all     # PNGs + preview.html
node tools/media-kit/verify.mjs               # critérios de aceite
```

Em máquina sem GPU, use `MEDIA_KIT_GL=swiftshader`.

## Arquivos

| Caminho | Conteúdo |
| --- | --- |
| `tools/media-kit/manifests/media-kit.json` | Textos curtos, lineup do hero, vitrines e receitas dos renders |
| `tools/media-kit/theme/` | Tema padrão (cópia da skill `mod-branding`); não edite só neste mod |
| `tools/media-kit/assets/title.png` | Arte do título do mod, ~1400 px de largura, fundo transparente |
| `tools/media-kit/assets/renders/` | Renders transparentes e proveniência |
| `docs/gallery/media-kit/` | `hero.png`, uma PNG por vitrine e `preview.html` |
| `tools/media-kit/scenes/Snapshot.java` | Exporta as telas reais (Attitude, Altimeter, VSI, Turn Coordinator, Navigation Display) num voo simulado único: rumo 352°, curva padrão à direita, subindo para `HOME` |
| `tools/media-kit/scenes/render-scenes.mjs` | Instrumentos na Modular Table de chão, o FMS, o Gauge de ponteiro e o cockpit do hero (três mesas num Table Holder); usa `blockbench/_tools/render-scene.mjs` |

As cenas precisam de `javac`/`java` 21 no `PATH`. Os instrumentos usam o item como `backdrop` do card.

Depois de mudar um modelo, uma textura ou um texto do manifesto, rode os três comandos e versione o resultado.
