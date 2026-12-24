package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.SceneCopy;
import com.jayptucker.heroesevolved.sonic.SonicDaze;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Ringing ears and swimming sight after a sonic's voice hits ({@code sonic/SonicDaze}), as every client sees them.
 *
 * <p>For everyone: a struck body jolts for half a second ({@link #jolt}), a dazed one reels on its feet
 * ({@link #reel}, from {@code mixin/SonicDazeBodyMixin}), and a halo of sound shivers round its head
 * ({@code SonicArt.drawLive}).
 *
 * <p>For the player whose ears ring, from inside, all in proportion to how dazed they are: a high whine in the ears
 * that fades as the daze drains ({@link Tinnitus}, on the master channel so it isn't muffled itself), the rest of the
 * world muffled under it ({@link #duck}, through {@code DazeView.duck}), a white wash on a hard hit, the view rolling
 * slowly, and double vision: the frame drawn twice more, a rose copy and an azure copy drifting apart round it, with a
 * little blur once it is bad. A tap leaves a couple of seconds of whine; a full held scream, ten seconds of reeling.
 * The view's roll follows the camera shake setting, the wash the flash settings.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SonicDazeClient {
    /** How long a struck body jolts, in ticks. */
    public static final float JOLT_TICKS = 9;

    private record State(float level, long at, float kick) {}

    private static final Map<Integer, State> DAZED = new HashMap<>();
    private static ClientLevel world;
    private static Tinnitus ringing;

    private SonicDazeClient() {}

    public static void receive(int entity, float level, float kick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (world != mc.level) { DAZED.clear(); world = mc.level; }
        if (level <= 0) DAZED.remove(entity);
        else DAZED.put(entity, new State(level, mc.level.getGameTime(), kick));
    }

    /** How dazed this entity is now, 0 to 1. */
    public static float level(Entity entity, float partial) {
        State s = state(entity);
        return s == null ? 0 : SonicDaze.decayed(s.level, entity.level().getGameTime() - s.at + partial);
    }

    /** How hard the last hit still shakes it, 0 to 1: strong at once, gone after {@link #JOLT_TICKS}. */
    public static float jolt(Entity entity, float partial) {
        State s = state(entity);
        if (s == null) return 0;
        float since = entity.level().getGameTime() - s.at + partial;
        if (since >= JOLT_TICKS) return 0;
        float left = 1 - since / JOLT_TICKS;
        return Math.min(1, s.kick * 4) * left * left;
    }

    /** Whether any body in view is dazed (for {@code SonicArt.live}). */
    public static boolean any() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level == world && !DAZED.isEmpty();
    }

    /** The ids of every dazed body, for drawing. */
    public static Iterable<Integer> dazed() { return DAZED.keySet(); }

    private static State state(Entity entity) {
        if (entity == null || entity.level() != world) return null;
        return DAZED.get(entity.getId());
    }

    // ------------------------------------------------------------------
    // Bodies (third person)
    // ------------------------------------------------------------------

    /**
     * Called at the end of a living body's rotations, with its feet at the origin and its own axes: a struck body is
     * shaken hard for a moment, and a dazed one sways from side to side and rocks as if the ground were moving.
     */
    public static void reel(LivingEntity body, PoseStack pose, float partial) {
        State s = state(body);
        if (s == null) return;
        float level = level(body, partial), jolt = jolt(body, partial);
        if (level <= 0 && jolt <= 0) return;
        float t = body.level().getGameTime() % 24000 + partial + body.getId() * 7.3F;
        if (jolt > 0) {
            float h = body.getBbHeight();
            pose.translate(Mth.sin(t * 9.7F) * .06F * jolt, Mth.sin(t * 13.1F) * .025F * jolt * h, Mth.cos(t * 8.3F) * .05F * jolt);
        }
        if (level > 0) {
            float k = Mth.clamp(level * 1.4F, 0, 1);
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * .19F) * 8 * k + Mth.sin(t * 2.3F) * 3 * jolt));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * .13F + 1.7F) * 4 * k));
        }
    }

    // ------------------------------------------------------------------
    // Your own ears and eyes
    // ------------------------------------------------------------------

    private static float own(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? 0 : level(mc.player, partial);
    }

    /** How loud the world is through the ringing: 1 when it isn't, down to 0.3 at its worst. */
    public static float duck() {
        float level = own(0);
        return level <= 0 ? 1 : 1 - .7F * Mth.clamp(level * 1.25F, 0, 1);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) { DAZED.clear(); world = mc.level; }
        if (world == null) return;
        long now = world.getGameTime();
        DAZED.entrySet().removeIf(e -> SonicDaze.decayed(e.getValue().level, now - e.getValue().at) <= 0
                && now - e.getValue().at > JOLT_TICKS || world.getEntity(e.getKey()) == null);
        if (own(0) > 0 && (ringing == null || ringing.isStopped())) {
            ringing = new Tinnitus();
            try {
                mc.getSoundManager().play(ringing);
            } catch (RuntimeException failed) {
                ringing = null;
            }
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        DAZED.clear();
        world = null;
        ringing = null;
    }

    /** The view rolls slowly with the daze and shudders as each hit lands. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || DazeView.active()) return;
        float partial = (float) event.getPartialTick();
        float level = own(partial), jolt = jolt(mc.player, partial);
        if (level <= 0 && jolt <= 0) return;
        float t = mc.player.level().getGameTime() % 24000 + partial, comfort = VisualComfort.shakeScale();
        float k = Mth.clamp(level * 1.3F, 0, 1);
        event.setRoll(event.getRoll() + (Mth.sin(t * .11F) * 4.5F * k + Mth.sin(t * 2.9F) * 1.6F * jolt) * comfort);
    }

    /**
     * Double vision, a little blur and a white wash, drawn over the world before the HUD. Even when something else
     * (a preview) hides the HUD, the eyes still swim.
     */
    @SubscribeEvent(priority = EventPriority.HIGH, receiveCanceled = true)
    public static void eyes(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || DazeView.active()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float level = own(partial), jolt = jolt(mc.player, partial);
        if (level <= 0 && jolt <= 0) return;
        float t = mc.player.level().getGameTime() % 24000 + partial;
        // Near its worst, the view softens a little (never more than a light blur: dazed, not blind).
        int blur = Math.round(2 * Mth.clamp((level - .55F) / .45F, 0, 1));
        if (blur > 0) {
            var option = mc.options.menuBackgroundBlurriness();
            int was = option.get();
            try {
                option.set(blur);
                mc.gameRenderer.processBlurEffect(partial);
            } finally {
                option.set(was);
            }
            mc.getMainRenderTarget().bindWrite(false);
        }
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float k = Mth.clamp(level * 1.2F, 0, 1);
        if (k > .02F) {
            int texture = SceneCopy.take();
            if (texture >= 0) {
                // Two ghosts drifting apart round the view, one rose and one azure: the eyes can't agree.
                float drift = (.004F + .016F * k) * w;
                float dx = Mth.cos(t * .07F) * drift, dy = Mth.sin(t * .053F) * drift * .45F;
                float alpha = .12F + .16F * k;
                ghost(g, texture, w, h, dx, dy, 1F, .62F, .74F, alpha);
                ghost(g, texture, w, h, -dx, -dy, .55F, .76F, 1F, alpha);
            }
        }
        // A hard hit whites out the view for a moment.
        if (jolt > 0) {
            int wash = VisualComfort.flashAlpha(Math.round(150 * jolt * jolt));
            if (wash > 0) g.fill(0, 0, w, h, wash << 24 | 0xFFF8EE);
        }
    }

    /** The frame drawn again, tinted, shifted by ({@code dx}, {@code dy}) GUI pixels and faded in. */
    static void ghost(GuiGraphics g, int texture, int w, int h, float dx, float dy, float r, float gr, float b, float alpha) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(r, gr, b, alpha);
        try {
            Matrix4f m = g.pose().last().pose();
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            // A touch larger than the screen, so its shifted edge never shows (and things far from the middle double more).
            float mx = Math.abs(dx) + w * .012F, my = Math.abs(dy) + h * .012F;
            float x0 = dx - mx, x1 = dx + w + mx, y0 = dy - my, y1 = dy + h + my;
            // The copy is stored upside down: its first row is the bottom of the screen.
            out.addVertex(m, x0, y1, 0).setUv(0, 0);
            out.addVertex(m, x1, y1, 0).setUv(1, 0);
            out.addVertex(m, x1, y0, 0).setUv(1, 1);
            out.addVertex(m, x0, y0, 0).setUv(0, 1);
            MeshData mesh = out.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }

    /**
     * The ringing in your ears: a thin high whine, looping, as loud as the daze is deep, gone when it drains. On the
     * master channel, so the muffling it brings doesn't muffle it too.
     */
    static final class Tinnitus extends AbstractTickableSoundInstance {
        Tinnitus() {
            super(ModSounds.SONIC_TINNITUS.get(), SoundSource.MASTER, RandomSource.create());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            volume = .01F;
        }

        @Override public void tick() {
            float level = own(0);
            if (level <= 0) {
                stop();
                return;
            }
            float k = Mth.clamp(level * 1.25F, 0, 1);
            volume = .05F + .55F * k;
            pitch = .96F + .08F * k;
        }
    }
}
