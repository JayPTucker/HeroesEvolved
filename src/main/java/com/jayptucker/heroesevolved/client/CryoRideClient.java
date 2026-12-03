package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.sound.GlacierRideSound;
import com.jayptucker.heroesevolved.network.CryoRideInputPayload;
import com.jayptucker.heroesevolved.network.CryoRideStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.HashMap;
import java.util.Map;

/**
 * Glacier Ride on the client. The skating state (speed, momentum, a leap) is shared with everyone watching, for the body
 * and the sound; the rider's raw controls only ask the server, which owns the ribbon. A double-tapped Space asks for a
 * leap. The HUD is one thin frost gauge under the crosshair (momentum, with a pip per speed step), and the controls are
 * shown only for the first few seconds of a ride.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class CryoRideClient {
    /** How a rider looks now: since when (game time) they rode, leapt and last landed. */
    private record View(int step, float speed, float glide, boolean leaping, long seen, long started, long leapt, long landed) {}
    private static final Map<Integer, View> RIDERS = new HashMap<>();
    private static final Map<Integer, GlacierRideSound> SOUNDS = new HashMap<>();
    /** Ticks between the two taps of Space that ask for a leap, and how long the controls stay on screen. */
    private static final int TAP_WINDOW = 7, HINT_TICKS = 90;
    /** Ticks in one full skating stride (a push from each foot). The pose reads the same number. */
    public static final int STRIDE_TICKS = 20;
    private static double scroll;
    private static boolean jumpWasDown;
    private static long lastJump = -1000;
    private static float fovGlide;
    private CryoRideClient() {}
    public static void update(CryoRideStatePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Float.isFinite(p.speed()) || !Float.isFinite(p.glide())) return;
        long now = mc.level.getGameTime();
        if (!p.active()) { RIDERS.remove(p.entityId()); return; }
        View old = RIDERS.get(p.entityId());
        boolean fresh = old == null || now - old.seen > 20;
        long started = fresh ? now : old.started;
        long leapt = fresh ? -1000 : old.leapt, landed = fresh ? -1000 : old.landed;
        if (p.leaping() && (fresh || !old.leaping)) leapt = now;
        if (!p.leaping() && old != null && old.leaping) landed = now;
        RIDERS.put(p.entityId(), new View(Math.clamp(p.speedStep(), 1, 3), Math.clamp(p.speed(), 0, 3),
                Mth.clamp(p.glide(), 0, 1), p.leaping(), now, started, leapt, landed));
    }
    public static boolean isRiding(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        View view = RIDERS.get(entityId);
        return mc.level != null && view != null && mc.level.getGameTime() - view.seen <= 20;
    }
    public static boolean active() {
        var mc = Minecraft.getInstance();
        return mc.player != null && isRiding(TelepathyClient.bodyId());
    }
    public static float speed(int id) { View v = RIDERS.get(id); return v == null ? 0 : v.speed; }
    /** Momentum, 0 to 1. */
    public static float glide(int id) { View v = RIDERS.get(id); return v == null ? 0 : v.glide; }
    /** Ticks (with the frame's part) since this rider leapt, or -1 when they aren't in the air. */
    public static float leapAge(int id, float partial) {
        View v = RIDERS.get(id);
        var mc = Minecraft.getInstance();
        if (v == null || !v.leaping || mc.level == null) return -1;
        return mc.level.getGameTime() - v.leapt + partial;
    }
    /** Ticks since this rider last came down from a leap, or a large number. */
    public static float sinceLanding(int id, float partial) {
        View v = RIDERS.get(id);
        var mc = Minecraft.getInstance();
        if (v == null || mc.level == null) return 1000;
        return mc.level.getGameTime() - v.landed + partial;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { RIDERS.clear(); SOUNDS.clear(); scroll = 0; return; }
        RIDERS.values().removeIf(v -> mc.level.getGameTime() - v.seen > 40);
        sound(mc);
        if (!active()) { jumpWasDown = false; lastJump = -1000; return; }
        boolean allowed = mc.screen == null && !mc.isPaused() && (!TelepathyClient.immobilized() || TelepathyClient.role() == 2);
        // Two taps of Space close together ask for a leap.
        boolean jump = allowed && mc.options.keyJump.isDown(), leap = false;
        if (jump && !jumpWasDown) {
            long now = mc.level.getGameTime();
            if (now - lastJump <= TAP_WINDOW) { leap = true; lastJump = -1000; }
            else lastJump = now;
        }
        jumpWasDown = jump;
        if (!leap && mc.player.tickCount % 2 != 0) return;
        PacketDistributor.sendToServer(new CryoRideInputPayload(
                allowed ? axis(mc.options.keyUp.isDown(), mc.options.keyDown.isDown()) : 0,
                allowed ? axis(mc.options.keyLeft.isDown(), mc.options.keyRight.isDown()) : 0,
                jump, allowed && mc.options.keyShift.isDown(), allowed && mc.options.keySprint.isDown(), 0, leap));
    }
    private static float axis(boolean positive, boolean negative) { return (positive ? 1 : 0) - (negative ? 1 : 0); }

    /**
     * The hiss of the blades, louder and higher with speed, for every rider in sight, and a crunch of ice under each
     * push of the stride, on the beat the body pushes.
     */
    private static void sound(Minecraft mc) {
        SOUNDS.values().removeIf(GlacierRideSound::isStopped);
        for (var entry : RIDERS.entrySet()) {
            int id = entry.getKey();
            Entity rider = mc.level.getEntity(id);
            if (rider == null || !isRiding(id)) continue;
            if (!SOUNDS.containsKey(id)) {
                GlacierRideSound loop = new GlacierRideSound(rider);
                SOUNDS.put(id, loop);
                mc.getSoundManager().play(loop);
            }
            View v = entry.getValue();
            float push = stridePush(v.speed, v.glide);
            if (!v.leaping && push > .3F && rider.tickCount % (STRIDE_TICKS / 2) == 0)
                mc.level.playLocalSound(rider.getX(), rider.getY(), rider.getZ(), SoundEvents.POWDER_SNOW_STEP,
                        SoundSource.PLAYERS, .35F + .25F * push, 1.25F + mc.level.random.nextFloat() * .15F, false);
        }
    }

    /** How hard the stride pushes: strong pulling away, nothing in a full tuck or standing still. The pose reads this too. */
    public static float stridePush(float speed, float glide) {
        float moving = Mth.clamp(speed / .25F, 0, 1);
        float tuck = Mth.clamp((glide - .25F) / .6F, 0, 1);
        return moving * (1 - .85F * tuck * tuck * (3 - 2 * tuck));
    }

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (!active()) return;
        event.getInput().forwardImpulse = 0; event.getInput().leftImpulse = 0;
        event.getInput().jumping = false; event.getInput().shiftKeyDown = false;
    }
    /** The view widens a little as momentum builds (scaled by the player's FOV Effects setting). */
    @SubscribeEvent public static void fov(ComputeFovModifierEvent event) {
        Minecraft mc = Minecraft.getInstance();
        float target = active() ? glide(TelepathyClient.bodyId()) : 0;
        fovGlide += (target - fovGlide) * .15F;
        if (fovGlide < .005F) return;
        event.setNewFovModifier(event.getNewFovModifier() * (1 + .1F * fovGlide * mc.options.fovEffectScale().get().floatValue()));
    }
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.screen != null || mc.isPaused()) { scroll = 0; return; }
        double delta = event.getScrollDeltaY();
        if (!Double.isFinite(delta) || delta == 0) return;
        event.setCanceled(true);
        if (Math.signum(delta) != Math.signum(scroll)) scroll = 0;
        scroll += delta;
        int notches = Math.min(3, (int) Math.abs(scroll));
        for (int i = 0; i < notches; i++)
            PacketDistributor.sendToServer(new CryoRideInputPayload(0, 0, false, false, false, delta > 0 ? 1 : -1, false));
        scroll = Math.copySign(Math.abs(scroll) % 1, delta);
    }
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Hud {
        @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "glacier_ride"), (gui, delta) -> {
                var mc = Minecraft.getInstance();
                if (!active() || mc.options.hideGui || mc.level == null) return;
                View view = RIDERS.get(TelepathyClient.bodyId());
                if (view == null) return;
                // A thin frost gauge under the crosshair: momentum fills it, a pip for each speed step.
                int w = 56, x = gui.guiWidth() / 2 - w / 2, y = gui.guiHeight() / 2 + 14;
                gui.fill(x - 1, y - 1, x + w + 1, y + 3, 0x66101C26);
                int filled = Math.round(w * view.glide);
                if (filled > 0) gui.fill(x, y, x + filled, y + 2, view.glide > .95F ? 0xFFF6FCFF : 0xFFA6D8EE);
                for (int i = 0; i < 3; i++) {
                    int px = gui.guiWidth() / 2 - 7 + i * 5;
                    gui.fill(px, y + 5, px + 3, y + 7, i < view.step ? 0xFFDDF1F8 : 0x553A5A70);
                }
                // The controls, for the first few seconds of a ride only.
                long riding = mc.level.getGameTime() - view.started;
                if (riding < HINT_TICKS) {
                    int alpha = (int) (255 * Mth.clamp((HINT_TICKS - riding) / 20F, 0, 1));
                    if (alpha > 8) gui.drawCenteredString(mc.font, Component.translatable("hud.heroesevolved.glacier_ride.controls"),
                            gui.guiWidth() / 2, y + 11, alpha << 24 | 0xC1EEFF);
                }
            });
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) { RIDERS.clear(); SOUNDS.clear(); } }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { RIDERS.clear(); SOUNDS.clear(); scroll = 0; }
}
