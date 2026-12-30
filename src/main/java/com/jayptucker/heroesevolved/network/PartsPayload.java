package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The parts of other creatures somebody's wearing, for everyone who can see them ({@code shapeshift/Parts}): where each is, what kind, who
 * from, how many ticks it's been there and how many it's got left (-1: they're keeping it). {@code block} is the ground they've taken the
 * colour of, or -1.
 */
public record PartsPayload(int entity, int flags, int block, List<Seen> parts) implements CustomPacketPayload {
    public record Seen(int slot, int kind, ShapeshiftForm form, int age, int left, boolean kept) {}
    public static final Type<PartsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "parts"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PartsPayload> STREAM_CODEC = StreamCodec.of(
            (b, v) -> {
                b.writeVarInt(v.entity); b.writeVarInt(v.flags); b.writeVarInt(v.block + 1); b.writeByte(v.parts.size());
                for (Seen s : v.parts) { b.writeByte(s.slot); b.writeByte(s.kind); ShapeshiftForm.STREAM_CODEC.encode(b, s.form); b.writeVarInt(Math.max(0, s.age)); b.writeVarInt(s.left + 1); b.writeBoolean(s.kept); }
            },
            b -> {
                int entity = b.readVarInt(), flags = b.readVarInt(), block = b.readVarInt() - 1, n = b.readByte();
                List<Seen> parts = new ArrayList<>();
                for (int i = 0; i < n; i++) parts.add(new Seen(b.readByte(), b.readByte(), ShapeshiftForm.STREAM_CODEC.decode(b), b.readVarInt(), b.readVarInt() - 1, b.readBoolean()));
                return new PartsPayload(entity, flags, block, parts);
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(PartsPayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.shapeshift.SeenParts.accept(payload, context.player().level().getGameTime())); }
}
