package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/**
 * Pole Shift, Aurora's second signature: the ground's light turns red, then green as it flips, and the field under everything within twenty
 * blocks turns with them. Foes and iron are thrown up and hang; shots in flight go back the way they came. A second
 * press (or its end) turns it back, and it all comes down.
 */
public final class PoleShift extends Signatures.Run {
    public static final String MECHANIC = "pole_shift";
    private final Vec3 at;
    private final Map<LivingEntity, Vec3> up = new HashMap<>();
    private final Set<Integer> turned = new HashSet<>();
    private int slam = SHIFT_SLAMS;

    private PoleShift(ServerPlayer p, int tier) { super(p, tier); at = StyleOps.ground(p.serverLevel(), p.position().add(0, .2, 0)); }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.AURORA); }

    public static boolean activate(ServerPlayer p, int tier) {
        PoleShift shift = new PoleShift(p, tier);
        if (!Signatures.start(MECHANIC, shift)) return false;
        pose(p, ArmPose.AURORA_CALL, SHIFT_HANGS);
        show(p, Piece.AURORA_SHIFT, shift.at, shift.at.add(0, 1, 0), SHIFT_RADIUS, null, 0);
        sound(p, shift.at, SoundEvents.BEACON_POWER_SELECT, 1.4F, .5F);
        return true;
    }

    @Override protected boolean tick() {
        if (age < SHIFT_FLIPS) return true;
        // Shots in the air turn round for as long as it is over.
        for (Projectile shot : Shots.near(player, at.add(0, 2, 0), SHIFT_RADIUS)) if (turned.add(shot.getId())) {
            Shots.turn(shot, shot.getDeltaMovement().scale(-1).add(0, .05, 0), player);
            Shots.counted(player, shot);
            show(player, Piece.AURORA_RIPPLE, shot.position(), shot.position().add(0, 1, 0), 1, null);
        }
        if (age == SHIFT_FLIPS) {
            shake(player, at, 36, .55F, 12);
            sound(player, at, SoundEvents.TRIDENT_THUNDER.value(), .8F, .6F);
            for (Entity e : level.getEntities(player, new AABB(at, at).inflate(SHIFT_RADIUS, 6, SHIFT_RADIUS), Iron::loose)) { e.setDeltaMovement(0, 1.1, 0); e.hurtMarked = true; }
        }
        if (age < slam) {
            for (LivingEntity t : StyleHits.foes(player, at.add(0, 2, 0), SHIFT_RADIUS)) if (!up.containsKey(t) && up.size() < 32) {
                double reach = SHIFT_HEIGHT * (.75 + .25 * Math.min(1, Iron.grip(t)));
                while (reach > 1 && !level.noCollision(t, t.getBoundingBox().expandTowards(0, reach, 0))) reach -= 1;
                up.put(t, t.position().add(0, reach, 0));
                Casts.hurt(player, t, AuroraField.damage(player, 2));
            }
            if (age % 4 == 0) for (Map.Entry<LivingEntity, Vec3> e : up.entrySet()) {
                Captives.Captive c = e.getKey().isAlive() ? Captives.hold(player, e.getKey(), Captives.How.HUNG, 14) : null;
                if (c != null) c.at = e.getValue().add(0, Math.sin((age + e.getKey().getId()) * .12) * .35, 0);
            }
            return true;
        }
        if (age == slam) {
            pose(player, ArmPose.AURORA_SLAM, 16);
            show(player, Piece.AURORA_SHIFT, at, at.add(0, 1, 0), SHIFT_RADIUS, null, 1);
            sound(player, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.4F, .5F);
        }
        if (age < slam + 6) {
            for (LivingEntity t : up.keySet()) if (t.isAlive() && !Casts.boss(t)) { Captives.free(t); StyleMotion.push(t, new Vec3(0, -1.9, 0)); t.resetFallDistance(); }
            return true;
        }
        for (LivingEntity t : up.keySet()) if (t.isAlive()) {
            Casts.hurt(player, t, AuroraField.damage(player, 7 + .4 * tier));
            Captives.hold(player, t, Captives.How.ROOTED, 24);
            impact(player, t.position().add(0, .2, 0), new Vec3(0, -1, 0), 1.3);
        }
        shake(player, at, 40, .8F, 14);
        sound(player, at, SoundEvents.ANVIL_LAND, 1.5F, .5F);
        sound(player, at, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, .6F);
        return false;
    }

    @Override protected boolean press() {
        if (age <= SHIFT_HANGS || age >= slam) return false;
        slam = age + 1;
        return true;
    }
    @Override protected void cancel() { for (LivingEntity t : up.keySet()) if (t.isAlive()) Captives.free(t, player); show(player, Piece.AURORA_CUT, at, at, 1, null, -2); }
}
