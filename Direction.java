/**
 * Direction enum
 * The four ways the worm (and later the enemies) can move on the grid.
 * Each direction knows its column/row delta, so movement code never needs
 * a long if/else chain.
 *
 * <p>This class is deliberately free of Swing/AWT types: keyboard codes are
 * translated into Directions by {@code GamePanel}, which keeps the game rules
 * testable without a window.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public enum Direction {
    /** Move up one row (screen up = smaller row index). */
    UP(0, -1),
    /** Move down one row. */
    DOWN(0, 1),
    /** Move left one column. */
    LEFT(-1, 0),
    /** Move right one column. */
    RIGHT(1, 0);

    // Column and row change applied by one step in this direction
    private final int dCol;
    private final int dRow;

    /**
     * Direction constructor
     *
     * @param dCol column delta of a step in this direction
     * @param dRow row delta of a step in this direction
     */
    Direction(int dCol, int dRow) {
        this.dCol = dCol;
        this.dRow = dRow;
    }

    /**
     * Returns the column delta for one step in this direction
     *
     * @return column delta (-1, 0, or 1)
     */
    public int getDCol() {
        return dCol;
    }

    /**
     * Returns the row delta for one step in this direction
     *
     * @return row delta (-1, 0, or 1)
     */
    public int getDRow() {
        return dRow;
    }

    /**
     * Returns true when this direction is horizontal (LEFT or RIGHT).
     * Only horizontal directions change the worm's facing, because the worm
     * art has no dedicated up/down frames.
     *
     * @return true if the direction is LEFT or RIGHT
     */
    public boolean isHorizontal() {
        return this == LEFT || this == RIGHT;
    }

    /**
     * Returns the direction pointing the other way (UP's opposite is DOWN,
     * LEFT's opposite is RIGHT, and so on). Used by the Crow's chase step to
     * try fallback directions in a fixed order.
     *
     * @return the opposite direction
     */
    public Direction opposite() {
        switch (this) {
            case UP:
                return DOWN;
            case DOWN:
                return UP;
            case LEFT:
                return RIGHT;
            default:
                return LEFT;
        }
    }
}
