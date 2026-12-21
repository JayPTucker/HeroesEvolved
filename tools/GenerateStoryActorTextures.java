import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

/**
 * Draws the original skins of the story's actors (story/actor/StoryActorEntity) on the standard 64x64 wide-arm player
 * layout. No downloaded assets.
 * <ul>
 *   <li>Noah Bennet: auburn hair with a side parting, heavy horn-rimmed glasses, a navy suit, pale blue shirt and a dark
 *   patterned tie.</li>
 *   <li>Claire Bennet: her cheerleading uniform: long wavy blonde hair, a white V-neck top with a gold crest, red long
 *   sleeves, a red pleated skirt with a white and gold hem, white sneakers. The Last Day's film, and since December 19,
 *   2026 the Claire Sylar takes out of its hall: caged in the Ossuary and at home after.</li>
 *   <li>Claire at her refuge: the clothes she wore in the decades after, in the story before Sylar took her out of the
 *   Last Day: her hair tied back, a patched olive field jacket open over a faded red top, dark work trousers with patched
 *   knees, worn brown boots. Nobody wears it now.</li>
 *   <li>Peter Petrelli: dark chin-length hair parted just off centre, falling either side of his face, the fringe over one
 *   eye; all in black: an open jacket over a black tee, dark jeans, black boots.</li>
 *   <li>Sylar: short near-black hair, heavy dark brows angled down toward the nose, dark stubble; a long charcoal coat
 *   over a dark grey collared shirt, dark trousers, and the watchmaker's silver watch on his wrist. Also the boss's skin
 *   (story/sylar).</li>
 *   <li>Ted Sprague: a brown trucker cap (mesh at the back), shaggy brown hair to the jaw, a full beard, an open red-brown
 *   plaid flannel over a brown tee, worn jeans and work boots; and an emissive layer of light coming up through his skin,
 *   drawn with the eyes render type (black is nothing, light is added).</li>
 * </ul>
 * The three of them follow the user's references for the characters' general look (hair, build, the colours and cut of
 * their clothes); every pixel is drawn here.
 *
 * <pre>java tools/GenerateStoryActorTextures.java</pre>
 */
public final class GenerateStoryActorTextures {
    private static final String ROOT = "src/main/resources/assets/heroesevolved/textures/entity/";

    public static void main(String[] args) throws IOException {
        write(noah(), "noah_bennet.png");
        write(claire(), "claire_bennet.png");
        write(claireRefuge(), "claire_refuge.png");
        write(peter(), "peter_petrelli.png");
        write(peterWorn(), "peter_worn.png");
        write(peterBandaged(), "peter_bandaged.png");
        write(sylar(), "sylar.png");
        write(ted(), "ted_sprague.png");
        write(tedGlow(), "ted_sprague_glow.png");
        write(guynorman(), "guynorman.png");
        write(theresa(), "theresa.png");
        write(dust(PLAYER_PARTS, 3101), "last_day_dust_player.png");
        write(blood(PLAYER_BLOOD, 3102), "last_day_blood_player.png");
        write(dust(VILLAGER_PARTS, 3103), "last_day_dust_villager.png");
        write(blood(VILLAGER_BLOOD, 3104), "last_day_blood_villager.png");
        write(glassesFrame(), "../item/horn_rimmed_glasses_frame.png");
        write(glassesLens(), "../item/horn_rimmed_glasses_lens.png");
        write(glassesIcon(), "../item/horn_rimmed_glasses.png");
    }

    private static void write(BufferedImage image, String name) throws IOException {
        File file = new File(ROOT + name);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println("Wrote " + file + " (" + image.getWidth() + "x" + image.getHeight() + ")");
    }

    // ------------------------------------------------------------------
    // Drawing helpers
    // ------------------------------------------------------------------

    private static int rgb(int r, int g, int b) { return 0xFF000000 | r << 16 | g << 8 | b; }
    private static int argb(int a, int r, int g, int b) { return a << 24 | r << 16 | g << 8 | b; }
    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    private static int shade(int c, int by) {
        return rgb(clamp(((c >> 16) & 0xFF) + by), clamp(((c >> 8) & 0xFF) + by), clamp((c & 0xFF) + by));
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

    /** The body parts' side strips (y offsets are within the 4-deep box: sides start 4 rows down). */
    private static final int[][] ARMS = {{40, 16}, {32, 48}}, LEGS = {{0, 16}, {16, 48}};

    /** A plain figure: skin everywhere, then a shirt on the body and arms, trousers and shoes on the legs. */
    private static BufferedImage figure(int skin, int shirt, int sleeveRows, int trousers, int shoe) {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        box(image, 0, 0, 8, 8, 8, skin);
        box(image, 16, 16, 8, 4, 12, shirt);
        for (int[] arm : ARMS) {
            box(image, arm[0], arm[1], 4, 4, 12, skin);
            // Sleeves from the shoulder down, and the top of the arm.
            fill(image, arm[0], arm[1] + 4, arm[0] + 15, arm[1] + 4 + sleeveRows - 1, shirt);
            fill(image, arm[0] + 4, arm[1], arm[0] + 7, arm[1] + 3, shirt);
        }
        for (int[] leg : LEGS) {
            box(image, leg[0], leg[1], 4, 4, 12, trousers);
            fill(image, leg[0], leg[1] + 14, leg[0] + 15, leg[1] + 15, shoe);
            fill(image, leg[0] + 8, leg[1], leg[0] + 11, leg[1] + 3, shoe);
        }
        return image;
    }

    /** Short hair: the crown, the back, the sides above the ears, and a fringe {@code fringe} rows deep. */
    private static void shortHair(BufferedImage image, int hair, int fringe) {
        int shade = shade(hair, -22);
        fill(image, 8, 0, 15, 7, hair);
        fill(image, 24, 8, 31, 12, hair); fill(image, 25, 13, 30, 13, shade);
        fill(image, 0, 8, 7, 10, hair); fill(image, 16, 8, 23, 10, hair);
        fill(image, 8, 8, 15, 7 + fringe, hair);
        for (int x = 8; x <= 15; x += 3) image.setRGB(x, 8, shade);
    }

    /** Eyes, brows, nose and mouth on the front of the head. */
    private static void face(BufferedImage image, int skin, int brow, int iris, int lips) {
        fill(image, 9, 10, 10, 10, brow); fill(image, 13, 10, 14, 10, brow);
        image.setRGB(9, 11, rgb(245, 245, 245)); image.setRGB(10, 11, iris);
        image.setRGB(13, 11, iris); image.setRGB(14, 11, rgb(245, 245, 245));
        image.setRGB(11, 12, shade(skin, -24)); image.setRGB(12, 12, shade(skin, -24));
        fill(image, 10, 14, 13, 14, lips);
    }

    // ------------------------------------------------------------------
    // The four of them
    // ------------------------------------------------------------------

    // Outer layer boxes (64x64 layout): hat, jacket, sleeves and trouser legs, drawn half a pixel proud of the body.
    private static final int HAT_X = 32, HAT_Y = 0, JACKET_X = 16, JACKET_Y = 32;
    private static final int[][] SLEEVES = {{40, 32}, {48, 48}}, PANTS = {{0, 32}, {0, 48}};

    /**
     * Noah Bennet in his working clothes: auburn hair with a side parting, heavy dark horn-rimmed glasses, a navy suit with
     * a faint check, a pale blue shirt and a dark tie with a small pattern, black shoes. The lapels are on the outer layer so
     * they stand off the jacket.
     */
    private static BufferedImage noah() {
        Random random = new Random(1961);
        int skin = rgb(226, 186, 160), suit = rgb(34, 40, 62), shirt = rgb(176, 200, 228), tie = rgb(28, 32, 54);
        BufferedImage image = figure(skin, suit, 12, suit, rgb(18, 16, 16));
        // Auburn hair, cut short and parted on his left, swept across.
        int hair = rgb(126, 80, 52), dark = rgb(92, 56, 36), light = rgb(150, 100, 66);
        shortHair(image, hair, 1);
        fill(image, 8, 8, 15, 8, hair); image.setRGB(13, 9, hair); image.setRGB(14, 9, hair); image.setRGB(15, 9, hair);
        image.setRGB(10, 8, light); image.setRGB(11, 8, light); image.setRGB(9, 7, dark); image.setRGB(10, 7, dark);
        for (int x = 8; x <= 15; x += 2) image.setRGB(x, 2 + (x % 3), dark);
        face(image, skin, dark, rgb(84, 110, 134), rgb(168, 118, 106));
        // A firm, thin mouth and the line of the jaw.
        fill(image, 10, 14, 13, 14, rgb(176, 128, 112)); image.setRGB(10, 14, shade(skin, -18)); image.setRGB(13, 14, shade(skin, -18));
        for (int x = 9; x <= 14; x++) image.setRGB(x, 15, shade(skin, -14));
        // His glasses are not painted on: he wears a real pair (item horn_rimmed_glasses, drawn by the head item layer).
        // The suit: a faint check across the navy, then shirt, tie and lapels on the front.
        for (int y = 20; y <= 31; y++) for (int x = 16; x <= 39; x++) if ((x + y) % 5 == 0) image.setRGB(x, y, shade(suit, 10));
        fill(image, 22, 20, 25, 24, shirt);
        image.setRGB(22, 25, shirt); image.setRGB(25, 25, shirt);
        fill(image, 23, 20, 24, 29, tie);
        image.setRGB(23, 20, shade(tie, 18)); image.setRGB(24, 20, shade(tie, 18));
        for (int y = 22; y <= 29; y += 2) image.setRGB(23 + (y / 2) % 2, y, rgb(96, 106, 150));
        image.setRGB(23, 30, shade(tie, -6));
        // Buttons, and the jacket's hem.
        image.setRGB(23, 30, rgb(20, 22, 30)); image.setRGB(24, 28, rgb(20, 22, 30));
        fill(image, 16, 31, 39, 31, shade(suit, -10));
        // Pale blue cuffs and the hands.
        for (int[] arm : ARMS) {
            fill(image, arm[0], arm[1] + 4 + 10, arm[0] + 15, arm[1] + 4 + 10, shirt);
            fill(image, arm[0], arm[1] + 4 + 11, arm[0] + 15, arm[1] + 4 + 11, skin);
        }
        // Lapels on the outer layer: two dark notched strips either side of the shirt, down to the button.
        int lapel = shade(suit, -12), edge = shade(suit, 16);
        fill(image, 20, 36, 21, 41, lapel); fill(image, 26, 36, 27, 41, lapel);
        image.setRGB(21, 36, edge); image.setRGB(26, 36, edge);
        image.setRGB(22, 37, lapel); image.setRGB(25, 37, lapel); image.setRGB(22, 38, lapel); image.setRGB(25, 38, lapel);
        image.setRGB(21, 42, lapel); image.setRGB(26, 42, lapel); image.setRGB(22, 43, lapel); image.setRGB(25, 43, lapel);
        // Creases in the trousers, polish on the shoes.
        for (int[] leg : LEGS) {
            fill(image, leg[0] + 5, leg[1] + 4, leg[0] + 5, leg[1] + 13, shade(suit, -8));
            image.setRGB(leg[0] + 5, leg[1] + 14, rgb(60, 58, 58));
        }
        weave(image, random, 16, 20, 39, 31, 2);
        weave(image, random, 0, 20, 15, 31, 2);
        weave(image, random, 32, 52, 47, 63, 2);
        weave(image, random, 40, 20, 55, 31, 2);
        weave(image, random, 0, 0, 31, 7, 3);
        return image;
    }

    /**
     * Claire Bennet in her cheerleading uniform: long wavy blonde hair over her shoulders, a white shell top with a V neck
     * and a gold crest, red long sleeves, a red pleated skirt with a white and gold hem, white sneakers. The hair's volume,
     * the locks over her shoulders and the skirt's flare are on the outer layer.
     */
    private static BufferedImage claire() {
        Random random = new Random(1991);
        int skin = rgb(242, 210, 188), red = rgb(196, 34, 40), white = rgb(244, 242, 236), gold = rgb(226, 176, 52);
        int deepRed = rgb(150, 22, 30);
        BufferedImage image = figure(skin, white, 0, skin, white);
        int hair = rgb(240, 212, 140), shade = rgb(210, 176, 100), light = rgb(252, 234, 178);
        // The head: hair on the crown, the sides and the back; a side-swept fringe; face framed by it.
        fill(image, 8, 0, 15, 7, hair);
        fill(image, 0, 8, 7, 15, hair); fill(image, 16, 8, 23, 15, hair); fill(image, 24, 8, 31, 15, hair);
        fill(image, 8, 8, 15, 8, hair); fill(image, 8, 9, 11, 9, hair); image.setRGB(8, 10, hair); image.setRGB(15, 9, hair);
        fill(image, 8, 10, 8, 14, hair); fill(image, 15, 10, 15, 14, hair);
        for (int x = 0; x <= 31; x++) for (int y = 8; y <= 15; y++)
            if ((x < 8 || x > 15) && (x + y * 2) % 5 == 0) image.setRGB(x, y, shade);
        for (int x = 8; x <= 15; x++) image.setRGB(x, (x * 3) % 7, light);
        face(image, skin, rgb(200, 164, 104), rgb(86, 132, 150), rgb(212, 112, 120));
        image.setRGB(9, 13, rgb(244, 186, 176)); image.setRGB(14, 13, rgb(244, 186, 176));
        // Volume on the outer layer: waves over the crown, sides and back, and a curl at each cheek; the face left clear.
        box(image, HAT_X, HAT_Y, 8, 8, 8, hair);
        fill(image, 40, 10, 46, 15, 0);   // the face, through the hat's front
        fill(image, 41, 9, 46, 9, 0);
        for (int x = 32; x <= 63; x++) for (int y = 8; y <= 15; y++) {
            int c = image.getRGB(x, y);
            if ((c >>> 24) != 0 && (x * 2 + y) % 4 == 0) image.setRGB(x, y, shade);
            if ((c >>> 24) != 0 && (x + y) % 7 == 0) image.setRGB(x, y, light);
        }
        // Red sleeves all the way down, then the hands.
        for (int[] arm : ARMS) {
            fill(image, arm[0], arm[1] + 4, arm[0] + 15, arm[1] + 4 + 10, red);
            fill(image, arm[0] + 4, arm[1], arm[0] + 7, arm[1] + 3, red);
            fill(image, arm[0], arm[1] + 4 + 10, arm[0] + 15, arm[1] + 4 + 10, deepRed);   // the cuff
            fill(image, arm[0], arm[1] + 4 + 11, arm[0] + 15, arm[1] + 4 + 11, skin);
        }
        // The top: white, a V neck trimmed in red, a gold crest on her right side, the hem at the waist.
        fill(image, 23, 20, 24, 21, skin); image.setRGB(23, 22, skin); image.setRGB(24, 22, skin);
        image.setRGB(22, 20, red); image.setRGB(25, 20, red); image.setRGB(22, 21, red); image.setRGB(25, 21, red);
        image.setRGB(23, 23, red); image.setRGB(24, 23, red);
        fill(image, 20, 24, 22, 26, gold); image.setRGB(21, 25, deepRed); image.setRGB(20, 24, white); image.setRGB(22, 26, white);
        // The skirt: red from the waist, pleated in two reds, with a white then gold hem on the thighs.
        fill(image, 16, 28, 39, 31, red);
        fill(image, 16, 27, 39, 27, gold);
        for (int x = 16; x <= 39; x += 2) fill(image, x, 28, x, 31, deepRed);
        for (int[] leg : LEGS) {
            fill(image, leg[0], leg[1] + 4, leg[0] + 15, leg[1] + 6, red);
            fill(image, leg[0] + 4, leg[1], leg[0] + 7, leg[1] + 3, red);
            for (int x = leg[0]; x <= leg[0] + 15; x += 2) fill(image, x, leg[1] + 4, x, leg[1] + 6, deepRed);
            fill(image, leg[0], leg[1] + 7, leg[0] + 15, leg[1] + 7, white);
            // White socks and sneakers.
            fill(image, leg[0], leg[1] + 13, leg[0] + 15, leg[1] + 13, white);
            fill(image, leg[0], leg[1] + 15, leg[0] + 15, leg[1] + 15, rgb(206, 204, 198));
        }
        // The skirt's flare on the outer layer: over the hips and the tops of the thighs, its hem white over gold.
        fill(image, 16, 44, 39, 47, red);
        for (int x = 16; x <= 39; x += 2) fill(image, x, 44, x, 47, deepRed);
        for (int[] pants : PANTS) {
            fill(image, pants[0], pants[1] + 4, pants[0] + 15, pants[1] + 6, red);
            for (int x = pants[0]; x <= pants[0] + 15; x += 2) fill(image, x, pants[1] + 4, x, pants[1] + 6, deepRed);
            fill(image, pants[0], pants[1] + 7, pants[0] + 15, pants[1] + 7, white);
            fill(image, pants[0], pants[1] + 8, pants[0] + 15, pants[1] + 8, gold);
        }
        // Her hair down her back to the shoulder blades, and a lock over the front of each shoulder.
        fill(image, 32, 20, 39, 25, hair);
        for (int x = 32; x <= 39; x++) image.setRGB(x, 26 - (x % 2), hair);
        fill(image, 32, 36, 39, 42, hair);
        for (int x = 32; x <= 39; x++) image.setRGB(x, 43 - (x % 3 == 0 ? 1 : 0), hair);
        for (int x = 32; x <= 39; x += 2) fill(image, x, 36, x, 41, shade);
        fill(image, 20, 36, 20, 39, hair); fill(image, 27, 36, 27, 39, hair);
        image.setRGB(20, 40, shade); image.setRGB(27, 40, shade);
        weave(image, random, 16, 20, 39, 31, 2);
        weave(image, random, 0, 20, 15, 31, 2);
        weave(image, random, 32, 52, 47, 63, 2);
        weave(image, random, 40, 20, 55, 31, 2);
        weave(image, random, 0, 0, 31, 15, 3);
        return image;
    }

    /**
     * Claire as she lived at her refuge (no longer worn: those years never happen now): blonde hair tied back in a tail down to her shoulder
     * blades, a patched olive field jacket open over a faded red top, the sleeves turned up once, dark work trousers
     * patched at the knees, worn brown boots. The jacket's collar stands on the outer layer.
     */
    private static BufferedImage claireRefuge() {
        Random random = new Random(3892);
        int skin = rgb(236, 204, 182), jacket = rgb(92, 96, 62), dark = rgb(70, 74, 46), khaki = rgb(150, 140, 98);
        int top = rgb(168, 74, 70), trousers = rgb(50, 52, 58), boot = rgb(88, 62, 42), bootDark = rgb(62, 44, 30);
        BufferedImage image = figure(skin, jacket, 12, trousers, boot);
        int hair = rgb(228, 198, 128), shade = rgb(196, 162, 92), light = rgb(246, 224, 166), band = rgb(60, 40, 36);
        // The head: hair pulled back from the face: the crown, the sides above the ears, the back; a short fringe swept aside.
        fill(image, 8, 0, 15, 7, hair);
        fill(image, 24, 8, 31, 15, hair);
        fill(image, 0, 8, 7, 11, hair); fill(image, 16, 8, 23, 11, hair);
        image.setRGB(0, 12, hair); image.setRGB(23, 12, hair);
        fill(image, 8, 8, 15, 8, hair); fill(image, 8, 9, 10, 9, hair); image.setRGB(8, 10, hair); image.setRGB(15, 9, hair);
        for (int x = 8; x <= 15; x++) image.setRGB(x, (x * 5) % 8, x % 2 == 0 ? light : shade);
        for (int x = 24; x <= 31; x++) for (int y = 8; y <= 15; y++) if ((x + y) % 3 == 0) image.setRGB(x, y, shade);
        face(image, skin, rgb(196, 160, 100), rgb(86, 132, 150), rgb(196, 118, 116));
        // Tired: shadow under the eyes; a smudge of dirt on one cheek.
        image.setRGB(9, 12, shade(skin, -14)); image.setRGB(14, 12, shade(skin, -14));
        image.setRGB(13, 13, rgb(176, 150, 128));
        // The tail: a band at the back of the head, then the hair down the back to the shoulder blades.
        fill(image, 27, 13, 28, 13, band);
        fill(image, 35, 20, 36, 25, hair); image.setRGB(35, 26, shade); image.setRGB(36, 22, shade); image.setRGB(35, 24, light);
        // On the outer layer: the hair's volume over the crown and back only (tied back, the sides lie flat).
        fill(image, 40, 0, 47, 7, hair);
        fill(image, 56, 8, 63, 13, hair); fill(image, 59, 14, 60, 15, hair);
        fill(image, 59, 13, 60, 13, band);
        for (int x = 40; x <= 47; x++) image.setRGB(x, (x * 3) % 8, shade);
        // The jacket, open down the front over the red top; a zip edge either side; chest pockets; patches.
        fill(image, 22, 20, 25, 31, top);
        fill(image, 23, 20, 24, 21, skin);
        fill(image, 22, 20, 22, 31, dark); fill(image, 25, 20, 25, 31, dark);
        fill(image, 20, 23, 21, 25, dark); fill(image, 26, 23, 27, 25, dark);
        fill(image, 20, 23, 21, 23, khaki); fill(image, 26, 23, 27, 23, khaki);
        fill(image, 26, 28, 27, 29, khaki); image.setRGB(26, 28, shade(khaki, 14));          // a patch near the hem
        fill(image, 16, 31, 39, 31, dark);                                                   // the hem
        fill(image, 33, 24, 35, 26, khaki); image.setRGB(34, 25, shade(khaki, -16));         // a patch on the back
        // The sleeves: turned up once at the wrist, a patch at one elbow, the hands.
        for (int[] arm : ARMS) {
            fill(image, arm[0], arm[1] + 4 + 9, arm[0] + 15, arm[1] + 4 + 10, khaki);
            fill(image, arm[0], arm[1] + 4 + 11, arm[0] + 15, arm[1] + 4 + 11, skin);
        }
        fill(image, 40, 26, 42, 28, khaki);
        // The collar, standing on the outer layer at the shoulders, open at the throat.
        fill(image, 20, 36, 21, 37, dark); fill(image, 26, 36, 27, 37, dark);
        image.setRGB(21, 36, jacket); image.setRGB(26, 36, jacket);
        fill(image, 32, 36, 39, 36, dark);
        // Trousers: a seam, patched knees; the boots worn pale at the toes.
        for (int[] leg : LEGS) {
            fill(image, leg[0] + 5, leg[1] + 4, leg[0] + 5, leg[1] + 12, shade(trousers, -8));
            fill(image, leg[0] + 4, leg[1] + 8, leg[0] + 7, leg[1] + 9, shade(trousers, 22));
            fill(image, leg[0], leg[1] + 13, leg[0] + 15, leg[1] + 13, bootDark);
            fill(image, leg[0] + 4, leg[1] + 15, leg[0] + 7, leg[1] + 15, shade(boot, 26));
        }
        weave(image, random, 16, 20, 39, 31, 3);
        weave(image, random, 0, 20, 15, 31, 2);
        weave(image, random, 32, 52, 47, 63, 2);
        weave(image, random, 40, 20, 55, 31, 3);
        weave(image, random, 0, 0, 31, 7, 3);
        return image;
    }

    // ------------------------------------------------------------------
    // Noah's glasses (item horn_rimmed_glasses): a tortoiseshell frame, a faint lens, and the inventory icon
    // ------------------------------------------------------------------

    /** Dark tortoiseshell: near-black brown with amber flecks. */
    private static BufferedImage glassesFrame() {
        Random random = new Random(1962);
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        fill(image, 0, 0, 15, 15, rgb(34, 22, 16));
        for (int i = 0; i < 40; i++) image.setRGB(random.nextInt(16), random.nextInt(16), random.nextBoolean() ? rgb(92, 54, 26) : rgb(60, 36, 20));
        return image;
    }

    /** Glass with a faint cool tint, mostly see-through, a highlight in one corner. */
    private static BufferedImage glassesLens() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        fill(image, 0, 0, 15, 15, argb(56, 200, 220, 236));
        for (int i = 0; i < 5; i++) image.setRGB(2 + i, 2 + i / 2, argb(130, 255, 255, 255));
        return image;
    }

    /** The inventory icon: the glasses seen from the front, heavy brow bars, two lenses and the bridge. */
    private static BufferedImage glassesIcon() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        int frame = rgb(40, 26, 18), fleck = rgb(96, 58, 28), lens = argb(120, 196, 218, 236), shine = argb(200, 255, 255, 255);
        for (int side = 0; side < 2; side++) {
            int x0 = side == 0 ? 1 : 9;
            fill(image, x0, 5, x0 + 5, 6, frame);          // the heavy top of the rim
            fill(image, x0, 7, x0, 9, frame); fill(image, x0 + 5, 7, x0 + 5, 9, frame);
            fill(image, x0 + 1, 10, x0 + 4, 10, frame);    // the thinner bottom
            fill(image, x0 + 1, 7, x0 + 4, 9, lens);
            image.setRGB(x0 + 1, 7, shine);
            image.setRGB(x0 + 2, 5, fleck); image.setRGB(x0 + 4, 6, fleck);
        }
        fill(image, 7, 6, 8, 6, frame);                    // the bridge
        image.setRGB(0, 6, frame); image.setRGB(15, 6, frame);   // the hinges
        return image;
    }

    /** A flannel check: dark bands every four pixels both ways (darker where they cross), a pale thread beside them. */
    private static void plaid(BufferedImage image, int x0, int y0, int x1, int y1, int base, int band, int thread) {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            if ((image.getRGB(x, y) >>> 24) == 0) continue;
            boolean bx = Math.floorMod(x - x0, 4) == 1, by = Math.floorMod(y - y0, 4) == 1;
            int c = bx && by ? shade(band, -16) : bx || by ? band : base;
            if (Math.floorMod(x - x0, 4) == 3 && Math.floorMod(y - y0, 2) == 0) c = thread;
            image.setRGB(x, y, c);
        }
    }

    /** Clears a box of the outer layer to see-through, so only what's drawn on it afterwards stands proud. */
    private static void clearLayer(BufferedImage image, int x, int y, int width, int depth, int height) {
        int clear = 0;
        fill(image, x + depth, y, x + depth + 2 * width - 1, y + depth - 1, clear);
        fill(image, x, y + depth, x + 2 * (depth + width) - 1, y + depth + height - 1, clear);
    }

    /**
     * Peter Petrelli: dark chin-length hair parted just off centre and falling either side of his face to the jaw, the
     * fringe swept down over his right eye; fair skin, dark eyes; all in black, an open jacket over a black tee, dark
     * jeans and black boots. The hair's volume and the strands framing his face are on the outer layer.
     */
    private static BufferedImage peter() {
        Random random = new Random(2006);
        int skin = rgb(232, 196, 170), jacket = rgb(22, 22, 26), tee = rgb(44, 44, 50), jeans = rgb(34, 38, 50), boot = rgb(18, 16, 16);
        BufferedImage image = figure(skin, jacket, 12, jeans, boot);
        int hair = rgb(48, 34, 28), dark = rgb(30, 21, 17), light = rgb(76, 56, 42);
        // The head: hair over the crown, all down the back to the neck, and over the ears to the jaw on both sides.
        fill(image, 8, 0, 15, 7, hair);
        fill(image, 24, 8, 31, 15, hair);
        fill(image, 0, 8, 7, 14, hair); fill(image, 16, 8, 23, 14, hair);
        for (int x = 0; x <= 31; x++) for (int y = 8; y <= 15; y++)
            if ((x < 8 || x > 15) && (image.getRGB(x, y) == hair) && (x * 3 + y) % 5 == 0) image.setRGB(x, y, dark);
        for (int x = 8; x <= 15; x++) image.setRGB(x, (x * 5) % 8, light);
        face(image, skin, dark, rgb(66, 46, 32), rgb(178, 126, 112));
        // The front: the parting just off centre, the fringe falling across his brow and over his right eye, the sides
        // framing his face down to the jaw.
        fill(image, 8, 8, 15, 8, hair);
        fill(image, 8, 9, 10, 9, hair); fill(image, 13, 9, 15, 9, hair);
        image.setRGB(11, 9, shade(skin, -10)); image.setRGB(12, 9, skin);
        image.setRGB(9, 10, hair); image.setRGB(10, 10, dark); image.setRGB(8, 10, hair); image.setRGB(15, 10, hair);
        for (int y = 11; y <= 13; y++) { image.setRGB(8, y, hair); image.setRGB(15, y, hair); }
        image.setRGB(8, 14, dark); image.setRGB(15, 14, dark);
        image.setRGB(9, 11, dark);   // the fringe's tip across his right eye
        // Outer layer: strands framing the face and lying over the crown, sides and back; the face itself clear.
        clearLayer(image, HAT_X, HAT_Y, 8, 8, 8);
        fill(image, 40, 0, 47, 7, hair);
        fill(image, 32, 8, 39, 13, hair); fill(image, 48, 8, 55, 13, hair); fill(image, 56, 8, 63, 15, hair);
        fill(image, 40, 8, 47, 8, hair); fill(image, 40, 9, 42, 9, hair); fill(image, 45, 9, 47, 9, hair);
        for (int y = 10; y <= 13; y++) { image.setRGB(40, y, hair); image.setRGB(47, y, hair); }
        image.setRGB(41, 10, dark);
        for (int x = 32; x <= 63; x++) for (int y = 0; y <= 15; y++) {
            int c = image.getRGB(x, y);
            if ((c >>> 24) != 0 && (x + y * 3) % 6 == 0) image.setRGB(x, y, dark);
            if ((c >>> 24) != 0 && (x * 2 + y) % 9 == 0) image.setRGB(x, y, light);
        }
        // The black tee under the open jacket, the jacket's edges catching the light, its hem.
        fill(image, 22, 20, 25, 31, tee);
        fill(image, 21, 20, 21, 31, shade(jacket, 16)); fill(image, 26, 20, 26, 31, shade(jacket, 16));
        fill(image, 22, 20, 25, 20, skin); image.setRGB(22, 21, skin); image.setRGB(25, 21, skin);
        fill(image, 16, 31, 39, 31, shade(jacket, -6));
        // Collar and lapel edges standing off the jacket.
        fill(image, 20, 36, 21, 38, shade(jacket, 10)); fill(image, 26, 36, 27, 38, shade(jacket, 10));
        image.setRGB(21, 39, jacket); image.setRGB(26, 39, jacket);
        // Cuffs and hands; a worn seam down the jeans; boots.
        for (int[] arm : ARMS) {
            fill(image, arm[0], arm[1] + 4 + 10, arm[0] + 15, arm[1] + 4 + 10, shade(jacket, 8));
            fill(image, arm[0], arm[1] + 4 + 11, arm[0] + 15, arm[1] + 4 + 11, skin);
        }
        for (int[] leg : LEGS) {
            fill(image, leg[0] + 5, leg[1] + 4, leg[0] + 5, leg[1] + 12, shade(jeans, 12));
            fill(image, leg[0], leg[1] + 13, leg[0] + 15, leg[1] + 15, boot);
        }
        weave(image, random, 16, 20, 39, 31, 3);
        weave(image, random, 0, 20, 15, 31, 3);
        weave(image, random, 16, 52, 31, 63, 3);
        weave(image, random, 40, 20, 55, 31, 2);
        weave(image, random, 32, 52, 47, 63, 2);
        return image;
    }

    /**
     * Sylar: short near-black hair, a little ruffled on top; heavy dark brows angled down toward the nose over dark eyes;
     * dark stubble on the jaw, chin and lip; a long charcoal coat (its skirts over the thighs on the outer layer) open
     * over a dark grey collared shirt; dark trousers, black shoes; the watchmaker's silver watch on his left wrist.
     */
    private static BufferedImage sylar() {
        Random random = new Random(1942);
        int skin = rgb(210, 168, 140), coat = rgb(28, 29, 34), shirt = rgb(62, 64, 70), trousers = rgb(30, 31, 36), shoe = rgb(15, 15, 17);
        BufferedImage image = figure(skin, coat, 12, trousers, shoe);
        int hair = rgb(24, 19, 17), dark = rgb(12, 10, 9), light = rgb(48, 40, 36);
        int stubble = rgb(138, 108, 94), stubbleDark = rgb(116, 90, 80);
        // Hair: the crown, cut short at the sides (above the ears) and the back.
        fill(image, 8, 0, 15, 7, hair);
        for (int x = 8; x <= 15; x++) image.setRGB(x, (x * 3) % 8, x % 2 == 0 ? light : dark);
        fill(image, 24, 8, 31, 12, hair); fill(image, 25, 13, 30, 13, stubbleDark);
        fill(image, 0, 8, 7, 10, hair); fill(image, 16, 8, 23, 10, hair);
        // The front: a low hairline with a slight peak, a few strands ruffled forward.
        fill(image, 8, 8, 15, 8, hair);
        image.setRGB(8, 9, hair); image.setRGB(15, 9, hair); image.setRGB(11, 9, hair); image.setRGB(12, 9, dark);
        face(image, skin, dark, rgb(40, 30, 24), rgb(150, 100, 90));
        // The brows: heavy and dark, the inner ends low over the eyes; the eyes dark and close-set.
        fill(image, 9, 10, 10, 10, dark); fill(image, 13, 10, 14, 10, dark);
        image.setRGB(8, 10, hair); image.setRGB(15, 10, hair);
        image.setRGB(10, 11, rgb(26, 20, 16)); image.setRGB(13, 11, rgb(26, 20, 16));
        image.setRGB(9, 11, rgb(226, 222, 212)); image.setRGB(14, 11, rgb(226, 222, 212));
        // Stubble: the jaw, the chin, the upper lip, and down the sides of the face.
        for (int x = 8; x <= 15; x++) { image.setRGB(x, 15, stubbleDark); if (x < 10 || x > 13) image.setRGB(x, 14, stubble); }
        fill(image, 10, 13, 13, 13, stubble);
        fill(image, 10, 14, 13, 14, rgb(140, 92, 84));
        image.setRGB(8, 13, stubble); image.setRGB(15, 13, stubble);
        fill(image, 0, 14, 7, 15, stubble); fill(image, 16, 14, 23, 15, stubble);
        // The shirt's collar and front under the open coat, the coat's edges and its belt line.
        fill(image, 22, 20, 25, 31, shirt);
        image.setRGB(22, 20, shade(shirt, 24)); image.setRGB(25, 20, shade(shirt, 24));
        fill(image, 23, 20, 24, 20, skin);
        for (int y = 22; y <= 30; y += 3) image.setRGB(24, y, rgb(30, 30, 34));
        fill(image, 21, 20, 21, 31, shade(coat, 14)); fill(image, 26, 20, 26, 31, shade(coat, 14));
        // Coat collar standing up on the outer layer, and its skirts over the thighs.
        clearLayer(image, JACKET_X, JACKET_Y, 8, 4, 12);
        fill(image, 20, 36, 21, 39, shade(coat, 8)); fill(image, 26, 36, 27, 39, shade(coat, 8));
        fill(image, 16, 44, 39, 47, coat);
        for (int[] pants : PANTS) {
            clearLayer(image, pants[0], pants[1], 4, 4, 12);
            fill(image, pants[0], pants[1] + 4, pants[0] + 15, pants[1] + 9, coat);
            fill(image, pants[0], pants[1] + 9, pants[0] + 15, pants[1] + 9, shade(coat, -8));
        }
        // Cuffs, hands, and the watch: a silver face on the left wrist.
        for (int[] arm : ARMS) {
            fill(image, arm[0], arm[1] + 4 + 10, arm[0] + 15, arm[1] + 4 + 10, shade(coat, -6));
            fill(image, arm[0], arm[1] + 4 + 11, arm[0] + 15, arm[1] + 4 + 11, skin);
        }
        fill(image, 36, 62, 39, 62, rgb(70, 70, 74));
        fill(image, 37, 62, 38, 62, rgb(176, 172, 160)); image.setRGB(37, 62, rgb(226, 220, 196));
        weave(image, random, 16, 20, 39, 31, 2);
        weave(image, random, 0, 20, 15, 31, 2);
        weave(image, random, 16, 52, 31, 63, 2);
        weave(image, random, 40, 20, 55, 31, 2);
        weave(image, random, 32, 52, 47, 63, 2);
        weave(image, random, 0, 0, 31, 7, 2);
        return image;
    }

    /**
     * Ted Sprague, as the user's reference shows him: a brown trucker cap with a mesh back pulled low; shaggy brown hair to
     * the jaw sticking out under it; a full brown beard; an open red-brown plaid flannel over a brown tee; worn blue jeans;
     * brown work boots. The cap's crown and band are on the outer layer.
     *
     * <p>The head is drawn to read at a glance, because the dialogue box shows it big: four tones that never run together,
     * lightest to darkest the cap, the skin, the beard and the hair; the forehead in the brim's shadow under low, heavy
     * brows; whites to the eyes; the beard on the cheeks and jaw with the moustache over the mouth. (December 2026: the
     * first face had cap, hair and beard in one brown and a pale patch on the cap that read as a stripe; the user called
     * it a smear.)
     */
    private static BufferedImage ted() {
        Random random = new Random(1977);
        int skin = rgb(224, 176, 148), tee = rgb(94, 66, 46), jeans = rgb(56, 68, 92), boot = rgb(74, 50, 32);
        int flannel = rgb(120, 58, 46), band = rgb(70, 36, 30), thread = rgb(156, 128, 96);
        BufferedImage image = figure(skin, flannel, 12, jeans, boot);
        int hair = rgb(58, 40, 29), hairLight = rgb(84, 60, 42), brow = rgb(44, 30, 22);
        int beard = rgb(108, 72, 46), beardDark = rgb(78, 52, 34), beardLight = rgb(130, 92, 62), stubble = rgb(168, 122, 92);
        int cap = rgb(140, 104, 68), capLight = rgb(162, 124, 84), capEdge = rgb(112, 80, 52), brim = rgb(74, 50, 32);
        int mesh = rgb(182, 166, 138), meshDark = rgb(116, 98, 76);
        int shadow = rgb(182, 132, 104), nose = shade(skin, -22), noseLit = shade(skin, -10);
        int white = rgb(236, 232, 224), iris = rgb(72, 52, 36), mouth = rgb(112, 58, 50);

        // Hair all over under the cap: shaggy at the sides and the back, down past the ears to the jaw.
        fill(image, 8, 0, 15, 7, hair);
        fill(image, 0, 8, 7, 15, hair); fill(image, 16, 8, 23, 15, hair); fill(image, 24, 8, 31, 15, hair);
        for (int x = 0; x <= 31; x++) for (int y = 8; y <= 15; y++)
            if ((x < 8 || x > 15) && (x * 3 + y * 2) % 5 == 0) image.setRGB(x, y, hairLight);
        // The beard down the sides of the jaw, toward the face (the right side's front edge is x 7, the left's x 16).
        fill(image, 3, 13, 7, 15, beard); fill(image, 5, 12, 7, 12, beard);
        fill(image, 16, 13, 20, 15, beard); fill(image, 16, 12, 18, 12, beard);
        image.setRGB(4, 15, beardDark); image.setRGB(6, 13, beardDark); image.setRGB(17, 14, beardDark); image.setRGB(19, 15, beardDark);

        // The face, row by row (x 8..15): hair under the cap (hidden by it); the forehead in the brim's shadow, low heavy
        // brows; the eyes; the nose between the beard's edge on his cheeks; the moustache over the mouth; the chin's beard.
        fill(image, 8, 8, 15, 10, hair);
        int[][] rows = {
                {hairLight, brow, brow, shadow, shadow, brow, brow, hairLight},
                {hair, white, iris, skin, skin, iris, white, hair},
                {beard, stubble, skin, noseLit, nose, skin, stubble, beard},
                {beard, beard, beardDark, mouth, mouth, beardDark, beard, beard},
                {beardDark, beard, beard, beardLight, beardLight, beard, beard, beardDark}};
        for (int r = 0; r < rows.length; r++) for (int c = 0; c < 8; c++) image.setRGB(8 + c, 11 + r, rows[r][c]);

        // The cap on the outer layer. The crown: the panel over the front half, mesh over the back, a button on top (the
        // top face's row 7 meets the front).
        clearLayer(image, HAT_X, HAT_Y, 8, 8, 8);
        fill(image, 40, 4, 47, 7, cap);
        fill(image, 40, 0, 47, 3, mesh);
        for (int x = 40; x <= 47; x++) for (int y = 0; y <= 3; y++) if ((x + y) % 2 == 0) image.setRGB(x, y, meshDark);
        image.setRGB(43, 4, capLight); image.setRGB(44, 4, capEdge);
        // The front: a lighter top row, the panel, then the brim low over his eyes.
        fill(image, 40, 8, 47, 8, capLight);
        fill(image, 40, 9, 47, 9, cap);
        fill(image, 40, 10, 47, 10, brim);
        image.setRGB(40, 8, cap); image.setRGB(47, 8, cap); image.setRGB(40, 9, capEdge); image.setRGB(47, 9, capEdge);
        // The sides: the panel toward the front, mesh toward the back, and the cap's edge along the bottom (the right
        // side's front is x 39, the left's x 48).
        fill(image, 36, 8, 39, 9, cap); fill(image, 48, 8, 51, 9, cap);
        fill(image, 32, 8, 35, 9, mesh); fill(image, 52, 8, 55, 9, mesh);
        fill(image, 56, 8, 63, 9, mesh);
        for (int x = 32; x <= 63; x++) for (int y = 8; y <= 9; y++)
            if (image.getRGB(x, y) == mesh && (x + y) % 2 == 0) image.setRGB(x, y, meshDark);
        fill(image, 32, 10, 39, 10, capEdge); fill(image, 48, 10, 63, 10, capEdge);
        fill(image, 59, 10, 60, 10, 0);   // the strap's gap at the back, the hair showing through
        image.setRGB(39, 10, brim); image.setRGB(48, 10, brim);
        // Hair sticking out under it all round the sides and the back, in uneven tufts; two at the corners of the face.
        for (int x = 32; x <= 63; x++) {
            if (x >= 40 && x <= 47) continue;
            if ((x * 7) % 5 != 0) image.setRGB(x, 11, (x % 4 == 0) ? hairLight : hair);
            if ((x * 5) % 7 < 2) image.setRGB(x, 12, hair);
        }
        image.setRGB(40, 11, hair); image.setRGB(47, 11, hair);
        // The flannel: checked all over the shirt and sleeves, open down the front over the brown tee, the collar open.
        plaid(image, 16, 20, 39, 31, flannel, band, thread);
        for (int[] arm : ARMS) plaid(image, arm[0], arm[1], arm[0] + 15, arm[1] + 4 + 10, flannel, band, thread);
        fill(image, 22, 20, 25, 31, tee);
        fill(image, 23, 20, 24, 21, skin);
        fill(image, 21, 20, 21, 31, shade(flannel, 18)); fill(image, 26, 20, 26, 31, shade(flannel, 18));
        clearLayer(image, JACKET_X, JACKET_Y, 8, 4, 12);
        fill(image, 20, 36, 21, 38, flannel); fill(image, 26, 36, 27, 38, flannel);
        image.setRGB(21, 36, thread); image.setRGB(26, 36, thread);
        for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 4 + 11, arm[0] + 15, arm[1] + 4 + 11, skin);
        // Worn jeans (paler down the thighs), brown boots.
        for (int[] leg : LEGS) {
            fill(image, leg[0], leg[1] + 5, leg[0] + 15, leg[1] + 8, shade(jeans, 14));
            fill(image, leg[0], leg[1] + 13, leg[0] + 15, leg[1] + 15, boot);
            fill(image, leg[0], leg[1] + 15, leg[0] + 15, leg[1] + 15, shade(boot, -24));
        }
        weave(image, random, 0, 20, 15, 31, 4);
        weave(image, random, 16, 52, 31, 63, 4);
        weave(image, random, 22, 20, 25, 31, 3);
        // A little grain in the hair and the cap's cloth; the face stays clean so it reads.
        weave(image, random, 0, 0, 7, 15, 3);
        weave(image, random, 16, 0, 31, 15, 3);
        weave(image, random, 8, 0, 15, 7, 3);
        weave(image, random, 32, 0, 63, 12, 4);
        return image;
    }

    // ------------------------------------------------------------------
    // The Last Day's neighbours: Guynorman and Theresa
    // ------------------------------------------------------------------

    /**
     * Guynorman, a neighbour from the Odessa Arms on his day off: sandy-brown hair cut short, a friendly open face with a
     * day's stubble; a teal polo shirt with a white-tipped collar, khaki chinos with a brown belt, white sneakers, and a
     * cheap black watch on his left wrist.
     */
    private static BufferedImage guynorman() {
        Random random = new Random(2201);
        int skin = rgb(230, 190, 160), polo = rgb(38, 132, 138), khaki = rgb(190, 168, 124), shoe = rgb(236, 234, 228);
        BufferedImage image = figure(skin, polo, 5, khaki, shoe);
        int hair = rgb(142, 104, 66), dark = rgb(110, 78, 48), light = rgb(170, 132, 88);
        shortHair(image, hair, 1);
        image.setRGB(14, 9, hair); image.setRGB(15, 9, hair); image.setRGB(8, 9, hair);
        for (int x = 8; x <= 15; x++) image.setRGB(x, (x * 3 + 1) % 8, light);
        face(image, skin, dark, rgb(96, 120, 70), rgb(186, 128, 112));
        // A smile, crow's feet, and a day's stubble along the jaw.
        image.setRGB(10, 14, rgb(176, 110, 98)); image.setRGB(13, 14, rgb(176, 110, 98)); fill(image, 11, 14, 12, 14, rgb(232, 220, 210));
        image.setRGB(8, 11, shade(skin, -14)); image.setRGB(15, 11, shade(skin, -14));
        int stubble = rgb(196, 160, 132);
        for (int x = 8; x <= 15; x++) if (x % 2 == 1) image.setRGB(x, 15, stubble);
        fill(image, 0, 14, 7, 15, stubble); fill(image, 16, 14, 23, 15, stubble);
        // The polo: a white-tipped collar, a placket with two buttons, a sleeve band.
        int collar = shade(polo, -24);
        fill(image, 21, 20, 26, 20, collar); image.setRGB(21, 21, collar); image.setRGB(26, 21, collar);
        fill(image, 22, 20, 25, 20, rgb(240, 240, 236));
        fill(image, 23, 21, 24, 23, skin); image.setRGB(23, 24, collar); image.setRGB(24, 24, collar);
        image.setRGB(24, 22, rgb(236, 236, 232)); image.setRGB(24, 24, rgb(236, 236, 232));
        for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 4 + 4, arm[0] + 15, arm[1] + 4 + 4, shade(polo, -18));
        // A brown belt at the waist, a crease down each leg, sneaker soles.
        fill(image, 16, 31, 39, 31, rgb(92, 62, 38));
        image.setRGB(23, 31, rgb(196, 178, 120));
        for (int[] leg : LEGS) {
            fill(image, leg[0] + 5, leg[1] + 4, leg[0] + 5, leg[1] + 12, shade(khaki, -16));
            fill(image, leg[0], leg[1] + 15, leg[0] + 15, leg[1] + 15, rgb(196, 194, 188));
        }
        // The watch on his left wrist.
        fill(image, 36, 62, 39, 62, rgb(24, 24, 26)); image.setRGB(37, 62, rgb(150, 160, 170));
        weave(image, random, 16, 20, 39, 31, 3);
        weave(image, random, 40, 20, 55, 31, 3);
        weave(image, random, 32, 52, 47, 63, 3);
        weave(image, random, 0, 20, 15, 31, 2);
        weave(image, random, 16, 52, 31, 63, 2);
        weave(image, random, 0, 0, 31, 7, 3);
        return image;
    }

    /**
     * Theresa, his wife: dark curly hair to the shoulders, a mustard cardigan open over a white top, blue jeans and brown
     * flats. Her curls stand off the head on the outer layer.
     */
    private static BufferedImage theresa() {
        Random random = new Random(2202);
        int skin = rgb(204, 156, 122), top = rgb(238, 236, 230), cardigan = rgb(206, 156, 52), jeans = rgb(64, 86, 128), shoe = rgb(110, 72, 44);
        BufferedImage image = figure(skin, cardigan, 12, jeans, shoe);
        int hair = rgb(44, 30, 24), dark = rgb(26, 18, 14), light = rgb(76, 52, 40);
        fill(image, 8, 0, 15, 7, hair);
        fill(image, 0, 8, 7, 15, hair); fill(image, 16, 8, 23, 15, hair); fill(image, 24, 8, 31, 15, hair);
        fill(image, 8, 8, 15, 8, hair); image.setRGB(8, 9, hair); image.setRGB(15, 9, hair); image.setRGB(9, 9, hair);
        for (int y = 10; y <= 14; y++) { image.setRGB(8, y, hair); image.setRGB(15, y, hair); }
        face(image, skin, dark, rgb(70, 46, 30), rgb(170, 96, 92));
        // Curls everywhere: a dark speckle through the hair, and the volume on the outer layer.
        for (int x = 0; x <= 31; x++) for (int y = 0; y <= 15; y++)
            if (image.getRGB(x, y) == hair && (x * 3 + y * 5) % 7 < 2) image.setRGB(x, y, (x + y) % 2 == 0 ? dark : light);
        box(image, HAT_X, HAT_Y, 8, 8, 8, hair);
        fill(image, 41, 9, 46, 15, 0);
        fill(image, 40, 11, 47, 15, 0);
        fill(image, 32, 14, 39, 15, 0); fill(image, 48, 14, 55, 15, 0);
        for (int x = 32; x <= 63; x++) for (int y = 0; y <= 15; y++) {
            int c = image.getRGB(x, y);
            if ((c >>> 24) != 0 && (x + y * 3) % 4 == 0) image.setRGB(x, y, dark);
            if ((c >>> 24) != 0 && (x * 5 + y) % 9 == 0) image.setRGB(x, y, light);
        }
        // The white top inside the open cardigan, and the cardigan's ribbed hem and cuffs.
        fill(image, 22, 20, 25, 31, top);
        fill(image, 23, 20, 24, 21, skin);
        fill(image, 21, 20, 21, 31, shade(cardigan, -22)); fill(image, 26, 20, 26, 31, shade(cardigan, -22));
        for (int x = 16; x <= 39; x += 2) image.setRGB(x, 31, shade(cardigan, -26));
        for (int[] arm : ARMS) {
            fill(image, arm[0], arm[1] + 4 + 10, arm[0] + 15, arm[1] + 4 + 10, shade(cardigan, -20));
            fill(image, arm[0], arm[1] + 4 + 11, arm[0] + 15, arm[1] + 4 + 11, skin);
        }
        for (int[] leg : LEGS) fill(image, leg[0], leg[1] + 14, leg[0] + 15, leg[1] + 15, shoe);
        weave(image, random, 16, 20, 39, 31, 4);
        weave(image, random, 40, 20, 55, 31, 4);
        weave(image, random, 32, 52, 47, 63, 4);
        weave(image, random, 0, 20, 15, 31, 3);
        weave(image, random, 16, 52, 31, 63, 3);
        return image;
    }

    // ------------------------------------------------------------------
    // Dust and blood, laid over everyone the Last Day's wave reaches (render/LastDayGrimeLayer)
    // ------------------------------------------------------------------

    /** The skin regions of a 64x64 player and a villager, as x0, y0, x1, y1: where dust settles. */
    private static final int[][] PLAYER_PARTS = {{0, 0, 31, 15}, {32, 0, 63, 15}, {0, 16, 55, 31}, {0, 32, 55, 47}, {16, 48, 63, 63}, {0, 48, 15, 63}};
    private static final int[][] VILLAGER_PARTS = {{0, 0, 31, 17}, {32, 0, 63, 17}, {24, 0, 31, 5}, {16, 20, 43, 37}, {0, 38, 35, 63}, {40, 20, 63, 45}, {0, 20, 15, 37}};
    /** Where blood lands: a cut on the forehead, a graze on an arm, a smear on the chest (x, y, size). */
    private static final int[][] PLAYER_BLOOD = {{10, 9, 2}, {13, 8, 1}, {45, 24, 2}, {37, 55, 1}, {23, 23, 2}, {42, 28, 1}};
    private static final int[][] VILLAGER_BLOOD = {{10, 11, 2}, {13, 10, 1}, {8, 46, 2}, {47, 28, 2}, {12, 52, 1}, {26, 26, 1}};

    /**
     * Grey-brown dust: fine grit everywhere, thicker in clumps, heaviest on the tops of things (the crown, the shoulders) and
     * round the feet. See-through where it isn't; the layer is drawn translucent and faded in by how long ago the wave hit.
     */
    private static BufferedImage dust(int[][] parts, long seed) {
        Random random = new Random(seed);
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        int[] tones = {0x8A8478, 0x9C958A, 0x6E685E, 0xB0A896, 0x7C6E5E};
        for (int[] r : parts)
            for (int y = r[1]; y <= r[3]; y++)
                for (int x = r[0]; x <= r[2]; x++) {
                    // Heavier near the top of each part's strip (what faces up) and in clumps.
                    double top = 1 - (y - r[1]) / (double) Math.max(1, r[3] - r[1]);
                    double clump = Math.sin(x * 1.7 + seed) * Math.cos(y * 1.3 - seed) * 0.5 + 0.5;
                    double p = 0.28 + 0.3 * top + 0.35 * clump;
                    if (random.nextDouble() > p) continue;
                    int tone = tones[random.nextInt(tones.length)];
                    int alpha = 70 + random.nextInt(110) + (int) (60 * clump);
                    image.setRGB(x, y, Math.min(255, alpha) << 24 | tone);
                }
        return image;
    }

    /**
     * Peter after the fight with Sylar: soot smeared over his face, hands and clothes (heaviest down the front), and blood
     * from cuts on his face and through his shirt. Drawn over his own skin.
     */
    private static BufferedImage peterWorn() {
        BufferedImage image = peter();
        Random random = new Random(1414);
        for (int y = 0; y < 64; y++)
            for (int x = 0; x < 64; x++) {
                int c = image.getRGB(x, y);
                if ((c >>> 24) == 0) continue;
                // Smears, not noise: soot lies in streaks and patches.
                double streak = Math.sin(x * 0.9 + y * 0.35) * Math.cos(y * 0.6 - x * 0.2) * 0.5 + 0.5;
                double k = 0.18 + 0.5 * streak * streak + random.nextDouble() * 0.15;
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                int soot = 0x1E1A18;
                r = (int) (r * (1 - k) + ((soot >> 16) & 255) * k);
                g = (int) (g * (1 - k) + ((soot >> 8) & 255) * k);
                b = (int) (b * (1 - k) + (soot & 255) * k);
                image.setRGB(x, y, (c & 0xFF000000) | r << 16 | g << 8 | b);
            }
        BufferedImage cuts = blood(PLAYER_BLOOD, 1415);
        BufferedImage more = blood(new int[][] {{11, 9, 1}, {9, 13, 1}, {22, 24, 2}, {24, 28, 1}, {44, 23, 1}, {36, 55, 1}}, 1416);
        for (BufferedImage layer : new BufferedImage[] {cuts, more})
            for (int y = 0; y < 64; y++)
                for (int x = 0; x < 64; x++) {
                    int c = layer.getRGB(x, y), a = c >>> 24;
                    if (a == 0 || (image.getRGB(x, y) >>> 24) == 0) continue;
                    int under = image.getRGB(x, y);
                    double k = a / 255.0;
                    int r = (int) (((under >> 16) & 255) * (1 - k) + ((c >> 16) & 255) * k);
                    int g = (int) (((under >> 8) & 255) * (1 - k) + ((c >> 8) & 255) * k);
                    int b = (int) ((under & 255) * (1 - k) + (c & 255) * k);
                    image.setRGB(x, y, (under & 0xFF000000) | r << 16 | g << 8 | b);
                }
        return image;
    }

    /**
     * Peter at home, after the way back: his own look, a shade paler, the tee torn open where the sword went through (low
     * on the front, and its way out on the back of the jacket), and under the tears the bandage wrapped round his middle:
     * off-white bands with grey edges between them and one dull mark where the wound is.
     */
    private static BufferedImage peterBandaged() {
        BufferedImage image = peter();
        // Pale: the skin a little whiter and greyer (only skin-toned pixels: the face, the neck, the hands).
        for (int y = 0; y < 64; y++)
            for (int x = 0; x < 64; x++) {
                int c = image.getRGB(x, y);
                if ((c >>> 24) == 0) continue;
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                if (r < 170 || r - b < 30) continue;
                r = (int) (r * 0.9 + 236 * 0.1); g = (int) (g * 0.86 + 226 * 0.14); b = (int) (b * 0.84 + 222 * 0.16);
                image.setRGB(x, y, (c & 0xFF000000) | r << 16 | g << 8 | b);
            }
        int band = rgb(226, 220, 204), edge = rgb(168, 162, 150), mark = rgb(146, 70, 62), torn = rgb(26, 26, 30);
        // The front: a ragged tear across the lower tee, the bandage showing through in three bands.
        int[][] front = {{22, 25, 25, 29}, {21, 26, 26, 28}};
        for (int[] r : front) fill(image, r[0], r[1], r[2], r[3], band);
        for (int x = 21; x <= 26; x++) { image.setRGB(x, 27, edge); }
        image.setRGB(22, 25, torn); image.setRGB(25, 29, torn); image.setRGB(21, 26, torn); image.setRGB(26, 28, torn);
        image.setRGB(24, 26, mark); image.setRGB(23, 27, shade(mark, -10));
        // The sides: the wrap goes round under the jacket, a band showing at each side's hem.
        fill(image, 16, 27, 19, 28, band); fill(image, 28, 27, 31, 28, band);
        fill(image, 16, 28, 19, 28, edge); fill(image, 28, 28, 31, 28, edge);
        // The back: where the blade came out, a smaller tear in the jacket and the bandage under it.
        fill(image, 35, 25, 37, 28, band);
        fill(image, 35, 26, 37, 26, edge);
        image.setRGB(35, 25, torn); image.setRGB(37, 28, torn);
        image.setRGB(36, 27, mark);
        return image;
    }

    /** Blood from cuts the debris made: small dark-red marks with a brighter middle and a run below. */
    private static BufferedImage blood(int[][] marks, long seed) {
        Random random = new Random(seed);
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int[] m : marks) {
            int x = m[0], y = m[1], size = m[2];
            for (int dy = -size; dy <= size; dy++)
                for (int dx = -size; dx <= size; dx++) {
                    if (dx * dx + dy * dy > size * size + 1 || random.nextInt(5) == 0) continue;
                    boolean middle = dx == 0 && dy == 0;
                    image.setRGB(Math.clamp(x + dx, 0, 63), Math.clamp(y + dy, 0, 63), middle ? argb(235, 150, 16, 18) : argb(205, 110, 12, 14));
                }
            // A run down from it.
            for (int k = 1; k <= 1 + random.nextInt(3); k++) image.setRGB(x, Math.min(63, y + size + k), argb(170, 96, 10, 12));
        }
        return image;
    }

    /** Light coming up through Ted: burning eyes, veins of light on his face, arms and chest. */
    private static BufferedImage tedGlow() {
        Random random = new Random(614);
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        int hot = argb(255, 255, 236, 180), warm = argb(255, 255, 196, 110), dim = argb(255, 170, 110, 50);
        // Eyes and mouth burning white (where his skin draws them: the eyes on row 12, the mouth under the moustache).
        image.setRGB(10, 12, hot); image.setRGB(13, 12, hot); image.setRGB(9, 12, warm); image.setRGB(14, 12, warm);
        fill(image, 11, 14, 12, 14, warm);
        // Veins: random walks of light across the skin and through the shirt (on the face, below the cap's brim).
        int[][] regions = {{8, 11, 15, 15}, {0, 8, 7, 15}, {16, 8, 23, 15}, {20, 20, 27, 31}, {44, 20, 47, 31}, {36, 52, 39, 63},
                {40, 20, 43, 31}, {32, 52, 35, 63}, {16, 20, 19, 31}, {28, 20, 31, 31}};
        for (int[] r : regions) {
            for (int vein = 0; vein < 3; vein++) {
                int x = r[0] + random.nextInt(r[2] - r[0] + 1), y = r[1] + random.nextInt(r[3] - r[1] + 1);
                for (int step = 0; step < 6; step++) {
                    image.setRGB(x, y, step < 2 ? hot : step < 4 ? warm : dim);
                    x = Math.max(r[0], Math.min(r[2], x + random.nextInt(3) - 1));
                    y = Math.max(r[1], Math.min(r[3], y + (random.nextBoolean() ? 1 : 0)));
                }
            }
        }
        // His palms, brightest of all.
        for (int[] arm : ARMS) fill(image, arm[0] + 8, arm[1], arm[0] + 11, arm[1] + 3, hot);
        return image;
    }
}
