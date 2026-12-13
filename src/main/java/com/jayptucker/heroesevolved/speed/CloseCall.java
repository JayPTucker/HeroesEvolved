package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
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
 * Close Call (December 2026): the speedster keeps watch over the friend they look at, up to {@link #REACH} blocks away
 * (or over themselves, looking at no one), for {@link #TICKS} ticks. The first blow, shot or blast that would reach the
 * ward misses: the speedster is there first and pulls them {@link #STEP} blocks aside (the side away from the threat, or
 * back), and shoves a foe that swung from within {@link #SHOVE_REACH} blocks. It needs the speedster able to act, within
 * {@link #LEASH} blocks and with a clear line to the ward when the blow comes; until then the watch waits.
 *
 * <p>Harm with no one behind it (a fall, fire, drowning, poison) is not a blow and does not use the watch, nor does the
 * speedster's own. It runs at {@code LOW} priority, so a shield that already stopped the blow (a force field, stopped
 * time) does not spend it. The ring round the ward is {@code Piece.SPEED_WATCH}; the save is {@code Piece.SPEED_CLOSE_CALL}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CloseCall {
    public static final double REACH = 24, STEP = 2.5, LEASH = 40, SHOVE_REACH = 6;
    public static final int TICKS = 160;

    private record Watch(ServerPlayer owner, LivingEntity ward, long start, long until) {}

    private static final Map<UUID, Watch> WATCHES = new HashMap<>();

    private CloseCall() {}

    /** The friend you look at, or null (then you watch over yourself). */
    public static LivingEntity friend(ServerPlayer p) {
        return Targeting.livingEntityInRange(p, REACH, ClipContext.Fluid.NONE,
                t -> t != p && !(t instanceof ArmorStand) && ExpansionSkills.friendly(p, t));
    }

    public static boolean canUse(ServerPlayer p) { return true; }

    static boolean cast(ServerPlayer p) {
        LivingEntity friend = friend(p);
        LivingEntity ward = friend == null ? p : friend;
        ServerLevel level = p.serverLevel();
        long now = now(p);
        WATCHES.put(p.getUUID(), new Watch(p, ward, now, now + TICKS));
        // A gold ring settles round them; a friend's is reached by a lane from you.
        SetPiecePayload.sendSeeded(level, Piece.SPEED_WATCH, p.position(), ward.position(), ward.getBbHeight(), ward, 0, ward == p ? 1 : 0);
        ArmPosePayload.show(p, ArmPose.SPEED_GUARD, 16);
        level.playSound(null, ward.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .8F, 1.6F);
        return true;
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (WATCHES.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Map.Entry<UUID, Watch> e : List.copyOf(WATCHES.entrySet())) {
            Watch w = e.getValue();
            ServerPlayer owner = w.owner;
            if (now > w.until || !owner.isAlive() || owner.isRemoved() || !w.ward.isAlive() || w.ward.isRemoved()
                    || w.ward.level() != owner.level()) {
                WATCHES.remove(e.getKey(), w);
                continue;
            }
            // The ring is re-sent each second (each one replaces the last), so it lasts as long as the watch.
            long age = now - w.start;
            if (age > 0 && age % 20 == 0)
                SetPiecePayload.sendSeeded(owner.serverLevel(), Piece.SPEED_WATCH, owner.position(), w.ward.position(),
                        w.ward.getBbHeight(), w.ward, 0, 1 + (int) (age / 20));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (WATCHES.isEmpty()) return;
        LivingEntity ward = event.getEntity();
        if (!(ward.level() instanceof ServerLevel level)) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        if (attacker == null && direct == null && !source.is(DamageTypeTags.IS_EXPLOSION)) return;
        // A blow the hurt cooldown would turn away anyway does not spend the watch.
        if (ward.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) return;
        if (SpaceTimeService.holder(ward) != null) return;
        for (Map.Entry<UUID, Watch> e : List.copyOf(WATCHES.entrySet())) {
            Watch w = e.getValue();
            if (w.ward != ward || attacker == w.owner || direct == w.owner || !able(w)) continue;
            WATCHES.remove(e.getKey(), w);
            event.setCanceled(true);
            save(w, source, level);
            return;
        }
    }

    /** The speedster can get there: able to act, in this world, near enough and with a clear line. */
    private static boolean able(Watch w) {
        ServerPlayer owner = w.owner;
        if (!owner.isAlive() || owner.level() != w.ward.level() || !PowerRules.canAct(owner)
                || com.jayptucker.heroesevolved.dampener.Dampening.dampened(owner)) return false;
        if (owner == w.ward) return true;
        return owner.distanceToSqr(w.ward) <= LEASH * LEASH
                && Signatures.clear(owner.serverLevel(), owner.getEyePosition(), w.ward.getBoundingBox().getCenter());
    }

    private static void save(Watch w, DamageSource source, ServerLevel level) {
        ServerPlayer owner = w.owner;
        LivingEntity ward = w.ward;
        Vec3 from = ward.position();
        Vec3 threat = source.getSourcePosition();
        if (threat == null) threat = from.add(ward.getLookAngle().multiply(1, 0, 1));
        Vec3 away = from.subtract(threat).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, ward.getYRot() + 180) : away.normalize();
        Vec3 to = aside(ward, away, threat);
        int yaw = Math.floorMod(Math.round((float) Mth.atan2(threat.z - from.z, threat.x - from.x) * Mth.RAD_TO_DEG), 360);
        if (owner == ward) {
            if (to.distanceToSqr(from) >= 1) SpeedService.move(owner, to);
            AbilityEffects.send(level, Kind.SPEED_DODGE, from, to, 1);
        } else {
            if (to.distanceToSqr(from) >= 1) SpecialDelivery.place(ward, to);
            AbilityEffects.send(level, Kind.SPEED_ZIP, from, owner.position(), 1);
            ArmPosePayload.show(owner, ArmPose.SPEED_ESCORT, 10);
        }
        SetPiecePayload.sendSeeded(level, Piece.SPEED_CLOSE_CALL, from, to, ward.getBbHeight(), ward, 0, yaw);
        // Whoever swung close is shoved back from where the ward stood.
        if (source.getEntity() instanceof LivingEntity foe && foe != ward && foe.distanceToSqr(from) <= SHOVE_REACH * SHOVE_REACH
                && ExpansionSkills.hostile(owner, foe)) {
            Vec3 back = foe.position().subtract(from).multiply(1, 0, 1);
            back = back.lengthSqr() < 1e-4 ? away.reverse() : back.normalize();
            Signatures.fling(foe, back.scale(.9).add(0, .3, 0));
            SetPiecePayload.sendSeeded(level, Piece.SPEED_ROUND_HIT, foe.getBoundingBox().getCenter(), from.add(0, 1.1, 0),
                    foe.getBbHeight(), null, 0, foe.getId());
            level.playSound(null, foe.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, .9F, 1.1F);
        }
        level.playSound(null, from.x, from.y, from.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .9F, 1.7F);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.8F);
    }

    /** Where the ward is pulled: a step to whichever side leaves the threat farther, else back from it; or nowhere. */
    private static Vec3 aside(LivingEntity ward, Vec3 away, Vec3 threat) {
        Vec3 side = new Vec3(-away.z, 0, away.x), best = null;
        for (Vec3 step : new Vec3[] {side, side.reverse()}) {
            Vec3 to = SpeedService.swept(ward, step.scale(STEP));
            if (to.distanceToSqr(ward.position()) >= 1 && (best == null || to.distanceToSqr(threat) > best.distanceToSqr(threat))) best = to;
        }
        if (best != null) return best;
        Vec3 back = SpeedService.swept(ward, away.scale(STEP));
        return back.distanceToSqr(ward.position()) >= 1 ? back : ward.position();
    }

    /** Whether this player keeps watch now (tests and the HUD). */
    public static boolean watching(ServerPlayer p) { return WATCHES.containsKey(p.getUUID()); }

    /** Who this player watches over, or null. */
    public static LivingEntity ward(ServerPlayer p) {
        Watch w = WATCHES.get(p.getUUID());
        return w == null ? null : w.ward;
    }

    public static void forget(ServerPlayer p) { WATCHES.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { WATCHES.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
