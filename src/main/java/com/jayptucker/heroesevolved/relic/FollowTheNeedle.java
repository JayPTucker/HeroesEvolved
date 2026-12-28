package com.jayptucker.heroesevolved.relic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.item.ShipsCompassItem;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.relic.RelicGeometry.*;

/**
 * The Ship's Compass for somebody who isn't an Aurora: read off the palm, its needle settles on their nearest teammate, and goes there, with
 * them on the end of it. It goes over what stands between, never through it. Sneaking lets go.
 */
public final class FollowTheNeedle extends RelicMoves.Use {
    private final ServerPlayer friend;
    private Vec3 was;
    private int stuck;

    private FollowTheNeedle(ServerPlayer p, ServerPlayer friend) { super(p, RelicMoves.Move.COMPASS); this.friend = friend; was = p.position(); }

    /** After {@code p}'s nearest teammate; null if it has nobody to point at, or no need to go, which they are told. */
    static FollowTheNeedle toward(ServerPlayer p) {
        ServerPlayer friend = ShipsCompassItem.friend(p);
        double far = friend == null ? Double.MAX_VALUE : friend.distanceTo(p);
        if (far > NEEDLE_REACH) { RelicMoves.say(p, Component.translatable("relic.heroesevolved.needle.nobody", (int) NEEDLE_REACH)); return null; }
        if (far < NEEDLE_NEAR) { RelicMoves.say(p, Component.translatable("relic.heroesevolved.needle.here", friend.getDisplayName())); return null; }
        return new FollowTheNeedle(p, friend);
    }

    @Override void begins() {
        ArmPosePayload.show(p, ArmPose.RELIC_NEEDLE, NEEDLE_SETTLES + NEEDLE_MOST);
        SetPiecePayload.sendSeeded(level, Piece.RELIC_NEEDLE, p.position(), friend.position(), 1, p, 0, friend.getId());
        stands(Piece.RELIC_NEEDLE, p.position(), NEEDLE_SETTLES + NEEDLE_MOST);
        StyleHits.sound(p, SoundEvents.LODESTONE_COMPASS_LOCK, 1, 1.4F);
    }

    @Override protected boolean tick() {
        if (friend.isRemoved() || !friend.isAlive() || friend.level() != level || p.isPassenger()) return false;
        if (age < NEEDLE_SETTLES) return true;
        if (age == NEEDLE_SETTLES) { StyleHits.sound(p, SoundEvents.LODESTONE_COMPASS_LOCK, 1, .7F); StyleHits.sound(p, SoundEvents.BREEZE_SHOOT, .7F, 1.3F); }
        Vec3 to = friend.position().add(0, .3, 0).subtract(p.position());
        double far = to.length();
        if (p.isShiftKeyDown() || age > NEEDLE_SETTLES + NEEDLE_MOST) return false;
        if (far < NEEDLE_LETS_GO) return false;
        // (A tick that got nowhere: held by something it can't go over.)
        stuck = age > NEEDLE_SETTLES + 3 && p.position().distanceToSqr(was) < .01 ? stuck + 1 : 0;
        if (stuck > 12) return false;
        was = p.position();
        StyleMotion.push(p, pull(to, far));
        StyleMotion.cushion(p, 60);
        p.resetFallDistance();
        return true;
    }

    /** Harder the longer it pulls, gentler as it gets there; a little over the ground, and up whatever is in the way. */
    private Vec3 pull(Vec3 to, double far) {
        double speed = Math.min(Math.min(NEEDLE_SPEED, .4 + .14 * (age - NEEDLE_SETTLES)), .3 + far * .2);
        Vec3 way = far > 8 ? to.add(0, Math.min(5, far * .14), 0).normalize() : to.normalize();
        Vec3 level = new Vec3(way.x, 0, way.z), chest = p.position().add(0, .9, 0);
        if (level.lengthSqr() > .02 && (p.horizontalCollision || shut(p.position().add(0, .3, 0), level) || shut(chest, level))) way = level.normalize().scale(.35).add(0, 1, 0).normalize();
        return way.scale(speed);
    }
    private boolean shut(Vec3 from, Vec3 level) {
        return this.level.clip(new ClipContext(from, from.add(level.normalize().scale(2.2)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
    }

    @Override protected void end() {
        ArmPosePayload.show(p, ArmPose.RELIC_NEEDLE, 0);
        if (age < NEEDLE_SETTLES) return;
        Vec3 v = p.getDeltaMovement();
        StyleMotion.push(p, new Vec3(v.x * .3, Math.min(.25, v.y * .3 + .12), v.z * .3));
        StyleMotion.cushion(p, 80);
        StyleHits.sound(p, SoundEvents.LODESTONE_COMPASS_LOCK, .8F, 1);
    }
}
