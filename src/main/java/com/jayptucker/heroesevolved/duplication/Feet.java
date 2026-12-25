package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * Their feet are their own, and that is all that is. Told nothing they walk along, and spread out round whoever is being
 * fought, each to a side of its own; told one thing they go and do it. Nothing here chooses a foe or throws a blow, but
 * for one: someone goes for one of them while its owner's hands are still, and it steps back and hits back, at half.
 */
final class Feet {
    private static final double WALK = .23, CIRCLE = .36;

    private Feet() {}

    static void tick(Selves s, long now) {
        ServerPlayer p = s.p;
        List<One> ones = s.ones();
        if (ones.isEmpty()) return;
        LivingEntity foe = foe(s, now);
        double pace = Math.clamp(p.getDeltaMovement().horizontalDistance() + p.getKnownMovement().horizontalDistance() * .2 + .06, WALK, .95), leash = leash(p);
        int round = 0, along = 0, sides = 1;
        if (foe != null) for (One o : ones) if (o.copies() && o.job == Job.FOLLOW) sides++;
        for (One o : ones) {
            if (!o.open()) { o.face(p.position()); continue; }
            see(o, now);
            if (o.carrying()) continue;
            if (now > o.until) o.told(Job.FOLLOW, null, null);
            double far = o.at().distanceToSqr(p.position());
            if (far > leash * leash) { if (o.job != Job.FOLLOW) { o.told(Job.FOLLOW, null, null); say(p, "duplication.heroesevolved.too_far"); } }
            if (o.job.stays() && o.job != Job.HOLD && o.job != Job.SPOT) { still(o, now); continue; }
            if (hitsBack(s, o, now)) continue;
            switch (o.job) {
                case FOLLOW -> {
                    if (foe != null && o.at().distanceToSqr(foe.position()) < 26 * 26) circle(p, o, foe, ++round, sides);
                    else follow(p, o, along++, pace, now);
                }
                case FOE -> {
                    if (o.mark == null || !o.mark.isAlive() || o.mark.isRemoved() || o.mark.level() != p.level()) { o.told(Job.FOLLOW, null, null); break; }
                    // On the far side of it from them, wherever it goes, and each with a side of its own.
                    int k = 1, n = 1;
                    for (One other : s.ones()) if (other.job == Job.FOE && other.mark == o.mark) { n++; if (other == o) k = n - 1; }
                    circle(p, o, o.mark, k, n);
                }
                case FRIEND -> {
                    if (o.mark == null || !o.mark.isAlive() || o.mark.level() != p.level()) { o.told(Job.FOLLOW, null, null); break; }
                    LivingEntity by = near(p, o.mark.position(), 9);
                    Vec3 spot = by == null ? beside(o.mark.position(), o.mark.getLookAngle().multiply(1, 0, 1).normalize(), 0)
                            : o.mark.position().add(by.position().subtract(o.mark.position()).multiply(1, 0, 1).normalize().scale(1.15));
                    o.walk(spot, by == null ? .3 : .5, by == null ? 1.4 : .4);
                    if (by != null) o.face(by.position());
                }
                case HOLD -> hold(o, now);
                case SPOT -> { if (o.walk(o.post, .32, .5) && now % 30 == 0) watch(p, o); }
                case WALK -> {
                    if (o.mark != null && o.mark.isAlive()) o.post = o.mark.position();
                    if (!o.walk(o.post, .26, .8)) {} else if (o.mark == null) o.body.runToward(o.body.getLookAngle().multiply(1, 0, 1).normalize().scale(.24));
                }
                case ERRAND -> { if (o.walk(o.post, .42, 1.3) && o.block != null) DuplicationNodes.arrived(p, o); }
                case CARRY_ON -> MindElsewhere.tick(s, o, now);
                default -> {}
            }
        }
    }

    static double leash(ServerPlayer p) { return level(p) >= 20 ? LONG_LEASH : LEASH; }

    /** Whoever they are fighting: the one in their eye if it is a foe that means it, or the last one they struck. */
    private static LivingEntity foe(Selves s, long now) {
        ServerPlayer p = s.p;
        if (now % 5 == 0) {
            LivingEntity seen = StyleHits.aimed(p, 11, .8);
            if (seen != null && (seen instanceof Enemy && !(seen instanceof net.minecraft.world.entity.monster.EnderMan && ((Mob) seen).getTarget() == null) || seen instanceof Mob mob && mob.getTarget() != null || seen == s.foe)) { s.foe = seen; s.foeAt = now; }
        }
        return s.foe;
    }
    static LivingEntity near(ServerPlayer p, Vec3 at, double radius) {
        LivingEntity best = null;
        double least = radius * radius;
        for (LivingEntity t : StyleHits.foes(p, at, radius)) if (t instanceof Enemy || t instanceof Mob m && m.getTarget() != null || t instanceof net.minecraft.world.entity.player.Player) { double d = t.position().distanceToSqr(at); if (d < least) { least = d; best = t; } }
        return best;
    }

    private static void circle(ServerPlayer p, One o, LivingEntity foe, int k, int n) {
        Vec3 spot = round(foe.position(), p.position(), k, n, foe.getBbWidth() * .5 + 1.25);
        Vec3 to = spot.subtract(o.at()).multiply(1, 0, 1);
        // Never through it: round the side it is nearer to.
        Vec3 off = o.at().subtract(foe.position()).multiply(1, 0, 1);
        double keep = foe.getBbWidth() * .5 + 1;
        if (to.length() > 1.2 && Selves.off(foe.position(), o.at(), spot.multiply(1, 0, 1).add(0, o.at().y, 0)) < keep && off.length() < keep + 3 && off.lengthSqr() > .01) {
            Vec3 way = off.normalize(), across = new Vec3(-way.z, 0, way.x);
            if (across.dot(to) < 0) across = across.scale(-1);
            spot = foe.position().add(way.scale(keep + .5)).add(across.scale(1.5));
        }
        o.walk(spot, CIRCLE, .35);
        o.face(foe.position());
        o.body.setXRot(p.getXRot());
    }

    private static void follow(ServerPlayer p, One o, int k, double pace, long now) {
        Vec3 way = StyleHits.level(p), spot = beside(p.position(), way, k);
        double far = o.at().distanceTo(p.position()), off = o.at().subtract(spot).horizontalDistance();
        boolean still = p.getKnownMovement().horizontalDistanceSqr() < .002;
        // Lost for good behind something: folded shut there, and opened out here.
        if (far > 28 || o.stuck > 60 && far > 6) {
            Vec3 at = Selves.of(p).room(spot);
            if (at != null) {
                show(p, Piece.DUP_HOME, o.at(), p.position(), .6, p, 0);
                o.put(at); o.stuck = 0;
                show(p, Piece.DUP_SPLIT, p.position(), at, 1, p, o.body.getId());
                sound(p, at, SoundEvents.BOOK_PAGE_TURN, 1, 1);
                return;
            }
        }
        if (!(still && far < 3.6 && far > .9) && off > .4) o.walk(spot, far > 6 ? Math.max(.42, pace * 1.35) : pace * 1.1, .4);
        else o.body.runToward(Vec3.ZERO);
        // One of them keeps watch behind, from Level 20, whenever they all stand still.
        boolean back = still && level(p) >= 20 && k == 0;
        o.body.face(p.getYRot() + (back ? 180 : 0));
        o.body.setXRot(back ? 0 : p.getXRot());
    }

    private static void still(One o, long now) {
        o.body.runToward(Vec3.ZERO);
        if (now % 20 == 0) o.pose(o.job == Job.FOLDED ? ArmPose.DUP_FOLDED : ArmPose.DUP_SIT, 26);
        if (o.job == Job.FOLDED) Scatter.waits(o);
        // Good at Waiting: it mends while it sits, and twice as fast by a fire or a bed.
        if (o.job == Job.SIT && now % 60 == 0 && has(o.p, "good_at_waiting") && o.p.getHealth() < o.p.getMaxHealth()) mend(o, cosy(o) ? 2 : 1);
    }
    static void mend(One o, float hearts) {
        float room = Math.min(hearts, o.p.getMaxHealth() - o.p.getHealth());
        if (room <= 0) return;
        if (!Selves.of(o.p).whole()) o.hearts += room;
        o.p.setHealth(o.p.getHealth() + room);
        show(o.p, Piece.DUP_HEARTS, o.at(), o.centre(), .7, o.body, 1);
    }
    private static boolean cosy(One o) {
        for (BlockPos at : BlockPos.betweenClosed(o.body.blockPosition().offset(-3, -1, -3), o.body.blockPosition().offset(3, 2, 3))) {
            BlockState state = o.level().getBlockState(at);
            if (state.is(net.minecraft.tags.BlockTags.CAMPFIRES) || state.is(net.minecraft.tags.BlockTags.BEDS) || state.is(net.minecraft.tags.BlockTags.FIRE)) return true;
        }
        return false;
    }

    /** Someone goes for one of them, and its owner's hands have been still a while. */
    private static boolean hitsBack(Selves s, One o, long now) {
        LivingEntity by = o.struckBy;
        boolean alone = has(s.p, "two_places") && !o.job.copies();
        // Two Places at Once: one that has been posted fights as well as they would.
        if (alone && (by == null || !by.isAlive())) by = near(s.p, o.at(), 7);
        if (by == null || !by.isAlive() || !Casts.foe(s.p, by) || !alone && (now - o.struckAt > 60 || now - s.handsAt < 20)) return false;
        if (o.job == Job.FRIEND) return false;
        double far = o.at().distanceTo(by.position()), reach = by.getBbWidth() * .5 + 2;
        if (o.job == Job.HOLD && far > reach + .5) return false;
        o.face(by.position());
        if (!alone && now - o.struckAt < 8) { Vec3 back = o.at().subtract(by.position()).multiply(1, 0, 1); if (back.lengthSqr() > .01) o.body.runToward(back.normalize().scale(.18)); o.face(by.position()); return true; }
        if (far > reach) { if (alone && far > 9) return false; o.walk(by.position(), .33, reach * .8); return true; }
        o.body.runToward(Vec3.ZERO);
        o.face(by.position());
        if (now - o.hitBackAt < (alone ? 14 : 22)) return true;
        o.hitBackAt = now;
        o.pose(o.body.getRandom().nextBoolean() ? ArmPose.DUP_JAB : ArmPose.DUP_HOOK, 10);
        LivingEntity at = by;
        after(s.p, 3, () -> { if (at.isAlive() && o.here()) { Casts.hurt(s.p, at, Hands.arm(s.p) * (alone ? 1 : .5)); Hands.fan(s.p, at, 1, Math.max(2, s.count()), .7, o.at()); } });
        return true;
    }

    /** What it was told to keep hold of. */
    private static void hold(One o, long now) {
        if (o.block == null) { o.told(Job.SPOT, null, null); return; }
        ServerLevel level = o.level();
        BlockState state = level.getBlockState(o.block);
        boolean plate = state.getBlock() instanceof BasePressurePlateBlock;
        if (!Hands.pulls(state) && !plate) { o.told(Job.FOLLOW, null, null); return; }
        if (!o.walk(o.post, .34, plate ? .3 : .9)) return;
        if (!plate) o.face(Vec3.atCenterOf(o.block));
        if (now % 20 == 0) o.pose(ArmPose.DUP_KEEP, 26);
        if (plate) { if (now % 4 == 0) state.entityInside(level, o.block, o.body); return; }
        if (now % 5 != 0) return;
        if (state.getBlock() instanceof ButtonBlock button) { if (!state.getValue(BlockStateProperties.POWERED)) button.press(state, level, o.block, null); }
        else if (state.getBlock() instanceof LeverBlock lever) { if (!state.getValue(BlockStateProperties.POWERED)) lever.pull(state, level, o.block, null); }
        else if (state.getBlock() instanceof DoorBlock door) { if (!door.isOpen(state) && DoorBlock.isWoodenDoor(state)) door.setOpen(o.body, level, state, o.block, true); }
        else if ((state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock) && !state.getValue(BlockStateProperties.OPEN)) level.setBlock(o.block, state.setValue(BlockStateProperties.OPEN, true), 10);
    }
    /** It lets go: what it was pulling goes back as it was. */
    static void letGo(One o) {
        if (o.job != Job.HOLD || o.block == null || !o.level().hasChunkAt(o.block)) return;
        BlockState state = o.level().getBlockState(o.block);
        if (state.getBlock() instanceof LeverBlock lever && state.getValue(BlockStateProperties.POWERED)) lever.pull(state, o.level(), o.block, null);
        else if (state.getBlock() instanceof DoorBlock door && door.isOpen(state)) door.setOpen(o.body, o.level(), state, o.block, false);
    }

    private static void watch(ServerPlayer p, One o) {
        LivingEntity by = near(p, o.at(), 12);
        if (by != null) o.face(by.position()); else o.body.face(o.body.getYRot() + 40);
    }

    /** What one of them sees, the rest know. */
    private static void see(One o, long now) {
        if (now % 20 != 0) return;
        for (LivingEntity t : StyleHits.foes(o.p, o.at(), 14)) if (o.saw.size() < 40 && o.body.hasLineOfSight(t)) o.saw.add(t.getUUID());
        // To monsters there is no telling them apart: they go for whichever is nearest.
        for (Mob mob : o.level().getEntitiesOfClass(Mob.class, o.body.getBoundingBox().inflate(16), m -> m.getTarget() == o.p && !Casts.boss(m) && !Selves.Lost.is(m, o.body)))
            if (o.job != Job.SIT && mob.distanceToSqr(o.body) < mob.distanceToSqr(o.p) * .8) mob.setTarget(o.body);
        for (Mob mob : o.level().getEntitiesOfClass(Mob.class, o.body.getBoundingBox().inflate(16), m -> m.getTarget() == o.body))
            if (mob.distanceToSqr(o.p) < mob.distanceToSqr(o.body) * .6 || o.job == Job.SIT && now - o.struckAt > 100) mob.setTarget(o.job == Job.SIT ? null : o.p);
    }
}
