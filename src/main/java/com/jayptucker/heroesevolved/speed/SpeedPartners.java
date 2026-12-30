package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.hydro.Waters;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Two friends who can do something with a wake. <b>Tow Launch:</b> a friend of Flight folds their wings in it, and when the runner stops
 * they're forty blocks up. <b>Bow Wave:</b> water a friend of Hydrokinesis has left lying gets up and comes too, four blocks high.
 */
public final class SpeedPartners {
    public static final double WIDE = 4.5, HIGH = 4, ROLLS = 16;
    private SpeedPartners() {}

    /** Asked as they stop, before anybody's put down. */
    static void stops(ServerPlayer p, Wake w, Vec3 way) {
        if (w.pace < 1) return;
        for (Wake.Caught c : java.util.List.copyOf(w.in)) if (c.willing && c.e instanceof ServerPlayer friend && NewPowers.wields(friend, ModAbilities.FLIGHT_ID)) {
            w.leave(friend);
            Casts.launch(friend, way.scale(1.1).add(0, 2.55, 0));
            StyleMotion.cushion(friend, 400);
            SpeedMoves.pose(friend, ArmPose.FLIGHT_OUT, 20);
            SpeedMoves.show(p, Piece.WAKE_TOP, friend.position(), friend.position().add(0, 20, 0), 3, null);
            SpeedMoves.sound(p, friend.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.2F, .7F);
            SpeedMoves.say(friend, "speed.heroesevolved.tow_launch", p.getDisplayName());
            SpeedMoves.say(p, "speed.heroesevolved.tow_launch", friend.getDisplayName());
        }
        BowWave wave = Casts.running(p, BowWave.class);
        if (wave != null) wave.let(way);
    }
    /** Asked as they run. */
    static void tick(ServerPlayer p, long now) {
        if (now % 4 != 0 || !SpeedService.flatOut(p, .7, 0) || Casts.running(p, BowWave.class) != null) return;
        for (LivingEntity f : Casts.friends(p, p.position(), 64, false)) {
            if (!(f instanceof ServerPlayer friend) || !NewPowers.wields(friend, ModAbilities.HYDROKINESIS_ID)) continue;
            Waters.Body b = Waters.lying(friend);
            if (b == null || b.shape != Waters.Shape.LYING || b.at.distanceTo(p.position()) > 4.5) continue;
            Waters.borrow(b);
            SpeedMoves.go(new BowWave(p, friend, b));
            return;
        }
    }
    /** It stands up behind them for as long as they keep going, and then it doesn't. */
    static final class BowWave extends SpeedMoves.Out {
        final ServerPlayer friend; final Waters.Body water; final Set<UUID> hit = new HashSet<>();
        Vec3 rolls, at; double gone;
        BowWave(ServerPlayer p, ServerPlayer friend, Waters.Body water) { super(p); this.friend = friend; this.water = water; at = p.position(); }
        @Override protected void open() {
            SpeedMoves.say(p, "speed.heroesevolved.bow_wave", friend.getDisplayName());
            SpeedMoves.say(friend, "speed.heroesevolved.bow_wave", p.getDisplayName());
            SpeedMoves.sound(p, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2F, .6F);
        }
        void let(Vec3 way) { if (rolls == null) { rolls = way; SpeedMoves.sound(p, at, SoundEvents.GENERIC_SPLASH, 1.5F, .5F); } }
        @Override protected boolean tick() {
            Wake w = Wake.of(p);
            Vec3 way = rolls != null ? rolls : w.way;
            if (rolls == null) {
                Vec3 back = w.trail.at(2.4);
                at = back != null ? back : p.position();
                if (w.pace < .25 || age > 200) let(way);
            } else { Vec3 on = at.add(rolls.scale(1.1)); at = on; gone += 1.1; }
            if (age % 3 == 1) SpeedMoves.show(p, Piece.WAKE_BOW, at, at.add(way), rolls == null ? 1 : Math.max(.3, 1.1 - gone / ROLLS), null);
            if (age % 10 == 0) SpeedMoves.sound(p, at, SoundEvents.WATER_AMBIENT, 1, .7F);
            Vec3 side = StyleHits.right(way);
            for (LivingEntity t : SpeedMoves.foes(p, at.add(0, 1, 0), WIDE + 1)) {
                Vec3 r = t.position().subtract(at);
                if (Math.abs(r.dot(way)) > 1.8 || Math.abs(r.dot(side)) > WIDE || !hit.add(t.getUUID())) continue;
                StyleHits.hurt(p, t, rolls == null ? 3 : 8 + SpeedMoves.tier(p));
                StyleHits.shove(t, way.scale(rolls == null ? .6 : 1.4).add(0, .5, 0));
                t.clearFire();
            }
            return gone < ROLLS;
        }
        @Override protected void end() { Waters.giveBack(water, at); }
    }
}
