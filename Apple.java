/**
 * Apple class
 * One collectible apple sitting on a grid cell. Each apple knows its
 * position, its type (red, green, or yellow — SPECS.md Section 7), and
 * whether the worm has already eaten it.
 *
 * <p>This class is deliberately free of Swing/AWT types so apple counting
 * and door-unlock logic can be tested without a window. How an apple looks
 * on screen (its colors) is decided by the drawing code in
 * {@link GamePanel}, not here.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class Apple {
    /**
     * The three apple kinds from SPECS.md Section 7. For now (DECISIONS.md
     * step 6) the type only controls the color; the power-up effects arrive
     * in step 10.
     */
    public enum AppleType {
        /** Ordinary / health apple (red). */
        RED,
        /** Speed apple (green). */
        GREEN,
        /** Enemy-slowdown apple (yellow). */
        YELLOW
    }

    // Cell the apple sits on
    private final int col;
    private final int row;
    // Which kind of apple this is (affects color now, effect later)
    private final AppleType type;
    // True for the glowing power-up fruits that go into the item bar
    // (DECISIONS.md steps 10-11). Ordinary apples are false, and ordinary
    // GREEN/YELLOW apples stay possible, so specialness is its own flag
    // rather than something read off the type.
    private final boolean special;
    // True once the worm has eaten it; eaten apples stop being drawn
    private boolean collected;

    /**
     * Apple constructor for ordinary (non-power-up) apples.
     *
     * @param col  column of the cell holding this apple
     * @param row  row of the cell holding this apple
     * @param type the apple's kind
     */
    public Apple(int col, int row, AppleType type) {
        this(col, row, type, false);
    }

    /**
     * Apple constructor that also marks the fruit as a glowing power-up.
     *
     * @param col     column of the cell holding this apple
     * @param row     row of the cell holding this apple
     * @param type    the apple's kind
     * @param special true for the glowing power-up apples stored in the bar
     */
    public Apple(int col, int row, AppleType type, boolean special) {
        this.col = col;
        this.row = row;
        this.type = type;
        this.special = special;
        this.collected = false;
    }

    /**
     * Marks this apple as eaten. Eaten apples are no longer drawn and
     * cannot be collected again (SPECS.md Section 2.3).
     */
    public void markCollected() {
        collected = true;
    }

    /**
     * Returns true if the worm has already eaten this apple.
     *
     * @return collected flag
     */
    public boolean isCollected() {
        return collected;
    }

    /**
     * Returns the column this apple sits on.
     *
     * @return column index
     */
    public int getCol() {
        return col;
    }

    /**
     * Returns the row this apple sits on.
     *
     * @return row index
     */
    public int getRow() {
        return row;
    }

    /**
     * Returns this apple's kind (RED, GREEN, or YELLOW).
     *
     * @return the apple type
     */
    public AppleType getType() {
        return type;
    }

    /**
     * Returns true for the glowing power-up fruits that the worm stores in
     * the item bar instead of just eating (DECISIONS.md step 11).
     *
     * @return the special flag
     */
    public boolean isSpecial() {
        return special;
    }
}
