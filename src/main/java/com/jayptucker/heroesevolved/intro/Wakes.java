package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.regeneration.Growth;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How five of the awakenings look: the power gathering round whoever it's waking in (and, smaller, round the friend it's waking for, with a line of it running to
 * them), and then going, from both. Each is drawn in its power's own matter by that power's art class ({@code waking} and {@code awake} in ThoughtArt, RegenArt,
 * NoteArt, PaneArt and PartArt), as one piece that lasts as long as the wind-up does.
 */
final class Wakes {
    private Wakes() {}

    /** Round a friend it's for, next to 1 for the one it's waking in. */
    private static final float FRIEND = .6F;
    private static final int EVERY_GROWTH = (1 << Growth.ALL.length) - 1;

    private static @Nullable Piece gathers(String power) {
        return switch (power) {
            case "telepathy" -> Piece.MIND_WAKING;
            case "regeneration" -> Piece.REGEN_WAKING;
            case "sonic_resonance" -> Piece.NOTE_WAKING;
            case "invisibility" -> Piece.FORCE_WAKING;
            case "shapeshifting" -> Piece.SHIFT_WAKING;
            default -> null;
        };
    }

    static boolean owns(String power) { return gathers(power) != null; }

    /** The wind-up's first tick. */
    static void gather(String power, ServerPlayer owner, @Nullable LivingEntity friend) {
        Piece piece = gathers(power);
        if (piece == null) return;
        SetPiecePayload.send(owner.serverLevel(), piece, owner.position(), owner.position(), 1, owner);
        if (friend != null && friend != owner) SetPiecePayload.send(owner.serverLevel(), piece, friend.position(), owner.position(), FRIEND, friend);
    }

    /** Their heart, going on after it, and what it puts back. */
    static void beats(ServerPlayer owner) {
        SetPiecePayload.send(owner.serverLevel(), Piece.REGEN_THUMP, owner.position(), owner.position(), 5, owner);
        SetPiecePayload.send(owner.serverLevel(), Piece.REGEN_KNIT, owner.position(), owner.position(), 1, owner);
    }

    /** It goes, from {@code at}. */
    static void goes(String power, ServerPlayer owner, LivingEntity at) {
        ServerLevel level = owner.serverLevel();
        Vec3 feet = at.position(), up = feet.add(0, 1, 0);
        float all = at == owner ? 1 : .75F;
        switch (power) {
            case "telepathy" -> SetPiecePayload.send(level, Piece.MIND_AWAKE, feet, up, 12 * all, at);
            case "sonic_resonance" -> SetPiecePayload.send(level, Piece.NOTE_AWAKE, feet, up, (float) PowerIntroService.SONIC_REACH * all, null);
            case "invisibility" -> SetPiecePayload.send(level, Piece.FORCE_AWAKE, feet, up, 6 * all, null);
            case "shapeshifting" -> { if (at == owner) SetPiecePayload.send(level, Piece.SHIFT_HERD, feet, up, 5, null); }
            case "regeneration" -> {
                if (at == owner) SetPiecePayload.sendSeeded(level, Piece.REGEN_BURST, feet, up, 5, null, 0, EVERY_GROWTH);
                SetPiecePayload.send(level, Piece.REGEN_KNIT, feet, up, 1, at);
                SetPiecePayload.send(level, Piece.REGEN_THUMP, feet, up, 8 * all, at);
            }
            default -> { }
        }
    }
}
