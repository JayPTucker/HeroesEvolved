package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.client.reborn.BeamFilm;
import com.jayptucker.heroesevolved.client.reborn.ColdFilm;
import com.jayptucker.heroesevolved.client.reborn.DoorFilm;
import com.jayptucker.heroesevolved.client.reborn.GirdersFilm;
import com.jayptucker.heroesevolved.client.reborn.HallFilm;
import com.jayptucker.heroesevolved.client.reborn.LeavingFilm;
import com.jayptucker.heroesevolved.client.reborn.RebornClient;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The hands and eyes of each of the four in {@link ChapterCheck}: reads every box to its end and answers in it, says yes when asked to
 * come, wakes again after dying, and photographs each beat and film. It keeps an eye on what a player would see go wrong: a box that
 * won't move on, a line that shows its key instead of its words, a view a film didn't give back.
 */
public final class ChapterCheckClient {
    private ChapterCheckClient() {}

    /** What is said when it can be, in this order; otherwise whatever hasn't been said yet in this conversation. */
    private static final List<String> WANTS = List.of("Yes. Take me there.", "We're all here.", "[Sit down at his table]", "Show us round.", "Lead on.", "They've taken her to Noonday.", "They've moved her. To Noonday.",
            "They came last night", "One of them left a button", "We had her.", "That door only shuts", "[Turn his collar", "It says Tomas", "Will you open it");
    /** The end of a talk, when nothing else is left. */
    private static final List<String> LAST = List.of("Goodbye", "Not now", "Not yet", "Nothing", "[Leave", "I'll think", "That's all", "Give us a minute");
    /** A box that stands on one page this long, pressed all the while, has stopped. */
    private static final int STUCK = 400;
    private static final Pattern KEY = Pattern.compile("[a-z_]+\\.heroesevolved\\.[a-z0-9_.]+|%\\d*\\$?[sd]");

    private static final Set<String> SAID = new HashSet<>(), BAD = new HashSet<>(), LINES = new HashSet<>();
    private static final List<String> PHOTOGRAPHS = new ArrayList<>();
    private static int age, talk = -1, page = -1, up, dead, shots, boxes, films, lineAt = -1, talkAt = -1, over = -1;
    private static String line = "";
    private static boolean filming;

    public static void words(Component said) { words(said.getString(), "chat"); }
    private static void words(String said, String where) {
        var m = KEY.matcher(said);
        if (m.find() && BAD.add(m.group())) PreviewQuiet.report("MULTIPLAYER_CHECK chapter FAIL " + where + " shows \"" + m.group() + "\" in \"" + said + "\"");
    }

    /** One tick of a client; the name for a photograph, or null. */
    public static String tick(Minecraft mc, boolean companion) {
        age++;
        if (age == 1) {
            mc.options.hideGui = false;
            mc.options.framerateLimit().set(companion ? 10 : 20);
            mc.options.renderDistance().set(companion ? 3 : 6);
        }
        if (mc.screen instanceof DeathScreen) { if (++dead == 40) { PreviewQuiet.report("MULTIPLAYER_CHECK chapter died, and wakes again"); mc.player.respawn(); } } else dead = 0;
        reads(mc);
        float t = film();
        boolean now = t >= 0;
        if (now && !filming) films++;
        if (!now && filming) over = age;
        filming = now;
        if (over >= 0 && age == over + 40 && !now) {
            boolean own = mc.getCameraEntity() == mc.player && !mc.options.hideGui;
            if (!own) PreviewQuiet.report("MULTIPLAYER_CHECK chapter FAIL film " + films + " never gave the view back: camera on " + mc.getCameraEntity() + ", HUD " + (mc.options.hideGui ? "hidden" : "shown"));
        }
        String lead = RebornClient.known().line();
        if (!lead.equals(line)) {
            line = lead;
            lineAt = age;
            words(lead, "the tracker");
            if (LINES.add(lead)) System.out.println("CHAPTER the tracker says \"" + lead + "\"");
        }
        if (now && (int) t % 70 == 40 && !PHOTOGRAPHS.contains(films + ":" + (int) t)) { PHOTOGRAPHS.add(films + ":" + (int) t); return String.format("chapter-film%d-t%03d.png", films, (int) t); }
        if (companion) return null;
        if (lineAt >= 0 && age == lineAt + 60) return String.format("chapter-%02d-line.png", ++shots);
        if (talkAt >= 0 && age == talkAt + 30 && boxes < 60) return String.format("chapter-box-%02d.png", ++boxes);
        return null;
    }

    private static float film() {
        float most = -1;
        for (float t : new float[] {GirdersFilm.t(0), LeavingFilm.t(0), BeamFilm.t(0), ColdFilm.t(0), HallFilm.t(0), DoorFilm.t(0)}) most = Math.max(most, t);
        return most;
    }

    /** The box, as somebody in no hurry and no doubt would read it. */
    private static void reads(Minecraft mc) {
        if (!(mc.screen instanceof DialogueScreen box)) { talk = -1; return; }
        DialoguePayload now;
        try {
            var field = DialogueScreen.class.getDeclaredField("page");
            field.setAccessible(true);
            now = (DialoguePayload) field.get(box);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        if (now.talk() != talk) { SAID.clear(); talkAt = age; }
        if (now.talk() != talk || now.page() != page) {
            talk = now.talk();
            page = now.page();
            up = 0;
            words(now.name().getString() + ": " + now.text().getString(), "the box");
            for (Component option : now.options()) words(option.getString(), "a reply");
            System.out.println("CHAPTER " + (DialogueScreen.leads() ? "" : "(listening) ") + now.name().getString() + ": " + now.text().getString() + (now.options().isEmpty() ? "" : " " + now.options().stream().map(Component::getString).toList()));
        }
        up++;
        if (up == STUCK && DialogueScreen.leads()) PreviewQuiet.report("MULTIPLAYER_CHECK chapter FAIL the box won't move on from \"" + now.text().getString() + "\" " + now.options().stream().map(Component::getString).toList());
        // (Pressed while it types, it is all there at once; pressed again, it goes on.)
        if (up % 14 != 12 || !DialogueScreen.leads()) return;
        if (DialogueScreen.typed() && !now.options().isEmpty()) {
            List<String> replies = now.options().stream().map(Component::getString).toList();
            int k = choose(replies);
            SAID.add(replies.get(k));
            DialogueScreen.pick(k);
        }
        DialogueScreen.press();
    }
    private static int choose(List<String> replies) {
        for (String want : WANTS) for (int i = 0; i < replies.size(); i++) if (replies.get(i).startsWith(want) && !SAID.contains(replies.get(i))) return i;
        for (int i = 0; i < replies.size(); i++) if (!SAID.contains(replies.get(i)) && LAST.stream().noneMatch(replies.get(i)::startsWith)) return i;
        for (int i = 0; i < replies.size(); i++) if (LAST.stream().anyMatch(replies.get(i)::startsWith)) return i;
        return replies.size() - 1;
    }

    public static void verdict() {
        PreviewQuiet.check("MULTIPLAYER_CHECK chapter", films >= (ChapterCheck.FROM.isEmpty() ? 6 : 1), films + " films played on this screen, " + LINES.size() + " lines on the tracker, " + BAD.size() + " lines without their words");
    }
}
