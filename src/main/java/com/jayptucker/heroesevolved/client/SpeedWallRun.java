package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.ClientMomentum;
import com.jayptucker.heroesevolved.network.SpeedWallRunPayload;
import com.jayptucker.heroesevolved.speed.SpeedMovement;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.speed.WallRun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;

/**
 * A speedster who hits a wall fast enough runs up it ({@link WallRun} has the rules and numbers). It is done here, on
 * the runner's own client, because the client owns its movement (as {@link SpeedLedge} and {@link SpeedSkid} do): after
 * every move {@link WallRun#steer} sets the next one, so the climb is as smooth as running and the server only sees the
 * body go up beside a wall, which its move check accepts. The server is told when a run starts and how it ends, so it
 * counts the climb as running and everyone sees the body on the wall.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SpeedWallRun {
    /** The run's last few steps (blocks a tick, 0 when not running): the step that meets the wall is cut short by it. */
    private static final double[] STEPS = new double[WallRun.PACE_TICKS];
    private static int write;
    private static Vec3 heading = Vec3.ZERO;
    /** One run up a wall per touch of the ground: kicking off and meeting the wall again doesn't climb it again. */
    private static boolean grounded = true;
    private static WallRun.Climb climb, vaulted;
    private static int sinceVault = 1000;
    /** Jump was already held when the climb began (a sprint-jump into the wall): only a fresh press kicks off. */
    private static boolean jumpHeld;
    private static LocalPlayer owner;

    private SpeedWallRun() {}

    /** The side of the local player a wall is on while they run up it, or null. */
    public static Direction climbing() { return climb == null ? null : climb.toward; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != owner) { reset(); owner = p; }
        if (p == null) return;
        boolean able = SpeedMovement.accelerating(p) && !p.isInWater() && !p.isInLava() && !p.getAbilities().flying
                && !p.isPassenger() && !p.isFallFlying() && !p.isSpectator();
        boolean forward = p.input.hasForwardImpulse(), jumping = p.input.jumping, sneak = p.isShiftKeyDown();
        if (climb != null) {
            boolean jump = jumping && !jumpHeld;
            if (!jumping) jumpHeld = false;
            WallRun.End end = WallRun.steer(p, climb, able, forward, jump, sneak);
            if (end != WallRun.End.NONE) finish(p, end);
            // Square to the wall, so the body leans straight out from it whichever way the head looks.
            else p.setYBodyRot(climb.toward.toYRot());
            return;
        }
        boolean running = able && p.isSprinting() && !sneak;
        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo, step = Math.sqrt(dx * dx + dz * dz);
        write = (write + 1) % STEPS.length;
        STEPS[write] = running ? step : 0;
        if (running && step > 1.0E-3) heading = new Vec3(dx / step, 0, dz / step);
        if (p.onGround()) grounded = true;
        // A climb that vaulted onto a ledge the cliff steps back to carries on up the next face.
        if (vaulted != null && ++sinceVault <= WallRun.RESUME) {
            if (able && forward && !sneak && !p.onGround() && vaulted.left(p.getY()) > .5
                    && WallRun.touching(p.level(), p, vaulted.toward)) {
                begin(p, vaulted, able);
                return;
            }
        } else vaulted = null;
        if (!able || !grounded || sneak || !forward || !p.horizontalCollision) return;
        double pace = 0;
        for (double s : STEPS) pace = Math.max(pace, s);
        if (pace < WallRun.MIN_PACE) return;
        Direction face = WallRun.wall(p.level(), p, heading);
        if (face == null) return;
        Vec3 into = new Vec3(face.getStepX(), 0, face.getStepZ()), look = p.getLookAngle();
        double flat = Math.sqrt(look.x * look.x + look.z * look.z);
        if (flat > 1.0E-4 && (look.x * into.x + look.z * into.z) / flat < WallRun.HOLD) return;
        // At Vibrate's Momentum a thin wall is shaken through as before, unless the runner looks up at it.
        if (ClientMomentum.get() >= SpeedService.VIBRATE_MOMENTUM && p.getXRot() > WallRun.LOOK_UP && WallRun.thin(p.level(), p, into))
            return;
        begin(p, new WallRun.Climb(face, pace, p.getY()), able);
    }

    private static void begin(LocalPlayer p, WallRun.Climb c, boolean able) {
        climb = c;
        vaulted = null;
        grounded = false;
        jumpHeld = p.input.jumping;
        PacketDistributor.sendToServer(SpeedWallRunPayload.start(c.pace, c.toward));
        p.resetFallDistance();
        // The first stride up the wall is this tick's.
        WallRun.End end = WallRun.steer(p, c, able, true, false, p.isShiftKeyDown());
        if (end != WallRun.End.NONE) finish(p, end);
        else p.setYBodyRot(c.toward.toYRot());
    }

    private static void finish(LocalPlayer p, WallRun.End end) {
        PacketDistributor.sendToServer(SpeedWallRunPayload.end(end, climb.toward));
        if (end == WallRun.End.VAULT) {
            vaulted = climb;
            sinceVault = 0;
            // Back on the ground running: the sprint the wall knocked off comes straight back.
            if (p.input.hasForwardImpulse()) p.setSprinting(true);
        }
        climb = null;
        Arrays.fill(STEPS, 0);
    }

    private static void reset() {
        climb = vaulted = null;
        grounded = true;
        sinceVault = 1000;
        Arrays.fill(STEPS, 0);
    }
}
