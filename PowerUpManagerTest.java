import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * PowerUpManagerTest class
 * Tests the temporary apple power-up twist (SPECS.md Section 7,
 * DECISIONS.md steps 10-11): the one-slot item bar, manual activation,
 * the exact 5-second timed effects, effect replacement, per-level reset,
 * and how the effects change the Player's and enemies' cooldowns.
 *
 * <p>All timing is driven by explicit deltaMs values, so no test ever
 * waits in real time.</p>
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class PowerUpManagerTest {

    /**
     * A concrete Enemy that always steps right, so the slowdown cooldown
     * can be measured without the White Bird's randomness.
     */
    private static class FixedEnemy extends Enemy {
        /**
         * FixedEnemy constructor.
         *
         * @param col   starting column
         * @param row   starting row
         * @param speed base milliseconds per step
         */
        FixedEnemy(int col, int row, long speed) {
            super(col, row, speed);
        }

        @Override
        protected Direction chooseDirection(Grid grid) {
            return Direction.RIGHT;
        }
    }

    /**
     * Storing a special apple fills the item bar, and activating it
     * empties the bar and starts the 5-second effect (GREEN case).
     */
    @Test
    public void storeThenActivateStartsFiveSecondEffect() {
        PowerUpManager mgr = new PowerUpManager();

        assertFalse(mgr.hasItem());
        mgr.storeItem(Apple.AppleType.GREEN);
        assertTrue(mgr.hasItem());
        assertEquals(Apple.AppleType.GREEN, mgr.getStoredItem());

        Apple.AppleType used = mgr.activate();
        assertEquals(Apple.AppleType.GREEN, used);
        // The slot is consumed by use
        assertFalse(mgr.hasItem());
        assertTrue(mgr.isSpeedActive());
        assertEquals(PowerUpManager.EFFECT_DURATION_MS,
                mgr.getEffectRemainingMs());
    }

    /**
     * The item bar holds only ONE apple: storing a second one replaces
     * the first instead of stacking.
     */
    @Test
    public void itemBarHoldsOnlyOneAppleAtATime() {
        PowerUpManager mgr = new PowerUpManager();

        mgr.storeItem(Apple.AppleType.RED);
        mgr.storeItem(Apple.AppleType.YELLOW);

        assertEquals(Apple.AppleType.YELLOW, mgr.getStoredItem());
    }

    /**
     * A timed effect lasts exactly 5000 ms: it is still running 1 ms
     * before the end and gone at the 5000 ms mark (SPECS.md 7.2).
     */
    @Test
    public void effectExpiresAfterExactlyFiveSeconds() {
        PowerUpManager mgr = new PowerUpManager();
        mgr.storeItem(Apple.AppleType.YELLOW);
        mgr.activate();

        mgr.advanceTime(PowerUpManager.EFFECT_DURATION_MS - 1);
        assertTrue(mgr.isSlowActive(), "still active 1 ms before expiry");
        assertEquals(1, mgr.getEffectRemainingMs());

        mgr.advanceTime(1);
        assertFalse(mgr.isSlowActive(), "expired at exactly 5000 ms");
        assertEquals(0, mgr.getEffectRemainingMs());
    }

    /**
     * Activating a different timed apple REPLACES the running effect and
     * restarts the full 5-second timer (SPECS.md 7.2): here GREEN runs
     * for 3 seconds, then YELLOW takes over with a fresh clock.
     */
    @Test
    public void newTimedEffectReplacesAndRestartsTimer() {
        PowerUpManager mgr = new PowerUpManager();
        mgr.storeItem(Apple.AppleType.GREEN);
        mgr.activate();
        mgr.advanceTime(3000);
        assertTrue(mgr.isSpeedActive());

        mgr.storeItem(Apple.AppleType.YELLOW);
        mgr.activate();

        assertFalse(mgr.isSpeedActive(), "speed must be replaced");
        assertTrue(mgr.isSlowActive(), "slow must now be running");
        assertEquals(PowerUpManager.EFFECT_DURATION_MS,
                mgr.getEffectRemainingMs(), "timer must restart at 5000 ms");
    }

    /**
     * RED health is instant: activating it consumes the slot but starts
     * no timed effect (the caller restores the life on the Player).
     */
    @Test
    public void redAppleActivatesWithoutTimedEffect() {
        PowerUpManager mgr = new PowerUpManager();
        mgr.storeItem(Apple.AppleType.RED);

        Apple.AppleType used = mgr.activate();

        assertEquals(Apple.AppleType.RED, used);
        assertFalse(mgr.hasItem());
        assertFalse(mgr.isSpeedActive());
        assertFalse(mgr.isSlowActive());
        assertEquals(0, mgr.getEffectRemainingMs());
    }

    /**
     * reset() — called whenever a new level loads — clears both the
     * stored apple and any running effect so nothing carries across
     * levels.
     */
    @Test
    public void resetClearsItemAndActiveEffect() {
        PowerUpManager mgr = new PowerUpManager();
        mgr.storeItem(Apple.AppleType.GREEN);
        mgr.activate();
        // Store another apple too, then wipe everything
        mgr.storeItem(Apple.AppleType.YELLOW);

        mgr.reset();

        assertFalse(mgr.hasItem());
        assertNull(mgr.getStoredItem());
        assertFalse(mgr.isSpeedActive());
        assertFalse(mgr.isSlowActive());
        assertEquals(0, mgr.getEffectRemainingMs());
    }

    /**
     * Activating an empty item bar does nothing and reports null.
     */
    @Test
    public void activateOnEmptyBarIsNoOp() {
        PowerUpManager mgr = new PowerUpManager();

        assertNull(mgr.activate());
        assertFalse(mgr.isSpeedActive());
        assertFalse(mgr.isSlowActive());
    }

    /**
     * The GREEN speed effect makes the worm step at the FAST cooldown:
     * the worm starts ready, so one millisecond finishes the first step
     * and only FAST_COOLDOWN_MS more finishes the second one — much
     * sooner than the normal 350 ms cooldown would allow.
     */
    @Test
    public void speedEffectMakesTheWormStepFaster() {
        Grid grid = new Grid(10, 1, 64, 10 * 64, 64);
        Player p = new Player(0, 0);
        p.pressDirection(Direction.RIGHT);
        p.setSpeedActive(true);

        // The worm spawns "ready" (stepElapsed = base cooldown), so the
        // very first tick completes a step and leaves the timer at
        // MOVE_COOLDOWN_MS + 1 - FAST_COOLDOWN_MS = 131 ms into the next.
        p.update(1, grid);
        assertEquals(1, p.getCol());
        // 88 more ms is still 1 ms short of the 220 ms fast cooldown...
        p.update(88, grid);
        assertEquals(1, p.getCol(), "must not have stepped early");
        // ...and one more millisecond finishes the second step.
        p.update(1, grid);
        assertEquals(2, p.getCol());
        assertTrue(p.isSpeedActive());
    }

    /**
     * The YELLOW slowdown stretches an enemy's step to 1.5x its base
     * cooldown (SPECS.md 4.4) without changing the reported base value.
     */
    @Test
    public void slowEffectStretchesEnemyCooldown() {
        Grid grid = new Grid(20, 1, 64, 20 * 64, 64);
        FixedEnemy enemy = new FixedEnemy(0, 0, 400);
        enemy.setSlowed(true);
        assertEquals(400, enemy.getMoveCooldownMs(),
                "base cooldown is untouched by the flag");
        assertTrue(enemy.isSlowed());

        // The enemy also starts ready: 600 ms (= 400 * 1.5) finishes the
        // first step and leaves the timer at 400 ms into the next one.
        enemy.update(600, grid);
        assertEquals(1, enemy.getCol());
        // 199 more ms has not reached the slowed 600 ms cooldown yet...
        enemy.update(199, grid);
        assertEquals(1, enemy.getCol(), "slowed enemy must not step early");
        // ...the 600 ms mark lets it step.
        enemy.update(1, grid);
        assertEquals(2, enemy.getCol());
    }
}
