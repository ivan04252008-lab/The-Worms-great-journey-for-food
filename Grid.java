import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;

/**
 * Grid class
 * Represents the game world as a 2D grid of square cells.
 * Draws the dirt ground, the grass walls, and the rock border so sprites
 * placed on the grid stay clearly visible, provides coordinate conversions
 * between cell (col, row) and screen pixels, stores the terrain code of
 * every cell, and answers the one question the rules care about most:
 * is a cell walkable? Walls block everything, the door blocks until it is
 * unlocked, and the exit hole in the right-hand border is only reachable
 * through the door.
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
public class Grid {
    // Terrain codes stored in each cell (see SPECS.md Section 6.1).
    public static final int OPEN = 0;  // walkable dirt ground
    public static final int WALL = 1;  // solid wall (grass inside, rock border)
    public static final int DOOR = 2;  // exit door (solid until unlocked)
    public static final int EXIT = 3;  // exit hole in the rock border

    // Two close brown shades painted in a checkerboard pattern: the ground
    // reads as dirt, and the cell edges stay visible underneath the sprites
    // so the player can always tell which cell a sprite occupies.
    private static final Color DIRT_LIGHT = new Color(150, 110, 70);
    private static final Color DIRT_DARK = new Color(133, 95, 58);
    // Translucent dark brown for the thin lines between cells.
    private static final Color DIRT_LINE = new Color(70, 45, 25, 90);
    // Solid dark brown for the border around the whole play area.
    private static final Color DIRT_BORDER = new Color(70, 45, 25);

    // Grass wall colors: warm olive greens chosen to sit naturally beside
    // the brown dirt, shaded like a raised turf mat with a thin soil strip
    // at its base so the walls look grown out of the same earth as the
    // floor. Two near-identical gradients alternate like the dirt
    // checkerboard to keep large walls from looking flat and monotone.
    private static final Color GRASS_TOP = new Color(120, 160, 76);
    private static final Color GRASS_TOP_ALT = new Color(110, 152, 70);
    private static final Color GRASS_BOTTOM = new Color(70, 106, 50);
    private static final Color GRASS_BOTTOM_ALT = new Color(64, 98, 46);
    private static final Color GRASS_HIGHLIGHT = new Color(150, 188, 104);
    private static final Color GRASS_SOIL = new Color(96, 70, 44);
    private static final Color GRASS_BLADE_LIGHT = new Color(158, 194, 110);
    private static final Color GRASS_BLADE_DARK = new Color(52, 84, 38);
    private static final Color GRASS_FLECK_DARK = new Color(58, 92, 42);
    private static final Color GRASS_FLECK_LIGHT = new Color(140, 176, 94);
    private static final Color GRASS_EDGE = new Color(46, 72, 34);
    // Slightly thicker lines make the blade tufts visible at 64 px cells.
    private static final BasicStroke BLADE_STROKE = new BasicStroke(2f);

    // Rock wall colors: gray stones separated by dark mortar lines.
    private static final Color ROCK_BASE = new Color(128, 128, 134);
    private static final Color ROCK_LIGHT = new Color(162, 162, 168);
    private static final Color ROCK_DARK = new Color(96, 96, 102);
    private static final Color ROCK_MORTAR = new Color(64, 64, 70);

    // Door colors: brown planks with dark iron bands while locked.
    private static final Color DOOR_WOOD = new Color(122, 78, 40);
    private static final Color DOOR_WOOD_DARK = new Color(88, 54, 26);
    private static final Color DOOR_IRON = new Color(48, 48, 54);

    // Exit hole color: a glowing green tile so the destination is obvious.
    private static final Color EXIT_GLOW = new Color(96, 214, 120);
    private static final Color EXIT_EDGE = new Color(40, 130, 62);

    // Blueprint characters used by applyLayout (SPECS.md Section 6.1).
    private static final char CHAR_OPEN = '.';
    private static final char CHAR_WALL = '#';
    private static final char CHAR_DOOR = 'D';
    private static final char CHAR_EXIT = 'E';

    // Number of columns (x) and rows (y) in the grid
    private final int cols;
    private final int rows;
    // Size of each square cell in pixels. Cells are square and bigger than
    // the 32x32 sprite art so every sprite has room and stays readable.
    private final int cellSize;
    // Pixel offsets used to center the grid inside the frame
    private final int offsetX;
    private final int offsetY;
    // Map of the grid; each cell stores a terrain code
    private final int[][] cells;
    // The exit door starts locked; step 3 only needs the door to exist,
    // later steps flip this flag when the apple requirement is met.
    private boolean doorOpen;

    /**
     * Grid constructor
     * Creates a grid of the given dimensions and centers it within the
     * frame. Every cell starts as open dirt ground; call {@link #buildWalls()}
     * or {@link #applyLayout(String[])} to carve in the maze.
     *
     * @param cols number of columns
     * @param rows number of rows
     * @param cellSize size of each cell in pixels
     * @param frameW frame width in pixels (used to center the grid)
     * @param frameH frame height in pixels (used to center the grid)
     */
    public Grid(int cols, int rows, int cellSize, int frameW, int frameH) {
        this.cols = cols;
        this.rows = rows;
        this.cellSize = cellSize;
        this.offsetX = (frameW - cols * cellSize) / 2;
        this.offsetY = (frameH - rows * cellSize) / 2;
        this.cells = new int[rows][cols];
        this.doorOpen = false;

        // Every cell starts as open dirt ground.
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                cells[r][c] = OPEN;
            }
        }
    }

    /**
     * Builds the default level frame: the whole outer border becomes solid
     * rock, with two holes. The left-middle cell stays open dirt so the
     * worm has a way to ENTER the maze, and the right-middle cell becomes
     * the exit hole so it has a way to EXIT. The cell just inside the exit
     * hole becomes the door: a wall in front of the hole that only becomes
     * walkable once {@link #setDoorOpen(boolean)} is called with true.
     */
    public void buildWalls() {
        // Fill the entire border with rock.
        for (int c = 0; c < cols; c++) {
            cells[0][c] = WALL;
            cells[rows - 1][c] = WALL;
        }
        for (int r = 0; r < rows; r++) {
            cells[r][0] = WALL;
            cells[r][cols - 1] = WALL;
        }
        // Entrance hole: left-middle cell is open dirt where the worm spawns.
        cells[getSpawnRow()][0] = OPEN;
        // Exit hole: right-middle cell in the border is the exit itself,
        // and the door sits directly in front of it (one cell inside).
        int midRow = getExitRow();
        cells[midRow][cols - 1] = EXIT;
        cells[midRow][cols - 2] = DOOR;
    }

    /**
     * Replaces the terrain of the whole grid using a hand-authored
     * blueprint, one string per row (SPECS.md Section 6.1).
     * '#' = wall, '.' = open, 'D' = door, 'E' = exit.
     *
     * @param layout one string per row, each string exactly cols characters
     * @throws IllegalArgumentException if a row has the wrong length or
     *         the blueprint does not have exactly rows rows
     */
    public void applyLayout(String[] layout) {
        if (layout.length != rows) {
            throw new IllegalArgumentException(
                    "layout must have " + rows + " rows");
        }
        for (int r = 0; r < rows; r++) {
            String line = layout[r];
            if (line.length() != cols) {
                throw new IllegalArgumentException(
                        "layout row " + r + " must have " + cols + " columns");
            }
            for (int c = 0; c < cols; c++) {
                char ch = line.charAt(c);
                if (ch == CHAR_WALL) {
                    cells[r][c] = WALL;
                } else if (ch == CHAR_DOOR) {
                    cells[r][c] = DOOR;
                } else if (ch == CHAR_EXIT) {
                    cells[r][c] = EXIT;
                } else {
                    cells[r][c] = OPEN;
                }
            }
        }
    }

    /**
     * Returns true if the door in front of the exit hole is currently open.
     *
     * @return current door state
     */
    public boolean isDoorOpen() {
        return doorOpen;
    }

    /**
     * Locks or unlocks the exit door. While locked, the door cell and the
     * exit hole behind it block movement; while open, both are walkable.
     *
     * @param open true to open the door, false to lock it again
     */
    public void setDoorOpen(boolean open) {
        this.doorOpen = open;
    }

    /**
     * Returns true only for cells on the outermost ring of the grid, which
     * the renderer draws as rock instead of grass.
     *
     * @param col column index
     * @param row row index
     * @return true if the cell is part of the border
     */
    public boolean isBorder(int col, int row) {
        return row == 0 || row == rows - 1 || col == 0 || col == cols - 1;
    }

    /**
     * The core collision question (SPECS.md Sections 2.2 and 6.1):
     * can an entity stand on this cell right now?
     * Out of bounds is never walkable, walls always block, and the door
     * plus the exit hole behind it block until the door is unlocked.
     *
     * @param col column index
     * @param row row index
     * @return true if the cell may be entered
     */
    public boolean isWalkable(int col, int row) {
        if (!inBounds(col, row)) {
            return false;
        }
        int code = cells[row][col];
        if (code == OPEN) {
            return true;
        }
        if (code == DOOR || code == EXIT) {
            return doorOpen;
        }
        return false;  // WALL blocks everyone
    }

    /**
     * Returns the column index of the player's start cell.
     * The worm spawns on the left edge of the grid (middle-left cell).
     *
     * @return starting column
     */
    public int getSpawnCol() {
        return 0;
    }

    /**
     * Returns the row index of the player's start cell.
     * The worm spawns on the left edge of the grid (middle-left cell).
     *
     * @return starting row
     */
    public int getSpawnRow() {
        return rows / 2;
    }

    /**
     * Returns the row index of the exit hole in the right border.
     * It lines up with the middle row of the grid.
     *
     * @return exit row
     */
    public int getExitRow() {
        return rows / 2;
    }

    /**
     * Draws the whole world: dirt ground, grass walls, rock border, the
     * door, and the glowing exit hole. GamePanel calls this before drawing
     * sprites so each sprite stands on top of its cell.
     *
     * @param g the graphics context to draw on
     */
    public void draw(Graphics2D g) {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int x = getCellX(c);
                int y = getCellY(r);
                int code = cells[r][c];
                if (code == WALL && isBorder(c, r)) {
                    drawRock(g, x, y, c, r);
                } else if (code == WALL) {
                    drawGrass(g, x, y, c, r);
                } else if (code == DOOR) {
                    drawDoor(g, x, y);
                } else if (code == EXIT) {
                    drawExit(g, x, y);
                } else {
                    // Open dirt ground: checkerboard so cell edges stay visible.
                    g.setColor(((c + r) % 2 == 0) ? DIRT_LIGHT : DIRT_DARK);
                    g.fillRect(x, y, cellSize, cellSize);
                }
            }
        }
        drawCellLines(g);
    }

    /**
     * Draws one grass wall cell as a raised patch of turf that blends with
     * the dirt floor: a green gradient from light top to dark bottom, a
     * light rim catching the sun, a ragged soil strip along the base, and
     * small blade tufts and flecks whose placement is fixed per cell so
     * the wall looks hand-grown instead of copy-pasted.
     *
     * @param g graphics context
     * @param x screen x of the cell's top-left corner
     * @param y screen y of the cell's top-left corner
     * @param col column index (used to vary the pattern per cell)
     * @param row row index (used to vary the pattern per cell)
     */
    private void drawGrass(Graphics2D g, int x, int y, int col, int row) {
        int s = cellSize;
        // Vertical gradient: lighter at the top, darker at the bottom, so
        // the turf reads as slightly raised toward the player.
        boolean alt = (col + row) % 2 == 0;
        Color top = alt ? GRASS_TOP : GRASS_TOP_ALT;
        Color bottom = alt ? GRASS_BOTTOM : GRASS_BOTTOM_ALT;
        g.setPaint(new GradientPaint(x, y, top, x, y + s, bottom));
        g.fillRect(x, y, s, s);

        // Light rim along the very top edge for a sunlit cap.
        g.setColor(GRASS_HIGHLIGHT);
        g.fillRect(x + 1, y + 1, s - 2, 2);

        // Soil strip at the bottom with a ragged top edge: the grass sits
        // on the same earth as the floor, tying the two textures together.
        int soilH = Math.max(4, s / 6);
        g.setColor(GRASS_SOIL);
        g.fillRect(x, y + s - soilH, s, soilH);
        int seed = col * 31 + row * 17;
        for (int sx = 2; sx < s - 2; sx += 5) {
            int bump = ((sx + seed) % 3) * 2;
            if (bump > 0) {
                g.fillRect(x + sx, y + s - soilH - bump, 4, bump);
            }
        }

        // Blade tufts rooted in the soil strip. Their positions come from
        // a small formula on (col, row), so every cell gets its own
        // stable-but-different pattern (deterministic: the same maze
        // always looks the same).
        g.setStroke(BLADE_STROKE);
        for (int t = 0; t < 4; t++) {
            int tx = x + 6 + ((seed + t * 23) % (s - 12));
            int ty = y + s - soilH - 4 - ((seed + t * 37) % (s / 2));
            int th = 6 + ((seed + t * 11) % 5);
            drawTuft(g, tx, ty, th);
        }
        g.setStroke(new BasicStroke(1f));  // restore the default line width

        // Scattered dark/light flecks add fine texture between the tufts.
        for (int f = 0; f < 6; f++) {
            int fx = x + 3 + ((seed * 7 + f * 19) % (s - 6));
            int fy = y + 4 + ((seed * 11 + f * 29) % (s - 14));
            g.setColor((f % 2 == 0) ? GRASS_FLECK_DARK : GRASS_FLECK_LIGHT);
            g.fillRect(fx, fy, 2, 2);
        }

        // Soft dark edge keeps neighboring wall cells readable as clumps.
        g.setColor(GRASS_EDGE);
        g.drawRect(x, y, s - 1, s - 1);
    }

    /**
     * Draws a small three-blade tuft of grass rooted at (bx, by) and
     * reaching h pixels upward: two darker side blades lean outward while
     * a lighter middle blade stands straight.
     *
     * @param g graphics context
     * @param bx screen x of the tuft's base
     * @param by screen y of the tuft's base
     * @param h height of the tuft in pixels
     */
    private void drawTuft(Graphics2D g, int bx, int by, int h) {
        g.setColor(GRASS_BLADE_DARK);
        g.drawLine(bx, by, bx - h / 2, by - h);
        g.drawLine(bx, by, bx + h / 2, by - h);
        g.setColor(GRASS_BLADE_LIGHT);
        g.drawLine(bx, by, bx, by - h - 1);
    }

    /**
     * Draws one rock border cell: gray stone with lighter highlights and
     * dark mortar lines so the border reads as a solid stone wall with the
     * middle carved out (the play field sits inside it).
     *
     * @param g graphics context
     * @param x screen x of the cell's top-left corner
     * @param y screen y of the cell's top-left corner
     * @param col column index (used to stagger the brick pattern)
     * @param row row index (used to stagger the brick pattern)
     */
    private void drawRock(Graphics2D g, int x, int y, int col, int row) {
        g.setColor(ROCK_BASE);
        g.fillRect(x, y, cellSize, cellSize);
        // Two offset rows of bricks per cell; the offset alternates with
        // the row index so the border looks like staggered masonry.
        int brickH = cellSize / 2;
        int halfShift = ((col + row) % 2 == 0) ? 0 : cellSize / 4;
        g.setColor(ROCK_MORTAR);
        for (int by = 0; by < 2; by++) {
            int yy = y + by * brickH;
            // horizontal mortar line
            g.fillRect(x, yy, cellSize, 2);
            // vertical mortar line, staggered between the two brick rows
            int vx = x + ((by * cellSize / 2 + halfShift) % cellSize);
            g.fillRect(vx, yy, 2, brickH);
        }
        // Light highlight on the upper half of each brick for a rounded look.
        g.setColor(ROCK_LIGHT);
        g.fillRect(x + 3, y + 4, cellSize - 8, 3);
        g.fillRect(x + 3, y + brickH + 4, cellSize - 8, 3);
        // Dark outline keeps individual stones readable.
        g.setColor(ROCK_DARK);
        g.drawRect(x, y, cellSize - 1, cellSize - 1);
    }

    /**
     * Draws the door cell. While locked it is a boarded-up plank door;
     * once unlocked it is drawn as a thin open frame so the worm can see
     * the way through to the exit hole.
     *
     * @param g graphics context
     * @param x screen x of the cell's top-left corner
     * @param y screen y of the cell's top-left corner
     */
    private void drawDoor(Graphics2D g, int x, int y) {
        if (doorOpen) {
            // Open door: dirt underneath with just the frame outline.
            g.setColor(DIRT_DARK);
            g.fillRect(x, y, cellSize, cellSize);
            g.setColor(DOOR_WOOD_DARK);
            g.drawRect(x + 2, y + 2, cellSize - 5, cellSize - 5);
            return;
        }
        // Locked door: brown planks crossed by two dark iron bands.
        g.setColor(DOOR_WOOD);
        g.fillRect(x, y, cellSize, cellSize);
        g.setColor(DOOR_WOOD_DARK);
        int plank = cellSize / 4;
        for (int px = x + plank; px < x + cellSize; px += plank) {
            g.fillRect(px, y, 2, cellSize);
        }
        g.setColor(DOOR_IRON);
        g.fillRect(x, y + cellSize / 5, cellSize, cellSize / 10);
        g.fillRect(x, y + cellSize - cellSize / 5 - cellSize / 10,
                cellSize, cellSize / 10);
        g.setColor(ROCK_DARK);
        g.drawRect(x, y, cellSize - 1, cellSize - 1);
    }

    /**
     * Draws the exit hole in the rock border as a glowing green tile so
     * the destination is obvious from across the maze.
     *
     * @param g graphics context
     * @param x screen x of the cell's top-left corner
     * @param y screen y of the cell's top-left corner
     */
    private void drawExit(Graphics2D g, int x, int y) {
        g.setColor(EXIT_GLOW);
        g.fillRect(x, y, cellSize, cellSize);
        g.setColor(EXIT_EDGE);
        g.drawRect(x + 3, y + 3, cellSize - 7, cellSize - 7);
        g.drawRect(x, y, cellSize - 1, cellSize - 1);
    }

    /**
     * Draws the thin outlines between open cells and a bolder border
     * around the whole play area.
     *
     * @param g the graphics context to draw on
     */
    private void drawCellLines(Graphics2D g) {
        g.setColor(DIRT_LINE);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                // Only outline walkable ground; walls, doors, and the exit
                // already have their own edges.
                if (cells[r][c] == OPEN) {
                    g.drawRect(getCellX(c), getCellY(r), cellSize, cellSize);
                }
            }
        }

        g.setColor(DIRT_BORDER);
        g.drawRect(getCellX(0), getCellY(0),
                cols * cellSize - 1, rows * cellSize - 1);
    }

    /**
     * Returns the number of columns in the grid
     */
    public int getCols() {
        return cols;
    }

    /**
     * Returns the number of rows in the grid
     */
    public int getRows() {
        return rows;
    }

    /**
     * Returns the size of one cell in pixels
     */
    public int getCellSize() {
        return cellSize;
    }

    /**
     * Returns the screen x of the left edge of the given column
     */
    public int getCellX(int col) {
        return offsetX + col * cellSize;
    }

    /**
     * Returns the screen y of the top edge of the given row
     */
    public int getCellY(int row) {
        return offsetY + row * cellSize;
    }

    /**
     * Returns the screen x of the center of the given column
     * (useful for placing a sprite inside a cell)
     */
    public int cellCenterX(int col) {
        return getCellX(col) + cellSize / 2;
    }

    /**
     * Returns the screen y of the center of the given row
     */
    public int cellCenterY(int row) {
        return getCellY(row) + cellSize / 2;
    }

    /**
     * Converts a screen x coordinate into a column index
     * Returns -1 if the coordinate is outside the grid
     */
    public int toCol(double screenX) {
        int c = (int) ((screenX - offsetX) / cellSize);
        return (c >= 0 && c < cols) ? c : -1;
    }

    /**
     * Converts a screen y coordinate into a row index
     * Returns -1 if the coordinate is outside the grid
     */
    public int toRow(double screenY) {
        int r = (int) ((screenY - offsetY) / cellSize);
        return (r >= 0 && r < rows) ? r : -1;
    }

    /**
     * Checks whether a (col, row) cell is inside the grid
     */
    public boolean inBounds(int col, int row) {
        return col >= 0 && col < cols && row >= 0 && row < rows;
    }

    /**
     * Returns true if the cell holds open dirt ground (walkable).
     * Kept for backwards compatibility, but new collision code should use
     * {@link #isWalkable(int, int)}, which also understands walls, doors,
     * and the exit.
     */
    public boolean isOpen(int col, int row) {
        return inBounds(col, row) && cells[row][col] == OPEN;
    }

    /**
     * Returns the terrain code stored in a cell
     */
    public int getCell(int col, int row) {
        return cells[row][col];
    }

    /**
     * Sets the terrain code stored in a cell
     */
    public void setCell(int col, int row, int code) {
        cells[row][col] = code;
    }
}
