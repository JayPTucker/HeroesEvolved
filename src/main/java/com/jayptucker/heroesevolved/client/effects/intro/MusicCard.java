package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * The black card a new player sees while Odessa loads for the Last Day: headphones round a music note, and a word that
 * the story is told with music, so turn it up (with the Music volume as it stands now). About seven seconds, timed on the
 * real clock so it runs on through the dimension change, and drawn over the "Loading terrain" screen as well as the HUD (even with F1),
 * so the move into the city never shows between. Started by {@code TimeIntroPayload.PROLOGUE_MUSIC_CARD}, which the server
 * sends when a player joins the Last Day (PrologueService.join).
 */
public final class MusicCard {
    /** How long the card holds, then how long its black takes to clear; its words fade in and out at each end. */
    public static final long HOLD_MS = 7000, CLEAR_MS = 1000, FADE_MS = 800;
    private static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/music_card.png");
    private static final int ICON_SIZE = 56;
    private static long shownAt = -1;
    /** For previews, which run muted: the Music and Master volumes (percent) to show instead of the real ones. */
    public static int[] shownVolumes;

    private MusicCard() {}

    /** Shows the card from now. */
    public static void show() { shownAt = Util.getMillis(); }

    /** Whether the card (or its clearing black) is still on screen. */
    public static boolean showing() { return shownAt >= 0 && Util.getMillis() - shownAt < HOLD_MS + CLEAR_MS; }

    public static void reset() { shownAt = -1; }

    static void draw(GuiGraphics g) {
        if (!showing()) return;
        Minecraft mc = Minecraft.getInstance();
        long t = Util.getMillis() - shownAt;
        int width = g.guiWidth(), height = g.guiHeight();
        float black = t < HOLD_MS ? 1 : 1 - (t - HOLD_MS) / (float) CLEAR_MS;
        // In front of everything: the HUD's layers each draw a step nearer with the depth test on (and the GUI's render
        // types switch it back on whatever is set), so a card at an ordinary depth fought the waiting room's black tint
        // and flickered. The nearest depth the GUI's projection still shows is its far plane less 11000.
        g.flush();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.pose().pushPose();
        g.pose().translate(0, 0, net.neoforged.neoforge.client.ClientHooks.getGuiFarPlane() - 11_000F - 20);
        g.fill(0, 0, width, height, (Math.round(Mth.clamp(black, 0, 1) * 255) << 24));
        float words = Mth.clamp(Math.min(t / (float) FADE_MS, (HOLD_MS - t) / (float) FADE_MS), 0, 1);
        words = words * words * (3 - 2 * words);
        if (words > 0.02F) {
            int top = height / 2 - 52;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1, 1, 1, words);
            g.blit(ICON, width / 2 - ICON_SIZE / 2, top, ICON_SIZE, ICON_SIZE, 0, 0, 128, 128, 128, 128);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            int alpha = Math.max(5, Math.round(words * 255)) << 24;
            int y = top + ICON_SIZE + 12;
            g.pose().pushPose();
            g.pose().translate(width / 2F, y, 0);
            g.pose().scale(1.5F, 1.5F, 1);
            Component title = Component.translatable("prologue.heroesevolved.music_card.title");
            g.drawString(mc.font, title, -mc.font.width(title) / 2, 0, 0xFFFFFF | alpha, false);
            g.pose().popPose();
            y += 20;
            Component how = Component.translatable("prologue.heroesevolved.music_card.how");
            g.drawString(mc.font, how, (width - mc.font.width(how)) / 2, y, 0xB8B8B8 | alpha, false);
            y += 14;
            // The volume it is at now, so a muted Music slider is caught before the story starts.
            int music = shownVolumes != null ? shownVolumes[0] : Math.round(mc.options.getSoundSourceVolume(SoundSource.MUSIC) * 100);
            int master = shownVolumes != null ? shownVolumes[1] : Math.round(mc.options.getSoundSourceVolume(SoundSource.MASTER) * 100);
            Component now = music == 0 || master == 0
                    ? Component.translatable(master == 0 ? "prologue.heroesevolved.music_card.master_off" : "prologue.heroesevolved.music_card.off")
                    .withStyle(ChatFormatting.GOLD)
                    : Component.translatable("prologue.heroesevolved.music_card.now", music);
            g.drawString(mc.font, now, (width - mc.font.width(now)) / 2, y, (music == 0 || master == 0 ? 0xF2B84B : 0x8A8A8A) | alpha, false);
        }
        g.pose().popPose();
        g.flush();
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    public static final class Events {
        /** Over the whole HUD, chat included; after the layers, so it shows with the HUD hidden (F1) as well. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void gui(RenderGuiEvent.Post event) { draw(event.getGuiGraphics()); }

        /** Over the "Loading terrain" screen of the move into the city, so the card never blinks out. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void screen(ScreenEvent.Render.Post event) {
            if (event.getScreen() instanceof ReceivingLevelScreen) draw(event.getGuiGraphics());
        }

        @SubscribeEvent public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { reset(); }
    }
}
