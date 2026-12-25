package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.RetiredPowers;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Each power an empath copies levels on its own (December 2026, approved): its <b>Set Level</b>.
 *
 * <ul>
 *   <li>While a set is channeled it earns the same Mastery the empath earns (mirrored, not split:
 *   {@link #mirror}, from {@code PlayerProgressionService.awardMastery}).</li>
 *   <li>Its curve is {@link #SHARE} of the owner's (1,500 / 5,500 / 12,000 / 21,000 Mastery at Set Levels 3 / 6 / 10 /
 *   15 on the default curve), and it never passes the empath's own Power Level.</li>
 *   <li>Its Echoes open at the copied move's own Level against the Set Level ({@code MimicryService.echoLock}).</li>
 *   <li>It has its own tree with half the owner's points ({@link #points}: 1 / 2 / 4 / 6 / 7 at Set Levels 1 / 3 /
 *   6 / 10 / 12, never more than {@link #MOST_POINTS}), no training, story or boss points, so no capstone; and its own
 *   free class, whose perk works while it is channeled and whose Super the Super key casts from Set Level 15.</li>
 *   <li>Progress is kept per power for good: letting a set go and copying it again finds it where it was.</li>
 * </ul>
 *
 * Sets carried before this existed start at the empath's own Power Level, with no points spent and no class
 * ({@link #migrate}); a power copied for the first time starts at Set Level 1.
 */
public final class MimicSets {
    /** A set's Mastery curve and its skill points, as a share of its owner's. */
    public static final double SHARE = .5;
    /** The most skill points a set's tree ever has: a capstone (Level 18, and a full branch) never fits. */
    public static final int MOST_POINTS = 7;
    /** Power Levels where the wheel lists everyone near to pick from, and where a levelled set can be recalled. */
    public static final int PICK_LEVEL = 10, RECALL_LEVEL = 15;
    /** How far the Level 10 pick reaches, and the Set Level a power needs before it can be recalled without its owner. */
    public static final double PICK_RANGE = 20;
    public static final int RECALLABLE = 6;
    /** The save version: 0 before sets levelled (carried sets are raised to the empath's level once). */
    public static final int VERSION = 1;

    private MimicSets() {}

    /** One copied power's progress: its Mastery and its own build (class, skills, keys unused). */
    public record Entry(long mastery, SkillTreeData.Build build) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("mastery", 0L).forGetter(Entry::mastery),
                SkillTreeData.Build.CODEC.optionalFieldOf("build", SkillTreeData.Build.empty()).forGetter(Entry::build)
        ).apply(i, Entry::new));
        public static Entry fresh() { return new Entry(0, SkillTreeData.Build.empty()); }
        public Entry withMastery(long next) { return new Entry(Math.max(0, next), build); }
        public Entry withBuild(SkillTreeData.Build next) { return new Entry(mastery, next); }
    }

    /**
     * Every copied power's progress by its id, the in-game day of the last recall, and the save version. Saved with the
     * level curve its Mastery was earned on ({@code curve}, absent: 3, the curve 1.3 shipped with); a set from an older
     * curve keeps its Set Level and its share of the way to the next as it loads ({@link #fromCurve}), as its owner's
     * own Mastery does.
     */
    public record Data(Map<String, Entry> sets, long recalled, int version) {
        /** The curve a save with no {@code curve} was earned on: sets came with 1.3, on curve 3. */
        static final int UNMARKED_CURVE = 3;
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Codec.STRING, Entry.CODEC).optionalFieldOf("sets", Map.of()).forGetter(Data::sets),
                Codec.LONG.optionalFieldOf("recalled", -1000L).forGetter(Data::recalled),
                Codec.INT.optionalFieldOf("version", 0).forGetter(Data::version),
                Codec.INT.optionalFieldOf("curve", UNMARKED_CURVE).forGetter(d -> com.jayptucker.heroesevolved.progression.PlayerProgressionData.CURVE)
        ).apply(i, (sets, recalled, version, curve) -> new Data(
                curve < com.jayptucker.heroesevolved.progression.PlayerProgressionData.CURVE ? moved(sets, curve) : sets, recalled, version)));

        private static Map<String, Entry> moved(Map<String, Entry> sets, int curve) {
            Map<String, Entry> out = new LinkedHashMap<>();
            sets.forEach((power, entry) -> out.put(power, entry.withMastery(fromCurve(curve, entry.mastery()))));
            return out;
        }
        public Data { sets = Map.copyOf(sets); }
        public static Data empty() { return new Data(Map.of(), -1000, 0); }
        public Optional<Entry> find(ResourceLocation power) { return Optional.ofNullable(sets.get(power.toString())); }
        public Entry entry(ResourceLocation power) { return sets.getOrDefault(power.toString(), Entry.fresh()); }
        public Data with(ResourceLocation power, Entry entry) {
            Map<String, Entry> next = new LinkedHashMap<>(sets);
            next.put(power.toString(), entry);
            return new Data(next, recalled, version);
        }
        public Data without(ResourceLocation power) {
            Map<String, Entry> next = new LinkedHashMap<>(sets);
            next.remove(power.toString());
            return new Data(next, recalled, version);
        }
        /** Every power with progress, as ids (retired ones load as the power that took them over). */
        public List<ResourceLocation> powers() {
            return sets.keySet().stream().map(ResourceLocation::tryParse).filter(p -> p != null)
                    .map(RetiredPowers::current).distinct().toList();
        }
    }

    public static Data data(ServerPlayer player) { return player.getData(ModDataAttachments.MIMIC_SETS); }

    private static void store(ServerPlayer player, Data next) { player.setData(ModDataAttachments.MIMIC_SETS, next); }

    // ------------------------------------------------------------------
    // Levels and points
    // ------------------------------------------------------------------

    /** The Mastery a set needs to stand at Set Level {@code level}: {@link #SHARE} of what its owner needs. */
    public static long threshold(int level) {
        return level <= 1 ? 0 : (long) Math.ceil(PowerLevels.masteryFor(level) * SHARE);
    }

    /**
     * A set's Mastery earned on level curve {@code curve}, moved to the same Set Level and share of the way to the next
     * on today's curve. A set's curve is {@link #SHARE} of its owner's, so it goes through the owner's move at full scale
     * and back; rounding up keeps a set that stood exactly on a threshold on it.
     */
    public static long fromCurve(int curve, long mastery) {
        if (mastery <= 0) return 0;
        long owner = PowerLevels.fromCurve(curve, (long) Math.ceil(mastery / SHARE));
        return owner >= Long.MAX_VALUE / 2 ? owner : (long) Math.ceil(owner * SHARE);
    }

    /** The Set Level this much Mastery reaches, never past {@code cap} (the empath's own Power Level). */
    public static int levelFor(long mastery, int cap) {
        int level = 1;
        for (int candidate = 2; candidate <= Math.min(cap, PowerLevels.MAX); candidate++)
            if (mastery >= threshold(candidate)) level = candidate;
        return level;
    }

    /** A copied power's Set Level for this empath, 1 to their own Power Level. */
    public static int level(ServerPlayer player, ResourceLocation power) {
        return levelFor(data(player).entry(power).mastery(), PlayerProgressionService.getPowerLevel(player));
    }

    /** The tier (1 to 5) a set has reached: what its Echoes, skills and Super are measured by. */
    public static int tier(ServerPlayer player, ResourceLocation power) { return PowerLevels.tierFor(level(player, power)); }

    /** Skill points a set's tree has at this Set Level: half its owner's, at most {@link #MOST_POINTS}. */
    public static int points(int level) {
        return Math.min(MOST_POINTS, (int) (PowerLevels.points(level) * SHARE));
    }

    /** Points a set has left to spend. */
    public static int available(ServerPlayer player, ResourceLocation power) {
        return Math.max(0, points(level(player, power)) - SkillCatalog.spent(power.getPath(), build(player, power)));
    }

    /** The most Mastery a set keeps while held at the empath's Level: just short of the next Set Level. */
    private static long ceiling(int ownLevel) {
        return ownLevel >= PowerLevels.MAX ? Long.MAX_VALUE / 4 : threshold(ownLevel + 1) - 1;
    }

    // ------------------------------------------------------------------
    // Earning
    // ------------------------------------------------------------------

    /**
     * The channeled set earns the Mastery its empath just earned, the same amount (its curve is half as long). A set
     * held at the empath's own Level fills to just short of the next and waits there. Says so when it levels.
     */
    public static void mirror(ServerPlayer player, long amount) {
        if (amount <= 0 || !MimicryService.isMimic(player)) return;
        ResourceLocation power = MimicryService.memory(player).current();
        if (power == null) return;
        Data data = data(player);
        Entry entry = data.entry(power);
        int own = PlayerProgressionService.getPowerLevel(player);
        int before = levelFor(entry.mastery(), own);
        long next = Math.min(ceiling(own), entry.mastery() + amount);
        if (next <= entry.mastery()) return;
        store(player, data.with(power, entry.withMastery(next)));
        int after = levelFor(next, own);
        if (after > before) {
            player.displayClientMessage(Component.translatable("mimicry.heroesevolved.set_level", MimicryService.name(power), after)
                    .withStyle(ChatFormatting.GOLD), false);
            MimicryService.sync(player);
        } else MimicryService.syncSoon(player);
    }

    /** Gives every carried power a place, at Set Level 1 when it is new. Called whenever the memory changes. */
    static void ensure(ServerPlayer player, List<ResourceLocation> powers) {
        Data data = data(player);
        Data next = data;
        for (ResourceLocation power : powers) if (next.find(power).isEmpty()) next = next.with(power, Entry.fresh());
        if (next.version() < VERSION) next = new Data(next.sets(), next.recalled(), VERSION);
        if (next != data) store(player, next);
    }

    /** Raises a set to at least Set Level {@code level} (tests, commands and older callers' {@code remember}). */
    public static void raise(ServerPlayer player, ResourceLocation power, int level) {
        Data data = data(player);
        Entry entry = data.entry(power);
        long floor = threshold(Math.clamp(level, 1, PowerLevels.MAX));
        if (entry.mastery() < floor || data.find(power).isEmpty()) store(player, data.with(power, entry.withMastery(Math.max(floor, entry.mastery()))));
    }

    /**
     * Once per save, on login: sets carried before sets levelled start at the empath's own Power Level, with no points
     * spent and no class, so nobody loses a move they had.
     */
    public static void migrate(ServerPlayer player) {
        Data data = data(player);
        if (data.version() >= VERSION) return;
        int own = PlayerProgressionService.getPowerLevel(player);
        Data next = data;
        for (ResourceLocation power : MimicryService.memory(player).powers()) {
            Entry entry = next.entry(power);
            next = next.with(power, entry.withMastery(Math.max(entry.mastery(), threshold(own))));
        }
        store(player, new Data(next.sets(), next.recalled(), VERSION));
    }

    // ------------------------------------------------------------------
    // The set's own tree
    // ------------------------------------------------------------------

    /** A set's build, its highest level the Set Level now (saves from before keep their learned nodes and class). */
    public static SkillTreeData.Build build(ServerPlayer player, ResourceLocation power) {
        SkillTreeData.Build saved = data(player).entry(power).build();
        var cleaned = SkillCatalog.withoutSupersOnKeys(power.getPath(), SkillCatalog.withoutInnate(power.getPath(), SkillCatalog.withoutGone(power.getPath(), saved)));
        return new SkillTreeData.Build(level(player, power), cleaned.learned(), cleaned.slots(), 0);
    }

    static void save(ServerPlayer player, ResourceLocation power, SkillTreeData.Build build) {
        Data data = data(player);
        store(player, data.with(power, data.entry(power).withBuild(build)));
    }

    /**
     * The Build page's Learn on a set's page: its class (free, switched only after ten seconds out of combat) or a
     * skill paid from the set's own points. A set never takes a capstone. An active skill goes on the first empty key
     * of Mimicry's own, where it works while this set is channeled.
     */
    public static boolean purchase(ServerPlayer player, ResourceLocation power, String nodeId) {
        if (!editable(player, power) || !com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(player)) return false;
        var node = SkillCatalog.find(power.getPath(), nodeId).orElse(null);
        if (node == null || node.innate()) return false;
        SkillTreeData.Build build = build(player, power);
        int level = level(player, power);
        Component set = MimicryService.name(power);
        Set<String> learned = new HashSet<>(build.learned());
        if (node.style()) {
            if (learned.contains(node.id()) || !node.opens(level)) return false;
            var current = SkillCatalog.chosenStyle(power.getPath(), build).orElse(null);
            if (current != null && player.getData(ModDataAttachments.PLAYER_COMBAT).wasDamagedWithin(player.level().getGameTime(), 200)) {
                player.sendSystemMessage(Component.literal("You can change a set's class only after ten seconds out of combat."));
                return false;
            }
            if (current != null) learned.remove(current.id());
            learned.add(node.id());
            save(player, power, new SkillTreeData.Build(build.highestLevel(), learned, build.slots(), 0));
            String role = node.role().substring(0, 1).toUpperCase() + node.role().substring(1);
            player.sendSystemMessage(Component.translatable("mimicry.heroesevolved.set_class", set, role,
                    com.jayptucker.heroesevolved.combat.SuperMeter.UNLOCK));
            com.jayptucker.heroesevolved.combat.SuperMeter.sync(player, true);
            return true;
        }
        if (!SkillCatalog.classChosen(power.getPath(), learned)) {
            player.sendSystemMessage(Component.translatable("mimicry.heroesevolved.set_class_first", set));
            return false;
        }
        if (node.capstone()) {
            player.sendSystemMessage(Component.translatable("mimicry.heroesevolved.set_no_capstone", MOST_POINTS));
            return false;
        }
        if (learned.contains(node.id()) || !node.opens(level)
                || !SkillCatalog.reached(node, learned)
                || available(player, power) < node.cost()) return false;
        learned.add(node.id());
        save(player, power, new SkillTreeData.Build(build.highestLevel(), learned, build.slots(), 0));
        int key = node.active() ? com.jayptucker.heroesevolved.skills.SkillTreeService.placeOnFreeKey(player,
                com.jayptucker.heroesevolved.ability.registry.ModAbilities.MIMICRY_ID, node.id()) : 0;
        player.sendSystemMessage(!node.active() ? Component.translatable("mimicry.heroesevolved.set_learned", node.name(), set)
                : key > 0 ? Component.translatable("mimicry.heroesevolved.set_learned_key", node.name(), set, key)
                : Component.translatable("mimicry.heroesevolved.set_learned_nokey", node.name(), set));
        return true;
    }

    /**
     * A set's RESPEC: its skills come off and their points come back, and they leave Mimicry's keys; its class stays
     * unless {@code keepClass} is false. No checks: callers decide who may. Returns whether anything changed.
     */
    public static boolean respec(ServerPlayer player, ResourceLocation power, boolean keepClass) {
        Data data = data(player);
        if (data.find(power).isEmpty()) return false;
        SkillTreeData.Build build = data.entry(power).build();
        Set<String> kept = keepClass ? SkillCatalog.chosenStyle(power.getPath(), build).map(n -> Set.of(n.id())).orElse(Set.of()) : Set.of();
        Set<String> gone = new HashSet<>(build.learned());
        gone.removeAll(kept);
        save(player, power, new SkillTreeData.Build(build.highestLevel(), kept, Map.of(), 0));
        if (MimicryService.isMimic(player))
            com.jayptucker.heroesevolved.skills.SkillTreeService.unplace(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.MIMICRY_ID, gone);
        if (!keepClass) com.jayptucker.heroesevolved.combat.SuperMeter.sync(player, true);
        MimicryService.sync(player);
        return true;
    }

    /** Whether this empath has a set of {@code power} to build: one they carry now. */
    public static boolean editable(ServerPlayer player, ResourceLocation power) {
        return MimicryService.isMimic(player) && MimicryService.memory(player).powers().contains(power);
    }

    /**
     * Whether the channeled set has skill {@code id}: learned in its tree, or innate to its power once its Set Level
     * reaches it. The second half of {@code SkillTreeService.has}, so a copied passive that asks only that works.
     */
    public static boolean has(ServerPlayer player, String id) {
        if (!MimicryService.isMimic(player)) return false;
        ResourceLocation power = MimicryService.memory(player).current();
        if (power == null) return false;
        var node = SkillCatalog.find(power.getPath(), id).orElse(null);
        if (node == null) return false;
        if (node.innate()) return node.opens(level(player, power));
        return data(player).entry(power).build().learned().contains(id);
    }

    /** The channeled set's class node, if it has chosen one. */
    public static Optional<SkillCatalog.Node> channeledClass(ServerPlayer player) {
        if (!MimicryService.isMimic(player)) return Optional.empty();
        ResourceLocation power = MimicryService.memory(player).current();
        return power == null ? Optional.empty() : SkillCatalog.chosenStyle(power.getPath(), build(player, power));
    }

    /**
     * The power whose Super the Super key casts: the channeled set's once it has a class and has reached Set Level
     * {@code SuperMeter.UNLOCK}; otherwise null (the empath's own).
     */
    public static ResourceLocation superHolder(ServerPlayer player) {
        if (!MimicryService.isMimic(player)) return null;
        ResourceLocation power = MimicryService.memory(player).current();
        if (power == null || channeledClass(player).isEmpty()) return null;
        return level(player, power) >= com.jayptucker.heroesevolved.combat.SuperMeter.UNLOCK ? power : null;
    }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    /** Sets a copied power's Set Level exactly (the admin console and {@code /heroesevolved mimic set level}). */
    public static void setLevel(ServerPlayer player, ResourceLocation power, int level) {
        Data data = data(player);
        store(player, data.with(power, data.entry(power).withMastery(threshold(Math.clamp(level, 1, PowerLevels.MAX)))));
        MimicryService.sync(player);
    }

    /** Takes a set back to Set Level 1 with an empty tree and no class. Returns whether there was anything to reset. */
    public static boolean reset(ServerPlayer player, ResourceLocation power) {
        Data data = data(player);
        if (data.find(power).isEmpty()) return false;
        respec(player, power, false);
        store(player, data(player).with(power, Entry.fresh()));
        MimicryService.sync(player);
        return true;
    }

    /** Refunds a set's skills and class, keeping its Set Level. */
    public static boolean resetTree(ServerPlayer player, ResourceLocation power) { return respec(player, power, false); }

    /** Every power with a set, carried or not, that is still a power. */
    public static List<ResourceLocation> known(ServerPlayer player) {
        return data(player).powers().stream().filter(AbilityRegistry.ABILITIES::containsKey).toList();
    }

    /** Powers levelled far enough to be recalled without their owner (Level 15): Set Level 6 and up, not carried. */
    public static List<ResourceLocation> recallable(ServerPlayer player) {
        int own = PlayerProgressionService.getPowerLevel(player);
        Set<ResourceLocation> carried = new HashSet<>(MimicryService.memory(player).powers());
        return known(player).stream().filter(p -> !carried.contains(p)
                && levelFor(data(player).entry(p).mastery(), own) >= RECALLABLE).toList();
    }

    /** Whether today's recall is still to use. */
    public static boolean canRecallToday(ServerPlayer player) {
        return data(player).recalled() < day(player);
    }

    static void recalledToday(ServerPlayer player) {
        Data data = data(player);
        store(player, new Data(data.sets(), day(player), data.version()));
    }

    private static long day(ServerPlayer player) { return player.serverLevel().getDayTime() / 24000L; }

    /** What the client is told about each set it carries (and what can be recalled). */
    public static Map<String, Entry> view(ServerPlayer player) {
        Map<String, Entry> view = new HashMap<>();
        for (ResourceLocation power : known(player)) view.put(power.getPath(), data(player).entry(power));
        return view;
    }
}
