package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ticks.ScheduledTick;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Block ticks in bent time, so a field changes the place's own clock and not only its creatures'. Machines (block
 * entities, {@code BlockEntityStallMixin}) and random ticks (growth, fire spreading, leaves, {@code TimeBlockTicksMixin})
 * skip by {@link TimeFlow#skips}. A scheduled tick (flowing water and lava, redstone, observers) can't be skipped, since
 * vanilla forgets one once it runs, so it is pushed back instead: set inside a slowed field, its delay is stretched to
 * {@code n} times ({@link #stretch}, {@code TimeLevelTicksMixin}); come due where time is stopped, it is set again for
 * the next tick ({@link #held}) until time runs, when everything held goes on at once.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeBlocks {
    private TimeBlocks() {}

    /** Ticks set inside a slowed field wait {@code n} times as long; anywhere else they are left as they are. */
    public static <T> ScheduledTick<T> stretch(ServerLevel level, ScheduledTick<T> tick) {
        int interval = TimeFlow.interval(level, tick.pos().getX() + 0.5, tick.pos().getZ() + 0.5);
        if (interval <= 1) return tick;
        long now = level.getLevelData().getGameTime(), delay = tick.triggerTick() - now;
        if (delay <= 0) return tick;
        return new ScheduledTick<>(tick.type(), tick.pos(), now + delay * interval, tick.priority(), tick.subTickOrder());
    }

    /** Whether a scheduled tick coming due at {@code pos} must wait: time is stopped there. */
    public static boolean held(ServerLevel level, BlockPos pos) {
        return TimeFlow.interval(level, pos.getX() + 0.5, pos.getZ() + 0.5) == 0;
    }

    /** Each world's tick lists learn whose they are, so a tick set in them can ask where it is. */
    @SubscribeEvent
    public static void load(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        // Another mod may swap in tick lists of its own: those are left on their own clock rather than crash.
        if (level.getBlockTicks() instanceof TimeTicksOwner blocks) blocks.heroesevolved$own(level);
        if (level.getFluidTicks() instanceof TimeTicksOwner fluids) fluids.heroesevolved$own(level);
    }

    /** Implemented on vanilla's tick lists by {@code TimeLevelTicksMixin}. */
    public interface TimeTicksOwner {
        void heroesevolved$own(ServerLevel level);
    }
}
