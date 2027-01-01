# Short 1 — PULL UP na neblina

**18 segundos, vertical 9:16 (1080×1920), sem narração.**
Substitui o "Vídeo 1" do [caderno de produção](../roteiros-videos.md), escrito antes da voz e do mapa de terreno.

**A história em uma frase:** o piloto não vê a montanha, mas a cabine vê.

## Roteiro

| Tempo | Plano | Imagem | Som | Texto na tela |
| --- | --- | --- | --- | --- |
| 0–2 s | **1. Neblina** | Visão do piloto. Para-brisa todo branco em cima, painel embaixo. A lâmpada acende. | "TERRAIN, TERRAIN" logo no primeiro quadro. Motor baixo, sem música. | You can't see the mountain. |
| 2–4 s | **2. Mapa** | Close no Navigation Display: borda piscando em vermelho, mancha vermelha à frente. | Um tom grave começa a crescer. | Your cockpit can. |
| 4–6,5 s | **3. Alarme** | Close na lâmpada vermelha, com o horizonte artificial ao lado. | "PULL UP" … "PULL UP" | sem texto |
| 6,5–9 s | **4. Revelação** | Volta à visão do piloto. A rocha surge da neblina e toma o para-brisa. A nave começa a subir. | "PULL UP". O tom chega ao máximo e corta. | sem texto |
| 9–12 s | **5. Por um triz** | De fora, câmera baixa perto do cume. A nave passa por cima da rocha. | Entra a música. Vento e motor fortes. | sem texto |
| 12–14,5 s | **6. Alívio** | A nave sai da neblina para o céu limpo. Voo estável, lâmpada apagada. | Voz calada, música aberta. | sem texto |
| 14,5–18 s | **7. Cartela** | A nave segue e volta a entrar na neblina, até a tela ficar branca. | A música termina. | **Aeronautics: Fly by Instruments** / Addon for Create Aeronautics / Free on CurseForge |

O último quadro branco emenda no primeiro, então o vídeo recomeça sem corte visível.

## Montagem

**Na nave, todos ligados por Avionics Wire:**

- [ ] Avionics Computer, sensibilidade normal, voo baixo desligado
- [ ] Terrain Scanner no nariz, com **Olha para: frente** (o Advanced deixa o mapa mais nítido)
- [ ] Radar Altimeter embaixo do casco
- [ ] Attitude Reference Unit

**No painel, juntos o bastante para caber no quadro vertical:**

- [ ] Navigation Display 3×3
- [ ] Attitude Indicator
- [ ] Lamp Module 2×1 com a função **Pull up**, e outra em **Terrain ahead**
- [ ] Aural Warning Module, volume alto
- [ ] Sem Buzzer nesta gravação: ele disputa com a voz

**No mundo:**

- [ ] Montanha larga, com o cume acima da altura de voo e espaço para subir por cima
- [ ] Pelo menos 400 blocos livres antes dela, voando a mais de 8 blocos do chão para não disparar TOO LOW
- [ ] Neblina feita pelo **shader**, não pela distância de renderização. O computador e o mapa só leem chunks carregados
- [ ] Distância de renderização de 18 chunks ou mais

## A velocidade certa

Voe nivelado e reto, a cerca de **20 blocos por segundo**. Com a configuração padrão:

| Distância da montanha | O que deve acontecer |
| --- | --- |
| ~256 blocos | "TERRAIN, TERRAIN", e o mapa abre sozinho com a borda piscando |
| ~200 blocos | "PULL UP", repetindo a cada 1,5 s |
| ~125 blocos | A montanha começa a entrar no mapa, em vermelho |

Mais devagar, o intervalo entre os dois avisos cresce: a 13 blocos/s, chega a 10 segundos. Se a nave não alcançar 20, grave assim mesmo e corte a espera.

Estes números foram calculados pela documentação. **Faça um voo de teste antes de gravar.**

## Tomadas

Repita a mesma aproximação e troque só a câmera. Deixe 3 segundos de sobra antes e depois.

- [ ] **A.** Visão do piloto, aproximação inteira até passar o cume → planos 1 e 4
- [ ] **B.** Close no Navigation Display, aproximação inteira → plano 2
- [ ] **C.** Close na lâmpada com o horizonte → plano 3
- [ ] **D.** Câmera externa perto do cume → plano 5
- [ ] **E.** Nave saindo da neblina e voltando a entrar → planos 6 e 7
- [ ] **F.** Repetir A e D na horizontal, para o trailer

Esconda a interface com F1. Grave com a música do jogo desligada e o som de blocos e do mod ligado.

Se o plano 4 não ficar legível, aproxime a neblina: a rocha deve surgir uns 2 a 3 segundos antes da passagem.

## Edição

- Nada antes da voz: sem logo, sem fade de entrada.
- Mantenha os textos no terço central. Os botões do Shorts cobrem a direita e a parte de baixo.
- A música só entra no plano 5. O contraste é o que dá o alívio.
- Os cortes comprimem o tempo do voo, mas todo alerta mostrado deve ser real, não o autoteste.
- Assista uma vez no mudo: a montanha, a lâmpada vermelha e a subida precisam bastar.

## Publicação

**Título:** My Minecraft cockpit saw the mountain before I did

**Descrição:**

> Terrain warnings, voice callouts and working flight instruments for your Create Aeronautics ships.
> Aeronautics: Fly by Instruments, free on CurseForge: [LINK]
> Minecraft 1.21.1, NeoForge. Requires Create Aeronautics.
> #minecraft #createmod #aviation

**Comentário fixado:** What should the cockpit warn you about next? Download: [LINK]

Links em descrição e comentários de Shorts podem não ser clicáveis. Coloque o link também no perfil do canal e mantenha o nome do mod na tela, para quem for pesquisar.
