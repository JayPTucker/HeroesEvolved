package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Hands;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Keep;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Move;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Arm: one blow with somebody else's, and it's gone. Or it stays. */
final class ArmMoves {
    private ArmMoves() {}

    static boolean canUse(ServerPlayer p, Press how) {
        return switch (how) {
            case SNEAK -> door(p) != null || holding(p) != null || ShapeMoves.refuse(p, "nothing_for_a_hand");
            case DODGE -> ShapeMoves.attacker(p, PartGeometry.OVER) != null || ShapeMoves.refuse(p, "nobody_swinging");
            case AIR -> edge(p) != null || ShapeMoves.ahead(p, reach(p), 1.2) != null || ShapeMoves.refuse(p, "nothing_to_catch");
            default -> true;
        };
    }
    /** All of something, a tap is its own attack: it costs what it costs, over and above this. */
    static boolean instinct(ServerPlayer p, Press how) { return (ShapeshiftService.morphed(p) || ShapeshiftSkills.apex(p)) && (how == Press.TAP || how == Press.SPRINT || how == Press.AIR); }
    static double reach(ServerPlayer p) { return ShapeMoves.has(p, ShapeshiftSkills.LONG_ARM) ? PartGeometry.LONG_ARM : PartGeometry.TENTACLE; }

    static boolean press(ServerPlayer p, Press how) {
        if (instinct(p, how)) return ShapeshiftInstinct.use(p, Move.ARM.cost());
        switch (how) {
            case AIR -> { if (edge(p) == null) return strike(p); Casts.start(new Reel(p, edge(p))); }
            case SPRINT -> { if (ShapeMoves.grow(p, Slot.ARM, StyleHits.aimed(p, 5, 1.5)) == null) return false; Casts.start(new Backhand(p)); }
            case SNEAK -> clever(p);
            case DODGE -> over(p);
            default -> { return strike(p); }
        }
        return true;
    }
    private static boolean strike(ServerPlayer p) {
        LivingEntity t = ShapeMoves.ahead(p, reach(p), .9);
        Parts.Worn had = Parts.PARTS.worn(p, Slot.ARM);
        boolean kept = had != null && had.kept && !Parts.PARTS.surging(p);
        Parts.Worn w = kept ? had : ShapeMoves.grow(p, Slot.ARM, t);
        if (w == null) return false;
        Casts.start(new Blow(p, w, 0));
        if (ShapeMoves.has(p, ShapeshiftSkills.TWO_LEFT)) { Parts.PARTS.both(p, PartGeometry.SHOWN); Casts.start(new Blow(p, w, PartGeometry.SECOND_ARM)); }
        Casts.start(new Keep(p, Slot.ARM, kept));
        return true;
    }
    static ArmPose pose(PartKind kind, boolean left) {
        return switch (kind) { case CLUB -> left ? ArmPose.SHIFT_CLUB_LEFT : ArmPose.SHIFT_CLUB; case CLAW -> left ? ArmPose.SHIFT_CLAW_LEFT : ArmPose.SHIFT_CLAW; default -> left ? ArmPose.SHIFT_TENTACLE_LEFT : ArmPose.SHIFT_TENTACLE; };
    }

    /** One blow, landing as the part arrives. */
    static final class Blow extends Out {
        final Parts.Worn w; final int wait; final boolean left;
        Blow(ServerPlayer p, Parts.Worn w, int wait) { super(p); this.w = w; this.wait = wait; left = wait > 0; if (!left) wind(); }
        private void wind() {
            ShapeMoves.pose(p, pose(w.kind, left), 14);
            ShapeMoves.sound(p, p.position(), w.kind == PartKind.TENTACLE ? SoundEvents.SQUID_AMBIENT : SoundEvents.PLAYER_ATTACK_SWEEP, .8F, w.kind == PartKind.CLUB ? .55F : 1.1F);
            if (w.kind != PartKind.TENTACLE && StyleHits.aimed(p, PartGeometry.ARM + 2, .8) != null) StyleMotion.push(p, ShapeMoves.forward(p).scale(.4).add(0, Math.min(0, p.getDeltaMovement().y), 0));
        }
        @Override protected boolean tick() {
            if (left && age == wait - 1) wind();
            if (age < wait + PartGeometry.HITS) return true;
            boolean far = w.kind == PartKind.TENTACLE || ShapeMoves.has(p, ShapeshiftSkills.LONG_ARM);
            double reach = far ? reach(p) : PartGeometry.ARM;
            LivingEntity t = ShapeMoves.ahead(p, reach, .8);
            if (far) {
                Vec3 from = StyleHits.hand(p, 1, !left), to = t != null ? ShapeMoves.middle(t) : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), reach);
                ShapeMoves.show(p, Piece.SHIFT_REACH, from, to, 10, p, w.kind.ordinal() | (left ? 16 : 0));
            }
            if (t == null) return false;
            Vec3 way = ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p));
            ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * (left ? .6 : 1) * (w.kind == PartKind.TENTACLE ? .8 : 1), way);
            // The long one brings back whatever it hits, whatever sort it is.
            if (far && w.kind != PartKind.TENTACLE && t.isAlive() && t.distanceTo(p) > PartGeometry.ARM) ShapeMoves.trick(p, t, PartKind.TENTACLE, 1, way);
            return false;
        }
    }

    // ---- In the air
    private static BlockHitResult seen(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        return p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    }
    /** Somewhere to catch hold of: what they're looking at, or the top of it if that's not far up. */
    static @Nullable Vec3 edge(ServerPlayer p) {
        BlockHitResult hit = seen(p, reach(p));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos at = hit.getBlockPos();
        for (int up = 0; up < 4; up++) {
            BlockPos top = at.above(up);
            if (p.level().getBlockState(top).getCollisionShape(p.level(), top).isEmpty()) break;
            if (p.level().getBlockState(top.above()).getCollisionShape(p.level(), top.above()).isEmpty()) return new Vec3(hit.getLocation().x, top.getY() + 1, hit.getLocation().z);
        }
        return hit.getLocation();
    }
    /** It's got hold, and in they go after it, up and over the edge. */
    static final class Reel extends Hands {
        final Vec3 to;
        Reel(ServerPlayer p, Vec3 to) {
            super(p);
            this.to = to;
            ShapeMoves.grow(p, Slot.ARM, Bestiary.of(p, PartKind.TENTACLE) != null ? Bestiary.of(p, PartKind.TENTACLE) : Bestiary.chosen(p, Slot.ARM));
            ShapeMoves.pose(p, ArmPose.SHIFT_REEL, PartGeometry.REELS);
            Parts.Worn w = Parts.PARTS.worn(p, Slot.ARM);
            ShapeMoves.show(p, Piece.SHIFT_REACH, ShapeMoves.hand(p), to, PartGeometry.REELS, p, (w == null ? PartKind.CLAW : w.kind).ordinal() | 32);
            ShapeMoves.sound(p, p.position(), SoundEvents.SLIME_ATTACK, .9F, .8F);
        }
        @Override protected boolean tick() {
            if (age < 2) return true;
            Vec3 d = to.add(0, .4, 0).subtract(p.position());
            p.resetFallDistance();
            if (d.length() < 1.1 || age > PartGeometry.REELS) { StyleMotion.push(p, ShapeMoves.forward(p).scale(.25).add(0, .32, 0)); return false; }
            // Up first, then in, so it clears the lip.
            Vec3 pull = d.normalize().scale(Math.min(1.15, .35 + d.length() * .16));
            if (d.y > .2 && p.horizontalCollision) pull = new Vec3(pull.x * .2, Math.max(.55, pull.y), pull.z * .2);
            StyleMotion.push(p, pull);
            return true;
        }
    }

    // ---- Sprinting
    /** A backhand as they go by. They don't slow down. */
    static final class Backhand extends Out {
        final Set<LivingEntity> hit = new HashSet<>();
        Backhand(ServerPlayer p) { super(p); ShapeMoves.pose(p, ArmPose.SHIFT_BACKHAND, 14); ShapeMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .8F); }
        @Override protected boolean tick() {
            Parts.Worn w = Parts.PARTS.worn(p, Slot.ARM);
            if (w == null) return false;
            for (LivingEntity t : ShapeMoves.foes(p, ShapeMoves.middle(p).add(ShapeMoves.forward(p).scale(.8)), PartGeometry.SWEEP)) if (hit.add(t))
                ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * .8, ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p)).add(ShapeMoves.forward(p).scale(.6)).normalize());
            return age < PartGeometry.SWEEPS;
        }
    }

    // ---- Sneaking
    private static @Nullable BlockHitResult door(ServerPlayer p) {
        BlockHitResult hit = seen(p, PartGeometry.CLEVER);
        if (hit.getType() != HitResult.Type.BLOCK) {
            Vec3 eye = p.getEyePosition();
            hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(PartGeometry.CLEVER)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        }
        if (hit.getType() != HitResult.Type.BLOCK || !p.level().mayInteract(p, hit.getBlockPos()) || !p.level().getWorldBorder().isWithinBounds(hit.getBlockPos())) return null;
        var b = p.level().getBlockState(hit.getBlockPos()).getBlock();
        return b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock || b instanceof LeverBlock || b instanceof ButtonBlock ? hit : null;
    }
    /** A creature with something in its hand. Never a person: a small, clever hand isn't a thief's. */
    private static @Nullable Mob holding(ServerPlayer p) {
        LivingEntity t = StyleHits.aimed(p, PartGeometry.CLEVER, 1);
        return t instanceof Mob mob && !Casts.boss(mob) && !mob.getMainHandItem().isEmpty() ? mob : null;
    }
    /** A small, clever hand: an iron door's no trouble to it, and nor is whatever a monster's holding. */
    static void clever(ServerPlayer p) {
        ShapeMoves.grow(p, Slot.ARM, Bestiary.of(p, PartKind.CLAW) != null ? Bestiary.of(p, PartKind.CLAW) : Bestiary.chosen(p, Slot.ARM));
        ShapeMoves.pose(p, ArmPose.SHIFT_CLEVER, 14);
        Mob mob = holding(p);
        BlockHitResult hit = mob == null ? door(p) : null;
        ShapeMoves.after(p, PartGeometry.HITS, () -> {
            if (mob != null && mob.isAlive() && !mob.getMainHandItem().isEmpty()) {
                ItemStack took = mob.getMainHandItem().copy();
                mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                ShapeMoves.show(p, Piece.SHIFT_REACH, ShapeMoves.hand(p), ShapeMoves.middle(mob), 10, p, PartKind.CLAW.ordinal() | 64);
                if (!p.getInventory().add(took)) p.drop(took, false);
                ShapeMoves.sound(p, mob.position(), SoundEvents.ITEM_PICKUP, .8F, .7F);
                if (mob.getTarget() == null) mob.setTarget(p);
            } else if (hit != null) {
                ShapeMoves.show(p, Piece.SHIFT_REACH, ShapeMoves.hand(p), hit.getLocation(), 9, p, PartKind.CLAW.ordinal());
                turn(p, hit);
            }
        });
    }
    private static void turn(ServerPlayer p, BlockHitResult hit) {
        BlockPos at = hit.getBlockPos();
        BlockState s = p.level().getBlockState(at);
        if (!WorldMutationPolicy.mayUse(p, p.serverLevel(), at)) return;
        if (s.getBlock() instanceof DoorBlock door) door.setOpen(p, p.level(), s, at, !door.isOpen(s));
        else if (s.hasProperty(BlockStateProperties.OPEN)) {
            p.level().setBlock(at, s.cycle(BlockStateProperties.OPEN), 3);
            ShapeMoves.sound(p, Vec3.atCenterOf(at), SoundEvents.IRON_TRAPDOOR_OPEN, 1, 1);
        } else s.useWithoutItem(p.level(), p, hit);
    }

    // ---- After a dodge
    /** It's still swinging. They've got it by the wrist, and over it goes. */
    static void over(ServerPlayer p) {
        LivingEntity t = ShapeMoves.attacker(p, PartGeometry.OVER);
        Parts.Worn w = ShapeMoves.grow(p, Slot.ARM, t);
        if (t == null || w == null) return;
        ShapeMoves.pose(p, ArmPose.SHIFT_THROW, 18);
        ShapeMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .7F);
        Vec3 way = ShapeMoves.away(t.position(), p.position(), ShapeMoves.forward(p).scale(-1));
        boolean boss = Casts.boss(t);
        if (!boss) Casts.start(new Over(p, t, way));
        ShapeMoves.after(p, boss ? 2 : PartGeometry.OVERS + PartGeometry.LANDS, () -> {
            if (!t.isAlive() || t.level() != p.level()) return;
            ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * 1.4, way);
            Vec3 down = StyleOps.ground(p.serverLevel(), t.position().add(0, .5, 0));
            ShapeMoves.show(p, Piece.SHIFT_THUD, down, down, 2.4, null);
            CameraShakePayload.sendAround(p.serverLevel(), t.position(), 14, .45F, 8);
            ShapeMoves.sound(p, t.position(), SoundEvents.MACE_SMASH_GROUND, 1, .9F);
        });
    }
    /** Up over their shoulder and down on the other side: swept, so never into a wall. */
    private static final class Over extends Out {
        final LivingEntity t; final Vec3 from, way;
        Over(ServerPlayer p, LivingEntity t, Vec3 way) { super(p); this.t = t; this.from = t.position(); this.way = way; }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != level || age > PartGeometry.OVERS + PartGeometry.LANDS) return false;
            // Over the top; and then it's all the way down, and that's what hurts.
            if (age > PartGeometry.OVERS) { t.setDeltaMovement(way.x * .2, -.7, way.z * .2); t.hurtMarked = true; return true; }
            double k = age / (double) PartGeometry.OVERS, far = from.subtract(p.position()).horizontalDistance() + 2.2;
            Vec3 want = from.add(way.scale(far * k)).add(0, Math.sin(k * Math.PI) * 2.6, 0);
            StyleMotion.push(t, want.subtract(t.position()));
            t.resetFallDistance();
            return true;
        }
    }
}
