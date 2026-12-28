package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Two friends who can do something with it. <b>Walking Bonfire:</b> a friend of Pyrokinesis, sneaking with a hand on their back, sets
 * light to all of them. <b>Drop Me:</b> a friend of Flight takes them up, and lets go. Neither is a combo: nobody presses anything for it.
 */
public final class Partners {
    private static final int BURNS = 200, WAIT = 600;
    private static final Map<UUID, Long> LIT = new HashMap<>();
    private static final Map<UUID, Double> DROPPED = new HashMap<>();
    private Partners() {}

    static void tick(ServerPlayer p, long now) {
        if (now % 10 != 6 || now - LIT.getOrDefault(p.getUUID(), -10_000L) < WAIT || p.isInWaterRainOrBubble()) return;
        for (LivingEntity f : Casts.friends(p, p.position(), 3, false)) {
            if (!(f instanceof ServerPlayer friend) || !friend.isShiftKeyDown() || friend.distanceTo(p) > 2.2 || !NewPowers.wields(friend, ModAbilities.PYROKINESIS_ID)
                    || RegenMoves.middle(p).subtract(friend.getEyePosition()).normalize().dot(friend.getLookAngle()) < .7) continue;
            LIT.put(p.getUUID(), now);
            Casts.start(new Bonfire(p));
            RegenMoves.pose(friend, ArmPose.PYRO_PUFF, 10);
            return;
        }
    }
    /** Head to foot, for ten seconds. It doesn't hurt: it's char all the way in. */
    static final class Bonfire extends Out {
        Bonfire(ServerPlayer p) {
            super(p);
            for (Part part : Part.ALL) Growths.GROWTHS.grow(p, part, Growth.CHAR);
            Growths.GROWTHS.told(p);
            RegenMoves.say(p, "regen.heroesevolved.bonfire");
            RegenMoves.sound(p, p.position(), SoundEvents.FIRECHARGE_USE, 1.4F, .6F);
        }
        @Override protected boolean tick() {
            if (p.isInWaterRainOrBubble()) return false;
            p.setRemainingFireTicks(30);
            if (age % 5 == 0) for (LivingEntity t : RegenMoves.foes(p, RegenMoves.middle(p), 1.9)) { if (!t.isOnFire()) StyleHits.hurt(p, t, 3); t.igniteForSeconds(5); }
            if (age % 20 == 0) RegenMoves.sound(p, p.position(), SoundEvents.FIRE_AMBIENT, 1.2F, .9F);
            return age < BURNS;
        }
        @Override protected void end() { p.clearFire(); }
    }
    static boolean burning(ServerPlayer p) { return Casts.running(p, Bonfire.class) != null; }

    /** Let go of, by somebody who flies: no feather to it. True if they meant it (they aren't sneaking). */
    public static boolean dropped(ServerPlayer p) {
        if (!RegenMoves.mine(p) || p.isShiftKeyDown()) return false;
        DROPPED.put(p.getUUID(), p.getY());
        RegenMoves.pose(p, ArmPose.REGEN_LIMP, 20);
        return true;
    }
    /** They've landed: how high they were dropped from, or nothing if nobody dropped them. */
    static boolean landed(ServerPlayer p) {
        Double from = DROPPED.remove(p.getUUID());
        if (from == null || from - p.getY() < 4) return false;
        double high = from - p.getY(), r = Math.min(16, high);
        Mends.landed(p, 0);
        Vec3 at = p.position();
        for (LivingEntity t : RegenMoves.foes(p, at.add(0, .5, 0), r)) RegenMoves.blow(p, t, java.util.List.of(Growth.BONE), Math.min(16, 5 + high * .4), RegenMoves.away(at, t.position(), RegenMoves.forward(p)));
        RegenMoves.show(p, Piece.REGEN_SLAM, at, at, r, null, 1 << Growth.BONE.ordinal());
        RegenMoves.sound(p, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, .6F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(p.serverLevel(), at, 24, 1, 10);
        return true;
    }
    static void forget(ServerPlayer p) { LIT.remove(p.getUUID()); DROPPED.remove(p.getUUID()); }
    static void clear() { LIT.clear(); DROPPED.clear(); }
}
