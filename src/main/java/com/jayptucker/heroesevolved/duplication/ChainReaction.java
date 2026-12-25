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
 * Chain Reaction, the first signature: they hold out a hand and one of them takes it, and holds out a hand. When there are
 * seven in the row they start to turn, and the whole line comes round like a gate off its hinges, the last of them flying.
 * On the last turn they let go.
 */
public final class ChainReaction extends Signatures.Run {
    public static final String MECHANIC = "chain_reaction";
    private final Vec3 centre, way;
    private final Map<UUID, Integer> hit = new HashMap<>();
    private double was;

    private ChainReaction(ServerPlayer p, int tier) { super(p, tier); centre = p.position(); way = StyleHits.level(p); }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.DUPLICATION) && !FullHouse.HOUSE.spent(p) && p.onGround(); }
    public static boolean activate(ServerPlayer p, int tier) {
        ChainReaction run = new ChainReaction(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        mine(p, ArmPose.DUP_CHAIN, CHAIN_GOES + 10);
        show(p, Piece.DUP_CHAIN, run.centre, run.centre.add(run.way), 1, p, 0);
        sound(p, run.centre, SoundEvents.BOOK_PAGE_TURN, 1.6F, .9F);
        return true;
    }

    @Override protected boolean tick() {
        if (age <= CHAIN_LINE) {
            StyleMotion.push(player, new Vec3(0, Math.min(0, player.getDeltaMovement().y), 0));
            if (age % 2 == 0) sound(player, centre.add(way.scale(age * .55)), SoundEvents.BOOK_PAGE_TURN, 1.2F, .9F + age * .04F);
            return true;
        }
        if (age <= CHAIN_GOES) {
            // They are the hinge: everything else goes round them, and they are not to be moved off it.
            StyleMotion.push(player, new Vec3((centre.x - player.getX()) * .3, Math.min(0, player.getDeltaMovement().y), (centre.z - player.getZ()) * .3));
            StyleMotion.brace(player, 4);
            double now = chain(age);
            sweep(now);
            if (age % 6 == 0) sound(player, chained(centre, way, CHAIN - 1, age), SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, .5F + .5F * (age - CHAIN_LINE) / CHAIN_SPINS);
            was = now;
            if (age == CHAIN_GOES) { sound(player, centre, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.6F, .6F); shake(player, centre, 20, .5F, 8); mine(player, ArmPose.DUP_LET_GO, 16); }
            return true;
        }
        // Let go: the whole line of them goes straight on, whichever way it was going.
        double gone = (age - CHAIN_GOES) * .8;
        Vec3 out = turned(way, chain(CHAIN_GOES)), on = StyleHits.right(out);
        for (int i = 2; i < CHAIN; i++) for (LivingEntity t : StyleHits.foes(player, centre.add(out.scale(LINK * (i + 1))).add(on.scale(gone * (i + 2) / (double) CHAIN)).add(0, 1, 0), 1.5)) blow(t, on, 3);
        return age < CHAIN_ENDS;
    }

    private void sweep(double now) {
        double reach = chainReach() + .8;
        for (LivingEntity t : StyleHits.foes(player, centre.add(0, 1, 0), reach + 1)) {
            Vec3 to = t.position().subtract(centre).multiply(1, 0, 1);
            double far = to.length();
            if (far > reach + t.getBbWidth() * .5 || Math.abs(t.getY() - centre.y) > 3.4) continue;
            double at = Math.atan2(way.x * to.z - way.z * to.x, way.x * to.x + way.z * to.z), pad = Math.min(1, (.7 + t.getBbWidth() * .5) / Math.max(1, far));
            double behind = Math.IEEEremainder(at - now + .045 * far / LINK, Math.PI * 2);
            if (behind > pad || behind < -(now - was) - pad) continue;
            Vec3 along = StyleHits.right(to.normalize());
            blow(t, along.add(to.normalize().scale(.35)), 1 + (int) (age / 14));
        }
    }
    private void blow(LivingEntity t, Vec3 along, int k) {
        if (hit.getOrDefault(t.getUUID(), -100) > age - 11) return;
        hit.put(t.getUUID(), age);
        StyleHits.hurt(player, t, (float) damage(player, 2.7 + .55 * tier));
        Hands.fan(player, t, Math.min(CHAIN, 2 + k), CHAIN, 1.1, t.position().subtract(along));
        Casts.hurl(player, t, along.normalize().scale(.8 + .14 * k).add(0, .3, 0), damage(player, 3));
        sound(player, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .8F);
    }
}
