package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * Pull the Rug, the first signature: fingers under the edge of the ground as if it were a carpet. The pull takes
 * everyone's feet; the whip sends a wave as tall as a person down all twenty blocks of it. Jumping the wave beats it.
 */
public final class PullTheRug extends Signatures.Run {
    public static final String MECHANIC = "pull_the_rug";
    private final Vec3 edge, dir;
    private final double weight;
    private final Set<UUID> pulled = new HashSet<>(), thrown = new HashSet<>();

    private PullTheRug(ServerPlayer p, int tier) {
        super(p, tier);
        dir = StyleHits.level(p);
        edge = Ground.floor(level, p.position().add(dir.scale(1)).add(0, .6, 0), 3);
        weight = Load.weight(p);
    }

    public static boolean canUse(ServerPlayer p) {
        if (!NewPowers.wields(p, NewPowers.HEAVYWEIGHT) || Weights.WEIGHTS.spent(p)) return false;
        if (!p.onGround()) { say(p, "heavyweight.heroesevolved.ground"); return false; }
        return true;
    }
    public static boolean activate(ServerPlayer p, int tier) {
        PullTheRug run = new PullTheRug(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        pose(p, ArmPose.HEAVY_RUG, RUG_TICKS + 4);
        show(p, Piece.HEAVY_RUG, run.edge, run.edge.add(run.dir.scale(RUG_LENGTH)), RUG_HALF, p, (int) Math.min(15, run.weight));
        sound(p, run.edge, cue(PowerCue.CHARGE), 1.1F, .8F);
        return true;
    }

    /** How far down the rug {@code t} stands, or -1 when it isn't on it. */
    private double along(LivingEntity t) {
        Vec3 off = t.position().subtract(edge);
        double d = off.dot(dir);
        return d < -.4 || d > RUG_LENGTH + .5 || Math.abs(off.x * dir.z - off.z * dir.x) > RUG_HALF + t.getBbWidth() / 2 ? -1 : Math.max(0, d);
    }
    private double high(LivingEntity t) { return t.getY() - Ground.floor(level, t.position().add(0, .3, 0), 5).y; }

    @Override protected boolean tick() {
        player.setDeltaMovement(player.getDeltaMovement().multiply(.1, 1, .1));
        if (age == RUG_PULLS) {
            sound(player, edge, cue(PowerCue.IMPACT), 1.2F, .9F);
            shake(player, edge, 22, .4F, 8);
        }
        if (age >= RUG_PULLS && age < RUG_PULLS + 5) for (LivingEntity t : foes(player, edge.add(dir.scale(RUG_LENGTH / 2)), RUG_LENGTH / 2 + 4)) {
            if (along(t) < 0 || high(t) > .6 || !pulled.add(t.getUUID())) continue;
            // It goes out from under them, towards whoever pulled it.
            strike(player, t, damage(player, 2.5, weight), dir.scale(-1), weight);
            Casts.move(t, dir.scale(-.5).add(0, .12, 0));
            OneMore.down(player, t, t instanceof ServerPlayer ? 8 : RUG_WHIPS - RUG_PULLS + 4);
        }
        if (age == RUG_WHIPS) { sound(player, edge, cue(PowerCue.HEAVY), 1.6F, 1.05F); shake(player, edge, 26, .7F, 10); }
        if (age > RUG_WHIPS) {
            double crest = wave(age), was = wave(age - 1);
            Vec3 at = edge.add(dir.scale(Math.min(RUG_LENGTH, crest)));
            if (age % 4 == 0) { thud(player, at, 2); shake(player, at, 8, .35F, 4); }
            for (LivingEntity t : foes(player, at.add(0, .8, 0), RUG_HALF + 2.5)) {
                double d = along(t);
                if (d < 0 || d < was - .9 || d > crest + .7 || thrown.contains(t.getUUID())) continue;
                // Off the ground as it goes by, it goes by underneath.
                if (high(t) > .7) { thrown.add(t.getUUID()); continue; }
                thrown.add(t.getUUID());
                strike(player, t, damage(player, 7 + .8 * tier, weight), new Vec3(dir.x * .4, 1, dir.z * .4), weight + 1);
                Casts.hurl(player, t, dir.scale(.35).add(0, 1.02, 0), damage(player, 3, weight));
            }
        }
        return age < RUG_TICKS;
    }
}
