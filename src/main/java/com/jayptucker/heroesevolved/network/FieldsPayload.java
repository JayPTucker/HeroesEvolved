package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/** Every force field round this player as it stands now ({@code forcefield/Fields}), sent when any of it changes. */
public record FieldsPayload(List<Field> fields) implements CustomPacketPayload {
    /**
     * @param colour   its light
     * @param standing whether it is shut or shutting; if not, it has only just gone
     * @param torn     whether it went because the beam tore it
     * @param since    the level's tick it last changed
     * @param burnt    skins the beam has gone through, parts of one too
     * @param hit      where the beam last was on it
     * @param passes   whether this player walks through it
     */
    public record Field(int id, Shape shape, int skins, int colour, boolean standing, boolean torn, long since, float burnt, Vec3 hit, boolean passes) {}

    public static final FieldsPayload NONE = new FieldsPayload(List.of());
    public static final Type<FieldsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "force_fields"));
    public static final StreamCodec<FriendlyByteBuf, FieldsPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.fields.size());
        for (Field f : p.fields) {
            buf.writeVarInt(f.id);
            buf.writeVec3(f.shape.centre());
            buf.writeVec3(f.shape.half());
            buf.writeDouble(f.shape.r());
            buf.writeByte(f.skins);
            buf.writeInt(f.colour);
            buf.writeByte((f.standing ? 1 : 0) | (f.torn ? 2 : 0) | (f.passes ? 4 : 0));
            buf.writeLong(f.since);
            buf.writeFloat(f.burnt);
            buf.writeVec3(f.hit);
        }
    }, buf -> {
        int n = buf.readVarInt();
        List<Field> out = new ArrayList<>(Math.min(n, 64));
        for (int i = 0; i < n; i++) {
            int id = buf.readVarInt();
            Shape shape = new Shape(buf.readVec3(), buf.readVec3(), buf.readDouble());
            int skins = buf.readByte(), colour = buf.readInt(), flags = buf.readByte();
            out.add(new Field(id, shape, skins, colour, (flags & 1) != 0, (flags & 2) != 0, buf.readLong(), buf.readFloat(), buf.readVec3(), (flags & 4) != 0));
        }
        return new FieldsPayload(List.copyOf(out));
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FieldsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientFields.told(payload.fields));
    }
}
