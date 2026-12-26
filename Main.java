import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Main class
 * Creates the SwingUtilities invoke later
 * Builds the list of levels and hands them to the GamePanel, which owns the
 * game loop, the per-level sprites, and level progression (DECISIONS.md
 * step 7).
 *
 * @author Purdue CS
 * @version December 13, 2026
 */

public class Main {

    // Cell size is fixed for every level; the frame is sized so the largest
    // grid (Level 3: 17 columns by 13 rows = 1088 x 832 pixels) plus a small
    // margin fits comfortably. The smaller Level 1 and Level 2 grids are
    // centered inside the same frame by the Grid constructor.
    private static final int CELL_SIZE = 64;
    private static final int FRAME_W = 1120;
    private static final int FRAME_H = 870;

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /**
     * Builds every level's data (DECISIONS.md step 7). Adding a new level is
     * just appending another {@link Level} here; the GamePanel shows a Skip
     * button and advances through the list in order.
     *
     * @return the ordered list of levels to play
     */
    private static List<Level> buildLevels() {
        List<Level> levels = new ArrayList<>();

        // ---- Level 1 (10 x 8): unchanged from earlier steps ----
        // The outer border is solid rock with a hole on the left middle
        // (the worm's entrance) and a glowing exit hole on the right middle;
        // a door sits in front of the exit and unlocks once three of the
        // eight red apples are eaten.
        String[] levelOneLayout = {
            "##########",
            "#........#",
            "#.######.#",
            "#......#.#",
            "..#.....DE",
            "#.######.#",
            "#........#",
            "##########"
        };
        int[][] levelOneApples = {
            {2, 1}, {4, 1}, {7, 1}, {3, 3},
            {5, 3}, {4, 4}, {2, 6}, {5, 6}
        };
        // Glowing power-up fruits (DECISIONS.md step 10): one in the
        // bottom-left corner, one in the bottom-right corner, and one in
        // the middle corridor. The bottom-right cell (8, 6) sits at the
        // far end of the right corridor the White Bird roams down from
        // (8, 1), so grabbing it means creeping toward the bird without
        // ever standing on its spawn cell.
        // Ordinals: 0 = RED (health), 1 = GREEN (speed), 2 = YELLOW (slow).
        int[][] levelOnePowerUps = {
            {1, 6, 0}, {8, 6, 1}, {6, 3, 2}
        };
        levels.add(new Level(1, 10, 8, levelOneLayout,
                8, 1, levelOneApples, 3, new int[0][2], 0,
                levelOnePowerUps));

        // ---- Level 2 (15 x 11): a larger, harder maze ----
        // Same rock-border/grass-corridor theme as Level 1, but a proper
        // braided maze of thin, evenly spread walls (no open room, no big
        // solid block in the middle). The maze is heavily LOOPED: there are
        // many independent routes from the entrance to the door, so the
        // roaming White Bird can never sit on a single cell and permanently
        // block progress — the worm can always loop around it and is never
        // forced to take damage. These guarantees are checked in the Java
        // JUnit suite (Level2LayoutTest), not by hand: every open cell is
        // reachable (no trapping pockets), there is no 3x3 solid wall block,
        // the door has several open neighbours, and the ONLY cells that can
        // pinch off the door are the border entrance throat (0,5)/(1,5),
        // unavoidable for a single-entrance maze. The shortest honest route
        // from entrance to door is 28 steps and the bird starts at (7, 1),
        // far up top. Twelve red apples are scattered through the corridors
        // and five unlock the door (SPECS.md 6.2 / 8.2).
        String[] levelTwoLayout = {
            "###############",
            "#.....#.......#",
            "#.###.#.###.#.#",
            "#...#.#.#...#.#",
            "#.###.###.###.#",
            "....#.....#..DE",
            "###.##.#.##.###",
            "#...#.....#.#.#",
            "#.###.#.#.#.#.#",
            "#.....#.......#",
            "###############"
        };
        int[][] levelTwoApples = {
            {13, 1}, {1, 9}, {3, 1}, {8, 6}, {13, 9}, {8, 1},
            {1, 4}, {5, 8}, {5, 3}, {10, 3}, {3, 6}, {11, 7}
        };
        // Bird at (7, 1): the central top corridor, well clear of the (0, 5)
        // spawn and its first move to (1, 5).
        // One Crow at (7, 5), the exact middle of the grid (DECISIONS.md
        // step 5): it guards the central corridor and hunts the worm only
        // within a modest 5-cell line of sight, so long approaches through
        // side corridors stay safe.
        int[][] levelTwoCrows = {{7, 5}};
        // Power-ups in corners and near the middle (DECISIONS.md step 10):
        // GREEN at (9, 5) sits two cells down the open central row from the
        // Crow's home at (7, 5) — grabbing it provokes a hunt but the worm
        // is never spawned onto the crow. YELLOW at (7, 3) is one corridor
        // below the White Bird's spawn (7, 1), approaching the bird's top
        // route without touching it. RED guards the top-left corner.
        int[][] levelTwoPowerUps = {
            {1, 1, 0}, {9, 5, 1}, {7, 3, 2}
        };
        levels.add(new Level(2, 15, 11, levelTwoLayout,
                7, 1, levelTwoApples, 5, levelTwoCrows, 5,
                levelTwoPowerUps));

        // ---- Level 3 (17 x 13): the largest, hardest maze ----
        // The same thin-walled braided style as Level 2 but two rings
        // bigger: sixteen red apples spread across every region of the
        // maze, seven needed to unlock the door (SPECS.md 6.2 / 8.2).
        // Like Level 2 the maze is heavily LOOPED so the roaming White
        // Bird can never camp the only road to the exit — there are many
        // independent routes from the entrance to the door and removing
        // any single corridor cell (other than the unavoidable entrance
        // throat at (0, 6)/(1, 6)) never seals the door. These guarantees
        // are checked in Level3LayoutTest, and the walls are spread out:
        // no 3x3 solid block appears anywhere. The bird starts at (15, 11),
        // the BOTTOM-right corridor, unlike Level 1's top-right (8, 1) and
        // Level 2's top-middle (7, 1), so every level places it somewhere
        // different.
        String[] levelThreeLayout = {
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
        int[][] levelThreeApples = {
            {1, 1}, {7, 1}, {13, 1}, {3, 3}, {15, 3}, {1, 5}, {9, 5},
            {13, 5}, {5, 7}, {11, 7}, {15, 7}, {3, 9}, {7, 9}, {11, 9},
            {1, 11}, {9, 11}
        };
        // Bird at (15, 11): bottom-right, far from the (0, 6) spawn.
        // Two Crows guard DIFFERENT areas of the maze's middle (DECISIONS.md
        // step 5): (9, 6) sits in the center of the middle row and (5, 9)
        // in the vertical corridor below-left of it, 7 cells apart so their
        // small patrol areas never overlap. Level 3's crows see two cells
        // farther than Level 2's (range 7 vs 5), so the heart and the
        // lower-middle of the maze are both dangerous without the two birds
        // doubling up on one spot.
        int[][] levelThreeCrows = {{9, 6}, {5, 9}};
        // Power-ups in corners and near the middle (DECISIONS.md step 10):
        // GREEN at (9, 7) sits directly under the center Crow's home
        // (9, 6), so eating it provokes an immediate hunt. YELLOW at
        // (15, 9) is in the right-side corridor just above the White
        // Bird's roaming area around (15, 11). RED sits in the top-right
        // corner at (15, 1). None of the three lands on a spawn cell or
        // an ordinary apple, so no collision is ever forced.
        int[][] levelThreePowerUps = {
            {15, 1, 0}, {9, 7, 1}, {15, 9, 2}
        };
        levels.add(new Level(3, 17, 13, levelThreeLayout,
                15, 11, levelThreeApples, 7, levelThreeCrows, 7,
                levelThreePowerUps));

        return levels;
    }

    /*
     * Declares the invokeLater()
     * Sets up the JFrame and GamePanel, passing the full list of levels
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            // Initialize JFrame
            JFrame frame = new JFrame("The Worm's Great Journey for Food");

            // Initialize GamePanel with a dark brown backdrop (the dirt
            // ground itself is drawn by each level's Grid). The panel builds
            // the grids, player, bird, apples, and sprites level by level,
            // so Main only supplies the level data and the frame metrics.
            GamePanel panel = new GamePanel(Color.decode("#3b2a1a"),
                    buildLevels(), FRAME_W, FRAME_H, CELL_SIZE);

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(FRAME_W, FRAME_H);
            frame.setLocationRelativeTo(null);
            frame.add(panel);
            panel.requestFocusInWindow();
            frame.setVisible(true);
        });
    }
}

