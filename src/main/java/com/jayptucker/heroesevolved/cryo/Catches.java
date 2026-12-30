package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.CryoMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Ice Blast, six ways: one breath that catches the next thing coming, the stream, a floe under a fall, a fan at a run. */
final class Catches {
    private Catches() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> floe(p);
            case SPRINT -> breath(p, true);
            case SNEAK -> careful(p);
            case DODGE -> { LivingEntity foe = Press.evaded(p); yield foe == null || foe.distanceTo(p) > 12 ? breath(p, false) : missed(p, foe) != null; }
            default -> breath(p, false);
        };
    }

    /** Something with no life in it on its way somewhere, and not a friend's shot. */
    static boolean incoming(ServerPlayer p, Entity e) {
        if (e instanceof LivingEntity || Stills.holding(e) != null) return false;
        if (e instanceof Projectile shot && (shot.getOwner() == p || shot.getOwner() != null && Allies.allied(p, shot.getOwner()))) return false;
        return e.getDeltaMovement().lengthSqr() > .01 || e instanceof net.minecraft.world.entity.item.PrimedTnt;
    }

    /** One breath, out along two fingers. What is already in the way of it stops now; then it waits a moment for a blow. */
    static final class Breath extends CryoMoves.Busy {
        final boolean fan; int caught;
        Breath(ServerPlayer p, boolean fan) { super(p); this.fan = fan; }
        @Override protected boolean tick() {
            Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
            double reach = fan ? CryoGeometry.FAN : CryoGeometry.BREATH;
            for (Entity e : level.getEntities(p, new AABB(eye, eye.add(aim.scale(reach))).inflate(fan ? 4 : 2), e -> incoming(p, e))) {
                Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                double along = to.dot(aim), off = to.subtract(aim.scale(along)).length(), step = e.getDeltaMovement().length();
                if (along < -1 || along > reach + step || off > (fan ? 1.2 + along * CryoGeometry.FAN_ANGLE : 1.3) || !StyleHits.exposed(p, eye, e.getBoundingBox().getCenter())) continue;
                if (Stills.thing(p, e) != null) { caught++; if (!fan) return false; }
            }
            if (caught == 0 && com.jayptucker.heroesevolved.hydro.Waters.hold(p, reach)) { caught++; if (!fan) return false; }
            if (caught == 0) for (ServerPlayer q : level.getEntitiesOfClass(ServerPlayer.class, new AABB(eye, eye.add(aim.scale(reach))).inflate(2), q -> q != p && com.jayptucker.heroesevolved.team.Allies.allied(p, q) && com.jayptucker.heroesevolved.speed.SpeedService.active(q))) {
                // A friend running flat out: their speed stops here, and they don't. It is anybody's now.
                Vec3 to = q.getBoundingBox().getCenter().subtract(eye);
                if (to.dot(aim) < 0 || to.subtract(aim.scale(to.dot(aim))).length() > 1.6) continue;
                Stills.runner(p, q);
                caught++;
                break;
            }
            if (caught == 0 && !fan && age >= Press.HOLD && held(Move.BLAST)) { CryoBlastService.start(p, 1); return false; }
            return age < (fan ? 10 : CryoGeometry.BREATHES);
        }
        /** A blow from in front, before it lands. */
        boolean takes(LivingEntity from, float amount) {
            if (caught > 0 && !fan || CryoMoves.forward(p).dot(CryoMoves.flat(from.position().subtract(p.position()), p.getYRot())) < .2) return false;
            if (Stills.blow(p, p, from, amount) == null) return false;
            caught++;
            CryoMoves.pose(p, ArmPose.CRYO_PRISON, 10);
            if (!fan) stop();
            return true;
        }
    }
    private static boolean breath(ServerPlayer p, boolean fan) {
        CryoMoves.pose(p, ArmPose.CRYO_BREATH, CryoGeometry.BREATHES);
        CryoMoves.show(p, Piece.CRYO_BREATH, p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(fan ? CryoGeometry.FAN : CryoGeometry.BREATH)), fan ? 2 : 1, p);
        CryoMoves.sound(p, p.position(), SoundEvents.POWDER_SNOW_BREAK, .9F, fan ? .9F : 1.5F);
        Casts.start(new Breath(p, fan));
        return true;
    }

    /** A blow that has just missed them hangs where they were, still swinging. */
    static Still missed(ServerPlayer p, LivingEntity foe) {
        float amount = foe.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 3 : (float) foe.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Still s = Stills.blow(p, p, foe, amount);
        CryoMoves.pose(p, ArmPose.CRYO_PRISON, 10);
        if (s != null) CryoMoves.show(p, Piece.CRYO_BREATH, p.getEyePosition(), s.middle(), .7, p);
        return s;
    }

    /** Straight down: a floe catches their feet, and the fall is in it now. Their next jump off it has the fall in it. */
    private static boolean floe(ServerPlayer p) {
        Vec3 from = p.position();
        HitResult hit = p.level().clip(new net.minecraft.world.level.ClipContext(from, from.subtract(0, 24, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, p));
        float fell = p.fallDistance;
        BlockPos at = hit.getType() == HitResult.Type.BLOCK && from.y - hit.getLocation().y < 2.5 ? BlockPos.containing(hit.getLocation().subtract(0, .05, 0)) : BlockPos.containing(from.subtract(0, 1.1, 0));
        int top = (at.getY() + 1) * 2;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (Math.abs(x) + Math.abs(z) < 2) CryoBridge.lay(p, at.offset(x, 0, z), top, 100);
        StyleMotion.push(p, p.getDeltaMovement().multiply(.4, 0, .4));
        StyleMotion.cushion(p, 30);
        p.resetFallDistance();
        CryoMoves.pose(p, ArmPose.CRYO_GROUND, 12);
        CryoMoves.show(p, Piece.CRYO_FLOE, from.with(net.minecraft.core.Direction.Axis.Y, at.getY() + 1), from, 1.2, null);
        CryoMoves.sound(p, from, SoundEvents.GLASS_PLACE, 1, .8F);
        if (fell > 3) Casts.start(new CryoMoves.Chill(p) {
            boolean stood;
            @Override protected boolean tick() {
                if (p.onGround()) stood = true;
                // Off it goes again, two thirds as high as they came from.
                if (stood && !p.onGround() && p.getDeltaMovement().y > .1) {
                    StyleMotion.push(p, p.getDeltaMovement().multiply(1, 0, 1).add(0, Math.min(1.8, Math.sqrt(.16 * fell * .67) * 1.1), 0));
                    StyleMotion.cushion(p, 100);
                    CryoMoves.sound(p, p.position(), SoundEvents.GLASS_BREAK, 1, 1.1F);
                    return false;
                }
                return age < 100;
            }
        });
        return true;
    }

    /** Careful cold: the thing they look at, or else the ground. Nobody is touched by it. */
    private static boolean careful(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        Entity best = null; double least = 1.4;
        for (Entity e : p.level().getEntities(p, new AABB(eye, eye.add(aim.scale(CryoGeometry.BREATH))).inflate(2), e -> !(e instanceof LivingEntity) && !(e instanceof Projectile q && q.getOwner() == p))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double off = to.subtract(aim.scale(Math.max(0, to.dot(aim)))).length();
            if (off < least) { least = off; best = e; }
        }
        CryoMoves.pose(p, ArmPose.CRYO_BREATH, 12);
        CryoMoves.show(p, Piece.CRYO_BREATH, eye, best == null ? StyleHits.reach(p, eye, aim, CryoGeometry.BREATH) : best.position(), .6, p);
        CryoMoves.sound(p, eye, SoundEvents.POWDER_SNOW_STEP, 1, 1.6F);
        if (best != null && Stills.thing(p, best) != null) return true;
        var hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(aim.scale(CryoGeometry.BREATH)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, p));
        if (hit.getType() != HitResult.Type.BLOCK) return CryoMoves.refuse(p, "cryo.heroesevolved.nothing_there");
        TerrainFrost.blast(p.serverLevel(), hit, p);
        return true;
    }
}
