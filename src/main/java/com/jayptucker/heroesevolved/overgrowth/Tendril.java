package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.capture.Downed;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * A vine rooted where its planter stood, with hold of somebody. A foe is on a leash: the older the vine the shorter it
 * is, and it pulls toward the root through whatever lies between, so a leash rooted behind a hedge drags its foe into the
 * thorns. A friend is caught, carried or drawn in, and let go. {@code size} is how long the leash was when it took hold.
 */
public final class Tendril extends Plant {
    /** What it is for: a leash on a foe, a friend to carry, or a snare that waits for a foot. */
    private boolean struck, whipped;
    private int felt = -1, hung;
    /** A friend holding on (Soft Landing) goes where their planter goes. */
    private int carried;

    private Tendril(ServerPlayer p, Kind kind, Vec3 root, LivingEntity on, double first) {
        super(p, kind, root, StyleHits.level(p));
        this.on = on; size = Math.max(HELD_AT, first); off = new Vec3(0, .55, 0);
    }
    static Tendril leash(ServerPlayer p, Vec3 root, LivingEntity on) { return new Tendril(p, Kind.TENDRIL, root, on, root.distanceTo(on.position())); }

    static double range(ServerPlayer p) { return has(p, "long_line") ? TENDRIL * 2 : TENDRIL; }

    @Override Vec3 heart() { return on != null ? Casts.centre(on) : root.add(0, kind == Kind.SNARE ? .5 : .3, 0); }
    @Override double distance(Vec3 to) { return Math.min(root.distanceTo(to), on == null ? 1e9 : on.position().distanceTo(to)); }
    @Override protected List<AABB> body() {
        List<AABB> out = new ArrayList<>();
        out.add(new AABB(root, root).inflate(.35, 0, .35).expandTowards(0, kind == Kind.SNARE ? 1 : .8, 0));
        if (on != null) {
            Vec3 to = Casts.centre(on);
            int n = Math.min(12, (int) root.distanceTo(to));
            for (int i = 1; i < n; i++) { Vec3 at = root.lerp(to, i / (double) n); out.add(new AABB(at, at).inflate(.22)); }
        }
        return out;
    }

    // ---- What it does

    @Override protected boolean live() {
        if (on != null && (!on.isAlive() || on.isRemoved() || on.level() != level || on.position().distanceTo(root) > size + 14)) {
            boolean dead = !on.isAlive();
            LivingEntity was = on;
            let();
            on = null;
            if (dead && has(p, "bitter_harvest")) Burr.harvest(this, was);
            if (kind == Kind.SNARE) { wither(0); return false; }
            felt = 0; tell();
        }
        if (on == null) return kind == Kind.SNARE ? waits() : feels();
        if (!Garden.foe(p, on)) return Garden.friend(p, on) ? carries() : drop();
        if (kind == Kind.SNARE) return hangs();
        pulls();
        return true;
    }
    private boolean drop() { wither(0); return false; }

    /** Nobody on it: with Reaching learned it feels round for another, else it lets the ground have it back. */
    private boolean feels() {
        if (felt < 0) felt = 0;
        felt++;
        if (!has(p, "reaching")) { if (felt > 20) return drop(); return true; }
        if (felt % 10 == 0) {
            LivingEntity next = StyleHits.foes(p, root, 8).stream().filter(t -> held(p, t) == null).min(Comparator.comparingDouble(t -> t.distanceToSqr(root))).orElse(null);
            if (next != null) take(next);
        }
        return felt < 160 || drop();
    }
    /** Has hold of them. */
    void take(LivingEntity t) {
        on = t; felt = -1; size = Math.max(HELD_AT, root.distanceTo(t.position()));
        speed(); tell();
        sound(p, t.position(), SoundEvents.VINE_PLACE, 1, .8F);
        sound(p, t.position(), SoundEvents.LEASH_KNOT_PLACE, 1, .7F);
        if (Garden.foe(p, t)) OvergrowthService.strike(p, t, damage(p, 2), root.add(0, .5, 0), .7);
    }

    /** The leash: a pull along the ground, eased, never a teleport, that gets shorter by itself. */
    private void pulls() {
        LivingEntity t = on;
        boolean strikes = t.swinging && t.swingTime <= 1;
        if (strikes && !struck && has(p, "tight_rein")) { size = Math.max(HELD_AT, size - 1); tell(); sound(p, t.position(), SoundEvents.LEASH_KNOT_PLACE, .7F, 1.3F); }
        struck = strikes;
        if (Casts.boss(t)) { OvergrowthNodes.deepHold(p, t); return; }
        double long_ = GrowthGeometry.leash(growth, size), over = t.position().distanceTo(root) - long_;
        if (over > .1) {
            Vec3 way = root.subtract(t.position());
            // Along the ground while they stand on it; anything that flies comes down too.
            way = t.onGround() && way.y < 1.2 ? way.multiply(1, 0, 1) : way;
            Vec3 v = t.getDeltaMovement(), pull = way.lengthSqr() < 1e-4 ? Vec3.ZERO : way.normalize().scale(Math.min(stage() == 2 ? .62 : .42, .08 + over * .16));
            double along = v.dot(pull.normalize());
            // What they walk away with is taken off them; what they do across the leash is their own.
            Vec3 kept = along < 0 ? v.subtract(pull.normalize().scale(along)) : v.scale(.7);
            StyleMotion.push(t, new Vec3(kept.x * .7 + pull.x, t.onGround() ? Math.max(kept.y, t.horizontalCollision ? .3 : 0) : kept.y * .8 + pull.y, kept.z * .7 + pull.z));
        }
        if (ripe() && t.position().distanceTo(root) < HELD_AT + 1 && age % 5 == 0) Captives.hold(p, t, Captives.How.HELD, 12);
        if (ripe() && has(p, "strangler") && age % 10 == 0) { prick(p, t, damage(p, 1.4)); if (age % 20 == 0) sound(p, t.position(), SoundEvents.VINE_STEP, 1, .5F); }
    }

    /** A friend at the end of it: a fall is caught and set down, and they are drawn to where it is rooted. Sneaking lets go. */
    private boolean carries() {
        LivingEntity t = on;
        carried++;
        boolean downed = Downed.downed(t), soft = has(p, "soft_landing") && !downed;
        if (t.isShiftKeyDown() && carried > 8) return drop();
        if (soft && carried > 20) root = p.position();
        double d = t.position().distanceTo(root);
        Vec3 way = root.add(0, .3, 0).subtract(t.position()), v = t.getDeltaMovement();
        double slack = soft ? 3 : 1.8;
        if (!t.onGround() && v.y < -.25) StyleMotion.push(t, new Vec3(v.x * .8, Math.max(v.y, -.55) * .8, v.z * .8));
        if (d > slack) {
            Vec3 pull = way.normalize().scale(Math.min(.75, .15 + (d - slack) * .12));
            StyleMotion.push(t, new Vec3(pull.x, t.onGround() && way.y < .8 ? (t.horizontalCollision ? .42 : v.y) : pull.y, pull.z));
        }
        t.resetFallDistance();
        if (t instanceof ServerPlayer f) StyleMotion.cushion(f, 20);
        if (age % 10 == 0 && soft) tell();
        return !(soft ? carried > 300 : d <= slack && t.onGround() || carried > 120) || drop();
    }

    /** A bent sapling: the first foe to step there goes up by one ankle. */
    private boolean waits() {
        if (age < 10 || age % 2 != 0) return true;
        for (LivingEntity t : StyleHits.foes(p, root.add(0, .3, 0), 1.1)) {
            on = t; size = 1; whipped = true; hung = 0;
            state &= ~ASLEEP;
            speed(); tell();
            sound(p, root, SoundEvents.TRIDENT_RIPTIDE_1.value(), .7F, 1.5F);
            sound(p, root, SoundEvents.LEASH_KNOT_PLACE, 1, .6F);
            OvergrowthService.strike(p, t, damage(p, 3), root, .9);
            break;
        }
        return true;
    }
    private boolean hangs() {
        hung++;
        if (Casts.boss(on)) { on.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false, true), p); return hung < 40 || drop(); }
        // A player works loose in three seconds; a creature hangs there until it's picked, or for fifteen.
        if (hung > (on instanceof ServerPlayer ? 60 : 300)) return drop();
        Captives.Captive c = Captives.hold(p, on, Captives.How.HUNG, 12);
        if (c != null) c.at = root.add(0, Math.max(.6, HANGS - on.getBbHeight() * .5 + .6), 0);
        return true;
    }

    @Override protected void let() { if (on != null && Garden.foe(p, on)) { Captives.Captive c = Captives.of(on); if (c != null && c.owner == p) Captives.free(on); } }

    /** Snaps up like a spring, and throws whoever it has where you look. */
    @Override protected void strike(Aim aim, double k) {
        if (on == null || !Garden.foe(p, on)) {
            // Nobody on it: it lashes out at whoever is near the root.
            LivingEntity near = StyleHits.foes(p, root, 4).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(root))).orElse(null);
            show(p, Piece.OG_LASH, root, near != null ? Casts.centre(near) : root.add(aim.from(root).scale(3.5)), 1, near, 0);
            if (near != null) { OvergrowthService.strike(p, near, damage(p, SNAP * .7 * k), root, .9); Casts.move(near, near.position().subtract(root).multiply(1, 0, 1).normalize().scale(.5).add(0, .35, 0)); }
            return;
        }
        LivingEntity t = on;
        Captives.free(t);
        // Looking at the one it holds means away from you; looking elsewhere, that is where they go.
        Vec3 way = aim.foe() == t || aim.foe() == null && aim.at().distanceTo(Casts.centre(t)) < 2 ? aim.by().getLookAngle() : aim.from(Casts.centre(t));
        Vec3 flat = way.multiply(1, 0, 1), go = (flat.lengthSqr() < .01 ? StyleHits.level(aim.by()) : flat.normalize()).scale(.6 + .95 * k).add(0, .38 + .3 * k + Math.max(0, way.y) * .4, 0);
        show(p, Piece.OG_LASH, root, Casts.centre(t), 1 + k, t, 1);
        sound(p, t.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .6F, 1.7F);
        OvergrowthService.strike(p, t, damage(p, SNAP * k), root.add(0, .4, 0), 1 + .4 * k);
        Casts.hurl(p, t, go, damage(p, 4 * k));
    }

    static Tendril held(ServerPlayer p, LivingEntity t) { for (Plant g : Garden.of(p)) if (g instanceof Tendril v && v.on == t) return v; return null; }

    // ---- The presses

    /** Foes whose next blow is pulled wide, by whom, until when. */
    private static final Map<UUID, Long> WIDE = new HashMap<>();
    static boolean wide(LivingEntity by) { Long until = WIDE.remove(by.getUUID()); return until != null && by.level().getGameTime() < until; }

    static boolean press(ServerPlayer p, Press how) {
        double range = range(p);
        switch (how) {
            case AIR -> {
                BlockHitResult hit = ledge(p, range);
                if (hit != null) { Casts.stop(p, Coil.class); Casts.start(new Coil(p, hit.getLocation(), hit.getDirection().getStepY() > 0)); return true; }
                if (Targeting.livingEntityInSight(p, range, t -> t != p && t.isAlive()) == null) { say(p, "overgrowth.heroesevolved.no_hold"); return false; }
            }
            case SPRINT -> { pose(p, ArmPose.OG_TRIP, 16); Casts.start(new Trip(p)); return true; }
            case SNEAK -> {
                if (p.isUnderWater()) return Finds.reed(p);
                Vec3 at = aimed(p, 12, 1.4);
                if (Math.abs(at.y - p.getY()) > 8) return false;
                pose(p, ArmPose.OG_BEND_DOWN, 18);
                for (int i = 0, n = OvergrowthNodes.threes(p); i < n; i++) {
                    Vec3 to = i == 0 ? at : ground(p, at.add(StyleHits.right(StyleHits.level(p)).scale(i == 1 ? 1.8 : -1.8)).add(0, .6, 0));
                    Tendril snare = new Tendril(p, Kind.SNARE, to, null, 1);
                    snare.state |= ASLEEP; snare.counts = i == 0;
                    Garden.plant(snare);
                }
                return true;
            }
            case DODGE -> {
                LivingEntity foe = target(p, 7, how);
                if (foe != null) {
                    pose(p, ArmPose.OG_WRAP, 14);
                    WIDE.put(foe.getUUID(), p.level().getGameTime() + 100);
                    seize(p, foe, 2, true);
                    return true;
                }
            }
            default -> {}
        }
        if (how == Press.TAP || how == Press.DODGE) {
            if (Finds.scarecrow(p, range) || graft(p, range) || tie(p, range)) return true;
        }
        LivingEntity friend = Targeting.livingEntityInSight(p, range, t -> t != p && Garden.friend(p, t));
        LivingEntity foe = target(p, range, how), to = friend != null && (foe == null || foe.distanceToSqr(p) > friend.distanceToSqr(p)) ? friend : foe;
        if (to == null) {
            if (has(p, "long_line")) { BlockHitResult hit = ledge(p, range); if (hit != null && hit.getLocation().distanceTo(p.position()) > 5) return line(p, hit.getLocation()); }
            say(p, "overgrowth.heroesevolved.no_hold");
            return false;
        }
        Casts.start(new Reach(p, to));
        return true;
    }

    /** It comes up out of the ground at your feet and goes to them; held, it is fed as it lands. */
    static final class Reach extends Casts.Cast {
        private final LivingEntity to;
        private final List<Tendril> vines = new ArrayList<>();
        private int lands, rings;
        Reach(ServerPlayer p, LivingEntity to) { super(p, NewPowers.OVERGROWTH); this.to = to; pose(p, ArmPose.OG_REACH, 16); lands = seize(p, to, 0, false, vines); }
        @Override protected boolean tick() {
            if (!Press.held(p, Move.TENDRIL.key)) return false;
            if (age < Press.HOLD || age < lands + 2) return true;
            if (rings == 0) pose(p, ArmPose.OG_HAUL, 24);
            if ((age - Math.max(Press.HOLD, lands + 2)) % 8 != 0) return age < 60;
            if (vines.isEmpty() || vines.getFirst().isGone() || rings >= 2 || vines.getFirst().ripe()) return false;
            if (!BARK.ring(p)) { if (rings == 0) say(p, "overgrowth.heroesevolved.bare"); return false; }
            rings++;
            Tendril vine = vines.getFirst();
            vine.feed();
            show(p, Piece.OG_FED, vine.root, vine.root.add(0, 1, 0), 1 + rings * .3, null, rings);
            sound(p, vine.root, SoundEvents.VINE_STEP, 1.2F, .6F);
            return rings < 2;
        }
    }

    private static int seize(ServerPlayer p, LivingEntity to, double hurt, boolean grown) { return seize(p, to, hurt, grown, new ArrayList<>()); }
    /** Returns the ticks until it has hold of them. */
    private static int seize(ServerPlayer p, LivingEntity to, double hurt, boolean grown, List<Tendril> into) {
        Vec3 root = rooted(p, to.position(), range(p));
        int ticks = reaches(root.distanceTo(Casts.centre(to)));
        List<LivingEntity> all = new ArrayList<>(List.of(to));
        if (Garden.foe(p, to)) StyleHits.foes(p, to.position(), 7).stream().filter(t -> t != to && held(p, t) == null).limit(OvergrowthNodes.threes(p) - 1).forEach(all::add);
        show(p, Piece.OG_SPROUT, root, root.add(0, 1, 0), 1, null);
        sound(p, root, SoundEvents.ROOTED_DIRT_BREAK, 1, .8F);
        for (LivingEntity t : all) {
            show(p, Piece.OG_REACH, root, Casts.centre(t), 1, t, ticks);
            boolean first = t == to;
            later(p, ticks, () -> {
                if (!t.isAlive() || t.level() != p.level()) return;
                Tendril had = held(p, t);
                if (had != null) { had.growth += 40; if (hurt > 0) OvergrowthService.strike(p, t, damage(p, hurt), root, .7); had.tell(); into.add(had); return; }
                Tendril vine = leash(p, root, t);
                vine.counts = first && Garden.foe(p, t);
                if (grown) vine.growth = GROWN;
                Garden.plant(vine);
                vine.take(t);
                if (first) into.add(vine);
                Finds.through(p, vine);
            });
        }
        return ticks;
    }
    /** One vine more, out of somewhere else (a seam of a friend's). */
    static void also(ServerPlayer p, Vec3 root, LivingEntity t) {
        int ticks = reaches(root.distanceTo(Casts.centre(t)));
        show(p, Piece.OG_REACH, root, Casts.centre(t), 1, t, ticks);
        later(p, ticks, () -> {
            if (!t.isAlive() || t.level() != p.level() || held(p, t) != null) return;
            Tendril vine = leash(p, root, t);
            vine.counts = false;
            Garden.plant(vine);
            vine.take(t);
        });
    }

    /** What they look at to climb or swing to: a block, or a bough of a tree of theirs. */
    private static BlockHitResult ledge(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (Plant g : Garden.near(p.level(), p.position(), range)) {
            if (!(g instanceof Tree) || !Garden.friend(g.p, p)) continue;
            Vec3 top = g.root.add(0, tree(g.growth, g.age, g.size, g.is(LIFT)), 0), to = top.subtract(eye);
            if (to.length() < range && to.normalize().dot(look) > .93) return new BlockHitResult(top.add(0, .1, 0), net.minecraft.core.Direction.UP, net.minecraft.core.BlockPos.containing(top), false);
        }
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? null : hit;
    }

    /** It takes a ledge, and coils you up to it. */
    static final class Coil extends Casts.Cast {
        private final Vec3 to;
        private final boolean onto;
        private final int takes;
        private double last = 1e9;
        private int stuck;
        Coil(ServerPlayer p, Vec3 to, boolean onto) {
            super(p, NewPowers.OVERGROWTH);
            this.to = to; this.onto = onto;
            Vec3 hand = hand(p);
            takes = Math.max(2, reaches(hand.distanceTo(to)) / 2);
            pose(p, ArmPose.OG_COIL, 14);
            show(p, Piece.OG_COIL, hand, to, 1, p, takes);
            sound(p, p.position(), SoundEvents.VINE_PLACE, 1, 1.4F);
            flag(p, COILING, true);
        }
        @Override protected boolean tick() {
            if (age < takes) return true;
            if (age == takes) sound(p, to, SoundEvents.LEASH_KNOT_PLACE, 1, .9F);
            Vec3 way = to.add(0, onto ? .6 : -.4, 0).subtract(p.position().add(0, .9, 0));
            double d = way.length();
            if (d < 1.5 || p.isShiftKeyDown() || age > 50) {
                // Over the lip, not into the face of it.
                Vec3 on = way.multiply(1, 0, 1);
                if (!p.isShiftKeyDown()) haul(p, (on.lengthSqr() < 1e-4 ? StyleHits.level(p) : on.normalize()).scale(.32).add(0, .5, 0));
                return false;
            }
            stuck = d > last - .05 ? stuck + 1 : 0;
            last = d;
            if (stuck > 6) return false;
            haul(p, way.normalize().scale(Math.min(1.25, .5 + (age - takes) * .12)));
            return true;
        }
        @Override protected void end() { flag(p, COILING, false); }
    }

    /** It runs along the ground ahead, and takes the first foe off its feet. */
    static final class Trip extends Casts.Cast {
        private static final double SPEED = 1.35, LONG = 17;
        private final Vec3 way, root;
        private Vec3 tip;
        Trip(ServerPlayer p) {
            super(p, NewPowers.OVERGROWTH);
            way = StyleHits.level(p); root = tip = ground(p, p.position().add(way).add(0, .3, 0));
            Vec3 end = ground(p, root.add(way.scale(LONG)).add(0, 2, 0));
            show(p, Piece.OG_CREEP, root, end, 1, null, (int) (LONG / SPEED));
            sound(p, root, SoundEvents.ROOTED_DIRT_BREAK, 1, 1.1F);
        }
        @Override protected boolean tick() {
            tip = ground(p, tip.add(way.scale(SPEED)).add(0, 1.1, 0));
            for (LivingEntity t : StyleHits.foes(p, tip.add(0, .3, 0), 1.35)) {
                OvergrowthService.strike(p, t, damage(p, 3.5), tip.subtract(way), .9);
                Casts.move(t, way.scale(-.28).add(0, .5, 0));
                Captives.hold(p, t, Captives.How.ROOTED, 30);
                if (held(p, t) == null) { Tendril vine = leash(p, root, t); Garden.plant(vine); vine.take(t); }
                return false;
            }
            return age * SPEED < LONG;
        }
        @Override protected boolean loose() { return true; }
    }

    // ---- Grafting, and the Long Line

    /** From beside one plant of yours to another you look at: from now on they are one. */
    private static boolean graft(ServerPlayer p, double range) {
        if (!has(p, "grafting") || StyleHits.aimed(p, range, .9) != null) return false;
        Plant near = Garden.crop(p).stream().filter(g -> g.distance(p.position()) < 3).min(Comparator.comparingDouble(g -> g.distance(p.position()))).orElse(null);
        Plant other = Garden.looked(p, range);
        if (near == null || other == null || other == near || near.graft == other || other.heart().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) < .96) return false;
        near.graft = other; other.graft = near;
        // Whichever is behind catches up.
        double most = Math.max(near.growth, other.growth);
        near.growth = other.growth = most;
        near.set(GRAFTED, true); other.set(GRAFTED, true); near.tell(); other.tell();
        pose(p, ArmPose.OG_REACH, 16);
        show(p, Piece.OG_GRAFT, near.heart(), other.heart(), 1, null);
        sound(p, near.heart(), SoundEvents.VINE_PLACE, 1.2F, .7F);
        say(p, "overgrowth.heroesevolved.grafted");
        return true;
    }

    /** Long Line: the other end of a leash thrown in the last three seconds goes to whatever block you look at. */
    private static boolean tie(ServerPlayer p, double range) {
        if (!has(p, "long_line") || StyleHits.aimed(p, range, .9) != null) return false;
        Tendril last = null;
        for (Plant g : Garden.of(p)) if (g instanceof Tendril v && v.kind == Kind.TENDRIL && v.age < 60 && v.on != null && Garden.foe(p, v.on)) last = v;
        BlockHitResult hit = ledge(p, range);
        if (last == null || hit == null || hit.getLocation().distanceTo(last.on.position()) > range) return false;
        last.root = hit.getLocation();
        last.size = Math.max(HELD_AT, last.root.distanceTo(last.on.position()));
        last.growth = Math.max(last.growth, 20);
        last.tell();
        pose(p, ArmPose.OG_REACH, 16);
        sound(p, last.root, SoundEvents.LEASH_KNOT_PLACE, 1.2F, .7F);
        show(p, Piece.OG_SPROUT, last.root, last.root.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal())), 1, null);
        return true;
    }
    private static boolean line(ServerPlayer p, Vec3 to) {
        pose(p, ArmPose.OG_REACH, 16);
        Garden.plant(new Line(p, p.position().add(0, 2.3, 0), to));
        sound(p, p.position(), SoundEvents.VINE_PLACE, 1.2F, .7F);
        return true;
    }
    /** From where you stood to a cliff: whoever takes hold of it slides along to the end they look at. */
    static final class Line extends Plant {
        Line(ServerPlayer p, Vec3 from, Vec3 to) { super(p, Kind.LINE, from, to.subtract(from).normalize()); size = from.distanceTo(to); path = new ArrayList<>(List.of(from, to)); }
        @Override double distance(Vec3 to) { Vec3 a = path.getFirst(), b = path.getLast(), ab = b.subtract(a); return a.add(ab.scale(Math.clamp(to.subtract(a).dot(ab) / ab.lengthSqr(), 0, 1))).distanceTo(to); }
        @Override protected List<AABB> body() { return List.of(new AABB(root, root).inflate(.4), new AABB(path.getLast(), path.getLast()).inflate(.4)); }
        @Override protected int stays() { return 1200; }
        @Override protected boolean live() {
            if (age < reaches(size)) return true;
            Vec3 a = path.getFirst(), b = path.getLast(), way = b.subtract(a).normalize();
            for (ServerPlayer f : level.players()) {
                Vec3 up = f.position().add(0, 2.1, 0);
                if (f.onGround() || f.isShiftKeyDown() || f.isSpectator() || f.getAbilities().flying || distance(up) > 1.5 || Garden.foe(p, f)) continue;
                double along = f.getLookAngle().dot(way) >= 0 ? 1 : -1;
                if (up.distanceTo(along > 0 ? b : a) < 1.4) continue;
                Vec3 on = a.add(way.scale(up.subtract(a).dot(way)));
                StyleMotion.push(f, way.scale(along * .85).add(on.subtract(up).scale(.35)));
                f.resetFallDistance(); StyleMotion.cushion(f, 40);
            }
            return true;
        }
        @Override protected void strike(Aim aim, double k) {
            Vec3 a = path.getFirst(), b = path.getLast();
            show(p, Piece.OG_LASH, a, b, 1, null, 0);
            for (LivingEntity t : StyleHits.foes(p, a.lerp(b, .5), size * .5 + 1)) if (distance(Casts.centre(t)) < 1.6) { OvergrowthService.strike(p, t, damage(p, SNAP * k), a, 1); Casts.move(t, new Vec3(0, .6, 0)); }
        }
    }

    // ---- Knot

    /** Everyone you have on a leash is hauled to the middle of them all, and tied. */
    static boolean knot(ServerPlayer p) {
        List<Tendril> vines = new ArrayList<>();
        for (Plant g : Garden.of(p)) if (g instanceof Tendril v && v.on != null && Garden.foe(p, v.on)) vines.add(v);
        if (vines.size() < 2) { say(p, "overgrowth.heroesevolved.no_knot"); return false; }
        Vec3 middle = Vec3.ZERO;
        for (Tendril v : vines) middle = middle.add(v.on.position());
        Vec3 at = ground(p, middle.scale(1.0 / vines.size()).add(0, 1, 0));
        pose(p, ArmPose.OG_KNOT, 22);
        show(p, Piece.OG_KNOT, at, at.add(0, 1, 0), Math.min(6, vines.size()), null);
        sound(p, at, SoundEvents.LEASH_KNOT_PLACE, 1.4F, .5F);
        List<LivingEntity> tied = vines.stream().map(v -> v.on).toList();
        for (Tendril v : vines) { v.root = at; v.size = HELD_AT; v.tell(); }
        Casts.start(new Casts.Cast(p, NewPowers.OVERGROWTH) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                for (LivingEntity t : tied) {
                    if (!t.isAlive() || Casts.boss(t)) continue;
                    Vec3 way = at.subtract(t.position());
                    if (age < 14 && way.length() > .9) StyleMotion.push(t, way.normalize().scale(Math.min(.9, way.length() * .3)).add(0, t.onGround() ? .12 : 0, 0));
                    if (age == 14) { Captives.hold(p, t, Captives.How.HELD, 60); OvergrowthService.strike(p, t, damage(p, 3), at, .8); }
                }
                if (age == 14) sound(p, at, SoundEvents.VINE_BREAK, 1.4F, .5F);
                return age < 74;
            }
        });
        return true;
    }

    static void clear() { WIDE.clear(); }
}
