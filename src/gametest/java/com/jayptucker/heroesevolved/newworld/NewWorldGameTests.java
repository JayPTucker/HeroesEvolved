package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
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

    /** They strike like a falling star, untouched by it, and lie in the crater coming round; the record marks them down. */
    @GameTest(template = "rewind_empty", batch = "newworld_strike", timeoutTicks = 420)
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
                // Still down, and still untouchable, while they come round; then up.
                .thenExecuteAfter(NewWorldGeometry.SAFE_AFTER - 30, () -> {
                    p.invulnerableTime = 0;
                    h.assertTrue(Landfall.down(p) && !p.hurt(p.damageSources().fall(), 6), "Nothing hurts them lying there");
                })
                .thenWaitUntil(() -> h.assertTrue(!Landfall.down(p) && p.getForcedPose() == null, "On their feet once they come round"))
                .thenExecute(() -> h.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Still slowed a while after"))
                .thenExecute(() -> { clean(h); EndBattleGameTests.clean(h); })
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
            BlackHole.ready(p);
            BlackHole.tick(server);
            h.assertTrue(!BlackHole.held(p) && NewWorld.crossed(p) && NewWorld.is(p.level()), "Their films over, they cross");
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
