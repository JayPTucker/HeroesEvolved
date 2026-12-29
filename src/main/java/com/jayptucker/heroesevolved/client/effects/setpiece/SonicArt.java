package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.SonicDazeClient;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combo.EchoChamber;
import com.jayptucker.heroesevolved.combo.GlassChoir;
import com.jayptucker.heroesevolved.combo.WarHorn;
import com.jayptucker.heroesevolved.sonic.SonicGeometry;
import com.jayptucker.heroesevolved.sonic.SonicUltimates;
import com.jayptucker.heroesevolved.sonic.StandingWave;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.NoteArt.*;
import static net.minecraft.util.Mth.*;

/**
 * Sonic Resonance's voice: what comes out of the mouth, and the big things made of it. The notes themselves, their rings and the walls are
 * {@link NoteArt}'s, and so are the six rules this follows. A voice is <b>hoops with a gap between each</b>: rose as they leave the mouth, and
 * running to bell or to blue as they go, each as thick along its way as it is across it ({@link NoteArt#hoop}), the air it bends still
 * shaking after it's gone. The ground's own dust goes with it ({@link #dust}). Where it lands the air cracks ({@link NoteArt#crack}). Never a
 * beam down the middle of it, never a wave drawn along a line, and never written music. Quiet is the same hoops in slate, closing.
 */
final class SonicArt {
    private static final float[] DUST = rgb(0xA8A090);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** How fast a cry's front goes, in blocks a tick, and a shriek's. */
    private static final float CRY_SPEED = 6, SHRIEK_SPEED = 14;

    private SonicArt() {}

    /** From a voice to a note: {@code k} from nought (rose) to one (blue), by way of bell. */
    static float[] tone(float k) {
        k = clamp(k, 0, 1);
        return k < .5F ? mix(ROSE, BELL, k * 2) : mix(BELL, BLUE, k * 2 - 1);
    }

    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), end = a.target();
        Entity bound = a.bound(c);
        Player owner = bound instanceof Player p ? p : null;
        float clock = (c.tick() % 2400 + c.tickPartial()) / 20F, life = a.piece().ticks, size = a.scale();
        Vec3 feet = bound == null ? at : bound.getPosition(c.partial);
        switch (a.piece()) {
            case SONIC_CRY -> cry(c, owner, at, end, t, size, a.seed(), life);
            case SONIC_SCREAM -> {
                // It's sent again every other tick: only the newest is drawn.
                if (bound != null && SetPieceClient.boundTo(Piece.SONIC_SCREAM, bound.getId()) != a) return;
                scream(c, owner, at, end, t, clock, life);
            }
            case SONIC_VAULT -> vault(c, owner, at, end, t, size, a.seed());
            case SONIC_DIVE -> {
                float f = fade(t, life, 1, 2);
                for (int i = 0; i < 5; i++) { float k = frac(clock * 2.2F + i / 5F); hoop(c, feet.add(0, -.2 - k * 2.6, 0), UP, .35F + k * 1.05F, .07F, tone(k * .5F), f * (1 - k)); }
                if (c.soft()) Refraction.band(c, feet.add(0, -1.2, 0), new Vec3(0, -1, 0), .3F, 1.2F, .9F, .85F, .6F, .4F, f * .8F);
            }
            case SONIC_LANDING -> {
                groundShock(c, at, size, t, a.seed(), fade(t, life, 0, 8), 1);
                crack(c, at.add(0, .08, 0), UP, Math.min(2.2F, size * .5F), t, 14, 12, a.seed());
            }
            case SONIC_GATHER -> gather(c, feet, t, size, clock, life);
            case SONIC_SHRIEK -> shriek(c, owner, at, end, t, a.seed(), life);
            case SONIC_DISSONANCE -> dissonance(c, feet, t, size, life, a.seed());
            case SONIC_GUARD -> {
                // The same dome it's always been, only the rings of it are standing still and humming.
                float f = fade(t, life, 2, 2);
                for (int i = 0; i < 5; i++) {
                    float lat = (i + .15F) / 5 * HALF_PI;
                    hoop(c, feet.add(0, size * .8F * sin(lat) + .06, 0), UP, size * cos(lat) * (1 + .012F * sin(clock * 26 + i * 2)), .09F, i == 0 ? mix(BLUE, BELL, .5F) : BLUE, f * (.75F - .1F * i));
                }
                if (c.soft()) { c.disc(feet.add(0, .04, 0), UP, size, BLUE, .1F * f, .03F * f); Refraction.halo(c, feet.add(0, .4, 0), size, .3F, .35F, .3F, .2F, f * .6F); }
            }
            case SONIC_QUIET -> hush(c, at, t, size, clock, life);
            case SONIC_SLAPBACK -> slapback(c, owner, at, end, t, size, a.seed(), life);
            case SONIC_COUNTERPOINT -> {
                if (bound == null || SetPieceClient.boundTo(Piece.SONIC_COUNTERPOINT, bound.getId()) != a
                        || SetPieceClient.superseded(a, Piece.SONIC_COUNTER_ANSWER, c.level.getGameTime())) return;
                counterpoint(c, bound, t, size, clock, life);
            }
            case SONIC_COUNTER_ANSWER -> {
                Vec3 d = end.subtract(at);
                d = d.lengthSqr() < 1e-4 ? UP : d.normalize();
                Vec3 face = at.add(d.scale(.5));
                for (int i = 0; i < 3; i++) { float k = out((t - i) / 8); if (k > 0) hoop(c, face.add(d.scale(.25 * i)), d, .2F + (.9F - .2F * i) * k, .07F, i == 0 ? BELL : BLUE, (1 - k) * near(c, face)); }
                crack(c, face, d, .8F, t, 9, 8, a.seed());
                if (at.distanceToSqr(end) > .5) shriek(c, null, face, end, t, a.seed(), life);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ A voice
    /** One hoop of it, and the air it's pushing. */
    private static void wave(Canvas c, Vec3 p, Vec3 dir, float r, float w, float[] col, float light, float air) {
        if (c.soft() && air > .02F) Refraction.band(c, p, dir, r * .7F, r, .2F + r * .25F, .85F, .5F, .4F, air);
        hoop(c, p, dir, r, w, col, light);
        // Its inner lip, a step behind.
        hoop(c, p.subtract(dir.scale(w * 1.6)), dir, r * .84F, w * .55F, mix(col, BELL, .5F), light * .55F);
    }
    /** The air at the mouth as it leaves. */
    private static void mouthful(Canvas c, Vec3 mouth, Vec3 dir, float t, float size) {
        if (t > 6 || t < 0) return;
        float k = 1 - t / 6, n = near(c, mouth);
        halo(c, mouth, (.3F + .4F * k) * size, ROSE, k * n);
        hoop(c, mouth.add(dir.scale(.15 + .4 * (1 - k * k))), dir, (.14F + .5F * (1 - k * k)) * size, .05F * size, BELL, k * n);
        if (c.soft()) Refraction.halo(c, mouth, (.3F + 1.1F * (1 - k * k)) * size, .25F * size, .8F, .5F, .4F, k * .9F);
    }
    /**
     * A cry: hoops down its line with a gap between each, lit as its front goes through them and shaking after; the ground's dust torn up
     * and streamed along under it; and the air cracking where it lands.
     */
    private static void cry(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float size, int seed, float life) {
        if (t < 0) return;
        Vec3 from = owner != null && t < 3 ? mouth(c, owner) : at, dir = end.subtract(from).normalize();
        float length = (float) from.distanceTo(end), reach = Math.min(length, t * CRY_SPEED), all = fade(t, life, .3F, 8);
        mouthful(c, from, dir, t, size);
        int i = 0;
        for (float d = .8F; d < reach; d += 1.15F + d * .06F, i++) {
            Vec3 p = from.add(dir.scale(d));
            float since = t - d / CRY_SPEED, r = (.26F + Math.min(d, 9) * .1F) * size * (1 + .05F * Math.min(since, 5));
            wave(c, p, dir, r, .075F + .012F * Math.min(d, 8), tone(d / Math.max(6, length)), (float) Math.exp(-since * .27F) * all * near(c, p), (float) Math.exp(-since * .16F) * all);
        }
        dust(c, from, dir, reach, t, CRY_SPEED, seed, size * .8F, .5F + Math.min(length, 12) * .06F);
        if (reach >= length - .1F) lands(c, end, dir, t - length / CRY_SPEED, .8F * size, seed, all);
    }
    /** Held: hoop after hoop after hoop, further apart the further they get, and it follows wherever they're looking. */
    private static void scream(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float clock, float life) {
        Vec3 from = owner != null ? mouth(c, owner) : at;
        if (owner != null) end = from.add(owner.getViewVector(c.partial).scale(end.distanceTo(at)));
        float length = (float) from.distanceTo(end), f = clamp((life - t) / 2.5F, 0, 1);
        Vec3 dir = end.subtract(from).normalize();
        float gap = 1.9F, flow = frac(clock * 11) * gap;
        int first = (int) (clock * 11);
        for (int i = 0; flow + .5F + i * gap < length; i++) {
            float d = .5F + flow + i * gap, far = 1 - d / length, shake = .04F * sin(clock * 47 + (first - i) * 2.1F);
            Vec3 p = from.add(dir.scale(d));
            wave(c, p, dir, .2F + d * .15F + shake, .08F + d * .006F, Math.floorMod(first - i, 3) == 0 ? BELL : tone(.5F * d / length), f * smooth(0, .35F, far) * smooth(.4F, 1.8F, d) * near(c, p) * .95F, f * clamp(far + .2F, 0, 1));
        }
        if (c.soft()) Refraction.streak(c, from, end, .12F, .2F + length * .09F, .6F, .4F, .35F, f * .6F);
        dustRiver(c, from, dir, length, clock, .8F * f, .5F + length * .07F);
        if (solidAt(c, end.add(dir.scale(.3)))) { float s = frac(clock * 5) * 7; lands(c, end, dir, s, .7F, (int) (clock * 5), f * .8F); }
    }
    /** A short hard one at the ground, that throws whoever shouted it the other way. */
    private static void vault(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float size, int seed) {
        Vec3 from = owner != null && t < 4 ? mouth(c, owner) : at.add(0, owner == null ? 0 : 1.4, 0), dir = end.subtract(from).normalize();
        float length = (float) from.distanceTo(end), reach = Math.min(length, t * 5), f = fade(t, 16, .5F, 7);
        mouthful(c, from, dir, t, .8F * size);
        for (float d = .5F; d < reach; d += .8F) { Vec3 p = from.add(dir.scale(d)); float since = t - d / 5; wave(c, p, dir, (.18F + d * .15F) * size, .07F, tone(d / Math.max(1, length) * .6F), f * (float) Math.exp(-since * .35F) * near(c, p), f * (float) Math.exp(-since * .2F)); }
        if (reach >= length - .1F) { float s = t - length / 5; groundShock(c, end, 2.6F * size, s, seed, f, .7F); if (dir.y < -.5) crack(c, end.add(0, .08, 0), UP, 1.1F * size, s, 10, 8, seed); }
    }
    /** So high and so narrow it's nearly a needle: little hoops close together, gone as soon as they've come. */
    private static void shriek(Canvas c, Player owner, Vec3 at, Vec3 end, float t, int seed, float life) {
        Vec3 from = owner != null && t < 3 ? mouth(c, owner) : at, dir = end.subtract(from).normalize();
        float length = (float) from.distanceTo(end), reach = Math.min(length, t * SHRIEK_SPEED), f = fade(t, life, .5F, 7);
        mouthful(c, from, dir, t, .6F);
        int i = 0;
        for (float d = .7F; d < reach; d += .75F, i++) { Vec3 p = from.add(dir.scale(d)); float since = t - d / SHRIEK_SPEED; hoop(c, p, dir, .13F + .03F * sin(i * 1.7F + t * 4), .045F, i % 4 == 0 ? ROSE : BELL, f * (float) Math.exp(-since * .3F) * near(c, p)); }
        if (c.soft()) Refraction.streak(c, from, from.add(dir.scale(reach)), .06F, .14F, 1, .6F, .5F, f);
        if (reach >= length - .1F) {
            float s = t - length / SHRIEK_SPEED;
            for (int k = 0; k < 3; k++) { float u = out((s - k * 1.5F) / 8); if (u > 0) hoop(c, end, k == 0 ? dir : UP, .2F + (.6F + .25F * k) * u, .06F, k == 1 ? ROSE : BELL, (1 - u) * f); }
            lands(c, end, dir, s, .6F, seed, f);
        }
    }
    /** Where a voice comes up against something: it spreads across the face of it, and the air cracks. */
    private static void lands(Canvas c, Vec3 at, Vec3 dir, float s, float size, int seed, float a) {
        if (s < 0 || s > 13 || a < .02F) return;
        float k = out(s / 11);
        hoop(c, at.subtract(dir.scale(.1)), dir, (.3F + 1.1F * k) * size, .09F * size, ROSE, a * (1 - k));
        hoop(c, at.subtract(dir.scale(.1 + .7 * k)), dir, (.2F + .6F * k) * size, .06F * size, BELL, a * (1 - k) * .8F);
        crack(c, at.subtract(dir.scale(.15)), dir, size, s, 9, 7, seed);
        if (c.soft()) Refraction.halo(c, at, (.3F + 1.8F * k) * size, (.25F + .3F * k) * size, .9F, .6F, .5F, a * (1 - k));
    }
    /** A great many at once, every way there is: hoops at three heights, and splinters. */
    private static void burst(Canvas c, Vec3 at, float t, float r, int seed) {
        if (t < 0 || t > 20) return;
        for (int i = 0; i < 3; i++) {
            float k = out((t - i * 1.8F) / 12), rr = r * k * (.65F + .16F * i);
            if (k <= 0) continue;
            for (int h = -1; h <= 1; h++) hoop(c, at.add(0, h * rr * .5, 0), UP, rr * (h == 0 ? 1 : .86F), .11F, tone(.3F * i + .2F * (h + 1)), (1 - k) * (h == 0 ? 1 : .7F));
            if (c.soft()) Refraction.halo(c, at, rr, .25F + rr * .12F, .8F, .6F, .4F, 1 - k);
        }
        crack(c, at, null, r * .55F, t, 14, 16, seed);
        crack(c, at, UP, r * .8F, t - 1, 14, 12, seed + 3);
    }
    /** Somebody humming: three hoops round the chest that breathe, close to. */
    private static void humming(Canvas c, Entity who, float t, float a) {
        if (a < .02F) return;
        Vec3 chest = who.getPosition(c.partial).add(0, who.getBbHeight() * .6, 0);
        for (int i = 0; i < 3; i++) { float k = frac(t * .045F + i / 3F); hoop(c, chest.add(0, .25 * (k - .5), 0), UP, .4F + .6F * k, .055F, tone(k), a * sin(k * PI) * near(c, chest)); }
    }

    // ------------------------------------------------------------------ Building one up
    /** Crescendo: every hoop round about comes in, and the dust with it, faster and faster. */
    private static void gather(Canvas c, Vec3 feet, float t, float built, float clock, float life) {
        float f = fade(t, life, 1, 2), quick = .9F + built * 1.4F;
        Vec3 chest = feet.add(0, 1.2, 0);
        int n = 3 + Math.round(built * 2);
        for (int i = 0; i < n; i++) {
            float k = 1 - frac(clock * quick + i / (float) n);
            hoop(c, chest.add(0, (i % 3 - 1) * .35 * k, 0), new Vec3(sin(i * 2.1F) * .28F * k, 1, cos(i * 2.1F) * .28F * k), .35F + k * (1.1F + built), .06F + .03F * built, tone(built * (1 - k) * .55F), f * (1 - k) * 1.1F * near(c, chest));
        }
        // On the ground, coming in from as far out as it's going to go.
        for (int i = 0; i < 2; i++) { float k = 1 - frac(clock * .7F + i * .5F); hoop(c, feet.add(0, .06, 0), UP, .4F + k * (2 + 2.4F * built), .09F, ROSE, f * (1 - k) * .8F); }
        if (c.soft()) {
            float squeeze = 1 - frac(clock * (.8F + built * 1.6F));
            Refraction.halo(c, chest, .5F + squeeze * (2 + built * 1.5F), .3F, .4F + .5F * built, .5F, .3F, f * squeeze * .9F);
            Double floor = groundBelow(c, feet.add(0, .5, 0), 2);
            if (floor != null) {
                float[] tint = dustColour(c, feet);
                int billows = minimal() ? 3 : 7;
                for (int i = 0; i < billows; i++) {
                    float k = frac(clock * (.5F + built * .6F) + i / (float) billows), ang = i * 2.39996F + clock * .3F, r = (1 - k) * (2.6F + built * 1.4F) + .4F, s = .22F + .25F * built;
                    c.cloud(new Vec3(feet.x + cos(ang) * r, floor + .15 + k * .35, feet.z + sin(ang) * r), s, s * .55F, s, i, ang + clock, f * sin(k * PI) * (.2F + .35F * built), Shades.smoke(c, tint, 0));
                }
            }
        }
        halo(c, chest, .35F + built * .5F, built > .9F ? BELL : ROSE, f * (.25F + built * .6F) * near(c, chest));
    }
    /** Two that don't agree: a set of rings each, from two middles, and the air going wrong between them. */
    private static void dissonance(Canvas c, Vec3 feet, float t, float radius, float life, int seed) {
        float f = fade(t, life, .5F, 8);
        for (int set = 0; set < 2; set++) {
            Vec3 mid = feet.add(set == 0 ? .45 : -.45, .12 + set * .16, set == 0 ? .2 : -.2);
            for (int i = 0; i < 3; i++) {
                float k = clamp((t - i * 2.2F - set * 1.1F) / 12, 0, 1);
                if (k <= 0) continue;
                hoop(c, mid, new Vec3(set == 0 ? .06 : -.06, 1, .04), radius * out(k) + .06F * sin(t * 5 + i * 2 + set), .11F, set == 0 ? ROSE : i == 1 ? SLATE_EDGE : BLUE, f * (1 - k));
                if (c.soft()) Refraction.band(c, mid.add(0, .5, 0), UP, Math.max(.05F, radius * out(k) - .35F), radius * out(k) + .35F, 1.1F, .7F, .9F, .3F, f * (1 - k));
            }
        }
        for (int i = 0; i < 5; i++) { float g = hash(seed, i) * TWO_PI, r = radius * (.3F + .65F * hash(seed, i + 9)); crack(c, feet.add(cos(g) * r, .12, sin(g) * r), UP, .75F, t - r / radius * 9, 8, 6, seed + i); }
    }
    /** Quiet: slate hoops closing over a dark floor, and not one thing in it shines. */
    private static void hush(Canvas c, Vec3 at, float t, float radius, float clock, float life) {
        float f = fade(t, life, 2, Math.min(16, life * .2F)) * smooth(0, 6, t);
        if (c.glow() || f < .02F) return;
        if (c.soft()) { c.disc(at.add(0, .05, 0), UP, radius, SLATE, .4F * f, .2F * f); c.shell(at, radius, radius * .7F, radius, HALF_PI, SLATE_EDGE, .09F * f, .3F, PLAIN, 0); }
        for (int i = 0; i < 4; i++) { float k = 1 - frac(clock * .3F + i / 4F); hoop(c, at.add(0, (.15 + i * .5) * k + .06, 0), UP, radius * k, .1F, i % 2 == 0 ? SLATE : SLATE_EDGE, f * .8F * sin(k * PI)); }
        hoop(c, at.add(0, .07, 0), UP, radius, .13F, SLATE_EDGE, f * .85F);
        hoop(c, at.add(0, radius * .42, 0), UP, radius * .9F, .06F, SLATE, f * .6F);
    }

    // ------------------------------------------------------------------ The tree's
    /**
     * Slapback ({@code sonic/Slapback}): one leg of a note that's bouncing. {@code seed}'s low three bits are the face it hits (7: none), the
     * next four how many sixteenths of a tick late it started. It's a little plucked string with a hoop round it, and it's louder each time.
     */
    private static void slapback(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float size, int seed, float life) {
        int face = seed & 7, bounce = Math.max(0, Math.round(size) - 1);
        float u = t - ((seed >> 3) & 15) / 16F;
        if (u < 0) return;
        Vec3 from = owner != null && bounce == 0 && u < 3 ? mouth(c, owner) : at;
        float length = (float) from.distanceTo(end), speed = (float) SonicGeometry.SLAPBACK_SPEED, reach = Math.min(length, u * speed), arrive = length / speed, all = fade(u, life, .2F, 6), grow = 1 + bounce * .2F;
        Vec3 dir = length < 1e-3F ? new Vec3(1, 0, 0) : end.subtract(from).scale(1 / length);
        float[] col = tone(.15F + bounce * .2F);
        if (bounce == 0) mouthful(c, from, dir, u, .7F);
        for (float d = .7F; d < reach; d += 1.3F) { Vec3 p = from.add(dir.scale(d)); float since = u - d / speed; wave(c, p, dir, (.18F + .05F * Math.min(since, 4)) * grow, .06F * grow, col, all * (float) Math.exp(-since * .3F) * near(c, p), all * .5F * (float) Math.exp(-since * .25F)); }
        if (u < arrive) {
            Vec3 tip = from.add(dir.scale(reach));
            float n = near(c, tip);
            string(c, tip, .5F * grow, .1F * grow, 0, c.time(), col, all * n, seed & 63);
            hoop(c, tip, dir, .42F * grow, .09F * grow, BELL, all * n);
            return;
        }
        float s = u - arrive, k = out(s / 10);
        if (face == 7) { hoop(c, end, dir, (.4F + .8F * k) * grow, .05F, col, all * (1 - k)); return; }
        Vec3 normal = Vec3.atLowerCornerOf(Direction.values()[face].getNormal()), on = end.add(normal.scale(.04));
        hoop(c, on, normal, (.25F + 1.4F * k) * grow, .09F * grow, col, all * (1 - k));
        hoop(c, on.add(normal.scale(.3 * k)), normal, (.2F + .8F * k) * grow, .06F, BELL, all * (1 - k) * .8F);
        crack(c, end.add(normal.scale(.1)), normal, .7F * grow, s, 9, 6 + bounce * 2, seed >>> 7);
    }
    /** Counterpoint's note, held under the breath: it goes round whoever's humming it, and the ground says how far it covers. */
    private static void counterpoint(Canvas c, Entity singer, float t, float radius, float clock, float life) {
        float f = clamp((life - t) / 2.5F, 0, 1);
        Vec3 feet = singer.getPosition(c.partial), chest = feet.add(0, singer.getBbHeight() * .55, 0);
        humming(c, singer, clock * 20, f);
        for (int i = 0; i < 2; i++) { float g = clock * 2.4F + i * PI; Vec3 p = chest.add(cos(g) * .85, .1 * sin(g * 2), sin(g) * .85); string(c, p, .6F, .08F, frac(clock + i * .5F), clock * 20, i == 0 ? BLUE : BELL, f * near(c, p), i); }
        hoop(c, feet.add(0, .06, 0), UP, radius * (1 + .008F * sin(clock * 12)), .08F, BLUE, f * .6F);
        if (c.soft()) { c.disc(feet.add(0, .05, 0), UP, radius, BLUE, .02F * f, .08F * f); Refraction.halo(c, chest, .75F + .05F * sin(clock * 9), .15F, .4F, .3F, .2F, f * .6F); }
    }
    /**
     * Standing Wave ({@code sonic/StandingWave}): a sound that stays where it is, between the ground and the air over it. Hoops the whole way up
     * it, wide at the three bellies and pinched to nothing at the still places, breathing in and out; each beat a ring runs in along the ground
     * and swells it. Origin the foot, target the top, scale how wide, the beat in the seed; it's sent again each beat.
     */
    static void standing(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, Set.of(Piece.SONIC_STANDING, Piece.SONIC_STANDING_BREAK), c.level.getGameTime())) return;
        Vec3 foot = a.origin();
        int beat = a.seed();
        float r = Math.max(1, a.scale()), high = (float) (a.target().y - foot.y), swell = .35F + .65F * beat / (StandingWave.BEATS - 1F), f = fade(t, a.piece().ticks, beat == 0 ? 6 : .5F, 1), clock = (c.tick() % 2400 + c.tickPartial()) / 20F, breath = cos(clock * TWO_PI * 1.5F);
        for (int i = 0; i <= 18; i++) {
            float u = i / 18F, shape = abs(sin(u * PI * 3));
            hoop(c, foot.add(0, .05 + u * high, 0), UP, .1F + r * .42F * swell * shape * (.78F + .22F * breath), .05F + .06F * shape, mix(BLUE, BELL, swell * shape * .8F), f * (.5F + .5F * shape));
        }
        hoop(c, foot.add(0, .06, 0), UP, r, .1F, mix(BLUE, BELL, .3F), f * .8F);
        if (c.soft()) { c.disc(foot.add(0, .05, 0), UP, r, BLUE, .1F * f, .05F * f); for (int i = 0; i < 3; i++) Refraction.halo(c, foot.add(0, (i + .5F) / 3 * high, 0), r * .5F * swell, .3F, .6F, .4F, .3F, f * swell); }
        if (beat > 0 && t < StandingWave.PERIOD) {
            float k = smooth(0, 10, t);
            for (int i = 0; i < 2; i++) hoop(c, foot.add(0, .08 + i * high * .5, 0), UP, r * (1 - k) + .3F, .12F - .04F * i, i == 0 ? ROSE : BELL, f * (1 - k * .5F));
            if (t > 8) crack(c, foot.add(0, high * .5, 0), UP, .5F + .2F * beat, t - 9, 8, 6 + beat, a.seed() + 5);
        }
        // Solid at the places that never move.
        if (c.solid()) for (int i = 1; i < 3; i++) for (int k = 0; k < 4; k++) { float g = k * HALF_PI + clock * 2; c.box(foot.add(cos(g) * .12, i / 3F * high, sin(g) * .12), .05F, .05F, .05F, g, clock, 0, BELL, 1); }
    }
    /** And when it goes, it goes at every belly at once. */
    static void breakWave(Canvas c, Active a, float t) {
        Vec3 foot = a.origin();
        float r = Math.max(1, a.scale()), high = (float) (a.target().y - foot.y), k = out(t / 13);
        for (int i = 0; i < 3; i++) {
            Vec3 p = foot.add(0, (i + .5F) / 3 * high, 0);
            hoop(c, p, UP, .4F + r * 1.5F * k, .14F, i == 1 ? BELL : ROSE, 1 - k);
            crack(c, p, UP, r * .75F, t - i * .7F, 14, 12, a.seed() + i * 7);
        }
        groundShock(c, foot, r * 1.9F, t, a.seed(), fade(t, a.piece().ticks, .5F, 10), 1);
        halo(c, foot.add(0, high * .5, 0), 2.4F, BELL, t < 4 ? 1 - t / 4 : 0);
    }
    /** A wave running out along the ground from {@code at}, and the ground's own dust in front of it. */
    private static void groundShock(Canvas c, Vec3 at, float radius, float s, int seed, float alpha, float amount) {
        if (s < 0 || alpha < .01F) return;
        Double floor = groundBelow(c, at.add(0, .6, 0), 2.5);
        Vec3 ground = new Vec3(at.x, floor == null ? at.y : floor, at.z).add(0, .08, 0);
        for (int i = 0; i < 3; i++) { float k = clamp((s - i * 1.8F) / 13, 0, 1); if (k > 0) hoop(c, ground.add(0, .04 * i, 0), UP, radius * out(k) * (1 - .12F * i) + .2F, .16F - .03F * i, i == 1 ? BELL : i == 0 ? ROSE : BLUE, alpha * (1 - k)); }
        if (!c.soft()) return;
        float p = clamp(s / 14, 0, 1), open = out(p), r = radius * open + .3F;
        Refraction.band(c, ground.add(0, .25, 0), UP, Math.max(.05F, r - .6F), r + .25F, .5F, 1, .7F, .5F, alpha * (1 - p));
        if (floor == null) return;
        float[] tint = dustColour(c, ground.subtract(0, .5, 0));
        int billows = minimal() ? 6 : 14;
        for (int i = 0; i < billows; i++) {
            float ang = i * TWO_PI / billows + hash(seed, i) * .4F, rr = r * (.85F + .25F * hash(seed, i + 30)) + .3F, size = (.25F + .4F * open) * (.6F + .6F * hash(seed, i + 60)) * amount;
            c.cloud(ground.add(cos(ang) * rr, .15 + p * .6 * amount, sin(ang) * rr), size, size * .55F, size, i, ang, alpha * (1 - p) * .4F * amount, Shades.smoke(c, tint, 0));
        }
    }

    // ------------------------------------------------------------------ The ground's own dust
    /**
     * A one-shot cry's dust: wherever the ground is within three blocks under its path, billows of that ground's own dust
     * are torn up as the head of the cry passes ({@code speed} blocks a tick) and streamed along after it, thinning out.
     */
    private static void dust(Canvas c, Vec3 from, Vec3 dir, float reach, float t, float speed, int seed, float amount, float spread) {
        if (!c.soft() || amount < 0.01F) return;
        Vec3 side = horizontalSide(dir);
        float step = minimal() ? 3.6F : 1.4F;
        int i = 0;
        for (float d = 1.2F; d < reach; d += step, i++) {
            Vec3 over = from.add(dir.scale(d));
            Double floor = groundBelow(c, over, 3.2);
            if (floor == null) continue;
            float close = 1 - (float) (over.y - floor) / 3.4F;
            float since = t - d / speed;
            if (since < 0) continue;
            float p = clamp(since / 18, 0, 1), rise = 1 - (1 - p) * (1 - p);
            float h1 = hash(seed, i), h2 = hash(seed, i + 50);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 at = new Vec3(over.x, floor + 0.2 + rise * (0.5 + close * 0.9), over.z)
                        .add(dir.scale(rise * (1.2 + 2 * amount)))
                        .add(side.scale(s * (0.3 + h1 * 0.4) * spread * (0.6 + rise)));
                float r = (0.28F + 0.55F * rise) * (0.7F + 0.5F * h2) * (0.6F + 0.4F * amount);
                c.cloud(at, r, r * 0.6F, r, i * 2 + (s + 1) / 2, h1 * 6 + since * 0.05F,
                        clamp(close, 0, 1) * Math.min(1, amount) * (1 - p) * 0.6F, Shades.smoke(c, dustColour(c, over.subtract(0, over.y - floor + 0.5, 0)), 0));
            }
        }
    }

    /** The held scream's dust: a river of billows dragged along the ground under it, each spot throwing up a new one every second. */
    private static void dustRiver(Canvas c, Vec3 from, Vec3 dir, float length, float clock, float amount, float spread) {
        if (!c.soft() || amount < 0.01F) return;
        Vec3 side = horizontalSide(dir);
        float step = minimal() ? 4 : 1.6F;
        int i = 0;
        for (float d = 1.2F; d < length; d += step, i++) {
            Vec3 over = from.add(dir.scale(d));
            Double floor = groundBelow(c, over, 3.2);
            if (floor == null) continue;
            float close = clamp(1 - (float) (over.y - floor) / 3.4F, 0, 1);
            float p = frac(clock * (0.9F + 0.3F * hash(55, i)) + hash(56, i)), rise = 1 - (1 - p) * (1 - p);
            float s = hash(57, i) < 0.5F ? -1 : 1;
            Vec3 at = new Vec3(over.x, floor + 0.2 + rise * (0.4 + close * 0.8), over.z)
                    .add(dir.scale(rise * 2.4)).add(side.scale(s * (0.2 + 0.5 * hash(58, i)) * spread * (0.6 + rise)));
            float r = (0.3F + 0.5F * rise) * (0.7F + 0.5F * hash(59, i));
            c.cloud(at, r, r * 0.6F, r, i, clock * 0.4F + i, close * amount * sin(p * PI) * 0.55F,
                    Shades.smoke(c, dustColour(c, over.subtract(0, over.y - floor + 0.5, 0)), 0));
        }
    }

    /** The top of the first solid ground within {@code drop} blocks under {@code at}, or null (none, or not loaded). */
    private static Double groundBelow(Canvas c, Vec3 at, double drop) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int top = floor(at.y), bottom = floor(at.y - drop);
        for (int y = top; y >= bottom; y--) {
            pos.set(floor(at.x), y, floor(at.z));
            if (!c.level.hasChunkAt(pos)) return null;
            BlockState state = c.level.getBlockState(pos);
            if (state.isAir()) continue;
            VoxelShape shape = state.getCollisionShape(c.level, pos);
            if (shape.isEmpty()) continue;
            if (y == top && shape.max(net.minecraft.core.Direction.Axis.Y) + y > at.y) return null;
            return y + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return null;
    }

    /** Whether there is something solid at {@code at}. */
    private static boolean solidAt(Canvas c, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        return c.level.hasChunkAt(pos) && !c.level.getBlockState(pos).getCollisionShape(c.level, pos).isEmpty();
    }

    /** The colour of the dust a block throws up: its map colour, greyed toward plain dust. */
    private static float[] dustColour(Canvas c, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        if (!c.level.hasChunkAt(pos)) return DUST;
        BlockState state = c.level.getBlockState(pos);
        int col = state.getMapColor(c.level, pos).col;
        return col == 0 ? DUST : mix(rgb(col), DUST, 0.45F);
    }

    private static Vec3 horizontalSide(Vec3 dir) {
        Vec3 s = new Vec3(-dir.z, 0, dir.x);
        return s.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : s.normalize();
    }

    /** Dims anything close to the camera: 0 within 1.2 blocks, full past 3.6. */
    private static float near(Canvas c, Vec3 point) {
        return (float) clamp((point.distanceTo(c.camera()) - 1.2) / 2.4, 0, 1);
    }

    /** The mouth, or for your own first-person view a point just below and ahead of the camera. */
    private static Vec3 mouth(Canvas c, Player owner) {
        Minecraft mc = Minecraft.getInstance();
        if (owner == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON)
            return c.camera().add(owner.getViewVector(c.partial).scale(0.6)).add(0, -0.25, 0);
        return SonicGeometry.mouth(owner, c.partial);
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    /** A point just inside Echo Chamber's dome at {@code theta} and {@code phi}, where the cry runs round the wall. */
    private static Vec3 inside(Vec3 ground, float tall, float theta, float phi) {
        return ground.add(EchoChamber.on(ground, tall, theta, phi).subtract(ground).scale(.93));
    }
    // ------------------------------------------------------------------ Ringing ears
    static boolean live() { return SonicDazeClient.any(); }
    /** Anyone whose ears are ringing ({@code client/SonicDazeClient}): two hoops round the head that can't agree, wobbling over; and the air shaking off them as each one lands. */
    static void drawLive(Canvas c) {
        if (c.solid() || !SonicDazeClient.any()) return;
        Minecraft mc = Minecraft.getInstance();
        float clock = (c.tick() % 2400 + c.tickPartial()) / 20F;
        for (int id : SonicDazeClient.dazed()) {
            if (!(c.level.getEntity(id) instanceof LivingEntity body)) continue;
            if (body == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON || body.distanceToSqr(c.cx, c.cy, c.cz) > 64 * 64) continue;
            float level = SonicDazeClient.level(body, c.partial), jolt = SonicDazeClient.jolt(body, c.partial);
            if (level <= 0 && jolt <= 0) continue;
            float k = clamp(level * 1.4F, 0, 1), w = Math.max(.35F, body.getBbWidth() * .6F);
            Vec3 head = body.getPosition(c.partial).add(0, body.getBbHeight() + .12, 0);
            for (int i = 0; i < 2; i++) {
                float tilt = .25F + .2F * sin(clock * 3 + i * 2), spin = clock * (3 + i) + i * PI + id;
                hoop(c, head.add(0, i * .08, 0), new Vec3(sin(tilt) * cos(spin), cos(tilt), sin(tilt) * sin(spin)), w * (.8F + .2F * i) + .025F * sin(clock * 60 + id), .045F, i == 0 ? ROSE : BELL, k * .9F);
            }
            if (c.soft()) {
                Refraction.halo(c, head, w * .9F, .15F, .5F, .6F, .2F, k * .7F);
                if (jolt > 0) Refraction.halo(c, body.getPosition(c.partial).add(0, body.getBbHeight() * .55, 0), .3F + body.getBbHeight() * .6F * (1 - jolt), .25F, .8F, .7F, .4F, jolt);
            }
        }
    }

    // ------------------------------------------------------------------ Ultimates (sonic/SonicUltimates)
    /**
     * Final Movement: five hoops shut round the foe; the five notes sung in a ring round it (they're real ones, {@code Note.Kind.SHOWN}, and
     * {@link NoteArt} draws them and where they cross) each break one; the breath; and the scream, that gets there with all five.
     */
    static void finalMovement(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity singer = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing(), on = foe != null ? foe.getPosition(c.partial) : base, mouth = singer instanceof Player p ? mouth(c, p) : a.origin().add(0, 1.6, 0);
        float h = Math.max(.8F, a.scale()), clock = c.time();
        int note = SonicUltimates.FinalMovement.NOTE, every = SonicUltimates.FinalMovement.EVERY, breath = SonicUltimates.FinalMovement.BREATH, scream = SonicUltimates.FinalMovement.SCREAM;
        for (int i = 0; i < SonicUltimates.FinalMovement.NOTES; i++) {
            float sung = note + i * every, tight = smooth(breath, scream, t), r = (3 - 1.9F * smooth(0, SonicUltimates.FinalMovement.CAGED, t)) * (1 - .2F * tight) + .02F * sin(clock * 2 + i);
            Vec3 at = on.add(0, h * (.1 + .2 * i), 0);
            if (t < scream) hoop(c, at, new Vec3(.1 * sin(clock * .1F + i), 1, .1 * cos(clock * .1F + i)), r, t < sung ? .07F : .1F, t < sung ? BLUE : mix(ROSE, BELL, .5F), UltArt.window(t, 0, scream + 1, 3, 1) * (t < sung ? .7F : 1));
            // It's sung, and it gets there: a hoop off the mouth, and one of them rings.
            float go = (t - sung + 4) / 4;
            if (go > 0 && go < 1) hoop(c, mouth.lerp(at, go), at.subtract(mouth), .2F + .3F * go, .06F, ROSE, near(c, mouth.lerp(at, go)));
            crack(c, at, UP, .7F + r * .4F, t - sung, 9, 8, a.seed() + i);
        }
        float in = UltArt.window(t, breath, scream + 1, 4, 1);
        if (in > 0) for (int i = 0; i < 3; i++) { float k = 1 - frac(clock * .09F + i / 3F); hoop(c, mouth.add(facing.scale(.3 + k)), facing, .1F + k * 1.1F, .06F, tone((1 - k) * .5F), in * (1 - k) * near(c, mouth)); }
        if (t < scream) return;
        float age = t - scream, length = (float) base.subtract(a.origin()).horizontalDistance() + 9;
        // Out of the mouth and straight through them.
        for (int i = 0; i < 12; i++) {
            float d = .6F + i * 1.35F, since = age - d / 3.2F;
            if (since < 0 || d > length) continue;
            Vec3 p = mouth.add(facing.scale(d));
            wave(c, p, facing, .3F + d * .27F, .1F + d * .012F, i % 3 == 1 ? BELL : tone(.4F * d / length), (float) Math.exp(-since * .2F) * near(c, p), (float) Math.exp(-since * .13F));
        }
        burst(c, base.add(0, h * .5 + 1, 0), age - 1.5F, 3.6F, a.seed());
        dust(c, mouth, facing, Math.min(length, age * 3.2F), age, 3.2F, a.seed(), 1, 1.6F);
    }
    /** Dead Air, a second of it at a time (the second's in the seed); less than nothing is everything it kept, coming out at once. */
    static void deadAir(Canvas c, Active a, float t) {
        float r = a.scale(), clock = c.time() * .05F;
        if (a.seed() < 0) {
            for (int i = 0; i < 4; i++) { float k = out((t - i * 1.5F) / 14); if (k > 0) hoop(c, a.origin().add(0, .1 + .7 * i, 0), UP, r * (.15F + 1.05F * k), .16F, i % 2 == 0 ? BELL : ROSE, 1 - k); }
            crack(c, a.origin().add(0, 1, 0), UP, r * .5F, t, 14, 16, 77);
            return;
        }
        hush(c, a.origin(), a.seed() == 0 ? t : t + 8, r, clock, a.seed() >= SonicUltimates.DeadAir.TICKS / 20 - 1 ? 24 : 1000);
    }
    /** A shot that's come into it: a slate hoop, shutting. */
    static void hushed(Canvas c, Active a, float t) {
        float k = smooth(0, 10, t);
        if (!c.glow()) for (int i = 0; i < 2; i++) hoop(c, a.origin(), i == 0 ? UP : new Vec3(1, .4, 0), .5F * (1 - k) + .04F, .06F, i == 0 ? SLATE : SLATE_EDGE, 1 - k);
    }
    /** The Anthem, a second at a time: six strings standing round the singer in a ring, one plucked after another, and hoops going out over everyone. */
    static void anthem(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        int second = a.seed();
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (second >= SonicUltimates.Anthem.TICKS / 20 - 1 ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1)), clock = c.time(), r = Math.min(3.4F, a.scale() * .3F), turn = clock * .02F;
        for (int i = 0; i < 6; i++) {
            float g = turn + i * TWO_PI / 6, plucked = frac(clock / 24 - i / 6F);
            Vec3 p = feet.add(cos(g) * r, 1.3 + .12 * sin(clock * .1F + i), sin(g) * r);
            string(c, p, 1.7F, .2F, plucked, clock, i % 2 == 0 ? mix(BLUE, BELL, .35F) : ROSE, f, i);
            hoop(c, feet.add(cos(g) * r, .06, sin(g) * r), UP, .2F + .7F * out(plucked * 2), .06F, BELL, f * (1 - clamp(plucked * 2, 0, 1)));
        }
        if (second % 2 == 0) for (int i = 0; i < 3; i++) { float k = out((t - i * 3) / 17); if (k > 0) hoop(c, feet.add(0, .1 + .55 * i, 0), UP, .5F + a.scale() * k, .13F, i == 1 ? BELL : ROSE, f * (1 - k)); }
    }

    // ------------------------------------------------------------------ With somebody else (combo)
    /**
     * Glass Choir, the singer's half: a hum; note after note leaves the mouth for the glazed foe, and each rings the glaze a bit higher up; and
     * then the Cry, that gets there on the blow. Origin the foe's feet, target the other one's, scale how tall it is, seed its id; the beats are
     * {@link GlassChoir}'s.
     */
    static void shatterNotes(Canvas c, Active a, float t) {
        Entity singer = a.bound(c), foe = c.level.getEntity(a.seed());
        Vec3 feet = foe != null ? PowerCombos.feet(foe, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F, f = fade(t, a.piece().ticks, 1, 8);
        int cryAt = GlassChoir.CRY, land = GlassChoir.LAND, seed = a.seed() * 29 + 1;
        Player p = singer instanceof Player pl ? pl : null;
        Vec3 from = p != null ? mouth(c, p) : a.target().add(0, 1.5, 0), chest = feet.add(0, h * .6, 0), dir = chest.subtract(from);
        dir = dir.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : dir.normalize();
        float rx = width * .72F + .2F;
        if (p != null) humming(c, p, t, f * smooth(0, 5, t) * (1 - smooth(cryAt - 1, cryAt + 2, t)));
        for (int i = 0; i < GlassChoir.NOTES; i++) {
            int leave = GlassChoir.noteAt(i), rings = GlassChoir.ringsAt(i);
            float[] col = tone(1 - i / (float) GlassChoir.NOTES);
            if (t >= leave && t < rings + 1) {
                float u = smooth(leave, rings, t), gone = f * (1 - smooth(rings, rings + 1, t));
                Vec3 head = from.lerp(chest, u).add(0, sin(u * PI) * .35, 0);
                string(c, head, .5F + .06F * i, .1F, 0, t, col, gone * near(c, head), i);
                for (int k = 0; k < 3; k++) { Vec3 q = from.lerp(chest, Math.max(0, u - k * .12F)).add(0, sin(Math.max(0, u - k * .12F) * PI) * .35, 0); hoop(c, q, dir, .3F - .06F * k, .06F, col, gone * (1 - .3F * k) * near(c, q)); }
                mouthful(c, from, dir, t - leave, .5F + .1F * i);
            }
            if (t >= rings && t < rings + 10) {
                float since = t - rings, k = out(since / 9);
                hoop(c, chest.subtract(dir.scale(rx)), dir, .2F + k * (.8F + .2F * i), .07F, col, (1 - k) * f);
                hoop(c, feet.add(0, h * (.2F + .18F * i), 0), UP, rx + .1F + k * .6F, .07F, BELL, (1 - k) * f);
                crack(c, chest.subtract(dir.scale(rx)), dir, .4F + .1F * i, since, 7, 5 + i, seed + i);
            }
        }
        float start = Math.max(cryAt, land - (float) from.distanceTo(chest) / CRY_SPEED);
        if (t >= start && t < land + 12) cry(c, null, from, chest, t - start, 1.1F, seed, land + 12 - start);
        burst(c, chest, t - land, 2.6F + width, seed);
    }
    /**
     * Echo Chamber, the singer's half: a hum while the dome goes up; the Cry, in at the door; and then it runs round and round the inside of the
     * walls, hoop after hoop, one row the first lap and another each lap after, until it all comes out. Origin the ground, target the singer's
     * own feet, scale the foe's height off the ground, seed its id; the shape and the beats are {@link EchoChamber}'s.
     */
    static void echoCry(Canvas c, Active a, float t) {
        Vec3 ground = a.origin();
        float tall = Math.max(.6F, a.scale()), r = EchoChamber.across(tall), h = EchoChamber.high(tall), door = EchoChamber.door(ground, a.target()), f = fade(t, a.piece().ticks, 1, 8);
        int cryAt = EchoChamber.CRY, enter = EchoChamber.ENTER, land = EchoChamber.LAND, seed = a.seed() * 31 + 3;
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        Vec3 from = p != null ? mouth(c, p) : a.target().add(0, 1.5, 0), gate = EchoChamber.on(ground, tall, door, HALF_PI * (1 - EchoChamber.DOOR_TOP * .5F));
        if (p != null) humming(c, p, t, f * smooth(0, 5, t) * (1 - smooth(cryAt - 1, cryAt + 2, t)));
        if (t >= cryAt && t < enter + 6) cry(c, null, from, gate, t - cryAt, .9F, seed, enter + 6 - cryAt);
        if (t >= enter && t < land) {
            float laps = EchoChamber.laps(t);
            int lap = Math.min(EchoChamber.LAPS - 1, (int) laps), rows = lap + 1;
            for (int j = 0; j < rows; j++) {
                float phi = (float) Math.acos(rows == 1 ? .45F : .2F + .55F * j / (rows - 1)), head = door + TWO_PI * laps - j * .5F;
                for (int i = 0; i < 5; i++) {
                    Vec3 at = inside(ground, tall, head - i * (.26F + .03F * lap), phi), along = inside(ground, tall, head - i * (.26F + .03F * lap) + .05F, phi).subtract(at);
                    hoop(c, at, along.lengthSqr() < 1e-8 ? UP : along, (.24F + .1F * lap) * (1 - .1F * i), .06F + .015F * lap, i == 0 ? BELL : tone(.12F * i + .1F * j), f * (1 - .18F * i));
                }
            }
            float k = out((t - EchoChamber.lapAt(lap)) / 7), round = r * sqrt(1 - .45F * .45F) * .96F;
            hoop(c, ground.add(0, h * .45, 0), UP, round + k * .5F, .1F, lap % 2 == 0 ? ROSE : BELL, (1 - k) * f);
        }
        burst(c, ground.add(0, h * .45, 0), t - land, 2.2F + r, seed);
    }
    /**
     * War Horn, the singer's half: the Cry down it, a hoop as wide as each ring it comes to and louder every time, and out of the last as wide as
     * the foe is. Origin the foe's feet, target the singer's, scale how tall the foe is; the line and the beats are {@link WarHorn}'s.
     */
    static void hornCry(Canvas c, Active a, float t) {
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        float tall = Math.max(.6F, a.scale()), f = fade(t, a.piece().ticks, 1, 8);
        int cryAt = WarHorn.CRY, land = WarHorn.LAND, rings = WarHorn.RINGS, seed = a.seed() * 29 + 5;
        Vec3 base = WarHorn.from(a.target()), to = WarHorn.to(a.origin(), tall), from = p != null ? mouth(c, p) : base, dir = to.subtract(base).normalize();
        if (p != null) humming(c, p, t, f * smooth(0, 5, t) * (1 - smooth(cryAt - 1, cryAt + 2, t)));
        if (t < cryAt) return;
        Vec3[] at = new Vec3[rings + 2];
        float[] when = new float[rings + 2], wide = new float[rings + 2];
        at[0] = from; when[0] = cryAt; wide[0] = .15F;
        for (int i = 0; i < rings; i++) { at[i + 1] = WarHorn.ring(base, to, i); when[i + 1] = WarHorn.passes(i); wide[i + 1] = WarHorn.radius(i) * 1.15F; }
        at[rings + 1] = to; when[rings + 1] = land; wide[rings + 1] = Math.max(1.4F, Math.min(tall * .5F, 2.6F) + .6F);
        int leg = 0;
        while (leg < rings && t >= when[leg + 1]) leg++;
        float u = clamp((t - when[leg]) / Math.max(1, when[leg + 1] - when[leg]), 0, 1), radius = wide[leg] + (wide[leg + 1] - wide[leg]) * u;
        if (t < land) {
            mouthful(c, from, dir, t - cryAt, .8F);
            for (int j = 0; j < (leg >= rings ? 4 : 2); j++) wave(c, at[leg].lerp(at[leg + 1], u).subtract(dir.scale(j * .6)), dir, radius * (1 - j * .1F), .1F, j % 2 == 0 ? BELL : ROSE, f * (.95F - j * .2F), f * .6F);
        }
        for (int i = 0; i < rings; i++) {
            float since = t - WarHorn.passes(i), flare = (float) Math.exp(-since * .3F);
            if (since >= 0) hoop(c, at[i + 1], dir, wide[i + 1] * (1 + .4F * (1 - flare)), .09F, tone(i / (float) rings * .5F), f * flare);
        }
        if (t >= land) { lands(c, to, dir, t - land, 1.3F + wide[rings + 1] * .5F, seed, f); burst(c, to, t - land, 2.2F + wide[rings + 1] * .5F, seed); }
    }
}
