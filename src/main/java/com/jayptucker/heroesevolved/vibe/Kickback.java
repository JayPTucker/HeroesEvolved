package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Kickback (Concussion, December 2026; it took the slot of Backscatter, now Breach Guard's Rank III reward). The viber
 * blasts the air at point-blank range and is thrown the other way by the recoil: aimed down it is a leap, aimed at a foe
 * a breakaway, aimed behind a dash. The note is found on the palm for {@code VibeGeometry.GATHER_PALM} ticks (the aim is
 * fixed at the press, so the blast's line is shown before it lands), then a short heavy wave runs
 * {@code VibeGeometry.KICK_REACH} blocks from the palm and throws whoever is on it, a block face it meets answers, and
 * the viber is pushed along {@link VibeGeometry#recoil}. In the air within {@code KICK_WINDOW} ticks a second press
 * kicks off once more, free and harmless. Falls after either are cushioned ({@code StyleMotion.cushion}).
 *
 * <p>The run keeps its {@code ServerPlayer} and ticks from {@link VibeService#tick}, so game-test players kick too.
 */
public final class Kickback {
    private static final class Kick {
        final ServerPlayer owner;
        final ServerLevel level;
        final Vec3 aim;
        final int tier;
        final long due;
        final Beats.Moment moment;
        /** When the blast left the palm (-1 while the note is still being found), and when the second kick's chance ends. */
        long released = -1, until;
        boolean second;

        Kick(ServerPlayer owner, Vec3 aim, int tier, long due) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.aim = aim;
            this.tier = tier;
            this.due = due;
            this.moment = Beats.moment(owner);
        }
    }

    private static final Map<UUID, Kick> KICKS = new HashMap<>();

    private Kickback() {}

    /** The press: the note is found on the palm, along the aim the blast will take. */
    static boolean start(AbilityUseContext c) {
        ServerPlayer p = c.player();
        if (!VibeService.ready(p)) return false;
        Kick old = KICKS.get(p.getUUID());
        if (old != null && old.released < 0) return false;
        Vec3 aim = p.getLookAngle();
        Vec3 hand = VibeGeometry.hand(p, aim, 1, false);
        Vec3 end = VibeGeometry.clip(p, hand, hand.add(aim.scale(VibeGeometry.KICK_REACH)));
        ArmPosePayload.show(p, ArmPose.VIBE_BLAST, VibeGeometry.GATHER_PALM + 14);
        SetPiecePayload.send(p.serverLevel(), Piece.VIBE_GATHER, hand, end, VibeGeometry.GATHER_PALM, p);
        StyleOps.sound(p.serverLevel(), hand, SoundEvents.AMETHYST_BLOCK_CHIME, .6F, .6F);
        KICKS.put(p.getUUID(), new Kick(p, aim, c.abilityLevel(), now(p) + VibeGeometry.GATHER_PALM));
        return true;
    }

    /**
     * A second press: while the note is still being found it is swallowed (true, free); in the air within the window
     * after the blast it kicks off once more. False once that is spent, so the key casts anew (on its cooldown).
     */
    static boolean again(ServerPlayer p) {
        Kick kick = KICKS.get(p.getUUID());
        if (kick == null) return false;
        if (kick.released < 0) return true;
        if (kick.second || now(p) > kick.until || p.onGround() || !VibeService.ready(p)) return false;
        kick.second = true;
        kick.until = now(p);
        Vec3 aim = p.getLookAngle();
        Vec3 push = VibeGeometry.recoil(aim, VibeGeometry.KICK_SECOND);
        throwBack(p, push, 2);
        Vec3 hand = VibeGeometry.hand(p, aim, 1, false);
        ArmPosePayload.show(p, ArmPose.VIBE_PALM, 12);
        SetPiecePayload.send(p.serverLevel(), Piece.VIBE_FLARE, hand, hand.add(aim), 1, p);
        StyleOps.sound(p.serverLevel(), hand, ModSounds.VIBE_PULSE.get(), .8F, 1.35F);
        return true;
    }

    /** The note breaks: the short wave from the palm, the face it meets, and the throw the other way. */
    private static void release(Kick kick) {
        ServerPlayer p = kick.owner;
        ServerLevel level = kick.level;
        kick.released = now(p);
        kick.until = kick.released + VibeGeometry.KICK_WINDOW;
        Vec3 hand = VibeGeometry.hand(p, kick.aim, 1, false);
        Vec3 full = hand.add(kick.aim.scale(VibeGeometry.KICK_REACH));
        Vec3 end = VibeGeometry.clip(p, hand, full);
        if (end.subtract(hand).dot(kick.aim) > .2)
            VibeService.heavyWave(p, hand, end, 1.2F, VibeGeometry.kickDamage(kick.tier), 0, kick.moment);
        // The surface the blast drove against rings as the front reaches it.
        if (end.distanceToSqr(full) > 1e-4) {
            int arrive = (int) Math.ceil(VibeGeometry.waveTravel(hand.distanceTo(end)));
            SetPiecePayload.send(level, Piece.VIBE_HIT, end, end.add(kick.aim), 1.1F, null, arrive);
        }
        throwBack(p, VibeGeometry.recoil(kick.aim, 1), 1);
        StyleOps.sound(level, hand, ModSounds.VIBE_PULSE.get(), 1.2F, .72F);
        CameraShakePayload.sendAround(level, hand, 12, .35F, 8);
    }

    private static void throwBack(ServerPlayer p, Vec3 push, int kick) {
        StyleOps.push(p, push);
        p.resetFallDistance();
        StyleMotion.cushion(p, VibeGeometry.KICK_CUSHION);
        Vec3 along = push.lengthSqr() < 1e-6 ? VibeGeometry.UP : push.normalize();
        SetPiecePayload.send(p.serverLevel(), Piece.VIBE_KICKBACK, p.position(), p.position().add(along), kick, p);
    }

    static void tick(MinecraftServer server) {
        if (KICKS.isEmpty()) return;
        for (Kick kick : List.copyOf(KICKS.values())) {
            ServerPlayer p = kick.owner;
            if (KICKS.get(p.getUUID()) != kick || p.server != server) continue;
            long now = now(p);
            if (kick.released < 0) {
                if (!VibeService.ready(p) || p.serverLevel() != kick.level) KICKS.remove(p.getUUID(), kick);
                else if (now >= kick.due) release(kick);
            } else if (now > kick.until + VibeGeometry.KICK_CUSHION) {
                KICKS.remove(p.getUUID(), kick);
            }
        }
    }

    /** Whether a kick is under way: its note being found, or its free second kick still to come. For tests and the HUD. */
    public static boolean running(ServerPlayer p) { return KICKS.containsKey(p.getUUID()); }

    static void forget(ServerPlayer p) { KICKS.remove(p.getUUID()); }

    static void clear() { KICKS.clear(); }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
}
