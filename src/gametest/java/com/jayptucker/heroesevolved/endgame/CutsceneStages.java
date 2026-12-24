package com.jayptucker.heroesevolved.endgame;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;

/** The End's fight taken from one scene to the next, for the tests of what a cutscene protects (cutscene/CutsceneGuardGameTests). */
public final class CutsceneStages {
    private final EndBattle.Encounter e;
    private final ServerPlayer p;
    private CutsceneStages(EndBattle.Encounter e, ServerPlayer p) { this.e = e; this.p = p; }

    public static void run(GameTestHelper h, BiConsumer<ServerPlayer, CutsceneStages> body) {
        // The mobs are looked for around them: in a busy run that ground wasn't loaded for looking yet, and none were found.
        var end = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.END);
        var at = net.minecraft.core.BlockPos.containing(EndGeometry.center(0).add(14.5, 0, 17.5));
        // (They stand two blocks to the side of the player, which is the next chunk.)
        var beside = at.east(3);
        for (var spot : java.util.List.of(at, beside)) end.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, true);
        h.startSequence().thenWaitUntil(() -> {
                    for (var spot : java.util.List.of(at, beside)) h.assertTrue(end.isPositionEntityTicking(spot)
                            && end.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(spot)), "The island is loading");
                })
                .thenExecute(() -> {
                    try { play(h, body); }
                    finally { for (var spot : java.util.List.of(at, beside)) end.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, false); }
                }).thenSucceed();
    }
    private static void play(GameTestHelper h, BiConsumer<ServerPlayer, CutsceneStages> body) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 14.5, 17.5);
            body.accept(p, new CutsceneStages(e, p));
        } finally { EndBattleGameTests.clean(h); }
    }
    public void fall() { e.dragonDown(e.dragon.damageSources().playerAttack(p)); }
    public void change() { e.startChange(); }
    public void sylar() { e.unmasked(EndGeometry.center(e.data.floor)); e.standUp(); if (e.dragon != null) e.dragon.discard(); e.beginSylar(); }
    public void dies() { e.sylar.setHealth(1); e.sylar.invulnerableTime = 0; e.hit(e.sylar, e.sylar.damageSources().playerAttack(p), 500, false); }
}
