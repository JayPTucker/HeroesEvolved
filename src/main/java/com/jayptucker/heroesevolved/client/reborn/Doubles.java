package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The story's people as a film has them: this screen's own, in no level, drawn where they are at each moment of it. */
final class Doubles {
    private Doubles() {}

    static StoryActorEntity of(Role role, ClientLevel level) {
        StoryActorEntity a = new StoryActorEntity(ModEntities.STORY_ACTOR.get(), level);
        a.role(role);
        a.unnamed = true;
        return a;
    }

    /** {@code a} at {@code at}, their body turned toward {@code facing} and their eyes on {@code sees}, {@code age} ticks into {@code pose}. */
    static void draw(StoryActorEntity a, Vec3 cam, Vec3 at, Vec3 facing, Vec3 sees, Pose pose, float age, int light, PoseStack stack, MultiBufferSource buffers) { draw(a, cam, at, facing, sees, 1.55, pose, age, light, stack, buffers); }
    /** One whose eyes are {@code eyes} over {@code at}: less than somebody's who stands, for whoever sits on the floor. */
    static void draw(StoryActorEntity a, Vec3 cam, Vec3 at, Vec3 facing, Vec3 sees, double eyes, Pose pose, float age, int light, PoseStack stack, MultiBufferSource buffers) {
        Vec3 way = facing.subtract(at), look = sees.subtract(at.add(0, eyes, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), head = (float) Math.toDegrees(Math.atan2(-look.x, look.z)), pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        a.setPos(at.x, at.y, at.z);
        a.xo = a.xOld = at.x; a.yo = a.yOld = at.y; a.zo = a.zOld = at.z;
        a.setYRot(yaw); a.yRotO = yaw;
        a.yBodyRot = a.yBodyRotO = yaw;
        a.yHeadRot = a.yHeadRotO = yaw + Mth.clamp(Mth.wrapDegrees(head - yaw), -72, 72);
        a.setXRot(Mth.clamp(pitch, -40, 40)); a.xRotO = a.getXRot();
        a.pose(pose);
        a.shownPose = a.previousPose = pose;
        a.poseSince = 0;
        a.tickCount = Mth.floor(age);
        Careful.draw(a, stack, buffers, to -> Minecraft.getInstance().getEntityRenderDispatcher().render(a, at.x - cam.x, at.y - cam.y, at.z - cam.z, yaw, age - Mth.floor(age), stack, to, light));
    }
}
