package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.hole.PlungeFilm;
import com.jayptucker.heroesevolved.endportal.PlungeGeometry;
import com.jayptucker.heroesevolved.endportal.PortalGeometry;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.PlungePayload;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.endportal.PlungeGeometry.*;
import static net.minecraft.util.Mth.PI;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.clamp;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * What drags them into the End (docs/end-portal.md, "What takes you through"; endportal/Plunge, client/hole/PlungeFilm), in
 * one palette: night with a cold light on its edges. Out of the portal come ropes of it, one for each of them, that find
 * them, wind round them and pull; the floor's dust goes in ahead. Then space, on a {@link SpaceStage}: the portal's own
 * frame dwindling behind, the ropes still on them and running on ahead into the dark, pieces of the End streaming by,
 * their friends tumbling beside them in their own skins, and the night torn open on the island. Last, the same tear seen
 * from the island, with the night inside it, and each of them thrown out.
 *
 * <p>Nobody is told what it is. (It is the Dragon's own pull: nothing in it may look like one of Sylar's powers.)</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PlungeArt {
    private static final float[] NIGHT = rgb(0x070814), DEEP = rgb(0x161433), BLACK = rgb(0x020208), TEAL = rgb(0x5FD8CE), PALE = rgb(0xD9FFF7), WHITE = rgb(0xFFFFFF),
            LAMP = rgb(0xFFC98A), STONE = rgb(0x8B8B84), DUST = rgb(0xDDDFA5),
            // The island through the tear: its sky, its haze, its ground, its towers and their crystals.
            VOID = rgb(0x120D22), HAZE = rgb(0x4A3A66), GROUND = rgb(0xD8DAA0), SHADE = rgb(0x9A9C6C), TOWER = rgb(0x17131F), CRYSTAL = rgb(0xF2B6FF);
    private static final int CURVE = 34, COIL = 20, ROWS = 26, COLS = 12;

    private PlungeArt() {}

    static boolean live() {
        PlungePayload p = PlungeFilm.now();
        return p != null && (p.part() == PlungePayload.PULL || p.part() == PlungePayload.ARRIVE || p.part() == PlungePayload.GREET);
    }

    static void drawLive(Canvas c) {
        PlungePayload p = PlungeFilm.now();
        if (p == null) return;
        float t = PlungeFilm.t(c.partial);
        if (p.part() == PlungePayload.PULL) pull(c, p, t);
        else if (p.part() == PlungePayload.ARRIVE) arrive(c, p, t);
    }

    // ------------------------------------------------------------------ the pull

    private static void pull(Canvas c, PlungePayload p, float t) {
        if (t < 0) return;
        Vec3 heart = p.at();
        int count = p.people().size(), end = PlungeGeometry.pull(count);
        float up = smooth(0, HELD - 4, t), gone = 1 - smooth(end - 8, end + 14, t), comfort = VisualComfort.reduceFlashing() ? .6F : 1, on = up * gone;
        if (on <= 0) return;
        // What fell to the floor of the room goes in ahead of them.
        if (c.solid()) for (int i = 0; i < 90; i++) {
            float cycle = 16 + 14 * hash(3301, i), life = (t + cycle * hash(3303, i)) / cycle, k = life - (float) Math.floor(life), a = hash(3305, i + 97 * (int) life) * TWO_PI, r = (3 + 9 * hash(3307, i)) * (1 - k * k) + .7F;
            if (t < 6 + 10 * hash(3309, i)) continue;
            float s = (.02F + .05F * hash(3311, i)) * on;
            Vec3 at = heart.add(cos(a + k * .7F) * r, -.75 + .12 + 1.7 * k * k * (1 - .5 * k) * (r > 1.6 ? 1 : .4), sin(a + k * .7F) * r);
            c.box(at, s, s * .7F, s, k * 9 + i, k * 7, i, mix(STONE, DUST, hash(3313, i) * .5F), 1);
        }
        // From under the dark, so that it lights the room and not itself.
        Radiance.lamp(c, heart.add(0, -.12, 0), 15, TEAL, .7F * on * comfort * (.85F + .15F * sin(t * .9F)), true, 0, .3F);
        mouth(c, heart, t, on);
        // Loose arms of it, feeling about over the frame until there is nobody left to find.
        for (int i = 0; i < LOOSE; i++) {
            float a = i * TWO_PI / LOOSE + .5F * sin(t * .05F + i) + t * .02F, high = (2.1F + 1.4F * hash(3321, i)) * up * (.8F + .2F * sin(t * .11F + i * 2)) * gone;
            Vec3 out = new Vec3(cos(a), 0, sin(a)), tip = heart.add(out.scale(1.5 + .9 * sin(t * .07F + i))).add(0, high, 0);
            Vec3[] line = new Vec3[CURVE];
            for (int j = 0; j < CURVE; j++) {
                float u = j / (CURVE - 1F);
                Vec3 across = new Vec3(-out.z, 0, out.x);
                line[j] = heart.add(out.scale(.5 + .2 * i / LOOSE)).add(0, -.35, 0).lerp(tip, u).add(across.scale(.55 * u * sin(u * 5 - t * .24F + i * 1.7F))).add(0, .5 * sin(u * PI) * high * .5, 0);
            }
            rope(c, line, .17F * on, .25F, i, t, on);
        }
        for (int i = 0; i < count; i++) {
            Player who = PlungeFilm.rider(i);
            if (who == null || t > taken(i, count) + 1) continue;
            hold(c, heart, who, i, count, t, comfort);
        }
    }

    /** The portal's own dark, swollen up out of the frame, light creeping over it. */
    private static void mouth(Canvas c, Vec3 heart, float t, float on) {
        int rings = 7, sides = 28;
        if (!c.solid() && !c.glow()) return;
        for (int i = 0; i < rings; i++) for (int j = 0; j < sides; j++) {
            Vec3 a = swell(heart, i / (float) rings, j, sides, t, on), b = swell(heart, (i + 1F) / rings, j, sides, t, on), d = swell(heart, i / (float) rings, j + 1, sides, t, on), e = swell(heart, (i + 1F) / rings, j + 1, sides, t, on);
            if (c.solid()) {
                float[] tint = mix(BLACK, NIGHT, clamp((i + .5F) / rings, 0, 1));
                c.tri(a, b, e, tint, 1, 1, 1);
                c.tri(a, e, d, tint, 1, 1, 1);
            } else if (hash(3331, i * sides + j) < .22F) {
                // Stars in it.
                float wink = .5F + .5F * sin(t * .2F + i * 3 + j);
                c.glow(a.lerp(e, .5).add(0, .03, 0), .025F + .035F * hash(3333, i * sides + j), PALE, .9F * wink * on);
            }
        }
    }
    private static Vec3 swell(Vec3 heart, float r, int j, int sides, float t, float on) {
        float a = (j % sides) * TWO_PI / sides + r * .8F - t * .03F, out = 1.47F * r;
        double high = (.62 * (1 - r * r) + .1 * sin(a * 3 + t * .21F) * r * (1 - r) * 3 + .07 * sin(r * 9 - t * .3F) * (1 - r)) * on;
        // Square to the frame at its edge, round in the middle.
        double square = 1 / Math.max(Math.abs(cos(a)), Math.abs(sin(a))), wide = out * (1 + (Math.min(square, 1.38) - 1) * r * r);
        return heart.add(cos(a) * wide, -.02 + high, sin(a) * wide);
    }

    /** The one that has {@code who}: up over the frame, along the air to them, and round and round them. */
    private static void hold(Canvas c, Vec3 heart, Player who, int slot, int count, float t, float comfort) {
        float grown = smooth(1 + slot % 4, HELD - 5, t), wound = smooth(HELD - 8, HELD + 3, t), sweep = swept(slot, count);
        if (grown <= 0) return;
        Vec3 feet = who.getPosition(c.partial), chest = feet.add(0, .95, 0), flat = chest.subtract(heart).multiply(1, 0, 1), dir = flat.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : flat.normalize(), across = new Vec3(-dir.z, 0, dir.x);
        // Every tug runs taut from end to end, then slack again.
        float taut = t < HELD ? 0 : Math.max((float) Math.exp(-((t - HELD) % JOLT_EVERY) / 3), smooth(sweep - 2, sweep + 3, t));
        double far = flat.length(), arch = Math.min(1.9, .5 + far * .16) * (1 - .75 * taut);
        Vec3 from = heart.add(dir.scale(.45)).add(0, -.3, 0), rise = heart.add(dir.scale(Math.min(1.8, far * .35))).add(0, 1 + arch, 0), near = chest.subtract(dir.scale(Math.min(2, far * .4))).add(0, .35 + .5 * arch, 0);
        Vec3[] line = new Vec3[CURVE];
        for (int j = 0; j < CURVE; j++) {
            float u = j / (CURVE - 1F) * grown, v = 1 - u, sway = sin(u * PI) * (.34F * (1 - taut) + .05F);
            line[j] = from.scale(v * v * v).add(rise.scale(3 * v * v * u)).add(near.scale(3 * v * u * u)).add(chest.scale(u * u * u))
                    .add(across.scale(sway * sin(u * 8 - t * .42F + slot))).add(0, sway * .6 * cos(u * 7 - t * .37F), 0);
        }
        rope(c, line, .2F - .04F * taut, .45F + .55F * taut, slot, t, 1);
        if (wound <= 0) return;
        Vec3[] coil = new Vec3[COIL];
        float start = (float) Math.atan2(-dir.z, -dir.x);
        for (int j = 0; j < COIL; j++) {
            float u = j / (COIL - 1F) * wound, a = start + u * TWO_PI * 1.7F, r = .43F + .03F * sin(t * .6F + u * 6);
            coil[j] = feet.add(cos(a) * r, .95 + .42 * sin(u * PI * 1.6F - .4F) + .17, sin(a) * r);
        }
        rope(c, coil, .1F, .45F + .55F * taut, slot + 7, t, 1);
    }

    /**
     * One arm of it: a rope of night, its two edges catching a cold light, and light running down it to the portal as it
     * hauls ({@code lit}, 0 to 1). It thins out before whoever looks along it, so that nobody has it across their eyes.
     */
    private static void rope(Canvas c, Vec3[] line, float w, float lit, int seed, float t, float a) {
        if (a <= .01F || w <= .004F || !c.soft() && !c.glow()) return;
        int n = line.length;
        Vec3 eye = c.camera();
        float[] wide = new float[n], full = new float[n];
        Vec3[] left = new Vec3[n], right = new Vec3[n];
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F), ends = Math.min(1, (1 - u) * 6 + .2F);
            // Knotted, like a root: swellings creep along it.
            wide[i] = w * (1.25F - .5F * u) * ends * (1 + .2F * sin(u * 26 - t * .35F + seed * 1.9F));
            full[i] = a * Math.min(1, u * 8 + .3F) * smooth(.55F, 1.9F, (float) line[i].distanceTo(eye));
            Vec3 along = line[Math.min(n - 1, i + 1)].subtract(line[Math.max(0, i - 1)]), side = along.cross(eye.subtract(line[i]));
            side = side.lengthSqr() < 1e-8 ? Vec3.ZERO : side.normalize().scale(wide[i] * .82F);
            left[i] = line[i].add(side);
            right[i] = line[i].subtract(side);
        }
        if (c.soft()) {
            float[] haze = new float[n], thin = new float[n];
            for (int i = 0; i < n; i++) { haze[i] = wide[i] * 1.9F; thin[i] = full[i] * .4F; }
            c.ribbon(line, haze, NIGHT, thin);
            c.ribbon(line, wide, BLACK, full);
            return;
        }
        float[] thin = new float[n], cold = new float[n], run = new float[n], core = new float[n], halo = new float[n], faint = new float[n];
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F), pulse = (float) Math.pow(.5F + .5F * sin(u * 11 + t * .55F + seed * 2.3F), 6);
            thin[i] = Math.max(.008F, wide[i] * .16F);
            cold[i] = full[i] * (.38F + .5F * pulse * lit);
            run[i] = full[i] * lit * pulse * .75F;
            core[i] = wide[i] * .45F;
            halo[i] = wide[i] * .7F;
            faint[i] = full[i] * (.07F + .16F * lit * pulse);
        }
        c.ribbon(left, thin, PALE, cold);
        c.ribbon(right, thin, TEAL, cold);
        c.ribbon(left, halo, TEAL, faint);
        c.ribbon(right, halo, TEAL, faint);
        c.ribbon(line, core, TEAL, run);
    }

    // ------------------------------------------------------------------ the tear

    /** What is seen through a tear at a place on it: across and up, each -1 to 1. */
    private interface Through { void at(double x, double y, float[] into); }

    private static float[] rim(int side) {
        float[] out = new float[ROWS + 1];
        // A few long splinters, and the small breaks along them.
        for (int i = 0; i <= ROWS; i++) {
            float at = i * .3F + side * 5, f = at - (int) at;
            out[i] = .62F + .62F * net.minecraft.util.Mth.lerp(f, hash(3401, (int) at), hash(3401, (int) at + 1)) + .17F * hash(3403 + side, i);
        }
        return out;
    }
    private static final float[] LEFT = rim(0), RIGHT_RIM = rim(1);

    /** The points of one row across it. */
    private static Vec3 across(Vec3 at, Vec3 right, Vec3 up, double wide, double tall, float open, float cracked, float row, float col) {
        int i = Math.min(ROWS - 1, (int) row);
        float f = row - i, y = row * 2F / ROWS - 1, w = open * (1 - (float) Math.pow(Math.abs(y), 1.8));
        float left = -w * net.minecraft.util.Mth.lerp(f, LEFT[i], LEFT[i + 1]), rightward = w * net.minecraft.util.Mth.lerp(f, RIGHT_RIM[i], RIGHT_RIM[i + 1]);
        double mid = .13 * (sin(row * 1.1F) + .6 * sin(row * 2.7F + 1)) * (1 - y * y);
        return at.add(right.scale(wide * (mid + net.minecraft.util.Mth.lerp(col, left, rightward)))).add(up.scale(y * tall * Math.max(cracked, open)));
    }

    /** The hole itself, filled with what is through it. */
    private static void hole(Canvas c, Vec3 at, Vec3 right, Vec3 up, double wide, double tall, float open, int fine, Through through) {
        if (open <= .01F) return;
        int rows = ROWS * fine, cols = COLS * fine;
        float[][] tint = new float[cols + 1][3], next = new float[cols + 1][3];
        Vec3[] line = new Vec3[cols + 1], above = new Vec3[cols + 1];
        for (int i = 0; i <= rows; i++) {
            for (int j = 0; j <= cols; j++) {
                above[j] = across(at, right, up, wide, tall, open, 1, i / (float) fine, j / (float) cols);
                Vec3 off = above[j].subtract(at);
                through.at(off.dot(right) / wide, off.dot(up) / tall, next[j]);
            }
            if (i > 0) for (int j = 0; j < cols; j++) {
                shaded(c, line[j], tint[j], line[j + 1], tint[j + 1], above[j + 1], next[j + 1]);
                shaded(c, line[j], tint[j], above[j + 1], next[j + 1], above[j], next[j]);
            }
            Vec3[] l = line; line = above; above = l;
            float[][] q = tint; tint = next; next = q;
        }
    }
    private static void shaded(Canvas c, Vec3 p0, float[] c0, Vec3 p1, float[] c1, Vec3 p2, float[] c2) {
        c.v(p0.x, p0.y, p0.z, c0, 1); c.v(p1.x, p1.y, p1.z, c1, 1); c.v(p2.x, p2.y, p2.z, c2, 1);
    }
    private static Vec3[] edge(Vec3 at, Vec3 right, Vec3 up, double wide, double tall, float open, float cracked, float col) {
        Vec3[] out = new Vec3[ROWS + 1];
        for (int i = 0; i <= ROWS; i++) out[i] = across(at, right, up, wide, tall, open, cracked, i, col);
        return out;
    }

    /** Cracks run out from it over the night (or the sky), forking. {@code to} is the way to whoever looks. */
    private static void cracks(Canvas c, Vec3 at, Vec3 right, Vec3 up, Vec3 to, double wide, double tall, float open, float cracked, float a) {
        if (!c.glow()) return;
        for (int i = 0; i < 18; i++) {
            int row = 2 + (int) (hash(3421, i) * (ROWS - 3)), side = i % 2 == 0 ? 1 : -1;
            double length = (.35 + .8 * hash(3423, i)) * wide * cracked, rise = (hash(3425, i) - .5) * 1.6;
            Vec3 from = across(at, right, up, wide, tall, open, cracked, row, side > 0 ? 1 : 0).add(to.scale(.02 * wide));
            Vec3[] run = new Vec3[6];
            for (int j = 0; j < 6; j++) {
                double q = j / 5.0;
                run[j] = from.add(right.scale(side * length * q)).add(up.scale(length * (rise * q + (j == 0 ? 0 : .24 * (hash(3427, i * 9 + j) - .5)))));
            }
            float w = (float) (.016 * wide);
            c.ribbon(run, w * 1.9F, TEAL, .4F * a, 0);
            c.ribbon(run, w * .6F, PALE, .95F * a, .1F * a);
            for (int fork = 2; fork <= 4; fork += 2) {
                double lift = hash(3429, i * 5 + fork) < .5F ? -1 : 1, far = length * (.2 + .25 * hash(3431, i * 5 + fork));
                Vec3 bent = run[fork].add(right.scale(side * far * .4)).add(up.scale(lift * far * .5));
                c.ribbon(new Vec3[]{run[fork], bent, bent.add(right.scale(side * far * .6)).add(up.scale(lift * far * .25))}, w * .45F, PALE, .8F * a, 0);
            }
        }
    }

    /** The pieces it broke into, flung toward whoever looks, turning, their edges alight. */
    private static void pieces(Canvas c, Vec3 at, Vec3 right, Vec3 up, Vec3 to, double wide, double tall, float since, float[] face, float size) {
        if (since < 0) return;
        for (int i = 0; i < 34; i++) {
            float a = hash(3441, i) * TWO_PI, r = .15F + .75F * hash(3443, i), life = since / (22 + 18 * hash(3445, i));
            if (life >= 1) continue;
            double out = (1 - Math.exp(-since / 7)) * (.35 + .9 * hash(3447, i)) * wide, s = size * wide * (.03 + .07 * hash(3449, i)) * (1 - life * life);
            Vec3 p = at.add(right.scale(cos(a) * (wide * .6 * r + out * .5))).add(up.scale(sin(a) * (tall * r + out * .3))).add(to.scale(out * (.4 + 1.1 * hash(3451, i))));
            if (p.distanceToSqr(c.camera()) < 4) continue;
            float spin = since * (.09F + .16F * hash(3453, i)) + i, tip = since * (.07F + .1F * hash(3455, i)) + i * 2;
            Vec3 u = right.scale(cos(spin)).add(up.scale(sin(spin) * cos(tip))).add(to.scale(sin(spin) * sin(tip))), v = right.scale(-sin(spin) * cos(tip)).add(up.scale(cos(spin))).add(to.scale(.4 * sin(tip))).normalize();
            Vec3 p0 = p.add(u.scale(s)), p1 = p.add(v.scale(s * (.5 + .5 * hash(3457, i)))), p2 = p.subtract(u.scale(s * (.4 + .5 * hash(3459, i)))), p3 = p.subtract(v.scale(s * .7));
            if (c.solid()) { c.tri(p0, p1, p2, face, 1, 1, 1); c.tri(p0, p2, p3, mix(face, DEEP, .5F), 1, 1, 1); }
            else if (c.glow()) c.ribbon(new Vec3[]{p0, p1, p2, p3, p0}, (float) (s * .07), PALE, .9F * (1 - life), .9F * (1 - life));
        }
    }

    // ------------------------------------------------------------------ over the island

    private static void arrive(Canvas c, PlungePayload p, float t) {
        int count = p.people().size(), shut = shuts(count);
        float open = smooth(4, BREACH_OPEN + 2, t) * (1 - smooth(shut, shut + 12, t)), cracked = smooth(0, 6, t) * (1 - smooth(shut + 5, shut + 15, t)), comfort = VisualComfort.reduceFlashing() ? .6F : 1;
        Vec3 at = breachAt(p.at(), p.in()), to = breachFaces(p.in()), right = to.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(to).normalize();
        if (cracked > 0) {
            // The night they fell through, stars and all. (With the soft shapes: laid down as solid ground, its own light would wash it out.)
            if (c.soft()) hole(c, at, right, up, BREACH_WIDE, BREACH_TALL, open, 1, (x, y, into) -> {
                float q = (float) Math.min(1, Math.sqrt(x * x + y * y));
                for (int i = 0; i < 3; i++) into[i] = net.minecraft.util.Mth.lerp(q * q * q, BLACK[i], .75F * DEEP[i] + .1F * TEAL[i]);
            });
            if (c.glow() && open > .1F) for (int i = 0; i < 46; i++) {
                float row = 2 + (ROWS - 4) * hash(3501, i), col = .1F + .8F * hash(3503, i);
                c.glow(across(at, right, up, BREACH_WIDE, BREACH_TALL, open, 1, row, col).add(to.scale(.04)), .035F + .05F * hash(3505, i) * hash(3507, i), PALE, (.5F + .5F * sin(t * .3F + i)) * open);
            }
            for (int side = 0; side < 2; side++) {
                Vec3[] rim = edge(at, right, up, BREACH_WIDE, BREACH_TALL, open, cracked, side);
                float[] w = new float[ROWS + 1], a = new float[ROWS + 1];
                for (int i = 0; i <= ROWS; i++) { float y = Math.abs(i * 2F / ROWS - 1); w[i] = .3F - .2F * y; a[i] = cracked * comfort; }
                Radiance.plasma(c, rim, w, a, TEAL, .25F, .85F, .2F + side * .4F);
                if (c.glow()) c.ribbon(rim, .06F, WHITE, .95F * cracked, .95F * cracked);
            }
            cracks(c, at, right, up, to, BREACH_WIDE, BREACH_TALL, open, cracked, (1 - .7F * smooth(BREACH_OPEN, BREACH_OPEN + 20, t)) * cracked * comfort);
            Radiance.lamp(c, at.add(to.scale(1.6)), 24, PALE, 1.15F * Math.max(open, cracked * .4F) * comfort, true, 0, .1F);
        }
        pieces(c, at, right, up, to, BREACH_WIDE, BREACH_TALL, t - 5, NIGHT, 1.5F);
        for (int i = 0; i < count; i++) {
            float into = t - out(i, count);
            Player who = PlungeFilm.rider(i);
            if (who == null || into < 0 || into > FLIGHT + 26) continue;
            Vec3 land = new Vec3(lands(p.at(), p.in(), i, count).x, p.ground(i), lands(p.at(), p.in(), i, count).z);
            if (into < FLIGHT + 5) {
                // What had them lets go: its last light, drawn out behind them.
                Vec3 mouth = waits(p.at(), p.in(), i, count);
                int n = 12;
                Vec3[] line = new Vec3[n];
                float[] w = new float[n], a = new float[n];
                float head = clamp(into / FLIGHT, 0, 1), tail = clamp((into - 7) / FLIGHT, 0, 1);
                for (int j = 0; j < n; j++) {
                    float u = j / (n - 1F);
                    line[j] = flies(mouth, land, net.minecraft.util.Mth.lerp(u, tail, head)).add(0, .95, 0).add(right.scale(.16 * sin(u * 7 - t * .8F + i)));
                    w[j] = .26F * u + .03F;
                    a[j] = .75F * u * comfort * (1 - smooth(FLIGHT - 2, FLIGHT + 5, into));
                }
                Radiance.plasma(c, line, w, a, TEAL, .4F, .6F, i * .19F);
            }
            float hit = into - FLIGHT;
            if (hit < 0 || !c.solid()) continue;
            // The ground they strike.
            for (int j = 0; j < 16; j++) {
                float a = hash(3521, i * 31 + j) * TWO_PI, v = .1F + .16F * hash(3523, i * 31 + j), high = .16F + .2F * hash(3525, i * 31 + j), s = (.04F + .07F * hash(3527, i * 31 + j)) * (1 - smooth(16, 25, hit));
                double y = Math.max(.03, high * hit - .021 * hit * hit), far = v * Math.min(hit, high / .021);
                c.block(Blocks.END_STONE.defaultBlockState(), land.add(cos(a) * (.35 + far), y, sin(a) * (.35 + far)), s, s, s, hit * .3F + j, hit * .25F, j);
            }
        }
    }

    // ------------------------------------------------------------------ the fall through space

    /** Turned as the portal's floor lies, seen from under it: its own up is back the way they came. */
    private static final float BACK_YAW = (float) Math.toRadians(FALL_YAW) - PI, BACK_TILT = (float) Math.toRadians(90 - FALL_PITCH);
    private static final Quaternionf BACK = new Quaternionf().rotationY(-BACK_YAW).rotateX(BACK_TILT);
    private static Vec3 turned(double x, double y, double z) {
        Vector3f v = BACK.transform(new Vector3f((float) x, (float) y, (float) z));
        return new Vec3(v.x, v.y, v.z);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), t = PlungeFilm.space(partial);
        if (t < 0) return;
        SpaceStage.stage(event, Vec3.ZERO, lens(t), t, LightTexture.pack(Math.round(clamp(11 + 5 * torn(t), 0, 15)), 0), c -> draw(c, t), light -> friends(partial, t));
    }

    private static void draw(Canvas c, float t) {
        float pull = smooth(PULL, PlungeGeometry.LIGHT, t);
        DriftArt.sky(c, t, .22F * smooth(6, 60, t) + .78F * pull, WAY);
        behind(c, t);
        stream(c, t, pull);
        reins(c, t, pull);
        ahead(c, t, pull);
    }

    /** The portal they fell through, its frame and its eyes, and the light of the room over it: smaller, and smaller. */
    private static void behind(Canvas c, float t) {
        double far = PlungeGeometry.mouth(t);
        if (far > 900) return;
        Vec3 at = WAY.scale(-far).add(UP.scale(.4)).add(RIGHT.scale(-.3));
        if (c.solid()) {
            float[] room = mix(LAMP, NIGHT, .25F), dim = mix(LAMP, NIGHT, .72F);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                Vec3[] q = {at.add(turned(x - .5, 0, z - .5)), at.add(turned(x + .5, 0, z - .5)), at.add(turned(x + .5, 0, z + .5)), at.add(turned(x - .5, 0, z + .5))};
                float[] tint = x == 0 && z == 0 ? room : mix(room, dim, .55F + .3F * hash(3601, x * 3 + z + 5));
                c.tri(q[0], q[1], q[2], tint, 1, 1, 1);
                c.tri(q[0], q[2], q[3], tint, 1, 1, 1);
            }
            for (BlockPos f : PortalGeometry.frames(BlockPos.ZERO)) {
                BlockState state = Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(EndPortalFrameBlock.HAS_EYE, true).setValue(EndPortalFrameBlock.FACING, PortalGeometry.facing(f));
                c.block(state, at.add(turned(f.getX(), 0, f.getZ())), .5F, .5F, .5F, BACK_YAW, BACK_TILT, 0);
            }
            // The floor round it, broken off as it went.
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
                int out = Math.max(Math.abs(x), Math.abs(z)), n = (x + 5) * 11 + z + 5;
                if (out < 2 || out == 2 && Math.abs(x) != Math.abs(z) || hash(3603, n) > 1.35F - out * .26F) continue;
                float loose = Math.max(0, out - 3) * .012F * t;
                BlockState stone = (hash(3605, n) < .3F ? Blocks.CRACKED_STONE_BRICKS : hash(3605, n) < .5F ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
                c.block(stone, at.add(turned(x * (1 + loose * .4), -loose * 2 * hash(3607, n), z * (1 + loose * .4))), .5F, .5F, .5F, BACK_YAW + loose * hash(3609, n), BACK_TILT + loose * (hash(3611, n) - .5F) * 2, loose * hash(3613, n));
            }
        }
        if (!c.glow()) return;
        float near = 1 - smooth(20, 220, (float) far);
        c.glow(at.add(WAY.scale(.3)), 3.4F, LAMP, .4F * near + .1F);
        c.glow(at.add(WAY.scale(.3)), (float) (2 + far * .035), LAMP, .5F);
        // Its light, coming down after them.
        for (int i = 0; i < 9; i++) {
            float a = hash(3621, i) * TWO_PI, r = 1.1F * hash(3623, i);
            Vec3 from = at.add(turned(cos(a) * r, 0, sin(a) * r));
            c.line(from, from.add(WAY.scale(7 + 8 * hash(3625, i))).add(turned(cos(a) * 1.6, 0, sin(a) * 1.6)), .25F + .4F * hash(3627, i), LAMP, .16F * near, 0);
        }
    }

    /** What else is falling: pieces of the End's islands, whole blocks holding together, and lines of dust, all of it going by. */
    private static void stream(Canvas c, float t, float pull) {
        double gone = fallen(t);
        if (c.solid()) for (int i = 0; i < 46; i++) {
            float lane = hash(3701, i), slow = .35F + .75F * hash(3703, i);
            double span = 190, d = span - 45 - net.minecraft.util.Mth.positiveModulo(gone * slow + span * hash(3705, i), span);
            float a = i * 2.39996F + .4F * sin(i), r = (7.5F + 34 * lane * lane) * (1 - .45F * pull);
            // Never where they are, nor between them and what is behind them as they look back.
            if (d < -4 && r < 11) r = 11 + 4 * lane;
            Vec3 at = RIGHT.scale(cos(a) * r).add(UP.scale(sin(a) * r)).add(WAY.scale(d));
            if (d > breach(t) - 6 && t > TEAR || at.lengthSqr() < 20) continue;
            float size = (.22F + .55F * hash(3707, i) * hash(3709, i)) * smooth((float) span - 45, (float) span - 75, (float) d);
            float yaw = t * (.012F + .03F * hash(3711, i)) + i, tilt = t * (.01F + .024F * hash(3713, i)) + i * 2, roll = i;
            Quaternionf turn = new Quaternionf().rotationY(-yaw).rotateX(tilt).rotateZ(roll);
            boolean pillar = i % 5 == 3;
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                int n = i * 27 + (x + 1) * 9 + (y + 1) * 3 + z + 1, off = Math.abs(x) + Math.abs(y) + Math.abs(z);
                if (off > 0 && hash(3715, n) > (off == 1 ? .66F : off == 2 ? .34F : .1F)) continue;
                float loose = off > 1 ? 1.22F : 1, s = size * (off > 1 ? .8F : 1);
                Vector3f o = turn.transform(new Vector3f(x, y, z).mul(2 * size * loose));
                c.block((pillar ? hash(3717, n) < .25F ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN : Blocks.END_STONE).defaultBlockState(), at.add(o.x, o.y, o.z), s, s, s, yaw, tilt, roll);
            }
        }
        if (!c.glow()) return;
        float fast = speed(t);
        for (int i = 0; i < 260; i++) {
            float slow = .7F + .6F * hash(3721, i);
            double span = 110, d = 75 - net.minecraft.util.Mth.positiveModulo(gone * slow + span * hash(3723, i), span);
            float a = hash(3725, i) * TWO_PI, r = 1.7F + 15 * hash(3727, i), long_ = (.3F + .95F * fast * slow) * (.7F + 1.6F * pull);
            Vec3 at = RIGHT.scale(cos(a) * r).add(UP.scale(sin(a) * r)).add(WAY.scale(d));
            float seen = smooth(75, 50, (float) d) * smooth(-35, -20, (float) d) * smooth(1, 4, (float) at.length());
            if (seen > 0) c.line(at, at.subtract(WAY.scale(long_)), .012F + .02F * hash(3729, i), i % 4 == 0 ? TEAL : i % 7 == 0 ? DUST : PALE, 0, .62F * seen);
        }
    }

    /** What has them still has them: ropes of it run on ahead from each of them, and all to one place. */
    private static void reins(Canvas c, float t, float pull) {
        float on = smooth(0, 14, t) * (1 - smooth(TEAR + 10, PULL + 14, t));
        if (on <= 0) return;
        for (int i = -1; i < PlungeFilm.friends(); i++) {
            Vec3 from = i < 0 ? UP.scale(-1.25).add(WAY.scale(.9)).add(RIGHT.scale(.25)) : PlungeFilm.friend(i) == null ? null : PlungeGeometry.friend(i, t);
            if (from == null) continue;
            for (int strand = 0; strand < (i < 0 ? 3 : 2); strand++) {
                int n = 34;
                Vec3[] line = new Vec3[n];
                float[] wide = new float[n], full = new float[n];
                for (int j = 0; j < n; j++) {
                    float u = j / (n - 1F), sway = sin(u * PI) * (1 - .6F * pull);
                    double d = 130 * u * u;
                    line[j] = from.scale(1 - u).add(WAY.scale(from.dot(WAY) * u + d)).add(RIGHT.scale(sway * (1.6 * sin(u * 9 - t * .16F + strand * 2.1F + i) + .5 * sin(u * 23 - t * .4F + strand))))
                            .add(UP.scale(sway * (1.3 * cos(u * 8 - t * .13F + strand * 1.7F + i * 2))));
                    wide[j] = .035F + .5F * u;
                    full[j] = on * (.75F - .45F * u) * Math.min(1, u * 9 + .1F);
                }
                if (c.soft()) c.ribbon(line, wide, NIGHT, full);
                if (!c.glow()) continue;
                for (int j = 0; j < n; j++) { full[j] *= .8F + .2F * sin(j * .9F - t * .9F); wide[j] *= .42F; }
                c.ribbon(line, wide, strand == 1 ? PALE : TEAL, full);
            }
        }
    }

    /** The night tears, and the island is through it. */
    private static void ahead(Canvas c, float t, float pull) {
        float cracked = smooth(TEAR, TEAR + 6, t), open = smooth(TEAR + 4, OPEN + 8, t);
        if (cracked <= 0) return;
        double far = breach(t);
        Vec3 at = WAY.scale(far), to = WAY.reverse();
        float comfort = VisualComfort.reduceFlashing() ? .55F : 1, near = 1 - (float) (far / 118);
        if (c.solid()) hole(c, at, RIGHT, UP, WIDE, TALL, open, 6, (x, y, into) -> island(x * WIDE / Math.max(4, far), y * TALL / Math.max(4, far), far, t, into));
        pieces(c, at, RIGHT, UP, to, WIDE, TALL, t - TEAR - 4, NIGHT, 1);
        if (!c.glow()) return;
        for (int side = 0; side < 2; side++) {
            Vec3[] rim = edge(at.add(to.scale(.15)), RIGHT, UP, WIDE, TALL, open, cracked, side);
            c.ribbon(rim, 1.5F, TEAL, .38F * comfort, .38F * comfort);
            c.ribbon(rim, .5F, PALE, .75F * comfort, .75F * comfort);
            c.ribbon(rim, .17F, WHITE, 1, 1);
        }
        cracks(c, at, RIGHT, UP, to, WIDE, TALL, open, cracked, comfort * (1 - .5F * open));
        c.glow(at.add(to.scale(1.5)), 30, TEAL, .2F * cracked * comfort);
        c.glow(at.add(to.scale(1.5)), 13 + 20 * pull, PALE, (.16F * open + .5F * pull * pull) * comfort);
        // It comes through the tear to meet them.
        for (int i = 0; i < 26; i++) {
            float a = hash(3801, i) * TWO_PI + t * .004F * (i % 2 == 0 ? 1 : -1), long_ = (14 + 40 * hash(3803, i)) * open;
            Vec3 from = across(at, RIGHT, UP, WIDE, TALL, open, 1, 3 + (ROWS - 6) * hash(3805, i), i % 2), dir = to.add(RIGHT.scale(.55 * cos(a))).add(UP.scale(.55 * sin(a))).normalize();
            c.line(from, from.add(dir.scale(long_)), .25F + .8F * hash(3807, i), i % 3 == 0 ? TEAL : PALE, .2F * comfort * (.7F + .3F * sin(t * .4F + i)) * (.4F + near), 0);
        }
    }

    /** Its towers: where each stands ({@code x}, {@code z}), how thick it is and how high. */
    private static final double[][] TOWERS = new double[10][];
    static {
        for (int i = 0; i < 10; i++) {
            double b = i * Math.PI / 5 + .15;
            TOWERS[i] = new double[] {41 * Math.cos(b), 41 * Math.sin(b), 3.2 + 1.9 * hash(3811, i), 25 + 27 * hash(3813, i)};
        }
    }
    /** From how steeply it is seen (its sine and cosine): not straight down, so that its towers stand up. */
    private static final double STEEP = Math.sin(Math.toRadians(39)), SHALLOW = Math.cos(Math.toRadians(39));

    /**
     * The End's island from high over it, at a place in the tear ({@code x} and {@code y}: how far to the side of straight
     * ahead, over how far on). It comes up at them through the tear, faster than the tear does.
     */
    private static void island(double x, double y, double far, float t, float[] into) {
        // Whoever looks is `away` from the middle of it, over the side it is seen from, and looks a little past the middle.
        double away = 62 + far * 1.15, ex = 0, ey = away * STEEP, ez = -away * SHALLOW, wide = x * 1.9, high = y * 1.9 + .05;
        double dx = wide, dy = -STEEP + high * SHALLOW, dz = SHALLOW + high * STEEP;
        float[] tint = mix(VOID, HAZE, .75F * SpaceStage.fbm((float) (wide * 5 + 9), (float) (high * 7 + 3), 2, 3));
        double hit = dy < -.01 ? -ey / dy : 1e9;
        if (hit < 1e8) {
            double px = ex + dx * hit, pz = ez + dz * hit, r = Math.sqrt(px * px + pz * pz), a = Math.atan2(pz, px);
            double coast = 60 + 13 * SpaceStage.fbm((float) (2 * Math.cos(a)) + 5, (float) (2 * Math.sin(a)) + 5, 1, 3) + 6 * Math.sin(a * 3 + 1);
            if (r < coast) {
                float lit = SpaceStage.fbm((float) px * .11F + 40, (float) pz * .11F + 40, 3, 3);
                tint = mix(SHADE, GROUND, clamp((lit - .3F) * 2.2F, 0, 1));
                tint = mix(tint, HAZE, smooth((float) coast - 12, (float) coast, (float) r) * .45F);
                // The towers' shadows lie long over it, all one way.
                for (double[] tower : TOWERS) {
                    double sx = px - tower[0], sz = pz - tower[1], along = sx * .86 + sz * .5, off = Math.abs(sz * .86 - sx * .5);
                    if (along > 0 && along < tower[3] * 1.1 && off < tower[2]) tint = mix(tint, HAZE, .55F);
                }
                if (r < 5.5) tint = r > 3.6 ? mix(TOWER, SHADE, .3F) : TOWER;
            } else {
                // Its broken underside, going down into the dark, on the side it is seen from.
                double under = (coast + 26 * (.4 + SpaceStage.fbm((float) a * 6 + 70, 4, 4, 2)) - r) / 26;
                if (pz < 0 && under > 0) tint = mix(tint, mix(SHADE, TOWER, .55F), (float) clamp((float) under, 0, 1) * .85F);
            }
        }
        double reach = Math.sqrt(dx * dx + dy * dy + dz * dz);
        for (double[] tower : TOWERS) {
            double cx = ex - tower[0], cz = ez - tower[1], qa = dx * dx + dz * dz, qb = cx * dx + cz * dz, qc = cx * cx + cz * cz - tower[2] * tower[2], disc = qb * qb - qa * qc;
            if (disc > 0) {
                double side = (-qb - Math.sqrt(disc)) / qa, at = ey + dy * side;
                if (side > 0 && side < hit && at > 0 && at < tower[3]) {
                    hit = side;
                    float face = (float) ((cx + dx * side) * -.86 + (cz + dz * side) * -.5) / (float) tower[2];
                    tint = mix(TOWER, HAZE, .12F + .5F * clamp(face, 0, 1) + .12F * (float) (at / tower[3]));
                }
                double top = (tower[3] - ey) / dy, tx = cx + dx * top, tz = cz + dz * top;
                if (top > 0 && top < hit && tx * tx + tz * tz < tower[2] * tower[2]) { hit = top; tint = mix(TOWER, CRYSTAL, .35F); }
            }
            // Its crystal's light, round the top of it.
            double gx = tower[0] - ex, gy = tower[3] + 2 - ey, gz = tower[1] - ez, near = (gx * dx + gy * dy + gz * dz) / reach, off = Math.sqrt(Math.max(0, gx * gx + gy * gy + gz * gz - near * near));
            if (off < 7) tint = mix(tint, CRYSTAL, (float) Math.pow(1 - off / 7, off < 1.6 ? .8 : 2.6));
        }
        float glare = smooth(PULL + 8, PlungeGeometry.LIGHT, t);
        for (int i = 0; i < 3; i++) into[i] = net.minecraft.util.Mth.lerp(glare * .85F, tint[i] * .92F, PALE[i]);
    }

    /** Everyone else, in their own skin and what they wear, turning over and over. */
    private static void friends(float partial, float t) {
        Minecraft mc = Minecraft.getInstance();
        List<Integer> there = new java.util.ArrayList<>();
        for (int i = 0; i < PlungeFilm.friends(); i++) if (PlungeFilm.friend(i) != null) there.add(i);
        if (there.isEmpty()) return;
        var dispatcher = mc.getEntityRenderDispatcher();
        var buffers = mc.renderBuffers().bufferSource();
        Lighting.setupLevel();
        dispatcher.setRenderShadow(false);
        try {
            float lit = 10 + 5 * torn(t);
            for (int i : there) {
                AbstractClientPlayer who = PlungeFilm.friend(i);
                Vec3 at = PlungeGeometry.friend(i, t);
                ClientArmPoseState.set(who.getId(), ArmPose.END_SWEPT, 20);
                PoseStack pose = new PoseStack();
                pose.translate(at.x, at.y, at.z);
                pose.mulPose(new Quaternionf().rotationYXZ(t * (.021F + .008F * hash(3901, i)) + i * 2, t * (.034F + .012F * hash(3903, i)) + i, .5F * sin(t * .03F + i)));
                pose.translate(0, -.9, 0);
                Careful.draw(who, pose, buffers, to -> dispatcher.render(who, 0, 0, 0, 0, partial, pose, to, LightTexture.pack(Math.round(lit), Math.round(lit))));
            }
            buffers.endBatch();
        } finally {
            dispatcher.setRenderShadow(true);
        }
    }

    /** How far through being thrown out of the breach someone is, {@code age} ticks into their gesture (0 to 1); -1 at any other time. */
    public static float thrown(float age) {
        PlungePayload p = PlungeFilm.now();
        return p != null && p.part() == PlungePayload.ARRIVE ? smooth(0, 1, clamp(age / (FLIGHT - 3F), 0, 1)) * .35F + .65F * clamp(age / (FLIGHT - 3F), 0, 1) : -1;
    }

    /** Whether friends are being drawn on the stage: they turn over there by {@link #friends}, not by their own gesture. */
    public static boolean falling() { return PlungeFilm.space(0) >= 0; }
}
