package com.jayptucker.heroesevolved.telekinesis;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One of a telekinetic's far hands: which one it is, what it's got, what it's doing with it, and when it lets go. There are two of them,
 * and eight for eight seconds ({@link FarHands}). An item in one is the real stack, and nobody else has it: it wears out, it can be
 * dropped, and it goes home to its owner's pockets if anything goes wrong.
 */
public final class FarHand {
    /** What it's drawn doing. Sent to everybody by its number, so new ones go on the end. */
    public enum Doing {
        /** By their shoulder, or beside them with something in it. */ WAITS,
        /** Out to something, round it, and back. */ TAKES,
        /** At somebody with what it's got, and home. */ SWINGS,
        /** In the way. */ GUARDS,
        /** Out where they're looking. */ GOES,
        /** The string of a bow another one is holding. */ PULLS,
        /** Tipping a bucket. */ POURS,
        /** Flat, and up. */ CATCHES,
        /** Doing something that's drawn by itself: there's nothing at their shoulder. */ AWAY,
        /** Opening: what it had is off. */ LETS_GO
    }

    final ServerPlayer owner;
    public final int slot;
    public Entity body;
    public ItemStack stack = ItemStack.EMPTY;
    /** Which of the things they're holding they took last; when this one's out of it; until when the hand's got something else on. */
    int order;
    long since, until = Long.MAX_VALUE, freeAt = -1000, readyAt = -1000;
    /** Both hands on one thing: the other one. The first of the two has it. */
    FarHand with;
    boolean second;
    Doing doing = Doing.WAITS;
    long doingAt = -1000, doingFor;
    Vec3 to = Vec3.ZERO, at = Vec3.ZERO, was = Vec3.ZERO;
    /** Who it's swinging at, or in front of. */
    Entity on;
    /** Hold That: where it's been left, and till when. Lend a Hand: who's got it. */
    Vec3 left; LivingEntity lent;
    long backAt;
    /** Whoever its shield's in front of, when that isn't its owner. */
    LivingEntity ward;
    /** Busy Hands: the block it's working at, and how far through it is. */
    net.minecraft.core.BlockPos works; float worked;
    /** Who it has batted with what it's holding, and when; how fast that was going. */
    final Map<UUID, Long> batted = new HashMap<>();
    final double[] speeds = new double[4];
    int age;
    /** A light it's carrying: the block the light engine has been told of. */
    net.minecraft.core.BlockPos lit;

    FarHand(ServerPlayer owner, int slot) { this.owner = owner; this.slot = slot; }

    public boolean empty() { return body == null && stack.isEmpty(); }
    /** Nothing in it, and nothing else on. */
    public boolean free() { return empty() && !second && left == null && lent == null && now() >= freeAt; }
    public boolean away() { return left != null || lent != null; }
    public Uses use() { return body != null ? Uses.of(body) : Uses.of(stack); }
    public Doing doing() { return doing; }
    public Vec3 at() { return at; }
    long now() { return owner.serverLevel().getGameTime(); }
    double fastest() { double best = 0; for (double s : speeds) best = Math.max(best, s); return best; }

    /** For so long it's doing this, and then it's back to waiting. */
    void does(Doing what, Vec3 to, Entity on, int ticks) {
        doing = what; doingAt = now(); doingFor = ticks; this.on = on;
        if (to != null) this.to = to;
        FarHands.tell(owner);
    }
    /** The same, and it can't be asked for anything else meanwhile. */
    void busy(Doing what, Vec3 to, Entity on, int ticks) { freeAt = Math.max(freeAt, now() + ticks); does(what, to, on, ticks); }
}
