import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * CrowTest class
 * JUnit tests for the Crow's hunt (DECISIONS.md step 5, SPECS.md Section
 * 4.3 as modified by the author's request). These exercise the GUI-free
 * Crow logic directly, without opening a window: the crow must be slower
 * than the White Bird, spot the worm only within its per-level sight range
 * and never through walls, chase greedily toward the last sighting, give up
 * five seconds after it last saw the worm, walk itself back to its patrol
 * area about ten seconds after losing sight, refresh the hunt on a new
 * sighting, stay inside a small patrol area around its spawn while unaware,
 * and calm down again after the worm is caught and respawned.
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class CrowTest {

    // Small helper: build a plain all-open 10x8 grid for testing
    private Grid openGrid() {
        return new Grid(10, 8, 64, 800, 600);
    }

    // Small helper: an all-open grid with a single wall segment between two
    // corridors, used to prove the crow cannot see through walls.
    private Grid walledGrid() {
        Grid grid = openGrid();
        // A vertical wall slice at column 5, rows 1..6.
        for (int r = 1; r <= 6; r++) {
            grid.setCell(5, r, Grid.WALL);
        }
        return grid;
    }

    /**
     * The crow starts on its spawn cell resting on a base frame, and is a
     * little slower per step than the roaming White Bird (author request:
     * "slower than the white bird by a bit").
     */
    @Test
    public void startsAtSpawnAndIsSlowerThanWhiteBird() {
        Crow crow = new Crow(3, 4, 5, new Random(1));

        assertEquals(3, crow.getCol());
        assertEquals(4, crow.getRow());
        assertEquals(1, crow.getFrameNumber(),
                "a resting crow shows its base frame");
        // Slower than the White Bird...
        assertTrue(crow.getMoveCooldownMs() > WhiteBird.MOVE_COOLDOWN_MS,
                "crow must be slower than the bird, but is "
                        + crow.getMoveCooldownMs() + "ms vs bird's "
                        + WhiteBird.MOVE_COOLDOWN_MS + "ms");
        // ...but only by a bit (at most half again as long per step).
        assertTrue(crow.getMoveCooldownMs()
                        <= WhiteBird.MOVE_COOLDOWN_MS * 3 / 2,
                "crow should not be dramatically slower than the bird");
    }

    /**
     * Sight is limited by range: the crow notices the worm across an open
     * room only up to its sight range, and never beyond it, so it cannot
     * snipe the player from across the whole maze.
     */
    @Test
    public void sightIsCappedByRange() {
        Grid grid = openGrid();
        Crow crow = new Crow(1, 1, 5, new Random(2));

        // Manhattan distance 4: inside range 5, straight open view.
        assertTrue(crow.seesPlayer(grid, 5, 1));
        // Manhattan distance 5: exactly at the edge, still seen.
        assertTrue(crow.seesPlayer(grid, 6, 1));
        // Manhattan distance 6: one step beyond, invisible despite open ground.
        assertFalse(crow.seesPlayer(grid, 7, 1));
    }

    /**
     * The crow never sees through solid ground: a wall between the crow and
     * the worm hides the worm even when it is well inside the sight range.
     */
    @Test
    public void wallsBlockTheCrowsSight() {
        Grid grid = walledGrid();
        Crow crow = new Crow(3, 4, 5, new Random(3));

        // Worm at (8, 4): distance 5 (in range) but the wall at (5, 4)
        // sits directly on the line between them.
        assertFalse(crow.seesPlayer(grid, 8, 4),
                "crow must not see through a wall");
        // Worm at (3, 2): same side of the wall, clear diagonal path.
        assertTrue(crow.seesPlayer(grid, 3, 2));
    }

    /**
     * A Level 3 crow (sight range 7) outsees a Level 2 crow (range 5) at the
     * same distance, verifying the per-level range difference requested by
     * the author.
     */
    @Test
    public void levelThreeCrowsSeeFartherThanLevelTwoCrows() {
        Grid grid = openGrid();
        Crow levelTwo = new Crow(1, 4, 5, new Random(4));
        Crow levelThree = new Crow(1, 4, 7, new Random(4));

        // Worm at (8, 4) is 7 cells away: too far for Level 2's crow,
        // just within reach for Level 3's.
        assertFalse(levelTwo.seesPlayer(grid, 8, 4));
        assertTrue(levelThree.seesPlayer(grid, 8, 4));
    }

    /**
     * When the crow sees the worm it begins hunting: its very next step
     * reduces the distance to the worm (greedy chase, SPECS.md 4.3).
     */
    @Test
    public void chasesTowardTheWormWhenItSeesIt() {
        Grid grid = openGrid();
        Crow crow = new Crow(2, 4, 5, new Random(5));
        int distanceBefore = crow.manhattanDistanceTo(6, 4);

        // One full cooldown tick with the worm plainly in sight.
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 6, 4);

        assertTrue(crow.isChasing(), "a sighting must start the 5s hunt");
        assertEquals(distanceBefore - 1, crow.manhattanDistanceTo(6, 4),
                "the crow should close in by exactly one cell per step");
    }

    /**
     * The hunt is temporary: after five seconds without a new sighting the
     * crow gives up, and at 4999 ms of lost sight it is still hunting
     * (elapsed-time driven, so no test waits in real time).
     */
    @Test
    public void chaseStopsFiveSecondsAfterLastSighting() {
        Grid grid = openGrid();
        Crow crow = new Crow(2, 4, 5, new Random(6));
        // Confirm a sighting first.
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 5, 4);
        assertTrue(crow.isChasing());

        // Worm leaves the maze corner, far outside any range: no new
        // sightings from here on.
        int goneCol = 9;
        int goneRow = 7;
        crow.update(4999, grid, goneCol, goneRow);
        assertTrue(crow.isChasing(), "still hunting 4999 ms after the last "
                + "sighting");
        crow.update(2, grid, goneCol, goneRow);
        assertFalse(crow.isChasing(),
                "the hunt must end once 5000 ms pass without a sighting");
    }

    /**
     * A fresh sighting refreshes the five-second hunt, so a worm that keeps
     * popping into view stays chased.
     */
    @Test
    public void newSightingRefreshesTheHunt() {
        Grid grid = openGrid();
        Crow crow = new Crow(4, 4, 5, new Random(7));
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 7, 4);  // seen once
        crow.update(4000, grid, 0, 0);                   // 4s out of sight
        assertTrue(crow.isChasing());

        // Worm strolls back into view: the timer restarts at 5000 ms.
        crow.update(64, grid, 7, 4);
        assertTrue(crow.isChasing());
        crow.update(4999, grid, 0, 0);
        assertTrue(crow.isChasing(),
                "the refreshed hunt must also last a full 5 seconds");
        crow.update(2, grid, 0, 0);
        assertFalse(crow.isChasing());
    }

    /**
     * While it has never seen the worm, the crow only mills about its own
     * area: over a long patrol it never strays further than the patrol
     * radius from its spawn cell.
     */
    @Test
    public void unawareCrowStaysInsideItsPatrolArea() {
        Grid grid = openGrid();
        Crow crow = new Crow(5, 4, 5, new Random(8));
        // The worm parks in the far corner: Manhattan distance >= 9 from
        // every cell the crow can ever reach, so it is never spotted.
        int wormCol = 0;
        int wormRow = 7;

        for (int i = 0; i < 1000; i++) {
            crow.update(64, grid, wormCol, wormRow);
            assertFalse(crow.isChasing(),
                    "crow should never see the worm in this setup");
            int leash = Math.abs(crow.getCol() - 5)
                    + Math.abs(crow.getRow() - 4);
            assertTrue(leash <= Crow.PATROL_RADIUS,
                    "crow wandered " + leash + " cells from its spawn: "
                            + crow.getCol() + "," + crow.getRow());
        }
    }

    /**
     * The patrol really wanders (a little, as requested): over many ticks
     * the crow visits several different cells inside its patrol area rather
     * than standing perfectly still.
     */
    @Test
    public void patrolVisitsSeveralCellsButStaysNearSpawn() {
        Grid grid = openGrid();
        Crow crow = new Crow(5, 4, 5, new Random(9));
        java.util.Set<String> visited = new java.util.HashSet<>();

        for (int i = 0; i < 600; i++) {
            // Worm parked at (9,0): at least 6 cells from every cell the
            // leashed crow can reach, so it can never be spotted.
            crow.update(64, grid, 9, 0);
            visited.add(crow.getCol() + "," + crow.getRow());
        }

        assertFalse(crow.isChasing(), "this patrol must never start a hunt");
        assertTrue(visited.size() >= 4,
                "crow should mill around several cells, visited " + visited);
    }

    /**
     * After the worm is caught, GamePanel sends every crow home; the crow
     * must forget its hunt so it does not immediately charge the respawning
     * worm (SPECS.md Section 2.5 anti-trap rule).
     */
    @Test
    public void resetToSpawnCancelsTheHunt() {
        Grid grid = openGrid();
        Crow crow = new Crow(2, 4, 5, new Random(10));
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 5, 4);
        assertTrue(crow.isChasing());

        crow.resetToSpawn();

        assertFalse(crow.isChasing());
        assertEquals(2, crow.getCol());
        assertEquals(4, crow.getRow());
    }

    /**
     * A hunting crow blocked by a wall does not phase through it: the worm
     * shows itself on one side of the wall slice, then hides directly behind
     * it. The crow keeps hunting the last sighting, and every step it takes
     * (including the one aimed straight at the wall) lands on walkable
     * ground — greedy chase without pathfinding, SPECS.md 4.3.
     */
    @Test
    public void chaseNeverWalksThroughWalls() {
        Grid grid = walledGrid();
        Crow crow = new Crow(3, 4, 5, new Random(11));
        // First sighting: worm standing right next to the crow at (4, 4).
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 4, 4);
        assertTrue(crow.isChasing());

        // Worm steps to (6, 4) behind the wall at (5, 4): invisible now,
        // but the 5-second hunt keeps steering the crow into the wall.
        for (int i = 0; i < 200; i++) {
            crow.update(64, grid, 6, 4);
            assertTrue(grid.isWalkable(crow.getCol(), crow.getRow()),
                    "crow stood on a blocked cell " + crow.getCol() + ","
                            + crow.getRow());
        }
    }

    /**
     * The crow does not freeze where the hunt ends: once the 5-second chase
     * expires it immediately starts walking back toward its spawn cell
     * (author request for DECISIONS.md step 5: return home about 10 seconds
     * after losing sight, by walking).
     */
    @Test
    public void crowWalksHomeInsteadOfFreezingAfterTheHunt() {
        Grid grid = openGrid();
        Crow crow = new Crow(1, 4, 5, new Random(12));
        // One sighting of the worm at (5, 4), then it hides at (9, 0),
        // farther than sight from every cell the crow will ever visit.
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 5, 4);
        assertTrue(crow.isChasing());

        // Run just past the 5-second hunt: 79 ticks of 64 ms = 5056 ms.
        for (int i = 0; i < 79; i++) {
            crow.update(64, grid, 9, 0);
        }
        assertFalse(crow.isChasing(), "the hunt should have ended");
        assertTrue(crow.isReturning(),
                "the crow should be walking home, not stopped");

        // It keeps closing the distance to its spawn instead of standing
        // still at the spot where it lost the worm.
        int homeDistBefore = crow.manhattanDistanceTo(crow.getSpawnCol(),
                crow.getSpawnRow());
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 9, 0);
        assertTrue(crow.manhattanDistanceTo(crow.getSpawnCol(),
                        crow.getSpawnRow()) < homeDistBefore,
                "a returning crow must step toward its spawn cell");
    }

    /**
     * The walk home is routed AROUND walls, not into them (author
     * complaint): the worm lures the crow through the only gap in a wall
     * column to the far side, then hides in a sealed corner pocket where
     * it can never be spotted again. The crow must retrace its route
     * through the gap and reach its patrol area again, instead of
     * pressing against the rock face like a greedy chaser would.
     */
    @Test
    public void returnRouteWalksAroundWallsHome() {
        // Open grid with a vertical wall at column 4, rows 1-7, so the only
        // way between the two halves is the gap along the top row 0.
        Grid grid = openGrid();
        for (int r = 1; r <= 7; r++) {
            grid.setCell(4, r, Grid.WALL);
        }
        // A sealed one-cell pocket in the bottom-right corner: (9, 7) is
        // walled off by (8, 6), (8, 7) and (9, 6), so the hiding worm can
        // never re-trigger a hunt from any cell the crow can stand on.
        grid.setCell(8, 6, Grid.WALL);
        grid.setCell(8, 7, Grid.WALL);
        grid.setCell(9, 6, Grid.WALL);

        // Crow's home is on the LEFT half at (1, 5). The worm walks it
        // up to the gap, across the wall, and onto the RIGHT half, one
        // sighting per step, then ducks into the pocket.
        Crow crow = new Crow(1, 5, 5, new Random(14));
        int[][] bait = {{1, 3}, {1, 1}, {3, 0}, {3, 0}, {3, 0}, {3, 0},
                        {3, 0}, {5, 0}, {5, 0}};
        for (int[] cell : bait) {
            crow.update(Crow.MOVE_COOLDOWN_MS, grid, cell[0], cell[1]);
        }
        // Sanity: the crow really was lured onto the far side of the wall.
        assertTrue(crow.getCol() > 4,
                "the bait should have pulled the crow right of the wall, "
                        + "but it is at " + crow.getCol() + ","
                        + crow.getRow());

        // Worm hides in the sealed pocket at (9, 7). Every step must stay
        // on walkable ground, and the crow must eventually be routed back
        // home through the gap (its 10-second budget plus the keep-walking
        // safety net) instead of stalling at the wall face.
        for (int i = 0; i < 400; i++) {
            crow.update(64, grid, 9, 7);
            assertTrue(grid.isWalkable(crow.getCol(), crow.getRow()),
                    "crow stood on a wall cell " + crow.getCol() + ","
                            + crow.getRow());
            if (Math.abs(crow.getCol() - 1) + Math.abs(crow.getRow() - 5)
                    <= Crow.PATROL_RADIUS) {
                return;  // made it home: test passes
            }
        }
        org.junit.jupiter.api.Assertions.fail("the crow never routed itself "
                + "back to its patrol area; it is stranded at "
                + crow.getCol() + "," + crow.getRow());
    }

    /**
     * The sight range the level hands the crow is both reported by
     * getSightRange and actually enforced: a range-3 crow spots a worm
     * exactly 3 cells away in an open corridor but loses it at 4, and a
     * range-7 crow still sees that same far worm.
     */
    @Test
    public void sightRangeIsReportedAndEnforced() {
        Grid grid = openGrid();
        Crow shortSighted = new Crow(1, 4, 3, new Random(21));
        Crow sharpEyed = new Crow(1, 4, 7, new Random(21));

        assertEquals(3, shortSighted.getSightRange());
        assertEquals(7, sharpEyed.getSightRange());

        // Worm at (4, 4): Manhattan distance 3, right at the edge.
        assertTrue(shortSighted.seesPlayer(grid, 4, 4));
        // Worm at (5, 4): distance 4, one cell too far for the range-3 crow
        // but still inside the range-7 crow's view.
        assertFalse(shortSighted.seesPlayer(grid, 5, 4));
        assertTrue(sharpEyed.seesPlayer(grid, 5, 4));
    }

    /**
     * The game-built constructor (no Random argument) must produce a crow
     * that behaves like any other: it starts on its spawn cell and, with the
     * worm parked far outside its sight, its random patrol keeps it leashed
     * near home and never triggers a hunt, no matter which seed the fresh
     * random source happens to use.
     */
    @Test
    public void gameConstructorBuildsASafePatrollingCrow() {
        Grid grid = openGrid();
        // Crow patrols around (5, 4); worm sits at (0, 0), always at least
        // 7 cells away while the crow stays on its 2-cell leash, so a crow
        // with sight 5 can never spot it.
        Crow crow = new Crow(5, 4, 5);

        assertEquals(5, crow.getSightRange());
        assertEquals(5, crow.getCol());
        assertEquals(4, crow.getRow());

        for (int i = 0; i < 400; i++) {
            crow.update(64, grid, 0, 0);
            assertFalse(crow.isChasing(),
                    "a far-away worm must never start a hunt");
            int leash = Math.abs(crow.getCol() - 5)
                    + Math.abs(crow.getRow() - 4);
            assertTrue(leash <= Crow.PATROL_RADIUS,
                    "an unaware crow must stay inside its patrol area, but is"
                            + " " + leash + " cells from spawn at "
                            + crow.getCol() + "," + crow.getRow());
        }
    }

    /**
     * End-to-end timing of the detour: from the last sighting, the crow
     * hunts for 5 seconds and then walks the rest of the way back, so about
     * 10 seconds later it is inside its patrol area again (author request,
     * DECISIONS.md step 5).
     */
    @Test
    public void crowIsBackHomeTenSecondsAfterLosingSight() {
        Grid grid = openGrid();
        Crow crow = new Crow(1, 4, 5, new Random(13));
        // Last (and only) sighting of the worm at (5, 4).
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 5, 4);
        crow.update(Crow.MOVE_COOLDOWN_MS, grid, 5, 4);

        // Worm vanishes to (9, 0): out of sight from everywhere the crow
        // roams. Run a full 10 seconds of ticks after the sighting.
        for (int i = 0; i < 156; i++) {
            crow.update(64, grid, 9, 0);
        }

        assertFalse(crow.isChasing(), "no hunt should be running");
        int leash = Math.abs(crow.getCol() - 1) + Math.abs(crow.getRow() - 4);
        assertTrue(leash <= Crow.PATROL_RADIUS,
                "10 seconds after losing the worm the crow should be back in"
                        + " its patrol area, but is " + leash
                        + " cells from spawn at " + crow.getCol() + ","
                        + crow.getRow());
    }
}
