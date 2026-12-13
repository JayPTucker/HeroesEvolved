package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;

/**
 * Flick (Fine Hands, December 2026, in the slot Pinned Together left when it became Pin's Rank III reward): the smallest
 * gesture the far hand makes and its longest reach. A fingertip of bent air, cocked against a thumb beside the foe you aim
 * at (up to 32 blocks), flicks it: {@link KineticGeometry#FLICK_DAMAGE} + tier, and it is knocked back along your aim (a
 * boss only flinches). Where the aim crossed the top quarter of the body it is a head flick, half again as hard, and the
 * foe reels for a moment.
 *
 * <p>The flick lands when the drawn ripple reaches the foe: both read {@link KineticGeometry#flickTravel} from the cast's
 * distance, and the server counts it down on its own tick ({@link #tick}), keeping its {@code ServerPlayer}. Whether it is
 * a head flick is fixed by the aim at the cast, so the card's precision is the player's, not the foe's.
 */
public final class Flick {
    private static final class Pending {
        final ServerPlayer owner; final ServerLevel level; final LivingEntity target; final boolean head; final float damage;
        final Vec3 direction; int wait;
        Pending(ServerPlayer owner, LivingEntity target, boolean head, float damage, Vec3 direction, int wait) {
            this.owner = owner; this.level = owner.serverLevel(); this.target = target; this.head = head; this.damage = damage;
            this.direction = direction; this.wait = wait;
        }
    }
    private static final List<Pending> PENDING = new ArrayList<>();

    private Flick() {}

    /** The foe a flick would reach now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, FLICK_BASE_RANGE, t -> TelekinesisService.hostile(p, t));
    }

    /** Whether the aim crosses {@code target}'s head: the top quarter of its body, where the look meets it. */
    public static boolean head(ServerPlayer p, LivingEntity target) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(AbilityRanges.ranged(FLICK_BASE_RANGE) + 2));
        AABB body = target.getBoundingBox();
        return body.inflate(.05).clip(eye, end).map(at -> at.y >= body.minY + target.getBbHeight() * FLICK_HEAD_SHARE).orElse(false);
    }

    public static boolean canUse(ServerPlayer p) { return aim(p) != null; }

    /** The flick leaves the hand; it lands {@link KineticGeometry#flickTravel} ticks later. */
    static boolean cast(ServerPlayer p, int tier) {
        LivingEntity target = aim(p);
        if (target == null) return false;
        boolean head = head(p, target);
        Vec3 hand = TelekinesisService.hand(p);
        Vec3 struck = target.position().add(0, target.getBbHeight() * (head ? .86 : .55), 0);
        int travel = flickTravel(hand.distanceTo(struck));
        float damage = (FLICK_DAMAGE + tier) * (head ? FLICK_HEAD : 1);
        PENDING.add(new Pending(p, target, head, damage, p.getLookAngle(), travel));
        // The hand whips out along the aim as the force leaves it; the far hand flicks as the ripple arrives.
        ArmPosePayload.show(p, ArmPose.KINETIC_FLING, travel + 8);
        TelekinesisService.show(p.serverLevel(), Piece.KINETIC_FLICK, hand, struck, travel + (head ? 10 : 0), target, p.getId());
        TelekinesisService.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .55F, 1.7F);
        return true;
    }

    /** Each flick on its way counts down one tick per server tick and lands on its arrival tick. */
    static void tick() {
        for (Pending f : List.copyOf(PENDING)) {
            if (--f.wait > 0) continue;
            PENDING.remove(f);
            land(f);
        }
    }

    private static void land(Pending f) {
        ServerPlayer p = f.owner;
        LivingEntity target = f.target;
        if (!TelekinesisSkillService.eligible(p) || p.serverLevel() != f.level || !target.isAlive() || target.level() != f.level
                || !TelekinesisService.hostile(p, target)) return;
        target.invulnerableTime = 0;
        target.hurt(p.damageSources().playerAttack(p), f.damage);
        if (!Signatures.boss(target)) {
            Vec3 push = f.direction.multiply(1, 0, 1);
            push = push.lengthSqr() < 1e-4 ? Vec3.ZERO : push.normalize().scale(FLICK_PUSH);
            TelekinesisService.setVelocity(target, push.add(0, .35, 0));
            // Bowling: a flicked body is thrown too, and hurts what it runs into.
            if (TelekinesisSkillService.has(p, "1_0")) TelekinesisService.thrown(p, target, f.damage, 24);
        }
        if (f.head) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FLICK_DAZE, 2, false, true));
        Vec3 at = target.position().add(0, target.getBbHeight() * (f.head ? .86 : .55), 0);
        TelekinesisService.soundAt(f.level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, f.head ? 1.75F : 1.4F);
        if (f.head) TelekinesisService.soundAt(f.level, at, SoundEvents.PLAYER_ATTACK_CRIT, .9F, 1.3F);
    }

    /** Whether a flick of this player's is still on its way (the admin status). */
    public static boolean pending(ServerPlayer p) {
        for (Pending f : PENDING) if (f.owner == p) return true;
        return false;
    }

    public static void forget(ServerPlayer p) { PENDING.removeIf(f -> f.owner == p); }

    static void clear() { PENDING.clear(); }
}
