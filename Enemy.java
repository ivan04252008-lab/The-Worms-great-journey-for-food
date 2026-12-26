/**
 * Enemy class
 * Abstract base for the maze enemies (the White Bird and, later, the Crow).
 *
 * <p>An enemy lives on the same grid as the worm: it occupies exactly one
 * cell, moves one cell at a time on its own move cooldown, and <em>slides</em>
 * between cells the same way {@link Player} does, so nothing teleports.
 * Each enemy decides where to go by implementing {@link #chooseDirection},
 * which returns the next step (or null to stay put for this tick).</p>
 *
 * <p>Animation mirrors the worm's rules (SPECS.md Section 5): frames 1-4 are
 * the left-facing set and frames 5-8 the right-facing set. Vertical steps
 * keep the most recent horizontal facing, and a resting enemy shows the base
 * frame of its facing.</p>
 *
 * <p>No Swing or AWT types are used here so enemy behavior is testable
 * without a window. All timing comes from the deltaMs passed to
 * {@link #update}, never from a system clock.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public abstract class Enemy {
    // Number of frames in one facing's animation set (left = 1-4, right = 5-8)
    private static final int FRAMES_PER_FACING = 4;

    // Cell the enemy was built on; used for respawn relocation
    private final int spawnCol;
    private final int spawnRow;
    // Milliseconds per grid step for this enemy
    private final long moveCooldownMs;

    // Logical cell the enemy occupies (or is sliding into)
    private int col;
    private int row;
    // Cell the enemy slid out of; used to interpolate the drawn position
    private int prevCol;
    private int prevRow;
    // Most recent horizontal facing (drives which frame set is drawn)
    private Direction facing;
    // Milliseconds elapsed on the current step (acts as the cooldown timer)
    private long stepElapsedMs;
    // Milliseconds elapsed on the current animation frame
    private long animElapsedMs;
    // Index 0..3 inside the current facing's four-frame animation set
    private int animIndex;
    // True while a YELLOW slowdown apple's effect is running: every enemy
    // then needs 1.5x its normal cooldown per step (SPECS.md Section 4.4).
    // GamePanel keeps this in sync from the PowerUpManager each tick.
    private boolean slowed;

    /**
     * Enemy constructor
     * Places the enemy at its spawn cell, resting and facing left.
     *
     * @param spawnCol starting column
     * @param spawnRow starting row
     * @param moveCooldownMs milliseconds per grid step
     */
    public Enemy(int spawnCol, int spawnRow, long moveCooldownMs) {
        this.spawnCol = spawnCol;
        this.spawnRow = spawnRow;
        this.col = spawnCol;
        this.row = spawnRow;
        this.prevCol = spawnCol;
        this.prevRow = spawnRow;
        this.moveCooldownMs = moveCooldownMs;
        this.facing = Direction.LEFT;
        // Start "ready to step" so the first choice happens one tick in
        this.stepElapsedMs = moveCooldownMs;
        this.animElapsedMs = 0;
        this.animIndex = 0;
    }

    /**
     * Advances this enemy's cooldown, movement, and animation by deltaMs
     * milliseconds. GamePanel's timer calls this once per tick; tests call
     * it directly. When the previous step has finished, the subclass is
     * asked for a direction via {@link #chooseDirection} and, if one is
     * given and walkable, the enemy begins sliding into that cell.
     *
     * @param deltaMs milliseconds since the previous update
     * @param grid    the world, used to check that the target cell is walkable
     */
    public void update(long deltaMs, Grid grid) {
        stepElapsedMs += deltaMs;
        long cooldown = effectiveCooldownMs();

        // Try to start a new step when the previous one has fully finished.
        if (stepElapsedMs >= cooldown) {
            Direction dir = chooseDirection(grid);
            if (dir != null
                    && grid.isWalkable(col + dir.getDCol(), row + dir.getDRow())) {
                prevCol = col;
                prevRow = row;
                col += dir.getDCol();
                row += dir.getDRow();
                if (dir.isHorizontal()) {
                    facing = dir;
                }
                // Carry leftover time so the slide stays continuous
                stepElapsedMs -= cooldown;
            } else {
                // No legal step this tick: rest and stay ready to retry.
                stepElapsedMs = cooldown;
            }
        }

        updateAnimation(deltaMs);
    }

    /**
     * Picks the direction for the next step, or null to stay put.
     * Each enemy type (random walk, chase) implements its own strategy.
     *
     * @param grid the world the enemy moves through
     * @return the chosen direction, or null to wait one tick
     */
    protected abstract Direction chooseDirection(Grid grid);

    /**
     * Cycles the animation frames while sliding between cells and resets to
     * the base frame while standing still.
     *
     * @param deltaMs milliseconds since the previous update
     */
    private void updateAnimation(long deltaMs) {
        if (isSliding()) {
            animElapsedMs += deltaMs;
            long frameMs = effectiveCooldownMs() / FRAMES_PER_FACING;
            // Advance possibly several frames if a tick was very long
            while (animElapsedMs >= frameMs) {
                animElapsedMs -= frameMs;
                animIndex = (animIndex + 1) % FRAMES_PER_FACING;
            }
        } else {
            animElapsedMs = 0;
            animIndex = 0;
        }
    }

    /**
     * Returns true while the enemy is mid-slide between two cells
     *
     * @return true if a step animation is still in progress
     */
    public boolean isSliding() {
        return stepElapsedMs < effectiveCooldownMs();
    }

    /**
     * Returns the fraction (0.0 to 1.0) of the current step completed.
     * 1.0 means the enemy is resting in its cell.
     *
     * @return slide progress clamped to [0, 1]
     */
    public double getStepProgress() {
        double p = (double) stepElapsedMs / effectiveCooldownMs();
        return Math.min(1.0, p);
    }

    /**
     * Returns the milliseconds per step right now: the base cooldown, or
     * one and a half times as long while the YELLOW slowdown runs
     * (SPECS.md Section 4.4).
     *
     * @return the effective move cooldown
     */
    private long effectiveCooldownMs() {
        return slowed ? moveCooldownMs * 3 / 2 : moveCooldownMs;
    }

    /**
     * Turns the YELLOW enemy-slowdown effect on or off for this enemy.
     *
     * @param active true to step at 1.5x the normal cooldown
     */
    public void setSlowed(boolean active) {
        slowed = active;
    }

    /**
     * Returns true while this enemy is under the YELLOW slowdown effect.
     *
     * @return the slowdown flag
     */
    public boolean isSlowed() {
        return slowed;
    }

    /**
     * Returns which of the 8 art frames to draw right now.
     * Frames 1-4 are the left-facing set, frames 5-8 the right-facing set.
     *
     * @return frame number from 1 to 8
     */
    public int getFrameNumber() {
        int base = (facing == Direction.LEFT) ? 1 : 5;
        return base + animIndex;
    }

    /**
     * Returns the enemy's drawn x position in pixels, interpolating between
     * the cell it left and the cell it is entering.
     *
     * @param grid the world, used for pixel coordinates
     * @return screen x of the sprite center
     */
    public double getPixelX(Grid grid) {
        double from = grid.cellCenterX(prevCol);
        double to = grid.cellCenterX(col);
        return from + (to - from) * getStepProgress();
    }

    /**
     * Returns the enemy's drawn y position in pixels, interpolating between
     * the cell it left and the cell it is entering.
     *
     * @param grid the world, used for pixel coordinates
     * @return screen y of the sprite center
     */
    public double getPixelY(Grid grid) {
        double from = grid.cellCenterY(prevRow);
        double to = grid.cellCenterY(row);
        return from + (to - from) * getStepProgress();
    }

    /**
     * Returns the Manhattan distance (|dc| + |dr|) from this enemy's cell
     * to the given cell. Used for the respawn anti-trap check.
     *
     * @param otherCol column of the other cell
     * @param otherRow row of the other cell
     * @return distance in cells
     */
    public int manhattanDistanceTo(int otherCol, int otherRow) {
        return Math.abs(col - otherCol) + Math.abs(row - otherRow);
    }

    /**
     * Moves the enemy back to its spawn cell and resets its movement and
     * animation, e.g. when the player respawns too close to it
     * (SPECS.md Section 2.5 anti-trap rule).
     */
    public void resetToSpawn() {
        col = spawnCol;
        row = spawnRow;
        prevCol = spawnCol;
        prevRow = spawnRow;
        stepElapsedMs = effectiveCooldownMs();
        animElapsedMs = 0;
        animIndex = 0;
    }

    /**
     * Returns the current column of the enemy
     *
     * @return column index
     */
    public int getCol() {
        return col;
    }

    /**
     * Returns the current row of the enemy
     *
     * @return row index
     */
    public int getRow() {
        return row;
    }

    /**
     * Returns the spawn column this enemy was built on
     *
     * @return spawn column index
     */
    public int getSpawnCol() {
        return spawnCol;
    }

    /**
     * Returns the spawn row this enemy was built on
     *
     * @return spawn row index
     */
    public int getSpawnRow() {
        return spawnRow;
    }

    /**
     * Returns the current facing (always LEFT or RIGHT)
     *
     * @return the horizontal facing used for animation
     */
    public Direction getFacing() {
        return facing;
    }

    /**
     * Returns this enemy's move cooldown in milliseconds
     *
     * @return cooldown per step
     */
    public long getMoveCooldownMs() {
        return moveCooldownMs;
    }
}
