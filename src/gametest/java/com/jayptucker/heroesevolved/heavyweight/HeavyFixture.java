package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** What Heavyweight's moves need before they can be pressed: something held, a wall, a tree, a home. */
public final class HeavyFixture {
    private HeavyFixture() {}

    public static NewHero hero(GameTestHelper h, int level, boolean real, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "heavyweight_" + nodes[i];
        return ticking(new NewHero(h, NewPowers.HEAVYWEIGHT, level, real, ids));
    }
    /** What the server does each tick for a player it knows, and the client does with the pushes it is sent. */
    public static NewHero ticking(NewHero hero) {
        hero.h.onEachTick(() -> {
            ServerPlayer p = hero.p;
            if (!p.isAlive() || p.isRemoved() || !NewPowers.wields(p, NewPowers.HEAVYWEIGHT)) return;
            HeavyweightNodes.tick(p);
            Burden.tick(p);
            p.move(MoverType.SELF, p.getDeltaMovement());
            p.setDeltaMovement(p.getDeltaMovement().multiply(.6, .98, .6).add(0, -.08, 0));
            // The world ticks whoever rides a player it knows; nobody ticks what rides this one.
            if (!(p instanceof net.neoforged.neoforge.common.util.FakePlayer)) return;
            for (var heft : p.getPassengers()) {
                heft.tickCount++; heft.rideTick();
                for (var body : heft.getPassengers()) { body.tickCount++; body.rideTick(); }
            }
        });
        return hero;
    }

    /** On their knees under more than they can carry. */
    public static boolean down(NewHero hero) { return com.jayptucker.heroesevolved.newpower.Casts.running(hero.p, OneMore.Buckled.class) != null; }
    /** A block of {@code what} up on the shoulder. */
    public static Load.Held load(ServerPlayer p, BlockState what) { return Load.take(p, Load.Kind.BLOCK, HeftShape.one(what), Weighing.of(p.level(), what), p.position().add(0, 1, 1), null, null); }

    /** Sets up {@code move} pressed {@code how}, so that it has what it needs. */
    public static void ready(NewHero hero, String move, Press how, Pillager foe) {
        if (move.equals("heavyweight_got_it") && how != Press.TAP && how != Press.DODGE) load(hero.p, Blocks.STONE.defaultBlockState());
        if (move.equals("heavyweight_take_hold") && how == Press.AIR) { foe.setPos(hero.p.position().add(0, -.6, 2.6)); hero.look(foe.getBoundingBox().getCenter()); }
        if (move.equals("heavyweight_take_hold") && how == Press.SNEAK) hero.look(hero.at(5, 1, 3.5));
        if (move.equals("heavyweight_come_down") && how == Press.SNEAK) foe.setPos(hero.p.position().add(0, 0, 1.8));
        if (move.equals("heavyweight_barge") && how == Press.SNEAK) for (int x = 4; x <= 6; x++) for (int y = 2; y <= 4; y++) hero.h.setBlock(new BlockPos(x, y, 3), Blocks.COBBLESTONE);
    }

    /** The home: a floor, a bed, a chest, four posts and a roof, all of it put there by a player, its lowest corner at {@code corner}. */
    public static void house(NewHero hero, BlockPos corner) {
        ServerLevel level = hero.h.getLevel();
        BlockPos at = hero.h.absolutePos(corner);
        leaveTheVillage(hero, at);
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) {
            set(level, at.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            set(level, at.offset(x, 3, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
            if (x != 1 && z != 1) for (int y = 1; y < 3; y++) set(level, at.offset(x, y, z), Blocks.OAK_LOG.defaultBlockState());
        }
        BlockState bed = Blocks.RED_BED.defaultBlockState();
        set(level, at.offset(1, 1, 0), bed.setValue(BlockStateProperties.BED_PART, BedPart.FOOT).setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH));
        set(level, at.offset(1, 1, 1), bed.setValue(BlockStateProperties.BED_PART, BedPart.HEAD).setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH));
        set(level, at.offset(0, 1, 1), Blocks.CHEST.defaultBlockState());
        hero.p.setRespawnPosition(level.dimension(), at.offset(1, 1, 1), 0, false, false);
    }
    /** A house in a village is never lifted, and in the full suite a village test's bell is often still standing next door. */
    private static void leaveTheVillage(NewHero hero, BlockPos at) {
        ServerLevel level = hero.h.getLevel();
        for (int i = 0; i < 32 && Villages.inVillage(level, at); i++) {
            Villages.nearestBell(level, at, Villages.RADIUS).ifPresent(bell -> level.setBlock(bell, Blocks.AIR.defaultBlockState(), 18));
            VillageMemory.forget(level, at);
        }
        hero.ok(!Villages.inVillage(level, at), "Fixture: the house stands outside every village");
    }
    static void set(ServerLevel level, BlockPos at, BlockState state) { level.setBlock(at, state, 18); PlayerBuilt.mark(level, at); }

    /** An oak of five logs and a crown, standing at {@code at}: one that grew. */
    static void tree(GameTestHelper h, BlockPos at) {
        for (int y = 0; y < 4; y++) h.setBlock(at.above(y), Blocks.OAK_LOG);
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.DISTANCE, 1);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 2; y <= 4; y++) if (h.getBlockState(at.offset(x, y, z)).isAir()) h.setBlock(at.offset(x, y, z), leaves);
    }
}
