package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/** Come True: a clap. The lie you look at gets its shadow, and eight ticks later it's real, for one blow. */
final class ComeTrue {
    private ComeTrue() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> clap(p, UPWARD);
            case SPRINT -> passing(p);
            case SNEAK -> back(p);
            case DODGE -> anvil(p);
            default -> clap(p, 0);
        };
    }

    /** The dry sound, the hands together, and the ring of still air it leaves. */
    static void hands(ServerPlayer p, ArmPose pose, int ticks) {
        pose(p, pose, ticks);
        Vec3 at = StyleHits.chest(p).add(p.getLookAngle().scale(.55));
        show(p, Piece.MIR_CLAP, at, at.add(p.getLookAngle()), 1, p);
        sound(p, at, SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.1F, .7F); sound(p, at, SoundEvents.PLAYER_ATTACK_WEAK, 1, 1.7F);
    }

    /** Nobody has begun to believe it: a clap would only be a clap. */
    private static boolean unready(ServerPlayer p, Lie l) {
        if (l == null) { say(p, "mirage.heroesevolved.nothing_told"); return true; }
        if (l.steps() > 0) return false;
        say(p, "mirage.heroesevolved.nobody_believes");
        return true;
    }

    private static boolean clap(ServerPlayer p, int how) {
        if (has(p, "all_at_once")) {
            List<Lie> all = Lies.of(p).stream().filter(l -> !l.isTrue() && l.steps() > 0 && l.heart().distanceTo(p.position()) < CLAP).toList();
            if (all.isEmpty()) { say(p, "mirage.heroesevolved.nobody_believes"); return false; }
            hands(p, ArmPose.MIRAGE_CLAP, 14);
            for (Lie l : all) { l.state |= how; l.clap(); }
            return true;
        }
        Lie l = Lies.looked(p, CLAP);
        // The surest of them, if the one looked at isn't believed yet and another is.
        if (l != null && l.steps() == 0) {
            Lie surer = Lies.of(p).stream().filter(o -> !o.isTrue() && o.steps() > 0 && o.heart().distanceTo(p.position()) < CLAP && o.heart().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) > .5).max(Comparator.comparingDouble(o -> o.belief)).orElse(null);
            if (surer != null) l = surer;
        }
        if (unready(p, l)) return false;
        Lie it = l;
        it.state |= how | (has(p, "stays_true") && !it.shape.heard() ? STAYS : 0);
        hands(p, ArmPose.MIRAGE_CLAP, 14);
        it.clap();
        if (how != 0 || it.is(STAYS)) return true;
        Casts.start(new Telling(p, Move.COME_TRUE, null) {
            @Override boolean begin() { if (it.ended()) return false; flag(p, CLAPPING, true); return true; }
            @Override boolean hold(int held) {
                if (it.ended() || held > HOLD_MOST || !OverexertionService.drain(p, .16)) return false;
                it.holds = AGAIN + 2;
                if (held % 10 == 1) pose(p, ArmPose.MIRAGE_PRESS, 13);
                return true;
            }
            @Override void released() { flag(p, CLAPPING, false); }
        });
        return true;
    }

    /** Every lie you run past comes true behind you. */
    private static boolean passing(ServerPlayer p) {
        if (Lies.of(p).stream().noneMatch(l -> !l.isTrue() && l.steps() > 0)) { say(p, "mirage.heroesevolved.nobody_believes"); return false; }
        hands(p, ArmPose.MIRAGE_CLAP_RUN, 14);
        Casts.start(new Casts.Cast(p, com.jayptucker.heroesevolved.newpower.NewPowers.MIRAGE) {
            @Override protected boolean tick() {
                for (Lie l : Lies.of(p)) if (!l.isTrue() && l.steps() > 0 && l.distance(p.position().add(0, .8, 0)) < 5.5) { hands(p, ArmPose.MIRAGE_CLAP_RUN, 10); l.clap(); }
                return age < 70;
            }
        });
        return true;
    }

    /** Taken back, unseen: what they believed of it goes into the next one. */
    private static boolean back(ServerPlayer p) {
        Lie l = Lies.looked(p, 64);
        if (l == null) { say(p, "mirage.heroesevolved.nothing_told"); return false; }
        MirageNodes.keep(p, l.belief);
        l.end(LiePayload.TAKEN);
        pose(p, ArmPose.MIRAGE_TAKE, 12);
        return true;
    }

    /** They've just punched an anvil. */
    private static boolean anvil(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        Vec3 was = foe == null ? p.position() : p.position().add(foe.position().subtract(p.position()).multiply(1, 0, 1).scale(.6));
        if (foe != null) was = foe.position().add(p.position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(1.2 + foe.getBbWidth() * .5));
        Lie l = new Lie(p, Shape.ANVIL, ground(p.level(), was, 1, 3, p.getY()), foe == null ? p.getYRot() : yaw(foe.position().subtract(was)));
        l.belief = 2; l.life = 40;
        if (Lies.tell(p, l) == null) return false;
        hands(p, ArmPose.MIRAGE_CLAP, 12);
        if (!l.isTrue()) l.clap();
        l.to = foe;
        if (foe != null) { Balance.off(p, foe, BALANCE); Balance.arm(foe, 30); }
        return true;
    }
}
