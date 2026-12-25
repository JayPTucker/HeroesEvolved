package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.mirage.AirPath;
import com.jayptucker.heroesevolved.mirage.MirageGeometry;
import com.jayptucker.heroesevolved.mirage.MirageService;
import com.jayptucker.heroesevolved.network.FootingPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Don't Look Down on this client: its own player's way over nothing ({@link AirPath}), and the ground its friends have
 * trodden ({@link FootingPayload}), which holds it up too for as long as they are remembered.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientAirWalk {
    /** Somebody else's step: which cell, how high, since when, until when. */
    public record Step(Vec3 at, long since, long until) {}
    private static final AirPath OWN = new AirPath();
    private static final Map<Integer, List<Step>> FRIENDS = new HashMap<>();
    private static boolean stop;

    private ClientAirWalk() {}

    public static AirPath own() { return OWN; }
    public static Map<Integer, List<Step>> friends() { return FRIENDS; }
    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void told(FootingPayload p) {
        if (p.walker() < 0) { stop = true; return; }
        long now = now();
        List<Step> was = FRIENDS.getOrDefault(p.walker(), List.of()), out = new ArrayList<>();
        for (int i = 0; i < p.steps().size(); i++) {
            Vec3 at = p.steps().get(i);
            long since = now;
            for (Step s : was) if (s.at.distanceToSqr(at) < .01) since = s.since;
            out.add(new Step(at, since, now + p.left().get(i)));
        }
        FRIENDS.put(p.walker(), out);
    }

    /** What holds this client's own player up, for the move they are making. */
    static void solids(LocalPlayer me, Consumer<AABB> out) {
        OWN.solids(me, me.getDeltaMovement(), out);
        if (FRIENDS.isEmpty() || me.isShiftKeyDown()) return;
        long now = now();
        for (List<Step> steps : FRIENDS.values()) for (Step s : steps)
            if (now < s.until && me.getY() >= s.at.y - .62 && Math.abs(s.at.x + .5 - me.getX()) < 2.5 && Math.abs(s.at.z + .5 - me.getZ()) < 2.5)
                out.accept(new AABB(s.at.x, s.at.y - .1, s.at.z, s.at.x + 1, s.at.y, s.at.z + 1));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        ClientReserves.Held h = ClientReserves.get(mc.player.getId(), "mirage");
        boolean may = h != null && !h.spent() && h.flag(MirageService.WALKS_ON);
        OWN.stairs = h != null && h.flag(MirageService.STAIRS);
        OWN.tick(mc.player, may, h == null ? 1 : level(h), stop);
        stop = false;
        if (FRIENDS.isEmpty()) return;
        long now = now();
        FRIENDS.values().forEach(steps -> steps.removeIf(s -> now >= s.until));
        FRIENDS.values().removeIf(List::isEmpty);
    }
    /** The least Level that has grown this far: all that how far the ground goes on asks. */
    private static int level(ClientReserves.Held h) { return h.growth >= 2 ? 20 : h.growth >= 1 ? MirageGeometry.FOOTSTEPS_LEVEL : 1; }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) { OWN.clear(); FRIENDS.clear(); } }
}
