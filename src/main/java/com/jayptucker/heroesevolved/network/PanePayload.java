package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.invisibility.Found;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One of Invisibility's panes ({@code invisibility/Pane}), as it is for whoever is told: {@code wire} says whether it's in their way and
 * whether they're on the side that can see it. Everybody is told where it's been found, and nobody else draws the rest.
 * {@code end} is the far end of a bridge.
 */
public record PanePayload(int id, int wire, int owner, int kind, Vec3 at, Vec3 normal, Vec3 end, float width, float height, int age, float share, List<Found.Patch> patches)
        implements CustomPacketPayload {
    /** It stops this viewer; they can see it; it's gone; it broke; it went off; there's none of it left to find; it can't be found at the moment. */
    public static final int FOE = 1, OURS = 2, GONE = 4, BROKEN = 8, BURST = 16, CRACKED = 32, NOBODY = 64;
    public static final Type<PanePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "pane"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PanePayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeByte(p.wire);
        if ((p.wire & GONE) != 0) return;
        b.writeVarInt(p.owner); b.writeByte(p.kind); b.writeVec3(p.at); vec(b, p.normal); b.writeVec3(p.end); b.writeFloat(p.width); b.writeFloat(p.height);
        b.writeVarInt(p.age); b.writeFloat(p.share);
        int n = Math.min(Found.PATCHES, p.patches.size());
        b.writeByte(n);
        for (int i = 0; i < n; i++) { Found.Patch f = p.patches.get(i); b.writeFloat(f.across()); b.writeFloat(f.up()); b.writeFloat(f.size()); }
    }, b -> {
        int id = b.readVarInt(), wire = b.readUnsignedByte();
        if ((wire & GONE) != 0) return gone(id, wire);
        int owner = b.readVarInt(), kind = b.readUnsignedByte();
        Vec3 at = b.readVec3(), normal = new Vec3(b.readFloat(), b.readFloat(), b.readFloat()), end = b.readVec3();
        float width = b.readFloat(), height = b.readFloat();
        int age = b.readVarInt();
        float share = b.readFloat();
        int n = Math.min(Found.PATCHES, b.readUnsignedByte());
        List<Found.Patch> patches = new ArrayList<>(n);
        for (int i = 0; i < n; i++) patches.add(new Found.Patch(b.readFloat(), b.readFloat(), b.readFloat()));
        return new PanePayload(id, wire, owner, kind, at, normal, end, width, height, age, share, patches);
    });
    private static void vec(RegistryFriendlyByteBuf b, Vec3 v) { b.writeFloat((float) v.x); b.writeFloat((float) v.y); b.writeFloat((float) v.z); }

    public static PanePayload gone(int id, int how) { return new PanePayload(id, GONE | how, 0, 0, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 1, 1, 0, 0, List.of()); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(PanePayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientPanes.accept(payload)); }
}
