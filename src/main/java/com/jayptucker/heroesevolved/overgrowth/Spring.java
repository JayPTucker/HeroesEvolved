package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * Picking: everything you have out within 32 blocks goes off, nearest first, as hard as it is old. Held, it isn't time
 * yet: spring itself runs out from the feet, and everything it reaches ages a ring at a time, until the key is let go.
 */
final class Spring {
    private Spring() {}

    static boolean press(ServerPlayer p, Press how) {
        List<Plant> crop = Garden.crop(p);
        switch (how) {
            case AIR -> { Casts.stop(p, Stomp.class); Casts.start(new Stomp(p)); }
            case SPRINT -> { Casts.stop(p, Passing.class); pose(p, ArmPose.OG_PASS, 16); Casts.start(new Passing(p)); }
            case SNEAK -> {
                // A bridge they look at is one of theirs too: it comes down.
                if (LivingBridge.pickLooked(p)) { pose(p, ArmPose.OG_PLUCK, 14); return true; }
                Plant one = Garden.looked(p, SPRING + 8);
                if (one == null) return false;
                pose(p, ArmPose.OG_PLUCK, 14);
                later(p, 4, () -> Garden.pick(one, Plant.Aim.of(p), 1));
            }
            case DODGE -> {
                LivingEntity foe = target(p, 12, how);
                Plant near = crop.stream().min(Comparator.comparingDouble(g -> g.distance(foe != null ? foe.position() : p.position()))).orElse(null);
                if (foe == null || near == null) { Casts.start(new Call(p)); return true; }
                pose(p, ArmPose.OG_PLUCK, 14);
                Garden.pick(near, Plant.Aim.at(p, foe), 1.15);
            }
            default -> { Casts.stop(p, Call.class); Casts.start(new Call(p)); }
        }
        return true;
    }

    /** The key is down: a tap picks it all; held, spring runs out along the ground first. */
    static final class Call extends Casts.Cast {
        private int rings;
        private boolean springing;
        private Vec3 from = Vec3.ZERO;
        Call(ServerPlayer p) { super(p, NewPowers.OVERGROWTH); pose(p, ArmPose.OG_GATHER, 12); }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.SPRING.key);
            if (!springing) {
                if (!held) { pick(p, SPRING); return false; }
                if (age < Press.HOLD) return true;
                springing = true; from = p.position();
                flag(p, SPRINGING, true);
                pose(p, ArmPose.OG_SPRING, 100);
                Vec3 at = ground(p, from.add(0, .3, 0));
                show(p, Piece.OG_SPRING, at, at.add(0, 1, 0), 1, null, 0);
                sound(p, from, SoundEvents.AZALEA_LEAVES_PLACE, 1.4F, .6F);
            }
            int since = age - Press.HOLD;
            if (!held || since > 80) { pick(p, SPRING); return false; }
            if (since % SPRING_AGE != 6) return true;
            double reach = sprung(since);
            List<Plant> old = Garden.crop(p).stream().filter(g -> !g.ripe() && g.distance(from) <= reach).toList();
            if (old.isEmpty()) return true;
            // One ring ages all of it by one age.
            if (!BARK.ring(p)) { if (rings == 0) say(p, "overgrowth.heroesevolved.bare"); return true; }
            rings++;
            for (Plant g : old) if (g.feed()) show(p, Piece.OG_FED, g.root, g.root.add(0, 1, 0), 1.2, null, g.stage());
            sound(p, from, SoundEvents.SPORE_BLOSSOM_PLACE, 1.2F, .8F + .2F * rings);
            return true;
        }
        @Override protected void end() { flag(p, SPRINGING, false); }
    }

    /** Everything within {@code radius}, nearest first, on the tick the pull runs out to it. */
    static int pick(ServerPlayer p, double radius) {
        List<Plant> crop = new ArrayList<>(Garden.crop(p).stream().filter(g -> g.distance(p.position()) <= radius || oneRoot(p)).toList());
        if (crop.isEmpty()) return 0;
        crop.sort(Comparator.comparingDouble(g -> g.distance(p.position())));
        pose(p, ArmPose.OG_PICK, 16);
        sound(p, p.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.2F, .7F);
        Vec3 from = p.position();
        for (Plant g : crop) {
            int in = 3 + (int) Math.min(18, g.distance(from) / RUNS);
            later(p, in, () -> Garden.pick(g, Plant.Aim.of(p), 1));
        }
        return crop.size();
    }

    /** Come down hard, and pick only what is near where you land. */
    static final class Stomp extends Casts.Cast {
        Stomp(ServerPlayer p) { super(p, NewPowers.OVERGROWTH); pose(p, ArmPose.OG_STOMP, 60); }
        @Override protected boolean tick() {
            if (age == 3) haul(p, p.getDeltaMovement().multiply(.6, 0, .6).add(0, -1.25, 0));
            if (age < 4 || !p.onGround() && !p.isInWater()) return age < 80;
            Vec3 at = ground(p, p.position().add(0, .3, 0));
            pose(p, ArmPose.OG_LANDED, 14);
            show(p, Piece.OG_LANDED, at, at.add(0, 1, 0), 5, null);
            sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 1.4F, .5F);
            shake(p, at, 10, .25F, 6);
            for (LivingEntity t : StyleHits.foes(p, at, 4)) { OvergrowthService.strike(p, t, damage(p, 3), at, .8); Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.35).add(0, .42, 0)); }
            for (Plant g : Garden.crop(p)) if (g.distance(at) <= 8) later(p, 1 + (int) (g.distance(at) / RUNS), () -> Garden.pick(g, Plant.Aim.of(p), 1));
            return false;
        }
        @Override protected void end() { StyleMotion.cushion(p, 40); }
    }

    /** One by one as you run past them. */
    static final class Passing extends Casts.Cast {
        private final Set<Plant> had = new HashSet<>();
        private int idle;
        Passing(ServerPlayer p) { super(p, NewPowers.OVERGROWTH); }
        @Override protected boolean tick() {
            for (Plant g : Garden.crop(p)) if (g.distance(p.position()) <= 4.5 && had.add(g)) {
                pose(p, ArmPose.OG_PASS, 12);
                Garden.pick(g, Plant.Aim.of(p), 1);
                idle = 0;
                break;
            }
            return ++idle < 60 && (p.isSprinting() || idle < 12);
        }
    }
}
