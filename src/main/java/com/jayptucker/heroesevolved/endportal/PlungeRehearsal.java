package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.PlungePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endportal.PlungeGeometry.*;

/**
 * Being dragged into the portal and falling through space, as the console shows it to someone (cutscene/Cutscenes), where
 * they stand: what takes them comes up out of the ground before them, there being no portal, and they never leave.
 */
public final class PlungeRehearsal implements Rehearsal {
    private static @Nullable PlungeRehearsal playing;
    private @Nullable UUID watcher;
    private @Nullable Vec3 heart, stood, sweptFrom;
    private boolean fell, seen;

    /** {@code p}'s client has seen all of it (Plunge.seen); false if this isn't what they were watching. */
    static boolean seen(ServerPlayer p) {
        if (playing == null || !p.getUUID().equals(playing.watcher)) return false;
        if (playing.fell) playing.seen = true;
        return true;
    }

    @Override public @Nullable String refuses(ServerPlayer p) {
        if (playing != null) return "someone else is being shown it";
        return p.onGround() ? null : "they aren't standing on the ground";
    }

    @Override public void set(ServerPlayer p) { playing = this; watcher = p.getUUID(); }

    @Override public void begin(ServerPlayer p) {
        stood = p.position();
        heart = ahead(p);
        ServerLevel level = p.serverLevel();
        PacketDistributor.sendToPlayer(p, new PlungePayload(PlungePayload.PULL, level.getGameTime(), heart, Vec3.ZERO, List.of(watcher), -1, List.of()));
    }

    /** The clearest spot some way from them, before them if it can be. */
    static Vec3 ahead(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), best = null;
        double most = -1;
        for (int turn : new int[]{0, 30, -30, 60, -60, 100, -100, 140, -140, 180}) {
            Vec3 way = Vec3.directionFromRotation(0, p.getYRot() + turn);
            var hit = p.level().clip(new ClipContext(eye, eye.add(way.scale(8.5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double far = hit.getType() == HitResult.Type.MISS ? 7 : hit.getLocation().distanceTo(eye) - 1.5;
            if (far > most + .5) { most = far; best = p.position().add(way.scale(Math.max(2.5, far))); }
            if (most >= 7) break;
        }
        BlockPos at = BlockPos.containing(best.x, p.getY() + 1, best.z);
        for (int i = 0; i < 6 && p.level().getBlockState(at.below()).getCollisionShape(p.level(), at.below()).isEmpty(); i++) at = at.below();
        // A little over the ground, so that where it ends isn't under it.
        return new Vec3(best.x, Mth.clamp(at.getY(), p.getY() - 5, p.getY() + 2) + 1.15, best.z);
    }

    @Override public boolean tick(ServerPlayer p, int t) {
        if (heart == null) return true;
        p.fallDistance = 0;
        if (t <= taken(0, 1)) {
            sweptFrom = Plunge.drag(p, p.serverLevel(), heart, 0, 1, t, sweptFrom);
            return false;
        }
        if (!fell) {
            fell = true;
            ArmPosePayload.clear(p);
            PacketDistributor.sendToPlayer(p, new PlungePayload(PlungePayload.SPACE, p.serverLevel().getGameTime(), heart, Vec3.ZERO, List.of(watcher), -1, List.of()));
        }
        Plunge.hold(p, p.serverLevel(), stood, p.getYRot());
        return seen || t > taken(0, 1) + LENGTH + 60;
    }

    @Override public void end(ServerPlayer p) {
        if (playing != this) return;
        playing = null;
        if (p.hasDisconnected()) return;
        ArmPosePayload.clear(p);
        PacketDistributor.sendToPlayer(p, PlungePayload.stop());
    }
}
