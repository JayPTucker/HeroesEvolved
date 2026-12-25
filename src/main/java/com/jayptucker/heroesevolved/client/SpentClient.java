package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.Spent;
import com.jayptucker.heroesevolved.endgame.SpentMotion;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Out of lives in the End's fight ({@link Spent}), on the screen of whoever is down on their knee: they see it from that
 * height, breathing; they can look round and nothing else; and a line at the top says what they are waiting for. It goes by
 * the gesture the server has them in, so it begins and ends with it, wherever they are (they come home on that knee too).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SpentClient {
    private static final int FADE = 12;
    /** How far a knee brings the eyes down, in blocks. */
    private static final double LOW = .68;
    private static int fade;
    private static float low, lowOld;
    /** What the line last said, for as long as it takes to fade. */
    private static String line = "dragon";

    private SpentClient() {}

    private static boolean kneels(@org.jetbrains.annotations.Nullable LocalPlayer me) { return me != null && ClientArmPoseState.get(me.getId()) == ArmPose.END_SPENT; }

    /** Whether this player is out of lives in a fight that is still going on round them. */
    public static boolean out() {
        int stage = EndClientState.view().stage();
        return kneels(Minecraft.getInstance().player) && stage >= EndBattle.DRAGON && stage <= EndBattle.SYLAR;
    }

    /** Whether the line is on the screen, even fading (field notes make way for it). */
    public static boolean showing() { return fade > 0; }

    /** How far down their eyes are, in blocks: down with the knee, and a little up and down with every breath. */
    public static double low(float partial) {
        float k = Mth.lerp(partial, lowOld, low);
        LocalPlayer me = Minecraft.getInstance().player;
        if (k <= 0 || me == null) return 0;
        float age = kneels(me) ? ClientArmPoseState.ageTicks(me.getId()) : 0;
        return LOW * k * k * (3 - 2 * k) - .035 * SpentMotion.breath(age) * SpentMotion.hard(age);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        boolean out = out();
        if (out) line = EndClientState.view().stage() == EndBattle.SYLAR ? "sylar" : "dragon";
        fade = Math.clamp(fade + (out ? 1 : -1), 0, FADE);
        lowOld = low;
        low = Mth.clamp(low + (kneels(mc.player) ? 1 / SpentMotion.KNEE : -.08F), 0, 1);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { fade = 0; low = lowOld = 0; }

    /** They aren't going anywhere. (The server holds them there too: a client that kept walking would be put back over and over.) */
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (event.getEntity() != Minecraft.getInstance().player || !kneels(Minecraft.getInstance().player)) return;
        var input = event.getInput();
        input.forwardImpulse = 0; input.leftImpulse = 0; input.jumping = false; input.shiftKeyDown = false;
        input.up = input.down = input.left = input.right = false;
    }

    @SubscribeEvent public static void hold(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer self) || !kneels(self)) return;
        self.setDeltaMovement(0, Math.min(0, self.getDeltaMovement().y), 0);
        self.setSprinting(false);
    }

    /** Neither hand is free: one is all that holds them up. */
    @SubscribeEvent public static void keys(InputEvent.InteractionKeyMappingTriggered event) {
        if (kneels(Minecraft.getInstance().player)) { event.setSwingHand(false); event.setCanceled(true); }
    }

    private static void draw(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (fade == 0 || mc.options.hideGui || mc.player == null) return;
        float alpha = Math.clamp((fade + (out() ? partial : -partial)) / FADE, 0, 1);
        var head = Component.translatable("lives.heroesevolved.spent.hud").withStyle(s -> s.withBold(true));
        var lines = mc.font.split(Component.translatable("lives.heroesevolved.spent.hud." + line), Math.min(g.guiWidth() - 24, 260));
        int width = mc.font.width(head);
        for (var one : lines) width = Math.max(width, mc.font.width(one));
        int y = 18;
        for (var boss : ((com.jayptucker.heroesevolved.mixin.BossOverlayAccess) mc.gui.getBossOverlay()).heroes$events().values()) y += PaintedBossBar.height(boss);
        int x = (g.guiWidth() - width) / 2, solid = Math.max(4, Math.round(alpha * 255)) << 24;
        g.fill(x - 7, y - 5, x + width + 7, y + 11 + lines.size() * 10 + 3, Math.round(alpha * 0x80) << 24 | 0x120A06);
        g.fill(x - 7, y - 5, x + width + 7, y - 4, solid | Spent.COLOR.getValue());
        g.drawString(mc.font, head, (g.guiWidth() - mc.font.width(head)) / 2, y, solid | Spent.COLOR.getValue(), false);
        y += 11;
        for (var one : lines) {
            g.drawString(mc.font, one, (g.guiWidth() - mc.font.width(one)) / 2, y, solid | 0xF2E6DC, false);
            y += 10;
        }
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Layers {
        @SubscribeEvent public static void register(RegisterGuiLayersEvent e) {
            e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "spent"), (g, delta) -> draw(g, delta.getGameTimeDeltaPartialTick(false)));
        }
    }
}
