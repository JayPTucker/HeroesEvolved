package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * No Holding Back (Adaptation, December 2026): Claire stops holding back. One haymaker at the foe in front of her,
 * everything in it, {@link #damage} and thrown back (a boss stands its ground), and her arm shatters on it. The arm goes
 * the way a severed one does ({@link BodyService#shatter}: a stump, then bone, muscle and skin) but comes back on a fixed
 * clock, {@link #STUMP} + {@link #GROW} ticks, and spends no Regrowth; until then that hand can't swing or hold.
 *
 * <p>The blow is her own punch ({@code playerAttack}, its direct entity her), on purpose: it is one. It obeys PvP, is
 * Reckless while she is Indestructible (or just mended with Reckless Abandon), and is the "next melee hit" Play Dead's
 * ambush waits for. It lands on the press, as her fighting style's blows do (the haymaker arrives in
 * {@link RegenMotion#ARRIVED} ticks), so it has no held state.
 */
public final class NoHoldingBack {
    public static final String NODE = "regeneration_no_holding_back";
    /** How far the punch reaches, from her eyes. */
    public static final double REACH = 4;
    /** Her arm: a stump this many ticks, then it grows back over this many (two seconds in all). */
    public static final int STUMP = 10, GROW = 30;
    /** How hard the foe is thrown: along the ground, and up. */
    public static final double THROW = 1.5, LIFT = .45;

    private NoHoldingBack() {}

    /** The blow: 8 + tier. */
    public static float damage(int tier) { return 8 + tier; }

    /** The foe the punch would land on now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInRange(p, REACH, ClipContext.Fluid.NONE, t -> ExpansionSkills.hostile(p, t));
    }

    /** It needs the arm to throw and someone to throw it at; says why not, so a refused press costs nothing. */
    public static boolean canUse(ServerPlayer p) {
        if (BodyService.isDowned(p) || RegenSkills.feigning(p)) return false;
        if (BodyService.missing(p, BodyService.arm(p, InteractionHand.MAIN_HAND))) {
            p.displayClientMessage(Component.literal("Your arm hasn't grown back yet."), true);
            return false;
        }
        if (aim(p) == null) {
            p.displayClientMessage(Component.literal("There's no one in reach to hit."), true);
            return false;
        }
        return true;
    }

    /** Where her punching hand is: the fighting style's main fist. */
    public static Vec3 fist(ServerPlayer p) { return StyleHits.hand(p, 1, true); }

    static boolean strike(ServerPlayer p, int tier) {
        LivingEntity t = aim(p);
        if (t == null || BodyService.missing(p, BodyService.arm(p, InteractionHand.MAIN_HAND))) return false;
        ServerLevel level = p.serverLevel();
        Vec3 fist = fist(p), centre = t.getBoundingBox().getCenter();
        Vec3 drive = centre.subtract(p.getEyePosition());
        drive = drive.lengthSqr() < 1e-4 ? p.getLookAngle() : drive.normalize();
        Vec3 face = centre.subtract(drive.scale(t.getBbWidth() * .5));
        // Turned away with the fist behind her, then everything through it.
        ArmPosePayload.show(p, ArmPose.REGEN_HAYMAKER, 10);
        SetPiecePayload.sendSeeded(level, Piece.REGEN_SHATTER, fist, face, t.getBbHeight(), t, 0, p.getId());
        Signatures.hit(t, p.damageSources().playerAttack(p), damage(tier));
        Vec3 away = t.position().subtract(p.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? drive.multiply(1, 0, 1) : away.normalize();
        if (t.isAlive()) Signatures.fling(t, away.scale(THROW).add(0, LIFT, 0));
        // Her arm pays for it.
        BodyService.shatter(p, BodyService.arm(p, InteractionHand.MAIN_HAND), STUMP, GROW);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2F, .6F);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, .9F, .8F);
        CameraShakePayload.sendAround(level, face, 12, .45F, 8);
        return true;
    }
}
