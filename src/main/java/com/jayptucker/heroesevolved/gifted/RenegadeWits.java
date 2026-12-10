package com.jayptucker.heroesevolved.gifted;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * How a renegade moves in a fight (Trello #290: they stood stuck, used one or two moves, and did nothing at all once
 * nullified). One per renegade or taken asset, beside its {@link RenegadeFight}.
 * <ul>
 *   <li><b>Every move gets used.</b> It walks to the range band of the move its rotation wants next (the one longest
 *   unused), backing off from a foe too close for it, not only to the shortest reach of all its moves.</li>
 *   <li><b>It never stands still.</b> In its band it circles its foe, turning about when it bumps into something.</li>
 *   <li><b>It gets unstuck.</b> A foe it can't reach (up a pillar, behind walls) for {@link #STUCK_TICKS} is left alone
 *   for {@link #SHUN_TICKS}: it goes back to its siege, the town, which brings the player down to it.</li>
 *   <li><b>Nullified, it fights with a sword or runs</b> ({@link #nullified}): hurt, or outnumbered, it runs from the
 *   nearest player; otherwise it draws a sword and comes at them. The sword goes when its power comes back.</li>
 * </ul>
 */
final class RenegadeWits {
    /** No closer to the foe than this (blocks) past a move's own minimum, and this inside its maximum. */
    static final double BAND_IN = 1, BAND_OUT = 1.5;
    /** It has made no headway toward a foe for this long: it is stuck. */
    static final int STUCK_TICKS = 80;
    /** A foe it couldn't reach is left alone this long. */
    static final int SHUN_TICKS = 200;
    /** Nullified, it runs below this share of its health, or from this many players within {@link #CROWD}. */
    static final float RUN_HEALTH = .4F;
    static final int CROWD_SIZE = 2;
    static final double CROWD = 12;
    /** A sword swing every this many ticks. */
    static final int SWING = 20;

    private final GiftedMob g;
    private Vec3 lastAt;
    private int progressAt;
    private double lastDistance = Double.MAX_VALUE;
    private float strafe = .55F;
    private int flipAt;
    private int swingAt;
    private int runPickAt;
    boolean armed;
    /** The foe it gave up on, and until when. */
    UUID shunned;
    int shunnedUntil;

    RenegadeWits(GiftedMob g) { this.g = g; }

    boolean shuns(LivingEntity t) { return t.getUUID().equals(shunned) && g.now() < shunnedUntil; }

    /** Whether it is stuck on its present foe (tests, and the siege asks before wrecking). */
    boolean stuck() { return lastAt != null && g.now() - progressAt >= STUCK_TICKS; }

    /** The move it wants next, in or out of range: its rotation's pick of those not cooling down; null if all are. */
    MobMoves.Move wanted() {
        MobMoves.Move best = null;
        int bestAt = Integer.MAX_VALUE;
        for (MobMoves.Move m : MobMoves.known(g.movePower(), g.gift.rarity(), g.unbound)) {
            if (g.cooling(m.id())) continue;
            if (g.fight != null && m.id().equals(g.fight.followUp)) return m;
            int at = (g.fight == null ? -1000 : g.fight.lastUsed.getOrDefault(m.id(), -1000)) - (m.signature() ? 1 : 0);
            if (at < bestAt) { bestAt = at; best = m; }
        }
        return best;
    }

    /** Where to stand for {@code move}: its band, {@code [near, far]} blocks from the foe. */
    static double[] band(MobMoves.Move move) {
        double near = Math.max(2, move.minRange() + BAND_IN), far = move.maxRange() - BAND_OUT;
        if (far < near) near = far = (move.minRange() + move.maxRange()) / 2;
        return new double[]{near, far};
    }

    /** Into the band of the move it wants next, then round its foe; out of a stall if it is stuck. */
    void position(LivingEntity target) {
        Mob mob = g.mob;
        mob.getLookControl().setLookAt(target, 30, 30);
        int now = g.now();
        double distance = mob.distanceTo(target);
        boolean sight = mob.hasLineOfSight(target);
        MobMoves.Move next = wanted();
        double[] band = next != null ? band(next) : new double[]{Math.max(3, g.reach() - 2), g.reach()};
        boolean needsSight = next == null || next.needsSight();

        // Headway: nearer the foe, or well moved, since it last checked.
        if (lastAt == null || distance < lastDistance - .75 || mob.position().distanceToSqr(lastAt) > 2.25
                || distance <= band[1] && (sight || !needsSight)) {
            lastAt = mob.position(); lastDistance = distance; progressAt = now;
        }
        if (stuck()) {
            if (mob.onGround()) mob.getJumpControl().jump();
            if (now - progressAt >= STUCK_TICKS * 2 || (now - progressAt) % 20 == 0 && unreachable(target)) {
                // Leave them be a while: it goes back to the town, and they have to come down to it.
                shunned = target.getUUID();
                shunnedUntil = now + SHUN_TICKS;
                if (mob.getTarget() == target) mob.setTarget(null);
                mob.getNavigation().stop();
                lastAt = null;
                lastDistance = Double.MAX_VALUE;
                return;
            }
        }

        if (distance > band[1] || needsSight && !sight) {
            mob.getMoveControl().strafe(0, 0);
            if (mob.getNavigation().isDone() || now % 10 == 0) mob.getNavigation().moveTo(target, 1.0);
        } else if (distance < band[0]) {
            // Too close for the move it wants: give ground.
            if (mob instanceof PathfinderMob walker && (mob.getNavigation().isDone() || now % 20 == 0)) {
                Vec3 away = DefaultRandomPos.getPosAway(walker, 8, 4, target.position());
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.15);
                else { mob.getNavigation().stop(); mob.getMoveControl().strafe(-.6F, strafe); }
            }
        } else {
            // In its band: it circles, never a statue, and turns about when it walks into something.
            mob.getNavigation().stop();
            if (mob.horizontalCollision || now >= flipAt) { strafe = -strafe; flipAt = now + 40 + mob.getRandom().nextInt(40); }
            mob.getMoveControl().strafe(0, strafe);
        }
    }

    /** No path reaches them (it would end more than two blocks off). */
    private boolean unreachable(LivingEntity target) {
        Path path = g.mob.getNavigation().createPath(target, 0);
        return path == null || !path.canReach() && path.getEndNode() != null
                && path.getEndNode().asVec3().distanceToSqr(target.position()) > 4;
    }

    /**
     * Its power is off (a Nullifier round, a field, the necklace): hurt or outnumbered it runs from the nearest player,
     * otherwise it draws a sword and fights with that.
     */
    void nullified(LivingEntity target) {
        Mob mob = g.mob;
        int now = g.now();
        Player near = mob.level().getNearestPlayer(mob, CROWD * 2);
        int crowd = 0;
        for (Player p : mob.level().players())
            if (!p.isSpectator() && !p.isCreative() && p.isAlive() && p.distanceToSqr(mob) <= CROWD * CROWD) crowd++;
        boolean run = near != null && !near.isCreative() && !near.isSpectator()
                && (mob.getHealth() < mob.getMaxHealth() * RUN_HEALTH || crowd >= CROWD_SIZE);
        if (run) {
            sheathe();
            if (mob instanceof PathfinderMob walker && (mob.getNavigation().isDone() || now >= runPickAt)) {
                Vec3 away = DefaultRandomPos.getPosAway(walker, 16, 7, near.position());
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
                runPickAt = now + 40;
            }
            return;
        }
        if (target == null) { sheathe(); return; }
        if (!armed) {
            armed = true;
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            mob.setDropChance(EquipmentSlot.MAINHAND, 0);
            mob.level().playSound(null, mob.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, 1, .8F);
        }
        mob.getLookControl().setLookAt(target, 30, 30);
        if (mob.isWithinMeleeAttackRange(target) && mob.hasLineOfSight(target)) {
            mob.getNavigation().stop();
            if (now >= swingAt) {
                swingAt = now + SWING;
                mob.swing(InteractionHand.MAIN_HAND);
                mob.doHurtTarget(target);
            }
        } else if (mob.getNavigation().isDone() || now % 10 == 0) mob.getNavigation().moveTo(target, 1.15);
    }

    /** Its power is back: the sword goes, and it fights with the gift again. */
    void restored() { sheathe(); }

    private void sheathe() {
        if (!armed) return;
        armed = false;
        g.mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }
}
