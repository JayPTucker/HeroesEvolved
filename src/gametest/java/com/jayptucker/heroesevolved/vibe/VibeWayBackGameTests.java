package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.FrequencyChoicePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Way Back (Where You Fell on the Breach wheel, from Power Level 10) and the marker a tapped Breach leaves: a breach
 * to the place the viber last died, in this world or another, opening on the nearest safe ground, and refused (for
 * free) with no death, a sealed or lost world, the border, protected ground, or standing on the spot already.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VibeWayBackGameTests {
    /** A viber at (5, 2, 2) facing +Z that can really be moved through a breach in this world. */
    private static ServerPlayer viber(GameTestHelper h, int powerLevel) {
        ServerPlayer player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "vibe-way-back")) {
            @Override public boolean teleportTo(ServerLevel world, double x, double y, double z,
                                                Set<RelativeMovement> relative, float yaw, float pitch) {
                if (world != serverLevel()) return false;
                absMoveTo(x, y, z, yaw, pitch);
                return true;
            }
        };
        try {
            Connection connection = player.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        equip(player, powerLevel);
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 2))));
        player.setYRot(0);
        player.setXRot(0);
        player.setOnGround(true);
        h.getLevel().addNewPlayer(player);
        return player;
    }

    private static void equip(ServerPlayer player, int powerLevel) {
        player.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.VIBE_ID).unlock(ModAbilities.VIBE_ID));
        PlayerProgressionService.setPowerLevel(player, powerLevel);
        PlayerEnergyService.restore(player, 999);
        player.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.VIBE_ID.toString(),
                new SkillTreeData.Build(15, Set.of(), Map.of(), 0)));
    }

    private static void fell(ServerPlayer player, ResourceKey<Level> world, BlockPos where) {
        player.setLastDeathLocation(Optional.of(GlobalPos.of(world, where)));
    }

    private static void clean(ServerPlayer player) {
        VibeBreaches.unmark(player, false);
        VibeService.forget(player);
        VibeBreaches.close(player);
        if (player.serverLevel().getPlayerByUUID(player.getUUID()) != null)
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    private static void guarded(ServerPlayer player, Runnable check) {
        try {
            check.run();
        } catch (RuntimeException | AssertionError failure) {
            clean(player);
            throw failure;
        }
    }

    private static void done(GameTestHelper h, ServerPlayer player, Runnable check) {
        try {
            check.run();
            h.succeed();
        } finally {
            clean(player);
        }
    }

    /** A plain tap of the Breach key: down and straight back up. */
    private static void tap(GameTestHelper h, ServerPlayer player) {
        h.assertTrue(AbilityUseService.activateAssignedAction(player, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS,
                "The Breach key goes down");
        VibeBreaches.letGo(player);
    }

    /** Breach held long enough to fire, toward whatever it would open to now. */
    private static void hold(GameTestHelper h, ServerPlayer player) {
        h.assertTrue(AbilityUseService.activateAssignedAction(player, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS,
                "The Breach key goes down");
        VibeBreaches.holdNow(player);
    }

    // --- The Way Back ---

    @GameTest(template = "rewind_empty", batch = "vibe.wayback")
    public static void theWayBackOpensWhereYouFellAndCarriesYouThere(GameTestHelper h) {
        ServerPlayer p = viber(h, 15);
        Vec3 start = p.position();
        BlockPos fell = h.absolutePos(new BlockPos(2, 2, 8));
        Vec3 spot = Vec3.atBottomCenterOf(fell);
        double[] stamina = new double[1];
        fell(p, h.getLevel().dimension(), fell);
        VibeBreaches.hurry(p);
        h.runAfterDelay(90, () -> clean(p));
        h.startSequence()
                .thenExecute(() -> guarded(p, () -> {
                    h.assertTrue(WayBack.unlocked(p) && WayBack.refusal(p) == null,
                            "At Power Level 10 and up, a death in this world, away from here, can be gone back to");
                    stamina[0] = PlayerEnergyService.getStamina(p);
                    h.assertTrue(VibeBreaches.pickAndHold(p, VibeFrequencies.DEATH),
                            "Picking Where You Fell and holding Breach begins the way back");
                    h.assertTrue(VibeFrequencies.last(p) == VibeFrequencies.DEATH, "The pick is remembered");
                }))
                .thenWaitUntil(() -> h.assertTrue(VibeBreaches.isOpen(p), "The way back opens once the place is ready"))
                .thenExecute(() -> guarded(p, () -> {
                    h.assertTrue(VibeBreaches.kind(p) == VibeBreaches.Kind.WAY_BACK && VibeBreaches.lifetime(p) == WayBack.LIFETIME,
                            "It is a way back, held open for thirty seconds");
                    h.assertTrue(PlayerEnergyService.getStamina(p) < stamina[0], "It pays Breach's cost");
                    var exit = VibeBreaches.exitOf(p);
                    h.assertTrue(exit.level() == h.getLevel() && exit.feet().distanceToSqr(spot) < 1,
                            "The far mouth stands on the spot where the viber fell: " + exit.feet() + " vs " + spot);
                }))
                .thenWaitUntil(() -> h.assertTrue(VibeBreaches.view(p, 0) != null, "Both mouths are open"))
                .thenExecute(() -> p.setPos(start.add(0, 0, 2.35)))
                .thenExecuteAfter(3, () -> done(h, p, () -> h.assertTrue(p.position().distanceToSqr(spot) < 9,
                        "Walking into the near mouth comes out where the viber fell: " + p.position() + " vs " + spot)));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.wayback_world", timeoutTicks = 200)
    public static void theWayBackReachesAnotherWorldWithoutWorldFrequency(GameTestHelper h) {
        ServerLevel origin = h.getLevel();
        ServerLevel nether = origin.getServer().getLevel(Level.NETHER);
        h.assertTrue(nether != null, "Test requires a Nether");
        BlockPos fell = new BlockPos(-56, 100, 56);
        Vec3 spot = Vec3.atBottomCenterOf(fell);
        ChunkPos chunk = new ChunkPos(fell);
        boolean wasForced = nether.getForcedChunks().contains(chunk.toLong());
        nether.setChunkForced(chunk.x, chunk.z, true);
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) nether.getChunk(chunk.x + x, chunk.z + z);
        // A pocket of air on stone in the Nether's rock: where the viber died.
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 4; z++) {
                nether.setBlockAndUpdate(fell.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) nether.setBlockAndUpdate(fell.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }

        var profile = new GameProfile(UUID.randomUUID(), "vibe-way-back-world");
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        var player = new ServerPlayer(origin.getServer(), origin, profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(player.getServer(), connection, player,
                CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) { }
        };
        // No World Frequency: the way back crosses worlds on its own.
        equip(player, 15);
        Vec3 start = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 2)));
        player.moveTo(start.x, start.y, start.z, 0, 0);
        player.setOnGround(true);
        origin.addNewPlayer(player);
        fell(player, Level.NETHER, fell);
        VibeBreaches.hurry(player);
        boolean[] cleaned = new boolean[1];
        Runnable cleanup = () -> {
            if (cleaned[0]) return;
            cleaned[0] = true;
            VibeService.forget(player);
            VibeBreaches.close(player);
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            channel.close();
            if (!wasForced) nether.setChunkForced(chunk.x, chunk.z, false);
        };
        h.runAfterDelay(190, cleanup);
        Consumer<Runnable> step = check -> {
            try {
                check.run();
            } catch (RuntimeException | AssertionError failure) {
                cleanup.run();
                throw failure;
            }
        };
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(nether.isPositionEntityTicking(fell), "The Nether fixture is ticking"))
                .thenExecute(() -> step.accept(() -> {
                    h.assertTrue(WayBack.refusal(player) == null
                                    && "other_world".equals(VibeFrequencies.refusal(player, WayBack.frequency(player))),
                            "A frequency in the Nether needs World Frequency; the way back there doesn't");
                    h.assertTrue(VibeBreaches.pickAndHold(player, VibeFrequencies.DEATH), "Holding Breach begins the way back");
                }))
                .thenWaitUntil(() -> h.assertTrue(VibeBreaches.isOpen(player) && VibeBreaches.view(player, 0) != null,
                        "Both mouths are open"))
                .thenExecute(() -> step.accept(() -> {
                    var exit = VibeBreaches.exitOf(player);
                    h.assertTrue(exit.level() == nether && exit.feet().distanceToSqr(spot) < 1,
                            "The far mouth opens in the Nether, where the viber fell: " + exit.feet());
                    player.setPos(start.add(0, 0, 2.3));
                }))
                .thenExecuteAfter(3, () -> {
                    try {
                        h.assertTrue(player.serverLevel() == nether && player.position().distanceToSqr(spot) < 9,
                                "Walking in crosses into the Nether beside where the viber fell: "
                                        + player.serverLevel().dimension().location() + " " + player.position());
                        h.succeed();
                    } finally {
                        cleanup.run();
                    }
                });
    }

    @GameTest(template = "rewind_empty", batch = "vibe.wayback", skyAccess = true)
    public static void anUnsafeDeathSpotOpensOnTheNearestSafeGround(GameTestHelper h) {
        ServerPlayer p = viber(h, 15);
        ServerLevel level = h.getLevel();
        int floor = h.absolutePos(new BlockPos(0, 2, 0)).getY();
        done(h, p, () -> {
            // Died in the air (a long fall that ended elsewhere): the floor below, the nearest ground there is.
            BlockPos air = h.absolutePos(new BlockPos(6, 5, 6));
            fell(p, level.dimension(), air);
            var exit = WayBack.exit(p, level, WayBack.frequency(p));
            h.assertTrue(exit != null && Math.abs(exit.feet().y - floor) < .01
                            && exit.feet().subtract(Vec3.atBottomCenterOf(air)).horizontalDistanceSqr() < 9,
                    "A death in mid-air opens on the floor below it: " + (exit == null ? null : exit.feet()));

            // Died in the void, below the world: the search starts from the lowest height there is.
            BlockPos underWorld = new BlockPos(air.getX(), level.getMinBuildHeight() - 40, air.getZ());
            fell(p, level.dimension(), underWorld);
            exit = WayBack.exit(p, level, WayBack.frequency(p));
            h.assertTrue(exit != null && exit.feet().y > level.getMinBuildHeight()
                            && BreachGround.standable(level, BlockPos.containing(exit.feet())),
                    "A death in the void still opens on solid ground: " + (exit == null ? null : exit.feet()));

            // Died in lava: a pool where the floor was.
            for (int x = 7; x <= 9; x++)
                for (int z = 8; z <= 10; z++) {
                    h.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
                    h.setBlock(new BlockPos(x, 2, z), Blocks.LAVA);
                }
            BlockPos lava = h.absolutePos(new BlockPos(8, 2, 9));
            fell(p, level.dimension(), lava);
            exit = WayBack.exit(p, level, WayBack.frequency(p));
            h.assertTrue(exit != null, "Some safe ground near the lava is found");
            check(h, p, exit, lava, "the lava");

            // Died inside blocks (suffocated in a wall): a cube of stone round the spot.
            for (int x = 2; x <= 4; x++)
                for (int y = 2; y <= 4; y++)
                    for (int z = 8; z <= 10; z++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            BlockPos wall = h.absolutePos(new BlockPos(3, 3, 9));
            fell(p, level.dimension(), wall);
            exit = WayBack.exit(p, level, WayBack.frequency(p));
            h.assertTrue(exit != null, "Some open ground beside the stone is found");
            check(h, p, exit, wall, "the stone");

        });
    }

    /** The exit is on dry, solid, open ground near where the viber fell, and passes the breach exit test. */
    private static void check(GameTestHelper h, ServerPlayer p, VibeBreaches.Mouth exit, BlockPos died, String what) {
        ServerLevel level = exit.level();
        BlockPos feet = BlockPos.containing(exit.feet());
        h.assertTrue(BreachGround.standable(level, feet), "The exit stands on safe ground beside " + what + ": " + feet);
        h.assertTrue(level.getFluidState(feet).isEmpty() && level.getFluidState(feet.below()).isEmpty()
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty(), "never in it: " + feet);
        h.assertTrue(VibeBreaches.exitFits(p, exit), "and it passes the exit test every breach does");
        Vec3 arrival = exit.arrival(p, 1);
        h.assertTrue(level.getFluidState(BlockPos.containing(arrival)).isEmpty(), "The landing beyond it is dry too: " + arrival);
        h.assertTrue(exit.feet().distanceToSqr(Vec3.atBottomCenterOf(died)) < 25, "It is near where the viber fell: " + feet);
    }

    @GameTest(template = "rewind_empty", batch = "vibe.wayback")
    public static void withNoDeathOrBelowLevelTenThereIsNoWayBack(GameTestHelper h) {
        ServerPlayer p = viber(h, 15);
        done(h, p, () -> {
            double stamina = PlayerEnergyService.getStamina(p);
            h.assertTrue("way_back.none".equals(WayBack.refusal(p)), "A viber who hasn't died has no death to go back to");
            h.assertFalse(VibeBreaches.pickAndHold(p, VibeFrequencies.DEATH), "so Where You Fell can't be picked");
            h.assertTrue(!VibeBreaches.isOpen(p) && PlayerEnergyService.getStamina(p) == stamina
                    && VibeFrequencies.last(p) != VibeFrequencies.DEATH, "Nothing opens, nothing is paid, nothing is picked");

            fell(p, h.getLevel().dimension(), h.absolutePos(new BlockPos(2, 2, 8)));
            PlayerProgressionService.setPowerLevel(p, WayBack.LEVEL - 1);
            double lower = PlayerEnergyService.getStamina(p);
            h.assertTrue(!WayBack.unlocked(p) && "slot_locked".equals(WayBack.refusal(p)),
                    "Below Power Level 10 the way back is locked");
            h.assertFalse(VibeBreaches.pickAndHold(p, VibeFrequencies.DEATH), "and can't be picked");
            h.assertTrue(!VibeBreaches.isOpen(p) && PlayerEnergyService.getStamina(p) == lower, "and costs nothing");
        });
    }

    @GameTest(template = "rewind_empty", batch = "vibe.wayback")
    public static void sealedLostAndFarWorldsAndTheSpotItselfAreRefusedForFree(GameTestHelper h) {
        ServerPlayer p = viber(h, 15);
        done(h, p, () -> {
            double stamina = PlayerEnergyService.getStamina(p);
            ResourceKey<Level> collection = ResourceKey.create(Registries.DIMENSION,
                    ResourceLocation.fromNamespaceAndPath("heroesevolved", "the_collection"));
            if (p.server.getLevel(collection) != null) {
                fell(p, collection, new BlockPos(0, 64, 0));
                h.assertTrue("way_back.sealed".equals(WayBack.refusal(p)), "A story world is sealed: no breach reaches it");
                h.assertFalse(VibeBreaches.pickAndHold(p, VibeFrequencies.DEATH), "so the way back doesn't open there");
            }
            fell(p, ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("minecraft", "nowhere")),
                    BlockPos.ZERO);
            h.assertTrue("way_back.lost".equals(WayBack.refusal(p)), "A world that no longer exists is lost");
            fell(p, h.getLevel().dimension(), new BlockPos(31_000_000, 64, 0));
            h.assertTrue("way_back.border".equals(WayBack.refusal(p)), "A death past the world border is out of reach");
            h.assertFalse(VibeBreaches.pickAndHold(p, VibeFrequencies.DEATH), "and doesn't open");
            fell(p, h.getLevel().dimension(), p.blockPosition());
            h.assertTrue("way_back.here".equals(WayBack.refusal(p)), "Standing on the spot already, there is nowhere to go");
            h.assertTrue(!VibeBreaches.isOpen(p) && PlayerEnergyService.getStamina(p) == stamina, "None of it costs anything");
        });
    }

    @GameTest(template = "rewind_empty", batch = "vibe.wayback")
    public static void groundYouMayNotBuildOnIsRefusedWithoutABreakEvent(GameTestHelper h) {
        ServerPlayer p = viber(h, 15);
        int[] breaks = new int[1];
        Consumer<BlockEvent.BreakEvent> count = event -> { if (event.getPlayer() == p) breaks[0]++; };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, BlockEvent.BreakEvent.class, count);
        BlockPos spot = h.absolutePos(new BlockPos(2, 2, 8));
        try {
            done(h, p, () -> {
                fell(p, h.getLevel().dimension(), spot);
                var exit = WayBack.exit(p, h.getLevel(), WayBack.frequency(p));
                h.assertTrue(exit != null && !WayBack.protectedAt(p, exit), "Where the viber may build, the ground is open to them");
                p.setGameMode(GameType.ADVENTURE);
                h.assertTrue(WayBack.protectedAt(p, exit), "In adventure play the same ground is closed to them");
                double stamina = PlayerEnergyService.getStamina(p);
                VibeBreaches.hurry(p);
                h.assertFalse(VibeBreaches.pickAndHold(p, VibeFrequencies.DEATH) && VibeBreaches.isOpen(p),
                        "Where the viber may not build, the way back stays shut");
                h.assertTrue(!VibeBreaches.isOpen(p) && PlayerEnergyService.getStamina(p) == stamina, "and costs nothing");
                h.assertTrue(breaks[0] == 0, "Asking never posts a block-break event: " + breaks[0]);
                h.assertTrue(!h.getLevel().getBlockState(spot.below()).isAir(), "The ground is untouched");
                p.setGameMode(GameType.SURVIVAL);
            });
        } finally {
            NeoForge.EVENT_BUS.unregister(count);
        }
    }

    @GameTest(template = "rewind_empty", batch = "vibe.wayback")
    public static void theAdminCommandSetsReportsAndClearsALastDeath(GameTestHelper h) {
        ServerPlayer p = viber(h, 15);
        done(h, p, () -> {
            var source = p.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            BlockPos spot = h.absolutePos(new BlockPos(2, 2, 8));
            var commands = p.server.getCommands();
            commands.performPrefixedCommand(source, "heroesevolved vibe wayback death "
                    + spot.getX() + " " + spot.getY() + " " + spot.getZ());
            var death = p.getLastDeathLocation();
            h.assertTrue(death.isPresent() && death.get().pos().equals(spot) && death.get().dimension() == h.getLevel().dimension(),
                    "/heroesevolved vibe wayback death sets the player's last death in this world: " + death);
            h.assertTrue(commands.getDispatcher().parse("heroesevolved vibe wayback status", source).getExceptions().isEmpty()
                    && commands.getDispatcher().parse("heroesevolved vibe wayback open", source).getExceptions().isEmpty(),
                    "status and open are commands under /heroesevolved");
            commands.performPrefixedCommand(source, "heroesevolved vibe wayback forget");
            h.assertTrue(p.getLastDeathLocation().isEmpty(), "and forget clears it");
        });
    }

    // --- The marker a tap leaves ---

    @GameTest(template = "rewind_empty", batch = "vibe.marker")
    public static void aTapMarksWhereYouLookAndAHoldOpensToIt(GameTestHelper h) {
        ServerPlayer p = viber(h, 15);
        p.setXRot(13);
        double[] paid = new double[1];
        h.startSequence().thenExecute(() -> guarded(p, () -> {
            double stamina = PlayerEnergyService.getStamina(p);
            paid[0] = stamina;
            tap(h, p);
            Vec3 marker = VibeBreaches.markerAt(p);
            h.assertTrue(marker != null && !VibeBreaches.isOpen(p) && PlayerEnergyService.getStamina(p) == stamina,
                    "A tap sets a marker where the viber looks, for free");
            h.assertTrue(marker.distanceToSqr(p.position()) > 16, "out where they look: " + marker);
            tap(h, p);
            h.assertTrue(VibeBreaches.markerAt(p) != null && !VibeBreaches.isOpen(p), "A second tap just sets it again");
            marker = VibeBreaches.markerAt(p);
            p.setYRot(90);
            p.setXRot(0);
            VibeBreaches.hurry(p);
            hold(h, p);
            h.assertTrue(VibeBreaches.isOpen(p) && VibeBreaches.toMarker(p)
                            && VibeBreaches.exitOf(p).feet().distanceToSqr(marker) < .01,
                    "Held, the breach opens to the marker, wherever the viber now looks");
            h.assertTrue(VibeBreaches.marked(p), "The outline stays while the breach tears open toward it");
        })).thenWaitUntil(() -> h.assertFalse(VibeBreaches.marked(p), "Opening uses the marker up"))
                .thenExecute(() -> done(h, p, () -> h.assertTrue(VibeBreaches.isOpen(p) && VibeBreaches.toMarker(p)
                        && PlayerEnergyService.getStamina(p) < paid[0], "The breach is open, and paid for")));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.marker", timeoutTicks = 360)
    public static void aMarkerFadesAfterFifteenSecondsAndAWheelPickReplacesIt(GameTestHelper h) {
        ServerPlayer p = viber(h, 15);
        p.setXRot(13);
        guarded(p, () -> {
            h.assertTrue(VibeGeometry.MARKER_TICKS == 300, "A marker lasts fifteen seconds");
            tap(h, p);
            h.assertTrue(VibeBreaches.marked(p), "A tap marks");
        });
        h.runAfterDelay(VibeGeometry.MARKER_TICKS - 5, () -> guarded(p, () ->
                h.assertTrue(VibeBreaches.marked(p), "The marker is still there just before fifteen seconds")));
        h.runAfterDelay(VibeGeometry.MARKER_TICKS + 2, () -> done(h, p, () -> {
            h.assertFalse(VibeBreaches.marked(p), "and gone just after");
            Vec3 home = p.position();
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 8))));
            h.assertTrue(VibeFrequencies.mark(p, 0), "A frequency tunes");
            p.setPos(home);
            tap(h, p);
            h.assertTrue(VibeBreaches.marked(p), "A new tap marks again");
            h.assertTrue(VibeFrequencies.choose(p, FrequencyChoicePayload.SELECT, 0, "") && !VibeBreaches.marked(p)
                    && !VibeBreaches.isOpen(p), "A wheel pick replaces the marker and opens nothing yet");
            VibeBreaches.hurry(p);
            hold(h, p);
            h.assertTrue(VibeBreaches.kind(p) == VibeBreaches.Kind.FREQUENCY && !VibeBreaches.toMarker(p),
                    "Held, it opens to the pick");
        }));
    }
}
