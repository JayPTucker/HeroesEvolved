package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Two of them doing the same move within half a second. It's one move then, half as big again as both together: the later one waits for
 * nothing, and whatever they hit in the next moment is hit that much harder. Once every six seconds for each pair. It's also the one place
 * that makes a mimic's blow any bigger than it was (a move given straight back, a hand held out by the class Super).
 */
public final class InStep {
    /** How far apart in time, how far apart on the ground, how long before the same two can again, and how long the later one's blows carry it. */
    public static final int WITHIN = 10, AGAIN = 120, CARRIES = 30;
    public static final double RANGE = 24;
    /** The most it adds to one blow. */
    public static final float MOST = 14;

    private record Done(ServerPlayer who, String move, long at) {}
    private static final List<Done> DONE = new ArrayList<>();
    private static final Map<Long, Long> PAIRS = new HashMap<>();
    /** Something that makes their next blows bigger: at anybody, or only at {@code at}; once for each body it lands on. */
    private static final class Bigger {
        final long until; final double by; final LivingEntity at; final float most; final Set<UUID> hit = new HashSet<>();
        Bigger(long until, double by, LivingEntity at, float most) { this.until = until; this.by = by; this.at = at; this.most = most; }
    }
    private static final Map<UUID, List<Bigger>> BIGGER = new HashMap<>();
    /** Empathic Surge: everybody it reached is in step with them for the next move, whenever they do it. */
    private static final Map<UUID, Set<UUID>> SURGED = new HashMap<>();
    private static final Map<UUID, Long> SURGED_UNTIL = new HashMap<>();
    private InStep() {}

    private static long pair(ServerPlayer a, ServerPlayer b) { int lo = Math.min(a.getId(), b.getId()), hi = Math.max(a.getId(), b.getId()); return (long) lo << 32 | hi; }
    private static boolean rested(ServerPlayer a, ServerPlayer b) { return Glimpses.now(a) >= PAIRS.getOrDefault(pair(a, b), 0L); }
    private static boolean friends(ServerPlayer a, ServerPlayer b) { return a != b && a.level() == b.level() && a.isAlive() && b.isAlive() && a.distanceToSqr(b) <= RANGE * RANGE && Allies.allied(a, b); }
    private static boolean mimic(ServerPlayer a, ServerPlayer b) { return MimicryService.isMimic(a) || MimicryService.isMimic(b); }

    /** Whoever {@code p} would be in step with, if they did {@code move} now. */
    static ServerPlayer with(ServerPlayer p, String move) {
        long now = Glimpses.now(p);
        for (int i = DONE.size() - 1; i >= 0; i--) {
            Done d = DONE.get(i);
            if (now - d.at > WITHIN) break;
            if (d.move.equals(move) && friends(p, d.who) && mimic(p, d.who) && rested(p, d.who)) return d.who;
        }
        return null;
    }
    /** Whether they'd pay only what its owner pays. */
    static boolean due(ServerPlayer p, String move) { return with(p, move) != null; }

    /** {@code p} has done {@code move}. */
    static void did(ServerPlayer p, String move) {
        ServerPlayer other = with(p, move);
        if (other == null) other = surged(p);
        DONE.add(new Done(p, move, Glimpses.now(p)));
        if (DONE.size() > 64) DONE.removeFirst();
        if (other != null) step(p, other);
    }
    private static ServerPlayer surged(ServerPlayer p) {
        long now = Glimpses.now(p);
        for (var e : SURGED.entrySet()) {
            if (now > SURGED_UNTIL.getOrDefault(e.getKey(), 0L) || !e.getValue().contains(p.getUUID())) continue;
            if (p.serverLevel().getPlayerByUUID(e.getKey()) instanceof ServerPlayer mimic && friends(p, mimic)) { e.getValue().remove(p.getUUID()); PAIRS.remove(pair(p, mimic)); return mimic; }
        }
        return null;
    }
    static void surge(ServerPlayer mimic, List<ServerPlayer> friends, int ticks) {
        Set<UUID> all = new HashSet<>();
        for (ServerPlayer f : friends) all.add(f.getUUID());
        SURGED.put(mimic.getUUID(), all);
        SURGED_UNTIL.put(mimic.getUUID(), Glimpses.now(mimic) + ticks);
    }

    /** The two of them are one: {@code late} is whoever was second, and it's their blow that carries it. */
    static void step(ServerPlayer late, ServerPlayer first) {
        PAIRS.put(pair(late, first), Glimpses.now(late) + AGAIN);
        double by = 1 + Alongside.streak(late, first);
        bigger(late, by, CARRIES, null, MOST);
        MimicMoves.show(late, Piece.MIMIC_TOGETHER, first.position(), late.position(), 1, late, first.getId());
        MimicMoves.sound(late, late.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, 1.5F);
        MimicMoves.sound(first, first.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, 1.5F);
        for (ServerPlayer p : List.of(late, first)) {
            MetEveryone.did(p, .2);
            MimicMoves.tell(p, "mimicry.heroesevolved.in_step", (p == late ? first : late).getDisplayName());
        }
        if (has(late, first, MimicSkills.SHARED_BREATH)) for (ServerPlayer p : List.of(late, first)) PlayerEnergyService.restore(p, MimicSkills.SHARED_BREATH_STAMINA);
        if (has(late, first, MimicSkills.DANCE_PARTNER)) for (ServerPlayer p : List.of(late, first)) p.heal(2);
        // All of Us: whoever else is in time is in step with the both of them.
        if (has(late, first, MimicSkills.ALL_OF_US)) {
            long now = Glimpses.now(late);
            for (Done d : List.copyOf(DONE)) if (now - d.at <= WITHIN && d.who != late && d.who != first && friends(late, d.who) && d.who.distanceToSqr(late) <= 64 && rested(late, d.who)) {
                PAIRS.put(pair(late, d.who), now + AGAIN);
                bigger(late, .5, CARRIES, null, MOST / 2);
                bigger(d.who, .5, CARRIES, null, MOST / 2);
                MimicMoves.show(late, Piece.MIMIC_TOGETHER, d.who.position(), late.position(), 1, late, d.who.getId());
            }
        }
    }
    private static boolean has(ServerPlayer a, ServerPlayer b, String node) { return SkillTreeService.has(a, node) || SkillTreeService.has(b, node); }

    // ---- What makes a blow bigger
    /** For {@code ticks} each body {@code p} hits is hit {@code by} as hard again, once ({@code at}: only that one). */
    static void bigger(ServerPlayer p, double by, int ticks, LivingEntity at, float most) { BIGGER.computeIfAbsent(p.getUUID(), id -> new ArrayList<>()).add(new Bigger(Glimpses.now(p) + ticks, by, at, most)); }
    /** What was meant for one of them in particular never happened. */
    static void forgetBack(ServerPlayer p) { List<Bigger> all = BIGGER.get(p.getUUID()); if (all != null) all.removeIf(b -> b.at != null); }
    /** What {@code p} adds to a blow of {@code amount} on {@code t}. */
    static float extra(ServerPlayer p, LivingEntity t, float amount) {
        List<Bigger> all = BIGGER.get(p.getUUID());
        if (all == null || amount <= 0) return 0;
        long now = Glimpses.now(p);
        all.removeIf(b -> now > b.until);
        float extra = 0;
        for (Bigger b : all) if ((b.at == null || b.at == t) && b.hit.add(t.getUUID())) extra += Math.min(b.most, (float) (amount * b.by));
        if (extra > 0) MimicMoves.show(p, Piece.MIMIC_LANDS, Casts.centre(t), p.position(), t.getBbHeight(), t, 0);
        return extra;
    }

    static void tick(long now) {
        DONE.removeIf(d -> now - d.at > WITHIN);
        if (now % 100 == 0) { PAIRS.values().removeIf(at -> at < now); BIGGER.values().removeIf(l -> { l.removeIf(b -> now > b.until); return l.isEmpty(); }); SURGED.keySet().removeIf(id -> SURGED_UNTIL.getOrDefault(id, 0L) < now); }
    }
    static void forget(ServerPlayer p) { DONE.removeIf(d -> d.who == p); BIGGER.remove(p.getUUID()); SURGED.remove(p.getUUID()); }
    static void clear() { DONE.clear(); PAIRS.clear(); BIGGER.clear(); SURGED.clear(); SURGED_UNTIL.clear(); }
}
