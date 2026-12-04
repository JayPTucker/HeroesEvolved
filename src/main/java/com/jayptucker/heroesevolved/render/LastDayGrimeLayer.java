package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.intro.IntroScene;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Dust and blood on Odessa's people once the Last Day's wave has gone over them: grey-brown grit settling on the crown and
 * shoulders and round the feet, and on some of them cuts from the flying debris. Nothing is synced: how much dust is on
 * someone is how long ago the wave reached where they stand ({@link IntroScene#lastDayDust}), the same sum the server uses
 * to knock them down, and who bleeds is picked from their id. Guynorman and Theresa get it too (Theresa worst of all),
 * and Peter once the fight is over; Noah, Claire and the agents were never out in it. Drawn by {@code tools/GenerateStoryActorTextures.java}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class LastDayGrimeLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/last_day_" + name + ".png");
    }

    private static final ResourceLocation PLAYER_DUST = texture("dust_player"), PLAYER_BLOOD = texture("blood_player"),
            VILLAGER_DUST = texture("dust_villager"), VILLAGER_BLOOD = texture("blood_villager");

    /** How thick the dust is at its thickest: enough to grey them over, not to bury their clothes. */
    private static final float DUST = 0.7F;

    private final boolean villager;
    /** Only on the body itself, not the skin's outer layer: grit on an empty hat or jacket box is a plate round them. */
    private final boolean inner;

    private LastDayGrimeLayer(RenderLayerParent<T, M> renderer, boolean villager) { this(renderer, villager, false); }

    private LastDayGrimeLayer(RenderLayerParent<T, M> renderer, boolean villager, boolean inner) {
        super(renderer);
        this.villager = villager;
        this.inner = inner;
    }

    /** For a story actor's renderer ({@code StoryActorRenderer}). */
    public static LastDayGrimeLayer<StoryActorEntity, PlayerModel<StoryActorEntity>> actors(RenderLayerParent<StoryActorEntity, PlayerModel<StoryActorEntity>> renderer) {
        return new LastDayGrimeLayer<>(renderer, false);
    }

    /** For any renderer on the player model: Odessa's people ({@code CivilianRenderer}). */
    public static <T extends LivingEntity> LastDayGrimeLayer<T, PlayerModel<T>> players(RenderLayerParent<T, PlayerModel<T>> renderer) {
        return new LastDayGrimeLayer<>(renderer, false, true);
    }

    /**
     * Draws {@code model} with only the body's own parts showing, the outer layer (hat, jacket, sleeves, trouser legs)
     * hidden: for anything laid over a player-model skin whose outer layer is mostly empty (dust, frost).
     */
    public static void inner(PlayerModel<?> model, Runnable draw) {
        boolean hat = model.hat.visible, jacket = model.jacket.visible, rs = model.rightSleeve.visible, ls = model.leftSleeve.visible,
                rp = model.rightPants.visible, lp = model.leftPants.visible;
        model.hat.visible = model.jacket.visible = model.rightSleeve.visible = model.leftSleeve.visible = false;
        model.rightPants.visible = model.leftPants.visible = false;
        try { draw.run(); }
        finally {
            model.hat.visible = hat; model.jacket.visible = jacket; model.rightSleeve.visible = rs; model.leftSleeve.visible = ls;
            model.rightPants.visible = rp; model.leftPants.visible = lp;
        }
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        LivingEntityRenderer<Villager, VillagerModel<Villager>> renderer = event.getRenderer(EntityType.VILLAGER);
        if (renderer != null) renderer.addLayer(new LastDayGrimeLayer<>(renderer, true));
    }

    /** How much of each a body carries, from 0 to 1: [dust, blood]. */
    private static float[] grime(LivingEntity body, float partial) {
        float dust = IntroScene.lastDayDust(body, partial);
        if (dust <= 0) return null;
        float blood;
        if (body instanceof StoryActorEntity actor) {
            blood = switch (actor.role()) {
                case THERESA -> 1;
                case GUYNORMAN -> 0.9F;
                default -> -1;
            };
            if (blood < 0) return null;
        } else {
            // About half of them were cut by the flying stone; whoever lies on the ground under it always was.
            boolean cut = Math.floorMod(body.getUUID().hashCode(), 100) < 45 || body.getPose() == net.minecraft.world.entity.Pose.SLEEPING;
            blood = cut ? 0.85F : 0;
        }
        return new float[] {dust, blood * dust};
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float swing, float amount, float partial,
                       float age, float yaw, float pitch) {
        if (body.isInvisible()) return;
        float[] g = grime(body, partial);
        if (g == null) return;
        M model = getParentModel();
        // A villager's hat and its brim are see-through when it wears none: dust on them would be a plate round the head.
        net.minecraft.client.model.geom.ModelPart hat = villager ? ((VillagerModel<?>) model).getHead().getChild("hat") : null;
        boolean shown = hat != null && hat.visible;
        if (hat != null) hat.visible = false;
        Runnable draw = () -> {
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(villager ? VILLAGER_DUST : PLAYER_DUST)), light,
                    OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (255 * DUST * g[0]), 255, 255, 255));
            if (g[1] > 0) model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(villager ? VILLAGER_BLOOD : PLAYER_BLOOD)),
                    light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (255 * g[1]), 255, 255, 255));
        };
        if (inner && model instanceof PlayerModel<?> player) inner(player, draw);
        else draw.run();
        if (hat != null) hat.visible = shown;
    }
}
