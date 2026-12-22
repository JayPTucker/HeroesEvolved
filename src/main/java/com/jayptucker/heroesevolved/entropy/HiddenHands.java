package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Cell;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/** What an old hand can do besides: the hidden techniques found by touching the right thing. */
public final class HiddenHands {
    private record Spot(ServerLevel level, BlockPos pos) {}
    private record Stuck(ServerPlayer owner, BlockState state, long until) {}
    private static final Map<Spot, Stuck> SEIZED = new HashMap<>();
    /** What one more step of years does to a block; copper asks vanilla. */
    private static final Map<String, String> OLDER = Map.ofEntries(Map.entry("cobblestone", "mossy_cobblestone"), Map.entry("stone_bricks", "mossy_stone_bricks"),
            Map.entry("mossy_stone_bricks", "cracked_stone_bricks"), Map.entry("deepslate_bricks", "cracked_deepslate_bricks"), Map.entry("deepslate_tiles", "cracked_deepslate_tiles"),
            Map.entry("nether_bricks", "cracked_nether_bricks"), Map.entry("polished_blackstone_bricks", "cracked_polished_blackstone_bricks"), Map.entry("cobblestone_stairs", "mossy_cobblestone_stairs"),
            Map.entry("cobblestone_slab", "mossy_cobblestone_slab"), Map.entry("cobblestone_wall", "mossy_cobblestone_wall"), Map.entry("stone_brick_stairs", "mossy_stone_brick_stairs"),
            Map.entry("stone_brick_slab", "mossy_stone_brick_slab"), Map.entry("stone_brick_wall", "mossy_stone_brick_wall"), Map.entry("polished_deepslate", "cobbled_deepslate"), Map.entry("smooth_stone", "stone"), Map.entry("stone", "cobblestone"));
    private static final String DUD = "heroesevolved_dud";
    private static final int STUCK = 1200;

    private HiddenHands() {}

    /** A block one step older for good, or null if it has no older self. */
    static BlockState older(BlockState state) {
        if (state.getBlock() instanceof WeatheringCopper) return WeatheringCopper.getNext(state.getBlock()).map(b -> b.withPropertiesOf(state)).orElse(null);
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String to = id.getNamespace().equals("minecraft") ? OLDER.get(id.getPath()) : null;
        if (to == null) return null;
        Block next = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(to));
        return next == Blocks.AIR ? null : next.withPropertiesOf(state);
    }

    static boolean moves(BlockState state) { return state.getBlock() instanceof LeverBlock || state.getBlock() instanceof PistonBaseBlock || state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock; }

    /** A touch that wants no streak: something that has only to be touched. */
    static boolean free(ServerPlayer p) {
        if (bomb(p) != null) return true;
        BlockHitResult on = Handprint.wall(p);
        if (on == null) return false;
        BlockState state = p.level().getBlockState(on.getBlockPos());
        return state.getBlock() instanceof BrushableBlock || p.isShiftKeyDown() && (moves(state) || p.getMainHandItem().isEmpty() && older(state) != null);
    }

    /** Lit TNT or a grenade under the hand. */
    private static Entity bomb(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(EntropyGeometry.REACH + 1), e -> e instanceof PrimedTnt || e instanceof net.minecraft.world.entity.projectile.Projectile && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().contains("grenade")))
            if (e.getBoundingBox().inflate(.4).clip(eye, eye.add(aim.scale(EntropyGeometry.REACH + 1))).isPresent() || e.distanceTo(p) < 1.6) return e;
        return null;
    }

    /** A hand on something that isn't a foe. True if it was one of these. */
    static boolean touch(ServerPlayer p) {
        Entity bomb = bomb(p);
        if (bomb != null) { Techniques.find(p, NewPowers.ENTROPY, "dud"); pose(p, ArmPose.ENT_PRINT, 12); dud(p, bomb); return true; }
        BlockHitResult on = Handprint.wall(p);
        if (on == null) return false;
        ServerLevel level = p.serverLevel();
        BlockPos pos = on.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BrushableBlock && level.getBlockEntity(pos) instanceof BrushableBlockEntity bones && WorldMutationPolicy.mayUse(p, level, pos)) {
            Techniques.find(p, NewPowers.ENTROPY, "old_bones");
            pose(p, ArmPose.ENT_CRUMBLE, 16);
            for (int i = 0; i < 12; i++) if (bones.brush(level.getGameTime() + i * 10L, p, on.getDirection())) break;
            show(p, Piece.ENT_POWDER, Vec3.atCenterOf(pos), Vec3.atCenterOf(pos).add(0, 1, 0), .7, null);
            sound(p, Vec3.atCenterOf(pos), SoundEvents.SAND_BREAK, 1, .7F);
            return true;
        }
        if (!p.isShiftKeyDown()) return false;
        if (moves(state)) return seize(p, pos, state);
        if (!p.getMainHandItem().isEmpty()) return false;
        BlockState next = older(state);
        if (next == null || !Surfaces.theirs(p, level, pos)) return false;
        if (!WorldMutationPolicy.canEdit(p, level, pos) || !level.setBlock(pos, next, 3)) return true;
        Techniques.find(p, NewPowers.ENTROPY, "weathering");
        pose(p, ArmPose.ENT_QUIET, 12);
        show(p, Piece.ENT_WEATHER, Vec3.atCenterOf(pos), Vec3.atCenterOf(pos).add(0, 1, 0), 1, null, Block.getId(next));
        sound(p, Vec3.atCenterOf(pos), SoundEvents.COPPER_BULB_TURN_OFF, 1, .6F);
        return true;
    }

    // ---- Seized Up

    private static boolean seize(ServerPlayer p, BlockPos pos, BlockState state) {
        if (!WorldMutationPolicy.mayUse(p, p.serverLevel(), pos)) return true;
        Techniques.find(p, NewPowers.ENTROPY, "seized_up");
        pose(p, ArmPose.ENT_QUIET, 12);
        List<BlockPos> both = state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                ? List.of(pos, pos.relative(state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)) : List.of(pos);
        List<Cell> cells = new java.util.ArrayList<>();
        for (BlockPos at : both) {
            BlockState there = p.serverLevel().getBlockState(at);
            SEIZED.put(new Spot(p.serverLevel(), at.immutable()), new Stuck(p, there, p.serverLevel().getGameTime() + STUCK));
            cells.add(new Cell(at.immutable(), 2, there));
        }
        Vec3 c = Vec3.atCenterOf(pos);
        AgedBlocksPayload.send(p.serverLevel(), new AgedBlocksPayload(Surfaces.id(), Kind.CRUST, c, STUCK, cells));
        sound(p, c, SoundEvents.IRON_DOOR_CLOSE, 1, .4F);
        return true;
    }
    public static boolean seized(ServerLevel level, BlockPos pos) { return !SEIZED.isEmpty() && SEIZED.containsKey(new Spot(level, pos)); }

    /** Whatever moves it, it is back where it was: redstone, a villager, a button at the far end of the wire. */
    static void tick(MinecraftServer server) {
        if (SEIZED.isEmpty()) return;
        SEIZED.entrySet().removeIf(e -> {
            ServerLevel level = e.getKey().level;
            if (level.getGameTime() > e.getValue().until) return true;
            if (!level.hasChunkAt(e.getKey().pos)) return false;
            BlockState now = level.getBlockState(e.getKey().pos), was = e.getValue().state;
            if (!now.is(was.getBlock())) return true;
            if (!now.equals(was)) { level.setBlock(e.getKey().pos, was, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); level.playSound(null, e.getKey().pos, SoundEvents.CHAIN_HIT, net.minecraft.sounds.SoundSource.BLOCKS, .8F, .6F); }
            return false;
        });
    }

    // ---- Dud, Act Your Age, Rust Out

    static void dud(ServerPlayer p, Entity bomb) {
        Vec3 at = bomb.getBoundingBox().getCenter();
        show(p, Piece.ENT_DUD, at, at.add(0, 1, 0), 2, null, 2);
        sound(p, at, SoundEvents.FIRE_EXTINGUISH, .7F, .6F);
        sound(p, at, SoundEvents.SAND_FALL, 1, 1.2F);
        if (bomb instanceof Creeper creeper) creeper.getPersistentData().putBoolean(DUD, true);
        else bomb.discard();
    }
    /** Whether this has been in there for years: it coughs instead. */
    static boolean isDud(Entity bomb) { return bomb != null && bomb.getPersistentData().getBoolean(DUD); }

    /** What a print does to certain monsters besides. */
    static void printed(ServerPlayer p, LivingEntity t) {
        if (t instanceof Creeper creeper && (creeper.getSwellDir() > 0 || creeper.isIgnited()) && !isDud(creeper)) { Techniques.find(p, NewPowers.ENTROPY, "dud"); dud(p, creeper); }
        if (t instanceof Zombie zombie && zombie.isBaby()) {
            Techniques.find(p, NewPowers.ENTROPY, "act_your_age");
            zombie.setBaby(false);
            show(p, Piece.ENT_WEATHER, zombie.position().add(0, 1, 0), zombie.position().add(0, 2, 0), 1.6, zombie);
            sound(p, zombie.position(), SoundEvents.ZOMBIE_AMBIENT, 1, .6F);
        }
    }

    /** Rust Out: the rust drawn out of a cracked iron golem. It remembers. */
    static boolean rustOut(ServerPlayer p) {
        if (!(com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(p, 5, e -> e instanceof IronGolem) instanceof IronGolem golem) || golem.getHealth() >= golem.getMaxHealth() * .76) return false;
        Techniques.find(p, NewPowers.ENTROPY, "rust_out");
        pose(p, ArmPose.ENT_TAKE, 22);
        show(p, Piece.ENT_DRAW, golem.position().add(0, 1.6, 0), p.position().add(0, 1.2, 0), 2, p, golem.getId());
        golem.setHealth(golem.getMaxHealth());
        golem.setPlayerCreated(true);
        golem.setTarget(null);
        Places.lift(golem);
        Grey.GREY.give(p, 2, false);
        sound(p, golem.position(), SoundEvents.IRON_GOLEM_REPAIR, 1, .7F);
        return true;
    }

    static void forget(ServerPlayer p) { SEIZED.values().removeIf(s -> s.owner == p); }
    static void clear() { SEIZED.clear(); }
}
