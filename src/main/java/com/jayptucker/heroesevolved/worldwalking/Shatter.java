package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Broken: the shards burst out of the bearer and stick in the ground round them. Nothing can be cut until they have walked
 * over every piece, or the pieces have crawled home by themselves.
 */
final class Shatter {
    /** Two hearts, when it wasn't on purpose. */
    static final float HURTS = 4;

    private Shatter() {}

    static void shatter(ServerPlayer p, boolean hurts) {
        if (hurts && WorldwalkingNodes.unbroken(p)) return;
        Casts.stop(p, DrawingCut.Cut.class);
        BrokenBlade.burst(p);
        sheathed(p);
        for (Seams.Seam s : Seams.of(p)) Seams.shut(s, true);
        pose(p, ArmPose.WW_BROKEN, 24);
        Vec3 heart = Shards.heart(p);
        show(p, Piece.WW_BREAK, heart, heart.add(0, 1, 0), 2.6, p, 0);
        sound(p, p.position(), SoundEvents.GLASS_BREAK, 1.6F, .45F);
        sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4F, .5F);
        shake(p, p.position(), 12, .35F, 8);
        SHARDS.allOut(p);
        SHARDS.broken(p);
        // Never the blow that kills: the blade is part of them.
        if (hurts && !p.isCreative()) { float take = Math.min(HURTS, p.getHealth() - 1); if (take > 0) { p.invulnerableTime = 0; p.hurt(p.damageSources().magic(), take); } }
        say(p, "worldwalking.heroesevolved.broken");
        Casts.stop(p, Pieces.class);
        Casts.start(new Pieces(p));
    }

    /** One stuck in the ground, drawn until it is taken up. */
    private static final class Stuck extends Casts.Cast {
        final Vec3 at;
        Stuck(ServerPlayer p, Vec3 at, int i) {
            super(p, NewPowers.WORLDWALKING);
            this.at = at;
            stands(Piece.WW_STUCK, at, Shards.BROKEN);
            show(p, Piece.WW_STUCK, at, Shards.heart(p), 1, null, i);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() { return age < Shards.BROKEN; }
    }

    private static final class Pieces extends Casts.Cast {
        private final List<Stuck> out = new ArrayList<>();
        Pieces(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            int n = SHARDS.count(p);
            double turn = p.getRandom().nextDouble() * Math.PI * 2;
            for (int i = 0; i < n; i++) {
                double a = turn + Math.PI * 2 * i / n, r = 2.3 + p.getRandom().nextDouble() * 1.9;
                Vec3 at = StyleOps.ground(level, p.position().add(Math.cos(a) * r, 1.2, Math.sin(a) * r));
                if (Math.abs(at.y - p.getY()) > 5) at = p.position().add(Math.cos(a) * 1.2, 0, Math.sin(a) * 1.2);
                out.add(Casts.start(new Stuck(p, at, i)));
            }
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            for (Stuck s : List.copyOf(out)) if (age > 12 && s.at.distanceToSqr(p.position()) < 1.9) take(s);
            // Left alone they crawl home, all at the end.
            if (age >= Shards.BROKEN - 14 && age % 2 == 0 && !out.isEmpty()) take(out.getFirst());
            return !out.isEmpty() && age < Shards.BROKEN;
        }
        private void take(Stuck s) {
            out.remove(s);
            s.stop();
            show(p, Piece.WW_HOME, s.at.add(0, .3, 0), s.at, 1, p, 7);
            sound(p, s.at, SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1 + .1F * (SHARDS.count(p) - out.size()));
        }
        @Override protected void end() {
            for (Stuck s : List.copyOf(out)) s.stop();
            SHARDS.whole(p);
            if (p.isAlive()) sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .6F, 1.7F);
        }
    }
}
