package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Blocks an edge is running over ({@code entropy/Surfaces}): each {@link Cell} with the tick it reaches it (after this
 * arrives) and what the block was, so one that is taken out can still be drawn falling. {@code from} is where the hand
 * was, {@code life} how long they stay old after that.
 */
public record AgedBlocksPayload(int id, Kind kind, Vec3 from, int life, List<Cell> cells) implements CustomPacketPayload {
    /** AGE: they look old and clean again. FALL: they go old, then fall to powder, and are back after {@code life}. PAPER: worn thin (Thin
     *  Walls). ROAD: worn flat (Worn Road). HOLDS: finger holds in a wall. TOPPLE: the whole of it comes down away from {@code from}.
     *  CRUST: a thing rusted solid (Seized Up). CLEAR: over now. */
    public enum Kind { AGE, FALL, PAPER, ROAD, HOLDS, TOPPLE, CRUST, CLEAR }

    /** With CLEAR: not one stretch but all of them (the admin console). */
    public static final int EVERY = -1;

    public record Cell(BlockPos pos, int delay, BlockState was) {}

    public static final Type<AgedBlocksPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "aged_blocks"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AgedBlocksPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeEnum(p.kind); b.writeVec3(p.from); b.writeVarInt(p.life);
        b.writeVarInt(p.cells.size());
        for (Cell c : p.cells) { b.writeBlockPos(c.pos); b.writeVarInt(c.delay); b.writeVarInt(Block.getId(c.was)); }
    }, b -> {
        int id = b.readVarInt(); Kind kind = b.readEnum(Kind.class); Vec3 from = b.readVec3(); int life = b.readVarInt(), n = b.readVarInt();
        List<Cell> cells = new java.util.ArrayList<>(Math.min(n, 512));
        for (int i = 0; i < n; i++) cells.add(new Cell(b.readBlockPos(), b.readVarInt(), Block.stateById(b.readVarInt())));
        return new AgedBlocksPayload(id, kind, from, life, cells);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(ServerLevel level, AgedBlocksPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, payload.from.x, payload.from.y, payload.from.z, 72, payload);
    }

    public static void handle(AgedBlocksPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientAgedBlocks.accept(payload));
    }
}
