# DOOMSDAY-BATTLE

Jogo de luta 1v1 para Android, com C++17, Android NDK e OpenGL ES 3.0.

## Direção confirmada
- Combate lateral clássico, no estilo Mortal Kombat e Street Fighter.
- Primeiro confronto planejado: Deadpool vs. Doutor Destino.
- Visual 3D estilizado.
- As arenas enviadas são cenários de combate completos. Personagens, arenas e efeitos serão integrados juntos após a implementação dos sistemas centrais.

## Fundação técnica inicial
Activity Android em paisagem, superfície OpenGL ES 3, ponte JNI, loop nativo, dois lutadores provisórios, barras de vida e entrada por toque. Esta é uma base técnica inicial, não o combate completo nem um APK validado.

## Build
O workflow Android APK em .github/workflows/android.yml gera um APK de depuração pelo GitHub Actions.

## Próximas etapas
Implementar estados de luta, ataques, hitboxes/hurtboxes, dano, bloqueio, combos, rounds, IA e HUD. A integração de personagens, animações, efeitos e arenas será feita em conjunto, seguida de testes e validação do APK.