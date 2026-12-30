package com.jayptucker.heroesevolved.assembly;

import net.minecraft.network.chat.Component;

import java.util.List;

import static com.jayptucker.heroesevolved.assembly.BitKind.*;

/**
 * The ten machines, one for each two different pieces, and there are never any more: a third piece of any kind only has it do what it
 * does twice. The server and the ghost ask the same table.
 */
public enum MachineKind {
    CHOPPER(PLATE, BLADE), KICKER(PLATE, SPRING), SNAPPER(SPRING, BLADE), CART(PLATE, WHEEL), RUNAWAY(SPRING, WHEEL),
    SAW(BLADE, WHEEL), SHUTTER(PLATE, EYE), FLINGER(SPRING, EYE), THROWER(BLADE, EYE), ERRAND(WHEEL, EYE);

    public final BitKind a, b;
    MachineKind(BitKind a, BitKind b) { this.a = a; this.b = b; }

    /** What two pieces make: null for two of the same, which only stand beside each other. */
    public static MachineKind of(BitKind a, BitKind b) {
        for (MachineKind m : values()) if (m.a == a && m.b == b || m.a == b && m.b == a) return m;
        return null;
    }
    public static MachineKind of(List<BitKind> bits) { return bits.size() < 2 ? null : of(bits.get(0), bits.get(1)); }

    public boolean has(BitKind kind) { return a == kind || b == kind; }
    /** It goes about by itself, or with somebody. */
    public boolean rolls() { return has(WHEEL); }

    public Component title() { return Component.translatable("machine.heroesevolved." + name().toLowerCase(java.util.Locale.ROOT)); }
    public Component does() { return Component.translatable("machine.heroesevolved." + name().toLowerCase(java.util.Locale.ROOT) + ".desc"); }
}
