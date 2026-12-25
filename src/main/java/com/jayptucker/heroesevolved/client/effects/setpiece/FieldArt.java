package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientFields;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.network.FieldsPayload.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * A force field ({@code forcefield/Fields}): a pane of air held so hard that it rings. What is seen of it is the still lines of
 * the note it holds, as sand shows them on a struck plate, sliding very slowly from one figure to the next; one set for each of
 * its skins, one behind another, so a better field is a closer net. Light gathers where it turns away from the eye, and where
 * the ground, a tree or a hand meets it.
 * <ul>
 *   <li><b>It shuts</b> from its foot up, the last of it closing overhead, and draws aside the same way back.</li>
 *   <li><b>What comes up against it</b> sets rings going out from there.</li>
 *   <li><b>True Blue burns a hole in it</b>, one skin at a time; each that goes tears away from there all over, and the last one
 *   takes the wall with it.</li>
 * </ul>
 * Worked out pixel by pixel ({@link Radiance#skin}); under a shader pack its mesh wears a baked tile ({@link FieldTiles}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FieldArt {
    /** Ticks a skin takes to tear away once it is burnt through. */
    private static final int SKIN_TEARS = 18;
    /** What this player has seen of each: how much was burnt, and when each skin went. */
    private static final class Seen { float burnt; final long[] went = {-1000, -1000, -1000, -1000}; }
    private static final Map<Integer, Seen> SEEN = new HashMap<>();
    private static ClientLevel world;

    private FieldArt() {}

    static boolean live() { return !ClientFields.all().isEmpty(); }

    static void drawLive(Canvas c) {
        if (!c.soft()) return;
        if (world != c.level) { world = c.level; SEEN.clear(); }
        long tick = c.level.getGameTime();
        float far = Minecraft.getInstance().gameRenderer.getRenderDistance();
        var frustum = Minecraft.getInstance().levelRenderer.getFrustum();
        for (Field f : ClientFields.all()) {
            Shape shape = f.shape();
            float age = tick - f.since() + c.partial();
            if (shape.off(c.camera()) > far || !frustum.isVisible(shape.box())) continue;
            Vec3 gapAt = shape.crown();
            float across = (float) shape.across(), gap = -1;
            if (f.standing()) { if (age < FieldGeometry.SHUTS) gap = across * (1 - smooth(0, FieldGeometry.SHUTS, age)); }
            else if (f.torn()) { gapAt = f.hit(); float k = age / FieldGeometry.TEARS; gap = across * k * k * (1.6F - .6F * k); if (k >= 1) continue; }
            else { gap = across * smooth(0, FieldGeometry.OPENS, age); if (age >= FieldGeometry.OPENS) continue; }

            Seen seen = SEEN.computeIfAbsent(f.id(), id -> new Seen());
            if (!f.standing() && f.torn()) seen.burnt = f.skins();
            int had = Mth.floor(seen.burnt + 1e-3F), gone = f.standing() ? Mth.floor(f.burnt() + 1e-3F) : had;
            for (int i = 0; i < 4; i++) {
                if (i < gone && i >= had) seen.went[i] = tick;
                // (Grown back.)
                if (i >= gone && f.standing()) seen.went[i] = -1000;
            }
            if (f.standing()) seen.burnt = f.burnt();
            float[] torn = new float[4];
            for (int i = 0; i < 4; i++) {
                float k = i >= gone ? -1 : Math.min(1, (tick - seen.went[i] + c.partial()) / SKIN_TEARS);
                torn[i] = k < 0 ? -1 : k >= 1 ? 1e4F : across * k * k;
            }
            boolean burning = f.standing() && f.burnt() > 0;
            float hole = burning ? (float) FieldGeometry.HOLE * Mth.sqrt(Math.max(.02F, f.burnt() - gone)) : 0;

            Vec3[] rings = new Vec3[4];
            float[] ages = new float[4], rung = new float[4];
            int n = 0;
            var touches = ClientFields.touches();
            for (int i = touches.size() - 1; i >= 0 && n < 4; i--) if (touches.get(i).id() == f.id()) { rings[n] = touches.get(i).at(); ages[n] = tick - touches.get(i).start() + c.partial(); rung[n++] = touches.get(i).strength(); }

            boolean within = shape.holds(c.camera());
            float[] tint = Canvas.rgb(f.colour());
            // It flares a moment as it shuts.
            float power = 1 + .9F * smooth(FieldGeometry.SHUTS - 6, FieldGeometry.SHUTS, age) * (1 - smooth(FieldGeometry.SHUTS, FieldGeometry.SHUTS + 16, age)) * (f.standing() ? 1 : 0);
            Radiance.skin(c, new Radiance.Skin(shape, f.skins(), tint, power, far, within, f.hit(), hole, torn, gapAt, gap, rings, ages, rung, AuroraShapes.clock(c)));
            if (burning && tick - f.since() > 0) Radiance.lamp(c, shape.surface(f.hit(), within ? -.8 : .8), 11, TrueBlueArt.BLUE_LIGHT, .8F, true, 0, f.id() % 7 / 7F);
        }
        if (SEEN.size() > 32) SEEN.keySet().removeIf(id -> ClientFields.all().stream().noneMatch(f -> f.id() == id));
    }

    // ------------------------------------------------------------------ its mesh

    interface Corner { void at(float x, float y, float z, float nx, float ny, float nz); }
    /** Steps round a quarter of it, and from its foot or its top to its middle. */
    private static final int ROUND = 14, UP = 13;
    private static final float[][] TURN = quarter(ROUND), RISE = quarter(UP);
    private static float[][] quarter(int n) {
        float[][] out = new float[n + 1][];
        for (int i = 0; i <= n; i++) out[i] = new float[] {Mth.cos(i * Mth.HALF_PI / n), Mth.sin(i * Mth.HALF_PI / n)};
        out[0] = new float[] {1, 0}; out[n] = new float[] {0, 1};
        return out;
    }
    /** Every quad of {@code shape}, wound to be seen from outside, its middle at {@code core} from the eye. */
    static void shell(Shape shape, Vec3 core, Corner to) {
        int turns = 4 * (ROUND + 1), rises = 2 * (UP + 1);
        float r = (float) shape.r(), hx = (float) shape.half().x, hy = (float) shape.half().y, hz = (float) shape.half().z, cx = (float) core.x, cy = (float) core.y, cz = (float) core.z;
        for (int j = 0; j + 1 < rises; j++) {
            float[] low = rise(j), high = rise(j + 1);
            if (low[1] == high[1] && hy == 0) continue;
            for (int i = 0; i < turns; i++) {
                float[] a = turn(i), b = turn((i + 1) % turns);
                if (a[0] == b[0] && a[1] == b[1] && hx == 0 && hz == 0) continue;
                for (int k = 0; k < 4; k++) {
                    float[] h = k == 0 || k == 3 ? b : a, v = k < 2 ? low : high;
                    float nx = h[0] * v[0], ny = v[1], nz = h[1] * v[0];
                    to.at(cx + h[2] * hx + nx * r, cy + v[2] * hy + ny * r, cz + h[3] * hz + nz * r, nx, ny, nz);
                }
            }
        }
    }
    /** The same with no quad longer than about {@code cell} blocks, for light worked out at its corners. */
    static void fine(Shape shape, Vec3 core, float cell, Corner to) {
        float[] v = new float[24];
        int[] n = {0};
        shell(shape, core, (x, y, z, nx, ny, nz) -> {
            int o = n[0] * 6;
            v[o] = x; v[o + 1] = y; v[o + 2] = z; v[o + 3] = nx; v[o + 4] = ny; v[o + 5] = nz;
            if (++n[0] < 4) return;
            n[0] = 0;
            int wide = Math.clamp(Mth.ceil(Math.max(apart(v, 0, 1), apart(v, 3, 2)) / cell), 1, 60), tall = Math.clamp(Mth.ceil(Math.max(apart(v, 0, 3), apart(v, 1, 2)) / cell), 1, 60);
            for (int j = 0; j < tall; j++) for (int i = 0; i < wide; i++) for (int k = 0; k < 4; k++)
                between(v, (i + (k == 1 || k == 2 ? 1 : 0)) / (float) wide, (j + (k > 1 ? 1 : 0)) / (float) tall, to);
        });
    }
    private static float apart(float[] v, int a, int b) { a *= 6; b *= 6; return Mth.sqrt((v[a] - v[b]) * (v[a] - v[b]) + (v[a + 1] - v[b + 1]) * (v[a + 1] - v[b + 1]) + (v[a + 2] - v[b + 2]) * (v[a + 2] - v[b + 2])); }
    private static void between(float[] v, float x, float y, Corner to) {
        float[] at = new float[6];
        for (int i = 0; i < 6; i++) at[i] = Mth.lerp(y, Mth.lerp(x, v[i], v[6 + i]), Mth.lerp(x, v[18 + i], v[12 + i]));
        to.at(at[0], at[1], at[2], at[3], at[4], at[5]);
    }
    /** Step {@code i} round: which way (x, z), and which corner of the core it goes round (x, z). Each quarter ends where the next begins. */
    private static float[] turn(int i) {
        int q = i / (ROUND + 1);
        float[] t = TURN[i % (ROUND + 1)];
        return switch (q) {
            case 0 -> new float[] {t[0], t[1], 1, 1};
            case 1 -> new float[] {-t[1], t[0], -1, 1};
            case 2 -> new float[] {-t[0], -t[1], -1, -1};
            default -> new float[] {t[1], -t[0], 1, -1};
        };
    }
    /** Step {@code j} up from its lowest point: how far out, how high, and which half of the core. */
    private static float[] rise(int j) {
        if (j <= UP) { float[] t = RISE[UP - j]; return new float[] {t[0], -t[1], -1}; }
        float[] t = RISE[j - UP - 1];
        return new float[] {t[0], t[1], 1};
    }

    // ------------------------------------------------------------------ its hum

    /** Near enough, it can be heard: one low held note. */
    @SubscribeEvent
    public static void hums(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused() || mc.level.getGameTime() % 70 != 0) return;
        for (Field f : ClientFields.all()) {
            if (!f.standing() || Math.abs(f.shape().off(mc.player.position())) > 14) continue;
            Vec3 at = f.shape().surface(mc.player.getEyePosition(), 0);
            mc.level.playLocalSound(at.x, at.y, at.z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, .8F, .5F, false);
        }
    }
}
