package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Read the Vibe. A hand on something still shows what happened there ({@link VibeSight}), and sneaking still follows it home;
 * held, the eyes shut and every beat within {@link #HEARS} blocks shows through the walls. The rest is reading a fight: the foe
 * brushed past, the blow not yet thrown, and the doors that have been opened here.
 */
final class Listening {
    static final double HEARS = 32, WIND = 48, BRUSH = 3.2;
    static final int BRUSHES = 24, MOST = 28;

    private Listening() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> {
                if (!VibeSight.read(p, false, false)) yield false;
                Casts.start(new Ear(p));
                yield true;
            }
            case SNEAK -> VibeSight.read(p, false, true);
            case AIR -> wind(p);
            case SPRINT -> { Casts.start(new Brush(p)); VibeMoves.pose(p, ArmPose.VIBE_BRUSH, BRUSHES); yield true; }
            case DODGE -> hang(p);
        };
    }

    /** Eyes shut for as long as the key is down. */
    static final class Ear extends VibeMoves.Shake {
        private boolean shut;
        Ear(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!Press.held(p, VibeMoves.Move.READ.key) || Bands.BANDS.spent(p)) return false;
            if (age < Press.HOLD) return true;
            if (!shut) {
                shut = true;
                VibeMoves.flag(p, VibeMoves.LISTENING, true);
                VibeMoves.sound(p, p.position(), ModSounds.VIBE_ECHO.get(), .8F, .5F);
            }
            OverexertionService.drain(p, PowerBalance.drain("vibe_read", 5) / 20);
            int since = age - Press.HOLD;
            if (since % 5 == 0) VibeMoves.pose(p, ArmPose.VIBE_LISTEN, 9);
            if (since % 10 == 0) { ScreenTintPayload.send(p, 0xB0060C22, 14, ScreenTintPayload.Style.VIGNETTE); hear(p); }
            return true;
        }
        @Override protected void end() {
            if (shut) VibeMoves.flag(p, VibeMoves.LISTENING, false);
            VibeMoves.unpose(p, ArmPose.VIBE_LISTEN);
        }
    }

    /** Every living thing near, by its own beat, for their eyes only; and the name of the one they turn toward. */
    static int hear(ServerPlayer p) {
        List<LivingEntity> near = p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(p.position(), p.position()).inflate(HEARS),
                t -> t != p && t.isAlive() && !t.isSpectator() && t.distanceToSqr(p) < HEARS * HEARS);
        near.sort(Comparator.comparingDouble(t -> t.distanceToSqr(p)));
        LivingEntity faced = null;
        double best = .94;
        int heard = 0;
        for (LivingEntity t : near) {
            if (heard++ >= MOST) break;
            Vec3 c = Casts.centre(t);
            VibeGeometry.privatePiece(p, Piece.VIBE_HEARD, c, c.add(0, t.getBbHeight() * .5, 0), (float) Beats.period(t) * (StyleHits.hostile(p, t) ? 1 : -1) + 40, t.getId(), 0);
            double dot = c.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
            if (dot > best) { best = dot; faced = t; }
        }
        if (faced != null) VibeMoves.say(p, "vibe.heroesevolved.heard", faced.getDisplayName(), (int) Math.round(faced.distanceTo(p)));
        return heard;
    }

    /** A hand in the wind: the doors opened here in the last three days, and Breach will open any of them again. */
    static boolean wind(ServerPlayer p) {
        List<DoorMemory.Door> doors = DoorMemory.near(p.serverLevel(), p.position(), WIND);
        VibeMoves.pose(p, ArmPose.VIBE_WIND, 22);
        VibeMoves.sound(p, p.position(), ModSounds.VIBE_ECHO.get(), .8F, 1.2F);
        if (doors.isEmpty()) { VibeMoves.say(p, "vibe.heroesevolved.no_doors"); return true; }
        int shown = 0;
        for (DoorMemory.Door d : doors) {
            if (shown++ >= 12) break;
            Vec3 c = d.feet().add(0, VibeGeometry.PORTAL_HEIGHT, 0);
            VibeGeometry.privatePiece(p, Piece.VIBE_WIND, c, c.add(Vec3.directionFromRotation(0, d.yaw())), 1, p.getId(), shown * 2);
        }
        WINDS.put(p.getUUID(), new Winds(p, doors.stream().limit(12).toList(), p.level().getGameTime() + VibeGeometry.MARKER_TICKS));
        VibeMoves.say(p, "vibe.heroesevolved.doors_found", Math.min(12, doors.size()));
        return true;
    }
    private record Winds(ServerPlayer p, List<DoorMemory.Door> doors, long until) {}
    private static final java.util.Map<java.util.UUID, Winds> WINDS = new java.util.HashMap<>();

    /** The old door they look at, while the wind still shows it. */
    static DoorMemory.Door looked(ServerPlayer p) {
        Winds w = WINDS.get(p.getUUID());
        if (w == null || w.p != p || p.level().getGameTime() > w.until) return null;
        DoorMemory.Door best = null;
        double close = .985;
        for (DoorMemory.Door d : w.doors) {
            Vec3 to = d.feet().add(0, VibeGeometry.PORTAL_HEIGHT, 0).subtract(p.getEyePosition());
            double dot = to.normalize().dot(p.getLookAngle());
            if (dot > close) { close = dot; best = d; }
        }
        return best;
    }
    static void forget(ServerPlayer p) { WINDS.remove(p.getUUID()); }
    static void clear() { WINDS.clear(); }

    /** A hand trailed past them at a run: that's their beat, and the first blow in time counts as two. */
    static final class Brush extends VibeMoves.Shake {
        private final Set<LivingEntity> met = new HashSet<>();
        Brush(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), BRUSH)) {
                if (!met.add(t)) continue;
                Beats.Beat b = Beats.feel(p, t);
                if (b == null) continue;
                b.primed = true;
                Vec3 c = Casts.centre(t);
                VibeMoves.show(p, Piece.VIBE_BRUSH, VibeMoves.hand(p), c, 1, p);
                VibeMoves.sound(p, c, SoundEvents.AMETHYST_BLOCK_CHIME, .8F, 1.6F);
            }
            return age < BRUSHES;
        }
    }

    /** Whoever just missed: the next one is already in the air. */
    private static boolean hang(ServerPlayer p) {
        LivingEntity t = VibeMoves.attacker(p, 10);
        VibeMoves.pose(p, ArmPose.VIBE_HANG, 16);
        if (t == null) return VibeSight.read(p, false, false);
        Beats.feel(p, t);
        Late.hang(p, t);
        Vec3 c = Casts.centre(t);
        VibeMoves.show(p, Piece.VIBE_FOUND, c, c.add(0, 1, 0), t.getBbHeight(), t);
        VibeMoves.sound(p, c, ModSounds.VIBE_ECHO.get(), .9F, 1.5F);
        return true;
    }
}
