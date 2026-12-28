package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PanePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static com.jayptucker.heroesevolved.invisibility.ForceMoves.*;

/** Lens Shield: one flat palm, and a pane in front of it that nobody knows about. */
final class Lenses {
    private Lenses() {}
    static double wide(ServerPlayer p) { return ForceGeometry.PANE * (has(p, InvisibilitySkills.WIDE_LENS) ? ForceGeometry.WIDE : 1); }

    static boolean press(ServerPlayer p, Press how) {
        if (ForceHidden.gap(p)) return true;
        return switch (how) {
            case AIR -> steps(p);
            case SPRINT -> run(p);
            case SNEAK -> wall(p);
            case DODGE -> fist(p);
            default -> { Casts.start(new Hold(p)); yield true; }
        };
    }
    /** Pressed again while there's one in the hand: it's let go of. */
    static boolean again(ServerPlayer p) { return false; }

    /** Up at once. A tap leaves it standing there; hold it and it goes where they look. */
    static final class Hold extends Hands {
        final Pane pane;
        boolean umbrella;
        Hold(ServerPlayer p) {
            super(p);
            pane = Panes.put(new Pane(p, Pane.Kind.LENS, ForceGeometry.carriedAt(Pane.Kind.LENS, p, 1), p.getLookAngle(), wide(p), ForceGeometry.PANE_HIGH, most(p), 20 * 60));
            pose(p, ArmPose.FORCE_HOLD, 14);
            sound(p, p.getEyePosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.7F);
        }
        @Override protected boolean tick() {
            if (pane.gone) return false;
            if (!held(Move.LENS)) {
                Panes.end(pane, 0);
                if (age <= Press.HOLD && p.isAlive()) stand(p, pane);
                return false;
            }
            if (age <= Press.HOLD) return true;
            if (age % 10 == 0) pose(p, ArmPose.FORCE_HOLD, 16);
            if (!com.jayptucker.heroesevolved.energy.OverexertionService.drain(p, 3 * com.jayptucker.heroesevolved.ability.PowerBalance.costScale() / 20)) return false;
            ForceHidden.held(p, age);
            if (!umbrella && p.getXRot() < -55 && ForceHidden.umbrella(p)) return false;
            return true;
        }
        @Override protected void end() { if (!pane.gone) Panes.end(pane, 0); }
    }
    /** It stays where it was put, and what had been found of it is still found. */
    private static void stand(ServerPlayer p, Pane was) {
        Vec3 way = Vec3.directionFromRotation(Math.clamp(p.getXRot(), -50, 50), p.getYRot());
        Pane left = new Pane(p, Pane.Kind.WAIT, was.at().add(0, -.1, 0), way, was.width, was.height, was.found.most, ForceGeometry.PANE_TICKS);
        long now = Reserve.now(p);
        for (Found.Patch f : was.found.patches(now)) left.found.find(was.found.amount(now) / was.found.patches(now).size(), f.across(), f.up(), now);
        left.found.shrugged = was.found.shrugged;
        Panes.put(left);
    }
    /** A step under their feet; keep hold of it, and it goes on, twelve blocks, up if they look up. */
    private static boolean steps(ServerPlayer p) {
        for (Pane q : Panes.theirs(p, Pane.Kind.STEP)) Panes.end(q, 0);
        if (!Bridges.step(p)) return refuse(p, "invisibility.heroesevolved.no_room");
        pose(p, ArmPose.FORCE_STEPS, 12);
        Casts.start(new Out(p) {
            @Override protected boolean tick() {
                if (!held(Move.LENS)) return false;
                if (age < Press.HOLD) return true;
                if (level(p) >= 3) { for (Pane q : Panes.theirs(p, Pane.Kind.STEP)) Panes.end(q, 0); Bridges.bridge(p); }
                return false;
            }
        });
        return true;
    }
    /** They run behind it, and it knocks them flat. */
    private static boolean run(ServerPlayer p) {
        Pane pane = Panes.put(new Pane(p, Pane.Kind.RUN, ForceGeometry.carriedAt(Pane.Kind.RUN, p, 1), forward(p), wide(p), ForceGeometry.PANE_HIGH, most(p), ForceGeometry.RUN_TICKS));
        pose(p, ArmPose.FORCE_RUN, ForceGeometry.RUN_TICKS);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.3F);
        Casts.start(new Hands(p) {
            @Override protected boolean tick() {
                if (pane.gone) return false;
                Vec3 v = forward(p).scale(.42);
                if (p.onGround()) StyleMotion.push(p, new Vec3(v.x, p.getDeltaMovement().y, v.z));
                return age < ForceGeometry.RUN_TICKS;
            }
            @Override protected void end() { if (!pane.gone) Panes.end(pane, 0); }
        });
        return true;
    }
    /** Seven wide, four high, and it waits. */
    private static boolean wall(ServerPlayer p) {
        Vec3 at = spot(p, 20);
        if (at == null) return refuse(p, "invisibility.heroesevolved.no_room");
        Vec3 way = at.subtract(p.position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 2.5 ? forward(p) : way.normalize();
        if (at.distanceTo(p.position()) < 1.6) at = p.position().add(way.scale(1.6));
        Panes.put(new Pane(p, Pane.Kind.WALL, at.add(0, ForceGeometry.WALL_UP / 2, 0), way, ForceGeometry.WALL * (has(p, InvisibilitySkills.WIDE_LENS) ? 1.3 : 1), ForceGeometry.WALL_UP, most(p) * 1.5F, ForceGeometry.WALL_TICKS));
        pose(p, ArmPose.FORCE_SET, 16);
        sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.1F);
        return true;
    }
    /** Their fist finds it. */
    private static boolean fist(ServerPlayer p) {
        LivingEntity t = attacker(p, 6);
        if (t == null) return refuse(p, "invisibility.heroesevolved.nobody");
        Vec3 way = middle(t).subtract(p.getEyePosition()).multiply(1, 0, 1).normalize();
        Pane pane = Panes.put(new Pane(p, Pane.Kind.WAIT, p.position().add(0, 1.2, 0).add(way.scale(1.1)), way, wide(p), ForceGeometry.PANE_HIGH, most(p), ForceGeometry.PANE_TICKS / 2));
        pose(p, ArmPose.FORCE_SORE, 12);
        after(p, 3, () -> {
            if (!t.isAlive()) return;
            double k = Panes.nowhere(p, pane.clear());
            Panes.strike(pane, 5, t.getEyePosition(), t);
            ForceFieldService.hurt(p, t, (float) ((4 + tier(p)) * k));
            Sore.fist(p, t, 60);
            if (!Casts.boss(t)) ForceFieldService.throwAway(t, way.scale(.5).add(0, .15, 0));
        });
        return true;
    }
}
