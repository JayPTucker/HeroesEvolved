package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.overgrowth.GrowingOnMe;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.entity.CarryGeometry;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.mixin.JumpingAccess;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;

/**
 * What is on a Heavyweight, in the order it was picked up, and the one number every move asks for: {@link #weight}. Each
 * thing rides them on its own {@link HeftEntity}. A creature isn't switched off, only held ({@link Captives}); a player
 * keeps their hands and their powers, and gets out by jumping. A boss is never in here.
 */
public final class Load {
    public enum Kind { FOE, FRIEND, THING, BLOCK, TREE, SLAB }

    public static final class Held {
        public final ServerPlayer owner;
        public final Kind kind;
        /** Who or what it is; null when it is made of blocks. */
        public final Entity body;
        public final HeftEntity heft;
        int weight;
        /** A tree with its roots in this, or null: it is what this weighs, how far this reaches, and what is left of it on the ground. */
        GrowingOnMe grows;
        final HeftShape shape;
        final Ground.Hole hole;
        /** A chest or a furnace, with everything in it ({@link Stored}), or null. */
        final UUID stored;
        final long since;
        long until = Long.MAX_VALUE;
        private boolean jumped;
        /** An arm caught as it swung: whoever it belongs to stays on their feet beside the holder. */
        boolean arm;
        Held(ServerPlayer owner, Kind kind, Entity body, HeftEntity heft, int weight, HeftShape shape, Ground.Hole hole, UUID stored) {
            this.owner = owner; this.kind = kind; this.body = body; this.heft = heft; this.weight = weight; this.shape = shape; this.hole = hole; this.stored = stored;
            since = owner.serverLevel().getGameTime();
        }
        public int weight() { return weight; }
        public GrowingOnMe grows() { return grows; }
        public LivingEntity living() { return body instanceof LivingEntity t ? t : null; }
        public Vec3 middle() { return heft.middle(1); }
        double half() { return heft.half(); }
        /** How far from its middle it reaches out, for a hit. */
        double reach() { return grows != null ? grows.reach() : body != null ? Math.max(body.getBbWidth(), body.getBbHeight()) / 2 : Math.clamp(shape.reach(), .5, 3.2); }
        BlockState material() { return shape.empty() ? null : shape.first(); }
    }

    private static final class State {
        final ServerPlayer p;
        final List<Held> held = new ArrayList<>();
        /** The most held at once since One More began: letting go doesn't empty you. */
        int peak;
        long lightUntil = -1000, changedAt = -1000;
        State(ServerPlayer p) { this.p = p; }
    }
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, Held> BY_BODY = new HashMap<>();
    /** When a player who got free may be taken hold of again. */
    private static final Map<UUID, Long> FREE = new HashMap<>();

    private Load() {}

    private static State state(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null || s.p != p) { s = new State(p); STATES.put(p.getUUID(), s); }
        return s;
    }

    // ---- Asking

    public static List<Held> of(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s == null || s.p != p ? List.of() : List.copyOf(s.held); }
    public static boolean empty(ServerPlayer p) { return of(p).isEmpty(); }
    /** The last thing picked up, a friend only when there is nothing else: what Hurl throws first. */
    public static Held last(ServerPlayer p) {
        List<Held> all = of(p);
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).kind != Kind.FRIEND) return all.get(i);
        return all.isEmpty() ? null : all.getLast();
    }
    /** Something to hit with or hide behind: never a friend. */
    public static Held tool(ServerPlayer p) { Held h = last(p); return h == null || h.kind == Kind.FRIEND ? null : h; }
    public static Held heldBy(Entity body) { return BY_BODY.isEmpty() ? null : BY_BODY.get(body.getUUID()); }
    public static ServerPlayer holder(Entity body) { Held h = heldBy(body); return h == null ? null : h.owner; }
    public static boolean holds(ServerPlayer p, Entity body) { Held h = heldBy(body); return h != null && h.owner == p; }

    /** What is really on them. */
    public static int lifted(ServerPlayer p) { int w = 0; for (Held h : of(p)) w += h.weight; return w; }
    /** What they weigh: what every blow, wall and landing asks. During One More it counts twice, and letting go doesn't lower it. */
    public static int weight(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null || s.p != p) return HeavyweightNodes.shared(p);
        int w = lifted(p) + HeavyweightNodes.shared(p);
        // Wait for It: what hasn't caught up with them yet isn't on them.
        return Weights.WEIGHTS.surging(p) ? 2 * Math.max(w, s.peak) : Math.max(0, w - WaitForIt.late(p));
    }
    public static int capacity(ServerPlayer p) { return HeavyweightUltimates.ManyHands.lent(p) && !NewPowers.wields(p, NewPowers.HEAVYWEIGHT) ? LENT : (int) Weights.WEIGHTS.capacity(p); }
    /** What a friend's hands hold while Many Hands lasts: any one thing. */
    private static final int LENT = 4;
    /** What more there is a place for; and every one of a Duplicator beside them can take an end of something. */
    public static int room(ServerPlayer p) { return capacity(p) * (Weights.WEIGHTS.surging(p) ? 2 : 1) + com.jayptucker.heroesevolved.duplication.Reactions.hands(p) - lifted(p); }
    /** Room for one thing of {@code weight}: The Big One lets empty hands take twice what they have places for. */
    public static boolean fits(ServerPlayer p, int weight) {
        return weight <= room(p) || HeavyweightService.has(p, "the_big_one") && empty(p) && weight <= 2 * capacity(p);
    }
    /** How long the same load has been on them. */
    static int steady(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s == null || s.held.isEmpty() ? 0 : (int) (p.serverLevel().getGameTime() - s.changedAt); }

    public static boolean light(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s != null && s.p == p && p.serverLevel().getGameTime() < s.lightUntil; }
    static int lightLeft(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s == null ? 0 : (int) Math.max(0, s.lightUntil - p.serverLevel().getGameTime()); }
    /** The two seconds after letting go. */
    static void lighten(ServerPlayer p) {
        if (Weights.WEIGHTS.surging(p)) return;
        state(p).lightUntil = p.serverLevel().getGameTime() + LIGHT_TICKS;
        HeavyweightService.flag(p, HeavyweightService.LIGHT, true);
    }
    /** And not a tick more of it. */
    static void unlighten(ServerPlayer p) { State s = state(p); if (s.lightUntil > 0) s.lightUntil = p.serverLevel().getGameTime(); }
    static void peak(ServerPlayer p, boolean on) { State s = state(p); s.peak = on ? lifted(p) : 0; }

    /** Why {@code e} can't be picked up by {@code p}, as a language key; empty when it can't and there is nothing to say; null when it can. */
    static String refuses(ServerPlayer p, Entity e, boolean gently) {
        if (e == null || e == p || !e.isAlive() || e.isRemoved() || e.isSpectator() || e instanceof HeftEntity || e.level() != p.level()) return "";
        boolean living = e instanceof LivingEntity;
        if (!living && !(e instanceof net.minecraft.world.entity.vehicle.VehicleEntity) && !(e instanceof net.minecraft.world.entity.item.PrimedTnt)) return "";
        if (e.getType().is(Weighing.NEVER) || living && Casts.boss((LivingEntity) e)) return "heavyweight.heroesevolved.never";
        if (heldBy(e) != null || e.getVehicle() instanceof net.minecraft.world.entity.player.Player || e.getVehicle() instanceof com.jayptucker.heroesevolved.entity.CarryAnchorEntity) return "";
        if (com.jayptucker.heroesevolved.entity.EntityCarryService.isBeingCarried(e)
                || com.jayptucker.heroesevolved.entity.EntityCarryService.belongsElsewhere(p, e)) return "heavyweight.heroesevolved.not_yours";
        if (com.jayptucker.heroesevolved.vibe.VibeVisions.ghost(p)) return "";
        // Whoever is down, asleep in a bed or walking the between isn't there to be lifted.
        if (living && ((LivingEntity) e).isSleeping() || com.jayptucker.heroesevolved.worldwalking.Exile.is(e)) return "";
        boolean friend = living && Allies.allied(p, e);
        if (friend && !gently) return "heavyweight.heroesevolved.friend";
        if (e instanceof ServerPlayer other && !friend) {
            if (Allies.spares(p, other)) return "";
            if (p.serverLevel().getGameTime() < FREE.getOrDefault(other.getUUID(), Long.MIN_VALUE)) return "heavyweight.heroesevolved.just_free";
        }
        return null;
    }

    // ---- Picking up

    /** Takes {@code e} up from where it is. Null if there is no room or it can't be. */
    public static Held take(ServerPlayer p, Entity e, boolean gently) {
        if (refuses(p, e, gently) != null) return null;
        int weight = Weighing.of(e);
        boolean friend = e instanceof LivingEntity && Allies.allied(p, e);
        if (friend && HeavyweightService.has(p, "piggyback")) weight = 2;
        if (!fits(p, weight) && !(friend && room(p) >= 1)) return null;
        if (e.isPassenger()) e.stopRiding();
        Kind kind = friend ? Kind.FRIEND : e instanceof LivingEntity ? Kind.FOE : Kind.THING;
        HeftEntity heft = new HeftEntity(ModEntities.HEFT.get(), p.level());
        Held held = new Held(p, kind, e, heft, weight, HeftShape.NONE, null, null);
        if (e instanceof ServerPlayer && kind == Kind.FOE) held.until = p.serverLevel().getGameTime() + PLAYER_HELD;
        else if (kind == Kind.FOE) held.until = p.serverLevel().getGameTime() + FOE_HELD;
        return put(p, held, e.getBoundingBox().getCenter()) ? held : null;
    }

    /** Takes up something made of blocks, whose middle lay at {@code from}. */
    static Held take(ServerPlayer p, Kind kind, HeftShape shape, int weight, Vec3 from, Ground.Hole hole, UUID stored) {
        HeftEntity heft = new HeftEntity(ModEntities.HEFT.get(), p.level());
        heft.shape(shape);
        Held held = new Held(p, kind, null, heft, weight, shape, hole, stored);
        return put(p, held, from) ? held : null;
    }

    /** What the first thing that ever came down on them is caught in ({@link HeavyweightWakes}): there is room for it whatever it weighs, and it is overhead at once. */
    static Held caught(ServerPlayer p, Entity e, HeftShape shape, int weight, Vec3 middle) {
        if (e != null && e.isPassenger()) e.stopRiding();
        HeftEntity heft = new HeftEntity(ModEntities.HEFT.get(), p.level());
        if (e == null) heft.shape(shape);
        Held held = new Held(p, e == null ? Kind.SLAB : Kind.FOE, e, heft, Math.max(3, weight), e == null ? shape : HeftShape.NONE, null, null);
        if (!put(p, held, middle)) return null;
        heft.settled();
        return held;
    }

    /** A ball of roots with a tree on it, held overhead ({@code overgrowth/GrowingOnMe}). Null if there is no room for it. */
    public static Held sprout(ServerPlayer p, GrowingOnMe grows, int weight, Vec3 from) {
        if (!fits(p, weight)) return null;
        HeftEntity heft = new HeftEntity(ModEntities.HEFT.get(), p.level());
        HeftShape ball = HeftShape.one(net.minecraft.world.level.block.Blocks.ROOTED_DIRT.defaultBlockState());
        heft.shape(ball);
        Held held = new Held(p, Kind.BLOCK, null, heft, weight, ball, null, null);
        held.grows = grows;
        return put(p, held, from) ? held : null;
    }
    /** It weighs something else now. */
    public static void weigh(Held h, int weight) {
        if (h.weight == weight) return;
        h.weight = weight;
        h.heft.weigh(weight);
        if (Weights.WEIGHTS.surging(h.owner)) { State s = state(h.owner); s.peak = Math.max(s.peak, lifted(h.owner)); }
        changed(h.owner);
    }
    /** Down on one knee, and everything they held on the ground round them. */
    public static void buckles(ServerPlayer p, int ticks) { OneMore.buckle(p, ticks, Math.max(2, lifted(p))); }

    /** Half the height it takes up as it is held: a person lies over a shoulder, a sheep stands on your hands. */
    static double half(Held h) {
        if (h.body == null) return h.shape.half();
        return lies(h.body) ? h.body instanceof net.minecraft.world.entity.animal.IronGolem ? .36 : .14 : h.body.getBbHeight() / 2;
    }
    /** Whether a body is drawn lying down when it is held. */
    public static boolean lies(Entity body) { return CarryGeometry.biped(body) || body instanceof net.minecraft.world.entity.animal.IronGolem
            || body instanceof net.minecraft.world.entity.monster.Creeper || body instanceof net.minecraft.world.entity.monster.EnderMan; }

    private static boolean put(ServerPlayer p, Held held, Vec3 from) {
        State s = state(p);
        ServerLevel level = p.serverLevel();
        s.held.add(held);
        int seat = seats(s, held);
        held.heft.setPos(from);
        held.heft.bind(p, held.body, seat, held.weight, half(held), stacked(s, held), from);
        if (!level.addFreshEntity(held.heft) || !held.heft.startRiding(p, true) || held.body != null && !held.body.startRiding(held.heft, true)) {
            s.held.remove(held); held.heft.loosen(); held.heft.discard();
            if (held.hole != null) held.hole.close(1);
            if (held.stored != null) Stored.back(level, held.stored);
            return false;
        }
        if (held.body != null) BY_BODY.put(held.body.getUUID(), held);
        if (held.living() != null && held.kind == Kind.FOE && !(held.body instanceof ServerPlayer)) Captives.hold(p, held.living(), Captives.How.HELD, 40);
        s.changedAt = level.getGameTime();
        if (Weights.WEIGHTS.surging(p)) s.peak = Math.max(s.peak, lifted(p));
        s.lightUntil = -1000;
        changed(p);
        return true;
    }

    /** Which seat it takes: the first friend astride, a big thing overhead, anything else a free shoulder, and then on the pile. */
    private static int seats(State s, Held h) {
        if (h.kind == Kind.FRIEND && s.held.stream().noneMatch(o -> o != h && o.heft.seat() == RIDER)) return RIDER;
        boolean big = h.grows != null || h.kind == Kind.SLAB || h.kind != Kind.TREE && h.weight >= 3 || h.body != null && !lies(h.body) && h.body.getBbWidth() > 1.05;
        if (!big) for (int seat : new int[]{OFF, MAIN}) if (s.held.stream().noneMatch(o -> o != h && o.heft.seat() == seat)) return seat;
        return OVER;
    }
    /** How high the pile overhead is under {@code h}, a friend on the shoulders counted. */
    private static double stacked(State s, Held h) {
        double high = 0;
        for (Held o : s.held) {
            if (o == h) break;
            if (o.heft.seat() == OVER) high += 2 * half(o) + .04;
        }
        return high;
    }

    // ---- Letting go

    /** Takes {@code h} off the pile; its body, or its shape, is the caller's to throw or set down. False if it wasn't held any more. */
    static boolean loose(Held h, boolean light) {
        State s = STATES.get(h.owner.getUUID());
        if (s == null || !s.held.remove(h)) return false;
        Vec3 at = h.middle();
        if (h.body != null) {
            BY_BODY.remove(h.body.getUUID());
            if (h.living() != null) Captives.free(h.living());
            h.heft.loosen();
            h.body.stopRiding();
            if (h.body instanceof ServerPlayer && h.kind == Kind.FOE) FREE.put(h.body.getUUID(), h.owner.serverLevel().getGameTime() + PLAYER_FREE);
            h.heft.stopRiding(); h.heft.discard();
            place(h.body, h.owner, at.subtract(0, h.body.getBbHeight() / 2, 0));
        } else {
            h.heft.loosen(); h.heft.stopRiding();
            h.heft.setPos(at.subtract(0, h.heft.half(), 0));
        }
        reseat(s);
        s.changedAt = h.owner.serverLevel().getGameTime();
        if (light && h.kind != Kind.FRIEND) lighten(h.owner);
        changed(h.owner);
        return true;
    }

    /** Puts a body where it fits, nearest {@code feet} first: never inside a wall its holder stood against. */
    static void place(Entity body, ServerPlayer owner, Vec3 feet) {
        if (body.level() != owner.level()) return;
        Vec3 spot = owner.position();
        for (Vec3 at : new Vec3[]{feet, feet.add(0, .5, 0), feet.lerp(owner.position(), .5), owner.position().add(0, .1, 0)}) {
            AABB box = body.getBoundingBox().move(at.subtract(body.position())).deflate(.02);
            if (body.level().noCollision(body, box)) { spot = at; break; }
        }
        if (body instanceof ServerPlayer other) com.jayptucker.heroesevolved.combat.StyleHits.blink(other, spot);
        else body.moveTo(spot.x, spot.y, spot.z, body.getYRot(), body.getXRot());
        body.resetFallDistance();
    }

    /** What is left moves down the pile, and off it onto a shoulder that is free. */
    private static void reseat(State s) {
        for (Held h : s.held) h.heft.reseat(h.heft.seat() == OVER ? seats(s, h) : h.heft.seat(), stacked(s, h));
    }
    /** Turns what is held for a while: a shield in front, something to land on underneath. */
    static void turn(Held h, int seat) {
        State s = STATES.get(h.owner.getUUID());
        if (s == null || !s.held.contains(h)) return;
        h.heft.reseat(seat, 0);
    }
    static void home(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        for (Held h : s.held) if (h.heft.seat() == FRONT || h.heft.seat() == UNDER) { int seat = seats(s, h); h.heft.reseat(seat, seat == OVER ? stacked(s, h) : 0); }
        reseat(s);
    }

    /** Lets go of it where it is: a body stands, a block crumbles and its hole fills in. */
    public static void drop(Held h) {
        if (!loose(h, true)) return;
        if (h.body instanceof ServerPlayer other) com.jayptucker.heroesevolved.combat.StyleMotion.cushion(other, 60);
        if (h.body == null) spill(h, h.heft.position());
        h.heft.discard();
    }
    /** A thing made of blocks is no more: its hole fills in at once, a chest goes home. */
    static void spill(Held h, Vec3 at) {
        if (h.grows != null) { h.grows.roots(at); return; }
        if (h.hole != null) h.hole.close(20);
        if (h.stored != null) Stored.back(h.owner.serverLevel(), h.stored);
        BlockState of = h.material();
        if (of != null) h.owner.serverLevel().sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, of),
                at.x, at.y + .4, at.z, 18, .35, .3, .35, .05);
    }
    public static void dropAll(ServerPlayer p) { for (Held h : of(p)) drop(h); }

    /** Sets one thing made of blocks down for good at {@code at}: it is the player's now, and nothing goes back. */
    static boolean set(Held h, BlockPos at) {
        ServerPlayer p = h.owner;
        ServerLevel level = p.serverLevel();
        if (h.kind != Kind.BLOCK || h.shape.empty()) return false;
        if (h.grows != null) { if (!loose(h, true)) return false; h.grows.roots(Vec3.atBottomCenterOf(at)); h.heft.discard(); return true; }
        BlockState state = h.shape.first();
        if (!level.getBlockState(at).canBeReplaced() || !level.getEntitiesOfClass(LivingEntity.class, new AABB(at), t -> t != p && !holds(p, t)).isEmpty()) return false;
        if (h.stored != null) {
            if (!WorldMutationPolicy.canEdit(p, level, at)) return false;
            if (!loose(h, true)) return false;
            Stored.down(level, h.stored, at);
        } else if (Ground.copied(level, at) || !p.mayBuild() || h.hole == null) {
            // Nothing real is built in a story's place, or with a block nobody took up (a piece of the ground under a
            // boss, {@link TakeHold#rug}): it stands there as cover for a while. Kept, it would be a second one.
            if (!loose(h, true)) return false;
            if (h.hole != null) h.hole.close(GROUND_BACK);
            com.jayptucker.heroesevolved.cryo.TemporaryBlocks.place(level, at, state, GROUND_BACK, p);
        } else {
            BlockState fits = net.minecraft.world.level.block.Block.updateFromNeighbourShapes(state, level, at);
            if (fits.isAir() || !WorldMutationPolicy.place(p, level, at, fits)) return false;
            if (!loose(h, true)) return false;
            if (h.hole != null) h.hole.keep();
        }
        h.heft.discard();
        return true;
    }

    private static void changed(ServerPlayer p) {
        HeavyweightService.changed(p);
        Weights.WEIGHTS.refresh(p);
    }

    // ---- Every tick

    static void tick() {
        for (State s : List.copyOf(STATES.values())) {
            ServerPlayer p = s.p;
            long now = p.serverLevel().getGameTime();
            if (!p.isAlive() || p.isRemoved() || !NewPowers.wields(p, NewPowers.HEAVYWEIGHT) && !HeavyweightUltimates.ManyHands.lent(p)) { dropAll(p); if (p.isRemoved()) STATES.remove(p.getUUID()); continue; }
            for (Held h : List.copyOf(s.held)) {
                if (h.heft.isRemoved() || h.heft.getVehicle() != p || h.body != null && (!h.body.isAlive() || h.body.isRemoved() || h.body.getVehicle() != h.heft)) { gone(h); continue; }
                LivingEntity t = h.living();
                if (t == null) continue;
                t.resetFallDistance();
                if (h.kind == Kind.FRIEND) continue;
                if (t instanceof ServerPlayer other) {
                    boolean jump = ((JumpingAccess) other).heroes$jumping();
                    if (jump && !h.jumped) { h.until -= PLAYER_KICK; HeavyweightService.struggles(h); }
                    h.jumped = jump;
                } else if (now % 10 == 0) Captives.hold(p, t, Captives.How.HELD, 40);
                if (now >= h.until) { wriggle(h); }
            }
            if (s.lightUntil > 0 && now >= s.lightUntil) { s.lightUntil = -1000; HeavyweightService.flag(p, HeavyweightService.LIGHT, false); }
        }
    }
    /** It got out by itself: off to the side, and you stagger a little. */
    private static void wriggle(Held h) {
        Vec3 side = com.jayptucker.heroesevolved.combat.StyleHits.right(com.jayptucker.heroesevolved.combat.StyleHits.level(h.owner));
        LivingEntity t = h.living();
        drop(h);
        if (t != null) com.jayptucker.heroesevolved.combat.StyleMotion.push(t, side.scale(.35).add(0, .3, 0));
        HeavyweightService.say(h.owner, "heavyweight.heroesevolved.got_out");
    }
    /** Killed, carried off or hopped down: only the place it had is left. */
    private static void gone(Held h) {
        State s = STATES.get(h.owner.getUUID());
        if (s == null || !s.held.remove(h)) return;
        if (h.body != null) { BY_BODY.remove(h.body.getUUID()); if (h.living() != null) Captives.free(h.living(), h.owner); if (h.body.getVehicle() == h.heft) h.body.stopRiding(); }
        else spill(h, h.owner.position());
        h.heft.loosen(); h.heft.stopRiding(); h.heft.discard();
        if (h.body instanceof ServerPlayer && h.kind == Kind.FOE) FREE.put(h.body.getUUID(), h.owner.serverLevel().getGameTime() + PLAYER_FREE);
        reseat(s);
        s.changedAt = h.owner.serverLevel().getGameTime();
        if (h.kind != Kind.FRIEND) lighten(h.owner);
        changed(h.owner);
    }

    static void forget(ServerPlayer p) {
        Held on = heldBy(p);
        if (on != null) drop(on);
        dropAll(p);
        STATES.remove(p.getUUID());
    }
    static void clear() {
        for (State s : List.copyOf(STATES.values())) for (Held h : List.copyOf(s.held)) drop(h);
        STATES.clear(); BY_BODY.clear(); FREE.clear();
    }
    static long time(ServerPlayer p) { return Reserve.now(p); }
}
