package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/**
 * What stirs under the skin of the two Aurora and Sunborn sleep in, before Guynorman's tracker wakes both
 * (docs/volume-two-chapter-one.md, "The flickers"): in the crater, the next dawn at the barn, and from his call on it doesn't
 * go out. Nothing but light: it is drawn by {@code client/effects/setpiece/StirArt}, and gives nobody anything.
 */
public final class Stirring {
    /** When it is, and how long it shows (ticks). {@link #CALL} is shown again before it runs out, for as long as it lasts. */
    public enum When {
        /** Once round the body, and out. */
        CRATER(84),
        /** It stays for a breath or two. */
        DAWN(120),
        /** Low, and it won't go out. */
        CALL(100);
        public final int ticks;
        When(int ticks) { this.ticks = ticks; }
    }
    /** How often {@link When#CALL} is shown again: each fades in over the last one's end. */
    static final int AGAIN = 80;

    /** The longest of them. */
    public static final int LONGEST = 120;

    private Stirring() {}

    /** Which of the two sleeps in {@code p}: 0 Aurora, 1 Sunborn, -1 neither. */
    static int which(ServerPlayer p) { return which(AwakeningService.dormantPower(p)); }
    private static int which(String asleep) { return NewPowers.AURORA.getPath().equals(asleep) ? 0 : NewPowers.SUNBORN.getPath().equals(asleep) ? 1 : -1; }

    /** It stirs in {@code p} in their crater ({@code newworld/Landfall}), where nothing lies in them yet: it is only kept for them. */
    public static boolean crater(ServerPlayer p) {
        ResourceLocation kept = Sleepers.sign(p);
        return kept != null && show(p, When.CRATER, which(kept.getPath()));
    }

    /** It stirs in {@code p}, if one of the two sleeps there. */
    public static boolean show(ServerPlayer p, When when) {
        return show(p, when, which(p));
    }
    private static boolean show(ServerPlayer p, When when, int which) {
        if (which < 0 || p.isSpectator() || !p.isAlive()) return false;
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.REBORN_STIR, p.position(), p.position().add(0, 1, 0), 1, p, 0, which | when.ordinal() << 1);
        if (when != When.CALL) p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), ModSounds.REBORN_STIR.get(), SoundSource.PLAYERS, when == When.CRATER ? .8F : .6F, which == 0 ? 1.12F : .84F);
        return true;
    }
}
