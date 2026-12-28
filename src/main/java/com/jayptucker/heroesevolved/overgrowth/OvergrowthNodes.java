package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/** What the four branches of Overgrowth's tree do: the moves that go on a key, and what the plants ask about. */
public final class OvergrowthNodes {
    public static final int MAST_TICKS = 120, PERENNIAL_EVERY = 200, SEED_LASTS = 6000, SEED_SHUTS = 40, SLEEP = 80;
    public static final float SEED_OPENS = 8;

    private static final class State { ServerPlayer p; long mastUntil = -1000, perennialAt = -1000, stillSince; Vec3 still = Vec3.ZERO; }
    private static final Map<UUID, State> STATES = new HashMap<>();
    private record Seed(ServerPlayer by, long until) {}
    private static final Map<UUID, Seed> SEEDS = new HashMap<>();
    /** Whoever fell asleep among poppies: until when, and who planted them. */
    private record Slept(ServerPlayer by, long until) {}
    private static final Map<UUID, Slept> ASLEEP = new HashMap<>();

    private OvergrowthNodes() {}

    private static State state(ServerPlayer p) {
        State s = STATES.computeIfAbsent(p.getUUID(), id -> new State());
        if (s.p != p) { s.p = p; s.stillSince = Reserve.now(p); s.still = p.position(); }
        return s;
    }

    // ---- The moves on a key

    static boolean canUse(ServerPlayer p, String node) {
        return switch (node) {
            case "quills" -> { boolean any = BARK.has(p, 2); if (!any) say(p, "overgrowth.heroesevolved.bare"); yield any; }
            case "pocket_seed" -> { boolean any = friend(p) != null; if (!any) say(p, "overgrowth.heroesevolved.no_friend"); yield any; }
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "quills" -> quills(p);
            case "trellis" -> trellis(p);
            case "knot" -> Tendril.knot(p);
            case "poppies" -> poppies(p);
            case "pocket_seed" -> pocketSeed(p);
            case "mast_year" -> mastYear(p);
            default -> false;
        };
    }

    /** Quills: two rings of your own bark go out as thorns, all round. */
    private static boolean quills(ServerPlayer p) {
        if (!BARK.surging(p)) { BARK.spend(p, 2); BARK.sync(p, true); }
        Vec3 at = p.position().add(0, 1.1, 0);
        pose(p, ArmPose.OG_QUILLS, 16);
        later(p, 3, () -> {
            show(p, Piece.OG_QUILLS, at, at.add(StyleHits.level(p)), 3.4, p);
            sound(p, at, SoundEvents.CROSSBOW_SHOOT, 1, 1.3F);
            sound(p, at, SoundEvents.WOOD_BREAK, .8F, 1.4F);
            for (LivingEntity t : StyleHits.foes(p, at, 3.6)) {
                OvergrowthService.strike(p, t, damage(p, 6), at, 1);
                Casts.hurl(p, t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(1.05).add(0, .34, 0), 2);
            }
        });
        return true;
    }

    /** Trellis: vines up the wall you look at, for anyone to climb; over a gap, a net to walk on. */
    private static boolean trellis(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(14)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.MISS && hit.getDirection().getAxis().isHorizontal()) {
            Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal()), foot = ground(p, hit.getLocation().add(normal.scale(.3)).add(0, .2, 0));
            foot = new Vec3(hit.getLocation().x, Math.max(foot.y, hit.getLocation().y - 12), hit.getLocation().z).add(normal.scale(.06));
            double up = 0;
            while (up < 12 && !p.level().getBlockState(net.minecraft.core.BlockPos.containing(foot.add(0, up + .5, 0).subtract(normal.scale(.5)))).getCollisionShape(p.level(), net.minecraft.core.BlockPos.containing(foot.add(0, up + .5, 0).subtract(normal.scale(.5)))).isEmpty()) up++;
            if (up < 2) { say(p, "overgrowth.heroesevolved.no_wall"); return false; }
            pose(p, ArmPose.OG_RAISE, 18);
            Garden.plant(new Trellis(p, foot, normal, List.of(foot, foot.add(0, up, 0)), 2.6, false));
            return true;
        }
        Vec3 way = StyleHits.level(p), from = ground(p, p.position().add(0, .3, 0)).add(way.scale(.4));
        // Out over nothing: as far as the other side, or twelve blocks.
        if (Math.abs(from.y - p.getY()) > 1.5 && p.onGround()) from = p.position().add(way.scale(.4));
        double far = 12;
        for (double d = 2.5; d < 12; d += .5) {
            Vec3 g = ground(p, from.add(way.scale(d)).add(0, .8, 0));
            if (Math.abs(g.y - from.y) < .7 && gap(p, from, way, d)) { far = d + .6; break; }
        }
        if (!gap(p, from, way, far)) { say(p, "overgrowth.heroesevolved.no_wall"); return false; }
        pose(p, ArmPose.OG_REACH, 18);
        Garden.plant(new Trellis(p, from.add(0, .02, 0), way, List.of(from.add(0, .02, 0), from.add(way.scale(far)).add(0, .02, 0)), 3, true));
        return true;
    }
    private static boolean gap(ServerPlayer p, Vec3 from, Vec3 way, double d) {
        for (double k = 1; k < d; k += .75) if (from.y - ground(p, from.add(way.scale(k)).add(0, .3, 0)).y > 1.4) return true;
        return false;
    }
    public static final class Trellis extends Plant {
        Trellis(ServerPlayer p, Vec3 root, Vec3 dir, List<Vec3> path, double wide, boolean net) {
            super(p, Kind.TRELLIS, root, dir); this.path = path; size = wide;
            if (net) state |= GrowthGeometry.NET;
            sound(p, root, SoundEvents.VINE_PLACE, 1.4F, .8F);
        }
        @Override protected int stays() { return 1200; }
        @Override protected List<AABB> body() { return List.of(new AABB(path.getFirst(), path.getLast()).inflate(.3)); }
        @Override protected void strike(Aim aim, double k) {}
    }

    /** Poppies: whoever hostile walks in slows, nods, and falls asleep. */
    private static boolean poppies(ServerPlayer p) {
        Vec3 at = aimed(p, 16, 1.5);
        pose(p, ArmPose.OG_SOW_THROW, 14);
        for (Plant g : Garden.of(p)) if (g instanceof Poppies) g.wither(0);
        Garden.plant(new Poppies(p, at));
        sound(p, at, SoundEvents.AZALEA_LEAVES_PLACE, 1.2F, 1.3F);
        return true;
    }
    static final class Poppies extends Plant {
        static final double WIDE = 2.6;
        private final Map<UUID, Integer> nods = new HashMap<>();
        Poppies(ServerPlayer p, Vec3 at) { super(p, Kind.POPPIES, at, StyleHits.level(p)); size = WIDE; }
        @Override protected List<AABB> body() { return List.of(new AABB(root, root).inflate(WIDE, 0, WIDE).expandTowards(0, .7, 0)); }
        @Override protected int stays() { return 200; }
        @Override protected boolean live() {
            if (age < 8 || age % 5 != 0) return true;
            for (LivingEntity t : StyleHits.foes(p, root.add(0, .5, 0), WIDE + .5)) {
                if (GrowthGeometry.flat(t.position(), root) > WIDE + .2) continue;
                int n = nods.merge(t.getUUID(), 5, Integer::sum);
                if (n < 0) continue;
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, Math.min(3, n / 10), false, false, false), p);
                if (n < 30) continue;
                nods.put(t.getUUID(), -160);
                if (Captives.hold(p, t, Captives.How.HELD, SLEEP) == null) continue;
                OvergrowthNodes.ASLEEP.put(t.getUUID(), new Slept(p, level.getGameTime() + (t instanceof ServerPlayer ? SLEEP / 2 : SLEEP)));
                show(p, Piece.OG_SLEEP, t.position().add(0, t.getBbHeight() + .3, 0), t.position().add(0, t.getBbHeight() + 1.3, 0), 1, t, SLEEP);
                sound(p, t.position(), SoundEvents.FOX_SLEEP, 1, .8F);
            }
            return true;
        }
        @Override protected void strike(Aim aim, double k) {
            for (LivingEntity t : StyleHits.foes(p, root, WIDE + .4)) prick(p, t, damage(p, 4 * k));
            show(p, Piece.OG_BURST, root.add(0, .4, 0), root.add(0, 1.4, 0), WIDE, null, 2);
        }
    }
    /** The blow that wakes a sleeper: true once. */
    static boolean wakes(LivingEntity t) {
        Slept s = ASLEEP.remove(t.getUUID());
        if (s == null || t.level().getGameTime() >= s.until) return false;
        Captives.free(t, s.by);
        return true;
    }

    static LivingEntity friend(ServerPlayer p) { return Targeting.livingEntityInSight(p, 10, t -> t != p && Garden.friend(p, t)); }
    /** Pocket Seed: it waits on them until they are nearly down. */
    private static boolean pocketSeed(ServerPlayer p) {
        LivingEntity friend = friend(p);
        if (friend == null) return false;
        SEEDS.put(friend.getUUID(), new Seed(p, Reserve.now(p) + SEED_LASTS));
        pose(p, ArmPose.OG_SOW_THROW, 14);
        show(p, Piece.OG_THROWN, hand(p), Casts.centre(friend), .7, friend, GrowthGeometry.flight(hand(p).distanceTo(Casts.centre(friend))) << 2);
        sound(p, friend.position(), SoundEvents.CHERRY_WOOD_BUTTON_CLICK_ON, 1, 1.4F);
        if (friend instanceof ServerPlayer f) say(f, "overgrowth.heroesevolved.seed");
        return true;
    }
    /** They have just been hurt: below four hearts the seed opens, and bark closes over them for two seconds. */
    static void hurt(LivingEntity t) {
        Seed seed = SEEDS.get(t.getUUID());
        if (seed == null || !t.isAlive() || t.getHealth() >= SEED_OPENS) return;
        SEEDS.remove(t.getUUID());
        if (Reserve.now(seed.by) > seed.until || seed.by.isRemoved() || seed.by.level() != t.level()) return;
        Garden.plant(new Tree.Hollow(seed.by, ground(seed.by, t.position().add(0, .3, 0)), t, SEED_SHUTS));
        sound(seed.by, t.position(), SoundEvents.SPORE_BLOSSOM_PLACE, 1.4F, .8F);
    }

    private static boolean mastYear(ServerPlayer p) {
        state(p).mastUntil = Reserve.now(p) + MAST_TICKS;
        flag(p, MAST, true);
        pose(p, ArmPose.OG_MAST, 20);
        show(p, Piece.OG_MAST, p.position(), p.position().add(0, 1, 0), 1, p);
        sound(p, p.position(), SoundEvents.SPORE_BLOSSOM_PLACE, 1.4F, 1.1F);
        return true;
    }
    /** How many of whatever they plant come up. */
    static int threes(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s != null && Reserve.now(p) < s.mastUntil ? 3 : 1; }

    // ---- What the plants ask

    /** Ticks they have stood where they are. */
    static int stood(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s == null ? 0 : (int) (Reserve.now(p) - s.stillSince); }

    /** Perennial: what comes straight up again from the root of what is about to be picked; once every ten seconds. */
    static Plant perennial(Plant g) {
        ServerPlayer p = g.p;
        if (!has(p, "perennial") || !g.kind.counted || Reserve.now(p) < state(p).perennialAt) return null;
        Plant again = switch (g) {
            case Burr b -> b.on != null ? new Burr(p, b.on, b.off) : new Burr(p, b.root, b.dir);
            case Tendril t when t.kind == Kind.TENDRIL && t.on != null -> Tendril.leash(p, t.root, t.on);
            case Hedge h -> { Hedge up = new Hedge(p, h.root, h.dir, h.path); up.state |= h.state & GrowthGeometry.ROOF; yield up; }
            case Tree t when t.path.isEmpty() -> new Tree(p, t.root, t.dir, t.size);
            default -> null;
        };
        if (again != null) state(p).perennialAt = Reserve.now(p) + PERENNIAL_EVERY;
        return again;
    }

    /** Windfall: a fruit where something ripe was picked. */
    static void windfall(ServerPlayer p, Vec3 at) { Garden.plant(new Fruit(p, ground(p, at.add(0, .2, 0)))); }
    static final class Fruit extends Plant {
        Fruit(ServerPlayer p, Vec3 at) { super(p, Kind.FRUIT, at, new Vec3(0, 1, 0)); growth = GrowthGeometry.RIPE; }
        @Override protected List<AABB> body() { return List.of(); }
        @Override protected boolean live() {
            if (age < 12) return true;
            for (ServerPlayer f : level.players()) if (f.isAlive() && !f.isSpectator() && f.position().distanceToSqr(root) < 1.6 && (f.getHealth() < f.getMaxHealth() || f.getFoodData().needsFood())) {
                StyleOps.heal(f, 4);
                f.getFoodData().eat(3, .4F);
                sound(p, root, SoundEvents.GENERIC_EAT, 1, 1.2F);
                show(p, Piece.OG_MEND, root.add(0, .3, 0), Casts.centre(f), 1.3, f);
                wither(com.jayptucker.heroesevolved.network.PlantPayload.QUIET);
                return false;
            }
            return true;
        }
        @Override protected void strike(Aim aim, double k) {}
    }

    /** Deep Hold: each Tendril on a boss slows it more, and four of them hold it to the ground. */
    static void deepHold(ServerPlayer p, LivingEntity boss) {
        int n = 0;
        for (Plant g : Garden.near(boss.level(), boss.position(), 40)) if (g instanceof Tendril v && v.on == boss) n++;
        boolean deep = has(p, "deep_hold");
        boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, deep ? Math.min(3, n - 1) : 0, false, false, true), p);
        if (!deep || n < 4) return;
        Vec3 v = boss.getDeltaMovement();
        if (v.y > .15 || v.horizontalDistance() > .25) StyleMotion.push(boss, new Vec3(v.x * .3, Math.min(.05, v.y), v.z * .3));
    }
    /** Whether four roots hold it where it is: it can't blink away. */
    static boolean pinned(LivingEntity t) {
        int n = 0; boolean deep = false;
        for (Plant g : Garden.near(t.level(), t.position(), 40)) if (g instanceof Tendril v && v.on == t) { n++; deep |= has(v.p, "deep_hold") || !Casts.boss(t); }
        return deep && n >= (Casts.boss(t) ? 4 : 1);
    }

    // ---- Ticking

    static void tick(MinecraftServer server) {
        for (Reserve.Pool pool : BARK.pools()) {
            ServerPlayer p = pool.player;
            if (p.isRemoved()) continue;
            State s = state(p);
            long now = Reserve.now(p);
            if (p.position().distanceToSqr(s.still) > .02) { s.still = p.position(); s.stillSince = now; }
            if (s.mastUntil > 0 && now >= s.mastUntil) { s.mastUntil = -1000; flag(p, MAST, false); }
        }
        if (server.getTickCount() % 100 == 0) {
            long now = server.overworld().getGameTime();
            SEEDS.values().removeIf(s -> now > s.until);
            ASLEEP.values().removeIf(s -> now > s.until);
        }
    }
    static void forget(ServerPlayer p) { STATES.remove(p.getUUID()); SEEDS.values().removeIf(s -> s.by == p); }
    static void clear() { STATES.clear(); SEEDS.clear(); ASLEEP.clear(); }
}
