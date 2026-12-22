package com.doomsdaybattle;

/** Deterministic combat values shared by the live fight and JVM unit tests. */
public final class FightRules {
    public static final int PLAYER_WINS = 1;
    public static final int CPU_WINS = -1;

    private FightRules() {}

    public static final class AttackSpec {
        public final float damage;
        public final float hitTime;
        public final float range;
        public final float duration;

        private AttackSpec(float damage, float hitTime, float range, float duration) {
            this.damage = damage;
            this.hitTime = hitTime;
            this.range = range;
            this.duration = duration;
        }
    }

    public static AttackSpec attack(int kind) {
        switch (kind) {
            case 3: return new AttackSpec(7.5f, 0.19f, 1.10f, 0.48f);
            case 4: return new AttackSpec(10f, 0.23f, 1.18f, 0.59f);
            case 5: return new AttackSpec(15f, 0.31f, 1.22f, 0.70f);
            case 6: return new AttackSpec(12f, 0.29f, 1.30f, 0.66f);
            case 9: return new AttackSpec(24f, 0.52f, 1.55f, 1.12f);
            default: return null;
        }
    }

    public static float resolveDamage(float baseDamage, boolean blocked,
                                      boolean airborne, boolean special) {
        if (blocked) return Math.max(1.25f, baseDamage * 0.16f);
        if (airborne && !special) return baseDamage * 0.62f;
        return baseDamage;
    }

    public static int compareRound(float playerHp, float cpuHp,
                                   float playerMeter, float cpuMeter) {
        if (playerHp > cpuHp) return PLAYER_WINS;
        if (cpuHp > playerHp) return CPU_WINS;
        return playerMeter >= cpuMeter ? PLAYER_WINS : CPU_WINS;
    }
}
