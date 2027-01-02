package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.formula.FormulaService;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.newpower.Choices;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.Crossing;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.newworld.NewWorldGameTests;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;

/**
 * Who Worldwalking goes to and how it wakes: the player who had Space-Time carries the shards, it sleeps in them once they
 * are on their feet in the new world, and it wakes when their heart stops: for anything about to kill them, never for
 * anybody else, or by itself at the dawn after their first night. Then what the stopped heart does, tick by tick.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WakingGameTests {
    /** From the last beat to the heart going on, with a little to spare. */
    private static final int OVER = WAKE_CUT + WAKE_ON + 4;

    /** Whoever carried the shards before a test, put back after it. */
    private record Before(MinecraftServer server, UUID bearer, String name, boolean chosen, boolean heard) {
        static Before of(GameTestHelper h) {
            MinecraftServer server = h.getLevel().getServer();
            NewWorldData data = NewWorldData.get(server);
            Before was = new Before(server, data.bearer(), data.bearerName(), WalkerData.get(server).chosen(), data.heard());
            data.bearer(null, "");
            WalkerData.get(server).chosen(false);
            return was;
        }
        void back() {
            NewWorldData.get(server).bearer(bearer, name);
            NewWorldData.get(server).heard(heard);
            WalkerData.get(server).chosen(chosen);
            PowerOwnershipSavedData.get(server).release(NewPowers.WORLDWALKING);
            PowerOwnershipSavedData.get(server).release(ModAbilities.TIME_MANIPULATION_ID);
        }
    }

    /** For other tests: nobody has the shards, nobody has ever said whose they are, and nobody's power is settled. What it returns puts back who had them. */
    public static Runnable nobodys(GameTestHelper h) {
        com.jayptucker.heroesevolved.newpower.Choices.clearAll(h.getLevel().getServer());
        return Before.of(h)::back;
    }

    /** A hero in whom it only sleeps. */
    private static NewHero sleeper(GameTestHelper h, boolean real) {
        NewHero hero = new NewHero(h, NewPowers.WORLDWALKING, 1, real);
        hero.p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(NewPowers.WORLDWALKING));
        Danger.forgetWater();
        return hero;
    }
    private static void clean(NewHero hero) {
        PowerIntroService.cancel(hero.p);
        PowerIntroService.forget(hero.p);
        AwakeningService.forget(hero.p);
        PowerOwnershipTestSupport.release(hero.p);
        hero.clean();
    }
    private static boolean asleep(ServerPlayer p) { return PlayerAbilityService.getData(p).ability(NewPowers.WORLDWALKING).filter(a -> !a.isUnlocked()).isPresent(); }
    private static boolean awake(ServerPlayer p) { return PlayerAbilityService.getData(p).ability(NewPowers.WORLDWALKING).filter(a -> a.isUnlocked()).isPresent(); }
    private static void has(ServerPlayer p, net.minecraft.resources.ResourceLocation power) { p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(power)); }

    // ---- Whose they are

    /** The sword burst: they go to whoever has Space-Time, whoever held it; without one in the world, by who held the sword. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.bearer_time")
    public static void theShardsGoToWhoeverHadSpaceTime(GameTestHelper h) {
        Before was = Before.of(h);
        var server = h.getLevel().getServer();
        NewHero stabber = new NewHero(h, ModAbilities.PYROKINESIS_ID, 5, true), time = new NewHero(h, ModAbilities.TIME_MANIPULATION_ID, 5, true);
        try {
            PowerOwnershipSavedData.get(server).claim(ModAbilities.TIME_MANIPULATION_ID, time.p.getUUID());
            Bearer.decide(server, stabber.p, true, List.of(stabber.p));
            h.assertTrue(Bearer.is(time.p) && !Bearer.is(stabber.p), "Somebody else struck, with Hiro's sword: still whoever has Space-Time");
            Bearer.decide(server, stabber.p, true, List.of(stabber.p));
            h.assertTrue(Bearer.is(time.p), "Decided once");
            NewWorldData.get(server).bearer(null, "");
            // Two of them (a shared power): the one who struck.
            has(stabber.p, ModAbilities.TIME_MANIPULATION_ID);
            Bearer.decide(server, stabber.p, false, List.of());
            h.assertTrue(Bearer.is(stabber.p), "Two with Space-Time: the one who struck");
        } finally {
            stabber.clean(); time.clean();
            PowerOwnershipTestSupport.release(stabber.p); PowerOwnershipTestSupport.release(time.p);
            was.back();
        }
        h.succeed();
    }

    /**
     * Crossing with Space-Time takes the power, remembers the bed, and gives them the shards even from someone who never had
     * it; on their feet with nothing, at the first beat, Worldwalking goes to sleep in them; and at the dawn after a whole
     * night their heart stops by itself, but not while they are in the middle of something.
     */
    @GameTest(template = "rewind_empty", batch = "worldwalking.crossing", timeoutTicks = 200)
    public static void itSleepsInWhoeverCrossedWithSpaceTimeAndWakesAtDawn(GameTestHelper h) {
        NewWorldGameTests.clean(h);
        Before was = Before.of(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 12), other = EndBattleGameTests.player(h, 12);
        Runnable clean = () -> {
            for (ServerPlayer one : List.of(p, other)) {
                PowerIntroService.cancel(one); PowerIntroService.forget(one); AwakeningService.forget(one); WorldwalkingService.forget(one);
                WalkerData.get(server).all().remove(one.getUUID());
                PowerOwnershipTestSupport.release(one);
            }
            was.back();
            NewWorldGameTests.clean(h);
            EndBattleGameTests.clean(h);
        };
        try {
            BlockPos bed = new BlockPos(40, 70, -12);
            has(p, ModAbilities.TIME_MANIPULATION_ID);
            p.setRespawnPosition(Level.OVERWORLD, bed, 0, true, false);
            NewWorldData.get(server).bearer(other.getUUID(), "SealTester");
            SteelHearts.settle(other);
            h.assertTrue(other.getMaxHealth() == 16, "Whoever has the shards has the steel");
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
            // (A game-test player is in no list, so nobody looks them over once a second.)
            SteelHearts.settle(other);
            h.assertTrue(p.getMaxHealth() == 16 && other.getMaxHealth() == 20, "and it goes with them: " + p.getMaxHealth() + ", " + other.getMaxHealth());
            NewWorldTestSupport.landed();
            WalkerData.Walker w = WalkerData.get(server).of(p.getUUID());
            h.assertTrue(Bearer.is(p) && !PlayerAbilityService.getData(p).hasAssignedPower(), "The shards are theirs, and Space-Time is gone");
            h.assertTrue(GlobalPos.of(Level.OVERWORLD, bed).equals(w.home), "Where they slept is remembered: " + w.home);
            h.assertTrue(Bearer.hadTime(server, p.getUUID()) && !Bearer.hadTime(server, other.getUUID()), "and what they had");

            // On their feet, a little after: the first beat, and it lies down in them.
            long now = server.overworld().getGameTime();
            Bearer.clear();
            Bearer.tick(p, now);
            h.assertTrue(!PlayerAbilityService.getData(p).hasAssignedPower(), "Not the moment they land");
            Bearer.tick(p, now + 5000);
            h.assertTrue(asleep(p) && w.given == Days.clock(p.serverLevel()) && NewWorldData.get(server).heard(), "At the first beat it goes to sleep in them");
            h.assertTrue(PowerOwnershipSavedData.get(server).owner(NewPowers.WORLDWALKING).filter(p.getUUID()::equals).isPresent(), "and is nobody else's");
            h.assertTrue(!PowerIntroService.isActive(p), "It doesn't wake by being given");

            // Nothing in a syringe wakes it.
            ItemStack vial = new ItemStack(ModItems.FORMULA_VIAL.get());
            vial.set(ModItems.BLOOD_PURITY.get(), new com.jayptucker.heroesevolved.formula.BloodPurity(true, 1, "test"));
            h.assertTrue(FormulaService.inject(p, p, vial, 0) == FormulaService.Injection.NOTHING_LEFT && !vial.isEmpty() && asleep(p), "The Formula does nothing, and is kept");

            // Dawn after a whole night: not while they are in the air, nor before it.
            p.setOnGround(true);
            w.given = 0;
            long dawn = Bearer.dawn(0);
            h.assertTrue(dawn == Days.DAY && Bearer.dawn(20_000) == 2 * Days.DAY, "The first dawn at least most of a night away: " + dawn);
            long clock = server.overworld().getDayTime();
            try {
                server.overworld().setDayTime(dawn - 40);
                Bearer.tick(p, now + 5010);
                h.assertTrue(asleep(p), "Not before the dawn");
                server.overworld().setDayTime(dawn + 40);
                p.setOnGround(false);
                Bearer.tick(p, now + 5020);
                h.assertTrue(asleep(p), "Not in mid-air");
                p.setOnGround(true);
                Bearer.tick(p, now + 5030);
            } finally { server.overworld().setDayTime(clock); }
            h.assertTrue(awake(p) && PowerIntroService.isActive(p), "Standing still at dawn, their heart stops, and it wakes");
            Bearer.tick(p, now + 5040);
            h.assertTrue(w.woke, "and that is kept");
        } catch (RuntimeException | AssertionError failure) { clean.run(); throw failure; }
        clean.run();
        h.succeed();
    }

    /** The console sends a Space-Time player across with no last cut: the shards are theirs, as nobody's choice; undone, all of it is. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.undone")
    public static void undoingAConsolesCrossingTakesTheShardsBack(GameTestHelper h) {
        NewWorldGameTests.clean(h);
        Before was = Before.of(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        // (Another test may have left time cracked; then the shards came of a last cut, and stay.)
        com.jayptucker.heroesevolved.time.TimeCrack.mend(server);
        try {
            has(p, ModAbilities.TIME_MANIPULATION_ID);
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
            NewWorldTestSupport.landed();
            h.assertTrue(Bearer.is(p) && p.getMaxHealth() == 16 && !WalkerData.get(server).chosen(), "The blade went into them, and nobody chose it");
            // Awake by the time it is undone.
            has(p, NewPowers.WORLDWALKING);
            WalkerData.get(server).of(p.getUUID()).woke = true;
            h.assertTrue(com.jayptucker.heroesevolved.newworld.NewWorldAdmin.undo(p).contains("undone"), "Undone");
            h.assertTrue(NewWorldData.get(server).bearer() == null && p.getMaxHealth() == 20, "Nobody has the shards, and their hearts are their own");
            h.assertTrue(PlayerAbilityService.getData(p).ability(ModAbilities.TIME_MANIPULATION_ID).isPresent() && !awake(p), "Space-Time is back, and Worldwalking gone");
        } finally {
            AwakeningService.forget(p); WorldwalkingService.forget(p);
            WalkerData.get(server).all().remove(p.getUUID());
            PowerOwnershipTestSupport.release(p);
            was.back();
            NewWorldGameTests.clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /** Someone who crossed with Space-Time before this rule claims the shards at login, unless they have woken, or an admin chose. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.claims")
    public static void aSpaceTimePlayerClaimsTheShardsWhenTheyJoin(GameTestHelper h) {
        NewWorldGameTests.clean(h);
        Before was = Before.of(h);
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        WalkerData walkers = WalkerData.get(server);
        NewHero had = sleeper(h, true), without = sleeper(h, true);
        try {
            had.p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            NewWorldTestSupport.crossed(server, had.p.getUUID(), "had", ModAbilities.TIME_MANIPULATION_ID);
            NewWorldTestSupport.crossed(server, without.p.getUUID(), "without", ModAbilities.PYROKINESIS_ID);

            // Asleep in someone else: it leaves them.
            data.bearer(without.p.getUUID(), "without");
            walkers.of(without.p.getUUID()).given = 5;
            Bearer.login(without.p);
            h.assertTrue(Bearer.is(without.p) && asleep(without.p), "Their own login changes nothing");
            Bearer.login(had.p);
            h.assertTrue(Bearer.is(had.p) && !PlayerAbilityService.getData(without.p).hasAssignedPower(), "The Space-Time player has them now, and nothing sleeps in the other");

            // Awake in someone else: it stays theirs, and even the console leaves it be.
            data.bearer(without.p.getUUID(), "without");
            has(without.p, NewPowers.WORLDWALKING);
            walkers.of(without.p.getUUID()).woke = true;
            Bearer.login(had.p);
            h.assertTrue(Bearer.is(without.p), "Awake in someone: theirs for good");
            Bearer.set(server, had.p);
            h.assertTrue(Bearer.is(without.p) && awake(without.p), "The console says so too, and moves nothing");
            without.p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            walkers.of(without.p.getUUID()).woke = false;

            // The console's choice is kept.
            Bearer.set(server, without.p);
            Bearer.login(had.p);
            h.assertTrue(Bearer.is(without.p), "An admin chose: a login doesn't undo it");
        } finally {
            NewWorldTestSupport.forget(server, had.p.getUUID()); NewWorldTestSupport.forget(server, without.p.getUUID());
            walkers.all().remove(had.p.getUUID()); walkers.all().remove(without.p.getUUID());
            clean(had); clean(without);
            was.back();
        }
        h.succeed();
    }

    /** The console decided: Worldwalking set for somebody, another power set for the Space-Time player, or four marked with nobody who had Space-Time. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.set")
    public static void theShardsGoWhereTheConsoleSetThem(GameTestHelper h) {
        NewWorldGameTests.clean(h);
        Before was = Before.of(h);
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        WalkerData walkers = WalkerData.get(server);
        // (Another test's player with Space-Time, still in the server's list, would have as good a claim to the shards.)
        Runnable others = NewWorldGameTests.alone(server);
        NewHero stabber = new NewHero(h, ModAbilities.PYROKINESIS_ID, 5, true), time = new NewHero(h, ModAbilities.TIME_MANIPULATION_ID, 5, true), other = new NewHero(h, ModAbilities.CRYOKINESIS_ID, 5, true);
        try {
            Choices.clearAll(server);
            for (var power : NewPowers.DRAWN) PowerOwnershipSavedData.get(server).release(power);
            PowerOwnershipSavedData.get(server).release(ModAbilities.TIME_MANIPULATION_ID);
            PowerOwnershipSavedData.get(server).claim(ModAbilities.TIME_MANIPULATION_ID, time.p.getUUID());
            h.assertTrue(time.p.getUUID().equals(Bearer.heir(server)) && Bearer.comes(time.p), "As things stand they are the Space-Time player's");

            // Set for somebody who neither struck nor had Space-Time.
            Choices.set(server, other.p.getUUID(), NewPowers.WORLDWALKING);
            h.assertTrue(data.bearer() == null && Bearer.comes(other.p) && !Bearer.comes(time.p), "Before the last cut nothing has moved, but it is settled");
            Bearer.decide(server, stabber.p, true, List.of(stabber.p));
            h.assertTrue(Bearer.is(other.p) && walkers.chosen(), "The blade goes where the console said");

            // Another power set for the Space-Time player: whoever struck, and crossing doesn't claim them back.
            Choices.clearAll(server);
            data.bearer(null, "");
            walkers.chosen(false);
            String aurora = Choices.set(server, time.p.getUUID(), NewPowers.AURORA);
            h.assertTrue(Bearer.heir(server) == null && !Bearer.comes(time.p), "The Space-Time player is to have Aurora: " + aurora);
            Bearer.decide(server, stabber.p, true, List.of(stabber.p));
            Bearer.crossed(time.p, ModAbilities.TIME_MANIPULATION_ID);
            h.assertTrue(Bearer.is(stabber.p), "so they go to whoever struck, and stay there");

            // Nobody had Space-Time. Three marked: the other three of the main four are enough, and whoever struck has them. Four: one of the marked who is there.
            Choices.clearAll(server);
            data.bearer(null, "");
            has(time.p, ModAbilities.PHASING_ID);
            PowerOwnershipSavedData.get(server).release(ModAbilities.TIME_MANIPULATION_ID);
            for (int i = 0; i < 2; i++) Choices.mark(server, new UUID(41, i), true);
            Choices.mark(server, other.p.getUUID(), true);
            Bearer.decide(server, stabber.p, true, List.of(stabber.p));
            h.assertTrue(Bearer.is(stabber.p), "Three marked: whoever struck, as always");
            data.bearer(null, "");
            Choices.mark(server, new UUID(41, 2), true);
            Bearer.decide(server, stabber.p, true, List.of(stabber.p));
            h.assertTrue(Bearer.is(other.p), "Four marked: Worldwalking is one of theirs");

            // After people have crossed: at once, out of whoever it sleeps in, who is due another.
            Choices.clearAll(server);
            NewWorldTestSupport.crossed(server, other.p.getUUID(), "other", ModAbilities.CRYOKINESIS_ID);
            NewWorldTestSupport.crossed(server, stabber.p.getUUID(), "stabber", ModAbilities.PYROKINESIS_ID);
            other.p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(NewPowers.WORLDWALKING));
            stabber.p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            walkers.of(other.p.getUUID()).given = 5;
            String said = Choices.set(server, stabber.p.getUUID(), NewPowers.WORLDWALKING);
            h.assertTrue(Bearer.is(stabber.p) && !PlayerAbilityService.getData(other.p).hasAssignedPower() && com.jayptucker.heroesevolved.newpower.Sleepers.owed(other.p) && said.contains("to them"), "Moved, and the other is given a power like anyone: " + said);
            // The bearer is set another: nobody has them until the console says who.
            said = Choices.set(server, stabber.p.getUUID(), NewPowers.SUNBORN);
            h.assertTrue(data.bearer() == null && said.contains("nobody does now") && com.jayptucker.heroesevolved.newpower.Sleepers.owed(stabber.p), "Let go, and the console says so: " + said);
            h.assertTrue(Bearer.set(server, stabber.p).contains("Sunborn is set for ") && data.bearer() == null, "The shards' own row doesn't undo it unasked");
            Choices.set(server, other.p.getUUID(), NewPowers.WORLDWALKING);
            h.assertTrue(Bearer.set(server, null).contains("it isn't any more") && com.jayptucker.heroesevolved.newpower.SleeperData.get(server).choice(NewPowers.WORLDWALKING) == null, "That row's word is the later one when it takes them away");
        } finally {
            Choices.clearAll(server);
            for (NewHero hero : List.of(stabber, time, other)) {
                NewWorldTestSupport.forget(server, hero.p.getUUID());
                com.jayptucker.heroesevolved.newpower.Sleepers.forget(hero.p);
                walkers.all().remove(hero.p.getUUID());
                clean(hero);
            }
            others.run();
            was.back();
        }
        h.succeed();
    }

    /** Through the night the other heartbeat comes closer and closer together. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.beats")
    public static void theBeatsCloseInAsDawnComes(GameTestHelper h) {
        h.assertTrue(Bearer.between(Long.MAX_VALUE, 0) == 700 && Bearer.between(Long.MAX_VALUE, 1) == 1500, "Slow and uneven with nothing coming");
        int last = Integer.MAX_VALUE;
        for (int left = 14_000; left >= 0; left -= 1000) {
            int now = Bearer.between(left, .5F);
            h.assertTrue(now <= last, "Only ever closer: " + left + " to go, " + now);
            last = now;
        }
        h.assertTrue(last < 60, "Almost a heart of its own at the end: " + last);
        h.succeed();
    }

    // ---- What it wakes for

    /** For a foe killing its bearer; never for anybody else's death, nor for what no shard can go through. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.answers")
    public static void onlyAFoeKillingItsBearerWakesIt(GameTestHelper h) {
        Before was = Before.of(h);
        NewHero hero = sleeper(h, true), friend = new NewHero(h, ModAbilities.PYROKINESIS_ID, 5, true);
        BlockPos here = hero.p.blockPosition();
        var level = h.getLevel();
        try {
            for (Danger.Peril peril : Danger.Peril.values())
                h.assertTrue(Danger.answers("worldwalking", peril) == (peril == Danger.Peril.FIGHT || peril == Danger.Peril.BLAST), "Whether it answers " + peril);
            h.assertTrue(Danger.soloOnly("worldwalking"), "and only for its own bearer");

            // What nobody is doing to them. (Each with the blow that would kill them, let through whole.)
            hero.p.setHealth(5);
            for (var source : java.util.List.of(hero.p.damageSources().lava(), hero.p.damageSources().drown(), hero.p.damageSources().fall(), hero.p.damageSources().magic()))
                h.assertTrue(AwakeningService.interceptDamage(hero.p, source, 20) == 20 && asleep(hero.p), "It sleeps through " + source.getMsgId());
            hero.lift(9);
            hero.p.fallDistance = 40;
            hero.p.setDeltaMovement(0, -1.8, 0);
            h.assertTrue(!AwakeningService.tryAwakenFromAdrenaline(hero.p) && asleep(hero.p), "and through a fall");
            hero.p.setDeltaMovement(Vec3.ZERO);
            hero.p.resetFallDistance();
            hero.p.setPos(Vec3.atBottomCenterOf(here));

            friend.p.setPos(friend.at(7, 2, 2));
            hero.ally(friend);
            h.assertTrue(!Waking.can(hero.p), "Nobody near for the shards: it can't");
            Pillager foe = friend.foe(1, 1, true);
            h.assertTrue(Waking.can(hero.p), "Somebody near: it can");
            AwakeningService.recordCombat(friend.p, friend.p.damageSources().mobAttack(foe));
            friend.p.setHealth(3);
            h.assertTrue(!AwakeningService.answerAlly(hero.p) && asleep(hero.p), "A friend going down beside them doesn't wake it");

            // A fight they are losing, but with nothing under them, or in lava: not there either.
            h.assertTrue(!AwakeningService.tryAwakenFromAdrenaline(hero.p), "Nobody has touched them: it sleeps");
            AwakeningService.recordCombat(hero.p, hero.p.damageSources().mobAttack(foe));
            hero.p.setHealth(3);
            hero.lift(9);
            h.assertTrue(!AwakeningService.tryAwakenFromAdrenaline(hero.p) && asleep(hero.p), "Struck off a height: it sleeps");
            hero.p.setPos(Vec3.atBottomCenterOf(here).add(0, 1.2, 0));
            h.assertTrue(Waking.can(hero.p), "A jump is no height");
            level.setBlock(here, Blocks.LAVA.defaultBlockState(), 2);
            h.assertTrue(!Waking.can(hero.p), "Lava under them");
            level.setBlock(here, Blocks.AIR.defaultBlockState(), 2);
            hero.p.setPos(Vec3.atBottomCenterOf(here));
            // A foe's fire is that foe's blow, not a fire they are standing in.
            hero.p.setHealth(9);
            var ball = new net.minecraft.world.entity.projectile.SmallFireball(level, foe, new Vec3(0, 0, 1));
            float landed = AwakeningService.interceptDamage(hero.p, hero.p.damageSources().fireball(ball, foe), 20);
            h.assertTrue(landed < 9 && awake(hero.p) && PowerIntroService.isActive(hero.p), "On their feet, and somebody is killing them: it wakes: " + landed);
        } finally { level.setBlock(here, Blocks.AIR.defaultBlockState(), 2); clean(friend); clean(hero); was.back(); }
        h.succeed();
    }

    // ---- The scene

    /**
     * A fight they are losing: the heart stops and so does everything near, foe, arrow, fuse and falling thing. The blade
     * goes round and opens a seam, and still nothing happens to anybody. They go to it, and it shuts before they are there;
     * its shards split and go through every monster near, however tough, and let everybody else be. The heart goes on, and
     * all of those fall at once.
     */
    @GameTest(template = "rewind_empty", batch = "worldwalking.heart_stops", timeoutTicks = 260)
    public static void theHeartStopsAndThenEverythingLands(GameTestHelper h) {
        Before was = Before.of(h);
        NewHero hero = sleeper(h, false);
        Pillager near = hero.foe(1.5, 2.5, false), far = hero.foe(-3, 8, true);
        var cow = EntityType.COW.create(h.getLevel());
        cow.moveTo(hero.p.getX() - 2, hero.p.getY(), hero.p.getZ() - 2, 0, 0);
        hero.add(cow);
        var golem = EntityType.IRON_GOLEM.create(h.getLevel());
        golem.moveTo(hero.p.getX() + 3, hero.p.getY(), hero.p.getZ() + 6, 0, 0);
        hero.add(golem);
        Vec3 stood = hero.p.position();
        Vec3[] seam = new Vec3[1];
        Arrow arrow = hero.arrow(near, new Vec3(-2, 3, 6), new Vec3(0, 0, -.4));
        Creeper creeper = EntityType.CREEPER.create(h.getLevel());
        creeper.moveTo(hero.p.getX() - 3, hero.p.getY(), hero.p.getZ() + 1, 0, 0);
        hero.add(creeper);
        creeper.ignite();
        ItemEntity thrown = hero.add(new ItemEntity(h.getLevel(), hero.p.getX() + 3, hero.p.getY() + 3, hero.p.getZ() + 4, new ItemStack(Items.APPLE)));
        Vec3[] at = new Vec3[3];
        float[] health = new float[1];
        try {
            AwakeningService.recordCombat(hero.p, hero.p.damageSources().mobAttack(near));
            hero.p.setHealth(3);
            h.assertTrue(AwakeningService.tryAwakenFromAdrenaline(hero.p), "It wakes");
        } catch (RuntimeException | AssertionError failure) { clean(hero); was.back(); throw failure; }
        h.runAfterDelay(6, () -> check(hero, was, () -> {
            hero.ok(Heartbeat.frozen(near) && Heartbeat.frozen(arrow) && Heartbeat.frozen(creeper) && Heartbeat.frozen(thrown), "Everything near has stopped: " + Heartbeat.frozen(near) + Heartbeat.frozen(arrow) + Heartbeat.frozen(creeper) + Heartbeat.frozen(thrown));
            at[0] = near.position(); at[1] = arrow.position(); at[2] = thrown.position();
            health[0] = hero.p.getHealth();
            hero.ok(AwakeningService.inGrace(hero.p), "Nothing can hurt them in it");
        }));
        h.runAfterDelay(WAKE_CUT + 8, () -> check(hero, was, () -> {
            hero.ok(Seams.of(hero.p).size() == 1, "One great seam, where the blade went: " + Seams.of(hero.p).size());
            seam[0] = Seams.of(hero.p).getFirst().at();
            hero.ok(hero.p.position().distanceTo(stood) < .1, "They look before they go: " + hero.p.position());
            hero.ok(hurt(near) == 0 && hurt(far) == 0, "Cut, and it hasn't happened yet: " + hurt(near));
            hero.ok(at[0].equals(near.position()) && at[1].equals(arrow.position()) && at[2].equals(thrown.position()) && creeper.isAlive(), "Nothing has moved: " + arrow.position() + " from " + at[1]);
            hero.ok(Shards.SHARDS.home(hero.p) > 0, "The shards are in them");
        }));
        h.runAfterDelay(WAKE_CUT + WAKE_SHUTS - 1, () -> check(hero, was, () -> {
            double left = hero.p.position().subtract(seam[0]).horizontalDistance();
            hero.ok(hero.p.position().distanceTo(stood) > 1.5 && left > .9 && left < 1.7, "They have gone to it, and their hand is just short of it: " + left + " to go, from " + stood.subtract(seam[0]).horizontalDistance());
            hero.ok(Seams.of(hero.p).size() == 1, "and it is still open");
        }));
        h.runAfterDelay(WAKE_CUT + WAKE_ON - 1, () -> check(hero, was, () -> {
            hero.ok(Seams.of(hero.p).isEmpty(), "It has shut on them: " + Seams.of(hero.p).size());
            hero.ok(hero.p.position().subtract(seam[0]).horizontalDistance() > 1.4, "and thrown them back off it: " + hero.p.position() + " from " + seam[0]);
            hero.ok(near.isAlive() && far.isAlive() && creeper.isAlive() && at[0].equals(near.position()), "The steel is in them, and they don't know it yet");
        }));
        h.runAfterDelay(OVER + 2, () -> check(hero, was, () -> {
            hero.ok(!near.isAlive() && !far.isAlive() && !creeper.isAlive(), "The heart goes on, and every monster near falls: " + near.isAlive() + far.isAlive() + creeper.isAlive());
            hero.ok(cow.isAlive() && hurt(cow) == 0 && golem.isAlive() && hurt(golem) == 0, "and nothing else: " + hurt(cow) + ", " + hurt(golem) + " by " + golem.getLastDamageSource() + " at " + golem.position().subtract(stood));
            hero.ok(!Heartbeat.frozen(near) && !Heartbeat.frozen(thrown), "and everything goes on");
            hero.ok(awake(hero.p) && hero.p.isAlive() && hero.p.getHealth() >= health[0], "Awake, and no worse for it");
        }));
        h.runAfterDelay(OVER + 60, () -> {
            check(hero, was, () -> hero.ok(!PowerIntroService.isActive(hero.p) && !at[2].equals(thrown.position()), "The scene is over"));
            clean(hero); was.back();
            h.succeed();
        });
    }
    private static void check(NewHero hero, Before was, Runnable check) {
        try { check.run(); }
        catch (RuntimeException | AssertionError failure) { clean(hero); was.back(); throw failure; }
    }

    /** With their nose to a wall they turn to where there is something to see; walled in, it cuts just this side of the wall. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.wake_walls", timeoutTicks = 60)
    public static void itCutsTheOpenWay(GameTestHelper h) {
        NewHero hero = sleeper(h, true);
        BlockPos here = hero.p.blockPosition();
        var level = h.getLevel();
        java.util.List<BlockPos> built = new java.util.ArrayList<>();
        try {
            Vec3 open = StyleHits.level(hero.p);
            Waking.settle(hero.p);
            h.assertTrue(StyleHits.level(hero.p).distanceTo(open) < .01 && Waking.stands(hero.p) == WAKE_STANDS, "In the open they aren't turned: " + StyleHits.level(hero.p));
            PowerCombos.hover(hero.p, false);

            var face = net.minecraft.core.Direction.fromYRot(hero.p.getYRot());
            BlockPos wall = here.relative(face, 2);
            for (int i = -3; i <= 3; i++) for (int y = 0; y < 3; y++) { BlockPos at = wall.relative(face.getClockWise(), i).above(y); level.setBlock(at, Blocks.STONE.defaultBlockState(), 2); built.add(at); }
            Waking.settle(hero.p);
            h.assertTrue(StyleHits.level(hero.p).dot(open) < .5 && Waking.stands(hero.p) == WAKE_STANDS && Waking.looks(hero.p) == 4, "Away from the wall: " + StyleHits.level(hero.p) + " from " + open);
            PowerCombos.hover(hero.p, false);

            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y < 3; y++) if (Math.max(Math.abs(x), Math.abs(z)) == 2) { BlockPos at = here.offset(x, y, z); level.setBlock(at, Blocks.STONE.defaultBlockState(), 2); built.add(at); }
            Waking.settle(hero.p);
            Vec3 cut = hero.p.getEyePosition().add(StyleHits.level(hero.p).scale(Waking.stands(hero.p)));
            h.assertTrue(Waking.stands(hero.p) < WAKE_STANDS && level.getBlockState(BlockPos.containing(cut)).isAir(), "Walled in, the cut stands inside the walls: " + Waking.stands(hero.p));
            Waking.cancel(hero.p);
            h.assertTrue(!hero.p.isNoGravity(), "Cut short, they are let go");
        } finally { for (BlockPos at : built) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2); PowerCombos.hover(hero.p, false); clean(hero); }
        h.succeed();
    }

    /** At the edge of a drop it opens nearer, and they reach for it from where there is ground. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.wake_edge", timeoutTicks = 60)
    public static void nobodyIsWalkedOffAnEdge(GameTestHelper h) {
        NewHero hero = sleeper(h, true);
        var level = h.getLevel();
        BlockPos here = hero.p.blockPosition();
        var face = net.minecraft.core.Direction.fromYRot(hero.p.getYRot());
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> dug = new java.util.LinkedHashMap<>();
        try {
            Waking.settle(hero.p);
            h.assertTrue(Waking.goes(hero.p) > 2 && Waking.goes(hero.p) <= WAKE_STANDS - WAKE_SHORT + .01, "On open ground they go to it: " + Waking.goes(hero.p));
            for (int out = 1; out <= 5; out++) for (int by = -2; by <= 2; by++) for (int down = 1; down <= 2; down++) {
                BlockPos at = here.relative(face, out).relative(face.getClockWise(), by).below(down);
                dug.put(at, level.getBlockState(at));
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            h.assertTrue(Waking.goes(hero.p) < 1 && Waking.stands(hero.p) < WAKE_STANDS && Waking.stands(hero.p) >= WAKE_NEAR, "Not over a drop: " + Waking.goes(hero.p) + " of " + Waking.stands(hero.p));
        } finally { dug.forEach((at, state) -> level.setBlock(at, state, 2)); PowerCombos.hover(hero.p, false); clean(hero); }
        h.succeed();
    }

    // ---- Kept

    /** Where they slept, when it went to sleep in them, whether it has woken, and whether an admin chose: all come back as saved. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.kept_waking")
    public static void whatSleepsInThemIsSaved(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        WalkerData data = new WalkerData();
        UUID id = UUID.randomUUID(), fresh = UUID.randomUUID();
        WalkerData.Walker w = data.of(id);
        w.home = GlobalPos.of(Level.OVERWORLD, new BlockPos(12, 64, -9));
        w.given = 31_000; w.woke = true; w.near = true;
        data.of(fresh).unbroken = 1;
        data.chosen(true);
        WalkerData back = WalkerData.load(data.save(new net.minecraft.nbt.CompoundTag(), registries), registries);
        WalkerData.Walker b = back.of(id);
        h.assertTrue(w.home.equals(b.home) && b.given == 31_000 && b.woke && b.near && back.chosen(), "Home, the hour, and that it woke");
        h.assertTrue(back.of(fresh).home == null && back.of(fresh).given == WalkerData.Walker.NEVER && !back.of(fresh).woke, "and nothing for someone in whom nothing sleeps");
        h.succeed();
    }

    private WakingGameTests() {}
}
