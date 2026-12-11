package com.jayptucker.heroesevolved.skills;

import com.google.gson.*;
import com.jayptucker.heroesevolved.ability.*;
import net.minecraft.resources.ResourceLocation;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Shared by the server and inventory UI; all purchases are validated on the server. */
public final class SkillCatalog {
    public record Node(String id, String power, int branch, int tier, String name, String description,
                       int energy, int cooldown, int cost, int level, boolean active, String prerequisite,
                       String mechanic, boolean capstone, String icon, boolean signature, String role, boolean style,
                       boolean innate, int opensAt) {
        /** Branch index of the class abilities, which sit beside the three branches. */
        public static final int STYLE_BRANCH = 3;

        /** What the node does, with any number the server configures put in ({@code ConfiguredText}). */
        @Override public String description() {
            return com.jayptucker.heroesevolved.ability.ConfiguredText.node(id, description);
        }
        /**
         * {@code level} is a tier (1 to 5): what the node's action casts at and what damage formulas read.
         * {@code opensAt} is the Power Level it can be learned from, the one question for buying it and for every lock
         * the menus draw: the tier's own start ({@code PowerLevels.levelForTier}), or later where the tree's
         * {@code "power_level"} says so (capstones at 18 since 1.2, so the climb past 15 earns something).
         */
        public boolean opens(int powerLevel) { return powerLevel >= opensAt; }
        public ResourceLocation actionId() { return ResourceLocation.fromNamespaceAndPath("heroesevolved", id); }
        public AbilityAction action() {
            if (style) return com.jayptucker.heroesevolved.styles.StyleSkills.action(this);
            if (signature && com.jayptucker.heroesevolved.expansion.Signatures.handles(mechanic))
                return SimpleAction.builder(id, level()).cost(() -> energy, () -> cooldown)
                        .canUse(c -> com.jayptucker.heroesevolved.expansion.Signatures.canUse(c, mechanic))
                        .activate(c -> com.jayptucker.heroesevolved.expansion.Signatures.activate(c, mechanic))
                        .followUp(c -> com.jayptucker.heroesevolved.expansion.Signatures.press(c.player(), mechanic)).build();
            if (power.equals("vibe")) return com.jayptucker.heroesevolved.vibe.VibeSkills.action(this);
            if (power.equals("hydrokinesis")) return com.jayptucker.heroesevolved.hydro.HydroSkills.action(this);
            if (power.equals("power_amplification")) return com.jayptucker.heroesevolved.amplify.AmpSkills.action(this);
            if (power.equals("shapeshifting")) return com.jayptucker.heroesevolved.shapeshift.ShapeshiftSkills.action(this);
            if (power.equals("flight")) return com.jayptucker.heroesevolved.flight.FlightSkillService.action(this);
            if (power.equals("telekinesis")) return com.jayptucker.heroesevolved.telekinesis.TelekinesisSkillService.action(this);
            if (power.equals("power_absorption")) return com.jayptucker.heroesevolved.absorption.AbsorptionSkills.action(this);
            if (power.equals("matter_assembly")) return SimpleAction.builder(id, level()).cost(() -> energy, () -> cooldown)
                    .canUse(c -> com.jayptucker.heroesevolved.assembly.MatterAssemblyService.canUse(c, mechanic.isEmpty() ? id : mechanic))
                    .activate(c -> com.jayptucker.heroesevolved.assembly.MatterAssemblyService.activate(c, mechanic.isEmpty() ? id : mechanic)).build();
            return SimpleAction.builder(id, level()).cost(() -> energy, () -> cooldown)
                    .canUse(c -> mechanic.isEmpty() ? SkillActionService.canUse(c, branch)
                            : com.jayptucker.heroesevolved.expansion.ExpansionSkills.canUse(c, mechanic))
                    .activate(c -> mechanic.isEmpty() ? SkillActionService.activate(c, branch)
                            : com.jayptucker.heroesevolved.expansion.ExpansionSkills.activate(c, mechanic))
                    .deactivateOnPress(c -> !mechanic.isEmpty() && com.jayptucker.heroesevolved.expansion.ExpansionSkills.running(c, mechanic))
                    .deactivate(c -> !mechanic.isEmpty() && com.jayptucker.heroesevolved.expansion.ExpansionSkills.end(c, mechanic))
                    .followUp(c -> power.equals("cryokinesis") ? (mechanic.isEmpty()
                            ? com.jayptucker.heroesevolved.cryo.CryoCombatSkills.followUp(c, branch)
                            : com.jayptucker.heroesevolved.cryo.CryoTechniqueService.followUp(c, mechanic))
                            : power.equals("regeneration") && mechanic.equals("last_one_standing")
                            ? com.jayptucker.heroesevolved.regeneration.LastOneStanding.followUp(c.player())
                            : power.equals("regeneration") && mechanic.isEmpty()
                            ? com.jayptucker.heroesevolved.regeneration.RegenSkills.followUp(c, branch)
                            : power.equals("time_manipulation")
                            ? com.jayptucker.heroesevolved.time.SpaceTimeSkills.followUp(c, branch, mechanic)
                            : power.equals("phasing")
                            ? com.jayptucker.heroesevolved.phasing.DensitySkills.followUp(c, branch, mechanic)
                            : power.equals("telepathy") && mechanic.isEmpty()
                            && com.jayptucker.heroesevolved.telepathy.TelepathySkills.followUp(c, branch)).build();
        }
    }
    private static final Map<String, List<String>> BRANCHES = new HashMap<>();
    /** The roles a class ability can play. */
    public static final List<String> ROLES = List.of("offense", "defense", "support");
    private static final Map<String, List<Node>> STYLES = new HashMap<>();
    /** Each power's innate nodes: every holder has them, free, on an input of their own instead of a key. */
    private static final Map<String, Set<String>> INNATE = new HashMap<>();
    public static String branchName(String power, int branch) {
        return BRANCHES.getOrDefault(power, List.of("Control", "Force", "Survival")).get(branch);
    }
    public static int rows(String power) { return nodes(power).stream().mapToInt(Node::tier).max().orElse(2) + 1; }
    private static final Map<String, List<Node>> TREES = load();
    private SkillCatalog() {}
    private static Map<String, List<Node>> load() {
        try (var stream = SkillCatalog.class.getResourceAsStream("/data/heroesevolved/skill_trees.json")) {
            if (stream == null) throw new IllegalStateException("Missing skill trees");
            JsonArray trees = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray();
            Map<String, List<Node>> result = new LinkedHashMap<>();
            for (var tree : trees) {
                var object = tree.getAsJsonObject(); String power = object.get("power").getAsString();
                if (object.has("branch_names")) BRANCHES.put(power, object.getAsJsonArray("branch_names").asList().stream().map(JsonElement::getAsString).toList());
                List<Node> nodes = new ArrayList<>(); int branch = 0;
                for (var lane : object.getAsJsonArray("branches")) {
                    int tier = 0; String parent = "";
                    for (var item : lane.getAsJsonArray()) {
                        var n = item.getAsJsonObject();
                        String id = n.has("id") ? n.get("id").getAsString() : power + "_" + branch + "_" + tier;
                        boolean active = n.has("active") ? n.get("active").getAsBoolean() : tier == 1;
                        nodes.add(new Node(id, power, branch, tier, n.get("name").getAsString(), n.get("description").getAsString(),
                                active ? n.get("energy").getAsInt() : 0, active ? n.get("cooldown").getAsInt() : 0,
                                n.has("cost") ? n.get("cost").getAsInt() : tier == 0 ? 1 : 2,
                                n.has("level") ? n.get("level").getAsInt() : tier == 0 ? 1 : tier == 1 ? 2 : 4,
                                active, n.has("requires") ? n.get("requires").getAsString() : parent,
                                n.has("mechanic") ? n.get("mechanic").getAsString() : "",
                                n.has("capstone") && n.get("capstone").getAsBoolean(),
                                n.has("icon") ? n.get("icon").getAsString() : "",
                                // A signature ability is a showpiece beyond the eighteen-node tree: always active, never a capstone.
                                n.has("signature") && n.get("signature").getAsBoolean(),
                                n.has("role") ? n.get("role").getAsString() : "", false,
                                n.has("innate") && n.get("innate").getAsBoolean(), opensAt(n, tier)));
                        parent = id; tier++;
                    }
                    if (tier < 1 || tier > 12) throw new IllegalStateException("Invalid branch length");
                    branch++;
                }
                // The class abilities: one Offense, one Defense and one Support, of which a build keeps one.
                List<Node> styles = new ArrayList<>();
                if (object.has("styles")) {
                    int index = 0;
                    for (var item : object.getAsJsonArray("styles")) {
                        var n = item.getAsJsonObject();
                        styles.add(new Node(n.get("id").getAsString(), power, Node.STYLE_BRANCH, index++, n.get("name").getAsString(),
                                n.get("description").getAsString(), n.get("energy").getAsInt(), n.get("cooldown").getAsInt(),
                                n.has("cost") ? n.get("cost").getAsInt() : 3, n.has("level") ? n.get("level").getAsInt() : 1, true, "",
                                n.get("mechanic").getAsString(), false, n.has("icon") ? n.get("icon").getAsString() : "", false,
                                n.get("role").getAsString(), true, false,
                                com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(n.has("level") ? n.get("level").getAsInt() : 1)));
                    }
                }
                if (styles.stream().anyMatch(n -> !ROLES.contains(n.role)) || styles.stream().map(Node::role).distinct().count() != styles.size()
                        || styles.stream().anyMatch(sn -> nodes.stream().anyMatch(n -> n.id.equals(sn.id))))
                    throw new IllegalStateException("Invalid class abilities: " + power);
                STYLES.put(power, List.copyOf(styles));
                INNATE.put(power, nodes.stream().filter(Node::innate).map(Node::id).collect(java.util.stream.Collectors.toUnmodifiableSet()));
                if (branch != 3 || nodes.stream().map(Node::id).distinct().count() != nodes.size()
                        || nodes.stream().anyMatch(n -> n.cost < 1 || n.level < 1 || n.opensAt < com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(n.level)
                                || n.opensAt > com.jayptucker.heroesevolved.progression.PowerLevels.MAX || !n.prerequisite.isEmpty() && nodes.stream().noneMatch(parent -> parent.id.equals(n.prerequisite) && parent.tier < n.tier
                                        // Never before its parent (balance.py's unlock_order opens both when what they need does).
                                        && parent.opensAt <= n.opensAt))
                        || nodes.stream().anyMatch(n -> n.signature && (!n.active || n.capstone))
                        || nodes.stream().anyMatch(n -> n.innate && (!n.active || n.capstone || n.signature))
                        || result.put(power, List.copyOf(nodes)) != null)
                    throw new IllegalStateException("Invalid skill tree: " + power);
            }
            return Map.copyOf(result);
        } catch (IOException error) { throw new ExceptionInInitializerError(error); }
    }
    /** A tree node's Power Level: its {@code "power_level"}, else the start of its tier. Never before its tier. */
    private static int opensAt(JsonObject n, int row) {
        int tier = n.has("level") ? n.get("level").getAsInt() : row == 0 ? 1 : row == 1 ? 2 : 4;
        int start = com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(tier);
        return n.has("power_level") ? Math.max(start, n.get("power_level").getAsInt()) : start;
    }
    /** How many capstones a build may hold at this Power Level: one, and a second once the power has Evolved. */
    public static int capstones(int powerLevel) {
        return powerLevel >= com.jayptucker.heroesevolved.progression.PowerLevels.EVOLVED ? 2 : 1;
    }
    /** The Power Level a skill action opens at, if it is one of this power's nodes (else empty: a core move or gift). */
    public static OptionalInt opensAt(String power, String actionPath) {
        return find(power, actionPath).map(n -> OptionalInt.of(n.opensAt)).orElse(OptionalInt.empty());
    }
    /** The eighteen-node tree (and any signature ability). */
    public static List<Node> nodes(String power) { return TREES.getOrDefault(power, List.of()); }
    /** Every power with a tree. */
    public static Set<String> powers() { return java.util.Collections.unmodifiableSet(TREES.keySet()); }
    /** The class abilities, in role order: Offense, Defense, Support. A build keeps one at a time. */
    public static List<Node> styles(String power) { return STYLES.getOrDefault(power, List.of()); }
    /** Everything that can be learned: the tree, then the class abilities. */
    public static List<Node> all(String power) {
        List<Node> all = new ArrayList<>(nodes(power));
        all.addAll(styles(power));
        return all;
    }
    /** The class ability this build has chosen, if any. */
    public static Optional<Node> chosenStyle(String power, SkillTreeData.Build build) {
        return styles(power).stream().filter(n -> build.learned().contains(n.id)).findFirst();
    }
    /**
     * Whether skills can be learned: a class must be chosen first (a power with no classes needs none). Classes open
     * when the power wakes. One question, for the server's purchase and the Build page.
     */
    public static boolean classChosen(String power, Set<String> learned) {
        var styles = styles(power);
        return styles.isEmpty() || styles.stream().anyMatch(n -> learned.contains(n.id));
    }
    public static Optional<Node> find(String power, String id) {
        return all(power).stream().filter(n -> n.id.equals(id)).findFirst();
    }
    public static int spent(String power, SkillTreeData.Build build) {
        return all(power).stream().filter(n -> !n.innate && build.learned().contains(n.id)).mapToInt(Node::cost).sum();
    }
    public static boolean innate(String power, String id) { return INNATE.getOrDefault(power, Set.of()).contains(id); }
    /** Whether a node's parent is met. An innate parent is always owned, so the node above it is what counts. */
    public static boolean satisfied(String power, Set<String> learned, String prerequisite) {
        if (prerequisite.isEmpty() || learned.contains(prerequisite)) return true;
        return find(power, prerequisite).filter(Node::innate)
                .map(parent -> satisfied(power, learned, parent.prerequisite)).orElse(false);
    }
    /**
     * A save from before a skill became innate: its purchase comes off, which refunds the points, and it leaves the
     * keys. Returns the same build when there is nothing to change.
     */
    public static SkillTreeData.Build withoutInnate(String power, SkillTreeData.Build build) {
        Set<String> innate = INNATE.getOrDefault(power, Set.of());
        if (innate.isEmpty() || build.learned().stream().noneMatch(innate::contains)
                && build.slots().values().stream().noneMatch(innate::contains)) return build;
        Set<String> learned = new HashSet<>(build.learned());
        learned.removeAll(innate);
        return new SkillTreeData.Build(build.highestLevel(), learned, Loadout.without(build.slots(), innate), build.training());
    }
    /**
     * A save from before Supers had a key of their own: the class ability leaves keys 1 to 8 (it stays learned; the
     * Super key casts it). Returns the same build when there is nothing to change.
     */
    public static SkillTreeData.Build withoutSupersOnKeys(String power, SkillTreeData.Build build) {
        // Asked on every build read, so the usual answer (no Super on a key) allocates nothing.
        List<Node> styles = styles(power);
        boolean onKeys = false;
        for (String bound : build.slots().values()) {
            for (Node style : styles) if (style.id().equals(bound)) { onKeys = true; break; }
            if (onKeys) break;
        }
        if (!onKeys) return build;
        Set<String> supers = new HashSet<>();
        for (Node style : styles) supers.add(style.id());
        return new SkillTreeData.Build(build.highestLevel(), build.learned(), Loadout.without(build.slots(), supers), build.training());
    }
    public static int available(String power, SkillTreeData.Build build) { return available(power, build, 0); }
    /** With {@code storyPoints} from notes the player has found (see PowerJourney). */
    public static int available(String power, SkillTreeData.Build build, int storyPoints) {
        return Math.max(0, build.earned() + storyPoints - spent(power, build));
    }
}
