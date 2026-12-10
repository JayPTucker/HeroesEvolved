package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.flight.FlightMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.VibeMotion;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Endless Fall (Vibe and Flight): breaches open under the foe and high over it. It drops through the floor and falls
 * out of the sky, into the floor again and out of the sky again, faster each time; the flier rises to the sky breach
 * and, on the last fall, dives in after it and drives it into the ground as the floor breach shuts.
 *
 * <p>The foe is held where it stood and drawn on {@link #at} (the server's body never leaves the ground, so it never
 * really falls); the flier flies {@link #flier}, which the server glides them along and the art follows. A boss is
 * never dropped: only the sky breach opens, and the flier dives through it onto the boss ({@link #UNHELD}).</p>
 */
public final class EndlessFall implements PowerCombos.Combo {
    public static final EndlessFall COMBO = new EndlessFall();

    /** Both breaches are open by OPEN; the foe sinks through the floor from OPEN to FIRST_FALL. */
    public static final int OPEN = 8, SINK = 4, FIRST_FALL = OPEN + SINK;
    /** Each fall from the sky breach, in ticks: faster every time; the last is the dive. */
    public static final int[] FALLS = {12, 9, 6, 5};
    public static final int LAND = fallAt(FALLS.length), DIVE = fallAt(FALLS.length - 1), RISEN = 14, TICKS = LAND + 22;
    /** How high the sky breach hangs over the foe's feet, and how far to the side the flier waits by it. */
    public static final double SKY = 9, PERCH = 2.4;
    /** Added to a piece's scale (the foe's height) when the foe is not held (a boss): it is never dropped. */
    public static final float UNHELD = 32;
    /** The flier's share of the blow (the dive); the rest is the fall's (Vibe's). */
    static final float DIVE_SHARE = .6F;

    private EndlessFall() {}

    /** The tick fall {@code i} begins (the foe comes out of the sky breach); {@code fallAt(FALLS.length)} is the blow. */
    public static int fallAt(int i) {
        int at = FIRST_FALL;
        for (int k = 0; k < i; k++) at += FALLS[k];
        return at;
    }

    /** The breach mouth's half-width for a foe this wide. */
    public static float mouth(float width) { return Math.max(1.1F, width * .9F + .7F); }

    /** The sky breach's middle over a foe whose feet were at {@code feet}. */
    public static Vec3 sky(Vec3 feet) { return feet.add(0, SKY, 0); }

    /**
     * Where the foe's feet are drawn {@code t} ticks in: still, then sinking through the floor breach, then falling from
     * the sky breach and into the floor again and again, each fall faster; the last stops on the ground at the blow.
     */
    public static Vec3 at(Vec3 feet, float height, float t) {
        if (t <= OPEN) return feet;
        double under = height + .4;
        if (t <= FIRST_FALL) {
            float u = (t - OPEN) / SINK;
            return feet.add(0, -under * u * u, 0);
        }
        for (int i = 0; i < FALLS.length; i++) {
            int from = fallAt(i), to = fallAt(i + 1);
            if (t > to && i < FALLS.length - 1) continue;
            float u = Mth.clamp((t - from) / (float) (to - from), 0, 1);
            // Falling from rest, most of it still up in the sky breach (the drawing cuts it there, so it slides out), to
            // the floor, gathering speed; through it (all but the last) or onto it.
            double top = SKY - height * .3, bottom = i == FALLS.length - 1 ? 0 : -under;
            float k = .35F * u + .65F * u * u;
            return feet.add(0, top + (bottom - top) * k, 0);
        }
        return feet;
    }

    /** Which side the flier waits on: the side they started from. */
    public static Vec3 side(Vec3 feet, Vec3 flierStart) {
        Vec3 s = flierStart.subtract(feet).multiply(1, 0, 1);
        return s.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : s.normalize();
    }

    /**
     * Where the flier is {@code t} ticks in: rising from where they stood to wait beside the sky breach, swinging over
     * its mouth as the last fall begins and diving down the column just above the foe, landing beside it at the blow.
     */
    public static Vec3 flier(Vec3 feet, Vec3 start, float height, boolean held, float t) {
        Vec3 side = side(feet, start);
        Vec3 perch = sky(feet).add(side.scale(PERCH)).add(0, .6, 0);
        if (t <= RISEN) {
            float u = Mth.clamp(t / RISEN, 0, 1), e = u * u * (3 - 2 * u);
            Vec3 line = start.lerp(perch, e);
            return line.add(0, Math.sin(u * Math.PI) * 1.2, 0);
        }
        if (t <= DIVE) return perch.add(0, Math.sin((t - RISEN) * .3) * .12, 0);
        if (t >= LAND) return feet.add(side.scale(1.1)).add(0, .05, 0);
        // The dive: over the mouth in a tick and a half, then down the column on the foe's heels, landing beside it.
        float u = (t - DIVE) / (float) (LAND - DIVE);
        // A boss was never dropped: the flier dives the column alone, from the mouth to the ground beside it.
        float k = .35F * u + .65F * u * u;
        Vec3 column = held ? at(feet, height, t) : feet.add(0, (SKY - height) * (1 - k), 0);
        Vec3 onFoe = column.add(side.scale(.55 + .55 * u)).add(0, height + .15 - (height + .1) * u, 0);
        float over = Mth.clamp((t - DIVE) / 1.5F, 0, 1);
        return perch.lerp(onFoe, over * over * (3 - 2 * over));
    }

    @Override public String id() { return "endless_fall"; }
    @Override public ResourceLocation first() { return ModAbilities.VIBE_ID; }
    @Override public ResourceLocation second() { return ModAbilities.FLIGHT_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    /** The sky breach and the flier waiting by it. */
    @Override public double rise() { return SKY + 1.5; }

    @Override public void start(Run run) {
        ServerPlayer vibe = run.first, flier = run.second;
        Vec3 start = flier.position();
        run.state = start;
        ArmPosePayload.show(vibe, ArmPose.VIBE_OPEN, OPEN + 6);
        ArmPosePayload.show(flier, ArmPose.FLIGHT_BRACE, RISEN + 2);
        PowerCombos.hover(flier, true);
        float scale = run.target.getBbHeight() + (run.held ? 0 : UNHELD);
        int foe = run.target.getId();
        PowerCombos.show(run.level(), Piece.COMBO_FALL_BREACHES, run.anchor, start, scale, vibe, foe);
        PowerCombos.show(run.level(), Piece.COMBO_FALL_DIVE, run.anchor, start, scale, flier, foe);
        if (run.held) PowerCombos.show(run.level(), Piece.COMBO_FALL_BODY, run.anchor, start, scale, run.target, foe);
        PowerCombos.sound(run.level(), run.anchor, ModSounds.VIBE_BREACH.get(), 1.2F, .9F);
        PowerCombos.sound(run.level(), sky(run.anchor), ModSounds.VIBE_BREACH.get(), 1.2F, .7F);
        PowerCombos.sound(run.level(), start, ModSounds.FLIGHT_LAUNCH.get(), 1F, 1.1F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 start = (Vec3) run.state;
        float h = run.target.getBbHeight();
        if (age <= LAND) {
            Vec3 now = flier(run.anchor, start, h, run.held, age), next = flier(run.anchor, start, h, run.held, Math.min(LAND, age + 1));
            PowerCombos.glide(run.second, now, next);
        }
        if (age == LAND + 1) {
            PowerCombos.still(run.second);
            PowerCombos.hover(run.second, false);
        }
        if (run.held) {
            if (age == OPEN) PowerCombos.sound(run.level(), run.anchor, ModSounds.VIBE_PULSE.get(), 1F, .7F);
            for (int i = 0; i < FALLS.length; i++)
                if (age == fallAt(i)) {
                    PowerCombos.sound(run.level(), sky(run.anchor), ModSounds.VIBE_PULSE.get(), 1F, .8F + i * .15F);
                    PowerCombos.sound(run.level(), sky(run.anchor), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, .6F + i * .2F);
                }
            if (age == fallAt(1) || age == fallAt(2)) PowerCombos.shudder(run.target);
        }
        if (age == LAND - (int) FlightMotion.CALLED) ArmPosePayload.show(run.second, ArmPose.FLIGHT_CALL, (int) FlightMotion.CALLED + 8);
        if (age == LAND - (int) VibeMotion.DRAGGING) ArmPosePayload.show(run.first, ArmPose.VIBE_RIFT, (int) VibeMotion.DRAGGING + 8);
        if (age == DIVE) PowerCombos.sound(run.level(), run.second.position(), ModSounds.FLIGHT_BOOST.get(), 1.3F, .9F);
        if (age == LAND - 1) PowerCombos.sound(run.level(), run.anchor, ModSounds.VIBE_SHUT.get(), 1F, 1F);
    }

    @Override public void land(Run run) {
        ServerPlayer vibe = run.first, flier = run.second;
        // The dive is the flier's; the fall that wound it up is Vibe's.
        PowerCombos.strike(run, flier, damage -> {
            StyleHits.hurt(flier, run.target, damage * DIVE_SHARE);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(vibe, run.target, damage * (1 - DIVE_SHARE));
        });
        PowerCombos.splash(run, flier, (other, damage) -> {
            StyleHits.hurt(flier, other, damage);
            Vec3 away = other.position().subtract(run.foe()).multiply(1, 0, 1);
            if (away.lengthSqr() > 1e-4) other.push(away.normalize().x * .6, .35, away.normalize().z * .6);
        });
        PowerCombos.sound(run.level(), run.foe(), ModSounds.SKYBURST_BOOM.get(), 1.2F, 1.1F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.ANVIL_LAND, .8F, .5F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 32, .42F, 12);
    }

    @Override public void end(Run run, boolean broken) {
        PowerCombos.hover(run.second, false);
        run.second.resetFallDistance();
    }
}
