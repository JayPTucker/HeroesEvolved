package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.asylum.Asylum;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.company.Investigation;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.network.AdminStatePayload.EventEntry;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.sylar.SylarDuel;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import com.mojang.datafixers.util.Either;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Trello #229: monsters keep pace with the players near them (MobScaling). The average Power Level (no power counts 0),
 * fixed when the mob appears; more health and harder blows but never a stronger blast; only hostile mobs that appear
 * by themselves; the kind's own health for Mastery and the awakenings' kill line; the console row and the command.
 * Settings are changed and put back inside one tick, so tests running beside these never see them.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MobScalingGameTests {
    private static final float EPSILON = 1e-3F;

    private static ServerPlayer player(GameTestHelper h, int powerLevel) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "mob-scaling"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        if (powerLevel > 0) {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.PHASING_ID).unlock(ModAbilities.PHASING_ID));
            PlayerProgressionService.setPowerLevel(p, powerLevel);
        }
        return p;
    }

    /** A skeleton (always 20 health, no random bonus) that appeared this way; null leaves it with no spawn reason. */
    private static Skeleton skeleton(GameTestHelper h, MobSpawnType type) { return skeleton(h, h.getLevel(), type); }
    private static Skeleton skeleton(GameTestHelper h, ServerLevel level, MobSpawnType type) {
        Skeleton mob = EntityType.SKELETON.create(level);
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4))));
        if (type != null) mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), type, null);
        return mob;
    }

    private static <T extends Mob> T appeared(GameTestHelper h, EntityType<T> kind, MobSpawnType type) {
        ServerLevel level = h.getLevel();
        T mob = kind.create(level);
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4))));
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        if (type != null) mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), type, null);
        return mob;
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) < EPSILON; }

    @GameTest(template = "rewind_empty", batch = "combat.mobscaling")
    public static void theAverageLevelNearbyDecidesAndNoPowerCountsZero(GameTestHelper h) {
        ServerPlayer ten = player(h, 10), five = player(h, 5), none = player(h, 0), twenty = player(h, 20);
        h.assertTrue(MobScaling.levelOf(ten) == 10 && MobScaling.levelOf(none) == 0, "A power counts its Level; no power counts 0");
        h.assertTrue(near(MobScaling.average(List.of(ten, five)), 7.5F), "A Level 10 and a Level 5 meet something in between");
        h.assertTrue(near(MobScaling.average(List.of(ten, none)), 5), "A Level 10 with a friend who has no power meets a Level 5's monsters");
        h.assertTrue(near(MobScaling.average(List.of(ten)), 10) && MobScaling.average(List.of()) == 0, "Alone, their own Level; nobody, none");

        Skeleton alone = skeleton(h, MobSpawnType.NATURAL), together = skeleton(h, MobSpawnType.NATURAL);
        MobScaling.apply(alone, List.of(ten));
        MobScaling.apply(together, List.of(ten, none));
        h.assertTrue(near(alone.getMaxHealth(), 30) && near(alone.getHealth(), 30), "Level 10 alone: half again the health, and full: " + alone.getMaxHealth());
        h.assertTrue(near(together.getMaxHealth(), 25), "Level 10 with a powerless friend: a quarter more: " + together.getMaxHealth());
        h.assertTrue(near(MobScaling.of(alone).damage(), 1.25F) && near(MobScaling.of(together).damage(), 1.125F), "Damage a quarter and an eighth more");

        // Fixed when it appears: joining the world again (a chunk reloading) or a stronger player arriving changes nothing.
        MobScaling.join(new EntityJoinLevelEvent(together, h.getLevel()));
        h.assertTrue(near(together.getMaxHealth(), 25) && near(MobScaling.of(together).level(), 5), "Saved on the mob, decided once");
        MobScaling.apply(together, List.of(twenty));
        MobScaling.apply(together, List.of(ten, none));
        h.assertTrue(near(together.getMaxHealth(), 25), "Re-applying replaces the modifier rather than stacking it");
        MobScaling.clear(together);
        h.assertTrue(near(together.getMaxHealth(), 20) && !MobScaling.decided(together), "Clearing gives back its kind's health");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "combat.mobscaling")
    public static void levelTwentyIsCappedAndTheServerSetsTheStrength(GameTestHelper h) {
        h.assertTrue(near(MobScaling.healthScale(20, 1), 2) && near(MobScaling.damageScale(20, 1), 1.5F), "Level 20: twice the health, half again the damage");
        h.assertTrue(near(MobScaling.healthScale(35, 1), 2) && near(MobScaling.healthScale(-4, 1), 1), "Levels past 20 or below 0 count as 20 or 0");
        h.assertTrue(near(MobScaling.healthScale(20, 2), 3) && near(MobScaling.damageScale(20, 2), 2)
                && near(MobScaling.healthScale(20, 9), 3), "Strength 2 at most: three times the health, twice the damage");
        h.assertTrue(near(MobScaling.healthScale(20, .5), 1.5F) && near(MobScaling.healthScale(20, 0), 1), "Half strength halves it; 0 is none");

        var on = HeroesEvolvedConfig.COMMON.mobLevelScaling;
        boolean was = on.get();
        try {
            on.set(false);
            MobScaling.Scale off = MobScaling.scaleFor(20);
            h.assertTrue(!off.scaled() && near(off.level(), 20), "Switched off, a mob is decided but not scaled");
        } finally {
            on.set(was);
        }
        h.assertTrue(MobScaling.scaleFor(20).scaled(), "and on again, it is");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "combat.mobscaling")
    public static void aScaledMobHitsHarderButItsBlastsDoNot(GameTestHelper h) {
        Skeleton archer = skeleton(h, MobSpawnType.NATURAL);
        MobScaling.apply(archer, new MobScaling.Scale(20, 2, 1.5F));
        Pig pig = h.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
        try {
            pig.hurt(h.getLevel().damageSources().mobAttack(archer), 4);
            h.assertTrue(near(pig.getHealth(), 4), "Its blow lands half again as hard: 10 - 6, not " + pig.getHealth());
            pig.setHealth(10);
            pig.invulnerableTime = 0;
            pig.hurt(h.getLevel().damageSources().explosion(archer, archer), 4);
            h.assertTrue(near(pig.getHealth(), 6), "A blast it causes is not scaled: 10 - 4, not " + pig.getHealth());
            pig.setHealth(10);
            pig.invulnerableTime = 0;
            Skeleton plain = skeleton(h, MobSpawnType.NATURAL);
            pig.hurt(h.getLevel().damageSources().mobAttack(plain), 4);
            h.assertTrue(near(pig.getHealth(), 6), "An unscaled mob hits as its kind does");
        } finally {
            pig.discard();
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "combat.mobscaling")
    public static void onlyHostileMobsThatAppearByThemselvesScale(GameTestHelper h) {
        for (MobSpawnType type : new MobSpawnType[]{MobSpawnType.NATURAL, MobSpawnType.CHUNK_GENERATION, MobSpawnType.STRUCTURE,
                MobSpawnType.PATROL, MobSpawnType.SPAWNER, MobSpawnType.TRIAL_SPAWNER, MobSpawnType.REINFORCEMENT, MobSpawnType.JOCKEY})
            h.assertTrue(MobScaling.eligible(skeleton(h, type)), "A monster that appeared by " + type + " scales");
        for (MobSpawnType type : new MobSpawnType[]{MobSpawnType.COMMAND, MobSpawnType.SPAWN_EGG, MobSpawnType.MOB_SUMMONED,
                MobSpawnType.CONVERSION, MobSpawnType.BREEDING, MobSpawnType.DISPENSER, MobSpawnType.BUCKET, MobSpawnType.TRIGGERED})
            h.assertTrue(!MobScaling.eligible(skeleton(h, type)), "One that appeared by " + type + " does not");
        h.assertTrue(!MobScaling.eligible(skeleton(h, null)), "Nor one placed with no spawn reason (a test's, a split slime)");
        // A spawner entry with more than an id (a modded dungeon's) never calls finalizeSpawn; the event still names the spawner.
        Skeleton dungeon = skeleton(h, null);
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        MobScaling.spawner(new FinalizeSpawnEvent(dungeon, h.getLevel(), at.getX(), at.getY(), at.getZ(), h.getLevel().getCurrentDifficultyAt(at),
                MobSpawnType.SPAWNER, null, Either.left(new SpawnerBlockEntity(at, Blocks.SPAWNER.defaultBlockState()))));
        h.assertTrue(dungeon.getSpawnType() == null && MobScaling.eligible(dungeon), "A spawner's mob left with no spawn reason still scales");
        h.assertTrue(!MasteryService.rewardable(dungeon) && MasteryService.rewardable(skeleton(h, null)),
                "and, like any spawner's mob, pays no Mastery (a plain unexplained one still does)");
        h.assertTrue(!MobScaling.eligible(appeared(h, EntityType.PILLAGER, MobSpawnType.EVENT)),
                "An event's monster outside a raid keeps its numbers (the blackout's, the Company's)");
        h.assertTrue(!MobScaling.eligible(appeared(h, EntityType.PIG, MobSpawnType.NATURAL))
                && !MobScaling.eligible(appeared(h, EntityType.VILLAGER, MobSpawnType.NATURAL)), "Animals and villagers never");
        h.assertTrue(!MobScaling.eligible(appeared(h, EntityType.WITHER, MobSpawnType.NATURAL))
                && !MobScaling.eligible(appeared(h, EntityType.WARDEN, MobSpawnType.NATURAL)), "Bosses never: they scale by their party");

        // The new world is a world, not one of our places: its wild monsters keep up too (they never did, by accident).
        for (var there : List.of(NewWorld.WORLD, NewWorld.NETHER, NewWorld.END)) {
            h.assertTrue(MobScaling.eligible(skeleton(h, h.getLevel().getServer().getLevel(there), MobSpawnType.NATURAL)), "A wild monster in " + there.location() + " scales");
        }
        h.assertTrue(!MobScaling.eligible(skeleton(h, h.getLevel().getServer().getLevel(Asylum.DIMENSION), MobSpawnType.NATURAL)),
                "One in a place of ours doesn't");

        // Appearing in a world with nobody near: decided, at no level, its kind's own health.
        Skeleton lone = skeleton(h, MobSpawnType.NATURAL);
        h.getLevel().addFreshEntity(lone);
        try {
            h.assertTrue(MobScaling.decided(lone) && !MobScaling.of(lone).scaled() && near(lone.getMaxHealth(), 20),
                    "With no player near it is decided once, unscaled");
        } finally {
            lone.discard();
        }
        h.succeed();
    }

    /**
     * Barry's check (December 2026): what our own code makes keeps pace too. A Company agent is scaled where he is sent,
     * a summon takes its summoner's scale, and Sylar in his Collection is sized by his fighters' powers and levels, not
     * their number. Its own batch: a Level 20 stands in the level (MobScaling.party reads the level's players), so no
     * test beside it may meet him.
     */
    @GameTest(template = "rewind_empty", batch = "combat.mobscaling.paths")
    public static void ourOwnFightersKeepPaceToo(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer twenty = player(h, 20), none = player(h, 0);
        twenty.setGameMode(GameType.SURVIVAL);
        none.setGameMode(GameType.SURVIVAL);
        level.addNewPlayer(twenty);
        BlockPos bell = h.absolutePos(new BlockPos(6, 2, 6));
        level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        List<Entity> made = new java.util.ArrayList<>();
        try {
            CompanyAttention.raise(twenty, 30, null, "test");
            Investigation op = Investigation.start(level, twenty, h.absolutePos(new BlockPos(5, 2, 5)), bell,
                    Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1))));
            h.assertTrue(op != null && op.agent() != null, "The Company sends a man");
            h.assertTrue(near(op.agent().getMaxHealth(), 40) && near(MobScaling.of(op.agent()).damage(), 1.5F),
                    "A Company agent sent among Level 20s has twice his 20 health and hits half again as hard: " + op.agent().getMaxHealth());

            Evoker evoker = appeared(h, EntityType.EVOKER, MobSpawnType.NATURAL);
            MobScaling.apply(evoker, new MobScaling.Scale(10, 1.5F, 1.25F));
            Vex vex = appeared(h, EntityType.VEX, MobSpawnType.MOB_SUMMONED), stray = appeared(h, EntityType.VEX, MobSpawnType.MOB_SUMMONED);
            vex.setOwner(evoker);
            level.addFreshEntity(vex);
            level.addFreshEntity(stray);
            made.add(vex);
            made.add(stray);
            h.assertTrue(near(vex.getMaxHealth(), 21) && near(MobScaling.of(vex).damage(), 1.25F),
                    "An evoker's vex takes its evoker's scale, not the Level 20 standing by: " + vex.getMaxHealth());
            h.assertTrue(!MobScaling.of(stray).scaled() && near(stray.getMaxHealth(), 14), "A summon with no scaled summoner stays its kind");

            SylarEntity sylar = ModEntities.SYLAR.get().create(level);
            sylar.setPos(h.absolutePos(new BlockPos(3, 2, 6)).getCenter());
            level.addFreshEntity(sylar);
            made.add(sylar);
            sylar.begin(List.of(twenty), true);
            float strong = sylar.getMaxHealth();
            sylar.begin(List.of(none), true);
            float plain = sylar.getMaxHealth();
            h.assertTrue(near(strong, (float) SylarEntity.BASE_HEALTH * BossScaling.healthScale(BossScaling.strength(true, 20, SylarDuel.baseline())))
                    && near(plain, (float) SylarEntity.BASE_HEALTH * BossScaling.healthScale(BossScaling.UNGIFTED)) && strong > plain,
                    "One Level 20 meets a tougher Sylar than one fighter with no power: " + strong + " vs " + plain);
            h.succeed();
        } finally {
            CompanyOps.callOffAll();
            CompanyAttention.forget(twenty);
            level.removePlayerImmediately(twenty, Entity.RemovalReason.DISCARDED);
            VillageMemory.forget(level, bell);
            for (Entity e : made) e.discard();
        }
    }

    @GameTest(template = "rewind_empty", batch = "combat.mobscaling")
    public static void masteryAndAwakeningsReadTheKindsOwnHealth(GameTestHelper h) {
        ServerPlayer plain = player(h, 10), tough = player(h, 10);
        Pillager ordinary = appeared(h, EntityType.PILLAGER, null), scaled = appeared(h, EntityType.PILLAGER, null);
        ordinary.setPos(plain.position());
        scaled.setPos(tough.position());
        MobScaling.apply(scaled, new MobScaling.Scale(20, 2, 1.5F));
        h.assertTrue(near(scaled.getMaxHealth(), 48) && near(MobScaling.unscaledMaxHealth(scaled), 24), "Twice a pillager's 24, its kind's own 24");

        long before = PlayerProgressionService.getData(plain).mastery(), toughBefore = PlayerProgressionService.getData(tough).mastery();
        MasteryService.awardHostileMobKill(plain, ordinary);
        MasteryService.awardHostileMobKill(tough, scaled);
        long gotPlain = PlayerProgressionService.getData(plain).mastery() - before, gotTough = PlayerProgressionService.getData(tough).mastery() - toughBefore;
        h.assertTrue(gotPlain > 0 && gotPlain == gotTough, "A tougher pillager gives a pillager's Mastery: " + gotPlain + " vs " + gotTough);

        scaled.setHealth(45);
        h.assertTrue(Danger.lethal(scaled), "A waking power still cuts down a toughened pillager (45 of 48 is under twice the line)");
        h.assertTrue(!Danger.lethal(appeared(h, EntityType.RAVAGER, null)), "but not a ravager");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "combat.mobscaling")
    public static void theConsoleAndTheCommandChangeItAndReset(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var on = HeroesEvolvedConfig.COMMON.mobLevelScaling;
        var strength = HeroesEvolvedConfig.COMMON.mobLevelScalingStrength;
        boolean wasOn = on.get();
        double wasStrength = strength.get();
        MobScalingSettings.writes = false;
        try {
            on.set(true);
            strength.set(1.0);
            EventEntry row = AdminEvents.describe(server, null).stream().filter(e -> e.id().equals(AdminEvents.MOB_SCALING)).findFirst().orElseThrow();
            h.assertTrue(!row.active() && row.canStart() && row.starts().equals(List.of("Scaling: on > off", "Strength: 1.00 > 0.75", "Strength: 1.00 > 1.25")),
                    "The row needs no player; each button says what a click does: " + row.starts());
            h.assertTrue(row.status().contains("x2.00 health") && row.status().contains("Select a player"), "Its status gives Level 20's numbers: " + row.status());
            h.assertTrue(AdminEvents.setting(AdminEvents.MOB_SCALING), "Cancel all events leaves it alone");

            h.assertTrue(AdminEvents.start(server, null, AdminEvents.MOB_SCALING, 0).contains("off") && !MobScaling.enabled(), "Switched off");
            AdminEvents.start(server, null, AdminEvents.MOB_SCALING, 0);
            h.assertTrue(MobScaling.enabled(), "and on");
            AdminEvents.start(server, null, AdminEvents.MOB_SCALING, 2);
            h.assertTrue(near((float) MobScaling.strength(), 1.25F) && MobScalingSettings.changed(), "Stronger steps 1 to 1.25");
            strength.set(2.0);
            h.assertTrue(AdminEvents.start(server, null, AdminEvents.MOB_SCALING, 2).contains("already"), "2 is the most");
            h.assertTrue(AdminEvents.cancel(server, null, AdminEvents.MOB_SCALING).contains("defaults")
                    && MobScaling.enabled() && near((float) MobScaling.strength(), 1) && !MobScalingSettings.changed(), "Reset puts back on, strength 1");

            var source = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(source, "heroesevolved mobscaling strength 0.5");
            h.assertTrue(near((float) MobScaling.strength(), .5F), "The command sets the strength");
            server.getCommands().performPrefixedCommand(source, "heroesevolved mobscaling off");
            h.assertTrue(!MobScaling.enabled(), "and switches it off");
            server.getCommands().performPrefixedCommand(source, "heroesevolved mobscaling defaults");
            h.assertTrue(MobScaling.enabled() && near((float) MobScaling.strength(), 1), "and puts the defaults back");

            ServerPlayer p = player(h, 12);
            h.assertTrue(MobScalingSettings.status(p).contains("near mob-scaling"), "With a player chosen it says what a monster near them would get");
            Skeleton s = skeleton(h, MobSpawnType.NATURAL);
            MobScaling.apply(s, List.of(p));
            h.assertTrue(MobScalingSettings.inspect(s).contains("Power Level of 12.0") && MobScalingSettings.inspect(s).contains("32 of 20"),
                    "Looking at a mob says what it was given: " + MobScalingSettings.inspect(s));
        } finally {
            on.set(wasOn);
            strength.set(wasStrength);
            MobScalingSettings.writes = true;
        }
        h.succeed();
    }
}
