package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.Overturned;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Being turned over with a hold ({@link Overturned}), as it looks: every body rolls about its middle onto its feet on the
 * ceiling, and your own view rolls with you, so the ceiling is your floor. The mouse and the strafe keys then follow what
 * you see, and jump pushes off the ceiling. With the shaking turned all the way down the view stays level and the keys
 * stay as they are.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class OverturnedView {
    /** Ticks a body takes to roll over: about as long as the fall. */
    private static final float TAKES = 12;
    /** How far past the feet the game's own upside-down pose stands a body, which is taken off again. */
    private static final float PROUD = .1F;

    private static final class Turn {
        boolean on;
        float from, shown;
        double since;
        float at(double now) {
            float k = Mth.clamp((float) (now - since) / TAKES, 0, 1);
            return Mth.lerp(k * k * (3 - 2 * k), from, on ? 1 : 0);
        }
    }
    private static final Map<LivingEntity, Turn> TURNS = new WeakHashMap<>();
    private static final Deque<LivingEntity> DRAWING = new ArrayDeque<>();
    private static int jumpRest;

    private OverturnedView() {}

    /** How far over {@code e} is drawn, 0 to 1. */
    private static float amount(LivingEntity e, float partial) {
        boolean on = Overturned.is(e);
        Turn t = TURNS.get(e);
        if (t == null) {
            if (!on) return 0;
            TURNS.put(e, t = new Turn());
        }
        double now = e.tickCount + partial;
        if (on != t.on) { t.from = t.at(now); t.on = on; t.since = now; }
        t.shown = t.at(now);
        if (!on && t.shown <= 0) TURNS.remove(e);
        return t.shown;
    }
    /** Whether {@code e} is more over than not: the game then draws it on its head, its look mirrored to match ({@code UpsideDownMixin}). */
    public static boolean over(LivingEntity e) { Turn t = TURNS.get(e); return t != null && t.shown > .5F; }
    /** Whether your own view turns: not for someone who has turned the shaking off. */
    private static boolean viewTurns() { return VisualComfort.shakeScale() > 0; }
    private static boolean seesOver() { LocalPlayer p = Minecraft.getInstance().player; return p != null && viewTurns() && over(p); }

    // ------------------------------------------------------------------ bodies

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        float k = amount(e, event.getPartialTick());
        if (k <= 0) return;
        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        DRAWING.push(e);
        // The game turns it the whole half-turn at once; this is the rest of the way there, or back, about the same middle.
        float rest = 180 * k - (k > .5F ? 180 : 0), middle = (e.getBbHeight() + PROUD) / 2;
        float yaw = 180 - Mth.rotLerp(event.getPartialTick(), e.yBodyRotO, e.yBodyRot);
        stack.translate(0, middle - PROUD * k, 0);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.ZP.rotationDegrees(rest));
        stack.mulPose(Axis.YP.rotationDegrees(-yaw));
        stack.translate(0, -middle, 0);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderLivingEvent.Post<?, ?> event) {
        if (DRAWING.peek() != event.getEntity()) return;
        DRAWING.pop();
        event.getPoseStack().popPose();
    }

    // ------------------------------------------------------------------ your own view and keys

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || event.getCamera().getEntity() != p) return;
        float k = amount(p, (float) event.getPartialTick());
        if (k > 0 && viewTurns()) event.setRoll(event.getRoll() + 180 * k);
    }
    /** Turned over, right on the screen is left in the world, and up is down: the mouse goes where it is seen to go. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void mouse(CalculatePlayerTurnEvent event) {
        // The game cubes (sensitivity * 0.6 + 0.2): this is the sensitivity whose cube is the same, the other way.
        if (seesOver()) event.setMouseSensitivity(-event.getMouseSensitivity() - 2 / 3.0);
    }
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void movement(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer p)) return;
        Input input = event.getInput();
        if (seesOver()) {
            input.leftImpulse = -input.leftImpulse;
            boolean left = input.left;
            input.left = input.right;
            input.right = left;
        }
        if (jumpRest > 0) jumpRest--;
        // Off the ceiling as off a floor: the game only jumps from what is under you.
        if (!input.jumping || jumpRest > 0 || !Overturned.is(p) || !p.verticalCollision || p.verticalCollisionBelow) return;
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, -p.getAttributeValue(Attributes.JUMP_STRENGTH), v.z);
        jumpRest = 10;
    }
    @SubscribeEvent public static void out(ClientPlayerNetworkEvent.LoggingOut event) { TURNS.clear(); DRAWING.clear(); }
}
