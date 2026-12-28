package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.item.ShipsCompassItem;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.time.FixedInTime;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.dungeon.FreighterGeometry.*;

/**
 * The Halcyon Drift (docs/relics-and-dungeons.md): that she can't be broken into by hand, blast, piston, water, power or
 * teleport, that her rooms open in order, what each asks, what an Endborn does and what pins it, the Navigator's rules,
 * and what comes out of her. She is stood in the test's flat Overworld far from every other test; each test has a batch of
 * its own, because a dungeon stands once in a world.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FreighterGameTests {
    private FreighterGameTests() {}
    private static final BlockPos ORIGIN = new BlockPos(4000, 60, 4000);
    private static final List<ServerPlayer> LIVE = new ArrayList<>();

    // ------------------------------------------------------------------ setting her up

    private static ServerLevel level(GameTestHelper h) { return h.getLevel().getServer().overworld(); }
    private static void hold(ServerLevel level, boolean on) {
        for (int x = ORIGIN.getX() - 16 >> 4; x <= ORIGIN.getX() + LENGTH + 8 >> 4; x++)
            for (int z = ORIGIN.getZ() - 16 >> 4; z <= ORIGIN.getZ() + WIDTH + 16 >> 4; z++) { level.setChunkForced(x, z, on); if (on) level.getChunk(x, z); }
    }
    /** The ship in the test's flat Overworld, asleep (for the story's tests too, {@code reborn/ShipGameTests}). */
    public static Run stand(GameTestHelper h) {
        clean(h);
        hold(level(h), true);
        return Dungeons.build(level(h), Dungeons.ALL.getFirst(), ORIGIN);
    }
    public static void clean(GameTestHelper h) {
        for (ServerPlayer p : LIVE) { p.discard(); if (p.connection.getConnection().channel() != null) p.connection.getConnection().channel().close(); }
        LIVE.clear();
        var server = h.getLevel().getServer();
        Dungeons.remove(server, Freighter.NAME);
        // (What the Navigator let go of lies where the next test's ship will stand.)
        for (var e : java.util.stream.StreamSupport.stream(level(h).getAllEntities().spliterator(), false).toList())
            if (e instanceof ItemEntity i && i.getItem().is(ModItems.SHIPS_COMPASS.get())) i.discard();
        Relics.reset(server, Relics.Relic.SHIPS_COMPASS);
        server.overworld().getDataStorage().set(DungeonData.NAME, new DungeonData());
        hold(level(h), false);
    }
    private static void done(GameTestHelper h) { clean(h); h.succeed(); }
    /** Runs {@code step} {@code after} ticks from now, cleaning up if it fails. */
    private static void then(GameTestHelper h, int after, Runnable step) {
        h.runAfterDelay(after, () -> { try { step.run(); } catch (Throwable t) { clean(h); throw t; } });
    }
    private static void tryNow(GameTestHelper h, Runnable step) { try { step.run(); } catch (Throwable t) { clean(h); throw t; } }

    public static ServerPlayer player(ServerLevel level, Vec3 at, ResourceLocation power) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "Deckhand");
        ServerPlayer p = new FakePlayer(level, profile) { @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s) { return false; }
            // (Nor may a fake one ever hurt a player. With PvP off nobody may, as ever.)
            @Override public boolean canHarmPlayer(Player other) { return true; }
            // A fake player's connection moves nobody.
            @Override public void teleportTo(ServerLevel to, double x, double y, double z, float yaw, float pitch) { moveTo(x, y, z, yaw, pitch); } };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); grace.setAccessible(true); grace.setInt(p, 0);
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true); channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(power));
        PlayerProgressionService.setPowerLevel(p, 10);
        p.setPos(at);
        level.addNewPlayer(p);
        p.hasChangedDimension();
        LIVE.add(p);
        return p;
    }
    private static ServerPlayer player(Run run, double x, double y, double z) { return player(run.level, run.world(x, y, z), ModAbilities.PYROKINESIS_ID); }
    /** Every room before {@code room} won, its gates up. */
    public static void skipTo(Run run, int room) {
        run.site.open = room;
        for (int i = 0; i < room; i++) {
            for (var g : run.plan.gates(i)) Sealed.working(() -> { for (BlockPos p : BlockPos.betweenClosed(run.world(g.minX(), g.minY(), g.minZ()), run.world(g.maxX(), g.maxY(), g.maxZ()))) run.level.setBlock(p, Blocks.AIR.defaultBlockState(), 2); });
        }
    }

    // ------------------------------------------------------------------ the ship and her numbers

    /** The blueprint is drawn to the numbers the fights read: rooms that are air, passages that are shut, marks where they should be. */
    @GameTest(template = "rewind_empty", batch = "dungeon_plan", timeoutTicks = 100)
    public static void theShipIsDrawnToTheNumbersTheFightsRead(GameTestHelper h) {
        Blueprint blue = Blueprint.load("the_freighter");
        h.assertTrue(blue.width() == LENGTH && blue.depth() == WIDTH, "Her size: " + blue.width() + " by " + blue.depth());
        Dungeon plan = Dungeons.ALL.getFirst();
        for (int i = 0; i < ROOMS.size(); i++) {
            var room = ROOMS.get(i);
            for (var box : List.of(room.inside(), room.gate())) for (int x = box.minX(); x <= box.maxX(); x++) for (int y = box.minY(); y <= box.maxY(); y++) for (int z = box.minZ(); z <= box.maxZ(); z++)
                h.assertTrue(blue.draws(x, y, z), "Every cell of the " + room.id() + " is sealed: " + x + " " + y + " " + z);
        }
        for (var side : SIDES) {
            var boxes = new ArrayList<>(side.inside());
            boxes.add(side.hatch());
            for (var box : boxes) for (int x = box.minX(); x <= box.maxX(); x++) for (int y = box.minY(); y <= box.maxY(); y++) for (int z = box.minZ(); z <= box.maxZ(); z++) {
                h.assertTrue(blue.draws(x, y, z), "Every cell of the " + side.id() + " is sealed: " + x + " " + y + " " + z);
                h.assertTrue(box != side.hatch() || blue.state(x, y, z).isAir(), "Its hatch is drawn open, for the ship to shut: " + x + " " + y + " " + z);
            }
        }
        Object[][] marks = {{"breaker:0", HOLD, 1}, {"breaker:1", HOLD, 1}, {"breaker:2", HOLD, 1}, {"spawn:hold", HOLD, 3}, {"machine:hold", HOLD, 1}, {"lurk", CREW, 3}, {"lurk:gifted", CREW, 1},
                {"spawn:hauler", ENGINE, 2}, {"spawn:gifted", ENGINE, 1}, {"machine:engine", ENGINE, 1}, {"spawn:navigator", AFTER, 1}, {"chest:log", FOREPEAK, 1}, {"chest:mess", CREW, 1}, {"chest:ore", LOCKER, 1}};
        for (Object[] m : marks) {
            var at = blue.markerOffsets((String) m[0]);
            h.assertTrue(at.size() >= (int) m[2], "Marked " + m[0] + ": " + at.size());
            for (BlockPos o : at) {
                if (((String) m[0]).startsWith("machine")) continue;
                int room = plan.room(o.getX() + blue.anchorX, o.getY() + blue.anchorY, o.getZ() + blue.anchorZ);
                h.assertTrue(room == (int) m[1], m[0] + " is in room " + m[1] + ", not " + room);
            }
        }
        // The machinery stands behind the plating: near enough to its room for a field set down in it to reach.
        for (Object[] m : new Object[][]{{"machine:hold", HOLD}, {"machine:engine", ENGINE}}) for (BlockPos o : blue.markerOffsets((String) m[0]))
            h.assertTrue(ROOMS.get((int) m[1]).inside().inflatedBy(3).isInside(o.offset(blue.anchorX, blue.anchorY, blue.anchorZ)), m[0] + " is beside its room");
        for (int i = 0; i < 360; i++) {
            double a = Math.toRadians(i);
            double off = Math.abs(Math.IEEEremainder(a - angle(point(Math.cos(a), Math.sin(a))), Math.PI * 2));
            h.assertTrue(off <= Math.PI / POINTS + 1e-6, "Each spot belongs to the point drawn over it");
        }
        h.assertTrue(needleLeft(0) > 12 && needleLeft(NORTH_SETTLES) == 0, "The needle spins, then stops on its point");
        h.succeed();
    }

    /** With every gate shut there is no way to walk, climb, fly or crawl from outside or from the bow into any room behind the first. */
    @GameTest(template = "rewind_empty", batch = "dungeon_hull", timeoutTicks = 200)
    public static void herHullHasNoHoleInIt(GameTestHelper h) {
        Run run = stand(h);
        tryNow(h, () -> {
            for (int from = -1; from < ROOMS.size(); from++) {
                // From outside (-1), and from the inside of every room with its own gate shut: never into another.
                BlockPos start = from < 0 ? new BlockPos(-4, FLOOR + 1, MIDDLE) : new BlockPos(ROOMS.get(from).inside().getCenter().getX(), 5, MIDDLE);
                Set<BlockPos> seen = new HashSet<>();
                ArrayDeque<BlockPos> open = new ArrayDeque<>();
                open.add(start); seen.add(start);
                while (!open.isEmpty()) {
                    BlockPos c = open.poll();
                    int room = run.plan.room(c.getX(), c.getY(), c.getZ());
                    if (room >= 0) h.assertTrue(room == from || from <= FOREPEAK && room == FOREPEAK, "A way from " + (from < 0 ? "outside" : ROOMS.get(from).id()) + " into the " + ROOMS.get(room).id() + " at " + c.toShortString());
                    else if (from > FOREPEAK) h.fail("A way out of the shut " + ROOMS.get(from).id() + " at " + c.toShortString());
                    for (Direction d : Direction.values()) {
                        BlockPos n = c.relative(d);
                        if (n.getX() < -6 || n.getX() > LENGTH + 2 || n.getY() < -2 || n.getY() > 36 || n.getZ() < -3 || n.getZ() > WIDTH + 2 || seen.contains(n)) continue;
                        BlockPos at = run.world(n.getX(), n.getY(), n.getZ());
                        BlockState s = run.level.getBlockState(at);
                        // Anything that isn't a whole block is treated as a gap, so a ladder, a grate or a slab in the wall fails too.
                        if (s.isCollisionShapeFullBlock(run.level, at)) continue;
                        seen.add(n); open.add(n);
                    }
                }
            }
        });
        done(h);
    }

    // ------------------------------------------------------------------ sealed ground

    /** Nothing that changes blocks changes hers: a hand, a blast, a piston, a bucket, fire, another mod's call, a power that asks first. */
    @GameTest(template = "rewind_empty", batch = "dungeon_sealed", timeoutTicks = 200)
    public static void nothingBreaksHerAndNothingIsPlacedInHer(GameTestHelper h) {
        Run run = stand(h);
        tryNow(h, () -> {
            ServerLevel level = run.level;
            ServerPlayer p = player(run, 10.5, 3, 11.5);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            BlockPos deck = run.world(10, FLOOR, MIDDLE), gate = run.world(18, 4, MIDDLE), air = run.world(10, 5, MIDDLE);
            BlockState was = level.getBlockState(deck), shut = level.getBlockState(gate);
            h.assertTrue(!was.isAir() && !shut.isAir() && level.getBlockState(air).isAir(), "A deck, a shut gate and air to try");
            for (BlockPos at : List.of(deck, gate)) {
                BlockState s = level.getBlockState(at);
                h.assertTrue(s.getDestroySpeed(level, at) < 0 && s.getDestroyProgress(p, level, at) == 0, "Mining makes no progress on " + s);
                h.assertFalse(p.gameMode.destroyBlock(at), "A hand doesn't break " + s);
                h.assertFalse(level.destroyBlock(at, true, p), "Nor does destroyBlock");
                h.assertFalse(level.setBlock(at, Blocks.AIR.defaultBlockState(), 3) || level.removeBlock(at, false), "Nor setBlock");
                // (Another mod's great bomb digs past the level, straight out of the chunk or its sections.)
                var chunk = level.getChunkAt(at);
                chunk.setBlockState(at, Blocks.AIR.defaultBlockState(), false);
                chunk.getSection(chunk.getSectionIndex(at.getY())).setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15, Blocks.AIR.defaultBlockState());
                h.assertTrue(level.getBlockState(at) == s, "It is as it was");
            }
            p.setGameMode(GameType.CREATIVE);
            h.assertFalse(p.gameMode.destroyBlock(deck), "Not even a builder's hand");
            p.setGameMode(GameType.SURVIVAL);
            Blueprint blue = Blueprint.load("the_freighter");
            java.util.Map<BlockPos, BlockState> before = new java.util.HashMap<>();
            for (BlockPos at : BlockPos.betweenClosed(run.world(0, 0, 0), run.world(24, 16, WIDTH - 1)))
                if (blue.draws(at.getX() - run.corner.getX(), at.getY() - run.corner.getY(), at.getZ() - run.corner.getZ())) before.put(at.immutable(), level.getBlockState(at));
            Vec3 middle = run.world(10.5, 4, 11.5);
            level.explode(null, middle.x, middle.y, middle.z, 12, true, Level.ExplosionInteraction.BLOCK);
            before.forEach((at, s) -> h.assertTrue(level.getBlockState(at) == s, "A blast changes nothing, and no fire takes: " + s + " to " + level.getBlockState(at)));
            h.assertTrue(level.getBlockState(gate) == shut, "The gate stands after the blast");
            p.setHealth(20);
            h.assertFalse(level.setBlock(air, Blocks.STONE.defaultBlockState(), 3), "Nothing is placed in her");
            h.assertFalse(level.setBlock(air, Blocks.WATER.defaultBlockState(), 3) || level.setBlock(air, Blocks.LAVA.defaultBlockState(), 3), "Nor poured");
            // A piston set against her from outside.
            BlockPos side = null;
            for (int z = -2; z < 6 && side == null; z++) if (!level.getBlockState(run.world(60, 10, z)).isAir()) side = run.world(60, 10, z - 1);
            h.assertTrue(side != null && Sealed.at(level, side) == null, "Open air beside her hull");
            h.assertFalse(PistonBaseBlock.isPushable(level.getBlockState(side.south()), level, side.south(), Direction.SOUTH, true, Direction.SOUTH), "A piston can't push her side");
            // The land round her is ordinary.
            h.assertTrue(level.setBlock(side, Blocks.STONE.defaultBlockState(), 3) && level.destroyBlock(side, false), "The air and ground outside her are anybody's");
        });
        done(h);
    }

    /** What still may: a door or lever working, a power's wall and its melting, a dampener set down and taken up. */
    @GameTest(template = "rewind_empty", batch = "dungeon_allowed", timeoutTicks = 200)
    public static void leversPowersWallsAndDampenersStillWorkInHer(GameTestHelper h) {
        Run run = stand(h);
        tryNow(h, () -> {
            ServerLevel level = run.level;
            BlockPos lever = run.marked("breaker:0").getFirst(), air = run.world(10, 4, MIDDLE);
            h.assertTrue(level.setBlock(lever, level.getBlockState(lever).cycle(LeverBlock.POWERED), 3), "A lever moves");
            h.assertTrue(TemporaryBlocks.place(level, air, Blocks.PACKED_ICE.defaultBlockState(), 40, null), "A power's wall stands in open air");
            h.assertFalse(TemporaryBlocks.place(level, run.world(10, FLOOR, MIDDLE), Blocks.PACKED_ICE.defaultBlockState(), 40, null)
                    && level.getBlockState(run.world(10, FLOOR, MIDDLE)).is(Blocks.PACKED_ICE), "But never in place of her deck");
            h.assertTrue(TemporaryBlocks.restoreBlock(level, air) && level.getBlockState(air).isAir(), "And melts again");
            BlockState dampener = ModBlocks.ABILITY_DAMPENER.get().defaultBlockState();
            h.assertTrue(level.setBlock(air, dampener, 3) && level.getBlockState(air).is(dampener.getBlock()), "An Ability Dampener is set down");
            h.assertTrue(level.getBlockState(air).getDestroySpeed(level, air) >= 0 && level.destroyBlock(air, false), "And taken up");
        });
        done(h);
    }

    /** Every open cell that can be reached from {@code from}, by walking, climbing, flying or crawling. */
    private static Set<BlockPos> reached(Run run, BlockPos from) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            BlockPos c = open.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = c.relative(d), at = run.world(n.getX(), n.getY(), n.getZ());
                if (n.getX() < -6 || n.getX() > LENGTH + 2 || n.getY() < -2 || n.getY() > 36 || n.getZ() < -3 || n.getZ() > WIDTH + 2 || seen.contains(n)) continue;
                if (run.level.getBlockState(at).isCollisionShapeFullBlock(run.level, at)) continue;
                seen.add(n); open.add(n);
            }
        }
        return seen;
    }

    /**
     * The throne room over the crew deck (newworld/ThroneGeometry): shut off from all of her until the crew deck is won, and
     * whoever gets in sooner is put back; then the hatch at the foot of its stair opens with the gate, and it can be walked up to.
     */
    @GameTest(template = "rewind_empty", batch = "dungeon_throne", timeoutTicks = 200)
    public static void theThroneRoomOpensOnceTheCrewDeckIsWon(GameTestHelper h) {
        Run run = stand(h);
        BlockPos hall = new BlockPos(55, 10, MIDDLE), crew = new BlockPos(ROOMS.get(CREW).inside().getCenter().getX(), 5, MIDDLE);
        ServerPlayer p = player(run, 9.5, 3, 11.5);
        tryNow(h, () -> {
            h.assertTrue(run.plan.room(hall.getX(), hall.getY(), hall.getZ()) == CREW + 1, "It is past the crew deck");
            skipTo(run, CREW);
            Set<BlockPos> from = reached(run, hall);
            for (BlockPos c : from) h.assertTrue(run.plan.room(c.getX(), c.getY(), c.getZ()) == CREW + 1 || c.getX() >= 58 && c.getX() <= 63 && c.getZ() >= 18, "A way out of it at " + c.toShortString());
            h.assertTrue(!from.contains(crew), "Not to the crew deck");
        });
        then(h, 5, () -> p.setPos(run.world(55.5, 9.1, 11.5)));
        then(h, 12, () -> {
            h.assertTrue(run.room(p.position()) != CREW + 1, "Nobody is in it before then: room " + run.room(p.position()));
            run.site.open = CREW;
            run.won();
        });
        then(h, 12 + 70, () -> {
            h.assertTrue(run.opened(CREW), "The crew deck is won");
            Set<BlockPos> from = reached(run, crew);
            h.assertTrue(from.contains(hall), "And there is a way up to it");
            // On foot: a step at a time, with room for a head.
            Set<BlockPos> walked = new HashSet<>(Set.of(new BlockPos(62, 3, 17)));
            ArrayDeque<BlockPos> open = new ArrayDeque<>(walked);
            while (!open.isEmpty()) {
                BlockPos c = open.poll();
                for (Direction d : Direction.Plane.HORIZONTAL) for (int up = 1; up >= -3; up--) {
                    BlockPos n = c.relative(d).above(up);
                    if (!clear(run, n) || !clear(run, n.above()) || clear(run, n.below()) || up > 0 && !clear(run, c.above(2))) continue;
                    if (n.getX() < 40 || n.getX() > 75 || !walked.add(n)) continue;
                    open.add(n);
                }
            }
            h.assertTrue(walked.contains(new BlockPos(55, 9, MIDDLE)), "It can be walked up");
            done(h);
        });
    }
    /** Whether somebody's feet or head could be in this cell. */
    private static boolean clear(Run run, BlockPos c) {
        BlockPos at = run.world(c.getX(), c.getY(), c.getZ());
        BlockState s = run.level.getBlockState(at);
        // (A stair or a slab is stood on, not in.)
        return s.getCollisionShape(run.level, at).isEmpty();
    }

    // ------------------------------------------------------------------ rooms in order

    /** However someone gets past a shut gate, they are put back; a gate opens when its room is won, and stays open. */
    @GameTest(template = "rewind_empty", batch = "dungeon_order", timeoutTicks = 400)
    public static void theRoomsOpenInOrderHoweverYouTryIt(GameTestHelper h) {
        Run run = stand(h);
        ServerPlayer p = player(run, 9.5, 3, 11.5);
        then(h, 5, () -> {
            h.assertTrue(run.open() == HOLD, "Walking into the bow opens the way to the first hold: " + run.open());
            // Folded, thrown or dropped into the last hold.
            p.setPos(run.world(112.5, 3, 11.5));
        });
        then(h, 9, () -> {
            h.assertTrue(run.room(p.position()) == FOREPEAK, "Put back where they were: room " + run.room(p.position()));
            // Inside a wall.
            p.setPos(run.world(47.5, 3, 1.2));
        });
        then(h, 20, () -> {
            h.assertTrue(run.room(p.position()) == FOREPEAK, "And out of a wall");
            // From outside straight into a room that is open but not the first.
            p.setPos(run.world(-4, 3, 11.5));
        });
        then(h, 24, () -> p.setPos(run.world(30.5, 3, 11.5)));
        then(h, 28, () -> {
            h.assertTrue(run.room(p.position()) == -1, "The only way in is the first room");
            p.setPos(run.world(9.5, 3, 11.5));
        });
        then(h, 60, () -> {
            h.assertTrue(run.opened(FOREPEAK) && run.level.getBlockState(run.world(18, 4, MIDDLE)).isAir(), "The first gate has drawn up");
            p.setPos(run.world(26.5, 3, 11.5));
        });
        then(h, 64, () -> {
            h.assertTrue(run.room(p.position()) == HOLD && run.fight() instanceof Freighter.Hold, "Through it, and the hold wakes");
            h.assertFalse(run.level.getBlockState(run.world(45, 4, MIDDLE)).isAir(), "Its own gate is shut");
            // Everyone gone: the room starts again, the rooms won stay won.
            p.setPos(run.world(-4, 3, 11.5));
        });
        then(h, 64 + Run.EMPTY_TICKS + 8, () -> {
            h.assertTrue(run.fight() == null && run.open() == HOLD, "Left empty, the hold starts again and the bow stays won");
            CompoundTag saved = DungeonData.get(run.level.getServer()).save(new CompoundTag(), run.level.registryAccess());
            h.assertTrue(saved.getCompound("freighter").getInt("open") == HOLD && saved.getCompound("freighter").getBoolean("built"), "How far they have got is saved");
            Dungeons.load(run.level.getServer());
            Run again = Dungeons.run(Freighter.NAME);
            h.assertTrue(again != null && again != run && again.open() == HOLD && Sealed.server().stream().anyMatch(a -> a.origin().equals(ORIGIN)), "After a restart she stands as she did, sealed");
            done(h);
        });
    }

    /** What a real server tells its players about her arrives as it was sent (single-player never encodes it). */
    @GameTest(template = "rewind_empty", batch = "dungeon_wire", timeoutTicks = 20)
    public static void whatClientsAreToldArrivesWhole(GameTestHelper h) {
        ServerLevel level = level(h);
        var home = java.util.Optional.of(net.minecraft.core.GlobalPos.of(level.dimension(), new BlockPos(-512, 63, 30_000_000)));
        SealedPayload sealed = new SealedPayload(List.of(new Sealed.Area(Freighter.NAME, level.dimension(), Dungeons.ALL.getFirst().blueprint(), ORIGIN)), home, home);
        for (SealedPayload sent : List.of(sealed, new SealedPayload(List.of(), java.util.Optional.empty(), java.util.Optional.empty()))) {
            var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
            SealedPayload.STREAM_CODEC.encode(wire, sent);
            SealedPayload got = SealedPayload.STREAM_CODEC.decode(wire);
            h.assertTrue(got.equals(sent) && wire.readableBytes() == 0, "Sealed ground: " + got);
        }
        for (NeedlePayload sent : List.of(new NeedlePayload(home), new NeedlePayload(java.util.Optional.empty()))) {
            var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
            NeedlePayload.STREAM_CODEC.encode(wire, sent);
            NeedlePayload got = NeedlePayload.STREAM_CODEC.decode(wire);
            h.assertTrue(got.equals(sent) && wire.readableBytes() == 0, "The needle: " + got);
        }
        h.succeed();
    }

    /** A fight in her is fixed in time: a rewind can't take one of hers out of it, or reach back across a room that is won. */
    @GameTest(template = "rewind_empty", batch = "dungeon_rewind", timeoutTicks = 120)
    public static void aRewindLeavesHerFightsAlone(GameTestHelper h) {
        Run run = stand(h);
        skipTo(run, HOLD);
        ServerPlayer p = player(run, 30.5, 3, 11.5);
        long before = run.level.getServer().overworld().getGameTime();
        then(h, 5, () -> {
            Freighter.Hold hold = (Freighter.Hold) run.fight();
            h.assertTrue(hold.foes.stream().allMatch(FixedInTime::entity), "A room's Endborn are its fight's");
            EndbornEntity wild = ModEntities.ENDBORN.get().create(run.level);
            h.assertFalse(FixedInTime.entity(wild), "One in the open is an ordinary creature");
            h.assertTrue(FixedInTime.refusal(p, before, run.level.dimension(), p.position(), false) == null, "While the hold is fought over, a rewind may still help you in it");
            run.won();
            h.assertTrue(FixedInTime.refusal(p, before, run.level.dimension(), p.position(), false) != null, "Once it is won, nothing reaches back across it");
            FixedInTime.clear();
            done(h);
        });
    }

    // ------------------------------------------------------------------ Number One Hold

    /** The lights run first, then everything in the hold falls to the ceiling and nobody is hurt; three breakers end it. */
    @GameTest(template = "rewind_empty", batch = "dungeon_hold", timeoutTicks = 700)
    public static void theHoldTurnsOverAndThreeBreakersWinIt(GameTestHelper h) {
        Run run = stand(h);
        skipTo(run, HOLD);
        ServerPlayer p = player(run, 9.5, 3, 11.5);
        // They stand still for fifteen seconds with Striders on them.
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        p.setHealth(1000);
        then(h, 3, () -> p.setPos(run.world(30.5, 3, 11.5)));
        then(h, 30, () -> {
            h.assertTrue(run.fight() instanceof Freighter.Hold, "The hold is awake");
            Freighter.Hold hold = (Freighter.Hold) run.fight();
            h.assertTrue(hold.standing() >= 2, "Striders are in it: " + hold.standing());
            hold.turn.warn(TURNED);
        });
        then(h, 30 + TURN_WARNS - 4, () -> h.assertTrue(p.getAttributeValue(Attributes.GRAVITY) > 0, "Not before its lights have run"));
        then(h, 30 + TURN_WARNS + 6, () -> {
            Freighter.Hold hold = (Freighter.Hold) run.fight();
            h.assertTrue(hold.turn.over() && p.getAttributeValue(Attributes.GRAVITY) < 0, "Over: everyone falls up: " + p.getAttributeValue(Attributes.GRAVITY));
            // A fake player isn't ticked, so it is put where it would have fallen to, and asked for its size by hand.
            p.setPos(run.world(30.5, ROOMS.get(HOLD).inside().maxY() + 1 - p.getBbHeight() - .01, 11.5));
            h.assertTrue(run.level.noCollision(p), "There is clear ceiling over the middle of the hold");
            p.refreshDimensions();
            h.assertTrue(Overturned.is(p) && p.getEyeHeight() < .5F, "On the ceiling their eyes are at the other end of them: " + p.getEyeHeight());
            p.getAbilities().flying = true;
            h.assertFalse(Overturned.is(p), "Someone flying isn't turned over");
            p.getAbilities().flying = false;
        });
        then(h, 30 + TURN_WARNS + 60, () -> {
            Freighter.Hold hold = (Freighter.Hold) run.fight();
            // One that has just folded down beside them is on its way back up.
            h.assertTrue(hold.foes.stream().anyMatch(e -> e.getY() > run.corner.getY() + 7), "Them too");
            h.assertTrue(HoldTurn.caught(p), "The fall back never hurts");
            float before = p.getHealth();
            p.causeFallDamage(11, 1, p.damageSources().fall());
            h.assertTrue(p.getHealth() == before, "It doesn't: " + p.getHealth());
        });
        then(h, 30 + TURN_WARNS + TURNED + 10, () -> {
            h.assertTrue(p.getAttributeValue(Attributes.GRAVITY) > 0, "She comes right again");
            p.refreshDimensions();
            h.assertTrue(p.getEyeHeight() > 1.5F, "And so do their eyes: " + p.getEyeHeight());
        });
        then(h, 300, () -> {
            for (int i = 0; i < 3; i++) {
                BlockPos at = run.marked("breaker:" + i).getFirst();
                BlockState s = run.level.getBlockState(at);
                h.assertFalse(s.getValue(LeverBlock.POWERED), "Breaker " + i + " is live when the hold wakes");
                ((LeverBlock) s.getBlock()).pull(s, run.level, at, p);
            }
        });
        then(h, 304, () -> {
            h.assertTrue(run.open() == HOLD, "Cutting the power isn't enough while one of them stands");
            Freighter.Hold hold = (Freighter.Hold) run.fight();
            for (EndbornEntity e : List.copyOf(hold.foes)) e.hurt(e.damageSources().genericKill(), 1000);
        });
        then(h, 312, () -> { h.assertTrue(run.open() == CREW, "The hold is won"); done(h); });
    }

    /** An Ability Dampener's field over the machinery sends it to sleep. */
    @GameTest(template = "rewind_empty", batch = "dungeon_calm", timeoutTicks = 200)
    public static void aDampenerCalmsTheMachinery(GameTestHelper h) {
        Run run = stand(h);
        skipTo(run, HOLD);
        BlockPos at = run.marked("machine:hold").getFirst().offset(0, 0, 0), beside = null;
        for (BlockPos c : BlockPos.withinManhattan(at, 6, 6, 6)) if (run.level.getBlockState(c).isAir() && run.room(Vec3.atCenterOf(c)) == HOLD) { beside = c.immutable(); break; }
        BlockPos set = beside;
        tryNow(h, () -> {
            h.assertTrue(set != null && !Freighter.calmed(run, "hold"), "It runs until something quiets it");
            ServerPlayer p = player(run, 30.5, 3, 11.5);
            BlockState state = ModBlocks.ABILITY_DAMPENER.get().defaultBlockState();
            run.level.setBlock(set, state, 3);
            state.getBlock().setPlacedBy(run.level, set, state, p, new ItemStack(ModBlocks.ABILITY_DAMPENER.get()));
            if (run.level.getBlockEntity(set) instanceof com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity d) d.fill(d.capacity());
        });
        then(h, 45, () -> { h.assertTrue(Freighter.calmed(run, "hold"), "Under a dampener's field it sleeps"); done(h); });
    }

    // ------------------------------------------------------------------ the Endborn

    private static EndbornEntity endborn(Run run, EndbornEntity.Kind kind, double x, double z) {
        EndbornEntity e = ModEntities.ENDBORN.get().create(run.level);
        e.kind(kind);
        Vec3 at = run.world(x, 3, z);
        e.moveTo(at.x, at.y, at.z, 0, 0);
        run.level.addFreshEntity(e);
        return e;
    }

    /** It folds from an arrow and comes out off balance; wet, it can't; a held crate stops most of a blow; it never folds past a gate. */
    @GameTest(template = "rewind_empty", batch = "dungeon_endborn", timeoutTicks = 300)
    public static void whatAnEndbornDoesAndWhatPinsIt(GameTestHelper h) {
        Run run = stand(h);
        skipTo(run, HOLD);
        ServerPlayer p = player(run, 30.5, 3, 4.5);
        then(h, 25, () -> {
            run.startAgain();
            EndbornEntity e = endborn(run, EndbornEntity.Kind.STRIDER, 32.5, 8.5);
            Vec3 was = e.position();
            Arrow arrow = new Arrow(run.level, p, new ItemStack(Items.ARROW), null);
            h.assertFalse(e.hurt(e.damageSources().arrow(arrow, p), 6), "An arrow finds nothing there");
            h.assertTrue(e.position().distanceTo(was) > 2 && e.act() == EndbornEntity.Act.REEL, "It folded away, off balance");
            h.assertTrue(run.room(e.position()) == HOLD, "And never past a gate");
            float health = e.getHealth();
            e.hurt(e.damageSources().playerAttack(p), 4);
            h.assertTrue(Math.abs(health - e.getHealth() - 6) < .6, "Off balance it takes half again: " + (health - e.getHealth()));
            EndbornEntity wet = endborn(run, EndbornEntity.Kind.STRIDER, 32.5, 14.5);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            wet.interact(p, InteractionHand.MAIN_HAND);
            h.assertTrue(p.getMainHandItem().is(Items.BUCKET) && wet.wet(), "A bucket thrown over one soaks it");
            float left = wet.getHealth();
            wet.invulnerableTime = 0;
            h.assertTrue(wet.hurt(wet.damageSources().arrow(arrow, p), 6) && wet.getHealth() < left, "Wet, it can't fold, and the arrow lands");
            EndbornEntity hauler = endborn(run, EndbornEntity.Kind.HAULER, 38.5, 11.5);
            hauler.setYRot(180);
            hauler.act(EndbornEntity.Act.HOLD);
            p.setPos(run.world(38.5, 3, 8.5));
            float full = hauler.getHealth();
            hauler.hurt(hauler.damageSources().playerAttack(p), 10);
            float front = full - hauler.getHealth();
            hauler.invulnerableTime = 0;
            p.setPos(run.world(38.5, 3, 14.5));
            full = hauler.getHealth();
            hauler.hurt(hauler.damageSources().playerAttack(p), 10);
            h.assertTrue(front < (full - hauler.getHealth()) * .5, "Cargo held in front stops most of it: " + front + " against " + (full - hauler.getHealth()));
            h.assertTrue(GiftedMobs.mayCarry(e), "They can carry a power");
            GiftedMobs.bestow(e, ModAbilities.CRYOKINESIS_ID, Rarity.RARE, true, Gift.Origin.WILD, null, null);
            h.assertTrue(GiftedMobs.of(e) != null, "And one is gifted");
            done(h);
        });
    }

    // ------------------------------------------------------------------ the Navigator

    public static NavigatorEntity keeper(Run run) { return run.fight() instanceof Freighter.AfterHold a ? a.keeper : null; }

    /** Her coils take most of a blow; one broken wounds and staggers her; no blow takes much; half brings two coils back. */
    @GameTest(template = "rewind_empty", batch = "dungeon_navigator", timeoutTicks = 500)
    public static void herCoilsAreTheWayIn(GameTestHelper h) {
        Run run = stand(h);
        skipTo(run, AFTER);
        ServerPlayer p = player(run, 60.5, 3, 11.5);
        then(h, 3, () -> p.setPos(run.world(104.5, 3, 11.5)));
        then(h, 10, () -> {
            NavigatorEntity n = keeper(run);
            h.assertTrue(n != null && n.coilsLit() == COILS, "She stands with four coils lit");
            h.assertTrue(p.level().players().size() > 0 && n.getMaxHealth() >= NavigatorEntity.HEALTH * .69F, "Scaled to who is here: " + n.getMaxHealth());
            float was = n.getHealth();
            n.hurt(n.damageSources().playerAttack(p), 10);
            h.assertTrue(Math.abs(was - n.getHealth() - 10 * NavigatorEntity.COILED) < 1.2, "Most of a blow slides off: " + (was - n.getHealth()));
            CoilEntity coil = n.coils().getFirst();
            h.assertTrue(n.coils().stream().noneMatch(CoilEntity::shouldDespawnInPeaceful), "They stand in a Peaceful world too, or nothing could ever put them out");
            for (int i = 0; i < 40 && coil.lit(); i++) coil.hurt(coil.damageSources().playerAttack(p), 8);
            h.assertTrue(!coil.lit() && n.coilsLit() == 3 && n.reeling(), "A fist breaks a coil, and she reels");
            was = n.getHealth();
            n.hurt(n.damageSources().playerAttack(p), 500);
            h.assertTrue(was - n.getHealth() <= n.getMaxHealth() * NavigatorEntity.HIT_CAP + 10, "No blow takes much of her: " + (was - n.getHealth()));
            for (CoilEntity c : n.coils()) for (int i = 0; i < 40 && c.lit(); i++) c.hurt(c.damageSources().playerAttack(p), 8);
            h.assertTrue(n.coilsLit() == 0, "All four are out");
            n.setHealth(n.getMaxHealth() * .49F);
        });
        then(h, 14, () -> {
            NavigatorEntity n = keeper(run);
            h.assertTrue(n.secondHalf() && n.coilsLit() == 2, "At half, two of them light again: " + n.coilsLit());
            done(h);
        });
    }

    /** True North strikes every point but the one its needle stopped on; Bearing strikes the line it showed and nothing beside it. */
    @GameTest(template = "rewind_empty", batch = "dungeon_north", timeoutTicks = 500)
    public static void standingOnGoldIsSafeAndSteppingAsideIsToo(GameTestHelper h) {
        Run run = stand(h);
        skipTo(run, AFTER);
        ServerPlayer safe = player(run, 60.5, 3, 11.5), caught = player(run, 60.5, 3, 12.5);
        then(h, 3, () -> { safe.setPos(run.world(108.5, 3, 11.5)); caught.setPos(run.world(108.5, 3, 12.5)); });
        then(h, 10, () -> {
            NavigatorEntity n = keeper(run);
            n.show("north", safe);
            int gold = n.northPoint();
            Vec3 middle = run.world(ROSE_X, 3, ROSE_Z);
            safe.setPos(middle.add(Math.cos(angle(gold)) * 6, 0, Math.sin(angle(gold)) * 6));
            caught.setPos(middle.add(Math.cos(angle(gold + 3)) * 6, 0, Math.sin(angle(gold + 3)) * 6));
            safe.setHealth(20); caught.setHealth(20);
        });
        then(h, 10 + NORTH_STRIKES - 3, () -> h.assertTrue(caught.getHealth() == 20, "Nothing lands before the rose has filled"));
        then(h, 10 + NORTH_STRIKES + 3, () -> {
            h.assertTrue(safe.getHealth() == 20 && caught.getHealth() < 12, "Gold is safe and the rest is not: " + safe.getHealth() + ", " + caught.getHealth());
            h.assertTrue(keeper(run).act() == EndbornEntity.Act.SPENT && keeper(run).reeling(), "And she is spent after it");
            NavigatorEntity n = keeper(run);
            Vec3 her = n.position();
            Vec3 toward = run.world(ROSE_X, 3, ROSE_Z).subtract(her).multiply(1, 0, 1);
            toward = toward.lengthSqr() < 1 ? new Vec3(-1, 0, 0) : toward.normalize();
            safe.setPos(her.add(toward.scale(4))); caught.setPos(her.add(toward.scale(5)));
            safe.setHealth(20); caught.setHealth(20);
            n.show("bearing", caught);
            Vec3 aside = new Vec3(-toward.z, 0, toward.x).scale(2.4);
            safe.setPos(safe.position().add(aside));
        });
        then(h, 10 + NORTH_STRIKES + 3 + BEARING_STRIKES + 3, () -> {
            h.assertTrue(caught.getHealth() < 14 && safe.getHealth() == 20, "The line is struck, beside it isn't: " + caught.getHealth() + ", " + safe.getHealth());
            done(h);
        });
    }

    /** Beaten, she lets the compass go once in a world; the last gate opens, the win is counted, and she wakes another day. */
    @GameTest(template = "rewind_empty", batch = "dungeon_won", timeoutTicks = 500)
    public static void sheLetsTheCompassGoOnce(GameTestHelper h) {
        Run run = stand(h);
        skipTo(run, AFTER);
        ServerPlayer p = player(run, 60.5, 3, 11.5);
        then(h, 3, () -> p.setPos(run.world(104.5, 3, 11.5)));
        then(h, 10, () -> keeper(run).hurt(run.level.damageSources().genericKill(), 1));
        then(h, 14, () -> h.assertTrue(keeper(run) != null && keeper(run).act() == EndbornEntity.Act.DYING, "Her end is a scene"));
        // (Whoever fought her has beaten her, though they were thrown back through her doorway for the last of it.)
        then(h, 10 + NavigatorEntity.DIES_FOR - 6, () -> { h.assertTrue(keeper(run) != null, "She isn't gone yet"); p.setPos(run.world(90.5, 3, 11.5)); h.assertTrue(run.fighters(AFTER).isEmpty(), "Nobody is in with her"); });
        then(h, 10 + NavigatorEntity.DIES_FOR + 12, () -> {
            var out = run.level.getEntitiesOfClass(ItemEntity.class, run.box(AFTER), i -> i.getItem().is(ModItems.SHIPS_COMPASS.get()));
            h.assertTrue(out.size() == 1, "The compass is on the deck: " + out.size());
            h.assertTrue(run.open() == LOCKER && !Relics.available(run.level.getServer(), Relics.Relic.SHIPS_COMPASS), "The way out opens, and it is recorded as out");
            h.assertTrue(BossRematch.tier(List.of(p), BossRematch.Boss.NAVIGATOR) == 1, "She will be harder for them next time");
            h.assertTrue(Dungeons.pull(run.level.getServer()).isEmpty(), "And compasses point home again");
            out.getFirst().discard();
            p.setPos(run.world(131, 3, 11.5));
        });
        then(h, 10 + NavigatorEntity.DIES_FOR + 60, () -> {
            h.assertTrue(run.cleared() && run.site.clears == 1, "The locker is won by walking into it: she is cleared");
            p.setPos(run.world(-30.5, 3, 60.5));
            Dungeons.reset(run);
            h.assertTrue(run.open() == FOREPEAK && !run.level.getBlockState(run.world(18, 4, MIDDLE)).isAir(), "Awake again, every gate is shut");
            h.assertTrue(Relics.mint(run.level.getServer(), Relics.Relic.SHIPS_COMPASS, "test") == null, "There is no second compass");
            done(h);
        });
    }

    // ------------------------------------------------------------------ the compass

    /** In the hands of whoever has Aurora there is room for more Lodes; in anyone's, its needle finds the nearest of their team. */
    @GameTest(template = "rewind_empty", batch = "dungeon_compass", timeoutTicks = 100)
    public static void theCompassAnswersAurora(GameTestHelper h) {
        ServerLevel level = level(h);
        tryNow(h, () -> {
            ServerPlayer aurora = player(level, Vec3.atCenterOf(h.absolutePos(new BlockPos(2, 2, 2))), NewPowers.AURORA), other = player(level, Vec3.atCenterOf(h.absolutePos(new BlockPos(4, 2, 4))), ModAbilities.PYROKINESIS_ID);
            double plain = com.jayptucker.heroesevolved.aurora.Lodes.LODES.capacity(aurora);
            int stamina = PlayerEnergyService.getMaximumEnergy(aurora);
            aurora.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.SHIPS_COMPASS.get()));
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SHIPS_COMPASS.get()));
            h.assertTrue(com.jayptucker.heroesevolved.aurora.Lodes.LODES.capacity(aurora) == plain + ShipsCompassItem.LODES, "Aurora: four more, in either hand");
            h.assertTrue(PlayerEnergyService.getMaximumEnergy(aurora) == stamina, "And no more stamina than they had (the user, December 28, 2026)");
            h.assertTrue(ShipsCompassItem.answers(aurora) && !ShipsCompassItem.answers(other), "It answers its own power");
            h.assertTrue(Relics.is(aurora.getOffhandItem()), "It is one of a kind");
        });
        done(h);
    }

    /** Someone who crosses loses their power to the Endborn; a save with none lost gives them any of the old ones. */
    @GameTest(template = "rewind_empty", batch = "dungeon_lost", timeoutTicks = 100)
    public static void theyCarryWhatTheHoleTook(GameTestHelper h) {
        tryNow(h, () -> {
            var server = h.getLevel().getServer();
            server.overworld().getDataStorage().set(DungeonData.NAME, new DungeonData());
            h.assertTrue(GiftedMobs.powers().contains(DungeonData.get(server).lost(h.getLevel().random)), "Any of the old ones at first");
            ServerPlayer p = player(level(h), Vec3.atCenterOf(h.absolutePos(new BlockPos(2, 2, 2))), ModAbilities.CRYOKINESIS_ID);
            DungeonData.lose(p);
            for (int i = 0; i < 8; i++) h.assertTrue(DungeonData.get(server).lost(h.getLevel().random).equals(ModAbilities.CRYOKINESIS_ID), "Then what this group lost");
            CompoundTag saved = DungeonData.get(server).save(new CompoundTag(), server.registryAccess());
            h.assertTrue(saved.getList("lost_powers", 8).size() == 1, "And it is saved");
        });
        done(h);
    }
}
