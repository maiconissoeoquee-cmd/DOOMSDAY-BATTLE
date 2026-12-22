# DOOMSDAY-BATTLE

Jogo de luta 1v1 para Android, com combate lateral e personagens ilustrados em estilo de quadrinhos.

## Fluxo de jogo implementado

1. Menu principal.
2. Seleção de personagem: Deadpool, Wolverine, Capitão América e Homem de Ferro.
3. Ilustração 2D do personagem selecionado e frase própria.
4. Seleção de arena: Cidade Neon ou Base dos Vingadores em Ruínas.
5. Início da luta contra a CPU, inicialmente controlando o Doutor Destino.

## Controles atuais da luta

- Área inferior esquerda: mover para a esquerda.
- Área inferior central-esquerda: mover para a direita.
- Área inferior direita interna: atacar.
- Área inferior direita externa: defender.

A CPU aproxima-se do jogador e tenta atacar quando entra no alcance. Os sistemas de combate, animações, golpes, combos, efeitos e arte final ainda estão em desenvolvimento.

## Qualidade gráfica

A tela Opções contém Médio, Alto e Extremo. O botão Aplicar salva a escolha e informa o nível ao renderizador nativo.

## Estado dos assets

As ilustrações de seleção e as prévias das arenas desta etapa são desenhos vetoriais temporários. Os modelos, sprites, animações e imagens definitivos das arenas ainda precisam ser integrados ao repositório.

## Direção do projeto

- Android nativo, C++17, Android NDK e OpenGL ES 3.0.
- Combate lateral 1v1.
- Primeiro adversário: Doutor Destino controlado pela CPU.
- Multiplayer 1v1 planejado para uma etapa futura, fora da versão atual.

## Build

O workflow de APK permanece disponível apenas por execução manual. A geração de APK foi deixada de lado enquanto os sistemas principais continuam em desenvolvimento.
