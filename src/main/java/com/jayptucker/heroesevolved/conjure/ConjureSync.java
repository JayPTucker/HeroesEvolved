package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.network.ConjurePayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tells everyone watching a body what it is coated in and wearing ({@link ConjurePayload}). */
public final class ConjureSync {
    private ConjureSync() {}

    public static ConjurePayload state(ServerPlayer player) {
        Imbue.Coat coat = Imbue.coat(player);
        ConjuredArmor.Suit suit = ConjuredArmor.suit(player);
        long[] formed = {-1, -1, -1, -1};
        float[] left = new float[4];
        if (suit != null) for (int i = 0; i < 4; i++) { formed[i] = suit.formed(i); left[i] = suit.fraction(i); }
        return new ConjurePayload(player.getId(), coat == null ? -1 : coat.element.ordinal(), coat == null ? 0 : coat.since,
                suit == null ? -1 : suit.element.ordinal(), formed, left, suit == null ? -1 : suit.roused());
    }

    public static void send(ServerPlayer player) {
        if (player.connection == null) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, state(player));
    }

    /** Someone started watching {@code player}: what they wear now, if anything. */
    public static void tracked(ServerPlayer viewer, ServerPlayer player) {
        if (Imbue.coat(player) == null && ConjuredArmor.suit(player) == null) return;
        PacketDistributor.sendToPlayer(viewer, state(player));
    }
}
