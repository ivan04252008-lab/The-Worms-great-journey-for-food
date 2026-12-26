import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * DirectionTest class
 * JUnit tests for the Direction enum's opposite() helper, which the Crow's
 * greedy chase uses to try fallback directions in a fixed order. The deltas
 * and horizontality rules are already covered by GameLogicTest, so this
 * file focuses on the remaining untested behavior: every direction's
 * opposite, and that opposite() is its own inverse.
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class DirectionTest {

    /**
     * Each direction points back to where it came from: UP/Down and
     * LEFT/RIGHT are mutual opposites, so the chase fallback order is
     * well defined.
     */
    @Test
    public void oppositeFlipsEachDirection() {
        assertEquals(Direction.DOWN, Direction.UP.opposite());
        assertEquals(Direction.UP, Direction.DOWN.opposite());
        assertEquals(Direction.RIGHT, Direction.LEFT.opposite());
        assertEquals(Direction.LEFT, Direction.RIGHT.opposite());
    }

    /**
     * Opposite is its own inverse: flipping twice returns the original
     * direction, and the two deltas always cancel to a zero step.
     */
    @Test
    public void oppositeOfOppositeIsTheOriginal() {
        for (Direction dir : Direction.values()) {
            Direction back = dir.opposite().opposite();
            assertEquals(dir, back,
                    dir + " opposite-of-opposite should be itself");
            assertEquals(0, dir.getDCol() + dir.opposite().getDCol(),
                    "column deltas must cancel");
            assertEquals(0, dir.getDRow() + dir.opposite().getDRow(),
                    "row deltas must cancel");
        }
    }
}
