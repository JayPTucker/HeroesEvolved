package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * Thorns in a line (or a ring, or arched over like a bower): cover that lets friends through, stops shots, catches foes,
 * and once it is in blossom leans over and walks at them. Its path is points along the ground, a little apart.
 */
public final class Hedge extends Plant {
    /** Who it has just had hold of, and until when it leaves them be. */
    private final Map<UUID, Long> caught = new HashMap<>();
    private double walked;

    Hedge(ServerPlayer p, Vec3 root, Vec3 dir, List<Vec3> path) {
        super(p, Kind.HEDGE, root, dir);
        this.path = new ArrayList<>(path);
        if (has(p, "blackthorn")) state |= TALL;
    }

    /** A line of it across {@code dir}, laid over the ground. */
    static Hedge line(ServerPlayer p, Vec3 at, Vec3 dir, double length) {
        Vec3 across = StyleHits.right(dir);
        List<Vec3> path = new ArrayList<>();
        int n = (int) Math.round(length / .7);
        double y = at.y;
        for (int i = 0; i <= n; i++) {
            // A gentle bow, open toward its planter.
            double u = (i / (double) n - .5) * 2;
            Vec3 to = ground(p, at.add(across.scale(u * length * .5)).subtract(dir.scale(u * u * .7)).add(0, 1.2, 0));
            path.add(Math.abs(to.y - y) > 3 ? new Vec3(to.x, y, to.z) : to);
            if (Math.abs(to.y - y) <= 3) y = to.y;
        }
        return new Hedge(p, path.get(path.size() / 2), dir, path);
    }
    static Hedge ring(ServerPlayer p, Vec3 at, double r, boolean roof) {
        List<Vec3> path = new ArrayList<>();
        int n = (int) Math.round(Math.PI * 2 * r / .7);
        for (int i = 0; i <= n; i++) {
            double a = Math.PI * 2 * i / n;
            Vec3 to = ground(p, at.add(Math.cos(a) * r, 1.2, Math.sin(a) * r));
            path.add(Math.abs(to.y - at.y) > 3 ? new Vec3(to.x, at.y, to.z) : to);
        }
        path.set(n, path.getFirst());
        Hedge ring = new Hedge(p, at, StyleHits.level(p), path);
        if (roof) ring.state |= ROOF;
        return ring;
    }
    private boolean closed() { return path.size() > 3 && path.getFirst().distanceToSqr(path.getLast()) < .3; }

    @Override Vec3 heart() { return path.get(path.size() / 2).add(0, high() * .55, 0); }
    double high() { return hedge(growth, age, is(TALL)) * size; }
    @Override protected List<AABB> body() {
        double high = high();
        return path.stream().map(at -> new AABB(at.x - HEDGE_THICK, at.y - .2, at.z - HEDGE_THICK, at.x + HEDGE_THICK, at.y + high, at.z + HEDGE_THICK)).toList();
    }

    // ---- What it does

    @Override protected boolean live() {
        shots();
        if (age % 4 == 0) thorns();
        if (ripe() && age % 10 == 0 && !closed()) walks();
        if (age % 20 == 0 && has(p, "cool_shade")) for (LivingEntity f : Casts.friends(p, root, length(path) * .5 + 4, true)) if (distance(f.position()) < 3) f.clearFire();
        return true;
    }

    /** What is shot at it stays in it; under a bower, whatever comes from above as well. */
    private void shots() {
        double high = high(), reach = length(path) * .5 + 5;
        for (Projectile shot : Shots.near(p, closed() ? root : heart(), reach)) {
            Vec3 from = shot.position(), to = from.add(shot.getDeltaMovement()), met = null;
            for (int i = 0, n = Math.max(1, (int) Math.ceil(from.distanceTo(to) / .35)); i <= n && met == null; i++) {
                Vec3 at = from.lerp(to, i / (double) n), near = nearest(path, at);
                if (at.y > near.y - .3 && at.y < near.y + high && flat(at, near) < .6) met = at;
                else if (is(ROOF) && flat(at, root) < flat(path.getFirst(), root) + .3 && at.y > root.y + high && at.y < root.y + high + 1.6) met = at;
            }
            if (met == null) continue;
            show(p, Piece.OG_CHIPS, met, met.subtract(shot.getDeltaMovement().normalize()), .8, null, stage());
            sound(p, met, SoundEvents.AZALEA_LEAVES_HIT, 1.2F, .8F);
            sound(p, met, SoundEvents.ARROW_HIT, .5F, 1.2F);
            shot.discard();
        }
    }

    /** Foes that touch it are held on it a second and a half, then let go for two; everyone against it is pricked. */
    private void thorns() {
        long now = level.getGameTime();
        for (LivingEntity t : StyleHits.foes(p, closed() ? root : path.get(path.size() / 2), length(path) * .5 + 1.5)) {
            Vec3 near = nearest(path, t.position());
            double d = flat(near, t.position());
            if (d > HEDGE_THICK + t.getBbWidth() * .5 + .42 || t.getY() > near.y + high() || t.getY() < near.y - 1.5) continue;
            if (age % 12 == 0) prick(p, t, damage(p, .8 + .5 * stage()));
            Long until = caught.get(t.getUUID());
            if (until != null && now < until) continue;
            caught.put(t.getUUID(), now + 70);
            Captives.hold(p, t, Captives.How.ROOTED, 30);
            show(p, Piece.OG_SNAG, near.add(0, Math.min(high() * .5, t.getBbHeight() * .5), 0), Casts.centre(t), 1, t, 30);
            sound(p, near, SoundEvents.SWEET_BERRY_BUSH_BREAK, 1, .8F);
        }
        if (caught.size() > 24) caught.values().removeIf(u -> u < now);
    }

    /** It leans over and roots again further on: a block a second, at the nearest foe, eight blocks in all (Creeping: 24). */
    private void walks() {
        double most = has(p, "creeping") ? 24 : 8;
        if (is(TALL) || walked >= most) return;
        LivingEntity foe = StyleHits.foes(p, path.get(path.size() / 2), 18).stream().min(Comparator.comparingDouble(t -> distance(t.position()))).orElse(null);
        if (foe == null || distance(foe.position()) < .9) return;
        Vec3 way = foe.position().subtract(nearest(path, foe.position())).multiply(1, 0, 1).normalize().scale(HEDGE_WALKS * 10);
        List<Vec3> next = new ArrayList<>();
        for (Vec3 at : path) {
            Vec3 to = ground(p, at.add(way).add(0, 1.1, 0));
            if (Math.abs(to.y - at.y) > 1.2 || !level.getBlockState(BlockPos.containing(to.add(0, .4, 0))).getCollisionShape(level, BlockPos.containing(to.add(0, .4, 0))).isEmpty()) return;
            next.add(to);
        }
        path = next;
        root = path.get(path.size() / 2);
        walked += HEDGE_WALKS * 10;
        if ((state & WALKS) == 0) state |= WALKS;
        tell();
        if (age % 20 == 0) sound(p, root, SoundEvents.AZALEA_LEAVES_STEP, 1, .6F);
    }
    @Override protected int stays() { return has(p, "creeping") ? STAYS * 2 : STAYS; }

    /** Every thorn on it flies where they look: a wall of them as wide as the hedge. */
    @Override protected void strike(Aim aim, double k) {
        double high = high(), long_ = length(path);
        Vec3 middle = closed() ? root.add(0, 1, 0) : heart();
        boolean out = closed();
        Vec3 way = aim.from(middle);
        sound(p, middle, SoundEvents.CROSSBOW_SHOOT, 1.2F, .7F);
        sound(p, middle, SoundEvents.ARROW_SHOOT, 1.2F, 1.4F);
        Set<LivingEntity> hit = new HashSet<>();
        int n = Math.max(2, (int) Math.round(long_ / 1.4));
        for (int i = 0; i < n; i++) {
            Vec3 from = along(path, (i + .5) / n).add(0, high * .55, 0);
            // A ring's thorns fly straight out of it; a line's close a little on what they are aimed at.
            Vec3 dir = out ? from.subtract(root.add(0, high * .55, 0)).normalize() : aim.at().subtract(from).normalize().scale(.35).add(way).normalize();
            Vec3 end = level.clip(new net.minecraft.world.level.ClipContext(from, from.add(dir.scale(out ? 9 : 18)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getLocation();
            show(p, Piece.OG_VOLLEY, from, end, Math.min(3, high * .5) + (stage() == 2 ? 20 : 0), null, stage());
            for (LivingEntity t : StyleHits.foes(p, from.lerp(end, .5), from.distanceTo(end) * .5 + 1)) {
                if (hit.contains(t) || t.getBoundingBox().inflate(.75, high * .4, .75).clip(from, end).isEmpty() && !t.getBoundingBox().inflate(.75, high * .4, .75).contains(from)) continue;
                hit.add(t);
                later(p, Math.max(1, (int) (Casts.centre(t).distanceTo(from) / THORN)), () -> {
                    OvergrowthService.strike(p, t, damage(p, VOLLEY * k), Casts.centre(t).subtract(dir), .9 + .4 * k);
                    Casts.move(t, dir.multiply(1, 0, 1).scale(.3 + .3 * k).add(0, .15, 0));
                });
            }
        }
    }

    /** Blackthorn: whoever strikes a friend standing behind it gets a thorn too. */
    static void behind(LivingEntity friend, LivingEntity by) {
        for (Plant g : Garden.near(friend.level(), friend.position(), 3)) if (g instanceof Hedge h && h.is(TALL) && Garden.friend(h.p, friend) && Garden.foe(h.p, by)) {
            Garden.thorn(h.p, nearest(h.path, by.position()).add(0, 1.6, 0), by, 2.5);
            return;
        }
    }

    // ---- The presses

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> { Casts.stop(p, Landing.class); Casts.start(new Landing(p)); }
            case SPRINT -> { Casts.stop(p, Trailing.class); pose(p, ArmPose.OG_TRAIL, 24); Casts.start(new Trailing(p)); }
            case SNEAK -> {
                pose(p, ArmPose.OG_BOWER, 20);
                Garden.plant(ring(p, ground(p, p.position().add(0, .3, 0)), BOWER_WIDE, true));
                sound(p, p.position(), SoundEvents.AZALEA_LEAVES_PLACE, 1.4F, .7F);
            }
            case DODGE -> {
                LivingEntity foe = target(p, 8, how);
                Vec3 way = foe == null ? StyleHits.level(p) : foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                pose(p, ArmPose.OG_CANE, 14);
                Garden.plant(new Cane(p, ground(p, p.position().add(way.scale(1.15)).add(0, .6, 0)), way));
            }
            default -> { Casts.stop(p, Draw.class); Casts.start(new Draw(p)); }
        }
        return true;
    }

    /** A tap lays a line of it across the way they look; held, it goes on wherever they aim. */
    static final class Draw extends Casts.Cast {
        private static final double MOST = 15;
        private final Hedge hedge;
        private boolean drawing;
        private int rings;
        Draw(ServerPlayer p) {
            super(p, NewPowers.OVERGROWTH);
            pose(p, ArmPose.OG_RAISE, 16);
            Vec3 way = StyleHits.level(p), at = aimed(p, 9, 2.6);
            hedge = Garden.plant(line(p, at, way, HEDGE_LONG));
            for (int i = 1, n = OvergrowthNodes.threes(p); i < n; i++) { Hedge more = line(p, ground(p, at.add(way.scale(i * 2.6)).add(0, 1, 0)), way, HEDGE_LONG); more.counts = false; Garden.plant(more); }
        }
        @Override protected boolean tick() {
            if (hedge.isGone() || !Press.held(p, Move.HEDGE.key)) return false;
            if (age < Press.HOLD) return true;
            if (!drawing) {
                if (!BARK.ring(p)) { say(p, "overgrowth.heroesevolved.bare"); return false; }
                drawing = true; rings = 1;
                hedge.feed();
                pose(p, ArmPose.OG_DRAW, 70);
                // It turns toward the end they look at.
                Vec3 at = aimed(p, 11, 1.5);
                if (flat(hedge.path.getFirst(), at) < flat(hedge.path.getLast(), at)) hedge.path = new ArrayList<>(hedge.path.reversed());
                hedge.tell();
                show(p, Piece.OG_FED, hedge.root, hedge.root.add(0, 1, 0), 1.6, null, 1);
            }
            Vec3 at = aimed(p, 12, 1.5), last = hedge.path.getLast();
            double d = flat(at, last);
            int n = 0;
            while (d > .7 && length(hedge.path) < MOST && n < 2) {
                Vec3 to = ground(p, last.add(at.subtract(last).multiply(1, 0, 1).normalize().scale(.7)).add(0, 1.2, 0));
                if (Math.abs(to.y - last.y) > 2.5) break;
                hedge.path.add(last = to); n++;
                d = flat(at, last);
            }
            if (n > 0) { hedge.more(n); if (age % 4 == 0) sound(p, last, SoundEvents.AZALEA_LEAVES_PLACE, .8F, .8F); }
            return age < 80 && length(hedge.path) < MOST;
        }
    }

    /** A ring of it closes round where you land. */
    static final class Landing extends Casts.Cast {
        Landing(ServerPlayer p) { super(p, NewPowers.OVERGROWTH); pose(p, ArmPose.OG_STOMP, 60); StyleMotion.cushion(p, 80); }
        @Override protected boolean tick() {
            if (age < 2 || !p.onGround() && !p.isInWater()) return age < 100;
            Vec3 at = ground(p, p.position().add(0, .3, 0));
            pose(p, ArmPose.OG_LANDED, 14);
            Garden.plant(ring(p, at, RING_WIDE, false));
            sound(p, at, SoundEvents.AZALEA_LEAVES_PLACE, 1.5F, .6F);
            shake(p, at, 8, .15F, 5);
            for (LivingEntity t : StyleHits.foes(p, at, RING_WIDE - .4)) { OvergrowthService.strike(p, t, damage(p, 2), at, .7); Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.75).add(0, .4, 0)); }
            return false;
        }
        @Override protected void end() { StyleMotion.cushion(p, 30); }
    }

    /** It comes up behind you, along the way you ran. */
    static final class Trailing extends Casts.Cast {
        private static final double MOST = 12;
        private Hedge hedge;
        private Vec3 last;
        Trailing(ServerPlayer p) { super(p, NewPowers.OVERGROWTH); last = ground(p, p.position().add(0, .3, 0)); }
        @Override protected boolean tick() {
            Vec3 now = ground(p, p.position().add(0, .3, 0));
            if (flat(now, last) < .7) return age < 50;
            if (Math.abs(now.y - last.y) > 3) return false;
            Vec3 way = now.subtract(last).multiply(1, 0, 1).normalize();
            if (hedge == null) hedge = Garden.plant(new Hedge(p, last, way, List.of(last, now)));
            else if (hedge.isGone()) return false;
            else { hedge.path.add(now); hedge.more(1); }
            if (hedge.path.size() % 3 == 0) sound(p, now, SoundEvents.AZALEA_LEAVES_PLACE, .9F, .9F);
            last = now;
            return length(hedge.path) < MOST && age < 60;
        }
    }

    // ---- One cane

    /** Whips up between you and them, and takes the next blow. */
    static final class Cane extends Plant {
        Cane(ServerPlayer p, Vec3 at, Vec3 way) {
            super(p, Kind.CANE, at, way);
            path = new ArrayList<>(List.of(at.subtract(StyleHits.right(way).scale(.5)), at.add(StyleHits.right(way).scale(.5))));
            growth = GROWN;
            sound(p, at, SoundEvents.TRIDENT_RIPTIDE_1.value(), .5F, 1.9F);
        }
        @Override protected int stays() { return 1; }
        @Override protected boolean live() { if (age < 70) return true; wither(0); return false; }
        @Override protected void strike(Aim aim, double k) {}
    }
    /** Whether a cane of theirs stands in the way of this blow; it breaks on it, and answers. */
    static boolean parried(ServerPlayer p, LivingEntity by) {
        Cane cane = Casts.running(p, Cane.class);
        if (cane == null || cane.isGone() || cane.root.distanceTo(p.position()) > 3) return false;
        Vec3 at = cane.root.add(0, 1.2, 0);
        show(p, Piece.OG_CHIPS, at, by != null ? Casts.centre(by) : at.add(cane.dir), 1.3, null, 1);
        sound(p, at, SoundEvents.SHIELD_BLOCK, .8F, 1.4F);
        cane.wither(com.jayptucker.heroesevolved.network.PlantPayload.CUT);
        if (by != null && by.distanceTo(p) < 6) { OvergrowthService.strike(p, by, damage(p, 3), at, .8); Casts.move(by, by.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.5).add(0, .2, 0)); }
        return true;
    }
}
