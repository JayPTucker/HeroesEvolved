package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * What Space-Time's tree does to the moves themselves ({@link TimeNodes} has the skills that are moves of their own): who is held in
 * stopped time and how their blows wait, Still Point's free folds, Compound Interest, Behind You, Foreknowledge, Shared Hour, the
 * Stasis Seal, Fast Forward and Era's End.
 *
 * <p>Stopped time is one idea throughout: a creature held by Freeze, by an open hand, by a Stasis Seal or because its second was just
 * taken ({@link Seconds}) stores the blows its holder lands ({@link TimeStopService#storeImpact}) and feels them all when it is let go.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SpaceTimeSkills {
    public static final String STILL_POINT = TimeNodes.id("still_point"), COMPOUND = TimeNodes.id("compound_interest"),
            BEHIND_YOU = TimeNodes.id("behind_you"), FOREKNOWLEDGE = TimeNodes.id("foreknowledge"), SHARED_HOUR = TimeNodes.id("shared_hour"),
            RETURN_TO_SENDER = TimeNodes.id("return_to_sender"), ERAS_END = TimeNodes.id("eras_end");
    /** Free folds Still Point gives each Still World. */
    public static final int FREE_FOLDS = 3;

    private record Hold(UUID owner, long until, int ticks) {}
    private record Seal(ServerPlayer owner, ServerLevel level, Vec3 center, double radius, long until,
                        Map<Projectile, Vec3> shots, Set<UUID> touched) {}
    private record Homing(ServerPlayer owner, Projectile shot, LivingEntity target, long until) {}
    private record Blow(UUID who, long at, float amount) {}
    private record Marks(Set<UUID> targets, long until) {}
    private record Behind(UUID target, long until) {}

    /** Creatures stopped by a touch, a seal or a run of folds (an open hand keeps its own single target). */
    private static final Map<UUID, Hold> HELD = new HashMap<>();
    /** Whether anyone is held this way: the cheap question {@link TemporalMobTime#anyoneHeld} asks. */
    public static boolean anyHold() { return !HELD.isEmpty(); }
    private static final Map<UUID, Integer> FOLDS = new HashMap<>();
    /** When Still Point last gave its folds: at most once every {@link #STILL_POINT_EVERY} ticks. */
    private static final Map<UUID, Long> FOLDS_GIVEN = new HashMap<>();
    /** Still World's own cooldown, so a cheap Between Seconds pressed again and again can't refill the free folds. */
    public static final int STILL_POINT_EVERY = 200;
    private static final Map<UUID, Seal> SEALS = new HashMap<>();
    private static final List<Homing> HOMING = new ArrayList<>();
    private static final Map<UUID, Behind> BEHIND = new HashMap<>();
    /** Who hurt each traveller recently (Foreknowledge), and the blows each traveller landed (Era's End). */
    private static final Map<UUID, Deque<Blow>> HURT_BY = new HashMap<>(), DEALT = new HashMap<>();
    private static final Map<UUID, Marks> MARKS = new HashMap<>();
    private static boolean replaying;

    private SpaceTimeSkills() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
    private static long now(MinecraftServer server) { return server.overworld().getGameTime(); }
    private static boolean hostile(ServerPlayer p, LivingEntity t) {
        return ExpansionSkills.hostile(p, t);
    }

    /** The tree's one foe rule, for the skills that live in their own classes (Stopped Clock, Shortcut, Take It Back). */
    static boolean hostileTo(ServerPlayer p, LivingEntity t) { return hostile(p, t); }

    /** Holds a creature in stopped time for {@code ticks}: the shared hold, for the skills in their own classes. */
    static void holdFor(ServerPlayer owner, LivingEntity target, int ticks) { hold(owner, target, ticks); }

    /** A shot that curves onto {@code mark} for two seconds (Return to Sender's homing). */
    static void home(ServerPlayer owner, Projectile shot, LivingEntity mark) { HOMING.add(new Homing(owner, shot, mark, now(owner) + 40)); }

    // ------------------------------------------------------------------
    // Held creatures: the one rule every stop shares
    // ------------------------------------------------------------------

    /** Who holds this creature by a touch, a seal or a run of folds, or null. */
    public static UUID holder(Entity entity) {
        if (HELD.isEmpty()) return null;
        Hold hold = HELD.get(entity.getUUID());
        return hold == null ? null : hold.owner;
    }

    /** For exactly {@code ticks}: whoever calls it has asked {@link OwnClock#hold} (or, for a Super, {@code superHold}) how long it may be. */
    static void hold(ServerPlayer owner, LivingEntity target, int ticks) {
        long until = now(owner) + ticks;
        HELD.merge(target.getUUID(), new Hold(owner.getUUID(), until, ticks),
                (old, fresh) -> old.owner.equals(fresh.owner) && old.until > fresh.until ? old : fresh);
        target.setDeltaMovement(Vec3.ZERO); target.hurtMarked = true;
        TimeGeometry.stopped(owner.serverLevel(), target, ticks);
    }

    /** Lets a held creature go: the blows its holder stored land at once. */
    static void letGo(MinecraftServer server, LivingEntity target) {
        Hold hold = HELD.remove(target.getUUID());
        if (hold != null) TimeStopService.release(server, hold.owner, target);
    }

    // ------------------------------------------------------------------
    // Stillness
    // ------------------------------------------------------------------

    /**
     * Still Point: a Still World, or Between Seconds started from its key, gives three folds that cost nothing. (Between
     * Seconds since 1.3, so the node does something from Level 1; it used to wait for Still World at 6.)
     */
    public static void stillWorldStarted(ServerPlayer p) {
        if (!has(p, STILL_POINT)) return;
        long now = p.serverLevel().getGameTime();
        if (now - FOLDS_GIVEN.getOrDefault(p.getUUID(), -1000L) < STILL_POINT_EVERY) return;
        FOLDS_GIVEN.put(p.getUUID(), now);
        FOLDS.put(p.getUUID(), FREE_FOLDS);
    }

    /** Is time held for this traveller, stopped or slowed, so Still Point's folds still count? */
    static boolean holdingTime(ServerPlayer p) {
        return TimeStopService.hasActiveField(p) || TimeSlowService.hasActiveField(p);
    }

    public static boolean freeFold(ServerPlayer p) {
        return FOLDS.getOrDefault(p.getUUID(), 0) > 0 && holdingTime(p);
    }

    /** Compound Interest: each stored blow adds a tenth to them all, up to 60%. */
    public static float compound(boolean learned, int hits) {
        return learned ? 1 + Math.min(.6F, .1F * hits) : 1;
    }

    public static float storeCap(ServerPlayer owner, LivingEntity target) {
        float cap = target instanceof ServerPlayer ? 12 : 40;
        return has(owner, COMPOUND) ? cap * 1.5F : cap;
    }

    /**
     * Stasis Seal: a sphere of stopped time where you aim. Shots that fly in hang frozen, your own as well (so it can be filled and
     * thrown all at once), and creatures that walk in stop for two seconds, once each.
     */
    static boolean seal(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        var hit = level.clip(new ClipContext(eye, eye.add(look.scale(TimeGeometry.SEAL_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double radius = TimeGeometry.SEAL_WIDE;
        Vec3 center = hit.getType() == HitResult.Type.BLOCK
                ? hit.getLocation().subtract(look.scale(Math.min(radius * .6, eye.distanceTo(hit.getLocation()) * .5)))
                : eye.add(look.scale(12));
        Seal old = SEALS.put(p.getUUID(), new Seal(p, level, center, radius, now(p) + TimeGeometry.SEAL_TICKS, new LinkedHashMap<>(), new HashSet<>()));
        if (old != null) resume(old);
        TimeGeometry.show(level, Piece.TIME_SEAL, center, center, (float) radius, null);
        ArmPosePayload.show(p, ArmPose.TIME_FRAME, 14);
        level.playSound(null, center.x, center.y, center.z, ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, .7F, 1.35F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, .6F);
        return true;
    }

    public static boolean sealing(ServerPlayer p) { return SEALS.containsKey(p.getUUID()); }

    /** The seal thrown: everything inside flies where you look. Free (a follow-up). */
    static boolean throwSeal(ServerPlayer p) {
        Seal seal = SEALS.remove(p.getUUID());
        if (seal == null) return false;
        boolean sender = has(p, RETURN_TO_SENDER);
        Vec3 aim = p.getLookAngle().normalize();
        LivingEntity mark = sender ? Targeting.livingEntityInSight(p, 48, t -> hostile(p, t)) : null;
        for (var entry : seal.shots.entrySet()) {
            Projectile shot = entry.getKey();
            if (shot.isRemoved()) continue;
            shot.setNoGravity(false);
            Vec3 from = shot.position(), heading = aim;
            if (mark != null) heading = mark.getBoundingBox().getCenter().subtract(from).normalize();
            if (sender) shot.setOwner(p);
            shot.setDeltaMovement(heading.scale(entry.getValue().length() * (sender ? 1.5 : 1) + .5));
            shot.hurtMarked = true;
            if (mark != null) HOMING.add(new Homing(p, shot, mark, now(p) + 40));
        }
        MinecraftServer server = p.getServer();
        for (UUID id : seal.touched) {
            Hold hold = HELD.get(id);
            if (hold == null || !hold.owner.equals(p.getUUID())) continue;
            if (seal.level.getEntity(id) instanceof LivingEntity creature && creature.isAlive()) {
                letGo(server, creature);
                push(creature, aim.scale(1.4).add(0, .35, 0));
            } else HELD.remove(id);
        }
        TimeGeometry.show(seal.level, Piece.TIME_SEAL_BREAK, seal.center, seal.center.add(aim.scale(6)), (float) seal.radius, null);
        ArmPosePayload.show(p, ArmPose.TIME_THROW, 12);
        seal.level.playSound(null, seal.center.x, seal.center.y, seal.center.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1, .7F);
        seal.level.playSound(null, seal.center.x, seal.center.y, seal.center.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .6F, 1.4F);
        return true;
    }

    /** A seal that ran out lets its shots go on as they were. */
    private static void resume(Seal seal) {
        for (var entry : seal.shots.entrySet()) {
            Projectile shot = entry.getKey();
            if (shot.isRemoved()) continue;
            shot.setNoGravity(false); shot.setDeltaMovement(entry.getValue()); shot.hurtMarked = true;
        }
    }

    private static void tickSeal(Seal seal, long now) {
        ServerPlayer p = seal.owner;
        AABB box = new AABB(seal.center, seal.center).inflate(seal.radius);
        double r2 = seal.radius * seal.radius;
        for (Projectile shot : seal.level.getEntitiesOfClass(Projectile.class, box, s -> s.position().distanceToSqr(seal.center) <= r2)) {
            if (seal.shots.size() >= TimeGeometry.SEAL_SHOTS) break;
            seal.shots.computeIfAbsent(shot, Projectile::getDeltaMovement);
            shot.setDeltaMovement(Vec3.ZERO); shot.setNoGravity(true); shot.hurtMarked = true;
        }
        for (LivingEntity creature : seal.level.getEntitiesOfClass(LivingEntity.class, box,
                t -> hostile(p, t) && t.getBoundingBox().getCenter().distanceToSqr(seal.center) <= r2)) {
            if (seal.touched.add(creature.getUUID())) {
                int ticks = OwnClock.hold(creature, TimeGeometry.SEAL_HOLD);
                if (ticks <= 0) { OwnClock.slips(creature); continue; }
                hold(p, creature, ticks);
                seal.level.playSound(null, creature.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, .8F, .5F);
            }
        }
        if (now % 10 == 0) TimeGeometry.show(seal.level, Piece.TIME_SEAL, seal.center, seal.center, (float) seal.radius, null);
    }

    // ------------------------------------------------------------------
    // Wayfinder
    // ------------------------------------------------------------------

    /** The foe a fold of {@code reach} blocks would come out behind, or null. */
    static LivingEntity behindAimed(ServerPlayer p, double reach) { return Targeting.livingEntityInSight(p, reach, t -> hostile(p, t)); }

    /** The spot just behind {@code target}, or round the far side of it when its back is to a wall; null when neither is safe. */
    static Vec3 behindSpot(ServerPlayer p, LivingEntity target) {
        Vec3 spot = TimeGeometry.behind(target);
        if (SpaceTimeService.safe(p, spot)) return spot;
        spot = target.position().add(target.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(TimeGeometry.BEHIND));
        return SpaceTimeService.safe(p, spot) ? spot : null;
    }

    /** Behind You: they have just stepped out behind this one, and their next blow on it is the one it never sees. */
    static void cameOutBehind(ServerPlayer p, LivingEntity target) {
        if (has(p, BEHIND_YOU)) BEHIND.put(p.getUUID(), new Behind(target.getUUID(), now(p) + TimeGeometry.BEHIND_TICKS));
    }

    /** Everything Fold Space sets off once you've moved: Still Point's count and Snap Shut. */
    public static void folded(ServerPlayer p, Vec3 from, Vec3 to, boolean free, List<? extends Entity> carried) {
        com.jayptucker.heroesevolved.amplify.AmpHooks.folded(p, from, to);
        if (free) {
            FOLDS.computeIfPresent(p.getUUID(), (k, n) -> n > 1 ? n - 1 : null);
            p.displayClientMessage(Component.translatable("time.heroesevolved.still_point", FOLDS.getOrDefault(p.getUUID(), 0)), true);
        }
        if (TimeMoves.has(p, "snap_shut")) Folds.snapShut(p, from, to, carried);
    }

    // ------------------------------------------------------------------
    // Historian
    // ------------------------------------------------------------------

    /** Foreknowledge: after undoing {@code ticks} of time, you remember who hurt you in them. */
    public static void remember(ServerPlayer p, int ticks) {
        Deque<Blow> blows = HURT_BY.remove(p.getUUID());
        if (!has(p, FOREKNOWLEDGE) || blows == null) return;
        long cutoff = now(p) - ticks - 5;
        Set<UUID> who = new HashSet<>();
        for (Blow b : blows) if (b.at >= cutoff) who.add(b.who);
        if (who.isEmpty()) return;
        MARKS.put(p.getUUID(), new Marks(who, now(p) + TimeGeometry.MARK_TICKS));
        p.displayClientMessage(Component.translatable("time.heroesevolved.foreknowledge", who.size()), true);
        showMarks(p, MARKS.get(p.getUUID()));
    }

    public static boolean marked(ServerPlayer p, Entity target) {
        Marks m = MARKS.get(p.getUUID());
        return m != null && m.targets.contains(target.getUUID());
    }

    private static void showMarks(ServerPlayer p, Marks marks) {
        for (UUID id : marks.targets)
            if (p.serverLevel().getEntity(id) instanceof LivingEntity t && t.isAlive() && t.distanceToSqr(p) < 96 * 96)
                TimeGeometry.showTo(p, Piece.TIME_MARK, t.position(), t.getEyePosition(), t.getBbHeight(), t);
    }

    /** Shared Hour: Second Chance takes friends near you back their own five seconds too. */
    public static int sharedHour(ServerPlayer p) {
        if (!has(p, SHARED_HOUR)) return 0;
        int carried = 0;
        double r = TimeGeometry.SHARED_RADIUS;
        for (ServerPlayer friend : p.serverLevel().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(r),
                f -> f != p && f.isAlive() && !f.isSpectator() && f.distanceToSqr(p) <= r * r && ExpansionSkills.friendly(p, f))) {
            if (SpaceTimeService.rewindPersonal(friend)) carried++;
        }
        if (carried > 0) TemporalStoryService.reach(p, TemporalStoryService.RESCUE);
        return carried;
    }

    /**
     * Fast Forward: wind a creature's clock five seconds ahead. Aimed at nothing, the years pass for the plants and young
     * animals around you instead.
     */
    static boolean fastForward(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        LivingEntity aimed = Targeting.livingEntityInSight(p, TimeGeometry.FORWARD_RANGE,
                t -> t != p && t.isAlive());
        ArmPosePayload.show(p, ArmPose.TIME_TURN, 14);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.6F);
        level.playSound(null, p.blockPosition(), ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .5F, 1.6F);
        if (aimed == null) return grow(p);
        List<LivingEntity> reached = new ArrayList<>(List.of(aimed));
        reached.addAll(level.getEntitiesOfClass(LivingEntity.class, aimed.getBoundingBox().inflate(TimeGeometry.ERA_SPREAD),
                t -> t != aimed && t != p && t.isAlive() && Targeting.reachSqr(t, aimed) <= TimeGeometry.ERA_SPREAD * TimeGeometry.ERA_SPREAD).stream().limit(12).toList());
        int done = 0;
        for (LivingEntity t : reached) {
            if (hostile(p, t)) { forwardEnemy(p, t); done++; }
            else if (ExpansionSkills.friendly(p, t)) { forwardFriend(p, t); done++; }
        }
        return done > 0;
    }

    static void forwardEnemy(ServerPlayer p, LivingEntity t) {
        ServerLevel level = p.serverLevel();
        int span = TimeGeometry.FORWARD_TICKS;
        // The next five seconds of burning, poison and wither, all at once.
        float burn = Math.min(t.getRemainingFireTicks(), span) / 20F;
        float rot = 0;
        MobEffectInstance poison = t.getEffect(MobEffects.POISON), wither = t.getEffect(MobEffects.WITHER);
        if (poison != null) rot += Math.min(poison.getDuration(), span) / (float) Math.max(1, 25 >> poison.getAmplifier());
        if (wither != null) rot += Math.min(wither.getDuration(), span) / (float) Math.max(1, 40 >> wither.getAmplifier());
        if (t.getRemainingFireTicks() > 0) t.setRemainingFireTicks(Math.max(0, t.getRemainingFireTicks() - span));
        advance(t, span, null);
        if (burn + rot > 0) {
            // Not one of your blows: Era's End shouldn't replay it.
            replaying = true;
            try {
                t.invulnerableTime = 0;
                t.hurt(PowerDamage.of(p), burn + rot);
            } finally { replaying = false; }
        }
        // A creature held in stopped time takes its stored blows now.
        if (p.getUUID().equals(SpaceTimeService.holder(t))) {
            if (!SpaceTimeService.releaseTarget(p, t)) letGo(p.getServer(), t);
        }
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, span, 1));
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, span, 0));
        if (has(p, ERAS_END)) replay(p, t);
        TimeGeometry.show(level, Piece.TIME_FORWARD, t.position(), t.getEyePosition(), 1, t);
    }

    static void forwardFriend(ServerPlayer p, LivingEntity t) {
        int span = TimeGeometry.FORWARD_TICKS;
        MobEffectInstance regen = t.getEffect(MobEffects.REGENERATION);
        if (regen != null) t.heal(Math.min(regen.getDuration(), span) / (float) Math.max(1, 50 >> regen.getAmplifier()));
        // Their harmful effects (and fire) run five seconds closer to ending, without hurting them.
        if (t.getRemainingFireTicks() > 0) t.setRemainingFireTicks(Math.max(0, t.getRemainingFireTicks() - span));
        advance(t, span, MobEffectCategory.HARMFUL);
        if (regen != null) advance(t, span, MobEffectCategory.BENEFICIAL, MobEffects.REGENERATION);
        TimeGeometry.show(p.serverLevel(), Piece.TIME_FORWARD, t.position(), t.getEyePosition(), 1 + TimeGeometry.FRIEND, t);
    }

    /** Runs effects {@code ticks} closer to ending: all of them, or one category, or only the listed effects. */
    @SafeVarargs
    private static void advance(LivingEntity t, int ticks, MobEffectCategory only, Holder<MobEffect>... effects) {
        for (MobEffectInstance e : List.copyOf(t.getActiveEffects())) {
            if (only != null && e.getEffect().value().getCategory() != only) continue;
            if (effects.length > 0 && !List.of(effects).contains(e.getEffect())) continue;
            if (e.isInfiniteDuration()) continue;
            t.removeEffect(e.getEffect());
            if (e.getDuration() > ticks)
                t.addEffect(new MobEffectInstance(e.getEffect(), e.getDuration() - ticks, e.getAmplifier(), e.isAmbient(), e.isVisible(), e.showIcon()));
        }
    }

    /** Era's End: every blow you landed on it in the last five seconds comes back at half strength. */
    private static void replay(ServerPlayer p, LivingEntity t) {
        Deque<Blow> dealt = DEALT.get(p.getUUID());
        if (dealt == null) return;
        long cutoff = now(p) - TimeGeometry.FORWARD_TICKS;
        float total = 0; int n = 0;
        for (Iterator<Blow> it = dealt.iterator(); it.hasNext(); ) {
            Blow b = it.next();
            if (b.who.equals(t.getUUID()) && b.at >= cutoff) {
                total += b.amount * .5F;
                Vec3 at = t.getBoundingBox().getCenter();
                double ang = n * 2.1;
                TimeGeometry.show(p.serverLevel(), Piece.TIME_CUT, at.add(Math.cos(ang) * 1.2, .2, Math.sin(ang) * 1.2), at,
                        1 + TimeGeometry.REPLAY, null, 2 + n * 2);
                n++;
                it.remove();
            }
        }
        if (total <= 0) return;
        replaying = true;
        try {
            t.invulnerableTime = 0;
            t.hurt(p.damageSources().playerAttack(p), total);
        } finally { replaying = false; }
    }

    /** Fast Forward with nothing aimed: crops, saplings and young animals within five blocks grow up. */
    private static boolean grow(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int radius = TimeGeometry.GROWTH_WIDE, calls = 0;
        BlockPos origin = p.blockPosition();
        for (int pass = 0; pass < 20 && calls < 600; pass++)
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -1, -radius), origin.offset(radius, 2, radius))) {
                if (level.random.nextInt(4) != 0) continue;
                var state = level.getBlockState(pos);
                // A probe, many times a press: never a break event (it recorded every crop as broken).
                if (!state.isRandomlyTicking() || !WorldMutationPolicy.mayAffect(p, level, pos)) continue;
                state.randomTick(level, pos.immutable(), level.random);
                calls++;
            }
        for (AgeableMob young : level.getEntitiesOfClass(AgeableMob.class, p.getBoundingBox().inflate(radius), AgeableMob::isBaby)) young.setAge(0);
        TimeGeometry.show(level, Piece.TIME_FORWARD, p.position(), p.getEyePosition(), TimeGeometry.GROWTH + radius, null);
        return true;
    }

    // ------------------------------------------------------------------
    // Events
    // ------------------------------------------------------------------

    /**
     * Runs before stopped time stores a blow, so what is stored already includes these bonuses: Behind You, Foreknowledge's
     * marks; and it records the blows Foreknowledge and Era's End remember.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void damage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;
        Entity source = event.getSource().getEntity();
        if (target instanceof ServerPlayer victim && source instanceof LivingEntity attacker && attacker != victim
                && SpaceTimeService.awakened(victim) && has(victim, FOREKNOWLEDGE))
            record(HURT_BY, victim, attacker.getUUID(), 0, 300);
        if (!(source instanceof ServerPlayer p) || source == target || replaying) return;
        Behind b = BEHIND.get(p.getUUID());
        if (b != null && b.target.equals(target.getUUID()) && event.getSource().getDirectEntity() == p) {
            BEHIND.remove(p.getUUID());
            event.setAmount(event.getAmount() * (TimeStopService.isStopped(target) ? 2 : 1.5F));
            TimeGeometry.show(p.serverLevel(), Piece.TIME_CUT, p.getEyePosition(), target.getBoundingBox().getCenter(), 1, null);
            p.serverLevel().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1, 1.3F);
        }
        if (marked(p, target)) event.setAmount(event.getAmount() * 1.3F);
        if (has(p, ERAS_END)) record(DEALT, p, target.getUUID(), event.getAmount(), TimeGeometry.FORWARD_TICKS);
    }

    private static void record(Map<UUID, Deque<Blow>> into, ServerPlayer p, UUID who, float amount, int keep) {
        long now = now(p);
        Deque<Blow> blows = into.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        blows.addLast(new Blow(who, now, amount));
        while (blows.size() > 32 || !blows.isEmpty() && blows.getFirst().at < now - keep) blows.removeFirst();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        long now = now(server);
        List<Map.Entry<UUID, Hold>> expired = new ArrayList<>();
        for (var it = HELD.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            if (now < entry.getValue().until) continue;
            it.remove();
            expired.add(entry);
        }
        // Released after the loop: a released blow can kill, and a death lets go of what the dead held.
        for (var entry : expired) freeOne(server, entry.getValue().owner, entry.getKey());
        if (now % 10 == 0 && !HELD.isEmpty())
            for (ServerLevel level : server.getAllLevels())
                for (var entry : HELD.entrySet())
                    if (level.getEntity(entry.getKey()) instanceof LivingEntity t)
                        TimeGeometry.stopped(level, t, (int) (entry.getValue().until - now), entry.getValue().ticks);
        FOLDS.keySet().removeIf(id -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            return p == null || !holdingTime(p);
        });
        for (Seal seal : List.copyOf(SEALS.values())) {
            ServerPlayer p = seal.owner;
            if (now >= seal.until || !p.isAlive() || p.isRemoved() || p.level() != seal.level) {
                SEALS.remove(p.getUUID());
                resume(seal);
                continue;
            }
            tickSeal(seal, now);
        }
        HOMING.removeIf(h -> {
            if (now >= h.until || h.shot.isRemoved() || !h.target.isAlive() || h.shot.level() != h.target.level()) return true;
            Vec3 v = h.shot.getDeltaMovement();
            Vec3 want = h.target.getBoundingBox().getCenter().subtract(h.shot.position()).normalize().scale(Math.max(.6, v.length()));
            h.shot.setDeltaMovement(v.lerp(want, .35)); h.shot.hurtMarked = true;
            return false;
        });
        BEHIND.values().removeIf(b -> now >= b.until);
        MARKS.entrySet().removeIf(e -> now >= e.getValue().until);
        if (now % 10 == 0) for (var e : MARKS.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null) showMarks(p, e.getValue());
        }
        if (now % 100 == 0) {
            HURT_BY.values().removeIf(d -> d.isEmpty() || d.getLast().at < now - 300);
            DEALT.values().removeIf(d -> d.isEmpty() || d.getLast().at < now - TimeGeometry.FORWARD_TICKS);
        }
    }

    private static void push(Entity target, Vec3 velocity) {
        target.setDeltaMovement(velocity); target.hurtMarked = true;
        if (target instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    /** Ends what a traveller is doing (death, logout, a new world, losing the power): what they held goes free, and its blows land. */
    public static void drop(ServerPlayer p) {
        UUID id = p.getUUID();
        Seal seal = SEALS.remove(id);
        if (seal != null) resume(seal);
        FOLDS.remove(id); BEHIND.remove(id);
        MinecraftServer server = p.getServer();
        List<UUID> freed = new ArrayList<>();
        for (var it = HELD.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            if (!entry.getValue().owner.equals(id)) continue;
            it.remove();
            freed.add(entry.getKey());
        }
        HELD.remove(id);
        HOMING.removeIf(h -> h.owner == p);
        StoppedClock.forget(p);
        Shortcut.forget(p);
        if (server != null) for (UUID held : freed) freeOne(server, id, held);
    }

    private static void freeOne(MinecraftServer server, UUID owner, UUID held) {
        for (ServerLevel level : server.getAllLevels())
            if (level.getEntity(held) instanceof LivingEntity t) { TimeStopService.release(server, owner, t); return; }
    }

    public static void clear() {
        SEALS.values().forEach(SpaceTimeSkills::resume);
        SEALS.clear(); HELD.clear(); FOLDS.clear(); FOLDS_GIVEN.clear(); HOMING.clear(); BEHIND.clear();
        HURT_BY.clear(); DEALT.clear(); MARKS.clear();
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { clear(); }
}
