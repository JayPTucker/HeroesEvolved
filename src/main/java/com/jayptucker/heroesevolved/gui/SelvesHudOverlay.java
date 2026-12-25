package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.DuplicationClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Two things a Duplicator's own view does: it folds shut from both sides like a paper screen as they change which one they
 * are in, and a turned-down corner of paper shows at its edge for a foe that one of the others can see and they can't.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SelvesHudOverlay {
    private static final int CREAM = 0xFFF1D6, SHADE = 0xC9B48E, CITRON = 0xFFE4F23A, CORAL = 0xFFFF7A5C, CORAL_DARK = 0xFFA8301C;
    private static final int PLEATS = 7;

    private SelvesHudOverlay() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "selves"), SelvesHudOverlay::render);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        float partial = delta.getGameTimeDeltaPartialTick(true);
        if (!mc.options.hideGui) corners(g, mc, partial);
        screen(g, DuplicationClient.screen(partial));
    }

    /** Pleats from both sides, closer together the less of them there is room for, each with one side lit. */
    private static void screen(GuiGraphics g, float shut) {
        if (shut <= .01F) return;
        int w = g.guiWidth(), h = g.guiHeight();
        float half = w * .5F * shut;
        for (int i = 0; i < PLEATS * 2; i++) {
            int a = Math.round(half * i / (PLEATS * 2)), b = Math.round(half * (i + 1) / (PLEATS * 2));
            float k = (i % 2 == 0 ? .04F : .62F) + .3F * (1 - shut);
            int colour = 0xFF000000 | mix(k);
            g.fill(a, 0, b, h, colour);
            g.fill(w - b, 0, w - a, h, colour);
        }
        int edge = Math.round(half);
        g.fill(edge - 2, 0, edge, h, CITRON);
        g.fill(w - edge, 0, w - edge + 2, h, CITRON);
    }
    private static int mix(float k) {
        k = Mth.clamp(k, 0, 1);
        int out = 0;
        for (int s = 16; s >= 0; s -= 8) out |= Math.round(Mth.lerp(k, CREAM >> s & 255, SHADE >> s & 255)) << s;
        return out;
    }

    /** At the side it is on, lower the further behind them it is; larger the nearer it has come to any of them. */
    private static void corners(GuiGraphics g, Minecraft mc, float partial) {
        int w = g.guiWidth(), h = g.guiHeight();
        for (LivingEntity foe : DuplicationClient.behind()) {
            Vec3 to = foe.getPosition(partial).subtract(mc.player.getPosition(partial));
            float turn = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - mc.player.getViewYRot(partial));
            boolean right = turn > 0;
            double near = foe.distanceTo(mc.player);
            for (var one : DuplicationClient.bodies(mc.player.getId())) near = Math.min(near, foe.distanceTo(one));
            int size = Math.round(Mth.clamp(20 - (float) near * 1.1F, 8, 18)), y = Math.round(h * (.34F + .4F * Mth.clamp((Math.abs(turn) - 40) / 140, 0, 1)));
            boolean close = near < 3.5 && (mc.level.getGameTime() / 3) % 2 == 0;
            // A corner turned down: a triangle with its point toward the middle, its fold darker.
            for (int i = 0; i <= size; i++) {
                int half = size - i, x = right ? w - 1 - i : i;
                g.fill(x, y - half - 1, x + 1, y + half + 2, 0xFF000000 | CREAM);
                if (half > 0) { g.fill(x, y - half, x + 1, y, close ? 0xFFFFFFFF : CORAL); g.fill(x, y, x + 1, y + half + 1, CORAL_DARK); }
            }
        }
    }
}
