package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Getting around on what a stopped world leaves in the air. Walk Up the Rain (Level 6): whatever hangs under their feet holds them, and
 * in a storm the rain does, so looking up and walking climbs it. Catch a Lift (Level 10): a hand on a shot that hangs there, and when
 * time goes on so does it, with them, for {@link #RIDE} blocks at most.
 *
 * <p>The server decides whether they are held ({@link TimeMoves#RAIN}, {@link TimeMoves#FOOT}) and takes their weight off; the client,
 * which owns a player's movement, does the climbing ({@code client/ClientRainWalk}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HangingShots {
    public static final int RAIN_LEVEL = 6, LIFT_LEVEL = 10;
    public static final double RIDE = 64, GRAB = 3;
    static final ResourceLocation WEIGHTLESS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "walk_up_the_rain");
    /** How soon looking up is climbing. */
    private static final float UP = -28;

    private static final class Walk { final ServerPlayer p; Vec3 at; int off; Walk(ServerPlayer p) { this.p = p; at = p.position(); } }
    private static final Map<UUID, Walk> WALKS = new HashMap<>();

    private HangingShots() {}

    // ---- Walk Up the Rain

    static void tick(MinecraftServer server) {
        if (!TimeStopService.anyField() && WALKS.isEmpty()) return;
        for (ServerPlayer p : TimeNodes.wielders()) if (!WALKS.containsKey(p.getUUID()) && TimeStopService.hasActiveField(p) && TimeMoves.level(p) >= RAIN_LEVEL) WALKS.put(p.getUUID(), new Walk(p));
        for (Walk w : List.copyOf(WALKS.values())) {
            ServerPlayer p = w.p;
            if (!p.isAlive() || p.isRemoved() || !TimeStopService.hasActiveField(p)) { off(w); WALKS.remove(p.getUUID(), w); continue; }
            Vec3 moved = p.position().subtract(w.at);
            w.at = p.position();
            boolean able = !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && !p.isInWaterOrBubble() && Casts.running(p, Holds.Hang.class) == null;
            boolean foot = able && !p.onGround() && footing(p) != null;
            boolean climbing = TimeMoves.flagged(p, TimeMoves.RAIN);
            // Look up and walk, and you're off the ground; from then on it holds you until you touch down.
            boolean rain = able && raining(p) && (climbing ? !p.onGround() || p.getXRot() < UP : p.getXRot() < UP && (!p.onGround() || moved.horizontalDistanceSqr() > .003));
            w.off = rain || foot ? 0 : w.off + 1;
            if (w.off > 2 || !able) { off(w); continue; }
            if (!rain && !foot) continue;
            if (!climbing && rain) TimeMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_STEP, .8F, 1.4F);
            TimeMoves.flag(p, TimeMoves.RAIN, rain);
            TimeMoves.flag(p, TimeMoves.FOOT, foot && !rain);
            Holds.weigh(p, WEIGHTLESS, false);
            p.resetFallDistance();
        }
    }
    private static void off(Walk w) {
        if (!TimeMoves.flagged(w.p, TimeMoves.RAIN) && !TimeMoves.flagged(w.p, TimeMoves.FOOT)) return;
        Holds.weigh(w.p, WEIGHTLESS, true);
        TimeMoves.flag(w.p, TimeMoves.RAIN, false);
        TimeMoves.flag(w.p, TimeMoves.FOOT, false);
        // Whatever it was let go of them gently, once.
        StyleMotion.cushion(w.p, 60);
    }

    /** Rain or snow in the air where they are: under open sky, in weather, somewhere it falls. */
    static boolean raining(ServerPlayer p) {
        var at = p.blockPosition();
        return p.level().isRaining() && p.level().canSeeSky(at.above())
                && p.level().getBiome(at).value().getPrecipitationAt(at) != net.minecraft.world.level.biome.Biome.Precipitation.NONE;
    }

    /** What is hanging just under their feet, or null. */
    static Entity footing(ServerPlayer p) {
        AABB under = new AABB(p.getX() - .45, p.getY() - .7, p.getZ() - .45, p.getX() + .45, p.getY() + .25, p.getZ() + .45);
        return p.level().getEntities(p, under, HangingShots::hangs).stream().findFirst().orElse(null);
    }
    /** Whether this is something stopped time has left in the air. */
    static boolean hangs(Entity e) {
        return e.isAlive() && (e instanceof Projectile || e instanceof FallingBlockEntity || e instanceof PrimedTnt || e instanceof net.minecraft.world.entity.item.ItemEntity)
                && !e.onGround() && TimeStopService.isStopped(e);
    }

    // ---- A hand on one of them

    /**
     * The hand that would have caught it: turns it round when they crouch (a hidden technique), takes hold of it when their feet are off
     * the ground, and otherwise says no, so it is caught as it always was. True when that was all of it.
     */
    public static boolean touch(ServerPlayer p, Projectile shot) {
        if (!SpaceTimeService.wields(p) || shot.distanceToSqr(p.getEyePosition()) > 36 || !hangs(shot)) return false;
        if (p.isShiftKeyDown()) {
            Vec3 look = p.getLookAngle();
            if (!ProjectileTimeService.turn(shot, look)) return false;
            Techniques.find(p, ModAbilities.TIME_MANIPULATION_ID, "turn_it_round");
            shot.setOwner(p);
            TimeMoves.pose(p, ArmPose.TIME_TURN, 12);
            TimeMoves.show(p, com.jayptucker.heroesevolved.styles.Piece.TIME_TOUCH, shot.position(), shot.position().add(look), 1.2, null);
            TimeMoves.sound(p, shot.position(), SoundEvents.AMETHYST_BLOCK_HIT, .9F, 1.5F);
            return true;
        }
        return Press.airborne(p) && lift(p, shot);
    }

    @SubscribeEvent
    public static void hold(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.getMainHandItem().isEmpty() || !SpaceTimeService.wields(p) || !hangs(event.getTarget())) return;
        if (Press.airborne(p) && lift(p, event.getTarget())) { event.setCanceled(true); event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS); }
    }

    /** Takes hold of something that hangs there. Rounds are too quick to hold on to. */
    public static boolean lift(ServerPlayer p, Entity on) {
        if (TimeMoves.level(p) < LIFT_LEVEL || !hangs(on) || on.isVehicle() || p.isPassenger() || on.distanceToSqr(p) > GRAB * GRAB + 9
                || on instanceof Projectile shot && ProjectileTimeService.isTaczBullet(shot) || Casts.running(p, Lift.class) != null || !TimeMoves.free(p)) return false;
        Casts.start(new Lift(p, on));
        return true;
    }

    /** Hanging off it while it hangs, and then going where it goes. */
    static final class Lift extends TimeMoves.Moment {
        final Entity on;
        Vec3 from;
        private Vec3 last;
        Lift(ServerPlayer p, Entity on) {
            super(p);
            this.on = on; last = on.position();
            TimeMoves.flag(p, TimeMoves.LIFT, true);
            TimeMoves.pose(p, ArmPose.TIME_RIDE, 400);
            Holds.weigh(p, WEIGHTLESS, false);
            p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true;
            TimeMoves.sound(p, on.position(), SoundEvents.CHAIN_PLACE, .8F, 1.5F);
        }
        @Override protected boolean tick() {
            if (on.isRemoved() || on.level() != p.level() || !p.isAlive()) return false;
            if (from == null) {
                if (p.isShiftKeyDown() || age > 400 || p.distanceToSqr(on) > 25) return false;
                p.resetFallDistance();
                if (TimeStopService.isStopped(on)) return true;
                from = on.position();
                Holds.weigh(p, WEIGHTLESS, true);
                if (!p.startRiding(on, true)) return false;
                TimeMoves.sound(p, p.position(), ModSounds.TIME_UNSLOW.get(), .7F, 1.4F);
                return true;
            }
            // Off when they like, when it lands, or when it has gone as far as it will take them.
            if (p.getVehicle() != on || on.position().distanceToSqr(from) > RIDE * RIDE || age > 400
                    || on instanceof AbstractArrow && on.position().distanceToSqr(last) < 1e-6 && !TimeStopService.isStopped(on)) return false;
            last = on.position();
            p.resetFallDistance();
            return true;
        }
        @Override protected void end() {
            Vec3 go = on.getDeltaMovement();
            if (p.getVehicle() == on) p.stopRiding();
            Holds.weigh(p, WEIGHTLESS, true);
            TimeMoves.flag(p, TimeMoves.LIFT, false);
            TimeMoves.unpose(p);
            StyleMotion.cushion(p, 100);
            if (from != null && p.isAlive() && go.lengthSqr() > .01) StyleMotion.push(p, new Vec3(go.x * .4, Math.clamp(go.y * .4, -.2, .5), go.z * .4));
        }
    }

    /** It can't hit whoever is holding on to it. */
    @SubscribeEvent
    public static void impact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && event.getProjectile().hasPassenger(hit.getEntity())) event.setCanceled(true);
    }

    /** Small Change: a shot caught in the air is worth a second. */
    public static void caught(ServerPlayer p, Vec3 at) {
        if (SpaceTimeService.wields(p) && TimeMoves.has(p, "small_change")) Seconds.gain(p, at);
    }

    static void forget(ServerPlayer p) {
        Walk w = WALKS.remove(p.getUUID());
        if (w != null) off(w);
        Holds.weigh(p, WEIGHTLESS, true);
    }
    static void clear() { WALKS.clear(); }
}
