package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.gui.screen.GuideScreen;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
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
 * The client's copy of its Journal Objectives ({@code journal/Objectives}, Trello #295), and the two things that make
 * the Journal hard to miss: a toast when one is done, and a tracker on the right of the screen with the objective being
 * followed and any reward waiting, naming the Journal's key.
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

    /** 0 open, 1 done with its reward waiting, 2 claimed, 3 not this player's (another world's, or not come to yet). */
    public static int state(Objectives.Objective objective) {
        int i = Objectives.ALL.indexOf(objective);
        return i >= 0 && i < states.size() ? states.get(i) : 3;
    }

    public static int claimable() { int n = 0; for (int s : states) if (s == 1) n++; return n; }

    public static int done() { int n = 0; for (int s : states) if (s == 1 || s == 2) n++; return n; }

    /** Whether {@code objective} is one of this player's ({@code Objectives.listed}). */
    public static boolean listed(Objectives.Objective objective) { return state(objective) != 3; }
    public static int all() { int n = 0; for (int s : states) if (s != 3) n++; return n; }

    public static String tracked() { return tracked; }

    public static boolean hidden() { return Objectives.HIDDEN.equals(tracked); }

    /** The objective the tracker shows: the one followed while it is open, else the first open one; null if hidden or all done. */
    public static Objectives.Objective current() {
        if (!known() || hidden()) return null;
        Objectives.Objective chosen = Objectives.find(tracked);
        if (chosen != null && state(chosen) == 0) return chosen;
        for (Objectives.Objective o : Objectives.ALL) if (state(o) == 0) return o;
        return null;
    }

    /** The Journal's key as the player has it bound, or the way in through the inventory. */
    public static Component journalKey() {
        return ModKeyMappings.OPEN_JOURNAL.isUnbound() ? Component.translatable("guide.heroesevolved.journal_shortcut") : GuideScreen.key(ModKeyMappings.OPEN_JOURNAL);
    }

    // ------------------------------------------------------------------
    // The toast
    // ------------------------------------------------------------------

    /** "Objective done: Wake Up / Reward waiting in your Journal [J]", with the objective's own item. */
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
            line = Component.translatable("objective.heroesevolved.toast.claim", journalKey());
            // As wide as its words (a vanilla toast is 160, too narrow for "Objective done: Answering the Call").
            Font font = Minecraft.getInstance().font;
            width = Math.max(160, Math.min(300, 30 + Math.max(font.width(title), font.width(line)) + 8));
        }

        @Override public int width() { return width; }

        @Override public Visibility render(GuiGraphics g, ToastComponent toasts, long shown) {
            Font font = toasts.getMinecraft().font;
            background(g, width);
            ItemStack icon = objective == null ? new ItemStack(Items.WRITABLE_BOOK) : objective.iconStack();
            g.renderFakeItem(icon.isEmpty() ? new ItemStack(Items.WRITABLE_BOOK) : icon, 8, 8);
            g.drawString(font, font.plainSubstrByWidth(title.getString(), width - 36), 30, 7, 0xFFE8C766, false);
            g.drawString(font, font.plainSubstrByWidth(line.getString(), width - 36), 30, 18, 0xFFFFFFFF, false);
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

    /** The tracker: a small panel on the right, under the effect icons, while no screen is open. */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Tracker {
        static final int WIDTH = 150;
        /** How far down it reaches, as a rule. */
        private static final int ROOM = 64;

        @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "objective_tracker"), (g, delta) -> draw(g));
        }

        public static void draw(GuiGraphics g) {
            // (A panel across an awakening or an Ultimate hides half of what the camera left their eyes for.)
            if (FlareWatchClient.announcing() || UltimateCamera.playing()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui || mc.screen != null || mc.getDebugOverlay().showDebugScreen() || !known()) return;
            // (Nor over somebody speaking in passing: at 1080p their box reaches as high as this does.)
            if (ClientBossLives.fighting() || com.jayptucker.heroesevolved.gui.screen.DialogueScreen.passingUp()) return;
            Objectives.Objective next = current();
            int waiting = claimable(), above = 0, x = g.guiWidth() - WIDTH - 4;
            // (Under a field note, not behind it: at 1080p a long one reaches a third of the way down.)
            int top = Math.max(Math.max(54, g.guiHeight() / 3), PlayerGuidance.cardBottom() + 3);
            // (On a small screen a line said in passing reaches as high as this: it is there for a few seconds, and is read first.)
            if (DialogueScreen.passingTop() < top + ROOM) return;
            // The town they saw from the sky, until they get there: before anything the Journal picks, and over what they picked themselves.
            if (!hidden() && com.jayptucker.heroesevolved.client.town.FirstTownClient.ahead()) {
                above = com.jayptucker.heroesevolved.client.town.FirstTownClient.track(g, x, top, WIDTH) + 3;
            // And after that whatever Volume Two asks of them next.
            } else if (!hidden() && com.jayptucker.heroesevolved.client.reborn.RebornClient.leading())
                above = com.jayptucker.heroesevolved.client.reborn.RebornClient.track(g, x, top, WIDTH) + 3;
            if (above > 0 && Objectives.AUTO.equals(tracked)) next = null;
            if (next == null && waiting == 0) return;
            Font font = mc.font;
            int w = WIDTH, y = top + above;
            List<FormattedCharSequence> hint = next == null ? List.of() : font.split(hint(next), w - 10);
            if (hint.size() > 4) {
                // Four lines at most, the last ending in an ellipsis rather than mid-sentence.
                StringBuilder fourth = new StringBuilder();
                hint.get(3).accept((index, style, codePoint) -> { fourth.appendCodePoint(codePoint); return true; });
                String cut = font.plainSubstrByWidth(fourth.toString(), w - 10 - font.width("…")).stripTrailing() + "…";
                hint = new java.util.ArrayList<>(hint.subList(0, 3));
                hint.add(FormattedCharSequence.forward(cut, net.minecraft.network.chat.Style.EMPTY));
            }
            List<FormattedCharSequence> claim = waiting == 0 ? List.of() : font.split(Component.translatable(
                    waiting == 1 ? "objective.heroesevolved.tracker.waiting_one" : "objective.heroesevolved.tracker.waiting", waiting, journalKey()), w - 10);
            int h = 6 + (next == null ? 0 : 10 + 10 + hint.size() * 9) + (waiting > 0 ? 1 + claim.size() * 9 : 0) + 2;
            g.fill(x, y, x + w, y + h, 0x88000000);
            g.fill(x, y, x + 2, y + h, 0xFFE8C766);
            int ty = y + 5;
            if (next != null) {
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
            }
            if (waiting > 0) {
                ty += 1;
                for (FormattedCharSequence line : claim) { g.drawString(font, line, x + 6, ty, 0xFFE8C766, false); ty += 9; }
            }
        }
    }
}
