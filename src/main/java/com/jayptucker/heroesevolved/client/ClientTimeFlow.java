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
    /** Each time traveller's guest standing in that traveller's field, by entity id, and the traveller's entity id. */
    private static final Map<Integer, Integer> HOSTS = new HashMap<>();
    private static long received;
    private static ClientLevel world;
    /** The weather's clock at the camera's rate (snow's drift), and how far its last tick took it. */
    private static double weather, weatherStep = 1;
    /**
     * Rain's clock where time runs (one a tick), and how many ticks each field (by its picture) and each scene (by its key)
     * has missed since it began. A column's rain runs on this clock less the lag of the slowest field over it, so rain
     * crawls or hangs inside a field and falls as ever outside its edge.
     */
    private static double plain;
    private static final Map<Object, Double> LAGS = new HashMap<>();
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
        MOVERS.clear(); HOSTS.clear();
        for (TimeFlowPayload.Mover mover : payload.movers()) {
            MOVERS.put(mover.entity(), mover.style());
            if (mover.guest()) HOSTS.put(mover.entity(), mover.host());
        }
        var level = Minecraft.getInstance().level;
        received = level == null ? 0 : level.getGameTime();
    }

    /** Is time bent anywhere this client knows of? */
    public static boolean active() { return !fields.isEmpty() || !scenes().isEmpty(); }

    /**
     * Whether {@code entity} is in slowed (not stopped) time: a server field running slower than the world reaches where
     * it stands (or the whole server), or it holds one, wherever it has walked. Scenes are left out (their films have their
     * own sound). {@code client/sound/TimeSlowLoop} asks it.
     */
    public static boolean slowed(Entity entity) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || entity == null) return false;
        for (TimeFlowPayload.Field field : fields)
            if (field.interval() > 1 && field.kind() != TimeFlow.LIGHT && (field.owner() == entity.getId() || over(level, field, entity.getX(), entity.getZ())))
                return true;
        return false;
    }

    /**
     * Whether {@code entity} is in stopped time: a stopped field reaches where it stands (or the whole server), or it holds
     * one, wherever it has walked. Held or moving through it alike. {@code client/sound/TimeStopSound} asks it.
     */
    public static boolean stopped(Entity entity) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || entity == null) return false;
        for (TimeFlowPayload.Field field : fields)
            if (field.interval() <= 0 && (field.owner() == entity.getId() || over(level, field, entity.getX(), entity.getZ())))
                return true;
        return false;
    }

    /**
     * The rate the server's fields alone give a point (1, 1/n, or 0 stopped), leaving out scenes: a film's slowed time
     * keeps its own score. {@code client/sound/SlowedSounds} asks it.
     */
    public static float fieldRate(double x, double y, double z) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || fields.isEmpty()) return 1;
        float rate = 1;
        for (TimeFlowPayload.Field field : fields)
            if (over(level, field, x, z)) rate = Math.min(rate, field.interval() <= 0 ? 0 : 1F / field.interval());
        return rate;
    }

    /**
     * The same for {@code entity} itself, where it stands: held light never slows whoever holds it, nor their friends
     * ({@code redshift/SlowLight.spares}, which the server asks), so nothing they do is drawn slowly for it either.
     */
    public static float fieldRate(Entity entity) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || fields.isEmpty()) return 1;
        float rate = 1;
        for (TimeFlowPayload.Field field : fields)
            if (over(level, field, entity.getX(), entity.getZ()) && !(field.kind() == TimeFlow.LIGHT && spares(level, field, entity)))
                rate = Math.min(rate, field.interval() <= 0 ? 0 : 1F / field.interval());
        return rate;
    }
    private static boolean spares(ClientLevel level, TimeFlowPayload.Field light, Entity entity) {
        return light.owner() == entity.getId() || level.getEntity(light.owner()) instanceof Entity owner && com.jayptucker.heroesevolved.team.Allies.allied(owner, entity);
    }

    /** Whether someone moving faster than bent time stands within {@code reach} of a point (their own sounds keep pace). */
    public static boolean moverNear(double x, double y, double z, double reach) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || MOVERS.isEmpty()) return false;
        for (int id : MOVERS.keySet()) {
            Entity mover = level.getEntity(id);
            if (mover != null && mover.distanceToSqr(x, y, z) <= reach * reach) return true;
        }
        return false;
    }

    /** The world's rate at a point: 1 normal, 1/n slowed, 0 stopped. */
    public static float rate(double x, double y, double z) {
        float rate = sceneRate(x, y, z);
        if (fields.isEmpty()) return rate;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return 1;
        for (TimeFlowPayload.Field field : fields) {
            if (!over(level, field, x, z)) continue;
            rate = Math.min(rate, field.interval() <= 0 ? 0 : 1F / field.interval());
        }
        return rate;
    }

    public static float rate(Vec3 at) { return rate(at.x, at.y, at.z); }

    /** Within a field kept to an area: its world, and its radius across the ground at any height (the server's own shape). */
    private static boolean inside(ClientLevel level, TimeFlowPayload.Field field, double x, double z) {
        return field.dimension().equals(level.dimension().location()) && TimeFlow.within(field.center(), field.radius(), x, z);
    }

    /** Whether {@code field} reaches a point: anywhere on a server set so, but held light only ever round its own road. */
    private static boolean over(ClientLevel level, TimeFlowPayload.Field field, double x, double z) {
        return everywhere && field.kind() == TimeFlow.TIMES || inside(level, field, x, z);
    }

    /** The live circles of held light ({@code redshift/SlowLight}) in this world. */
    public static List<TimeFlowPayload.Field> light() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null || fields.isEmpty() ? List.of()
                : fields.stream().filter(f -> f.kind() == TimeFlow.LIGHT && f.dimension().equals(level.dimension().location())).toList();
    }

    /** Whether a point is in held light: its rings and its colours are Redshift's own there ({@code RedshiftBody.shot}). */
    public static boolean inLight(double x, double z) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || fields.isEmpty()) return false;
        for (TimeFlowPayload.Field field : fields) if (field.kind() == TimeFlow.LIGHT && inside(level, field, x, z)) return true;
        return false;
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

    /** Every guest a time traveller brought into their time and their field now holds (entity id to the traveller's). */
    public static Map<Integer, Integer> guests() { return HOSTS; }

    /** Whether the field the traveller with entity id {@code host} holds is stopped (Freeze) rather than slowed. */
    public static boolean stoppedBy(int host) {
        for (TimeFlowPayload.Field field : fields) if (field.owner() == host && field.interval() <= 0) return true;
        return false;
    }

    /** Entity ids of every field's owner (for the dust lifted at the start). */
    public static List<TimeFlowPayload.Field> fields() { return fields; }

    // ------------------------------------------------------------------
    // Rain and snow: their own clocks, so drops slow (and hang, when time stops) inside a field and nowhere else
    // ------------------------------------------------------------------

    /** The whole ticks of the weather's clock at the camera's rate (what isn't drawn column by column). */
    public static int weatherTicks() { return (int) Math.floor(weather); }

    /** The weather's partial tick at the camera's rate. */
    public static float weatherPartial(float partial) {
        return (float) (weather - Math.floor(weather) + partial * weatherStep);
    }

    /** The rain's clock over the column at {@code x, z}: the plain clock less the lag of the slowest field over it. */
    public static double rainClock(double x, double z) {
        if (LAGS.isEmpty()) return plain;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return plain;
        double lag = 0;
        for (TimeFlowPayload.Field field : fields)
            if (over(level, field, x, z)) lag = Math.max(lag, LAGS.getOrDefault(field, 0D));
        for (Map.Entry<Integer, Scene> entry : SCENES.entrySet())
            if (level.getGameTime() <= entry.getValue().until() && over(entry.getValue(), x, z))
                lag = Math.max(lag, LAGS.getOrDefault(entry.getKey(), 0D));
        return plain - lag;
    }

    /** The whole ticks of the rain's clock over a column, in place of the level renderer's. */
    public static int rainTicks(double x, double z) { return (int) Math.floor(rainClock(x, z)); }

    /** The rain's partial tick over a column: where its clock is within the tick, moving at the column's own rate. */
    public static float rainPartial(double x, double z, float partial) {
        double clock = rainClock(x, z);
        return (float) (clock - Math.floor(clock) + partial * columnRate(x, z));
    }

    /** The world's rate over a column at any height: 1, 1/n inside a slowed field or scene, 0 inside a stopped one. */
    public static float columnRate(double x, double z) {
        if (LAGS.isEmpty()) return 1;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return 1;
        float rate = 1;
        for (TimeFlowPayload.Field field : fields)
            if (over(level, field, x, z)) rate = Math.min(rate, field.interval() <= 0 ? 0 : 1F / field.interval());
        for (Scene scene : SCENES.values())
            if (level.getGameTime() <= scene.until() && over(scene, x, z)) rate = Math.min(rate, 1F / scene.interval());
        return rate;
    }

    /** Whether a splash (or the patter) at {@code x, z} happens this tick: as often as time runs there, never where it stops. */
    public static boolean splashes(double x, double z) {
        float rate = columnRate(x, z);
        return rate >= 1 || rate > 0 && java.util.concurrent.ThreadLocalRandom.current().nextFloat() < rate;
    }

    private static boolean over(Scene scene, double x, double z) {
        return TimeFlow.within(scene.center(), scene.radius(), x, z);
    }

    /** Each live field and scene misses a share of this tick; one that has ended is forgotten and its rain catches up. */
    private static void lag() {
        if (fields.isEmpty() && SCENES.isEmpty()) { LAGS.clear(); return; }
        java.util.Set<Object> live = new java.util.HashSet<>(fields);
        for (TimeFlowPayload.Field field : fields)
            LAGS.merge(field, field.interval() <= 0 ? 1D : 1D - 1D / field.interval(), Double::sum);
        for (Map.Entry<Integer, Scene> entry : SCENES.entrySet()) {
            if (world.getGameTime() > entry.getValue().until()) continue;
            live.add(entry.getKey());
            LAGS.merge(entry.getKey(), 1D - 1D / entry.getValue().interval(), Double::sum);
        }
        LAGS.keySet().retainAll(live);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (world != mc.level) {
            world = mc.level;
            fields = List.of(); MOVERS.clear(); HOSTS.clear(); FUSES.clear(); SCENES.clear(); LAGS.clear();
        }
        if (world != null && !SCENES.isEmpty()) SCENES.values().removeIf(scene -> world.getGameTime() > scene.until() + 40);
        if (world == null || mc.isPaused()) return;
        if (!fields.isEmpty() && Math.abs(world.getGameTime() - received) > STALE) { fields = List.of(); MOVERS.clear(); HOSTS.clear(); }
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        weatherStep = rate(camera.x, camera.y, camera.z);
        weather += weatherStep;
        plain += 1;
        lag();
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
        fields = List.of(); MOVERS.clear(); HOSTS.clear(); FUSES.clear(); world = null; SCENES.clear(); LAGS.clear();
    }
}
