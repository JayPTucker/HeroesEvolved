package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SnapBodyPayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Blindfold (Veil, December 2026): you bend the light round the eyes of the foe you aim at, up to
 * {@link ForceGeometry#BLIND_RANGE} blocks away. For {@link ForceGeometry#BLIND_TICKS} ticks it can't see you or your
 * friends: a creature loses its target and can't take one of you ({@code InvisibilityService.target} and
 * {@code visibility} ask {@link #cannotSee}), and a player is blinded. A boss is blinded only for
 * {@link ForceGeometry#BLIND_BOSS_TICKS}. The free second press steps you into its blind spot: behind its back, facing it.
 *
 * <p>It is light, not a blow, so it never gives a faded caster away. One blindfold a caster; it keeps its
 * {@code ServerPlayer} and ticks on {@code ForceFieldService}'s tick, so a game-test player's runs too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Blindfold {
    private static final class Blind {
        final ServerPlayer owner; final LivingEntity target; final long until; boolean stepped;
        Blind(ServerPlayer owner, LivingEntity target, long until) { this.owner = owner; this.target = target; this.until = until; }
    }
    private static final Map<UUID, Blind> BLINDS = new HashMap<>();

    private Blindfold() {}

    /** The foe the band would reach now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, ForceGeometry.BLIND_RANGE, e -> ForceFieldService.foe(p, e));
    }

    public static boolean canUse(ServerPlayer p) { return PowerRules.canAct(p) && aim(p) != null; }

    static boolean cast(ServerPlayer p) {
        if (!PowerRules.canAct(p)) return false;
        LivingEntity t = aim(p);
        if (t == null) return false;
        ServerLevel level = p.serverLevel();
        boolean boss = Signatures.boss(t);
        long now = now(p);
        Blind blind = new Blind(p, t, now + (boss ? ForceGeometry.BLIND_BOSS_TICKS : ForceGeometry.BLIND_TICKS));
        BLINDS.put(p.getUUID(), blind);
        lose(blind);
        if (t instanceof ServerPlayer other && !boss)
            other.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ForceGeometry.BLIND_TICKS, 0, false, false, true));
        // Two fingers drawn across the eyes: the light bent round them flies from the hand and wraps them.
        ArmPosePayload.show(p, ArmPose.OPTICAL_SPLIT, 14);
        SetPiecePayload.send(level, Piece.FORCE_BLINDFOLD, ForceFieldService.hand(p), t.getEyePosition(), 1, t);
        level.playSound(null, t.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, SoundSource.PLAYERS, .8F, 1.3F);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .6F, 1.6F);
        return true;
    }

    /**
     * The free second press: you step into its blind spot, behind its back and facing it. False once there is no
     * blindfold to step behind (it ended, or you already stepped), so the key casts a new one.
     */
    public static boolean step(ServerPlayer p) {
        Blind b = BLINDS.get(p.getUUID());
        if (b == null || b.stepped || now(p) >= b.until || !b.target.isAlive() || b.target.level() != p.level()) return false;
        if (!PowerRules.canAct(p) || p.isPassenger()) return false;
        LivingEntity t = b.target;
        ServerLevel level = p.serverLevel();
        if (t.distanceTo(p) > com.jayptucker.heroesevolved.ability.AbilityRanges.ranged(ForceGeometry.BLIND_RANGE) + 6 || !p.hasLineOfSight(t)) {
            PowerFeedback.explain(p, Component.literal("You've lost sight of it."));
            return true;
        }
        Vec3 spot = spot(p, t);
        if (spot == null) {
            PowerFeedback.explain(p, Component.literal("There's no room behind it."));
            return true;
        }
        Vec3 from = p.position();
        Vec3 face = t.getEyePosition().subtract(spot.add(0, p.getEyeHeight(), 0));
        float yaw = (float) (Mth.atan2(face.z, face.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(face.y, face.horizontalDistance()) * Mth.RAD_TO_DEG);
        p.teleportTo(level, spot.x, spot.y, spot.z, yaw, pitch);
        p.setYHeadRot(yaw);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        SnapBodyPayload.send(p);
        b.stepped = true;
        // Drawn in small, gone edge-on into a pane of light, and out of a second one behind it.
        ArmPosePayload.show(p, ArmPose.OPTICAL_VEIL, 10);
        SetPiecePayload.send(level, Piece.FORCE_BLIND_STEP, from, spot, 1, p);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, .6F, 1.5F);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .8F, 1.8F);
        return true;
    }

    /** Behind its back, or round either side of it, where you fit, stand on something and it could see you. */
    private static Vec3 spot(ServerPlayer p, LivingEntity t) {
        ServerLevel level = p.serverLevel();
        for (double turn : new double[] {0, .6, -.6, 1.2, -1.2, 1.8, -1.8})
            for (int dy : new int[] {0, 1, -1}) {
                Vec3 at = ForceGeometry.blindSpot(t, p.getBbWidth(), turn).add(0, dy, 0);
                BlockPos block = BlockPos.containing(at);
                if (!level.hasChunkAt(block) || !level.getWorldBorder().isWithinBounds(block)) continue;
                if (!level.noCollision(p, p.getBoundingBox().move(at.subtract(p.position())))) continue;
                if (!floored(level, at) || !Signatures.clear(level, t.getEyePosition(), at.add(0, p.getEyeHeight(), 0))) continue;
                return at;
            }
        return null;
    }

    /** Something to stand on within three blocks below, so the step never drops you off a ledge. */
    private static boolean floored(ServerLevel level, Vec3 at) {
        for (int d = 1; d <= 3; d++) {
            BlockPos below = BlockPos.containing(at.x, at.y - d + .5, at.z);
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return true;
        }
        return false;
    }

    /**
     * Whether {@code looker} is blindfolded against {@code seen}: the caster of its blindfold, or one of the caster's
     * friends. The one question {@code InvisibilityService}'s target and visibility hooks ask.
     */
    public static boolean cannotSee(LivingEntity looker, LivingEntity seen) {
        if (BLINDS.isEmpty() || looker == null || seen == null) return false;
        for (Blind b : BLINDS.values())
            if (b.target == looker && looker.level().getGameTime() < b.until
                    && (seen == b.owner || ForceFieldService.friend(b.owner, seen))) return true;
        return false;
    }

    /** Whether a blindfold is on this creature (tests, the HUD). */
    public static boolean blinded(LivingEntity t) {
        for (Blind b : BLINDS.values()) if (b.target == t) return true;
        return false;
    }

    /** Whether this caster's blindfold still waits for the step behind (tests). */
    public static boolean waiting(ServerPlayer p) { Blind b = BLINDS.get(p.getUUID()); return b != null && !b.stepped; }

    /** A blind creature drops the caster or a friend as its target, and stops walking at them. */
    private static void lose(Blind b) {
        if (!(b.target instanceof Mob mob)) return;
        LivingEntity chased = mob.getTarget();
        if (chased != null && (chased == b.owner || ForceFieldService.friend(b.owner, chased))) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
        if (mob.getLastHurtByMob() instanceof LivingEntity hurt && (hurt == b.owner || ForceFieldService.friend(b.owner, hurt)))
            mob.setLastHurtByMob(null);
        var brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) instanceof LivingEntity remembered
                && (remembered == b.owner || ForceFieldService.friend(b.owner, remembered)))
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }

    static void tick(long time) {
        if (BLINDS.isEmpty()) return;
        for (Blind b : List.copyOf(BLINDS.values())) {
            ServerPlayer p = b.owner;
            if (time >= b.until || p.isRemoved() || !b.target.isAlive() || b.target.isRemoved() || b.target.level() != p.level()) {
                BLINDS.remove(p.getUUID(), b);
                continue;
            }
            lose(b);
            if ((b.until - time) % ForceGeometry.BLIND_RESEND == 0)
                SetPiecePayload.send(p.serverLevel(), Piece.FORCE_BLINDFOLD, b.target.getEyePosition(), b.target.getEyePosition(), .5F, b.target);
        }
    }

    public static void forget(ServerPlayer p) {
        BLINDS.remove(p.getUUID());
        BLINDS.values().removeIf(b -> b.target == p);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { BLINDS.clear(); }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
}
