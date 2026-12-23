package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * Growing on Me (with a Heavyweight, {@code heavyweight/Load}): a tree goes on growing while it is carried, and so does its
 * weight, one, two, three, and four in blossom. Overgrowth plants it on top of what a friend holds up, or the friend pulls a
 * young one up by the roots. Swung or thrown it is the biggest thing they have, and it takes root where it comes down.
 *
 * <p>As enemies: a foe's tree won't be stolen. Its roots take hold of the thief, and it drinks from them until they buckle.
 *
 * <p>It is the same {@link Tree} all along: carried, its root is wherever the {@code HeftEntity} under it is, on both sides,
 * so nothing about it is sent while it moves.
 */
public final class GrowingOnMe {
    /** Ticks a thief has to put it down, and how long they are down for when they don't. */
    public static final int GRIPS = 60, BUCKLES = 50;

    private final Tree tree;
    private Load.Held held;
    private final boolean stolen;
    private final int since;

    private GrowingOnMe(Tree tree, boolean stolen) { this.tree = tree; this.stolen = stolen; since = tree.age; }

    // ---- Up it comes

    /** Overgrowth's Tree, looking at a friend with something in their hands: it goes in on top. */
    static boolean seed(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), end = StyleHits.reach(p, eye, p.getLookAngle(), 20);
        for (ServerPlayer f : p.serverLevel().players()) {
            if (f == p || !NewPowers.wields(f, NewPowers.HEAVYWEIGHT) || !Allies.allied(p, f) || Load.tool(f) == null) continue;
            if (f.getBoundingBox().inflate(.6).expandTowards(0, 1.4, 0).clip(eye, end).isEmpty()) continue;
            if (Load.room(f) < 1) { say(p, "overgrowth.heroesevolved.no_room"); return true; }
            for (Load.Held h : Load.of(f)) if (h.grows() != null) { say(p, "overgrowth.heroesevolved.growing_already"); return true; }
            pose(p, ArmPose.OG_RAISE, 18);
            Vec3 at = f.position().add(0, f.getBbHeight() + 1, 0);
            show(p, Piece.OG_SPROUT, at, at.add(0, 1, 0), .8, null);
            Tree tree = new Tree(p, at, StyleHits.level(p), .8);
            tree.state |= CARRIED;
            if (!up(f, tree, at)) return true;
            Garden.plant(tree);
            Together.found(p, NewPowers.OVERGROWTH, "growing_on_me");
            return true;
        }
        return false;
    }

    /** Take Hold on a tree of somebody's: up it comes by the roots. False when there is none in reach. */
    public static boolean lift(ServerPlayer h, double reach) {
        if (!Garden.any()) return false;
        Vec3 eye = h.getEyePosition(), end = StyleHits.reach(h, eye, h.getLookAngle(), reach + .6);
        Tree found = null;
        double least = Double.MAX_VALUE;
        for (Plant g : Garden.near(h.level(), h.position(), reach + 2)) {
            if (!(g instanceof Tree tree) || g.is(LEAN) || g.is(LIFT) || g.is(CARRIED)) continue;
            for (AABB box : g.body()) {
                AABB wide = box.inflate(.25);
                double d = wide.contains(eye) ? 0 : wide.clip(eye, end).map(at -> at.distanceToSqr(eye)).orElse(Double.MAX_VALUE);
                if (d < least) { least = d; found = tree; }
            }
        }
        if (found == null) return false;
        Tree tree = found;
        if (!Load.fits(h, weight(tree))) { h.displayClientMessage(net.minecraft.network.chat.Component.translatable("heavyweight.heroesevolved.full"), true); return true; }
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(h, ArmPose.HEAVY_HEAVE, 20);
        sound(h, tree.root, SoundEvents.ROOTED_DIRT_HIT, 1, .5F);
        Casts.start(new Casts.Cast(h, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < 8) return true;
                if (tree.isGone() || tree.is(CARRIED) || tree.root.distanceTo(p.position()) > reach + 3) return false;
                Vec3 root = tree.root;
                tree.state |= CARRIED;
                if (!up(p, tree, root)) { tree.set(CARRIED, false); return false; }
                show(tree.p, Piece.OG_SPROUT, root, root.add(0, 1, 0), 1.4, null);
                sound(p, root, SoundEvents.ROOTED_DIRT_BREAK, 1.4F, .5F);
                if (Garden.friend(tree.p, p)) Together.found(tree.p, NewPowers.OVERGROWTH, "growing_on_me");
                return false;
            }
        });
        return true;
    }

    private static boolean up(ServerPlayer h, Tree tree, Vec3 from) {
        boolean stolen = Garden.foe(tree.p, h);
        GrowingOnMe grows = new GrowingOnMe(tree, stolen);
        Load.Held held = Load.sprout(h, grows, weight(tree), from);
        if (held == null) return false;
        grows.held = held;
        tree.grows = grows;
        tree.on = h; tree.off = new Vec3(held.heft.getId(), 0, 0);
        tree.speed();
        tree.tell();
        if (stolen) {
            h.displayClientMessage(net.minecraft.network.chat.Component.translatable("heavyweight.heroesevolved.roots_grip"), true);
            sound(tree.p, from, SoundEvents.WOOD_PLACE, 1.2F, .5F);
        } else Together.found(h, NewPowers.HEAVYWEIGHT, "growing_on_me");
        return true;
    }

    // ---- While it is up there

    private static int weight(Tree tree) { return tree.growth >= RIPE && !tree.is(BARE) ? 4 : tree.growth >= GROWN ? 3 : tree.growth >= GROWN / 2.0 ? 2 : 1; }
    /** How far it reaches from its middle, swung or thrown. */
    public double reach() { return Math.clamp(tree.high() * .55, .7, 4); }

    /** Asked by the tree itself, every tick; its root is on whatever is under it. */
    void tick() {
        var heft = held.heft;
        if (heft.isRemoved()) { if (tree.is(CARRIED)) roots(tree.root); return; }
        tree.root = heft.middle(1).add(0, heft.half(), 0);
        if (heft.getVehicle() != held.owner) { if (tree.on != null) { tree.on = null; tree.speed(); tree.tell(); } return; }
        int weight = Math.min(weight(tree), held.weight() + Math.max(0, Load.room(held.owner)));
        if (weight > held.weight()) {
            Load.weigh(held, weight);
            sound(tree.p, held.owner.position(), SoundEvents.ROOTED_DIRT_PLACE, 1, .9F - .1F * weight);
            held.owner.displayClientMessage(net.minecraft.network.chat.Component.translatable(weight >= 4 ? "heavyweight.heroesevolved.in_blossom" : "heavyweight.heroesevolved.it_grew", weight), true);
        }
        if (!stolen) return;
        int had = tree.age - since;
        if (had % 10 == 0) { show(tree.p, Piece.TG_ROOTS, held.owner.position(), held.owner.position().add(0, 1, 0), Math.min(1, had / (double) GRIPS), held.owner, 14); sound(tree.p, held.owner.position(), SoundEvents.MANGROVE_ROOTS_PLACE, .8F, .6F); }
        if (had < GRIPS) return;
        ServerPlayer thief = held.owner;
        Load.drop(held);
        Load.buckles(thief, BUCKLES);
    }

    /** What held it is gone, or has come down: it takes root at {@code floor}. */
    public void roots(Vec3 floor) {
        if (tree.isGone() || !tree.is(CARRIED)) return;
        tree.root = ground(tree.p, floor.add(0, .5, 0));
        tree.on = null; tree.off = Vec3.ZERO; tree.grows = null;
        tree.set(CARRIED, false);
        tree.tell();
        tree.speed();
        show(tree.p, Piece.OG_SPROUT, tree.root, tree.root.add(0, 1, 0), 1.2 + tree.stage() * .6, null);
        sound(tree.p, tree.root, SoundEvents.ROOTED_DIRT_PLACE, 1.4F, .6F);
        for (LivingEntity f : Casts.friends(tree.p, tree.root, crown(tree.growth, tree.size) + 1, true)) if (tree.ripe()) Garden.mended(tree.p, f, 2, tree.heart());
    }
    /** It was picked, cut or burnt where it was: there is nothing up there any more. */
    void lost() { tree.grows = null; if (!held.heft.isRemoved()) { if (held.heft.getVehicle() == held.owner) Load.drop(held); else held.heft.discard(); } }
}
