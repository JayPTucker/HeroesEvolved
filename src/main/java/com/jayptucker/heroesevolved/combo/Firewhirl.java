package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.speed.TornadoShape;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Firewhirl (Superspeed and Pyrokinesis): the speedster runs a ring round the foe, faster and faster, until the wind
 * stands up into a funnel; the pyrokinetic drives fire into its foot and the funnel catches, a whirl of fire that lifts
 * the foe up its middle, spinning, and flings it out burning.
 *
 * <p>The speedster's body stays where it stood (the server never moves it) and is drawn running {@link #runner}; the
 * foe is carried up and out along {@link #at} and drawn there on the server's schedule. A boss is never lifted: the
 * whirl stands round it and burns ({@link #UNHELD} in a piece's scale says so).</p>
 */
public final class Firewhirl implements PowerCombos.Combo {
    public static final Firewhirl COMBO = new Firewhirl();

    /**
     * The speedster dashes onto the ring at RUN and runs it until LAND, back where they stood by BACK; the funnel stands
     * up from WIND; fire goes in at FEED and has climbed the whole wall by BURNING; the foe rises from LIFT, is flung at
     * FLING and lands at LAND.
     */
    public static final int RUN = 5, ON_RING = RUN + 2, WIND = 9, FEED = 16, BURNING = 23, LIFT = 18, FLING = 31, LAND = 36,
            BACK = LAND + 4, TICKS = LAND + 22;
    /** The ring's radius round a foot-wide foe, the funnel's height, how high the foe rises and how far out it is flung. */
    public static final double RING = 2.4, HEIGHT = 7.5, RISE = 3.2, THROW = 3.6;
    /** Added to a piece's scale (the foe's height) when the foe is not held (a boss). */
    public static final float UNHELD = 32;
    /** The fire's share of the blow; the rest is the wind's fling (the speedster's). A foe fire can't hurt takes it all as the fling. */
    static final float FIRE_SHARE = .55F;

    private Firewhirl() {}

    /** The ring's radius round a foe this wide. */
    public static double ring(float width) { return Math.max(RING, width * .5 + 1.6); }

    /** The funnel's wall {@code h} blocks up, round a ring of {@code ring}: the shared tornado's shape, scaled down. */
    public static double wall(double h, double ring) {
        double s = HEIGHT / TornadoShape.HEIGHT;
        return TornadoShape.radius((float) (h / s), TornadoShape.HEIGHT, (float) (ring / s)) * s;
    }

    /** How many turns the speedster has run {@code t} ticks in: a lap every six ticks at first, every three by LAND. */
    public static double laps(float t) {
        double s = Mth.clamp(t - ON_RING, 0, LAND - ON_RING), d = LAND - ON_RING;
        return s / 6 + s * s / (12 * d);
    }

    /** The angle the speedster starts the ring at: the side they stood on. */
    private static double startAngle(Vec3 feet, Vec3 speedster) {
        Vec3 d = speedster.subtract(feet);
        return d.horizontalDistanceSqr() < 1e-4 ? 0 : Math.atan2(d.z, d.x);
    }

    /** A point on the ring {@code turns} turns from where the speedster joined it. */
    public static Vec3 onRing(Vec3 feet, Vec3 speedster, double ring, double turns) {
        double a = startAngle(feet, speedster) + turns * Math.PI * 2;
        return feet.add(Math.cos(a) * ring, 0, Math.sin(a) * ring);
    }

    /** Where the speedster is drawn {@code t} ticks in: onto the ring, round it, and back where they stood. */
    public static Vec3 runner(Vec3 feet, Vec3 speedster, double ring, float t) {
        if (t < RUN || t >= BACK) return speedster;
        if (t < ON_RING) return speedster.lerp(onRing(feet, speedster, ring, 0), (t - RUN) / (ON_RING - RUN));
        if (t <= LAND) return onRing(feet, speedster, ring, laps(t));
        return onRing(feet, speedster, ring, laps(LAND)).lerp(speedster, (t - LAND) / (BACK - LAND));
    }

    /** Where the flung foe comes down: out on the far side from the pyrokinetic. */
    public static Vec3 landing(Vec3 feet, Vec3 pyro) {
        Vec3 away = feet.subtract(pyro).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        return feet.add(away.scale(THROW));
    }

    /** Where a held foe's feet are {@code t} ticks in: still, risen up the funnel's middle, then flung out to land. */
    public static Vec3 at(Vec3 feet, Vec3 landing, float t) {
        if (t <= LIFT) return feet;
        Vec3 top = feet.add(0, RISE, 0);
        if (t <= FLING) {
            float u = (t - LIFT) / (FLING - LIFT), e = u * u * (3 - 2 * u);
            return feet.add(0, RISE * e, 0);
        }
        if (t >= LAND) return landing;
        float u = (t - FLING) / (LAND - FLING);
        Vec3 flat = top.lerp(landing, u);
        return new Vec3(flat.x, Mth.lerp(u * u, top.y, landing.y) + Math.sin(u * Math.PI) * 1.1, flat.z);
    }

    /** How far the held foe has turned (degrees) {@code t} ticks in: spun faster as it rises, tumbling as it flies. */
    public static float spin(float t) {
        if (t <= LIFT) return 0;
        float s = Math.min(t, LAND) - LIFT;
        return s * s * 2.2F;
    }

    @Override public String id() { return "firewhirl"; }
    @Override public ResourceLocation first() { return ModAbilities.SUPERSPEED_ID; }
    @Override public ResourceLocation second() { return ModAbilities.PYROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    /** The foe is carried up the funnel and out, not pinned where it stood. */
    @Override public boolean pins() { return false; }
    @Override public double rise() { return HEIGHT; }

    @Override public void start(Run run) {
        ServerPlayer speed = run.first, pyro = run.second;
        Vec3 landing = landing(run.anchor, pyro.position());
        run.state = landing;
        ArmPosePayload.show(speed, ArmPose.SPEED_GUARD, RUN + 1);
        ArmPosePayload.show(pyro, ArmPose.FIRE_FORGE, FEED);
        float scale = run.height() + (run.held ? 0 : UNHELD);
        int foe = run.target.getId();
        // A boss isn't lifted: the funnel stands on the ground under it, the speedster running round it there.
        Vec3 foot = run.held ? run.anchor : run.ground;
        PowerCombos.show(run.level(), Piece.COMBO_WHIRL_WIND, foot, speed.position(), scale, speed, foe);
        PowerCombos.show(run.level(), Piece.COMBO_WHIRL_FIRE, foot, pyro.position(), scale, pyro, foe);
        if (run.held) PowerCombos.show(run.level(), Piece.COMBO_WHIRL_BODY, run.anchor, pyro.position(), scale, run.target, foe);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (run.held && age <= LAND) PowerCombos.carry(run, at(run.anchor, (Vec3) run.state, age));
        if (age == RUN) {
            ArmPosePayload.show(run.first, ArmPose.SPEED_SPLIT, LAND - RUN + 2);
            PowerCombos.sound(run.level(), run.first.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1F, 1.4F);
        }
        if (age == WIND) PowerCombos.sound(run.level(), run.anchor, SoundEvents.ELYTRA_FLYING, 1F, 1.3F);
        if (age > WIND && age < LAND && age % 6 == 0)
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.PLAYER_ATTACK_SWEEP, .6F, 1.2F + (age - WIND) * .02F);
        if (age == FEED) {
            ArmPosePayload.show(run.second, ArmPose.FIRE_RELEASE, FLING - FEED - 2);
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.BLAZE_SHOOT, 1F, .9F);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.FIRECHARGE_USE, 1F, .7F);
        }
        if (age > FEED && age < LAND && age % 4 == 0) PowerCombos.sound(run.level(), run.anchor, SoundEvents.FIRE_AMBIENT, 1.2F, .8F);
        if (age == BURNING && run.held) PowerCombos.shudder(run.target);
        if (age == FLING - 2) ArmPosePayload.show(run.second, ArmPose.FIRE_PALM, 10);
        if (age == FLING) PowerCombos.sound(run.level(), run.anchor.add(0, RISE, 0), SoundEvents.BLAZE_SHOOT, 1.2F, .6F);
        if (age == LAND + 1) ArmPosePayload.show(run.first, ArmPose.SPEED_SKID_STOP, 10);
    }

    @Override public void land(Run run) {
        ServerPlayer speed = run.first, pyro = run.second;
        float fire = PyroService.fireborn(run.target) ? 0 : FIRE_SHARE;
        // The fling is the speedster's wind; the burning is the pyrokinetic's.
        PowerCombos.strike(run, speed, damage -> {
            StyleHits.hurt(speed, run.target, damage * (1 - fire));
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            if (fire > 0) PyroService.burn(pyro, run.target, damage * fire, 4);
        });
        PowerCombos.splash(run, pyro, (other, damage) -> {
            if (PyroService.fireborn(other)) StyleHits.hurt(speed, other, damage);
            else PyroService.burn(pyro, other, damage, 2);
        });
        Vec3 down = run.foe();
        PowerCombos.sound(run.level(), down, SoundEvents.GENERIC_EXPLODE.value(), .8F, 1.3F);
        PowerCombos.sound(run.level(), down, SoundEvents.FIRECHARGE_USE, 1.2F, .6F);
        CameraShakePayload.sendAround(run.level(), down, 18, .2F, 7);
    }
}
