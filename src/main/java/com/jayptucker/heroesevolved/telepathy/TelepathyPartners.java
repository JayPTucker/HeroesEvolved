package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.sonic.Notes;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Two friends who can do something with a thought. <b>Catchy:</b> a friend of Sonic Resonance sings it, and everybody the ring goes over
 * starts thinking it. <b>Special Delivery:</b> they hold one up, and a friend of Superspeed takes it out of their hand on the way by; six
 * people have had it before they've put their arm down.
 */
public final class TelepathyPartners {
    public static final int SUNG = 200, HEARD = 8, HELD_UP = 160, ROUND = 60, HAD_IT = 6;
    public static final double HEARS = 24, SEES = 32, TAKES = 3.2, DROPS = 4.5;
    private TelepathyPartners() {}

    static boolean catchy(ServerPlayer p, ServerPlayer friend, Thought th) {
        TelepathyMoves.pose(p, ArmPose.MIND_GIVE, 13);
        TelepathyMoves.show(p, Piece.MIND_GIVE, TelepathyGeometry.hand(p, 1, .55), Minds.head(friend), 1 + th.kind().ordinal(), friend);
        TelepathyMoves.go(new Catchy(p, friend, th));
        TelepathyMoves.say(friend, "telepathy.heroesevolved.catchy", p.getDisplayName(), th.kind().title());
        TelepathyMoves.say(p, "telepathy.heroesevolved.catchy_on", friend.getDisplayName());
        return true;
    }
    static final class Catchy extends TelepathyMoves.Out {
        final ServerPlayer friend; final Thought th; final Set<UUID> heard = new HashSet<>();
        Catchy(ServerPlayer p, ServerPlayer friend, Thought th) { super(p); this.friend = friend; this.th = th; }
        @Override protected boolean tick() {
            if (!friend.isAlive() || friend.level() != p.level()) return false;
            if (age % 2 == 0) for (LivingEntity t : TelepathyMoves.foes(p, friend.position(), HEARS)) {
                if (heard.contains(t.getUUID()) || t == th.about() || t instanceof Player || Minds.refusal(p, t, th) != null || !Notes.inRing(friend, t)) continue;
                heard.add(t.getUUID());
                if (Minds.give(p, t, th, Gives.lasts(p, t, Minds.THINKS), false, null)) TelepathyMoves.passes(friend, t, th.kind());
                if (heard.size() >= HEARD) return false;
            }
            if (age % 10 == 0) TelepathyMoves.show(p, Piece.MIND_PASSES, Minds.head(friend), Minds.head(friend).add(0, .1, 0), 1 + th.kind().ordinal(), friend);
            return age < SUNG;
        }
    }

    // ---- Special Delivery
    private static ServerPlayer runner(ServerPlayer p, double far) {
        return p.serverLevel().players().stream().filter(f -> f != p && f.isAlive() && !f.isSpectator() && f.distanceToSqr(p) < far * far
                && Allies.allied(p, f) && NewPowers.wields(f, ModAbilities.SUPERSPEED_ID)).min(Comparator.comparingDouble(f -> f.distanceToSqr(p))).orElse(null);
    }
    static boolean runner(ServerPlayer p) { return runner(p, SEES) != null; }
    /** Up in the air, between finger and thumb. */
    static boolean offer(ServerPlayer p) {
        ServerPlayer f = runner(p, SEES);
        if (f == null || Thoughts.next(p) == null) return TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_mind");
        TelepathyMoves.go(new Offered(p));
        TelepathyMoves.say(f, "telepathy.heroesevolved.errand", p.getDisplayName(), Thoughts.next(p).kind().title());
        TelepathyMoves.say(p, "telepathy.heroesevolved.errand_on", f.getDisplayName());
        return true;
    }
    static final class Offered extends TelepathyMoves.Hands {
        /** The preview has nobody to run for it. */
        ServerPlayer took; Thought th; int at; final Set<UUID> had = new HashSet<>();
        Offered(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (took == null) {
                if (age % 8 == 1) TelepathyMoves.pose(p, ArmPose.MIND_OFFER, 11);
                if (Thoughts.next(p) == null) return false;
                ServerPlayer f = runner(p, TAKES);
                if (f != null && SpeedService.flatOut(f, .6, 0)) take(f);
                return age < HELD_UP;
            }
            if (!took.isAlive() || took.level() != p.level()) return false;
            for (LivingEntity t : TelepathyMoves.foes(p, TelepathyMoves.middle(took), DROPS)) {
                if (had.size() >= HAD_IT) return false;
                if (t == th.about() || t instanceof Player || !had.add(t.getUUID()) || Minds.refusal(p, t, th) != null) continue;
                if (Minds.give(p, t, th, Gives.lasts(p, t, Minds.THINKS), false, null)) { TelepathyMoves.passes(took, t, th.kind()); TelepathyMoves.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_BLOCK_PLACE, 1, 1.1F + .12F * had.size()); }
            }
            return age - at < ROUND;
        }
        void take(ServerPlayer f) {
            took = f; th = Thoughts.spend(p); at = age;
            TelepathyMoves.pose(p, ArmPose.MIND_GIVE, 13);
            TelepathyMoves.show(p, Piece.MIND_GIVE, TelepathyGeometry.hand(p, 1, .55), Minds.head(f), 1 + th.kind().ordinal(), f);
            TelepathyMoves.sound(p, f.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.8F);
            TelepathyMoves.say(f, "telepathy.heroesevolved.errand_took", th.kind().title());
        }
        @Override protected void end() { com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.MIND_OFFER); }
    }
}
