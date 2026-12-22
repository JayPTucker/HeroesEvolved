package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Fight;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.*;

/**
 * What Sylar does between moves in the frozen city: he never stands and waits. He keeps his sword's reach and a little more
 * between you, walks round you with it up, one way and then the other, now and then comes straight at you, gives ground when
 * you crowd him, runs when you do, and goes for anyone who stops to eat, drink or lift a friend. It is Peter's circling
 * (story/companion/CompanionEntity: a side to go round by, changed when a wall stops it) on the boss's side.
 * The walking itself is the shared duel's ({@code combat/duel/Duel.circle}).
 */
final class FrozenCityFootwork {
    private FrozenCityFootwork() {}

    /** One tick of it, while he rests. */
    static void tick(Fight f, List<ServerPlayer> fighters) {
        if (f.perch != null) { f.sylar.getNavigation().stop(); return; }
        ServerPlayer near = f.nearest();
        double best = near == null ? Double.MAX_VALUE : near.distanceTo(f.sylar);
        ServerPlayer holder = f.holder();
        // On the avenue he wants the holder: he presses toward them (up toward the breach, mostly) whenever nobody stands in
        // his way, to his ground's edge if they are off it.
        if (f.phase == 2 && holder != null && best > 10) {
            Vec3 to = holder.position();
            if (!within(2, to, 0)) { Vec3 edge = edgeToward(2, to); to = new Vec3(edge.x, to.y, edge.z); }
            f.sylar.getNavigation().moveTo(to.x, to.y, to.z, 1.15);
            return;
        }
        if (near != null) f.circle(near, KEEPS - (f.phase - 1) * 0.6, 0.1 + 0.015 * f.phase, RUNS);
    }

    /**
     * Someone eating or drinking within his reach: he comes at once ({@link FrozenCityBlade#DRAWN} or
     * {@link FrozenCityBlade#ABOVE}), still telegraphed, and not again for {@link FrozenCityGeometry#GREED_EVERY}.
     */
    static void greed(Fight f, List<ServerPlayer> fighters) {
        if (f.greed(fighters, LEAP_FAR, GREED_EVERY)) f.rest = Math.min(f.rest, 2);
    }
}
