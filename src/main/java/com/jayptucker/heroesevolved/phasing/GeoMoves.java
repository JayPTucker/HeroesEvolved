package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

/**
 * The one door in for the five core moves. Each reads how its key was pressed ({@link Press}) and starts the matching move in
 * {@link Lifts} (Rock Strike), {@link Stamps}, {@link Columns} (Pillar), {@link Shackles} or {@link Mountains}: something goes up, and
 * {@link Pits} has what it left. Rock Strike and Earth Stamp together, with every hole they are allowed open, are Broken Ground
 * ({@link Plates}).
 */
public final class GeoMoves {
    public enum Move {
        STAMP("phasing_shift"), ROCK("phasing_reach"), SHACKLE("phasing_embed"), PILLAR("phasing_sink"), MOUNTAIN("phasing_hollow");
        public final String key;
        Move(String key) { this.key = key; }
    }

    private GeoMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    /** The power is awake in them, or lent them for a while. */
    static boolean mine(ServerPlayer p) { return NewPowers.wields(p, ModAbilities.PHASING_ID) && !p.isSpectator(); }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.PHASING_ID); }
    /** Whether nothing else has hold of the body. */
    public static boolean free(ServerPlayer p) { return PowerRules.canAct(p) && Casts.running(p, Busy.class) == null; }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p) || !free(p) || DensityService.sinking(p)) return false;
        Press how = Press.of(p);
        if (Plates.PLATES.surging(p) && (move == Move.ROCK || move == Move.STAMP)) return true;
        return switch (move) {
            // With nothing to lift it is a pebble: always something.
            case ROCK -> how != Press.SNEAK || aimed(p, GeoGeometry.UNDER) != null || refuse(p, "geo.heroesevolved.no_foe");
            case STAMP -> how != Press.SNEAK || Pits.nearest(p) != null || refuse(p, "geo.heroesevolved.no_hole");
            case SHACKLE -> !p.isPassenger() && (how != Press.TAP || aimed(p, GeoGeometry.SHACKLES) != null || refuse(p, "geo.heroesevolved.no_foe"));
            case PILLAR, MOUNTAIN -> !p.isPassenger();
        };
    }
    static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }

    /** Free, before any cost: marks the key as down, starts and ends Broken Ground, and answers a press while its move is running. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.ROCK && Press.held(p, Move.STAMP.key) || move == Move.STAMP && Press.held(p, Move.ROCK.key)) {
            if (Plates.PLATES.surging(p)) {
                // Too soon to be anything but the two keys that began it.
                if (Reserve.now(p) - Plates.PLATES.pool(p).surgeAt >= 12) Plates.PLATES.endSurge(p);
                return true;
            }
            if (Plates.PLATES.ready(p)) { Casts.stop(p, Busy.class); return Plates.PLATES.surge(p, false); }
        }
        // Underground, any of them brings you up.
        if (DensityService.sinking(p)) return DensityService.surface(p, true);
        if (Plates.PLATES.surging(p) && (move == Move.ROCK || move == Move.STAMP)) return Plates.slab(p, move == Move.ROCK);
        return switch (move) {
            case ROCK -> Lifts.next(p);
            case PILLAR -> !c.modifierHeld() && Columns.kick(p);
            case SHACKLE -> Earthworks.surfing(p) && Earthworks.surf(p, DensityService.tier(p));
            default -> false;
        };
    }

    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }

    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        DensityService.track(p);
        boolean cast = switch (move) {
            case ROCK -> Lifts.press(p, how);
            case STAMP -> Stamps.press(p, how);
            case PILLAR -> Columns.press(p, how);
            case SHACKLE -> Shackles.press(p, how);
            case MOUNTAIN -> Mountains.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.PHASING_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    /** Something of theirs that goes on whatever happens to them: a rock in the air, a disc coming down. */
    abstract static class Heave extends Casts.Cast {
        Heave(ServerPlayer p) { super(p, ModAbilities.PHASING_ID); }
        @Override protected boolean loose() { return true; }
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has the whole body. */
    abstract static class Busy extends Heave { Busy(ServerPlayer p) { super(p); } @Override protected boolean loose() { return false; } }

    private static final class Later extends Heave {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, what)); }

    /** Planted, everything of theirs lands a quarter harder; while the ground's broken, a third. */
    static double strength(ServerPlayer p) { return DensityService.rooted(p) * (Plates.PLATES.surging(p) ? 1.35 : 1); }
    static float damage(ServerPlayer p, double base) { return (float) (base * NewPowers.grown(level(p)) * strength(p)); }

    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, BlockState block) { EarthGeometry.show(p.serverLevel(), piece, from, to, (float) scale, bound, block); }
    static void dust(ServerLevel level, BlockState block, Vec3 at, int count, double spread) {
        if (block == null || block.isAir()) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block), at.x, at.y, at.z, count, spread, spread * .5, spread, .08);
    }
    static Vec3 level(Vec3 look, float yaw) { Vec3 flat = look.multiply(1, 0, 1); return flat.lengthSqr() < 1e-4 ? EarthGeometry.forward(yaw) : flat.normalize(); }
    static Vec3 forward(ServerPlayer p) { return level(p.getLookAngle(), p.getYRot()); }
    /** The nearest of the four ways to {@code dir}: what moves in blocks turns in quarters. */
    static Direction way(Vec3 dir) { return Direction.getNearest(dir.x, 0, dir.z); }

    static LivingEntity aimed(ServerPlayer p, double reach) { return StyleHits.aimed(p, reach, .9); }
    /** Whoever slipped past them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : StyleHits.foes(p, p.position().add(0, .9, 0), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }
    /** The block of earth at the top of the ground they look at (under the foe they look at, if there is one); null with nothing to say. */
    static BlockPos earth(ServerPlayer p, double reach, boolean foes) {
        boolean metal = has(p, GeoNodes.METAL);
        LivingEntity foe = foes ? aimed(p, reach) : null;
        if (foe != null) { BlockPos under = Pits.top(p.serverLevel(), foe.blockPosition().below(), 2, metal); if (under != null) return under; }
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(aim.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 at = hit.getLocation().subtract(aim.scale(.05));
        return Pits.top(p.serverLevel(), BlockPos.containing(at).below(), hit.getType() == HitResult.Type.MISS ? 8 : 3, metal);
    }
    /** The earth straight under them, no further than {@code reach} down. */
    static BlockPos under(ServerPlayer p, int reach) {
        for (int d = 1; d <= reach; d++) {
            BlockPos at = p.blockPosition().below(d);
            if (!p.level().hasChunkAt(at)) return null;
            if (!p.level().getBlockState(at).getCollisionShape(p.level(), at).isEmpty()) return EarthGeometry.earth(p.level().getBlockState(at), has(p, GeoNodes.METAL)) ? at : null;
        }
        return null;
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Pits.tick(server);
        Rocks.tick();
        GeoNodes.tick(server);
        Plates.PLATES.tick(server);
    }
    public static void forget(ServerPlayer p) {
        Casts.forget(p, ModAbilities.PHASING_ID);
        Rocks.forget(p); GeoNodes.forget(p); Pits.forget(p); GeoHidden.forget(p);
        Plates.PLATES.forget(p);
    }
    public static void clear() { Rocks.clear(); GeoNodes.clear(); Pits.clear(); GeoHidden.clear(); Plates.PLATES.clear(); }
}
