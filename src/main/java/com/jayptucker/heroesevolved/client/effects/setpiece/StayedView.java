package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.StayedPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Players of another world, seen behind a seam ({@code worldwalking/Glimpse}): each a body of its own that is in no
 * level, with their own skin and gear, walking as they walk. Drawn by {@link OldWalkView} with everything else in there.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class StayedView {
    private static final class Seen { RemotePlayer body; int land; Vec3 to; float yaw, pitch; int steps; long heard; }
    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private StayedView() {}

    public static void accept(StayedPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Seen s = SEEN.get(p.who().getId());
        if (s == null || s.body.level() != level) {
            s = new Seen();
            s.body = new RemotePlayer(level, p.who());
            s.body.moveTo(p.at().x, p.at().y, p.at().z, p.yaw(), p.pitch());
            s.body.yHeadRot = s.body.yHeadRotO = s.body.yBodyRot = s.body.yBodyRotO = p.yaw();
            s.body.setOldPosAndRot();
            SEEN.put(p.who().getId(), s);
        }
        s.land = p.land(); s.to = p.at(); s.yaw = p.yaw(); s.pitch = p.pitch(); s.steps = 3; s.heard = level.getGameTime();
        s.body.setPose(p.crouched() ? Pose.CROUCHING : Pose.STANDING);
        if (!p.worn().isEmpty()) for (EquipmentSlot slot : EquipmentSlot.values()) if (slot != EquipmentSlot.BODY && slot.ordinal() < p.worn().size()) s.body.setItemSlot(slot, p.worn().get(slot.ordinal()));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (SEEN.isEmpty() || mc.isPaused() || mc.level == null) return;
        SEEN.values().removeIf(s -> s.body.level() != mc.level || mc.level.getGameTime() - s.heard > 30);
        for (Seen s : SEEN.values()) {
            RemotePlayer b = s.body;
            b.setOldPosAndRot();
            b.yHeadRotO = b.yHeadRot; b.yBodyRotO = b.yBodyRot;
            b.tickCount++;
            if (s.steps > 0) {
                float k = 1F / s.steps--;
                Vec3 at = b.position().lerp(s.to, k);
                b.setPos(at.x, at.y, at.z);
                b.yHeadRot = Mth.rotLerp(k, b.yHeadRot, s.yaw);
                b.setXRot(Mth.lerp(k, b.getXRot(), s.pitch));
            }
            // The body follows the head as a walking one does, and the legs go as fast as it moves.
            b.yBodyRot += Mth.clamp(Mth.wrapDegrees(b.yHeadRot - b.yBodyRot), -50, 50) * .25F;
            b.setYRot(b.yHeadRot);
            double gone = b.position().subtract(b.xo, b.yo, b.zo).horizontalDistance();
            b.walkAnimation.update((float) Math.min(1, gone * 4), .4F);
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) SEEN.clear(); }

    static void draw(int land, Canvas c, PoseStack pose, MultiBufferSource.BufferSource buffers, float partial) {
        for (Seen s : SEEN.values()) if (s.land == land) OldWalkView.body(s.body, s.body.getPosition(partial).subtract(c.camera()), pose, buffers, partial);
    }
}
