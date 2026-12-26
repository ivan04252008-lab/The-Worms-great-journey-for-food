import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * GameLogicTest class
 * JUnit tests for the game-logic classes that the other test files do not
 * cover yet: the Direction enum, the Apple collectible, the whole Grid world
 * (terrain, walls, the door, and every coordinate conversion), plus edge
 * cases for Player, Enemy/WhiteBird, and AppleField. Like the other test
 * suites these run headless: only GUI-free logic is exercised here, and all
 * timing comes from explicit deltas passed to update methods.
 *
 * <p>Functions that belong together (for example a constructor and its
 * matching getters, or holding and releasing a movement key) are grouped
 * into a single test method.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class GameLogicTest {

    // Small helper: build a plain all-open 10x8 grid for testing
    private Grid openGrid() {
        return new Grid(10, 8, 64, 800, 600);
    }

    // Small helper: a tiny 6x5 maze with an entrance, a door, and an exit
    // hole (used by the Grid terrain and door tests).
    private Grid doorGrid() {
        Grid grid = new Grid(6, 5, 64, 400, 400);
        grid.applyLayout(new String[] {
            "######",
            "#....#",
            "....DE",
            "#....#",
            "######"
        });
        return grid;
    }

    /**
     * A concrete Enemy that always steps in one fixed direction. Used to
     * test the abstract Enemy base class itself (facing rules on vertical
     * steps, blocked steps, animation reset) without the bird's randomness.
     */
    private static class FixedEnemy extends Enemy {
        // The single direction this enemy will ever choose
        private final Direction dir;

        /**
         * FixedEnemy constructor
         *
         * @param col starting column
         * @param row starting row
         * @param dir the direction to step in on every tick
         */
        FixedEnemy(int col, int row, Direction dir) {
            super(col, row, 400);
            this.dir = dir;
        }

        @Override
        protected Direction chooseDirection(Grid grid) {
            return dir;
        }
    }

    // ------------------------------------------------------------------
    // Direction: deltas and horizontality
    // ------------------------------------------------------------------

    /**
     * Each direction carries the right column/row delta for one step, so
     * movement code can add them to a cell without any if/else chain.
     */
    @Test
    public void directionsCarryCorrectDeltas() {
        assertEquals(0, Direction.UP.getDCol());
        assertEquals(-1, Direction.UP.getDRow());
        assertEquals(0, Direction.DOWN.getDCol());
        assertEquals(1, Direction.DOWN.getDRow());
        assertEquals(-1, Direction.LEFT.getDCol());
        assertEquals(0, Direction.LEFT.getDRow());
        assertEquals(1, Direction.RIGHT.getDCol());
        assertEquals(0, Direction.RIGHT.getDRow());
    }

    /**
     * Only LEFT and RIGHT count as horizontal; UP and DOWN do not, because
     * the worm art has no dedicated vertical frames (SPECS.md Section 5.1).
     */
    @Test
    public void onlyLeftAndRightAreHorizontal() {
        assertTrue(Direction.LEFT.isHorizontal());
        assertTrue(Direction.RIGHT.isHorizontal());
        assertFalse(Direction.UP.isHorizontal());
        assertFalse(Direction.DOWN.isHorizontal());
    }

    // ------------------------------------------------------------------
    // Apple: position, type, and the one-way collected flag
    // ------------------------------------------------------------------

    /**
     * A fresh apple remembers the cell it was built on and its kind, and
     * starts uneaten; all three SPECS.md types round-trip through the
     * getters.
     */
    @Test
    public void appleRemembersCellTypeAndStartsUneaten() {
        for (Apple.AppleType type : Apple.AppleType.values()) {
            Apple apple = new Apple(3, 5, type);

            assertEquals(3, apple.getCol());
            assertEquals(5, apple.getRow());
            assertEquals(type, apple.getType());
            assertFalse(apple.isCollected(),
                    "a new apple must start on the ground");
        }
        // The three kinds from SPECS.md Section 7 must all exist
        assertEquals(3, Apple.AppleType.values().length);
    }

    /**
     * Marking an apple collected flips the flag once and is the only state
     * change Apple allows (SPECS.md Section 2.3: eaten apples never come
     * back on their own).
     */
    @Test
    public void appleCollectFlagIsOneWay() {
        Apple apple = new Apple(1, 1, Apple.AppleType.RED);

        apple.markCollected();

        assertTrue(apple.isCollected());
        // Calling it again must stay true and change nothing else
        apple.markCollected();
        assertTrue(apple.isCollected());
        assertEquals(1, apple.getCol());
        assertEquals(Apple.AppleType.RED, apple.getType());
    }

    // ------------------------------------------------------------------
    // Grid: construction, terrain, the door, and coordinates
    // ------------------------------------------------------------------

    /**
     * A new grid reports its size, starts as entirely open walkable dirt,
     * bounds-checks correctly at every edge and corner, and its door
     * starts locked.
     */
    @Test
    public void newGridIsAllOpenAndBoundsChecksWork() {
        Grid grid = new Grid(3, 2, 16, 100, 100);

        assertEquals(3, grid.getCols());
        assertEquals(2, grid.getRows());
        assertEquals(16, grid.getCellSize());

        // Every cell starts open and walkable
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 3; c++) {
                assertEquals(Grid.OPEN, grid.getCell(c, r));
                assertTrue(grid.isWalkable(c, r));
            }
        }

        // inBounds: corners inside, one step outside on each side
        assertTrue(grid.inBounds(0, 0));
        assertTrue(grid.inBounds(2, 1));
        assertFalse(grid.inBounds(-1, 0));
        assertFalse(grid.inBounds(3, 0));
        assertFalse(grid.inBounds(0, -1));
        assertFalse(grid.inBounds(0, 2));

        assertFalse(grid.isDoorOpen(), "the door must start locked");
    }

    /**
     * buildWalls turns the outer ring into rock, leaves the middle-left
     * entrance as open dirt for the worm, and puts the door in front of
     * the exit hole at the middle-right.
     */
    @Test
    public void buildWallsCarvesBorderEntranceDoorAndExit() {
        Grid grid = new Grid(10, 8, 64, 800, 600);

        grid.buildWalls();

        // Rock border all the way around...
        assertEquals(Grid.WALL, grid.getCell(0, 0));
        assertEquals(Grid.WALL, grid.getCell(5, 0));
        assertEquals(Grid.WALL, grid.getCell(9, 7));
        // ...except the entrance hole on the middle-left edge
        assertEquals(Grid.OPEN, grid.getCell(grid.getSpawnCol(),
                grid.getSpawnRow()));
        // The exit hole sits on the middle-right edge with the door in
        // front of it, one cell inside.
        assertEquals(Grid.EXIT, grid.getCell(9, grid.getExitRow()));
        assertEquals(Grid.DOOR, grid.getCell(8, grid.getExitRow()));

        // Spawn, exit, and border row checks agree with the grid size
        assertEquals(0, grid.getSpawnCol());
        assertEquals(4, grid.getSpawnRow());
        assertEquals(4, grid.getExitRow());
        assertTrue(grid.isBorder(5, 0));
        assertTrue(grid.isBorder(0, 3));
        assertFalse(grid.isBorder(5, 3));
    }

    /**
     * applyLayout translates the blueprint characters: '#' becomes WALL,
     * 'D' becomes DOOR, 'E' becomes EXIT, and anything else (here '.')
     * becomes OPEN dirt.
     */
    @Test
    public void applyLayoutTranslatesBlueprintCharacters() {
        Grid grid = doorGrid();

        assertEquals(Grid.WALL, grid.getCell(2, 0));   // '#'
        assertEquals(Grid.OPEN, grid.getCell(2, 1));   // '.'
        assertEquals(Grid.OPEN, grid.getCell(0, 2));   // entrance '.'
        assertEquals(Grid.DOOR, grid.getCell(4, 2));   // 'D'
        assertEquals(Grid.EXIT, grid.getCell(5, 2));   // 'E'
    }

    /**
     * A malformed blueprint must be rejected: the wrong number of rows or
     * any row with the wrong width throws IllegalArgumentException instead
     * of silently corrupting the map.
     */
    @Test
    public void applyLayoutRejectsWrongShape() {
        Grid grid = new Grid(4, 3, 16, 100, 100);

        // Too few rows
        assertThrows(IllegalArgumentException.class,
                () -> grid.applyLayout(new String[] {
                    "####", "...." }));
        // Right row count, but the second row is too long
        assertThrows(IllegalArgumentException.class,
                () -> grid.applyLayout(new String[] {
                    "####", ".....", "####" }));
    }

    /**
     * isWalkable is the core collision rule (SPECS.md Sections 2.2 and
     * 6.1): open dirt is walkable, walls and out-of-bounds never are, and
     * the door plus the exit hole behind it open and close together with
     * the door flag.
     */
    @Test
    public void isWalkableHonorsWallsBoundsAndDoor() {
        Grid grid = doorGrid();

        assertTrue(grid.isWalkable(2, 1), "open dirt walks");
        assertFalse(grid.isWalkable(2, 0), "walls always block");
        assertFalse(grid.isWalkable(-1, 1), "out of bounds blocks");
        assertFalse(grid.isWalkable(6, 1), "past the right edge blocks");
        assertFalse(grid.isWalkable(2, -1));
        assertFalse(grid.isWalkable(2, 5));

        // Locked door and exit hole behave like walls (SPECS.md 2.4)
        assertFalse(grid.isWalkable(4, 2), "locked door must block");
        assertFalse(grid.isWalkable(5, 2), "exit behind locked door blocks");

        // Unlocking opens both the door and the hole behind it...
        grid.setDoorOpen(true);
        assertTrue(grid.isDoorOpen());
        assertTrue(grid.isWalkable(4, 2));
        assertTrue(grid.isWalkable(5, 2));

        // ...and locking again re-blocks both
        grid.setDoorOpen(false);
        assertFalse(grid.isWalkable(4, 2));
        assertFalse(grid.isWalkable(5, 2));
    }

    /**
     * The coordinate helpers convert between cells and screen pixels in
     * both directions: cell edges and centers, and toCol/toRow return -1
     * for coordinates clearly outside the play area.
     */
    @Test
    public void coordinateConversionsRoundTrip() {
        // 10x8 of 64px cells centered in an 800x600 frame:
        // offsetX = (800 - 640) / 2 = 80, offsetY = (600 - 512) / 2 = 44
        Grid grid = openGrid();

        assertEquals(80, grid.getCellX(0));
        assertEquals(80 + 2 * 64, grid.getCellX(2));
        assertEquals(44, grid.getCellY(0));
        assertEquals(44 + 5 * 64, grid.getCellY(5));

        // Centers sit half a cell inside each edge
        assertEquals(grid.getCellX(2) + 32, grid.cellCenterX(2));
        assertEquals(grid.getCellY(5) + 32, grid.cellCenterY(5));

        // Pixels back to cells: edges, centers, and the last valid cell
        assertEquals(0, grid.toCol(grid.getCellX(0)));
        assertEquals(2, grid.toCol(grid.cellCenterX(2)));
        assertEquals(9, grid.toCol(grid.getCellX(10) - 1));
        assertEquals(7, grid.toRow(grid.cellCenterY(7)));

        // Clearly outside on each side converts to -1
        assertEquals(-1, grid.toCol(grid.getCellX(0) - 64));
        assertEquals(-1, grid.toCol(grid.getCellX(10)));
        assertEquals(-1, grid.toRow(grid.getCellY(0) - 64));
        assertEquals(-1, grid.toRow(grid.getCellY(8)));
    }

    /**
     * The legacy isOpen check agrees with the terrain code, and
     * setCell/getCell write and read a single cell so mazes can be edited
     * after building.
     */
    @Test
    public void isOpenAndSetCellTrackTerrain() {
        Grid grid = doorGrid();

        assertTrue(grid.isOpen(2, 1), "'.' is open dirt");
        assertFalse(grid.isOpen(2, 0), "a wall is not open");
        assertFalse(grid.isOpen(4, 2), "the door is not open dirt");
        assertFalse(grid.isOpen(-1, 0), "out of bounds is never open");
        assertFalse(grid.isOpen(99, 99));

        // Paint a wall cell and an open cell through setCell
        grid.setCell(2, 1, Grid.WALL);
        assertEquals(Grid.WALL, grid.getCell(2, 1));
        assertFalse(grid.isWalkable(2, 1));
        grid.setCell(2, 1, Grid.OPEN);
        assertTrue(grid.isWalkable(2, 1));
    }

    // ------------------------------------------------------------------
    // AppleField: getters, defensive copy, and requirement edge cases
    // ------------------------------------------------------------------

    /**
     * The field exposes its apples in placement order along with the
     * requirement and current count, and the renderer sees the very same
     * Apple objects it was handed (so collected flags stay in sync).
     */
    @Test
    public void fieldExposesApplesAndCounts() {
        Apple first = new Apple(1, 1, Apple.AppleType.RED);
        Apple second = new Apple(2, 2, Apple.AppleType.YELLOW);
        AppleField field = new AppleField(Arrays.asList(first, second), 2);

        assertEquals(2, field.getRequired());
        assertEquals(0, field.getCollected());
        assertEquals(2, field.getApples().size());
        assertSame(first, field.getApples().get(0));
        assertSame(second, field.getApples().get(1));

        // After eating, the same object is still in the list, now marked
        field.collectAt(1, 1);
        assertEquals(1, field.getCollected());
        assertSame(first, field.getApples().get(0));
        assertTrue(field.getApples().get(0).isCollected());
    }

    /**
     * The constructor copies the caller's list, so emptying the original
     * afterwards cannot shrink the level's apples mid-game.
     */
    @Test
    public void fieldCopiesItsAppleListDefensively() {
        List<Apple> raw = new ArrayList<>();
        raw.add(new Apple(0, 1, Apple.AppleType.GREEN));
        raw.add(new Apple(3, 4, Apple.AppleType.RED));
        AppleField field = new AppleField(raw, 1);

        raw.clear();  // caller throws its list away

        assertEquals(2, field.getApples().size());
        assertNotNull(field.collectAt(0, 1),
                "apples must survive the caller clearing its list");
    }

    /**
     * Edge case: a level that requires zero apples starts with the door
     * already unlocked, and the countdown never reports negative.
     */
    @Test
    public void zeroRequirementStartsUnlocked() {
        AppleField field = new AppleField(
                Arrays.asList(new Apple(1, 1, Apple.AppleType.RED)), 0);

        assertTrue(field.isDoorUnlocked());
        assertEquals(0, field.applesStillNeeded());
    }

    /**
     * Edge case: eating more apples than required (a fully foraged maze)
     * keeps the door unlocked, clamps the countdown at 0, and a reset
     * still restores every apple including the over-collected one.
     */
    @Test
    public void collectingBeyondRequirementClampsAndResets() {
        AppleField field = new AppleField(Arrays.asList(
                new Apple(1, 1, Apple.AppleType.RED),
                new Apple(2, 2, Apple.AppleType.GREEN),
                new Apple(3, 3, Apple.AppleType.YELLOW)), 2);

        field.collectAt(1, 1);
        field.collectAt(2, 2);
        field.collectAt(3, 3);

        assertTrue(field.isDoorUnlocked());
        assertEquals(0, field.applesStillNeeded());
        assertEquals(3, field.getCollected());

        field.reset();
        assertEquals(0, field.getCollected());
        assertFalse(field.isDoorUnlocked());
        assertEquals(2, field.applesStillNeeded());
    }

    // ------------------------------------------------------------------
    // Player: held-key bookkeeping, slide progress, and catch edge cases
    // ------------------------------------------------------------------

    /**
     * The last key pressed wins: getHeld reports only the most recent
     * press, and releasing a key stops movement only if that key is the
     * one still held (so releasing RIGHT while LEFT is held keeps the
     * worm crawling left).
     */
    @Test
    public void heldKeyIsLastPressAndOnlyReleasedByItsOwnKeyUp() {
        Grid grid = openGrid();
        Player p = new Player(4, 4);
        assertNull(p.getHeld(), "no key is held at spawn");

        p.pressDirection(Direction.LEFT);
        p.pressDirection(Direction.UP);
        assertEquals(Direction.UP, p.getHeld(), "last press wins");

        // Releasing a key that is not the held one changes nothing
        p.releaseDirection(Direction.LEFT);
        assertEquals(Direction.UP, p.getHeld());

        // Releasing the held key clears it
        p.releaseDirection(Direction.UP);
        assertNull(p.getHeld());
    }

    /**
     * Step progress always stays inside [0, 1]: exactly 1.0 while resting
     * (even after long idle time) and strictly between 0 and 1 mid-slide.
     */
    @Test
    public void stepProgressStaysInUnitInterval() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);

        // Resting at spawn, and resting after a lot of idle time
        assertEquals(1.0, p.getStepProgress(), 0.0001);
        p.update(10000, grid);
        assertEquals(1.0, p.getStepProgress(), 0.0001);
        assertFalse(p.isSliding());

        // Mid-slide: a quarter of the way through the first step
        p.pressDirection(Direction.RIGHT);
        p.update(Player.MOVE_COOLDOWN_MS / 4, grid);
        assertTrue(p.isSliding());
        double mid = p.getStepProgress();
        assertTrue(mid > 0.0 && mid < 1.0,
                "mid-slide progress must be between 0 and 1 but was " + mid);
    }

    /**
     * Being caught mid-step respawns the worm instantly at its spawn cell,
     * stops the slide (so nothing keeps interpolating away from the
     * spawn), and keeps the held key so the worm keeps moving after the
     * teleport (SPECS.md Section 2.5).
     */
    @Test
    public void catchMidSlideRespawnsAndKeepsHeldKey() {
        Grid grid = openGrid();
        Player p = new Player(2, 4);
        p.pressDirection(Direction.RIGHT);

        // One and a half steps out, then get caught
        p.update(Player.MOVE_COOLDOWN_MS * 3 / 2, grid);
        assertTrue(p.getCol() > 2);
        p.loseLife();

        assertEquals(2, p.getCol());
        assertEquals(4, p.getRow());
        assertFalse(p.isSliding(), "respawn must snap the slide");
        assertEquals(1.0, p.getStepProgress(), 0.0001);
        // pixel position snaps to the spawn cell too
        assertEquals(grid.cellCenterX(2), p.getPixelX(grid), 0.0001);
        assertEquals(grid.cellCenterY(4), p.getPixelY(grid), 0.0001);

        // The held RIGHT key still drives movement after respawning
        p.update(Player.MOVE_COOLDOWN_MS, grid);
        assertEquals(3, p.getCol());
    }

    /**
     * The invulnerability window lasts exactly 1500 ms: partial time
     * keeps the worm protected, and the moment the full window has
     * elapsed a new catch lands. Idle time is clamped at zero so the
     * counter can never go negative and re-protect.
     */
    @Test
    public void invulnerabilityLastsExactlyTheWindow() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.loseLife();
        assertTrue(p.isInvulnerable());

        // Most of the window has passed but protection holds
        p.update(Player.INVULNERABLE_MS - 100, grid);
        assertTrue(p.isInvulnerable());

        // The remaining sliver of time finishes the window; extra idle
        // time afterward cannot push the counter below zero
        p.update(100, grid);
        assertFalse(p.isInvulnerable());
        p.update(60000, grid);
        assertFalse(p.isInvulnerable());

        // And now damage applies again
        p.loseLife();
        assertEquals(1, p.getLives());
    }

    /**
     * A full reset wipes the held key and the protection window along
     * with lives and position, so the next playthrough starts calm: the
     * worm must sit still at spawn even though RIGHT was held at reset
     * time (SPECS.md Section 3.2).
     */
    @Test
    public void resetWipesHeldKeyAndInvulnerability() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.RIGHT);
        p.update(Player.MOVE_COOLDOWN_MS, grid);
        p.loseLife();  // back at spawn, blinking, RIGHT still held

        p.reset();

        assertEquals(Player.MAX_LIVES, p.getLives());
        assertFalse(p.isInvulnerable());
        assertNull(p.getHeld());
        assertFalse(p.hasMoved());

        // With no key held, time must not move the worm at all
        p.update(Player.MOVE_COOLDOWN_MS * 5, grid);
        assertEquals(0, p.getCol());
    }

    // ------------------------------------------------------------------
    // Enemy base class (via a deterministic subclass) and WhiteBird
    // ------------------------------------------------------------------

    /**
     * A vertical step moves the enemy but keeps the most recent
     * horizontal facing, so it stays on the left-facing frame set while
     * crawling up or down (SPECS.md Section 5).
     */
    @Test
    public void verticalStepKeepsEnemyFacingHorizontal() {
        Grid grid = openGrid();
        FixedEnemy enemy = new FixedEnemy(5, 4, Direction.DOWN);

        enemy.update(400, grid);

        assertEquals(5, enemy.getCol());
        assertEquals(5, enemy.getRow(), "enemy should have stepped down");
        assertEquals(Direction.LEFT, enemy.getFacing(),
                "a vertical step must not change facing");
        assertTrue(enemy.getFrameNumber() >= 1
                        && enemy.getFrameNumber() <= 4,
                "left-facing frames must be used after a vertical step");
    }

    /**
     * When the chosen direction is blocked, the enemy rests in place on
     * its base frame and stays ready for its next choice instead of
     * accumulating cooldown debt.
     */
    @Test
    public void blockedEnemyStepRestsInPlace() {
        Grid grid = openGrid();
        FixedEnemy enemy = new FixedEnemy(0, 4, Direction.LEFT);

        // Feed the blocked step in small ticks, then one big tick
        enemy.update(200, grid);
        enemy.update(200, grid);
        enemy.update(1000, grid);

        assertEquals(0, enemy.getCol());
        assertEquals(4, enemy.getRow());
        assertFalse(enemy.isSliding());
        assertEquals(1.0, enemy.getStepProgress(), 0.0001);
        assertEquals(1, enemy.getFrameNumber(), "resting on the base frame");
    }

    /**
     * resetToSpawn snaps a roaming enemy home, ends any slide, and
     * restores its spawn cell as the resting spot (anti-trap rule,
     * SPECS.md Section 2.5).
     */
    @Test
    public void enemyResetToSpawnSnapsHomeAndStopsSliding() {
        Grid grid = openGrid();
        FixedEnemy enemy = new FixedEnemy(2, 2, Direction.RIGHT);

        // Roam four cells right, partway through the fourth step
        enemy.update(400, grid);
        enemy.update(400, grid);
        enemy.update(400, grid);
        enemy.update(200, grid);
        assertEquals(6, enemy.getCol());
        assertTrue(enemy.isSliding());

        enemy.resetToSpawn();

        assertEquals(enemy.getSpawnCol(), enemy.getCol());
        assertEquals(enemy.getSpawnRow(), enemy.getRow());
        assertFalse(enemy.isSliding());
        // The facing survives the relocation, so the bird rests on the
        // base frame of its last facing (RIGHT here, i.e. frame 5)
        assertEquals(Direction.RIGHT, enemy.getFacing());
        assertEquals(5, enemy.getFrameNumber());
    }

    /**
     * Manhattan distance counts cell steps in straight lines: zero to the
     * enemy's own cell, the sum of the column and row gaps to any other,
     * and it grows as the bird roams away from the worm.
     */
    @Test
    public void manhattanDistanceCountsCellSteps() {
        WhiteBird bird = new WhiteBird(5, 4, new Random(1));

        assertEquals(0, bird.manhattanDistanceTo(5, 4), "own cell");
        assertEquals(3, bird.manhattanDistanceTo(8, 4), "straight right");
        assertEquals(3, bird.manhattanDistanceTo(5, 1), "straight up");
        assertEquals(2, bird.manhattanDistanceTo(6, 5), "diagonal");
        assertEquals(8, bird.manhattanDistanceTo(1, 0), "far corner");
    }

    /**
     * The plain (game-use) WhiteBird constructor must produce a bird that
     * also obeys the maze rules: with a truly random source it wanders
     * around but never escapes the grid or enters a wall.
     */
    @Test
    public void defaultConstructorBirdStillRoamsSafely() {
        Grid grid = openGrid();
        WhiteBird bird = new WhiteBird(4, 4);
        Set<String> visited = new HashSet<>();

        for (int i = 0; i < 1000; i++) {
            bird.update(64, grid);
            assertTrue(grid.inBounds(bird.getCol(), bird.getRow()),
                    "bird left the grid");
            assertEquals(Grid.OPEN, grid.getCell(bird.getCol(),
                    bird.getRow()), "bird entered a wall");
            visited.add(bird.getCol() + "," + bird.getRow());
        }

        assertTrue(visited.size() > 1, "an unseeded bird must still roam");
        assertEquals(WhiteBird.MOVE_COOLDOWN_MS, bird.getMoveCooldownMs());
    }
}
