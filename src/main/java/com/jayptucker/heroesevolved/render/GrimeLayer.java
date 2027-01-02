package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.intro.IntroScene;
import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.jayptucker.heroesevolved.client.newworld.GrimeClient;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Dirt and blood on whoever has fallen into the new world, for a day: patches that wrap round the body, thickest on the crown,
 * the shoulders, the back and the feet, in one of two patterns, and one of four sets of cuts, picked from their id.
 * <ul>
 *     <li>The fall: whoever {@code newworld/Grime} says, from the strike on ({@link GrimeClient}), always cut; the dirt
 *     thins and the blood dries brown as the day goes. On their own hands in first person too ({@link #firstPersonArm}).</li>
 *     <li>The ending that is undone: whoever has tried it 2,473 times, and whoever Hiro's sword bursts in the hands of ({@link UndoneFilm#filthy}).</li>
 * </ul>
 * It is laid over the skin just drawn, outer layer and all, and only where that skin has a pixel ({@link Laid}), so a hood
 * or a jacket is dirty and an empty hat layer stays empty. Drawn by {@code tools/generate-grime.py}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class GrimeLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + name + ".png");
    }

    private static final ResourceLocation[] EARTH = {texture("grime_earth_0"), texture("grime_earth_1")}, CUTS = {texture("grime_cuts_0"), texture("grime_cuts_1"), texture("grime_cuts_2"), texture("grime_cuts_3")};
    /** One more over those, on whoever has been through the end 2,473 times: thick enough to be red still in the light of the fire. */
    private static final ResourceLocation WORN = texture("grime_cuts_worn");

    private GrimeLayer(RenderLayerParent<T, M> renderer) { super(renderer); }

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
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer players) players.addLayer(new GrimeLayer<>(players));
    }

    /** What a body carries: how much dirt and blood, from 0 to 1, how dry the blood is, and which dirt and cuts. */
    private record Grime(float dirt, float blood, float dry, ResourceLocation ground, ResourceLocation cuts, @Nullable ResourceLocation more) {
        Grime(float dirt, float blood, float dry, ResourceLocation ground, ResourceLocation cuts) { this(dirt, blood, dry, ground, cuts, null); }
        int dirtColor() { return FastColor.ARGB32.color((int) (255 * dirt), 255, 255, 255); }
        /** Red as it runs, brown once it has dried. */
        int bloodColor() { return FastColor.ARGB32.color((int) (255 * blood), 255 - (int) (105 * dry), 255 - (int) (20 * dry), 255 - (int) (60 * dry)); }
    }

    private static @Nullable Grime grime(LivingEntity body, float partial) {
        if (!(body instanceof Player)) return null;
        // Which of them is on whom: theirs for good.
        var who = body instanceof UndoneFilm.Themself again ? again.whose().getUUID() : body.getUUID();
        int pick = Math.floorMod(who.hashCode() >> 7, 2 * CUTS.length);
        ResourceLocation cuts = CUTS[pick % CUTS.length];
        // (All of that has been worse for them than one fall: the cuts they will have from it, and far more over them.)
        if (UndoneFilm.filthy(body)) return new Grime(1, 1, 0, EARTH[pick / CUTS.length], cuts, WORN);
        float age = GrimeClient.age(body, partial);
        return age < 0 ? null : new Grime(com.jayptucker.heroesevolved.newworld.Grime.dirt(age), com.jayptucker.heroesevolved.newworld.Grime.blood(age),
                com.jayptucker.heroesevolved.newworld.Grime.dry(age), EARTH[pick / CUTS.length], cuts);
    }

    /** One of the pictures laid over a body, and the colour (argb) it is laid in. */
    public record Mark(ResourceLocation texture, int color) {}
    /** What is on {@code body} now, for whoever paints its skin again and draws it without its layers ({@code aged/BurntBodies}). */
    public static java.util.List<Mark> marks(LivingEntity body) {
        Grime g = grime(body, 0);
        if (g == null) return java.util.List.of();
        Mark ground = new Mark(g.ground, g.dirtColor()), cuts = new Mark(g.cuts, g.bloodColor());
        return g.more == null ? java.util.List.of(ground, cuts) : java.util.List.of(ground, cuts, new Mark(g.more, g.bloodColor()));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float swing, float amount, float partial,
                       float age, float yaw, float pitch) {
        if (body.isInvisible() || com.jayptucker.heroesevolved.compat.iris.IrisLink.shadowPass()) return;
        Grime g = grime(body, partial);
        if (g == null) return;
        M model = getParentModel();
        int hurt = LivingEntityRenderer.getOverlayCoords(body, 0);
        model.renderToBuffer(pose, buffers.getBuffer(Laid.over(g.ground)), light, hurt, g.dirtColor());
        if (g.blood > 0) model.renderToBuffer(pose, buffers.getBuffer(Laid.over(g.cuts)), light, hurt, g.bloodColor());
        if (g.more != null) model.renderToBuffer(pose, buffers.getBuffer(Laid.over(g.more)), light, hurt, g.bloodColor());
    }

    /** Whether {@code player} has it on them now, so their first-person hands are drawn with it. */
    public static boolean shows(AbstractClientPlayer player) { return UndoneFilm.filthy(player) || GrimeClient.age(player, 0) >= 0; }

    /** One of {@code player}'s own arms in front of their eyes, as it (and its sleeve) was just posed and drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm side,
                                      ModelPart arm, ModelPart sleeve, float partial) {
        Grime g = shows(player) ? grime(player, partial) : null;
        if (g == null) return;
        boolean sleeved = player.isModelPartShown(side == HumanoidArm.RIGHT ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
        for (boolean blood : new boolean[] {false, true}) {
            var buffer = buffers.getBuffer(Laid.over(blood ? g.cuts : g.ground));
            int color = blood ? g.bloodColor() : g.dirtColor();
            arm.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
            if (sleeved) sleeve.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
        }
    }

    /**
     * Laid over a skin that was just drawn with the same model: it passes only at exactly the depth already there, so it
     * marks the outer layer where the skin has something on it, the body where it hasn't, and never an empty box.
     */
    private static final class Laid extends RenderType {
        private static final java.util.function.Function<ResourceLocation, RenderType> TYPES = net.minecraft.Util.memoize(texture ->
                create(HeroesEvolved.MOD_ID + "_grime", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
                        CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                                .setTextureState(new TextureStateShard(texture, false, false))
                                .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                                .setDepthTestState(EQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false)));

        static RenderType over(ResourceLocation texture) { return TYPES.apply(texture); }

        private Laid(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
