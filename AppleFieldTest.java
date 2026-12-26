import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * AppleFieldTest class
 * JUnit tests for the level's apple tracking (DECISIONS.md step 6,
 * SPECS.md Sections 2.3 and 2.4): stepping on an apple eats exactly it,
 * the running count feeds the door requirement, eating enough apples
 * unlocks the door, and a reset puts every apple back on the ground.
 * These exercise the GUI-free AppleField logic directly, without opening
 * a window.
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class AppleFieldTest {

    // Small helper: the same three-apple field the first level uses in
    // miniature — apples at (2,1) red, (4,1) green, (5,3) yellow.
    private AppleField sampleField() {
        List<Apple> apples = Arrays.asList(
                new Apple(2, 1, Apple.AppleType.RED),
                new Apple(4, 1, Apple.AppleType.GREEN),
                new Apple(5, 3, Apple.AppleType.YELLOW));
        return new AppleField(apples, 2);
    }

    /**
     * Stepping onto an apple cell collects that apple and increases the
     * running count (SPECS.md Section 2.3).
     */
    @Test
    public void steppingOnAppleCollectsIt() {
        AppleField field = sampleField();

        Apple eaten = field.collectAt(4, 1);

        assertNotNull(eaten);
        assertEquals(Apple.AppleType.GREEN, eaten.getType());
        assertTrue(eaten.isCollected());
        assertEquals(1, field.getCollected());
    }

    /**
     * Stepping on an empty cell collects nothing and changes no counts.
     */
    @Test
    public void steppingOnEmptyCellCollectsNothing() {
        AppleField field = sampleField();

        assertNull(field.collectAt(3, 3));
        assertEquals(0, field.getCollected());
    }

    /**
     * An already-eaten apple cannot be collected twice: the second visit
     * to the same cell returns null and the count stays put.
     */
    @Test
    public void eatenAppleIsNotCollectedTwice() {
        AppleField field = sampleField();
        field.collectAt(2, 1);

        assertNull(field.collectAt(2, 1));
        assertEquals(1, field.getCollected());
    }

    /**
     * The door stays locked while collected is below the requirement and
     * unlocks exactly when it is reached; the remaining-apple countdown
     * tracks the difference (SPECS.md Section 2.4).
     */
    @Test
    public void doorUnlocksAtRequirementAndCountdownTracksIt() {
        AppleField field = sampleField();  // required = 2
        assertFalse(field.isDoorUnlocked());
        assertEquals(2, field.applesStillNeeded());

        field.collectAt(2, 1);
        assertFalse(field.isDoorUnlocked());
        assertEquals(1, field.applesStillNeeded());

        field.collectAt(5, 3);
        assertTrue(field.isDoorUnlocked());
        assertEquals(0, field.applesStillNeeded());
    }

    /**
     * A reset rebuilds the level for a new playthrough: every apple comes
     * back, collected goes to zero, and the door requirement re-locks.
     * (SPECS.md Section 3.2.)
     */
    @Test
    public void resetRestoresEveryApple() {
        AppleField field = sampleField();
        field.collectAt(2, 1);
        field.collectAt(4, 1);
        field.collectAt(5, 3);
        assertTrue(field.isDoorUnlocked());

        field.reset();

        assertEquals(0, field.getCollected());
        assertFalse(field.isDoorUnlocked());
        // All three apples are on the ground again: collecting each works
        assertNotNull(field.collectAt(2, 1));
        assertNotNull(field.collectAt(4, 1));
        assertNotNull(field.collectAt(5, 3));
    }

    /**
     * The star tiers match the authoritative Level 1 table of SPECS.md
     * Section 8.2 (total 8, required 3, twoStarMin 6): 1 star from the
     * unlock requirement up to 5 apples, 2 stars from 6 to 7, and 3 stars
     * only for collecting every apple. Boundaries are checked exactly.
     */
    @Test
    public void starTiersFollowSpecTableAtBoundaries() {
        // Eight apples like the real Level 1, door needs 3
        List<Apple> eight = Arrays.asList(
                new Apple(2, 1, Apple.AppleType.RED),
                new Apple(4, 1, Apple.AppleType.RED),
                new Apple(7, 1, Apple.AppleType.RED),
                new Apple(3, 3, Apple.AppleType.RED),
                new Apple(5, 3, Apple.AppleType.RED),
                new Apple(4, 4, Apple.AppleType.RED),
                new Apple(2, 6, Apple.AppleType.RED),
                new Apple(5, 6, Apple.AppleType.RED));
        AppleField field = new AppleField(eight, 3);

        // Below the unlock requirement: no stars
        field.collectAt(2, 1);
        field.collectAt(4, 1);
        assertEquals(0, field.getStarsEarned());

        // The third apple unlocks the door: 1 star
        field.collectAt(7, 1);
        assertEquals(1, field.getStarsEarned());

        // 3-5 apples stay 1 star; the 6th reaches ceil(75% of 8) = 2 stars
        field.collectAt(3, 3);
        field.collectAt(5, 3);
        assertEquals(1, field.getStarsEarned());
        field.collectAt(4, 4);
        assertEquals(2, field.getStarsEarned());

        // 7 apples is still 2 stars; the 8th (all of them) earns 3
        field.collectAt(2, 6);
        assertEquals(2, field.getStarsEarned());
        field.collectAt(5, 6);
        assertEquals(3, field.getStarsEarned());
    }

    /**
     * The 75% boundary rounds up: with 12 apples (Level 2), the 2-star
     * tier begins at 9 collected, and 11 is still only 2 stars while all
     * 12 give 3 (SPECS.md Section 8.2).
     */
    @Test
    public void twoStarThresholdRoundsUp() {
        List<Apple> twelve = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) {
            twelve.add(new Apple(i, 1, Apple.AppleType.RED));
        }
        AppleField field = new AppleField(twelve, 5);

        for (int i = 0; i < 8; i++) {
            field.collectAt(i, 1);
        }
        // 8 of 12 (66%) is below the rounded-up 9: still 1 star
        assertEquals(1, field.getStarsEarned());

        field.collectAt(8, 1);  // 9 apples = exactly ceil(0.75 * 12)
        assertEquals(2, field.getStarsEarned());

        field.collectAt(9, 1);
        field.collectAt(10, 1);
        field.collectAt(11, 1);  // all 12 collected
        assertEquals(3, field.getStarsEarned());
    }

    /**
     * setLives clamps to the legal range so the victory screen's Restart
     * can never hand the worm more than 3 lives or fewer than 0.
     */
    @Test
    public void setLivesIsClampedToValidRange() {
        Player p = new Player(0, 4);

        p.setLives(2);
        assertEquals(2, p.getLives());

        p.setLives(99);
        assertEquals(Player.MAX_LIVES, p.getLives());

        p.setLives(-4);
        assertEquals(0, p.getLives());
    }

    /**
     * A reset restores glowing power-up fruits as power-ups: the special
     * flag and the type survive the un-collecting, so a GREEN power-up
     * eaten before the reset comes back as a GREEN power-up, not an
     * ordinary apple (DECISIONS.md steps 10-11).
     */
    @Test
    public void resetKeepsPowerUpApplesSpecial() {
        List<Apple> apples = Arrays.asList(
                new Apple(2, 1, Apple.AppleType.RED),
                new Apple(4, 1, Apple.AppleType.GREEN, true),
                new Apple(5, 3, Apple.AppleType.YELLOW, true));
        AppleField field = new AppleField(apples, 1);

        Apple eatenGreen = field.collectAt(4, 1);
        Apple eatenYellow = field.collectAt(5, 3);
        assertTrue(eatenGreen.isCollected());

        field.reset();

        // Look at the restored fruit on the ground before eating it again
        Apple green = null;
        for (Apple a : field.getApples()) {
            if (a.getCol() == 4 && a.getRow() == 1) {
                green = a;
            }
        }
        assertNotNull(green, "the power-up must come back on the ground");
        assertFalse(green.isCollected(), "a reset apple is uneaten again");
        assertTrue(green.isSpecial(), "a restored power-up stays special");
        assertEquals(Apple.AppleType.GREEN, green.getType());
        // The game can actually hand the power-up out again after the reset
        assertNotNull(field.collectAt(4, 1));
        assertTrue(field.collectAt(5, 3).isSpecial());
        // The ordinary apple is restored too, still not special
        assertFalse(field.collectAt(2, 1).isSpecial());
    }

    /**
     * The worm's first step flips hasMoved, and a full reset puts it back
     * to false so the next playthrough again starts with sleeping enemies
     * (DECISIONS.md step 6).
     */
    @Test
    public void playerOnlyCountsAsMovedAfterFirstStep() {
        Grid grid = new Grid(10, 8, 64, 800, 600);
        Player p = new Player(0, 4);
        assertFalse(p.hasMoved());

        // Time passes but no key is held: the worm stays put and asleep
        p.update(Player.MOVE_COOLDOWN_MS, grid);
        assertFalse(p.hasMoved());

        // The first step in a held direction flips the flag
        p.pressDirection(Direction.RIGHT);
        p.update(Player.MOVE_COOLDOWN_MS, grid);
        assertTrue(p.hasMoved());

        p.reset();
        assertFalse(p.hasMoved());
    }
}
