package com.jayptucker.heroesevolved.client.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildFalls;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.town.TownAheadPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What this client knows of the first town (town/TownAheadPayload): which way it is and how far, for the
 * tracker until they get there; and the lamp on its dome, for {@code client/effects/setpiece/LampArt}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FirstTownClient {
    private static TownAheadPayload known = TownAheadPayload.NOWHERE;

    private FirstTownClient() {}

    public static void heard(TownAheadPayload payload) { known = payload; }

    /** The town, while this client is in its world, or null. */
    public static TownAheadPayload.@Nullable Place town() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null || mc.level.dimension() != NewWorld.WORLD ? null : known.town().orElse(null);
    }

    /** Its buildings, for a drawing of it from far off; none where there is no town. */
    public static List<TownAheadPayload.House> houses() { return town() == null ? List.of() : known.houses(); }

    /** Whether the tracker leads to it: they are in its world and haven't been there. */
    public static boolean ahead() { return town() != null && !known.arrived(); }

    /** Whether they are in it now, or as near as makes no difference. */
    public static boolean inTown() {
        Minecraft mc = Minecraft.getInstance();
        return town() != null && known.arrived() && mc.player != null && mc.player.blockPosition().closerThan(town().bell(), 96);
    }

    /** The tracker's lines for it at {@code x, y}, {@code w} wide: what they saw, and how far off and which way it is. Returns their height. */
    public static int track(GuiGraphics g, int x, int y, int w) {
        Minecraft mc = Minecraft.getInstance();
        TownAheadPayload.Place town = town();
        if (town == null || mc.player == null) return 0;
        Font font = mc.font;
        Vec3 me = mc.player.position(), there = Vec3.atCenterOf(town.bell());
        int off = (int) Math.round(Math.hypot(there.x - me.x, there.z - me.z));
        // To the nearest ten from far away: it was seen once, from the sky.
        if (off > 200) off = Math.round(off / 10F) * 10;
        List<FormattedCharSequence> title = font.split(Component.translatable("newworld.heroesevolved.tracker.town"), w - 10);
        int h = 6 + title.size() * 10 + 10;
        g.fill(x, y, x + w, y + h, 0x88000000);
        g.fill(x, y, x + 2, y + h, 0xFFDCE8F4);
        int ty = y + 4;
        for (FormattedCharSequence line : title) { g.drawString(font, line, x + 6, ty, 0xFFFFFFFF, true); ty += 10; }
        g.drawString(font, Component.translatable("newworld.heroesevolved.tracker.town.off", off, BuildFalls.way(me, there)), x + 6, ty, 0xFFC8C8C8, false);
        return h;
    }

    /** A little dust over the lab's floor, drawn in under the map table: there is air down there. */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        TownAheadPayload.Place town = town();
        if (town == null || !town.hidden() || mc.isPaused() || mc.player == null || mc.level.random.nextInt(14) != 0) return;
        BlockPos table = town.boards();
        if (!mc.player.blockPosition().closerThan(table, 14) || !mc.level.hasChunkAt(table)) return;
        double a = mc.level.random.nextDouble() * Math.PI * 2, r = 1.3 + mc.level.random.nextDouble() * .9;
        Vec3 from = new Vec3(table.getX() + .5 + Math.cos(a) * r, table.getY() + .06, table.getZ() + .5 + Math.sin(a) * r);
        mc.level.addParticle(ParticleTypes.WHITE_ASH, from.x, from.y, from.z, -Math.cos(a) * .03, .002, -Math.sin(a) * .03);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { known = TownAheadPayload.NOWHERE; }
}
