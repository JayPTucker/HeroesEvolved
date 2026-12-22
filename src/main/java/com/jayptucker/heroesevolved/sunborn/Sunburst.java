package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/**
 * Sunburst, Sunborn's second signature: the sun's disc opens behind you and a ring of lenses unfolds from it. A ring of
 * light closes on every foe you can see for two seconds, and then every lens fires at once. Breaking your sight of them
 * (or getting behind something) loosens the ring; a second press fires what has closed so far.
 */
public final class Sunburst extends Signatures.Run {
    public static final String MECHANIC = "sunburst";
    private static final int MOST = 12;
    private final Map<LivingEntity, Integer> seen = new LinkedHashMap<>();
    private boolean fire;

    private Sunburst(ServerPlayer p, int tier) { super(p, tier); }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.SUNBORN); }

    public static boolean activate(ServerPlayer p, int tier) {
        if (!Signatures.start(MECHANIC, new Sunburst(p, tier))) return false;
        pose(p, ArmPose.SUN_ARRAY, BURST_CLOSES + 6);
        show(p, Piece.SUN_ARRAY, p.position(), p.position().add(StyleHits.level(p)), 1, p, BURST_CLOSES);
        sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1.4F, .9F);
        return true;
    }

    /** Where lens {@code i} of the ring behind them stands (the art asks the same). */
    public static Vec3 lens(Vec3 feet, Vec3 facing, int i) {
        double a = Math.PI * 2 * i / MOST + .13;
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        return feet.add(facing.scale(-.9)).add(side.scale(Math.cos(a) * 2)).add(0, 1.5 + Math.sin(a) * 2, 0);
    }

    @Override protected boolean tick() {
        if (age % 2 == 0) {
            List<LivingEntity> sight = StyleHits.foes(player, player.position(), BURST_REACH).stream()
                    .filter(t -> Casts.centre(t).subtract(player.getEyePosition()).normalize().dot(player.getLookAngle()) > .35 && StyleHits.exposed(player, player.getEyePosition(), Casts.centre(t)))
                    .sorted(Comparator.comparingDouble(t -> t.distanceToSqr(player))).toList();
            for (LivingEntity t : sight) if (seen.size() < MOST || seen.containsKey(t)) seen.merge(t, 2, Integer::sum);
            for (LivingEntity t : seen.keySet()) if (t.isAlive()) show(player, Piece.SUN_SEAR, Casts.centre(t), Casts.centre(t).add(0, 1, 0), Math.max(1.2, t.getBbWidth() * 1.4), t, Math.min(100, seen.get(t) * 100 / BURST_CLOSES));
        }
        if (age % 10 == 0) sound(player, player.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, .7F + age * .02F);
        if (age < BURST_CLOSES && !fire) return true;
        pose(player, ArmPose.SUN_BLAST, 16);
        sound(player, player.position(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.6F, .9F);
        sound(player, player.position(), SoundEvents.TRIDENT_THUNDER.value(), .7F, 1.8F);
        shake(player, player.position(), 28, .5F, 9);
        List<LivingEntity> foes = seen.keySet().stream().filter(LivingEntity::isAlive).toList();
        Vec3 facing = StyleHits.level(player);
        for (int i = 0; i < MOST; i++) {
            Vec3 from = lens(player.position(), facing, i);
            if (foes.isEmpty()) { show(player, Piece.SUN_RAY, from, from.add(player.getLookAngle().scale(26)), .5, null, 100 + i); continue; }
            // With fewer foes than lenses, several fire at the same one, each for less.
            LivingEntity foe = foes.get(i % foes.size());
            int share = (MOST - i % foes.size() + foes.size() - 1) / foes.size();
            Vec3 at = Casts.centre(foe);
            show(player, Piece.SUN_RAY, from, at, .5, null, 100 + i);
            if (!StyleHits.exposed(player, player.getEyePosition(), at)) continue;
            double closed = Math.min(1, seen.get(foe) / (double) BURST_CLOSES);
            Casts.hurt(player, foe, damage(player, (8 + .6 * tier) * closed * (1 + .08 * (share - 1)) / share));
            com.jayptucker.heroesevolved.entropy.Places.lit(player, foe);
            if (i < foes.size()) { show(player, Piece.SUN_HALO_BURST, at, at.add(0, 1, 0), 2.2, foe); Casts.move(foe, at.subtract(player.position()).multiply(1, 0, 1).normalize().scale(.5).add(0, .2, 0)); }
        }
        return false;
    }

    @Override protected boolean press() { if (age < 12) return false; fire = true; return true; }
    @Override protected void cancel() { show(player, Piece.SUN_ARRAY, player.position(), player.position(), 1, player, -1); }
}
