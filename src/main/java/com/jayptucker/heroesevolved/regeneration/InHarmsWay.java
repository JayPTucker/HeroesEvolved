package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * In Harm's Way (Martyr, December 2026): Claire throws herself at a friend and lands between them and the nearest enemy.
 * For {@link #TICKS}, while she stays within {@link #REACH} of them, every blow meant for them is hers instead: it is
 * cancelled on them and she takes all of it as a wound of her own (magic, as Take the Wound and Blood Bond are), which
 * Scar Tissue pays for in Regrowth as it does every wound she takes for someone else.
 *
 * <p>A blow here is harm that someone or something dealt (a strike, a shot, a blast), not a fall, a fire or a poison.
 * The hook runs late ({@code LOW}), after a dodge, a stopped clock and a mob's own damage scale have had their say, so
 * she takes what would really have landed; a blow the friend's own hurt cooldown would have stopped stays theirs to
 * ignore. A redirected wound is never redirected again (two Claires covering each other).
 *
 * <p>The cover keeps its {@code ServerPlayer} and the friend's body and ticks on the server tick, so game-test players run
 * it too. {@code RegenArt} reads {@link #REACH} for the tether's leash.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class InHarmsWay {
    public static final String NODE = "regeneration_in_harms_way";
    /** How far the friend she aims at may be. */
    public static final double RANGE = 12;
    /** How close to them she must stay for their blows to be hers. */
    public static final double REACH = 4;
    /** How far in front of them she lands, toward the enemy. */
    public static final double STAND = 1.4;
    /** How long it lasts. */
    public static final int TICKS = 80;
    /** The lunge: at most this many blocks a tick, over at most this many ticks. */
    private static final double LUNGE_SPEED = 1.8;
    private static final int LUNGE_TICKS = 7;

    private record Cover(ServerPlayer her, LivingEntity friend, long start, long until) {}

    private static final Map<UUID, Cover> COVERS = new HashMap<>();
    /** Set while a redirected wound is being dealt, so it is never redirected again. */
    private static int taking;

    private InHarmsWay() {}

    /** The friend she would throw herself at now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, RANGE, t -> t != p && RegenerationService.bonded(p, t));
    }

    /** It needs a friend in her sight; says why not, so a refused press costs nothing. */
    public static boolean canUse(ServerPlayer p) {
        if (BodyService.isDowned(p) || RegenSkills.feigning(p)) return false;
        if (aim(p) == null) {
            p.displayClientMessage(Component.literal("Aim at a friend to cover."), true);
            return false;
        }
        return true;
    }

    /** Who she is covering, or null. */
    public static LivingEntity covering(ServerPlayer p) {
        Cover cover = COVERS.get(p.getUUID());
        return cover == null ? null : cover.friend;
    }

    /** Is {@code friend} covered by her now, and is she close enough to take their blows? */
    public static boolean shielded(ServerPlayer her, LivingEntity friend) {
        Cover cover = COVERS.get(her.getUUID());
        return cover != null && cover.friend == friend && close(cover);
    }

    /**
     * She is near enough, and can be hurt: down (untouchable) or in creative she would make the friend untouchable too,
     * so then their blows stay theirs.
     */
    private static boolean close(Cover c) {
        return c.her.isAlive() && !BodyService.isDowned(c.her) && !c.her.getAbilities().invulnerable
                && c.her.level() == c.friend.level() && c.her.distanceToSqr(c.friend) <= REACH * REACH;
    }

    static boolean cover(ServerPlayer p) {
        LivingEntity friend = aim(p);
        if (friend == null) return false;
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        // Between them and the nearest enemy, or, with none about, at their side nearest her.
        LivingEntity foe = nearestThreat(p, friend);
        Vec3 from = foe != null ? foe.position() : p.position();
        Vec3 toward = from.subtract(friend.position()).multiply(1, 0, 1);
        toward = toward.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(-1, 0, -1) : toward.normalize();
        Vec3 spot = friend.position().add(toward.scale(STAND));
        Vec3 path = spot.subtract(p.position()).multiply(1, 0, 1);
        double distance = path.length();
        Vec3 start = p.position();
        if (distance > .8) {
            int ticks = Math.min(LUNGE_TICKS, Math.max(2, (int) Math.ceil(distance / LUNGE_SPEED)));
            StyleMotion.dash(p, path.scale(1 / (double) ticks), .1, ticks, ticks + 2, false, false);
        }
        COVERS.put(p.getUUID(), new Cover(p, friend, now, now + TICKS));
        // Shoulder down, she goes; the drawing's leap runs from where she stood to where she lands.
        ArmPosePayload.show(p, ArmPose.REGEN_TACKLE, 12);
        SetPiecePayload.sendSeeded(level, Piece.REGEN_COVER, start.add(0, 1, 0), spot.add(0, 1, 0), (float) REACH, friend, 0, p.getId());
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.PLAYERS, .6F, 1.3F);
        level.playSound(null, friend.getX(), friend.getY(), friend.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.2F, 1.1F);
        return true;
    }

    /** The enemy nearest the friend within {@link #RANGE}: anything after them, or anything she would never bond with. */
    private static LivingEntity nearestThreat(ServerPlayer her, LivingEntity friend) {
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity x : friend.level().getEntitiesOfClass(LivingEntity.class, friend.getBoundingBox().inflate(RANGE),
                x -> x != her && x != friend && x.isAlive() && !x.isSpectator())) {
            boolean after = x instanceof Mob mob && mob.getTarget() == friend;
            if (!after && RegenerationService.bonded(her, x)) continue;
            double d = x.distanceToSqr(friend);
            if (d < nearest) { nearest = d; best = x; }
        }
        return best;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (COVERS.isEmpty()) return;
        for (Cover c : List.copyOf(COVERS.values())) {
            ServerPlayer her = c.her;
            long now = her.serverLevel().getGameTime();
            if (her.isRemoved() || !her.isAlive() || BodyService.isDowned(her) || c.friend.isRemoved() || !c.friend.isAlive()
                    || c.friend.level() != her.level() || now >= c.until) {
                COVERS.remove(her.getUUID());
                continue;
            }
            // The tether is re-drawn each second, bound to the friend (her id in the seed).
            long age = now - c.start;
            if (age > 0 && age % 20 == 0) {
                Vec3 at = c.friend.position().add(0, 1, 0);
                SetPiecePayload.sendSeeded(her.serverLevel(), Piece.REGEN_COVER, at, at, (float) REACH, c.friend, 0, her.getId());
            }
        }
    }

    /** A blow meant for a covered friend lands on her instead. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void incoming(LivingIncomingDamageEvent e) {
        if (COVERS.isEmpty() || taking > 0 || e.getAmount() <= 0) return;
        LivingEntity friend = e.getEntity();
        DamageSource source = e.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() == null && source.getDirectEntity() == null) return;
        // A blow the friend's hurt cooldown would stop is not one she needs to take.
        if (friend.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) return;
        for (Cover c : List.copyOf(COVERS.values())) {
            if (c.friend != friend || !close(c) || source.getEntity() == c.her) continue;
            e.setCanceled(true);
            take(c.her, friend, e.getAmount());
            return;
        }
    }

    private static void take(ServerPlayer her, LivingEntity friend, float amount) {
        taking++;
        try {
            her.invulnerableTime = 0;
            her.hurt(her.damageSources().magic(), amount);
        } finally {
            taking--;
        }
        RegenerationService.scar(her, amount);
        MasteryService.awardRescue(her, Math.min(4, Math.round(amount)));
        ArmPosePayload.show(her, ArmPose.REGEN_GUARD, 10);
        SetPiecePayload.sendSeeded(her.serverLevel(), Piece.REGEN_TAKEN, friend.getBoundingBox().getCenter(),
                her.position().add(0, her.getBbHeight() * .62, 0), Math.min(20, amount), her, 0, friend.getId());
    }

    public static void forget(ServerPlayer p) { COVERS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) { COVERS.clear(); taking = 0; }
}
