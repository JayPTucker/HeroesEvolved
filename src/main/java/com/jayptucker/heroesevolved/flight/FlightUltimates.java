package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.Takedowns;
import com.jayptucker.heroesevolved.combat.Ultimates.Run;
import com.jayptucker.heroesevolved.combat.Ultimates.Ultimate;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.List;

/** Flight's three Ultimates; {@code FlightArt} draws them from these beats. */
public final class FlightUltimates {
    private FlightUltimates() {}

    public static final Ultimate OFFENSE = Ultimate.offense(Stratosphere::new, 9);
    public static final Ultimate DEFENSE = Ultimate.defense(EyeOfTheStorm::new);
    public static final Ultimate SUPPORT = Ultimate.support(Airlift::new);

    private static final String POWER = "flight";

    // ------------------------------------------------------------------
    // Offense: Stratosphere
    // ------------------------------------------------------------------

    /**
     * The flyer dives in and seizes the foe, lifts it off the ground in both hands and pulls back a fist. The uppercut
     * breaks the sound barrier: a boom, a collar of vapour at the fist, and the foe rockets straight up through rings of
     * condensation until the ground is a long way down (as high as the sky over it allows). It hangs there for a moment,
     * then falls the whole way back and blows a crater of mist across the ground, while the flyer waits below
     * (Trello, November 2026: was a climb together and a drive back down).
     */
    public static final class Stratosphere extends Run {
        public static final int GRAB = 8, LIFT = 22, PUNCH = 32, APEX = 58, HANG = 66, IMPACT = 86, LANDED = 104, TICKS = 140;
        public static final double MAX_HEIGHT = 36, MIN_HEIGHT = 5;
        /** How high the flyer holds the foe before the punch. */
        public static final double HELD = 3;
        /** How high this one goes: as high as the sky over the foe allows. */
        public final double height;
        private Vec3 cocked, struck, waiting;

        public Stratosphere(ServerPlayer p, int tier, LivingEntity foe) {
            super(p, tier, POWER, "tempest_drill", foe);
            Vec3 from = foe.position().add(0, foe.getBbHeight() + .2, 0);
            var hit = p.serverLevel().clip(new ClipContext(from, from.add(0, MAX_HEIGHT + 4, 0), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, CollisionContext.empty()));
            double room = hit.getType() == HitResult.Type.MISS ? MAX_HEIGHT + 4 : hit.getLocation().y - from.y;
            height = Math.max(MIN_HEIGHT, Math.min(MAX_HEIGHT, room - 4));
        }

        @Override protected int length() { return TICKS; }

        /** How high the foe is held before the punch: {@link #HELD}, lower under a low sky. */
        public static double held(double height) { return Math.min(HELD, height * .4); }

        /**
         * The height of the foe's feet above where it stood, by tick: lifted to {@link #held} in the flyer's hands,
         * punched up fast and slowing to the top, a hang, then a fall that gathers speed all the way down.
         */
        public static double rise(float t, double height) {
            double held = held(height);
            if (t < GRAB) return 0;
            if (t < LIFT) { float k = (t - GRAB) / (LIFT - GRAB); return held * k * k * (3 - 2 * k); }
            if (t < PUNCH) return held;
            if (t < APEX) { float k = (t - PUNCH) / (APEX - PUNCH); return held + (height - held) * (1 - (1 - k) * (1 - k)); }
            if (t < HANG) return height;
            if (t < IMPACT) { float k = (t - HANG) / (IMPACT - HANG); return height * (1 - k * k); }
            return 0;
        }

        @Override protected void open() {
            face(foeCentre());
            cue();
            pose(ArmPose.FLIGHT_COIL, GRAB);
            hover(true);
            piece(Piece.FLIGHT_ULT_SKY, origin, base, (float) height);
            double held = held(height);
            cocked = base.subtract(facing.scale(1.7)).add(0, held - 1.2, 0);
            struck = base.subtract(facing.scale(.8)).add(0, held - .2, 0);
            waiting = base.subtract(facing.scale(4.5)).add(0, 1.5, 0);
            double d = Math.sqrt(base.subtract(origin).horizontalDistanceSqr());
            cinema(cam()
                    .key(0, -3, 2.6, 1.6, d, 0, 1)
                    .key(GRAB + 2, d - 3, 3.5, .6, d, 0, 1.6)
                    .key(LIFT, d - 4.5, 4, .9, d, 0, held + 1)
                    .key(PUNCH - 1, d - 3.6, 2.8, .3, d, 0, held + 1.3)
                    .follow(PUNCH + 6, -3, 4, -6, foe)
                    .follow(APEX - 2, -2.5, 3.5, -3, foe)
                    .follow(HANG, -2, 3, 2, foe)
                    .follow(HANG + 10, -3, 4, 5, foe)
                    .key(IMPACT + 2, d - 9, 7, 6, d, 0, .5)
                    .key(TICKS - 14, d - 11, 8, 6.5, d, 0, 1.5)
                    .until(TICKS - 10));
        }

        /** Where the flyer is while lifting: just in front of the foe and under it, hands up on it. */
        private Vec3 holding(double h) { return base.subtract(facing.scale(1.2)).add(0, Math.max(0, h - .9), 0); }

        @Override protected void beat(int age) {
            if (age <= GRAB) {
                Vec3 to = base.subtract(facing.scale(1.2));
                glide(origin.lerp(to, (age - 1) / (float) GRAB), origin.lerp(to, age / (float) GRAB));
            }
            if (age == GRAB) {
                hit(foe, 2);
                Takedowns.flinch(foe);
                pose(ArmPose.FLIGHT_LIFT, LIFT - GRAB + 2);
                sound(foeCentre(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, .8F);
            }
            if (age >= GRAB) lift(rise(age, height));
            if (age > GRAB && age <= LIFT) glide(holding(rise(age - 1, height)), holding(rise(age, height)));
            // The wind-up: the flyer sinks back under the foe and draws the fist down.
            if (age > LIFT && age <= PUNCH - 2) {
                if (age == LIFT + 1) {
                    pose(ArmPose.FLIGHT_COIL, PUNCH - LIFT);
                    sound(player.position(), SoundEvents.BREEZE_INHALE, 1.2F, .7F);
                }
                Vec3 from = holding(held(height));
                float k0 = (age - 1 - LIFT) / (float) (PUNCH - 2 - LIFT), k1 = (age - LIFT) / (float) (PUNCH - 2 - LIFT);
                glide(from.lerp(cocked, ease(k0)), from.lerp(cocked, ease(k1)));
            }
            // The uppercut: two ticks up and in, and the foe leaves.
            if (age > PUNCH - 2 && age <= PUNCH) {
                if (age == PUNCH - 1) pose(ArmPose.FLIGHT_UPPERCUT, 14);
                float k0 = (age - 1 - (PUNCH - 2)) / 2F, k1 = (age - (PUNCH - 2)) / 2F;
                glide(cocked.lerp(struck, k0), cocked.lerp(struck, k1));
            }
            if (age == PUNCH) {
                hit(foe, 6);
                Vec3 fist = struck.add(0, 1.4, 0);
                sound(fist, com.jayptucker.heroesevolved.sounds.ModSounds.SKYBURST_BOOM.get(), 2, .9F);
                sound(fist, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.6F, .5F);
                sound(fist, SoundEvents.GENERIC_EXPLODE.value(), .6F, 1.7F);
                shake(fist, 32, .7F, 12);
            }
            // The follow-through, then the flyer drops back to wait for the fall.
            if (age > PUNCH && age <= PUNCH + 4) glide(struck.add(0, (age - 1 - PUNCH) * .25, 0), struck.add(0, (age - PUNCH) * .25, 0));
            if (age > HANG - 6 && age <= HANG + 8) {
                Vec3 from = struck.add(0, 1, 0);
                float k0 = (age - 1 - (HANG - 6)) / 14F, k1 = (age - (HANG - 6)) / 14F;
                glide(from.lerp(waiting, ease(k0)), from.lerp(waiting, ease(k1)));
            }
            if (age == PUNCH + 5 || age == HANG + 9) still();
            if (age == APEX) sound(foeCentre(), SoundEvents.ELYTRA_FLYING, .5F, 1.8F);
            if (age == HANG + 1) sound(foeCentre(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.6F, .4F);
            if (age == IMPACT) {
                hit(foe, 13);
                Vec3 at = base;
                splash(at, 6, 6, t -> shove(t, at, 1.3, .6));
                sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.6F, .7F);
                sound(at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2, .5F);
                shake(at, 28, .65F, 14);
                release();
            }
            if (age > IMPACT && age <= LANDED) {
                Vec3 down = waiting.subtract(0, 1.5, 0);
                float k0 = (age - 1 - IMPACT) / (float) (LANDED - IMPACT), k1 = (age - IMPACT) / (float) (LANDED - IMPACT);
                glide(waiting.lerp(down, k0), waiting.lerp(down, k1));
            }
            if (age == LANDED) { hover(false); still(); }
        }

        private static float ease(float k) { return k * k * (3 - 2 * k); }

        @Override protected void tidy(boolean broken) { hover(false); }
    }

    // ------------------------------------------------------------------
    // Defense: Eye of the Storm
    // ------------------------------------------------------------------

    /**
     * A wall of wind wheels round the flyer for twelve seconds, five blocks out, while they stand in the calm at its
     * heart. Shots that reach the wall are caught up and flung away; anyone who comes into it is lifted and thrown back
     * out; blows that reach the flyer are lighter. At the end the storm breaks outward and throws everyone near clear.
     */
    public static final class EyeOfTheStorm extends Run {
        public static final int TICKS = 240, INTRO = 22;
        public static final double RADIUS = 5;

        public EyeOfTheStorm(ServerPlayer p, int tier, LivingEntity unused) { super(p, tier, POWER, "gale_wall", null); }

        @Override protected int length() { return TICKS; }

        @Override protected void open() {
            cue();
            pose(ArmPose.WIND_ARMS, 24);
            heroShot(INTRO, 2);
            piece(Piece.FLIGHT_ULT_EYE, player.position(), player.position(), (float) RADIUS, player, 0);
            sound(player.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.6F, .5F);
        }

        @Override protected void beat(int age) {
            Vec3 at = player.position();
            if (age % 20 == 0 && age < TICKS) {
                piece(Piece.FLIGHT_ULT_EYE, at, at, (float) RADIUS, player, age / 20);
                sound(at, SoundEvents.ELYTRA_FLYING, .6F, .7F);
            }
            for (Projectile shot : shots(at.add(0, 1, 0), RADIUS + 1)) {
                Vec3 away = shot.position().subtract(at).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-4 ? facing : away.normalize();
                StyleOps.push(shot, away.scale(1.4).add(0, .5, 0));
                shot.setOwner(player);
            }
            if (age % 4 == 0) for (LivingEntity t : StyleOps.foes(player, at, RADIUS + .5)) shove(t, at, 1, .5);
        }

        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (victim == player && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
                event.setAmount(event.getAmount() * .7F);
        }

        @Override protected void finish() {
            Vec3 at = player.position();
            for (LivingEntity t : StyleOps.foes(player, at, RADIUS + 3)) { hit(t, 4); shove(t, at, 1.8, .7); }
            piece(Piece.FLIGHT_ULT_EYE, at, at, (float) RADIUS, player, -1);
            sound(at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2, .7F);
        }
    }

    // ------------------------------------------------------------------
    // Support: Airlift
    // ------------------------------------------------------------------

    /**
     * Wind gathers under every friend within sixteen blocks and lifts them off the ground, out of reach, with wings of
     * vapour at their shoulders; for twelve seconds they float down slowly, mending, with shots against them halved by
     * the wind round them.
     */
    public static final class Airlift extends Run {
        public static final int TICKS = 240, INTRO = 24, LIFT = 30;
        public static final double RANGE = 16;
        private final List<LivingEntity> lifted = new ArrayList<>();

        public Airlift(ServerPlayer p, int tier, LivingEntity unused) { super(p, tier, POWER, "formation_flight", null); }

        @Override protected int length() { return TICKS; }

        @Override protected void open() {
            cue();
            pose(ArmPose.FLIGHT_LIFT, 20);
            cinema(cam().key(0, -3.2, 1.8, 1.6, 0, 0, 1.4).key(INTRO, -9, 5, 3, 0, 0, 4.5).until(INTRO));
            lifted.addAll(friends(RANGE));
            for (LivingEntity f : lifted) {
                StyleOps.effect(f, MobEffects.LEVITATION, LIFT, 1);
                StyleOps.effect(f, MobEffects.SLOW_FALLING, TICKS, 0);
                StyleOps.effect(f, MobEffects.REGENERATION, TICKS, 0);
                StyleOps.effect(f, MobEffects.DAMAGE_RESISTANCE, TICKS, 0);
                piece(Piece.FLIGHT_ULT_WINGS, f.position(), f.position(), f.getBbHeight(), f, 0);
            }
            sound(player.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.4F, 1.1F);
        }

        @Override protected void beat(int age) {
            if (age % 60 == 0 && age < TICKS)
                for (LivingEntity f : lifted) if (f.isAlive()) piece(Piece.FLIGHT_ULT_WINGS, f.position(), f.position(), f.getBbHeight(), f, age / 60);
        }

        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (lifted.contains(victim) && event.getSource().getDirectEntity() instanceof Projectile) event.setAmount(event.getAmount() * .5F);
        }

        public List<LivingEntity> lifted() { return lifted; }
    }
}
