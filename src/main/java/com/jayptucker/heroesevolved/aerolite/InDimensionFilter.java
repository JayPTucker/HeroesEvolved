package com.jayptucker.heroesevolved.aerolite;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * {@code heroesevolved:in_dimension}: a placed feature's filter that passes only in one dimension. Biomes are shared
 * between dimensions (the new world's End uses vanilla's End biomes), so a biome modifier alone can't keep a feature out
 * of the vanilla End; this can. Aerolite ore uses it for {@code heroesevolved:new_end}:
 * <pre>{ "type": "heroesevolved:in_dimension", "dimension": "heroesevolved:new_end" }</pre>
 */
public final class InDimensionFilter extends PlacementFilter {
    public static final MapCodec<InDimensionFilter> CODEC = ResourceKey.codec(Registries.DIMENSION)
            .fieldOf("dimension").xmap(InDimensionFilter::new, filter -> filter.dimension);

    private final ResourceKey<Level> dimension;

    public InDimensionFilter(ResourceKey<Level> dimension) {
        this.dimension = dimension;
    }

    public ResourceKey<Level> dimension() {
        return dimension;
    }

    /** The answer, for a level by its key: what {@link #shouldPlace} asks of the level being decorated. */
    public boolean passes(ResourceKey<Level> level) {
        return dimension.equals(level);
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        return passes(context.getLevel().getLevel().dimension());
    }

    @Override
    public PlacementModifierType<?> type() {
        return AeroliteItems.IN_DIMENSION.get();
    }
}
