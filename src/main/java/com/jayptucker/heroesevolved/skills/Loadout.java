package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Every ability a player can cast, and which of their eight ability keys each one is on.
 *
 * <p>An ability is named by an <b>action key</b>: {@code base:<SLOT>} for one of the power's five
 * built-in abilities, a skill node's id for a learned active skill, or a gift's id (an action every holder of the
 * power has without learning it, {@code conjure/ConjureActions}). Any action can go on any key,
 * or on none. Keys 1 to 5 default to the five built-in
 * abilities in order; keys 6 to 8 start empty. Bindings are saved in the skill build under "PRIMARY"
 * to "QUINARY" (the names older saves already use) and "KEY6" to "KEY8"; an empty value is a key
 * deliberately left empty.</p>
 */
public final class Loadout {
    public static final int KEYS = 8;
    /** The Super key: the chosen class's Ultimate, which is never on keys 1 to 8. */
    public static final int SUPER = 9;
    public static final String BASE = "base:";

    private Loadout() {}

    /** One castable ability: its action key, the action, and the built-in slot it belongs to (base actions only). */
    public record Entry(String key, AbilityAction action, AbilitySlot slot, SkillCatalog.Node node) {}

    public static String saveName(int key) {
        return key <= 5 ? AbilitySlot.values()[key - 1].name() : "KEY" + key;
    }

    public static String defaultFor(int key) {
        return key <= 5 ? BASE + AbilitySlot.values()[key - 1].name() : "";
    }

    public static String base(AbilitySlot slot) { return BASE + slot.name(); }

    /** The action key on {@code key} (1 to 8), or "" when the key is empty. */
    public static String binding(SkillTreeData.Build build, int key) {
        return binding(build.slots(), key);
    }

    /** The key (1 to 8) an action is on, or 0 if it is on none. */
    public static int keyOf(SkillTreeData.Build build, String actionKey) {
        for (int key = 1; key <= KEYS; key++) if (binding(build, key).equals(actionKey)) return key;
        return 0;
    }

    /**
     * Everything the player's power can put on a key (unlocked or not): the base kit, then learned active
     * skills. Not the class's Super, which has a key of its own ({@link #superAction}).
     */
    public static List<Entry> available(ServerPlayer player, ResourceLocation power) {
        Ability ability = AbilityRegistry.ABILITIES.get(power);
        if (ability == null) return List.of();
        List<Entry> entries = new ArrayList<>();
        for (AbilitySlot slot : AbilitySlot.values()) {
            AbilityAction action = ability.actions().get(slot);
            if (action != null) entries.add(new Entry(base(slot), action, slot, null));
        }
        var build = SkillTreeService.build(player, power);
        for (SkillCatalog.Node node : SkillCatalog.all(power.getPath()))
            if (node.active() && !node.innate() && !node.style() && build.learned().contains(node.id())) entries.add(new Entry(node.id(), node.action(), null, node));
        // Gifts every holder has without learning them: an elemental coat for a tool, conjured armour (conjure/).
        for (AbilityAction gift : com.jayptucker.heroesevolved.conjure.ConjureActions.of(power))
            entries.add(new Entry(gift.definition().id().getPath(), gift, null, null));
        // An empath's channeled set: the active skills its own tree has learned, cast as Mimicry's while it is channeled.
        if (power.equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.MIMICRY_ID))
            for (SkillCatalog.Node node : com.jayptucker.heroesevolved.mimicry.MimicryService.setSkills(player))
                entries.add(new Entry(node.id(), com.jayptucker.heroesevolved.mimicry.MimicryService.setAction(node), null, node));
        return entries;
    }

    /** The skills every holder of the power has with no key. */
    public static List<Entry> innate(ResourceLocation power) {
        List<Entry> entries = new ArrayList<>();
        for (SkillCatalog.Node node : SkillCatalog.all(power.getPath()))
            if (node.innate()) entries.add(new Entry(node.id(), node.action(), null, node));
        return entries;
    }

    /** The action behind an action key, if the player's power has it (and has learned it, for a skill). */
    public static AbilityAction resolve(ServerPlayer player, ResourceLocation power, String actionKey) {
        if (actionKey == null || actionKey.isEmpty()) return null;
        if (actionKey.startsWith(BASE)) {
            Ability ability = AbilityRegistry.ABILITIES.get(power);
            if (ability == null) return null;
            try {
                return ability.actions().get(AbilitySlot.valueOf(actionKey.substring(BASE.length())));
            } catch (IllegalArgumentException unknown) {
                return null;
            }
        }
        AbilityAction gift = com.jayptucker.heroesevolved.conjure.ConjureActions.find(power, actionKey);
        if (gift != null) return gift;
        var build = SkillTreeService.build(player, power);
        AbilityAction own = SkillCatalog.find(power.getPath(), actionKey)
                .filter(node -> node.active() && !node.innate() && !node.style() && build.learned().contains(node.id()))
                .map(SkillCatalog.Node::action).orElse(null);
        // An empath's key can hold a skill of a set's own tree: it answers while that set is channeled.
        if (own == null && power.equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.MIMICRY_ID))
            return com.jayptucker.heroesevolved.mimicry.MimicryService.setSkill(player, actionKey);
        return own;
    }

    /** The chosen class's Super (its Ultimate), cast only by the Super key; null with no class. */
    public static AbilityAction superAction(ServerPlayer player, ResourceLocation power) {
        // An empath's channeled set casts its own class's Super once it reaches Set Level 15 (MimicSets.superHolder).
        if (power.equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.MIMICRY_ID)) {
            AbilityAction set = com.jayptucker.heroesevolved.mimicry.MimicryService.setSuper(player);
            if (set != null) return set;
        }
        return SkillCatalog.chosenStyle(power.getPath(), SkillTreeService.build(player, power)).map(SkillCatalog.Node::action).orElse(null);
    }

    /** The action on {@code key} (1 to 8, or {@link #SUPER}), or null if the key is empty (or holds something no longer learned). */
    public static AbilityAction onKey(ServerPlayer player, ResourceLocation power, int key) {
        if (key == SUPER) return superAction(player, power);
        var build = SkillTreeService.build(player, power);
        AbilityAction action = resolve(player, power, binding(build, key));
        // A skill that was unlearned leaves its key holding the default again.
        if (action == null && !binding(build, key).isEmpty()) action = resolve(player, power, defaultFor(key));
        return action;
    }

    /**
     * The new key-to-action map after putting {@code actionKey} on {@code key} ("" empties the key, and
     * null restores its default). An action is on one key at most: the key it leaves goes back to its
     * default, or empty if that default is already on another key.
     */
    public static Map<String, String> rebind(SkillTreeData.Build build, int key, String actionKey) {
        var slots = new java.util.HashMap<>(build.slots());
        String placed = actionKey == null ? defaultFor(key) : actionKey;
        if (placed.equals(defaultFor(key))) slots.remove(saveName(key));
        else slots.put(saveName(key), placed);
        if (placed.isEmpty()) return slots;
        for (int other = 1; other <= KEYS; other++) {
            if (other == key || !binding(slots, other).equals(placed)) continue;
            slots.remove(saveName(other));
            String fallback = defaultFor(other);
            if (fallback.equals(placed) || !fallback.isEmpty() && boundElsewhere(slots, other, fallback)) slots.put(saveName(other), "");
        }
        return slots;
    }

    /**
     * Takes actions that can no longer be bound off every key. Each key goes back to its default, or empty if that
     * default has since moved to another key, so no action ends up on two keys.
     */
    public static Map<String, String> without(Map<String, String> slots, java.util.Set<String> gone) {
        var updated = new java.util.HashMap<>(slots);
        for (int key = 1; key <= KEYS; key++) {
            if (!gone.contains(binding(updated, key))) continue;
            updated.remove(saveName(key));
            String fallback = defaultFor(key);
            if (!fallback.isEmpty() && boundElsewhere(updated, key, fallback)) updated.put(saveName(key), "");
        }
        return updated;
    }

    private static String binding(Map<String, String> slots, int key) {
        String saved = slots.get(saveName(key));
        return saved == null ? defaultFor(key) : saved;
    }

    private static boolean boundElsewhere(Map<String, String> slots, int key, String actionKey) {
        for (int other = 1; other <= KEYS; other++) if (other != key && binding(slots, other).equals(actionKey)) return true;
        return false;
    }
}
