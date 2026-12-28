import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.*;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.TriesMarks;
import com.jayptucker.heroesevolved.client.hole.BurstLens;
import com.jayptucker.heroesevolved.client.hole.TriesFilm;
import com.jayptucker.heroesevolved.client.hole.TriesLens;
import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.jayptucker.heroesevolved.endgame.*;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.*;
import com.jayptucker.heroesevolved.entity.client.KneeLeg;
import com.jayptucker.heroesevolved.motion.*;
import com.jayptucker.heroesevolved.story.actor.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.joml.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.Math;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Pictures of Sylar's last cut with no game running (tools/cut-stills.py): the bodies posed by the mod's own code, over a plain
 * checked floor, through the film's own lens (client/hole/BurstLens). For judging poses and framing, not effects or skins.
 */
public class CutStills {
    static final class Fig extends PlayerModel<Player> implements LeaningModel {
        Lean lean; Fig(ModelPart p) { super(p, false); }
        public Lean heroes$lean() { return lean; } public void heroes$lean(Lean l) { lean = l; } public boolean heroes$bent() { return true; } public boolean heroes$slim() { return false; }
    }
    static Fig fig() { return new Fig(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot()); }

    static int W = 640, H = 360; static float FOV = 70, ROLL;
    static int[] rgb; static float[] depth; static Matrix4f view, proj; static BufferedImage skin; static int tint;
    static Vec3 eye;

    static void begin(TempestCamera.Shot shot) {
        rgb = new int[W * H]; depth = new float[W * H]; Arrays.fill(depth, Float.MAX_VALUE);
        eye = shot.at();
        view = new Matrix4f().rotate(new Quaternionf().rotationYXZ((float) Math.PI - shot.yaw() * Mth.DEG_TO_RAD, -shot.pitch() * Mth.DEG_TO_RAD, -ROLL * Mth.DEG_TO_RAD).conjugate());
        proj = new Matrix4f().setPerspective(FOV * Mth.DEG_TO_RAD, W / (float) H, .05F, 400);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) rgb[y * W + x] = 0x14101c + (y * 20 / H) * 0x010102;
        // the ground: end stone squares
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            Vector3f d = new Vector3f(((x + .5F) / W * 2 - 1) * (float) Math.tan(FOV / 2 * Mth.DEG_TO_RAD) * W / H, (1 - (y + .5F) / H * 2) * (float) Math.tan(FOV / 2 * Mth.DEG_TO_RAD), -1);
            new Matrix4f(view).invert().transformDirection(d);
            if (d.y >= -1e-4) continue;
            double k = -eye.y / d.y; if (k > 60) continue;
            double gx = eye.x + d.x * k, gz = eye.z + d.z * k;
            boolean odd = ((int) Math.floor(gx) + (int) Math.floor(gz) & 1) != 0;
            float fog = (float) Math.max(0, 1 - k / 60);
            int c = odd ? 0xB9B48A : 0xA6A178;
            if (Math.abs(gz) < .03) c = 0xC05040;
            rgb[y * W + x] = mul(c, .35F + .5F * fog); depth[y * W + x] = (float) k;
        }
    }
    static int mul(int c, float k) { return ((int) Math.min(255, (c >> 16 & 255) * k)) << 16 | ((int) Math.min(255, (c >> 8 & 255) * k)) << 8 | (int) Math.min(255, (c & 255) * k); }

    static final class Sink implements VertexConsumer {
        final List<float[]> v = new ArrayList<>(); float[] cur;
        public VertexConsumer addVertex(float x, float y, float z) { cur = new float[8]; cur[0] = x; cur[1] = y; cur[2] = z; v.add(cur); return this; }
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        public VertexConsumer setUv(float u, float w) { cur[3] = u; cur[4] = w; return this; }
        public VertexConsumer setUv1(int u, int w) { return this; } public VertexConsumer setUv2(int u, int w) { return this; }
        public VertexConsumer setNormal(float x, float y, float z) { cur[5] = x; cur[6] = y; cur[7] = z; return this; }
        void flush() { for (int i = 0; i + 3 < v.size(); i += 4) { tri(v.get(i), v.get(i + 1), v.get(i + 2)); tri(v.get(i), v.get(i + 2), v.get(i + 3)); } v.clear(); }
    }
    static void tri(float[] a, float[] b, float[] c) {
        Vector4f[] p = new Vector4f[3]; float[][] s = {a, b, c}; float[] sx = new float[3], sy = new float[3], iw = new float[3];
        for (int i = 0; i < 3; i++) {
            p[i] = new Vector4f(s[i][0], s[i][1], s[i][2], 1); view.transform(p[i]); float z = -p[i].z; if (z < .05F) return;
            proj.transform(p[i]); sx[i] = (p[i].x / p[i].w + 1) / 2 * W; sy[i] = (1 - p[i].y / p[i].w) / 2 * H; iw[i] = 1 / z;
        }
        float area = (sx[1] - sx[0]) * (sy[2] - sy[0]) - (sx[2] - sx[0]) * (sy[1] - sy[0]); if (Math.abs(area) < 1e-6) return;
        int x0 = (int) Math.max(0, Math.min(sx[0], Math.min(sx[1], sx[2]))), x1 = (int) Math.min(W - 1, Math.max(sx[0], Math.max(sx[1], sx[2])) + 1);
        int y0 = (int) Math.max(0, Math.min(sy[0], Math.min(sy[1], sy[2]))), y1 = (int) Math.min(H - 1, Math.max(sy[0], Math.max(sy[1], sy[2])) + 1);
        float light = .55F + .3F * Math.max(0, a[6]) + .15F * Math.abs(a[5]) ;
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float px = x + .5F, py = y + .5F;
            float w0 = ((sx[1] - px) * (sy[2] - py) - (sx[2] - px) * (sy[1] - py)) / area, w1 = ((sx[2] - px) * (sy[0] - py) - (sx[0] - px) * (sy[2] - py)) / area, w2 = 1 - w0 - w1;
            if (w0 < 0 || w1 < 0 || w2 < 0) continue;
            if (thin && (x + y & 1) != 0) continue;
            float z = 1 / (w0 * iw[0] + w1 * iw[1] + w2 * iw[2]); int i = y * W + x; if (z >= depth[i]) continue;
            float u = (w0 * a[3] * iw[0] + w1 * b[3] * iw[1] + w2 * c[3] * iw[2]) * z, v = (w0 * a[4] * iw[0] + w1 * b[4] * iw[1] + w2 * c[4] * iw[2]) * z;
            int t = tint < 0 ? -tint : skin.getRGB(Math.clamp((int) (u * 64), 0, 63), Math.clamp((int) (v * 64), 0, 63)); if (tint >= 0 && (t >>> 24) < 30) continue;
            if (tint > 0) t = mix(t, tint, .45F);
            depth[i] = z; rgb[i] = mul(t, light);
        }
    }
    /** Whether what is drawn is to be seen through (every other dot of it). */
    static boolean thin;
    static int mix(int a, int b, float k) { int o = 0; for (int s = 0; s < 24; s += 8) o |= (int) ((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s; return o; }

    /** One body at feet {@code at}: yaws in Minecraft degrees. */
    static void body(Vec3 at, float bodyYaw, float headYaw, float headPitch, ArmPose pose, float age, int color, boolean shards, boolean mirrored) {
        Fig m = fig(); m.young = false; tint = color;
        m.head.yRot = Mth.wrapDegrees(headYaw - bodyYaw) * Mth.DEG_TO_RAD; m.head.xRot = headPitch * Mth.DEG_TO_RAD;
        m.rightArm.zRot = .05F; m.leftArm.zRot = -.05F;
        PoseStack st = new PoseStack(); st.translate(at.x, at.y, at.z);
        if (pose != null) {
            float[] w = LastCutMotion.whole(pose, age, mirrored);
            new com.jayptucker.heroesevolved.render.FightingStylePoseRenderer.Turn(bodyYaw, w[2], w[0], w[1], w[3], 0, 0, 0).apply(st);
            if (TriesPoses.owns(pose)) TriesPoses.limbs(m, pose, age, m.rightArm, m.leftArm, -1);
            else if (UndonePoses.owns(pose)) UndonePoses.limbs(m, pose, age, m.rightArm, m.leftArm, -1);
            else CutPoses.limbs(m, pose, age, age, m.rightArm, m.leftArm, -1);
            BodyPose bent = Gestures.body(pose, age); BodyMotion.bend(m, mirrored ? bent.mirrored() : bent);
            if (pose == ArmPose.END_STAB && age + LastCutGeometry.BLINK_IN >= LastCutGeometry.THRUST - 2) {
                Vec3 s = LastCutGeometry.front(at, F.reverse()), grip = LastCutGeometry.grip(s, F, age + LastCutGeometry.BLINK_IN), lead = LastCutGeometry.fist(grip, F, true);
                miss = BodyMotion.hold(m, 1, model(at, bodyYaw, lead), model(at, bodyYaw, LastCutGeometry.fist(grip, F, false)), model(at, bodyYaw, lead.add(LastCutGeometry.along(F))), 1);
                if (told.add(age)) System.out.printf("age %.1f: fists off the grip by %.2f pixels%n", age, miss);
            }
            if (fists != null) {
                miss = BodyMotion.hold(m, 1, model(at, bodyYaw, fists[0]), model(at, bodyYaw, fists[1]), model(at, bodyYaw, fists[2]), 1);
                if (!thin && told.add(age)) System.out.printf("age %.1f: fists off the grip by %.2f pixels%n", age, miss);
            }
        }
        st.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        st.scale(-1, -1, 1); st.scale(.9375F, .9375F, .9375F); st.translate(0, -1.501F, 0);
        Sink sink = new Sink();
        m.renderToBuffer(shift(st), sink, 0, 0, -1); sink.flush();
        if (shards) {
            st.pushPose(); m.body.translateAndRotate(st); tint = -0xE8ECF4;
            float[][] sh = {{-1.4F, 3.6F, 2.6F}, {1.6F, 4.8F, 1.8F}, {.3F, 7.4F, 3.1F}, {-2.6F, 8.8F, 1.4F}, {2.7F, 2.2F, 1.2F}};
            for (float[] f : sh) box(st, f[0], f[1], -2.2F - f[2] / 2, .5F, .8F, f[2] / 2);
            st.popPose();
        }
    }
    /** One of the actors, or him, on their own frames (story/actor/ActorMotion, RuptureMotion), as their renderers draw them. */
    static void actor(Vec3 at, float bodyYaw, float headYaw, float pitch, float[] f, int color) {
        if (f == null) { body(at, bodyYaw, headYaw, pitch, null, 0, color, false, false); return; }
        Fig m = fig(); m.young = false; tint = color;
        float lookX = pitch * Mth.DEG_TO_RAD, lookY = Mth.wrapDegrees(headYaw - bodyYaw) * Mth.DEG_TO_RAD;
        m.rightArm.zRot = .05F; m.leftArm.zRot = -.05F;
        limb(m.rightArm, f, ActorMotion.RIGHT_ARM, f[ActorMotion.ARMS], f[ActorMotion.AIM_RIGHT] * lookX, f[ActorMotion.AIM_RIGHT] * lookY);
        limb(m.leftArm, f, ActorMotion.LEFT_ARM, f[ActorMotion.ARMS], f[ActorMotion.AIM_LEFT] * lookX, f[ActorMotion.AIM_LEFT] * lookY);
        limb(m.rightLeg, f, ActorMotion.RIGHT_LEG, f[ActorMotion.LEGS], 0, 0); limb(m.leftLeg, f, ActorMotion.LEFT_LEG, f[ActorMotion.LEGS], 0, 0);
        m.head.xRot = f[ActorMotion.HEAD] + lookX; m.head.yRot = lookY + f[ActorMotion.HEAD + 1];
        m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm); m.jacket.copyFrom(m.body); m.hat.copyFrom(m.head); m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg);
        BodyMotion.bend(m, ActorMotion.body(f));
        PoseStack st = new PoseStack(); st.translate(at.x, at.y - f[ActorMotion.DROP], at.z);
        st.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        float laid = f[ActorMotion.LAID];
        if (laid > 0) { st.translate(0, .9 - .78 * laid, 0); st.mulPose(Axis.XP.rotationDegrees(90 * laid)); st.translate(0, -.9, 0); }
        st.scale(-1, -1, 1); st.scale(.9375F, .9375F, .9375F); st.translate(0, -1.501F, 0);
        Sink sink = new Sink(); boolean right = f[ActorMotion.KNEES] > .01F, left = f[ActorMotion.KNEES + 1] > .01F;
        m.rightLeg.visible = m.rightPants.visible = !right; m.leftLeg.visible = m.leftPants.visible = !left;
        PoseStack to = shift(st); m.renderToBuffer(to, sink, 0, 0, -1);
        if (right) KneeLeg.right().render(m.rightLeg, m.rightPants, f[ActorMotion.KNEES], to, sink, 0, 0, -1);
        if (left) KneeLeg.left().render(m.leftLeg, m.leftPants, f[ActorMotion.KNEES + 1], to, sink, 0, 0, -1);
        sink.flush();
    }
    static void limb(ModelPart part, float[] f, int at, float weight, float x, float y) {
        part.xRot = Mth.lerp(weight, part.xRot, f[at] + x); part.yRot = Mth.lerp(weight, part.yRot, f[at + 1] + y); part.zRot = Mth.lerp(weight, part.zRot, f[at + 2]);
    }
    static float miss;
    /** Where the fists of the next body drawn belong (TriesFilm.fists), if anywhere. */
    static Vec3[] fists;
    static final Set<Float> told = new HashSet<>();
    /** A place in the scene on the model of a body at {@code at} (BodyMotion's own, with nobody drawing). */
    static Vector3f model(Vec3 at, float yaw, Vec3 p) {
        double y = Math.toRadians(yaw); Vec3 d = p.subtract(at); double across = -Math.cos(y) * d.x - Math.sin(y) * d.z, ahead = -Math.sin(y) * d.x + Math.cos(y) * d.z;
        return new Vector3f((float) (-across / BodyRig.PIXEL), (float) ((1.501 * .9375 - d.y) / BodyRig.PIXEL), (float) (-ahead / BodyRig.PIXEL));
    }
    /** Hiro's sword in him: the grip, the guard and the blade, as LastCutArt places them. */
    static void sword(float t) { sword(LastCutGeometry.grip(S, F, t), LastCutGeometry.along(F), F.cross(new Vec3(0, 1, 0))); }
    static void sword(Vec3 grip, Vec3 along, Vec3 across) {
        Vec3 edge = across.cross(along).normalize();
        PoseStack st = new PoseStack(); st.translate(grip.x, grip.y, grip.z);
        st.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(across.toVector3f(), along.toVector3f(), edge.toVector3f())));
        st.scale(.9F * .9375F, .9F * .9375F, .9F * .9375F);
        tint = -0x604020; box(st, 0, 0, 0, .55F, 3.4F, .8F); tint = -0xC0A040; box(st, 0, 4.3F, 0, 1.55F, .25F, 1.55F); tint = -0xE8ECF4; box(st, 0, 13.6F, -.2F, .15F, 9F, .5F);
    }
    static PoseStack shift(PoseStack st) { PoseStack o = new PoseStack(); o.mulPose(new Matrix4f().translate((float) -eye.x, (float) -eye.y, (float) -eye.z)); o.mulPose(st.last().pose()); return o; }
    static void box(PoseStack st, float x, float y, float z, float hx, float hy, float hz) {
        PoseStack o = shift(st); Matrix4f mm = o.last().pose(); Sink s = new Sink(); int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] q : f) for (int i : q) { Vector3f v = mm.transformPosition(new Vector3f((x + ((i & 1) == 0 ? -hx : hx)) / 16, (y + ((i & 2) == 0 ? -hy : hy)) / 16, (z + ((i & 4) == 0 ? -hz : hz)) / 16)); s.addVertex(v.x, v.y, v.z); }
        s.flush();
    }

    // ---- the scene
    static final Vec3 S = Vec3.ZERO, F = new Vec3(1, 0, 0);
    /** The side Peter and Claire are on: the lens is on the other. */
    static Vec3 TO = new Vec3(0, 0, 1);
    static float yaw(Vec3 d) { return LastCutGeometry.yaw(d); }
    static float toward(Vec3 a, Vec3 b) { return yaw(LastCutGeometry.facing(a, b, F)); }

    public static void main(String[] a) throws Exception {
        skin = ImageIO.read(new File(a[0])); String mode = a[1]; File out = new File(a[2]);
        List<BufferedImage> shots = new ArrayList<>(); int cols = 3;
        if (mode.equals("turn")) {   // turn <pose> <age,age,...>  side views
            ArmPose pose = ArmPose.valueOf(a[3]); W = 300; H = 260; cols = 6;
            for (String s : a[4].split(",")) {
                float age = Float.parseFloat(s); double up = pose == ArmPose.END_THROWN && age < 13 ? 5 * (age / 13) * (1 - age / 13) : 0;
                // From the side, and from ahead of them.
                for (Vec3 from : new Vec3[]{new Vec3(0, 1.1, -3.4), new Vec3(-2.9, 1.3, 1.6)}) {
                    begin(aim(from, new Vec3(0, .85, 0))); Vec3 at = new Vec3(0, up, 0);
                    body(at, yaw(F.reverse()), yaw(F.reverse()), 0, pose, age, 0, true, false); shots.add(done("a " + s));
                }
            }
        } else if (mode.equals("actor")) {   // actor <pose> <age,age,...>  an actor's pose; or HIM (Peter there) or HIM_ALONE, at ticks on the victory's clock (under 0: the cut's own, less 1000); or HIM_DOWN, at ticks into the parting (over its length: the cut's own clock from him cracking)
            W = 300; H = 260; cols = 6;
            for (String s : a[4].split(",")) {
                float age = Float.parseFloat(s); Vec3 at = S; float[] f; float up = 0;
                Vec3 core = new Vec3(0, 18, 0);
                if (a[3].equals("HIM_DOWN")) {
                    int over = PartingGeometry.TICKS; float c = age <= over ? LastCutGeometry.TEND_AT : LastCutGeometry.CRACK + age - over;
                    f = RuptureMotion.frame(Cast.BOTH, c, -1, 0, 0, age); at = age <= over ? S : GripGeometry.caught(Cast.BOTH, S, F, c);
                } else if (a[3].startsWith("HIM")) {
                    Cast cast = a[3].equals("HIM") ? Cast.BOTH : Cast.CLAIRE; boolean cut = age < 0; float c = age + 1000;
                    f = RuptureMotion.frame(cast, cut ? c : 0, cut ? -1 : age, cut ? c - LastCutGeometry.CUT_TICKS : 0, cut && c > LastCutGeometry.CUT_TICKS + 40 ? 1 : 0, 0);
                    at = cut ? c < LastCutGeometry.CUT_TICKS ? GripGeometry.caught(cast, S, F, c) : GripGeometry.hung(cast, S, c - LastCutGeometry.CUT_TICKS) : age < EndGeometry.HOLE_OPEN ? GripGeometry.rising(cast, S, core, age) : GripGeometry.pulled(GripGeometry.opens(cast, S, core), core, age);
                } else {
                    var pose = StoryActorEntity.Pose.valueOf(a[3]); f = ActorMotion.frame(pose, age);
                    if (pose == StoryActorEntity.Pose.BLOWN) at = GripGeometry.blown(S, F.scale(-4.3), age);
                    else up = -10;
                }
                Vec3 mid = at.add(0, .9, 0);
                for (Vec3 from : new Vec3[]{new Vec3(.3, .2, -3), new Vec3(2.4, .3, 1.9)}) { begin(aim(mid.add(from), mid)); actor(at, yaw(F), yaw(F), up, f, 0); shots.add(done((cols > 0 ? "a " : "") + s)); }
            }
        } else if (mode.equals("stab")) {   // stab <age,age,...>  the grip, from both sides, from ahead of him and from above
            W = 480; H = 360; cols = 4; Vec3 front = LastCutGeometry.front(S, F), on = front.add(-.5, 1.05, 0);
            for (String s : a[3].split(",")) for (Vec3 from : new Vec3[]{new Vec3(.1, .3, -1.7), new Vec3(.1, .3, 1.7), new Vec3(-1.5, .5, .8), new Vec3(.3, 1.7, .2)}) {
                float age = Float.parseFloat(s); begin(aim(on.add(from), on));
                body(front, yaw(F.reverse()), yaw(F.reverse()), 0, ArmPose.END_STAB, age, 0, false, false); sword(age + LastCutGeometry.BLINK_IN); shots.add(done("a " + s));
            }
        } else if (mode.equals("tries")) {   // tries <u,u,...>  every time they tried it (TriesGeometry), from the first mark scratched before the lens, on the longer film's own clock
            for (String s : a[3].split(",")) shots.add(tries(Float.parseFloat(s)));
        } else {   // film <friends> <cast> <t,t,...>
            int friends = Integer.parseInt(a[3]); Cast cast = Cast.valueOf(a[4]); if (a.length > 6 && a[6].equals("other")) TO = TO.reverse();
            Vec3 front = LastCutGeometry.front(S, F), land = front.add(F.scale(LastCutGeometry.THROWN)), down = land.subtract(F.scale(LastCutGeometry.SKID));
            List<LastCutGeometry.Run> runs = new ArrayList<>();
            for (int i = 0; i < friends; i++) { Vec3 from = LastCutGeometry.gathered(i + 1, S, F, TO); runs.add(LastCutGeometry.run(i, i, from, LastCutGeometry.beside(i, land, F, TO), F, TO)); }
            for (var r : runs) System.out.println(r);
            int tend = friends > 0 ? LastCutGeometry.TEND : 0;
            for (String s : a[5].split(",")) shots.add(frame(Float.parseFloat(s), front, down, land, runs, tend, PARTING, cast));
        }
        int rows = (shots.size() + cols - 1) / cols; BufferedImage sheet = new BufferedImage(cols * W, rows * H, BufferedImage.TYPE_INT_RGB); var g = sheet.createGraphics();
        for (int i = 0; i < shots.size(); i++) g.drawImage(shots.get(i), i % cols * W, i / cols * H, null);
        ImageIO.write(sheet, "png", out);
    }
    static TempestCamera.Shot aim(Vec3 from, Vec3 at) { Vec3 l = at.subtract(from); return new TempestCamera.Shot(from, (float) Math.toDegrees(Math.atan2(-l.x, l.z)), (float) -Math.toDegrees(Math.atan2(l.y, l.horizontalDistance()))); }
    static BufferedImage done(String label) {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB); im.setRGB(0, 0, W, H, rgb, 0, W); var g = im.createGraphics();
        int bar = W >= 600 ? Math.round(H * .11F) : 0; g.setColor(java.awt.Color.BLACK); g.fillRect(0, 0, W, bar); g.fillRect(0, H - bar, W, bar);
        g.setColor(java.awt.Color.YELLOW); g.drawString(label, 6, 14); g.setColor(java.awt.Color.DARK_GRAY); g.drawRect(0, 0, W - 1, H - 1); return im;
    }

    static final int[] COATS = {0, 0x8A6A5A, 0x40C0C0, 0xC0C0C0, 0x503848, 0xB08060, 0xE8C040, 0x8A5030, 0x808080, 0xC0B040, 0xC06060, 0xD8D8D8, 0xF0F0F0, 0, 0x8A6A5A};
    static BufferedImage tries(float u) {
        TriesFilm.Place place = new TriesFilm.Place(new Vec3(.3, 0, .55), new Vec3(1, 0, 0), new Vec3(0, 0, 1));
        FOV = 70 * (float) TriesLens.zoom(u); ROLL = u >= TriesGeometry.THINK && u < TriesGeometry.BREAKS ? TriesLens.roll(u) : 0;
        begin(TriesLens.shot(place, u));
        Vec3[] ends = TriesMarks.counted(place);
        Vec3 away = place.away(), side = place.side();
        tint = -0x201820;
        if (TriesGeometry.scored(u) > 0) { Vec3 to = ends[0].lerp(ends[1], TriesGeometry.scored(u)), mid = ends[0].lerp(to, .5), way = to.subtract(ends[0]).normalize(); PoseStack st = new PoseStack(); st.translate(mid.x, .01, mid.z);
            st.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(way.toVector3f(), new Vector3f(0, 1, 0), way.cross(new Vec3(0, 1, 0)).toVector3f()))); box(st, 0, 0, 0, (float) (to.distanceTo(ends[0]) * 8), .1F, .25F); }
        for (int pass = 0; pass < 2; pass++) for (TriesGeometry.Try t : TriesGeometry.ALL_OF_THEM) {
            if (t.mirage() != (pass == 1) || !t.here(u) || t.mirage() && t.seen(u) < .3F) continue;
            Vec3 at = TriesFilm.stands(place, t, u); UndoneFilm.Cue cue = TriesFilm.cue(t, u); float[] looks = TriesFilm.looks(t, u);
            float yaw = yaw(t.way(away, side, u));
            thin = t.mirage(); fists = t.act() == TriesGeometry.Act.TALLIES ? TriesFilm.fists(TriesFilm.held(place, u)) : null;
            if (t.mirage()) at = at.add(side.scale(.12));
            body(at, yaw, yaw + looks[0], looks[1], cue.pose(), cue.age(), COATS[t.like()], false, false);
            if (fists != null && !thin) { TriesFilm.Held held = TriesFilm.held(place, u); sword(held.grip(), held.along(), side); }
            thin = false; fists = null;
        }
        return done("u " + u);
    }

    /** How long whoever came back is there for after the others have seen to the one it threw (endgame/PartingGeometry). */
    static final int PARTING = Boolean.getBoolean("parting") ? PartingGeometry.TICKS : 0;

    static BufferedImage frame(float t, Vec3 front, Vec3 down, Vec3 land, List<LastCutGeometry.Run> runs, int tend, int parting, Cast cast) {
        float p = parting > 0 ? t - LastCutGeometry.TEND_AT - tend : -1;
        Vec3 later = PartingGeometry.stands(S, F.reverse(), F, TO, t + UndoneGeometry.LEAD, p);
        Vec3 body = LastCutGeometry.thrown(front, down, land, t), side = TO.reverse();
        begin(BurstLens.shot(new BurstLens.Stage(S, F, side, down, land, cast, tend, parting, later), body, t));
        float c = LastCutGeometry.cut(t, tend + parting), turnAt = LastCutGeometry.TEND_AT + LastCutGeometry.TURN;
        // him
        float[] f = RuptureMotion.frame(cast, c, -1, c - LastCutGeometry.CUT_TICKS, 0, p);
        if (f != null) actor(GripGeometry.caught(cast, S, F, c), yaw(F), yaw(F), 0, f, 0x202030);
        else body(S, yaw(F), yaw(F), 0, c >= LastCutGeometry.KNELT ? ArmPose.END_WOUNDED : null, 0, 0x202030, false, false);
        Vec3 mid = null; int n = 0;
        for (Who who : new Who[]{Who.CLAIRE, Who.PETER}) {
            if (who == Who.CLAIRE ? !cast.claire() : !cast.peter()) continue;
            Vec3 at = ReckoningGeometry.coming(cast, who, S, F, TO, c); mid = mid == null ? at : mid.lerp(at, .5);
            float y = toward(at, S.lerp(land, LastCutGeometry.minding(t, tend)));
            float since = c - GripGeometry.SEIZE + GripGeometry.WINDUP;
            if (p > PartingGeometry.ASKS - 3 && p < PartingGeometry.LAUGHS && who == PartingGeometry.asks(cast)) { y = toward(at, later); actor(at, y, y, 0, ActorMotion.frame(StoryActorEntity.Pose.AGHAST, p - PartingGeometry.ASKS + 3), 0x3060C0); }
            else if (who == Who.PETER && since >= 0) actor(at, y, y, -3, ActorMotion.frame(StoryActorEntity.Pose.SEIZE, since), 0x3060C0);
            else body(at, y, y, 0, null, 0, who == Who.CLAIRE ? 0xE8C040 : 0x3060C0, false, false);
        }
        Vec3 beyond = mid == null ? S : mid;
        // whoever came back
        if (parting > 0 && t > LastCutGeometry.BLAST && PartingGeometry.there(p) > .05) {
            Vec3 asker = cast == Cast.NONE ? land : ReckoningGeometry.watch(cast, PartingGeometry.asks(cast), S, F, TO);
            float y = Mth.rotLerp(PartingGeometry.regards(p), toward(later, land), toward(later, asker));
            body(later, y, y, 4, p > 0 ? ArmPose.END_PARTING : null, Math.max(0, p), 0x906030, false, false);
        }
        for (var r : runs) {
            Vec3 at = LastCutGeometry.running(r, land, F, TO, t), next = LastCutGeometry.running(r, land, F, TO, t + .5F); boolean kneels = LastCutGeometry.kneels(r.slot());
            float to = toward(at, land), by = to, look = to, pitch = kneels ? 24 : 32; ArmPose pose; float age;
            if (t < LastCutGeometry.RUN) { pose = ArmPose.END_FLINCH; age = Math.max(0, LastCutGeometry.burst(t)); by = look = toward(at, S); pitch = 0; }
            else if (t < r.arrive()) { pose = ArmPose.END_RUSH; age = t - LastCutGeometry.RUN; if (t < r.arrive() - 3) by = look = yaw(next.subtract(at)); }
            else if (!kneels) { pose = t < LastCutGeometry.looks(r.slot()) ? ArmPose.END_STAND_BY : null; age = t - r.arrive(); }
            else if (t < LastCutGeometry.TEND_AT + LastCutGeometry.RAISE) { pose = ArmPose.END_TEND; age = t - r.arrive(); }
            else { pose = ArmPose.END_STEADY; age = t - LastCutGeometry.TEND_AT - LastCutGeometry.RAISE; }
            float k = Mth.clamp((t - LastCutGeometry.looks(r.slot())) / 10, 0, 1);
            if (k > 0) { float want = toward(at, t < LastCutGeometry.looksBack(r.slot() + 1, tend + parting) ? beyond : S), off = Mth.wrapDegrees(want - to), turned = kneels ? off - Mth.clamp(off, -50, 50) : off * .75F; by = to + turned * k; look = to + off * k; pitch = Mth.lerp(k, pitch, 2); }
            body(at, by, look, pitch, pose, age, new int[]{0xC04040, 0x40A050, 0xA050C0, 0x50A0A0, 0xB08040, 0x808080}[r.slot() % 6], false, false);
        }
        // them
        int rises = LastCutGeometry.rises(tend, parting); float ahead = yaw(F.reverse()), look = ahead, k = Mth.clamp((t - turnAt) / 12, 0, 1);
        if (!runs.isEmpty()) { Vec3 fr = LastCutGeometry.running(runs.get(0), land, F, TO, t); float f0 = Mth.clamp((t - runs.get(0).arrive() - 6) / 10, 0, 1);
            look = ahead + Mth.clamp(Mth.wrapDegrees(toward(land, fr) - ahead), -14, 14) * f0 * (1 - k) + Mth.clamp(Mth.wrapDegrees(toward(land, t < LastCutGeometry.looksBack(0, tend + parting) ? beyond : S) - ahead), -50, 50) * k; }
        ArmPose pose = t < LastCutGeometry.BLAST ? ArmPose.END_STAB : t < rises ? ArmPose.END_THROWN : t < rises + LastCutGeometry.RISEN ? ArmPose.END_RISE : ArmPose.END_WOUNDED;
        float age = t < LastCutGeometry.BLAST ? t - LastCutGeometry.BLINK_IN : t < rises ? LastCutGeometry.burst(t) : t - rises;
        body(body, ahead, look, 0, pose, age, 0, true, t >= LastCutGeometry.BLAST && F.cross(new Vec3(0, 1, 0)).dot(TO) < 0);
        return done("t " + t + "  c " + c + "  " + pose + " " + String.format("%.1f", age));
    }
}
