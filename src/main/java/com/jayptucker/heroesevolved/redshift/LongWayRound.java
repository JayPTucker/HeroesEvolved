package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * The Long Way Round, the capstone signature: they turn their back and run away over the horizon. A moment of nothing.
 * Then rings bunch up along the ground behind the foe, and they come in from the other side of the world with the whole
 * Starbow round them, through the foe, and stop where they started. The line is fixed when they go: whoever steps off it
 * is missed.
 */
public final class LongWayRound extends Signatures.Run {
    public static final String MECHANIC = "long_way_round";
    private static final double REACH = 24, PACE = 5.6, LINE = 1.9;
    /** Out of the world: nothing sees them, nothing touches them. */
    static final class Gone extends Casts.Cast {
        private final LongWayRound run;
        Gone(ServerPlayer p, LongWayRound run) { super(p, NewPowers.REDSHIFT); this.run = run; flag(p, UNSEEN, true); }
        @Override protected boolean tick() { StyleMotion.evade(p, 3); return !run.over; }
        @Override protected void end() { flag(p, UNSEEN, false); }
    }

    private final Vec3 start, way;
    private final Paths.Path off;
    private final List<Vec3> home;
    private final int in;
    /** How far off the foe stood: the drawing bunches its warning up behind it. */
    private final double ahead;
    private final Set<UUID> struck = new HashSet<>();
    private boolean over;

    private LongWayRound(ServerPlayer p, int tier, LivingEntity foe) {
        super(p, tier);
        start = p.position();
        Vec3 d = foe == null ? StyleHits.level(p) : foe.position().subtract(start).multiply(1, 0, 1);
        way = d.lengthSqr() < .01 ? StyleHits.level(p) : d.normalize();
        off = Paths.walk(p, List.of(start.subtract(way.scale(3.2 * GONE))), false, .6);
        Vec3 at = foe == null ? start.add(way.scale(8)) : foe.position();
        ahead = at.subtract(start).horizontalDistance();
        // As far out behind them as there is clear ground, up to sixty-four blocks.
        Vec3 from = at;
        for (double x = 2; x <= WARNING; x += 2) {
            List<Vec3> line = Horizon.over(p, at, at.add(way.scale(x)));
            Vec3 want = line.get(line.size() - 2);
            if (!p.serverLevel().hasChunkAt(net.minecraft.core.BlockPos.containing(want)) || !SpeedService.safe(p, want.add(0, .1, 0))) break;
            from = want;
        }
        home = Horizon.over(p, from, start);
        in = Math.max(4, (int) Math.ceil(home.size() * 1.5 / PACE));
    }

    public static boolean canUse(ServerPlayer p) {
        if (!NewPowers.wields(p, NewPowers.REDSHIFT) || IMAGES.spent(p) || Casts.running(p, Horizon.class) != null) return false;
        if (StyleHits.aimed(p, REACH, 1.6) != null) return true;
        say(p, "redshift.heroesevolved.no_foe");
        return false;
    }
    public static boolean activate(ServerPlayer p, int tier) {
        LongWayRound run = new LongWayRound(p, tier, StyleHits.aimed(p, REACH, 1.6));
        if (!Signatures.start(MECHANIC, run)) return false;
        run.begin();
        return true;
    }

    private void begin() {
        Casts.stop(player, Pass.class);
        Run.drop(player);
        pose(player, ArmPose.RS_AWAY, GONE);
        PowerCombos.face(player, player.getEyePosition().subtract(way.scale(20)));
        sound(player, start, RedshiftSounds.PASS, 1.3F, .7F);
        show(player, Piece.RS_AWAY, start, start.subtract(way), 1, player, GONE);
        show(player, Piece.RS_ROUND, home.getFirst(), start, LINE, player, (int) Math.round(ahead * 10));
        PowerCombos.hover(player, true);
    }

    private Vec3 at(double k) {
        double x = Math.clamp(k, 0, 1) * (home.size() - 1);
        int i = Math.min(home.size() - 2, (int) x);
        return home.get(i).lerp(home.get(i + 1), x - i);
    }

    @Override protected boolean tick() {
        StyleMotion.cushion(player, 60);
        if (age <= GONE) {
            double a = (age - 1) / (double) GONE, b = age / (double) GONE;
            PowerCombos.glide(player, off.at(off.length() * a * a), off.at(off.length() * b * b));
            if (age == 8) Casts.start(new Gone(player, this));
            return true;
        }
        int arrive = ROUND - in;
        if (age < arrive) {
            if (age == GONE + 4) sound(player, home.getFirst(), RedshiftSounds.COMING, 1.6F, .5F);
            if (age > GONE + 4 && age % 6 == 0) sound(player, home.get(home.size() / 2), RedshiftSounds.COMING, .9F, .5F + (age - GONE) / (float) (arrive - GONE) * .9F);
            if (age == arrive - 1) { StyleHits.blink(player, home.getFirst()); PowerCombos.face(player, player.getEyePosition().subtract(way.scale(20))); }
            return true;
        }
        if (age == arrive) { over = true; pose(player, ArmPose.RS_LINE, in + 4); sound(player, player.position(), RedshiftSounds.PASS, 2, .6F); }
        Vec3 a = at((age - arrive) / (double) in), b = at((age - arrive + 1) / (double) in);
        PowerCombos.glide(player, a, b);
        Run.Runner r = Run.of(player);
        for (int i = 1; i <= 4; i++) r.road.step(a.lerp(b, i / 4.0), RedshiftGeometry.yaw(way.scale(-1)), (float) (r.phase += .6), 1, false);
        Run.laid(player, b, way.scale(-1));
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(LINE + 1, 2.5, LINE + 1), t -> Casts.foe(player, t) && !struck.contains(t.getUUID()))) {
            Vec3 d = t.position().subtract(a), line = b.subtract(a).normalize();
            if (d.subtract(line.scale(d.dot(line))).horizontalDistance() > LINE * .6 + t.getBbWidth() * .5) continue;
            struck.add(t.getUUID());
            strike(player, t, 16 + 2.4 * tier, Casts.centre(t).add(way));
            RedshiftNodes.arrived(player, t, Arrival.Kind.ALL);
            Casts.hurl(player, t, way.scale(-1.9).add(StyleHits.right(way).scale(.35)).add(0, .55, 0), 8);
            sound(player, t.position(), RedshiftSounds.THROUGH, 1.6F, .6F);
            shake(player, t.position(), 30, .8F, 12);
        }
        if (age < ROUND) return true;
        stop();
        show(player, Piece.RS_SLAM, start, start.subtract(way), 5, player);
        sound(player, start, RedshiftSounds.HOME, 1.8F, .5F);
        sound(player, start, RedshiftSounds.FRONT, 1.6F, .7F);
        shake(player, start, 24, .7F, 12);
        return false;
    }
    private void stop() {
        over = true;
        PowerCombos.hover(player, false);
        if (player.position().distanceToSqr(start) > .5) StyleHits.blink(player, start);
        DeadStop.still(player);
        if (Run.out(player) == 0) Run.drop(player);
    }
    @Override protected void cancel() { over = true; PowerCombos.hover(player, false); flag(player, UNSEEN, false); }
}
