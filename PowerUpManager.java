/**
 * PowerUpManager class (GUI-free).
 * Owns the worm's special-apple item bar and its timed effects
 * (SPECS.md Section 7, DECISIONS.md steps 10 and 11):
 *
 * <ul>
 *   <li><b>Item bar.</b> Eating a glowing power-up apple stores it in the
 *       bar, which holds only ONE apple at a time — eating a new special
 *       apple replaces whatever was stored. Nothing is applied until the
 *       player chooses to use it (Enter key or a click on the slot).</li>
 *   <li><b>Activation.</b> Using a stored RED apple restores one health
 *       instantly (the caller handles the life itself, since only Player
 *       knows about lives). Using GREEN or YELLOW starts a timed effect
 *       that lasts exactly {@link #EFFECT_DURATION_MS} milliseconds.</li>
 *   <li><b>One timed effect at a time.</b> Activating a second GREEN or
 *       YELLOW apple replaces the running effect and restarts the 5-second
 *       timer (SPECS.md Section 7.2).</li>
 *   <li><b>Reset.</b> Loading a new level clears the stored apple and any
 *       running effect, so nothing carries between levels
 *       (SPECS.md Sections 3.2 and 7).</li>
 * </ul>
 *
 * <p>All timing flows through {@link #advanceTime(long)} with the
 * deltaMs from the game loop, so the whole twist can be tested headlessly
 * without ever waiting in real time.</p>
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class PowerUpManager {
    // Every timed effect lasts exactly this long (SPECS.md Section 7.2)
    public static final long EFFECT_DURATION_MS = 5000;

    // The single apple waiting in the item bar (null when the bar is empty)
    private Apple.AppleType storedItem;
    // The timed effect currently running: GREEN (speed) or YELLOW (slow),
    // or null when none is active. RED is instant, so it never runs here.
    private Apple.AppleType activeEffect;
    // Milliseconds left on the running effect (0 when none is active)
    private long effectRemainingMs;

    /**
     * Stores a special apple in the item bar. The bar holds only one apple,
     * so storing a new one replaces (loses) the apple that was held before.
     *
     * @param type the eaten power-up apple's type (RED, GREEN, or YELLOW)
     */
    public void storeItem(Apple.AppleType type) {
        storedItem = type;
    }

    /**
     * Returns the apple waiting in the item bar, or null when it is empty.
     *
     * @return the stored type or null
     */
    public Apple.AppleType getStoredItem() {
        return storedItem;
    }

    /**
     * Returns true when the item bar holds a usable apple.
     *
     * @return true if an item is stored
     */
    public boolean hasItem() {
        return storedItem != null;
    }

    /**
     * Uses the apple in the item bar, emptying the slot. A GREEN or YELLOW
     * apple starts (or replaces) a 5-second timed effect; a RED apple has
     * no timed effect here — the caller restores a life immediately.
     *
     * @return the type that was just used, or null if the bar was empty
     */
    public Apple.AppleType activate() {
        if (storedItem == null) {
            return null;
        }
        Apple.AppleType used = storedItem;
        storedItem = null;
        if (used == Apple.AppleType.GREEN || used == Apple.AppleType.YELLOW) {
            // Timed effects always restart the 5-second clock, replacing
            // any effect that was already running (SPECS.md 7.2)
            activeEffect = used;
            effectRemainingMs = EFFECT_DURATION_MS;
        }
        return used;
    }

    /**
     * Counts the running timed effect down by deltaMs milliseconds. When
     * the timer reaches zero the effect ends. GamePanel's loop calls this
     * once per tick; tests call it directly.
     *
     * @param deltaMs milliseconds since the previous update
     */
    public void advanceTime(long deltaMs) {
        if (effectRemainingMs > 0) {
            effectRemainingMs -= deltaMs;
            if (effectRemainingMs <= 0) {
                effectRemainingMs = 0;
                activeEffect = null;
            }
        }
    }

    /**
     * Returns true while the GREEN speed effect is running.
     *
     * @return true if the player should move faster
     */
    public boolean isSpeedActive() {
        return activeEffect == Apple.AppleType.GREEN && effectRemainingMs > 0;
    }

    /**
     * Returns true while the YELLOW enemy-slowdown effect is running.
     *
     * @return true if enemies should move slower
     */
    public boolean isSlowActive() {
        return activeEffect == Apple.AppleType.YELLOW && effectRemainingMs > 0;
    }

    /**
     * Returns the milliseconds left on the running timed effect
     * (0 when nothing is active). The HUD turns this into seconds.
     *
     * @return remaining effect time in milliseconds
     */
    public long getEffectRemainingMs() {
        return effectRemainingMs;
    }

    /**
     * Clears the item bar and any running effect. Called whenever a new
     * level is loaded, so stored apples and status effects never carry
     * across levels (player request, SPECS.md Section 3.2).
     */
    public void reset() {
        storedItem = null;
        activeEffect = null;
        effectRemainingMs = 0;
    }
}
