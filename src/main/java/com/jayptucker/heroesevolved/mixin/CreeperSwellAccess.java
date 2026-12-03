package com.jayptucker.heroesevolved.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A creeper's fuse, so an awakening can hold it, Space-Time run it backwards, and cold put it out. */
@Mixin(Creeper.class)
public interface CreeperSwellAccess {
    @Accessor("swell") int heroesEvolved$swell();
    @Accessor("swell") void heroesEvolved$setSwell(int swell);
    @Accessor("oldSwell") void heroesEvolved$setOldSwell(int swell);
    @Accessor("maxSwell") int heroesEvolved$maxSwell();
    @Accessor("explosionRadius") int heroesEvolved$explosionRadius();
    /** Flint and steel's lit fuse, which forces the swell up every tick until it is cleared. */
    @Accessor("DATA_IS_IGNITED") static EntityDataAccessor<Boolean> heroesEvolved$ignited() { throw new AssertionError(); }
}
