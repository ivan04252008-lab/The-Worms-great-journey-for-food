import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * WhiteBird class
 * The first enemy of the maze: a garden bird that simply roams around at
 * random (SPECS.md Section 4.2).
 *
 * <p>On each of its cooldown ticks the bird looks at the four neighbors of
 * its current cell, keeps the ones that are walkable (not a wall, not out
 * of bounds), and picks one of them at random. If no neighbor is walkable
 * the bird stays put for that tick, resting on its base animation frame.
 * Because it never targets the worm, it is avoidable just by paying
 * attention.</p>
 *
 * <p>Move cooldown: <b>500 ms</b> per step — deliberately slower than the
 * SPECS.md Section 4.2 suggestion (420 ms), because playtesting felt too
 * quick. The worm's step ({@link Player#MOVE_COOLDOWN_MS} = 350 ms) is
 * comfortably faster, so a player who keeps moving can always outrun a
 * White Bird.</p>
 *
 * <p>Animation uses the 8 art frames like the worm: 1-4 facing left, 5-8
 * facing right, handled by the {@link Enemy} base class.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class WhiteBird extends Enemy {
    // Cooldown per step: a little slower than the player's 350 ms step so
    // the worm can outrun the bird (SPECS.md Section 4.2, tuned after play)
    public static final int MOVE_COOLDOWN_MS = 500;

    // Source of the bird's random choices. Tests inject a seeded Random so a
    // "random" walk can be replayed and verified without any window.
    private final Random random;

    /**
     * WhiteBird constructor (game use): random walk with a fresh random source.
     *
     * @param spawnCol starting column
     * @param spawnRow starting row
     */
    public WhiteBird(int spawnCol, int spawnRow) {
        this(spawnCol, spawnRow, new Random());
    }

    /**
     * WhiteBird constructor (test use): random walk driven by an injected,
     * possibly seeded, random source so behavior is reproducible.
     *
     * @param spawnCol starting column
     * @param spawnRow starting row
     * @param random   the random source for direction choices
     */
    public WhiteBird(int spawnCol, int spawnRow, Random random) {
        super(spawnCol, spawnRow, MOVE_COOLDOWN_MS);
        this.random = random;
    }

    /**
     * Chooses the bird's next step: a direction picked at random from the
     * walkable neighbors of the current cell (SPECS.md Section 4.2).
     *
     * @param grid the world the bird roams
     * @return a random walkable direction, or null if boxed in
     */
    @Override
    protected Direction chooseDirection(Grid grid) {
        // Collect every direction whose target cell can be entered
        List<Direction> options = new ArrayList<>();
        for (Direction dir : Direction.values()) {
            if (grid.isWalkable(getCol() + dir.getDCol(),
                    getRow() + dir.getDRow())) {
                options.add(dir);
            }
        }
        if (options.isEmpty()) {
            return null;  // fully blocked: rest for this tick
        }
        return options.get(random.nextInt(options.size()));
    }
}
