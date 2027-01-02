package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.reborn.RebornClient;
import com.jayptucker.heroesevolved.client.town.FirstTownClient;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.network.ObjectivesPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

import java.util.List;

/**
 * The client's copy of its Objectives ({@code journal/Objectives}, Trello #295), and where they are seen: a toast when one is
 * done, with what it paid, and the panel on the right of the screen with what to do next. There is no page of them: the panel
 * keeps to a few words, and holding the player list's key opens it out to all of it ({@link Tracker}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientObjectives {
    private static List<Integer> states = List.of();
    private static String tracked = Objectives.AUTO;
    private ClientObjectives() {}

    public static void set(ObjectivesPayload payload) {
        states = payload.states();
        tracked = payload.tracked();
        String toast = payload.toast();
        if (!toast.isEmpty()) {
            Objectives.Objective done = toast.startsWith("*") ? null : Objectives.find(toast);
            int count = toast.startsWith("*") ? parse(toast.substring(1)) : 1;
            Minecraft.getInstance().getToasts().addToast(new Done(done, count));
        }
    }

    private static int parse(String text) { try { return Integer.parseInt(text); } catch (NumberFormatException e) { return 1; } }

    @SubscribeEvent public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { states = List.of(); tracked = Objectives.AUTO; }

    /** Whether the server has sent the objectives yet. */
    public static boolean known() { return states.size() == Objectives.ALL.size(); }

    /** What to do for one of them, as the player's own power has it. */
    public static net.minecraft.network.chat.Component hint(Objectives.Objective objective) {
        var power = com.jayptucker.heroesevolved.gui.screen.HeroScreen.power();
        return objective.hint(power == null ? null : power.abilityId());
    }

    /** 0 open, 1 done, 2 not this player's (another world's, or not come to yet). */
    public static int state(Objectives.Objective objective) {
        int i = Objectives.ALL.indexOf(objective);
        return i >= 0 && i < states.size() ? states.get(i) : 2;
    }

    public static String tracked() { return tracked; }

    /** Whether this player has switched the panel off (Settings, in the hero menu). */
    public static boolean hidden() { return !ClientVisualSettings.QUEST_PANEL.get(); }

    /** The objective the tracker shows: the one followed while it is open, else the first open one; null if hidden or all done. */
    public static Objectives.Objective current() {
        if (!known() || hidden()) return null;
        Objectives.Objective chosen = Objectives.find(tracked);
        if (chosen != null && state(chosen) == 0) return chosen;
        for (Objectives.Objective o : Objectives.ALL) if (state(o) == 0) return o;
        return null;
    }

    // ------------------------------------------------------------------
    // The toast
    // ------------------------------------------------------------------

    /** "Objective done: Wake Up / 1 Golden Apple, 60 experience", with the objective's own item. */
    static final class Done implements Toast {
        private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("toast/advancement");
        private final Objectives.Objective objective;
        private final int count;

        private final Component title, line;
        private final int width;

        Done(Objectives.Objective objective, int count) {
            this.objective = objective;
            this.count = count;
            title = objective == null ? Component.translatable("objective.heroesevolved.toast.many", count)
                    : Component.translatable("objective.heroesevolved.toast", objective.title());
            line = objective == null ? Component.translatable("objective.heroesevolved.toast.paid") : Objectives.describe(objective);
            // As wide as its words (a vanilla toast is 160, too narrow for "Objective done: Answering the Call").
            Font font = Minecraft.getInstance().font;
            int most = Math.min(360, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 20);
            width = Math.max(160, Math.min(most, 30 + Math.max(font.width(title), font.width(line)) + 8));
        }

        @Override public int width() { return width; }

        @Override public Visibility render(GuiGraphics g, ToastComponent toasts, long shown) {
            Font font = toasts.getMinecraft().font;
            background(g, width);
            ItemStack icon = objective == null ? new ItemStack(Items.CHEST) : objective.iconStack();
            g.renderFakeItem(icon.isEmpty() ? new ItemStack(Items.CHEST) : icon, 8, 8);
            g.drawString(font, font.ellipsize(title, width - 36).getString(), 30, 7, 0xFFE8C766, false);
            g.drawString(font, font.ellipsize(line, width - 36).getString(), 30, 18, 0xFFFFFFFF, false);
            return shown >= 6000L * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
        }

        /** The advancement toast's frame at any width: its left edge, its middle repeated, its right edge (as SystemToast does). */
        private static void background(GuiGraphics g, int w) {
            int left = 20, right = Math.min(60, w - left);
            g.blitSprite(BACKGROUND, 160, 32, 0, 0, 0, 0, left, 32);
            for (int x = left; x < w - right; x += 64)
                g.blitSprite(BACKGROUND, 160, 32, 32, 0, x, 0, Math.min(64, w - x - right), 32);
            g.blitSprite(BACKGROUND, 160, 32, 160 - right, 0, w - right, 0, right, 32);
        }
    }

    // ------------------------------------------------------------------
    // The tracker
    // ------------------------------------------------------------------

    /**
     * The tracker: a small panel on the right, under the effect icons, while no screen is open. It has a few words; the whole of it
     * is under them while the player list's key is held, and for its first seconds whenever what to do next has changed.
     */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Tracker {
        static final int WIDTH = 150, OPEN_WIDTH = 190;
        /** How far down it reaches, as a rule. */
        private static final int ROOM = 64;
        /** What it keeps clear of at the foot of the screen, and how many lines of an objective's hint it has room for while shut. */
        private static final int FOOT = 30, SHORT = 4;

        @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "objective_tracker"), (g, delta) -> draw(g));
        }

        public static void draw(GuiGraphics g) {
            // (A panel across an awakening or an Ultimate hides half of what the camera left their eyes for.)
            if (hidden() || FlareWatchClient.announcing() || UltimateCamera.playing()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui || mc.screen != null || mc.getDebugOverlay().showDebugScreen() || !known()) return;
            // (Nor over somebody speaking in passing: at 1080p their box reaches as high as this does.)
            if (ClientBossLives.fighting() || DialogueScreen.passingUp()) return;
            // (Under a field note, not behind it: at 1080p a long one reaches a third of the way down.)
            // (Held open there is more to read than fits below that, so it starts right under the effect icons.)
            boolean held = mc.options.keyPlayerList.isDown(), open = held || RebornClient.fresh();
            int top = Math.max(held ? 54 : Math.max(54, g.guiHeight() / 3), PlayerGuidance.cardBottom() + 3);
            // (On a small screen a line said in passing reaches as high as this: it is there for a few seconds, and is read first.)
            if (DialogueScreen.passingTop() < top + ROOM) return;
            int w = open ? OPEN_WIDTH : WIDTH, x = g.guiWidth() - w - 4, foot = g.guiHeight() - FOOT, y = top;
            // The town they saw from the sky, until they get there; and after that whatever Volume Two asks of them next.
            if (FirstTownClient.ahead()) y += FirstTownClient.track(g, x, y, w);
            else if (RebornClient.leading()) y += RebornClient.track(g, x, y, w);
            boolean story = y > top;
            if (open) y += RebornClient.whole(g, x, y, w, foot, story);
            else if (story && !RebornClient.known().full().isEmpty()) y += more(g, x, y, w);
            if (y > top) y += 3;
            // (Under the story it has to be asked for, unless they were set to follow one.)
            if (!story || held || !Objectives.AUTO.equals(tracked)) objective(g, x, y, w, foot, held);
        }

        /** The panel's last line while it is shut: how to read the rest. */
        private static int more(GuiGraphics g, int x, int y, int w) {
            Font font = Minecraft.getInstance().font;
            g.fill(x, y, x + w, y + 11, 0x88000000);
            g.fill(x, y, x + 2, y + 11, 0xFF6F7C86);
            g.drawString(font, font.plainSubstrByWidth(Component.translatable("objective.heroesevolved.tracker.more", KeyText.key(Minecraft.getInstance().options.keyPlayerList)).getString(), w - 10), x + 6, y + 1, 0xFF96A0A8, false);
            return 11;
        }

        /** The next of their objectives, if there is room for it above {@code foot}. */
        private static void objective(GuiGraphics g, int x, int y, int w, int foot, boolean held) {
            Objectives.Objective next = current();
            if (next == null) return;
            Font font = Minecraft.getInstance().font;
            List<FormattedCharSequence> hint = font.split(hint(next), w - 10);
            boolean cut = !held && hint.size() > SHORT;
            hint = cut(font, hint, held ? Math.max(1, (foot - y - 28) / 9) : SHORT, w - 10);
            int h = 6 + 10 + 10 + hint.size() * 9 + 2;
            if (y + h > foot + 9) return;
            g.fill(x, y, x + w, y + h, 0x88000000);
            g.fill(x, y, x + 2, y + h, 0xFFE8C766);
            int ty = y + 5;
            // (A part whose name leaves no room for "Objective" in front of it stands by itself, rather than running out of the box.)
            // (Volume Two's chapters have a short name for this, or theirs would run out of it all the same.)
            Component part = Component.translatable(next.part() == Objectives.Part.TRUTH ? "reborn.heroesevolved.tracker.two" : next.part().volumeTwo() ? "reborn.heroesevolved.tracker"
                    : next.part().key()).withStyle(ChatFormatting.ITALIC);
            Component head = Component.translatable("objective.heroesevolved.tracker", part).withStyle(ChatFormatting.ITALIC);
            g.drawString(font, font.width(head) > w - 10 ? part : head, x + 6, ty, 0xFFB8A57A, false);
            ty += 10;
            g.drawString(font, font.plainSubstrByWidth(next.title().getString(), w - 10), x + 6, ty, 0xFFFFFFFF, true);
            ty += 10;
            for (FormattedCharSequence line : hint) { g.drawString(font, line, x + 6, ty, 0xFFC8C8C8, false); ty += 9; }
            if (cut) more(g, x, y + h, w);
        }

        /** {@code lines}, or the first {@code most} of them, the last ending in an ellipsis rather than mid-sentence. */
        public static List<FormattedCharSequence> cut(Font font, List<FormattedCharSequence> lines, int most, int w) {
            if (lines.size() <= most) return lines;
            StringBuilder last = new StringBuilder();
            lines.get(most - 1).accept((index, style, codePoint) -> { last.appendCodePoint(codePoint); return true; });
            List<FormattedCharSequence> out = new java.util.ArrayList<>(lines.subList(0, most - 1));
            String words = font.plainSubstrByWidth(last.toString(), w - font.width("…")).stripTrailing().replaceAll("[.,:;]+$", "");
            out.add(FormattedCharSequence.forward(words + "…", net.minecraft.network.chat.Style.EMPTY));
            return out;
        }
    }
}
