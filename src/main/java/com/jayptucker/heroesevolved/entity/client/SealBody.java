package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.EndView;
import com.jayptucker.heroesevolved.endgame.SealGeometry;
import com.jayptucker.heroesevolved.endgame.SealView;
import com.jayptucker.heroesevolved.motion.Beats;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Living Seal looks like (endgame/SealFight): the game's own Dragon and its own motion, in a hide of our own with
 * light in its seams, horned, and sealed in plates. The plates are the altars': each knot holds one part of it shut (its head
 * and neck, its back, its chest and thighs, its tail and wings), and when the knot breaks they tear off it and fall. In the
 * second phase a few cracked ones are left; in the last there are none, and its chest is open.
 *
 * <p>The mixins on the game's renderer note where each bone was drawn ({@link #bone}); the plates, horns and debris are drawn
 * over them afterwards in batches of their own, so nothing here touches the model. {@link #point} gives the effects the
 * places the player saw, not the ones the server hits.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SealBody {
    private static final ResourceLocation VANILLA = ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon.png"),
            VANILLA_EYES = ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon_eyes.png"),
            HIDE = texture("seal_dragon"), SEAMS = texture("seal_dragon_glow"),
            /** The last phase: the hide gone from between its ribs, and every seam of it burning. */
            OPEN = texture("seal_dragon_open"), BURNING = texture("seal_dragon_open_glow"), PLATE = texture("seal_plate"), CUTS = texture("seal_plate_glow"),
            BONE = texture("dragonskin");
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + name + ".png"); }

    /** The bones, as the mixins count them: neck and tail run from the body outward; a wing, arm or leg is followed by its tip. */
    public static final int NECK = 0, HEAD = 5, JAW = 6, BODY = 7, LEFT_WING = 8, RIGHT_WING = 10, LEFT_ARM = 12, RIGHT_ARM = 14, LEFT_LEG = 16, RIGHT_LEG = 18, TAIL = 20, BONES = 32;
    /** Places on it that effects leave from or hang on. The first four are where each knot's chain holds it. */
    public enum Point {
        COLLAR(NECK + 1, 0, 0, 0), BACK(BODY, 0, 2, 2), GIRTH(BODY, 0, 22, 26), RUMP(TAIL + 3, 0, 0, 0),
        CHEST(BODY, 0, 15, -17), HEART(BODY, 0, 12, -3), MOUTH(HEAD, 0, 4, -23), CROWN(HEAD, 0, -9, -2),
        LEFT_CLAW(LEFT_ARM + 1, 0, 25, -10), RIGHT_CLAW(RIGHT_ARM + 1, 0, 25, -10), LEFT_TIP(LEFT_WING + 1, 56, 0, 0), RIGHT_TIP(RIGHT_WING + 1, -56, 0, 0), TAIL_TIP(TAIL + 11, 0, 0, -30);
        final int bone;
        final Vector3f at;
        Point(int bone, float x, float y, float z) { this.bone = bone; at = new Vector3f(x, y, z); }
    }

    // ------------------------------------------------------------------
    // The plates
    // ------------------------------------------------------------------

    /**
     * One plate: which knot holds it, the bone it is on, where its front edge sits (model pixels, up is -y), which way its face
     * looks and which way it runs, half its width, its length and thickness, how far its point stands off the hide, and
     * whether a cracked piece of it is still on in the second phase.
     */
    private record Plate(int group, int bone, Vector3f at, Vector3f out, Vector3f way, float wide, float length, float thick, float tilt, boolean stays) {}
    private static final List<Plate> PLATES = new ArrayList<>();
    private static void plate(int group, int bone, float x, float y, float z, float ox, float oy, float oz, float wx, float wy, float wz, float wide, float length, float thick, float tilt) {
        PLATES.add(new Plate(group, bone, new Vector3f(x, y, z), new Vector3f(ox, oy, oz).normalize(), new Vector3f(wx, wy, wz).normalize(), wide, length, thick, tilt, PLATES.size() % 3 == 1));
    }
    static {
        for (int s = -1; s <= 1; s += 2) {
            // Its head: a cheek and a brow each side; and down its neck, two to a segment.
            plate(0, HEAD, s * 8, 1.5F, -10, s, 0, 0, 0, -.12F, 1, 5.6F, 19, 2.2F, .24F);
            plate(0, HEAD, s * 5, -8, -10.5F, s * .3F, -1, 0, s * .1F, 0, 1, 4.4F, 19, 2.4F, .30F);
            for (int i = 0; i < 5; i++) {
                plate(0, NECK + i, s * 3.6F, -4.8F, -6, s * .55F, -1, 0, 0, 0, 1, 4.6F, 14, 1.9F, .30F);
                if (i % 2 == 0) plate(0, NECK + i, s * 5, 2, -6, s, .25F, 0, 0, 0, 1, 4.2F, 13, 1.7F, .24F);
            }
            // Its back, in four rows that overlap toward the tail, the first two over its shoulders; and its flanks.
            for (int row = 0; row < 4; row++) {
                float z = -17 + row * 16;
                plate(1, BODY, s * 6.8F, -.4F, z, s * .22F, -1, 0, s * .04F, 0, 1, 6.6F - row * .4F, 23, 3, row == 0 ? .34F : .22F);
                plate(1, BODY, s * 12, 6, z + 2, s, -.3F, 0, 0, .06F, 1, row == 0 ? 8.5F : 7, row == 0 ? 25 : 21, 3, row == 0 ? .34F : .20F);
            }
            // Its breast either side of the neck, and its thighs.
            plate(2, BODY, s * 7, 3, -16.4F, s * .12F, .1F, -1, 0, 1, 0, 6, 22, 3.2F, .16F);
            for (int row = 0; row < 3; row++) plate(2, BODY, s * 12, 16.5F, -13 + row * 17, s, .3F, 0, 0, 0, 1, 6.2F, 21, 2.6F, .16F);
            int leg = s > 0 ? LEFT_LEG : RIGHT_LEG, arm = s > 0 ? LEFT_ARM : RIGHT_ARM, wing = s > 0 ? LEFT_WING : RIGHT_WING;
            plate(2, leg, s * 8, -5, 0, s, 0, 0, 0, 1, .05F, 8.4F, 27, 3.2F, .16F);
            plate(2, leg, 0, -2, -8, 0, 0, -1, 0, 1, 0, 7.2F, 24, 2.8F, .14F);
            // Along the arms of its wings, down its shins, and its forelegs.
            for (int i = 0; i < 3; i++) plate(3, wing, s * (3 + i * 18), -4, 0, 0, -1, -.12F, s, 0, 0, 5.8F - i * .5F, 22, 2.4F, .10F);
            plate(3, leg + 1, 0, 1, 0, 0, 0, -1, 0, 1, 0, 6.2F, 25, 2.6F, .14F);
            plate(3, arm, s * 4, -4, 0, s, 0, 0, 0, 1, 0, 4.8F, 21, 2.2F, .18F);
            // And down its tail, on every other segment.
            for (int i = 0; i < 11; i += 2) {
                float k = 1 - i * .035F;
                plate(3, TAIL + i, s * 3.7F, -4.8F, 6, s * .5F, -1, 0, 0, 0, -1, 5.2F * k, 17 * k, 2.1F, .30F);
                plate(3, TAIL + i, s * 5, 2, 6, s, .2F, 0, 0, 0, -1, 4.4F * k, 15 * k, 1.8F, .24F);
            }
        }
        plate(0, HEAD, 0, -1, -24.5F, 0, -1, -.05F, 0, -.08F, 1, 5.6F, 17, 2, .20F);
        // Its belly, broad and flat; the first lies over its heart.
        for (int row = 0; row < 4; row++) plate(2, BODY, 0, 24, -17 + row * 15, 0, 1, 0, 0, 0, 1, 10.5F, 19, 2.6F, .12F);
    }

    /** One that has come off it: how it lies in the world, where it was, and how it goes. */
    private record Flying(Plate plate, Matrix4f turned, Vec3 at, Vec3 v, Vector3f axis, float spin, float since, double floor) {}

    // ------------------------------------------------------------------
    // Where it was drawn
    // ------------------------------------------------------------------

    /** One frame of it. */
    public record Frame(float time, Vec3[] at) {}
    private static final Matrix4f[] AT = new Matrix4f[BONES];
    private static final ArrayList<Frame> TRAIL = new ArrayList<>();
    private static final ArrayList<Flying> LOOSE = new ArrayList<>();
    private static final boolean[] HELD = new boolean[4];
    private static final float[] SINCE = new float[4];
    /** Where each chain held when it let go of it, for the length of it that falls (setpiece/SealArt). */
    private static final Vec3[] LET_GO = new Vec3[4];
    private static int id = -1, phase;
    private static boolean drawing;
    private static float last;

    /** Whether what is being drawn is the Living Seal, and not a Dragon of somebody else's, or the one behind Sylar. */
    private static boolean mine(EnderDragon dragon) {
        EndView view = EndClientState.view();
        return view.dragonFight() && view.dragon() == dragon.getId() && dragon.level() == Minecraft.getInstance().level;
    }
    public static void begin(EnderDragon dragon) {
        drawing = mine(dragon);
        if (drawing && id != dragon.getId()) { clear(); id = dragon.getId(); }
    }
    public static boolean drawing() { return drawing; }

    /** A bone (and its tip) as it has just been drawn: {@code poses} is what it hangs from. */
    public static void bone(int index, PoseStack poses, ModelPart part, @Nullable ModelPart tip) {
        if (index < 0 || index >= BONES) return;
        poses.pushPose();
        part.translateAndRotate(poses);
        AT[index] = new Matrix4f(poses.last().pose());
        if (tip != null) { tip.translateAndRotate(poses); AT[index + 1] = new Matrix4f(poses.last().pose()); }
        poses.popPose();
    }

    /** Where {@code point} was last drawn in the world, or null if it hasn't been. */
    public static @Nullable Vec3 point(Point point) { return TRAIL.isEmpty() ? null : TRAIL.getLast().at[point.ordinal()]; }
    /** Where {@code point} was {@code ago} ticks before that: for what left it then. */
    public static @Nullable Vec3 was(Point point, float ago) {
        for (int i = TRAIL.size() - 1; i >= 0; i--) if (last - TRAIL.get(i).time >= ago) return TRAIL.get(i).at[point.ordinal()];
        return TRAIL.isEmpty() ? null : TRAIL.getFirst().at[point.ordinal()];
    }
    /** The frames of its last {@code ticks}, oldest first, on its own clock. */
    public static List<Frame> trail(float ticks) {
        List<Frame> out = new ArrayList<>();
        for (Frame f : TRAIL) if (last - f.time <= ticks) out.add(f);
        return out;
    }
    /** Ticks since knot {@code i}'s hold on it changed, and whether it holds now. */
    public static float since(int i) { return last - SINCE[i]; }
    public static boolean held(int i) { return HELD[i]; }
    public static @Nullable Vec3 letGo(int i) { return LET_GO[i]; }

    private static void clear() {
        id = -1; last = 0; phase = 0;
        TRAIL.clear(); LOOSE.clear();
        java.util.Arrays.fill(AT, null);
        java.util.Arrays.fill(HELD, false);
        java.util.Arrays.fill(SINCE, -1000);
        java.util.Arrays.fill(LET_GO, null);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) clear(); }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    /** How much light is in it, 0 to 1: more each phase, more as a blow comes, almost none while it is down. */
    private static float heat(EndView view, float time, float partial) {
        SealView s = view.seal();
        int phase = Math.max(1, view.phase());
        float beat = .5F + .5F * Mth.sin(time * (phase == 3 ? .30F : .13F)), h = (phase == 1 ? .30F : phase == 2 ? .58F : .82F) + (.06F + .05F * phase) * beat;
        if (s.move() != null) {
            float t = s.age() + EndClientState.since(partial), w = Math.max(1, s.windup());
            h += .42F * Mth.clamp(t / w, 0, 1) * (1 - Mth.clamp((t - w - SealGeometry.strike(s.move())) / 10, 0, 1));
        }
        // Speaking, its seams light with the words.
        if (view.greeting()) h += .16F + (s.has(SealView.TALKING) ? .3F * Math.max(0, .6F * Mth.sin(time * .62F) + .5F * Mth.sin(time * .97F + 1)) : 0);
        if (s.crash() > 0 || s.has(SealView.STAGGERED)) h *= .4F;
        if (view.stage() == EndBattle.FALL) h = Mth.lerp(Mth.clamp(EndClientState.age(partial) / 30, 0, 1), h, .10F) + .55F * EndGeometry.laugh(EndClientState.age(partial) - EndGeometry.LAUGH_AT);
        if (view.stage() == EndBattle.CHANGE) h = .2F + .8F * EndGeometry.fold(EndClientState.age(partial));
        return Mth.clamp(h, 0, 1);
    }
    private static int grey(float v) { int s = Mth.clamp((int) (v * 255), 0, 255); return 0xFF000000 | s << 16 | s << 8 | s; }

    /** Its hide for the game's, and the light in its seams for the game's eyes. */
    public static VertexConsumer skin(MultiBufferSource buffers, RenderType type, EnderDragon dragon, float partial) {
        boolean open = EndClientState.view().phase() >= 3;
        if (type == RenderType.entityCutoutNoCull(VANILLA)) return buffers.getBuffer(RenderType.entityCutoutNoCull(open ? OPEN : HIDE));
        if (type == RenderType.eyes(VANILLA_EYES)) return new Lit(buffers.getBuffer(RenderType.eyes(open ? BURNING : SEAMS)), grey(heat(EndClientState.view(), dragon.tickCount + partial, partial)));
        return null;
    }

    /** Everything on it that the game's own model hasn't: called when the model is done, with nothing on the pose stack to undo. */
    public static void finish(EnderDragon dragon, float partial, MultiBufferSource buffers, int light) {
        drawing = false;
        if (AT[BODY] == null || AT[TAIL + 11] == null) return;
        EndView view = EndClientState.view();
        SealView s = view.seal();
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float now = dragon.tickCount + partial;
        if (now < last - 5) TRAIL.clear();
        last = now;
        Vec3[] at = new Vec3[Point.values().length];
        for (Point p : Point.values()) at[p.ordinal()] = camera.add(new Vec3(AT[p.bone].transformPosition(new Vector3f(p.at).div(16))));
        if (TRAIL.isEmpty() || now - TRAIL.getLast().time > .2F) { TRAIL.add(new Frame(now, at)); while (TRAIL.size() > 90) TRAIL.removeFirst(); }
        else TRAIL.set(TRAIL.size() - 1, new Frame(TRAIL.getLast().time, at));

        holds(dragon, view, s, now, camera, at);
        float heat = heat(view, now, partial);
        int overlay = OverlayTexture.pack(0, dragon.hurtTime > 0);
        for (int pass = 0; pass < 2; pass++) {
            boolean glow = pass == 1;
            VertexConsumer out = buffers.getBuffer(glow ? RenderType.eyes(CUTS) : RenderType.entityCutoutNoCull(PLATE));
            Pen pen = new Pen(out, glow ? LightTexture.FULL_BRIGHT : light, glow ? OverlayTexture.NO_OVERLAY : overlay, glow);
            for (int i = 0; i < PLATES.size(); i++) worn(pen, PLATES.get(i), i, now, glow, heat);
            for (Flying f : LOOSE) loose(pen, f, now, camera, glow);
        }
        LOOSE.removeIf(f -> now - f.since > LIES);
        Pen horn = new Pen(buffers.getBuffer(RenderType.entityCutoutNoCull(BONE)), light, overlay, false);
        horns(horn);
    }

    /** What each knot holds: noticed as it changes, so that what lets go flies off and what takes hold flies in. */
    private static void holds(EnderDragon dragon, EndView view, SealView s, float now, Vec3 camera, Vec3[] at) {
        boolean first = phase == 0;
        int was = phase;
        phase = Math.max(1, view.phase());
        for (int i = 0; i < 4; i++) {
            boolean holds = view.stage() == EndBattle.DRAGON && phase == 1 && i < s.knots().size() && s.knots().get(i) == SealView.WARDING;
            if (holds == HELD[i]) continue;
            HELD[i] = holds;
            // Seen for the first time in the middle of a fight, it has had them on a while.
            SINCE[i] = holds && first && EndClientState.age(0) > 60 ? now - 100 : now;
            if (!holds) { LET_GO[i] = at[i]; for (int p = 0; p < PLATES.size(); p++) if (PLATES.get(p).group == i) tear(dragon, PLATES.get(p), p, now, camera, .4F); }
        }
        if (was == 2 && phase == 3) for (int p = 0; p < PLATES.size(); p++) if (PLATES.get(p).stays) tear(dragon, PLATES.get(p), p, now, camera, .55F);
    }
    private static float hash(int i, int salt) { return (float) (Mth.frac(Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453)); }

    /** How long one that has fallen lies there before it is gone. */
    private static final float LIES = 90;
    private static void tear(EnderDragon dragon, Plate p, int i, float now, Vec3 camera, float hard) {
        Matrix4f m = AT[p.bone];
        if (m == null || LOOSE.size() > 200) return;
        Vector3f where = m.transformPosition(new Vector3f(p.at).div(16)), out = m.transformDirection(new Vector3f(p.out)).normalize();
        Vec3 at = camera.add(where.x, where.y, where.z);
        Vec3 v = new Vec3(out).scale(hard * (.5 + hash(i, 1))).add((hash(i, 2) - .5) * .25, .16 + .3 * hash(i, 3), (hash(i, 4) - .5) * .25).add(dragon.getDeltaMovement().scale(.5));
        Matrix4f turned = new Matrix4f(m).setTranslation(0, 0, 0);
        LOOSE.add(new Flying(p, turned, at, v, new Vector3f(hash(i, 5) - .5F, hash(i, 6) - .5F, hash(i, 7) - .5F).normalize(), .12F + .3F * hash(i, 8), now + 3 * hash(i, 9),
                EndGeometry.waveHeight(dragon.level(), at.x + v.x * 22, at.z + v.z * 22, at.y - 40)));
    }

    /** A plate on its bone; coming home to it, from wherever it was; or what is left of it in the second phase. */
    private static void worn(Pen pen, Plate p, int i, float now, boolean glow, float heat) {
        Matrix4f m = AT[p.bone];
        if (m == null) return;
        if (!HELD[p.group]) {
            if (phase != 2 || !p.stays) return;
            // Cracked down to a stub, with its light running out of it.
            pen.colour = glow ? grey(.45F + .55F * heat) : 0xFFB9AEC4;
            pen.plate(m, p, new Vector3f(), .62F, .78F, .18F, 3 + i % 4);
            return;
        }
        float k = Mth.clamp((now - SINCE[p.group] - 9 * hash(i, 11)) / 15, 0, 1);
        if (k <= 0) return;
        Vector3f off = new Vector3f();
        if (k < 1) {
            float left = 1 - Beats.ease(Beats.Ease.DRIVE, k);
            off.set(p.out).mul(150 * left).add((hash(i, 12) - .5F) * 220 * left, (hash(i, 13) - .5F) * 120 * left, (hash(i, 14) - .5F) * 220 * left);
        }
        // Its cuts blaze as it seats, then settle to a low light that rises with the Dragon's.
        float seat = k < 1 ? 1 : Math.max(0, 1 - (now - SINCE[p.group] - 9 * hash(i, 11) - 15) / 16);
        pen.colour = glow ? grey(Math.max(seat, .26F + .5F * heat)) : -1;
        pen.plate(m, p, off, 1, 1, p.tilt, 0);
    }

    private static void loose(Pen pen, Flying f, float now, Vec3 camera, boolean glow) {
        float t = Math.max(0, now - f.since), g = .055F;
        // Down on whatever ground is under it, one low bounce, and still.
        double drop = f.at.y - f.floor, lands = (f.v.y + Math.sqrt(Math.max(0, f.v.y * f.v.y + 2 * g * Math.max(0, drop)))) / g;
        float k = (float) Math.min(t, lands), after = (float) Math.max(0, t - lands), hop = after < 9 ? .5F * Mth.sin(after / 9 * Mth.PI) : 0, slid = (float) Math.min(after, 9) * .35F;
        Vec3 at = f.at.add(f.v.x * (k + slid), f.v.y * k - g * k * k / 2 + hop, f.v.z * (k + slid));
        float sink = Mth.clamp((t - LIES + 22) / 20, 0, 1);
        Vec3 c = at.subtract(camera).subtract(0, sink * .8, 0);
        Matrix4f m = new Matrix4f().translation((float) c.x, (float) c.y + .12F, (float) c.z).rotate((k + slid) * f.spin, f.axis).mul(f.turned).translate(new Vector3f(f.plate.at).div(-16));
        pen.colour = glow ? grey(Math.max(0, .9F - t / 45)) : -1;
        pen.plate(m, f.plate, new Vector3f(), 1, 1, 0, 0);
    }

    // ------------------------------------------------------------------
    // What is its own
    // ------------------------------------------------------------------

    private static void horns(Pen pen) {
        for (int s = -1; s <= 1; s += 2) {
            Matrix4f head = AT[HEAD];
            // The great pair, back over its neck and up at the ends; a shorter one off the jaw; a thorn at the brow.
            pen.spike(head, new float[][] {{s * 6, -6.5F, 2}, {s * 10, -12, 11}, {s * 12.5F, -13, 23}, {s * 11, -18, 34}, {s * 8, -26, 41}}, 5, .3F, 1);
            pen.spike(head, new float[][] {{s * 7.5F, 3, 1}, {s * 12, 5, 9}, {s * 14, 3, 19}}, 3.4F, .3F, 1);
            pen.spike(head, new float[][] {{s * 6.5F, -7, -8}, {s * 8, -12, -5}, {s * 8, -15, 1}}, 2.2F, .2F, 1);
            // A hook at each wing's wrist, and at its elbow.
            Matrix4f tip = AT[s > 0 ? LEFT_WING + 1 : RIGHT_WING + 1], wing = AT[s > 0 ? LEFT_WING : RIGHT_WING];
            pen.spike(tip, new float[][] {{0, 0, -1}, {s * 5, -4, -9}, {s * 13, -5, -16}}, 4, .3F, 1);
            pen.spike(wing, new float[][] {{s * 2, -3, 0}, {s * 1, -13, 3}, {s * -2, -20, 10}}, 4.2F, .3F, 1);
        }
        pen.spike(AT[HEAD], new float[][] {{0, -.5F, -21}, {0, -5.5F, -20}, {0, -9, -16}}, 2.8F, .2F, 1);
        pen.spike(AT[JAW], new float[][] {{0, 3.5F, -13}, {0, 8, -11}, {0, 11, -6}}, 2.6F, .2F, 1);
        // A fin of horn over each spine of its back, and a blade on the end of its tail.
        for (int i = 0; i < 3; i++) pen.spike(AT[BODY], new float[][] {{0, -4.5F, -6 + i * 20}, {0, -12 + i, 1 + i * 20}, {0, -17 + 2 * i, 11 + i * 20}}, 2.4F, .2F, 3);
        pen.spike(AT[TAIL + 11], new float[][] {{0, 0, -3}, {0, 0, -9}, {0, 0, -19}, {0, 0, -36}}, new float[] {4, 9, 13, .4F}, new float[] {4, 2.6F, 2.2F, .4F});
    }

    /** Draws in model pixels on a bone, corners already placed: the batch it is given has no pose of its own. */
    private static final class Pen {
        final VertexConsumer out;
        final int light, overlay;
        final boolean glow;
        int colour = -1;
        Pen(VertexConsumer out, int light, int overlay, boolean glow) { this.out = out; this.light = light; this.overlay = overlay; this.glow = glow; }

        private void corner(Vector3f p, float u, float v, Vector3f n) {
            out.addVertex(p.x, p.y, p.z).setColor(colour).setUv(u / 64, v / 64).setOverlay(overlay).setLight(light).setNormal(n.x, n.y, n.z);
        }
        private void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float[] uv) {
            Vector3f n = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b));
            if (n.lengthSquared() < 1e-12F) n.set(0, 1, 0); else n.normalize();
            corner(a, uv[0], uv[1], n); corner(b, uv[2], uv[3], n); corner(c, uv[4], uv[5], n); corner(d, uv[6], uv[7], n);
        }

        /**
         * A slab with a ridge down its middle and a point at its end. {@code far} moves it off its place (pixels), {@code w} and
         * {@code l} scale it, and {@code broken} (1 to 7) breaks its end off ragged instead of bringing it to a point.
         */
        void plate(Matrix4f m, Plate p, Vector3f far, float w, float l, float tilt, int broken) {
            Vector3f way = new Vector3f(p.way).add(new Vector3f(p.out).mul(tilt)).normalize(), side = new Vector3f(way).cross(p.out).normalize(), up = new Vector3f(side).cross(way).normalize();
            if (up.dot(p.out) < 0) up.negate();
            float wide = p.wide * w, length = p.length * l, h = p.thick, lift = glow ? .07F : 0;
            // The outline, front to point, one side then the other; and the ridge.
            float[][] edge = broken > 0 ? new float[][] {{.86F, 0}, {1, .5F}, {.72F, .74F + .05F * (broken % 3)}, {.12F, .66F + .06F * (broken % 4)}} : new float[][] {{.80F, 0}, {1, .46F}, {.74F, .76F}, {0, 1}};
            int n = edge.length;
            Vector3f[] ridge = new Vector3f[n], left = new Vector3f[n], right = new Vector3f[n], leftIn = new Vector3f[n], rightIn = new Vector3f[n];
            for (int i = 0; i < n; i++) {
                float y = edge[i][1] * length, x = edge[i][0] * wide, high = h * (i == n - 1 ? .55F : 1);
                ridge[i] = put(m, p, far, side, way, up, 0, y, high * 1.42F + lift);
                left[i] = put(m, p, far, side, way, up, -x, y, high * .8F + lift);
                right[i] = put(m, p, far, side, way, up, x, y, high * .8F + lift);
                leftIn[i] = put(m, p, far, side, way, up, -x * .94F, y * .98F, -.6F);
                rightIn[i] = put(m, p, far, side, way, up, x * .94F, y * .98F, -.6F);
            }
            for (int i = 0; i + 1 < n; i++) {
                float v0 = edge[i][1] * 63, v1 = edge[i + 1][1] * 63, x0 = edge[i][0] * 15.5F, x1 = edge[i + 1][0] * 15.5F;
                face(left[i], ridge[i], ridge[i + 1], left[i + 1], new float[] {16 - x0, v0, 16, v0, 16, v1, 16 - x1, v1});
                face(ridge[i], right[i], right[i + 1], ridge[i + 1], new float[] {16, v0, 16 + x0, v0, 16 + x1, v1, 16, v1});
                if (glow) continue;
                face(leftIn[i], left[i], left[i + 1], leftIn[i + 1], new float[] {33, v0, 39, v0, 39, v1, 33, v1});
                face(right[i], rightIn[i], rightIn[i + 1], right[i + 1], new float[] {41, v0, 47, v0, 47, v1, 41, v1});
            }
            if (glow) return;
            face(leftIn[0], rightIn[0], right[0], left[0], new float[] {49, 0, 62, 0, 62, 6, 49, 6});
            face(left[0], right[0], ridge[0], ridge[0], new float[] {49, 6, 62, 6, 55, 9, 55, 9});
            if (broken > 0) { int e = n - 1; face(left[e], leftIn[e], rightIn[e], right[e], new float[] {49, 12, 49, 18, 62, 18, 62, 12}); }
        }
        private static Vector3f put(Matrix4f m, Plate p, Vector3f far, Vector3f side, Vector3f way, Vector3f up, float x, float y, float z) {
            Vector3f v = new Vector3f(p.at).add(far).add(side.x * x + way.x * y + up.x * z, side.y * x + way.y * y + up.y * z, side.z * x + way.z * y + up.z * z);
            return m.transformPosition(v.div(16));
        }

        /** A horn along {@code line}, from {@code wide} across at its root to a point; {@code deep} times as deep as it is wide. */
        void spike(Matrix4f m, float[][] line, float wide, float end, float deep) {
            float[] w = new float[line.length], d = new float[line.length];
            for (int i = 0; i < line.length; i++) { float k = i / (float) (line.length - 1); w[i] = Mth.lerp(k, wide, end); d[i] = Mth.lerp(k, wide * deep, end); }
            spike(m, line, w, d);
        }
        void spike(Matrix4f m, float[][] line, float[] w, float[] d) {
            if (m == null) return;
            int n = line.length;
            Vector3f[][] ring = new Vector3f[n][4];
            for (int i = 0; i < n; i++) {
                Vector3f at = new Vector3f(line[i]), way = new Vector3f(line[Math.min(n - 1, i + 1)]).sub(new Vector3f(line[Math.max(0, i - 1)])).normalize();
                // Across is the model's own left and right: a fin stands up along the body, a horn curves in one plane.
                Vector3f side = new Vector3f(1, 0, 0).sub(new Vector3f(way).mul(way.x));
                if (side.lengthSquared() < .05F) side.set(0, 0, 1).sub(new Vector3f(way).mul(way.z));
                side.normalize();
                Vector3f up = new Vector3f(way).cross(side);
                for (int c = 0; c < 4; c++) {
                    float x = (c == 0 || c == 3 ? -.5F : .5F) * w[i], y = (c < 2 ? -.5F : .5F) * d[i];
                    ring[i][c] = m.transformPosition(new Vector3f(at).add(side.x * x + up.x * y, side.y * x + up.y * y, side.z * x + up.z * y).div(16));
                }
            }
            for (int i = 0; i + 1 < n; i++) {
                float v0 = i / (float) (n - 1) * 31, v1 = (i + 1) / (float) (n - 1) * 31;
                for (int c = 0; c < 4; c++) { int e = (c + 1) % 4; float u = 32 + c * 7; face(ring[i][c], ring[i][e], ring[i + 1][e], ring[i + 1][c], new float[] {u, v0, u + 6, v0, u + 6, v1, u, v1}); }
            }
        }
    }

    /** The same corners in one colour: how much of its light is showing. */
    record Lit(VertexConsumer out, int colour) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { out.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { out.setColor(colour); return this; }
        @Override public VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { out.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { out.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { out.setNormal(x, y, z); return this; }
    }

    private SealBody() {}
}
