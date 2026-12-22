package com.doomsdaybattle;

import org.junit.Test;
import static org.junit.Assert.*;

public final class FightRulesTest {
    @Test public void attackDataContainsTimingAndReach() {
        FightRules.AttackSpec jab = FightRules.attack(3);
        FightRules.AttackSpec kick = FightRules.attack(6);
        FightRules.AttackSpec special = FightRules.attack(9);
        assertNotNull(jab);
        assertNotNull(kick);
        assertNotNull(special);
        assertEquals(7.5f, jab.damage, 0.001f);
        assertEquals(1.30f, kick.range, 0.001f);
        assertTrue(special.duration > kick.duration);
        assertNull(FightRules.attack(99));
    }

    @Test public void blockingReducesDamageButNeverMakesItNegative() {
        assertEquals(1.25f, FightRules.resolveDamage(7.5f, true, false, false), 0.001f);
        assertEquals(2.4f, FightRules.resolveDamage(15f, true, false, false), 0.001f);
    }

    @Test public void jumpingReducesNonSpecialDamage() {
        assertEquals(6.2f, FightRules.resolveDamage(10f, false, true, false), 0.001f);
        assertEquals(24f, FightRules.resolveDamage(24f, false, true, true), 0.001f);
    }

    @Test public void roundWinnerUsesHealthThenMeter() {
        assertEquals(FightRules.PLAYER_WINS, FightRules.compareRound(70f, 50f, 0f, 100f));
        assertEquals(FightRules.CPU_WINS, FightRules.compareRound(40f, 40f, 10f, 30f));
        assertEquals(FightRules.PLAYER_WINS, FightRules.compareRound(40f, 40f, 30f, 10f));
    }
}
