package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The tree: the skills on a key, and what the rest do at the moment something is caught, breaks or lands ({@link Stills} calls them).
 * Rime Loom and Stillheart Cocoon are {@link CryoTechniqueService}'s; Frost Wheel, Floe Step and Absolute Zero have a class each.
 */
public final class CryoNodes {
    public static final String MEMORY = "cryokinesis_0_0", LANCE = "cryokinesis_0_1", FRACTURE = "cryokinesis_0_2", BLACK_ICE = "cryokinesis_black_ice", DEEP_FREEZE = "cryokinesis_deep_freeze",
            WHEEL = "cryokinesis_frost_wheel", HALFPIPE = "cryokinesis_halfpipe", GLASS_HOUSE = "cryokinesis_glass_house", LOOM = "cryokinesis_rime_loom", STITCH = "cryokinesis_suspension_stitch";
    public static final String FOOTING = "cryokinesis_1_0", ARMOR = "cryokinesis_1_1", WAKE = "cryokinesis_1_2", STORAGE = "cryokinesis_cold_storage", COCOON = "cryokinesis_stillheart",
            FIGURE_EIGHT = "cryokinesis_figure_eight", LEADER = "cryokinesis_follow_the_leader", FLOE = "cryokinesis_floe_step", SPRING = "cryokinesis_second_spring";
    public static final String HOARFROST = "cryokinesis_2_0", ICICLES = "cryokinesis_icicles", STARS = "cryokinesis_brittle_constellation", RICOCHET = "cryokinesis_ricochet", DOUBLE_TAKE = "cryokinesis_double_take",
            SNOWBLIND = "cryokinesis_snowblind", SNOWED_IN = "cryokinesis_snowed_in", ZERO = "cryokinesis_absolute_zero", ECHO = "cryokinesis_2_2", FAULT = "cryokinesis_not_my_fault", SKY = "cryokinesis_shattered_sky";
    /** Plates of Frost Armor, how long they turn, and how long before Cold Storage takes another shove. */
    public static final int PLATES = 6, ARMOURED = 160, STORES = 160, WAKES = 80, SHARED = 200, SKY_FALLS = 40;
    public static final double PINS = 10, SKY_WIDTH = 2.5, STAR_REACH = 8;

    private static final class Armor { final ServerPlayer p; final List<Float> kept = new ArrayList<>(); long until; Armor(ServerPlayer p) { this.p = p; until = Stills.now(p) + ARMOURED; } int left() { return PLATES - kept.size(); } }
    private static final Map<UUID, Armor> ARMORS = new HashMap<>();
    private static final Map<UUID, Long> STORED = new HashMap<>();
    /** A step of ice left behind them: where, which way, and until when. */
    private record Step(ServerPlayer p, ServerLevel level, Vec3 at, Vec3 way, long until) {}
    private static final List<Step> TRAIL = new ArrayList<>();
    private static final Map<UUID, List<LivingEntity>> SHARING = new HashMap<>();
    private static final Map<UUID, Long> SHARED_UNTIL = new HashMap<>();
    /** What they have broken in the last half second, for Shattered Sky. */
    private static final class Up { long since; int broken; double worth; boolean falling; }
    private static final Map<UUID, Up> UP = new HashMap<>();
    private static boolean chaining;

    private CryoNodes() {}

    // ---- On a key

    static boolean canUse(ServerPlayer p, String node) {
        if (!CryoMoves.mine(p) || !CryoMoves.free(p)) return false;
        if (Bands.BANDS.spent(p)) return CryoMoves.refuse(p, "cryo.heroesevolved.numb_hands");
        return switch (node) {
            case STARS -> StyleHits.foes(p, starred(p), STAR_REACH).size() > 1 || CryoMoves.refuse(p, "cryo.heroesevolved.no_foe");
            case WHEEL -> FrostWheel.canUse(p);
            case FLOE -> FloeStep.canUse(p);
            case ZERO -> AbsoluteZero.canUse(p);
            case ARMOR -> !ARMORS.containsKey(p.getUUID());
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String node, int tier, boolean self) {
        return switch (node) {
            case LANCE -> lance(p);
            case ARMOR -> armour(p);
            case STARS -> share(p);
            case WHEEL -> FrostWheel.start(p, tier);
            case FLOE -> FloeStep.start(p);
            case LOOM -> CryoTechniqueService.startLoom(p);
            case COCOON -> CryoTechniqueService.startCocoon(p, tier, self);
            case ZERO -> AbsoluteZero.activate(p, tier);
            default -> false;
        };
    }
    static boolean followUp(ServerPlayer p, String node) {
        return switch (node) {
            case ARMOR -> giveBack(p);
            case WHEEL -> FrostWheel.recall(p);
            case FLOE -> FloeStep.next(p);
            case LOOM -> CryoTechniqueService.guide(p);
            case COCOON -> CryoTechniqueService.releaseCocoon(p);
            default -> false;
        };
    }

    // ---- Crystal Lance

    /** A spear of ice: whoever it meets first goes along with it, to whatever is behind them. */
    private static boolean lance(ServerPlayer p) {
        CryoMoves.pose(p, ArmPose.CRYO_LANCE, 24);
        CryoMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .65F);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                Vec3 hand = CryoGeometry.hand(p, 1);
                if (age < CryoMotion.THROWN) { if (age % 2 == 0) AbilityEffects.send(level, Kind.CRYO_LANCE_FORGE, hand, hand.add(p.getLookAngle().scale(1.6)), age / (float) CryoMotion.THROWN); return true; }
                CryoMoves.sound(p, hand, SoundEvents.TRIDENT_THROW.value(), .9F, 1.5F);
                fly(p, StyleHits.exposed(p, p.getEyePosition(), hand) ? hand : p.getEyePosition(), p.getLookAngle());
                return false;
            }
        });
        return true;
    }
    private static void fly(ServerPlayer p, Vec3 from, Vec3 way) {
        Casts.start(new CryoMoves.Chill(p) {
            Vec3 at = from; double went, carried; LivingEntity on;
            @Override protected boolean tick() {
                double step = Math.min(on == null ? 2.2 : 1.1, ProjectileRanges.CRYSTAL_LANCE - went);
                Vec3 to = at.add(way.scale(step));
                HitResult hit = level.clip(new ClipContext(at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                boolean wall = hit.getType() == HitResult.Type.BLOCK;
                if (wall) to = hit.getLocation();
                AbilityEffects.send(level, Kind.CRYO_LANCE_FLIGHT, at, to, 1);
                if (on == null) {
                    var met = com.jayptucker.heroesevolved.ability.Targeting.firstLivingHit(p, at, to, .25, t -> StyleHits.hostile(p, t));
                    if (met != null) {
                        on = (LivingEntity) met.getEntity();
                        Still in = Stills.holding(on);
                        CryoMoves.hurt(p, on, CryoMoves.damage(p, 8));
                        if (in != null) { Stills.turn(in, way); Stills.crack(in, 1); return false; }
                        if (Casts.boss(on)) { shatter(to); return false; }
                    }
                } else {
                    if (!on.isAlive()) return false;
                    Vec3 was = on.position(), now = SpeedService.swept(on, way.multiply(1, .3, 1).scale(step));
                    StyleHits.shove(on, way.multiply(1, .3, 1).scale(step));
                    carried += step;
                    if (now.distanceTo(was) < step * .45 || on.horizontalCollision && age > 2) {
                        CryoMoves.hurt(p, on, CryoMoves.damage(p, 4));
                        // Pinned there.
                        if (!(on instanceof ServerPlayer)) CryoService.freezeSolid(on, 40, p); else on.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 6, false, false, true));
                        shatter(on.getBoundingBox().getCenter());
                        return false;
                    }
                    to = on.getBoundingBox().getCenter();
                }
                at = to; went += step;
                if (wall && on == null) { TerrainFrost.projectile(level, (net.minecraft.world.phys.BlockHitResult) hit, p, true); shatter(to); return false; }
                return went < ProjectileRanges.CRYSTAL_LANCE && carried < PINS;
            }
            private void shatter(Vec3 q) { AbilityEffects.send(level, Kind.CRYO_FRACTURE, q, q.add(0, .5, 0), 1); CryoMoves.sound(p, q, SoundEvents.GLASS_BREAK, 1, .7F); }
        });
    }

    // ---- Frost Armor

    private static boolean armour(ServerPlayer p) {
        Armor a = new Armor(p);
        ARMORS.put(p.getUUID(), a);
        CryoMoves.pose(p, ArmPose.CRYO_GUARD, 20);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_PLACE, 1, .65F);
        plates(a);
        return true;
    }
    private static void plates(Armor a) { AbilityEffects.send(a.p.serverLevel(), Kind.CRYO_ARMOR, a.p.position(), a.p.getEyePosition(), a.left()); }
    public static int plates(ServerPlayer p) { Armor a = ARMORS.get(p.getUUID()); return a == null ? 0 : a.left(); }
    public static int kept(ServerPlayer p) { Armor a = ARMORS.get(p.getUUID()); return a == null ? 0 : a.kept.size(); }
    /** One plate has it, and keeps it. */
    static boolean plate(ServerPlayer p, float amount) {
        Armor a = ARMORS.get(p.getUUID());
        if (a == null || a.left() <= 0) return false;
        a.kept.add(Math.min(CryoGeometry.CAP, amount));
        plates(a);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_HIT, 1, 1.1F);
        return true;
    }
    /** All of them, out the way they look. */
    private static boolean giveBack(ServerPlayer p) {
        Armor a = ARMORS.remove(p.getUUID());
        if (a == null) return false;
        AbilityEffects.send(p.serverLevel(), Kind.CRYO_ARMOR, p.position(), p.getEyePosition(), 0);
        CryoMoves.pose(p, ArmPose.CRYO_SHATTER, 14);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_BREAK, 1.1F, 1.2F);
        int n = a.kept.size();
        for (int i = 0; i < n; i++) {
            Vec3 way = p.getLookAngle().yRot((float) (n < 2 ? 0 : (i / (n - 1.0) - .5) * .5));
            Stills.loose(p, p.position().add(way.multiply(1, 0, 1).scale(.6)), way, a.kept.get(i) * .6F, 8);
        }
        return true;
    }

    // ---- Brittle Constellation

    private static Vec3 starred(ServerPlayer p) { LivingEntity t = StyleHits.aimed(p, 14, .9); return t == null ? p.position().add(CryoMoves.forward(p).scale(5)) : t.position(); }
    private static boolean share(ServerPlayer p) {
        Vec3 at = starred(p);
        List<LivingEntity> four = StyleHits.foes(p, at, STAR_REACH).stream().sorted(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).limit(4).toList();
        SHARING.put(p.getUUID(), new ArrayList<>(four));
        SHARED_UNTIL.put(p.getUUID(), Stills.now(p) + (SHARED));
        CryoMoves.pose(p, ArmPose.CRYO_STARS, 24);
        CryoMoves.sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, .8F);
        stars(p);
        return true;
    }
    public static int sharing(ServerPlayer p) { return SHARING.getOrDefault(p.getUUID(), List.of()).size(); }
    private static void stars(ServerPlayer p) {
        List<LivingEntity> four = SHARING.get(p.getUUID());
        for (int i = 0; i < four.size(); i++) {
            LivingEntity a = four.get(i), b = four.get((i + 1) % four.size());
            if (a != b) AbilityEffects.send(p.serverLevel(), Kind.CRYO_CONSTELLATION, a.getEyePosition().add(0, .5, 0), b.getEyePosition().add(0, .5, 0), .7F);
        }
    }

    // ---- When one breaks

    static void broke(Still s) {
        ServerPlayer p = s.owner;
        Vec3 mid = s.middle();
        if (CryoMoves.has(p, ICICLES)) {
            CryoMoves.show(p, Piece.CRYO_KNOCK, mid, mid, 1.5, null);
            for (LivingEntity t : StyleHits.foes(p, mid, 3)) if (t != s.held && Stills.holding(t) == null) CryoMoves.hurt(p, t, CryoMoves.damage(p, 2));
        }
        if (CryoMoves.has(p, ECHO)) for (LivingEntity t : StyleHits.foes(p, mid, 4)) if (t != s.held) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, false, false, true));
        cracked(p, mid);
        if (!chaining && s.foe() != null && !s.clear()) {
            List<LivingEntity> four = SHARING.get(p.getUUID());
            if (four != null && four.contains(s.foe())) {
                chaining = true;
                try {
                    for (LivingEntity t : four) if (t != s.held && t.isAlive()) {
                        CryoMoves.hurt(p, t, s.blow + CryoMoves.level(p) * .5F);
                        StyleHits.shove(t, s.way.scale(.6).add(0, .25, 0));
                        AbilityEffects.send(p.serverLevel(), Kind.CRYO_CONSTELLATION, s.middle(), t.getEyePosition(), 1);
                    }
                } finally { chaining = false; }
                SHARING.remove(p.getUUID());
            }
        }
        if (CryoMoves.has(p, SKY)) {
            Up up = UP.computeIfAbsent(p.getUUID(), id -> new Up());
            if (Stills.now(p) - up.since > 10) { up.since = Stills.now(p); up.broken = 0; up.worth = 0; }
            up.broken++; up.worth += s.blow;
            if (up.broken >= 3 && !up.falling) { up.falling = true; sky(p, up); }
        }
    }
    /** Fracture Lines: it runs to the next piece of theirs. */
    static void cracked(ServerPlayer p, Vec3 from) {
        if (!CryoMoves.has(p, FRACTURE)) return;
        Stills.of(p).stream().filter(s -> s.cracks < 0 && s.kind != Still.Kind.SPEED && s.kind != Still.Kind.FALL && s.middle().distanceTo(from) <= 5).min(Comparator.comparingDouble(s -> s.middle().distanceTo(from)))
                .ifPresent(next -> { CryoMoves.show(p, Piece.CRYO_KNOCK, from, next.middle(), .6, null); CryoMoves.after(p, 7, () -> Stills.crack(next, 1)); });
    }
    /** All of it goes up together, and comes down as one where they are looking. */
    private static void sky(ServerPlayer p, Up up) {
        CryoMoves.show(p, Piece.CRYO_SNOW, p.position().add(0, 8, 0), p.position(), 3, null);
        CryoMoves.after(p, SKY_FALLS - 14, () -> {
            Vec3 eye = p.getEyePosition(), at = StyleHits.reach(p, eye, p.getLookAngle(), 24);
            at = StyleHits.reach(p, at.add(0, .2, 0), new Vec3(0, -1, 0), 12);
            Vec3 spot = at;
            AbilityEffects.send(p.serverLevel(), Kind.CRYO_RIDE_LEAP, spot.add(0, 12, 0), spot, 2);
            CryoMoves.show(p, Piece.CRYO_FLOE, spot, spot.add(0, 1, 0), SKY_WIDTH, null);
            CryoMoves.after(p, 14, () -> {
                up.falling = false;
                float hurt = (float) Math.min(CryoGeometry.CAP + 4, 6 + up.worth * .5);
                for (LivingEntity t : StyleHits.foes(p, spot, SKY_WIDTH)) { CryoMoves.hurt(p, t, hurt); StyleHits.away(t, spot, CryoMoves.forward(p), .7, .35); }
                AbilityEffects.send(p.serverLevel(), Kind.CRYO_FRACTURE, spot, spot.add(0, 1, 0), SKY_WIDTH);
                CryoMoves.sound(p, spot, SoundEvents.GLASS_BREAK, 2, .45F);
                com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(p.serverLevel(), spot, 14, .5F, 8);
            });
        });
    }
    /** Not My Fault: whoever it hit has only one person to blame. */
    static void struck(ServerPlayer p, Still from, LivingEntity t) {
        if (CryoMoves.has(p, FAULT) && t instanceof Mob m && from.source instanceof LivingEntity whose && whose != t && whose != p && whose.isAlive()) m.setTarget(whose);
    }

    // ---- Suspension Stitch

    /** The way they look, a little at a time. */
    static Vec3 steer(ServerPlayer p, Vec3 way) { return CryoMoves.has(p, STITCH) ? CryoMoves.forward(p) : way; }
    static Vec3 bend(ServerPlayer p, Still s, Vec3 to, Vec3 was) { return CryoMoves.has(p, STITCH) ? was.add(p.getLookAngle().scale(to.distanceTo(was))) : to; }

    // ---- What they leave behind

    /** Ice under their blades, for {@link #WAKES} ticks with Cold Wake; and a loop of it, for Figure Eight. */
    static void trail(ServerPlayer p, Vec3 way) {
        boolean eight = CryoMoves.has(p, FIGURE_EIGHT), wake = CryoMoves.has(p, WAKE), leader = CryoMoves.has(p, LEADER);
        if (!eight && !wake && !leader) return;
        long now = p.level().getGameTime();
        Vec3 at = p.position();
        List<Step> mine = TRAIL.stream().filter(s -> s.p == p).toList();
        if (!mine.isEmpty() && mine.getLast().at.distanceTo(at) < .8) return;
        if (eight) for (int i = 0; i < mine.size() - 8; i++) if (mine.get(i).at.distanceTo(at) < 1.1) {
            List<Vec3> loop = new ArrayList<>(mine.subList(i, mine.size()).stream().map(Step::at).toList());
            TRAIL.removeAll(mine);
            Vec3 mid = loop.stream().reduce(Vec3.ZERO, Vec3::add).scale(1.0 / loop.size());
            Snows.stickAll(p, StyleHits.foes(p, mid, 16).stream().filter(t -> inside(loop, t.position())).toList());
            CryoMoves.show(p, Piece.CRYO_FLOE, mid, mid.add(0, 1, 0), Math.min(8, loop.getFirst().distanceTo(mid)), null);
            CryoMoves.sound(p, mid, SoundEvents.GLASS_PLACE, 1.4F, .6F);
            break;
        }
        TRAIL.add(new Step(p, p.serverLevel(), at, way, now + WAKES));
        if (wake) AbilityEffects.send(p.serverLevel(), Kind.CRYO_RIBBON, at, at.add(way), 1);
    }
    private static boolean inside(List<Vec3> loop, Vec3 q) {
        boolean in = false;
        for (int i = 0, j = loop.size() - 1; i < loop.size(); j = i++) {
            Vec3 a = loop.get(i), b = loop.get(j);
            if (a.z > q.z != b.z > q.z && q.x < (b.x - a.x) * (q.z - a.z) / (b.z - a.z) + a.x) in = !in;
        }
        return in;
    }

    /** A shove that would have thrown them is in a block by their foot instead. */
    static boolean stores(ServerPlayer p, double strength, Vec3 from) {
        if (strength < .3 || !CryoMoves.mine(p) || !CryoMoves.has(p, STORAGE) || Stills.now(p) - STORED.getOrDefault(p.getUUID(), -1000L) < STORES) return false;
        STORED.put(p.getUUID(), Stills.now(p));
        Stills.stored(p, (float) (2 + strength * 6), from);
        return true;
    }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        FrostWheel.tick(server); FloeStep.tick(server);
        for (Armor a : List.copyOf(ARMORS.values())) {
            if (now >= a.until || !a.p.isAlive() || a.left() <= 0) { giveBack(a.p); continue; }
            if (now % 4 == 0) plates(a);
        }
        SHARING.entrySet().removeIf(e -> {
            e.getValue().removeIf(t -> !t.isAlive());
            return e.getValue().isEmpty() || now >= SHARED_UNTIL.getOrDefault(e.getKey(), 0L);
        });
        if (now % 5 == 0) for (UUID id : List.copyOf(SHARING.keySet())) { ServerPlayer p = SHARING.get(id).getFirst().level() instanceof ServerLevel l && l.getPlayerByUUID(id) instanceof ServerPlayer q ? q : null; if (p != null) stars(p); }
        TRAIL.removeIf(s -> s.level.getGameTime() >= s.until || !s.p.isAlive());
        if (now % 2 == 0) for (Step s : TRAIL) {
            boolean wake = CryoMoves.has(s.p, WAKE), leader = CryoMoves.has(s.p, LEADER);
            if (wake || leader) for (LivingEntity t : s.level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(.7, .6, .7), t -> t != s.p && t.onGround())) {
                // They can't stop; a friend doesn't want to.
                if (wake && StyleHits.hostile(s.p, t) && Stills.holding(t) == null && !Casts.boss(t)) StyleHits.shove(t, s.way.scale(.42));
                else if (leader && t instanceof ServerPlayer f && Allies.allied(s.p, f)) { StyleMotion.push(f, s.way.scale(Math.max(.6, CryoRideService.rideSpeed(s.p)))); StyleMotion.cushion(f, 20); }
            }
        }
    }
    static void forget(ServerPlayer p) {
        if (ARMORS.remove(p.getUUID()) != null) AbilityEffects.send(p.serverLevel(), Kind.CRYO_ARMOR, p.position(), p.getEyePosition(), 0);
        STORED.remove(p.getUUID()); TRAIL.removeIf(s -> s.p == p); SHARING.remove(p.getUUID()); SHARED_UNTIL.remove(p.getUUID()); UP.remove(p.getUUID());
        FrostWheel.forget(p); FloeStep.forget(p); AbsoluteZero.forget(p);
    }
    static void clear() { ARMORS.clear(); STORED.clear(); TRAIL.clear(); SHARING.clear(); SHARED_UNTIL.clear(); UP.clear(); FrostWheel.clear(); FloeStep.clear(); }
}
