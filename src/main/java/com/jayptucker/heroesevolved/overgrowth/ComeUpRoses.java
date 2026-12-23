package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entropy.Ruin;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * Come Up Roses (with an Entropy, {@code entropy/Ruin}): rot is good soil. Whatever an Entropy has made old and somebody
 * breaks comes up again as roses, ripe already. A second and a half later each bursts, and that is a knock to whatever else
 * near it is old, which comes up as roses too, until nothing old is left. Nothing sound feels it.
 *
 * <p>As enemies: rot takes a plant through ripe on its way to dead, and its planter has that long to pick it.
 */
public final class ComeUpRoses {
    /** How near an Overgrowth has to be, ticks until a rose bursts by itself, how far, and how many there can be: from one break, and at once. */
    public static final double NEAR = 16, BURSTS = 3;
    public static final int FUSE = 30, FROM_ONE = 6, AT_ONCE = 16;

    private ComeUpRoses() {}

    /** Something old of {@code entropy}'s broke at {@code at}, {@code n} pieces of it, over {@code wide} blocks. */
    public static void ruin(ServerPlayer entropy, Vec3 at, int n, double wide) {
        ServerPlayer p = Together.near(entropy, NewPowers.OVERGROWTH, at, NEAR);
        if (p == null || p.level() != entropy.level()) return;
        long out = Garden.of(p).stream().filter(g -> g instanceof Rose).count();
        int most = (int) Math.min(Math.min(FROM_ONE, Math.max(1, n)), AT_ONCE - out);
        for (int i = 0; i < most; i++) {
            double a = i * 2.4 + p.getRandom().nextDouble(), r = i == 0 ? 0 : wide * Math.sqrt((i + .5) / most);
            Garden.plant(new Rose(p, entropy, ground(p, at.add(Math.cos(a) * r, .6, Math.sin(a) * r)), i * 2));
        }
        if (most <= 0) return;
        Together.found(p, NewPowers.OVERGROWTH, "come_up_roses");
        Together.found(entropy, NewPowers.ENTROPY, "come_up_roses");
    }

    static final class Rose extends Plant {
        private final ServerPlayer entropy;
        private final int fuse;
        Rose(ServerPlayer p, ServerPlayer entropy, Vec3 root, int later) { super(p, Kind.ROSE, root, new Vec3(0, 1, 0)); this.entropy = entropy; fuse = FUSE + later; counts = false; growth = RIPE; }
        @Override Vec3 heart() { return root.add(0, .8, 0); }
        @Override protected List<AABB> body() { return List.of(new AABB(root, root).inflate(.4, 0, .4).expandTowards(0, 1.1, 0)); }
        @Override protected boolean live() {
            if (age < fuse) return true;
            pick(new Aim(p, null, heart()), 1);
            return false;
        }
        /** Left alone it bursts where it is; picked, it goes where its planter looks first. */
        @Override protected void strike(Aim aim, double k) {
            Vec3 from = heart(), to = age >= fuse ? from : from.add(aim.at().subtract(from).normalize().scale(Math.min(12, aim.at().distanceTo(from))));
            int flies = (int) Math.ceil(to.distanceTo(from) / 1.6);
            if (flies > 0) show(p, Piece.TG_ROSE, from, to, 1, null, flies);
            Runnable bursts = () -> {
                show(p, Piece.TG_ROSE, to, to.add(0, 1, 0), BURSTS, null, 0);
                sound(p, to, SoundEvents.AZALEA_LEAVES_BREAK, 1.2F, 1.3F);
                sound(p, to, SoundEvents.DECORATED_POT_SHATTER, .5F, 1.5F);
                Ruin.knock(entropy, p, to, BURSTS);
            };
            if (flies <= 0) bursts.run(); else later(p, flies, bursts);
        }
    }

    // ---- As enemies

    /** Entropy's hand on a foe's plant: through ripe, and over. False when none is in reach. */
    public static boolean rot(ServerPlayer entropy, double reach) {
        if (!Garden.any()) return false;
        Vec3 eye = entropy.getEyePosition(), end = StyleHits.reach(entropy, eye, entropy.getLookAngle(), reach + .6);
        for (Plant g : Garden.near(entropy.level(), entropy.position(), reach + 3)) {
            if (!Garden.foe(g.p, entropy) || g.rots >= 0) continue;
            boolean met = false;
            for (AABB box : g.body()) met |= box.inflate(.2).contains(eye) || box.inflate(.2).clip(eye, end).isPresent();
            if (!met) continue;
            g.growth = Math.max(g.growth, RIPE);
            g.rots = FUSE;
            g.state |= ROTS;
            Garden.aged(g, 2);
            g.tell();
            say(g.p, "overgrowth.heroesevolved.rotting");
            sound(g.p, g.heart(), SoundEvents.COPPER_BULB_TURN_OFF, .8F, .6F);
            return true;
        }
        return false;
    }
}
