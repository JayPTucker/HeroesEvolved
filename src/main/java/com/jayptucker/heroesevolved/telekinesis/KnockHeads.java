package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;

/**
 * Knock Heads (Collision, December 2026, in the slot Five at Once left when it became Juggle's Rank III reward): two far
 * hands take the foe you aim at (up to 20 blocks) and the foe nearest it (within {@link KineticGeometry#KNOCK_PARTNER}
 * blocks, nothing solid between them) and dash them into each other: {@link KineticGeometry#KNOCK_DAMAGE} + tier to each,
 * and both reel for two seconds. A boss is never moved: it is the anvil the other is dashed against.
 *
 * <p>One schedule for the server and the drawing ({@code KineticArt.knock}): the hands reach the bodies in
 * {@link KineticGeometry#KNOCK_REACH} ticks, drive them along {@link KineticGeometry#knockDrive} and the clash lands on
 * {@link KineticGeometry#KNOCK_HIT}, where the last step sets each body down at its end of the meeting (swept, so a wall
 * between them saves them). The bodies are held ({@link #holds}) from the cast to the hit.
 */
public final class KnockHeads {
    private static final class Pair {
        final ServerPlayer owner; final ServerLevel level; final LivingEntity a, b; final Vec3 endA, endB, contact, axis;
        final int tier; Vec3 fromA, fromB; int age;
        Pair(ServerPlayer owner, LivingEntity a, LivingEntity b, Vec3 endA, Vec3 endB, Vec3 contact, Vec3 axis, int tier) {
            this.owner = owner; this.level = owner.serverLevel(); this.a = a; this.b = b; this.endA = endA; this.endB = endB;
            this.contact = contact; this.axis = axis; this.tier = tier; this.fromA = a.position(); this.fromB = b.position();
        }
    }
    private static final Map<UUID, Pair> PAIRS = new HashMap<>();

    private KnockHeads() {}

    /** The foe the first hand would take, or null. */
    public static LivingEntity first(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, KNOCK_BASE_RANGE, t -> TelekinesisService.hostile(p, t) && !TelekinesisService.isHeld(t));
    }

    /** The foe nearest {@code first} that the second hand would take (never a second boss), or null. */
    public static LivingEntity partner(ServerPlayer p, LivingEntity first) {
        boolean boss = Signatures.boss(first);
        return TelekinesisSkillService.enemies(p, first.getBoundingBox().getCenter(), KNOCK_PARTNER).stream()
                .filter(t -> t != first && !TelekinesisService.isHeld(t) && !(boss && Signatures.boss(t))).findFirst().orElse(null);
    }

    public static boolean canUse(ServerPlayer p) {
        if (PAIRS.containsKey(p.getUUID())) return false;
        LivingEntity a = first(p);
        return a != null && partner(p, a) != null;
    }

    static boolean start(ServerPlayer p, int tier) {
        LivingEntity a = first(p);
        LivingEntity b = a == null ? null : partner(p, a);
        if (b == null) return false;
        Vec3 pa = a.position(), pb = b.position();
        Vec3 axis = pb.subtract(pa);
        axis = axis.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : axis.normalize();
        double halfA = a.getBbWidth() * .5 + .03, halfB = b.getBbWidth() * .5 + .03;
        Vec3 endA, endB;
        if (Signatures.boss(a)) { endA = pa; endB = pa.add(axis.scale(halfA + halfB)); }
        else if (Signatures.boss(b)) { endB = pb; endA = pb.subtract(axis.scale(halfA + halfB)); }
        else {
            Vec3 middle = pa.lerp(pb, .5);
            endA = middle.subtract(axis.scale(halfA));
            endB = middle.add(axis.scale(halfB));
        }
        // Heads first: they meet a little below the shorter one's crown.
        double y = (endA.y + a.getBbHeight() * .82 + endB.y + b.getBbHeight() * .82) * .5;
        Vec3 contact = new Vec3(endA.x + axis.x * halfA, y, endA.z + axis.z * halfA);
        Pair pair = new Pair(p, a, b, endA, endB, contact, axis, tier);
        PAIRS.put(p.getUUID(), pair);
        // Both hands go out wide, one to each; they close on the reach and are drawn together on the drive.
        ArmPosePayload.show(p, ArmPose.KINETIC_CATCH, KNOCK_REACH + 1);
        Vec3 hand = TelekinesisService.hand(p);
        TelekinesisService.show(p.serverLevel(), Piece.KINETIC_KNOCK, hand, contact, Signatures.boss(a) ? 2 : 1, a, p.getId());
        TelekinesisService.show(p.serverLevel(), Piece.KINETIC_KNOCK, hand, contact, Signatures.boss(b) ? 2 : 1, b, p.getId());
        TelekinesisService.sound(p, SoundEvents.BREEZE_CHARGE, .7F, 1.1F);
        return true;
    }

    static void tick() {
        for (var entry : List.copyOf(PAIRS.entrySet())) {
            Pair pair = entry.getValue();
            if (PAIRS.get(entry.getKey()) != pair) continue;
            if (!valid(pair)) { PAIRS.remove(entry.getKey(), pair); continue; }
            pair.age++;
            if (pair.age < KNOCK_REACH) continue;
            if (pair.age == KNOCK_REACH) {
                // The hands have closed: from here the bodies are driven, from wherever they stand now.
                pair.fromA = pair.a.position();
                pair.fromB = pair.b.position();
                ArmPosePayload.show(pair.owner, ArmPose.KINETIC_CLENCH, KNOCK_DRIVE + 6);
            }
            if (pair.age < KNOCK_HIT) {
                double k = knockDrive(pair.age);
                drive(pair.a, pair.fromA.lerp(pair.endA, k));
                drive(pair.b, pair.fromB.lerp(pair.endB, k));
                continue;
            }
            PAIRS.remove(entry.getKey(), pair);
            clash(pair);
        }
    }

    private static boolean valid(Pair pair) {
        return TelekinesisSkillService.eligible(pair.owner) && pair.owner.serverLevel() == pair.level
                && alive(pair, pair.a) && alive(pair, pair.b);
    }

    private static boolean alive(Pair pair, LivingEntity body) {
        return body.isAlive() && body.level() == pair.level && TelekinesisService.hostile(pair.owner, body);
    }

    private static void drive(LivingEntity body, Vec3 want) {
        if (Signatures.boss(body)) return;
        TelekinesisService.setVelocity(body, TelekinesisService.safeVelocity(body, want.subtract(body.position())));
        body.resetFallDistance();
    }

    /** The last step sets each body down at its end of the meeting; if a wall kept them apart, nothing lands. */
    private static void clash(Pair pair) {
        ServerPlayer p = pair.owner;
        Vec3 atA = settle(pair.a, pair.endA), atB = settle(pair.b, pair.endB);
        double gap = (pair.a.getBbWidth() + pair.b.getBbWidth()) * .5;
        if (Math.hypot(atA.x - atB.x, atA.z - atB.z) > gap + .75 || Math.abs(atA.y - atB.y) > 1.5) {
            TelekinesisService.setVelocity(pair.a, Vec3.ZERO);
            TelekinesisService.setVelocity(pair.b, Vec3.ZERO);
            return;
        }
        float damage = KNOCK_DAMAGE + pair.tier;
        strike(p, pair.a, pair.axis.reverse(), damage);
        strike(p, pair.b, pair.axis, damage);
        TelekinesisService.show(pair.level, Piece.KINETIC_IMPACT, pair.contact, pair.contact.add(pair.axis), 2.2F, null, -1);
        CameraShakePayload.sendAround(pair.level, pair.contact, 14, .45F, 6);
        TelekinesisService.soundAt(pair.level, pair.contact, SoundEvents.ANVIL_LAND, .8F, 1.25F);
        TelekinesisService.soundAt(pair.level, pair.contact, SoundEvents.PLAYER_ATTACK_CRIT, 1, .7F);
    }

    private static Vec3 settle(LivingEntity body, Vec3 end) {
        if (Signatures.boss(body)) return body.position();
        Vec3 reached = SpeedService.swept(body, end.subtract(body.position()));
        TelekinesisService.teleport(body, reached);
        body.resetFallDistance();
        return body.position();
    }

    private static void strike(ServerPlayer p, LivingEntity body, Vec3 away, float damage) {
        body.invulnerableTime = 0;
        body.hurt(p.damageSources().playerAttack(p), damage);
        body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, KNOCK_DAZE, 2, false, true));
        body.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, KNOCK_DAZE, 1, false, true));
        if (Signatures.boss(body)) return;
        TelekinesisService.setVelocity(body, new Vec3(away.x, 0, away.z).scale(.55).add(0, .3, 0));
        // Bowling: the two bounce apart as thrown bodies, and hurt what they run into.
        if (TelekinesisSkillService.has(p, "1_0")) TelekinesisService.thrown(p, body, damage, 20);
    }

    /** Is this body in the two hands right now? */
    public static boolean holds(Entity entity) {
        for (Pair pair : PAIRS.values()) if (pair.a == entity || pair.b == entity) return true;
        return false;
    }

    /** Whether this player's hands are knocking two heads together (the admin status). */
    public static boolean running(ServerPlayer p) { return PAIRS.containsKey(p.getUUID()); }

    public static void forget(ServerPlayer p) { PAIRS.remove(p.getUUID()); }

    static void clear() { PAIRS.clear(); }
}
