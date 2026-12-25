package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.BreachCover;
import com.jayptucker.heroesevolved.client.effects.BreachViewClient;
import com.jayptucker.heroesevolved.network.BreachPassPayload;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.network.BreachWalkPayload;
import com.jayptucker.heroesevolved.vibe.Passage;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Carries this client's own player through a breach, on the frame their eye meets the opening: the place, the step they are in
 * the middle of, the look, the pace and the sway of the hands all turned by the angle between the two mouths, so the picture
 * before and after is the same picture. The server is told and follows ({@code vibe/Passage}); nothing waits for it.
 *
 * <p>Where the body can't be put exactly there (a wall behind the far mouth, a step up, a drop through a floor, or a move the
 * server had to make itself), the body goes where it fits and the <em>eye</em> makes up the difference over a few ticks. While
 * that eye is still short of the far opening it looks out from the near side, which through an open breach is the same sight.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BreachWalkClient {
    /**
     * How far short of the opening they are taken through: past the reach of the camera's near plane, which would otherwise cut
     * a hole in the picture for the frames it is in the doorway. They arrive as far short of the other one, so nothing moves.
     */
    static final double NEAR = .12;

    /** Both mouths of the door they are in: into {@code center}, out of {@code farCenter}. */
    private record Door(int view, Vec3 center, Vec3 normal, float yaw, Vec3 farCenter, Vec3 farNormal, float farYaw, double width, double height, boolean doorway) {
        static Door of(BreachViewPayload v) {
            return new Door(v.id(), v.center(), v.normal(), v.yaw(), v.farCenter(), v.farNormal(), v.farYaw(), v.width(), v.height(), v.doorway());
        }
        Door back() { return new Door(view, farCenter, farNormal, farYaw, center, normal, yaw, width, height, doorway); }
        boolean upright() { return Math.abs(normal.y) < 1e-3 && Math.abs(farNormal.y) < 1e-3; }
        Vec3 turn(Vec3 v) { return VibeGeometry.rotate(v, normal, yaw, farNormal, farYaw); }
        Vec3 map(Vec3 at) { return farCenter.add(turn(at.subtract(center))); }
        double short_(Vec3 eye) { return eye.subtract(farCenter).dot(farNormal); }
    }

    private static @Nullable ClientLevel world;
    private static @Nullable Vec3 eye, middle;
    /** The door they have just been taken through and still stand in, and which way: +1 along its mouths' facing. */
    private static @Nullable Door in;
    private static double side;

    /** The eye catching up with the body: from where, since when, for how long, and the door it is still coming through. */
    private static Vec3 lag = Vec3.ZERO;
    private static double lagAt = -1000, lagFor;
    private static boolean falls;
    private static @Nullable Door lagDoor;
    private static double lagSide;
    private static float turned, tipped;
    /** Third person: the camera follows them out of the far mouth. */
    private static double outAt = -1000;

    /** The server is about to move them itself. */
    private record Led(@Nullable Door door, Vec3 eye, Vec3 at, float yaw, int glide, double when) {}
    private static @Nullable Led led;
    private static int walks;

    private BreachWalkClient() {}

    /** How many doors this client has seen its player through (for previews). */
    public static int walks() { return walks; }

    /**
     * The eye comes out a hair short of the far opening, and seen from there that opening would show the way back through it,
     * for a frame or two: the land they had just left, flashing over the one they were stepping into. So it isn't drawn yet.
     */
    public static boolean comingOut(Vec3 mouth, double facing) {
        return in != null && facing * side < 0 && in.farCenter.distanceToSqr(mouth) < .01
                || lagFor > 0 && lagDoor != null && facing * lagSide < 0 && lagDoor.farCenter.distanceToSqr(mouth) < .01;
    }

    /** Their own ticks, not the world's: the server sets the world's clock back or on now and then, and a glide would be cut short. */
    private static double now(float partial) {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? 0 : (double) p.tickCount + partial;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { reset(null); }

    private static void reset(@Nullable ClientLevel level) {
        world = level; eye = middle = null; in = null; led = null; lagFor = 0; lagDoor = null; outAt = -1000; hung = false;
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (mc.level != world) reset(mc.level);
        if (p == null || world == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        caughtUp(p, partial);
        Vec3 now = p.getEyePosition(partial), body = now.add(0, p.getBbHeight() * .5 - p.getEyeHeight(), 0);
        if (eye == null || eye.distanceToSqr(now) > 16 || p.isPassenger() || p.isSpectator() || !p.isAlive() || mc.getCameraEntity() != p) {
            eye = now; middle = body; in = null;
            return;
        }
        if (in != null) {
            double past = in.short_(now) * side;
            if (past > NEAR * 1.5) in = null;
            // They stepped back before they were out: back they go, to the very same place.
            else if (past < -NEAR * 1.6 && in.view >= 0) {
                Door back = in.back();
                double way = -side;
                in = null;
                carry(p, back, way, true, partial);
            }
        }
        if (in == null) for (BreachViewPayload view : BreachViewClient.doors()) {
            Door d = Door.of(view);
            double was = eye.subtract(d.center).dot(d.normal), is = now.subtract(d.center).dot(d.normal), way = is >= was ? 1 : -1;
            // A real door has one way in from each side (vibe/Doorway): the other way there is only what was always there.
            if (d.doorway && way < 0) continue;
            boolean met = was * way < -NEAR && is * way >= -NEAR && inside(d, now);
            // Ducking, jumping or slanting through with the body in the opening and the eye over its rim still counts.
            if (!met) met = !inside(d, now) && VibeGeometry.crossing(middle, body, d.center, d.normal, d.width, d.height, d.doorway) != null;
            if (!met) continue;
            if (view.route() == BreachViewPayload.ROUTE_OTHER_WORLD) { BreachCover.begin(d.doorway); break; }
            if (carry(p, d, way, false, partial)) break;
        }
        eye = p.getEyePosition(partial);
        middle = eye.add(0, p.getBbHeight() * .5 - p.getEyeHeight(), 0);
    }

    private static boolean inside(Door d, Vec3 at) { return VibeGeometry.inside(at.subtract(d.center), d.normal, d.width, d.height, d.doorway); }

    /** Through they go. False if there is nowhere for a body on the other side. */
    private static boolean carry(LocalPlayer p, Door d, double way, boolean back, float partial) {
        float tall = p.getEyeHeight();
        Vec3 up = new Vec3(0, tall, 0), was = p.position(), old = new Vec3(p.xo, p.yo, p.zo);
        Vec3 feet = d.map(was.add(up)).subtract(up), oldFeet = d.map(old.add(up)).subtract(up);
        Vec3 at = room(p, d, way, feet);
        if (at == null) return false;
        boolean onFoot = p.onGround() && Math.abs(d.normal.y) < .5 && Math.abs(d.farNormal.y) < .5;
        at = Passage.settle(p, world, at, onFoot);
        Vec3 shift = at.subtract(feet);
        Vec3 heading = d.turn(p.getLookAngle());
        float dy = d.upright() || heading.horizontalDistanceSqr() < 1e-6 ? Mth.wrapDegrees(d.farYaw - d.yaw) : Mth.wrapDegrees(VibeGeometry.yaw(heading) - p.getYRot());
        float dp = d.upright() ? 0 : VibeGeometry.pitch(heading) - p.getXRot();
        Vec3 pace = p.getDeltaMovement(), velocity = d.turn(onFoot ? pace.multiply(1, 0, 1) : pace);
        // A door that leans a little would turn some of a runner's pace into the ground: they run on over it instead.
        if (onFoot && velocity.horizontalDistanceSqr() > 1e-9) velocity = velocity.multiply(1, 0, 1).normalize().scale(pace.horizontalDistance());
        if (onFoot) velocity = velocity.with(Direction.Axis.Y, pace.y);
        p.setPos(at);
        Vec3 from = oldFeet.add(shift);
        p.xo = p.xOld = from.x; p.yo = p.yOld = from.y; p.zo = p.zOld = from.z;
        turn(p, dy, dp);
        p.setDeltaMovement(velocity);
        afoot = onFoot;
        PacketDistributor.sendToServer(new BreachWalkPayload(back ? BreachWalkPayload.BACK : BreachWalkPayload.THROUGH, d.view, at, velocity, p.getYRot(), p.getXRot()));
        if (shift.lengthSqr() > 1e-5) catchUp(d, way, shift.reverse(), Math.clamp(shift.length() * 7, 3, 8), false, dy, dp, partial);
        if (!back) { BreachViewClient.carry(d.view, way > 0); walks++; }
        in = d; side = way;
        outAt = now(partial);
        return true;
    }

    /** Turns everything about them that remembers a direction, so nothing swings round to catch up. */
    private static void turn(LocalPlayer p, float dy, float dp) {
        p.setYRot(p.getYRot() + dy); p.yRotO += dy;
        p.setXRot(Mth.clamp(p.getXRot() + dp, -90, 90)); p.xRotO = Mth.clamp(p.xRotO + dp, -90, 90);
        p.yHeadRot += dy; p.yHeadRotO += dy;
        p.yBodyRot += dy; p.yBodyRotO += dy;
        p.yBob += dy; p.yBobO += dy; p.xBob += dp; p.xBobO += dp;
        p.xCloak = p.xCloakO = p.getX(); p.yCloak = p.yCloakO = p.getY(); p.zCloak = p.zCloakO = p.getZ();
    }

    /** The same place across the far mouth if they fit there, else the nearest one out of it that they do. */
    private static @Nullable Vec3 room(LocalPlayer p, Door d, double way, Vec3 feet) {
        AABB box = p.getBoundingBox().move(p.position().reverse()).deflate(.005);
        for (double on = 0; on <= 1.3; on += .1) for (double lift : new double[]{0, .1, .25, .55, 1.05}) {
            Vec3 at = feet.add(d.farNormal.scale(on * way)).add(0, lift, 0);
            if (world.noCollision(p, box.move(at))) return at;
        }
        return null;
    }

    // ---- Land that isn't here yet

    /** They hang at the height they came out at, since the far land's floor is not on this client yet. */
    private static boolean hung;
    /** They came out with their feet on the ground, so they go on as if they still had it under them. */
    private static boolean afoot;

    /**
     * A door can lead past the edge of what this client has loaded. Until that land comes there is no floor to stand on: they
     * would sink, the server would pull them back up, and that stops a run dead. So they keep their pace and don't fall.
     */
    @SubscribeEvent public static void beforeTick(ClientTickEvent.Pre event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.level() != world) return;
        double age = now(0) - outAt;
        boolean bare = age > -2 && age < 60 && !world.getChunkSource().hasChunk(p.getBlockX() >> 4, p.getBlockZ() >> 4);
        // In the air a runner's push is a fifth of what it is on the ground, which showed as a stumble.
        if (bare && afoot) { p.setOnGround(true); p.setDeltaMovement(p.getDeltaMovement().multiply(1, 0, 1)); }
        if (bare == hung || bare && p.isNoGravity()) return;
        hung = bare;
        p.setNoGravity(bare);
        // The floor is here: feet on it, not a hair in it or over it.
        if (!bare) p.setPos(Passage.settle(p, world, p.position(), afoot));
    }

    // ---- The eye catching up

    private static void catchUp(@Nullable Door d, double way, Vec3 from, double ticks, boolean fall, float dy, float dp, float partial) {
        lag = from; lagAt = now(partial); lagFor = ticks; falls = fall; lagDoor = d; lagSide = way; turned = dy; tipped = dp;
    }

    /** Word that the server moves somebody through a door: just before it does. */
    public static void passed(BreachPassPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Entity e = mc.level.getEntity(payload.entity());
        if (e == null) return;
        BreachViewPayload view = payload.view() < 0 ? null : BreachViewClient.door(payload.view());
        if (e == mc.player) {
            led = new Led(view == null ? null : Door.of(view), e.getEyePosition(1), payload.at(), e.getYRot(), payload.glide(), now(0));
            return;
        }
        float dy = Mth.wrapDegrees(payload.yaw() - e.getYRot());
        Vec3 at = payload.at();
        e.setPos(at);
        e.xo = e.xOld = at.x; e.yo = e.yOld = at.y; e.zo = e.zOld = at.z;
        e.setYRot(e.getYRot() + dy); e.yRotO += dy;
        if (e instanceof LivingEntity living) {
            living.yBodyRot += dy; living.yBodyRotO += dy; living.yHeadRot += dy; living.yHeadRotO += dy;
        }
        e.setDeltaMovement(payload.velocity());
        e.lerpTo(at.x, at.y, at.z, e.getYRot(), payload.pitch(), 0);
    }

    /** The server's move has landed: the eye is still where it was, on the other side of the door. */
    private static void caughtUp(LocalPlayer p, float partial) {
        if (led == null) return;
        if (now(partial) - led.when > 10) { led = null; return; }
        if (p.position().distanceToSqr(led.at) > 2.25 || led.eye.distanceToSqr(p.getEyePosition(1)) < .01) return;
        Led l = led;
        led = null;
        Vec3 there = p.getEyePosition(1);
        p.yRotO = p.getYRot(); p.xRotO = p.getXRot();
        in = null; eye = null;
        outAt = now(partial);
        if (l.door == null) {
            // Dropped in at one door, stepping down out of another: only the last of it is seen on this side.
            if (l.glide < 0) catchUp(null, 1, Vec3.directionFromRotation(0, p.getYRot()).scale(-.7).add(0, .9, 0), -l.glide, true, 0, 0, partial);
            if (l.glide > 0 && l.eye.distanceToSqr(there) < 40 * 40) catchUp(null, 1, l.eye.subtract(there), l.glide, false, 0, 0, partial);
            return;
        }
        Vec3 from = l.door.map(l.eye).subtract(there);
        if (from.length() > 3.4) from = from.normalize().scale(3.4);
        double way = there.subtract(l.door.farCenter).dot(l.door.farNormal) < 0 ? -1 : 1;
        boolean fall = !l.door.upright() && from.y > .8;
        catchUp(l.door, way, from, fall ? 5 : Math.clamp(from.length() * 5, 3, 8), fall, Mth.wrapDegrees(p.getYRot() - l.yaw), 0, partial);
        BreachViewClient.carry(l.door.view, way > 0);
        walks++;
    }

    /** Where the eye looks out from while it is still catching up. */
    public record Shot(Vec3 at, float yaw, float pitch) {}

    /** Read at the end of the camera's setup ({@code BreachCameraMixin}); null when the eye is where the head is. */
    public static @Nullable Shot shot(Vec3 at, float yaw, float pitch, boolean detached, float partial) {
        if (lagFor <= 0 || world == null) return null;
        double u = (now(partial) - lagAt) / lagFor;
        if (u >= 1 || u < 0) { lagFor = 0; lagDoor = null; return null; }
        double left = falls ? 1 - u * u : (1 - u) * (1 - u) * (1 + 2 * u);
        Vec3 from = at.add(lag.scale(left));
        Door d = lagDoor;
        if (d != null && !detached && d.short_(from) * lagSide < -NEAR) {
            Door back = d.back();
            return new Shot(back.map(from), yaw - turned, Mth.clamp(pitch - tipped, -90, 90));
        }
        return new Shot(from, yaw, pitch);
    }

    /** From outside, the camera comes out of the door close behind them and falls back to its usual place. */
    @SubscribeEvent public static void distance(CalculateDetachedCameraDistanceEvent event) {
        double age = now(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true)) - outAt;
        if (world == null || age < 0 || age > 12 || event.getCamera().getEntity() != Minecraft.getInstance().player) return;
        double k = age / 12;
        event.setDistance((float) (event.getDistance() * (.2 + .8 * k * k * (3 - 2 * k))));
    }
}
