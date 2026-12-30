package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** What an eye sees, they see, and so does everybody with them: a mark on it, through whatever's in the way. Nobody else is told. */
final class AssemblySight {
    private AssemblySight() {}

    static void mark(ServerPlayer p, LivingEntity t, int ticks) {
        Vec3 at = t.getBoundingBox().getCenter();
        for (ServerPlayer v : p.serverLevel().players()) if ((v == p || Allies.allied(v, p)) && v.position().distanceToSqr(at) < 128 * 128) showTo(v, Piece.MATTER_MARK, at, at.add(0, 1, 0), ticks / 20.0, t);
    }
    /** For one pair of eyes. */
    static void showTo(ServerPlayer viewer, Piece piece, Vec3 from, Vec3 to, double size, net.minecraft.world.entity.Entity on) {
        if (viewer.connection == null) return;
        try { PacketDistributor.sendToPlayer(viewer, new SetPiecePayload(piece.ordinal(), from, to, (float) size, on == null ? -1 : on.getId(), viewer.getRandom().nextInt(), 0)); }
        catch (RuntimeException ignored) { /* A game test's fake player sees nothing. */ }
    }
}
