package com.jayptucker.heroesevolved.data;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import com.jayptucker.heroesevolved.progression.PlayerProgressionData;
import com.jayptucker.heroesevolved.energy.PlayerEnergyData;
import com.jayptucker.heroesevolved.combat.PlayerCombatData;
import com.jayptucker.heroesevolved.cooldown.PlayerCooldownData;
import com.jayptucker.heroesevolved.flight.PlayerFlightData;
import com.mojang.serialization.Codec;

import java.util.function.Supplier;

public final class ModDataAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HeroesEvolved.MOD_ID);

    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.guidance.GuidanceData>> GUIDANCE =
            ATTACHMENTS.register("guidance", () -> AttachmentType.builder(com.jayptucker.heroesevolved.guidance.GuidanceData::empty)
                    .serialize(com.jayptucker.heroesevolved.guidance.GuidanceData.CODEC).copyOnDeath().build());

    /** A chunk's memory of what players did to its blocks, for Read the Vibe (vibe/BlockMemory). Server only. */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.vibe.BlockMemory.Memory>> BLOCK_MEMORY =
            ATTACHMENTS.register("block_memory", () -> AttachmentType.builder(com.jayptucker.heroesevolved.vibe.BlockMemory.Memory::empty)
                    .serialize(com.jayptucker.heroesevolved.vibe.BlockMemory.Memory.CODEC, memory -> !memory.changes().isEmpty()).build());

    public static final Supplier<AttachmentType<PlayerAbilityData>> PLAYER_ABILITIES =
        ATTACHMENTS.register("player_abilities", () ->
            AttachmentType.<PlayerAbilityData>builder(PlayerAbilityData::empty)
                .serialize(PlayerAbilityData.CODEC)
                .copyOnDeath()
                .build()
        );

    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.time.SpaceTimeService.Anchors>> SPACE_TIME_ANCHOR =
            ATTACHMENTS.register("space_time_anchor", () -> AttachmentType.builder(com.jayptucker.heroesevolved.time.SpaceTimeService.Anchors::empty)
                    .serialize(com.jayptucker.heroesevolved.time.SpaceTimeService.Anchors.CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<Integer>> TEMPORAL_STORY =
            ATTACHMENTS.register("temporal_story", () -> AttachmentType.<Integer>builder(() -> 0).serialize(Codec.INT).copyOnDeath().build());

    /** Game time of the last forced blood draw from this player; protects Regeneration owners from repeated draws. */
    public static final Supplier<AttachmentType<Long>> LAST_FORCED_DRAW =
            ATTACHMENTS.register("last_forced_draw", () -> AttachmentType.<Long>builder(() -> Long.MIN_VALUE / 2).serialize(Codec.LONG).copyOnDeath().build());
    /** Empathic Mimicry's remembered powers. */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.mimicry.MimicryService.Memory>> MIMIC_MEMORY =
            ATTACHMENTS.register("mimic_memory", () -> AttachmentType.builder(com.jayptucker.heroesevolved.mimicry.MimicryService.Memory::empty)
                    .serialize(com.jayptucker.heroesevolved.mimicry.MimicryService.Memory.CODEC).copyOnDeath().build());
    /** Empathic Mimicry: each copied power's own Set Level, Mastery and tree (mimicry/MimicSets), kept for good. */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.mimicry.MimicSets.Data>> MIMIC_SETS =
            ATTACHMENTS.register("mimic_sets", () -> AttachmentType.builder(com.jayptucker.heroesevolved.mimicry.MimicSets.Data::empty)
                    .serialize(com.jayptucker.heroesevolved.mimicry.MimicSets.Data.CODEC).copyOnDeath().build());
    /** Set once a player has woken from (or been told about) the stasis bunker. */
    public static final Supplier<AttachmentType<Boolean>> BUNKER_AWOKEN =
            ATTACHMENTS.register("bunker_awoken", () -> AttachmentType.<Boolean>builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());
    /** Set when a power was awakened by the Formula rather than by nature. */
    public static final Supplier<AttachmentType<Boolean>> FORMULA_BORN =
            ATTACHMENTS.register("formula_born", () -> AttachmentType.<Boolean>builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());
    /** The Formula's doses in this body: awakenings (order and tolerance) and the last dose (the wait). */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.formula.FormulaHistory>> FORMULA_HISTORY =
            ATTACHMENTS.register("formula_history", () -> AttachmentType.builder(() -> com.jayptucker.heroesevolved.formula.FormulaHistory.NONE)
                    .serialize(com.jayptucker.heroesevolved.formula.FormulaHistory.CODEC).copyOnDeath().build());
    /** The Shanti strain in a body (formula/ShantiService): a player's survives death until it is cured. */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.formula.ShantiInfection>> SHANTI =
            ATTACHMENTS.register("shanti", () -> AttachmentType.builder(() -> com.jayptucker.heroesevolved.formula.ShantiInfection.NONE)
                    .serialize(com.jayptucker.heroesevolved.formula.ShantiInfection.CODEC).copyOnDeath().build());
    /** On a chunk: the blocks in it players put down, which villages leave alone (village/PlayerBuilt). */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.village.PlayerBuilt.Marks>> PLAYER_BUILT =
            ATTACHMENTS.register("player_built", () -> AttachmentType.builder(com.jayptucker.heroesevolved.village.PlayerBuilt.Marks::new)
                    .serialize(com.jayptucker.heroesevolved.village.PlayerBuilt.SERIALIZER).build());

    private ModDataAttachments() {

    }
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.progression.PowerJourney>> POWER_JOURNEY =
            ATTACHMENTS.register("power_journey", () -> AttachmentType
                    .builder(com.jayptucker.heroesevolved.progression.PowerJourney::empty)
                    .serialize(com.jayptucker.heroesevolved.progression.PowerJourney.CODEC).copyOnDeath().build());
    /** The Super meter, 0 to 100 (combat/SuperMeter): kept through death and logout. */
    public static final Supplier<AttachmentType<Float>> SUPER_METER =
            ATTACHMENTS.register("super_meter", () -> AttachmentType.<Float>builder(() -> 0F).serialize(Codec.FLOAT).copyOnDeath().build());
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.skills.SkillTreeData>> SKILL_TREES =
            ATTACHMENTS.register("skill_trees", () -> AttachmentType
                    .builder(com.jayptucker.heroesevolved.skills.SkillTreeData::empty)
                    .serialize(com.jayptucker.heroesevolved.skills.SkillTreeData.CODEC).copyOnDeath().build());

    public static final Supplier<AttachmentType<java.util.List<com.jayptucker.heroesevolved.cryo.FrostRecovery>>> FROST_RECOVERY =
            ATTACHMENTS.register("frost_recovery", () -> AttachmentType
                    .<java.util.List<com.jayptucker.heroesevolved.cryo.FrostRecovery>>builder(() -> java.util.List.of())
                    .serialize(com.jayptucker.heroesevolved.cryo.FrostRecovery.CODEC.listOf()).build());

    public static final Supplier<AttachmentType<PlayerProgressionData>> PLAYER_PROGRESSION =
        ATTACHMENTS.register("player_progression", () ->
            AttachmentType.<PlayerProgressionData>builder(PlayerProgressionData::empty)
                .serialize(PlayerProgressionData.CODEC)
                .copyOnDeath()
                .build()
    );
    
    public static final Supplier<AttachmentType<PlayerEnergyData>> PLAYER_ENERGY =
        ATTACHMENTS.register("player_energy", () ->
            AttachmentType.<PlayerEnergyData>builder(PlayerEnergyData::initial)
                .serialize(PlayerEnergyData.CODEC)
                .copyOnDeath()
                .build()
    );

    /** How often this player has beaten each boss (combat/BossRematch): each win makes the next fight harder. */
    public static final Supplier<AttachmentType<java.util.Map<String, Integer>>> BOSS_WINS =
        ATTACHMENTS.register("boss_wins", () -> AttachmentType.<java.util.Map<String, Integer>>builder(() -> java.util.Map.of())
                .serialize(Codec.unboundedMap(Codec.STRING, Codec.INT)).copyOnDeath().build());

    public static final Supplier<AttachmentType<Boolean>> PLAYER_GOD_MODE =
        ATTACHMENTS.register("player_god_mode", () -> AttachmentType.<Boolean>builder(() -> false)
                .serialize(Codec.BOOL).copyOnDeath().build());

    // Operator-controlled test state, saved with the player between relogs and kept through death, as god mode is
    // (it once switched itself off at the first death, December 2026).
    public static final Supplier<AttachmentType<Boolean>> PLAYER_UNLIMITED_ENERGY =
        ATTACHMENTS.register("player_unlimited_energy", () ->
            AttachmentType.<Boolean>builder(() -> false)
                .serialize(Codec.BOOL)
                .copyOnDeath()
                .build()
        );

    // Stores the last Eclipse that gave this player an ability-roll attempt.
    // It prevents reconnecting players from rerolling during the same event.
    // How many of the Telepathy storyline's memories this player has heard.
    public static final Supplier<AttachmentType<Integer>> PLAYER_STORY_PROGRESS =
        ATTACHMENTS.register("player_story_progress", () ->
            AttachmentType.<Integer>builder(() -> 0)
                .serialize(Codec.INT)
                .copyOnDeath()
                .build()
        );

    // Whether this player has stood in the future city of the time vision,
    // as the time traveller or as someone pulled along with them.
    public static final Supplier<AttachmentType<Boolean>> PLAYER_SEEN_FUTURE_CITY =
        ATTACHMENTS.register("player_seen_future_city", () ->
            AttachmentType.<Boolean>builder(() -> false)
                .serialize(Codec.BOOL)
                .copyOnDeath()
                .build()
        );

    public static final Supplier<AttachmentType<Long>> PLAYER_LAST_ECLIPSE_ROLL =
        ATTACHMENTS.register("player_last_eclipse_roll", () ->
            AttachmentType.<Long>builder(() -> -1L)
                .serialize(Codec.LONG)
                .copyOnDeath()
                .build()
        );

    public static final Supplier<AttachmentType<Integer>> PLAYER_RADIATION_STRESS =
        ATTACHMENTS.register("player_radiation_stress", () -> AttachmentType.<Integer>builder(() -> 0)
                .serialize(Codec.intRange(0, 100)).build());

    public static final Supplier<AttachmentType<PlayerCooldownData>> PLAYER_COOLDOWNS =
        ATTACHMENTS.register("player_cooldowns", () ->
            AttachmentType.<PlayerCooldownData>builder(
                    PlayerCooldownData::empty
                )
                .serialize(PlayerCooldownData.CODEC)
                .copyOnDeath()
                .build()
    );

    public static final Supplier<AttachmentType<PlayerCombatData>> PLAYER_COMBAT =
        ATTACHMENTS.register("player_combat", () ->
            AttachmentType.builder(PlayerCombatData::empty)
                .build()
    );

    public static final Supplier<AttachmentType<PlayerFlightData>> PLAYER_FLIGHT =
        ATTACHMENTS.register("player_flight", () ->
                AttachmentType.builder(PlayerFlightData::empty)
                        .build()
    );

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }

    public static final Supplier<AttachmentType<Boolean>> TIME_INTRO_SEEN =
            ATTACHMENTS.register("time_intro_seen", () -> AttachmentType
                    .<Boolean>builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());

    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.intro.PowerIntroHistory>> POWER_INTRO_HISTORY =
            ATTACHMENTS.register("power_intro_history", () -> AttachmentType
                    .builder(com.jayptucker.heroesevolved.intro.PowerIntroHistory::empty)
                    .serialize(com.jayptucker.heroesevolved.intro.PowerIntroHistory.CODEC).copyOnDeath().build());

    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.time.intro.TimeIntroVisit>>
            TIME_INTRO_VISIT = ATTACHMENTS.register("time_intro_visit", () -> AttachmentType
                    .builder(com.jayptucker.heroesevolved.time.intro.TimeIntroVisit::empty)
                    .serialize(com.jayptucker.heroesevolved.time.intro.TimeIntroVisit.CODEC)
                    .copyOnDeath().build());

    /** Where a traveller into the past goes home to ({@code time/wayback/WayBack}); saved before crossing. */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.time.intro.TimeIntroVisit>>
            WAY_BACK_VISIT = ATTACHMENTS.register("way_back_visit", () -> AttachmentType
                    .builder(com.jayptucker.heroesevolved.time.intro.TimeIntroVisit::empty)
                    .serialize(com.jayptucker.heroesevolved.time.intro.TimeIntroVisit.CODEC)
                    .copyOnDeath().build());

    /** The first volume's chapter titles they have been shown ({@code cutscene/ChapterTitles}): each plays once for each player. */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.intro.PowerIntroHistory>> CHAPTERS_SEEN =
            ATTACHMENTS.register("chapters_seen", () -> AttachmentType
                    .builder(com.jayptucker.heroesevolved.intro.PowerIntroHistory::empty)
                    .serialize(com.jayptucker.heroesevolved.intro.PowerIntroHistory.CODEC).copyOnDeath().build());

    /** Where someone the console is showing a cutscene goes back to ({@code cutscene/Cutscenes}); saved before they go. */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.time.intro.TimeIntroVisit>>
            CUTSCENE_VISIT = ATTACHMENTS.register("cutscene_visit", () -> AttachmentType
                    .builder(com.jayptucker.heroesevolved.time.intro.TimeIntroVisit::empty)
                    .serialize(com.jayptucker.heroesevolved.time.intro.TimeIntroVisit.CODEC)
                    .copyOnDeath().build());
    
    
    /** Lives lost in the Wither's fight and the End's finale, ever (combat/BossLives, Trello #257). */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.combat.BossLives.Lost>> BOSS_LIVES =
            ATTACHMENTS.register("boss_lives", () -> AttachmentType.builder(() -> com.jayptucker.heroesevolved.combat.BossLives.Lost.NONE)
                    .serialize(com.jayptucker.heroesevolved.combat.BossLives.Lost.CODEC).copyOnDeath().build());

    /** On a dead player's body: the mission they died in the middle of, so they keep what they carry (mission/KeptBelongings). Never on the body they wake in. */
    public static final Supplier<AttachmentType<String>> KEPT_BELONGINGS =
            ATTACHMENTS.register("kept_belongings", () -> AttachmentType.<String>builder(() -> "").serialize(Codec.STRING).build());

    /** The Journal's Objectives: what is done, what is claimed, what the tracker follows (Trello #295). Never wiped. */
    public static final Supplier<AttachmentType<com.jayptucker.heroesevolved.journal.Objectives.Progress>> OBJECTIVES =
            ATTACHMENTS.register("objectives", () -> AttachmentType.builder(() -> com.jayptucker.heroesevolved.journal.Objectives.Progress.EMPTY)
                    .serialize(com.jayptucker.heroesevolved.journal.Objectives.Progress.CODEC).copyOnDeath().build());
}
