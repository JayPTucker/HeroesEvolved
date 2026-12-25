package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.turning.Turning;
import net.minecraft.Util;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

/** Which of the Bureau's Noondays the story means: the one nearest the first town, where the survey men work. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Noonday {
    private static OutpostStructure.@Nullable Site site;
    /** Looked for once and not found: looking is slow, so not again until the world is opened again. */
    private static boolean none;

    private Noonday() {}

    /** Where it stands and which way it is turned, or null (no first town here, or no Noonday within reach of it). */
    public static OutpostStructure.@Nullable Site site(MinecraftServer server) {
        if (site != null || none) return site;
        ServerLevel world = NewWorld.world(server);
        var plan = world == null ? null : FirstTown.plan(world);
        if (plan == null) return null;
        site = Turning.noonday(world, plan.bell());
        none = site == null;
        return site;
    }

    /** Looks for it now, the first town just chosen ({@link FirstTown#ready}): the answer is kept, so nobody waits for it later. */
    public static void look(MinecraftServer server) {
        forget();
        long began = Util.getMillis();
        site(server);
        HeroesEvolved.LOGGER.info("The story's Noonday is {}, found in {} ms", site == null ? "nowhere near" : "at " + site.origin().toShortString(), Util.getMillis() - began);
    }
    /** Whether asking where it is takes no looking (tests). */
    public static boolean known() { return site != null || none; }

    /** The middle of its tower, where the tracker's needle ends. */
    static @Nullable GlobalPos tower(MinecraftServer server) {
        OutpostStructure.Site s = site(server);
        return s == null ? null : GlobalPos.of(NewWorld.world(server).dimension(), net.minecraft.core.BlockPos.containing(com.jayptucker.heroesevolved.turning.NoonGeometry.tower(s)));
    }

    /** For tests, and for a world that has just been changed under it. */
    public static void forget() { site = null; none = false; }
    /** For tests: the story means this one. */
    static void stands(OutpostStructure.Site at) { site = at; none = false; }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { forget(); }
}
