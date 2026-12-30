package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Floe Step (Cryokinesis, Glacier, December 2026): a floe of ice forms under the feet and throws the body up; two more
 * presses in the air (free, each within {@link #WINDOW} ticks of the last) kick off new floes toward the look. Each floe
 * bursts as it is left, adding Frost to foes below it, and the landing is cushioned.
 *
 * <p>A server-driven hop under 3.9 blocks a tick: {@link StyleMotion#push} sets the velocity and sends the vanilla motion
 * packet, and the fall is cushioned through {@link StyleMotion#cushion} (the fighting styles' fall hook) for as long as
 * the run lasts and {@link #CUSHION} ticks after. The run keeps its {@code ServerPlayer} and ends on landing, or after
 * {@link #MAX_RUN} ticks whatever the client said.
 */
public final class FloeStep {
    /** Floes in one run, and the longest wait between two presses. */
    public static final int STEPS = 3, WINDOW = 50;
    /** The first floe's throw (up, and a little along the look), and each later one's. */
    public static final double LIFT = .8, AHEAD = .2, LIFT_AGAIN = .75, AHEAD_AGAIN = .55;
    /** Foes within this of a floe's centre, and up to this far below it, are chilled as it bursts. */
    public static final double CHILL_RADIUS = 3, CHILL_DEPTH = 6;
    public static final int CHILL = 35;
    /** Falls stay cushioned this long after the run ends; a run never lasts longer than this. */
    public static final int CUSHION = 10, MAX_RUN = 200;

    private static final class Run {
        final ServerPlayer player; final ServerLevel level; final long began;
        int steps; long last;
        Run(ServerPlayer p) { player = p; level = p.serverLevel(); began = last = level.getGameTime(); }
    }
    private static final Map<UUID, Run> RUNS = new HashMap<>();
    /** A floe still hanging there with a jump in it. Whoever steps on it next has it. */
    private record Floe(ServerPlayer owner, ServerLevel level, Vec3 at, Vec3 jump, long from, long until) {}
    private static final List<Floe> FLOES = new java.util.ArrayList<>();
    /** How long a floe keeps its jump, and how near its middle they have to step. */
    public static final int KEEPS = 100;
    public static final double WIDE = 1.1;
    public static int floes(ServerPlayer p) { return (int) FLOES.stream().filter(f -> f.owner == p).count(); }

    private FloeStep() {}

    public static boolean canUse(ServerPlayer p) {
        return !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && !CryoRideService.isRiding(p);
    }

    /** How many floes the current run has stepped off (0 with none). */
    public static int steps(ServerPlayer p) { Run r = RUNS.get(p.getUUID()); return r == null ? 0 : r.steps; }

    static boolean start(ServerPlayer p) {
        if (!canUse(p)) return false;
        Run run = new Run(p);
        RUNS.put(p.getUUID(), run);
        step(run);
        return true;
    }

    /** A free press in the air: the next floe, if the run has one left and the last was recent enough. */
    static boolean next(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        if (run == null || run.steps >= STEPS || !canUse(p) || !PowerRules.canAct(p) || !CryoMoves.authorized(p)) return false;
        long now = run.level.getGameTime();
        if (now - run.last > WINDOW || landed(run, now)) return false;
        step(run);
        return true;
    }

    private static boolean landed(Run run, long now) { return run.player.onGround() && now - run.last > 4; }

    private static void step(Run run) {
        ServerPlayer p = run.player;
        int index = run.steps++;
        run.last = run.level.getGameTime();
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : look.normalize();
        Vec3 throwBy = look.scale(index == 0 ? AHEAD : AHEAD_AGAIN).add(0, index == 0 ? LIFT : LIFT_AGAIN, 0);
        Vec3 floe = p.position();
        StyleMotion.push(p, throwBy);
        p.resetFallDistance();
        StyleMotion.cushion(p, CUSHION);
        FLOES.add(new Floe(p, run.level, floe, throwBy, run.last + 8, run.last + KEEPS));
        SetPiecePayload.send(run.level, Piece.CRYO_FLOE, floe, floe.add(throwBy.normalize()), index + 1, null);
        ArmPosePayload.show(p, ArmPose.CRYO_SHATTER, 12);
        run.level.playSound(null, BlockPos.containing(floe), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .9F, 1.15F + .15F * index);
        run.level.playSound(null, BlockPos.containing(floe), SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 1, .8F);
        // The floe's shards fall on whatever is below it.
        AABB below = new AABB(floe.x - CHILL_RADIUS, floe.y - CHILL_DEPTH, floe.z - CHILL_RADIUS,
                floe.x + CHILL_RADIUS, floe.y + 1, floe.z + CHILL_RADIUS);
        for (LivingEntity foe : run.level.getEntitiesOfClass(LivingEntity.class, below,
                t -> t != p && ExpansionSkills.hostile(p, t) && t.position().subtract(floe).horizontalDistance() <= CHILL_RADIUS)
                .stream().limit(12).toList()) {
            CryoService.chill(foe, CHILL, p);
            AbilityEffects.send(run.level, Kind.CRYO_FRACTURE, foe.position(), foe.getEyePosition(), .6);
        }
    }

    static void tick(MinecraftServer server) {
        for (Floe f : List.copyOf(FLOES)) {
            long now = f.level.getGameTime();
            if (now >= f.until || !f.owner.isAlive()) { FLOES.remove(f); continue; }
            if (now < f.from) continue;
            for (LivingEntity t : f.level.getEntitiesOfClass(LivingEntity.class, new AABB(f.at, f.at).inflate(WIDE, .6, WIDE), t -> t.isAlive() && !t.isSpectator() && !t.isPassenger())) {
                if (com.jayptucker.heroesevolved.newpower.Casts.boss(t)) continue;
                // Up they go. A friend lands softly; a foe doesn't.
                StyleMotion.push(t, new Vec3(t.getDeltaMovement().x, f.jump.y * 1.25, t.getDeltaMovement().z));
                if (t instanceof ServerPlayer friend && com.jayptucker.heroesevolved.team.Allies.allied(f.owner, friend)) StyleMotion.cushion(friend, 80);
                f.level.playSound(null, BlockPos.containing(f.at), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .9F, 1.4F);
                AbilityEffects.send(f.level, Kind.CRYO_FRACTURE, f.at, f.at.add(0, .5, 0), .8);
                FLOES.remove(f);
                break;
            }
        }
        if (RUNS.isEmpty()) return;
        for (Run run : List.copyOf(RUNS.values())) {
            ServerPlayer p = run.player;
            if (run.level.getServer() != server || RUNS.get(p.getUUID()) != run) continue;
            long now = run.level.getGameTime();
            if (p.isRemoved() || !p.isAlive() || p.level() != run.level || now - run.began > MAX_RUN || landed(run, now)) {
                RUNS.remove(p.getUUID(), run);
                continue;
            }
            // Cushioned for as long as the run lasts, and CUSHION ticks past its end.
            StyleMotion.cushion(p, CUSHION);
            p.resetFallDistance();
        }
    }

    static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); FLOES.removeIf(f -> f.owner == p); }

    static void clear() { RUNS.clear(); FLOES.clear(); }
}
