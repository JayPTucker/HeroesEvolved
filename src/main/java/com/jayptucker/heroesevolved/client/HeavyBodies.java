package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.heavyweight.Handholds;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * What the client keeps about bodies a Heavyweight has moved: who is turning over in the air, who is flat on the ground,
 * and the holds punched into walls. Told by set pieces, but kept here and not among them: a hold lasts half a minute.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class HeavyBodies {
    /** Somebody in the air: since when, which way, and how fast they turn. */
    public record Tumble(long since, Vec3 way, float spin) {}
    /** Somebody down: since when and for how long. */
    public record Flat(long since, int ticks) {}
    public static final int FALLS = 5, RISES = 8;
    private static final Map<Integer, Tumble> TUMBLES = new HashMap<>();
    private static final Map<Integer, Flat> FLATS = new HashMap<>();
    private HeavyBodies() {}

    /** Whether this piece is one of these, and has been noted. */
    public static boolean takes(SetPiecePayload payload, Piece piece, ClientLevel level) {
        switch (piece) {
            case HEAVY_TUMBLE -> {
                Vec3 way = payload.target().subtract(payload.origin()).multiply(1, 0, 1);
                FLATS.remove(payload.entity());
                TUMBLES.put(payload.entity(), new Tumble(level.getGameTime(), way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize(), payload.scale()));
            }
            case HEAVY_FLAT -> { if (!TUMBLES.containsKey(payload.entity())) down(payload.entity(), level.getGameTime(), payload.seed()); else FLATS.put(payload.entity(), new Flat(-1, payload.seed())); }
            case HEAVY_HOLDS -> Handholds.known(new Handholds.Hold(payload.origin(), payload.target().subtract(payload.origin()), level.getGameTime() + payload.seed()), level.getGameTime());
            default -> { return false; }
        }
        return true;
    }
    private static void down(int id, long now, int ticks) {
        Flat was = FLATS.get(id);
        if (was != null && was.since > 0 && was.since + was.ticks > now + ticks) return;
        // Already on the ground: they stay there, they don't fall over again.
        long since = was != null && was.since > 0 && now < was.since + was.ticks - RISES ? was.since : now;
        FLATS.put(id, new Flat(since, (int) (now - since) + ticks));
    }
    public static Tumble tumble(Entity body) { return TUMBLES.isEmpty() ? null : TUMBLES.get(body.getId()); }
    /** How flat they lie, 0 standing to 1 on their back. */
    public static float flat(Entity body, float partial) {
        Flat f = FLATS.isEmpty() ? null : FLATS.get(body.getId());
        if (f == null || f.since < 0) return 0;
        float age = body.level().getGameTime() - f.since + partial, in = Math.clamp(age / FALLS, 0, 1), out = Math.clamp((f.ticks - age) / RISES, 0, 1);
        return in * in * (2 - in) * (out * out * (3 - 2 * out));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || TUMBLES.isEmpty() && FLATS.isEmpty()) return;
        long now = level.getGameTime();
        TUMBLES.entrySet().removeIf(e -> {
            Entity body = level.getEntity(e.getKey());
            long age = now - e.getValue().since;
            if (body == null || body.isRemoved() || !body.isAlive()) return true;
            if (age < 4 || !(body.onGround() || body.isInWater() || body.isPassenger() || age > 80)) return false;
            // They come down on their back, and get up.
            Flat told = FLATS.get(e.getKey());
            if (body.onGround()) { FLATS.remove(e.getKey()); down(e.getKey(), now, told == null ? 16 : told.ticks); }
            return true;
        });
        FLATS.entrySet().removeIf(e -> !(level.getEntity(e.getKey()) instanceof LivingEntity body) || body.isPassenger() || e.getValue().since > 0 && now > e.getValue().since + e.getValue().ticks);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        TUMBLES.clear(); FLATS.clear(); Handholds.forgetKnown();
    }
}
