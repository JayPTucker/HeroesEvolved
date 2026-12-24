package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Kind;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import com.jayptucker.heroesevolved.redshift.Road;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * What the other new powers do to a lie. Nobody presses anything: Aurora's lights and a Shade's kindness give one a
 * shadow, a Sunborn's shield drinks it, a Redshift's road carries it, a real hedge stands behind a false one, and a throw
 * leaves with two false ones beside it. (A foe worn out by Entropy is in {@link Belief#rate}; a seam shows no lies
 * because they are drawn, never there.)
 */
public final class MirageReactions {
    /** A wolf on somebody's road, how far along it. */
    private record Ride(Road road, double s) {}
    private static final Map<Integer, Ride> RIDES = new HashMap<>();

    private MirageReactions() {}

    static void tick(MinecraftServer server) {
        if (!Lies.any()) { RIDES.clear(); return; }
        if (server.overworld().getGameTime() % 5 != 0) return;
        for (Lie l : Lies.all()) {
            if (l.ended() || l.isTrue()) continue;
            lit(l);
            drunk(l);
        }
        RIDES.keySet().removeIf(id -> Lies.all().stream().noneMatch(l -> l.id == id));
    }

    /** With an Aurora's lights over it, or a friend's Shade beside it, it has a shadow like anything else: nobody can look for one. */
    private static void lit(Lie l) {
        if (l.shape.heard() || l.shape.worn() || l.shape.great()) return;
        boolean shadow = Together.near(l.p, NewPowers.SHADE, l.at, 7) != null || aurora(l);
        if (shadow == l.is(SHADED)) return;
        l.state ^= SHADED;
        if (shadow) l.surer(.5);
        Lies.tell(l);
    }
    private static boolean aurora(Lie l) { return com.jayptucker.heroesevolved.aurora.AuroraNodes.lights(l.level, l.at); }

    /** A Sun Shield drinks light, and a lie is nothing else. */
    private static void drunk(Lie l) {
        if (l.shape.heard() || l.shape.worn()) return;
        for (ServerPlayer s : l.level.players()) if (!Allies.allied(l.p, s) && s != l.p && com.jayptucker.heroesevolved.sunborn.SunbornNodes.shielding(s)) {
            Vec3 to = l.heart().subtract(s.getEyePosition());
            if (to.length() > 6 || to.normalize().dot(s.getLookAngle()) < .4) continue;
            com.jayptucker.heroesevolved.sunborn.SunbornNodes.drinks(s, 6);
            l.end(LiePayload.FOUND);
            return;
        }
    }

    /** It runs a friend's road, far too fast for anybody to stop and doubt. */
    static boolean road(Lie l) {
        if (l.shape != Shape.WOLF) return false;
        Ride ride = RIDES.get(l.id);
        if (ride == null) {
            if (l.age > 12 || l.age % 3 != 0) return false;
            Road road = RedshiftService.roadNear(l.p, l.at, 2.5);
            if (road == null || road.length() < 4) return false;
            double[] off = {0};
            double s = road.near(l.at, road.tail(), off);
            if (s > road.length() - 3) s = road.tail();
            ride = new Ride(road, s);
            sound(l.p, l.at, SoundEvents.WOLF_GROWL, 1, 1.4F);
        }
        double s = ride.s + 1.5;
        if (s >= ride.road.length()) { RIDES.remove(l.id); l.surer(STEPS); return false; }
        RIDES.put(l.id, new Ride(ride.road, s));
        l.at = ride.road.at(s);
        l.yaw = yaw(ride.road.way(s));
        l.belief = Math.min(STEPS, Math.max(l.belief, 1) + .2);
        l.again();
        return true;
    }

    /** Whoever walked through a false front has walked into what was growing behind it. */
    static void fooled(Lie l, LivingEntity t) {
        if (l.shape.kind != Kind.FRONT || !com.jayptucker.heroesevolved.overgrowth.Garden.any()) return;
        ServerPlayer planter = com.jayptucker.heroesevolved.overgrowth.Garden.hedged(l.p, t.position(), 2.4);
        if (planter == null) return;
        Casts.hurt(planter, t, 5 * NewPowers.grown(NewPowers.level(planter, NewPowers.OVERGROWTH)));
        if (!Casts.boss(t)) com.jayptucker.heroesevolved.newpower.Captives.hold(planter, t, com.jayptucker.heroesevolved.newpower.Captives.How.ROOTED, 30);
        sound(l.p, t.position(), SoundEvents.SWEET_BERRY_BUSH_PLACE, 1.2F, .7F);
    }

    /** Heavyweight: two false ones leave beside the real one. Whoever stands where either would land has thrown themselves out of its way. */
    public static void thrown(ServerPlayer thrower, Vec3 from, Vec3 lands, int ticks, double radius) {
        ServerPlayer p = NewPowers.wields(thrower, NewPowers.MIRAGE) ? thrower : Together.near(thrower, NewPowers.MIRAGE, thrower.position(), 24);
        if (p == null || Shimmers.SHIMMERS.spent(p)) return;
        Vec3 side = StyleHits.right(lands.subtract(from).multiply(1, 0, 1).normalize());
        for (int k : new int[]{1, -1}) {
            Vec3 at = ground(p.level(), lands.add(side.scale(k * (radius + 2.4))), 2, 5, lands.y);
            show(p, com.jayptucker.heroesevolved.styles.Piece.MIR_THROWN, from, at, radius, null, ticks);
            later(p, Math.max(2, ticks - 6), () -> { for (LivingEntity t : StyleHits.foes(p, at, radius + 1.2)) Balance.duck(p, t, 24); });
        }
    }

    static void clear() { RIDES.clear(); }
}
