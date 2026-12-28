package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** What the previews need of Regeneration's own package: things grown on somebody, and somebody hurt. */
public final class RegenPreviewLink {
    private RegenPreviewLink() {}

    public static void reset(ServerPlayer p) {
        RegenerationService.forget(p);
        for (BodyService.Limb limb : BodyService.Limb.values()) if (BodyService.missing(p, limb)) BodyService.regrowAll(p);
        if (Growths.GROWTHS.authorized(p)) Growths.GROWTHS.sync(p, true);
    }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return RegenMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { RegenMoves.release(p, move); }
    /** The free second press. */
    public static void follow(ServerPlayer p, Move move) { if (move == Move.MEND) Mends.snap(p); }
    public static void grow(ServerPlayer p, Part part, Growth k) { Growths.GROWTHS.grow(p, part, k); }
    public static void open(ServerPlayer p, Part part, Growth k) { Growths.GROWTHS.open(p, part, k); }
    public static void all(ServerPlayer p, Growth k) { for (Part part : Part.ALL) grow(p, part, k); }
    /** One of each, on the five parts. */
    public static void each(ServerPlayer p) { int i = 0; for (Part part : Part.ALL) grow(p, part, Growth.values()[i++]); }
    public static void shed(ServerPlayer p) { Growths.GROWTHS.shed(p); }
    public static void surge(ServerPlayer p) { Growths.GROWTHS.surge(p, true); }
    public static void surgeEnds(ServerPlayer p) { Growths.GROWTHS.endSurge(p); }
    public static void down(ServerPlayer p, int ticks) { BodyService.lay(p, ticks); }
    public static void sever(ServerPlayer p, BodyService.Limb limb) { BodyService.sever(p, limb, 10); }
    /** As if they'd taken this much for other people. */
    public static void took(ServerPlayer p, float amount) { Bonds.took(p, amount); }
    public static void hit(ServerPlayer p, LivingEntity by, float hard) {
        DamageSource s = by == null ? p.damageSources().generic() : p.damageSources().mobAttack(by);
        p.invulnerableTime = 0;
        p.hurt(s, hard);
    }
}
