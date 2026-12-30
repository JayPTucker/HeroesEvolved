package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** What the previews need of Telepathy's own package: thoughts already going round their head, minds already read or already empty, and the keys by how they were pressed. */
public final class TelepathyPreviewLink {
    private TelepathyPreviewLink() {}

    public static void reset(ServerPlayer p) {
        PossessionService.end(p, "The scene is over.");
        for (Move move : Move.values()) Press.up(p, move.key);
        Minds.reset(); TelepathyService.stopAll(p);
        Thoughts.THOUGHTS.endSurge(p); Thoughts.THOUGHTS.forget(p);
        com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p);
        if (Thoughts.THOUGHTS.authorized(p)) Thoughts.THOUGHTS.sync(p, true);
    }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return TelepathyMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { TelepathyMoves.release(p, move); }
    /** Going round their head, as though it came out of {@code from}. */
    public static void carry(ServerPlayer p, ThoughtKind kind, LivingEntity from) { Thoughts.add(p, new Thought(kind, from), false); Thoughts.THOUGHTS.sync(p, true); }
    public static void read(ServerPlayer p, LivingEntity t, int depth) { Reads.read(p, t, depth); }
    /** Already thinking it, about {@code about}. */
    public static void thinks(ServerPlayer p, LivingEntity t, ThoughtKind kind, LivingEntity about) { Minds.give(p, t, new Thought(kind, about), 400, false, new int[]{0}); }
    public static void empty(ServerPlayer p, LivingEntity t, int ticks) { Minds.empty(p, t, ticks, 0); }
    public static void after(Mob t, LivingEntity who) { t.setTarget(who); }
    public static void surge(ServerPlayer p) { Thoughts.THOUGHTS.surge(p, true); }
    /** Whoever they walked last, for On You Go. */
    public static boolean walks(ServerPlayer p, LivingEntity t) { return PossessionService.start(p, t, 3, false); }
    /** They knew it was coming. */
    public static void knows(ServerPlayer p) { Reads.knows(p, 100); }
}
