package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Volume Two for admins (the console's row of the same name; {@code /heroesevolved reborn ...}): the beat it
 * is on, moved on or back or straight to any one; who it waits for, and taking someone who has stopped playing off that
 * list; and the whole story on or off.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RebornAdmin {
    public static final String ROW = "reborn";
    /** What each button is called in chat, by its number; no two alike, or the second takes the first's place. */
    static final String[] WORDS = {"next", "back", "restart", null, null, "whoisaway", "switch", "table", "stop", null, "girders", "barn", "night", "call", "tracker", null, "anyone", "ship", "coldroom", null, "hall", "door", null, "lamp", "crash", "bell", "supper", "quiet", "below", "visits", "lighthouse", "masts", "last", null, "mends", "hugh"};
    public static final String[] STARTS = {"Next beat", "Back a beat", "Back to its start", "Stop waiting for selected", "Wait for selected again",
            "Stop waiting for whoever is away", "Switch the story off or on",
            "Get past the kitchen table", "On to the tour's next stop", "Give selected a radio of his",
            "The girders fall, or are down at once", "Run for the barn, or be there at once",
            "Peter has been to the barn", "Guynorman calls for help", "They reach for the tracker, or it goes off", "Give selected Lily's tracker",
            "Let anyone past without the team, or not",
            "Tomas opens the ship, or it is open at once", "On with the ship's cold room", "Give selected the survey man's pass",
            "On past the Director, the locked room, or its film", "On with the run and the iron door", "Give selected Lily's scarf",
            "Peter's lamp is lit, or they are after the smoke", "The Endborn at the crash site are beaten, or Claire is found", "The bell over Peter's door, or its film is over",
            "He throws them out of supper, or it is over", "The three nights are over", "They have read what he left", "He comes to town, or it strikes six",
            "Sunborn is taken, or they are up; then the nine are counted in", "The page is read, the masts are turned, or he lets go",
            "Peter sends them, or the last night goes one step on", "Wear selected out for two days, or they are rested at once",
            "Supper in the barn is over", "Hugh says where his lamp is, or the train comes in, or the lamp is given"};
    /** The buttons that are about somebody. */
    private static final int WITHOUT = 3, WITH = 4, RADIO = 9, TRACKER = 15, PASS = 19, SCARF = 22, WORN = 33;
    static final int ANYONE = 16;
    /** Whether button {@code variant} needs somebody selected. */
    public static boolean about(int variant) { return variant == WITHOUT || variant == WITH || variant == RADIO || variant == TRACKER || variant == PASS || variant == SCARF || variant == WORN; }

    private RebornAdmin() {}

    public static String status(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null) return "This server has no new world.";
        if (FirstTown.plan(world) == null) return "This world has no first town, so the story can't run in it (a new world gets one as its first players cross).";
        RebornData d = RebornData.get(server);
        List<String> waits = new ArrayList<>(), off = new ArrayList<>(), missing = Reborn.missing(server);
        Reborn.cast(server).values().forEach(name -> waits.add(name + (missing.contains(name) ? " (not in the town)" : "")));
        everyone(server).forEach((id, name) -> { if (d.without.contains(id)) off.add(name); });
        Tour.Stop next = d.beat == Beat.TOUR ? Tour.next(server) : null;
        Site site = d.beat.before(Beat.FAR) ? null : Noonday.site(server);
        String tower = site == null ? "" : " Noonday: " + NoonTower.describe(world, site) + (LastRun.describe().isEmpty() ? "" : "; the run is " + LastRun.describe()) + "."
                + Yard.describe(server) + (d.beat.before(Beat.AFTER) ? "" : " Peter " + (d.flag(Aftermath.TOLD) ? "has been told." : "hasn't been told yet."));
        return (d.off ? "SWITCHED OFF. " : "") + "Beat " + (d.beat.ordinal() + 1) + " of " + Beat.values().length + ", \"" + d.beat.says + "\" (" + d.beat.id() + ")"
                + (Beat.BUILT.before(d.beat) ? ", which isn't built yet" : "") + ", for " + String.format(Locale.ROOT, "%.1f", Reborn.days(server)) + " days."
                + (next == null ? "" : " Lily's tour: stop " + (next.ordinal() + 1) + " of " + Tour.Stop.values().length + " (" + next.name + ")" + (Tour.going() ? "." : ", waiting for somebody to ask her on."))
                + (Splinter.describe().isEmpty() ? "" : " At Guynorman's table: " + Splinter.describe() + ".") + tower + (d.beat.from(Beat.DONE) ? " " + second(server) : "")
                + " Peter " + (OldPeter.here(server) ? OldPeter.keeps(server) ? "keeps his shop." : "is in this world, and his shop is shut for now." : "isn't in this world: his shop is an ordinary one.")
                + " It waits for " + (waits.isEmpty() ? "nobody" : String.join(", ", waits)) + "." + (off.isEmpty() ? "" : " Taken off the list: " + String.join(", ", off) + ".")
                + (Team.anyone(server) ? " ANYONE MAY PASS without the team its quests take." : Team.missing(server).isEmpty() ? ""
                        : " HELD UP: nobody here has " + Reborn.names(Team.missing(server).stream().map(power -> com.jayptucker.heroesevolved.newpower.Choices.label(power) + away(server, power)).toList())
                        + ". Player page, Move their power gives it to somebody who is here; or let anyone past.");
    }
    /** How Chapter Two stands. */
    public static String second(MinecraftServer server) {
        String holds = Smoke.holds(server);
        if (Reborn.at(server, Beat.DONE)) return "Chapter Two: " + (holds == null ? "it hasn't begun" : holds) + ".";
        return "Where it came down: " + CrashSite.describe(server) + "." + (Reborn.at(server, Beat.FALL) ? " The Endborn there: " + Listeners.describe(server) + "." : "")
                + (Reborn.from(server, Beat.FALL) ? " Claire: " + ClaireBack.describe(server) + "." : "") + (Reunion.playing() ? " She is at his door." : "") + (Supper.playing() ? " They are at Guynorman's table." : "") + (Hammering.shut(server) ? " Guynorman: " + Hammering.describe(server) + "." : "")
                + (RedLamp.describe(server).isEmpty() ? "" : " Hugh: " + RedLamp.describe(server) + ".") + (NightCall.describe().isEmpty() ? "" : " In the street: " + NightCall.describe() + ".") + (ThirdMast.describe().isEmpty() ? "" : " At the third mast: " + ThirdMast.describe() + ".") + (LastNight.describe().isEmpty() ? "" : " At Noonday: " + LastNight.describe() + ".") + (Worn.describe(server).isEmpty() ? "" : " Worn out: " + Worn.describe(server) + ".") + (Mending.describe(server).isEmpty() ? "" : " Supper in Peter's barn: " + Mending.describe(server) + ".");
    }
    /** Who has it, and isn't here. */
    private static String away(MinecraftServer server, net.minecraft.resources.ResourceLocation power) {
        List<String> who = com.jayptucker.heroesevolved.admin.PowerMove.names(server, power, null);
        return who.isEmpty() ? "" : " (" + Reborn.names(who) + (who.size() == 1 ? " has it)" : " have it)");
    }
    public static boolean on(MinecraftServer server) { return Reborn.on(server); }
    /** Whether the row's buttons do anything here. */
    public static boolean can(MinecraftServer server) { ServerLevel world = NewWorld.world(server); return world != null && FirstTown.plan(world) != null; }

    /** Everyone who fell together, those taken off the list too. */
    public static Map<UUID, String> everyone(MinecraftServer server) {
        RebornData d = RebornData.get(server);
        return d.closed ? d.cast : Reborn.together(com.jayptucker.heroesevolved.newworld.NewWorldData.get(server).crossed(), com.jayptucker.heroesevolved.endportal.PortalPact.get(server).openers());
    }

    /** Button {@code variant} of {@link #STARTS}, for {@code p} where it is about somebody. */
    public static String start(MinecraftServer server, @Nullable ServerPlayer p, int variant) {
        if (!can(server)) return status(server);
        RebornData d = RebornData.get(server);
        return switch (variant) {
            case 0 -> to(server, d.beat.step(1));
            case 1 -> to(server, d.beat.step(-1));
            case 2 -> {
                d.restart();
                to(server, Beat.TOWN);
                yield "The chapter is back at its start. (Nobody is paid twice for what they have done already.)";
            }
            case WITHOUT, WITH -> p == null ? "Select a player." : waits(server, p.getUUID(), p.getGameProfile().getName(), variant == WITH);
            case 5 -> {
                List<String> names = new ArrayList<>();
                Reborn.cast(server).forEach((id, name) -> { if (server.getPlayerList().getPlayer(id) == null) { d.without.add(id); names.add(name); } });
                d.setDirty();
                yield names.isEmpty() ? "Everyone it waits for is here." : "The story no longer waits for " + Reborn.names(names) + ".";
            }
            case 7 -> KitchenTable.skip(server);
            case 8 -> Tour.skip(server);
            case RADIO -> p == null ? "Select a player." : Radios.give(p) ? p.getGameProfile().getName() + " has a radio on his channel." : p.getGameProfile().getName() + " has one already, or there is no radio mod.";
            case 10 -> Girders.skip(server);
            case 11 -> Leaving.skip(server);
            case 12 -> BarnNight.skip(server);
            case 13 -> { to(server, Beat.CALL); yield "He is calling, over the radio, until they come to his kitchen."; }
            case 14 -> TrackerScene.skip(server);
            case TRACKER -> { if (p == null) yield "Select a player."; TrackerItem.give(p); yield p.getGameProfile().getName() + " has Lily's tracker."; }
            case ANYONE -> {
                boolean now = !d.flag(Team.ANYONE);
                d.flag(Team.ANYONE, now);
                yield now ? "The story's quests go on without the people they take: whoever stands nearest plays their part."
                        : "The story's quests need the people they take again. Without them they don't begin.";
            }
            case 17 -> Ship.skip(server);
            case 18 -> ColdRoom.skip(server);
            case PASS -> {
                if (p == null) yield "Select a player.";
                var pass = new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.SURVEY_PASS.get());
                if (!p.getInventory().add(pass)) p.drop(pass, false);
                yield p.getGameProfile().getName() + " has the survey man's pass.";
            }
            case 20 -> DeepHall.skip(server);
            case 21 -> IronDoor.playing() ? IronDoor.skip(server) : LastRun.skip(server);
            case 23 -> Smoke.skip(server);
            case 24 -> Listeners.won(server) ? ClaireBack.skip(server) : Listeners.skip(server);
            case 25 -> Reunion.skip(server);
            case 26 -> Supper.skip(server);
            case 27 -> Hammering.skip(server);
            case 28 -> Underneath.skip(server);
            case 29 -> NightCall.skip(server);
            case 30 -> Reborn.at(server, Beat.TAKEN) ? Undercroft.skip(server) : CountedIn.skip(server);
            case 31 -> ThirdMast.skip(server);
            case 32 -> LastNight.skip(server);
            case 34 -> Mending.skip(server);
            case 35 -> RedLamp.skip(server);
            case WORN -> {
                if (p == null) yield "Select a player.";
                Worn.out(p, Worn.out(p) ? 0 : Worn.LASTS);
                yield p.getGameProfile().getName() + (Worn.out(p) ? " is worn out for two days." : " is rested.");
            }
            case SCARF -> { if (p == null) yield "Select a player."; IronDoor.scarf(p); yield p.getGameProfile().getName() + " has Lily's scarf."; }
            default -> {
                d.off = !d.off;
                d.setDirty();
                Reborn.set(server, d.beat);
                yield d.off ? "The story is off: the town stays as it is, and nothing more happens in it." : "The story is on again, from \"" + d.beat.says + "\".";
            }
        };
    }

    /** Straight to {@code beat}, wherever the story is. */
    public static String to(MinecraftServer server, Beat beat) {
        // Whatever is being said or played is broken off first: finished later, it would move the story on from where this puts it.
        Tour.hush();
        Gathering.stop();
        KitchenTable.stop();
        PeterScene.stop();
        if (Tour.going()) Tour.rest(server);
        Girders.stop();
        Leaving.stop();
        BarnNight.stop();
        TrackerScene.stop();
        Listeners.stop();
        Reunion.stop();
        Supper.stop();
        NightCall.stop();
        Morning.stop();
        CountedIn.stop();
        ThirdMast.stop();
        LastNight.stop();
        Mending.stop();
        Undercroft.to(server, beat);
        ClaireBack.stop();
        Hammering.stop(server, beat);
        Underneath.stop(server, beat);
        Ship.to(server, beat);
        Yard.to(server, beat);
        NoonTower.to(server, beat);
        RadioCalls.again();
        // The Endborn's first visit is between the barn and Peter's shop: on this side of it or on that.
        com.jayptucker.heroesevolved.nights.Nights.first(server, beat.from(Beat.VISITED));
        RebornData.get(server).flag(Reborn.VISITED, beat.from(Beat.VISITED));
        if (!beat.from(Beat.CALL)) RebornData.get(server).flag(Reborn.TOLD_PETER, false);
        if (beat.before(Beat.AFTER)) RebornData.get(server).flag(Aftermath.TOLD, false);
        // Chapter Two begins the morning after he is told, and that morning isn't this one for whoever goes back to before it.
        if (beat.from(Beat.SMOKE)) RebornData.get(server).flag(Aftermath.TOLD, true);
        else if (RebornData.get(server).flag(Aftermath.TOLD)) RebornData.get(server).toldOn = com.jayptucker.heroesevolved.village.Days.today(server.overworld());
        RebornData.get(server).flag(Listeners.WON, beat.from(Beat.CLAIRE));
        if (beat.before(Beat.COUNTED)) RedLamp.forget(server);
        if (beat.before(Beat.CLAIRE)) RebornData.get(server).unflag(ClaireBack.MET);
        // The steel is in them still.
        if (beat.before(Beat.PATCHED)) RebornData.get(server).flag(Splinter.OUT_OF_THEM, false);
        if (beat.before(Beat.QUIET)) RebornData.get(server).flag(Supper.HAS_IT, false);
        // And he hasn't called about the tracker moving, nor marked Noonday for them.
        if (beat.before(Beat.NOONDAY)) { RebornData.get(server).flag(RadioCalls.MOVED, false); RebornData.get(server).flag(com.jayptucker.heroesevolved.turning.Neighbour.MARKED, false); }
        if (beat.before(Beat.SHOP)) BarnNight.again(server);
        // Lily hasn't shown them anything yet.
        if (!beat.from(Beat.GIRDERS)) RebornData.get(server).stop = 0;
        ServerLevel world = NewWorld.world(server);
        if (world != null) {
            // What the girders did to the street goes with it, on and back.
            PictureHouse.fall(world, beat.from(Beat.GIRDERS));
            if (beat.before(Beat.TRACKER)) TrackerScene.undo(world);
            if (beat.before(Beat.WORN)) Bedside.undo(world);
        }
        // So does the count of days since: as many as there would have been.
        if (beat.before(Beat.GIRDERS)) { RebornData.get(server).fell = -1; }
        else Girders.fell(server, beat.before(Beat.SHOP) ? 0 : beat.before(Beat.CALL) ? RadioCalls.OPENS : RadioCalls.CALLS);
        Reborn.set(server, beat);
        ThirdMast.to(server, beat);
        LastNight.to(server, beat);
        if (world != null) OldPeter.opens(world);
        // The date in Noonday's locked room: the flare's countdown runs from there on, and not before.
        DeepHall.clock(server, List.of());
        com.jayptucker.heroesevolved.flare.FlareWatch.follow(server);
        return "The story is at \"" + beat.says + "\" (" + beat.id() + ")." + (Beat.BUILT.before(beat) ? " That part isn't built yet, so the Journal goes on without it." : "");
    }

    public static String waits(MinecraftServer server, UUID id, String name, boolean again) {
        RebornData d = RebornData.get(server);
        if (!everyone(server).containsKey(id)) return name + " didn't fall with the others, so the story never waits for them.";
        boolean changed = again ? d.without.remove(id) : d.without.add(id);
        d.setDirty();
        return again ? "The story waits for " + name + (changed ? " again." : " already.") : "The story " + (changed ? "no longer waits" : "wasn't waiting") + " for " + name + ". (Their power can go to someone else: Powers page, Who gets which.)";
    }
    /** The same for someone by name, who needn't be here. */
    private static String waits(MinecraftServer server, String name, boolean again) {
        for (var e : everyone(server).entrySet()) if (e.getValue().equalsIgnoreCase(name)) return waits(server, e.getKey(), e.getValue(), again);
        return "Nobody called " + name + " fell with the others.";
    }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var row = Commands.literal(ROW).then(Commands.literal("status").executes(c -> reply(c.getSource(), status(c.getSource().getServer()))))
                .then(Commands.literal("beat").then(Commands.argument("beat", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Beat.values()).map(Beat::id), b))
                        .executes(c -> {
                            String id = StringArgumentType.getString(c, "beat");
                            MinecraftServer server = c.getSource().getServer();
                            return reply(c.getSource(), !can(server) ? status(server) : !Beat.byId(id).id().equals(id) ? "No beat called " + id + "." : to(server, Beat.byId(id)));
                        })));
        for (int i = 0; i < WORDS.length; i++) {
            int variant = i;
            if (WORDS[i] != null) row.then(Commands.literal(WORDS[i]).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, ROW, variant))));
        }
        for (boolean again : new boolean[] {false, true}) row.then(Commands.literal(again ? "waitfor" : "without").then(Commands.argument("name", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(everyone(c.getSource().getServer()).values(), b))
                .executes(c -> reply(c.getSource(), waits(c.getSource().getServer(), StringArgumentType.getString(c, "name"), again)))));
        row.then(Commands.literal("lead").executes(c -> reply(c.getSource(), String.valueOf(Reborn.lead(c.getSource().getPlayerOrException()))))
                .then(Commands.argument("target", EntityArgument.player()).executes(c -> reply(c.getSource(), String.valueOf(Reborn.lead(EntityArgument.getPlayer(c, "target")))))));
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2)).then(row));
    }
    private static int reply(CommandSourceStack source, String text) { source.sendSuccess(() -> Component.literal(text), false); return 1; }
}
