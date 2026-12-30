package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftSuspicion;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Read Mind: one look, and what it's thinking hangs over its head for half a minute, with a thread to whoever it's about. Held, they go
 * deeper: what it remembers, who hurt it, which power's in there, and the way home.
 */
public final class Looks {
    public static final double REACH = 32, BELOW = 16, BRUSHES = 3.2, SKIMS = 8, KNOWS = 16;
    /** How long they go on brushing past people, and how long they know what's coming. */
    public static final int PAST = 60, KNEW = 100;
    private static final String ID = Move.READ.key;
    private static final double DRAIN = 2;
    private Looks() {}

    static boolean can(ServerPlayer p, Press how) {
        return switch (how) {
            case SNEAK -> TelepathySkills.eyeTarget(p) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_eye");
            case AIR -> !below(p).isEmpty() || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_below");
            case TAP -> TelepathyMoves.aimed(p, REACH) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_mind");
            default -> true;
        };
    }
    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> look(p);
            case AIR -> down(p);
            case SPRINT -> { TelepathyMoves.go(new Past(p)); yield true; }
            case SNEAK -> TelepathySkills.mindsEye(p, TelepathyMoves.tier(p));
            case DODGE -> knew(p);
        };
    }

    // ---- One look
    static boolean look(ServerPlayer p) {
        LivingEntity t = TelepathyMoves.aimed(p, REACH);
        if (t == null) return false;
        seen(p, t, Reads.READ);
        TelepathyMoves.pose(p, ArmPose.MIND_LOOK, 14);
        TelepathyMoves.sound(p, p.getEyePosition(), SoundEvents.AMETHYST_BLOCK_CHIME, .5F, 1.5F);
        if (TelepathySkills.has(p, TelepathySkills.SKIM)) for (LivingEntity o : TelepathyMoves.round(p, TelepathyMoves.middle(t), SKIMS)) if (o != t) { Reads.read(p, o, Reads.READ); TelepathyMoves.passes(t, o, Minds.of(o).kind()); }
        // A mind can't wear a disguise: whoever is under a shapeshifter's borrowed shape is heard by name.
        ShapeshiftSuspicion.read(p, t);
        if (t instanceof Sheep sheep) TelepathyHidden.jumped(p, sheep);
        // Some minds hold a memory of a future that hasn't happened yet.
        if (!FutureVisions.tryReveal(p, t)) p.displayClientMessage(Component.literal(t.getName().getString() + "  ").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(TelepathyService.thoughtsOf(t, p)).withStyle(ChatFormatting.ITALIC)), true);
        TelepathyMoves.go(new Deep(p, t));
        return true;
    }
    /** Read, with the look that did it. */
    static void seen(ServerPlayer p, LivingEntity t, int depth) {
        if (!Reads.read(p, t, depth)) return;
        TelepathyMoves.show(p, Piece.MIND_LOOK, p.getEyePosition(), Minds.head(t), 1 + Minds.of(t).kind().ordinal(), t);
    }

    /** As long as the key's down and they can see it: two seconds for what it remembers, four for all of it. */
    static final class Deep extends TelepathyMoves.Hands {
        final LivingEntity t; int lost;
        Deep(ServerPlayer p, LivingEntity t) { super(p); this.t = t; }
        @Override protected void open() { StaminaDrain.start(p, ID, PowerBalance.drain(ID, DRAIN), false, this::stop); }
        @Override protected boolean tick() {
            if (!held(Move.READ) || !t.isAlive() || t.level() != p.level() || t.distanceToSqr(p) > 48 * 48) return false;
            lost = p.hasLineOfSight(t) ? 0 : lost + 1;
            if (lost > 10) return false;
            if (age < Press.HOLD) return true;
            if (age % 6 == 1) {
                TelepathyMoves.pose(p, ArmPose.MIND_DEEP, 9);
                TelepathyMoves.show(p, Piece.MIND_DEEP, p.getEyePosition(), t.getEyePosition(), Math.min(1, age / (double) Reads.ALL_AFTER), t);
            }
            if (age % 20 == 0) TelepathyService.whisper(p, .7F + age / 200F);
            if (age == Reads.DEEP_AFTER) deep(p, t);
            if (age == Reads.ALL_AFTER) { Reads.read(p, t, Reads.ALL_THE_WAY); TelepathyMoves.say(p, "telepathy.heroesevolved.all_the_way", t.getName()); return false; }
            return true;
        }
        @Override protected void end() { StaminaDrain.stop(p, ID); ArmPosePayload.clearIf(p, ArmPose.MIND_DEEP); }
    }
    /** What's under the thought: who hurt it, which power is in it, and where it lives. */
    static void deep(ServerPlayer p, LivingEntity t) {
        boolean knew = Reads.depth(p, t) >= Reads.DEEP;
        Reads.read(p, t, Reads.DEEP);
        TelepathyMoves.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.2F);
        if (t instanceof ServerPlayer other) { if (!knew) TelepathySkills.revealPower(p, other); return; }
        long now = Minds.now(p);
        List<MindMemory.Moment> path = MindMemory.path(t.getUUID(), now - TelepathyGeometry.MEMORY_TICKS);
        String by = null;
        for (var m : path) if (m.hurtBy() != null) by = m.hurtBy();
        var power = GiftedMobs.powerOf(t);
        if (power != null) TelepathyMoves.say(p, "telepathy.heroesevolved.gifted", t.getName(), Component.translatable("ability." + power.getNamespace() + "." + power.getPath()));
        else if (by != null) TelepathyMoves.say(p, "telepathy.heroesevolved.hurt_by", t.getName(), by);
        else TelepathyMoves.say(p, "telepathy.heroesevolved.deeper", t.getName(), Minds.under(t).kind().title());
        TelepathyTravel.way(p, t);
    }

    // ---- And the rest
    private static List<LivingEntity> below(ServerPlayer p) {
        return TelepathyMoves.round(p, p.position(), BELOW * 1.5).stream().filter(t -> t.getY() < p.getY() + .5 && t.position().subtract(p.position()).horizontalDistance() <= BELOW).toList();
    }
    private static boolean down(ServerPlayer p) {
        List<LivingEntity> all = below(p);
        if (all.isEmpty()) return false;
        TelepathyMoves.pose(p, ArmPose.MIND_LOOK_DOWN, 16);
        TelepathyMoves.show(p, Piece.MIND_RING, Takes.under(p).add(0, .08, 0), p.position(), 5, null);
        for (LivingEntity t : all) seen(p, t, Reads.READ);
        TelepathyMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .9F);
        return true;
    }
    /** Three seconds of brushing past people. */
    static final class Past extends TelepathyMoves.Out {
        final Set<UUID> met = new HashSet<>();
        Past(ServerPlayer p) { super(p); }
        @Override protected void open() { TelepathyMoves.pose(p, ArmPose.MIND_BRUSH, 16); }
        @Override protected boolean tick() {
            for (LivingEntity t : TelepathyMoves.round(p, TelepathyMoves.middle(p), BRUSHES)) if (met.add(t.getUUID())) {
                seen(p, t, Reads.READ);
                TelepathyMoves.pose(p, ArmPose.MIND_BRUSH, 12);
                TelepathyMoves.sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .4F, 1.2F + met.size() * .1F);
            }
            return age < PAST;
        }
    }
    private static boolean knew(ServerPlayer p) {
        Reads.knows(p, KNEW);
        for (LivingEntity t : TelepathyMoves.foes(p, p.position(), KNOWS)) seen(p, t, Reads.READ);
        TelepathyMoves.pose(p, ArmPose.MIND_KNEW, 14);
        TelepathyMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.5F);
        Vec3 at = p.getEyePosition();
        TelepathyMoves.show(p, Piece.MIND_WATCH, at, at.add(TelepathyMoves.forward(p)), 1, p);
        return true;
    }
}
