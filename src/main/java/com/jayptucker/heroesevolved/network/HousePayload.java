package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.heavyweight.HouseStore;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * A home in a Heavyweight's arms (The Whole House, {@code heavyweight/WholeHouse}): what it is made of, sent while it is
 * still being lifted so it is built by the time it leaves the ground; then that it is up, where it would go down and
 * whether it fits there, that it is going down, and that it is gone. {@code cells}: a place and a block state in turn.
 */
public record HousePayload(int carrier, int kind, BlockPos at, int ground, boolean fits, int[] cells) implements CustomPacketPayload {
    public static final int READY = 0, UP = 1, SPOT = 2, DOWN = 3, GONE = 4;
    private static final int[] NONE = {};
    public static final Type<HousePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "house"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HousePayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.carrier); b.writeByte(p.kind); b.writeBlockPos(p.at); b.writeVarInt(p.ground); b.writeBoolean(p.fits); b.writeVarIntArray(p.cells);
    }, b -> new HousePayload(b.readVarInt(), b.readByte(), b.readBlockPos(), b.readVarInt(), b.readBoolean(), b.readVarIntArray()));

    public static HousePayload ready(int carrier, BlockPos corner, int ground, List<HouseStore.Cell> house) {
        int[] cells = new int[house.size() * 2];
        for (int i = 0; i < house.size(); i++) { cells[i * 2] = HouseStore.pack(house.get(i).at()); cells[i * 2 + 1] = Block.getId(house.get(i).state()); }
        return new HousePayload(carrier, READY, corner, ground, true, cells);
    }
    public static HousePayload up(int carrier) { return new HousePayload(carrier, UP, BlockPos.ZERO, 0, true, NONE); }
    public static HousePayload spot(int carrier, BlockPos corner, boolean fits) { return new HousePayload(carrier, SPOT, corner, 0, fits, NONE); }
    public static HousePayload down(int carrier, BlockPos corner) { return new HousePayload(carrier, DOWN, corner, 0, true, NONE); }
    public static HousePayload gone(int carrier) { return new HousePayload(carrier, GONE, BlockPos.ZERO, 0, true, NONE); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(HousePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.HouseView.accept(payload));
    }
}
