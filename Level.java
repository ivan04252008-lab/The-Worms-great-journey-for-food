import java.util.ArrayList;
import java.util.List;

/**
 * Level class (GUI-free).
 * Holds one maze's static blueprint — its size, terrain layout, the White
 * Bird's spawn cell, the Crow spawns with their sight range, the apple
 * positions, and the door-unlock requirement — and can build fresh runtime
 * objects (a {@link Grid}, a {@link WhiteBird}, some {@link Crow}s, and an
 * {@link AppleField}) from that data every time the level is loaded.
 *
 * <p>Because each call to the {@code build...} methods returns brand-new
 * objects, loading a level always starts from a clean state (apples uneaten,
 * bird resting on its spawn cell, door locked). The worm's own {@link Player}
 * and the drawn sprites are created by {@code GamePanel} from the freshly
 * built grid, so they are not built here.</p>
 *
 * <p>Only plain RED apples are placed in the levels built for DECISIONS.md
 * Step 7. The {@link Apple.AppleType#GREEN} and {@link Apple.AppleType#YELLOW}
 * power-up fruits arrive later (Step 10) and are not used by this class.</p>
 *
 * <p>No Swing or AWT types are used, keeping this class testable without a
 * window (SPECS.md Section 10).</p>
 *
 * @author Ivan Yang
 * @version December 13, 2026
 */
public class Level {
    // The level number shown in the HUD (1-based)
    private final int number;
    // Grid dimensions (columns and rows), used to size the world
    private final int cols;
    private final int rows;
    // Hand-authored terrain blueprint, one string per row (SPECS.md 6.1)
    private final String[] layout;
    // The White Bird's spawn cell for this level
    private final int birdCol;
    private final int birdRow;
    // Every apple's cell as {col, row} pairs; all are plain RED apples
    private final int[][] appleCells;
    // How many apples must be eaten to unlock the door (SPECS.md 6.2)
    private final int required;
    // Every Crow spawn cell as {col, row} pairs (empty for levels without
    // crows; DECISIONS.md step 5 adds them from Level 2 on)
    private final int[][] crowCells;
    // How many cells away this level's crows can spot the worm
    private final int crowSightRange;
    // The glowing power-up apples as {col, row, typeOrdinal} triples, where
    // the ordinal indexes Apple.AppleType (0=RED, 1=GREEN, 2=YELLOW).
    // DECISIONS.md step 10 adds them; they go into the item bar, not the
    // plain apple count.
    private final int[][] powerUpCells;

    /**
     * Level constructor for crow-free levels (Level 1): keeps the original
     * eight-argument form so existing callers are unaffected.
     *
     * @param number     the 1-based level number shown in the HUD
     * @param cols       number of grid columns
     * @param rows       number of grid rows
     * @param layout     terrain blueprint, one {@code cols}-length string per
     *                   row, using '#'=wall '.'=open 'D'=door 'E'=exit
     * @param birdCol    White Bird spawn column
     * @param birdRow    White Bird spawn row
     * @param appleCells apple cells, each entry a {col, row} pair
     * @param required   apples needed to unlock the exit door
     */
    public Level(int number, int cols, int rows, String[] layout,
                 int birdCol, int birdRow, int[][] appleCells, int required) {
        this(number, cols, rows, layout, birdCol, birdRow, appleCells,
                required, new int[0][2], 0);
    }

    /**
     * Level constructor for levels that also place Crows (Levels 2 and 3,
     * DECISIONS.md step 5).
     *
     * @param number          the 1-based level number shown in the HUD
     * @param cols            number of grid columns
     * @param rows            number of grid rows
     * @param layout          terrain blueprint, one {@code cols}-length
     *                        string per row, using '#'=wall '.'=open
     *                        'D'=door 'E'=exit
     * @param birdCol         White Bird spawn column
     * @param birdRow         White Bird spawn row
     * @param appleCells      apple cells, each entry a {col, row} pair
     * @param required        apples needed to unlock the exit door
     * @param crowCells       Crow spawn cells, each entry a {col, row} pair
     * @param crowSightRange  how many cells away the crows can see the worm
     */
    public Level(int number, int cols, int rows, String[] layout,
                 int birdCol, int birdRow, int[][] appleCells, int required,
                 int[][] crowCells, int crowSightRange) {
        this(number, cols, rows, layout, birdCol, birdRow, appleCells,
                required, crowCells, crowSightRange, new int[0][3]);
    }

    /**
     * Level constructor for levels that also place glowing power-up apples
     * (DECISIONS.md step 10).
     *
     * @param number          the 1-based level number shown in the HUD
     * @param cols            number of grid columns
     * @param rows            number of grid rows
     * @param layout          terrain blueprint, one {@code cols}-length
     *                        string per row, using '#'=wall '.'=open
     *                        'D'=door 'E'=exit
     * @param birdCol         White Bird spawn column
     * @param birdRow         White Bird spawn row
     * @param appleCells      apple cells, each entry a {col, row} pair
     * @param required        apples needed to unlock the exit door
     * @param crowCells       Crow spawn cells, each entry a {col, row} pair
     * @param crowSightRange  how many cells away the crows can see the worm
     * @param powerUpCells    power-up cells, each entry a {col, row,
     *                        Apple.AppleType ordinal} triple
     */
    public Level(int number, int cols, int rows, String[] layout,
                 int birdCol, int birdRow, int[][] appleCells, int required,
                 int[][] crowCells, int crowSightRange,
                 int[][] powerUpCells) {
        this.number = number;
        this.cols = cols;
        this.rows = rows;
        // Defensive copies so a caller cannot mutate the blueprint later
        this.layout = layout.clone();
        this.birdCol = birdCol;
        this.birdRow = birdRow;
        this.appleCells = new int[appleCells.length][2];
        for (int i = 0; i < appleCells.length; i++) {
            this.appleCells[i][0] = appleCells[i][0];
            this.appleCells[i][1] = appleCells[i][1];
        }
        this.required = required;
        this.crowCells = new int[crowCells.length][2];
        for (int i = 0; i < crowCells.length; i++) {
            this.crowCells[i][0] = crowCells[i][0];
            this.crowCells[i][1] = crowCells[i][1];
        }
        this.crowSightRange = crowSightRange;
        this.powerUpCells = new int[powerUpCells.length][3];
        for (int i = 0; i < powerUpCells.length; i++) {
            this.powerUpCells[i][0] = powerUpCells[i][0];
            this.powerUpCells[i][1] = powerUpCells[i][1];
            this.powerUpCells[i][2] = powerUpCells[i][2];
        }
    }

    /**
     * Builds a fresh, freshly carved grid for this level, centered within the
     * given frame size. The door starts locked (the new {@link Grid} default).
     *
     * @param frameW   frame width in pixels (used to center the grid)
     * @param frameH   frame height in pixels (used to center the grid)
     * @param cellSize pixel size of one cell
     * @return a new grid with this level's terrain applied
     */
    public Grid buildGrid(int frameW, int frameH, int cellSize) {
        Grid grid = new Grid(cols, rows, cellSize, frameW, frameH);
        grid.applyLayout(layout);
        return grid;
    }

    /**
     * Builds a fresh White Bird resting on this level's spawn cell.
     *
     * @return a new bird
     */
    public WhiteBird buildBird() {
        return new WhiteBird(birdCol, birdRow);
    }

    /**
     * Builds a fresh Crow resting on each of this level's spawn cells, all
     * sharing the level's sight range. Levels without crows return an empty
     * list, so callers can iterate unconditionally.
     *
     * @return one new crow per stored spawn cell
     */
    public List<Crow> buildCrows() {
        List<Crow> crows = new ArrayList<>();
        for (int[] cell : crowCells) {
            crows.add(new Crow(cell[0], cell[1], crowSightRange));
        }
        return crows;
    }

    /**
     * Builds a fresh apple field for this level: one RED apple per stored
     * cell, plus this level's glowing power-up apples, with the
     * door-unlock requirement.
     *
     * @return a new field of uneaten apples
     */
    public AppleField buildApples() {
        List<Apple> apples = new ArrayList<>();
        for (int[] cell : appleCells) {
            apples.add(new Apple(cell[0], cell[1], Apple.AppleType.RED));
        }
        // The special fruits: drawn with a glow and stored in the item bar
        // when eaten (DECISIONS.md steps 10-11)
        Apple.AppleType[] kinds = Apple.AppleType.values();
        for (int[] cell : powerUpCells) {
            apples.add(new Apple(cell[0], cell[1], kinds[cell[2]], true));
        }
        return new AppleField(apples, required);
    }

    /**
     * Returns the 1-based level number.
     *
     * @return the level number
     */
    public int getNumber() {
        return number;
    }

    /**
     * Returns the number of grid columns.
     *
     * @return column count
     */
    public int getCols() {
        return cols;
    }

    /**
     * Returns the number of grid rows.
     *
     * @return row count
     */
    public int getRows() {
        return rows;
    }

    /**
     * Returns a copy of the terrain blueprint (for layout tests).
     *
     * @return the layout strings, one per row
     */
    public String[] getLayout() {
        return layout.clone();
    }

    /**
     * Returns the White Bird's spawn column.
     *
     * @return bird spawn column
     */
    public int getBirdCol() {
        return birdCol;
    }

    /**
     * Returns the White Bird's spawn row.
     *
     * @return bird spawn row
     */
    public int getBirdRow() {
        return birdRow;
    }

    /**
     * Returns a deep copy of the apple cells as {col, row} pairs.
     *
     * @return the apple positions
     */
    public int[][] getAppleCells() {
        int[][] copy = new int[appleCells.length][2];
        for (int i = 0; i < appleCells.length; i++) {
            copy[i][0] = appleCells[i][0];
            copy[i][1] = appleCells[i][1];
        }
        return copy;
    }

    /**
     * Returns how many apples unlock the door.
     *
     * @return the door-unlock requirement
     */
    public int getRequired() {
        return required;
    }
}
