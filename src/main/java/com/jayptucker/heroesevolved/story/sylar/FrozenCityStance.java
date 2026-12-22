package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Fight;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.wayback.WayBackHold;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.*;

/**
 * Sylar's guard in the frozen city (the strip under his bar): the second thing to wear down, as in a Souls-like. How it wears
 * and mends is the shared duel's ({@code combat/duel/Duel}); here is what it is worth, and what happens when it goes: he is
 * down on one knee, open to everything, and the holder gets some of their bar back. Each time he learns, and it takes a
 * little more.
 */
final class FrozenCityStance {
    private FrozenCityStance() {}

    /** Damage it takes to break him from whole. */
    static float whole(Fight f) { return f.sylar.getMaxHealth() * STANCE_SHARE * (float) Math.min(STANCE_MOST, Math.pow(STANCE_LEARNS, f.breaks)); }

    /** His guard goes. */
    static void breakOpen(Fight f) {
        if (f.broken > 0 || f.transition > 0 || f.beatenAt >= 0) return;
        FrozenCityMoves.cancel(f);
        f.stance = 1;
        f.sylar.stance(1);
        f.breaks++;
        // Up on a roof, it brings him down instead: he crashes in the street.
        if (f.perch != null) { f.stance = 0; f.sylar.stance(0); FrozenCityMoves.bringDown(f); return; }
        f.broken = BROKEN_TICKS;
        f.stagger = f.recover = f.crash = f.spent = 0;
        f.sylar.getNavigation().stop();
        WayBackHold.refund(f.level.getServer());
        Vec3 chest = f.sylar.position().add(0, 1.25, 0);
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_CLASH, chest, chest.add(f.sylar.getLookAngle()), 1.3F, f.sylar, 0, 2);
        CameraShakePayload.sendAround(f.level, chest, 28, 0.55F, 10);
        f.sound(chest, SoundEvents.SHIELD_BREAK, 1.4F, 0.6F);
        f.sound(chest, SoundEvents.ANVIL_LAND, 0.7F, 0.8F);
        f.sound(chest, SoundEvents.BELL_RESONATE, 1.2F, 0.7F);
        for (ServerPlayer p : f.party) {
            SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.broken");
            if (f.breaks == 1) SylarVoice.say(p, "story.heroesevolved.sylar.city.broken");
        }
    }

    /** A shield turned one of his cuts. */
    static void drawTurned(Fight f, ServerPlayer p, Vec3 at, Vec3 from) {
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_CLASH, at, at.add(SylarEntity.flat(from.subtract(p.position()))), 1, p, 0, 0);
        CameraShakePayload.sendAround(f.level, at, 6, 0.3F, 5);
        f.sound(at, SoundEvents.SHIELD_BLOCK, 1.2F, 1.4F);
        f.sound(at, SoundEvents.ANVIL_PLACE, 0.5F, 1.8F);
        if (!f.toldGuard) { f.toldGuard = true; for (ServerPlayer q : f.party) SylarVoice.say(q, "story.heroesevolved.sylar.city.turned"); }
    }

    /** Someone dodged through one. */
    static void drawSlipped(Fight f, ServerPlayer p) {
        Vec3 at = p.getBoundingBox().getCenter();
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_CLASH, at, f.sylar.getBoundingBox().getCenter(), 1, p, 0, 1);
        f.sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.6F);
    }
}
