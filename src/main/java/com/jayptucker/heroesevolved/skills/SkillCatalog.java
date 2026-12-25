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
                       boolean innate, int opensAt, String rival) {
        /** Branch index of the class abilities, which sit beside the branches (a new-world tree has four of those). */
        public static final int STYLE_BRANCH = 9;

        /** One of the two versions of a core move a build must choose between: {@code rival} is the other one's id. */
        public boolean evolution() { return !rival.isEmpty(); }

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
                        .followUp(c -> com.jayptucker.heroesevolved.expansion.Signatures.press(c.player(), mechanic))
                        .release(c -> com.jayptucker.heroesevolved.expansion.Signatures.release(c.player(), mechanic)).build();
            if (power.equals("aurora")) return com.jayptucker.heroesevolved.aurora.AuroraSkills.action(this);
            if (power.equals("sunborn")) return com.jayptucker.heroesevolved.sunborn.SunbornSkills.action(this);
            if (power.equals("worldwalking")) return com.jayptucker.heroesevolved.worldwalking.WorldwalkingSkills.action(this);
            if (power.equals("redshift")) return com.jayptucker.heroesevolved.redshift.RedshiftSkills.action(this);
            if (power.equals("heavyweight")) return com.jayptucker.heroesevolved.heavyweight.HeavyweightSkills.action(this);
            if (power.equals("shade")) return com.jayptucker.heroesevolved.shade.ShadeSkills.action(this);
            if (power.equals("overgrowth")) return com.jayptucker.heroesevolved.overgrowth.OvergrowthSkills.action(this);
            if (power.equals("entropy")) return com.jayptucker.heroesevolved.entropy.EntropySkills.action(this);
            if (power.equals("duplication")) return com.jayptucker.heroesevolved.duplication.DuplicationSkills.action(this);
            if (power.equals("mirage")) return com.jayptucker.heroesevolved.mirage.MirageSkills.action(this);
            if (power.equals("electrokinesis")) return com.jayptucker.heroesevolved.electro.ElectroSkills.action(this);
            if (power.equals("vibe")) return com.jayptucker.heroesevolved.vibe.VibeSkills.action(this);
            if (power.equals("hydrokinesis")) return com.jayptucker.heroesevolved.hydro.HydroSkills.action(this);
            if (power.equals("power_amplification")) return com.jayptucker.heroesevolved.amplify.AmpSkills.action(this);
            if (power.equals("shapeshifting")) return com.jayptucker.heroesevolved.shapeshift.ShapeshiftSkills.action(this);
            if (power.equals("flight")) return com.jayptucker.heroesevolved.flight.FlightSkillService.action(this);
            if (power.equals("telekinesis")) return com.jayptucker.heroesevolved.telekinesis.TelekinesisSkillService.action(this);
            if (power.equals("power_absorption")) return com.jayptucker.heroesevolved.absorption.AbsorptionSkills.action(this);
            if (power.equals("matter_assembly")) return SimpleAction.builder(id, level()).cost(() -> energy, () -> cooldown)
                    .canUse(c -> com.jayptucker.heroesevolved.assembly.MatterAssemblyService.canUse(c, mechanic.isEmpty() ? id : mechanic))
                    .activate(c -> com.jayptucker.heroesevolved.assembly.MatterAssemblyService.activate(c, mechanic.isEmpty() ? id : mechanic))
                    .followUp(c -> com.jayptucker.heroesevolved.assembly.MatterAssemblyService.followUp(c, mechanic.isEmpty() ? id : mechanic)).build();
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
                            : power.equals("quake") && !mechanic.isEmpty()
                            ? com.jayptucker.heroesevolved.quake.QuakeSkills.followUp(c, mechanic)
                            : power.equals("radiation") ? com.jayptucker.heroesevolved.radiation.RadiationSkills.followUp(c, mechanic)
                            : power.equals("pyrokinesis") && !mechanic.isEmpty()
                            ? com.jayptucker.heroesevolved.pyro.PyroService.followUp(c, mechanic)
                            : power.equals("superspeed")
                            ? com.jayptucker.heroesevolved.speed.SpeedActives.followUp(c, mechanic)
                            : power.equals("invisibility")
                            ? com.jayptucker.heroesevolved.invisibility.InvisibilitySkills.followUp(c, mechanic)
                            : power.equals("telepathy")
                            && com.jayptucker.heroesevolved.telepathy.TelepathySkills.followUp(c, branch, mechanic)).build();
        }
    }
    private static final Map<String, List<String>> BRANCHES = new HashMap<>();
    /** The roles a class ability can play. */
    public static final List<String> ROLES = List.of("offense", "defense", "support");
    private static final Map<String, List<Node>> STYLES = new HashMap<>();
    /** Each power's innate nodes: every holder has them, free, on an input of their own instead of a key. */
    private static final Map<String, Set<String>> INNATE = new HashMap<>();
    /**
     * A rank reward (December 2026): an upgrade that comes from using one move, not from a point in the tree. It keeps
     * the id the passive had in the tree, so every {@code has(player, id)} that asked for that passive still works:
     * {@link SkillTreeService#has} answers it from the move's Rank ({@link RankPerks}). {@code move} is the action id
     * of the move it improves (a core move's, or a tree active's node id); {@code rank} the Rank that gives it.
     */
    public record Perk(String id, String power, String move, int rank, String name, String description, String icon) {
        /** What the reward does, with any number the server configures put in ({@code ConfiguredText}). */
        @Override public String description() {
            return com.jayptucker.heroesevolved.ability.ConfiguredText.node(id, description);
        }
    }
    private static final Map<String, List<Perk>> PERKS = new HashMap<>();
    private static final Map<String, Perk> PERK_IDS = new HashMap<>();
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
                                n.has("innate") && n.get("innate").getAsBoolean(), opensAt(n, tier),
                                n.has("rival") ? n.get("rival").getAsString() : ""));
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
                                com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(n.has("level") ? n.get("level").getAsInt() : 1), ""));
                    }
                }
                if (styles.stream().anyMatch(n -> !ROLES.contains(n.role)) || styles.stream().map(Node::role).distinct().count() != styles.size()
                        || styles.stream().anyMatch(sn -> nodes.stream().anyMatch(n -> n.id.equals(sn.id))))
                    throw new IllegalStateException("Invalid class abilities: " + power);
                STYLES.put(power, List.copyOf(styles));
                // Rank rewards: upgrades that come from using a move. A reward never shares an id with a node, names
                // a move of this power (a tree active's node id is checked here, a core move's by the game tests) and
                // comes at Rank II or III.
                List<Perk> perks = new ArrayList<>();
                if (object.has("rank_perks")) for (var item : object.getAsJsonArray("rank_perks")) {
                    var n = item.getAsJsonObject();
                    Perk perk = new Perk(n.get("id").getAsString(), power, n.get("move").getAsString(),
                            n.has("rank") ? n.get("rank").getAsInt() : 3, n.get("name").getAsString(),
                            n.get("description").getAsString(), n.has("icon") ? n.get("icon").getAsString() : "");
                    boolean clash = nodes.stream().anyMatch(node -> node.id.equals(perk.id())) || styles.stream().anyMatch(s -> s.id.equals(perk.id()));
                    if (clash || perk.rank() < 2 || perk.rank() > 3 || PERK_IDS.put(perk.id(), perk) != null
                            || nodes.stream().anyMatch(node -> node.id.equals(perk.move()) && (!node.active || node.innate)))
                        throw new IllegalStateException("Invalid rank reward: " + power + " " + perk.id());
                    perks.add(perk);
                }
                PERKS.put(power, List.copyOf(perks));
                INNATE.put(power, nodes.stream().filter(Node::innate).map(Node::id).collect(java.util.stream.Collectors.toUnmodifiableSet()));
                // A new-world power has a fourth branch, and evolutions: pairs that name each other, same branch and Level.
                if (branch != (com.jayptucker.heroesevolved.newpower.NewPowers.is(power) ? 4 : 3)
                        || nodes.stream().anyMatch(n -> n.evolution() && nodes.stream().noneMatch(o -> o.id.equals(n.rival) && o.rival.equals(n.id)
                                && o.branch == n.branch && o.opensAt == n.opensAt && !o.id.equals(n.id)))
                        || nodes.stream().map(Node::id).distinct().count() != nodes.size()
                        || nodes.stream().anyMatch(n -> n.cost < 1 || n.level < 1 || n.opensAt < com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(n.level)
                                || n.opensAt > com.jayptucker.heroesevolved.progression.PowerLevels.top(power) || !n.prerequisite.isEmpty() && nodes.stream().noneMatch(parent -> parent.id.equals(n.prerequisite) && parent.tier < n.tier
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
    /** How many branches a power's tree has: three, or four for a power of the new world. */
    public static int branches(String power) { return com.jayptucker.heroesevolved.newpower.NewPowers.is(power) ? 4 : 3; }
    /** Whether {@code learned} already holds the other version of {@code node}'s move, which locks this one until a respec. */
    public static boolean locked(Node node, Set<String> learned) { return node.evolution() && learned.contains(node.rival()); }
    /** How many capstones a build may hold at this Power Level: one, a second once Evolved, and a third at Level 30. */
    public static int capstones(int powerLevel) {
        return powerLevel >= com.jayptucker.heroesevolved.progression.PowerLevels.NEW_MAX ? 3 : powerLevel >= com.jayptucker.heroesevolved.progression.PowerLevels.EVOLVED ? 2 : 1;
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
    /** A power's rank rewards, in the tree's order. */
    public static List<Perk> perks(String power) { return PERKS.getOrDefault(power, List.of()); }
    /** The rank reward with this id, or null: one map lookup, since {@code SkillTreeService.has} asks it first. */
    public static Perk perk(String id) { return PERK_IDS.get(id); }
    /** The rank rewards one move earns: {@code move} is its action id (a core move's, or a tree active's node id). */
    public static List<Perk> perksOf(String power, String move) {
        List<Perk> all = perks(power);
        if (all.isEmpty()) return List.of();
        List<Perk> out = new ArrayList<>(1);
        for (Perk p : all) if (p.move().equals(move)) out.add(p);
        return out;
    }
    /**
     * The words a move's card adds for its rank rewards: "Rank III: Held Volley. Your own shots..." or, once its
     * Rank is reached, "Rank III ✔ Held Volley: ...". Empty when the move has none. Shared by both menu pages.
     */
    public static String perkText(String power, String move, int rank) {
        StringBuilder out = new StringBuilder();
        for (Perk p : perksOf(power, move)) {
            String numeral = p.rank() >= 3 ? "III" : "II";
            if (!out.isEmpty()) out.append(' ');
            out.append(rank >= p.rank() ? "Rank " + numeral + " ✔ " + p.name() + ": " : "At Rank " + numeral + ", " + p.name() + ": ")
                    .append(p.description());
        }
        return out.toString();
    }
    /**
     * Whether a build has learned what {@code node} grows from. The older trees: its parent. A new-world tree has no lines
     * between its nodes (the user chose the compass tree, December 2026; the old powers made again have it too): anything learned earlier in the same branch will
     * do, and {@code requires} names a skill only where the node does nothing without it.
     */
    public static boolean reached(Node node, Set<String> learned) {
        if (!satisfied(node.power, learned, node.prerequisite)) return false;
        if (!compass(node.power)) return true;
        List<Node> branch = nodes(node.power).stream().filter(n -> n.branch == node.branch).toList();
        return branch.stream().noneMatch(n -> n.opensAt < node.opensAt) || branch.stream().anyMatch(n -> n.opensAt < node.opensAt && learned.contains(n.id));
    }
    /** Whether a power's tree is drawn in its own art with no lines between nodes ({@code gui/CompassTree}) instead of columns. */
    public static boolean compass(String power) { return com.jayptucker.heroesevolved.newpower.Remade.kit(power); }
    /** What a node still waits for, in words, or "" when nothing is in its way but its Level and points. */
    public static String waitsFor(Node node, Set<String> learned) {
        if (reached(node, learned)) return "";
        if (!satisfied(node.power, learned, node.prerequisite))
            return "Learn " + find(node.power, node.prerequisite).map(Node::name).orElse("the skill before it") + " first.";
        return "Learn something earlier in " + branchName(node.power, node.branch) + " first.";
    }
    /** Whether a node's parent is met. An innate parent is always owned, so the node above it is what counts. */
    public static boolean satisfied(String power, Set<String> learned, String prerequisite) {
        if (prerequisite.isEmpty() || learned.contains(prerequisite)) return true;
        // What grows past an evolution grows past either version of it.
        if (find(power, prerequisite).filter(n -> locked(n, learned)).isPresent()) return true;
        return find(power, prerequisite).filter(Node::innate)
                .map(parent -> satisfied(power, learned, parent.prerequisite)).orElse(false);
    }
    /**
     * A save from before a power was made again ({@code newpower/Remade}): when anything it learned is no longer in the
     * tree, every skill comes off (which refunds every point, once) and off the keys. The class stays. Returns the same
     * build when there is nothing to change.
     */
    public static SkillTreeData.Build withoutGone(String power, SkillTreeData.Build build) {
        // Asked on every build read, so the usual answer allocates nothing.
        if (build.learned().isEmpty() || !com.jayptucker.heroesevolved.newpower.Remade.is(power)) return build;
        boolean gone = false;
        for (String id : build.learned()) if (!known(power, id)) { gone = true; break; }
        if (!gone) return build;
        Set<String> styles = new HashSet<>(), off = new HashSet<>(build.learned());
        for (Node style : styles(power)) styles.add(style.id());
        off.removeAll(styles);
        Set<String> kept = new HashSet<>(build.learned());
        kept.retainAll(styles);
        return new SkillTreeData.Build(build.highestLevel(), kept, Loadout.without(build.slots(), off), build.training());
    }
    private static boolean known(String power, String id) {
        for (Node n : nodes(power)) if (n.id.equals(id)) return true;
        for (Node n : styles(power)) if (n.id.equals(id)) return true;
        return false;
    }
    /**
     * A save from before a skill became innate: its purchase comes off, which refunds the points, and it leaves the
     * keys. Returns the same build when there is nothing to change.
     */
    public static SkillTreeData.Build withoutInnate(String power, SkillTreeData.Build build) {
        // A passive that became a rank reward (December 2026) comes off the same way: its point comes back, and the
        // reward is the move's Rank to earn.
        Set<String> innate = INNATE.getOrDefault(power, Set.of());
        boolean perks = false;
        for (String id : build.learned()) if (PERK_IDS.containsKey(id)) { perks = true; break; }
        if (!perks && (innate.isEmpty() || build.learned().stream().noneMatch(innate::contains)
                && build.slots().values().stream().noneMatch(innate::contains))) return build;
        Set<String> learned = new HashSet<>(build.learned());
        learned.removeAll(innate);
        learned.removeIf(PERK_IDS::containsKey);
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
