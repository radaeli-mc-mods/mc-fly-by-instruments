# EICAS Modular — plano técnico (v0.6.0-beta.6)

**Estado:** implementado (2026-12-17); documentação de uso em [eicas.md](eicas.md). Validação em jogo pendente. Base: fase `beta.6` do
[plano da v0.6](v0.6-implementation-plan.md#fase-v060-beta6--eicas-modular), o `Gauge Module`
(`systems/GaugeModuleLogic`, amostragem em `ModularTableBlockEntity.sampleGauges`) e o `Navigation Display`
(payload próprio, layout puro e testável).

## 1. Resumo

O EICAS é uma tela de sistemas montada com módulos `1×1` (`EICAS Screen Tile`) que se fundem em retângulos dentro do
painel, como as *Display Boards* do Create. O tile mestre (canto superior esquerdo) guarda um layout de **widgets**
em **páginas**; o servidor lê as mesmas fontes que o `Gauge Module` já lê (`SystemSources.gather`) e envia ao cliente
só o que a página visível usa.

| Item | Valor |
| :--- | :--- |
| Módulo | `EICAS Screen Tile` 1×1 (`eicas_tile`) |
| Item | `eicas_screen_tile` |
| Fontes de dados | `SystemSources` da rede de cabos do painel (Speedometer, Stressometer, System Probe) + `SystemAlerts` |
| Sensor novo | nenhum |
| Código novo | `systems/eicas/` (dados, fusão, widgets, leituras), `client/Eicas*` (layout, renderer, editor) |
| Protocolo de rede | `NetworkProtocol.VERSION` 11 → 12 |
| Config de servidor | `eicasMaxScreenCells` (6), `eicasMaxPages` (6), `eicasMaxWidgetsPerPage` (32) |

### Divergências do plano da v0.6 (decidir antes de começar)

1. **Quem desenha a tela fundida.** O plano diz ao mesmo tempo "tiles escravos só desenham sua parte" e "um único BER
   do tile mestre cobrindo o retângulo inteiro". Proposta: **só o mestre desenha** a tela fundida (carcaça e
   conteúdo); as outras mesas não desenham nada nas células fundidas. Um layout por tela, sem costura nem recorte
   entre mesas. Custo: o `getRenderBoundingBox` da mesa mestre cresce até o fim da tela (até 3 mesas; §6.4).
2. **Carcaça da tela fundida gerada por código.** Uma tela de N células mede `16N/3` unidades, que não é inteiro, e o
   guia (§9.2) pede folga de 1 unidade entre módulos. Tiles 1×1 lado a lado deixariam frestas de 1,33 entre as
   lentes. Proposta: o tile sozinho é um modelo do Blockbench; a tela fundida é uma **carcaça 9-slice montada pelo
   renderer** com texturas do Blockbench (1 texel = 1 unidade, coordenadas inteiras dentro da carcaça; §7.2). É a
   mesma técnica de quads do `CopycatQuadMath`. Diverge do "JSON é export do `.bbmodel`" para essa peça; vale
   registrar no guia como regra de "módulo de tamanho variável".
3. **Montagem na mesa de chão.** Os displays grandes ficam de pé em cunha na mesa de chão. Uma cunha de tamanho
   variável não fecha com a fusão em 2D. Proposta: **placa em todas as montagens** (2 unidades de altura); na mesa de
   chão, o jogador inclina o painel pelo `Table Holder` articulado (beta.2). Cunha fica para depois, se o jogo pedir.
4. **Destaque em mundo das fontes.** O plano cita "o padrão de destaque de fontes da v0.5", que não existe no código
   (há o `WiringView`, que desenha a rede). Proposta: `EicasSourceHighlight` novo sobre o `WiringViewRenderTypes`
   (contorno do bloco da fonte ao passar o mouse na lista do editor).
5. **Severidade do Speedometer.** `SystemSource.speed` sai sempre com severidade 0. Para widgets de RPM terem faixa
   âmbar/vermelha, o widget precisa de faixas próprias (`Ranges.CUSTOM`, §4.3). As fontes com severidade própria
   (probe, stress) continuam com `Ranges.SOURCE` como padrão.
6. **Fontes `ITEMS`** (System Probe em inventário, commit `12eaf75`): entram como qualquer fonte (barra, leitura em
   slots) e **geram alerta Systems** (decisão de 2026-12-17). O `12eaf75` não ligava a severidade do probe a um canal;
   corrigido em 2026-12-17 com o canal `low_items` em `SystemAlertChannel` (inibição, Lua, lâmpadas e chime de
   Master Caution vêm de graça, porque todos percorrem o enum).

**Decisões de 2026-12-17:** divergências 1–5 aceitas como propostas; 6 revista acima. **Alertas são só do Avionics
Computer:** o EICAS nunca avalia alertas por conta própria. Sem computador na rede, não há alertas: a CAS List mostra
`NO COMPUTER` (bandeira, nunca lista vazia que pareça "tudo normal"), o auto-page não age e não há reconhecimento.
Barras e leituras continuam funcionando, porque são leituras das fontes, não alertas.

## 2. O que já existe

| Peça | Onde | Uso no EICAS |
| :--- | :--- | :--- |
| Grade 3×3 por mesa, módulo no canto superior esquerdo | `PanelGrid`, `PanelGrid.Module` | tile é um `Module` 1×1 comum (`type = "eicas_tile"`) |
| Painel de mesas unidas, quadro do painel | `TablePanel.of`, `modules()`, `originColumn/Row`, `version(level)` | fusão em coordenadas do painel, cache pela versão |
| Fontes Systems relativas à mesa | `ModularTableBlockEntity.gaugeSources(ServerLevel)` | mesmas fontes; chaves relativas à mesa mestre |
| Chaves de fonte (`probe:Label`, `stress:x,y,z`, `speed:x,y,z`) | `GaugeModuleLogic.key/validKey/options/display` | mesma chave por widget |
| Soma de probes com o mesmo rótulo | `GaugeModuleLogic.probe` | mesma regra no `Readout` e na `Bar` |
| Alertas Systems com rótulo | `SystemAlerts.evaluate` → `Alert(id, label, channel, severity)` | CAS List |
| Estado no computador (com inibição) | `AvionicsComputerBlockEntity.systemEvaluation()` | única fonte de alertas da CAS e do auto-page; sem computador, sem alertas |
| Reconhecimento | `PanelInputActions` `SILENCE_PANEL`, lâmpada acesa clicada | ack da CAS (§5.4) |
| Ações de Pushbutton/Dial | `PanelInputData.ButtonAction` / `DialAction` | `EICAS_PAGE` novo nos dois |
| Rotação por Wrench | `ModuleRotation`, `SetModuleRotationPayload` | orientação da tela (§3.4) |
| Variantes visuais | `ModuleVariants`, `ModuleVariantModels`, picker | moldura da tela |
| Displays dia/noite, fonte 5×7, passe sem luz | `AttitudeDisplayLayout`, `DisplayRenderTypes`, `DisplayPass` | `EicasDisplayLayout` |
| Tema das telas | `FbiTheme` (R-UI Lib) | editor |

## 3. Tile e fusão

### 3.1 Registro do módulo (pontos de contato, mesmo caminho do Turn Coordinator)

`PanelCoordinates.EICAS_TILE` + `isEicasTile`; item em `ModBlocks`; drop em `ModularTableBaseBlock`; `ItemTooltips`;
`CreativeTabSections` (seção Systems, ao lado do Gauge); `ModuleVariants` (`STANDARD`, `BRASS`, `ANDESITE`);
`ModuleVariantModels`, `ModuleVariantPreview(Spec)`; `ModularTableRenderer` (caso novo); limpeza em
`removeModuleInternal`; NBT em `saveAdditional`/`loadAdditional` (§4.4); receita; lang; tooltip Create.

### 3.2 Algoritmo de fusão (`systems/eicas/EicasFusion`, puro)

Entrada: as células ocupadas por tiles no quadro do painel (`TablePanel.modules()` filtrado), com a variante de cada
uma, e o tamanho máximo `M` (`eicasMaxScreenCells`). Saída: `List<Screen(column, row, width, height, variant)>`.

1. Ordena as células por `(row, column)`.
2. Para cada célula ainda livre, ela é a âncora de uma tela nova. Para cada largura `w = 1..M` em que as células
   `(column .. column+w-1, row)` são tiles livres da mesma variante, mede a altura máxima `h ≤ M` em que todas as
   linhas de largura `w` também são. Fica o `(w, h)` de **maior área**; empate → maior largura.
3. Marca as `w×h` células como usadas e segue.

Determinístico, `O(cells · M²)`, independe da ordem das mesas. Formas em L viram duas telas; um tile de variante
diferente separa telas (é o jeito do jogador dividir duas telas encostadas). A fusão atravessa mesas unidas porque
trabalha no quadro do painel.

**Cache:** `EicasFusion.of(TablePanel)` guarda o resultado por `(leader, TablePanel.version(level))`; é recalculado no
servidor e no cliente com a mesma função, então a fusão **não é salva** nem enviada.

### 3.3 Mestre, dados e refluxo

- **Mestre** = tile da âncora (canto superior esquerdo do retângulo). O `EicasScreenData` vive na mesa dona desse
  tile, em `Map<Integer, EicasScreenData> eicasScreens` por `cellKey`, como `navModules`.
- **Dados dormentes:** o layout fica na célula onde foi criado. Se a tela cresce e o tile deixa de ser âncora, os dados
  dele ficam guardados e ignorados; voltam se a tela se dividir de novo. Nada se apaga por refluxo.
- **Troca de mestre** (`EicasFusion.diff(antes, depois)`, rodado no servidor depois de colocar, remover ou girar um
  tile ou unir/separar mesas): para cada tela nova cujo mestre não tem dados, herda os dados da tela antiga que mais
  células tinha em comum. As chaves `stress:`/`speed:` são **rebaseadas** pelo deslocamento entre as mesas
  (`EicasScreenData.rebased(dx, dy, dz)`), porque são relativas à mesa.
- **Fusão de duas telas com dados:** fica o layout do novo mestre; se ele não tiver, o da tela de maior área. O outro
  fica dormente no seu tile.
- **Quebrar o tile mestre:** o item cai com o layout num data component (`eicas_layout`), como a prancheta do Create.
  Colocar esse item como âncora de uma tela sem dados aplica o layout. Tiles comuns caem sem dados.
- **Widgets fora do tamanho atual:** ficam no layout com a posição original; o render e o payload os ignoram
  (`EicasLayout.visible(widget, slotsW, slotsH)`). O editor os mostra numa faixa "ocultos".

### 3.4 Orientação

O "alto" da tela é a borda de linha 0 do painel (como o FMS: Z baixo = topo). Na mesa de chão, a tela nasce girada pela
direção em que o jogador olhava ao colocar o mestre (`Module.view`, mesma regra do `attitudeTurn`). O Wrench em
qualquer tile da tela gira a **rotação do mestre** (`ModuleRotation`, quartos de volta); a 90°/270° a grade de slots
troca largura e altura, e widgets que não cabem ficam ocultos, não apagados.

## 4. Layout por widgets

### 4.1 Grade de slots

Cada célula da tela tem 2×2 slots: uma tela `W×H` células tem `2W × 2H` slots (máximo 12×12 em 6×6). Widgets ocupam
retângulos inteiros de slots e não se sobrepõem (`EicasLayout.collides`).

### 4.2 Catálogo (`systems/eicas/EicasWidgetType`, enum com metadados)

| Tipo (`id`) | Mín. | Máx. fontes | Configuração além de rótulo e faixas |
| :--- | :--- | :--- | :--- |
| `bar` | 1×1 | 1 | vertical / horizontal; mostrar valor |
| `arc` | 2×2 | 1 | escala (ratio 0–1 ou 0–1,25 para stress); valor no centro |
| `readout` | 1×1 | 1 | unidade de exibição (§4.3); casas decimais 0–2 |
| `bar_group` | 2×1 | 8 | rótulo por barra (curto, ≤ 4); orientação |
| `cas` | 2×2 | — (alertas) | incluir GPWS; linhas visíveis = altura |
| `label` | 1×1 | — | texto (≤ 12), alinhamento; `divider` é um `label` vazio com linha |

O enum guarda `minW/minH`, `maxSources` e o padrão de tamanho do arraste na paleta. Registro fechado na beta.6
(sem API para addons); o `id` em string deixa o NBT aberto para tipos futuros, e tipo desconhecido carrega como
oculto, não apagado.

### 4.3 Fontes, unidades e faixas

- **Fonte:** chave do `GaugeModuleLogic` (`""` = automático não existe aqui: widget novo nasce sem fonte, `INOP`).
- **Leitura** (`EicasReading`, generaliza o `GaugeModuleLogic.Display`): `status`, `kind`, `label`, `ratio`,
  `value`, `capacity`, `unit`, `severity`. O `GaugeModuleLogic.display` passa a delegar para
  `SystemReadings.resolve(key, sources)` e deriva o `Display` dele, para Gauge e EICAS lerem igual.
- **Unidade de exibição:** `auto` (a da fonte: `su`, `rpm`, `mB`, `FE`, itens), `%`, e conversões por tipo
  (`B` para mB ÷ 1000; `kFE`). Só formatação no cliente.
- **Faixas** (`EicasRanges`): `SOURCE` (padrão; usa `severity` da fonte, que no probe vem do `SystemProbeConfig`) ou
  `CUSTOM` (`caution%`, `warning%`, `inverted`, mesmo contrato do `SystemProbeConfig.severity`). Speedometer usa
  `CUSTOM` como padrão (§1, divergência 5).
- **Fonte ausente:** widget em `INOP` com a configuração intacta. Volta sozinho quando a chave reaparece: probe pelo
  rótulo, gauges do Create pela posição relativa (já é o comportamento do `GaugeModuleLogic.display`).

### 4.4 Dados e NBT (`systems/eicas/EicasScreenData`)

```
EicasScreenData { int version=1; int revision; List<Page> pages (1..eicasMaxPages); int activePage;
                  boolean autoPage; DisplayMode mode (AUTO/DAY/NIGHT) }
Page   { String name (≤ 6, ex. "ENG"); List<Widget> widgets (≤ eicasMaxWidgetsPerPage) }
Widget { String type; int x, y, w, h; List<String> sources; String label; String unit; int decimals;
         boolean vertical; EicasRanges ranges; boolean includeGpws; String text; List<String> subLabels }
```

- NBT: `EicasScreens` → lista de `{Cell, Data}` na mesa. `version` para migração futura; `revision` cresce a cada
  edição (sincroniza o cliente, §6.2).
- `load` tolera e descarta: campos fora de limite, chaves inválidas (`GaugeModuleLogic.validKey`), páginas além do
  máximo. Widgets sobrepostos ao carregar: o segundo vira oculto.
- `validate(limits)` é o mesmo código para o NBT, o payload de edição e o `setEicasLayout` do Lua.

## 5. Páginas, auto-page e CAS

### 5.1 Páginas

Até 6. Troca por: clique no cabeçalho da tela (abas desenhadas na faixa de cima, só com 2+ páginas e altura ≥ 2
células; em telas baixas, indicador `1/3` no canto), `ButtonAction.EICAS_PAGE` (próxima página em todas as telas do
painel), `DialAction.EICAS_PAGE` (posição = página, mesma regra do `ND_RANGE`), Lua.

### 5.2 Auto-page

Liga/desliga por tela. Na **transição** de um alerta para ativo (id novo em `SystemAlerts.Evaluation.alerts()`), a
tela vai para a página de menor índice que tem um widget com a fonte desse alerta (`probe:Label` ou o stress que
originou `overstress`); se nenhuma tiver, para a página com uma `cas`. Só na transição: o piloto pode voltar à página
anterior com o alerta ainda ativo. Sem Avionics Computer na rede, não há alertas e o auto-page não age.

### 5.3 CAS List

- Fonte: **só** o `systemEvaluation()` do Avionics Computer da rede (respeita inibição). O EICAS não chama
  `SystemAlerts.evaluate`. Sem computador: bandeira `NO COMPUTER` no lugar da lista.
- Mensagens: `overstress` → `OVERSTRESS`; probe → `<RÓTULO> LOW` (fluido, energia e itens, com `low_items`); com `includeGpws`, canais GPWS
  ativos no topo (`PULL UP`, `TERRAIN`, …) em vermelho. Ordem: severidade, depois a ordem do `SystemAlerts`.
- Cores: warning vermelho, caution âmbar (§6 do guia). Mais mensagens que linhas → última linha `+N`.

### 5.4 Reconhecimento

`SystemAlertLatch` no Avionics Computer (só nele; sem computador não há o que reconhecer): conjunto de ids reconhecidos.
Mensagem nova = vídeo invertido piscando; reconhecida = texto fixo. `SILENCE_PANEL` (e clicar lâmpada acesa) marca
todas as atuais como reconhecidas; um id que some sai do conjunto, então se voltar é novo de novo. Não persiste em
NBT. O chime de Master Caution do `CalloutEngine` já dispara no alerta novo, sem mudança.

## 6. Rede, servidor e render

### 6.1 Amostragem no servidor

`ModularTableBlockEntity.sampleEicas(ServerLevel, now)` no tick, só em mesas com mestre de tela, no intervalo
`sensorScanIntervalTicks` (5 ticks = 4 Hz no padrão):

1. Fontes: **uma** coleta por mesa e por tick, compartilhada com `sampleGauges` (extrair `systemSources(now)` com
   cache de tick).
2. Para cada tela: resolve as chaves da **página ativa** em `EicasReading`; para o auto-page, só as severidades das
   chaves de todas as páginas (barato: a lista de fontes já está em memória).
3. Compara com o último enviado (`differsVisibly`: ratio ≥ 0,01, valor formatado, status, severidade, CAS e acks).
   Envia se mudou; repete a cada 40 ticks (heartbeat, para quem chegou depois).

### 6.2 Payloads (`network/EicasNetwork`)

| Payload | Direção | Conteúdo | Quando |
| :--- | :--- | :--- | :--- |
| `EicasReadingsPayload` | S→C | pos da mesa, célula do mestre, revisão do layout, página ativa, leituras da página (índice no layout + campos compactos), CAS (texto, severidade, ack) | mudança, ≤ 4 Hz, heartbeat 40 ticks; jogadores que acompanham o chunk |
| `EicasLayoutPayload` | S→C | layout completo (NBT) + revisão | resposta ao pedido abaixo |
| `EicasLayoutRequestPayload` | C→S | pos, célula, revisão em cache | cliente vê revisão nova nas leituras; limitado a 1/s por tela |
| `EicasScreenPayload` | S→C | layout, tamanho em slots, opções de fonte (`GaugeModuleLogic.options`), token de instalação | abrir o editor |
| `EicasEditPayload` | C→S | pos, célula, token, layout completo | "Aplicar" no editor; `validate` no servidor, alcance e token conferidos |
| `EicasActionPayload` | C→S | página, auto-page, modo dia/noite | cabeçalho da tela, botões rápidos |

O layout **não** vai no update tag da mesa: o `syncClient` dos gauges reenviaria todos os layouts a cada mudança de
barra. O update tag leva só `revision` por tela; o cliente pede o layout quando ela muda.

### 6.3 Cliente

- `EicasClient`: cache por `(pos, célula)` de layout + últimas leituras; descarta ao sair do chunk.
- `EicasDisplayLayout` (puro, testável, no molde do `NavDisplayLayout`): recebe tamanho em slots, layout, leituras e
  `night`, devolve primitivas (retângulos, arcos, texto 5×7). Cores do tema dos displays: lente `#9FB0E8` de dia e
  ardósia `#464C5F` à noite com troca de marcas no meio, painéis `#20232A`, bezel `#13161D`, latão `#E4B763` para o
  ponteiro, âmbar e vermelho só para caution e warning. `Auto / Day / Night` como o Attitude.
- **Densidade:** 12 DP por unidade de modelo (a do altímetro 1×1). Cada slot é `lente / (2W)` de largura; textos em
  0,5 / 0,75 / 1 DP da fonte 5×7. Uma tela 1×1 (lente 4×4 = 48 DP) cabe 4 leituras curtas.
- `EicasScreenRenderer`: chamado pelo `ModularTableRenderer` só no tile mestre; desenha a carcaça 9-slice (§7.2) e o
  display no passe do `DisplayRenderTypes`, já no quadro inclinado do painel (`PanelTiltFrame`), como os outros
  módulos.

### 6.4 Culling

`ModularTableRenderer.getRenderBoundingBox` passa a incluir o retângulo das telas cujo mestre está nesta mesa (até
`6` células = até 3 mesas a partir da âncora). Com o painel inclinado, o mesmo canto-a-canto que já existe, aplicado
ao retângulo.

### 6.5 Limites (config de servidor, `ModConfig`)

`eicasMaxScreenCells` (1–6, padrão 6) por lado; `eicasMaxPages` (1–6, padrão 6); `eicasMaxWidgetsPerPage` (1–64,
padrão 32). Telas além do máximo são divididas pela própria fusão; o `validate` rejeita layouts acima dos limites.

## 7. Editor (`client/EicasEditorScreen`)

- **Abrir:** `Sneak + R-Click` em qualquer tile da tela (o servidor resolve o mestre e envia `EicasScreenPayload`).
- **Partes:** abas de página no alto (renomear, adicionar, remover, reordenar); canvas no tamanho real em slots, à
  esquerda a paleta, à direita as propriedades; faixa "ocultos" embaixo quando houver.
- **Paleta:** cada widget aparece como miniatura desenhada pelo próprio `EicasDisplayLayout` com dados de exemplo
  (`EicasDisplayMock`), sem textura de GUI nova.
- **Interação:** arrastar da paleta para o canvas; mover; alças nos cantos para redimensionar respeitando o mínimo do
  tipo; colisão recusa a posição (contorno vermelho); `Delete` remove; desfazer de 1 nível.
- **Propriedades:** fonte(s) numa lista com rótulo, tipo e posição relativa; faixas; unidade; rótulo; orientação.
  Passar o mouse numa fonte liga o `EicasSourceHighlight` (contorno do bloco em mundo).
- **Presets** (`EicasPresets`, puros, testáveis): `Engines` (uma `arc` por Stressometer/Speedometer + `cas`),
  `Fuel` (`bar_group` dos probes de fluido + `readout` do total), `Electrical` (probes de energia), `Auto` (uma
  página por grupo com fontes). Respeitam o tamanho atual e cortam o que não cabe.
- **Aplicar:** envia o layout inteiro; o servidor responde com o layout aceito ou com a recusa (motivo na tela).

## 8. CC: Tweaked (`TablePeripheral`)

| Função / evento | Retorno / efeito |
| :--- | :--- |
| `getEicasScreens()` | lista de `{column, row, width, height, page, pages, autoPage}` no quadro do painel |
| `getEicasLayout(x, y)` | tabela com páginas e widgets (mesmos campos do NBT) |
| `setEicasLayout(x, y, layout)` | `true` ou `false, motivo`; mesmo `validate` |
| `setEicasPage(x, y, page)` | página 1-based, como o Lua |
| `getEicasReadings(x, y)` | leituras da página ativa (para scripts que espelham a tela num monitor) |
| evento `modular_table_eicas_page_changed` | `(attachment, column, row, page, cause)` com `cause` = `player`/`input`/`lua`/`auto` |

`x, y` é qualquer célula da tela. Copiar layout entre aeronaves: `setEicasLayout(getEicasLayout(...))` (as chaves de
probe valem em qualquer nave; as de Stressometer/Speedometer são posições e só valem na mesma geometria).

## 9. Testes

**Unitários** (`src/test/.../systems/eicas/`):
- `EicasFusionTest`: retângulos, L, T, linhas, desempate largura, limite `M`, variante separando, através de mesas
  unidas, `diff` de mestre com rebase das chaves.
- `EicasLayoutTest`: colisão, mínimos por tipo, limites, ocultos ao encolher e voltando ao crescer, rotação 90°.
- `EicasScreenDataTest`: NBT ida e volta, `version`, tipo desconhecido, campos inválidos, data component do item.
- `SystemReadingsTest`: paridade com o `GaugeModuleLogic.display` existente, soma de probes, faixas `CUSTOM`.
- `EicasSamplingTest`: só chaves da página ativa no payload, `differsVisibly`, heartbeat.
- `EicasAutoPageTest` e `SystemAlertLatchTest`: transição, página de menor índice, ack e reaparecimento; sem computador: bandeira `NO COMPUTER`, sem auto-page.
- `EicasPresetsTest`, `EicasDisplayLayoutTest` (primitivas dentro da lente, `INOP`, dia/noite).
- `EicasTileAssetsTest`: modelos, texturas do 9-slice, variantes.

**Game test** (`src/gametest/.../EicasGameTests`): montar uma tela `4×2` em duas mesas unidas, editar o layout por
Lua, quebrar o tile do meio (duas telas, layout intacto no mestre), recolocar (layout de volta); quebrar o mestre
(item com o layout).

**No jogo:** aeronave com 4 motores e 3 tanques numa tela `3×2` com duas páginas; `LOW FUEL` na CAS acionando o
auto-page; ack pelo Pushbutton; tela atravessando a junção de duas mesas inclinadas; desempenho com 3 telas `6×4`.

## 10. Ordem sugerida

1. `SystemReadings` + `EicasWidgetType` + `EicasScreenData` + `EicasFusion` (puros, com testes).
2. Registro do módulo, tile sozinho com modelo do Blockbench, NBT na mesa, refluxo e rebase.
3. Amostragem, payloads, `EicasClient`, `EicasDisplayLayout` com `bar`, `readout`, `label`.
4. Carcaça 9-slice e culling; variantes.
5. `arc`, `bar_group`, `cas` + latch + auto-page; ações de Pushbutton/Dial.
6. Editor, presets, destaque de fonte.
7. Lua, Ponder, docs (`docs/eicas.md`, README), receita, lang.

## 11. Itens a modelar e texturizar

Regras: guia visual §9 (módulos da mesa) e checklist §10; fonte no `.bbmodel` em `blockbench/eicas-screen-tile/`;
1 texel = 1 unidade; paleta do Create. Nenhum outro bloco ou item novo nesta fase.

| # | Peça | Onde aparece | Forma proposta | Atlas | Variantes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | **Tile sozinho** (`eicas_tile`) | tela de 1 célula, em qualquer montagem | placa 4×4×2 da família do altímetro 1×1: base de metal escuro 4×4×1 + bloco de vidro 4×4×1 com aro de latão nas laterais, lente 4×4 no topo (apagada `#20232A` com reflexo de 1 px) | 16×16 | `standard`, `brass`, `andesite` (troca só a base e o aro) |
| 2 | **Carcaça fundida (9-slice)** | telas de 2+ células | placa de 2 de altura; aro de latão de 1 unidade em volta da lente; cantos com rebite de 1 px; faces laterais com a faixa da base. Peças: 4 cantos, 4 bordas (repetidas por unidade), miolo da lente (fundo apagado), lateral (repetida) | 32×32 (`eicas_frame`) | as mesmas 3, trocando a textura |
| 3 | **Item** (`eicas_screen_tile`) | inventário, mão | próprio, deitado e visto de cima (regra do §9.5): placa de ferro com aro de latão e uma tela pintada com 2 barras e 2 linhas de CAS (âmbar e vermelho em 1 px), lida como "tela de sistemas" e não como gauge | 16×16 | — |
| 4 | **Conteúdo da tela** | display aceso | não é textura: `EicasDisplayLayout` (exceção de conteúdo animado do §9.4). Pede estudo visual antes de codar | — | `Auto / Day / Night` |

**Medidas da carcaça fundida** (para o renderer e para o 9-slice): carcaça = maior par `≤ 16N/3 − 0,5` por eixo
(1 → 4, 2 → 10, 3 → 14, 4 → 20, 5 → 26, 6 → 30), igual à tabela do §9.2 estendida; lente = carcaça − 2 (aro de 1).
O tile sozinho (N = 1) é a exceção: lente de 4 com o aro só nas laterais, como o altímetro 1×1. A carcaça fica
centrada no retângulo de células; a folga até a borda (0,33 a 1) é a mesma dos outros módulos.

**Estudo visual a fazer antes da implementação** (como o `studio.html` do ND, em
`blockbench/eicas-screen-tile/proposals/`):
- 2–3 direções para a carcaça fundida (aro de latão contínuo × moldura de ferro rebitada × bezel escuro fino) vistas
  em 1×1, 3×2 e 6×4, ao lado do Attitude e do ND.
- Estilo dos widgets: `bar` (preenchimento sólido × segmentos), `arc` (estilo N1, ponteiro de latão), `readout`,
  `bar_group`, `cas` (vídeo invertido para o novo), cabeçalho de páginas; legibilidade a 1 e 2 blocos, de dia e à noite,
  com e sem shader.
- Ícone do item nas três direções.

**Pendências de design:**
- O guia ganha uma regra de "módulo de tamanho variável" (carcaça 9-slice gerada por código a partir de texturas do
  Blockbench), se a divergência 2 for aceita.
- Se o 1×1 sozinho deve ter um LED de estado (alerta na página oculta). Proposta: não; a CAS e a lâmpada já avisam.
- `industrial` como 4º acabamento: o Gauge tem, os displays não. Proposta: seguir os displays (3).
