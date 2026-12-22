package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.heavyweight.Handholds;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * What holding something is like from behind your own eyes: you turn slower, each step rolls and dips the view, taking hold
 * drops it and letting go floats it. Only the view and the mouse; the slower walk is an attribute the server sets.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class HeavyweightClient {
    private static float weight, weightBefore, dip, dipBefore, dipSpeed;
    static { Handholds.clientClimbs = p -> { ClientReserves.Held h = ClientReserves.get(p.getId(), "heavyweight"); return h != null && !h.spent(); }; }
    private HeavyweightClient() {}

    private static ClientReserves.Held mine() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? null : ClientReserves.get(p.getId(), "heavyweight");
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().isPaused()) return;
        ClientReserves.Held h = mine();
        float now = h == null || h.surging() ? 0 : h.away, was = weight;
        weightBefore = weight;
        weight += Mth.clamp(now - weight, -1.2F, .5F);
        // Down as it arrives, up as it leaves: a spring, so it settles.
        dipSpeed += (weight - was) * -.16F;
        dipSpeed = dipSpeed * .72F - dip * .16F;
        dipBefore = dip;
        dip = Mth.clamp(dip + dipSpeed, -1, 1);
    }

    @SubscribeEvent
    public static void turn(CalculatePlayerTurnEvent event) {
        if (weight < .1F) return;
        double k = Math.max(.72, 1 - HeavyweightGeometry.TURN * weight);
        // Vanilla cubes (.6 s + .2): find the s that turns k as fast.
        event.setMouseSensitivity((Math.cbrt(k) * (event.getMouseSensitivity() * .6 + .2) - .2) / .6);
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.cameraEntity != mc.player) return;
        float p = (float) event.getPartialTick(), w = Math.min(8, Mth.lerp(p, weightBefore, weight)), d = Mth.lerp(p, dipBefore, dip), scale = mc.options.screenEffectScale().get().floatValue();
        if (scale <= 0) return;
        ClientReserves.Held h = mine();
        float roll = 0, pitch = -9 * d * scale;
        if (w > .3F && mc.options.getCameraType().isFirstPerson() && mc.player.onGround()) {
            float step = (mc.player.walkDist + (mc.player.walkDist - mc.player.walkDistO) * p) * Mth.PI, moving = Mth.clamp(Mth.lerp(p, mc.player.oBob, mc.player.bob) * 10, 0, 1);
            roll += Mth.sin(step) * .22F * w * moving * scale;
            pitch += Math.abs(Mth.cos(step)) * .26F * w * moving * scale;
        }
        float strain = h == null ? 0 : h.eased(HeavyweightService.STRAIN, p);
        if (strain > 0) roll += Mth.sin((mc.player.tickCount + p) * 2.3F) * .22F * strain * scale;
        if (Math.abs(roll) + Math.abs(pitch) < .004F) return;
        event.setRoll(event.getRoll() + roll);
        event.setPitch(event.getPitch() + pitch);
    }
}
