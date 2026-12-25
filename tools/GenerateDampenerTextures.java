import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Paints the Dampened effect's icon: a broken ring crossed out, the null sign, in DampenerArt's shadow, hum and core. The
 * pylon itself is drawn by tools/generate-machines.py and the Range Upgrade by tools/generate-item-icons.py.
 *
 * <pre>java tools/GenerateDampenerTextures.java</pre>
 */
public final class GenerateDampenerTextures {
    private static final String ROOT = "src/main/resources/assets/heroesevolved/textures/";
    private static final int SHADOW = 0x1E242B, HUM = 0xBFE3DC, CORE = 0xF0F6F4;

    public static void main(String[] args) throws IOException {
        write(icon(), "mob_effect/dampened.png");
    }

    /** The null sign, 18 pixels: a broken ring with a slash across it, outlined so it reads on any background. */
    private static BufferedImage icon() {
        BufferedImage image = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
        double c = 8.5;
        for (int y = 0; y < 18; y++)
            for (int x = 0; x < 18; x++) {
                double r = Math.hypot(x - c, y - c), angle = Math.toDegrees(Math.atan2(y - c, x - c));
                double slash = Math.abs((x - c) + (y - c)) / Math.sqrt(2);
                boolean gap = Math.abs(((angle + 360) % 120) - 60) < 10;
                boolean ring = Math.abs(r - 6) < 1.1 && !gap, line = slash < 1.0 && r < 8;
                boolean edge = Math.abs(r - 6) < 2 && !gap || slash < 2 && r < 8.6;
                if (ring || line) image.setRGB(x, y, 0xFF000000 | (line ? CORE : HUM));
                else if (edge) image.setRGB(x, y, 0xFF000000 | SHADOW);
            }
        return image;
    }

    private static void write(BufferedImage image, String path) throws IOException {
        File file = new File(ROOT + path);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println("Wrote " + file + " (" + image.getWidth() + "x" + image.getHeight() + ")");
    }
}
