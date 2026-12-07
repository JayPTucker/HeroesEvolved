package com.jayptucker.heroesevolved.company;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

import static com.jayptucker.heroesevolved.company.CompanyGeometry.*;

/**
 * A raid's breacher flushes out whoever hides. He opens doors on his way in; with mob griefing on, he smashes the glass
 * between him and someone he can't see; and at anyone out of every agent's sight for {@link CompanyGeometry#BANG_HIDDEN}
 * (or sitting in one place as long), he winds up and lobs a {@link Flashbang} over their cover, if the arc is clear.
 */
final class Breacher extends Goal {
    private final CompanyAgentEntity a;
    private int windup, wait, smash;
    private Vec3 to;

    Breacher(CompanyAgentEntity agent) {
        this.a = agent;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() {
        if (wait > 0) wait--;
        LivingEntity target = a.getTarget();
        Squad squad = a.squad();
        if (wait > 0 || a.bangs() <= 0 || squad == null || target == null || !target.isAlive() || a.outCold()
                || !(a.level() instanceof ServerLevel level) || com.jayptucker.heroesevolved.weapons.Stun.held(a)) return false;
        if (a.distanceToSqr(target) > BANG_THROW * BANG_THROW || a.distanceToSqr(target) < 4 * 4) return false;
        if (squad.unseen(target) < BANG_HIDDEN && squad.still(target) < BANG_HIDDEN * 2) return false;
        Vec3 spot = target.position();
        if (!Flashbang.clear(level, a.getEyePosition(), spot, a)) { wait = 10; return false; }
        to = spot;
        return true;
    }

    @Override public boolean canContinueToUse() { return windup < BANG_WINDUP && a.isAlive() && !a.outCold(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() {
        windup = 0;
        a.crouch(false);
        a.getNavigation().stop();
        if (CompanyOps.of(a) instanceof Raid raid) raid.speak(a, "Flash out!", 32);
    }

    @Override public void tick() {
        windup++;
        a.getLookControl().setLookAt(to.x, to.y + 1, to.z);
        if (windup == BANG_WINDUP - 2) a.swing(net.minecraft.world.InteractionHand.OFF_HAND);
        if (windup >= BANG_WINDUP && a.level() instanceof ServerLevel level) {
            if (Flashbang.toss(level, a, to) != null) a.bangs(a.bangs() - 1);
        }
    }

    @Override public void stop() {
        windup = 0;
        wait = BANG_HIDDEN * 2;
    }

    /**
     * Called every second while he fights: the glass between him and a target he can't see, within three blocks, smashed
     * (only with mob griefing on).
     */
    static void smash(CompanyAgentEntity a) {
        LivingEntity target = a.getTarget();
        if (target == null || !(a.level() instanceof ServerLevel level) || a.getSensing().hasLineOfSight(target)
                || a.distanceToSqr(target) > BANG_THROW * BANG_THROW
                || !net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, a)) return;
        BlockHitResult hit = level.clip(new ClipContext(a.getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, a));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getLocation().distanceToSqr(a.getEyePosition()) > 3 * 3) return;
        BlockPos pos = hit.getBlockPos();
        var state = level.getBlockState(pos);
        if (!state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS) && !state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES)) return;
        a.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        level.destroyBlock(pos, false, a);
        level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1, .9F);
    }
}
