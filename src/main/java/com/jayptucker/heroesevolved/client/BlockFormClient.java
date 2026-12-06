package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws a shapeshifter in a block's form (Trello #219). Moving, the block shuffles along under them, rocking and
 * hopping a little with each step. Once the server says it has settled ({@code MorphStatePayload.SETTLED}) it slides
 * into its grid cell and is drawn the way the world draws a placed block: the same model, the same random variant for
 * that spot, ambient occlusion and light from its neighbours, faces hidden where they touch other blocks, no name tag,
 * and the thin black outline when someone aims at it. See docs/shapeshifting.md, "Block forms".
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BlockFormClient {
    /** Ticks the block takes to slide into its cell once it settles. */
    public static final int SLIDE = 4;
    /** How far a moving block rocks (degrees) and hops (blocks) at a full walk. */
    static final float ROCK = 7, HOP = .07F;

    /** When each wearer settled on this client, by entity id. */
    private static final Map<Integer, Long> SETTLED = new HashMap<>();

    private BlockFormClient() {}

    /** Called with every morph state: notes when a block wearer settles, and forgets it when they wake or change. */
    static void update(int entity, @Nullable ShapeshiftForm form, boolean settled) {
        var level = Minecraft.getInstance().level;
        if (form == null || !form.isBlock() || !settled) { SETTLED.remove(entity); return; }
        if (level != null) SETTLED.putIfAbsent(entity, level.getGameTime());
    }

    /** Forgets wearers that are gone. */
    static void prune(java.util.function.IntPredicate kept) { SETTLED.keySet().removeIf(id -> !kept.test(id)); }

    /** Whether this client draws {@code entity} as a settled (placed-looking) block. */
    public static boolean settled(int entity) { return SETTLED.containsKey(entity); }

    /** The cell a settled wearer sits in: the one their feet stand in. */
    public static BlockPos cell(Entity player) { return BlockPos.containing(player.getX(), player.getY() + .5, player.getZ()); }

    /**
     * What a player in a block form looks like to anything that names what you aim at (Jade): the block, or null when
     * they wear no block's form (or are mid-change).
     */
    public static @Nullable BlockState seenAsBlock(Entity who) {
        if (!(who instanceof Player player)) return null;
        ShapeshiftForm form = MorphClient.shownForm(player, 0);
        return form == null ? null : form.blockOrNull();
    }

    /** Draws {@code player} as the block; the caller cancels the player's own model. */
    static void render(RenderPlayerEvent.Pre event, Player player, BlockState state, float partial) {
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        Vec3 at = player.getPosition(partial);
        // The pose stack sits at the player's feet plus the crouch offset; the block ignores crouching.
        Vec3 offset = event.getRenderer().getRenderOffset((net.minecraft.client.player.AbstractClientPlayer) player, partial);
        pose.pushPose();
        pose.translate(-offset.x, -offset.y, -offset.z);
        Long since = SETTLED.get(player.getId());
        if (since != null) {
            BlockPos cell = cell(player);
            float k = ease(Mth.clamp((player.level().getGameTime() - since + partial) / SLIDE, 0, 1));
            // Slide from wherever the block was drawn into the cell's own corner.
            pose.translate(Mth.lerp(k, -.5, cell.getX() - at.x), Mth.lerp(k, 0, cell.getY() - at.y), Mth.lerp(k, -.5, cell.getZ() - at.z));
            draw(pose, buffers, player.level(), state, cell, k >= 1);
        } else {
            moving(pose, player, partial);
            draw(pose, buffers, player.level(), state, BlockPos.containing(at.x, at.y + .5, at.z), false);
        }
        pose.popPose();
    }

    /** A moving block rocks onto its leading edge and hops a little with each step, in the direction it travels. */
    private static void moving(PoseStack pose, Player player, float partial) {
        float speed = Math.min(1, player.walkAnimation.speed(partial) * 1.5F), step = player.walkAnimation.position(partial) * .6662F;
        double dx = player.getX() - player.xo, dz = player.getZ() - player.zo, length = Math.sqrt(dx * dx + dz * dz);
        pose.translate(0, Math.abs(Mth.sin(step)) * HOP * speed, 0);
        if (length > 1.0E-3 && speed > .01F) {
            Vector3f axis = new Vector3f((float) (dz / length), 0, (float) (-dx / length));
            pose.mulPose(Axis.of(axis).rotationDegrees(Mth.sin(step) * ROCK * speed));
        }
        pose.translate(-.5, 0, -.5);
    }

    private static float ease(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }

    /**
     * Draws a block whose model sits at the pose's origin, lit as if it stood at {@code at}. With {@code cull}, faces
     * against solid neighbours are left out, exactly as the world leaves them out of a placed block.
     */
    public static void draw(PoseStack pose, MultiBufferSource buffers, BlockAndTintGetter level, BlockState state, BlockPos at, boolean cull) {
        var dispatcher = Minecraft.getInstance().getBlockRenderer();
        var model = dispatcher.getBlockModel(state);
        long seed = state.getSeed(at);
        ModelData data = model.getModelData(level, at, state, ModelData.EMPTY);
        for (RenderType type : model.getRenderTypes(state, RandomSource.create(seed), data))
            dispatcher.getModelRenderer().tesselateBlock(level, model, state, at, pose,
                    buffers.getBuffer(RenderTypeHelper.getMovingBlockRenderType(type)), cull, RandomSource.create(), seed,
                    OverlayTexture.NO_OVERLAY, data, type);
    }

    /** Aiming at a settled block shows the same thin outline a placed block would. */
    @SubscribeEvent public static void outline(RenderHighlightEvent.Entity event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getTarget() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player player)) return;
        if (!settled(player.getId()) || seenAsBlock(player) == null || mc.options.hideGui) return;
        if (!(mc.getCameraEntity() instanceof Player viewer) || !viewer.getAbilities().mayBuild) return;
        Vec3 camera = event.getCamera().getPosition();
        AABB box = new AABB(cell(player)).move(-camera.x, -camera.y, -camera.z);
        LevelRenderer.renderLineBox(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.lines()), box, 0, 0, 0, .4F);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { SETTLED.clear(); }
}
