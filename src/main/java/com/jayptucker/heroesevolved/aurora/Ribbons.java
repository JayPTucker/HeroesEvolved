package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/**
 * Ribbons: bands of aurora that bind. Tapped, one whips out and wraps a foe's legs; held, it takes the whole body and
 * hangs it up; swung from, trailed behind, or tied between two foes by the other presses. Every bind goes through
 * {@link #bind}, which is where the tree's binding nodes act.
 */
public final class Ribbons {
    public static final int LEGS_TICKS = 50, WHOLE_TICKS = 34, HANG_MOST = 100;
    public static final double HANG_DRAIN = 5;
    private static final int MOST_TRAPS = 5, TRAP_TICKS = 600;

    private Ribbons() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> swing(p);
            case SPRINT -> { Casts.stop(p, Trail.class); Casts.start(new Trail(p)); yield true; }
            case SNEAK -> tie(p);
            case DODGE -> snap(p);
            default -> whip(p);
        };
    }

    /** Open sky at night is where the aurora lives: what it binds stays bound longer. */
    private static double night(ServerPlayer p) {
        return p.level().dimensionType().hasSkyLight() && !p.level().isDay() && p.level().canSeeSky(p.blockPosition()) ? 1.35 : 1;
    }

    /** Binds a foe, and lets every node that acts on a bound foe act. Null for one nothing can hold. */
    static Captives.Captive bind(ServerPlayer p, LivingEntity foe, Captives.How how, int ticks) {
        int held = (int) (ticks * night(p) * AuroraField.damage(p, 1) / Math.max(1, NewPowers.grown(level(p))));
        Captives.Captive captive = Captives.hold(p, foe, how, held);
        AuroraField.glow(p, foe, 200);
        if (GiftedMobs.isGifted(foe) && has(p, "short_circuit")) SILENCED.put(foe.getUUID(), foe.level().getGameTime() + 40);
        show(p, Piece.AURORA_BOUND, foe.position(), foe.position().add(0, foe.getBbHeight(), 0), Math.max(.6, foe.getBbWidth()), foe,
                Math.min(255, held) | (how == Captives.How.ROOTED ? 0 : 1 << 8));
        sound(p, foe.position(), SoundEvents.LEASH_KNOT_PLACE, 1, .7F);
        sound(p, foe.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.4F);
        if (captive == null) return null;
        if (has(p, "tether")) {
            BlockPos iron = Iron.nearest(p.level(), foe.position(), 8);
            if (iron != null) Casts.start(new Tether(p, foe, Vec3.atCenterOf(iron), 4, held + 80));
        }
        if (has(p, "living_aurora")) trap(p, foe.position(), foe);
        return captive;
    }

    private static final Map<UUID, Long> SILENCED = new HashMap<>();
    /** Short Circuit: a gifted creature bound in Ribbons can't use its power yet. */
    public static boolean shorted(LivingEntity body) {
        Long until = SILENCED.get(body.getUUID());
        if (until == null) return false;
        if (body.level().getGameTime() < until) return true;
        SILENCED.remove(body.getUUID());
        return false;
    }

    // ---- Tap and hold

    private static boolean whip(ServerPlayer p) {
        if (Targeting.livingEntityInSight(p, RIBBON_RANGE, t -> t instanceof IronGolem) instanceof IronGolem golem && !Casts.foe(p, golem)) return strings(p, golem);
        if (has(p, "lash")) { Lash.press(p); return true; }
        if (has(p, "web")) { Casts.start(new Web(p)); return true; }
        LivingEntity foe = target(p, RIBBON_RANGE, Press.TAP);
        Vec3 to = foe != null ? Casts.centre(foe) : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), RIBBON_RANGE);
        pose(p, ArmPose.AURORA_WHIP, 16);
        show(p, Piece.AURORA_RIBBON, hand(p), to, 1, p, foe == null ? -1 : foe.getId());
        sound(p, p.position(), SoundEvents.FISHING_BOBBER_THROW, 1, .6F);
        if (foe != null) Casts.start(new Whip(p, foe));
        return true;
    }

    private static final class Whip extends Casts.Cast {
        private final LivingEntity foe;
        private boolean hung;
        private Vec3 from;
        Whip(ServerPlayer p, LivingEntity foe) { super(p, NewPowers.AURORA); this.foe = foe; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != level) return false;
            boolean held = Press.held(p, Move.RIBBONS.key);
            if (age < WHIP_LANDS) return true;
            if (age == WHIP_LANDS) {
                Casts.hurt(p, foe, AuroraField.damage(p, 2));
                impact(p, Casts.centre(foe), foe.position().subtract(p.position()).normalize(), .8);
                if (!held) { bind(p, foe, Captives.How.ROOTED, LEGS_TICKS); return false; }
                Captives.Captive c = bind(p, foe, Captives.How.HUNG, WHOLE_TICKS + 20);
                if (c == null) return false;
                hung = true; from = foe.position(); c.at = from;
                pose(p, ArmPose.AURORA_REEL, HANG_MOST);
                return true;
            }
            if (!held || age > HANG_MOST || age % 5 == 0 && !OverexertionService.drain(p, HANG_DRAIN / 4)) return false;
            hang(p, foe, from, (age - COILED) / (double) (LIFTED - COILED));
            return true;
        }
        @Override protected void end() {
            if (!hung) return;
            ArmPosePayload.clear(p);
            // Let go: it falls, still wrapped for a moment.
            if (foe.isAlive()) { Captives.free(foe, p); Captives.hold(p, foe, Captives.How.HELD, 14); }
        }
    }

    /** One tick of hanging {@code foe} above where it stood ({@code k} of the lift done), as high as the ceiling lets it. */
    static void hang(ServerPlayer p, LivingEntity foe, Vec3 from, double k) {
        Captives.Captive c = Captives.hold(p, foe, Captives.How.HUNG, 6);
        if (c == null) return;
        double up = 2.6 * net.minecraft.util.Mth.smoothstep(Math.clamp(k, 0, 1));
        while (up > 0 && !foe.level().noCollision(foe, foe.getBoundingBox().move(from.subtract(foe.position())).expandTowards(0, up, 0))) up -= .5;
        c.at = from.add(0, Math.max(0, up), 0);
        if ((int) (k * 13) % 30 == 0) show(p, Piece.AURORA_BOUND, foe.position(), foe.position().add(0, foe.getBbHeight(), 0), Math.max(.6, foe.getBbWidth()), foe, 34 | 1 << 8 | 1 << 9);
    }

    /** Right after a dodge: whoever you slipped is wrapped at once. */
    private static boolean snap(ServerPlayer p) {
        LivingEntity foe = target(p, RIBBON_RANGE, Press.DODGE);
        if (foe == null) return whip(p);
        pose(p, ArmPose.AURORA_WHIP, 12);
        show(p, Piece.AURORA_RIBBON, hand(p), Casts.centre(foe), 1, p, foe.getId());
        Casts.hurt(p, foe, AuroraField.damage(p, 1.5));
        bind(p, foe, Captives.How.HELD, WHOLE_TICKS);
        return true;
    }

    // ---- Swinging

    private static boolean swing(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        Vec3 hook = null;
        // What you look at first, then what hangs over the way you're going.
        for (Vec3 way : new Vec3[] {aim, StyleHits.level(p).add(0, 1.1, 0).normalize(), StyleHits.level(p).add(0, 2.2, 0).normalize(), new Vec3(0, 1, 0)}) {
            BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(way.scale(20)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().y > eye.y + .5) { hook = hit.getLocation(); break; }
        }
        if (hook == null) {
            // Nothing to tie to: in the air it can still take a foe below by the legs.
            if (target(p, RIBBON_RANGE, Press.AIR) != null) return whip(p);
            say(p, "aurora.heroesevolved.no_ledge");
            return false;
        }
        Casts.stop(p, Swing.class);
        Casts.start(new Swing(p, hook));
        return true;
    }

    /** A pendulum on a ribbon: gravity and your own drift swing you, and letting go keeps the speed. */
    static final class Swing extends Casts.Cast {
        private final Vec3 hook;
        private double length;
        private Vec3 v, was;
        Swing(ServerPlayer p, Vec3 hook) {
            super(p, NewPowers.AURORA);
            this.hook = hook; was = p.position();
            length = Math.max(2.5, p.position().add(0, 1.6, 0).distanceTo(hook) - .6);
            Vec3 known = p.getKnownMovement();
            v = known.lengthSqr() > .01 ? known : StyleHits.level(p).scale(.35);
            flag(p, SWING, true);
            pose(p, ArmPose.AURORA_SWING, 200);
            show(p, Piece.AURORA_SWING, hook, p.position(), 1, p, 200);
            sound(p, hook, SoundEvents.LEASH_KNOT_PLACE, 1, .8F);
        }
        @Override protected boolean tick() {
            if (age > 200 || age > 4 && p.onGround() || !Press.held(p, Move.RIBBONS.key) && age > 3) return false;
            Vec3 at = p.position().add(0, 1.6, 0), rope = at.subtract(hook);
            double d = rope.length();
            Vec3 out = rope.scale(1 / Math.max(.01, d));
            v = v.add(0, -.075, 0).add(StyleHits.level(p).scale(.022));
            if (length > 3.5 && age < 14) length -= .05;
            if (d >= length) {
                double pulling = v.dot(out);
                if (pulling > 0) v = v.subtract(out.scale(pulling));
                v = v.subtract(out.scale(Math.min(.5, (d - length) * .4)));
            }
            if (p.horizontalCollision) v = v.multiply(-.3, 1, -.3);
            v = v.scale(Math.min(1, 1.7 / Math.max(.01, v.length())));
            haul(p, v);
            return true;
        }
        @Override protected void end() {
            flag(p, SWING, false);
            ArmPosePayload.clear(p);
            haul(p, v.scale(1.12).add(0, .22, 0));
            show(p, Piece.AURORA_CUT, hook, p.position(), 1, p, -1);
        }
    }

    // ---- The trail, the tie, the traps

    /** A ribbon laid behind a runner: whoever crosses it goes down. */
    static final class Trail extends Casts.Cast {
        private final List<Vec3> laid = new ArrayList<>();
        private final Map<UUID, Integer> tripped = new HashMap<>();
        Trail(ServerPlayer p) {
            super(p, NewPowers.AURORA);
            flag(p, TRAIL, true);
            sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.2F);
        }
        @Override protected boolean tick() {
            if (age <= 70 && (laid.isEmpty() || laid.getLast().distanceToSqr(p.position()) > 1)) {
                Vec3 now = p.position();
                if (!laid.isEmpty()) show(p, Piece.AURORA_TRIP, laid.getLast(), now, 1, null);
                laid.add(now);
                if (laid.size() > 24) laid.removeFirst();
            }
            if (age == 70) flag(p, TRAIL, false);
            for (Vec3 at : laid) for (LivingEntity foe : StyleHits.foes(p, at, 1)) {
                if (Math.abs(foe.getY() - at.y) > 1 || age - tripped.getOrDefault(foe.getUUID(), -100) < 60) continue;
                tripped.put(foe.getUUID(), age);
                Casts.hurt(p, foe, AuroraField.damage(p, 1.5));
                Casts.move(foe, foe.getDeltaMovement().multiply(.4, 0, .4).add(0, .18, 0));
                bind(p, foe, Captives.How.ROOTED, 36);
            }
            return age < 130;
        }
        @Override protected void end() {
            flag(p, TRAIL, false);
            if (has(p, "living_aurora")) for (int i = 0; i < laid.size(); i += 8) trap(p, laid.get(i), null);
        }
    }

    /** Two foes on one ribbon: where one goes the other is dragged. */
    private static boolean tie(ServerPlayer p) {
        LivingEntity one = target(p, RIBBON_RANGE, Press.SNEAK);
        LivingEntity two = one == null ? null : StyleHits.foes(p, one.position(), 10).stream().filter(t -> t != one)
                .min(Comparator.comparingDouble(t -> t.distanceToSqr(one))).orElse(null);
        if (one == null) { say(p, "aurora.heroesevolved.no_foe"); return false; }
        if (two == null) return whip(p);
        pose(p, ArmPose.AURORA_WHIP, 16);
        show(p, Piece.AURORA_RIBBON, hand(p), Casts.centre(one), 1, p, one.getId());
        Casts.start(new Tie(p, one, two));
        return true;
    }

    static final class Tie extends Casts.Cast {
        private final LivingEntity one, two;
        Tie(ServerPlayer p, LivingEntity one, LivingEntity two) { super(p, NewPowers.AURORA); this.one = one; this.two = two; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age < WHIP_LANDS) return true;
            if (!one.isAlive() || !two.isAlive() || age > 130) return false;
            if (age == WHIP_LANDS) {
                show(p, Piece.AURORA_TIE, Casts.centre(one), Casts.centre(two), 1, one, two.getId());
                AuroraField.glow(p, one, 200); AuroraField.glow(p, two, 200);
                Casts.hurt(p, one, AuroraField.damage(p, 1.5)); Casts.hurt(p, two, AuroraField.damage(p, 1.5));
                Vec3 mid = one.position().lerp(two.position(), .5);
                Casts.move(one, mid.subtract(one.position()).scale(.22).add(0, .2, 0));
                Casts.move(two, mid.subtract(two.position()).scale(.22).add(0, .2, 0));
                sound(p, mid, SoundEvents.CHAIN_PLACE, 1, .8F);
            }
            Vec3 gap = two.position().subtract(one.position());
            double d = gap.length();
            if (d > 4) {
                // The one moving faster leads; the other comes.
                boolean first = one.getDeltaMovement().lengthSqr() >= two.getDeltaMovement().lengthSqr() || Casts.boss(one);
                LivingEntity dragged = first ? two : one;
                Vec3 to = first ? gap.scale(-1 / d) : gap.scale(1 / d);
                if (!Casts.boss(dragged)) StyleMotion.push(dragged, dragged.getDeltaMovement().scale(.5).add(to.scale(Math.min(1.1, (d - 4) * .3))).add(0, .05, 0));
            }
            return true;
        }
    }

    /** A bound foe on a leash to iron. */
    static final class Tether extends Casts.Cast {
        private final LivingEntity foe; private final Vec3 post; private final double length; private final int ticks;
        Tether(ServerPlayer p, LivingEntity foe, Vec3 post, double length, int ticks) {
            super(p, NewPowers.AURORA);
            this.foe = foe; this.post = post; this.length = Math.max(length, foe.position().distanceTo(post)); this.ticks = ticks;
            show(p, Piece.AURORA_TIE, Casts.centre(foe), post, 1, foe, -1 - ticks);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || age > ticks) return false;
            Vec3 to = post.subtract(foe.position());
            if (to.length() > length && !Casts.boss(foe)) StyleMotion.push(foe, foe.getDeltaMovement().scale(.4).add(to.normalize().scale(Math.min(.8, (to.length() - length) * .35))));
            return true;
        }
    }

    /** Living Aurora: a coil left on the ground takes the next foe that steps in it (never the one it was left by, at once). */
    static void trap(ServerPlayer p, Vec3 at, LivingEntity not) {
        List<Trap> mine = Casts.all(Trap.class).stream().filter(t -> t.p == p).toList();
        if (mine.stream().anyMatch(t -> t.at.distanceToSqr(at) < 4)) return;
        if (mine.size() >= MOST_TRAPS) mine.getFirst().stop();
        Casts.start(new Trap(p, at, not));
    }

    static final class Trap extends Casts.Cast {
        final Vec3 at; private final LivingEntity not;
        Trap(ServerPlayer p, Vec3 at, LivingEntity not) { super(p, NewPowers.AURORA); this.at = at; this.not = not; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age % 60 == 1) show(p, Piece.AURORA_TRAP, at, at.add(0, 1, 0), 1.2, null);
            if (age > 20) for (LivingEntity foe : StyleHits.foes(p, at, 1.5)) {
                if (foe == not && age < 100 || Captives.bound(foe)) continue;
                Casts.hurt(p, foe, AuroraField.damage(p, 1.5));
                hold(foe);
                return false;
            }
            return age < TRAP_TICKS;
        }
        /** Not {@link #bind}, which would leave another trap where this one just went. */
        private void hold(LivingEntity foe) {
            Captives.hold(p, foe, Captives.How.ROOTED, LEGS_TICKS);
            AuroraField.glow(p, foe, 200);
            show(p, Piece.AURORA_BOUND, foe.position(), foe.position().add(0, foe.getBbHeight(), 0), Math.max(.6, foe.getBbWidth()), foe, LEGS_TICKS);
        }
    }

    // ---- The evolutions

    /** Lash: the ribbon is a whip. Two sweeps, then a crack overhead that wraps whoever it strikes. */
    static final class Lash extends Casts.Cast {
        private static final Map<UUID, long[]> COMBO = new HashMap<>();
        /** Ticks after a lash that the next still follows it. */
        private static final int CHAINS = 30;
        private final int step;
        private Lash(ServerPlayer p, int step) { super(p, NewPowers.AURORA); this.step = step; }
        /** The next lash of a whip already swinging: no wait between them, each at the key's own price. True if it answered the press. */
        static boolean again(AbilityUseContext c) {
            ServerPlayer p = c.player();
            long[] last = COMBO.get(p.getUUID());
            long since = last == null ? 1000 : p.getServer().overworld().getGameTime() - last[0];
            if (last == null || last[1] >= 2 || since < 0 || since >= CHAINS || !has(p, "lash") || Press.of(p) != Press.TAP) return false;
            // Mid-swing: the arm isn't back yet.
            if (since < 6) return true;
            AbilityAction key = AbilityRegistry.ABILITIES.get(NewPowers.AURORA).actions().get(AbilitySlot.SECONDARY);
            if (!PlayerEnergyService.tryConsume(p, AbilityUseService.chargedEnergy(p, NewPowers.AURORA, key, c))) return false;
            press(p);
            return true;
        }
        static void press(ServerPlayer p) {
            long now = p.getServer().overworld().getGameTime();
            long[] last = COMBO.get(p.getUUID());
            int step = last != null && now - last[0] < CHAINS ? (int) (last[1] + 1) % 3 : 0;
            COMBO.put(p.getUUID(), new long[] {now, step});
            pose(p, step == 0 ? ArmPose.AURORA_WHIP : step == 1 ? ArmPose.AURORA_WHIP_BACK : ArmPose.AURORA_CRACK, 14);
            Vec3 aim = StyleHits.level(p);
            show(p, Piece.AURORA_LASH, hand(p), p.position().add(0, 1.1, 0).add(aim.scale(LASH_RANGE)), 1, p, step);
            sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .8F + step * .15F);
            Casts.start(new Lash(p, step));
        }
        @Override protected boolean tick() {
            if (age < 5) return true;
            Vec3 aim = StyleHits.level(p), eye = p.position().add(0, 1.1, 0);
            boolean crack = step == 2;
            for (LivingEntity foe : StyleHits.foes(p, eye, LASH_RANGE)) {
                Vec3 to = Casts.centre(foe).subtract(eye);
                Vec3 flat = to.multiply(1, 0, 1);
                double along = flat.dot(aim), off = flat.subtract(aim.scale(along)).length();
                if (along < -.5 || !(crack ? off < 1.1 + foe.getBbWidth() * .5 : flat.normalize().dot(aim) > .35 || flat.length() < 1.6)) continue;
                if (!StyleHits.exposed(p, eye, Casts.centre(foe))) continue;
                Casts.hurt(p, foe, AuroraField.damage(p, crack ? 5 : 2.6));
                Vec3 side = StyleHits.right(aim).scale(step == 0 ? -1 : 1);
                if (crack) bind(p, foe, Captives.How.HELD, 26);
                else Casts.move(foe, side.scale(.5).add(aim.scale(-.12 * Math.min(3, along))).add(0, .16, 0));
                impact(p, Casts.centre(foe), crack ? new Vec3(0, -1, 0) : side, crack ? 1.2 : .8);
            }
            if (crack) shake(p, p.position().add(aim.scale(5)), 10, .16F, 4);
            sound(p, p.position().add(aim.scale(5)), SoundEvents.LIGHTNING_BOLT_IMPACT, .25F, crack ? 1.7F : 2);
            return false;
        }
    }

    /** Web: a net of ribbons cast over an area; its ring is on the ground before it drops. */
    static final class Web extends Casts.Cast {
        private final Vec3 at;
        private double radius = 3.6;
        private boolean cast;
        Web(ServerPlayer p) {
            super(p, NewPowers.AURORA);
            // Over whoever you look at, or where you point.
            LivingEntity foe = StyleHits.aimed(p, RIBBON_RANGE + 4, 1);
            Vec3 aim = foe != null ? foe.position() : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), RIBBON_RANGE + 4);
            at = com.jayptucker.heroesevolved.styles.StyleOps.ground(level, aim.add(0, .3, 0));
            pose(p, ArmPose.AURORA_CAST, 24);
        }
        private int fell;
        @Override protected boolean tick() {
            if (!cast) {
                // Held a moment longer, it is woven wider.
                if (age < 4 || Press.held(p, Move.RIBBONS.key) && age < 24) return true;
                radius = 3.6 + Math.max(0, age - Press.HOLD) * .16;
                cast = true; fell = age + 9;
                show(p, Piece.AURORA_WEB, hand(p), at, radius, null);
                sound(p, p.position(), SoundEvents.FISHING_BOBBER_THROW, 1, .5F);
                return true;
            }
            if (age < fell) return true;
            for (LivingEntity foe : StyleHits.foes(p, at.add(0, 1, 0), radius + .8)) {
                if (Math.hypot(foe.getX() - at.x, foe.getZ() - at.z) > radius + foe.getBbWidth() * .5) continue;
                Casts.hurt(p, foe, AuroraField.damage(p, 2));
                bind(p, foe, Captives.How.ROOTED, 60);
            }
            sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .8F);
            return false;
        }
    }

    // ---- Golem Strings

    private static boolean strings(ServerPlayer p, IronGolem golem) {
        Techniques.find(p, NewPowers.AURORA, "golem_strings");
        pose(p, ArmPose.AURORA_WHIP, 16);
        show(p, Piece.AURORA_RIBBON, hand(p), Casts.centre(golem), 1, p, golem.getId());
        for (Strings s : Casts.all(Strings.class)) if (s.golem == golem) s.stop();
        Casts.start(new Strings(p, golem));
        return true;
    }

    /** A golem on strings: it goes where you look and strikes whoever you look at, for twenty seconds. */
    static final class Strings extends Casts.Cast {
        final IronGolem golem;
        Strings(ServerPlayer p, IronGolem golem) { super(p, NewPowers.AURORA); this.golem = golem; }
        @Override protected boolean tick() {
            if (!golem.isAlive() || golem.level() != level || age > 400 || golem.distanceToSqr(p) > 48 * 48) return false;
            if (age % 40 == 1) show(p, Piece.AURORA_BOUND, golem.position(), golem.position().add(0, golem.getBbHeight(), 0), golem.getBbWidth(), golem, 44 | 1 << 8);
            if (age % 5 != 0) return true;
            LivingEntity foe = Targeting.livingEntityInSight(p, 32, t -> t != golem && Casts.foe(p, t));
            if (foe != null) { golem.setTarget(foe); return true; }
            if (golem.getTarget() != null && golem.getTarget().isAlive() && golem.getTarget() != p) return true;
            Vec3 to = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 24);
            golem.getNavigation().moveTo(to.x, to.y, to.z, 1.3);
            return true;
        }
    }

    static void clear() { SILENCED.clear(); Lash.COMBO.clear(); }
}
