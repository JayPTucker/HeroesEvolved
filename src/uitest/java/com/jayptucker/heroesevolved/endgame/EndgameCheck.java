package com.jayptucker.heroesevolved.endgame;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The End's step in the multiplayer check ({@code -PcheckOnly=dragon}, {@code uitest/MultiplayerCheckServer}): reaches
 * the fight's package-private parts (the brood's spew, who the talons hold) on a real dedicated server, as
 * {@link EndgamePreview} does on the integrated one. Never bundled into the mod.
 */
public final class EndgameCheck {
    private EndgameCheck() {
    }

    /**
     * Opens the End to the story (a trip that beat Sylar, Claire freed) and wakes the Dragon over the player, held to the moves the
     * check starts. Returns why it couldn't, or nothing.
     */
    public static String begin(ServerPlayer p) {
        com.jayptucker.heroesevolved.story.claire.ClaireStory.storyDone(p.server);
        String said = EndBattle.operatorStart(p, 0);
        var e = EndBattle.current();
        if (e == null || e.boss() == null) return said;
        e.still(true);
        e.holdOff(100000);
        return "";
    }

    /** Hatches a spew now; returns how many wings are in the sky. */
    public static int spew() {
        var brood = EndBattle.current().seal.brood;
        brood.nextSpew = 0;
        brood.spewNow();
        return brood.live();
    }

    public static int wings() {
        var e = EndBattle.current();
        return e == null ? 0 : e.seal.brood.live();
    }

    public static void clearBrood() {
        var e = EndBattle.current();
        if (e != null) e.seal.brood.clear();
    }

    /**
     * A ground move with the Dragon landed {@code away} blocks from the player toward the island's middle, facing them,
     * as the preview's {@code face} and {@code ground}.
     */
    public static boolean ground(SealGeometry.Move move, ServerPlayer near, double away) {
        var e = EndBattle.current();
        Vec3 in = new Vec3(.5 - near.getX(), 0, .5 - near.getZ()).normalize();
        Vec3 at = near.position().add(in.scale(away));
        e.seal.landAt(new Vec3(at.x, e.seal.ground(at.x, at.z), at.z), SealGeometry.yaw(near.position().subtract(at)));
        e.transition = 0;
        e.seal.crash = 0;
        e.seal.stagger = 0;
        e.seal.slump = 0;
        e.seal.chain.clear();
        return e.seal.start(move);
    }

    /** An air move from over the island's middle, as the preview's {@code air}. */
    public static boolean air(SealGeometry.Move move) {
        var e = EndBattle.current();
        e.seal.liftTo(new Vec3(.5, 89, .5));
        e.transition = 0;
        return e.seal.start(move);
    }

    /** Whoever Talon Snatch holds now, or null. */
    public static ServerPlayer snatched() {
        var e = EndBattle.current();
        return e == null ? null : e.seal.snatched();
    }

    /** The island's surface at x, z, as the fight reads it. */
    public static double floor(double x, double z) {
        return EndBattle.current().seal.ground(x, z);
    }

    public static void end(ServerPlayer p) {
        EndBattle.reset(p.server, false);
    }

    /** The encounter's stage now ({@link EndBattle#DRAGON} to {@link EndBattle#COMPLETE}), or -1 when none runs. */
    public static int stage() {
        var e = EndBattle.current();
        return e == null ? -1 : e.stage;
    }

    /** 2.0 part one's step: whether the change has stood Sylar up in the Dragon's place. */
    public static boolean sylarStands() {
        var e = EndBattle.current();
        return e != null && e.sylar != null && !e.sylar.isRemoved();
    }

    /** Whether the Dragon is still in the world (it never dies the vanilla death: it changes). */
    public static boolean dragonLeft() {
        var e = EndBattle.current();
        return e != null && e.dragon != null && !e.dragon.isRemoved();
    }

    /** Who runs Sylar through in the last cut now (endgame/LastCut), or null. */
    public static ServerPlayer stabber() {
        var e = EndBattle.current();
        return e == null || e.cut == null ? null : e.cut.stabber();
    }

    /** Whether the last cut blinks its stabber in (a Space-Time owner). */
    public static boolean blinks() {
        var e = EndBattle.current();
        return e != null && e.cut != null && e.cut.blink;
    }

    /** Where the stabber stands to run him through. */
    public static net.minecraft.world.phys.Vec3 front() {
        var e = EndBattle.current();
        return e == null || e.cut == null ? null : LastCutGeometry.front(e.cut.ground, e.cut.facing);
    }
}
