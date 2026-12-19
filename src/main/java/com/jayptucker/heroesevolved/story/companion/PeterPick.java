package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.intro.Danger.Peril;
import com.jayptucker.heroesevolved.intro.PerilRelease;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What Peter copies, as an empath copies the people near him (docs/time-travel-plan.md, "Peter's pick and the boss
 * scaling"). He asks the tables the players' answers come from, so there is one question in one place: against an open
 * lock, the strongest key that works through his hits ({@code BossLocks.key}); for a friend about to die of something
 * that isn't a fight, a power that answers it ({@code Danger.answers}), used as an awakening would but without a block.
 */
public final class PeterPick {
    /** His friends' powers are his to copy within this, and a friend in danger is answered within it. */
    public static final double NEAR = 16;
    /** A danger is answered once a second at most. */
    public static final int ANSWER_EVERY = 20;
    /** The powers he kept from the Last Day: the telekinetic throw, flight, lightning. */
    static final List<ResourceLocation> HIS = List.of(ModAbilities.TELEKINESIS_ID, ModAbilities.FLIGHT_ID, ModAbilities.ELECTROKINESIS_ID);

    /** A power to copy and who it is copied from (null: one of his own). */
    public record Pick(ResourceLocation power, @Nullable Entity from) {}

    private PeterPick() {}

    /**
     * What he copies to fight {@code target}: the strongest hitting key to its open lock among the powers near him; with
     * no lock (or no key to it), the foe's own power, his leader's, or the telekinetic throw.
     */
    public static Pick against(CompanionEntity peter, LivingEntity target) {
        List<Pick> near = near(peter, target);
        BossLocks.Lock lock = lockOf(target);
        Pick keyed = lock == null ? null : strongest(near, lock);
        if (keyed != null) return keyed;
        ServerPlayer lead = peter.leaderPlayer();
        for (Pick p : near) if (p.from() == target || p.from() != null && p.from() == lead) return p;
        return new Pick(ModAbilities.TELEKINESIS_ID, null);
    }

    /**
     * The nearest open lock target within {@code reach} of {@code centre} that he fights and that a power near him has a
     * hitting key to (a Wither heart, a Seal knot, Claire's spool, a renegade's ward, Sylar's shell), or null. He goes for
     * it before the boss's body.
     */
    public static @Nullable LivingEntity lockTarget(CompanionEntity peter, Vec3 centre, double reach) {
        if (!(peter.level() instanceof ServerLevel level)) return null;
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (BossLocks.Lockable l : BossLocks.lockables(level, new AABB(centre, centre).inflate(reach))) {
            if (!(l.body() instanceof LivingEntity body) || body.distanceToSqr(centre) > reach * reach) continue;
            BossLocks.Lock lock = l.lock();
            if (lock == null || !peter.foe(body)) continue;
            double d = body.distanceToSqr(peter);
            if (d < bestDist && strongest(near(peter, body), lock) != null) { best = body; bestDist = d; }
        }
        return best;
    }

    /**
     * A friend near him about to die of a fall, fire or lava, drowning or a blast: he copies the first power near him
     * that answers it and answers it, never placing or breaking a block. True if he did.
     */
    static boolean answer(CompanionEntity peter) {
        // Beaten and lying down, he answers nobody until he is up again.
        if (peter.tickCount - peter.answeredAt < ANSWER_EVERY || com.jayptucker.heroesevolved.gifted.GuardianDown.down(peter)) return false;
        var gift = GiftedMobs.of(peter);
        if (gift == null) return false;
        for (LivingEntity friend : friends(peter)) {
            Peril peril = peril(friend);
            if (peril == null) continue;
            for (Pick p : near(peter, null)) {
                if (!Danger.answers(p.power().getPath(), peril)) continue;
                gift.imprint(p.power(), p.from());
                PerilRelease.gentle(p.power().getPath(), peter, friend, peril);
                peter.answeredAt = peter.tickCount;
                return true;
            }
        }
        return false;
    }

    /** What {@code friend} is about to die of that isn't a fight, at the awakenings' line, or null. */
    static @Nullable Peril peril(LivingEntity friend) {
        float line = AwakeningService.threshold(friend);
        Peril hazard = Danger.hazard(friend, line);
        if (hazard != null) return hazard;
        for (Entity e : Danger.explosives(friend.level(), friend.position(), 8))
            if (Danger.blastEndangers(e, friend, line)) return Peril.BLAST;
        return null;
    }

    /**
     * The powers he can copy now, in the order a tie goes: the foe's own, his leader's, his friends' within
     * {@link #NEAR} (nearest first), then his own ({@link #HIS}). Only powers the gifted kits can cast, never Mimicry.
     */
    static List<Pick> near(CompanionEntity peter, @Nullable LivingEntity foe) {
        List<Pick> out = new ArrayList<>();
        if (foe != null) add(out, GiftedMobs.powerOf(foe), foe);
        ServerPlayer lead = peter.leaderPlayer();
        if (lead != null && lead.level() == peter.level()) add(out, GiftedMobs.powerOf(lead), lead);
        for (Player p : friends(peter)) if (p != lead) add(out, GiftedMobs.powerOf(p), p);
        for (ResourceLocation own : HIS) add(out, own, null);
        return out;
    }

    /** The lock open on {@code target}'s body right now, or null. */
    static @Nullable BossLocks.Lock lockOf(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel level)) return null;
        for (BossLocks.Lockable l : BossLocks.lockables(level, target.getBoundingBox().inflate(1)))
            if (l.body() == target && l.lock() != null) return l.lock();
        return null;
    }

    /** The first of {@code near} with the strongest key to {@code lock} that works through hits, or null. */
    private static @Nullable Pick strongest(List<Pick> near, BossLocks.Lock lock) {
        Pick best = null;
        BossLocks.Key bestKey = null;
        for (Pick p : near) {
            BossLocks.Key key = BossLocks.key(p.power(), lock);
            if (key == null || key.channel() != BossLocks.Channel.HITS) continue;
            if (bestKey == null || key.strength().ordinal() > bestKey.strength().ordinal()) { best = p; bestKey = key; }
        }
        return best;
    }

    /** His friends near him (players: his savers, his leader and their allies), nearest first. */
    private static List<Player> friends(CompanionEntity peter) {
        List<Player> out = new ArrayList<>(peter.level().getEntitiesOfClass(Player.class, peter.getBoundingBox().inflate(NEAR),
                p -> p.isAlive() && !p.isSpectator() && peter.befriends(p) && p.distanceToSqr(peter) <= NEAR * NEAR));
        out.sort(Comparator.comparingDouble(p -> p.distanceToSqr(peter)));
        return out;
    }

    private static void add(List<Pick> out, @Nullable ResourceLocation power, @Nullable Entity from) {
        if (power == null || power.equals(ModAbilities.MIMICRY_ID) || MobMoves.of(power).isEmpty()) return;
        for (Pick p : out) if (p.power().equals(power)) return;
        out.add(new Pick(power, from));
    }
}
