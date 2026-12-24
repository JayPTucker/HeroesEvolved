package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.cutscene.SteadyClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * The clock every film runs on: this level's, without the server's corrections in it ({@link SteadyClock}), and never in a
 * float until a film's own start is taken off it. Ask {@link #since} for the ticks since a start tick the server gave, or
 * since one from {@link #tick}. Never {@code getGameTime() + partial - start}: a long plus a float is a float.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FilmClock {
    private static final SteadyClock CLOCK = new SteadyClock();
    private static ClientLevel level;

    private FilmClock() {}

    /** Before anything in the frame asks what time it is. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void frame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (level != mc.level) { level = mc.level; CLOCK.reset(); }
        if (level != null) CLOCK.frame(level.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(true));
    }

    /** The server's word on the time, as it is taken ({@code mixin/FilmClockMixin}). */
    public static void set(ClientLevel of, long from, long to) { if (of == level) CLOCK.set(from, to); }

    /** The time by it, {@code partial} into this tick; 0 with no level. */
    public static double now(float partial) {
        ClientLevel here = Minecraft.getInstance().level;
        return here == null ? 0 : here == level ? CLOCK.at(here.getGameTime() + (double) partial) : here.getGameTime() + (double) partial;
    }

    /** Ticks since {@code start}. */
    public static float since(double start, float partial) { return (float) (now(partial) - start); }

    /** The tick by it now, to note as the start of something and count {@link #since} from. */
    public static long tick() { return Math.round(now(0)); }
}
