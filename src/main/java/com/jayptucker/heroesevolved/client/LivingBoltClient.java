package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.electro.ElectroMoves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Being the bolt ({@code electro/LivingBolt}) on this side: their own look steers it, the same tick it turns, so it answers like
 * a view and not like a request; and while it lasts there is no body to draw and no hands to hold up
 * ({@code setpiece/CircuitArt} draws what there is instead).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LivingBoltClient {
    private LivingBoltClient() {}

    public static boolean is(Entity body) {
        ClientReserves.Held held = body == null ? null : ClientReserves.get(body.getId(), "electrokinesis");
        return held != null && held.flag(ElectroMoves.RIDING);
    }

    @SubscribeEvent
    public static void steer(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer p) || !is(p) || p.isPassenger()) return;
        p.setDeltaMovement(p.getLookAngle().scale(ElectroGeometry.BOLT_SPEED));
        p.setSprinting(false);
        p.fallDistance = 0;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void body(RenderPlayerEvent.Pre event) { if (is(event.getEntity())) event.setCanceled(true); }

    /** Nor is there one for a gifted mob, Peter or Sylar while they are the bolt ({@code gifted/MobBolt}). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void anyone(RenderLivingEvent.Pre<?, ?> event) { if (!(event.getEntity() instanceof Player) && is(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hands(RenderHandEvent event) { if (is(Minecraft.getInstance().player)) event.setCanceled(true); }

    @SubscribeEvent
    public static void rush(ComputeFovModifierEvent event) {
        ClientReserves.Held held = ClientReserves.get(event.getPlayer().getId(), "electrokinesis");
        float in = held == null ? 0 : held.eased(ElectroMoves.RIDING, 1);
        if (in > 0) event.setNewFovModifier(event.getNewFovModifier() * Mth.lerp(in * Minecraft.getInstance().options.fovEffectScale().get().floatValue(), 1, 1.22F));
    }
}
