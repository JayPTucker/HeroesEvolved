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
 * Many Doors (Vibe and Superspeed): breaches open all round the foe, and one beside the speedster. The speedster runs
 * into that one and out of every other at once: from every door a speedster bursts, strikes and is gone, three times,
 * faster each time, the last all together; then the speedster steps back out of their own door where they began.
 *
 * <p>The speedster's body stays where it stood (the server never moves it) and is hidden while it is "in" the doors;
 * every speedster out of a door is that body drawn again on {@link #self}, so all of them are the player, skin and all.
 * Both halves of the drawing read the doors from here.</p>
 */
public final class ManyDoors implements PowerCombos.Combo {
    public static final ManyDoors COMBO = new ManyDoors();

    /** How many doors stand round the foe, and how far out. */
    public static final int DOORS = 6;
    public static final double RADIUS = 2.9;
    /**
     * The doors are open by OPEN; the speedster runs from where they stand into their own door from RUN to IN; each
     * strike lands at {@code STRIKES[k]} (the last is the blow), every speedster out of its door two ticks before and
     * back in by three after; the speedster steps out of their own door from OUT to BACK; the doors shut at SHUT.
     */
    public static final int OPEN = 8, RUN = 7, IN = 10;
    public static final int[] STRIKES = {15, 21, 26};
    public static final int LAND = STRIKES[STRIKES.length - 1], OUT = LAND + 5, BACK = OUT + 3, SHUT = BACK + 3, TICKS = LAND + 22;

    private ManyDoors() {}

    /** The tick door {@code i} opens (the speedster's own, -1, first). */
    public static int opens(int i) { return i < 0 ? 2 : 3 + i; }

    /** Where door {@code i} stands round a foe at {@code feet}: evenly round it, turned so none is on the line to the speedster. */
    public static Vec3 spot(Vec3 feet, Vec3 speedster, int i) {
        Vec3 d = speedster.subtract(feet).multiply(1, 0, 1);
        double base = d.lengthSqr() < 1e-4 ? 0 : Math.atan2(d.z, d.x);
        double angle = base + Math.PI / DOORS + i * Math.PI * 2 / DOORS;
        return feet.add(Math.cos(angle) * RADIUS, 0, Math.sin(angle) * RADIUS);
    }

    /** The speedster's own door: just in front of where they stood, toward the foe. */
    public static Vec3 own(Vec3 feet, Vec3 speedster) {
        Vec3 d = feet.subtract(speedster).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
        return speedster.add(d.scale(1.4));
    }

    /** Half the height and width of a door: room for a player to run through. */
    public static final float HALF_HEIGHT = 1.1F, HALF_WIDTH = .62F;

    /** The middle of a door whose foot is at {@code spot}. */
    public static Vec3 mouth(Vec3 spot) { return spot.add(0, HALF_HEIGHT * .95, 0); }

    /**
     * Where the speedster out of door {@code i} stands at {@code t}, or null while it is inside: out of the door two
     * ticks before each strike, at arm's length from the foe on the strike, and back in by three ticks after.
     */
    public static Vec3 self(Vec3 feet, Vec3 speedster, float width, int i, float t) {
        Vec3 spot = spot(feet, speedster, i);
        Vec3 in = feet.add(spot.subtract(feet).normalize().scale(width * .5 + .55));
        for (int strike : STRIKES) {
            if (t < strike - 2 || t > strike + 3) continue;
            if (t <= strike) {
                float u = (t - strike + 2) / 2;
                return spot.lerp(in, u * u);
            }
            if (strike == LAND) return t <= LAND + 2 ? in : null;
            float u = Mth.clamp((t - strike) / 3, 0, 1);
            return in.lerp(spot, u * (2 - u));
        }
        return null;
    }

    /** Where the speedster's own body is drawn: running into their door, hidden, then back out to where they stood. */
    public static Vec3 runner(Vec3 feet, Vec3 speedster, float t) {
        Vec3 door = own(feet, speedster);
        if (t < RUN) return speedster;
        if (t <= IN) return speedster.lerp(door, (t - RUN) / (IN - RUN));
        if (t < OUT) return null;
        if (t <= BACK) return door.lerp(speedster, (t - OUT) / (BACK - OUT));
        return speedster;
    }

    @Override public String id() { return "many_doors"; }
    @Override public ResourceLocation first() { return ModAbilities.VIBE_ID; }
    @Override public ResourceLocation second() { return ModAbilities.SUPERSPEED_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer vibe = run.first, speed = run.second;
        Vec3 from = speed.position();
        run.state = from;
        ArmPosePayload.show(vibe, ArmPose.VIBE_OPEN, OPEN + 4);
        ArmPosePayload.show(speed, ArmPose.SPEED_GUARD, RUN + 2);
        float h = run.target.getBbHeight();
        int foe = run.target.getId();
        PowerCombos.show(run.level(), Piece.COMBO_DOORS_BREACHES, run.anchor, from, h, vibe, foe);
        PowerCombos.show(run.level(), Piece.COMBO_DOORS_TRAILS, run.anchor, from, h, speed, foe);
        PowerCombos.show(run.level(), Piece.COMBO_DOORS_SELVES, run.anchor, from, h, speed, foe);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 from = (Vec3) run.state;
        if (age == opens(-1)) PowerCombos.sound(run.level(), own(run.anchor, from), ModSounds.VIBE_BREACH.get(), .9F, 1.2F);
        for (int i = 0; i < DOORS; i++)
            if (age == opens(i)) PowerCombos.sound(run.level(), spot(run.anchor, from, i), ModSounds.VIBE_BREACH.get(), .7F, .9F + i * .06F);
        if (age == RUN) {
            ArmPosePayload.show(run.second, ArmPose.SPEED_SPLIT, IN - RUN + 2);
            PowerCombos.sound(run.level(), from, SoundEvents.PLAYER_ATTACK_SWEEP, 1F, 1.5F);
        }
        for (int k = 0; k < STRIKES.length; k++) {
            int strike = STRIKES[k];
            if (age == strike - 2) {
                ArmPosePayload.show(run.second, ArmPose.SPEED_LUNGE, 6);
                PowerCombos.sound(run.level(), run.anchor, ModSounds.VIBE_PULSE.get(), .8F, 1.1F + k * .15F);
            }
            // The first rounds are flinches: only the blow may kill.
            if (age == strike && strike != LAND) {
                PowerCombos.flinch(run.target);
                PowerCombos.sound(run.level(), run.anchor, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1F, 1F + k * .2F);
            }
        }
        if (age == OUT) PowerCombos.sound(run.level(), own(run.anchor, from), ModSounds.VIBE_PULSE.get(), .8F, .8F);
        if (age == SHUT) PowerCombos.sound(run.level(), run.anchor, ModSounds.VIBE_SHUT.get(), 1.1F, 1F);
    }

    @Override public void land(Run run) {
        ServerPlayer speed = run.second;
        // Every speedster out of every door lands at once: the speedster's blow.
        PowerCombos.strike(run, speed, damage -> StyleHits.hurt(speed, run.target, damage));
        PowerCombos.splash(run, speed, (other, damage) -> StyleHits.hurt(speed, other, damage));
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, .7F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.PLAYER_ATTACK_STRONG, 1.4F, .6F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 28, .34F, 10);
    }

    @Override public void end(Run run, boolean broken) {
        PowerCombos.still(run.second);
    }
}
