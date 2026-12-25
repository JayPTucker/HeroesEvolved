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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/** Cry Wolf: something with teeth, where you don't want them to be. Held, you drive it like a sheepdog, and they go where it isn't. */
final class CryWolf {
    private static final int LONGEST = 200;
    private static final double RUNS = .34;

    private CryWolf() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> wings(p);
            case SPRINT -> cattle(p);
            case SNEAK -> hiss(p);
            case DODGE -> snake(p);
            default -> wolf(p);
        };
    }

    private static int kind(ServerPlayer p) { return has(p, "wolf_pack") ? PACK : has(p, "big_bad_wolf") ? BIG : 0; }

    /** A wolf at a place, looking at whoever is nearest. */
    static Lie wolf(ServerPlayer p, Vec3 at) {
        Lie l = new Lie(p, Shape.WOLF, at, 0);
        l.state = kind(p);
        LivingEntity foe = StyleHits.foes(p, at, 14).stream().min(java.util.Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).orElse(null);
        l.yaw = foe == null ? p.getYRot() : yaw(foe.position().subtract(at));
        l.mover = () -> prowls(l);
        return l;
    }
    /** It turns to whoever is nearest, head down, and that is all it needs to do. */
    private static void prowls(Lie l) {
        if (l.isTrue() || MirageNodes.onTheRoad(l)) return;
        LivingEntity foe = l.nearest(12);
        if (foe != null) l.face(foe.position(), 7);
    }

    private static boolean wolf(ServerPlayer p) {
        Lie l = Lies.tell(p, wolf(p, spot(p, 24)));
        if (l == null) return false;
        pose(p, ArmPose.MIRAGE_SHOW, 16);
        sound(p, l.at, SoundEvents.WOLF_GROWL, .8F, l.is(BIG) ? .6F : .85F);
        Casts.start(new Telling(p, Move.CRY_WOLF, l) {
            private int said;
            @Override boolean begin() { l.state |= DRIVEN; l.mover = null; flag(p, DRIVING, true); pose(p, ArmPose.MIRAGE_DRIVE, 12); Lies.tell(l); return true; }
            @Override boolean hold(int held) {
                if (l.ended() || l.isTrue() || held > LONGEST) return false;
                if (!OverexertionService.drain(p, .12)) return false;
                l.life = Math.max(l.life, l.age + 60);
                Vec3 to = spot(p, 28), d = to.subtract(l.at).multiply(1, 0, 1);
                double far = d.length();
                if (far > .5) {
                    Vec3 next = l.at.add(d.scale(Math.min(RUNS, far) / far));
                    double y = floor(p.level(), next.add(0, l.at.y - next.y, 0), 1.3, 3);
                    // It has to look like something running over the ground.
                    if (!Double.isNaN(y)) l.at = new Vec3(next.x, y, next.z);
                    l.face(to, 22);
                } else prowls(l);
                if (held % 10 == 0) pose(p, ArmPose.MIRAGE_DRIVE, 14);
                if (held - said > 50) { said = held; sound(p, l.at, SoundEvents.WOLF_GROWL, .7F, .9F); }
                return true;
            }
            @Override void released() { flag(p, DRIVING, false); if (!l.ended()) { l.state &= ~DRIVEN; l.mover = () -> prowls(l); Lies.tell(l); } }
        });
        return true;
    }

    /** Something with wings, from behind them: they are on their faces before they have looked. */
    private static boolean wings(ServerPlayer p) {
        LivingEntity foe = aimed(p, 32);
        Vec3 over = foe != null ? foe.position() : spot(p, 24);
        Lie l = new Lie(p, Shape.WINGS, over, p.getYRot() + 180);
        l.life = SWOOP + 6;
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_SKY, 18);
        sound(p, over, SoundEvents.PHANTOM_SWOOP, 1.5F, .6F);
        l.mover = () -> {
            if (l.age == SWOOP / 2 - 5 && l.steps() < 1 && !l.watchers.isEmpty()) l.surer(1 - l.belief);
            if (l.age != SWOOP / 2 - 1) return;
            sound(p, over, SoundEvents.PHANTOM_FLAP, 1.6F, .5F);
            for (LivingEntity t : StyleHits.foes(p, over, 7)) if (Belief.believes(t, l)) Balance.duck(p, t, FLAT);
        };
        return true;
    }

    /** A dozen cattle, and you in the middle of them. */
    private static boolean cattle(ServerPlayer p) {
        Vec3 ahead = StyleHits.level(p);
        Lie l = new Lie(p, Shape.CATTLE, p.position(), yaw(ahead));
        l.state = WALKS; l.life = 70;
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_HERD, 20);
        sound(p, l.at, SoundEvents.HORSE_GALLOP, 1.2F, .6F); sound(p, l.at, SoundEvents.COW_AMBIENT, 1.2F, .8F);
        l.mover = () -> {
            if (l.isTrue()) { run(l, .5); return; }
            boolean with = l.age <= HERD_TICKS && p.isAlive() && l.is(WALKS);
            if (with && l.age > 6 && !p.isSprinting()) { with = false; l.state &= ~WALKS; Lies.tell(l); }
            if (with) {
                Vec3 at = ground(p.level(), p.position().add(StyleHits.level(p).scale(.8)), 1.3, 5, p.getY());
                l.at = at; l.yaw = net.minecraft.util.Mth.approachDegrees(l.yaw, yaw(StyleHits.level(p)), 12);
            } else run(l, .38);
            // Nobody stops to think about a stampede.
            if (l.age == 10 && !l.watchers.isEmpty() && l.steps() < 1) l.surer(1 - l.belief);
            if (l.age % 12 == 0) sound(p, l.at, SoundEvents.HORSE_GALLOP, 1, .6F);
        };
        return true;
    }
    static void run(Lie l, double speed) {
        Vec3 next = l.at.add(l.ahead().scale(speed));
        l.at = ground(l.level, next, 1.4, 5, l.at.y);
    }

    /** A hiss right behind them. */
    private static boolean hiss(ServerPlayer p) {
        LivingEntity foe = aimed(p, 28);
        Vec3 at = foe == null ? spot(p, 24) : foe.position().add(Vec3.directionFromRotation(0, foe.getYHeadRot()).scale(-1.6));
        Lie l = new Lie(p, Shape.HISS, at, 0);
        l.life = 60; l.belief = 1;
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_HUSH, 14);
        sound(p, at, SoundEvents.CREEPER_PRIMED, 1.5F, 1);
        hear(l, 9, 36);
        return true;
    }
    /** Everyone who can hear it turns to look, and forgets what they were doing. */
    static void hear(Lie l, double radius, int ticks) {
        l.watch();
        for (LivingEntity t : StyleHits.foes(l.p, l.at, radius)) if (t instanceof Mob mob && Belief.believes(t, l)) turn(l.p, mob, l.at, ticks);
    }
    /** It turns to look at {@code at}, and for {@code ticks} that is all it does. */
    static void turn(ServerPlayer p, Mob mob, Vec3 at, int ticks) {
        if (Casts.boss(mob)) return;
        mob.setTarget(null);
        Casts.start(new Casts.Cast(p, com.jayptucker.heroesevolved.newpower.NewPowers.MIRAGE) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                if (!mob.isAlive() || mob.isRemoved()) return false;
                float now = net.minecraft.util.Mth.approachDegrees(mob.getYRot(), yaw(at.subtract(mob.position())), 36);
                mob.setYRot(now); mob.setYBodyRot(now); mob.setYHeadRot(now);
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(at.x, at.y + 1, at.z);
                if (age < ticks * .7 && mob.getTarget() != null) mob.setTarget(null);
                return age < ticks;
            }
        });
    }

    /** There's a snake round the arm that swung. */
    private static boolean snake(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null) foe = StyleHits.foes(p, p.position(), 5).stream().min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
        if (foe == null) return wolf(p);
        LivingEntity on = foe;
        Lie l = new Lie(p, Shape.SNAKE, on.position(), on.getYRot());
        l.on = on; l.life = 60; l.belief = 1;
        l.mover = () -> l.at = on.position();
        if (Lies.tell(p, l) == null) return false;
        pose(p, ArmPose.MIRAGE_POINT, 14);
        Balance.arm(on, 40);
        sound(p, on.position(), SoundEvents.CAT_HISS, 1, 1.4F);
        return true;
    }
}
