package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.speed.TornadoWind;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/**
 * Scrapstorm, Aurora's first signature: an oval of aurora falls on the spot and fills (the warning), then every loose
 * iron thing, your Lodes and whoever is near whirl up in a column of ribbons that shreds what it holds and throws it
 * all out. The wind is the mod's one tornado ({@link TornadoWind}); a second press throws it early.
 */
public final class Scrapstorm extends Signatures.Run {
    public static final String MECHANIC = "scrapstorm";
    private final Vec3 at;
    private final Set<UUID> caught = new HashSet<>();
    private int lodes, throwAt = STORM_THROWS;

    private Scrapstorm(ServerPlayer p, int tier, Vec3 at) { super(p, tier); this.at = at; }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.AURORA); }

    public static boolean activate(ServerPlayer p, int tier) {
        LivingEntity foe = StyleHits.aimed(p, 18, 1);
        Vec3 aim = foe != null ? foe.position() : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 16);
        Vec3 at = StyleOps.ground(p.serverLevel(), aim.add(0, .4, 0));
        Scrapstorm storm = new Scrapstorm(p, tier, at);
        if (!Signatures.start(MECHANIC, storm)) return false;
        storm.lodes = Lodes.LODES.take(p, 8);
        pose(p, ArmPose.AURORA_CALL, STORM_GATHERS + 10);
        show(p, Piece.AURORA_SCRAPSTORM, at, at.add(0, 1, 0), STORM_RADIUS, null, storm.lodes);
        sound(p, at, SoundEvents.BEACON_ACTIVATE, 1.2F, .5F);
        return true;
    }

    @Override protected boolean tick() {
        if (age < STORM_GATHERS) return true;
        if (age < throwAt) {
            int built = age - STORM_GATHERS;
            // Iron comes from further off than blood does.
            for (Entity e : level.getEntities(player, new AABB(at, at).inflate(STORM_RADIUS * 1.6, 8, STORM_RADIUS * 1.6),
                    e -> Iron.loose(e) || e instanceof LivingEntity t && Casts.foe(player, t) && Iron.armoured(t) && !Casts.boss(t))) {
                Vec3 in = at.subtract(e.position()).multiply(1, 0, 1);
                if (in.length() > 3) { e.setDeltaMovement(e.getDeltaMovement().add(in.normalize().scale(.09))); e.hurtMarked = true; }
            }
            TornadoWind.blowTempest(player, level, at, Math.min(30, built + 6), 2.6F, STORM_RADIUS,
                    (float) AuroraField.damage(player, .4 + .05 * tier), false, caught, level.getGameTime());
            // The wind would lift them clean out of the top: they go round inside it, where the ribbons are.
            for (LivingEntity t : held()) {
                double over = t.getY() - at.y - STORM_LIFTS;
                Vec3 v = t.getDeltaMovement();
                if (over > 0 && v.y > -.1) { t.setDeltaMovement(v.x, Math.max(-.35, -.12 * over), v.z); t.hurtMarked = true; }
            }
            if (built % 20 == 0) for (LivingEntity t : held()) { AuroraField.magnetize(player, t); Pull.strip(player, t); }
            if (built % 12 == 0) sound(player, at, SoundEvents.CHAIN_HIT, 1.2F, .6F + player.getRandom().nextFloat() * .4F);
            if (built % 30 == 0) sound(player, at, SoundEvents.ELYTRA_FLYING, .5F, .7F);
            return true;
        }
        let();
        return false;
    }

    private List<LivingEntity> held() { return StyleHits.foes(player, at.add(0, 5, 0), STORM_RADIUS + 4).stream().filter(t -> caught.contains(t.getUUID())).toList(); }

    /** Everything it holds, out at once. */
    private void let() {
        show(player, Piece.AURORA_SCRAPBURST, at.add(0, 3, 0), at.add(0, 4, 0), STORM_RADIUS + 3, null, lodes);
        for (LivingEntity t : held()) {
            Vec3 out = t.position().subtract(at).multiply(1, 0, 1);
            out = out.lengthSqr() < .01 ? player.getLookAngle().multiply(1, 0, 1) : out;
            Casts.hurt(player, t, AuroraField.damage(player, 4 + .5 * tier));
            Casts.hurl(player, t, out.normalize().scale(1.35).add(0, .25, 0), AuroraField.damage(player, 2.5));
        }
        shake(player, at, 26, .5F, 9);
        sound(player, at, SoundEvents.GENERIC_EXPLODE.value(), 1, .7F);
        sound(player, at, SoundEvents.CHAIN_BREAK, 1.4F, .6F);
        Lodes.LODES.returned(player, lodes);
        show(player, Piece.AURORA_HOME, at.add(0, 3, 0), player.position(), Math.max(1, lodes), player);
    }

    @Override protected boolean press() {
        if (age <= STORM_GATHERS + 8) return false;
        throwAt = age;
        pose(player, ArmPose.AURORA_SLAM, 14);
        return true;
    }
    @Override protected void cancel() { Lodes.LODES.returned(player, lodes); show(player, Piece.AURORA_CUT, at, at, 1, null, -2); }
}
