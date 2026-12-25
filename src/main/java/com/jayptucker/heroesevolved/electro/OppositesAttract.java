package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Opposites Attract (Conductor, December 2026): a spark flicked from two fingers puts a positive charge on the enemy you
 * aim at, up to {@link ElectroGeometry#POLE_RANGE} blocks off. A second press (free) within
 * {@link ElectroGeometry#POLE_WINDOW} ticks puts the opposite charge on another enemy, or on the ground or a wall you
 * aim at, and the two are drawn together over {@link ElectroGeometry#POLE_PULL} ticks: they meet on its last tick and
 * each is shocked for {@link ElectroGeometry#poleDamage} and stunned. Both are on the line as well. A boss holds its ground:
 * the other is drawn to it.
 *
 * <p>The pull moves each body a share of what is left every server tick ({@code move} with collisions, so walls stop
 * it), so it arrives on the tick the drawing's flash lands. Runs keep their {@code ServerPlayer}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OppositesAttract {
    public static final String NODE = "electrokinesis_opposites_attract";

    /** One electrokinetic's charges: the positive waiting for its opposite, then both drawn together. */
    private static final class Run {
        final ServerPlayer owner;
        final ServerLevel level;
        final int tier;
        final LivingEntity positive;
        LivingEntity negative;
        /** Where each body is drawn to once the opposite is set (null: it holds its ground). */
        Vec3 positiveGoal, negativeGoal;
        long until, meets = -1, resend;

        Run(ServerPlayer owner, int tier, LivingEntity positive, long now) {
            this.owner = owner; this.level = owner.serverLevel(); this.tier = tier; this.positive = positive;
            this.until = now + ElectroGeometry.POLE_WINDOW; this.resend = now + ElectroGeometry.POLE_RESEND;
        }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private OppositesAttract() {}

    /** The enemy the charge would land on now (never {@code except}), or null. */
    public static LivingEntity aim(ServerPlayer p, LivingEntity except) {
        return Targeting.livingEntityInSight(p, ElectroGeometry.POLE_RANGE,
                t -> t != except && t.isAlive() && ElectroService.hostile(p, t));
    }

    public static boolean canUse(ServerPlayer p) { return ElectroService.canStartCast(p) && aim(p, null) != null; }

    /** The first press: the positive charge goes on the enemy you aim at. */
    public static boolean start(ServerPlayer p, int tier) {
        LivingEntity target = aim(p, null);
        if (target == null) return false;
        Run run = new Run(p, tier, target, now(p));
        RUNS.put(p.getUUID(), run);
        Circuit.link(p, target, 1, false);
        // A spark flicked from two fingers, and the charge stands on the body.
        ArmPosePayload.show(p, ArmPose.ELECTRO_POINT, 10);
        ElectroGeometry.show(p.serverLevel(), Piece.ELECTRO_ARC, ElectroGeometry.hand(p, 1, .72), chest(target), .6, p);
        mark(run.level, target, true, true);
        p.serverLevel().playSound(null, target.blockPosition(), ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, .8F, 1.1F);
        return true;
    }

    /**
     * The second press (free): the opposite charge on another enemy you aim at, or on the block you aim at, and the pull
     * begins. False once the run is over (the key casts anew); true while the pull runs or a press found nothing to
     * charge (it keeps waiting, and says what it wants).
     */
    public static boolean second(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        if (run == null) return false;
        long now = now(p);
        if (run.meets >= 0) return true;
        if (now > run.until || !run.positive.isAlive() || run.positive.level() != p.level()) { RUNS.remove(p.getUUID()); return false; }
        LivingEntity a = run.positive, b = aim(p, a);
        Vec3 struck;
        if (b != null) {
            run.negative = b;
            boolean bossA = Signatures.boss(a), bossB = Signatures.boss(b);
            Vec3 meet = bossA && !bossB ? a.position() : bossB && !bossA ? b.position() : a.position().lerp(b.position(), .5);
            Vec3 across = b.position().subtract(a.position());
            across = across.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : across.normalize();
            run.positiveGoal = bossA ? null : meet.subtract(across.scale(a.getBbWidth() * .5 + (bossB ? b.getBbWidth() * .5 : 0) + .05));
            run.negativeGoal = bossB ? null : meet.add(across.scale(b.getBbWidth() * .5 + (bossA ? a.getBbWidth() * .5 : 0) + .05));
            struck = chest(b);
            mark(run.level, b, false, true);
            Circuit.link(p, b, 1, false);
        } else {
            BlockHitResult hit = p.serverLevel().clip(new ClipContext(p.getEyePosition(),
                    p.getEyePosition().add(p.getLookAngle().scale(ElectroGeometry.POLE_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.BLOCK || !p.serverLevel().hasChunkAt(hit.getBlockPos())) {
                p.displayClientMessage(Component.translatable("electro.heroesevolved.opposites_attract.aim"), true);
                return true;
            }
            run.positiveGoal = Signatures.boss(a) ? null : against(a, hit);
            struck = hit.getLocation();
            ElectroGeometry.show(run.level, Piece.ELECTRO_POLE, struck, struck.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal())), 5, null);
        }
        run.meets = now + ElectroGeometry.POLE_PULL;
        // The fist yanked back on both lines, and the two charges run toward each other.
        ArmPosePayload.show(p, ArmPose.ELECTRO_REEL, 12);
        ElectroGeometry.show(run.level, Piece.ELECTRO_ARC, ElectroGeometry.hand(p, 1, .72), struck, .6, p);
        Vec3 meeting = meeting(run, struck);
        ElectroGeometry.seeded(run.level, Piece.ELECTRO_ATTRACT, meeting, struck, 1, a, run.negative == null ? 0 : run.negative.getId());
        p.serverLevel().playSound(null, a.blockPosition(), ModSounds.ELECTRO_ARC.get(), SoundSource.PLAYERS, .9F, 1.05F);
        p.serverLevel().playSound(null, a.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, .8F, 1.4F);
        return true;
    }

    /** Where the two meet, for the drawing: between the goals, or the point a lone body is drawn to. */
    private static Vec3 meeting(Run run, Vec3 struck) {
        LivingEntity a = run.positive, b = run.negative;
        Vec3 ga = run.positiveGoal != null ? run.positiveGoal : a.position();
        if (b == null) return ga.add(0, a.getBbHeight() * .5, 0);
        Vec3 gb = run.negativeGoal != null ? run.negativeGoal : b.position();
        return ga.lerp(gb, .5).add(0, Math.min(a.getBbHeight(), b.getBbHeight()) * .5, 0);
    }

    /** Where a body drawn to the block it was aimed at ends: against the face it was aimed at. */
    private static Vec3 against(LivingEntity body, BlockHitResult hit) {
        Direction face = hit.getDirection();
        Vec3 at = hit.getLocation();
        if (face == Direction.UP) return at;
        Vec3 out = Vec3.atLowerCornerOf(face.getNormal()).scale(body.getBbWidth() * .5 + .05);
        return at.add(out).subtract(0, face == Direction.DOWN ? body.getBbHeight() + .05 : body.getBbHeight() * .5, 0);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (RUNS.isEmpty()) return;
        long now = server.overworld().getGameTime();
        // Walked over a copy: a shock that kills runs death handlers that forget runs (kit-design.md, "tick loop").
        for (Map.Entry<UUID, Run> entry : List.copyOf(RUNS.entrySet())) {
            Run run = entry.getValue();
            if (RUNS.get(entry.getKey()) != run) continue;
            ServerPlayer owner = run.owner;
            if (owner.isRemoved() || owner.level() != run.level || !PowerRules.canAct(owner)) { RUNS.remove(entry.getKey(), run); continue; }
            if (run.meets < 0) {
                if (now > run.until || !run.positive.isAlive()) { RUNS.remove(entry.getKey(), run); continue; }
                if (now >= run.resend) { run.resend = now + ElectroGeometry.POLE_RESEND; mark(run.level, run.positive, true, false); }
                continue;
            }
            long left = run.meets - now;
            if (left > 0) {
                pull(run.positive, run.positiveGoal, left);
                if (run.negative != null) pull(run.negative, run.negativeGoal, left);
                continue;
            }
            RUNS.remove(entry.getKey(), run);
            meet(run);
        }
    }

    /** One tick of the pull: a share of what is left, so the body arrives on the tick the two meet. */
    private static void pull(LivingEntity body, Vec3 goal, long left) {
        if (goal == null || !body.isAlive() || body.isRemoved() || body.isPassenger()) return;
        Vec3 step = goal.subtract(body.position()).scale(1.0 / Math.max(1, left));
        if (body instanceof ServerPlayer player) {
            // A player moves itself: send the motion, and its client carries it there.
            player.setDeltaMovement(step);
            player.hurtMarked = true;
        } else {
            body.move(MoverType.SELF, step);
            body.setDeltaMovement(step.scale(.6));
            body.hurtMarked = true;
        }
        body.resetFallDistance();
    }

    /** The two charges meet: each is shocked and stunned for a second. */
    private static void meet(Run run) {
        float damage = ElectroGeometry.poleDamage(run.tier);
        for (LivingEntity body : new LivingEntity[]{run.positive, run.negative}) {
            if (body == null || !body.isAlive() || body.level() != run.level) continue;
            body.setDeltaMovement(Vec3.ZERO);
            body.hurtMarked = true;
            ElectroService.shock(run.owner, body, damage);
            body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3));
        }
        Vec3 at = run.positive.getBoundingBox().getCenter();
        if (run.negative != null) at = at.lerp(run.negative.getBoundingBox().getCenter(), .5);
        run.level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.PLAYERS, 1, 1.05F);
        ElectroService.flashLight(run.level, at, 4);
    }

    /** A charge on a body: positive or negative, the first sending playing its arrival (scale +2). */
    private static void mark(ServerLevel level, LivingEntity body, boolean positive, boolean first) {
        ElectroGeometry.show(level, Piece.ELECTRO_POLE, body.position(), body.position(), (positive ? 1 : 2) + (first ? 2 : 0), body);
    }

    private static Vec3 chest(LivingEntity body) { return body.position().add(0, body.getBbHeight() * .6, 0); }

    /** Whether a positive charge waits for its opposite, or the two are being drawn together (tests, the HUD). */
    public static boolean waiting(ServerPlayer p) { Run run = RUNS.get(p.getUUID()); return run != null && run.meets < 0; }
    public static boolean pulling(ServerPlayer p) { Run run = RUNS.get(p.getUUID()); return run != null && run.meets >= 0; }

    public static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { RUNS.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
