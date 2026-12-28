package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.radiation.RadiationMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** What the previews need of Induced Radioactivity's own package: somebody with as much in them as a picture wants. */
public final class RadiationPreviewLink {
    private RadiationPreviewLink() {}

    public static void reset(ServerPlayer p) { RadiationService.stopAll(p); core(p, 60); }
    public static void core(ServerPlayer p, double amount) { Core.set(p, amount); if (Core.CORE.authorized(p)) Core.CORE.sync(p, true); }
    public static void fighting(ServerPlayer p) { Core.fought(p); }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return RadiationMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { RadiationMoves.release(p, move); }
    public static void again(ServerPlayer p, Move move) { if (move == Move.LEAP) RadiationLeap.again(p); else Masses.again(p); }
    public static void sick(ServerPlayer p, Entity t, int depth) { RadiationSickness.give((LivingEntity) t, p, depth); }
    public static void surge(ServerPlayer p) { Core.CORE.surge(p, true); }
    public static void surgeEnds(ServerPlayer p) { Core.CORE.endSurge(p); }
    public static void slag(ServerPlayer p) { for (int i = 0; i < 5; i++) RadiationHidden.letDown(p); }
    public static void kill(ServerPlayer p, Entity t) { RadiationSkills.onKill(p, (LivingEntity) t); }
}
