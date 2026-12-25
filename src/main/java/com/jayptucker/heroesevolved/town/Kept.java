package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * What the first town keeps for the story: nobody in town sleeps or works in the lab or the general store (a smith once
 * took the shop for its grindstone), the store's doors are locked until it is opened ({@link FirstTown#openShop}), and no
 * tree stands behind the lab's kitchen wall.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Kept {
    /** How far behind the kitchen the trees are felled, in blocks, and how far to either side of the line over his chair. */
    static final int YARD = 40, YARD_HALF = 7;
    private static final List<MemoryModuleType<GlobalPos>> CLAIMS = List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE, MemoryModuleType.POTENTIAL_JOB_SITE);

    private Kept() {}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 40 != 17) return;
        ServerLevel world = NewWorld.world(event.getServer());
        TownPlan plan = world == null ? null : FirstTown.plan(world);
        if (plan == null) return;
        keep(world, plan);
        FirstTown.Data d = FirstTown.Data.of(world);
        if (!d.yard && yard(world, plan)) { d.yard = true; d.setDirty(); }
    }

    static BoundingBox box(TownPlan plan, TownPlan.Lot lot) { return plan.box(lot.rect(), lot.ground(), lot.ground() + 24); }

    /** Takes every bed and place of work in the two of them, so nobody in town claims one, and frees whoever has. */
    static void keep(ServerLevel world, TownPlan plan) {
        for (TownPlan.Design design : List.of(TownPlan.LAB, TownPlan.STORE)) {
            TownPlan.Lot lot = plan.lot(design);
            if (lot == null) continue;
            BoundingBox box = box(plan, lot);
            if (!VillageTickets.there(world, new BlockPos(box.minX(), 0, box.minZ()), new BlockPos(box.maxX(), 0, box.maxZ()))) continue;
            PoiManager poi = world.getPoiManager();
            for (int i = 0; i < 64 && poi.take(t -> true, (t, at) -> box.isInside(at), box.getCenter(), 40).isPresent(); i++) { /* each is held for good */ }
            for (Villager v : world.getEntitiesOfClass(Villager.class, AABB.of(box).inflate(96))) for (MemoryModuleType<GlobalPos> claim : CLAIMS) {
                var brain = v.getBrain();
                if (!brain.hasMemoryValue(claim)) continue;
                GlobalPos at = brain.getMemory(claim).orElse(null);
                if (at != null && at.dimension() == world.dimension() && box.isInside(at.pos())) brain.eraseMemory(claim);
            }
        }
    }

    /** Fells what grows behind the lab's kitchen, once, as soon as its land is there: past that wall is only sky. */
    static boolean yard(ServerLevel world, TownPlan plan) {
        Observatory.Dome dome = Observatory.in(plan);
        if (dome == null) return true;
        int middle = (LabWall.FROM[0] + LabWall.TO[0]) / 2, from = LabWall.TO[2], edge = YARD_HALF + 6;
        BlockPos a = dome.cell(middle - edge, 0, from), b = dome.cell(middle + edge, 0, from + YARD + 6);
        if (!VillageTickets.there(world, a, b)) return false;
        // What is left of a tree cut at the edge falls by itself: it is looked at last, when its trunk is gone.
        for (boolean fell : new boolean[] {true, false}) for (int x = -edge; x <= edge; x++) for (int z = 0; z <= YARD + 6; z++) {
            boolean in = Math.abs(x) <= YARD_HALF && z <= YARD;
            BlockPos at = dome.cell(middle + x, 0, from + z);
            if (in != fell || plan.onStreet(at.getX(), at.getZ())) continue;
            BlockPos c = plan.in(at.getX(), at.getZ());
            if (plan.lots().stream().anyMatch(l -> l.design() != null && l.rect().holds(c.getX(), c.getZ()))) continue;
            TownGround.trees(world, at.getX(), at.getZ(), TownGround.surface(world, at.getX(), at.getZ()), in ? 0 : TownGround.TREES + 1,
                    tree -> world.setBlock(tree, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }
        return true;
    }

    /** Whether {@code at} is a door of the general store, and it is still shut. */
    static boolean shut(ServerLevel world, BlockPos at) {
        TownPlan plan = FirstTown.plan(world);
        if (plan == null || FirstTown.shopOpen(world) || !(world.getBlockState(at).getBlock() instanceof DoorBlock)) return false;
        TownPlan.Lot store = plan.lot(TownPlan.STORE);
        return store != null && box(plan, store).isInside(at);
    }

    @SubscribeEvent
    public static void door(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel world) || !shut(world, event.getPos())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        event.getEntity().displayClientMessage(Component.translatable("newworld.heroesevolved.shop.shut"), true);
    }
}
