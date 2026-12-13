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

    @SubscribeEvent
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
                    end("MULTIPLAYER_CHECK PASS the server finished its check with this client and reported no failures");
                } else {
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
            PreviewQuiet.check("MULTIPLAYER_CHECK wheel", fell && list.entries().size() >= 2,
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
        if ("time".equals(System.getProperty("heroes.check.only", "")) && !timeWheeled
                && com.jayptucker.heroesevolved.network.ClientStamina.timeSpeed() == 2 && com.jayptucker.heroesevolved.network.ClientStamina.timeSpeeds() == 3) {
            timeWheeled = true;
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
        // The server's conversation: photograph the box once, then press through it as a player would.
        else if (age > 200 && com.jayptucker.heroesevolved.gui.screen.DialogueScreen.open()) {
            if (boxAt < 0) boxAt = age;
            if (age == boxAt + 50) capture = "multiplayer-dialogue.png";
            // A group conversation: hand the lead to the stand-in once (the server hands it back), then press on.
            else if (age == boxAt + 52 && !com.jayptucker.heroesevolved.gui.screen.DialogueScreen.handOverFirst())
                end("MULTIPLAYER_CHECK FAIL the dialogue box had nobody to hand the lead to");
            else if (age > boxAt + 54 && age % 8 == 0) com.jayptucker.heroesevolved.gui.screen.DialogueScreen.press();
        }
        if (age > CHECK_TIMEOUT) end("MULTIPLAYER_CHECK FAIL the server never finished the check");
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

    private static void end(String line) {
        ended = true;
        PreviewQuiet.report(line);
        PreviewQuiet.quit();
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        Minecraft mc = Minecraft.getInstance();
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
}
