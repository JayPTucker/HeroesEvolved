package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import com.jayptucker.heroesevolved.village.PlayerHomesTestSupport;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Where the taken are held: a camp is pitched with someone in its cell and packs up leaving the ground as it was; seen
 * inside, it raises the alarm; got out unseen, they go home free and nobody files a thing. Each camp stands on an open
 * platform high over its test (the arena is too small and has a ceiling); the first one's is uneven and overgrown, so the
 * camp levels it and must put every block of it back.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CampGameTests {
    /** The platform's height: open sky above it, and room under the build limit for the drones. */
    private static final int HIGH = 280;

    static BlockPos ground(GameTestHelper h) {
        BlockPos mid = h.absolutePos(new BlockPos(6, 2, 6));
        return new BlockPos(mid.getX(), HIGH + 1, mid.getZ());
    }

    /** Grass on two of dirt {@code Camp.FREE + 3} each way round the middle, its top one below {@code ground}. */
    static void platform(GameTestHelper h, BlockPos ground, boolean on) {
        int r = (int) Camp.FREE + 3;
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(-r, -3, -r), ground.offset(r, 4, r)))
            h.getLevel().setBlockAndUpdate(b, !on || b.getY() >= ground.getY() ? Blocks.AIR.defaultBlockState()
                    : b.getY() == ground.getY() - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState());
    }

    /** A mound two high, a dip one deep and plants on both, inside the fence and out where it eases into the land. */
    private static void rough(GameTestHelper h, BlockPos ground) {
        var level = h.getLevel();
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(7, 0, 6), ground.offset(16, 0, 16))) {
            level.setBlockAndUpdate(b, Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(b.above(), Blocks.GRASS_BLOCK.defaultBlockState());
        }
        level.setBlockAndUpdate(ground.offset(9, 2, 9), Blocks.POPPY.defaultBlockState());
        level.setBlockAndUpdate(ground.offset(15, 2, 12), Blocks.SHORT_GRASS.defaultBlockState());
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(-17, -1, -9), ground.offset(-9, -1, -4))) {
            level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(b.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        }
        level.setBlockAndUpdate(ground.offset(-14, -1, -5), Blocks.DANDELION.defaultBlockState());
        // On the road in: the camp lays gravel there, and the tall grass must go whole.
        level.setBlock(ground.offset(0, 0, 8), Blocks.TALL_GRASS.defaultBlockState(), 2);
        level.setBlock(ground.offset(0, 1, 8), Blocks.TALL_GRASS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
        level.setBlockAndUpdate(ground.offset(1, 0, -7), Blocks.SHORT_GRASS.defaultBlockState());
        // A step under the field office's door, grass on it: the door's halves must not take it with them.
        level.setBlockAndUpdate(ground.offset(7, -1, -7), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(ground.offset(7, 0, -7), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(ground.offset(7, 1, -7), Blocks.SHORT_GRASS.defaultBlockState());
    }

    private static Map<BlockPos, BlockState> snapshot(GameTestHelper h, BlockPos ground) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        int r = CampLayout.R + 1 + CampLayout.FEATHER;
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(-r, -3, -r), ground.offset(r, 12, r)))
            out.put(b.immutable(), h.getLevel().getBlockState(b));
        return out;
    }

    private static List<String> changed(GameTestHelper h, Map<BlockPos, BlockState> before) {
        List<String> out = new ArrayList<>();
        for (var e : before.entrySet()) if (!h.getLevel().getBlockState(e.getKey()).equals(e.getValue()))
            out.add(e.getKey().toShortString() + " was " + e.getValue() + ", now " + h.getLevel().getBlockState(e.getKey()));
        return out;
    }

    private static Taken.Person take(GameTestHelper h, BlockPos home) {
        Villager was = EntityType.VILLAGER.create(h.getLevel());
        if (was == null) throw new AssertionError("No villager");
        was.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1))));
        GiftedVillagers.give(was, ModAbilities.PHASING_ID);
        Taken.Person person = Taken.add(h.getLevel(), was, ModAbilities.PHASING_ID, home, "Elmwood");
        if (person == null) throw new AssertionError("Not taken");
        return person;
    }

    private static ServerPlayer player(GameTestHelper h, Vec3 at, String name) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanup(GameTestHelper h, Camp camp, Taken.Person person, BlockPos ground, Entity... entities) {
        if (camp != null && !camp.over()) camp.callOff();
        if (person != null) Taken.forget(h.getLevel(), person.id());
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) {
                CompanyAttention.forget(p);
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            } else if (e != null && !e.isRemoved()) e.discard();
        }
        for (Villager v : h.getLevel().getEntitiesOfClass(Villager.class, new AABB(ground).inflate(Camp.FREE + 8, 8, Camp.FREE + 8))) v.discard();
        platform(h, ground, false);
    }

    /**
     * A camp stands on the land under a wood, never on its canopy: searched from above the leaves, the old search
     * stood on the treetops, and that is where camps were pitched.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "company.camp.land")
    public static void aCampStandsOnTheLandUnderTreesNotOnTheirLeaves(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos ground = ground(h);
        platform(h, ground, true);
        try {
            h.assertTrue(Camp.suitable(level, ground), "Open, level grass is fit for a camp (control)");
            // A tree in the yard: a trunk five high under a wide crown of leaves.
            BlockPos trunk = ground.offset(4, 0, 3);
            for (int y = 0; y < 5; y++) level.setBlockAndUpdate(trunk.above(y), Blocks.OAK_LOG.defaultBlockState());
            for (BlockPos b : BlockPos.betweenClosed(trunk.offset(-3, 3, -3), trunk.offset(3, 6, 3)))
                if (level.getBlockState(b).isAir()) level.setBlockAndUpdate(b, Blocks.OAK_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
            BlockPos under = trunk.offset(2, 0, 1);
            BlockPos canopy = BlockPos.containing(CompanyOps.ground(level, under.getX() + .5, under.getZ() + .5, ground.getY() + 8));
            h.assertTrue(canopy.getY() > ground.getY() + 3, "Searched from above the leaves, the old way stands on the crown (the bug): " + canopy);
            h.assertTrue(Camp.land(level, under.getX(), under.getZ(), ground.getY() + 8).equals(under),
                    "Under the leaves, the land is the grass: " + Camp.land(level, under.getX(), under.getZ(), ground.getY() + 8));
            h.assertTrue(Camp.land(level, trunk.getX(), trunk.getZ(), ground.getY() + 8).equals(trunk),
                    "At the trunk, the land is where it stands: " + Camp.land(level, trunk.getX(), trunk.getZ(), ground.getY() + 8));
            h.assertTrue(!Camp.suitable(level, ground), "A tree in the yard makes it no place for a camp");
            // Only the crown left, hanging over the yard: still a tree in the way.
            for (int y = 0; y < 5; y++) level.setBlockAndUpdate(trunk.above(y), Blocks.AIR.defaultBlockState());
            h.assertTrue(!Camp.suitable(level, ground), "A canopy over the yard makes it no place for a camp");
            h.succeed();
        } finally {
            platform(h, ground, false);
        }
    }

    /** Not in anybody's home, nor by one (the user, December 27, 2026). */
    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "company.camp.homes")
    public static void aCampIsPitchedFarFromWhereSomebodyLives(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Vec3 taken = new Vec3(74_000, 200, 74_000);
        List<BoundingBox> homes = new ArrayList<>();
        try {
            for (int i = 0; i < 3; i++) homes.add(PlayerHomesTestSupport.house(level, BlockPos.containing(taken.add(Math.cos(i * 2.1) * 128, 0, Math.sin(i * 2.1) * 128))));
            for (int i = 0; i < 300; i++) {
                Vec3 at = Camp.candidate(level, taken, i % 6);
                for (BoundingBox home : homes) h.assertTrue(!home.inflatedBy(PlayerHomes.FAR).intersects((int) at.x - Camp.R, (int) at.z - Camp.R, (int) at.x + Camp.R, (int) at.z + Camp.R), "Far from " + home + ": " + at);
            }
        } finally { for (BoundingBox home : homes) PlayerHomesTestSupport.clear(level, home); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.camp.pitch")
    public static void aCampHoldsThemAndPacksUpLeavingTheGroundAsItWas(GameTestHelper h) {
        BlockPos ground = ground(h);
        platform(h, ground, true);
        rough(h, ground);
        Map<BlockPos, BlockState> before = snapshot(h, ground);
        Taken.Person person = take(h, ground.offset(80, 0, 0));
        Camp camp = Camp.pitch(h.getLevel(), person, ground, null);
        try {
            var level = h.getLevel();
            h.assertTrue(camp != null, "A camp is pitched");
            h.assertTrue(level.getBlockState(camp.gate()).getBlock() instanceof FenceGateBlock, "Its cell has a gate");
            h.assertTrue(level.getBlockState(camp.gate().below(-1)).is(Blocks.IRON_BARS), "in a cage of bars");
            h.assertTrue(level.getBlockState(ground.offset(Camp.R, 0, 0)).is(Blocks.POLISHED_DEEPSLATE_WALL)
                    && level.getBlockState(ground.offset(Camp.R, 0, 1)).is(Blocks.IRON_BARS), "A fence round it");
            h.assertTrue(level.getBlockState(ground.offset(0, 0, Camp.R)).isAir(), "with a way in on the south");
            for (Vec3 lamp : CampLayout.lamps())
                h.assertTrue(level.getBlockState(BlockPos.containing(Vec3.atBottomCenterOf(ground).add(lamp))).is(Blocks.SEA_LANTERN),
                        "and floodlights where their beams start: " + lamp);
            // The ground is levelled: the mound cut down to the pad, the dip filled, each with its own grass on top.
            h.assertTrue(level.getBlockState(ground.offset(11, 0, 9)).isAir() && level.getBlockState(ground.offset(11, 1, 9)).isAir()
                    && level.getBlockState(ground.offset(11, -1, 9)).is(Blocks.GRASS_BLOCK), "The mound is cut down");
            h.assertTrue(level.getBlockState(ground.offset(-14, -1, -5)).is(Blocks.GRASS_BLOCK)
                    && level.getBlockState(ground.offset(-14, -2, -5)).is(Blocks.DIRT), "and the dip filled");
            h.assertTrue(!level.getBlockState(ground.offset(0, 0, 8)).is(Blocks.TALL_GRASS)
                    && !level.getBlockState(ground.offset(0, 1, 8)).is(Blocks.TALL_GRASS), "No plant left on the road");
            h.assertTrue(level.getBlockState(ground.offset(15, 0, 12)).isAir() && level.getBlockState(ground.offset(15, -1, 12)).is(Blocks.GRASS_BLOCK)
                    && level.getBlockState(ground.offset(16, 1, 12)).isAir() && level.getBlockState(ground.offset(16, 0, 12)).is(Blocks.GRASS_BLOCK),
                    "Past the fence it eases back up into the land");
            Villager prisoner = camp.prisoner();
            h.assertTrue(prisoner != null && prisoner.getTags().contains(Camp.PRISONER) && camp.holds(prisoner), "Held in the cell");
            h.assertTrue(prisoner.blockPosition().equals(camp.cell()), "standing in it: " + prisoner.blockPosition());
            h.assertTrue(camp.agents().size() == 3, "Two guards and a Suppressor: " + camp.agents().size());
            for (var a : camp.agents())
                h.assertTrue(a.getY() < ground.getY() + 1, "On the ground, not on a roof: " + a.getY() + " over " + ground.getY());
            h.assertTrue(camp.drones().size() == 2, "Two drones up from its pads: " + camp.drones().size());
            h.assertTrue(camp.patrol().size() == 4, "and a round of four points for the guards");
            h.assertTrue(camp.stage() == Camp.Stage.HOLDING && Camp.all().contains(camp), "Holding them");
            h.assertTrue(!PlayerHomes.near(level, new BoundingBox(ground).inflatedBy(Camp.R), 0), "Its bunks and crates are nobody's home");
            // Its blocks are no quarry.
            BlockPos lamp = BlockPos.containing(Vec3.atBottomCenterOf(ground).add(CampLayout.lamps()[0]));
            h.assertTrue(Camp.scenery(level, lamp) && !Camp.scenery(level, ground.offset(40, 0, 40)), "Its blocks are known as its own");
            List<net.minecraft.world.item.ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(lamp), level, lamp, null);
            var dropped = new net.neoforged.neoforge.event.level.BlockDropsEvent(level, lamp, level.getBlockState(lamp), null,
                    new ArrayList<>(drops.stream().map(d -> new net.minecraft.world.entity.item.ItemEntity(level, lamp.getX(), lamp.getY(), lamp.getZ(), d)).toList()),
                    null, net.minecraft.world.item.ItemStack.EMPTY);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(dropped);
            // Called off, or its drops taken out: the camp's blocks are borrowed ones too, and whichever listener comes first settles it.
            h.assertTrue(!drops.isEmpty() && (dropped.isCanceled() || dropped.getDrops().isEmpty()), "and drop nothing broken");
        } catch (RuntimeException | AssertionError e) { cleanup(h, camp, person, ground); throw e; }
        camp.age(Camp.LASTS);
        Villager prisoner = camp.prisoner();
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(camp.over() && camp.stage() == Camp.Stage.STRUCK, "A day on, it packs up: " + camp.stage());
                List<String> left = changed(h, before);
                h.assertTrue(left.isEmpty(), "Every block as it was: " + left);
                h.assertTrue(prisoner.isRemoved(), "They go with it");
                h.assertTrue(Taken.all(h.getLevel()).stream().anyMatch(t -> t.id().equals(person.id())), "and the Company still has them");
                h.succeed();
            } finally { cleanup(h, camp, person, ground); }
        });
    }

    /** The blueprint marks every spot the camp reads, and its lamps stand where the night beams start. */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "company.camp.plan")
    public static void theCampsPlanMarksEverySpotItReads(GameTestHelper h) {
        var plan = com.jayptucker.heroesevolved.structure.Blueprint.load(CampLayout.BLUEPRINT);
        var lamps = plan.markerOffsets("lamp").stream().map(p -> new Vec3(p.getX(), p.getY() + .5, p.getZ())).toList();
        for (Vec3 lamp : CampLayout.lamps()) h.assertTrue(lamps.contains(lamp), "A lamp where the beams start: " + lamp + " in " + lamps);
        h.assertTrue(lamps.size() == 4, "Four floodlights: " + lamps);
        h.assertTrue(plan.markerOffsets("prisoner").size() == 1 && plan.markerOffsets("cell:gate").size() == 1
                && plan.markerOffsets("suppressor").size() == 1, "One cell, its gate, the Suppressor's post");
        h.assertTrue(plan.markerOffsets("cell:bar").size() >= 8, "Bars round the cell: " + plan.markerOffsets("cell:bar").size());
        h.assertTrue(plan.markerOffsets("patrol").size() == 4 && plan.markerOffsets("guard").size() == 2
                && plan.markerOffsets("drone").size() == 2, "Four points of the round, two guards, two pads");
        BlockPos cell = plan.markerOffsets("prisoner").getFirst(), gate = plan.markerOffsets("cell:gate").getFirst();
        h.assertTrue(cell.distManhattan(gate) == 2 && gate.getZ() > cell.getZ(), "The gate in the cell's south side: " + gate);
        for (BlockPos p : plan.markerOffsets("patrol"))
            h.assertTrue(Math.max(Math.abs(p.getX()), Math.abs(p.getZ())) < CampLayout.R, "The round inside the fence: " + p);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.camp.alarm")
    public static void seenInsideTheCampRaisesTheAlarm(GameTestHelper h) {
        BlockPos ground = ground(h);
        platform(h, ground, true);
        Taken.Person person = take(h, ground.offset(80, 0, 0));
        Camp camp = Camp.pitch(h.getLevel(), person, ground, null);
        ServerPlayer p = null;
        try {
            h.assertTrue(camp != null, "A camp is pitched");
            // The Suppressor stands still by the cell, and right beside him is seen whichever way he looks.
            Vec3 mid = Vec3.atBottomCenterOf(ground);
            CompanyAgentEntity by = camp.agents().stream()
                    .min(java.util.Comparator.comparingDouble(a -> a.position().distanceToSqr(mid))).orElseThrow();
            p = player(h, by.position().add(0.4, 0, 0.4), "Ines");
        } catch (RuntimeException | AssertionError e) { cleanup(h, camp, person, ground, p); throw e; }
        ServerPlayer seen = p;
        h.runAfterDelay(8, () -> {
            try {
                h.assertTrue(camp.stage() == Camp.Stage.ALARM && camp.seen(), "Seen inside, the alarm goes up: " + camp.stage());
                h.assertTrue(CompanyAttention.of(seen) >= Camp.BROKE_IN, "and the Company remembers who broke in: " + CompanyAttention.of(seen));
                h.assertTrue(camp.agents().stream().allMatch(a -> camp.stops(a, seen)), "Every agent comes for them");
                h.succeed();
            } finally { cleanup(h, camp, person, ground, seen); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.camp.freed")
    public static void gotOutUnseenTheyGoHomeFreeAndNobodyFilesAThing(GameTestHelper h) {
        BlockPos ground = ground(h);
        platform(h, ground, true);
        BlockPos home = ground.offset(80, 0, 0);
        Taken.Person person = take(h, home);
        Camp camp = Camp.pitch(h.getLevel(), person, ground, null);
        ServerPlayer p = null;
        Villager[] prisoner = {null};
        try {
            h.assertTrue(camp != null, "A camp is pitched");
            prisoner[0] = camp.prisoner();
            // Unseen: invisible, beside the cell's gate.
            p = player(h, Vec3.atBottomCenterOf(camp.gate().south()), "Wren");
            p.setInvisible(true);
            h.getLevel().setBlockAndUpdate(camp.gate(), h.getLevel().getBlockState(camp.gate()).setValue(FenceGateBlock.OPEN, true));
        } catch (RuntimeException | AssertionError e) { cleanup(h, camp, person, ground, p); throw e; }
        ServerPlayer freer = p;
        h.runAfterDelay(8, () -> {
            try {
                h.assertTrue(camp.opened(), "The gate open, the cell is open");
                h.assertTrue(camp.stage() == Camp.Stage.HOLDING && !camp.seen(), "and nobody saw: " + camp.stage());
                // Led past the fence.
                prisoner[0].teleportTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + Camp.FREE + 2.5);
            } catch (RuntimeException | AssertionError e) { cleanup(h, camp, person, ground, freer); throw e; }
        });
        h.runAfterDelay(14, () -> {
            try {
                h.assertTrue(camp.stage() == Camp.Stage.FREED, "Out past the fence, they are free: " + camp.stage());
                h.assertTrue(Taken.all(h.getLevel()).stream().noneMatch(t -> t.id().equals(person.id())), "The Company no longer has them");
                Villager back = null;
                for (Villager v : h.getLevel().getEntitiesOfClass(Villager.class, new AABB(ground).inflate(Camp.FREE + 6, 4, Camp.FREE + 6)))
                    if (GiftedMobs.isGood(v)) back = v;
                h.assertTrue(back != null && home.equals(GiftedMobs.of(back).gift().home()), "Themselves again, their gift good, guarding home");
                h.assertTrue(CompanyAttention.of(freer) == 0, "Out unseen, nobody files a thing: " + CompanyAttention.of(freer));
                h.assertTrue(freer.hasEffect(MobEffects.HERO_OF_THE_VILLAGE), "and whoever got them out is thanked");
                h.succeed();
            } finally { cleanup(h, camp, person, ground, freer); }
        });
    }

    /** Trello #275/#276: someone with no gift is held in the cell too, and freed, asks to be walked to the nearest town. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "company.camp.plain")
    public static void anyoneCaughtIsHeldAndFreedTheyAskToBeWalkedToTown(GameTestHelper h) {
        BlockPos ground = ground(h);
        platform(h, ground, true);
        // Past a town's 64 blocks from the camp: at 60 the freed captive already stood in it and moved in at the next
        // escort check, before anyone walked them anywhere (CI, December 2026).
        BlockPos townBell = ground.offset(100, 1, 0);
        // (No bell stands there, so it is remembered by hand: a village is only founded where one does.)
        var town = com.jayptucker.heroesevolved.village.VillageMemory.rememberApart(h.getLevel(), townBell);
        Villager was = EntityType.VILLAGER.create(h.getLevel());
        was.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1))));
        Taken.Person person = Taken.held(h.getLevel(), was, ground.offset(20, 0, 0), null);
        h.assertTrue(person.power() == null && Taken.all(h.getLevel()).stream().noneMatch(t -> t.id().equals(person.id())),
                "Held with no gift: never one of its assets, so not on its list");
        Camp camp = Camp.pitch(h.getLevel(), person, ground, null);
        ServerPlayer p = null;
        Villager[] prisoner = {null};
        try {
            h.assertTrue(camp != null && camp.prisoner() != null, "A camp is pitched, and they're in its cell");
            prisoner[0] = camp.prisoner();
            p = player(h, Vec3.atBottomCenterOf(camp.gate().south()), "Wren");
            p.setInvisible(true);
            h.getLevel().setBlockAndUpdate(camp.gate(), h.getLevel().getBlockState(camp.gate()).setValue(FenceGateBlock.OPEN, true));
        } catch (RuntimeException | AssertionError e) { cleanup(h, camp, null, ground, p); com.jayptucker.heroesevolved.village.VillageMemory.forget(h.getLevel(), townBell); throw e; }
        ServerPlayer freer = p;
        h.runAfterDelay(8, () -> {
            try {
                prisoner[0].teleportTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + Camp.FREE + 2.5);
            } catch (RuntimeException | AssertionError e) { cleanup(h, camp, null, ground, freer); throw e; }
        });
        h.runAfterDelay(14, () -> {
            try {
                h.assertTrue(camp.stage() == Camp.Stage.FREED, "Out past the fence, they are free: " + camp.stage());
                Villager back = null;
                for (Villager v : h.getLevel().getEntitiesOfClass(Villager.class, new AABB(ground).inflate(Camp.FREE + 6, 4, Camp.FREE + 6)))
                    if (v.getTags().contains(com.jayptucker.heroesevolved.village.Settlers.WANTS_HOME)) back = v;
                h.assertTrue(back != null && com.jayptucker.heroesevolved.village.Settlers.escorted(back),
                        "They ask to be walked to the nearest town (" + town.name() + ") and follow: " + (back == null ? h.getLevel().getEntitiesOfClass(Villager.class,
                                new AABB(ground).inflate(Camp.FREE + 12, 12, Camp.FREE + 12)).stream().map(v -> v.position() + " " + v.getTags()).toList() : back.getTags())
                                + "; town at " + town.bell() + (town.fallen() ? " (fallen)" : "") + " reaching " + town.reach() + ", the nearest standing "
                                + com.jayptucker.heroesevolved.village.Settlers.nearestStanding(h.getLevel(), ground) + ", freed by " + freer.position() + (freer.isRemoved() ? " (gone)" : ""));
                h.assertFalse(GiftedMobs.isGood(back), "with no gift to guard anywhere");
                h.succeed();
            } finally {
                cleanup(h, camp, null, ground, freer);
                com.jayptucker.heroesevolved.village.VillageMemory.forget(h.getLevel(), townBell);
            }
        });
    }
}
