package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import net.minecraft.world.entity.Entity;

/**
 * Whether what they are looking at is one of the men Sylar makes of himself in the End ({@code InheritanceCopies}) and not him. A
 * Space-Time user can tell: a copy never lived, so there is no second in it to take ({@code time/Seconds}), and The Other You will go
 * for one.
 */
public final class SylarCopies {
    private SylarCopies() {}

    public static boolean is(Entity entity) { return entity instanceof SylarEntity sylar && sylar.copy(); }
}
