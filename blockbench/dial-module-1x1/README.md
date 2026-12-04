# Módulo seletor rotativo 1×1 — fonte visual (v2.2)

Guia obrigatório: [guia visual v2.1](../../docs/visual-design-guide.md), seção 9 (módulos da mesa).
Mesma família da [lâmpada 1×1](../lamp-module-1x1/README.md) e do [buzzer 1×1](../buzzer-module-1x1/README.md): metal escuro, latão e mostrador em pergaminho.

## Identidade

- **Carcaça** quadrada `4×4×2` de metal escuro. O topo é o **mostrador**: um anel de pergaminho de 12 texels em volta do knob, com marcas cinza no mínimo (canto SW), no meio (norte) e no máximo (canto SE), e um vão de metal escuro ao sul, do lado do piloto. Isso segue a varredura de 270° do renderer: o valor 0 fica a −135° (SW) e o máximo a +135° (SE).
- **Knob de ponteiro** (seletor de cockpit, estilo *chicken-head*): base de metal escuro `2×2×1` e, por cima, uma lâmina de latão **assimétrica** que avança 2 unidades para o norte e só 1 para o sul. A silhueta já aponta; a ponta em pergaminho claro (topo, face norte e o texel norte das laterais) confirma a leitura.
- **Sombreamento** com luz do noroeste, como a pá do interruptor e os aros do botão e do buzzer: cada face usa a ponta clara da rampa no lado iluminado e a escura no lado oposto. O anel de pergaminho vai de `#F9F2DE` (NW) a `#D4C2A4` (SE). A lâmina vai do pergaminho na ponta ao latão médio na cauda (`K J / 7 6 / 6 5`), e por isso pesa na frente. A faixa de cima das laterais da carcaça é um aro de latão (`5443`) que enquadra o mostrador; embaixo, metal escuro.
- Sem ruído: cada texel ou sombreia uma aresta ou marca a escala. A v2.1 tinha um xadrez de tons sem direção de luz e não lia como dial.

## Peças

| Elemento | Volume | Grupo |
| --- | --- | --- |
| `housing` | `[6,0,6]–[10,2,10]` | `housing` |
| `knob_base` | `[7,2,7]–[9,3,9]` (sem faces de cima e de baixo) | `knob` |
| `knob_pointer` | `[7,3,6]–[9,4,9]` | `knob` |

O renderer gira o grupo `knob` em torno de X/Z 8; os cantos da lâmina ficam a 2,24 unidades do eixo, acima da carcaça, sem atravessá-la em nenhum ângulo.

## Textura (1 texel = 1 unidade, 16×16)

- `dial_module.png`, opaca, 100% na paleta (`metal escuro`, `latão`, `pergaminho`).

## Exportação

```powershell
node blockbench/dial-module-1x1/export-assets.mjs
node blockbench/dial-module-1x1/render-preview.mjs
```
