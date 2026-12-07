package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.speed.SpeedMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * A speedster who fell in, or dived, climbs back onto the water: swimming up (or wading, head out) with Forward and
 * Sprint held under Accelerate at Power Level 3, they burst out onto the surface and run on (Trello #214). The water only
 * held feet that arrived from above, so a swimmer could never get back on without touching ground first.
 * It is done here, on the runner's own client, as {@link SpeedLedge} is: the client owns its movement, the lift is under
 * a block and a quarter, and the server's collision then holds the sprinting feet on the surface as it always does.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SpeedSurfacing {
    /** The small bound out of the water (blocks a tick upward). */
    public static final double BOUND = .2;
    /** Ticks before another try, so a lift the server refused cannot bob the runner every tick. */
    private static final int REST = 10;

    private static int rest;

    private SpeedSurfacing() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) { rest = 0; return; }
        if (rest > 0) { rest--; return; }
        if (!player.isInWater() || !player.input.hasForwardImpulse()
                || !(player.isSprinting() || mc.options.keySprint.isDown())) return;
        // Heading up out of the water, or already with the head out of it (treading at the top, or wading).
        boolean rising = player.input.jumping || player.getDeltaMovement().y > .02 || !player.isUnderWater();
        if (!rising) return;
        double top = SpeedMovement.surfacing(player);
        if (Double.isNaN(top)) return;
        player.setSwimming(false);
        player.setSprinting(true);
        player.setPos(player.getX(), top, player.getZ());
        player.setDeltaMovement(player.getDeltaMovement().x, BOUND, player.getDeltaMovement().z);
        player.resetFallDistance();
        rest = REST;
        var level = player.level();
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            level.addParticle(ParticleTypes.SPLASH, player.getX() + Math.cos(a) * .5, top + .05, player.getZ() + Math.sin(a) * .5,
                    Math.cos(a) * .1, .2, Math.sin(a) * .1);
        }
        level.playLocalSound(player.getX(), top, player.getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, .6F, 1.4F, false);
    }
}
