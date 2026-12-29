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

/** Ore that somebody listening has just heard their own ring go over: it shines for them, through the stone, for {@code ticks}. */
public record NoteOresPayload(List<BlockPos> at, int ticks) implements CustomPacketPayload {
    public static final int MOST = 96;
    public static final Type<NoteOresPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "note_ores"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NoteOresPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.ticks); b.writeVarInt(Math.min(MOST, p.at.size()));
        for (int i = 0; i < p.at.size() && i < MOST; i++) b.writeBlockPos(p.at.get(i));
    }, b -> {
        int ticks = b.readVarInt(), n = Math.min(MOST, b.readVarInt());
        List<BlockPos> at = new ArrayList<>(n);
        for (int i = 0; i < n; i++) at.add(b.readBlockPos());
        return new NoteOresPayload(at, ticks);
    });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(NoteOresPayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientNotes.ores(payload)); }
}
