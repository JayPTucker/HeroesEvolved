package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Talon: every blow lands from above, and leaves them higher than it found them. The heel comes down on a shoulder and they push off
 * it; the rake is the other foot, across, as they turn over; and then the stoop: by now they're over somebody's head, so they fold and
 * come down with both feet. Low, they skim. On the ground a dodge is a tuck and a roll along it; in the air it's the Barrel Roll. The
 * counter is Six O'Clock: out of the roll behind them and above, and the next blow counts as a fall from twelve blocks.
 */
public final class TalonStyle extends ComboStyle {
    public static final TalonStyle STYLE = new TalonStyle();
    public static final double REACH = 4, STOOP = 2.3;
    public static final int STOOPS = 6;
    private TalonStyle() { super(ModAbilities.FLIGHT_ID, "flight.heroesevolved.too_tired"); }

    /** What Six O'Clock is worth to a kick. A move gets the whole twelve blocks. */
    private static double counted(ServerPlayer p, boolean loaded) { return loaded ? 1.85 : 0; }

    @Override protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        double more = counted(p, loaded);
        switch (move) {
            case LEAD -> kick(p, .75 + .12 * level + more, false);
            case REAR -> kick(p, .75 + .12 * level + more, true);
            case FINISHER -> stoop(p, 1.3 + .2 * level + more);
            case LOW -> skim(p, .9 + .15 * level);
        }
        if (loaded) Height.HEIGHT.body(p).counted = -1000;
    }
    private void kick(ServerPlayer p, double damage, boolean rake) {
        LivingEntity t = StyleHits.aimed(p, REACH, .8);
        Vec3 way = StyleHits.level(p), side = StyleHits.right(way);
        boolean high = Wings.flying(p) && !p.onGround();
        if (t != null) {
            FlightMoves.strike(p, t, damage, rake ? side.scale(-.35).add(0, .12, 0) : new Vec3(0, -.05, 0).add(way.scale(.12)));
            // Off the shoulder of them, and up.
            StyleMotion.push(p, way.scale(Math.max(.05, Math.min(.35, t.distanceTo(p) * .12))).add(0, high ? .42 : rake ? .34 : .3, 0));
        } else StyleMotion.push(p, way.scale(.3).add(0, .24, 0));
        StyleMotion.cushion(p, CUSHION_TICKS);
        pose(p, rake ? ArmPose.FLIGHT_RAKE : ArmPose.FLIGHT_HEEL, 10);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .5F, rake ? 1.5F : 1.2F);
    }
    /** Fold, and both feet. */
    private void stoop(ServerPlayer p, double damage) {
        LivingEntity t = StyleHits.aimed(p, REACH + 1, 1.2);
        Vec3 way = StyleHits.level(p), at = t != null ? t.position() : p.position().add(way.scale(2));
        StyleMotion.push(p, way.scale(.18).add(0, .5, 0));
        StyleMotion.cushion(p, CUSHION_TICKS);
        pose(p, ArmPose.FLIGHT_STOOP, 16);
        StyleHits.sound(p, SoundEvents.BREEZE_JUMP, .6F, 1.4F);
        FlightMoves.show(p, Piece.FLIGHT_MARK, FlightMoves.ground(p, at, 6).add(0, .06, 0), p.position(), STOOP, null);
        FlightMoves.after(p, STOOPS, () -> {
            Vec3 spot = t != null && t.isAlive() && t.distanceToSqr(p) < 36 ? t.position() : at, floor = FlightMoves.ground(p, spot, 4);
            boolean any = false;
            for (LivingEntity o : FlightMoves.foes(p, spot.add(0, .7, 0), STOOP)) { FlightMoves.strike(p, o, damage, FlightMoves.flat(o.position().subtract(spot), p.getYRot()).scale(.4).add(0, .22, 0)); any = true; }
            FlightMoves.show(p, Piece.FLIGHT_LANDING, floor.add(0, .06, 0), floor.add(0, 1.06, 0), STOOP * .9, null);
            FlightMoves.sound(p, spot, SoundEvents.PLAYER_ATTACK_STRONG, 1, .7F);
            // It leaves them higher than it found them.
            StyleMotion.push(p, new Vec3(0, any ? .55 : .1, 0));
            StyleMotion.cushion(p, CUSHION_TICKS);
        });
    }
    /** Flat along the grass, and their ankles go from under them. */
    private void skim(ServerPlayer p, double damage) {
        Vec3 way = StyleHits.level(p), from = p.position();
        for (LivingEntity t : StyleHits.foes(p, from.add(way.scale(2)).add(0, .4, 0), 2.6)) {
            if (Math.abs(t.getY() - from.y) > 1.6 || t.position().subtract(from).dot(way) < -.5) continue;
            FlightMoves.strike(p, t, damage, way.scale(-.15).add(0, .3, 0));
            Bursts.flatten(t, 24);
        }
        StyleMotion.skid(p, way.scale(1.1), 8);
        FlightMoves.show(p, Piece.FLIGHT_SHOVE, from.add(0, .3, 0), from.add(way.scale(4)).add(0, .3, 0), .9, null);
        pose(p, ArmPose.FLIGHT_SKIM, 12);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .8F, .9F);
    }

    /** In the air it's the Barrel Roll's key, and the Barrel Roll. */
    @Override public boolean dodge(ServerPlayer p, Dodge dodge) { return !(Wings.flying(p) && !p.onGround()) && super.dodge(p, dodge); }
    @Override protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        StyleMotion.dash(p, direction.scale(special ? .85 : .95), special ? .42 : .16, 5, special ? 10 : 8, false, false);
        pose(p, special ? ArmPose.FLIGHT_FLIP : ArmPose.FLIGHT_ROLL, special ? 14 : (int) FlightMotion.ROLL);
        FlightMoves.show(p, Piece.FLIGHT_SHOVE, FlightMoves.centre(p), FlightMoves.centre(p).add(direction.scale(4)), .7, null);
        StyleHits.sound(p, SoundEvents.BREEZE_JUMP, .7F, 1.7F);
        Press.dodge(p, null);
    }
    /** Six O'Clock: behind them, and over them. */
    @Override protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        Height.count(p, LOADED_TICKS);
        if (foe != null && foe.distanceToSqr(p) < 100) {
            Vec3 back = Vec3.directionFromRotation(0, foe.getYRot()).scale(-1.6), want = foe.position().add(back).add(0, foe.getBbHeight() + .3, 0);
            if (p.level().noCollision(p, p.getBoundingBox().move(want.subtract(p.position())))) {
                StyleHits.blink(p, want);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
            }
        }
        StyleHits.sound(p, SoundEvents.BREEZE_WHIRL, .8F, 1.8F);
        say(p, "flight.heroesevolved.six_oclock");
    }
}
