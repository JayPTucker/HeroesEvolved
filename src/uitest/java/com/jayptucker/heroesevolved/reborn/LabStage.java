package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.town.LabWreck;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Chapter Two at Guynorman's, set up for photographs: supper, how it ends, the nights after it and what is under his kitchen. */
public final class LabStage {
    private LabStage() {}

    /** Claire is home, and he is; {@code p} has Lily's scarf on them. */
    public static boolean home(ServerPlayer p) {
        PreviewQuiet.report("LAB " + RebornAdmin.to(p.server, Beat.HOME));
        if (!p.getInventory().contains(s -> s.is(ModItems.LILY_SCARF.get()))) p.getInventory().add(new ItemStack(ModItems.LILY_SCARF.get()));
        return true;
    }
    /** Everything is there for supper but the talking. */
    public static boolean ready(ServerPlayer p) { return Neighbour.guynorman() != null && ClaireBack.actor() != null; }
    /** She comes in at his door, and he begins. */
    public static boolean begins(ServerPlayer p) {
        String no = Stages.supper(p.serverLevel());
        return no == null && RebornStage.talking(p);
    }
    public static String of(ServerPlayer q) { return q.getGameProfile().getName() + (Supper.watching(q) ? " is in it" : " isn't in it") + " at " + q.position() + ", removed " + q.isRemoved() + ", health " + q.getHealth(); }
    public static boolean playing() { return Supper.ticks() >= 0; }
    public static boolean out(ServerPlayer p) { return Reborn.at(p.server, Beat.QUIET); }
    public static StoryActorEntity claire() { return ClaireBack.actor(); }
    public static String to(ServerPlayer p, Beat beat) { return RebornAdmin.to(p.server, beat); }
    public static boolean evening(ServerPlayer p, int gone) { Hammering.evening(p.serverLevel(), gone); return true; }
    /** The same day, at {@code hour} (past 24,000, the day after); or under a thousand, that long after Peter sits down on his bench. */
    public static boolean hour(ServerPlayer p, int hour) {
        ServerLevel clock = p.server.overworld();
        clock.setDayTime(Math.floorDiv(clock.getDayTime(), 24_000L) * 24_000 + (hour < 1_000 ? OldPeter.BENCH + hour : hour));
        return true;
    }
    public static Vec3 lab(ServerLevel w, double x, double y, double z) { return TrackerScene.lab(w).at(x, y, z); }
    public static boolean heard(ServerPlayer p) { return RebornData.get(p.server).flag(Hammering.HEARD); }
    public static boolean told(ServerPlayer p) { return RebornData.get(p.server).flag(Hammering.TOLD); }
    /** Both halves of the lab are as he left them. */
    public static boolean wrecked(ServerPlayer p) { return RebornData.get(p.server).flag(Hammering.GROUND) && RebornData.get(p.server).flag(Hammering.BELOW) && RebornData.get(p.server).flag(Hammering.OPEN); }
    public static Vec3 at(ServerLevel w, String marker) {
        for (LabWreck.Part part : LabWreck.Part.values()) { BlockPos at = LabWreck.marked(w, part, marker); if (at != null) return Vec3.atCenterOf(at); }
        return Vec3.atCenterOf(RebornStage.marked(w, marker, 0));
    }
    public static boolean read(ServerPlayer p, String find) { return RebornData.get(p.server).flag(Underneath.READ + find); }
    public static boolean done(ServerPlayer p) { return Reborn.at(p.server, Beat.PLAN); }
}
