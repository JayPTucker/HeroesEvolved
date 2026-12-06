package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Breaking the sound barrier (Trello, November 2026). A flyer who goes faster than {@link #BARRIER} blocks a tick (the
 * two top cruise speeds and every Skyburst) sets off a sonic boom that shatters the glass round them. Since December 2026
 * the boom of a crossing also throws foes round it out from the path and staggers them ({@link CruiseStrikes#shockwave});
 * it hurts no one.
 *
 * <p>It is a crossing from slow flight, not a state, and the server alone decides it (December 2026: scrolling the speed
 * up and down at the top set off a boom over and over). The speed it reads is the average of the last {@link #WINDOW}
 * ticks' real travel, because a player's position on the server moves by the client's packets, which bunch up (a tick
 * of no travel, then a tick of twice as much): read tick by tick, every gap re-armed it and every catch-up boomed. Once
 * it has boomed it is spent until the flyer has really been slow, under {@link #REARM}, for {@link #REARM_TICKS} ticks
 * running (a hover, a brake, a stop; the lowest cruise speed is faster than that), and a boom never follows another
 * within {@link #COOLDOWN} ticks. Skyburst's release is its own boom: it {@link #claim claims} the crossing, so the dash
 * never booms twice.
 */
public final class SoundBarrier {
    /** Blocks a tick, 46 a second. */
    public static final double BARRIER = 2.3;
    /** Slower than the first cruise speed (1.35): only a hover, a brake or a stop re-arms it. */
    public static final double REARM = 1.0;
    /** Ticks running under {@link #REARM} before the next crossing can boom. */
    public static final int REARM_TICKS = 20;
    /** Fewest ticks between two booms (five seconds). */
    public static final int COOLDOWN = 100;
    /** Ticks of travel averaged into the speed it reads. */
    static final int WINDOW = 3;
    public static final double RADIUS = 8;
    private static final int LIMIT = 96;
    /** Ticks after a barrel roll during which the barrier stays quiet. */
    private static final int ROLL_GRACE = 20;

    private static final Map<UUID, State> STATES = new HashMap<>();

    private SoundBarrier() {}

    /** One flyer's barrier: the last few ticks' travel, whether it can boom, and when it last did. */
    private static final class State {
        final double[] window = new double[WINDOW];
        int samples, slowTicks;
        boolean armed = true;
        long lastBoom = -1000, rolled = -1000;
        int booms;

        double speed(double sample) {
            window[samples++ % WINDOW] = sample;
            int n = Math.min(samples, WINDOW);
            double sum = 0;
            for (int i = 0; i < n; i++) sum += window[i];
            return sum / n;
        }
    }

    /** Called each tick of a flight with where the flyer was last tick and is now. */
    public static void check(ServerPlayer player, Vec3 from, Vec3 to) {
        double travelled = to.distanceTo(from);
        if (travelled > 30) return; // a teleport, not a flight
        State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        double speed = state.speed(travelled);
        long now = player.serverLevel().getGameTime();
        // A barrel roll (and the second after it) never breaks the barrier: crossing it then counts as already broken,
        // so neither the roll nor coming out of it sets off a boom. An Ultimate that flies the body (Stratosphere) plays
        // its own booms where it means them.
        if (FlightSkillService.isRolling(player) || com.jayptucker.heroesevolved.combat.Ultimates.running(player))
            state.rolled = now;
        if (now - state.rolled <= ROLL_GRACE) {
            if (speed > BARRIER) spend(state);
            return;
        }
        if (speed < REARM) {
            if (++state.slowTicks >= REARM_TICKS) state.armed = true;
            return;
        }
        state.slowTicks = 0;
        if (speed > BARRIER && state.armed) {
            boolean ready = now - state.lastBoom >= COOLDOWN;
            spend(state);
            if (!ready) return;
            state.lastBoom = now;
            state.booms++;
            boom(player, from, to);
        }
    }

    /**
     * A move that makes its own boom as it breaks the barrier (Skyburst's release): the glass round {@code center}
     * shatters if the barrier was ready to break, and either way the crossing is spent, so the next tick's speed does not
     * boom again.
     */
    public static void claim(ServerPlayer player, Vec3 center) {
        State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        long now = player.serverLevel().getGameTime();
        boolean ready = state.armed && now - state.lastBoom >= COOLDOWN;
        spend(state);
        if (!ready) return;
        state.lastBoom = now;
        state.booms++;
        Elements.shatterGlass(player, player.serverLevel(), center, RADIUS, LIMIT);
    }

    private static void spend(State state) {
        state.armed = false;
        state.slowTicks = 0;
    }

    private static void boom(ServerPlayer player, Vec3 from, Vec3 to) {
        var level = player.serverLevel();
        Vec3 center = FlightVisualGeometry.bodyCenter(to);
        Vec3 direction = to.subtract(from).normalize();
        level.playSound(null, center.x, center.y, center.z, ModSounds.SKYBURST_BOOM.get(), SoundSource.PLAYERS, 1.1F, .75F);
        // The ring opens where the barrier broke; the vapour cone rides the flyer for its first ticks.
        SetPiecePayload.send(level, Piece.FLIGHT_BARRIER, center, center.add(direction),
                (float) Math.clamp(to.distanceTo(from), BARRIER, 10), player);
        CameraShakePayload.sendAround(level, center, 48, .45F, 10);
        Elements.shatterGlass(player, level, center, RADIUS, LIMIT);
        CruiseStrikes.shockwave(player, center, direction);
    }

    /**
     * Would the barrier break if this flyer crossed it now (armed, and the last boom long enough ago)? The art draws the
     * collar of a boom to come only then.
     */
    public static boolean ready(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null) return true;
        long now = player.serverLevel().getGameTime();
        return state.armed && now - state.lastBoom >= COOLDOWN && now - state.rolled > ROLL_GRACE;
    }

    /** How many times this flyer has broken the barrier since they were last forgotten (for tests and the console). */
    public static int booms(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0 : state.booms;
    }

    public static void forget(ServerPlayer player) {
        STATES.remove(player.getUUID());
    }

    public static void clear() {
        STATES.clear();
    }
}
