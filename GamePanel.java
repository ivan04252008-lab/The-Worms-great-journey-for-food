import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * GamePanel class
 * The single Swing component of the game: it owns the animation timer,
 * forwards keyboard and mouse input to the GUI-free logic, advances the
 * game state each tick, and paints everything with Graphics2D.
 *
 * <p>The panel moves through three screens (SPECS.md Section 3):</p>
 * <ul>
 *   <li><b>TITLE</b> — a themed welcome screen with a wooden sign, the
 *       worm and bird standing in the dirt, the three apple types with
 *       their effects, and a Start button (click, Enter, or Space).</li>
 *   <li><b>PLAYING</b> — the maze itself with a HUD showing heart-icon
 *       lives, the current level, and the apples collected so far versus
 *       the number required to open the exit door. A wooden sign under
 *       the lives counts down how many more apples the worm still needs.
 *       Enemies stay frozen until the worm takes its first step.</li>
 *   <li><b>GAME_OVER</b> — a dark overlay with an encouraging message and
 *       a Restart button.</li>
 * </ul>
 *
 * <p>Keyboard input is translated here into calls on the GUI-free
 * {@link Player}, {@link WhiteBird}, and {@link AppleField} logic so the
 * rules stay testable without a window. Painting only reads state.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */

class GamePanel extends JPanel {
    // Fixed number of milliseconds simulated per timer tick (matches the
    // timer delay below, so on-screen motion and game time stay in step)
    private static final int TICK_MS = 64;

    // The four screens of the game (SPECS.md Section 3): the title, normal
    // play, the lose screen, and the victory screen shown when the worm
    // crawls into the exit with the door unlocked
    private enum ScreenState { TITLE, PLAYING, GAME_OVER, VICTORY }

    // Random encouraging lines shown on the lose screen
    private static final String[] ENCOURAGEMENTS = {
        "So close! The worm believes in you.",
        "Shake off the dirt and try again!",
        "Every great worm has a bumpy start.",
        "The apple is still out there. Go get it!",
        "Worms don't quit. Neither should you!",
        "That bird got lucky this time.",
        "Digest, regroup, and crawl back stronger!",
        "One more run — you've totally got this."
    };

    // ---- Title screen palette: a sunny garden above soft dirt ----
    private static final Color SKY_TOP = new Color(116, 190, 235);
    private static final Color SKY_BOTTOM = new Color(200, 234, 248);
    private static final Color SUN_COLOR = new Color(255, 224, 120);
    private static final Color SUN_GLOW = new Color(255, 224, 120, 60);
    private static final Color CLOUD = new Color(250, 250, 252, 220);
    private static final Color TITLE_GRASS_TOP = new Color(128, 172, 82);
    private static final Color TITLE_GRASS_BOTTOM = new Color(88, 128, 60);
    private static final Color TITLE_DIRT = new Color(141, 100, 62);
    private static final Color TITLE_DIRT_DARK = new Color(116, 80, 48);
    private static final Color SIGN_WOOD = new Color(146, 98, 54);
    private static final Color SIGN_WOOD_DARK = new Color(98, 62, 32);
    private static final Color SIGN_TEXT = new Color(250, 240, 218);
    private static final Color PAPER = new Color(250, 240, 218, 235);
    private static final Color INK = new Color(70, 48, 26);

    // ---- HUD / apple palette (colors only, so logic stays Swing-free) ----
    private static final Color HUD_BAR = new Color(30, 22, 14, 190);
    private static final Color APPLE_RED = new Color(214, 68, 56);
    private static final Color APPLE_GREEN = new Color(108, 186, 82);
    // The title-screen legend apples are tinted a touch brighter and wrapped in
    // a soft matching halo so they read as the special power-up fruits rather
    // than looking identical to the plain apples drawn inside the maze.
    private static final Color APPLE_HEALTH_RED = new Color(233, 92, 121);
    private static final Color APPLE_HEALTH_GLOW = new Color(255, 168, 196, 110);
    private static final Color APPLE_HEALTH_SHINE = new Color(255, 226, 236, 170);
    private static final Color APPLE_GREEN_GLOW = new Color(176, 236, 150, 110);
    private static final Color APPLE_GREEN_SHINE = new Color(223, 250, 205, 170);
    private static final Color APPLE_YELLOW = new Color(238, 198, 66);
    private static final Color APPLE_YELLOW_GLOW = new Color(250, 228, 140, 110);
    private static final Color APPLE_YELLOW_SHINE = new Color(255, 246, 205, 170);
    private static final Color APPLE_STEM = new Color(110, 74, 40);
    private static final Color APPLE_LEAF = new Color(88, 150, 64);
    private static final Color HEART = new Color(224, 70, 70);
    private static final Color HEART_EMPTY = new Color(80, 62, 62);

    // ---- Victory screen star colors: gold when earned, dim when not ----
    private static final Color STAR_GOLD = new Color(255, 208, 60);
    private static final Color STAR_GOLD_EDGE = new Color(176, 128, 16);
    private static final Color STAR_EMPTY = new Color(88, 78, 62);
    private static final Color STAR_EMPTY_EDGE = new Color(56, 48, 38);

    // A list that contains the sprites to be animated (rebuilt per level)
    private ArrayList<Sprite> sprites;
    // Every level's data, in play order (DECISIONS.md step 7)
    private final List<Level> levels;
    // Index of the level currently loaded (0-based)
    private int currentIndex;
    // Frame metrics and cell size, handed back to Grid on every reload so a
    // differently-sized level is still centered correctly
    private final int frameW;
    private final int frameH;
    private final int cellSize;
    // Lives carried from level to level; preserved across advance/skip and
    // restored to the maximum only when a brand-new game begins
    private int livesCarry;
    // The grid that defines the current level's world
    private Grid grid;
    // The worm's game logic (movement, facing, animation)
    private Player player;
    // The worm's drawn sprite, refreshed from the player each tick
    private PixelSprite playerSprite;
    // The White Bird's game logic (random roaming)
    private WhiteBird bird;
    // The bird's drawn sprite, refreshed from the bird each tick
    private PixelSprite birdSprite;
    // This level's Crows (DECISIONS.md step 5): empty on Level 1, one on
    // Level 2, two on Level 3; each hunts the worm when it can see it
    private List<Crow> crows;
    // The crows' drawn sprites, kept in the same order as {@link #crows}
    private List<PixelSprite> crowSprites;
    // The current level's apples and the door-unlock requirement
    private AppleField apples;
    // The item bar and timed effects for this level's glowing power-up
    // apples (DECISIONS.md steps 10-11). Rebuilt fresh on every loadLevel,
    // so stored items and effects never carry across levels.
    private PowerUpManager powerUps;
    // The level number shown in the HUD
    private int levelNumber;
    // Clickable Skip button in the HUD (recomputed each paint during play)
    private Rectangle skipButton;
    // Clickable item-bar slot at the bottom-left, holding one special
    // apple (recomputed each paint during play; null on other screens)
    private Rectangle itemBarSlot;

    // Which screen the panel is currently showing
    private ScreenState state = ScreenState.TITLE;
    // The encouragement currently shown on the lose screen
    private String loseMessage = ENCOURAGEMENTS[0];
    // Clickable Start button on the title screen (recomputed each paint)
    private Rectangle startButton;
    // Clickable Restart button on the lose screen (recomputed each paint)
    private Rectangle restartButton;
    // Source for the random encouragement picks
    private final Random random = new Random();
    // Local countdown of the blink effect after the worm is caught
    private long blinkRemainingMs;
    // Stars earned (1-3) when the worm reached the exit; shown on the
    // victory screen as filled stars
    private int victoryStars;

    /**
     * GamePanel constructor
     *
     * @param color    background color behind the grid
     * @param levels   the ordered levels to play (DECISIONS.md step 7)
     * @param frameW   frame width in pixels (used to center each grid)
     * @param frameH   frame height in pixels (used to center each grid)
     * @param cellSize pixel size of one cell
     */
    public GamePanel(Color color, List<Level> levels, int frameW,
                     int frameH, int cellSize) {
        this.levels = levels;
        this.frameW = frameW;
        this.frameH = frameH;
        this.cellSize = cellSize;
        this.livesCarry = Player.MAX_LIVES;
        // Build the first level's grid, player, bird, apples, and sprites so
        // the title screen can already pose the worm and the bird.
        loadLevel(0);
        setFocusable(true);
        setBackground(color);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                boolean confirm = e.getKeyCode() == KeyEvent.VK_ENTER
                        || e.getKeyCode() == KeyEvent.VK_SPACE;
                if (state == ScreenState.TITLE) {
                    // Enter or Space starts the game from the title screen
                    if (confirm) {
                        startGame();
                    }
                    return;
                }
                if (state == ScreenState.GAME_OVER) {
                    // Enter or Space restarts a brand-new game
                    if (confirm) {
                        restartGame();
                    }
                    return;
                }
                if (state == ScreenState.VICTORY) {
                    // Enter or Space advances to the next level, or returns
                    // to the start once the final level has been beaten
                    if (confirm) {
                        handleVictoryConfirm();
                    }
                    return;
                }
                if (e.getKeyCode() == KeyEvent.VK_N) {
                    // N skips ahead to the next level (DECISIONS.md step 7)
                    advanceToNextLevel();
                    return;
                }
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    // Enter uses the apple waiting in the item bar
                    // (DECISIONS.md step 11)
                    activateItem();
                    return;
                }
                Direction dir = toDirection(e.getKeyCode());
                if (dir != null) {
                    player.pressDirection(dir);
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                Direction dir = toDirection(e.getKeyCode());
                if (dir != null) {
                    player.releaseDirection(dir);
                }
            }
        });

        // The Start, Restart, and Skip buttons are drawn in paintComponent;
        // this listener checks clicks against their rectangles.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (state == ScreenState.TITLE && startButton != null
                        && startButton.contains(e.getPoint())) {
                    startGame();
                } else if (state == ScreenState.GAME_OVER
                        && restartButton != null
                        && restartButton.contains(e.getPoint())) {
                    restartGame();
                } else if (state == ScreenState.VICTORY
                        && restartButton != null
                        && restartButton.contains(e.getPoint())) {
                    handleVictoryConfirm();
                } else if (state == ScreenState.PLAYING
                        && skipButton != null
                        && skipButton.contains(e.getPoint())) {
                    advanceToNextLevel();
                } else if (state == ScreenState.PLAYING
                        && itemBarSlot != null
                        && itemBarSlot.contains(e.getPoint())) {
                    // Clicking the item bar uses the stored apple, the
                    // same as pressing Enter (DECISIONS.md step 11)
                    activateItem();
                }
            }
        });

        // Sets a basic timer that advances the game and repaints on a set interval
        new Timer(TICK_MS, e -> {
            if (state == ScreenState.PLAYING) {
                player.update(TICK_MS, grid);
                // Advance the timed power-up effects and push their state
                // into the player and enemies every tick
                powerUps.advanceTime(TICK_MS);
                player.setSpeedActive(powerUps.isSpeedActive());
                bird.setSlowed(powerUps.isSlowActive());
                for (Crow crow : crows) {
                    crow.setSlowed(powerUps.isSlowActive());
                }
                // Enemies sleep until the worm commits to its first step
                // (DECISIONS.md step 6), so the maze is calm while the
                // player gets their bearings.
                if (player.hasMoved()) {
                    bird.update(TICK_MS, grid);
                    // Crows need the worm's cell to decide whether they can
                    // see it, so it is handed to them every tick.
                    for (Crow crow : crows) {
                        crow.update(TICK_MS, grid, player.getCol(),
                                player.getRow());
                    }
                }
                collectAppleUnderPlayer();
                if (apples.isDoorUnlocked() && !grid.isDoorOpen()) {
                    grid.setDoorOpen(true);
                }
                checkBirdCollision();
                checkCrowCollisions();
                checkExitReached();
                if (blinkRemainingMs > 0) {
                    blinkRemainingMs -= TICK_MS;
                }
            }
            // Keep the sprites in sync with the logic's interpolated
            // positions and current animation frames
            playerSprite.setFrameNumber(player.getFrameNumber());
            playerSprite.setPosition(player.getPixelX(grid),
                    player.getPixelY(grid));
            birdSprite.setFrameNumber(bird.getFrameNumber());
            birdSprite.setPosition(bird.getPixelX(grid),
                    bird.getPixelY(grid));
            for (int i = 0; i < crows.size(); i++) {
                Crow crow = crows.get(i);
                crowSprites.get(i).setFrameNumber(crow.getFrameNumber());
                crowSprites.get(i).setPosition(crow.getPixelX(grid),
                        crow.getPixelY(grid));
            }
            repaint();
        }).start();
    }

    /**
     * Leaves the title screen and begins play. Focus returns to the panel
     * so the movement keys work immediately after a mouse click.
     */
    private void startGame() {
        state = ScreenState.PLAYING;
        requestFocusInWindow();
    }

    /**
     * Eats any apple on the worm's cell. Ordinary apples only count toward
     * the door; a glowing power-up apple is stored in the item bar instead
     * of taking effect right away (DECISIONS.md step 11), replacing
     * whatever single apple the bar held before.
     */
    private void collectAppleUnderPlayer() {
        Apple eaten = apples.collectAt(player.getCol(), player.getRow());
        if (eaten != null && eaten.isSpecial()) {
            powerUps.storeItem(eaten.getType());
        }
    }

    /**
     * Uses the apple waiting in the item bar (Enter key or a click on the
     * slot). RED restores a life instantly; GREEN and YELLOW start a
     * 5-second timed effect, replacing any effect already running
     * (SPECS.md Section 7.2). Does nothing when the bar is empty.
     */
    private void activateItem() {
        Apple.AppleType used = powerUps.activate();
        if (used == Apple.AppleType.RED) {
            // Health is instant: the manager holds no timer for it
            player.gainLife();
        }
    }

    /**
     * Watches for the worm crawling into the exit hole while the door is
     * open (SPECS.md Section 2.4): the level is won, so stars are awarded
     * from the apples eaten so far and the victory screen appears. The
     * update loop only runs during PLAYING, so freezing the state also
     * freezes both sprites in place behind the overlay. Any running
     * power-up effect is stripped here so it cannot carry into the next
     * level as a free head start.
     */
    private void checkExitReached() {
        boolean onExit = grid.getCell(player.getCol(), player.getRow())
                == Grid.EXIT;
        if (!onExit || !grid.isDoorOpen()) {
            return;
        }
        victoryStars = apples.getStarsEarned();
        powerUps.reset();
        player.setSpeedActive(false);
        state = ScreenState.VICTORY;
    }

    /**
     * Builds all runtime objects for the level at the given index from its
     * {@link Level} data: a fresh grid, bird, crows, apples, worm, and
     * sprites, with the door locked and the worm carrying over
     * {@link #livesCarry}.
     *
     * @param index zero-based index into {@link #levels}
     */
    private void loadLevel(int index) {
        currentIndex = index;
        Level level = levels.get(index);
        levelNumber = level.getNumber();
        grid = level.buildGrid(frameW, frameH, cellSize);
        int startCol = grid.getSpawnCol();
        int startRow = grid.getSpawnRow();
        player = new Player(startCol, startRow);
        // Carry the current life total into the new level's fresh player
        player.setLives(livesCarry);
        playerSprite = new PixelSprite("Worm-", 5,
                grid.cellCenterX(startCol), grid.cellCenterY(startRow));
        bird = level.buildBird();
        birdSprite = new PixelSprite("White Bird-", 1,
                grid.cellCenterX(bird.getCol()),
                grid.cellCenterY(bird.getRow()));
        // Levels without crows (Level 1) simply produce empty lists.
        crows = level.buildCrows();
        crowSprites = new ArrayList<>();
        for (Crow crow : crows) {
            crowSprites.add(new PixelSprite("Crow-", 1,
                    grid.cellCenterX(crow.getCol()),
                    grid.cellCenterY(crow.getRow())));
        }
        apples = level.buildApples();
        // A brand-new level starts with an empty item bar and no status
        // effects (player request: nothing persists across levels)
        powerUps = new PowerUpManager();
        itemBarSlot = null;
        blinkRemainingMs = 0;
        // Rebuild the sprite list so it references this level's objects
        sprites = new ArrayList<>();
        sprites.add(playerSprite);
        sprites.add(birdSprite);
        sprites.addAll(crowSprites);
    }

    /**
     * True when the loaded level is the final one in the list.
     *
     * @return true if there is no next level to advance to
     */
    private boolean isLastLevel() {
        return currentIndex >= levels.size() - 1;
    }

    /**
     * Moves from a cleared level to the next one, preserving the lives the
     * worm still has (DECISIONS.md step 7). Used by the Skip button, the N
     * key, and the victory screen when more levels remain. Does nothing on
     * the final level.
     */
    private void advanceToNextLevel() {
        if (isLastLevel()) {
            return;
        }
        livesCarry = player.getLives();
        loadLevel(currentIndex + 1);
        state = ScreenState.PLAYING;
        requestFocusInWindow();
    }

    /**
     * Handles confirming the victory screen (Enter/Space or the button):
     * advance to the next level, or — on the final level — start a brand-new
     * game from Level 1.
     */
    private void handleVictoryConfirm() {
        if (isLastLevel()) {
            restartGame();
        } else {
            advanceToNextLevel();
        }
    }

    /**
     * Handles the White Bird catching the worm (SPECS.md Sections 2.5 and
     * 4.5): lose one life, respawn at the start, and send the bird back to
     * its own spawn cell so it never camps the respawn spot (this also
     * satisfies the SPECS.md anti-trap rule). The worm blinks during its
     * invulnerability. If lives reach zero, show the lose screen instead.
     */
    private void checkBirdCollision() {
        boolean sameCell = bird.getCol() == player.getCol()
                && bird.getRow() == player.getRow();
        if (!sameCell || player.isInvulnerable()) {
            return;
        }
        player.loseLife();
        // The worm was caught: the bird always returns home to its spawn
        // cell while the worm respawns at the entrance.
        bird.resetToSpawn();
        if (player.getLives() <= 0) {
            // Last life gone: the lose screen replaces normal play
            state = ScreenState.GAME_OVER;
            loseMessage = ENCOURAGEMENTS[random.nextInt(ENCOURAGEMENTS.length)];
            return;
        }
        blinkRemainingMs = Player.INVULNERABLE_MS;
    }

    /**
     * Watches for any Crow catching the worm (SPECS.md Sections 2.5 and 4.5):
     * the first crow that shares the worm's cell while the worm is vulnerable
     * costs one life. The worm respawns at the entrance and every crow — the
     * one that struck included — is sent home with its hunt cancelled, which
     * also satisfies the SPECS.md anti-trap rule (no enemy within 2 cells of
     * the spawn after a respawn). If lives reach zero, show the lose screen.
     */
    private void checkCrowCollisions() {
        for (Crow crow : crows) {
            boolean sameCell = crow.getCol() == player.getCol()
                    && crow.getRow() == player.getRow();
            if (!sameCell || player.isInvulnerable()) {
                continue;
            }
            player.loseLife();
            // Send every crow home and cancel all hunts so none of them is
            // still charging at the respawning worm.
            for (Crow other : crows) {
                other.resetToSpawn();
            }
            if (player.getLives() <= 0) {
                state = ScreenState.GAME_OVER;
                loseMessage = ENCOURAGEMENTS[random
                        .nextInt(ENCOURAGEMENTS.length)];
                return;
            }
            blinkRemainingMs = Player.INVULNERABLE_MS;
            return;  // one hit per tick is enough
        }
    }

    /**
     * Full reset for a brand-new game (after the lose screen, or once the
     * final level has been beaten; SPECS.md Section 3.2): the worm returns to
     * Level 1 with a fresh set of lives and every level object is rebuilt
     * from scratch.
     */
    private void restartGame() {
        livesCarry = Player.MAX_LIVES;
        loadLevel(0);
        state = ScreenState.PLAYING;
        // Hand focus back to the panel so the keys keep working after a click
        requestFocusInWindow();
    }

    /**
     * Converts a key code into a movement direction, supporting both the
     * arrow keys and WASD (SPECS.md Section 3.4).
     *
     * @param keyCode the code from a KeyEvent
     * @return the matching direction, or null if the key is not a movement key
     */
    private Direction toDirection(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:
                return Direction.UP;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                return Direction.DOWN;
            case KeyEvent.VK_LEFT:
            case KeyEvent.VK_A:
                return Direction.LEFT;
            case KeyEvent.VK_RIGHT:
            case KeyEvent.VK_D:
                return Direction.RIGHT;
            default:
                return null;
        }
    }

    // Method to add sprites to the game panel
    public void addSprite(Sprite s) {
        this.sprites.add(s);
    }

    // Method that loops through all sprites and draws them every time repaint is called by the timer
    protected void paintComponent(Graphics g) {
        // This super call is required!
        super.paintComponent(g);
        if (state == ScreenState.TITLE) {
            drawTitleScreen((Graphics2D) g);
            return;
        }
        // Draw the dirt ground first, then the apples, sprites, and HUD
        grid.draw((Graphics2D) g);
        drawApples((Graphics2D) g);
        // The bird walks the maze above the ground but below the worm
        birdSprite.draw((Graphics2D) g, birdSprite.getX(),
                birdSprite.getY(), getWidth(), getHeight());
        // Then the crows, in their level order, under the worm
        for (PixelSprite crowSprite : crowSprites) {
            crowSprite.draw((Graphics2D) g, crowSprite.getX(),
                    crowSprite.getY(), getWidth(), getHeight());
        }
        // Draw the worm last so it stays on top of everything else.
        // Right after being caught it blinks (SPECS.md Section 2.5): skip
        // drawing it on alternating slices of the invulnerability window.
        boolean blinkOff = blinkRemainingMs > 0
                && (blinkRemainingMs / 150) % 2 == 0;
        if (!blinkOff) {
            playerSprite.draw((Graphics2D) g, playerSprite.getX(),
                    playerSprite.getY(), getWidth(), getHeight());
        }
        drawHud(g);
        if (state == ScreenState.GAME_OVER) {
            drawLoseScreen(g);
        } else if (state == ScreenState.VICTORY) {
            drawVictoryScreen(g);
        }
    }

    /**
     * Draws the title screen: a garden scene (sky, sun, clouds, grass,
     * dirt) with the worm and bird posed on it, a hanging wooden sign
     * carrying the game name, a paper panel explaining the goal, the
     * controls, and the three apple effects, and a Start button.
     *
     * @param g graphics context
     */
    private void drawTitleScreen(Graphics2D g) {
        int w = getWidth();
        int h = getHeight();
        // Horizon where the sky meets the grass strip
        int grassTop = (int) (h * 0.62);
        int dirtTop = grassTop + 26;

        // Sky: light blue deepening toward the top
        g.setPaint(new GradientPaint(0, grassTop, SKY_BOTTOM, 0, 0, SKY_TOP));
        g.fillRect(0, 0, w, grassTop);
        // Grass strip, then dirt below it: the worm's home
        g.setPaint(new GradientPaint(0, grassTop, TITLE_GRASS_TOP, 0, dirtTop,
                TITLE_GRASS_BOTTOM));
        g.fillRect(0, grassTop, w, dirtTop - grassTop);
        g.setColor(TITLE_DIRT);
        g.fillRect(0, dirtTop, w, h - dirtTop);
        // A few darker dirt clods for texture (fixed positions, not random,
        // so the title looks identical every launch)
        g.setColor(TITLE_DIRT_DARK);
        int[][] clods = {{40, 470}, {150, 545}, {300, 500}, {470, 555},
                         {600, 480}, {700, 535}, {760, 470}, {60, 585}};
        for (int[] clod : clods) {
            g.fillOval(clod[0], clod[1], 22, 9);
        }

        // Sun with a soft glow, and two drifting clouds
        g.setColor(SUN_GLOW);
        g.fillOval(w - 116, 24, 112, 112);
        g.setColor(SUN_COLOR);
        g.fillOval(w - 92, 48, 64, 64);
        drawCloud(g, 110, 70);
        drawCloud(g, 420, 44);

        // Hanging wooden sign with the game's name (two lines)
        drawSignBoard(g, w / 2 - 270, 96, 540, 132);
        g.setColor(SIGN_TEXT);
        g.setFont(new Font("Serif", Font.BOLD, 36));
        drawCentered(g, "The Worm's Great", w / 2, 152);
        drawCentered(g, "Journey for Food", w / 2, 196);

        // Paper panel: goal, controls, and the apple legend
        int panelY = 254;
        g.setColor(PAPER);
        g.fillRoundRect(w / 2 - 250, panelY, 500, 150, 18, 18);
        g.setColor(SIGN_WOOD_DARK);
        g.drawRoundRect(w / 2 - 250, panelY, 500, 150, 18, 18);
        g.setColor(INK);
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        drawCentered(g, "Gather apples to unlock the exit door —",
                w / 2, panelY + 26);
        drawCentered(g, "but watch out for the roaming White Bird!",
                w / 2, panelY + 46);
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        drawCentered(g, "Move with Arrow Keys or WASD",
                w / 2, panelY + 72);

        // Apple legend: one icon per type with its (future) effect label.
        // Each legend apple carries a soft glowing halo so it reads as a
        // special power-up fruit, unlike the plain apples inside the maze.
        int legendY = panelY + 104;
        drawGlowingApple(g, w / 2 - 160, legendY, 11, Apple.AppleType.RED);
        drawGlowingApple(g, w / 2, legendY, 11, Apple.AppleType.GREEN);
        drawGlowingApple(g, w / 2 + 160, legendY, 11, Apple.AppleType.YELLOW);
        // The labels under the apples are drawn in plain black
        g.setColor(Color.BLACK);
        g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        drawCentered(g, "Health", w / 2 - 160, legendY + 26);
        drawCentered(g, "Speed", w / 2, legendY + 26);
        drawCentered(g, "Slow birds", w / 2 + 160, legendY + 26);

        // The worm and the bird posed on the dirt, with a glowing health apple
        playerSprite.draw((Graphics2D) g, w / 2 - 190, dirtTop + 46, w, h);
        drawGlowingApple(g, w / 2, dirtTop + 44, 17, Apple.AppleType.RED);
        birdSprite.draw((Graphics2D) g, w / 2 + 190, dirtTop + 46, w, h);

        // Start button: rounded, brighter when hovered
        int btnW = 220;
        int btnH = 56;
        startButton = new Rectangle(w / 2 - btnW / 2, dirtTop + 76, btnW, btnH);
        boolean hovered = isHovered(startButton);
        g.setColor(hovered ? new Color(110, 190, 90) : new Color(86, 158, 70));
        g.fillRoundRect(startButton.x, startButton.y, btnW, btnH, 18, 18);
        g.setColor(new Color(40, 80, 32));
        g.drawRoundRect(startButton.x, startButton.y, btnW, btnH, 18, 18);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 26));
        drawCentered(g, "Start", w / 2, startButton.y + 37);

        g.setColor(new Color(240, 232, 214));
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        drawCentered(g, "(or press Enter)", w / 2, startButton.y + btnH + 22);
    }

    /**
     * Draws one fluffy three-lobe cloud anchored at (x, y).
     *
     * @param g graphics context
     * @param x left edge of the cloud
     * @param y top edge of the cloud
     */
    private void drawCloud(Graphics g, int x, int y) {
        g.setColor(CLOUD);
        g.fillOval(x, y, 64, 36);
        g.fillOval(x + 36, y + 8, 56, 30);
        g.fillOval(x - 26, y + 12, 50, 26);
    }

    /**
     * Draws the hanging wooden sign used by the title screen: two posts,
     * a planked board with a darker frame, and small "nail" dots.
     *
     * @param g graphics context
     * @param x left edge of the board
     * @param y top edge of the board
     * @param width board width
     * @param height board height
     */
    private void drawSignBoard(Graphics g, int x, int y, int width,
                               int height) {
        // Posts sunk into the ground behind the board
        g.setColor(SIGN_WOOD_DARK);
        g.fillRect(x + 24, y + height, 14, 60);
        g.fillRect(x + width - 38, y + height, 14, 60);
        // Board with vertical plank seams
        g.setColor(SIGN_WOOD);
        g.fillRoundRect(x, y, width, height, 14, 14);
        g.setColor(SIGN_WOOD_DARK);
        int plank = width / 6;
        for (int px = x + plank; px < x + width - 6; px += plank) {
            g.fillRect(px, y + 6, 2, height - 12);
        }
        g.drawRoundRect(x, y, width, height, 14, 14);
        // Iron nails in the corners
        g.setColor(new Color(60, 60, 66));
        int[][] nails = {{x + 12, y + 12}, {x + width - 18, y + 12},
                         {x + 12, y + height - 18},
                         {x + width - 18, y + height - 18}};
        for (int[] nail : nails) {
            g.fillOval(nail[0], nail[1], 6, 6);
        }
    }

    /**
     * Draws every apple the worm has not eaten yet, each as a colored
     * circle with a stem and leaf (SPECS.md Section 7.1) so only the
     * color tells the types apart at a glance.
     *
     * @param g graphics context
     */
    private void drawApples(Graphics2D g) {
        for (Apple apple : apples.getApples()) {
            if (apple.isCollected()) {
                continue;
            }
            int cx = grid.cellCenterX(apple.getCol());
            int cy = grid.cellCenterY(apple.getRow()) + 6;
            int r = grid.getCellSize() / 5;
            if (apple.isSpecial()) {
                // The glowing style from the title screen marks these as
                // the power-up fruits that fill the item bar
                drawGlowingApple(g, cx, cy, r, apple.getType());
            } else {
                drawApple(g, cx, cy, r, apple.getType());
            }
        }
    }

    /**
     * Draws one apple icon: a colored circle with a brown stem and a
     * small green leaf, centered at (cx, cy) with the given radius.
     *
     * @param g graphics context
     * @param cx center x of the apple body
     * @param cy center y of the apple body
     * @param r radius of the apple body
     * @param type the apple's kind, which picks the body color
     */
    private void drawApple(Graphics2D g, int cx, int cy, int r,
                           Apple.AppleType type) {
        if (type == Apple.AppleType.GREEN) {
            g.setColor(APPLE_GREEN);
        } else if (type == Apple.AppleType.YELLOW) {
            g.setColor(APPLE_YELLOW);
        } else {
            g.setColor(APPLE_RED);
        }
        g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
        // Stem rising from the top dip, then the leaf leaning right
        g.setColor(APPLE_STEM);
        g.fillRect(cx - 1, cy - r - r / 3, 3, r / 2 + 2);
        g.setColor(APPLE_LEAF);
        g.fillOval(cx + 1, cy - r - r / 3, r * 2 / 3 + 2, r / 3 + 2);
        // Tiny highlight so the fruit looks round
        g.setColor(new Color(255, 255, 255, 110));
        g.fillOval(cx - r / 2, cy - r / 2, r / 3, r / 3);
    }

    /**
     * Draws one of the glowing legend/power-up apples used on the title
     * screen. It shares the apple shape (body, stem, leaf, highlight) with the
     * ordinary apples but is tinted a brighter shade and wrapped in a soft
     * halo of a matching color, so each one clearly reads as a special
     * power-up fruit rather than a plain apple from the maze. The halo, body,
     * and highlight colors are chosen to match the apple's type.
     *
     * @param g    graphics context
     * @param cx   center x of the apple body
     * @param cy   center y of the apple body
     * @param r    radius of the apple body
     * @param type the apple's kind, which picks the glow/body/shine colors
     */
    private void drawGlowingApple(Graphics2D g, int cx, int cy, int r,
                                  Apple.AppleType type) {
        Color glow;
        Color body;
        Color shine;
        if (type == Apple.AppleType.GREEN) {
            glow = APPLE_GREEN_GLOW;
            body = APPLE_GREEN;
            shine = APPLE_GREEN_SHINE;
        } else if (type == Apple.AppleType.YELLOW) {
            glow = APPLE_YELLOW_GLOW;
            body = APPLE_YELLOW;
            shine = APPLE_YELLOW_SHINE;
        } else {
            // Health apple: a pinkish red so it stands out from plain red
            glow = APPLE_HEALTH_GLOW;
            body = APPLE_HEALTH_RED;
            shine = APPLE_HEALTH_SHINE;
        }
        // Soft glowing halo behind the fruit marks it as a special one
        g.setColor(glow);
        g.fillOval(cx - r - r / 2, cy - r - r / 2, 2 * r + r, 2 * r + r);
        // Colored body
        g.setColor(body);
        g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
        // Same stem and leaf as the other apples so the family reads alike
        g.setColor(APPLE_STEM);
        g.fillRect(cx - 1, cy - r - r / 3, 3, r / 2 + 2);
        g.setColor(APPLE_LEAF);
        g.fillOval(cx + 1, cy - r - r / 3, r * 2 / 3 + 2, r / 3 + 2);
        // Bigger, warmer highlight so the fruit looks shiny and magical
        g.setColor(shine);
        g.fillOval(cx - r / 2, cy - r / 2, r / 2, r / 2);
    }

    /**
     * Draws the gameplay HUD: heart icons for the worm's remaining lives,
     * a live apple icon with the collected/required count, the current
     * level number, and — directly under the hearts — a small wooden sign
     * telling the player how many more apples unlock the door (SPECS.md
     * Sections 1 and 8.1).
     *
     * @param g graphics context
     */
    private void drawHud(Graphics g) {
        int w = getWidth();
        // Translucent bar across the top keeps text readable over any tile
        g.setColor(HUD_BAR);
        g.fillRect(0, 0, w, 40);

        // Lives as hearts: filled for remaining, dark for lost
        for (int i = 0; i < Player.MAX_LIVES; i++) {
            drawHeart(g, 16 + i * 30, 8, 22,
                    i < player.getLives() ? HEART : HEART_EMPTY);
        }

        // Apple counter: one red apple icon plus "collected / required"
        drawApple((Graphics2D) g, 150, 21, 9, Apple.AppleType.RED);
        g.setColor(new Color(245, 235, 220));
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString(apples.getCollected() + " / " + apples.getRequired(),
                168, 27);

        // Level number on the right of the bar, shifted left to make room
        // for the Skip button
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        String levelLabel = "Level " + levelNumber;
        boolean canSkip = !isLastLevel();
        int skipW = 78;
        int skipH = 28;
        int skipX = w - 8 - skipW;
        int labelX = (canSkip ? skipX - 12 : w - 10)
                - g.getFontMetrics().stringWidth(levelLabel);
        g.drawString(levelLabel, labelX, 27);

        // Skip button (DECISIONS.md step 7): a top-right HUD button shown
        // during play whenever there is a next level to skip to.
        skipButton = null;
        if (state == ScreenState.PLAYING && canSkip) {
            skipButton = new Rectangle(skipX, 6, skipW, skipH);
            boolean hov = isHovered(skipButton);
            g.setColor(hov ? new Color(206, 128, 74)
                    : new Color(170, 104, 56));
            g.fillRoundRect(skipButton.x, skipButton.y, skipW, skipH, 12, 12);
            g.setColor(new Color(96, 56, 28));
            g.drawRoundRect(skipButton.x, skipButton.y, skipW, skipH, 12, 12);
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.BOLD, 15));
            drawCentered(g, "Skip", skipButton.x + skipW / 2,
                    skipButton.y + 19);
        }

        // Wooden sign under the hearts with the door requirement status
        String message = apples.applesStillNeeded() > 0
                ? "Get " + apples.applesStillNeeded()
                        + " more apple(s) to open the door!"
                : "Door open! Crawl into the glowing exit.";
        int signW = 320;
        int signH = 30;
        g.setColor(SIGN_WOOD);
        g.fillRoundRect(10, 46, signW, signH, 10, 10);
        g.setColor(SIGN_WOOD_DARK);
        g.drawRoundRect(10, 46, signW, signH, 10, 10);
        g.setColor(SIGN_TEXT);
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.drawString(message, 22, 66);

        drawItemBar(g);
        drawActiveEffect(g);
    }

    /**
     * Draws the item bar: a single wooden slot in the bottom-left corner
     * that shows the glowing power-up apple waiting to be used
     * (DECISIONS.md step 11). Hovering it highlights the slot; clicking
     * (or pressing Enter) activates the stored apple.
     *
     * @param g graphics context
     */
    private void drawItemBar(Graphics g) {
        int h = getHeight();
        int slot = 56;
        // Recomputed every paint so the click target follows the slot
        itemBarSlot = (state == ScreenState.PLAYING)
                ? new Rectangle(14, h - slot - 14, slot, slot) : null;
        if (itemBarSlot == null) {
            return;
        }
        boolean hov = isHovered(itemBarSlot);
        // Wooden frame with a darker inner well
        g.setColor(hov ? new Color(180, 126, 74) : SIGN_WOOD);
        g.fillRoundRect(itemBarSlot.x, itemBarSlot.y, slot, slot, 12, 12);
        g.setColor(SIGN_WOOD_DARK);
        g.drawRoundRect(itemBarSlot.x, itemBarSlot.y, slot, slot, 12, 12);
        g.setColor(new Color(60, 42, 24));
        g.fillRoundRect(itemBarSlot.x + 5, itemBarSlot.y + 5,
                slot - 10, slot - 10, 8, 8);
        if (powerUps.hasItem()) {
            drawGlowingApple((Graphics2D) g, itemBarSlot.x + slot / 2,
                    itemBarSlot.y + slot / 2 + 2, 13,
                    powerUps.getStoredItem());
        }
        // Hint text above the slot
        g.setColor(new Color(240, 232, 214));
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        g.drawString("Item (Enter/click)", itemBarSlot.x + 2,
                itemBarSlot.y - 8);
    }

    /**
     * Shows the currently active timed effect with its remaining seconds
     * (SPECS.md Section 7.3), in a small panel right of the item bar.
     *
     * @param g graphics context
     */
    private void drawActiveEffect(Graphics g) {
        if (!powerUps.isSpeedActive() && !powerUps.isSlowActive()) {
            return;
        }
        boolean speed = powerUps.isSpeedActive();
        String label = (speed ? "Speed" : "Slow birds") + " "
                + (powerUps.getEffectRemainingMs() / 1000 + 1) + "s";
        int h = getHeight();
        int x = 80;
        int y = h - 44;
        g.setColor(HUD_BAR);
        g.fillRoundRect(x, y, 130, 28, 10, 10);
        // Small glowing apple of the effect's color as its icon
        drawGlowingApple((Graphics2D) g, x + 18, y + 14, 8,
                speed ? Apple.AppleType.GREEN : Apple.AppleType.YELLOW);
        g.setColor(new Color(245, 235, 220));
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.drawString(label, x + 34, y + 19);
    }

    /**
     * Draws a simple heart icon inside the box at (x, y) with the given
     * size: two round lobes on top of a downward triangle.
     *
     * @param g graphics context
     * @param x left edge of the heart's bounding box
     * @param y top edge of the heart's bounding box
     * @param size width and height of the bounding box
     * @param color the heart's fill color
     */
    private void drawHeart(Graphics g, int x, int y, int size, Color color) {
        int lobe = size / 2;
        g.setColor(color);
        g.fillOval(x, y, lobe, lobe);
        g.fillOval(x + size / 2, y, lobe, lobe);
        int[] xs = {x, x + size, x + size / 2};
        int[] ys = {y + lobe / 2 + 1, y + lobe / 2 + 1, y + size};
        g.fillPolygon(xs, ys, 3);
    }

    /**
     * Draws the lose screen: a translucent dark overlay over the maze, a
     * random encouraging message, and the Restart button.
     *
     * @param g graphics context
     */
    private void drawLoseScreen(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        // Dim the whole playfield behind the message
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(255, 210, 120));
        g.setFont(new Font("SansSerif", Font.BOLD, 40));
        drawCentered(g, "GAME OVER", w / 2, h / 2 - 70);

        g.setColor(new Color(245, 235, 220));
        g.setFont(new Font("SansSerif", Font.PLAIN, 20));
        drawCentered(g, loseMessage, w / 2, h / 2 - 20);

        // Restart button: rounded rectangle, brighter when hovered
        int btnW = 180;
        int btnH = 50;
        restartButton = new Rectangle(w / 2 - btnW / 2, h / 2 + 30,
                btnW, btnH);
        boolean hovered = isHovered(restartButton);
        g.setColor(hovered ? new Color(110, 190, 90) : new Color(86, 158, 70));
        g.fillRoundRect(restartButton.x, restartButton.y, btnW, btnH, 16, 16);
        g.setColor(new Color(40, 80, 32));
        g.drawRoundRect(restartButton.x, restartButton.y, btnW, btnH, 16, 16);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        drawCentered(g, "Restart", w / 2, restartButton.y + 33);

        g.setColor(new Color(200, 200, 190));
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        drawCentered(g, "(or press Enter)", w / 2, restartButton.y + btnH + 24);
    }

    /**
     * Draws the victory screen: the same dark overlay style as the lose
     * screen, but celebrating the cleared level with three stars — filled
     * gold for every star earned from the apples collected before
     * entering the exit (SPECS.md Section 8.2) — and a Restart button
     * that replays this level with the lives held at level entry.
     *
     * @param g graphics context
     */
    private void drawVictoryScreen(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        // Dim the whole playfield behind the message (same as the lose screen)
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(120, 235, 140));
        g.setFont(new Font("SansSerif", Font.BOLD, 40));
        drawCentered(g, isLastLevel() ? "YOU WIN!" : "LEVEL COMPLETE!",
                w / 2, h / 2 - 110);

        // Three stars in a row, centered: filled for earned, dim otherwise.
        // The middle star sits slightly higher and larger, like the classic
        // level-complete rating display.
        int starSize = 52;
        int gap = 26;
        int midY = h / 2 - 40;
        // Star positions are centers: the outer two sit one star+gap to the
        // left/right of the middle one, so the left center is the middle
        // (w/2) shifted back by one spacing
        int leftX = w / 2 - starSize - gap;
        drawStar((Graphics2D) g, leftX, midY + 10, starSize,
                victoryStars >= 1);
        drawStar((Graphics2D) g, leftX + starSize + gap, midY - 4,
                starSize + 12, victoryStars >= 2);
        drawStar((Graphics2D) g, leftX + 2 * (starSize + gap), midY + 10,
                starSize, victoryStars >= 3);

        g.setColor(new Color(245, 235, 220));
        g.setFont(new Font("SansSerif", Font.PLAIN, 20));
        drawCentered(g, "You earned " + victoryStars + " star"
                + (victoryStars == 1 ? "" : "s") + " with "
                + apples.getCollected() + " apples!", w / 2, h / 2 + 26);

        // Restart button: same look as the lose screen's, replays this level
        int btnW = 180;
        int btnH = 50;
        restartButton = new Rectangle(w / 2 - btnW / 2, h / 2 + 56,
                btnW, btnH);
        boolean hovered = isHovered(restartButton);
        g.setColor(hovered ? new Color(110, 190, 90) : new Color(86, 158, 70));
        g.fillRoundRect(restartButton.x, restartButton.y, btnW, btnH, 16, 16);
        g.setColor(new Color(40, 80, 32));
        g.drawRoundRect(restartButton.x, restartButton.y, btnW, btnH, 16, 16);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        drawCentered(g, isLastLevel() ? "Play Again" : "Next Level",
                w / 2, restartButton.y + 33);

        g.setColor(new Color(200, 200, 190));
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        drawCentered(g, "(or press Enter)", w / 2,
                restartButton.y + btnH + 24);
    }

    /**
     * Draws one five-pointed star centered at (cx, cy). The classic star
     * polygon alternates between an outer and an inner radius around the
     * center at ten evenly spaced angles, starting at the top.
     *
     * @param g graphics context
     * @param cx center x of the star
     * @param cy center y of the star
     * @param size full width/height of the star's bounding box
     * @param filled true for an earned gold star, false for a dim one
     */
    private void drawStar(Graphics2D g, int cx, int cy, int size,
                          boolean filled) {
        double outer = size / 2.0;
        double inner = outer * 0.42;
        int[] xs = new int[10];
        int[] ys = new int[10];
        for (int i = 0; i < 10; i++) {
            // Even points are the five tips, odd points the five valleys;
            // -Math.PI / 2 starts the first tip pointing straight up
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            double r = (i % 2 == 0) ? outer : inner;
            xs[i] = (int) Math.round(cx + r * Math.cos(angle));
            ys[i] = (int) Math.round(cy + r * Math.sin(angle));
        }
        g.setColor(filled ? STAR_GOLD : STAR_EMPTY);
        g.fillPolygon(xs, ys, 10);
        g.setColor(filled ? STAR_GOLD_EDGE : STAR_EMPTY_EDGE);
        g.drawPolygon(xs, ys, 10);
    }

    /**
     * Null-safe mouse hover check: getMousePosition() is null whenever the
     * pointer is not inside this panel, and contains(null) would crash.
     *
     * @param button the button rectangle to test
     * @return true if the mouse is currently over the button
     */
    private boolean isHovered(Rectangle button) {
        Point mouse = getMousePosition();
        return mouse != null && button.contains(mouse);
    }

    /**
     * Helper that draws one line of text horizontally centered on (cx, cy).
     *
     * @param g graphics context
     * @param text the line to draw
     * @param cx center x
     * @param cy baseline y
     */
    private void drawCentered(Graphics g, String text, int cx, int cy) {
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(text) / 2;
        g.drawString(text, x, cy);
    }

}
