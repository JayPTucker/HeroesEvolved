package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.SonicDazeClient;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combo.EchoChamber;
import com.jayptucker.heroesevolved.combo.WarHorn;
import com.jayptucker.heroesevolved.sonic.SonicGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Sound as Emma Coolidge sees it and as Black Canary throws it, for every Sonic Resonance move. One shape language:
 * <ul>
 *   <li>{@link #shock}: the voice as force, a shock front. A cup of air bent by the pressure ({@link Refraction}: what
 *   is behind it really warps) leaning the way it travels, its leading edge white-hot, and Emma's five colours split
 *   off behind it the way a prism parts light. Its light flashes and fades fast; the bent air rings on after it;</li>
 *   <li>{@link #front}: a gentler wavefront, a ring whose edge ripples with compression, for the quiet and musical moves;</li>
 *   <li>{@link #trace}: a waveform drawn along a line, fading where it passes the camera;</li>
 *   <li>{@link #staff}: the five lines of a stave bent round an arc;</li>
 *   <li>{@link #glyph}: a note head with its stem.</li>
 * </ul>
 * The loud moves throw the world about as they go: ground dust torn up and streamed along under the cry ({@link #dust}),
 * the air at the mouth flashing as the voice leaves it ({@link #mouthFlash}), and a burst of bent air, light and chips
 * where it lands ({@link #impact}). Whoever it hits jolts, reels and has a halo of sound shivering round the head while
 * their ears ring ({@link #drawLive}, {@code client/SonicDazeClient}).
 * <p>
 * The palette is chromesthesia, not neon: rose, amber, mint, azure and violet blended along each sound by
 * {@link #tone}, with a warm white core, and a pale cool white for squeezed air where it can't be bent. Silence (Quiet
 * Zone, Silence Dome) is the same shapes inverted: dull slate rings that close inward instead of opening.
 */
final class SonicArt {
    private static final float[][] TONES = {rgb(0xFF6F91), rgb(0xFFB547), rgb(0x7BE6C4), rgb(0x5DA8FF), rgb(0xA97CFF)};
    private static final float[] CORE = rgb(0xFFF8EE), HUSH = rgb(0x2B2A3D), HUSH_EDGE = rgb(0x8C8AA8), GOLD = rgb(0xFFD27A);
    /** Squeezed air: a faint haze where the shock front is, strongest when nothing can be bent. And grey dust. */
    private static final float[] AIR = rgb(0xDCE8F4), DUST = rgb(0xA8A090);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** How fast a tapped Cry's head travels, in blocks a tick; a Crescendo's, and a Shriek's. */
    private static final float CRY_SPEED = 6, CRESCENDO_SPEED = 4.5F, SHRIEK_SPEED = 14;

    private SonicArt() {}

    /** A colour along the five tones, blended; {@code k} wraps. */
    static float[] tone(float k) {
        float f = (k - (float) Math.floor(k)) * 5;
        int i = (int) f;
        return mix(TONES[i % 5], TONES[(i + 1) % 5], f - i);
    }

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin(), end = a.target();
        Entity bound = a.bound(c);
        Player owner = bound instanceof Player p ? p : null;
        float clock = (c.tick() % 2400 + c.tickPartial()) / 20F;
        float life = a.piece().ticks;
        float size = a.scale();
        switch (a.piece()) {
            case SONIC_CRY -> cry(c, owner, at, end, t, size, a.seed(), life);
            case SONIC_SCREAM -> {
                // Re-sent every two ticks: only the newest copy draws, so the torrent never doubles up.
                if (bound != null && SetPieceClient.boundTo(Piece.SONIC_SCREAM, bound.getId()) != a) return;
                scream(c, owner, at, end, t, clock, life);
            }
            case SONIC_NOTE -> note(c, at, t, size, clock);
            case SONIC_NOTE_BURST -> noteBurst(c, at, t, size, a.seed());
            case SONIC_WALL -> {
                if (bound != null && SetPieceClient.superseded(a, Piece.SONIC_WALL_PUSH, c.level.getGameTime())) return;
                stave(c, at, end.subtract(at).normalize(), size, clock, fade(t, life, 2, 2), 0);
            }
            case SONIC_WALL_PUSH -> {
                Vec3 normal = end.subtract(at).normalize();
                Vec3 center = SonicGeometry.pushed(at, normal, t);
                float alpha = fade(t, life, 0.5F, 3);
                stave(c, center, normal, size, clock * 2, alpha, smooth(0, 3, t) * 0.35F);
                for (int i = 1; i <= 3; i++) {
                    Vec3 behind = center.subtract(normal.scale(i * 0.9));
                    front(c, behind, normal, size * (0.95F - i * 0.12F), 0.05F, clock + i * 0.13F, alpha * (0.55F - i * 0.12F), 0.04F, clock * 6);
                }
                // The wall of air itself, bent like the front of a wave as it rolls.
                Vec3 side = new Vec3(-normal.z, 0, normal.x).normalize().scale(size);
                Refraction.streak(c, center.subtract(side), center.add(side), 1.7F, 1.7F, 0.8F, 0.6F, 0.4F, alpha * 0.8F);
            }
            case SONIC_VAULT -> vault(c, owner, at, end, t, a.seed());
            case SONIC_DIVE -> {
                Vec3 feet = owner == null ? at : owner.getPosition(c.partial);
                float alpha = fade(t, life, 1, 2) * 0.7F;
                for (int i = 0; i < 4; i++) {
                    float k = frac(clock * 2.5F + i / 4F);
                    Vec3 below = feet.add(0, -0.3 - k * 2.4, 0);
                    front(c, below, UP, 0.45F + k * 1.1F, 0.06F, clock + i * 0.2F, alpha * (1 - k), 0.05F, clock * 8);
                    // The scream down drives a cone of bent air ahead of the fall.
                    Refraction.band(c, below, new Vec3(0, -1, 0), 0.3F + k * 0.8F, 0.45F + k * 1.1F, 0.5F, 0.85F, 0.6F, 0.4F, alpha * (1 - k));
                }
                if (c.glow()) for (int i = 0; i < 3; i++) {
                    float ang = i * TWO_PI / 3 + clock * 3;
                    Vec3 base = feet.add(cos(ang) * 0.45, 0.2, sin(ang) * 0.45);
                    trace(c, base, base.add(0, 2.6, 0), 0.08F, 0.02F, 3, clock * 20, 0.04F, clock + i * 0.3F, alpha * 0.8F, null);
                }
            }
            case SONIC_LANDING -> landing(c, at, t, size, life, a.seed());
            case SONIC_GATHER -> gather(c, owner == null ? at : owner.getPosition(c.partial), t, size, clock, life);
            case SONIC_CRESCENDO -> crescendo(c, owner, at, end, t, size, a.seed(), life);
            case SONIC_SHRIEK -> shriek(c, owner, at, end, t, clock, a.seed(), life);
            case SONIC_RING -> {
                if (bound == null) return;
                Vec3 mid = bound.getPosition(c.partial).add(0, bound.getBbHeight() * 0.55, 0);
                float alpha = fade(t, life, 2, 2) * 0.75F, r = Math.max(0.45F, size * 0.75F);
                float shiver = sin(clock * 55) * 0.04F;
                for (int i = 0; i < 2; i++) {
                    float tilt = 0.5F + i * 0.6F, spin = clock * (2.4F + i) + i * PI;
                    Vec3 axis = new Vec3(sin(tilt) * cos(spin), cos(tilt), sin(tilt) * sin(spin));
                    front(c, mid, axis, r + shiver, 0.035F, 0.2F + i * 0.1F, alpha, 0.03F, clock * 30);
                }
                // The air round a ringing body shimmers like a struck bell's.
                Refraction.halo(c, mid, r * 1.1F + shiver * 2, 0.18F, 0.45F, 0.5F, 0.2F, alpha * 0.8F);
                if (c.glow()) c.glow(mid, 0.3F, TONES[1], alpha * 0.35F);
            }
            case SONIC_SHATTER -> shatter(c, owner, at, end, t, size, a.seed());
            case SONIC_DISSONANCE -> dissonance(c, owner == null ? at : owner.getPosition(c.partial), t, size, life);
            case SONIC_ECHO -> echo(c, at, t, size, life);
            case SONIC_GUARD -> {
                float alpha = fade(t, life, 2, 2);
                for (int i = 0; i < 6; i++) {
                    float lat = (i + 0.5F) / 6 * HALF_PI, y = size * sin(lat) * 0.8F, r = size * cos(lat);
                    float ripple = 0.025F * sin(clock * 4 + i);
                    front(c, at.add(0, y + 0.05, 0), UP, r, 0.045F, clock * 0.4F + i * 0.08F, alpha * (0.42F - i * 0.04F), ripple, clock * 5 + i);
                }
                if (c.soft()) c.disc(at.add(0, 0.04, 0), UP, size, TONES[3], 0.05F * alpha, 0);
            }
            case SONIC_QUIET -> hush(c, at, t, size, clock, life);
            case SONIC_SUPERSONIC -> supersonic(c, owner, at, end, t, clock, a.seed(), life);
            case SONIC_SLAPBACK -> slapback(c, owner, at, end, t, size, a.seed(), life);
            case SONIC_COUNTERPOINT -> {
                // Re-sent every ten ticks: only the newest copy draws, and none once the note has answered.
                if (bound == null || SetPieceClient.boundTo(Piece.SONIC_COUNTERPOINT, bound.getId()) != a
                        || SetPieceClient.superseded(a, Piece.SONIC_COUNTER_ANSWER, c.level.getGameTime())) return;
                counterpoint(c, bound, t, size, clock, life);
            }
            case SONIC_COUNTER_ANSWER -> counterAnswer(c, at, end, t, clock, a.seed(), life);
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // The moves
    // ------------------------------------------------------------------

    /**
     * The Cry, Black Canary's: the air at her mouth flashes, then a train of shock fronts tears down a narrow cone at six
     * blocks a tick, each white-hot as the head of the cry passes it and splitting into colour behind, the air it bends
     * still rippling for a second after the light has gone. A white line of squeezed air runs down the middle with two
     * waveforms braided round it, dust is torn off the ground underneath and streamed along, and where it lands it
     * bursts: bent air, a flash, a ring on the struck face and chips flung back.
     */
    private static void cry(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float size, int seed, float life) {
        Vec3 from = owner != null && t < 3 ? mouth(c, owner) : at;
        float length = (float) from.distanceTo(end), reach = Math.min(length, t * CRY_SPEED);
        float all = fade(t, life, 0.3F, 8);
        Vec3 dir = end.subtract(from).normalize();
        // Drawn nearly as wide as the cone it hits (a quarter-turn each side), so it shows round her from behind.
        float slope = size > 1.2F ? 0.21F : 0.17F;
        mouthFlash(c, from, dir, t, size);
        for (float d = 0.7F; d < reach; d += 1.05F) {
            Vec3 p = from.add(dir.scale(d));
            float since = t - d / CRY_SPEED;
            float light = (float) Math.exp(-since * 0.32F) * all * near(c, p) * smooth(0.4F, 1.6F, d);
            float air = (float) Math.exp(-since * 0.16F) * all * smooth(0.4F, 2.2F, d);
            float radius = (0.28F + d * slope) * size * (1 + 0.18F * Math.min(since, 4) / 4);
            shock(c, p, dir, radius, d * 0.045F + t * 0.02F, light, air, 0.035F, d * 2 + t * 3);
        }
        Vec3 tip = from.add(dir.scale(reach));
        float braid = fade(t, life, 0.3F, 10) * 0.8F;
        trace(c, from, tip, 0.06F, 0.18F + reach * slope * size * 0.35F, reach / 1.5F, t * 4, 0.05F * size, 0.1F, braid, null);
        trace(c, from, tip, 0.06F, 0.18F + reach * slope * size * 0.35F, reach / 1.5F, t * 4 + PI, 0.05F * size, 0.6F, braid, null);
        core(c, from, tip, 0.025F * size, 0.07F * size, braid * (float) Math.exp(-Math.max(0, t - length / CRY_SPEED) * 0.4F));
        Refraction.streak(c, from, tip, 0.12F * size, (0.2F + reach * slope * 0.6F) * size, 0.6F, 0.5F, 0.3F, all * 0.6F);
        dust(c, from, dir, reach, t, CRY_SPEED, seed, size * 0.9F, 0.4F + length * slope * 0.6F);
        if (reach >= length - 0.1F) impact(c, end, dir, t - length / CRY_SPEED, size, seed, all);
    }

    /**
     * The held scream: a torrent. Shock fronts stream out of her mouth one after another, white at their heads, the
     * air between them bent and shaking; speed lines rush along the cone, three waveforms crowd and shake round a white
     * core, a river of dust is dragged along the ground, and where it lands the air keeps bursting. It follows her
     * look every frame and is drawn from one copy at a time (it is re-sent every two ticks), its flow kept on the game
     * clock so the copies hand over without a seam.
     */
    private static void scream(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float clock, float life) {
        Vec3 from = owner != null ? mouth(c, owner) : at;
        if (owner != null) end = from.add(owner.getViewVector(c.partial).scale(end.distanceTo(at)));
        float length = (float) from.distanceTo(end), alpha = clamp((life - t) / 2.5F, 0, 1);
        Vec3 dir = end.subtract(from).normalize();
        float shake = sin(clock * 47) * 0.03F;
        // Fronts every 1.2 blocks, flowing out at 24 blocks a second.
        float flow = frac(clock * 20) * 1.2F;
        for (float d = 0.6F + flow; d < length; d += 1.2F) {
            Vec3 p = from.add(dir.scale(d));
            float far = clamp(1 - d / length, 0.2F, 1);
            float radius = 0.24F + d * 0.14F + shake;
            shock(c, p, dir, radius, d * 0.05F + clock * 0.3F, alpha * 0.55F * far * near(c, p) * smooth(0.6F, 2, d),
                    alpha * 0.8F * far * smooth(0.6F, 2.2F, d), 0.07F, clock * 40 + d);
        }
        for (int i = 0; i < 3; i++)
            trace(c, from, end, 0.05F, 0.14F + length * 0.04F, length / 1.0F, clock * 45 + i * TWO_PI / 3, 0.04F,
                    clock * 0.2F + i * 0.33F, alpha * 0.55F, null);
        core(c, from, end, 0.02F, 0.06F + length * 0.004F, alpha * 0.55F);
        Refraction.streak(c, from, end, 0.12F, 0.2F + length * 0.09F, 0.7F, 0.55F, 0.35F, alpha * 0.7F);
        speedLines(c, from, dir, length, clock, 0.13F, alpha);
        dustRiver(c, from, dir, length, clock, 0.8F * alpha, 0.5F + length * 0.07F);
        // Where it strikes something solid, the air keeps bursting there.
        if (solidAt(c, end.add(dir.scale(0.3)))) {
            float splash = frac(clock * 6.5F);
            impact(c, end, dir, splash * 6, 0.7F, (int) (clock * 6.5F), alpha * 0.5F);
        }
    }

    /** A Resonant Note playing: a note head that bobs to the phrase, a turning stave and a front on every beat. */
    private static void note(Canvas c, Vec3 at, float t, float size, float clock) {
        boolean harmonic = size >= SonicGeometry.HARMONIC_FLAG;
        float fed = harmonic ? size - SonicGeometry.HARMONIC_FLAG : size;
        float alpha = fade(t, 12, 2, 2);
        Vec3 head = at.add(0, sin(clock * PI * 2) * 0.08, 0);
        glyph(c, head, 0.2F * fed, harmonic ? GOLD : tone(clock * 0.2F), alpha, true);
        float turn = clock * 1.4F;
        staff(c, at.add(0, -0.25, 0), 0.75F * fed, turn, turn + PI * 1.4F, clock * 0.2F, alpha * 0.7F);
        float beat = frac(clock * 2);
        front(c, at, UP, 0.3F + beat * 2.6F * fed, 0.05F, clock * 0.2F + 0.4F, alpha * 0.55F * (1 - beat), 0.05F, clock * 6);
        if (!minimal()) front(c, at, new Vec3(0.4, 0.2, 1), 0.3F + beat * 1.8F * fed, 0.035F, clock * 0.2F + 0.7F,
                alpha * 0.35F * (1 - beat), 0.04F, clock * 4);
        if (harmonic && c.glow()) c.glow(at, 0.55F, GOLD, 0.25F * alpha);
    }

    /** The Note breaks: fronts on three planes snap open, its notes flung out; a harmonic adds a gold chord. */
    private static void noteBurst(Canvas c, Vec3 at, float t, float size, int seed) {
        boolean harmonic = size >= SonicGeometry.HARMONIC_FLAG;
        float r = harmonic ? size - SonicGeometry.HARMONIC_FLAG : size;
        // A sphere drawn as level rings (an upright ring seen edge-on reads as a laser line).
        float[] lat = {-0.5F, 0, 0.5F};
        for (int i = 0; i < 4; i++) {
            float p = clamp((t - i * 1.6F) / 10, 0, 1), open = 1 - (1 - p) * (1 - p) * (1 - p);
            float alpha = (1 - p) * (0.85F - i * 0.12F), rr = r * open * (0.6F + i * 0.13F);
            for (int k = 0; k < 3; k++)
                front(c, at.add(0, lat[k] * rr, 0), UP, rr * (k == 1 ? 1 : 0.87F), 0.07F, i * 0.18F + k * 0.25F, alpha, 0.03F, t * 2 + k);
            // A sphere of bent air swelling out with each shell.
            Refraction.halo(c, at, rr, 0.25F + rr * 0.12F, 0.8F, 0.7F, 0.4F, alpha);
        }
        if (harmonic) for (int i = 0; i < 3; i++) {
            float p = clamp((t - 2 - i * 2) / 14, 0, 1);
            front(c, at.add(0, 0.1, 0), UP, r * (0.3F + 0.9F * p), 0.09F, 0.2F, (1 - p) * 0.7F, 0, 0);
            if (c.glow()) c.ring(at.add(0, 0.1, 0), UP, r * (0.3F + 0.9F * p), 0.025F, 0, TWO_PI, GOLD, (1 - p) * 0.8F);
        }
        int flung = minimal() ? 4 : 9;
        for (int i = 0; i < flung; i++) {
            float yaw = hash(seed, i) * TWO_PI, pitch = (hash(seed, i + 40) - 0.3F) * 1.3F;
            Vec3 dir = new Vec3(cos(yaw) * cos(pitch), sin(pitch), sin(yaw) * cos(pitch));
            float p = clamp(t / 18, 0, 1), go = 1 - (1 - p) * (1 - p);
            glyph(c, at.add(dir.scale(r * 0.95F * go)).add(0, -0.4 * p * p, 0), 0.16F, tone(hash(seed, i + 80)), 1 - p, i % 2 == 0);
        }
        if (c.glow() && t < 6) c.glow(at, 1.1F + r * 0.2F, harmonic ? GOLD : CORE, 0.6F * (1 - t / 6));
    }

    /** Sonic Vault: a short, hard cry down and back at the ground, which throws the singer the other way and blows the dust flat. */
    private static void vault(Canvas c, Player owner, Vec3 at, Vec3 end, float t, int seed) {
        Vec3 from = owner != null && t < 4 ? mouth(c, owner) : at.add(0, 1.4, 0);
        float alpha = fade(t, 16, 0.5F, 7);
        Vec3 dir = end.subtract(from).normalize();
        float length = (float) from.distanceTo(end), reach = Math.min(length, t * 5);
        mouthFlash(c, from, dir, t, 0.8F);
        for (float d = 0.5F; d < reach; d += 0.9F) {
            Vec3 p = from.add(dir.scale(d));
            float since = t - d / 5;
            shock(c, p, dir, 0.2F + d * 0.12F, d * 0.07F, alpha * (float) Math.exp(-since * 0.5F) * near(c, p), alpha * (float) Math.exp(-since * 0.2F),
                    0.06F, d * 3);
        }
        if (reach >= length - 0.1F) {
            float s = t - length / 5;
            groundShock(c, end, 2.8F, s, seed, alpha, 0.7F);
        }
    }

    /** A landing on a shockwave: a ring of bent air and light racing out across the ground, the dust blown out ahead of it. */
    private static void landing(Canvas c, Vec3 at, float t, float radius, float life, int seed) {
        Vec3 ground = at.add(0, 0.07, 0);
        for (int i = 0; i < 4; i++) {
            float p = clamp((t - i * 2) / 14, 0, 1), open = 1 - (1 - p) * (1 - p) * (1 - p);
            front(c, ground, UP, radius * open, 0.09F, 0.05F + i * 0.18F, (1 - p) * 0.6F, 0.06F, t * 2 + i);
        }
        groundShock(c, at, radius, t, seed, fade(t, life, 0, 8), 1);
        if (c.soft() && t < 10) c.disc(ground, UP, radius * 0.5F, TONES[3], 0.12F * (1 - t / 10), 0);
    }

    /**
     * Crescendo building: the air is drawn in. Fronts close on the chest from every side, rings of bent air shrink onto
     * her, dust on the ground round her feet is dragged inward, and a stave climbs round the body. The more is built,
     * the harder all of it pulls.
     */
    private static void gather(Canvas c, Vec3 feet, float t, float built, float clock, float life) {
        float alpha = fade(t, life, 1, 2) * 0.55F;
        Vec3 chest = feet.add(0, 1.2, 0);
        for (int i = 0; i < 3; i++) {
            float k = 1 - frac(clock * 1.2F + i / 3F);
            Vec3 axis = new Vec3(sin(i * 2.1F) * 0.3F, 1, cos(i * 2.1F) * 0.3F);
            float r = 0.4F + k * (1.2F + built * 0.8F);
            front(c, chest, axis, r, 0.06F, clock * 0.3F + i * 0.33F, alpha * (1 - k) * 1.4F, 0.015F + built * 0.02F, clock * 12);
            Refraction.band(c, chest, axis, r - 0.25F, r + 0.25F, 0, 0.5F + 0.4F * built, 0.6F, 0.3F, alpha * (1 - k) * 1.6F);
        }
        // A sphere of bent air shrinking onto her, faster as it builds.
        float squeeze = 1 - frac(clock * (0.8F + built * 1.6F));
        Refraction.halo(c, chest, 0.5F + squeeze * (2 + built * 1.5F), 0.3F, 0.4F + 0.5F * built, 0.6F, 0.3F, alpha * squeeze * 1.6F);
        // Dust on the ground round her, pulled in toward her feet.
        if (c.soft()) {
            Double floor = groundBelow(c, feet.add(0, 0.5, 0), 2);
            if (floor != null) {
                float[] tint = dustColour(c, feet);
                int billows = minimal() ? 3 : 7;
                for (int i = 0; i < billows; i++) {
                    float k = frac(clock * (0.5F + built * 0.6F) + i / (float) billows), ang = i * 2.39996F + clock * 0.3F;
                    float r = (1 - k) * (2.6F + built * 1.4F) + 0.4F;
                    Vec3 at = new Vec3(feet.x + cos(ang) * r, floor + 0.15 + k * 0.35, feet.z + sin(ang) * r);
                    float size = 0.25F + 0.3F * built;
                    c.cloud(at, size, size * 0.55F, size, i, ang + clock, alpha * sin(k * PI) * (0.4F + 0.6F * built), Shades.smoke(c, tint, 0));
                }
            }
        }
        float turn = clock * (1 + built * 3);
        staff(c, feet.add(0, 0.2 + built * 1.3, 0), 1.0F + built * 0.25F, turn, turn + PI * (0.8F + built), clock * 0.15F, alpha * 1.3F);
        if (c.glow()) c.glow(chest, 0.25F + built * 0.45F, CORE, alpha * (0.4F + built * 0.6F));
    }

    /**
     * Crescendo: everything she built, in one wave. A ring of bent air bursts off her and the ground at her feet, then a
     * wide cone of shock fronts rolls out at 4.5 blocks a tick, packed close and huge, every colour split off their
     * white edges, four waveforms spiralling round them; dust is torn up in a fan across the ground, and where it ends
     * the air bursts in a sphere.
     */
    private static void crescendo(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float size, int seed, float life) {
        Vec3 from = owner != null && t < 3 ? mouth(c, owner) : at;
        float length = (float) from.distanceTo(end), reach = Math.min(length, t * CRESCENDO_SPEED);
        float alpha = fade(t, life, 0.5F, 14);
        Vec3 dir = end.subtract(from).normalize();
        Vec3[] b = basis(dir);
        float slope = 0.2F + 0.06F * size;
        mouthFlash(c, from, dir, t, 1.4F + 0.3F * size);
        // The blast off her own body: a sphere of bent air and a ring across the ground at her feet.
        float burst = smooth(0, 10, t);
        Refraction.halo(c, from, 0.5F + burst * (3 + size), 0.6F + burst, 0.9F, 0.8F, 0.5F, (1 - burst) * alpha);
        if (owner != null) groundShock(c, owner.getPosition(c.partial), 3 + size * 1.5F, t, seed + 7, alpha * 0.8F, 0.8F);
        for (float d = 0.8F; d < reach; d += 1.0F) {
            Vec3 p = from.add(dir.scale(d));
            float since = t - d / CRESCENDO_SPEED;
            float light = (float) Math.exp(-since * 0.35F) * alpha * near(c, p);
            float air = (float) Math.exp(-since * 0.12F) * alpha;
            shock(c, p, dir, 0.3F + d * slope, d * 0.06F + t * 0.01F, light, air, 0.07F, d * 1.5F + t * 2);
        }
        int strands = minimal() ? 2 : 4;
        for (int s = 0; s < strands; s++) {
            Vec3[] spiral = new Vec3[40];
            float[] w = new float[40], al = new float[40];
            for (int i = 0; i < 40; i++) {
                float d = reach * i / 39, ang = s * TWO_PI / strands + d * 0.5F - t * 0.4F, r = 0.2F + d * slope * 0.8F;
                spiral[i] = from.add(dir.scale(d)).add(b[0].scale(cos(ang) * r)).add(b[1].scale(sin(ang) * r));
                w[i] = 0.05F + d * 0.004F;
                al[i] = alpha * 0.7F * near(c, spiral[i]);
            }
            if (c.glow()) c.ribbon(spiral, w, tone(s / (float) strands + t * 0.01F), al);
        }
        core(c, from, from.add(dir.scale(reach)), 0.04F, 0.12F + reach * 0.01F, alpha * 0.8F * (float) Math.exp(-Math.max(0, t - length / CRESCENDO_SPEED) * 0.3F));
        dust(c, from, dir, reach, t, CRESCENDO_SPEED, seed, 1.6F + size * 0.3F, 1.5F + length * slope * 0.5F);
        if (reach >= length - 0.1F) impact(c, end, dir, t - length / CRESCENDO_SPEED, 1.5F + length * slope * 0.3F, seed, alpha);
    }

    /**
     * Focused Shriek: one needle of sound, fine and fast: a white-hot lance with a tight spectrum corkscrewing round it,
     * a thin seam of hard-bent air, small sharp fronts ticking along it. It rings its target like a struck bell: rings of
     * light and of bent air pulse on the body.
     */
    private static void shriek(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float clock, int seed, float life) {
        Vec3 from = owner != null && t < 3 ? mouth(c, owner) : at;
        float length = (float) from.distanceTo(end), reach = Math.min(length, t * SHRIEK_SPEED);
        float alpha = fade(t, life, 0.5F, 7);
        Vec3 dir = end.subtract(from).normalize();
        Vec3 tip = from.add(dir.scale(reach));
        mouthFlash(c, from, dir, t, 0.6F);
        trace(c, from, tip, 0.02F, 0.05F, reach * 2.2F, t * 6, 0.03F, 0.05F, alpha, null);
        trace(c, from, tip, 0.02F, 0.05F, reach * 2.2F, t * 6 + PI, 0.025F, 0.55F, alpha * 0.8F, null);
        core(c, from, tip, 0.015F, 0.035F, alpha);
        Refraction.streak(c, from, tip, 0.06F, 0.12F, 1, 0.9F, 0.5F, alpha);
        for (float d = 1; d < reach; d += 0.8F) {
            Vec3 p = from.add(dir.scale(d));
            shock(c, p, dir, 0.1F, d * 0.03F, alpha * 0.6F * near(c, p), 0, 0, 0);
        }
        if (reach >= length - 0.1F) {
            float s = t - length / SHRIEK_SPEED, hit = clamp(s / 8, 0, 1);
            for (int i = 0; i < 2; i++)
                front(c, end, i == 0 ? dir : UP, 0.3F + 1.2F * hit, 0.05F, 0.2F + i * 0.1F, alpha * (1 - hit), 0.1F, clock * 30);
            // The bell: three rings of bent air pulsing out of the body.
            for (int i = 0; i < 3; i++) {
                float k = clamp((s - i * 2.5F) / 6, 0, 1);
                Refraction.halo(c, end, 0.3F + 1.4F * k, 0.2F, 0.9F, 0.9F, 0.5F, alpha * (1 - k) * (k > 0 ? 1 : 0));
            }
            impact(c, end, dir, s, 0.55F, seed, alpha);
        }
    }

    /** Shatter Note: a finger-snap of sound flicks out, finds the frequency, and the point cracks like glass. */
    private static void shatter(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float half, int seed) {
        Vec3 from = owner != null && t < 3 ? SonicGeometry.hand(owner, c.partial, 0.6) : at;
        float travel = clamp(t / 3, 0, 1);
        float alpha = fade(t, 20, 0.5F, 8);
        if (travel < 1) trace(c, from, from.lerp(end, travel), 0.02F, 0.08F, (float) from.distanceTo(end) * travel, t * 4, 0.035F, 0.55F, alpha, null);
        float s = t - 3;
        if (s < 0) return;
        float open = 1 - (float) Math.pow(1 - clamp(s / 8, 0, 1), 3);
        float r = (half + 0.8F) * open, fadeOut = 1 - clamp(s / 15, 0, 1);
        front(c, end, UP, r, 0.06F, 0.45F, alpha * fadeOut, 0.12F, s);
        Refraction.halo(c, end, r, 0.3F, 0.9F, 1, 0.4F, alpha * fadeOut);
        front(c, end, new Vec3(1, 0, 0), r * 0.85F, 0.05F, 0.55F, alpha * fadeOut, 0.12F, s + 1);
        front(c, end, new Vec3(0, 0, 1), r * 0.85F, 0.05F, 0.65F, alpha * fadeOut, 0.12F, s + 2);
        if (c.glow()) {
            int flecks = minimal() ? 5 : 12;
            for (int i = 0; i < flecks; i++) {
                float yaw = hash(seed, i) * TWO_PI, pitch = (hash(seed, i + 20) - 0.5F) * PI;
                Vec3 d = new Vec3(cos(yaw) * cos(pitch), sin(pitch), sin(yaw) * cos(pitch));
                Vec3 p0 = end.add(d.scale(r * 0.6F)), p1 = end.add(d.scale(r * 0.6F + 0.35F));
                c.line(p0, p1, 0.03F, i % 3 == 0 ? CORE : TONES[2], alpha * fadeOut, 0);
            }
            if (s < 4) c.glow(end, 0.7F, CORE, alpha * (1 - s / 4));
        }
    }

    /** Dissonant Wave: two sets of fronts from slightly different centres, clashing colours, jagged and beating. */
    private static void dissonance(Canvas c, Vec3 feet, float t, float radius, float life) {
        float alpha = fade(t, life, 0.5F, 8);
        Vec3 low = feet.add(0, 0.3, 0);
        for (int set = 0; set < 2; set++) {
            Vec3 center = low.add(set == 0 ? 0.35 : -0.35, set * 0.2, 0);
            for (int i = 0; i < 3; i++) {
                float p = clamp((t - i * 2.2F - set) / 12, 0, 1), open = 1 - (1 - p) * (1 - p);
                front(c, center, UP, radius * open, 0.07F, set == 0 ? 0.02F : 0.6F, alpha * (1 - p) * 0.75F,
                        0.12F + 0.05F * sin(t * 3), t * (set == 0 ? 4 : -4));
                // Two sets of bent air crossing: the colours tear further apart where they clash.
                Refraction.band(c, center.add(0, 0.6, 0), UP, radius * open - 0.35F, radius * open + 0.35F, 1.2F, 0.7F, 1, 0.3F, alpha * (1 - p));
            }
        }
        float beat = abs(sin(t * 1.3F));
        if (c.soft()) c.disc(feet.add(0, 0.05, 0), UP, radius * clamp(t / 10, 0, 1), TONES[0], 0.08F * alpha * beat, 0);
    }

    /** Echo Map: a sonar sweep, a level ring and a standing ring racing out to the edge, then fading back. */
    private static void echo(Canvas c, Vec3 at, float t, float radius, float life) {
        float r = Math.min(radius, t * SonicGeometry.ECHO_SPEED * Math.max(1, radius / 16)), alpha = fade(t, life, 1, 14);
        Vec3 floor = at.add(0, 0.1, 0);
        front(c, floor, UP, r, 0.08F, 0.55F, alpha * 0.8F, 0.015F, t);
        // The upper half of the sweep, as level rings rising into a dome.
        for (int i = 1; i <= 3; i++) {
            float k = i / 4F;
            front(c, floor.add(0, r * k * 0.8F, 0), UP, r * (float) Math.sqrt(1 - k * k), 0.05F, 0.6F + i * 0.04F, alpha * (0.5F - i * 0.1F), 0, 0);
        }
        for (int i = 1; i <= 2; i++) {
            float back = r - i * 1.4F;
            if (back > 0.3F) front(c, floor, UP, back, 0.04F, 0.55F + i * 0.05F, alpha * (0.4F - i * 0.12F), 0, 0);
        }
    }

    /** Silence: slate rings closing inward instead of opening, over a dark floor where sound goes to die. */
    private static void hush(Canvas c, Vec3 at, float t, float radius, float clock, float life) {
        float alpha = fade(t, life, 2, Math.min(16, life * 0.2F)) * smooth(0, 6, t);
        Vec3 floor = at.add(0, 0.05, 0);
        if (c.soft()) {
            c.disc(floor, UP, radius, HUSH, 0.22F * alpha, 0.05F * alpha);
            c.shell(at, radius, radius * 0.7F, radius, HALF_PI, HUSH_EDGE, 0.06F * alpha, 0.3F, PLAIN, 0);
        }
        if (!c.glow()) return;
        for (int i = 0; i < 4; i++) {
            float k = 1 - frac(clock * 0.35F + i / 4F);
            float h = 0.3F + i * 0.45F, r = radius * k;
            float dash = clock * 0.6F + i;
            for (int seg = 0; seg < 6; seg++) {
                float from = dash + seg * TWO_PI / 6;
                c.ring(at.add(0, h * k, 0), UP, r, 0.03F, from, from + 0.6F, HUSH_EDGE, alpha * 0.55F * (1 - k * 0.6F));
            }
        }
        c.ring(floor, UP, radius, 0.05F, 0, TWO_PI, HUSH_EDGE, alpha * 0.5F);
    }

    /**
     * Supersonic ({@code sonic/Supersonic}): she throws a scream behind her and outruns it. Shock fronts burst back from
     * where she left, a cone of bent air rides her chest while she flies (the sound barrier), and the path she takes is
     * left as a trail of held air: rings of the boom's own width at every block, filling brighter as the boom nears (the
     * warning, fixed where she went). Then the boom runs down the trail at {@link SonicGeometry#SUPERSONIC_BOOM_SPEED},
     * a white-hot front with dust torn up under it, each ring bursting outward as it reaches it, on the server's own
     * timing ({@link SonicGeometry#supersonicBoomAt}); it ends in a ground shock where she stopped.
     */
    private static void supersonic(Canvas c, Player owner, Vec3 from, Vec3 to, float t, float clock, int seed, float life) {
        Vec3 path = to.subtract(from);
        float length = (float) path.length(), all = fade(t, life, 0.3F, 6);
        Vec3 dir = length < 1e-3F ? new Vec3(1, 0, 0) : path.scale(1 / length);
        float flight = SonicGeometry.SUPERSONIC_TICKS, width = (float) SonicGeometry.SUPERSONIC_WIDTH;
        // The scream thrown back: fronts bursting out behind where she left, gone in a few ticks.
        for (int i = 0; i < 4; i++) {
            float s = t - i * 0.8F;
            if (s < 0 || s > 9) continue;
            float k = s / 9, d = 0.4F + s * 0.55F;
            Vec3 p = from.subtract(dir.scale(d));
            shock(c, p, dir.reverse(), 0.35F + d * 0.35F, 0.05F * i, (1 - k) * near(c, p), (1 - k) * 0.8F, 0.06F, s * 4 + i);
        }
        if (t < 6 && c.glow()) c.glow(from, 0.9F * (1 - t / 6), CORE, 0.7F * (1 - t / 6) * near(c, from));
        // The sound barrier on her chest while she flies: a cone of bent air opening back along her path.
        if (owner != null && t < flight + 2) {
            Vec3 chest = owner.getPosition(c.partial).add(0, owner.getBbHeight() * 0.55, 0);
            float k = fade(t, flight + 2, 0.5F, 2);
            for (int i = 0; i < 3; i++) {
                Vec3 ring = chest.subtract(dir.scale(0.3 + i * 0.45));
                Refraction.band(c, ring, dir, 0.25F + i * 0.3F, 0.5F + i * 0.4F, 0.4F, 1, 0.9F, 0.5F, k * (0.9F - i * 0.2F));
                front(c, ring, dir, 0.5F + i * 0.4F, 0.04F, 0.15F + i * 0.1F, k * (0.7F - i * 0.18F) * near(c, ring), 0.05F, clock * 30 + i);
            }
            speedLines(c, chest.subtract(dir.scale(4)), dir, 4, clock, 0.08F, k * 0.8F);
        }
        float head = Math.max(0, (t - SonicGeometry.SUPERSONIC_BOOM) * (float) SonicGeometry.SUPERSONIC_BOOM_SPEED);
        // The trail of held air: one ring of the boom's width every block, shown once she has passed it.
        for (float d = 0.5F; d < length; d += 1) {
            float passed = d / Math.max(length, 1e-3F) * flight;
            if (t < passed) break;
            Vec3 p = from.add(dir.scale(d));
            float arrive = SonicGeometry.supersonicBoomAt(d), s = t - arrive;
            if (s < 0) {
                float warn = smooth(passed, arrive, t);
                float shiver = sin(clock * 50 + d) * 0.03F * warn;
                front(c, p, dir, width * (0.92F + 0.08F * warn) + shiver, 0.03F + 0.03F * warn, 0.55F + d * 0.02F,
                        all * (0.18F + 0.55F * warn) * near(c, p), 0.03F * warn, clock * 20 + d);
                Refraction.band(c, p, dir, width * 0.6F, width, 0.3F, 0.6F, 0.4F, 0.3F, all * (0.3F + 0.4F * warn));
            } else if (s < 10) {
                // Reached: the ring bursts outward, white then gone, the air still shaking behind.
                float k = s / 10, open = 1 - (1 - k) * (1 - k);
                shock(c, p, dir, width * (0.8F + 0.9F * open), 0.1F + d * 0.03F, all * (1 - k) * near(c, p), all * (1 - k) * 0.7F, 0.08F, s * 3 + d);
            }
        }
        if (t < SonicGeometry.SUPERSONIC_BOOM) return;
        // The boom's head: a white-hot front of her width racing down the trail, a seam of squeezed air behind it.
        if (head < length + 0.5F) {
            Vec3 tip = from.add(dir.scale(Math.min(head, length)));
            float bright = all * near(c, tip);
            shock(c, tip, dir, width * 1.15F, 0.2F, bright, all, 0.1F, clock * 40);
            shock(c, tip.subtract(dir.scale(0.8)), dir, width * 0.9F, 0.45F, bright * 0.6F, all * 0.6F, 0.08F, clock * 40 + 2);
            core(c, from.add(dir.scale(Math.max(0, head - 4))), tip, 0.03F, 0.12F, all * 0.8F);
            if (c.glow()) c.glow(tip, 1.1F, CORE, 0.45F * bright);
        }
        Vec3 headAt = from.add(dir.scale(Math.min(head, length)));
        Refraction.streak(c, from, headAt, 0.2F, width * 0.7F, 0.8F, 0.7F, 0.4F, all * 0.7F);
        dust(c, from, dir, Math.min(head, length), t - SonicGeometry.SUPERSONIC_BOOM, (float) SonicGeometry.SUPERSONIC_BOOM_SPEED, seed, 1.1F, width);
        float end = t - SonicGeometry.supersonicBoomAt(length);
        if (end >= 0) {
            groundShock(c, to, 3.2F, end, seed, all, 0.9F);
            impact(c, to, dir, end, 0.9F, seed, all);
        }
    }

    /**
     * Slapback ({@code sonic/Slapback}), one leg of the bouncing note: a note glyph rides the head of a narrow train of
     * shock fronts at {@link SonicGeometry#SLAPBACK_SPEED}, a waveform and a white seam trailing it; each echo is a size
     * bigger and a tone warmer. Where the leg ends on a face it answers: a flash, a ring flat on the face's plane and
     * chips thrown back. The first leg leaves her mouth with a flash. Legs arrive with their server delay plus the
     * sixteenths of a tick packed in the seed, so the drawing and the strikes keep one schedule.
     */
    private static void slapback(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float size, int seed, float life) {
        int faceId = seed & 7, bounce = Math.max(0, Math.round(size) - 1);
        float u = t - ((seed >> 3) & 15) / 16F;
        if (u < 0) return;
        Vec3 from = owner != null && bounce == 0 && u < 3 ? mouth(c, owner) : at;
        float length = (float) from.distanceTo(end), speed = (float) SonicGeometry.SLAPBACK_SPEED;
        float reach = Math.min(length, u * speed), arrive = length / speed, all = fade(u, life, 0.2F, 6);
        Vec3 dir = length < 1e-3F ? new Vec3(1, 0, 0) : end.subtract(from).scale(1 / length);
        float grow = 1 + bounce * 0.15F, k = 0.25F + bounce * 0.18F;
        if (bounce == 0) mouthFlash(c, from, dir, u, 0.7F);
        Vec3 tip = from.add(dir.scale(reach));
        // The wake: fronts left where the head passed, fading fast.
        for (float d = 0.6F; d < reach; d += 0.9F) {
            Vec3 p = from.add(dir.scale(d));
            float since = u - d / speed;
            shock(c, p, dir, (0.22F + 0.05F * bounce) * grow, k + d * 0.01F, all * (float) Math.exp(-since * 0.45F) * near(c, p),
                    all * (float) Math.exp(-since * 0.25F) * 0.6F, 0.05F, d * 2 + u * 3);
        }
        Vec3 tail = from.add(dir.scale(Math.max(0, reach - 6)));
        float trail = all * (float) Math.exp(-Math.max(0, u - arrive) * 0.5F);
        trace(c, tail, tip, 0.02F, 0.12F * grow, (float) tail.distanceTo(tip) / 1.2F, u * 5, 0.035F * grow, k, trail, null);
        core(c, tail, tip, 0.015F, 0.05F * grow, trail);
        Refraction.streak(c, tail, tip, 0.06F, 0.18F * grow, 0.8F, 0.7F, 0.4F, trail * 0.8F);
        if (u < arrive) {
            // The note itself, riding the head.
            shock(c, tip, dir, 0.45F * grow, k, all * near(c, tip), all, 0.06F, u * 6);
            glyph(c, tip.add(0, 0.12, 0), 0.13F * grow, tone(k), all * near(c, tip), true);
            return;
        }
        float s = u - arrive;
        if (faceId == 7) {
            // Out of reach in the open: the note thins away.
            float p = clamp(s / 6, 0, 1);
            front(c, end, dir, (0.45F + 0.8F * p) * grow, 0.04F, k, all * (1 - p), 0.06F, s * 4);
            return;
        }
        Vec3 normal = Vec3.atLowerCornerOf(net.minecraft.core.Direction.values()[faceId].getNormal());
        // The echo off the face: a ring flat on it, opening, a flash and chips.
        float p = clamp(s / 10, 0, 1), open = 1 - (1 - p) * (1 - p) * (1 - p);
        Vec3 onFace = end.add(normal.scale(0.03));
        front(c, onFace, normal, (0.3F + 1.6F * open) * grow, 0.06F, k + 0.1F, all * (1 - p), 0.08F, s * 3);
        front(c, onFace, normal, (0.2F + 0.9F * open) * grow, 0.04F, k + 0.3F, all * (1 - p) * 0.7F, 0.05F, s * 3 + 1);
        impact(c, end, dir, s, 0.55F * grow, seed >>> 7, all);
        glyph(c, end.add(normal.scale(0.25 + open * 0.4)).add(0, 0.1, 0), 0.13F * grow, tone(k), all * (1 - p), bounce % 2 == 0);
    }

    /**
     * Counterpoint's held note ({@code sonic/Counterpoint}): a note held over her head, a stave circling her waist and
     * breathing fronts round her chest, and a faint ring on the ground at the reach it covers her friends to. Drawn from
     * one copy at a time on the game clock, so the copies hand over without a seam.
     */
    private static void counterpoint(Canvas c, Entity singer, float t, float radius, float clock, float life) {
        float alpha = clamp((life - t) / 2.5F, 0, 1);
        Vec3 feet = singer.getPosition(c.partial), chest = feet.add(0, singer.getBbHeight() * 0.55, 0);
        Vec3 over = feet.add(0, singer.getBbHeight() + 0.45 + sin(clock * PI) * 0.05, 0);
        glyph(c, over, 0.16F, tone(0.65F), alpha * 0.9F * near(c, over), false);
        if (c.glow()) c.glow(over, 0.4F, tone(0.65F), 0.2F * alpha * near(c, over));
        float turn = clock * 0.9F;
        staff(c, feet.add(0, 0.75, 0), 0.75F, turn, turn + PI * 1.6F, 0.6F, alpha * 0.6F);
        // The hum, breathing: two slow fronts round her chest.
        for (int i = 0; i < 2; i++) {
            float beat = frac(clock * 0.8F + i * 0.5F);
            front(c, chest, UP, 0.45F + beat * 0.7F, 0.035F, 0.6F + i * 0.1F, alpha * 0.5F * (1 - beat) * near(c, chest), 0.03F, clock * 6 + i);
        }
        Refraction.halo(c, chest, 0.7F + 0.05F * sin(clock * 9), 0.15F, 0.4F, 0.4F, 0.2F, alpha * 0.6F);
        // The reach it covers friends to, low on the ground.
        Vec3 floor = feet.add(0, 0.06, 0);
        front(c, floor, UP, radius, 0.035F, 0.62F, alpha * 0.4F, 0.015F, clock * 2);
        if (c.soft()) c.disc(floor, UP, radius, TONES[3], 0.035F * alpha, 0);
    }

    /**
     * Counterpoint's answer: the blow meets the note and doesn't land. A flash and a front snap open on the body that was
     * struck, facing whoever struck it, and a needle of sound runs back down the line and rings the striker like a bell.
     */
    private static void counterAnswer(Canvas c, Vec3 at, Vec3 end, float t, float clock, int seed, float life) {
        Vec3 dir = end.subtract(at);
        dir = dir.lengthSqr() < 1e-4 ? UP : dir.normalize();
        float p = clamp(t / 8, 0, 1), open = 1 - (1 - p) * (1 - p), alpha = fade(t, life, 0.3F, 6);
        Vec3 face = at.add(dir.scale(0.45));
        for (int i = 0; i < 2; i++)
            front(c, face.add(dir.scale(i * 0.2)), dir, 0.35F + (1.1F - i * 0.3F) * open, 0.06F, 0.6F + i * 0.2F, alpha * (1 - p), 0.1F, t * 4 + i);
        Refraction.halo(c, face, 0.4F + 1.2F * open, 0.25F, 0.9F, 0.8F, 0.5F, alpha * (1 - p));
        if (c.glow() && t < 4) c.glow(face, 0.7F, CORE, alpha * (1 - t / 4) * near(c, face));
        glyph(c, face.add(0, 0.3 + open * 0.4, 0), 0.15F, tone(0.65F), alpha * (1 - p), false);
        if (at.distanceToSqr(end) > 0.5) shriek(c, null, face, end, t, clock, seed, life);
    }

    /** Resonance Cascade: standing waves stack up over the point, then fold in on themselves and burst. */
    private static void cascade(Canvas c, Vec3 o, float t, float r, float clock) {
        float build = 16;
        float squeeze = t < build ? 1 : clamp(1 - (t - build) / 4, 0, 1);
        int rings = Math.min(8, (int) (t / 2) + 1);
        for (int i = 0; i < rings; i++) {
            float h = 0.3F + i * 0.45F, rr = r * (0.55F + 0.45F * sin((i + 1) / 9F * PI)) * squeeze;
            front(c, o.add(0, h, 0), UP, rr, 0.06F, i * 0.12F + clock * 0.2F, 0.75F, 0.07F * sin(t * 0.8F + i), t * 0.6F + i);
        }
        if (t < build) staff(c, o.add(0, 0.2, 0), r * 1.05F, clock * 2, clock * 2 + PI * 1.6F * t / build, clock * 0.2F, 0.6F);
        if (t >= build) {
            float s = t - build, p = clamp(s / 12, 0, 1);
            front(c, o.add(0, 0.1, 0), UP, r * 1.3F * p, 0.12F, 0.1F, 0.85F * (1 - p), 0.05F, s);
            front(c, o.add(0, 1.2, 0), UP, r * 1.1F * p, 0.1F, 0.5F, 0.6F * (1 - p), 0.1F, s * 2);
            if (s < 5 && c.glow()) c.glow(o.add(0, 1.6, 0), 4, CORE, 0.8F * (1 - s / 5));
        }
    }

    /** Battle Hymn: a stave circles the singer, notes rising off it on every beat. */
    private static void hymn(Canvas c, Vec3 o, float t, float clock, float life) {
        float f = fade(t, life, 8, 16);
        staff(c, o.add(0, 1.0, 0), 1.45F, t * 0.06F, t * 0.06F + PI * 1.5F, clock * 0.1F, 0.75F * f);
        for (int i = 0; i < 10; i++) {
            float k = ((t + i * 8) % 80) / 80, ang = i * 2.39996F + k * 1.5F, rr = 1.45F + k * 1.6F;
            Vec3 head = o.add(cos(ang) * rr, 1.1 + k * 2.4, sin(ang) * rr);
            glyph(c, head, 0.15F, tone(i * 0.1F), f * sin(k * PI), i % 2 == 0);
        }
        float beat = (t % 10) / 10;
        front(c, o.add(0, 0.06, 0), UP, 0.8F + beat * 3, 0.07F, clock * 0.2F, 0.5F * f * (1 - beat), 0.03F, t);
    }

    /** The Wall of Sound: a stave stood on end. Its five lines bend through standing-wave nodes; faint verticals between. */
    private static void stave(Canvas c, Vec3 center, Vec3 normal, float half, float clock, float alpha, float lean) {
        if (alpha < 0.01F) return;
        Vec3 side = new Vec3(-normal.z, 0, normal.x).normalize();
        int n = 24;
        for (int line = 0; line < 5; line++) {
            float y = -1.05F + line * 0.65F;
            Vec3[] pts = new Vec3[n + 1];
            for (int s = 0; s <= n; s++) {
                float x = -half + 2 * half * s / n;
                float stand = sin(x / half * PI * 2) * sin(clock * 7 + line) * 0.18F;
                pts[s] = center.add(side.scale(x)).add(0, y + stand * 0.4F, 0).add(normal.scale(stand + lean * (y + 1.4F) / 2.8F));
            }
            if (c.soft()) c.ribbon(pts, 0.14F, tone(line * 0.2F + clock * 0.05F), alpha * 0.18F, alpha * 0.18F);
            if (c.glow()) {
                c.ribbon(pts, 0.05F, tone(line * 0.2F + clock * 0.05F), alpha * 0.7F, alpha * 0.7F);
                c.ribbon(pts, 0.015F, CORE, alpha * 0.6F, alpha * 0.6F);
            }
        }
        if (c.glow() && !minimal()) for (int v = -3; v <= 3; v++) {
            float x = half * v / 3.5F;
            Vec3 bottom = center.add(side.scale(x)).add(0, -1.6, 0), top = center.add(side.scale(x)).add(normal.scale(lean)).add(0, 1.6, 0);
            trace(c, bottom, top, 0.08F, 0.08F, 2.5F, clock * 9 + v, 0.025F, 0.1F * v + 0.5F, alpha * 0.35F, normal);
        }
    }

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    /**
     * A shock front travelling along {@code dir}: a cup of bent air from 72% of {@code radius} behind to all of it in
     * front ({@link Refraction#band}), a faint haze of squeezed air (stronger where nothing can be bent), and in light a
     * white-hot leading edge with tone {@code k} split off just behind it and the next tone further in, over a wide faint
     * bloom. {@code light} and {@code air} fade separately: the flash goes fast, the bent air rings on.
     */
    static void shock(Canvas c, Vec3 at, Vec3 dir, float radius, float k, float light, float air, float ripple, float phase) {
        if (radius < 0.04F || light < 0.01F && air < 0.01F) return;
        Vec3 n = dir.normalize();
        float depth = 0.2F + radius * 0.3F;
        Vec3 lead = at.add(n.scale(depth * 0.5F));
        if (c.soft() && air > 0.01F) {
            Refraction.band(c, at, n, radius * 0.72F, radius, depth, 0.9F, 0.8F, 0.55F, air);
            loop(c, lead, n, radius, 0.06F + radius * 0.14F, AIR, air * (Refraction.on() ? 0.14F : 0.3F), ripple, phase);
        }
        if (c.glow() && light > 0.01F) {
            loop(c, lead, n, radius, 0.14F + radius * 0.06F, tone(k), light * 0.16F, ripple, phase);
            loop(c, lead.subtract(n.scale(0.1F + radius * 0.04F)), n, radius * 0.95F, 0.035F + radius * 0.01F, tone(k), light * 0.8F, ripple, phase);
            loop(c, lead.subtract(n.scale(0.2F + radius * 0.08F)), n, radius * 0.88F, 0.03F + radius * 0.008F, tone(k + 0.45F), light * 0.5F, ripple, phase + 1);
            loop(c, lead, n, radius, 0.018F + radius * 0.006F, CORE, light, ripple, phase);
        }
    }

    /** A closed ribbon round {@code axis} at {@code radius}, its edge rippling by {@code ripple} seven times round. */
    private static void loop(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float[] col, float alpha, float ripple, float phase) {
        if (alpha < 0.01F || radius < 0.03F) return;
        Vec3[] b = basis(axis);
        int n = Math.max(24, Math.min(96, (int) (radius * 24)));
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float ang = i * TWO_PI / n, rr = radius * (1 + ripple * sin(7 * ang + phase));
            pts[i] = at.add(b[0].scale(cos(ang) * rr)).add(b[1].scale(sin(ang) * rr));
        }
        c.ribbon(pts, width, col, alpha, alpha);
    }

    /** The squeezed air down the middle of a cry: a white line in three layers, thin at the mouth and wider at the head. */
    private static void core(Canvas c, Vec3 from, Vec3 to, float w0, float w1, float alpha) {
        if (!c.glow() || alpha < 0.01F || from.distanceToSqr(to) < 0.04) return;
        int n = 12;
        Vec3[] pts = new Vec3[n + 1];
        float[] wide = new float[n + 1], body = new float[n + 1], thin = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n;
            pts[i] = from.lerp(to, u);
            float w = lerp(u, w0, w1);
            wide[i] = w * 3.5F; body[i] = w; thin[i] = w * 0.35F;
            al[i] = alpha * near(c, pts[i]) * (i == n ? 0.3F : 1);
        }
        c.ribbon(pts, wide, TONES[3], scaled(al, 0.12F));
        c.ribbon(pts, body, AIR, scaled(al, 0.55F));
        c.ribbon(pts, thin, CORE, al);
    }

    /**
     * The air at the mouth as the voice leaves it: a white flash, a small front snapping out across the aim, and a
     * sphere of bent air swelling off the face, all gone in five ticks.
     */
    private static void mouthFlash(Canvas c, Vec3 mouth, Vec3 dir, float t, float size) {
        if (t > 6) return;
        float k = 1 - t / 6, open = 1 - k * k;
        if (c.glow()) {
            c.glow(mouth, (0.12F + 0.3F * k) * size, CORE, k * 0.9F * near(c, mouth));
            c.glow(mouth, (0.4F + 0.5F * open) * size, TONES[0], k * 0.25F * near(c, mouth));
        }
        shock(c, mouth.add(dir.scale(0.15 + open * 0.4)), dir, (0.18F + open * 0.55F) * size, 0, k * near(c, mouth), k * 0.8F, 0.05F, t * 4);
        Refraction.halo(c, mouth, (0.3F + open * 1.1F) * size, 0.25F * size, 0.8F, 0.6F, 0.4F, k * 0.9F);
    }

    /** Lines of air rushing along the cone's skin, from the mouth out, each in its own lane (the held scream's speed). */
    private static void speedLines(Canvas c, Vec3 from, Vec3 dir, float length, float clock, float slope, float alpha) {
        if (!c.glow() || alpha < 0.01F) return;
        Vec3[] b = basis(dir);
        int lanes = minimal() ? 6 : 16;
        for (int i = 0; i < lanes; i++) {
            float ang = hash(77, i) * TWO_PI, rf = 0.35F + 0.65F * hash(78, i);
            float k = frac(clock * (2.4F + hash(79, i) * 1.6F) + hash(80, i));
            float d0 = 0.8F + k * length, d1 = Math.min(length, d0 + 1.5F + 2.5F * hash(81, i));
            if (d0 >= length) continue;
            Vec3 off0 = b[0].scale(cos(ang)).add(b[1].scale(sin(ang))).scale((0.2F + d0 * slope) * rf);
            Vec3 off1 = b[0].scale(cos(ang)).add(b[1].scale(sin(ang))).scale((0.2F + d1 * slope) * rf);
            Vec3 a = from.add(dir.scale(d0)).add(off0), e = from.add(dir.scale(d1)).add(off1);
            float fade = alpha * sin(k * PI) * near(c, a);
            c.line(a, e, 0.018F, i % 3 == 0 ? CORE : tone(i * 0.2F), 0, fade * 0.8F);
        }
    }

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

    /**
     * Where a cry lands, {@code s} ticks after: a sphere of bent air bursting out, a white flash, a ring on the face it
     * struck spreading across it, and bright chips thrown back toward the singer and out to the sides.
     */
    private static void impact(Canvas c, Vec3 at, Vec3 dir, float s, float size, int seed, float alpha) {
        if (s < 0 || s > 14 || alpha < 0.01F) return;
        float p = clamp(s / 12, 0, 1), open = 1 - (1 - p) * (1 - p) * (1 - p);
        Refraction.halo(c, at, (0.3F + 2.2F * open) * size, (0.25F + 0.3F * open) * size, 1, 0.9F, 0.6F, alpha * (1 - p));
        shock(c, at, dir.reverse(), (0.4F + 1.8F * open) * size, 0.3F, alpha * (1 - p), alpha * (1 - p) * 0.6F, 0.12F, s * 2);
        if (!c.glow()) return;
        if (s < 4) c.glow(at, (0.6F + 0.4F * s / 4) * size, CORE, alpha * (1 - s / 4) * near(c, at));
        Vec3[] b = basis(dir);
        int chips = minimal() ? 5 : 11;
        for (int i = 0; i < chips; i++) {
            float ang = hash(seed, i + 200) * TWO_PI, back = 0.3F + 0.9F * hash(seed, i + 220);
            Vec3 out = dir.scale(-back).add(b[0].scale(cos(ang))).add(b[1].scale(sin(ang))).normalize();
            float go = (1 - (1 - p) * (1 - p)) * (0.8F + 1.6F * hash(seed, i + 240)) * size;
            Vec3 p0 = at.add(out.scale(go)).add(0, -0.4 * p * p, 0), p1 = p0.add(out.scale(0.25 * size));
            c.line(p0, p1, 0.022F, i % 3 == 0 ? CORE : tone(i * 0.2F), alpha * (1 - p), alpha * (1 - p) * 0.3F);
        }
    }

    /**
     * A shockwave racing out across the ground from {@code at}: a flat ring of bent air and a white ring over it, and the
     * ground's own dust blown outward ahead of the ring in a circle of billows.
     */
    private static void groundShock(Canvas c, Vec3 at, float radius, float s, int seed, float alpha, float amount) {
        if (s < 0 || alpha < 0.01F) return;
        Double floor = groundBelow(c, at.add(0, 0.6, 0), 2.5);
        Vec3 ground = new Vec3(at.x, floor == null ? at.y : floor, at.z).add(0, 0.08, 0);
        float p = clamp(s / 14, 0, 1), open = 1 - (1 - p) * (1 - p) * (1 - p), r = radius * open + 0.3F;
        Refraction.band(c, ground.add(0, 0.25, 0), UP, r - 0.6F, r + 0.25F, 0.5F, 1, 0.8F, 0.5F, alpha * (1 - p));
        shock(c, ground, UP, r, 0.6F, alpha * (1 - p) * 0.9F, 0, 0.05F, s * 2);
        if (!c.soft() || floor == null) return;
        float[] tint = dustColour(c, ground.subtract(0, 0.5, 0));
        int billows = minimal() ? 6 : 14;
        for (int i = 0; i < billows; i++) {
            float ang = i * TWO_PI / billows + hash(seed, i) * 0.4F;
            float rr = r * (0.85F + 0.25F * hash(seed, i + 30)) + 0.3F;
            Vec3 b = ground.add(cos(ang) * rr, 0.15 + p * 0.6 * amount, sin(ang) * rr);
            float size = (0.3F + 0.5F * open) * (0.6F + 0.6F * hash(seed, i + 60)) * amount;
            c.cloud(b, size, size * 0.55F, size, i, ang, alpha * (1 - p) * 0.55F * amount, Shades.smoke(c, tint, 0));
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

    // ------------------------------------------------------------------
    // Ringing ears (client/SonicDazeClient), drawn live
    // ------------------------------------------------------------------

    /** Whether anyone's ears are ringing. */
    static boolean live() { return SonicDazeClient.any(); }

    /**
     * Every dazed body (not your own head in first person): a halo of sound shivering round its head, two thin tilted
     * rings wobbling in Emma's colours over a ring of bent air, with three motes of light circling like birds round a
     * stunned head, brighter the deeper the daze; and a flash of bent air off the body as each hit lands.
     */
    static void drawLive(Canvas c) {
        if (c.solid() || !SonicDazeClient.any()) return;
        Minecraft mc = Minecraft.getInstance();
        float clock = (c.tick() % 2400 + c.tickPartial()) / 20F;
        for (int id : SonicDazeClient.dazed()) {
            if (!(c.level.getEntity(id) instanceof LivingEntity body)) continue;
            if (body == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) continue;
            if (body.distanceToSqr(c.cx, c.cy, c.cz) > 64 * 64) continue;
            float level = SonicDazeClient.level(body, c.partial), jolt = SonicDazeClient.jolt(body, c.partial);
            if (level <= 0 && jolt <= 0) continue;
            float k = clamp(level * 1.4F, 0, 1), w = Math.max(0.35F, body.getBbWidth() * 0.6F);
            Vec3 head = body.getPosition(c.partial).add(0, body.getBbHeight() + 0.18, 0);
            float shiver = sin(clock * 60 + id) * 0.025F;
            for (int i = 0; i < 2; i++) {
                float tilt = 0.25F + 0.2F * sin(clock * 3 + i * 2), spin = clock * (3 + i) + i * PI + id;
                Vec3 axis = new Vec3(sin(tilt) * cos(spin), cos(tilt), sin(tilt) * sin(spin));
                front(c, head.add(0, i * 0.08, 0), axis, w * (0.8F + 0.15F * i) + shiver, 0.03F, clock * 0.4F + i * 0.35F, k * 0.8F, 0.05F, clock * 40);
            }
            Refraction.halo(c, head, w * 0.9F, 0.15F, 0.5F, 0.7F, 0.2F, k * 0.7F);
            if (c.glow()) for (int i = 0; i < 3; i++) {
                float ang = clock * 4.5F + i * TWO_PI / 3 + id;
                Vec3 mote = head.add(cos(ang) * w, 0.1 + 0.06 * sin(ang * 2), sin(ang) * w);
                c.glow(mote, 0.07F, tone(i * 0.33F + clock * 0.2F), k * 0.9F);
                c.glow(mote, 0.03F, CORE, k);
            }
            if (jolt > 0) {
                Vec3 mid = body.getPosition(c.partial).add(0, body.getBbHeight() * 0.55, 0);
                float j = 1 - jolt;
                Refraction.halo(c, mid, 0.3F + body.getBbHeight() * 0.6F * j, 0.25F, 0.8F, 0.8F, 0.4F, jolt);
            }
        }
    }

    /** A wavefront: a ring across {@code axis} whose edge ripples with compression, in tone {@code k}, with a pale core. */
    static void front(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float k, float alpha, float ripple, float phase) {
        if (alpha < 0.01F || radius < 0.03F) return;
        if (ripple == 0) {
            if (c.soft()) c.ring(at, axis, radius, width * 2.5F, 0, TWO_PI, tone(k), alpha * 0.22F);
            if (c.glow()) {
                c.ring(at, axis, radius, width, 0, TWO_PI, tone(k), alpha * 0.8F);
                c.ring(at, axis, radius, width * 0.3F, 0, TWO_PI, CORE, alpha * 0.6F);
            }
            return;
        }
        Vec3[] b = basis(axis);
        int n = Math.max(32, Math.min(96, (int) (radius * 24)));
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float ang = i * TWO_PI / n, rr = radius * (1 + ripple * sin(7 * ang + phase));
            pts[i] = at.add(b[0].scale(cos(ang) * rr)).add(b[1].scale(sin(ang) * rr));
        }
        if (c.soft()) c.ribbon(pts, width * 2.5F, tone(k), alpha * 0.22F, alpha * 0.22F);
        if (c.glow()) {
            c.ribbon(pts, width, tone(k), alpha * 0.8F, alpha * 0.8F);
            c.ribbon(pts, width * 0.3F, CORE, alpha * 0.6F, alpha * 0.6F);
        }
    }

    /**
     * A waveform along a line: a sine trace from {@code from} to {@code to} whose swing goes from {@code amp0} to
     * {@code amp1}, swinging along {@code side} (or across the view when null). Each point fades as it nears the
     * camera, so a cry from your own mouth doesn't fill the screen.
     */
    static void trace(Canvas c, Vec3 from, Vec3 to, float amp0, float amp1, float cycles, float phase, float width, float k,
                      float alpha, Vec3 side) {
        if (alpha < 0.01F || !c.glow() && !c.soft()) return;
        Vec3 dir = to.subtract(from);
        double length = dir.length();
        if (length < 0.05) return;
        dir = dir.scale(1 / length);
        if (side == null) {
            Vec3 view = c.camera().subtract(from.lerp(to, 0.5));
            side = dir.cross(view);
            if (side.lengthSqr() < 1e-6) side = dir.cross(UP);
            if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        }
        side = side.normalize();
        int n = Math.max(8, Math.min(96, (int) (cycles * 10)));
        Vec3[] pts = new Vec3[n + 1];
        float[] w = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, amp = lerp(u, amp0, amp1);
            pts[i] = from.add(dir.scale(length * u)).add(side.scale(amp * sin(u * cycles * TWO_PI + phase)));
            w[i] = width;
            al[i] = alpha * near(c, pts[i]) * (i == 0 || i == n ? 0 : 1);
        }
        if (c.soft()) c.ribbon(pts, scaled(w, 2.4F), tone(k), scaled(al, 0.2F));
        if (c.glow()) {
            c.ribbon(pts, w, tone(k), scaled(al, 0.8F));
            c.ribbon(pts, scaled(w, 0.35F), CORE, scaled(al, 0.55F));
        }
    }

    /**
     * Standing Wave ({@code sonic/StandingWave}): a column of sound standing on the spot, rings stacked up it whose
     * radius swells at the bellies and pinches to nothing at the still nodes, breathing with the note; a note glyph hangs
     * at each node, a stave circles the foot, and on each beat a rippling front sweeps in from the edge to the column.
     * The beat (in the seed) swells it. Origin the foot, target the top, scale the radius; re-sent each beat.
     */
    static void standing(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, java.util.Set.of(com.jayptucker.heroesevolved.styles.Piece.SONIC_STANDING, com.jayptucker.heroesevolved.styles.Piece.SONIC_STANDING_BREAK), c.level.getGameTime())) return;
        int period = com.jayptucker.heroesevolved.sonic.StandingWave.PERIOD, beats = com.jayptucker.heroesevolved.sonic.StandingWave.BEATS;
        Vec3 foot = a.origin(), top = a.target();
        float r = Math.max(1, a.scale()), height = (float) (top.y - foot.y), life = a.piece().ticks;
        int beat = a.seed();
        float swell = .35F + .65F * beat / (float) (beats - 1), f = fade(t, life, beat == 0 ? 6 : .5F, 1);
        float clock = (c.tick() % 2400 + c.tickPartial()) / 20F;
        float breath = cos(clock * TWO_PI * 1.5F);
        // The column: stacked rings, three bellies between four nodes.
        int rings = 22;
        for (int i = 0; i <= rings; i++) {
            float u = i / (float) rings, shape = abs(sin(u * PI * 3));
            float radius = (.2F + r * .4F * swell * shape) * (.75F + .25F * breath);
            front(c, foot.add(0, u * height, 0), UP, radius, .05F + .04F * shape, u * .8F + clock * .1F, f * (.45F + .55F * shape), 0, 0);
        }
        // A note at each still node.
        for (int n = 0; n <= 3; n++) {
            float y = n / 3F * height;
            float ang = clock * 2 + n * 1.7F;
            glyph(c, foot.add(cos(ang) * .35, y + .1, sin(ang) * .35), .09F, tone(n * .25F), f * .9F, n % 2 == 0);
        }
        staff(c, foot.add(0, .05, 0), r, clock * .6F, clock * .6F + 4.4F, clock * .1F, f * .7F);
        // The beat: a rippling front sweeping in from the edge to the column, the column flashing as it arrives.
        if (beat > 0 && t < period) {
            float k = smooth(0, 10, t);
            front(c, foot.add(0, .1, 0), UP, r * (1 - k) + .3F, .1F, beat * .2F, f * (1 - k * .4F), .05F, t);
            front(c, foot.add(0, height * .5, 0), UP, r * .9F * (1 - k) + .3F, .07F, beat * .2F + .3F, f * .6F * (1 - k), .05F, t + 2);
            if (c.glow() && t > 8 && t < 14) c.glow(foot.add(0, height * .5, 0), 1.2F + .4F * beat, CORE, .3F * (1 - (t - 8) / 6));
        }
    }

    /** Standing Wave breaking: the column bursts into fronts racing out at each belly and shards of sound flung away. */
    static void breakWave(Canvas c, Active a, float t) {
        Vec3 foot = a.origin(), top = a.target();
        float r = Math.max(1, a.scale()), height = (float) (top.y - foot.y), life = a.piece().ticks, f = fade(t, life, .5F, 10);
        float k = 1 - (1 - smooth(0, 12, t)) * (1 - smooth(0, 12, t));
        for (int n = 0; n < 3; n++) {
            float y = (n + .5F) / 3 * height;
            front(c, foot.add(0, y, 0), UP, .4F + r * 1.6F * k, .12F, n * .3F, f * (1 - k * .6F), .06F, t + n);
        }
        front(c, foot.add(0, .1, 0), UP, .4F + r * 1.9F * k, .15F, .5F, f, .04F, t);
        if (c.glow()) {
            if (t < 4) c.glow(foot.add(0, height * .5, 0), 3, CORE, .7F * (1 - t / 4));
            for (int i = 0; i < 14; i++) {
                float ang = hash(a.seed() + 31, i) * TWO_PI, up = (hash(a.seed() + 31, i + 20) - .3F);
                Vec3 d = new Vec3(cos(ang), up, sin(ang)).normalize();
                Vec3 from = foot.add(0, height * hash(a.seed() + 31, i + 40), 0).add(d.scale(r * 1.4 * k));
                c.line(from, from.add(d.scale(.6)), .05F, tone(i * .13F), f * (1 - k * .5F), 0);
            }
        }
        for (int i = 0; i < 4; i++) {
            float ang = i * TWO_PI / 4 + .5F;
            glyph(c, foot.add(cos(ang) * r * k, height * .6 + k * 1.5 - k * k * 2, sin(ang) * r * k), .12F, tone(i * .25F), f, true);
        }
    }

    /** Five lines of a stave bent round an arc of radius {@code radius} about {@code center}, from one angle to another. */
    static void staff(Canvas c, Vec3 center, float radius, float from, float to, float k, float alpha) {
        if (alpha < 0.01F) return;
        for (int line = 0; line < 5; line++) {
            Vec3 at = center.add(0, line * 0.1, 0);
            if (c.soft()) c.ring(at, UP, radius, 0.05F, from, to, tone(k + line * 0.08F), alpha * 0.15F);
            if (c.glow()) c.ring(at, UP, radius, 0.018F, from, to, tone(k + line * 0.08F), alpha * 0.75F);
        }
    }

    /** A note: a glowing head, a stem, and a flag when asked. */
    static void glyph(Canvas c, Vec3 head, float size, float[] col, float alpha, boolean flag) {
        if (alpha < 0.01F || !c.glow()) return;
        Vec3 view = c.camera().subtract(head);
        Vec3 right = UP.cross(view);
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        c.glow(head, size, col, alpha * 0.85F);
        c.glow(head, size * 0.45F, CORE, alpha * 0.7F);
        Vec3 stemBase = head.add(right.scale(size * 0.45F)), stemTop = stemBase.add(0, size * 3, 0);
        c.line(stemBase, stemTop, size * 0.18F, col, alpha * 0.85F, alpha * 0.85F);
        if (flag) c.line(stemTop, stemTop.add(right.scale(size * 1.1F)).add(0, -size * 0.9F, 0), size * 0.16F, col, alpha * 0.8F, alpha * 0.4F);
    }

    // ------------------------------------------------------------------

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

    private static Vec3[] basis(Vec3 axis) {
        Vec3 n = axis.normalize();
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0).cross(n) : UP.cross(n);
        u = u.normalize();
        return new Vec3[] {u, n.cross(u).normalize()};
    }

    private static float[] scaled(float[] v, float k) {
        float[] out = new float[v.length];
        for (int i = 0; i < v.length; i++) out[i] = v[i] * k;
        return out;
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    // ------------------------------------------------------------------
    // Ultimates (sonic/SonicUltimates)
    // ------------------------------------------------------------------

    /**
     * Final Movement ({@code SonicUltimates.FinalMovement}): five lines of a stave closing round the foe as a cage, one
     * per tone; each sung note a glyph flying from her mouth along a waveform to the foe, flashing its own ring and
     * cracking it; the breath tightening what is left; the scream's cone of fronts shattering the cage, and its shards.
     */
    static void finalMovement(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity singer = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing();
        float h = Math.max(.8F, a.scale()), clock = c.time() * .1F;
        int caged = com.jayptucker.heroesevolved.sonic.SonicUltimates.FinalMovement.CAGED,
                note = com.jayptucker.heroesevolved.sonic.SonicUltimates.FinalMovement.NOTE,
                every = com.jayptucker.heroesevolved.sonic.SonicUltimates.FinalMovement.EVERY,
                notes = com.jayptucker.heroesevolved.sonic.SonicUltimates.FinalMovement.NOTES,
                breath = com.jayptucker.heroesevolved.sonic.SonicUltimates.FinalMovement.BREATH,
                scream = com.jayptucker.heroesevolved.sonic.SonicUltimates.FinalMovement.SCREAM;
        Vec3 foeAt = foe != null ? foe.getPosition(c.partial) : base;
        Vec3 mouth = singer instanceof Player p ? mouth(c, p) : a.origin().add(0, 1.6, 0);
        // The cage: five rings, one per tone, closing in; each cracks and fades once its note is sung.
        for (int i = 0; i < notes; i++) {
            float sung = note + i * every;
            float alive = 1 - smooth(sung, sung + 5, t);
            if (t > scream) alive = 0;
            float close = smooth(0, caged, t), tight = smooth(breath, scream, t);
            float r = (3 - 1.8F * close) * (1 - .3F * tight);
            Vec3 at = foeAt.add(0, h * (.1 + .2 * i), 0);
            float f = UltArt.window(t, 0, scream + 1, 3, 1) * Math.max(alive, 0);
            front(c, at, UP, r, .05F, i * .2F, f, .03F, clock * 20 + i);
            // A note's flash: its ring brightens and cracks into arcs as it is sung.
            if (t >= sung && t < sung + 8 && c.glow()) {
                float k = smooth(sung, sung + 8, t);
                c.ring(at, UP, r, .12F, 0, TWO_PI, tone(i * .2F), (1 - k) * .9F);
                for (int s = 0; s < 6; s++) {
                    float from = s * TWO_PI / 6 + k;
                    c.ring(at, UP, r + .4F * k, .04F, from, from + .5F, CORE, (1 - k));
                }
            }
            // The note itself, flying from her mouth along a waveform.
            float flight = t - (sung - 4);
            if (flight >= 0 && flight < 5) {
                float k = smooth(0, 4, flight);
                Vec3 head = mouth.lerp(at, k);
                trace(c, mouth, head, .05F, .2F, 3, clock * 30, .04F, i * .2F, 1 - smooth(3, 5, flight), null);
                glyph(c, head, .14F, tone(i * .2F), 1 - smooth(3.5F, 5, flight), i % 2 == 0);
            }
        }
        // The breath: gold gathering at her mouth.
        float gather = UltArt.window(t, breath, scream + 2, 4, 2);
        if (gather > 0 && c.glow()) c.glow(mouth, .2F + .5F * smooth(breath, scream, t), GOLD, gather * .7F);
        // The scream: a cone of fronts out along the facing, and the cage's shards scattering.
        if (t >= scream && t < scream + 26) {
            float age = t - scream, f = 1 - smooth(12, 26, age);
            int fronts = minimal() ? 5 : 10;
            for (int i = 0; i < fronts; i++) {
                float d = i * 1.4F, k = age - d / 3;
                if (k < 0) continue;
                front(c, mouth.add(facing.scale(d + .4)), facing, .3F + d * .32F, .07F, i * .1F, f * (1 - smooth(6, 14, k)), .06F, clock * 30 + i);
            }
            if (c.glow()) for (int i = 0; i < 16; i++) {
                float ang = hash(a.seed(), i) * TWO_PI, up = hash(a.seed(), i + 20) * 2 - .5F;
                Vec3 dir = facing.scale(1.2).add(cos(ang) * .8, up, sin(ang) * .8).normalize();
                Vec3 p = base.add(0, h * .5, 0).add(dir.scale(age * .35));
                c.line(p, p.add(dir.scale(.35)), .04F, tone(i * .2F), f, f * .3F);
            }
        }
    }

    /**
     * Dead Air, one second (re-sent each second; the second in the seed, -1 the silence breaking): the hush's dark dome
     * and its rings closing inward, at the scale's radius; the break is a gold front running out.
     */
    static void deadAir(Canvas c, Active a, float t) {
        int second = a.seed();
        float r = a.scale(), clock = c.time() * .1F;
        if (second < 0) {
            float k = smooth(0, 12, t), f = 1 - smooth(6, a.piece().ticks, t);
            front(c, a.origin().add(0, 1, 0), UP, r * (.2F + k), .12F, .4F, f, .08F, clock * 20);
            if (c.glow()) c.ring(a.origin().add(0, .1, 0), UP, r * (.2F + k), .05F, 0, TWO_PI, GOLD, f);
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.sonic.SonicUltimates.DeadAir.TICKS / 20 - 1;
        float life = last ? 24 : 1000;
        hush(c, a.origin(), second == 0 ? t : t + 8, r, clock, life);
    }

    /** A shot dying in Dead Air: a small dark ring closing on it. */
    static void hushed(Canvas c, Active a, float t) {
        float k = smooth(0, 10, t), f = 1 - k;
        if (c.soft()) c.ring(a.origin(), UP, .5F * (1 - k) + .05F, .04F, 0, TWO_PI, HUSH, f);
        if (c.glow()) c.ring(a.origin(), UP, .5F * (1 - k) + .05F, .015F, 0, TWO_PI, HUSH_EDGE, f * .7F);
    }

    /**
     * Anthem, one second (re-sent each second; the second in the seed): a five-line stave of light circling the singer
     * at the scale's radius, turning, with notes riding round it; each chord a front sweeping out.
     */
    static void anthem(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.sonic.SonicUltimates.Anthem.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float clock = c.time() * .02F, r = Math.min(4.5F, a.scale() * .35F);
        float turn = clock * 1.5F;
        staff(c, feet.add(0, 1.6, 0), r, turn, turn + PI * 1.4F, clock * 4, f);
        for (int i = 0; i < 6; i++) {
            float ang = turn + i * PI * 1.4F / 6;
            glyph(c, feet.add(cos(ang) * r, 1.65 + .1 * (i % 5), sin(ang) * r), .12F, tone(i * .2F + clock), f, i % 2 == 1);
        }
        if (second % 2 == 0) {
            float k = smooth(0, 16, t);
            front(c, feet.add(0, .1, 0), UP, .5F + a.scale() * k, .06F, clock, f * (1 - k), .04F, c.time());
        }
    }

    // ------------------------------------------------------------------
    // Glass Choir (combo/GlassChoir)
    // ------------------------------------------------------------------

    /**
     * Glass Choir, the sonic's half: a stave of light turns round the sonic as they hum. Note after note leaves the
     * mouth, each a step further up the five tones, riding a waveform to the glazed foe; where it lands a rippling front
     * opens on the struck face and a ring runs round the glaze at the note's height. The last is the Cry: a train of
     * shock fronts timed to reach the foe on the blow, and the glaze bursts in shells of sound with notes flung out.
     * Origin the foe's feet, target the cryokinetic's, scale the foe's height, seed its id; the beats are GlassChoir's.
     */
    static void shatterNotes(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity singer = a.bound(c), foe = c.level.getEntity(a.seed());
        Vec3 feet = foe != null ? PowerCombos.feet(foe, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 8);
        int notes = com.jayptucker.heroesevolved.combo.GlassChoir.NOTES, cryAt = com.jayptucker.heroesevolved.combo.GlassChoir.CRY,
                land = com.jayptucker.heroesevolved.combo.GlassChoir.LAND;
        int seed = a.seed() * 29 + 1;
        Player p = singer instanceof Player pl ? pl : null;
        Vec3 from = p != null ? mouth(c, p) : a.target().add(0, 1.5, 0);
        Vec3 chest = feet.add(0, h * .6, 0);
        Vec3 dir = chest.subtract(from);
        if (dir.lengthSqr() < 1e-4) dir = new Vec3(1, 0, 0);
        dir = dir.normalize();
        float rx = width * .72F + .2F;
        // The hum: a stave circling the sonic at the chest, its notes riding round, until the cry.
        float hum = f * smooth(0, 5, t) * (1 - smooth(cryAt - 1, cryAt + 2, t));
        if (p != null && hum > .01F) {
            Vec3 base = p.getPosition(c.partial).add(0, 1.0, 0);
            float turn = t * .12F;
            staff(c, base, .85F, turn, turn + PI * 1.3F, t * .03F, hum * .7F);
            for (int i = 0; i < 3; i++) {
                float ang = turn + .3F + i * .4F;
                glyph(c, base.add(cos(ang) * .85F, .15 + .08 * i, sin(ang) * .85F), .08F, tone(i * .2F + t * .02F), hum * .8F, i == 1);
            }
        }
        for (int i = 0; i < notes; i++) {
            int leave = com.jayptucker.heroesevolved.combo.GlassChoir.noteAt(i), rings = com.jayptucker.heroesevolved.combo.GlassChoir.ringsAt(i);
            float k = i / (float) notes;
            float[] col = tone(k);
            // In flight: a note head riding a waveform from the mouth to the chest.
            if (t >= leave && t < rings + 1) {
                float u = smooth(leave, rings, t), gone = 1 - smooth(rings, rings + 1, t);
                Vec3 head = from.lerp(chest, u).add(0, Math.sin(u * PI) * .35, 0);
                glyph(c, head, .13F + .03F * i, col, f * gone, true);
                trace(c, from, head, .02F, .1F + .03F * i, 2 + u * 3, t * 3, .035F, k, f * gone * .6F, null);
                if (u < .3F) mouthFlash(c, from, dir, (t - leave) * 2, .5F + .1F * i);
            }
            // Struck: a rippling front on the struck face, a ring round the glaze at the note's height.
            if (t >= rings && t < rings + 9) {
                float since = t - rings, open = smooth(0, 8, since), fade = (1 - open) * f;
                Vec3 face = chest.subtract(dir.scale(rx));
                front(c, face, dir, .2F + open * (.9F + .25F * i), .05F, k, fade, .05F, since * 3 + i);
                front(c, feet.add(0, h * (.25F + .6F * k), 0), UP, rx + .1F + open * .7F, .04F, k + .2F, fade * .8F, .03F, since * 2);
                if (c.glow() && since < 3) c.glow(face, .35F + .1F * i, col, f * (1 - since / 3) * .5F);
            }
        }
        // The Cry, timed so its head reaches the foe on the blow.
        float length = (float) from.distanceTo(chest);
        float start = Math.max(cryAt, land - length / CRY_SPEED);
        if (t >= start && t < land + 12) cry(c, null, from, chest, t - start, 1.1F, seed, land + 12 - start);
        // The glaze bursts in shells of sound.
        if (t >= land) noteBurst(c, chest, t - land, 2.6F + width, seed);
    }

    /**
     * Echo Chamber, the sonic's half: a stave turns round the sonic as they hum while the dome goes up; then the Cry, aimed
     * into the doorway. Inside it runs round the walls: a front racing along the inner face with a trail of tone behind
     * it, one band the first lap and another every lap after, faster and brighter each time, and a ring round the whole
     * wall each time it comes past the door; on the blow the sound breaks out in shells. Origin the ground, target the
     * sonic's own feet (the door faces them), scale the foe's height from the ground, seed its id; the shape and the beats
     * are EchoChamber's.
     */
    static void echoCry(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity singer = a.bound(c);
        Vec3 ground = a.origin();
        float tall = Math.max(.6F, a.scale()), r = EchoChamber.across(tall), h = EchoChamber.high(tall);
        float door = EchoChamber.door(ground, a.target());
        float life = a.piece().ticks, f = fade(t, life, 1, 8);
        int cryAt = EchoChamber.CRY, enter = EchoChamber.ENTER, land = EchoChamber.LAND, seed = a.seed() * 31 + 3;
        Player p = singer instanceof Player pl ? pl : null;
        Vec3 from = p != null ? mouth(c, p) : a.target().add(0, 1.5, 0);
        Vec3 gate = EchoChamber.on(ground, tall, door, HALF_PI * (1 - EchoChamber.DOOR_TOP * .5F));
        // The hum: a stave circling the sonic at the chest, its notes riding round, until the cry.
        float hum = f * smooth(0, 5, t) * (1 - smooth(cryAt - 1, cryAt + 2, t));
        if (p != null && hum > .01F) {
            Vec3 base = p.getPosition(c.partial).add(0, 1.0, 0);
            float turn = t * .12F;
            staff(c, base, .85F, turn, turn + PI * 1.3F, t * .03F, hum * .7F);
            for (int i = 0; i < 3; i++) {
                float ang = turn + .3F + i * .4F;
                glyph(c, base.add(cos(ang) * .85F, .15 + .08 * i, sin(ang) * .85F), .08F, tone(i * .2F + t * .02F), hum * .8F, i == 1);
            }
        }
        // The Cry, into the doorway.
        if (t >= cryAt && t < enter + 6) cry(c, null, from, gate, t - cryAt, .9F, seed, enter + 6 - cryAt);
        // Round and round the inside of the walls.
        if (t >= enter && t < land) {
            float laps = EchoChamber.laps(t);
            int lap = Math.min(EchoChamber.LAPS - 1, (int) laps), bands = lap + 1;
            float loud = bands / (float) EchoChamber.LAPS, head = door + TWO_PI * laps, tail = 1.4F + .7F * lap;
            float w = .08F + .05F * lap;
            for (int j = 0; j < bands; j++) {
                float up = bands == 1 ? .45F : .2F + .55F * j / (bands - 1), phi = (float) Math.acos(up), lead = head - j * .5F;
                float k = .6F * j / Math.max(1, bands - 1) + .1F * lap;
                float[] col = tone(k);
                int n = 16;
                Vec3[] pts = new Vec3[n + 1];
                for (int i = 0; i <= n; i++) pts[i] = inside(ground, tall, lead - tail * (1 - i / (float) n), phi);
                if (c.soft()) c.ribbon(pts, w * 2.5F, col, 0, .25F * f);
                if (c.glow()) {
                    c.ribbon(pts, w, col, 0, .85F * f * (.6F + .4F * loud));
                    c.ribbon(pts, w * .3F, CORE, 0, .7F * f);
                }
                // Its head: a front across the way it runs, and the wall lit where it passes.
                Vec3 at = pts[n], along = inside(ground, tall, lead + .05F, phi).subtract(at);
                along = along.lengthSqr() < 1e-8 ? UP : along.normalize();
                front(c, at, along, .25F + .12F * lap, .05F, k, f * (.7F + .3F * loud), .05F, t * 3 + j);
                if (c.glow()) c.glow(at, .45F + .2F * lap, col, f * .45F);
            }
            // Past the door again: a ring round the whole wall.
            float since = t - EchoChamber.lapAt(lap), open = smooth(0, 6, since);
            float y = h * .45F, round = r * sqrt(1 - .45F * .45F) * .96F;
            if (since < 6) front(c, ground.add(0, y, 0), UP, round + open * .5F, .05F, lap * .2F, (1 - open) * f * (.5F + .5F * loud), .03F,
                    since * 2);
        }
        // The sound breaks out in shells as the dome bursts.
        if (t >= land) noteBurst(c, ground.add(0, h * .45, 0), t - land, 2.2F + r, seed);
    }

    /** A point just inside Echo Chamber's dome at {@code theta} and {@code phi}, where the cry runs round the wall. */
    private static Vec3 inside(Vec3 ground, float tall, float theta, float phi) {
        return ground.add(EchoChamber.on(ground, tall, theta, phi).subtract(ground).scale(.93));
    }

    /**
     * War Horn, the sonic's half: the hum while the amplifier builds the horn, then the Cry down it. It leaves the mouth
     * small; at each ring it passes it flares, a front as wide as the ring and a tone further up the scale, and it comes
     * out of the last ring as a wall of sound, three fronts deep and as wide as the foe, that breaks on it. Origin the foe's
     * feet, target the sonic's, scale the foe's height, seed its id; the horn's line and beats are WarHorn's.
     */
    static void hornCry(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        float tall = Math.max(.6F, a.scale()), life = a.piece().ticks, f = fade(t, life, 1, 8);
        int cryAt = WarHorn.CRY, land = WarHorn.LAND, rings = WarHorn.RINGS, seed = a.seed() * 29 + 5;
        Vec3 base = WarHorn.from(a.target()), to = WarHorn.to(a.origin(), tall);
        Vec3 from = p != null ? mouth(c, p) : base, dir = to.subtract(base).normalize();
        // The hum: a stave circling the sonic at the chest while the horn is built.
        float hum = f * smooth(0, 5, t) * (1 - smooth(cryAt - 1, cryAt + 2, t));
        if (p != null && hum > .01F) {
            Vec3 chest = p.getPosition(c.partial).add(0, 1.0, 0);
            float turn = t * .12F;
            staff(c, chest, .85F, turn, turn + PI * 1.3F, t * .03F, hum * .7F);
            for (int i = 0; i < 3; i++) {
                float ang = turn + .3F + i * .4F;
                glyph(c, chest.add(cos(ang) * .85F, .15 + .08 * i, sin(ang) * .85F), .08F, tone(i * .2F + t * .02F), hum * .8F, i == 1);
            }
        }
        if (t < cryAt) return;
        // Where the cry's head is: the mouth at CRY, ring i as it passes it, the foe at the blow.
        Vec3[] at = new Vec3[rings + 2];
        float[] when = new float[rings + 2], wide = new float[rings + 2];
        at[0] = from; when[0] = cryAt; wide[0] = .15F;
        for (int i = 0; i < rings; i++) {
            at[i + 1] = WarHorn.ring(base, to, i);
            when[i + 1] = WarHorn.passes(i);
            wide[i + 1] = WarHorn.radius(i) * 1.15F;
        }
        at[rings + 1] = to; when[rings + 1] = land; wide[rings + 1] = Math.max(1.4F, Math.min(tall * .5F, 2.6F) + .6F);
        int leg = 0;
        while (leg < rings && t >= when[leg + 1]) leg++;
        float u = clamp((t - when[leg]) / Math.max(1, when[leg + 1] - when[leg]), 0, 1);
        Vec3 head = at[leg].lerp(at[leg + 1], u);
        float radius = wide[leg] + (wide[leg + 1] - wide[leg]) * u, loud = leg / (float) rings;
        if (t < land) {
            mouthFlash(c, from, dir, t - cryAt, .8F);
            core(c, from, head, .02F, .03F + .05F * loud, f * .8F);
            Refraction.streak(c, from, head, .1F, .2F + radius * .5F, .6F, .5F, .3F, f * .5F);
            // The head: a front across the way it runs, and in the wall stretch two more behind it.
            int deep = leg >= rings ? 3 : 1;
            for (int j = 0; j < deep; j++) {
                Vec3 back = head.subtract(dir.scale(j * .45));
                shock(c, back, dir, radius * (1 - j * .08F), loud * .7F + j * .05F, f * (.8F - j * .2F), f * (.6F - j * .15F),
                        .05F + .04F * loud, t * 3 + j);
            }
        }
        // Each ring it has passed rings on, a tone higher than the last.
        for (int i = 0; i < rings; i++) {
            float since = t - WarHorn.passes(i);
            if (since < 0) break;
            float flare = (float) Math.exp(-since * .35F);
            front(c, at[i + 1], dir, wide[i + 1] * (1 + .5F * (1 - flare)), .05F + .04F * flare, i / (float) rings * .8F,
                    f * flare, .04F, t * 2 + i);
        }
        // The wall breaks on the foe.
        if (t >= land) {
            impact(c, to, dir, t - land, 1.3F + wide[rings + 1] * .5F, seed, f);
            noteBurst(c, to, t - land, 2.2F + wide[rings + 1] * .5F, seed);
        }
    }
}
