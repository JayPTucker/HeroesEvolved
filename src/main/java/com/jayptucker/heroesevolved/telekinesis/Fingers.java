package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * How many hands they've got free, and Eight Hands. Whatever a hand does fills the glow; when it's full, Grip and Shove together, and for
 * eight seconds there are eight of them. Then their own arms hang, and none of the far ones will come: two seconds, and one more for each
 * they stayed past eight.
 */
public final class Fingers extends Reserve {
    public static final Fingers FINGERS = new Fingers();
    /** How long eight hands are free, the longest they can be kept, and how long their arms hang after. */
    public static final int SAFE = 160, MOST = 400, LIMP = 40;
    /** What the drawing wants to know: that the hands are all somewhere else, and what they look like. */
    public static final int LIMP_FLAG = 0;

    private Fingers() { super(ModAbilities.TELEKINESIS_ID); }

    @Override public boolean authorized(ServerPlayer p) { return super.authorized(p) || MimicryService.isBorrowing(p, ModAbilities.TELEKINESIS_ID); }
    @Override public double capacity(ServerPlayer p) { return FarHands.room(p); }
    @Override protected double income(ServerPlayer p, Pool pool) { pool.amount = Math.min(capacity(p), FarHands.freeHands(p)); return 0; }
    @Override protected int flags(ServerPlayer p) { return spent(p) ? 1 << LIMP_FLAG : 0; }
    static void did(ServerPlayer p, double share) { if (FINGERS.authorized(p)) { FINGERS.glow(p, share); FINGERS.sync(p, false); } }

    // ---- Eight Hands
    @Override protected int safeTicks(ServerPlayer p) { return SAFE; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return LIMP + Math.max(0, held - SAFE); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        FarHands.grow(p, KineticGeometry.EIGHT);
        KineticMoves.pose(p, ArmPose.FAR_EIGHT, 26);
        KineticMoves.show(p, Piece.KINETIC_EIGHT, p.position(), p.position().add(KineticMoves.forward(p)), 1, p);
        KineticMoves.sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1, 1.5F);
        KineticMoves.sound(p, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2F, .6F);
        KineticMoves.say(p, "telekinesis.heroesevolved.eight");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (now(p) - pool.surgeAt >= MOST) endSurge(p);
        // The longer it goes on, the worse it is for them, and anybody can see it coming.
        else if (over > 0 && over % 20 == 0) KineticMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .8F, 1 + over / 300F);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        int ticks = spentTicks(p, held);
        FarHands.grow(p, KineticGeometry.HANDS);
        FarHands.dropAll(p);
        KineticMoves.pose(p, ArmPose.FAR_LIMP, ticks);
        p.stopUsingItem();
        p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks, 4, false, false));
        KineticMoves.show(p, Piece.KINETIC_LIMP, p.getEyePosition(), p.position(), ticks / 20.0, p);
        KineticMoves.sound(p, p.position(), SoundEvents.PLAYER_BREATH, 1, .7F);
        KineticMoves.say(p, "telekinesis.heroesevolved.limp");
    }
    @Override public void forget(ServerPlayer p) { FarHands.forget(p); super.forget(p); }
}
