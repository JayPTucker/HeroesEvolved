package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Stone in the air. Every one is the {@link Slab} that came out of a hole and knows which ({@link Rock#home}), so it can go back
 * (Homesick), roll until it falls in one (Rolling Stone) or stop one up (Cork). A pebble, off a floor that isn't earth, has none.
 */
final class Rocks {
    enum Kind { STONE, BOULDER, DISC, PEBBLE, KICKED }
    private enum Going { FLYING, ROLLING, HOME }

    static final class Rock {
        final ServerPlayer owner;
        final ServerLevel level;
        final Slab slab;
        final Kind kind;
        final Pits.Pit home;
        final Set<UUID> hit = new HashSet<>();
        Vec3 vel = Vec3.ZERO, start;
        double damage, size, range = GeoGeometry.REACH;
        private Going going = Going.FLYING;
        private double gone;
        boolean batted;
        int age;
        Rock(ServerPlayer p, Slab slab, Kind kind, Pits.Pit home) {
            owner = p; level = p.serverLevel(); this.slab = slab; this.kind = kind; this.home = home;
            size = Math.max(slab.half, slab.wide);
            damage = switch (kind) { case STONE -> GeoGeometry.STONE; case BOULDER -> GeoGeometry.BOULDER; case DISC -> GeoGeometry.DISC;
                case PEBBLE -> GeoGeometry.STONE * GeoGeometry.PEBBLE; case KICKED -> GeoGeometry.STONE * .4; };
        }
        Vec3 at() { return slab.at; }
        boolean big() { return kind == Kind.BOULDER; }
    }

    private static final List<Rock> FLYING = new ArrayList<>();

    private Rocks() {}

    static List<Rock> of(ServerPlayer p) { return FLYING.stream().filter(r -> r.owner == p).toList(); }

    /** Punched: it goes where they look, at the foe they look at if there is one, allowing for how it drops. */
    static void punch(Rock r, double speed) {
        Vec3 from = r.at();
        LivingEntity foe = StyleHits.aimed(r.owner, GeoGeometry.REACH, .6);
        Vec3 aim;
        if (foe != null) {
            Vec3 to = Casts.centre(foe);
            double ticks = to.distanceTo(from) / speed;
            aim = to.add(0, GeoGeometry.FALLS * ticks * ticks * .5, 0);
        } else {
            Vec3 eye = r.owner.getEyePosition(), look = r.owner.getLookAngle();
            aim = r.level.clip(new ClipContext(eye, eye.add(look.scale(GeoGeometry.REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, r.owner)).getLocation().add(0, .3, 0);
        }
        Vec3 dir = aim.subtract(from);
        send(r, (dir.lengthSqr() < 1e-4 ? r.owner.getLookAngle() : dir.normalize()).scale(speed));
        GeoMoves.show(r.owner, Piece.EARTH_THROW, from, from.add(r.vel), r.size, r.owner, r.slab.block);
        GeoMoves.sound(r.owner, from, SoundEvents.PLAYER_ATTACK_STRONG, 1, r.big() ? .5F : .8F);
        GeoMoves.sound(r.owner, from, SoundEvents.STONE_BREAK, 1, r.big() ? .5F : .8F);
        if (r.big()) CameraShakePayload.sendAround(r.level, from, 8, .2F, 4);
    }
    static void send(Rock r, Vec3 vel) {
        // Heavy rock hits harder and flies slower.
        if (EarthGeometry.Material.of(r.slab.block) == EarthGeometry.Material.HEAVY) vel = vel.scale(.85);
        r.vel = vel; r.start = r.at(); r.age = 0;
        r.slab.yaw = (float) Math.toDegrees(Math.atan2(-vel.x, vel.z));
        FLYING.add(r);
        DensityService.bankEarth(r.owner, r.slab.size());
    }

    static void tick() {
        for (Rock r : List.copyOf(FLYING)) {
            r.age++;
            if (r.owner.isRemoved() || r.level != r.owner.level() || r.slab.gone() || r.age > 160 || !r.level.hasChunkAt(BlockPos.containing(r.at()))) { gone(r); continue; }
            boolean on = switch (r.going) { case FLYING -> fly(r); case ROLLING -> roll(r); case HOME -> home(r); };
            if (!on) gone(r);
        }
    }

    private static boolean fly(Rock r) {
        r.vel = r.vel.add(0, -GeoGeometry.FALLS, 0);
        Vec3 from = r.at(), to = from.add(r.vel);
        // Into one of their own holes: it fits one.
        Pits.Pit in = r.vel.y < 0 ? Pits.at(r.level, to, .1) : null;
        if (in != null && in.owner == r.owner && to.y <= in.middle().y + r.slab.half + .1 && r.age > 3) { drop(r, in); return false; }
        HitResult wall = r.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, r.slab.body()));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
        for (LivingEntity t : struck(r, from, end)) {
            strike(r, t, 1);
            if (GeoMoves.has(r.owner, GeoNodes.HOMESICK) && r.home != null && r.home.open()) { r.going = Going.HOME; r.hit.clear(); r.hit.add(t.getUUID()); return true; }
            if (rolls(r)) { r.going = Going.ROLLING; r.vel = GeoMoves.level(r.vel, r.owner.getYRot()).scale(.85); return true; }
            shatter(r, r.at());
            return false;
        }
        if (wall.getType() != HitResult.Type.MISS) {
            boolean floor = r.level.getBlockState(BlockPos.containing(end).below()).isSolid() && r.vel.y < 0;
            if (rolls(r) && floor && r.vel.horizontalDistance() > .3) { r.going = Going.ROLLING; r.vel = GeoMoves.level(r.vel, r.owner.getYRot()).scale(.85); r.slab.place(end.add(0, r.slab.half, 0)); return true; }
            shatter(r, end);
            return false;
        }
        if (r.start != null && to.distanceTo(r.start) > r.range && r.kind != Kind.KICKED) r.vel = r.vel.multiply(.9, 1, .9);
        r.slab.place(to, r.slab.yaw, r.slab.pitch + (r.big() ? 14 : 26));
        return true;
    }

    private static boolean rolls(Rock r) { return r.kind != Kind.PEBBLE && r.kind != Kind.KICKED && GeoMoves.has(r.owner, GeoNodes.ROLLING); }

    /** On over the ground, a step up or a drop at a time, for sixteen blocks or until there is a hole to fall in. */
    private static boolean roll(Rock r) {
        Vec3 to = r.at().add(r.vel);
        double speed = r.vel.horizontalDistance();
        r.gone += speed;
        Pits.Pit in = Pits.at(r.level, to.subtract(0, r.slab.half, 0), 0);
        if (in != null && in.owner == r.owner && in != r.home) { drop(r, in); return false; }
        BlockPos floor = EarthGeometry.ground(r.level, to.add(0, 1.1, 0), 5);
        if (r.gone > 16 || floor == null) { shatter(r, r.at()); return false; }
        double top = floor.getY() + 1;
        if (top > r.at().y - r.slab.half + 1.2) { shatter(r, r.at()); return false; }
        to = new Vec3(to.x, top + r.size * .9, to.z);
        for (LivingEntity t : struck(r, r.at(), to)) strike(r, t, .8);
        if (r.hit.size() >= 5 && GeoHidden.find(r.owner, "strike")) {
            // All of them over, and it comes back to the hand.
            GeoMoves.sound(r.owner, r.at(), SoundEvents.NOTE_BLOCK_BELL.value(), 1.2F, 1.2F);
            r.going = Going.HOME;
            return true;
        }
        r.slab.place(to, r.slab.yaw, r.slab.pitch + (float) Math.toDegrees(speed / Math.max(.4, r.size)));
        if (r.age % 4 == 0) { GeoMoves.dust(r.level, r.slab.block, to.subtract(0, r.size, 0), 4, .3); GeoMoves.sound(r.owner, to, SoundEvents.GRAVEL_STEP, .8F, .5F); }
        return true;
    }

    /** Back to where it came from, through whoever is in between, and shut. */
    private static boolean home(Rock r) {
        boolean bowled = r.hit.size() >= 5;
        if (!bowled && (r.home == null || !r.home.open())) { shatter(r, r.at()); return false; }
        Vec3 to = bowled ? EarthGeometry.hover(r.owner, 1) : r.home.middle().subtract(0, r.slab.half, 0), way = to.subtract(r.at());
        double speed = 1.5;
        if (way.length() <= speed) {
            if (bowled) { Lifts.catches(r.owner, r); FLYING.remove(r); return true; }
            Pits.shut(r.home, Pits.How.HARD, 1);
            return false;
        }
        Vec3 next = r.at().add(way.normalize().scale(speed));
        if (!bowled) for (LivingEntity t : struck(r, r.at(), next)) strike(r, t, .6);
        r.slab.place(next, r.slab.yaw, r.slab.pitch - 26);
        return true;
    }

    /** Into a hole of theirs. With somebody in it, a boulder is a stopper; anything smaller, or an empty hole, and it just shuts. */
    private static void drop(Rock r, Pits.Pit in) {
        List<LivingEntity> on = in.inside();
        for (LivingEntity t : on) if (r.hit.add(t.getUUID())) StyleHits.hurt(r.owner, t, GeoMoves.damage(r.owner, r.damage * .6));
        if (!on.isEmpty() && r.big() && GeoHidden.find(r.owner, "cork")) { GeoHidden.cork(in, r.slab.block); return; }
        Pits.shut(in, Pits.How.HARD, 1);
    }

    private static List<LivingEntity> struck(Rock r, Vec3 from, Vec3 to) {
        double w = r.size * .8;
        return r.level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(w + 1), t -> t.isAlive() && t != r.owner && !r.hit.contains(t.getUUID()) && StyleHits.hostile(r.owner, t)
                && (t.getBoundingBox().inflate(w).contains(from) || t.getBoundingBox().inflate(w).clip(from, to).isPresent()));
    }

    /** What a stone does to whoever it meets, and what it's made of does besides. */
    static void strike(Rock r, LivingEntity t, double share) {
        ServerPlayer p = r.owner;
        r.hit.add(t.getUUID());
        var made = EarthGeometry.Material.of(r.slab.block);
        boolean know = GeoMoves.has(p, GeoNodes.KNOW);
        double damage = r.damage * share * (r.batted ? 1.5 : 1) * (know && made == EarthGeometry.Material.HEAVY ? 1.3 : 1) + (GeoMoves.has(p, GeoNodes.METAL) ? GeoNodes.iron(t) : 0);
        StyleHits.hurt(t, p.damageSources().thrown(r.slab.body(), p), GeoMoves.damage(p, damage));
        if (!DensityService.embedded(t) && !Casts.boss(t)) {
            double push = r.big() ? 1 : r.kind == Kind.KICKED ? .25 : .5;
            StyleHits.shove(t, GeoMoves.level(r.vel, p.getYRot()).scale(push).add(0, r.big() ? .38 : .2, 0));
        }
        if (HydroService.soaked(t) || know && made == EarthGeometry.Material.MUD) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false, true));
        if (know && made == EarthGeometry.Material.SAND) t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, true));
        if (know && made == EarthGeometry.Material.GRAVEL) for (LivingEntity near : StyleHits.foes(p, Casts.centre(t), 2.5)) if (r.hit.add(near.getUUID())) StyleHits.hurt(p, near, GeoMoves.damage(p, r.damage * .4));
        if (r.level.dimensionType().ultraWarm() || r.slab.block.is(Blocks.MAGMA_BLOCK) || r.slab.block.is(BlockTags.INFINIBURN_NETHER)) t.igniteForSeconds(4);
        GeoMoves.sound(p, t.position(), SoundEvents.DEEPSLATE_BREAK, 1, r.big() ? .5F : .8F);
        CameraShakePayload.sendAround(r.level, t.position(), 12, r.big() ? .35F : .12F, 4);
    }

    private static void shatter(Rock r, Vec3 at) {
        GeoMoves.show(r.owner, Piece.EARTH_SHATTER, at, at.add(r.vel.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : r.vel.normalize().reverse()), Math.min(1.6, r.size), null, r.slab.block);
        GeoMoves.dust(r.level, r.slab.block, at, r.big() ? 22 : 10, r.size * .6);
        GeoMoves.sound(r.owner, at, SoundEvents.STONE_BREAK, 1, r.big() ? .5F : .8F);
        if (r.big()) for (LivingEntity t : StyleHits.foes(r.owner, at, 2.2)) if (r.hit.add(t.getUUID())) StyleHits.hurt(r.owner, t, GeoMoves.damage(r.owner, r.damage * .5));
    }

    /** A column of theirs has come up under one of their own stones: off it goes, twice as far and half as hard again. */
    static void batted(ServerPlayer p, BlockPos cell) {
        for (Rock r : FLYING) if (r.owner == p && !r.batted && r.going == Going.FLYING && r.at().distanceToSqr(Vec3.atCenterOf(cell)) < 3.2 && GeoHidden.find(p, "batter_up")) {
            r.batted = true;
            r.range *= 2;
            r.start = r.at();
            r.vel = GeoMoves.forward(p).scale(Math.max(1.4, r.vel.length() * 1.25)).add(0, .42, 0);
            GeoMoves.sound(p, r.at(), SoundEvents.ANVIL_LAND, 1, 1.5F);
        }
    }

    private static void gone(Rock r) { FLYING.remove(r); r.slab.discard(); }
    static void forget(ServerPlayer p) { for (Rock r : List.copyOf(FLYING)) if (r.owner == p) gone(r); }
    static void clear() { for (Rock r : List.copyOf(FLYING)) gone(r); }
}
