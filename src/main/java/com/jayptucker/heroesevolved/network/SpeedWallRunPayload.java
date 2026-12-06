package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.speed.WallRun;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A runner's client started or ended a wall run (client/SpeedWallRun, which owns the climb as it owns every other bit
 * of its movement). {@code end} is a {@link WallRun.End}: {@code NONE} starts a run up the wall on side {@code face}
 * (a horizontal {@link Direction}'s 2D value) met at {@code pace} blocks a tick; the others end it. The server checks it
 * and shows everyone.
 */
public record SpeedWallRunPayload(int end, float pace, int face) implements CustomPacketPayload {
    public static final Type<SpeedWallRunPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "speed_wall_run"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpeedWallRunPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SpeedWallRunPayload::end,
            ByteBufCodecs.FLOAT, SpeedWallRunPayload::pace,
            ByteBufCodecs.VAR_INT, SpeedWallRunPayload::face,
            SpeedWallRunPayload::new);

    public static SpeedWallRunPayload start(double pace, Direction face) {
        return new SpeedWallRunPayload(WallRun.End.NONE.ordinal(), (float) pace, face.get2DDataValue());
    }

    public static SpeedWallRunPayload end(WallRun.End end, Direction face) {
        return new SpeedWallRunPayload(end.ordinal(), 0, face.get2DDataValue());
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SpeedWallRunPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer sender)) return;
        // The body's controller runs it up the wall, as with every other speedster input; a controlled body can't.
        ServerPlayer runner = com.jayptucker.heroesevolved.telepathy.PossessionService.actionActor(sender);
        if (runner == null || !Float.isFinite(payload.pace())) return;
        Direction face = Direction.from2DDataValue(Math.floorMod(payload.face(), 4));
        SpeedService.wallRun(runner, WallRun.End.of(payload.end()), payload.pace(), face);
    }
}
