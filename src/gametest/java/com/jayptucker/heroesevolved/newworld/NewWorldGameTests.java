package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;
import java.util.UUID;

/**
 * The new world (docs/the-new-world.md; docs/2.0-plan.md, "Built so far in 2.0"): its own three levels and seed, its
 * portals, the crossing (the power torn out, the ender chest left behind, the fall), landings apart, landfall sparing the
 * one who strikes, pieces of the End leaving Aerolite, newcomers falling in, the hole letting its held go across, and the
 * console undoing it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NewWorldGameTests {
    /** What plays while they lie where they struck: the volume's title, then what the Endborn make of it. */
    static final int FILMS = VolumeGeometry.TITLE + ThroneGeometry.LENGTH;

    private NewWorldGameTests() {}

    /** Every crossing and fall forgotten, old powers barred again. */
    public static void clean(GameTestHelper h) {
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        for (UUID id : java.util.List.copyOf(data.crossed().keySet())) data.forget(id);
        data.oldPowers(false);
        // An undone crossing gives the power back, and with it the claim on it: the next test's player couldn't have theirs.
        com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(server).release(ModAbilities.PYROKINESIS_ID);
        Landfall.forget();
    }

    /**
     * Someone who falls brings the morning with them only if nobody else is up in the world, and only while days pass there.
     * Another test's player still in the server's list (or a day it stopped) would keep the night: they stand aside until
     * what this returns is run.
     */
    @SuppressWarnings("unchecked")
    public static Runnable alone(net.minecraft.server.MinecraftServer server) {
        var list = server.getPlayerList();
        java.util.List<ServerPlayer> others = java.util.List.copyOf(list.getPlayers());
        var daylight = server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT);
        boolean passing = daylight.get();
        if (!others.isEmpty() || !passing) com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("Left by another test: days {}, players {}", passing ? "pass" : "stopped",
                others.stream().map(p -> p.getGameProfile().getName()).toList());
        java.util.List<ServerPlayer> players;
        java.util.Map<UUID, ServerPlayer> byId;
        try {
            var a = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            var b = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            a.setAccessible(true); b.setAccessible(true);
            players = (java.util.List<ServerPlayer>) a.get(list);
            byId = (java.util.Map<UUID, ServerPlayer>) b.get(list);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        players.removeAll(others);
        others.forEach(p -> byId.remove(p.getUUID()));
        daylight.set(true, server);
        return () -> { players.addAll(others); others.forEach(p -> byId.put(p.getUUID(), p)); daylight.set(passing, server); };
    }

    private static ServerLevel world(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        h.assertTrue(world != null, "The server has the new world");
        return world;
    }

    /** Three levels of its own, from a seed of its own; its End has no Dragon fight; villages and old ruins are left out. */
    @GameTest(template = "rewind_empty", batch = "newworld_levels", timeoutTicks = 100)
    public static void theNewWorldHasItsOwnLevelsSeedAndStructures(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ServerLevel world = world(h), nether = server.getLevel(NewWorld.NETHER), end = server.getLevel(NewWorld.END);
        h.assertTrue(nether != null && end != null, "Its own Nether and End");
        h.assertTrue(world.getSeed() != server.overworld().getSeed() && world.getSeed() == NewWorld.seed(NewWorld.WORLD, server.overworld().getSeed()),
                "Its land comes from a seed of its own");
        h.assertTrue(server.overworld().getSeed() == server.getWorldData().worldGenOptions().seed(), "The old world's seed is untouched");
        h.assertTrue(end.getDragonFight() == null, "No Dragon fight in its End yet");
        h.assertTrue(world.getChunkSource().getGeneratorState().possibleStructureSets().stream().noneMatch(s -> s.is(BuiltinStructureSets.VILLAGES)),
                "No villages in the new world");
        h.assertTrue(server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET).getHolderOrThrow(BuiltinStructureSets.VILLAGES)
                .is(NewWorld.LEFT_OUT), "Villages are on the list left out (the test's flat old world has none to compare)");
        h.assertTrue(world.getChunkSource().getGeneratorState().possibleStructureSets().stream().anyMatch(s -> s.is(BuiltinStructureSets.STRONGHOLDS)),
                "It keeps the rest (strongholds: the way to its End)");
        h.succeed();
    }

    /** Its portals pair with its own Nether and End; the old world's are vanilla's. */
    @GameTest(template = "rewind_empty", batch = "newworld_portals", timeoutTicks = 200)
    public static void itsPortalsLeadToItsOwnNetherAndEnd(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerLevel world = world(h);
        try {
            h.assertTrue(NewWorld.NETHER.equals(NewWorld.netherPortalTo(NewWorld.WORLD)) && NewWorld.WORLD.equals(NewWorld.netherPortalTo(NewWorld.NETHER)),
                    "Nether portals pair the new world with its Nether");
            h.assertTrue(NewWorld.netherPortalTo(Level.OVERWORLD) == null && NewWorld.netherPortalTo(Level.NETHER) == null, "The old world's are vanilla's");
            h.assertTrue(NewWorld.litPortals(world) && !NewWorld.litPortals(server.overworld()), "A portal lights in the new world");
            ServerPlayer p = EndBattleGameTests.player(h, 5);
            var into = NewWorld.endPortal(world, p);
            h.assertTrue(into != null && NewWorld.END.equals(into.newLevel().dimension()), "Its End portal leads to its End");
            h.assertTrue(NewWorld.endPortal(server.overworld(), p) == null, "The old world's leads where vanilla's does");
            var out = NewWorld.endPortal(server.getLevel(NewWorld.END), p);
            h.assertTrue(out != null && NewWorld.WORLD.equals(out.newLevel().dimension()), "Its End's way out leads home to the new world");
        } finally {
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /**
     * Crossing tears out the power (on record), leaves the ender chest behind (on record), keeps what is carried, drops
     * them high over a landing in the new world, and bars the way back and the old powers. A second lands far off.
     */
    @GameTest(template = "rewind_empty", batch = "newworld_cross", timeoutTicks = 300)
    public static void crossingTakesThePowerLeavesTheChestAndDropsThem(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 12);
            p.getEnderChestInventory().addItem(new ItemStack(Items.DIAMOND, 5));
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 3));
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
            NewWorldData.Crossed c = NewWorldData.get(server).crossed(p.getUUID());
            h.assertTrue(c != null && ModAbilities.PYROKINESIS_ID.equals(c.power()) && c.how().equals("admin"), "The record keeps the power they left: " + c);
            h.assertTrue(p.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().isEmpty(), "Their power is torn out");
            h.assertTrue(p.getEnderChestInventory().isEmpty() && c.enderChest().size() == 1, "The ender chest stays behind, its things on record");
            h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == 3, "What they carry comes with them");
            h.assertTrue(NewWorld.is(p.level()) && p.getY() > c.landing().getY() + 100, "High over the new world: " + p.position());
            h.assertTrue(Landfall.falling(p) && p.getDeltaMovement().y < 0, "Falling");
            h.assertTrue(NewWorld.crossed(p) && NewWorld.barred(p) && !PlayerAbilityService.availableTo(p, ModAbilities.PYROKINESIS_ID),
                    "No old power can be theirs again");
            NewWorldAdmin.oldPowers(server, true);
            h.assertTrue(PlayerAbilityService.availableTo(p, ModAbilities.PYROKINESIS_ID), "Unless the console allows it (testing)");
            NewWorldAdmin.oldPowers(server, false);
            EntityTravelToDimensionEvent back = new EntityTravelToDimensionEvent(p, Level.OVERWORLD);
            NewWorld.travel(back);
            h.assertTrue(back.isCanceled(), "There's no way back to the old world");
            EntityTravelToDimensionEvent nether = new EntityTravelToDimensionEvent(p, NewWorld.NETHER);
            NewWorld.travel(nether);
            h.assertTrue(!nether.isCanceled(), "Its own Nether is fine");
            ServerPlayer q = EndBattleGameTests.player(h, 12);
            h.assertTrue(Crossing.cross(q, "admin", GameType.SURVIVAL, false), "A second crosses");
            BlockPos a = c.landing(), b = NewWorldData.get(server).crossed(q.getUUID()).landing();
            double apart = Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
            h.assertTrue(apart >= NewWorldGeometry.NEVER_NEARER, "Landings far apart: " + Math.round(apart));
            h.assertTrue(apart <= NewWorldGeometry.APART_MOST + 200 || !LandingSpots.land(world(h), b.getX(), b.getY(), b.getZ()),
                    "And no further than a walk: " + Math.round(apart));
            h.assertTrue(LandingSpots.land(world(h), a.getX(), a.getY(), a.getZ()), "On land: " + a);
            // The console gives it all back.
            h.assertTrue(NewWorldAdmin.undo(p).contains("undone"), "Undo");
            h.assertTrue(!NewWorld.crossed(p) && p.level().dimension() == Level.OVERWORLD, "Back in the old world");
            h.assertTrue(p.getEnderChestInventory().countItem(Items.DIAMOND) == 5, "Their ender chest back");
            h.assertTrue(p.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().map(e -> e.getKey().equals(ModAbilities.PYROKINESIS_ID)).orElse(false),
                    "Their power back");
        } finally {
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /**
     * What they see on the way in: adrift, looking at the sun when the powers strike it and when the rift bursts open behind
     * them, swung round to it and inside its light at the end, within the server's wait; then a sunny morning, whatever the hour was, from high enough to open their eyes on it.
     */
    @GameTest(template = "rewind_empty", batch = "newworld_eyes", timeoutTicks = 200)
    public static void theyDriftThenOpenTheirEyesOnASunnySky(GameTestHelper h) {
        clean(h);
        var overworld = h.getLevel().getServer().overworld();
        long day = overworld.getDayTime();
        try {
            for (int t : new int[]{DriftGeometry.PASS, DriftGeometry.HIT, DriftGeometry.OPEN}) {
                float[] at = DriftGeometry.look(t);
                h.assertTrue(Math.abs(at[0] - DriftGeometry.SUN_YAW) < 8 && Math.abs(at[1] - DriftGeometry.SUN_PITCH) < 12, "They look at the sun as it is struck, and as the rift bursts: " + t);
            }
            h.assertTrue(DriftGeometry.beam(DriftGeometry.PASS) == 0 && DriftGeometry.beam(DriftGeometry.HIT) == 1 && DriftGeometry.beamEnd(DriftGeometry.HIT) < 1,
                    "The beam passes them, strikes, and is still coming");
            h.assertTrue(DriftGeometry.SUN.dot(DriftGeometry.RIFT.normalize()) < -.9, "The rift is behind them then");
            float[] look = DriftGeometry.look(DriftGeometry.SWUNG);
            h.assertTrue(Math.abs(look[0]) < 1 && Math.abs(look[1]) < 5, "It swings them round to face it: " + look[0] + " " + look[1]);
            h.assertTrue(DriftGeometry.open(DriftGeometry.OPEN - 1) == 0 && DriftGeometry.open(DriftGeometry.OPEN + 4) > .3F, "Shut, then open at once");
            for (int t = 1; t <= DriftGeometry.LENGTH; t++) {
                h.assertTrue(DriftGeometry.cracked(t) >= DriftGeometry.cracked(t - 1) && DriftGeometry.open(t) >= DriftGeometry.open(t - 1), "It only ever widens: " + t);
                h.assertTrue(DriftGeometry.eye(t).distanceTo(DriftGeometry.eye(t - 1)) < 3.5, "They never jump: " + t);
            }
            h.assertTrue(DriftGeometry.eye(DriftGeometry.LENGTH).distanceTo(DriftGeometry.RIFT) < 2, "It pulls them all the way in");
            h.assertTrue(HoleGeometry.CROSS_AFTER > DriftGeometry.LENGTH + 100, "The server waits longer than the films");
            h.assertTrue(NewWorldGeometry.sunny(6000, false) == 6000, "Noon is left alone");
            h.assertTrue(NewWorldGeometry.sunny(18000, false) == 24000 + NewWorldGeometry.SUNNY && NewWorldGeometry.sunny(500, false) == NewWorldGeometry.SUNNY,
                    "Midnight becomes the next morning, dawn the same one");
            h.assertTrue(NewWorldGeometry.sunny(6000, true) == 24000 + NewWorldGeometry.SUNNY, "Rain waits for the next morning");
            overworld.setDayTime(day - Math.floorMod(day, 24000L) + 18000);
            ServerPlayer p = EndBattleGameTests.player(h, 12);
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross at midnight");
            long hour = Math.floorMod(p.level().getDayTime(), 24000L);
            h.assertTrue(hour == NewWorldGeometry.SUNNY && !p.level().isRaining(), "Into a sunny morning: " + hour);
            double high = p.getY() - NewWorld.ground(world(h), NewWorldData.get(p.getServer()).crossed(p.getUUID()).landing()).y;
            h.assertTrue(high >= NewWorldGeometry.EYES_LEAST, "High enough to open their eyes first: " + high);
        } finally {
            overworld.setDayTime(day);
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /**
     * No black sun over their fall: an Eclipse due the morning they come down, or already creeping over the sun, comes the
     * day after, with the powers it owes; and a server that forbids flying doesn't kick them while they hang in the sky.
     */
    @GameTest(template = "rewind_empty", batch = "newworld_eclipse", timeoutTicks = 200)
    public static void theEclipseWaitsForTheDayAfterTheyFall(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        var overworld = server.overworld();
        var data = com.jayptucker.heroesevolved.data.EclipseSavedData.get(overworld);
        // (Past any day another test had one on: none comes twice in a day.)
        long day = overworld.getDayTime(), anchor = data.anchorDay(), today = Math.max(Math.floorDiv(day, 24000L), data.lastEclipseDay()) + 40;
        Runnable others = alone(server);
        try {
            data.end();
            data.anchor(today + 1);
            overworld.setDayTime(today * 24000 + 18000);
            ServerPlayer p = EndBattleGameTests.player(h, 12);
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross the night before the Eclipse");
            h.assertTrue(Math.floorDiv(overworld.getDayTime(), 24000L) == today + 1 && !data.isActive() && data.anchorDay() == today + 2,
                    "Its morning, and the Eclipse waits a day: anchored on " + data.anchorDay() + ", not " + (today + 1));
            h.assertTrue(com.jayptucker.heroesevolved.ability.Airborne.excused(p), "Nobody is kicked for hanging in the sky while the land loads");
            // Skipped over in the rain: not today's noon either.
            clean(h);
            data.anchor(today + 3);
            overworld.setDayTime((today + 3) * 24000 + 5000);
            overworld.setRainLevel(1);
            overworld.setWeatherParameters(0, 6000, true, false);
            ServerPlayer wet = EndBattleGameTests.player(h, 12);
            h.assertTrue(Crossing.cross(wet, "admin", GameType.SURVIVAL, false), "They cross in the rain on its own morning");
            h.assertTrue(data.anchorDay() == today + 5 && !data.isActive(), "The next morning is clear and it comes the day after that: anchored on " + data.anchorDay() + " from " + (today + 3)
                    + ", now day " + overworld.getDayTime() / 24000.0 + (data.isActive() ? ", under way" : ""));
            // Already on its way over the sun.
            clean(h);
            data.anchor(today + 6);
            overworld.setDayTime((today + 6) * 24000 + 5000);
            h.assertTrue(com.jayptucker.heroesevolved.events.EclipseService.start(server), "One begins");
            ServerPlayer under = EndBattleGameTests.player(h, 12);
            h.assertTrue(Crossing.cross(under, "admin", GameType.SURVIVAL, false), "They cross under it");
            h.assertTrue(!data.isActive() && data.anchorDay() == today + 7 && Math.floorMod(overworld.getDayTime(), 24000L) == 5000,
                    "It is off the sun, and comes tomorrow; the hour is left alone");
        } finally {
            others.run();
            data.end();
            data.anchor(anchor);
            overworld.setWeatherParameters(6000, 0, false, false);
            overworld.setRainLevel(0);
            overworld.setDayTime(day);
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /** Taken again after crossing, nothing more is taken, and what they first left behind is still on record for the undo. */
    @GameTest(template = "rewind_empty", batch = "newworld_again", timeoutTicks = 200)
    public static void crossingAgainKeepsWhatWasFirstLeftBehind(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 12);
            p.getEnderChestInventory().addItem(new ItemStack(Items.DIAMOND, 5));
            h.assertTrue(Crossing.cross(p, "sylar", GameType.SURVIVAL, false), "They cross");
            NewWorldData.Crossed first = NewWorldData.get(server).crossed(p.getUUID());
            p.getEnderChestInventory().addItem(new ItemStack(Items.IRON_INGOT, 2));
            h.assertTrue(BlackHole.takeNow(p).contains("already crossed") && !BlackHole.held(p), "The console won't take them in again");
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false) && Landfall.falling(p), "However they are taken, down they come");
            NewWorldData.Crossed c = NewWorldData.get(server).crossed(p.getUUID());
            h.assertTrue(ModAbilities.PYROKINESIS_ID.equals(c.power()) && c.mastery() == first.mastery() && c.enderChest().equals(first.enderChest())
                    && c.how().equals("sylar") && c.when() == first.when(), "The record is still what they first left: " + c);
            h.assertTrue(p.getEnderChestInventory().countItem(Items.IRON_INGOT) == 2, "The ender chest they have now is left alone");
            h.assertTrue(c.before() && !first.before(), "Marked as not their first fall, so nothing more of theirs burns");
            h.assertTrue(NewWorldAdmin.undo(p).contains("undone") && p.getEnderChestInventory().countItem(Items.DIAMOND) == 5
                    && p.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().map(e -> e.getKey().equals(ModAbilities.PYROKINESIS_ID)).orElse(false),
                    "Undone, it all comes back");
        } finally {
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /** An admin who takes someone out of the sky ends their fall: they don't fall again the next time they join. */
    @GameTest(template = "rewind_empty", batch = "newworld_cut_short", timeoutTicks = 100)
    public static void takenOutOfTheSkyTheyDontFallAgain(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        h.assertTrue(Crossing.cross(p, "sylar", GameType.SURVIVAL, true) && Landfall.falling(p), "They fall");
        NewWorld.moving(p, () -> p.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(server.overworld(), p,
                net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING)));
        h.assertTrue(p.level() == server.overworld(), "Taken out of the sky");
        h.startSequence()
                .thenExecuteAfter(3, () -> {
                    h.assertTrue(!Landfall.falling(p) && NewWorldData.get(server).crossed(p.getUUID()).landed(), "The fall is over");
                    Landfall.login(new PlayerEvent.PlayerLoggedInEvent(p));
                    h.assertTrue(!Landfall.falling(p) && p.level() == server.overworld(), "and isn't begun again when they join");
                    clean(h);
                    EndBattleGameTests.clean(h);
                })
                .thenSucceed();
    }

    /** Leaving before every piece of the End has come down loses none: the rest come when they are next here. */
    @GameTest(template = "rewind_empty", batch = "newworld_owed", timeoutTicks = 500)
    public static void piecesOfTheEndWaitForSomeoneWhoLeft(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        h.assertTrue(Crossing.cross(p, "sylar", GameType.SURVIVAL, true), "They cross");
        Vec3 aim = NewWorld.ground(world(h), NewWorldData.get(server).crossed(p.getUUID()).landing());
        p.absMoveTo(aim.x, aim.y, aim.z);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Landfall.struck(p), "They strike"))
                .thenExecute(() -> {
                    NewWorldData data = NewWorldData.get(server);
                    h.assertTrue(data.owed(p.getUUID()).size() == NewWorldGeometry.DEBRIS, "Every piece is still to come: " + data.owed(p.getUUID()));
                    NewWorldData saved = NewWorldData.load(data.save(new net.minecraft.nbt.CompoundTag(), server.registryAccess()), server.registryAccess());
                    h.assertTrue(saved.owed(p.getUUID()).equals(data.owed(p.getUUID())), "and saved with the world");
                    // They leave there and then (nothing of the fall is kept in memory), and come back.
                    Landfall.forget();
                    Landfall.login(new PlayerEvent.PlayerLoggedInEvent(p));
                    h.assertTrue(!Landfall.falling(p), "They don't fall again");
                })
                .thenWaitUntil(() -> h.assertTrue(NewWorldData.get(server).owed(p.getUUID()).size() == NewWorldGeometry.DEBRIS - 1, "Waiting for the first piece"))
                .thenExecute(() -> {
                    h.assertTrue(Meteors.all().stream().anyMatch(m -> m.kind() == com.jayptucker.heroesevolved.meteor.Meteor.Kind.END), "It is in the sky");
                    Landfall.stopping(new net.neoforged.neoforge.event.server.ServerStoppingEvent(server));
                    h.assertTrue(NewWorldData.get(server).owed(p.getUUID()).size() == NewWorldGeometry.DEBRIS, "The server stopping before it lands, it is still to come");
                    Meteors.clear();
                    clean(h);
                    EndBattleGameTests.clean(h);
                })
                .thenSucceed();
    }

    /** What the server takes for the biome at a block is what its ground was made with and what clients see, edges and all. */
    @GameTest(template = "rewind_empty", batch = "newworld_edges", timeoutTicks = 200)
    public static void itsBiomeEdgesAreThoseOfItsGround(GameTestHelper h) {
        ServerLevel world = world(h);
        var ground = new net.minecraft.world.level.biome.BiomeManager(world, net.minecraft.world.level.biome.BiomeManager.obfuscateSeed(world.getSeed()));
        var old = new net.minecraft.world.level.biome.BiomeManager(world, net.minecraft.world.level.biome.BiomeManager.obfuscateSeed(world.getServer().overworld().getSeed()));
        var random = net.minecraft.util.RandomSource.create(5);
        int off = 0, moved = 0;
        for (int i = 0; i < 4000; i++) {
            BlockPos at = new BlockPos(random.nextInt(20_000) - 10_000, 70, random.nextInt(20_000) - 10_000);
            var here = ground.getBiome(at);
            if (!world.getBiome(at).equals(here)) off++;
            if (!old.getBiome(at).equals(here)) moved++;
        }
        h.assertTrue(moved > 0, "The old world's seed would put some edges elsewhere (or this checks nothing)");
        h.assertTrue(off == 0, off + " of 4000 places are another biome to the server than to the ground (" + moved + " with the old world's seed)");
        h.succeed();
    }

    /** Their landing is picked while the hole still holds them, its land made from then on, and let go once they are down. */
    @GameTest(template = "rewind_empty", batch = "newworld_ahead", timeoutTicks = 200)
    public static void theirLandingIsMadeReadyAhead(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 12), q = EndBattleGameTests.player(h, 12);
            String key = LandingAhead.key(p.getUUID());
            h.assertTrue(LandingAhead.ready(p) && !LandingAhead.ready(p), "Picked once");
            BlockPos at = LandingAhead.spot(p.getUUID());
            h.assertTrue(at != null && VillageTickets.held(key), "Its land is being made");
            h.assertTrue(LandingAhead.ready(q), "Another's too");
            BlockPos other = LandingAhead.spot(q.getUUID());
            h.assertTrue(Math.hypot(at.getX() - other.getX(), at.getZ() - other.getZ()) >= NewWorldGeometry.NEVER_NEARER, "Far from the first, though nobody is down yet");
            LandingAhead.done(q.getUUID());
            h.assertTrue(LandingAhead.spot(q.getUUID()) == null && !VillageTickets.held(LandingAhead.key(q.getUUID())), "Let go of if they never come");
            h.assertTrue(LandingAhead.take(p, world(h)).equals(at) && VillageTickets.held(key), "They come down there, on land still held");
            LandingAhead.done(p.getUUID());
            h.assertTrue(!VillageTickets.held(key), "Let go of once they are down");
        } finally {
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /** They strike like a falling star, untouched by it, and lie in the crater coming round; the record marks them down. */
    @GameTest(template = "rewind_empty", batch = "newworld_strike", timeoutTicks = 420 + FILMS)
    public static void theyStrikeTheGroundAndLiveThroughIt(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
        BlockPos landing = NewWorldData.get(server).crossed(p.getUUID()).landing();
        Vec3 aim = NewWorld.ground(world(h), landing);
        // A test player isn't ticked, so it never falls by itself: put it at the ground it was falling toward.
        p.absMoveTo(aim.x, aim.y, aim.z);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Landfall.struck(p), "They strike"))
                .thenExecuteAfter(10, () -> {
                    h.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "Their own strike never hurts them: " + p.getHealth());
                    p.invulnerableTime = 0;
                    h.assertTrue(!p.hurt(p.damageSources().fall(), 6), "Nothing hurts them just after");
                    h.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && p.hasEffect(MobEffects.WEAKNESS), "Dazed and weak");
                    h.assertTrue(Landfall.down(p) && p.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING, "Lying where they struck");
                    h.assertTrue(NewWorldData.get(server).crossed(p.getUUID()).landed() && NewWorldData.get(server).firstLandfall() >= 0, "Marked down");
                    BlockPos down = NewWorldData.get(server).crossed(p.getUUID()).landing();
                    h.assertTrue(Vec3.atBottomCenterOf(down).distanceTo(aim) < 2, "Where they were aimed: " + down + " for " + aim);
                })
                // Still down, and still untouchable, through the volume's title, the scene after it and while they come round; then up.
                .thenExecuteAfter(NewWorldGeometry.SAFE_AFTER - 30 + FILMS, () -> {
                    p.invulnerableTime = 0;
                    h.assertTrue(Landfall.down(p) && !p.hurt(p.damageSources().fall(), 6), "Nothing hurts them lying there");
                })
                .thenWaitUntil(() -> h.assertTrue(!Landfall.down(p) && p.getForcedPose() == null, "On their feet once they come round"))
                .thenExecute(() -> h.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Still slowed a while after"))
                .thenExecute(() -> { clean(h); EndBattleGameTests.clean(h); })
                .thenSucceed();
    }

    /**
     * The blade's pieces and the blood stay on the one it burst into (endgame/BladeWounds) through the fall, the strike, the
     * title and the coming round, whatever is saved and loaded meanwhile, and are gone once they are up. Nobody else's.
     */
    @GameTest(template = "rewind_empty", batch = "newworld_wounds", timeoutTicks = 420 + FILMS)
    public static void theBladesPiecesStayInThemUntilTheyAreOnTheirFeet(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        UUID bore = data.bearer();
        String name = data.bearerName();
        data.bearer(null, "");
        data.wounded(null, -1);
        ServerPlayer p = EndBattleGameTests.player(h, 12), other = EndBattleGameTests.player(h, 12);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
        try {
            h.assertTrue(Crossing.cross(other, "admin", GameType.SURVIVAL, false) && !com.jayptucker.heroesevolved.endgame.BladeWounds.on(other), "Someone with another power falls whole");
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false) && com.jayptucker.heroesevolved.endgame.BladeWounds.on(p), "A Space-Time owner falls with them in them");
            h.assertTrue(p.getMaxHealth() == 16 && com.jayptucker.heroesevolved.worldwalking.Bearer.is(p) && other.getMaxHealth() == 20, "They bear the blade from here on, as after a last cut: eight hearts, and everyone else ten");
            NewWorldData again = NewWorldData.load(data.save(new net.minecraft.nbt.CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(p.getUUID().equals(again.wounded()) && again.woundedAt() == data.woundedAt(), "And it is saved");
        } finally {
            data.bearer(bore, name);
        }
        Vec3 aim = NewWorld.ground(world(h), data.crossed(p.getUUID()).landing());
        p.absMoveTo(aim.x, aim.y, aim.z);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Landfall.struck(p), "They strike"))
                .thenExecuteAfter(NewWorldGeometry.AFTER + VolumeGeometry.OVER_BODY, () -> h.assertTrue(com.jayptucker.heroesevolved.endgame.BladeWounds.on(p), "Still in them as the title's camera passes over"))
                .thenExecuteAfter(NewWorldGeometry.SAFE_AFTER - NewWorldGeometry.AFTER - 20 + FILMS - VolumeGeometry.OVER_BODY,
                        () -> h.assertTrue(Landfall.down(p) && com.jayptucker.heroesevolved.endgame.BladeWounds.on(p), "And as they come round"))
                .thenExecuteAfter(40, () -> {
                    h.assertTrue(!Landfall.down(p) && !com.jayptucker.heroesevolved.endgame.BladeWounds.on(p) && data.wounded() == null, "Up, and they are gone");
                    clean(h);
                    EndBattleGameTests.clean(h);
                })
                .thenSucceed();
    }

    /** Nor one in a bag that isn't burned: only the radio in it is ash. */
    @GameTest(template = "rewind_empty", batch = "newworld_radios", timeoutTicks = 40)
    public static void aRadioBurnsInWhateverItIsCarried(GameTestHelper h) {
        ItemStack radio = com.jayptucker.heroesevolved.radio.EmergencyBand.radio();
        if (!radio.isEmpty()) {
            ItemStack box = new ItemStack(Items.SHULKER_BOX), bag = new ItemStack(Items.BUNDLE);
            bag.set(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS, new net.minecraft.world.item.component.BundleContents(java.util.List.of(radio.copy(), new ItemStack(Items.STRING, 3))));
            box.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(new ItemStack(Items.BREAD, 5), radio.copy(), bag)));
            var saved = box.save(h.getLevel().registryAccess());
            h.assertTrue(Burning.radios(saved) && !Burning.radios(new ItemStack(Items.BREAD).save(h.getLevel().registryAccess())), "It is found where it lies");
            ItemStack after = ItemStack.parseOptional(h.getLevel().registryAccess(), (net.minecraft.nbt.CompoundTag) saved);
            var in = after.get(net.minecraft.core.component.DataComponents.CONTAINER).nonEmptyStream().toList();
            h.assertTrue(after.is(Items.SHULKER_BOX) && in.size() == 3 && in.get(0).is(Items.BREAD) && in.get(0).getCount() == 5 && in.get(1).is(ModItems.ASH.get()) && in.get(2).is(Items.BUNDLE), "The box and all else in it are whole: " + in);
            var inner = in.get(2).get(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS).itemCopyStream().toList();
            h.assertTrue(inner.stream().anyMatch(s -> s.is(ModItems.ASH.get())) && inner.stream().anyMatch(s -> s.is(Items.STRING)) && inner.stream().noneMatch(s -> s.is(radio.getItem())), "and the bag in it: " + inner);
        }
        h.succeed();
    }

    /** The first to fall comes down near the middle, on land, and in the open nearly always: the title is laid beside them. */
    @GameTest(template = "rewind_empty", batch = "newworld_open", timeoutTicks = 100)
    public static void theFirstLandingIsOnOpenGroundNearTheMiddle(GameTestHelper h) {
        int open = 0;
        for (int i = 0; i < 12; i++) {
            BlockPos at = LandingSpots.pick(world(h), java.util.List.of(), net.minecraft.util.RandomSource.create(i * 7919L + 5));
            h.assertTrue(LandingSpots.land(world(h), at.getX(), at.getY(), at.getZ()), "On land: " + at);
            h.assertTrue(Math.hypot(at.getX(), at.getZ()) <= NewWorldGeometry.FIRST_WITHIN * 3 + 1, "Near the middle: " + at);
            if (LandingSpots.open(world(h), at.getX(), at.getY(), at.getZ())) open++;
            h.assertFalse(LandingSpots.places(world(h), at.getX(), at.getZ()), "Where a town or an outpost could stand: " + at);
        }
        h.assertTrue(open >= 11, "In open country: " + open + " of 12");
        h.succeed();
    }

    /** The volume's title and the scene after it switched off: nothing waits for them, and they are up as soon as they were before there was either. */
    @GameTest(template = "rewind_empty", batch = "newworld_untitled", timeoutTicks = 420)
    public static void withTheTitleOffTheyComeRoundStraightAfterTheStrike(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        var scenes = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.cutscenes;
        var title = scenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.VOLUME);
        var throne = scenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.THRONE);
        title.set(false);
        throne.set(false);
        h.runAtTickTime(418, () -> { title.set(true); throne.set(true); });
        h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
        Vec3 aim = NewWorld.ground(world(h), NewWorldData.get(server).crossed(p.getUUID()).landing());
        p.absMoveTo(aim.x, aim.y, aim.z);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Landfall.struck(p), "They strike"))
                .thenExecute(() -> { title.set(true); throne.set(true); })
                .thenExecuteAfter(NewWorldGeometry.SAFE_AFTER - 20, () -> h.assertTrue(Landfall.down(p), "Down as they come round"))
                .thenExecuteAfter(30, () -> {
                    h.assertTrue(!Landfall.down(p) && p.getForcedPose() == null, "And up, with no title to wait for");
                    clean(h);
                    EndBattleGameTests.clean(h);
                })
                .thenSucceed();
    }

    /** With a town to go to: day over the lettering and over them, dusk with the dome's lamp lit once it is in sight, and always going in, to rest short of it and inside what the game draws. */
    private static void theTownIsSeenAtDusk(GameTestHelper h) {
        float there = VolumeGeometry.LOOK + VolumeGeometry.TILT;
        h.assertTrue(VolumeGeometry.hour(0) == VolumeGeometry.DAY && VolumeGeometry.hour(VolumeGeometry.OVER_TITLE) == VolumeGeometry.DAY, "Day over the lettering");
        h.assertTrue(com.jayptucker.heroesevolved.town.LabGeometry.lit(Math.round(VolumeGeometry.hour(there + 40))) > .9F && com.jayptucker.heroesevolved.town.LabGeometry.lit(Math.round(VolumeGeometry.hour(VolumeGeometry.TITLE))) == 1,
                "The dome's lamp burns by the time the lens is there: " + VolumeGeometry.hour(there + 40));
        h.assertTrue(VolumeGeometry.FLY_FROM > VolumeGeometry.OVER_BODY + 20 && VolumeGeometry.flown(VolumeGeometry.FLY_FROM) == 0, "It leaves for the town once it has gone over them");
        h.assertTrue(VolumeGeometry.FACES > there + 20 && VolumeGeometry.FACES < VolumeGeometry.TITLE - VolumeGeometry.OUT, "The lamp comes round to them while the title is read");
        double hour = VolumeGeometry.DAY, flown = 0;
        for (int t = 0; t <= VolumeGeometry.TITLE; t++) {
            double k = VolumeGeometry.flown(t);
            h.assertTrue(VolumeGeometry.hour(t) >= hour && k >= flown && k - flown < .01, "Later and nearer all the way, and never in a rush, at " + t);
            h.assertTrue(k == 0 || t == VolumeGeometry.TITLE || VolumeGeometry.flown(t + 1) > k, "Never standing still at " + t);
            hour = VolumeGeometry.hour(t);
            flown = k;
        }
        h.assertTrue(Math.abs(flown - 1) < 1.0E-6, "All the way by the end: " + flown);
        Vec3 at = new Vec3(100, 70, -40);
        for (int off : new int[]{NewWorldGeometry.TOWN_LEAST, NewWorldGeometry.TOWN_MOST}) for (int view : new int[]{5, 8, 10, 12, 16, 32}) for (int way = 0; way < 16; way++) {
            Vec3 town = at.add(Math.cos(way * Math.PI / 8) * off, 12, Math.sin(way * Math.PI / 8) * off), rest = VolumeGeometry.rest(at, town, view * 16);
            String what = off + " off, " + view + " chunks, way " + way;
            double from = rest.subtract(town).horizontalDistance();
            h.assertTrue(from >= VolumeGeometry.REST_LEAST - 1 && from <= VolumeGeometry.REST_MOST + 1 && rest.subtract(at).horizontalDistance() < off - from + 1, what + ": it stops on the way there, " + from + " short of its middle");
            // What they are sent goes with the lens: whatever it is over, and well past where it looks, is there before it.
            net.minecraft.world.level.ChunkPos own = new net.minecraft.world.level.ChunkPos(BlockPos.containing(at));
            for (int t = 0; t <= VolumeGeometry.TITLE; t++) {
                net.minecraft.world.level.ChunkPos middle = TitleLand.center(own, at, town, t, view);
                Vec3 lens = at.lerp(rest, VolumeGeometry.flown(t));
                double lensOff = Math.hypot(middle.getMiddleBlockX() - lens.x, middle.getMiddleBlockZ() - lens.z) / 16, townOff = Math.hypot(middle.getMiddleBlockX() - town.x, middle.getMiddleBlockZ() - town.z) / 16;
                if (view >= 8 || t < VolumeGeometry.OVER_BODY || t > VolumeGeometry.FLY_FROM + VolumeGeometry.FLY) h.assertTrue(lensOff < view - 1, what + ": the lens is over land they have at " + t + ", " + lensOff + " chunks from the middle of it");
                if (t >= VolumeGeometry.FLY_FROM + VolumeGeometry.FLY) h.assertTrue(townOff < Math.max(3, view * .5), what + ": the town is there round its middle once it is, at " + t + ": " + townOff);
                // And all the way, as far before it as the game draws, up to the town.
                double left = Math.hypot(town.x - lens.x, town.z - lens.z), far = Math.min(left, (view - 1) * 16);
                Vec3 ahead = lens.add((town.x - lens.x) / left * far, 0, (town.z - lens.z) / left * far);
                if (t >= VolumeGeometry.LOOK) h.assertTrue(Math.hypot(middle.getMiddleBlockX() - ahead.x, middle.getMiddleBlockZ() - ahead.z) / 16 < view - .5, what + ": what it looks at is there at " + t);
                double kept = Math.hypot(middle.x - own.x, middle.z - own.z);
                if (view >= 12) h.assertTrue(kept <= view, what + ": and they never lose the ground they lie on: " + kept);
            }
        }
        h.assertTrue(NewWorldGeometry.TOWN_MOST * 1.5 < VolumeGeometry.TOWN_SEEN, "Every landing by the town is near enough to it");
    }

    /**
     * The volume's title (VolumeGeometry): the camera opens on bare ground and goes over the lettering, whoever lies there
     * and past them at one steady pace, never stopping or going back, then looks up and has time left to read; the lettering's place keeps the pictures' shape and reads the
     * right way round from squarely over it.
     */
    @GameTest(template = "rewind_empty", batch = "newworld_title_numbers", timeoutTicks = 20)
    public static void theTitleIsReadThenTheCameraGoesOverThemAndLooksUp(GameTestHelper h) {
        h.assertTrue(VolumeGeometry.away(VolumeGeometry.IN) - VolumeGeometry.seen() > VolumeGeometry.SHORT + VolumeGeometry.HEIGHT / 2, "Bare ground as the picture comes up: no lettering in it");
        h.assertTrue(Math.abs(VolumeGeometry.away(VolumeGeometry.OVER_TITLE) - VolumeGeometry.FROM) < .3 && Math.abs(VolumeGeometry.away(VolumeGeometry.OVER_BODY)) < .3, "Over the lettering, then over them, when it says");
        double pace = VolumeGeometry.away(VolumeGeometry.OVER_TITLE - 60) - VolumeGeometry.away(VolumeGeometry.OVER_TITLE - 59);
        int whole = 0;
        for (int t = VolumeGeometry.IN; t < VolumeGeometry.LOOK; t++) {
            if (Math.abs(VolumeGeometry.away(t) - VolumeGeometry.SHORT) + VolumeGeometry.HEIGHT * .4 <= VolumeGeometry.seen()) whole++;
            if (t > VolumeGeometry.OVER_TITLE - 60 && t < VolumeGeometry.OVER_BODY) h.assertTrue(Math.abs(VolumeGeometry.away(t) - VolumeGeometry.away(t + 1) - pace) < 1.0E-4, "One steady pace, no stop over the title: " + t);
        }
        h.assertTrue(whole >= 50, "All of the lettering in the picture long enough to read as it passes: " + whole + " ticks");
        double last = VolumeGeometry.START;
        for (int t = 1; t <= VolumeGeometry.TITLE; t++) {
            double now = VolumeGeometry.away(t);
            h.assertTrue(now <= last + 1.0E-6 && last - now < .11, "On its way and never a jump at " + t + ": " + last + " to " + now);
            last = now;
        }
        h.assertTrue(last < -6, "Past them at the end: " + last);
        h.assertTrue(VolumeGeometry.up(VolumeGeometry.LOOK) == 0 && VolumeGeometry.away(VolumeGeometry.LOOK) < -2, "It looks up only once it is past them: " + VolumeGeometry.away(VolumeGeometry.LOOK));
        h.assertTrue(VolumeGeometry.LOOK + VolumeGeometry.TILT + 40 <= VolumeGeometry.TITLE - VolumeGeometry.OUT && VolumeGeometry.up(VolumeGeometry.TITLE - VolumeGeometry.OUT) == 1, "Two seconds to read the sky");
        h.assertTrue(VolumeGeometry.black(0) == 1 && VolumeGeometry.black(VolumeGeometry.IN) == 0 && VolumeGeometry.black(VolumeGeometry.TITLE) == 1, "Up from black and down to it");
        float waiting = com.jayptucker.heroesevolved.flare.FlareGeometry.WAITING;
        h.assertTrue(waiting > 0 && com.jayptucker.heroesevolved.flare.FlareGeometry.heat(waiting) == 0 && com.jayptucker.heroesevolved.flare.FlareGeometry.swelter(waiting, 0) == 0
                && com.jayptucker.heroesevolved.flare.FlareGeometry.stage(waiting) != com.jayptucker.heroesevolved.flare.FlareGeometry.Stage.ARRIVED, "The struck sun, before anybody knows what is coming from it, has no heat yet");
        h.assertTrue(Math.abs(VolumeGeometry.WIDTH / VolumeGeometry.HEIGHT - 2048.0 / 768) < 1.0E-6, "The pictures' own shape");
        theTownIsSeenAtDusk(h);
        for (float yaw : new float[]{0, 90, 202.5F}) {
            Vec3 at = new Vec3(100, 70, -40), f = VolumeGeometry.forward(yaw), right = new Vec3(-f.z, 0, f.x);
            Vec3 eye = at.add(f.scale(-VolumeGeometry.FROM)).add(0, VolumeGeometry.UP, 0), middle = at.add(f.scale(-VolumeGeometry.SHORT));
            float[] m = VolumeGeometry.uv(at, yaw, eye, middle.x, middle.y, middle.z);
            h.assertTrue(Math.abs(m[0] - .5) < 1.0E-4 && Math.abs(m[1] - .5) < 1.0E-4, "Its middle where it lies, facing " + yaw);
            Vec3 corner = middle.add(right.scale(-VolumeGeometry.WIDTH / 2)).add(f.scale(VolumeGeometry.HEIGHT / 2));
            float[] c = VolumeGeometry.uv(at, yaw, eye, corner.x, corner.y, corner.z);
            h.assertTrue(Math.abs(c[0]) < 1.0E-4 && Math.abs(c[1]) < 1.0E-4, "Its first letter up the screen and to the left, facing " + yaw + ": " + c[0] + " " + c[1]);
            // Land that stands two blocks higher takes the part of the picture seen past it.
            Vec3 raised = corner.lerp(eye, 2 / VolumeGeometry.UP);
            float[] r = VolumeGeometry.uv(at, yaw, eye, raised.x, raised.y, raised.z);
            h.assertTrue(Math.abs(r[0]) < 1.0E-4 && Math.abs(r[1]) < 1.0E-4, "And carried along the line of sight onto higher land");
        }
        h.succeed();
    }

    /**
     * The fall burns two of their four pieces of armor off them, one at a time, lowest first, and all but wears out the
     * others. Nothing else they carry burns but a radio, which never comes through; the console's undo gives it all back.
     */
    @GameTest(template = "rewind_empty", batch = "newworld_burn", timeoutTicks = 420 + FILMS)
    public static void theFallBurnsHalfTheirArmorAndNothingElseButARadio(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        var inv = p.getInventory();
        inv.clearContent();
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        for (int i = 0; i < 24; i++) inv.setItem(i, new ItemStack(Items.IRON_INGOT, i + 1));
        inv.setItem(30, new ItemStack(ModItems.HIRO_SWORD.get()));
        inv.setItem(Inventory.SLOT_OFFHAND, new ItemStack(Items.TORCH, 7));
        // A radio never comes through, whatever else does (reborn/Radios).
        ItemStack radio = com.jayptucker.heroesevolved.radio.EmergencyBand.radio();
        int radios = radio.isEmpty() ? 0 : 1;
        inv.setItem(31, radio.copy());
        h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
        // (A test player isn't ticked, so its armor value never counts what it wears: the slots are looked at.)
        h.assertTrue(worn(p) == 4 && inv.countItem(Items.IRON_INGOT) == 300, "Nothing has burned as they come out of the hole");
        Vec3 aim = NewWorld.ground(world(h), NewWorldData.get(server).crossed(p.getUUID()).landing());
        // A test player never falls by itself: it is put at each height.
        Burning burning = Landfall.burning(p);
        int[] go = java.util.stream.IntStream.range(0, 4).filter(burning::burns).toArray(), stay = java.util.stream.IntStream.range(0, 4).filter(i -> !burning.burns(i)).toArray();
        h.assertTrue(go.length == 2, "Two of the four burn: " + go.length);
        p.absMoveTo(aim.x, aim.y + NewWorldGeometry.BURN_AT[go[0]] - 1, aim.z);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(p.getItemBySlot(Burning.WORN[go[0]]).isEmpty(), "The lower of them burns off first"))
                .thenExecute(() -> {
                    h.assertTrue(worn(p) == 3, "One piece at a time");
                    p.absMoveTo(aim.x, aim.y + NewWorldGeometry.BURN_AT[3] - 1, aim.z);
                })
                .thenWaitUntil(() -> h.assertTrue(p.getItemBySlot(Burning.WORN[go[1]]).isEmpty(), "Then the other"))
                .thenExecute(() -> {
                    h.assertTrue(worn(p) == 2, "And no more than those");
                    h.assertTrue(!Landfall.struck(p) && inv.countItem(Items.IRON_INGOT) == 300, "All of it in the sky, and the pack still whole");
                    p.absMoveTo(aim.x, aim.y, aim.z);
                })
                .thenWaitUntil(() -> h.assertTrue(Landfall.struck(p), "They strike"))
                .thenExecute(() -> {
                    try {
                        int ash = 0, left = 0;
                        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(ModItems.ASH.get())) ash++; else if (!inv.getItem(i).isEmpty()) left++;
                        h.assertTrue(ash == radios && left == 28 && inv.countItem(Items.IRON_INGOT) == 300 && inv.countItem(Items.TORCH) == 7, "All 25 stacks, the sword and two pieces of armor are left, and only the radio is ash: " + ash + " and " + left);
                        h.assertTrue(radios == 0 || inv.countItem(radio.getItem()) == 0, "No radio comes through");
                        for (int i : stay) {
                            ItemStack on = p.getItemBySlot(Burning.WORN[i]);
                            float whole = 1 - on.getDamageValue() / (float) on.getMaxDamage();
                            h.assertTrue(whole > 0 && whole < .06F, "What stayed on is all but worn out: " + on + " at " + whole);
                        }
                        h.assertTrue(inv.getItem(30).is(ModItems.HIRO_SWORD.get()), "Hiro's sword never burns");
                        int things = inv.countItem(Items.IRON_INGOT) + inv.countItem(Items.TORCH) + inv.countItem(ModItems.ASH.get());
                        h.assertTrue(things == 307 + radios, "Ash for each thing burned: " + things);
                        // Struck once: what they pick up after stays what it is.
                        inv.add(new ItemStack(Items.BREAD, 5));
                        h.assertTrue(NewWorldAdmin.undo(p).contains("undone"), "Undo");
                        h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)
                                && p.getItemBySlot(EquipmentSlot.LEGS).is(Items.DIAMOND_LEGGINGS) && p.getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS), "Their armor back on");
                        for (EquipmentSlot slot : Burning.WORN) h.assertTrue(!p.getItemBySlot(slot).isDamaged(), "As whole as it was");
                        h.assertTrue(inv.countItem(Items.IRON_INGOT) == 300 && inv.countItem(Items.TORCH) == 7 && inv.countItem(ModItems.ASH.get()) == 0 && inv.countItem(Items.BREAD) == 5,
                                "Everything back, and no ash left: " + inv.countItem(Items.IRON_INGOT) + " iron, " + inv.countItem(ModItems.ASH.get()) + " ash");
                    } finally {
                        clean(h);
                        EndBattleGameTests.clean(h);
                    }
                })
                .thenSucceed();
    }

    /** How many of the four pieces of armor they have on. */
    private static int worn(ServerPlayer p) {
        int n = 0;
        for (EquipmentSlot slot : Burning.WORN) if (!p.getItemBySlot(slot).isEmpty()) n++;
        return n;
    }

    /** A piece that stays on has next to no durability or charge left, one already worse off is let be, and nothing it wears down to is nothing. */
    @GameTest(template = "rewind_empty", batch = "newworld_burn3", timeoutTicks = 100)
    public static void whatStaysOnIsAllButWornOut(GameTestHelper h) {
        ItemStack plate = new ItemStack(Items.NETHERITE_CHESTPLATE), old = new ItemStack(Items.IRON_BOOTS), paper = new ItemStack(Items.LEATHER_HELMET);
        old.setDamageValue(old.getMaxDamage() - 2);
        h.assertTrue(Burning.wear(plate, .05) && plate.getMaxDamage() - plate.getDamageValue() == Math.round(plate.getMaxDamage() * .05), "5% left: " + plate.getDamageValue() + " of " + plate.getMaxDamage());
        h.assertTrue(!Burning.wear(old, .05) && old.getMaxDamage() - old.getDamageValue() == 2, "One worse off already is as it was");
        h.assertTrue(Burning.wear(paper, 0) && paper.getMaxDamage() - paper.getDamageValue() == 1, "It never breaks it");
        ItemStack eclipse = com.jayptucker.heroesevolved.helix.EclipseArmour.charged(com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_CUIRASS.get());
        int full = com.jayptucker.heroesevolved.helix.EclipseArmour.charge(eclipse);
        h.assertTrue(Burning.wear(eclipse, .05) && full > 0 && com.jayptucker.heroesevolved.helix.EclipseArmour.charge(eclipse) <= Math.ceil(full * .05), "Its Corona is nearly out: " + com.jayptucker.heroesevolved.helix.EclipseArmour.charge(eclipse) + " of " + full);
        ItemStack bread = new ItemStack(Items.BREAD);
        h.assertTrue(!Burning.wear(bread, .05), "Nothing to wear out");
        h.succeed();
    }

    /** What burns is the server's to set; a newcomer, who brings nothing from the old world, loses nothing. */
    @GameTest(template = "rewind_empty", batch = "newworld_burn2", timeoutTicks = 200)
    public static void theServerSetsWhatBurnsAndTheFallCanBeSkipped(GameTestHelper h) {
        clean(h);
        var config = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
        var server = h.getLevel().getServer();
        var fall = config.cutscenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.FALL);
        int share = config.newWorldAshPercent.get();
        try {
            // The fall's cutscene off: down at once where they would have landed, and burnt all the same.
            fall.set(false);
            ServerPlayer p = EndBattleGameTests.player(h, 12);
            p.getInventory().clearContent();
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            for (int i = 0; i < 10; i++) p.getInventory().setItem(i, new ItemStack(Items.IRON_INGOT, 2));
            config.newWorldAshPercent.set(80);
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
            Vec3 aim = NewWorld.ground(world(h), NewWorldData.get(server).crossed(p.getUUID()).landing());
            h.assertTrue(Landfall.struck(p) && NewWorld.is(p.level()) && p.position().distanceTo(aim) < 3, "On the ground at once: " + p.position() + " for " + aim);
            h.assertTrue(NewWorldData.get(server).crossed(p.getUUID()).landed(), "And down for good");
            h.assertTrue(worn(p) == 0 && p.getInventory().countItem(Items.IRON_INGOT) == 4 && p.getInventory().countItem(ModItems.ASH.get()) == 16,
                    "Burnt all the same, and 80% of the pack where the server says so: " + p.getInventory().countItem(Items.IRON_INGOT) + " iron, " + p.getInventory().countItem(ModItems.ASH.get()) + " ash");
            // Nothing burns where the server says so.
            config.newWorldAshPercent.set(0);
            config.newWorldBurnsArmor.set(false);
            ServerPlayer q = EndBattleGameTests.player(h, 12);
            q.getInventory().clearContent();
            q.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            q.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 9));
            h.assertTrue(Crossing.cross(q, "admin", GameType.SURVIVAL, false), "Another crosses");
            h.assertTrue(worn(q) == 1 && q.getInventory().countItem(Items.IRON_INGOT) == 9, "With everything they carried");
            // Newcomers bring nothing of the old world's: a server's starting kit is theirs to keep.
            config.newWorldAshPercent.set(share);
            config.newWorldBurnsArmor.set(true);
            ServerPlayer n = EndBattleGameTests.player(h, 1);
            n.getInventory().clearContent();
            n.getInventory().setItem(0, new ItemStack(Items.BREAD, 9));
            h.assertTrue(Crossing.newcomer(n), "A newcomer falls in");
            h.assertTrue(n.getInventory().countItem(Items.BREAD) == 9, "And keeps what they were given");
        } finally {
            fall.set(true);
            config.newWorldAshPercent.set(share);
            config.newWorldBurnsArmor.set(true);
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /**
     * The console sends somebody across once the land they come down on is there, and the server goes on meanwhile. Made as the button was
     * pressed, it stopped a server for 54 seconds, and all four on it were timed out (the Chapter One check, December 25, 2026).
     */
    @GameTest(template = "rewind_empty", batch = "newworld_sent", timeoutTicks = 1400)
    public static void theConsoleMakesTheLandBeforeItSendsAnybody(GameTestHelper h) {
        LoadedGround.giveItTime(h);
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        String said = NewWorldAdmin.cross(p);
        boolean waited = !NewWorld.crossed(p);
        BlockPos at = LandingAhead.spot(p.getUUID());
        h.assertTrue(waited == said.contains("as soon as"), "It says so if they have to wait: " + said);
        h.assertTrue(!waited || at == null || !LandingAhead.there(world(h), at), "And they only wait for land that isn't there");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(NewWorld.crossed(p), "They cross by themselves"))
                .thenExecute(() -> {
                    try {
                        h.assertTrue(NewWorld.is(p.level()) && Landfall.falling(p), "And are falling into the new world: " + p.position());
                        h.assertTrue(NewWorldAdmin.cross(p).contains("already crossed"), "Once is enough");
                        // Its Cancel: they were left where they hung, hundreds of blocks up, and fell to their deaths.
                        double up = p.getY();
                        Landfall.endAll();
                        double ground = NewWorld.ground(world(h), p.blockPosition()).y;
                        h.assertTrue(!Landfall.falling(p) && up > ground + 50 && Math.abs(p.getY() - ground) < 1, "Called off, the fall puts them on the ground: " + p.getY() + " over " + ground + ", from " + up);
                    } finally { Landfall.end(p); clean(h); EndBattleGameTests.clean(h); }
                })
                .thenSucceed();
    }

    /** Land somebody holds is there once it is made, not from the moment they hold it: whoever read a block of it before stopped the server. */
    @GameTest(template = "rewind_empty", batch = "newworld_there", timeoutTicks = 1200)
    public static void landIsThereOnlyOnceItIsMade(GameTestHelper h) {
        LoadedGround.giveItTime(h);
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(31_000, 0, 17_000);
        int x = at.getX() >> 4, z = at.getZ() >> 4;
        VillageTickets.hold(level, at, "test:there", VillageTickets.SPOT);
        h.assertTrue(!VillageTickets.there(level, x, z), "Held and not made");
        boolean[] early = {false};
        h.startSequence()
                .thenWaitUntil(() -> {
                    early[0] |= level.hasChunk(x, z) && !VillageTickets.there(level, x, z);
                    h.assertTrue(VillageTickets.there(level, at.offset(-16, 0, -16), at.offset(16, 0, 16)), "Then made");
                })
                .thenExecute(() -> {
                    com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("The game said it had land that wasn't made: {}", early[0]);
                    VillageTickets.release("test:there");
                })
                .thenSucceed();
    }

    /** The console's trips wait for the land they go to while the server goes on: put down on land that wasn't made, one player held everybody up until they were timed out. */
    @GameTest(template = "rewind_empty", batch = "newworld_land_first", timeoutTicks = 1200)
    public static void aTripWaitsForItsLand(GameTestHelper h) {
        LoadedGround.giveItTime(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(-29_000, 0, 23_000);
        int[] gone = {0};
        String said = LandFirst.go(p, level, at.offset(-40, 0, -40), at.offset(40, 0, 40), () -> { gone[0]++; return "There."; });
        h.assertTrue(gone[0] == 0 && LandFirst.waiting(p) && said.contains("as soon as the land there is made"), "Not before it is made: " + said);
        h.assertTrue(!LandFirst.made(level, java.util.List.of(at), 40), "Nor is a step told that it is");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(gone[0] == 1 && !LandFirst.waiting(p), "They go once it is"))
                .thenExecute(() -> {
                    h.assertTrue(VillageTickets.there(level, at.offset(-40, 0, -40), at.offset(40, 0, 40)), "All of it was made by then");
                    h.assertTrue(LandFirst.go(p, level, at, () -> "At once.").equals("At once.") && !LandFirst.waiting(p), "Where the land is made nobody waits");
                })
                .thenSucceed();
    }

    /** A piece of the End leaves a heap of End stone round a heart of Aerolite ore. */
    @GameTest(template = "rewind_empty", batch = "newworld_piece", timeoutTicks = 200)
    public static void aPieceOfTheEndLeavesAeroliteOre(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Vec3 land = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5)));
        Meteors.endChunk(level, land, 20);
        h.startSequence()
                .thenWaitUntil(() -> {
                    int ore = count(level, land, ModBlocks.AEROLITE_ORE.get()), stone = count(level, land, Blocks.END_STONE);
                    h.assertTrue(ore >= NewWorldGeometry.ORES_LEAST && ore <= NewWorldGeometry.ORES_MOST && stone >= 20,
                            "A heap of End stone (" + stone + ") round Aerolite ore (" + ore + ")");
                })
                .thenSucceed();
    }

    private static int count(ServerLevel level, Vec3 at, Block block) {
        int n = 0;
        BlockPos c = BlockPos.containing(at);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-6, -5, -6), c.offset(6, 5, 6))) if (level.getBlockState(q).is(block)) n++;
        return n;
    }

    /** Once the End is won, someone joining for the first time falls into the new world with no power. */
    @GameTest(template = "rewind_empty", batch = "newworld_newcomer", timeoutTicks = 200)
    public static void newcomersFallInOnceTheEndIsWon(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        EndData end = EndData.get(server);
        boolean was = end.completed;
        try {
            end.completed = false;
            ServerPlayer early = EndBattleGameTests.player(h, 1);
            NewWorld.join(new PlayerEvent.PlayerLoggedInEvent(early));
            h.assertTrue(!NewWorld.crossed(early), "Before the End is won, newcomers start in the old world");
            end.completed = true;
            ServerPlayer p = EndBattleGameTests.player(h, 1);
            NewWorld.join(new PlayerEvent.PlayerLoggedInEvent(p));
            h.assertTrue(NewWorld.crossed(p) && NewWorld.is(p.level()) && Landfall.falling(p), "After, they fall into the new world");
            h.assertTrue("newcomer".equals(NewWorldData.get(server).crossed(p.getUUID()).how()), "As a newcomer");
            h.assertTrue(p.getData(ModDataAttachments.BUNKER_AWOKEN), "The old world's waking in the bunker never starts for them");
            h.assertTrue(p.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().isEmpty(), "With no power");
        } finally {
            end.completed = was;
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /**
     * Helixite, which nothing brings down from the sky there (events/WorldEvent), is in the ground: sixteen chunks of
     * real land hold it, all of it deep.
     */
    @GameTest(template = "rewind_empty", batch = "newworld_helixite", timeoutTicks = 600)
    public static void helixiteLiesUnderTheNewWorld(GameTestHelper h) {
        ServerLevel world = world(h);
        int ore = 0, chunks = 0, holding = 0, highest = Integer.MIN_VALUE;
        for (int cx = 900; cx < 904; cx++)
            for (int cz = 900; cz < 904; cz++) {
                var chunk = world.getChunk(cx, cz);
                int here = 0;
                for (BlockPos p : BlockPos.betweenClosed(cx * 16, world.getMinBuildHeight(), cz * 16, cx * 16 + 15, 64, cz * 16 + 15)) {
                    var s = chunk.getBlockState(p);
                    if (s.is(ModBlocks.HELIXITE_ORE.get()) || s.is(ModBlocks.DEEPSLATE_HELIXITE_ORE.get())) { here++; highest = Math.max(highest, p.getY()); }
                }
                ore += here;
                chunks++;
                if (here > 0) holding++;
            }
        com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("HELIXITE new world: {} ore in {} chunks, {} of them holding some, highest Y {}", ore, chunks, holding, highest);
        h.assertTrue(holding >= chunks / 2, "At least every other chunk holds Helixite: " + holding + " of " + chunks + " (" + ore + " ore)");
        h.assertTrue(highest <= 4, "All of it deep underground: highest at Y " + highest);
        h.succeed();
    }

    /** Held by the hole, once their films are over, they cross into the new world in the game mode they had. */
    @GameTest(template = "rewind_empty", batch = "newworld_held", timeoutTicks = 200)
    public static void theHeldCrossWhenTheirFilmsAreOver(GameTestHelper h) {
        clean(h);
        BlackHole.reset(h.getLevel().getServer());
        var server = h.getLevel().getServer();
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 12);
            BlackHole.take(p, "admin", false);
            h.assertTrue(BlackHole.held(p) && p.isSpectator(), "Held");
            BlackHole.tick(server);
            h.assertTrue(BlackHole.held(p), "Held while their films play");
            // What they stood on last, a long way from anything that is made here: asked for in the new world, it stopped the server for a minute.
            p.mainSupportingBlockPos = Optional.of(new BlockPos(20000, 64, 20000));
            BlackHole.ready(p);
            BlackHole.tick(server);
            BlockPos landing = LandingAhead.spot(p.getUUID());
            if (BlackHole.held(p)) {
                h.assertTrue(landing != null && !LandingAhead.there(world(h), landing), "Their films over, only land that isn't made yet keeps them");
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) world(h).getChunk((landing.getX() >> 4) + x, (landing.getZ() >> 4) + z);
                BlackHole.tick(server);
            }
            h.assertTrue(!BlackHole.held(p) && NewWorld.crossed(p) && NewWorld.is(p.level()), "Their films over, they cross");
            h.assertTrue(p.mainSupportingBlockPos.isEmpty(), "And stand on nothing in it yet");
            h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && Landfall.falling(p), "Falling, in the mode they had");
            h.assertTrue("admin".equals(NewWorldData.get(server).crossed(p.getUUID()).how()), "The record says how they went in");
        } finally {
            BlackHole.reset(server);
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }
}
