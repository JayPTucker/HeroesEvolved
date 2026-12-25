package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.*;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.*;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

public final class SkillTreeService {
    private SkillTreeService() {}
    public static SkillTreeData.Build build(ServerPlayer player, ResourceLocation power) {
        SkillTreeData data = player.getData(ModDataAttachments.SKILL_TREES);
        var saved = data.build(power.toString());
        var build = SkillCatalog.withoutSupersOnKeys(power.getPath(), SkillCatalog.withoutInnate(power.getPath(), SkillCatalog.withoutGone(power.getPath(), saved)));
        int highest = Math.max(build.highestLevel(), PlayerProgressionService.getPowerLevel(player));
        if (highest != build.highestLevel())
            build = new SkillTreeData.Build(highest, build.learned(), build.slots(), build.training());
        if (build != saved) player.setData(ModDataAttachments.SKILL_TREES, data.with(power.toString(), build));
        return build;
    }
    /**
     * The Build page's Learn: {@code power} "" (or the player's own) buys in their own tree; an empath naming a set they
     * carry buys in that set's tree ({@code MimicSets.purchase}).
     */
    public static boolean purchase(ServerPlayer player, String power, String nodeId) {
        ResourceLocation set = power == null || power.isEmpty() ? null : ResourceLocation.fromNamespaceAndPath("heroesevolved", power);
        if (set != null && com.jayptucker.heroesevolved.mimicry.MimicSets.editable(player, set))
            return com.jayptucker.heroesevolved.mimicry.MimicSets.purchase(player, set, nodeId);
        return purchase(player, nodeId);
    }
    public static boolean purchase(ServerPlayer player, String nodeId) {
        var assignment = PlayerAbilityService.getData(player).assignedPower();
        if (assignment.isEmpty() || !assignment.get().getValue().isUnlocked() || !PowerRules.canAct(player)) return false;
        ResourceLocation power = assignment.get().getKey();
        var node = SkillCatalog.find(power.getPath(), nodeId).orElse(null);
        if (node == null || node.innate()) return false;
        var build = build(player, power);
        if (node.style()) return chooseStyle(player, power, node, build);
        if (!SkillCatalog.classChosen(power.getPath(), build.learned())) {
            player.sendSystemMessage(Component.literal("Choose a class first: open Build and pick one of the three at the top. It's free."));
            return false;
        }
        int powerLevel = PlayerProgressionService.getPowerLevel(player);
        // Buying asks the node's Power Level (capstones wait for 18); a node already learned stays learned and usable.
        if (build.learned().contains(node.id()) || !node.opens(powerLevel)
                || !SkillCatalog.reached(node, build.learned())
                || SkillCatalog.available(power.getPath(), build, storyPoints(player)) < node.cost()) return false;
        if (SkillCatalog.locked(node, build.learned())) {
            player.sendSystemMessage(Component.literal("You chose " + SkillCatalog.find(power.getPath(), node.rival()).map(SkillCatalog.Node::name).orElse("the other version")
                    + " for this move. RESPEC to choose again."));
            return false;
        }
        if (node.capstone() && capstones(power.getPath(), build) >= SkillCatalog.capstones(powerLevel)) {
            player.sendSystemMessage(Component.literal(powerLevel >= com.jayptucker.heroesevolved.progression.PowerLevels.EVOLVED
                    ? SkillCatalog.branches(power.getPath()) > 3 && powerLevel < com.jayptucker.heroesevolved.progression.PowerLevels.NEW_MAX
                    ? "An Evolved build holds two capstones. Level 30 opens a third." : "Your build holds all the capstones it can. RESPEC to choose others."
                    : "A build holds one capstone until your power Evolves (Level 20), which opens a second."));
            return false;
        }
        Set<String> learned = new HashSet<>(build.learned()); learned.add(node.id());
        // A new active skill goes on the first empty key, so it can be cast at once; the Loadout page moves it.
        int key = 0;
        if (node.active()) for (int k = 1; k <= Loadout.KEYS && key == 0; k++) if (Loadout.binding(build, k).isEmpty()) key = k;
        var slots = key > 0 ? Loadout.rebind(build, key, node.id()) : build.slots();
        save(player, power, new SkillTreeData.Build(build.highestLevel(), learned, slots, build.training()));
        player.sendSystemMessage(Component.literal("Learned " + node.name() + (!node.active() ? "."
                : key > 5 ? ". It is on ability key " + key + " (give that key a binding in Controls if it has none); move it in Powers → Loadout."
                : key > 0 ? ". It is on ability key " + key + "; move it in Powers → Loadout."
                : ". Put it on a key in Powers → Loadout.")));
        return true;
    }
    /**
     * Chooses a class for this power: its Offense, Defense or Support Super. A build keeps one class at a time and
     * choosing is free (any points an old save paid come back); switching needs ten seconds out of combat. The Super
     * is cast with the Super key, never keys 1 to 8; its meter carries over.
     */
    private static boolean chooseStyle(ServerPlayer player, ResourceLocation power, SkillCatalog.Node node, SkillTreeData.Build build) {
        if (build.learned().contains(node.id()) || !node.opens(PlayerProgressionService.getPowerLevel(player))) return false;
        var current = SkillCatalog.chosenStyle(power.getPath(), build).orElse(null);
        int refund = current == null ? 0 : current.cost();
        if (SkillCatalog.available(power.getPath(), build, storyPoints(player)) + refund < node.cost()) return false;
        if (current != null && player.getData(ModDataAttachments.PLAYER_COMBAT).wasDamagedWithin(player.level().getGameTime(), 200)) {
            player.sendSystemMessage(Component.literal("You can change class only after ten seconds out of combat."));
            return false;
        }
        Set<String> learned = new HashSet<>(build.learned());
        if (current != null) {
            learned.remove(current.id());
            var context = new AbilityUseContext(player, power, PlayerProgressionService.getLevel(player), true);
            var old = current.action();
            old.release(context);
            old.deactivate(context);
        }
        learned.add(node.id());
        save(player, power, new SkillTreeData.Build(build.highestLevel(), learned, build.slots(), build.training()));
        String role = node.role().substring(0, 1).toUpperCase() + node.role().substring(1);
        // Before Power Level 15 the Super is a mystery, as every locked ability is; the perk works at once.
        player.sendSystemMessage(Component.literal("Your class is now " + role + ". " + (com.jayptucker.heroesevolved.combat.SuperMeter.rank(player) == 0
                ? "Its perk works now; its Super unlocks at Power Level " + com.jayptucker.heroesevolved.combat.SuperMeter.UNLOCK + "."
                : "Your Super is " + node.name() + ": fill its meter, then press the Super key.")));
        com.jayptucker.heroesevolved.combat.SuperMeter.sync(player, true);
        return true;
    }

    /** The capstones a build has learned (one, or two once Evolved: {@link SkillCatalog#capstones}). */
    public static long capstones(String power, SkillTreeData.Build build) {
        return SkillCatalog.nodes(power).stream().filter(n -> n.capstone() && build.learned().contains(n.id())).count();
    }

    /** Keys 1 to 5 by their slot: a skill id puts that skill on the key, "" restores the key's own ability. */
    public static boolean equip(ServerPlayer player, AbilitySlot slot, String actionId) {
        if (!actionId.isEmpty() && actionId.startsWith(Loadout.BASE)) return false;
        return bind(player, slot.ordinal() + 1, actionId.isEmpty() ? null : actionId);
    }

    /**
     * Puts an action on ability key {@code key} (1 to 8): a base action ({@code base:SLOT}) or a learned
     * active skill's id. "" leaves the key empty; null restores its default.
     */
    public static boolean bind(ServerPlayer player, int key, String actionKey) {
        var assignment = PlayerAbilityService.getData(player).assignedPower();
        if (key < 1 || key > Loadout.KEYS || assignment.isEmpty() || !assignment.get().getValue().isUnlocked() || !PowerRules.canAct(player)) return false;
        var power = assignment.get().getKey();
        if (AbilityRegistry.ABILITIES.get(power) == null) return false;
        var build = build(player, power);
        if (actionKey != null && !actionKey.isEmpty()) {
            var action = Loadout.resolve(player, power, actionKey);
            if (action == null) return false;
            var node = SkillCatalog.find(power.getPath(), actionKey).orElse(null);
            if (node != null && PlayerProgressionService.getLevel(player) < node.level()) return false;
            // A locked core move or gift can't be put on a key by hand: the menu shows it as a padlock until its Level.
            // (Keys 1 to 5 still start on the five core moves, locked or not.)
            if (node == null && !action.definition().isUnlockedAt(PlayerProgressionService.getLevel(player))) return false;
        }
        // Release whatever is held on the key being changed and the action being moved, so a beam can't keep running.
        var context = new AbilityUseContext(player, power, PlayerProgressionService.getLevel(player), true);
        for (int other = 1; other <= Loadout.KEYS; other++) {
            String bound = Loadout.binding(build, other);
            if (other != key && (actionKey == null || !bound.equals(actionKey))) continue;
            var action = Loadout.resolve(player, power, bound);
            if (action != null) { action.release(context); action.deactivate(context); }
        }
        save(player, power, new SkillTreeData.Build(build.highestLevel(), build.learned(),
                Loadout.rebind(build, key, actionKey), build.training()));
        return true;
    }

    private static void save(ServerPlayer player, ResourceLocation power, SkillTreeData.Build build) {
        player.setData(ModDataAttachments.SKILL_TREES, player.getData(ModDataAttachments.SKILL_TREES).with(power.toString(), build));
    }

    /** What ability keys 1 to 5 hold, by their slot. Keys 6 to 8 go through {@link Loadout}. */
    public static Map<AbilitySlot, AbilityAction> actions(ServerPlayer player, ResourceLocation power) {
        if (AbilityRegistry.ABILITIES.get(power) == null) return Map.of();
        var result = new EnumMap<AbilitySlot, AbilityAction>(AbilitySlot.class);
        for (var slot : AbilitySlot.values()) {
            AbilityAction action = Loadout.onKey(player, power, slot.ordinal() + 1);
            if (action != null) result.put(slot, action);
        }
        return result;
    }

    /** Everything a player's actions could be holding: what's on all eight keys and the Super, for releases and cleanup. */
    public static java.util.List<AbilityAction> allActions(ServerPlayer player, ResourceLocation power) {
        var all = new java.util.ArrayList<>(Loadout.available(player, power).stream().map(Loadout.Entry::action).toList());
        AbilityAction ultimate = Loadout.superAction(player, power);
        if (ultimate != null) all.add(ultimate);
        return all;
    }
    /**
     * Points on top of a build's own (levels and training): story notes found and kinds of boss defeated, less any an
     * operator took away. It can be negative. The one server question, also synced to the Build page, so both count the
     * same total.
     */
    public static int storyPoints(ServerPlayer player) {
        var journey = player.getData(ModDataAttachments.POWER_JOURNEY);
        return journey.storyPoints() + journey.bossPoints() - journey.taken();
    }
    public static int activationCost(ServerPlayer player, ResourceLocation power, int cost) {
        return discounted(cost, bonus(player, power, 0));
    }
    public static int cooldown(ServerPlayer player, ResourceLocation power, int ticks) {
        return discounted(ticks, bonus(player, power, 2));
    }
    private static int discounted(int value, double bonus) { return value <= 0 ? 0 : Math.max(1, (int) Math.ceil(value * (1 - bonus))); }
    public static double bonus(ServerPlayer player, ResourceLocation power, int branch) {
        // These trees unlock specific maneuvers and interactions, rather than blanket stat bonuses.
        if (com.jayptucker.heroesevolved.newpower.NewPowers.is(power) || power.equals(ModAbilities.FLIGHT_ID) || power.equals(ModAbilities.TELEKINESIS_ID)
                || power.equals(ModAbilities.PYROKINESIS_ID) || power.equals(ModAbilities.RADIATION_ID)
                || power.equals(ModAbilities.INVISIBILITY_ID) || power.equals(ModAbilities.CRYOKINESIS_ID)
                || power.equals(ModAbilities.ELECTROKINESIS_ID) || power.equals(ModAbilities.MATTER_ASSEMBLY_ID)
                || power.equals(ModAbilities.SONIC_RESONANCE_ID) || power.equals(ModAbilities.QUAKE_ID)
                || power.equals(ModAbilities.REGENERATION_ID) || power.equals(ModAbilities.VIBE_ID)
                || power.equals(ModAbilities.TELEPATHY_ID) || power.equals(ModAbilities.TIME_MANIPULATION_ID)
                || power.equals(ModAbilities.PHASING_ID) || power.equals(ModAbilities.SHAPESHIFTING_ID)
                || power.equals(ModAbilities.HYDROKINESIS_ID) || power.equals(ModAbilities.AMPLIFICATION_ID)
                // Mimicry's too (December 2026): its Echoes paid them as well, so a built empath outdid the powers it copied.
                || power.equals(ModAbilities.MIMICRY_ID)) return 0;
        var build = build(player, power); String prefix = power.getPath() + "_" + branch + "_";
        return (build.learned().contains(prefix + "0") ? .10 : 0) + (build.learned().contains(prefix + "2") ? .15 : 0);
    }
    /**
     * Whether the player has skill {@code id}: in their own power's tree, or (an empath) in the tree of the set they
     * channel ({@code MimicSets.has}), so a copied skill that asks only this works while its set is channeled.
     */
    /**
     * Asked from about 150 places, many every tick per player, so it reads the saved build as it is: tidying a build
     * ({@link #build}) only takes innate skills off it, and those answer before it is read. It once built and copied the
     * whole tree on every call (December 2026 performance audit).
     */
    public static boolean has(ServerPlayer player, String id) {
        // A rank reward is earned by using its move, never bought (RankPerks); an old save's purchase of it doesn't count.
        SkillCatalog.Perk perk = SkillCatalog.perk(id);
        if (perk != null) return RankPerks.earned(player, perk);
        return PlayerAbilityService.getData(player).assignedPower().filter(e -> e.getValue().isUnlocked())
                .map(e -> SkillCatalog.innate(e.getKey().getPath(), id)
                        || player.getData(ModDataAttachments.SKILL_TREES).build(e.getKey().toString()).learned().contains(id))
                .orElse(false) || com.jayptucker.heroesevolved.mimicry.MimicSets.has(player, id)
                // An absorber's held power brings what every holder of it has for free (its learned tree stays its owner's).
                || com.jayptucker.heroesevolved.mimicry.MimicryService.hasInnate(player, id);
    }

    /**
     * Puts {@code actionKey} on the first empty key (1 to 8) of {@code power}'s own build, with no checks: for an
     * empath's set skill, which is on Mimicry's keys and works while its set is channeled. Returns the key, or 0.
     */
    public static int placeOnFreeKey(ServerPlayer player, ResourceLocation power, String actionKey) {
        var build = build(player, power);
        if (Loadout.keyOf(build, actionKey) > 0) return Loadout.keyOf(build, actionKey);
        for (int k = 1; k <= Loadout.KEYS; k++) if (Loadout.binding(build, k).isEmpty()) {
            save(player, power, new SkillTreeData.Build(build.highestLevel(), build.learned(), Loadout.rebind(build, k, actionKey), build.training()));
            return k;
        }
        return 0;
    }

    /** Takes these action keys off every key of {@code power}'s own build (a set's skills refunded). */
    public static void unplace(ServerPlayer player, ResourceLocation power, Set<String> actionKeys) {
        var build = build(player, power);
        var slots = Loadout.without(build.slots(), actionKeys);
        if (!slots.equals(build.slots())) save(player, power, new SkillTreeData.Build(build.highestLevel(), build.learned(), slots, build.training()));
    }
    public static void awardTraining(ServerPlayer player) {
        PlayerAbilityService.getData(player).assignedPower().ifPresent(e -> {
            var b = build(player, e.getKey());
            save(player, e.getKey(), new SkillTreeData.Build(b.highestLevel(), b.learned(), b.slots(), Math.min(SkillTreeData.Build.MAX_TRAINING, b.training() + 2)));
            sync(player);
        });
    }
    /** The Build page's RESPEC: every point back, the class kept; refused while hurt in the last ten seconds. */
    /** RESPEC on the Build page: the player's own tree, or (an empath, {@code power} a set they carry) that set's. */
    public static boolean respecialize(ServerPlayer player, String power) {
        ResourceLocation set = power == null || power.isEmpty() ? null : ResourceLocation.fromNamespaceAndPath("heroesevolved", power);
        if (set != null && com.jayptucker.heroesevolved.mimicry.MimicSets.editable(player, set)) {
            if (!PowerRules.canAct(player) || player.getData(ModDataAttachments.PLAYER_COMBAT).wasDamagedWithin(player.level().getGameTime(), 200)) return false;
            return com.jayptucker.heroesevolved.mimicry.MimicSets.respec(player, set, true);
        }
        return respecialize(player);
    }
    public static boolean respecialize(ServerPlayer player) {
        var assignment = PlayerAbilityService.getData(player).assignedPower();
        if (assignment.isEmpty() || !assignment.get().getValue().isUnlocked() || !PowerRules.canAct(player)
                || player.getData(ModDataAttachments.PLAYER_COMBAT).wasDamagedWithin(player.level().getGameTime(), 200)) return false;
        reset(player, assignment.get().getKey(), true);
        return true;
    }

    /** What a reset gave back: nodes unlearned (the class counted if it went) and the points they had cost. */
    public record Reset(int nodes, int points) {
        public static final Reset NONE = new Reset(0, 0);
        public Reset plus(Reset other) { return new Reset(nodes + other.nodes, points + other.points); }
    }

    /**
     * The one respec, for the Build page and the admin console: every learned node of this power's tree comes off and
     * its points come back, the keys go back to their defaults (so none keeps a skill they no longer have), and Power
     * Level, training and story points are untouched, so the same total is there to spend again. The class stays
     * unless {@code keepClass} is false. Held skills are released and their running state forgotten when it is the
     * power they hold awake; another power's saved tree is only rewritten. No checks: callers decide who may.
     */
    public static Reset reset(ServerPlayer player, ResourceLocation power, boolean keepClass) {
        var assignment = PlayerAbilityService.getData(player).assignedPower();
        boolean live = assignment.isPresent() && assignment.get().getKey().equals(power) && assignment.get().getValue().isUnlocked();
        var b = live ? build(player, power) : player.getData(ModDataAttachments.SKILL_TREES).build(power.toString());
        if (live) forget(player, power);
        Set<String> kept = keepClass ? SkillCatalog.chosenStyle(power.getPath(), b).map(n -> Set.of(n.id())).orElse(Set.of()) : Set.of();
        var after = new SkillTreeData.Build(b.highestLevel(), kept, Map.of(), b.training());
        int nodes = (int) b.learned().stream().filter(id -> !kept.contains(id)).count();
        int points = SkillCatalog.spent(power.getPath(), b) - SkillCatalog.spent(power.getPath(), after);
        if (!b.equals(after)) save(player, power, after);
        if (live && !keepClass && SkillCatalog.chosenStyle(power.getPath(), b).isPresent())
            com.jayptucker.heroesevolved.combat.SuperMeter.sync(player, true);
        return new Reset(nodes, points);
    }

    /** Every tree the player has saved, and the power they hold: see {@link #reset(ServerPlayer, ResourceLocation, boolean)}. */
    public static Reset resetAll(ServerPlayer player, boolean keepClass) {
        Set<ResourceLocation> powers = new LinkedHashSet<>();
        PlayerAbilityService.getData(player).assignedPower().ifPresent(e -> powers.add(e.getKey()));
        for (String saved : player.getData(ModDataAttachments.SKILL_TREES).powers().keySet()) {
            var id = ResourceLocation.tryParse(saved);
            if (id != null) powers.add(id);
        }
        Reset total = Reset.NONE;
        for (var power : powers) total = total.plus(reset(player, power, keepClass));
        return total;
    }

    /** Lets go of everything a power's skills hold or keep running, before its tree is reset. */
    private static void forget(ServerPlayer player, ResourceLocation power) {
        if (power.equals(ModAbilities.FLIGHT_ID)) {
            com.jayptucker.heroesevolved.flight.FlightDynamicsService.cancelSkyburst(player);
            com.jayptucker.heroesevolved.flight.FlightSkillService.forget(player);
        }
        if (power.equals(ModAbilities.PYROKINESIS_ID)) com.jayptucker.heroesevolved.pyro.PyroService.forget(player);
        if (power.equals(ModAbilities.TELEKINESIS_ID)) com.jayptucker.heroesevolved.telekinesis.TelekinesisService.stopAll(player);
        for (var action : allActions(player, power)) {
            var context = new AbilityUseContext(player, power, PlayerProgressionService.getLevel(player), true);
            action.release(context); action.deactivate(context);
        }
        com.jayptucker.heroesevolved.expansion.ExpansionSkills.forget(player);
        if (power.equals(ModAbilities.VIBE_ID)) com.jayptucker.heroesevolved.vibe.VibeService.forget(player);
        if (power.equals(ModAbilities.HYDROKINESIS_ID)) com.jayptucker.heroesevolved.hydro.HydroService.forget(player);
        if (power.equals(ModAbilities.AMPLIFICATION_ID)) com.jayptucker.heroesevolved.amplify.AmpService.forget(player);
        if (power.equals(ModAbilities.SHAPESHIFTING_ID)) com.jayptucker.heroesevolved.shapeshift.ShapeshiftSkills.forget(player);
        if (power.equals(ModAbilities.MATTER_ASSEMBLY_ID)) com.jayptucker.heroesevolved.assembly.MatterAssemblyService.forget(player);
        if (com.jayptucker.heroesevolved.newpower.Remade.kit(power.getPath())) com.jayptucker.heroesevolved.newpower.Casts.forget(player);
        if (power.equals(ModAbilities.FLIGHT_ID)) {
            com.jayptucker.heroesevolved.flight.FlightSkillService.forget(player);
            com.jayptucker.heroesevolved.flight.FlightSkillPassives.forget(player);
        }
    }
    public static void sync(ServerPlayer player) { SkillTreeStatePayload.send(player); PlayerPowerSyncService.sync(player); }
}
