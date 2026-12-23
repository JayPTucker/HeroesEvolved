package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * Take Hold: under it, and up. Tap for what comes easily, keep pulling and bigger things come (a tree by its roots, a
 * golem, a slab of the ground). In the air it snatches, on the run it scoops, sneaking it is gentle (friends, and things
 * people have placed), and right after a dodge it takes the arm that swung.
 */
final class TakeHold {
    /** Whom each player last reached for, and when: two who reach for each other at once are arm wrestling. */
    private record Reached(UUID who, long at) {}
    private static final Map<UUID, Reached> REACHED = new HashMap<>();
    /** When a boss last had the ground torn from under it. */
    private static final Map<UUID, Long> STUMBLED = new HashMap<>();

    private TakeHold() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Casts.running(p, Pull.class) != null) return false;
        return switch (how) {
            case AIR -> snatch(p);
            case SPRINT -> { Casts.start(new Scoop(p)); yield true; }
            case SNEAK -> gently(p);
            case DODGE -> arm(p);
            case TAP -> pull(p);
        };
    }

    // ---- What there is to take

    static double reach(ServerPlayer p) { return has(p, "anythings_a_handle") ? GRAB_REACH + 2 : GRAB_REACH; }

    /** Whoever or whatever the hands would close on: what is looked at, or the nearest foe about there. */
    static Entity looked(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(reach));
        BlockHitResult wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        // The door between you is a handle too.
        boolean door = has(p, "anythings_a_handle") && p.level().getBlockState(wall.getBlockPos()).is(BlockTags.DOORS);
        Vec3 stop = wall.getType() == HitResult.Type.MISS || door ? end : wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, stop, new AABB(eye, stop).inflate(1),
                e -> !e.isSpectator() && e != p && !Load.holds(p, e) && Load.refuses(p, e, true) == null || e instanceof LivingEntity t && Casts.boss(t) && t.isAlive(), .35F);
        if (hit != null) return hit.getEntity();
        LivingEntity near = StyleHits.aimed(p, reach, 1.1);
        return near == null || Load.holds(p, near) ? null : near;
    }
    /** The block the hands would close on: the one looked at, or the ground at their feet. */
    static BlockPos block(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach + .6)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.MISS) {
            // A flower or tall grass on the ground: the ground under it.
            BlockPos at = hit.getBlockPos();
            return p.level().getBlockState(at).getCollisionShape(p.level(), at).isEmpty() ? at.below() : at;
        }
        Vec3 ahead = p.position().add(StyleHits.level(p).scale(1.1));
        return BlockPos.containing(ahead.x, p.getY() - .3, ahead.z);
    }

    /** A raised shield turned toward them stops their hands. */
    static boolean shielded(ServerPlayer p, Entity e) {
        return e instanceof LivingEntity t && t.isBlocking() && !has(p, "anythings_a_handle")
                && t.getViewVector(1).multiply(1, 0, 1).normalize().dot(p.position().subtract(t.position()).multiply(1, 0, 1).normalize()) > .1;
    }
    private static boolean stopped(ServerPlayer p, Entity e) {
        if (!shielded(p, e)) return false;
        sound(p, e.position(), SoundEvents.SHIELD_BLOCK, 1, .8F);
        say(p, "heavyweight.heroesevolved.shield");
        return true;
    }

    // ---- The presses

    private static boolean pull(ServerPlayer p) {
        Entity body = looked(p, reach(p));
        if (body != null && wrestle(p, body)) return true;
        if (body instanceof LivingEntity t && Casts.boss(t)) return rug(p, t);
        if (body != null) {
            String no = Load.refuses(p, body, false);
            if (no != null) { say(p, no); return false; }
            if (stopped(p, body)) return false;
            if (!Load.fits(p, Weighing.of(body))) { full(p); return false; }
            Casts.start(new Pull(p, body, null, false));
            return true;
        }
        if (com.jayptucker.heroesevolved.overgrowth.GrowingOnMe.lift(p, reach(p))) return true;
        BlockPos at = block(p, reach(p));
        if (!Ground.comesUp(p, p.serverLevel(), at, false)) { say(p, com.jayptucker.heroesevolved.village.PlayerBuilt.is(p.level(), at) ? "heavyweight.heroesevolved.built" : "heavyweight.heroesevolved.nothing"); return false; }
        if (Load.room(p) < 1 && !Load.fits(p, 1)) { full(p); return false; }
        Casts.start(new Pull(p, null, at, false));
        return true;
    }
    private static void full(ServerPlayer p) { say(p, Weights.WEIGHTS.ready(p) ? "heavyweight.heroesevolved.full_ready" : "heavyweight.heroesevolved.full"); }

    /** Slowly, for a friend, a creature that has done nothing, or anything somebody placed. */
    private static boolean gently(ServerPlayer p) {
        Entity body = looked(p, reach(p));
        if (body != null && !(body instanceof LivingEntity t && Casts.boss(t))) {
            String no = Load.refuses(p, body, true);
            if (no != null) { say(p, no); return false; }
            if (stopped(p, body)) return false;
            if (!Load.fits(p, body instanceof LivingEntity && Allies.allied(p, body) ? 1 : Weighing.of(body))) { full(p); return false; }
            Casts.start(new Pull(p, body, null, true));
            return true;
        }
        if (com.jayptucker.heroesevolved.overgrowth.GrowingOnMe.lift(p, reach(p))) return true;
        BlockPos at = block(p, reach(p));
        if (!Ground.comesUp(p, p.serverLevel(), at, true)) { say(p, "heavyweight.heroesevolved.nothing"); return false; }
        if (!Load.fits(p, Weighing.of(p.level(), p.level().getBlockState(at)))) { full(p); return false; }
        Casts.start(new Pull(p, null, at, true));
        return true;
    }

    /** Out of the air as they go by. */
    private static boolean snatch(ServerPlayer p) {
        Entity body = looked(p, SNATCH_REACH);
        if (body == null) {
            // A friend who is falling is looked for all round.
            for (LivingEntity f : Casts.friends(p, p.getEyePosition(), SNATCH_REACH + 1, false)) if (!f.onGround() && Load.refuses(p, f, true) == null) { body = f; break; }
        }
        if (body == null) { say(p, "heavyweight.heroesevolved.nothing"); return false; }
        if (body instanceof LivingEntity t && Casts.boss(t)) return rug(p, t);
        boolean friend = body instanceof LivingEntity && Allies.allied(p, body);
        if (Load.refuses(p, body, friend) != null || stopped(p, body)) return false;
        if (!Load.fits(p, friend ? 1 : Weighing.of(body))) { full(p); return false; }
        Entity who = body;
        pose(p, ArmPose.HEAVY_SNATCH, 14);
        grip(p, who);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < 2) return true;
                if (who.isAlive() && who.distanceTo(p) < SNATCH_REACH + 3 && Load.take(p, who, friend) != null) up(p, who, Weighing.of(who));
                return false;
            }
        });
        return true;
    }

    /** The arm that swung: whoever it belongs to is on the end of it for two seconds. */
    private static boolean arm(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null) foe = StyleHits.aimed(p, 4, 1.6);
        if (foe == null) return pull(p);
        if (Casts.boss(foe)) return rug(p, foe);
        if (Load.refuses(p, foe, false) != null) return pull(p);
        if (!Load.fits(p, Weighing.of(foe))) { full(p); return false; }
        LivingEntity who = foe;
        pose(p, ArmPose.HEAVY_ARMLOCK, 18);
        grip(p, who);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < 2) return true;
                Load.Held h = who.isAlive() ? Load.take(p, who, false) : null;
                if (h == null) return false;
                h.arm = true;
                h.until = Math.min(h.until, level.getGameTime() + PLAYER_HELD);
                Load.turn(h, ARM);
                strike(p, who, damage(p, 2.5), StyleHits.level(p), 1);
                return false;
            }
        });
        return true;
    }

    /** Two people take hold of each other at the same moment. */
    private static boolean wrestle(ServerPlayer p, Entity body) {
        long now = p.serverLevel().getGameTime();
        REACHED.put(p.getUUID(), new Reached(body.getUUID(), now));
        if (!(body instanceof ServerPlayer other) || !NewPowers.wields(other, NewPowers.HEAVYWEIGHT)) return false;
        Reached back = REACHED.get(other.getUUID());
        if (back == null || !back.who.equals(p.getUUID()) || now - back.at > 12) return false;
        Casts.stop(other, Pull.class);
        ArmWrestle.start(p, other);
        return true;
    }

    // ---- What the hands do

    /** Palm prints on it before the hands are. */
    private static void grip(ServerPlayer p, Entity e) {
        Vec3 mid = e.getBoundingBox().getCenter();
        show(p, Piece.HEAVY_GRIP, mid, p.getEyePosition().subtract(0, .4, 0), Math.clamp(e.getBbWidth(), .4, 2.5), e);
    }
    private static void up(ServerPlayer p, Entity e, int weight) {
        sound(p, e.position(), cue(PowerCue.CAST), 1, 1.15F - weight * .07F);
        show(p, Piece.HEAVY_STACK, p.position(), p.position().add(StyleHits.level(p)), 1, p, weight);
    }

    /** A foe's weight is on their shoulder; Two at Once takes the next one too and knocks them together. */
    private static void second(ServerPlayer p, LivingEntity first) {
        if (!has(p, "two_at_once")) return;
        LivingEntity other = null;
        for (LivingEntity t : foes(p, first.position().add(0, 1, 0), 4.5)) if (t != first && Load.refuses(p, t, false) == null && !Casts.boss(t) && !shielded(p, t)
                && Load.fits(p, Weighing.of(t)) && (other == null || t.distanceToSqr(p) < other.distanceToSqr(p))) other = t;
        if (other == null || Load.take(p, other, false) == null) return;
        pose(p, ArmPose.HEAVY_TWO, 18);
        Vec3 side = StyleHits.right(StyleHits.level(p));
        Casts.hurt(p, first, damage(p, 3.5)); strike(p, other, damage(p, 3.5), side, 2);
        thud(p, p.getEyePosition(), 2);
    }

    /** The slab from under a boss's feet: it stumbles, and you have the weight. */
    static boolean rug(ServerPlayer p, LivingEntity boss) {
        long now = p.serverLevel().getGameTime();
        if (boss.distanceTo(p) > reach(p) + boss.getBbWidth()) { say(p, "heavyweight.heroesevolved.nothing"); return false; }
        if (now - STUMBLED.getOrDefault(boss.getUUID(), -1000L) < BOSS_AGAIN) { say(p, "heavyweight.heroesevolved.footing"); return false; }
        STUMBLED.put(boss.getUUID(), now);
        pose(p, ArmPose.HEAVY_SLAB, 22);
        Vec3 floor = Ground.floor(p.serverLevel(), boss.position(), 12);
        BlockPos at = BlockPos.containing(floor.x, floor.y - .1, floor.z);
        show(p, Piece.HEAVY_GRIP, floor, p.position(), 1.6, null);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < 6) return true;
                BlockState of = level.getBlockState(at).isAir() ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : level.getBlockState(at);
                show(p, Piece.HEAVY_TEAR, floor, p.position(), 1.7, null, Block.getId(of));
                boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3, false, false, true), p);
                strike(p, boss, damage(p, 6), new Vec3(0, 1, 0), 3);
                dent(p, floor, 2.6, 3);
                int room = Load.room(p);
                if (room >= Weighing.SLAB) Load.take(p, Load.Kind.SLAB, copy(level, at, 1), Weighing.light(level, Weighing.SLAB), floor, null, null);
                else if (room >= 1) Load.take(p, Load.Kind.BLOCK, HeftShape.one(of), 1, floor, null, null);
                return false;
            }
        });
        return true;
    }
    /** A slab that never left the ground: what is lifted where nothing may really break. */
    static HeftShape copy(ServerLevel level, BlockPos at, int half) {
        List<HeftShape.Cell> out = new java.util.ArrayList<>();
        BlockState middle = level.getBlockState(at);
        if (!middle.isCollisionShapeFullBlock(level, at)) middle = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
            BlockState s = level.getBlockState(at.offset(x, 0, z));
            out.add(new HeftShape.Cell(new BlockPos(x, 0, z), s.isCollisionShapeFullBlock(level, at.offset(x, 0, z)) && level.getBlockEntity(at.offset(x, 0, z)) == null ? s : middle));
        }
        return new HeftShape(List.copyOf(out), false);
    }

    // ---- The pull itself

    static final class Pull extends Casts.Cast {
        private final Entity body;
        private final BlockPos block;
        private final boolean gently;
        private boolean straining;
        private List<BlockPos> tree = List.of();

        Pull(ServerPlayer p, Entity body, BlockPos block, boolean gently) { super(p, NewPowers.HEAVYWEIGHT); this.body = body; this.block = block; this.gently = gently; }

        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.HOLD.key);
            if (age == 1) {
                pose(p, gently ? ArmPose.HEAVY_GENTLE : ArmPose.HEAVY_GRAB, gently ? 22 : 16);
                if (body != null) grip(p, body);
                else show(p, Piece.HEAVY_GRIP, Vec3.atCenterOf(block).add(0, .5, 0), p.getEyePosition().subtract(0, .4, 0), .9, null);
                sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .7F, .7F);
            }
            if (body != null) {
                if (!body.isAlive() || body.isRemoved() || body.distanceTo(p) > reach(p) + 2 + body.getBbWidth() / 2) return false;
                int weight = Weighing.of(body);
                if (weight <= QUICK_WEIGHT || gently) return age < LIFTS || lift(weight);
                if (!held) { if (age < HOLD_AT) return true; say(p, "heavyweight.heroesevolved.keep_pulling"); return false; }
                strain();
                return age < STRAINS || lift(weight);
            }
            if (gently) return age < LIFTS || single(true);
            if (!held && !straining) return age < LIFTS || single(false);
            if (age < HOLD_AT) return true;
            if (!straining) tree = Ground.tree(p, level, block);
            strain();
            if (!held) return single(false);
            return age < STRAINS || big();
        }
        /** Nothing yet: the back is straight, the legs shake, and it hardly moves. */
        private void strain() {
            if (straining) return;
            straining = true;
            flag(p, STRAIN, true);
            pose(p, ArmPose.HEAVY_HEAVE, STRAINS - HOLD_AT + HEAVES + 8);
            sound(p, p.position(), cue(PowerCue.CHARGE), .8F, 1);
        }

        private boolean lift(int weight) {
            Vec3 floor = body.position();
            boolean friend = body instanceof LivingEntity && Allies.allied(p, body);
            boolean tower = friend && body instanceof ServerPlayer other && Load.of(other).stream().anyMatch(h -> h.kind == Load.Kind.FRIEND);
            if (Load.take(p, body, gently) == null) { full(p); return false; }
            up(p, body, weight);
            show(p, Piece.HEAVY_LETGO, floor, floor, .8, null, weight);
            if (weight > QUICK_WEIGHT) { thud(p, floor, weight); shake(p, floor, 8, .3F, 5); }
            if (tower) Techniques.find(p, NewPowers.HEAVYWEIGHT, "human_tower");
            if (body instanceof LivingEntity t && !friend && !gently) second(p, t);
            return false;
        }
        /** One block out of the ground, or off a wall; sneaking, anything somebody placed, and a chest with what is in it. */
        private boolean single(boolean own) {
            if (!Ground.comesUp(p, level, block, own)) return false;
            BlockState state = level.getBlockState(block);
            Vec3 mid = Vec3.atCenterOf(block);
            int weight = Weighing.of(level, state);
            if (!Load.fits(p, weight)) { full(p); return false; }
            if (state.is(Weighing.STORE) && level.getBlockEntity(block) != null) {
                if (Ground.copied(level, block) || !com.jayptucker.heroesevolved.effects.WorldMutationPolicy.canEdit(p, level, block)) return false;
                UUID id = Stored.up(level, block);
                if (id == null || Load.take(p, Load.Kind.BLOCK, HeftShape.one(state), weight, mid, null, id) == null) return false;
                Techniques.find(p, NewPowers.HEAVYWEIGHT, "moving_day");
            } else {
                Ground.Hole hole = Ground.take(p, level, List.of(block));
                if (hole == null || Load.take(p, Load.Kind.BLOCK, HeftShape.one(state), weight, mid, hole, null) == null) return false;
            }
            show(p, Piece.HEAVY_TEAR, mid.add(0, .5, 0), p.position(), .55, null, Block.getId(state));
            sound(p, mid, state.getSoundType().getBreakSound(), 1, .75F);
            show(p, Piece.HEAVY_STACK, p.position(), p.position().add(StyleHits.level(p)), 1, p, weight);
            return false;
        }
        /** A tree by its roots, or a slab of the ground. */
        private boolean big() {
            boolean trunk = !tree.isEmpty();
            int weight = Weighing.light(level, trunk ? Weighing.TREE : Weighing.SLAB);
            if (!Load.fits(p, weight)) return single(false);
            List<BlockPos> cells = trunk ? tree : Ground.slab(p, level, block, 1);
            if (!trunk && (cells.size() < 5 || !cells.contains(block))) return single(false);
            BlockPos by = cells.get(0);
            BlockState of = level.getBlockState(by);
            HeftShape shape = Ground.copied(level, by) && !trunk ? copy(level, by, 1) : Ground.shape(level, cells, by, trunk);
            Vec3 floor = Vec3.atBottomCenterOf(by).add(0, trunk ? 0 : 1, 0), mid = Vec3.atLowerCornerOf(by).add(shape.middle());
            Ground.Hole hole = Ground.take(p, level, cells);
            if (hole == null || Load.take(p, trunk ? Load.Kind.TREE : Load.Kind.SLAB, shape, weight, trunk ? floor.add(0, 1, 0) : mid, hole, null) == null) return false;
            show(p, Piece.HEAVY_TEAR, floor, p.position(), trunk ? 1.5 : 1.8, null, Block.getId(trunk ? level.getBlockState(by.relative(Direction.DOWN)) : of));
            show(p, Piece.HEAVY_STACK, p.position(), p.position().add(StyleHits.level(p)), 1, p, weight);
            sound(p, floor, trunk ? SoundEvents.WOOD_BREAK : of.getSoundType().getBreakSound(), 1.4F, .6F);
            thud(p, floor, weight);
            shake(p, floor, 14, .5F, 8);
            return false;
        }
        @Override protected void end() { if (straining) flag(p, STRAIN, false); }
    }
    /** Still held on this tick, a pull is a strain. */
    private static final int HOLD_AT = Press.HOLD;

    /** On the run: the first foe in the way, without breaking step. */
    private static final class Scoop extends Casts.Cast {
        Scoop(ServerPlayer p) { super(p, NewPowers.HEAVYWEIGHT); }
        @Override protected boolean tick() {
            if (age == 1) pose(p, ArmPose.HEAVY_SCOOP, 16);
            Vec3 dir = StyleHits.level(p);
            for (LivingEntity t : foes(p, p.position().add(dir.scale(1.4)).add(0, 1, 0), SCOOP_REACH)) {
                if (t.position().subtract(p.position()).dot(dir) < -.3) continue;
                if (Casts.boss(t)) { rug(p, t); return false; }
                if (Load.refuses(p, t, false) != null || stopped(p, t)) continue;
                if (!Load.fits(p, Weighing.of(t))) { full(p); return false; }
                grip(p, t);
                if (Load.take(p, t, false) == null) continue;
                up(p, t, Weighing.of(t));
                StyleMotion.push(p, dir.scale(Math.max(.42, p.getDeltaMovement().horizontalDistance())).add(0, p.getDeltaMovement().y, 0));
                second(p, t);
                return false;
            }
            if (age < 12) return true;
            // Nobody in the way: up comes a piece of the ground itself.
            BlockPos at = BlockPos.containing(p.position().add(dir.scale(.9)).subtract(0, .3, 0));
            if (Ground.comesUp(p, level, at, false) && Load.fits(p, 1)) {
                BlockState state = level.getBlockState(at);
                Ground.Hole hole = Ground.take(p, level, List.of(at));
                if (hole != null && Load.take(p, Load.Kind.BLOCK, HeftShape.one(state), Weighing.of(level, state), Vec3.atCenterOf(at), hole, null) != null)
                    show(p, Piece.HEAVY_TEAR, Vec3.atCenterOf(at).add(0, .5, 0), p.position(), .55, null, Block.getId(state));
            }
            return false;
        }
    }
    static void forget(ServerPlayer p) { REACHED.remove(p.getUUID()); }
    static void clear() { REACHED.clear(); STUMBLED.clear(); }
}
