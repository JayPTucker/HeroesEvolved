package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The picture house the first town is still building, on the lot kept for it past Peter's shop ({@link TownPlan#SITE}): put up
 * once, in any world whose first town stands, with a load of girders hanging over the footpath. When the story drops them
 * ({@code reborn/Girders}) it is changed for the same building with the iron in the street ({@link #fall}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PictureHouse {
    /** Its drawings, facing north, with the footpath before it as their first rows. */
    static final String STANDING = "town/outside/picture_house", FALLEN = "town/outside/picture_house_fallen";

    /** Where it stands: its first block, and how its drawing is turned. */
    public record Spot(BlockPos origin, Rotation turn) {
        public BlockPos cell(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(turn)); }
        /** A point of the drawing, in blocks from its first block's north-west bottom corner. */
        public Vec3 at(double x, double y, double z) {
            Vec3 in = new Vec3(x - .5, 0, z - .5);
            Vec3 out = switch (turn) {
                case CLOCKWISE_90 -> new Vec3(-in.z, 0, in.x);
                case CLOCKWISE_180 -> new Vec3(-in.x, 0, -in.z);
                case COUNTERCLOCKWISE_90 -> new Vec3(in.z, 0, -in.x);
                default -> in;
            };
            return new Vec3(origin.getX() + .5 + out.x, origin.getY() + y, origin.getZ() + .5 + out.z);
        }
        /** Which way its front looks: at the street. */
        public Direction facing() { return turn.rotate(Direction.NORTH); }
        List<BlockPos> marked(String marker, boolean fallen) {
            List<BlockPos> out = new ArrayList<>();
            String drawing = fallen ? FALLEN : STANDING;
            if (Blueprint.exists(drawing)) for (BlockPos at : Blueprint.load(drawing).markerOffsets(marker)) out.add(cell(at.getX(), at.getY(), at.getZ()));
            return out;
        }
    }

    private PictureHouse() {}

    /** Where it stands or will, or null in a world without the first town. */
    public static @Nullable Spot spot(ServerLevel world) {
        TownPlan plan = FirstTown.plan(world);
        return plan == null ? null : spot(plan);
    }
    static @Nullable Spot spot(TownPlan plan) {
        TownPlan.Site site = plan.held(TownPlan.SITE);
        if (site == null || !Blueprint.exists(STANDING)) return null;
        // It fills the lot, footpath and all: only which corner its first block is in turns with it.
        BlockPos far = new BlockPos(TownPlan.SITE_WIDE - 1, 0, TownPlan.SITE_DEEP - 1).rotate(site.turn());
        return new Spot(new BlockPos(site.box().minX() + Math.max(0, -far.getX()), site.box().minY(), site.box().minZ() + Math.max(0, -far.getZ())), site.turn());
    }

    public static boolean up(ServerLevel world) { return FirstTown.Data.of(world).house; }
    public static boolean fallen(ServerLevel world) { return FirstTown.Data.of(world).fallen; }

    /** Puts it up as soon as the town's ground is there: worlds whose town stood before it was built get it too. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 3) return;
        ServerLevel world = NewWorld.world(event.getServer());
        if (world == null || FirstTown.plan(world) == null) return;
        FirstTown.Data d = FirstTown.Data.of(world);
        if (d.house) return;
        Spot s = spot(world);
        if (s == null || !loaded(world, s)) return;
        put(world, s, STANDING);
        d.house = true;
        d.fallen = false;
        d.setDirty();
    }

    private static boolean loaded(ServerLevel world, Spot s) {
        return VillageTickets.there(world, s.origin, s.cell(TownPlan.SITE_WIDE - 1, 1, TownPlan.SITE_DEEP - 1));
    }

    /**
     * The load comes down ({@code now}), or hangs again (the console, a story told from the start). Only the blocks the two
     * drawings differ in are touched, so nothing anyone has built or taken elsewhere in it is put back. False while it isn't up.
     */
    public static boolean fall(ServerLevel world, boolean now) {
        FirstTown.Data d = FirstTown.Data.of(world);
        Spot s = spot(world);
        if (s == null || !d.house || !loaded(world, s)) return false;
        if (d.fallen == now) return true;
        Map<BlockPos, BlockState> was = states(now ? STANDING : FALLEN), is = states(now ? FALLEN : STANDING);
        for (Map.Entry<BlockPos, BlockState> e : is.entrySet()) {
            BlockState old = was.get(e.getKey());
            if (!e.getValue().equals(old)) set(world, s, e.getKey(), e.getValue());
        }
        d.fallen = now;
        d.setDirty();
        return true;
    }

    /**
     * Every block of a drawing, air included, by its place in it. What only the other drawing puts somewhere isn't there in this
     * one, and is air here: a drawing says nothing about the cells it leaves alone, and the lantern of the barrier round the iron
     * was once left hanging at the runner's head, who went to save Lily on all fours (Jay, December 23, 2026).
     */
    private static Map<BlockPos, BlockState> states(String drawing) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (Blueprint.Cell cell : Blueprint.load(drawing.equals(STANDING) ? FALLEN : STANDING).cells()) out.put(cell.offset().immutable(), Blocks.AIR.defaultBlockState());
        for (Blueprint.Cell cell : Blueprint.load(drawing).cells()) out.put(cell.offset().immutable(), cell.state() == null ? Blocks.AIR.defaultBlockState() : cell.state());
        return out;
    }

    private static void put(ServerLevel world, Spot s, String drawing) {
        // From the ground up, so nothing that stands on something is put down before it.
        states(drawing).entrySet().stream().sorted(java.util.Comparator.comparingInt(e -> e.getKey().getY())).forEach(e -> set(world, s, e.getKey(), e.getValue()));
    }
    private static void set(ServerLevel world, Spot s, BlockPos cell, BlockState state) {
        world.setBlock(s.cell(cell.getX(), cell.getY(), cell.getZ()), state.rotate(s.turn), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    // ------------------------------------------------------------------ the load by itself

    /** The cells of the load as it hangs, and of the chain it hangs by. */
    private static boolean load(BlockPos c) { return c.getX() >= 5 && c.getX() <= 11 && c.getY() >= 9 && c.getY() <= 10 && c.getZ() >= 1 && c.getZ() <= 2 || c.getX() == 8 && c.getY() == 11 && c.getZ() == 2; }

    /** The load is off its rope and drawn falling ({@code client/effects/setpiece/GirdersArt}), or hangs there after all (the scene broke off). */
    public static void hang(ServerLevel world, boolean hangs) {
        Spot s = spot(world);
        if (s == null || !up(world) || fallen(world)) return;
        Map<BlockPos, BlockState> fallen = states(FALLEN);
        states(STANDING).forEach((c, state) -> {
            if (load(c)) set(world, s, c, hangs ? state : Blocks.AIR.defaultBlockState());
            // (A story taken back to before it fell used to leave some of the iron, and the lanterns round it, in the street.)
            else if (hangs && !state.equals(fallen.get(c)) && world.getBlockState(s.cell(c.getX(), c.getY(), c.getZ())) == fallen.get(c).rotate(s.turn)) set(world, s, c, state);
        });
    }

    public enum Seen { STANDING, FALLING, FALLEN, REAL }
    /** What the street and the house look like in {@code seen}, wherever the two drawings differ, by its place in them. {@link Seen#REAL} is whatever the world has, and null. */
    static Map<BlockPos, BlockState> looks(Seen seen) {
        Map<BlockPos, BlockState> was = states(STANDING), is = states(FALLEN), out = new HashMap<>();
        was.forEach((c, state) -> {
            if (!state.equals(is.get(c))) out.put(c, switch (seen) {
                case REAL -> null;
                case STANDING -> state;
                case FALLING -> load(c) ? Blocks.AIR.defaultBlockState() : state;
                case FALLEN -> is.get(c);
            });
        });
        return out;
    }
    /** For {@code p}'s eyes only (the console's showing): the load on its rope, or gone from it, the iron in the street, or what is really there. */
    public static void show(ServerPlayer p, Seen seen) {
        ServerLevel world = p.serverLevel();
        Spot s = spot(world);
        if (s == null) return;
        looks(seen).forEach((c, state) -> {
            BlockPos at = s.cell(c.getX(), c.getY(), c.getZ());
            p.connection.send(new ClientboundBlockUpdatePacket(at, state == null ? world.getBlockState(at) : state.rotate(s.turn)));
        });
    }
}
