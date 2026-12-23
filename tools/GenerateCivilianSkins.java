import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

/**
 * Draws Odessa's people (story/actor/CivilianEntity): ordinary men, women, older folk and teenagers in everyday clothes,
 * on the standard 64x64 wide-arm player layout. Each look is put together from parts picked by its own seed: a skin tone,
 * a hairstyle and colour, maybe a beard or a cap, a top (tee, polo, shirt and tie, hoodie, sweater, blazer, cardigan,
 * flannel, denim jacket, tank, dress), trousers, shorts or a skirt, and shoes. Every pixel is drawn here; no downloaded
 * skins.
 *
 * <pre>java tools/GenerateCivilianSkins.java</pre>
 * also writes a contact sheet of every front to {@code build/civilian-skins.png}, to look at.
 */
public final class GenerateCivilianSkins {
    private static final String ROOT = "src/main/resources/assets/heroesevolved/textures/entity/civilian/";
    /** How many crowd looks there are: {@code CivilianEntity.CROWD} must match. */
    static final int COUNT = 48;
    /** The Asylum's people after them (Trello #257), never in the crowd: Hiro, the guide in white, the guide in black. */
    static final int SPECIAL = 6;
    /** The police of the new world's towns, in textures of their own: {@code PoliceOfficerEntity.LOOKS} must match. */
    static final int OFFICERS = 6;

    public static void main(String[] args) throws IOException {
        BufferedImage sheet = new BufferedImage(12 * 72, 5 * 136, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < COUNT + SPECIAL; i++) {
            BufferedImage skin = i < COUNT ? civilian(i) : special(i - COUNT);
            write(skin, ROOT + String.format("civilian_%02d.png", i));
            front(sheet, skin, (i % 12) * 72 + 4, (i / 12) * 136 + 4, 4);
        }
        write(sheet, "build/civilian-skins.png");
        BufferedImage police = new BufferedImage(OFFICERS * 72, 136, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < OFFICERS; i++) {
            BufferedImage skin = officer(i);
            write(skin, ROOT.replace("civilian", "officer") + "officer_" + i + ".png");
            front(police, skin, i * 72 + 4, 4, 4);
        }
        write(police, "build/officer-skins.png");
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
    /** The outer layer's boxes: hat, jacket, sleeves, trouser legs. */
    private static final int HAT_X = 32, HAT_Y = 0, JACKET_X = 16, JACKET_Y = 32;
    private static final int[][] SLEEVES = {{40, 32}, {48, 48}}, PANTS = {{0, 32}, {0, 48}};

    // ------------------------------------------------------------------
    // What people are made of
    // ------------------------------------------------------------------

    private static final int[] SKIN = {rgb(246, 214, 190), rgb(236, 196, 166), rgb(222, 178, 142), rgb(204, 156, 118),
            rgb(176, 124, 88), rgb(150, 100, 68), rgb(116, 76, 52), rgb(88, 58, 40)};
    private static final int[] HAIR = {rgb(30, 24, 22), rgb(58, 40, 28), rgb(96, 64, 40), rgb(136, 96, 58), rgb(214, 180, 112),
            rgb(170, 84, 40), rgb(150, 146, 140), rgb(222, 220, 214)};
    private static final int[] IRIS = {rgb(70, 46, 30), rgb(52, 34, 24), rgb(70, 104, 140), rgb(84, 116, 70), rgb(110, 86, 52)};
    private static final int[] SHIRTS = {rgb(196, 54, 50), rgb(46, 78, 140), rgb(52, 118, 84), rgb(226, 222, 210),
            rgb(232, 192, 70), rgb(120, 70, 130), rgb(60, 60, 64), rgb(220, 120, 60), rgb(110, 160, 196), rgb(150, 40, 60),
            rgb(90, 110, 60), rgb(240, 160, 170), rgb(170, 150, 120), rgb(40, 140, 150)};
    private static final int[] TROUSERS = {rgb(56, 80, 124), rgb(36, 50, 82), rgb(188, 166, 122), rgb(40, 40, 44),
            rgb(110, 110, 114), rgb(96, 74, 54), rgb(70, 90, 70), rgb(130, 150, 178)};
    private static final int[] SHOES = {rgb(236, 234, 228), rgb(34, 30, 30), rgb(110, 72, 44), rgb(150, 150, 156),
            rgb(170, 54, 48), rgb(60, 80, 140)};

    enum Hair { SHORT, BUZZ, PARTED, LONG, PONYTAIL, CURLY, BUN, BALDING }
    enum Top { TEE, POLO, SHIRT_TIE, HOODIE, SWEATER, BLAZER, CARDIGAN, FLANNEL, DENIM, TANK, DRESS }
    enum Bottom { TROUSERS, SHORTS, SKIRT }

    /** Look {@code index}: a person put together from its own seed. */
    static BufferedImage civilian(int index) {
        Random r = new Random(7_001L + index * 7919L);
        boolean woman = index % 2 == 1;
        boolean old = index % 7 == 3;
        int skin = SKIN[r.nextInt(SKIN.length)];
        int hair = old ? HAIR[6 + r.nextInt(2)] : HAIR[r.nextInt(6)];
        // Fair hair goes with fair skin more often than not; dark skin with dark hair.
        if (skin == SKIN[6] || skin == SKIN[7] || skin == SKIN[5]) if (!old) hair = HAIR[r.nextInt(2)];
        Hair style = woman ? new Hair[] {Hair.LONG, Hair.PONYTAIL, Hair.CURLY, Hair.BUN, Hair.SHORT, Hair.LONG}[r.nextInt(6)]
                : old ? new Hair[] {Hair.BALDING, Hair.SHORT, Hair.PARTED}[r.nextInt(3)]
                : new Hair[] {Hair.SHORT, Hair.BUZZ, Hair.PARTED, Hair.CURLY, Hair.SHORT}[r.nextInt(5)];
        Top top = woman ? new Top[] {Top.TEE, Top.SWEATER, Top.CARDIGAN, Top.BLAZER, Top.TANK, Top.DRESS, Top.DENIM, Top.HOODIE, Top.SHIRT_TIE}[r.nextInt(9)]
                : old ? new Top[] {Top.CARDIGAN, Top.SWEATER, Top.SHIRT_TIE, Top.POLO}[r.nextInt(4)]
                : new Top[] {Top.TEE, Top.POLO, Top.SHIRT_TIE, Top.HOODIE, Top.SWEATER, Top.BLAZER, Top.FLANNEL, Top.DENIM}[r.nextInt(8)];
        Bottom bottom = top == Top.DRESS ? Bottom.SKIRT
                : woman && r.nextInt(4) == 0 ? Bottom.SKIRT : !old && r.nextInt(6) == 0 ? Bottom.SHORTS : Bottom.TROUSERS;
        int shirt = SHIRTS[r.nextInt(SHIRTS.length)];
        int legs = TROUSERS[r.nextInt(TROUSERS.length)];
        int shoe = SHOES[r.nextInt(SHOES.length)];
        if (top == Top.SHIRT_TIE || top == Top.BLAZER) shoe = r.nextBoolean() ? SHOES[1] : SHOES[2];

        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        // Skin first, everywhere a body is.
        box(image, 0, 0, 8, 8, 8, skin);
        box(image, 16, 16, 8, 4, 12, skin);
        for (int[] arm : ARMS) box(image, arm[0], arm[1], 4, 4, 12, skin);
        for (int[] leg : LEGS) box(image, leg[0], leg[1], 4, 4, 12, skin);

        legs(image, r, bottom, top == Top.DRESS ? shirt : legs, skin, shoe, woman);
        top(image, r, top, shirt, skin);
        face(image, r, skin, hair, woman, old);
        hair(image, r, style, hair, skin, woman);
        if (!woman && !old && style != Hair.CURLY && r.nextInt(5) == 0) cap(image, SHIRTS[r.nextInt(SHIRTS.length)]);

        weave(image, r, 16, 20, 39, 31, 3);
        weave(image, r, 40, 20, 55, 31, 3);
        weave(image, r, 32, 52, 47, 63, 3);
        weave(image, r, 0, 20, 15, 31, 2);
        weave(image, r, 16, 52, 31, 63, 2);
        weave(image, r, 0, 0, 31, 7, 2);
        return image;
    }

    // ------------------------------------------------------------------
    // The Asylum's people (Trello #257)
    // ------------------------------------------------------------------

    /**
     * 0: Hiro, as the Asylum keeps him: black hair parted, round glasses, a charcoal suit over a white shirt and a narrow
     * dark tie, and a sword in a black scabbard across his back. 1: the guide in white, a long pale robe with a gold belt
     * and gold eyes. 2: the guide in black, ash-pale, in a long black coat over a deep red shirt, with ember eyes. 3 to 5:
     * Noonday's survey men (reborn/ColdRoom), out of the glass: Ned with his red beard, Arlo, who is young, and Wendell, who
     * isn't, in the sun arrays' canvas jackets.
     */
    static BufferedImage special(int which) {
        Random r = new Random(9_100L + which);
        if (which >= 3) return surveyor(r, which - 3);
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
                hair(image, r, Hair.PARTED, hair, skin, false);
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
                hair(image, r, Hair.LONG, hair, skin, true);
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
                hair(image, r, Hair.BUZZ, hair, skin, false);
            }
        }
        weave(image, r, 16, 20, 39, 31, 2);
        weave(image, r, 40, 20, 55, 31, 2);
        weave(image, r, 0, 0, 31, 7, 2);
        return image;
    }

    /**
     * One of three men who went out from Noonday to look for a noise: a pale canvas work jacket with a brass sun on the chest, a
     * bright band round the arms and the back so they could find each other among the mirrors, a lamp's strap across it, heavy
     * boots; and still the frost of the glass on their shoulders and in their hair.
     */
    private static BufferedImage surveyor(Random r, int who) {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        int skin = SKIN[new int[] {0, 6, 3}[who]], hair = new int[] {rgb(178, 74, 30), rgb(30, 24, 22), rgb(150, 146, 140)}[who];
        int canvas = new int[] {rgb(186, 164, 124), rgb(172, 156, 124), rgb(160, 142, 108)}[who], band = rgb(236, 142, 46), brass = rgb(228, 184, 78), strap = rgb(78, 54, 36), rime = rgb(214, 236, 244);
        box(image, 0, 0, 8, 8, 8, skin);
        box(image, 16, 16, 8, 4, 12, skin);
        for (int[] arm : ARMS) box(image, arm[0], arm[1], 4, 4, 12, skin);
        for (int[] leg : LEGS) box(image, leg[0], leg[1], 4, 4, 12, skin);
        legs(image, r, Bottom.TROUSERS, new int[] {rgb(74, 66, 58), rgb(52, 62, 84), rgb(66, 72, 60)}[who], skin, SHOES[2], false);
        torso(image, canvas); sleeves(image, canvas, 11);
        collar(image, shade(canvas, -26));
        // Down the front: the shirt at the neck, the buttons, two square pockets.
        fill(image, 23, 20, 24, 21, new int[] {rgb(120, 40, 36), rgb(226, 222, 210), rgb(58, 82, 104)}[who]);
        for (int y = 23; y < 30; y += 2) image.setRGB(24, y, shade(canvas, -52));
        fill(image, 20, 27, 22, 29, shade(canvas, -16)); fill(image, 25, 27, 27, 29, shade(canvas, -16));
        fill(image, 20, 27, 22, 27, shade(canvas, -34)); fill(image, 25, 27, 27, 27, shade(canvas, -34));
        // The band: round each arm, and across the back.
        for (int[] arm : ARMS) { fill(image, arm[0], arm[1] + 8, arm[0] + 15, arm[1] + 9, band); fill(image, arm[0], arm[1] + 9, arm[0] + 15, arm[1] + 9, shade(band, -34)); }
        fill(image, 32, 23, 39, 24, band); fill(image, 32, 24, 39, 24, shade(band, -34));
        // Noonday's sun, over the heart.
        image.setRGB(26, 23, brass); image.setRGB(25, 23, shade(brass, -40)); image.setRGB(27, 23, shade(brass, -40)); image.setRGB(26, 22, shade(brass, -30)); image.setRGB(26, 24, shade(brass, -30));
        // The strap a lamp hung from.
        for (int i = 0; i < 8; i++) { image.setRGB(20 + i, 20 + i, strap); image.setRGB(39 - i, 20 + i, strap); }
        plainFace(image, skin, shade(hair, -24), IRIS[new int[] {1, 0, 2}[who] % IRIS.length], mix(skin, rgb(150, 86, 80), 0.4F));
        if (who == 0) {
            // A great deal of beard.
            int beard = shade(hair, 6), under = shade(hair, -20);
            fill(image, 8, 13, 15, 15, beard); fill(image, 11, 14, 12, 14, mix(skin, rgb(150, 70, 66), .5F));
            fill(image, 11, 13, 12, 13, under); fill(image, 8, 15, 15, 15, under);
            fill(image, 0, 13, 7, 15, beard); fill(image, 16, 13, 23, 15, beard);
            fill(image, 16, 0, 23, 7, under);
            fill(image, 20, 20, 27, 20, beard); fill(image, 21, 21, 26, 21, beard); fill(image, 22, 22, 25, 22, under);
        } else if (who == 2) {
            // A moustache, and lines.
            fill(image, 10, 13, 13, 13, hair); image.setRGB(9, 14, hair); image.setRGB(14, 14, hair);
            image.setRGB(8, 11, shade(skin, -18)); image.setRGB(15, 11, shade(skin, -18)); image.setRGB(9, 12, shade(skin, -14)); image.setRGB(14, 12, shade(skin, -14));
        }
        hair(image, r, new Hair[] {Hair.SHORT, Hair.BUZZ, Hair.BALDING}[who], hair, skin, false);
        weave(image, r, 16, 20, 39, 31, 4);
        weave(image, r, 40, 20, 55, 31, 4);
        weave(image, r, 32, 52, 47, 63, 4);
        weave(image, r, 0, 0, 31, 7, 2);
        // Rime, where it hasn't gone yet.
        for (int i = 0; i < 26; i++) {
            int x = 16 + r.nextInt(24), y = 20 + (int) (Math.pow(r.nextFloat(), 2.2) * 6);
            image.setRGB(x, y, mix(image.getRGB(x, y), rime, .55F));
            int hx = r.nextInt(32), hy = 8 + r.nextInt(2);
            image.setRGB(hx, hy, mix(image.getRGB(hx, hy), rime, .5F));
            int tx = 8 + r.nextInt(8), ty = r.nextInt(8);
            image.setRGB(tx, ty, mix(image.getRGB(tx, ty), rime, .45F));
        }
        return image;
    }

    /**
     * One of a town's police (town/PoliceOfficerEntity): a navy shirt with a black tie, a gold badge and shoulder patches, a
     * radio on the shoulder, a black duty belt with its buckle, dark trousers with a stripe, and a peaked cap.
     */
    static BufferedImage officer(int index) {
        Random r = new Random(12_400L + index * 7919L);
        boolean woman = index % 2 == 1;
        int skin = SKIN[new int[] {1, 4, 6, 0, 3, 7}[index]], hair = HAIR[new int[] {2, 0, 0, 4, 6, 1}[index]];
        int shirt = rgb(38, 52, 92), trousers = rgb(26, 32, 52), black = rgb(24, 24, 28), gold = rgb(224, 184, 74);
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        box(image, 0, 0, 8, 8, 8, skin);
        box(image, 16, 16, 8, 4, 12, skin);
        for (int[] arm : ARMS) box(image, arm[0], arm[1], 4, 4, 12, skin);
        for (int[] leg : LEGS) box(image, leg[0], leg[1], 4, 4, 12, skin);
        legs(image, r, Bottom.TROUSERS, trousers, skin, SHOES[1], woman);
        // A lighter stripe down the outside of each leg.
        for (int[] leg : LEGS) for (int y = leg[1] + 4; y < leg[1] + 13; y++) image.setRGB(leg == LEGS[0] ? leg[0] + 1 : leg[0] + 10, y, shade(shirt, 24));
        torso(image, shirt); sleeves(image, shirt, 11);
        collar(image, shade(shirt, -16));
        fill(image, 23, 20, 24, 27, black);
        fill(image, 22, 22, 22, 28, shade(shirt, -12)); fill(image, 25, 22, 25, 28, shade(shirt, -12));
        // The badge over the heart, a name bar across from it, and pockets under both.
        image.setRGB(26, 22, gold); image.setRGB(26, 23, shade(gold, -30)); image.setRGB(27, 22, shade(gold, 20));
        fill(image, 20, 22, 21, 22, rgb(206, 208, 214));
        fill(image, 20, 24, 21, 24, shade(shirt, -20)); fill(image, 26, 25, 27, 25, shade(shirt, -20));
        // The radio, clipped at the right shoulder.
        fill(image, 20, 20, 20, 21, black); image.setRGB(20, 19, black);
        // The duty belt goes all the way round: a buckle, pouches at the back.
        fill(image, 16, 29, 39, 30, black);
        fill(image, 23, 29, 24, 30, gold);
        for (int x : new int[] {18, 29, 33, 37}) fill(image, x, 29, x + 1, 31, shade(black, 16));
        // A patch on each shoulder.
        for (int[] arm : ARMS) {
            int out = arm == ARMS[0] ? arm[0] + 1 : arm[0] + 9;
            fill(image, out, arm[1] + 5, out + 1, arm[1] + 6, gold);
            image.setRGB(out, arm[1] + 6, shade(gold, -40));
        }
        face(image, r, skin, hair, woman, index == 4);
        hair(image, r, woman ? index == 3 ? Hair.PONYTAIL : Hair.BUN : index == 2 ? Hair.BUZZ : Hair.SHORT, hair, skin, woman);
        // The cap, on the outer layer: a navy crown, a black band with the badge in front, the peak over the brow.
        fill(image, 32, 0, 63, 15, 0);
        fill(image, 40, 0, 47, 7, shade(shirt, -6));
        fill(image, 32, 8, 63, 8, shade(shirt, -6));
        fill(image, 32, 9, 63, 9, black);
        fill(image, 40, 10, 47, 10, shade(black, 14));
        fill(image, 43, 8, 44, 9, gold);
        if (index == 3) { fill(image, 59, 10, 60, 15, hair); fill(image, 58, 12, 61, 13, hair); }
        weave(image, r, 16, 20, 39, 28, 3);
        weave(image, r, 40, 20, 55, 31, 3);
        weave(image, r, 32, 52, 47, 63, 3);
        weave(image, r, 0, 20, 15, 31, 2);
        weave(image, r, 16, 52, 31, 63, 2);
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

    private static void face(BufferedImage image, Random r, int skin, int hair, boolean woman, boolean old) {
        int brow = shade(hair, -30), iris = IRIS[r.nextInt(IRIS.length)];
        int lips = woman ? mix(skin, rgb(176, 70, 76), 0.55F) : mix(skin, rgb(150, 86, 80), 0.4F);
        // Brows (a woman's thinner, arched at the outer end), eyes, a shadow under the nose, the mouth.
        if (woman) { fill(image, 9, 10, 10, 10, mix(brow, skin, 0.3F)); fill(image, 13, 10, 14, 10, mix(brow, skin, 0.3F)); }
        else { fill(image, 9, 10, 10, 10, brow); fill(image, 13, 10, 14, 10, brow); }
        image.setRGB(9, 11, rgb(245, 245, 245)); image.setRGB(10, 11, iris);
        image.setRGB(13, 11, iris); image.setRGB(14, 11, rgb(245, 245, 245));
        if (woman) { image.setRGB(9, 11, mix(rgb(245, 245, 245), rgb(40, 30, 30), 0.25F)); image.setRGB(14, 11, mix(rgb(245, 245, 245), rgb(40, 30, 30), 0.25F)); }
        image.setRGB(11, 12, shade(skin, -22)); image.setRGB(12, 12, shade(skin, -14));
        fill(image, 10, 14, 13, 14, lips);
        if (r.nextBoolean()) { image.setRGB(10, 14, shade(lips, -16)); image.setRGB(13, 14, shade(lips, -16)); }
        // Cheeks a touch warmer; lines round the eyes and mouth with age.
        image.setRGB(9, 12, mix(skin, rgb(220, 120, 110), 0.12F)); image.setRGB(14, 12, mix(skin, rgb(220, 120, 110), 0.12F));
        if (old) {
            image.setRGB(8, 11, shade(skin, -18)); image.setRGB(15, 11, shade(skin, -18));
            image.setRGB(9, 13, shade(skin, -14)); image.setRGB(14, 13, shade(skin, -14));
        }
        // The jaw a shade darker at the bottom row, and the chin.
        for (int x = 8; x <= 15; x++) image.setRGB(x, 15, shade(skin, -10));
        if (!woman) {
            int kind = r.nextInt(old ? 3 : 5);
            int beard = shade(hair, -8);
            if (kind == 0) {
                // A full beard: the jaw, round the mouth, up the sides of the face.
                for (int x = 8; x <= 15; x++) { image.setRGB(x, 15, beard); if (x < 10 || x > 13) image.setRGB(x, 14, beard); }
                fill(image, 10, 13, 13, 13, beard);
                image.setRGB(8, 13, beard); image.setRGB(15, 13, beard);
                fill(image, 0, 13, 7, 15, beard); fill(image, 16, 13, 23, 15, beard); fill(image, 16, 0, 23, 7, mix(beard, skin, 0.4F));
            } else if (kind == 1) {
                fill(image, 10, 13, 13, 13, beard);
            } else if (kind == 2) {
                int stubble = mix(skin, hair, 0.35F);
                for (int x = 8; x <= 15; x++) if ((x + 1) % 2 == 0) image.setRGB(x, 15, stubble);
                image.setRGB(9, 14, stubble); image.setRGB(14, 14, stubble);
                fill(image, 0, 14, 7, 15, stubble); fill(image, 16, 14, 23, 15, stubble);
            }
        }
    }

    private static void hair(BufferedImage image, Random r, Hair style, int hair, int skin, boolean woman) {
        int dark = shade(hair, -24), light = shade(hair, 18);
        switch (style) {
            case BUZZ -> {
                int buzz = mix(hair, skin, 0.35F);
                fill(image, 8, 0, 15, 7, buzz);
                fill(image, 24, 8, 31, 11, buzz); fill(image, 0, 8, 7, 9, buzz); fill(image, 16, 8, 23, 9, buzz);
                fill(image, 8, 8, 15, 8, buzz);
            }
            case SHORT -> {
                fill(image, 8, 0, 15, 7, hair);
                fill(image, 24, 8, 31, 12, hair); fill(image, 25, 13, 30, 13, dark);
                fill(image, 0, 8, 7, 10, hair); fill(image, 16, 8, 23, 10, hair);
                fill(image, 8, 8, 15, 8, hair); image.setRGB(8, 9, hair); image.setRGB(15, 9, hair);
                for (int x = 8; x <= 15; x += 3) image.setRGB(x, 8, dark);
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
            case BALDING -> {
                // A fringe of hair round the back and sides, the crown bare.
                fill(image, 8, 0, 15, 7, shade(skin, 6));
                fill(image, 8, 6, 15, 7, hair);
                fill(image, 24, 9, 31, 13, hair); fill(image, 0, 9, 7, 12, hair); fill(image, 16, 9, 23, 12, hair);
                fill(image, 0, 8, 3, 8, hair); fill(image, 20, 8, 23, 8, hair);
                // An ear's worth of skin showing where the side hair stops.
                fill(image, 3, 10, 4, 11, skin); fill(image, 19, 10, 20, 11, skin);
            }
            case LONG, PONYTAIL, BUN -> {
                fill(image, 8, 0, 15, 7, hair);
                boolean down = style == Hair.LONG;
                fill(image, 24, 8, 31, 15, hair);
                fill(image, 0, 8, 7, down ? 15 : 11, hair); fill(image, 16, 8, 23, down ? 15 : 11, hair);
                // A centre part and a fringe swept to the sides, framing the face.
                fill(image, 8, 8, 15, 8, hair); image.setRGB(8, 9, hair); image.setRGB(15, 9, hair);
                if (down) for (int y = 9; y <= 14; y++) { image.setRGB(8, y, hair); image.setRGB(15, y, hair); }
                fill(image, 11, 0, 12, 7, dark); image.setRGB(11, 8, skin); image.setRGB(12, 8, skin);
                for (int y = 9; y <= 15; y += 2) { image.setRGB(26, y, dark); image.setRGB(29, y, light); }
                if (down) {
                    // Over the shoulders at the back.
                    fill(image, 32, 20, 39, 23, hair);
                    fill(image, 33, 24, 38, 24, dark);
                    fill(image, 16, 20, 19, 21, hair); fill(image, 28, 20, 31, 21, hair);
                } else if (style == Hair.PONYTAIL) {
                    // Gathered at the back of the head; the tail hangs off it on the outer layer.
                    fill(image, 59, 10, 60, 15, hair); fill(image, 58, 12, 61, 13, hair); image.setRGB(59, 9, dark); image.setRGB(60, 9, dark);
                    fill(image, 35, 20, 36, 22, hair);
                } else {
                    // A bun on the crown, standing proud on the outer layer.
                    fill(image, 42, 2, 45, 5, hair); fill(image, 43, 1, 44, 6, hair); fill(image, 43, 3, 44, 4, light);
                }
            }
            case CURLY -> {
                fill(image, 8, 0, 15, 7, hair);
                fill(image, 0, 8, 7, woman ? 14 : 11, hair); fill(image, 16, 8, 23, woman ? 14 : 11, hair); fill(image, 24, 8, 31, woman ? 15 : 13, hair);
                fill(image, 8, 8, 15, 8, hair); image.setRGB(8, 9, hair); image.setRGB(15, 9, hair);
                if (woman) for (int y = 9; y <= 13; y++) { image.setRGB(8, y, hair); image.setRGB(15, y, hair); }
                // Volume on the outer layer, and curls through it all.
                box(image, HAT_X, HAT_Y, 8, 8, 8, hair);
                fill(image, 40, 9, 47, 15, 0);
                fill(image, 32, woman ? 15 : 12, 39, 15, 0); fill(image, 48, woman ? 15 : 12, 55, 15, 0);
                if (!woman) fill(image, 56, 14, 63, 15, 0);
                for (int x = 0; x <= 63; x++) for (int y = 0; y <= 15; y++) {
                    if (x >= 32 || (y < 8 ? x >= 8 && x <= 15 : true)) {
                        int c = image.getRGB(x, y);
                        if ((c >>> 24) == 0 || c != hair) continue;
                        if ((x * 3 + y * 5) % 7 < 2) image.setRGB(x, y, (x + y) % 2 == 0 ? dark : light);
                    }
                }
            }
        }
    }

    /** A baseball cap, on the outer layer: crown, a band, the bill drawn darker across the brow. */
    private static void cap(BufferedImage image, int color) {
        fill(image, 40, 0, 47, 7, color);
        fill(image, 32, 8, 63, 9, color);
        fill(image, 40, 10, 47, 10, shade(color, -40));
        fill(image, 40, 9, 47, 9, shade(color, -20));
        image.setRGB(43, 3, shade(color, 30)); image.setRGB(44, 3, shade(color, 30));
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

    private static void collar(BufferedImage image, int color) {
        fill(image, 21, 20, 26, 20, color); image.setRGB(21, 21, color); image.setRGB(26, 21, color);
    }

    private static void top(BufferedImage image, Random r, Top top, int shirt, int skin) {
        int dark = shade(shirt, -26);
        switch (top) {
            case TEE -> {
                torso(image, shirt); sleeves(image, shirt, 4);
                fill(image, 22, 20, 25, 20, skin); image.setRGB(23, 21, skin); image.setRGB(24, 21, skin);
                if (r.nextBoolean()) {
                    // A print on the chest.
                    int print = r.nextBoolean() ? rgb(240, 240, 236) : shade(shirt, 60);
                    fill(image, 22, 23, 25, 25, print); fill(image, 23, 24, 24, 24, shirt);
                }
            }
            case POLO -> {
                torso(image, shirt); sleeves(image, shirt, 5);
                collar(image, dark); fill(image, 23, 21, 24, 23, dark); image.setRGB(23, 22, skin);
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 8, arm[0] + 15, arm[1] + 8, dark);
            }
            case SHIRT_TIE -> {
                int cloth = r.nextBoolean() ? rgb(232, 234, 238) : rgb(170, 196, 226);
                int tie = SHIRTS[r.nextInt(SHIRTS.length)];
                torso(image, cloth); sleeves(image, cloth, 12);
                collar(image, shade(cloth, -30));
                fill(image, 23, 21, 24, 29, tie); image.setRGB(23, 30, shade(tie, -20)); image.setRGB(24, 30, shade(tie, -20));
                fill(image, 23, 20, 24, 20, shade(tie, -30));
                // Cuffs, and the belt.
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 14, arm[0] + 15, arm[1] + 14, shade(cloth, -16));
                fill(image, 16, 31, 39, 31, rgb(40, 30, 26));
            }
            case HOODIE -> {
                torso(image, shirt); sleeves(image, shirt, 12);
                // The hood lying at the back of the neck, the drawstrings, the front pocket, ribbed cuffs and hem.
                fill(image, 33, 20, 38, 22, dark); fill(image, 34, 23, 37, 23, dark);
                image.setRGB(22, 21, rgb(236, 236, 230)); image.setRGB(22, 22, rgb(236, 236, 230));
                image.setRGB(25, 21, rgb(236, 236, 230)); image.setRGB(25, 22, rgb(236, 236, 230));
                fill(image, 21, 26, 26, 29, shade(shirt, -14)); fill(image, 21, 26, 26, 26, dark);
                fill(image, 16, 31, 39, 31, dark);
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 15, arm[0] + 15, arm[1] + 15, dark);
                fill(image, 22, 20, 25, 20, dark);
            }
            case SWEATER -> {
                torso(image, shirt); sleeves(image, shirt, 12);
                fill(image, 22, 20, 25, 20, dark);
                // A band of pattern across the chest, ribbing at the hem and cuffs.
                int band = r.nextBoolean() ? rgb(236, 232, 220) : shade(shirt, 40);
                fill(image, 16, 24, 39, 25, band); fill(image, 16, 26, 39, 26, dark);
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 8, arm[0] + 15, arm[1] + 9, band);
                for (int x = 16; x <= 39; x += 2) image.setRGB(x, 31, dark);
                for (int[] arm : ARMS) for (int x = arm[0]; x <= arm[0] + 15; x += 2) image.setRGB(x, arm[1] + 15, dark);
            }
            case BLAZER -> {
                int jacket = r.nextBoolean() ? rgb(44, 46, 58) : r.nextBoolean() ? rgb(110, 96, 80) : rgb(120, 40, 46);
                torso(image, jacket); sleeves(image, jacket, 11);
                // The shirt in the open front, lapels, buttons; shirt cuffs below the sleeves.
                fill(image, 22, 20, 25, 27, shirt);
                image.setRGB(21, 20, shade(jacket, -18)); image.setRGB(26, 20, shade(jacket, -18));
                fill(image, 22, 22, 22, 25, shade(jacket, -18)); fill(image, 25, 22, 25, 25, shade(jacket, -18));
                image.setRGB(23, 28, shade(jacket, 30)); image.setRGB(23, 30, shade(jacket, 30));
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 15, arm[0] + 15, arm[1] + 15, shirt);
            }
            case CARDIGAN -> {
                int inner = r.nextBoolean() ? rgb(238, 236, 230) : SHIRTS[r.nextInt(SHIRTS.length)];
                torso(image, shirt); sleeves(image, shirt, 12);
                fill(image, 22, 20, 25, 31, inner);
                fill(image, 21, 20, 21, 31, dark); fill(image, 26, 20, 26, 31, dark);
                for (int y = 22; y <= 30; y += 3) image.setRGB(21, y, shade(shirt, 40));
                for (int x = 16; x <= 39; x += 2) image.setRGB(x, 31, dark);
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 15, arm[0] + 15, arm[1] + 15, dark);
            }
            case FLANNEL -> {
                torso(image, shirt); sleeves(image, shirt, 12);
                int band = shade(shirt, -40), thread = rgb(30, 26, 24);
                for (int y = 16; y <= 31; y++) for (int x = 16; x <= 55; x++) {
                    int c = image.getRGB(x, y);
                    if (c != shirt) continue;
                    if (x % 4 == 0 || y % 4 == 0) image.setRGB(x, y, (x % 4 == 0 && y % 4 == 0) ? thread : band);
                }
                for (int[] arm : ARMS) for (int y = arm[1] + 4; y <= arm[1] + 15; y++) for (int x = arm[0]; x <= arm[0] + 15; x++)
                    if (image.getRGB(x, y) == shirt && (x % 4 == 0 || y % 4 == 0)) image.setRGB(x, y, band);
                // Open over a plain tee.
                int tee = r.nextBoolean() ? rgb(60, 60, 64) : rgb(232, 230, 222);
                fill(image, 22, 20, 25, 31, tee);
                fill(image, 23, 20, 24, 20, skin);
            }
            case DENIM -> {
                int denim = rgb(84, 112, 160), tee = SHIRTS[r.nextInt(SHIRTS.length)];
                torso(image, denim); sleeves(image, denim, 12);
                fill(image, 22, 20, 25, 31, tee); fill(image, 23, 20, 24, 20, skin);
                fill(image, 20, 23, 21, 24, shade(denim, -18)); fill(image, 26, 23, 27, 24, shade(denim, -18));
                for (int y = 20; y <= 31; y++) { image.setRGB(21, y, shade(denim, 22)); image.setRGB(26, y, shade(denim, 22)); }
                for (int[] arm : ARMS) fill(image, arm[0], arm[1] + 14, arm[0] + 15, arm[1] + 15, shade(denim, -14));
                fill(image, 16, 31, 39, 31, shade(denim, -20));
            }
            case TANK -> {
                torso(image, shirt);
                // Straps over bare shoulders.
                fill(image, 20, 16, 35, 19, skin); fill(image, 21, 16, 22, 19, shirt); fill(image, 25, 16, 26, 19, shirt);
                fill(image, 22, 20, 25, 21, skin); fill(image, 34, 20, 37, 20, skin);
            }
            case DRESS -> {
                torso(image, shirt); sleeves(image, shirt, 3);
                fill(image, 22, 20, 25, 20, skin); image.setRGB(23, 21, skin); image.setRGB(24, 21, skin);
                // A belt at the waist; a small pattern through the cloth.
                fill(image, 16, 28, 39, 28, dark);
                int dot = shade(shirt, 50);
                for (int y = 21; y <= 31; y += 3) for (int x = 16 + y % 2; x <= 39; x += 3) if (y != 28) image.setRGB(x, y, dot);
            }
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
                case SHORTS -> {
                    fill(image, x, y + 4, x + 15, y + 8, cloth);
                    fill(image, x + 4, y, x + 7, y + 3, cloth);
                    fill(image, x, y + 8, x + 15, y + 8, dark);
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

    // ------------------------------------------------------------------
    // The contact sheet
    // ------------------------------------------------------------------

    /** Draws a skin's front, scaled by {@code s}: head, body, arms and legs as they stand. */
    private static void front(BufferedImage sheet, BufferedImage skin, int ox, int oy, int s) {
        part(sheet, skin, 8, 8, 8, 8, ox + 4 * s, oy, s);
        part(sheet, skin, 40, 8, 8, 8, ox + 4 * s, oy, s);
        part(sheet, skin, 20, 20, 8, 12, ox + 4 * s, oy + 8 * s, s);
        part(sheet, skin, 44, 20, 4, 12, ox, oy + 8 * s, s);
        part(sheet, skin, 36, 52, 4, 12, ox + 12 * s, oy + 8 * s, s);
        part(sheet, skin, 4, 20, 4, 12, ox + 4 * s, oy + 20 * s, s);
        part(sheet, skin, 20, 52, 4, 12, ox + 8 * s, oy + 20 * s, s);
    }

    private static void part(BufferedImage sheet, BufferedImage skin, int u, int v, int w, int h, int x, int y, int s) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
            int c = skin.getRGB(u + i, v + j);
            if ((c >>> 24) == 0) continue;
            fill(sheet, x + i * s, y + j * s, x + i * s + s - 1, y + j * s + s - 1, c);
        }
    }
}
