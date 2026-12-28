package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * An Empathic Mimic's memory, for their memory wheel and the Build page's set arrows: the sets they carry (the near
 * one first, then the kept ones) with each set's own level and tree, which is channeled, how many can be kept, their
 * Power Level, and who else the wheel offers (Level 10: anyone with a power near; Level 15: a levelled set to recall).
 */
public record MimicMemoryPayload(List<Slot> slots, int selected, int capacity, int level, List<Other> others,
                                 boolean recallReady) implements CustomPacketPayload {
    /**
     * One set: the power's path, who it came from, what they were, whether it was kept by touch, their id; its Set
     * Level, the Mastery into it and needed for the next ({@code needed} 0 at the top, {@code held} while it waits at
     * the empath's own Level), the points it has left and in all, and what its tree has learned.
     */
    public record Slot(String power, String name, String kind, boolean kept, String origin, int setLevel, long into,
                       long needed, boolean held, int points, int totalPoints, Set<String> learned) {
        public Slot(String power, String name, String kind, boolean kept, String origin) {
            this(power, name, kind, kept, origin, 1, 0, 0, false, 0, 0, Set.of());
        }
    }

    /**
     * Someone (or something) the wheel offers besides what is carried: {@code recall} false is a person with a power
     * within reach (Level 10's pick, by their entity id), true is a levelled set to recall without its owner (Level 15).
     */
    public record Other(String power, String name, String kind, String origin, int setLevel, boolean recall) {}

    public MimicMemoryPayload(List<Slot> slots, int selected, int capacity, int level) {
        this(slots, selected, capacity, level, List.of(), false);
    }

    public static final Type<MimicMemoryPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mimic_memory"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MimicMemoryPayload> STREAM_CODEC = StreamCodec.of(
            (b, v) -> {
                b.writeVarInt(v.slots.size());
                for (Slot s : v.slots) {
                    b.writeUtf(s.power, 64); Fits.write(b, s.name, 64); b.writeUtf(s.kind, 16); b.writeBoolean(s.kept); b.writeUtf(s.origin, 40);
                    b.writeVarInt(s.setLevel); b.writeVarLong(s.into); b.writeVarLong(s.needed); b.writeBoolean(s.held);
                    b.writeVarInt(s.points); b.writeVarInt(s.totalPoints);
                    b.writeVarInt(s.learned.size());
                    for (String id : s.learned) b.writeUtf(id, 96);
                }
                b.writeVarInt(v.selected + 1); b.writeVarInt(v.capacity); b.writeVarInt(v.level);
                b.writeVarInt(v.others.size());
                for (Other o : v.others) {
                    b.writeUtf(o.power, 64); Fits.write(b, o.name, 64); b.writeUtf(o.kind, 16); b.writeUtf(o.origin, 40);
                    b.writeVarInt(o.setLevel); b.writeBoolean(o.recall);
                }
                b.writeBoolean(v.recallReady);
            },
            b -> {
                int count = Math.min(16, b.readVarInt());
                List<Slot> slots = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    String power = b.readUtf(64), name = b.readUtf(64), kind = b.readUtf(16);
                    boolean kept = b.readBoolean();
                    String origin = b.readUtf(40);
                    int setLevel = b.readVarInt();
                    long into = b.readVarLong(), needed = b.readVarLong();
                    boolean held = b.readBoolean();
                    int points = b.readVarInt(), total = b.readVarInt(), learnedCount = Math.min(64, b.readVarInt());
                    Set<String> learned = new java.util.HashSet<>();
                    for (int l = 0; l < learnedCount; l++) learned.add(b.readUtf(96));
                    slots.add(new Slot(power, name, kind, kept, origin, setLevel, into, needed, held, points, total, Set.copyOf(learned)));
                }
                int selected = b.readVarInt() - 1, capacity = b.readVarInt(), level = b.readVarInt();
                int others = Math.min(32, b.readVarInt());
                List<Other> list = new ArrayList<>();
                for (int i = 0; i < others; i++)
                    list.add(new Other(b.readUtf(64), b.readUtf(64), b.readUtf(16), b.readUtf(40), b.readVarInt(), b.readBoolean()));
                return new MimicMemoryPayload(List.copyOf(slots), selected, capacity, level, List.copyOf(list), b.readBoolean());
            });

    /** The carried set of {@code power} (its path), or null. */
    public Slot slot(String power) {
        for (Slot slot : slots) if (slot.power.equals(power)) return slot;
        return null;
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MimicMemoryPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientMimicMemory.set(payload));
    }
}
