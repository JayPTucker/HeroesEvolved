package com.jayptucker.heroesevolved.compat.camera;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.DazeView;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

/**
 * The one place that talks to Camera Mod (henkelmax's, id {@code camera}). It is optional and never on our classpath, so it
 * is reached by name and every call is guarded: without it, or if it changes, this does nothing.
 *
 * <p>A raised camera and a cutscene fought over the lens. Its viewfinder keeps its own zoom, and it only asks whether the
 * camera is still up while the HUD is drawn, which our films hide: so a film ran at the viewfinder's zoom from end to end
 * ("Fight or Flight" half as wide again), under whatever filter was chosen, and Esc didn't answer. So a film lowers the
 * camera the way Esc does, by its own packet ({@link #tick}); until that is back, and wherever it only remembers being up,
 * it is told that it isn't ({@link #raised}, {@code mixin/CameraViewfinderMixin}); and its filter goes with it.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class CameraLink {
    public static final String MOD = "camera";
    private static final ResourceLocation ACTIVE = ResourceLocation.fromNamespaceAndPath(MOD, "active");
    private static final String LOWER = "de.maxhenkel.camera.net.MessageDisableCameraMode";
    /** Ticks between asks, while the server's answer is on its way. */
    private static final int AGAIN = 20;

    private static boolean broken;
    private static int wait;

    private CameraLink() {}

    /** Whether the viewfinder is really up: {@code said} is what Camera Mod last remembered. */
    public static boolean raised(boolean said) { return said && !taken() && holding(Minecraft.getInstance().player); }

    /** Whether the view is ours now: a film's, or eyes that are shut. */
    private static boolean taken() { return TempestCamera.filming() || DazeView.active(); }

    /** Whether {@code p} has a raised camera in either hand. */
    private static boolean holding(@Nullable Player p) {
        DataComponentType<?> active = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ACTIVE);
        if (p == null || active == null) return false;
        for (InteractionHand hand : InteractionHand.values()) if (p.getItemInHand(hand).has(active)) return true;
        return false;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (wait > 0) wait--;
        Minecraft mc = Minecraft.getInstance();
        if (broken || mc.player == null || !taken() || !ModList.get().isLoaded(MOD)) return;
        try {
            var filter = mc.gameRenderer.currentEffect();
            if (filter != null && filter.getName().startsWith(MOD + ":")) mc.gameRenderer.shutdownEffect();
            if (wait > 0 || !holding(mc.player)) return;
            wait = AGAIN;
            PacketDistributor.sendToServer((CustomPacketPayload) Class.forName(LOWER).getDeclaredConstructor().newInstance());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException changed) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Camera Mod has changed: a film no longer lowers a raised camera", changed);
        }
    }
}
