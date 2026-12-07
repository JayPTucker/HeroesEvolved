package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rewind's dial (Trello #200). A tap of the Rewind key folds back fifteen seconds, as it always has. Held, the dial
 * winds: from {@link TimeRewindService#SHORTEST_SECONDS} it adds half a second of past every tick, up to
 * {@link TimeRewindService#LONGEST_SECONDS} (or as far back as you have recorded, or can pay for), and the ghost of
 * where you will land slides back along your recorded path as it winds. Let go to fold back that far; sneak to call
 * it off and get the stamina back.
 *
 * <p>The press pays the tap's price through {@code AbilityUseService} as usual (and starts its cooldown, so nothing
 * else can press it while the dial turns); the commit settles the difference: stamina and recovery are both
 * {@link #factor} times the tap's. Releases are never trusted: a dial that has stopped winding commits on its own
 * after {@link #SETTLE_TICKS}.
 */
public final class TimeRewindDial {
    /** A press let go sooner than this is a tap: fifteen seconds. */
    static final int TAP_TICKS = 6;
    /** Seconds of past the dial adds each tick it is held after the tap. */
    static final float WIND_PER_TICK = 0.5F;
    /** A dial that has stopped winding commits by itself this long after, in case the release never arrives. */
    static final int SETTLE_TICKS = 40;

    private static final Map<UUID, Dial> DIALS = new HashMap<>();

    private TimeRewindDial() {
    }

    private static final class Dial {
        final ServerPlayer player;
        final int paid;
        final int cooldown;
        final boolean overexerted;
        final boolean sneakingAtPress;
        final long pressed;
        float seconds = TimeRewindService.REWIND_SECONDS;
        int shown = -1;
        long stopped = -1000;

        Dial(ServerPlayer player, int paid, int cooldown, boolean overexerted, long pressed) {
            this.player = player;
            this.paid = paid;
            this.cooldown = cooldown;
            this.overexerted = overexerted;
            this.sneakingAtPress = player.isShiftKeyDown();
            this.pressed = pressed;
        }
    }

    /** Stamina and recovery for a rewind of {@code seconds}, as a share of the tap's: 0.73 at 5 s, 1.4 at 30 s. */
    public static float factor(int seconds) {
        return 0.6F + 0.4F * seconds / TimeRewindService.REWIND_SECONDS;
    }

    /** Is this player turning the dial right now? */
    public static boolean dialing(ServerPlayer player) {
        return DIALS.containsKey(player.getUUID());
    }

    /** The seconds the dial reads right now (the tap's fifteen until it starts winding), or 0. */
    public static int seconds(ServerPlayer player) {
        Dial dial = DIALS.get(player.getUUID());
        return dial == null ? 0 : (int) dial.seconds;
    }

    /**
     * The Rewind key went down. {@code paid} and {@code cooldown} are what the press is about to charge (the tap's
     * price); {@code overexerted} says it is paying with overexertion, which can't be settled up or down.
     */
    public static void press(ServerPlayer player, int paid, int cooldown, boolean overexerted) {
        long now = player.getServer().overworld().getGameTime();
        DIALS.put(player.getUUID(), new Dial(player, paid, cooldown, overexerted, now));
        mark(DIALS.get(player.getUUID()));
    }

    /** The Rewind key came up: a tap folds back fifteen seconds (or all you have), a hold what the dial reads. */
    public static void release(ServerPlayer player) {
        Dial dial = DIALS.get(player.getUUID());
        if (dial == null) return;
        long held = player.getServer().overworld().getGameTime() - dial.pressed;
        commit(dial, held < TAP_TICKS ? tap(player) : (int) dial.seconds);
    }

    /** Calls a turning dial off and gives back what it cost (logging out, losing the power). */
    public static void cancel(ServerPlayer player) {
        Dial dial = DIALS.remove(player.getUUID());
        if (dial != null) refund(dial);
    }

    static void clear() {
        DIALS.clear();
    }

    /** Every server tick: wind each held dial, show where it lands, and settle the ones left alone. */
    static void tick(MinecraftServer server, long now) {
        if (DIALS.isEmpty()) return;
        for (Dial dial : List.copyOf(DIALS.values())) {
            ServerPlayer player = dial.player;
            if (player.isRemoved() || !player.isAlive() || player.isPassenger()) {
                DIALS.remove(player.getUUID());
                refund(dial);
                continue;
            }
            // Sneaking calls it off, unless Shift was already down for the press (that was overexerting).
            if (player.isShiftKeyDown() && !dial.sneakingAtPress) {
                DIALS.remove(player.getUUID());
                refund(dial);
                player.displayClientMessage(Component.literal("Rewind called off.").withStyle(ChatFormatting.GRAY), true);
                continue;
            }
            long held = now - dial.pressed;
            if (held < TAP_TICKS) continue;
            int cap = cap(dial);
            float wound = Math.min(cap, TimeRewindService.SHORTEST_SECONDS + (held - TAP_TICKS) * WIND_PER_TICK);
            if (cap < TimeRewindService.SHORTEST_SECONDS) {
                // Nothing to wind back to: the recording broke while the key was held.
                DIALS.remove(player.getUUID());
                refund(dial);
                continue;
            }
            dial.seconds = wound;
            if (wound >= cap) {
                if (dial.stopped < 0) dial.stopped = now;
                else if (now - dial.stopped >= SETTLE_TICKS) {
                    commit(dial, (int) dial.seconds);
                    continue;
                }
            }
            if ((held - TAP_TICKS) % 2 == 0) mark(dial);
            if ((held - TAP_TICKS) % 10 == 0) ArmPosePayload.show(player, ArmPose.TIME_WIND, 14);
            int whole = (int) wound;
            if (whole != dial.shown) {
                dial.shown = whole;
                player.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.5F,
                        0.8F + 0.8F * (whole - TimeRewindService.SHORTEST_SECONDS)
                                / (TimeRewindService.LONGEST_SECONDS - TimeRewindService.SHORTEST_SECONDS));
                player.displayClientMessage(readout(whole, cap), true);
            }
        }
    }

    /** The furthest the dial can wind for this player now: the cap, what is recorded, and what they can pay. */
    private static int cap(Dial dial) {
        int recorded = Math.min(TimeRewindService.LONGEST_SECONDS, TimeRewindService.reach(dial.player));
        // An overexerted press has nothing left to pay more with; the tap's fifteen seconds are already paid for.
        if (dial.overexerted) return Math.min(recorded, TimeRewindService.REWIND_SECONDS);
        if (dial.paid <= 0) return recorded;
        // The extra past costs paid * (factor - 1) on top of the tap: wind no further than what is left pays for.
        double most = 1 + PlayerEnergyService.getStamina(dial.player) / dial.paid;
        int affordable = (int) Math.floor((most - 0.6) / 0.4 * TimeRewindService.REWIND_SECONDS);
        return Math.min(recorded, Math.max(TimeRewindService.REWIND_SECONDS, affordable));
    }

    private static int tap(ServerPlayer player) {
        return Math.clamp(TimeRewindService.reach(player), TimeRewindService.SHORTEST_SECONDS, TimeRewindService.REWIND_SECONDS);
    }

    private static Component readout(int seconds, int cap) {
        return Component.literal("Rewind ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(seconds + " s").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(seconds >= cap ? "  (as far as you can)" : "  (let go to fold back, sneak to stop)")
                        .withStyle(ChatFormatting.GRAY));
    }

    private static void mark(Dial dial) {
        TimeRewindService.mark(dial.player, Math.max(TimeRewindService.SHORTEST_SECONDS, (int) dial.seconds));
    }

    /** Folds back {@code seconds} and settles what the press charged; a failed fold gives it all back. */
    private static void commit(Dial dial, int seconds) {
        DIALS.remove(dial.player.getUUID());
        ServerPlayer player = dial.player;
        if (!TimeRewindService.rewind(player, seconds)) {
            refund(dial);
            return;
        }
        float factor = factor(seconds);
        if (!dial.overexerted && dial.paid > 0) {
            int owed = Math.round(dial.paid * factor) - dial.paid;
            if (owed > 0) PlayerEnergyService.consumeUpTo(player, owed);
            else if (owed < 0) PlayerEnergyService.restore(player, -owed);
        }
        if (dial.cooldown > 0) CooldownService.startCooldown(player, TimeRewindService.REWIND_ID, Math.round(dial.cooldown * factor));
        PlayerPowerSyncService.sync(player);
    }

    private static void refund(Dial dial) {
        if (!dial.overexerted && dial.paid > 0) PlayerEnergyService.restore(dial.player, dial.paid);
        CooldownService.reset(dial.player, TimeRewindService.REWIND_ID);
        if (!dial.player.isRemoved()) PlayerPowerSyncService.sync(dial.player);
    }
}
