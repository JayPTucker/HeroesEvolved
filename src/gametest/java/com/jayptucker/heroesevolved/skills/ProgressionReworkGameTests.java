package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import com.jayptucker.heroesevolved.story.StoryLead;
import com.jayptucker.heroesevolved.story.bunker.BunkerLogs;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Power Level 1 to 20, free key binding, the wheel's cast-by-action, ranks, Evolved trials and story points. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ProgressionReworkGameTests {
    private static ServerPlayer player(GameTestHelper h, ResourceLocation power, int tier) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "progress-test"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setLevel(p, tier);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    @GameTest(template = "rewind_empty", batch = "progress.levels")
    public static void powerLevelsKeepEveryOldTier(GameTestHelper h) {
        var p = player(h, ModAbilities.PHASING_ID, 5);
        h.assertTrue(PlayerProgressionService.getPowerLevel(p) == 15, "Old Level 5 must be Power Level 15");
        h.assertTrue(PlayerProgressionService.getLevel(p) == 5, "Power Level 15 must still be tier 5");
        for (int tier = 1; tier <= 5; tier++) {
            int level = PowerLevels.levelForTier(tier);
            h.assertTrue(PowerLevels.tierFor(level) == tier && (level == 1 || PowerLevels.tierFor(level - 1) == tier - 1),
                    "Tier " + tier + " must begin exactly at Power Level " + level);
            h.assertTrue(PowerLevels.masteryFor(level) == com.jayptucker.heroesevolved.progression.ProgressionCalculator
                    .masteryRequiredForLevel(tier), "Each tier keeps the Mastery it always needed");
        }
        for (int level = 2; level <= 20; level++)
            h.assertTrue(PowerLevels.masteryFor(level) > PowerLevels.masteryFor(level - 1), "Every level must cost Mastery");
        h.assertTrue(PowerLevels.points(1) == 3 && PowerLevels.points(3) == 5 && PowerLevels.points(15) == 17
                && PowerLevels.points(19) == 21 && PowerLevels.points(20) == 23, "Points: 3 at awakening, 17 at 15, 21 at 19, 23 Evolved");
        // Trello #234: every level gives at least one point.
        for (int level = 2; level <= 20; level++)
            h.assertTrue(PowerLevels.points(level) > PowerLevels.points(level - 1), "Level " + level + " must give a skill point");
        // Everything a player can earn (levels, training, notes, bosses) never buys a whole tree (December 2026: it bought all).
        int most = PowerLevels.points(20) + com.jayptucker.heroesevolved.skills.SkillTreeData.Build.MAX_TRAINING
                + com.jayptucker.heroesevolved.progression.PowerJourney.MAX_STORY_POINTS
                + com.jayptucker.heroesevolved.progression.PowerJourney.MAX_BOSS_POINTS;
        for (String power : com.jayptucker.heroesevolved.skills.SkillCatalog.powers()) {
            int tree = com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power).stream().filter(n -> !n.innate())
                    .mapToInt(com.jayptucker.heroesevolved.skills.SkillCatalog.Node::cost).sum();
            h.assertTrue(most == 32 && most < tree, "At most " + most + " points against " + power + "'s " + tree + "-point tree");
        }
        var saved = new com.jayptucker.heroesevolved.skills.SkillTreeData.Build(15, java.util.Set.of(), java.util.Map.of(), 6);
        h.assertTrue(saved.earned() == PowerLevels.points(15) + 2, "A save holding 6 training points counts 2");
        var journey = com.jayptucker.heroesevolved.progression.PowerJourney.empty();
        for (int i = 0; i < 8; i++) journey = journey.discover("note" + i);
        h.assertTrue(journey.storyPoints() == 3, "Eight notes found give 3 points");
        h.assertTrue(PowerLevels.stage(4) == PowerLevels.Stage.MANIFESTING && PowerLevels.stage(5) == PowerLevels.Stage.CONTROLLED
                && PowerLevels.stage(19) == PowerLevels.Stage.MASTERED && PowerLevels.stage(20) == PowerLevels.Stage.EVOLVED, "Stages");
        PlayerProgressionService.setPowerLevel(p, 9);
        h.assertTrue(PlayerProgressionService.getLevel(p) == 3 && PlayerProgressionService.getPowerLevel(p) == 9, "Level 9 is tier 3");
        h.assertTrue(SkillTreeService.build(p, ModAbilities.PHASING_ID).earned() == PowerLevels.points(15),
                "Points earned never shrink: the build remembers the highest level reached");
        h.succeed();
    }

    /** Trello #234: the first defeat of each kind of boss, ours or another mod's, is a skill point, up to four. */
    @GameTest(template = "rewind_empty", batch = "progress.bosses")
    public static void eachNewKindOfBossGivesASkillPoint(GameTestHelper h) {
        var p = player(h, ModAbilities.PHASING_ID, 1);
        int before = SkillTreeService.storyPoints(p);
        var zombie = h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(5, 2, 5));
        h.assertTrue(com.jayptucker.heroesevolved.progression.BossVictories.kind(zombie) == null, "A zombie is no boss");
        zombie.getPersistentData().putBoolean("apoth.boss", true);
        zombie.getPersistentData().putString("apoth.boss.rarity", "apotheosis:epic");
        h.assertTrue(com.jayptucker.heroesevolved.progression.BossVictories.kind(zombie) == null,
                "An Apotheosis invader below the top rarity earns nothing");
        zombie.getPersistentData().putString("apoth.boss.rarity", "apotheosis:mythic");
        h.assertTrue("apotheosis:mythic_invader".equals(com.jayptucker.heroesevolved.progression.BossVictories.kind(zombie)),
                "A Mythic Apotheosis invader counts");
        h.assertTrue(net.minecraft.world.entity.EntityType.WITHER.is(com.jayptucker.heroesevolved.progression.BossVictories.COUNTED)
                        && net.minecraft.world.entity.EntityType.ENDER_DRAGON.is(com.jayptucker.heroesevolved.progression.BossVictories.COUNTED)
                        && com.jayptucker.heroesevolved.registry.ModEntities.SYLAR.get().is(com.jayptucker.heroesevolved.progression.BossVictories.COUNTED)
                        && com.jayptucker.heroesevolved.registry.ModEntities.METEOR.get().is(com.jayptucker.heroesevolved.progression.BossVictories.NOT_COUNTED),
                "Every mod's #c:bosses counts, a great meteor does not");

        // A real fight: the Warden, hurt by one player and finished by them.
        var warden = h.spawn(net.minecraft.world.entity.EntityType.WARDEN, new BlockPos(1, 2, 1));
        h.assertTrue("minecraft:warden".equals(com.jayptucker.heroesevolved.progression.BossVictories.kind(warden)), "The Warden counts");
        warden.hurt(p.damageSources().playerAttack(p), 4);
        h.assertTrue(warden.getPersistentData().getList(com.jayptucker.heroesevolved.progression.BossVictories.FIGHTERS,
                net.minecraft.nbt.Tag.TAG_INT_ARRAY).size() == 1, "The boss remembers who fought it");
        warden.hurt(p.damageSources().playerAttack(p), 10_000);
        h.assertTrue(!warden.isAlive() && SkillTreeService.storyPoints(p) == before + 1, "Defeating the Warden gives a skill point");
        h.assertTrue(!com.jayptucker.heroesevolved.progression.BossVictories.defeated(p, "minecraft:warden", Component.literal("Warden")),
                "The same kind again gives nothing");
        for (String kind : List.of("test:a", "test:b", "test:c", "test:d"))
            com.jayptucker.heroesevolved.progression.BossVictories.defeated(p, kind, Component.literal(kind));
        h.assertTrue(SkillTreeService.storyPoints(p) == before + com.jayptucker.heroesevolved.progression.PowerJourney.MAX_BOSS_POINTS
                && p.getData(ModDataAttachments.POWER_JOURNEY).bosses().size() == 5, "Bosses give four points at most, and every kind is remembered");
        var saved = com.jayptucker.heroesevolved.progression.PowerJourney.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,
                p.getData(ModDataAttachments.POWER_JOURNEY)).getOrThrow();
        h.assertTrue(com.jayptucker.heroesevolved.progression.PowerJourney.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow()
                .bosses().contains("minecraft:warden"), "Bosses defeated survive the save");
        zombie.discard();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "progress.evolve")
    public static void level20NeedsTheTrialAsWellAsTheMastery(GameTestHelper h) {
        var p = player(h, ModAbilities.PHASING_ID, 1);
        MasteryService.grantMastery(p, PowerLevels.masteryFor(PowerLevels.EVOLVED) + 10);
        h.assertTrue(PlayerProgressionService.getPowerLevel(p) == 19, "Mastery alone stops at 19");
        h.assertTrue(!PlayerProgressionService.evolved(p), "Not Evolved before the trial");
        int goal = EvolutionTrials.trial("phasing").goal();
        for (int i = 0; i < goal - 1; i++) EvolutionTrials.advance(p, ModAbilities.PHASING_ID);
        h.assertTrue(PlayerProgressionService.getPowerLevel(p) == 19, "One defeat short is still 19");
        EvolutionTrials.advance(p, ModAbilities.TELEPATHY_ID);
        h.assertTrue(EvolutionTrials.progress(p, "phasing") == goal - 1, "Another power's feat must not count");
        EvolutionTrials.advance(p, ModAbilities.PHASING_ID);
        h.assertTrue(PlayerProgressionService.evolved(p) && PlayerProgressionService.getPowerLevel(p) == 20, "Trial plus Mastery Evolves");
        h.assertTrue(SkillTreeService.build(p, ModAbilities.PHASING_ID).earned() == PowerLevels.points(20), "Evolving gives its two points");

        // The other order: trial first, Mastery later.
        var q = player(h, ModAbilities.TIME_MANIPULATION_ID, 1);
        EvolutionTrials.advance(q, ModAbilities.TIME_MANIPULATION_ID);
        h.assertTrue(!PlayerProgressionService.evolved(q), "A finished trial waits for the Mastery");
        MasteryService.grantMastery(q, PowerLevels.masteryFor(PowerLevels.EVOLVED));
        h.assertTrue(PlayerProgressionService.getPowerLevel(q) == 20, "Reaching the Mastery after the trial Evolves");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "progress.bind")
    public static void anyAbilityCanGoOnAnyKey(GameTestHelper h) {
        var p = player(h, ModAbilities.PHASING_ID, 5);
        var earth = ModAbilities.PHASING_ID;
        String primary = Loadout.base(AbilitySlot.PRIMARY);
        try {
            h.assertTrue(SkillTreeService.bind(p, 6, primary), "A core ability can go on key 6");
            var build = SkillTreeService.build(p, earth);
            h.assertTrue(Loadout.binding(build, 6).equals(primary), "Key 6 holds it");
            h.assertTrue(Loadout.binding(build, 1).isEmpty(), "Key 1 is left empty: its default moved");
            h.assertTrue(AbilityUseService.activateKey(p, 1, false) == AbilityUseResult.ACTION_NOT_ASSIGNED, "An empty key casts nothing");
            h.assertTrue(AbilityUseService.activateKey(p, 6, false) == AbilityUseResult.SUCCESS, "Key 6 casts it");

            h.assertTrue(SkillTreeService.bind(p, 2, ""), "A key can be emptied");
            build = SkillTreeService.build(p, earth);
            h.assertTrue(Loadout.binding(build, 2).isEmpty() && Loadout.keyOf(build, Loadout.base(AbilitySlot.SECONDARY)) == 0,
                    "Emptied: Secondary is now only on the wheel");
            h.assertTrue(AbilityUseService.activateAction(p, Loadout.base(AbilitySlot.SECONDARY), false) != AbilityUseResult.ACTION_NOT_ASSIGNED,
                    "The wheel casts an ability that is on no key");

            h.assertTrue(!SkillTreeService.bind(p, 9, primary), "There is no key 9");
            h.assertTrue(!SkillTreeService.bind(p, 3, "phasing_2_5"), "An unlearned skill cannot be bound");
            h.assertTrue(!SkillTreeService.bind(p, 3, "base:NOPE"), "Nonsense is rejected");
            h.assertTrue(AbilityUseService.activateAction(p, "telepathy_0_1", false) == AbilityUseResult.ACTION_NOT_ASSIGNED,
                    "The wheel cannot cast another power's skill");

            SkillTreeService.bind(p, 1, null);
            h.assertTrue(Loadout.binding(SkillTreeService.build(p, earth), 1).equals(primary)
                    && Loadout.keyOf(SkillTreeService.build(p, earth), primary) == 1, "Restoring a default takes it back from key 6");
        } finally {
            CooldownService.clearAll(p);
        }
        h.succeed();
    }

    /**
     * A locked core move is a padlock in the menu and can't be put on a key by hand until its Level (keys 1 to 5 still
     * start on the five core moves); then it can.
     */
    @GameTest(template = "rewind_empty", batch = "progress.lockedbind")
    public static void aLockedCoreMoveCannotBePutOnAKeyUntilItsLevel(GameTestHelper h) {
        var p = player(h, ModAbilities.PHASING_ID, 1);
        var earth = ModAbilities.PHASING_ID;
        String fifth = Loadout.base(AbilitySlot.QUINARY);
        var action = AbilityRegistry.ABILITIES.get(earth).actions().get(AbilitySlot.QUINARY);
        h.assertTrue(!action.definition().isUnlockedAt(PlayerProgressionService.getLevel(p)), "Geokinesis's fifth move is locked at Level 1");
        h.assertTrue(!SkillTreeService.bind(p, 6, fifth), "A locked core move can't go on key 6");
        var build = SkillTreeService.build(p, earth);
        h.assertTrue(Loadout.binding(build, 6).isEmpty() && Loadout.binding(build, 5).equals(fifth),
                "Refused: key 6 stays empty and key 5 keeps its default");
        h.assertTrue(SkillTreeService.bind(p, 6, Loadout.base(AbilitySlot.PRIMARY)), "An unlocked core move still can");
        PlayerProgressionService.setLevel(p, 5);
        h.assertTrue(SkillTreeService.bind(p, 7, fifth), "At its Level it can go on any key");
        h.assertTrue(Loadout.binding(SkillTreeService.build(p, earth), 7).equals(fifth), "Key 7 holds it");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "progress.ranks")
    public static void abilitiesRankUpWithUse(GameTestHelper h) {
        var p = player(h, ModAbilities.PHASING_ID, 5);
        var action = AbilityRegistry.ABILITIES.get(ModAbilities.PHASING_ID).actions().get(AbilitySlot.PRIMARY);
        int cooldown = 200, cost = 40;
        // Fourteen levels past this move's Level 1, the practice discount applies on top of the ranks.
        double practice = 1 - AbilityRanks.levelDiscount(p, action);
        int rankOne = (int) Math.ceil(cost * practice - 1e-9), rankThree = (int) Math.ceil(cost * practice * 0.9 - 1e-9);
        h.assertTrue(AbilityRanks.cooldown(p, ModAbilities.PHASING_ID, action, cooldown) == cooldown, "Rank I is the base");
        for (int i = 0; i < AbilityRanks.RANK_TWO; i++) AbilityRanks.used(p, ModAbilities.PHASING_ID, action);
        h.assertTrue(AbilityRanks.rank(p, ModAbilities.PHASING_ID, action) == 2, "25 uses is Rank II");
        h.assertTrue(AbilityRanks.cooldown(p, ModAbilities.PHASING_ID, action, cooldown) == 180
                && AbilityRanks.energy(p, ModAbilities.PHASING_ID, action, cost) == rankOne, "Rank II: 10% faster, same stamina");
        for (int i = AbilityRanks.RANK_TWO; i < AbilityRanks.RANK_THREE; i++) AbilityRanks.used(p, ModAbilities.PHASING_ID, action);
        h.assertTrue(AbilityRanks.cooldown(p, ModAbilities.PHASING_ID, action, cooldown) == 160
                && AbilityRanks.energy(p, ModAbilities.PHASING_ID, action, cost) == rankThree, "Rank III: 20% faster, 10% cheaper");
        h.assertTrue(p.getData(ModDataAttachments.POWER_JOURNEY).uses("telepathy", action.definition().id().getPath()) == 0,
                "Uses belong to one power");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "progress.story")
    public static void storyNotesGiveOnePointEach(GameTestHelper h) {
        var p = player(h, ModAbilities.PHASING_ID, 1);
        var build = SkillTreeService.build(p, ModAbilities.PHASING_ID);
        int before = SkillCatalog.available("phasing", build, SkillTreeService.storyPoints(p));
        long mastery = PlayerProgressionService.getData(p).mastery();
        h.assertTrue(StoryDiscoveries.found(p, BunkerLogs.lockdown()), "A new note is a discovery");
        h.assertTrue(!StoryDiscoveries.found(p, BunkerLogs.lockdown()), "The same note twice is not");
        h.assertTrue(SkillCatalog.available("phasing", build, SkillTreeService.storyPoints(p)) == before + 1, "It gives a skill point");
        h.assertTrue(PlayerProgressionService.getData(p).mastery() == mastery + StoryDiscoveries.MASTERY, "And some Mastery");

        ItemStack forged = new ItemStack(Items.WRITTEN_BOOK);
        forged.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("For Claire"),
                p.getGameProfile().getName(), 0, List.of(Filterable.passThrough((Component) Component.literal("hi"))), true));
        h.assertTrue(!StoryDiscoveries.found(p, forged), "A book the player signed themself is not a story note");

        for (String title : StoryDiscoveries.NOTES.keySet()) {
            ItemStack note = new ItemStack(Items.WRITTEN_BOOK);
            note.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title),
                    StoryDiscoveries.NOTES.get(title), 0, List.of(), true));
            StoryDiscoveries.found(p, note);
        }
        h.assertTrue(SkillTreeService.storyPoints(p) == 3, "Story points stop at three (December 2026; it was eight, then four)");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "progress.story")
    public static void journalTracksTheSignalSeparatelyFromRecords(GameTestHelper h) {
        h.assertTrue(StoryDiscoveries.ORDER.size() == StoryDiscoveries.NOTES.size()
                && StoryDiscoveries.ORDER.stream().allMatch(note -> note.author().equals(StoryDiscoveries.NOTES.get(note.title()))),
                "Every note appears once in story order, with its author");
        var p = player(h, ModAbilities.PHASING_ID, 1);
        int currentRecords = StoryDiscoveries.journalTotal(p);
        // Five in the bunker (orientation, lockdown, Noah's note with his Nullifier, the assay, the testimony), and in the
        // ruins Isaac's note, the survivors' tales, and Claire's note home with her days up top.
        int ruins = 1 + StoryDiscoveries.RUIN_TALES.size() + 1 + com.jayptucker.heroesevolved.story.bunker.ClaireJournals.DAYS.size();
        h.assertTrue(currentRecords == 5 + ruins, "A new Journal counts the bunker's records and the ruins' notes: " + currentRecords);
        for (var note : StoryDiscoveries.ORDER) {
            if (note.place() == StoryDiscoveries.Place.BUNKER) discover(p, note.title());
        }
        String lead = StoryLead.next(p);
        h.assertTrue(lead.contains("receiver") || lead.contains("relay ruins"), "The signal is the campaign lead: " + lead);

        discover(p, "Dad");
        h.assertTrue(StoryLead.next(p).equals(lead), "Finding a ruin record leaves the current objective in place");
        List<String> recovered = StoryDiscoveries.recovered(p);
        h.assertTrue(recovered.equals(List.of("Stasis Wing: Orientation", "Lockdown Order 7", "Dad",
                        "If One Wakes Wrong", "Assay: Helixite", StoryDiscoveries.SIGNAL_TESTIMONY)),
                "The journal lists records in story order, not the order they were found: " + recovered);
        discover(p, "For Claire");
        h.assertTrue(StoryDiscoveries.journalTotal(p) == currentRecords + 1
                        && StoryDiscoveries.recovered(p).contains("For Claire"),
                "An archived bunker record remains discoverable and adds to the player's Journal total");

        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.PHASING_ID));
        h.assertTrue(StoryLead.next(p).equals(lead), "The rescue is available before a power awakens");
        h.succeed();
    }

    private static void discover(ServerPlayer p, String title) {
        p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY).discover(title));
    }

    @GameTest(template = "rewind_empty", batch = "progress.mastery")
    public static void usingThePowerOnSomethingEarnsMastery(GameTestHelper h) {
        var p = player(h, ModAbilities.PHASING_ID, 1);
        var enemy = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(5, 2, 5));
        long start = PlayerProgressionService.getData(p).mastery();
        MasteryService.awardPowerHit(p, enemy, 10);
        h.assertTrue(PlayerProgressionService.getData(p).mastery() == start, "A plain hit without the power earns nothing");
        MasteryService.markPowerUse(p, ModAbilities.PHASING_ID);
        MasteryService.awardPowerHit(p, enemy, 10);
        h.assertTrue(PlayerProgressionService.getData(p).mastery() == start + 5, "A power hit earns one per two damage");
        MasteryService.awardPowerHit(p, enemy, 10);
        h.assertTrue(PlayerProgressionService.getData(p).mastery() == start + 5, "Hits are counted at most twice a second");
        MasteryService.awardRescue(p, 15);
        h.assertTrue(PlayerProgressionService.getData(p).mastery() == start + 20, "Saving someone earns Mastery");
        MasteryService.forgetPlayer(p.getUUID());
        enemy.discard();
        h.succeed();
    }
}
