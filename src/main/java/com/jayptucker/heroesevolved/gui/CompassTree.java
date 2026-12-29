package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * A new-world power's skill tree, drawn as a compass (the user chose it in December 2026 over the columns of hexes; the
 * sketches are {@code tools/effect-sketches/tree.html}, {@code sunborn-tree.html}, {@code worldwalking-tree.html} and
 * {@code overgrowth-tree.html} and
 * {@code entropy-tree.html}, {@code duplication-tree.html} and {@code mirage-tree.html}). The four branches are its points,
 * the late one at the north; every ring outward is the next Level that branch opens something at; and nothing joins the
 * nodes, because each branch is drawn in the power's own art and fills outward as it is learned.
 *
 * <p>This class only lays out and draws. What a node's state is, what a click does and what the card says stay in
 * {@code PowersScreen}, the same for every power. The compass is an ellipse, so it uses the width a menu has: a place on
 * it is an angle and a radius of 0 to 1 ({@link #px}, {@link #py}).</p>
 *
 * <p><b>Adding a power:</b> a {@link Look} (its colours, and where its pointer rests) and, if its art is a new kind, a
 * branch, a node, a middle and a pointer beside {@link #curtain}/{@link #beams}, {@link #lode}/{@link #drop},
 * {@link #rose}/{@link #sun} and {@link #needle}/{@link #lens}, or a class of its own in this package that draws them all
 * ({@link SeamCompass}, Worldwalking's; {@link RingCompass}, Redshift's;
 * {@link SlateCompass}, Heavyweight's;
 * {@link LampCompass}, Shade's; {@link BoughCompass}, Overgrowth's; {@link EntropyCompass}, Entropy's;
 * {@link ElectroCompass}, Electrokinesis's; {@link TimeCompass}, Space-Time's; {@link DuplicationCompass}, Duplication's;
 * {@link MirageCompass}, Mirage's).</p>
 */
public final class CompassTree {
    /** What a node looks like: learned, ready to learn, open but waiting for something, or not open yet. */
    public enum State { LEARNED, READY, WAITING, LOCKED }

    /** Where a node stands: its ring (0 the innermost), its place among those on it, and its middle on the screen. */
    public record Place(SkillCatalog.Node node, int ring, int index, int of, float x, float y, float radius) {}

    /** Each power's look: the colours of its names, the dark behind it, and where its pointer rests. */
    private enum Look {
        AURORA(0xFFEAFFF7, 0xFF9CF5CF, 0xFF9FB3B0, 0xF003060B, -HALF_PI), SUNBORN(0xFFFFF6E2, 0xFFFFD98A, 0xFFBFAE98, 0xF0070504, -HALF_PI),
        WORLDWALKING(0xFFF4F2FF, 0xFFCDB6FF, 0xFFB4AFCC, 0xF006050C, -HALF_PI / 2),
        REDSHIFT(0xFFFFF0F6, 0xFFFF7FC4, 0xFFA9B4B6, 0xF0060507, -HALF_PI),
        HEAVYWEIGHT(0xFFFFFAF0, 0xFFE6DCC6, 0xFFBEBAB2, 0xF0070809, -HALF_PI),
        SHADE(0xFFFFF8E4, 0xFFF4EBCF, 0xFFAAB4DC, 0xF8080B18, -HALF_PI),
        OVERGROWTH(0xFFFFF1F3, 0xFFCFE6A4, 0xFFC0B9A4, 0xF80B0F09, -HALF_PI / 2),
        ENTROPY(0xFFFFE9CF, 0xFFC6EFDC, 0xFFC4BAAD, 0xF0140F0C, -HALF_PI),
        DUPLICATION(0xFFFFF6E4, 0xFFEEF77E, 0xFFCCC2AA, 0xF80A0906, -HALF_PI),
        MIRAGE(0xFFFFF3EC, 0xFFFFD394, 0xFFCDBDCC, 0xF8120C1A, -HALF_PI),
        ELECTRO(0xFFF4F9FF, 0xFFBFD2FF, 0xFF9AA8CC, 0xF8060A14, -HALF_PI),
        PYRO(0xFFFFE2C4, 0xFFA9CFFF, 0xFFB8A49C, 0xF80A0607, -HALF_PI),
        GEO(0xFFE6EED6, 0xFF8FE6B8, 0xFFB4B2A2, 0xF8090806, -HALF_PI),
        CRYO(0xFFF2F9FC, 0xFFA5E2F7, 0xFFA4B6C2, 0xF805090F, -HALF_PI),
        REGEN(0xFFFBF3E6, 0xFFE8707A, 0xFFC9BBA6, 0xF80D0909, -HALF_PI),
        /** Shapeshifting: a clearing, three trails, and somebody's print for every skill. */
        SHAPE(0xFFF6EFDC, 0xFFF0B08C, 0xFFD8CCB4, 0xF80B0B08, -HALF_PI),
        /** Sonic Resonance: still water at night, three strings over it, and a ring for every skill. */
        SONIC(0xFFEEF3F5, 0xFFF3A9B6, 0xFFA9BAC2, 0xF8070B10, -HALF_PI),
        /** Superspeed: a field at dusk, three lanes worn into it, and something leaning into the wind for every skill. */
        SPEED(0xFFF4F1E6, 0xFFF8D673, 0xFFBDB8A4, 0xF80B0B08, -HALF_PI),
        /** Telepathy: a crowd at night, and every skill something somebody's thinking. */
        TELEPATHY(0xFFF1EEFA, 0xFFFFE2AE, 0xFFC4BCDC, 0xF80B0913, -HALF_PI),
        /** Matter Assembly: a drawing pinned out on a workbench, and a cog for every skill. */
        MATTER(0xFFFFF1DA, 0xFFFFC46A, 0xFFC9AE8C, 0xF8120B06, -HALF_PI),
        /** Telekinesis: a rug on a dark floor, and a hand for every skill. */
        KINETIC(0xFFF8F0FA, 0xFFF3D6FA, 0xFFC4B0CC, 0xF80D0910, -HALF_PI),
        /** Empathic Mimicry: a dark floor, and somebody standing on it for every skill. */
        MIMIC(0xFFFBF4E6, 0xFFFFE6A0, 0xFFCDBC9A, 0xF80E0B07, -HALF_PI),
        INVISIBILITY(0xFFF1F6FB, 0xFFA9C8F3, 0xFFC4D0DC, 0xF8080A0E, -HALF_PI),
        RADIATION(0xFFFDF6EA, 0xFFFFBE73, 0xFFBEAC9C, 0xF80B0806, -HALF_PI),
        FLIGHT(0xFFFBF8F1, 0xFFFFD68A, 0xFFA0ACBE, 0xF8080B11, -HALF_PI),
        HYDRO(0xFFD5F2F6, 0xFF8FDCF0, 0xFF9FB4BC, 0xF8081015, -HALF_PI),
        VIBE(0xFFE6FFFB, 0xFFFFC48C, 0xFFA2B2CE, 0xF8070F1E, -HALF_PI),
        TIME(0xFFFFF1D6, 0xFFFFD58A, 0xFFB9B0D6, 0xF80A0915, -HALF_PI);
        final int bright, ready, dim, dark; final float rest;
        Look(int bright, int ready, int dim, int dark, float rest) { this.bright = bright; this.ready = ready; this.dim = dim; this.dark = dark; this.rest = rest; }
        static Look of(String power) {
            return switch (power) {
                case "sunborn" -> SUNBORN;
                case "worldwalking" -> WORLDWALKING;
                case "redshift" -> REDSHIFT;
                case "heavyweight" -> HEAVYWEIGHT;
                case "shade" -> SHADE;
                case "overgrowth" -> OVERGROWTH;
                case "entropy" -> ENTROPY;
                case "duplication" -> DUPLICATION;
                case "mirage" -> MIRAGE;
                case "electrokinesis" -> ELECTRO;
                case "pyrokinesis" -> PYRO;
                case "hydrokinesis" -> HYDRO;
                case "phasing" -> GEO;
                case "cryokinesis" -> CRYO;
                case "flight" -> FLIGHT;
                case "invisibility" -> INVISIBILITY;
                case "regeneration" -> REGEN;
                case "shapeshifting" -> SHAPE;
                case "sonic_resonance" -> SONIC;
                case "superspeed" -> SPEED;
                case "telepathy" -> TELEPATHY;
                case "matter_assembly" -> MATTER;
                case "telekinesis" -> KINETIC;
                case "empathic_mimicry" -> MIMIC;
                case "radiation" -> RADIATION;
                case "vibe" -> VIBE;
                case "time_manipulation" -> TIME;
                default -> AURORA;
            };
        }
    }

    /** More of the page than this under words, and it looks crowded even with none of them touching. */
    private static final float CROWDED = .13F;
    static final float TAU = (float) (Math.PI * 2), HALF_PI = (float) (Math.PI / 2);
    /** Each branch's bearing, by its place in the tree: south, east, west and, for the late one, north. */
    static final float[] BEARING = {HALF_PI, 0, (float) Math.PI, -HALF_PI};
    private static final float[] SEED = {4.1F, 2.9F, 5.7F, 1.3F};
    /** Half the arc a branch's art covers. */
    private static final float SPAN = .64F;

    /** How far out a ring is: the first clear of the middle, the sixth just inside the rim. */
    static float ring(int k) { return .235F + .145F * k; }
    /** The same for a branch of {@code of} rings: past six they stand closer, so the last is still just inside the rim. */
    private static float ring(int k, int of) { return of <= 6 ? ring(k) : ring(0) + (ring(5) - ring(0)) * k / (of - 1); }

    private final String power;
    private final Look look;
    final float cx, cy, rx, ry, r;
    final int left, top, width, height;
    private List<Place> places = List.of();
    private final int branches;
    private CompassLabels labels;

    /** Lays {@code power}'s tree out in the box. */
    public CompassTree(String power, int left, int top, int width, int height) {
        this.power = power;
        look = Look.of(power);
        this.left = left; this.top = top; this.width = width; this.height = height;
        branches = SkillCatalog.branches(power);
        // With no branch to the north the middle moves up, and the one to the south has the room.
        float north = branches > 3 ? height / 2F : height * .4F;
        cx = left + width / 2F; cy = top + north;
        rx = width / 2F - 11; ry = height - north - 8;
        r = Math.min(rx, ry);
        Font font = Minecraft.getInstance().font;
        List<String> names = new ArrayList<>(), under = new ArrayList<>();
        for (int b = 0; b < branches; b++) {
            // In capitals, as the columns' heads are, so a branch is never read as a skill.
            names.add(SkillCatalog.branchName(power, b).toUpperCase());
            String shut = opensAt(b), open = "00 of 00";
            under.add(font.width(shut) > font.width(open) ? shut : open);
        }
        // The largest letters that leave every name a place of its own and the page some air.
        for (float scale : letterSizes()) {
            places = lay(font, scale);
            labels = new CompassLabels(this, font, places, names, under, scale);
            if (labels.clean && labels.share < CROWDED) break;
        }
    }

    /**
     * The sizes a skill's name may be written in, on any tree, largest first. A letter's pixels are whole screen pixels
     * at each of them (or a pixel and a half where the menu's scale has nothing between), so small names stay crisp.
     */
    public static List<Float> letterSizes() {
        int gui = (int) Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        List<Float> out = new ArrayList<>();
        for (int k = gui; k >= 1; k--) if (k / (float) gui >= .5F) out.add(k / (float) gui);
        if (gui < 3) out.add(out.size() - (gui == 2 ? 1 : 0), .75F);
        if (out.getLast() > .5F) out.add(.5F);
        return out;
    }

    /**
     * Every node's place for names of this size. Along a north or south branch those on one ring stand side by side;
     * along an east or west one they stand over each other, far enough apart for the name of the one inside.
     */
    private List<Place> lay(Font font, float scale) {
        List<Place> out = new ArrayList<>();
        List<SkillCatalog.Node> nodes = SkillCatalog.nodes(power);
        for (int b = 0; b < branches; b++) {
            int branch = b;
            boolean side = side(b);
            List<Integer> levels = nodes.stream().filter(n -> n.branch() == branch).map(SkillCatalog.Node::opensAt).distinct().sorted().toList();
            for (int k = 0; k < levels.size(); k++) {
                int level = levels.get(k), of;
                List<SkillCatalog.Node> here = nodes.stream().filter(n -> n.branch() == branch && n.opensAt() == level).toList();
                of = here.size();
                float reach = 0, apart, name = CompassLabels.tall(2, scale);
                for (SkillCatalog.Node n : here) reach = Math.max(reach, extent(n));
                if (side) {
                    float need = 2 * reach + name + 5, room = Math.min(cy - top, top + height - cy) - reach - name - 6;
                    apart = Math.max(need, ry * .27F);
                    // Two of them stand clear of the names on the rings beside them; more share out what room there is.
                    apart = of == 2 ? 2 * Math.min(room, Math.max(apart / 2, need * .8F)) : Math.min(apart, 2 * room / Math.max(1, of - 1));
                } else {
                    apart = Math.max(34, Math.min(rx * .23F, 64));
                    if (of > 2) for (int i = 1; i < of - 1; i++) apart = Math.max(apart, Math.min(rx * .5F, 2 * reach + font.width(here.get(i).name()) * scale + 7));
                }
                for (int i = 0; i < of; i++) {
                    float across = (i - (of - 1) / 2F) * apart, ring = ring(k, levels.size()), along = ring * (side ? rx : ry);
                    // A ring bends a little toward the middle at its ends, as a ring does.
                    float bow = side ? across * across / (7.4F * ry) * rx / ry : Math.min(3, across * across / (7.4F * rx) * ry / rx);
                    float way = b == 1 || b == 0 ? along - bow : bow - along;
                    out.add(new Place(here.get(i), k, i, of, side ? cx + way : cx + across, side ? cy + across : cy + way, ring));
                }
            }
        }
        return out;
    }

    /** How far a node's picture reaches from its middle, the ring round it included: names keep clear of that. */
    float extent(SkillCatalog.Node n) {
        float[] of = switch (look) {
            // A plain one, an active, a Signature, a capstone: in lengths of the node itself.
            case AURORA -> new float[] {1, 1.75F, 1.75F, 1.05F};
            case SUNBORN -> new float[] {1.3F, 1.5F, 1.75F, 1.7F};
            case WORLDWALKING -> new float[] {1.45F, 1.75F, 1.5F, 1.5F};
            case REDSHIFT -> new float[] {1.1F, 1.8F, 1.45F, 1.75F};
            case HEAVYWEIGHT -> new float[] {1, 1.2F, 1, 1.2F};
            case SHADE -> new float[] {.85F, 1.15F, .75F, .9F};
            case OVERGROWTH -> new float[] {1.25F, 1.5F, 1.35F, 1.75F};
            case ENTROPY -> new float[] {1.6F, 1.6F, 1.45F, 1.6F};
            case DUPLICATION -> new float[] {1.35F, 1.35F, 1.05F, 1.5F};
            case MIRAGE -> new float[] {1.85F, 2.25F, 1.95F, 2.15F};
            case ELECTRO -> new float[] {1.3F, 1.42F, 1.22F, 1.42F};
            case PYRO -> new float[] {1.35F, 1.42F, 1.5F, 1.35F};
            case GEO, CRYO, FLIGHT, RADIATION, INVISIBILITY, REGEN, SHAPE, SONIC, SPEED, TELEPATHY, MATTER, KINETIC, MIMIC -> new float[] {1.35F, 1.55F, 1.45F, 1.65F};
            case HYDRO -> new float[] {1.35F, 1.55F, 1.45F, 1.65F};
            case VIBE -> new float[] {1.4F, 1.4F, 1.35F, 1.55F};
            case TIME -> new float[] {1.3F, 1.38F, 1.18F, 1.55F};
        };
        return unit() * size(n) * of[n.capstone() ? 3 : n.signature() ? 2 : n.active() ? 1 : 0];
    }
    /** Half the width of a branch's own art, which a name beside it keeps clear of. */
    float clear(int branch) {
        return r * switch (look) {
            case AURORA, SUNBORN -> .02F;
            case WORLDWALKING -> .1F;
            case REDSHIFT -> branch == 0 ? .1F : .075F;
            case HEAVYWEIGHT -> branch == 3 ? .085F : .06F;
            case SHADE, OVERGROWTH -> .045F;
            case ENTROPY -> .065F;
            case DUPLICATION -> side(branch) ? .055F : .145F;
            case MIRAGE -> side(branch) ? .09F : .075F;
            case ELECTRO, PYRO -> .035F;
            case HYDRO, GEO, CRYO, FLIGHT, RADIATION, INVISIBILITY, REGEN, SHAPE, SONIC, SPEED, TELEPATHY, MATTER, KINETIC, MIMIC -> .055F;
            case VIBE -> .04F;
            case TIME -> .03F;
        };
    }
    /** Lines of a power's own art that a name had better not be written over (Space-Time's hands and their forks). */
    List<CompassLabels.Box> lines(List<Place> on) { return look == Look.TIME ? TimeCompass.lines(this, on) : List.of(); }
    /** The room the middle takes. */
    CompassLabels.Box heart() {
        float wide = look == Look.HEAVYWEIGHT ? .14F : .165F, up = look == Look.HEAVYWEIGHT ? .27F : look == Look.SHADE ? .23F : look == Look.MIRAGE ? .2F : wide, down = look == Look.HEAVYWEIGHT ? .1F : look == Look.SHADE ? .2F : wide;
        return new CompassLabels.Box(cx - wide * r, cy - up * r, 2 * wide * r, (up + down) * r);
    }

    private String opensAt(int branch) {
        return "opens at Level " + SkillCatalog.nodes(power).stream().filter(n -> n.branch() == branch).mapToInt(SkillCatalog.Node::opensAt).min().orElse(1);
    }

    static boolean side(int branch) { return branch == 1 || branch == 2; }

    public List<Place> places() { return places; }
    /** The size its names are written in, below 0 if some had to lie over something (the preview checks that none do). */
    public float lettering() { return labels.clean ? labels.scale : -labels.scale; }
    public float share() { return labels.share; }
    /** Where each skill's name is written, for art that keeps quiet behind them. */
    List<CompassLabels.Label> names() { return labels.labels; }

    /** The node under the mouse (the nearest one within reach of it), or null. */
    public Place at(double mouseX, double mouseY) {
        Place best = null;
        double near = Math.max(8, r * .09F);
        for (Place p : places) {
            double d = Math.hypot(p.x - mouseX, p.y - mouseY);
            if (d < near) { near = d; best = p; }
        }
        return best;
    }

    /** What pressing the middle of the compass does, if this power's does anything (Entropy's plate: everything old falls off it; you: every row comes home; whoever stands in Mirage's claps; Electrokinesis's globe: the circuit closes; Vibe's drum: a blow on it; Space-Time's clock: a second is taken; Pyrokinesis's coal: a breath). */
    public Runnable middle(double mouseX, double mouseY) {
        if (look == Look.ENTROPY && EntropyCompass.onPlate(this, mouseX, mouseY)) return EntropyCompass::knock;
        if (look == Look.DUPLICATION && DuplicationCompass.onYou(this, mouseX, mouseY)) return DuplicationCompass::foldIn;
        if (look == Look.MIRAGE && MirageCompass.onThem(this, mouseX, mouseY)) return MirageCompass::clap;
        if (look == Look.VIBE && VibeCompass.onDrum(this, mouseX, mouseY)) return VibeCompass::tap;
        if (look == Look.TIME && TimeCompass.onClock(this, mouseX, mouseY)) return TimeCompass::take;
        if (look == Look.GEO && GeoCompass.onYou(this, mouseX, mouseY)) return GeoCompass::stamp;
        if (look == Look.CRYO && CryoCompass.onYou(this, mouseX, mouseY)) return CryoCompass::crack;
        if (look == Look.FLIGHT && FlightCompass.onYou(this, mouseX, mouseY)) return FlightCompass::fold;
        if (look == Look.REGEN && RegenCompass.onYou(this, mouseX, mouseY)) return RegenCompass::hurt;
        if (look == Look.SHAPE && ShapeCompass.onYou(this, mouseX, mouseY)) return ShapeCompass::change;
        if (look == Look.SONIC && SonicCompass.onYou(this, mouseX, mouseY)) return SonicCompass::sing;
        if (look == Look.SPEED && SpeedCompass.onYou(this, mouseX, mouseY)) return SpeedCompass::run;
        if (look == Look.TELEPATHY && TelepathyCompass.onYou(this, mouseX, mouseY)) return TelepathyCompass::take;
        if (look == Look.MATTER && AssemblyCompass.onYou(this, mouseX, mouseY)) return AssemblyCompass::turn;
        if (look == Look.KINETIC && KineticCompass.onYou(this, mouseX, mouseY)) return KineticCompass::toss;
        if (look == Look.MIMIC && MimicCompass.onYou(this, mouseX, mouseY)) return MimicCompass::pose;
        if (look == Look.INVISIBILITY && InvisibilityCompass.onYou(this, mouseX, mouseY)) return InvisibilityCompass::find;
        if (look == Look.RADIATION && RadiationCompass.onYou(this, mouseX, mouseY)) return RadiationCompass::vent;
        if (look == Look.HYDRO && HydroCompass.onYou(this, mouseX, mouseY)) return HydroCompass::send;
        if (look == Look.PYRO && PyroCompass.onChest(this, mouseX, mouseY)) return PyroCompass::breathe;
        return look == Look.ELECTRO && ElectroCompass.onGlobe(this, mouseX, mouseY) ? ElectroCompass::close : null;
    }

    float px(float angle, float radius) { return cx + (float) Math.cos(angle) * radius * rx; }
    float py(float angle, float radius) { return cy + (float) Math.sin(angle) * radius * ry; }
    /** The bearing of a point on the screen, on this flattened compass. */
    private float bearing(double x, double y) { return (float) Math.atan2((y - cy) / ry, (x - cx) / rx); }

    // ---- what moves: kept between frames, one compass at a time

    private static final Map<String, Set<String>> KNOWN = new HashMap<>();
    record Ripple(String node, float at) {}
    static final List<Ripple> RIPPLES = new ArrayList<>();
    static float pointer = -HALF_PI, focus;
    private static float spin, last;

    private static float seconds() { return (Util.getMillis() % 3_600_000L) / 1000F; }
    static float wrap(float a) { return (float) Math.atan2(Math.sin(a), Math.cos(a)); }

    private void step(float now, Set<String> learned, boolean near, float toward) {
        Set<String> known = KNOWN.put(power, new HashSet<>(learned));
        if (known != null) for (String id : learned) if (!known.contains(id)) RIPPLES.add(new Ripple(id, now));
        RIPPLES.removeIf(p -> now - p.at > 1.6F || now < p.at);
        float dt = Math.clamp(now - last, 0, .05F);
        last = now;
        float target = near ? toward : look.rest, off = wrap(target - pointer);
        spin += (55 * off - 6.5F * spin) * dt;
        pointer += spin * dt;
        focus += ((near ? Math.max(0, 1 - Math.abs(off) / .5F) : 0) - focus) * Math.min(1, dt * 8);
    }

    // ---- drawing

    /**
     * Draws the whole compass: the night (or the dusk) behind it, the four branches, the middle, every node, the pointer
     * that follows the mouse, and every name there is room for. {@code named} says which nodes may be named.
     */
    public void draw(GuiGraphics g, Font font, Function<SkillCatalog.Node, State> state, Set<String> learned, int level,
                     String selected, int mouseX, int mouseY) {
        float now = seconds(), t = VisualComfort.reduceFlashing() ? now * .3F : now;
        boolean inside = mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + height;
        boolean near = inside && Math.hypot(mouseX - cx, mouseY - cy) > r * .1F;
        step(now, learned, near, bearing(mouseX, mouseY));
        boolean sun = look == Look.SUNBORN;
        Place over = inside ? at(mouseX, mouseY) : null;

        g.fill(left, top, left + width, top + height, look.dark);
        g.flush();
        g.enableScissor(left, top, left + width, top + height);
        if (look == Look.WORLDWALKING) SeamCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.REDSHIFT) RingCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.HEAVYWEIGHT) SlateCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.SHADE) LampCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.OVERGROWTH) BoughCompass.draw(this, g, state, learned, level, over, selected, now);
        else if (look == Look.ENTROPY) EntropyCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.DUPLICATION) DuplicationCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.MIRAGE) MirageCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.ELECTRO) ElectroCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.PYRO) PyroCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.GEO) GeoCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.FLIGHT) FlightCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.SHAPE) ShapeCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.SONIC) SonicCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.SPEED) SpeedCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.TELEPATHY) TelepathyCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.MATTER) AssemblyCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.KINETIC) KineticCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.MIMIC) MimicCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.REGEN) RegenCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.INVISIBILITY) InvisibilityCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.RADIATION) RadiationCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.CRYO) CryoCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.HYDRO) HydroCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.VIBE) VibeCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else if (look == Look.TIME) TimeCompass.draw(this, g, state, learned, level, over, selected, now, mouseX, mouseY);
        else field(g, state, learned, level, selected, over, t, now, sun, inside, mouseX, mouseY);
        names(g, font, state, learned, level, over);
        g.flush();
        g.disableScissor();
    }

    /** Aurora's and Sunborn's charts, whose art is all light. */
    private void field(GuiGraphics g, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, String selected, Place over, float t, float now, boolean sun, boolean inside, int mouseX, int mouseY) {
        Light light = new Light(g.pose().last().pose());
        dust(light, t, sun);
        light.blob(cx, cy, rx * 1.1F, ry * 1.1F, sun ? 0x3C220C : 0x14283C, .5F);
        for (int b = 0; b < branches; b++) {
            if (sun) beams(light, b, t, now, learned, level);
            else curtain(light, b, t, now, learned, level, inside ? mouseX : cx, inside ? mouseY : cy);
        }
        if (sun) sun(light, t, level); else rose(light, t, level, inside, mouseX, mouseY);
        for (Place p : places) {
            boolean lit = p == over || p.node.id().equals(selected);
            if (sun) drop(light, p, state, lit, t); else lode(light, p, state, lit, t);
        }
        if (sun) lens(light, t, mouseX, mouseY);
        light.finish(true);
        if (!sun) { Light solid = new Light(g.pose().last().pose()); needle(solid); solid.finish(false); }
    }

    /** Stars turning in and out (Aurora's night), or motes drifting up through the light (Sunborn's). */
    private void dust(Light light, float t, boolean sun) {
        for (int i = 0; i < 90; i++) {
            float x = hash(i * 3.1F + 1), y = hash(i * 7.7F + 2), z = .3F + .45F * hash(i * 1.3F), phase = hash(i * 5.9F) * TAU;
            if (sun) { y = ((y - t * .006F * (z + .4F)) % 1 + 1) % 1; x += .01F * Math.sin(t * .5F + phase); }
            float a = sun ? .08F + .3F * (.5F + .5F * sin(t * 1.3F + phase)) : .12F + .4F * (.5F + .5F * sin(t * 1.3F + phase));
            light.square(left + x * width, top + y * height, z, sun ? 0xFFD696 : 0xDCEBFF, a);
        }
    }

    static float hash(float x) { double v = Math.sin(x * 127.1) * 43758.5453; return (float) (v - Math.floor(v)); }
    static float sin(float x) { return (float) Math.sin(x); }
    static float bell(float x, float width) { float q = x / width; return (float) Math.exp(-q * q); }

    boolean opened(int branch, int level) {
        return places.stream().filter(p -> p.node.branch() == branch).anyMatch(p -> level >= p.node.opensAt());
    }
    /** How far out a branch is lit: to the furthest thing learned in it, or a glimmer at its root. */
    float reach(int branch, Set<String> learned) {
        float out = 0;
        for (Place p : places) if (p.node.branch() == branch && learned.contains(p.node.id())) out = Math.max(out, p.radius);
        return out;
    }
    /** How much a newly learned node lifts the light at {@code angle} in its branch, spreading out from it. */
    private float ripple(int branch, float angle, float now) {
        float lift = 0;
        for (Ripple one : RIPPLES) for (Place p : places) {
            if (p.node.branch() != branch || !p.node.id().equals(one.node)) continue;
            float dt = now - one.at, d = (float) Math.hypot(px(angle, p.radius) - p.x, py(angle, p.radius) - p.y) / r;
            lift += 1.5F * bell(d - dt * .87F, .13F) * Math.max(0, 1 - dt / 1.6F) + 1.2F * Math.max(0, 1 - dt / .5F) * bell(d, .15F);
        }
        return lift;
    }

    // -- Aurora: curtains, Lodes, a compass

    private static final float[] GREEN = {77, 255, 153}, TEAL = {46, 217, 219}, VIOLET = {153, 92, 255}, RED = {255, 51, 66},
            ROSE = {255, 120, 140}, SEAM = {210, 255, 255};

    /** A curtain's colour going up it: a green hem, then teal and violet, or rose and red in the Storm. */
    private static void aurora(float u, boolean red, float white, float[] out) {
        float[] mid = red ? ROSE : TEAL, high = red ? RED : VIOLET;
        if (u < .12F) mix(GREEN, GREEN, 0, out);
        else if (u < .4F) mix(GREEN, mid, (u - .12F) / .28F, out);
        else mix(mid, high, Math.min(1, (u - .4F) / .35F), out);
        if (white > 0) mix(out, SEAM, Math.min(1, white), out);
    }
    private static void mix(float[] a, float[] b, float k, float[] out) { for (int i = 0; i < 3; i++) out[i] = a[i] + (b[i] - a[i]) * k; }

    private void curtain(Light light, int branch, float t, float now, Set<String> learned, int level, float mouseX, float mouseY) {
        boolean red = branch == 3, open = opened(branch, level);
        float bearing = BEARING[branch], seed = SEED[branch], out = reach(branch, learned), from = ring(0) - .075F, end = 1.06F;
        float lit = out > 0 ? out + .09F : from + .06F, pull = Math.min(1, (float) Math.hypot(mouseX - cx, mouseY - cy) / (r * .4F)), toward = bearing(mouseX, mouseY);
        int slices = 56;
        float[] c = new float[3];
        for (int j = 0; j < slices; j++) {
            float a0 = bearing - SPAN + 2 * SPAN * j / slices, a1 = bearing - SPAN + 2 * SPAN * (j + 1.03F) / slices, am = (a0 + a1) / 2;
            // The hem folds and the folds travel along it; the rays slide sideways and flicker.
            float fold = .024F * sin(am * 11 - t * 1.3F + seed) + .012F * sin(am * 23 + t * 1.9F), s = j - t * 3.2F + seed * 13;
            float k = sin(s * .93F + t * 1.7F) * sin(s * .41F - t * .9F + seed) * .5F + .5F;
            k = k * k * (.6F + .4F * sin(s * 2.7F + t * 4 + seed));
            float edge = Math.min(1, Math.min(j, slices - 1 - j) / 7F);
            float ghost = (open ? .08F : .1F) * edge * (.6F + .6F * k) * (.8F + .2F * sin(t * 1.1F + j * .2F));
            for (int q = 0; q < 5; q++) {
                float u0 = q / 5F, u1 = (q + 1) / 5F;
                light.color(red ? 0x96465A : 0x995CFF);
                light.band(this, a0, a1, lerp(u0, from, end) + fold, lerp(u1, from, end) + fold, ghost * (1 - u0), ghost * (1 - u1));
            }
            if (!open) continue;
            float boost = ripple(branch, am, now) + .55F * pull * bell(wrap(am - toward), .24F);
            float strong = (.3F + .9F * k) * edge * (.85F + boost) * (out > 0 ? 1 : .55F);
            float hem = from + fold, crest = lit + fold * 1.5F + .035F * sin(am * 5 + t * .9F + seed);
            float w1 = ((t * .22F + .12F * sin(am * 3 + t * .5F) + seed) % 1 + 1) % 1, w2 = (w1 + .5F) % 1;
            int steps = 9;
            float[] c0 = new float[3];
            float before = 0;
            for (int q = 0; q <= steps; q++) {
                float u = q / (float) steps, wave = .9F * (bell(u - w1, .09F) + bell(u - w2, .09F)) * (1 - u);
                float shape = u < .06F ? 1.3F : 1.25F * (float) Math.pow(1 - u, 1.3);
                float alpha = Math.clamp(strong * (shape + wave * (.5F + k)), 0, 1);
                aurora(u, red, wave * .8F + boost * .3F, c);
                if (q > 0) light.band(this, a0, a1, lerp((q - 1) / (float) steps, hem, crest), lerp(u, hem, crest), c0, before, c, alpha);
                System.arraycopy(c, 0, c0, 0, 3);
                before = alpha;
            }
        }
    }

    private static float lerp(float t, float a, float b) { return a + (b - a) * t; }

    static float size(SkillCatalog.Node n) {
        return n.capstone() ? 1.28F : n.signature() ? 1.55F : n.active() ? 1.15F : n.evolution() ? 1.08F : 1;
    }
    /** The scale nodes are drawn at: a passive's half length. */
    float unit() { return Math.max(3.4F, r * .037F); }

    /** A node as a Lode: a charged sliver standing along the field. A pair of evolutions lean together. */
    private void lode(Light light, Place p, Function<SkillCatalog.Node, State> state, boolean picked, float t) {
        SkillCatalog.Node n = p.node;
        State is = state.apply(n);
        boolean has = is == State.LEARNED, ready = is == State.READY, red = n.branch() == 3;
        float size = unit() * size(n), pulse = .55F + .45F * sin(t * 3 + p.radius * 15);
        float lean = n.evolution() ? twinLean(p) : 0, angle = (float) Math.atan2(p.y - cy, p.x - cx) + lean;
        int tint = red ? 0xFF788C : 0x5DE8E0;
        if (has) light.blob(p.x, p.y, size * 2.6F, size * 2.6F, tint, .4F);
        if (ready) light.blob(p.x, p.y, size * 2.2F, size * 2.2F, 0x2ED9DB, .2F * pulse);
        if (n.active() && !n.signature() && (has || ready)) light.donut(p.x, p.y, size * 1.5F, tint, has ? .4F : .2F);
        if (n.signature() && (has || ready)) light.donut(p.x, p.y, size * 1.5F, 0x4DFF99, has ? .6F + .2F * sin(t * 2) : .28F);
        if (picked) light.donut(p.x, p.y, size * 1.9F, 0xB8FFFF, .5F);
        int core = has ? 0xEFFFFD : ready ? 0x5CF2EC : 0x6B7480;
        float a = has ? 1 : ready ? .6F + .4F * pulse : is == State.WAITING ? .75F : .5F, w = size * .24F;
        light.spindle(p.x, p.y, angle, size, w, core, a);
        if (n.capstone()) light.spindle(p.x, p.y, angle + HALF_PI, size * .8F, w, core, a);
        if (has) light.spindle(p.x, p.y, angle, size * .7F, w * .5F, 0xFFFFFF, 1);
    }

    private float twinLean(Place p) {
        for (Place o : places) if (o.node.id().equals(p.node.rival())) {
            float mine = (float) Math.atan2(p.y - cy, p.x - cx), its = (float) Math.atan2(o.y - cy, o.x - cx);
            return Math.signum(wrap(its - mine)) * .42F;
        }
        return 0;
    }

    /** The middle: a compass rose in a ring of Lodes, more of them at Levels 10, 20 and 30, all turning to face the mouse. */
    private void rose(Light light, float t, int level, boolean inside, float mouseX, float mouseY) {
        for (int b = 0; b < BEARING.length; b++)
            light.spindle(cx + (float) Math.cos(BEARING[b]) * r * .06F, cy + (float) Math.sin(BEARING[b]) * r * .06F, BEARING[b], r * .05F, r * .012F, b == 3 ? 0xB8606C : 0x6F7D8A, .9F);
        int n = grown(level);
        for (int i = 0; i < n; i++) {
            float a = i / (float) n * TAU + t * .12F, x = cx + (float) Math.cos(a) * r * .135F, y = cy + (float) Math.sin(a) * r * .135F;
            float to = (float) Math.atan2(mouseY - y, mouseX - x), angle = inside ? a + wrap(to - a) * .75F : a;
            light.blob(x, y, r * .025F, r * .025F, 0x2ED9DB, inside ? .5F : .35F);
            light.spindle(x, y, angle, r * .024F, r * .006F, 0xE8FFFD, .95F);
        }
    }
    private static int grown(int level) { return level >= 30 ? 20 : level >= 20 ? 16 : level >= 10 ? 12 : 8; }

    /** The needle: its red end follows the mouse, and swings back to north when the mouse leaves. */
    private void needle(Light solid) {
        // On the flattened compass a bearing isn't an angle on the screen: point at where it lies.
        float a = (float) Math.atan2(Math.sin(pointer) * ry, Math.cos(pointer) * rx);
        float far = r * .16F, back = r * .11F, w = Math.max(1.2F, r * .022F), sx = -sin(a) * w, sy = (float) Math.cos(a) * w;
        float dx = (float) Math.cos(a), dy = sin(a);
        solid.color(0xDFE6EA); solid.tri(cx + sx, cy + sy, 1, cx - dx * back, cy - dy * back, 1, cx - sx, cy - sy, 1);
        solid.color(0xFF4656); solid.tri(cx + sx, cy + sy, 1, cx + dx * far, cy + dy * far, 1, cx - sx, cy - sy, 1);
        solid.disc(cx, cy, w * .9F, 0x26313D, 1);
        solid.disc(cx, cy, w * .45F, 0xB9C7CC, 1);
    }

    // -- Sunborn: sunbeams, drops of Daylight, the sun and a lens

    private static final float[] WHITE = {255, 250, 236}, GOLD = {255, 199, 87}, AMBER = {255, 148, 51}, DUSK = {255, 128, 112}, DEEP = {255, 80, 96};

    /** Sunlight's colour out along a beam: white at the root, gold, amber and rose (rose sooner in Corona). */
    private static void sunlight(float u, boolean red, float white, float[] out) {
        float turn = red ? .45F : .55F;
        if (u < .12F) mix(WHITE, GOLD, u / .12F, out);
        else if (u < turn) mix(GOLD, red ? DUSK : AMBER, (u - .12F) / (turn - .12F), out);
        else mix(red ? DUSK : AMBER, red ? DEEP : DUSK, Math.min(1, (u - turn) / .45F), out);
        if (white > 0) mix(out, WHITE, Math.min(1, white), out);
    }

    private void fan(Light light, float a0, float a1, float r0, float r1, boolean red, float white, float alpha, float power, float shift) {
        if (r1 <= r0 + .01F || alpha <= .002F) return;
        int steps = 7;
        float[] c0 = new float[3], c = new float[3];
        float before = 0;
        for (int q = 0; q <= steps; q++) {
            float u = q / (float) steps, a = Math.clamp(alpha * (u < .05F ? 1.05F : (float) Math.pow(1 - u, power)), 0, 1);
            sunlight(shift + (1 - shift) * u, red, white, c);
            if (q > 0) light.band(this, a0, a1, lerp((q - 1) / (float) steps, r0, r1), lerp(u, r0, r1), c0, before, c, a);
            System.arraycopy(c, 0, c0, 0, 3);
            before = a;
        }
    }

    private void beams(Light light, int branch, float t, float now, Set<String> learned, int level) {
        boolean red = branch == 3, open = opened(branch, level);
        float bearing = BEARING[branch], seed = SEED[branch], out = reach(branch, learned), from = ring(0) - .085F, end = 1.08F, lit = out > 0 ? out + .09F : from + .06F;
        int slices = 36;
        for (int j = 0; j < slices; j++) {
            float a0 = bearing - SPAN + 2 * SPAN * j / slices, a1 = bearing - SPAN + 2 * SPAN * (j + 1.03F) / slices, am = (a0 + a1) / 2;
            float edge = Math.min(1, Math.min(j, slices - 1 - j) / 6F), boost = open ? ripple(branch, am, now) + .6F * focus * bell(wrap(am - pointer), .22F) : 0;
            fan(light, a0, a1, from, end, red, 0, (open ? .07F : .05F) * edge * (1 + boost), 1, .5F);
            if (open) fan(light, a0, a1, from, lit, red, boost * .35F, .22F * edge * (1 + boost) * (out > 0 ? 1 : .5F), 1.2F, 0);
        }
        // The rays: they sway and flicker, widening as they go.
        int rays = 13;
        for (int j = 0; j < rays; j++) {
            float c = bearing - SPAN * .9F + 2 * SPAN * .9F * (j + .5F) / rays + .035F * sin(t * .45F + j * 1.7F + seed), w = .016F + .026F * (.5F + .5F * sin(j * 2.3F + seed));
            float k = .5F + .5F * sin(t * 1.7F + j * 1.9F + seed * 3);
            k = .35F + .65F * k * k;
            float boost = open ? ripple(branch, c, now) + .6F * focus * bell(wrap(c - pointer), .22F) : 0, len = (lit - from) * (.8F + .3F * (.5F + .5F * sin(j * 3.1F + seed + t * .5F)));
            fan(light, c - w, c + w, from, end, red, 0, (open ? .06F : .05F) * k, 1, .4F);
            if (open) fan(light, c - w, c + w, from, from + len, red, boost * .4F, (out > 0 ? .62F : .3F) * k * (1 + boost), 1.1F, 0);
        }
        if (!open) return;
        // Halos of light running out along the beam, as they do down Burning Glass.
        for (int k = 0; k < 3; k++) {
            float f = ((t * .2F + k / 3F + seed) % 1 + 1) % 1, at = from + (lit - from) * f, thick = .018F;
            for (int j = 0; j < 24; j++) {
                float a0 = bearing - SPAN + 2 * SPAN * j / 24, a1 = bearing - SPAN + 2 * SPAN * (j + 1.03F) / 24, edge = Math.min(1, Math.min(j, 23 - j) / 5F);
                float a = .42F * edge * sin((float) Math.PI * f) * (out > 0 ? 1 : .4F);
                light.color(0xFFEDB8);
                light.band(this, a0, a1, at - thick, at, 0, a);
                light.band(this, a0, a1, at, at + thick, a, 0);
            }
        }
    }

    /** A node as a drop of Daylight; a learned one is a small sun, a pair of evolutions held in one lens. */
    private void drop(Light light, Place p, Function<SkillCatalog.Node, State> state, boolean picked, float t) {
        SkillCatalog.Node n = p.node;
        State is = state.apply(n);
        boolean has = is == State.LEARNED, ready = is == State.READY, red = n.branch() == 3;
        float size = unit() * .72F * size(n), pulse = .55F + .45F * sin(t * 3 + p.radius * 15);
        int tint = red ? 0xFF9078 : 0xFFC757;
        if (n.evolution()) for (Place o : places) if (o.node.id().equals(n.rival()) && o.index > p.index && is != State.LOCKED) {
            float mx = (p.x + o.x) / 2, my = (p.y + o.y) / 2, half = (float) Math.hypot(o.x - p.x, o.y - p.y) / 2 + size * 2.4F;
            boolean flat = Math.abs(o.x - p.x) > Math.abs(o.y - p.y);
            float thin = Math.min(half * .42F, size * 4.5F);
            light.hoop(mx, my, flat ? half : thin, flat ? thin : half, .16F, 0xFFEDB8, .3F);
        }
        if (has) light.blob(p.x, p.y, size * 3.4F, size * 3.4F, tint, .45F);
        if (ready) light.blob(p.x, p.y, size * 2.8F, size * 2.8F, 0xFFC757, .24F * pulse);
        if (n.active() && !n.signature() && (has || ready)) light.donut(p.x, p.y, size * 1.8F, tint, has ? .45F : .24F);
        if (picked) light.donut(p.x, p.y, size * 2.5F, 0xFFF6E2, .55F);
        if (has) light.burst(p.x, p.y, n.signature() ? 12 : 8, size * .8F, size * (n.signature() ? 3.4F : 2.2F), size * .3F, t * (n.signature() ? .5F : .25F) + p.radius * 7, 0xFFEDB8, .85F, t);
        else if (n.signature() && ready) light.burst(p.x, p.y, 12, size * .8F, size * 2.5F, size * .26F, t * .3F, 0xFFC757, .4F * pulse, t);
        if (n.capstone() && (has || ready)) for (int i = 0; i < 4; i++)
            light.ray(p.x, p.y, t * .15F + .4F + i * HALF_PI, size * .4F, size * (has ? 3.6F : 2.6F) * (i % 2 == 1 ? .7F : 1), size * .34F, 0xFFFAEC, has ? 1 : .45F * pulse);
        if (has) { light.disc(p.x, p.y, size, tint, 1); light.disc(p.x, p.y, size * .72F, 0xFFEDB8, 1); light.disc(p.x, p.y, size * .4F, 0xFFFFFF, 1); }
        else if (ready) { light.disc(p.x, p.y, size * .85F, 0xFFC757, .5F + .3F * pulse); light.disc(p.x, p.y, size * .5F, 0xFFEDB8, .6F + .3F * pulse); }
        else light.disc(p.x, p.y, size * .8F, 0x8A7C6A, is == State.WAITING ? .85F : .55F);
    }

    /** The middle: a sun that grows with Level (more rays, a halo at 20, an aureole at 30), its rays leaning to the lens. */
    private void sun(Light light, float t, int level) {
        int n = grown(level);
        float disc = r * (.045F + .0007F * level);
        if (level >= 30) light.burst(cx, cy, 24, disc * 1.1F, r * .19F, disc * .12F, -t * .04F, 0xFFEDB8, .3F, t);
        light.blob(cx, cy, r * .2F, r * .2F, 0xFF9433, .32F);
        for (int i = 0; i < n * 2; i++) {
            float a = i / (n * 2F) * TAU + t * .06F, lean = 1 + 1.1F * focus * bell(wrap(a - pointer), .4F);
            float len = disc + r * (i % 2 == 1 ? .035F : .07F) * (.85F + .15F * sin(t * 1.6F + i * 1.3F)) * lean;
            light.ray(cx, cy, a, disc * .85F, len, disc * (i % 2 == 1 ? .16F : .24F), 0xFFC757, .8F);
            light.ray(cx, cy, a, disc * .85F, disc + (len - disc) * .6F, disc * (i % 2 == 1 ? .07F : .1F), 0xFFFAEC, .9F);
        }
        if (level >= 20) light.donut(cx, cy, r * .115F, 0xFFEDB8, .36F + .08F * sin(t * 1.4F));
        light.disc(cx, cy, disc, 0xFFC757, 1); light.disc(cx, cy, disc * .7F, 0xFFEDB8, 1);
        light.blob(cx, cy, disc * 2.2F, disc * 2.2F, 0xFFFFFF, .4F);
    }

    /** The lens: it swings round the sun to face the mouse, and brings its light to a burning point there. */
    private void lens(Light light, float t, float mouseX, float mouseY) {
        float a = (float) Math.atan2(Math.sin(pointer) * ry, Math.cos(pointer) * rx), lx = cx + (float) Math.cos(a) * r * .155F, ly = cy + sin(a) * r * .155F;
        float half = r * .055F, sx = -sin(a) * half, sy = (float) Math.cos(a) * half, f = focus;
        if (f > .01F) {
            light.color(0xFFDF9A);
            light.tri(lx + sx, ly + sy, .1F * f, mouseX, mouseY, .6F * f, lx - sx, ly - sy, .1F * f);
            light.blob(mouseX, mouseY, r * .09F, r * .09F, 0xFFC757, .45F * f);
            light.blob(mouseX, mouseY, r * .035F, r * .035F, 0xFFFAEC, .95F * f);
            for (int i = 0; i < 4; i++) light.ray(mouseX, mouseY, t * .8F + i * HALF_PI, r * .006F, r * (i % 2 == 1 ? .05F : .085F), r * .008F, 0xFFFAEC, .8F * f);
        }
        light.hoop(lx, ly, half, .3F, a, .2F, 0xFFFAEC, .95F);
        light.blob(lx, ly, half * 1.4F, half * 1.4F, 0xFFC757, .25F + .15F * Math.min(1, Math.abs(spin) / 4));
    }

    // -- names

    /**
     * The words: each branch's name at its end with how much of it is learned, and each skill's name in the place
     * {@link CompassLabels} found for it. What a locked skill is stays hidden, as in every tree: the Level it opens at is
     * written there instead.
     */
    private void names(GuiGraphics g, Font font, Function<SkillCatalog.Node, State> state, Set<String> learned, int level, Place over) {
        int bright = look.bright, ready = look.ready, dim = look.dim;
        float scale = labels.scale;
        for (CompassLabels.Title one : labels.titles) {
            List<Place> mine = places.stream().filter(p -> p.node.branch() == one.branch()).toList();
            int first = mine.stream().mapToInt(p -> p.node.opensAt()).min().orElse(1);
            long have = mine.stream().filter(p -> learned.contains(p.node.id())).count();
            CompassLabels.Box box = one.box();
            // Set against the side of the page or the branch it stands at.
            float at = side(one.branch()) ? one.branch() == 1 ? 1 : 0 : box.x() + box.w() / 2 < cx ? 1 : 0;
            text(g, font, one.name(), box, at, 0, labels.titleScale, level < first ? 0xFFDC96A0 : bright);
            text(g, font, level < first ? opensAt(one.branch()) : have + " of " + mine.size(), box, at, 9 * labels.titleScale, scale, dim);
        }
        for (CompassLabels.Label one : labels.labels) {
            State is = state.apply(one.place().node);
            float at = switch (one.side()) { case RIGHT -> 0; case LEFT -> 1; default -> .5F; };
            CompassLabels.Box box = one.box();
            if (is == State.LOCKED) {
                String opens = "Lv " + one.place().node.opensAt();
                float w = font.width(opens) * scale, h = 8 * scale;
                // As near the node as the name would have been.
                CompassLabels.Box small = switch (one.side()) {
                    case RIGHT -> new CompassLabels.Box(box.x(), box.y() + (box.h() - h) / 2, w, h);
                    case LEFT -> new CompassLabels.Box(box.x() + box.w() - w, box.y() + (box.h() - h) / 2, w, h);
                    case ABOVE -> new CompassLabels.Box(Math.clamp(one.place().x - w / 2, box.x(), Math.max(box.x(), box.x() + box.w() - w)), box.y() + box.h() - h, w, h);
                    case BELOW -> new CompassLabels.Box(Math.clamp(one.place().x - w / 2, box.x(), Math.max(box.x(), box.x() + box.w() - w)), box.y(), w, h);
                };
                text(g, font, opens, small, 0, 0, scale, (dim & 0xFFFFFF) | 0x90000000);
                continue;
            }
            int color = one.place() == over ? 0xFFFFFFFF : is == State.LEARNED ? bright : is == State.READY ? ready : dim;
            for (int i = 0; i < one.lines().size(); i++) text(g, font, one.lines().get(i), box, at, i * 9 * scale, scale, color);
        }
    }

    /** One line in a box, against its left (0), its right (1) or down its middle, on a soft dark backing so it reads over the light. */
    private static void text(GuiGraphics g, Font font, String text, CompassLabels.Box box, float at, float down, float scale, int color) {
        int w = font.width(text);
        g.pose().pushPose();
        g.pose().translate(box.x() + (box.w() - w * scale) * at, box.y() + down, 0);
        g.pose().scale(scale, scale, 1);
        g.fill(-1, -1, w, 8, 0x60000000);
        g.drawString(font, text, 0, 0, color, true);
        g.pose().popPose();
    }

    /** Coloured triangles in one batch, added as light or laid over. */
    static final class Light {
        /** The game's own builder takes one batch at a time, so a second one that is filled beside it has its own room. */
        private static final com.mojang.blaze3d.vertex.ByteBufferBuilder SECOND = new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 19);
        private final BufferBuilder out;
        private final Matrix4f pose;
        private float red = 1, green = 1, blue = 1;

        Light(Matrix4f pose) { this.pose = pose; out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR); }
        /** A batch to fill at the same time as another: finish both. */
        static Light beside(Matrix4f pose) { return new Light(pose, new BufferBuilder(SECOND, VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR)); }
        private Light(Matrix4f pose, BufferBuilder out) { this.pose = pose; this.out = out; }

        void color(int rgb) { red = ((rgb >> 16) & 255) / 255F; green = ((rgb >> 8) & 255) / 255F; blue = (rgb & 255) / 255F; }

        private void point(float x, float y, float a) { out.addVertex(pose, x, y, 0).setColor(red, green, blue, Math.clamp(a, 0F, 1F)); }
        private void point(float x, float y, float[] c, float a) { out.addVertex(pose, x, y, 0).setColor(c[0] / 255F, c[1] / 255F, c[2] / 255F, Math.clamp(a, 0F, 1F)); }

        void tri(float x1, float y1, float a1, float x2, float y2, float a2, float x3, float y3, float a3) { point(x1, y1, a1); point(x2, y2, a2); point(x3, y3, a3); }

        /** A slice of a ring between two bearings, fading from one radius to the other. */
        void band(CompassTree on, float a0, float a1, float r0, float r1, float in, float outer) {
            float x0 = on.px(a0, r0), y0 = on.py(a0, r0), x1 = on.px(a1, r0), y1 = on.py(a1, r0), x2 = on.px(a1, r1), y2 = on.py(a1, r1), x3 = on.px(a0, r1), y3 = on.py(a0, r1);
            tri(x0, y0, in, x1, y1, in, x2, y2, outer); tri(x0, y0, in, x2, y2, outer, x3, y3, outer);
        }
        void band(CompassTree on, float a0, float a1, float r0, float r1, float[] c0, float in, float[] c1, float outer) {
            float x0 = on.px(a0, r0), y0 = on.py(a0, r0), x1 = on.px(a1, r0), y1 = on.py(a1, r0), x2 = on.px(a1, r1), y2 = on.py(a1, r1), x3 = on.px(a0, r1), y3 = on.py(a0, r1);
            point(x0, y0, c0, in); point(x1, y1, c0, in); point(x2, y2, c1, outer);
            point(x0, y0, c0, in); point(x2, y2, c1, outer); point(x3, y3, c1, outer);
        }

        /** Four corners in turn, each with its own colour (0 to 255) and strength. */
        void quad(float x0, float y0, float[] c0, float a0, float x1, float y1, float[] c1, float a1, float x2, float y2, float[] c2, float a2, float x3, float y3, float[] c3, float a3) {
            point(x0, y0, c0, a0); point(x1, y1, c1, a1); point(x2, y2, c2, a2);
            point(x0, y0, c0, a0); point(x2, y2, c2, a2); point(x3, y3, c3, a3);
        }

        void square(float x, float y, float s, int rgb, float a) { color(rgb); tri(x, y, a, x, y + s, a, x + s, y + s, a); tri(x, y, a, x + s, y + s, a, x + s, y, a); }

        /** A soft round glow, brightest in the middle. */
        void blob(float x, float y, float rx, float ry, int rgb, float a) {
            color(rgb);
            for (int i = 0; i < 20; i++) {
                float t0 = i / 20F * TAU, t1 = (i + 1) / 20F * TAU, c0 = (float) Math.cos(t0), s0 = sin(t0), c1 = (float) Math.cos(t1), s1 = sin(t1);
                // Two steps, so it falls away softly instead of as a cone.
                tri(x, y, a, x + c0 * rx * .45F, y + s0 * ry * .45F, a * .42F, x + c1 * rx * .45F, y + s1 * ry * .45F, a * .42F);
                ringQuad(x, y, c0, s0, c1, s1, rx * .45F, ry * .45F, rx, ry, a * .42F, 0);
            }
        }
        private void ringQuad(float x, float y, float c0, float s0, float c1, float s1, float ix, float iy, float ox, float oy, float in, float outer) {
            tri(x + c0 * ix, y + s0 * iy, in, x + c1 * ix, y + s1 * iy, in, x + c1 * ox, y + s1 * oy, outer);
            tri(x + c0 * ix, y + s0 * iy, in, x + c1 * ox, y + s1 * oy, outer, x + c0 * ox, y + s0 * oy, outer);
        }

        /** A soft ring of light at radius {@code r}. */
        void donut(float x, float y, float r, int rgb, float a) { hoop(x, y, r, r, .3F, rgb, a); }

        /** A soft elliptical ring, {@code thick} of its radius either side of the line. */
        void hoop(float x, float y, float rx, float ry, float thick, int rgb, float a) {
            color(rgb);
            for (int i = 0; i < 28; i++) {
                float t0 = i / 28F * TAU, t1 = (i + 1) / 28F * TAU, c0 = (float) Math.cos(t0), s0 = sin(t0), c1 = (float) Math.cos(t1), s1 = sin(t1);
                ringQuad(x, y, c0, s0, c1, s1, rx * (1 - thick), ry * (1 - thick), rx, ry, 0, a);
                ringQuad(x, y, c0, s0, c1, s1, rx, ry, rx * (1 + thick), ry * (1 + thick), a, 0);
            }
        }
        /** The same ring turned: {@code half} across, squashed to {@code flat} of that along {@code angle}. */
        void hoop(float x, float y, float half, float flat, float angle, float thick, int rgb, float a) {
            color(rgb);
            float ca = (float) Math.cos(angle), sa = sin(angle);
            float[] at = new float[8];
            for (int i = 0; i < 24; i++) for (int pass = 0; pass < 2; pass++) {
                float in = pass == 0 ? 1 - thick : 1, far = pass == 0 ? 1 : 1 + thick;
                for (int q = 0; q < 4; q++) {
                    float th = (i + (q == 1 || q == 2 ? 1 : 0)) / 24F * TAU, k = half * (q < 2 ? in : far), u = (float) Math.cos(th) * k * flat, v = sin(th) * k;
                    at[q * 2] = x + u * ca - v * sa; at[q * 2 + 1] = y + u * sa + v * ca;
                }
                float i0 = pass == 0 ? 0 : a, o0 = pass == 0 ? a : 0;
                tri(at[0], at[1], i0, at[2], at[3], i0, at[4], at[5], o0); tri(at[0], at[1], i0, at[4], at[5], o0, at[6], at[7], o0);
            }
        }

        void disc(float x, float y, float r, int rgb, float a) {
            color(rgb);
            for (int i = 0; i < 18; i++) {
                float t0 = i / 18F * TAU, t1 = (i + 1) / 18F * TAU;
                tri(x, y, a, x + (float) Math.cos(t0) * r, y + sin(t0) * r, a, x + (float) Math.cos(t1) * r, y + sin(t1) * r, a);
            }
        }

        /** A sliver pointed at both ends, {@code h} each way along {@code angle} and {@code w} each way across. */
        void spindle(float x, float y, float angle, float h, float w, int rgb, float a) {
            color(rgb);
            float dx = (float) Math.cos(angle), dy = sin(angle), sx = -dy * w, sy = dx * w;
            float[] along = {1, .45F, -.45F, -1}, wide = {0, .8F, .8F, 0};
            for (int i = 0; i < 3; i++) {
                float x0 = x + dx * h * along[i], y0 = y + dy * h * along[i], x1 = x + dx * h * along[i + 1], y1 = y + dy * h * along[i + 1], w0 = wide[i], w1 = wide[i + 1];
                tri(x0 + sx * w0, y0 + sy * w0, a, x0 - sx * w0, y0 - sy * w0, a, x1 - sx * w1, y1 - sy * w1, a);
                tri(x0 + sx * w0, y0 + sy * w0, a, x1 - sx * w1, y1 - sy * w1, a, x1 + sx * w1, y1 + sy * w1, a);
            }
        }

        /** A tapered wedge of light from {@code r0} to {@code r1}. */
        void ray(float x, float y, float angle, float r0, float r1, float w, int rgb, float a) {
            color(rgb);
            float dx = (float) Math.cos(angle), dy = sin(angle);
            tri(x + dx * r0 - dy * w, y + dy * r0 + dx * w, a, x + dx * r1, y + dy * r1, 0, x + dx * r0 + dy * w, y + dy * r0 - dx * w, a);
        }
        void burst(float x, float y, int n, float r0, float r1, float w, float turn, int rgb, float a, float t) {
            for (int i = 0; i < n; i++) ray(x, y, turn + i / (float) n * TAU, r0, r0 + (r1 - r0) * (i % 2 == 1 ? .55F : 1) * (.85F + .15F * sin(t * 2.1F + i * 1.7F)), w, rgb, a);
        }

        void finish(boolean add) {
            MeshData mesh = out.build();
            if (mesh == null) return;
            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            if (add) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            else RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            BufferUploader.drawWithShader(mesh);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableCull();
        }
    }
}
