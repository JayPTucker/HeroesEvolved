package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.capture.Cuffs;
import com.jayptucker.heroesevolved.capture.Downed;
import com.jayptucker.heroesevolved.network.CuffsPayload;
import com.jayptucker.heroesevolved.network.StrugglePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dampener Cuffs and being downed, as the player sees them ({@code capture/Cuffs}, {@code capture/Downed}): hands
 * behind the back on every cuffed body (thrashing while they struggle), no first-person hands, and, for the wearer, the
 * arrow key to press next with how far out they are. A downed player sees how long they have.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class CuffsClient {
    private CuffsClient() {}

    private record State(boolean struggling, float progress, long since) {}
    private static final Map<Integer, State> STATES = new ConcurrentHashMap<>();
    /** The wearer's own: the key wanted, when a hit stops struggling until, and the last press sent. */
    private static int want = -1;
    private static long pausedUntil, lastSent = -1000;
    private static float shownProgress;
    /** Players this client made crawl, so it lets go of only its own forced pose. */
    private static final java.util.Set<Integer> CRAWLING = new java.util.HashSet<>();

    public static void accept(CuffsPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (!p.cuffed()) {
            Cuffs.CLIENT.remove(p.entity());
            STATES.remove(p.entity());
            if (mc.player != null && mc.player.getId() == p.entity()) want = -1;
            return;
        }
        Cuffs.CLIENT.add(p.entity());
        long now = mc.level == null ? 0 : mc.level.getGameTime();
        STATES.put(p.entity(), new State(p.struggling(), p.progress(), now));
        if (mc.player != null && mc.player.getId() == p.entity()) {
            if (p.want() >= 0) want = p.want();
            pausedUntil = now + p.paused();
        }
    }

    /** A player down, or up again: theirs is the countdown when it is the local player. */
    public static void downed(com.jayptucker.heroesevolved.network.DownedPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (p.left() > 0) Downed.CLIENT.add(p.entity());
        else Downed.CLIENT.remove(p.entity());
        if (mc.player != null && mc.player.getId() == p.entity()) Downed.CLIENT_LEFT[0] = p.left();
    }

    public static boolean cuffed(int id) { return Cuffs.CLIENT.contains(id); }

    public static boolean struggling(int id) {
        State s = STATES.get(id);
        return s != null && s.struggling;
    }

    // ------------------------------------------------------------------
    // The pose (PowerArmPoses asks)
    // ------------------------------------------------------------------

    /**
     * Wrists together at the small of the back; while struggling the shoulders wrench against the chain, one then the
     * other, and never quite still when they aren't.
     */
    public static void pose(PlayerModel<?> model, LivingEntity entity, float ageInTicks) {
        boolean fight = struggling(entity.getId());
        float breathe = Mth.sin(ageInTicks * 0.08F) * 0.025F;
        float wrench = fight ? Mth.sin(ageInTicks * 1.3F) * 0.16F : 0;
        float twist = fight ? Mth.sin(ageInTicks * 0.65F) * 0.12F : 0;
        model.rightArm.xRot = 0.52F + breathe + wrench;
        model.rightArm.yRot = 0.08F;
        model.rightArm.zRot = -0.40F - Math.abs(wrench) * 0.4F;
        model.leftArm.xRot = 0.52F + breathe - wrench;
        model.leftArm.yRot = -0.08F;
        model.leftArm.zRot = 0.40F + Math.abs(wrench) * 0.4F;
        model.body.yRot += twist * 0.5F;
        model.head.xRot += fight ? 0.18F : 0.05F;
        model.hat.copyFrom(model.head);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.jacket.copyFrom(model.body);
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void key(InputEvent.Key e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getAction() != GLFW.GLFW_PRESS || mc.screen != null || mc.player == null || mc.level == null || !cuffed(mc.player.getId())) return;
        int key = switch (e.getKey()) {
            case GLFW.GLFW_KEY_UP -> Cuffs.UP;
            case GLFW.GLFW_KEY_DOWN -> Cuffs.DOWN;
            case GLFW.GLFW_KEY_LEFT -> Cuffs.LEFT;
            case GLFW.GLFW_KEY_RIGHT -> Cuffs.RIGHT;
            default -> -1;
        };
        long now = mc.level.getGameTime();
        // A clock behind the last press or pause (another world, or a rejoin, Trello #279) would hold every key up.
        if (lastSent > now) lastSent = -1000;
        if (pausedUntil > now + Cuffs.HIT_PAUSE) pausedUntil = 0;
        if (key < 0 || now < pausedUntil || now - lastSent < Cuffs.PRESS_GAP) return;
        lastSent = now;
        PacketDistributor.sendToServer(new StrugglePayload(key));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hands(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && (cuffed(mc.player.getId()) || Downed.downed(mc.player))) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) return;
        if (Downed.CLIENT_LEFT[0] > 1) Downed.CLIENT_LEFT[0]--;
        // A forced pose set on the server never reaches a client, and every client works out each player's pose
        // itself: the downed crawl here, on every body this client draws.
        for (var other : mc.level.players()) {
            boolean down = Downed.downed(other);
            if (down && other.getForcedPose() != Pose.SWIMMING) { other.setForcedPose(Pose.SWIMMING); CRAWLING.add(other.getId()); }
            else if (!down && CRAWLING.remove(other.getId()) && other.getForcedPose() == Pose.SWIMMING) other.setForcedPose(null);
        }
        State s = STATES.get(mc.player.getId());
        shownProgress += ((s == null ? 0 : s.progress) - shownProgress) * 0.3F;
    }

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        lastSent = -1000;
        pausedUntil = 0;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        Cuffs.CLIENT.clear();
        STATES.clear();
        want = -1;
        lastSent = -1000;
        pausedUntil = 0;
        Downed.CLIENT_LEFT[0] = 0;
        Downed.CLIENT.clear();
        CRAWLING.clear();
    }

    // ------------------------------------------------------------------
    // The HUD
    // ------------------------------------------------------------------

    private static final String[] ARROWS = {"↑", "↓", "←", "→"};

    /** A layer above every other (the chat's included, which would cover the arrows while messages show). */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Hud {
        @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "cuffs"), (g, delta) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player == null || mc.level == null || mc.options.hideGui) return;
                draw(mc, g);
            });
        }
    }

    private static void draw(Minecraft mc, GuiGraphics g) {
        Font font = mc.font;
        int w = g.guiWidth(), h = g.guiHeight();
        if (Downed.downed(mc.player)) {
            int s = (Downed.CLIENT_LEFT[0] + 19) / 20;
            Component line = Component.translatable("downed.heroesevolved.hud", s).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            g.drawCenteredString(font, line, w / 2, h / 2 + 24, 0xFFFFFF);
            g.drawCenteredString(font, Component.translatable("downed.heroesevolved.hud_help").withStyle(ChatFormatting.GRAY), w / 2, h / 2 + 36, 0xFFFFFF);
            return;
        }
        if (!cuffed(mc.player.getId())) return;
        long now = mc.level.getGameTime();
        int y = h - 92;
        boolean stopped = now < pausedUntil;
        boolean ready = !stopped && now - lastSent >= Cuffs.PRESS_GAP;
        Component title = stopped ? Component.translatable("cuffs.heroesevolved.hud_hit").withStyle(ChatFormatting.RED)
                : Component.translatable("cuffs.heroesevolved.hud").withStyle(ChatFormatting.GRAY);
        g.drawCenteredString(font, title, w / 2, y - 14, 0xFFFFFF);
        // The four arrows, the one wanted lit (and pulsing when a press will count).
        for (int i = 0; i < 4; i++) {
            int x = w / 2 - 42 + i * 24;
            boolean lit = i == want && !stopped;
            int box = lit ? (ready ? 0xE0F2C14E : 0xA0806A30) : 0x80202020;
            g.fill(x, y, x + 18, y + 18, box);
            g.renderOutline(x, y, 18, 18, lit ? 0xFFFFE08A : 0xFF555555);
            g.drawCenteredString(font, ARROWS[i], x + 9, y + 5, lit ? 0xFF201000 : 0xFF888888);
        }
        // How far out.
        int bx = w / 2 - 50, by = y + 24;
        g.fill(bx, by, bx + 100, by + 4, 0xA0000000);
        g.fill(bx, by, bx + Math.round(100 * Mth.clamp(shownProgress, 0, 1)), by + 4, stopped ? 0xFFB03A2E : 0xFF7FD4E6);
    }
}
