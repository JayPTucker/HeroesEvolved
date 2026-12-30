package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientMeteors;
import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.fade;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.PI;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * What powers do to a meteor beyond their blows ({@code meteor/}), each in its own power's colours, drawn on the rock as
 * {@link MeteorArt} draws it:
 * <ul>
 *   <li><b>White-hot</b> after a firebender's blow: the rock glows ember to gold, its seams run orange.</li>
 *   <li><b>Ringing</b> after a sonic blow: rings of the five tones run out round it on three planes.</li>
 *   <li><b>Gripped</b> by a telekinetic: the far hand closes round it, a tether of bent air back to the hand that holds
 *   it, tightening the more hands there are.</li>
 *   <li><b>Thermal shock</b> ({@code METEOR_QUENCH}): a blue-white flash where the cold struck, frost cracks running
 *   through the rock from it, and steam bursting off it.</li>
 *   <li><b>The brace</b> ({@code METEOR_BRACE}): stone plates lock along the ground from the quake user to the landing and
 *   ring it, a pale seam running under them.</li>
 * </ul>
 */
final class MeteorAnswerArt {
    /** Pyrokinesis's ember to gold. */
    static final float[] EMBER = rgb(0xA32813), FIRE = rgb(0xF76A13), GOLD = rgb(0xFFBE42), WHITE_HOT = rgb(0xFFF2D2);
    /** Sonic Resonance's five tones and its core. */
    private static final float[][] TONES = {rgb(0xFF6F91), rgb(0xFFB547), rgb(0x7BE6C4), rgb(0x5DA8FF), rgb(0xA97CFF)};
    private static final float[] SONG = rgb(0xFFF8EE);
    /** Cryokinesis's glacier to rime, and steam. */
    private static final float[] GLACIER = rgb(0x5AA8E8), RIME = rgb(0xDDF1F8), FROST = rgb(0xF6FCFF), STEAM = rgb(0xF2F6F8);
    /** Geokinesis's pale wave over stone. */
    private static final float[] WAVE = rgb(0xCFE6FF), DEEP_WAVE = rgb(0x7FA8D8), STONE = rgb(0x6E675E), CRACK = rgb(0x2A2622);

    private MeteorAnswerArt() {}

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    // ------------------------------------------------------------------
    // On the rock as it falls
    // ------------------------------------------------------------------

    /** The marks on a meteor drawn at {@code at} with radius {@code rock} ({@code in} its fade-in). */
    static void live(Canvas c, ClientMeteors.View v, Vec3 at, float rock, float in, int seed) {
        float time = c.time();
        if (v.hot && c.glow()) {
            // White-hot: an ember halo, a gold body, and orange seams through the crust, breathing.
            float breathe = 0.8F + 0.2F * sin(time * 0.3F);
            c.glow(at, rock * 3.4F, EMBER, in * 0.5F * breathe);
            c.glow(at, rock * 2.1F, FIRE, in * 0.6F * breathe);
            c.glow(at, rock * 1.3F, GOLD, in * 0.8F);
            for (int i = 0; i < 6; i++) {
                float a = hash(seed, i + 90) * TWO_PI, b = hash(seed, i + 110) * PI - PI / 2;
                Vec3 dir = new Vec3(cos(a) * cos(b), sin(b), sin(a) * cos(b));
                c.bolt(at, at.add(dir.scale(rock * 1.15)), seed + i * 7 + (int) (time / 3), 0.25F * rock, 0.05F + 0.03F * rock, FIRE, in * 0.9F);
            }
        }
        if (v.ringing && c.glow()) {
            // Ringing: rings of the five tones running out on three planes, the newest brightest.
            Vec3[] axes = {UP, new Vec3(1, 0.3, 0).normalize(), new Vec3(0, 0.3, 1).normalize()};
            for (int i = 0; i < 6; i++) {
                float phase = (time * 0.07F + i / 6F) % 1;
                Vec3 axis = axes[i % 3];
                float r = rock * (1.15F + 1.9F * phase);
                c.ring(at, axis, r, rock * 0.08F * (1.4F - phase), 0, TWO_PI, TONES[i % TONES.length], in * 0.75F * (1 - phase));
            }
            c.ring(at, UP, rock * 1.1F, rock * 0.05F, 0, TWO_PI, SONG, in * 0.6F);
        }
        if (!v.grips.isEmpty()) grips(c, v, at, rock, in, time);
    }

    /** Every far hand on it: the hand closed round the rock, and its tether back to the holder's hand. */
    private static void grips(Canvas c, ClientMeteors.View v, Vec3 at, float rock, float in, float time) {
        int hands = v.grips.size();
        for (int i = 0; i < hands; i++) {
            Entity e = c.level.getEntity(v.grips.get(i));
            if (!(e instanceof Player p)) continue;
            Vec3 from = KineticArt.hand(c, p, 0.62);
            Vec3 to = at.subtract(from);
            if (to.lengthSqr() < 1.0E-3) continue;
            Vec3 along = to.normalize();
            Vec3 side = along.cross(UP);
            side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
            // The hand catches the rock from the holder's side like a ball: palm to the rock, fingers up and over it, so
            // the holder sees the back of a whole hand (fingers pointing along the tether drew it edge-on, inside the
            // rock). Each further hand leans the other way. More hands, a tighter hold.
            float lean = (i % 2 == 0 ? 1 : -1) * (0.35F + 0.15F * (i / 2));
            Vec3 fingers = UP.add(side.scale(lean)).add(along.scale(0.3)).normalize();
            Vec3 palm = along;
            Vec3 wrist = at.subtract(along.scale(rock * 1.3)).subtract(fingers.scale(rock * 0.95));
            float curl = 0.5F + 0.12F * Math.min(3, hands - 1) + 0.04F * sin(time * 0.4F + i);
            KineticArt.hand(c, wrist, fingers, palm, rock * 1.6F, curl, 0.7F, in * 0.95F, time);
            // The tether bows a little and quivers with the strain.
            int n = 10;
            Vec3[] line = new Vec3[n + 1];
            Vec3 bow = side.cross(along).normalize().scale(Math.min(6, to.length() * 0.08));
            for (int k = 0; k <= n; k++) {
                float q = k / (float) n;
                double quiver = 0.12 * sin(time * 1.3F + k * 1.7F) * Math.sin(Math.PI * q);
                line[k] = from.lerp(wrist, q).add(bow.scale(Math.sin(Math.PI * q))).add(side.scale(quiver));
            }
            KineticArt.stroke(c, line, 0.18F + rock * 0.06F, in * 0.85F, in * 0.6F);
        }
    }

    // ------------------------------------------------------------------
    // Set pieces
    // ------------------------------------------------------------------

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case METEOR_QUENCH -> quench(c, a, t);
            case METEOR_BRACE -> brace(c, a, t);
            default -> {}
        }
    }

    /** Thermal shock: a blue-white flash where the cold struck, frost cracks running through the rock, steam bursting off it. */
    private static void quench(Canvas c, Active a, float t) {
        Vec3 o = a.origin(), hit = a.target();
        float rock = Math.max(0.5F, a.scale()), life = a.piece().ticks;
        Vec3 in = hit.subtract(o);
        Vec3 face = in.lengthSqr() < 1.0E-4 ? o.add(0, -rock, 0) : o.add(in.normalize().scale(rock));
        int seed = (int) (o.x * 31 + o.z * 17);
        if (c.glow()) {
            float flash = fade(t, 8, 0, 6);
            c.glow(face, rock * 2.6F, GLACIER, flash * 0.7F);
            c.glow(face, rock * 1.2F, FROST, flash);
            // Frost cracks run out from the struck face across the rock, then go dim.
            float run = smooth(0, 10, t), dim = 1 - smooth(life * 0.5F, life, t);
            for (int i = 0; i < 9; i++) {
                float ang = hash(seed, i) * TWO_PI, lift = (hash(seed, i + 10) - 0.5F) * PI;
                Vec3 dir = new Vec3(cos(ang) * cos(lift), sin(lift), sin(ang) * cos(lift));
                Vec3 end = o.add(dir.scale(rock * (0.9 + 0.5 * hash(seed, i + 20))));
                c.bolt(face, face.lerp(end, run), seed + i, rock * 0.2F, 0.05F + rock * 0.03F, RIME, dim * 0.9F);
            }
            // A ring of frost on the struck face's plane.
            Vec3 axis = in.lengthSqr() < 1.0E-4 ? UP : in.normalize();
            c.ring(face, axis, rock * (0.6F + 2.2F * smooth(0, 12, t)), rock * 0.12F, 0, TWO_PI, RIME, fade(t, 16, 0, 10) * 0.8F);
        }
        if (c.glow()) {
            // A white haze of vapour round the whole rock as it cools.
            c.glow(o, rock * 3.2F, STEAM, 0.45F * fade(t, life, 2, life * 0.6F));
        }
        if (c.soft() && !minimal()) {
            // Steam jets out of the cracks: six jets, each a line of puffs growing and thinning as they leave the rock.
            CloudMesh.Shade steam = Shades.flat(STEAM);
            for (int j = 0; j < 6; j++) {
                float ang = hash(seed, j + 30) * TWO_PI, lift = (hash(seed, j + 40) - 0.25F) * PI * 0.7F;
                Vec3 dir = new Vec3(cos(ang) * cos(lift), sin(lift), sin(ang) * cos(lift));
                float reach = smooth(0, life * 0.5F, t);
                for (int i = 0; i < 4; i++) {
                    float q = (i + 1) / 4F;
                    float out = rock * (1.2F + 3.6F * q * reach);
                    float s = rock * (0.22F + 0.5F * q * reach) * (0.8F + 0.4F * hash(seed, j * 4 + i + 50));
                    float thin = 0.5F * (1.15F - q * 0.6F) * fade(t, life, 2, life * 0.5F);
                    c.cloud(o.add(dir.scale(out)).add(0, t * 0.04 * q, 0), s, s * 0.8F, s, j * 4 + i + seed, t * 0.03F + i, thin, steam);
                }
            }
        }
    }

    /**
     * The brace: stone plates lock along the ground from the quake user to the landing, one after another, and ring the
     * landing at half its blast; a pale seam runs under them.
     */
    private static void brace(Canvas c, Active a, float t) {
        Vec3 from = a.at(c), to = a.target();
        float blast = Math.max(2, a.scale()), life = a.piece().ticks;
        Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
        double length = flat.length();
        Vec3 dir = length < 1.0E-3 ? new Vec3(1, 0, 0) : flat.scale(1 / length);
        Vec3 across = new Vec3(-dir.z, 0, dir.x);
        float gone = fade(t, life, 0, 12);
        int seed = (int) (to.x * 13 + to.z * 7);
        // Plates along the way, laid in order out from the quake user over the first eight ticks.
        int plates = (int) Math.min(40, Math.max(3, length / 1.6));
        for (int i = 0; i <= plates; i++) {
            float q = i / (float) plates, laid = smooth(q * 8, q * 8 + 3, t);
            if (laid <= 0) continue;
            Vec3 p = from.add(dir.scale(length * q)).add(across.scale((hash(seed, i) - 0.5) * 0.8));
            Vec3 g = ground(c, p, from.y);
            plate(c, g, 0.7F + 0.3F * hash(seed, i + 7), laid, gone, dir, i + seed);
        }
        // A ring of plates round the landing, half its blast out, locking as the seam reaches it.
        int ring = Math.max(8, Math.round(blast * 1.2F));
        float rim = blast * 0.5F;
        for (int i = 0; i < ring; i++) {
            float ang = i * TWO_PI / ring, laid = smooth(8 + i * 0.15F, 12 + i * 0.15F, t);
            if (laid <= 0) continue;
            Vec3 p = to.add(cos(ang) * rim, 0, sin(ang) * rim);
            plate(c, ground(c, p, to.y), 0.9F + 0.4F * hash(seed, i + 70), laid, gone, new Vec3(-sin(ang), 0, cos(ang)), i + seed + 100);
        }
        if (c.glow()) {
            // The seam: a pale line along the ground under the plates, and round the ring.
            int n = 16;
            Vec3[] seam = new Vec3[n + 1];
            for (int k = 0; k <= n; k++) seam[k] = ground(c, from.add(dir.scale(length * k / n)), from.y).add(0, 0.06, 0);
            float run = smooth(0, 8, t);
            c.ribbon(seam, 0.5F, DEEP_WAVE, 0.35F * gone * run, 0.35F * gone * run);
            c.ribbon(seam, 0.18F, WAVE, 0.9F * gone * run, 0.9F * gone * run);
            Vec3 o = ground(c, to, to.y).add(0, 0.08, 0);
            c.ring(o, UP, rim, 0.3F, 0, TWO_PI * smooth(8, 14, t), WAVE, 0.85F * gone);
            c.glow(ground(c, from, from.y).add(0, 0.2, 0), 1.6F, WAVE, fade(t, 10, 0, 6) * 0.8F);
        }
    }

    /** One plate of stone, raised as it is laid and pressed flat, its edge lit. */
    private static void plate(Canvas c, Vec3 at, float size, float laid, float gone, Vec3 along, int seed) {
        float rise = sin(Math.min(1, laid) * PI) * 0.35F;
        float yaw = (float) Math.atan2(along.x, along.z);
        if (c.solid() && gone > 0.05F) c.box(at.add(0, 0.05 + rise, 0), size, 0.18F * gone, size * 0.9F, yaw, 0, 0, laid >= 1 ? STONE : CRACK, 1);
        if (c.glow()) c.ring(at.add(0, 0.12 + rise, 0), UP, size * 0.7F, 0.06F, 0, TWO_PI, WAVE, 0.6F * gone * laid);
    }

    /** The top of the ground under {@code p} (looked for near {@code near}); the client has only the heightmaps that count leaves. */
    private static Vec3 ground(Canvas c, Vec3 p, double near) {
        int y = c.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(p.x), Mth.floor(p.z));
        if (y <= c.level.getMinBuildHeight() + 1 || Math.abs(y - near) > 12) return new Vec3(p.x, near, p.z);
        return new Vec3(p.x, y, p.z);
    }
}
