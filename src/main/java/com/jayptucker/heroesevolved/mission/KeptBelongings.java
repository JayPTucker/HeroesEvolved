package com.jayptucker.heroesevolved.mission;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Whoever dies in the middle of a new-world mission keeps everything they carry, in its own slot, and their experience
 * (the user, December 24, 2026: "If everyone dies in a quest mission or a story mission in 2.0 keep inventory would be on for
 * them"), and so does whoever falls in the End's finale ({@code endgame/FallenFighter}).
 *
 * <p>It is the keepInventory rule itself, on for that one player: while the game works through their death, and again while it
 * wakes them, the rule reads as on ({@code mixin/KeepInventoryRuleMixin}), whatever the world's own says. So everything that
 * asks it, the game and any other mod (gravestones, bauble slots, backpacks), does what it does in a world with the rule on, and
 * nothing is copied, held back or handed over here that could be lost or doubled. The world's own rule never changes, and
 * nobody else's death reads any different.</p>
 *
 * <p>What was decided is kept on the body, saved with it, so somebody who leaves from the death screen, or a server that stops
 * there, still wakes them with everything.</p>
 */
public final class KeptBelongings {
    /** Set for the End's finale, whose own words tell them ({@code endgame/FallenFighter.woke}). */
    private static final String FINALE = "finale";
    /** Whether the rule reads as on, on this thread: single-player's client asks it on its own. */
    private static final ThreadLocal<Boolean> ON = ThreadLocal.withInitial(() -> false);

    private KeptBelongings() {}

    /** Whether the rule reads as on now. */
    public static boolean on() { return ON.get(); }

    /** Whether {@code p}, dead now, wakes with everything they carried. */
    public static boolean keeps(ServerPlayer p) { return p.isDeadOrDying() && p.hasData(ModDataAttachments.KEPT_BELONGINGS); }

    /** Why {@code p}, dying at this moment, keeps what they carry, or null if the world's own rule decides. */
    private static @Nullable String why(ServerPlayer p) {
        String mission = Missions.at(p);
        if (mission != null) return mission;
        // (A last light isn't a death, but it only stops being one after other mods have heard of it.)
        return BossLives.fight(p) == BossLives.Fight.FINALE || BossLives.spares(p) ? FINALE : null;
    }

    /** {@code p} dies: {@code death} is the game's own working through of it. Judged afresh each time, so a death something undid never covers the next. */
    public static void dying(ServerPlayer p, Runnable death) {
        String why = why(p);
        if (why == null) p.removeData(ModDataAttachments.KEPT_BELONGINGS);
        else p.setData(ModDataAttachments.KEPT_BELONGINGS, why);
        during(why != null, () -> { death.run(); return null; });
        if (keeps(p)) HeroesEvolved.LOGGER.info("{} died in the middle of a mission ({}) and keeps everything", p.getGameProfile().getName(), why);
    }

    /** The body {@code fallen} left is given up for a new one: {@code respawn} makes it. */
    public static ServerPlayer waking(ServerPlayer fallen, Supplier<ServerPlayer> respawn) {
        boolean keeps = keeps(fallen), ruled = fallen.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        ServerPlayer woken = during(keeps, respawn);
        if (keeps && !ruled && !FINALE.equals(fallen.getData(ModDataAttachments.KEPT_BELONGINGS)))
            woken.sendSystemMessage(Component.translatable("mission.heroesevolved.kept").withStyle(ChatFormatting.GRAY));
        return woken;
    }

    /** Somebody else's death inside this one (a blast that kills two) is judged for itself, and leaves this one as it was. */
    private static <T> T during(boolean on, Supplier<T> work) {
        boolean before = ON.get();
        ON.set(on);
        try { return work.get(); } finally { ON.set(before); }
    }
}
