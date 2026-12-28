package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.FirstPersonArmGeometry;
import com.jayptucker.heroesevolved.client.HandMotion;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.motion.Gestures;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The numbers behind every gesture, with no photographs: where both hands, shoulders, the head and the torso are in
 * third person at every quarter tick, and how much of each first-person arm is on screen and where. Written to
 * build/motion-preview/lint/LABEL.csv for {@code tools/motion-lint.py}, which holds the rules (a hand up behind the
 * back, a hand under the ground, arms crossed in front of the face, a sliver of arm at the edge of the view), so a rule
 * can change without running the game again. Run it with {@code -Pset=lint} (the animation skill).
 */
final class MotionLint {
    private static long now = 1_000_000;

    private MotionLint() {}

    /** How long each gesture is held for the lint: long enough for an awakening's charge and release. */
    private static int length(ArmPose pose) {
        int asked = Integer.getInteger("heroes.motion.ticks", 0);
        if (asked > 0) return asked;
        return Gestures.held(pose) ? 90 : 16;
    }

    @SuppressWarnings("unchecked")
    static void run(Minecraft mc, Path out) throws IOException {
        var player = mc.player;
        var renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        List<ArmPose> poses = new ArrayList<>();
        String only = System.getProperty("heroes.motion.gestures", "");
        if (only.isBlank()) poses.addAll(List.of(ArmPose.values()));
        else for (String name : only.split(",")) poses.add(ArmPose.valueOf(name.trim()));
        ClientArmPoseState.clock(() -> now);
        StringBuilder csv = new StringBuilder("pose,age,held,fold,turn,tilt,planted,"
                + "rhx,rhy,rhz,lhx,lhy,lhz,rsx,rsy,rsz,lsx,lsy,lsz,"
                + "bx,by,bz,bxr,byr,bzr,hx,hy,hz,ground,"
                + "fr_vis,fr_minx,fr_maxx,fr_miny,fr_maxy,fr_cover,fl_vis,fl_minx,fl_maxx,fl_miny,fl_maxy,fl_cover,"
                + "fr_dx,fr_dy,fr_dz,fr_fx,fr_fy,fr_cap,fl_dx,fl_dy,fl_dz,fl_fx,fl_fy,fl_cap,cover\n");
        for (ArmPose pose : poses) {
            ClientArmPoseState.clear();
            HandMotion.clear();
            now += 100_000;
            long began = now;
            int length = length(pose);
            ClientArmPoseState.set(player.getId(), pose, length);
            for (int f = 0; f <= length * 4; f++) {
                float age = f / 4F;
                now = began + Math.round(age * 50);
                model.setupAnim(player, 0, 0, 400, 0, 0);
                BodyPose body = Gestures.body(pose, ClientArmPoseState.ageTicks(player.getId()));
                Vector3f rh = hand(model.rightArm), lh = hand(model.leftArm);
                Vector3f rl = hand(model.rightLeg, 12), ll = hand(model.leftLeg, 12);
                csv.append(String.format(Locale.ROOT, "%s,%.2f,%d,%.1f,%.1f,%.1f,%d,", pose.name(), age, Gestures.held(pose) ? 1 : 0,
                        body.fold(), body.turn(), body.tilt(), body.feet() > .99F ? 1 : 0));
                csv.append(v(rh)).append(v(lh)).append(v(at(model.rightArm))).append(v(at(model.leftArm)));
                csv.append(v(at(model.body))).append(String.format(Locale.ROOT, "%.4f,%.4f,%.4f,", model.body.xRot, model.body.yRot, model.body.zRot));
                csv.append(v(at(model.head))).append(String.format(Locale.ROOT, "%.2f,", Math.max(rl.y, ll.y)));
                boolean one = HandMotion.oneHanded(pose);
                boolean[] both = new boolean[GW * GH];
                csv.append(first(HumanoidArm.RIGHT, pose, age, false, both)).append(',')
                        .append(first(HumanoidArm.LEFT, pose, age, one, both)).append(',');
                csv.append(aim(HumanoidArm.RIGHT, pose, age, false)).append(',').append(aim(HumanoidArm.LEFT, pose, age, one)).append(',');
                int n = 0;
                for (boolean b : both) if (b) n++;
                csv.append(String.format(Locale.ROOT, "%.3f", n / (float) both.length)).append('\n');
            }
        }
        ClientArmPoseState.clear();
        HandMotion.clear();
        Files.createDirectories(out.getParent());
        Files.writeString(out, csv);
        PreviewQuiet.report("MOTION lint wrote " + poses.size() + " gestures to " + out);
    }

    private static Vector3f at(ModelPart part) { return new Vector3f(part.x, part.y, part.z); }

    private static Vector3f hand(ModelPart part) { return hand(part, 10); }

    /** The far end of a limb, in model pixels (y down, the front is -z). */
    private static Vector3f hand(ModelPart part, float reach) {
        return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).transform(new Vector3f(0, reach, 0)).add(part.x, part.y, part.z);
    }

    private static String v(Vector3f p) { return String.format(Locale.ROOT, "%.2f,%.2f,%.2f,", p.x, p.y, p.z); }

    /** The hand view is 70 degrees high whatever the FOV, in a 1100 by 800 window (as tools/first-person-aim.py). */
    private static final float TAN = (float) Math.tan(Math.toRadians(35)), ASPECT = 1100F / 800;

    /** The screen as a grid of cells, for how much of it the arms cover. */
    private static final int GW = 44, GH = 32;
    private static final int[][] FACES = {{0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 5, 7, 6}};

    /**
     * Marks the grid cells one arm box covers: each face clipped to the front of the camera, projected, and every cell
     * whose centre is inside it marked. Returns the share of the screen this arm covers on its own.
     */
    private static float cover(Matrix4f m, float x0, boolean[] both) {
        Vector3f[] c = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            Vector4f p = m.transform(new Vector4f(((i & 1) == 0 ? x0 : x0 + 4) / 16F, ((i & 2) == 0 ? -2 : 10) / 16F,
                    ((i & 4) == 0 ? -2 : 2) / 16F, 1));
            c[i] = new Vector3f(p.x, p.y, p.z);
        }
        boolean[] mine = new boolean[GW * GH];
        for (int[] face : FACES) {
            List<Vector3f> poly = new ArrayList<>();
            for (int k = 0; k < 4; k++) {
                Vector3f a = c[face[k]], b = c[face[(k + 1) % 4]];
                boolean ain = a.z < -.05F, bin = b.z < -.05F;
                if (ain) poly.add(a);
                if (ain != bin) {
                    float t = (-.05F - a.z) / (b.z - a.z);
                    poly.add(new Vector3f(a).lerp(b, t));
                }
            }
            if (poly.size() < 3) continue;
            float[] sx = new float[poly.size()], sy = new float[poly.size()];
            float minx = 9, maxx = -9, miny = 9, maxy = -9;
            for (int k = 0; k < poly.size(); k++) {
                Vector3f p = poly.get(k);
                sx[k] = p.x / (-p.z * TAN * ASPECT);
                sy[k] = p.y / (-p.z * TAN);
                minx = Math.min(minx, sx[k]); maxx = Math.max(maxx, sx[k]); miny = Math.min(miny, sy[k]); maxy = Math.max(maxy, sy[k]);
            }
            int cx0 = Math.max(0, (int) Math.floor((minx + 1) / 2 * GW)), cx1 = Math.min(GW - 1, (int) Math.floor((maxx + 1) / 2 * GW));
            int cy0 = Math.max(0, (int) Math.floor((miny + 1) / 2 * GH)), cy1 = Math.min(GH - 1, (int) Math.floor((maxy + 1) / 2 * GH));
            for (int gx = cx0; gx <= cx1; gx++) for (int gy = cy0; gy <= cy1; gy++) {
                float u = -1 + (gx + .5F) * 2 / GW, w = -1 + (gy + .5F) * 2 / GH;
                boolean pos = false, neg = false;
                for (int k = 0; k < sx.length; k++) {
                    int l = (k + 1) % sx.length;
                    float cross = (sx[l] - sx[k]) * (w - sy[k]) - (sy[l] - sy[k]) * (u - sx[k]);
                    if (cross > 0) pos = true;
                    else if (cross < 0) neg = true;
                }
                if (!(pos && neg)) mine[gy * GW + gx] = true;
            }
        }
        int n = 0;
        for (int i = 0; i < mine.length; i++) if (mine[i]) { n++; both[i] = true; }
        return n / (float) mine.length;
    }

    /**
     * How much of one first-person arm is on screen (0 to 1, over points spread across its box), the box round the
     * part that is, in screen units (-1 to 1, y up), and the share of the screen it covers. A hidden arm (one-handed
     * gestures) is all off.
     */
    private static String first(HumanoidArm arm, ArmPose pose, float age, boolean hidden, boolean[] both) {
        if (hidden) return "0,0,0,0,0,0";
        PoseStack stack = new PoseStack();
        FirstPersonArmGeometry.pose(stack, arm, pose, 50, age);
        Matrix4f m = stack.last().pose();
        float x0 = arm == HumanoidArm.RIGHT ? -3 : -1, x1 = x0 + 4;
        float covered = cover(m, x0, both);
        int seen = 0, all = 0;
        float minx = 9, maxx = -9, miny = 9, maxy = -9;
        for (int i = 0; i <= 4; i++) for (int j = 0; j <= 12; j++) for (int k = 0; k <= 4; k++) {
            // Only the surface of the box: one of the three is at an edge.
            if (i != 0 && i != 4 && k != 0 && k != 4 && j != 0 && j != 12) continue;
            Vector4f p = m.transform(new Vector4f((x0 + (x1 - x0) * i / 4F) / 16F, (-2 + j) / 16F, (-2 + k) / 16F, 1));
            all++;
            if (p.z >= -.05F) continue;
            float sx = p.x / (-p.z * TAN * ASPECT), sy = p.y / (-p.z * TAN);
            if (Math.abs(sx) > 1 || Math.abs(sy) > 1) continue;
            seen++;
            minx = Math.min(minx, sx); maxx = Math.max(maxx, sx); miny = Math.min(miny, sy); maxy = Math.max(maxy, sy);
        }
        if (seen == 0) return String.format(Locale.ROOT, "0,0,0,0,0,%.3f", covered);
        return String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.3f,%.3f,%.3f", seen / (float) all, minx, maxx, miny, maxy, covered);
    }

    /** A 16 by 9 window, for the shoulder's end of an arm: a wide screen shows more of the sides than the 1100 by 800 one. */
    private static final float WIDE = 16F / 9;

    /**
     * Which way one first-person arm points (camera space: +x right, +y up, -z ahead), where its fist is on screen (9
     * when it is beside or behind the camera), and how much of its cut-off shoulder end shows (0 to 1, in a 16 by 9
     * window): an arm whose shoulder end is in view is a loose block in the air, not an arm held out.
     */
    private static String aim(HumanoidArm arm, ArmPose pose, float age, boolean hidden) {
        if (hidden) return "0,0,0,9,9,0";
        PoseStack stack = new PoseStack();
        FirstPersonArmGeometry.pose(stack, arm, pose, 50, age);
        Matrix4f m = stack.last().pose();
        Vector3f d = m.transformDirection(new Vector3f(0, 1, 0)).normalize();
        float x0 = arm == HumanoidArm.RIGHT ? -3 : -1;
        Vector3f fist = m.transformPosition(new Vector3f((x0 + 2) / 16F, 10 / 16F, 0));
        boolean ahead = fist.z < -.05F;
        // The end is seen only from behind it: the way it faces (back along the arm) has to be toward the eye.
        Vector3f end = m.transformPosition(new Vector3f((x0 + 2) / 16F, -2 / 16F, 0));
        int shown = 0;
        if (end.dot(d) > 0) for (int i = 0; i <= 8; i++) for (int k = 0; k <= 8; k++) {
            Vector3f p = m.transformPosition(new Vector3f((x0 + i / 2F) / 16F, -2 / 16F, (-2 + k / 2F) / 16F));
            if (p.z < -.05F && Math.abs(p.x) < -p.z * TAN * WIDE && Math.abs(p.y) < -p.z * TAN) shown++;
        }
        return String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.3f,%.3f,%.3f", d.x, d.y, d.z,
                ahead ? fist.x / (-fist.z * TAN * ASPECT) : 9, ahead ? fist.y / (-fist.z * TAN) : 9, shown / 81F);
    }
}
