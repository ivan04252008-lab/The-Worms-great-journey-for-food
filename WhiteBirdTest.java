import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * WhiteBirdTest class
 * JUnit tests for the White Bird's random roaming (DECISIONS.md step 4,
 * SPECS.md Sections 4.2 and 5.2). These exercise the GUI-free Enemy and
 * WhiteBird logic directly, without opening a window: the bird must stay
 * inside the maze, never pass through walls, roam around, slide smoothly
 * like the worm, animate through its 8 facing-aware frames, and move
 * slower than the player.
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class WhiteBirdTest {

    // Small helper: build a plain all-open 10x8 grid for testing
    private Grid openGrid() {
        return new Grid(10, 8, 64, 800, 600);
    }

    // Small helper: build the level-1 blueprint used by the game
    private Grid levelGrid() {
        Grid grid = new Grid(10, 8, 64, 800, 600);
        grid.applyLayout(new String[] {
            "##########",
            "#........#",
            "#.######.#",
            "#......#.#",
            "..#.....DE",
            "#.######.#",
            "#........#",
            "##########"
        });
        return grid;
    }

    /**
     * The bird starts on its spawn cell, resting on a base frame, and is
     * slower than the worm (SPECS.md Section 4.2).
     */
    @Test
    public void startsAtSpawnAndIsSlowerThanPlayer() {
        WhiteBird bird = new WhiteBird(8, 1, new Random(1));

        assertEquals(8, bird.getCol());
        assertEquals(1, bird.getRow());
        // Resting on the left base frame before its first step
        assertEquals(1, bird.getFrameNumber());
        // The roamer must not just be slower than the worm, but clearly
        // slower (at least a third again per step) so the player who keeps
        // moving can always outrun it.
        assertTrue(bird.getMoveCooldownMs()
                        >= Player.MOVE_COOLDOWN_MS * 4 / 3,
                "White Bird must be clearly slower than the player, but is "
                        + bird.getMoveCooldownMs() + "ms vs player's "
                        + Player.MOVE_COOLDOWN_MS + "ms");
    }

    /**
     * With a fully walkable neighborhood, the seeded bird picks exactly the
     * direction the same seeded Random predicts: the "random" walk is
     * reproducible when the random source is injected.
     */
    @Test
    public void seededRandomPicksPredictedDirection() {
        Grid grid = openGrid();
        // Direction.values() order is UP, DOWN, LEFT, RIGHT, and on an open
        // grid all four are walkable, so the first choice is simply the
        // first nextInt(4) of the same seed.
        WhiteBird bird = new WhiteBird(5, 4, new Random(42));
        Direction expected = Direction.values()[new Random(42).nextInt(4)];

        bird.update(WhiteBird.MOVE_COOLDOWN_MS, grid);

        assertEquals(5 + expected.getDCol(), bird.getCol());
        assertEquals(4 + expected.getDRow(), bird.getRow());
    }

    /**
     * Over a long roam the bird keeps moving to new cells instead of
     * freezing in place: it visits several distinct cells.
     */
    @Test
    public void birdActuallyRoamsAround() {
        Grid grid = levelGrid();
        WhiteBird bird = new WhiteBird(5, 1, new Random(7));
        Set<String> visited = new HashSet<>();

        for (int i = 0; i < 400; i++) {
            bird.update(64, grid);
            visited.add(bird.getCol() + "," + bird.getRow());
        }

        assertTrue(visited.size() >= 5,
                "bird should wander many cells but visited only " + visited);
    }

    /**
     * The bird can never end up inside a wall or outside the grid, no
     * matter how many ticks it roams the level-1 maze.
     */
    @Test
    public void roamingNeverLeavesWalkableGround() {
        Grid grid = levelGrid();
        WhiteBird bird = new WhiteBird(5, 1, new Random(123));

        for (int i = 0; i < 1000; i++) {
            bird.update(64, grid);
            assertTrue(grid.inBounds(bird.getCol(), bird.getRow()),
                    "bird left the grid at " + bird.getCol() + ","
                            + bird.getRow());
            // The bird's cell must be open dirt, never grass, rock, door,
            // or the exit hole (the door is locked here).
            assertEquals(Grid.OPEN, grid.getCell(bird.getCol(), bird.getRow()),
                    "bird entered a non-open cell");
        }
    }

    /**
     * A bird boxed in by walls on all sides stays put on its cell.
     */
    @Test
    public void boxedInBirdStaysPut() {
        Grid grid = new Grid(5, 5, 64, 400, 400);
        grid.applyLayout(new String[] {
            "#####",
            "###.#",  // (3,1) reachable pocket? no — build a closed pocket
            "#####",
            "#####",
            "#####"
        });
        // Put the bird on the single open cell (3,1): all neighbors are '#'.
        WhiteBird bird = new WhiteBird(3, 1, new Random(3));

        for (int i = 0; i < 20; i++) {
            bird.update(64, grid);
        }

        assertEquals(3, bird.getCol());
        assertEquals(1, bird.getRow());
    }

    /**
     * A horizontal step flips the facing so the bird draws the matching
     * frame set: LEFT uses frames 1-4 and RIGHT uses frames 5-8.
     */
    @Test
    public void horizontalFacingSwitchesFrameSets() {
        Grid grid = openGrid();
        WhiteBird bird = new WhiteBird(5, 4);
        // Force deterministic choices: seed picked so first two choices
        // differ in horizontal direction; easier — check both sets appear
        // over a long seeded roam instead.
        Set<Integer> leftSeen = new HashSet<>();
        Set<Integer> rightSeen = new HashSet<>();
        Random seeded = new Random(11);
        WhiteBird roamer = new WhiteBird(5, 4, seeded);

        for (int i = 0; i < 400; i++) {
            roamer.update(64, grid);
            int frame = roamer.getFrameNumber();
            assertTrue(frame >= 1 && frame <= 8,
                    "frame out of range: " + frame);
            if (frame <= 4) {
                leftSeen.add(frame);
            } else {
                rightSeen.add(frame);
            }
        }
        // Over hundreds of random steps on an open grid the bird should
        // have walked both directions and animated through both frame sets.
        assertTrue(leftSeen.size() >= 2, "expected left-facing frames "
                + "1-4 while roaming, saw " + leftSeen);
        assertTrue(rightSeen.size() >= 2, "expected right-facing frames "
                + "5-8 while roaming, saw " + rightSeen);
        assertEquals(bird.getFrameNumber(), 1);  // untouched bird rests on 1
    }

    /**
     * Movement is smooth like the worm's: in the middle of a step the
     * bird's drawn position lies strictly between the two cell centers.
     */
    @Test
    public void birdSlidesBetweenCellsInsteadOfTeleporting() {
        Grid grid = openGrid();
        // Seed chosen (and verified by the replay below) so the first
        // choice is a horizontal step.
        Random seed = new Random(42);
        int choice = new Random(42).nextInt(4);
        Direction first = Direction.values()[choice];
        WhiteBird bird = new WhiteBird(5, 4, seed);

        // Half a cooldown: mid-slide
        bird.update(WhiteBird.MOVE_COOLDOWN_MS / 2, grid);

        double midX = bird.getPixelX(grid);
        double midY = bird.getPixelY(grid);
        double fromX = grid.cellCenterX(5);
        double fromY = grid.cellCenterY(4);
        if (first.isHorizontal()) {
            double toX = grid.cellCenterX(5 + first.getDCol());
            assertTrue(midX > Math.min(fromX, toX) && midX < Math.max(fromX, toX),
                    "mid-slide x should be between cells");
        } else {
            double toY = grid.cellCenterY(4 + first.getDRow());
            assertTrue(midY > Math.min(fromY, toY) && midY < Math.max(fromY, toY),
                    "mid-slide y should be between cells");
        }
        assertTrue(bird.isSliding());
        assertNotEquals(0.0, bird.getStepProgress(), 0.0001);
    }

    /**
     * After being relocated (anti-trap on player respawn), the bird is back
     * on its spawn cell, resting on a base frame.
     */
    @Test
    public void resetToSpawnReturnsBirdHome() {
        Grid grid = levelGrid();
        WhiteBird bird = new WhiteBird(5, 1, new Random(9));

        for (int i = 0; i < 40; i++) {
            bird.update(64, grid);
        }
        bird.resetToSpawn();

        assertEquals(5, bird.getCol());
        assertEquals(1, bird.getRow());
        assertTrue(!bird.isSliding(), "bird should be resting after reset");
    }
}
