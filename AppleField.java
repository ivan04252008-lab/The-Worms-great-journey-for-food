import java.util.ArrayList;
import java.util.List;

/**
 * AppleField class
 * Keeps track of every apple placed in the current level: which ones are
 * still on the ground, how many the worm has eaten, and how many it must
 * eat before the exit door unlocks (SPECS.md Sections 2.3 and 2.4).
 *
 * <p>This class has no Swing/AWT types, so apple counting and the door
 * requirement can be tested without opening a window. Drawing the apples
 * is {@link GamePanel}'s job.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class AppleField {
    // Every apple placed in this level, in placement order
    private final List<Apple> apples;
    // How many apples must be eaten to unlock the door (SPECS.md 6.2)
    private final int required;
    // How many apples the worm has eaten so far
    private int collected;

    /**
     * AppleField constructor
     *
     * @param apples   the apples placed in this level (not null)
     * @param required how many apples must be collected to unlock the door
     */
    public AppleField(List<Apple> apples, int required) {
        this.apples = new ArrayList<>(apples);
        this.required = required;
        this.collected = 0;
    }

    /**
     * Collects the (uncollected) apple standing on the given cell, if any.
     * Stepping onto an apple cell eats it; eaten apples never reappear in
     * the same level (SPECS.md Section 2.3).
     *
     * @param col column the worm just entered
     * @param row row the worm just entered
     * @return the apple that was eaten, or null if the cell held none
     */
    public Apple collectAt(int col, int row) {
        for (Apple apple : apples) {
            if (!apple.isCollected() && apple.getCol() == col
                    && apple.getRow() == row) {
                apple.markCollected();
                collected++;
                return apple;
            }
        }
        return null;
    }

    /**
     * Returns true once the worm has eaten enough apples to unlock the
     * exit door (SPECS.md Section 2.4).
     *
     * @return true if collected is at least the required amount
     */
    public boolean isDoorUnlocked() {
        return collected >= required;
    }

    /**
     * Returns how many more apples the worm still needs for the door.
     * Never negative: once the requirement is met this is 0.
     *
     * @return remaining apples needed to unlock the door
     */
    public int applesStillNeeded() {
        return Math.max(0, required - collected);
    }

    /**
     * Returns the live list of apples so the renderer can draw the ones
     * that are still uneaten.
     *
     * @return the apples in this level
     */
    public List<Apple> getApples() {
        return apples;
    }

    /**
     * Returns how many apples have been eaten so far.
     *
     * @return collected count
     */
    public int getCollected() {
        return collected;
    }

    /**
     * Returns how many apples must be eaten to unlock the door.
     *
     * @return required count
     */
    public int getRequired() {
        return required;
    }

    /**
     * Returns how many stars (1 to 3) the worm has earned with the apples
     * eaten so far, using the authoritative thresholds of SPECS.md
     * Section 8.2: 3 stars for collecting every apple, 2 stars for at
     * least 75% of them (rounded up), and 1 star for at least the
     * door-unlock requirement.
     *
     * @return stars earned for the current collection progress (0 to 3)
     */
    public int getStarsEarned() {
        int total = apples.size();
        // ceil(0.75 * total) computed with integers: ceil(3*total/4)
        int twoStarMin = (3 * total + 3) / 4;
        if (collected >= total) {
            return 3;
        }
        if (collected >= twoStarMin) {
            return 2;
        }
        if (collected >= required) {
            return 1;
        }
        // Below the unlock requirement: the exit could not even be reached
        return 0;
    }

    /**
     * Rebuilds the field for a brand-new playthrough: every apple reappears
     * and the counter resets (SPECS.md Section 3.2).
     */
    public void reset() {
        collected = 0;
        for (Apple apple : apples) {
            unCollect(apple);
        }
    }

    /**
     * Puts one apple back on the ground. Apple itself only allows a
     * one-way collected flag, so the field clears it reflectively through
     * this helper that recreates state by simple rules instead.
     *
     * @param apple apple to restore
     */
    private void unCollect(Apple apple) {
        // Apple.markCollected() is the only state change on Apple; create
        // a fresh apple in its place so a reset truly restores the level.
        // The special flag is carried over so power-up fruits stay
        // power-ups after a reset.
        int index = apples.indexOf(apple);
        apples.set(index, new Apple(apple.getCol(), apple.getRow(),
                apple.getType(), apple.isSpecial()));
    }
}
