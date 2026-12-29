package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.BodyMotion;
import com.jayptucker.heroesevolved.flight.FlightVisualGeometry;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.pyro.PyroGeometry;
import com.jayptucker.heroesevolved.speed.SpeedMotion;
import com.jayptucker.heroesevolved.speed.WallRun;
import net.minecraft.core.Direction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * The fighting styles turn the whole body, not just the limbs. Firebending: the roundhouse twists the hips round with
 * the kick, the sweep kick spins once on the planted foot, a jet step leans away from its jet, and the flip kick turns a
 * full backflip. Lightning: the shoulders snap into each spark, the clap leans in, the slam drops to one knee. Water: the
 * whip winds away and cracks through, the wheel spins, the vault flips, and a surfer stands sideways on the wave. A
 * speedster's skid drops onto a knee side-on, or leans low over a braking hand. Only the model turns; the camera never
 * does.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FightingStylePoseRenderer {
    /** Each player's whole-body turn as last drawn, so an afterimage left this tick leans as the body did. */
    private static final Map<Integer, Turn> LAST = new HashMap<>();

    /**
     * A whole-body turn as drawn: the yaw it turns about (the body's, or a wall's), then twist, pitch and roll in degrees,
     * the drop, the shift back along the axis and the shift to the right of it in blocks, and the game tick it was drawn on.
     */
    public record Turn(float axis, float twist, float pitch, float roll, float drop, float back, float side, long at) {
        /** Turns a stack standing at the feet (before the body's own yaw) as the body is turned. */
        public void apply(PoseStack stack) {
            double yaw = Math.toRadians(axis);
            stack.translate(Math.sin(yaw) * back - Math.cos(yaw) * side, .9 - drop, -Math.cos(yaw) * back - Math.sin(yaw) * side);
            stack.mulPose(Axis.YP.rotationDegrees(-axis));
            stack.mulPose(Axis.YP.rotationDegrees(twist));
            stack.mulPose(Axis.ZP.rotationDegrees(roll));
            stack.mulPose(Axis.XP.rotationDegrees(pitch));
            stack.mulPose(Axis.YP.rotationDegrees(axis));
            stack.translate(0, -.9, 0);
        }
    }

    /** The turn {@code player}'s body was last drawn with, if that was this tick or the last; null if it stands upright
     *  or wasn't drawn (your own body in first person). */
    public static Turn turn(Player player) {
        Turn t = LAST.get(player.getId());
        return t == null || player.level().getGameTime() - t.at > 1 ? null : t;
    }

    private FightingStylePoseRenderer() {}

    // Last, so a handler that hides or replaces this body (a shapeshifter's stand-in, a cyclone) has already spoken.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        ArmPose pose = ClientArmPoseState.get(player.getId());
        if (!player.isAlive()) return;
        boolean posed = pose != null;
        float age = ClientArmPoseState.ageTicks(player.getId());
        float body = Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot);
        float handed = player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        float twist = 0, pitch = 0, roll = 0, drop = 0, back = 0, axis = body;
        if (posed) switch (pose) {
            // Fire: the punches' turn, the kick's lean and Dragon Coil's turn are on the rig (pyro/PyroMotion); only the
            // whole body's turn, spin, roll, flip and drop are here.
            case FIRE_KICK, VIBE_KICK, AURORA_KICK -> {
                float swing = Mth.sin(Mth.PI * Mth.clamp(age / 10F, 0, 1));
                twist = 48 * handed * swing;
                pitch = -10 * swing;
            }
            case FIRE_SWEEP_KICK, AURORA_SWEEP -> {
                float spin = Mth.clamp(age / PyroGeometry.SWEEP_SPIN, 0, 1);
                twist = 360 * handed * (1 - (1 - spin) * (1 - spin));
                drop = .18F * smooth(age / 2F) * (1 - smooth((age - 10) / 4F));
            }
            case FIRE_STEP -> {
                Vec3 travel = FlightVisualGeometry.travel(player);
                double yaw = Math.toRadians(body);
                double sideways = travel.x * -Math.cos(yaw) + travel.z * -Math.sin(yaw);
                float lean = 1 - smooth((age - 3) / 6F);
                roll = (float) Math.clamp(sideways * 18, -16, 16) * lean;
            }
            // The Bounce turns over the same way; its tuck is invisibility/ForceMotion's.
            case FIRE_FLIP, FORCE_FLIP, AURORA_BACKFLIP -> pitch = -360 * smooth(age / PyroGeometry.FLIP_SPIN);
            // Dragon Coil's landing: dropped into a low stance (the lean into the palm is pyro/PyroMotion's).
            // Shapeshifting: over and over, as a ball; once round, behind the tail; and nose first.
            case SHIFT_ROLL -> { pitch = (age * 34) % 360; drop = .5F; }
            case SHIFT_TAIL -> { float spin = Mth.clamp((age - .5F) / 6, 0, 1); twist = 360 * handed * (1 - (1 - spin) * (1 - spin)); }
            case SHIFT_BALL -> pitch = 24 * Mth.sin(age * .42F);
            case SHIFT_DIVE -> pitch = 62 * smooth(age / 3F);
            // Regeneration, dead as far as anyone can tell: flat on their face, all at once.
            case REGEN_DROP -> { float fell = com.jayptucker.heroesevolved.regeneration.RegenMotion.fallen(age); pitch = 88 * fell; drop = .76F * fell; }
            case FIRE_PALM -> drop = .32F * smooth(age / 2F) * (1 - smooth((age - 11) / 4F));
            // Lightning: a lean along a flash sideways (the rest of her body is electro/ElectroMotion's).
            case ELECTRO_STEP -> {
                Vec3 travel = FlightVisualGeometry.travel(player);
                double yaw = Math.toRadians(body);
                double sideways = travel.x * -Math.cos(yaw) + travel.z * -Math.sin(yaw);
                roll = (float) Math.clamp(sideways * 14, -20, 20) * (1 - smooth((age - 2) / 5F));
            }
            // Water: the body flows with the arms. The whip winds away and cracks through, the heave leans back then
            // drives forward, the wheel spins once, the vault flips over backward, the surfer stands sideways on the
            // wave and leans into each turn.
            // The whip, snare, heave, lash, backhand, daggers and call wind and fold at the waist on the rig
            // (hydro/HydroMotion); only the whole-body spin, flip, skate and ride are here.
            case WATER_WHEEL -> {
                float spin = Mth.clamp(age / com.jayptucker.heroesevolved.hydro.HydroGeometry.WHEEL_SPIN, 0, 1);
                twist = 360 * handed * (1 - (1 - spin) * (1 - spin));
                drop = .14F * smooth(age / 2F) * (1 - smooth((age - 10) / 4F));
            }
            case WATER_FLOW -> {
                Vec3 travel = FlightVisualGeometry.travel(player);
                double yaw = Math.toRadians(body);
                double sideways = travel.x * -Math.cos(yaw) + travel.z * -Math.sin(yaw);
                roll = (float) Math.clamp(sideways * 16, -14, 14) * (1 - smooth((age - 3) / 6F));
            }
            case WATER_VAULT -> pitch = -360 * smooth(age / com.jayptucker.heroesevolved.hydro.HydroGeometry.VAULT_FLIP);
            case WATER_SURF -> {
                float settle = smooth(age / 4F);
                float turn = Mth.clamp(Mth.wrapDegrees(player.getYRot() - player.yRotO) * .9F, -18, 18);
                twist = 58 * handed * settle;
                roll = -turn * settle;
                drop = (.12F + .04F * Mth.sin(age * .21F)) * settle;
            }
            // Taken off their feet by it, they turn over once in its grip.
            case WATER_FLUNG -> { pitch = 360 * smooth(age / 13F); roll = 20 * Mth.sin(Mth.PI * Mth.clamp(age / 16F, 0, 1)); }
            case WATER_LEAP -> pitch = 16 * Mth.sin(Mth.PI * Mth.clamp(age / 14F, 0, 1));
            // The shared styles: the shoulders turn into every blow, the haymaker and hook twist the hips, the hammer and
            // headbutt pitch forward into the target, the slide drops onto a hip leaning back, the spin turns once, the
            // tackle drives the shoulder down, and a side step leans along its line.
            case STYLE_JAB, STYLE_CROSS -> {
                float punch = smooth(age / 1.4F) * (1 - smooth((age - 4) / 4F));
                twist = (pose == ArmPose.STYLE_CROSS ? 12 : -9) * handed * punch;
            }
            // The hammer (Matter Assembly's finisher) arches and folds on the rig: assembly/AssemblyMotion.
            case SPEED_SLIDE -> {
                float on = smooth(age / 1.5F) * (1 - smooth((age - 8) / 4F));
                drop = .5F * on;
                pitch = -22 * on;
            }
            case STYLE_SIDESTEP -> {
                Vec3 travel = FlightVisualGeometry.travel(player);
                double yaw = Math.toRadians(body);
                double sideways = travel.x * -Math.cos(yaw) + travel.z * -Math.sin(yaw);
                roll = (float) Math.clamp(sideways * 14, -16, 16) * (1 - smooth((age - 3) / 5F));
            }
            // The broken blade's great cut: once round under it (worldwalking/WorldwalkingGeometry.rend).
            case WW_REND -> { twist = com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.rendTurn(age) * handed; drop = .1F * smooth(age / 3F) * (1 - smooth((age - 12) / 5F)); }
            // Heavyweight: the body goes round with whatever it is swinging; the roll goes over a shoulder.
            case HEAVY_SPIN, HEAVY_ULT_SWING -> twist = -com.jayptucker.heroesevolved.heavyweight.HeavyweightMotion.round(pose, age);
            case HEAVY_TUCK -> { pitch = 360 * smooth(age / 9F); drop = .3F * smooth(age / 2F) * (1 - smooth((age - 8) / 4F)); }
            case HEAVY_SLIP -> drop = .5F * smooth(age / 2F) * (1 - smooth((age - 7) / 5F));
            // Willow's low turn: once round on the front foot, the cane at the end of the arm.
            case OG_SWEEP -> {
                float spin = Mth.clamp(age / 8F, 0, 1);
                twist = 360 * handed * (1 - (1 - spin) * (1 - spin));
                drop = .16F * smooth(age / 2F) * (1 - smooth((age - 9) / 4F));
            }
            // Entropy: folded over the hand that is on somebody's head, and heels first onto old ground.
            case ENT_VAULT -> pitch = 38 * smooth(age / 4F) * (1 - smooth((age - 8) / 6F));
            case ENT_STOMP -> pitch = -16 * smooth(age / 4F);
            case CRYO_SPIN -> {
                float spin = Mth.clamp(age / 9F, 0, 1);
                twist = 360 * handed * (1 - (1 - spin) * (1 - spin));
            }
            // Blur Boxing's skids. Back: thrown back, turning side-on and dropping onto one knee, leaning forward over
            // the hand that drags in front, then rising. Sideways: crouched low and leaning away from the slide, over
            // the trailing hand on the ground.
            case SPEED_SKID_BACK -> {
                float thrown = smooth(age) * (1 - smooth((age - 1.5F) / 2F));
                float kneel = smooth((age - 1) / 2.5F) * (1 - smooth((age - 12) / 5F));
                drop = .45F * kneel;
                pitch = 22 * kneel - 6 * thrown;
                twist = -42 * handed * smooth(age / 4F) * (1 - smooth((age - 12) / 5F));
            }
            case SPEED_SKID_LEFT, SPEED_SKID_RIGHT -> {
                float on = smooth(age / 1.5F) * (1 - smooth((age - 9) / 5F));
                // A positive roll tips the head to the body's right; lean away from the way the skid goes.
                roll = (pose == ArmPose.SPEED_SKID_RIGHT ? -26 : 26) * on;
                drop = .4F * on;
                pitch = 8 * on;
            }
            // A runner's hockey stop: turned side-on to the run (the rear shoulder back), leaning away from it.
            case SPEED_SKID_STOP -> {
                float on = smooth(age / 1.5F) * (1 - smooth((age - 9) / 5F));
                twist = -68 * handed * on;
                roll = 24 * handed * on;
                drop = .38F * on;
                pitch = 4 * on;
            }
            // Geokinesis's earthbending (Hung Gar): the body sits low and wide, turns behind its punches, leans over a
            // shove or a slam, and rides an Earth Surf side-on.
            // Held level from one move to the next (a ramp from standing bobbed the body at every change).
            // The turns, folds and leans are GeoMotion's on the rig (phasing/GeoMotion), with the feet planted; only how
            // low the body sits is here.
            case EARTH_STANCE, EARTH_LISTEN, EARTH_LIFT, EARTH_RAISE, EARTH_WALL, EARTH_HEAVE, EARTH_TENT, EARTH_CRUSH,
                    EARTH_SHOVE, EARTH_AWAKEN -> drop = .1F;
            case EARTH_STRIKE, EARTH_GAUNTLET, EARTH_CLAW -> drop = .08F;
            case EARTH_STOMP -> {
                float lift = smooth(age / 2.5F) * (1 - smooth((age - 2.5F) / 1.5F));
                drop = .12F * smooth((age - 3) / 1.5F) - .06F * lift;
            }
            case EARTH_SLAM -> drop = .14F * smooth((age - 1) / 2F);
            case EARTH_SURF -> {
                float settle = smooth(age / 4F);
                float turn = Mth.clamp(Mth.wrapDegrees(player.getYRot() - player.yRotO) * .9F, -18, 18);
                twist = 50 * handed * settle;
                roll = -turn * settle;
                drop = (.14F + .03F * Mth.sin(age * .25F)) * settle;
            }
            case EARTH_SLIDE_LEFT, EARTH_SLIDE_RIGHT -> {
                float on = smooth(age / 1.5F) * (1 - smooth((age - 8) / 5F));
                roll = (pose == ArmPose.EARTH_SLIDE_RIGHT ? -9 : 9) * on;
                drop = .16F * on;
            }
            // Superspeed up a wall: the whole body leans out from the face it runs up with the feet kept on it (the legs
            // and fists pump on the rig, speed/SpeedMotion), swings forward over the hand slapped on the lip, or
            // backflips off it. Leaning about the waist would push the feet into the wall, so the body is moved back.
            case SPEED_WALL_RUN -> {
                axis = wallYaw(player, body);
                pitch = -SpeedMotion.WALL_LEAN;
                back = wallBack(SpeedMotion.WALL_LEAN);
                drop = WALL_DROP;
            }
            case SPEED_WALL_VAULT -> {
                float over = Beats.move(age, 0, SpeedMotion.PLANTED, Ease.SNAP);
                float land = Beats.move(age, SpeedMotion.THROUGH, SpeedMotion.LANDED, Ease.SMOOTH);
                pitch = Mth.lerp(over, -SpeedMotion.WALL_LEAN, 30) * (1 - land);
                back = wallBack(SpeedMotion.WALL_LEAN) * (1 - over);
                drop = Mth.lerp(over, WALL_DROP, .2F) * (1 - land);
            }
            case SPEED_WALL_FLIP -> {
                float turn = Beats.move(age, 0, SpeedMotion.FLIPPED, Ease.SMOOTH);
                pitch = -SpeedMotion.WALL_LEAN - (360 - SpeedMotion.WALL_LEAN) * turn;
                back = wallBack(SpeedMotion.WALL_LEAN) * (1 - Beats.move(age, 0, 3, Ease.SMOOTH));
                drop = .22F * Beats.move(age, .5F, SpeedMotion.TUCKED, Ease.SMOOTH)
                        * (1 - Beats.move(age, SpeedMotion.FLIPPED - 2, SpeedMotion.FLIPPED + 2, Ease.SMOOTH));
            }
            // Sylar's last cut (endgame/LastCutMotion): flung back off the blade and over backward, down on the shoulders,
            // sliding on the back; then sat up and onto a knee. And in the hole's pull, flat out on the front, hanging on.
            case END_THROWN, END_RISE, END_CLING -> {
                float[] turn = com.jayptucker.heroesevolved.endgame.LastCutMotion.whole(pose, age, com.jayptucker.heroesevolved.client.hole.LastCutClient.mirrored(player));
                pitch = turn[0];
                roll = turn[1] * handed;
                twist = turn[2] * handed;
                drop = turn[3];
            }
            // The ending that is undone (endgame/UndoneMotion): thrown off him and over and over along the ground; and up off it.
            case END_HURLED, END_BRACED, END_WITNESS -> {
                float[] turn = com.jayptucker.heroesevolved.endgame.UndoneMotion.whole(pose, age, com.jayptucker.heroesevolved.client.hole.UndoneFilm.turns(player));
                pitch = turn[0];
                roll = turn[1] * handed;
                twist = turn[2] * handed;
                drop = turn[3];
            }
            // And every other time they tried (endgame/TriesMotion): sat down on the ground.
            case END_SITS -> drop = com.jayptucker.heroesevolved.endgame.TriesMotion.drop(pose);
            // (Falling through space on the way to the End, they are turned over where they are drawn: PlungeArt.)
            case END_SWEPT -> { if (!com.jayptucker.heroesevolved.client.effects.setpiece.PlungeArt.falling()) {
                // The black hole's inrush: off the feet, tumbling over backward and rolling as it hauls them in.
                // Thrown out over the End's island: once round, to come down on their feet.
                float thrown = com.jayptucker.heroesevolved.client.effects.setpiece.PlungeArt.thrown(age);
                pitch = thrown >= 0 ? -360 * thrown : -16 * age;
                roll = thrown >= 0 ? 24 * Mth.sin(thrown * Mth.PI) * handed : 25 * Mth.sin(age * .2F);
                twist = thrown >= 0 ? 0 : 5 * age * handed;
            } }
            // Redshift: once round on a hand, head over heels over the top, spun on the spot; swinging a foe they face it.
            case RS_SWEEP, RS_LOW, RS_OVER, RS_CURL, RS_ESCAPE -> {
                float[] turn = com.jayptucker.heroesevolved.redshift.RedshiftMotion.whole(pose, age);
                twist = -turn[0] * handed;
                pitch = turn[1];
            }
            case RS_FLING_RIGHT, RS_FLING_LEFT -> twist = com.jayptucker.heroesevolved.client.effects.setpiece.RedshiftGlow.swinging(player, body, event.getPartialTick());
            default -> posed = false;
        }
        // Carried across every change of gesture, so a dodge cut short or a blow thrown out of a stance never snaps.
        float[] turn = BodyMotion.whole(player, posed, new float[]{twist, pitch, roll, drop, back});
        // Duplication waking: they step out to one side, and whoever else they are to the other (client/effects/setpiece/DupArt).
        float side = pose == ArmPose.DUP_AWAKEN ? handed * (float) com.jayptucker.heroesevolved.duplication.DuplicationMotion.aside(age) : 0;
        if (turn == null && side != 0) turn = new float[5];
        if (turn == null || (turn[0] == 0 && turn[1] == 0 && turn[2] == 0 && turn[3] == 0 && turn[4] == 0 && side == 0)) {
            LAST.remove(player.getId());
            return;
        }
        Turn drawn = new Turn(axis, turn[0], turn[1], turn[2], turn[3], turn[4], side, player.level().getGameTime());
        LAST.put(player.getId(), drawn);
        PoseStack stack = event.getPoseStack();
        PoseBracket.open(stack, player, PoseBracket.Kind.PLAYER);
        drawn.apply(stack);
    }

    @SubscribeEvent
    public static void post(RenderPlayerEvent.Post event) {
        PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) LAST.clear();
    }

    /** How far the hips sit from a wall the body runs up (blocks): far enough that a foot driven up to the face barely
     *  touches it, near enough that the stride's high foot strikes it. */
    private static final float WALL_GAP = .62F;
    /** How far a wall run's body drops (blocks), so the trailing foot still ends at the box's floor. */
    private static final float WALL_DROP = .08F;

    /** How far back to move a body leaning {@code lean} degrees out from a wall so its hips sit {@link #WALL_GAP} from
     *  the face: leaning about the waist (0.9 up) brings the hips (0.2 lower) toward the wall. */
    private static float wallBack(float lean) {
        return WALL_GAP - .3F + .197F * Mth.sin(lean * Mth.DEG_TO_RAD);
    }

    /** The yaw of the wall a player runs up: the local runner's own climb knows it; for anyone else, the side of their
     *  box pressed to a wall nearest where the body faces, or the body's own yaw. */
    private static float wallYaw(Player player, float body) {
        if (player == net.minecraft.client.Minecraft.getInstance().player) {
            Direction mine = com.jayptucker.heroesevolved.client.SpeedWallRun.climbing();
            if (mine != null) return mine.toYRot();
        }
        Vec3 facing = Vec3.directionFromRotation(0, body);
        Direction best = null;
        double bestDot = -2;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!WallRun.touching(player.level(), player, d)) continue;
            double dot = facing.x * d.getStepX() + facing.z * d.getStepZ();
            if (dot > bestDot) { best = d; bestDot = dot; }
        }
        return best == null ? body : best.toYRot();
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
