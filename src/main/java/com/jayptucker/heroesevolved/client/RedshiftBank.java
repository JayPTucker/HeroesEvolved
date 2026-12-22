package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.ClientLoadout;
import com.jayptucker.heroesevolved.redshift.Bank;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Arrays;

/**
 * A Redshift riding along a wall ({@link Bank} has the rules and numbers), done on the runner's own client because the
 * client owns its movement, as {@link SpeedWallRun} does for Superspeed.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class RedshiftBank {
    /** The run's last few steps: the one that meets the wall is cut short by it. */
    private static final double[] STEPS = new double[4];
    private static int write;
    private static Vec3 heading = Vec3.ZERO;
    /** One ride to each touch of the ground. */
    private static boolean grounded = true, jumpHeld;
    private static Bank.Ride ride;
    private static LocalPlayer owner;
    private static float roll, rollWas;

    private RedshiftBank() {}

    public static boolean riding() { return ride != null; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != owner) { owner = p; ride = null; grounded = true; Arrays.fill(STEPS, 0); }
        if (p == null) return;
        rollWas = roll;
        roll += ((ride == null ? 0 : ride.right() ? -7 : 7) - roll) * .3F;
        boolean able = RedshiftService.running(p) && ClientReserves.get(p.getId(), "redshift") != null && ClientLoadout.known() && ClientLoadout.get().level() >= Bank.LEVEL
                && p.isAlive() && !p.isSpectator() && !p.isInWater() && !p.isInLava() && !p.getAbilities().flying && !p.isPassenger() && !p.isFallFlying();
        boolean forward = p.input.hasForwardImpulse(), jumping = p.input.jumping, sneak = p.isShiftKeyDown();
        if (ride != null) {
            boolean jump = jumping && !jumpHeld;
            if (!jumping) jumpHeld = false;
            if (Bank.steer(p, ride, able, forward, jump, sneak)) p.setYBodyRot(RedshiftGeometry.yaw(ride.along));
            else { ride = null; Arrays.fill(STEPS, 0); }
            // The wall knocks the sprint off them; the ride is a run.
            if (able && forward && !sneak) p.setSprinting(true);
            return;
        }
        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo, step = Math.sqrt(dx * dx + dz * dz);
        write = (write + 1) % STEPS.length;
        STEPS[write] = able ? step : 0;
        if (p.onGround()) grounded = true;
        if (!able || sneak || !forward || !grounded || !p.horizontalCollision) { if (step > .05) heading = new Vec3(dx, 0, dz); return; }
        double pace = 0;
        for (double s : STEPS) pace = Math.max(pace, s);
        ride = Bank.meet(p, heading, pace);
        if (ride == null) return;
        grounded = false;
        jumpHeld = jumping;
        if (Bank.steer(p, ride, true, true, false, false)) p.setSprinting(true);
        else ride = null;
    }

    /** The view leans out with them, a little. */
    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        float lean = Mth.lerp((float) event.getPartialTick(), rollWas, roll);
        if (Math.abs(lean) > .05F && event.getCamera().getEntity() == owner) event.setRoll(event.getRoll() + lean * (float) (double) com.jayptucker.heroesevolved.config.ClientVisualSettings.SPEED_VIEW.get());
    }
}
