package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Matter: what an assembler folds out of thin air, carried as chips going round the body. A piece is four of it, and every cell of
 * everything else they build is one; the blades they throw cost none (they are paid in stamina). What you take apart, or what runs its
 * time out, flies home and is yours again; what somebody else knocks out is lost. It regrows slowly when you stop building. Short of
 * it, a construct builds as far as it can rather than being refused, and a blade can always be thrown, so the kit never locks.
 * The numbers are kept by {@link Chips}.
 */
public final class Matter {
    /** What a piece costs, how often one chip regrows, and how long after the last was spent. */
    public static final int PIECE = 4, REGROW_TICKS = 10, REGROW_PAUSE = 30;

    private Matter() {}

    public static int capacity(ServerPlayer p) { return (int) Chips.CHIPS.capacity(p); }

    /** What {@code p} has going round them now. */
    public static int of(ServerPlayer p) { return (int) Math.floor(Chips.CHIPS.of(p) + 1e-6); }

    /** Spends one, for one cell. False when there is none left (the construct stops where it is). */
    public static boolean take(ServerPlayer p) { return take(p, 1); }
    /** All of it or none. */
    public static boolean take(ServerPlayer p, int amount) {
        if (of(p) < amount) return false;
        Chips.CHIPS.spend(p, amount);
        return true;
    }

    /** Puts some back without a show (a cell that could not be placed after all). */
    public static void give(ServerPlayer p, int amount) { Chips.CHIPS.give(p, amount, false); }

    /** Matter flying home from {@code from}: the chips arc back into the ring. */
    public static void returned(ServerPlayer p, Vec3 from, int amount) {
        if (amount <= 0 || !MatterAssemblyService.authorized(p)) return;
        give(p, amount);
        if (from.distanceToSqr(p.position()) < 96 * 96) {
            SetPiecePayload.send(p.serverLevel(), Piece.MATTER_RETURN, from, p.position(), Math.min(32, amount), p);
            p.serverLevel().playSound(null, from.x, from.y, from.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .7F, 1.4F);
        }
        sync(p, true);
    }

    /** Fills it (tests, admin, a fresh awakening). */
    public static void fill(ServerPlayer p) { Chips.CHIPS.fill(p); }

    public static void sync(ServerPlayer p, boolean force) { Chips.CHIPS.sync(p, force); }
}
