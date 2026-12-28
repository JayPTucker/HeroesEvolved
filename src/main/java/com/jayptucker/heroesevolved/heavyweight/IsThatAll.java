package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * Is That All?, the second signature: the ground gives up under them. It sags into a bowl and everything loose slides
 * down on top; for a moment there is only a heap, and then the heap stands up and all of it is thrown at once.
 */
public final class IsThatAll extends Signatures.Run {
    public static final String MECHANIC = "is_that_all";
    /** How near the middle somebody has to be when it closes to be in the heap. */
    private static final double HEAP = 3.4;
    private final Vec3 centre;
    private final double weight;
    private final int ground;
    private final List<LivingEntity> caught = new ArrayList<>();
    private int things;

    private IsThatAll(ServerPlayer p, int tier) {
        super(p, tier);
        centre = Ground.floor(level, p.position().add(0, .3, 0), 3);
        weight = Load.weight(p);
        ground = Block.getId(level.getBlockState(BlockPos.containing(centre.x, centre.y - .1, centre.z)));
    }

    public static boolean canUse(ServerPlayer p) {
        if (!NewPowers.wields(p, NewPowers.HEAVYWEIGHT) || Weights.WEIGHTS.spent(p)) return false;
        if (!p.onGround()) { say(p, "heavyweight.heroesevolved.ground"); return false; }
        return true;
    }
    public static boolean activate(ServerPlayer p, int tier) {
        IsThatAll run = new IsThatAll(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        pose(p, ArmPose.HEAVY_HEAP, HEAP_THROWS + 14);
        show(p, Piece.HEAVY_SAG, run.centre, run.centre.add(StyleHits.level(p)), HEAP_RADIUS, p, run.ground);
        sound(p, run.centre, cue(PowerCue.HEAVY), 1.6F, .75F);
        return true;
    }
    /** Under the heap nothing much reaches them. */
    static boolean buried(ServerPlayer p) {
        IsThatAll run = Signatures.get(MECHANIC, p);
        return run != null && run.age >= HEAP_CLOSES - 6 && run.age < HEAP_THROWS;
    }

    private double flat(Entity e) { return e.position().subtract(centre).horizontalDistance(); }

    @Override protected boolean tick() {
        player.setDeltaMovement(player.getDeltaMovement().multiply(0, 1, 0));
        if (age < HEAP_CLOSES) {
            double sag = sag(age);
            if (age % 6 == 0) { shake(player, centre, 20, .25F + .3F * (float) sag, 7); thud(player, centre, 3 * sag); }
            for (LivingEntity t : foes(player, centre, HEAP_RADIUS)) {
                if (Casts.boss(t) || t.getY() > centre.y + 2.5) continue;
                double d = flat(t);
                if (d < 1.2) { t.setDeltaMovement(t.getDeltaMovement().multiply(.3, 1, .3)); continue; }
                // Down the slope, faster the steeper it is; somebody who runs for the edge from the start gets out.
                Vec3 in = centre.subtract(t.position()).multiply(1, 0, 1).normalize();
                double pull = (t instanceof ServerPlayer ? .085 : .17) * sag;
                Casts.move(t, t.getDeltaMovement().multiply(.7, 1, .7).add(in.scale(pull)));
            }
            for (Entity e : level.getEntities(player, new AABB(centre, centre).inflate(HEAP_RADIUS, 2, HEAP_RADIUS), e -> e instanceof ItemEntity || e instanceof VehicleEntity)) {
                if (flat(e) < 1 || flat(e) > HEAP_RADIUS) continue;
                e.setDeltaMovement(e.getDeltaMovement().multiply(.8, 1, .8).add(centre.subtract(e.position()).multiply(1, 0, 1).normalize().scale(.12 * sag)));
                e.hurtMarked = true;
            }
            return true;
        }
        if (age == HEAP_CLOSES) {
            for (LivingEntity t : foes(player, centre, HEAP_RADIUS)) {
                if (flat(t) > HEAP + t.getBbWidth() / 2 || t.getY() > centre.y + 2.5) continue;
                strike(player, t, damage(player, 4, weight), new Vec3(0, -1, 0), weight);
                if (!Casts.boss(t)) caught.add(t);
            }
            things = level.getEntitiesOfClass(VehicleEntity.class, new AABB(centre, centre).inflate(HEAP, 2, HEAP)).size() + (int) Math.min(4, weight / 2);
            sound(player, centre, cue(PowerCue.IMPACT), 1.6F, .6F);
            shake(player, centre, 22, .8F, 10);
        }
        if (age < HEAP_THROWS) {
            // A heap, and nothing moves.
            for (LivingEntity t : caught) if (t.isAlive()) {
                Captives.hold(player, t, Captives.How.HELD, 6);
                double up = age < HEAP_STANDS ? .15 : .15 + (age - HEAP_STANDS) * .28;
                Vec3 want = centre.add(t.position().subtract(centre).multiply(1, 0, 1).normalize().scale(.9)).add(0, up, 0);
                com.jayptucker.heroesevolved.combat.StyleMotion.push(t, want.subtract(t.position()).scale(.4));
                t.resetFallDistance();
            }
            if (age == HEAP_STANDS) { sound(player, centre, cue(PowerCue.CHARGE), 1.4F, .7F); shake(player, centre, 20, .5F, 10); }
            return true;
        }
        out();
        return false;
    }

    private void out() {
        int n = caught.size() + things;
        Vec3 look = player.getLookAngle(), dir = StyleHits.level(player), to = Ground.floor(level, aim(player, 14).add(0, 1, 0), 16);
        if (to.distanceTo(centre) < 5) to = Ground.floor(level, centre.add(dir.scale(9)).add(0, 3, 0), 16);
        double blow = 7.5 + .9 * tier + 1.2 * Math.min(10, n);
        show(player, Piece.HEAVY_HEAP_OUT, player.getEyePosition(), to, Math.min(6, 3 + n * .3), null, ground);
        sound(player, centre, cue(PowerCue.HEAVY), 1.8F, 1.1F);
        shake(player, centre, 26, .9F, 11);
        int i = 0;
        for (LivingEntity t : caught) if (t.isAlive()) {
            Captives.free(t);
            double off = (i++ * .618 % 1 - .5) * .7;
            Vec3 way = dir.add(new Vec3(-dir.z, 0, dir.x).scale(off)).normalize();
            Casts.hurt(player, t, damage(player, blow * .55, weight));
            Casts.hurl(player, t, way.scale(1.25).add(0, .45 + Math.max(0, look.y) * .4, 0), damage(player, 5, weight));
        }
        Vec3 end = to;
        Casts.start(HeavyweightNodes.later(player, 8, () -> {
            dent(player, end, Math.min(6.5, 3.5 + n * .3), weight + n);
            for (LivingEntity t : foes(player, end, Math.min(6.5, 3.5 + n * .3))) {
                strike(player, t, damage(player, caught.contains(t) ? blow * .5 : blow, weight), new Vec3(0, -1, 0), weight + n);
                Casts.move(t, t.position().subtract(end).multiply(1, 0, 1).normalize().scale(.6).add(0, .4, 0));
            }
        }));
    }
    @Override protected void cancel() { for (LivingEntity t : caught) Captives.free(t, player); }
}
