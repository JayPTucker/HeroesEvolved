package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.TelepathyClient;
import com.jayptucker.heroesevolved.effects.CameraClearance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The view while a telepath looks out of another body: Puppet's (you steer it, so it turns with your mouse every frame)
 * and Mind Link's shared sight (you see what they see). The view flies along the thread from your eyes into theirs when
 * control begins, arcing a little, and back into your own eyes when it ends, still looking at the body you let go,
 * instead of cutting. While a Puppet is coming, the view narrows slightly, drawn toward the mind.
 *
 * <p>It is placed at the end of {@code Camera.setup} through {@link TempestCamera#shot} (the same hook as every moved
 * view). Your player stays the camera's entity (never {@code Minecraft.setCameraEntity}), so it keeps reporting; the
 * camera is marked detached while it is away from you, so your own entranced body is drawn where it stands. The body you
 * look out of is hidden while the view is inside its head; with the third-person key the view stands behind it instead.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PuppetCamera {
    /** Ticks the view takes to fly into the body, and back to you. */
    public static final int IN = 14, OUT = 12;
    /** How much the view narrows while Puppet takes hold, at most. */
    private static final double DRAW = .14;
    /** How far behind a body the third-person view stands, for a body of a player's height. */
    private static final double BEHIND = 4;

    private static Entity eyes;
    private static boolean steer, leaving;
    private static long since = -1000;
    private static Vec3 fromAt;
    private static float fromYaw, fromPitch;
    /** The last view given, so a glide can start from wherever the view is. Null while the view is yours. */
    private static Vec3 lastAt;
    private static float lastYaw, lastPitch;
    /** A correction's jump in the body's position, eased out over {@code joltTicks}. */
    private static Vec3 jolt = Vec3.ZERO;
    private static long joltAt = -1000;
    private static int joltTicks = 1;

    private PuppetCamera() {}

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    private static float partial() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
    }

    /** Whether the view is (or is going) away from your own eyes. */
    public static boolean active() { return eyes != null || leaving; }

    /** Whether the view is going into, or is in, {@code body}. */
    public static boolean looksThrough(Entity body) { return body != null && body == eyes && !leaving; }

    /** The body you steer and pick blocks and creatures from, while Puppet holds one. */
    public static Entity steered() { return steer && !leaving ? eyes : null; }

    /** Look out of {@code body}: Puppet ({@code steers}, the view turns with your mouse) or shared sight. */
    public static void enter(Entity body, boolean steers) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || body == null) return;
        float pt = partial();
        fromAt = lastAt != null ? lastAt : p.getEyePosition(pt);
        fromYaw = lastAt != null ? lastYaw : p.getViewYRot(pt);
        fromPitch = lastAt != null ? lastPitch : p.getViewXRot(pt);
        eyes = body;
        steer = steers;
        leaving = false;
        since = now();
        // Puppet looks the way the body faces; the glide turns the view there from the look that found it.
        if (steers) {
            p.setYRot(body.getYRot());
            p.setXRot(body.getXRot());
            p.yRotO = p.getYRot();
            p.xRotO = p.getXRot();
        }
    }

    /** Back to your own eyes, looking at the body you held. */
    public static void leave() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (eyes == null || p == null) { eyes = null; return; }
        if (lastAt != null) {
            fromAt = lastAt;
            fromYaw = lastYaw;
            fromPitch = lastPitch;
        } else {
            fromAt = eyes.getEyePosition();
            fromYaw = p.getYRot();
            fromPitch = p.getXRot();
        }
        if (eyes.isAlive() && eyes.level() == p.level()) {
            Vec3 d = eyes.getEyePosition().subtract(p.getEyePosition());
            if (d.lengthSqr() > 1e-4) {
                p.setYRot((float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG));
                p.setXRot((float) Mth.clamp(-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG, -90, 90));
                p.yRotO = p.getYRot();
                p.xRotO = p.getXRot();
            }
        }
        eyes = null;
        steer = false;
        leaving = true;
        since = now();
    }

    /** The body jumped by {@code offset} (a correction, an enderman's blink): ease the view across it. */
    public static void jolt(Vec3 offset) {
        if (eyes == null || offset.lengthSqr() < 1e-4) return;
        jolt = jolt(partial()).add(offset);
        joltAt = now();
        joltTicks = offset.length() > 4 ? 8 : 4;
    }

    private static Vec3 jolt(float pt) {
        float t = (now() - joltAt + pt) / joltTicks;
        return t >= 1 ? Vec3.ZERO : jolt.scale(1 - ease(t));
    }

    /** Smooth in and out. */
    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    /** From {@code a} to {@code b}, lifted a little in the middle like a thread drawn between them. */
    private static Vec3 arc(Vec3 a, Vec3 b, float e) {
        double lift = Math.min(1.5, a.distanceTo(b) * .12) * Mth.sin(e * Mth.PI);
        return a.lerp(b, e).add(0, lift, 0);
    }

    private static TempestCamera.Shot remember(Vec3 at, float yaw, float pitch) {
        lastAt = at;
        lastYaw = yaw;
        lastPitch = pitch;
        return new TempestCamera.Shot(at, yaw, pitch);
    }

    /** This frame's view, or null when you look out of your own eyes. */
    public static TempestCamera.Shot shot(float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) { eyes = null; leaving = false; lastAt = null; return null; }
        float age = now() - since + partial;
        if (leaving) {
            float t = age / OUT;
            if (t >= 1 || fromAt == null) { leaving = false; lastAt = null; return null; }
            float e = ease(t);
            return remember(arc(fromAt, p.getEyePosition(partial), e),
                    Mth.rotLerp(e, fromYaw, p.getViewYRot(partial)), Mth.lerp(e, fromPitch, p.getViewXRot(partial)));
        }
        if (eyes == null) { lastAt = null; return null; }
        if (eyes.isRemoved() || eyes.level() != mc.level) {
            leave();
            return shot(partial);
        }
        Vec3 eye = eyes.getEyePosition(partial).add(jolt(partial));
        float yaw = steer ? p.getViewYRot(partial) : eyes.getViewYRot(partial);
        float pitch = steer ? p.getViewXRot(partial) : eyes.getViewXRot(partial);
        Vec3 view = eye;
        var type = mc.options.getCameraType();
        if (!type.isFirstPerson()) {
            boolean front = type.isMirrored();
            Vec3 look = Vec3.directionFromRotation(pitch, yaw);
            double back = BEHIND * Math.max(.6, eyes.getBbHeight() / 1.8);
            Vec3 safe = CameraClearance.eye(mc.level, eye, eye.subtract(look.scale(front ? -back : back)), eyes);
            if (safe != null) view = safe;
            if (front) { yaw += 180; pitch = -pitch; }
        }
        float t = age / IN;
        if (t < 1 && fromAt != null) {
            float e = ease(t);
            view = arc(fromAt, view, e);
            yaw = Mth.rotLerp(e, fromYaw, yaw);
            pitch = Mth.lerp(e, fromPitch, pitch);
        }
        return remember(view, yaw, pitch);
    }

    /** Whether the view is inside {@code entity}'s head now, so it must not be drawn. */
    public static boolean inside(Entity entity) {
        if (entity == null || entity != eyes || lastAt == null) return false;
        double room = Math.max(.6, entity.getBbWidth());
        return lastAt.distanceToSqr(entity.getEyePosition(partial())) < room * room;
    }

    /** Whether the view stands away from your own eyes now, so your body should be drawn. */
    public static boolean showsYou() {
        Minecraft mc = Minecraft.getInstance();
        return active() && lastAt != null && mc.player != null && lastAt.distanceToSqr(mc.player.getEyePosition(partial())) > 1;
    }

    /** Nothing of the body you look out of is drawn round your eyes. */
    @SubscribeEvent
    public static void hideBody(RenderLivingEvent.Pre<?, ?> event) {
        if (inside(event.getEntity())) event.setCanceled(true);
    }

    /** Your own hands stay with your own body. */
    @SubscribeEvent
    public static void hideHands(RenderHandEvent event) {
        if (active()) event.setCanceled(true);
    }

    /** Taking hold draws the view in toward the mind; it opens again as the view flies in. */
    @SubscribeEvent
    public static void draw(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float pt = (float) event.getPartialTick();
        double k;
        if (TelepathyClient.role() == 1) {
            float age = now() - TelepathyClient.roleSince() + pt;
            k = DRAW * (1 - Math.exp(-age / 20));
        } else if (steer && eyes != null && !leaving) {
            float t = (now() - since + pt) / IN;
            if (t >= 1) return;
            k = DRAW * (1 - ease(t));
        } else return;
        event.setFOV(event.getFOV() * (1 - k));
    }
}
