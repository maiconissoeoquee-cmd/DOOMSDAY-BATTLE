# Primeira luta — pipeline de personagens e animações

## Cena combinada

Arquivo-fonte da build: `fighters_combat.glb`, gerado a partir dos dois GLBs fornecidos pelo usuário. Mantém duas skins e suas malhas, materiais e imagens originais. A cena tem duas raízes chamadas `Fight_Deadpool_Root` e `Fight_DoctorDoom_Root`.

## Clipes

Foram mantidos os 36 clipes originais do Deadpool e adicionados clipes nomeados por animação procedural de esqueleto. A cena tem 64 clipes ao todo:

| Personagem | Clipes customizados |
|---|---|
| Deadpool | Idle, Walk, Run, Jab, Cross, Heavy, Kick, Block, Hit, Special, Victory, Ko, Jump, Dodge |
| Doutor Destino | Idle, Walk, Run, Jab, Cross, Heavy, Kick, Block, Hit, Special, Victory, Ko, Jump, Dodge |

As novas ações são animações-chave criadas sobre os ossos existentes; não são captura de movimento. A pose e a amplitude de cada movimento precisam de revisão visual em dispositivo, especialmente os golpes, a capa do Doutor Destino e transições entre clipes.

## Runtime

Filament carrega o GLB e atualiza o Animator. Os clipes dos dois personagens são aplicados no mesmo frame porque os canais de cada grupo de animação miram os ossos de um único personagem. A simulação do combate controla a posição lateral, janelas de impacto, dano, defesa, invulnerabilidade e IA da CPU.


## Arenas v5

A cena inclui dois nós de arena independentes: `Fight_Arena_Root` para Cidade Neon e `Fight_Arena_Ruins_Root` para a Base dos Vingadores em Ruínas. Apenas o nó da arena selecionada permanece visível; ambos compartilham o plano de combate e a câmera lateral.
