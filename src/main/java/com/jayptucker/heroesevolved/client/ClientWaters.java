package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.hydro.HydroGeometry;
import com.jayptucker.heroesevolved.hydro.Waters;
import com.jayptucker.heroesevolved.network.WaterPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Where every hydrokinetic's water in view is, as this client was last told ({@link WaterPayload}), and how long it has been
 * doing that, counted on this client's own ticks. {@code WaterArt} draws each frame from this alone.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientWaters {
    public static final class Water {
        public final int owner, which;
        public Waters.Shape shape = Waters.Shape.HOME, was = Waters.Shape.HOME;
        public WaterPayload now;
        public int age;
        /** Eased: how big it is drawn, and how much of it is round their waist. */
        private float size, sizeBefore, waist, waistBefore;
        /** What was thrown into it, and until when. */
        public int tint = -1;
        long heard;
        Water(int owner, int which) { this.owner = owner; this.which = which; }
        public float age(float partial) { return age + partial; }
        public float size(float partial) { return sizeBefore + (size - sizeBefore) * partial; }
        public float waist(float partial) { return waistBefore + (waist - waistBefore) * partial; }
        /** On its way home and past the warning, how far along its road. */
        public double front(float partial) {
            boolean swell = now.life() < 0;
            return HydroGeometry.front(age + partial + (now.life() == -2 || now.life() == 1 ? HydroGeometry.WARNING : 0), swell);
        }
    }
    private static final Map<Long, Water> WATERS = new HashMap<>();

    private ClientWaters() {}

    private static long key(int owner, int which) { return (long) owner << 2 | which; }

    public static void receive(WaterPayload p) {
        var level = Minecraft.getInstance().level;
        if (p.shape() < 0 || p.shape() >= Waters.Shape.values().length) { WATERS.remove(key(p.owner(), p.which())); return; }
        Water w = WATERS.computeIfAbsent(key(p.owner(), p.which()), k -> { Water made = new Water(p.owner(), p.which()); made.size = made.sizeBefore = p.size(); return made; });
        Waters.Shape shape = Waters.Shape.values()[p.shape()];
        // A walking whirl and a swell told again go on from where they were.
        boolean same = shape == w.shape && w.now != null && (shape == Waters.Shape.WHIRL && p.life() == w.now.life() && w.now.at().distanceToSqr(p.at()) < 9 && w.age < p.life()
                || shape == Waters.Shape.COMING && p.life() == -1 && w.now.life() > 1);
        w.was = w.shape; w.shape = shape; w.now = p;
        if (!same) w.age = 0;
        if (shape == Waters.Shape.HOME) w.tint = -1;
        w.heard = level == null ? 0 : level.getGameTime();
    }

    public static Collection<Water> all() { return WATERS.values(); }
    public static boolean any() { return !WATERS.isEmpty(); }
    public static Water get(int owner, int which) { return WATERS.get(key(owner, which)); }
    /** Whether any of theirs is round their waist. */
    public static boolean home(int owner) {
        for (int i = 0; i < 2; i++) { Water w = get(owner, i); if (w != null && w.shape == Waters.Shape.HOME) return true; }
        return false;
    }
    public static void tint(Vec3 at, int colour) { for (Water w : WATERS.values()) if (w.now.at().distanceToSqr(at) < 4) w.tint = colour; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || WATERS.isEmpty()) return;
        for (Water w : WATERS.values()) {
            w.age++;
            w.sizeBefore = w.size; w.size += (w.now.size() - w.size) * .15F;
            // It takes a moment to come round again; it is gone from there at once.
            w.waistBefore = w.waist; w.waist += ((w.shape == Waters.Shape.HOME ? 1 : 0) - w.waist) * (w.shape == Waters.Shape.HOME ? .22F : .5F);
            // Its size is told with the reserve as well, so it swells by a river without being thrown first.
            var held = ClientReserves.get(w.owner, "hydrokinesis");
            if (held != null && w.now.size() != Math.round(held.amount) - 1 && held.amount >= 1) w.size += (Math.clamp(held.amount - 1, 0, 2) - w.size) * .15F;
        }
        if (mc.level != null) WATERS.values().removeIf(w -> { Entity e = mc.level.getEntity(w.owner); return e == null && mc.level.getGameTime() - w.heard > 400; });
    }
    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) WATERS.clear(); }
}
