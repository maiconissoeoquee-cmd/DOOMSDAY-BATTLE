# DOOMSDAY-BATTLE

Jogo de luta 1v1 para Android, com câmera lateral 2.5D, personagens 3D e combate contra CPU.

## Primeira luta

- Personagem jogável: Deadpool.
- Adversário CPU: Doutor Destino.
- Roster futuro permanece visível na seleção, mas bloqueado.
- Dois rigs GLB combinados em uma cena para permitir animação independente.
- A cena de personagens é baixada pelo workflow de CI a partir do prerelease de assets.

## Base de combate em implementação

O runtime usa Filament/glTF para carregar malhas, materiais, texturas e animações esqueléticas. O combate inclui controles touch, movimentação lateral, corrida por pressão contínua, salto, esquiva, soco, cruzado, golpe forte, chute, defesa, especial, dano por janela de impacto, barra de energia, CPU, cronômetro e melhor de três rounds.

## Controles

- Setas inferiores: movimento lateral; segure para correr.
- ESQ: esquiva.
- PULO: salto.
- SOCO: sequência de socos.
- FORTE: golpe pesado.
- CHUTE: chute.
- DEF: bloqueio enquanto pressionado.
- ESP: especial com energia cheia.
- II: pausa.

## Assets e atribuições

Os modelos de personagens foram fornecidos pelo usuário e são distribuídos nos termos CC BY 4.0:

- Deadpool rigged — Sapx / AndyChannel: https://sketchfab.com/3d-models/deadpool-rigged-fa3d85fb402549119ea1fa7a72479056
- Dr Doom V2 — Visiion: https://sketchfab.com/3d-models/dr-doom-v2-4c27ab8143b84f07a39c1639c39757c3

A licença dos modelos não concede direitos sobre personagens, marcas ou universos de terceiros.

## Build e validação

O workflow **Android Source Check** baixa a cena GLB combinada e compila Java + C++ sem gerar APK. O workflow **Android APK** permanece manual e separado.

A implementação precisa continuar sendo testada em dispositivo real: escala e enquadramento dos modelos, direção de frente, sincronização de animações, desempenho, câmera, colisões e equilíbrio dos golpes ainda exigem validação visual e de gameplay.
