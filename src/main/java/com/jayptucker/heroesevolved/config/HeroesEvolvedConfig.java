package com.jayptucker.heroesevolved.config;

import com.jayptucker.heroesevolved.data.EclipseCalendar;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class HeroesEvolvedConfig {
    public static final ModConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        COMMON = new Common(builder);
        COMMON_SPEC = builder.build();
    }

    private HeroesEvolvedConfig() {
    }

    private static ModConfigSpec.IntValue energy(
            ModConfigSpec.Builder builder,
            String action,
            int defaultCost
    ) {
        return builder
                .comment("Energy consumed by " + action + ".")
                .defineInRange(action + "EnergyCost", defaultCost, 0, 1_000);
    }

    private static ModConfigSpec.IntValue cooldown(
            ModConfigSpec.Builder builder,
            String action,
            int defaultTicks
    ) {
        return builder
                .comment("Cooldown in ticks after " + action + ".")
                .defineInRange(action + "CooldownTicks", defaultTicks, 0, 20 * 60 * 30);
    }

    public static final class Common {
        public final ModConfigSpec.BooleanValue sylarEnabled, sylarCanStealPowers;
        /** The switches of the old world's events (events/WorldEvent), and of the few that could run in the new world. Ask {@code WorldEvent.on}. */
        public final java.util.Map<com.jayptucker.heroesevolved.events.WorldEvent, ModConfigSpec.BooleanValue> oldWorldEvents, newWorldEvents;
        public final ModConfigSpec.BooleanValue bunkerEnabled, prologueEnabled;
        /** Write the FTB Quests chapter that mirrors the Journal's Objectives, when FTB Quests is installed (compat/ftbquests). */
        public final ModConfigSpec.BooleanValue ftbQuestsChapter;
        public final ModConfigSpec.IntValue prologueEveningSeconds, prologueRunSeconds, prologueReadySeconds;
        public final ModConfigSpec.IntValue sylarNoticePowerLevel, sylarDuelPowerLevel, sylarSightingsBeforeDuel, sylarFightMinutes;
        public final ModConfigSpec.IntValue sylarMinDaysBetweenSightings, sylarMaxDaysBetweenSightings, sylarDaysInCell, sylarRematchDays;
        public final ModConfigSpec.BooleanValue sylarVoiceMimicry;
        /** Sylar's visit to anyone climbing too fast (story/sylar/SylarDrain): the Level he takes them back to, and when. */
        public final ModConfigSpec.IntValue sylarDrainToLevel, sylarDrainMinMinutes, sylarDrainMaxMinutes, sylarDrainAloneBlocks;
        public final ModConfigSpec.IntValue maximumLevel;
        public final ModConfigSpec.LongValue baseMasteryPerLevel;
        public final ModConfigSpec.LongValue masteryIncreasePerLevel;
        /** Everyday Mastery counted in full each day, and what the rest of the day's counts for (MasteryService.everyday). */
        public final ModConfigSpec.LongValue fullMasteryEachDay;
        public final ModConfigSpec.IntValue percentPastDailyMastery;
        public final ModConfigSpec.IntValue activeMasteryIntervalTicks;
        public final ModConfigSpec.IntValue activeMasteryAmount;
        public final ModConfigSpec.IntValue mobKillMasteryPerTenHealth;
        public final ModConfigSpec.DoubleValue masteryPerEnergySpent;
        public final ModConfigSpec.IntValue mobKillWindowTicks;
        public final ModConfigSpec.IntValue mobKillFullRewardLimit;
        public final ModConfigSpec.IntValue mobKillMaximumRewardedKills;
        public final ModConfigSpec.BooleanValue mobLevelScaling;
        public final ModConfigSpec.DoubleValue mobLevelScalingStrength;
        /** What the fall into the new world burns (newworld/Burning). */
        public final ModConfigSpec.BooleanValue newWorldBurnsArmor;
        public final ModConfigSpec.IntValue newWorldArmorPercent;
        public final ModConfigSpec.IntValue newWorldArmorLeft;
        public final ModConfigSpec.IntValue newWorldAshPercent;
        public final ModConfigSpec.IntValue newWorldChestAshPercent;
        public final ModConfigSpec.IntValue newWorldStoryCallMinutes;
        /** Whether each of the story's cutscenes plays when the story comes to it (cutscene/CutsceneSettings). */
        public final java.util.Map<com.jayptucker.heroesevolved.cutscene.Cutscene, ModConfigSpec.BooleanValue> cutscenes =
                new java.util.EnumMap<>(com.jayptucker.heroesevolved.cutscene.Cutscene.class);
        public final ModConfigSpec.IntValue baseEnergy;
        public final ModConfigSpec.DoubleValue energyPerPowerLevel;
        public final ModConfigSpec.DoubleValue staminaRegenerationPerSecond;
        public final ModConfigSpec.DoubleValue staminaRegenerationPerPowerLevel;
        public final ModConfigSpec.DoubleValue staminaCalmRegenerationMultiplier;
        public final ModConfigSpec.IntValue staminaRecoveryDelayTicks;
        public final ModConfigSpec.DoubleValue staminaCostScale;
        public final ModConfigSpec.DoubleValue cooldownScale;
        public final ModConfigSpec.IntValue regenerationEnergyCost;
        public final ModConfigSpec.IntValue regenerationIntervalTicks;
        public final ModConfigSpec.IntValue regenerationDamageDelayTicks;
        public final ModConfigSpec.IntValue regenerationMendingEnergyCost;
        public final ModConfigSpec.IntValue regenerationMendingCooldownTicks;
        public final ModConfigSpec.IntValue regenerationBloodGiftEnergyCost;
        public final ModConfigSpec.IntValue regenerationBloodGiftCooldownTicks;
        public final ModConfigSpec.IntValue regenerationIndestructibleEnergyCost;
        public final ModConfigSpec.IntValue regenerationIndestructibleCooldownTicks;
        public final ModConfigSpec.IntValue regenerationResurrectionCooldownTicks;
        public final ModConfigSpec.IntValue flightGrabEnergyCost;
        public final ModConfigSpec.IntValue flightGrabCooldownTicks;

        // Controls how dangerous it is to use an ability without enough energy.
        public final ModConfigSpec.DoubleValue overexertionBaseDamage;
        public final ModConfigSpec.DoubleValue overexertionDamagePerMissingEnergy;
        public final ModConfigSpec.IntValue overexertionWeaknessDurationSeconds;
        public final ModConfigSpec.IntValue overexertionNauseaDurationSeconds;

        // Eclipse
        public final ModConfigSpec.IntValue eclipseIntervalDays;
        public final ModConfigSpec.IntValue eclipseRingEvery;
        public final ModConfigSpec.IntValue eclipseApproachTicks;
        public final ModConfigSpec.IntValue eclipseTotalityTicks;
        public final ModConfigSpec.IntValue eclipseDepartureTicks;
        public final ModConfigSpec.DoubleValue eclipseDormantAbilityChance;
        public final ModConfigSpec.DoubleValue villagerMeltdownChance;
        public final ModConfigSpec.DoubleValue giftedVillagerChance;
        public final ModConfigSpec.IntValue villagerMeltdownFuseTicks;

        // Villages: gifted mobs, renegades and distress calls
        public final ModConfigSpec.DoubleValue giftedEvilChance;
        public final ModConfigSpec.DoubleValue giftedPatrolLeaderChance;
        public final ModConfigSpec.DoubleValue giftedRaidChampionChance;
        public final ModConfigSpec.DoubleValue giftedWildChance;
        public final ModConfigSpec.DoubleValue witherTouchedChance;
        public final ModConfigSpec.IntValue villageIncidentMinutes;
        public final ModConfigSpec.IntValue travellerMinutes;
        public final ModConfigSpec.DoubleValue travellerChance;
        public final ModConfigSpec.DoubleValue villageIncidentChance;
        public final ModConfigSpec.IntValue villageIncidentRange;
        public final ModConfigSpec.IntValue distressRange;
        public final ModConfigSpec.IntValue radioChatterEveryMinutes;
        public final ModConfigSpec.IntValue renegadeKillSeconds;
        public final ModConfigSpec.DoubleValue overloadChance;
        public final ModConfigSpec.IntValue overloadTicks;
        public final ModConfigSpec.IntValue afkMinutes;
        public final ModConfigSpec.BooleanValue meteorShowers;
        public final ModConfigSpec.IntValue meteorSeconds;
        public final ModConfigSpec.DoubleValue meteorGreatChance;
        public final ModConfigSpec.DoubleValue meteorNightChance;
        public final ModConfigSpec.IntValue meteorGreatTicks;
        /** The solar flare's countdown, in Minecraft days (flare/SolarFlare). */
        public final ModConfigSpec.IntValue flareCountdownDays;
        public final ModConfigSpec.BooleanValue companyNotices;
        public final ModConfigSpec.DoubleValue companyAttentionScale;
        public final ModConfigSpec.IntValue vibeVisionMinutes;

        // Awakening
        public final ModConfigSpec.DoubleValue awakeningHealthThreshold;
        public final ModConfigSpec.IntValue awakeningCombatWindowSeconds;

        // Flight
        public final ModConfigSpec.IntValue flightLaunchEnergyCost;
        public final ModConfigSpec.IntValue flightLaunchCooldownTicks;
        public final ModConfigSpec.IntValue flightLaunchAscentDurationSeconds;
        public final ModConfigSpec.DoubleValue flightAscentSpeed;
        public final ModConfigSpec.DoubleValue flightForwardSpeed;
        public final ModConfigSpec.DoubleValue flightCruiseSpeed;
        public final ModConfigSpec.IntValue flightEnergyDrainPerSecond;
        public final ModConfigSpec.IntValue flightBoostEnergyDrainPerSecond;
        public final ModConfigSpec.IntValue flightSafeLandingSeconds;
        public final ModConfigSpec.IntValue flightTrailIntervalTicks;
        public final ModConfigSpec.IntValue flightCycloneEnergyCost;
        public final ModConfigSpec.IntValue flightCycloneCooldownTicks;
        public final ModConfigSpec.IntValue flightCycloneDurationSeconds;
        public final ModConfigSpec.DoubleValue flightCycloneRadius;
        public final ModConfigSpec.DoubleValue flightCycloneOrbitRadius;
        public final ModConfigSpec.DoubleValue flightCycloneOrbitSpeed;
        public final ModConfigSpec.DoubleValue flightCycloneLaunchSpeed;

        // Time Manipulation
        public final ModConfigSpec.IntValue timeBlinkEnergyCost;
        public final ModConfigSpec.IntValue timeBlinkLevelOneCooldownTicks;
        public final ModConfigSpec.IntValue timeBlinkLevelTwoCooldownTicks;
        public final ModConfigSpec.IntValue timeBlinkLevelThreeCooldownTicks;
        public final ModConfigSpec.IntValue timeBlinkLevelFourCooldownTicks;
        public final ModConfigSpec.IntValue timeBlinkLevelFiveCooldownTicks;
        public final ModConfigSpec.IntValue timeBlinkLevelOneDistance;
        public final ModConfigSpec.IntValue timeBlinkLevelTwoDistance;
        public final ModConfigSpec.IntValue timeBlinkLevelThreeDistance;
        public final ModConfigSpec.IntValue timeBlinkLevelFourDistance;
        public final ModConfigSpec.IntValue timeBlinkLevelFiveDistance;
        public final ModConfigSpec.IntValue timeStopLevelThreeEnergyCost;
        public final ModConfigSpec.IntValue timeStopLevelFourEnergyCost;
        public final ModConfigSpec.IntValue timeStopLevelFiveEnergyCost;
        public final ModConfigSpec.IntValue timeStopLevelThreeCooldownTicks;
        public final ModConfigSpec.IntValue timeStopLevelFourCooldownTicks;
        public final ModConfigSpec.IntValue timeStopLevelFiveCooldownTicks;
        public final ModConfigSpec.IntValue timeStopLevelThreeDurationSeconds;
        public final ModConfigSpec.IntValue timeStopLevelFourDurationSeconds;
        public final ModConfigSpec.IntValue timeStopLevelFiveDurationSeconds;
        public final ModConfigSpec.IntValue timeSecondSelfEnergyCost;
        public final ModConfigSpec.IntValue timeSecondSelfCooldownTicks;
        public final ModConfigSpec.IntValue timeSecondSelfSeconds;
        public final ModConfigSpec.IntValue timeSlowEnergyCost;
        public final ModConfigSpec.IntValue timeSlowCooldownTicks;
        public final ModConfigSpec.IntValue timeSlowDurationSeconds;
        public final ModConfigSpec.EnumValue<com.jayptucker.heroesevolved.time.TimeFlow.Reach> timeFieldReach;
        public final ModConfigSpec.DoubleValue timeFieldRadius;
        public final ModConfigSpec.DoubleValue timeFieldPerceptionRadius;
        public final ModConfigSpec.EnumValue<com.jayptucker.heroesevolved.time.TimeFlow.Catches> timeFieldsCatchPlayers;
        public final ModConfigSpec.IntValue quakeShockwaveEnergyCost;
        public final ModConfigSpec.IntValue quakeShockwaveCooldownTicks;
        public final ModConfigSpec.IntValue quakeSlamEnergyCost;
        public final ModConfigSpec.IntValue quakeSlamCooldownTicks;
        public final ModConfigSpec.IntValue quakeTremorSenseEnergyCost;
        public final ModConfigSpec.IntValue quakeTremorSenseCooldownTicks;
        public final ModConfigSpec.IntValue quakeEarthquakeEnergyCost;
        public final ModConfigSpec.IntValue quakeEarthquakeCooldownTicks;
        public final ModConfigSpec.IntValue quakeEarthquakeDurationSeconds;
        public final ModConfigSpec.DoubleValue quakeEarthquakeRadius;
        public final ModConfigSpec.BooleanValue quakeShattersFragileBlocks;
        public final ModConfigSpec.BooleanValue quakeBreaksBlocks;
        public final ModConfigSpec.BooleanValue trueBlueBreaksBlocks;
        public final ModConfigSpec.IntValue quakeBlastEnergyCost;
        public final ModConfigSpec.IntValue quakeBlastDrainPerSecond;
        public final ModConfigSpec.IntValue quakeBlastCooldownTicks;
        public final ModConfigSpec.IntValue flightDiveEnergyCost;
        public final ModConfigSpec.IntValue flightDiveCooldownTicks;
        /** Rewind is a once-in-a-while power: a full tank of stamina and a long recovery, shorter at Level 5. */
        public final ModConfigSpec.IntValue timeRewindEnergyCost;
        public final ModConfigSpec.IntValue timeRewindCooldownLevel4Seconds, timeRewindCooldownLevel5Seconds;
        public final ModConfigSpec.IntValue regenerationAuraEnergyCost;
        public final ModConfigSpec.IntValue regenerationAuraCooldownTicks;
        public final ModConfigSpec.IntValue electroBallEnergyCost;
        public final ModConfigSpec.IntValue electroBallCooldownTicks;
        public final ModConfigSpec.IntValue telekinesisDisarmEnergyCost;
        public final ModConfigSpec.IntValue telekinesisDisarmCooldownTicks;
        public final ModConfigSpec.IntValue telepathyReadEnergyCost;
        public final ModConfigSpec.IntValue telepathyReadCooldownTicks;
        public final ModConfigSpec.IntValue telepathySuggestionEnergyCost;
        public final ModConfigSpec.IntValue telepathySuggestionCooldownTicks;
        public final ModConfigSpec.IntValue telepathyLinkEnergyCost;
        public final ModConfigSpec.IntValue telepathyLinkCooldownTicks;
        public final ModConfigSpec.IntValue telepathyPuppetEnergyCost;
        public final ModConfigSpec.IntValue telepathyPuppetCooldownTicks;
        public final ModConfigSpec.IntValue telepathyNightmareEnergyCost;
        public final ModConfigSpec.IntValue telepathyNightmareCooldownTicks;
        public final ModConfigSpec.BooleanValue telepathyHearsVoices, telepathyHearsGroups;
        public final ModConfigSpec.BooleanValue shapeshiftChatImpersonation;
        public final ModConfigSpec.IntValue cryoBoltEnergyCost;
        public final ModConfigSpec.IntValue cryoBoltCooldownTicks;
        public final ModConfigSpec.IntValue cryoFreezeEnergyCost;
        public final ModConfigSpec.IntValue cryoFreezeCooldownTicks;
        public final ModConfigSpec.IntValue cryoWallEnergyCost;
        public final ModConfigSpec.IntValue cryoWallCooldownTicks;
        public final ModConfigSpec.IntValue cryoSpikesEnergyCost;
        public final ModConfigSpec.IntValue cryoSpikesCooldownTicks;
        public final ModConfigSpec.IntValue cryoBlizzardEnergyCost;
        public final ModConfigSpec.IntValue cryoBlizzardCooldownTicks;
        public final ModConfigSpec.IntValue radiationTouchEnergyCost;
        public final ModConfigSpec.IntValue radiationTouchCooldownTicks;
        public final ModConfigSpec.IntValue radiationPulseEnergyCost;
        public final ModConfigSpec.IntValue radiationPulseCooldownTicks;
        public final ModConfigSpec.IntValue radiationEmpEnergyCost;
        public final ModConfigSpec.IntValue radiationEmpCooldownTicks;
        public final ModConfigSpec.IntValue radiationBeamEnergyCost;
        public final ModConfigSpec.IntValue radiationBeamCooldownTicks;
        public final ModConfigSpec.IntValue radiationDetonationEnergyCost;
        public final ModConfigSpec.IntValue radiationDetonationCooldownTicks;
        // Hazards: meltdowns, friction and the suits that keep them off
        public final ModConfigSpec.BooleanValue meltdownHazards;
        public final ModConfigSpec.BooleanValue frictionBurns;
        public final ModConfigSpec.IntValue electroChainEnergyCost;
        public final ModConfigSpec.IntValue electroChainCooldownTicks;
        public final ModConfigSpec.IntValue electroThunderstrikeEnergyCost;
        public final ModConfigSpec.IntValue electroThunderstrikeCooldownTicks;
        public final ModConfigSpec.IntValue electroRideEnergyCost;
        public final ModConfigSpec.IntValue electroRideCooldownTicks;
        public final ModConfigSpec.IntValue electroStormEnergyCost;
        public final ModConfigSpec.IntValue electroStormCooldownTicks;
        public final ModConfigSpec.IntValue electroStrikeEnergyCost, electroClapEnergyCost, electroDodgeEnergyCost, electroDodgeCooldownTicks;
        public final ModConfigSpec.IntValue hydroWhipEnergyCost, hydroWhipCooldownTicks, hydroWaveEnergyCost, hydroWaveCooldownTicks,
                hydroOctopusEnergyCost, hydroOctopusCooldownTicks, hydroRiderEnergyCost, hydroRiderCooldownTicks,
                hydroMaelstromEnergyCost, hydroMaelstromCooldownTicks;
        public final ModConfigSpec.IntValue hydroStrikeEnergyCost, hydroFlourishEnergyCost, hydroDodgeEnergyCost, hydroDodgeCooldownTicks;
        public final ModConfigSpec.IntValue ampSuperchargeEnergyCost, ampSuperchargeCooldownTicks, ampLightningEnergyCost,
                ampLightningCooldownTicks, ampShockEnergyCost, ampShockCooldownTicks, ampJumpstartEnergyCost,
                ampJumpstartCooldownTicks, ampThousandEnergyCost, ampThousandCooldownTicks;
        public final ModConfigSpec.IntValue styleStrikeEnergyCost, styleFlourishEnergyCost, styleDodgeEnergyCost, styleDodgeCooldownTicks;
        public final ModConfigSpec.BooleanValue pyroWorldFire;
        public final ModConfigSpec.BooleanValue gridAffectMachines, gridAffectCreate, gridAffectCarriedItems;
        public final ModConfigSpec.IntValue gridMaxDrainPerMachine, gridLightningCharge;
        public final ModConfigSpec.BooleanValue formulaAllowForcedDraws;
        public final ModConfigSpec.IntValue formulaForcedDrawCooldownSeconds;
        public final ModConfigSpec.DoubleValue formulaDonatedSuccess, formulaForcedSuccess;
        public final ModConfigSpec.BooleanValue formulaSharedPowers;
        public final ModConfigSpec.DoubleValue formulaSharedChance, formulaTolerance, formulaMinimumChance, formulaDoseWaitDays,
                formulaHealerRestDays;
        public final ModConfigSpec.IntValue formulaHealerPrice;
        public final ModConfigSpec.BooleanValue shantiEnabled, shantiTakesPowers;
        public final ModConfigSpec.DoubleValue shantiStrainMinutes, shantiSilenceMinutes, shantiLossMinutes, shantiCarrierMinutes,
                shantiSpreadChance, shantiImmunityDays;
        public final ModConfigSpec.IntValue pyroFlareEnergyCost;
        public final ModConfigSpec.IntValue pyroFlareCooldownTicks;
        public final ModConfigSpec.IntValue pyroPalmEnergyCost;
        public final ModConfigSpec.IntValue pyroPalmCooldownTicks;
        public final ModConfigSpec.IntValue pyroRingEnergyCost;
        public final ModConfigSpec.IntValue pyroRingCooldownTicks;
        public final ModConfigSpec.IntValue pyroBackdraftEnergyCost;
        public final ModConfigSpec.IntValue pyroBackdraftCooldownTicks;
        public final ModConfigSpec.IntValue pyroInfernoEnergyCost;
        public final ModConfigSpec.IntValue pyroInfernoCooldownTicks;
        public final ModConfigSpec.IntValue pyroStrikeEnergyCost, pyroKickEnergyCost, pyroDodgeEnergyCost, pyroDodgeCooldownTicks;
        public final ModConfigSpec.IntValue telekinesisPushEnergyCost;
        public final ModConfigSpec.IntValue telekinesisPushCooldownTicks;
        public final ModConfigSpec.IntValue telekinesisGripEnergyCost;
        public final ModConfigSpec.IntValue telekinesisGripCooldownTicks;
        public final ModConfigSpec.IntValue telekinesisBulletStopEnergyCost;
        public final ModConfigSpec.IntValue telekinesisBulletStopCooldownTicks;
        public final ModConfigSpec.IntValue telekinesisStormEnergyCost;
        public final ModConfigSpec.IntValue duplicationMostBodies;
        public final ModConfigSpec.IntValue telekinesisStormCooldownTicks;

        private Common(ModConfigSpec.Builder builder) {
            builder.push("bunker");
            bunkerEnabled = builder.comment("New players wake sealed in a Cryochamber in the stasis bunker under world spawn.",
                            "The bunker is built once, the first time a player joins.")
                    .define("enabled", true);
            prologueEnabled = builder.comment("Before waking in the bunker, new players live the Last Day: they wake in their apartment in Odessa,",
                            "run for the Primatech safe house when the light appears, and are sealed in their pods. Needs the bunker.")
                    .define("prologue", true);
            prologueReadySeconds = builder.comment("How long the ready players in the lobby wait for the rest before they're offered to go on without them.",
                            "Nothing starts on its own: everyone must say they're ready, or the ready ones choose to go.")
                    .defineInRange("prologueReadySeconds", 120, 5, 600);
            prologueEveningSeconds = builder.comment("How long players explore Odessa's ordinary evening before the light appears.")
                    .defineInRange("prologueEveningSeconds", 180, 10, 1800);
            prologueRunSeconds = builder.comment("How long players have to reach the safe house once the light appears, before Company agents dart them.",
                            "Never shorter than the fight, the wave and a minute and ten seconds after it (about 129 seconds).")
                    .defineInRange("prologueRunSeconds", 150, 20, 600);
            builder.pop();
            builder.push("events");
            afkMinutes = builder.comment("A player who has not moved, looked round, clicked or typed for this many minutes is away from the keys:",
                            "no story or world event starts for them (Sylar, the Company, village calls, storms, meteors, travellers,",
                            "renegades, visions, paintings). Events already under way carry on. 0 turns the check off.")
                    .defineInRange("afkMinutes", 5, 0, 120);
            oldWorldEvents = new java.util.EnumMap<>(com.jayptucker.heroesevolved.events.WorldEvent.class);
            newWorldEvents = new java.util.EnumMap<>(com.jayptucker.heroesevolved.events.WorldEvent.class);
            builder.comment("Which of the old world's events may start by themselves there (the admin console's Events: old world).",
                    "Three have their switch elsewhere: Starfall (meteors.showers), the Company (company.notices) and Sylar (sylar.enabled).").push("oldWorld");
            for (var event : com.jayptucker.heroesevolved.events.WorldEvent.values())
                if (event.needsOldSwitch()) oldWorldEvents.put(event, builder.comment(event.title + ": " + event.what + ".").define(event.id, true));
            builder.pop();
            builder.comment("The same events in the new world (2.0), where all but its own Eclipse are off, and its own two, which are on",
                    "(the Endborn's nights and fallen light). Only these could happen there at all. Starfall, the Company, Sylar and the rest never do.").push("newWorld");
            for (var event : com.jayptucker.heroesevolved.events.WorldEvent.values())
                if (event.reachesNewWorld) newWorldEvents.put(event, builder.comment(event.title + ": " + event.what + ".").define(event.id, event.onInNewWorld()));
            builder.pop();
            builder.pop();
            builder.push("compat");
            ftbQuestsChapter = builder.comment("With FTB Quests installed, write a Heroes Evolved chapter (a quest for each of the Journal's Objectives)",
                            "to config/ftbquests/quests/chapters/heroes_evolved.snbt when the server starts, if that file is missing.",
                            "Its rewards are the Journal's own, so a reward claimed in one is not paid again in the other.",
                            "Delete the file to have it written fresh; turn this off to keep your pack's quests as they are.")
                    .define("ftbQuestsChapter", true);
            builder.pop();
            builder.push("sylar");
            sylarEnabled = builder.comment("Sylar's story: waking in Level 5, watching (sightings), the duel on open ground, and the",
                    "re-fight in his Collection. Off: he does nothing at all, wherever his story stands (a sighting or a duel under way",
                    "ends, with nobody hurt); turned back on, he picks up where he was.").define("enabled", true);
            sylarCanStealPowers = builder.comment("Let his Appraisal (in a Collection re-fight) put a player's power in one of his cases until the case",
                    "breaks or the fight ends.").define("canStealPowers", true);
            sylarNoticePowerLevel = builder.comment("The Power Level at which he notices a player: he wakes in Level 5 (or, already out,",
                    "puts them on his list), and from then on they may see him.").defineInRange("noticePowerLevel", 4, 1, 20);
            sylarDuelPowerLevel = builder.comment("The Power Level a player must reach before he fights them (after their sightings).",
                    "Between noticePowerLevel and this, his sightings grow bolder at even steps.").defineInRange("duelPowerLevel", 12, 1, 20);
            sylarSightingsBeforeDuel = builder.comment("How many times a player sees him before he fights them.")
                    .defineInRange("sightingsBeforeDuel", 8, 1, 30);
            sylarMinDaysBetweenSightings = builder.comment("The fewest Minecraft days (20 minutes of play each) between two sightings of one player.")
                    .defineInRange("minDaysBetweenSightings", 3, 1, 60);
            sylarMaxDaysBetweenSightings = builder.comment("The most Minecraft days between two sightings of one player (a quiet moment permitting).")
                    .defineInRange("maxDaysBetweenSightings", 5, 1, 60);
            sylarDaysInCell = builder.comment("How many Minecraft days after waking he stays in his cell if nobody visits him.")
                    .defineInRange("daysInCell", 3, 0, 60);
            sylarRematchDays = builder.comment("How many Minecraft days after a lost duel he comes back for another.")
                    .defineInRange("rematchDays", 2, 1, 60);
            sylarVoiceMimicry = builder.comment("Let him speak in a friend's real voice through Simple Voice Chat while he wears their face.",
                    "Also needs the friend's own consent (their client setting 'Let Sylar copy my voice', off by default). Clips of",
                    "consenting players' last words are kept in memory only, never written anywhere, and played to one listener.")
                    .define("voiceMimicry", false);
            sylarFightMinutes = builder.comment("How long a re-fight in the Collection may run before he closes up.")
                    .defineInRange("fightMinutes", 10, 2, 60);
            sylarDrainToLevel = builder.comment("Too fast: once a player's Power Level passes this, he finds them alone one day, holds them by the",
                    "throat and drains them back down to it. Once per player. 0: he never does.")
                    .defineInRange("drainToLevel", 6, 0, 19);
            sylarDrainMinMinutes = builder.comment("The fewest minutes of active play after a player first passes drainToLevel before he comes for them.")
                    .defineInRange("drainMinMinutes", 60, 0, 6000);
            sylarDrainMaxMinutes = builder.comment("The most minutes of active play before he comes (when they are next alone).")
                    .defineInRange("drainMaxMinutes", 150, 0, 6000);
            sylarDrainAloneBlocks = builder.comment("He comes only when no other player is within this many blocks.")
                    .defineInRange("drainAloneBlocks", 64, 0, 512);
            builder.pop();
            builder.push("progression");

            maximumLevel = builder
                    .comment("The highest character level a player can reach.")
                    .defineInRange("maximumLevel", 5, 1, 1_000);

            // Key names change whenever the curve does (the energy-based rebalance, then December 2026's slower
            // levels, twice, two and a half and three times the old curve (Trello #245), then a curve that climbs
            // steeper to the top), so existing config files pick up the new defaults instead of an old curve. Saved
            // Mastery from before is moved to the same level on the new curve (PowerLevels.fromCurve).
            baseMasteryPerLevel = builder
                    .comment("Mastery required to reach power tier 2 (Power Level 3). "
                            + "With the defaults the curve is 3000 / 11000 / 24000 / 42000 "
                            + "total for tiers 2-5 (Power Levels 3/6/10/15), then 5400 a level to 19. Progress combines active time, exploration and encounters.")
                    .defineInRange(
                            "masteryNeededForTierTwo",
                            3000L,
                            1L,
                            Long.MAX_VALUE
                    );

            masteryIncreasePerLevel = builder
                    .comment("How much more each later tier costs than the one before it (tier 3 costs tier 2's Mastery plus this).")
                    .defineInRange(
                            "masteryMoreEachTier",
                            5000L,
                            0L,
                            Long.MAX_VALUE
                    );

            fullMasteryEachDay = builder
                    .comment("Everyday Mastery (active play, exploring, practice, ordinary defeats, rescues) counted in full each day,",
                            "by the server's clock. Past it, the rest of the day counts percentPastDailyMastery percent. Bosses, ended village",
                            "troubles, meteors and story notes always count in full. 0: no daily limit.")
                    .defineInRange("fullMasteryEachDay", 2000L, 0L, Long.MAX_VALUE);

            percentPastDailyMastery = builder
                    .comment("What everyday Mastery counts for, in percent, once a day's fullMasteryEachDay has been earned.")
                    .defineInRange("percentPastDailyMastery", 50, 0, 100);

            masteryPerEnergySpent = builder
                    .comment("Mastery earned per point of energy spent on powers. Using a power "
                            + "on something (hitting and defeating enemies, saving allies, finding "
                            + "story notes) earns more. Spending and hits share a persistent limit of 6 practice Mastery per active minute.")
                    .defineInRange("powerUseMasteryPerEnergy", 0.5D, 0.0D, 100.0D);

            activeMasteryIntervalTicks = builder
                    .comment("Ticks of active, non-AFK play required for an active-time Mastery award.")
                    .defineInRange("activeMasteryIntervalTicks", 20 * 60, 20, 20 * 60 * 60);

            activeMasteryAmount = builder
                    .comment("Mastery awarded for each active-time interval.")
                    .defineInRange("activeMasteryPerInterval", 12, 1, 1_000);

            mobKillMasteryPerTenHealth = builder
                    .comment("Mastery for a hostile-mob kill per 10 points of the mob's "
                            + "maximum health (a zombie earns twice this, a Warden 50 times). Bosses give at least 120 and four times the health reward.")
                    .defineInRange("mobKillMasteryPerTenHealth", 3, 0, 1_000);

            mobKillWindowTicks = builder
                    .comment("Legacy key, no longer used: encounter quotas persist per type and 256-block region, without a time reset.")
                    .defineInRange("mobKillWindowTicks", 20 * 60 * 10, 20, 20 * 60 * 60);

            mobKillFullRewardLimit = builder
                    .comment("Same-type kills per 256-block region that grant full Mastery before half rewards; saved across sessions.")
                    .defineInRange("mobKillFullRewardLimit", 6, 1, 1_000);

            mobKillMaximumRewardedKills = builder
                    .comment("Lifetime rewarded same-type kills per 256-block region. Spawners, eggs and followers never grant Mastery.")
                    .defineInRange("mobKillMaximumRewardedKills", 12, 1, 1_000);

            builder.pop();

            // Monsters that keep pace with players' Power Levels (combat/MobScaling). Rename a key if its default ever
            // changes, or existing config files keep the old value (see "Slowing levels" in docs/agents/progression.md).
            builder.push("mobs");

            mobLevelScaling = builder
                    .comment("Hostile mobs that appear near players with awakened powers get more health and hit harder, by the average Power Level of the players within 128 blocks (a player without a power counts as Level 0). "
                            + "Fixed when the mob appears. Bosses, summoned mobs and the mod's own creatures are never scaled. Changing this affects mobs that appear afterwards.")
                    .define("levelScaling", true);

            mobLevelScalingStrength = builder
                    .comment("How strongly mobs keep pace. At 1, each Power Level adds 5% health and 2.5% damage: twice the health and half again the damage at Level 20. 0.5 halves that; 2 (the most) doubles it.")
                    .defineInRange("levelScalingStrength", 1.0D, 0.0D, 2.0D);

            builder.pop();

            builder.push("newWorld");
            newWorldBurnsArmor = builder
                    .comment("Whether the fall into the new world burns the armor someone wears: some of it off them, the rest nearly worn out.")
                    .define("burnsArmor", true);
            newWorldArmorPercent = builder
                    .comment("How many of the pieces they wear burn off, in percent, rounded up and picked at random: 50 is two of four.")
                    .defineInRange("armorPercent", 50, 0, 100);
            newWorldArmorLeft = builder
                    .comment("The most durability (and charge, if it runs on any) a piece that stays on has left, in percent of a whole one's.")
                    .defineInRange("armorLeftPercent", 5, 0, 100);
            // Both were ashPercent (80) until December 23, 2026; renamed so existing configs take the new defaults.
            newWorldAshPercent = builder
                    .comment("How many of the stacks someone carries (baubles and backpacks too) are ash when they strike the new world,",
                            "in percent, picked at random. The story's one-of-a-kind things never burn; an old radio always does.")
                    .defineInRange("packAshPercent", 0, 0, 100);
            newWorldChestAshPercent = builder
                    .comment("The same for what is in the chests of a build that comes down after them (docs/falling-builds.md).")
                    .defineInRange("chestAshPercent", 50, 0, 100);
            newWorldStoryCallMinutes = builder
                    .comment("How many minutes pass before the story calls the same player again about the same scene: Peter and the others",
                            "asking them to come, and Guynorman calling for help over his radio. 0: each asks once and leaves it at that.")
                    .defineInRange("storyCallMinutes", 10, 0, 120);
            builder.pop();

            builder.push("cutscenes");
            for (com.jayptucker.heroesevolved.cutscene.Cutscene scene : com.jayptucker.heroesevolved.cutscene.Cutscene.values())
                cutscenes.put(scene, builder
                        .comment(scene.title + ": " + scene.shows + ". Off: " + scene.off + ". What it does to the story happens either way.")
                        .define(scene.id, true));
            builder.pop();

            builder.push("energy");

                baseEnergy = builder
                        .comment("Stamina available at Power Level 1.")
                        .defineInRange("baseEnergy", 100, 1, 10_000);

                energyPerPowerLevel = builder
                        .comment("Additional maximum stamina for each Power Level after the first (176 at Level 20 by default).")
                        .defineInRange("staminaPerPowerLevel", 4.0D, 0.0D, 1_000.0D);

                staminaRegenerationPerSecond = builder
                        .comment("Stamina recovered every second at Power Level 1, once the recovery pause has passed.")
                        .defineInRange("staminaRegenerationPerSecond", 3.0D, 0.0D, 1_000.0D);

                staminaRegenerationPerPowerLevel = builder
                        .comment("Extra recovery per second for each Power Level after the first.")
                        .defineInRange("staminaRegenerationPerPowerLevel", 0.12D, 0.0D, 100.0D);

                staminaCalmRegenerationMultiplier = builder
                        .comment("Recovery is multiplied by this after five seconds without dealing or taking damage.")
                        .defineInRange("staminaCalmRegenerationMultiplier", 2.0D, 1.0D, 10.0D);

                staminaRecoveryDelayTicks = builder
                        .comment("Ticks of no recovery after stamina is spent on a move (held drains don't restart it).")
                        .defineInRange("staminaRecoveryDelayTicks", 30, 0, 20 * 30);

                staminaCostScale = builder
                        .comment("Multiplies every power's stamina cost and drain, after the balance table. 1 keeps the table's numbers.")
                        .defineInRange("staminaCostScale", 1.0D, 0.0D, 10.0D);

                cooldownScale = builder
                        .comment("Multiplies every power's cooldown, after the balance table. 1 keeps the table's numbers.")
                        .defineInRange("cooldownScale", 1.0D, 0.0D, 10.0D);

                builder.pop();
        
                builder.push("regeneration");

                regenerationEnergyCost = builder
                        .comment("Energy consumed each time Regeneration restores health.")
                        .defineInRange("energyCost", 3, 0, 1_000);

                regenerationIntervalTicks = builder
                        .comment("Ticks between each Regeneration heal. Twenty ticks equal one second.")
                        .defineInRange("healIntervalTicks", 40, 1, 20 * 60);

                regenerationDamageDelayTicks = builder
                        .comment("Ticks the player must go without taking damage before Regeneration begins.")
                        .defineInRange("damageDelayTicks", 20 * 6, 0, 20 * 60);

                regenerationMendingEnergyCost = builder
                        .comment("Energy consumed by Rapid Mending.")
                        .defineInRange("mendingEnergyCost", 25, 0, 1_000);

                regenerationMendingCooldownTicks = builder
                        .comment("Cooldown in ticks after Rapid Mending.")
                        .defineInRange("mendingCooldownTicks", 20 * 20, 0, 20 * 60 * 10);

                regenerationBloodGiftEnergyCost = builder
                        .comment("Energy consumed by Blood Gift.")
                        .defineInRange("bloodGiftEnergyCost", 30, 0, 1_000);

                regenerationBloodGiftCooldownTicks = builder
                        .comment("Cooldown in ticks after Blood Gift.")
                        .defineInRange("bloodGiftCooldownTicks", 20 * 30, 0, 20 * 60 * 10);

                regenerationIndestructibleEnergyCost = builder
                        .comment("Energy consumed by Indestructible.")
                        .defineInRange("indestructibleEnergyCost", 40, 0, 1_000);

                regenerationIndestructibleCooldownTicks = builder
                        .comment("Cooldown in ticks after Indestructible.")
                        .defineInRange("indestructibleCooldownTicks", 20 * 60, 0, 20 * 60 * 10);

                regenerationResurrectionCooldownTicks = builder
                        .comment("Cooldown in ticks before Resurrection can save the player from death again.")
                        .defineInRange("resurrectionCooldownTicks", 20 * 60 * 10, 0, 20 * 60 * 120);

                builder.pop();

                builder.push("overexertion");

                // Base damage is measured in Minecraft health points.
                // Two health points equals one heart.
                // Keys renamed when Trello #240 raised the defaults, so existing configs pick up the new numbers.
                overexertionBaseDamage = builder
                        .comment("Base health damage caused by overexertion (3 = a heart and a half).")
                        .defineInRange("strainDamage", 3.0D, 0.0D, 20.0D);

                // The more energy an ability is short by, the more damage it causes.
                overexertionDamagePerMissingEnergy = builder
                        .comment("Additional damage for each missing point of energy.")
                        .defineInRange("damagePerMissingEnergy", 0.25D, 0.0D, 10.0D);

                overexertionWeaknessDurationSeconds = builder
                        .comment("Duration of Weakness II after overexertion.")
                        .defineInRange("weaknessIISeconds", 30, 0, 300);

                // Ten seconds is the requested default Nausea duration.
                overexertionNauseaDurationSeconds = builder
                        .comment("Duration of Nausea I after overexertion.")
                        .defineInRange("nauseaDurationSeconds", 10, 0, 300);

                builder.pop();

                builder.push("eclipse");

                eclipseIntervalDays = builder
                        // Was "intervalDays", 10: under that name every config file already written would have kept its ten days.
                        .comment("An Eclipse falls on every Nth Minecraft day, peaking at noon. The moon is new on Eclipse day. 20 days is about six and a half real hours. A world keeps the Eclipse it is already waiting for, and counts by this from there.")
                        .defineInRange("daysApart", EclipseCalendar.DEFAULT_INTERVAL_DAYS, 1, 1_000);

                eclipseRingEvery = builder
                        .comment("One Eclipse in this many is a ring of fire: the moon is too small to cover the sun, so it never goes dark, powers keep working, and everyone outside is stronger while the ring is up. A world's first Eclipse never is one. 0 for none at all; 1 for all of them.")
                        .defineInRange("ringEvery", 5, 0, 1_000);

                eclipseApproachTicks = builder
                        .comment("Partial phase before totality, while the moon crosses the sun. 3600 ticks is three real minutes.")
                        .defineInRange("approachTicks", 3_600, 20, 12_000);

                eclipseTotalityTicks = builder
                        .comment("Totality: the shadow falls, dormant powers are handed out, and every power is suppressed. 4200 ticks is three and a half real minutes. A ring of fire stays up as long.")
                        .defineInRange("totalityTicks", 4_200, 20, 12_000);

                eclipseDepartureTicks = builder
                        .comment("Partial phase after totality, while the moon leaves the sun.")
                        .defineInRange("departureTicks", 3_600, 20, 12_000);

                eclipseDormantAbilityChance = builder
                        .comment("Chance for an eligible player to receive one dormant ability at totality.")
                        .defineInRange("dormantAbilityChance", 0.40D, 0.0D, 1.0D);

                villagerMeltdownChance = builder
                        .comment("Chance, each Eclipse, that its light wakes a power in one villager near a player: as the sun returns he starts to glow, and his village calls for help on the emergency band (101.10 FM).")
                        .defineInRange("villagerMeltdownChance", 0.20D, 0.0D, 1.0D);

                giftedVillagerChance = builder
                        .comment("Chance that a villager is born gifted: carrying a dormant power of their own (any power, Empathic Mimicry included) that never claims a player's role. An Empathic Mimic can feel it and copy it. When it wakes, the villager either guards their village or turns on it (see villages.giftedEvilChance).")
                        .defineInRange("giftedVillagerChance", 0.05D, 0.0D, 1.0D);

                villagerMeltdownFuseTicks = builder
                        .comment("Ticks from a radioactive villager's first glow to his blast. 4800 is four minutes: time to answer a distress call from hundreds of blocks away.")
                        .defineInRange("villagerMeltdownFuseTicks", 4_800, 200, 12_000);

                builder.pop();

                builder.push("villages");

                giftedEvilChance = builder
                        .comment("Chance that a villager's gift turns them evil when it wakes: they become an illager with their power and terrorise their own village, which calls for help. Otherwise they guard it. Was 0.5 until December 2026, when renegades came too often.")
                        .defineInRange("giftedEvilChance", 0.25D, 0.0D, 1.0D);

                giftedPatrolLeaderChance = builder
                        .comment("Chance that the leader of a pillager patrol carries a power: a named mini-boss crossing the land.")
                        .defineInRange("giftedPatrolLeaderChance", 0.35D, 0.0D, 1.0D);

                giftedRaidChampionChance = builder
                        .comment("Chance that a raid wave's leader is its champion, carrying a power. The last wave's leader always is, and is at least Epic.")
                        .defineInRange("giftedRaidChampionChance", 0.3D, 0.0D, 1.0D);

                giftedWildChance = builder
                        .comment("Chance that an illager spawning on its own (not in a raid or patrol) carries a power. Only villagers and illagers carry powers, until the Wither's first defeat (witherTouchedChance).")
                        .defineInRange("giftedWildChance", 0.01D, 0.0D, 1.0D);

                witherTouchedChance = builder
                        .comment("Hard mode: once the Wither has been beaten in a world, the chance that a monster spawning on its own in the Overworld (the kinds in the heroesevolved:wither_touchable entity tag) rises with a power. 0 turns hard mode's monsters off.")
                        .defineInRange("witherTouchedChance", 0.05D, 0.0D, 1.0D);

                villageIncidentMinutes = builder
                        .comment("Every this many minutes, roll villageIncidentChance: if it hits, a gifted villager in a village within villageIncidentRange of a player wakes (and may turn on their village). 0 turns these off.")
                        .defineInRange("villageIncidentMinutes", 30, 0, 1_440);

                villageIncidentChance = builder
                        .comment("Chance, each villageIncidentMinutes, of a village incident.")
                        .defineInRange("villageIncidentChance", 0.5D, 0.0D, 1.0D);

                travellerMinutes = builder
                        .comment("Every this many minutes, each group of players may meet travellers on the road (a pedlar, a healer, a caravan or refugees) heading for a village within 256 blocks. 0 turns them off.")
                        .defineInRange("travellerMinutes", 10, 0, 1_440);

                travellerChance = builder
                        .comment("Chance, each travellerMinutes, that a group of players meets travellers.")
                        .defineInRange("travellerChance", 0.4D, 0.0D, 1.0D);

                villageIncidentRange = builder
                        .comment("How far from a player (in blocks) a village incident may happen. Its village is kept loaded while it lasts.")
                        .defineInRange("villageIncidentRange", 1_280, 64, 4_096);

                distressRange = builder
                        .comment("How far (in blocks) a village's distress call carries without a radio: a line in chat, a reminder of which way every thirty seconds, and a flare in the sky. A radio tuned to 101.10 FM hears every call in the same world.")
                        .defineInRange("distressRange", 1_536, 64, 8_192);

                // Renamed from radioChatterMinutes (8) when the default changed, so old configs pick up the new one.
                radioChatterEveryMinutes = builder
                        .comment("Villages near someone with a radio tuned to 101.10 FM talk on it (news, weather, small talk) about every this many minutes: somewhere between three quarters of it and a quarter more. Distress calls are not affected. 0 keeps the villages quiet between calls.")
                        .defineInRange("radioChatterEveryMinutes", 15, 0, 240);

                renegadeKillSeconds = builder
                        .comment("A renegade takes one of its village every this many seconds while nobody stops it. Ten villagers give players several minutes to arrive.")
                        .defineInRange("renegadeKillSeconds", 45, 5, 600);

                overloadChance = builder
                        .comment("Chance that a gift waking good overloads instead of making its villager a guardian, if it is a power with a storm (Pyrokinesis: a wildfire; Flight: a supercell; Cryokinesis: a blizzard). The storm grows round them until someone reaches them and calms them down.")
                        .defineInRange("overloadChance", 0.4D, 0.0D, 1.0D);

                overloadTicks = builder
                        .comment("How long (in ticks) an overload's storm grows before it breaks over its village. Four minutes by default.")
                        .defineInRange("overloadTicks", 4800, 200, 72_000);

                builder.pop();

                builder.push("meteors");

                meteorShowers = builder
                        .comment("Starfall: now and then, on a night nobody knows ahead of time, meteors fall. Falling stars come down near players, each marked on the ground for twenty seconds, and leave craters with Helixite Meteorite (or splash down in water); now and then a great one comes down somewhere near a player.")
                        .define("showers", true);

                // Doubled from 90 to 180 for Trello #253 (Helixite was too common); the key was renamed with it so
                // existing configs take the new default.
                meteorSeconds = builder
                        .comment("On a starfall night, about how many seconds apart falling stars come down near each player, on average: fewer at dusk and dawn, more around midnight.")
                        .defineInRange("secondsApart", 180, 10, 3_600);

                meteorNightChance = builder
                        .comment("Chance that any one night is a starfall night (rolled from the world's seed, so it is the same after a restart). Two starfalls are always more than five nights apart; at 0.07 one comes about every twenty nights.")
                        .defineInRange("nightChance", 0.07D, 0.0D, 1.0D);

                meteorGreatChance = builder
                        .comment("Chance, each starfall night, that a great meteor comes down near a player: on a village half the time, in the open three times in ten, into the sea one time in five.")
                        .defineInRange("greatChance", 0.25D, 0.0D, 1.0D);

                meteorGreatTicks = builder
                        .comment("How long (in ticks) a great meteor takes to fall: the time players have to push it aside, hold it, break it up or clear the area.")
                        .defineInRange("greatTicks", 1600, 200, 12_000);

                builder.pop();

                builder.push("flare");

                flareCountdownDays = builder
                        .comment("The solar flare that Sylar's final death sends toward Earth takes this many Minecraft days to hit, by the world's own clock, counted only while at least one player is online (sleeping brings it nearer). Read when it starts.")
                        .defineInRange("countdownDays", 4, 1, 30);

                builder.pop();

                builder.push("company");

                companyNotices = builder
                        .comment("The Company notices: big moves that villagers see, and village troubles ended in front of everyone, raise the Company's attention on a player. As it rises an agent comes to ask questions, then a convoy takes a gifted villager, then agents raid the player's home at night with a Suppressor. Quiet days lower it.")
                        .define("notices", true);

                companyAttentionScale = builder
                        .comment("Multiplies everything that raises the Company's attention (0.5: it takes twice as much to be noticed).")
                        .defineInRange("attentionScale", 1.0D, 0.0D, 10.0D);

                builder.pop();

                builder.push("villages");

                vibeVisionMinutes = builder
                        .comment("A Vibe user gets at most one uncontrollable vision every this many minutes: always when an ally more than 40 blocks away (within 12 chunks) drops below three hearts, sometimes when a village there is in trouble or about to be. 0 turns visions off.")
                        .defineInRange("vibeVisionMinutes", 10, 0, 1_440);

                builder.pop();

                builder.push("awakening");

                awakeningHealthThreshold = builder
                        .comment("A dormant power awakens in a fight when health falls strictly below this many health points. Four points equals two hearts.")
                        .defineInRange("healthThreshold", 4.0D, 0.1D, 20.0D);

                awakeningCombatWindowSeconds = builder
                        .comment("Seconds after hitting or being hit by a living attacker that a player still counts as in a fight. Dormant powers only awaken in a fight.")
                        .defineInRange("combatWindowSeconds", 10, 1, 120);

                builder.pop();

                builder.push("flight");

                flightLaunchEnergyCost = builder
                        .comment("Stamina consumed when Skyburst begins charging.")
                        .defineInRange("launchEnergyCost", 18, 0, 1_000);

                flightLaunchCooldownTicks = builder
                        .comment("Cooldown in ticks after beginning Skyburst.")
                        .defineInRange("launchCooldownTicks", 20 * 3, 0, 20 * 60);

                flightLaunchAscentDurationSeconds = builder
                        .comment("Legacy ascent setting retained for config compatibility.")
                        .defineInRange("launchAscentDurationSeconds", 3, 1, 30);

                flightAscentSpeed = builder
                        .comment("Per-tick speed applied during Flight Launch's ascent phase.")
                        .defineInRange("ascentSpeed", 0.85D, 0.01D, 4.0D);

                flightForwardSpeed = builder
                        .comment("Base forward launch speed. Skyburst starts at 2.5 times this speed before charge and Momentum bonuses, capped at 10 blocks per tick.")
                        .defineInRange("forwardSpeed", 2.6D, 0.1D, 70.0D);

                flightCruiseSpeed = builder
                        .comment("Maximum wheel-selected forward Flight speed at Level 5. Lower levels unlock progressively faster settings.")
                        .defineInRange("cruiseSpeed", 2.0D, 0.05D, 4.0D);

                flightEnergyDrainPerSecond = builder
                        .comment("Stamina a second while hovering, as a share of boostEnergyDrainPerSecond. Flying forward costs the balance table's flight_toggle drain (4 a second) when it has one; hovering costs that times energyDrainPerSecond / boostEnergyDrainPerSecond.")
                        .defineInRange("energyDrainPerSecond", 3, 0, 1_000);

                flightBoostEnergyDrainPerSecond = builder
                        .comment("Stamina a second while flying forward, used only if the balance table has no flight_toggle drain.")
                        .defineInRange("boostEnergyDrainPerSecond", 8, 0, 1_000);

                flightSafeLandingSeconds = builder
                        .comment("Slow Falling duration when Flight ends from zero energy.")
                        .defineInRange("safeLandingSeconds", 10, 0, 60);

                flightTrailIntervalTicks = builder
                        .comment("Unused since December 2026: contrails are drawn as one continuous ribbon every frame. Kept so old configs still load.")
                        .defineInRange("trailIntervalTicks", 1, 1, 20);

                flightCycloneEnergyCost = builder
                        .comment("Stamina consumed to gather Tempest.")
                        .defineInRange("cycloneEnergyCost", 55, 0, 1_000);

                flightCycloneCooldownTicks = builder
                        .comment("Cooldown in ticks after beginning Tempest.")
                        .defineInRange("cycloneCooldownTicks", 20 * 30, 0, 20 * 60 * 10);

                flightGrabEnergyCost = builder
                        .comment("Energy consumed by Skyward Grab. Hurling a held target costs a third of this.")
                        .defineInRange("grabEnergyCost", 30, 0, 1_000);

                flightGrabCooldownTicks = builder
                        .comment("Cooldown in ticks after hurling a target with Skyward Grab.")
                        .defineInRange("grabCooldownTicks", 20 * 5, 0, 20 * 60 * 10);

                flightCycloneDurationSeconds = builder
                        .comment("Active seconds of Tempest once its funnel has formed from the flyer's laps.")
                        .defineInRange("cycloneDurationSeconds", 5, 1, 60);

                flightCycloneRadius = builder
                        .comment("Horizontal radius, in blocks, of Flight Cyclone's pull.")
                        .defineInRange("cycloneRadius", 8.0D, 1.0D, 32.0D);

                flightCycloneOrbitRadius = builder
                        .comment("How far ahead, in blocks, Tempest touches down; the flyer then circles it at most 4.5 blocks out (less if this is smaller), outside its wall.")
                        .defineInRange("cycloneOrbitRadius", 6.5D, 1.0D, 32.0D);

                flightCycloneOrbitSpeed = builder
                        .comment("Radians travelled per tick while circling Flight Cyclone.")
                        .defineInRange("cycloneOrbitSpeed", 0.16D, 0.01D, 1.0D);

                flightCycloneLaunchSpeed = builder
                        .comment("Horizontal speed applied when Cyclone throws its targets outward.")
                        .defineInRange("cycloneLaunchSpeed", 2.25D, 0.1D, 10.0D);

                builder.pop();

                builder.push("time");

                timeBlinkEnergyCost = builder
                        .comment("Energy consumed by Time Manipulation Blink.")
                        .defineInRange("blinkEnergyCost", 25, 0, 1_000);

                timeBlinkLevelOneCooldownTicks = builder
                        .comment("Cooldown in ticks after Blink at tier 1 (Power Levels 1-2), before the balance table scales it (it halves the defaults). "
                                + "Never 0: a free fold could be spammed for the cost of a short hop. Renamed from blinkLevel1CooldownTicks when the defaults rose.")
                        .defineInRange("blinkTier1CooldownTicks", 20 * 6, 0, 20 * 60);

                timeBlinkLevelTwoCooldownTicks = builder
                        .comment("Cooldown in ticks after Blink at tier 2 (Power Levels 3-5), before the balance table scales it (it halves the defaults). "
                                + "Never 0: a free fold could be spammed for the cost of a short hop. Renamed from blinkLevel2CooldownTicks when the defaults rose.")
                        .defineInRange("blinkTier2CooldownTicks", 80, 0, 20 * 60);

                timeBlinkLevelThreeCooldownTicks = builder
                        .comment("Cooldown in ticks after Blink at tier 3 (Power Levels 6-9), before the balance table scales it (it halves the defaults). "
                                + "Never 0: a free fold could be spammed for the cost of a short hop. Renamed from blinkLevel3CooldownTicks when the defaults rose.")
                        .defineInRange("blinkTier3CooldownTicks", 40, 0, 20 * 60);

                timeBlinkLevelFourCooldownTicks = builder
                        .comment("Cooldown in ticks after Blink at tier 4 (Power Levels 10-14), before the balance table scales it (it halves the defaults). "
                                + "Never 0: a free fold could be spammed for the cost of a short hop. Renamed from blinkLevel4CooldownTicks when the defaults rose.")
                        .defineInRange("blinkTier4CooldownTicks", 20, 0, 20 * 60);

                timeBlinkLevelFiveCooldownTicks = builder
                        .comment("Cooldown in ticks after Blink at tier 5 (Power Levels 15+), before the balance table scales it (it halves the defaults). "
                                + "Never 0: a free fold could be spammed for the cost of a short hop. Renamed from blinkLevel5CooldownTicks when the defaults rose.")
                        .defineInRange("blinkTier5CooldownTicks", 10, 0, 20 * 60);

                timeBlinkLevelOneDistance = builder
                        .comment("Base Blink distance at Level 1; the shared ranged-power multiplier doubles this in play.")
                        .defineInRange("blinkLevel1Distance", 16, 2, 150);

                timeBlinkLevelTwoDistance = builder
                        .comment("Base Blink distance at Level 2; the shared ranged-power multiplier doubles this in play.")
                        .defineInRange("blinkLevel2Distance", 45, 2, 150);

                timeBlinkLevelThreeDistance = builder
                        .comment("Base Blink distance at Level 3; the shared ranged-power multiplier doubles this in play.")
                        .defineInRange("blinkLevel3Distance", 80, 2, 150);

                timeBlinkLevelFourDistance = builder
                        .comment("Base Blink distance at Level 4; the shared ranged-power multiplier doubles this in play.")
                        .defineInRange("blinkLevel4Distance", 115, 2, 150);

                timeBlinkLevelFiveDistance = builder
                        .comment("Base Blink distance at Level 5; the shared ranged-power multiplier doubles this in play.")
                        .defineInRange("blinkLevel5Distance", 150, 2, 150);

                timeStopLevelThreeEnergyCost = builder
                        .comment("Energy consumed by Level 3 Time Stop.")
                        .defineInRange("stopLevel3EnergyCost", 100, 0, 1_000);

                timeStopLevelFourEnergyCost = builder
                        .comment("Energy consumed by Level 4 Time Stop.")
                        .defineInRange("stopLevel4EnergyCost", 125, 0, 1_000);

                timeStopLevelFiveEnergyCost = builder
                        .comment("Energy consumed by Level 5 Time Stop.")
                        .defineInRange("stopLevel5EnergyCost", 150, 0, 1_000);

                timeStopLevelThreeCooldownTicks = builder
                        .comment("Cooldown in ticks after Level 3 Time Stop.")
                        .defineInRange("stopLevel3CooldownTicks", 20 * 90, 0, 20 * 60 * 10);

                timeStopLevelFourCooldownTicks = builder
                        .comment("Cooldown in ticks after Level 4 Time Stop.")
                        .defineInRange("stopLevel4CooldownTicks", 20 * 120, 0, 20 * 60 * 10);

                timeStopLevelFiveCooldownTicks = builder
                        .comment("Cooldown in ticks after Level 5 Time Stop.")
                        .defineInRange("stopLevel5CooldownTicks", 20 * 180, 0, 20 * 60 * 10);

                timeStopLevelThreeDurationSeconds = builder
                        .comment("Maximum seconds Level 3 Time Stop remains active.")
                        .defineInRange("stopLevel3DurationSeconds", 20, 1, 60);

                timeStopLevelFourDurationSeconds = builder
                        .comment("Maximum seconds Level 4 Time Stop remains active.")
                        .defineInRange("stopLevel4DurationSeconds", 40, 1, 60);

                timeStopLevelFiveDurationSeconds = builder
                        .comment("Maximum seconds Level 5 Time Stop remains active.")
                        .defineInRange("stopLevel5DurationSeconds", 60, 1, 60);

                timeSecondSelfEnergyCost = builder
                        .comment("Energy consumed to split into two of yourself (The Other You).")
                        .defineInRange("secondSelfEnergyCost", 90, 0, 1_000);

                timeSecondSelfCooldownTicks = builder
                        .comment("Cooldown in ticks after The Other You folds back into one.")
                        .defineInRange("secondSelfCooldownTicks", 20 * 120, 0, 20 * 60 * 30);

                timeSecondSelfSeconds = builder
                        .comment("Seconds the two of you last before folding back into one.")
                        .defineInRange("secondSelfSeconds", 60, 10, 300);

                timeSlowEnergyCost = builder
                        .comment("Energy consumed to create a Time Slow field.")
                        .defineInRange("slowEnergyCost", 85, 0, 1_000);

                timeSlowCooldownTicks = builder
                        .comment("Cooldown in ticks after using Time Slow.")
                        .defineInRange(
                                "slowCooldownTicks",
                                20 * 45,
                                0,
                                20 * 60 * 10
                        );

                timeSlowDurationSeconds = builder
                        .comment("Seconds a Time Slow field remains active.")
                        .defineInRange("slowDurationSeconds", 10, 1, 60);

                timeFieldReach = builder
                        .comment("How far slowing or stopping time reaches (Between Seconds, Freeze, a speedster's Perception).",
                                "AREA: a field of fieldRadius (perceptionRadius for Perception) round the spot where it was started,",
                                "which stays there until the power ends. Anyone who walks into it is caught too.",
                                "SERVER: every entity and player on the server, in every dimension.")
                        .defineEnum("fieldReach", com.jayptucker.heroesevolved.time.TimeFlow.Reach.AREA);

                timeFieldRadius = builder
                        .comment("Radius, in blocks across the ground, of Between Seconds and Freeze when fieldReach is AREA.",
                                "A field reaches from the bottom of the world to the top.")
                        .defineInRange("fieldRadius", 128.0D, 8.0D, 256.0D);

                timeFieldPerceptionRadius = builder
                        .comment("Radius, in blocks across the ground, of a speedster's Perception when fieldReach is AREA.")
                        .defineInRange("perceptionRadius", 128.0D, 8.0D, 256.0D);

                timeFieldsCatchPlayers = builder
                        .comment("Which other players a time field slows or stops.",
                                "ALWAYS: every player in it. PVP: only players the caster could hurt (with PvP off, or allied,",
                                "they move freely through it, as if invited). NEVER: no other player; only creatures and things.")
                        .defineEnum("fieldsCatchPlayers", com.jayptucker.heroesevolved.time.TimeFlow.Catches.ALWAYS);

                builder.pop();

                builder.push("quake");

                quakeShockwaveEnergyCost = builder
                        .comment("Energy consumed by a Quake Shockwave.")
                        .defineInRange("shockwaveEnergyCost", 15, 0, 1_000);

                quakeShockwaveCooldownTicks = builder
                        .comment("Cooldown in ticks after a Quake Shockwave.")
                        .defineInRange("shockwaveCooldownTicks", 30, 0, 20 * 60 * 10);

                quakeSlamEnergyCost = builder
                        .comment("Energy consumed by Seismic Slam.")
                        .defineInRange("slamEnergyCost", 35, 0, 1_000);

                quakeSlamCooldownTicks = builder
                        .comment("Cooldown in ticks after Seismic Slam.")
                        .defineInRange("slamCooldownTicks", 20 * 6, 0, 20 * 60 * 10);

                quakeTremorSenseEnergyCost = builder
                        .comment("Energy consumed by Tremor Sense.")
                        .defineInRange("tremorSenseEnergyCost", 30, 0, 1_000);

                quakeTremorSenseCooldownTicks = builder
                        .comment("Cooldown in ticks after Tremor Sense.")
                        .defineInRange("tremorSenseCooldownTicks", 20 * 30, 0, 20 * 60 * 10);

                quakeEarthquakeEnergyCost = builder
                        .comment("Energy consumed by Earthquake.")
                        .defineInRange("earthquakeEnergyCost", 120, 0, 1_000);

                quakeEarthquakeCooldownTicks = builder
                        .comment("Cooldown in ticks after Earthquake.")
                        .defineInRange("earthquakeCooldownTicks", 20 * 120, 0, 20 * 60 * 30);

                quakeEarthquakeDurationSeconds = builder
                        .comment("Seconds an Earthquake keeps shaking before its aftershock.")
                        .defineInRange("earthquakeDurationSeconds", 8, 1, 60);

                quakeEarthquakeRadius = builder
                        .comment("Radius, in blocks, of an Earthquake.")
                        .defineInRange("earthquakeRadius", 16.0D, 4.0D, 48.0D);

                quakeShattersFragileBlocks = builder
                        .comment("Whether Quake powers shatter glass, glass panes and ice. Respects claim/protection mods.")
                        .define("shattersFragileBlocks", true);

                quakeBreaksBlocks = builder
                        .comment("Whether held Quake powers (Quake Blast, and Earthquake's fissures) slowly crack and break the blocks they work on. Never bedrock or other unbreakable blocks; respects claim/protection mods and spawn protection.")
                        .define("breaksBlocks", true);

                quakeBlastEnergyCost = energy(builder, "quakeBlast", 10);
                quakeBlastDrainPerSecond = builder
                        .comment("Energy drained every second while Quake Blast is held.")
                        .defineInRange("quakeBlastDrainPerSecond", 8, 0, 1_000);
                quakeBlastCooldownTicks = cooldown(builder, "quakeBlast", 30);

                builder.pop();

                builder.push("fifthAbilities");
                flightDiveEnergyCost = energy(builder, "flightDiveBomb", 35);
                flightDiveCooldownTicks = cooldown(builder, "flightDiveBomb", 20 * 8);
                // New keys, so existing configs pick up the heavier Rewind instead of keeping 45 stamina / 45 seconds.
                timeRewindEnergyCost = energy(builder, "rewriteTheMoment", 130);
                timeRewindCooldownLevel4Seconds = builder.comment("Seconds before Rewind can be used again at Level 4.")
                        .defineInRange("rewriteTheMomentCooldownLevel4Seconds", 240, 0, 60 * 30);
                timeRewindCooldownLevel5Seconds = builder.comment("Seconds before Rewind can be used again at Level 5 and above.")
                        .defineInRange("rewriteTheMomentCooldownLevel5Seconds", 150, 0, 60 * 30);
                regenerationAuraEnergyCost = energy(builder, "healingAura", 45);
                regenerationAuraCooldownTicks = cooldown(builder, "healingAura", 20 * 60);
                electroBallEnergyCost = energy(builder, "ballLightning", 25);
                electroBallCooldownTicks = cooldown(builder, "ballLightning", 20 * 3);
                telekinesisDisarmEnergyCost = energy(builder, "disarm", 20);
                telekinesisDisarmCooldownTicks = cooldown(builder, "disarm", 20 * 8);
                builder.pop();

                builder.push("telepathy");
                telepathyReadEnergyCost = energy(builder, "readMind", 10);
                telepathyReadCooldownTicks = cooldown(builder, "readMind", 20 * 3);
                telepathySuggestionEnergyCost = energy(builder, "suggestion", 25);
                telepathySuggestionCooldownTicks = cooldown(builder, "suggestion", 20 * 12);
                telepathyLinkEnergyCost = energy(builder, "mindLink", 35);
                telepathyLinkCooldownTicks = cooldown(builder, "mindLink", 20 * 60);
                telepathyPuppetEnergyCost = energy(builder, "puppet", 50);
                telepathyPuppetCooldownTicks = cooldown(builder, "puppet", 20 * 45);
                telepathyNightmareEnergyCost = energy(builder, "nightmare", 90);
                telepathyNightmareCooldownTicks = cooldown(builder, "nightmare", 20 * 90);
                telepathyHearsVoices = builder.comment("Let Far Hearing, Hive Link and Mind Network carry players' Simple Voice Chat voices.")
                        .define("hearsVoices", true);
                telepathyHearsGroups = builder.comment("Let telepathy carry voices from closed voice chat groups (normal and isolated).",
                        "Off by default: a closed group is a private conversation.").define("hearsGroups", false);
                builder.pop();

                builder.push("shapeshifting");
                shapeshiftChatImpersonation = builder.comment("Let a shapeshifter wearing another player's shape speak as them in public chat.",
                                "Private messages and commands always use the real name, nobody can speak as an operator, the copied",
                                "player is always told, operators and telepaths can see who really spoke, and every line is logged.",
                                "Off: player shapes still work, but chat uses the real name.")
                        .define("chatImpersonation", true);
                builder.pop();

                builder.push("cryokinesis");
                cryoBoltEnergyCost = energy(builder, "frostBolt", 14);
                cryoBoltCooldownTicks = cooldown(builder, "frostBolt", 20);
                cryoFreezeEnergyCost = energy(builder, "flashFreeze", 30);
                cryoFreezeCooldownTicks = cooldown(builder, "flashFreeze", 20 * 10);
                cryoWallEnergyCost = energy(builder, "iceWall", 35);
                cryoWallCooldownTicks = cooldown(builder, "iceWall", 20 * 15);
                cryoSpikesEnergyCost = energy(builder, "glacialSpikes", 45);
                cryoSpikesCooldownTicks = cooldown(builder, "glacialSpikes", 20 * 12);
                cryoBlizzardEnergyCost = energy(builder, "blizzard", 110);
                cryoBlizzardCooldownTicks = cooldown(builder, "blizzard", 20 * 120);
                builder.pop();

                builder.push("radiation");
                radiationTouchEnergyCost = energy(builder, "radiantTouch", 15);
                radiationTouchCooldownTicks = cooldown(builder, "radiantTouch", 20);
                radiationPulseEnergyCost = energy(builder, "radiationPulse", 30);
                radiationPulseCooldownTicks = cooldown(builder, "radiationPulse", 20 * 8);
                radiationEmpEnergyCost = energy(builder, "emp", 30);
                radiationEmpCooldownTicks = cooldown(builder, "emp", 20 * 20);
                radiationBeamEnergyCost = energy(builder, "meltdownBeam", 25);
                radiationBeamCooldownTicks = cooldown(builder, "meltdownBeam", 20 * 6);
                radiationDetonationEnergyCost = energy(builder, "explodingMan", 140);
                radiationDetonationCooldownTicks = cooldown(builder, "explodingMan", 20 * 600);
                builder.pop();

                builder.push("hazards");
                meltdownHazards = builder
                        .comment("Someone melting down (a radioactive player's Critical Mass, or a villager's meltdown) sends out shock waves, burns anyone unprotected near them, and makes the ground round them crumble and burn. A full radiation or velocity suit keeps it off.")
                        .define("meltdownHazards", true);
                frictionBurns = builder
                        .comment("A speedster running faster than about 37 blocks a second (the top run speeds, the sound barrier, Lightspeed) burns up from friction unless they wear the velocity suit.")
                        .define("frictionBurns", true);
                builder.pop();

                builder.push("electrokinesis");
                electroChainEnergyCost = energy(builder, "chainLightning", 18);
                electroChainCooldownTicks = cooldown(builder, "chainLightning", 25);
                electroThunderstrikeEnergyCost = energy(builder, "thunderstrike", 45);
                electroThunderstrikeCooldownTicks = cooldown(builder, "thunderstrike", 20 * 10);
                electroRideEnergyCost = energy(builder, "rideTheLightning", 30);
                electroRideCooldownTicks = cooldown(builder, "rideTheLightning", 20 * 5);
                electroStormEnergyCost = energy(builder, "stormSurge", 110);
                electroStormCooldownTicks = cooldown(builder, "stormSurge", 20 * 120);
                electroStrikeEnergyCost = builder.comment("Stamina for one spark jab or cross (left-click with an empty hand).")
                        .defineInRange("strikeEnergyCost", 2, 0, 100);
                electroClapEnergyCost = builder.comment("Stamina for a Thunderclap or a Grounding Strike.")
                        .defineInRange("clapEnergyCost", 5, 0, 100);
                electroDodgeEnergyCost = builder.comment("Stamina for an Arc Step or Flashback (Movement + left, right or back).")
                        .defineInRange("dodgeEnergyCost", 8, 0, 100);
                electroDodgeCooldownTicks = builder.comment("Ticks between two dodges.")
                        .defineInRange("dodgeCooldownTicks", 18, 0, 20 * 60);
                builder.pop();

                builder.push("hydrokinesis");
                hydroWhipEnergyCost = energy(builder, "waterWhip", 10);
                hydroWhipCooldownTicks = cooldown(builder, "waterWhip", 14);
                hydroWaveEnergyCost = energy(builder, "crashingWave", 26);
                hydroWaveCooldownTicks = cooldown(builder, "crashingWave", 20 * 6);
                hydroOctopusEnergyCost = energy(builder, "octopusForm", 30);
                hydroOctopusCooldownTicks = cooldown(builder, "octopusForm", 20 * 14);
                hydroRiderEnergyCost = energy(builder, "waveRider", 22);
                hydroRiderCooldownTicks = cooldown(builder, "waveRider", 20 * 8);
                hydroMaelstromEnergyCost = energy(builder, "maelstrom", 95);
                hydroMaelstromCooldownTicks = cooldown(builder, "maelstrom", 20 * 75);
                hydroStrikeEnergyCost = builder.comment("Stamina for one water lash (left-click with an empty hand).")
                        .defineInRange("strikeEnergyCost", 2, 0, 100);
                hydroFlourishEnergyCost = builder.comment("Stamina for Ice Daggers or a Water Wheel.")
                        .defineInRange("flourishEnergyCost", 5, 0, 100);
                hydroDodgeEnergyCost = builder.comment("Stamina for a Flow Step or Geyser Vault (Movement + left, right or back).")
                        .defineInRange("dodgeEnergyCost", 8, 0, 100);
                hydroDodgeCooldownTicks = builder.comment("Ticks between two dodges.")
                        .defineInRange("dodgeCooldownTicks", 18, 0, 20 * 60);
                builder.pop();

                builder.push("powerAmplification");
                ampSuperchargeEnergyCost = energy(builder, "supercharge", 12);
                ampSuperchargeCooldownTicks = cooldown(builder, "supercharge", 20 * 4);
                ampLightningEnergyCost = energy(builder, "redLightning", 8);
                ampLightningCooldownTicks = cooldown(builder, "redLightning", 16);
                ampShockEnergyCost = energy(builder, "shockTherapy", 14);
                ampShockCooldownTicks = cooldown(builder, "shockTherapy", 20 * 6);
                ampJumpstartEnergyCost = energy(builder, "jumpstart", 16);
                ampJumpstartCooldownTicks = cooldown(builder, "jumpstart", 20 * 5);
                ampThousandEnergyCost = energy(builder, "aThousandTimes", 85);
                ampThousandCooldownTicks = cooldown(builder, "aThousandTimes", 20 * 70);
                builder.pop();

                builder.comment("The fighting styles of Superspeed, Quake, Cryokinesis, Geokinesis, Regeneration, Invisibility",
                        "and Telekinesis (left-click with an empty hand; Movement (Left Alt) + a direction to dodge).").push("fightingStyles");
                styleStrikeEnergyCost = builder.comment("Stamina for one lead or rear strike.")
                        .defineInRange("strikeEnergyCost", 2, 0, 100);
                styleFlourishEnergyCost = builder.comment("Stamina for a finisher or a crouching low move.")
                        .defineInRange("flourishEnergyCost", 5, 0, 100);
                styleDodgeEnergyCost = builder.comment("Stamina for a dodge (or a brace); a back dodge costs 3 more.")
                        .defineInRange("dodgeEnergyCost", 8, 0, 100);
                styleDodgeCooldownTicks = builder.comment("Ticks between two dodges.")
                        .defineInRange("dodgeCooldownTicks", 18, 0, 20 * 60);
                builder.pop();

                builder.push("combos");
                trueBlueBreaksBlocks = builder
                        .comment("Whether True Blue, the beam an Aurora and a Sunborn fire together, burns through the blocks in its way. Never bedrock or other unbreakable blocks, chests and machines, or what another player built; respects claim/protection mods and spawn protection.")
                        .define("trueBlueBreaksBlocks", true);
                builder.pop();

                builder.push("telekinesis");
                telekinesisPushEnergyCost = energy(builder, "push", 15);
                telekinesisPushCooldownTicks = cooldown(builder, "push", 30);
                telekinesisGripEnergyCost = energy(builder, "grip", 30);
                telekinesisGripCooldownTicks = cooldown(builder, "grip", 20 * 10);
                telekinesisBulletStopEnergyCost = energy(builder, "bulletStop", 40);
                telekinesisBulletStopCooldownTicks = cooldown(builder, "bulletStop", 20 * 30);
                telekinesisStormEnergyCost = energy(builder, "telekineticStorm", 110);
                telekinesisStormCooldownTicks = cooldown(builder, "telekineticStorm", 20 * 120);
                builder.pop();

                builder.push("formula");
                formulaAllowForcedDraws = builder.comment("Allow blood to be drawn from a helpless Regeneration owner without consent.",
                                "Forced draws still respect PvP and scoreboard-team rules.")
                        .define("allowForcedDraws", true);
                formulaForcedDrawCooldownSeconds = builder.comment("How long one Regeneration owner is protected after a forced draw.")
                        .defineInRange("forcedDrawCooldownSeconds", 600, 0, 60 * 60 * 24);
                formulaDonatedSuccess = builder.comment("Chance an injection awakens a power when its blood was donated.")
                        .defineInRange("donatedSuccessChance", 0.85, 0, 1);
                formulaForcedSuccess = builder.comment("Chance an injection awakens a power when its blood was taken by force.")
                        .defineInRange("forcedSuccessChance", 0.60, 0, 1);
                formulaSharedPowers = builder.comment("Let the Formula wake a power another player already holds, so two people share it.",
                                "Off: it only ever wakes a power nobody holds.")
                        .define("sharedPowers", true);
                formulaSharedChance = builder.comment("When a player's blood order reaches a power someone else holds, the chance it is woken",
                                "anyway (shared) rather than passed over. Fixed per player and dose, so trying again gives the same answer.")
                        .defineInRange("sharedChance", 0.35, 0, 1);
                formulaTolerance = builder.comment("How much each earlier Formula awakening in the same body lowers the next dose's chance.")
                        .defineInRange("tolerancePerAwakening", 0.20, 0, 1);
                formulaMinimumChance = builder.comment("The lowest a dose's chance can fall through tolerance.")
                        .defineInRange("minimumChance", 0.10, 0, 1);
                formulaDoseWaitDays = builder.comment("In-game days a body needs after a dose (woken or rejected) before it takes another.")
                        .defineInRange("doseWaitDays", 1.0, 0, 30);
                formulaHealerPrice = builder.comment("Emeralds a gifted healer (a villager whose gift is Regeneration) asks for a vial of blood.")
                        .defineInRange("healerPrice", 8, 0, 64);
                formulaHealerRestDays = builder.comment("In-game days a gifted healer needs between vials, given or taken.")
                        .defineInRange("healerRestDays", 3.0, 0, 30);
                builder.pop();

                builder.push("shanti");
                shantiEnabled = builder.comment("The Shanti strain: a brewed virus that sickens powers, spreads, and can take a power for good.",
                                "False stops infections (the vials still brew, and do nothing).")
                        .define("enabled", true);
                shantiStrainMinutes = builder.comment("Minutes of play after infection before the eyes strain and the stamina bar shrinks.")
                        .defineInRange("strainMinutes", 3.0, 0.1, 600);
                shantiSilenceMinutes = builder.comment("Minutes of play after infection before the power falls silent.")
                        .defineInRange("silenceMinutes", 8.0, 0.1, 600);
                shantiLossMinutes = builder.comment("Minutes of play after infection before the power is lost for good (if takesPowers).")
                        .defineInRange("lossMinutes", 40.0, 0.2, 6000);
                shantiTakesPowers = builder.comment("An untreated infection takes the power for good: it is freed for someone else, and the",
                                "body's Power Level, mastery, skill tree and class for it are gone. False stops at silence.")
                        .define("takesPowers", true);
                shantiCarrierMinutes = builder.comment("Minutes of play after which a body with no power clears the strain on its own.")
                        .defineInRange("carrierMinutes", 20.0, 0.1, 600);
                shantiSpreadChance = builder.comment("Chance, every five seconds, that the strain passes to each player or villager within three blocks.")
                        .defineInRange("spreadChance", 0.08, 0, 1);
                shantiImmunityDays = builder.comment("In-game days the cure protects a body from catching the strain again.")
                        .defineInRange("immunityDays", 1.0, 0, 30);
                builder.pop();

                builder.push("pyrokinesis");
                pyroWorldFire = builder.comment("Pyrokinetic fire is real, spreading vanilla fire. It still respects",
                                "protection, build permissions and the doFireTick gamerule. False makes every",
                                "pyrokinetic flame cosmetic: it burns creatures but never places fire blocks.")
                        .define("worldFire", true);
                pyroFlareEnergyCost = energy(builder, "flare", 14);
                pyroFlareCooldownTicks = cooldown(builder, "flare", 25);
                pyroPalmEnergyCost = energy(builder, "flamePalm", 12);
                pyroPalmCooldownTicks = cooldown(builder, "flamePalm", 20 * 4);
                pyroRingEnergyCost = energy(builder, "ringOfFire", 35);
                pyroRingCooldownTicks = cooldown(builder, "ringOfFire", 20 * 15);
                pyroBackdraftEnergyCost = energy(builder, "backdraft", 25);
                pyroBackdraftCooldownTicks = cooldown(builder, "backdraft", 20 * 5);
                pyroInfernoEnergyCost = energy(builder, "inferno", 94);
                pyroInfernoCooldownTicks = cooldown(builder, "inferno", 20 * 80);
                pyroStrikeEnergyCost = builder.comment("Stamina for one firebending jab or cross (left-click with an empty hand).")
                        .defineInRange("strikeEnergyCost", 2, 0, 100);
                pyroKickEnergyCost = builder.comment("Stamina for a roundhouse, sweep kick or flip kick.")
                        .defineInRange("kickEnergyCost", 5, 0, 100);
                pyroDodgeEnergyCost = builder.comment("Stamina for a jet step or backflip (Movement + left, right or back).")
                        .defineInRange("dodgeEnergyCost", 8, 0, 100);
                pyroDodgeCooldownTicks = builder.comment("Ticks between two dodges.")
                        .defineInRange("dodgeCooldownTicks", 18, 0, 20 * 60);
                builder.pop();

                builder.push("duplication");
                duplicationMostBodies = builder.comment("The most of a Duplicator's other bodies there can be on this server at once, everyone's",
                                "together. A Duplicator can have four more of themselves at Level 30.")
                        .defineInRange("mostBodies", 48, 0, 500);
                builder.pop();

                builder.push("grid");
                gridAffectMachines = builder.comment("Electromagnetic pulses (Radiation's EMP, Electrokinesis's Blackout) reach powered machines:",
                                "any block exposing Forge Energy (Mekanism, Thermal, Powah, Flux Networks, ...) is drained and stops",
                                "running for the pulse. Lightning powers charge those machines instead. Claims are respected.")
                        .define("affectMachines", true);
                gridAffectCreate = builder.comment("Pulses also seize Create's kinetic blocks: shafts, belts and machines inside stop turning",
                                "until the pulse ends. Create runs on rotation, not electricity, so this is a separate switch.")
                        .define("affectCreate", true);
                gridAffectCarriedItems = builder.comment("Pulses drain energy-holding items (jetpacks, powered armor, energy tools) carried by",
                                "hostile creatures and by players you could harm under the server's PvP rules.")
                        .define("affectCarriedItems", true);
                gridMaxDrainPerMachine = builder.comment("Most Forge Energy one pulse can drain from a single machine or battery. Keeps an EMP from",
                                "emptying a whole induction matrix; machines still stall for the pulse either way.")
                        .defineInRange("maxDrainPerMachine", 250_000, 0, Integer.MAX_VALUE);
                gridLightningCharge = builder.comment("Forge Energy a Chain Lightning bolt pushes into a machine it hits. Live Current, Thunderstrike",
                                "and Storm Surge scale from this. 0 turns lightning charging off.")
                        .defineInRange("lightningCharge", 4_000, 0, 10_000_000);
                builder.pop();
        }
    }
}
