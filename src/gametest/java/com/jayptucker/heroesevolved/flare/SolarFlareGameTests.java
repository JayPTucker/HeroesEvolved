package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.grid.TestMachines;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * The solar flare (flare/SolarFlare): one a world, started by Sylar's final death; its countdown runs on the world's day,
 * four days by default, and only while someone is online (sleep brings it nearer, going back doesn't); before it hits
 * it is a storm with no heat; once it hits, the heat reaches only those in the open by day (shade and the suits keep it
 * off) and past its top it burns; the undead burn; brownouts stop machines and drain nothing and come closer together
 * as it nears; the sun struck plays for everyone online and keeps its watchers safe, late arrivals see the rest, and
 * the console replays it; the console's row and the Journal follow it; at its arrival it holds at its peak.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SolarFlareGameTests {
    private static FakePlayer player(GameTestHelper h, String name, BlockPos at) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s) { return false; }
        };
        p.moveTo(h.absolutePos(at).getBottomCenter(), 0, 0);
        p.setOnGround(true);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        try {
            // A new player's spawn grace counts down only while it ticks, and a test's players never do.
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanUp(MinecraftServer server, ServerPlayer... players) {
        SolarFlare.clear(server);
        for (ServerPlayer p : players) if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template = "rewind_empty", batch = "flare.clock")
    public static void sylarsDeathStartsOneFlareAndItRunsOnTheWorldsDay(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        try {
            SolarFlare.clear(server);
            FlareData data = FlareData.get(server);
            h.assertTrue(!SolarFlare.begun(server) && SolarFlare.stage(server) == FlareGeometry.Stage.NONE, "No flare yet");
            h.assertTrue(SolarFlare.begin(server, false), "Sylar's death starts it");
            h.assertTrue(!SolarFlare.begin(server, false), "Once a world: a second death starts nothing");
            var days = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.flareCountdownDays;
            h.assertTrue(days.getDefault() == 4, "Four Minecraft days by default: " + days.getDefault());
            h.assertTrue(data.length() == (long) days.get() * 24000L, "It takes the configured number of days");
            h.assertTrue(SolarFlare.stage(server) == FlareGeometry.Stage.STORM, "The storm comes first");
            long day = server.overworld().getDayTime(), before = data.elapsed();
            data.advance(day, true);
            data.advance(day + 1, true);
            h.assertTrue(data.elapsed() == before + 2, "A tick of the world's day is a tick of the countdown: " + before + " -> " + data.elapsed());
            data.advance(day + 1 + 12_000, true);
            h.assertTrue(data.elapsed() == before + 2 + 12_000, "Sleeping through the night brings it nearer");
            data.advance(day, true);
            h.assertTrue(data.elapsed() == before + 2 + 12_000 + 1, "Setting the clock back doesn't push it away");
            long held = data.elapsed();
            data.advance(day + 30_000, false);
            h.assertTrue(data.elapsed() == held, "With nobody online it doesn't count: " + held + " -> " + data.elapsed());
            data.advance(day + 30_001, true);
            h.assertTrue(data.elapsed() == held + 1, "Back online it counts on from there, and the time nobody was on is lost: " + data.elapsed());
            h.assertTrue(SolarFlare.jump(server, .9F).contains("STORM") && SolarFlare.stage(server) == FlareGeometry.Stage.STORM
                    && FlareGeometry.heat(data.progress()) > 0 && FlareGeometry.heat(data.progress()) < 1,
                    "The console jumps to its last hours: still a storm, its heat building");
            h.assertTrue(AdminEvents.start(server, null, "flare", 5).contains("75%") && SolarFlare.status(server).contains("heat 10%"),
                    "The console jumps to its last day, as its heat reaches the ground: " + SolarFlare.status(server));
            FakePlayer lead = player(h, "fl-lead", new BlockPos(1, 2, 1));
            String said = com.jayptucker.heroesevolved.story.StoryLead.next(lead);
            lead.serverLevel().removePlayerImmediately(lead, Entity.RemovalReason.DISCARDED);
            h.assertTrue(said != null && said.contains("roof"), "The Journal says to take cover: " + said);
            SolarFlare.jump(server, 1);
            h.assertTrue(SolarFlare.arrived(server) && data.remaining() == 0, "It arrives");
            data.advance(day + 100_000, true);
            h.assertTrue(SolarFlare.arrived(server) && data.progress() == 1, "And holds at its peak");
            h.assertTrue(data.daysAfter() > 2 && data.swelter() > FlareGeometry.SWELTER_AT_HIT && data.swelter() < 1,
                    "The days after it are counted, and the land gets worse: " + data.daysAfter() + " days, " + data.swelter());
            data.advance(day + 300_000, true);
            h.assertTrue(data.swelter() == 1 && data.daysAfter() <= FlareGeometry.SWELTER_DAYS + 1, "Then goes as far as it will, and holds: " + data.daysAfter());
            h.assertTrue(AdminEvents.start(server, null, "flare", 6).contains("1.0 days ago") && FlareGeometry.boiling(data.swelter())
                    && FlareGeometry.afterHit(data.swelter()) < 1, "The console's a day after: open water boiling, the land still worsening: " + SolarFlare.status(server));
            h.assertTrue(AdminEvents.start(server, null, "flare", 7).contains("100% gone"), "And its worst");
            h.assertTrue(AdminEvents.describe(server, null).stream().anyMatch(e -> e.id().equals("flare")
                    && e.starts().containsAll(java.util.List.of("Jump to its last day", "A day after it hit", "Its worst (3 days on)"))), "Its row has the new marks");
            h.assertTrue(AdminEvents.describe(server, null).stream().anyMatch(e -> e.id().equals("flare") && e.active()), "The console's row shows it");
            h.assertTrue(AdminEvents.cancel(server, null, "flare").contains("cleared") && !SolarFlare.begun(server), "The console clears it");
            h.assertTrue(AdminEvents.start(server, null, "flare", 0).startsWith("The solar flare has begun"), "And starts it again");
        } finally {
            cleanUp(server);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", skyAccess = true, batch = "flare.heat", timeoutTicks = 100)
    public static void theHeatBurnsOnlyThoseInTheOpenByDay(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        long dayWas = level.getDayTime();
        FakePlayer open = player(h, "fl-open", new BlockPos(2, 2, 2)), shaded = player(h, "fl-shade", new BlockPos(6, 2, 2)),
                suited = player(h, "fl-suit", new BlockPos(2, 2, 6));
        // A roof over (6, 2, 2).
        for (int x = 5; x <= 7; x++) for (int z = 1; z <= 3; z++) level.setBlock(h.absolutePos(new BlockPos(x, 5, z)), Blocks.STONE.defaultBlockState(), 3);
        LoadedGround.lit(h, h.absolutePos(new BlockPos(5, 5, 1)), h.absolutePos(new BlockPos(7, 5, 1)), h.absolutePos(new BlockPos(5, 5, 3)), h.absolutePos(new BlockPos(7, 5, 3)));
        SolarFlare.clear(server);
        level.setDayTime(6000);
        level.updateSkyBrightness();
        h.runAfterDelay(5, () -> {
            try {
                suited.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SuitItems.RADIATION_HOOD.get()));
                suited.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SuitItems.RADIATION_COAT.get()));
                suited.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SuitItems.RADIATION_TROUSERS.get()));
                suited.setItemSlot(EquipmentSlot.FEET, new ItemStack(SuitItems.RADIATION_BOOTS.get()));
                level.setDayTime(6000);
                level.updateSkyBrightness();
                h.assertTrue(SolarFlare.exposed(open), "Open sky by day reaches them");
                h.assertTrue(!SolarFlare.exposed(shaded), "A roof keeps it off");
                SolarFlare.begin(server, false);
                long now = level.getGameTime();
                for (int i = 0; i < 40; i++) SolarFlare.step(open, now - 6000 + i * 20L, .7F);
                h.assertTrue(SolarFlare.heat(open) == 0 && open.getHealth() == open.getMaxHealth(), "No heat before its last day");
                for (int i = 0; i < 40; i++) SolarFlare.step(open, now - 4000 + i * 20L, .95F);
                h.assertTrue(SolarFlare.heat(open) > .3F && SolarFlare.heat(open) < 1 && open.getHealth() == open.getMaxHealth(),
                        "In its last hours its heat builds, slower than at its peak: " + SolarFlare.heat(open));
                for (int i = 0; i < 80; i++) for (FakePlayer p : new FakePlayer[] {open, shaded, suited}) SolarFlare.step(p, now + i * 20L, 1);
                h.assertTrue(SolarFlare.heat(open) >= 1, "Out in the open at its peak, the gauge fills: " + SolarFlare.heat(open));
                h.assertTrue(open.getHealth() < open.getMaxHealth() && open.isOnFire(), "And past its top it burns, and they catch fire");
                open.clearFire();
                h.assertTrue(SolarFlare.heat(shaded) == 0 && shaded.getHealth() == shaded.getMaxHealth(), "Under a roof, nothing");
                h.assertTrue(SolarFlare.heat(suited) == 0, "Sealed in a protective suit, nothing");
                // Into the shade, it cools.
                open.setPos(shaded.getX(), shaded.getY(), shaded.getZ());
                for (int i = 0; i < 40; i++) SolarFlare.step(open, now + 2000 + i * 20L, 1);
                h.assertTrue(SolarFlare.heat(open) == 0, "Into shade, it cools");
                // The undead in the open burn (the world round them, in this test's own bounds).
                Zombie zombie = EntityType.ZOMBIE.create(level);
                zombie.moveTo(h.absolutePos(new BlockPos(2, 2, 9)).getBottomCenter());
                level.addFreshEntity(zombie);
                SolarFlare.world(level, bounds(h), 1, true, FlareGeometry.swelter(1, 0));
                h.assertTrue(zombie.isOnFire(), "A zombie in the open catches fire");
                zombie.discard();
                level.setDayTime(18000);
                level.updateSkyBrightness();
                h.assertTrue(!SolarFlare.exposed(suited), "Night keeps it off");
            } finally {
                level.setDayTime(dayWas);
                level.updateSkyBrightness();
                for (int x = 5; x <= 7; x++) for (int z = 1; z <= 3; z++) level.setBlock(h.absolutePos(new BlockPos(x, 5, z)), Blocks.AIR.defaultBlockState(), 3);
                cleanUp(server, open, shaded, suited);
            }
            h.succeed();
        });
    }

    /** Its clock, in the running game: still with nobody online, counting once someone is. */
    @GameTest(template = "rewind_empty", batch = "flare.online", timeoutTicks = 200)
    public static void theCountdownWaitsForSomeoneToBeOn(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        SolarFlare.clear(server);
        SolarFlare.begin(server, true);
        FlareData data = FlareData.get(server);
        long start = data.elapsed();
        h.assertTrue(server.getPlayerList().getPlayers().isEmpty(), "A test server has nobody in its player list");
        h.runAfterDelay(40, () -> {
            h.assertTrue(data.elapsed() == start, "Nobody on: it waits (" + start + " -> " + data.elapsed() + ")");
            FakePlayer p = player(h, "fl-on", new BlockPos(2, 2, 2));
            SolarFlare.step(p, h.getLevel().getGameTime(), data.progress());
            long joined = data.elapsed();
            h.runAfterDelay(40, () -> {
                try {
                    h.assertTrue(data.elapsed() >= joined + 30, "Someone on: it counts (" + joined + " -> " + data.elapsed() + ")");
                } finally {
                    cleanUp(server, p);
                }
                h.succeed();
            });
        });
    }

    /** This test's own space: what the flare does to the world is kept inside it, away from the tests beside it. */
    private static net.minecraft.world.phys.AABB bounds(GameTestHelper h) {
        return new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO).getCenter(), h.absolutePos(new BlockPos(10, 6, 10)).getCenter());
    }

    /**
     * The numbers it runs on: no heat until its last day, then faint and building to the hit; the storm and brownouts
     * building toward it; the front growing over the sky; the land going on getting worse for days after.
     */
    @GameTest(template = "rewind_empty", batch = "flare.numbers")
    public static void itsNumbersBuildTowardTheHit(GameTestHelper h) {
        h.assertTrue(FlareGeometry.heat(0) == 0 && FlareGeometry.heat(.74F) == 0, "No heat before its last day");
        h.assertTrue(Math.abs(FlareGeometry.heat(FlareGeometry.CLOSE) - .1F) < 1e-6 && FlareGeometry.heat(.9F) < FlareGeometry.heat(.99F)
                && FlareGeometry.heat(.99F) < 1 && FlareGeometry.heat(1) == 1, "Faint on its last day, building to all of it as it hits");
        h.assertTrue(FlareGeometry.front(0) > 5 && FlareGeometry.front(0) < 10 && FlareGeometry.front(.5F) < FlareGeometry.front(.9F)
                && FlareGeometry.front(.99F) <= FlareGeometry.FRONT_MAX, "Its front starts by the sun and grows over the sky");
        h.assertTrue(FlareGeometry.swelter(.7F, 0) == 0 && FlareGeometry.swelter(1, 0) == FlareGeometry.SWELTER_AT_HIT
                && FlareGeometry.swelter(1, FlareGeometry.SWELTER_DAYS) == 1, "The land: nothing before its last day, a share at the hit, all of it days on");
        h.assertTrue(!FlareGeometry.boiling(FlareGeometry.swelter(1, 0)) && FlareGeometry.boiling(FlareGeometry.swelter(1, 1)), "Water boils about a day after the hit");
        h.assertTrue(FlareGeometry.afterHit(FlareGeometry.swelter(.99F, 0)) == 0 && FlareGeometry.afterHit(1) == 1, "Mobs tire only after the hit");
        h.assertTrue(FlareGeometry.fireScale(0) == 1 && FlareGeometry.fireScale(1) == 2, "Fire hurts twice as much at its peak");
        h.assertTrue(FlareGeometry.stage(.95F) == FlareGeometry.Stage.STORM && FlareGeometry.stage(1) == FlareGeometry.Stage.ARRIVED, "A storm, then it hits");
        h.assertTrue(FlareGeometry.storm(0) < FlareGeometry.storm(.5F) && FlareGeometry.storm(.5F) < FlareGeometry.storm(1), "The storm builds");
        h.assertTrue(FlareGeometry.brownoutGap(0) == 1 && Math.abs(FlareGeometry.brownoutGap(1) - .25F) < 1e-6, "Brownouts come four times as often as it hits");
        h.assertTrue(FlareGeometry.sunScale(.5F) < FlareGeometry.sunScale(1), "The sun is largest once it hits");
        h.succeed();
    }

    /**
     * The sun struck, as seen adrift (endgame/hole/DriftGeometry): everyone online and the fighters see it from its start, and nothing but
     * the void hurts them while it plays; someone who logs in with enough of it left sees the rest; an old world gets
     * none; the console plays it again for one player.
     */
    @GameTest(template = "rewind_empty", batch = "flare.film", timeoutTicks = 200)
    public static void theSunStruckPlaysAndKeepsItsWatchersSafe(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer fighter = player(h, "fl-fighter", new BlockPos(2, 2, 2)), early = player(h, "fl-early", new BlockPos(4, 2, 2)),
                late = player(h, "fl-late", new BlockPos(6, 2, 2));
        try {
            SolarFlare.clear(server);
            h.assertTrue(SolarFlare.begin(server, false, java.util.List.of(fighter)), "Sylar's death starts it");
            h.assertTrue(SolarFlare.filmPlayed(server) == 0 && SolarFlare.watching(fighter), "The fighters see the eruption straight away");
            fighter.hurt(fighter.damageSources().generic(), 6);
            h.assertTrue(fighter.getHealth() == fighter.getMaxHealth(), "Nothing hurts them while they watch");
            fighter.hurt(fighter.damageSources().fellOutOfWorld(), 1);
            h.assertTrue(fighter.getHealth() < fighter.getMaxHealth(), "Except the void");
            long now = server.overworld().getGameTime();
            SolarFlare.filmStartedAt(now - 40);
            SolarFlare.login(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(early));
            h.assertTrue(SolarFlare.watching(early), "Logging in with plenty of it left: the rest of it");
            SolarFlare.filmStartedAt(now - (DriftGeometry.LENGTH - DriftGeometry.LATE_MIN + 10));
            SolarFlare.login(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(late));
            h.assertTrue(!SolarFlare.watching(late), "Logging in at its very end: none of it");
            h.assertTrue(AdminEvents.start(server, null, "flare", 3).startsWith("Select"), "Replay needs a player");
            h.assertTrue(AdminEvents.start(server, late, "flare", 3).startsWith("Playing the eruption for fl-late") && SolarFlare.watching(late),
                    "The console plays it again for one player");
            SolarFlare.clear(server);
            h.assertTrue(!SolarFlare.watching(fighter) && !SolarFlare.watching(early) && !SolarFlare.watching(late), "The flare cleared, its film is over for everyone");
            SolarFlare.begin(server, true);
            h.assertTrue(SolarFlare.filmPlayed(server) < 0, "A world that won its End before the flare existed gets no film");
            // Switched off at the console: the flare begins all the same, and nobody is shown the sun struck.
            SolarFlare.clear(server);
            // (The film they were watching above is over.)
            for (FakePlayer p : new FakePlayer[]{fighter, early}) SolarFlare.rehearsal().end(p);
            var on = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.cutscenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.SPACE);
            on.set(false);
            try {
                h.assertTrue(SolarFlare.begin(server, false, java.util.List.of(fighter)) && !SolarFlare.watching(fighter), "Its cutscene off, nobody watches");
                SolarFlare.login(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(early));
                h.assertTrue(!SolarFlare.watching(early), "Nor someone who logs in");
            } finally { on.set(true); }
            SolarFlare.clear(server);
            // Near its end, the protection runs out with it.
            SolarFlare.watch(fighter, DriftGeometry.LENGTH - 5);
        } catch (RuntimeException | AssertionError e) {
            cleanUp(server, fighter, early, late);
            throw e;
        }
        h.runAfterDelay(10, () -> {
            try {
                h.assertTrue(!SolarFlare.watching(fighter), "The film over, they can be hurt again");
                fighter.invulnerableTime = 0;
                float before = fighter.getHealth();
                fighter.hurt(fighter.damageSources().generic(), 2);
                h.assertTrue(fighter.getHealth() < before, "And are");
            } finally {
                cleanUp(server, fighter, early, late);
            }
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "flare.brownout", timeoutTicks = 200)
    public static void brownoutsStopMachinesAndDrainNothing(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer p = player(h, "fl-grid", new BlockPos(2, 2, 2));
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 3));
        h.getLevel().setBlock(at, Blocks.BARREL.defaultBlockState(), 3);
        EnergyStorage cell = TestMachines.power(h.getLevel().getBlockEntity(at), 100_000, 40_000);
        h.assertTrue(SolarFlare.brownout(p) >= 1, "A brownout round them reaches the machine");
        h.assertTrue(GridDisruption.stalled(h.getLevel(), at) && GridDisruption.jammed(h.getLevel(), at), "It stops, and redstone dies");
        h.runAfterDelay(FlareGeometry.BROWNOUT_TICKS + 5, () -> {
            try {
                h.assertTrue(!GridDisruption.stalled(h.getLevel(), at), "Then it wakes as it was");
                h.assertTrue(cell.getEnergyStored() == 40_000, "Nothing was drained: " + cell.getEnergyStored());
            } finally {
                cleanUp(server, p);
            }
            h.succeed();
        });
    }

    /**
     * What it does to the land (flare/FlareLand), each column on its own: grass dies and snow melts as the heat builds,
     * dirt parches after the hit, open water boils, flammable tops catch fire; nothing under a roof or with mobGriefing
     * off. Every fire is put out as soon as it is seen, so none spreads to the tests beside this one.
     */
    @GameTest(template = "rewind_empty", skyAccess = true, batch = "flare.land", timeoutTicks = 100)
    public static void theLandSuffersUnderIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        boolean rainWas = level.isRaining();
        if (rainWas) level.setWeatherParameters(6000, 0, false, false);
        var random = net.minecraft.util.RandomSource.create(19);
        BlockPos grass = h.absolutePos(new BlockPos(2, 1, 2)), snow = h.absolutePos(new BlockPos(4, 1, 2)), dirt = h.absolutePos(new BlockPos(6, 1, 2));
        BlockPos plank = h.absolutePos(new BlockPos(2, 1, 6)), water = h.absolutePos(new BlockPos(6, 1, 6)), roofed = h.absolutePos(new BlockPos(8, 1, 8));
        try {
            level.setBlockAndUpdate(grass, Blocks.GRASS_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(grass.above(), Blocks.SHORT_GRASS.defaultBlockState());
            level.setBlockAndUpdate(snow, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(snow.above(), Blocks.SNOW.defaultBlockState());
            level.setBlockAndUpdate(dirt, Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(plank, Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(roofed, Blocks.GRASS_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(roofed.above(3), Blocks.STONE.defaultBlockState());
            // Without mobGriefing, the land is left alone.
            for (int i = 0; i < 50; i++) FlareLand.column(level, grass, random, 1, .3F, false, false);
            h.assertTrue(level.getBlockState(grass).is(Blocks.GRASS_BLOCK), "Without mobGriefing grass lives");
            h.assertTrue(until(level, grass, random, 1, .3F, true, FlareLand.Change.WITHERED), "Its heat kills grass");
            h.assertTrue(level.getBlockState(grass).is(Blocks.DIRT) && !level.getBlockState(grass.above()).is(Blocks.SHORT_GRASS),
                    "Grass to dirt, its plant gone or a dead bush: " + level.getBlockState(grass.above()));
            h.assertTrue(until(level, snow, random, .3F, .1F, true, FlareLand.Change.MELTED) && level.getBlockState(snow.above()).isAir(), "Snow melts");
            h.assertTrue(!until(level, dirt, random, 1, FlareGeometry.SWELTER_AT_HIT, true, FlareLand.Change.PARCHED), "Dirt holds until after the hit");
            h.assertTrue(until(level, dirt, random, 1, 1, true, FlareLand.Change.PARCHED) && level.getBlockState(dirt).is(Blocks.COARSE_DIRT), "Then it parches");
            h.assertTrue(!until(level, water, random, 1, .45F, true, FlareLand.Change.BOILED), "Water before it boils");
            h.assertTrue(until(level, water, random, 1, .6F, true, FlareLand.Change.BOILED), "Open water boils");
            h.assertTrue(!until(level, roofed, random, 1, 1, true, FlareLand.Change.WITHERED), "Under a roof, nothing");
            // Fires, with doFireTick: a wooden top in the open catches, sooner or later.
            boolean caught = false;
            for (int i = 0; i < 4000 && !caught; i++) {
                caught = FlareLand.column(level, plank, random, 1, 1, false, true) == FlareLand.Change.KINDLED;
                if (caught) {
                    h.assertTrue(level.getBlockState(plank.above()).getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock, "A fire on it");
                    level.setBlockAndUpdate(plank.above(), Blocks.AIR.defaultBlockState());
                }
            }
            h.assertTrue(caught, "A flammable top in the open catches fire");
        } finally {
            for (BlockPos at : new BlockPos[] {grass, snow, dirt, plank, water, roofed})
                for (int up = 0; up <= 3; up++) level.setBlockAndUpdate(at.above(up), Blocks.AIR.defaultBlockState());
            if (rainWas) level.setWeatherParameters(0, 6000, true, false);
        }
        h.succeed();
    }

    /** Looks at the column at {@code at} until the heat does {@code wanted} there (up to 400 looks, fires off). */
    private static boolean until(ServerLevel level, BlockPos at, net.minecraft.util.RandomSource random, float heat, float swelter, boolean griefing, FlareLand.Change wanted) {
        for (int i = 0; i < 400; i++) if (FlareLand.column(level, at, random, heat, swelter, griefing, false) == wanted) return true;
        return false;
    }

    /**
     * What it does to the living: fire hurts twice as much at its peak; after the hit, open water boils and scalds and is
     * no shelter; mobs lie down, worn out, and get up when it is cleared; a boss is spared.
     */
    @GameTest(template = "rewind_empty", skyAccess = true, batch = "flare.living", timeoutTicks = 100)
    public static void itBurnsBoilsAndWearsOutTheLiving(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        long dayWas = level.getDayTime();
        BlockPos pool = h.absolutePos(new BlockPos(6, 1, 6));
        FakePlayer swimmer = player(h, "fl-swim", new BlockPos(6, 1, 6));
        var cow = EntityType.COW.create(level);
        var pig = EntityType.PIG.create(level);
        try {
            SolarFlare.clear(server);
            level.setDayTime(6000);
            level.updateSkyBrightness();
            // Fire: once as usual, then at its peak.
            cow.moveTo(h.absolutePos(new BlockPos(2, 2, 2)).getBottomCenter());
            level.addFreshEntity(cow);
            float before = cow.getHealth();
            cow.hurt(level.damageSources().onFire(), 1);
            float plain = before - cow.getHealth();
            SolarFlare.begin(server, false);
            SolarFlare.jump(server, 1);
            cow.invulnerableTime = 0;
            before = cow.getHealth();
            cow.hurt(level.damageSources().onFire(), 1);
            h.assertTrue(plain == 1 && before - cow.getHealth() == 2, "Fire hurts twice as much at its peak: " + plain + " then " + (before - cow.getHealth()));
            // Boiling water: a pool open to the sky.
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 1; y++)
                level.setBlockAndUpdate(pool.offset(x, y, z), Blocks.WATER.defaultBlockState());
            swimmer.moveTo(pool.getBottomCenter());
            try {
                // A test's player is never ticked, so it never notices the water it stands in.
                var touching = Entity.class.getDeclaredField("wasTouchingWater");
                touching.setAccessible(true);
                touching.setBoolean(swimmer, true);
            } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
            h.assertTrue(swimmer.isInWater() && !SolarFlare.exposed(swimmer), "Water shelters at the hit");
            SolarFlare.after(server, 1);
            h.assertTrue(SolarFlare.exposed(swimmer), "A day on, open water boils and is no shelter");
            float whole = swimmer.getHealth();
            float swelter = FlareData.get(server).swelter();
            for (int i = 0; i < 12 && swimmer.getHealth() == whole; i++) {
                swimmer.invulnerableTime = 0;
                SolarFlare.world(level, bounds(h), 1, true, swelter);
            }
            h.assertTrue(swimmer.getHealth() < whole && swimmer.getLastDamageSource() != null
                    && swimmer.getLastDamageSource().is(com.jayptucker.heroesevolved.hazard.HazardDamage.BOILING_WATER), "And it scalds");
            // Worn out: at its worst every mob lies down by day.
            pig.moveTo(h.absolutePos(new BlockPos(8, 2, 2)).getBottomCenter());
            level.addFreshEntity(pig);
            pig.setOnGround(true);
            pig.clearFire();
            SolarFlare.world(level, bounds(h), 1, true, 1);
            h.assertTrue(HeatFatigue.lying(pig) && pig.isNoAi() && pig.getPose() == net.minecraft.world.entity.Pose.SLEEPING, "At its worst a pig lies down");
            h.assertTrue(!HeatFatigue.staysDown(pig, 0), "It would get up with the land well again");
            SolarFlare.clear(server);
            h.assertTrue(!HeatFatigue.lying(pig) && !pig.isNoAi() && pig.getPose() == net.minecraft.world.entity.Pose.STANDING, "Cleared, it gets up as it was");
            h.assertTrue(SolarFlare.spares(EntityType.WITHER.create(level)), "Bosses are spared");
        } finally {
            level.setDayTime(dayWas);
            level.updateSkyBrightness();
            cow.discard();
            pig.discard();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 1; y++)
                level.setBlockAndUpdate(pool.offset(x, y, z), Blocks.AIR.defaultBlockState());
            cleanUp(server, swimmer);
        }
        h.succeed();
    }
}
