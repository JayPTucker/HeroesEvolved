package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** What the photographs of Shade (uitest/NewPowersPreview) set up by hand, from inside its own package. */
public final class ShadePreviewLink {
    private ShadePreviewLink() {}
    /** Every light uncovered, every dusk lifted, nobody under the ground, and all their shadows home. */
    public static void reset(ServerPlayer p) { ShadeService.lost(p); ShadeService.forget(p); Shadows.clear(); Umbra.UMBRA.fill(p); }
    public static void fill(ServerPlayer p) { Umbra.UMBRA.allHome(p); }
    /** The shadow sitting up: both keys together, and they change places. */
    public static void swell(ServerPlayer p) { Umbra.UMBRA.fill(p); Umbra.UMBRA.glow(p, 1.4); Umbra.UMBRA.sync(p, true); }
    /** Left up too long, at once. */
    public static void runsOff(ServerPlayer p) { Umbra.Pool pool = null; for (var each : Umbra.UMBRA.pools()) if (each.player == p) each.surgeAt -= ShadeGeometry.LISTENS + ShadeGeometry.RUNS_BY - 4; }
    /** Where the runaway has got to. */
    public static void tread(ServerPlayer p) {
        Runaway run = Casts.running(p, Runaway.class);
        if (run != null) p.teleportTo(run.at().x, run.at().y, run.at().z);
    }
    public static void dusk(ServerPlayer p, double radius, int ticks) { Dusk.lay(p, p.position(), radius, ticks); }
    public static void cover(ServerPlayer p, BlockPos at) { Lights.cover(p, at, ShadeGeometry.COVERED); }
    /** A blow by {@code foe}, to see what happens to it. */
    public static void blow(ServerPlayer p, net.minecraft.world.entity.Entity foe) { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack((LivingEntity) foe), 6); }
    public static void flash(ServerPlayer p, net.minecraft.world.phys.Vec3 at) { Under.flash(p.serverLevel(), at, 8, null); }
}
