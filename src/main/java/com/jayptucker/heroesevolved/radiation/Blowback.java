package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.BLOWBACK_CONE;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.BLOWBACK_REACH;

/**
 * Blowback (Meltdown, December 2026, in Focused Beam's old place): both palms thrown open along the aim at point blank.
 * Foes within {@link RadiationGeometry#BLOWBACK_REACH} blocks in front ({@link RadiationGeometry#BLOWBACK_CONE}) are
 * burned for 2 + tier, set alight and thrown along the aim (a boss is burned but keeps its footing), and the recoil
 * throws the caster the other way ({@link RadiationGeometry#blowback}): about nine blocks back from level ground, or
 * straight up when aimed at the ground. It is the kit's only way to move away from a fight; Fission Leap goes up and in.
 *
 * <p>The caster takes no fall damage until they next land (at most {@link #CUSHION} ticks): {@code RadiationEvents.onFall}
 * asks {@link #cushioned}. The throw is under 3.9 blocks a tick, so vanilla movement sweeps it and no motion payload is needed.
 */
public final class Blowback {
    /** The longest the fall is cushioned, in ticks, if the caster never lands. */
    static final int CUSHION = 100;
    /** Core the blast adds: it is heat let out the front, not vented. */
    static final int CORE = 5;

    private static final class Throw {
        final ServerPlayer player;
        final long until;
        boolean flown;
        Throw(ServerPlayer player, long until) { this.player = player; this.until = until; }
    }
    private static final Map<UUID, Throw> THROWS = new HashMap<>();

    private Blowback() {}

    public static boolean canUse(ServerPlayer p) { return !p.isSpectator(); }

    static boolean activate(ServerPlayer p, int tier) {
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle().normalize(), palms = RadiationGeometry.palms(p, 1);
        float damage = (2 + tier) * RadiationService.multiplier(p);
        int struck = 0;
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BLOWBACK_REACH + 1),
                e -> RadiationService.hostile(p, e))) {
            if (!inBlast(palms, look, t) || !Signatures.clear(level, palms, t.getBoundingBox().getCenter())) continue;
            Signatures.hit(t, PowerDamage.of(p), damage);
            t.igniteForSeconds(3);
            double resist = Math.max(.2, 1 - t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            Signatures.fling(t, new Vec3(look.x, Math.max(look.y, 0), look.z).normalize().scale(1.1 * resist).add(0, .3 * resist, 0));
            if (t instanceof ServerPlayer other && !Signatures.boss(t)) other.connection.send(new ClientboundSetEntityMotionPacket(other));
            SetPiecePayload.send(level, Piece.RAD_PULSE, t.getBoundingBox().getCenter(), t.getBoundingBox().getCenter().add(look), t.getBbWidth() + .6F, null);
            struck++;
        }
        // The recoil: the caster goes the other way.
        Vec3 push = RadiationGeometry.blowback(look);
        p.setDeltaMovement(push);
        p.hurtMarked = true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        p.resetFallDistance();
        THROWS.put(p.getUUID(), new Throw(p, level.getGameTime() + CUSHION));

        // The blast at the palms (bound to the caster, so it leaves the hands they see), a wake of heat behind them.
        SetPiecePayload.send(level, Piece.RAD_BLOWBACK, palms, palms.add(look.scale(BLOWBACK_REACH)), struck, p);
        level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.6F);
        level.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.3F, .6F);
        CameraShakePayload.sendAround(level, palms, 12, .6F, 6);
        ArmPosePayload.show(p, ArmPose.RAD_PALMS, 10);
        RadiationService.addMass(p, CORE);
        MasteryService.markPowerUse(p, ModAbilities.RADIATION_ID);
        return true;
    }

    /** Is {@code t} in the blast: within reach of the palms and in front of them (or right against them)? */
    static boolean inBlast(Vec3 palms, Vec3 look, LivingEntity t) {
        Vec3 to = t.getBoundingBox().getCenter().subtract(palms);
        double d = to.length();
        if (d > BLOWBACK_REACH + t.getBbWidth() / 2) return false;
        return d < 1.2 || to.normalize().dot(look) >= BLOWBACK_CONE;
    }

    /** No fall damage from the throw: true from the blast until the caster next lands. */
    public static boolean cushioned(ServerPlayer p) {
        Throw t = THROWS.get(p.getUUID());
        return t != null && p.serverLevel().getGameTime() <= t.until;
    }

    /** Lets a throw go once its caster has been in the air and landed again (the fall event has run by then). */
    static void tick(MinecraftServer server) {
        for (Map.Entry<UUID, Throw> e : List.copyOf(THROWS.entrySet())) {
            Throw t = e.getValue();
            ServerPlayer p = t.player;
            if (p.isRemoved() || !p.isAlive() || p.serverLevel().getGameTime() > t.until) { THROWS.remove(e.getKey()); continue; }
            if (!p.onGround()) t.flown = true;
            else if (t.flown) THROWS.remove(e.getKey());
        }
    }

    public static void forget(ServerPlayer p) { THROWS.remove(p.getUUID()); }

    static void clear() { THROWS.clear(); }
}
