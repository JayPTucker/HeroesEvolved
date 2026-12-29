package com.jayptucker.heroesevolved.speed;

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
 * The sparks at a runner's heels: one for each thing they can drag without noticing. What they have left is what isn't carrying
 * anything. What fills the ring is what their stops have thrown into things: full, for eight seconds, they can't stop.
 */
public final class Sparks extends Reserve {
    public static final Sparks SPARKS = new Sparks();
    /** Can't Stop: how long it's free, the longest it lasts, and how long they lie there after. */
    public static final int SAFE = 160, MOST = 320, LIES = 40;
    /** What the drawing on their own body wants to know. */
    public static final int HUSHED = 0, WINDING = 1, HEAVY = 2;
    private static final double FILLS = 12;

    private Sparks() { super(ModAbilities.SUPERSPEED_ID); }

    /** An empath running on somebody else's has them too. */
    @Override public boolean authorized(ServerPlayer p) { return super.authorized(p) || MimicryService.isBorrowing(p, ModAbilities.SUPERSPEED_ID); }
    @Override public double capacity(ServerPlayer p) { return WakeGeometry.sparks(SpeedMoves.level(p)) + (SpeedMoves.has(p, SpeedSkills.LONG_HAUL) ? 3 : 0); }
    @Override protected double income(ServerPlayer p, Pool pool) { pool.amount = Math.max(0, capacity(p) - Wake.load(p)); return 0; }
    @Override protected int flags(ServerPlayer p) {
        return (Runs.hushed(p) ? 1 << HUSHED : 0) | (Runs.winding(p) ? 1 << WINDING : 0) | (Wake.load(p) > capacity(p) ? 1 << HEAVY : 0);
    }
    /** Something they threw has hit something. */
    static void hit(ServerPlayer p) { SPARKS.glow(p, 1 / FILLS); SPARKS.sync(p, false); }

    @Override protected int safeTicks(ServerPlayer p) { return SAFE; }
    /** Two seconds on the floor, and one more for each they stayed past eight. */
    @Override protected int spentTicks(ServerPlayer p, int held) { return LIES + Math.max(0, held - SAFE); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        SpeedService.begin(p);
        SpeedService.atLeastMomentum(p, 100);
        SpeedMoves.pose(p, ArmPose.SPEED_CANT_STOP, 14);
        SpeedMoves.show(p, Piece.WAKE_CANT_STOP, p.position(), p.position().add(SpeedMoves.forward(p)), 1, p);
        SpeedMoves.sound(p, p.position(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1, .7F);
        SpeedMoves.sound(p, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2F, .6F);
        SpeedMoves.say(p, "speed.heroesevolved.cant_stop");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        SpeedService.atLeastMomentum(p, 100);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (now(p) - pool.surgeAt >= MOST) endSurge(p);
        else if (over > 0 && over % 20 == 0) SpeedMoves.sound(p, p.position(), SoundEvents.ITEM_BREAK, .5F, 1.4F);
    }
    /** And then they fall over it. */
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        Wake w = Wake.of(p);
        double pace = Math.max(.6, w.pace);
        Stops.go(p, w, w.way, pace, 1.2, 0, false);
        SpeedMoves.pose(p, ArmPose.SPEED_TUMBLE, spentTicks(p, held));
        com.jayptucker.heroesevolved.combat.StyleMotion.skid(p, w.way.scale(Math.min(2.4, pace)), 14);
        SpeedMoves.show(p, Piece.WAKE_SKID, p.position(), p.position().add(w.way.scale(6)), 1.4, null);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, spentTicks(p, held), 9, false, false));
        SpeedMoves.sound(p, p.position(), SoundEvents.PLAYER_BIG_FALL, 1, .8F);
        SpeedMoves.say(p, "speed.heroesevolved.fell_over_it");
    }
}
