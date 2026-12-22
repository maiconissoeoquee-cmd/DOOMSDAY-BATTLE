package com.doomsdaybattle;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;

import com.google.android.filament.Engine;
import com.google.android.filament.Light;
import com.google.android.filament.Skybox;
import com.google.android.filament.EntityManager;
import com.google.android.filament.TransformManager;
import com.google.android.filament.android.UiHelper;
import com.google.android.filament.gltfio.Animator;
import com.google.android.filament.gltfio.FilamentAsset;
import com.google.android.filament.utils.ModelViewer;
import com.google.android.filament.utils.Utils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * First playable 2.5D fight scene: a real glTF skinned scene rendered with Filament,
 * a deterministic combat simulation, CPU opponent, touch HUD, rounds and match result.
 */
public final class FightGameView extends FrameLayout implements Choreographer.FrameCallback {
    private static final int IDLE = 0, WALK = 1, RUN = 2, JAB = 3, CROSS = 4,
            HEAVY = 5, KICK = 6, BLOCK = 7, HIT = 8, SPECIAL = 9,
            VICTORY = 10, KO = 11, JUMP = 12, DODGE = 13;

    private final TextureView modelSurface;
    private final FightHud hud;
    private final Random random = new Random(20261221L);
    private final Map<String, Integer> animationIds = new HashMap<>();
    private final Fighter player = new Fighter("Deadpool", "Deadpool_");
    private final Fighter cpu = new Fighter("Doutor Destino", "DoctorDoom_");

    private ModelViewer viewer;
    private Animator animator;
    private FilamentAsset asset;
    private Skybox skybox;
    private int keyLightEntity;
    private int playerRootInstance;
    private int cpuRootInstance;
    private int cityArenaEntity;
    private int ruinsArenaEntity;
    private int activeArenaEntity;
    private boolean rendererReady;
    private boolean modelReady;
    private boolean active;
    private boolean systemPaused;
    private boolean matchOver;
    private boolean paused;
    private boolean loading;
    private String loadError = "";

    private float roundTimer = 99f;
    private float cpuThink = 0.75f;
    private float bannerTime = 2.0f;
    private float messageTime;
    private String banner = "ROUND 1";
    private String message = "";
    private int roundNumber = 1;
    private int playerRounds;
    private int cpuRounds;
    private int selectedMap;
    private int graphicsQuality = 1;
    private int controlScheme;
    private float modelProgress;
    private float hitFlashTime;
    private float hitFlashX;
    private float hitFlashY;
    private float hitStopTime;
    private float cameraShakeTime;
    private float cameraShakeStrength;
    private boolean cameraWasShaking;
    private float elapsed;
    private float lastFrameSeconds;
    private float playerMoveHeld;
    private float cpuMoveAxis;

    private final Choreographer choreographer = Choreographer.getInstance();

    private static final class Fighter {
        final String displayName;
        final String prefix;
        float x;
        float hp = 100f;
        float meter;
        float clipTime;
        float actionTime;
        float actionDuration;
        float vertical;
        float hitAt;
        float attackDamage;
        float attackRange;
        float invulnerable;
        float comboWindow;
        int comboStep;
        int rootInstance;
        int action = IDLE;
        int clipIndex = -1;
        int activeAnimationIndex = -1;
        int previousAnimationIndex = -1;
        float activeAnimationTime;
        float previousAnimationTime;
        float fadeRemaining;
        boolean attackPending;
        boolean hitConnected;
        boolean blocking;
        boolean moving;
        boolean running;
        boolean airborne;
        boolean knockedOut;

        Fighter(String displayName, String prefix) {
            this.displayName = displayName;
            this.prefix = prefix;
        }
    }

    public FightGameView(Context context) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);

        modelSurface = new TextureView(context);
        modelSurface.setOpaque(false);
        addView(modelSurface, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        hud = new FightHud(context);
        addView(hud, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setFocusable(true);
    }

    public void setGraphicsQuality(int quality) {
        graphicsQuality = Math.max(0, Math.min(2, quality));
        if (rendererReady) configureGraphics();
    }

    public void setControlScheme(int scheme) {
        controlScheme = Math.max(0, Math.min(1, scheme));
        hud.invalidate();
    }

    public void start(int character, int map) {
        selectedMap = Math.max(0, Math.min(1, map));
        if (modelReady) applyArenaVisibility();
        active = true;
        systemPaused = false;
        paused = false;
        if (!rendererReady && !loading) initializeRenderer();
        resetMatch();
        choreographer.removeFrameCallback(this);
        choreographer.postFrameCallback(this);
        hud.invalidate();
    }

    public void stopGame() {
        active = false;
        paused = false;
        choreographer.removeFrameCallback(this);
    }

    public void pauseGame() {
        systemPaused = true;
        choreographer.removeFrameCallback(this);
    }

    public void resumeGame() {
        systemPaused = false;
        if (active) {
            lastFrameSeconds = System.nanoTime() / 1_000_000_000f;
            choreographer.removeFrameCallback(this);
            choreographer.postFrameCallback(this);
        }
    }

    private void initializeRenderer() {
        if (rendererReady || loading) return;
        loading = true;
        try {
            Utils.init();
            Engine engine = Engine.create();
            viewer = new ModelViewer(modelSurface, engine,
                    new UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK), null);
            viewer.setAutoPlayAnimations(false);
            viewer.setNormalizeSkinningWeights(true);

            skybox = new Skybox.Builder()
                    .color(0.22f, 0.25f, 0.30f, 1.0f)
                    .build(engine);
            viewer.getScene().setSkybox(skybox);
            keyLightEntity = EntityManager.get().create();
            new Light.Builder(Light.Type.DIRECTIONAL)
                    .color(1.0f, 0.93f, 0.82f)
                    .intensity(85000.0f)
                    .direction(0.15f, -1.0f, -0.35f)
                    .castShadows(false)
                    .build(engine, keyLightEntity);
            viewer.getScene().addEntity(keyLightEntity);
            viewer.getView().setShadowingEnabled(false);
            viewer.getView().setAntiAliasing(com.google.android.filament.View.AntiAliasing.FXAA);
            // Closer, orthographic-feeling side camera: fighters fill the play area.
            viewer.getCamera().lookAt(0.0, 1.05, 4.65, 0.0, 0.95, 0.0, 0.0, 1.0, 0.0);

            byte[] bytes = readAsset("fighters_combat.glb");
            ByteBuffer modelBuffer = ByteBuffer.allocateDirect(bytes.length);
            modelBuffer.put(bytes);
            modelBuffer.flip();
            viewer.loadModelGlb(modelBuffer);
            asset = viewer.getAsset();
            animator = viewer.getAnimator();
            if (asset == null || animator == null) {
                throw new IllegalStateException("O carregador glTF não criou o modelo ou o Animator.");
            }

            for (int i = 0; i < animator.getAnimationCount(); i++) {
                String name = animator.getAnimationName(i);
                if (name != null && !name.isEmpty()) animationIds.put(name, i);
            }

            int playerRoot = asset.getFirstEntityByName("Fight_Deadpool_Root");
            int cpuRoot = asset.getFirstEntityByName("Fight_DoctorDoom_Root");
            int cityArenaRoot = asset.getFirstEntityByName("Fight_Arena_Root");
            int ruinsArenaRoot = asset.getFirstEntityByName("Fight_Arena_Ruins_Root");
            if (playerRoot == 0 || cpuRoot == 0 || cityArenaRoot == 0 || ruinsArenaRoot == 0) {
                throw new IllegalStateException("O GLB precisa conter os dois lutadores e as duas arenas.");
            }

            TransformManager tm = engine.getTransformManager();
            playerRootInstance = tm.getInstance(playerRoot);
            cpuRootInstance = tm.getInstance(cpuRoot);
            cityArenaEntity = cityArenaRoot;
            ruinsArenaEntity = ruinsArenaRoot;
            if (playerRootInstance == 0 || cpuRootInstance == 0) {
                throw new IllegalStateException("Um ou mais nós da cena não possuem TransformManager.");
            }

            player.clipIndex = findAnimation("Deadpool_Idle");
            cpu.clipIndex = findAnimation("DoctorDoom_Idle");
            if (player.clipIndex < 0 || cpu.clipIndex < 0) {
                throw new IllegalStateException("Os clipes Idle dos dois personagens não foram encontrados.");
            }

            rendererReady = true;
            modelReady = false;
            modelProgress = 0f;
            configureGraphics();
            applyRootTransforms();
        } catch (Exception ex) {
            loadError = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            rendererReady = false;
            modelReady = false;
            if (viewer != null) {
                try { viewer.destroy(); } catch (Exception ignored) { }
                viewer = null;
                asset = null;
                animator = null;
            }
            cityArenaEntity = 0;
            ruinsArenaEntity = 0;
            activeArenaEntity = 0;
        } finally {
            loading = false;
            hud.invalidate();
        }
    }

    private byte[] readAsset(String name) throws Exception {
        try (InputStream input = getContext().getAssets().open(name);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[64 * 1024];
            int count;
            while ((count = input.read(chunk)) != -1) output.write(chunk, 0, count);
            return output.toByteArray();
        }
    }

    private void configureGraphics() {
        if (viewer == null) return;
        com.google.android.filament.View view = viewer.getView();
        view.setAntiAliasing(com.google.android.filament.View.AntiAliasing.FXAA);
        view.setSampleCount(graphicsQuality == 2 ? 4 : graphicsQuality == 1 ? 2 : 1);
        // Prioritize readable fighter silhouettes in every quality preset.
        view.setShadowingEnabled(false);
        view.setPostProcessingEnabled(graphicsQuality >= 1);

        com.google.android.filament.View.AmbientOcclusionOptions ao =
                new com.google.android.filament.View.AmbientOcclusionOptions();
        ao.enabled = false;
        ao.radius = 0.18f;
        ao.intensity = 0.25f;
        ao.quality = graphicsQuality == 2
                ? com.google.android.filament.View.QualityLevel.HIGH
                : com.google.android.filament.View.QualityLevel.MEDIUM;
        view.setAmbientOcclusionOptions(ao);

        com.google.android.filament.View.BloomOptions bloom =
                new com.google.android.filament.View.BloomOptions();
        bloom.enabled = graphicsQuality >= 1;
        bloom.strength = 0.28f;
        bloom.levels = 6;
        view.setBloomOptions(bloom);

        com.google.android.filament.View.DynamicResolutionOptions resolution =
                new com.google.android.filament.View.DynamicResolutionOptions();
        resolution.enabled = graphicsQuality == 0;
        resolution.homogeneousScaling = true;
        resolution.minScale = graphicsQuality == 0 ? 0.72f : 1.0f;
        resolution.maxScale = 1.0f;
        view.setDynamicResolutionOptions(resolution);
    }

    private int findAnimation(String name) {
        Integer id = animationIds.get(name);
        return id == null ? -1 : id;
    }

    private void resetMatch() {
        matchOver = false;
        paused = false;
        playerRounds = 0;
        cpuRounds = 0;
        roundNumber = 1;
        startRound();
    }

    private void startRound() {
        player.x = -0.92f;
        cpu.x = 0.92f;
        player.hp = 100f;
        cpu.hp = 100f;
        player.meter = 0f;
        cpu.meter = 0f;
        resetFighter(player);
        resetFighter(cpu);
        roundTimer = 99f;
        cpuThink = 0.95f;
        playerMoveHeld = 0f;
        hud.moveAxis = 0f;
        hud.blockHeld = false;
        banner = "ROUND " + roundNumber;
        bannerTime = 2.0f;
        message = "";
        messageTime = 0f;
        applyRootTransforms();
    }

    private void resetFighter(Fighter fighter) {
        fighter.action = IDLE;
        fighter.actionTime = 0f;
        fighter.actionDuration = 0f;
        fighter.clipTime = 0f;
        fighter.activeAnimationIndex = -1;
        fighter.previousAnimationIndex = -1;
        fighter.activeAnimationTime = 0f;
        fighter.previousAnimationTime = 0f;
        fighter.fadeRemaining = 0f;
        fighter.vertical = 0f;
        fighter.hitAt = 0f;
        fighter.attackDamage = 0f;
        fighter.attackRange = 0f;
        fighter.invulnerable = 0f;
        fighter.comboWindow = 0f;
        fighter.comboStep = 0;
        fighter.attackPending = false;
        fighter.hitConnected = false;
        fighter.blocking = false;
        fighter.moving = false;
        fighter.running = false;
        fighter.airborne = false;
        fighter.knockedOut = false;
    }

    @Override public void doFrame(long frameTimeNanos) {
        if (!active || systemPaused) return;
        float now = frameTimeNanos / 1_000_000_000f;
        float dt = lastFrameSeconds <= 0f ? 1f / 60f : Math.min(0.05f, Math.max(0f, now - lastFrameSeconds));
        lastFrameSeconds = now;
        elapsed += dt;
        boolean hitStopped = hitStopTime > 0f;
        if (hitStopped) hitStopTime = Math.max(0f, hitStopTime - dt);

        if (rendererReady && viewer != null) {
            if (modelReady) {
                if (!paused && !matchOver && !hitStopped) updateSimulation(dt);
                if (!hitStopped) updateAnimations(dt);
            }
            updateCameraEffects(dt);
            try {
                viewer.render(frameTimeNanos);
                if (!modelReady) {
                    modelProgress = clamp(viewer.getProgress(), 0f, 1f);
                    if (modelProgress >= 0.999f) {
                        modelReady = true;
                        applyRootTransforms();
                        applyArenaVisibility();
                    }
                }
            } catch (Exception ex) {
                loadError = ex.getClass().getSimpleName() + ": " + ex.getMessage();
                modelReady = false;
                rendererReady = false;
                if (viewer != null) {
                    try { viewer.destroy(); } catch (Exception ignored) { }
                }
                viewer = null;
                asset = null;
                animator = null;
            }
        }
        hud.invalidate();
        choreographer.postFrameCallback(this);
    }

    private void updateSimulation(float dt) {
        if (bannerTime > 0f) bannerTime = Math.max(0f, bannerTime - dt);
        if (messageTime > 0f) messageTime = Math.max(0f, messageTime - dt);
        if (hitFlashTime > 0f) hitFlashTime = Math.max(0f, hitFlashTime - dt);
        if (matchOver) return;
        if (bannerTime > 0f) {
            // Keep both idle loops advancing while the round-intro banner is visible.
            updateActorTimers(player, dt);
            updateActorTimers(cpu, dt);
            return;
        }
        if (hud.moveAxis != 0f) playerMoveHeld += dt;

        roundTimer = Math.max(0f, roundTimer - dt);
        updateActorTimers(player, dt);
        updateActorTimers(cpu, dt);

        if (!player.knockedOut && !player.blocking && playerMoveHeld > 0f) {
            player.running = playerMoveHeld > 0.48f;
            float speed = player.running ? 2.45f : 1.55f;
            player.x += getMoveAxis() * speed * dt;
            player.moving = Math.abs(getMoveAxis()) > 0.1f;
        } else {
            player.moving = false;
            player.running = false;
        }

        updateCpu(dt);
        separateFighters();
        processAttack(player, cpu);
        processAttack(cpu, player);
        applyRootTransforms();

        if (player.hp <= 0f || cpu.hp <= 0f) {
            finishRound(player.hp <= 0f, cpu.hp <= 0f);
        } else if (roundTimer <= 0f) {
            if (player.hp > cpu.hp) finishRound(false, true);
            else if (cpu.hp > player.hp) finishRound(true, false);
            else finishRoundByTiebreak();
        }
    }

    private float getMoveAxis() {
        return hud.moveAxis;
    }

    private void updateActorTimers(Fighter f, float dt) {
        if (f.invulnerable > 0f) f.invulnerable = Math.max(0f, f.invulnerable - dt);
        if (f.comboWindow > 0f) f.comboWindow = Math.max(0f, f.comboWindow - dt);
        if (f.actionTime > 0f) {
            f.actionTime = Math.max(0f, f.actionTime - dt);
            f.clipTime += dt;
            if (f.action == JUMP && f.actionDuration > 0f) {
                float phase = clamp(f.clipTime / f.actionDuration, 0f, 1f);
                f.vertical = 0.82f * 4f * phase * (1f - phase);
            } else {
                f.vertical = 0f;
            }
            if (f.actionTime <= 0f && f.action != IDLE && f.action != WALK && f.action != RUN) {
                f.action = IDLE;
                f.clipTime = 0f;
                f.blocking = false;
                f.airborne = false;
                f.vertical = 0f;
                f.attackPending = false;
            }
        } else if (f.action == IDLE || f.action == WALK || f.action == RUN || f.action == BLOCK) {
            f.clipTime += dt;
            f.vertical = 0f;
        }
    }

    private void updateCpu(float dt) {
        if (cpu.knockedOut) return;
        float distance = player.x - cpu.x;
        float absolute = Math.abs(distance);
        if (cpu.action == HIT || cpu.action == KO || cpu.action == VICTORY || cpu.action == SPECIAL
                || cpu.action == HEAVY || cpu.action == KICK || cpu.action == JAB || cpu.action == CROSS
                || cpu.action == DODGE || cpu.action == JUMP
                || (cpu.action == BLOCK && cpu.actionTime > 0f)) return;

        if (absolute > 0.98f) {
            float direction = distance > 0f ? 1f : -1f;
            cpu.x += direction * (absolute > 1.9f ? 2.55f : 1.72f) * dt;
            cpu.moving = true;
            cpu.running = absolute > 2.0f;
            int locomotion = cpu.running ? RUN : WALK;
            if (cpu.action != locomotion) cpu.clipTime = 0f;
            cpu.action = locomotion;
            return;
        }

        cpu.moving = false;
        cpu.running = false;
        if (cpu.action == WALK || cpu.action == RUN) {
            cpu.action = IDLE;
            cpu.clipTime = 0f;
        }
        boolean playerWindup = player.action == JAB || player.action == CROSS
                || player.action == HEAVY || player.action == KICK || player.action == SPECIAL;
        if (playerWindup && absolute < 1.45f && cpu.actionTime <= 0f
                && random.nextFloat() < 0.24f) {
            if (random.nextFloat() < 0.72f) {
                playAction(cpu, BLOCK, 0.38f, 0, 0, 0, false);
            } else {
                playAction(cpu, DODGE, 0.58f, 0, 0, 0, false);
                cpu.invulnerable = 0.28f;
                cpu.x += cpu.x < player.x ? 0.28f : -0.28f;
            }
            return;
        }

        cpuThink -= dt;
        if (cpuThink > 0f) {
            if (random.nextFloat() < 0.012f) playAction(cpu, BLOCK, 0.42f, 0, 0, 0, false);
            return;
        }

        cpuThink = 0.34f + random.nextFloat() * 0.48f;
        float roll = random.nextFloat();
        // Doom has his own combat loop: pressure, guard, evade, combo and spend meter.
        if (cpu.meter >= 65f && roll < 0.30f) {
            cpu.meter = 0f;
            attack(cpu, SPECIAL);
        } else if (roll < 0.16f) {
            playAction(cpu, BLOCK, 0.54f, 0, 0, 0, false);
        } else if (roll < 0.25f) {
            playAction(cpu, DODGE, 0.58f, 0, 0, 0, false);
            cpu.invulnerable = 0.28f;
            cpu.x += cpu.x < player.x ? 0.28f : -0.28f;
        } else if (roll < 0.47f) {
            attack(cpu, KICK);
        } else if (roll < 0.70f) {
            attack(cpu, HEAVY);
        } else if (roll < 0.89f) {
            attack(cpu, CROSS);
        } else {
            attack(cpu, JAB);
        }
    }

    private void separateFighters() {
        player.x = clamp(player.x, -2.35f, 2.35f);
        cpu.x = clamp(cpu.x, -2.35f, 2.35f);
        float delta = cpu.x - player.x;
        float distance = Math.abs(delta);
        if (distance < 0.76f) {
            float push = (0.76f - distance) * 0.5f;
            float direction = delta >= 0f ? 1f : -1f;
            player.x -= direction * push;
            cpu.x += direction * push;
        }
        player.x = clamp(player.x, -2.35f, 2.35f);
        cpu.x = clamp(cpu.x, -2.35f, 2.35f);
    }

    private void updateCameraEffects(float dt) {
        if (viewer == null) return;
        if (cameraShakeTime > 0f) {
            cameraShakeTime = Math.max(0f, cameraShakeTime - dt);
            float fade = cameraShakeTime / 0.14f;
            float offsetX = (float)Math.sin(elapsed * 145f) * cameraShakeStrength * fade;
            float offsetY = (float)Math.cos(elapsed * 111f) * cameraShakeStrength * 0.38f * fade;
            viewer.getCamera().lookAt(offsetX, 1.05 + offsetY, 4.65,
                    0.0, 0.95, 0.0, 0.0, 1.0, 0.0);
            cameraWasShaking = true;
        } else if (cameraWasShaking) {
            viewer.getCamera().lookAt(0.0, 1.05, 4.65,
                    0.0, 0.95, 0.0, 0.0, 1.0, 0.0);
            cameraWasShaking = false;
            cameraShakeStrength = 0f;
        }
    }

    private void processAttack(Fighter attacker, Fighter defender) {
        if (!attacker.attackPending || attacker.hitConnected || attacker.knockedOut) return;
        if (attacker.clipTime < attacker.hitAt) return;
        attacker.hitConnected = true;
        float distance = Math.abs(attacker.x - defender.x);
        if (distance > attacker.attackRange || defender.invulnerable > 0f || defender.knockedOut) return;

        boolean blocked = defender.blocking || defender.action == BLOCK;
        float damage = FightRules.resolveDamage(attacker.attackDamage, blocked,
                defender.airborne, attacker.action == SPECIAL);
        if (blocked) {
            defender.meter = Math.min(100f, defender.meter + 9f);
            hitStopTime = Math.max(hitStopTime, 0.022f);
            cameraShakeTime = 0.08f;
            cameraShakeStrength = 0.028f;
            message = "BLOQUEIO";
            messageTime = 0.45f;
        } else {
            message = attacker == player ? "ACERTO!" : "GOLPE DO DESTINO";
            messageTime = 0.42f;
            defender.action = HIT;
            defender.clipTime = 0f;
            defender.actionTime = 0.38f;
            defender.actionDuration = 0.38f;
            defender.blocking = false;
            defender.airborne = false;
            defender.attackPending = false;
            defender.hitConnected = true;
            defender.invulnerable = 0.12f;
            defender.x += attacker.x < defender.x ? 0.14f : -0.14f;
            hitFlashTime = 0.18f;
            hitFlashX = attacker == player ? 0.60f : 0.40f;
            hitFlashY = 0.49f - defender.vertical * 0.10f;
            hitStopTime = Math.max(hitStopTime, 0.055f);
            cameraShakeTime = 0.14f;
            cameraShakeStrength = 0.065f;
        }
        defender.hp = Math.max(0f, defender.hp - damage);
        attacker.meter = Math.min(100f, attacker.meter + (damage > 3f ? 13f : 5f));
    }

    private void finishRoundByTiebreak() {
        int winner = FightRules.compareRound(player.hp, cpu.hp, player.meter, cpu.meter);
        if (winner == FightRules.PLAYER_WINS) finishRound(false, true);
        else finishRound(true, false);
    }

    private void finishRound(boolean playerLost, boolean cpuLost) {
        if (matchOver) return;
        if (playerLost && cpuLost) {
            if (player.hp <= cpu.hp) playerLost = true;
            else playerLost = false;
        }
        player.knockedOut = playerLost;
        cpu.knockedOut = cpuLost;
        if (playerLost) cpuRounds++;
        else playerRounds++;

        if (playerRounds >= 2 || cpuRounds >= 2) {
            matchOver = true;
            paused = false;
            if (playerRounds > cpuRounds) {
                player.action = VICTORY;
                cpu.action = KO;
                playClip(player, VICTORY, "Victory");
                playClip(cpu, KO, "Ko");
                banner = "DEADPOOL VENCEU";
            } else {
                cpu.action = VICTORY;
                player.action = KO;
                playClip(cpu, VICTORY, "Victory");
                playClip(player, KO, "Ko");
                banner = "DOUTOR DESTINO VENCEU";
            }
            bannerTime = 999f;
            message = "TOQUE NO CENTRO PARA JOGAR NOVAMENTE";
            messageTime = 999f;
        } else {
            banner = playerLost ? "ROUND PARA O DOUTOR DESTINO" : "ROUND PARA DEADPOOL";
            bannerTime = 1.8f;
            roundNumber++;
            startRoundAfterBanner();
        }
    }

    private void startRoundAfterBanner() {
        // The score is retained while health, positions and timers reset after the banner.
        player.x = -1.18f;
        cpu.x = 1.18f;
        player.hp = 100f;
        cpu.hp = 100f;
        player.meter = 0f;
        cpu.meter = 0f;
        resetFighter(player);
        resetFighter(cpu);
        roundTimer = 99f;
        cpuThink = 1.05f;
        playerMoveHeld = 0f;
        hud.moveAxis = 0f;
        hud.blockHeld = false;
        applyRootTransforms();
    }

    private void attack(Fighter fighter, int type) {
        if (fighter.actionTime > 0f && fighter.action != IDLE && fighter.action != WALK
                && fighter.action != RUN && fighter.action != BLOCK) return;
        FightRules.AttackSpec spec = FightRules.attack(type);
        if (spec == null) return;
        fighter.moving = false;
        fighter.running = false;
        playAction(fighter, type, spec.duration, spec.hitTime,
                spec.damage, spec.range, true);
    }

    private void playAction(Fighter fighter, int action, float duration, float hitAt,
                            float damage, float range, boolean attack) {
        fighter.action = action;
        fighter.clipTime = 0f;
        fighter.actionTime = duration;
        fighter.actionDuration = duration;
        fighter.hitAt = hitAt;
        fighter.attackDamage = damage;
        fighter.attackRange = range;
        fighter.attackPending = attack;
        fighter.hitConnected = false;
        fighter.blocking = action == BLOCK;
        fighter.airborne = action == JUMP;
    }

    private void playClip(Fighter fighter, int action, String suffix) {
        fighter.action = action;
        fighter.clipTime = 0f;
        fighter.actionTime = 999f;
        fighter.blocking = false;
        fighter.attackPending = false;
    }

    private void doPlayerAction(int action) {
        if (!active || paused || matchOver || !modelReady) return;
        if (player.actionTime > 0f && player.action != IDLE && player.action != WALK
                && player.action != RUN && player.action != BLOCK) return;
        if (action == SPECIAL && player.meter < 100f) {
            message = "ESPECIAL PRECISA DE 100% DE ENERGIA";
            messageTime = 0.85f;
            return;
        }
        if (action == SPECIAL) player.meter = 0f;
        if (action == JAB && player.comboWindow > 0f) {
            player.comboStep = (player.comboStep + 1) % 3;
            attack(player, player.comboStep == 0 ? JAB : player.comboStep == 1 ? CROSS : HEAVY);
        } else if (action == JAB) {
            player.comboStep = 0;
            attack(player, JAB);
        } else {
            attack(player, action);
        }
        if (action == JAB || action == CROSS) player.comboWindow = 0.85f;
        if (action == DODGE) {
            playAction(player, DODGE, 0.58f, 0, 0, 0, false);
            player.invulnerable = 0.36f;
            player.x += player.x < cpu.x ? -0.34f : 0.34f;
        } else if (action == JUMP) {
            playAction(player, JUMP, 0.82f, 0, 0, 0, false);
            player.invulnerable = 0.16f;
        }
    }

    private void updateAnimations(float dt) {
        if (animator == null) return;
        if (matchOver) {
            player.clipTime += dt;
            cpu.clipTime += dt;
        }
        chooseLocomotion(player, true);
        chooseLocomotion(cpu, false);
        applyActorAnimation(player, dt);
        applyActorAnimation(cpu, dt);
        animator.updateBoneMatrices();
    }

    private void chooseLocomotion(Fighter f, boolean isPlayer) {
        if (f.knockedOut || f.action == VICTORY || f.action == KO || f.action == HIT) return;
        if (f.actionTime > 0f && f.action != IDLE && f.action != WALK && f.action != RUN
                && f.action != BLOCK) return;
        if (f.blocking || (isPlayer && hud.blockHeld)) {
            f.action = BLOCK;
            f.actionTime = 0f;
            return;
        }
        if (f.moving || (!isPlayer && f.action == WALK)) {
            int locomotion = f.running ? RUN : WALK;
            if (f.action != locomotion) f.clipTime = 0f;
            f.action = locomotion;
            f.actionTime = 0f;
        } else if (f.action == WALK || f.action == RUN || f.action == BLOCK) {
            f.action = IDLE;
            f.actionTime = 0f;
            f.clipTime = 0f;
        }
    }

    private static final float ANIMATION_FADE_SECONDS = 0.14f;

    private void applyActorAnimation(Fighter f, float dt) {
        int action = f.action;
        String suffix;
        switch (action) {
            case WALK: suffix = "Walk"; break;
            case RUN: suffix = "Run"; break;
            case JAB: suffix = "Jab"; break;
            case CROSS: suffix = "Cross"; break;
            case HEAVY: suffix = "Heavy"; break;
            case KICK: suffix = "Kick"; break;
            case BLOCK: suffix = "Block"; break;
            case HIT: suffix = "Hit"; break;
            case SPECIAL: suffix = "Special"; break;
            case VICTORY: suffix = "Victory"; break;
            case KO: suffix = "Ko"; break;
            case JUMP: suffix = "Jump"; break;
            case DODGE: suffix = "Dodge"; break;
            default: suffix = "Idle"; break;
        }
        Integer index = animationIds.get(f.prefix + suffix);
        if (index == null) {
            index = animationIds.get(f.prefix + "Idle");
            if (index == null) return;
        }
        if (f.activeAnimationIndex != index) {
            f.previousAnimationIndex = f.activeAnimationIndex;
            f.previousAnimationTime = f.activeAnimationTime;
            f.fadeRemaining = f.previousAnimationIndex >= 0
                    ? ANIMATION_FADE_SECONDS : 0f;
            f.activeAnimationIndex = index;
            f.activeAnimationTime = 0f;
        }

        float duration = Math.max(0.05f, animator.getAnimationDuration(index));
        boolean looping = action == IDLE || action == WALK || action == RUN || action == BLOCK;
        float time = looping ? (f.clipTime % duration) : Math.min(f.clipTime, duration);
        animator.applyAnimation(index, time);

        if (f.previousAnimationIndex >= 0 && f.fadeRemaining > 0f) {
            float previousDuration = Math.max(0.05f,
                    animator.getAnimationDuration(f.previousAnimationIndex));
            float previousTime = Math.min(f.previousAnimationTime, previousDuration);
            float alpha = clamp(1f - f.fadeRemaining / ANIMATION_FADE_SECONDS, 0f, 1f);
            animator.applyCrossFade(f.previousAnimationIndex, previousTime, alpha);
            f.previousAnimationTime += dt;
            f.fadeRemaining = Math.max(0f, f.fadeRemaining - dt);
            if (f.fadeRemaining <= 0f) f.previousAnimationIndex = -1;
        }
        f.activeAnimationTime = time;
    }

    private void applyRootTransforms() {
        if (!rendererReady || viewer == null) return;
        TransformManager tm = viewer.getEngine().getTransformManager();
        float playerYaw = cpu.x >= player.x ? (float)Math.PI * 0.5f : (float)-Math.PI * 0.5f;
        float cpuYaw = player.x >= cpu.x ? (float)Math.PI * 0.5f : (float)-Math.PI * 0.5f;
        // The original Deadpool FBX hierarchy contains a 0.01 unit-conversion scale.
        // Compensate here; 0.78 alone made the rendered character roughly 100x too small.
        tm.setTransform(playerRootInstance, rootMatrix(player.x, player.vertical, playerYaw, 78.0f));
        tm.setTransform(cpuRootInstance, rootMatrix(cpu.x, cpu.vertical, cpuYaw, 1.18f));
    }

    private void applyArenaVisibility() {
        if (!modelReady || viewer == null || cityArenaEntity == 0 || ruinsArenaEntity == 0) return;
        int target = selectedMap == 0 ? cityArenaEntity : ruinsArenaEntity;
        com.google.android.filament.Scene scene = viewer.getScene();
        if (activeArenaEntity == target) return;
        if (activeArenaEntity == 0) {
            scene.removeEntity(cityArenaEntity);
            scene.removeEntity(ruinsArenaEntity);
        } else {
            scene.removeEntity(activeArenaEntity);
        }
        scene.addEntity(target);
        activeArenaEntity = target;
    }

    private float[] rootMatrix(float x, float y, float yaw, float scale) {
        float c = (float)Math.cos(yaw) * scale;
        float s = (float)Math.sin(yaw) * scale;
        return new float[] {
                c, 0f, -s, 0f,
                0f, scale, 0f, 0f,
                s, 0f, c, 0f,
                x, y, 0f, 1f
        };
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    void togglePause() {
        if (matchOver || !active) return;
        paused = !paused;
        hud.invalidate();
    }

    void restartMatch() {
        if (!modelReady) return;
        resetMatch();
        hud.invalidate();
    }

    private final class FightHud extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF barA = new RectF();
        private final RectF barB = new RectF();
        private float moveAxis;
        private boolean blockHeld;

        FightHud(Context context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setClickable(true);
        }

        private void fill(int color) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
        }

        private void text(Canvas c, String value, float x, float y, float size,
                          int color, Paint.Align align, boolean bold) {
            fill(color);
            p.setTextSize(size);
            p.setTextAlign(align);
            p.setTypeface(Typeface.create("sans-serif-condensed",
                    bold ? Typeface.BOLD : Typeface.NORMAL));
            c.drawText(value, x, y, p);
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            if (w <= 0f || h <= 0f) return;

            // Dark vignette strips frame the fight without hiding the 3D character silhouettes.
            p.setShader(new LinearGradient(0, 0, 0, h * 0.26f,
                    new int[]{0xcc05080d, 0x0005080d}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.27f, p);
            p.setShader(null);
            fill(0x99050911);
            c.drawRoundRect(w * 0.39f, h * 0.035f, w * 0.61f, h * 0.155f, 10, 10, p);

            text(c, "DEADPOOL", w * 0.055f, h * 0.073f, h * 0.047f,
                    0xfff2eee7, Paint.Align.LEFT, true);
            text(c, "JOGADOR 1", w * 0.055f, h * 0.118f, h * 0.022f,
                    0xffb9c4c3, Paint.Align.LEFT, false);
            text(c, "DOUTOR DESTINO", w * 0.945f, h * 0.073f, h * 0.047f,
                    0xfff2eee7, Paint.Align.RIGHT, true);
            text(c, "CPU", w * 0.945f, h * 0.118f, h * 0.022f,
                    0xffb9c4c3, Paint.Align.RIGHT, false);

            barA.set(w * 0.055f, h * 0.145f, w * 0.365f, h * 0.187f);
            barB.set(w * 0.635f, h * 0.145f, w * 0.945f, h * 0.187f);
            drawHealth(c, barA, player.hp, false);
            drawHealth(c, barB, cpu.hp, true);

            fill(0xff1a222c);
            c.drawRoundRect(w * 0.055f, h * 0.202f, w * 0.255f, h * 0.218f, 4, 4, p);
            c.drawRoundRect(w * 0.745f, h * 0.202f, w * 0.945f, h * 0.218f, 4, 4, p);
            fill(0xff42c2d5);
            c.drawRoundRect(w * 0.055f, h * 0.202f,
                    w * (0.055f + 0.20f * player.meter / 100f), h * 0.218f, 4, 4, p);
            fill(0xff70c08e);
            c.drawRoundRect(w * (0.945f - 0.20f * cpu.meter / 100f), h * 0.202f,
                    w * 0.945f, h * 0.218f, 4, 4, p);

            text(c, "R" + roundNumber, w * 0.5f, h * 0.078f, h * 0.032f,
                    0xffffc28a, Paint.Align.CENTER, true);
            text(c, String.format(java.util.Locale.US, "%02d", Math.max(0, (int)Math.ceil(roundTimer))),
                    w * 0.5f, h * 0.135f, h * 0.052f, 0xffffffff, Paint.Align.CENTER, true);
            text(c, playerRounds + "  —  " + cpuRounds, w * 0.5f, h * 0.183f,
                    h * 0.023f, 0xffb8c5c5, Paint.Align.CENTER, true);

            text(c, selectedMap == 0 ? "CIDADE NEON" : "BASE DOS VINGADORES EM RUÍNAS",
                    w * 0.5f, h * 0.245f, h * 0.018f, 0xffa9b7b8, Paint.Align.CENTER, true);
            if (hitFlashTime > 0f) {
                float pulse = 1f - hitFlashTime / 0.18f;
                float radius = h * (0.018f + pulse * 0.06f);
                fill(0x99ffc879);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(h * 0.006f);
                c.drawCircle(w * hitFlashX, h * hitFlashY, radius, p);
                c.drawCircle(w * hitFlashX, h * hitFlashY, radius * 0.55f, p);
                p.setStyle(Paint.Style.FILL);
            }
            if (messageTime > 0f && !message.isEmpty()) {
                text(c, message, w * 0.5f, h * 0.30f, h * 0.035f,
                        0xffffd5a5, Paint.Align.CENTER, true);
            }
            if (bannerTime > 0f && !banner.isEmpty()) {
                float alpha = matchOver ? 255f : Math.min(255f, bannerTime * 200f + 55f);
                fill(((int)alpha << 24) | 0x00101721);
                c.drawRoundRect(w * 0.28f, h * 0.36f, w * 0.72f, h * 0.51f, 14, 14, p);
                text(c, banner, w * 0.5f, h * 0.445f, h * 0.052f,
                        0xffffe7c7, Paint.Align.CENTER, true);
            }

            drawControls(c, w, h);
            if (!modelReady) {
                fill(0xcc05080d);
                c.drawRect(w * 0.19f, h * 0.35f, w * 0.81f, h * 0.67f, p);
                String status = loading ? "PREPARANDO CENA 3D..." : !rendererReady
                        ? "TOQUE PARA TENTAR CARREGAR NOVAMENTE"
                        : "CARREGANDO LUTADORES 3D  " + (int)(modelProgress * 100f) + "%";
                text(c, status, w * 0.5f, h * 0.46f, h * 0.032f,
                        0xffffffff, Paint.Align.CENTER, true);
                fill(0xff27313b);
                c.drawRoundRect(w * 0.31f, h * 0.515f, w * 0.69f, h * 0.535f, 6, 6, p);
                fill(0xff44b9bd);
                c.drawRoundRect(w * 0.31f, h * 0.515f,
                        w * (0.31f + 0.38f * modelProgress), h * 0.535f, 6, 6, p);
                if (!loadError.isEmpty()) {
                    String detail = loadError.length() > 76 ? loadError.substring(0, 76) : loadError;
                    text(c, detail, w * 0.5f, h * 0.59f, h * 0.018f,
                            0xffffb9ae, Paint.Align.CENTER, false);
                }
            }
            if (paused) drawModal(c, w, h, "PAUSADO", "TOQUE NO BOTÃO CENTRAL PARA CONTINUAR");
            if (matchOver) drawModal(c, w, h, banner, "TOQUE NO CENTRO PARA JOGAR NOVAMENTE");
        }

        private void drawHealth(Canvas c, RectF r, float hp, boolean reverse) {
            fill(0xff19232d);
            c.drawRoundRect(r, 6, 6, p);
            float ratio = clamp(hp / 100f, 0f, 1f);
            int color = ratio > 0.55f ? 0xff49bd87 : ratio > 0.25f ? 0xffd9ad4a : 0xffd95152;
            fill(color);
            RectF f = new RectF(r);
            if (reverse) f.left = f.right - r.width() * ratio;
            else f.right = f.left + r.width() * ratio;
            c.drawRoundRect(f, 6, 6, p);
        }

        private void drawControls(Canvas c, float w, float h) {
            // The lower HUD remains translucent so the actual 3D models stay visible.
            button(c, w * 0.105f, h * 0.865f, h * 0.075f, "◀", 0xff263847);
            button(c, w * 0.235f, h * 0.865f, h * 0.075f, "▶", 0xff263847);
            float dodgeX = controlScheme == 0 ? 0.475f : 0.585f;
            float jumpX = controlScheme == 0 ? 0.585f : 0.475f;
            button(c, w * dodgeX, h * 0.855f, h * 0.067f, "ESQ", 0xff293a48);
            button(c, w * jumpX, h * 0.855f, h * 0.067f, "PULO", 0xff293a48);
            button(c, w * 0.710f, h * 0.705f, h * 0.078f, "SOCO", 0xff8d2e3a);
            button(c, w * 0.875f, h * 0.705f, h * 0.078f, "FORTE", 0xff9b4a27);
            button(c, w * 0.710f, h * 0.900f, h * 0.078f, "CHUTE", 0xff395c93);
            button(c, w * 0.875f, h * 0.900f, h * 0.078f, "DEF", 0xff346c59);
            button(c, w * 0.965f, h * 0.510f, h * 0.063f, "ESP", 0xff8c652b);
            button(c, w * 0.965f, h * 0.110f, h * 0.043f, "II", 0xff26313d);
            text(c, "SEGURE PARA CORRER", w * 0.17f, h * 0.975f, h * 0.017f,
                    0xffd3d9d7, Paint.Align.CENTER, false);
            text(c, "100% = ESPECIAL", w * 0.885f, h * 0.986f, h * 0.015f,
                    0xffe8cf9b, Paint.Align.CENTER, false);
        }

        private void button(Canvas c, float x, float y, float r, String label, int color) {
            fill(0x99050a11);
            c.drawCircle(x + 2, y + 3, r + 2, p);
            fill(color);
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f);
            p.setColor(0xffd9d9d0);
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.FILL);
            text(c, label, x, y + r * 0.22f, r * (label.length() > 4 ? 0.36f : 0.48f),
                    0xffffffff, Paint.Align.CENTER, true);
        }

        private void drawModal(Canvas c, float w, float h, String title, String subtitle) {
            fill(0xaa02050a);
            c.drawRect(0, 0, w, h, p);
            fill(0xee101a25);
            c.drawRoundRect(w * 0.25f, h * 0.34f, w * 0.75f, h * 0.64f, 18, 18, p);
            text(c, title, w * 0.5f, h * 0.455f, h * 0.060f, 0xffffdfbb,
                    Paint.Align.CENTER, true);
            text(c, subtitle, w * 0.5f, h * 0.545f, h * 0.025f, 0xffe3e8e5,
                    Paint.Align.CENTER, false);
        }

        private int hit(float x, float y, float w, float h) {
            if (x > w * 0.925f && y < h * 0.20f) return 99;
            if (x < w * 0.17f && y > h * 0.75f) return -1;
            if (x >= w * 0.17f && x < w * 0.31f && y > h * 0.75f) return -2;
            float dodgeLeft = controlScheme == 0 ? 0.43f : 0.535f;
            float dodgeRight = controlScheme == 0 ? 0.53f : 0.64f;
            float jumpLeft = controlScheme == 0 ? 0.535f : 0.43f;
            float jumpRight = controlScheme == 0 ? 0.64f : 0.53f;
            if (x > w * dodgeLeft && x < w * dodgeRight && y > h * 0.75f) return DODGE;
            if (x > w * jumpLeft && x < w * jumpRight && y > h * 0.75f) return JUMP;
            if (x > w * 0.64f && x < w * 0.79f && y > h * 0.61f && y < h * 0.81f) return JAB;
            if (x > w * 0.80f && x < w * 0.95f && y > h * 0.61f && y < h * 0.81f) return HEAVY;
            if (x > w * 0.64f && x < w * 0.79f && y > h * 0.81f) return KICK;
            if (x > w * 0.80f && x < w * 0.95f && y > h * 0.81f) return BLOCK;
            if (x > w * 0.915f && y > h * 0.39f && y < h * 0.64f) return SPECIAL;
            return 0;
        }

        private void applyHeldPointers(MotionEvent e) {
            boolean left = false, right = false, block = false;
            for (int i = 0; i < e.getPointerCount(); i++) {
                int masked = e.getActionMasked();
                if ((masked == MotionEvent.ACTION_POINTER_UP && i == e.getActionIndex())
                        || masked == MotionEvent.ACTION_UP || masked == MotionEvent.ACTION_CANCEL) continue;
                int action = hit(e.getX(i), e.getY(i), getWidth(), getHeight());
                if (action == -1) left = true;
                if (action == -2) right = true;
                if (action == BLOCK) block = true;
            }
            moveAxis = left == right ? 0f : left ? -1f : 1f;
            blockHeld = block;
            if (moveAxis == 0f) playerMoveHeld = 0f;
            if (!blockHeld && player.blocking) {
                player.blocking = false;
                if (player.action == BLOCK) {
                    player.action = IDLE;
                    player.actionTime = 0f;
                    player.clipTime = 0f;
                }
            }
            if (blockHeld && player.action != BLOCK && player.actionTime <= 0f) {
                playAction(player, BLOCK, 0f, 0, 0, 0, false);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX(), y = e.getY();
            int action = hit(x, y, getWidth(), getHeight());
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN
                    || e.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) {
                if (!rendererReady && !loading) {
                    loadError = "";
                    initializeRenderer();
                    invalidate();
                    return true;
                }
                if (!modelReady) return true;
                if (paused) {
                    paused = false;
                    invalidate();
                    return true;
                }
                if (matchOver) {
                    restartMatch();
                    return true;
                }
                if (action == 99) {
                    togglePause();
                    return true;
                }
                if (action == DODGE || action == JUMP || action == JAB || action == CROSS
                        || action == HEAVY || action == KICK || action == SPECIAL) {
                    doPlayerAction(action);
                }
                applyHeldPointers(e);
                invalidate();
                return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE
                    || e.getActionMasked() == MotionEvent.ACTION_POINTER_UP
                    || e.getActionMasked() == MotionEvent.ACTION_UP
                    || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                applyHeldPointers(e);
                if (e.getActionMasked() == MotionEvent.ACTION_UP
                        || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                    moveAxis = 0f;
                    playerMoveHeld = 0f;
                    blockHeld = false;
                    if (player.action == BLOCK) {
                        player.blocking = false;
                        player.action = IDLE;
                        player.actionTime = 0f;
                        player.clipTime = 0f;
                    }
                }
                invalidate();
                return true;
            }
            return true;
        }
    }
}
