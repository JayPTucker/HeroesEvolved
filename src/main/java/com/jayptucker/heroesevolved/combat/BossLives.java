package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.network.BossLivesPayload;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lives in the End's finale (Trello #257): every player has {@link #MAX} in each attempt at the Dragon and Sylar's Inheritance. Dying in
 * the fight costs one; leaving by the refuge costs nothing. Dying on the last one doesn't kill them: they go down on one knee and stay
 * there ({@code endgame/Spent}). Volume One's Wither counted lives too, and its last one ended in the Asylum
 * (docs/volume-one/the-asylum.md).
 *
 * <p>The HUD draws the lives as the player's own head under the ability tiles while they are in the fight, cracked and
 * grey for each one lost ({@code gui/BossLivesHud}, from {@link BossLivesPayload}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BossLives {
    /** Lives in each attempt at the End. */
    public static final int MAX = 3;

    /** Lives lost in it, kept on the player through death. */
    public record Lost(int finale) {
        public static final Lost NONE = new Lost(0);
        public static final Codec<Lost> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("finale", 0).forGetter(Lost::finale)).apply(i, Lost::new));
    }

    /** When {@link #died} last counted a death that goes on (a life lost, not the last): the game time, by player. */
    private static final Map<UUID, Long> COUNTED = new HashMap<>();

    /** What each player's HUD was last told: lives lost in the fight they're in, or -1 if they aren't in it. */
    private static final Map<UUID, Integer> SENT = new HashMap<>();

    private BossLives() {}

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /** The fight's name, for a line about it. */
    public static Component title() { return Component.translatable("lives.heroesevolved.fight.finale"); }

    public static int lost(ServerPlayer p) { return p.getData(ModDataAttachments.BOSS_LIVES).finale(); }

    public static int left(ServerPlayer p) { return MAX - lost(p); }

    public static void set(ServerPlayer p, int lost) {
        p.setData(ModDataAttachments.BOSS_LIVES, new Lost(Math.clamp(lost, 0, MAX)));
        sync(p, true);
    }

    /**
     * A rewind has put {@code p} back to a moment when they had spent {@code then} lives: a death it undid gives back the life it cost
     * (December 2026, the user: "Give it back"). It only ever gives back, never takes away lives restored since, and never touches the
     * last one (that is no death, and is spent for good).
     */
    public static void rewound(ServerPlayer p, int then) {
        int now = lost(p);
        then = Math.max(0, then);
        if (now >= MAX || then >= now) return;
        set(p, then);
        p.sendSystemMessage(Component.translatable("lives.heroesevolved.given_back.end", MAX - then, title()).withStyle(ChatFormatting.AQUA));
    }

    /** Every life back (the admin's Restore). */
    public static void restore(ServerPlayer p) { set(p, 0); }

    /** Whether {@code p} is in the fight now: one of the End's party, in its arena, while the finale runs. */
    public static boolean fighting(ServerPlayer p) {
        return EndBattle.active() && EndBattle.inArena(p) && EndBattle.current().party.containsKey(p.getUUID());
    }

    // ------------------------------------------------------------------
    // Falling
    // ------------------------------------------------------------------

    /**
     * After everything that can save a life has had its turn (a totem, the Anchor of Return, Regeneration's last stand):
     * a death in the fight costs a life, and the last one is no death: they are down on one knee.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || !fighting(p)) return;
        if (fall(p)) event.setCanceled(true);
        else {
            COUNTED.put(p.getUUID(), p.level().getGameTime());
            com.jayptucker.heroesevolved.endgame.FallenFighter.fell(p);
        }
    }

    /**
     * Will this death not happen, because {@link #died} turns it into a knee on the ground? The rewind's death listener asks before
     * offering to undo a death (time/TimeRewindService): it runs at LOWEST too, in either order. Once {@link #died} has counted this
     * death as one that goes on, the answer is no.
     */
    public static boolean spares(ServerPlayer p) {
        if (p.isSpectator() || COUNTED.getOrDefault(p.getUUID(), -1L) == p.level().getGameTime()) return false;
        return fighting(p) && lost(p) + 1 >= MAX;
    }

    /** {@code p} has died in the fight: a life is gone. Returns true if it was the last, when they go down on one knee instead ({@code endgame/Spent}). */
    public static boolean fall(ServerPlayer p) {
        int lost = lost(p) + 1;
        set(p, lost);
        if (lost >= MAX) {
            com.jayptucker.heroesevolved.endgame.Spent.fall(p);
            return true;
        }
        int left = MAX - lost;
        p.sendSystemMessage(Component.translatable(left == 1 ? "lives.heroesevolved.one_left.end" : "lives.heroesevolved.left.end",
                left, title()).withStyle(ChatFormatting.RED));
        return false;
    }

    // ------------------------------------------------------------------
    // The HUD
    // ------------------------------------------------------------------

    /** Tells {@code p}'s HUD whether they're in the fight and how many lives they've lost there, when that changes. */
    public static void sync(ServerPlayer p, boolean force) {
        int code = fighting(p) ? lost(p) : -1;
        Integer sent = SENT.get(p.getUUID());
        if (!force && sent != null && sent == code) return;
        SENT.put(p.getUUID(), code);
        BossLivesPayload.send(p, code);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) return;
        for (ServerPlayer p : List.copyOf(event.getServer().getPlayerList().getPlayers())) sync(p, false);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(event.getEntity().getUUID()); COUNTED.remove(event.getEntity().getUUID()); }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    public static String describe(ServerPlayer p) {
        return p.getName().getString() + ": " + left(p) + "/" + MAX + " lives in the End's fight" + (fighting(p) ? ", and in it now" : "") + ".";
    }
}
