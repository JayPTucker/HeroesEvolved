package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * An Empathic Mimic's memory, for their memory wheel: whoever they carry (the near one first, then the kept ones), which of them they're
 * being ({@code selected}, -1 for themselves), how many can be kept, their Power Level, and who else the wheel offers. {@code lent} is a
 * power on loan to anybody, whose five keys theirs turn into while {@code lentOn}.
 */
public record MimicMemoryPayload(List<Slot> slots, int selected, int capacity, int level, List<Other> others,
                                 String lent, boolean lentOn) implements CustomPacketPayload {
    /** One of them: the power's path, who it came from, what they were, whether it was kept by touch, and their id. */
    public record Slot(String power, String name, String kind, boolean kept, String origin) {}

    /**
     * Someone (or something) the wheel offers besides what is carried: {@code recall} false is a person with a power
     * within reach (Level 10's pick, by their entity id), true is somebody they learned from once (I Remember You).
     */
    public record Other(String power, String name, String kind, String origin, boolean recall) {}

    public MimicMemoryPayload(List<Slot> slots, int selected, int capacity, int level) {
        this(slots, selected, capacity, level, List.of(), "", false);
    }

    public static final Type<MimicMemoryPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mimic_memory"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MimicMemoryPayload> STREAM_CODEC = StreamCodec.of(
            (b, v) -> {
                b.writeVarInt(v.slots.size());
                for (Slot s : v.slots) {
                    b.writeUtf(s.power, 64); Fits.write(b, s.name, 64); b.writeUtf(s.kind, 16); b.writeBoolean(s.kept); b.writeUtf(s.origin, 40);
                }
                b.writeVarInt(v.selected + 1); b.writeVarInt(v.capacity); b.writeVarInt(v.level);
                b.writeVarInt(v.others.size());
                for (Other o : v.others) {
                    b.writeUtf(o.power, 64); Fits.write(b, o.name, 64); b.writeUtf(o.kind, 16); b.writeUtf(o.origin, 40);
                    b.writeBoolean(o.recall);
                }
                b.writeUtf(v.lent, 64); b.writeBoolean(v.lentOn);
            },
            b -> {
                int count = Math.min(16, b.readVarInt());
                List<Slot> slots = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    String power = b.readUtf(64), name = b.readUtf(64), kind = b.readUtf(16);
                    boolean kept = b.readBoolean();
                    String origin = b.readUtf(40);
                    slots.add(new Slot(power, name, kind, kept, origin));
                }
                int selected = b.readVarInt() - 1, capacity = b.readVarInt(), level = b.readVarInt();
                int others = Math.min(32, b.readVarInt());
                List<Other> list = new ArrayList<>();
                for (int i = 0; i < others; i++)
                    list.add(new Other(b.readUtf(64), b.readUtf(64), b.readUtf(16), b.readUtf(40), b.readBoolean()));
                return new MimicMemoryPayload(List.copyOf(slots), selected, capacity, level, List.copyOf(list), b.readUtf(64), b.readBoolean());
            });

    /** The power their keys are now, or "" for their own. */
    public String being() { return lentOn ? lent : selected >= 0 && selected < slots.size() ? slots.get(selected).power : ""; }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MimicMemoryPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientMimicMemory.set(payload));
    }
}
