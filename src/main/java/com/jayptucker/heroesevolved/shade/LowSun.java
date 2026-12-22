package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Low Sun, the first signature: one hand flat on the ground, and the sun goes down, only here and only for three seconds.
 * Every foe's shadow swings round and stretches until they all lie under that hand. Then it closes, and they are pulled off
 * their feet by their own shadows into a heap in front of it.
 */
public final class LowSun extends Signatures.Run {
    public static final String MECHANIC = "low_sun";
    private final Vec3 origin = player.position(), facing = StyleHits.level(player);
    private final List<LivingEntity> caught = new ArrayList<>();

    private LowSun(ServerPlayer p, int tier) { super(p, tier); }

    public static boolean canUse(ServerPlayer p) { return ShadeService.wields(p) && !Umbra.UMBRA.spent(p) && !Under.is(p) && !Scout.out(p); }

    public static boolean activate(ServerPlayer p, int tier) {
        LowSun run = new LowSun(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        pose(p, ArmPose.SHADE_LOW_SUN, LOW_SUN_CLOSES);
        show(p, Piece.SHADE_LOW_SUN, run.origin, run.origin.add(run.facing), LOW_SUN, p, Shadows.day(p.level()) ? 0 : 1);
        sound(p, run.origin, SoundEvents.BEACON_DEACTIVATE, 1.4F, .5F);
        sound(p, run.origin, SoundEvents.AMBIENT_CAVE.value(), .8F, .7F);
        return true;
    }

    /** The heap: a little in front of the hand. */
    private Vec3 heap() { return origin.add(facing.scale(2.4)); }

    @Override protected boolean tick() {
        if (age < LOW_SUN_CLOSES) {
            StyleMotion.push(player, new Vec3(0, Math.min(0, player.getDeltaMovement().y), 0));
            // The longer it lies, the heavier it is to walk away from.
            if (age % 5 == 0) for (LivingEntity t : StyleHits.foes(player, origin, LOW_SUN)) t.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, Math.min(3, age / 18), false, false, true), player);
            if (age % 15 == 0) sound(player, origin, SoundEvents.WARDEN_HEARTBEAT, .8F, .6F + age * .006F);
            return true;
        }
        if (age == LOW_SUN_CLOSES) {
            pose(player, ArmPose.SHADE_LOW_SUN_SHUT, 24);
            sound(player, origin, SoundEvents.WARDEN_ATTACK_IMPACT, 1.2F, .7F);
            shake(player, origin, 30, .5F, 12);
            for (LivingEntity t : Underhand.near(player, origin, LOW_SUN, 16)) {
                caught.add(t);
                show(player, Piece.SHADE_DRAGGED, t.position(), heap(), 1, t, LOW_SUN_HEAP - LOW_SUN_CLOSES);
                if (Casts.boss(t)) StayPut.drag(player, t, 40); else Captives.hold(player, t, Captives.How.HELD, 34);
            }
            return true;
        }
        int left = LOW_SUN_HEAP - age;
        if (left > 0) {
            for (LivingEntity t : caught) if (t.isAlive() && !Casts.boss(t)) {
                Vec3 to = heap().subtract(t.position());
                StyleMotion.push(t, to.scale(1.0 / Math.max(2, left)).multiply(1, .6, 1).add(0, t.onGround() ? .08 : 0, 0));
                t.resetFallDistance();
            }
            return true;
        }
        if (left == 0) {
            sound(player, heap(), SoundEvents.PLAYER_BIG_FALL, 1.4F, .6F);
            sound(player, heap(), SoundEvents.WARDEN_ATTACK_IMPACT, 1, .8F);
            shake(player, heap(), 24, .6F, 10);
            show(player, Piece.SHADE_BURST, heap(), heap().add(0, 1, 0), 4, null);
            for (LivingEntity t : caught) if (t.isAlive() && t.level() == level) blow(player, t, damage(player, 7 + tier * 1.4), heap().add(0, -1, 0));
        }
        return age < LOW_SUN_HEAP + 10;
    }

    @Override protected void cancel() { show(player, Piece.CAST_OVER, origin, new Vec3(LOW_SUN_HEAP + 20, 0, 0), 1, null, Piece.SHADE_LOW_SUN.ordinal()); }
}
