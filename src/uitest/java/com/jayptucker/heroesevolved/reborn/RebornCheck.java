package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dungeon.DungeonAdmin;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.endgame.BladeWounds;
import com.jayptucker.heroesevolved.network.StoryJournalPayload;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * For {@code uitest/MultiplayerCheckServer}'s {@code -PcheckOnly=reborn}: Volume Two, Chapter One's packets to a real client. What the
 * tracker and the Journal say at every beat, the dark across the ship's bow, the light at Noonday, and a showing of each of its films.
 */
public final class RebornCheck {
    private RebornCheck() {}
    /** Its films, in the story's order. */
    public static final List<Cutscene> FILMS = List.of(Cutscene.GIRDERS, Cutscene.LEAVING, Cutscene.TRACKER, Cutscene.GLASS, Cutscene.HALL, Cutscene.DOOR);
    /** A step that takes longer than this has stopped. */
    private static final int LONGEST = 4_000;
    private static final int EACH = 12;

    private static int step, ticks, film;

    /** One tick of it; true once it is over. */
    public static boolean tick(ServerPlayer p, Consumer<String> line, Consumer<String> fail) {
        if (ticks++ > LONGEST) { fail.accept("the story's step " + step + " (film " + film + ") never ended, at " + Reborn.beat(p.server) + " in " + p.level().dimension().location()); return true; }
        switch (step) {
            case 0 -> {
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
                line.accept(NewWorldAdmin.crossNow(p));
                p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack(), "heroesevolved newworld land");
                next();
            }
            case 1 -> { if (!Landfall.falling(p) && p.level() == NewWorld.world(p.server) && Reborn.on(p.server)) next(); }
            case 2 -> {
                p.setGameMode(GameType.SURVIVAL);
                BladeWounds.over(p);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1_000_000, 4, false, false, false));
                // Near the ship once, so that she is there, and the dark across her bow is on their screen.
                RebornAdmin.to(p.server, Beat.TRACKER);
                line.accept(DungeonAdmin.go(p, Dungeons.ALL.getFirst()));
                next();
            }
            case 3 -> { if (Dungeons.run(Freighter.NAME) != null && ticks > 60) next(); }
            case 4 -> {
                Beat[] beats = Beat.values();
                int i = (ticks - 1) / EACH;
                if (i >= beats.length) { RebornAdmin.to(p.server, Beat.FAR); next(); return false; }
                if (ticks % EACH == 1) RebornAdmin.to(p.server, beats[i]);
                // (The tracker is told on its own; the Journal when it is opened.)
                if (ticks % EACH == EACH - 1) StoryJournalPayload.send(p);
            }
            case 5 -> {
                String said = Cutscenes.play(p, List.of(FILMS.get(film)));
                line.accept(said);
                if (!said.startsWith("Showing")) { fail.accept(said); return true; }
                next();
            }
            case 6 -> {
                if (Cutscenes.showing(p)) return false;
                if (++film < FILMS.size()) { next(); step = 5; return false; }
                line.accept("every film shown, home in " + p.level().dimension().location() + ", the story at " + Reborn.beat(p.server));
                return true;
            }
            default -> { return true; }
        }
        return false;
    }
    private static void next() { step++; ticks = 0; }

    // ------------------------------------------------------------------ on the client

    private static final List<String> LINES = new ArrayList<>();
    private static final float[] FURTHEST = new float[6];
    private static int journals;
    private static StoryJournalPayload journal;

    /** What has reached this client so far; the name for a photograph once in the middle of each film. */
    public static String seen() {
        String line = com.jayptucker.heroesevolved.client.reborn.RebornClient.known().line();
        if (!line.isEmpty() && !LINES.contains(line)) LINES.add(line);
        StoryJournalPayload now = com.jayptucker.heroesevolved.network.ClientJournalState.get();
        if (now != null && now != journal && now.crossed()) { journal = now; journals++; }
        float[] at = {com.jayptucker.heroesevolved.client.reborn.GirdersFilm.t(0), com.jayptucker.heroesevolved.client.reborn.LeavingFilm.t(0), com.jayptucker.heroesevolved.client.reborn.BeamFilm.t(0),
                com.jayptucker.heroesevolved.client.reborn.ColdFilm.t(0), com.jayptucker.heroesevolved.client.reborn.HallFilm.t(0), com.jayptucker.heroesevolved.client.reborn.DoorFilm.t(0)};
        String photograph = null;
        for (int i = 0; i < at.length; i++) {
            if (at[i] >= 120 && FURTHEST[i] < 120) photograph = "multiplayer-reborn-" + FILMS.get(i).id + ".png";
            FURTHEST[i] = Math.max(FURTHEST[i], at[i]);
        }
        return photograph;
    }
    public static boolean told() { return LINES.size() > 8 && journals > 8; }
    public static boolean shown() { for (float f : FURTHEST) if (f < 120) return false; return true; }
    public static String describe() { return LINES.size() + " lines on the tracker, " + journals + " Journals, films as far as " + java.util.Arrays.toString(FURTHEST); }
}
