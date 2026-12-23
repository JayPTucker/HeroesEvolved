package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.shade.Marks;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * Pushing Up Daisies (with a Shade, {@code shade/StayPut}): whoever Shade pulls right under in the shade of a friend's grown
 * tree is the tree's from then on. A flower comes up over them, twice as fast as it should since it drinks from them, and
 * picked it brings them up by the roots.
 *
 * <p>As enemies: a tree's shade is dark, so it is a Shade's way in like any other; but whoever goes under among its roots
 * ({@code shade/Under}) is caught by them.
 */
public final class PushingUpDaisies {
    /** How deep they go, what being pulled does, and how long a ripe one holds on to them. */
    private static final double DEEP = 1.3, PULLED = 11;
    private static final int KEEPS = 120;

    private PushingUpDaisies() {}

    /** Shade {@code p} has got {@code foe} right under. True if a friend's tree has them now, and Shade may let go. */
    public static boolean under(ServerPlayer p, LivingEntity foe) {
        ServerPlayer planter = Shelter.over(p.level(), foe.position());
        if (planter == null || planter == p || !Garden.friend(planter, p) || !Garden.foe(planter, foe) || Casts.boss(foe) || foe instanceof ServerPlayer) return false;
        for (Plant g : Garden.of(planter)) if (g instanceof Daisy && g.on == foe) return true;
        Garden.plant(new Daisy(planter, ground(planter, foe.position().add(0, .3, 0)), foe));
        Together.found(p, NewPowers.SHADE, "pushing_up_daisies");
        Together.found(planter, NewPowers.OVERGROWTH, "pushing_up_daisies");
        return true;
    }

    /** One flower, and whoever is under it. */
    static final class Daisy extends Plant {
        private boolean pulled;
        Daisy(ServerPlayer p, Vec3 root, LivingEntity foe) { super(p, Kind.DAISY, root, new Vec3(0, 1, 0)); on = foe; counts = false; }
        @Override Vec3 heart() { return root.add(0, .3, 0); }
        @Override protected List<AABB> body() { return List.of(new AABB(root, root).inflate(.35, 0, .35).expandTowards(0, 1.1, 0)); }
        @Override protected int stays() { return KEEPS; }
        @Override protected boolean lasts() { return false; }
        @Override protected boolean live() {
            if (!on.isAlive() || on.level() != level) return false;
            Captives.hold(p, on, Captives.How.HELD, 12);
            if (age % 4 == 1) Marks.SUNK.on(on, DEEP, 12);
            return true;
        }
        @Override protected void strike(Aim aim, double k) {
            LivingEntity t = on;
            if (t == null || !t.isAlive()) return;
            pulled = true;
            free(t);
            show(p, Piece.TG_PULLED, root, root.add(0, 1, 0), Math.max(.6, t.getBbHeight() * .5), t, stage());
            sound(p, root, SoundEvents.ROOTED_DIRT_BREAK, 1.4F, .5F);
            sound(p, root, SoundEvents.CAVE_VINES_PICK_BERRIES, 1, .7F);
            // Four blocks up, ripe; and no more than a stumble when it is only a shoot.
            Casts.hurl(p, t, new Vec3(0, .25 + .72 * Math.min(1, k), 0), damage(p, 3) * k);
            OvergrowthService.strike(p, t, damage(p, PULLED * k), root.add(0, -1, 0), 1);
        }
        private void free(LivingEntity t) { Marks.SUNK.off(t); Captives.free(t); }
        /** Cut, burnt or left too long: they are let go of, gently. */
        @Override protected void let() { if (pulled || on == null || !on.isAlive()) return; free(on); Casts.move(on, new Vec3(0, .42, 0)); }
    }

    // ---- As enemies

    /** Whether {@code q}, going under at {@code at}, is among a foe's roots: they are pushed up again and held there. */
    public static boolean roots(ServerPlayer q, Vec3 at) {
        ServerPlayer planter = Shelter.over(q.level(), at);
        if (planter == null || planter == q || !Garden.foe(planter, q)) return false;
        Captives.hold(planter, q, Captives.How.ROOTED, 30);
        show(planter, Piece.TG_ROOTS, at, at.add(0, 1, 0), 1, q, 34);
        sound(planter, at, SoundEvents.MANGROVE_ROOTS_PLACE, 1.2F, .5F);
        say(q, "shade.heroesevolved.among_roots");
        prick(planter, q, damage(planter, 3));
        return true;
    }

    /** How many flowers of {@code p}'s are up over somebody. */
    static long flowers(ServerPlayer p) { return Garden.of(p).stream().filter(g -> g instanceof Daisy).count(); }
}
