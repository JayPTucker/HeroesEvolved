package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.jayptucker.heroesevolved.turning.NoonMoves;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** For {@code town/FirstTownPreview}'s {@code -Ponly=noonday}: the ending, moved along as three players would, at the Noonday the tracker leads to. */
public final class NoonStage {
    private NoonStage() {}

    private static Site site(ServerLevel w) { return Noonday.site(w.getServer()); }
    /** A point of Noonday's own drawing, in the world. */
    public static Vec3 at(ServerLevel w, double x, double y, double z) { return TowerGeometry.at(site(w), new Vec3(x, y, z)); }

    public static void start(ServerPlayer p) {
        PreviewQuiet.report("NOON " + RebornAdmin.to(p.server, Beat.FAR));
        PreviewQuiet.check("NOON_SITE", Noonday.site(p.server) != null, "There is a Noonday near the first town: " + Noonday.site(p.server));
        RebornAdmin.start(p.server, p, 19);
    }
    /** The Director beaten, and the hall not opened yet. */
    public static void beaten(ServerPlayer p) { PreviewQuiet.report("NOON " + RebornAdmin.to(p.server, Beat.HALL)); }
    /** Straight to the run: the hall read, and every lamp out. */
    public static void run(ServerPlayer p) { PreviewQuiet.report("NOON " + RebornAdmin.to(p.server, Beat.RUN)); }
    /** Stands {@code p} at a point of the drawing, looking at another. */
    public static void put(ServerPlayer p, double x, double y, double z, double tx, double ty, double tz) {
        ServerLevel w = NewWorld.world(p.server);
        Vec3 at = at(w, x, y, z), to = at(w, tx, ty, tz);
        NoonTower.rightly(p, at);
        Gathering.put(p, w, at, to);
        p.moveTo(at.x, at.y, at.z, p.getYRot(), p.getXRot());
        p.setYHeadRot(p.getYRot());
        p.setYBodyRot(p.getYRot());
    }
    /** On the ground outside its fence. */
    public static void outside(ServerPlayer p, double x, double z) {
        ServerLevel w = NewWorld.world(p.server);
        Vec3 at = at(w, x, 17, z);
        w.getChunk(BlockPos.containing(at));
        int y = w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
        Vec3 there = new Vec3(at.x, y, at.z), gate = at(w, 20.5, 25, 0);
        p.teleportTo(w, there.x, there.y, there.z, 0, 0);
        p.moveTo(there.x, there.y, there.z, Girders.yaw(gate.subtract(there)), -8);
        p.setYHeadRot(p.getYRot());
    }
    public static double off(ServerPlayer p) { return NoonTower.off(site(p.serverLevel()), p.position()); }
    public static boolean loaded(ServerPlayer p) { return NoonTower.loaded(p.serverLevel(), site(p.serverLevel())); }

    /** In the yard, in front of his doors. */
    public static void yard(ServerPlayer p, double x, double z) { put(p, x, 17, z, 20.5, 18.4, 18); }
    public static boolean fights() { return NoonFight.story(); }
    public static boolean fighting() { return NoonFight.story() && NoonFight.now().stage() == NoonFight.Stage.FIGHT; }
    /** He stands still from here on, and does only what he is told. */
    public static void hold(ServerPlayer p) { NoonFight.hold(100_000); PreviewQuiet.report("NOON " + NoonFight.status()); }
    public static void cast(NoonMoves.Move move) { PreviewQuiet.check("YARD_" + move, NoonFight.castNow(move), "He starts it"); }
    public static void next(ServerPlayer p) { PreviewQuiet.report("NOON " + NoonFight.next()); }
    /** {@code p} goes down in it. */
    public static void down(ServerPlayer p) {
        p.setHealth(0);
        boolean saved = net.neoforged.neoforge.common.CommonHooks.onLivingDeath(p, p.damageSources().generic());
        PreviewQuiet.check("YARD_CARRIED", saved && off(p) > 4, "They are out through the gate: " + Math.round(off(p)) + " blocks off, " + p.getHealth() + " health");
    }
    public static void won(ServerPlayer p) {
        PreviewQuiet.check("YARD_WON", Reborn.at(p.server, Beat.HALL) && !Yard.bars(p.server) && p.getInventory().contains(s -> s.is(ModItems.NOON_GLASS.get())), "The way in is theirs, and his Glass: " + told(p));
        PreviewQuiet.report("NOON lead: " + com.jayptucker.heroesevolved.story.StoryLead.next(p));
    }

    /** The pass in the slot. */
    public static void pass(ServerPlayer p) {
        PreviewQuiet.check("NOON_PASS", p.getInventory().contains(s -> s.is(ModItems.SURVEY_PASS.get())), "They have the pass");
        BlockPos iron = site(p.serverLevel()).cell(25, 9, 26);
        PreviewQuiet.report("NOON iron: " + p.serverLevel().getBlockState(iron));
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, iron, new BlockHitResult(Vec3.atCenterOf(iron), Direction.SOUTH, iron, false)));
    }
    public static boolean opened(ServerPlayer p) { return !NoonTower.shut(p.server); }
    public static void hall(ServerPlayer p, int i) { Vec3 m = TowerGeometry.hallMark(i); put(p, m.x, m.y, m.z, 20.5, 3, 18.5); }
    public static boolean hallPlays() { return DeepHall.playing(); }
    public static boolean at(ServerPlayer p, String beat) { return Reborn.beat(p.server).id().equals(beat); }
    public static void door(ServerPlayer p, int i) { Vec3 m = TowerGeometry.mark(i, true, 0); put(p, m.x, m.y, m.z, 20, 35, 54.5); }
    public static boolean doorPlays() { return IronDoor.playing(); }
    /** Whoever throws the sun at the door has nobody at a keyboard to look at it: turned to it for as long as they do. */
    public static void aims(ServerPlayer p) {
        int t = IronDoor.ticks();
        if (t < TowerGeometry.GATHERS - 8 || t > TowerGeometry.FADES + 8) return;
        Vec3 way = at(p.serverLevel(), TowerGeometry.MARK.x, TowerGeometry.MARK.y - .1, TowerGeometry.MARK.z).subtract(p.getEyePosition());
        p.setYRot(Girders.yaw(way)); p.setYHeadRot(p.getYRot()); p.setYBodyRot(p.getYRot());
        p.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }
    public static String told(ServerPlayer p) { return Reborn.beat(p.server) + ", " + NoonTower.describe(p.serverLevel(), site(p.serverLevel())) + ", " + LastRun.describe(); }
    /** How they stand, on the server and on their own screen. */
    public static void pose(ServerPlayer p, String when) {
        PreviewQuiet.report("NOON pose " + when + ": server " + p.getForcedPose() + "/" + p.getPose() + ", falling " + com.jayptucker.heroesevolved.newworld.Landfall.falling(p));
        var mc = net.minecraft.client.Minecraft.getInstance();
        mc.execute(() -> PreviewQuiet.report("NOON pose " + when + ": client " + mc.player.getForcedPose() + "/" + mc.player.getPose() + ", daze " + com.jayptucker.heroesevolved.client.DazeView.active()));
    }
    public static void report(ServerPlayer p) { PreviewQuiet.report("NOON " + told(p)); }

    /** After it: whether what is left of it is right. */
    public static void after(ServerPlayer p) {
        ServerLevel w = p.serverLevel();
        Site s = site(w);
        PreviewQuiet.check("NOON_AFTER", Reborn.at(p.server, Beat.AFTER), "The story is past the door: " + told(p));
        PreviewQuiet.check("NOON_DOOR", w.getBlockState(s.cell(14, 34, 54)).getBlock() instanceof com.jayptucker.heroesevolved.registry.NoonIronworkBlock, "The door is still standing, and shut");
        PreviewQuiet.check("NOON_SCARF", p.getInventory().contains(i -> i.is(ModItems.LILY_SCARF.get())), "The runner has her scarf");
        PreviewQuiet.check("NOON_CLOCK", com.jayptucker.heroesevolved.flare.FlareWatch.counting(p.server), "The flare's countdown runs from the hall: " + com.jayptucker.heroesevolved.flare.FlareWatch.status(p.server));
        PreviewQuiet.report("NOON lead: " + com.jayptucker.heroesevolved.story.StoryLead.next(p));
    }
    public static void done(ServerPlayer p) {
        PreviewQuiet.check("NOON_NOTE", Reborn.at(p.server, Beat.DONE), "Reading the note ends the chapter: " + Reborn.beat(p.server));
        PreviewQuiet.report("NOON lead: " + com.jayptucker.heroesevolved.story.StoryLead.next(p));
    }
    public static boolean dark(ServerPlayer p) { return Aftermath.dark(p.server) && com.jayptucker.heroesevolved.turning.Neighbour.guynorman() == null; }
}
