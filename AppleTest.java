import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * AppleTest class
 * JUnit tests for the Apple collectible's special flag (DECISIONS.md steps
 * 10-11): the plain three-argument constructor builds ordinary apples, the
 * four-argument constructor marks glowing power-up fruits, and ordinary
 * GREEN/YELLOW apples stay possible because specialness is its own flag
 * rather than something read off the type. Position and type round-trips
 * are already covered by GameLogicTest.
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class AppleTest {

    /**
     * The three-argument constructor builds an ordinary apple: neither of
     * its flags reports special, for every apple type.
     */
    @Test
    public void plainConstructorBuildsOrdinaryApples() {
        for (Apple.AppleType type : Apple.AppleType.values()) {
            Apple apple = new Apple(2, 3, type);

            assertFalse(apple.isSpecial(),
                    type + " apple built with the plain constructor must "
                            + "not be a power-up fruit");
            assertFalse(apple.isCollected());
            assertEquals(2, apple.getCol());
            assertEquals(3, apple.getRow());
            assertEquals(type, apple.getType());
        }
    }

    /**
     * The four-argument constructor carries the special flag through to
     * isSpecial() without changing position or type, so a glowing GREEN
     * power-up and a plain GREEN apple can coexist in one level.
     */
    @Test
    public void specialConstructorMarksPowerUpFruits() {
        Apple special = new Apple(6, 2, Apple.AppleType.GREEN, true);
        Apple ordinary = new Apple(6, 4, Apple.AppleType.GREEN, false);

        assertTrue(special.isSpecial());
        assertFalse(ordinary.isSpecial());
        // The extra flag must not disturb the other state
        assertEquals(6, special.getCol());
        assertEquals(2, special.getRow());
        assertEquals(Apple.AppleType.GREEN, special.getType());
        assertEquals(Apple.AppleType.GREEN, ordinary.getType());
    }

    /**
     * Marking a special power-up apple collected flips only the collected
     * flag: the fruit stays special (and keeps its type) so the field can
     * restore it faithfully on reset.
     */
    @Test
    public void collectingASpecialAppleKeepsItsSpecialness() {
        Apple apple = new Apple(1, 1, Apple.AppleType.YELLOW, true);

        apple.markCollected();

        assertTrue(apple.isCollected());
        assertTrue(apple.isSpecial(),
                "eaten apples stay special so reset restores them as "
                        + "power-ups");
        assertEquals(Apple.AppleType.YELLOW, apple.getType());
    }
}
