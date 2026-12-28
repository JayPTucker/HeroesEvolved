package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * The Dragon falls, and Sylar stands up out of it ({@code endgame/Reveal}; drawn by {@code client/hole/RevealFilm}). Sent again when
 * the rest of it is to go otherwise. All ticks but {@code start} count from its beginning.
 *
 * @param start  the level's tick it began on, and {@code from} the tick of it this one begins at (more than 0 if there was no Dragon to fall)
 * @param lay    where the Dragon comes down and he stands up, and {@code to} the flat way from there to the middle of the line they stand in
 * @param grounded whether the Dragon was on the ground as it was beaten: it comes down from less high
 * @param count  how many stand in that line, Peter and Claire with them
 * @param people the players in it, and {@code marks} where each stands
 * @param with   Peter and Claire, whichever are there, and {@code beside} where each stands
 * @param free   when he goes for the charge in their suits, or -1
 * @param words  when his last words begin; {@code peter} when he speaks of Peter, or -1; {@code last} when he says the last of them
 * @param end    when the fight begins, or 0: it is off
 */
public record RevealPayload(long start, int from, Vec3 lay, Vec3 to, boolean grounded, int count, List<Integer> people, List<Vec3> marks, List<Integer> with, List<Vec3> beside,
                            int free, int words, int peter, int last, int end) implements CustomPacketPayload {
    /** The most people it can have in it: more than a packet holds drops the player from a server. */
    private static final int MOST = 64;
    public static final RevealPayload STOP = new RevealPayload(0, 0, Vec3.ZERO, Vec3.ZERO, false, 0, List.of(), List.of(), List.of(), List.of(), -1, 0, -1, 0, 0);

    public RevealPayload {
        if (people.size() > MOST) people = List.copyOf(people.subList(0, MOST));
        if (marks.size() > MOST) marks = List.copyOf(marks.subList(0, MOST));
    }

    /** The same, begun on another tick. */
    public RevealPayload at(long start) { return new RevealPayload(start, from, lay, to, grounded, count, people, marks, with, beside, free, words, peter, last, end); }

    public static final Type<RevealPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "reveal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RevealPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeLong(p.start);
        b.writeVarInt(p.from);
        b.writeVec3(p.lay);
        b.writeVec3(p.to);
        b.writeBoolean(p.grounded);
        b.writeVarInt(p.count);
        b.writeCollection(p.people, FriendlyByteBuf::writeVarInt);
        b.writeCollection(p.marks, FriendlyByteBuf::writeVec3);
        b.writeCollection(p.with, FriendlyByteBuf::writeVarInt);
        b.writeCollection(p.beside, FriendlyByteBuf::writeVec3);
        b.writeVarInt(p.free + 1);
        b.writeVarInt(p.words);
        b.writeVarInt(p.peter + 1);
        b.writeVarInt(p.last);
        b.writeVarInt(p.end);
    }, b -> new RevealPayload(b.readLong(), b.readVarInt(), b.readVec3(), b.readVec3(), b.readBoolean(), b.readVarInt(),
            b.readList(FriendlyByteBuf::readVarInt), b.readList(FriendlyByteBuf::readVec3), b.readList(FriendlyByteBuf::readVarInt), b.readList(FriendlyByteBuf::readVec3),
            b.readVarInt() - 1, b.readVarInt(), b.readVarInt() - 1, b.readVarInt(), b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(RevealPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.RevealFilm.told(payload));
    }
}
