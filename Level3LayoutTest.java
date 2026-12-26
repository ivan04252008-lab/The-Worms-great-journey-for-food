import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Level3LayoutTest class
 * Headless checks for the Level 3 blueprint (DECISIONS.md step 7). The
 * maze must be solvable, hard but fair: every open cell reachable from
 * the spawn, the walls spread out (no big solid clumps), the door
 * approachable from several sides, and — like Level 2 — heavily LOOPED,
 * meaning no single ordinary corridor cell can seal the exit off from
 * the worm (so the roaming White Bird can never camp the only road).
 * The Level 3 White Bird must also start in a different corner of the
 * maze from the bird in Levels 1 and 2.
 *
 * <p>The blueprint is duplicated here on purpose: these are design
 * guarantees of the layout itself, so the test pins the exact strings
 * rather than trusting Main to keep them in sync.</p>
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class Level3LayoutTest {
    // Level 3 terrain blueprint, copied from Main.buildLevels()
    private static final String[] LAYOUT = {
        "#################",
        "#.........#.....#",
        "#.#####.#.#.#.###",
        "#.#...#.....#...#",
        "###.#.#.#.#####.#",
        "#...#...#.....#.#",
        "..#####.#.#####DE",
        "#...#...#.#.....#",
        "#.#.#.#.#.#.#.#.#",
        "#.#.#.#.....#...#",
        "#.###.###.#####.#",
        "#.........#.....#",
        "#################"
    };
    private static final int COLS = 17;
    private static final int ROWS = 13;
    // The worm's entrance hole and the cell just inside it. The throat is
    // the one place a single wall gap is unavoidable in a one-entrance
    // maze, so the articulation checks skip those two cells.
    private static final int SPAWN_COL = 0;
    private static final int SPAWN_ROW = ROWS / 2;   // 6
    private static final int THROAT_COL = 1;
    private static final int DOOR_COL = 15;
    private static final int DOOR_ROW = 6;
    private static final int EXIT_COL = 16;
    // The White Bird's spawn for Level 3 (bottom-right corridor)
    private static final int BIRD_COL = 15;
    private static final int BIRD_ROW = 11;
    // The sixteen apple cells for Level 3
    private static final int[][] APPLES = {
        {1, 1}, {7, 1}, {13, 1}, {3, 3}, {15, 3}, {1, 5}, {9, 5},
        {13, 5}, {5, 7}, {11, 7}, {15, 7}, {3, 9}, {7, 9}, {11, 9},
        {1, 11}, {9, 11}
    };

    /**
     * Returns true when (col, row) is walkable in the blueprint, counting
     * the door and exit as open because the door can always be unlocked.
     *
     * @param col column index
     * @param row row index
     * @return true if the cell is not a wall
     */
    private static boolean isOpen(int col, int row) {
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) {
            return false;
        }
        return LAYOUT[row].charAt(col) != '#';
    }

    /**
     * Flood fills from the spawn over all open cells, optionally ignoring
     * one blocked cell, and returns the set of reached cells encoded as
     * {@code row * COLS + col} integers.
     *
     * @param blockCol column of the extra cell to treat as a wall, or -1
     *                 to block nothing extra
     * @param blockRow row of the extra cell to treat as a wall
     * @return the reached cells
     */
    private static Set<Integer> flood(int blockCol, int blockRow) {
        Set<Integer> seen = new HashSet<>();
        Queue<int[]> queue = new ArrayDeque<>();
        seen.add(SPAWN_ROW * COLS + SPAWN_COL);
        queue.add(new int[]{SPAWN_COL, SPAWN_ROW});
        int[] dc = {1, -1, 0, 0};
        int[] dr = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            int[] cell = queue.poll();
            for (int i = 0; i < 4; i++) {
                int nc = cell[0] + dc[i];
                int nr = cell[1] + dr[i];
                if ((nc == blockCol && nr == blockRow) || !isOpen(nc, nr)) {
                    continue;
                }
                if (seen.add(nr * COLS + nc)) {
                    queue.add(new int[]{nc, nr});
                }
            }
        }
        return seen;
    }

    /**
     * The blueprint must have exactly the Level 3 dimensions, a solid
     * rock border everywhere except the single entrance hole on the left
     * and the exit hole on the right (both on the middle row).
     */
    @Test
    public void borderHasOnlyEntranceAndExitHoles() {
        assertEquals(ROWS, LAYOUT.length);
        for (String line : LAYOUT) {
            assertEquals(COLS, line.length());
        }
        for (int c = 0; c < COLS; c++) {
            assertFalse(isOpen(c, 0), "top border must be solid");
            assertFalse(isOpen(c, ROWS - 1), "bottom border must be solid");
        }
        for (int r = 0; r < ROWS; r++) {
            assertEquals(r == SPAWN_ROW, isOpen(0, r),
                    "left border open only at the entrance row");
            assertEquals(r == DOOR_ROW, isOpen(EXIT_COL, r),
                    "right border open only at the exit tile");
        }
        assertEquals('E', LAYOUT[DOOR_ROW].charAt(EXIT_COL));
        assertEquals('D', LAYOUT[DOOR_ROW].charAt(DOOR_COL));
    }

    /**
     * Every open cell must be reachable from the spawn (with the door
     * counted as open), so no apple or the bird can sit in a pocket the
     * worm cannot enter (SPECS.md 6.1 reachability rule).
     */
    @Test
    public void everyOpenCellIsReachable() {
        Set<Integer> reached = flood(-1, -1);
        assertTrue(reached.contains(DOOR_ROW * COLS + DOOR_COL),
                "the door must be reachable");
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (isOpen(c, r)) {
                    assertTrue(reached.contains(r * COLS + c),
                            "open cell (" + c + ", " + r
                                    + ") is unreachable from the spawn");
                }
            }
        }
    }

    /**
     * The walls must stay spread out: no 3x3 solid block anywhere inside
     * the maze (same clump rule the Level 2 test enforces).
     */
    @Test
    public void noThreeByThreeWallClump() {
        for (int r = 1; r < ROWS - 3; r++) {
            for (int c = 1; c < COLS - 3; c++) {
                boolean solid = true;
                for (int i = 0; i < 3 && solid; i++) {
                    for (int j = 0; j < 3 && solid; j++) {
                        solid = !isOpen(c + i, r + j);
                    }
                }
                assertFalse(solid,
                        "3x3 wall clump at (" + c + ", " + r + ")");
            }
        }
    }

    /**
     * The maze must stay heavily looped like Level 2: blocking any single
     * open cell other than the entrance throat (and the door/exit
     * themselves) must still leave a path from the spawn to the door, so
     * the White Bird can never camp the only road to the exit.
     */
    @Test
    public void removingAnySingleCellNeverSealsTheDoor() {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                boolean skip = !isOpen(c, r) || (c == SPAWN_COL
                        && r == SPAWN_ROW) || (c == THROAT_COL
                        && r == SPAWN_ROW) || (c == DOOR_COL
                        && r == DOOR_ROW) || (c == EXIT_COL
                        && r == DOOR_ROW);
                if (skip) {
                    continue;
                }
                Set<Integer> reached = flood(c, r);
                assertTrue(reached.contains(DOOR_ROW * COLS + DOOR_COL),
                        "blocking (" + c + ", " + r
                                + ") would seal the door: not enough routes");
            }
        }
    }

    /**
     * The door needs several open neighbours so the worm can arrive from
     * more than one direction.
     */
    @Test
    public void doorHasMultipleApproaches() {
        List<String> approaches = new ArrayList<>();
        int[][] around = {{DOOR_COL - 1, DOOR_ROW}, {DOOR_COL + 1, DOOR_ROW},
                          {DOOR_COL, DOOR_ROW - 1}, {DOOR_COL, DOOR_ROW + 1}};
        for (int[] cell : around) {
            // the exit tile behind the door does not count as an approach
            if (cell[0] != EXIT_COL && isOpen(cell[0], cell[1])) {
                approaches.add("(" + cell[0] + ", " + cell[1] + ")");
            }
        }
        assertTrue(approaches.size() >= 2,
                "door needs 2+ open approaches, found " + approaches);
    }

    /**
     * Every apple must sit on a distinct open cell, there must be sixteen
     * of them, and seven must unlock the door (SPECS.md 6.2 / 8.2).
     */
    @Test
    public void applesSitOnOpenDistinctCells() {
        Set<Integer> used = new HashSet<>();
        for (int[] cell : APPLES) {
            assertTrue(isOpen(cell[0], cell[1]),
                    "apple (" + cell[0] + ", " + cell[1] + ") is inside wall");
            assertTrue(used.add(cell[1] * COLS + cell[0]),
                    "duplicate apple cell (" + cell[0] + ", " + cell[1] + ")");
            assertFalse(cell[0] == SPAWN_COL && cell[1] == SPAWN_ROW,
                    "no apple on the spawn");
        }
        assertEquals(16, APPLES.length, "Level 3 places 16 apples");
        Level level = new Level(3, COLS, ROWS, LAYOUT, BIRD_COL, BIRD_ROW,
                APPLES, 7);
        assertEquals(7, level.getRequired(),
                "7 apples unlock the Level 3 door");
    }

    /**
     * The White Bird's start must move to a different corner of the maze
     * for every level: Level 1 puts it top-right, Level 2 top-middle, and
     * Level 3 must place it in the BOTTOM-right, far from the entrance.
     */
    @Test
    public void birdStartsInBottomRightUnlikeOtherLevels() {
        assertTrue(isOpen(BIRD_COL, BIRD_ROW),
                "bird spawn must be an open cell");
        // bottom-right quadrant of a 17x13 grid
        assertTrue(BIRD_COL > COLS / 2, "Level 3 bird belongs on the right");
        assertTrue(BIRD_ROW > ROWS / 2, "Level 3 bird belongs at the bottom");
        // Level 1 bird is at (8, 1) and Level 2's at (7, 1): the Level 3
        // bird must differ from both.
        assertFalse(BIRD_COL == 8 && BIRD_ROW == 1);
        assertFalse(BIRD_COL == 7 && BIRD_ROW == 1);
        // far from the worm's entrance so the opening is fair
        int manhattan = Math.abs(BIRD_COL - SPAWN_COL)
                + Math.abs(BIRD_ROW - SPAWN_ROW);
        assertTrue(manhattan >= 10,
                "bird spawn too close to the entrance: " + manhattan);
    }
}
