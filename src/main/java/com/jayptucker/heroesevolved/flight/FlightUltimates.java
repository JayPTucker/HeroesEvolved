package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.Ultimates.Cam;
import com.jayptucker.heroesevolved.combat.Ultimates.Run;
import com.jayptucker.heroesevolved.combat.Ultimates.Ultimate;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.EnumSet;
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
     * A fight taken above the clouds (December 2026; the user's reference was a fighting game's super move). The flyer
     * gathers the wind, shoots in and punches the foe off its feet, catches it and lifts it, and an uppercut that breaks
     * the sound barrier throws it straight up. The flyer drops to a crouch and springs after it with a boom off the
     * ground, chases it up through the clouds, and above them knocks it about: an uppercut from below, a swat from the
     * far side, then a catch. Turned over, the flyer drives it head-first the whole way back down into a crater of mist
     * and lands beside it. (It replaced November 2026's launch-and-wait, where the flyer stayed below.)
     *
     * <p>{@link #foe} is the foe's path by tick, read by the server ({@code place}) and by {@code FlightArt.sky}, so the
     * booms burst where the foe is. The flyer's own path is the server's alone ({@link #flyer}).
     */
    public static final class Stratosphere extends Run {
        public static final int CHARGE = 10, STRIKE = 16, GRAB = 22, LIFTED = 30, LAUNCH = 38, LEAP = 48, APEX = 70,
                HIT1 = 74, HIT2 = 88, CATCH = 100, TURN = 104, DIVE = 108, SLAM = 130, TICKS = 160;
        /**
         * A held mob is drawn about this many ticks behind the server (each client eases toward every new place), so the
         * flyer rides the dive this far behind the foe's path, and the crater, its sound and its damage come this much
         * after {@link #SLAM}, when the body is seen to land.
         */
        public static final int LAG = 3, IMPACT = SLAM + LAG;
        /** The flyer is steered onto the landing spot until here, then let go. */
        private static final int SETTLED = IMPACT + 6;
        /** An air blow throws the foe for this many ticks, slowing to a hang. */
        public static final int FLUNG = 11;
        /**
         * How high it goes: above the clouds (their underside is at 192) where the sky over the foe allows, never
         * below {@link #SKY} or over {@link #MAX_HEIGHT}; elsewhere {@link #SKY}; under a roof, what fits.
         */
        public static final double ABOVE_CLOUDS = 214, SKY = 48, MAX_HEIGHT = 150, MIN_HEIGHT = 5;
        /** How far the dash punch knocks the foe back, and how high the flyer lifts it for the uppercut. */
        public static final double KNOCK = 1.2, HELD = 3;
        /** How high this one goes. */
        public final double height;
        private Vec3 start, crouch, landing;
        private boolean flown;

        public Stratosphere(ServerPlayer p, int tier, LivingEntity foe) {
            super(p, tier, POWER, "tempest_drill", foe);
            var level = p.serverLevel();
            double want = level.dimension() == net.minecraft.world.level.Level.OVERWORLD
                    ? Math.clamp(ABOVE_CLOUDS - foe.getY(), SKY, MAX_HEIGHT) : SKY;
            want = Math.max(MIN_HEIGHT, Math.min(want, level.getMaxBuildHeight() + 32 - foe.getY()));
            Vec3 from = foe.position().add(0, foe.getBbHeight() + .2, 0);
            var hit = level.clip(new ClipContext(from, from.add(0, want + 4, 0), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, CollisionContext.empty()));
            double room = hit.getType() == HitResult.Type.MISS ? want + 4 : hit.getLocation().y - from.y;
            height = Math.max(MIN_HEIGHT, Math.min(want, room - 4));
        }

        @Override protected int length() { return TICKS; }

        /** How high the foe is held for the uppercut: {@link #HELD}, lower under a low sky. */
        public static double held(double height) { return Math.min(HELD, height * .4); }

        /** Where the uppercut throws the foe, a little short of the top: the air blows take it the rest of the way. */
        public static double apex(double height) { return height - Math.min(8, height * .22); }

        /**
         * The foe's feet at tick {@code t}: knocked back by the dash, lifted, thrown up fast and slowing to a hang, thrown
         * aside and up by the first blow, back across by the second, carried up a little as the flyer turns over, then
         * driven down, faster and faster, to the ground in front of where it stood.
         */
        public static Vec3 foe(float t, double height, Vec3 base, Vec3 facing) {
            double[] o = offset(t, height);
            return base.add(facing.scale(o[0])).add(new Vec3(-facing.z, 0, facing.x).scale(o[1])).add(0, o[2], 0);
        }

        /** {@link #foe} as forward, right and up from where the foe stood. */
        private static double[] offset(float t, double height) {
            double held = held(height), apex = apex(height);
            if (t < STRIKE) return new double[]{0, 0, 0};
            if (t < GRAB) return new double[]{KNOCK * out(k(t, STRIKE, STRIKE + 5)), 0, 0};
            if (t < LAUNCH) return new double[]{KNOCK, 0, held * smooth(k(t, GRAB, LIFTED))};
            if (t < APEX) return new double[]{KNOCK, 0, held + (apex - held) * out(k(t, LAUNCH, APEX))};
            if (t < HIT1) return new double[]{KNOCK, 0, apex + .6 * smooth(k(t, APEX, HIT1))};
            double[] hung = {KNOCK, 0, apex + .6}, first = {KNOCK + 2.2, 2.4, height},
                    second = {KNOCK + .8, -3.2, height - Math.min(2.2, height * .1)},
                    carried = {second[0], second[1], second[2] + Math.min(1.2, height * .08)};
            if (t < HIT2) return mix(hung, first, out3(k(t, HIT1, HIT1 + FLUNG)));
            if (t < CATCH) return mix(first, second, out3(k(t, HIT2, HIT2 + FLUNG)));
            if (t < TURN) return mix(second, carried, smooth(k(t, CATCH, TURN)));
            if (t < DIVE) return carried;
            if (t < SLAM) {
                double k = k(t, DIVE, SLAM), across = smooth(k);
                return new double[]{carried[0] + (KNOCK - carried[0]) * across, carried[1] * (1 - across),
                        carried[2] * (1 - (.35 * k + .65 * k * k))};
            }
            return new double[]{KNOCK, 0, 0};
        }

        private static double[] mix(double[] a, double[] b, double k) {
            return new double[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
        }

        private static double k(float t, int from, int to) { return Math.clamp((t - from) / (double) (to - from), 0, 1); }
        private static double smooth(double k) { return k * k * (3 - 2 * k); }
        private static double out(double k) { return 1 - (1 - k) * (1 - k); }
        private static double out3(double k) { return 1 - (1 - k) * (1 - k) * (1 - k); }

        /** The foe's path in this run's place. */
        private Vec3 path(float t) { return foe(t, height, base, facing); }

        /** Whether the flyer is drawn in full flight now (the dash, the climb, the chases, the dive). */
        public boolean flown() { return flown; }

        private void fly(boolean on) {
            if (flown == on) return;
            flown = on;
            FlightVisualSyncService.syncToTrackingPlayers(player);
        }

        /** Turns the flyer to look at a point without touching where their own client has them. */
        private void look(Vec3 at) {
            Vec3 d = at.subtract(player.getEyePosition());
            float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG), pitch = (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
            player.setYBodyRot(yaw);
            player.setXRot(pitch);
            if (player.connection != null)
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch,
                        EnumSet.of(RelativeMovement.X, RelativeMovement.Y, RelativeMovement.Z));
        }

        @Override protected void open() {
            start = player.position();
            crouch = StyleOps.ground(level, around(base, KNOCK - 1.6, 0, 2));
            landing = StyleOps.ground(level, around(base, KNOCK - 2.4, -1.5, 2));
            face(foeCentre());
            cue();
            pose(ArmPose.FLIGHT_COIL, CHARGE + 2);
            hover(true);
            piece(Piece.FLIGHT_ULT_SKY, origin, base, (float) height);
            sound(player.position(), SoundEvents.BREEZE_INHALE, 1.4F, .6F);
            cinema(camera());
        }

        /**
         * The camera: close on the flyer's face as the wind gathers, the dash from the side, the grab and uppercut low
         * beside them, the launch watched from the ground, the chase trailing the flyer up, a wide shot above the clouds,
         * the first blow over the flyer's shoulder, the foe thrown and the flyer going round it, the catch, riding the
         * dive down from above, and the last moment before the impact watched from the ground. A key repeated at one
         * tick is a cut.
         */
        private Cam camera() {
            double d = Math.sqrt(base.subtract(origin).horizontalDistanceSqr()), up = base.y - origin.y, f = d + KNOCK;
            double held = held(height), apex = apex(height);
            return cam()
                    .key(0, 1.9, -.6, 1.55, 0, 0, 1.45)
                    .key(CHARGE, 1.5, -.5, 1.5, 0, 0, 1.45)
                    .key(CHARGE, d * .4, -4 - d * .3, up + 1.3, d * .6, 0, up + 1)
                    .key(GRAB, d * .5, -3.6 - d * .3, up + 1.1, d + .6, 0, up + 1)
                    .key(GRAB, f - 3, 3.5, up + .6, f, 0, up + 1.6)
                    .key(LIFTED, f - 4.5, 4, up + .9, f, 0, up + held + 1)
                    .key(LAUNCH - 1, f - 3.6, 2.8, up + .3, f, 0, up + held + 1.3)
                    .watch(LAUNCH + 2, f - 4, 3.2, up + .2, foe)
                    .watch(LEAP - 1, f - 4.6, 3.6, up + .3, foe)
                    .follow(LEAP + 3, -2.5, 2.4, -3.2, player)
                    .follow(APEX - 7, -2.5, 2.4, -3.2, player)
                    .key(APEX - 7, f + 11, 7, up + apex + 2, f, 0, up + apex - 7)
                    .key(HIT1 - 3, f + 10, 6.5, up + apex + 2.5, f, 0, up + apex - 1)
                    .follow(HIT1 - 3, -3.2, 1.8, .9, player)
                    .follow(HIT1 + 2, -3.4, 2, 1, player)
                    .follow(HIT1 + 7, -4.5, 5.5, 2, foe)
                    .follow(HIT2 + 3, -4, 6.5, 2.5, foe)
                    .follow(HIT2 + 8, -3.6, 3.2, 1.4, player)
                    .follow(TURN, -3, 2.6, 2, player)
                    .follow(TURN + 3, 1.5, 2.2, 4.5, player)
                    .follow(DIVE + 4, 1.2, 2.4, 4.8, player)
                    .follow(IMPACT - 3, 1.8, 3.6, 5.6, player)
                    .watch(IMPACT - 3, f - 10, -7, up + 1.8, foe)
                    .watch(IMPACT, f - 10, -7, up + 1.8, foe)
                    .key(IMPACT + 8, f - 8, -6.5, up + 2.6, f - 1, -.8, up + 1)
                    .key(TICKS - 14, f - 10.5, -8, up + 4.5, f - 1, -.8, up + 1.2)
                    .until(TICKS - 10);
        }

        /** Where the flyer's feet are at tick {@code t}. */
        private Vec3 flyer(int t) {
            if (t <= CHARGE) return start;
            Vec3 reach = around(base, -1, 0, 0), under = around(base, KNOCK - 1.2, 0, 0);
            if (t <= STRIKE) return start.lerp(reach, Math.pow(k(t, CHARGE, STRIKE), 2));
            if (t <= GRAB) return reach.lerp(under, out(k(t, STRIKE, STRIKE + 5)));
            if (t <= LIFTED) return under.add(0, Math.max(0, path(t).y - base.y - .9), 0);
            double held = held(height);
            Vec3 holding = under.add(0, Math.max(0, held - .9), 0),
                    cocked = around(base, KNOCK - 1.7, 0, Math.max(0, held - 1.2)),
                    struck = around(base, KNOCK - .8, 0, Math.max(0, held - .2)),
                    through = struck.add(0, .75, 0);
            if (t <= LAUNCH - 2) return holding.lerp(cocked, smooth(k(t, LIFTED, LAUNCH - 2)));
            if (t <= LAUNCH) return cocked.lerp(struck, k(t, LAUNCH - 2, LAUNCH));
            if (t <= LAUNCH + 3) return struck.lerp(through, out(k(t, LAUNCH, LAUNCH + 3)));
            if (t <= LAUNCH + 7) return through.lerp(crouch, Math.pow(k(t, LAUNCH + 3, LAUNCH + 7), 2));
            if (t <= LEAP) return crouch;
            // Up after it, swinging out to one side and in under it.
            Vec3 below = path(HIT1).add(facing.scale(-1.1)).add(side.scale(-.3)).add(0, -1, 0);
            if (t <= HIT1 - 2) {
                double k = smooth(k(t, LEAP, HIT1 - 2));
                return crouch.lerp(below, k).add(side.scale(-2.2 * Math.sin(Math.PI * k)));
            }
            Vec3 rising = below.add(facing.scale(.3)).add(0, .8, 0), after = rising.add(0, .3, 0);
            if (t <= HIT1) return below.lerp(rising, k(t, HIT1 - 2, HIT1));
            if (t <= HIT1 + 3) return rising.lerp(after, k(t, HIT1, HIT1 + 3));
            // Over the top of it and round to its far side.
            Vec3 swat = path(HIT2).add(side.scale(1.3)).add(facing.scale(.3)).add(0, .3, 0), lunge = swat.add(side.scale(-.5));
            if (t <= HIT2 - 2) {
                double k = smooth(k(t, HIT1 + 3, HIT2 - 2));
                Vec3 over = path(HIT2).add(facing.scale(2.6)).add(side.scale(2.8)).add(0, 2.2, 0);
                return after.lerp(over, k).lerp(over.lerp(swat, k), k);
            }
            if (t <= HIT2) return swat.lerp(lunge, k(t, HIT2 - 2, HIT2));
            if (t <= HIT2 + 2) return lunge;
            // After it again, and on to it.
            Vec3 grab = path(CATCH).add(side.scale(.9)).add(facing.scale(-.4)).add(0, .7, 0);
            if (t <= CATCH) return lunge.lerp(grab, smooth(k(t, HIT2 + 2, CATCH)));
            double top = foe != null ? foe.getBbHeight() + .15 : 2;
            if (t <= TURN + 3) return grab.lerp(path(t).add(0, top, 0), smooth(k(t, CATCH, TURN + 3)));
            // Riding it down on the body as it is drawn (LAG behind its path; the flyer's own client runs about half a
            // tick behind what it is sent, measured with -Ptrace), sliding off it over the last half second so both
            // reach the ground together, the flyer beside the crater.
            if (t <= IMPACT) {
                Vec3 ride = path(t - LAG + .5F);
                double k = smooth(k(t, IMPACT - 10, IMPACT));
                Vec3 flat = new Vec3(ride.x, 0, ride.z).lerp(new Vec3(landing.x, 0, landing.z), k);
                return new Vec3(flat.x, ride.y + top * (1 - k) + (landing.y - base.y) * k, flat.z);
            }
            return landing;
        }

        /**
         * One tick along the flyer's path. Its client moves by the velocity it is sent, so a step it never gets (a
         * server hitch sends several at once, and only the last counts) is lost for good: a climb fell 15 blocks short
         * of the foe. So this takes back a third of whatever the flyer is off its path, at most 4 blocks a tick. Where
         * the server has the flyer is where its client was a round trip ago, so it is measured against the path that
         * many ticks back, give or take half a tick's step.
         */
        private void steer(int age) {
            Vec3 now = flyer(age - 1), next = flyer(age);
            int trip = player.connection == null ? 0 : Math.clamp(Math.round(player.connection.latency() / 50F), 0, 6);
            Vec3 was = flyer(age - 1 - trip), off = was.subtract(player.position());
            double beyond = off.length() - .5 * was.subtract(flyer(age - 2 - trip)).length() - .5;
            if (beyond > 0) now = now.subtract(off.normalize().scale(Math.min(4, beyond / 3)));
            glide(now, next);
        }

        private void boom(Vec3 at, float pitch, float strength) {
            sound(at, com.jayptucker.heroesevolved.sounds.ModSounds.SKYBURST_BOOM.get(), 2, pitch);
            sound(at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.6F, .5F);
            shake(at, 40, strength, 10);
        }

        @Override protected void beat(int age) {
            // On past the landing for a few ticks, so whatever the flyer is still off by is taken back on the ground.
            if (age <= SETTLED) steer(age);
            if (age <= SLAM) place(path(age));
            if (age == SLAM) slam();
            // The dash.
            if (age == CHARGE) {
                fly(true);
                pose(ArmPose.FLIGHT_BRACE, STRIKE - CHARGE + 3);
                sound(player.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.4F, 1.1F);
            }
            if (age == STRIKE) {
                fly(false);
                hit(foe, 2);
                PowerCombos.flinch(foe);
                Vec3 at = foeCentre();
                sound(at, SoundEvents.PLAYER_ATTACK_STRONG, 1.4F, .7F);
                sound(at, com.jayptucker.heroesevolved.sounds.ModSounds.SKYBURST_BOOM.get(), 1, 1.4F);
                shake(at, 24, .45F, 8);
            }
            // The catch, the lift and the uppercut.
            if (age == GRAB) {
                pose(ArmPose.FLIGHT_LIFT, LIFTED - GRAB + 2);
                sound(foeCentre(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, .8F);
            }
            if (age == LIFTED + 1) {
                pose(ArmPose.FLIGHT_COIL, LAUNCH - LIFTED);
                sound(player.position(), SoundEvents.BREEZE_INHALE, 1.2F, .7F);
            }
            if (age == LAUNCH - 1) pose(ArmPose.FLIGHT_UPPERCUT, 12);
            if (age == LAUNCH) {
                hit(foe, 4);
                Vec3 fist = flyer(LAUNCH).add(0, 1.6, 0);
                boom(fist, .9F, .7F);
                sound(fist, SoundEvents.GENERIC_EXPLODE.value(), .6F, 1.7F);
            }
            // Down to a crouch, and up after it.
            if (age == LAUNCH + 6) pose(ArmPose.FLIGHT_LAND, LEAP - LAUNCH);
            if (age == LEAP) {
                fly(true);
                pose(ArmPose.FLIGHT_BRACE, HIT1 - LEAP);
                boom(crouch, .7F, .6F);
                sound(crouch, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2, .6F);
            }
            if (age == APEX - 6) sound(player.position(), SoundEvents.ELYTRA_FLYING, .8F, 1.4F);
            // Above the clouds: an uppercut from below, a swat from the far side, a catch.
            if (age == HIT1 - 3) fly(false);
            if (age == HIT1 - 2) look(foeCentre());
            if (age == HIT1 - 1) pose(ArmPose.FLIGHT_UPPERCUT, 12);
            if (age == HIT1) {
                hit(foe, 2);
                PowerCombos.flinch(foe);
                boom(foeCentre(), 1.1F, .55F);
            }
            if (age == HIT1 + 3) {
                fly(true);
                pose(ArmPose.FLIGHT_BRACE, HIT2 - HIT1 - 8);
            }
            if (age == HIT2 - 5) pose(ArmPose.FLIGHT_CAST, (int) FlightMotion.CAST);
            if (age == HIT2 - 4) fly(false);
            if (age == HIT2 - 3) look(foeCentre());
            if (age == HIT2) {
                hit(foe, 2);
                PowerCombos.flinch(foe);
                boom(foeCentre(), 1.25F, .55F);
            }
            if (age == HIT2 + 2) {
                fly(true);
                pose(ArmPose.FLIGHT_BRACE, CATCH - HIT2 - 2);
            }
            if (age == CATCH - 2) fly(false);
            if (age == CATCH - 1) look(foeCentre());
            if (age == CATCH) {
                pose(ArmPose.FLIGHT_LIFT, TURN - CATCH + 2);
                sound(foeCentre(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4F, .7F);
            }
            // Turned over, and the drive down.
            if (age == TURN) {
                look(around(base, KNOCK, 0, 0));
                pose(ArmPose.FLIGHT_ROLL, (int) FlightMotion.ROLL);
                sound(player.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2F, .8F);
            }
            if (age == DIVE) {
                fly(true);
                pose(ArmPose.FLIGHT_BRACE, SLAM - DIVE);
                sound(player.position(), SoundEvents.ELYTRA_FLYING, 1.4F, .7F);
            }
            if (age == SLAM - 1) fly(false);
            if (age == IMPACT - 1) pose(ArmPose.FLIGHT_LAND, TICKS - IMPACT);
            if (age == IMPACT) {
                hit(foe, 11);
                PowerCombos.flinch(foe);
                Vec3 at = foeAt();
                splash(at, 6, 6, t -> shove(t, at, 1.3, .6));
                boom(at, .7F, .8F);
                sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.8F, .6F);
                sound(at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2, .5F);
                release();
            }
            if (age == SETTLED) still();
            if (age == SETTLED + 1) hover(false);
            // They pull out of it, and they've kept their speed.
            if (age == TICKS - 1) Height.give(player, Height.HEIGHT.capacity(player));
        }

        @Override protected void tidy(boolean broken) {
            hover(false);
            fly(false);
        }
    }

    // ------------------------------------------------------------------
    // Defense: Eye of the Storm
    // ------------------------------------------------------------------

    /**
     * A wall of wind wheels round the flyer for twelve seconds, five blocks out, while they stand in the calm at its
     * heart. Shots that reach the wall are caught up and flung away; anyone who comes into it is lifted and carried
     * round and round, faster all the time; blows that reach the flyer are lighter. At the end the storm breaks outward, and everything
     * in it goes at once.
     */
    public static final class EyeOfTheStorm extends Run {
        public static final int TICKS = 240, INTRO = 22;
        public static final double RADIUS = 5;
        /** What it can hold at once, how long it takes to come up to speed, and how fast that is, radians a tick. */
        public static final int MOST = 10, SPUN = 80;
        public static final double SPIN = .5;
        private final java.util.Map<LivingEntity, Integer> caught = new java.util.LinkedHashMap<>();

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
            for (LivingEntity t : StyleOps.foes(player, at, RADIUS + .5)) {
                if (com.jayptucker.heroesevolved.newpower.Casts.boss(t)) { if (age % 4 == 0) shove(t, at, 1, .5); }
                else if (caught.size() < MOST) caught.putIfAbsent(t, age);
            }
            caught.keySet().removeIf(t -> !t.isAlive() || t.level() != level || t.isPassenger() || t.distanceToSqr(at) > 144);
            caught.forEach((t, since) -> {
                // Round, a bit further on than wherever it is now, a head higher all the time until it's level with them.
                Vec3 off = t.position().subtract(at);
                double turn = SPIN * (.35 + .65 * Math.min(1, (age - since) / (double) SPUN)), a = Math.atan2(off.z, off.x) + turn;
                Vec3 to = new Vec3(Math.cos(a) * RADIUS, Math.min(2.4, off.y + .25) + .15 * Math.sin((age + t.getId() * 7) * .3), Math.sin(a) * RADIUS);
                com.jayptucker.heroesevolved.combat.StyleMotion.push(t, to.subtract(off));
                t.resetFallDistance();
            });
        }

        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (victim == player && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
                event.setAmount(event.getAmount() * .7F);
        }

        @Override protected void finish() {
            Vec3 at = player.position();
            for (LivingEntity t : caught.keySet()) {
                int whirled = age - caught.get(t);
                hit(t, 4 + 4 * Math.min(1, whirled / (float) SPUN));
                shove(t, at, 2.4, .8);
            }
            for (LivingEntity t : StyleOps.foes(player, at, RADIUS + 3)) if (!caught.containsKey(t)) { hit(t, 4); shove(t, at, 1.8, .7); }
            caught.clear();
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
     * the wind round them. Each of them has one dive: once they're up, a sneak folds the wings and brings them down on whatever is
     * under them, for what the flyer's own Meteor Drop would do from there.
     */
    public static final class Airlift extends Run {
        public static final int TICKS = 240, INTRO = 24, LIFT = 30;
        public static final double RANGE = 16;
        private final List<LivingEntity> lifted = new ArrayList<>();
        private final java.util.Map<LivingEntity, Double> dives = new java.util.HashMap<>();
        private final java.util.Set<LivingEntity> spent = new java.util.HashSet<>();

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

        /** One dive each: from wherever they are, straight down onto whatever's there. */
        private void dive(LivingEntity f) {
            Double from = dives.get(f);
            if (from == null) {
                if (spent.contains(f) || f.onGround() || !(f instanceof ServerPlayer q) || !q.isShiftKeyDown()) return;
                spent.add(f);
                dives.put(f, f.getY());
                f.removeEffect(MobEffects.SLOW_FALLING); f.removeEffect(MobEffects.LEVITATION);
                com.jayptucker.heroesevolved.network.ArmPosePayload.show(q, ArmPose.FLIGHT_FOLD, 40);
                sound(f.position(), SoundEvents.BREEZE_JUMP, 1, .8F);
                return;
            }
            f.resetFallDistance();
            if (!f.onGround()) { com.jayptucker.heroesevolved.combat.StyleMotion.push(f, new Vec3(0, -2.2, 0)); return; }
            dives.remove(f);
            double fell = Math.max(0, from - f.getY()), blow = FlightGeometry.blow(fell, 10);
            if (f instanceof ServerPlayer q) com.jayptucker.heroesevolved.network.ArmPosePayload.show(q, ArmPose.FLIGHT_LAND, 12);
            for (LivingEntity t : StyleOps.foes(player, f.position(), FlightGeometry.DROP + 1)) { hit(t, (float) blow); shove(t, f.position(), .9, .5); }
            piece(Piece.FLIGHT_LANDING, f.position().add(0, .06, 0), f.position().add(0, 1.06, 0), (float) FlightGeometry.DROP + 1);
            sound(f.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2F, .9F);
            shake(f.position(), 16, .4F, 8);
        }

        @Override protected void beat(int age) {
            if (age > LIFT) for (LivingEntity f : lifted) if (f.isAlive()) dive(f);
            if (age % 60 == 0 && age < TICKS)
                for (LivingEntity f : lifted) if (f.isAlive()) piece(Piece.FLIGHT_ULT_WINGS, f.position(), f.position(), f.getBbHeight(), f, age / 60);
        }

        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (lifted.contains(victim) && event.getSource().getDirectEntity() instanceof Projectile) event.setAmount(event.getAmount() * .5F);
        }

        public List<LivingEntity> lifted() { return lifted; }
    }
}
