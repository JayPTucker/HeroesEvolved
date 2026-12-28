package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.network.ShadeDuskPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Patches of ground a Shade has made dark: the dusk drawn in by Lights Out, a landing, Good Night. By day nothing can dim one
 * place in the world's own light, so a patch is a drawing on the ground ({@code client/effects/setpiece/ShadeBody}) and a
 * place {@link Shadows} counts as dark. Both sides keep the same list.
 */
public final class Dusk {
    /** One patch; {@code body} is whose. It may be moved ({@link #move}) while it lasts. */
    public static final class Patch {
        public final int id, body;
        public final ResourceKey<Level> level;
        public final double radius;
        public final long since;
        public Vec3 at, was;
        public long until;
        Patch(int id, int body, ResourceKey<Level> level, Vec3 at, double radius, long since, long until) {
            this.id = id; this.body = body; this.level = level; this.at = was = at; this.radius = radius; this.since = since; this.until = until;
        }
        /** How far it has spread by now, and drawn back in at its end: 0 to 1. */
        public double open(double now) {
            double in = Math.clamp((now - since) / 14, 0, 1), out = Math.clamp((until - now) / 12, 0, 1), k = Math.min(in, out);
            return k * k * (3 - 2 * k);
        }
        public boolean over(Vec3 point, double now) {
            double r = radius * open(now);
            return Math.abs(point.y - at.y) < radius + 4 && (point.x - at.x) * (point.x - at.x) + (point.z - at.z) * (point.z - at.z) < r * r;
        }
    }

    private static final Map<Integer, Patch> SERVER = new HashMap<>(), CLIENT = new HashMap<>();
    private static int next = 1;

    private Dusk() {}

    /** This client knows of none. */
    public static boolean none() { return CLIENT.isEmpty(); }
    public static boolean any() { return !SERVER.isEmpty(); }

    public static @Nullable Patch at(Level level, Vec3 point) {
        Map<Integer, Patch> all = level.isClientSide ? CLIENT : SERVER;
        if (all.isEmpty()) return null;
        for (Patch patch : all.values()) if (patch.level == level.dimension() && patch.over(point, level.getGameTime())) return patch;
        return null;
    }

    public static List<Patch> all(Level level) {
        Map<Integer, Patch> all = level.isClientSide ? CLIENT : SERVER;
        if (all.isEmpty()) return List.of();
        List<Patch> out = new ArrayList<>();
        for (Patch patch : all.values()) if (patch.level == level.dimension()) out.add(patch);
        return out;
    }

    /** Lays one down. */
    static Patch lay(ServerPlayer p, Vec3 at, double radius, int ticks) {
        long now = p.serverLevel().getGameTime();
        Patch patch = new Patch(next++, p.getId(), p.serverLevel().dimension(), at, radius, now, now + ticks);
        SERVER.put(patch.id, patch);
        send(p.serverLevel(), patch, ticks);
        Shadows.changed(p.serverLevel());
        return patch;
    }

    /** Takes it to {@code at}, to last {@code ticks} from now. */
    static void move(ServerLevel level, Patch patch, Vec3 at, int ticks) {
        patch.at = at; patch.until = level.getGameTime() + ticks;
        send(level, patch, ticks);
        Shadows.changed(level);
    }

    /** Lets it draw back in. */
    static void lift(ServerLevel level, Patch patch) {
        long end = level.getGameTime() + 12;
        if (patch.until <= end) return;
        patch.until = end;
        send(level, patch, 12);
    }

    private static void send(ServerLevel level, Patch patch, int ticks) {
        PacketDistributor.sendToPlayersInDimension(level, new ShadeDuskPayload(patch.id, patch.body, patch.at, (float) patch.radius, (int) (level.getGameTime() - patch.since), ticks));
    }

    static void tick(MinecraftServer server) {
        if (SERVER.isEmpty()) return;
        for (Patch patch : List.copyOf(SERVER.values())) {
            ServerLevel level = server.getLevel(patch.level);
            if (level == null || level.getGameTime() >= patch.until) { SERVER.remove(patch.id); if (level != null) Shadows.changed(level); }
            else if ((level.getGameTime() - patch.since) % 60 == 59) send(level, patch, (int) (patch.until - level.getGameTime()));
        }
    }

    /** What is left of {@code by}'s sunlight when it reaches {@code body}: a dusk drinks some of it, unless a friend of theirs drew it. */
    public static double dims(ServerPlayer by, Entity body) {
        if (SERVER.isEmpty()) return 1;
        Patch patch = at(body.level(), body.position());
        return patch == null || by.level().getEntity(patch.body) instanceof ServerPlayer shade && com.jayptucker.heroesevolved.team.Allies.allied(by, shade) ? 1 : .6;
    }

    static void forget(ServerPlayer p) { for (Patch patch : List.copyOf(SERVER.values())) if (patch.body == p.getId()) lift(p.getServer().getLevel(patch.level), patch); }

    public static void accept(Level level, ShadeDuskPayload e) {
        long now = level.getGameTime();
        Patch was = CLIENT.get(e.id());
        if (was != null && was.level == level.dimension()) { was.was = was.at; was.at = e.at(); was.until = now + e.ticks(); }
        else CLIENT.put(e.id(), new Patch(e.id(), e.body(), level.dimension(), e.at(), e.radius(), now - e.age(), now + e.ticks()));
        Shadows.changed(level);
    }
    public static void tickClient(Level level) { if (!CLIENT.isEmpty()) { CLIENT.values().removeIf(p -> p.level != level.dimension() || level.getGameTime() > p.until); for (Patch p : CLIENT.values()) p.was = p.was.lerp(p.at, .5); } }
    public static void forgetClient() { CLIENT.clear(); }
    static void clear() { SERVER.clear(); }
}
