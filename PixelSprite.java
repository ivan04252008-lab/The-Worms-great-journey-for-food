import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * PixelSprite class
 * A sprite that draws one of several PNG frames. Images are read from disk
 * lazily and kept in a small cache so swapping frames every animation tick
 * does not re-read the file over and over.
 *
 * <p>The constructor takes a filename <em>prefix</em> (for example
 * {@code "Worm-"}) and the sprite builds the full name by appending the frame
 * number plus the {@code "png.png"} suffix used on disk (see SPECS.md
 * assumption A-1). Call {@link #setFrameNumber(int)} each tick to switch
 * frames.</p>
 *
 * @author Ivan Yang
 * @version December 12, 2026
 */
class PixelSprite implements Sprite {

    // The sprite art is 32x32 pixels. Drawing it at 2x fills one 64-pixel
    // grid cell exactly, so sprites are clearly visible and stay crisp
    // (64 is a whole multiple of 32, so nearest-neighbor scaling is clean).
    private static final int SCALE = 2;
    // On disk the files have the double extension (e.g. "Worm-1.png.png");
    // keeping the suffix here means callers can pass the short logical name.
    private static final String FILE_SUFFIX = "png.png";

    // x y coordinate of the CENTER of the sprite
    private double x;
    private double y;
    // Filename prefix that, with a frame number, identifies the current frame
    private final String filenamePrefix;
    // Currently displayed frame, used to compose the filename
    private int frameNumber;
    // Cache so we don't re-read the same PNG every animation tick
    private final Map<Integer, BufferedImage> imageCache;
    // Convenience reference to the most recent image, refreshed in draw()
    private BufferedImage image;

    /**
     * PixelSprite constructor (legacy single-frame form).
     * Reads the given file once and uses it forever at the supplied center.
     *
     * @param filename image file to load
     * @param x initial center x
     * @param y initial center y
     */
    public PixelSprite(String filename, int x, int y) {
        this.x = x;
        this.y = y;
        this.filenamePrefix = null;
        this.frameNumber = 0;
        this.imageCache = new HashMap<>();
        try {
            image = ImageIO.read(new File(filename));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * PixelSprite constructor (multi-frame form).
     *
     * @param prefix logical filename prefix, e.g. "Worm-"; the actual file is
     *               {@code prefix + frameNumber + ".png.png"}
     * @param initialFrame the frame to display first
     * @param x initial center x
     * @param y initial center y
     */
    public PixelSprite(String prefix, int initialFrame, double x, double y) {
        this.x = x;
        this.y = y;
        this.filenamePrefix = prefix;
        this.frameNumber = initialFrame;
        this.imageCache = new HashMap<>();
        this.image = loadFrame(initialFrame);
    }

    /**
     * Switch the sprite to a different frame number.
     * If that frame has been drawn before, the cached image is reused; if not,
     * the file is read once and stored.
     *
     * @param n frame number to display
     */
    public void setFrameNumber(int n) {
        if (filenamePrefix == null || n == frameNumber) {
            return;
        }
        frameNumber = n;
        image = loadFrame(n);
    }

    /**
     * Loads the image for the given frame, using the cache when possible.
     *
     * @param n frame number
     * @return the BufferedImage for the frame, or null if loading failed
     */
    private BufferedImage loadFrame(int n) {
        BufferedImage cached = imageCache.get(n);
        if (cached != null) {
            return cached;
        }
        String name = filenamePrefix + n + "." + FILE_SUFFIX;
        try {
            BufferedImage img = ImageIO.read(new File(name));
            if (img != null) {
                imageCache.put(n, img);
            }
            return img;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Updates the sprite's pixel position. Called from {@link #draw} so the
     * caller can pass the (interpolated) center each tick.
     *
     * @param x new center x
     * @param y new center y
     */
    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
    }

    /*
     * Overrides interface draw method
     * Draws the sprite centered on its (x, y) position, scaled up so it
     * fills one grid cell and is clearly visible to the player.
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        // update center position
        this.x = xx;
        this.y = yy;

        if (image == null) {
            return;
        }
        // Draw scaled (nearest-neighbor) with (x, y) as the sprite center
        int drawW = image.getWidth() * SCALE;
        int drawH = image.getHeight() * SCALE;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(image, (int) x - drawW / 2, (int) y - drawH / 2,
                drawW, drawH, null);
    }

    // Method to get x value for draw
    @Override
    public double getX() {
        return this.x;
    }

    // Method to get y value for draw
    @Override
    public double getY() {
        return this.y;
    }
}
