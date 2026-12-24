package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.entropy.EntropyService;
import com.jayptucker.heroesevolved.entropy.Place;
import com.jayptucker.heroesevolved.entropy.Places;
import com.jayptucker.heroesevolved.entropy.Stuff;
import com.jayptucker.heroesevolved.network.AgedPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * How old every body in view is ({@code entropy/Places}), as this client draws it: the server says which place an edge is on and how
 * long it still has to go, and the edge runs smoothly between ({@link Body#done}). {@code client/aged/AgeLayer} paints it.
 * It also holds what the wielder's own hands show between those messages: how far the grey has come over them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientAged {
    /** How long rust takes to drop off a body that is let go. */
    public static final int CLEANS = 18;

    public static final class Body {
        public final int id, seed;
        public final int[] state = new int[4], from = new int[4];
        public final Stuff[] stuff = new Stuff[4];
        private final float[] done = new float[4];
        private final int[] ticks = new int[4];
        public boolean back, dead, worn;
        long at, deadAt = -1000;
        /** When it began to come clean, or -1. */
        long cleanAt = -1;
        /** Places that have just given way, for what falls off them: read and cleared by {@code EntropyBody}. */
        public final long[] goneAt = {-1000, -1000, -1000, -1000};

        Body(int id, int seed) { this.id = id; this.seed = seed; }

        /** How much of the place the edge has been over, 0 to 1. */
        public float done(int i, double now) {
            return switch (state[i]) {
                case Places.FRESH -> 0;
                case Places.GOING -> Mth.clamp(ticks[i] <= 0 ? 1 : done[i] + (1 - done[i]) * (float) (now - at) / ticks[i], 0, 1);
                default -> 1;
            };
        }
        /** Ticks since the place gave way (large if it hasn't). */
        public float gone(int i, double now) { return state[i] == Places.GONE ? (float) (ticks[i] + now - at) : -1; }
        /** How grey the edge itself is: it has run out of anything new. */
        public float dying(double now) { return worn ? 1 : dead ? Mth.clamp((float) (now - deadAt) / 16, 0, 1) : 0; }
        /** How much of it has dropped off again, 0 to 1. */
        public float clean(double now) { return cleanAt < 0 ? 0 : Mth.clamp((float) (now - cleanAt) / CLEANS, 0, 1); }
        public boolean coming() { return cleanAt < 0; }
    }

    private static final Map<Integer, Body> BODIES = new HashMap<>();
    /** How far the grey has come over a wielder ({@code [now, before]}), and how much dust has settled on one who stands still. */
    private static final Map<Integer, float[]> OVER = new HashMap<>();
    private static @Nullable ClientLevel world;
    private static float dim, dimBefore;

    private ClientAged() {}

    public static void accept(AgedPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        same(level);
        long now = level.getGameTime();
        boolean any = false;
        for (int s : p.places()) any |= (s & 3) != Places.FRESH;
        Body b = BODIES.get(p.body());
        if (!any) { if (b != null && b.cleanAt < 0) b.cleanAt = now; return; }
        if (b == null || b.cleanAt >= 0 || b.seed != p.seed()) BODIES.put(p.body(), b = new Body(p.body(), p.seed()));
        boolean dead = (p.flags() & 2) != 0;
        if (dead && !b.dead) b.deadAt = now;
        b.dead = dead; b.back = (p.flags() & 1) != 0; b.worn = (p.flags() & 4) != 0; b.at = now;
        for (int i = 0; i < 4; i++) {
            int v = p.places()[i], state = v & 3;
            if (state == Places.GONE && b.state[i] != Places.GONE) b.goneAt[i] = now;
            b.state[i] = state; b.stuff[i] = Stuff.ALL[Math.min(v >> 2 & 15, Stuff.ALL.length - 1)]; b.from[i] = (v >> 6 & 7) - 1; b.done[i] = (v >> 9) / 100F;
            b.ticks[i] = p.ticks()[i];
        }
    }

    private static void same(@Nullable ClientLevel level) { if (level != world) { BODIES.clear(); OVER.clear(); world = level; } }

    public static @Nullable Body get(int entity) { return BODIES.get(entity); }
    public static Collection<Body> all() { return BODIES.values(); }
    public static boolean any() { return !BODIES.isEmpty(); }
    public static boolean old(@Nullable Entity e, Place at) { Body b = e == null ? null : BODIES.get(e.getId()); return b != null && b.coming() && b.state[at.ordinal()] >= Places.OLD; }
    /** Whether what stands at the place has given way: not worn out themselves, whose things only sag. */
    public static boolean gone(@Nullable Entity e, Place at) { Body b = e == null || BODIES.isEmpty() ? null : BODIES.get(e.getId()); return b != null && b.coming() && !b.worn && b.state[at.ordinal()] == Places.GONE; }
    public static Place place(EquipmentSlot slot) { return switch (slot) { case HEAD -> Place.HEAD; case CHEST, BODY -> Place.CHEST; case LEGS, FEET -> Place.LEGS; default -> Place.HOLDS; }; }

    /** How far the grey is over a wielder: 0 only what they carry, 1 all of them. */
    public static float over(int entity, float partial) { float[] v = OVER.get(entity); return v == null ? 0 : Mth.lerp(partial, v[1], v[0]); }
    /** How much dust has settled on them standing still. */
    public static float dust(int entity, float partial) { float[] v = OVER.get(entity); return v == null ? 0 : Mth.lerp(partial, v[3], v[2]); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        same(mc.level);
        if (mc.level == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        BODIES.values().removeIf(b -> b.cleanAt >= 0 && now - b.cleanAt > CLEANS || now - b.at > 400 && mc.level.getEntity(b.id) == null);
        for (ClientReserves.Held h : ClientReserves.of("entropy")) {
            float[] v = OVER.computeIfAbsent(h.entity, k -> new float[4]);
            v[1] = v[0]; v[3] = v[2];
            float want = h.spent() ? 1 : h.surging() ? .34F : 0;
            v[0] += Mth.clamp(want - v[0], -.05F, h.spent() ? .06F : .03F);
            v[2] = Mth.clamp(v[2] + (h.flag(EntropyService.STATUE) ? .02F : -.12F), 0, 1);
        }
        OVER.keySet().removeIf(id -> ClientReserves.get(id, "entropy") == null);
        dimBefore = dim;
        dim += Mth.clamp((mc.player != null && old(mc.player, Place.HEAD) && !BODIES.get(mc.player.getId()).worn ? 1 : 0) - dim, -.08F, .05F);
    }

    /** An old hand can't draw a bow, drink or raise a shield: the server says so, and your own hand doesn't pretend. */
    @SubscribeEvent
    public static void use(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof LocalPlayer me && old(me, Place.HOLDS)) event.setCanceled(true);
    }

    /** Behind an old helmet, or with old eyes, you see a few blocks. */
    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        float k = Mth.lerp((float) event.getPartialTick(), dimBefore, dim);
        if (k <= .01F) return;
        k = k * k * (3 - 2 * k);
        event.setNearPlaneDistance(Mth.lerp(k, event.getNearPlaneDistance(), 1));
        event.setFarPlaneDistance(Mth.lerp(k, event.getFarPlaneDistance(), 8));
        event.setCanceled(true);
    }
    @SubscribeEvent
    public static void fogColour(ViewportEvent.ComputeFogColor event) {
        float k = Mth.lerp((float) event.getPartialTick(), dimBefore, dim), l = .25F + .75F * Math.max(event.getRed(), Math.max(event.getGreen(), event.getBlue()));
        if (k <= .01F) return;
        event.setRed(Mth.lerp(k * .85F, event.getRed(), .42F * l)); event.setGreen(Mth.lerp(k * .85F, event.getGreen(), .37F * l)); event.setBlue(Mth.lerp(k * .85F, event.getBlue(), .31F * l));
    }
}
