package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * One hole a geokinetic's stone came out of ({@code phasing/Pits}), for everyone near it. {@code cells} are the blocks of ground
 * that are gone, {@code blocks} what each of them was. {@code state} is one of {@code Pits.State}; {@code due} the ticks until it
 * opens or shuts. {@code dug}: the ground really is gone; otherwise it is only drawn.
 */
public record PitPayload(int id, int owner, int state, int due, int depth, boolean dug, List<BlockPos> cells, List<Integer> blocks) implements CustomPacketPayload {
    private static final int MOST = 256;
    public static final Type<PitPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "pit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PitPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.id); b.writeVarInt(p.owner); b.writeByte(p.state); b.writeVarInt(p.due); b.writeByte(p.depth); b.writeBoolean(p.dug);
                int n = Math.min(MOST, p.cells.size());
                b.writeVarInt(n);
                for (int i = 0; i < n; i++) { b.writeBlockPos(p.cells.get(i)); b.writeVarInt(p.blocks.get(i)); }
            },
            b -> {
                int id = b.readVarInt(), owner = b.readVarInt(), state = b.readByte(), due = b.readVarInt(), depth = b.readByte();
                boolean dug = b.readBoolean();
                int n = Math.min(MOST, b.readVarInt());
                List<BlockPos> cells = new ArrayList<>(n);
                List<Integer> blocks = new ArrayList<>(n);
                for (int i = 0; i < n; i++) { cells.add(b.readBlockPos()); blocks.add(b.readVarInt()); }
                return new PitPayload(id, owner, state, due, depth, dug, cells, blocks);
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(PitPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientPits.receive(payload));
    }
}
