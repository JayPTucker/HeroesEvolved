package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.TimeFlowPayload;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * This client's picture of {@link TimeFlow}: how fast the world runs at any point (1, a fraction, or 0 when stopped) and
 * who is moving through it faster than it. Particles, rain, lit TNT and every slowed-time effect read it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientTimeFlow {
    /** A lost refresh must never leave the world slowed for good. */
    private static final int STALE = 60;

    private static List<TimeFlowPayload.Field> fields = List.of();
    private static boolean everywhere;
    private static final Map<Integer, Integer> MOVERS = new HashMap<>();
    private static long received;
    private static ClientLevel world;
    /** The rain's own clock, which runs at the camera's rate, and how far its last tick took it. */
    private static double weather, weatherStep = 1, rainDue;
    private static final Map<Integer, Double> FUSES = new HashMap<>();
    /**
     * A scene's own slowed time, which no server field carries (the Last Day's film: Peter holding the blast back in the
     * street, and the hall watching through the breach). Each reads like any field here, so the ground lifts, dust hangs,
     * particles crawl and creatures move as they do round a time traveller; each lapses unless the scene renews it.
     */
    private record Scene(Vec3 center, float radius, int interval, long until) {}
    private static final Map<Integer, Scene> SCENES = new HashMap<>();

    private ClientTimeFlow() {}

    /**
     * Slows time round {@code center} for the next few ticks, as a field of {@code radius} running 1 tick in
     * {@code interval}. A scene with several (the street and the hall) gives each its own {@code key}.
     */
    public static void scene(int key, Vec3 center, float radius, int interval) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        SCENES.put(key, new Scene(center, radius, Math.max(1, interval), level.getGameTime() + 3));
    }

    /** Where each live scene's slowed time is centred, by key (empty while there is none). */
    public static Map<Integer, Vec3> scenes() {
        var level = Minecraft.getInstance().level;
        if (level == null || SCENES.isEmpty()) return Map.of();
        Map<Integer, Vec3> live = new HashMap<>();
        SCENES.forEach((key, scene) -> { if (level.getGameTime() <= scene.until()) live.put(key, scene.center()); });
        return live;
    }

    /** The world's rate at a point from scenes alone (what no server packet slows): 1, or 1/n inside one. */
    public static float sceneRate(double x, double y, double z) {
        var level = Minecraft.getInstance().level;
        if (level == null || SCENES.isEmpty()) return 1;
        float rate = 1;
        for (Scene scene : SCENES.values())
            if (level.getGameTime() <= scene.until() && scene.center().distanceToSqr(x, y, z) <= scene.radius() * scene.radius())
                rate = Math.min(rate, 1F / scene.interval());
        return rate;
    }

    public static void accept(TimeFlowPayload payload) {
        fields = payload.fields();
        everywhere = payload.everywhere();
        MOVERS.clear();
        for (TimeFlowPayload.Mover mover : payload.movers()) MOVERS.put(mover.entity(), mover.style());
        var level = Minecraft.getInstance().level;
        received = level == null ? 0 : level.getGameTime();
    }

    /** Is time bent anywhere this client knows of? */
    public static boolean active() { return !fields.isEmpty() || !scenes().isEmpty(); }

    /** The world's rate at a point: 1 normal, 1/n slowed, 0 stopped. */
    public static float rate(double x, double y, double z) {
        float rate = sceneRate(x, y, z);
        if (fields.isEmpty()) return rate;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return 1;
        for (TimeFlowPayload.Field field : fields) {
            if (!everywhere && !inside(level, field, x, z)) continue;
            rate = Math.min(rate, field.interval() <= 0 ? 0 : 1F / field.interval());
        }
        return rate;
    }

    public static float rate(Vec3 at) { return rate(at.x, at.y, at.z); }

    /** Within a field kept to an area: its world, and its radius across the ground at any height (the server's own shape). */
    private static boolean inside(ClientLevel level, TimeFlowPayload.Field field, double x, double z) {
        return field.dimension().equals(level.dimension().location()) && TimeFlow.within(field.center(), field.radius(), x, z);
    }

    /** Whether time reaches the whole server (no field has an edge). */
    public static boolean everywhere() { return everywhere; }

    /**
     * The real radius of the field begun at {@code center}, or {@code fallback} when this client doesn't know of one there
     * yet. A field's visual names its size in a piece's scale, which stops at 64; fields reach further.
     */
    public static float radiusAt(Vec3 center, float fallback) {
        for (TimeFlowPayload.Field field : fields)
            if (field.center().distanceToSqr(center) < 0.25) return field.radius();
        return fallback;
    }

    /** How {@code entity} moves through bent time: {@link TimeFlow#NONE}, {@link TimeFlow#SPEED} or {@link TimeFlow#TIME}. */
    public static int style(Entity entity) { return MOVERS.getOrDefault(entity.getId(), TimeFlow.NONE); }

    /** Entity ids of every field's owner (for the dust lifted at the start). */
    public static List<TimeFlowPayload.Field> fields() { return fields; }

    // ------------------------------------------------------------------
    // Rain: its own clock, so drops slow (and hang, when time stops)
    // ------------------------------------------------------------------

    /** The whole ticks of the rain's clock, in place of the level renderer's. */
    public static int weatherTicks() { return (int) Math.floor(weather); }

    /** The rain's partial tick: where its clock is within the current tick. */
    public static float weatherPartial(float partial) {
        return (float) (weather - Math.floor(weather) + partial * weatherStep);
    }

    /** Whether rain should splash (and patter) this tick: as often as the clock runs, never while it is stopped. */
    public static boolean rainTick() {
        if (rainDue < 1) return false;
        rainDue -= 1;
        return true;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (world != mc.level) {
            world = mc.level;
            fields = List.of(); MOVERS.clear(); FUSES.clear(); SCENES.clear();
        }
        if (world != null && !SCENES.isEmpty()) SCENES.values().removeIf(scene -> world.getGameTime() > scene.until() + 40);
        if (world == null || mc.isPaused()) return;
        if (!fields.isEmpty() && Math.abs(world.getGameTime() - received) > STALE) { fields = List.of(); MOVERS.clear(); }
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        weatherStep = rate(camera.x, camera.y, camera.z);
        weather += weatherStep;
        rainDue = Math.min(2, rainDue + weatherStep);
        if (fields.isEmpty() && !FUSES.isEmpty()) FUSES.clear();
    }

    // ------------------------------------------------------------------
    // Lit TNT: the client's fuse burns at the server's slowed rate, so it never flashes ahead and jumps back
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGH) public static void fuse(EntityTickEvent.Pre event) {
        if (fields.isEmpty() || !(event.getEntity() instanceof PrimedTnt tnt) || tnt.level() != world) return;
        float rate = rate(tnt.getX(), tnt.getY(), tnt.getZ());
        if (rate >= 1) { FUSES.remove(tnt.getId()); return; }
        if (rate > 0) rate = Math.min(rate, 1F / TimeFlow.FUSE_INTERVAL);
        double due = FUSES.getOrDefault(tnt.getId(), 0D) + rate;
        if (due >= 1) FUSES.put(tnt.getId(), due - 1);
        else { FUSES.put(tnt.getId(), due); event.setCanceled(true); }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        fields = List.of(); MOVERS.clear(); FUSES.clear(); world = null; SCENES.clear();
    }
}
