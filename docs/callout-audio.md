# Áudio dos callouts (Aural Warning Module)

O `Aural Warning Module` fala por meio de **um `SoundEvent` por callout**. Hoje
cada evento aponta para um som vanilla provisório (`"type": "event"` em
`sounds.json`, como o Buzzer), então o mod roda sem nenhum OGG. Esta página diz
exatamente o que gravar, onde colocar e como trocar o provisório pelo arquivo
real.

Lógica de fala, prioridades e configuração do módulo:
[modular-table.md](modular-table.md#aural-warning-module) e
[avionics-computer.md](avionics-computer.md#callouts-de-voz).

## Arquivos esperados

Caminho de cada arquivo:
`src/main/resources/assets/aeronautics_fly_by_instruments/sounds/callout/<id>.ogg`

| `<id>` (arquivo e evento `callout.<id>`) | Texto falado | Duração atual em `CalloutDurations` |
| --- | --- | --- |
| `pull_up` | "PULL UP" | 16 ticks (0,80 s) |
| `terrain` | "TERRAIN" | 17 ticks (0,85 s) |
| `terrain_terrain` | "TERRAIN, TERRAIN" | 36 ticks (1,80 s) |
| `too_low_terrain` | "TOO LOW, TERRAIN" | 36 ticks (1,80 s) |
| `sink_rate` | "SINK RATE" | 19 ticks (0,95 s) |
| `dont_sink` | "DON'T SINK" | 27 ticks (1,35 s) |
| `bank_angle` | "BANK ANGLE" | 18 ticks (0,90 s) |
| `bank_angle_bank_angle` | "BANK ANGLE, BANK ANGLE" | 44 ticks (2,20 s) |
| `approaching_minimums` | "APPROACHING MINIMUMS" | 35 ticks (1,75 s) |
| `minimums` | "MINIMUMS" | 20 ticks (1,00 s) |
| `altitude_100` | "ONE HUNDRED" | 21 ticks (1,05 s) |
| `altitude_50` | "FIFTY" | 14 ticks (0,70 s) |
| `altitude_40` | "FORTY" | 13 ticks (0,65 s) |
| `altitude_30` | "THIRTY" | 13 ticks (0,65 s) |
| `altitude_20` | "TWENTY" | 16 ticks (0,80 s) |
| `altitude_10` | "TEN" | 12 ticks (0,60 s) |
| `altitude_5` | "FIVE" | 15 ticks (0,75 s) |
| `master_caution` | *(sem voz)* chime curto de Master Caution, dois toques | 20 ticks (1,00 s) |
| `gpws_test_ok` | "GPWS TEST OK" | 30 ticks (1,50 s) |

As alturas são em **blocos** acima do solo, mas a fala usa só o número, como na
aviação ("FIFTY", não "fifty blocks"). As legendas (`subtitles.*`) já existem em
`en_us` e `pt_br`.

## Formato

- **OGG Vorbis**, **mono** (estéreo não é posicionado pelo Minecraft), 44,1 kHz
  ou 48 kHz.
- Curto: só a frase, sem silêncio antes nem depois (cortar a cauda; o início
  precisa ser imediato porque um callout pode interromper outro).
- Tom de rádio/aviônica: voz firme, filtro passa-faixa (~300 Hz–3,4 kHz), leve
  compressão e saturação. Volume normalizado entre os arquivos (pico ~-1 dBFS),
  para que nenhum callout soe mais alto que outro.
- Sem música, sem eco longo: o jogo já posiciona o som no módulo.

## Trocar o provisório pelo arquivo real

### Com o script (um comando)

Coloque os OGGs numa pasta, cada um com o nome do `<id>` (por exemplo
`pull_up.ogg`, `altitude_50.ogg`), e rode na raiz do repositório:

```powershell
node tools/install-callout-audio.mjs C:\caminho\da\pasta --dry-run   # mostra o que faria
node tools/install-callout-audio.mjs C:\caminho\da\pasta             # copia e reescreve sounds.json
```

O script copia cada arquivo encontrado para `sounds/callout/<id>.ogg`, troca a
entrada desse callout em `sounds.json` do evento vanilla para o arquivo e mantém
a legenda. Callouts sem arquivo continuam no provisório; arquivos com nome
desconhecido são listados e ignorados.

### À mão

Antes (provisório, em `sounds.json`):

```json
"callout.pull_up": {
  "subtitle": "subtitles.aeronautics_fly_by_instruments.callout.pull_up",
  "sounds": [
    {
      "name": "minecraft:block.bell.use",
      "type": "event"
    }
  ]
}
```

Depois (arquivo real em `sounds/callout/pull_up.ogg`):

```json
"callout.pull_up": {
  "subtitle": "subtitles.aeronautics_fly_by_instruments.callout.pull_up",
  "sounds": [
    {
      "name": "aeronautics_fly_by_instruments:callout/pull_up"
    }
  ]
}
```

O `name` sem `type` é um arquivo: `<namespace>:callout/pull_up` vira
`assets/<namespace>/sounds/callout/pull_up.ogg`. Não use `"stream": true`: os
callouts são curtos e precisam começar na hora.

### Depois de trocar: durações

O motor fala **um callout por vez** e só começa o próximo quando a duração do
atual termina. As durações ficam numa tabela única,
`src/main/java/com/radaeli/aeronauticsflybyinstruments/sound/CalloutDurations.java`,
com a duração dos OGGs reais para os callouts já gravados (coluna "Duração atual" acima; `master_caution` e `gpws_test_ok` seguem estimados). Com os arquivos
reais, troque cada valor pela duração do OGG em ticks (segundos × 20,
arredondando para cima) e rode `.\gradlew.bat test`. Uma duração menor que o
áudio faz o próximo callout cortar o anterior; maior deixa um silêncio entre
eles.

## Pacote de voz por resource pack

Qualquer resource pack pode trocar as vozes sem mexer no mod:

- Para só substituir os arquivos: coloque os OGGs em
  `assets/aeronautics_fly_by_instruments/sounds/callout/<id>.ogg` no pack. Isso
  funciona quando o mod já aponta para os arquivos (depois da troca acima).
- Para trocar também a definição (por exemplo, enquanto o mod ainda usa os
  provisórios, ou para ter variações): inclua no pack um
  `assets/aeronautics_fly_by_instruments/sounds.json` com as entradas
  `callout.<id>` desejadas e `"replace": true` em cada uma:

```json
{
  "callout.pull_up": {
    "replace": true,
    "subtitle": "subtitles.aeronautics_fly_by_instruments.callout.pull_up",
    "sounds": [ { "name": "aeronautics_fly_by_instruments:callout/pull_up" } ]
  }
}
```

As durações continuam as do mod; um pacote com falas bem mais longas pode ser
cortado pelo próximo callout.

## Origem e licença das vozes

> A preencher quando as vozes forem escolhidas. Só entram no mod gravações
> próprias ou TTS cuja licença permita redistribuição dentro do mod.

| Campo | Valor |
| --- | --- |
| Origem (gravação própria / TTS) | *a definir* |
| Ferramenta ou voz (nome, versão) | *a definir* |
| Licença e link do termo | *a definir* |
| Autor / crédito exigido | *a definir* |
| Data e quem processou (filtro de rádio) | *a definir* |
| Arquivos cobertos | *todos os `callout/*.ogg`* |
