package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Vibrations that stay where they were left. Sand on a Plate: the ground, struck, holds its figure and everyone on it falls into
 * one beat. Left Humming: the wave of a held blast goes on standing in the air, and whoever crosses it is shaken.
 */
final class Plates {
    static final double PLATE = 4;
    static final int STANDS = 60, HUMS = 100, AGAIN = 20;

    private static final class Left {
        final ServerPlayer owner; final ServerLevel level; final Vec3 from, to; final double damage; final long until;
        final Map<UUID, Long> met = new HashMap<>();
        Left(ServerPlayer owner, Vec3 from, Vec3 to, double damage, int ticks) { this.owner = owner; this.level = owner.serverLevel(); this.from = from; this.to = to; this.damage = damage; until = level.getGameTime() + ticks; }
        boolean plate() { return to == null; }
    }
    private static final List<Left> LEFT = new ArrayList<>();

    private Plates() {}

    /** The ground at {@code at} has been struck. */
    static void strike(ServerPlayer p, Vec3 at) {
        if (!VibeMoves.has(p, "sand_on_a_plate")) return;
        LEFT.removeIf(l -> l.owner == p && l.plate());
        LEFT.add(new Left(p, at, null, 0, STANDS));
        VibeMoves.show(p, Piece.VIBE_PLATE, at, at.add(0, 1, 0), PLATE, null, STANDS);
        VibeMoves.sound(p, at, ModSounds.VIBE_ECHO.get(), .7F, .7F);
    }
    /** A ring that ended against the ground strikes it. */
    static void strikeAt(ServerPlayer p, Vec3 hand, Vec3 end, Vec3 way) {
        if (way.y > -.12) return;
        Vec3 ground = StyleOps.ground(p.serverLevel(), end.add(0, .3, 0));
        BlockPos under = BlockPos.containing(end.add(way.scale(.3)));
        if (Math.abs(ground.y - end.y) < 1.2 && !p.level().getBlockState(under).getCollisionShape(p.level(), under).isEmpty()) strike(p, ground);
    }

    static void hum(ServerPlayer p, Vec3 from, Vec3 to, int tier) {
        LEFT.removeIf(l -> l.owner == p && !l.plate());
        LEFT.add(new Left(p, from, to, 1.5 + .4 * tier, HUMS));
        VibeMoves.show(p, Piece.VIBE_HUMMING, from, to, 1, null, HUMS);
    }

    static boolean standing(ServerPlayer p, boolean plate) { return LEFT.stream().anyMatch(l -> l.owner == p && l.plate() == plate); }

    static void tick(MinecraftServer server) {
        for (Left l : List.copyOf(LEFT)) {
            if (l.level.getServer() != server) continue;
            long now = l.level.getGameTime();
            if (now >= l.until || l.owner.isRemoved() || l.owner.level() != l.level) { LEFT.remove(l); continue; }
            if (l.plate()) {
                if (now % 5 != 0) continue;
                List<LivingEntity> on = StyleHits.foes(l.owner, l.from, PLATE).stream().filter(t -> Math.abs(t.getY() - l.from.y) < 1.6).toList();
                List<LivingEntity> fresh = on.stream().filter(t -> l.met.put(t.getUUID(), now) == null).toList();
                if (!fresh.isEmpty()) Beats.share(l.owner, on);
                continue;
            }
            Vec3 line = l.to.subtract(l.from);
            for (LivingEntity t : StyleHits.foes(l.owner, l.from.add(line.scale(.5)), line.length() * .5 + 1)) {
                if (now - l.met.getOrDefault(t.getUUID(), -1000L) < AGAIN || t.getBoundingBox().inflate(.55).clip(l.from, l.to).isEmpty()) continue;
                l.met.put(t.getUUID(), now);
                Beats.strike(l.owner, t, l.damage, Beats.sure(l.owner), false);
            }
        }
    }
    static void forget(ServerPlayer p) { LEFT.removeIf(l -> l.owner == p); }
    static void clear() { LEFT.clear(); }
}
