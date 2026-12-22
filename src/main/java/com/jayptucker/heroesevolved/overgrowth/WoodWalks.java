package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.PlantPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * The Wood Walks: everything growing pulls its roots up and goes at whoever its planter looks at, slow and heavy, for
 * twelve seconds; then each stops where it stands, roots again, and is a tree. The older it was, the bigger it is.
 */
public final class WoodWalks extends Signatures.Run {
    public static final String MECHANIC = "wood_walks";
    private static final int MOST = 7;
    private final List<Strider> wood = new ArrayList<>();
    private LivingEntity at;

    private WoodWalks(ServerPlayer p, int tier) { super(p, tier); }

    public static boolean canUse(ServerPlayer p) { return !Wild.wooden(p); }
    public static boolean activate(ServerPlayer p, int tier) {
        WoodWalks run = new WoodWalks(p, tier);
        pose(p, ArmPose.OG_ARISE, 30);
        List<Plant> crop = new ArrayList<>(Garden.crop(p).stream().filter(g -> g.on == null || Garden.foe(p, g.on)).sorted(Comparator.comparingDouble(g -> -g.growth)).limit(MOST).toList());
        for (Plant g : crop) {
            Vec3 root = ground(p, g.kind == Kind.HEDGE ? along(g.path, .5).add(0, .5, 0) : g.root.add(0, .5, 0));
            double size = (g.stage() == 2 ? 1 : g.stage() == 1 ? .78 : .56) * (g.kind == Kind.TREE ? 1.25 : 1);
            g.wither(PlantPayload.QUIET);
            run.up(p, root, size);
        }
        if (crop.isEmpty()) run.up(p, aimed(p, 7, 3), 1.1);
        sound(p, p.position(), SoundEvents.ROOTED_DIRT_BREAK, 2, .4F);
        sound(p, p.position(), SoundEvents.WOOD_BREAK, 1.6F, .4F);
        shake(p, p.position(), 26, .45F, WALK_UP);
        return Signatures.start(MECHANIC, run);
    }
    private void up(ServerPlayer p, Vec3 root, double size) {
        Strider s = new Strider(p, root, size, this);
        wood.add(Garden.plant(s));
        show(p, Piece.OG_UPROOT, root, root.add(0, 1, 0), size, null);
    }

    @Override protected boolean tick() {
        if (age % 5 == 1) { LivingEntity seen = StyleHits.aimed(player, 40, 1.4); if (seen != null) at = seen; }
        if (at != null && !at.isAlive()) at = null;
        if (age < WALK_TICKS && wood.stream().anyMatch(s -> !s.isGone())) return true;
        for (Strider s : wood) if (!s.isGone()) s.settle();
        sound(player, player.position(), SoundEvents.ROOTED_DIRT_PLACE, 1.6F, .5F);
        return false;
    }
    @Override protected void cancel() { for (Strider s : wood) s.wither(0); }

    /** A tree on its roots. {@code off.x} is when it last began a swing, in its own ticks; {@code off.y} how far it has walked. */
    static final class Strider extends Plant {
        private static final double PACE = .15;
        private static final int SWING = 26, LANDS = 9;
        private final WoodWalks walk;
        private int swung = -100;
        private double walked;
        Strider(ServerPlayer p, Vec3 root, double size, WoodWalks walk) {
            super(p, Kind.STRIDER, root, StyleHits.level(p));
            this.size = size; this.walk = walk; growth = RIPE; off = new Vec3(-100, 0, 0);
        }
        @Override protected int stays() { return WALK_TICKS + 20; }
        @Override Vec3 heart() { return root.add(0, 3.2 * size, 0); }
        @Override protected List<AABB> body() { return List.of(new AABB(root, root).inflate(.6 * size, 0, .6 * size).expandTowards(0, 4.4 * size, 0)); }
        @Override protected boolean live() {
            if (age < WALK_UP) return true;
            LivingEntity foe = walk.at != null ? walk.at : StyleHits.foes(p, root, 18).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(root))).orElse(null);
            double reach = 2.9 * size + .6;
            LivingEntity near = StyleHits.foes(p, root.add(0, 1, 0), reach + 1).stream().filter(t -> flat(t.position(), root) < reach + t.getBbWidth() * .5).min(Comparator.comparingDouble(t -> t.distanceToSqr(root))).orElse(null);
            if (near != null && age - swung >= SWING) {
                swung = age; off = new Vec3(age, walked, 0);
                dir = near.position().subtract(root).multiply(1, 0, 1).normalize();
                tell();
                sound(p, root, SoundEvents.WOOD_STEP, 1.6F, .4F);
            }
            if (age - swung == LANDS) {
                Vec3 blow = root.add(dir.scale(reach * .55)).add(0, 1, 0);
                sound(p, blow, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, .5F);
                for (LivingEntity t : StyleHits.foes(p, blow, reach * .75)) {
                    OvergrowthService.strike(p, t, damage(p, 5 + 2.5 * size), root.add(0, 2, 0), 1.2);
                    Casts.hurl(p, t, StyleHits.right(dir).scale(.75).add(dir.scale(.3)).add(0, .36, 0), 3);
                }
                shake(p, blow, 10, .2F, 5);
            }
            if (foe == null || age - swung < LANDS + 5) return true;
            Vec3 way = foe.position().subtract(root).multiply(1, 0, 1);
            if (way.length() < reach * .7) return true;
            dir = way.normalize();
            Vec3 next = ground(p, root.add(dir.scale(PACE * (.8 + size * .3))).add(0, 1.1, 0));
            BlockPos over = BlockPos.containing(next.add(0, .6, 0));
            if (Math.abs(next.y - root.y) > 1.3 || !level.getBlockState(over).getCollisionShape(level, over).isEmpty()) return true;
            walked += flat(root, next);
            root = next;
            if (age % 4 == 0) { off = new Vec3(swung, walked, 0); tell(); }
            if (age % 14 == 0) { sound(p, root, SoundEvents.ROOTED_DIRT_STEP, 2, .5F); shake(p, root, 8, .1F, 4); }
            return true;
        }
        /** Roots again where it stands, and is a tree. */
        void settle() {
            Vec3 at = root;
            double was = size;
            wither(PlantPayload.QUIET);
            Tree tree = new Tree(p, at, dir, Math.min(1, was));
            tree.growth = was > .9 ? RIPE : GROWN;
            tree.counts = true;
            Garden.plant(tree);
        }
        @Override protected void strike(Aim aim, double k) {}
    }
}
