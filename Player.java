/**
 * Player class
 * The worm's game logic: grid position, facing, the currently held movement
 * direction, the move cooldown, the animation frame, and — since step 4 —
 * its lives and the short invulnerability window after being caught.
 *
 * <p>Movement is grid-based (one cell per step) but each step <em>slides</em>
 * over the full cooldown period instead of teleporting: the logical cell
 * changes at the start of the step, while the pixel position reported by
 * {@link #getPixelX} interpolates from the old cell to the new one. Holding a
 * key therefore produces a continuous crawl along the corridor.</p>
 *
 * <p>Animation follows SPECS.md Section 5.1: frames 1-4 face left and frames
 * 5-8 face right. Up/Down steps reuse the most recent horizontal facing, and
 * a standing worm shows its base frame (1 or 5).</p>
 *
 * <p>When an enemy catches the worm (same cell, not invulnerable),
 * {@link #loseLife} takes one life and teleports the worm back to its spawn
 * cell, starting a 1500 ms invulnerability window during which further
 * catches are ignored (SPECS.md Sections 2.5 and 2.6).</p>
 *
 * <p>No Swing or AWT types are used here so the logic stays testable without
 * a window.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class Player {
    // Number of frames in one facing's animation set (left = 1-4, right = 5-8)
    private static final int FRAMES_PER_FACING = 4;
    // Starting and maximum number of lives (SPECS.md Section 2.6)
    public static final int MAX_LIVES = 3;
    // How long the worm cannot lose another life after being caught
    // (SPECS.md Section 2.5)
    public static final int INVULNERABLE_MS = 1500;
    // Milliseconds per grid step. Tuned between the 220 ms in SPECS.md
    // Section 2.1 (too fast, looked like teleporting) and 500 ms (too slow
    // and rigid): 350 ms keeps each crawl clearly visible but responsive.
    // The same value is used as the slide time, so movement stays smooth.
    public static final int MOVE_COOLDOWN_MS = 350;
    // Milliseconds per grid step while the GREEN speed effect is active
    // (SPECS.md Section 7.4): the same ratio as the spec's 220 -> 140 ms
    // boost, applied to this game's tuned 350 ms base.
    public static final int FAST_COOLDOWN_MS = 220;
    // How long a single animation frame is shown while moving: exactly one
    // quarter of a step, so the worm cycles through all four frames of its
    // facing once per cell it crawls across.
    public static final int ANIM_FRAME_MS = MOVE_COOLDOWN_MS / FRAMES_PER_FACING;

    // Logical cell the worm occupies (or is sliding into)
    private int col;
    private int row;
    // Spawn cell the worm returns to when caught; used for respawn and reset
    private final int spawnCol;
    private final int spawnRow;
    // Lives remaining; reaching 0 triggers the lose screen
    private int lives;
    // Milliseconds of invulnerability remaining after being caught
    private long invulnerableMs;
    // Cell the worm slid out of; used to interpolate the drawn position
    private int prevCol;
    private int prevRow;
    // Most recent horizontal facing (drives which frame set is drawn)
    private Direction facing;
    // Direction key currently held down, or null when no movement key is held
    private Direction held;
    // Milliseconds elapsed on the current step (also acts as the cooldown:
    // a new step may begin once it reaches MOVE_COOLDOWN_MS)
    private long stepElapsedMs;
    // Milliseconds elapsed on the current animation frame
    private long animElapsedMs;
    // Index 0..3 inside the current facing's four-frame animation set
    private int animIndex;
    // True once the worm has taken its very first step of the level. The
    // enemies stay frozen until then (DECISIONS.md step 6), so the maze is
    // calm while the player orients themself after the title screen.
    private boolean hasMoved;
    // True while a GREEN speed apple's effect is running (kept in sync by
    // GamePanel from the PowerUpManager each tick)
    private boolean speedActive;

    /**
     * Player constructor
     * Places the worm at the given spawn cell, facing right into the maze.
     *
     * @param spawnCol starting column
     * @param spawnRow starting row
     */
    public Player(int spawnCol, int spawnRow) {
        this.spawnCol = spawnCol;
        this.spawnRow = spawnRow;
        this.col = spawnCol;
        this.row = spawnRow;
        this.prevCol = spawnCol;
        this.prevRow = spawnRow;
        this.facing = Direction.RIGHT;
        this.held = null;
        this.stepElapsedMs = MOVE_COOLDOWN_MS;
        this.animElapsedMs = 0;
        this.animIndex = 0;
        this.hasMoved = false;
        this.lives = MAX_LIVES;
        this.invulnerableMs = 0;
    }

    /**
     * Call when a movement key is pressed.
     * Remembers the held direction (last press wins) and updates the facing
     * immediately for horizontal presses, per SPECS.md Section 2.2: even a
     * blocked move leaves the worm facing that direction.
     *
     * @param dir pressed direction
     */
    public void pressDirection(Direction dir) {
        held = dir;
        if (dir.isHorizontal()) {
            facing = dir;
        }
    }

    /**
     * Call when a movement key is released.
     * Only clears the held direction if it is the one still being tracked,
     * so releasing RIGHT while LEFT is held does not stop the worm.
     *
     * @param dir released direction
     */
    public void releaseDirection(Direction dir) {
        if (held == dir) {
            held = null;
        }
    }

    /**
     * Advances movement, cooldown, and animation by deltaMs milliseconds.
     * GamePanel's timer calls this once per tick; tests call it directly.
     * Timing comes only from the passed delta, never from a system clock.
     *
     * @param deltaMs milliseconds since the previous update
     * @param grid    the world, used to check that the target cell is walkable
     */
    public void update(long deltaMs, Grid grid) {
        // Countdown the post-catch protection while time passes
        if (invulnerableMs > 0) {
            invulnerableMs -= deltaMs;
            if (invulnerableMs < 0) {
                invulnerableMs = 0;
            }
        }

        stepElapsedMs += deltaMs;

        // The active cooldown shrinks while the GREEN effect runs
        long cooldown = effectiveCooldownMs();
        // Try to start a new step when the previous one has fully finished.
        if (stepElapsedMs >= cooldown) {
            if (held != null && canStepInto(grid, col + held.getDCol(),
                                           row + held.getDRow())) {
                prevCol = col;
                prevRow = row;
                col += held.getDCol();
                row += held.getDRow();
                hasMoved = true;
                // Carry the leftover time into the new step so the slide is
                // continuous instead of restarting from zero each tick
                stepElapsedMs -= cooldown;
            } else {
                // Blocked or no key held: stay ready at the current cell.
                stepElapsedMs = cooldown;
            }
        }

        updateAnimation(deltaMs);
    }

    /**
     * Checks that a target cell is inside the grid and walkable.
     * Walls block every step, and the door/exit only open the way when
     * the door is unlocked (Grid.isWalkable encodes both rules).
     *
     * @param grid the world to test against
     * @param targetCol target column
     * @param targetRow target row
     * @return true if the worm may move into that cell
     */
    private boolean canStepInto(Grid grid, int targetCol, int targetRow) {
        return grid.isWalkable(targetCol, targetRow);
    }

    /**
     * Cycles the animation frames while sliding between cells and resets to
     * the base frame while standing still (SPECS.md Section 5.1).
     *
     * @param deltaMs milliseconds since the previous update
     */
    private void updateAnimation(long deltaMs) {
        if (isSliding()) {
            animElapsedMs += deltaMs;
            // Advance possibly several frames if a tick was very long
            while (animElapsedMs >= ANIM_FRAME_MS) {
                animElapsedMs -= ANIM_FRAME_MS;
                animIndex = (animIndex + 1) % FRAMES_PER_FACING;
            }
        } else {
            animElapsedMs = 0;
            animIndex = 0;
        }
    }

    /**
     * Returns true while the worm is mid-slide between two cells
     *
     * @return true if a step animation is still in progress
     */
    public boolean isSliding() {
        return stepElapsedMs < effectiveCooldownMs();
    }

    /**
     * Returns the fraction (0.0 to 1.0) of the current step completed.
     * 1.0 means the worm is resting in its cell.
     *
     * @return slide progress clamped to [0, 1]
     */
    public double getStepProgress() {
        double p = (double) stepElapsedMs / effectiveCooldownMs();
        return Math.min(1.0, p);
    }

    /**
     * Returns the milliseconds per step right now: the fast value while
     * the GREEN speed effect runs, the normal value otherwise.
     *
     * @return the effective move cooldown
     */
    private long effectiveCooldownMs() {
        return speedActive ? FAST_COOLDOWN_MS : MOVE_COOLDOWN_MS;
    }

    /**
     * Turns the GREEN speed effect on or off. GamePanel syncs this from
     * the {@link PowerUpManager} every tick, so it ends by itself when
     * the 5 seconds run out.
     *
     * @param active true to crawl at the fast cooldown
     */
    public void setSpeedActive(boolean active) {
        speedActive = active;
    }

    /**
     * Returns true while the GREEN speed effect is boosting the worm.
     *
     * @return the speed-effect flag
     */
    public boolean isSpeedActive() {
        return speedActive;
    }

    /**
     * Restores one life after eating a RED health apple, clamped to
     * {@link #MAX_LIVES} (SPECS.md Section 7.2).
     */
    public void gainLife() {
        lives = Math.min(MAX_LIVES, lives + 1);
    }

    /**
     * Returns which of the 8 worm art frames to draw right now.
     * Frames 1-4 are the left-facing set, frames 5-8 the right-facing set.
     *
     * @return frame number from 1 to 8
     */
    public int getFrameNumber() {
        int base = (facing == Direction.LEFT) ? 1 : 5;
        return base + animIndex;
    }

    /**
     * Returns the worm's drawn x position in pixels, interpolating between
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
     * Returns the worm's drawn y position in pixels, interpolating between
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
     * Returns the current column of the worm
     *
     * @return column index
     */
    public int getCol() {
        return col;
    }

    /**
     * Returns the current row of the worm
     *
     * @return row index
     */
    public int getRow() {
        return row;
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
     * Returns the direction key currently held, or null if none
     *
     * @return held direction or null
     */
    public Direction getHeld() {
        return held;
    }

    /**
     * Called when an enemy catches the worm: loses one life, teleports back
     * to the spawn cell, and starts the invulnerability window
     * (SPECS.md Section 2.5). A catch during invulnerability does nothing.
     * The held key is kept so the worm keeps moving after respawning.
     */
    public void loseLife() {
        if (isInvulnerable()) {
            return;
        }
        lives--;
        invulnerableMs = INVULNERABLE_MS;
        respawn();
    }

    /**
     * Instantly moves the worm back to its spawn cell and stops any
     * in-progress slide. The logical cell changes at once (the drawn
     * position follows because prev is snapped to the new cell).
     */
    public void respawn() {
        col = spawnCol;
        row = spawnRow;
        prevCol = spawnCol;
        prevRow = spawnRow;
        stepElapsedMs = MOVE_COOLDOWN_MS;
        animElapsedMs = 0;
        animIndex = 0;
    }

    /**
     * Restores every piece of player state for a brand-new game: full lives,
     * spawn position, right facing, no held key, no invulnerability
     * (SPECS.md Section 3.2).
     */
    public void reset() {
        lives = MAX_LIVES;
        invulnerableMs = 0;
        facing = Direction.RIGHT;
        held = null;
        hasMoved = false;
        respawn();
    }

    /**
     * Returns true once the worm has taken at least one step this level.
     * The game panel keeps enemies frozen until this flips, so nothing
     * roams the maze before the player starts moving (DECISIONS.md step 6).
     *
     * @return true if the worm has moved at least once
     */
    public boolean hasMoved() {
        return hasMoved;
    }

    /**
     * Returns how many lives the worm has left
     *
     * @return current lives (0 to MAX_LIVES)
     */
    public int getLives() {
        return lives;
    }

    /**
     * Sets the worm's lives directly, clamped to the valid range 0 to
     * {@link #MAX_LIVES}. The victory screen's Restart uses this to give
     * back the lives the player had when they entered the level.
     *
     * @param newLives the lives to restore
     */
    public void setLives(int newLives) {
        lives = Math.max(0, Math.min(MAX_LIVES, newLives));
    }

    /**
     * Returns true while the worm is protected after being caught
     *
     * @return true inside the 1500 ms invulnerability window
     */
    public boolean isInvulnerable() {
        return invulnerableMs > 0;
    }
}
