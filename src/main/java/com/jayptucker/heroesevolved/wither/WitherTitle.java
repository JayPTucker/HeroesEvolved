package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.cutscene.ChapterTitles;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * VOLUME ONE, CHAPTER FOUR, "Fight or Flight" (docs/wither.md, "The title"): the chapter's title over a Wither fight with
 * Claire in it, before it begins. {@link ChapterTitles} plays it on {@link ChapterFourGeometry}'s clock; this says when, for
 * whom, and what the fight does meanwhile.
 *
 * <ul>
 *   <li>It begins as the first of them comes in, before the Wither has: its arrival waits for the film, which brings it in,
 *   and its speech for the end of it. So nobody is ever taken out of a fight for it.</li>
 *   <li>Friends come through one by one. While someone who hasn't seen it stands by the breach outside, those inside are
 *   given {@link #WAIT} ticks for them; one who comes later still joins it where it is until {@link ChapterFourGeometry#HER}.
 *   After that they come into the fight, and see it at their next.</li>
 *   <li>Whoever has seen it stands in the room meanwhile, and nothing in it can hurt them: the Wither isn't there yet.</li>
 *   <li>With nobody left to show it to, the Wither comes at once.</li>
 * </ul>
 */
public final class WitherTitle {
    /** How long it waits for friends by the breach, and how near it they are (blocks). */
    static final int WAIT = 100;
    private static final double NEAR = 24;

    private enum Stage { NONE, WAITING, ON, OVER }

    private static Stage stage = Stage.NONE;
    private static @Nullable RiftWitherEntity boss;
    private static int waited, stood;
    /** Whose Wither lives were made whole again as they came in: told once the film is over. */
    private static final Set<UUID> LIVES = new HashSet<>();

    private WitherTitle() {}

    /** {@code p} has come into {@code b}'s fight. Returns whether what is said to them waits for the title (then it is said after it). */
    static boolean entered(ServerPlayer p, RiftWitherEntity b, boolean lives) {
        if (b.claire == null || !ChapterTitles.due(p, Chapter.FOUR) && stage != Stage.NONE) return false;
        if (stage == Stage.NONE && b.unarrived()) {
            stage = Stage.WAITING;
            boss = b;
            waited = 0;
        }
        if (!ChapterTitles.due(p, Chapter.FOUR)) return false;
        if (stage == Stage.ON && boss == b && ChapterTitles.running(Chapter.FOUR) && ChapterTitles.ticks(Chapter.FOUR) < ChapterFourGeometry.HER) {
            stand(p);
            ChapterTitles.join(Chapter.FOUR, p);
        } else if (stage != Stage.WAITING) return false;
        if (lives) LIVES.add(p.getUUID());
        return true;
    }

    private static void stand(ServerPlayer p) { WitherArena.move(p, p.serverLevel(), ChapterFourGeometry.stands(stood++), 0, -8); }

    /** Every tick of the encounter. {@code outside}, {@code gate}: the breach the others come in by. */
    static void tick(ServerLevel cage, ServerLevel outside, Vec3 gate) {
        if (stage == Stage.WAITING) {
            if (boss == null || boss != WitherArena.boss() || !boss.isAlive()) { clear(); return; }
            boolean coming = outside.players().stream().anyMatch(p -> p.position().distanceToSqr(gate) < NEAR * NEAR && ChapterTitles.due(p, Chapter.FOUR));
            if (coming && ++waited < WAIT) return;
            List<ServerPlayer> due = WitherArena.here().stream().filter(p -> ChapterTitles.due(p, Chapter.FOUR)).toList();
            // (A staged fight may have put it on the dais already.)
            if (due.isEmpty() || !boss.unarrived()) {
                for (ServerPlayer p : due) WitherArena.greet(p, LIVES.remove(p.getUUID()));
                stage = Stage.OVER;
                return;
            }
            stage = Stage.ON;
            stood = 0;
            for (ServerPlayer p : due) stand(p);
            ChapterTitles.begin(Chapter.FOUR, cage, due, due.size(), false, p -> WitherArena.greet(p, LIVES.remove(p.getUUID())));
        } else if (stage == Stage.ON && !ChapterTitles.tick(Chapter.FOUR)) stage = Stage.OVER;
    }

    /** Whether {@code b} waits, {@code t} ticks into its arrival: to come at all until the film is where it comes, and to speak until it is over. */
    static boolean holds(RiftWitherEntity b, int t) {
        if (b == Showing.actor) return t == WitherGeometry.ARRIVAL_TICKS - 1 || t == 0 && ChapterTitles.ticks(Chapter.FOUR) < ChapterFourGeometry.ARRIVES;
        if (b != boss) return false;
        return stage == Stage.WAITING || stage == Stage.ON && ChapterTitles.running(Chapter.FOUR)
                && (t == WitherGeometry.ARRIVAL_TICKS - 1 || t == 0 && ChapterTitles.ticks(Chapter.FOUR) < ChapterFourGeometry.ARRIVES);
    }

    /** The attempt is over: the next one with someone in it who hasn't seen it shows it again. */
    static void clear() {
        if (stage == Stage.ON) ChapterTitles.end(Chapter.FOUR);
        stage = Stage.NONE;
        boss = null;
        LIVES.clear();
    }

    /** What the console says of it, or "". */
    static String status() {
        return stage == Stage.WAITING ? "Its title waits for whoever is still outside. " : stage == Stage.ON ? "Showing " + ChapterTitles.status(Chapter.FOUR) + ". " : "";
    }

    /** Someone comes into the real fight while the console is showing the title in its room: the showing gives way. */
    static void makeWay() { if (Showing.watcher != null) Cutscenes.stop(Showing.watcher); }

    /**
     * The title as the console shows it to someone (cutscene/Cutscenes): the real room, put up for them, with a stand-in for
     * the Wither and Claire in her cage. No fight begins, and nothing of it is left.
     */
    public static final class Showing implements Rehearsal {
        private static @Nullable RiftWitherEntity actor;
        private static @Nullable ServerPlayer watcher;
        private boolean mine;

        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel cage = p.getServer().getLevel(WitherGeometry.DIMENSION);
            if (cage == null) return "this server has no Ossuary";
            if (watcher != null) return "someone else is being shown it";
            return WitherArena.standing() || !cage.players().isEmpty() ? "a Wither fight is on in the Ossuary" : null;
        }

        @Override public void set(ServerPlayer p) {
            mine = true;
            watcher = p;
            ServerLevel cage = p.getServer().getLevel(WitherGeometry.DIMENSION);
            WitherArena.build(cage);
            Cutscenes.place(p, cage, ChapterFourGeometry.stands(0), 0, -8);
        }

        @Override public boolean ready(ServerPlayer p) {
            for (int x = -3; x <= 2; x++) for (int z = -3; z <= 2; z++) if (!p.serverLevel().hasChunk(x, z)) return false;
            return true;
        }

        @Override public void begin(ServerPlayer p) {
            ServerLevel cage = p.serverLevel();
            RiftWitherEntity b = ModEntities.RIFT_WITHER.get().create(cage);
            if (!mine || b == null) return;
            actor = b;
            b.moveTo(WitherGeometry.floor().add(0, .35, 0));
            b.beginFight();
            b.claire = ClaireCage.join(b);
            cage.addFreshEntity(b);
            ChapterTitles.begin(Chapter.FOUR, cage, List.of(p), 1, true, who -> {});
        }

        @Override public boolean tick(ServerPlayer p, int t) { return !mine || !ChapterTitles.tick(Chapter.FOUR); }

        @Override public void end(ServerPlayer p) {
            if (!mine) return;
            mine = false;
            ChapterTitles.end(Chapter.FOUR);
            if (actor != null) {
                if (actor.claire != null) actor.claire.remove();
                actor.discard();
            }
            actor = null;
            watcher = null;
            WitherArena.unbuild(p.getServer().getLevel(WitherGeometry.DIMENSION));
        }
    }
}
