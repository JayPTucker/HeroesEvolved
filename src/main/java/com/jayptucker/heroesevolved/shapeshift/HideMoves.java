package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Keep;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Move;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Out;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Hide: shut it, keep it, bounce on it, run through them in it, match it to the floor, or leave it behind. */
final class HideMoves {
    private HideMoves() {}

    static boolean canUse(ServerPlayer p, Press how) { return how != Press.SNEAK || under(p) != null || Parts.PARTS.blended(p) || ShapeMoves.refuse(p, "nothing_to_match"); }
    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> { if (ShapeMoves.grow(p, PartKind.JELLY) == null) return false; Casts.start(new Bounce(p)); }
            case SPRINT -> { if (ShapeMoves.grow(p, PartKind.SPINES) == null) return false; Casts.start(new Through(p)); }
            case SNEAK -> Casts.start(new Blend(p));
            case DODGE -> stepOut(p);
            default -> { return shut(p); }
        }
        return true;
    }
    /** Another press opens it, or lets the colour go. */
    static boolean open(ServerPlayer p) {
        Shut s = Casts.running(p, Shut.class);
        if (s != null && s.age > 4) { s.stop(); return true; }
        Roll r = Casts.running(p, Roll.class);
        if (r != null && r.age > 6) { r.stop(); return true; }
        if (p.isShiftKeyDown() && Parts.PARTS.blended(p) && !Press.dodged(p)) { Casts.stop(p, Blend.class); return true; }
        return false;
    }

    // ---- Shut
    private static boolean shut(ServerPlayer p) {
        Parts.Worn had = Parts.PARTS.worn(p, Slot.HIDE);
        boolean kept = had != null && had.kept && !Parts.PARTS.surging(p);
        Parts.Worn w = kept ? had : ShapeMoves.grow(p, Slot.HIDE, (LivingEntity) null);
        if (w == null) return false;
        ShapeMoves.sound(p, p.position(), w.kind == PartKind.JELLY ? SoundEvents.SLIME_SQUISH : SoundEvents.ARMADILLO_ROLL, 1, .8F);
        Casts.start(ShapeMoves.has(p, ShapeshiftSkills.HEDGEHOG) ? new Roll(p, w) : new Shut(p, w));
        Casts.start(new Keep(p, Slot.HIDE, kept));
        return true;
    }
    /** For one blow. Whatever it was, it bounces off. */
    static final class Shut extends ShapeMoves.Hands {
        final Parts.Worn w; final @Nullable ServerPlayer beside;
        Shut(ServerPlayer p, Parts.Worn w) {
            super(p);
            this.w = w;
            beside = ShapeMoves.has(p, ShapeshiftSkills.ROOM_FOR_TWO) ? ShapeMoves.friends(p, PartGeometry.BESIDE).stream().findFirst().orElse(null) : null;
            Parts.PARTS.shut(p, PartGeometry.SHUTS);
            ShapeMoves.pose(p, ArmPose.SHIFT_TUCK, PartGeometry.SHUTS);
            // From inside: only they're shown this one (PartArt).
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.SetPiecePayload(Piece.SHIFT_SHELL.ordinal(), p.position(), p.position().add(0, p.getBbHeight(), 0), PartGeometry.SHUTS / 20F, p.getId(), w.kind.ordinal() | 16, 0));
            if (beside != null) ShapeMoves.show(p, Piece.SHIFT_SHELL, beside.position(), beside.position().add(0, beside.getBbHeight(), 0), PartGeometry.SHUTS / 20F, beside, w.kind.ordinal());
        }
        @Override protected boolean tick() {
            // Still down: they meant to keep it, not to hide in it.
            if (age == Press.HOLD && held(Move.HIDE)) return false;
            p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
            return age < PartGeometry.SHUTS;
        }
        @Override protected void end() { Parts.PARTS.shut(p, 0); }
    }
    /** Whether it's shut round {@code q}: their own, or the friend's beside them. */
    static @Nullable Shut round(ServerPlayer q) {
        for (Shut s : Casts.all(Shut.class)) if (s.p == q || s.beside == q && q.distanceToSqr(s.p) <= 36) return s;
        return null;
    }
    /** A blow meets it. Back it goes, and it's open again. */
    static boolean bounces(ServerPlayer q, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_EFFECTS) || source.getEntity() == null && source.getDirectEntity() == null && source.getSourcePosition() == null) return false;
        if (Casts.running(q, Roll.class) != null) { ShapeMoves.sound(q, q.position(), SoundEvents.SHIELD_BLOCK, .8F, 1.3F); return true; }
        Shut s = round(q);
        if (s == null) return false;
        ShapeMoves.sound(q, q.position(), SoundEvents.SHIELD_BLOCK, 1.2F, .7F);
        ShapeMoves.show(q, Piece.SHIFT_CLANG, ShapeMoves.middle(q), source.getSourcePosition() == null ? ShapeMoves.middle(q).add(ShapeMoves.forward(q)) : source.getSourcePosition(), 1.2, q, s.w.kind.ordinal());
        if (source.getDirectEntity() instanceof Projectile shot && !shot.isRemoved()) Shots.turn(shot, (source.getEntity() == null ? shot.getDeltaMovement().scale(-1) : ShapeMoves.middle(s.p).vectorTo(source.getEntity().getEyePosition())).normalize(), s.p);
        else if (source.getEntity() instanceof LivingEntity foe && ShapeMoves.foe(s.p, foe) && foe.distanceToSqr(q) < 49)
            ShapeMoves.blow(s.p, foe, s.w, ShapeMoves.power(s.p) * .7, ShapeMoves.away(q.position(), foe.position(), ShapeMoves.forward(q)));
        s.stop();
        return true;
    }
    /** Hedgehog: shut, and away through everybody, until there's a wall. */
    static final class Roll extends ShapeMoves.Hands {
        final Parts.Worn w; final Vec3 way = ShapeMoves.forward(p); final Set<LivingEntity> hit = new HashSet<>(); Vec3 last = p.position(); int stuck, still;
        Roll(ServerPlayer p, Parts.Worn w) { super(p); this.w = w; Parts.PARTS.shut(p, PartGeometry.ROLLS); ShapeMoves.pose(p, ArmPose.SHIFT_ROLL, 14); }
        @Override protected boolean tick() {
            if (age < PartGeometry.HITS) return true;
            if (age == Press.HOLD && held(Move.HIDE)) return false;
            if (age % 8 == 0) ShapeMoves.pose(p, ArmPose.SHIFT_ROLL, 14);
            StyleMotion.push(p, way.scale(PartGeometry.ROLL_SPEED).add(0, p.onGround() ? -.08 : Math.min(0, p.getDeltaMovement().y), 0));
            Vec3 now = p.position();
            // A wall, and not just a slow moment: their own computer says where they are, and it can say nothing for a few ticks and then all of it at once.
            boolean wall = !p.level().noCollision(p, p.getBoundingBox().inflate(-.05, 0, -.05).move(way.scale(.6)).move(0, .6, 0));
            still = age > 8 && now.subtract(last).horizontalDistance() < .1 ? still + 1 : 0;
            stuck = wall ? stuck + 1 : 0;
            last = now;
            for (LivingEntity t : ShapeMoves.foes(p, ShapeMoves.middle(p).add(way.scale(.6)), PartGeometry.TRAMPLES)) if (hit.add(t)) ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * .8, ShapeMoves.away(p.position(), t.position(), way).add(way).normalize());
            return age < PartGeometry.ROLLS && stuck < 3 && still < 12;
        }
        @Override protected void end() { Parts.PARTS.shut(p, 0); if (stuck >= 3) { ShapeMoves.sound(p, p.position(), SoundEvents.SHIELD_BLOCK, 1, .6F); ShapeMoves.pose(p, ArmPose.SHIFT_LAND, 10); } }
    }

    // ---- In the air
    /** They bounce, and so does whoever they land on. */
    static final class Bounce extends Out {
        double top = p.getY(); int bounces;
        Bounce(ServerPlayer p) {
            super(p);
            ShapeMoves.pose(p, ArmPose.SHIFT_BALL, 16);
            Casts.all(Bounce.class).forEach(o -> { if (o.p == p) o.stop(); });
        }
        @Override protected boolean tick() {
            top = Math.max(top, p.getY());
            p.resetFallDistance();
            Parts.Worn w = Parts.PARTS.worn(p, Slot.HIDE);
            if (w == null) w = Parts.PARTS.grow(p, Slot.HIDE, Bestiary.of(p, PartKind.JELLY), 20);
            else if (!w.kept) w.until = Math.max(w.until, com.jayptucker.heroesevolved.newpower.Reserve.now(p) + 8);
            if (p.isInWater() || age > 300) return false;
            if (age % 10 == 0) ShapeMoves.pose(p, ArmPose.SHIFT_BALL, 14);
            if (age < 2 || !p.onGround()) return true;
            double fell = top - p.getY();
            ShapeMoves.show(p, Piece.SHIFT_SPLAT, p.position(), p.position(), Math.min(PartGeometry.BOUNCE, 1.6 + fell * .15), null, Bestiary.chosen(p, Slot.HIDE).type() == net.minecraft.world.entity.EntityType.MAGMA_CUBE ? 1 : 0);
            ShapeMoves.sound(p, p.position(), SoundEvents.SLIME_BLOCK_FALL, 1.2F, .7F);
            if (w != null) for (LivingEntity t : ShapeMoves.foes(p, p.position().add(0, .5, 0), PartGeometry.BOUNCE)) ShapeMoves.blow(p, t, w, Math.min(12, ShapeMoves.power(p) * (bounces == 0 ? .7 : .4) + fell * .35), ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p)));
            if (bounces++ >= 1 || p.isShiftKeyDown()) return false;
            top = p.getY();
            Casts.launch(p, new Vec3(p.getDeltaMovement().x, Math.min(1.15, .5 + fell * .045), p.getDeltaMovement().z).add(ShapeMoves.forward(p).scale(.25)));
            return true;
        }
    }

    // ---- Sprinting
    /** All points, straight through them. */
    static final class Through extends ShapeMoves.Hands {
        final Vec3 way = ShapeMoves.forward(p); final Set<LivingEntity> hit = new HashSet<>();
        Through(ServerPlayer p) { super(p); ShapeMoves.pose(p, ArmPose.SHIFT_BRISTLE, PartGeometry.THROUGH + 2); ShapeMoves.sound(p, p.position(), SoundEvents.PUFFER_FISH_BLOW_UP, 1.2F, .9F); }
        @Override protected boolean tick() {
            StyleMotion.push(p, way.scale(PartGeometry.THROUGH_SPEED).add(0, p.onGround() ? -.05 : Math.min(.05, p.getDeltaMovement().y), 0));
            Parts.Worn w = Parts.PARTS.worn(p, Slot.HIDE);
            if (w != null) for (LivingEntity t : ShapeMoves.foes(p, ShapeMoves.middle(p).add(way.scale(.6)), PartGeometry.SPIKES)) if (hit.add(t)) ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * .85, ShapeMoves.away(p.position(), t.position(), way).scale(.5));
            return age < PartGeometry.THROUGH;
        }
    }

    // ---- Sneaking
    private static @Nullable BlockState under(ServerPlayer p) {
        for (double d : new double[] {.2, 1.1}) {
            BlockState s = p.level().getBlockState(BlockPos.containing(p.getX(), p.getY() - d, p.getZ()));
            if (!s.isAir() && s.getRenderShape() == RenderShape.MODEL) return s;
        }
        return null;
    }
    /** The colour of whatever they're on. Nothing sees them from more than eight blocks, until they do something about it. */
    static final class Blend extends Out {
        BlockState as = under(p); final int hurt = p.hurtTime;
        Blend(ServerPlayer p) {
            super(p);
            Casts.all(Blend.class).forEach(o -> { if (o.p == p) o.stop(); });
            Parts.PARTS.blend(p, as, PartGeometry.BLENDS);
            ShapeMoves.pose(p, ArmPose.SHIFT_FIT, 14);
            ShapeMoves.sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .7F, .6F);
            for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(ShapeshiftService.HUNTER_SCAN), m -> m.distanceToSqr(p) > PartGeometry.BLEND_SEEN * PartGeometry.BLEND_SEEN && ShapeshiftService.targets(m, p))) ShapeshiftService.lose(mob, p);
        }
        @Override protected boolean tick() {
            if (age % 5 == 0) { BlockState s = under(p); if (s != null && s != as) { as = s; Parts.PARTS.blend(p, null, 0); Parts.PARTS.blend(p, as, PartGeometry.BLENDS - age); } }
            return age < PartGeometry.BLENDS && !(age > 10 && (p.swinging || p.hurtTime > 0)) && Parts.PARTS.blended(p);
        }
        @Override protected void end() { Parts.PARTS.blend(p, null, 0); ShapeMoves.sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .5F, 1.4F); }
    }

    // ---- After a dodge
    /** Right out of it, and round behind them. They're still hitting the empty one. */
    static void stepOut(ServerPlayer p) {
        LivingEntity foe = ShapeMoves.attacker(p, PartGeometry.STEP_BEHIND);
        Vec3 old = p.position(), to = spot(p, foe);
        ShapeshiftTricks.decoy(p);
        if (to.distanceToSqr(old) > 1e-4) {
            float yaw = p.getYRot(), pitch = p.getXRot();
            if (foe != null) { Vec3 look = foe.getBoundingBox().getCenter().subtract(to.add(0, p.getEyeHeight(), 0)); yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z)); pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())); }
            p.teleportTo(p.serverLevel(), to.x, to.y, to.z, yaw, pitch);
            p.absMoveTo(to.x, to.y, to.z, yaw, pitch);
        }
        p.resetFallDistance();
        ShapeMoves.show(p, Piece.SHIFT_SKIN_SLIP, old, to, p.getBbHeight(), p);
        ShapeMoves.sound(p, old, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .4F);
        ShapeMoves.pose(p, ArmPose.SHIFT_SHED, 14);
        if (foe != null && !Casts.boss(foe)) ShapeshiftTricks.hush(foe, 10);
    }
    /** Behind a near one, or round its side if its back's to a wall; or a few blocks off. Never through anything. */
    private static Vec3 spot(ServerPlayer p, @Nullable LivingEntity foe) {
        if (foe != null) {
            Vec3 facing = Vec3.directionFromRotation(0, foe.getYRot()), away = ShapeMoves.away(foe.position(), p.position(), facing);
            double back = (foe.getBbWidth() + p.getBbWidth()) * .5 + 1.2;
            for (Vec3 way : List.of(facing.scale(-1), StyleHits.right(away), StyleHits.right(away).scale(-1))) {
                Vec3 at = StyleOps.ground(p.serverLevel(), foe.position().add(way.scale(back)).add(0, .6, 0));
                if (Math.abs(at.y - foe.getY()) <= 1.6 && SpaceTimeService.safe(p, at)) return at;
            }
        }
        return SpeedService.swept(p, ShapeMoves.forward(p).scale(-3));
    }
}
