package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.gifted.GiftGeometry;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.intro.Danger.Peril;
import com.jayptucker.heroesevolved.intro.PerilRelease;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * What Peter copies, as an empath copies the people near him (docs/time-travel-plan.md, "Peter's pick and the boss
 * scaling"; docs/peter.md). He asks the tables the players' answers come from, so there is one question in one place:
 * against an open lock, the strongest key that works through his hits ({@code BossLocks.key}); for a friend about to die
 * of something that isn't a fight, a power that answers it ({@code Danger.answers}), used as an awakening would but
 * without a block. Otherwise he reads the fight (December 20, 2026; the user: "he should have pretty good AI and using
 * the powers of the players around him"): an area move against a crowd, a reaching one against a flier, a friend's
 * power before his own, held at least {@link #HOLD} so he doesn't flicker. A hurt friend is mended with Claire's
 * healing, which is his own ({@link #mend}).
 */
public final class PeterPick {
    /** His friends' powers are his to copy within this, and a friend in danger is answered within it. */
    public static final double NEAR = 16;
    /** A danger is answered once a second at most. */
    public static final int ANSWER_EVERY = 20;
    /**
     * He keeps a power at least this long (5 s) before trading it for one that suits the fight better; a lock opening,
     * a friend's danger or a friend to mend can't wait for it.
     */
    public static final int HOLD = 100;
    /** Held this long (15 s), a power no better than another near him gives way to it, so his friends' powers take turns. */
    public static final int ROTATE = 300;
    /** A friend below this share of their health is mended; below {@link #SAVE_AT} even with a healer beside them. */
    public static final float MEND_AT = .5F, SAVE_AT = .3F;
    /** He mends at most this often (15 s; Blood Mend's own cooldown is 13 s), so Claire and a Regeneration player stay the healers. */
    public static final int MEND_EVERY = 300;
    /** He mends a friend within this (his Blood Mend reaches 6 blocks round him); farther, he goes to them first. */
    public static final double MEND_REACH = 5;
    /** A healer this near a hurt friend (Claire, a Regeneration player, the friend themself) is left to it above {@link #SAVE_AT}. */
    public static final double TENDED = 8;
    /** This many foes within {@link #CROWD} of the one he fights are a crowd. */
    public static final int CROWD_SIZE = 3;
    public static final double CROWD = 6;
    /** A foe this far over the ground under it is in the air. */
    static final double AIRBORNE = 2.5;
    /**
     * His own powers. The telekinetic throw, flight and lightning, kept from the Last Day; and Claire's healing, which he
     * picked up from her long before (it is why the sword didn't kill him: docs/time-travel-plan.md, "Why he lives").
     */
    static final List<ResourceLocation> HIS = List.of(ModAbilities.TELEKINESIS_ID, ModAbilities.FLIGHT_ID, ModAbilities.ELECTROKINESIS_ID,
            ModAbilities.REGENERATION_ID);
    /** Moves that help rather than hit: never chosen for the fight's sake ({@link #move}). */
    static final Set<String> SUPPORT = Set.of("blood_mend", "matter_shield", "supercharge_side");
    /** A friend's power over his own unless his is this much better: the players' powers are what he fights with. */
    static final int FRIENDS = 3;

    /** Why he took a power: a lock, a danger and a mend can't wait for {@link #HOLD}; a fight can. */
    public enum Why { FIGHT, LOCK, DANGER, MEND }

    /** A power to copy, who it is copied from (null: one of his own), and why. */
    public record Pick(ResourceLocation power, @Nullable Entity from, Why why) {
        public Pick(ResourceLocation power, @Nullable Entity from) { this(power, from, Why.FIGHT); }
    }

    /** What the fight in front of him asks for: how far the foe is, whether it has company, whether it flies. */
    record Moment(double distance, boolean crowd, boolean flier) {}

    private PeterPick() {}

    /**
     * What he copies to fight {@code target}: the strongest hitting key to its open lock among the powers near him;
     * with no lock (or no key to it), the power near him that best suits the moment ({@link #suits}), a friend's before
     * his own and before the foe's, the one he used longest ago on a tie.
     */
    public static Pick against(CompanionEntity peter, LivingEntity target) {
        List<Pick> near = near(peter, target);
        BossLocks.Lock lock = lockOf(target);
        Pick keyed = lock == null ? null : strongest(near, lock);
        if (keyed != null) return new Pick(keyed.power(), keyed.from(), Why.LOCK);
        return best(peter, near, moment(peter, target), null);
    }

    /**
     * What he should hold now against {@code target}, holding {@code current} (null: nothing yet): {@link #against},
     * unless he took {@code current} under {@link #HOLD} ago and it is still near him, when it is kept (only who it is
     * from is brought up to date).
     */
    public static Pick choose(CompanionEntity peter, LivingEntity target, @Nullable ResourceLocation current) {
        List<Pick> near = near(peter, target);
        boolean still = current != null && near.stream().anyMatch(p -> p.power().equals(current));
        BossLocks.Lock lock = lockOf(target);
        Pick keyed = lock == null ? null : strongest(near, lock);
        if (keyed != null) return new Pick(keyed.power(), keyed.from(), Why.LOCK);
        if (still && peter.tickCount - peter.pickedAt < HOLD) {
            for (Pick p : near) if (p.power().equals(current)) return new Pick(p.power(), p.from(), peter.why);
        }
        return best(peter, near, moment(peter, target), still ? current : null);
    }

    /** The best of {@code near} for {@code m}: score, then a friend's, then the one used longest ago; {@code current} keeps a tie until {@link #ROTATE}. */
    private static Pick best(CompanionEntity peter, List<Pick> near, Moment m, @Nullable ResourceLocation current) {
        GiftedMob g = GiftedMobs.of(peter);
        Pick best = null;
        int bestScore = Integer.MIN_VALUE, bestUsed = Integer.MAX_VALUE;
        for (Pick p : near) {
            int score = suits(p.power(), g, m) * 2 + (p.from() instanceof Player ? FRIENDS * 2 : 0);
            if (p.power().equals(current) && peter.tickCount - peter.pickedAt < ROTATE) score += 1;
            int used = peter.usedAt(p.power());
            if (score > bestScore || score == bestScore && used < bestUsed) { best = p; bestScore = score; bestUsed = used; }
        }
        return best != null ? best : new Pick(ModAbilities.TELEKINESIS_ID, null);
    }

    /**
     * How well {@code power}'s moves (those he knows, as an Epic guardian) answer {@code m}: one for each blow that
     * reaches the foe now, three more for each area blow against a crowd, three for each reaching blow against a flier,
     * and four if the power's blows can get at something out of reach at all ({@code BossLocks.key}).
     */
    static int suits(ResourceLocation power, @Nullable GiftedMob g, Moment m) {
        var rarity = g == null ? com.jayptucker.heroesevolved.gifted.Rarity.EPIC : g.gift().rarity();
        int score = 0;
        for (MobMoves.Move move : MobMoves.known(power, rarity, g != null && g.unbound())) {
            if (SUPPORT.contains(move.id())) continue;
            if (m.distance >= move.minRange() - 1 && m.distance <= move.maxRange()) score += 1;
            if (m.crowd && area(move)) score += 3;
            if (m.flier && reaching(move)) score += 3;
        }
        if (m.flier) {
            BossLocks.Key key = BossLocks.key(power, BossLocks.Lock.OUT_OF_REACH);
            if (key != null && key.channel() == BossLocks.Channel.HITS) score += 4;
        }
        return score;
    }

    /** A blow that lands on a spot or round him, not on one body ({@code GiftGeometry}). */
    static boolean area(MobMoves.Move move) {
        return GiftGeometry.around(move.id()) > 0 || GiftGeometry.marked(move.id()) > 0 || GiftGeometry.laned(move.id()) != null;
    }

    /** A blow aimed from afar: it needs sight and reaches 14 blocks or more. */
    static boolean reaching(MobMoves.Move move) { return move.needsSight() && move.maxRange() >= 14 && GiftGeometry.around(move.id()) == 0; }

    /** What {@code target} and its company ask of him now. */
    static Moment moment(CompanionEntity peter, LivingEntity target) {
        int crowd = 0;
        for (LivingEntity e : peter.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(CROWD), peter::foe))
            if (e.distanceToSqr(target) <= CROWD * CROWD) crowd++;
        return new Moment(peter.distanceTo(target), crowd >= CROWD_SIZE, flier(target));
    }

    /** Whether {@code e} is in the air: a flying mob, or {@link #AIRBORNE} over the ground under it. */
    static boolean flier(LivingEntity e) {
        if (e instanceof FlyingMob || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss) return true;
        if (e.onGround() || e.isPassenger() || e.isInWater()) return false;
        BlockPos.MutableBlockPos at = e.blockPosition().mutable();
        for (int i = 0; i <= Math.ceil(AIRBORNE); i++) {
            if (!e.level().getBlockState(at).getCollisionShape(e.level(), at).isEmpty()) return false;
            at.move(0, -1, 0);
        }
        return true;
    }

    /** The move he should start now from {@code options} (all in reach and cooled): the one that best answers the moment. */
    public static MobMoves.Move move(CompanionEntity peter, List<MobMoves.Move> options, LivingEntity target) {
        Moment m = moment(peter, target);
        MobMoves.Move best = null;
        int bestScore = Integer.MIN_VALUE;
        for (MobMoves.Move move : options) {
            if (SUPPORT.contains(move.id()) && options.size() > 1) continue;
            int score = (move.signature() ? 3 : 2) + (m.crowd && area(move) ? 4 : 0) + (m.flier && reaching(move) ? 4 : 0)
                    // Not the same blow twice running when another is there.
                    + (move.id().equals(peter.lastMove) ? -1 : 0) + peter.getRandom().nextInt(2);
            if (score > bestScore) { best = move; bestScore = score; }
        }
        return best != null ? best : options.getFirst();
    }

    // ------------------------------------------------------------------
    // Mending
    // ------------------------------------------------------------------

    /**
     * Who he should mend now, or null: the friend near him lowest under {@link #MEND_AT} (or himself under
     * {@link #SAVE_AT}), at most once every {@link #MEND_EVERY}. A friend with a healer beside them (Claire, a
     * Regeneration player, their own Regeneration) is left to them unless their life is in it ({@link #SAVE_AT}).
     */
    public static @Nullable LivingEntity mendee(CompanionEntity peter) {
        if (peter.role() != CompanionEntity.Role.PETER || peter.tickCount - peter.mendedAt < MEND_EVERY
                || com.jayptucker.heroesevolved.gifted.GuardianDown.down(peter)) return null;
        LivingEntity worst = null;
        float worstShare = MEND_AT;
        if (share(peter) < SAVE_AT) { worst = peter; worstShare = share(peter); }
        for (Player p : friends(peter)) {
            if (p.isCreative()) continue;
            float s = share(p);
            if (s >= worstShare || s >= SAVE_AT && tended(peter, p)) continue;
            worst = p;
            worstShare = s;
        }
        return worst;
    }

    /**
     * Mends {@link #mendee} if they are within {@link #MEND_REACH}: Claire's healing, his own, as Blood Mend (it closes
     * his own wounds and sends a blood thread to each friend within 6 blocks). True if he began.
     */
    public static boolean mend(CompanionEntity peter, GiftedMob g) {
        LivingEntity who = mendee(peter);
        if (who == null || who != peter && who.distanceToSqr(peter) > MEND_REACH * MEND_REACH || g.cooling("blood_mend")
                || com.jayptucker.heroesevolved.dampener.Dampening.dampened(peter)) return false;
        MobMoves.Move mend = MobMoves.byId("blood_mend");
        if (mend == null) return false;
        peter.why = Why.MEND;
        g.imprint(ModAbilities.REGENERATION_ID, null);
        g.start(mend, who);
        peter.mendedAt = peter.tickCount;
        return true;
    }

    private static float share(LivingEntity e) { return e.getHealth() / Math.max(1, e.getMaxHealth()); }

    /** Whether a healer is beside {@code friend}: Claire on her feet, or a player with Regeneration (them too). */
    static boolean tended(CompanionEntity peter, Player friend) {
        AABB box = friend.getBoundingBox().inflate(TENDED);
        for (CompanionEntity c : peter.level().getEntitiesOfClass(CompanionEntity.class, box, c -> c.role() == CompanionEntity.Role.CLAIRE))
            if (!c.isSleeping() && !com.jayptucker.heroesevolved.gifted.GuardianDown.down(c) && c.distanceToSqr(friend) <= TENDED * TENDED) return true;
        for (Player p : peter.level().getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isSpectator()))
            if (p.distanceToSqr(friend) <= TENDED * TENDED && ModAbilities.REGENERATION_ID.equals(GiftedMobs.powerOf(p))) return true;
        return false;
    }

    // ------------------------------------------------------------------
    // Locks and dangers
    // ------------------------------------------------------------------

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
     * that answers it and answers it, never placing or breaking a block. True if he did. Claire's healing, his own,
     * answers none of these by itself (December 20, 2026): it mends the wound, so a friend with no answering power near
     * still can't be saved by him, as before.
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
                // His own healing closes wounds ({@link #mend}); it doesn't put out a fire or give air. A friend's can.
                if (p.from() == null && p.power().equals(ModAbilities.REGENERATION_ID)) continue;
                if (!Danger.answers(p.power().getPath(), peril)) continue;
                peter.why = Why.DANGER;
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
     * The powers he can copy now, in the order a tie goes: his leader's, his friends' within {@link #NEAR} (nearest
     * first), the foe's own, then his own ({@link #HIS}). A power two of them share is taken from the first, so a friend
     * with the foe's power is the one it comes from. Only powers the gifted kits can cast, never Mimicry, and never from
     * someone he can't see as they are: invisible, hidden by a force field or shapeshifted.
     */
    static List<Pick> near(CompanionEntity peter, @Nullable LivingEntity foe) {
        List<Pick> out = new ArrayList<>();
        ServerPlayer lead = peter.leaderPlayer();
        if (lead != null && lead.level() == peter.level() && lead.distanceToSqr(peter) <= NEAR * NEAR && !unseen(lead))
            add(out, GiftedMobs.powerOf(lead), lead);
        for (Player p : friends(peter)) if (p != lead && !unseen(p)) add(out, GiftedMobs.powerOf(p), p);
        if (foe != null && !foe.isInvisible()) add(out, GiftedMobs.powerOf(foe), foe);
        for (ResourceLocation own : HIS) add(out, own, null);
        return out;
    }

    /** Someone whose power he can't read: invisible, hidden in a force field, or in another shape. */
    static boolean unseen(Player p) {
        return p.isInvisible() || p instanceof ServerPlayer sp && (com.jayptucker.heroesevolved.company.CompanyAttention.hidden(sp)
                || com.jayptucker.heroesevolved.shapeshift.ShapeshiftService.morphed(sp));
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
    static List<Player> friends(CompanionEntity peter) {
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
