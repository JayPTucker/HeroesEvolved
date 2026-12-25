package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/** Turncoat: its friends see a foe turn and strike the one beside it. It never moved. They all go for it ({@link Quarrel}). */
final class Turncoat {
    private static final int LASTS = 140;

    private Turncoat() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> arrow(p);
            case SPRINT -> both(p);
            case SNEAK -> rude(p);
            case DODGE -> swing(p);
            default -> turn(p);
        };
    }

    /** The one beside it. */
    static LivingEntity beside(ServerPlayer p, LivingEntity t, double range, Set<LivingEntity> but) {
        return StyleHits.foes(p, t.position(), range).stream().filter(o -> o != t && !but.contains(o)).min(Comparator.comparingDouble(o -> o.distanceToSqr(t))).orElse(null);
    }

    /** One arm, for a moment, on the body it belongs to; {@code to} is who it seems to have struck. */
    static Lie blame(ServerPlayer p, LivingEntity on, LivingEntity to, double sure, boolean free) {
        Lie l = new Lie(p, Shape.BLAME, on.position(), yaw(to.position().subtract(on.position())));
        l.on = on; l.to = to; l.life = LASTS; l.belief = sure;
        l.mover = () -> { l.at = on.position(); if (l.to != null && l.to.isAlive()) l.yaw = yaw(l.to.position().subtract(l.at)); };
        if ((free ? Lies.tellFree(p, l) : Lies.tell(p, l)) == null) return null;
        sound(p, on.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, .8F);
        return l;
    }

    private static boolean turn(ServerPlayer p) {
        LivingEntity on = aimed(p, 28);
        if (on == null) { say(p, "mirage.heroesevolved.nobody"); return false; }
        LivingEntity to = beside(p, on, 9, Set.of());
        if (to == null) { say(p, "mirage.heroesevolved.no_friend_of_theirs"); return false; }
        Lie l = blame(p, on, to, 0, false);
        if (l == null) return false;
        pose(p, ArmPose.MIRAGE_POINT, 15);
        Set<LivingEntity> in = new HashSet<>(Set.of(on));
        Casts.start(new Telling(p, Move.TURNCOAT, l) {
            @Override boolean begin() { flag(p, BRAWLING, true); return true; }
            /** One more joins in every half second. */
            @Override boolean hold(int held) {
                if (held % 10 == 1) pose(p, ArmPose.MIRAGE_STIR, 14);
                if (!OverexertionService.drain(p, .1)) return false;
                if (held % 10 != 0) return true;
                LivingEntity next = StyleHits.foes(p, on.position(), 14).stream().filter(t -> !in.contains(t)).min(Comparator.comparingDouble(t -> t.distanceToSqr(on))).orElse(null);
                if (next == null || Shimmers.SHIMMERS.home(p) <= 0 && !Shimmers.SHIMMERS.surging(p)) return false;
                in.add(next);
                LivingEntity other = beside(p, next, 14, Set.of());
                return other != null && blame(p, next, other, 0, false) != null;
            }
            @Override void released() { flag(p, BRAWLING, false); }
        });
        return true;
    }

    /** An arrow that was never there, and they all saw which archer shot it. */
    private static boolean arrow(ServerPlayer p) {
        LivingEntity on = aimed(p, 36);
        if (on == null) { say(p, "mirage.heroesevolved.nobody"); return false; }
        List<LivingEntity> near = StyleHits.foes(p, on.position(), 24).stream().filter(t -> t != on).toList();
        LivingEntity by = near.stream().filter(t -> t instanceof RangedAttackMob).min(Comparator.comparingDouble(t -> t.distanceToSqr(on))).orElse(near.stream().min(Comparator.comparingDouble(t -> -t.distanceToSqr(on))).orElse(null));
        Lie l = new Lie(p, Shape.ARROW, on.position(), by == null ? p.getYRot() : yaw(on.position().subtract(by.position())));
        l.on = on; l.to = by; l.life = LASTS;
        l.mover = () -> l.at = on.position();
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_POINT, 15);
        sound(p, on.position(), SoundEvents.ARROW_SHOOT, 1, .9F);
        return true;
    }

    /** Between two of them, and each is sure it was the other. */
    private static boolean both(ServerPlayer p) {
        List<LivingEntity> near = StyleHits.foes(p, p.position().add(StyleHits.level(p).scale(2.5)), 6).stream().sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p))).limit(2).toList();
        if (near.size() < 2) { say(p, "mirage.heroesevolved.two_of_them"); return false; }
        Lie l = blame(p, near.get(0), near.get(1), .6, false);
        if (l == null) return false;
        blame(p, near.get(1), near.get(0), .6, true);
        pose(p, ArmPose.MIRAGE_BOTH, 15);
        return true;
    }

    /** Something rude, in its voice. The one beside it takes it personally. */
    private static boolean rude(ServerPlayer p) {
        LivingEntity on = aimed(p, 28);
        if (on == null) { say(p, "mirage.heroesevolved.nobody"); return false; }
        LivingEntity to = beside(p, on, 10, Set.of());
        if (to == null) { say(p, "mirage.heroesevolved.no_friend_of_theirs"); return false; }
        Lie l = new Lie(p, Shape.RUDE, on.position(), on.getYRot());
        l.on = on; l.to = to; l.life = 80; l.belief = 1;
        l.mover = () -> l.at = on.position();
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_HUSH, 14);
        if (on instanceof Mob mob) mob.playAmbientSound();
        sound(p, on.position(), SoundEvents.VILLAGER_NO, .9F, .6F);
        l.watch();
        if (Belief.believes(to, l)) Quarrel.start(l, to, on, 120);
        return true;
    }

    /** The swing that just missed them is seen to hit its friend. */
    private static boolean swing(ServerPlayer p) {
        LivingEntity on = Press.evaded(p);
        if (on == null) return turn(p);
        LivingEntity to = beside(p, on, 9, Set.of());
        if (to == null) { say(p, "mirage.heroesevolved.no_friend_of_theirs"); return false; }
        if (blame(p, on, to, 1, false) == null) return false;
        pose(p, ArmPose.MIRAGE_POINT, 14);
        return true;
    }

    /** Somebody believes it now: they turn on whoever it was. */
    static void believed(Lie l) {
        if (l.shape != Shape.BLAME && l.shape != Shape.ARROW || l.steps() < 1) return;
        LivingEntity foe = l.shape == Shape.ARROW ? l.to : l.on;
        if (foe == null) return;
        boolean grudge = has(l.p, "old_grudge");
        for (LivingEntity t : List.copyOf(l.watchers)) if (t != foe && Belief.believes(t, l) && (!grudge || t == l.to)) Quarrel.start(l, t, foe, grudge ? 1200 : 120);
        // The one it is told about only knows that somebody has it in for them.
        if (grudge && l.to != null && l.shape == Shape.BLAME) { Quarrel.start(l, l.to, foe, 1200); Quarrel.start(l, foe, l.to, 1200); }
    }
}
