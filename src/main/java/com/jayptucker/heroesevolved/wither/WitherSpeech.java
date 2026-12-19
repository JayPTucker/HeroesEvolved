package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the Wither says before it fights (Trello #257): once it has landed and roared, it hangs over the dais and speaks,
 * a line every {@link #GAP} ticks in chat, while a wall of mint light round the dais ({@link Piece#WITHER_HOLD}) keeps
 * everyone back. It can't be hurt and doesn't attack until it has finished. Anyone who comes in partway hears the line
 * it is on at once and the rest with everyone else: the speech goes on from where it was, never from the start.
 */
public final class WitherSpeech {
    /** Lines, ticks between them, and the quiet after the last before the first chain. */
    public static final int LINES = 6, GAP = 80, AFTER = 40;
    public static final int TICKS = LINES * GAP + AFTER;
    /** How near the dais anyone may come while it speaks. */
    public static final double HOLD = 13;
    /** The pitch of its voice in the dialogue box: low, slow blips. */
    static final int VOICE = 52;

    private WitherSpeech() {}

    /** Which line it is on {@code t} ticks into the speech. */
    public static int line(int t) { return Math.min(LINES - 1, t / GAP); }

    /**
     * One tick of the speech, {@code t} ticks in. {@code told}: the last line each fighter has heard, so a late joiner
     * gets the current line at once.
     */
    static void tick(RiftWitherEntity b, int t, Map<UUID, Integer> told) {
        ServerLevel level = (ServerLevel) b.level();
        Vec3 dais = WitherGeometry.floor();
        int line = line(t);
        boolean speaking = t < LINES * GAP;
        for (ServerPlayer p : b.fighters()) {
            if (speaking && told.getOrDefault(p.getUUID(), -1) < line) {
                told.put(p.getUUID(), line);
                // To the whole room from the dais, in the dialogue box (no character speaks in chat): over the HUD, so the
                // fighters can still walk the wall while it talks.
                com.jayptucker.heroesevolved.story.dialogue.Speech.say(p, b, Component.translatable("wither.heroesevolved.speaker")
                        .withStyle(ChatFormatting.DARK_AQUA), VOICE, Component.translatable(key(b, line)), false, 96);
            }
            // Held back: anyone inside the wall is pressed out to it.
            Vec3 off = new Vec3(p.getX() - dais.x, 0, p.getZ() - dais.z);
            double d = off.length();
            if (d < HOLD) {
                Vec3 out = d < .01 ? new Vec3(0, 0, -1) : off.scale(1 / d);
                p.setDeltaMovement(out.x * .9, Math.max(.15, p.getDeltaMovement().y), out.z * .9);
                p.hurtMarked = true;
                if (d < HOLD - 2) p.teleportTo(dais.x + out.x * (HOLD - .5), p.getY(), dais.z + out.z * (HOLD - .5));
            }
        }
        if (speaking && t % GAP == 0)
            level.playSound(null, b.getX(), b.getY() + 3, b.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 2.5F, .5F + .04F * line);
        if (t % 20 == 0) SetPiecePayload.send(level, Piece.WITHER_HOLD, dais, b.position(), (float) HOLD, b);
        // It turns to whoever is nearest while it talks.
        ServerPlayer near = null;
        for (ServerPlayer p : b.fighters()) if (near == null || p.distanceToSqr(b) < near.distanceToSqr(b)) near = p;
        if (near != null) b.getLookControl().setLookAt(near, 10, 10);
    }

    /** Line {@code line}'s text: with Claire over the dais, its second and third lines are about her (wither/ClaireCage). */
    static String key(RiftWitherEntity b, int line) {
        return b.claire != null && (line == 1 || line == 2) ? "wither.heroesevolved.speech.claire." + line : "wither.heroesevolved.speech." + line;
    }

    /** The speech's last tick: the wall comes down. */
    static void end(RiftWitherEntity b) {
        ServerLevel level = (ServerLevel) b.level();
        Vec3 dais = WitherGeometry.floor();
        level.playSound(null, b.getX(), b.getY() + 3, b.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2.5F, .7F);
        SetPiecePayload.send(level, Piece.WITHER_HOLD, dais, b.position(), -(float) HOLD, b);
    }
}
