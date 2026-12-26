import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * PlayerTest class
 * JUnit tests for the worm's movement, facing, animation frames, and smooth
 * (non-teleporting) sliding between cells. These exercise the GUI-free Player
 * logic directly, without opening a window.
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class PlayerTest {

    // Small helper: build a plain all-open 10x8 grid for testing
    private Grid openGrid() {
        return new Grid(10, 8, 64, 800, 600);
    }

    /**
     * The worm starts on the spawn cell, facing right, showing base frame 5.
     */
    @Test
    public void startsAtSpawnFacingRight() {
        Grid grid = openGrid();
        Player p = new Player(grid.getSpawnCol(), grid.getSpawnRow());

        assertEquals(grid.getSpawnCol(), p.getCol());
        assertEquals(grid.getSpawnRow(), p.getRow());
        assertEquals(Direction.RIGHT, p.getFacing());
        assertEquals(5, p.getFrameNumber());
    }

    /**
     * Holding RIGHT for one full cooldown moves the worm exactly one cell.
     */
    @Test
    public void holdingRightMovesOneCellAfterCooldown() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.RIGHT);

        p.update(Player.MOVE_COOLDOWN_MS, grid);

        assertEquals(1, p.getCol());
        assertEquals(4, p.getRow());
    }

    /**
     * Holding a key repeatedly advances cell by cell (a second cooldown
     * completes a second step).
     */
    @Test
    public void holdingKeyContinuesStepping() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.RIGHT);

        // Feed many ticks like the game timer would
        for (int i = 0; i < 100; i++) {
            p.update(64, grid);
        }

        // 100 * 64 = 6400 ms, at MOVE_COOLDOWN_MS/step that is far more than
        // 9 steps, but the worm stops at the right edge (column 9): it must
        // not leave the grid.
        assertEquals(9, p.getCol());
    }

    /**
     * The worm cannot move off the left edge of the grid.
     */
    @Test
    public void cannotLeaveBounds() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.LEFT);

        for (int i = 0; i < 10; i++) {
            p.update(64, grid);
        }

        assertEquals(0, p.getCol());
    }

    /**
     * Pressing LEFT flips the facing to the left frame set (frames 1-4).
     */
    @Test
    public void leftFacingUsesFramesOneToFour() {
        Grid grid = openGrid();
        Player p = new Player(5, 4);
        p.pressDirection(Direction.LEFT);
        assertEquals(Direction.LEFT, p.getFacing());

        // Update past the start of a step so the worm is mid-slide and
        // cycling its animation
        p.update(130, grid);
        int frame = p.getFrameNumber();
        assertTrue(frame >= 1 && frame <= 4,
                "left-facing frame should be 1-4 but was " + frame);
    }

    /**
     * While sliding, the animation cycles through all four frames of the
     * facing, so the crawl is visibly animated over one step.
     */
    @Test
    public void animationCyclesFourFramesWhileMoving() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.RIGHT);

        // Collect distinct frames over a long hold
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < 60; i++) {
            p.update(Player.ANIM_FRAME_MS, grid);
            seen.add(p.getFrameNumber());
        }

        assertEquals(4, seen.size(), "expected 4 right-facing frames: " + seen);
        assertTrue(seen.contains(5) && seen.contains(6)
                && seen.contains(7) && seen.contains(8));
    }

    /**
     * Movement is smooth: in the middle of a step the drawn position lies
     * strictly between the two cell centers (no teleportation).
     */
    @Test
    public void slidesBetweenCellsInsteadOfTeleporting() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.RIGHT);

        // Half a cooldown: halfway through the slide
        p.update(Player.MOVE_COOLDOWN_MS / 2, grid);

        double from = grid.cellCenterX(0);
        double to = grid.cellCenterX(1);
        double mid = p.getPixelX(grid);
        assertTrue(mid > from && mid < to,
                "mid-slide x should be between cells");
        assertNotEquals(to, mid, 0.001);
    }

    /**
     * A blocked direction leaves the worm in place but still facing that way.
     */
    @Test
    public void blockedMoveStillUpdatesFacing() {
        Grid grid = openGrid();
        Player p = new Player(9, 4);
        // Press LEFT away from the right edge so a step starts, then walk
        // into the wall on the right by pressing RIGHT while at the edge.
        p.pressDirection(Direction.RIGHT);
        int colBefore = p.getCol();
        for (int i = 0; i < 10; i++) {
            p.update(64, grid);
        }
        assertEquals(colBefore, p.getCol(), "should not pass the right edge");
        assertEquals(Direction.RIGHT, p.getFacing());
    }

    /**
     * Releasing the held key stops further movement.
     */
    @Test
    public void releasingKeyStopsMovement() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.RIGHT);
        p.update(Player.MOVE_COOLDOWN_MS, grid);
        p.releaseDirection(Direction.RIGHT);

        int colAfterRelease = p.getCol();
        for (int i = 0; i < 10; i++) {
            p.update(64, grid);
        }
        assertEquals(colAfterRelease, p.getCol());
    }

    /**
     * Up/Down movement reuses the most recent horizontal facing (SPECS 5.1).
     */
    @Test
    public void verticalMoveKeepsLastHorizontalFacing() {
        Grid grid = openGrid();
        Player p = new Player(5, 4);
        p.pressDirection(Direction.LEFT);
        p.update(Player.MOVE_COOLDOWN_MS, grid);
        // Now switch to UP; facing must remain LEFT
        p.pressDirection(Direction.UP);
        p.update(Player.MOVE_COOLDOWN_MS, grid);

        assertEquals(Direction.LEFT, p.getFacing());
        assertEquals(3, p.getRow());
    }

    // ------------------------------------------------------------------
    // Step 3 tests: grass walls, rock border, door, and the exit hole
    // ------------------------------------------------------------------

    // Small helper: build a walled level (rock border + interior walls +
    // door in front of the exit hole) using the level-1 blueprint.
    private Grid walledGrid() {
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
     * The worm cannot walk into a grass wall: its position stays put even
     * after many cooldowns of holding the key toward the wall.
     */
    @Test
    public void playerBlockedByWall() {
        Grid grid = walledGrid();
        // (1,4) is open dirt; (2,4) is a '#' wall in the blueprint.
        Player p = new Player(1, 4);
        p.pressDirection(Direction.RIGHT);

        for (int i = 0; i < 20; i++) {
            p.update(64, grid);
        }

        assertEquals(1, p.getCol());
        assertEquals(4, p.getRow());
    }

    /**
     * The rock border blocks movement everywhere except the two holes:
     * the worm here stands next to a normal border cell and is stopped,
     * while the same border on the spawn/exit rows is open.
     */
    @Test
    public void rockBorderBlocksExceptAtHoles() {
        Grid grid = walledGrid();

        // Corner and edge cells of the border are walls...
        assertEquals(Grid.WALL, grid.getCell(0, 0));
        assertEquals(Grid.WALL, grid.getCell(5, 0));
        assertEquals(Grid.WALL, grid.getCell(5, 7));
        // ...but the left-middle entrance hole is open dirt, and the
        // right-middle border cell is the exit hole behind the door.
        assertTrue(grid.isWalkable(grid.getSpawnCol(), grid.getSpawnRow()));
        assertEquals(Grid.EXIT, grid.getCell(9, grid.getExitRow()));
    }

    /**
     * The spawn cell and the exit hole are connected: the worm can crawl
     * from the left entrance all the way to the cell in front of the door
     * by following the corridor (a path exists through the maze).
     */
    @Test
    public void entranceAndDoorAreConnected() {
        Grid grid = walledGrid();
        // The door sits at (8,4); the cell just before it on the reachable
        // loop is (8,3). Verify with a flood fill over walkable cells that
        // treats the door as open (SPECS.md Section 6.1 reachability rule).
        grid.setDoorOpen(true);
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.Deque<int[]> stack = new java.util.ArrayDeque<>();
        stack.push(new int[] {0, 4});
        Direction[] dirs = Direction.values();
        while (!stack.isEmpty()) {
            int[] cur = stack.pop();
            String key = cur[0] + "," + cur[1];
            if (!seen.add(key)) {
                continue;
            }
            for (Direction d : dirs) {
                if (grid.isWalkable(cur[0] + d.getDCol(),
                        cur[1] + d.getDRow())) {
                    stack.push(new int[] {cur[0] + d.getDCol(),
                            cur[1] + d.getDRow()});
                }
            }
        }
        // From the entrance, the flood fill must reach both the door and
        // the exit hole, so there is always a way to enter and exit.
        assertTrue(seen.contains("8,4"), "door cell should be reachable");
        assertTrue(seen.contains("9,4"), "exit hole should be reachable");
    }

    /**
     * While the door is locked it acts like a wall: the worm standing in
     * front of it cannot push through to the exit hole.
     */
    @Test
    public void lockedDoorBlocksTheWorm() {
        Grid grid = walledGrid();  // door starts locked
        // (7,4) is open dirt; (8,4) is the locked door.
        Player p = new Player(7, 4);
        p.pressDirection(Direction.RIGHT);

        for (int i = 0; i < 20; i++) {
            p.update(64, grid);
        }

        assertEquals(7, p.getCol());
        assertEquals(4, p.getRow());
    }

    /**
     * Once the door is opened, the worm can step through the door cell
     * and onto the exit hole in the rock border.
     */
    @Test
    public void openDoorLetsTheWormExit() {
        Grid grid = walledGrid();
        grid.setDoorOpen(true);
        Player p = new Player(7, 4);
        p.pressDirection(Direction.RIGHT);

        // Two full steps: 7,4 -> 8,4 (door) -> 9,4 (exit hole).
        for (int i = 0; i < 15; i++) {
            p.update(64, grid);
        }

        assertEquals(9, p.getCol());
        assertEquals(4, p.getRow());
    }

    /**
     * Stepping into a wall leaves the worm facing that direction, matching
     * SPECS.md Section 2.2: blocked moves only update facing.
     */
    @Test
    public void steppingIntoWallKeepsFacing() {
        Grid grid = walledGrid();
        // (1,4) faces the wall at (2,4); UP leads to (1,3) which is open,
        // so hold RIGHT into the wall.
        Player p = new Player(1, 4);
        p.pressDirection(Direction.RIGHT);
        p.update(Player.MOVE_COOLDOWN_MS, grid);

        assertEquals(1, p.getCol());
        assertEquals(Direction.RIGHT, p.getFacing());
    }

    // ------------------------------------------------------------------
    // Step 4 tests: lives, getting caught by the White Bird, respawn,
    // and the invulnerability window (SPECS.md Sections 2.5 and 2.6)
    // ------------------------------------------------------------------

    /**
     * The worm starts a game with three lives and is not invulnerable.
     */
    @Test
    public void startsWithThreeLives() {
        Player p = new Player(0, 4);

        assertEquals(3, p.getLives());
        assertTrue(!p.isInvulnerable());
    }

    /**
     * Being caught takes one life, teleports the worm back to its spawn
     * cell, and starts the invulnerability window (SPECS.md Section 2.5).
     */
    @Test
    public void gettingCaughtCostsLifeAndRespawns() {
        Grid grid = walledGrid();
        // Spawn the worm where the game does (left entrance) and crawl it
        // down the corridor so the respawn back to spawn is observable.
        Player p = new Player(grid.getSpawnCol(), grid.getSpawnRow());
        p.pressDirection(Direction.RIGHT);
        for (int i = 0; i < 12; i++) {
            p.update(64, grid);  // 12 * 64 = 768 ms: a couple of cells in
        }
        assertTrue(p.getCol() > 0, "worm should have left its spawn");

        p.loseLife();

        assertEquals(2, p.getLives());
        assertEquals(grid.getSpawnCol(), p.getCol());
        assertEquals(grid.getSpawnRow(), p.getRow());
        assertTrue(p.isInvulnerable());
    }

    /**
     * A second catch during the invulnerability window does nothing: lives
     * stay put until the 1500 ms protection has fully elapsed.
     */
    @Test
    public void invulnerabilityBlocksExtraDamage() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.loseLife();

        // A catch while blinking is ignored...
        p.loseLife();
        assertEquals(2, p.getLives());

        // ...but after the window ends, damage applies again
        for (int i = 0; i < 30; i++) {
            p.update(64, grid);  // 30 * 64 = 1920 ms > 1500 ms
        }
        assertTrue(!p.isInvulnerable());
        p.loseLife();
        assertEquals(1, p.getLives());
    }

    /**
     * Losing the last life leaves zero lives, which the panel uses to show
     * the lose screen (SPECS.md Section 8.3).
     */
    @Test
    public void livesReachZeroAfterThreeCatches() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);

        p.loseLife();
        // Space the catches out past the invulnerability window each time
        for (int i = 0; i < 30; i++) {
            p.update(64, grid);
        }
        p.loseLife();
        for (int i = 0; i < 30; i++) {
            p.update(64, grid);
        }
        p.loseLife();

        assertEquals(0, p.getLives());
    }

    /**
     * A RED health apple restores one life, but never above the maximum of
     * three (SPECS.md Section 7.2): healing at full health changes nothing
     * and healing after two catches climbs back one life at a time.
     */
    @Test
    public void gainLifeHealsUpToOneButNeverPastThree() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);

        // Already at full health: gaining a life is a no-op
        p.gainLife();
        assertEquals(Player.MAX_LIVES, p.getLives());

        // Two catches, then heal back up one life per apple
        p.loseLife();
        assertEquals(2, p.getLives());
        p.gainLife();
        assertEquals(3, p.getLives());

        // Draining the last lives takes three separate catches, and a catch
        // while invulnerable is ignored, so wait out the window in between
        for (int i = 0; i < 30; i++) {
            p.update(64, grid);  // 30 * 64ms clears the 1500ms window
        }
        p.loseLife();
        assertEquals(2, p.getLives());
        for (int i = 0; i < 30; i++) {
            p.update(64, grid);
        }
        p.loseLife();
        assertEquals(1, p.getLives());
        for (int i = 0; i < 30; i++) {
            p.update(64, grid);
        }
        p.loseLife();
        assertEquals(0, p.getLives());
        p.gainLife();
        assertEquals(1, p.getLives(), "healing from zero gives exactly one");
    }

    /**
     * A plain respawn (without losing a life) teleports the worm home and
     * snaps its slide, but must not touch lives, invulnerability, or the
     * held key: it is a relocation, not a punishment.
     */
    @Test
    public void respawnMovesHomeWithoutTouchingLives() {
        Grid grid = openGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.RIGHT);
        for (int i = 0; i < 20; i++) {
            p.update(64, grid);  // crawl several cells into the maze
        }
        assertTrue(p.getCol() > 0);

        p.respawn();

        assertEquals(0, p.getCol());
        assertEquals(4, p.getRow());
        assertFalse(p.isSliding(), "respawn must snap an in-progress slide");
        assertEquals(grid.cellCenterX(0), p.getPixelX(grid), 0.0001);
        assertEquals(Player.MAX_LIVES, p.getLives(),
                "respawning is not being caught: lives stay full");
        assertFalse(p.isInvulnerable(),
                "respawn alone must not grant protection");
        assertEquals(Direction.RIGHT, p.getHeld(),
                "the held key survives the teleport");
    }

    /**
     * The full restart reset (SPECS.md Section 3.2) restores lives, spawn
     * position, and facing after the worm has been battered around.
     */
    @Test
    public void resetRestoresFullStartingState() {
        Grid grid = walledGrid();
        Player p = new Player(0, 4);
        p.pressDirection(Direction.LEFT);  // face left
        p.loseLife();                      // now 2 lives, blinking

        p.reset();

        assertEquals(3, p.getLives());
        assertEquals(grid.getSpawnCol(), p.getCol());
        assertEquals(grid.getSpawnRow(), p.getRow());
        assertEquals(Direction.RIGHT, p.getFacing());
        assertTrue(!p.isInvulnerable());
    }
}
