# Ganso Irritante (Fabric, Minecraft 1.21.11)

> Este é o código-fonte. Ele ainda NÃO foi compilado nem testado no jogo.

## Como gerar o .jar (pelo navegador, sem instalar nada)
1. Crie uma conta e um repositório novo em github.com.
2. Extraia o zip e envie TODO o conteúdo (Add file > Upload files, arrastando os arquivos e pastas).
3. Confira se existe `.github/workflows/build.yml` no repositório. Se a pasta `.github` não subiu,
   use Add file > Create new file, digite esse caminho como nome e cole o conteúdo do arquivo.
4. Abra a aba Actions > "Compilar o ganso" > Run workflow.
5. Quando ficar verde, baixe "mod-do-ganso" no fim da página. Dentro está o .jar
   (use o que NÃO termina em -sources).
6. Se ficar vermelho, copie o erro do passo "gradle build" e peça a correção.

No PC, com Java 21 e Gradle 9.2.1: `gradle build` (o .jar sai em build/libs).

## Instalar
Fabric Loader 0.18.1+ e Fabric API. Em servidor, o mod precisa estar no servidor e em cada jogador.
No Modrinth: loader Fabric, versão 1.21.11, dependência obrigatória Fabric API.

## Comandos
| Comando | Efeito |
|---|---|
| /ganso invocar [nome] | chama um ganso (máximo 10 no mundo) |
| /ganso nome <nome> | renomeia os seus gansos |
| /ganso remover | manda os seus embora (o item no bico cai no chão) |
| /ganso evento [pega, patopato, estatua, esconde, ovo, mandou, pedagio] | força um minievento |

Qualquer jogador pode usar os comandos, sem precisar de cheats.

## Travessuras
Falas por situação, roubo de item e armadura, rouba e come comida, troca itens da barra, muda o item
selecionado, pula na cara (com cegueira curta), empurra, pega item do chão, traz monstro montado
(se não houver por perto, cria um zumbi, exceto no pacífico), pega a arma na luta, chiado falso de
creeper, fecha baú, acorda você, arranca de barco/cavalo, deixa "presente" e anuncia conquista falsa.

## Minieventos (a cada 4 a 8 minutos)
- Pegue o Ganso: 3 toques em 45s
- Pato Pato Ganso: toque só no "GANSO!" (cuidado com "GANCHO")
- Estátua: não se mexa no "PARE!"
- Esconde-esconde: quente e frio por 60s
- Ovo Quente: devolva o ovo antes do tempo
- O Ganso Mandou: obedeça só quando o ganso mandar
- Pedágio: entregue o item pedido

Ganhou: prêmio e 2 minutos de paz. Perdeu: ganso na cara.

## Limitação conhecida
Se você se teletransportar para muito longe, o ganso pode ficar no chunk descarregado.
Ele volta a agir quando você retornar.
