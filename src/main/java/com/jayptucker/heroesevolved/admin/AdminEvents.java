package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.CompanyCommands;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.meteor.Starfall;
import com.jayptucker.heroesevolved.network.AdminStatePayload.EventEntry;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.story.sylar.CollectionArena;
import com.jayptucker.heroesevolved.story.sylar.SylarCommands;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.jayptucker.heroesevolved.village.VillageIncidents.Kind;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import com.jayptucker.heroesevolved.village.overload.Overloads;
import com.jayptucker.heroesevolved.village.overload.Storm;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;

import java.util.ArrayList;
import java.util.List;

/** The menu's event catalogue and lifecycle dispatch. Uses each event's own start/cleanup implementation. */
public final class AdminEvents {
    private AdminEvents() {}

    /**
     * The row of server settings (time fields' reach, size and who they catch): its buttons change a setting and its
     * cancel puts the defaults back, so "Cancel all events" leaves it alone.
     */
    public static final String SETTINGS = "timesettings";
    /** The row of mob scaling's settings (on or off, strength), a settings row like {@link #SETTINGS}. */
    public static final String MOB_SCALING = "mobscaling";

    /** The rows that switch the old world's events on and off, in each world (events/WorldEventSettings): settings rows. */
    public static final String EVENTS_OLD = "events_old", EVENTS_NEW = "events_new";

    /** The row that finds villages made into two towns and folds them into one (village/Towns): a tool, not an event. */
    public static final String TOWNS = "towns";

    /** The row of the Discord link (discord/DiscordLink): a tool whose state is connected or not. */
    public static final String DISCORD = "discord";

    /** The row of a player's boss rematches (combat/BossRematch): a settings row, so "Cancel all events" leaves it alone. */
    public static final String REMATCH = "rematch";
    /** What the End portal asks of whoever opens it (endportal/PortalPact; {@code /heroesevolved portal}), a settings row. */
    public static final String PORTAL = "endportal";
    /** The row that plays a cutscene for the selected player and stops it (cutscene/Cutscenes); its last button plays the whole ending. */
    public static final String SHOW = "cutscene";
    /** The row that switches each cutscene on or off for the server (cutscene/CutsceneSettings), a settings row. */
    public static final String CUTSCENES = "cutscenes";
    /** The End row's Bring Peter and Claire (story/companion/EndArrival; {@code /heroesevolved end allies now}). */
    public static final int END_ALLIES = 11, END_PLUNGE = 12;

    /**
     * The row of what the new world puts to sleep in people (newpower/Sleepers): a tool, its buttons act on the selected
     * player. Under them the menu draws the controls for who gets which (newpower/Choices), which work for someone who
     * isn't here too ({@code AdminScreen.newPowers}).
     */
    public static final String NEW_POWERS = "newpowers";

    /** Whether {@code id} is a row of settings rather than an event. */
    public static boolean setting(String id) { return SETTINGS.equals(id) || MOB_SCALING.equals(id) || REMATCH.equals(id) || PORTAL.equals(id)
            || CUTSCENES.equals(id) || EVENTS_OLD.equals(id) || EVENTS_NEW.equals(id); }

    /** Whether {@code id} is a row of upkeep tools (nothing runs, so nothing to cancel). */
    public static boolean tool(String id) { return TOWNS.equals(id) || DISCORD.equals(id) || NEW_POWERS.equals(id)
            || com.jayptucker.heroesevolved.reborn.RebornAdmin.ROW.equals(id) || com.jayptucker.heroesevolved.forcefield.FieldsAdmin.ROW.equals(id)
            || com.jayptucker.heroesevolved.builds.BuildImport.ROW.equals(id); }

    /** How a tool row's state reads in the console. */
    public static String toolState(String id, boolean active) {
        if (DISCORD.equals(id)) return active ? "CONNECTED" : "NOT CONNECTED";
        if (NEW_POWERS.equals(id)) return active ? "SOME STILL ASLEEP" : "NONE ASLEEP";
        if (com.jayptucker.heroesevolved.reborn.RebornAdmin.ROW.equals(id)) return active ? "RUNNING" : "NOT RUNNING";
        if (com.jayptucker.heroesevolved.forcefield.FieldsAdmin.ROW.equals(id)) return active ? "SOME STANDING" : "NONE STANDING";
        if (com.jayptucker.heroesevolved.builds.BuildImport.ROW.equals(id)) return active ? "BUILDS TO BRING" : "NOTHING WAITING";
        return active ? "FOUND" : "ALL CLEAR";
    }

    public static List<EventEntry> describe(MinecraftServer server, ServerPlayer target) {
        boolean player = target != null;
        String near = player ? "Near " + target.getName().getString() : "Select an online player";
        List<EventEntry> out = new ArrayList<>();
        for (boolean newWorld : new boolean[]{false, true})
            out.add(new EventEntry(newWorld ? EVENTS_NEW : EVENTS_OLD, newWorld ? "Events: new world" : "Events: old world", false,
                    "Entire server; saved to the config file; which events may start by themselves there",
                    com.jayptucker.heroesevolved.events.WorldEventSettings.status(newWorld),
                    com.jayptucker.heroesevolved.events.WorldEventSettings.changed(newWorld), true,
                    com.jayptucker.heroesevolved.events.WorldEventSettings.buttons(newWorld)));
        out.add(entry("eclipse", "Eclipse", false, "Start / cancel: entire server", EclipseService.describe(server).getString(),
                EclipseService.isActive(server), true, "First contact", "Totality", "Ring of fire", "Make the next one a ring"));
        out.add(entry(com.jayptucker.heroesevolved.events.WorldEventSettings.NEW_ECLIPSE, "Eclipse: new world (2.0)", false, "Start / cancel: the whole new world",
                EclipseService.describe(server, EclipseSky.NEW).getString() + " Its totality gives one of the new powers, asleep, to everyone there who has none,"
                        + " and silences powers under that sun. No blackout. A ring of fire gives them too, and silences nobody. It waits a day if the Director is being fought at Noonday.",
                EclipseService.isActive(server, EclipseSky.NEW), com.jayptucker.heroesevolved.newworld.NewWorld.world(server) != null,
                "First contact", "Totality", "Put the next one at noon tomorrow", "Ring of fire", "Make the next one a ring"));
        out.add(entry("eclipse_armour", "Eclipse armour (Corona)", false, near + " / cancel: drains the selected player's set",
                (player ? com.jayptucker.heroesevolved.helix.EclipseArmourCommands.status(target) + " " : "")
                        + "Fill and Half set every worn piece's Corona; it soaks blows before health. It fills by itself under"
                        + " open sky at totality, from a Corona Cell used while wearing it, and to half from an electrokinetic's lightning."
                        + " A Ringfire Core in the chestplate makes it a ring of fire, which strengthens friends instead."
                        + " Totality on or off is the wearer's own key: no power within " + Math.round(com.jayptucker.heroesevolved.helix.Totality.REACH) + " blocks of them answers but theirs.",
                player && com.jayptucker.heroesevolved.helix.EclipseArmour.charge(target) > 0, player, "Fill", "Half", "Totality on or off"));
        out.add(entry("blackout", "Blackout (totality)", false, near + " / cancel: server", com.jayptucker.heroesevolved.events.Blackout.describe()
                + " Waves come by themselves only at totality; Send a wave works any time. Cancel unmakes the dark's things"
                + " and stops this totality's waves.",
                com.jayptucker.heroesevolved.events.Blackout.dark() || com.jayptucker.heroesevolved.events.Blackout.live() > 0
                        || com.jayptucker.heroesevolved.events.Blackout.rising() > 0, player,
                "Send a wave", "Ring the bells", "Light returns"));
        int meltdowns = VillagerMeltdown.all().size() + VillageIncidents.pending(Kind.MELTDOWN);
        out.add(entry("meltdown", "Villager meltdown", false, near + " / cancel: server", VillagerMeltdown.describe()
                + " Queued: " + VillageIncidents.pending(Kind.MELTDOWN) + ".", meltdowns > 0, player,
                "60 seconds", "20 seconds", "Find village"));
        int gifts = Renegades.all().size() + Renegades.turningCount() + VillageIncidents.pending(Kind.AWAKENING)
                + VillageIncidents.pending(Kind.RENEGADE) + VillageIncidents.pending(Kind.GUARDIAN);
        out.add(entry("gifts", "Village awakenings", false, near + " / cancel: server", Renegades.all().size()
                + " siege(s), " + Renegades.turningCount() + " turning; queued starts: "
                + (gifts - Renegades.all().size() - Renegades.turningCount()) + "; "
                + com.jayptucker.heroesevolved.village.CallAnswers.answering() + " guardian(s) answering other villages' calls."
                + " Mark closes the nearest renegade's ring now; Bring back reaches the nearest renegade or Company asset;"
                + " Next phase, Break ward and Tear a house act on the nearest renegade's fight." + renegadeStatus(target, player)
                + " Cancel stops sieges, queued awakenings and answering guardians; existing guardians and hostile mobs remain.",
                gifts > 0, player, "Random gift", "Renegade", "Guardian", "Mark now", "Bring back", "Next phase", "Break ward", "Tear a house"));
        out.add(entry("overload", "Overload storms", false, near + " / cancel: server", Overloads.describe()
                + " Queued: " + VillageIncidents.pending(Kind.OVERLOAD) + ".", !Overloads.all().isEmpty()
                || VillageIncidents.pending(Kind.OVERLOAD) > 0, player, "Wildfire", "Supercell", "Blizzard", "Find village"));
        out.add(entry("starfall", "Starfall shower", false, "Start / cancel: Overworld", Starfall.describe(server)
                + " Cancel also clears falling meteors and queued great meteors.", Starfall.active(server), true, "Start shower"));
        out.add(entry("meteors", "Falling meteors", false, near + " / cancel: server", Meteors.describe()
                + " Queued great meteors: " + VillageIncidents.pending(Kind.METEOR) + ".", !Meteors.all().isEmpty()
                || VillageIncidents.pending(Kind.METEOR) > 0, player, "Falling star", "Great meteor", "Find village", "Break nearest", "Great in the wild", "Great at sea"));
        out.add(entry("clouds", "Holes in the clouds", false, near + " / Fill every hole: every player's sky",
                com.jayptucker.heroesevolved.sky.CloudHoles.describe() + " Flying through clouds tears them on each player's own screen."
                        + " Fill every hole clears them all at once.", false, player, com.jayptucker.heroesevolved.sky.CloudHoleCommands.STARTS));
        var raid = player ? raidAt(target) : null;
        out.add(entry("raid", "Village raid", false, near + " / cancel: same village", raid == null
                ? "No raid within 64 blocks. Start needs a loaded village bell. Surviving raiders remain after cancellation."
                : "Raid at " + raid.getCenter().toShortString() + ", wave " + raid.getGroupsSpawned() + ". Surviving raiders remain.",
                raid != null, player, "Start raid"));
        String company = player ? "Attention " + Math.round(CompanyAttention.of(target)) + " ("
                + CompanyAttention.band(target).name().toLowerCase(java.util.Locale.ROOT) + "). " : "";
        out.add(entry("company", "Company operations", false, near + " / cancel: server", company
                + CompanyOps.all().stream().filter(op -> !op.over()).count() + " operation(s), "
                + CompanyOps.all().stream().mapToInt(op -> op.drones().size()).sum() + " drone(s) up. "
                + (player && CompanyOps.pending(target) ? "Investigation queued for this player. " : "")
                + (player ? doorKnock(target) + homeRaid(target) : "")
                + com.jayptucker.heroesevolved.company.Taken.all(server.overworld()).size() + " person(s) taken, "
                + com.jayptucker.heroesevolved.company.Taken.assets().size() + " back as its assets (Bring the taken sends the first now). "
                + "Cancel recalls agents and drones, releases prisoners and clears queued operations; the taken stay taken"
                + " (/heroesevolved company taken release frees them).",
                !CompanyOps.all().isEmpty() || player && CompanyOps.pending(target)
                        || com.jayptucker.heroesevolved.company.Salvage.pending() > 0
                        || com.jayptucker.heroesevolved.company.Camp.pending() > 0, player,
                "Investigate", "Convoy", "Home raid", "Bring the taken", "Salvage team", "Holding camp", "Door knock", "Next raid wave"));
        out.add(entry("capture", "Capture (downed, cuffs, held)", false, near,
                (player ? com.jayptucker.heroesevolved.capture.CaptureCommands.status(target) + " " : "")
                        + com.jayptucker.heroesevolved.company.Camp.all().stream().filter(c -> c.captive() != null).count()
                        + " player(s) held in camps. Down acts as a Company agent's killing blow (the nearest agent comes to cuff);"
                        + " Camp pitches a holding camp 20 blocks ahead and locks the player in; Treat sends the doctor now."
                        + " Release frees them: up, uncuffed, the camp packed up, gear given back.",
                com.jayptucker.heroesevolved.capture.CaptureCommands.active(server), player,
                "Down", "Cuff", "Camp", "Treat now", "Release"));
        out.add(new EventEntry(TOWNS, "Duplicate towns", false, "Every remembered village in the Overworld",
                com.jayptucker.heroesevolved.village.Towns.status(server), com.jayptucker.heroesevolved.village.Towns.any(server), true,
                List.of("Merge now")));
        out.add(new EventEntry(DISCORD, "Discord link", false,
                "Entire server; settings in config/" + com.jayptucker.heroesevolved.discord.DiscordSettings.FILE,
                com.jayptucker.heroesevolved.discord.DiscordLink.status()
                        + " Update now sends the count again; Reconnect logs in afresh after you fix the token or the bot's permissions.",
                com.jayptucker.heroesevolved.discord.DiscordLink.connected(),
                com.jayptucker.heroesevolved.discord.DiscordLink.enabled(), List.of("Update now", "Reconnect")));
        out.add(entry("travellers", "Travellers on the road", false, near + " / cancel: every party on the server",
                com.jayptucker.heroesevolved.travel.Travellers.describe()
                        + " Each start sets a party on a road near the player, headed for the nearest village (refugees and a"
                        + " fugitive prefer a haven). Cancel sends every party on its way.",
                !com.jayptucker.heroesevolved.travel.Travellers.all().isEmpty(), player,
                "Pedlar", "Healer", "Caravan", "Refugees", "Fugitive", "Wanderer"));
        // The world whose villages the selected player means: theirs, or the old one.
        var home = target == null ? server.overworld() : com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel());
        boolean here = player && target.level() == home;
        int onRoad = com.jayptucker.heroesevolved.village.Villages.worlds(server).stream().mapToInt(com.jayptucker.heroesevolved.village.Settlers::onRoad).sum();
        out.add(entry("population", "Town population", false, near + " / cancel: everyone on the road between towns",
                (here ? com.jayptucker.heroesevolved.village.Settlers.describe(home, target.blockPosition())
                        : onRoad + " on the road between towns.")
                        + " Settle newcomers moves anyone from elsewhere near the town's bell in now; Send a migrant sets someone from"
                        + " the busiest town near it on the road to it, due at once; Arrive now brings everyone on the road into their"
                        + " town wherever it is loaded. Found a town makes one of the nearest bell, even a player's (towns are otherwise"
                        + " only generated); Forget this town makes a home again of one that was never generated. Cancel turns everyone on"
                        + " the road back to the town they left.",
                onRoad > 0, here,
                "Settle newcomers", "Send a migrant", "Arrive now", "Found a town", "Forget this town"));
        out.add(entry("town", "Town shops, police and streets", false, near + " / cancel: everyone the police are after",
                (here ? com.jayptucker.heroesevolved.town.Shops.status(home, target.blockPosition()) : "Select a player near a town of the new world.")
                        + " Fill every post puts a keeper in each empty shop and an officer at each empty place at the station now, instead of"
                        + " the next day; Lay a street starts the town on its next lane, with lots to build on. Cancel forgives everyone who"
                        + " hurt a townsperson and holsters every officer's gun.",
                com.jayptucker.heroesevolved.town.Police.anyoneInTrouble(), here,
                "Fill every post", "Lay a street"));
        out.add(entry("mayor", "Mayors and statues", false, near + " / cancel: that village's open thanks",
                (here ? com.jayptucker.heroesevolved.village.Mayors.status(home, target.blockPosition())
                        : com.jayptucker.heroesevolved.village.Mayors.open(server) + " thanks open on the server.")
                        + " Appoint chooses a new mayor; Thank as a save opens thanks for the player as if they had just saved the"
                        + " village (with a statue: their statue waits for the mayor to unveil); Raise my statue puts it up now;"
                        + " Convert turns pre-1.4 memorials and busts into statues; Take down removes every statue there."
                        + " Cancel closes open thanks; statues stay.",
                com.jayptucker.heroesevolved.village.Mayors.open(server) > 0, here,
                "Appoint mayor", "Thank as a save", "Thank with a statue", "Raise my statue", "Convert old memorials", "Take down statues"));
        int staying = com.jayptucker.heroesevolved.asylum.AsylumData.get(server).stays().size();
        out.add(entry("lives", "Boss lives and the Asylum", false, "selected player / cancel: let them out of the Asylum as they were",
                (player ? com.jayptucker.heroesevolved.combat.BossLives.describe(target) + " " : "") + staying + " player(s) in the Asylum."
                        + " Take a life costs one in that fight as a death there would; Last light sets off the player's last light"
                        + " (the blast, the Surge on allies near) and sends them to the Asylum (in the End's fight they go down on one knee"
                        + " instead); Pass this trial opens the veil of"
                        + " the one they're on (eight trials, then the Threshold);"
                        + " Through the light sends them home as the light does (power, levels and skills gone, items kept);"
                        + " Restore gives back every life in both fights. Cancel lets them out with everything they had.",
                staying > 0, player,
                "Take a Wither life", "Take a finale life", "Restore lives", "Last light", "Pass this trial", "Through the light"));
        long waitingAll = server.getPlayerList().getPlayers().stream().mapToLong(p -> {
            var pr = com.jayptucker.heroesevolved.journal.Objectives.progress(p);
            return pr.done().stream().filter(id -> !pr.claimed().contains(id)).count();
        }).sum();
        out.add(entry("objectives", "Journal objectives", false, "selected player / cancel: forget every objective (done and claimed)",
                (player ? com.jayptucker.heroesevolved.journal.Objectives.describe(target) + " " : "") + waitingAll + " reward(s) waiting online."
                        + " Claim waiting pays every reward they have waiting; Hide tracker or Show tracker switches their on-screen tracker."
                        + " Forgetting them all lets them be earned again. Journal, further up, marks one done.",
                waitingAll > 0, player,
                "Complete next", "Complete all", "Claim waiting", "Hide tracker", "Show tracker"));
        out.add(entry("foretold", "Isaac's paintings", false, near + " / cancel: every painting's future",
                com.jayptucker.heroesevolved.foretold.ForetoldCommands.status(server)
                        + " Paint gives the player a canvas of something tomorrow in view of where they stand; Due now makes"
                        + " every waiting one due this hour (someone must still be within 128 blocks). Cancel forgets them all:"
                        + " their canvases never come true.",
                com.jayptucker.heroesevolved.foretold.ForetoldCommands.waiting(server) > 0, player,
                "Paint a meteor", "Paint a fugitive", "Paint trouble", "Due now"));
        boolean playing = !com.jayptucker.heroesevolved.combat.Ultimates.live().isEmpty();
        out.add(entry("ultimate", "Class Supers", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: this player",
                com.jayptucker.heroesevolved.combat.UltimateCommands.status(server, target)
                        + " Cast leaves the meter alone; Offense still needs a foe in front of the player.",
                player ? com.jayptucker.heroesevolved.combat.Ultimates.running(target) : playing, player,
                "Cast their class's Super", "Fill their Super", "Empty their Super"));
        out.add(entry("combo", "Power combos", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: this player's combo",
                com.jayptucker.heroesevolved.combat.ComboCommands.status(server, target)
                        + " Play starts the combo at once with the nearest player whose power fits, on the foe the player looks"
                        + " at (or the nearest one in reach): no stamina, window or cooldown check. An Aurora and a Sunborn"
                        + " need no foe: they take hands and fire True Blue where the Aurora looks (it breaks blocks).",
                player ? com.jayptucker.heroesevolved.combat.PowerCombos.running(target)
                        : !com.jayptucker.heroesevolved.combat.PowerCombos.live().isEmpty() || !com.jayptucker.heroesevolved.combo.TrueBlue.live().isEmpty(), player,
                "Play a combo", "Clear their cooldown", "Switch their combos on/off"));
        out.add(entry("timefields", "Time fields", false, (player ? "Round " + target.getName().getString() : "Select an online player")
                        + " / cancel: this player's fields",
                com.jayptucker.heroesevolved.time.TimeFlow.status(server)
                        + " Start runs a timed field round the player, power or not; change the settings in Time field settings.",
                player ? com.jayptucker.heroesevolved.time.TimeFlow.holds(target)
                        : !com.jayptucker.heroesevolved.time.TimeFlow.fields(server).isEmpty(),
                player && !com.jayptucker.heroesevolved.time.TimeFlow.holds(target), "Between Seconds", "Freeze"));
        out.add(entry("otherself", "The Other You", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: this player's other self",
                com.jayptucker.heroesevolved.time.SecondSelf.status()
                        + " Split tears a second body out of the player for the configured time, power or not; cancel folds it"
                        + " back, handing over what it mined.",
                player ? com.jayptucker.heroesevolved.time.SecondSelf.active(target)
                        : com.jayptucker.heroesevolved.time.SecondSelf.count() > 0,
                player && !com.jayptucker.heroesevolved.time.SecondSelf.active(target), "Split"));
        List<String> scenes = new ArrayList<>();
        for (var c : com.jayptucker.heroesevolved.cutscene.Cutscene.values()) scenes.add(c.title);
        scenes.add("The whole ending");
        out.add(new EventEntry(SHOW, "Cutscenes", true, (player ? target.getName().getString() : "Select an online player")
                + " / cancel: stops theirs (no selection: everyone's)",
                com.jayptucker.heroesevolved.cutscene.Cutscenes.status()
                        + " A button plays that scene for the selected player, whether or not they have come to it. Nothing in it counts,"
                        + " and they are put back where they stood when it ends or is stopped. The whole ending is Sylar's death, space and the fall, with the volume's title.",
                player ? com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(target) : com.jayptucker.heroesevolved.cutscene.Cutscenes.any(),
                player && !com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(target), scenes));
        out.add(new EventEntry(CUTSCENES, "Cutscenes: on or off", false, "Entire server; saved to the config file",
                com.jayptucker.heroesevolved.cutscene.CutsceneSettings.describe(),
                com.jayptucker.heroesevolved.cutscene.CutsceneSettings.changed(), true,
                com.jayptucker.heroesevolved.cutscene.CutsceneSettings.buttons()));
        out.add(new EventEntry(SETTINGS, "Time field settings", false, "Entire server; saved to the config file",
                com.jayptucker.heroesevolved.time.TimeFieldSettings.describe() + " Running Between Seconds and Freeze"
                        + " change size at once; a running Perception keeps its size. Reset puts back an area of 128 blocks"
                        + " that catches everyone.",
                com.jayptucker.heroesevolved.time.TimeFieldSettings.changed(), true,
                com.jayptucker.heroesevolved.time.TimeFieldSettings.buttons()));
        out.add(new EventEntry(MOB_SCALING, "Mob scaling", false, "Entire server; saved to the config file; monsters that appear afterwards",
                com.jayptucker.heroesevolved.combat.MobScalingSettings.status(target),
                com.jayptucker.heroesevolved.combat.MobScalingSettings.changed(), true,
                com.jayptucker.heroesevolved.combat.MobScalingSettings.buttons()));
        out.add(entry(REMATCH, "Boss rematches", false, "Selected player; the next time they fight each boss",
                (player ? target.getName().getString() + ": " + com.jayptucker.heroesevolved.combat.BossRematch.describe(target) + " " : "Select a player to see how often they have beaten each boss. ")
                        + "Every win counts for everyone who fought, and each one makes that boss's next fight harder: "
                        + Math.round(com.jayptucker.heroesevolved.combat.BossRematch.HEALTH_STEP * 100) + "% more health and " + Math.round(com.jayptucker.heroesevolved.combat.BossRematch.BLOW_STEP * 100)
                        + "% harder blows a win, up to " + com.jayptucker.heroesevolved.combat.BossRematch.MAX_TIER + " wins. The most experienced fighter sets the fight."
                        + " Its warnings and locks don't change. A button counts one more win; Reset forgets all of them.",
                player && java.util.Arrays.stream(com.jayptucker.heroesevolved.combat.BossRematch.Boss.values()).anyMatch(b -> com.jayptucker.heroesevolved.combat.BossRematch.wins(target, b) > 0), player,
                "Wither +1", "End +1", "Sylar +1", "Renegades +1"));
        out.add(entry("wither", "Wither: Containment Failure", true, near + " / phase and cancel: all fighters",
                com.jayptucker.heroesevolved.wither.WitherArena.status(server),com.jayptucker.heroesevolved.wither.WitherArena.busy(server),player,
                "Open breach", "Enter fight", "Advance phase", "Finish it", "Break ward", "Skip its speech", "Scatter or gather its light"));
        out.add(new EventEntry(PORTAL, "End portal: who it takes", false, "Entire server; saved with the world; offerings from now on",
                com.jayptucker.heroesevolved.endportal.PortalPact.status(server), com.jayptucker.heroesevolved.endportal.PortalPact.get(server).changed(), true,
                List.of(com.jayptucker.heroesevolved.endportal.PortalPact.buttons(server))));
        out.add(entry("dragon", "End: The Living Seal", true, near + " / the rest: all fighters",
                com.jayptucker.heroesevolved.endgame.EndBattle.status(server) + com.jayptucker.heroesevolved.endportal.Plunge.line() + com.jayptucker.heroesevolved.story.companion.EndArrival.status(server),
                com.jayptucker.heroesevolved.endgame.EndBattle.active() || com.jayptucker.heroesevolved.endportal.Plunge.running(), player,
                "Start fight", "Advance phase", "Break its locks", "Ground it", "Finish Dragon", "Spew brood",
                "Skip to the change", "Skip to Sylar's fight", "Finish Sylar", "Skip the last cut and his words", "Skip to the hole",
                "Bring Peter and Claire", "Drag in everyone near them", "Skip to him draining their armor",
                "Drop the two domes", "Break every tower crystal", "Put them on a linked pillar", "Out of lives, or back up", "Everyone out of lives"));
        // Each of the Dragon's moves by itself, at the selected player (endgame/SealFight.OPERATOR).
        out.add(entry("dragon_moves", "End: the Dragon's moves", true, near + " / each move is aimed at the selected player; cancel: ends the End fight",
                com.jayptucker.heroesevolved.endgame.EndBattle.dragonStatus(), com.jayptucker.heroesevolved.endgame.EndBattle.dragonFights(), player,
                "Rift Dive", "Breath run", "Starfall", "Chain harpoon", "Chain Sweep (phase 1)", "Bite", "Tail", "Wing buffet", "Scorch", "Rush", "Roar", "Leap",
                "Undertow", "Snatch", "Maelstrom", "Gale", "The Unmaking", "Spire Swoop (someone on a pillar)", "Shackles (2+ players)"));
        // Each of his moves by itself, at the selected player (endgame/InheritanceMoves).
        out.add(entry("inheritance", "End: Sylar's moves", true, near + " / each move is aimed at the selected player; cancel: ends the End fight",
                com.jayptucker.heroesevolved.endgame.EndBattle.sylarStatus(), com.jayptucker.heroesevolved.endgame.EndBattle.sylarFights(), player,
                "Talons", "Flay", "Pounce", "Tail", "Scissors (phase 2)", "Rend", "By the throat", "Stolen Second", "Haul down", "Stoop (phase 2)",
                "Breath (phase 2)", "Cocoon (phase 2)", "Towerfall (phase 2)", "All the Endings (phase 3)", "Catch (your arrows)", "Torn ground", "Siphon a charged suit", "Split into copies", "One Finger (2+ players)", "The Hunger (takes their power)", "Repeat his last string", "Break his guard", "Supercharge him"));
        // Sylar's black hole and cracked time (2.0 part one: endgame/hole/BlackHole, time/TimeCrack).
        out.add(entry("hole", "Black hole (2.0 part one)", true, (player ? target.getName().getString() : "Select an online player")
                        + " for Release and Take / the rest: the whole world / cancel: let everyone go and close it",
                com.jayptucker.heroesevolved.endgame.hole.BlackHole.status(server) + " " + com.jayptucker.heroesevolved.time.TimeCrack.status(server)
                        + " Held players cross into the new world when their films (the explosion, then adrift in space until a rift opens) end (New world, Player page); Release puts them back where"
                        + " they came into the End from instead, keeping their power, items, level and Mastery."
                        + " Offline players are let go at their next login (/heroesevolved hole release <name>)."
                        + " Open over the island doesn't eat anything; Eat the End starts the eating Sylar's death starts, and what it"
                        + " eats is gone (Reset stops it). Bring the island back makes the End's island whole again as it first was; what players built there stays gone.",
                com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(server) || !com.jayptucker.heroesevolved.endgame.hole.BlackHole.heldIds(server).isEmpty(), true,
                "Release selected", "Release everyone", "Take selected in (film, then the fall)", "Open over the island",
                "Reset the hole", "Mend time", "Crack time", "Eat the End (builds are lost)", "Bring the island back"));
        // The old world's builds (2.0: builds/Builds, BuildKeeper, BuildFalls).
        out.add(entry("builds", "Builds from the old world (2.0)", true, (player ? target.getName().getString() : "Select an online player")
                        + " for Mark, Space, Drop / Copy: whole world / cancel: nothing more comes down now",
                com.jayptucker.heroesevolved.builds.BuildAdmin.status(server)
                        + " Mark lets the selected admin's empty hand set a box's corners (left click, right click); save it with"
                        + " /heroesevolved builds save <name> <player>. Any size will do; a big one is copied over some seconds. Every build is copied again whenever anyone goes to the End."
                        + " Drop is a test: a real crater and a real wreck near them.",
                com.jayptucker.heroesevolved.builds.BuildFalls.falling() > 0, true,
                "Mark corners on / off (selected)", "Copy every build now", "Show selected the builds in space", "Drop a build near selected (test)"));
        // Another world's (builds/BuildImport): its buttons are the worlds there are, and then what was found in one.
        List<String> imports = com.jayptucker.heroesevolved.builds.BuildImport.buttons(server);
        out.add(entry(com.jayptucker.heroesevolved.builds.BuildImport.ROW, "Import builds from an old world", true, "Whole world",
                com.jayptucker.heroesevolved.builds.BuildImport.status(server), com.jayptucker.heroesevolved.builds.BuildImport.some(server), !imports.isEmpty(), imports.toArray(String[]::new)));
        // The new world (2.0: newworld/NewWorld, Crossing, Landfall).
        out.add(entry("newworld", "New world (2.0)", true, (player ? target.getName().getString() : "Select an online player")
                        + " for Cross, End pieces, Visit, Undo, Dirt and the sword's / rest: whole world / cancel: all in the air",
                com.jayptucker.heroesevolved.newworld.NewWorldAdmin.status(server)
                        + " Cross takes the power (kept on record) and the ender chest's contents and drops them out of the sky;"
                        + " Visit takes nothing; Undo gives both back and returns them to the old world."
                        + " The shards of Hiro's sword sleep in whoever had Space-Time, and wake as Worldwalking when their heart stops."
                        + " The hilt opens Peter's shop for a Worldwalker who knows it does; handing it to somebody ends any other.",
                com.jayptucker.heroesevolved.newworld.Landfall.anyFalling(), com.jayptucker.heroesevolved.newworld.NewWorld.world(server) != null,
                "Cross selected now", "Bring End pieces down round selected", "Visit the new world (nothing taken)",
                "Allow old powers for those who crossed", "Bar old powers again", "Undo selected's crossing",
                "Selected carries the sword's shards", "Nobody carries the shards", "Dirt and blood on selected: on / off",
                "Selected knows the shop's door: yes / no", "Hand selected the hilt", "Shut selected's door", "This world begins with the fall"));
        // What sleeps in whoever crossed (2.0: newpower/Sleepers).
        List<String> sleepers = com.jayptucker.heroesevolved.newpower.Sleepers.status(server);
        out.add(entry(NEW_POWERS, "New powers waking (2.0)", true, "The first three: " + (player ? target.getName().getString() : "an online player you select") + ", once they have crossed",
                String.join("\n", com.jayptucker.heroesevolved.newpower.Choices.summary(server))
                        + "\nWhoever left a power behind is given a new one, which wakes in danger or at the first dawn after a whole night; whoever had none waits for the new world's Eclipse.",
                sleepers.stream().anyMatch(line -> line.contains("sleep")), player,
                "Put their power to sleep in them now", "Wake what sleeps in them now", "Forget: begin again for them"));
        // The first town (2.0, Chapter One: town/FirstTown), its lab and the barn.
        out.add(entry(com.jayptucker.heroesevolved.town.FirstTownAdmin.ROW, "First town (2.0)", true, (player ? target.getName().getString() : "Select an online player")
                        + " for Go and Hasn't been there / the rest: the whole world",
                com.jayptucker.heroesevolved.town.FirstTownAdmin.status(server)
                        + " Everyone lands round it. The rooms under the lab can't be seen, dug into or entered until they are opened;"
                        + " the kitchen wall has a broken and a patched state for the story.",
                false, com.jayptucker.heroesevolved.town.FirstTownAdmin.chosen(server), com.jayptucker.heroesevolved.town.FirstTownAdmin.STARTS));
        // Volume Two, both chapters so far (2.0: reborn/Reborn).
        out.add(entry(com.jayptucker.heroesevolved.reborn.RebornAdmin.ROW, "Volume Two: \"Reborn\" and \"Truth and Consequences\" (2.0)", true, (player ? target.getName().getString() : "Select an online player")
                        + " for the buttons about a player / the rest: the whole world's one story",
                com.jayptucker.heroesevolved.reborn.RebornAdmin.status(server)
                        + " Someone who has stopped playing can be taken off the list even while they are away: /heroesevolved reborn without <name>."
                        + " /heroesevolved reborn beat <beat> goes straight to any beat.",
                com.jayptucker.heroesevolved.reborn.RebornAdmin.on(server), com.jayptucker.heroesevolved.reborn.RebornAdmin.can(server), com.jayptucker.heroesevolved.reborn.RebornAdmin.STARTS));
        // The new world's nights (2.0: nights/Nights).
        out.add(entry(com.jayptucker.heroesevolved.nights.NightsAdmin.ROW, "Nights in the new world (2.0)", true, (player ? target.getName().getString() + " and whoever is near them" : "Select an online player")
                        + " / the last button: the whole world / cancel: everything out there",
                com.jayptucker.heroesevolved.nights.NightsAdmin.status(server)
                        + " Rain and towns keep the Endborn away, and a shut door keeps them out. Which nights they come, and monsters with old powers, can be switched off here or on the Server page.",
                com.jayptucker.heroesevolved.nights.NightsAdmin.out(), com.jayptucker.heroesevolved.newworld.NewWorld.world(server) != null, com.jayptucker.heroesevolved.nights.NightsAdmin.STARTS));
        // Force fields (2.0: forcefield/Fields): players' own, and the walls round the ship and Noonday.
        out.add(entry(com.jayptucker.heroesevolved.forcefield.FieldsAdmin.ROW, "Force fields (2.0)", false, (player ? target.getName().getString() : "Select an online player")
                        + " for the first three / the rest: the whole world",
                com.jayptucker.heroesevolved.forcefield.FieldsAdmin.status(server)
                        + " Only True Blue breaks one in play. Whoever is in creative walks through any of them, and can change or pick up anybody's generator.",
                com.jayptucker.heroesevolved.forcefield.FieldsAdmin.any(), true, com.jayptucker.heroesevolved.forcefield.FieldsAdmin.STARTS));
        // The new world's dungeons (2.0: dungeon/Dungeons), and the Endborn in them.
        out.add(entry("dungeon", "Dungeons (2.0)", true, (player ? target.getName().getString() : "Select an online player")
                        + " for Go, Build and the Endborn / the rest: the whole world / cancel: everyone inside, to the door",
                com.jayptucker.heroesevolved.dungeon.DungeonAdmin.status(server)
                        + " A dungeon can't be broken or built in, and its rooms open in order. Win this room opens the gate of the room its party"
                        + " is in; Start it again shuts every gate; Unseal and forget it lets its blocks be broken and a new one be placed.",
                com.jayptucker.heroesevolved.dungeon.DungeonAdmin.fighting(), com.jayptucker.heroesevolved.newworld.NewWorld.world(server) != null,
                com.jayptucker.heroesevolved.dungeon.DungeonAdmin.STARTS));
        // Heavyweight's one move that takes real blocks away (heavyweight/WholeHouse).
        out.add(entry("houses", "Carried homes (Heavyweight)", false, (player ? target.getName().getString() : "Select an online player")
                        + " for Put selected's back / the rest: every world",
                com.jayptucker.heroesevolved.heavyweight.WholeHouse.status(server),
                com.jayptucker.heroesevolved.heavyweight.WholeHouse.anyUp(server), com.jayptucker.heroesevolved.heavyweight.WholeHouse.anyUp(server),
                "Put selected's home back", "Put every home back"));
        // Shade (2.0: shade/ShadeAdmin): what it has left standing in the world.
        out.add(entry("shade", "Shade: covered lights", true, (player ? target.getName().getString() : "Select an online player") + " / cancel: every light, dusk and Shade (whole server)",
                com.jayptucker.heroesevolved.shade.ShadeAdmin.status(server, target), com.jayptucker.heroesevolved.shade.ShadeAdmin.active(server), player,
                "Selected: shadows home, Turnabout ready", "Selected: Shadowless", "Selected: up out of the ground"));
        // Overgrowth's gardens (overgrowth/OvergrowthAdmin).
        out.add(entry("garden", "Overgrowth gardens", false, (player ? target.getName().getString() : "Select an online player") + " / cancel: everyone's plants",
                com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.status(server) + " Cancel withers everything anyone has growing and opens every wood; blocks a Living Bridge or Regrowth left stay.",
                com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.any(), player, com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.STARTS));
        out.add(entry("entropy", "Old things (Entropy)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everything old, whole server",
                com.jayptucker.heroesevolved.entropy.EntropyAdmin.status(), com.jayptucker.heroesevolved.entropy.EntropyAdmin.active(), player,
                "Fill selected's arms", "Age every foe within 10 blocks of selected"));
        out.add(entry("selves", "Bodies out (Duplication)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everybody folded home, whole server",
                com.jayptucker.heroesevolved.duplication.DuplicationAdmin.status(), com.jayptucker.heroesevolved.duplication.DuplicationAdmin.active(), player,
                "Everyone of selected steps out", "Selected: Full House ready"));
        // Mirage's lies, and the buildings it has hidden (mirage/MirageAdmin).
        out.add(entry("mirage", "Lies (Mirage)", false, (player ? target.getName().getString() : "Select an online player") + " / cancel: every lie and hidden building (whole server)",
                com.jayptucker.heroesevolved.mirage.MirageAdmin.status(server, target), com.jayptucker.heroesevolved.mirage.MirageAdmin.active(server), player,
                "Selected: shimmers home, Heatstroke ready", "Selected: Only Light", "Selected: touched, and there again"));
        // The old world's two made again on the new powers' kit (newpower/Remade).
        out.add(entry("circuits", "Lines (Electrokinesis)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every line let go, whole server",
                com.jayptucker.heroesevolved.electro.ElectroAdmin.status(server), com.jayptucker.heroesevolved.electro.ElectroAdmin.active(), player,
                com.jayptucker.heroesevolved.electro.ElectroAdmin.STARTS));
        out.add(entry("embers", "Gone dark (Pyrokinesis)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every waiting fire put out, whole server",
                com.jayptucker.heroesevolved.pyro.PyroAdmin.status(server), com.jayptucker.heroesevolved.pyro.PyroAdmin.active(), player,
                com.jayptucker.heroesevolved.pyro.PyroAdmin.STARTS));
        out.add(entry("parts", "Parts (Shapeshifting)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everybody gets their own arms and legs back, whole server",
                com.jayptucker.heroesevolved.shapeshift.ShapeAdmin.status(server), com.jayptucker.heroesevolved.shapeshift.ShapeAdmin.active(server), player,
                com.jayptucker.heroesevolved.shapeshift.ShapeAdmin.STARTS));
        out.add(entry("notes", "Notes (Sonic Resonance)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every note and wall of sound stopped, whole server",
                com.jayptucker.heroesevolved.sonic.SonicAdmin.status(), com.jayptucker.heroesevolved.sonic.SonicAdmin.active(), player, com.jayptucker.heroesevolved.sonic.SonicAdmin.STARTS));
        out.add(entry("wakes", "Wakes (Superspeed)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everybody being pulled along put down, whole server",
                com.jayptucker.heroesevolved.speed.SpeedAdmin.status(), com.jayptucker.heroesevolved.speed.SpeedAdmin.active(), player, com.jayptucker.heroesevolved.speed.SpeedAdmin.STARTS));
        out.add(entry("thoughts", "Thoughts (Telepathy)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every mind given back to whoever's it is, whole server",
                com.jayptucker.heroesevolved.telepathy.TelepathyAdmin.status(), com.jayptucker.heroesevolved.telepathy.TelepathyAdmin.active(), player, com.jayptucker.heroesevolved.telepathy.TelepathyAdmin.STARTS));
        out.add(entry("machines", "Machines (Matter Assembly)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everything anybody has assembled taken apart, whole server",
                com.jayptucker.heroesevolved.assembly.AssemblyAdmin.status(), com.jayptucker.heroesevolved.assembly.AssemblyAdmin.active(), player, com.jayptucker.heroesevolved.assembly.AssemblyAdmin.STARTS));
        out.add(entry("far_hands", "Far hands (Telekinesis)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every far hand empty, whole server",
                com.jayptucker.heroesevolved.telekinesis.KineticAdmin.status(), com.jayptucker.heroesevolved.telekinesis.KineticAdmin.active(), player, com.jayptucker.heroesevolved.telekinesis.KineticAdmin.STARTS));
        out.add(entry("mimic", "Everyone I've met (Mimicry)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every mimic only themselves again, whole server",
                com.jayptucker.heroesevolved.mimicry.MimicAdmin.status(), com.jayptucker.heroesevolved.mimicry.MimicAdmin.active(), player, com.jayptucker.heroesevolved.mimicry.MimicAdmin.STARTS));
        out.add(entry("growths", "Growths (Regeneration)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everything grown on everybody is shed, whole server",
                com.jayptucker.heroesevolved.regeneration.RegenAdmin.status(server), com.jayptucker.heroesevolved.regeneration.RegenAdmin.active(server), player,
                com.jayptucker.heroesevolved.regeneration.RegenAdmin.STARTS));
        out.add(entry("panes", "Panes (Invisibility)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every pane taken down, whole server",
                com.jayptucker.heroesevolved.invisibility.ForceAdmin.status(), com.jayptucker.heroesevolved.invisibility.ForceAdmin.active(), player,
                com.jayptucker.heroesevolved.invisibility.ForceAdmin.STARTS));
        out.add(entry("cores", "Cores (Induced Radioactivity)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everybody cooled and every dose gone, whole server",
                com.jayptucker.heroesevolved.radiation.RadiationAdmin.status(), com.jayptucker.heroesevolved.radiation.RadiationAdmin.active(), player,
                com.jayptucker.heroesevolved.radiation.RadiationAdmin.STARTS));
        out.add(entry("heights", "Heights (Flight)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every twister let go, whole server",
                com.jayptucker.heroesevolved.flight.FlightAdmin.status(), com.jayptucker.heroesevolved.flight.FlightAdmin.active(), player,
                com.jayptucker.heroesevolved.flight.FlightAdmin.STARTS));
        out.add(entry("stills", "Stills held (Cryokinesis)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everything in the ice melted, whole server",
                com.jayptucker.heroesevolved.cryo.CryoAdmin.status(), com.jayptucker.heroesevolved.cryo.CryoAdmin.active(), player,
                com.jayptucker.heroesevolved.cryo.CryoAdmin.STARTS));
        out.add(entry("holes", "Holes open (Geokinesis)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every hole put back, whole server",
                com.jayptucker.heroesevolved.phasing.GeoAdmin.status(), com.jayptucker.heroesevolved.phasing.GeoAdmin.active(), player,
                com.jayptucker.heroesevolved.phasing.GeoAdmin.STARTS));
        out.add(entry("tides", "Water out (Hydrokinesis)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: everybody's water home, whole server",
                com.jayptucker.heroesevolved.hydro.HydroAdmin.status(server), com.jayptucker.heroesevolved.hydro.HydroAdmin.active(server), player,
                com.jayptucker.heroesevolved.hydro.HydroAdmin.STARTS));
        out.add(entry("beats", "Beats and doors (Vibe)", false, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: every door shut and every beat forgotten, whole server",
                com.jayptucker.heroesevolved.vibe.VibeAdmin.status(), com.jayptucker.heroesevolved.vibe.VibeAdmin.active(), player,
                com.jayptucker.heroesevolved.vibe.VibeAdmin.STARTS));
        out.add(entry("sylarstalk", "Sylar: the stalker", true, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: the sighting or duel running (whole server)",
                (player ? com.jayptucker.heroesevolved.story.sylar.SylarStalk.status(target) + " " : "")
                        + "Now: " + com.jayptucker.heroesevolved.story.sylar.SylarStalk.running() + ". Next sighting starts this"
                        + " player's next one at once; Start duel brings him to open ground near them now; Forget record starts"
                        + " them again from their first sighting. Cancel sends everyone home and nothing counts.",
                com.jayptucker.heroesevolved.story.sylar.SylarSightings.running() || com.jayptucker.heroesevolved.story.sylar.SylarDuel.running(),
                player && !com.jayptucker.heroesevolved.story.sylar.SylarSightings.running() && !com.jayptucker.heroesevolved.story.sylar.SylarDuel.running(),
                "Next sighting", "Start duel", "Forget record"));
        out.add(entry("sylarultimatum", "Sylar: the Ultimatum", true, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: the Ultimatum running (whole server)",
                "Now: " + com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.describe() + ". He folds in beside this player,"
                        + " names a village " + com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.NEAR + " to "
                        + com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.FAR + " blocks off and what he did there, and a clock"
                        + " counts down: Clockwork (a bomb by the bell), Hostage (a villager in his collar) or Lie (nothing there; a"
                        + " name comes off his list). Run out the clock ends it now as if late; Undo it stops it as if this player did."
                        + " Cancel leaves the village as it was, and nothing counts.",
                com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.running(), player,
                "Clockwork", "Hostage", "Lie", "Run out the clock", "Undo it"));
        out.add(entry("sylardrain", "Sylar: too fast", true, (player ? target.getName().getString() : "Select an online player")
                        + " / cancel: the drain running (whole server)",
                (player ? com.jayptucker.heroesevolved.story.sylar.SylarDrain.status(target) + " " : "")
                        + "Now: " + com.jayptucker.heroesevolved.story.sylar.SylarDrain.describe() + ". Drain now brings him to this"
                        + " player at once (they must be above Power Level " + com.jayptucker.heroesevolved.story.sylar.SylarDrain.to()
                        + "), alone or not; Due now makes them due, and he still waits until they are alone; Forget record lets"
                        + " him come again. Cancel lets go before anything is taken.",
                com.jayptucker.heroesevolved.story.sylar.SylarDrain.running(),
                player && !com.jayptucker.heroesevolved.story.sylar.SylarDrain.running(),
                "Drain now", "Due now", "Forget record"));
        out.add(entry("sylarunbound", "Sylar: what holds him", true, near + " / cancel: every one of him fighting now",
                com.jayptucker.heroesevolved.story.sylar.UnboundAdmin.status() + " Other mods' items and cages never hold him: he steps out"
                        + " beside somebody else. Stopped or slowed time has him for a second; an Offense Super stops him for two.",
                com.jayptucker.heroesevolved.story.sylar.UnboundAdmin.any(), player && com.jayptucker.heroesevolved.story.sylar.UnboundAdmin.any(),
                com.jayptucker.heroesevolved.story.sylar.UnboundAdmin.STARTS));
        out.add(entry("sylar", "Sylar's Collection", true, near + " / cancel: all fighters", SylarCommands.status(server),
                CollectionArena.open(), player && !CollectionArena.open(), "Start fight"));
        out.add(entry("prologue", "The Last Day", true, player ? target.getName().getString() + " / pods: all participants" : near,
                "Phase: " + PrologueService.phase() + ". Start enrolls this player; cancel wakes only this player in the bunker.",
                player && (PrologueService.isMember(target) || PrologueService.isWaiting(target)), player,
                "Enter prologue"));
        out.add(entry("vision", "Odessa vision", true, near + " / next beat: the vision running / cancel: all vision viewers",
                "Now: " + TimeIntroService.status() + ". Replay the awakening vision for this player without changing their power "
                        + "(it waits until Odessa is available); Next beat moves a running vision on as its first visitor.",
                TimeIntroService.sceneRunning() || player && (TimeIntroService.isQueued(target)
                || com.jayptucker.heroesevolved.time.intro.TimeGather.gathering(target)), player, "Replay vision", "Next beat"));
        out.add(entry("wayback", "The way back (time travel)", true, near + " / cancel: everyone in the past and any vision of it",
                com.jayptucker.heroesevolved.time.wayback.WayBack.status(server),
                com.jayptucker.heroesevolved.time.wayback.WayBack.running()
                        || com.jayptucker.heroesevolved.time.wayback.WayBackVision.staging(), player,
                "Start trip", "Vibe vision", "Reset", "Next beat", "Slip the grip", "Lose the hold",
                "Sylar: next phase", "Sylar: stagger", "Sylar: one hit left", "Knock fighters down", "Lift everyone", "Touch Peter", "Sylar: break his guard"));
        out.add(entry("peter", "Peter (brought home)", true, near + " / cancel: wherever he is",
                com.jayptucker.heroesevolved.story.companion.PeterHome.status(server),
                com.jayptucker.heroesevolved.story.companion.PeterHome.find(server) != null, player,
                "Bring Peter here", "Reset Peter", "Remember: taken"));
        var claire = com.jayptucker.heroesevolved.story.claire.ClaireData.get(server);
        out.add(entry("claire", "Claire (her call, her cage, home)", true, near + " / cancel: wherever she is",
                com.jayptucker.heroesevolved.story.claire.ClaireStory.status(server),
                claire.stage() == com.jayptucker.heroesevolved.story.claire.ClaireData.Stage.CALLING || claire.caged()
                        || com.jayptucker.heroesevolved.story.claire.ClaireHome.find(server) != null, player,
                "Call now", "Cage her", "Free her", "Bring Claire here", "Reset Claire", "Sylar took her", "Hand me one of her books"));
        out.add(entry("flare", "Solar flare", true, "the whole world (Replay the eruption: " + (player ? target.getName().getString() + " only" : "select a player") + ") / cancel: clear it",
                com.jayptucker.heroesevolved.flare.SolarFlare.status(server) + " In this world it never starts by itself any more (2.0 part one: the flare is the new world's); these buttons test its code.",
                com.jayptucker.heroesevolved.flare.SolarFlare.begun(server), true,
                "Start the countdown", "Jump to the last hours", "Hit now", "Replay the eruption", "Clear the flare",
                "Jump to its last day", "A day after it hit", "Its worst (3 days on)"));
        out.add(entry("meridian", "Relay stations and Noonday", true, (player ? target.getName().getString() : "Select a player") + " / cancel: the new world's countdown (whole server)",
                com.jayptucker.heroesevolved.flare.FlareWatch.status(server) + (com.jayptucker.heroesevolved.flare.FlareWatch.waits(server) ? " Find the readings tells this player and their team, and starts no clock: the story does, once they have all read the date in Noonday's locked room."
                        : " Finding the readings at Noonday starts it, for real: Find the readings does that for this player and their team.")
                        + " Go to takes them near the nearest one of the new world. Cancel stops the countdown and forgets who knew.",
                com.jayptucker.heroesevolved.flare.FlareWatch.revealed(server), true,
                "Go to a relay station", "Go to Noonday", "Find the readings", "Hits in a day", "Hits in a minute", "Guards stand down", "Start the countdown", "Strike the sun", "Make the sun whole"));
        out.add(entry("turning", "Turning the flare", true, (player ? target.getName().getString() : "Select a player") + " / cancel: masts, the Director and the push (whole server)",
                com.jayptucker.heroesevolved.turning.TurningCommands.status(server) + " Start the fight takes this player to Noonday's ring by day with the masts turned. Next goes on to his next phase, his end, or the rings full."
                        + " Cancel ends it and forgets the masts, the plan and that he was beaten.",
                com.jayptucker.heroesevolved.turning.NoonFight.now() != null, true,
                "Go to Guynorman", "He has a plan", "Turn the nearest mast", "Turn every mast", "Start the fight", "Next stage", "Start the push", "Stop the fight", "Power the nearest mast"));
        out.add(entry("guynorman", "Guynorman, changed", true, (player ? target.getName().getString() : "Select a player") + " / cancel: his fight",
                com.jayptucker.heroesevolved.guynorman.GuyFight.status() + " Start puts him in front of this player, wherever they stand: open, level ground is best. Next goes on to his next part, then his end. The story isn't touched.",
                com.jayptucker.heroesevolved.guynorman.GuyFight.now() != null, true,
                "Start the fight", "Next part", "His arm splits", "Wedge the split", "Break a blade", "The shield grows", "Slam", "Close his hand", "Long sweep", "The yard", "Blades in the ground", "The floor freezes", "The floor stops", "Stop the fight"));
        out.replaceAll(row -> com.jayptucker.heroesevolved.events.WorldEventSettings.marked(server, row));
        return List.copyOf(out);
    }

    /** The home raid this player is in, if any: its wave, who is standing, its pylons. */
    private static String homeRaid(ServerPlayer target) {
        var raid = com.jayptucker.heroesevolved.company.Raid.around(target);
        return raid == null ? "" : "Home raid on " + raid.subject().getName().getString() + ": " + raid.describe()
                + " (Next raid wave skips the quiet, or sends this wave home for the next). ";
    }

    /** {@code target}'s door: a visit under way, or when the Company next knocks and whether it has a reason to. */
    private static String doorKnock(ServerPlayer target) {
        if (CompanyOps.current(target) instanceof com.jayptucker.heroesevolved.company.Canvass visit)
            return "Agents at their door: " + visit.describe() + ". ";
        CompanyAttention.File f = CompanyAttention.file(target);
        if (!com.jayptucker.heroesevolved.company.Canvass.eligible(target)) return "No reason to knock on their door (Door knock sends agents anyway). ";
        if (f.knockDue() < 0) return "A door knock will be planned shortly. ";
        float days = (f.knockDue() - com.jayptucker.heroesevolved.village.Days.clock(target.serverLevel()))
                / (float) com.jayptucker.heroesevolved.village.Days.DAY;
        return days <= 0 ? "A door knock is due (by day, while they are near their bed). "
                : String.format(java.util.Locale.ROOT, "Next door knock in %.1f day(s)%s. ", days, f.namedBy() != null ? ", someone named them" : "");
    }

    /** The nearest renegade fight's phase, health and ward, for the status line ("" when none is near). */
    private static String renegadeStatus(ServerPlayer target, boolean player) {
        if (!player) return "";
        var f = com.jayptucker.heroesevolved.gifted.RenegadeFight.nearest(target.serverLevel(), target.position(), 64);
        return f == null ? "" : " Nearest fight: " + f.describe() + ".";
    }

    /** The nearest siege to {@code target} (within 96 blocks) marks its nearest villager, the ring already closed. */
    private static String markNow(ServerPlayer target) {
        Renegades.Terror best = null;
        double bestD = 96 * 96;
        for (Renegades.Terror t : Renegades.all()) {
            if (t.renegade().level() != target.level()) continue;
            double d = t.renegade().distanceToSqr(target);
            if (d < bestD) { bestD = d; best = t; }
        }
        if (best == null) return "No renegade siege within 96 blocks.";
        Renegades.hurry(best.renegade());
        return best.prey() != null ? best.renegade().getName().getString() + " has marked " + best.prey().getName().getString()
                + "; its ring is closed." : "That renegade has nobody left to mark.";
    }

    /** {@code target} reaches the nearest renegade or Company asset within 64 blocks, as if they had crouched beside it. */
    private static String bringBack(ServerPlayer target) {
        net.minecraft.world.entity.Mob best = null;
        double bestD = 64 * 64;
        for (var g : com.jayptucker.heroesevolved.gifted.GiftedMobs.all()) {
            var m = g.mob();
            if (m.level() != target.level() || !m.isAlive() || !com.jayptucker.heroesevolved.gifted.Mercy.reachable(g.gift())
                    || com.jayptucker.heroesevolved.gifted.Mercy.returning(m)) continue;
            double d = m.distanceToSqr(target);
            if (d < bestD) { bestD = d; best = m; }
        }
        if (best == null) return "No renegade or Company asset within 64 blocks.";
        com.jayptucker.heroesevolved.gifted.Mercy.bringBack(best, target);
        return target.getName().getString() + " reaches " + best.getName().getString() + "; they are coming back.";
    }

    private static EventEntry entry(String id, String title, boolean story, String scope, String status,
                                    boolean active, boolean canStart, String... starts) {
        return new EventEntry(id, title, story, scope, status, active, canStart, List.of(starts));
    }

    public static String start(MinecraftServer server, ServerPlayer target, String id, int variant) {
        EventEntry entry = describe(server, target).stream().filter(e -> e.id().equals(id)).findFirst().orElse(null);
        if (entry == null || variant < 0 || variant >= entry.starts().size()) return "Unknown event or start option.";
        if (!entry.canStart()) return "This event cannot start now; select an online player or cancel its current run.";
        return switch (id) {
            case "wither" -> com.jayptucker.heroesevolved.wither.WitherArena.operatorStart(target,variant);
            case "dragon_moves" -> com.jayptucker.heroesevolved.endgame.EndBattle.operatorDragon(target, variant);
            case "inheritance" -> com.jayptucker.heroesevolved.endgame.EndBattle.operatorMove(target, variant);
            case "dragon" -> variant == END_PLUNGE ? com.jayptucker.heroesevolved.endportal.Plunge.here(target)
                    : variant == END_ALLIES ? com.jayptucker.heroesevolved.story.companion.EndArrival.now(server)
                    : com.jayptucker.heroesevolved.endgame.EndBattle.operatorStart(target, variant);
            case "eclipse_armour" -> variant == 0 ? com.jayptucker.heroesevolved.helix.EclipseArmourCommands.fill(target)
                    : variant == 2 ? com.jayptucker.heroesevolved.helix.EclipseArmourCommands.totality(target)
                    : com.jayptucker.heroesevolved.helix.EclipseArmourCommands.half(target);
            case "eclipse" -> variant == 3 ? EclipseService.setNextRing(server, EclipseSky.OLD, true)
                    : (variant == 0 ? EclipseService.start(server) : variant == 2 ? EclipseService.beginRing(server, EclipseSky.OLD) : EclipseService.beginTotality(server))
                    ? "Started " + entry.starts().get(variant) + "." : "The Eclipse is already in that phase.";
            case "meltdown" -> variant == 2 ? incident(target, Kind.MELTDOWN)
                    : VillagerMeltdown.startNear(target.serverLevel(), target.position(), (variant == 0 ? 60 : 20) * 20) != null
                    ? "Started a meltdown near " + target.getName().getString() + "." : "No eligible grown villager within 64 blocks.";
            case "gifts" -> variant == 3 ? markNow(target) : variant == 4 ? bringBack(target)
                    : variant == 5 ? com.jayptucker.heroesevolved.gifted.RenegadeFight.admin(target.serverLevel(), target.position(), "phase")
                    : variant == 6 ? com.jayptucker.heroesevolved.gifted.RenegadeFight.admin(target.serverLevel(), target.position(), "ward")
                    : variant == 7 ? com.jayptucker.heroesevolved.gifted.RenegadeFight.admin(target.serverLevel(), target.position(), "wreck")
                    : incident(target, new Kind[]{Kind.AWAKENING, Kind.RENEGADE, Kind.GUARDIAN}[variant]);
            case "blackout" -> switch (variant) {
                case 0 -> {
                    int n = com.jayptucker.heroesevolved.events.Blackout.send(target.serverLevel(), target,
                            Math.max(2, com.jayptucker.heroesevolved.events.Blackout.perWave(target.serverLevel().getDifficulty(), 0)));
                    yield n > 0 ? "The ground is cracking open in " + n + " place(s) near " + target.getName().getString() + "."
                            : "No open ground 14 to 24 blocks from them, or already " + com.jayptucker.heroesevolved.events.BlackoutGeometry.MOST + " near.";
                }
                case 1 -> "Rang " + com.jayptucker.heroesevolved.events.Blackout.ringBells(target.serverLevel(), true) + " village bell(s).";
                default -> "The light returns: " + com.jayptucker.heroesevolved.events.Blackout.lightReturns(server) + " of the dark's things unmade.";
            };
            case "overload" -> variant == 3 ? incident(target, Kind.OVERLOAD)
                    : Overloads.startNear(target.serverLevel(), target.position(), Storm.values()[variant],
                    HeroesEvolvedConfig.COMMON.overloadTicks.get()) != null ? "Started " + entry.starts().get(variant) + "."
                    : "No eligible grown villager within 64 blocks.";
            case "starfall" -> { Starfall.force(server, true); yield "Started Starfall in the Overworld."; }
            case "combo" -> variant == 0 ? com.jayptucker.heroesevolved.combat.ComboCommands.start(target, null, null)
                    : variant == 1 ? com.jayptucker.heroesevolved.combat.ComboCommands.reset(target)
                    : com.jayptucker.heroesevolved.combat.ComboCommands.toggle(target);
            case "ultimate" -> variant == 0 ? com.jayptucker.heroesevolved.combat.UltimateCommands.cast(target, null)
                    : variant == 1 ? com.jayptucker.heroesevolved.combat.UltimateCommands.reset(target)
                    : com.jayptucker.heroesevolved.combat.UltimateCommands.meter(target, 0);
            case "meteors" -> {
                if (variant == 2) yield incident(target, Kind.METEOR);
                if (variant == 3) {
                    String done = Meteors.breakNearest(target.serverLevel(), target.position());
                    yield done == null ? "No meteor in the sky in " + target.getName().getString() + "'s world." : done;
                }
                if (variant >= 4) {
                    int ticks = HeroesEvolvedConfig.COMMON.meteorGreatTicks.get();
                    Meteor m = variant == 4 ? Starfall.wild(target, ticks) : Starfall.sea(target, MeteorGeometry.SEA_WIDE, ticks);
                    yield m == null ? (variant == 4 ? "No loaded dry ground 64 to 160 blocks from " : "No open water 64 to 160 blocks from ")
                            + target.getName().getString() + "." : "A great meteor is coming down " + (variant == 4 ? "in the open" : "into the sea")
                            + " at " + net.minecraft.core.BlockPos.containing(m.land()).toShortString() + ".";
                }
                if (variant == 0) {
                    if (Starfall.near(target) == null) yield "No loaded ground nearby for a falling star.";
                } else Meteors.great(target.serverLevel(), target.blockPosition(), HeroesEvolvedConfig.COMMON.meteorGreatTicks.get());
                yield "A " + entry.starts().get(variant).toLowerCase(java.util.Locale.ROOT) + " is falling near " + target.getName().getString() + ".";
            }
            case "clouds" -> com.jayptucker.heroesevolved.sky.CloudHoleCommands.tear(target.serverLevel(), target.position(), variant);
            case "raid" -> startRaid(target);
            case "travellers" -> {
                var kind = com.jayptucker.heroesevolved.travel.Party.Kind.values()[variant];
                var party = com.jayptucker.heroesevolved.travel.Travellers.start(target, kind);
                yield party == null ? "No village within 256 blocks to head for, or no open road near this player."
                        : "A " + entry.starts().get(variant).toLowerCase(java.util.Locale.ROOT) + " party is on the road to the village at "
                        + party.bell().toShortString() + ".";
            }
            case "objectives" -> switch (variant) {
                case 0 -> {
                    var next = com.jayptucker.heroesevolved.journal.Objectives.next(target);
                    yield next == null ? target.getName().getString() + " has done every objective."
                            : com.jayptucker.heroesevolved.journal.ObjectiveCommands.complete(target, next.id());
                }
                case 1 -> com.jayptucker.heroesevolved.journal.ObjectiveCommands.complete(target, "all");
                case 2 -> {
                    var pr = com.jayptucker.heroesevolved.journal.Objectives.progress(target);
                    int paid = 0;
                    for (var o : com.jayptucker.heroesevolved.journal.Objectives.ALL)
                        if (pr.done().contains(o.id()) && !pr.claimed().contains(o.id())) { com.jayptucker.heroesevolved.journal.Objectives.claim(target, o.id()); paid++; }
                    yield "Paid " + paid + " reward(s). " + com.jayptucker.heroesevolved.journal.Objectives.describe(target);
                }
                case 3 -> { com.jayptucker.heroesevolved.journal.Objectives.track(target, com.jayptucker.heroesevolved.journal.Objectives.HIDDEN); yield target.getName().getString() + "'s tracker is hidden."; }
                default -> { com.jayptucker.heroesevolved.journal.Objectives.track(target, com.jayptucker.heroesevolved.journal.Objectives.AUTO); yield target.getName().getString() + "'s tracker follows the next objective."; }
            };
            case "lives" -> switch (variant) {
                case 0, 1 -> {
                    var fight = com.jayptucker.heroesevolved.combat.BossLives.Fight.values()[variant];
                    int lost = Math.min(com.jayptucker.heroesevolved.combat.BossLives.MAX, com.jayptucker.heroesevolved.combat.BossLives.lost(target, fight) + 1);
                    com.jayptucker.heroesevolved.combat.BossLives.set(target, fight, lost);
                    yield com.jayptucker.heroesevolved.combat.BossLives.describe(target);
                }
                case 2 -> { com.jayptucker.heroesevolved.combat.BossLives.restore(target); yield "Every life back: " + com.jayptucker.heroesevolved.combat.BossLives.describe(target); }
                case 3 -> {
                    var fight = com.jayptucker.heroesevolved.combat.BossLives.fight(target);
                    // (The End has no last light: whoever is out of lives there goes down on one knee, endgame/Spent.)
                    if (fight == com.jayptucker.heroesevolved.combat.BossLives.Fight.FINALE) yield com.jayptucker.heroesevolved.endgame.EndBattle.operatorStart(target, 17);
                    com.jayptucker.heroesevolved.combat.BossLives.lastLight(target, fight == null ? com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER : fight);
                    yield target.getName().getString() + "'s last light went off; they wake in the Asylum next tick.";
                }
                case 4 -> com.jayptucker.heroesevolved.asylum.Asylum.skip(target) ? com.jayptucker.heroesevolved.asylum.Asylum.describe(target)
                        : target.getName().getString() + " has no trial left to pass (or isn't in the Asylum).";
                default -> com.jayptucker.heroesevolved.asylum.Asylum.release(target, true)
                        ? target.getName().getString() + " went home through the light: power, levels and skills gone, items kept."
                        : target.getName().getString() + " wasn't in the Asylum.";
            };
            case "mayor" -> switch (variant) {
                case 0 -> com.jayptucker.heroesevolved.village.Mayors.appointNear(com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel()), target.blockPosition());
                case 1 -> com.jayptucker.heroesevolved.village.Mayors.thankNow(target, false);
                case 2 -> com.jayptucker.heroesevolved.village.Mayors.thankNow(target, true);
                case 3 -> com.jayptucker.heroesevolved.village.Mayors.statueNow(target);
                case 4 -> com.jayptucker.heroesevolved.village.Mayors.convertNear(com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel()), target.blockPosition());
                default -> com.jayptucker.heroesevolved.village.Mayors.clearNear(com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel()), target.blockPosition());
            };
            case "town" -> {
                var world = com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel());
                yield variant == 0 ? com.jayptucker.heroesevolved.town.Shops.fill(world, target.blockPosition())
                        : com.jayptucker.heroesevolved.town.TownLanes.layNear(world, target.blockPosition());
            }
            case "population" -> switch (variant) {
                case 0 -> com.jayptucker.heroesevolved.village.Settlers.settleNow(com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel()), target.blockPosition());
                case 1 -> com.jayptucker.heroesevolved.village.Settlers.migrateNow(com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel()), target.blockPosition());
                case 3 -> com.jayptucker.heroesevolved.village.Towns.found(com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel()), target.blockPosition());
                case 4 -> com.jayptucker.heroesevolved.village.Towns.forget(com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel()), target.blockPosition());
                default -> com.jayptucker.heroesevolved.village.Settlers.arriveNow(com.jayptucker.heroesevolved.village.Villages.world(target.serverLevel()));
            };
            case "foretold" -> variant == 3 ? com.jayptucker.heroesevolved.foretold.ForetoldCommands.dueNow(server)
                    : com.jayptucker.heroesevolved.foretold.ForetoldCommands.paintFor(target,
                    com.jayptucker.heroesevolved.foretold.Foretold.Kind.values()[variant], 1);
            case "company" -> variant == 7 ? CompanyCommands.nextWaveFor(target)
                    : variant == 3 ? CompanyCommands.bringTakenFor(target)
                    : variant == 4 ? CompanyCommands.salvageFor(target)
                    : variant == 5 ? CompanyCommands.campFor(target)
                    : CompanyCommands.startFor(new String[]{"investigate", "convoy", "raid", "", "", "", "knock"}[variant], target) != null
                    ? "Started Company " + entry.starts().get(variant).toLowerCase(java.util.Locale.ROOT) + "."
                    : "Company start refused: already busy, or no loaded village/prisoner available.";
            case "capture" -> switch (variant) {
                case 0 -> com.jayptucker.heroesevolved.capture.CaptureCommands.downFor(target);
                case 1 -> com.jayptucker.heroesevolved.capture.CaptureCommands.cuffFor(target);
                case 2 -> com.jayptucker.heroesevolved.capture.CaptureCommands.campFor(target);
                case 3 -> com.jayptucker.heroesevolved.capture.CaptureCommands.treatFor(target);
                default -> com.jayptucker.heroesevolved.capture.CaptureCommands.releaseFor(target);
            };
            case "entropy" -> com.jayptucker.heroesevolved.entropy.EntropyAdmin.start(target, variant);
            case "selves" -> com.jayptucker.heroesevolved.duplication.DuplicationAdmin.start(target, variant);
            case "mirage" -> com.jayptucker.heroesevolved.mirage.MirageAdmin.act(target, variant);
            case "circuits" -> com.jayptucker.heroesevolved.electro.ElectroAdmin.start(target, variant);
            case "embers" -> com.jayptucker.heroesevolved.pyro.PyroAdmin.start(target, variant);
            case "stills" -> com.jayptucker.heroesevolved.cryo.CryoAdmin.start(target, variant);
            case "growths" -> com.jayptucker.heroesevolved.regeneration.RegenAdmin.start(target, variant);
            case "parts" -> com.jayptucker.heroesevolved.shapeshift.ShapeAdmin.start(target, variant);
            case "notes" -> com.jayptucker.heroesevolved.sonic.SonicAdmin.start(target, variant);
            case "wakes" -> com.jayptucker.heroesevolved.speed.SpeedAdmin.start(target, variant);
            case "thoughts" -> com.jayptucker.heroesevolved.telepathy.TelepathyAdmin.start(target, variant);
            case "machines" -> com.jayptucker.heroesevolved.assembly.AssemblyAdmin.start(target, variant);
            case "far_hands" -> com.jayptucker.heroesevolved.telekinesis.KineticAdmin.start(target, variant);
            case "mimic" -> com.jayptucker.heroesevolved.mimicry.MimicAdmin.start(target, variant);
            case "panes" -> com.jayptucker.heroesevolved.invisibility.ForceAdmin.start(target, variant);
            case "cores" -> com.jayptucker.heroesevolved.radiation.RadiationAdmin.start(target, variant);
            case "heights" -> com.jayptucker.heroesevolved.flight.FlightAdmin.start(target, variant);
            case "holes" -> com.jayptucker.heroesevolved.phasing.GeoAdmin.start(target, variant);
            case "tides" -> com.jayptucker.heroesevolved.hydro.HydroAdmin.start(target, variant);
            case "beats" -> com.jayptucker.heroesevolved.vibe.VibeAdmin.start(target, variant);
            case "sylarstalk" -> switch (variant) {
                case 0 -> com.jayptucker.heroesevolved.story.sylar.SylarStalk.next(target);
                case 1 -> com.jayptucker.heroesevolved.story.sylar.SylarStalk.duel(target);
                default -> { com.jayptucker.heroesevolved.story.sylar.SylarStalk.reset(target); yield "Forgot " + target.getName().getString() + "'s sightings; they start again from the first."; }
            };
            case "sylarultimatum" -> switch (variant) {
                case 0, 1, 2 -> {
                    com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.force(com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.Threat.values()[variant]);
                    String said = com.jayptucker.heroesevolved.story.sylar.SylarStalk.show(target, com.jayptucker.heroesevolved.story.sylar.SylarStalk.Kind.ULTIMATUM);
                    if (!com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.running()) com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.force(null);
                    yield said;
                }
                case 3 -> com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.expire() ? "The clock runs out now." : "No Ultimatum is counting down.";
                default -> com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.defuse(target)
                        ? "Undone, as if " + target.getName().getString() + " took it apart." : "Nothing to undo (none counting down, or it was a lie).";
            };
            case "sylardrain" -> switch (variant) {
                case 0 -> {
                    String refused = com.jayptucker.heroesevolved.story.sylar.SylarDrain.begin(target, true);
                    yield refused.isEmpty() ? "He has come for " + target.getName().getString() + "." : refused;
                }
                case 1 -> com.jayptucker.heroesevolved.story.sylar.SylarDrain.dueNow(target);
                default -> { com.jayptucker.heroesevolved.story.sylar.SylarDrain.forget(target); yield "Forgot " + target.getName().getString() + "'s drain; he may come again once they pass the Level."; }
            };
            case "sylarunbound" -> com.jayptucker.heroesevolved.story.sylar.UnboundAdmin.start(target, variant);
            case "sylar" -> {
                var refused = CollectionArena.operatorRefusal(target);
                yield refused != null ? refused.getString() : CollectionArena.open(target, true) != null
                        ? "Opened the Collection." : "The Collection could not open.";
            }
            case "prologue" -> {
                if (PrologueService.isMember(target) || PrologueService.isWaiting(target)) yield "That player is already in the Last Day.";
                PrologueService.join(target); yield "Enrolled " + target.getName().getString() + " in the Last Day.";
            }
            case "vision" -> variant == 1 ? TimeIntroService.advance(server)
                    : TimeIntroService.replay(target) ? "Queued the Odessa vision for this player." : "This player is already in a scene or queued for a vision.";
            case "wayback" -> switch (variant) {
                case 0 -> {
                    String refused = com.jayptucker.heroesevolved.time.wayback.WayBack.begin(target, true);
                    yield refused != null ? refused : "Started the trip for " + target.getName().getString()
                            + ": everyone going is warned for three seconds, then gathered and taken into the past.";
                }
                case 1 -> {
                    String refused = com.jayptucker.heroesevolved.time.wayback.WayBackVision.show(target, true);
                    yield refused != null ? refused : "Showing " + target.getName().getString() + " the Vibe vision of the trip.";
                }
                case 3 -> com.jayptucker.heroesevolved.time.wayback.WayBack.next(server);
                case 4 -> com.jayptucker.heroesevolved.time.wayback.WayBack.slip(server);
                case 5 -> com.jayptucker.heroesevolved.time.wayback.WayBack.lose(server);
                // Sylar's second fight (from the stab on): story/sylar/FrozenCityFight.
                case 6 -> com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.nextPhase();
                case 7 -> com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.staggerNow();
                case 8 -> com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.pinNow();
                case 9 -> com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.knockDownAll();
                case 10 -> com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.liftAll();
                // The Peter scene (after Sylar is beaten): time/wayback/WayBackPeter.
                case 11 -> com.jayptucker.heroesevolved.time.wayback.WayBack.touchPeter(server);
                case 12 -> com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.breakGuardNow();
                default -> com.jayptucker.heroesevolved.time.wayback.WayBack.reset(server, target);
            };
            case "peter" -> switch (variant) {
                case 1 -> com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);
                // What the world remembers of the way back (the Last Day's film, Claire's books, Sylar), with no trip.
                case 2 -> com.jayptucker.heroesevolved.story.companion.PeterHome.remember(server, target);
                default -> com.jayptucker.heroesevolved.story.companion.PeterHome.summon(target);
            };
            // Claire (story/claire): her call, her cage in the Wither's fight, and Claire at home.
            case "claire" -> switch (variant) {
                case 0 -> com.jayptucker.heroesevolved.story.claire.ClaireStory.callNow(target);
                case 1 -> com.jayptucker.heroesevolved.story.claire.ClaireStory.cageNow(server);
                case 2 -> com.jayptucker.heroesevolved.story.claire.ClaireStory.freeNow(target);
                case 3 -> com.jayptucker.heroesevolved.story.claire.ClaireHome.summon(target);
                // The timeline: as if the way back's theft had been seen (her books fade from now on).
                case 5 -> com.jayptucker.heroesevolved.story.claire.ClaireStory.stealNow(server);
                case 6 -> target == null ? "Select an online player to hand her book to." : com.jayptucker.heroesevolved.story.claire.ClaireStory.bookNow(target);
                default -> com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            };
            case "builds" -> variant == 1 ? com.jayptucker.heroesevolved.builds.BuildAdmin.refreshAll(server) : target == null ? "Select an online player." : switch (variant) {
                case 0 -> target.hasPermissions(2) ? com.jayptucker.heroesevolved.builds.BuildMarking.toggle(target) : target.getName().getString() + " isn't an admin, so they can't mark builds.";
                case 2 -> com.jayptucker.heroesevolved.builds.BuildAdmin.space(target);
                default -> com.jayptucker.heroesevolved.builds.BuildAdmin.drop(target, null);
            };
            case com.jayptucker.heroesevolved.builds.BuildImport.ROW -> com.jayptucker.heroesevolved.builds.BuildImport.press(server, variant);
            case "houses" -> variant == 0 && target == null ? "Select an online player."
                    : com.jayptucker.heroesevolved.heavyweight.WholeHouse.putBack(server, variant == 0 ? target : null) + " home(s) are back where they stood.";
            case "newworld" -> switch (variant) {
                case 3 -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.oldPowers(server, true);
                case 4 -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.oldPowers(server, false);
                case 7 -> com.jayptucker.heroesevolved.worldwalking.Bearer.set(server, null);
                case 12 -> com.jayptucker.heroesevolved.newworld.Beginning.begin(server);
                default -> target == null ? "Select an online player." : switch (variant) {
                    case 0 -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.cross(target);
                    case 1 -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.debris(target);
                    case 2 -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.visit(target);
                    case 6 -> com.jayptucker.heroesevolved.worldwalking.Bearer.set(server, target);
                    default -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.undo(target);
                    case 8 -> com.jayptucker.heroesevolved.newworld.Grime.toggle(target);
                    case 9 -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.knowsDoor(target);
                    case 10 -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.hilt(target);
                    case 11 -> com.jayptucker.heroesevolved.newworld.NewWorldAdmin.shutDoor(target);
                };
            };
            case com.jayptucker.heroesevolved.events.WorldEventSettings.NEW_ECLIPSE -> variant == 2 ? EclipseService.tomorrow(server, EclipseSky.NEW)
                    : variant == 4 ? EclipseService.setNextRing(server, EclipseSky.NEW, true)
                    : (variant == 0 ? EclipseService.start(server, EclipseSky.NEW) : variant == 3 ? EclipseService.beginRing(server, EclipseSky.NEW) : EclipseService.beginTotality(server, EclipseSky.NEW))
                    ? "Started " + entry.starts().get(variant) + " over the new world." : "The new world's Eclipse is already in that phase.";
            case NEW_POWERS -> switch (variant) {
                case 0 -> com.jayptucker.heroesevolved.newpower.Sleepers.sleep(target, null);
                case 1 -> com.jayptucker.heroesevolved.newpower.Sleepers.wakeNow(target);
                default -> com.jayptucker.heroesevolved.newpower.Sleepers.forget(target);
            };
            case com.jayptucker.heroesevolved.town.FirstTownAdmin.ROW -> com.jayptucker.heroesevolved.town.FirstTownAdmin.start(server, target, variant);
            case com.jayptucker.heroesevolved.reborn.RebornAdmin.ROW -> com.jayptucker.heroesevolved.reborn.RebornAdmin.start(server, target, variant);
            case com.jayptucker.heroesevolved.nights.NightsAdmin.ROW -> com.jayptucker.heroesevolved.nights.NightsAdmin.start(server, target, variant);
            case com.jayptucker.heroesevolved.forcefield.FieldsAdmin.ROW -> com.jayptucker.heroesevolved.forcefield.FieldsAdmin.start(server, target, variant);
            case "dungeon" -> com.jayptucker.heroesevolved.dungeon.DungeonAdmin.start(server, target, variant);
            case "shade" -> com.jayptucker.heroesevolved.shade.ShadeAdmin.act(target, variant);
            case "garden" -> target == null ? "Select an online player." : com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.start(target, variant);
            case "hole" -> switch (variant) {
                case 0 -> target == null ? "Select an online held player to let go."
                        : com.jayptucker.heroesevolved.endgame.hole.BlackHole.release(server, target.getUUID())
                        ? target.getName().getString() + " is let go, back where they came into the End from." : target.getName().getString() + " isn't held.";
                case 1 -> "Let go " + com.jayptucker.heroesevolved.endgame.hole.BlackHole.releaseAll(server) + " held player(s) (offline ones at their next login).";
                case 2 -> target == null ? "Select an online player to send in." : com.jayptucker.heroesevolved.endgame.hole.BlackHole.takeNow(target);
                case 3 -> com.jayptucker.heroesevolved.endgame.hole.BlackHole.openHere(server);
                case 4 -> { com.jayptucker.heroesevolved.endgame.hole.BlackHole.reset(server); yield "Everyone held is let go and the black hole is closed (what it ate of the End stays gone)."; }
                case 5 -> com.jayptucker.heroesevolved.time.TimeCrack.mend(server) ? "Time is whole again: the way back, Freeze and slowed time work as before (shards stay shards)." : "Time wasn't cracked.";
                case 7 -> com.jayptucker.heroesevolved.endgame.hole.HoleEater.beginNow(server);
                case 8 -> com.jayptucker.heroesevolved.endgame.hole.EndIsland.mend(server);
                default -> com.jayptucker.heroesevolved.time.TimeCrack.crack(server).size() + " player(s) online carried Hiro's sword; time is cracked.";
            };
            // The solar flare (flare/SolarFlare). In part one it never starts by itself: these test its code for 2.0.
            case "flare" -> switch (variant) {
                case 0 -> com.jayptucker.heroesevolved.flare.SolarFlare.start(server);
                case 1 -> com.jayptucker.heroesevolved.flare.SolarFlare.jump(server, .9F);
                case 2 -> com.jayptucker.heroesevolved.flare.SolarFlare.jump(server, 1);
                case 3 -> target == null ? "Select an online player to play the eruption for." : com.jayptucker.heroesevolved.flare.SolarFlare.replay(target);
                case 5 -> com.jayptucker.heroesevolved.flare.SolarFlare.jump(server, com.jayptucker.heroesevolved.flare.FlareGeometry.CLOSE);
                case 6 -> com.jayptucker.heroesevolved.flare.SolarFlare.after(server, 1);
                case 7 -> com.jayptucker.heroesevolved.flare.SolarFlare.after(server, com.jayptucker.heroesevolved.flare.FlareGeometry.SWELTER_DAYS);
                default -> com.jayptucker.heroesevolved.flare.SolarFlare.clear(server);
            };
            case "meridian" -> switch (variant) {
                case 0, 1 -> target == null ? "Select an online player to take there." : com.jayptucker.heroesevolved.outpost.OutpostCommands.go(target,
                        variant == 0 ? com.jayptucker.heroesevolved.outpost.OutpostStructure.RELAY : com.jayptucker.heroesevolved.outpost.OutpostStructure.NOONDAY);
                case 2 -> target == null ? "Select an online player to find them." : com.jayptucker.heroesevolved.outpost.OutpostCommands.found(target);
                case 3 -> com.jayptucker.heroesevolved.flare.FlareWatch.hitsIn(server, 24 * 3_600_000L);
                case 4 -> com.jayptucker.heroesevolved.flare.FlareWatch.hitsIn(server, 60_000);
                case 6 -> com.jayptucker.heroesevolved.flare.FlareWatch.hitsIn(server, com.jayptucker.heroesevolved.flare.FlareWatch.LENGTH);
                case 7 -> com.jayptucker.heroesevolved.flare.SunStrike.now(server);
                case 8 -> com.jayptucker.heroesevolved.flare.SunStrike.undo(server);
                default -> com.jayptucker.heroesevolved.outpost.OutpostCommands.standDown(server);
            };
            case "turning" -> switch (variant) {
                case 1 -> com.jayptucker.heroesevolved.turning.TurningCommands.plan(server);
                case 3 -> com.jayptucker.heroesevolved.turning.TurningCommands.masts(server);
                case 5 -> com.jayptucker.heroesevolved.turning.NoonFight.next();
                case 7 -> com.jayptucker.heroesevolved.turning.TurningCommands.stop();
                default -> target == null ? "Select an online player for this." : switch (variant) {
                    case 0 -> com.jayptucker.heroesevolved.turning.TurningCommands.visit(target);
                    case 2 -> com.jayptucker.heroesevolved.turning.TurningCommands.mast(target);
                    case 8 -> com.jayptucker.heroesevolved.turning.TurningCommands.power(target);
                    default -> com.jayptucker.heroesevolved.turning.TurningCommands.start(target, variant == 6);
                };
            };
            case "guynorman" -> switch (variant) {
                case 0 -> target == null ? "Select an online player for this." : com.jayptucker.heroesevolved.guynorman.GuyCommands.start(target);
                case 1 -> com.jayptucker.heroesevolved.guynorman.GuyFight.nextPart();
                case 2 -> com.jayptucker.heroesevolved.guynorman.GuyCommands.cast(GuyAct.SPLIT);
                case 3 -> com.jayptucker.heroesevolved.guynorman.GuyCommands.wedge();
                case 4 -> com.jayptucker.heroesevolved.guynorman.GuyCommands.snap();
                case 5 -> com.jayptucker.heroesevolved.guynorman.GuyCommands.cast(GuyAct.DARK);
                case 13 -> com.jayptucker.heroesevolved.guynorman.GuyCommands.stop();
                default -> com.jayptucker.heroesevolved.guynorman.GuyCommands.cast(List.of(GuyAct.SLAM, GuyAct.CLOSE, GuyAct.SWEEP, GuyAct.YARD, GuyAct.RODS, GuyAct.COLD, GuyAct.STILL).get(variant - 6));
            };
            case "timefields" -> {
                if (variant == 0) com.jayptucker.heroesevolved.time.TimeSlowService.start(target, 5);
                else com.jayptucker.heroesevolved.time.TimeStopService.start(target, 5);
                yield "Started " + entry.starts().get(variant) + " round " + target.getName().getString() + " at "
                        + target.blockPosition().toShortString() + ". "
                        + com.jayptucker.heroesevolved.time.TimeFlow.status(server);
            }
            case "otherself" -> com.jayptucker.heroesevolved.time.SecondSelf.split(target,
                    HeroesEvolvedConfig.COMMON.timeSecondSelfSeconds.get())
                    ? "Split " + target.getName().getString() + " in two; the other self stands beside them in a moment."
                    : "Split refused: the player is already split, riding, or has no room beside them.";
            case SETTINGS -> com.jayptucker.heroesevolved.time.TimeFieldSettings.press(variant);
            case MOB_SCALING -> com.jayptucker.heroesevolved.combat.MobScalingSettings.press(variant);
            case PORTAL -> com.jayptucker.heroesevolved.endportal.PortalPact.press(server, variant);
            case CUTSCENES -> com.jayptucker.heroesevolved.cutscene.CutsceneSettings.press(variant);
            case SHOW -> {
                var all = com.jayptucker.heroesevolved.cutscene.Cutscene.values();
                yield com.jayptucker.heroesevolved.cutscene.Cutscenes.play(target, variant < all.length ? List.of(all[variant]) : com.jayptucker.heroesevolved.cutscene.Cutscenes.ENDING);
            }
            case EVENTS_OLD, EVENTS_NEW -> com.jayptucker.heroesevolved.events.WorldEventSettings.press(id.equals(EVENTS_NEW), variant);
            case REMATCH -> {
                var boss = com.jayptucker.heroesevolved.combat.BossRematch.Boss.values()[variant];
                com.jayptucker.heroesevolved.combat.BossRematch.set(target, boss, com.jayptucker.heroesevolved.combat.BossRematch.wins(target, boss) + 1);
                yield target.getName().getString() + " has beaten " + boss.title + " " + com.jayptucker.heroesevolved.combat.BossRematch.wins(target, boss) + " time(s). " + com.jayptucker.heroesevolved.combat.BossRematch.describe(target);
            }
            case TOWNS -> com.jayptucker.heroesevolved.village.Towns.mergeNow(server);
            case DISCORD -> variant == 0 ? com.jayptucker.heroesevolved.discord.DiscordLink.update()
                    : com.jayptucker.heroesevolved.discord.DiscordLink.reconnect();
            default -> "Unknown event.";
        };
    }

    public static String incident(ServerPlayer target, Kind kind) {
        var level = target.serverLevel();
        // Prefer a loaded bell, including operator-built villages in worlds without generated structures.
        var village = com.jayptucker.heroesevolved.village.Villages.nearestBell(level, target.blockPosition(), 64).orElse(null);
        if (village == null) village = VillageIncidents.find(level, target.blockPosition(),
                HeroesEvolvedConfig.COMMON.villageIncidentRange.get(), level.random);
        if (village == null) return "No village within the configured incident range.";
        if (EmergencyBand.troubled(level, village)) return "That village is already in trouble.";
        VillageIncidents.requestAt(level, village, kind);
        return "Queued " + kind.name().toLowerCase(java.util.Locale.ROOT) + " at " + village.toShortString() + "; waiting for villagers to load.";
    }

    public static String cancel(MinecraftServer server, ServerPlayer target, String id) {
        return switch (id) {
            case "dragon", "dragon_moves", "inheritance" -> { boolean was = com.jayptucker.heroesevolved.endgame.EndBattle.active() || com.jayptucker.heroesevolved.endportal.Plunge.running(); com.jayptucker.heroesevolved.endportal.Plunge.clear(); com.jayptucker.heroesevolved.endgame.EndBattle.reset(server, false);
                yield was ? "Cancelled the End attempt; temporary scenery is restored and fighters keep their belongings." : "No End fight was running; its saved stage was cleared."; }
            case "wither" -> {com.jayptucker.heroesevolved.wither.WitherArena.reset(server,false);com.jayptucker.heroesevolved.story.claire.ClaireStory.breachShut(server);yield "Cancelled the Wither attempt and source breach; fighters return home and keep their belongings.";}
            case "eclipse" -> EclipseService.end(server) ? "Cancelled the Eclipse." : "No Eclipse is active.";
            case com.jayptucker.heroesevolved.events.WorldEventSettings.NEW_ECLIPSE -> EclipseService.end(server, EclipseSky.NEW) ? "Cancelled the new world's Eclipse." : "No Eclipse is over the new world.";
            case com.jayptucker.heroesevolved.reborn.RebornAdmin.ROW -> "Nothing to cancel: switch the story off, or put it back to its start.";
            case NEW_POWERS -> "Nothing to cancel: use Forget to begin again for one player.";
            case "eclipse_armour" -> target != null ? com.jayptucker.heroesevolved.helix.EclipseArmourCommands.drain(target)
                    : "Select an online player to drain their Eclipse armour.";
            case "meltdown" -> "Cancelled " + (VillageIncidents.cancel(Kind.MELTDOWN) + VillagerMeltdown.cancelAll()) + " meltdown(s) / queued starts.";
            case "gifts" -> "Cancelled " + (VillageIncidents.cancel(Kind.AWAKENING, Kind.RENEGADE, Kind.GUARDIAN) + Renegades.cancelAll())
                    + " siege(s) / queued awakenings; " + com.jayptucker.heroesevolved.village.CallAnswers.clear()
                    + " answering guardian(s) sent home. Existing guardians and hostile mobs remain.";
            case "blackout" -> "Called off the blackout: " + com.jayptucker.heroesevolved.events.Blackout.callOff(server)
                    + " of the dark's things unmade. The eclipse itself runs on.";
            case "overload" -> "Cancelled " + (VillageIncidents.cancel(Kind.OVERLOAD) + Overloads.cancelAll()) + " overload(s) / queued starts.";
            case "starfall" -> { Starfall.force(server, false); Meteors.cancelAll(); VillageIncidents.cancel(Kind.METEOR); yield "Cancelled Starfall and all falling / queued meteors."; }
            case "meteors" -> "Cancelled " + (VillageIncidents.cancel(Kind.METEOR) + Meteors.cancelAll()) + " meteor(s) / queued starts. The shower schedule is unchanged.";
            case "clouds" -> "Filled every hole in the clouds for " + com.jayptucker.heroesevolved.sky.CloudHoles.clear(server) + " player(s).";
            case "company" -> "Called off " + CompanyOps.callOffAll() + " Company operation(s), camps and recovery teams, and cleared queued operations.";
            case "capture" -> target != null ? com.jayptucker.heroesevolved.capture.CaptureCommands.releaseFor(target)
                    : com.jayptucker.heroesevolved.capture.CaptureCommands.releaseAll(server);
            case "travellers" -> com.jayptucker.heroesevolved.travel.Travellers.clearAll() + " party(ies) sent on their way.";
            case "mayor" -> com.jayptucker.heroesevolved.village.Mayors.closeThanks(server, target);
            case "objectives" -> {
                if (target != null) { com.jayptucker.heroesevolved.journal.Objectives.reset(target); yield "Forgot " + target.getName().getString() + "'s objectives."; }
                for (ServerPlayer p : server.getPlayerList().getPlayers()) com.jayptucker.heroesevolved.journal.Objectives.reset(p);
                yield "Forgot every online player's objectives.";
            }
            case "lives" -> {
                if (target != null) yield com.jayptucker.heroesevolved.asylum.Asylum.release(target, false)
                        ? "Let " + target.getName().getString() + " out of the Asylum as they were." : target.getName().getString() + " wasn't in the Asylum.";
                int let = 0;
                for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers()))
                    if (com.jayptucker.heroesevolved.asylum.Asylum.release(p, false)) let++;
                yield "Let " + let + " player(s) online out of the Asylum as they were.";
            }
            case "town" -> "Forgave " + com.jayptucker.heroesevolved.town.Police.standDown(server) + " player(s); every officer's gun is holstered.";
            case "population" -> "Turned back " + com.jayptucker.heroesevolved.village.Villages.worlds(server).stream()
                    .mapToInt(com.jayptucker.heroesevolved.village.Settlers::turnBack).sum()
                    + " on the road; they go home to the town they left.";
            case "foretold" -> "Forgot " + com.jayptucker.heroesevolved.foretold.Foretold.clear(server.overworld())
                    + " painting(s) still waiting; their canvases will never come true.";
            case "combo" -> target != null ? com.jayptucker.heroesevolved.combat.ComboCommands.stop(target)
                    : com.jayptucker.heroesevolved.combat.ComboCommands.stopAll();
            case "ultimate" -> target != null ? com.jayptucker.heroesevolved.combat.UltimateCommands.stop(target)
                    : "Stopped " + com.jayptucker.heroesevolved.combat.UltimateCommands.stopAll() + " Ultimate(s); held foes were let go.";
            case "raid" -> {
                var raid = target == null ? null : raidAt(target);
                if (raid == null) yield "No active raid within 64 blocks of the selected player.";
                raid.stop(); yield "Cancelled the village raid. Surviving raiders remain.";
            }
            case "entropy" -> com.jayptucker.heroesevolved.entropy.EntropyAdmin.reset(server);
            case "selves" -> com.jayptucker.heroesevolved.duplication.DuplicationAdmin.reset(server);
            case "mirage" -> com.jayptucker.heroesevolved.mirage.MirageAdmin.cancel(server);
            case "circuits" -> com.jayptucker.heroesevolved.electro.ElectroAdmin.reset();
            case "embers" -> com.jayptucker.heroesevolved.pyro.PyroAdmin.reset();
            case "stills" -> com.jayptucker.heroesevolved.cryo.CryoAdmin.reset();
            case "growths" -> com.jayptucker.heroesevolved.regeneration.RegenAdmin.reset(server);
            case "parts" -> com.jayptucker.heroesevolved.shapeshift.ShapeAdmin.reset(server);
            case "notes" -> com.jayptucker.heroesevolved.sonic.SonicAdmin.reset();
            case "wakes" -> com.jayptucker.heroesevolved.speed.SpeedAdmin.reset();
            case "thoughts" -> com.jayptucker.heroesevolved.telepathy.TelepathyAdmin.reset();
            case "machines" -> com.jayptucker.heroesevolved.assembly.AssemblyAdmin.reset();
            case "far_hands" -> com.jayptucker.heroesevolved.telekinesis.KineticAdmin.reset();
            case "mimic" -> com.jayptucker.heroesevolved.mimicry.MimicAdmin.reset();
            case "panes" -> com.jayptucker.heroesevolved.invisibility.ForceAdmin.reset();
            case "cores" -> com.jayptucker.heroesevolved.radiation.RadiationAdmin.reset();
            case "heights" -> com.jayptucker.heroesevolved.flight.FlightAdmin.reset();
            case "holes" -> com.jayptucker.heroesevolved.phasing.GeoAdmin.reset();
            case "tides" -> com.jayptucker.heroesevolved.hydro.HydroAdmin.reset(server);
            case "beats" -> com.jayptucker.heroesevolved.vibe.VibeAdmin.reset();
            case "sylarstalk" -> "Called off " + com.jayptucker.heroesevolved.story.sylar.SylarStalk.cancel(server) + "; everyone is home and nothing counted.";
            case "sylarultimatum" -> {
                String was = com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.describe();
                com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.cancel(server);
                yield "Called off the Ultimatum (" + was + "); the village is left as it was and nothing counted.";
            }
            case "sylardrain" -> {
                String was = com.jayptucker.heroesevolved.story.sylar.SylarDrain.cancel(server);
                yield was == null ? "He isn't draining anyone." : "Called off " + was + "; nothing was taken.";
            }
            case "sylarunbound" -> com.jayptucker.heroesevolved.story.sylar.UnboundAdmin.letGo();
            case "sylar" -> { CollectionArena.end(server, CollectionArena.Outcome.ABANDONED); yield "Closed the Collection; everyone returns home."; }
            case "prologue" -> {
                if (target == null || !PrologueService.isMember(target) && !PrologueService.isWaiting(target)) yield "That player is not in the Last Day.";
                PrologueService.skip(target); yield "Ended the Last Day for " + target.getName().getString() + "; waking in the bunker.";
            }
            case "vision" -> { TimeIntroService.cancelVision(server); yield "Cancelled the vision and pending gathers; viewers return home."; }
            case "wayback" -> com.jayptucker.heroesevolved.time.wayback.WayBack.cancel(server);
            case "peter" -> com.jayptucker.heroesevolved.story.companion.PeterHome.sendHome(server);
            case "claire" -> com.jayptucker.heroesevolved.story.claire.ClaireHome.sendHome(server);
            case "flare" -> com.jayptucker.heroesevolved.flare.SolarFlare.clear(server);
            case "meridian" -> com.jayptucker.heroesevolved.flare.FlareWatch.clear(server);
            case "turning" -> com.jayptucker.heroesevolved.turning.TurningCommands.reset(server);
            case "guynorman" -> com.jayptucker.heroesevolved.guynorman.GuyCommands.stop();
            case "shade" -> com.jayptucker.heroesevolved.shade.ShadeAdmin.cancel(server);
            case "hole" -> { com.jayptucker.heroesevolved.endgame.hole.BlackHole.reset(server); yield "Everyone held is let go and the black hole is closed (what it ate of the End stays gone)."; }
            case "builds" -> "Called off " + com.jayptucker.heroesevolved.builds.BuildFalls.cancel() + " build(s) still in the sky; they come later. Any that had struck is finished.";
            case "newworld" -> com.jayptucker.heroesevolved.newworld.Landfall.endAll();
            case com.jayptucker.heroesevolved.nights.NightsAdmin.ROW -> com.jayptucker.heroesevolved.nights.NightsAdmin.stop(server);
            case "dungeon" -> com.jayptucker.heroesevolved.dungeon.DungeonAdmin.sendOut(server);
            case "houses" -> com.jayptucker.heroesevolved.heavyweight.WholeHouse.putBack(server, null) + " home(s) are back where they stood.";
            case "garden" -> com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.cancel(server);
            case "timefields" -> target != null
                    ? com.jayptucker.heroesevolved.time.TimeFlow.end(target)
                            ? "Ended " + target.getName().getString() + "'s time fields; time runs on."
                            : target.getName().getString() + " holds no time field."
                    : "Ended the time fields of " + com.jayptucker.heroesevolved.time.TimeFlow.endAll(server) + " player(s)"
                            + blasts(com.jayptucker.heroesevolved.time.TimeBlasts.release()) + ".";
            case "otherself" -> target != null
                    ? com.jayptucker.heroesevolved.time.SecondSelf.stop(target)
                            ? "Folded " + target.getName().getString() + "'s other self back."
                            : target.getName().getString() + " is not split in two."
                    : "Folded back the other selves of " + com.jayptucker.heroesevolved.time.SecondSelf.stopAll() + " player(s).";
            case SETTINGS -> com.jayptucker.heroesevolved.time.TimeFieldSettings.defaults();
            case MOB_SCALING -> com.jayptucker.heroesevolved.combat.MobScalingSettings.defaults();
            case PORTAL -> com.jayptucker.heroesevolved.endportal.PortalPact.reset(server);
            case CUTSCENES -> com.jayptucker.heroesevolved.cutscene.CutsceneSettings.defaults();
            case SHOW -> target == null ? com.jayptucker.heroesevolved.cutscene.Cutscenes.stopAll() : com.jayptucker.heroesevolved.cutscene.Cutscenes.stop(target);
            case EVENTS_OLD, EVENTS_NEW -> com.jayptucker.heroesevolved.events.WorldEventSettings.defaults(id.equals(EVENTS_NEW));
            case REMATCH -> {
                if (target == null) yield "Select a player to forget their boss wins.";
                com.jayptucker.heroesevolved.combat.BossRematch.reset(target);
                yield "Forgot every boss " + target.getName().getString() + " has beaten: each one meets them as it was first met.";
            }
            case TOWNS -> "Nothing to cancel: folding towns together happens at once and can't be undone.";
            case DISCORD -> "Nothing to cancel: the link runs while the server does. Empty botToken in config/"
                    + com.jayptucker.heroesevolved.discord.DiscordSettings.FILE + " to switch it off.";
            default -> "Unknown event.";
        };
    }

    private static String blasts(int released) {
        return released == 0 ? "" : " and set off " + released + " blast(s) bent time was holding";
    }

    /** Vanilla lookup uses the selected village, even when the player stands just outside the raid boundary. */
    public static net.minecraft.world.entity.raid.Raid raidAt(ServerPlayer target) {
        var level = target.serverLevel();
        var raid = level.getRaidAt(target.blockPosition());
        if (raid == null) {
            var bell = com.jayptucker.heroesevolved.village.Villages.nearestBell(level, target.blockPosition(), 64).orElse(null);
            if (bell != null) raid = level.getRaidAt(bell);
        }
        return raid != null && raid.isActive() && !raid.isStopped() ? raid : null;
    }

    private static String startRaid(ServerPlayer target) {
        var level = target.serverLevel();
        var bell = com.jayptucker.heroesevolved.village.Villages.nearestBell(level, target.blockPosition(), 64).orElse(null);
        if (bell == null) return "No loaded village bell within 64 blocks.";
        if (raidAt(target) != null) return "That village is already being raided.";
        return level.getRaids().createOrExtendRaid(target, bell) != null ? "Started a village raid."
                : "Raid refused: Peaceful difficulty, raids disabled, or this is not a village.";
    }

    /** Vanilla exposes raids by id. Read its saved ids to include raids with no player standing nearby. */
    public static int cancelAllRaids(MinecraftServer server) {
        int count = 0;
        for (var level : server.getAllLevels()) {
            var raids = level.getRaids();
            var saved = raids.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()).getList("Raids", 10);
            for (int i = 0; i < saved.size(); i++) {
                var raid = raids.get(saved.getCompound(i).getInt("Id"));
                if (raid != null && !raid.isStopped()) { raid.stop(); count++; }
            }
            raids.setDirty();
        }
        return count;
    }

    public static List<String> diagnostics(MinecraftServer server, ServerPlayer target) {
        var level = target == null ? server.overworld() : target.serverLevel();
        return List.of("Server tick: " + server.getTickCount() + " | players: " + server.getPlayerList().getPlayerCount(),
                "Dimension: " + level.dimension().location(), "Game time: " + level.getGameTime() + " | day time: " + level.getDayTime(),
                "Queued village incidents: " + VillageIncidents.pending(),
                "Meltdowns: " + VillagerMeltdown.all().size() + " | overloads: " + Overloads.all().size(),
                "Sieges: " + Renegades.all().size() + " | turning: " + Renegades.turningCount() + " | meteors: " + Meteors.all().size(),
                "Company operations: " + CompanyOps.all().size() + " | travellers: " + com.jayptucker.heroesevolved.travel.Travellers.all().size()
                        + " | paintings waiting: " + com.jayptucker.heroesevolved.foretold.ForetoldCommands.waiting(server),
                "Radio: " + (EmergencyBand.onAir() ? "connected" : "subtitle fallback") + " | distress calls: " + EmergencyBand.calls(),
                "Last Day: " + PrologueService.phase() + " | Collection: " + (CollectionArena.open() ? "open" : "closed"),
                com.jayptucker.heroesevolved.item.Relics.describe(server),
                "Coats: " + com.jayptucker.heroesevolved.conjure.Imbue.count() + " | conjured armour: " + com.jayptucker.heroesevolved.conjure.ConjuredArmor.count()
                        + (target == null ? "" : " | " + com.jayptucker.heroesevolved.conjure.ConjureCommands.describe(target)));
    }
}
