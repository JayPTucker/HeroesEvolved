package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.electro.ElectroMoves.Move;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * Dead Short: a palm to the floor, and the circuit closes. Everything on it is struck on the same tick. Kept down, it stays
 * closed and nobody on it can move; sneaking, it all runs the other way.
 */
final class DeadShort {
    private static final double RING = 4;

    private DeadShort() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                slam(p);
                if (ElectroMoves.has(p, "slow_blow")) {
                    // It is lit now and goes by itself: they can be gone by then.
                    ElectroMoves.show(p, Piece.ELECTRO_PRIME, p.position().add(0, .1, 0), p.position(), .8, null);
                    ElectroMoves.after(p, 40, () -> Circuit.close(p, 2, Circuit.How.PALM, null));
                    ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_POWER_UP.get(), .7F, .8F);
                } else Casts.start(new Palm(p));
            }
            case SPRINT -> {
                // It closes behind them as they run, at half its strength.
                ElectroMoves.pose(p, ArmPose.ELECTRO_TRAIL, 12);
                ElectroMoves.later(p, 2, () -> Circuit.close(p, .5, Circuit.How.RIDE, null));
                ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ZAP.get(), .7F, .9F);
            }
            case SNEAK -> {
                ElectroMoves.pose(p, ArmPose.ELECTRO_DRINK, 24);
                ElectroMoves.later(p, PALM_DOWN, () -> Circuit.close(p, 1, Circuit.How.DRINK, null));
                ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ARC.get(), .8F, .7F);
            }
            case AIR -> Casts.start(new Drop(p));
            case DODGE -> {
                LivingEntity foe = ElectroMoves.attacker(p, 16);
                if (foe == null && !Circuit.open(p)) { ElectroMoves.say(p, "electro.heroesevolved.no_line"); return false; }
                if (foe != null) {
                    ElectroMoves.show(p, Piece.ELECTRO_ARC, ElectroMoves.hand(p), Casts.centre(foe), 1.2, null);
                    if (!Circuit.on(p, foe)) Circuit.link(p, foe, 1, true);
                }
                slam(p);
                ElectroMoves.later(p, PALM_DOWN, () -> Circuit.close(p, 1, Circuit.How.PALM, foe));
            }
        }
        return true;
    }

    private static void slam(ServerPlayer p) {
        ElectroMoves.pose(p, ArmPose.ELECTRO_SHORT, 16);
        ElectroMoves.later(p, PALM_DOWN, () -> {
            Vec3 at = p.position(), floor = at.add(StyleHits.level(p).scale(.45));
            ElectroMoves.show(p, Piece.ELECTRO_CONTACT, floor.add(0, .05, 0), floor.add(0, 1, 0), 1.2, null, 7);
            CameraShakePayload.sendAround(p.serverLevel(), at, 8, .1F, 4);
            ElectroMoves.sound(p, at, SoundEvents.COPPER_BULB_TURN_OFF, 1, .6F);
        });
    }

    /** The palm on the floor. Lifted, that was all; kept there, the circuit stays closed for up to three seconds. */
    static final class Palm extends ElectroMoves.Busy {
        private boolean keeps;
        private int kept;
        Palm(ServerPlayer p) { super(p); }

        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.SHORT.key);
            if (age == PALM_DOWN) { keeps = held; if (!Circuit.close(p, 1, held ? Circuit.How.KEEP : Circuit.How.PALM, null)) return false; }
            if (age <= PALM_DOWN + CLOSE_FRONT) return true;
            if (!keeps) return false;
            Circuit c = Circuit.of(p);
            if (c == null || !held || ++kept > KEPT || !OverexertionService.drain(p, .3)) return false;
            if (kept == 1) { ElectroMoves.flag(p, ElectroMoves.KEEPING, true); ElectroMoves.pose(p, ArmPose.ELECTRO_KEEP, KEPT + 6); }
            p.setDeltaMovement(0, p.getDeltaMovement().y, 0);
            if (kept % 8 == 0) ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ARC.get(), .5F, .9F);
            return c.keep(kept);
        }

        @Override protected void end() {
            if (!keeps) return;
            ElectroMoves.flag(p, ElectroMoves.KEEPING, false);
            if (kept > 0) ElectroMoves.unpose(p);
            Circuit c = Circuit.of(p);
            if (c != null && !Circuit.closing(p)) c.letGo();
        }
    }

    /** From the air: they come down as the stroke themselves, and a ring of current runs out where they land. */
    static final class Drop extends ElectroMoves.Busy {
        Drop(ServerPlayer p) { super(p); ElectroMoves.pose(p, ArmPose.ELECTRO_GROUND, 30); StyleMotion.cushion(p, 60); StyleMotion.evade(p, 8); }

        @Override protected boolean tick() {
            Vec3 floor = Knots.ground(p, p.position());
            if (age == 1) ElectroMoves.show(p, Piece.ELECTRO_DIVE, p.position().add(0, p.getBbHeight() * .5, 0), floor, RING, null);
            if (!p.onGround() && p.getY() - floor.y > .4 && age < 24) { StyleMotion.push(p, new Vec3(0, -1.9, 0)); p.resetFallDistance(); return true; }
            Vec3 at = p.position();
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .5, 0), RING)) {
                ElectroService.shock(p, t, ElectroMoves.damage(p, BOLT));
                Circuit.link(p, t, 1, false);
                StyleHits.away(t, at, StyleHits.level(p), .55, .32);
            }
            ElectroMoves.show(p, Piece.ELECTRO_PULSE, at, at, RING, null);
            Conduction.intoBlock(p, level, BlockPos.containing(at.subtract(0, .2, 0)), at, ElectroMoves.damage(p, BOLT));
            Circuit.close(p, 1, Circuit.How.PALM, null);
            CameraShakePayload.sendAround(level, at, 14, .35F, 7);
            ElectroMoves.sound(p, at, ModSounds.ELECTRO_BOLT.get(), 1, 1);
            ElectroService.flashLight(level, at.add(0, 1, 0), 4);
            return false;
        }
    }
}
