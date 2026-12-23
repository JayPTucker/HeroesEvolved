package com.jayptucker.heroesevolved.wither;

import net.minecraft.server.level.ServerPlayer;

/**
 * The multiplayer check's way into Claire's fight (-PcheckOnly=story): the parts of the Wither and her cage a staged
 * check needs and the fight keeps package-private. Never bundled into the mod JAR (src/uitest).
 */
public final class ClaireCheck {
    private ClaireCheck() {}

    /** Into the open Wither fight, held still on the dais with nothing cast, so the client can look at her. Empty when it worked. */
    public static String enter(ServerPlayer p) {
        com.jayptucker.heroesevolved.cutscene.ChapterTitles.mark(p, com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter.FOUR);
        if (!WitherArena.enter(p)) return "the breach wouldn't let the player in";
        RiftWitherEntity boss = WitherArena.boss();
        if (boss == null) return "no Wither came";
        boss.skipArrival();
        boss.still(true);
        boss.holdOff(100_000);
        boss.claireIfDue();
        // Nearer the dais than the way in, so the client's photographs of her cage and spool are close enough to read.
        var at = WitherGeometry.floor().add(0, 0, -13);
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, -40);
        return boss.claire == null ? "the Wither had no Claire in its fight" : "";
    }

    /** Her life and drinks so far, and whether her thread is cut: for the report. */
    public static String describe() {
        RiftWitherEntity boss = WitherArena.boss();
        return boss == null || boss.claire == null ? "no Claire" : boss.claire.describe();
    }

    /** One blow on the boss, so it drinks her. */
    public static boolean hit(ServerPlayer p) {
        RiftWitherEntity boss = WitherArena.boss();
        if (boss == null) return false;
        boss.unward();
        boss.invulnerableTime = 0;
        return boss.hurt(boss.damageSources().playerAttack(p), 40);
    }

    /** The spool broken by {@code p}: her thread cut, the Wither reels. */
    public static boolean cut(ServerPlayer p) {
        RiftWitherEntity boss = WitherArena.boss();
        if (boss == null || boss.claire == null || boss.claire.spool == null) return false;
        ClaireSpool spool = boss.claire.spool;
        spool.take(spool.getMaxHealth() * 2, p);
        return boss.claire.cut();
    }

    /** Its killing blow, from {@code p}: its death, then her freeing. */
    public static boolean kill(ServerPlayer p) {
        RiftWitherEntity boss = WitherArena.boss();
        if (boss == null) return false;
        boss.unward();
        boss.setHealth(1);
        boss.invulnerableTime = 0;
        boss.hurt(boss.damageSources().playerAttack(p), 3);
        return boss.dying();
    }
}
