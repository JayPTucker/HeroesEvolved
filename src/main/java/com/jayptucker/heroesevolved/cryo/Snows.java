package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.CryoMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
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

/** Whiteout, six ways: everything at once. Snow that slows and then sticks, and every still they have broken, or turned, together. */
final class Snows {
    /** Snow coming down on one place. Whoever is in it slows, and once they have stood in it long enough it sticks. */
    static final class Snow {
        final ServerPlayer owner; final ServerLevel level; final Vec3 at; final double radius; final long until; final int sticks; final Map<UUID, Integer> in = new HashMap<>();
        Snow(ServerPlayer p, Vec3 at, double radius, int ticks, int sticks) { owner = p; level = p.serverLevel(); this.at = at; this.radius = radius; this.sticks = sticks; until = level.getGameTime() + ticks; }
        boolean holds(Vec3 q) { return q.subtract(at).horizontalDistance() <= radius && Math.abs(q.y - at.y) < 4; }
    }
    private static final List<Snow> SNOWS = new ArrayList<>();
    /** Who has struck at them, and when. */
    private static final Map<UUID, Map<LivingEntity, Long>> STRUCK = new HashMap<>();
    static final int REMEMBERS = 100;

    private Snows() {}

    static List<Snow> all() { return List.copyOf(SNOWS); }
    static boolean snowing(ServerPlayer p) { return SNOWS.stream().anyMatch(s -> s.owner == p); }
    /** Their own snow, where they are. */
    static Snow under(ServerPlayer p) { for (Snow s : SNOWS) if (s.owner == p && s.level == p.level() && s.holds(p.position())) return s; return null; }
    static void struckAt(ServerPlayer p, LivingEntity by) { STRUCK.computeIfAbsent(p.getUUID(), id -> new HashMap<>()).put(by, Stills.now(p)); }

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> comeDown(p);
            case SPRINT -> front(p);
            case SNEAK -> gather(p);
            case DODGE -> onlyThem(p);
            default -> fall(p);
        };
    }

    private static Vec3 looked(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        Vec3 at = hit.getLocation();
        HitResult under = p.level().clip(new ClipContext(at.add(0, .1, 0), at.subtract(0, 12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return under.getLocation();
    }

    /** Let go at once with something in the ice, it all breaks. Held, or with nothing to break, it snows. */
    private static boolean fall(ServerPlayer p) {
        CryoMoves.pose(p, ArmPose.CRYO_WHITEOUT, 30);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                List<Still> mine = breakable(p);
                if (!held(Move.WHITEOUT) && !mine.isEmpty()) {
                    all(p, mine);
                    return false;
                }
                if (age < Press.HOLD && held(Move.WHITEOUT)) return true;
                snow(p, looked(p, 16), CryoGeometry.SNOW, CryoGeometry.SNOWS, CryoGeometry.STICKS);
                return false;
            }
        });
        return true;
    }
    static List<Still> breakable(ServerPlayer p) { return Stills.of(p).stream().filter(s -> s.kind != Still.Kind.SPEED && s.kind != Still.Kind.FALL).toList(); }
    static void all(ServerPlayer p, List<Still> mine) {
        CryoMoves.pose(p, ArmPose.CRYO_SHATTER, 14);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_BREAK, 1.4F, .6F);
        for (Still s : mine) Stills.crack(s, 1);
    }
    static Snow snow(ServerPlayer p, Vec3 at, double radius, int ticks, int sticks) {
        Snow s = new Snow(p, at, radius, ticks, sticks);
        SNOWS.removeIf(o -> o.owner == p);
        SNOWS.add(s);
        CryoMoves.show(p, Piece.CRYO_SNOW, at, at, radius, null);
        CryoMoves.sound(p, at, SoundEvents.POWDER_SNOW_FALL, 1.6F, .7F);
        CryoMoves.sound(p, at, SoundEvents.PLAYER_HURT_FREEZE, .7F, .6F);
        return s;
    }

    /** It comes down with them, and sticks where they land. */
    private static boolean comeDown(ServerPlayer p) {
        CryoMoves.pose(p, ArmPose.CRYO_STARS, 60);
        StyleMotion.push(p, p.getDeltaMovement().multiply(.5, 0, .5).add(0, -1.1, 0));
        StyleMotion.cushion(p, 80);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                if (age % 4 == 1) CryoMoves.show(p, Piece.CRYO_FLOE, p.position().add(0, 1.5, 0), p.position(), .8, null);
                if (!p.onGround() && age < 60) return true;
                CryoMoves.pose(p, ArmPose.CRYO_GROUND, 14);
                snow(p, p.position(), CryoGeometry.LANDING, 40, CryoGeometry.STICKS);
                stickAll(p, StyleHits.foes(p, p.position(), CryoGeometry.LANDING));
                CryoMoves.sound(p, p.position(), SoundEvents.GLASS_PLACE, 1.3F, .5F);
                return false;
            }
        });
        return true;
    }
    /** As many as they have room for, nearest first; the rest are only slowed. */
    static int stickAll(ServerPlayer p, List<LivingEntity> foes) {
        int room = CryoGeometry.allowed(CryoMoves.level(p)) - Stills.count(p), stuck = 0;
        for (LivingEntity t : foes.stream().sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p))).toList()) {
            if (t instanceof ServerPlayer other) { Stills.numb(other); continue; }
            if (stuck < room && Stills.holding(t) == null && Stills.foe(p, t) != null) stuck++;
            else t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2, false, false, true));
        }
        return stuck;
    }

    /** A front of snow, rolling out ahead of them. */
    private static boolean front(ServerPlayer p) {
        Vec3 way = CryoMoves.forward(p), from = p.position();
        CryoMoves.pose(p, ArmPose.CRYO_SNAP, 18);
        CryoMoves.show(p, Piece.CRYO_FRONT, from, from.add(way.scale(CryoGeometry.FRONT)), CryoGeometry.FRONT_WIDTH, null);
        CryoMoves.sound(p, from, SoundEvents.POWDER_SNOW_BREAK, 1.6F, .5F);
        Casts.start(new CryoMoves.Chill(p) {
            final java.util.Set<UUID> had = new java.util.HashSet<>();
            @Override protected boolean tick() {
                Vec3 at = from.add(way.scale(age * CryoGeometry.FRONT_SPEED));
                List<LivingEntity> met = StyleHits.foes(p, at.add(0, .8, 0), CryoGeometry.FRONT_WIDTH).stream().filter(t -> Math.abs(t.position().subtract(at).dot(way)) < 1.3 && had.add(t.getUUID())).toList();
                stickAll(p, met);
                for (var shot : level.getEntitiesOfClass(Projectile.class, new AABB(at, at).inflate(2.5), s -> Catches.incoming(p, s))) Stills.thing(p, shot);
                return age * CryoGeometry.FRONT_SPEED < CryoGeometry.FRONT;
            }
        });
        return true;
    }

    /** Every one of them comes round to face one spot. */
    private static boolean gather(ServerPlayer p) {
        List<Still> mine = breakable(p);
        if (mine.isEmpty()) return CryoMoves.refuse(p, "cryo.heroesevolved.no_still");
        LivingEntity foe = StyleHits.aimed(p, CryoGeometry.TURNS, .9);
        Vec3 spot = foe == null ? looked(p, CryoGeometry.TURNS).add(0, .9, 0) : foe.getBoundingBox().getCenter();
        for (Still s : mine) if (s.held != foe || foe == null) Stills.turn(s, spot.subtract(s.middle()));
        CryoMoves.pose(p, ArmPose.CRYO_STARS, 20);
        CryoMoves.show(p, Piece.CRYO_FLOE, spot.subtract(0, .9, 0), spot, .8, null);
        CryoMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .7F);
        return true;
    }

    /** Only the ones who struck at them these five seconds. */
    private static boolean onlyThem(ServerPlayer p) {
        long now = Stills.now(p);
        List<LivingEntity> them = new ArrayList<>(STRUCK.getOrDefault(p.getUUID(), Map.of()).entrySet().stream().filter(e -> now - e.getValue() < REMEMBERS && e.getKey().isAlive() && e.getKey().level() == p.level() && e.getKey().distanceTo(p) < 16).map(Map.Entry::getKey).toList());
        LivingEntity foe = Press.evaded(p);
        if (foe != null && !them.contains(foe)) them.add(foe);
        if (them.isEmpty()) return CryoMoves.refuse(p, "cryo.heroesevolved.nobody_struck");
        CryoMoves.pose(p, ArmPose.CRYO_PRISON, 14);
        for (LivingEntity t : them) CryoMoves.show(p, Piece.CRYO_FLOE, t.position(), t.position().add(0, 1, 0), .9, null);
        CryoMoves.sound(p, p.position(), SoundEvents.PLAYER_HURT_FREEZE, 1, .7F);
        stickAll(p, them);
        return true;
    }

    static void tick(MinecraftServer server) {
        for (Snow s : List.copyOf(SNOWS)) {
            long now = s.level.getGameTime();
            if (now >= s.until || s.owner.level() != s.level || !s.owner.isAlive()) { SNOWS.remove(s); continue; }
            ServerPlayer p = s.owner;
            if (now % 20 == 0) CryoMoves.show(p, Piece.CRYO_SNOW, s.at, s.at, s.radius, null);
            boolean blind = CryoMoves.has(p, CryoNodes.SNOWBLIND);
            List<LivingEntity> stuck = new ArrayList<>();
            for (LivingEntity t : StyleHits.foes(p, s.at.add(0, 1, 0), s.radius + 1)) {
                if (!s.holds(t.position())) { s.in.remove(t.getUUID()); continue; }
                int stood = s.in.merge(t.getUUID(), 1, Integer::sum);
                if (now % 10 == 0) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1, false, false));
                if (blind && now % 20 == 0) {
                    t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
                    // They can't see out, so whoever is nearest will do.
                    if (t instanceof Mob m) StyleHits.foes(p, t.position(), 4).stream().filter(o -> o != t).min(Comparator.comparingDouble(o -> o.distanceToSqr(t))).ifPresent(m::setTarget);
                }
                if (stood == s.sticks) stuck.add(t);
            }
            if (!stuck.isEmpty()) stickAll(p, stuck);
            if (CryoMoves.has(p, CryoNodes.SNOWED_IN)) for (var shot : s.level.getEntitiesOfClass(Projectile.class, new AABB(s.at, s.at).inflate(s.radius, 4, s.radius), q -> Catches.incoming(p, q) && s.holds(q.position()))) {
                Still in = Stills.thing(p, shot);
                if (in != null) Stills.turn(in, in.way().scale(-1));
            }
        }
        if (server.overworld().getGameTime() % 100 == 0) {
            long now = server.overworld().getGameTime();
            STRUCK.values().forEach(m -> m.values().removeIf(at -> now - at > REMEMBERS));
            STRUCK.values().removeIf(Map::isEmpty);
        }
    }
    static void forget(ServerPlayer p) { SNOWS.removeIf(s -> s.owner == p); STRUCK.remove(p.getUUID()); }
    static void clear() { SNOWS.clear(); STRUCK.clear(); }
}
