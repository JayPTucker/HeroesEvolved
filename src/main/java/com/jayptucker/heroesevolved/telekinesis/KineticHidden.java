package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftTricks;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticMoves.*;

/**
 * Seven things nobody tells them. A chicken over their own head, and off something high. A torch in one hand by a wall at night, and the
 * other hand makes a rabbit. A slimeball with both hands on it. String in each. A friend who hits the hand they're holding up. One finger,
 * on an animal that's theirs. And two of them with hold of the same thing.
 */
public final class KineticHidden {
    public static final String CHICKEN = "chicken_wing", PUPPETS = "shadow_puppets", SLING = "slingshot", NET = "cats_cradle", FIVE = "high_five", DOG = "good_dog", TUG = "tug_of_war";
    static final int STRETCHES = 40, NET_FOR = 200, FIVES = 1200, WAGS = 1200, TUGS = 50, WALL_STILL = 30, RABBIT = 34, SCARED = 100, AGAIN = 900;
    static final double NET_WIDE = 5, WALL = 7, SCARES = 12, SLINGS = 40;
    private static final Map<UUID, Long> SLAPPED = new HashMap<>(), SHADOWS = new HashMap<>();
    private static final Map<UUID, Integer> STILL = new HashMap<>();
    private KineticHidden() {}

    private static boolean find(ServerPlayer p, String what) { return Techniques.find(p, ModAbilities.TELEKINESIS_ID, what); }

    // ---- Chicken Wing
    /** Where they'd hold this, if it's a chicken and they've just stepped off something; null if it isn't. */
    static Vec3 over(ServerPlayer p, FarHand h) {
        if (!(h.body instanceof Chicken) || p.onGround() || p.isInWater() || p.getAbilities().flying || p.isPassenger()) return null;
        BlockHitResult under = p.serverLevel().clip(new ClipContext(p.position(), p.position().add(0, -3.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        boolean slow = p.hasEffect(MobEffects.SLOW_FALLING);
        if (!slow && under.getType() != HitResult.Type.MISS || p.getKnownMovement().y > .05) return slow ? above(p) : null;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 12, 0, false, false));
        p.resetFallDistance();
        if (!slow) { find(p, CHICKEN); sound(p, h.at, SoundEvents.CHICKEN_HURT, 1, 1.1F); }
        else if (h.age % 25 == 0) sound(p, h.at, SoundEvents.CHICKEN_AMBIENT, 1, 1.3F);
        return above(p);
    }
    private static Vec3 above(ServerPlayer p) { return p.position().add(0, p.getBbHeight() + .15, 0); }

    // ---- Shadow Puppets
    /** Asked of whatever light they're holding. At night, near a wall, standing quite still, with the other one free. */
    static void puppets(FarHand h) {
        ServerPlayer p = h.owner;
        if (h.away() || h.age % 5 != 0) return;
        long now = h.now();
        boolean still = p.level().isNight() && p.onGround() && p.getKnownMovement().horizontalDistanceSqr() < .0004 && now >= SHADOWS.getOrDefault(p.getUUID(), -1000L) && FarHands.free(p) != null && !busy(p);
        BlockHitResult wall = still ? p.serverLevel().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(WALL)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)) : null;
        if (wall == null || wall.getType() != HitResult.Type.BLOCK || wall.getDirection().getAxis().isVertical()) { STILL.remove(p.getUUID()); return; }
        if (STILL.merge(p.getUUID(), 5, Integer::sum) < WALL_STILL) return;
        STILL.remove(p.getUUID());
        SHADOWS.put(p.getUUID(), now + AGAIN);
        find(p, PUPPETS);
        go(new Shadows(p, wall.getLocation(), Vec3.atLowerCornerOf(wall.getDirection().getNormal())));
    }
    private static final class Shadows extends Out {
        final Vec3 at, out;
        Shadows(ServerPlayer p, Vec3 at, Vec3 out) { super(p); this.at = at; this.out = out; }
        @Override protected void open() {
            FarHand h = FarHands.free(p);
            if (h != null) h.busy(FarHand.Doing.AWAY, null, null, RABBIT + 40);
            show(p, Piece.KINETIC_SHADOWS, at, at.add(out), 1, null);
            pose(p, ArmPose.FAR_RABBIT, RABBIT + 20);
            sound(p, at, SoundEvents.RABBIT_AMBIENT, 1, 1);
        }
        @Override protected boolean tick() {
            if (age < RABBIT) return true;
            // And now something else.
            sound(p, at, SoundEvents.WARDEN_ROAR, .9F, 1.5F);
            for (LivingEntity t : StyleHits.foes(p, at.add(out), SCARES)) if (!Casts.boss(t)) ShapeshiftTricks.frighten(t, at, SCARED);
            return false;
        }
    }

    // ---- Slingshot
    static FarHand sling(ServerPlayer p) {
        if (FarHands.free(p) == null) return null;
        for (FarHand h : FarHands.holding(p)) if (h.stack.is(Items.SLIME_BALL)) return h;
        return null;
    }
    static boolean stretches(ServerPlayer p, FarHand h) {
        if (FarHands.borrow(p, 8) == null) return false;
        go(new Sling(p, h));
        return true;
    }
    static final class Sling extends Out {
        final FarHand hand; final Vec3 way, middle; final Entity in;
        Sling(ServerPlayer p, FarHand hand) {
            super(p); this.hand = hand; way = p.getLookAngle(); middle = p.position().add(forward(p).scale(2.4)).add(0, .1, 0);
            // Whatever's in the middle of it. If nothing is, that'll be them.
            Entity best = null;
            for (Entity e : level.getEntities(p, FarHands.round(middle.add(0, .8, 0), 2.2), e -> e.isAlive() && FarHands.on(e) == null && (e instanceof LivingEntity t ? !Casts.boss(t) && FarHands.takeable(p, t) : TelekinesisService.loose(e))))
                if (best == null || best.distanceToSqr(middle) > e.distanceToSqr(middle)) best = e;
            in = best == null ? p : best;
        }
        @Override protected void open() { find(p, SLING); pose(p, ArmPose.FAR_STRETCH, 14); sound(p, middle, SoundEvents.SLIME_BLOCK_STEP, 1, .8F); draws(); }
        private Vec3 from() { return in == p ? p.position() : middle; }
        private void draws() { show(p, Piece.KINETIC_SLING, from().add(0, .9, 0), from().add(0, .9, 0).add(p.getLookAngle()), Math.min(1, age / (double) STRETCHES), in); }
        @Override protected boolean tick() {
            if (!in.isAlive() || in.level() != level || hand.stack.isEmpty()) return false;
            hand.freeAt = hand.now() + 3;
            for (FarHand h : FarHands.of(p)) if (h.empty() && h.doing == FarHand.Doing.AWAY) { FarHands.keeps(h); break; }
            float pull = Math.min(1, age / (float) STRETCHES);
            if (held(Move.CLAP) && age < 200) {
                if (in != p) TelekinesisService.setVelocity(in, TelekinesisService.safeVelocity(in, middle.subtract(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.6 * pull)).subtract(in.position()).scale(.3)));
                if (age % 5 == 0) { draws(); pose(p, ArmPose.FAR_STRETCH, 14); }
                if (age % 8 == 0 && pull < 1) sound(p, middle, SoundEvents.SLIME_BLOCK_STEP, .8F, .8F + pull * .8F);
                return age % 10 != 0 || OverexertionService.drain(p, USING * .5);
            }
            Vec3 aim = p.getLookAngle();
            double far = Math.sqrt(SLINGS * pull) * .42;
            Vec3 go = new Vec3(aim.x, Math.max(aim.y, .1) + .28, aim.z).normalize().scale(far);
            if (in instanceof ServerPlayer q) { push(q, go); q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, false, false)); com.jayptucker.heroesevolved.combat.StyleMotion.cushion(q, 160); }
            else if (in instanceof LivingEntity t && Casts.foe(p, t)) Flung.body(p, t, go, 4 + 6 * pull + tier(p));
            else TelekinesisService.setVelocity(in, go);
            show(p, Piece.KINETIC_SLING, from().add(0, .9, 0), from().add(0, .9, 0).add(aim), 2 + pull, null);
            sound(p, middle, SoundEvents.SLIME_BLOCK_BREAK, 1.2F, .7F);
            sound(p, middle, SoundEvents.CROSSBOW_SHOOT, 1, .7F);
            pose(p, ArmPose.FAR_THROW, 14);
            return false;
        }
    }

    // ---- Cat's Cradle
    private static List<FarHand> strung(ServerPlayer p) { return FarHands.holding(p).stream().filter(h -> h.stack.is(Items.STRING)).limit(2).toList(); }
    static boolean strings(ServerPlayer p) { return strung(p).size() == 2; }
    static boolean net(ServerPlayer p) {
        List<FarHand> two = strung(p);
        if (two.size() < 2) return false;
        find(p, NET);
        Vec3 way = forward(p), across = StyleHits.right(way), eye = p.getEyePosition(), at = StyleHits.reach(p, eye, p.getLookAngle(), 7);
        BlockHitResult floor = p.serverLevel().clip(new ClipContext(at, at.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 middle = (floor.getType() == HitResult.Type.MISS ? at : floor.getLocation()).add(0, 1.1, 0);
        // Looked down on from above, it's spread out flat, for whoever's falling.
        boolean flat = p.getXRot() > 50 || p.getXRot() < -50;
        int i = 0;
        for (FarHand h : two) { h.left = middle.add(across.scale(i++ == 0 ? NET_WIDE / 2 : -NET_WIDE / 2)); h.backAt = h.now() + NET_FOR; h.does(FarHand.Doing.WAITS, null, null, 0); }
        go(new Net(p, middle, way, across, flat, two));
        return true;
    }
    private static final class Net extends Out {
        final Vec3 middle, way, across; final boolean flat; final List<FarHand> hands; final Set<UUID> had = new HashSet<>();
        Net(ServerPlayer p, Vec3 middle, Vec3 way, Vec3 across, boolean flat, List<FarHand> hands) { super(p); this.middle = middle; this.way = way; this.across = across; this.flat = flat; this.hands = hands; }
        private void draws() { show(p, Piece.KINETIC_NET, middle, middle.add(across), flat ? 2 : 1, null); }
        @Override protected void open() { draws(); pose(p, ArmPose.FAR_BOTH, 14); sound(p, middle, SoundEvents.WOOL_PLACE, 1, 1.4F); }
        @Override protected boolean tick() {
            if (hands.stream().anyMatch(h -> h.left == null)) return false;
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, FarHands.round(middle, NET_WIDE), LivingEntity::isAlive)) {
                Vec3 to = Casts.centre(t).subtract(middle), v = t instanceof ServerPlayer q ? q.getKnownMovement() : t.getDeltaMovement();
                boolean meets = flat ? Math.abs(to.dot(across)) < NET_WIDE / 2 && Math.abs(to.dot(way)) < NET_WIDE / 2 && t.getY() - middle.y < .6 && t.getY() - middle.y > -1.5 && v.y < 0
                        : Math.abs(to.dot(across)) < NET_WIDE / 2 && Math.abs(to.dot(way)) < .7 + t.getBbWidth() * .5 && Math.abs(to.y) < 1.8;
                if (!meets) continue;
                if (t.fallDistance > 2.5 || flat && !Casts.foe(p, t)) { if (v.y < -.2) { TelekinesisService.setVelocity(t, new Vec3(v.x * .5, Math.min(.5, -v.y * .4), v.z * .5)); sound(p, middle, SoundEvents.WOOL_FALL, 1, 1.2F); } t.resetFallDistance(); if (!Casts.foe(p, t)) continue; }
                if (!Casts.foe(p, t) || !had.add(t.getUUID())) continue;
                Captives.hold(p, t, Captives.How.ROOTED, Casts.boss(t) ? 15 : 60);
                Flung.reels(p, t, 60);
                StyleHits.hurt(p, t, 1);
                sound(p, t.position(), SoundEvents.WOOL_BREAK, 1, .8F);
            }
            if (age % 20 == 0) draws();
            return age < NET_FOR;
        }
    }

    // ---- High Five
    /** Asked while there's an empty hand up: has a friend just hit it? */
    static void fives(ServerPlayer p, List<ServerPlayer> about) {
        long now = p.serverLevel().getGameTime();
        for (ServerPlayer q : about) if (q != p && q.swinging && q.swingTime <= 2) five(p, q, now);
    }
    static boolean five(ServerPlayer p, ServerPlayer q, long now) {
        if (now < SLAPPED.getOrDefault(p.getUUID(), -10000L) || !Allies.allied(p, q) || q.distanceToSqr(p) > 5.5 * 5.5) return false;
        FarHand up = FarHands.of(p).stream().filter(h -> h.doing == FarHand.Doing.CATCHES).findFirst().orElse(null);
        if (up == null || up.at.subtract(q.getEyePosition()).normalize().dot(q.getLookAngle()) < .85) return false;
        SLAPPED.put(p.getUUID(), now + FIVES);
        find(p, FIVE);
        for (ServerPlayer o : List.of(p, q)) PlayerEnergyService.restore(o, 20);
        show(p, Piece.KINETIC_HIGH_FIVE, up.at, up.at.add(q.getEyePosition().subtract(up.at).normalize()), 1, null);
        sound(p, up.at, SoundEvents.PLAYER_ATTACK_STRONG, 1, 1.6F);
        sound(p, up.at, SoundEvents.NOTE_BLOCK_BELL.value(), .7F, 1.5F);
        pose(p, ArmPose.FAR_HIGH_FIVE, 14);
        return true;
    }

    // ---- Good Dog
    static boolean goodDog(ServerPlayer p, LivingEntity who) {
        boolean theirs = who instanceof OwnableEntity pet && p.getUUID().equals(pet.getOwnerUUID()) || who instanceof AbstractHorse horse && p.getUUID().equals(horse.getOwnerUUID());
        if (!theirs) return false;
        find(p, DOG);
        who.heal(4);
        who.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, WAGS, 1, false, false));
        who.addEffect(new MobEffectInstance(MobEffects.REGENERATION, WAGS, 0, false, false));
        p.serverLevel().broadcastEntityEvent(who, (byte) 18);
        show(p, Piece.KINETIC_GOOD_DOG, who.getEyePosition().add(0, who.getBbHeight() * .15, 0), hand(p), 1, who);
        sound(p, who.position(), who instanceof net.minecraft.world.entity.animal.Wolf ? SoundEvents.WOLF_PANT : who instanceof net.minecraft.world.entity.animal.Cat ? SoundEvents.CAT_PURREOW : SoundEvents.HORSE_BREATHE, 1, 1.2F);
        return true;
    }

    // ---- Tug of War
    /** Something in somebody else's far hand, that they're looking at. */
    static FarHand tugs(ServerPlayer p) {
        if (FarHands.free(p) == null) return null;
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(GRIP_RANGE));
        for (FarHand h : TelekinesisService.everyHand())
            if (h.owner != p && h.body != null && !h.second && h.body != p && h.body.level() == p.level() && h.body.getBoundingBox().inflate(.4).clip(eye, end).isPresent() && StyleHits.exposed(p, eye, h.body.getBoundingBox().getCenter())
                    && (Allies.allied(p, h.owner) || Casts.foe(p, h.owner))) return h;
        return null;
    }
    static boolean tug(ServerPlayer p) {
        FarHand theirs = tugs(p), mine = theirs == null ? null : FarHands.borrow(p, 6);
        if (mine == null) return false;
        find(p, TUG); find(theirs.owner, TUG);
        go(new Tug(p, mine, theirs));
        for (ServerPlayer o : List.of(p, theirs.owner)) { say(o, "telekinesis.heroesevolved.tug"); pose(o, ArmPose.FAR_BOTH, 14); }
        return true;
    }
    /** Grip, again, as fast as they like: that's a pull. */
    static boolean pulls(ServerPlayer p) {
        for (Tug t : Casts.all(Tug.class)) if (t.age > 1 && (t.p == p || t.theirs.owner == p)) { t.lead += t.p == p ? 1 : -1; sound(p, t.what.position(), SoundEvents.LEASH_KNOT_PLACE, .8F, 1.2F); return true; }
        return false;
    }
    static final class Tug extends Out {
        final FarHand mine, theirs; final Entity what; int lead;
        Tug(ServerPlayer p, FarHand mine, FarHand theirs) { super(p); this.mine = mine; this.theirs = theirs; what = theirs.body; }
        @Override protected boolean tick() {
            if (theirs.body != what || !what.isAlive()) return false;
            FarHands.keeps(mine);
            ServerPlayer q = theirs.owner;
            theirs.until = Math.max(theirs.until, theirs.now() + 4);
            Vec3 a = hold(p, what, 0, false), b = hold(q, what, 0, false);
            double share = Mth.clamp(.5 + lead * .08 + Math.sin(age * .9) * .06, .1, .9);
            theirs.does(FarHand.Doing.GOES, b.lerp(a, share).add(0, what.getBbHeight() * .5, 0), null, 6);
            if (age % 6 == 0) { show(p, Piece.KINETIC_TUG, KineticMoves.hand(p), what.getBoundingBox().getCenter(), share, what); show(q, Piece.KINETIC_TUG, KineticMoves.hand(q), what.getBoundingBox().getCenter(), 1 - share, what); }
            if (age < TUGS && Math.abs(lead) < 8) return true;
            boolean won = lead > 0 || lead == 0 && p.getRandom().nextBoolean();
            if (what instanceof LivingEntity t && (Casts.foe(p, t) || Casts.foe(q, t))) {
                // It has had enough of this. So would you.
                FarHands.open(theirs);
                Casts.hurt(p, t, 6 + tier(p));
                Flung.reels(p, t, 60);
                TelekinesisService.setVelocity(t, new Vec3(0, .35, 0));
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, .6F);
            } else if (won) { FarHands.open(theirs); mine.freeAt = mine.now(); FarHands.take(p, what, false); }
            say(won ? p : q, "telekinesis.heroesevolved.tug_won"); say(won ? q : p, "telekinesis.heroesevolved.tug_lost");
            return false;
        }
        @Override protected void end() { mine.freeAt = mine.now(); }
    }

    static void forget(ServerPlayer p) { SLAPPED.remove(p.getUUID()); SHADOWS.remove(p.getUUID()); STILL.remove(p.getUUID()); }
    static void clear() { SLAPPED.clear(); SHADOWS.clear(); STILL.clear(); }
}
