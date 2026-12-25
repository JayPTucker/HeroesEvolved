package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One of a Worldwalker's seams ({@code worldwalking/Seams}): opened, moved or gone. {@code flags} are {@link #FLAT} (it
 * lies on the ground), {@link #LOOSE} (no shard pins it), {@link #DOOR} (it leads to a waymark, not the old land) and,
 * when it goes, {@link #SHUT}, with {@link #SLAM} if it slammed. {@code land} is the old land's owner, whose view it shows;
 * {@link #RING}: {@code at} and {@code along} are how it began, and it goes slowly round whoever it follows ({@code WorldwalkingGeometry.ring}).
 * {@code follow} an entity it goes with (-1 for none), {@code at} then being relative to its middle.
 */
public record SeamPayload(int id, int land, Vec3 at, Vec3 along, float length, float width, int flags, int shard, int life, int age, int follow, int seed)
        implements CustomPacketPayload {
    public static final int FLAT = 1, LOOSE = 2, DOOR = 4, SHUT = 8, SLAM = 16, SHARDLESS = 32, GUARD = 64, RING = 128;
    public static final Type<SeamPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "seam"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SeamPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeByte(p.flags);
        if ((p.flags & SHUT) != 0) return;
        b.writeVarInt(p.land); b.writeVec3(p.at);
        b.writeFloat((float) p.along.x); b.writeFloat((float) p.along.y); b.writeFloat((float) p.along.z);
        b.writeFloat(p.length); b.writeFloat(p.width); b.writeVarInt(p.shard + 1); b.writeVarInt(p.life); b.writeVarInt(p.age); b.writeVarInt(p.follow + 1); b.writeVarInt(p.seed);
    }, b -> {
        int id = b.readVarInt(), flags = b.readByte();
        if ((flags & SHUT) != 0) return shut(id, (flags & SLAM) != 0);
        return new SeamPayload(id, b.readVarInt(), b.readVec3(), new Vec3(b.readFloat(), b.readFloat(), b.readFloat()), b.readFloat(), b.readFloat(),
                flags, b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readVarInt() - 1, b.readVarInt());
    });

    public static SeamPayload shut(int id, boolean slam) { return new SeamPayload(id, 0, Vec3.ZERO, new Vec3(0, 1, 0), 0, 0, SHUT | (slam ? SLAM : 0), -1, 0, 0, -1, 0); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SeamPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientSeams.accept(payload));
    }
}
