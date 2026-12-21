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
 * A meteor in the sky ({@code meteor/Meteors}), for everyone who can see it: its body's entity id (-1 while it has none),
 * whether it is a great one, where it started and where it will land (which can move), how far into its fall it is and
 * how long the fall is, how fast it falls now (1 its own pace, 0 held still), how much of its rock is left, its marks
 * ({@link #HOT} from a firebender's blow, {@link #RINGING} from a sonic one), the telekinetics gripping it (their entity
 * ids), and whether it has gone. Sent every five ticks and when a hand or a mark changes; drawn by {@code MeteorArt} from
 * {@code ClientMeteors}, which runs it forward between packets.
 */
public record MeteorPayload(int id, int entity, boolean great, Vec3 start, Vec3 land, float elapsed, int fall, float pace, float mass,
                            int marks, List<Integer> grips, boolean ended) implements CustomPacketPayload {
    /** Marks: white-hot, ringing, and {@link #END} a piece of the End (newworld/Landfall), drawn in the End's light. */
    public static final int HOT = 1, RINGING = 2, END = 4;
    /** No more hands than this are sent (no more than this many can be drawn at once anyway). */
    public static final int MOST_GRIPS = 4;

    public static final Type<MeteorPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "meteor"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MeteorPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.id);
        buf.writeVarInt(p.entity);
        buf.writeBoolean(p.great);
        buf.writeDouble(p.start.x); buf.writeDouble(p.start.y); buf.writeDouble(p.start.z);
        buf.writeDouble(p.land.x); buf.writeDouble(p.land.y); buf.writeDouble(p.land.z);
        buf.writeFloat(p.elapsed);
        buf.writeVarInt(p.fall);
        buf.writeFloat(p.pace);
        buf.writeFloat(p.mass);
        buf.writeVarInt(p.marks);
        int n = Math.min(MOST_GRIPS, p.grips.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) buf.writeVarInt(p.grips.get(i));
        buf.writeBoolean(p.ended);
    }, buf -> {
        int id = buf.readVarInt(), entity = buf.readVarInt();
        boolean great = buf.readBoolean();
        Vec3 start = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 land = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        float elapsed = buf.readFloat();
        int fall = buf.readVarInt();
        float pace = buf.readFloat(), mass = buf.readFloat();
        int marks = buf.readVarInt();
        int n = Math.min(MOST_GRIPS, buf.readVarInt());
        List<Integer> grips = new ArrayList<>(n);
        for (int i = 0; i < n; i++) grips.add(buf.readVarInt());
        return new MeteorPayload(id, entity, great, start, land, elapsed, fall, pace, mass, marks, List.copyOf(grips), buf.readBoolean());
    });

    /** Held still this moment. */
    public boolean held() { return pace <= 0; }
    public boolean hot() { return (marks & HOT) != 0; }
    public boolean ringing() { return (marks & RINGING) != 0; }
    public boolean end() { return (marks & END) != 0; }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MeteorPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientMeteors.accept(payload));
    }
}
