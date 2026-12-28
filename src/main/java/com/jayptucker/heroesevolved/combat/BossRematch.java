package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * Bosses come back harder each time they are beaten (the user's rule of December 15, 2026: "make sure the bosses scale
 * in difficulty each time a user fights them"), the way a Souls game's new game plus does, on top of
 * {@link BossScaling}'s party rule.
 * <ul>
 *     <li>Each player counts how often they have beaten each boss ({@link ModDataAttachments#BOSS_WINS}, kept through
 *     death). A win is counted for everyone who fought, whoever landed the last blow.</li>
 *     <li>A fight's rematch tier is the most that any of its fighters has beaten that boss, never past {@link #MAX_TIER}:
 *     a veteran brings the harder fight with them, and a newcomer fighting beside one meets it too.</li>
 *     <li>Each tier adds {@link #HEALTH_STEP} to the boss's health and {@link #BLOW_STEP} to its blows. Its warnings keep
 *     their listed length and its locks their health: harder, never unreadable, and powers stay the answer.</li>
 * </ul>
 * Losses don't count: a fight lost is fought again as it was, so a player who is stuck never meets a harder boss.
 */
public final class BossRematch {
    /** The bosses that come back harder; {@code id} is what each player's count is saved under. */
    public enum Boss {
        WITHER("wither", "the Wither"),
        END("end", "the Living Seal and Sylar's Inheritance"),
        SYLAR("sylar", "Sylar in his Collection"),
        RENEGADE("renegade", "renegades"),
        NAVIGATOR("navigator", "the Navigator"),
        DIRECTOR("director", "the Director"),
        KEEPER("keeper", "the lighthouse's keeper"),
        SIGNALMAN("signalman", "the Signalman of the 9:14");

        public final String id, title;
        Boss(String id, String title) { this.id = id; this.title = title; }
    }

    public static final int MAX_TIER = 5;
    public static final float HEALTH_STEP = .2F, BLOW_STEP = .1F;
    /** Counts stop here; only the first {@link #MAX_TIER} change a fight. */
    static final int MAX_COUNT = 999;

    private BossRematch() {}

    /** How often {@code player} has beaten {@code boss}. */
    public static int wins(Player player, Boss boss) {
        return player.getData(ModDataAttachments.BOSS_WINS).getOrDefault(boss.id, 0);
    }

    /** Sets {@code player}'s count for {@code boss} (the admin console), 0 to forget it. */
    public static void set(Player player, Boss boss, int wins) {
        Map<String, Integer> map = new HashMap<>(player.getData(ModDataAttachments.BOSS_WINS));
        if (wins <= 0) map.remove(boss.id); else map.put(boss.id, Math.min(MAX_COUNT, wins));
        player.setData(ModDataAttachments.BOSS_WINS, Map.copyOf(map));
    }

    /** Forgets every count {@code player} has (the admin console's reset). */
    public static void reset(Player player) { player.setData(ModDataAttachments.BOSS_WINS, Map.of()); }

    /** {@code player} has beaten {@code boss} once more: counted, and they are told the next fight will be harder. */
    public static void won(ServerPlayer player, Boss boss) {
        int now = Math.min(MAX_COUNT, wins(player, boss) + 1);
        set(player, boss, now);
        int tier = Math.min(MAX_TIER, now);
        player.sendSystemMessage(Component.literal(now <= MAX_TIER
                ? "Beaten " + times(now) + ". Next time " + boss.title + " will be ready for you: " + percent(health(tier))
                        + " health, " + percent(blows(tier)) + " harder blows."
                : "Beaten " + times(now) + ". " + capitalised(boss.title) + " can't come back any harder than this.")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
    }

    /** The rematch tier of a fight against {@code boss} with these fighters: the most any of them has beaten it. */
    public static int tier(Iterable<? extends Player> fighters, Boss boss) {
        int most = 0;
        for (Player p : fighters) if (p != null && !p.isSpectator()) most = Math.max(most, wins(p, boss));
        return Math.min(MAX_TIER, most);
    }

    /** What a tier does to the boss's health, and to its blows. */
    public static float health(int tier) { return 1 + HEALTH_STEP * Math.clamp(tier, 0, MAX_TIER); }
    public static float blows(int tier) { return 1 + BLOW_STEP * Math.clamp(tier, 0, MAX_TIER); }

    /** One line for the console: every boss with its count and what the next fight would be. */
    public static String describe(Player player) {
        StringBuilder out = new StringBuilder();
        for (Boss boss : Boss.values()) {
            int n = wins(player, boss), tier = Math.min(MAX_TIER, n);
            if (!out.isEmpty()) out.append("; ");
            out.append(capitalised(boss.title)).append(": beaten ").append(n)
                    .append(tier == 0 ? " (as first met)" : " (next " + percent(health(tier)) + " health, " + percent(blows(tier)) + " blows)");
        }
        return out.append(".").toString();
    }

    private static String percent(float scale) { return "+" + Math.round((scale - 1) * 100) + "%"; }
    private static String times(int n) { return n == 1 ? "once" : n == 2 ? "twice" : n + " times"; }
    private static String capitalised(String s) { return Character.toUpperCase(s.charAt(0)) + s.substring(1); }
}
