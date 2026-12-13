package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.MorphStatePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Pecking Order (Identity, December 2026; it took Long Con's place, now Morph's Rank III reward): a handful of plates
 * thrown from the hand at the enemy you aim at, within {@link ShapeshiftGeometry#PECK_RANGE}. They fly for
 * {@link ShapeshiftGeometry#PECK_FLIGHT} ticks ({@code SHIFT_PECK}); as they land, the server changes the creature: every
 * client is told it wears a chicken's shape ({@link MorphStatePayload} for its id, so the change plays the same plates as
 * a Borrowed Face, and Jade names it a chicken through {@code MorphClient.seenAs}), and it is cowed for
 * {@link ShapeshiftGeometry#PECK_TICKS}: no target, and its blows land on nothing. Any hurt breaks the shape early.
 *
 * <p>A creature keeps its own hitbox, as a Borrowed Face's does. A player is never changed (their own client would
 * disagree with the server about their body): they are only confused for {@link ShapeshiftGeometry#PECK_PLAYER} ticks,
 * and a boss for {@link ShapeshiftGeometry#PECK_BOSS}.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PeckingOrder {
    /** The drawing's scale: the plates close over it and it becomes a chicken, or they only daze it. */
    public static final int CHANGED = 1, DAZED = 2;

    /** Plates on their way: the creature changes when they land. */
    private record Flying(LivingEntity who, long lands) {}

    /** A creature in a chicken's shape, until when. */
    private record Pecked(LivingEntity who, long until) {}

    private static final Map<UUID, Flying> FLYING = new HashMap<>();
    private static final Map<UUID, Pecked> PECKED = new HashMap<>();

    private PeckingOrder() {}

    /** The shape a pecked creature wears. */
    static ShapeshiftForm chicken() { return ShapeshiftForm.of(EntityType.CHICKEN); }

    /** The enemy the plates would reach now, or null. */
    static @Nullable LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, ShapeshiftGeometry.PECK_RANGE, e -> ShapeshiftInstinct.hostile(p, e) && !(e instanceof ShapeDecoy));
    }

    /** Throws the plates: the creature changes (or is dazed) {@link ShapeshiftGeometry#PECK_FLIGHT} ticks later. */
    static boolean cast(ServerPlayer p) {
        LivingEntity target = aim(p);
        if (target == null) { ShapeshiftService.say(p, "peck_none"); return false; }
        boolean changes = changes(target);
        ArmPosePayload.show(p, ArmPose.SHIFT_TOUCH, 10);
        Vec3 hand = ShapeshiftGeometry.shoulder(p, 1).add(p.getLookAngle().scale(.6));
        // Seeded with the caster's id, so the plates leave the hand they see (first person) or the shoulder (third).
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.SHIFT_PECK, hand, target.position().add(0, target.getBbHeight() * .5, 0),
                changes ? CHANGED : DAZED, target, 0, p.getId());
        FLYING.put(target.getUUID(), new Flying(target, now(p) + ShapeshiftGeometry.PECK_FLIGHT));
        ShapeshiftSuspicion.power(p);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, .9F, 1.6F);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, .7F, 1.4F);
        return true;
    }

    /** Whether the plates make a chicken of it (a creature) or only daze it (a player, a boss). */
    private static boolean changes(LivingEntity who) { return who instanceof Mob && !(who instanceof Player) && !Signatures.boss(who); }

    /** The plates land: a creature becomes a chicken; a player or a boss is only confused. */
    static void land(LivingEntity who) {
        if (!who.isAlive() || who.isRemoved()) return;
        ServerLevel level = (ServerLevel) who.level();
        if (!changes(who)) {
            ShapeshiftTricks.confuse(who, Signatures.boss(who) ? ShapeshiftGeometry.PECK_BOSS : ShapeshiftGeometry.PECK_PLAYER);
            level.playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, .8F, .7F);
            return;
        }
        PECKED.put(who.getUUID(), new Pecked(who, level.getGameTime() + ShapeshiftGeometry.PECK_TICKS));
        ShapeshiftTricks.hush(who, ShapeshiftGeometry.PECK_TICKS);
        PacketDistributor.sendToPlayersTrackingEntity(who, new MorphStatePayload(who.getId(), Optional.of(chicken()), true, 0));
        level.playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.CHICKEN_AMBIENT, SoundSource.HOSTILE, 1, 1);
        level.playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, .8F, 1.3F);
    }

    /** Whether a creature wears a chicken's shape from a Pecking Order now. */
    public static boolean pecked(LivingEntity who) {
        Pecked p = PECKED.get(who.getUUID());
        return p != null && who.level().getGameTime() < p.until;
    }

    /**
     * Gives a creature its own shape back: rolled off by the plates when time is up, burst off at once by a hurt
     * ({@code broken}). A creature still wearing a Borrowed Face gets that face back.
     */
    private static void end(Pecked p, boolean broken) {
        LivingEntity who = p.who;
        if (who.isRemoved()) return;
        if (broken) {
            SetPiecePayload.send((ServerLevel) who.level(), Piece.SHIFT_EXPOSED, who.position(), who.position().add(0, who.getBbHeight(), 0),
                    who.getBbWidth(), who);
            ShapeshiftTricks.calm(who);
        }
        ShapeshiftForm face = ShapeshiftTricks.borrowed(who);
        PacketDistributor.sendToPlayersTrackingEntity(who, new MorphStatePayload(who.getId(), Optional.ofNullable(face), !broken, 0));
    }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }

    // ---- Events ----

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!FLYING.isEmpty()) for (var e : List.copyOf(FLYING.entrySet())) {
            Flying f = e.getValue();
            if (f.who.isRemoved()) { FLYING.remove(e.getKey(), f); continue; }
            if (f.who.level().getGameTime() >= f.lands) {
                FLYING.remove(e.getKey(), f);
                land(f.who);
            }
        }
        if (!PECKED.isEmpty()) for (var e : List.copyOf(PECKED.entrySet())) {
            Pecked p = e.getValue();
            if (p.who.isRemoved() || !p.who.isAlive()) { PECKED.remove(e.getKey(), p); continue; }
            if (p.who.level().getGameTime() >= p.until) {
                PECKED.remove(e.getKey(), p);
                end(p, false);
            }
        }
    }

    /** Any hurt breaks the shape: the plates burst off and it is itself again (the blow still lands). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hurt(LivingIncomingDamageEvent event) {
        if (PECKED.isEmpty()) return;
        Pecked p = PECKED.get(event.getEntity().getUUID());
        if (p == null || p.who != event.getEntity() || event.getAmount() <= 0) return;
        PECKED.remove(p.who.getUUID(), p);
        end(p, true);
    }

    /** A viewer who comes into range of a pecked creature sees the chicken. */
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (PECKED.isEmpty() || !(event.getEntity() instanceof ServerPlayer viewer)) return;
        Pecked p = PECKED.get(event.getTarget().getUUID());
        if (p != null && p.who == event.getTarget())
            PacketDistributor.sendToPlayer(viewer, new MorphStatePayload(p.who.getId(), Optional.of(chicken()), false, 0));
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { FLYING.clear(); PECKED.clear(); }
}
