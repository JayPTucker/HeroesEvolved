package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Look Up (with a Heavyweight, {@code heavyweight/Throws}): Stay Put on the great shadow of whatever a friend holds
 * overhead takes hold of it. Thrown, its shadow gets there first: it slides out over the ground to where the thing will
 * come down, opens its hands there, and whoever is still standing in it is held until it lands.
 *
 * <p>As enemies: a Heavyweight's own load is a patch of dark over their own feet, at noon too ({@link Shadows#patch}), and
 * Stay Put on it takes hold of them. And at four weights they can stand on a Shade's shadow and keep it from going anywhere.
 */
public final class LookUp extends Casts.Cast {
    /** How long a taken shadow waits for the throw, and how much of the flight it takes to get there and to close. */
    private static final int WAITS = 200;
    public static final double SLIDES = .4, CLOSES = .6;
    /** The least a load is in the air for once its shadow has been taken: they throw it high. */
    public static final int HIGH = 18;

    private final ServerPlayer friend;
    private final Load.Held load;
    private final Umbra.Away shadow;
    private final int touch;

    private LookUp(ServerPlayer p, ServerPlayer friend, Load.Held load, Shadows.Way way) {
        super(p, NewPowers.SHADE);
        this.friend = friend; this.load = load;
        touch = touch(way.total());
        shadow = Umbra.UMBRA.take(p, way.end());
        pose(p, ArmPose.SHADE_GRAB, touch + 8);
        show(p, Piece.SHADE_HAND, way.points().getFirst(), way.end(), 1, p, p.getId());
    }

    /** Stay Put with no foe in the way: on a friend with something in their hands, or on the shadow of it. */
    static boolean press(ServerPlayer p) {
        ServerPlayer friend = null;
        Vec3 eye = p.getEyePosition(), end = aim(p, DARK), at = aimedGround(p, DARK);
        for (ServerPlayer f : p.serverLevel().players()) {
            if (f == p || !Allies.allied(p, f) || Load.tool(f) == null || f.distanceTo(p) > DARK + 2) continue;
            double r = HeavyweightGeometry.throwsDark(Load.lifted(f));
            if (f.getBoundingBox().inflate(.6).expandTowards(0, 1.6, 0).clip(eye, end).isPresent() || f.position().subtract(at).horizontalDistance() < r + .4 && Math.abs(f.getY() - at.y) < 2) { friend = f; break; }
        }
        if (friend == null) return false;
        Shadows.Way way = Shadows.walk(p.level(), Shadows.fall(p).foot(), friend.position(), level(p), weight(p), DARK);
        if (!way.got() || way.lit() > stretch(p)) { short_(p, friend.position()); return true; }
        Casts.stop(p, LookUp.class);
        Casts.start(new LookUp(p, friend, Load.tool(friend), way));
        return true;
    }

    @Override protected boolean loose() { return true; }
    @Override protected boolean tick() {
        if (age == touch) {
            show(p, Piece.TG_LOOK, friend.position(), friend.position(), HeavyweightGeometry.throwsDark(load.weight()), friend, 0);
            sound(p, friend.position(), SoundEvents.WOOL_PLACE, 1, .5F);
            say(p, "shade.heroesevolved.look_up"); say(friend, "shade.heroesevolved.look_up_throw");
        }
        return age < WAITS && friend.isAlive() && friend.level() == level && load.heft.getVehicle() == friend;
    }
    @Override protected void end() { Umbra.UMBRA.done(p, shadow, friend.position()); }

    /** Whether some Shade has hold of {@code load}'s shadow. */
    public static boolean has(Load.Held load) { for (LookUp has : Casts.all(LookUp.class)) if (has.load == load && has.age >= has.touch) return true; return false; }
    /** {@code load} has been thrown and will come down at {@code lands} in {@code ticks}, {@code wide} across: whoever has its shadow sends it ahead. */
    public static void thrown(Load.Held load, Vec3 from, Vec3 lands, int ticks, double wide) {
        for (LookUp has : Casts.all(LookUp.class)) {
            if (has.load != load || has.age < has.touch) continue;
            ServerPlayer p = has.p;
            Casts.start(new Falls(p, load.owner, lands, Math.max(6, ticks), wide));
            show(p, Piece.TG_LOOK, from, lands, wide, null, Math.max(6, ticks));
            has.stop();
            Together.found(p, NewPowers.SHADE, "look_up");
            Together.found(load.owner, NewPowers.HEAVYWEIGHT, "look_up");
            return;
        }
    }

    /** The shadow on its way, then open under whoever is in it. */
    private static final class Falls extends Casts.Cast {
        private final ServerPlayer friend; private final Vec3 at; private final int ticks; private final double wide;
        private final Set<UUID> held = new HashSet<>();
        Falls(ServerPlayer p, ServerPlayer friend, Vec3 at, int ticks, double wide) { super(p, NewPowers.SHADE); this.friend = friend; this.at = at; this.ticks = ticks; this.wide = wide; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            int closes = (int) Math.floor(ticks * CLOSES);
            if (age == closes) sound(p, at, SoundEvents.WARDEN_SONIC_CHARGE, .5F, 1.6F);
            if (age >= closes) for (LivingEntity t : StyleHits.foes(p, at, wide + 1)) {
                if (t.position().subtract(at).horizontalDistance() > wide + t.getBbWidth() * .4 || Math.abs(t.getY() - at.y) > 2.5 || !held.add(t.getUUID())) continue;
                StayPut.hold(p, t, ticks - age + 6, null);
            }
            return age < ticks;
        }
    }

    // ---- As enemies

    /** A foe who is looked at by the shadow of what they hold up: null when that isn't what is looked at. */
    static @Nullable LivingEntity under(ServerPlayer p) {
        Shadows.Patch patch = Shadows.patch(p.level(), aimedGround(p, DARK));
        return patch != null && patch.by() instanceof HeftEntity heft && heft.getVehicle() instanceof LivingEntity t && Casts.foe(p, t) ? t : null;
    }
    /** Somebody heavy is standing on their shadow. */
    static boolean pinned(ServerPlayer p) {
        Shadows.Fall fall = Shadows.fall(p);
        if (!fall.lies()) return false;
        for (ServerPlayer h : p.serverLevel().players())
            if (h != p && h.onGround() && h.distanceToSqr(p) < 400 && NewPowers.wields(h, NewPowers.HEAVYWEIGHT) && Load.weight(h) >= HeavyweightGeometry.ROOTED && fall.off(h.position()) < .9 && Casts.foe(h, p)) {
                say(p, "shade.heroesevolved.stood_on"); say(h, "heavyweight.heroesevolved.stood_on");
                show(p, Piece.SHADE_SHORT, fall.foot(), h.position(), 1, p);
                sound(p, h.position(), SoundEvents.WOOL_STEP, .8F, .5F);
                return true;
            }
        return false;
    }
}
