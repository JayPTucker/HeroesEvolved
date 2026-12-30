package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Earth Stamp, six ways: the foot comes down, and the ground shuts. */
final class Stamps {
    /** Whoever has had the ground dropped under them, and until when their next blow goes over. */
    private static final Map<UUID, Long> OVER = new HashMap<>();

    private Stamps() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> dent(p);
            case SPRINT -> strides(p);
            case SNEAK -> gently(p);
            case DODGE -> drop(p);
            default -> stamp(p);
        };
    }

    private static void foot(ServerPlayer p, double width) {
        GeoMoves.pose(p, ArmPose.EARTH_STOMP, 14);
        GeoMoves.show(p, Piece.EARTH_STAMP, p.position(), p.position(), width, p, DensityService.footing(p));
        GeoMoves.sound(p, p.position(), SoundEvents.ROOTED_DIRT_PLACE, .8F, .6F);
    }

    // ---- Tap and hold

    /** The nearest hole shuts (one with somebody in it before one without); held, so do all the rest, one after another. */
    static final class Stamp extends GeoMoves.Heave {
        private final List<Pits.Pit> next = new ArrayList<>();
        private boolean all;
        Stamp(ServerPlayer p) {
            super(p);
            Pits.Pit pit = Pits.nearest(p);
            foot(p, GeoGeometry.SHOVE);
            if (pit != null) Pits.shut(pit, Pits.How.HARD, GeoGeometry.WARN);
        }
        @Override protected boolean tick() {
            if (age == GeoGeometry.FOOT) land();
            if (age == Press.HOLD) {
                if (!held(GeoMoves.Move.STAMP)) return false;
                next.addAll(Pits.open(p).stream().filter(k -> !k.kept && k.away(p.position()) <= GeoGeometry.NEAREST).sorted(Comparator.comparingDouble(k -> k.away(p.position()))).toList());
                all = true;
                if (next.isEmpty()) return false;
                GeoMoves.pose(p, ArmPose.EARTH_SLAM, 16);
            }
            if (!all) return age < Press.HOLD;
            if ((age - Press.HOLD) % GeoGeometry.EACH == 0) {
                Pits.shut(next.remove(0), Pits.How.HARD, GeoGeometry.WARN);
                GeoMoves.sound(p, p.position(), SoundEvents.DEEPSLATE_BREAK, .8F, .5F + .05F * (age - Press.HOLD) / GeoGeometry.EACH);
            }
            return !next.isEmpty();
        }
        /** The foot itself is worth something: whoever is right there goes back a step, and into whatever is behind them. */
        private void land() {
            Vec3 at = p.position();
            for (LivingEntity t : StyleHits.foes(p, at, GeoGeometry.SHOVE)) {
                if (DensityService.embedded(t)) continue;
                StyleHits.hurt(p, t, GeoMoves.damage(p, 2));
                if (!Casts.boss(t)) StyleHits.away(t, at, GeoMoves.forward(p), .7, .22);
            }
            CameraShakePayload.sendAround(level, at, GeoGeometry.SHOVE + 4, .35F, 5);
            GeoMoves.sound(p, at, SoundEvents.DEEPSLATE_BREAK, 1, .55F);
        }
    }
    private static boolean stamp(ServerPlayer p) { Casts.start(new Stamp(p)); return true; }

    // ---- In the air

    /** Down, and the ground dents under them, four blocks wide, with whoever was there in it. */
    private static boolean dent(ServerPlayer p) {
        GeoMoves.pose(p, ArmPose.EARTH_SLAM, 20);
        StyleMotion.push(p, new Vec3(p.getDeltaMovement().x * .5, -1.4, p.getDeltaMovement().z * .5));
        StyleMotion.cushion(p, 80);
        Casts.start(new GeoMoves.Busy(p) {
            @Override protected boolean tick() {
                p.resetFallDistance();
                if (!p.onGround() && age < 60) return true;
                Vec3 at = p.position();
                BlockState ground = DensityService.footing(p);
                for (LivingEntity t : StyleHits.foes(p, at, GeoGeometry.DENT + 1.2)) {
                    StyleHits.hurt(p, t, GeoMoves.damage(p, 5));
                    if (!Casts.boss(t)) StyleHits.shove(t, new Vec3(0, .1, 0));
                }
                if (ground != null) Pits.open(p, GeoGeometry.disc(p.blockPosition().below(), GeoGeometry.DENT), 1, 1);
                GeoMoves.show(p, Piece.EARTH_STAMP, at, at, GeoGeometry.DENT + 1, p, ground);
                GeoMoves.dust(level, ground, at, 30, GeoGeometry.DENT * .6);
                GeoMoves.pose(p, ArmPose.EARTH_STANCE, 10);
                GeoMoves.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .8F, .6F);
                CameraShakePayload.sendAround(level, at, 14, .5F, 7);
                return false;
            }
        });
        return true;
    }

    // ---- On the run

    /** Each footfall kicks a stone up out of the ground ahead, and the prints join up behind. */
    private static boolean strides(ServerPlayer p) {
        foot(p, 1.6);
        Casts.start(new GeoMoves.Heave(p) {
            Pits.Pit trail;
            BlockPos last;
            @Override protected boolean tick() {
                if (!p.isSprinting() && age > 6) return false;
                if (age % GeoGeometry.STRIDE != 1) return age < GeoGeometry.STRIDES;
                Vec3 fwd = GeoMoves.forward(p);
                BlockPos at = Pits.top(level, BlockPos.containing(p.position().add(fwd.scale(1.6))).below(), 2, GeoMoves.has(p, GeoNodes.METAL));
                if (at == null) return true;
                Rocks.Rock r = new Rocks.Rock(p, Slab.one(level, level.getBlockState(at), Vec3.atBottomCenterOf(at.above()).add(0, .3, 0), .5F, 1), Rocks.Kind.KICKED, null);
                LivingEntity foe = StyleHits.aimed(p, 14, 1.5);
                Vec3 way = foe == null ? fwd.scale(12) : Casts.centre(foe).subtract(r.at());
                Rocks.send(r, way.normalize().scale(1.2).add(0, .12 + way.length() * .012, 0));
                GeoMoves.sound(p, r.at(), SoundEvents.GRAVEL_BREAK, 1, .7F);
                // The print opens once they are off it.
                BlockPos print = last;
                last = at;
                if (print != null) {
                    if (trail == null || !trail.open() && trail.state() != Pits.State.WARNED) trail = Pits.open(p, List.of(print), 1, 2);
                    else Pits.more(trail, print);
                }
                return true;
            }
        });
        return true;
    }

    // ---- Gently, and right after a dodge

    private static boolean gently(ServerPlayer p) {
        Pits.Pit pit = Pits.looked(p, 24);
        if (pit == null || pit.kept) pit = Pits.nearest(p);
        if (pit == null) return GeoMoves.refuse(p, "geo.heroesevolved.no_hole");
        GeoMoves.pose(p, ArmPose.DENSITY_CLOSE, 14);
        Pits.shut(pit, Pits.How.GENTLY, GeoGeometry.WARN);
        return true;
    }
    /** The ground under whoever missed drops half a block, and what they swing next goes over the top. */
    private static boolean drop(ServerPlayer p) {
        LivingEntity foe = GeoMoves.attacker(p, 10);
        if (foe == null) return stamp(p);
        foot(p, 1.6);
        if (DensityService.embed(foe, p, GeoGeometry.DIPPED, false, .5 / foe.getBbHeight())) {
            Vec3 at = DensityService.surfaceOf(foe);
            GeoMoves.show(p, Piece.EARTH_SHACKLE, at, at, foe.getBbWidth(), foe, EarthGeometry.earthUnder(foe.level(), at, true));
        }
        OVER.put(foe.getUUID(), foe.level().getServer().overworld().getGameTime() + GeoGeometry.OVERHEAD);
        StyleHits.hurt(p, foe, GeoMoves.damage(p, 3));
        return true;
    }
    /** Whether this blow of theirs goes over everybody's head. */
    static boolean over(LivingEntity t, long now) { return OVER.getOrDefault(t.getUUID(), -1000L) >= now && OVER.remove(t.getUUID()) != null; }
    static void clear() { OVER.clear(); }
}
