package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/** Flash: light all at once. Foes can't see, monsters lose who they were after, and the dark is no help to either. */
public final class Flash {
    private Flash() {}

    static boolean press(ServerPlayer p, Press how, double power) {
        switch (how) {
            case AIR -> {
                pose(p, ArmPose.SUN_THROW, 12);
                Vec3 at = com.jayptucker.heroesevolved.styles.StyleOps.ground(p.serverLevel(), p.position()).add(0, 1.4, 0);
                show(p, Piece.SUN_FLARE, hand(p, true), at, 1, null, 14);
                Casts.start(later(p, 6, () -> { burst(p, at, new Vec3(0, 1, 0), 8, -1, (int) (60 * power)); }));
            }
            case SPRINT -> { pose(p, ArmPose.SUN_COVER, 12); burst(p, p.getEyePosition(), StyleHits.level(p).scale(-1), 10, .3, (int) (60 * power)); }
            case SNEAK -> flare(p);
            case DODGE -> {
                LivingEntity foe = Press.evaded(p);
                pose(p, ArmPose.SUN_FLASH, 10);
                Vec3 way = foe != null ? Casts.centre(foe).subtract(p.getEyePosition()).normalize() : p.getLookAngle();
                burst(p, p.getEyePosition(), way, 8, .4, (int) (90 * power));
            }
            default -> { Casts.stop(p, Build.class); Casts.start(new Build(p, power)); }
        }
        return true;
    }

    static Casts.Cast later(ServerPlayer p, int ticks, Runnable then) {
        return new Casts.Cast(p, NewPowers.SUNBORN) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() { if (age < ticks) return true; then.run(); return false; }
        };
    }

    static final class Build extends Casts.Cast {
        private final double power;
        private boolean on;
        Build(ServerPlayer p, double power) { super(p, NewPowers.SUNBORN); this.power = power; pose(p, ArmPose.SUN_FLASH, 12); }
        @Override protected boolean tick() {
            if (age < FLASH_AT) return true;
            boolean held = Press.held(p, Move.FLASH.key);
            if (held && age < FLASH_FULL + 20) {
                if (age >= Press.HOLD && !on) { on = true; flag(p, FLASHING, true); pose(p, ArmPose.SUN_FLASH_HOLD, 100); }
                return true;
            }
            int built = on ? Math.min(FLASH_FULL, age) : 0;
            double k = built / (double) FLASH_FULL;
            pose(p, ArmPose.SUN_FLASH, 12);
            burst(p, p.getEyePosition().add(p.getLookAngle().scale(.5)), p.getLookAngle(), flash(built), .55 - .35 * k, (int) ((60 + 70 * k) * power));
            return false;
        }
        @Override protected void end() { if (on) flag(p, FLASHING, false); }
    }

    /** The flash itself: everyone within {@code reach} whose way {@code facing} is within {@code cone} (-1 all round). */
    static void burst(ServerPlayer p, Vec3 at, Vec3 facing, double reach, double cone, int ticks) {
        double wide = reach * (Daylight.DAYLIGHT.surging(p) ? 1.4 : 1);
        show(p, Piece.SUN_FLASH, at, at.add(facing), wide, null, cone < -.5 ? 1 : 0);
        sound(p, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.1F, 1.8F);
        sound(p, at, SoundEvents.BEACON_POWER_SELECT, .6F, 2);
        for (LivingEntity t : StyleHits.foes(p, at, wide)) {
            Vec3 to = t.getEyePosition().subtract(at);
            if (cone > -.9 && to.length() > 1.5 && to.normalize().dot(facing) < cone || !StyleHits.exposed(p, at, t.getEyePosition())) continue;
            blind(p, t, ticks);
            Casts.hurt(p, t, damage(p, undead(t) ? 3 : 1));
            com.jayptucker.heroesevolved.entropy.Places.lit(p, t);
        }
        // It burns the shadows off a Shade, and throws them up out of the ground.
        com.jayptucker.heroesevolved.shade.ShadeNodes.flash(p.serverLevel(), at, wide, p);
        if (has(p, "daybreak")) SunbornNodes.pool(p, com.jayptucker.heroesevolved.styles.StyleOps.ground(p.serverLevel(), at.add(facing.multiply(1, 0, 1).scale(Math.min(5, reach * .5)))), 4, POOL_TICKS);
    }

    static void blind(ServerPlayer p, LivingEntity t, int ticks) {
        Captives.Captive c = Captives.hold(p, t, Captives.How.BLIND, ticks);
        if (has(p, "afterglow")) SunbornNodes.afterglow(p, t, 200);
        show(p, Piece.SUN_BLIND, t.getEyePosition(), t.getEyePosition().add(0, 1, 0), Math.max(.6, t.getBbWidth()), t, Math.min(200, ticks));
        if (c == null || !(t instanceof Mob mob) || !has(p, "sunblind")) return;
        // Sunblind: what can't see strikes whoever is nearest.
        c.turnedOn = p.serverLevel().getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(9), o -> o != t && o != p && o.isAlive()
                && !com.jayptucker.heroesevolved.team.Allies.allied(p, o) && !(o instanceof net.minecraft.world.entity.player.Player) && !(o instanceof net.minecraft.world.entity.npc.AbstractVillager))
                .stream().min(Comparator.comparingDouble(o -> o.distanceToSqr(t))).orElse(null);
    }

    /** Sneaking: a flare that hangs and lights the ground for a minute; at the sky at night, one everybody sees. */
    private static void flare(ServerPlayer p) {
        pose(p, ArmPose.SUN_THROW, 14);
        boolean signal = p.getLookAngle().y > .75 && !p.level().isDay() && p.level().canSeeSky(p.blockPosition());
        Vec3 at = signal ? p.position().add(p.getLookAngle().x * 8, 60, p.getLookAngle().z * 8)
                : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 14).subtract(p.getLookAngle().scale(.5));
        show(p, Piece.SUN_FLARE, hand(p, true), at, signal ? 5 : 1.3, null, signal ? 600 : FLARE_TICKS);
        sound(p, p.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1, signal ? .8F : 1.4F);
        if (signal) {
            Techniques.find(p, NewPowers.SUNBORN, "signal_flare");
            for (ServerPlayer other : p.serverLevel().players()) {
                if (other == p) continue;
                int d = (int) Math.sqrt(other.distanceToSqr(p));
                if (d < 400) other.displayClientMessage(Component.translatable("sunborn.heroesevolved.signal", p.getDisplayName(), d, bearing(other, p)), true);
            }
        }
        SunbornNodes.light(p, at, signal ? 24 : 12, signal ? 600 : FLARE_TICKS, false);
    }

    private static Component bearing(ServerPlayer from, ServerPlayer to) {
        double a = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        String[] ways = {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};
        return Component.translatable("sunborn.heroesevolved.way." + ways[Math.floorMod(Math.round((float) a / 45), 8)]);
    }
}
