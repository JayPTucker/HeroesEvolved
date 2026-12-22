package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.WaymarkPayload;
import com.jayptucker.heroesevolved.network.WorldcutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntPredicate;

/** The waymarks standing near, and the places anyone near is choosing between; drawn by {@code setpiece/WorldwalkingBody}. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientWaymarks {
    public record Mark(int id, Vec3 at, long since, long gone) {}
    /** One who is choosing: since when, and since when they have meant {@code picked}. */
    public record Choosing(float yaw, int[] colours, int picked, long since, long meant) {}

    private static final Map<Integer, Mark> MARKS = new HashMap<>();
    private static final Map<Integer, Choosing> CHOOSING = new HashMap<>();

    private ClientWaymarks() {}

    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void accept(WaymarkPayload p) {
        if (p.gone()) { MARKS.computeIfPresent(p.id(), (id, m) -> new Mark(id, m.at, m.since, now())); return; }
        BlockPos at = p.at();
        MARKS.put(p.id(), new Mark(p.id(), new Vec3(at.getX() + .5, at.getY(), at.getZ() + .5), p.fresh() ? now() : now() - 100, Long.MAX_VALUE));
    }
    public static void accept(WorldcutPayload p) {
        if (p.colours().length == 0) { CHOOSING.remove(p.body()); return; }
        Choosing was = CHOOSING.get(p.body());
        CHOOSING.put(p.body(), new Choosing(p.yaw(), p.colours(), p.picked(), was == null ? now() : was.since, was == null || was.picked != p.picked() ? now() : was.meant));
    }

    public static Collection<Mark> marks() { long now = now(); MARKS.values().removeIf(m -> m.gone != Long.MAX_VALUE && now - m.gone > 20); return MARKS.values(); }
    public static Map<Integer, Choosing> choosing() { return CHOOSING; }
    public static boolean any() { return !MARKS.isEmpty() || !CHOOSING.isEmpty(); }
    /** Whoever {@code choosing} no longer holds of (they are gone or have let go) is dropped. */
    public static void keep(IntPredicate choosing) { CHOOSING.keySet().removeIf(id -> !choosing.test(id)); }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) { MARKS.clear(); CHOOSING.clear(); } }
}
