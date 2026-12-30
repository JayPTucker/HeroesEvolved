package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Feral Hand (Beast, December 2026; it took Apex's place, now Morph's Rank III reward): the hand becomes a beast's for
 * three strikes on the enemy you aim at, within {@link ShapeshiftGeometry#FERAL_REACH}. The cast rakes it with claws; a
 * free second press within {@link ShapeshiftGeometry#FERAL_WINDOW} ticks gores it with a horn that throws it back; a third
 * bites with a jaw that holds it for {@link ShapeshiftGeometry#FERAL_HOLD} ticks. A boss is struck but never thrown or
 * held ({@link Signatures#boss}).
 *
 * <p>Each strike is the shapeshifter's own blow, as Instinct's are ({@code mobAttack}, the player the attacker), so it
 * obeys PvP; {@link Signatures#hit} clears the foe's hurt time so a quick second press still lands.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FeralHand {
    /** The three strikes, in order: what the drawing's told (a claw, a horn, a jaw). */
    public static final int CLAW = 0, HORN = 1, JAW = 2;

    private static final class Run {
        LivingEntity target; int strikes; long until;
        Run(LivingEntity target, long until) { this.target = target; this.until = until; }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private FeralHand() {}

    /** The enemy the hand would reach now, or null. */
    static @Nullable LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, ShapeshiftGeometry.FERAL_REACH, e -> ShapeshiftInstinct.hostile(p, e) && !(e instanceof ShapeDecoy));
    }

    /** The claw: the first strike, on the enemy you aim at. */
    static boolean start(ServerPlayer p, int tier) {
        LivingEntity target = aim(p);
        if (target == null) { ShapeshiftService.say(p, "feral_none"); return false; }
        Run run = new Run(target, now(p) + ShapeshiftGeometry.FERAL_WINDOW);
        RUNS.put(p.getUUID(), run);
        // A beast's hand on a person (or a creature) is a power anyone of your kind can see.
        ShapeshiftSuspicion.power(p);
        strike(p, run, tier);
        return true;
    }

    /** The next strike (a free press): false once the run is over, so the key casts a new Feral Hand. */
    static boolean next(ServerPlayer p, int tier) {
        Run run = RUNS.get(p.getUUID());
        if (run == null) return false;
        if (now(p) > run.until || run.strikes >= ShapeshiftGeometry.FERAL_STRIKES) { RUNS.remove(p.getUUID()); return false; }
        // The first foe gone or out of reach: the hand finds whoever you aim at now.
        double reach = ShapeshiftGeometry.FERAL_REACH + run.target.getBbWidth() * .5 + 1;
        if (!run.target.isAlive() || run.target.level() != p.level() || run.target.distanceToSqr(p) > reach * reach) {
            LivingEntity other = aim(p);
            if (other == null) { RUNS.remove(p.getUUID()); ShapeshiftService.say(p, "feral_none"); return true; }
            run.target = other;
        }
        strike(p, run, tier);
        return true;
    }

    private static void strike(ServerPlayer p, Run run, int tier) {
        ServerLevel level = p.serverLevel();
        LivingEntity t = run.target;
        int strike = run.strikes++;
        run.until = now(p) + ShapeshiftGeometry.FERAL_WINDOW;
        Vec3 shoulder = ShapeshiftGeometry.shoulder(p, 1);
        Vec3 middle = t.position().add(0, t.getBbHeight() * .6, 0);
        Vec3 at = t.getBoundingBox().clip(shoulder, middle).orElse(middle);
        // The body before the effect: the paw across, the horn up from low down, the palm open and shutting.
        ArmPosePayload.show(p, strike == CLAW ? ArmPose.SHIFT_PAW : strike == HORN ? ArmPose.SHIFT_RAKE : ArmPose.SHIFT_TOUCH, strike == HORN ? 12 : 10);
        PartKind kind = strike == CLAW ? PartKind.CLAW : strike == HORN ? PartKind.HORNS : PartKind.JAWS;
        ShapeshiftForm of = Bestiary.of(p, kind);
        Parts.PARTS.flash(p, PartKind.Slot.ARM, of != null && strike == CLAW ? of : Bestiary.chosen(p, PartKind.Slot.ARM), PartKind.CLAW, 16);
        ShapeMoves.show(p, Piece.SHIFT_REACH, shoulder, at, 9, p, kind.ordinal());
        ShapeMoves.show(p, Piece.SHIFT_BLOW, at, at.add(ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p))), .8 + .1 * strike, null, kind.ordinal());
        Signatures.hit(t, p.damageSources().mobAttack(p), ShapeshiftGeometry.feralDamage(tier));
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, p.getYRot()) : look.normalize();
        boolean boss = Signatures.boss(t);
        switch (strike) {
            case CLAW -> {
                level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .9F, 1.3F);
                level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, .8F, 1.7F);
            }
            case HORN -> {
                if (!boss) ShapeshiftInstinct.knock(t, look.scale(ShapeshiftGeometry.FERAL_THROW).add(0, .32, 0));
                level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.GOAT_RAM_IMPACT, SoundSource.PLAYERS, 1, .9F);
                level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, .8F, .8F);
            }
            default -> {
                if (!boss) {
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ShapeshiftGeometry.FERAL_HOLD, 6, false, false));
                    if (t instanceof Mob mob) mob.getNavigation().stop();
                    t.setDeltaMovement(0, Math.min(0, t.getDeltaMovement().y), 0);
                    t.hurtMarked = true;
                }
                level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, .9F, 1.1F);
                level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, .8F, .7F);
            }
        }
        if (run.strikes >= ShapeshiftGeometry.FERAL_STRIKES) RUNS.remove(p.getUUID());
    }

    /** Whether a run waits for its next press (tests and the HUD). */
    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    public static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { RUNS.clear(); }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
}
