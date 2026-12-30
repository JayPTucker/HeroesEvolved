package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One of an assembler's pieces or machines, as it is now ({@code assembly/Work}): sent when it changes, every couple of ticks while it
 * rolls, and every three seconds for whoever has just come into view. The thin lines of a piece that hasn't been let go of yet are the
 * same thing with {@link #GHOST} on it, sent to nobody else.
 *
 * @param what which of the five pieces, or five and which of the ten machines; {@code third} is the extra piece in it, or -1
 * @param went ticks since it last went off ({@link #NEVER} if it hasn't lately); {@code left} is how long it has
 * @param aim where it looked last, or where a spring set for a friend lands them; {@code turn} is how far its moving part has gone
 */
public record WorkPayload(int id, int flags, int owner, int what, int third, Vec3 at, float yaw, int size, int age, int went, int left, Vec3 aim, float turn, int rider)
        implements CustomPacketPayload {
    public static final int GONE = 1, BROKEN = 2, FLAT = 4, HUNG = 8, GUARD = 16, UNSEEN = 32, MENDING = 64, GHOST = 128, CLIMBS = 256, LANDS = 512, REFUSED = 1024,
            FOLDED = 1 << 11, SHOULDER = 1 << 12, ROLLING = 1 << 13;
    /** What it has been told to be instead ({@code Work.Turn}), three bits from here. */
    public static final int TURNED = 14;
    public static final int NEVER = 1000;
    public static final Type<WorkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "assembly_work"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WorkPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeVarInt(p.flags);
        if ((p.flags & GONE) != 0) return;
        b.writeVarInt(p.owner); b.writeByte(p.what); b.writeByte(p.third); b.writeVec3(p.at); b.writeFloat(p.yaw); b.writeByte(p.size);
        b.writeVarInt(p.age); b.writeVarInt(p.went); b.writeVarInt(p.left); b.writeVec3(p.aim); b.writeFloat(p.turn); b.writeInt(p.rider);
    }, b -> {
        int id = b.readVarInt(), flags = b.readVarInt();
        if ((flags & GONE) != 0) return gone(id, (flags & BROKEN) != 0);
        return new WorkPayload(id, flags, b.readVarInt(), b.readByte(), b.readByte(), b.readVec3(), b.readFloat(), b.readByte(),
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVec3(), b.readFloat(), b.readInt());
    });

    public static WorkPayload gone(int id, boolean broken) { return new WorkPayload(id, GONE | (broken ? BROKEN : 0), 0, 0, -1, Vec3.ZERO, 0, 1, 0, NEVER, 0, Vec3.ZERO, 0, -1); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(WorkPayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientWorks.accept(payload)); }
}
