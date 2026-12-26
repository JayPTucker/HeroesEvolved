package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * How big a hydrokinetic's water is, and High Tide. The size is nothing to spend: it is what the world gives them just now
 * ({@link Waters#size}). Standing in enough water to make a small whale of it fills the glow, and so does every foe hit on the way
 * home; full, it is <b>High Tide</b>: the ground is theirs for sixteen blocks and every move can start from any of it. Then the
 * tide goes out, longer for longer, unless a friend empties a bucket over them.
 */
public final class Tides extends Reserve {
    public static final Tides TIDES = new Tides();
    /** Ticks of drinking for a full glow; the share a foe on the way home is worth; the longest a tide stays in. */
    static final int DRINKS = 500, LONGEST = 280;
    static final double SWEPT = .1;

    private Tides() { super(ModAbilities.HYDROKINESIS_ID); }

    @Override public double capacity(ServerPlayer p) { return 3; }
    @Override protected double income(ServerPlayer p, Pool pool) {
        int size = Waters.gone(p) ? -1 : Waters.size(p);
        if (size == HydroGeometry.WHALE && p.isInWaterRainOrBubble() && !pool.surging) glow(p, 1.0 / DRINKS);
        return size + 1 - pool.amount;
    }
    @Override protected int spentTicks(ServerPlayer p, int held) { return HydroGeometry.LOW_TIDE + Math.max(0, held - SAFE_TICKS); }
    @Override protected int flags(ServerPlayer p) { return HydroMoves.flags(p) | (Waters.home(p) ? 1 << HydroMoves.HOME : 0); }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        HydroMoves.pose(p, ArmPose.WATER_TIDE, 30);
        HydroMoves.show(p, Piece.HYDRO_TIDE, p.position(), p.position(), HydroGeometry.TIDE_REACH, p);
        HydroMoves.sound(p, p.position(), SoundEvents.GENERIC_SPLASH, 1.8F, .45F);
        HydroMoves.sound(p, p.position(), SoundEvents.CONDUIT_ACTIVATE, 1.2F, .7F);
        HydroMoves.say(p, "hydro.heroesevolved.high_tide");
    }

    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        pool.amount = 3;
        if (over == 1) HydroMoves.say(p, "hydro.heroesevolved.high_tide_over");
        // It goes with them: the ground is wet wherever they stand.
        if ((now(p) - pool.surgeAt) % 20 == 10) {
            HydroMoves.show(p, Piece.HYDRO_TIDE, p.position(), p.position(), HydroGeometry.TIDE_REACH, p, 1);
            for (var t : com.jayptucker.heroesevolved.combat.StyleHits.foes(p, p.position(), HydroGeometry.TIDE_REACH)) if (t.onGround()) HydroService.soak(t, 60);
        }
        if (over >= LONGEST - SAFE_TICKS) endSurge(p);
    }

    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        pool.amount = 0;
        int ticks = spentTicks(p, held);
        Waters.lose(p, ticks);
        Waters.ebb(p, ticks + HydroGeometry.DRIPS);
        if (!p.isAlive()) return;
        HydroMoves.pose(p, ArmPose.WATER_LOW, Math.min(ticks, 60));
        HydroMoves.show(p, Piece.HYDRO_EBB, p.position(), p.position(), HydroGeometry.TIDE_REACH, p);
        HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, .5F);
        HydroMoves.say(p, "hydro.heroesevolved.low_tide");
    }

    /** Somebody has emptied a bucket or a bottle over them. */
    public boolean topUp(ServerPlayer p) {
        if (!spent(p) && !Waters.gone(p)) return false;
        pool(p).spentUntil = -1000;
        Waters.restore(p);
        HydroMoves.unpose(p);
        HydroMoves.say(p, "hydro.heroesevolved.topped_up");
        sync(p, true);
        return true;
    }
}
