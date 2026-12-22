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
 * Lights with a Shade's hand over them, and lights set down in the air ({@code shade/Lights}): all of a level's
 * ({@code whole}) or what has changed. An entry with no ticks left is open again.
 */
public record ShadeLightsPayload(boolean whole, List<Entry> lights) implements CustomPacketPayload {
    /** {@code now}: how bright it is, 0 covered; {@code age}: ticks since; {@code body}: whose hand. */
    public record Entry(BlockPos pos, int now, int age, int ticks, int body) {}

    public static final Type<ShadeLightsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "shade_lights"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShadeLightsPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeBoolean(p.whole); b.writeVarInt(p.lights.size());
        for (Entry e : p.lights) { b.writeBlockPos(e.pos); b.writeByte(e.now); b.writeVarInt(Math.max(0, e.age)); b.writeVarInt(Math.max(0, e.ticks)); b.writeVarInt(e.body + 1); }
    }, b -> {
        boolean whole = b.readBoolean();
        int n = Math.min(4096, b.readVarInt());
        List<Entry> lights = new ArrayList<>(n);
        for (int i = 0; i < n; i++) lights.add(new Entry(b.readBlockPos(), b.readByte(), b.readVarInt(), b.readVarInt(), b.readVarInt() - 1));
        return new ShadeLightsPayload(whole, lights);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ShadeLightsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.shade.Lights.accept(context.player().level(), payload));
    }
}
