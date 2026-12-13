package com.jayptucker.heroesevolved.quake;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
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

import static com.jayptucker.heroesevolved.quake.QuakeGeometry.*;

/**
 * Liquefaction (Faultwright, December 2026): she stamps, and the vibration runs through the ground to the spot she aims
 * at, up to {@link QuakeGeometry#LIQUEFY_RANGE} blocks off. The ring is drawn at once and its place is fixed then: for
 * {@link QuakeGeometry#LIQUEFY_DELAY} ticks it only warns. Then the ground within {@link QuakeGeometry#LIQUEFY_RADIUS}
 * turns to slurry for {@link QuakeGeometry#LIQUEFY_TICKS}: whoever stands in it sinks, wades at a crawl and can't jump.
 * A second press (free) sets it hard at once, or it sets by itself as it ends: everyone still in it takes
 * {@link QuakeGeometry#liquefyDamage} and is held fast for {@link QuakeGeometry#LIQUEFY_HOLD} ticks.
 *
 * <p>A boss takes the blow but is never slowed, held or moved ({@link Signatures#boss}). Friends are never caught
 * ({@link ExpansionSkills#hostile}), and the blow is hers ({@code playerAttack}), so PvP rules apply. The run keeps its
 * {@link ServerPlayer} and ticks on the server tick, so a game-test player's zone runs too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Liquefaction {
    private static final class Run {
        final ServerPlayer owner;
        final ServerLevel level;
        final Vec3 centre, from;
        final int tier;
        final long start;
        /** When it sets: at the end, or sooner if she presses again. */
        long setAt;
        Run(ServerPlayer owner, Vec3 centre, int tier, long start) {
            this.owner = owner; this.level = owner.serverLevel(); this.centre = centre; this.from = owner.position();
            this.tier = tier; this.start = start; this.setAt = start + LIQUEFY_DELAY + LIQUEFY_TICKS;
        }
        long turned() { return start + LIQUEFY_DELAY; }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private Liquefaction() {}

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    /** The ground she would liquefy now: where her aim meets the ground within reach, or null where there is none. */
    public static Vec3 aim(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), end = eye.add(look.scale(LIQUEFY_RANGE));
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        // Stepped back off a wall's face, so a wall she aims at gives the ground at its foot.
        Vec3 at = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().subtract(look.scale(.3)) : end;
        BlockPos column = BlockPos.containing(at);
        if (!level.hasChunkAt(column)) return null;
        BlockPos ground = QuakeService.findSurface(level, column.getX(), column.getZ(), column.getY(), 6);
        return ground == null ? null : new Vec3(at.x, ground.getY() + 1, at.z);
    }

    public static boolean canUse(ServerPlayer p) { return !QuakeKit.fractured(p) && aim(p) != null; }

    static boolean start(ServerPlayer p, int tier) {
        Vec3 centre = aim(p);
        if (centre == null) return false;
        ServerLevel level = p.serverLevel();
        // The gesture first, so the drawing reads the stamp's own body.
        ArmPosePayload.show(p, ArmPose.QUAKE_ROOT, 20);
        Run run = new Run(p, centre, tier, now(p));
        RUNS.put(p.getUUID(), run);
        QuakeGeometry.show(level, Piece.QUAKE_LIQUEFY, centre, run.from, LIQUEFY_RADIUS, null);
        level.playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, .5F, .5F);
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, .5F, .6F);
        CameraShakePayload.sendAround(level, centre, 10, .4F, 8);
        QuakeKit.strain(p, LIQUEFY_STRAIN);
        return true;
    }

    /**
     * The free second press: the slurry sets hard now. Pressed while the ring is still only a warning, it sets the moment
     * the ground turns. False when no zone of hers is running, so the key casts a new one.
     */
    static boolean press(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        if (run == null) return false;
        ArmPosePayload.show(p, ArmPose.QUAKE_CLENCH, 12);
        run.setAt = Math.max(run.turned(), now(p));
        if (now(p) >= run.setAt) {
            RUNS.remove(p.getUUID(), run);
            set(run);
        }
        return true;
    }

    /** Whether {@code body} stands in the zone: its feet within the radius and on (or in) the zone's ground. */
    private static boolean inside(Run run, LivingEntity body) {
        Vec3 feet = body.position();
        double dx = feet.x - run.centre.x, dz = feet.z - run.centre.z, dy = feet.y - run.centre.y;
        return dx * dx + dz * dz <= LIQUEFY_RADIUS * LIQUEFY_RADIUS && dy >= -LIQUEFY_DEPTH && dy <= LIQUEFY_ABOVE;
    }

    private static List<LivingEntity> caught(Run run) {
        return run.level.getEntitiesOfClass(LivingEntity.class, new AABB(run.centre, run.centre).inflate(LIQUEFY_RADIUS, 2, LIQUEFY_RADIUS),
                t -> ExpansionSkills.hostile(run.owner, t) && inside(run, t));
    }

    /** Every tick the ground is liquid: the bodies in it wade at a crawl and can't jump out. */
    private static void mire(Run run, long now) {
        long age = now - run.turned();
        for (LivingEntity t : caught(run)) {
            if (Signatures.boss(t)) continue;
            if (age % 10 == 0) {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 14, LIQUEFY_SLOW, false, false, true));
                // Jump Boost past its range wraps round to no jump at all (as OverexertionService's collapse).
                t.addEffect(new MobEffectInstance(MobEffects.JUMP, 14, 200, false, false, false));
                QuakeGeometry.show(run.level, Piece.QUAKE_MIRE, t.position(), t.position(), t.getBbWidth(), t);
            }
            // A mob's own push is damped in the mud (a player's is the Slowness above, which its client obeys).
            if (!(t instanceof Player)) {
                Vec3 v = t.getDeltaMovement();
                if (v.horizontalDistanceSqr() > 4.0E-4 || v.y > 0) {
                    t.setDeltaMovement(v.x * .3, Math.min(v.y, 0), v.z * .3);
                    t.hurtMarked = true;
                }
            }
        }
        if (age % 15 == 0)
            run.level.playSound(null, run.centre.x, run.centre.y, run.centre.z, SoundEvents.MUD_STEP, SoundSource.PLAYERS, 1, .6F);
    }

    /** The slurry sets hard: the blow, and a second held fast, for everyone still standing in it. */
    private static void set(Run run) {
        ServerPlayer p = run.owner;
        ServerLevel level = run.level;
        float damage = liquefyDamage(run.tier) * QuakeKit.power(p);
        for (LivingEntity t : caught(run)) {
            if (Signatures.hit(t, p.damageSources().playerAttack(p), damage)) QuakeKit.landed(p, t);
            if (!Signatures.boss(t)) {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, LIQUEFY_HOLD, 6, false, false, true));
                t.addEffect(new MobEffectInstance(MobEffects.JUMP, LIQUEFY_HOLD, 200, false, false, false));
                if (!(t instanceof Player)) { t.setDeltaMovement(Vec3.ZERO); t.hurtMarked = true; }
            }
            // The hit answers at its feet: the ground snapping shut round them.
            AbilityEffects.send(level, Kind.QUAKE_ERUPT, t.position(), t.position().add(0, 1, 0), .8);
        }
        QuakeGeometry.show(level, Piece.QUAKE_LIQUEFY_SET, run.centre, run.from, LIQUEFY_RADIUS, null);
        level.playSound(null, run.centre.x, run.centre.y, run.centre.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, .7F, .6F);
        level.playSound(null, run.centre.x, run.centre.y, run.centre.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.2F, .5F);
        CameraShakePayload.sendAround(level, run.centre, 12, .7F, 8);
    }

    /** A zone that ends without setting (she can't act, or left the world) only firms up: no blow. */
    private static void fizzle(Run run) {
        QuakeGeometry.show(run.level, Piece.QUAKE_LIQUEFY_SET, run.centre, run.from, .5, null);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { if (!RUNS.isEmpty()) tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        for (Run run : List.copyOf(RUNS.values())) {
            ServerPlayer p = run.owner;
            if (RUNS.get(p.getUUID()) != run) continue;
            if (p.isRemoved() || !p.isAlive() || p.level() != run.level || !PowerRules.canAct(p)
                    || !run.level.hasChunkAt(BlockPos.containing(run.centre))) {
                RUNS.remove(p.getUUID(), run);
                fizzle(run);
                continue;
            }
            long now = now(p);
            if (now >= run.setAt) {
                RUNS.remove(p.getUUID(), run);
                set(run);
            } else if (now >= run.turned()) mire(run, now);
        }
    }

    /** Whether her zone is running (tests, the HUD). */
    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    /** Whether her zone has turned to slurry yet. */
    public static boolean liquid(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        return run != null && now(p) >= run.turned();
    }

    public static void forget(ServerPlayer p) {
        Run run = RUNS.remove(p.getUUID());
        if (run != null) fizzle(run);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { RUNS.clear(); }
}
