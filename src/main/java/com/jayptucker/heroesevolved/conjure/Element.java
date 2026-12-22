package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import net.minecraft.resources.ResourceLocation;

/**
 * The elements a power can work into a held tool ({@link Imbue}) and, for some, shape into armour on the body
 * ({@link ConjuredArmor}). One row per power: adding a power to either is one line here and its balance rows.
 *
 * <p>The ordinal is sent to clients ({@code ConjurePayload}) and drawn by {@code client/conjure}: append, never reorder.
 */
public enum Element {
    /** Cryokinesis: ice closes over the tool (Frost Edge) and over the body (Rime Mail). */
    FROST(ModAbilities.CRYOKINESIS_ID, "cryo", true),
    /** Pyrokinesis: flame runs along the tool (Flame Edge). */
    FLAME(ModAbilities.PYROKINESIS_ID, "pyro", false),
    /** Electrokinesis: current crawls on the tool (Charged Edge). */
    CHARGE(ModAbilities.ELECTROKINESIS_ID, "electro", false),
    /** Geokinesis: stone grows over the tool (Stone Edge) and over the body (Bedrock Mail). */
    STONE(ModAbilities.PHASING_ID, "phasing", true),
    /** Aurora: Lodes locked round the body as plates (Lodestone Mail). It is learned in the tree, and coats no tool. */
    LODE(ModAbilities.AURORA_ID, "aurora", true);

    private static final Element[] VALUES = values();

    public final ResourceLocation power;
    /** The prefix of this element's action ids ({@code cryo_imbue}, {@code phasing_armor}). */
    public final String prefix;
    /** Whether this power can also conjure armour. */
    public final boolean armors;

    Element(ResourceLocation power, String prefix, boolean armors) {
        this.power = power;
        this.prefix = prefix;
        this.armors = armors;
    }

    /** Whether every holder of the power has this element's coat and armour from the start, beside their five abilities. */
    public boolean gift() { return this != LODE; }

    /** The element a power works with, or null if it has none. */
    public static Element of(ResourceLocation power) {
        for (Element e : VALUES) if (e.power.equals(power)) return e;
        return null;
    }

    public static Element byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : null; }

    public String imbueId() { return prefix + "_imbue"; }

    public String armorId() { return this == LODE ? "aurora_lodestone_mail" : prefix + "_armor"; }
}
