package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The coat and the armour as actions: every holder of the power has them, beside the five built-in abilities, and puts
 * them on a key (1 to 8) like any learned skill ({@code skills/Loadout} lists them as "gifts"). Their
 * stamina, drain and unlock tier are the balance table's ({@code tools/balance.py}, {@code KIT}).
 */
public final class ConjureActions {
    private ConjureActions() {}

    /** The tier the coat opens at (Power Level 3) and the armour (Power Level 6), unless the table says otherwise. */
    public static final int IMBUE_TIER = 2, ARMOR_TIER = 3;
    /** Stamina to lay a coat or shape the armour, and the wait after, unless the table says otherwise. */
    private static final int IMBUE_ENERGY = 8, IMBUE_COOLDOWN = 20, ARMOR_ENERGY = 18, ARMOR_COOLDOWN = 100;

    private static final Map<Element, AbilityAction> IMBUE = new EnumMap<>(Element.class), ARMOR = new EnumMap<>(Element.class);

    static {
        for (Element e : Element.values()) {
            if (!e.gift()) continue;
            IMBUE.put(e, SimpleAction.builder(e.imbueId(), IMBUE_TIER)
                    .cost(() -> IMBUE_ENERGY, () -> IMBUE_COOLDOWN)
                    .canUse(c -> Imbue.canStart(c.player(), e))
                    .activate(c -> Imbue.start(c.player(), e))
                    .deactivateOnPress(c -> Imbue.coated(c.player()))
                    .deactivate(c -> Imbue.end(c.player(), false)).build());
            if (e.armors) ARMOR.put(e, SimpleAction.builder(e.armorId(), ARMOR_TIER)
                    .cost(() -> ARMOR_ENERGY, () -> ARMOR_COOLDOWN)
                    .canUse(c -> ConjuredArmor.canStart(c.player(), e))
                    .activate(c -> ConjuredArmor.start(c.player(), e))
                    .deactivateOnPress(c -> ConjuredArmor.wearing(c.player()))
                    .deactivate(c -> ConjuredArmor.end(c.player(), false)).build());
        }
    }

    /** The power's gifts, in the order the Loadout page lists them: the coat, then the armour. Empty for most powers. */
    public static List<AbilityAction> of(ResourceLocation power) {
        Element e = Element.of(power);
        if (e == null || !e.gift()) return List.of();
        List<AbilityAction> list = new ArrayList<>(2);
        list.add(IMBUE.get(e));
        if (e.armors) list.add(ARMOR.get(e));
        return List.copyOf(list);
    }

    /** The gift with this action key (its id), if the power has it. */
    public static AbilityAction find(ResourceLocation power, String id) {
        for (AbilityAction action : of(power)) if (action.definition().id().getPath().equals(id)) return action;
        return null;
    }

    /** Every gift of every power, for the balance dump and tests. */
    public static List<AbilityAction> all() {
        List<AbilityAction> list = new ArrayList<>(IMBUE.values());
        list.addAll(ARMOR.values());
        return List.copyOf(list);
    }
}
