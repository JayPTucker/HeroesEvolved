package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.TemporalSharing;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Slow Light: Dead Stop held. Light that has been stretched is red, and a clock seen in red light runs slow: the runner
 * holds their own light back, and everything within sixteen blocks of their road goes ember red and very nearly stops,
 * the slower the faster they go. Each second uses up one late image, and an image spent won't strike.
 *
 * <p>It is one of {@link TimeFlow}'s fields, not a second way of slowing anything: a chain of circles along the road,
 * all one owner's, told to clients only when the road has grown past the last. Friends keep their own time, a boss is
 * never slower than half, and blocks (water, machines, crops) are left alone, for the red passes over them too quickly.
 */
public final class SlowLight extends Casts.Cast implements RedLight {
    public static final String DRAIN = "redshift_slow_light";
    /** How often its rate may change, so the creatures' clock doesn't stutter. */
    private static final int HOLDS = 10;
    private static final List<RedLight> LIVE = new ArrayList<>();

    private List<Vec3> centres = List.of();
    private int interval = 2, ending = -1;
    private long changed = -1000;
    private final Set<UUID> passed = new HashSet<>();

    private SlowLight(ServerPlayer p) { super(p, NewPowers.REDSHIFT); }

    static boolean can(ServerPlayer p) {
        return level(p) >= 3 && Run.out(p) >= 2 && !IMAGES.surging(p) && !IMAGES.spent(p) && holding(p) == null;
    }
    static void begin(ServerPlayer p) {
        SlowLight s = new SlowLight(p);
        LIVE.add(s);
        Casts.start(s);
        s.place(true);
        flag(p, SLOW_LIGHT, true);
        pose(p, ArmPose.RS_HOLD, 16);
        show(p, Piece.RS_SLOW, p.position(), p.position().add(Run.way(p)), 1, p);
        sound(p, p.position(), RedshiftSounds.SLOW, 1.3F, 1);
        shake(p, p.position(), 12, .2F, 8);
        StaminaDrain.start(p, DRAIN, PowerBalance.drain("redshift_dead_stop", 3), true, s::release);
        settle(p);
    }

    /** Lets go of the light: the edge turns teal and sweeps in, time picks up as it passes, and what is left comes home. */
    void release() {
        if (ending >= 0 || over()) return;
        ending = age;
        flag(p, SLOW_LIGHT, false);
        flag(p, LETTING_GO, true);
        StaminaDrain.stop(p, DRAIN);
        pose(p, ArmPose.RS_RESUME, 14);
        sound(p, p.position(), RedshiftSounds.RESUME, 1.3F, 1);
        interval = 2;
        settle(p);
    }

    static SlowLight holding(ServerPlayer p) { for (RedLight r : LIVE) if (r instanceof SlowLight s && s.p == p && !s.over()) return s; return null; }
    static boolean held(ServerPlayer p) { SlowLight s = holding(p); return s != null && s.ending < 0; }
    /** Ends it at once, with its closing sound: an operator, or whoever holds the key. */
    public static boolean end(ServerPlayer p) { SlowLight s = holding(p); if (s == null) return false; s.release(); return true; }

    @Override protected boolean tick() {
        if (ending >= 0) {
            if (age - ending < SLOW_OUT) return true;
            Road road = Run.road(p);
            if (road != null && !road.images.isEmpty()) {
                road = Run.take(p);
                Arrival.start(p, road, Arrival.Kind.STOP, 1, 2, Math.max(hurry(road.length(), 50), Run.speed(p) * 1.7), null);
            }
            return false;
        }
        long now = Reserve.now(p);
        int want = Run.flatOut(p) ? 8 : Run.speed(p) > .16 || Casts.running(p, Pass.class) != null ? 4 : 2;
        if (want != interval && now - changed >= HOLDS) { interval = want; changed = now; TimeFlow.regather(); }
        if (age % 3 == 0) place(false);
        if (age % 20 == 0) {
            Road road = Run.road(p);
            if (road == null || road.images.isEmpty()) { release(); return true; }
            road.images.removeFirst();
            sound(p, p.position(), RedshiftSounds.HOME, .5F, .5F);
            if (road.images.isEmpty()) {
                // No light left to see by.
                IMAGES.pool(p).spentUntil = now + 20;
                IMAGES.sync(p, true);
                say(p, "redshift.heroesevolved.no_light_left");
                release();
            }
        }
        return true;
    }

    /** Stolen Seconds: the first time they pass each foe gives them one back. */
    static void passed(ServerPlayer p, LivingEntity foe) {
        SlowLight s = holding(p);
        if (s == null || s.ending >= 0 || !has(p, "stolen_seconds") || !s.passed.add(foe.getUUID())) return;
        Road road = Run.road(p);
        if (road.images.size() >= IMAGES.capacity(p)) return;
        road.leave(0, 1);
        sound(p, p.position(), RedshiftSounds.READY, .6F, 1.8F);
    }

    /** The circles along the road: the same ones as it grows, so nothing is sent again until there is another. */
    private void place(boolean now) {
        Road road = Run.road(p);
        double length = road == null ? 0 : road.length(), from = road == null ? 0 : road.tail(), step = length - from <= 144 ? 6 : length - from <= 288 ? 12 : 20;
        List<Vec3> next = new ArrayList<>();
        if (road != null) for (double s = Math.ceil(from / step) * step; s < length; s += step) next.add(road.at(s));
        if (next.isEmpty() || next.getLast().distanceToSqr(p.position()) > step * step) next.add(p.position());
        if (now || !next.equals(centres)) { centres = List.copyOf(next); TimeFlow.regather(); }
    }

    @Override protected void end() {
        LIVE.remove(this);
        StaminaDrain.stop(p, DRAIN);
        flag(p, SLOW_LIGHT, false);
        flag(p, LETTING_GO, false);
        TemporalSharing.end(p);
        settle(p);
    }
    private static void settle(ServerPlayer p) {
        TimeFlow.regather();
        com.jayptucker.heroesevolved.time.ProjectileTimeService.releaseInactive();
        com.jayptucker.heroesevolved.time.TemporalVoiceState.publish(p.getServer());
    }
    static void clear() { LIVE.clear(); }

    @Override public ServerPlayer owner() { return p; }
    @Override public ServerLevel where() { return level; }
    @Override public List<Vec3> centres() { return centres; }
    @Override public double reach() { return SLOW; }
    @Override public int slows() { return interval; }
    /** {@code red} is lit; and is out, and everything in it goes on. */
    public static void lit(RedLight red) { LIVE.add(red); settle(red.owner()); }
    public static void out(RedLight red) { if (LIVE.remove(red)) settle(red.owner()); }

    // ---- What the shared rules of slowed time ask (the same questions Superspeed's Perception answers)

    public static boolean any() { return !LIVE.isEmpty(); }
    public static boolean holds(ServerPlayer p) { return holding(p) != null; }
    public static ServerPlayer owner(UUID id) { for (RedLight s : LIVE) if (s.owner().getUUID().equals(id)) return s.owner(); return null; }

    public static void describe(List<TimeFlow.Field> into) {
        for (RedLight s : LIVE) if (!s.over()) for (Vec3 c : s.centres())
            into.add(new TimeFlow.Field(s.owner().getUUID(), s.owner().getId(), s.where().dimension(), c, s.reach(), s.slows(), TimeFlow.LIGHT));
    }

    private static boolean reaches(RedLight s, Level level, Vec3 at) {
        if (s.over() || level != s.where()) return false;
        for (Vec3 c : s.centres()) if (TimeFlow.within(c, s.reach(), at.x, at.z)) return true;
        return false;
    }
    /** The runner, their friends and what is theirs keep their own time in it. */
    public static boolean spares(ServerPlayer owner, Entity e) {
        return e == owner || e.getRootVehicle() == owner || owner.getVehicle() == e || TemporalSharing.movesWith(owner.getUUID(), e)
                || e instanceof OwnableEntity pet && (pet.getOwner() == owner || pet.getOwner() instanceof LivingEntity o && Allies.allied(owner, o))
                || e instanceof LivingEntity body && Allies.allied(owner, body) || e instanceof LateLight;
    }

    /** How slow {@code e} (never a player or a shot) runs here: 1, or one tick in this many. */
    public static int interval(Entity e) {
        int slow = 1;
        for (RedLight s : LIVE) if (reaches(s, e.level(), e.position()) && !spares(s.owner(), e)
                && !com.jayptucker.heroesevolved.time.OwnClock.loose(e, s, s.owner().getUUID())) slow = Math.max(slow, s.slows());
        return slow > 2 && e instanceof LivingEntity body && Casts.boss(body) ? 2 : slow;
    }
    public static boolean skips(Entity e) {
        if (LIVE.isEmpty() || e instanceof Player || e instanceof Projectile || !(e.level() instanceof ServerLevel level)) return false;
        int slow = interval(e);
        return Math.floorMod(e.getId(), slow) != Math.floorMod(level.getGameTime(), slow);
    }
    public static int playerInterval(ServerPlayer target) {
        int slow = 1;
        for (RedLight s : LIVE) if (reaches(s, target.level(), target.position()) && !spares(s.owner(), target)) slow = Math.max(slow, s.slows());
        return slow;
    }
    private static boolean takes(RedLight s, Projectile shot, Vec3 to) {
        if (s.over() || shot.level() != s.where()) return false;
        for (Vec3 c : s.centres()) if (TimeFlow.crosses(s.where().dimension(), c, s.reach(), s.where(), shot.position(), to)) return true;
        return false;
    }
    /** Once fired, even the runner's own rounds go through the slowed place. */
    public static int shotInterval(Projectile shot, Vec3 to) {
        int slow = 0;
        for (RedLight s : LIVE) if (takes(s, shot, to)) slow = Math.max(slow, s.slows());
        return slow;
    }
    static boolean over(Projectile shot) { return shotInterval(shot, shot.position().add(shot.getDeltaMovement())) > 1; }
}
