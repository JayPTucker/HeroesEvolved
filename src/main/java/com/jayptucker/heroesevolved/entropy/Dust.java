package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Techniques;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Gather Dust, a hidden technique: quite still for twenty seconds, and dust settles on you until you are a statue. */
final class Dust {
    private static final int STILL = 400;
    private static final class Stood { Vec3 at; float yaw, pitch; int ticks; boolean statue; }
    private static final Map<UUID, Stood> STOOD = new HashMap<>();

    private Dust() {}

    static boolean statue(LivingEntity e) { Stood s = STOOD.get(e.getUUID()); return s != null && s.statue; }

    static void tick(MinecraftServer server) {
        for (Reserve.Pool pool : Grey.GREY.pools()) {
            ServerPlayer p = pool.player;
            Stood s = STOOD.computeIfAbsent(p.getUUID(), id -> new Stood());
            // A head may turn a little; a statue's doesn't.
            boolean still = s.at != null && p.position().distanceToSqr(s.at) < 1e-4 && Math.abs(p.getYRot() - s.yaw) + Math.abs(p.getXRot() - s.pitch) < (s.statue ? 1 : 25) && p.isAlive() && !p.isPassenger() && p.onGround() && !p.isUsingItem();
            if (!still) { settle(p, s); continue; }
            if (++s.ticks == STILL && Techniques.find(p, NewPowers.ENTROPY, "gather_dust")) {
                s.statue = true; s.yaw = p.getYRot(); s.pitch = p.getXRot();
                EntropyService.flag(p, EntropyService.STATUE, true);
                EntropyService.sound(p, p.position(), SoundEvents.SAND_PLACE, .8F, .5F);
                for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, new AABB(p.blockPosition()).inflate(24))) if (mob.getTarget() == p) { mob.setTarget(null); mob.getNavigation().stop(); }
            }
            if (s.statue && p.tickCount % 10 == 0) EntropyService.pose(p, ArmPose.ENT_STATUE, 14);
        }
    }
    private static void settle(ServerPlayer p, Stood s) {
        if (s.statue) shakeOff(p);
        s.statue = false; s.ticks = 0; s.at = p.position(); s.yaw = p.getYRot(); s.pitch = p.getXRot();
    }
    private static void shakeOff(ServerPlayer p) {
        EntropyService.flag(p, EntropyService.STATUE, false);
        com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.ENT_STATUE);
        EntropyService.show(p, com.jayptucker.heroesevolved.styles.Piece.ENT_POWDER, p.position(), p.position().add(0, 1, 0), .8, p);
        EntropyService.sound(p, p.position(), SoundEvents.SAND_FALL, 1, .8F);
    }
    /** They did something. */
    static void stir(ServerPlayer p) { Stood s = STOOD.get(p.getUUID()); if (s != null) settle(p, s); }
    /** A step towards it, for tests and the console. */
    static void hurry(ServerPlayer p) { Stood s = STOOD.computeIfAbsent(p.getUUID(), id -> new Stood()); s.at = p.position(); s.yaw = p.getYRot(); s.pitch = p.getXRot(); s.ticks = STILL - 2; }
    static void forget(ServerPlayer p) { STOOD.remove(p.getUUID()); }
    static void clear() { STOOD.clear(); }
}
