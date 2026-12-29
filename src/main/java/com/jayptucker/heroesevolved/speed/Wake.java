package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.WakePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What a runner's pulling along. It runs along the way they came ({@link Trail}), so it goes round their corners, and it swings
 * wide of them. Whatever they pass close by falls in; when they stop, it goes on without them. One to a runner.
 */
public final class Wake {
    /** One thing in it. */
    static final class Caught {
        final Entity e; final long since;
        /** They stepped in on purpose, or they're somebody's pet: it's a lift, and it weighs nothing. */
        final boolean willing;
        /** It doesn't find its feet till the runner stops. */
        boolean tied;
        /** How far back it hangs (it eases to its place), and the way somebody turned it, if they did. */
        double back;
        Vec3 turned;
        int stuck;
        Caught(Entity e, long since, boolean willing, double back) { this.e = e; this.since = since; this.willing = willing; this.back = back; }
    }
    private static final Map<UUID, Wake> ALL = new HashMap<>();
    /** What's been let go of, and when it may be picked up again. */
    private static final Map<UUID, Long> AGAIN = new HashMap<>();

    final ServerPlayer p; final ServerLevel level;
    final Trail trail = new Trail();
    final List<Caught> in = new ArrayList<>();
    /** How fast they've just been, fading; the way they were going; and what they did to be going that fast without running. */
    double pace; Vec3 way;
    private long told = -100;
    private boolean dirty;
    private final Map<Long, Long> bumped = new HashMap<>();
    private final Map<UUID, Long> met = new HashMap<>();
    /** Somebody else has it for now ({@link #lend}), until then. */
    long lentUntil = -1;

    private Wake(ServerPlayer p) { this.p = p; level = p.serverLevel(); way = StyleHits.level(p); trail.add(p.position()); }

    // ---- Asked by everybody else
    static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
    public static Wake of(ServerPlayer p) {
        Wake w = ALL.get(p.getUUID());
        if (w == null || w.p != p || w.level != p.level()) { if (w != null) w.drop(); ALL.put(p.getUUID(), w = new Wake(p)); }
        return w;
    }
    static @Nullable Wake has(ServerPlayer p) { Wake w = ALL.get(p.getUUID()); return w != null && w.p == p ? w : null; }
    public static int size(ServerPlayer p) { Wake w = has(p); return w == null ? 0 : w.in.size(); }
    /** How many there are that weigh something. */
    public static int load(ServerPlayer p) { Wake w = has(p); return w == null ? 0 : (int) w.in.stream().filter(w::weighs).count(); }
    public static List<LivingEntity> foes(ServerPlayer p) {
        Wake w = has(p);
        return w == null ? List.of() : w.in.stream().filter(c -> !c.willing && c.e instanceof LivingEntity).map(c -> (LivingEntity) c.e).toList();
    }
    public static boolean carries(ServerPlayer p, Entity e) { Wake w = has(p); return w != null && w.find(e) != null; }
    /** Whether anybody has hold of it, and not because it asked. */
    public static boolean caught(Entity e) {
        for (Wake w : ALL.values()) { Caught c = w.find(e); if (c != null) return !c.willing; }
        return false;
    }
    /** Whose wake it's in. */
    public static @Nullable ServerPlayer runner(Entity e) { for (Wake w : ALL.values()) if (w.find(e) != null) return w.p; return null; }
    static int out() { return ALL.values().stream().mapToInt(w -> w.in.size()).sum(); }
    static int clearAll() { int n = 0; for (Wake w : List.copyOf(ALL.values())) { n += w.in.size(); w.drop(); } ALL.clear(); AGAIN.clear(); return n; }
    static void forget(ServerPlayer p) { Wake w = ALL.remove(p.getUUID()); if (w != null) w.drop(); }
    private @Nullable Caught find(Entity e) { for (Caught c : in) if (c.e == e) return c; return null; }
    private boolean weighs(Caught c) {
        if (c.willing || !(c.e instanceof LivingEntity) && !(c.e instanceof VehicleEntity)) return false;
        return !(SpeedMoves.has(p, SpeedSkills.STRIDE) && (c.e instanceof VehicleEntity || c.e instanceof net.minecraft.world.entity.animal.Animal));
    }
    double length() { return WakeGeometry.length(pace, SpeedMoves.has(p, SpeedSkills.LONG_HAUL), Sparks.SPARKS.surging(p)); }

    /** What their pace is multiplied by, for what they're dragging. */
    public static double drag(ServerPlayer p) {
        if (Sparks.SPARKS.surging(p)) return 1;
        return WakeGeometry.pace(load(p) - (int) Sparks.SPARKS.capacity(p));
    }

    // ---- Picking up
    /** Whether it'd come at all. */
    private boolean takes(Entity e) {
        if (e == p || !e.isAlive() || e.isPassenger() || e.isSpectator() || in.size() >= WakeGeometry.MOST || AGAIN.getOrDefault(e.getUUID(), 0L) > now(p) || caught(e)) return false;
        if (e instanceof Projectile shot) return Shots.hostile(p, shot) && shot.getDeltaMovement().lengthSqr() > .01 || shot.getDeltaMovement().lengthSqr() <= .01 && !(shot instanceof net.minecraft.world.entity.projectile.FishingHook);
        if (e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof PrimedTnt || e instanceof FallingBlockEntity) return true;
        if (e instanceof VehicleEntity) return e.getPassengers().isEmpty();
        return e instanceof LivingEntity t && Casts.foe(p, t) && !heavy(t);
    }
    /** Too much of it to drag. */
    static boolean heavy(LivingEntity t) {
        return Casts.boss(t) || t.getBbWidth() > 1.9 || t.getBbHeight() > 3.5 || t instanceof net.minecraft.world.entity.decoration.ArmorStand
                || com.jayptucker.heroesevolved.dampener.Dampening.dampened(t) && t instanceof ServerPlayer;
    }
    /** A friend holding Shift as they go by, or one of theirs that follows them. */
    private boolean asks(Entity e) {
        if (e == p || !e.isAlive() || e.isPassenger() || in.size() >= WakeGeometry.MOST || AGAIN.getOrDefault(e.getUUID(), 0L) > now(p) || find(e) != null) return false;
        if (e instanceof ServerPlayer q) return q.isShiftKeyDown() && !q.isSpectator() && Allies.allied(p, q);
        return e instanceof TamableAnimal pet && pet.isTame() && !pet.isOrderedToSit() && !pet.isInSittingPose() && pet.isOwnedBy(p);
    }
    /** In it goes, behind whatever's there already. */
    @Nullable Caught take(Entity e, boolean willing) {
        if (find(e) != null) return find(e);
        double back = Math.max(.8, e.position().distanceTo(p.position()));
        Caught c = new Caught(e, now(p), willing, back);
        in.add(c);
        if (!willing && e instanceof LivingEntity t) {
            SpeedMoves.show(p, Piece.WAKE_TAKES, SpeedMoves.middle(t), p.position().add(0, 1, 0), t.getBbWidth() + .6, t);
            SpeedHidden.took(p, t);
        }
        dirty = true;
        return c;
    }
    /** A foe they've put there themselves: a Blitz, a punch. */
    boolean seize(LivingEntity t, boolean tied) {
        if (heavy(t)) { stagger(t); return false; }
        AGAIN.remove(t.getUUID());
        for (Wake w : ALL.values()) if (w != this) w.in.removeIf(c -> c.e == t);
        if (in.size() >= WakeGeometry.MOST) return false;
        Captives.free(t);
        Caught c = take(t, false);
        if (c != null && tied) c.tied = true;
        return c != null;
    }
    /** Something too big for it: it staggers, and so do they. */
    private void stagger(LivingEntity t) {
        if (met.getOrDefault(t.getUUID(), -1000L) > now(p) - 60) return;
        met.put(t.getUUID(), now(p));
        SpeedService.checkStride(p);
        StyleHits.hurt(p, t, WakeGeometry.BRUSH);
        t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 20, 2, false, false), p);
        SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(t), SpeedMoves.middle(t).add(way), 1.4, t);
        SpeedMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .6F);
    }

    // ---- As they run
    static void tickAll(long now) {
        if (now % 100 == 0) AGAIN.values().removeIf(until -> until < now);
        for (Wake w : List.copyOf(ALL.values())) {
            if (w.p.isRemoved() || !w.p.isAlive() || w.p.level() != w.level || !SpeedMoves.mine(w.p) && w.lentUntil < now(w.p)) { w.drop(); ALL.remove(w.p.getUUID(), w); continue; }
            w.tick();
        }
    }
    private void tick() {
        Vec3 at = p.position(), from = trail.last();
        double step = from == null ? 0 : from.distanceTo(at);
        if (step > 26) { trail.clear(); trail.add(at); step = 0; } else if (step > 9) { trail.burst(at); step = 0; } else trail.add(at);
        Vec3 flat = from == null ? Vec3.ZERO : at.subtract(from).multiply(1, 0, 1);
        if (step > .04 && flat.lengthSqr() > .0016) way = flat.normalize();
        pace = Math.max(step, pace * .84);
        if (step > WakeGeometry.JOG && SpeedMoves.pulls(p)) gather(from, at);
        else for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(1.6), this::asks)) if (pace > WakeGeometry.JOG) take(e, true);
        drag();
        if (dirty || !in.isEmpty() && now(p) - told >= 10) tell();
    }
    private void gather(Vec3 a, Vec3 b) {
        for (Entity e : level.getEntities(p, new AABB(a, b).inflate(WakeGeometry.WIDE + 1, 1.2, WakeGeometry.WIDE + 1).expandTowards(0, 1, 0), e -> true)) {
            double off = off(e.getBoundingBox().getCenter(), a, b) - e.getBbWidth() / 2;
            if (off > WakeGeometry.WIDE) continue;
            if (asks(e)) { take(e, true); continue; }
            if (e instanceof LivingEntity t && heavy(t) && off < .8 && Casts.foe(p, t)) { stagger(t); continue; }
            if (!takes(e)) continue;
            if (e instanceof LivingEntity t) { StyleHits.hurt(p, t, WakeGeometry.BRUSH); if (!t.isAlive()) continue; }
            if (take(e, false) != null && e instanceof LivingEntity) SpeedMoves.sound(p, e.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .5F, 1.6F);
        }
    }
    private static double off(Vec3 x, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a).multiply(1, 0, 1), r = x.subtract(a).multiply(1, 0, 1);
        double k = d.lengthSqr() < 1e-6 ? 0 : Math.clamp(r.dot(d) / d.lengthSqr(), 0, 1);
        return r.subtract(d.scale(k)).length();
    }

    private void drag() {
        double length = length();
        boolean surging = Sparks.SPARKS.surging(p);
        int i = 0, n = in.size();
        for (Caught c : List.copyOf(in)) {
            if (!in.contains(c)) continue;
            Entity e = c.e;
            if (!e.isAlive() || e.level() != level || e.isPassenger()) { in.remove(c); dirty = true; continue; }
            long held = now(p) - c.since;
            if (c.willing ? e instanceof ServerPlayer q && !q.isShiftKeyDown() && held > 6 || pace < WakeGeometry.JOG && held > 10 : !c.tied && !surging && held >= (e instanceof ServerPlayer ? WakeGeometry.PERSON : WakeGeometry.OFF_FEET)) { feet(c); continue; }
            if (e instanceof ServerPlayer q && !c.willing && q.isShiftKeyDown() && held > 6) { feet(c); continue; }
            c.back += Math.clamp(WakeGeometry.place(i++, n, length) - c.back, -.6, 1.6);
            Vec3 want = trail.towed(c.back, way);
            if (want == null) continue;
            pull(c, want.add(0, e instanceof LivingEntity && !c.willing ? .3 : .1, 0));
        }
        if (SpeedMoves.has(p, SpeedSkills.PILE_UP)) pileUp();
    }
    /** Towards its place, and through nothing that's in the way. */
    private void pull(Caught c, Vec3 want) {
        Entity e = c.e;
        e.resetFallDistance();
        if (e instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); }
        if (e instanceof Creeper creeper) creeper.setSwellDir(-1);
        // A person's own game moves them, by the same sums ({@code client/ClientWakes}).
        if (e instanceof ServerPlayer q && q.connection != null && level.players().contains(q)) return;
        Vec3 v = want.subtract(e.position());
        double far = v.length();
        if (far > 3.8) v = v.scale(3.8 / far);
        Vec3 got = SpeedService.swept(e, v).subtract(e.position());
        // A step up is no wall.
        if (got.lengthSqr() < v.lengthSqr() * .5) {
            Vec3 over = SpeedService.sweptFrom(e, e.position().add(0, 1.05, 0), v.multiply(1, 0, 1), at -> true, true).subtract(e.position());
            if (SpeedService.safe(e, e.position().add(0, 1.05, 0)) && over.horizontalDistanceSqr() > got.horizontalDistanceSqr() + .05) got = over;
        }
        if (far > .8 && got.lengthSqr() < v.lengthSqr() * .09) {
            if (++c.stuck > 4 && far > 2.5) { hitSomething(c); return; }
        } else c.stuck = 0;
        if (got.horizontalDistance() > .5) swings(c, got);
        if (e instanceof Projectile || e instanceof ItemEntity || e instanceof ExperienceOrb) e.setNoGravity(false);
        // Put there outright. At a full run the ground they're over has only just loaded, and nothing there takes a turn of its own yet, so
        // left to their own legs they'd fall further behind every tick.
        e.setPos(e.position().add(got));
        e.setDeltaMovement(e instanceof LivingEntity ? Vec3.ZERO : got.scale(.05));
        e.hasImpulse = true;
    }
    /** It's met a wall on the way, and the wake's gone on without it. */
    private void hitSomething(Caught c) {
        in.remove(c); dirty = true;
        AGAIN.put(c.e.getUUID(), now(p) + WakeGeometry.AGAIN);
        if (!(c.e instanceof LivingEntity t) || c.willing) return;
        StyleHits.hurt(p, t, WakeGeometry.KNOCK);
        t.setDeltaMovement(Vec3.ZERO);
        SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(t), SpeedMoves.middle(t).add(way), 1, t);
        SpeedMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .8F, .8F);
    }
    /** What's coming round a corner goes into whoever's standing there. */
    private void swings(Caught c, Vec3 going) {
        if (!(c.e instanceof LivingEntity t) || c.willing) return;
        for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(.35), o -> o != p && o != t && Casts.foe(p, o) && find(o) == null)) {
            if (met.getOrDefault(o.getUUID(), -1000L) > now(p) - 20) continue;
            met.put(o.getUUID(), now(p));
            StyleHits.hurt(p, o, WakeGeometry.BRUSH);
            StyleHits.shove(o, going.normalize().scale(.6).add(0, .25, 0));
            SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(o), SpeedMoves.middle(o).add(going.normalize()), .9, o);
        }
    }
    /** Two of them in the same place at the same time. */
    private void pileUp() {
        long now = now(p);
        List<LivingEntity> t = foes(p);
        for (int a = 0; a < t.size(); a++) for (int b = a + 1; b < t.size(); b++) {
            LivingEntity x = t.get(a), y = t.get(b);
            if (!x.getBoundingBox().inflate(.12).intersects(y.getBoundingBox())) continue;
            long key = ((long) Math.min(x.getId(), y.getId()) << 32) | Math.max(x.getId(), y.getId());
            if (bumped.getOrDefault(key, -100L) > now - 15) continue;
            bumped.put(key, now);
            StyleHits.hurt(p, x, 2); StyleHits.hurt(p, y, 2);
            SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(x).lerp(SpeedMoves.middle(y), .5), SpeedMoves.middle(y), .7, null);
        }
        if (bumped.size() > 80) bumped.values().removeIf(at -> at < now - 40);
    }

    // ---- Letting go
    /** It's found its feet, or it's been put down on them. */
    private void feet(Caught c) {
        in.remove(c); dirty = true;
        AGAIN.put(c.e.getUUID(), now(p) + (c.willing ? 10 : WakeGeometry.AGAIN));
        set(c.e, way.scale(Math.min(pace, 2) * .2));
        if (c.e instanceof ServerPlayer q) StyleMotion.cushion(q, 40);
    }
    /** Everybody's put down, gently. */
    int ease() {
        int n = in.size();
        for (Caught c : List.copyOf(in)) feet(c);
        tell();
        return n;
    }
    /** Friends down on their feet; whatever isn't one is handed over to be thrown. */
    List<Caught> empty() {
        List<Caught> gone = new ArrayList<>();
        for (Caught c : List.copyOf(in)) if (c.willing) feet(c); else { gone.add(c); AGAIN.put(c.e.getUUID(), now(p) + WakeGeometry.AGAIN); }
        in.clear();
        tell();
        return gone;
    }
    /** Just this one, and it's still going. */
    boolean let(Entity e) {
        Caught c = find(e);
        if (c == null) return false;
        in.remove(c); dirty = true;
        AGAIN.put(e.getUUID(), now(p) + WakeGeometry.AGAIN);
        return true;
    }
    void leave(Entity e) { Caught c = find(e); if (c != null) feet(c); }
    static void set(Entity e, Vec3 v) { if (e instanceof LivingEntity t) StyleHits.shove(t, v); else StyleMotion.push(e, v); }
    private void drop() { for (Caught c : in) set(c.e, c.e.getDeltaMovement().scale(.2)); in.clear(); tell(); }

    /** The runner's gone {@code to} all at once, on their own feet: the way there's part of the way they ran. */
    static void burst(ServerPlayer p, Vec3 to, double pace) {
        Wake w = of(p);
        Vec3 from = w.trail.last();
        w.trail.burst(to);
        if (from != null && from.subtract(to).horizontalDistanceSqr() > .04) w.way = to.subtract(from).multiply(1, 0, 1).normalize();
        w.pace = Math.max(w.pace, pace);
    }
    /** Hands the whole of it to a friend: they can stop with it, for five seconds. */
    static void lend(ServerPlayer p, ServerPlayer friend) {
        Wake mine = has(p);
        if (mine == null || mine.in.isEmpty()) return;
        Wake theirs = of(friend);
        theirs.lentUntil = now(p) + 100;
        theirs.pace = Math.max(theirs.pace, mine.pace);
        theirs.way = mine.way;
        for (Caught c : List.copyOf(mine.in)) if (!c.willing && theirs.in.size() < WakeGeometry.MOST) { mine.in.remove(c); Caught d = theirs.take(c.e, false); if (d != null) d.tied = true; }
        mine.tell(); theirs.tell();
    }
    static boolean lent(ServerPlayer p) { Wake w = has(p); return w != null && w.lentUntil >= now(p) && !w.in.isEmpty(); }

    private void tell() {
        told = now(p); dirty = false;
        WakePayload.send(p, in.stream().map(c -> new WakePayload.One(c.e.getId(), (float) c.back, c.willing)).toList(), Sparks.SPARKS.surging(p));
        Sparks.SPARKS.sync(p, false);
    }
    static void shake(ServerPlayer p, Vec3 at, float how) { CameraShakePayload.sendAround(p.serverLevel(), at, 12, how, 6); }
}
