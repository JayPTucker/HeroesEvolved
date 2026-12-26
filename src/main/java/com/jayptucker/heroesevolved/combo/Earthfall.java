package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Earthfall (Flight and Geokinesis): the flier seizes the foe and climbs with it, high, hangs a breath, then turns over and
 * power-dives it into the ground; the geokinetic stamps as it lands and the ground erupts in a ring round the crater.
 *
 * <p>The foe is held where it stood and drawn on {@link #foe} (the server's body never leaves the ground, so it never
 * really falls or hits a ceiling); the flier flies {@link #flier}, which the server glides them along and the art
 * follows. A boss is never lifted: the flier climbs alone and dives onto it ({@link #UNHELD}).</p>
 */
public final class Earthfall implements PowerCombos.Combo {
    public static final Earthfall COMBO = new Earthfall();

    /** The flier reaches the foe at GRAB; they are up by TOP; the dive starts at DIVE and hits at LAND. */
    public static final int GRAB = 7, TOP = 19, DIVE = 23, LAND = 30, TICKS = LAND + 22;
    /** How high the flier carries the foe; how far to the side of it they hold on. */
    public static final double ALT = 9, GRIP = .85;
    /** Added to a piece's scale (the foe's height) when the foe is not held (a boss): it is never lifted. */
    public static final float UNHELD = 32;
    /** The flier's share of the blow (the dive); the rest is the geokinetic's. */
    static final float DIVE_SHARE = .55F;

    private Earthfall() {}

    /** Which side the flier holds on: the side they came from. */
    public static Vec3 side(Vec3 feet, Vec3 flierStart) {
        Vec3 s = flierStart.subtract(feet).multiply(1, 0, 1);
        return s.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : s.normalize();
    }

    /** How high the foe (or, for a boss, the flier) is carried at {@code t}: up, a breath at the top, then the dive. */
    static double height(float t) {
        if (t <= GRAB) return 0;
        if (t <= TOP) {
            float u = (t - GRAB) / (float) (TOP - GRAB), e = u * u * (3 - 2 * u);
            return ALT * e;
        }
        if (t <= DIVE) return ALT + Math.sin((t - TOP) / (float) (DIVE - TOP) * Math.PI) * .35;
        if (t >= LAND) return 0;
        float u = (t - DIVE) / (float) (LAND - DIVE);
        return ALT * (1 - (.2F * u + .8F * u * u));
    }

    /** Where the held foe's feet are drawn at {@code t}. */
    public static Vec3 foe(Vec3 feet, float t) { return feet.add(0, height(t), 0); }

    /**
     * Where the flier is at {@code t}: across to the foe, holding it by the side as they climb; over the top of it for
     * the dive, driving it down; landing beside it at the blow. A boss: up alone beside it, then down onto its head.
     */
    public static Vec3 flier(Vec3 feet, Vec3 start, float height, boolean held, float t) {
        Vec3 side = side(feet, start);
        Vec3 grip = feet.add(side.scale(GRIP)).add(0, height * .3, 0);
        if (t <= GRAB) {
            float u = Mth.clamp(t / GRAB, 0, 1), e = u * u * (3 - 2 * u);
            return start.lerp(grip, e).add(0, Math.sin(u * Math.PI) * .8, 0);
        }
        if (t >= LAND) return feet.add(side.scale(1.15)).add(0, .05, 0);
        Vec3 up = new Vec3(0, height(t), 0);
        if (!held && t > DIVE) {
            // Down onto the boss's head, from beside it, on the same curve a held foe falls.
            double k = 1 - height(t) / ALT;
            return grip.add(0, ALT, 0).lerp(feet.add(side.scale(.5)).add(0, height + .1, 0), k);
        }
        if (t <= DIVE - 1) return grip.add(up);
        // Over the top of the foe to drive it down.
        float over = Mth.clamp((t - (DIVE - 1)) / 2.5F, 0, 1), e = over * over * (3 - 2 * over);
        Vec3 top = feet.add(side.scale(.3)).add(0, height + .1, 0);
        return grip.lerp(top, e).add(up);
    }

    @Override public String id() { return "earthfall"; }
    @Override public ResourceLocation first() { return ModAbilities.FLIGHT_ID; }
    @Override public ResourceLocation second() { return ModAbilities.PHASING_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    @Override public double rise() { return ALT + 2.5; }

    @Override public void start(Run run) {
        ServerPlayer flier = run.first, earth = run.second;
        Vec3 start = flier.position();
        run.state = start;
        ArmPosePayload.show(flier, ArmPose.FLIGHT_BRACE, GRAB + 1);
        ArmPosePayload.show(earth, ArmPose.QUAKE_BRACE, LAND - 4);
        PowerCombos.hover(flier, true);
        float scale = run.height() + (run.held ? 0 : UNHELD);
        int foe = run.target.getId();
        PowerCombos.show(run.level(), Piece.COMBO_EARTHFALL_DIVE, run.anchor, start, scale, flier, foe);
        // A boss isn't brought down to the ground: the crater opens on the ground under it.
        PowerCombos.show(run.level(), Piece.COMBO_EARTHFALL_RING, run.held ? run.anchor : run.ground, start, scale, earth, foe);
        if (run.held) PowerCombos.show(run.level(), Piece.COMBO_EARTHFALL_BODY, run.anchor, start, scale, run.target, foe);
        PowerCombos.sound(run.level(), start, ModSounds.FLIGHT_LAUNCH.get(), 1F, 1F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 start = (Vec3) run.state;
        float h = run.height();
        if (age <= LAND) {
            Vec3 now = flier(run.anchor, start, h, run.held, age), next = flier(run.anchor, start, h, run.held, Math.min(LAND, age + 1));
            PowerCombos.glide(run.first, now, next);
        }
        if (age == LAND + 1) {
            PowerCombos.still(run.first);
            PowerCombos.hover(run.first, false);
        }
        if (age == GRAB) {
            ArmPosePayload.show(run.first, ArmPose.FLIGHT_LIFT, DIVE - GRAB);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.PLAYER_ATTACK_STRONG, 1F, .8F);
            PowerCombos.sound(run.level(), run.anchor, ModSounds.FLIGHT_BOOST.get(), 1F, .8F);
        }
        if (age == TOP) PowerCombos.sound(run.level(), run.anchor.add(0, ALT, 0), SoundEvents.ELYTRA_FLYING, .8F, 1.4F);
        if (age == DIVE) {
            ArmPosePayload.show(run.first, ArmPose.FLIGHT_COIL, LAND - DIVE + 4);
            PowerCombos.sound(run.level(), run.anchor.add(0, ALT, 0), ModSounds.FLIGHT_BOOST.get(), 1.4F, 1.1F);
        }
        if (age == LAND - 3) ArmPosePayload.show(run.second, ArmPose.QUAKE_ROOT, 12);
        if (age == LAND - 5) PowerCombos.sound(run.level(), run.anchor, SoundEvents.ELYTRA_FLYING, 1F, 1.8F);
    }

    @Override public void land(Run run) {
        ServerPlayer flier = run.first, earth = run.second;
        // The dive is the flier's; the ground that answers it the geokinetic's.
        PowerCombos.strike(run, flier, damage -> {
            StyleHits.hurt(flier, run.target, damage * DIVE_SHARE);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(earth, run.target, damage * (1 - DIVE_SHARE));
        });
        PowerCombos.splash(run, earth, (other, damage) -> {
            StyleHits.hurt(earth, other, damage);
            Vec3 away = other.position().subtract(run.foe()).multiply(1, 0, 1);
            if (away.lengthSqr() > 1e-4) other.push(away.normalize().x * .5, .45, away.normalize().z * .5);
        });
        PowerCombos.sound(run.level(), run.foe(), ModSounds.SKYBURST_BOOM.get(), 1.2F, 1F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.DEEPSLATE_BREAK, 1.5F, .5F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GENERIC_EXPLODE.value(), 1F, .7F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 32, .45F, 12);
    }

    @Override public void end(Run run, boolean broken) {
        PowerCombos.hover(run.first, false);
        run.first.resetFallDistance();
    }
}
