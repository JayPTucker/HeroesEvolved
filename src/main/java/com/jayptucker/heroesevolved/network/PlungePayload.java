package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One part of being dragged into the End, as this client sees it (endportal/Plunge, endportal/PlungeGeometry): which part,
 * the level tick it began at, where ({@code at}: the portal's heart, or the ground they come down on) and the way
 * {@code in} from there to the island's middle, everyone in it in the order they are taken, the Dragon's body (spat out, too, if it has something to say after), and
 * {@code marks}: spat out, how high the ground is where each comes down ({@link #height}); greeted, the ticks its words
 * begin at, the last of them when it has done.
 */
public record PlungePayload(byte part, long start, Vec3 at, Vec3 in, List<UUID> people, int dragon, List<Integer> marks) implements CustomPacketPayload {
    public static final byte STOP = 0, PULL = 1, SPACE = 2, ARRIVE = 3, GREET = 4;
    private static final int MOST = 256;

    public PlungePayload {
        people = List.copyOf(people);
        marks = List.copyOf(marks);
    }
    /** A height in {@link #marks}, to a sixteenth of a block, and back. */
    public static int height(double y) { return Math.max(0, (int) Math.round((y + 64) * 16)); }
    public double ground(int slot) { return slot < marks.size() ? marks.get(slot) / 16.0 - 64 : at.y; }
    /** Whatever of it plays here ends now. */
    public static PlungePayload stop() { return new PlungePayload(STOP, 0, Vec3.ZERO, Vec3.ZERO, List.of(), -1, List.of()); }

    public static final Type<PlungePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "plunge"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlungePayload> STREAM_CODEC = StreamCodec.of(PlungePayload::write, PlungePayload::read);

    private static void write(RegistryFriendlyByteBuf buf, PlungePayload p) {
        buf.writeByte(p.part);
        if (p.part == STOP) return;
        buf.writeLong(p.start);
        buf.writeVec3(p.at);
        buf.writeVec3(p.in);
        buf.writeVarInt(p.people.size());
        for (UUID id : p.people) UUIDUtil.STREAM_CODEC.encode(buf, id);
        buf.writeVarInt(p.dragon + 1);
        buf.writeVarInt(p.marks.size());
        for (int at : p.marks) buf.writeVarInt(at);
    }

    private static PlungePayload read(RegistryFriendlyByteBuf buf) {
        byte part = buf.readByte();
        if (part == STOP) return stop();
        long start = buf.readLong();
        Vec3 at = buf.readVec3(), in = buf.readVec3();
        List<UUID> people = new ArrayList<>();
        for (int i = count(buf.readVarInt()); i > 0; i--) people.add(UUIDUtil.STREAM_CODEC.decode(buf));
        int dragon = buf.readVarInt() - 1;
        List<Integer> marks = new ArrayList<>();
        for (int i = count(buf.readVarInt()); i > 0; i--) marks.add(buf.readVarInt());
        return new PlungePayload(part, start, at, in, people, dragon, marks);
    }

    private static int count(int n) {
        if (n < 0 || n > MOST) throw new IllegalArgumentException("Invalid plunge count");
        return n;
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(PlungePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.PlungeFilm.accept(payload));
    }
}
