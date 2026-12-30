# Caderno de produção — Aeronautics: Fly by Instruments

Proposta inicial de vídeos para apresentar o mod a novos jogadores.
Base: checkout local 0.4.3, Minecraft 1.21.1 / NeoForge, consultado em 19/11/2026.
Os recursos foram conferidos na documentação, nos registros e em trechos do código; esta pesquisa não incluiu uma sessão de gameplay nem uma verificação da versão disponível para download.

Este é um planejamento interno de gravação, não uma página pública do mod.
**Formato definido:** gameplay com textos curtos na tela, sem narração. Os textos na tela e a postagem são em **inglês**, para alcançar o público global do Create (decisão de 29/12/2026). Os roteiros abaixo ainda trazem os textos em português: traduza cada um antes de gravar. Sons do jogo e música podem acompanhar a edição; a sequência visual deve continuar compreensível com o vídeo no mudo.

## 1. A ideia que une a série

**Você constrói a aeronave. Agora, construa o cockpit.**

O mod oferece três experiências fáceis de comunicar:

- **Entender o voo:** enxergar inclinação, altura sobre o terreno e direção do destino.
- **Perceber o perigo:** receber avisos de terreno, proximidade do chão, descida e inclinação excessivas.
- **Construir o próprio painel:** combinar instrumentos, lâmpadas, buzzer, sensores e fios no estilo do Create.

Cada vídeo curto deve mostrar uma situação, uma resposta do instrumento e um resultado visível. O nome do bloco entra depois que o espectador entende sua utilidade. O trailer geral reúne essas experiências numa pequena viagem.

## 2. Mapa do que temos e como mostrar

| Recurso existente | O que significa para o jogador | Melhor demonstração | Papel nos vídeos |
| --- | --- | --- | --- |
| Avionics Computer / GPWS | Avisos de terreno à frente, necessidade de subir, descida rápida, perda de altura, pouca altura e inclinação excessiva | Aproximar de uma parede de rocha, registrar o aviso e corrigir o voo | Principal gancho de ação |
| Lâmpadas e buzzer | O cockpit acende e soa quando há um alerta; clicar permite reconhecer o aviso e silenciar o painel | Close do painel durante o alerta e clique na lâmpada | Som e reação visual |
| Modular Table e mesas unidas | Montar um painel com a disposição de módulos escolhida pelo jogador | Mesmo enquadramento: base vazia, instalação e painel completo | Principal gancho de construção |
| Attitude Reference Unit + Attitude Indicator | Horizonte artificial que acompanha pitch e roll; pode incorporar altura e velocidade | Corte entre aeronave inclinando e instrumento acompanhando a manobra | Instrumento mais expressivo visualmente |
| Radar Altimeter | Distância ao terreno abaixo da aeronave | Pouso visto do cockpit e por fora, com leitura de altura mudando | Situação simples de entender |
| Terrain Scanner | Detectar obstáculos à frente | Aproximar de uma parede e mostrar a resposta de redstone | Introdução aos sensores |
| Advanced Terrain Scanner | Separar frente, esquerda e direita, com abertura ajustável | Três obstáculos e três saídas identificadas | Vídeo de curiosidade e engenharia |
| FMS e FMS Compass | Salvar e selecionar waypoints, ver direção e distância; fornecer o destino à Navigation Table do Aeronautics | Selecionar uma base e acompanhar a indicação de destino | Exploração e navegação |
| Saídas de redstone e Create Redstone Link | Usar as leituras em circuitos, inclusive levando o sinal ao cockpit por Link | Sensor na proa e lâmpada com receptor no cockpit | Atrair jogadores do Create e de redstone |
| Avionics Wire, conectores, suportes e Wiring View | Conectar os equipamentos com fios físicos e inspecionar a rede | Montagem rápida e ativação da visão dos fios através do casco | Construção e bastidores |
| CC:Tweaked opcional | Ler sensores e programar instrumentos próprios | Monitor construído pelo jogador reagindo a uma leitura real | Vídeo posterior para público de automação |
| 14 tutoriais Ponder em inglês e português | Aprender a montar e usar os recursos dentro do jogo | Abrir um item e mostrar um trecho curto de uma cena | Convite para experimentar |

A fita de velocidade usa o Velocity Sensor do Aeronautics/Simulated conectado à rede. O sensor de velocidade não é um bloco criado por este addon.

## 3. Ordem sugerida

1. **O aviso chegou antes da montanha** — mostrar utilidade numa situação de tensão.
2. **Sua aeronave merece esse cockpit** — mostrar o prazer de construir.
3. **Um horizonte artificial no Minecraft** — mostrar um instrumento reagindo ao voo.
4. **Trailer: do hangar ao destino** — combinar as melhores tomadas já gravadas.
5. **Quantos blocos faltam para o chão?** — apresentar o altímetro.
6. **Esquerda, frente, direita** — apresentar o scanner avançado.
7. **Escolha o próximo destino** — apresentar o FMS.
8. **Transforme distância em redstone** — abrir possibilidades de criação.

Os três primeiros formam uma primeira leva pequena e variada. Ela mostra ação, construção e instrumentação sem depender de explicar todos os sistemas de uma vez.

## 4. Roteiros prontos para gravação

As durações são propostas de edição. Ajuste a manobra e o ritmo para que a reação real do equipamento apareça com clareza. Cada linha da tabela representa um momento de edição; quando houver mais de um plano, o texto pode permanecer durante a troca de câmera.

### Vídeo 1 — O aviso chegou antes da montanha

> Substituído por [Short 1 — PULL UP na neblina](shorts/01-pull-up.md), que usa a voz e o mapa de terreno da 0.6.

**20 segundos.** Gancho: uma situação de perigo que o jogador reconhece imediatamente.

| Tempo | Cena | Texto na tela / som |
| --- | --- | --- |
| 0–3 s | Cockpit em voo, com uma parede de rocha na trajetória e espaço para uma correção clara | “A montanha está perto demais.” |
| 3–7 s | Close nas lâmpadas reagindo e no aviso do computador | “O cockpit percebeu.” Som real do buzzer em destaque |
| 7–12 s | O jogador comanda uma subida; corte externo mostra a aeronave passando acima do obstáculo | “Hora de subir.” |
| 12–16 s | Voo estabilizado; voltar ao painel e mostrar o estado real após a manobra | “Sensores. Alertas. Tempo para reagir.” |
| 16–20 s | Plano bonito da aeronave e nome do mod | “Aeronautics: Fly by Instruments” / “Link na descrição” |

**Som e ritmo:** começar com o ambiente do voo, destacar o buzzer quando as lâmpadas acendem e deixar a música crescer durante a correção. No mudo, o close das lâmpadas e o texto “Hora de subir” precisam comunicar o alerta.

**Preparação:** Avionics Computer, Radar Altimeter e scanner frontal conectados; definir o campo “Olha para” do scanner. Usar terreno que realmente intercepte a trajetória. Enquadrar a ação do piloto antes da mudança de trajetória.

**Título de postagem:** “O cockpit avisou antes da colisão.”

### Vídeo 2 — Sua aeronave merece esse cockpit

**25 segundos.** Gancho: transformar uma cabine vazia em um painel personalizado.

| Tempo | Cena | Texto na tela / som |
| --- | --- | --- |
| 0–3 s | Cabine vazia, câmera fixa no lugar do futuro painel | “Você já construiu a aeronave.” |
| 3–9 s | Cortes na mesma posição: mesas, lâmpadas, buzzer, FMS e horizonte sendo instalados | “Agora, construa o cockpit.” Cliques e sons de colocação |
| 9–14 s | Alternar entre duas disposições de módulos ou ampliar a mesa | “Monte do seu jeito.” |
| 14–21 s | Painel completo em voo, com horizonte se movendo e FMS indicando um destino | “Instrumentos que acompanham o voo.” |
| 21–25 s | Plano aberto da cabine e nome do mod | “Qual seria o seu painel?” / nome do mod |

**Som e ritmo:** marcar os cortes de montagem com os sons reais de colocação. Segurar o plano do painel funcionando por alguns segundos para dar tempo de observar os instrumentos.

**Preparação:** um painel de pelo menos duas mesas facilita combinar FMS, horizonte e anunciadores. Gravar a versão vazia e a completa com a câmera na mesma posição. Deixar a rede e os sensores funcionando antes da tomada final.

**Título de postagem:** “Transformei a cabine num cockpit de verdade.”

### Vídeo 3 — Um horizonte artificial no Minecraft

**25 segundos.** Gancho: ver um instrumento físico responder a uma manobra.

| Tempo | Cena | Texto na tela / som |
| --- | --- | --- |
| 0–3 s | Close legível do horizonte artificial durante uma curva | “Um horizonte artificial no Minecraft.” |
| 3–9 s | Corte entre a aeronave inclinando e o instrumento acompanhando | “Acompanhe a inclinação.” |
| 9–14 s | Aeronave cabra; o indicador de pitch acompanha | “Acompanhe a subida.” |
| 14–19 s | Voltar ao voo nivelado e destacar a leitura de altura | “Altura sobre o terreno.” |
| 19–25 s | Abrir o enquadramento para revelar o instrumento montado na cabine | “Leve seus instrumentos a bordo.” / nome do mod |

**Som e ritmo:** manter o ambiente do voo e música discreta. Alternar exterior e visor na mesma manobra; o movimento correspondente entre os planos explica a função do instrumento.

**Preparação:** Attitude Reference Unit orientada corretamente e ligada à mesa; Radar Altimeter para a leitura de altura. A fita de velocidade pode aparecer se o Velocity Sensor estiver instalado e conectado. Buscar um ângulo em que o visor seja grande o suficiente para leitura.

**Título de postagem:** “Esse instrumento acompanha cada curva da aeronave.”

### Vídeo 4 — Trailer: do hangar ao destino

**45 segundos.** Uma viagem curta apresenta a proposta geral do mod.

| Tempo | Cena | Texto na tela / direção de som |
| --- | --- | --- |
| 0–4 s | Abrir direto num cockpit com aviso durante aproximação de terreno | “Sua aeronave pode avisar.” Buzzer antes da música |
| 4–10 s | Corte para a montagem do painel no hangar | “Construa seu cockpit.” Entrar música |
| 10–16 s | Close dos sensores no casco, seguido da aeronave decolando | “Meça o mundo ao redor.” |
| 16–23 s | Curva externa e horizonte artificial acompanhando | “Entenda cada manobra.” |
| 23–30 s | Retomar o obstáculo da abertura: alerta, comando do piloto e subida | “Receba o aviso. Reaja.” Destacar o som do jogo |
| 30–36 s | Selecionar um waypoint nomeado e mostrar o FMS indicando sua direção | “Escolha o próximo destino.” |
| 36–41 s | Aproximação tranquila de uma base; leitura de altura e cabine funcionando | “Da decolagem ao pouso.” |
| 41–45 s | Aeronave no destino e cartela final | “Aeronautics: Fly by Instruments” / “Para Create Aeronautics” / “Link na descrição” |

**Som e ritmo:** abrir com o buzzer e entrar com a música na montagem do hangar. Abaixar a música ao retomar o alerta, manter o ambiente de voo na chegada e sustentar a cartela final por quatro segundos. Os textos curtos fazem a ligação entre as etapas da viagem.

**Preparação:** usar a mesma aeronave no hangar, no voo e no pouso dá unidade à história. As tomadas dos vídeos 1, 2, 3, 5 e 7 já fornecem quase todo o material.

**Título de postagem:** “Aeronautics: Fly by Instruments — construa seu cockpit.”

### Vídeo 5 — Quantos blocos faltam para o chão?

**25 segundos.** Gancho: a altura que importa num pouso é a distância ao terreno abaixo.

| Tempo | Cena | Texto na tela / som |
| --- | --- | --- |
| 0–4 s | Vista lateral da aeronave se aproximando de uma plataforma elevada | “Quantos blocos faltam para o chão?” |
| 4–9 s | Close da lente do Radar Altimeter voltada para baixo; corte para a fita no painel | “Radar Altimeter” → “Distância até o terreno abaixo.” |
| 9–16 s | Alternar aproximação externa e leitura de altura diminuindo | “Mais perto. Menos altura.” |
| 16–21 s | Tocar a plataforma e estabilizar | “Mais informação para o seu pouso.” |
| 21–25 s | Cabine com instrumento e nome do mod | “Equipe sua próxima aeronave.” |

**Som e ritmo:** usar o ambiente da aproximação e do pouso, com cortes mais espaçados para acompanhar os números. Entre 4 e 9 segundos, mostrar o nome sobre o sensor e trocar para a explicação ao cortar para o painel.

**Preparação:** lente para baixo; para mostrar a leitura numérica no painel, conectar também mesa, horizonte e unidade de atitude. Uma plataforma elevada ajuda a distinguir altura sobre o terreno da coordenada Y do mundo.

**Título de postagem:** “A altura que importa na hora de pousar.”

### Vídeo 6 — Esquerda, frente, direita

**30 segundos.** Gancho: descobrir de que lado vem o obstáculo.

| Tempo | Cena | Texto na tela / som |
| --- | --- | --- |
| 0–4 s | Scanner avançado na proa e três indicadores identificados ao fundo | “De que lado está o obstáculo?” |
| 4–10 s | Obstáculo no setor esquerdo; mostrar a saída correspondente | “Esquerda.” |
| 10–16 s | Obstáculo no centro; mostrar a saída frontal | “Frente.” |
| 16–22 s | Obstáculo no setor direito; mostrar a saída correspondente | “Direita.” |
| 22–26 s | Visão geral da montagem e um corte breve da abertura na configuração | “Três canais. Leituras separadas.” |
| 26–30 s | Aeronave passando pelo cenário e nome do mod | “O que você construiria com isso?” |

**Som e ritmo:** repetir o mesmo enquadramento e duração nos três setores. Sincronizar cada palavra com a respectiva saída acendendo; usar os rótulos visuais para que a separação dos canais fique clara no mudo.

**Preparação:** começar numa bancada simples com três lâmpadas de redstone comuns, uma por canal, usando as saídas corretas ou três frequências Link. Abertura acima de 50° habilita os setores laterais; ajustar o cenário para isolar a resposta de cada setor. Os termos esquerda e direita seguem o scanner. Evitar que chão e paredes de fundo dominem as leituras.

**Título de postagem:** “Esse scanner sabe de que lado está o obstáculo.”

### Vídeo 7 — Escolha o próximo destino

**30 segundos.** Gancho: transformar lugares do mundo em destinos no painel.

| Tempo | Cena | Texto na tela / som |
| --- | --- | --- |
| 0–4 s | Vista de uma base distante, depois corte para o cockpit | “Próxima parada: a sua base.” |
| 4–10 s | Abrir FMS com dois ou três waypoints nomeados; selecionar “Base” | “Salve seus destinos.” |
| 10–16 s | Mostrar distância e direção na interface; voltar ao instrumento no mundo | “Escolha para onde ir.” |
| 16–22 s | Mostrar a FMS Compass vinculada na Navigation Table do Aeronautics | “Destino conectado à Navigation Table.” |
| 22–26 s | O jogador conduz a aproximação; vista externa da base | “Seu destino, no painel.” |
| 26–30 s | Cartela final sobre a aeronave chegando | “Onde seria a sua próxima parada?” / nome do mod |

**Som e ritmo:** destacar os cliques reais da seleção de destino e segurar o close da bússola após fechar a interface. Manter o nome “Base” legível no FMS e repetir esse destino na chegada.

**Preparação:** criar os waypoints antes de gravar, na mesma dimensão, e vincular a FMS Compass ao módulo mostrado. Manter FMS e Navigation Table na mesma aeronave simplifica a demonstração. Se a integração deixar a edição longa, ela pode virar outro vídeo; a seleção de destino e a bússola já sustentam este.

**Título de postagem:** “Coloque seus destinos no cockpit do Minecraft.”

### Vídeo 8 — Transforme distância em redstone

**30 segundos.** Gancho: uma leitura virando uma reação criada pelo jogador.

| Tempo | Cena | Texto na tela / som |
| --- | --- | --- |
| 0–4 s | Objeto se aproximando do scanner; lâmpada responde | “Distância vira redstone.” |
| 4–10 s | Mostrar scanner, circuito curto e a resposta repetida | “O sensor faz a leitura.” |
| 10–15 s | Breve corte da configuração de distância e frequências Link | “Escolha a faixa de resposta.” |
| 15–23 s | Sensor instalado na proa e receptor Link com lâmpada no cockpit | “Leve o sinal até o piloto.” |
| 23–26 s | Plano geral revela a montagem funcionando na aeronave | “Crie suas próprias reações.” |
| 26–30 s | Nome do mod e detalhe da montagem | “O que você ligaria nesse sensor?” |

**Som e ritmo:** destacar os cliques da configuração e alternar proa e cockpit para relacionar sensor e lâmpada. Repetir uma aproximação e um afastamento para tornar a mudança do sinal visível.

**Preparação:** usar uma lâmpada comum com receptor Create Redstone Link. Testar as duas frequências e a faixa em que o sinal liga e desliga. A inversão de sinal permite outras respostas, mas cabe melhor numa continuação. Uma reação mecânica adicional só entra depois de existir e funcionar na montagem filmada.

**Título de postagem:** “E se sua construção pudesse reagir à distância?”

## 5. Banco de tomadas para gravar em uma sessão

Gravar alguns segundos extras no começo e no fim de cada tomada facilita a edição. Para cenas que terão duas perspectivas, repetir a mesma manobra permite alternar entre o exterior e o instrumento sem precisar de duas câmeras simultâneas.

| Tomada | O que registrar | Reaproveitamento |
| --- | --- | --- |
| T01 | Cabine vazia, câmera fixa | Cockpit e trailer |
| T02 | Instalação de mesas e módulos no mesmo enquadramento | Cockpit, trailer e bastidores |
| T03 | Cabine completa funcionando durante voo | Todos os vídeos |
| T04 | Sensores e conectores no casco | Sensores, redstone e trailer |
| T05 | Parede de rocha: aproximação, alerta e correção pilotada | GPWS e trailer |
| T06 | Curva para os dois lados, vista externa | Horizonte e trailer |
| T07 | Curva e subida com close no horizonte | Horizonte, cockpit e trailer |
| T08 | Aproximação e pouso numa plataforma elevada | Altímetro e trailer |
| T09 | Seleção de waypoint e bússola do FMS no mundo | FMS, cockpit e trailer |
| T10 | FMS Compass vinculada na Navigation Table | FMS |
| T11 | Scanner avançado com três respostas separadas | Scanner e redstone |
| T12 | Rede sendo montada e Wiring View ativada | Bastidores e futuras apresentações |
| T13 | Autoteste e clique para silenciar o buzzer | Cockpit e vídeo explicativo de alertas |
| T14 | Abertura de um tutorial Ponder em português | Convite para experimentar |

### Três montagens bastam para começar

- **Aeronave principal:** cockpit legível, ARU, altímetro, scanner frontal, computador e FMS funcionando. Um porto e uma parede de rocha próximos permitem gravar voo, perigo e pouso.
- **Bancada dos sensores:** cenário limpo para aproximar obstáculos e separar os canais do scanner avançado.
- **Cabine para montagem:** a cabine da aeronave principal, antes de finalizar o painel. Registrar essa etapa antes dos demais vídeos.

## 6. Direção de imagem, texto e som

- Começar pela ação ou pelo instrumento reagindo; usar logo e nome completo no fechamento.
- Para versões verticais, gravar enquadramentos próprios com painel e acontecimento próximos do centro. Uma cabine larga pode exigir outra posição de câmera, além de um simples corte da imagem horizontal.
- Usar uma frase curta por momento, buscando de três a sete palavras. Manter cada frase por pelo menos dois segundos como ponto de partida; prolongar quando o espectador também precisar ler um instrumento.
- Dividir o trabalho entre texto e imagem: o texto apresenta a ideia, enquanto a imagem mostra o recurso reagindo. Quando houver menu aberto, deixar visível apenas a informação que interessa àquela cena.
- Manter textos em posição consistente, com contraste legível sobre céu, rocha e cabine. Reservar espaço para que eles não cubram instrumentos e controles.
- Rever uma exportação no mudo: deve ser possível identificar o recurso, perceber a mudança e entender seu efeito. Ajustar enquadramento, duração ou frase quando algum desses passos depender apenas do áudio.
- Dar tempo de leitura ao painel. Cortes muito rápidos escondem a relação entre a manobra e a resposta do instrumento.
- Priorizar sons de colocação, cliques e buzzer. Abaixar a música no momento do alerta torna a reação mais perceptível.
- Usar atmosfera e iluminação que preservem a leitura do visor. Um plano bonito só ajuda quando o espectador consegue entender o que mudou.
- Usar nomes simples nos waypoints: “Base”, “Porto”, “Mina”. O significado aparece sem explicação adicional.
- Na postagem, apresentar o mod como addon para Create Aeronautics. A cartela de compatibilidade pode usar “Minecraft 1.21.1 · NeoForge”, conforme o checkout consultado; conferir a versão pública antes de divulgar disponibilidade.
- Encerrar com nome do mod e “Link na descrição”, ou uma pergunta curta sobre a construção do espectador. Usar a descrição da postagem para o convite completo e as informações de compatibilidade.

## 7. Precisão das demonstrações

Orientações internas para que o vídeo represente o que o jogador encontrará:

- **Manobra após o alerta:** o GPWS informa o risco. Mostrar a correção comandada pelo piloto mantém clara essa relação.
- **FMS:** demonstrar waypoints selecionados e o destino fornecido à Navigation Table. Uma rota com troca automática de etapas não foi encontrada nesta implementação.
- **Som do GPWS:** o som registrado é um buzzer baseado no evento `note_block.bit`. Captar esse som na gravação e destacar a reação real das lâmpadas; os nomes de funções, como Pull up, identificam alertas.
- **Lâmpadas:** as lâmpadas da Modular Table recebem indicações GPWS. A opção Redstone Link para esses módulos aparece como futura; para demonstrar Link agora, usar um receptor e uma lâmpada de redstone comum.
- **Horizonte:** ARU e mesa conectadas sustentam o horizonte sem Avionics Computer. Altitude e velocidade precisam das respectivas fontes conectadas. Demonstrar o instrumento num voo real.
- **Ponder:** os 14 tutoriais são material de ensino e usam demonstrações controladas. São úteis para um vídeo sobre aprender o mod; a tomada de voo deve vir da aeronave real.
- **CC:Tweaked:** opcional. Um monitor com Lua será uma construção adicional de demonstração; gravá-lo depois que o programa e a montagem estiverem funcionando.
- **Network Bridge:** continua Experimental e exclusiva do criativo; reservar para conteúdo específico que explique seu contexto.
- **Alcance dos sensores:** trabalhar dentro do alcance configurado e com terreno carregado. Uma cena de pouca visibilidade pode usar distância e atmosfera, mantendo o obstáculo detectável no jogo.
- **Autoteste:** ótimo para filmar o painel e explicar seu uso. Na cena de perigo, registrar o alerta causado pelo voo.

## 8. Continuação da série

Três ideias que aproveitam as tomadas existentes:

- **“Esse fio atravessa o casco?” — 15–20 s:** montar uma ligação, fechar o casco, ativar Wiring View e revelar o caminho dos fios. Mostrar a mudança visual real.
- **“Seu painel também sabe ficar em silêncio” — 15–20 s:** buzzer toca, piloto reconhece na lâmpada, som cessa e a indicação permanece conforme seu estado. Apresentar uma interação pequena de cockpit.
- **“Como aprender a montar isso?” — 15–20 s:** abrir um Ponder, mostrar um trecho de instalação e cortar para o mesmo resultado construído no mundo. Mencionar tutoriais opcionais em português e inglês.

Um vídeo posterior de CC:Tweaked pode apresentar um monitor próprio com altura ou contatos. Ele exige preparar a construção e o programa antes de definir os planos finais.

## 9. Referências do levantamento

- [README e visão geral do jogador](../README.md).
- [Versão e alvo do checkout](../gradle.properties).
- [Histórico de recursos](../CHANGELOG.md).
- [Registros de blocos e módulos](../src/main/java/com/radaeli/aeronauticsflybyinstruments/block/ModBlocks.java).
- [Avionics Computer e alertas](../docs/avionics-computer.md).
- [Mesa modular, instrumentos e FMS](../docs/modular-table.md).
- [Radar Altimeter](../docs/radar-altimeter.md).
- [Terrain Scanners](../docs/terrain-scanner.md).
- [Destino do FMS para a Navigation Table](../src/main/java/com/radaeli/aeronauticsflybyinstruments/fms/FmsNavigationTarget.java).
- [Fontes do Attitude Indicator](../src/main/java/com/radaeli/aeronauticsflybyinstruments/panel/AttitudeIndicatorSampler.java).
- [Integração do Velocity Sensor](../src/main/java/com/radaeli/aeronauticsflybyinstruments/avionics/VelocitySensorEndpoint.java).
- [Som do buzzer](../src/main/resources/assets/aeronautics_fly_by_instruments/sounds.json).
- [Tutoriais Ponder](../docs/ponder.md) e [cenas registradas](../src/main/java/com/radaeli/aeronauticsflybyinstruments/client/ponder/FbiPonderScenes.java).
- Assets existentes: [título](../docs/gallery/title.png), [painel modular](../docs/gallery/renders/modular-table.png), [indicador de atitude](../docs/gallery/renders/attitude-indicator.png) e demais renders em `docs/gallery/renders/`.

Os renders ajudam em cartelas e na identificação dos equipamentos. As tomadas de painel e voo devem mostrar o estado e os modelos presentes na versão que será divulgada.

## 10. Pipeline de captura e edição (proposta de 01/12/2026, a validar)

Recomendação técnica para Shorts verticais editados por um agente de IA (Claude Code). Ainda precisa do teste de compatibilidade antes de virar decisão.

- **Captura:** Flashback via Sinytra Connector + Flashback Neoforge Fixed + Create: Flashback + Create: Aeronautics Flashback, para gravar o voo uma vez e criar os planos depois com keyframes. Freecam para escolher ângulos. Risco principal: instrumentos renderizados no cliente (horizonte, lâmpadas, FMS) podem não se animar no replay; nesse caso os closes de painel são gravados ao vivo (OBS).
- **Edição:** projeto Remotion (React/TypeScript) versionado no repositório, com FFmpeg para preparar os clipes (corte, normalização, áudio). Cada Short vira um componente; a identidade visual (textos, cartela final, safe zones de 9:16) vira componentes reutilizáveis.
- **Revisão pelo agente:** o agente não assiste ao vídeo; confere folhas de quadros (frame sheets) extraídas com FFmpeg em momentos-chave, além de medições de áudio. A aprovação final de ritmo e som é humana.
- **Plano B / acabamento humano:** exportar o corte para DaVinci Resolve (FCPXML/OTIO) quando uma pessoa quiser ajustar cor ou som à mão. CapCut não é recomendado para automação: não tem API pública e as integrações escrevem arquivos internos que mudam a cada atualização.
