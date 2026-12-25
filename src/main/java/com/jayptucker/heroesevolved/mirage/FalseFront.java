package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/** False Front: a wall that isn't there, made of whatever you're looking at. They go round it and can't see past; your side sees, shoots and walks through. */
final class FalseFront {
    private FalseFront() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> hill(p);
            case SPRINT -> door(p);
            case SNEAK -> pit(p);
            case DODGE -> between(p);
            default -> wall(p);
        };
    }

    /** What a wall is made of here: the block looked at, or the ground. */
    private static BlockState stuff(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        for (int i = 0; i < 4 && !s.isSolidRender(level, at); i++) { at = at.below(); s = level.getBlockState(at); }
        return s.isSolidRender(level, at) && !s.hasBlockEntity() && !Picture.guarded(level, at) ? s : Blocks.STONE_BRICKS.defaultBlockState();
    }

    /** Tells one made of blocks, unless there's something there it may not cover. */
    static Lie built(ServerPlayer p, Shape shape, Picture w, Vec3 at, float yaw) {
        if (w == null || w.refused()) { say(p, "mirage.heroesevolved.not_over_that"); return null; }
        Lie l = new Lie(p, shape, at, yaw);
        l.picture = w;
        return Lies.tell(p, l);
    }
    private static Lie wall(ServerPlayer p, BlockPos middle, Direction to, BlockState of) {
        boolean longer = has(p, "long_front");
        Lie l = built(p, Shape.WALL, Picture.wall(p.level(), middle, to, of, longer), Vec3.atBottomCenterOf(middle), to.toYRot());
        if (l != null) { if (longer) l.state |= LONG; if (has(p, "moving_picture")) walks(l, middle, to, of); }
        return l;
    }

    private static boolean wall(ServerPlayer p) {
        BlockHitResult hit = looked(p, 16);
        Direction to = Direction.fromYRot(p.getYRot());
        BlockPos at = hit == null ? BlockPos.containing(spot(p, 7)) : hit.getDirection().getAxis().isVertical() ? hit.getBlockPos().relative(hit.getDirection()) : hit.getBlockPos().relative(hit.getDirection(), 2);
        // Somewhere to stand behind it.
        double far = Vec3.atBottomCenterOf(at).subtract(p.position()).multiply(1, 0, 1).length();
        if (far < 2.5) at = BlockPos.containing(p.position().add(Vec3.atLowerCornerOf(to.getNormal()).scale(3)));
        BlockPos middle = Picture.footing(p.level(), at);
        BlockState of = stuff(p.serverLevel(), hit == null ? middle.below() : hit.getBlockPos());
        Lie l = wall(p, middle, to, of);
        if (l == null) return false;
        pose(p, ArmPose.MIRAGE_FRONT, 16);
        sound(p, l.at, of.getSoundType(p.level(), middle, p).getPlaceSound(), .6F, .7F);
        Casts.start(new Telling(p, Move.FALSE_FRONT, l) {
            private Lie house;
            /** Still down: it folds up again, and round them instead. */
            @Override boolean begin() {
                l.end(LiePayload.TAKEN);
                house = house(p);
                if (house == null) return false;
                flag(p, HOUSED, true);
                pose(p, ArmPose.MIRAGE_HOUSE, 16);
                return true;
            }
            @Override boolean hold(int held) {
                if (house.ended() || !OverexertionService.drain(p, .12)) return false;
                house.life = Math.max(house.life, house.age + 30);
                return true;
            }
            @Override void released() { flag(p, HOUSED, false); if (house != null && !house.isTrue()) house.end(LiePayload.TAKEN); }
        });
        return true;
    }
    /** A small house folds up round them, and nobody's home. */
    static Lie house(ServerPlayer p) {
        BlockPos middle = Picture.footing(p.level(), p.blockPosition());
        Direction front = Direction.fromYRot(p.getYRot());
        Lie l = built(p, Shape.HOUSE, Picture.house(p.level(), middle, 2, 3, front), Vec3.atBottomCenterOf(middle), front.toYRot());
        if (l == null) return null;
        sound(p, l.at, SoundEvents.WOOD_PLACE, 1, .6F);
        l.mover = () -> hidden(l);
        return l;
    }
    /** Whoever believes it has lost whoever is inside. */
    private static void hidden(Lie l) {
        if (l.age % 5 != 0) return;
        for (LivingEntity t : l.watchers) if (t instanceof Mob mob && !Casts.boss(t) && mob.getTarget() != null && l.owner(mob.getTarget()) && Belief.believes(mob, l) && flat(mob.getTarget().position(), l.at) < l.picture.wide * .5) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
    }

    /** Moving Picture: it walks when you walk. From the front it's only a wall, a little nearer than it was. */
    private static void walks(Lie l, BlockPos start, Direction to, BlockState of) {
        ServerPlayer p = l.p;
        Vec3 way = Vec3.atLowerCornerOf(to.getNormal());
        double[] from = {p.position().dot(way)};
        BlockPos[] middle = {start};
        l.mover = () -> {
            if (l.isTrue() || l.age % 4 != 0) return;
            double gone = p.position().dot(way) - from[0];
            if (Math.abs(gone) < 1 || p.position().distanceToSqr(l.at) > 16 * 16) return;
            int step = gone > 0 ? 1 : -1;
            BlockPos next = Picture.footing(l.level, middle[0].relative(to, step));
            Picture w = Picture.wall(l.level, next, to, of, l.is(LONG));
            from[0] += step;
            if (w.refused() || Math.abs(next.getY() - middle[0].getY()) > 1) return;
            middle[0] = next; l.picture = w; l.at = Vec3.atBottomCenterOf(next);
            Lies.tell(l); GiveGround.repath(l);
        };
    }

    /** A little hill closes over where they land. */
    private static boolean hill(ServerPlayer p) {
        Vec3 v = p.getDeltaMovement().multiply(1, 0, 1);
        double floor = floor(p.level(), p.position(), .5, 40);
        if (Double.isNaN(floor)) { say(p, "mirage.heroesevolved.no_ground"); return false; }
        double fall = Math.sqrt(Math.max(0, p.getY() - floor) * 25);
        BlockPos at = Picture.footing(p.level(), BlockPos.containing(p.getX() + v.x * Math.min(12, fall), floor + .2, p.getZ() + v.z * Math.min(12, fall)));
        Lie l = built(p, Shape.HILL, Picture.hill(p.level(), at), Vec3.atBottomCenterOf(at), p.getYRot());
        if (l == null) return false;
        pose(p, ArmPose.MIRAGE_HOUSE, 16);
        sound(p, l.at, SoundEvents.GRASS_PLACE, 1, .6F);
        l.life = 120;
        l.mover = () -> hidden(l);
        return true;
    }

    /** A doorway on a real wall: whoever is behind them runs into it. */
    private static boolean door(ServerPlayer p) {
        Vec3 look = StyleHits.level(p);
        BlockHitResult hit = null;
        for (double up : new double[]{.6, 1.5}) {
            Vec3 from = p.position().add(0, up, 0);
            BlockHitResult h = p.level().clip(new net.minecraft.world.level.ClipContext(from, from.add(look.scale(8)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            if (h.getType() == net.minecraft.world.phys.HitResult.Type.MISS || h.getDirection().getAxis().isVertical() || !p.level().getBlockState(h.getBlockPos()).isSolidRender(p.level(), h.getBlockPos())) { hit = null; break; }
            if (hit != null && !hit.getBlockPos().above().equals(h.getBlockPos())) { hit = null; break; }
            hit = hit == null ? h : hit;
        }
        if (hit == null || Picture.guarded(p.level(), hit.getBlockPos()) || Picture.guarded(p.level(), hit.getBlockPos().above())) { say(p, "mirage.heroesevolved.no_wall"); return false; }
        Direction out = hit.getDirection();
        BlockPos foot = hit.getBlockPos().relative(out);
        Lie l = new Lie(p, Shape.DOOR, Vec3.atBottomCenterOf(foot), out.toYRot());
        l.picture = Picture.door(foot, out);
        l.belief = 1; l.life = 160;
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_PAINT, 14);
        sound(p, l.at, SoundEvents.WOODEN_DOOR_OPEN, 1, .9F);
        // They turn aside at the last moment; everyone behind them saw them go in.
        Vec3 side = StyleHits.right(look).scale(p.getRandom().nextBoolean() ? 1 : -1);
        if (!p.level().noCollision(p, p.getBoundingBox().move(side.scale(1.4)))) side = side.scale(-1);
        StyleMotion.push(p, side.scale(.55).add(0, .1, 0));
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(18), m -> m.getTarget() == p)) if (Belief.open(mob, l)) l.watchers.add(mob);
        for (LivingEntity t : l.watchers) GiveGround.minds(t);
        return true;
    }

    /** A pit where there's ground, or ground where there's a pit. */
    private static boolean pit(ServerPlayer p) {
        BlockHitResult hit = looked(p, 14);
        Vec3 to = hit == null ? p.getEyePosition().add(p.getLookAngle().scale(8)) : hit.getLocation();
        // Something to fall into, level with their feet, along the look.
        BlockPos hole = null;
        for (double d = 1.5; d < 11 && hole == null; d += .5) {
            Vec3 at = p.position().add(StyleHits.level(p).scale(d));
            if (flat(at, p.position()) > flat(to, p.position()) + 1.5) break;
            BlockPos edge = BlockPos.containing(at.x, p.getY() - .5, at.z);
            if (p.level().getBlockState(edge).canBeReplaced() && p.level().getBlockState(edge.below()).canBeReplaced() && p.level().getBlockState(edge.below(2)).canBeReplaced()) hole = edge.above();
        }
        Lie l;
        if (hole != null) {
            BlockPos over = BlockPos.containing(Vec3.atCenterOf(hole).add(StyleHits.level(p).scale(1.6)));
            Picture w = Picture.ground(p.level(), over, hole.getY(), PIT);
            if (w == null) { say(p, "mirage.heroesevolved.too_deep"); return false; }
            l = built(p, Shape.GROUND, w, Vec3.atBottomCenterOf(over), p.getYRot());
            if (l != null) l.mover = () -> { if (l.age % 3 == 0) falls(l); };
        } else {
            BlockPos at = Picture.footing(p.level(), BlockPos.containing(spot(p, 14)));
            l = built(p, Shape.PIT, Picture.pit(p.level(), at, PIT), Vec3.atBottomCenterOf(at), p.getYRot());
        }
        if (l == null) return false;
        pose(p, ArmPose.MIRAGE_PIT, 16);
        sound(p, l.at, SoundEvents.GRAVEL_PLACE, 1, .6F);
        return true;
    }
    /** There was never any ground there: whoever steps on to it has found out. */
    private static void falls(Lie l) {
        for (LivingEntity t : StyleHits.foes(l.p, l.at.add(0, -1.5, 0), PIT)) if (!t.onGround() && t.getY() < l.at.y - .4 && t.getY() > l.at.y - 4 && l.watchers.contains(t)) { Balance.fooled(l.p, t, l); l.told.add(t); }
    }

    /** A wall between you and them: they blunder through it and past you. */
    private static boolean between(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null) foe = StyleHits.foes(p, p.position(), 6).stream().min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
        Vec3 way = foe == null ? StyleHits.level(p) : foe.position().subtract(p.position()).multiply(1, 0, 1);
        Direction to = Direction.getNearest(way.x, 0, way.z);
        BlockPos middle = Picture.footing(p.level(), BlockPos.containing(p.position().add(Vec3.atLowerCornerOf(to.getNormal()).scale(1.6))));
        Lie l = wall(p, middle, to, stuff(p.serverLevel(), middle.below()));
        if (l == null) return false;
        pose(p, ArmPose.MIRAGE_FRONT, 14);
        l.surer(Math.max(0, 1 - l.belief));
        if (foe != null && !Casts.boss(foe) && !(foe instanceof ServerPlayer)) {
            LivingEntity t = foe;
            Vec3 past = p.position().subtract(t.position()).multiply(1, 0, 1).normalize();
            // It was already coming: through where the wall is, and out behind them, off its feet.
            l.told.add(t);
            later(p, 4, () -> { if (t.isAlive()) { StyleMotion.push(t, past.scale(.85).add(StyleHits.right(past).scale(.28)).add(0, .16, 0)); Balance.off(p, t, 30); } });
        }
        return true;
    }
}
