package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.network.SnapBodyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

/** Draws a body that folded through space where it landed at once, ending vanilla's three-tick slide. */
public final class ClientSnap {
    private ClientSnap() {}

    public static void snap(SnapBodyPayload payload) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var body = mc.level.getEntity(payload.entity());
        // The local player's own position comes from its own teleport, which already lands at once.
        if (body == null || body == mc.player) return;
        body.lerpTo(payload.x(), payload.y(), payload.z(), body.getYRot(), body.getXRot(), 0);
        body.setPos(payload.x(), payload.y(), payload.z());
        body.setOldPosAndRot();
        if (body instanceof LivingEntity living) {
            living.yBodyRotO = living.yBodyRot;
            living.yHeadRotO = living.yHeadRot;
        }
    }
}
