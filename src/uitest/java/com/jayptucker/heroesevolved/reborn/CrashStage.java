package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** For the preview of the first town ({@code town/FirstTownPreview}, {@code -Ponly=crash} and {@code bell}): Chapter Two's first part, moved along. */
public final class CrashStage {
    private CrashStage() {}

    /** The light has come down, they are on their way to it, and {@code p} is the Worldwalker it takes. */
    public static boolean begins(ServerPlayer p) {
        ServerLevel w = NewWorld.world(p.server);
        RebornStage.toldPeter(p);
        PreviewQuiet.report("CRASH " + RebornAdmin.to(p.server, Beat.FALL));
        PlayerAbilityService.assignShared(p, NewPowers.WORLDWALKING);
        WorldwalkingPreviewLink.awake(p, 8);
        PreviewQuiet.check("CRASH_SITE", CrashSite.now(w) != null, CrashSite.describe(p.server) + ", " + w.getBiome(CrashSite.place(p.server).crater()).getRegisteredName());
        return true;
    }
    /** {@code up} over the ground at a place in the crash site's own drawing; or over the ground as it was at the crater, if that is higher. */
    public static Vec3 at(ServerLevel w, double along, double across, double up) {
        Vec3 at = CrashSite.place(w.getServer()).at(along, across);
        w.getChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4);
        return CrashSite.stand(w, CrashSite.place(w.getServer()), new double[] {along, across}).add(0, up, 0);
    }
    /** The top of the smoke over it, for looking that way from far off: {@code up} over the crater. */
    public static Vec3 smoke(ServerLevel w, double up) { return CrashSite.place(w.getServer()).at(0, 0).add(0, up, 0); }
    public static Vec3 lamp(ServerLevel w) { return Vec3.atCenterOf(Smoke.lamp(w)); }
    public static Vec3 out(ServerLevel w) { return Vec3.atLowerCornerOf(OldPeter.shop(w).out().getNormal()); }

    public static Vec3 listener(int i) { return Listeners.alive().get(i).position(); }
    public static boolean listening() { return Listeners.alive().size() >= 3; }
    public static boolean fighting() { return Listeners.fighting(); }
    /** The seam is struck by {@code p} until it is as good as shut ({@code left} of its health), or shut. */
    public static void strikes(ServerPlayer p, float left) {
        SeamEntity seam = Listeners.seam();
        if (seam == null) { PreviewQuiet.report("FIRST_TOWN FAIL no seam"); return; }
        for (int i = 0; i < 600 && seam.open() && seam.getHealth() > seam.getMaxHealth() * left; i++) { seam.invulnerableTime = 0; seam.hurt(p.damageSources().playerAttack(p), 4); }
    }
    public static void fall() { Listeners.alive().forEach(e -> { e.invulnerableTime = 0; e.kill(); }); }
    public static boolean won(ServerPlayer p) { return Listeners.won(p.server); }
    public static String fought() { return Listeners.alive().size() + " of them, the seam " + (Listeners.seam() == null ? "gone" : Listeners.seam().getHealth() + " of " + Listeners.seam().getMaxHealth()); }

    public static StoryActorEntity claire() { return ClaireBack.actor(); }
    /** Straight on to taking her home, at the crater. */
    public static boolean found(ServerPlayer p) { PreviewQuiet.report("CRASH " + RebornAdmin.to(p.server, Beat.CLAIRE)); return true; }
    public static boolean with(ServerPlayer p) { StoryActorEntity her = claire(); return her != null && her.distanceTo(p) < 6 && com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p) == null; }
    public static boolean playing() { return Reunion.ticks() >= 0; }
    public static boolean home(ServerPlayer p) { return Reborn.at(p.server, Beat.HOME); }
    /** A place in the shop's own drawing. */
    public static Vec3 shop(ServerLevel w, double x, double y, double z) { return Reunion.spot(w).at(x, y, z); }
    /** His shop's door stands open. (Walking into it shut goes nowhere.) */
    public static void opens(ServerLevel w) {
        net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(shop(w, 12.5, 1.5, 2.5));
        var door = w.getBlockState(at);
        if (door.getBlock() instanceof net.minecraft.world.level.block.DoorBlock b) b.setOpen(null, w, door, at, true);
        else PreviewQuiet.report("FIRST_TOWN FAIL no door at " + at + ": " + door);
    }
    /** {@code p} talks to her. */
    public static void talk(ServerPlayer p) {
        StoryActorEntity her = claire();
        com.jayptucker.heroesevolved.story.dialogue.Dialogue.start(p, her, her.speakerName(), her.voice(), ClaireBack.script(p, her), null);
    }
    /** Scarf in the pack of whoever has it in the scene. */
    public static void look(ServerPlayer p, Vec3 to) { p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, to); }
}
