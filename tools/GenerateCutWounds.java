import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

/**
 * Paints the wounds Sylar's last cut leaves (client/hole/WoundLayer): the blade's pieces in whoever held it, with blood
 * round each. One 64 by 64 sheet of regions the layer reads by pixel:
 * <ul>
 *   <li>three splats of blood (0,0 to 32,32; 32,0 to 64,32; 32,48 to 64,64): dark at the heart, a wet highlight, ragged
 *       drops at the edge, fading out;</li>
 *   <li>a run of blood (0,32 to 16,64): a thin trickle that narrows and ends in a drop;</li>
 *   <li>a steel face (32,32 to 48,48): the blade's side, brushed, a bright edge, flecks of blood;</li>
 *   <li>a broken end (48,32 to 64,48): the torn steel where it snapped, jagged and pale.</li>
 * </ul>
 * Fixed seed, so it draws the same each time.
 *
 * <pre>java tools/GenerateCutWounds.java</pre>
 */
public final class GenerateCutWounds {
    private static final String OUT = "src/main/resources/assets/heroesevolved/textures/entity/cut_wounds.png";
    private static final int HEART = 0x3A0505, BLOOD = 0x6E0B0B, FRESH = 0x9A1410, WET = 0xD8504A;
    private static final int STEEL_DARK = 0x7C8490, STEEL = 0xB4BCC8, STEEL_LIGHT = 0xE6ECF4;

    public static void main(String[] args) throws IOException {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(1731);
        splat(img, 0, 0, 32, random, 6);
        splat(img, 32, 0, 32, random, 4);
        splat(img, 32, 48, 16, random, 3);
        run(img, 0, 32, 16, 32, random);
        steel(img, 32, 32, 16, random);
        broken(img, 48, 32, 16, random);
        ImageIO.write(img, "png", new File(OUT));
        System.out.println("Wrote " + OUT);
    }

    /** A splat in the square at (x0, y0) of side {@code size}: a ragged blot with {@code drops} drops flung round it. */
    private static void splat(BufferedImage img, int x0, int y0, int size, Random random, int drops) {
        double c = size / 2.0, r = size * .3;
        double[] lobe = new double[12];
        for (int i = 0; i < lobe.length; i++) lobe[i] = .75 + .45 * random.nextDouble();
        double[][] drop = new double[drops][3];
        for (int i = 0; i < drops; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = r * (1.15 + .45 * random.nextDouble());
            drop[i] = new double[] {c + Math.cos(a) * d, c + Math.sin(a) * d, size * (.035 + .04 * random.nextDouble())};
        }
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                double dx = x + .5 - c, dy = y + .5 - c, d = Math.hypot(dx, dy);
                double a = Math.atan2(dy, dx) / (Math.PI * 2) * lobe.length;
                int i0 = Math.floorMod((int) Math.floor(a), lobe.length), i1 = (i0 + 1) % lobe.length;
                double f = a - Math.floor(a), edge = r * (lobe[i0] * (1 - f) + lobe[i1] * f);
                double k = d / edge;
                int argb = 0;
                if (k < 1) {
                    // Dark at the heart, fresher red to the edge, a wet highlight up and left of the middle.
                    int col = mix(HEART, k < .55 ? BLOOD : FRESH, Math.min(1, k * 1.4));
                    double shine = Math.hypot(dx + r * .3, dy + r * .3) / (r * .25);
                    if (shine < 1 && random.nextDouble() < .7) col = mix(col, WET, (1 - shine) * .7);
                    int alpha = (int) (255 * (k < .8 ? 1 : 1 - (k - .8) / .2 * .45));
                    argb = alpha << 24 | col;
                }
                for (double[] p : drop)
                    if (Math.hypot(x + .5 - p[0], y + .5 - p[1]) < p[2] + .5) argb = 0xF0 << 24 | BLOOD;
                if (argb != 0) img.setRGB(x0 + x, y0 + y, argb);
            }
    }

    /** A trickle down the strip at (x0, y0), {@code w} wide and {@code h} tall: narrowing, ending in a drop. */
    private static void run(BufferedImage img, int x0, int y0, int w, int h, Random random) {
        double wobble = random.nextDouble() * 6;
        for (int y = 0; y < h; y++) {
            double k = y / (double) h;
            double centre = w / 2.0 + Math.sin(k * 5 + wobble) * 1.2;
            double half = k > .86 ? 2.6 * Math.sin((k - .86) / .14 * Math.PI) + .8 : 4.2 - 3.0 * k;
            for (int x = 0; x < w; x++) {
                double d = Math.abs(x + .5 - centre);
                if (d > half) continue;
                int col = d < half * .35 && k < .7 ? FRESH : BLOOD;
                if (d < .8 && y % 7 == 2) col = WET;
                img.setRGB(x0 + x, y0 + y, (int) (255 * (1 - .15 * k)) << 24 | col);
            }
        }
    }

    /** The blade's side: brushed steel along its length, a bright edge on one side, blood flecked on it. */
    private static void steel(BufferedImage img, int x0, int y0, int size, Random random) {
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                double k = x / (double) (size - 1);
                int col = k < .15 ? STEEL_LIGHT : k > .85 ? STEEL_DARK : mix(STEEL, STEEL_LIGHT, .25 * Math.sin(y * 1.3 + x * .2) + .1);
                if (random.nextDouble() < .08) col = mix(col, STEEL_DARK, .4);
                // Blood up from the end in it, thinning.
                if (y > size * .6 && random.nextDouble() < (y / (double) size - .6) * 1.6) col = random.nextBoolean() ? BLOOD : HEART;
                img.setRGB(x0 + x, y0 + y, 0xFF << 24 | col);
            }
    }

    /** The torn end: pale jagged steel, darker in the cracks. */
    private static void broken(BufferedImage img, int x0, int y0, int size, Random random) {
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                double n = Math.sin(x * 1.9 + y * .7) + Math.sin(y * 2.3 - x * 1.1) + random.nextDouble() * .8;
                int col = n > 1.1 ? STEEL_LIGHT : n > -.2 ? STEEL : STEEL_DARK;
                if (Math.abs(x - y * .7 - 3) < .6 || Math.abs(x + y * .5 - 12) < .5) col = 0x4A5058;
                img.setRGB(x0 + x, y0 + y, 0xFF << 24 | col);
            }
    }

    private static int mix(int a, int b, double k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return r << 16 | g << 8 | bl;
    }
}
