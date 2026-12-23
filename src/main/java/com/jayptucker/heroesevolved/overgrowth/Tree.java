package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * A tree: a post at first, then a trunk to stand behind, then a crown nine blocks wide that keeps off what falls from
 * above and mends whoever is under it. Picked, the whole crop comes down on whoever is beneath, or (Timber) all of it.
 */
public final class Tree extends Plant {
    /** Who has it over their head, or null. */
    GrowingOnMe grows;
    Tree(ServerPlayer p, Vec3 root, Vec3 dir, double size) {
        super(p, Kind.TREE, root, dir.multiply(1, 0, 1).lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : dir.multiply(1, 0, 1).normalize());
        this.size = size;
    }
    @Override Vec3 heart() { return root.add(0, high(), 0); }
    @Override double distance(Vec3 to) { return Math.min(Math.hypot(flat(to, root), Math.max(0, Math.max(root.y - to.y, to.y - root.y - high()))), path.isEmpty() ? 1e9 : nearest(path, to).distanceTo(to)); }
    double high() { return tree(growth, age, size, is(LIFT)); }
    @Override protected List<AABB> body() {
        double r = trunk(growth, size) + .1;
        if (is(LEAN)) return path.stream().map(at -> new AABB(at, at).inflate(.5)).toList();
        return List.of(new AABB(root.x - r, root.y, root.z - r, root.x + r, root.y + high(), root.z + r));
    }

    @Override protected boolean live() {
        if (is(CARRIED)) { if (grows != null) grows.tick(); shots(); return true; }
        if (is(LIFT) && age <= LIFT_TICKS + 1) lifts();
        else if (age <= 9) grownUnder();
        shots();
        if (age % 20 == 0 && has(p, "cool_shade")) for (LivingEntity f : Casts.friends(p, root, crown(growth, size) + 4, true)) if (flat(f.position(), root) < crown(growth, size) + .5) f.clearFire();
        return true;
    }
    @Override protected boolean lasts() { return super.lasts() || has(p, "evergreen") && !is(LEAN) && !is(LIFT); }
    @Override protected int stays() { return is(LIFT) || is(LEAN) ? 300 : super.stays(); }

    @Override protected void let() { if (grows != null) grows.lost(); }

    /** What falls from above stops in the crown, and what is shot along the ground in the trunk. */
    private void shots() {
        double high = high(), r = trunk(growth, size) + .15, c = crown(growth, size);
        for (Projectile shot : Shots.near(p, root.add(0, high * .5, 0), high * .5 + c + 3)) {
            Vec3 from = shot.position(), to = from.add(shot.getDeltaMovement());
            for (int i = 0, n = Math.max(1, (int) Math.ceil(from.distanceTo(to) / .3)); i <= n; i++) {
                Vec3 at = from.lerp(to, i / (double) n);
                double d = flat(at, root);
                boolean trunk = d < r && at.y > root.y && at.y < root.y + high, leaves = growth > GROWN && !is(BARE) && shot.getDeltaMovement().y < -.15 && at.y > root.y + high - .4 && Math.hypot(d / c, (at.y - root.y - high) / (c * .55)) < 1;
                if (!trunk && !leaves) continue;
                show(p, Piece.OG_CHIPS, at, at.subtract(shot.getDeltaMovement().normalize()), .8, null, trunk ? 1 : 0);
                sound(p, at, trunk ? SoundEvents.WOOD_HIT : SoundEvents.AZALEA_LEAVES_HIT, 1, .9F);
                shot.discard();
                break;
            }
        }
    }

    /** Whoever stands on the spot goes up with it. */
    private void lifts() {
        double top = root.y + high();
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(root, root).inflate(1.9, 0, 1.9).expandTowards(0, LIFTS + 3, 0).expandTowards(0, -1, 0), t -> t.isAlive() && !Casts.boss(t))) {
            if (t.getY() > top + 1.4) continue;
            double up = Math.min(1.3, tree(growth, age + 1.0, size, true) - high() + Math.max(0, top - t.getY()) * .6);
            Vec3 v = t.getDeltaMovement();
            StyleMotion.push(t, new Vec3(v.x * .5, Math.max(.04, up), v.z * .5));
            t.resetFallDistance();
            if (t instanceof ServerPlayer f) StyleMotion.cushion(f, 60);
        }
    }
    /** One coming up under somebody: a friend is lifted off it to one side, a foe thrown. */
    private void grownUnder() {
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(root, root).inflate(.55, 0, .55).expandTowards(0, high() + .3, 0), t -> t.isAlive() && !Casts.boss(t) && t.getY() < root.y + high())) {
            Vec3 out = t.position().subtract(root).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-3 ? StyleHits.right(dir) : out.normalize();
            StyleMotion.push(t, out.scale(.22).add(0, .42, 0));
        }
    }

    // ---- Picked

    @Override protected void strike(Aim aim, double k) {
        if (has(p, "timber") && !is(LEAN)) { timber(aim, k); return; }
        double high = high(), r = Math.max(2, crown(growth, size) + .4);
        Vec3 top = root.add(0, high, 0);
        show(p, Piece.OG_CROP, top, root, r, null, stage() | (int) Math.min(255, high * 8) << 4);
        sound(p, top, SoundEvents.AZALEA_LEAVES_BREAK, 1.6F, .6F);
        later(p, CROP_FALLS, () -> {
            sound(p, root, SoundEvents.SLIME_BLOCK_BREAK, 1.4F, .6F);
            sound(p, root, SoundEvents.WOOD_FALL, 1.6F, .7F);
            shake(p, root, 14, .2F + .15F * (float) k, 7);
            for (LivingEntity t : StyleHits.foes(p, root, r + 6)) if (flat(t.position(), root) <= r + t.getBbWidth() * .5 && t.getY() < root.y + high && t.getY() > root.y - 4) {
                OvergrowthService.strike(p, t, damage(p, CROP * k), Casts.centre(t).add(0, 2, 0), 1 + .5 * k);
                Casts.move(t, t.position().subtract(root).multiply(1, 0, 1).normalize().scale(.2).add(0, .22, 0));
            }
        });
    }

    /** Timber: all of it comes down where you look. The line it will lie on is shown as it leans. */
    private void timber(Aim aim, double k) {
        Vec3 way = aim.at().subtract(root).multiply(1, 0, 1);
        Vec3 dir = way.lengthSqr() < .5 ? StyleHits.level(aim.by()) : way.normalize();
        double long_ = Math.min(TIMBER_LONG, Math.max(5, high() * 2)) * (stage() == 2 ? 1 : .7);
        Vec3 end = root.add(dir.scale(long_));
        show(p, Piece.OG_TIMBER, root, ground(p, end.add(0, 2, 0)), Math.max(.4, trunk(growth, size)), null, TIMBER_FALLS | seed << 8 | (int) Math.min(255, crown(growth, size) * 10) << 20);
        // What comes down is the tree itself, so nothing is left standing to go brown.
        wither(com.jayptucker.heroesevolved.network.PlantPayload.QUIET);
        sound(p, root, SoundEvents.WOOD_BREAK, 1.6F, .4F);
        later(p, TIMBER_FALLS, () -> {
            Set<LivingEntity> hit = new HashSet<>();
            for (double at = .8; at < long_; at += 1.2) {
                Vec3 spot = ground(p, root.add(dir.scale(at)).add(0, 2, 0));
                for (LivingEntity t : StyleHits.foes(p, spot.add(0, .5, 0), 1.7)) if (hit.add(t)) {
                    OvergrowthService.strike(p, t, damage(p, TIMBER * k), Casts.centre(t).add(0, 2, 0), 1.6);
                    Casts.move(t, StyleHits.right(dir).scale(Math.signum(t.position().subtract(root).dot(StyleHits.right(dir))) * .45).add(0, .4, 0));
                }
            }
            Vec3 middle = root.add(dir.scale(long_ * .5));
            sound(p, middle, SoundEvents.GENERIC_EXPLODE.value(), .8F, .6F);
            sound(p, middle, SoundEvents.WOOD_FALL, 2, .5F);
            shake(p, middle, 22, .5F, 12);
        });
    }

    // ---- The presses

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> { return bough(p); }
            case SPRINT -> { return lean(p); }
            case SNEAK -> {
                LivingEntity friend = Targeting.livingEntityInSight(p, 10, t -> t != p && Garden.friend(p, t));
                LivingEntity in = friend != null ? friend : p;
                Vec3 at = ground(p, in.position().add(0, .3, 0));
                if (Math.abs(at.y - in.getY()) > 2) return false;
                pose(p, friend == null ? ArmPose.OG_HOLLOW : ArmPose.OG_RAISE, 18);
                Garden.plant(new Hollow(p, at, in, HOLLOW_TICKS));
            }
            case DODGE -> {
                LivingEntity foe = target(p, 10, how);
                if (foe == null) return press(p, Press.TAP);
                pose(p, ArmPose.OG_HEAVE, 18);
                Vec3 at = ground(p, foe.position().add(0, .3, 0));
                Tree tree = new Tree(p, at, StyleHits.level(p), 1);
                tree.growth = 20;
                Garden.plant(tree);
                OvergrowthService.strike(p, foe, damage(p, 7), at, 1.3);
                Casts.hurl(p, foe, StyleHits.level(p).scale(.35).add(0, 1.05, 0), 3);
                sound(p, at, SoundEvents.WOOD_BREAK, 1.4F, .5F);
                shake(p, at, 10, .25F, 6);
            }
            default -> { if (Casts.running(p, Plan.class) != null) return false; if (!GrowingOnMe.seed(p)) Casts.start(new Plan(p)); }
        }
        return true;
    }

    /** Where it will be, first (a pair of seed leaves); let go and it comes up there, hold and it comes up under you. */
    static final class Plan extends Casts.Cast {
        private final Vec3 at;
        Plan(ServerPlayer p) {
            super(p, NewPowers.OVERGROWTH);
            at = aimed(p, 20, 2.2);
            pose(p, ArmPose.OG_RAISE, 18);
            show(p, Piece.OG_SPROUT, at, at.add(0, 1, 0), 1.6, null);
        }
        @Override protected boolean tick() {
            if (!Press.held(p, Move.TREE.key) && age >= 3) { up(); return false; }
            if (age < Press.HOLD) return true;
            if (!BARK.ring(p)) { say(p, "overgrowth.heroesevolved.bare"); up(); return false; }
            Vec3 here = ground(p, p.position().add(0, .3, 0));
            // Under a roof it only goes as high as there is room.
            pose(p, ArmPose.OG_RIDE_UP, 24);
            Tree tree = new Tree(p, here, StyleHits.level(p), 1);
            tree.state |= LIFT; tree.growth = GROWN;
            Garden.plant(tree);
            sound(p, here, SoundEvents.ROOTED_DIRT_BREAK, 1.6F, .5F);
            sound(p, here, SoundEvents.WOOD_PLACE, 1.4F, .5F);
            shake(p, here, 10, .25F, 14);
            return false;
        }
        private void up() {
            if (has(p, "evergreen")) for (Plant g : Garden.of(p)) if (g instanceof Tree t && !t.is(LEAN) && !t.is(LIFT) && !BARK.surging(p)) t.wither(0);
            Vec3 across = StyleHits.right(StyleHits.level(p));
            for (int i = 0, n = OvergrowthNodes.threes(p); i < n; i++) {
                Vec3 to = i == 0 ? at : ground(p, at.add(across.scale(i == 1 ? 4 : -4)).add(0, 2, 0));
                Tree tree = new Tree(p, to, StyleHits.level(p), 1);
                tree.counts = i == 0;
                Garden.plant(tree);
                sound(p, to, SoundEvents.ROOTED_DIRT_BREAK, 1.2F, .6F);
                for (LivingEntity t : StyleHits.foes(p, to, 1.2)) { OvergrowthService.strike(p, t, damage(p, 4), to, 1); Casts.move(t, new Vec3(0, .7, 0)); }
            }
        }
    }

    /** It comes up leaning, and you run up the trunk and off the end. */
    private static boolean lean(ServerPlayer p) {
        Vec3 way = StyleHits.level(p), at = ground(p, p.position().add(way.scale(1.6)).add(0, .6, 0));
        if (Math.abs(at.y - p.getY()) > 1.5) return false;
        List<Vec3> path = new ArrayList<>();
        for (int i = 0; i <= 12; i++) { double k = i / 12.0; path.add(at.add(way.scale(k * 9)).add(0, Math.pow(k, 1.15) * 5.2 - .15, 0)); }
        Tree tree = new Tree(p, at, way, 1);
        tree.path = path; tree.state |= LEAN; tree.growth = GROWN;
        Garden.plant(tree);
        pose(p, ArmPose.OG_RAISE, 14);
        sound(p, at, SoundEvents.WOOD_PLACE, 1.4F, .6F);
        Casts.start(new Casts.Cast(p, NewPowers.OVERGROWTH) {
            @Override protected boolean tick() {
                if (tree.isGone() || p.isShiftKeyDown()) return false;
                Vec3 end = path.getLast();
                double k = p.position().subtract(at).dot(way) / 9;
                if (k > .88 && p.getY() > end.y - 1.4) {
                    // Off the end of it like a springboard.
                    haul(p, way.scale(.72).add(0, .82, 0));
                    pose(p, ArmPose.OG_LEAP, 18);
                    sound(p, end, SoundEvents.TRIDENT_RIPTIDE_1.value(), .6F, 1.4F);
                    return false;
                }
                if (k > .02 && k < .95 && nearest(path, p.position()).distanceTo(p.position()) < 1.6) {
                    // The feet keep to the trunk as it comes up under them.
                    double y = along(path, k).y;
                    Vec3 v = p.getDeltaMovement();
                    haul(p, way.scale(Math.max(.4, v.dot(way))).add(0, Math.clamp((y - p.getY()) * .5 + .2, -.2, .6), 0));
                }
                return age < 60;
            }
        });
        return true;
    }

    /** A bough reaches out of the nearest trunk, wall or cliff, and you land on it. */
    private static boolean bough(ServerPlayer p) {
        Vec3 to = p.position().add(p.getDeltaMovement().multiply(4, 0, 4)).add(0, -1.1, 0), best = null;
        double least = 11;
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            Vec3 dir = new Vec3(Math.cos(a), -.08, Math.sin(a));
            BlockHitResult hit = p.level().clip(new ClipContext(to, to.add(dir.scale(11)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceTo(to) < least) { least = hit.getLocation().distanceTo(to); best = hit.getLocation(); }
        }
        for (Plant g : Garden.near(p.level(), to, 12)) if (g instanceof Tree t && !t.is(LEAN) && to.y < t.root.y + t.high() && flat(t.root, to) < least) { least = flat(t.root, to); best = new Vec3(t.root.x, to.y - .6, t.root.z); }
        if (best == null) { say(p, "overgrowth.heroesevolved.no_bough"); return false; }
        Vec3 out = to.subtract(best).multiply(1, 0, 1);
        out = out.lengthSqr() < .05 ? StyleHits.level(p) : out.normalize();
        Vec3 end = to.add(out.scale(1.4));
        List<Vec3> path = new ArrayList<>();
        int n = Math.max(3, (int) best.distanceTo(end));
        for (int i = 0; i <= n; i++) { double k = i / (double) n; path.add(best.lerp(end, k).add(0, Math.sin(Math.PI * Math.min(1, k * 1.2)) * .25, 0)); }
        Garden.plant(new Bough(p, best, out, path));
        pose(p, ArmPose.OG_LANDED, 16);
        StyleMotion.cushion(p, 60);
        sound(p, best, SoundEvents.WOOD_PLACE, 1.3F, .7F);
        return true;
    }

    public static final class Bough extends Plant {
        Bough(ServerPlayer p, Vec3 root, Vec3 dir, List<Vec3> path) { super(p, Kind.BOUGH, root, dir); this.path = path; growth = GROWN; }
        @Override protected int stays() { return 200; }
        @Override protected List<AABB> body() { return path.stream().map(at -> new AABB(at, at).inflate(.3)).toList(); }
        @Override protected boolean live() {
            if (age < 5) { double d = nearest(path, p.position()).y - p.getY(); if (Math.abs(d) < 1.6 && !p.onGround()) haul(p, p.getDeltaMovement().multiply(.5, 0, .5).add(0, Math.max(-.2, d * .4), 0)); }
            return true;
        }
        @Override protected void strike(Aim aim, double k) {}
    }

    // ---- A hollow trunk

    /** Closed round somebody: nothing gets in, and it opens the moment they step out. */
    static final class Hollow extends Plant {
        private final int ticks;
        Hollow(ServerPlayer p, Vec3 at, LivingEntity in, int ticks) {
            super(p, Kind.HOLLOW, at, StyleHits.level(p));
            on = in; growth = GROWN; size = 1; this.ticks = ticks;
            sound(p, at, SoundEvents.WOOD_PLACE, 1.4F, .6F);
            sound(p, at, SoundEvents.AZALEA_LEAVES_PLACE, 1.2F, .7F);
        }
        @Override Vec3 heart() { return root.add(0, 1.2, 0); }
        @Override protected List<AABB> body() { return List.of(new AABB(root.x - HOLLOW, root.y, root.z - HOLLOW, root.x + HOLLOW, root.y + HOLLOW_HIGH, root.z + HOLLOW)); }
        @Override protected int stays() { return 400; }
        @Override protected boolean live() {
            if (on == null || !on.isAlive() || age > ticks || age > 6 && flat(on.position(), root) > .75 || Math.abs(on.getY() - root.y) > 1.6) { sound(p, root, SoundEvents.WOOD_BREAK, 1, .9F); wither(0); return false; }
            on.clearFire();
            // Whoever else is standing there is eased out of it.
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, body().getFirst(), t -> t != on && t.isAlive() && !Casts.boss(t))) StyleMotion.push(t, t.position().subtract(root).multiply(1, 0, 1).normalize().scale(.4).add(0, .1, 0));
            return true;
        }
        @Override protected void strike(Aim aim, double k) {}
    }
    /** Whether they are shut in one (or wood has closed over them: Pocket Seed). */
    static boolean inside(LivingEntity t) {
        for (Plant g : Garden.near(t.level(), t.position(), 2)) if (g.kind == Kind.HOLLOW && g.on == t) return true;
        return false;
    }
}
