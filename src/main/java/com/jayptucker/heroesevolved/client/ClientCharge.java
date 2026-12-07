package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.network.ChargeStatePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * What this client knows of every electrokinetic's stored Charge ({@code ChargeStatePayload}): the server's number, a
 * drawn value eased toward it so the field and the meter fill and drain smoothly, a trailing "just spent" value, and
 * how long ago it last rose sharply, reached full, was spent or was refused. The field a charged body wears
 * ({@link ElectroChargeField}) reads every body; the HUD's meter ({@code gui/ChargeMeter}) reads the local player's.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientCharge {
    /** One body's Charge as this client draws it. */
    public static final class Body {
        int charge;
        float shown, shownBefore, trail;
        int sinceSpend = 1000, sinceRefusal = 1000, sinceFull = 1000, sinceSurge = 1000;
        long heard;

        /** The server's number. */
        public int charge() { return charge; }
        /** The drawn value between two client ticks. */
        public float shown(float partial) { return shownBefore + (shown - shownBefore) * partial; }
        /** What was just spent, shrinking away after it: never below the drawn value. */
        public float trail() { return Math.max(trail, shown); }
        public int sinceSpend() { return sinceSpend; }
        public int sinceRefusal() { return sinceRefusal; }
        /** Ticks since the Charge reached full (it stays this many ticks while full). */
        public int sinceFull() { return sinceFull; }
        /** Ticks since a big gain at once (lightning drunk in, Overcharge, a Blackout): the field flares. */
        public int sinceSurge() { return sinceSurge; }
        public boolean full() { return charge >= ElectroGeometry.MAX_CHARGE; }
    }

    private static final Map<Integer, Body> BODIES = new HashMap<>();
    /** A local player who has never been sent a Charge shows an empty meter. */
    private static final Body EMPTY = new Body();

    private ClientCharge() {}

    public static void receive(ChargeStatePayload payload) {
        if (payload.charge() < 0) { BODIES.remove(payload.entity()); return; }
        var level = Minecraft.getInstance().level;
        Body body = BODIES.get(payload.entity());
        if (body == null) {
            body = new Body();
            body.shown = body.shownBefore = body.trail = payload.charge();
            if (payload.charge() >= ElectroGeometry.MAX_CHARGE) body.sinceFull = 40;
            BODIES.put(payload.entity(), body);
        }
        int before = body.charge;
        body.charge = payload.charge();
        // A drop of more than the slow fade is a spend (an empowered move, water, a Storm Surge): the trail shows it.
        if (body.charge < before - ElectroGeometry.CHARGE_DECAY) body.sinceSpend = 0;
        if (body.charge >= before + 20) body.sinceSurge = 0;
        if (body.charge >= ElectroGeometry.MAX_CHARGE && before < ElectroGeometry.MAX_CHARGE) body.sinceFull = 0;
        if ((payload.flags() & ChargeStatePayload.REFUSED) != 0) body.sinceRefusal = 0;
        body.heard = level == null ? 0 : level.getGameTime();
    }

    /** A body's Charge as drawn, or null if it holds none. */
    public static Body get(int entity) { return BODIES.get(entity); }

    /** The local player's Charge (an empty one before the server has said anything). */
    public static Body self() {
        var player = Minecraft.getInstance().player;
        Body body = player == null ? null : BODIES.get(player.getId());
        return body == null ? EMPTY : body;
    }

    /** How charged a body is, 0 to 1, as drawn this frame. */
    public static float share(int entity, float partial) {
        Body body = BODIES.get(entity);
        return body == null ? 0 : ElectroGeometry.chargeShare(body.shown(partial));
    }

    public static boolean any() { return !BODIES.isEmpty(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.isPaused() || BODIES.isEmpty()) return;
        for (Body body : BODIES.values()) {
            body.shownBefore = body.shown;
            // Fills quickly and smoothly; drains a little slower, so a spend reads as the ring emptying.
            float gap = body.charge - body.shown;
            body.shown += gap * (gap > 0 ? .3F : .22F);
            if (Math.abs(body.charge - body.shown) < .05F) body.shown = body.charge;
            // The trail waits a moment after a spend, then follows the drawn value down.
            if (body.shown > body.trail) body.trail = body.shown;
            else if (body.sinceSpend > 10) body.trail += (body.shown - body.trail) * .16F;
            body.sinceSpend++; body.sinceRefusal++; body.sinceSurge++;
            if (body.full()) body.sinceFull++;
            else body.sinceFull = 1000;
        }
        // A packet can come before its entity; a body that is gone and silent for a while is dropped.
        if (mc.level != null) BODIES.values().removeIf(b -> mc.level.getGameTime() - b.heard > 600 && b.charge == 0);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { BODIES.clear(); }

    /** Entity ids belong to one world: leaving it forgets everything, and the server tells the new one. */
    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) BODIES.clear();
    }
}
