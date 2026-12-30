package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Frost Wheel (Cryokinesis, Sculptor, December 2026): a wheel of ice forged on the palm for {@link #FORGE} ticks (the
 * lance's own throw, so {@code CRYO_LANCE}'s arm lets go on the tick it leaves), thrown along the look. It spins out up
 * to {@link #RANGE} blocks, cutting every foe it passes once, and wheels back to the hand, cutting each again. A second
 * press (free) turns it home at once; a wall turns it back early and takes a little of its cold. Each cut is
 * {@link #damage} and {@link #CHILL} of Frost; a frozen foe shatters ({@link CryoService#shatterHit}).
 *
 * <p>The server keeps the schedule: one {@code CRYO_WHEEL} piece a tick carries the segment the wheel crossed, so the
 * drawing is always where the cuts are. Its scale says what the segment is ({@link #OUT}, {@link #BACK}) or what
 * happened ({@link #CAUGHT}, {@link #BROKEN}, {@link #CUT}); the seed is the throw's, so every segment spins in step.
 */
public final class FrostWheel {
    /** Forged on the palm until this tick after the press, then thrown (the lance pose's throw). */
    public static final int FORGE = 12;
    /** How far it flies out, and its speeds out and home, in blocks a tick. */
    public static final double RANGE = 16, OUT_SPEED = 1.3, BACK_SPEED = 1.5;
    /** How close to a body the spinning rim cuts it. */
    public static final double CUT_RADIUS = .9;
    /** Frost each cut adds, and the longest a flight may last before the wheel breaks up. */
    public static final int CHILL = 30, MAX_FLIGHT = 80;
    /** The {@code CRYO_WHEEL} piece's scale: a segment going out, one coming home, the catch, the wheel breaking, a cut. */
    public static final float OUT = 1, BACK = 2, CAUGHT = 3, BROKEN = 4, CUT = 5;
    private static final int MAX_RUNS = 64, MAX_CUTS = 12;

    private enum Phase { FORGING, OUT, BACK }
    private static final class Run {
        final ServerPlayer owner; final ServerLevel level; final int tier, seed; final long began;
        final List<Still> load = new java.util.ArrayList<>(); final Set<UUID> outbound = new HashSet<>(), homebound = new HashSet<>();
        Phase phase = Phase.FORGING; Vec3 pos = Vec3.ZERO, dir = Vec3.ZERO; double travelled; long thrownAt;
        Run(ServerPlayer owner, int tier) {
            this.owner = owner; level = owner.serverLevel(); this.tier = Math.clamp(tier, 1, 5);
            seed = level.random.nextInt(); began = level.getGameTime();
        }
    }
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private FrostWheel() {}

    /** Each cut: 2 + half a point per tier. */
    public static float damage(int tier) { return 2 + .5F * Math.clamp(tier, 1, 5); }

    public static boolean canUse(ServerPlayer p) { return !RUNS.containsKey(p.getUUID()) && RUNS.size() < MAX_RUNS; }

    /** Whether a wheel is being forged or is in the air (tests, the HUD). */
    public static boolean flying(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    /** Whether the wheel is on its way home. */
    public static boolean returning(ServerPlayer p) { Run r = RUNS.get(p.getUUID()); return r != null && r.phase == Phase.BACK; }

    static boolean start(ServerPlayer p, int tier) {
        if (!canUse(p)) return false;
        Run run = new Run(p, tier);
        RUNS.put(p.getUUID(), run);
        ArmPosePayload.show(p, ArmPose.CRYO_LANCE, FORGE + 12);
        SetPiecePayload.sendSeeded(run.level, Piece.CRYO_WHEEL_FORGE, hand(p), hand(p).add(p.getLookAngle()), 1, p, 0, run.seed);
        run.level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .8F, .8F);
        return true;
    }

    /** The free second press: a wheel on its way out turns for home at once. Any press while one is out is taken. */
    static boolean recall(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        if (run == null) return false;
        if (run.phase == Phase.OUT) {
            run.phase = Phase.BACK;
            run.level.playSound(null, BlockPos.containing(run.pos), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .9F, 1.6F);
        }
        return true;
    }

    /** Where the wheel leaves and comes home: the right palm, or the eyes if the palm is inside a wall. */
    static Vec3 hand(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), palm = CryoBlastGeometry.palm(p, 1, 1);
        return p.level().clip(new ClipContext(eye, palm, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType()
                == HitResult.Type.MISS ? palm : eye;
    }

    static void tick(MinecraftServer server) {
        if (RUNS.isEmpty()) return;
        for (Run run : List.copyOf(RUNS.values())) {
            if (run.level.getServer() != server || RUNS.get(run.owner.getUUID()) != run) continue;
            ServerPlayer owner = run.owner;
            boolean present = owner.isAlive() && !owner.isRemoved() && owner.level() == run.level && CryoMoves.authorized(owner);
            if (run.phase == Phase.FORGING) {
                if (!present || !PowerRules.canAct(owner)) { forget(owner); continue; }
                if (run.level.getGameTime() - run.began < FORGE) continue;
                run.pos = hand(owner);
                run.dir = owner.getLookAngle().normalize();
                run.phase = Phase.OUT;
                run.thrownAt = run.level.getGameTime();
                run.level.playSound(null, owner.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, .9F, 1.7F);
            }
            if (!present) { breakUp(run, run.pos); continue; }
            if (run.level.getGameTime() - run.thrownAt > MAX_FLIGHT) { breakUp(run, run.pos); continue; }
            if (run.phase == Phase.OUT) out(run); else home(run);
        }
    }

    private static void out(Run run) {
        double step = Math.min(OUT_SPEED, RANGE - run.travelled);
        Vec3 from = run.pos, to = from.add(run.dir.scale(step));
        if (!run.level.hasChunkAt(BlockPos.containing(from)) || !run.level.hasChunkAt(BlockPos.containing(to))) { breakUp(run, from); return; }
        BlockHitResult block = run.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, run.owner));
        boolean wall = block.getType() == HitResult.Type.BLOCK;
        Vec3 end = wall ? block.getLocation().subtract(run.dir.scale(.25)) : to;
        cuts(run, from, end, run.outbound);
        SetPiecePayload.sendSeeded(run.level, Piece.CRYO_WHEEL, from, end, OUT, run.owner, 0, run.seed);
        run.travelled += from.distanceTo(end);
        run.pos = end;
        if (wall) {
            // It bites the wall, leaves a little rime on it, and turns for home.
            TerrainFrost.projectile(run.level, block, run.owner, false);
            Vec3 hit = block.getLocation(), normal = Vec3.atLowerCornerOf(block.getDirection().getNormal());
            SetPiecePayload.sendSeeded(run.level, Piece.CRYO_WHEEL, hit, hit.add(normal), CUT, null, 0, run.seed);
            run.level.playSound(null, block.getBlockPos(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 1, 1.5F);
            run.phase = Phase.BACK;
        } else if (run.travelled >= RANGE - 1e-6) run.phase = Phase.BACK;
    }

    private static void home(Run run) {
        Vec3 from = run.pos, hand = hand(run.owner), delta = hand.subtract(from);
        double distance = delta.length();
        boolean arrives = distance <= BACK_SPEED + .3;
        Vec3 to = arrives ? hand : from.add(delta.scale(BACK_SPEED / distance));
        if (!run.level.hasChunkAt(BlockPos.containing(to))) { breakUp(run, from); return; }
        BlockHitResult block = run.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, run.owner));
        if (block.getType() == HitResult.Type.BLOCK) {
            // A wall between it and the hand: it breaks on it rather than cutting through.
            cuts(run, from, block.getLocation(), run.homebound);
            breakUp(run, block.getLocation().subtract(delta.normalize().scale(.2)));
            return;
        }
        cuts(run, from, to, run.homebound);
        SetPiecePayload.sendSeeded(run.level, Piece.CRYO_WHEEL, from, to, BACK, run.owner, 0, run.seed);
        run.pos = to;
        if (!arrives) return;
        RUNS.remove(run.owner.getUUID(), run);
        setDown(run);
        SetPiecePayload.sendSeeded(run.level, Piece.CRYO_WHEEL, hand, hand.add(run.owner.getLookAngle()), CAUGHT, run.owner, 0, run.seed);
        ArmPosePayload.show(run.owner, ArmPose.CRYO_JAB, 8);
        run.level.playSound(null, run.owner.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, .8F, 1.4F);
    }

    /** Whatever of theirs is in the ice on the way comes along with it, and is set down in front of them when it is home. */
    private static void gather(Run run, Vec3 from, Vec3 to) {
        AABB sweep = new AABB(from, to).inflate(1.2);
        for (Still s : Stills.of(run.owner)) {
            if (s.kind == Still.Kind.SPEED || s.kind == Still.Kind.FALL) continue;
            if (!run.load.contains(s) && s.box().intersects(sweep)) { s.wall = null; s.slide = Vec3.ZERO; run.load.add(s); }
        }
        run.load.removeIf(s -> !Stills.all().contains(s));
        for (Still s : run.load) { Stills.put(s, to.subtract(0, s.height * .5, 0)); Stills.turn(s, s.way); }
    }
    private static void setDown(Run run) {
        ServerPlayer p = run.owner;
        Vec3 fwd = CryoMoves.forward(p), right = com.jayptucker.heroesevolved.combat.StyleHits.right(fwd);
        int n = run.load.size();
        for (int i = 0; i < n; i++) {
            Still s = run.load.get(i);
            Vec3 at = p.position().add(fwd.scale(2.6)).add(right.scale((i - (n - 1) / 2.0) * 1.5));
            Stills.put(s, s.kind == Still.Kind.SHOT ? at.add(0, 1.2, 0) : at);
            Stills.turn(s, fwd);
        }
        run.load.clear();
    }

    /** Cuts every foe the rim passes between {@code from} and {@code to} that this pass hasn't cut yet. */
    private static void cuts(Run run, Vec3 from, Vec3 to, Set<UUID> struck) {
        gather(run, from, to);
        AABB sweep = new AABB(from, to).inflate(CUT_RADIUS + 1);
        int cut = 0;
        for (LivingEntity foe : run.level.getEntitiesOfClass(LivingEntity.class, sweep,
                t -> t != run.owner && t.isAlive() && !struck.contains(t.getUUID()) && ExpansionSkills.hostile(run.owner, t))) {
            if (cut >= MAX_CUTS) break;
            AABB body = foe.getBoundingBox().inflate(CUT_RADIUS);
            Optional<Vec3> contact = body.contains(from) ? Optional.of(from) : body.clip(from, to);
            if (contact.isEmpty()) continue;
            struck.add(foe.getUUID());
            cut++;
            strike(run, foe, contact.get(), to.subtract(from));
        }
    }

    private static void strike(Run run, LivingEntity foe, Vec3 wheel, Vec3 travel) {
        float damage = damage(run.tier);
        foe.invulnerableTime = 0;
        if (Stills.holding(foe) != null) return;
        if (CryoService.isFrozen(foe)) CryoService.shatterHit(run.owner, foe, damage);
        else {
            CryoService.coldHit(run.owner, foe, damage);
            CryoService.chill(foe, CHILL, run.owner);
        }
        // A flash on the face the rim met, a ring on its plane, chips thrown on along the wheel's way.
        Vec3 centre = foe.getBoundingBox().getCenter(), toward = wheel.subtract(centre).multiply(1, 0, 1);
        Vec3 face = toward.lengthSqr() < 1e-4 ? centre : centre.add(toward.normalize().scale(foe.getBbWidth() * .5));
        face = new Vec3(face.x, Math.clamp(wheel.y, foe.getY() + Math.min(.1, foe.getBbHeight() * .5), foe.getY() + Math.max(foe.getBbHeight() - .1, foe.getBbHeight() * .5)), face.z);
        Vec3 along = travel.lengthSqr() < 1e-6 ? run.dir : travel.normalize();
        SetPiecePayload.sendSeeded(run.level, Piece.CRYO_WHEEL, face, face.add(along), CUT, null, 0, run.seed);
        run.level.playSound(null, foe.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .7F, 1.6F);
        run.level.playSound(null, foe.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .45F, 1.8F);
    }

    private static void breakUp(Run run, Vec3 at) {
        RUNS.remove(run.owner.getUUID(), run);
        SetPiecePayload.sendSeeded(run.level, Piece.CRYO_WHEEL, at, at.add(run.dir), BROKEN, null, 0, run.seed);
        run.level.playSound(null, BlockPos.containing(at), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .8F, 1.3F);
    }

    static void forget(ServerPlayer p) {
        Run run = RUNS.remove(p.getUUID());
        if (run != null && run.phase == Phase.FORGING && p.connection != null) ArmPosePayload.clear(p);
    }

    static void clear() { RUNS.clear(); }
}
