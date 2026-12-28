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
    private static int silent;
    public static boolean until(ServerPlayer p, String start) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk == null) {
            if (++silent < 600) return false;
            silent = 0;
            PreviewQuiet.report("FIRST_TOWN FAIL nobody was talking to say \"" + start + "\"");
            return true;
        }
        silent = 0;
        for (int i = 0; i < 60 && !talk.over(); i++) {
            if (talk.line().startsWith(start)) return true;
            if (talk.asking()) Dialogue.choose(talk.player, 0); else Dialogue.advance(talk.player);
        }
        PreviewQuiet.report("FIRST_TOWN FAIL nobody said \"" + start + "\"");
        return true;
    }
    /** Reads what {@code p} is in as somebody would, a beat after each line is up, picking the first reply; true once a line that begins with {@code last} has been read, or it is over. */
    public static boolean reads(ServerPlayer p, String last) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk == null || talk.over()) { reading = ""; return true; }
        long now = p.level().getGameTime();
        if (!talk.line().equals(reading)) { reading = talk.line(); readFrom = now; }
        if (now - readFrom < com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(reading) + 24) return false;
        if (!last.isEmpty() && reading.startsWith(last)) return true;
        if (talk.asking()) Dialogue.choose(talk.player, 0); else Dialogue.advance(talk.player);
        return false;
    }
    private static String reading = "";
    private static long readFrom;
    /** To the end of it. (Whoever leads it goes on: it needn't be this player.) */
    public static void through(ServerPlayer p) {
        Dialogue.Talk talk = Dialogue.of(p);
        for (int i = 0; i < 80 && talk != null && !talk.over(); i++) if (talk.asking()) Dialogue.choose(talk.player, 0); else Dialogue.advance(talk.player);
    }
    /** Whether Peter has begun. */
    public static boolean withPeter() { return OldPeter.actor() != null && Dialogue.with(OldPeter.actor()) != null; }
    /** Peter is in at first light, and has seen it in them. */
    public static boolean stirs() { return BarnNight.stirs(); }
    public static boolean talking(ServerPlayer p) { return Dialogue.of(p) != null; }

    public static void hail(ServerPlayer p) { Lily.talk(p, Lily.actor()); }
    public static void toPeter(ServerPlayer p) {
        StoryActorEntity him = OldPeter.actor();
        Dialogue.start(p, him, him.speakerName(), him.voice(), OldPeter.script(p, him), null);
    }
    public static void shop(ServerPlayer p) { PeterShop.open(p); }
    /** They have told him about the night the tall ones came, and he has met {@code p}. */
    public static void toldPeter(ServerPlayer p) {
        RebornData d = RebornData.get(p.server);
        d.flag(Reborn.TOLD_PETER, true);
        d.flag("peter:met:" + p.getUUID(), true);
        d.flag("peter:lamp", true);
    }
    /** {@code p} looks at him, as somebody talking to him would. */
    public static void faces(ServerPlayer p) { p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, OldPeter.actor().getEyePosition()); }
    public static void holds(ServerPlayer p, String ours) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", ours))));
    }
    /** Picks the reply that begins with {@code label}; "" goes on past a line. */
    public static void pick(ServerPlayer p, String label) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk == null) { PreviewQuiet.report("FIRST_TOWN FAIL nobody is talking to be asked \"" + label + "\""); return; }
        if (label.isEmpty()) { Dialogue.advance(talk.player); return; }
        for (int i = 0; i < 12 && !talk.asking(); i++) Dialogue.advance(talk.player);
        var replies = Dialogue.replies(talk);
        for (int i = 0; i < replies.size(); i++) if (replies.get(i).startsWith(label)) { Dialogue.choose(talk.player, i); return; }
        PreviewQuiet.report("FIRST_TOWN FAIL nobody can say \"" + label + "\": " + replies);
    }
    /** Whether the line showing has typed itself out, and a beat after. */
    public static boolean typed(ServerPlayer p) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk == null) return true;
        long now = p.level().getGameTime();
        if (!talk.line().equals(reading)) { reading = talk.line(); readFrom = now; }
        return now - readFrom >= com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(reading) + 16;
    }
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
    /** The tour is behind them, Redshift sleeps in {@code p}, and Lily stands where "NO!" begins; false until the picture house is up and she is there. */
    public static boolean toTheGirders(ServerPlayer p) {
        ServerLevel w = NewWorld.world(p.server);
        var spot = com.jayptucker.heroesevolved.town.PictureHouse.spot(w);
        if (!com.jayptucker.heroesevolved.town.PictureHouse.up(w) || Lily.actor() == null) return false;
        com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.assignDormantAbility(p, com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT);
        for (Tour.Stop stop : Tour.Stop.values()) Tour.done(p.server, stop);
        Tour.rest(p.server);
        Vec3 at = GirdersGeometry.STARTS;
        Lily.lend(true);
        Lily.actor().place(spot.at(at.x, at.y, at.z), 0);
        return true;
    }
    /** Redshift sleeps in {@code p}, or nothing does: Lily shows nobody round without it. */
    public static void redshift(ServerPlayer p, boolean sleeps) {
        com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(p.server).release(com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT);
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        if (sleeps) com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.assignDormantAbility(p, com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT);
    }
    /** The whole town is seen, and it isn't time for what comes after it. */
    public static void toured(ServerPlayer p) {
        RebornAdmin.to(p.server, Beat.TOUR);
        for (Tour.Stop stop : Tour.Stop.values()) Tour.done(p.server, stop);
        Tour.rest(p.server);
    }
    /** Lily is about, at his door. */
    public static boolean waitsForTour(ServerPlayer p) { if (!Reborn.at(p.server, Beat.TOUR)) RebornAdmin.to(p.server, Beat.TOUR); return Lily.actor() != null; }
    /** She stays, however far off everybody is (in some towns the picture house is out of sight of his door). */
    public static void keep() { Lily.lend(true); }
    public static int film() { return Math.max(TrackerScene.ticks(), Math.max(Girders.ticks(), Leaving.ticks())); }
    public static boolean filming(ServerPlayer p) { return Girders.watching(p) || Leaving.watching(p) || TrackerScene.watching(p); }

    /** The night they ran, with Peter gone home: only just now, or ({@code late}) a while ago, with Guynorman's call heard too. */
    public static void laysLow(ServerPlayer p, boolean late) {
        RebornData data = RebornData.get(p.server);
        if (!Reborn.at(p.server, Beat.LOW)) { RebornAdmin.to(p.server, Beat.LOW); Girders.fell(p.server, 0); }
        data.since = p.server.overworld().getDayTime() - (late ? 1_000 : 0);
    }
    /** The first night at the barn, and {@code p} in the middle of it. */
    public static void barn(ServerPlayer p) {
        ServerLevel w = NewWorld.world(p.server);
        if (!Reborn.at(p.server, Beat.BARN)) RebornAdmin.to(p.server, Beat.BARN);
        Vec3 at = BarnNight.middle(com.jayptucker.heroesevolved.town.FirstTown.barn(w));
        Gathering.put(p, w, at, Vec3.atCenterOf(com.jayptucker.heroesevolved.town.FirstTown.barn(w).door()));
    }
    /** The iron is down and Lily is safe, with Peter there: everybody is about to run. */
    public static void fell(ServerPlayer p) {
        ServerLevel w = NewWorld.world(p.server);
        Vec3 at = com.jayptucker.heroesevolved.town.PictureHouse.spot(w).at(15, 1, 2);
        RebornAdmin.to(p.server, Beat.GIRDERS);
        OldPeter.lend(true);
        OldPeter.bring(w, BlockPos.containing(at));
        if (Lily.actor() == null) Lily.lend(StoryActorEntity.spawn(w, StoryActorEntity.Role.LILY, at, 0, "preview")); else Lily.lend(true);
    }
    /** And they run. */
    public static void runs(ServerPlayer p, java.util.List<? extends ServerPlayer> others) {
        ServerLevel w = NewWorld.world(p.server);
        java.util.List<ServerPlayer> all = new java.util.ArrayList<>(others);
        all.addFirst(p);
        Leaving.begin(w, com.jayptucker.heroesevolved.town.PictureHouse.spot(w), all);
    }
    /** Aurora (0) or Sunborn (1) sleeps in {@code p}. */
    public static void asleep(ServerPlayer p, int which) {
        // (Whoever stood in for them in the scene before had it, and nobody else can while it is claimed.)
        com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(p.server).release(which == 0 ? com.jayptucker.heroesevolved.newpower.NewPowers.AURORA : com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN);
        com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.assignDormantAbility(p, which == 0 ? com.jayptucker.heroesevolved.newpower.NewPowers.AURORA : com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN);
    }
    public static void stir(ServerPlayer p, int when) { PreviewQuiet.check("STIR", Stirring.show(p, Stirring.When.values()[when]), "It stirs in " + p.getGameProfile().getName()); }
    public static void calls(ServerPlayer p) { RebornAdmin.to(p.server, Beat.CALL); }
    public static boolean withGuy() { return Neighbour.guynorman() != null && Dialogue.with(Neighbour.guynorman()) != null; }
    /** A point of the lab's own drawing, as the scene has it. */
    public static Vec3 kitchen(ServerLevel w, double x, double y, double z) { return TrackerScene.lab(w).at(x, y, z); }
    public static boolean both(ServerPlayer aurora, ServerPlayer sunborn) {
        return com.jayptucker.heroesevolved.newpower.NewPowers.wields(aurora, com.jayptucker.heroesevolved.newpower.NewPowers.AURORA) && com.jayptucker.heroesevolved.newpower.NewPowers.wields(sunborn, com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN);
    }
    /** The tracker, whoever of them he gave it to, is in {@code p}'s hand. */
    public static void holds(ServerPlayer p, java.util.List<? extends ServerPlayer> others) {
        java.util.List<ServerPlayer> all = new java.util.ArrayList<>(others);
        all.addFirst(p);
        for (ServerPlayer has : all) for (int i = 0; i < has.getInventory().getContainerSize(); i++) if (has.getInventory().getItem(i).getItem() instanceof TrackerItem) {
            var stack = has.getInventory().removeItemNoUpdate(i);
            p.getInventory().setItem(p.getInventory().selected, stack);
            return;
        }
        PreviewQuiet.check("TRACKER_ITEM", false, "Nobody has the tracker");
    }

    public static void photograph(ServerPlayer p) { com.jayptucker.heroesevolved.turning.TurningData.get(p.server).shown.add(p.getUUID()); }
}
