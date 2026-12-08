# Copycat Modular Table — fonte visual (v0.5.0-beta.6, vazia no copycat base do Create)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seções 9.1 (espessura) e 9.3 (CTM
compacto). Plano: [v0.5, beta 6, seção 2](../../docs/v0.5-implementation-plan.md). Referências: os copycats do
Create (`create:block/copycat_base`, `copycat_base/panel.json`), a mesa copycat do Aeroworks (`DeskSkinModel`, jar em
`reference/`) e a [base da mesa](../modular-table-base/README.md).

Abra `copycat_modular_table.bbmodel` no Blockbench (Java Block/Item, 1.21.1, *Box UV* desligado, resolução 32×32,
texturas de 16 px com UVs dobradas). Modelado voltado para cima; o blockstate gira para chão, parede e teto. A textura
é a do Create, lida da cópia local `reference/create-textures/copycat_base.png` (fora do git).

![Vazia: mesa sozinha (item) e um L de cinco mesas unidas](preview.png)
![O mesmo L com aro = industrial iron block e tampo = stripped oak; a mesa sozinha só com aro](preview-materials.png)

`preview-top.png` mostra o L de cima. Nas prévias o miolo transparente do copycat base aparece branco.

> **Estado:** 2026-12-08: render do material conferido no jogo; o visual vazio no copycat base do Create e as
> laterais em duas faixas ainda não foram conferidos no jogo. `render-preview.mjs` simula o contrato abaixo.

## Identidade

- **Mesma geometria da base:** `[0,0,0]–[16,4,16]` (`PanelCoordinates.SURFACE = 4`), o Wire Connector `SLIM`
  continua encaixando na borda.
- **Visual vazio = o copycat base do Create**, de verdade: `create:block/copycat_base` referenciado por id (nunca
  copiado), `render_type: cutout`, miolo vazado como em todo copycat do Create, do Copycats+ e do Aeroworks. Decisão
  do autor em 2026-12-08, revogando o "copycat base opaco" anterior (guia §9).
- **Duas faixas de 2 px**, como o `copycat_base/panel.json` do Create monta uma peça fina: a faixa junto da frente
  mostra a borda de cima da textura (linhas 0–2), a faixa junto do fundo a borda de baixo (14–16). Assim a moldura
  do copycat (ou de um material emoldurado, como os casings) contorna a laje.
- **Sem PNG próprio:** a mesa não tem textura nossa; com material, tudo vem do bloco do material.

## Contrato com o código: partição da face (CopycatTableModel)

Modelo estático `copycat_modular_table.json`, FACING = UP, todo em `create:block/copycat_base`: `back_band`
`y 0–2` (laterais UV `[0,14,16,16]`, `down` `[0,0,16,16]` com `cullface: down`) e `front_band` `y 2–4`
(laterais UV `[0,0,16,2]`, `up` `[0,0,16,16]`). O blockstate só gira esse modelo, então o modelo dinâmico recebe os
quads já girados e classifica pela direção: `quad.getDirection() == facing` é a **frente**, `== facing.getOpposite()`
é o **fundo**, as outras quatro são **laterais**.

**Frente** — 9 regiões. Coordenadas da face em UV da frente (u = x e v = z em FACING = UP, 0–16; é o mesmo espaço
dos quartos de `ModularTableModels.split`): o vizinho de cada borda é a direção de mundo de −u, +u, −v, +v,
obtida dos cantos do quad como em `split` (vale para todas as rotações):

| Região | Caixa UV `[u0,v0,u1,v1]` | Volume (FACING = UP) | Material |
| --- | --- | --- | --- |
| centro | `[2,2,14,14]` | `x 2–14, z 2–14, y = 4` | **TOP** sempre |
| tira −v (norte em UP) | `[2,0,14,2]` | `x 2–14, z 0–2` | TOP se `joined(−v)`, senão **RIM** |
| tira +v (sul) | `[2,14,14,16]` | `x 2–14, z 14–16` | TOP se `joined(+v)`, senão RIM |
| tira −u (oeste) | `[0,2,2,14]` | `x 0–2, z 2–14` | TOP se `joined(−u)`, senão RIM |
| tira +u (leste) | `[14,2,16,14]` | `x 14–16, z 2–14` | TOP se `joined(+u)`, senão RIM |
| canto −u−v | `[0,0,2,2]` | `x 0–2, z 0–2` | TOP só se `joined(−u) && joined(−v) && joined(−u−v)`; senão RIM |
| canto +u−v | `[14,0,16,2]` | `x 14–16, z 0–2` | TOP só se `+u`, `−v` e a diagonal `+u−v` |
| canto −u+v | `[0,14,2,16]` | `x 0–2, z 14–16` | TOP só se `−u`, `+v` e a diagonal `−u+v` |
| canto +u+v | `[14,14,16,16]` | `x 14–16, z 14–16` | TOP só se `+u`, `+v` e a diagonal `+u+v` |

`joined` = `TableConnections.joined(mask, …)`, com o mesmo `mask` da base (mesas normais e copycat se unem se o
`FACING` for igual). Isso reproduz os cinco estados de `TableConnections.tile` por quarto: o aro da base também tem
2 px (contorno + bisel), sem arremate nas pontas, e o canto côncavo (`INNER`) é exatamente o quadrado 2×2 de aro
que sobra quando as duas bordas se unem e a diagonal falta.

**Laterais** (duas faixas `16×2`): somem quando há mesa unida naquela direção (como na base); senão, RIM. **Fundo:**
RIM inteiro.

**Como amostrar.** Cada parte tem um **doador**: o bloco do material, ou o bloco `create:copycat_base` quando a parte
está vazia (como o `CopycatModel` do Create e o `DeskSkinModel` do Aeroworks). Cada região é um sub-quad do quad
estático, e a UV vem do quad do doador na mesma direção de mundo, no mesmo ponto do plano do cubo cheio:

- frente: o tampo de carvalho na região `[2,2,14,14]` usa `[2,2,14,14]` do sprite de carvalho, e assim emenda com o
  vizinho; uma mesa vazia mostra o copycat base inteiro na frente;
- laterais: a faixa de trás amostra o cubo onde está (`y 0–2`, linhas 14–16); a da frente é amostrada `12/16` mais
  para a frente (`y 14–16` do cubo, linhas 0–2), o mesmo deslocamento do painel copycat do Create;
- **texturas conectadas:** o model data de cada material é calculado contra `CopycatMaterialView`, um mundo em que a
  própria mesa e as mesas unidas cuja mesma parte usa o mesmo material aparecem como esse material e o resto como
  ar. Casings do Create e vidros conectados emendam entre mesas unidas, e nunca com um bloco solto ao lado;
- **emissivo:** material com `emissiveRendering` (glowstone, sea lantern) sai com brilho máximo.

Tint: os quads de cada parte herdam o `tintIndex` do quad do material, separado por faixa de RIM e TOP como no plano
§2.3; o copycat base não tem tint.

## Exportação

```powershell
node blockbench/copycat-modular-table/create-base-model.mjs   # só enquanto não houver refino
node blockbench/copycat-modular-table/export-assets.mjs
node blockbench/copycat-modular-table/render-preview.mjs
```

O export grava `models/block/copycat_modular_table.json` (`cutout`, com `cullface: down` no fundo, como a base),
`blockstates/copycat_modular_table.json` (a mesma estrutura de `modular_table_base.json`: seis `facing`) e
`models/item/copycat_modular_table.json`. Não há PNG próprio. `render-preview.mjs`
porta a tabela acima (`copycatTable`) e serve de referência executável para o modelo Java.

Mudou a geometria? Ela precisa continuar igual à de `modular_table_base` (`CopycatModularTableAssetsTest` compara
os dois). Mudou a partição? Atualize este README, `render-preview.mjs` e o teste.

## Pendente

- Conferência do `.bbmodel` aberto no Blockbench.
- Luz: a mesa não emite a luz de um material luminoso (só o brilho visual); o Aeroworks faz as duas coisas.
- Validação no jogo: mesa vazia, com aro e tampo de blocos variados (opacos, cutout, translúcidos, tingidos), unida a
  mesas copycat e normais, em chão, parede e teto e em sublevel.
- Mesa normal unida a uma copycat: cada uma desenha o próprio aro/tampo; a emenda entre o latão da base e o
  material da copycat é esperada (não há aro na junta, como entre duas mesas normais).
