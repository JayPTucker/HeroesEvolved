package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildFalls;
import com.jayptucker.heroesevolved.client.town.FirstTownClient;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.RebornLeadPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.List;

/** The tracker's panel for Volume Two: what to do next, and how far off and which way it is (reborn/Beat). */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class RebornClient {
    private static final int TEAL = 0xFF7FD8D0;
    private static RebornLeadPayload known = RebornLeadPayload.NOTHING;

    private RebornClient() {}

    public static void heard(RebornLeadPayload payload) { known = payload; }
    public static RebornLeadPayload known() { return known; }

    /** Whether the panel has something to say. Until they have found the town, the town's own does ({@link FirstTownClient}). */
    public static boolean leading() { return !known.line().isEmpty() && !FirstTownClient.ahead(); }

    /** The panel at {@code x, y}, {@code w} wide. Returns its height. */
    public static int track(GuiGraphics g, int x, int y, int w) {
        Minecraft mc = Minecraft.getInstance();
        if (!leading() || mc.player == null) return 0;
        Font font = mc.font;
        Component way = way(mc);
        List<FormattedCharSequence> lines = font.split(Component.literal(known.line()), w - 10);
        int h = 7 + 10 + lines.size() * 10 + (way == null ? 0 : 10);
        g.fill(x, y, x + w, y + h, 0x88000000);
        g.fill(x, y, x + 2, y + h, TEAL);
        int ty = y + 5;
        g.drawString(font, Component.translatable("reborn.heroesevolved.tracker" + (known.chapter() == 2 ? ".two" : "")).withStyle(ChatFormatting.ITALIC), x + 6, ty, 0xFF8FB8B4, false);
        ty += 10;
        for (FormattedCharSequence line : lines) { g.drawString(font, line, x + 6, ty, 0xFFFFFFFF, true); ty += 10; }
        if (way != null) g.drawString(font, way, x + 6, ty, 0xFFC8C8C8, false);
        return h;
    }

    /** "220 blocks south", in the world it is in and until they are there; else null. */
    private static Component way(Minecraft mc) {
        if (known.to().isEmpty() || mc.level.dimension() != NewWorld.WORLD) return null;
        Vec3 me = mc.player.position(), there = Vec3.atCenterOf(known.to().get());
        int off = (int) Math.round(Math.hypot(there.x - me.x, there.z - me.z));
        if (off < 12) return null;
        if (off > 200) off = Math.round(off / 10F) * 10;
        return Component.translatable("newworld.heroesevolved.tracker.town.off", off, BuildFalls.way(me, there));
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { known = RebornLeadPayload.NOTHING; }
}
