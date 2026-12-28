package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Part;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Scene;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The ending that nearly happened, on the server: the beginning of {@link LastCut} whenever whoever can stop time is there
 * for it ({@link UndoneGeometry} has the beats and the places). None of it is done to anybody: every player stands on their
 * own mark from first to last, unhurt, and each game moves everyone it sees as the film has them
 * ({@code client/hole/UndoneFilm}, which plays its sounds too). Here is where each of them strikes from, is held and comes
 * down, and what is said.
 */
final class Undone {
    /** The furthest anyone is thrown, and the least that is worth it, in blocks. */
    private static final double MOST = 84, LEAST = 14;
    /** How far short of the island's edge they stop. */
    private static final double EDGE = 4.5;
    /** How many blocks nearer him they may come down for flat ground all round them. */
    private static final double STEPS = 18;

    private final LastCut cut;
    Scene scene;

    /** Somebody in it: an entity's id, and the ground they will be held over. */
    record Body(int who, Vec3 mark) {}

    /** {@code bodies}: whoever stops time first, then everyone else, then Peter and Claire ({@code companions} of them). */
    Undone(LastCut cut, List<Body> bodies, int companions, boolean down) {
        this.cut = cut;
        List<Part> parts = new ArrayList<>();
        ServerLevel level = cut.level;
        Vec3 him = cut.ground;
        double far = 0;
        for (int i = 0; i < bodies.size(); i++) {
            Body b = bodies.get(i);
            Vec3 spot = UndoneGeometry.spot(i, bodies.size(), him, cut.facing), land, rest;
            Double top = LastCut.top(level, spot, him.y + 3, him.y - 4);
            spot = new Vec3(spot.x, top == null ? him.y : top, spot.z);
            Vec3[] thrown;
            if (i == 0) {
                thrown = furthest(level, him, b, cut.facing);
                far = thrown[1].subtract(him).horizontalDistance();
            } else {
                // Peter and Claire nearest, where the front has them first; the rest of them out past the two.
                double less = UndoneGeometry.less(far), near = i >= bodies.size() - companions ? 9.6 + 1.3 * (i - bodies.size() + companions) : 13 + 6.5 * Mth.positiveModulo(i * .618034, 1);
                thrown = thrown(level, him, b, near * less);
            }
            parts.add(new Part(b.who, spot, b.mark, thrown[0], thrown[1]));
        }
        scene = new Scene(List.copyOf(parts), down);
        HeroesEvolved.LOGGER.info("Sylar throws all {} of them; {} comes down {} blocks away", parts.size(), cut.stabber == null ? "nobody" : cut.stabber.getGameProfile().getName(), Math.round(far));
    }

    /** {@code was} is played by {@code now} from here on (entity ids). */
    void recast(int was, int now) {
        scene = new Scene(scene.parts().stream().map(p -> p.who() == was ? new Part(now, p.spot(), p.mark(), p.land(), p.rest()) : p).toList(), scene.down());
    }

    /**
     * Nearly off the island: the way with the most ground under it, turned as little as may be from where they stood before
     * him, with nothing to hit on the way (the towers) and level enough to roll on at the end of it; and flat round there, for all that is done on that spot afterwards.
     */
    private static Vec3[] furthest(ServerLevel level, Vec3 him, Body b, Vec3 facing) {
        double most = Math.min(MOST, Math.max(LEAST + EDGE, (level.getServer().getPlayerList().getViewDistance() - 2) * 16.0 - 14)), best = -1000;
        Vec3[] out = null;
        for (int turn = 0; turn < 48; turn++) {
            double angle = (turn + 1) / 2 * (Math.PI / 24) * (turn % 2 == 0 ? 1 : -1), less = Math.toDegrees(Math.abs(angle)) * .16;
            Vec3 way = facing.yRot((float) angle);
            double edge = LEAST, y = him.y;
            for (double d = 4; d <= most + EDGE; d += 1.5) {
                Double top = LastCut.top(level, him.add(way.scale(d)), y + 9, y - 14);
                if (top == null) { if (d > edge + 4.5) break; continue; }
                y = top;
                edge = d;
            }
            for (double d = Math.min(most, edge - EDGE); d >= LEAST && d - less > best; d -= 2) {
                Vec3[] at = roll(level, him, b, way, d, Mth.clamp(d * .19, 2.5, 13));
                if (at == null) continue;
                double good = d - less - STEPS * steps(level, at[1]);
                if (good <= best) continue;
                best = good;
                out = at;
            }
        }
        return out == null ? thrown(level, him, b, LEAST) : out;
    }

    /** How much of the ground round {@code at} is higher or lower than it, 0 to 1: where everyone they have been stands, kneels and scratches marks (endgame/TriesGeometry). */
    static double steps(ServerLevel level, Vec3 at) {
        int all = 0, off = 0;
        for (int x = -4; x <= 4; x += 2) for (int z = -4; z <= 4; z += 2) {
            Double top = LastCut.top(level, at.add(x, 0, z), at.y + 3, at.y - 3);
            all++;
            if (top == null || Math.abs(top - at.y) > .3) off++;
        }
        return off / (double) all;
    }

    /** Anyone else: out past where he had them, about {@code want} from him, or as near that as there is room. */
    private static Vec3[] thrown(ServerLevel level, Vec3 him, Body b, double want) {
        Vec3 way = LastCutGeometry.facing(him, b.mark, new Vec3(0, 0, 1));
        for (double d = Math.max(want, b.mark.subtract(him).horizontalDistance() + 1.5); d > 4; d -= .9)
            for (int turn : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                Vec3[] at = roll(level, him, b, way.yRot(turn * .16F), d, 1.9);
                if (at != null) return at;
            }
        return new Vec3[]{b.mark, b.mark};
    }

    /** Coming down {@code slide} short of {@code d} blocks out along {@code way}, and stopping there; null where a body can't. */
    private static @Nullable Vec3[] roll(ServerLevel level, Vec3 him, Body b, Vec3 way, double d, double slide) {
        Vec3 land = on(level, him.add(way.scale(d - slide)), him.y, 14), rest = land == null ? null : on(level, him.add(way.scale(d)), land.y, 4);
        if (rest == null || !LastCut.rests(level, rest)) return null;
        double y = land.y;
        for (double k = 1; k < slide; k += 1) {
            Vec3 at = on(level, him.add(way.scale(d - slide + k)), y, 2);
            if (at == null || Math.abs(at.y - y) > 1.05) return null;
            y = at.y;
        }
        if (Math.abs(rest.y - y) > 1.05) return null;
        // Nothing in the way of it.
        Scene alone = new Scene(List.of(new Part(b.who, b.mark, b.mark, land, rest)), false);
        Part p = alone.parts().getFirst();
        float air = UndoneGeometry.air(p);
        for (float x = 1; x < air; x += .5F) {
            Vec3 at = UndoneGeometry.at(alone, p, him, UndoneGeometry.THROW + x);
            double low = x > air - 4 ? 1 : .3;
            // (And room for the lens beside whoever goes the furthest.)
            double wide = slide < 2 || x < 2 ? .4 : 2.4;
            if (!level.hasChunkAt(net.minecraft.core.BlockPos.containing(at)) || !level.noCollision(new AABB(at.x - wide, at.y + low, at.z - wide, at.x + wide, at.y + 1.8, at.z + wide))) return null;
        }
        return new Vec3[]{land, rest};
    }

    private static @Nullable Vec3 on(ServerLevel level, Vec3 at, double y, double within) {
        Double top = LastCut.top(level, at, y + within, y - within);
        return top == null ? null : new Vec3(at.x, top, at.z);
    }

    /** One tick of it, {@code t} on the last cut's clock (below 0 all through). */
    void tick(int t) {
        int u = t + UndoneGeometry.LEAD;
        if (u == 1) cut.level.playSound(null, cut.ground.x, cut.ground.y + 1, cut.ground.z, com.jayptucker.heroesevolved.sounds.ModSounds.TIME_BLINK.get(), net.minecraft.sounds.SoundSource.HOSTILE, 2.4F, .6F);
        if (u == UndoneGeometry.SHOUT)
            for (ServerPlayer p : LastCut.scene()) Speech.say(p, cut.sylar, SylarVoice.NAME, SylarVoice.VOICE, Component.translatable("endgame.heroesevolved.undone.sylar"), true, 128);
        if (u == UndoneGeometry.BLAST) {
            cut.hush();
            HeroesEvolved.LOGGER.info("Sylar goes off (it is about to be undone)");
        }
        if (cut.stabber == null) return;
        if (u == UndoneGeometry.SAYS) theirs("endgame.heroesevolved.undone.no", false);
        // (Whoever is saying it, it is them: a little lower the longer they have been at it.)
        if (u == TriesGeometry.COUNTS) theirs("endgame.heroesevolved.undone.counts", false, 92);
        if (u == TriesGeometry.ASKS) theirs(idea(), false, 104);
        if (u == TriesGeometry.ANSWERS) theirs("endgame.heroesevolved.undone.stale", false, 84);
        if (u == TriesGeometry.TALK + 2) theirs("endgame.heroesevolved.undone.head", false, 104);
        if (u == TriesGeometry.TALK_TWO + 2) theirs("endgame.heroesevolved.undone.grew", false, 84);
        if (u == TriesGeometry.HITS) theirs("endgame.heroesevolved.undone.think", false, 92);
        if (u == TriesGeometry.HITS_AGAIN) theirs("endgame.heroesevolved.undone.think_again", true, 100);
        if (u == TriesGeometry.ONLY) theirs("endgame.heroesevolved.undone.only", false);
        if (u == TriesGeometry.SWEARS) theirs("endgame.heroesevolved.undone.shit", false);
        // (And nobody is left who said it.)
        if (u == UndoneGeometry.LEAVES) Speech.cut(LastCut.scene());
        if (u == UndoneGeometry.CALLS) theirs("endgame.heroesevolved.undone.finish", true);
        for (ServerPlayer p : LastCut.scene()) if (p.level() == cut.level && !p.isSpectator()) p.fallDistance = 0;
    }

    /** The way from him to where whoever came back struck from. */
    Vec3 behind() { return UndoneGeometry.behind(scene, cut.ground, cut.facing); }

    /** One tick of the parting, {@code p} into it ({@link PartingGeometry}): what they answer. (What they are asked is {@link Reckoning}'s to say.) */
    void parting(int p) {
        if (cut.stabber == null || p < 0 || p > PartingGeometry.TICKS) return;
        if (p == PartingGeometry.ANSWERS) theirs("endgame.heroesevolved.undone.sorry", false);
        if (p == PartingGeometry.GOES) HeroesEvolved.LOGGER.info("Whoever came back was never there");
    }

    /** What nobody has tried yet, as far as whoever says it knows: one of the others there, whichever it is, killing Peter. */
    private Component idea() {
        List<ServerPlayer> others = LastCut.scene().stream().filter(p -> p != cut.stabber && !p.isSpectator()).toList();
        return others.isEmpty() ? Component.translatable("endgame.heroesevolved.undone.idea_alone")
                : Component.translatable("endgame.heroesevolved.undone.idea", others.get(cut.level.random.nextInt(others.size())).getName());
    }

    private void theirs(String key, boolean shout) { theirs(key, shout, 100); }
    private void theirs(String key, boolean shout, int voice) { theirs(Component.translatable(key), shout, voice); }
    private void theirs(Component line, boolean shout, int voice) {
        for (ServerPlayer p : LastCut.scene()) Speech.say(p, cut.stabber, cut.stabber.getDisplayName(), voice, line, shout, 128);
    }
}
