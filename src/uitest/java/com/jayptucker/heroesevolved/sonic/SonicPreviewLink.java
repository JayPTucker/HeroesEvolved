package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What the previews need of Sonic Resonance's own package: a note left somewhere, and the keys by how they were pressed. */
public final class SonicPreviewLink {
    private SonicPreviewLink() {}

    public static void reset(ServerPlayer p) {
        SonicService.forget(p);
        if (Notes.NOTES.authorized(p)) Notes.NOTES.sync(p, true);
    }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return !Notes.NOTES.spent(p) && SonicMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { SonicMoves.release(p, move); }
    private static Vec3 at(ServerPlayer p, double x, double y, double z) { return p.position().add(x, y, z); }
    /** One left {@code x} to the side and {@code z} ahead. */
    public static void sing(ServerPlayer p, double x, double z) { Notes.sing(p, at(p, x, 1, z)); }
    public static void kind(ServerPlayer p, Note.Kind kind, double x, double y, double z) { Notes.put(new Note(p, kind, at(p, x, y, z), SonicGeometry.SUNG)); }
    public static void stuck(ServerPlayer p, net.minecraft.world.entity.LivingEntity t) { Notes.put(new Note(p, Note.Kind.STUCK, t.position(), SonicGeometry.STUCK).on(t)); }
    public static void in(ServerPlayer p) { for (Note n : Notes.left(p)) Turns.round(p, n); }
    public static void up(ServerPlayer p) { for (Note n : Notes.left(p)) Turns.up(p, n); }
    public static void again(ServerPlayer p) { Walls.again(p); }
    public static void crouched(ServerPlayer p) { Cries.crouched(p); }
    public static void surge(ServerPlayer p) { Notes.NOTES.surge(p, true); }
    public static void surgeEnds(ServerPlayer p) { Notes.NOTES.endSurge(p); }
    public static void ready(ServerPlayer p) { Notes.NOTES.glow(p, 1); }
}
