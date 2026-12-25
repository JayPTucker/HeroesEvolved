package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SnapBodyPayload;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Rift Fall opened by anyone who isn't a player ({@code gifted/MobVibe}: a gifted mob, a renegade, Peter): the same marked ring,
 * the same door in the sky, the same fall on a fixed line. {@link RiftFall} is the players' own, with its five ways to press it.
 */
public final class Drops {
    /** How long the sky door stays after its floor opens. */
    private static final int AFTER = 30;

    private static final class Drop {
        final ServerLevel level;
        final LivingEntity foe;
        final Vec3 top, ground;
        final Consumer<LivingEntity> lands;
        int age;
        Drop(ServerLevel level, LivingEntity foe, Vec3 top, Vec3 ground, Consumer<LivingEntity> lands) { this.level = level; this.foe = foe; this.top = top; this.ground = ground; this.lands = lands; }
    }
    private static final List<Drop> DROPS = new ArrayList<>();

    private Drops() {}

    /** How far over {@code at} the door opens: lower under a ceiling. */
    public static double high(ServerLevel level, Vec3 at) { return RiftFall.headroom(level, at, RiftFall.SKY); }

    /** The ring round {@code at}, full when {@code ticks} are up, and the door over it, which {@code caster}'s palms feed. */
    public static Vec3 warn(ServerLevel level, LivingEntity caster, Vec3 at, double radius, int ticks) {
        Vec3 sky = at.add(0, high(level, at), 0);
        int wait = Math.max(0, ticks - com.jayptucker.heroesevolved.gifted.GiftGeometry.RIFT_FILLS);
        SetPiecePayload.send(level, Piece.GIFT_RIFT_ZONE, at, at, (float) radius, null, wait);
        var door = new SetPiecePayload(Piece.VIBE_RIFT_SKY.ordinal(), sky, at, (float) (1.3 + radius * .3), caster.getId(), ticks + AFTER, 0);
        for (ServerPlayer viewer : level.players())
            if (viewer.distanceToSqr(at) < 160 * 160 && !com.jayptucker.heroesevolved.time.TimeVeil.masks(viewer, at)) PacketDistributor.sendToPlayer(viewer, door);
        StyleOps.sound(level, sky, ModSounds.VIBE_BREACH.get(), 1.4F, .55F);
        return sky;
    }

    /**
     * The floor opens under {@code foe} and it comes out of the door at {@code sky}; {@code lands} when it hits the ground. False if
     * a breach can't take it (too big, held, or no room up there): then it is still standing where it was.
     */
    public static boolean through(ServerLevel level, LivingEntity foe, Vec3 sky, int index, Consumer<LivingEntity> lands) {
        if (!RiftFall.fits(foe) || falling(foe)) return false;
        Vec3 feet = foe.position();
        double angle = index * 2.39996, ring = index == 0 ? 0 : .7 + .28 * index;
        Vec3 top = sky.add(Math.cos(angle) * ring, -foe.getBbHeight() - .3, Math.sin(angle) * ring);
        if (!room(level, foe, top)) top = sky.add(0, -foe.getBbHeight() - .3, 0);
        if (!room(level, foe, top) || top.y < feet.y + .8) return false;
        SetPiecePayload.send(level, Piece.VIBE_BREACH_ARRIVE, feet.add(0, .06, 0), feet.add(0, 1.06, 0), 1, null);
        SetPiecePayload.send(level, Piece.VIBE_BREACH_CLOSE, feet.add(0, .06, 0), feet.add(0, 1.06, 0), 1, null, 3);
        StyleOps.sound(level, feet, ModSounds.VIBE_SHUT.get(), .8F, .8F);
        Vec3 ground = StyleOps.ground(level, top);
        if (ground.equals(top) || ground.y > top.y) ground = new Vec3(top.x, feet.y, top.z);
        if (foe instanceof Mob mob) mob.getNavigation().stop();
        RiftFall.move(level, foe, top);
        SnapBodyPayload.send(foe);
        SetPiecePayload.send(level, Piece.VIBE_TRANSIT, sky, sky.add(0, -1, 0), 1.2F, null);
        SetPiecePayload.sendSeeded(level, Piece.VIBE_RIFT_FALL, top, ground, Math.max(.6F, foe.getBbHeight()), foe, 0, RiftFall.FALL);
        DROPS.add(new Drop(level, foe, top, ground, lands));
        return true;
    }
    private static boolean room(ServerLevel level, LivingEntity foe, Vec3 at) { return level.noCollision(foe, foe.getDimensions(foe.getPose()).makeBoundingBox(at)); }

    public static boolean falling(LivingEntity foe) { for (Drop d : DROPS) if (d.foe == foe) return true; return false; }

    static void tick(MinecraftServer server) {
        for (Drop d : List.copyOf(DROPS)) {
            if (d.level.getServer() != server) continue;
            if (!d.foe.isAlive() || d.foe.isRemoved() || d.foe.level() != d.level) { DROPS.remove(d); continue; }
            double f = Math.min(1, ++d.age / (double) RiftFall.FALL);
            RiftFall.move(d.level, d.foe, f >= 1 ? d.ground : new Vec3(d.top.x, d.top.y + (d.ground.y - d.top.y) * f * f, d.top.z));
            if (f < 1) continue;
            DROPS.remove(d);
            d.foe.resetFallDistance();
            d.foe.setDeltaMovement(Vec3.ZERO);
            Vec3 body = d.foe.getBoundingBox().getCenter();
            SetPiecePayload.send(d.level, Piece.VIBE_HIT, body, body.add(0, 1, 0), 1.2F, d.foe);
            SetPiecePayload.send(d.level, Piece.VIBE_LOCK, d.ground, d.ground, 1.8F, null);
            CameraShakePayload.sendAround(d.level, d.ground, 18, .22F, 6);
            StyleOps.sound(d.level, d.ground, ModSounds.VIBE_COLLAPSE.get(), .9F, .8F);
            d.lands.accept(d.foe);
        }
    }
}
