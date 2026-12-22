package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shade.ShadeService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Lights Out: a hand closes over a light, and half a minute later it opens and the light is still burning ({@link Lights}).
 * Held, every light round about goes and the ground dims as if a cloud had stopped there ({@link Dusk}); in the air a patch
 * of it is laid where you land; on the run lights close ahead and open behind; sneaking you take one with you and set it
 * down somewhere else; after a dodge the hand goes over the attacker's eyes.
 */
public final class LightsOut {
    /** A light in the closed hand: how bright, and until when it can be out of its place. */
    private record Taken(int bright, long until) {}
    private static final Map<UUID, List<Taken>> CARRIED = new HashMap<>();

    private LightsOut() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> { Casts.start(new Patch(p)); return true; }
            case SPRINT -> { Casts.start(new Run(p)); return true; }
            case SNEAK -> { return take(p); }
            case DODGE -> {
                LivingEntity foe = Press.evaded(p);
                if (foe == null) foe = aimed(p, 10);
                if (foe == null) { say(p, "shade.heroesevolved.nobody"); return false; }
                eyes(p, foe);
                return true;
            }
            default -> { Casts.start(new Shut(p)); return true; }
        }
    }

    /** Pressed again while a dusk is drawn: nothing; the key is only held or let go. */
    static boolean again(ServerPlayer p) { return Casts.running(p, Draw.class) != null; }

    // ---- Which light

    /** The light looked at: the block under the crosshair, or the nearest light to the line of sight. */
    static @Nullable BlockPos looked(ServerPlayer p, double range) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.BLOCK && usable(level, hit.getBlockPos())) return hit.getBlockPos();
        BlockPos best = null;
        double least = 2.2;
        double far = hit.getLocation().distanceTo(eye) + 1.5;
        for (BlockPos pos : lights(level, eye.add(look.scale(far * .5)), far * .5 + 2)) {
            Vec3 to = pos.getCenter().subtract(eye);
            double along = to.dot(look);
            if (along < 0 || along > far) continue;
            double off = to.subtract(look.scale(along)).length();
            if (off < least) { least = off; best = pos; }
        }
        return best;
    }
    private static boolean usable(ServerLevel level, BlockPos pos) {
        Lights.Held held = Lights.at(level, pos);
        return held != null ? held.now() > 0 : Lights.coverable(level, pos);
    }

    /** Every light within {@code radius} of {@code at} that a hand could close over, nearest first. */
    static List<BlockPos> lights(ServerLevel level, Vec3 at, double radius) {
        List<BlockPos> out = new ArrayList<>();
        int r = Mth.ceil(radius);
        BlockPos c = BlockPos.containing(at);
        for (int cx = c.getX() - r >> 4; cx <= c.getX() + r >> 4; cx++) for (int cz = c.getZ() - r >> 4; cz <= c.getZ() + r >> 4; cz++) {
            ChunkAccess chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            for (int sy = Math.max(level.getMinSection(), c.getY() - r >> 4); sy <= Math.min(level.getMaxSection() - 1, c.getY() + r >> 4); sy++) {
                LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
                if (section.hasOnlyAir() || !section.maybeHas(state -> state.getLightEmission() > 0)) continue;
                int ox = SectionPos.sectionToBlockCoord(cx), oy = SectionPos.sectionToBlockCoord(sy), oz = SectionPos.sectionToBlockCoord(cz);
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                    if (section.getBlockState(x, y, z).getLightEmission() <= 0) continue;
                    BlockPos pos = new BlockPos(ox + x, oy + y, oz + z);
                    if (pos.getCenter().distanceToSqr(at) <= radius * radius && usable(level, pos)) out.add(pos);
                }
            }
        }
        for (Lights.Held held : Lights.all(level)) if (held.now() > 0 && held.pos().getCenter().distanceToSqr(at) <= radius * radius) out.add(held.pos());
        out.sort(Comparator.comparingDouble(pos -> pos.getCenter().distanceToSqr(at)));
        return out;
    }

    /** One hand closes over one light. */
    static boolean cover(ServerPlayer p, BlockPos pos, int ticks) {
        // A flare hung by a Sunborn is no lamp: it goes out in the hand, and there is nothing left to uncover.
        Vec3 at = pos.getCenter();
        if (com.jayptucker.heroesevolved.sunborn.SunbornNodes.snuff(p.serverLevel(), at) == null && !Lights.cover(p, pos, ticks)) return false;
        show(p, Piece.SHADE_COVER, at, at.add(0, 1, 0), 1, null, p.getId());
        sound(p, at, SoundEvents.CANDLE_EXTINGUISH, .8F, .6F);
        Umbra.UMBRA.glow(p, .07);
        ShadeNodes.moths(p, at);
        return true;
    }

    // ---- The moves

    /** Pressed: one light; still held a moment later: the dusk. */
    private static final class Shut extends Casts.Cast {
        private final @Nullable BlockPos light;
        private final @Nullable Entity fuse;
        private boolean done;
        Shut(ServerPlayer p) {
            super(p, NewPowers.SHADE);
            fuse = fuse(p);
            light = fuse != null ? null : looked(p, LIGHT_RANGE);
            pose(p, ArmPose.SHADE_CLOSE, 16);
            if (light != null) show(p, Piece.SHADE_HAND, Shadows.fall(p).foot(), light.getCenter(), .7, p, p.getId());
        }
        @Override protected boolean tick() {
            if (Press.held(p, Move.LIGHTS_OUT.key)) {
                if (age < Press.HOLD) return true;
                Casts.start(new Draw(p));
                return false;
            }
            if (done || age < HAND_SHUTS) return true;
            done = true;
            if (fuse != null) { dead(p, fuse); return false; }
            if (light == null) { say(p, "shade.heroesevolved.no_light"); return false; }
            if (light.getCenter().distanceToSqr(p.getEyePosition()) > (LIGHT_RANGE + 4) * (LIGHT_RANGE + 4)) return false;
            if (!cover(p, light, COVERED)) say(p, "shade.heroesevolved.not_yours");
            return false;
        }
    }

    /** A fuse is a light too. */
    private static @Nullable Entity fuse(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return p.serverLevel().getEntities(p, new AABB(eye, eye.add(look.scale(LIGHT_RANGE))).inflate(2), e -> (e instanceof PrimedTnt || e instanceof Creeper c && (c.isIgnited() || c.getSwellDir() > 0))
                && e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > .965 && p.hasLineOfSight(e)).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }
    private static void dead(ServerPlayer p, Entity fuse) {
        if (!fuse.isAlive()) return;
        Vec3 at = fuse.getBoundingBox().getCenter();
        show(p, Piece.SHADE_COVER, at, at.add(0, 1, 0), 1.6, fuse, p.getId());
        sound(p, at, SoundEvents.FIRE_EXTINGUISH, .7F, 1.4F);
        if (fuse instanceof PrimedTnt tnt) {
            tnt.discard();
            tnt.spawnAtLocation(net.minecraft.world.item.Items.TNT);
        } else if (fuse instanceof Creeper creeper) {
            var swell = (com.jayptucker.heroesevolved.mixin.CreeperSwellAccess) creeper;
            creeper.setSwellDir(-1);
            swell.heroesEvolved$setSwell(0); swell.heroesEvolved$setOldSwell(0);
            creeper.getEntityData().set(com.jayptucker.heroesevolved.mixin.CreeperSwellAccess.heroesEvolved$ignited(), false);
            Captives.hold(p, creeper, Captives.How.BLIND, 60);
        }
        ShadeNodes.technique(p, "dead_fuse");
    }

    /** The dusk drawn in, for as long as the key is held: lights close from the nearest out, and by day the ground dims. */
    static final class Draw extends Casts.Cast {
        private final Dusk.Patch patch;
        private final double radius;
        private final List<BlockPos> shut = new ArrayList<>();
        private List<BlockPos> left;
        private final boolean follows;
        Draw(ServerPlayer p) {
            super(p, NewPowers.SHADE);
            follows = has(p, "dead_of_night");
            radius = ShadeGeometry.DUSK * (follows ? 2 : 1);
            patch = Dusk.lay(p, p.position(), radius, 60);
            left = lights(level, p.position(), radius);
            pose(p, ArmPose.SHADE_DUSK, 600);
            flag(p, ShadeService.DUSK, true);
            show(p, Piece.SHADE_DUSK, p.position(), p.position().add(0, 1, 0), radius, p);
            sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, .7F, .6F);
        }
        @Override protected boolean tick() {
            if (!Press.held(p, Move.LIGHTS_OUT.key) || age > 1200) return false;
            OverexertionService.drain(p, follows ? .24 : .18);
            if (age % 2 == 0 && !left.isEmpty()) { BlockPos pos = left.removeFirst(); if (cover(p, pos, 80)) shut.add(pos); }
            if (age % 20 == 0) {
                Dusk.move(level, patch, follows ? p.position() : patch.at, 60);
                left = lights(level, patch.at, radius);
                for (BlockPos pos : shut) if (Lights.covered(level, pos)) Lights.cover(p, pos, 80);
                sound(p, p.position(), SoundEvents.PHANTOM_AMBIENT, .1F, .5F);
            }
            return true;
        }
        @Override protected void end() {
            flag(p, ShadeService.DUSK, false);
            Dusk.lift(level, patch);
            for (BlockPos pos : shut) Lights.open(level, pos);
            pose(p, ArmPose.SHADE_LET_GO, 12);
        }
    }

    /** A patch of dusk spreads where they land. */
    private static final class Patch extends Casts.Cast {
        private final Umbra.Away shadow;
        Patch(ServerPlayer p) { super(p, NewPowers.SHADE); shadow = Umbra.UMBRA.take(p, p.position()); pose(p, ArmPose.SHADE_POUNCE, 40); }
        @Override protected boolean tick() {
            if (age > 100) return false;
            if (!p.onGround() && !p.isInWater()) return true;
            pose(p, ArmPose.SHADE_LAND, 14);
            Dusk.lay(p, p.position(), PATCH, PATCH_TICKS);
            for (BlockPos pos : lights(level, p.position(), PATCH + 1)) cover(p, pos, PATCH_TICKS);
            show(p, Piece.SHADE_DUSK, p.position(), p.position().add(0, 1, 0), PATCH, p);
            sound(p, p.position(), SoundEvents.WOOL_PLACE, 1, .5F);
            return false;
        }
        @Override protected void end() { Umbra.UMBRA.done(p, shadow, p.position()); }
    }

    /** Lights close ahead of them as they run, and open again behind. */
    private static final class Run extends Casts.Cast {
        private final Set<BlockPos> shut = new HashSet<>();
        private int stopped;
        Run(ServerPlayer p) { super(p, NewPowers.SHADE); pose(p, ArmPose.SHADE_CLOSE_RUN, 24); }
        @Override protected boolean tick() {
            stopped = p.isSprinting() ? 0 : stopped + 1;
            if (age > 200 || stopped > 12) return false;
            if (age % 3 == 1) {
                Vec3 ahead = p.position().add(StyleHits.level(p).scale(RUN_AHEAD * .6));
                for (BlockPos pos : lights(level, ahead, RUN_AHEAD)) if (shut.size() < 24 && cover(p, pos, 240)) { shut.add(pos); break; }
                for (Iterator<BlockPos> it = shut.iterator(); it.hasNext(); ) {
                    BlockPos pos = it.next();
                    if (pos.getCenter().subtract(p.position()).dot(StyleHits.level(p)) < -7) { Lights.open(level, pos); it.remove(); }
                }
            }
            if (age % 10 == 0) OverexertionService.drain(p, .8);
            return true;
        }
        @Override protected void end() { for (BlockPos pos : shut) if (!shut.isEmpty() && level.hasChunkAt(pos)) Lights.open(level, pos); }
    }

    /** A hand over the eyes. */
    private static void eyes(ServerPlayer p, LivingEntity foe) {
        pose(p, ArmPose.SHADE_COVER_EYES, 14);
        show(p, Piece.SHADE_EYES, Shadows.fall(p).foot(), foe.getEyePosition(), 1, foe, foe instanceof ServerPlayer ? 20 : 40);
        if (unseen(p, foe)) Umbra.UMBRA.glow(p, .1);
        Captives.Captive c = Captives.hold(p, foe, Captives.How.BLIND, 40);
        if (c != null && foe instanceof ServerPlayer) c.until = level(foe) + 20;
        sound(p, foe.getEyePosition(), SoundEvents.WOOL_PLACE, 1, .8F);
        blow(p, foe, damage(p, 1), p.position());
    }
    private static long level(LivingEntity t) { return t.level().getGameTime(); }

    // ---- Taking a light

    private static List<Taken> carried(ServerPlayer p) {
        List<Taken> all = CARRIED.computeIfAbsent(p.getUUID(), id -> new ArrayList<>());
        all.removeIf(t -> p.level().getGameTime() >= t.until);
        return all;
    }
    static int carrying(ServerPlayer p) { return CARRIED.containsKey(p.getUUID()) ? carried(p).size() : 0; }

    private static boolean take(ServerPlayer p) {
        List<Taken> all = carried(p);
        int most = has(p, "light_fingers") ? 3 : 1;
        BlockPos light = all.size() >= most ? null : looked(p, LIGHT_RANGE);
        if (light != null) {
            ServerLevel level = p.serverLevel();
            Lights.Held mine = Lights.at(level, light);
            int bright = mine != null ? mine.now() : level.getBlockState(light).getLightEmission(level, light);
            long until = mine != null ? mine.until() : level.getGameTime() + COVERED;
            if (mine != null) Lights.open(level, light);
            else if (!cover(p, light, COVERED)) { say(p, "shade.heroesevolved.not_yours"); return false; }
            all.add(new Taken(bright, until));
            pose(p, ArmPose.SHADE_TAKE, 16);
            show(p, Piece.SHADE_TAKE, light.getCenter(), StyleHits.hand(p, 1, false), 1, p);
            sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .7F, .7F);
            carries(p);
            return true;
        }
        if (all.isEmpty()) { say(p, "shade.heroesevolved.no_light"); return false; }
        Taken one = all.removeFirst();
        carries(p);
        if (has(p, "light_fingers")) { Casts.start(new Thrown(p, one)); return true; }
        Vec3 at = aim(p, 16).subtract(p.getLookAngle().scale(.3));
        BlockPos pos = BlockPos.containing(at);
        if (!Lights.set(p, pos, one.bright, (int) (one.until - p.level().getGameTime()))) { all.add(one); carries(p); say(p, "shade.heroesevolved.no_room"); return false; }
        pose(p, ArmPose.SHADE_SET_DOWN, 16);
        show(p, Piece.SHADE_SET, StyleHits.hand(p, 1, false), pos.getCenter(), 1, p, (int) Math.max(1, one.until - p.level().getGameTime()));
        sound(p, pos.getCenter(), SoundEvents.AMETHYST_BLOCK_PLACE, .8F, .8F);
        return true;
    }
    private static void carries(ServerPlayer p) {
        int n = carrying(p);
        flag(p, CARRYING, n > 0);
        if (n > 0) Marks.CARRIES.on(p, n, (int) Math.max(20, carried(p).stream().mapToLong(Taken::until).max().orElse(0) - p.level().getGameTime())); else Marks.CARRIES.off(p);
    }

    /** Light Fingers: it flares where it lands, and every shadow is driven away from it. */
    private static final class Thrown extends Casts.Cast {
        private final Taken light;
        private Vec3 at, v;
        Thrown(ServerPlayer p, Taken light) {
            super(p, NewPowers.SHADE);
            this.light = light;
            at = StyleHits.hand(p, 1, true); v = p.getLookAngle().scale(1.3).add(0, .1, 0);
            pose(p, ArmPose.SHADE_THROW, 14);
            show(p, Piece.SHADE_THROWN, at, at.add(v), 1, null, p.getId());
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            Vec3 next = at.add(v);
            BlockHitResult hit = level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            LivingEntity foe = StyleHits.foes(p, next, 1.4).stream().findFirst().orElse(null);
            if (hit.getType() == HitResult.Type.MISS && foe == null && age < 40) { at = next; v = v.add(0, -.05, 0); return true; }
            Vec3 on = foe != null ? Casts.centre(foe) : hit.getLocation().subtract(v.normalize().scale(.3));
            show(p, Piece.SHADE_FLARE, on, on.add(0, 1, 0), 5, null);
            sound(p, on, SoundEvents.FIREWORK_ROCKET_BLAST, .9F, 1.4F);
            for (LivingEntity t : StyleHits.foes(p, on, 5)) {
                blow(p, t, damage(p, 3.5), on);
                Captives.hold(p, t, Captives.How.BLIND, t instanceof ServerPlayer ? 20 : 30);
                Casts.move(t, t.position().subtract(on).multiply(1, 0, 1).normalize().scale(.6).add(0, .2, 0));
            }
            Lights.set(p, BlockPos.containing(on), light.bright, (int) Math.max(20, light.until - level.getGameTime()));
            return false;
        }
    }

    static void forget(ServerPlayer p) { if (CARRIED.remove(p.getUUID()) != null) Marks.CARRIES.off(p); }
    static void clear() { CARRIED.clear(); }
}
