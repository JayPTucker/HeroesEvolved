package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * One plant of an Overgrowth's ({@code overgrowth/Plant}): what it is, where, how far it has grown and how fast it is
 * growing, so each client can go on growing it alone. Sent when it is planted, comes into view or changes; {@link #more}
 * lengthens a Runner by its last points, and {@link #gone} says how it went. {@code wire} is about this viewer or this
 * message, {@code state} the plant's own ({@code GrowthGeometry}). {@code seen} is how old it looks to this viewer, or -1 for
 * as old as it is ({@code overgrowth/BeforeYouKnowIt}).
 */
public record PlantPayload(int id, int wire, int owner, int kind, int seed, Vec3 root, Vec3 dir, float size, float growth, float rate, int lived, int state, int on, Vec3 off, List<Vec3> path, float seen)
        implements CustomPacketPayload {
    public PlantPayload(int id, int wire, int owner, int kind, int seed, Vec3 root, Vec3 dir, float size, float growth, float rate, int lived, int state, int on, Vec3 off, List<Vec3> path) {
        this(id, wire, owner, kind, seed, root, dir, size, growth, rate, lived, state, on, off, path, -1);
    }
    /** It stands in this viewer's way; it is this viewer's own; it is gone; it was picked, cut down, or burnt; it is only out of sight; these points come after the ones you have. */
    public static final int FOE = 1, OURS = 2, GONE = 4, PICKED = 8, CUT = 16, BURNT = 32, QUIET = 64, MORE = 128;
    public static final Type<PlantPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "plant"));
    private static final int MOST = 160;

    public static final StreamCodec<RegistryFriendlyByteBuf, PlantPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeByte(p.wire);
        if ((p.wire & GONE) != 0) return;
        if ((p.wire & MORE) == 0) {
            b.writeVarInt(p.owner); b.writeByte(p.kind); b.writeVarInt(p.seed); b.writeVec3(p.root); vec(b, p.dir); b.writeFloat(p.size); b.writeFloat(p.growth);
            b.writeFloat(p.rate); b.writeVarInt(p.lived); b.writeVarInt(p.state); b.writeVarInt(p.on + 1); vec(b, p.off); b.writeFloat(p.seen);
        } else b.writeVec3(p.root);
        int n = Math.min(MOST, p.path.size());
        b.writeVarInt(n);
        for (int i = 0; i < n; i++) vec(b, p.path.get(i).subtract(p.root));
    }, b -> {
        int id = b.readVarInt(), wire = b.readUnsignedByte();
        if ((wire & GONE) != 0) return gone(id, wire);
        if ((wire & MORE) != 0) { Vec3 root = b.readVec3(); return new PlantPayload(id, wire, 0, 0, 0, root, Vec3.ZERO, 1, 0, 0, 0, 0, -1, Vec3.ZERO, points(b, root)); }
        int owner = b.readVarInt(), kind = b.readUnsignedByte(), seed = b.readVarInt();
        Vec3 root = b.readVec3(), dir = vec(b);
        float size = b.readFloat(), growth = b.readFloat(), rate = b.readFloat();
        int lived = b.readVarInt(), state = b.readVarInt(), on = b.readVarInt() - 1;
        Vec3 off = vec(b);
        float seen = b.readFloat();
        return new PlantPayload(id, wire, owner, kind, seed, root, dir, size, growth, rate, lived, state, on, off, points(b, root), seen);
    });

    private static void vec(RegistryFriendlyByteBuf b, Vec3 v) { b.writeFloat((float) v.x); b.writeFloat((float) v.y); b.writeFloat((float) v.z); }
    private static Vec3 vec(RegistryFriendlyByteBuf b) { return new Vec3(b.readFloat(), b.readFloat(), b.readFloat()); }
    private static List<Vec3> points(RegistryFriendlyByteBuf b, Vec3 root) {
        int n = Math.min(MOST, b.readVarInt());
        List<Vec3> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(root.add(vec(b)));
        return out;
    }

    public static PlantPayload gone(int id, int how) { return new PlantPayload(id, GONE | how, 0, 0, 0, Vec3.ZERO, Vec3.ZERO, 1, 0, 0, 0, 0, -1, Vec3.ZERO, List.of()); }
    public static PlantPayload more(int id, Vec3 root, List<Vec3> points) { return new PlantPayload(id, MORE, 0, 0, 0, root, Vec3.ZERO, 1, 0, 0, 0, 0, -1, Vec3.ZERO, points); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(PlantPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientPlants.accept(payload));
    }
}
