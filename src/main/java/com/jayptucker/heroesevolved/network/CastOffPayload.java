package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Everyone is out of lives, and the Dragon throws them off the End ({@code endgame/CastOff}; drawn by
 * {@code client/hole/CastOffFilm}).
 *
 * @param part   {@link #THROW} it begins; {@link #AT_HOME} this player has just come round at home; {@link #NONE} it is off
 * @param start  the level's tick it begins on
 * @param at     the middle of their line at the rim, and {@code in} the flat way from there to the island's middle
 * @param dragon its entity
 * @param last   when it has said what it has to say, in ticks from the start
 * @param people the players in it, by their place in the line, and {@code marks} where each kneels
 */
public record CastOffPayload(int part, long start, Vec3 at, Vec3 in, int dragon, int last, List<Integer> people, List<Vec3> marks) implements CustomPacketPayload {
    public static final int NONE = 0, THROW = 1, AT_HOME = 2;
    /** The most people it can have in it: more than a packet holds drops the player from a server. */
    private static final int MOST = 64;
    public static final CastOffPayload HOME = new CastOffPayload(AT_HOME, 0, Vec3.ZERO, Vec3.ZERO, -1, 0, List.of(), List.of());
    public static final CastOffPayload STOP = new CastOffPayload(NONE, 0, Vec3.ZERO, Vec3.ZERO, -1, 0, List.of(), List.of());

    public CastOffPayload {
        if (people.size() > MOST) people = List.copyOf(people.subList(0, MOST));
        if (marks.size() > MOST) marks = List.copyOf(marks.subList(0, MOST));
    }
    public CastOffPayload(long start, Vec3 at, Vec3 in, int dragon, int last, List<Integer> people, List<Vec3> marks) {
        this(THROW, start, at, in, dragon, last, people, marks);
    }

    public static final Type<CastOffPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "cast_off"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CastOffPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeByte(p.part);
        b.writeLong(p.start);
        b.writeVec3(p.at);
        b.writeVec3(p.in);
        b.writeVarInt(p.dragon + 1);
        b.writeVarInt(p.last);
        b.writeCollection(p.people, net.minecraft.network.FriendlyByteBuf::writeVarInt);
        b.writeCollection(p.marks, net.minecraft.network.FriendlyByteBuf::writeVec3);
    }, b -> new CastOffPayload(b.readByte(), b.readLong(), b.readVec3(), b.readVec3(), b.readVarInt() - 1, b.readVarInt(),
            b.readList(net.minecraft.network.FriendlyByteBuf::readVarInt), b.readList(net.minecraft.network.FriendlyByteBuf::readVec3)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CastOffPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.CastOffFilm.told(payload));
    }
}
