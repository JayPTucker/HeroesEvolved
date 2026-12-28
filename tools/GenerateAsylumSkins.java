import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

/**
 * Draws the three the Asylum keeps (Trello #257; {@code story/actor/CivilianEntity} looks 48 to 50, never in the crowd): Hiro, the
 * guide in white and the guide in black, on the standard 64x64 wide-arm player layout. The crowd itself, and everyone in a
 * uniform, is {@code tools/generate-townspeople.py}'s. Every pixel is drawn here; no downloaded skins.
 *
 * <pre>java tools/GenerateAsylumSkins.java</pre>
 */
public final class GenerateAsylumSkins {
    private static final String ROOT = "src/main/resources/assets/heroesevolved/textures/entity/civilian/";
    /** Their looks come after the crowd's: {@code CivilianEntity.CROWD}. */
    private static final int FIRST = 48, COUNT = 3;

    public static void main(String[] args) throws IOException {
        for (int i = 0; i < COUNT; i++) write(special(i), ROOT + "civilian_" + (FIRST + i) + ".png");
    }

    private static void write(BufferedImage image, String name) throws IOException {
        File file = new File(name);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }

    // ------------------------------------------------------------------
    // Drawing helpers (as tools/GenerateStoryActorTextures.java)
    // ------------------------------------------------------------------

    private static int rgb(int r, int g, int b) { return 0xFF000000 | r << 16 | g << 8 | b; }
    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    private static int shade(int c, int by) {
        return rgb(clamp(((c >> 16) & 0xFF) + by), clamp(((c >> 8) & 0xFF) + by), clamp((c & 0xFF) + by));
    }

    private static int mix(int a, int b, float k) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - k) + ((b >> 16) & 0xFF) * k);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - k) + ((b >> 8) & 0xFF) * k);
        int bl = Math.round((a & 0xFF) * (1 - k) + (b & 0xFF) * k);
        return rgb(r, g, bl);
    }

    private static void fill(BufferedImage image, int x0, int y0, int x1, int y1, int color) {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) image.setRGB(x, y, color);
    }

    /** Vanilla cuboid unwrap: top, bottom, then right/front/left/back sides in one strip. */
    private static void box(BufferedImage image, int x, int y, int width, int depth, int height, int color) {
        fill(image, x + depth, y, x + depth + width - 1, y + depth - 1, color);
        fill(image, x + depth + width, y, x + depth + 2 * width - 1, y + depth - 1, color);
        fill(image, x, y + depth, x + 2 * (depth + width) - 1, y + depth + height - 1, color);
    }

    private static void weave(BufferedImage image, Random random, int x0, int y0, int x1, int y1, int spread) {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            int c = image.getRGB(x, y);
            if ((c >>> 24) == 0) continue;
            image.setRGB(x, y, shade(c, random.nextInt(spread * 2 + 1) - spread));
        }
    }

    /** The arms' and legs' boxes (x, y of each 4x4x12 unwrap): right then left. */
    private static final int[][] ARMS = {{40, 16}, {32, 48}}, LEGS = {{0, 16}, {16, 48}};

    // ------------------------------------------------------------------
    // What people are made of
    // ------------------------------------------------------------------

    private static final int[] SKIN = {rgb(246, 214, 190), rgb(236, 196, 166), rgb(222, 178, 142), rgb(204, 156, 118),
            rgb(176, 124, 88), rgb(150, 100, 68), rgb(116, 76, 52), rgb(88, 58, 40)};
    private static final int[] HAIR = {rgb(30, 24, 22), rgb(58, 40, 28), rgb(96, 64, 40), rgb(136, 96, 58), rgb(214, 180, 112),
            rgb(170, 84, 40), rgb(150, 146, 140), rgb(222, 220, 214)};
    private static final int[] IRIS = {rgb(70, 46, 30), rgb(52, 34, 24), rgb(70, 104, 140), rgb(84, 116, 70), rgb(110, 86, 52)};
    private static final int[] SHOES = {rgb(236, 234, 228), rgb(34, 30, 30), rgb(110, 72, 44), rgb(150, 150, 156),
            rgb(170, 54, 48), rgb(60, 80, 140)};

    enum Hair { BUZZ, PARTED, LONG }
    enum Bottom { TROUSERS, SKIRT }

    // ------------------------------------------------------------------
    // The Asylum's people (Trello #257)
    // ------------------------------------------------------------------

    /**
     * 0: Hiro, as the Asylum keeps him: black hair parted, round glasses, a charcoal suit over a white shirt and a narrow
     * dark tie, and a sword in a black scabbard across his back. 1: the guide in white, a long pale robe with a gold belt
     * and gold eyes. 2: the guide in black, ash-pale, in a long black coat over a deep red shirt, with ember eyes.
     */
    static BufferedImage special(int which) {
        Random r = new Random(9_100L + which);
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        int skin = which == 0 ? SKIN[2] : which == 1 ? SKIN[0] : rgb(170, 160, 156);
        int hair = which == 1 ? rgb(226, 200, 140) : HAIR[0];
        box(image, 0, 0, 8, 8, 8, skin);
        box(image, 16, 16, 8, 4, 12, skin);
        for (int[] arm : ARMS) box(image, arm[0], arm[1], 4, 4, 12, skin);
        for (int[] leg : LEGS) box(image, leg[0], leg[1], 4, 4, 12, skin);
        switch (which) {
            case 0 -> {
                int suit = rgb(52, 54, 62), shirt = rgb(236, 236, 240), tie = rgb(34, 36, 52);
                legs(image, r, Bottom.TROUSERS, suit, skin, SHOES[1], false);
                torso(image, suit); sleeves(image, suit, 11);
                fill(image, 22, 20, 25, 27, shirt);
                fill(image, 23, 21, 24, 27, tie); fill(image, 23, 20, 24, 20, shade(tie, -10));
                image.setRGB(21, 20, shade(suit, -18)); image.setRGB(26, 20, shade(suit, -18));
                fill(image, 22, 22, 22, 25, shade(suit, -18)); fill(image, 25, 22, 25, 25, shade(suit, -18));
                image.setRGB(23, 29, shade(suit, 30));
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 15, arm[0] + 15, arm[1] + 15, shirt);
                // The scabbard across his back, hilt over the right shoulder.
                for (int i = 0; i < 11; i++) { image.setRGB(33 + i * 6 / 10, 31 - i, rgb(20, 18, 20)); image.setRGB(34 + i * 6 / 10, 31 - i, rgb(40, 34, 36)); }
                fill(image, 38, 20, 39, 20, rgb(200, 164, 70));
                plainFace(image, skin, shade(hair, -10), IRIS[1], mix(skin, rgb(150, 86, 80), 0.4F));
                // Glasses: the frame over the brows' row, round each eye and across the nose.
                int frame = rgb(26, 24, 28);
                fill(image, 9, 10, 10, 10, frame); fill(image, 13, 10, 14, 10, frame);
                image.setRGB(8, 11, frame); image.setRGB(11, 11, frame); image.setRGB(12, 11, frame); image.setRGB(15, 11, frame);
                image.setRGB(9, 12, mix(frame, skin, .5F)); image.setRGB(10, 12, mix(frame, skin, .5F));
                image.setRGB(13, 12, mix(frame, skin, .5F)); image.setRGB(14, 12, mix(frame, skin, .5F));
                fill(image, 0, 11, 7, 11, frame); fill(image, 16, 11, 23, 11, frame);
                hair(image, Hair.PARTED, hair, skin);
            }
            case 1 -> {
                int robe = rgb(240, 236, 226), gold = rgb(214, 170, 64);
                legs(image, r, Bottom.SKIRT, robe, skin, rgb(196, 160, 96), true);
                // The robe falls to the ankles, hemmed in gold.
                for (int[] leg : LEGS) {
                    fill(image, leg[0], leg[1] + 4, leg[0] + 15, leg[1] + 13, robe);
                    fill(image, leg[0], leg[1] + 13, leg[0] + 15, leg[1] + 13, gold);
                }
                torso(image, robe); sleeves(image, robe, 12);
                fill(image, 22, 20, 25, 20, skin); image.setRGB(23, 21, skin); image.setRGB(24, 21, skin);
                fill(image, 16, 27, 39, 27, gold); fill(image, 16, 28, 39, 28, shade(gold, -30));
                // A gold hem on the sleeves and down the robe's front.
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 15, arm[0] + 15, arm[1] + 15, gold);
                fill(image, 23, 22, 24, 26, mix(robe, gold, .35F));
                plainFace(image, skin, mix(shade(hair, -40), skin, .3F), gold, mix(skin, rgb(176, 70, 76), 0.4F));
                hair(image, Hair.LONG, hair, skin);
            }
            default -> {
                int coat = rgb(26, 22, 26), shirt = rgb(118, 22, 28), ember = rgb(236, 112, 40);
                legs(image, r, Bottom.TROUSERS, rgb(30, 28, 32), skin, SHOES[1], false);
                torso(image, coat); sleeves(image, coat, 12);
                fill(image, 22, 20, 25, 29, shirt);
                fill(image, 22, 21, 22, 27, shade(coat, 20)); fill(image, 25, 21, 25, 27, shade(coat, 20));
                image.setRGB(21, 20, shade(coat, 30)); image.setRGB(26, 20, shade(coat, 30));
                // The coat's tails reach down the thighs.
                for (int[] leg : LEGS) fill(image, leg[0], leg[1] + 4, leg[0] + 15, leg[1] + 8, coat);
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 15, arm[0] + 15, arm[1] + 15, shirt);
                plainFace(image, skin, rgb(20, 16, 18), ember, mix(skin, rgb(90, 40, 44), 0.5F));
                fill(image, 9, 12, 10, 12, shade(skin, -20)); fill(image, 13, 12, 14, 12, shade(skin, -20));
                hair(image, Hair.BUZZ, hair, skin);
            }
        }
        weave(image, r, 16, 20, 39, 31, 2);
        weave(image, r, 40, 20, 55, 31, 2);
        weave(image, r, 0, 0, 31, 7, 2);
        return image;
    }

    /** A face with no chance in it: brows, eyes, the shadow under the nose, the mouth, the jaw. */
    private static void plainFace(BufferedImage image, int skin, int brow, int iris, int lips) {
        fill(image, 9, 10, 10, 10, brow); fill(image, 13, 10, 14, 10, brow);
        image.setRGB(9, 11, rgb(245, 245, 245)); image.setRGB(10, 11, iris);
        image.setRGB(13, 11, iris); image.setRGB(14, 11, rgb(245, 245, 245));
        image.setRGB(11, 12, shade(skin, -22)); image.setRGB(12, 12, shade(skin, -14));
        fill(image, 10, 14, 13, 14, lips);
        for (int x = 8; x <= 15; x++) image.setRGB(x, 15, shade(skin, -10));
    }

    // ------------------------------------------------------------------
    // The head
    // ------------------------------------------------------------------

    private static void hair(BufferedImage image, Hair style, int hair, int skin) {
        int dark = shade(hair, -24), light = shade(hair, 18);
        switch (style) {
            case BUZZ -> {
                int buzz = mix(hair, skin, 0.35F);
                fill(image, 8, 0, 15, 7, buzz);
                fill(image, 24, 8, 31, 11, buzz); fill(image, 0, 8, 7, 9, buzz); fill(image, 16, 8, 23, 9, buzz);
                fill(image, 8, 8, 15, 8, buzz);
            }
            case PARTED -> {
                fill(image, 8, 0, 15, 7, hair);
                fill(image, 24, 8, 31, 12, hair);
                fill(image, 0, 8, 7, 10, hair); fill(image, 16, 8, 23, 10, hair);
                // Parted on the left, swept right across the brow.
                fill(image, 8, 8, 15, 8, hair); fill(image, 12, 9, 15, 9, hair); image.setRGB(8, 9, hair);
                fill(image, 10, 0, 10, 7, dark); image.setRGB(11, 8, dark);
                for (int y = 0; y <= 7; y += 2) image.setRGB(13, y, light);
            }
            case LONG -> {
                fill(image, 8, 0, 15, 7, hair);
                fill(image, 0, 8, 7, 15, hair); fill(image, 16, 8, 31, 15, hair);
                // A centre part and a fringe swept to the sides, framing the face.
                fill(image, 8, 8, 15, 8, hair); image.setRGB(8, 9, hair); image.setRGB(15, 9, hair);
                for (int y = 9; y <= 14; y++) { image.setRGB(8, y, hair); image.setRGB(15, y, hair); }
                fill(image, 11, 0, 12, 7, dark); image.setRGB(11, 8, skin); image.setRGB(12, 8, skin);
                for (int y = 9; y <= 15; y += 2) { image.setRGB(26, y, dark); image.setRGB(29, y, light); }
                // Over the shoulders at the back.
                fill(image, 32, 20, 39, 23, hair);
                fill(image, 33, 24, 38, 24, dark);
                fill(image, 16, 20, 19, 21, hair); fill(image, 28, 20, 31, 21, hair);
            }
        }
    }

    // ------------------------------------------------------------------
    // Clothes
    // ------------------------------------------------------------------

    /** The body's sides: front 20-27, back 32-39, right 16-19, left 28-31, rows 20-31; top 20-27 at rows 16-19. */
    private static void torso(BufferedImage image, int color) {
        fill(image, 16, 20, 39, 31, color);
        fill(image, 20, 16, 35, 19, color);
    }

    /** Sleeves from the shoulder down {@code rows} rows (of 12), and the top of the arm. */
    private static void sleeves(BufferedImage image, int color, int rows) {
        for (int[] arm : ARMS) {
            fill(image, arm[0] + 4, arm[1], arm[0] + 7, arm[1] + 3, color);
            if (rows > 0) fill(image, arm[0], arm[1] + 4, arm[0] + 15, arm[1] + 4 + rows - 1, color);
        }
    }

    /** The legs: rows {@code leg[1]+4 .. +15} are the sides, the top face at x+4..7, the sole at x+8..11. */
    private static void legs(BufferedImage image, Random r, Bottom bottom, int cloth, int skin, int shoe, boolean woman) {
        int dark = shade(cloth, -20);
        for (int[] leg : LEGS) {
            int x = leg[0], y = leg[1];
            switch (bottom) {
                case TROUSERS -> {
                    fill(image, x, y + 4, x + 15, y + 15, cloth);
                    fill(image, x + 4, y, x + 7, y + 3, cloth);
                    // A seam down the outside, a crease down the front.
                    fill(image, x + 5, y + 4, x + 5, y + 13, dark);
                }
                case SKIRT -> {
                    fill(image, x, y + 4, x + 15, y + 9, cloth);
                    fill(image, x + 4, y, x + 7, y + 3, cloth);
                    fill(image, x, y + 9, x + 15, y + 9, dark);
                    if (woman && r.nextInt(3) == 0) fill(image, x, y + 10, x + 15, y + 13, mix(skin, rgb(40, 34, 34), 0.5F));
                }
            }
            // Shoes: the last two rows round the foot, and the sole.
            fill(image, x, y + 14, x + 15, y + 15, shoe);
            fill(image, x, y + 15, x + 15, y + 15, shade(shoe, -24));
            fill(image, x + 8, y, x + 11, y + 3, shade(shoe, -30));
        }
        // The waistband.
        if (bottom != Bottom.SKIRT || cloth != skin) fill(image, 16, 31, 39, 31, dark);
    }
}
