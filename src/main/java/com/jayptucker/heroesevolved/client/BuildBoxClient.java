package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.BuildBoxPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The box an admin is marking round a build (builds/BuildMarking), drawn for them alone: orange at the first corner, blue
 * at the second, white all round; red where it is more than a build can be. While they mark, their empty hand breaks and
 * opens nothing.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BuildBoxClient {
    private static BuildBoxPayload box;

    private BuildBoxClient() {}

    public static void accept(BuildBoxPayload p) { box = p; }

    /** The box shown now, or null (previews). */
    public static BuildBoxPayload shown() { return box; }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || box == null || !box.marking()) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(RenderType.lines());
        if (box.a() != null && box.b() != null) {
            BlockPos min = BlockPos.min(box.a(), box.b()), max = BlockPos.max(box.a(), box.b()), size = max.subtract(min);
            boolean big = Math.max(size.getX(), Math.max(size.getY(), size.getZ())) >= com.jayptucker.heroesevolved.builds.BuildCopy.MOST;
            AABB all = AABB.encapsulatingFullBlocks(min, max).move(-eye.x, -eye.y, -eye.z);
            LevelRenderer.renderLineBox(pose, lines, all.inflate(.02), 1, big ? .25F : 1, big ? .2F : 1, 1);
            // Its floor plan every eight blocks up, so a tall one can be judged from the ground.
            for (double y = all.minY + 8; y < all.maxY; y += 8) LevelRenderer.renderLineBox(pose, lines, new AABB(all.minX, y, all.minZ, all.maxX, y, all.maxZ).inflate(.02), 1, big ? .25F : 1, big ? .2F : 1, .35F);
        }
        if (box.a() != null) LevelRenderer.renderLineBox(pose, lines, new AABB(box.a()).move(-eye.x, -eye.y, -eye.z).inflate(.04), 1, .55F, .15F, 1);
        if (box.b() != null) LevelRenderer.renderLineBox(pose, lines, new AABB(box.b()).move(-eye.x, -eye.y, -eye.z).inflate(.04), .3F, .7F, 1, 1);
        buffers.endBatch(RenderType.lines());
    }

    private static boolean marking(Player p) { return p.level().isClientSide && box != null && box.marking() && p.getMainHandItem().isEmpty(); }

    @SubscribeEvent public static void left(PlayerInteractEvent.LeftClickBlock event) { if (marking(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent public static void right(PlayerInteractEvent.RightClickBlock event) {
        if (!marking(event.getEntity())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { box = null; }
}
