package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.radiation.Core;
import com.jayptucker.heroesevolved.radiation.RadiationSkills;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/**
 * Geiger, for the one who has it alone: whoever has a dose is outlined through walls in sick green ({@code ForcedGlowMixin},
 * {@code GlowColourMixin}). A client isn't told what effects anybody else has, so it goes by the drawing of the dose itself
 * ({@link Piece#RAD_SICK}), which comes again every second for as long as they've got it.
 */
public final class ClientGeiger {
    public static final int COLOUR = 0x9FCE2C;
    private static final Map<Integer, Long> HEARD = new HashMap<>();
    private ClientGeiger() {}

    public static void heard(Piece piece, int entity) {
        var level = Minecraft.getInstance().level;
        if (piece != Piece.RAD_SICK || level == null) return;
        long now = level.getGameTime();
        HEARD.values().removeIf(at -> Math.abs(now - at) > 40);
        HEARD.put(entity, now);
    }
    public static boolean sees(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (HEARD.isEmpty() || mc.player == null || mc.level == null || e == mc.player) return false;
        Long at = HEARD.get(e.getId());
        if (at == null || Math.abs(mc.level.getGameTime() - at) > 24 || !e.isAlive()) return false;
        var held = ClientReserves.get(mc.player.getId(), "radiation");
        return held != null && held.flag(Core.GEIGER) && e.distanceToSqr(mc.player) <= RadiationSkills.GEIGER_REACH * RadiationSkills.GEIGER_REACH;
    }
}
