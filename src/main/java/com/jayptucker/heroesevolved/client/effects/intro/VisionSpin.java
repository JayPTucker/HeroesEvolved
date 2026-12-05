package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Time spinning back as the visitors' hands close on Sylar's sword: the view rolls twice round (a gentle tilt instead
 * with screen shake turned down) and swims, worst halfway, carried through the throw back to Ted's side and clearing as
 * they stand there. Its clock outlives the scene's reset at the new arrival ({@code IntroDirector.clear}), so the spin
 * that began in the held moment finishes in the next.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class VisionSpin {
    private VisionSpin() {}

    /** How long the spin lasts, in ticks: through the grab's last ticks and the throw, ending a second after arriving. */
    static final int TICKS = 44;
    private static long at = -1;

    static void begin(long now) { at = now; }

    /** How far through the spin this frame is, 0 to 1, or -1 when not spinning. */
    private static float k(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (at < 0 || mc.level == null) return -1;
        float k = (mc.level.getGameTime() - at + partial) / TICKS;
        if (k < 0 || k > 1) {
            if (k > 1) at = -1;
            return -1;
        }
        return k;
    }

    /** How much the world swims from the spin, 0 to 1. */
    static float blur(float partial) {
        float k = k(partial);
        return k < 0 ? 0 : Mth.sin(Mth.PI * k);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        float k = k((float) event.getPartialTick());
        if (k < 0) return;
        float scale = VisualComfort.shakeScale();
        float s = k * k * (3 - 2 * k);
        // Twice round, easing in and out; with the shaking turned down, a tilt that comes back level.
        float roll = scale >= 0.99F ? 720 * s : 28 * scale * Mth.sin(Mth.PI * k);
        event.setRoll(event.getRoll() + roll);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { at = -1; }
}
