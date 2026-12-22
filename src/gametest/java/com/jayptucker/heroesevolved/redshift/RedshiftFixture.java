package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.newpower.NewHero;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Puts a test's Redshift where a run would have left them: standing at the end of a road, with images down it. */
public final class RedshiftFixture {
    private RedshiftFixture() {}

    private static int next;
    private static final java.util.Map<GameTestHelper, java.util.List<ChunkPos>> FIELDS = new java.util.HashMap<>();

    /**
     * Stands the heroes on open ground far from every arena, 32 blocks apart, with a hundred blocks clear before and behind:
     * an arena is twelve blocks across and walled with barriers, and this power runs further than that. Call it before
     * anything is put beside them, and {@link #leave} at the end.
     */
    public static void field(GameTestHelper h, NewHero... heroes) {
        ServerLevel level = h.getLevel();
        int x0 = 16000 + 512 * next++, z0 = 1000;
        java.util.List<ChunkPos> held = new java.util.ArrayList<>();
        for (int x = (x0 - 16) >> 4; x <= (x0 + 32 * heroes.length) >> 4; x++) for (int z = (z0 - 104) >> 4; z <= (z0 + 104) >> 4; z++) {
            level.setChunkForced(x, z, true);
            held.add(new ChunkPos(x, z));
        }
        FIELDS.put(h, held);
        // Chunks load by the clock on the wall, and a test server burns its ticks far faster than that.
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
        java.util.function.BooleanSupplier ready = () -> held.stream().allMatch(c -> level.isPositionEntityTicking(c.getMiddleBlockPosition(0)));
        level.getServer().managedBlock(() -> {
            if (ready.getAsBoolean() || System.nanoTime() >= deadline) return true;
            level.getChunkSource().pollTask();
            return false;
        });
        h.assertTrue(ready.getAsBoolean(), "Fixture: the field never loaded");
        for (int i = 0; i < heroes.length; i++) {
            int x = x0 + 32 * i;
            heroes[i].p.setPos(x + .5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z0), z0 + .5);
            Run.of(heroes[i].p).last = heroes[i].p.position();
        }
    }
    public static void leave(GameTestHelper h) {
        java.util.List<ChunkPos> held = FIELDS.remove(h);
        if (held != null) for (ChunkPos c : held) h.getLevel().setChunkForced(c.x, c.z, false);
    }

    /** They ran {@code blocks} from straight ahead of them to where they stand now, past whoever is there. */
    public static void ran(NewHero hero, double blocks) { along(hero, hero.p.position().add(0, 0, blocks), hero.p.position()); }

    /** They ran through these points, the last of which is where they stand; an image every four blocks. */
    public static void along(NewHero hero, Vec3... points) {
        Run.Runner r = Run.of(hero.p);
        r.road.dark();
        r.road = new Road(hero.p);
        r.imageAt = -100;
        // Flat out: an image left at a walk is half as strong.
        Run.quicken(hero.p, 1);
        r.carried = 0;
        for (int i = 1; i < points.length; i++) {
            Vec3 a = points[i - 1], d = points[i].subtract(a);
            for (double s = 0; s <= d.length(); s += .5) {
                Vec3 at = a.add(d.normalize().scale(Math.min(s, d.length())));
                r.road.step(at, RedshiftGeometry.yaw(d), (float) (r.phase += .36), 1, false);
                if (r.road.length() - r.imageAt >= RedshiftGeometry.SPACING) Run.leave(hero.p);
            }
            r.way = d.normalize();
        }
        r.road.step(points[points.length - 1], hero.p.getYRot(), (float) r.phase, 1, false);
        r.last = hero.p.position();
        r.quiet = 7;
    }
}
