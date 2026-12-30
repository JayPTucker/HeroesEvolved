package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** One of Sonic Resonance's walls ({@code sonic/Walls}): {@code kind} is its {@code Kind}, and whether it's rolling; {@code wire} whether it's in this client's way. */
public record SoundWallPayload(int id, int owner, int kind, Vec3 at, Vec3 normal, float width, int left, int age, int wire) implements CustomPacketPayload {
    public static final int ROLLING = 16, GONE = 1, BROKEN = 2, FOE = 4;
    public static final Type<SoundWallPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sound_wall"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SoundWallPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeByte(p.wire);
        if ((p.wire & GONE) != 0) return;
        b.writeVarInt(p.owner); b.writeByte(p.kind); b.writeVec3(p.at); b.writeVec3(p.normal); b.writeFloat(p.width); b.writeVarInt(Math.max(0, p.left)); b.writeVarInt(Math.max(0, p.age));
    }, b -> {
        int id = b.readVarInt(), wire = b.readUnsignedByte();
        if ((wire & GONE) != 0) return new SoundWallPayload(id, 0, 0, Vec3.ZERO, Vec3.ZERO, 0, 0, 0, wire);
        return new SoundWallPayload(id, b.readVarInt(), b.readUnsignedByte(), b.readVec3(), b.readVec3(), b.readFloat(), b.readVarInt(), b.readVarInt(), wire);
    });
    public static SoundWallPayload gone(int id, boolean broken) { return new SoundWallPayload(id, 0, 0, Vec3.ZERO, Vec3.ZERO, 0, 0, 0, GONE | (broken ? BROKEN : 0)); }
    public SoundWallPayload foe(boolean foe) { return foe ? new SoundWallPayload(id, owner, kind, at, normal, width, left, age, wire | FOE) : this; }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(SoundWallPayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientNotes.wall(payload)); }
}
