package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** For the preview of the first town ({@code town/FirstTownPreview}): moves the story's scenes along as a player would, and says how it went. */
public final class RebornStage {
    private RebornStage() {}

    public static StoryActorEntity lily() { return Lily.actor(); }
    public static StoryActorEntity peter() { return OldPeter.actor(); }
    public static StoryActorEntity guy() { return Neighbour.guynorman(); }

    /** Goes on in whatever {@code p} is in until a line begins with {@code start}, picking the first reply on the way; false while it hasn't. */
    public static boolean until(ServerPlayer p, String start) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk == null) return false;
        for (int i = 0; i < 60 && !talk.over(); i++) {
            if (talk.line().startsWith(start)) return true;
            if (talk.asking()) Dialogue.choose(p, 0); else Dialogue.advance(p);
        }
        PreviewQuiet.report("FIRST_TOWN FAIL nobody said \"" + start + "\"");
        return true;
    }
    /** To the end of it. */
    public static void through(ServerPlayer p) {
        Dialogue.Talk talk = Dialogue.of(p);
        for (int i = 0; i < 80 && talk != null && !talk.over(); i++) if (talk.asking()) Dialogue.choose(p, 0); else Dialogue.advance(p);
    }
    /** Whether Peter has begun. */
    public static boolean withPeter() { return OldPeter.actor() != null && Dialogue.with(OldPeter.actor()) != null; }
    public static boolean talking(ServerPlayer p) { return Dialogue.of(p) != null; }

    public static void hail(ServerPlayer p) { Lily.talk(p, Lily.actor()); }
    public static void toPeter(ServerPlayer p) {
        StoryActorEntity him = OldPeter.actor();
        Dialogue.start(p, him, him.speakerName(), him.voice(), OldPeter.script(p, him), null);
    }
    public static void shop(ServerPlayer p) { PeterShop.open(p); }
    public static void table(ServerPlayer p) { KitchenTable.call(p.server); PreviewQuiet.check("TABLE", KitchenTable.playing(), "He is told they are all here: " + Reborn.missing(p.server) + " missing"); }
    public static boolean at(ServerPlayer p, Beat beat) { return Reborn.at(p.server, beat); }

    private static String leg = "";
    private static long since;
    /** Walks behind Lily as a player would until somebody talks at the next stop; true once they do. Says how long each leg took and if she was ever stuck. */
    public static boolean follow(ServerPlayer p) {
        StoryActorEntity her = Lily.actor();
        ServerLevel world = p.serverLevel();
        if (her == null) { PreviewQuiet.report("FIRST_TOWN FAIL she is gone"); return true; }
        Tour.Stop next = Tour.next(p.server);
        String now = next == null ? "" : next.name;
        if (!now.equals(leg)) { leg = now; since = world.getGameTime(); }
        if (talking(p) || PeterScene.playing()) {
            PreviewQuiet.report("TOUR " + now + " after " + (world.getGameTime() - since) / 20 + " s, she is " + Math.round(Math.sqrt(her.distanceToSqr(Vec3.atCenterOf(next.at(com.jayptucker.heroesevolved.town.FirstTown.plan(world)))))) + " blocks from its door");
            return true;
        }
        Vec3 d = p.position().subtract(her.position());
        if (d.horizontalDistance() > 4) {
            Vec3 to = her.position().add(d.multiply(1, 0, 1).normalize().scale(3));
            BlockPos on = Tour.ground(world, BlockPos.containing(to.x, her.getY(), to.z).below());
            p.teleportTo(world, to.x, on.getY(), to.z, p.getYRot(), 0);
        }
        return false;
    }
    public static BlockPos marked(ServerLevel w, String name, int i) { var all = com.jayptucker.heroesevolved.town.FirstTown.marked(w, name); return all.get(Math.min(i, all.size() - 1)); }
    /** {@code p} stands on a marker of the town, looking at another. */
    public static void stand(ServerPlayer p, String name, int i, Vec3 look) {
        ServerLevel w = NewWorld.world(p.server);
        Gathering.put(p, w, Vec3.atBottomCenterOf(marked(w, name, i)), look);
    }
    public static void bench(ServerPlayer p) { ServerLevel w = NewWorld.world(p.server); BlockPos at = marked(w, "shop_bench", 0); if (!Prop.taken(w, at)) Prop.sit(w, p, at, OldPeter.shop(w).out().toYRot()); }
    public static void photograph(ServerPlayer p) { com.jayptucker.heroesevolved.turning.TurningData.get(p.server).shown.add(p.getUUID()); }
}
