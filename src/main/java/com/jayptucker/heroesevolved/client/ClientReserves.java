package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayDeque;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.ReserveStatePayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What this client knows of every new-world power in view ({@code newpower/Reserve}): how much they carry, eased toward
 * the server's number so Lodes leave and rejoin the orbit one at a time and Daylight climbs the veins instead of jumping.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientReserves {
    public static final class Held {
        public final int entity;
        public final String power;
        public float amount, shown, capacity = 1, glow, glowShown, growth, away;
        public int mode, flags;
        /** The art's own, eased a tick at a time: how much of the field or the sun is pouring through them, and how far a surge has turned on them. */
        private float lit, litBefore, burn, burnBefore;
        private final float[] on = new float[FLAGS], onBefore = new float[FLAGS];
        private final int[] since = new int[FLAGS];
        /** Where they were, newest first, a tick apart: what a wake or a beam behind them follows. */
        public final ArrayDeque<Vec3> trail = new ArrayDeque<>();
        long heard;
        Held(int entity, String power) { this.entity = entity; this.power = power; }
        public boolean surging() { return mode == Reserve.SURGE || mode == Reserve.BURNING; }
        public boolean burning() { return mode == Reserve.BURNING; }
        public boolean spent() { return mode == Reserve.SPENT; }
        public boolean flag(int bit) { return (flags & 1 << bit) != 0; }
        /** How far a flag has come in (or is still going out), 0 to 1. */
        public float eased(int bit, float partial) { return Mth.lerp(partial, onBefore[bit], on[bit]); }
        /** Ticks since a flag was raised. */
        public float since(int bit, float partial) { return since[bit] == 0 ? 0 : since[bit] - 1 + partial; }
        public float lit(float partial) { return Mth.lerp(partial, litBefore, lit); }
        public float burn(float partial) { return Mth.lerp(partial, burnBefore, burn); }
        private void tick(Entity body) {
            boolean busy = surging();
            for (int i = 0; i < FLAGS; i++) {
                boolean up = flag(i);
                onBefore[i] = on[i];
                on[i] = Math.clamp(on[i] + (up ? 1 / 6F : -1 / 7F), 0, 1);
                since[i] = up ? since[i] + 1 : on[i] > 0 && since[i] > 0 ? since[i] + 1 : 0;
            }
            ArmPose pose = ClientArmPoseState.get(entity);
            busy |= pose != null && (pose.name().startsWith("AURORA_") || pose.name().startsWith("SUN_") || pose.name().startsWith("WW_") || pose.name().startsWith("RS_") || pose.name().startsWith("HEAVY_")
                    || pose.name().startsWith("SHADE_")
                    || pose.name().startsWith("OG_")
                    || pose.name().startsWith("ENT_")
                    || pose.name().startsWith("DUP_")
                    || pose.name().startsWith("MIRAGE_")
                    || pose.name().startsWith("ELECTRO_")
                    || pose.name().startsWith("PYRO_") || pose.name().startsWith("FIRE_") && pose != ArmPose.FIRE_COAT
                    || pose.name().startsWith("VIBE_") || pose.name().startsWith("WATER_")
                    || pose.name().startsWith("TIME_") || pose.name().startsWith("KATANA_")
                    || pose.name().startsWith("CRYO_") || pose.name().startsWith("EARTH_") || pose.name().startsWith("DENSITY_")
                    || pose.name().startsWith("BLUE_") || pose.name().startsWith("MIND_") || pose.name().startsWith("MATTER_") || pose.name().startsWith("FAR_") || pose.name().startsWith("TELE_") || pose.name().startsWith("FLIGHT_") || pose.name().startsWith("RAD_") || pose.name().startsWith("FORCE_") || pose.name().startsWith("REGEN_") || pose.name().startsWith("SHIFT_") || pose.name().startsWith("SONIC_") || pose.name().startsWith("SPEED_"));
            // A Sunborn lights up faster than a field gathers, and cools slowly: shot after shot is one glow, not a flicker.
            litBefore = lit; lit += ((busy ? 1 : 0) - lit) * (!power.equals("sunborn") ? .2F : busy ? .35F : .09F);
            burnBefore = burn; burn = Math.clamp(burn + (burning() ? .012F : -.05F), 0, 1);
            if (body == null) { trail.clear(); return; }
            Vec3 now = body.position();
            if (!trail.isEmpty() && trail.getFirst().distanceToSqr(now) > 400) trail.clear();
            trail.addFirst(now);
            while (trail.size() > TRAIL) trail.removeLast();
        }
        /** 0 to 1. */
        public float share() { return capacity <= 0 ? 0 : Math.clamp(shown / capacity, 0, 1); }
    }

    private static final int FLAGS = 20, TRAIL = 30;
    /** An empath being somebody has two: their own (everybody they remember) and whoever they're being's. */
    private record Whose(int entity, String power) {}
    private static final String EMPATH = "empathic_mimicry";
    private static final Map<Whose, Held> HELD = new HashMap<>();

    private ClientReserves() {}

    public static void update(ReserveStatePayload p) {
        var level = Minecraft.getInstance().level;
        Whose whose = new Whose(p.entity(), p.power());
        Held held = HELD.get(whose);
        if (p.capacity() <= 0) { HELD.remove(whose); return; }
        if (held == null) {
            // Nobody else carries two: whatever this body had before has gone.
            if (!p.power().equals(EMPATH)) HELD.keySet().removeIf(old -> old.entity == p.entity() && !old.power.equals(EMPATH));
            held = new Held(p.entity(), p.power());
            held.shown = p.amount() / 10F; held.glowShown = p.glow() / 50F;
            HELD.put(whose, held);
        }
        held.amount = p.amount() / 10F; held.capacity = p.capacity() / 10F; held.glow = p.glow() / 50F;
        held.mode = p.mode(); held.growth = p.growth(); held.away = p.away(); held.flags = p.flags();
        held.heard = level == null ? 0 : level.getGameTime();
    }

    /** Theirs: for an empath who's being somebody, that somebody's. */
    public static Held get(int entity) {
        Held own = null;
        for (Held held : HELD.values()) if (held.entity == entity) { if (!held.power.equals(EMPATH)) return held; own = held; }
        return own;
    }

    /** The one with this power, or null. */
    public static Held get(int entity, String power) { return HELD.get(new Whose(entity, power)); }

    public static List<Held> of(String power) {
        List<Held> out = new ArrayList<>();
        for (Held held : HELD.values()) if (held.power.equals(power)) out.add(held);
        return out;
    }
    /** The same, for what is drawn on them: in a film, only those whose light isn't in its way ({@link MomentFilm#blinds}). */
    public static List<Held> drawn(String power) {
        List<Held> out = of(power);
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && MomentFilm.playing()) out.removeIf(h -> level.getEntity(h.entity) instanceof Entity e && MomentFilm.blinds(e));
        return out;
    }

    public static boolean any(String power) { for (Held held : HELD.values()) if (held.power.equals(power)) return true; return false; }

    @SubscribeEvent
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || HELD.isEmpty()) return;
        for (Held h : HELD.values()) {
            float gap = h.amount - h.shown, unit = Math.max(.25F, h.capacity * .008F);
            h.shown += Math.signum(gap) * Math.min(Math.abs(gap), Math.max(unit, Math.abs(gap) * .2F));
            h.glowShown += (h.glow - h.glowShown) * .25F;
            h.tick(mc.level == null ? null : mc.level.getEntity(h.entity));
        }
        // A packet can arrive before its entity; drop one only once it has been silent and gone for a while.
        if (mc.level != null) HELD.values().removeIf(h -> mc.level.getGameTime() - h.heard > 400 && mc.level.getEntity(h.entity) == null);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) HELD.clear(); }
}
