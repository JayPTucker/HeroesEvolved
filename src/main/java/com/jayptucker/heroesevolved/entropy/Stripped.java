package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.redshift.Reactions;
import com.jayptucker.heroesevolved.redshift.Road;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/**
 * Stripped (with a Redshift, {@code redshift/Arrival}): a hand laid on a friend's back before they run is on every late
 * image of them, since each is only them, late. As the light comes home each image that goes through a foe ages the next
 * piece of it, sword, helmet, legs and chest, and the last one knocks.
 *
 * <p>As enemies: a hand on any late image, and the rot runs home to the runner with their own light.
 */
public final class Stripped {
    /** How long a print on a friend waits for a run, in ticks. */
    public static final int WAITS = 600;
    private static final Place[] ORDER = {Place.HOLDS, Place.HEAD, Place.LEGS, Place.CHEST};

    /** {@code against}: laid by a foe, to be taken home. */
    private record Print(ServerPlayer by, ServerPlayer runner, boolean against, long until) {}
    private static final Map<UUID, Print> PRINTS = new HashMap<>();

    /** One light coming home with a hand on every image of it. */
    public static final class Load {
        private final ServerPlayer by;
        private final Map<UUID, Integer> taken = new HashMap<>();
        private Load(ServerPlayer by) { this.by = by; }

        /** An image has gone through {@code t}, along {@code way}; {@code last}: no more will. */
        public void through(LivingEntity t, Vec3 way, boolean last) {
            if (!t.isAlive() || !Places.ages(by, t)) return;
            int n = taken.merge(t.getUUID(), 1, Integer::sum) - 1;
            // A shield held to the light takes the print for whoever is behind it, and nothing else of theirs is touched.
            boolean shield = t.isBlocking() && t.getLookAngle().multiply(1, 0, 1).dot(way) < -.2;
            if (shield) { if (n == 0) aged(t, Place.HOLDS, way); return; }
            if (n < ORDER.length) aged(t, ORDER[n], way);
            if (!last) return;
            // The last of them is the knock.
            Places.breaks(by, t, 15, 1);
        }
        private void aged(LivingEntity t, Place at, Vec3 way) {
            if (!Places.ripen(by, t, at)) return;
            Vec3 on = t.position().add(0, t.getBbHeight() * switch (at) { case HEAD -> .88; case CHEST -> .62; case HOLDS -> .5; case LEGS -> .25; }, 0);
            show(by, Piece.ENT_PRINT, on.subtract(way.scale(t.getBbWidth() * .5)), on.subtract(way.scale(2)), 1, t);
            sound(by, on, SoundEvents.COPPER_BULB_TURN_OFF, .7F, .6F + .1F * at.ordinal());
        }
    }

    private Stripped() {}

    // ---- The hand

    /** Handprint on a Redshift: a friend's back, or a foe's late image. False when neither is there. */
    static boolean press(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), end = StyleHits.reach(p, eye, p.getLookAngle(), REACH + .6);
        ServerPlayer friend = null;
        double least = Double.MAX_VALUE;
        for (ServerPlayer f : p.serverLevel().players()) {
            if (f == p || !f.isAlive() || f.isSpectator() || !NewPowers.wields(f, NewPowers.REDSHIFT) || !Allies.allied(p, f)) continue;
            AABB box = f.getBoundingBox().inflate(.35);
            double d = f.distanceToSqr(p);
            if (d < least && (box.contains(eye) || box.clip(eye, end).isPresent())) { least = d; friend = f; }
        }
        if (friend != null) { lay(p, friend, false, null); return true; }
        for (Road road : Reactions.roads(p.serverLevel())) {
            if (!Casts.foe(p, road.runner)) continue;
            for (Road.Image i : road.images) {
                Vec3 at = road.at(i.s);
                AABB box = new AABB(at.x - .5, at.y, at.z - .5, at.x + .5, at.y + 1.9, at.z + .5);
                if (box.contains(eye) || box.clip(eye, end).isPresent()) { lay(p, road.runner, true, at.add(0, 1.2, 0)); return true; }
            }
        }
        return false;
    }

    private static void lay(ServerPlayer p, ServerPlayer runner, boolean against, @Nullable Vec3 image) {
        pose(p, ArmPose.ENT_PRINT, 12);
        later(p, PRINT_LANDS, () -> {
            if (!runner.isAlive() || runner.level() != p.level() || !against && runner.distanceTo(p) > REACH + 1.5 || !pay(p, 1)) return;
            PRINTS.put(runner.getUUID(), new Print(p, runner, against, runner.serverLevel().getGameTime() + WAITS));
            Reactions.printed(runner, true, against);
            Vec3 at = image != null ? image : runner.position().add(0, 1.2, 0);
            show(p, Piece.ENT_PRINT, at, p.getEyePosition(), 1, against ? null : runner);
            sound(p, at, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .6F);
            sound(p, at, SoundEvents.COPPER_BULB_TURN_OFF, .7F, .7F);
            if (against) { say(p, "entropy.heroesevolved.stripped_against"); return; }
            say(p, "entropy.heroesevolved.stripped_on");
            say(runner, "entropy.heroesevolved.stripped_run");
            Together.found(p, NewPowers.ENTROPY, "stripped");
            Together.found(runner, NewPowers.REDSHIFT, "stripped");
        });
    }

    // ---- The light

    /** {@code runner}'s light sets off for home: what it has on it, or null. */
    public static @Nullable Load sets(ServerPlayer runner) {
        Print print = PRINTS.isEmpty() ? null : PRINTS.get(runner.getUUID());
        return print == null || print.against || print.runner != runner ? null : new Load(print.by);
    }
    /** Some of it has got there, through foes or by itself. */
    public static void home(ServerPlayer runner, boolean all) {
        Print print = PRINTS.isEmpty() ? null : PRINTS.get(runner.getUUID());
        if (print == null || !print.against && !all) return;
        wipe(runner);
        if (!print.against || !runner.isAlive() || !Places.print(print.by, runner, Place.CHEST, Places.How.TOUCH)) return;
        show(print.by, Piece.ENT_PRINT, runner.position().add(0, 1.2, 0), runner.position().add(runner.getLookAngle()).add(0, 1.2, 0), 1.2, runner);
        sound(print.by, runner.position(), SoundEvents.COPPER_BULB_TURN_OFF, 1, .5F);
        say(runner, "entropy.heroesevolved.stripped_home");
    }
    private static void wipe(ServerPlayer runner) { if (PRINTS.remove(runner.getUUID()) != null) Reactions.printed(runner, false, false); }

    static void tick() { if (!PRINTS.isEmpty()) for (Print print : java.util.List.copyOf(PRINTS.values())) if (print.by.isRemoved() || print.runner.isRemoved() || !print.runner.isAlive() || print.runner.serverLevel().getGameTime() > print.until) wipe(print.runner); }
    static void forget(ServerPlayer p) { PRINTS.remove(p.getUUID()); }
    static void clear() { PRINTS.clear(); }

    /** Whether there is a hand on {@code runner} waiting for them to run. */
    static boolean on(ServerPlayer runner) { return PRINTS.containsKey(runner.getUUID()); }
}
