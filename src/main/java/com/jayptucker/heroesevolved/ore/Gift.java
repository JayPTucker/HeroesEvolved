package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/**
 * What an ore does for whoever wears it: a whole set of its armour, or its core in a charged Eclipse Chestplate
 * ({@link Gifts#has}). The Inheritance is the End's own and the ring of fire the sky's, and only a core has either.
 */
public enum Gift implements StringRepresentable {
    /** Shots bend away, and dropped things come ({@link Polarity}). */
    POLARITE("polarite", 0xC6603F),
    /** The dead that touch it burn, and sunlight mends ({@link Sunglass}). */
    DAYLIGHT("daylight", 0xFFC94A),
    /** Nothing sees it in the dark ({@link Unlit}). */
    NIGHT("night", 0x7F6BFF),
    /** Nothing moves it, and it lands hard ({@link Weight}). */
    WEIGHT("weight", 0x8E8A84),
    /** One killing blow doesn't ({@link Inheritance}). */
    INHERITANCE("inheritance", 0xA18AE4),
    /** The armour's own Eclipse is a ring of fire: it strengthens friends and silences nobody ({@code helix/Totality}). */
    RINGFIRE("ringfire", 0xFF8A2E);

    public static final Codec<Gift> CODEC = StringRepresentable.fromEnum(Gift::values);
    public static final StreamCodec<ByteBuf, Gift> STREAM_CODEC = ByteBufCodecs.idMapper(ByIdMap.continuous(Gift::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Gift::ordinal);

    private final String name;
    public final int color;

    Gift(String name, int color) { this.name = name; this.color = color; }

    @Override public String getSerializedName() { return name; }

    /** Its line in a tooltip. */
    public String key() { return "ore.heroesevolved.gift." + name; }

    /** The core that gives it. */
    public ItemStack core() {
        return new ItemStack(switch (this) {
            case POLARITE -> OreItems.POLARITE_CORE.get();
            case DAYLIGHT -> OreItems.DAYGLASS_CORE.get();
            case NIGHT -> OreItems.NIGHTGLASS_CORE.get();
            case WEIGHT -> OreItems.BALLAST_CORE.get();
            case INHERITANCE -> ModItems.INHERITANCE_CORE.get();
            case RINGFIRE -> OreItems.RINGFIRE_CORE.get();
        });
    }

    /** What {@code stack} would give an Eclipse Chestplate, or null if it isn't a core. */
    public static Gift of(ItemStack stack) {
        if (stack.getItem() instanceof CoreItem core) return core.gift;
        return stack.is(ModItems.INHERITANCE_CORE.get()) ? INHERITANCE : null;
    }
}
