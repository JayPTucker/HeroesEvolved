package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Mind Elsewhere: the one they leave goes on with what they were doing, digging or fighting or walking, for a minute. */
final class MindElsewhere {
    static final int LASTS = 1200;
    private static final int DUG_LATELY = 60, FOUGHT_LATELY = 80;

    private MindElsewhere() {}

    /** Called as they change: {@code o} is now standing where they were. */
    static void leave(ServerPlayer p, Selves s, One o, Vec3 motion) {
        DuplicationEvents.Dug dug = DuplicationEvents.dug(p);
        LivingEntity foe = s.foe;
        if (foe != null && foe.isAlive() && s.now() - s.foeAt < FOUGHT_LATELY && foe.distanceToSqr(o.body) < 144) o.told(Job.CARRY_ON, foe, o.at());
        else if (dug != null && s.now() - dug.at() < DUG_LATELY) { o.told(Job.CARRY_ON, null, o.at()); o.block = dug.pos(); }
        else if (motion.horizontalDistanceSqr() > .004) { o.told(Job.CARRY_ON, null, null); o.post = o.at().add(motion.multiply(1, 0, 1).normalize().scale(400)); }
        else return;
        o.until = s.now() + LASTS;
    }

    static void tick(Selves s, One o, long now) {
        ServerPlayer p = o.p;
        if (o.mark != null) {
            if (!o.mark.isAlive() || o.mark.isRemoved()) { LivingEntity next = Feet.near(p, o.at(), 9); if (next == null) { o.told(Job.FOLLOW, null, null); return; } o.mark = next; }
            double reach = o.mark.getBbWidth() * .5 + 2;
            if (o.at().distanceTo(o.mark.position()) > reach) { o.walk(o.mark.position(), .34, reach * .8); return; }
            o.body.runToward(Vec3.ZERO);
            o.face(o.mark.position());
            if (now - o.hitBackAt < 13) return;
            o.hitBackAt = now;
            o.pose(now % 2 == 0 ? ArmPose.DUP_JAB : ArmPose.DUP_HOOK, 9);
            LivingEntity at = o.mark;
            DuplicationService.after(p, 3, () -> { if (at.isAlive() && o.here()) { Casts.hurt(p, at, Hands.arm(p)); Hands.fan(p, at, 1, 2, .75, o.at()); } });
            return;
        }
        if (o.block != null) { digs(p, o, now); return; }
        o.walk(o.post, .22, 1);
        if (o.stuck > 40) o.told(Job.FOLLOW, null, null);
    }

    /** On along the same stone, with their tool, at an ordinary pace. */
    private static void digs(ServerPlayer p, One o, long now) {
        BlockState kind = o.level().getBlockState(o.block);
        DuplicationEvents.Dug dug = DuplicationEvents.dug(p);
        if (kind.isAir() || dug != null && kind.getBlock() != dug.was().getBlock()) {
            BlockPos next = null;
            double least = 5 * 5;
            if (dug != null) for (BlockPos at : BlockPos.betweenClosed(o.body.blockPosition().offset(-4, -1, -4), o.body.blockPosition().offset(4, 3, 4))) {
                if (o.level().getBlockState(at).getBlock() != dug.was().getBlock()) continue;
                double d = at.distToCenterSqr(o.at().add(0, 1, 0));
                if (d < least && at.getY() >= o.body.blockPosition().getY()) { least = d; next = at.immutable(); }
            }
            if (next == null) { o.told(Job.FOLLOW, null, null); return; }
            o.block = next;
        }
        Vec3 c = Vec3.atCenterOf(o.block);
        if (!o.walk(c, .22, 2.6)) return;
        o.face(c);
        if (now % 6 == 0) o.swing();
        float each = Math.max(.004F, kind.getDestroyProgress(p, o.level(), o.block));
        if (now - o.hitBackAt < Math.clamp((long) (1 / each), 4, 200)) return;
        o.hitBackAt = now;
        if (!WorldMutationPolicy.mayAffect(p, o.level(), o.block)) { o.told(Job.FOLLOW, null, null); return; }
        Hands.working = true;
        try { p.gameMode.destroyBlock(o.block); } finally { Hands.working = false; }
    }
}
