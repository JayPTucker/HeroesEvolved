package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.TimeGhostPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Fold Space. Tapped, it puts them where they look at once, as it always has: behind whoever they look at, with that one's next
 * second in their hand. Kept down, they are there only faintly until they let go. At a sprint it is three short folds, foe to foe;
 * sneaking, friends come too; right after a dodge it is back to where they were a second ago.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Folds {
    /** How long they can stand somewhere faintly, and how far a run of folds looks for its first foe and for each after it. */
    public static final int FAINT_MOST = 40;
    static final double RUN_FIRST = 14, RUN_NEXT = 12;
    /** Folds in a run, without Thousand Cuts and with it; and the ticks between them. */
    static final int RUN = 3, RUN_MOST = 12, RUN_STEP = 3;
    /** Short Hop: how near it is, what it costs, and how soon the next. Late Again: how near the ground a fall has to be. */
    static final double HOP = 8;
    static final int HOP_AGAIN = 5, LATE = 20;
    static final double LATE_RADIUS = 3.5;

    /** What a press is going to do, worked out once as it is asked for, so what it costs is what it does. */
    private record Plan(ServerPlayer p, long at, Press how, Vec3 to, LivingEntity behind, List<LivingEntity> run, boolean hop, boolean free, boolean[] used) {
        Plan(ServerPlayer p, long at, Press how, Vec3 to, LivingEntity behind, List<LivingEntity> run, boolean hop, boolean free) { this(p, at, how, to, behind, run, hop, free, new boolean[1]); }
    }
    private static final Map<UUID, Plan> PLANS = new HashMap<>();

    private Folds() {}

    // ---- Where, and what it costs

    public static boolean canUse(AbilityUseContext c) { return plan(c) != null; }

    private static Plan current(ServerPlayer p) {
        Plan plan = PLANS.get(p.getUUID());
        return plan != null && plan.p == p && plan.at == now(p) ? plan : null;
    }

    private static Plan plan(AbilityUseContext c) {
        ServerPlayer p = c.player();
        PLANS.remove(p.getUUID());
        if (p.isPassenger() || !TimeMoves.free(p)) return null;
        Plan plan = plan(p, c.abilityLevel(), TimeMoves.how(c));
        if (plan != null) PLANS.put(p.getUUID(), plan);
        return plan;
    }

    private static Plan plan(ServerPlayer p, int tier, Press how) {
        if (how == Press.DODGE) {
            SpaceTimeService.Past past = SpaceTimeService.past(p, 20);
            if (past != null && past.position().distanceToSqr(p.position()) > 1 && SpaceTimeService.safe(p, past.position()))
                return new Plan(p, now(p), how, past.position(), null, List.of(), false, SpaceTimeSkills.freeFold(p));
            how = Press.TAP;
        }
        if (how == Press.SPRINT) {
            List<LivingEntity> run = run(p);
            if (!run.isEmpty()) return new Plan(p, now(p), how, p.position(), null, run, false, SpaceTimeSkills.freeFold(p));
            how = Press.TAP;
        }
        LivingEntity behind = how == Press.SNEAK ? null : SpaceTimeSkills.behindAimed(p, reach(p, tier));
        Vec3 to = destination(p, tier, behind);
        if (to == null || !p.serverLevel().noCollision(p, p.getBoundingBox().move(to.subtract(p.position())))) return null;
        if (behind != null && SpaceTimeSkills.behindSpot(p, behind) == null) behind = null;
        boolean hop = TimeMoves.has(p, "short_hop") && to.distanceToSqr(p.position()) <= HOP * HOP;
        return new Plan(p, now(p), how, to, behind, List.of(), hop, SpaceTimeSkills.freeFold(p));
    }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
    private static double reach(ServerPlayer p, int tier) { return (int) (SpaceTimeService.blinkRange(tier) * com.jayptucker.heroesevolved.amplify.Amplification.reach(p)); }

    /** Whether this press is one of Still Point's. The plan remembers: by the time its recovery is asked for, the count has gone down. */
    public static boolean free(ServerPlayer p) {
        Plan plan = current(p);
        return plan != null ? plan.free : SpaceTimeSkills.freeFold(p);
    }

    /** The base price, before the table: a run is two folds' worth, a hop half of one, and Still Point's cost nothing. */
    public static int cost(ServerPlayer p, int base) {
        if (free(p)) return 0;
        Plan plan = current(p);
        return plan == null ? base : !plan.run.isEmpty() ? base * 2 : plan.hop ? base / 2 : base;
    }
    public static int cooldown(ServerPlayer p, int base) {
        if (free(p)) return 0;
        Plan plan = current(p);
        return plan == null ? base : !plan.run.isEmpty() ? base * 2 : plan.hop ? Math.min(base, HOP_AGAIN) : base;
    }
    /** And a little more for every block of the way ({@code per_block} in the table), as it always has. */
    public static int travel(ServerPlayer p, int tier, String id) {
        if (free(p)) return 0;
        Plan plan = current(p);
        if (plan != null && !plan.run.isEmpty()) return 0;
        Vec3 to = plan != null ? plan.to : destination(p, tier, SpaceTimeSkills.behindAimed(p, reach(p, tier)));
        if (to == null) return 0;
        double each = PowerBalance.perBlock(id, .3) * PowerBalance.costScale() * (plan != null && plan.hop ? .5 : 1);
        return (int) Math.round(each * p.position().distanceTo(to));
    }

    /** Where a fold would land right now, or null: behind whoever they look at, on what they look at, on a ledge beside it, or in the air. */
    static Vec3 destination(ServerPlayer p, int tier, LivingEntity behind) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle().normalize();
        int most = (int) reach(p, tier);
        for (int d = 1; d <= most; d++) if (!level.hasChunkAt(BlockPos.containing(eye.add(look.scale(d))))) { most = d - 1; break; }
        if (most < 2) return null;
        Vec3 back = behind == null ? null : SpaceTimeSkills.behindSpot(p, behind);
        if (back != null) return back;
        // The first solid block on the way: stand on top of what you look at, never somewhere below it.
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(most)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        boolean struck = hit.getType() == HitResult.Type.BLOCK;
        Vec3 to = struck ? landing(level, p, hit.getBlockPos()) : null;
        // Nothing to stand on under the crosshair, looking up: the ledge beside it, if one is close (FoldAim).
        if (to == null) to = FoldAim.ledge(p, struck ? Math.min(most, eye.distanceTo(hit.getLocation()) + FoldAim.MOST) : most);
        // No headroom there: back along the way they look. Looking into open air is how to get out of a fall, or over a gap.
        if (to == null) for (double d = struck ? Math.max(0, eye.distanceTo(hit.getLocation()) - .8) : most; d >= 2; d -= .5) {
            Vec3 at = p.position().add(look.scale(d));
            if (SpaceTimeService.safe(p, at)) return at;
        }
        return to;
    }

    private static Vec3 landing(ServerLevel level, ServerPlayer p, BlockPos on) {
        if (!level.getBlockState(on).isFaceSturdy(level, on, Direction.UP)) return null;
        Vec3 at = Vec3.atBottomCenterOf(on.above());
        return SpaceTimeService.safe(p, at) ? at : null;
    }

    // ---- The press

    public static boolean press(AbilityUseContext c) {
        Plan plan = current(c.player());
        // Kept for the rest of the tick: what it costs is asked for before this, and its recovery after. One already used is over.
        if (plan == null || plan.used[0]) plan = plan(c);
        return plan != null && go(plan, c.abilityLevel(), c.modifierHeld() && com.jayptucker.heroesevolved.ability.types.TimeManipulationAbility.openedTier(c) >= 2);
    }

    /** One of the six by name (tests and previews). */
    public static boolean press(ServerPlayer p, Press how, int tier) {
        Plan plan = p.isPassenger() || !TimeMoves.free(p) ? null : plan(p, tier, how);
        return plan != null && go(plan, tier, how == Press.SNEAK);
    }

    private static boolean go(Plan plan, int tier, boolean together) {
        ServerPlayer p = plan.p;
        boolean free = plan.free;
        plan.used[0] = true;
        TimeMoves.used(p, plan.how);
        if (!plan.run.isEmpty()) {
            Casts.start(new Run(p, plan.run, tier));
            SpaceTimeSkills.folded(p, p.position(), p.position(), free, plan.run);
            return true;
        }
        Vec3 from = p.position();
        double fell = late(p) ? p.fallDistance : 0;
        List<LivingEntity> company = together ? SpaceTimeService.company(p) : List.of();
        float[] face = plan.behind != null ? TimeGeometry.facing(plan.to, plan.behind) : new float[] {p.getYRot(), p.getXRot()};
        fold(p, plan.to, face[0], face[1], 1);
        ScreenTintPayload.send(p, 0x50FFFFFF, 4, ScreenTintPayload.Style.FLASH);
        if (!company.isEmpty() && SpaceTimeService.bringAll(p, company, from, plan.to) > 0) TemporalStoryService.reach(p, TemporalStoryService.RESCUE);
        SpaceTimeSkills.folded(p, from, plan.to, free, company);
        if (plan.behind != null) {
            SpaceTimeSkills.cameOutBehind(p, plan.behind);
            // The hand is on its back before it knows they've moved.
            TimeMoves.pose(p, ArmPose.TIME_TAKE, 12);
            Seconds.take(p, plan.behind);
        } else if (plan.how == Press.DODGE) {
            TimeMoves.pose(p, ArmPose.TIME_BLINK, 10);
            for (LivingEntity t : StyleHits.foes(p, from, 8)) TakeItBack.lose(p, t, Signatures.boss(t) ? 10 : 20);
        }
        HangingCuts.fold(p, from, plan.to);
        if (fell > 0) TimeTricks.lateAgain(p, from, fell);
        if (Press.held(p, TimeMoves.Move.FOLD.key)) Casts.start(new Kept(p, from));
        return true;
    }

    /** One fold: gone from there, here, with a still of them left behind and the seam between the two. */
    static void fold(ServerPlayer p, Vec3 to, float yaw, float pitch, double scale) {
        Vec3 from = p.position();
        TimeGhostPayload.echo(p, from, p.yBodyRot, 16, 0);
        TimeMoves.put(p, to, yaw, pitch);
        AbilityEffects.send(p.serverLevel(), Kind.TIME_FOLD, from, to, scale);
        p.serverLevel().playSound(null, to.x, to.y, to.z, ModSounds.TIME_BLINK.get(), net.minecraft.sounds.SoundSource.PLAYERS, .9F, 1);
    }

    /** Whether the ground is less than a second off, at the end of a real fall. */
    private static boolean late(ServerPlayer p) {
        if (p.onGround() || p.fallDistance < 8 || p.isFallFlying() || p.getAbilities().flying) return false;
        double down = Math.max(.6, -p.getDeltaMovement().y), reach = down * LATE + .04 * LATE * LATE;
        return !p.level().noCollision(p, p.getBoundingBox().expandTowards(0, -reach, 0).deflate(.05, 0, .05));
    }

    // ---- Held: there, but only faintly

    /** The key is still down: in {@link Press#HOLD} ticks they are only faintly where they landed. */
    private static final class Kept extends TimeMoves.Moment {
        final Vec3 from;
        Kept(ServerPlayer p, Vec3 from) { super(p); this.from = from; }
        @Override protected boolean tick() {
            if (!Press.held(p, TimeMoves.Move.FOLD.key)) return false;
            if (age < Press.HOLD) return true;
            if (Casts.running(p, TimeMoves.Busy.class) == null) Casts.start(new Faint(p, from));
            return false;
        }
    }

    /** Nothing touches them and they touch nothing. They can turn round. Letting go is being there; crouching is not having gone. */
    static final class Faint extends TimeMoves.Busy {
        final Vec3 at, from;
        final boolean crouched;
        Faint(ServerPlayer p, Vec3 from) {
            super(p);
            at = p.position(); this.from = from; crouched = p.isShiftKeyDown();
            TimeMoves.flag(p, TimeMoves.FAINT, true);
            TimeMoves.pose(p, ArmPose.TIME_FAINT, FAINT_MOST + 2);
            TimeMoves.sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, 1.7F);
        }
        @Override protected boolean tick() {
            if (age > FAINT_MOST || !Press.held(p, TimeMoves.Move.FOLD.key)) return false;
            if (p.isShiftKeyDown() && !crouched) {
                if (SpaceTimeService.safe(p, from)) fold(p, from, p.getYRot(), p.getXRot(), .8);
                return false;
            }
            if (p.position().distanceToSqr(at) > 1e-4) p.teleportTo(level, at.x, at.y, at.z, p.getYRot(), p.getXRot());
            p.setDeltaMovement(Vec3.ZERO);
            p.resetFallDistance();
            // Nobody hunts what they can hardly see.
            if (age % 5 == 1) for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p && !Signatures.boss(m))) mob.setTarget(null);
            return true;
        }
        @Override protected void end() {
            TimeMoves.flag(p, TimeMoves.FAINT, false);
            TimeMoves.unpose(p);
            TimeMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_PLACE, .8F, 1.4F);
        }
    }

    static boolean faint(net.minecraft.world.entity.Entity e) { return e instanceof ServerPlayer p && TimeMoves.flagged(p, TimeMoves.FAINT); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingIncomingDamageEvent event) {
        if (faint(event.getEntity()) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }
    @SubscribeEvent public static void attack(AttackEntityEvent event) { if (faint(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickItem event) { if (faint(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent public static void useBlock(PlayerInteractEvent.RightClickBlock event) { if (faint(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent public static void dig(PlayerInteractEvent.LeftClickBlock event) { if (faint(event.getEntity())) event.setCanceled(true); }

    // ---- At a sprint: foe to foe

    /** Who a run would go through: the foe nearest the way they look, then whoever is nearest that one, and so on. */
    static List<LivingEntity> run(ServerPlayer p) {
        Vec3 look = StyleHits.level(p);
        List<LivingEntity> near = new ArrayList<>(StyleHits.foes(p, p.position(), RUN_FIRST + RUN_NEXT));
        near.removeIf(t -> t instanceof com.jayptucker.heroesevolved.shapeshift.ShapeDecoy);
        LivingEntity first = near.stream().filter(t -> t.distanceTo(p) <= RUN_FIRST && p.hasLineOfSight(t)
                        && t.position().subtract(p.position()).multiply(1, 0, 1).normalize().dot(look) > .5)
                .min(Comparator.comparingDouble(t -> t.distanceTo(p) * (2 - t.position().subtract(p.position()).normalize().dot(look)))).orElse(null);
        if (first == null) return List.of();
        List<LivingEntity> run = new ArrayList<>(List.of(first));
        near.remove(first);
        while (run.size() < RUN) {
            LivingEntity last = run.getLast(), next = next(near, last.position(), run);
            if (next == null) break;
            run.add(next);
        }
        return run;
    }
    private static LivingEntity next(List<LivingEntity> near, Vec3 from, List<LivingEntity> not) {
        return near.stream().filter(t -> t.isAlive() && !not.contains(t) && t.position().distanceToSqr(from) <= RUN_NEXT * RUN_NEXT)
                .min(Comparator.comparingDouble(t -> t.position().distanceToSqr(from))).orElse(null);
    }

    /** Three short folds (Thousand Cuts: as many as there is somebody new for), a second and a blow each, and it all lands together. */
    static final class Run extends TimeMoves.Busy {
        final List<LivingEntity> who, held = new ArrayList<>();
        final Set<LivingEntity> been = new HashSet<>();
        final int tier; final boolean thousand;
        int index;
        Run(ServerPlayer p, List<LivingEntity> who, int tier) {
            super(p);
            this.who = new ArrayList<>(who); this.tier = tier;
            thousand = TimeMoves.has(p, "thousand_cuts") && HiroSword.aims(p);
            // Everyone it will reach stops now: nobody walks out of a moment they are already in.
            TimeMoves.pose(p, ArmPose.TIME_DRAW, 8);
            TimeMoves.sound(p, p.position(), ModSounds.TIME_SLOW_STOP.get(), .8F, 1.25F);
        }
        @Override protected boolean tick() {
            if ((age - 1) % RUN_STEP != 0) return true;
            if (index >= who.size() && thousand && index < RUN_MOST) {
                LivingEntity next = next(StyleHits.foes(p, p.position(), RUN_NEXT), p.position(), who);
                if (next != null) who.add(next);
            }
            if (index >= who.size()) return false;
            LivingEntity t = who.get(index++);
            if (!t.isAlive() || t.level() != level || !been.add(t)) return true;
            Vec3 from = p.position(), spot = SpaceTimeSkills.behindSpot(p, t);
            if (spot == null) spot = t.position().add(from.subtract(t.position()).multiply(1, 0, 1).normalize().scale(TimeGeometry.BEHIND + t.getBbWidth() * .5));
            if (!SpaceTimeService.safe(p, spot)) spot = from;
            float[] face = TimeGeometry.facing(spot, t);
            fold(p, spot, face[0], face[1], .7);
            SpaceTimeSkills.cameOutBehind(p, t);
            if (Seconds.take(p, t)) {
                held.add(t);
                // Kept until the last of them, so they all feel it together.
                for (LivingEntity h : held) if (!Signatures.boss(h) && !(h instanceof ServerPlayer)) SpaceTimeSkills.holdFor(p, h, ((thousand ? RUN_MOST : RUN) - index + 1) * RUN_STEP + 4);
            }
            Seconds.quietly(() -> StyleHits.hurt(p, t, TimeMoves.damage(p, 2 + tier)));
            Vec3 chest = t.getBoundingBox().getCenter();
            TimeMoves.show(p, Piece.TIME_CUT, p.position().add(0, 1.1, 0), chest, 1, null);
            TimeMoves.pose(p, index % 2 == 1 ? ArmPose.TIME_TAKE : ArmPose.TIME_PALM, 8);
            TimeMoves.sound(p, chest, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, 1.6F);
            HangingCuts.fold(p, from, spot);
            return true;
        }
        @Override protected void end() {
            if (p.getServer() == null) return;
            for (LivingEntity t : held) if (t.isAlive() && !t.isRemoved()) SpaceTimeSkills.letGo(p.getServer(), t);
            TimeMoves.sound(p, p.position(), ModSounds.TIME_SLOW_STOP.get(), .7F, .8F);
            if (p.isAlive()) TimeMoves.pose(p, ArmPose.TIME_SNAP, 12);
        }
    }

    /** Snap Shut: the hole they left closes on whoever is near it, and the nearest loses its second to it. */
    static void snapShut(ServerPlayer p, Vec3 from, Vec3 to, List<?> carried) {
        ServerLevel level = p.serverLevel();
        Vec3 hole = from.add(0, .9, 0);
        double r = TimeGeometry.SNAP_RADIUS;
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, new AABB(hole, hole).inflate(r),
                t -> !carried.contains(t) && SpaceTimeSkills.hostileTo(p, t) && t.getBoundingBox().getCenter().distanceToSqr(hole) <= r * r);
        // Hurt first, then pull: the blow's own knockback would otherwise throw them away from the hole.
        Seconds.quietly(() -> near.forEach(t -> {
            t.hurt(p.damageSources().playerAttack(p), 3);
            Casts.move(t, hole.subtract(t.getBoundingBox().getCenter()).scale(.45).add(0, .2, 0));
            t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
        }));
        near.stream().filter(LivingEntity::isAlive).min(Comparator.comparingDouble(t -> t.distanceToSqr(hole)))
                .ifPresent(t -> TimeMoves.after(p, 4, () -> { if (t.isAlive()) Seconds.take(p, t); }));
        TimeMoves.show(p, Piece.TIME_SNAP, from, to, r, null);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.CHORUS_FRUIT_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS, .8F, .55F);
    }

    static void clear() { PLANS.clear(); }
}
