package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.CryoMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Crystal Prison, six ways: how what is in the ice gets out of it. */
final class Cracks {
    private Cracks() {}

    static boolean press(ServerPlayer p, Press how) {
        if (how == Press.DODGE) return round(p);
        Still s = Stills.aimed(p, how == Press.TAP ? CryoGeometry.CRACKS : 6, how == Press.SPRINT);
        // A wall goes with everything that has stuck in it.
        Sculpts.Built wall = s == null || s.stuck && how == Press.TAP ? Sculpts.looked(p) : null;
        if (wall != null) { CryoMoves.pose(p, ArmPose.CRYO_CRACK, 10); Sculpts.shatter(wall); return true; }
        // A wave stopped halfway goes on breaking.
        if (s == null && com.jayptucker.heroesevolved.hydro.Waters.crack(p, CryoGeometry.CRACKS)) { CryoMoves.pose(p, ArmPose.CRYO_CRACK, 10); return true; }
        if (s == null) return CryoMoves.refuse(p, "cryo.heroesevolved.no_still");
        switch (how) {
            case AIR -> drop(p, s);
            case SPRINT -> {
                Vec3 way = CryoMoves.forward(p);
                Stills.shove(s, p, way.scale(.75));
                CryoMoves.pose(p, ArmPose.CRYO_GUARD, 10);
                StyleMotion.push(p, p.getDeltaMovement().multiply(.2, 1, .2));
            }
            case SNEAK -> {
                CryoMoves.pose(p, ArmPose.CRYO_SHELTER, 14);
                CryoMoves.sound(p, s.at(), SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 1.4F, 1);
                Stills.melt(s);
            }
            default -> turn(p, s);
        }
        return true;
    }

    /** Let go and it breaks. Held, it comes round to face wherever they look first. */
    private static void turn(ServerPlayer p, Still s) {
        CryoMoves.pose(p, ArmPose.CRYO_TURN, 100);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                if (!Stills.all().contains(s)) return false;
                if (!held(Move.PRISON) || age > 90) { hit(p, s); return false; }
                if (age >= Press.HOLD) {
                    // Round to whatever the look meets, past the ice itself.
                    Vec3 eye = p.getEyePosition(), to = com.jayptucker.heroesevolved.combat.StyleHits.reach(p, eye, p.getLookAngle(), 24), way = to.subtract(s.middle());
                    if (way.length() < 1.5) way = p.getLookAngle();
                    if (way.normalize().dot(s.way()) < .999 && age % 2 == 0) { Stills.turn(s, s.way().lerp(way.normalize(), .4)); if (age % 6 == 0) CryoMoves.sound(p, s.at(), SoundEvents.GLASS_STEP, .5F, .7F); }
                }
                return true;
            }
            @Override protected void end() { com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.CRYO_TURN); }
        });
    }
    static void hit(ServerPlayer p, Still s) {
        com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.CRYO_TURN);
        CryoMoves.pose(p, ArmPose.CRYO_CRACK, 10);
        CryoMoves.show(p, Piece.CRYO_KNOCK, CryoGeometry.hand(p, 1), s.middle(), Math.max(.4, s.width), p);
        // Heat drawn out of a fire or a reactor goes into the next one they break.
        Stills.crack(s, CryoBlastService.spendCharge(p) ? 1.5 : 1);
    }

    /** On top of it from above: it goes off straight down, and they go up. */
    private static void drop(ServerPlayer p, Still s) {
        CryoMoves.pose(p, ArmPose.CRYO_SHATTER, 12);
        s.way = new Vec3(0, -1, 0);
        for (LivingEntity t : com.jayptucker.heroesevolved.combat.StyleHits.foes(p, s.at(), 2.6)) if (t != s.held) {
            CryoMoves.hurt(p, t, (float) (s.blow() + CryoMoves.level(p) * .5));
            com.jayptucker.heroesevolved.combat.StyleHits.away(t, s.at(), CryoMoves.forward(p), .5, .25);
        }
        Vec3 up = p.getDeltaMovement().multiply(1, 0, 1).add(0, .75 + Math.min(.7, s.pace() * .5), 0);
        if (s.foe() != null && !s.clear()) CryoMoves.hurt(p, s.foe(), s.blow() * .5F);
        Stills.burst(s);
        StyleMotion.push(p, up);
        StyleMotion.cushion(p, 80);
    }

    /** Whoever swung at them, or the still they made of it, swung round between them and broken in their face. */
    private static boolean round(ServerPlayer p) {
        LivingEntity foe = CryoMoves.attacker(p, 6);
        if (foe == null) return CryoMoves.refuse(p, "cryo.heroesevolved.no_foe");
        Still s = Stills.of(p).stream().filter(k -> k.source == foe && k.kind != Still.Kind.FOE && k.kind != Still.Kind.SPEED).findFirst().orElse(null);
        if (s == null) s = Stills.aimed(p, 6, false);
        if (s == null) s = Catches.missed(p, foe);
        if (s == null) return false;
        Vec3 to = foe.position().subtract(p.position());
        if (s.held != foe) Stills.put(s, p.position().add(to.scale(.5)));
        Stills.turn(s, s.held == foe ? to : foe.getBoundingBox().getCenter().subtract(s.middle()));
        hit(p, s);
        return true;
    }
}
