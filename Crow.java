import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Crow class
 * The second enemy of the maze (DECISIONS.md step 5, SPECS.md Section 4.3):
 * a black bird that <em>hunts</em> the worm, but only when it can actually
 * see it.
 *
 * <p>The crow has four behaviors:</p>
 * <ul>
 *   <li><b>Sight.</b> It notices the worm only when the worm is within its
 *       sight range (in cells) <em>and</em> no wall blocks the straight line
 *       between them — it never sees through grass or rock. The sight range
 *       is set per level: short in Level 2 and a little longer in Level 3.</li>
 *   <li><b>Chase.</b> Once it sees the worm it keeps hunting for
 *       {@link #CHASE_DURATION_MS} milliseconds, greedily stepping to the
 *       walkable neighbor that is closest to the last place it saw the worm
 *       (horizontal steps win ties, per SPECS.md Section 4.3). Seeing the
 *       worm again refreshes the 5-second hunt.</li>
 *   <li><b>Return.</b> When the hunt ends away from home, the crow does not
 *       simply stop or bump into walls: it plans a real route back to its
 *       spawn cell with a breadth-first search (every walkable cell is
 *       counted outward from home, and the crow steps downhill along those
 *       counts), aiming to be back inside its patrol area about
 *       {@link #RETURN_HOME_MS} milliseconds (10 seconds) after it lost
 *       sight of the worm, and keeps heading home even longer if the maze
 *       route is long.</li>
 *   <li><b>Patrol.</b> Once it is back in its area it only wanders a few
 *       steps around its spawn cell, never leaving a
 *       {@link #PATROL_RADIUS}-cell radius, so it stays in its own area.</li>
 * </ul>
 *
 * <p>Move cooldown: <b>560 ms</b> per step — a little slower than the
 * White Bird's 500 ms (author request for DECISIONS.md step 5, which
 * overrides the faster value suggested in SPECS.md Section 4.3). The worm
 * at 350 ms per step can always outrun a hunting crow if it keeps moving.</p>
 *
 * <p>Animation uses the 8 art frames like the other birds (1-4 left,
 * 5-8 right), handled by the {@link Enemy} base class.</p>
 *
 * <p>No Swing or AWT types are used here so the hunt is testable without a
 * window. All timing comes from the deltaMs passed to
 * {@link #update(long, Grid, int, int)}, never from a system clock.</p>
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class Crow extends Enemy {
    // Cooldown per step: slightly slower than the White Bird's 500 ms so the
    // crow is the less fast — but more dangerous — of the two enemies.
    public static final int MOVE_COOLDOWN_MS = 560;

    // How long the crow keeps hunting after its last confirmed sighting.
    public static final int CHASE_DURATION_MS = 5000;

    // The crow never wanders further than this many cells (Manhattan
    // distance) from its spawn while it is only patrolling.
    public static final int PATROL_RADIUS = 2;

    // Target time between losing sight of the worm and being back in the
    // patrol area (author request for DECISIONS.md step 5: return home about
    // 10 seconds after losing sight, by walking, never by freezing in place).
    // The first 5 seconds of that budget are spent hunting, so the walk
    // itself gets the remaining RETURN_HOME_MS - CHASE_DURATION_MS, and the
    // crow keeps walking past the budget if walls slow it down.
    public static final long RETURN_HOME_MS = 10000;

    // How many cells away the crow can spot the worm (set per level).
    private final int sightRange;

    // Source of the crow's random patrol choices (injectable for tests).
    private final Random random;

    // Milliseconds left on the current 5-second hunt (0 = not chasing).
    private long chaseRemainingMs;

    // The worm's cell when the crow last saw it; the hunt steers toward it.
    private int lastSeenCol;
    private int lastSeenRow;

    // Milliseconds left on the walk home (0 = not returning / already home).
    private long returnRemainingMs;

    /**
     * Crow constructor (game use): hunter with a fresh random patrol source.
     *
     * @param spawnCol   starting column
     * @param spawnRow   starting row
     * @param sightRange how many cells away the crow can see the worm
     */
    public Crow(int spawnCol, int spawnRow, int sightRange) {
        this(spawnCol, spawnRow, sightRange, new Random());
    }

    /**
     * Crow constructor (test use): hunter driven by an injected, possibly
     * seeded, random source so the patrol wander is reproducible.
     *
     * @param spawnCol   starting column
     * @param spawnRow   starting row
     * @param sightRange how many cells away the crow can see the worm
     * @param random     the random source for patrol choices
     */
    public Crow(int spawnCol, int spawnRow, int sightRange, Random random) {
        super(spawnCol, spawnRow, MOVE_COOLDOWN_MS);
        this.sightRange = sightRange;
        this.random = random;
        this.chaseRemainingMs = 0;
        this.lastSeenCol = spawnCol;
        this.lastSeenRow = spawnRow;
        this.returnRemainingMs = 0;
    }

    /**
     * Advances the crow by deltaMs milliseconds, given the worm's current
     * cell. If the worm is in sight the crow starts (or refreshes) its
     * 5-second hunt toward that cell; when the hunt expires the crow walks
     * back toward its spawn for up to {@link #RETURN_HOME_MS} milliseconds,
     * and once it is inside its patrol area it goes back to patrolling.
     *
     * @param deltaMs   milliseconds since the previous update
     * @param grid      the world, used for sight and walkability checks
     * @param playerCol the worm's current column
     * @param playerRow the worm's current row
     */
    public void update(long deltaMs, Grid grid, int playerCol, int playerRow) {
        if (seesPlayer(grid, playerCol, playerRow)) {
            // A confirmed sighting starts a fresh hunt and updates the target.
            chaseRemainingMs = CHASE_DURATION_MS;
            lastSeenCol = playerCol;
            lastSeenRow = playerRow;
            // Hunting now: the crow forgets about going home for the moment.
            returnRemainingMs = 0;
        } else if (chaseRemainingMs > 0) {
            // Lost sight: keep hunting toward the last sighting for a while.
            chaseRemainingMs = Math.max(0, chaseRemainingMs - deltaMs);
            if (chaseRemainingMs == 0) {
                // The hunt just ended, 5 seconds after the last sighting.
                // Hand the crow the rest of the 10-second detour budget so
                // it is walking back inside its patrol area about 10 seconds
                // after it lost sight of the worm.
                returnRemainingMs = RETURN_HOME_MS - CHASE_DURATION_MS;
            }
        } else if (returnRemainingMs > 0) {
            // Mid-return: count the walk-home budget down.
            returnRemainingMs = Math.max(0, returnRemainingMs - deltaMs);
        }
        // If the crow made it back inside its patrol leash, the trip is done
        // and normal patrolling resumes even if time was still budgeted.
        if (returnRemainingMs > 0
                && manhattanDistanceTo(getSpawnCol(), getSpawnRow())
                        <= PATROL_RADIUS) {
            returnRemainingMs = 0;
        }
        super.update(deltaMs, grid);
    }

    /**
     * Returns true when the crow can currently spot the worm: the worm is
     * within the crow's sight range (Manhattan distance) and no wall,
     * closed door, or grid edge blocks the straight line between them.
     *
     * @param grid      the world the crow hunts in
     * @param playerCol the worm's column
     * @param playerRow the worm's row
     * @return true if the worm is visible to the crow
     */
    public boolean seesPlayer(Grid grid, int playerCol, int playerRow) {
        int myCol = getCol();
        int myRow = getRow();
        if (Math.abs(playerCol - myCol) + Math.abs(playerRow - myRow)
                > sightRange) {
            return false;  // too far away, even in an open corridor
        }
        // Bresenham's line: walk from the crow's cell toward the worm's and
        // reject the view if any cell strictly between them is not walkable.
        int x = myCol;
        int y = myRow;
        int stepX = (x < playerCol) ? 1 : -1;
        int stepY = (y < playerRow) ? 1 : -1;
        int dx = Math.abs(playerCol - myCol);
        int dy = Math.abs(playerRow - myRow);
        int err = dx - dy;
        while (x != playerCol || y != playerRow) {
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x += stepX;
            }
            if (e2 < dx) {
                err += dx;
                y += stepY;
            }
            if (x == playerCol && y == playerRow) {
                break;  // reached the worm's own cell: nothing blocked it
            }
            if (!grid.isWalkable(x, y)) {
                return false;  // a wall (or closed door) is in the way
            }
        }
        return true;
    }

    /**
     * Picks the crow's next step: toward the worm while hunting, toward its
     * spawn while walking home after a hunt, and otherwise a tiny random
     * wander around its patrol area.
     *
     * @param grid the world the crow moves through
     * @return the chosen direction, or null to wait one tick
     */
    @Override
    protected Direction chooseDirection(Grid grid) {
        if (chaseRemainingMs > 0) {
            return stepToward(grid, lastSeenCol, lastSeenRow);
        }
        if (returnRemainingMs > 0) {
            return homeStep(grid);
        }
        if (manhattanDistanceTo(getSpawnCol(), getSpawnRow())
                > PATROL_RADIUS) {
            // Safety net: the maze route home was longer than the crow's
            // 10-second budget, so it keeps following the route until it is
            // inside its patrol area instead of freezing out in the open.
            return homeStep(grid);
        }
        return patrolStep(grid);
    }

    /**
     * One step of the walk home, routed around walls with a breadth-first
     * search. The maze is flooded outward from the spawn cell, counting the
     * fewest steps needed to reach every walkable cell, and the crow takes
     * one step to the neighbor with the smallest count. Unlike the greedy
     * chase, this never pins the crow against a wall face: it walks around
     * corners back to its patrol area (author request for DECISIONS.md
     * step 5). The flood covers at most a few hundred cells and runs only
     * when the crow actually starts a step, so it is cheap.
     *
     * @param grid the world the crow moves through
     * @return the direction of the neighbor closest to home along an open
     *         route, or null if the crow is boxed in
     */
    private Direction homeStep(Grid grid) {
        int cols = grid.getCols();
        int rows = grid.getRows();

        // steps[r][c] = fewest steps from the spawn cell to this cell,
        // or -1 while the flood has not reached it yet.
        int[][] steps = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(steps[r], -1);
        }

        // A plain first-in-first-out queue of cells, big enough for every
        // cell in the grid, drives the flood outward from the spawn.
        int[] queueCol = new int[cols * rows];
        int[] queueRow = new int[cols * rows];
        int head = 0;
        int tail = 0;
        steps[getSpawnRow()][getSpawnCol()] = 0;
        queueCol[tail] = getSpawnCol();
        queueRow[tail] = getSpawnRow();
        tail++;
        while (head < tail) {
            int c = queueCol[head];
            int r = queueRow[head];
            head++;
            for (Direction dir : Direction.values()) {
                int nc = c + dir.getDCol();
                int nr = r + dir.getDRow();
                if (nc >= 0 && nc < cols && nr >= 0 && nr < rows
                        && steps[nr][nc] == -1
                        && grid.isWalkable(nc, nr)) {
                    steps[nr][nc] = steps[r][c] + 1;
                    queueCol[tail] = nc;
                    queueRow[tail] = nr;
                    tail++;
                }
            }
        }

        // Step "downhill" to the walkable neighbor whose count is smallest,
        // i.e. the one closest to home along the corridor route.
        Direction best = null;
        int bestSteps = steps[getRow()][getCol()];
        Direction[] order = {Direction.RIGHT, Direction.LEFT,
                             Direction.DOWN, Direction.UP};
        for (Direction dir : order) {
            int nc = getCol() + dir.getDCol();
            int nr = getRow() + dir.getDRow();
            if (nc < 0 || nc >= cols || nr < 0 || nr >= rows) {
                continue;
            }
            if (steps[nr][nc] >= 0 && steps[nr][nc] < bestSteps) {
                bestSteps = steps[nr][nc];
                best = dir;
            }
        }
        return best;
    }

    /**
     * Greedy step toward any target cell: the walkable neighbor closest to
     * it (ties resolved in a fixed order so behavior is deterministic). Used
     * both for the chase (toward the last sighting) and for the walk home
     * (toward the spawn cell). The crow uses no pathfinding, so walls can
     * slow it down — intentional per SPECS.md Section 4.3.
     *
     * @param grid      the world the crow moves through
     * @param targetCol the target cell's column
     * @param targetRow the target cell's row
     * @return the best direction toward the target, or null if boxed in
     */
    private Direction stepToward(Grid grid, int targetCol, int targetRow) {
        Direction best = null;
        int bestDist = Integer.MAX_VALUE;
        // Try the toward-target horizontal and vertical steps first so a
        // distance tie prefers horizontal, then vertical movement.
        Direction towardX = (targetCol >= getCol())
                ? Direction.RIGHT : Direction.LEFT;
        Direction towardY = (targetRow >= getRow())
                ? Direction.DOWN : Direction.UP;
        Direction[] order = {towardX, towardY, towardX.opposite(),
                             towardY.opposite()};
        for (Direction dir : order) {
            int nextCol = getCol() + dir.getDCol();
            int nextRow = getRow() + dir.getDRow();
            if (!grid.isWalkable(nextCol, nextRow)) {
                continue;
            }
            int dist = Math.abs(nextCol - targetCol)
                    + Math.abs(nextRow - targetRow);
            if (dist < bestDist) {
                bestDist = dist;
                best = dir;
            }
        }
        return best;
    }

    /**
     * Patrol step: a random walkable open cell, but only one that stays
     * within {@link #PATROL_RADIUS} cells of the crow's spawn, so an
     * unaware crow mills about its own area instead of roaming the maze.
     *
     * @param grid the world the crow moves through
     * @return a random in-leash direction, or null if none is available
     */
    private Direction patrolStep(Grid grid) {
        List<Direction> options = new ArrayList<>();
        for (Direction dir : Direction.values()) {
            int nextCol = getCol() + dir.getDCol();
            int nextRow = getRow() + dir.getDRow();
            int leash = Math.abs(nextCol - getSpawnCol())
                    + Math.abs(nextRow - getSpawnRow());
            if (leash <= PATROL_RADIUS && grid.isOpen(nextCol, nextRow)) {
                options.add(dir);
            }
        }
        if (options.isEmpty()) {
            return null;  // rest on the spot until the next tick
        }
        return options.get(random.nextInt(options.size()));
    }

    /**
     * Returns true while the crow is inside its 5-second hunt window.
     *
     * @return whether the crow is currently chasing the worm
     */
    public boolean isChasing() {
        return chaseRemainingMs > 0;
    }

    /**
     * Returns true while the crow is on its walk home after a hunt ended.
     *
     * @return whether the crow is currently returning to its patrol area
     */
    public boolean isReturning() {
        return returnRemainingMs > 0;
    }

    /**
     * Returns how many cells away this crow can spot the worm.
     *
     * @return the sight range in cells
     */
    public int getSightRange() {
        return sightRange;
    }

    /**
     * Sends the crow home after the worm is caught (SPECS.md Section 2.5
     * anti-trap rule) and cancels any hunt or walk home so it does not
     * immediately charge back at the respawning worm.
     */
    @Override
    public void resetToSpawn() {
        super.resetToSpawn();
        chaseRemainingMs = 0;
        returnRemainingMs = 0;
        lastSeenCol = getSpawnCol();
        lastSeenRow = getSpawnRow();
    }
}
