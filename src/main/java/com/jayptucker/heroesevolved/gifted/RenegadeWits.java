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
 * How a hostile gifted mob moves in a fight (Trello #290: renegades stood stuck, used one or two moves, and did nothing at
 * all once nullified). One per renegade or taken asset, beside its {@link RenegadeFight}; and one for every other hostile
 * one (December 2026: a powered zombie rolled dice between whatever was in reach and walked straight at you in between).
 * Those others have habits of their own, a zombie's claws and a skeleton's bow, so:
 * <ul>
 *   <li>They hold to this <b>only while a power is ready</b> ({@link #wants}). Then, and while they cast, their own goals wait
 *   ({@link Holding}); while everything cools down they are a zombie or a skeleton again.</li>
 *   <li>They pick what suits the fight ({@link FightRead}), walk to where it works from, and give up on it for something
 *   nearer after {@link #PATIENCE}. They never shun a foe, and a dampened one just goes back to its claws.</li>
 * </ul>
 * And for all of them:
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
    /** Not a renegade: how long it goes after the move it wants before anything in reach will do; how early it takes its place;
     *  how far off it stands at most; and how long it leaves off when it is stuck. */
    static final int PATIENCE = 60, EARLY = 12, OFF = 100;
    static final double FARTHEST = 13;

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
    /** Not a renegade: whether it is getting into place now, the move it goes after and since when, and until when it leaves off. */
    boolean holding;
    private MobMoves.Move plan;
    private int plannedAt, offUntil;

    RenegadeWits(GiftedMob g) { this.g = g; }

    boolean shuns(LivingEntity t) { return t.getUUID().equals(shunned) && g.now() < shunnedUntil; }

    /** Whether it is stuck on its present foe (tests, and the siege asks before wrecking). */
    boolean stuck() { return lastAt != null && g.now() - progressAt >= STUCK_TICKS; }

    // ------------------------------------------------------------------ those with habits of their own

    /** Its own goals wait while the power has its body: no bow, no claws and no wandering off in the middle of it. */
    static final class Holding extends net.minecraft.world.entity.ai.goal.Goal {
        private final GiftedMob g;
        Holding(GiftedMob g) { this.g = g; setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return GiftedMobs.of(g.mob) == g && g.holding(); }
        /** Its feet are its own again. */
        @Override public void stop() { g.standStill(); }
    }

    /** What it is about, for tests. */
    String describe() {
        LivingEntity t = g.target();
        return "after " + (t == null ? "nobody" : t.getName().getString() + " at " + g.mob.distanceTo(t)) + ", wants " + (plan == null ? "nothing" : plan.id()) + " since " + (g.now() - plannedAt)
                + ", ready in " + (g.readyAt - g.now()) + ", leaves off for " + (offUntil - g.now()) + (holding ? ", holding" : "") + (g.mob.getNavigation().isDone() ? "" : ", walking") + " at " + g.mob.position();
    }
    /** The tick begins: whatever held it last tick has to ask again. */
    void letGo() { holding = false; }
    /** A move has begun: what it wanted is done with. */
    void done() { plan = null; }

    /** Whether a power is ready, or nearly, and there is something it wants to do with it: then it takes its place for it. */
    boolean wants(LivingEntity target) {
        holding = g.now() >= g.readyAt - EARLY && g.now() >= offUntil && !g.mob.isPassenger() && planned(target) != null;
        return holding;
    }
    private MobMoves.Move planned(LivingEntity target) {
        if (plan != null && !g.cooling(plan.id()) && FightRead.useful(g, plan)) return plan;
        java.util.List<MobMoves.Move> rested = MobMoves.known(g.movePower(), g.gift.rarity(), g.unbound).stream().filter(m -> !g.cooling(m.id())).toList();
        plan = FightRead.pick(g, rested, target);
        plannedAt = g.now();
        return plan;
    }
    /** Of what it could do from here, {@code options}: what it wants, or after a while whatever suits best; or null, to walk on. */
    MobMoves.Move now(java.util.List<MobMoves.Move> options, LivingEntity target) {
        MobMoves.Move want = planned(target);
        if (want == null || options.contains(want)) return want;
        return g.now() - plannedAt > PATIENCE || g.now() < offUntil || g.mob.isPassenger() ? FightRead.pick(g, options, target) : null;
    }

    // ------------------------------------------------------------------

    /** The move it wants next, in or out of range: its rotation's pick of those not cooling down; null if all are. */
    MobMoves.Move wanted() {
        if (g.fight == null) return plan;
        MobMoves.Move best = null;
        int bestAt = Integer.MAX_VALUE;
        for (MobMoves.Move m : MobMoves.known(g.movePower(), g.gift.rarity(), g.unbound)) {
            if (g.cooling(m.id())) continue;
            if (m.id().equals(g.fight.followUp)) return m;
            int at = g.fight.lastUsed.getOrDefault(m.id(), -1000) - (m.signature() ? 1 : 0);
            if (at < bestAt) { bestAt = at; best = m; }
        }
        return best;
    }

    /** An electrokinetic goes to whoever it can't walk to as lightning, this often at most. */
    static final int BOLTS = 160;
    private int boltAt;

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
        if (g.fight == null && band[1] > FARTHEST) band = new double[] {Math.min(band[0], FARTHEST - 3), FARTHEST};
        boolean needsSight = next == null || next.needsSight();

        // Headway: nearer the foe, or well moved, since it last checked.
        if (lastAt == null || distance < lastDistance - .75 || mob.position().distanceToSqr(lastAt) > 2.25
                || distance <= band[1] && (sight || !needsSight)) {
            lastAt = mob.position(); lastDistance = distance; progressAt = now;
        }
        if (stuck() && g.fight == null) {
            // It can't get there: its own habits have it a while, and it does what it can from where they take it.
            offUntil = now + OFF;
            lastAt = null;
            lastDistance = Double.MAX_VALUE;
            holding = false;
            g.standStill();
            return;
        }
        if (stuck()) {
            // Lightning gets where legs don't: up a ledge, over a gap (never through a wall: MobBolt).
            if (now >= boltAt && com.jayptucker.heroesevolved.ability.registry.ModAbilities.ELECTROKINESIS_ID.equals(g.movePower()) && unreachable(target)) {
                boltAt = now + BOLTS;
                Vec3 to = MobBolt.beside(mob, target, 3.5);
                if (to != null && MobBolt.go(g, to, 3 * g.strength())) { lastAt = null; lastDistance = Double.MAX_VALUE; return; }
            }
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
                // Its back to a wall or a drop: round past them, then.
                if (away == null) away = round(target, band[0] + 1);
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.15);
                else { mob.getNavigation().stop(); mob.getMoveControl().strafe(-.6F, strafe); }
            }
        } else {
            // In its band: it circles, never a statue, and turns about when it walks into something.
            mob.getNavigation().stop();
            if (mob.horizontalCollision || now >= flipAt) { strafe = -strafe; flipAt = now + 40 + mob.getRandom().nextInt(40); }
            // (Not off a ledge.)
            if (!ground(target, strafe)) { strafe = -strafe; flipAt = now + 40; }
            mob.getMoveControl().strafe(0, ground(target, strafe) ? strafe : 0);
        }
    }
    /** Whether there is ground a step to that side of it, facing {@code target}. */
    private boolean ground(LivingEntity target, float side) {
        Vec3 to = target.position().subtract(g.mob.position()).multiply(1, 0, 1).normalize();
        // (A positive strafe is to its left.)
        return Guards.stand(g.mob, g.mob.position().add(new Vec3(to.z, 0, -to.x).scale(Math.signum(side) * 1.2))) != null;
    }
    /** The nearest place {@code far} blocks from {@code target} it could stand; or null. */
    private Vec3 round(LivingEntity target, double far) {
        Vec3 best = null;
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 8;
            Vec3 at = Guards.stand(g.mob, new Vec3(target.getX() + Math.cos(a) * far, g.mob.getY(), target.getZ() + Math.sin(a) * far));
            if (at != null && (best == null || at.distanceToSqr(g.mob.position()) < best.distanceToSqr(g.mob.position()))) best = at;
        }
        return best;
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

    void sheathe() {
        if (!armed) return;
        armed = false;
        g.mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }
}
