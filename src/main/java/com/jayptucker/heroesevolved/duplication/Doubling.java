package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * Doubling, the second signature: they start walking toward them, and with each step there are twice as many. Sixty-four,
 * shoulder to shoulder, and by now they are running. On the far side every pair folds into one, and they walk on, and
 * don't look back.
 */
public final class Doubling extends Signatures.Run {
    public static final String MECHANIC = "doubling";
    private final Vec3 from, way;
    private final Map<UUID, Integer> hit = new HashMap<>();

    private Doubling(ServerPlayer p, int tier) { super(p, tier); from = p.position(); way = StyleHits.level(p); }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.DUPLICATION) && !FullHouse.HOUSE.spent(p) && p.onGround(); }
    public static boolean activate(ServerPlayer p, int tier) {
        Doubling run = new Doubling(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        mine(p, ArmPose.DUP_WALKING, TIDE_ENDS);
        show(p, Piece.DUP_TIDE, run.from, run.from.add(run.way), 1, p, 0);
        return true;
    }

    @Override protected boolean tick() {
        // They walk in the middle of the front of it, and everything the front does the server does here.
        double next = front(age), step = next - front(age - 1);
        Vec3 want = way.scale(step);
        StyleMotion.push(player, new Vec3(want.x, player.onGround() ? -.08 : player.getDeltaMovement().y, want.z));
        player.setYRot(yaw(way));
        if (age % EACH == 0 && (age <= RUNS_FROM || age >= HALVES_FROM)) sound(player, player.position(), SoundEvents.BOOK_PAGE_TURN, 1 + .12F * age / EACH, age <= RUNS_FROM ? .6F + .02F * age : 1.6F - .01F * (age - HALVES_FROM));
        if (age % (age < RUNS_FROM ? 8 : 3) == 0) sound(player, player.position(), SoundEvents.GRASS_STEP, Math.min(2, .3F + tide(age) * .03F), .7F);
        if (age > EACH * 2 && age < HALVES_FROM + EACH) tramples();
        if (age == RUNS_FROM) shake(player, player.position(), 30, .4F, OVER);
        return age < TIDE_ENDS;
    }
    private void tramples() {
        Vec3 at = from.add(way.scale(front(age))).add(0, player.getY() - from.y, 0), right = StyleHits.right(way);
        double half = halfTide(age) + .4, deep = rows(age) * DEEP;
        boolean runs = age >= RUNS_FROM - EACH;
        for (LivingEntity t : StyleHits.foes(player, at.subtract(way.scale(deep * .5)).add(0, 1, 0), half + deep)) {
            Vec3 to = t.position().subtract(at);
            double ahead = to.dot(way), side = to.dot(right);
            // Whoever gets off to the side in time is missed by the edge of it.
            if (ahead > .9 + t.getBbWidth() * .5 || ahead < -deep || Math.abs(side) > half || Math.abs(to.y) > 3.5) continue;
            if (hit.getOrDefault(t.getUUID(), -100) > age - 7) continue;
            hit.put(t.getUUID(), age);
            StyleHits.hurt(player, t, (float) damage(player, (runs ? 3.6 : 2) + .55 * tier));
            Hands.fan(player, t, 1 + (age % 4), 5, 1, t.position().subtract(way));
            Casts.move(t, way.scale(runs ? .5 : .3).add(right.scale(side > 0 ? .05 : -.05)).add(0, .16, 0));
            if (runs) com.jayptucker.heroesevolved.newpower.Captives.hold(player, t, com.jayptucker.heroesevolved.newpower.Captives.How.HELD, 14);
            sound(player, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .7F);
        }
    }
}
