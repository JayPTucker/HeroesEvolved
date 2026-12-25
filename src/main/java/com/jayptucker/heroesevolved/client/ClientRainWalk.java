package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.time.TimeMoves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Walk Up the Rain, in your own legs ({@code time/HangingShots} says whether anything is holding you, and takes your weight off; a player's
 * own movement is the client's). On the rain, forward goes where you look: up it, down it, or along it, and letting go stands you still in
 * the air. On something hanging under your feet, you stand on it, and can jump from it. Sneak lets you down through either.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientRainWalk {
    /** Blocks a tick, straight up or down, and how quickly you get there. */
    private static final double CLIMB = .24, SINK = .2, EASE = .35, JUMP = .46;
    private static boolean jumped;

    private ClientRainWalk() {}

    @SubscribeEvent
    public static void walk(PlayerTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getEntity() instanceof LocalPlayer me) || me != mc.player || me.input == null) return;
        ClientReserves.Held held = ClientReserves.get(me.getId(), "time_manipulation");
        boolean rain = held != null && held.flag(TimeMoves.RAIN), foot = held != null && held.flag(TimeMoves.FOOT);
        if (!rain && !foot || me.getAbilities().flying || me.isPassenger() || me.isInWater()) { jumped = false; return; }
        Vec3 now = me.getDeltaMovement();
        double up = 0;
        if (me.input.shiftKeyDown) up = -SINK;
        else if (rain && me.input.up) up = -Mth.sin(me.getXRot() * Mth.DEG_TO_RAD) * CLIMB;
        else if (rain && me.input.jumping) up = CLIMB * .8;
        if (foot && !rain) {
            // One jump off each thing: held down, it doesn't take you up a staircase by itself.
            if (me.input.jumping && !jumped) { jumped = true; me.setDeltaMovement(now.x, JUMP, now.z); return; }
            if (!me.input.jumping) jumped = false;
            if (now.y > .12) return;
        }
        me.setDeltaMovement(now.x, now.y + (up - now.y) * EASE, now.z);
        me.resetFallDistance();
    }
}
