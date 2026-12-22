package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Footprints that go on rotting (Old Ground sprinting, and Gone Grey wherever it walks). */
final class GroundSteps extends Casts.Cast {
    private Vec3 last;
    private int foot;
    GroundSteps(ServerPlayer p) { super(p, NewPowers.ENTROPY); EntropyService.flag(p, EntropyService.STEPPING, true); }

    @Override protected boolean tick() {
        if (p.onGround() && (last == null || last.distanceToSqr(p.position()) > 1.2)) {
            last = p.position();
            step(p, EntropyGeometry.GROUND);
            if (foot++ % 3 == 0) EntropyService.sound(p, last, net.minecraft.sounds.SoundEvents.ROOTED_DIRT_STEP, .6F, .6F);
        }
        return age < EntropyGeometry.STEPS;
    }
    @Override protected void end() { EntropyService.flag(p, EntropyService.STEPPING, false); }

    /** One print: the block under them, and what it reaches a moment later. */
    static void step(ServerPlayer p, int life) {
        Map<BlockPos, Integer> cells = new HashMap<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (Math.abs(x) + Math.abs(z) == 2) continue;
            BlockPos top = EntropyGeometry.surface(p.serverLevel(), p.getBlockX() + x, p.getY(), p.getBlockZ() + z, 1, 2);
            if (top != null && !Surfaces.old(p.serverLevel(), top, p)) cells.put(top, x == 0 && z == 0 ? 0 : 9);
        }
        if (!cells.isEmpty()) Surfaces.lay(p, p.position(), cells, life);
    }
}
