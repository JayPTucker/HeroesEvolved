package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/** Tall Tale: the giant out of the story everybody was told at bedtime. First there's only a boot. As they believe it, there's more. */
final class TallTale {
    private TallTale() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> hand(p);
            case SPRINT -> over(p);
            case SNEAK -> footsteps(p);
            case DODGE -> boot(p);
            default -> giant(p);
        };
    }

    static Lie giant(ServerPlayer p, Vec3 at, float yaw) {
        Lie l = new Lie(p, Shape.GIANT, at, yaw);
        l.state = has(p, "long_story") ? LONG : has(p, "short_story") ? WHOLE : 0;
        l.way = new Vec3(0, ceiling(p.level(), at, 22), 0);
        return l;
    }

    private static boolean giant(ServerPlayer p) {
        Lie l = giant(p, spot(p, 24), p.getYRot());
        // Its back is to the one telling it: it's looking at them.
        if (l.is(WHOLE)) { l.belief = 2; l.life = 60; }
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_TALL, 18);
        thump(p, l.at, .8F);
        if (l.is(WHOLE)) {
            // All of it at once, one stamp, the end.
            l.mover = () -> { if (l.age == 14 && !l.isTrue()) l.clap(); };
            return true;
        }
        Casts.start(new Telling(p, Move.TALL_TALE, l) {
            private Vec3 from, to;
            private float turn;
            @Override boolean begin() { flag(p, LEADING, true); l.state |= DRIVEN; step(); return true; }
            private void step() {
                from = l.at;
                Vec3 d = spot(p, 34).subtract(l.at).multiply(1, 0, 1);
                double far = Math.min(stride(l.state), d.length());
                turn = d.length() < .5 ? l.yaw : yaw(d);
                to = d.length() < .5 ? l.at : ground(p.level(), l.at.add(d.normalize().scale(far)), 3, 8, l.at.y);
                if (Math.abs(to.y - from.y) > 4) to = from;
            }
            @Override boolean hold(int held) {
                if (l.ended() || l.isTrue() || held > 240 || !OverexertionService.drain(p, .14)) return false;
                l.life = Math.max(l.life, l.age + 60);
                int at = held % STRIDE;
                if (at == 0) { l.at = to; thump(p, l.at, 1); step(); }
                double k = ease(at / (double) STRIDE);
                l.at = from.lerp(to, k);
                l.yaw = net.minecraft.util.Mth.approachDegrees(l.yaw, turn, 9);
                l.way = new Vec3(0, held % 10 == 0 ? ceiling(p.level(), l.at, 22) : l.way.y, 0);
                if (held % 10 == 1) pose(p, ArmPose.MIRAGE_LEAD, 14);
                return true;
            }
            /** Let go, and that step is the one that comes true. */
            @Override void released() {
                flag(p, LEADING, false);
                if (l.ended() || l.isTrue()) return;
                l.state &= ~DRIVEN;
                if (l.steps() > 0) l.clap(); else Lies.tell(l);
            }
        });
        return true;
    }
    static void thump(ServerPlayer p, Vec3 at, float how) {
        // Only the sound of it: nothing shakes until it's true.
        sound(p, at, SoundEvents.WARDEN_STEP, 1.6F * how, .5F);
    }

    /** Only its hand, coming down flat where they're going to land. */
    private static boolean hand(ServerPlayer p) {
        LivingEntity foe = aimed(p, 28);
        Vec3 at = foe != null ? ground(p.level(), foe.position(), 1, 8, foe.getY()) : spot(p, 24);
        Lie l = new Lie(p, Shape.HAND, at, p.getYRot());
        l.state = FALLING | (has(p, "long_story") ? LONG : 0);
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_SKY, 18);
        sound(p, at, SoundEvents.WARDEN_AMBIENT, .8F, .5F);
        return true;
    }

    /** It strides along over their head, a leg on each side. */
    private static boolean over(ServerPlayer p) {
        Lie l = giant(p, p.position(), p.getYRot());
        l.state |= WALKS; l.life = 100;
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_HERD, 18);
        l.mover = () -> {
            if (l.isTrue()) return;
            if (l.age % (STRIDE / 2) == 0) thump(p, l.at, .7F);
            boolean with = p.isAlive() && l.age < 80 && p.getDeltaMovement().horizontalDistanceSqr() < 9;
            if (!with) return;
            l.at = ground(p.level(), p.position(), 2, 8, p.getY());
            l.yaw = net.minecraft.util.Mth.approachDegrees(l.yaw, p.getYRot(), 10);
            if (l.age % 10 == 0) l.way = new Vec3(0, ceiling(p.level(), l.at, 22), 0);
            if (l.age == 14 && !l.watchers.isEmpty() && l.steps() < 1) l.surer(1 - l.belief);
        };
        return true;
    }

    /** Only its footsteps, coming nearer behind the trees. */
    private static boolean footsteps(ServerPlayer p) {
        LivingEntity foe = aimed(p, 32);
        Vec3 middle = foe != null ? foe.position() : spot(p, 24), way = foe != null ? Vec3.directionFromRotation(0, foe.getYHeadRot()).scale(-1) : StyleHits.level(p);
        Vec3 far = middle.add(way.scale(16)), near = middle.add(way.scale(5));
        Lie l = new Lie(p, Shape.STEPPING, ground(p.level(), far, 4, 12, middle.y), yaw(way.scale(-1)));
        l.life = 90; l.belief = 1;
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_HUSH, 16);
        thump(p, l.at, 1);
        CryWolf.hear(l, 24, 60);
        l.mover = () -> {
            if (l.isTrue() || l.age % 16 != 0 || l.age > 64) return;
            l.at = ground(p.level(), far.lerp(near, l.age / 64.0), 4, 12, middle.y);
            thump(p, l.at, 1 + l.age * .008F);
        };
        return true;
    }

    /** Its boot comes down between you and them. */
    private static boolean boot(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        Vec3 way = foe == null ? StyleHits.level(p) : foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        Vec3 mid = p.position().add(way.scale(1.8));
        Lie l = giant(p, mid, yaw(way));
        // Where it must stand for its right boot to come down there.
        Vec3 off = stamp(Vec3.ZERO, l.yaw, l.state);
        l.at = ground(p.level(), mid.subtract(off.x, 0, off.z), 2, 6, p.getY());
        l.way = new Vec3(0, ceiling(p.level(), l.at, 22), 0);
        l.belief = 1;
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_TALL, 14);
        thump(p, mid, 1.1F);
        if (foe != null && !Casts.boss(foe) && !(foe instanceof ServerPlayer)) StyleHits.away(foe, p.position(), way, .55, .1);
        return true;
    }
}
