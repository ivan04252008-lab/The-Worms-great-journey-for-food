import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * LevelTest class
 * JUnit tests for the Level class (DECISIONS.md steps 7 and 10): the
 * blueprint getters, and the factory methods that turn a level's stored
 * data into fresh runtime objects (buildGrid, buildBird, buildCrows,
 * buildApples). Loading a level must always start clean — new objects,
 * uneaten apples, a locked door — and the power-up triples must become
 * glowing special apples of the right type. All checks run headless.
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class LevelTest {

    // A small 10x8 blueprint with an entrance, one grass wall, a door,
    // and an exit hole (same shape the other tests use).
    private static final String[] LAYOUT = {
        "##########",
        "#........#",
        "#.######.#",
        "#......#.#",
        "..#.....DE",
        "#.######.#",
        "#........#",
        "##########"
    };
    private static final int[][] APPLES = {{2, 1}, {4, 1}, {5, 3}};
    private static final int[][] CROWS = {{2, 1}, {7, 6}};
    // {col, row, AppleType ordinal}: a GREEN and a YELLOW power-up fruit
    private static final int[][] POWER_UPS = {{1, 1, 1}, {2, 6, 2}};

    // Small helper: a full-featured level (crows + power-ups)
    private Level fullLevel() {
        return new Level(3, 10, 8, LAYOUT, 8, 1, APPLES, 2,
                CROWS, 5, POWER_UPS);
    }

    /**
     * The constructor getters report the blueprint data back unchanged,
     * and both array getters hand out copies: mutating what a caller
     * receives must not corrupt the level for future loads.
     */
    @Test
    public void gettersReportBlueprintAndCopyTheirArrays() {
        Level level = fullLevel();

        assertEquals(3, level.getNumber());
        assertEquals(10, level.getCols());
        assertEquals(8, level.getRows());
        assertEquals(8, level.getBirdCol());
        assertEquals(1, level.getBirdRow());
        assertEquals(2, level.getRequired());
        assertSame(LAYOUT[0], level.getLayout()[0]);
        assertEquals(2, level.getAppleCells()[0][0]);
        assertEquals(1, level.getAppleCells()[0][1]);

        // Tamper with the copies...
        String[] layoutCopy = level.getLayout();
        layoutCopy[0] = "0000000000";
        int[][] appleCopy = level.getAppleCells();
        appleCopy[0][0] = 99;

        // ...and the level's own blueprint must be untouched
        assertSame(LAYOUT[0], level.getLayout()[0]);
        assertEquals(2, level.getAppleCells()[0][0]);
    }

    /**
     * buildGrid produces a fresh grid with the level's terrain carved in:
     * the door and exit cells hold their blueprint codes, the entrance is
     * walkable dirt, and the door starts locked even if the grid built
     * before it was opened.
     */
    @Test
    public void buildGridAppliesLayoutWithLockedDoor() {
        Level level = fullLevel();

        Grid first = level.buildGrid(800, 600, 64);
        Grid second = level.buildGrid(800, 600, 64);

        assertNotSame(first, second, "each load must build a new grid");
        assertEquals(10, first.getCols());
        assertEquals(8, first.getRows());
        assertEquals(64, first.getCellSize());
        assertEquals(Grid.DOOR, first.getCell(8, 4));
        assertEquals(Grid.EXIT, first.getCell(9, 4));
        assertEquals(Grid.WALL, first.getCell(2, 2));
        assertEquals(Grid.OPEN, first.getCell(0, 4));
        assertTrue(first.isWalkable(0, 4));
        assertFalse(first.isWalkable(8, 4), "fresh grids start door-locked");

        // Opening the first grid's door cannot leak into the next load
        first.setDoorOpen(true);
        assertFalse(second.isDoorOpen());
    }

    /**
     * buildBird returns a fresh White Bird resting on this level's bird
     * spawn cell.
     */
    @Test
    public void buildBirdStartsOnLevelsBirdSpawn() {
        Level level = fullLevel();

        WhiteBird bird = level.buildBird();

        assertEquals(8, bird.getCol());
        assertEquals(1, bird.getRow());
        assertEquals(1, bird.getFrameNumber(), "a fresh bird rests at home");
        assertNotSame(bird, level.buildBird(),
                "each load must build a new bird");
    }

    /**
     * buildCrows returns one crow per spawn cell for levels that define
     * them, and an empty list for crow-free levels, so callers can always
     * iterate the result.
     */
    @Test
    public void buildCrowsMakesOneCrowPerSpawnCell() {
        Level level = fullLevel();

        List<Crow> crows = level.buildCrows();

        assertEquals(2, crows.size());
        assertEquals(2, crows.get(0).getCol());
        assertEquals(1, crows.get(0).getRow());
        assertEquals(7, crows.get(1).getCol());
        assertEquals(6, crows.get(1).getRow());
        // The level's sight range reaches every crow it builds
        assertEquals(5, crows.get(0).getSightRange());
        // A crow is a real hunter: it spots a worm standing right next to it
        Grid grid = level.buildGrid(800, 600, 64);
        assertTrue(crows.get(0).seesPlayer(grid, 3, 1),
                "the built crow must honor its sight range");
        assertNotSame(crows.get(0), level.buildCrows().get(0),
                "each load must build new crows");

        // The crow-free constructor (Level 1 style) yields none
        Level crowless = new Level(1, 10, 8, LAYOUT, 8, 1, APPLES, 2);
        assertTrue(crowless.buildCrows().isEmpty());
    }

    /**
     * buildApples returns a fresh field: one plain RED apple per stored
     * cell plus the glowing power-up fruits with the right types, all
     * uneaten, with the level's door requirement attached.
     */
    @Test
    public void buildApplesMakesFreshFieldWithPowerUps() {
        Level level = fullLevel();

        AppleField field = level.buildApples();

        // 3 ordinary + 2 power-up fruits, requirement copied from the level
        assertEquals(5, field.getApples().size());
        assertEquals(2, field.getRequired());
        assertEquals(0, field.getCollected());
        assertFalse(field.isDoorUnlocked());

        // Ordinary apples: RED and not special
        Apple plain = field.collectAt(4, 1);
        assertEquals(Apple.AppleType.RED, plain.getType());
        assertFalse(plain.isSpecial());

        // Power-up fruits: special, with the ordinal-decoded types
        Apple green = field.collectAt(1, 1);
        assertTrue(green.isSpecial());
        assertEquals(Apple.AppleType.GREEN, green.getType());
        Apple yellow = field.collectAt(2, 6);
        assertTrue(yellow.isSpecial());
        assertEquals(Apple.AppleType.YELLOW, yellow.getType());

        // The next load starts clean again: everything uneaten
        AppleField reload = level.buildApples();
        assertFalse(reload.getApples().get(0).isCollected());
        assertNotSame(field, reload);
    }

    /**
     * The ten-argument constructor (Levels 2 and 3 style) places no
     * power-up fruits: every built apple is an ordinary one.
     */
    @Test
    public void levelWithoutPowerUpsBuildsOnlyOrdinaryApples() {
        Level level = new Level(2, 10, 8, LAYOUT, 8, 1, APPLES, 2,
                CROWS, 5);

        AppleField field = level.buildApples();

        assertEquals(3, field.getApples().size());
        for (Apple apple : field.getApples()) {
            assertFalse(apple.isSpecial());
            assertEquals(Apple.AppleType.RED, apple.getType());
        }
    }
}
