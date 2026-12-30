package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One of Sonic Resonance's notes ({@code sonic/Note}), told once and again whenever how it goes changes. Its rings aren't in it: the
 * client works them out from {@code phase} and {@code rate} as the server does. {@code on} is who it goes about with, or -1.
 */
public record NotePayload(int id, int wire, int owner, int kind, Vec3 at, Vec3 base, int on, float phase, float rate, float stops, int period, float reach, float loud)
        implements CustomPacketPayload {
    /** It's gone; it ran in; it comes back; every ring of it strikes; it broke, and didn't just stop. */
    public static final int GONE = 1, IN = 2, BACK = 4, HARD = 8, BROKEN = 16;
    public static final Type<NotePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sonic_note"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NotePayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeByte(p.wire);
        if ((p.wire & GONE) != 0) return;
        b.writeVarInt(p.owner); b.writeByte(p.kind); b.writeVec3(p.at); b.writeVec3(p.base); b.writeInt(p.on);
        b.writeFloat(p.phase); b.writeFloat(p.rate); b.writeFloat(p.stops); b.writeByte(p.period); b.writeFloat(p.reach); b.writeFloat(p.loud);
    }, b -> {
        int id = b.readVarInt(), wire = b.readUnsignedByte();
        if ((wire & GONE) != 0) return gone(id, (wire & BROKEN) != 0);
        return new NotePayload(id, wire, b.readVarInt(), b.readUnsignedByte(), b.readVec3(), b.readVec3(), b.readInt(),
                b.readFloat(), b.readFloat(), b.readFloat(), Math.max(1, b.readUnsignedByte()), b.readFloat(), b.readFloat());
    });

    public static NotePayload gone(int id, boolean broken) { return new NotePayload(id, GONE | (broken ? BROKEN : 0), 0, 0, Vec3.ZERO, Vec3.ZERO, -1, 0, 1, 0, 1, 1, 1); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(NotePayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientNotes.accept(payload)); }
}
