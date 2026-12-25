package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/** Here All Along: a place up to 96 blocks off. If nobody is looking at them, and nobody is looking there, they've been standing there all along. */
public final class HereAllAlong {
    static final int EVERY = 60;
    static final int COST = 12;
    private static final Map<UUID, Long> READY = new HashMap<>();

    private HereAllAlong() {}

    /** A double tap of Jump. False if it isn't theirs to do. */
    public static boolean go(ServerPlayer p) {
        if (!wields(p) || level(p) < ALONG_LEVEL || p.isPassenger() || p.isSpectator() || Shimmers.SHIMMERS.spent(p) || !com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p)) return false;
        long now = Reserve.now(p);
        Long ready = READY.get(p.getUUID());
        if (ready != null && now < ready && ready - now <= EVERY) return false;
        Vec3 to = place(p);
        if (to == null) { say(p, "mirage.heroesevolved.nowhere"); return false; }
        LivingEntity by = watched(p, to);
        if (by != null) { say(p, "mirage.heroesevolved.somebody_looking"); show(p, Piece.MIR_SEEN, by.getEyePosition(), by.getEyePosition().add(by.getLookAngle()), 1, by); return false; }
        if (!PlayerEnergyService.tryConsume(p, COST)) return false;
        READY.put(p.getUUID(), now + EVERY);
        Vec3 from = p.position();
        show(p, Piece.MIR_ALONG, from, to, 1, null);
        pose(p, ArmPose.MIRAGE_IDLE, 24);
        StyleHits.blink(p, to);
        sound(p, to, SoundEvents.AMETHYST_BLOCK_CHIME, .5F, .6F);
        return true;
    }

    /** Somewhere to stand, where they are looking. */
    private static Vec3 place(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(ALONG)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        if (hit.getType() == HitResult.Type.MISS) return null;
        Vec3 at = hit.getDirection().getAxis().isVertical() ? hit.getLocation() : hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.5));
        for (double up : new double[]{0, .6, 1.1, 2.1}) {
            Vec3 stand = ground(p.level(), at.add(0, up, 0), .3, 4, Double.NaN);
            if (Double.isNaN(stand.y)) continue;
            AABB box = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(stand);
            if (p.level().noCollision(p, box) && p.level().getFluidState(net.minecraft.core.BlockPos.containing(stand)).isEmpty() && p.level().getWorldBorder().isWithinBounds(stand.x, stand.z)) return stand;
        }
        return null;
    }

    /** Anyone else who has either place in front of their eyes, with nothing in the way. Friends count: they'd have seen too. */
    static LivingEntity watched(ServerPlayer p, Vec3 to) {
        for (Vec3 at : new Vec3[]{p.position().add(0, 1.2, 0), to.add(0, 1.2, 0)}) {
            for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(32), t -> t != p && t.isAlive() && (t instanceof Player pl ? !pl.isSpectator() : com.jayptucker.heroesevolved.newpower.Casts.foe(p, t)))) {
                Vec3 eye = t.getEyePosition(), d = at.subtract(eye);
                if (d.length() > 32 || d.length() > .5 && t.getViewVector(1).dot(d.normalize()) < .45) continue;
                if (t.isSleeping() || t.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS) || MirageNodes.gaveUp(t)) continue;
                if (p.level().clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, t)).getType() == HitResult.Type.MISS && !hidden(t, at)) return t;
            }
        }
        return null;
    }
    /** One of their own fronts in the way does as well as a wall. */
    private static boolean hidden(LivingEntity t, Vec3 at) {
        for (Lie l : Lies.in(t.level())) if (l.picture != null && Belief.believes(t, l) && l.picture.between(t.getEyePosition(), at)) return true;
        return false;
    }
    static void clear() { READY.clear(); }
}
