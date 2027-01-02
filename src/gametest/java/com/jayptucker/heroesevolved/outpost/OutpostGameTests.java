package com.jayptucker.heroesevolved.outpost;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Bureau of Meridian Survey's relay stations and Noonday (docs/meridian.md): the drawings, where they stand, their guards and their papers. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class OutpostGameTests {
    private static final List<String> DRAWINGS = List.of("relay_station", "relay_station_left", "noonday");

    private OutpostGameTests() {}

    private static StructureTemplate template(ServerLevel level, String name) {
        return level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "outpost/" + name)).orElseThrow();
    }

    /** Each as exported, set in level ground: every room, chest and post can be reached, nothing hangs in the air, no floor is dark. */
    @GameTest(template = "rewind_empty", batch = "outpost.rooms", timeoutTicks = 1200)
    public static void everyRoomOfTheBureausCanBeReachedAndIsLit(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Map<String, BlockPos> stand = new LinkedHashMap<>();
        for (String name : DRAWINGS) {
            BlockPos corner = new BlockPos(15000 + 96 * stand.size(), -40, 15000);
            StructureTemplate t = template(level, name);
            int ground = Blueprint.load("outpost/" + name).anchorY;
            ChunkPos.rangeClosed(new ChunkPos(corner.offset(-6, 0, -6)), new ChunkPos(corner.offset(t.getSize()).offset(6, 0, 6))).forEach(c -> level.setChunkForced(c.x, c.z, true));
            for (BlockPos p : BlockPos.betweenClosed(corner.offset(-5, -1, -5), corner.offset(t.getSize().getX() + 5, ground, t.getSize().getZ() + 5)))
                level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            t.placeInWorld(level, corner, corner, new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            List<String> wrong = new ArrayList<>();
            for (Blueprint.Cell cell : Blueprint.load("outpost/" + name).cells()) {
                BlockState is = level.getBlockState(corner.above(ground).offset(cell.offset()));
                if (is != cell.state()) wrong.add(cell.offset().toShortString() + " is " + is + ", drawn as " + cell.state());
            }
            h.assertTrue(wrong.isEmpty(), name + " isn't exported as drawn: run tools/generate-outposts.py. " + wrong.size() + ": " + wrong.stream().limit(4).toList());
            stand.put(name, corner.above(ground));
        }
        h.runAfterDelay(80, () -> {
            // (Eighty ticks can be under a second of real time, and the light of three buildings is worked out on another thread.)
            LoadedGround.lit(h, stand.entrySet().stream().flatMap(e -> ChunkPos.rangeClosed(new ChunkPos(e.getValue().offset(-6, 0, -6)),
                    new ChunkPos(e.getValue().offset(template(level, e.getKey()).getSize()).offset(6, 0, 6)))).map(c -> c.getMiddleBlockPosition(0)).toArray(BlockPos[]::new));
            List<String> faults = new ArrayList<>();
            // Not rooms: the top of the Director's wardrobe, and the two sealed boxes the sun's light passes through.
            Set<String> meant = Set.of("6 cells round 7, -12, 36", "10 cells round 18, 7, 45", "8 cells round 19, 20, 53");
            stand.forEach((name, zero) -> new OutpostAudit(level, name, zero).run().faults.stream().filter(f -> meant.stream().noneMatch(f::endsWith)).forEach(f -> { faults.add(name + ": " + f); System.out.println("OUTPOST ROOMS " + name + ": " + f); }));
            stand.forEach((name, zero) -> ChunkPos.rangeClosed(new ChunkPos(zero.offset(-6, 0, -6)), new ChunkPos(zero.offset(template(level, name).getSize()).offset(6, 0, 6))).forEach(c -> level.setChunkForced(c.x, c.z, false)));
            h.assertTrue(faults.isEmpty(), faults.size() + " faults: " + faults.stream().limit(6).toList());
            h.succeed();
        });
    }

    /** They are planned in the new world and nowhere else, and a relay station's map can find Noonday. */
    @GameTest(template = "rewind_empty", batch = "outpost.where", timeoutTicks = 100)
    public static void theyStandOnlyInTheNewWorld(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "outposts");
        var set = server.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, id));
        h.assertTrue(set.is(NewWorld.ONLY_HERE), "On the list of the new world's own");
        h.assertTrue(NewWorld.world(server).getChunkSource().getGeneratorState().possibleStructureSets().stream().anyMatch(s -> s.is(id)), "The new world has them");
        h.assertTrue(server.overworld().getChunkSource().getGeneratorState().possibleStructureSets().stream().noneMatch(s -> s.is(id)), "The old world has none");
        var all = server.registryAccess().registryOrThrow(Registries.STRUCTURE);
        h.assertTrue(all.getHolderOrThrow(OutpostStructure.NOONDAY).is(OutpostStructure.REPORTS_TO) && !all.getHolderOrThrow(OutpostStructure.RELAY).is(OutpostStructure.REPORTS_TO), "The map leads to Noonday");
        h.succeed();
    }

    /** One made on level land as world generation makes it, chunk by chunk, turned any way: as drawn, and clear of the next chunk's trees. */
    @GameTest(template = "rewind_empty", batch = "outpost.placed", timeoutTicks = 200)
    public static void aRelayStationStandsAsDrawnHoweverItIsTurned(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(OutpostStructure.RELAY);
        Set<net.minecraft.world.level.block.Rotation> turns = new HashSet<>();
        for (int seed = 0, n = 0; seed < 24 && turns.size() < 4; seed++) {
            ChunkPos at = new ChunkPos(new BlockPos(16000 + 160 * n, 0, 16000));
            StructureStart start = make(level, structure, at, seed);
            h.assertTrue(start.isValid(), "Level land suits it (seed " + seed + ")");
            var piece = (net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece) start.getPieces().stream()
                    .filter(p -> p instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece).findFirst().orElseThrow();
            if (!turns.add(piece.getRotation())) continue;
            n++;
            BoundingBox box = start.getBoundingBox();
            List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(new BlockPos(box.minX(), 0, box.minZ())), new ChunkPos(new BlockPos(box.maxX(), 0, box.maxZ()))).toList();
            chunks.forEach(c -> level.getChunk(c.x, c.z));
            chunks.forEach(c -> chunk(level, start, c));
            // A tree in the yard that a later chunk's turn would have planted.
            BoundingBox b = piece.getBoundingBox();
            String name = piece.getElement().toString().contains("left") ? "relay_station_left" : "relay_station";
            for (int x = b.minX(); x <= b.maxX(); x++) if ((x & 15) == 0 && level.isEmptyBlock(new BlockPos(x, b.minY() + 1, b.minZ()))) {
                level.setBlock(new BlockPos(x, b.minY() + 1, b.minZ()), Blocks.DARK_OAK_LOG.defaultBlockState(), 2);
                chunk(level, start, new ChunkPos((x >> 4) - 1, b.minZ() >> 4));
                h.assertTrue(level.isEmptyBlock(new BlockPos(x, b.minY() + 1, b.minZ())), "What grew into it is cut");
            }
            List<String> wrong = new ArrayList<>();
            for (Blueprint.Cell cell : Blueprint.load("outpost/" + name).cells()) {
                BlockPos p = StructureTemplate.transform(cell.offset(), Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
                if (!level.getBlockState(p).is(cell.state().getBlock()) && !(cell.state().isAir() && level.isEmptyBlock(p))) wrong.add(cell.offset().toShortString() + " is " + level.getBlockState(p) + ", drawn as " + cell.state());
            }
            // Its mast can be plugged in: the socket is where the story looks for it, with three sides open to a cable.
            BlockPos foot = com.jayptucker.heroesevolved.turning.Masts.foot(OutpostStructure.site(start));
            long open = net.minecraft.core.Direction.Plane.HORIZONTAL.stream().filter(d -> level.isEmptyBlock(foot.relative(d))).count();
            h.assertTrue(level.getBlockState(foot).is(com.jayptucker.heroesevolved.registry.ModBlocks.MAST_SOCKET.get()) && open == 3
                    && level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, foot, null) != null,
                    name + " turned " + piece.getRotation() + ": the foot of its mast is " + level.getBlockState(foot) + ", open on " + open + " sides");
            h.assertTrue(wrong.isEmpty(), name + " turned " + piece.getRotation() + ": " + wrong.size() + " cells not as drawn: " + wrong.stream().limit(4).toList());
        }
        h.assertTrue(turns.size() == 4, "Seen all four ways: " + turns);
        // Noonday's rooms go sixteen down: this world has no room for them, and it says so instead of building it halfway.
        var noonday = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(OutpostStructure.NOONDAY);
        h.assertTrue(!make(level, noonday, new ChunkPos(1200, 1200), 1).isValid(), "Never through the bottom of the world");
        h.succeed();
    }

    private static StructureStart make(ServerLevel level, Structure structure, ChunkPos at, long seed) {
        var source = level.getChunkSource();
        return structure.generate(level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(), source.randomState(), level.getStructureManager(), seed, at, 0, level, b -> true);
    }
    private static void chunk(ServerLevel level, StructureStart start, ChunkPos c) {
        start.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(c.toLong()),
                new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c);
    }

    // ------------------------------------------------------------------
    // The guards
    // ------------------------------------------------------------------

    private static Vec3 at(GameTestHelper h, int x, int z) { return Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, z))); }

    /** TaCZ times draws and shots in real milliseconds, and this server's ticks take less than theirs (as TownLawGameTests). */
    private static MeridianGuard guard(GameTestHelper h, Vec3 at) {
        h.onEachTick(() -> java.util.concurrent.locks.LockSupport.parkNanos(10_000_000));
        MeridianGuard g = ModEntities.MERIDIAN_GUARD.get().create(h.getLevel());
        g.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(g);
        return g;
    }

    /** Someone near is warned at gunpoint and nothing more; if they stay, everyone is after them; called off, the guns go back. */
    @GameTest(template = "rewind_empty", batch = "outpost.guard.warns", timeoutTicks = 700)
    public static void aGuardWarnsOnceThenTheyAllCome(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MeridianGuard one = guard(h, at(h, 1, 1)), two = guard(h, at(h, 7, 1));
        Visitor p = new Visitor(level, at(h, 6, 6));
        h.startSequence().thenExecuteAfter(20, () -> {
            h.assertTrue(PowerWeapons.is(one.holstered(), PowerWeapons.AGENT_PISTOL) || one.aiming() || PowerWeapons.is(one.getMainHandItem(), PowerWeapons.AGENT_PISTOL), "A pistol of their own");
            Meridian.see(level, one, p);
            h.assertTrue(Meridian.warned(p) && !Meridian.wanted(p) && one.getTarget() == null && two.getTarget() == null, "Seen, they are only told to turn round");
        }).thenWaitUntil(() -> h.assertTrue(one.aiming() && two.aiming(), "by two drawn guns"))
                .thenExecute(() -> h.assertTrue(p.getHealth() == p.getMaxHealth() && !Meridian.wanted(p), "that don't fire"))
                .thenWaitUntil(() -> { Meridian.see(level, one, p); h.assertTrue(Meridian.wanted(p), "Still there when it runs out"); })
                .thenExecute(() -> h.assertTrue(one.getTarget() == p && two.getTarget() == p, "and all of them are after them"))
                .thenWaitUntil(() -> h.assertTrue(one.aiming() && one.getMainHandItem() != ItemStack.EMPTY, "guns out"))
                .thenExecute(() -> {
                    float was = two.getHealth();
                    two.hurt(level.damageSources().mobAttack(one), 6);
                    h.assertTrue(two.getHealth() == was, "They don't shoot each other");
                    Meridian.standDown(level.getServer());
                    h.assertTrue(!Meridian.warned(p) && one.getTarget() == null && one.getMainHandItem().isEmpty(), "Called off, all is forgotten");
                    one.discard(); two.discard(); p.leave();
                }).thenSucceed();
    }

    /** A blow at one of them needs no warning; and monsters are shot, too. */
    @GameTest(template = "rewind_empty", batch = "outpost.guard.fights", timeoutTicks = 700)
    public static void aBlowIsAnsweredAndMonstersAreShot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MeridianGuard g = guard(h, at(h, 1, 1));
        Zombie z = EntityType.ZOMBIE.create(level);
        h.startSequence().thenExecuteAfter(20, () -> {
            z.moveTo(at(h, 7, 7));
            z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            level.addFreshEntity(z);
        }).thenWaitUntil(() -> h.assertTrue(!z.isAlive(), "The zombie is shot: " + z.getHealth()))
                .thenWaitUntil(() -> h.assertTrue(g.getMainHandItem().isEmpty() && !g.holstered().isEmpty(), "and the gun goes back on the hip"))
                .thenExecute(() -> {
                    Visitor p = new Visitor(level, at(h, 5, 5));
                    g.hurt(level.damageSources().playerAttack(p), 2);
                    h.assertTrue(Meridian.wanted(p) && g.getTarget() == p, "Whoever strikes one is after no more warnings");
                    Meridian.standDown(level.getServer());
                    g.discard(); p.leave();
                }).thenSucceed();
    }

    // ------------------------------------------------------------------
    // The papers
    // ------------------------------------------------------------------

    /** Every paper the Bureau hid is in a chest that is really there, and none of them names what this world never heard of. */
    @GameTest(template = "rewind_empty", batch = "outpost.papers", timeoutTicks = 100)
    public static void everyPaperIsInAChestThatStandsThere(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Set<String> titles = new HashSet<>();
        boolean map = false;
        // Before the sun is struck and after it: a chest is filled as it is first opened, and nothing in one may know of what hasn't happened.
        com.jayptucker.heroesevolved.flare.FlareWatch.clear(level.getServer());
        com.jayptucker.heroesevolved.flare.SunStrike.undo(level.getServer());
        for (boolean struck : new boolean[] {false, true}) for (String name : DRAWINGS) for (Blueprint.Cell cell : Blueprint.load("outpost/" + name).cells()) {
            if (cell.marker() == null || !cell.marker().startsWith("loot:")) continue;
            if (struck) com.jayptucker.heroesevolved.flare.FlareWatch.strike(level.getServer());
            var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "chests/" + cell.marker().substring(5))));
            List<ItemStack> items = table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, h.absoluteVec(Vec3.ZERO)).create(LootContextParamSets.CHEST), 7);
            h.assertTrue(!items.isEmpty(), cell.marker() + " has something in it");
            for (ItemStack s : items) {
                map |= s.is(Items.MAP) && s.getHoverName().getString().equals("Dispatch Route: Noonday");   // this world has no Noonday to draw on it
                var book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
                if (book == null) continue;
                titles.add(book.title().raw());
                String text = String.join(" ", book.pages().stream().map(p -> p.raw().getString()).toList());
                h.assertTrue(book.author().equals(StoryDiscoveries.NOTES.get(book.title().raw())), "One of the notes that count: " + book.title().raw());
                if (!struck && name.startsWith("relay")) h.assertTrue(!text.contains("sun ") && !text.contains("sun.") && !text.contains("flare"), "At a station nobody has written of a struck sun yet: " + book.title().raw());
                for (String unheard : List.of("Company", "Sylar", "Eclipse", "Primatech", "Odessa")) h.assertTrue(!text.contains(unheard), book.title().raw() + " names " + unheard);
            }
        }
        h.assertTrue(titles.equals(new HashSet<>(StoryDiscoveries.MERIDIAN_PAPERS.stream().map(StoryDiscoveries.Note::title).toList())), "All of them, and no others: " + titles);
        h.assertTrue(map, "and a relay station's map");
        com.jayptucker.heroesevolved.flare.SunStrike.undo(level.getServer());
        h.succeed();
    }

    /** What asks where these stand looks for their starts no further off than {@link com.jayptucker.heroesevolved.newworld.Starts#OUTPOST}. */
    @GameTest(template = "rewind_empty", batch = "outpost.reach", timeoutTicks = 40)
    public static void noneReachesFurtherThanItIsLookedFor(GameTestHelper h) {
        for (String name : List.of("noonday", "relay_station", "relay_station_left")) {
            var size = h.getLevel().getStructureManager().getOrCreate(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "outpost/" + name)).getSize();
            int half = (Math.max(size.getX(), size.getZ()) + 1) / 2, furthest = OutpostStructure.ASIDE + half + OutpostGround.BANK + 12;
            h.assertTrue(half > 5 && furthest <= com.jayptucker.heroesevolved.newworld.Starts.OUTPOST, name + " reaches " + furthest);
        }
        h.succeed();
    }

    static final class Visitor extends net.neoforged.neoforge.common.util.FakePlayer {
        final List<String> heard = new ArrayList<>();
        Visitor(ServerLevel level, Vec3 at) {
            super(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Trespasser"));
            setPos(at);
            setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
            level.addNewPlayer(this);
        }
        @Override public void sendSystemMessage(net.minecraft.network.chat.Component c) { heard.add(c.getString()); }
        void leave() { serverLevel().removePlayerImmediately(this, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); }
    }
}
