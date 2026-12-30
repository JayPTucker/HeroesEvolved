package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Hands;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Rapid Mending: shut it, now. And limp, loose, out of you, and the one you've just braced. */
final class Mends {
    /** Clean Break: when the free second press runs out. */
    private static final Map<UUID, Long> SNAPS = new HashMap<>();
    private Mends() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> limp(p);
            case SPRINT -> loose(p);
            case SNEAK -> pushOut(p);
            case DODGE -> knitted(p);
            default -> { Casts.start(new Knit(p)); yield true; }
        };
    }

    /** Shut at once, and for as long as the key's down after that, a bit more every half second. */
    static final class Knit extends Hands {
        Knit(ServerPlayer p) {
            super(p);
            shut(p, 6);
            RegenMoves.pose(p, ArmPose.REGEN_MEND, 14);
            RegenMoves.say(p, "regen.heroesevolved.mended");
        }
        @Override protected boolean tick() {
            if (age < Press.HOLD) return true;
            if (!held(Move.MEND) || age > Press.HOLD + RegenGeometry.MEND_MOST) return false;
            if (age == Press.HOLD) RegenMoves.pose(p, ArmPose.REGEN_KNITTING, 12);
            if ((age - Press.HOLD) % 8 == 7) RegenMoves.pose(p, ArmPose.REGEN_KNITTING, 12);
            if ((age - Press.HOLD) % RegenGeometry.MEND_EVERY == 0) {
                p.heal(1);
                Growths.GROWTHS.close(p);
                RegenMoves.show(p, Piece.REGEN_KNIT, p.position(), p.position(), .7, p);
                if (age % 20 < 10) RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .7F, 1.3F);
            }
            return true;
        }
    }
    /** Three hearts, whatever's open is in, and any limb that's off is on its way. */
    private static void shut(ServerPlayer p, float health) {
        p.heal(health);
        p.clearFire();
        int n = Growths.GROWTHS.close(p);
        BodyService.regrowAll(p);
        if (n > 0 && RegenMoves.has(p, RegenSkills.CLEAN_BREAK)) SNAPS.put(p.getUUID(), Reserve.now(p) + RegenGeometry.SNAP_AGAIN);
        RegenMoves.show(p, Piece.REGEN_KNIT, p.position(), p.position(), 1, p);
        RegenMoves.sound(p, p.position(), SoundEvents.SLIME_SQUISH_SMALL, 1, .7F);
        RegenMoves.sound(p, p.position(), SoundEvents.BONE_BLOCK_PLACE, .9F, 1.3F);
    }

    // ---- Clean Break
    /** Rapid Mending again, straight after: it's snapped off, and it's on its way. Free. */
    static boolean snap(ServerPlayer p) {
        Long until = SNAPS.get(p.getUUID());
        Part part = Growths.GROWTHS.newest(p);
        if (until == null || Reserve.now(p) > until || part == null) return false;
        SNAPS.remove(p.getUUID());
        List<Growth> of = Growths.GROWTHS.on(p, part);
        boolean fresh = RegenMoves.has(p, RegenSkills.RECKLESS_ABANDON) && Growths.GROWTHS.fresh(p, part);
        Growths.GROWTHS.take(p, part);
        RegenMoves.pose(p, ArmPose.REGEN_THROW, 12);
        RegenMoves.sound(p, p.position(), SoundEvents.BONE_BLOCK_BREAK, 1.2F, 1.2F);
        Casts.start(new Thrown(p, of, RegenMoves.power(p) * (fresh ? 1.5 : 1)));
        return true;
    }
    /** A piece of them on its way, and what it's made of. */
    static final class Thrown extends Out {
        final List<Growth> of; final double damage; final Vec3 way; Vec3 at;
        Thrown(ServerPlayer p, List<Growth> of, double damage) {
            super(p);
            this.of = of; this.damage = damage; at = RegenMoves.hand(p); way = p.getLookAngle();
            // Drawn to whoever's in the way of it now, so it isn't seen to go on through them.
            LivingEntity met = StyleHits.firstInTube(p, at, way, RegenGeometry.SNAP_REACH, .5, false);
            Vec3 end = met == null ? StyleHits.reach(p, p.getEyePosition(), way, RegenGeometry.SNAP_REACH) : RegenMoves.middle(met).subtract(way.scale(.3));
            RegenMoves.show(p, Piece.REGEN_THROWN, at, end, Math.max(1, end.distanceTo(at) / RegenGeometry.SNAP_SPEED), null, seed(of));
        }
        @Override protected boolean tick() {
            Vec3 on = at.add(way.scale(RegenGeometry.SNAP_SPEED));
            LivingEntity t = StyleHits.firstInTube(p, at, way, RegenGeometry.SNAP_SPEED, .5, false);
            if (t != null) { RegenMoves.blow(p, t, of, damage, RegenMoves.away(at, t.position(), way)); return false; }
            if (!StyleHits.exposed(p, at, on)) return false;
            at = on;
            return age * RegenGeometry.SNAP_SPEED < RegenGeometry.SNAP_REACH;
        }
    }
    static int seed(List<Growth> of) { int s = 0; for (Growth g : of) s |= 1 << g.ordinal(); return s; }

    // ---- In the air
    static boolean limp(ServerPlayer p) { Casts.start(new Limp(p)); RegenMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, .8F, .5F); return true; }
    /** Arms, legs and all. Whatever the ground does, it does to the legs ({@link #landed}). */
    static final class Limp extends Out {
        Limp(ServerPlayer p) { super(p); RegenMoves.pose(p, ArmPose.REGEN_LIMP, 14); }
        @Override protected boolean tick() {
            if (age % 8 == 0) RegenMoves.pose(p, ArmPose.REGEN_LIMP, 14);
            if (p.onGround() && age > 2 || p.isInWater() || age > 400) { RegenMoves.pose(p, ArmPose.REGEN_LAND, 14); return false; }
            return true;
        }
    }
    static boolean limping(ServerPlayer p) { return Casts.running(p, Limp.class) != null; }
    /** It hurt that much, and it was both legs. They're bone before anybody's looked. */
    static void landed(ServerPlayer p, float hurt) {
        for (Part leg : new Part[]{Part.RIGHT_LEG, Part.LEFT_LEG}) if (!BodyService.missing(p, leg.limb())) Growths.GROWTHS.grow(p, leg, Growth.BONE);
        Growths.GROWTHS.sync(p, true);
        RegenMoves.show(p, Piece.REGEN_SLAM, p.position(), p.position(), 1.6, null, 1 << Growth.BONE.ordinal());
        RegenMoves.sound(p, p.position(), SoundEvents.BONE_BLOCK_BREAK, 1.2F, .8F);
    }

    // ---- Sprinting
    /** Out of a web, a fist or a block of ice. Some of them stays behind. */
    static boolean loose(ServerPlayer p) {
        Captives.free(p);
        if (CryoService.isFrozen(p)) CryoService.releaseEntity(p);
        com.jayptucker.heroesevolved.telekinesis.TelekinesisService.slip(p);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        p.setTicksFrozen(0);
        for (BlockPos at : BlockPos.betweenClosed(p.blockPosition().offset(-1, 0, -1), p.blockPosition().offset(1, 2, 1))) {
            var s = p.level().getBlockState(at);
            if ((s.is(Blocks.COBWEB) || s.is(Blocks.SWEET_BERRY_BUSH)) && p.getBoundingBox().inflate(.3).intersects(new net.minecraft.world.phys.AABB(at))
                    && com.jayptucker.heroesevolved.effects.WorldMutationPolicy.canEdit(p, p.serverLevel(), at.immutable())) p.serverLevel().destroyBlock(at.immutable(), true, p);
        }
        RegenMoves.pay(p, 2);
        StyleMotion.dash(p, RegenMoves.forward(p).scale(.9), .1, 4, 7, false, false);
        RegenMoves.pose(p, ArmPose.REGEN_LOOSE, 14);
        RegenMoves.show(p, Piece.REGEN_TORN, RegenMoves.middle(p), RegenMoves.middle(p).add(RegenMoves.forward(p)), 1, null);
        RegenMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .6F);
        RegenMoves.sound(p, p.position(), SoundEvents.HONEY_BLOCK_BREAK, 1, .6F);
        return true;
    }

    // ---- Sneaking
    /** Arrows, shots, poison. The arrows go in their pocket; ten at once is Pincushion. */
    static boolean pushOut(ServerPlayer p) {
        int arrows = p.getArrowCount(), stings = p.getStingerCount();
        p.setArrowCount(0);
        p.setStingerCount(0);
        for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) p.removeEffect(e.getEffect());
        p.heal(2);
        if (arrows > 0) { ItemStack mine = new ItemStack(Items.ARROW, arrows); if (!p.getInventory().add(mine)) p.drop(mine, false); }
        RegenMoves.pose(p, ArmPose.REGEN_PUSH_OUT, 16);
        RegenMoves.show(p, Piece.REGEN_OUT, p.position(), p.position(), Math.min(20, 4 + arrows + stings), p);
        RegenMoves.sound(p, p.position(), SoundEvents.CHAIN_PLACE, 1, 1.6F);
        RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, 1);
        if (arrows >= 10 && RegenHidden.find(p, "pincushion")) RegenHidden.pincushion(p, arrows);
        if (arrows > 0) RegenMoves.say(p, "regen.heroesevolved.out", arrows); else RegenMoves.say(p, "regen.heroesevolved.out_none");
        return true;
    }

    // ---- After a Brace
    /** Half of what it did back, and all of what it grows. */
    static boolean knitted(ServerPlayer p) {
        Growths.Body b = Growths.GROWTHS.body(p);
        boolean lately = Reserve.now(p) - b.lastAt <= RegenGeometry.BRACED_AGO;
        shut(p, lately ? Math.max(3, b.lastAmount * .5F) : 3);
        if (lately && b.lastKind != null) { Growths.GROWTHS.grow(p, b.lastPart, b.lastKind); Growths.GROWTHS.sync(p, true); }
        RegenMoves.pose(p, ArmPose.REGEN_KNIT_ARM, 14);
        return true;
    }

    static void forget(ServerPlayer p) { SNAPS.remove(p.getUUID()); }
    static void clear() { SNAPS.clear(); }
}
