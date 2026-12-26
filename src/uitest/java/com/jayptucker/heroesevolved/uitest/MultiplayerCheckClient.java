package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.gui.screen.GuideScreen;
import com.jayptucker.heroesevolved.gui.screen.PowersScreen;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The client half of the multiplayer check ({@code tools/multiplayer-check.init.gradle}, flag
 * {@code heroes.preview.multiplayer}): joins the dedicated server on {@code heroes.check.port}, opens the Powers and Guide
 * screens, photographs the powers the server fires around it, and waits for the server's
 * {@link MultiplayerCheckServer#DONE} kick. Any other way of leaving (a packet that fails to decode on either side, a
 * handler that throws, a timeout) fails the run with the reason the game showed.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MultiplayerCheckClient {
    private static final int JOIN_ATTEMPTS = 30;
    private static final int CHECK_TIMEOUT = 20 * 60 * 15;
    private static boolean timeWheeled;
    private static int clock, nextTry = 60, attempts, age, gone, shots;
    private static boolean joined, ended;
    private static String capture;

    private MultiplayerCheckClient() {
    }

    private static boolean on() {
        return Boolean.getBoolean("heroes.preview.multiplayer");
    }

    /** When the dialogue box first opened (-1 until it has). */
    private static int boxAt = -1;
    /** When the drain step's agent began to change back (the first morph seen), or -1. */
    private static int unmaskAt = -1;

    /** Turns the view to the nearest Sylar (the drain step's agent), eyes on his face. */
    private static void faceSylar(net.minecraft.client.Minecraft mc) {
        var near = mc.level.getEntitiesOfClass(com.jayptucker.heroesevolved.story.sylar.SylarEntity.class, mc.player.getBoundingBox().inflate(24));
        if (near.isEmpty()) return;
        var at = near.getFirst().getEyePosition().subtract(mc.player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(at.z, at.x)) - 90, pitch = (float) -Math.toDegrees(Math.atan2(at.y, at.horizontalDistance()));
        mc.player.setYRot(yaw); mc.player.yRotO = yaw; mc.player.setYHeadRot(yaw);
        mc.player.setXRot(pitch); mc.player.xRotO = pitch;
    }
    /** When the server's staged breach view first arrived (-1 until it has), and that view. */
    private static int breachAt = -1;
    /** Whether the server's Breach wheel (with Where You Fell) has arrived and been checked. */
    private static boolean wheelSeen;
    /** The mayor step (-PcheckOnly=mayor): the age the sash and the statue were first both seen here. */
    private static int mayorAt = -1;
    /** The objectives step (-PcheckOnly=objectives): when this client answered the server's objective, and saw its answer kept. */
    private static int objectivesAnswered = -1, objectivesAt = -1;
    /** The lives step (-PcheckOnly=lives): the ages the heads and then the Asylum, with Hiro, were first seen here. */
    private static int headsAt = -1, asylumAt = -1;
    private static com.jayptucker.heroesevolved.network.BreachViewPayload staged;
    /**
     * The story step (-PcheckOnly=story): the ages her call's last beat, her cage, her spool, her talk and her landing,
     * then the flare's storm, heat, night and arrival were first seen here (-1 until then), and whether its clearing
     * reached this client.
     */
    private static int callAt = -1, cageAt = -1, spoolAt = -1, talkAt = -1, homeAt = -1, stormAt = -1, heatAt = -1, nightAt = -1,
            arrivedAt = -1, filmShots;
    private static boolean filmSeen, filmOver;
    /** The sun struck: its photographs' ticks, through every beat (endgame/hole/DriftGeometry). */
    private static final int[] FILM_PHOTOS = {12, 40, 70, 100, 114, 130, 143, 158, 176, 192, 206};
    private static boolean flareCleared, cutSeen, drankSeen;
    private static int fovWas = -1;
    private static float heatMost;
    /**
     * The hole step (-PcheckOnly=hole): the ages Sylar first stood here after the change, the film from the hole began,
     * *To be Continued...* showed and it went again once the server let this player go (-1 until then), and the film's
     * photographs taken.
     */
    private static int sylarAt = -1, holeFilmAt = -1, fallAt = -1, strikeAt = -1, movedAt = -1, holeShots, eatAt = -1;
    /** His death's film here (client/hole/LastCutFilm): when it began, the beat photographed last, the inrush and the sweep. */
    private static int cutAt = -1, cutShot = -1, resistAt = -1, haltAt = -1, sweptAt = -1;
    private static boolean woundSeen;
    private static final int[] HOLE_FILM = {40, 114, 150, 200};
    /** Peter and Claire in the film (endgame/Reckoning): how many of their two photographs are taken, and whether both were here. */
    private static int companyShot;
    private static boolean companySeen;
    /** The dragon step (-PcheckOnly=dragon): the ages Riftwings and their spit were first seen here. */
    private static int wingsAt = -1, spitAt = -1;
    /**
     * The Snatch's carry as this client draws it: ticks carried, how far from the drawn talons at most, and the camera's
     * step each frame meanwhile (smooth motion moves every frame by about the same; a carry placed once a tick holds
     * still for several frames, then jumps).
     */
    private static int carriedTicks, carriedFrames, stillFrames;
    private static double carriedFar, frameTravel, frameMost;
    private static boolean carried;
    private static Vec3 lastCamera;
    private static boolean afterPhoto;

    /** The server's verdict, said as a message just before it ends the check (its kick's reason can be lost). */
    private static String doneWord;

    @SubscribeEvent
    public static void said(net.neoforged.neoforge.client.event.ClientChatReceivedEvent.System event) {
        if (!on()) return;
        String text = event.getMessage().getString();
        if (text.contains(MultiplayerCheckServer.DONE)) doneWord = text;
        if ("chapter".equals(System.getProperty("heroes.check.only", ""))) com.jayptucker.heroesevolved.reborn.ChapterCheckClient.words(event.getMessage());
    }

    // (After everybody else's tick: what it looks at is what is drawn. A film puts its people where it has them in a tick of its own.)
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void tick(ClientTickEvent.Post event) {
        if (!on() || ended) return;
        Minecraft mc = Minecraft.getInstance();
        clock++;
        if (mc.getOverlay() != null) return;
        if (Boolean.getBoolean("heroes.check.mismatch")) {
            mismatch(mc);
            return;
        }
        if (!joined) {
            if (mc.player != null && mc.getConnection() != null) {
                joined = true;
                PreviewQuiet.report("MULTIPLAYER_CHECK joined the dedicated server");
                mc.options.pauseOnLostFocus = false;
                return;
            }
            if (mc.screen instanceof DisconnectedScreen screen) {
                String why = reason(screen);
                if (attempts >= JOIN_ATTEMPTS) {
                    end("MULTIPLAYER_CHECK FAIL could not join the server: " + why);
                    return;
                }
                System.out.println("MULTIPLAYER_CHECK join attempt " + attempts + " refused: " + why);
                mc.setScreen(new TitleScreen());
                nextTry = clock + 100;
            } else if (!(mc.screen instanceof ConnectScreen) && mc.level == null && clock >= nextTry) {
                // From the title screen, or the first-launch accessibility screen a fresh game folder opens with.
                attempts++;
                mc.options.onboardAccessibility = false;
                String address = "127.0.0.1:" + Integer.getInteger("heroes.check.port", 25599);
                ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address),
                        new ServerData("Heroes Evolved check", address, ServerData.Type.OTHER), false, null);
                nextTry = clock + 600;
            }
            return;
        }
        if (mc.player == null || mc.getConnection() == null) {
            if (mc.screen instanceof DisconnectedScreen screen) {
                String why = reason(screen);
                if (!why.contains(MultiplayerCheckServer.DONE) && doneWord != null) why = doneWord;
                if (!why.contains(MultiplayerCheckServer.DONE)) {
                    end("MULTIPLAYER_CHECK FAIL the client was disconnected: " + why);
                } else if (why.contains("failures=0")) {
                    // Only a run that includes the breach step (all of it, or -PcheckOnly=breach) owes this client a breach view.
                    String only = System.getProperty("heroes.check.only", "");
                    if (breachAt < 0 && (only.isEmpty() || only.equals("breach"))) PreviewQuiet.report("MULTIPLAYER_CHECK breach FAIL no breach view reached this client");
                    if (!wheelSeen && (only.isEmpty() || only.equals("breach"))) PreviewQuiet.report("MULTIPLAYER_CHECK wheel FAIL no Breach wheel reached this client");
                    if (objectivesAt < 0 && only.equals("objectives")) PreviewQuiet.report("MULTIPLAYER_CHECK objectives FAIL this client never saw its claim kept");
                    if (mayorAt < 0 && only.equals("mayor")) PreviewQuiet.report("MULTIPLAYER_CHECK mayor FAIL no mayor's sash and statue reached this client");
                    if (headsAt < 0 && only.equals("lives")) PreviewQuiet.report("MULTIPLAYER_CHECK lives FAIL no lives reached this client");
                    if (asylumAt < 0 && only.equals("lives")) PreviewQuiet.report("MULTIPLAYER_CHECK asylum FAIL this client never stood in the Asylum with Hiro");
                    if (only.equals("dragon")) dragonVerdict();
                    if (only.equals("story")) storyVerdict();
                    if (only.equals("titles")) titleVerdict();
                    if (only.equals("hole")) holeVerdict();
                    if (only.equals("reborn")) rebornVerdict();
                    if (only.equals("crowd")) com.jayptucker.heroesevolved.endgame.CrowdCheckClient.verdict();
                    if (only.equals("heads")) com.jayptucker.heroesevolved.reborn.HeadsCheck.verdict();
                    if (only.equals("chapter")) com.jayptucker.heroesevolved.reborn.ChapterCheckClient.verdict();
                    if (only.equals("builds")) for (int i = 0; i < 3; i++) PreviewQuiet.check("MULTIPLAYER_CHECK builds", buildsSeen[i],
                            new String[]{"the marked box", "both builds adrift", "one coming down"}[i] + " reached this client");
                    if (only.equals("newpowers") && reserves.size() < (System.getProperty("heroes.check.power") == null ? 2 : 1)) PreviewQuiet.report("MULTIPLAYER_CHECK newpowers FAIL this client only heard of " + reserves);
                    // Hiro's sword: every cut left hanging came here, and was told to land.
                    if (only.equals("newpowers") && System.getProperty("heroes.check.power", "time_manipulation").equals("time_manipulation"))
                        PreviewQuiet.check("MULTIPLAYER_CHECK newpowers", landed.size() >= 3, cuts.size() + " hanging cuts reached this client, " + landed.size() + " of them landed");
                    // Overgrowth's garden: every sort of plant its moves put in the ground has to have arrived here whole.
                    if (only.equals("newpowers") && System.getProperty("heroes.check.power", "overgrowth").equals("overgrowth")) {
                        System.out.println("MULTIPLAYER_CHECK newpowers saw plants " + plants);
                        if (plants.size() < 5) PreviewQuiet.report("MULTIPLAYER_CHECK newpowers FAIL this client only saw plants " + plants);
                    }
                    // A Duplicator's others: told of in hearts, and standing there to be seen.
                    if (only.equals("newpowers") && System.getProperty("heroes.check.power", "duplication").equals("duplication"))
                        PreviewQuiet.check("MULTIPLAYER_CHECK newpowers", told >= 4 && bodies >= 3, "this client was told of " + told + " of itself and saw " + bodies + " others");
                    // Mirage's lies: nothing in the world but these, and each client is told them for itself.
                    if (only.equals("newpowers") && System.getProperty("heroes.check.power", "mirage").equals("mirage")) {
                        System.out.println("MULTIPLAYER_CHECK newpowers was told lies " + lies);
                        PreviewQuiet.check("MULTIPLAYER_CHECK newpowers", lies.size() >= 6, "this client was told lies of " + lies.size() + " shapes: " + lies);
                    }
                    end("MULTIPLAYER_CHECK PASS the server finished its check with this client and reported no failures");
                } else {
                    if (System.getProperty("heroes.check.only", "").equals("dragon")) dragonVerdict();
                    if (System.getProperty("heroes.check.only", "").equals("story")) storyVerdict();
                    if (System.getProperty("heroes.check.only", "").equals("titles")) titleVerdict();
                    if (System.getProperty("heroes.check.only", "").equals("hole")) holeVerdict();
                    if (System.getProperty("heroes.check.only", "").equals("reborn")) rebornVerdict();
                    end("MULTIPLAYER_CHECK FAIL the server reported problems (" + why + "); see its multiplayer-check-server.txt");
                }
            } else if (++gone > 400) {
                end("MULTIPLAYER_CHECK FAIL the client left the server without a reason on screen");
            }
            return;
        }
        age++;
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        switch (age) {
            case 100 -> capture = "multiplayer-joined.png";
            case 120 -> mc.setScreen(new PowersScreen());
            case 150 -> capture = "multiplayer-powers-screen.png";
            case 160 -> mc.setScreen(new GuideScreen(null));
            case 190 -> capture = "multiplayer-guide-screen.png";
            // The Team page asks the server for its state (TeamActionPayload) and draws the answer (TeamStatePayload).
            case 195 -> mc.setScreen(new com.jayptucker.heroesevolved.gui.screen.TeamScreen(null));
            case 198 -> capture = "multiplayer-team-screen.png";
            case 200 -> mc.setScreen(null);
            default -> {
                if (age > 200 && age % 300 == 0) capture = "multiplayer-" + String.format("%02d", ++shots) + ".png";
            }
        }
        // The server's staged Vibe breach: once its view arrives, photograph it and check its grass came out green
        // (coloured by the server, which has no colour maps, it was black). It is told from the drill's own breach,
        // which opened a minute earlier onto bare ground, by the short grass the server planted at its far end.
        if (!wheelSeen && mc.screen instanceof com.jayptucker.heroesevolved.gui.screen.FrequencyWheelScreen wheel) {
            wheelSeen = true;
            var list = wheel.list();
            boolean fell = list.wayBack() && list.entries().stream()
                    .anyMatch(e -> e.slot() == com.jayptucker.heroesevolved.network.FrequencyListPayload.DEATH);
            // The new powers' drill opens it with no place saved: only shut it there, or it holds the client's keys.
            if (!"newpowers".equals(System.getProperty("heroes.check.only", ""))) PreviewQuiet.check("MULTIPLAYER_CHECK wheel", fell && list.entries().size() >= 2,
                    "the Breach wheel arrived over the network with " + list.entries().size() + " places, Where You Fell "
                            + (fell ? "among them" : "missing") + ", pick " + list.selected() + ", note '" + list.deathNote() + "'");
            mc.setScreen(null);
        }
        if (age > 200 && breachAt < 0 && age % 5 == 0 && (staged = stagedView()) != null) breachAt = age;
        if (breachAt >= 0 && age == breachAt + 50) {
            // A menu the drill left open (Telepathy's suggestions) covered the first photograph.
            if (mc.screen != null) mc.setScreen(null);
            Vec3 to = staged.center().subtract(mc.player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            mc.player.setYRot(yaw);
            mc.player.yRotO = yaw;
            mc.player.setXRot(8);
            mc.player.xRotO = 8;
        }
        if (breachAt >= 0 && age == breachAt + 60) {
            capture = "multiplayer-breach.png";
            int grass = com.jayptucker.heroesevolved.client.effects.BreachViewClient.grassShown();
            int red = grass >> 16 & 255, green = grass >> 8 & 255, blue = grass & 255;
            // Colour-map colours carry a full alpha byte, so the int is negative: compare the channels only.
            PreviewQuiet.check("MULTIPLAYER_CHECK breach", green > 80 && green >= red && green >= blue,
                    "the far side's grass is drawn #" + String.format("%06X", grass & 0xFFFFFF));
            viewFacts();
        }
        // Space-Time's wheel (-PcheckOnly=time): once the stamina flags say Slowest of three is held, turn the wheel up once
        // through the game's own scroll handler; the server checks it came back as Slower.
        if ("time".equals(System.getProperty("heroes.check.only", "")) && !timeWheeled && mc.screen == null && mc.player != null
                && com.jayptucker.heroesevolved.network.ClientStamina.timeSpeed() == 2 && com.jayptucker.heroesevolved.network.ClientStamina.timeSpeeds() == 3) {
            timeWheeled = true;
            System.out.println("MULTIPLAYER_CHECK time: the client sees speed " + com.jayptucker.heroesevolved.network.ClientStamina.timeSpeed() + " of " + com.jayptucker.heroesevolved.network.ClientStamina.timeSpeeds() + " and turns the wheel");
            try {
                var scroll = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onScroll", long.class, double.class, double.class);
                scroll.setAccessible(true);
                // Shift + wheel is slowed time's speed (a plain scroll is the hotbar's).
                mc.options.keyShift.setDown(true);
                try { scroll.invoke(mc.mouseHandler, mc.getWindow().getWindow(), 0D, 1D); }
                finally { mc.options.keyShift.setDown(false); }
            } catch (ReflectiveOperationException e) { end("MULTIPLAYER_CHECK FAIL could not turn the wheel: " + e); }
        }
        // Lives and the Asylum (-PcheckOnly=lives): the heads' packet, then the Asylum's dimension with Hiro in it.
        if ("lives".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) {
            if (headsAt < 0 && com.jayptucker.heroesevolved.client.ClientBossLives.fighting() && com.jayptucker.heroesevolved.client.ClientBossLives.lost() == 2) {
                headsAt = age;
                mc.options.hideGui = false;
                PreviewQuiet.report("MULTIPLAYER_CHECK lives PASS two of three Wither lives lost reached this client");
                capture = "multiplayer-lives.png";
            }
            if (asylumAt < 0 && mc.level.dimension() == com.jayptucker.heroesevolved.asylum.Asylum.DIMENSION) {
                for (var e : mc.level.entitiesForRendering())
                    if (e instanceof com.jayptucker.heroesevolved.story.actor.CivilianEntity && e.getName().getString().contains("Hiro")) {
                        asylumAt = age;
                        PreviewQuiet.report("MULTIPLAYER_CHECK asylum PASS this client stood in the Asylum with Hiro");
                        break;
                    }
            }
            // Once the terrain has loaded and Hiro has begun.
            if (asylumAt >= 0 && age == asylumAt + 60) capture = "multiplayer-asylum.png";
        }
        // The Journal's objectives (-PcheckOnly=objectives): one arrives done, this client claims it and tracks another.
        if ("objectives".equals(System.getProperty("heroes.check.only", "")) && objectivesAt < 0 && mc.level != null
                && com.jayptucker.heroesevolved.client.ClientObjectives.known()) {
            var combo = com.jayptucker.heroesevolved.journal.Objectives.find(com.jayptucker.heroesevolved.journal.Objectives.COMBO);
            int state = com.jayptucker.heroesevolved.client.ClientObjectives.state(combo);
            if (state == 1 && objectivesAnswered < 0) {
                objectivesAnswered = age;
                mc.options.hideGui = false; // the toast and the tracker are HUD
                PreviewQuiet.report("MULTIPLAYER_CHECK objectives PASS a done objective reached this client");
            }
            // Once its toast has slid in.
            if (objectivesAnswered >= 0 && age == objectivesAnswered + 15) capture = "multiplayer-objective-toast.png";
            if (objectivesAnswered >= 0 && age == objectivesAnswered + 40) {
                com.jayptucker.heroesevolved.network.ObjectiveActionPayload.send(combo.id(), true);
                com.jayptucker.heroesevolved.network.ObjectiveActionPayload.send("team", false);
            }
            if (state == 2 && "team".equals(com.jayptucker.heroesevolved.client.ClientObjectives.tracked())) {
                objectivesAt = age;
                PreviewQuiet.report("MULTIPLAYER_CHECK objectives PASS the claim and the new track came back from the server");
                capture = "multiplayer-objective-tracker.png";
            }
        }
        // A mayor and a statue (-PcheckOnly=mayor): the sash's payload and the statue's synced likeness came through.
        if ("mayor".equals(System.getProperty("heroes.check.only", "")) && mayorAt < 0 && mc.level != null) {
            boolean sash = false;
            com.jayptucker.heroesevolved.village.HeroStatue statue = null;
            for (var e : mc.level.entitiesForRendering()) {
                if (com.jayptucker.heroesevolved.client.ClientMayors.is(e)) sash = true;
                if (e instanceof com.jayptucker.heroesevolved.village.HeroStatue s) statue = s;
            }
            if (sash && statue != null && !statue.heroName().isEmpty()) {
                mayorAt = age;
                PreviewQuiet.report("MULTIPLAYER_CHECK mayor PASS the sash and " + statue.getName().getString() + " reached this client");
                capture = "multiplayer-mayor.png";
            }
        }
        // Aurora and Sunborn (-PcheckOnly=newpowers): their Lodes and Daylight reach this client, and it asks for its own ride.
        if ("newpowers".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) newPowers(mc);
        if ("builds".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) builds(mc);
        if ("dragon".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) dragon(mc);
        if ("story".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) story(mc);
        if ("titles".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) titles(mc);
        if ("hole".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) hole(mc);
        String crowd = com.jayptucker.heroesevolved.endgame.CrowdCheckClient.tick(mc);
        if (crowd != null) capture = crowd;
        if ("reborn".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) {
            String photograph = com.jayptucker.heroesevolved.reborn.RebornCheck.seen();
            if (photograph != null) capture = photograph;
        }
        // What each of two players sees of the other in a film (-PcheckOnly=heads).
        if ("heads".equals(System.getProperty("heroes.check.only", "")) && mc.level != null) {
            String photograph = com.jayptucker.heroesevolved.reborn.HeadsCheck.watch(mc, companion());
            if (photograph != null) capture = photograph;
        }
        // The whole of Chapter One (-PcheckOnly=chapter): its boxes are read and answered, and its beats photographed.
        if ("chapter".equals(System.getProperty("heroes.check.only", "")) && mc.level != null && age > 200) {
            String photograph = com.jayptucker.heroesevolved.reborn.ChapterCheckClient.tick(mc, companion());
            if (photograph != null) capture = photograph;
        }
        // Sylar's "too fast" (-PcheckOnly=drain): the server clicks through his talk itself; photograph the held view with
        // his box up, then the drain once it has gone.
        if ("drain".equals(System.getProperty("heroes.check.only", ""))) {
            if (boxAt < 0 && age > 200 && com.jayptucker.heroesevolved.gui.screen.DialogueScreen.open()) boxAt = age;
            // Face the agent until his hand comes up (the held view then turns them to him by itself).
            if (boxAt >= 0 && unmaskAt < 0) faceSylar(mc);
            if (boxAt >= 0 && age == boxAt + 14) capture = "multiplayer-drain-agent.png";
            // His face coming apart: the plates mid-change, on him.
            if (boxAt >= 0 && unmaskAt < 0 && com.jayptucker.heroesevolved.client.MorphClient.transitions().iterator().hasNext()) unmaskAt = age;
            if (unmaskAt >= 0 && age == unmaskAt + 8) capture = "multiplayer-drain-unmask.png";
            if (unmaskAt >= 0 && age == unmaskAt + 70) capture = "multiplayer-drain-talk.png";
            if (unmaskAt >= 0 && age == unmaskAt + 150) capture = "multiplayer-drain.png";
            // And from behind them, the rings coming apart and the teeth flying to his hand.
            if (unmaskAt >= 0 && age == unmaskAt + 152) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            if (unmaskAt >= 0 && age == unmaskAt + 168) capture = "multiplayer-drain-behind.png";
            if (unmaskAt >= 0 && age == unmaskAt + 172) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        }
        // The lives step's Asylum: Hiro's greeting is one person's talk, not the group conversation; read it through.
        else if ("lives".equals(System.getProperty("heroes.check.only", "")) && com.jayptucker.heroesevolved.gui.screen.DialogueScreen.open()) {
            if (age % 8 == 0) com.jayptucker.heroesevolved.gui.screen.DialogueScreen.press();
        }
        // The server's conversation: photograph the box once, then press through it as a player would. Not in the story
        // step: Claire's talk is one player's, photographed by story() and ended by the server.
        else if (!"story".equals(System.getProperty("heroes.check.only", "")) && !"hole".equals(System.getProperty("heroes.check.only", "")) && !"heads".equals(System.getProperty("heroes.check.only", ""))
                && !"chapter".equals(System.getProperty("heroes.check.only", "")) && age > 200
                && com.jayptucker.heroesevolved.gui.screen.DialogueScreen.open()) {
            if (boxAt < 0) boxAt = age;
            if (age == boxAt + 50) capture = "multiplayer-dialogue.png";
            // A group conversation: hand the lead to the stand-in once (the server hands it back), then press on.
            else if (age == boxAt + 52 && !com.jayptucker.heroesevolved.gui.screen.DialogueScreen.handOverFirst())
                end("MULTIPLAYER_CHECK FAIL the dialogue box had nobody to hand the lead to");
            else if (age > boxAt + 54 && age % 8 == 0) com.jayptucker.heroesevolved.gui.screen.DialogueScreen.press();
        }
        if (age > CHECK_TIMEOUT * ("chapter".equals(System.getProperty("heroes.check.only", "")) ? 6 : 1)) end("MULTIPLAYER_CHECK FAIL the server never finished the check");
    }

    /** When the refusal screen first showed (-1 until it has). */
    private static int refusedAt = -1;

    /**
     * The mismatch check ({@code -PcheckMismatch=true}): this client's Heroes Evolved differs from the server's, so the
     * join must be refused with a screen that names Heroes Evolved and says what to do. Photographs it
     * ({@code mismatch-refused.png}) and prints every line it shows. Reads NeoForge's table by reflection, so the same
     * file runs in a build from before the plain message existed.
     */
    private static void mismatch(Minecraft mc) {
        if (mc.player != null) {
            end("MULTIPLAYER_CHECK FAIL joined a server whose Heroes Evolved differs");
            return;
        }
        net.minecraft.client.gui.screens.Screen screen = mc.screen;
        boolean refused = screen instanceof DisconnectedScreen
                || screen instanceof net.neoforged.neoforge.client.gui.ModMismatchDisconnectedScreen;
        if (refused) {
            if (refusedAt < 0) refusedAt = clock;
            if (clock == refusedAt + 20) capture = "mismatch-refused.png";
            if (clock == refusedAt + 30) {
                String text = shown(screen);
                System.out.println("MULTIPLAYER_CHECK refusal screen " + screen.getClass().getSimpleName() + ": " + text);
                boolean plain = text.contains("Heroes Evolved") && (text.contains("up-to-date") || text.contains("doesn't run"));
                end(plain ? "MULTIPLAYER_CHECK PASS the join was refused with Heroes Evolved's message: " + text
                        : "MULTIPLAYER_CHECK FAIL the refusal doesn't explain the Heroes Evolved mismatch: " + text);
            }
            return;
        }
        if (!(screen instanceof ConnectScreen) && mc.level == null && clock >= nextTry) {
            if (++attempts > JOIN_ATTEMPTS) {
                end("MULTIPLAYER_CHECK FAIL never reached the server");
                return;
            }
            mc.options.onboardAccessibility = false;
            String address = "127.0.0.1:" + Integer.getInteger("heroes.check.port", 25599);
            ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address),
                    new ServerData("Heroes Evolved check", address, ServerData.Type.OTHER), false, null);
            nextTry = clock + 600;
        }
    }

    /** Everything a refusal screen says: its title, its reason, and NeoForge's channel table when it is one. */
    private static String shown(net.minecraft.client.gui.screens.Screen screen) {
        if (screen instanceof DisconnectedScreen disconnected) return reason(disconnected);
        StringBuilder text = new StringBuilder(screen.getTitle().getString());
        try {
            Field rows = screen.getClass().getDeclaredField("mismatchedChannelData");
            rows.setAccessible(true);
            java.util.Map<?, ?> table = (java.util.Map<?, ?>) rows.get(screen);
            text.append(" (").append(table.size()).append(" rows)");
            table.entrySet().stream().limit(4).forEach(row -> text.append(" | ").append(row.getKey()).append(": ")
                    .append(((Component) row.getValue()).getString()));
        } catch (ReflectiveOperationException | RuntimeException e) {
            text.append(" (table unreadable: ").append(e).append(")");
        }
        return text.toString();
    }

    private static final java.util.Set<String> reserves = new java.util.TreeSet<>(), plants = new java.util.TreeSet<>(), lies = new java.util.TreeSet<>();
    /** The most of themselves a Duplicator's client was told of, and the most others of them it had in its world. */
    private static int told, bodies;
    /** Hiro's sword's cuts this client was told of, and those it was told had landed. */
    private static final java.util.Set<Integer> cuts = new java.util.HashSet<>(), landed = new java.util.HashSet<>();
    private static String ride;
    private static int rideAge;

    @SubscribeEvent public static void rideAsked(net.neoforged.neoforge.client.event.ClientChatReceivedEvent.System event) {
        String said = event.getMessage().getString();
        if (said.startsWith(MultiplayerCheckServer.RIDE)) { ride = said.substring(MultiplayerCheckServer.RIDE.length()); rideAge = 0; }
    }

    private static void newPowers(net.minecraft.client.Minecraft mc) {
        var held = mc.player == null ? null : com.jayptucker.heroesevolved.client.ClientReserves.get(mc.player.getId());
        if (held != null && held.capacity > 1 && reserves.add(held.power))
            System.out.println("MULTIPLAYER_CHECK newpowers heard of " + held.power + ": " + held.amount + " of " + held.capacity);
        for (var plant : com.jayptucker.heroesevolved.client.ClientPlants.all()) plants.add(plant.kind().name());
        for (var lie : com.jayptucker.heroesevolved.client.ClientLies.all()) lies.add(lie.shape.name());
        if (mc.player != null) {
            told = Math.max(told, com.jayptucker.heroesevolved.client.DuplicationClient.count());
            int now = com.jayptucker.heroesevolved.client.DuplicationClient.bodies(mc.player.getId()).size();
            if (now > bodies) { bodies = now; if (now == 3) capture = "multiplayer-duplication.png"; }
        }
        for (var cut : com.jayptucker.heroesevolved.client.ClientCuts.all()) { cuts.add(cut.id); if (cut.landed >= 0) landed.add(cut.id); }
        if (ride == null) return;
        rideAge++;
        // Space-Time has no ride: up the stopped rain on foot, for longer than a server lets anybody float.
        if (ride.equals("time_manipulation")) {
            if (rideAge > 5 && mc.player != null) { mc.player.setXRot(-75); mc.options.keyUp.setDown(true); }
            if (rideAge == 90) capture = "multiplayer-rain.png";
            if (rideAge == 150) { mc.options.keyUp.setDown(false); ride = null; }
            return;
        }
        if (rideAge == 5) net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                com.jayptucker.heroesevolved.network.SoarPayload.of(com.jayptucker.heroesevolved.network.SoarPayload.TOGGLE));
        if (rideAge == 10) mc.options.keyUp.setDown(true);
        if (rideAge == 60) capture = "multiplayer-ride-" + ride + ".png";
        if (rideAge == 95) {
            mc.options.keyUp.setDown(false);
            if (ride.equals("vibe")) PreviewQuiet.check("MULTIPLAYER_CHECK newpowers", com.jayptucker.heroesevolved.client.BreachWalkClient.walks() > 0,
                    "this client walked itself through " + com.jayptucker.heroesevolved.client.BreachWalkClient.walks() + " breach(es)");
            ride = null;
        }
    }

    /** The breach views this client holds (private to {@code BreachViewClient}: read for the check only). */
    private static java.util.Collection<?> views() throws ReflectiveOperationException {
        Field views = com.jayptucker.heroesevolved.client.effects.BreachViewClient.class.getDeclaredField("VIEWS");
        views.setAccessible(true);
        return List.copyOf(((java.util.Map<?, ?>) views.get(null)).values());
    }

    private static com.jayptucker.heroesevolved.network.BreachViewPayload info(Object view) throws ReflectiveOperationException {
        Field info = view.getClass().getDeclaredField("info");
        info.setAccessible(true);
        return (com.jayptucker.heroesevolved.network.BreachViewPayload) info.get(view);
    }

    /** The view built and showing short grass on its far side, as only the server's staged breach does. */
    private static com.jayptucker.heroesevolved.network.BreachViewPayload stagedView() {
        try {
            int grass = net.minecraft.world.level.block.Block.getId(net.minecraft.world.level.block.Blocks.SHORT_GRASS.defaultBlockState());
            for (Object view : views()) {
                Field front = view.getClass().getDeclaredField("front");
                front.setAccessible(true);
                var payload = info(view);
                if (front.get(view) == null || payload.snapshot() == null) continue;
                for (int state : payload.snapshot().states()) if (state == grass) return payload;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.out.println("MULTIPLAYER_CHECK breach views unreadable: " + e);
        }
        return null;
    }

    /** What this client holds of each breach view: the snapshot's short grass, and the chunk layers each built half has. */
    private static void viewFacts() {
        try {
            int grass = net.minecraft.world.level.block.Block.getId(net.minecraft.world.level.block.Blocks.SHORT_GRASS.defaultBlockState());
            for (Object view : views()) {
                Field front = view.getClass().getDeclaredField("front"), back = view.getClass().getDeclaredField("back");
                front.setAccessible(true);
                back.setAccessible(true);
                var payload = info(view);
                int found = 0;
                if (payload.snapshot() != null) for (int state : payload.snapshot().states()) if (state == grass) found++;
                System.out.println("MULTIPLAYER_CHECK breach view " + payload.id() + " at " + payload.center() + " facing "
                        + payload.normal() + ": snapshot short grass " + found + " (id " + grass + "), front " + layers(front.get(view))
                        + ", back " + layers(back.get(view)));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.out.println("MULTIPLAYER_CHECK breach view facts unreadable: " + e);
        }
    }

    private static String layers(Object half) throws ReflectiveOperationException {
        if (half == null) return "none";
        var layers = half.getClass().getDeclaredMethod("layers");
        layers.setAccessible(true);
        return ((java.util.Map<?, ?>) layers.invoke(half)).keySet().stream()
                .map(type -> type.toString().replaceAll(":.*", "").replace("RenderType[", "")).sorted().toList().toString();
    }

    /** The reason a disconnected screen shows, read from whichever field holds it in this version. */
    private static String reason(DisconnectedScreen screen) {
        StringBuilder text = new StringBuilder(screen.getTitle().getString());
        for (Field field : DisconnectedScreen.class.getDeclaredFields()) {
            try {
                field.setAccessible(true);
                Object value = field.get(screen);
                if (value instanceof DisconnectionDetails details) text.append(": ").append(details.reason().getString());
                else if (value instanceof Component component) text.append(" / ").append(component.getString());
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return text.toString();
    }

    /** The box being marked, two builds adrift and one coming down (-PcheckOnly=builds). */
    private static final boolean[] buildsSeen = new boolean[3];

    private static void builds(Minecraft mc) {
        var box = com.jayptucker.heroesevolved.client.BuildBoxClient.shown();
        boolean[] now = {box != null && box.a() != null && box.b() != null, com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt.adrift() == 2
                && com.jayptucker.heroesevolved.client.hole.DriftFilm.t(0) > 40, com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt.falling() == 1};
        for (int i = 0; i < 3; i++) if (now[i] && !buildsSeen[i]) {
            buildsSeen[i] = true;
            capture = "multiplayer-builds-" + (i + 1) + ".png";
        }
    }

    /** The dragon step, each tick: the brood and its spit arriving, and whether the talons carry this player now. */
    private static void dragon(Minecraft mc) {
        net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon = null;
        com.jayptucker.heroesevolved.endgame.Riftwing wing = null;
        boolean spit = false;
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon d) dragon = d;
            if (e instanceof com.jayptucker.heroesevolved.endgame.Riftwing w && wing == null) wing = w;
            if (e.getType() == com.jayptucker.heroesevolved.registry.ModEntities.RIFT_GLOB.get()) spit = true;
        }
        if (wingsAt < 0 && wing != null) {
            wingsAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK riftwings PASS the brood reached this client");
        }
        if (wingsAt >= 0 && age == wingsAt + 30 && wing != null) {
            Vec3 to = wing.position().subtract(mc.player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
            mc.player.setYRot(yaw); mc.player.yRotO = yaw; mc.player.setXRot(pitch); mc.player.xRotO = pitch;
        }
        if (wingsAt >= 0 && age == wingsAt + 32) capture = "multiplayer-riftwings.png";
        if (spitAt < 0 && spit) {
            spitAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK riftwing-spit PASS a Riftwing's spit reached this client");
        }
        // Carried: on the seat in the Dragon's talons.
        carried = dragon != null && mc.player.getVehicle() instanceof com.jayptucker.heroesevolved.entity.CarryAnchorEntity seat
                && seat.hold() == com.jayptucker.heroesevolved.entity.CarryGeometry.Hold.TALONS;
        if (carried) {
            double off = mc.player.position().distanceTo(dragon.position().add(0, -com.jayptucker.heroesevolved.endgame.SealGeometry.SNATCH_HANG, 0));
            carriedTicks++;
            carriedFar = Math.max(carriedFar, off);
            if (carriedTicks == 8) capture = "multiplayer-snatch.png";
        }
        if (!carried) lastCamera = null;
    }

    /** Turns this client's view to look at {@code at} from its eyes. */
    private static void face(Minecraft mc, Vec3 at) {
        Vec3 to = at.subtract(mc.player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        look(mc, yaw, pitch);
    }

    private static void look(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw); mc.player.yRotO = yaw; mc.player.setYHeadRot(yaw);
        mc.player.setXRot(pitch); mc.player.xRotO = pitch;
    }

    /** Her call's beats arrive in chat: the last one (the breach) marks when to photograph the chat. */
    @SubscribeEvent
    public static void chat(net.neoforged.neoforge.client.event.ClientChatReceivedEvent event) {
        if (!on() || !"story".equals(System.getProperty("heroes.check.only", "")) || callAt >= 0) return;
        String text = event.getMessage().getString();
        if (text.contains("tears open")) callAt = age;
    }

    /** When her words first came up in the dialogue box over the HUD (no character speaks in chat), or -1. */
    private static int callBoxAt = -1;

    /** The story step, each tick: her call, her cage and spool, her talk, her landing, then the flare's stages. */
    private static void story(Minecraft mc) {
        // Her words in the box, said in passing: drawn over the HUD, no screen, the player free to move.
        if (callBoxAt < 0 && com.jayptucker.heroesevolved.gui.screen.DialogueScreen.passingUp() && mc.screen == null) {
            callBoxAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK claire-call-box PASS her call reached this client in the dialogue box over the HUD: "
                    + com.jayptucker.heroesevolved.gui.screen.DialogueScreen.showing());
        }
        if (callBoxAt >= 0 && age == callBoxAt + 30) capture = "multiplayer-claire-call-box.png";
        if (callAt >= 0 && age == callAt + 20) mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
        if (callAt >= 0 && age == callAt + 24) capture = "multiplayer-claire-call.png";
        if (callAt >= 0 && age == callAt + 30 && mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen) mc.setScreen(null);
        com.jayptucker.heroesevolved.wither.RiftWitherEntity boss = null;
        com.jayptucker.heroesevolved.story.companion.CompanionEntity claire = null;
        net.minecraft.world.entity.Entity spool = null;
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof com.jayptucker.heroesevolved.wither.RiftWitherEntity w) boss = w;
            if (e instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c && c.role() == com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role.CLAIRE) claire = c;
            if (e.getType() == com.jayptucker.heroesevolved.registry.ModEntities.CLAIRE_SPOOL.get()) spool = e;
        }
        if (cageAt < 0 && boss != null && boss.holdsClaire()) {
            cageAt = age;
            if (callBoxAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK claire-call-box FAIL her cage came, but her words never came up in the dialogue box");
            PreviewQuiet.report("MULTIPLAYER_CHECK claire-cage PASS the Wither's fight reached this client with Claire caged in it (her life "
                    + String.format(java.util.Locale.ROOT, "%.2f", boss.claireLife()) + ")");
        }
        if (spoolAt < 0 && spool != null) {
            spoolAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK claire-spool PASS her spool reached this client");
        }
        if (boss != null && boss.claireDrinks() > 0 && !drankSeen) {
            drankSeen = true;
            PreviewQuiet.report("MULTIPLAYER_CHECK claire-drink PASS this client saw the Wither drink her (life "
                    + String.format(java.util.Locale.ROOT, "%.2f", boss.claireLife()) + ")");
        }
        if (boss != null && boss.claireCut() && !cutSeen) {
            cutSeen = true;
            PreviewQuiet.report("MULTIPLAYER_CHECK claire-cut PASS this client saw her thread cut");
        }
        // Her cage hangs 26 blocks up: photographed through a long lens (a narrow field of view), then the view goes back.
        if (cageAt >= 0 && age == cageAt + 40) {
            face(mc, com.jayptucker.heroesevolved.wither.WitherGeometry.claireChest());
            fovWas = mc.options.fov().get();
            mc.options.fov().set(30);
        }
        if (cageAt >= 0 && age == cageAt + 44) capture = "multiplayer-claire-cage.png";
        if (cageAt >= 0 && age == cageAt + 48 && fovWas > 0) mc.options.fov().set(fovWas);
        if (cageAt >= 0 && age == cageAt + 60) face(mc, com.jayptucker.heroesevolved.wither.WitherGeometry.floor().add(0, 8, 0));
        if (cageAt >= 0 && age == cageAt + 64) capture = "multiplayer-claire-fight.png";
        if (cageAt >= 0 && age == cageAt + 80) face(mc, com.jayptucker.heroesevolved.wither.WitherGeometry.spoolTop());
        if (cageAt >= 0 && age == cageAt + 84) capture = "multiplayer-claire-spool.png";
        if (talkAt < 0 && cageAt >= 0 && com.jayptucker.heroesevolved.gui.screen.DialogueScreen.open()) {
            talkAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK claire-talk PASS freed, Claire's talk opened on this client");
        }
        // Her first page is narration, which leaves the view where the death blast left it: press on to her first line
        // (the first press finishes the typing, the second turns the page), and the box turns the view to her face.
        if (talkAt >= 0 && (age == talkAt + 20 || age == talkAt + 24)) com.jayptucker.heroesevolved.gui.screen.DialogueScreen.press();
        if (talkAt >= 0 && age == talkAt + 60) capture = "multiplayer-claire-freed.png";
        if (homeAt < 0 && claire != null && !mc.level.dimension().equals(com.jayptucker.heroesevolved.wither.WitherGeometry.DIMENSION)) {
            homeAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK claire-home PASS Claire landed beside this client at home, named " + claire.getName().getString());
        }
        if (homeAt >= 0 && age == homeAt + 40 && claire != null) face(mc, claire.getEyePosition());
        if (homeAt >= 0 && age == homeAt + 44) capture = "multiplayer-claire-home.png";
        // The sun struck: each beat photographed (the film hides the rest of the HUD itself).
        float film = com.jayptucker.heroesevolved.client.hole.DriftFilm.t(0);
        if (film >= 0) {
            if (!filmSeen) {
                filmSeen = true;
                mc.options.hideGui = false;
                PreviewQuiet.report("MULTIPLAYER_CHECK eruption PASS the eruption film reached this client");
            }
            for (int i = 0; i < FILM_PHOTOS.length; i++)
                if ((int) film == FILM_PHOTOS[i]) { capture = "multiplayer-eruption-" + (i + 1) + ".png"; filmShots++; }
        } else if (filmSeen && !filmOver) { filmOver = true; mc.options.hideGui = true; }
        // The flare: its countdown, sun and auroras.
        if (com.jayptucker.heroesevolved.client.FlareClient.active()) {
            heatMost = Math.max(heatMost, com.jayptucker.heroesevolved.client.FlareClient.heat());
            var stage = com.jayptucker.heroesevolved.client.FlareClient.stage();
            float progress = com.jayptucker.heroesevolved.client.FlareClient.progress(0);
            long day = mc.level.getDayTime() % 24000;
            if (stormAt < 0 && stage == com.jayptucker.heroesevolved.flare.FlareGeometry.Stage.STORM) {
                stormAt = age;
                PreviewQuiet.report("MULTIPLAYER_CHECK flare PASS the flare's countdown reached this client: " + com.jayptucker.heroesevolved.client.FlareClient.countdown());
            }
            // Its last hours: the console's jump to 90% of the way.
            if (heatAt < 0 && progress >= .89F && stage == com.jayptucker.heroesevolved.flare.FlareGeometry.Stage.STORM) heatAt = age;
            if (nightAt < 0 && heatAt >= 0 && day > 14000 && day < 22000) nightAt = age;
            if (arrivedAt < 0 && stage == com.jayptucker.heroesevolved.flare.FlareGeometry.Stage.ARRIVED) arrivedAt = age;
        } else if (stormAt >= 0 && !flareCleared) {
            flareCleared = true;
            PreviewQuiet.report("MULTIPLAYER_CHECK flare-clear PASS the flare's clearing reached this client");
        }
        // The sun at 2500 stands about 37 degrees up in the east: the storm's sun once the film is over.
        if (stormAt >= 0 && age == stormAt + 700) look(mc, -90, -30);
        if (stormAt >= 0 && age == stormAt + 704) capture = "multiplayer-flare-storm.png";
        if (heatAt >= 0 && age == heatAt + 150) look(mc, -90, -30);
        if (heatAt >= 0 && age == heatAt + 154) capture = "multiplayer-flare-last-hours.png";
        // The countdown is HUD: shown for one photograph under the storm's sun.
        if (heatAt >= 0 && age == heatAt + 166) { look(mc, -90, -12); mc.options.hideGui = false; }
        if (heatAt >= 0 && age == heatAt + 172) capture = "multiplayer-flare-countdown.png";
        if (heatAt >= 0 && age == heatAt + 176) mc.options.hideGui = true;
        if (nightAt >= 0 && age == nightAt + 60) look(mc, 180, -28);
        if (nightAt >= 0 && age == nightAt + 64) capture = "multiplayer-flare-aurora.png";
        if (nightAt >= 0 && age == nightAt + 80) look(mc, 110, -28);
        if (nightAt >= 0 && age == nightAt + 84) capture = "multiplayer-flare-aurora-2.png";
        // The hit: its flash, then the burning sun with the heat ring rising on the HUD.
        if (arrivedAt >= 0 && age == arrivedAt + 4) look(mc, -90, -30);
        if (arrivedAt >= 0 && age == arrivedAt + 8) capture = "multiplayer-flare-hit.png";
        if (arrivedAt >= 0 && age == arrivedAt + 160) look(mc, -90, -30);
        if (arrivedAt >= 0 && age == arrivedAt + 164) capture = "multiplayer-flare-arrived.png";
        if (arrivedAt >= 0 && age == arrivedAt + 170) { look(mc, -90, -12); mc.options.hideGui = false; }
        if (arrivedAt >= 0 && age == arrivedAt + 176) capture = "multiplayer-flare-heat.png";
        if (arrivedAt >= 0 && age == arrivedAt + 180) mc.options.hideGui = true;
    }

    private static void storyVerdict() {
        if (callAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK claire-call FAIL her call's last beat never reached this client's chat");
        if (cageAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK claire-cage FAIL no Wither with Claire in its fight reached this client");
        if (spoolAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK claire-spool FAIL no spool reached this client");
        if (!drankSeen) PreviewQuiet.report("MULTIPLAYER_CHECK claire-drink FAIL this client never saw the Wither drink her");
        if (!cutSeen) PreviewQuiet.report("MULTIPLAYER_CHECK claire-cut FAIL this client never saw her thread cut");
        if (talkAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK claire-talk FAIL Claire's talk never opened here");
        if (homeAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK claire-home FAIL Claire never landed beside this client");
        if (stormAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK flare FAIL the flare never reached this client");
        if (!filmSeen) PreviewQuiet.report("MULTIPLAYER_CHECK eruption FAIL the eruption film never reached this client");
        else PreviewQuiet.check("MULTIPLAYER_CHECK eruption-shots", filmShots == FILM_PHOTOS.length, filmShots + " of " + FILM_PHOTOS.length + " film photographs taken");
        if (heatAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK flare-last FAIL the flare's last hours never reached this client");
        if (arrivedAt >= 0) PreviewQuiet.check("MULTIPLAYER_CHECK flare-gauge", heatMost > 0, "the heat gauge here rose to " + String.format(java.util.Locale.ROOT, "%.2f", heatMost));
        if (nightAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK flare-night FAIL no flare night reached this client");
        if (arrivedAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK flare-arrived FAIL the flare's arrival never reached this client");
        if (!flareCleared) PreviewQuiet.report("MULTIPLAYER_CHECK flare-clear FAIL the flare's clearing never reached this client");
    }

    /** The hole step, each tick: Sylar after the change, the film from the hole, the screen, and the screen gone. */
    private static void hole(Minecraft mc) {
        if (sylarAt < 0) for (var e : mc.level.entitiesForRendering())
            if (e instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity) {
                sylarAt = age;
                PreviewQuiet.report("MULTIPLAYER_CHECK hole-sylar PASS Sylar reached this client after the change");
                break;
            }
        if (sylarAt >= 0 && age == sylarAt + 30) { face(mc, firstSylar(mc)); capture = "multiplayer-hole-sylar.png"; }
        // His death's film: the cut's payload crossed with the blade, then its beats as the film shows them.
        var cut = com.jayptucker.heroesevolved.client.hole.LastCutClient.cut();
        if (cut != null && cutAt < 0) {
            cutAt = age;
            if (companion()) PreviewQuiet.check("MULTIPLAYER_CHECK hole-cut", cut.stabber() != mc.player.getId() && cut.blink()
                    && com.jayptucker.heroesevolved.client.hole.LastCutFilm.playing(),
                    "the last cut's film began here too, someone else blinking in to run him through");
            else PreviewQuiet.check("MULTIPLAYER_CHECK hole-cut", cut.stabber() == mc.player.getId() && cut.blink()
                    && cut.blade().is(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get()) && com.jayptucker.heroesevolved.client.hole.LastCutFilm.playing(),
                    "the last cut's film began here, this player blinking in with Hiro's sword");
        }
        if (cut != null) {
            int c = (int) com.jayptucker.heroesevolved.client.hole.LastCutClient.t(0);
            // (He goes down as much later as the others here take with the one he threw, and whoever came back with their parting.)
            int knelt = com.jayptucker.heroesevolved.endgame.LastCutGeometry.KNELT + cut.held();
            int[] beats = {com.jayptucker.heroesevolved.endgame.LastCutGeometry.THRUST + 4, com.jayptucker.heroesevolved.endgame.LastCutGeometry.BLAST - 6,
                    com.jayptucker.heroesevolved.endgame.LastCutGeometry.BLAST + 3, com.jayptucker.heroesevolved.endgame.LastCutGeometry.TEND_AT + 40,
                    com.jayptucker.heroesevolved.endgame.LastCutGeometry.TEND_AT + 114, knelt - 4};
            String[] names = {"multiplayer-hole-cut.png", "multiplayer-hole-red.png", "multiplayer-hole-burst.png", "multiplayer-hole-tend.png", "multiplayer-hole-look-round.png", "multiplayer-hole-wounded.png"};
            for (int i = 0; i < beats.length; i++) if (c == beats[i] && cutShot < i) { cutShot = i; capture = names[i]; }
            if (!woundSeen && !companion() && c >= knelt - 4 && c < cut.over()) {
                woundSeen = com.jayptucker.heroesevolved.client.hole.LastCutClient.wounded(mc.player, 0) > 0;
                if (woundSeen) PreviewQuiet.report("MULTIPLAYER_CHECK hole-wound PASS the blade's pieces are drawn in this player after the burst");
            }
        }
        // Peter and Claire's stand-ins: known to the film by id, and here on this client, facing him and at the hole's edge.
        if (cut != null) {
            float t = com.jayptucker.heroesevolved.client.hole.LastCutClient.t(0);
            if (companyShot == 0 && t >= cut.words() - cut.talk() + 200) {
                companyShot = 1;
                companySeen = cut.company().cast() == com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast.BOTH
                        && mc.level.getEntity(cut.company().peter()) instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity
                        && mc.level.getEntity(cut.company().claire()) instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
                PreviewQuiet.check("MULTIPLAYER_CHECK hole-company", companySeen, "Peter and Claire face him on this client (" + cut.company() + ")");
                capture = "multiplayer-hole-company.png";
            } else if (companyShot == 1 && t >= cut.inrush() + 40) {
                companyShot = 2;
                capture = "multiplayer-hole-hold-on.png";
            }
        }
        var pose = com.jayptucker.heroesevolved.network.ClientArmPoseState.get(mc.player.getId());
        // (Each their own way: the wounded limps, the others cling, lean or dig in.)
        if (resistAt < 0 && (pose == com.jayptucker.heroesevolved.ability.ArmPose.END_LIMP || pose == com.jayptucker.heroesevolved.ability.ArmPose.END_CLING
                || pose == com.jayptucker.heroesevolved.ability.ArmPose.END_RESIST || pose == com.jayptucker.heroesevolved.ability.ArmPose.END_DIG_IN)) {
            resistAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK hole-inrush PASS this player fights the inrush their own way: " + pose);
        }
        // Whoever can stop time tries to, on every client.
        var tries = com.jayptucker.heroesevolved.client.hole.LastCutClient.holder();
        if (haltAt < 0 && tries != null && com.jayptucker.heroesevolved.network.ClientArmPoseState.get(tries.getId()) == com.jayptucker.heroesevolved.ability.ArmPose.END_HALT) {
            haltAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK hole-halt PASS " + (tries == mc.player ? "this player" : "someone else here") + " tries to stop time");
        }
        if (haltAt >= 0 && age == haltAt + 28) capture = "multiplayer-hole-halt.png";
        if (resistAt >= 0 && age == resistAt + 40) capture = "multiplayer-hole-inrush.png";
        if (sweptAt < 0 && pose == com.jayptucker.heroesevolved.ability.ArmPose.END_SWEPT) {
            sweptAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK hole-swept PASS the inrush sweeps this player off their feet");
        }
        if (sweptAt >= 0 && age == sweptAt + 10) capture = "multiplayer-hole-swept.png";
        // The schedule of its eating reached this client: blocks fly into it as the server takes them.
        if (eatAt < 0 && com.jayptucker.heroesevolved.client.hole.HoleEatClient.flying().size() > 20) {
            eatAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK hole-eat PASS blocks fly into the hole here as the server eats the End ("
                    + com.jayptucker.heroesevolved.client.hole.HoleEatClient.flying().size() + " flying)");
        }
        if (eatAt >= 0 && age == eatAt + 100) {
            face(mc, com.jayptucker.heroesevolved.client.hole.HoleEatClient.core().add(0, -14, 0));
            capture = "multiplayer-hole-eating.png";
        }
        if (com.jayptucker.heroesevolved.client.hole.DriftFilm.playing()) {
            if (holeFilmAt < 0) {
                holeFilmAt = age;
                PreviewQuiet.report("MULTIPLAYER_CHECK hole-film PASS the film from the hole began on this client");
            }
            float t = com.jayptucker.heroesevolved.client.hole.DriftFilm.t(0);
            if (holeShots < HOLE_FILM.length && t >= HOLE_FILM[holeShots]) capture = "multiplayer-hole-film-" + (++holeShots) + ".png";
        }
        // Then the crossing: the fall into the new world and the strike (LandfallPayload).
        if (com.jayptucker.heroesevolved.client.newworld.LandfallClient.on() && fallAt < 0) {
            fallAt = age;
            PreviewQuiet.check("MULTIPLAYER_CHECK hole-fall", holeFilmAt >= 0, "the fall into the new world began" + (holeFilmAt >= 0 ? " after the film" : " without the film"));
        }
        if (fallAt >= 0 && movedAt < 0 && com.jayptucker.heroesevolved.client.newworld.LandfallClient.eyes(0) > 0) {
            movedAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK hole-loaded PASS the new world was loaded and they began to fall " + (age - fallAt) + " ticks after they crossed");
        }
        // They see clearly: the sky, then the land.
        if (movedAt >= 0 && age == movedAt + 25) capture = "multiplayer-hole-falling.png";
        if (movedAt >= 0 && age == movedAt + 76) capture = "multiplayer-hole-land-below.png";
        if (fallAt >= 0 && strikeAt < 0 && !com.jayptucker.heroesevolved.client.newworld.LandfallClient.falling()) {
            strikeAt = age;
            PreviewQuiet.report("MULTIPLAYER_CHECK hole-strike PASS the strike reached this client in " + mc.level.dimension().location());
        }
        if (strikeAt >= 0 && age == strikeAt + 4) capture = "multiplayer-hole-strike.png";
        // The ground they hit is all over them (GrimePayload).
        if (strikeAt >= 0 && age == strikeAt + 20) PreviewQuiet.check("MULTIPLAYER_CHECK hole-dirt",
                com.jayptucker.heroesevolved.client.newworld.GrimeClient.age(mc.player, 0) >= 0, "covered in the fall's dirt and blood");
        if (strikeAt >= 0 && age == strikeAt + 46 + com.jayptucker.heroesevolved.newworld.VolumeGeometry.OVER_BODY) capture = "multiplayer-hole-title.png";
        if (strikeAt >= 0 && age == strikeAt + 110 + com.jayptucker.heroesevolved.newworld.VolumeGeometry.TITLE) {
            capture = "multiplayer-hole-come-round.png";
            PreviewQuiet.check("MULTIPLAYER_CHECK hole-down", com.jayptucker.heroesevolved.client.DazeView.active()
                    && mc.player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING, "lying where they struck, coming round in their own eyes");
        }
    }

    /**
     * One of the other players a run takes along (-PcheckName on its client run): it watches the same story from its own
     * body, so it expects someone else to hold the blade, and nothing of the blade to be in it.
     */
    private static boolean companion() { return Boolean.getBoolean("heroes.check.companion"); }

    private static Vec3 firstSylar(Minecraft mc) {
        for (var e : mc.level.entitiesForRendering())
            if (e instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity) return e.getEyePosition();
        return mc.player.getEyePosition().add(0, 0, 1);
    }

    private static void holeVerdict() {
        if (sylarAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-sylar FAIL Sylar never reached this client");
        if (cutAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-cut FAIL the last cut's film never began here");
        if (!woundSeen && !companion()) PreviewQuiet.report("MULTIPLAYER_CHECK hole-wound FAIL no wounds were drawn on this player");
        if (companyShot == 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-company FAIL Peter and Claire never faced him on this client");
        if (resistAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-inrush FAIL this player never fought the inrush");
        if (haltAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-halt FAIL nobody was seen trying to stop time");
        if (sweptAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-swept FAIL the inrush never swept this player in");
        if (eatAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-eat FAIL no block flew into the hole on this client");
        if (holeFilmAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-film FAIL the film from the hole never played here");
        else PreviewQuiet.check("MULTIPLAYER_CHECK hole-film-shots", holeShots == HOLE_FILM.length, holeShots + " of " + HOLE_FILM.length + " film photographs");
        if (fallAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-fall FAIL the fall into the new world never began here");
        if (strikeAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK hole-strike FAIL the strike never reached this client");
    }

    private static void dragonVerdict() {
        if (wingsAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK riftwings FAIL no Riftwing reached this client");
        if (spitAt < 0) PreviewQuiet.report("MULTIPLAYER_CHECK riftwing-spit FAIL no Riftwing spit reached this client");
        if (carriedTicks == 0) {
            PreviewQuiet.report("MULTIPLAYER_CHECK snatch FAIL this client was never carried by the talons");
            return;
        }
        double mean = carriedFrames == 0 ? 0 : frameTravel / carriedFrames;
        String measured = String.format(java.util.Locale.ROOT,
                "carried %d ticks here, at most %.1f blocks from the talons drawn here; camera steps over %d frames: average %.2f, largest %.2f, %d frames still",
                carriedTicks, carriedFar, carriedFrames, mean, frameMost, stillFrames);
        // Smooth: every frame moves, none jumps far past the rest (a carry placed once a tick stalls, then leaps).
        boolean close = carriedFar < 2, smooth = carriedFrames > 0 && stillFrames <= carriedFrames / 10 && frameMost <= 5 * mean;
        PreviewQuiet.check("MULTIPLAYER_CHECK snatch", close && smooth, measured);
    }

    private static void end(String line) {
        ended = true;
        PreviewQuiet.report(line);
        PreviewQuiet.quit();
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (carried && on()) {
            Vec3 at = mc.gameRenderer.getMainCamera().getPosition();
            // The catch itself (the first tick on the seat) is a yank by design, and the frame after this check's own
            // photograph follows a stall of several ticks: neither is a carry step.
            if (lastCamera != null && carriedTicks > 1 && !afterPhoto) {
                double step = at.distanceTo(lastCamera);
                carriedFrames++;
                frameTravel += step;
                frameMost = Math.max(frameMost, step);
                if (step < .02) stillFrames++;
            }
            lastCamera = at;
            afterPhoto = false;
        }
        if (capture == null) return;
        afterPhoto = true;
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("MULTIPLAYER_CHECK photographed " + capture);
        } catch (Exception e) {
            System.out.println("MULTIPLAYER_CHECK could not photograph " + capture + ": " + e);
        }
        capture = null;
    }

    /** The titles step (-PcheckOnly=titles): how far into the title this client drew, and whether a loading screen lay over it. */
    private static float titleSeen = -1;
    private static boolean titleCovered;

    private static void titles(net.minecraft.client.Minecraft mc) {
        float t = com.jayptucker.heroesevolved.client.effects.ChapterFilm.t(0);
        if (t > 1 && mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) titleCovered = true;
        if (titleSeen < 60 && t >= 60) capture = "multiplayer-title-volume.png";
        if (titleSeen < 330 && t >= 330) capture = "multiplayer-title-chapter.png";
        titleSeen = Math.max(titleSeen, t);
    }

    /** The reborn step (-PcheckOnly=reborn): the tracker, the Journal and each of Chapter One's films, off a real server. */
    private static void rebornVerdict() {
        String said = com.jayptucker.heroesevolved.reborn.RebornCheck.describe();
        PreviewQuiet.check("MULTIPLAYER_CHECK reborn told", com.jayptucker.heroesevolved.reborn.RebornCheck.told(), "what to do next reached this client at every beat (" + said + ")");
        PreviewQuiet.check("MULTIPLAYER_CHECK reborn films", com.jayptucker.heroesevolved.reborn.RebornCheck.shown(), "every film played on this client (" + said + ")");
    }

    private static void titleVerdict() {
        PreviewQuiet.check("MULTIPLAYER_CHECK titles", titleSeen > 380 && !titleCovered, "the whole title played on this client, with nothing over it (" + titleSeen + " ticks, covered: " + titleCovered + ")");
    }
}
