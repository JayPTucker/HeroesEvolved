package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSky;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;

/**
 * The new world's moon keeps its own Eclipse's month: thin to nothing before that sun goes dark, full half way to the next.
 * Both worlds are the same kind of dimension, so {@link EclipseMoonPhaseMixin}, which only knows the kind, can't tell them
 * apart; this asks the level. Every other level answers as vanilla does.
 */
@Mixin(Level.class)
public abstract class MoonByWorldMixin implements LevelAccessor {
    @Override
    public int getMoonPhase() {
        return EclipseSky.over((Level) (Object) this) == EclipseSky.NEW
                ? EclipseCalendar.moonPhase(EclipseSky.NEW, dayTime()) : dimensionType().moonPhase(dayTime());
    }

    @Override
    public float getMoonBrightness() {
        return DimensionType.MOON_BRIGHTNESS_PER_PHASE[getMoonPhase()];
    }
}
