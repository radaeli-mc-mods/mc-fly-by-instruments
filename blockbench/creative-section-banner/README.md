# Faixa de seção da aba criativa — fonte visual (v1, 2026-12-17)

Faixa que abre cada seção da aba criativa do mod (Sensores, Mesa e Fiação, Instrumentos de Voo, Alertas, Controles).
A receita está no [guia visual, §12](../../docs/visual-design-guide.md). Arte original na paleta do guia: nada é
copiado do Create nem do Simulated.

![Quadros 0 a 7, de cima para baixo](preview.png)

- **Tamanho:** 162×18, uma linha de 9 slots, com 8 quadros empilhados (162×144). Na GUI, 1 px da textura é 1 px.
- **Desenho:**
  - moldura de ferro industrial de 2 px, com filete de latão por dentro;
  - duas tábuas de madeira escura com juntas fora da placa de título;
  - placa de título escura com 116 px úteis;
  - rebites de latão nos cantos.
- **Animação:** o quadro 0 é o repouso. Com o mouse sobre a faixa, os quadros 1 a 7 levam um brilho de latão da
  esquerda para a direita, a 3 ticks por quadro.
- **Título:** não está na textura. `CreativeTabBanners` o escreve em pergaminho com contorno escuro, a partir de
  `itemGroup.aeronautics_fly_by_instruments.section.<id>`.

## Gerar

```powershell
node blockbench/creative-section-banner/create-banner.mjs
```

Escreve `textures/gui/creative_section_banner.png` e `preview.png`. Não é modelo: é uma textura de GUI. O script é a
fonte, e não há `.bbmodel`.
