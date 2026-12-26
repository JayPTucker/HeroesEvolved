package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.network.ShieldPayload;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** The shield over the last night, as this screen has been told of it ({@link ShieldPayload}): how big it is now, and how full its two ends are. */
@EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ShieldClient {
    private static ShieldPayload now = ShieldPayload.NONE;
    /** When it last grew, and when it was first told of, in the level's ticks; and when he took or let go of a ribbon. */
    private static long grew = -1000, held = -1000;
    private static float aurora, sunborn, auroraO, sunbornO;

    private ShieldClient() {}

    public static ShieldPayload now() { return now; }
    public static void set(ShieldPayload p) {
        Minecraft mc = Minecraft.getInstance();
        long time = mc.level == null ? 0 : mc.level.getGameTime();
        if (p.on() && now.on() && p.growths() > now.growths()) grew = time;
        if (p.held() != now.held()) held = time;
        if (!now.on()) { aurora = auroraO = p.aurora(); sunborn = sunbornO = p.sunborn(); grew = held = -1000; }
        now = p;
    }

    /** How far the last growth has run out, 0 to 1. */
    public static double grown(double time) { return LastNightGeometry.smoothly((time - grew) / LastNightGeometry.GROWS); }
    /** Ticks since the last one began. */
    public static double since(double time) { return time - grew; }
    /** Ticks since he took hold of a ribbon, or let go of it. */
    public static double held(double time) { return time - held; }
    /** How full each end is, 0 to 1, running there evenly. */
    public static float aurora(float partial) { return Mth.lerp(partial, auroraO, aurora); }
    public static float sunborn(float partial) { return Mth.lerp(partial, sunbornO, sunborn); }

    @SubscribeEvent public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        auroraO = aurora;
        sunbornO = sunborn;
        aurora += (now.aurora() - aurora) * .3F;
        sunborn += (now.sunborn() - sunborn) * .3F;
    }
    @SubscribeEvent public static void out(ClientPlayerNetworkEvent.LoggingOut event) { now = ShieldPayload.NONE; }
}
