import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Paints every Aerolite texture (docs/aerolite.md): the ore's crystal lumps (an overlay the block model lays over
 * vanilla's own end stone, as docs/agents/compat.md asks of ores), the Block of Aerolite (a bevelled pearl block with two
 * raised chevrons pointing up: it is the lift), Raw Aerolite, the ingot, the nine gear icons and the armour's two worn
 * layers. Aerolite is End matter that falls up, so its palette is pale pearl and cool violet with a faint pink and blue
 * nacre sheen: never Helixite's teal, and paler and bluer than amethyst.
 *
 * <pre>java tools/GenerateAeroliteTextures.java [preview.png]</pre>
 *
 * Run from the repository root. With a path it also writes every texture enlarged on one sheet, for looking at.
 */
public final class GenerateAeroliteTextures {
    private static final String ROOT = "src/main/resources/assets/heroesevolved/textures/";

    // The palette: outline, shadow, mid, light, highlight, and the two nacre tints.
    private static final int OUTLINE = 0x241C3F, SHADOW = 0x5D509A, MID = 0x9A8DD4, LIGHT = 0xCFC6F2, HIGH = 0xF6F3FF;
    private static final int PINK = 0xE9D2EE, BLUE = 0xCBDDF6, DEEP = 0x3C3170;
    // The handles: a dark, faintly violet wood.
    private static final int HANDLE = 0x6E5062, HANDLE_DARK = 0x47323F, HANDLE_OUTLINE = 0x2A1D26;
    // End stone's tan, for the raw piece's flecks; the crevice round an ore lump in end stone.
    private static final int TAN = 0xD9D7A0, TAN_DARK = 0xADA972, CREVICE = 0x9C9868;

    private static final Map<String, BufferedImage> WRITTEN = new LinkedHashMap<>();

    public static void main(String[] args) throws IOException {
        write(oreOverlay(), "block/aerolite_ore_overlay.png");
        write(block(), "block/aerolite_block.png");
        write(raw(), "item/raw_aerolite.png");
        write(ingot(), "item/aerolite_ingot.png");
        write(grid(HELMET), "item/aerolite_helmet.png");
        write(grid(CHESTPLATE), "item/aerolite_chestplate.png");
        write(grid(LEGGINGS), "item/aerolite_leggings.png");
        write(grid(BOOTS), "item/aerolite_boots.png");
        write(tool(GenerateAeroliteTextures::sword), "item/aerolite_sword.png");
        write(tool(GenerateAeroliteTextures::pickaxe), "item/aerolite_pickaxe.png");
        write(tool(GenerateAeroliteTextures::axe), "item/aerolite_axe.png");
        write(tool(GenerateAeroliteTextures::shovel), "item/aerolite_shovel.png");
        write(tool(GenerateAeroliteTextures::hoe), "item/aerolite_hoe.png");
        write(layer(false), "models/armor/aerolite_layer_1.png");
        write(layer(true), "models/armor/aerolite_layer_2.png");
        if (args.length > 0) sheet(new File(args[0]));
    }

    // ------------------------------------------------------------------------------------------------------------
    // The ore: lumps of crystal in end stone, lit top left, a crevice below and right so they sit in the rock.
    // ------------------------------------------------------------------------------------------------------------

    private static final String[][] LUMPS = {
            {"slant", "1", "1"}, {"bar", "5", "3"}, {"dot", "9", "2"}, {"chunk", "11", "5"},
            {"pair", "3", "8"}, {"wide", "7", "9"}, {"tick", "13", "11"}, {"blob", "2", "12"}, {"dot", "10", "13"}};

    private static String[] shape(String name) {
        return switch (name) {
            case "blob" -> new String[] {".##", "###", "##."};
            case "wide" -> new String[] {".##.", "####", ".##."};
            case "slant" -> new String[] {"..#", ".##", "##."};
            case "chunk" -> new String[] {"##.", "###", ".##"};
            case "pair" -> new String[] {"##", "##"};
            case "bar" -> new String[] {"###", "##."};
            case "tick" -> new String[] {"#", "#"};
            default -> new String[] {"#"};
        };
    }

    private static BufferedImage oreOverlay() {
        BufferedImage image = image(16, 16);
        int[] tones = {SHADOW, MID, LIGHT, HIGH};
        int index = 0;
        for (String[] lump : LUMPS) {
            String[] mask = shape(lump[0]);
            int x0 = Integer.parseInt(lump[1]), y0 = Integer.parseInt(lump[2]);
            int h = mask.length, w = mask[0].length();
            // The crevice first, so the lump covers any overlap.
            for (int dy = -1; dy <= h; dy++)
                for (int dx = -1; dx <= w; dx++) {
                    if (in(mask, dx, dy)) continue;
                    if (in(mask, dx - 1, dy) || in(mask, dx, dy - 1) || in(mask, dx - 1, dy - 1)) {
                        int x = x0 + dx, y = y0 + dy;
                        if (inside(x, y) && alpha(image, x, y) == 0) set(image, x, y, CREVICE);
                    }
                }
            int glintX = -1, glintY = -1;
            for (int dy = 0; dy < h; dy++)
                for (int dx = 0; dx < w; dx++) {
                    if (!in(mask, dx, dy)) continue;
                    int x = x0 + dx, y = y0 + dy;
                    if (!inside(x, y)) continue;
                    boolean lit = !in(mask, dx, dy - 1) || !in(mask, dx - 1, dy);
                    boolean dark = !in(mask, dx, dy + 1) || !in(mask, dx + 1, dy);
                    int tone = lit && !dark ? 2 : dark && !lit ? 0 : 1;
                    int colour = tones[tone];
                    // Nacre: now and then a body pixel catches pink or blue.
                    if (tone == 1 && hash(x, y) < 0.3) colour = hash(y, x) < 0.5 ? PINK : BLUE;
                    set(image, x, y, colour);
                    if (tone == 2 && glintX < 0) { glintX = x; glintY = y; }
                }
            if (glintX >= 0 && (w > 1 || h > 1)) set(image, glintX, glintY, HIGH);
            else if (glintX < 0 && w * h == 1 && inside(x0, y0)) set(image, x0, y0, index % 2 == 0 ? LIGHT : MID);
            index++;
        }
        return image;
    }

    private static boolean in(String[] mask, int dx, int dy) {
        return dy >= 0 && dy < mask.length && dx >= 0 && dx < mask[dy].length() && mask[dy].charAt(dx) == '#';
    }

    // ------------------------------------------------------------------------------------------------------------
    // The Block of Aerolite: a bevelled pearl block, nacre bands across it, two raised chevrons pointing up.
    // ------------------------------------------------------------------------------------------------------------

    private static BufferedImage block() {
        BufferedImage image = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int colour;
                if (x == 0 || y == 0) colour = HIGH;
                else if (x == 15 || y == 15) colour = SHADOW;
                else if (x == 1 || y == 1) colour = LIGHT;
                else if (x == 14 || y == 14) colour = MID;
                else {
                    // The face: pale lilac with soft diagonal nacre bands, pink and blue by turns.
                    double band = Math.sin((x + y) * 0.55);
                    colour = mix(LIGHT, band > 0 ? PINK : BLUE, Math.abs(band) * 0.55);
                    colour = shade(colour, 0.94 + hash(x, y) * 0.08);
                }
                set(image, x, y, colour);
            }
        // Two chevrons pointing up, raised: lit along their upper edge, shadowed under it.
        for (int apex : new int[] {3, 8})
            for (int dx = 0; dx <= 4; dx++)
                for (int x : new int[] {7 - dx, 8 + dx}) {
                    int y = apex + dx;
                    int[] tones = {HIGH, MID, SHADOW};
                    for (int i = 0; i < 3; i++)
                        if (y + i >= 2 && y + i <= 13 && x >= 2 && x <= 13) set(image, x, y + i, tones[i]);
                }
        return image;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Raw Aerolite: a lumpy cluster with end stone still clinging to it and two crystal points rising off its top.
    // ------------------------------------------------------------------------------------------------------------

    private static BufferedImage raw() {
        BufferedImage image = image(16, 16);
        double[][] blobs = {{6.0, 10.0, 3.6}, {10.2, 9.0, 3.2}, {8.4, 12.2, 2.8}, {4.2, 12.6, 2.2}};
        boolean[][] filled = new boolean[16][16];
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double best = Double.MAX_VALUE;
                double nx = 0, ny = 0, r = 1;
                for (double[] b : blobs) {
                    double d = Math.hypot(x + 0.5 - b[0], y + 0.5 - b[1]) / b[2];
                    if (d < best) { best = d; nx = (x + 0.5 - b[0]) / b[2]; ny = (y + 0.5 - b[1]) / b[2]; r = b[2]; }
                }
                if (best > 1) continue;
                filled[y][x] = true;
                // Lit from the top left: the dot of the surface's lean with the light.
                double light = -(nx + ny) * 0.7 + (1 - best) * 0.3;
                int colour = light > 0.62 ? HIGH : light > 0.22 ? LIGHT : light > -0.3 ? MID : SHADOW;
                double fleck = hash(x * 3 + 1, y * 5 + 2);
                if (fleck < 0.16 && light < 0.45) colour = light > -0.1 ? TAN : TAN_DARK;
                else if (fleck > 0.88 && colour == MID) colour = PINK;
                set(image, x, y, colour);
            }
        // Two crystal points rising from the top: it falls up.
        int[][] points = {{7, 3, 4}, {10, 4, 3}};
        for (int[] p : points)
            for (int i = 0; i < p[2]; i++) {
                int y = p[1] + i;
                filled[y][p[0]] = true;
                set(image, p[0], y, i == 0 ? HIGH : LIGHT);
                if (i > 0) { filled[y][p[0] + 1] = true; set(image, p[0] + 1, y, i == 1 ? MID : SHADOW); }
            }
        outline(image, filled, OUTLINE);
        return image;
    }

    // ------------------------------------------------------------------------------------------------------------
    // The ingot: a bar seen from above and in front, its top face pearl, its front lilac, its end violet.
    // ------------------------------------------------------------------------------------------------------------

    private static BufferedImage ingot() {
        BufferedImage image = image(16, 16);
        boolean[][] filled = new boolean[16][16];
        double[][] top = {{2, 9}, {11, 9}, {14.5, 5.5}, {5.5, 5.5}};
        double[][] front = {{2, 9}, {11, 9}, {11, 13}, {2, 13}};
        double[][] end = {{11, 9}, {14.5, 5.5}, {14.5, 9.5}, {11, 13}};
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double px = x + 0.5, py = y + 0.5;
                int colour;
                if (polygon(top, px, py)) {
                    double sheen = Math.sin((x - y) * 0.9);
                    colour = mix(LIGHT, sheen > 0 ? PINK : BLUE, Math.abs(sheen) * 0.5);
                    if (y == 6 || x + y == 15 && y <= 7) colour = HIGH;
                } else if (polygon(front, px, py)) colour = y == 9 ? HIGH : y >= 12 ? SHADOW : MID;
                else if (polygon(end, px, py)) colour = SHADOW;
                else continue;
                filled[y][x] = true;
                set(image, x, y, colour);
            }
        outline(image, filled, OUTLINE);
        return image;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Armour icons: hand-drawn grids. '#' outline, d shadow, m mid, l light, w highlight, p and b nacre.
    // ------------------------------------------------------------------------------------------------------------

    private static final String[] HELMET = {
            "................",
            "................",
            "................",
            "....########....",
            "...#wwllpllm#...",
            "..#wllwllllmd#..",
            "..#lbmmmmmmmd#..",
            "..#lm######md#..",
            "..#lm#....#md#..",
            "..#lm#....#md#..",
            "..#md#....#dd#..",
            "...##......##...",
            "................",
            "................",
            "................",
            "................"};
    private static final String[] CHESTPLATE = {
            "................",
            "..####....####..",
            ".#wlll#..#lmmd#.",
            ".#llll####mmmd#.",
            ".#llmlllllmmmd#.",
            ".##lmllwllmmd##.",
            "..#lmlllllmmd#..",
            "..#lmllpllmmd#..",
            "..#lmlblllmmd#..",
            "..#lmmmmmmmmd#..",
            "..#mmmmmmmmdd#..",
            "..#dmddpdddd#...",
            "..###########...",
            "................",
            "................",
            "................"};
    private static final String[] LEGGINGS = {
            "................",
            "................",
            "..############..",
            "..#wllllllllm#..",
            "..#dpddddddbd#..",
            "..#lmmm##lmmd#..",
            "..#lmmd##lmmd#..",
            "..#lmmd##lmmd#..",
            "..#wmmd##wmmd#..",
            "..#lpdd##lbdd#..",
            "..#lmdd##lmdd#..",
            "..#lmdd##lmdd#..",
            "..#mddd##mddd#..",
            "..############..",
            "................",
            "................"};
    private static final String[] BOOTS = {
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "..####....####..",
            "..#wl#....#lm#..",
            "..#lm#....#lm#..",
            "..#pm#....#mb#..",
            ".##lm#....#md##.",
            "#wllm#....#mmdd#",
            "#dddd#....#dddd#",
            "######....######",
            "................"};

    private static BufferedImage grid(String[] rows) {
        BufferedImage image = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int colour = switch (rows[y].charAt(x)) {
                    case '#' -> OUTLINE;
                    case 'd' -> SHADOW;
                    case 'm' -> MID;
                    case 'l' -> LIGHT;
                    case 'w' -> HIGH;
                    case 'p' -> PINK;
                    case 'b' -> BLUE;
                    default -> -1;
                };
                if (colour >= 0) set(image, x, y, colour);
            }
        return image;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Tools, drawn along the diagonal: u = x + y runs across the handle (small u is the lit, upper-left side), v = x - y
    // along it (the head at the top right). Each shape answers what material a pixel is; the outline is added after.
    // ------------------------------------------------------------------------------------------------------------

    private enum Part { METAL, HANDLE, GEM }

    private interface ToolShape { Part at(int u, int v); }

    private static boolean handle(int u, int v, int top) {
        return (u == 14 || u == 15) && v >= -13 && v <= top;
    }

    private static Part sword(int u, int v) {
        if ((u == 14 || u == 15) && v >= -3 && v <= 12 && !(v == 12 && u == 15)) return Part.METAL;
        if ((v == -4 || v == -5) && u >= 11 && u <= 18) return u == 14 || u == 15 ? Part.GEM : Part.METAL;
        if (v <= -12 && v >= -13 && (u == 14 || u == 15)) return Part.METAL;
        return handle(u, v, -6) ? Part.HANDLE : null;
    }

    private static Part pickaxe(int u, int v) {
        // The head: a crescent across the handle's top, its tips bending down.
        double off = u - 14.5;
        double centre = 9.5 - off * off * 0.085;
        if (Math.abs(off) <= 8 && v >= Math.round(centre - 1.2) && v <= Math.round(centre + 0.2)) return Part.METAL;
        return handle(u, v, 9) ? Part.HANDLE : null;
    }

    /** The axe's head in plain pixels (x from the left, y from the top): a wedge from the handle's top to a broad edge. */
    private static final String[] AXE_HEAD = {
            "................",
            "....MM..........",
            "....MMMM........",
            "....MMMMMMMM....",
            "....MMMMMMM.....",
            "....MMMM........",
            "....MM.........."};

    private static Part axe(int u, int v) {
        int x = (u + v) / 2, y = (u - v) / 2;
        if ((u + v) % 2 == 0 && y >= 0 && y < AXE_HEAD.length && AXE_HEAD[y].charAt(x) == 'M') return Part.METAL;
        return handle(u, v, 10) ? Part.HANDLE : null;
    }

    private static Part shovel(int u, int v) {
        // A rounded spade at the top.
        if (u >= 12 && u <= 17 && v >= 5 && v <= 12) {
            double across = Math.abs(u - 14.5);
            if (v <= 10 || across <= 1.5 + (12 - v) * 0.6) return v == 5 && across > 1 ? null : Part.METAL;
        }
        return handle(u, v, 6) ? Part.HANDLE : null;
    }

    private static Part hoe(int u, int v) {
        // A bar off the handle's top to the upper left, its blade turned down at the end.
        if (v >= 9 && v <= 10 && u >= 9 && u <= 16) return Part.METAL;
        if (u >= 9 && u <= 10 && v >= 6 && v <= 10) return Part.METAL;
        return handle(u, v, 10) ? Part.HANDLE : null;
    }

    private static BufferedImage tool(ToolShape shape) {
        BufferedImage image = image(16, 16);
        Part[][] parts = new Part[16][16];
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) parts[y][x] = shape.at(x + y, x - y);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                Part part = parts[y][x];
                if (part == null) {
                    // The outline: any clear pixel beside the shape, in the colour of what it borders.
                    Part next = neighbour(parts, x, y);
                    if (next != null) set(image, x, y, next == Part.HANDLE ? HANDLE_OUTLINE : OUTLINE);
                    continue;
                }
                boolean litSide = clear(parts, x - 1, y) || clear(parts, x, y - 1);
                boolean darkSide = clear(parts, x + 1, y) || clear(parts, x, y + 1);
                int colour = switch (part) {
                    case HANDLE -> litSide && !darkSide ? HANDLE : HANDLE_DARK;
                    case GEM -> litSide ? PINK : SHADOW;
                    case METAL -> litSide && !darkSide ? HIGH : darkSide && !litSide ? MID
                            : hash(x, y) < 0.25 ? (hash(y, x) < 0.5 ? PINK : BLUE) : LIGHT;
                };
                set(image, x, y, colour);
            }
        return image;
    }

    private static Part neighbour(Part[][] parts, int x, int y) {
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        Part found = null;
        for (int[] s : steps) {
            int nx = x + s[0], ny = y + s[1];
            if (!inside(nx, ny) || parts[ny][nx] == null) continue;
            if (parts[ny][nx] != Part.HANDLE) return Part.METAL;
            found = Part.HANDLE;
        }
        return found;
    }

    private static boolean clear(Part[][] parts, int x, int y) {
        return !inside(x, y) || parts[y][x] == null;
    }

    // ------------------------------------------------------------------------------------------------------------
    // The worn armour, on vanilla's humanoid layout (64 x 32). Every face is painted with its direction's tone (tops
    // brightest, backs and undersides darkest), with plate seams, a trim, and a small rising wing on the helmet's sides.
    // ------------------------------------------------------------------------------------------------------------

    private record Box(int u, int v, int w, int h, int d) {}

    private static final Box HEAD = new Box(0, 0, 8, 8, 8), BODY = new Box(16, 16, 8, 12, 4);
    private static final Box ARM = new Box(40, 16, 4, 12, 4), LEG = new Box(0, 16, 4, 12, 4);

    private enum Face { TOP, BOTTOM, RIGHT, FRONT, LEFT, BACK }

    private static double tone(Face face) {
        return switch (face) {
            case TOP -> 1.12;
            case FRONT -> 1.0;
            case RIGHT, LEFT -> 0.9;
            case BACK -> 0.84;
            case BOTTOM -> 0.7;
        };
    }

    private interface Painter { int colour(Face face, int x, int y, int w, int h); }

    private static void paint(BufferedImage image, Box box, Painter painter) {
        int u = box.u, v = box.v, w = box.w, h = box.h, d = box.d;
        face(image, painter, Face.TOP, u + d, v, w, d);
        face(image, painter, Face.BOTTOM, u + d + w, v, w, d);
        face(image, painter, Face.RIGHT, u, v + d, d, h);
        face(image, painter, Face.FRONT, u + d, v + d, w, h);
        face(image, painter, Face.LEFT, u + d + w, v + d, d, h);
        face(image, painter, Face.BACK, u + d + w + d, v + d, w, h);
    }

    private static void face(BufferedImage image, Painter painter, Face face, int x0, int y0, int w, int h) {
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int colour = painter.colour(face, x, y, w, h);
                if (colour >= 0) set(image, x0 + x, y0 + y, colour);
            }
    }

    /** A plate pixel: the face's tone over pale lilac, lit along its top, a little nacre, and seams where asked. */
    private static int plate(Face face, int x, int y, int w, int h) {
        double t = tone(face);
        int base = y == 0 ? HIGH : y == h - 1 ? MID : LIGHT;
        double grain = hash(x * 7 + face.ordinal(), y * 11 + w);
        if (grain < 0.05) base = PINK;
        else if (grain > 0.95) base = BLUE;
        // Each face reads as one plate: its outer columns a shade darker than its middle.
        double edge = x == 0 || x == w - 1 ? 0.92 : 1;
        return shade(base, t * edge * (0.98 + hash(x + 3 * face.ordinal(), y) * 0.04));
    }

    private static int trim(Face face) {
        return shade(SHADOW, tone(face));
    }

    private static BufferedImage layer(boolean leggings) {
        BufferedImage image = image(64, 32);
        if (!leggings) {
            // The helmet: open over the lower face, a brow band, a ridge along the crown, a wing rising on each side.
            paint(image, HEAD, (face, x, y, w, h) -> {
                if (face == Face.BOTTOM) return -1;
                if (face == Face.FRONT) {
                    if (y >= 3 && x >= 2 && x <= 5) return -1;
                    if (y >= 5 && x >= 1 && x <= 6) return -1;
                    if (y == 2) return trim(face);
                }
                if (face == Face.TOP && (x == 3 || x == 4)) return shade(HIGH, 1.0);
                if ((face == Face.RIGHT || face == Face.LEFT) && wing(face == Face.LEFT ? 7 - x : x, y)) return HIGH;
                if (y == h - 1 && face != Face.TOP) return trim(face);
                return plate(face, x, y, w, h);
            });
            // The chestplate: a breastplate with a raised centre line and a waist trim, pauldrons on the arms.
            paint(image, BODY, (face, x, y, w, h) -> {
                if (face == Face.BOTTOM) return -1;
                if (face == Face.FRONT && (x == 3 || x == 4) && y >= 1 && y <= 8) return x == 3 ? shade(HIGH, 1.0) : shade(MID, 1.0);
                if (y == 10 && face != Face.TOP) return trim(face);
                if (y == 11 && face != Face.TOP) return face == Face.FRONT && (x == 3 || x == 4) ? PINK : shade(MID, tone(face));
                return plate(face, x, y, w, h);
            });
            paint(image, ARM, (face, x, y, w, h) -> {
                if (face == Face.BOTTOM || y > 5) return -1;
                if (y == 5 || face != Face.TOP && y == 2) return trim(face);
                return plate(face, x, y, w, 5);
            });
            // The boots: the leg's lower five rows, a pale cuff, a dark sole.
            paint(image, LEG, (face, x, y, w, h) -> {
                if (face == Face.TOP) return -1;
                if (face == Face.BOTTOM) return shade(DEEP, 1.0);
                if (y < 7) return -1;
                if (y == 7) return shade(HIGH, tone(face));
                if (y == h - 1) return trim(face);
                return plate(face, x, y - 7, w, h - 7);
            });
        } else {
            // The leggings: a belt with a nacre buckle round the waist, plates down to the boots, knee guards.
            paint(image, BODY, (face, x, y, w, h) -> {
                if (face == Face.TOP || face == Face.BOTTOM || y < 7) return -1;
                if (y == 7) return trim(face);
                if (y == 8 && face == Face.FRONT && (x == 3 || x == 4)) return PINK;
                if (y == 8) return shade(SHADOW, tone(face) * 1.15);
                return plate(face, x, y - 9, w, h - 9);
            });
            paint(image, LEG, (face, x, y, w, h) -> {
                if (face == Face.TOP || face == Face.BOTTOM || y > 9) return -1;
                if (face == Face.FRONT && (y == 4 || y == 5)) return y == 4 ? HIGH : shade(MID, 1.0);
                if (y == 9) return trim(face);
                return plate(face, x, y, w, 9);
            });
        }
        return image;
    }

    /** A small wing on the helmet's side, rising toward the back: three feathers stepping up. */
    private static boolean wing(int x, int y) {
        return (y == 4 && x >= 2 && x <= 6) || (y == 3 && x >= 4 && x <= 6) || (y == 2 && x == 6);
    }

    // ------------------------------------------------------------------------------------------------------------
    // Helpers.
    // ------------------------------------------------------------------------------------------------------------

    private static void outline(BufferedImage image, boolean[][] filled, int colour) {
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                if (filled[y][x]) continue;
                boolean edge = false;
                for (int[] s : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int nx = x + s[0], ny = y + s[1];
                    if (inside(nx, ny) && filled[ny][nx]) edge = true;
                }
                if (edge) set(image, x, y, colour);
            }
    }

    private static boolean polygon(double[][] points, double x, double y) {
        boolean in = false;
        for (int i = 0, j = points.length - 1; i < points.length; j = i++) {
            double xi = points[i][0], yi = points[i][1], xj = points[j][0], yj = points[j][1];
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
        }
        return in;
    }

    private static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    private static boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < 16 && y < 16;
    }

    private static void set(BufferedImage image, int x, int y, int rgb) {
        if (x < 0 || y < 0 || x >= image.getWidth() || y >= image.getHeight()) return;
        image.setRGB(x, y, 0xFF000000 | (rgb & 0xFFFFFF));
    }

    private static int alpha(BufferedImage image, int x, int y) {
        return image.getRGB(x, y) >>> 24;
    }

    private static int shade(int rgb, double f) {
        int r = (int) Math.min(255, Math.round(((rgb >> 16) & 255) * f));
        int g = (int) Math.min(255, Math.round(((rgb >> 8) & 255) * f));
        int b = (int) Math.min(255, Math.round((rgb & 255) * f));
        return (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** A steady pseudo-random number in [0, 1) for a pixel, so every run paints the same. */
    private static double hash(int x, int y) {
        long h = x * 374761393L + y * 668265263L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65536.0;
    }

    private static void write(BufferedImage image, String path) throws IOException {
        File file = new File(ROOT + path);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        WRITTEN.put(path, image);
        System.out.println("wrote " + file);
    }

    /** Every texture enlarged on one sheet, over a mid grey, the ore over a flat end-stone tan. */
    private static void sheet(File file) throws IOException {
        int scale = 12, pad = 8, cols = 5;
        int cell = 64 * scale / 2 + pad;
        int rows = (WRITTEN.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * cell + pad, rows * cell + pad, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < sheet.getHeight(); y++)
            for (int x = 0; x < sheet.getWidth(); x++) sheet.setRGB(x, y, 0x6B6B6B);
        int i = 0;
        for (Map.Entry<String, BufferedImage> entry : WRITTEN.entrySet()) {
            BufferedImage image = entry.getValue();
            int s = image.getWidth() > 16 ? scale / 2 : scale * 2;
            int ox = pad + (i % cols) * cell, oy = pad + (i / cols) * cell;
            boolean ore = entry.getKey().contains("ore_overlay");
            for (int y = 0; y < image.getHeight() * s; y++)
                for (int x = 0; x < image.getWidth() * s; x++) {
                    int argb = image.getRGB(x / s, y / s);
                    int under = ore ? 0xDCDBA2 : ((x / 8 + y / 8) % 2 == 0 ? 0x5E5E5E : 0x777777);
                    if (ox + x < sheet.getWidth() && oy + y < sheet.getHeight())
                        sheet.setRGB(ox + x, oy + y, (argb >>> 24) == 0 ? under : argb & 0xFFFFFF);
                }
            i++;
        }
        ImageIO.write(sheet, "png", file);
        System.out.println("wrote " + file);
    }
}
