package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Mind Link: the voices are {@link MindVoice}'s and always have been. What's here is the pressing of the key: one friend, everyone who's
 * willing, a bird, where they're off to, and what they've just seen coming.
 */
public final class Links {
    public static final double WINGS = 48, FRIENDS = 64, AHEAD = 32;
    /** How long the line lies there, and how long nobody on their side can be hit by the one who swung. */
    public static final int SHOWN = 200, SEEN_COMING = 60;
    private Links() {}

    static boolean can(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> bird(p, WINGS) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_bird");
            case DODGE -> TelepathyMoves.attacker(p, 16) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_swung");
            default -> true;
        };
    }
    static boolean press(ServerPlayer p, Press how) {
        int tier = TelepathyMoves.tier(p);
        return switch (how) {
            case TAP -> { TelepathyMoves.go(new Gather(p)); yield linked(p, tier, false); }
            case AIR -> eyes(p, tier);
            case SPRINT -> thisWay(p);
            case SNEAK -> hush(p, tier);
            case DODGE -> duck(p);
        };
    }
    private static boolean linked(ServerPlayer p, int tier, boolean everybody) {
        if (!TelepathyService.mindLink(p, tier, everybody)) return false;
        TelepathyMoves.pose(p, everybody ? ArmPose.MIND_GATHER : ArmPose.MIND_LINK, everybody ? 20 : 15);
        return true;
    }
    /** Still holding: never mind the one, it's everybody who's willing. */
    private static final class Gather extends TelepathyMoves.Out {
        Gather(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!held(Move.LINK) || PossessionService.occupied(p)) return false;
            if (age < Press.HOLD) return true;
            linked(p, TelepathyMoves.tier(p), true);
            return false;
        }
    }

    // ---- A bird
    /** Anything with wings. A chicken has wings. */
    public static boolean winged(LivingEntity t) {
        return t instanceof FlyingAnimal || t instanceof FlyingMob || t instanceof AmbientCreature || t instanceof Chicken || t instanceof Allay || t instanceof Vex;
    }
    /** The one they look at, or the nearest they can see. */
    static LivingEntity bird(ServerPlayer p, double far) {
        LivingEntity t = TelepathyMoves.aimed(p, far);
        if (t != null && winged(t) && !Minds.strong(t)) return t;
        return TelepathyMoves.round(p, p.getEyePosition(), far).stream().filter(b -> winged(b) && !Minds.strong(b) && p.hasLineOfSight(b)).min(Comparator.comparingDouble(b -> b.distanceToSqr(p))).orElse(null);
    }
    private static boolean eyes(ServerPlayer p, int tier) {
        LivingEntity t = bird(p, WINGS);
        if (t == null || !PossessionService.start(p, t, tier, true)) return false;
        TelepathyMoves.pose(p, ArmPose.MIND_BIRD, 20);
        TelepathyMoves.sound(p, t.position(), SoundEvents.PARROT_AMBIENT, 1, 1.2F);
        return true;
    }

    // ---- Friends
    /** Whoever is linked with them, or near and on their side. */
    static List<ServerPlayer> friends(ServerPlayer p, double far) {
        return p.serverLevel().players().stream().filter(f -> f != p && f.isAlive() && !f.isSpectator()
                && (TelepathySkills.linkedWith(p, f) || f.distanceToSqr(p) < far * far && com.jayptucker.heroesevolved.team.Allies.allied(p, f))).toList();
    }
    /** Where they're off to, on the ground, for whoever is coming. */
    private static boolean thisWay(ServerPlayer p) {
        List<Vec3> line = TelepathyTravel.line(p, p.position(), p.position().add(TelepathyMoves.forward(p).scale(AHEAD)), AHEAD);
        List<ServerPlayer> all = new java.util.ArrayList<>(friends(p, FRIENDS));
        all.add(p);
        for (ServerPlayer f : all) TelepathyTravel.lay(f, line, 2);
        for (ServerPlayer f : all) if (f != p) TelepathyMoves.say(f, "telepathy.heroesevolved.this_way_you", p.getDisplayName());
        TelepathyMoves.pose(p, ArmPose.MIND_THIS_WAY, 14);
        TelepathyMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, 1);
        return true;
    }
    private static boolean hush(ServerPlayer p, int tier) {
        if (!TelepathySkills.toggleInnerVoice(p)) return linked(p, tier, false);
        TelepathyMoves.pose(p, ArmPose.MIND_HUSH, 16);
        return true;
    }
    /** They saw that coming too: it can't hit any of them. */
    private static boolean duck(ServerPlayer p) {
        LivingEntity t = TelepathyMoves.attacker(p, 16);
        if (t == null) return false;
        TelepathySkills.watch(p, t, Minds.strong(t) ? SEEN_COMING / 2 : SEEN_COMING);
        Reads.read(p, t, Reads.READ);
        TelepathyMoves.pose(p, ArmPose.MIND_DUCK, 14);
        TelepathyMoves.show(p, Piece.MIND_WATCH, p.getEyePosition(), t.getEyePosition(), 1, p);
        for (LivingEntity f : Casts.friends(p, p.position(), 16, false)) TelepathyMoves.show(p, Piece.MIND_WATCH, f.getEyePosition(), t.getEyePosition(), .8, f);
        TelepathyMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.7F);
        return true;
    }
}
