package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.jayptucker.heroesevolved.client.effects.setpiece.WakeArt;
import com.jayptucker.heroesevolved.entity.client.StoryActorRenderer;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.time.wayback.WakeGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Sylar and Peter while he wakes in the stopped second ({@link WakeFilm}): the held film's own two stand-ins, moved on
 * {@link WakeGeometry}'s clock. The sword is drawn from where his palm really is, through Peter until it is out of him and
 * along the geometry's line after, and what leaves it leaves from there ({@link WakeArt}).
 */
final class WakeStage {
    /** Where his palm was at each tick, as drawn (what flies off the blade starts from where the blade was). */
    private static final Vec3[] PALMS = new Vec3[WakeGeometry.END + 1];
    /** The blade's line as last drawn. */
    private static Vec3 along = new Vec3(0, 0, 1);
    private static long drawnFor = -1;

    private WakeStage() {}

    static void draw(StoryActorEntity sylar, StoryActorEntity peter, ItemStack sword, Vec3 eye, Vec3 mouth, PoseStack pose,
                     MultiBufferSource buffers, ClientLevel level) {
        if (drawnFor != IntroScene.wakeAt) { drawnFor = IntroScene.wakeAt; java.util.Arrays.fill(PALMS, null); }
        float t = WakeFilm.clock(), partial = t - (int) t;
        if (!sylar.getMainHandItem().isEmpty()) sylar.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Vec3 s = LastDayCinematic.grounded(level, WakeGeometry.sylar(t)), p = LastDayCinematic.grounded(level, WakeGeometry.peter());
        stand(sylar, s, WakeGeometry.yaw(t), Pose.STAB, Pose.WAKES, t);
        LastDayCinematic.stride(sylar, WakeGeometry.covered(t), WakeGeometry.pace(t), partial);
        if (LastDayCinematic.beyond(eye, mouth, s)) LastDayCinematic.draw(sylar, eye, partial, pose, buffers, level);
        stand(peter, p, 0, Pose.IMPALED, Pose.RELEASED, t);
        if (LastDayCinematic.beyond(eye, mouth, p)) LastDayCinematic.draw(peter, eye, partial, pose, buffers, level);
        Vec3 hand = StoryActorRenderer.palm(sylar), palm = hand == null ? WakeGeometry.palm(t) : s.add(hand);
        PALMS[(int) t] = palm;
        if (t < WakeGeometry.FREE) {
            Vec3 through = p.add(LastDayCinematic.belly(peter)).subtract(palm);
            if (through.lengthSqr() > 1e-4) along = through.normalize();
            // Out of his back and still pointing at it, it eases onto the line it takes next.
            float k = com.jayptucker.heroesevolved.motion.Beats.move(t, WakeGeometry.FREE - 4, WakeGeometry.FREE, com.jayptucker.heroesevolved.motion.Beats.Ease.SMOOTH);
            if (k > 0) along = along.lerp(WakeGeometry.blade(WakeGeometry.FREE), k).normalize();
        } else along = WakeGeometry.blade(t);
        if (LastDayCinematic.beyond(eye, mouth, palm)) LastDayCinematic.sword(palm, along, eye, pose, buffers, level);
    }

    /** One of them at {@code at}, {@code t} ticks into a pose that is the whole film long, coming from the held frame's. */
    private static void stand(StoryActorEntity a, Vec3 at, float yaw, Pose held, Pose pose, float t) {
        a.setPos(at.x, at.y, at.z);
        a.xo = a.xOld = at.x; a.yo = a.yOld = at.y; a.zo = a.zOld = at.z;
        a.setYRot(yaw); a.yRotO = yaw;
        a.setYBodyRot(yaw); a.yBodyRotO = yaw;
        a.setYHeadRot(yaw); a.yHeadRotO = yaw;
        a.setXRot(0); a.xRotO = 0;
        a.tickCount = (int) t;
        if (a.pose() != pose) a.pose(pose);
        a.previousPose = held;
        a.previousAge = 1000;
        a.shownPose = pose;
        a.poseSince = 0;
    }

    /** Where his palm was at {@code t}: as drawn, or about there if no frame was drawn near it. */
    private static Vec3 palmAt(float t) {
        int at = Math.clamp((int) t, 0, WakeGeometry.END);
        for (int i = 0; i < 4; i++) {
            if (at - i >= 0 && PALMS[at - i] != null) return PALMS[at - i];
            if (at + i <= WakeGeometry.END && PALMS[at + i] != null) return PALMS[at + i];
        }
        return WakeGeometry.palm(t);
    }

    /** The clock behind him, the stillness breaking off him, the blood on the blade and where the flick left it. */
    static void drawLive(Canvas c) {
        if (!IntroScene.inMoment() || IntroScene.wakeAt < 0 || IntroScene.lost()) return;
        if (WakeFilm.awake()) {
            float t = WakeFilm.clock();
            double yaw = Math.toRadians(WakeGeometry.yaw(t));
            Vec3 feet = WakeGeometry.sylar(t);
            ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
            if (level != null) feet = LastDayCinematic.grounded(level, feet);
            WakeArt.waking(c, t, feet, new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)));
            WakeArt.blade(c, t, palmAt(t), along);
        }
        // The drops hang there until the second runs again: through the fight, and after it.
        WakeArt.flicked(c, WakeFilm.awake() ? WakeFilm.clock() : WakeGeometry.END, WakeStage::palmAt);
    }
}
