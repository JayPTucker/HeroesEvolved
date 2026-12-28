package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.capture.Downed;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Hands;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Out;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.Vec3;

/** Second Life: nobody has to stay down, and that includes them. */
final class Lives {
    private static final ResourceLocation STILL = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "play_dead_speed");
    private static final Map<UUID, Long> FEIGNING = new HashMap<>(), AMBUSH = new HashMap<>();
    private Lives() {}

    static boolean canUse(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> target(p) != null || !RegenMoves.friends(p, p.position(), RegenGeometry.ROUND).isEmpty() || RegenMoves.refuse(p, "regen.heroesevolved.no_friend");
            case SNEAK -> !BodyService.missing(p, BodyService.Limb.LEFT_ARM) || RegenMoves.refuse(p, "regen.heroesevolved.no_arm");
            case DODGE -> RegenMoves.attacker(p, 6) != null || RegenMoves.refuse(p, "regen.heroesevolved.nobody");
            default -> true;
        };
    }
    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> playDead(p);
            case SPRINT -> skin(p);
            case SNEAK -> arm(p);
            case DODGE -> fooled(p);
            default -> Casts.start(new Push(p));
        }
        return true;
    }

    // ---- On the ground
    /** The friend they look at, down or not. */
    static LivingEntity target(ServerPlayer p) { return RegenMoves.aimFriend(p, RegenGeometry.LIFE_REACH); }
    static boolean down(LivingEntity t) { return t instanceof ServerPlayer f && (BodyService.isDowned(f) || Downed.downed(f)); }

    static final class Push extends Hands {
        final LivingEntity t;
        Push(ServerPlayer p) {
            super(p); t = target(p);
            RegenMoves.pose(p, ArmPose.REGEN_INJECT, 14);
            RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.4F, 1.2F);
        }
        @Override protected boolean tick() {
            if (age < Press.HOLD) return true;
            if (held(Move.LIFE) || t == null) {
                RegenMoves.show(p, Piece.REGEN_THUMP, p.position(), p.position(), RegenGeometry.ROUND, null);
                for (LivingEntity f : RegenMoves.friends(p, p.position(), RegenGeometry.ROUND)) if (down(f) || f.getHealth() < f.getMaxHealth() * .3F) {
                    if (down(f)) up(p, f);
                    f.setHealth(Math.max(f.getHealth(), f.getMaxHealth() * .5F));
                    thread(f);
                }
            } else if (t.isAlive()) {
                if (down(t)) up(p, t); else RegenerationService.ward(p, t);
                thread(t);
            }
            RegenMoves.pay(p, 4);
            return false;
        }
        private void thread(LivingEntity f) {
            RegenMoves.show(p, Piece.REGEN_STREAM, RegenMoves.hand(p), RegenMoves.middle(f), 6, f);
            RegenMoves.sound(p, f.position(), SoundEvents.WARDEN_HEARTBEAT, 1.5F, 1);
        }
    }
    /** On their feet, whatever put them down. With Still Warm they're made of it. */
    static void up(ServerPlayer p, LivingEntity t) {
        if (!(t instanceof ServerPlayer f)) return;
        Growth k = t.getLastDamageSource() == null ? null : Growth.of(t.getLastDamageSource());
        if (!BodyService.revive(f)) Downed.revive(f, p);
        f.setHealth(Math.max(f.getHealth(), f.getMaxHealth() * .5F));
        warm(p, f, k);
        MasteryService.awardRescue(p, 20);
    }
    static void warm(ServerPlayer p, LivingEntity t, Growth k) { if (RegenMoves.has(p, RegenSkills.STILL_WARM)) Gifts.lend(p, t, List.of(k == null ? Growth.BONE : k), RegenGeometry.LENT); }

    // ---- In the air
    /** They fall out of it, and lie where they land. */
    static void playDead(ServerPlayer p) {
        FEIGNING.put(p.getUUID(), Reserve.now(p) + RegenGeometry.FEIGN);
        p.setForcedPose(Pose.SLEEPING);
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(STILL, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        lost(p, 16);
        RegenMoves.sound(p, p.position(), SoundEvents.PLAYER_HURT, 1, .7F);
        BodyService.sync(p);
    }
    /** Everything after them stops being. */
    static void lost(ServerPlayer p, double radius) {
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(radius), m -> m.getTarget() == p)) forgets(mob);
    }
    private static void forgets(Mob mob) {
        mob.setTarget(null);
        if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        mob.getNavigation().stop();
    }
    static boolean feigning(ServerPlayer p) { return FEIGNING.containsKey(p.getUUID()); }
    static boolean ambushing(ServerPlayer p) { return AMBUSH.getOrDefault(p.getUUID(), -1000L) >= Reserve.now(p); }
    /** The blow that does it: twice what it was. */
    static boolean ambush(ServerPlayer p) { return AMBUSH.getOrDefault(p.getUUID(), -1000L) >= Reserve.now(p) && AMBUSH.remove(p.getUUID()) != null; }
    static boolean getUp(ServerPlayer p) {
        if (FEIGNING.remove(p.getUUID()) == null) return false;
        stand(p);
        AMBUSH.put(p.getUUID(), Reserve.now(p) + RegenGeometry.AMBUSH);
        RegenMoves.pose(p, ArmPose.REGEN_RISE, 12);
        RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1, 1.4F);
        return true;
    }
    private static void stand(ServerPlayer p) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(STILL);
        if (!BodyService.isDowned(p)) p.setForcedPose(null);
        BodyService.sync(p);
    }
    static void tick(ServerPlayer p, long now) {
        Long until = FEIGNING.get(p.getUUID());
        if (until == null) return;
        if (now >= until || !p.isAlive() || BodyService.isDowned(p)) { getUp(p); return; }
        if (now % 10 == 0) p.heal(1);
    }

    // ---- Sprinting
    /** Right out of it. It goes on standing there, with whoever was after them after it. */
    static void skin(ServerPlayer p) {
        Casts.stop(p, Husk.class);
        ShapeDecoy husk = ModEntities.SHAPE_DECOY.get().create(p.serverLevel());
        if (husk == null) return;
        Casts.start(new Husk(p, husk));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, RegenGeometry.FAST, 1, false, false));
        com.jayptucker.heroesevolved.combat.StyleMotion.dash(p, RegenMoves.forward(p).scale(1.1), .12, 4, 7, false, false);
        RegenMoves.pay(p, 2);
        RegenMoves.pose(p, ArmPose.REGEN_LOOSE, 14);
        RegenMoves.sound(p, p.position(), SoundEvents.SLIME_BLOCK_BREAK, 1.2F, .6F);
        RegenMoves.sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.2F, .5F);
    }
    static final class Husk extends Out {
        final ShapeDecoy body; final List<Growth> of; float left; boolean broken;
        Husk(ServerPlayer p, ShapeDecoy body) {
            super(p); this.body = body;
            // Empty Suit: what was on them is on it.
            of = RegenMoves.has(p, RegenSkills.EMPTY_SUIT) ? Growths.GROWTHS.kinds(p) : List.of();
            left = 6 + 2 * RegenMoves.tier(p);
            body.setupSelf(p, (source, amount) -> {
                if (broken || source.getEntity() == p || source.getEntity() == null) return false;
                left -= amount;
                level.playSound(null, body.blockPosition(), SoundEvents.PLAYER_HURT, net.minecraft.sounds.SoundSource.PLAYERS, .8F, .6F);
                body.hurtTime = body.hurtDuration = 10;
                if (left <= 0) broken = true;
                return true;
            });
            body.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
            body.face(p.getYRot());
            level.addFreshEntity(body);
            RegenMoves.show(p, Piece.REGEN_HUSK, body.position(), body.position().add(0, body.getBbHeight(), 0), RegenGeometry.HUSK / 20F, body, Mends.seed(of));
            for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p)) mob.setTarget(body);
        }
        @Override protected boolean tick() { return !broken && !body.isRemoved() && age < RegenGeometry.HUSK; }
        @Override protected void end() {
            if (body.isRemoved()) return;
            Vec3 at = body.position();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, body.getBoundingBox().inflate(24), m -> m.getTarget() == body)) mob.setTarget(null);
            body.discard();
            RegenMoves.show(p, Piece.REGEN_BURST, at, at.add(0, 1, 0), broken && !of.isEmpty() ? 4 : 1.2, null, Mends.seed(of));
            RegenMoves.sound(p, at, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.4F, .5F);
            if (!broken || of.isEmpty() || !p.isAlive()) return;
            for (LivingEntity t : RegenMoves.foes(p, at.add(0, 1, 0), 4)) RegenMoves.blow(p, t, of, RegenMoves.power(p), RegenMoves.away(at, t.position(), new Vec3(1, 0, 0)));
            RegenMoves.sound(p, at, SoundEvents.BONE_BLOCK_BREAK, 1.6F, .6F);
        }
    }

    // ---- Sneaking
    /** The left one, on the ground, and it holds on. */
    static void arm(ServerPlayer p) {
        LivingEntity t = RegenMoves.foes(p, p.position(), RegenGeometry.ANKLE + 1).stream().min(java.util.Comparator.comparingDouble(f -> f.distanceToSqr(p))).orElse(null);
        BodyService.shatter(p, BodyService.Limb.LEFT_ARM, RegenGeometry.LEFT_ARM - 24, 24);
        RegenMoves.pose(p, ArmPose.REGEN_LEAVE, 14);
        Vec3 at = t != null ? t.position() : p.position().add(RegenMoves.forward(p).scale(1.2));
        Casts.start(new Left(p, at, t));
    }
    static final class Left extends Out {
        final Vec3 at; LivingEntity t;
        Left(ServerPlayer p, Vec3 at, LivingEntity t) {
            super(p); this.at = at;
            RegenMoves.show(p, Piece.REGEN_LIMB, at, at.add(RegenMoves.forward(p)), RegenGeometry.LEFT_ARM / 20F, null);
            if (t != null) grab(t);
        }
        private void grab(LivingEntity t) {
            this.t = t;
            Captives.hold(p, t, Captives.How.ROOTED, RegenGeometry.LEFT_ARM - age);
            StyleHits.hurt(p, t, 2);
            RegenMoves.sound(p, at, SoundEvents.BONE_BLOCK_PLACE, 1, .6F);
        }
        @Override protected boolean tick() {
            if (t == null) level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(1.2, 1, 1.2), f -> RegenMoves.foe(p, f)).stream().findFirst().ifPresent(this::grab);
            return age < RegenGeometry.LEFT_ARM && (t == null || t.isAlive());
        }
        @Override protected void end() { if (t != null && t.isAlive()) Captives.free(t, p); }
    }

    // ---- After a Brace
    /** That did it, as far as they can tell. */
    static void fooled(ServerPlayer p) {
        LivingEntity t = RegenMoves.attacker(p, 6);
        RegenMoves.pose(p, ArmPose.REGEN_DROP, RegenGeometry.TURNED / 2);
        RegenMoves.sound(p, p.position(), SoundEvents.PLAYER_DEATH, 1, 1);
        lost(p, 16);
        if (t != null) {
            if (t instanceof Mob mob) forgets(mob);
            Captives.hold(p, t, Captives.How.BLIND, RegenGeometry.TURNED);
            if (!(t instanceof ServerPlayer)) { float yaw = (float) Math.toDegrees(Math.atan2(-(t.getX() - p.getX()), t.getZ() - p.getZ())); t.setYRot(yaw); t.setYBodyRot(yaw); t.setYHeadRot(yaw); }
        }
        AMBUSH.put(p.getUUID(), Reserve.now(p) + RegenGeometry.AMBUSH);
        RegenMoves.say(p, "regen.heroesevolved.fooled");
    }

    static void forget(ServerPlayer p) {
        AMBUSH.remove(p.getUUID());
        if (FEIGNING.remove(p.getUUID()) != null) stand(p);
    }
    static void clear() { FEIGNING.clear(); AMBUSH.clear(); }
}
