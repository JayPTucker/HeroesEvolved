package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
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
 * Empty Skin (Infiltrator, December 2026; it took Hollow Crowd's place, now Decoy's Rank III reward): for
 * {@link ShapeshiftGeometry#SKIN_TICKS} the shapeshifter's skin hangs loose. The next blow or shot an enemy lands strikes
 * only that skin: the hurt is cancelled, the skin is left standing where they were and caves in
 * ({@code SHIFT_SKIN_SLIP}), the attacker is confused, every creature hunting them loses them, and they step out behind
 * the attacker (or aside, from a shot fired from farther than {@link ShapeshiftGeometry#SKIN_BEHIND_REACH}).
 *
 * <p>The blow is still remembered for Reflection ({@link ShapeshiftTricks#struck}), so a shapeshifter who slipped a blow
 * can become whoever threw it. The waiting skin keeps its {@link ServerPlayer} and ends on the server tick.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EmptySkin {
    private record Hollow(ServerPlayer player, long until) {}

    private static final Map<UUID, Hollow> HOLLOW = new HashMap<>();

    private EmptySkin() {}

    /** The skin goes loose: the next enemy blow or shot within the window lands in it. */
    static boolean start(ServerPlayer p) {
        HOLLOW.put(p.getUUID(), new Hollow(p, now(p) + ShapeshiftGeometry.SKIN_TICKS));
        SetPiecePayload.send(p.serverLevel(), Piece.SHIFT_SKIN, p.position(), p.position().add(0, p.getBbHeight(), 0), p.getBbWidth(), p);
        ArmPosePayload.show(p, ArmPose.SHIFT_GUARD, 16);
        sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .55F);
        sound(p, p.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, .6F, 1.5F);
        return true;
    }

    /** Whether the skin is loose now, waiting for a blow (tests and the HUD). */
    public static boolean waiting(ServerPlayer p) {
        Hollow h = HOLLOW.get(p.getUUID());
        return h != null && now(p) <= h.until;
    }

    /**
     * A blow lands in the empty skin: it bursts where you stood, {@code attacker} is confused, your hunters lose you and
     * you step out behind it (or aside from a far shot). Returns where you stepped out.
     */
    static Vec3 slip(ServerPlayer p, LivingEntity attacker) {
        HOLLOW.remove(p.getUUID());
        ServerLevel level = p.serverLevel();
        Vec3 old = p.position();
        Vec3 to = spot(p, attacker);
        // Facing whoever struck, so a counter is one press away.
        Vec3 look = attacker.getBoundingBox().getCenter().subtract(to.add(0, p.getEyeHeight(), 0));
        float yaw = (float) (Math.atan2(-look.x, look.z) * 180 / Math.PI);
        float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180 / Math.PI);
        SetPiecePayload.send(level, Piece.SHIFT_SKIN_SLIP, old, to, p.getBbHeight(), p);
        if (to.distanceToSqr(old) > 1.0E-4) {
            p.teleportTo(level, to.x, to.y, to.z, yaw, pitch);
            p.absMoveTo(to.x, to.y, to.z, yaw, pitch);
        }
        p.fallDistance = 0;
        ShapeshiftTricks.confuse(attacker, Signatures.boss(attacker) ? ShapeshiftGeometry.SKIN_BOSS_DAZE : ShapeshiftGeometry.SKIN_DAZE);
        ShapeshiftService.Morph morph = ShapeshiftService.wearing(p);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(ShapeshiftService.HUNTER_SCAN),
                m -> m.isAlive() && ShapeshiftService.targets(m, p))) {
            if (morph != null) morph.hunters.remove(mob.getUUID());
            ShapeshiftService.lose(mob, p);
        }
        // Reflection still answers the blow: it was thrown at you, even if it found only skin.
        ShapeshiftTricks.struck(p, attacker);
        ShapeshiftSuspicion.power(p);
        ArmPosePayload.show(p, ArmPose.SHIFT_SHED, 14);
        sound(p, old, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .4F);
        sound(p, old, SoundEvents.SHIELD_BREAK, .5F, 1.6F);
        sound(p, to, SoundEvents.ILLUSIONER_MIRROR_MOVE, .9F, 1.2F);
        return to;
    }

    /**
     * Where you step out: behind a near attacker (round its side if its back is to a wall), or a few blocks aside from
     * the line a far shot came along. Never through a wall; where nothing fits, you stay where you are, unhurt.
     */
    private static Vec3 spot(ServerPlayer p, LivingEntity attacker) {
        ServerLevel level = p.serverLevel();
        if (attacker.distanceTo(p) <= ShapeshiftGeometry.SKIN_BEHIND_REACH) {
            Vec3 facing = Vec3.directionFromRotation(0, attacker.getYRot());
            double back = attacker.getBbWidth() * .5 + p.getBbWidth() * .5 + ShapeshiftGeometry.SKIN_BEHIND;
            Vec3 away = p.position().subtract(attacker.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1.0E-4 ? facing : away.normalize();
            for (Vec3 dir : List.of(facing.scale(-1), new Vec3(-away.z, 0, away.x), new Vec3(away.z, 0, -away.x))) {
                Vec3 at = StyleOps.ground(level, attacker.position().add(dir.scale(back)).add(0, .6, 0));
                if (Math.abs(at.y - attacker.getY()) <= 1.6 && SpaceTimeService.safe(p, at)) return at;
            }
        }
        Vec3 from = p.position().subtract(attacker.position()).multiply(1, 0, 1);
        from = from.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, p.getYRot()) : from.normalize();
        Vec3 best = p.position();
        for (int side : new int[] {1, -1}) {
            Vec3 step = new Vec3(-from.z * side, 0, from.x * side).scale(ShapeshiftGeometry.SKIN_ASIDE);
            Vec3 to = SpeedService.swept(p, step);
            if (to.distanceToSqr(p.position()) > best.distanceToSqr(p.position())) best = to;
            if (to.distanceToSqr(p.position()) > 4) return to;
        }
        return best;
    }

    public static void forget(ServerPlayer p) { HOLLOW.remove(p.getUUID()); }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }

    private static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) {
        p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ---- Events ----

    /** A blow or shot from an enemy while the skin hangs loose lands in it instead (before any other answer). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void struck(LivingIncomingDamageEvent event) {
        if (HOLLOW.isEmpty() || !(event.getEntity() instanceof ServerPlayer p)) return;
        Hollow h = HOLLOW.get(p.getUUID());
        if (h == null || h.player != p || now(p) > h.until) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Entity source = event.getSource().getEntity();
        if (!(source instanceof LivingEntity attacker) || attacker == p || attacker instanceof ShapeDecoy
                || !attacker.isAlive() || !ShapeshiftInstinct.hostile(p, attacker)) return;
        event.setCanceled(true);
        slip(p, attacker);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (HOLLOW.isEmpty()) return;
        for (var e : List.copyOf(HOLLOW.entrySet())) {
            Hollow h = e.getValue();
            if (h.player.isRemoved() || !h.player.isAlive() || now(h.player) > h.until) HOLLOW.remove(e.getKey(), h);
        }
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { HOLLOW.clear(); }
}
