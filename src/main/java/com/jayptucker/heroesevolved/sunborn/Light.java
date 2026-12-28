package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.worldwalking.Seams;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/**
 * How Sunborn's light travels: straight, until something bends it. A shot is worked out leg by leg when it leaves the
 * hand (a leg ends at a prism, a seam, a wake, a face it glances off, or where it stops), and each leg flies at
 * {@link SunbornGeometry#SHOT_SPEED} and strikes who it meets on the tick it is drawn there. An Aurora's Field Lens and
 * Curtain do nothing to it: the two powers leave each other alone but for {@code combo/TrueBlue}, which both choose.
 */
public final class Light {
    private static final int MOST_LEGS = 5;

    private Light() {}

    /** One shot's nature. {@code pierces}: how many bodies it goes through; {@code width}: how near is a hit. */
    public record Shot(double damage, double range, int pierces, double width, boolean halo, boolean crit, boolean heavy) {
        Shot times(double k) { return new Shot(damage * k, range, pierces, width, halo, crit, heavy); }
    }

    /** Fires a shot from {@code from} toward {@code to}. */
    static void fire(ServerPlayer p, Vec3 from, Vec3 to, Shot shot) { leg(p, from, to.subtract(from).normalize(), shot, shot.range, 0, new HashSet<>(), null, 0); }

    static void fire(ServerPlayer p, Vec3 from, LivingEntity at, Shot shot) { leg(p, from, Casts.centre(at).subtract(from).normalize(), shot, shot.range, 0, new HashSet<>(), at, 0); }

    private static void leg(ServerPlayer p, Vec3 from, Vec3 way, Shot shot, double left, int legs, Set<Object> met, LivingEntity seek, int wait) {
        if (left < .5 || legs > MOST_LEGS) return;
        BlockHitResult hit = clip(p.serverLevel(), from, from.add(way.scale(left)), true);
        Vec3 end = hit.getLocation();
        // What bends light, nearest first.
        Prisms.Set prism = Prisms.meets(p, from, end, met);
        double toPrism = prism == null ? 1e9 : prism.met(from, end).distanceTo(from);
        Seams.Lit seam = met.contains("seam") ? null : Seams.lit(p, from, end);
        if (seam != null && seam.at().distanceTo(from) > toPrism) seam = null;
        // A Redshift's wake: whatever is fired into it goes the way they ran, and lands at their speed.
        com.jayptucker.heroesevolved.redshift.Reactions.Ride wake = met.contains("wake") ? null : com.jayptucker.heroesevolved.redshift.Reactions.carries(p, from, end);
        if (wake != null && wake.at().distanceTo(from) > Math.min(toPrism, seam == null ? 1e9 : seam.at().distanceTo(from))) wake = null;
        // A Duplicator's hands: whoever takes it passes it on, and it leaves from all of them at once.
        com.jayptucker.heroesevolved.duplication.Reactions.Hands hands = met.contains("hands") ? null : com.jayptucker.heroesevolved.duplication.Reactions.passes(p, from, end);
        if (hands != null && hands.at().distanceTo(from) > Math.min(toPrism, Math.min(seam == null ? 1e9 : seam.at().distanceTo(from), wake == null ? 1e9 : wake.at().distanceTo(from)))) hands = null;
        List<Runnable> after = new ArrayList<>();
        int next = legs + 1;
        if (hands != null) {
            end = hands.at();
            met.add("hands");
            var round = hands;
            after.add(() -> {
                com.jayptucker.heroesevolved.duplication.Reactions.passed(p, round);
                for (Vec3 out : round.out()) {
                    LivingEntity foe = nearest(p, out, 20, false);
                    leg(p, out, foe != null ? Casts.centre(foe).subtract(out).normalize() : way, shot.times(split(round.out().size())), Math.max(left * .6, 16), next, new HashSet<>(met), foe, 4);
                }
            });
        } else if (wake != null) {
            end = wake.at();
            met.add("wake");
            Together.did(p, NewPowers.SUNBORN, wake.runner(), NewPowers.REDSHIFT, "carried_away");
            List<Vec3> line = wake.line();
            after.add(() -> along(p, line, 0, shot, left, next, met));
        } else if (seam != null) {
            // Into a Worldwalker's seam, and out of every other of theirs at once.
            end = seam.at();
            met.add("seam");
            List<Seams.Seam> outs = seam.out();
            Seams.Seam in = seam.in();
            if (!outs.isEmpty()) Together.did(p, NewPowers.SUNBORN, in.owner, NewPowers.WORLDWALKING, "in_every_window");
            after.add(() -> {
                for (Seams.Seam out : outs) {
                    Seams.through(in, out);
                    Vec3 start = out.at();
                    LivingEntity foe = nearest(p, start, 20, false);
                    leg(p, start, foe != null ? Casts.centre(foe).subtract(start).normalize() : way, shot.times(split(outs.size())), Math.max(left * .6, 16), next, new HashSet<>(met), foe, 0);
                }
            });
        } else if (prism != null) {
            end = prism.met(from, end);
            met.add(prism);
            Vec3 out = end;
            int then = SunbornGeometry.shotTicks(from, end);
            after.add(() -> {
                int n = prism.spend(p, shot);
                List<LivingEntity> foes = prism.finds(p, out, n);
                boolean set = prism.set;
                for (int i = 0; i < n; i++) {
                    LivingEntity foe = set || SunbornService.has(p, "bank_shot") ? i < foes.size() ? foes.get(i) : set && !foes.isEmpty() ? foes.getFirst() : null : null;
                    Vec3 turned = foe != null ? Casts.centre(foe).subtract(out).normalize() : fan(way, i, n, set ? .5 : .16);
                    leg(p, out, turned, shot.times(n == 1 ? 1.15 : n > 3 ? .5 : .7), Math.max(left - out.distanceTo(from), 16), next, new HashSet<>(met), foe, 0);
                }
            });
        } else if (hit.getType() == HitResult.Type.BLOCK) {
            Vec3 face = Vec3.atLowerCornerOf(hit.getDirection().getNormal()), out = end;
            BlockState state = p.level().getBlockState(hit.getBlockPos());
            boolean water = !state.getFluidState().isEmpty(), mirror = water || state.is(BlockTags.ICE) || glass(state);
            boolean low = Math.abs(way.dot(face)) < .5;
            boolean glances = !met.contains("glanced") && (SunbornService.has(p, "glancing_shot") && (mirror || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.STONE_BRICKS) || state.is(net.neoforged.neoforge.common.Tags.Blocks.STONES) || state.is(net.neoforged.neoforge.common.Tags.Blocks.COBBLESTONES)) || mirror && low);
            boolean found = mirror && low;
            after.add(() -> {
                strike(p, out, face, shot.heavy ? 1.3 : .8, null);
                com.jayptucker.heroesevolved.entropy.Surfaces.lit(p, hit.getBlockPos());
                if (!glances) return;
                if (found) Techniques.find(p, NewPowers.SUNBORN, "mirror_shot");
                Vec3 away = way.subtract(face.scale(2 * way.dot(face))), start = out.add(face.scale(.08));
                Set<Object> on = new HashSet<>(met);
                on.add("glanced");
                LivingEntity foe = SunbornService.has(p, "glancing_shot") ? nearest(p, start, 14, SunbornService.has(p, "bank_shot")) : null;
                leg(p, start, foe != null ? Casts.centre(foe).subtract(start).normalize() : away, shot.times(.85), 20, next, on, foe, 0);
            });
        } else after.add(() -> {});
        Casts.start(new Slug(p, from, end, shot, seek, wait, after, met));
    }

    /** Down a runner's road a stretch at a time, then on from its end, harder for the speed it was given. */
    private static void along(ServerPlayer p, List<Vec3> line, int i, Shot shot, double left, int legs, Set<Object> met) {
        if (i + 1 < line.size()) { Casts.start(new Slug(p, line.get(i), line.get(i + 1), shot, null, 0, List.of(() -> along(p, line, i + 1, shot, left, legs, met)), met)); return; }
        Vec3 end = line.getLast();
        LivingEntity foe = nearest(p, end, 20, false);
        Vec3 way = foe != null ? Casts.centre(foe).subtract(end) : line.size() < 2 ? p.getLookAngle() : end.subtract(line.get(line.size() - 2));
        leg(p, end, way.normalize(), shot.times(1.35), Math.max(left * .6, 16), legs, met, foe, 0);
    }

    /** How much of it each of {@code n} seams it comes out of gets: more light in all than went in, but less each. */
    static double split(int n) { return Math.clamp(1.6 / Math.max(1, n), .25, 1); }

    /** A shot's next foe: the nearest in sight of a point, haloed ones first if {@code marked}. */
    static LivingEntity nearest(ServerPlayer p, Vec3 from, double range, boolean marked) {
        return StyleHits.foes(p, from, range).stream().filter(t -> StyleHits.exposed(p, from, Casts.centre(t)))
                .min(Comparator.comparingDouble(t -> t.distanceToSqr(from) * (marked && SunbornNodes.haloed(t) ? .05 : 1))).orElse(null);
    }

    static Vec3 fan(Vec3 way, int i, int n, double spread) {
        Vec3 side = StyleHits.right(way.multiply(1, 0, 1).lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : way.multiply(1, 0, 1).normalize());
        return way.add(side.scale((i - (n - 1) / 2.0) * spread)).normalize();
    }

    static boolean glass(BlockState state) { return state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS) || state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES); }

    /** What light stops at. {@code water}: a shot can glance off the surface of water; a beam goes on through it. */
    static BlockHitResult clip(ServerLevel level, Vec3 a, Vec3 b, boolean water) {
        return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, water && level.getFluidState(BlockPos.containing(a)).isEmpty() ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
    }

    /** The answer where light strikes: a white flash, a halo on the struck face, a gold glow that cools. */
    static void strike(ServerPlayer p, Vec3 at, Vec3 face, double size, LivingEntity bound) {
        SetPiecePayload.send(p.serverLevel(), Piece.SUN_HIT, at, at.add(face), (float) size, bound);
    }

    /** A foe struck by light that something had bent on its way: a prism, a seam, a wake, a face it glanced off (the Evolved trial). */
    static void bentHit(ServerPlayer p) { com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, NewPowers.SUNBORN); }

    /** One leg of a shot in the air. */
    private static final class Slug extends Casts.Cast {
        private final Vec3 from, to;
        private final Shot shot;
        private final LivingEntity seek;
        private final int wait, flight;
        private final List<Runnable> after;
        private final Set<Object> met;
        private final Set<UUID> struck = new HashSet<>();
        private Vec3 at;
        private int left;
        Slug(ServerPlayer p, Vec3 from, Vec3 to, Shot shot, LivingEntity seek, int wait, List<Runnable> after, Set<Object> met) {
            super(p, NewPowers.SUNBORN);
            this.from = from; this.to = to; this.shot = shot; this.seek = seek; this.wait = wait; this.after = after; this.met = met; at = from; left = shot.pierces;
            flight = SunbornGeometry.shotTicks(from, to);
            for (Object o : met) if (o instanceof UUID id) struck.add(id);
            SetPiecePayload.sendSeeded(level, Piece.SUN_SLUG, from, to, shot.heavy ? 1.8F : 1, null, wait, flight);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            int t = age - wait;
            if (t <= 0) return true;
            Vec3 next = from.lerp(to, Math.min(1, t / (double) flight));
            for (LivingEntity foe : met(at, next)) {
                struck.add(foe.getUUID()); met.add(foe.getUUID());
                hit(foe, next.subtract(at).normalize());
                if (left-- <= 0) return false;
            }
            at = next;
            if (t < flight) return true;
            for (Runnable then : after) then.run();
            return false;
        }
        private List<LivingEntity> met(Vec3 a, Vec3 b) {
            Vec3 way = b.subtract(a);
            List<LivingEntity> list = new ArrayList<>();
            for (LivingEntity t : StyleHits.foes(p, a.lerp(b, .5), way.length() * .5 + 2)) {
                if (struck.contains(t.getUUID())) continue;
                var box = t.getBoundingBox().inflate(shot.width + (t == seek ? .5 : 0));
                if (box.contains(a) || box.clip(a, b).isPresent()) list.add(t);
            }
            list.sort(Comparator.comparingDouble(t -> t.distanceToSqr(a)));
            return list;
        }
        private void hit(LivingEntity foe, Vec3 way) {
            double damage = shot.damage * (SunbornNodes.haloed(foe) || SunbornNodes.marked(p, foe) ? 1.25 : 1) * (shot.crit ? 1.5 : 1);
            boolean haloed = SunbornNodes.haloed(foe);
            Casts.hurt(p, foe, SunbornService.damage(p, damage * com.jayptucker.heroesevolved.shade.Dusk.dims(p, foe)));
            com.jayptucker.heroesevolved.entropy.Places.lit(p, foe);
            Casts.move(foe, way.multiply(1, 0, 1).scale(shot.heavy ? .45 : .12).add(0, shot.heavy ? .14 : .03, 0));
            Vec3 at = Casts.centre(foe).subtract(way.scale(foe.getBbWidth() * .5));
            strike(p, at, way.scale(-1), shot.crit || shot.heavy ? 1.4 : .9, foe);
            sound(p, at, shot.crit ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.AMETHYST_CLUSTER_BREAK, .8F, 1.5F);
            if (shot.halo) SunbornNodes.halo(p, foe);
            if (met.stream().anyMatch(o -> o instanceof Prisms.Set || o instanceof String)) bentHit(p);
            if (haloed && SunbornService.has(p, "golden_hour")) Daylight.DAYLIGHT.give(p, 2.5, false);
        }
    }

    // ---- Beams

    /** One straight stretch of a beam and who it lies on; {@code share} of it is left there, and {@code seam}: it came out of a Worldwalker's. */
    record Ray(Vec3 from, Vec3 to, List<LivingEntity> foes, BlockHitResult block, double share, boolean seam) {}

    /** A beam traced this tick: its first stretch, then whatever it was bent or split into. */
    static List<Ray> beam(ServerPlayer p, Vec3 from, Vec3 way, double range, double width, boolean clear) {
        List<Ray> rays = new ArrayList<>();
        Vec3 to = from.add(way.scale(range));
        BlockHitResult hit = clear ? clearClip(p.serverLevel(), from, to) : clip(p.serverLevel(), from, to, false);
        Vec3 end = hit.getLocation();
        Prisms.Set prism = Prisms.meets(p, from, end, Set.of());
        double toPrism = prism == null ? 1e9 : prism.met(from, end).distanceTo(from);
        Seams.Lit seam = Seams.lit(p, from, end);
        if (seam != null && seam.at().distanceTo(from) < toPrism) {
            rays.add(ray(p, from, seam.at(), width, null, 1, false));
            for (Seams.Seam out : seam.out()) {
                if (p.tickCount % 8 == 0) { Seams.through(seam.in(), out); Together.did(p, NewPowers.SUNBORN, seam.in().owner, NewPowers.WORLDWALKING, "in_every_window"); }
                Vec3 start = out.at();
                LivingEntity foe = nearest(p, start, range * .7, false);
                BlockHitResult far = clip(p.serverLevel(), start, start.add((foe != null ? Casts.centre(foe).subtract(start).normalize() : way).scale(range * .7)), false);
                rays.add(ray(p, start, far.getLocation(), width * .8, far, split(seam.out().size()), true));
            }
            return rays;
        }
        if (prism == null) { rays.add(ray(p, from, end, width, hit, 1, false)); return rays; }
        end = prism.met(from, end);
        rays.add(ray(p, from, end, width, null, 1, false));
        int n = SunbornService.has(p, "spectrum") ? 7 : 5;
        Vec3 start = end;
        List<LivingEntity> foes = StyleHits.foes(p, start, range).stream().filter(t -> StyleHits.exposed(p, start, Casts.centre(t)))
                .sorted(Comparator.comparingDouble(t -> -Casts.centre(t).subtract(start).normalize().dot(way))).limit(n).toList();
        for (int i = 0; i < Math.max(foes.size(), 3); i++) {
            Vec3 turned = i < foes.size() ? Casts.centre(foes.get(i)).subtract(start).normalize() : fan(way, i, 3, .22);
            BlockHitResult far = clip(p.serverLevel(), start, start.add(turned.scale(range)), false);
            rays.add(ray(p, start, far.getLocation(), width * .8, far, .7, false));
        }
        return rays;
    }

    private static Ray ray(ServerPlayer p, Vec3 a, Vec3 b, double width, BlockHitResult block, double share, boolean seam) {
        List<LivingEntity> on = new ArrayList<>();
        for (LivingEntity t : StyleHits.foes(p, a.lerp(b, .5), a.distanceTo(b) * .5 + 2)) {
            var box = t.getBoundingBox().inflate(width);
            if (box.contains(a) || box.clip(a, b).isPresent()) on.add(t);
        }
        return new Ray(a, b, on, block, share, seam);
    }

    /** Clear Through: glass, ice and leaves don't stop a beam. */
    private static BlockHitResult clearClip(ServerLevel level, Vec3 a, Vec3 b) {
        Vec3 way = b.subtract(a).normalize(), from = a;
        for (int i = 0; i < 24; i++) {
            BlockHitResult hit = clip(level, from, b, false);
            if (hit.getType() == HitResult.Type.MISS) return hit;
            BlockState state = level.getBlockState(hit.getBlockPos());
            if (!glass(state) && !state.is(BlockTags.ICE) && !(state.getBlock() instanceof LeavesBlock) && !state.is(Blocks.SNOW)) return hit;
            from = hit.getLocation().add(way.scale(.55));
            if (from.distanceToSqr(a) > b.distanceToSqr(a)) return BlockHitResult.miss(b, hit.getDirection(), BlockPos.containing(b));
        }
        return clip(level, from, b, false);
    }
}
