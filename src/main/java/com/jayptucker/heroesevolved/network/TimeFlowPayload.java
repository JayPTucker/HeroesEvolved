package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Where time is slowed or stopped and who is moving through it faster than the world ({@link TimeFlow}). Sent to every
 * player when it changes and once a second while any field lasts; an empty one clears it.
 */
public record TimeFlowPayload(boolean everywhere, List<Field> fields, List<Mover> movers) implements CustomPacketPayload {
    /** One field, where it began (it stays there until it ends), and what it is of ({@link TimeFlow#LIGHT}). */
    public record Field(int owner, ResourceLocation dimension, Vec3 center, float radius, int interval, int kind) {}

    /**
     * A player moving faster than the world: {@link TimeFlow#SPEED} or {@link TimeFlow#TIME}, and the entity id of the time
     * traveller whose guest they are (-1 for none), under whose clock they move.
     */
    public record Mover(int entity, int style, int host) {
        public boolean guest() { return host >= 0; }
    }

    public static final Type<TimeFlowPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_flow"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TimeFlowPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBoolean(p.everywhere);
        buf.writeVarInt(p.fields.size());
        for (Field f : p.fields) {
            buf.writeVarInt(f.owner);
            buf.writeResourceLocation(f.dimension);
            buf.writeDouble(f.center.x); buf.writeDouble(f.center.y); buf.writeDouble(f.center.z);
            buf.writeFloat(f.radius);
            buf.writeVarInt(f.interval); buf.writeByte(f.kind);
        }
        buf.writeVarInt(p.movers.size());
        for (Mover m : p.movers) { buf.writeVarInt(m.entity); buf.writeByte(m.style); buf.writeVarInt(m.host + 1); }
    }, buf -> {
        boolean everywhere = buf.readBoolean();
        int count = Math.min(buf.readVarInt(), 256);
        List<Field> fields = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
            fields.add(new Field(buf.readVarInt(), buf.readResourceLocation(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                    buf.readFloat(), buf.readVarInt(), buf.readByte()));
        int moving = Math.min(buf.readVarInt(), 1024);
        List<Mover> movers = new ArrayList<>(moving);
        for (int i = 0; i < moving; i++) movers.add(new Mover(buf.readVarInt(), buf.readByte(), buf.readVarInt() - 1));
        return new TimeFlowPayload(everywhere, List.copyOf(fields), List.copyOf(movers));
    });

    public static TimeFlowPayload of(boolean everywhere, List<TimeFlow.Field> fields, List<Mover> movers) {
        List<Field> sent = new ArrayList<>(fields.size());
        for (TimeFlow.Field f : fields)
            sent.add(new Field(f.ownerEntity(), f.dimension().location(), f.center(), (float) f.radius(), f.interval(), f.kind()));
        return new TimeFlowPayload(everywhere, List.copyOf(sent), List.copyOf(movers));
    }

    /** The same picture, so an unchanged one isn't re-sent every tick (only the once-a-second refresh). */
    public boolean sameAs(TimeFlowPayload other) {
        return other != null && everywhere == other.everywhere && fields.equals(other.fields) && movers.equals(other.movers);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TimeFlowPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientTimeFlow.accept(payload));
    }
}
