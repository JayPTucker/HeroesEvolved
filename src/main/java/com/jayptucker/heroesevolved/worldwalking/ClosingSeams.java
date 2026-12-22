package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Closing Seams, the first signature: every shard leaves the bearer and cuts a cage of seams round a crowd. Whoever tries
 * to walk out through it is cut and turned back; then all of it slams shut at once and the shards fly home.
 */
public final class ClosingSeams extends Signatures.Run {
    public static final String MECHANIC = "closing_seams";
    private static final double REACH = 22;
    private final int shards = SHARDS.count(player), each = cageEach(shards);
    private final double radius = cage(shards);
    private final Vec3 centre;
    private final Seams.Seam[] seams = new Seams.Seam[shards * each];
    private final Set<UUID> inside = new HashSet<>();
    private final Map<UUID, Integer> turned = new HashMap<>();

    private ClosingSeams(ServerPlayer p, int tier, Vec3 centre) { super(p, tier); this.centre = centre; }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.WORLDWALKING) && !SHARDS.spent(p) && !Walk.walking(p) && !Exile.is(p); }

    /** The middle of the crowd the one they look at stands in; with nobody there, the ground they look at. */
    private static Vec3 crowd(ServerPlayer p) {
        LivingEntity foe = StyleHits.aimed(p, REACH, 1.4);
        if (foe == null) return StyleOps.ground(p.serverLevel(), aim(p, REACH).add(0, .6, 0));
        double r = cage(SHARDS.count(p));
        Vec3 sum = foe.position();
        int n = 1;
        for (LivingEntity t : StyleHits.foes(p, foe.position().add(0, 1, 0), r * 1.3)) if (t != foe && Math.abs(t.getY() - foe.getY()) < 3) { sum = sum.add(t.position()); n++; }
        Vec3 off = sum.scale(1.0 / n).subtract(foe.position()).multiply(1, 0, 1);
        // The one they meant stays well inside it.
        if (off.length() > r * .5) off = off.normalize().scale(r * .5);
        return StyleOps.ground(p.serverLevel(), foe.position().add(off).add(0, 1, 0));
    }

    public static boolean activate(ServerPlayer p, int tier) {
        ClosingSeams run = new ClosingSeams(p, tier, crowd(p));
        if (!Signatures.start(MECHANIC, run)) return false;
        run.begin();
        return true;
    }

    private void begin() {
        // Those already out in the world leave their seams for it; the rest leave from the heart.
        Vec3[] from = new Vec3[shards];
        java.util.Arrays.fill(from, Shards.heart(player));
        for (Seams.Seam s : Seams.of(player)) if (s.shard >= 0 && s.shard < shards) { from[s.shard] = s.pin(); Seams.shut(s, false); }
        SHARDS.allOut(player);
        draw(player);
        pose(player, ArmPose.WW_CAGE, CAGE_SLAMS + 12);
        for (int i = 0; i < shards; i++) show(player, Piece.WW_CAGE, from[i], centre, radius, player, i | shards << 4);
        sound(player, player.position(), SoundEvents.TRIDENT_RIPTIDE_2.value(), .8F, 1.2F);
        sound(player, centre, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .6F);
        for (LivingEntity t : StyleHits.foes(player, centre.add(0, 1, 0), radius + .5)) if (flat(t) < radius) inside.add(t.getUUID());
    }

    private double flat(LivingEntity t) { return t.position().subtract(centre).horizontalDistance(); }

    @Override protected boolean tick() {
        for (int j = 0; j < seams.length; j++) if (seams[j] == null && age >= cageCut(j / each, shards, j % each) + 1.5) cut(j);
        if (age < CAGE_SLAMS) {
            if (age >= CAGE_CUTS - 6) keep();
            return true;
        }
        slam();
        return false;
    }

    private void cut(int j) {
        Vec3 at = cageAt(centre, radius, j, seams.length), along = cageAlong(j, seams.length, each);
        seams[j] = Seams.open(player, at, along, CAGE_LENGTH, CAGE_WIDTH, false, j % each == each - 1 ? j / each : -1, CAGE_SLAMS - age + 20);
        seams[j].still = true;
        if (j % 2 == 0) sound(player, at, SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.3F);
        for (LivingEntity t : StyleHits.foes(player, at, CAGE_LENGTH / 2)) if (seams[j].distance(Casts.centre(t)) < .5 + t.getBbWidth() * .5) strike(player, t, damage(player, 1.5), centre.add(0, 1, 0));
    }

    /** Nobody walks out of it: the edges cut whoever tries and put them back. */
    private void keep() {
        for (LivingEntity t : StyleHits.foes(player, centre.add(0, 1, 0), radius + 2)) {
            double far = flat(t);
            if (far < radius - .55 - t.getBbWidth() * .3) { inside.add(t.getUUID()); continue; }
            if (!inside.contains(t.getUUID()) || Casts.boss(t)) continue;
            Vec3 in = centre.subtract(t.position()).multiply(1, 0, 1).normalize();
            Casts.move(t, in.scale(.3 + .25 * Math.min(2, far - radius + .55)).add(0, .1, 0));
            if (age - turned.getOrDefault(t.getUUID(), -100) < 8) continue;
            turned.put(t.getUUID(), age);
            strike(player, t, damage(player, 2), t.position().subtract(in).add(0, 1, 0));
        }
    }

    private void slam() {
        Set<UUID> struck = new HashSet<>();
        for (Seams.Seam s : seams) if (s != null) Seams.shut(s, true);
        for (LivingEntity t : StyleHits.foes(player, centre.add(0, 1.2, 0), radius + 2)) {
            if (flat(t) > radius + t.getBbWidth() * .5 + .2 || Math.abs(t.getY() - centre.y) > 4.5) continue;
            struck.add(t.getUUID());
            Vec3 c = Casts.centre(t);
            strike(player, t, damage(player, 9 + .8 * tier), nearest(c));
            // Every edge of the cage goes through them at once.
            for (int i = 0; i < 2; i++) answer(player, c.add(StyleHits.right(player.getLookAngle()).scale((i * 2 - 1) * t.getBbWidth() * .45)), new Vec3(i * 2 - 1, .3, .4), .55);
            Casts.move(t, centre.subtract(t.position()).multiply(1, 0, 1).scale(.12).add(0, .42, 0));
            SHARDS.mend(player);
        }
        for (int i = 0; i < shards; i++) {
            Seams.Seam s = seams[i * each + each - 1];
            Sheathe.fly(player, s == null ? centre.add(0, 1, 0) : s.pin(), i, struck, null);
        }
        sound(player, centre, SoundEvents.GLASS_BREAK, 2, .5F);
        sound(player, centre, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.6F, .5F);
        sound(player, centre, SoundEvents.TRIDENT_THUNDER.value(), .5F, 1.6F);
        shake(player, centre, 20, .5F, 9);
    }
    private Vec3 nearest(Vec3 to) {
        Vec3 best = centre.add(0, 1, 0);
        double least = Double.MAX_VALUE;
        for (Seams.Seam s : seams) if (s != null && s.at().distanceToSqr(to) < least) { least = s.at().distanceToSqr(to); best = s.at(); }
        return best;
    }

    @Override protected void cancel() {
        for (Seams.Seam s : seams) if (s != null) Seams.shut(s, false);
        SHARDS.allHome(player);
        show(player, Piece.WW_CAGE, centre, centre, radius, player, -1);
    }
}
