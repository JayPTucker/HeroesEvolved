package com.jayptucker.heroesevolved.effects;

import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Checks the destination world, including when the actor currently stands in another dimension. A refusal is told to the
 * player ({@link #tell}), at most once every few seconds: powers once did nothing at all in claims, spawn protection and
 * adventure mode, and players took it for a broken power (December 2026).
 */
public final class WorldMutationPolicy {
    /** How long one refusal's message stands before another is shown, in ticks. */
    static final int TELL_EVERY = 100;
    private static final Map<ServerPlayer, Long> TOLD_AT = new WeakHashMap<>();

    private WorldMutationPolicy() {}
    /** May this player change the block at {@code pos}: every check, ending with the real break event. */
    public static boolean canEdit(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!mayAffect(player, level, pos)) {
            tell(player, level, pos);
            return false;
        }
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos.immutable(), level.getBlockState(pos), player)).isCanceled()) {
            tell(player, Reason.PROTECTED);
            return false;
        }
        return true;
    }

    /** Why a power may not change blocks somewhere, as the player is told it. */
    public enum Reason {
        GAME_MODE("Your power can't change blocks in this game mode."),
        SPAWN("Spawn protection stops your power changing blocks here."),
        PROTECTED("This place is protected: your power can't change blocks here.");

        public final String text;
        Reason(String text) { this.text = text; }
    }

    /**
     * Why {@link #mayAffect} refuses {@code pos}, or null when it allows it or the reason is nothing to tell (an
     * unloaded chunk, the edge of the world or its border).
     */
    public static Reason why(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!player.mayBuild()) return Reason.GAME_MODE;
        if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return null;
        return level.mayInteract(player, pos) ? null : Reason.SPAWN;
    }

    /** Tells the player why {@code pos} was refused, if it is worth telling. */
    public static void tell(ServerPlayer player, ServerLevel level, BlockPos pos) {
        Reason reason = why(player, level, pos);
        if (reason != null) tell(player, reason);
    }

    /** How soon after a power key press a refusal is told; a background effect (frost underfoot) never nags. */
    static final int TELL_AFTER_PRESS = 60;

    /**
     * Tells the player {@code reason}, at most once every {@link #TELL_EVERY} ticks, and only within
     * {@link #TELL_AFTER_PRESS} ticks of a power key press.
     */
    public static void tell(ServerPlayer player, Reason reason) {
        if (!PowerFeedback.pressedWithin(player, TELL_AFTER_PRESS)) return;
        long now = player.serverLevel().getGameTime();
        Long last = TOLD_AT.get(player);
        if (last != null && now - last < TELL_EVERY && now >= last) return;
        TOLD_AT.put(player, now);
        PowerFeedback.reject(player, reason.text);
    }

    /**
     * The same question without the break event, for probing a place nothing will be broken in (where a breach may
     * open, say): the player can build at all, the spot is inside the world and its border, and spawn protection allows
     * them. Posting a {@code BreakEvent} records temporal echoes and mirrors breaks into snapshots, so a probe never does.
     */
    public static boolean mayAffect(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return player.mayBuild() && level.hasChunkAt(pos) && !level.isOutsideBuildHeight(pos)
                && level.getWorldBorder().isWithinBounds(pos) && level.mayInteract(player, pos);
    }
    public static boolean place(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        if (!canEdit(player, level, pos)) return false;
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, 3)) return false;
        if (NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(before, before.getState(), player)).isCanceled()) {
            before.restore(); return false;
        }
        return true;
    }
}
