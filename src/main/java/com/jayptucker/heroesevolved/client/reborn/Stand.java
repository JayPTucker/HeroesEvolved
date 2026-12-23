package com.jayptucker.heroesevolved.client.reborn;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.List;

/**
 * Where a film's lens stands for a shot from far off out of doors. What grows round a building is different in every world: one
 * place that was open ground in the first is the inside of a spruce in the next. So such a shot names several stands, the best
 * first, and the first with nothing in front of it is taken, once, as the film begins.
 */
final class Stand {
    private Stand() {}

    /**
     * The first of {@code stands} that sees all it must (or, with none, the one that sees most). Each is where the lens starts,
     * where it ends, and then everything it has to see from both.
     */
    static int clear(ClientLevel level, List<Vec3[]> stands) {
        int best = 0, least = Integer.MAX_VALUE;
        for (int i = 0; i < stands.size() && least > 0; i++) {
            Vec3[] s = stands.get(i);
            int hidden = 0;
            for (int from = 0; from < 2; from++) for (int to = 2; to < s.length; to++)
                if (level.clip(new ClipContext(s[from], s[to], ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() != HitResult.Type.MISS) hidden++;
            if (hidden < least) { least = hidden; best = i; }
        }
        return best;
    }
}
