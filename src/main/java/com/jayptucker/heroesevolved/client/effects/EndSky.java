package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndView;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.io.IOException;

/**
 * The End's sky while its two fights last: each part of them has its own light and its own weather, so a dark Dragon, or a
 * man in its skin, always stands against something, and a change of phase changes the whole island. It fades in over
 * vanilla's sky as a fight begins and out of the way before his black hole opens, and the fog takes the horizon's colour.
 *
 * <p>Drawn by our own shader ({@code shaders/core/heroes_endsky}) in the sky pass. A shader pack paints its own sky over
 * anything drawn there (docs/agents/shaders.md), so under one only the fog's colour is ours.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class EndSky {
    /** One part's sky: the light on the horizon, overhead and on the cloud's edges; how much cloud, how hard it winds round, how it darkens; its wind; how often it flashes. */
    private record Mood(float[] low, float[] high, float[] veil, float cloud, float winds, float dark, float wind, float flashes) {}
    private static float[] c(double r, double g, double b) { return new float[] {(float) r, (float) g, (float) b}; }

    private static final Mood
            /** The Dragon under its Seal: a cold, pale dusk behind it, and hardly any wind. */
            SEALED = new Mood(c(.250, .235, .345), c(.030, .028, .062), c(.66, .63, .86), .34F, .10F, .10F, .35F, 0),
            /** The Seal is broken: a storm, lit from inside. */
            STORM = new Mood(c(.135, .215, .275), c(.020, .034, .058), c(.50, .74, .86), .86F, .45F, .52F, 2.3F, 1),
            /** Its heart is open: everything overhead winds into it, over a burning edge. */
            HEART = new Mood(c(.440, .190, .130), c(.050, .014, .030), c(1.0, .58, .36), .70F, 1.9F, .45F, 1.5F, .35F),
            /** It has fallen. Nothing moves. */
            HUSH = new Mood(c(.105, .095, .140), c(.010, .009, .018), c(.40, .37, .52), .14F, .05F, .10F, .08F, 0),
            /** The man: a still, grey light with nowhere to hide in it. */
            SKIN = new Mood(c(.235, .215, .270), c(.032, .029, .050), c(.60, .55, .72), .22F, .05F, .12F, .30F, 0),
            /** The wings: violet, and the cloud streaming off them. */
            WINGS = new Mood(c(.300, .165, .420), c(.034, .014, .070), c(.80, .54, 1.0), .62F, .80F, .34F, 1.7F, .25F),
            /** The Dragon again, all of it: a white edge to the world, and black over it. */
            WHOLE = new Mood(c(.520, .410, .620), c(.014, .006, .030), c(.95, .82, 1.0), .78F, 2.6F, .62F, 1.0F, .5F);

    private static ShaderInstance shader;
    private static Mood now = SEALED;
    private static final float[] low = c(0, 0, 0), high = c(0, 0, 0), veil = c(0, 0, 0);
    private static float cloud, winds, dark, wind, flashes, there, was, drift, drifted;
    private static float flash, flashX = 1, flashY = .3F, flashZ;

    private EndSky() {}

    @SubscribeEvent public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_endsky"), DefaultVertexFormat.POSITION), s -> shader = s);
        } catch (IOException | RuntimeException failed) {
            HeroesEvolved.LOGGER.warn("The End's fights keep vanilla's sky: its shader did not load", failed);
        }
    }

    private static Mood of(EndView view) {
        return switch (view.stage()) {
            case EndBattle.DRAGON -> view.phase() == 1 ? SEALED : view.phase() == 2 ? STORM : HEART;
            case EndBattle.FALL, EndBattle.CHANGE -> HUSH;
            case EndBattle.SYLAR -> view.phase() == 1 ? SKIN : view.phase() == 2 ? WINGS : WHOLE;
            case EndBattle.VICTORY -> SKIN;
            // The Dragon speaking, before it fights: the sky it will fight under.
            case EndBattle.GREETING -> view.greeting() ? SEALED : null;
            default -> null;
        };
    }

    private static boolean here() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == Level.END;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().isPaused()) return;
        if (!here()) { there = was = 0; return; }
        was = there;
        EndView view = EndClientState.view();
        Mood want = of(view);
        // His last words are said under a quiet sky, and it is gone before the hole opens.
        boolean on = want != null && !(view.stage() == EndBattle.VICTORY && view.stageAge() > 40);
        boolean first = there <= 0.001F;
        if (want != null) now = want;
        there += ((on ? 1 : 0) - there) * (on ? .05F : .035F);
        if (!on && there < .004F) there = 0;
        if (there <= 0) return;
        float k = first ? 1 : .035F;
        for (int i = 0; i < 3; i++) {
            low[i] += (now.low[i] - low[i]) * k;
            high[i] += (now.high[i] - high[i]) * k;
            veil[i] += (now.veil[i] - veil[i]) * k;
        }
        cloud += (now.cloud - cloud) * k; winds += (now.winds - winds) * k * .5F; dark += (now.dark - dark) * k; wind += (now.wind - wind) * k; flashes += (now.flashes - flashes) * k;
        drifted = drift;
        drift += wind * .0016F;
        flash *= .78F;
        var random = Minecraft.getInstance().level.random;
        if (flashes > .05F && random.nextFloat() < flashes * .022F) {
            float a = random.nextFloat() * Mth.TWO_PI;
            flashX = Mth.cos(a); flashZ = Mth.sin(a); flashY = .12F + random.nextFloat() * .4F;
            flash = .35F + random.nextFloat() * .4F;
        }
    }

    /** How far this fight's sky has come over vanilla's, 0 to 1. */
    private static float there(float partial) { return Mth.clamp(Mth.lerp(partial, was, there), 0, 1); }

    @SubscribeEvent public static void fogColour(ViewportEvent.ComputeFogColor event) {
        if (!here() || there <= 0 || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float k = there((float) event.getPartialTick()) * .85F;
        event.setRed(Mth.lerp(k, event.getRed(), low[0] * .82F));
        event.setGreen(Mth.lerp(k, event.getGreen(), low[1] * .82F));
        event.setBlue(Mth.lerp(k, event.getBlue(), low[2] * .82F));
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || shader == null || !here() || EffectShaders.pack()) return;
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), seen = there(partial);
        if (seen <= .002F) return;
        shader.safeGetUniform("Low").set(low[0], low[1], low[2]);
        shader.safeGetUniform("High").set(high[0], high[1], high[2]);
        shader.safeGetUniform("Veil").set(veil[0], veil[1], veil[2]);
        shader.safeGetUniform("Cloth").set(cloud, winds, dark);
        shader.safeGetUniform("Flash").set(flashX, flashY, flashZ, flash);
        shader.safeGetUniform("There").set(seen);
        shader.safeGetUniform("Drift").set(Mth.lerp(partial, drifted, drift));

        // The sky is drawn before vanilla turns the render system's model-view to the camera: turn it here.
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> shader);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        float s = 60;
        for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? -s : s, v = i < 2 ? -s : s, d = side * s;
            buf.addVertex(axis == 0 ? d : u, axis == 1 ? d : axis == 0 ? u : v, axis == 2 ? d : v);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
