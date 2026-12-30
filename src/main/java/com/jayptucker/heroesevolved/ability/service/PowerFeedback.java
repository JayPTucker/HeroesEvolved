package com.jayptucker.heroesevolved.ability.service;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Short, throttled feedback when an ability press does nothing.
 *
 * <p>The activation path records the specific reason ({@link #explain})
 * where the numbers are known: seconds of cooldown left, stamina needed,
 * the unlock level. The input handler then reports it once ({@link #report}).
 * When an action rejects activation itself, it has usually told the
 * player why (no target, nothing to vent...), so no generic message is added
 * that would overwrite it; a reason it recorded with {@link #explain} is
 * shown (it was once dropped, and the press did nothing visible).</p>
 */
public final class PowerFeedback {
    private static final int THROTTLE_TICKS = 10;
    private static final WeakHashMap<ServerPlayer, Long> LAST = new WeakHashMap<>();
    private static final Map<UUID, Component> PENDING = new HashMap<>();
    // The last refusal shown to each player; read by the gameplay tests.
    private static final Map<UUID, String> LAST_MESSAGE = new HashMap<>();
    /** Whoever a power has just spoken to. */
    private static final java.util.Set<UUID> TOLD = new java.util.HashSet<>();
    // When each player last pressed a power key: background effects explain nothing unless the player just acted.
    private static final WeakHashMap<ServerPlayer, Long> PRESSED = new WeakHashMap<>();

    private PowerFeedback() {
    }

    /**
     * A power's own words over the hotbar. If it says them while it's being asked whether a press can work, they're the reason it can't,
     * and the general one ("can't be used right now") isn't put over them: it once was, for every power that explains itself.
     */
    public static void say(ServerPlayer player, Component words) {
        TOLD.add(player.getUUID());
        player.displayClientMessage(words, true);
    }

    /** Asks {@code can}; if it can't, whether it has said why. */
    static Answer ask(ServerPlayer player, java.util.function.BooleanSupplier can) {
        TOLD.remove(player.getUUID());
        boolean yes = can.getAsBoolean(), told = TOLD.remove(player.getUUID());
        return yes ? Answer.YES : told ? Answer.NO_AND_WHY : Answer.NO;
    }

    enum Answer { YES, NO, NO_AND_WHY }

    /** Records why the current activation failed, with its details. */
    public static void explain(ServerPlayer player, Component reason) {
        PENDING.put(player.getUUID(), reason);
    }

    /** Reports the outcome of an ability press from the input handler. */
    public static void report(ServerPlayer player, AbilityUseResult result) {
        Component pending = PENDING.remove(player.getUUID());
        if (result == AbilityUseResult.SUCCESS || result == AbilityUseResult.OVEREXERTED_SUCCESS
                // The action explained itself; don't overwrite its message with a generic one.
                || result == AbilityUseResult.ACTIVATION_REJECTED && pending == null) {
            return;
        }
        reject(player, pending != null ? pending : Component.literal(generic(result)));
    }

    public static void reject(ServerPlayer player, String reason) {
        reject(player, Component.literal(reason));
    }

    public static void reject(ServerPlayer player, Component reason) {
        long now = player.level().getGameTime();
        if (now - LAST.getOrDefault(player, Long.MIN_VALUE / 2) < THROTTLE_TICKS) {
            return;
        }
        LAST.put(player, now);
        LAST_MESSAGE.put(player.getUUID(), reason.getString());
        player.displayClientMessage(reason.copy().withStyle(ChatFormatting.GRAY), true);
        player.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.25F, 1.6F);
    }

    /** A power key was pressed: from now, for a moment, a refusal found while the press works itself out is worth telling. */
    public static void pressed(ServerPlayer player) {
        PRESSED.put(player, player.level().getGameTime());
    }

    /** Whether {@code player} pressed a power key within the last {@code ticks} ticks. */
    public static boolean pressedWithin(ServerPlayer player, int ticks) {
        Long at = PRESSED.get(player);
        long since = at == null ? -1 : player.level().getGameTime() - at;
        return since >= 0 && since <= ticks;
    }

    /** The last refusal message shown to a player, or null. */
    public static String lastMessage(ServerPlayer player) {
        return LAST_MESSAGE.get(player.getUUID());
    }

    private static String generic(AbilityUseResult result) {
        return switch (result) {
            case NO_ASSIGNED_POWER -> "You have not discovered a power yet.";
            case NOT_UNLOCKED -> "Your power is dormant. It awakens when your life is in danger.";
            case ACTION_LOCKED -> "Increase your power level to unlock this ability.";
            case ON_COOLDOWN -> "That ability is still recovering.";
            case INSUFFICIENT_ENERGY -> "Not enough stamina. Hold Shift to overexert.";
            case POWER_SUPPRESSED -> "The Eclipse is suppressing your power.";
            case ACTION_NOT_ASSIGNED -> "Nothing is assigned to that key.";
            default -> "You cannot use that ability right now.";
        };
    }
}
