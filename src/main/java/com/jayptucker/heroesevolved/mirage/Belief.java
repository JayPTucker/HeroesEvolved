package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.mirage.MirageGeometry.Kind;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * Who believes what, asked here and nowhere else: whoever is a foe, can see it (or hear it), goes by their eyes and not
 * their nose, hasn't just been fooled the same way, and, if they are a player, is looking. How sure they are is the
 * lie's own ({@link Lie#belief}): a crowd believes together.
 */
public final class Belief {
    /** What one foe has learned about one Mirage. */
    static final class Mind {
        final long[] until = {-1, -1, -1, -1};
        /** Since when a boss has had this kind before its eyes. */
        final long[] since = {-1, -1, -1, -1};
        /** Lies found out so far, and whether it has ever seen one; until when it takes real things for lies. */
        int fooled;
        boolean met;
        long doubts = -1, last;
        /** The lie it last backed away from (Out of the Frying Pan). */
        int fled = -1;
    }
    private record Pair(UUID owner, UUID foe) {}
    private static final Map<Pair, Mind> MINDS = new HashMap<>();

    private Belief() {}

    static Mind mind(ServerPlayer p, LivingEntity t) {
        Mind mind = MINDS.computeIfAbsent(new Pair(p.getUUID(), t.getUUID()), k -> new Mind());
        mind.last = t.level().getGameTime();
        return mind;
    }
    /** Someone who isn't fooled by any of these for a while: what is told is forgotten with them. */
    static void sweep(long now) { MINDS.values().removeIf(m -> now - m.last > 6000 || now < m.last - 100); }
    static void forget(ServerPlayer p) { MINDS.keySet().removeIf(k -> k.owner.equals(p.getUUID())); }
    static void clear() { MINDS.clear(); }

    /** The one question: whether {@code t} takes this lie for real now. */
    public static boolean believes(LivingEntity t, Lie lie) {
        return !lie.over() && !lie.ended() && lie.belief >= 1 && lie.watchers.contains(t) && open(t, lie);
    }

    /** Whether it could be made to believe it: not a boss that has seen enough, nor anyone who fell for the same thing a moment ago. */
    static boolean open(LivingEntity t, Lie lie) {
        if (!t.isAlive() || t.isRemoved() || lie.owner(t)) return false;
        Mind mind = mind(lie.p, t);
        long now = t.level().getGameTime();
        int kind = lie.shape.kind.ordinal();
        if (now < mind.until[kind]) return false;
        if (Casts.boss(t)) {
            if (mind.since[kind] < 0) mind.since[kind] = now;
            if (now - mind.since[kind] > BOSS_SEES) { shut(lie.p, t, lie.shape.kind, BOSS_ONCE); return false; }
        }
        return true;
    }

    /** It won't fall for this kind again for {@code ticks}. */
    static void shut(ServerPlayer p, LivingEntity t, Kind kind, int ticks) {
        Mind mind = mind(p, t);
        mind.until[kind.ordinal()] = t.level().getGameTime() + ticks;
        mind.since[kind.ordinal()] = -1;
    }

    /** Whether {@code t} notices this lie at all: worked out a few times a second for whoever is near ({@link Lie#watch}). */
    static boolean notices(LivingEntity t, Lie lie) {
        if (!open(t, lie) || t instanceof Player pl && (pl.isSpectator() || pl.isCreative())) return false;
        // Real wolves and cats go by smell, and it has none.
        if ((t instanceof Wolf || t instanceof Cat || t instanceof Ocelot) && !lie.shape.heard()) return false;
        if (Captives.is(t, Captives.How.BLIND) || MirageNodes.gaveUp(t)) return false;
        Vec3 heart = lie.heart();
        double far = t.position().distanceTo(lie.shape.great() ? new Vec3(lie.at.x, t.getY(), lie.at.z) : heart), reach = lie.reach();
        if (lie.shape.heard()) return far <= reach && !(t instanceof Mob mob && deaf(mob));
        if (!lie.lit(heart)) reach = Math.min(reach, DARK);
        if (far > reach) return false;
        if (lie.on == t || lie.shape.great() || lie.told(t)) return true;
        Vec3 eye = t.getEyePosition(), to = heart.subtract(eye);
        // Looking is believing: a player has it in the middle of their view, or it means nothing to them.
        if (t instanceof Player && t.getLookAngle().dot(to.normalize()) < looking(to.length())) return false;
        return seen(t, eye, heart, lie);
    }
    /** How near the middle of the view something must be: closer things fill more of it. */
    private static double looking(double far) { return far < 5 ? .7 : .88; }

    private static boolean seen(LivingEntity t, Vec3 eye, Vec3 heart, Lie lie) {
        if (clear(t, eye, heart)) return true;
        return lie.high() > 1.6 && clear(t, eye, heart.add(0, lie.high() * .4, 0));
    }
    private static boolean clear(LivingEntity t, Vec3 eye, Vec3 to) {
        return t.level().clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, t)).getType() == HitResult.Type.MISS;
    }

    /** No ears to speak of: what never turns to a sound in the first place. */
    private static boolean deaf(Mob mob) {
        return mob.getType() == net.minecraft.world.entity.EntityType.SLIME || mob.getType() == net.minecraft.world.entity.EntityType.MAGMA_CUBE
                || mob.getType() == net.minecraft.world.entity.EntityType.SHULKER || mob instanceof net.minecraft.world.entity.animal.IronGolem;
    }

    // ---- How sure, and how fast

    /** How far up belief in it can climb where it stands: a sound to the first step, out in the rain to the second. */
    static double cap(Lie lie) {
        if (lie.shape.heard()) return 1;
        return lie.level.isRainingAt(BlockPos.containing(lie.at.x, lie.at.y + 1, lie.at.z)) || lie.shape.great() && lie.level.isRaining() ? 2 : STEPS;
    }

    /** Steps a tick from everyone who notices it: one foe takes a second over each, and a crowd believes each other. */
    static double rate(Lie lie) {
        double worth = 0;
        for (LivingEntity t : lie.watchers) {
            if (lie.told(t) || !open(t, lie)) continue;
            double one = Casts.boss(t) ? 3 : 1;
            // Worn out, it will believe anything.
            if (com.jayptucker.heroesevolved.entropy.EntropyService.worn(t)) { one *= 2; MirageReactions.tired(lie, t); }
            worth += worth == 0 ? one : one * .5;
        }
        if (worth == 0) return 0;
        boolean wet = lie.level.getFluidState(BlockPos.containing(lie.heart())).is(FluidTags.WATER);
        return Math.min(3, worth) / STEP * (wet ? .5 : 1);
    }

    /** Where a lie starts from before anybody has looked at it: on hot ground, in hot air, or where there are no shadows to look for. */
    static double starts(ServerPlayer p, Vec3 at) { return hot(p.level(), at) || misty(p.level()) ? 1 : 0; }

    static boolean hot(Level level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        if (level.dimension() == Level.NETHER || level.getBiome(pos).is(BiomeTags.IS_NETHER)) return true;
        if (MirageNodes.flare(level)) return true;
        var biome = level.getBiome(pos);
        if (biome.is(BiomeTags.IS_BADLANDS) || biome.value().getBaseTemperature() >= 1.95F && !biome.value().hasPrecipitation()) return true;
        for (BlockPos near : BlockPos.withinManhattan(pos, 4, 2, 4)) if (level.isLoaded(near) && level.getFluidState(near).is(FluidTags.LAVA)) return true;
        return false;
    }
    /** The first hour of the day, before the sun has thrown any shadows. */
    static boolean misty(Level level) { long day = level.getDayTime() % 24_000; return level.dimensionType().hasSkyLight() && (day >= 23_000 || day < 1_000); }

    /** Whether the sky is over a place. */
    static boolean open(Level level, Vec3 at) { BlockPos pos = BlockPos.containing(at); return level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() + 1; }
}
