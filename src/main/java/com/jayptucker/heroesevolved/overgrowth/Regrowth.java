package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Burnt land comes back: round whatever ripens, bare earth under an open sky turns to grass again, and what stood dead in
 * it flowers. It undoes only what {@code hazard/Scorch} and {@code flare/FlareLand} do (grass to dirt, plants to dead
 * bushes), a few columns a tick, and only where its planter may build. Ground that only stands there for a while (a
 * Worldwalker's borrowed earth) is nobody's burnt land.
 */
final class Regrowth {
    /** Bare ground that was grass before something burnt it ({@code tags/block/burnt_ground}). */
    private static final TagKey<Block> BURNT = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "burnt_ground"));
    private static final BlockState[] FLOWERS = {Blocks.SHORT_GRASS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.FERN.defaultBlockState(),
            Blocks.DANDELION.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(), Blocks.PINK_TULIP.defaultBlockState()};

    private Regrowth() {}

    static void round(ServerPlayer p, Vec3 at, double radius) {
        ServerLevel level = p.serverLevel();
        BlockPos middle = BlockPos.containing(at);
        int r = (int) Math.ceil(radius);
        List<BlockPos> burnt = new ArrayList<>();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (x * x + z * z > radius * radius || !level.hasChunkAt(middle.offset(x, 0, z))) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, middle.offset(x, 0, z)).below();
            if (Math.abs(top.getY() - at.y) < 6 && level.getBlockState(top).is(BURNT) && !TemporaryBlocks.isTemporary(level, top) && WorldMutationPolicy.mayAffect(p, level, top)) burnt.add(top);
        }
        if (burnt.isEmpty()) return;
        burnt.sort(Comparator.comparingDouble(b -> b.distSqr(middle)));
        Casts.start(new Casts.Cast(p, NewPowers.OVERGROWTH) {
            private int i;
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                for (int n = 0; n < 2 && i < burnt.size(); n++, i++) {
                    BlockPos earth = burnt.get(i), over = earth.above();
                    if (!level.getBlockState(earth).is(BURNT) || TemporaryBlocks.isTemporary(level, earth)) continue;
                    BlockState above = level.getBlockState(over);
                    if (!above.isAir() && !above.canBeReplaced() || !above.getFluidState().isEmpty() || !WorldMutationPolicy.place(p, level, earth, Blocks.GRASS_BLOCK.defaultBlockState())) continue;
                    if (above.is(Blocks.DEAD_BUSH) || above.isAir() && p.getRandom().nextInt(4) == 0) {
                        BlockState flower = FLOWERS[p.getRandom().nextInt(FLOWERS.length)];
                        if (flower.canSurvive(level, over)) level.setBlock(over, flower, 3);
                    }
                    if (i % 3 == 0) OvergrowthService.show(p, Piece.OG_GREEN, Vec3.atBottomCenterOf(over), Vec3.atBottomCenterOf(over).add(0, 1, 0), 1, null);
                    if (i % 6 == 0) OvergrowthService.sound(p, Vec3.atCenterOf(over), SoundEvents.GRASS_PLACE, .8F, 1.1F);
                }
                return i < burnt.size();
            }
        });
    }
}
