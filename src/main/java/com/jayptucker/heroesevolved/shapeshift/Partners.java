package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.hydro.Waters;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.pyro.PyroGeometry;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Two friends who can do something with it. <b>Here Be Dragons:</b> somebody else's head on, and a friend of Pyrokinesis, sneaking with
 * a hand on their back: they've the wings, the neck and the teeth, and the friend's got the fire. <b>Something in the Water:</b> sneaking
 * into a friend's water, and going wherever it's bent, mouth first. Neither is a combo: nobody presses anything for it.
 */
final class Partners {
    private static final Map<UUID, Long> BREATHED = new HashMap<>(), SWAM = new HashMap<>();
    private Partners() {}

    static void tick(ServerPlayer p, long now) {
        if (now % 5 != 2 || p.isPassenger() || p.isSpectator() || !ShapeMoves.mine(p)) return;
        if (now % 10 == 2 && now - BREATHED.getOrDefault(p.getUUID(), -10_000L) >= PartGeometry.PARTNERS && headed(p) && !p.isInWaterRainOrBubble())
            for (LivingEntity f : Casts.friends(p, p.position(), 3, false)) if (f instanceof ServerPlayer friend && fires(p, friend)) {
                BREATHED.put(p.getUUID(), now);
                Casts.start(new Dragon(p, friend));
                ShapeMoves.pose(friend, ArmPose.PYRO_PUFF, 12);
                return;
            }
        if (p.isShiftKeyDown() && now - SWAM.getOrDefault(p.getUUID(), -10_000L) >= PartGeometry.PARTNERS && !ShapeshiftService.morphed(p) && Casts.running(p, Swim.class) == null) {
            Waters.Body b = Waters.near(p.serverLevel(), p.position(), PartGeometry.INTO_WATER);
            if (b != null && swims(p, b)) { SWAM.put(p.getUUID(), now); Casts.start(new Swim(p, b)); }
        }
    }
    /** Somebody else's head, or somebody else altogether. */
    private static boolean headed(ServerPlayer p) { return Parts.PARTS.worn(p, Slot.HEAD) != null || Parts.PARTS.everything(p); }
    private static boolean fires(ServerPlayer p, ServerPlayer friend) {
        return friend.isShiftKeyDown() && friend.distanceTo(p) <= 2.2 && NewPowers.wields(friend, ModAbilities.PYROKINESIS_ID)
                && ShapeMoves.middle(p).subtract(friend.getEyePosition()).normalize().dot(friend.getLookAngle()) >= .7;
    }
    /** A friend's, out of their hands and wet. */
    private static boolean swims(ServerPlayer p, Waters.Body b) {
        return b.owner != p && b.level == p.serverLevel() && Allies.allied(p, b.owner) && switch (b.shape) { case HOME, GONE, GUEST, FROZEN -> false; default -> true; };
    }

    /** Wings, a neck, and a mouthful of somebody else's fire. The aim's theirs; the burning's the friend's, who'll set off whatever they'd left dark. */
    static final class Dragon extends Out {
        private final ServerPlayer friend;
        Dragon(ServerPlayer p, ServerPlayer friend) {
            super(p);
            this.friend = friend;
            Parts.PARTS.dragon(p, PartGeometry.DRAGON + 6);
            Parts.PARTS.wings(p, PartGeometry.DRAGON + 6);
            Parts.PARTS.size(p, PartGeometry.DRAGON_BIG, PartGeometry.DRAGON);
            ShapeMoves.say(p, "shapeshift.heroesevolved.dragons");
            ShapeMoves.say(friend, "shapeshift.heroesevolved.dragons_fire", p.getDisplayName());
            ShapeMoves.sound(p, p.position(), SoundEvents.ENDER_DRAGON_GROWL, .7F, 1.35F);
            flap(PartGeometry.DRAGON_UP);
        }
        private void flap(double up) {
            if (!p.isShiftKeyDown()) StyleMotion.push(p, p.getDeltaMovement().multiply(1, 0, 1).add(0, up, 0));
            ShapeMoves.pose(p, ArmPose.SHIFT_FLAP, 20);
            ShapeMoves.sound(p, p.position(), SoundEvents.ENDER_DRAGON_FLAP, .8F, 1.2F);
        }
        @Override protected boolean tick() {
            if (friend.isRemoved() || !friend.isAlive() || p.isInWater()) return false;
            p.resetFallDistance();
            if (age % 20 == 0) flap(PartGeometry.DRAGON_FLAP);
            if (age >= PartGeometry.DRAGON_BREATHES && age % 5 == 0) breathe();
            return age < PartGeometry.DRAGON;
        }
        private void breathe() {
            Vec3 mouth = PartGeometry.mouth(p, 1), aim = p.getLookAngle();
            BlockHitResult hit = level.clip(new ClipContext(mouth, mouth.add(aim.scale(PartGeometry.DRAGON_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
            double reach = mouth.distanceTo(hit.getLocation());
            boolean blue = PyroService.isBlue(friend);
            SetPiecePayload.send(level, Piece.PYRO_BREATH, mouth, mouth.add(aim.scale(reach)), (float) (1.5 + (blue ? PyroGeometry.BLUE_SCALE : 0)), p);
            float damage = (float) (PartGeometry.DRAGON_BURNS * NewPowers.grown(NewPowers.level(friend, ModAbilities.PYROKINESIS_ID)));
            for (LivingEntity t : ShapeMoves.foes(p, mouth.add(aim.scale(reach / 2)), reach / 2 + 2)) {
                Vec3 d = ShapeMoves.middle(t).subtract(mouth);
                double along = d.dot(aim), wide = .7 + along * .16 + t.getBbWidth() * .5;
                if (along < -.2 || along > reach + .4 || d.subtract(aim.scale(along)).lengthSqr() > wide * wide || !StyleHits.exposed(p, mouth, ShapeMoves.middle(t))) continue;
                PyroService.burn(friend, t, damage, 4);
                StyleHits.shove(t, aim.scale(.16).add(0, .04, 0));
            }
            if (hit.getType() == HitResult.Type.BLOCK && age % 10 == 0) {
                BlockPos at = hit.getBlockPos().relative(hit.getDirection());
                PyroService.ignite(friend, level, at, blue);
            }
            if (age % 10 == 0) ShapeMoves.sound(p, mouth, SoundEvents.FIRECHARGE_USE, .8F, .7F);
        }
        @Override protected void end() { Parts.PARTS.dragon(p, 0); Parts.PARTS.wings(p, 0); }
    }
    static boolean breathing(ServerPlayer p) { return Casts.running(p, Dragon.class) != null; }

    /** In it, with a tail, for as long as they sneak: out at whoever it passes, and back in. */
    static final class Swim extends Out {
        private final Waters.Body water;
        private final Map<UUID, Integer> bitten = new HashMap<>();
        private int bit = -100;
        Swim(ServerPlayer p, Waters.Body water) {
            super(p);
            this.water = water;
            Parts.PARTS.fish(p, PartGeometry.SWIMS);
            if (Parts.PARTS.worn(p, Slot.HEAD) == null) Parts.PARTS.lend(p, ShapeshiftForm.of(EntityType.DOLPHIN), PartKind.JAWS, PartGeometry.SWIMS);
            ShapeMoves.say(p, "shapeshift.heroesevolved.in_the_water");
            splash(1.4);
        }
        private void splash(double size) {
            ShapeMoves.show(p, Piece.HYDRO_SPLASH, p.position(), p.position().add(0, 1, 0), size, null);
            ShapeMoves.sound(p, p.position(), SoundEvents.DOLPHIN_SPLASH, 1, .8F);
        }
        @Override protected boolean tick() {
            if (age > 4 && !p.isShiftKeyDown() || p.isPassenger() || !swims(p, water)) return false;
            p.resetFallDistance();
            Vec3 to = water.at.add(0, .3, 0).subtract(p.position());
            if (to.lengthSqr() > PartGeometry.LEFT_BEHIND * PartGeometry.LEFT_BEHIND) return false;
            // On the way back in from a bite they've a moment of their own.
            if (age - bit > 6) {
                double far = to.length();
                StyleMotion.push(p, far < .3 ? new Vec3(0, .04, 0) : to.scale(Math.min(PartGeometry.SWIM_SPEED, far * .6) / far));
                if (age % 8 == 0) ShapeMoves.pose(p, ArmPose.SHIFT_DIVE, 14);
                if (age - bit >= PartGeometry.BITES_AGAIN) bite();
            }
            return age < PartGeometry.SWIMS;
        }
        private void bite() {
            Parts.Worn w = Parts.PARTS.worn(p, Slot.HEAD);
            LivingEntity t = ShapeMoves.foes(p, ShapeMoves.middle(p), PartGeometry.FROM_WATER).stream()
                    .filter(x -> age - bitten.getOrDefault(x.getUUID(), -1000) >= PartGeometry.SAME_AGAIN && StyleHits.exposed(p, ShapeMoves.middle(p), ShapeMoves.middle(x)))
                    .min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(p))).orElse(null);
            if (t == null || w == null) return;
            bit = age;
            bitten.put(t.getUUID(), age);
            Vec3 way = ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p));
            StyleMotion.push(p, way.scale(.55).add(0, .42, 0));
            ShapeMoves.pose(p, w.kind == PartKind.JAWS ? ArmPose.SHIFT_BITE : ArmPose.SHIFT_BUTT, 12);
            splash(1);
            ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * 1.1, way);
        }
        @Override protected void end() {
            Parts.PARTS.fish(p, 0);
            Parts.Worn w = Parts.PARTS.worn(p, Slot.HEAD);
            if (w != null && w.lent) w.until = Math.min(w.until, Reserve.now(p) + PartGeometry.SHRINKS);
            splash(1.2);
        }
    }
    static boolean swimming(ServerPlayer p) { return Casts.running(p, Swim.class) != null; }

    static void forget(ServerPlayer p) { BREATHED.remove(p.getUUID()); SWAM.remove(p.getUUID()); }
    static void clear() { BREATHED.clear(); SWAM.clear(); }
}
