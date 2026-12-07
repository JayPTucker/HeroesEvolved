import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Paints Electrokinesis's textures in ElectroArt's palette (shadow 10172D, indigo 3D52B8, blue 5588FF, ion 84D5FF, core
 * EAF5FF):
 * <ul>
 *   <li>the Jammed effect's icon (Dead Trigger): a pistol in side view, in steel greys, with a jagged bolt of current
 *   through its frame;</li>
 *   <li>the field a charged body wears ({@code client/ElectroChargeField}): a seamless tile of thin, jagged filaments of
 *   current on nothing, our own pattern (not the charged creeper's swirl). It is drawn added to the body's light, so black
 *   is "no light" and each filament is coloured by how bright it is: indigo where it fades, blue, then ion, with white-hot
 *   kinks. 128 pixels square on the player's 64-pixel skin layout: a filament is half a model pixel wide.</li>
 * </ul>
 *
 * <pre>java tools/GenerateElectroTextures.java</pre> (from the repository's root)
 */
public final class GenerateElectroTextures {
    private static final String ROOT = "src/main/resources/assets/heroesevolved/textures/";
    private static final int SHADOW = 0x10172D, INDIGO = 0x3D52B8, BLUE = 0x5588FF, ION = 0x84D5FF, CORE = 0xEAF5FF;
    private static final int STEEL = 0x8A939C, DARK_STEEL = 0x4C545C;

    public static void main(String[] args) throws IOException {
        write(jammed(), "mob_effect/jammed.png");
        write(field(), "entity/electro_field.png");
    }

    // ------------------------------------------------------------------
    // The charged field
    // ------------------------------------------------------------------

    private static final int FIELD = 128;

    /**
     * Filaments of current on a seamless 128-pixel tile: three dozen short jagged leaders, each a walk of short straight
     * steps that turn sharply (lightning, not a swirl), forking now and then, fading from a bright root to a dim tip. A
     * leader that runs off one edge comes back on the other, so the tile repeats without a seam as the field scrolls.
     */
    private static BufferedImage field() {
        float[][] light = new float[FIELD][FIELD];
        java.util.Random random = new java.util.Random(0xE1EC7L);
        // One short leader from each cell of a 6 by 6 grid (jittered), so the current covers the tile evenly instead of
        // clumping into a few knots.
        for (int i = 0; i < 36; i++) {
            float strength = random.nextFloat() < .35F ? 1F : .55F + .25F * random.nextFloat();
            float x = (i % 6 + .15F + .7F * random.nextFloat()) * FIELD / 6, y = (i / 6 + .15F + .7F * random.nextFloat()) * FIELD / 6;
            leader(light, random, x, y, random.nextFloat() * (float) (Math.PI * 2), 20 + random.nextInt(22), strength, 1);
        }
        BufferedImage image = new BufferedImage(FIELD, FIELD, BufferedImage.TYPE_INT_ARGB);
        int lit = 0;
        for (int y = 0; y < FIELD; y++)
            for (int x = 0; x < FIELD; x++) {
                float v = Math.min(1, light[x][y]);
                if (v < .05F) continue;
                lit++;
                image.setRGB(x, y, 0xFF000000 | ramp(v));
            }
        System.out.printf("electro_field: %d of %d pixels lit (%.1f%%)%n", lit, FIELD * FIELD, 100F * lit / (FIELD * FIELD));
        return image;
    }

    /** One leader: {@code length} pixels of short steps from {@code x, y}, forking up to {@code forks} deep. */
    private static void leader(float[][] light, java.util.Random random, float x, float y, float heading, int length,
                               float strength, int forks) {
        float walked = 0;
        while (walked < length) {
            // A sharp turn at every step, held near the leader's own heading so it travels rather than curls.
            heading += (random.nextFloat() - .5F) * 1.9F;
            float step = 2.5F + random.nextFloat() * 3.5F;
            float nx = x + (float) Math.cos(heading) * step, ny = y + (float) Math.sin(heading) * step;
            float fade = strength * (1 - .62F * walked / length);
            segment(light, x, y, nx, ny, fade);
            // A white-hot kink now and then.
            if (random.nextFloat() < .12F) add(light, Math.round(nx), Math.round(ny), fade * .9F);
            if (forks > 0 && random.nextFloat() < .16F)
                leader(light, random, nx, ny, heading + (random.nextBoolean() ? 1 : -1) * (.6F + random.nextFloat() * .7F),
                        (int) ((length - walked) * (.35F + random.nextFloat() * .3F)), fade * .7F, forks - 1);
            x = nx; y = ny; walked += step;
        }
    }

    /** A one-pixel line, with a faint glow on the pixels beside it. */
    private static void segment(float[][] light, float x0, float y0, float x1, float y1, float v) {
        int steps = Math.max(1, Math.round(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
        for (int s = 0; s <= steps; s++) {
            int x = Math.round(x0 + (x1 - x0) * s / steps), y = Math.round(y0 + (y1 - y0) * s / steps);
            add(light, x, y, v * .8F);
            add(light, x + 1, y, v * .09F); add(light, x - 1, y, v * .09F);
            add(light, x, y + 1, v * .09F); add(light, x, y - 1, v * .09F);
        }
    }

    private static void add(float[][] light, int x, int y, float v) {
        int px = Math.floorMod(x, FIELD), py = Math.floorMod(y, FIELD);
        light[px][py] = Math.max(light[px][py], Math.min(1, light[px][py] + v * .5F));
        light[px][py] = Math.max(light[px][py], v);
    }

    /** Brightness to colour, already scaled by the brightness (the field adds light): indigo, blue, ion, then core. */
    private static int ramp(float v) {
        int[] stops = {INDIGO, BLUE, ION, CORE};
        float at = Math.min(.999F, v) * (stops.length - 1);
        int i = (int) at;
        float f = at - i;
        int a = stops[i], b = stops[i + 1];
        float scale = .25F + .75F * v;
        int r = Math.round(((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * f) * scale);
        int g = Math.round(((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * f) * scale);
        int bl = Math.round(((a & 255) + ((b & 255) - (a & 255)) * f) * scale);
        return r << 16 | g << 8 | bl;
    }

    /** A pistol facing right (slide, grip, trigger guard), outlined dark, with a zig-zag bolt across the slide. */
    private static BufferedImage jammed() {
        BufferedImage image = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
        boolean[][] gun = new boolean[18][18];
        for (int x = 3; x <= 15; x++) for (int y = 5; y <= 8; y++) gun[x][y] = true;          // slide and barrel
        for (int x = 4; x <= 7; x++) for (int y = 9; y <= 14; y++) gun[x - (y - 9) / 3][y] = true; // grip, raked back
        for (int x = 8; x <= 10; x++) gun[x][9] = true;                                       // trigger guard top
        gun[10][10] = true; gun[9][11] = true; gun[8][11] = true;                             // trigger guard
        for (int y = 0; y < 18; y++)
            for (int x = 0; x < 18; x++) {
                if (gun[x][y]) set(image, x, y, y <= 6 ? STEEL : DARK_STEEL);
                else if (touches(gun, x, y)) set(image, x, y, SHADOW);
            }
        // The bolt: a jagged line of current across the slide, dark-edged so it reads on any background.
        int[][] bolt = {{1, 9}, {4, 6}, {6, 8}, {9, 4}, {11, 7}, {13, 3}, {16, 5}};
        for (int i = 1; i < bolt.length; i++) line(image, bolt[i - 1], bolt[i]);
        return image;
    }

    private static void line(BufferedImage image, int[] a, int[] b) {
        int steps = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
        for (int i = 0; i <= steps; i++) {
            int x = Math.round(a[0] + (b[0] - a[0]) * i / (float) steps), y = Math.round(a[1] + (b[1] - a[1]) * i / (float) steps);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
                int px = x + dx, py = y + dy;
                if (px < 0 || py < 0 || px >= 18 || py >= 18) continue;
                int current = image.getRGB(px, py) & 0xFFFFFF, alpha = image.getRGB(px, py) >>> 24;
                if (alpha == 0 || current == SHADOW || current == DARK_STEEL) set(image, px, py, dx == 0 && dy == 0 ? CORE : Math.abs(dx) + Math.abs(dy) == 1 ? ION : INDIGO);
            }
            set(image, x, y, CORE);
        }
        set(image, a[0], a[1], BLUE);
    }

    private static boolean touches(boolean[][] mask, int x, int y) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
            int px = x + dx, py = y + dy;
            if (px >= 0 && py >= 0 && px < 18 && py < 18 && mask[px][py]) return true;
        }
        return false;
    }

    private static void set(BufferedImage image, int x, int y, int rgb) { image.setRGB(x, y, 0xFF000000 | rgb); }

    private static void write(BufferedImage image, String path) throws IOException {
        File file = new File(ROOT + path);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }
}
