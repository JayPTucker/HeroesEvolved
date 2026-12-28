package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import com.jayptucker.heroesevolved.client.effects.Likeness;
import com.jayptucker.heroesevolved.client.effects.setpiece.DragonWing;
import com.jayptucker.heroesevolved.client.hole.RevealFilm;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.InheritanceGeometry;
import com.jayptucker.heroesevolved.endgame.InheritanceView;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.story.actor.SwordMotion;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What of the Dragon Sylar wears in the End (endgame/Inheritance), drawn on his own posed body: its hide over his forearms
 * and its claws past his hands from the first; its tail; its wings from the second part, and its horns; and in the last its
 * hide over the rest of him and the light coming through his coat. Everything hangs from the bones {@link SwordMotion} poses,
 * so a claw is where his hand is, and keeps where it was drawn ({@link #drawn}) so that a blow's trail leaves the claw the
 * player saw move.
 *
 * <p>Two textures laid out alike (tools/generate-dragonskin.py): the hide, and the light in its cracks, which is drawn again
 * over it at full bright. A second of him made again (his echo) wears it all too, see-through.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class Dragonskin extends RenderLayer<SylarEntity, PlayerModel<SylarEntity>> {
    private static final ResourceLocation HIDE = texture("dragonskin"), LIGHT = texture("dragonskin_glow");
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + name + ".png"); }

    /** How see-through an echo is, and its colour. */
    static final float ECHO = .62F;
    static final int ECHO_TINT = 0xB7A2FF;

    Dragonskin(RenderLayerParent<SylarEntity, PlayerModel<SylarEntity>> of) { super(of); }

    // ------------------------------------------------------------------
    // Where it was drawn
    // ------------------------------------------------------------------

    /** The ends of him, for whatever leaves them: his talons and wrists, his wings' tips and wrists, the tail's end and middle. */
    public enum Point { RIGHT_CLAW, RIGHT_WRIST, LEFT_CLAW, LEFT_WRIST, RIGHT_WING, RIGHT_WING_IN, LEFT_WING, LEFT_WING_IN, TAIL, TAIL_IN, MOUTH, CHEST }
    private static final int POINTS = Point.values().length, KEPT = 90;

    /** One frame of it, and where he stood in it: a blow made on the run is measured from him, not from the ground. */
    public record Frame(float time, Vec3[] at, Vec3 root) {}

    /** What a body has grown and where it has been. */
    private static final class Worn {
        float last = -1, claws, wings, horns, hide, yaw, lag, dark;
        boolean fresh = true;
        final ArrayList<Frame> trail = new ArrayList<>();
        Vec3[] now = new Vec3[POINTS];
    }
    private static final Map<Integer, Worn> WORN = new HashMap<>();

    /** Where {@code point} of the body {@code id} was last drawn, or null. */
    public static Vec3 drawn(int id, Point point) {
        Worn w = WORN.get(id);
        return w == null || w.trail.isEmpty() ? null : w.trail.getLast().at[point.ordinal()];
    }
    /** The frames of the last {@code ticks} of the body {@code id}, oldest first, on its own clock. */
    public static List<Frame> trail(int id, float ticks) {
        Worn w = WORN.get(id);
        if (w == null || w.trail.isEmpty()) return List.of();
        float now = w.trail.getLast().time;
        List<Frame> out = new ArrayList<>();
        for (Frame f : w.trail) if (now - f.time <= ticks) out.add(f);
        return out;
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) { WORN.clear(); GhostDragon.gone(); }
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    @Override public void render(PoseStack poses, MultiBufferSource buffers, int light, SylarEntity body, float swing, float amount, float partial, float age, float yaw, float pitch) {
        boolean echo = body.again();
        var view = EndClientState.view();
        if (body.inheritance() && view.stage() == EndBattle.CHANGE && SwordMotion.swing(body.swing()) != Swing.NONE) {
            bare(poses, body, partial);
            mask(poses, buffers, light, body, partial);
            return;
        }
        if (!body.inheritance() || !echo && view.stage() != EndBattle.SYLAR && view.stage() != EndBattle.VICTORY) return;
        // His last hit: all of it burns off him as the film of it begins (endgame/LastCut).
        float gone = !echo && view.stage() == EndBattle.VICTORY ? Mth.clamp(EndClientState.age(partial) / 9, 0, 1) : 0;
        if (gone >= 1) { WORN.remove(body.getId()); return; }
        // (A copy of him has all of it but the light: that is how he is told from them. While he still flickers through the place
        // it will stand in, it is him.)
        boolean copy = body.copy() && body.places() == 0;
        InheritanceView duel = echo || copy ? InheritanceView.EMPTY : view.duel();
        int phase = body.phase();
        Worn w = WORN.computeIfAbsent(body.getId(), id -> new Worn());
        float now = body.tickCount + partial, dt = w.last < 0 ? 0 : Mth.clamp(now - w.last, 0, 5);
        w.last = now;
        boolean winged = echo || copy ? phase >= 2 : duel.has(InheritanceView.WINGED);
        if (w.fresh) {
            // Someone arriving late, or his echo, finds it already grown; the first of him grows it as he starts.
            boolean late = echo || copy || EndClientState.age(partial) > 40;
            w.fresh = false;
            w.claws = late ? 1 : 0; w.wings = late && winged ? 1 : 0; w.horns = late && phase >= 2 ? phase - 1 : 0; w.hide = late ? phase - 1 : 0;
            w.yaw = body.yBodyRot;
            w.dark = copy ? 1 : 0;
        }
        w.dark = toward(w.dark, copy ? 1 : 0, dt / 16);
        w.claws = toward(w.claws, 1, dt / 14);
        w.wings = toward(w.wings, winged ? 1 : 0, dt / 9);
        w.horns = toward(w.horns, phase - 1, dt / 26);
        w.hide = toward(w.hide, phase - 1, dt / 40);
        // The tail follows him round, a little late.
        float turned = Mth.wrapDegrees(body.yBodyRot - w.yaw);
        w.yaw = body.yBodyRot;
        w.lag = Mth.clamp((w.lag + turned) * (float) Math.pow(.86, dt), -70, 70);

        Swing doing = SwordMotion.swing(body.swing());
        int windup = SwordMotion.windup(body.swing());
        float t = body.swingAge(partial);
        float near = SwordMotion.near(doing, windup, t);
        // What his light is doing: a slow pulse, brighter as a blow comes, almost out when he is down.
        boolean down = duel.has(InheritanceView.DOWN);
        float beat = .5F + .5F * Mth.sin(now * (phase == 3 ? .24F : .15F)), lit = (down ? .22F : .52F + .16F * phase + .16F * beat + .6F * near + (body.supercharged() ? .3F + .2F * Mth.sin(now * 1.9F) : 0)) * (1 - gone) * (1 - w.dark);

        MultiBufferSource out = echo ? Likeness.faded(buffers, ECHO, ECHO_TINT) : buffers;
        int overlay = echo ? OverlayTexture.NO_OVERLAY : LivingEntityRenderer.getOverlayCoords(body, 0);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3[] at = new Vec3[POINTS];
        for (int pass = 0; pass < 2; pass++) {
            boolean glow = pass == 1;
            if (glow && lit <= .02F) break;
            VertexConsumer vertices = glow ? buffers.getBuffer(RenderType.eyes(LIGHT)) : out.getBuffer(RenderType.entityCutoutNoCull(HIDE));
            int shade = Mth.clamp((int) (lit * 255 * (echo ? .6F : 1)), 0, 255), colour = glow ? 0xFF000000 | shade << 16 | shade << 8 | shade : gone > 0 ? fade(gone) : -1;
            Pen pen = new Pen(poses, vertices, glow ? LightTexture.FULL_BRIGHT : light, glow ? OverlayTexture.NO_OVERLAY : overlay, colour, glow, glow ? null : at, camera);
            arm(pen, getParentModel().rightArm, true, w, phase, doing, near);
            arm(pen, getParentModel().leftArm, false, w, phase, doing, near);
            head(pen, w);
            back(pen, w);
            tail(pen, body, w, doing, windup, t, now, duel);
            if (w.wings > .01F) for (int side = -1; side <= 1; side += 2) wing(pen, body, w, side, doing, windup, t, now, duel);
        }
        eyes(poses, buffers, lit, phase, echo);
        for (int i = 0; i < POINTS; i++) if (at[i] == null) at[i] = body.getPosition(partial).add(0, 1.2, 0);
        if (w.trail.isEmpty() || now - w.trail.getLast().time > .2F || now < w.trail.getLast().time) {
            w.trail.add(new Frame(now, at, body.getPosition(partial)));
            while (w.trail.size() > KEPT) w.trail.removeFirst();
        } else w.trail.set(w.trail.size() - 1, new Frame(w.trail.getLast().time, at, body.getPosition(partial)));
        if (WORN.size() > 8) WORN.keySet().removeIf(id -> body.level().getEntity(id) == null);
    }

    /** Before any of it shows on him (his reveal): only where his bare hands and his chest are, for what is drawn from them. */
    private void bare(PoseStack poses, SylarEntity body, float partial) {
        Vec3[] at = new Vec3[POINTS];
        Pen pen = new Pen(poses, null, 0, 0, 0, false, at, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        for (int s = 0; s < 2; s++) {
            poses.pushPose();
            (s == 0 ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(poses);
            poses.translate(s == 0 ? -1 / 16F : 1 / 16F, 0, 0);
            pen.mark(s == 0 ? Point.RIGHT_CLAW : Point.LEFT_CLAW, v(0, 11.5F, 0));
            pen.mark(s == 0 ? Point.RIGHT_WRIST : Point.LEFT_WRIST, v(0, 7, 0));
            poses.popPose();
        }
        poses.pushPose();
        getParentModel().body.translateAndRotate(poses);
        pen.mark(Point.CHEST, v(0, 4, -2.2F));
        poses.popPose();
        for (int i = 0; i < POINTS; i++) if (at[i] == null) at[i] = body.getPosition(partial).add(0, 1.2, 0);
        Worn w = WORN.computeIfAbsent(body.getId(), id -> new Worn());
        w.trail.clear();
        w.trail.add(new Frame(body.tickCount + partial, at, body.getPosition(partial)));
    }

    /**
     * In the film of his reveal (client/hole/RevealFilm) the last of the Dragon is still on his face: its brow, its snout and its
     * horns, with its eyes burning in it and his own mouth under it. He takes it off in his right hand, and it comes apart there.
     */
    private void mask(PoseStack poses, MultiBufferSource buffers, int light, SylarEntity body, float partial) {
        float held = RevealFilm.mask(body, partial);
        if (held <= 0) return;
        poses.pushPose();
        if (held <= 1) getParentModel().head.translateAndRotate(poses);
        else {
            // From his face into his hand, as the hand comes away: between the two for the first of it.
            // (Held up on his palm with its face half to him and half to whoever is before him, whichever way his arm turns.)
            org.joml.Matrix4f him = new org.joml.Matrix4f(poses.last().pose()), face = part(poses, getParentModel().head);
            Vector3f palm = him.invert(new org.joml.Matrix4f()).transformPosition(part(poses, getParentModel().rightArm).transformPosition(new Vector3f(-1 / 16F, 11.5F / 16, 0)));
            org.joml.Matrix4f hand = him.translate(palm).rotateY(.55F).rotateX(-.12F).translate(0, 5 / 16F, 2.5F / 16);
            float k = RevealFilm.handed(partial);
            Vector3f at = face.getTranslation(new Vector3f()).lerp(hand.getTranslation(new Vector3f()), k);
            org.joml.Quaternionf turn = face.getNormalizedRotation(new org.joml.Quaternionf()).slerp(hand.getNormalizedRotation(new org.joml.Quaternionf()), k);
            Vector3f size = face.getScale(new Vector3f());
            org.joml.Matrix4f now = new org.joml.Matrix4f().translate(at).rotate(turn).scale(size);
            poses.last().pose().set(now);
            poses.last().normal().set(new org.joml.Matrix3f().rotation(turn));
        }
        float dust = Math.max(0, held - 2), lit = held <= 1 ? .75F + .25F * Mth.sin((body.tickCount + partial) * .21F) : Math.max(0, .5F - dust * 1.4F);
        for (int pass = 0; pass < (lit > .02F ? 2 : 1); pass++) {
            boolean glow = pass == 1;
            int s = (int) (255 * lit * .7F);
            Pen pen = new Pen(poses, buffers.getBuffer(glow ? RenderType.eyes(LIGHT) : RenderType.entityCutoutNoCull(HIDE)), glow ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY,
                    glow ? 0xFF000000 | s << 16 | s << 8 | s : -1, glow, null, Vec3.ZERO);
            // The brow, ridge over ridge; the snout, down to where his own mouth is; a cheek to each side; the horns.
            if (whole(0, dust)) pen.hide(v(0, -8.3F, -3), v(0, -5.3F, -5.1F), 8.4F, 2.4F, 7.6F, 1.8F, 5);
            if (whole(1, dust)) pen.hide(v(0, -5.4F, -4.4F), v(0, -2.9F, -8.2F), 5, 3, 3.2F, 2, 9);
            if (whole(2, dust)) pen.bone(v(0, -8.2F, -3.6F), v(0, -5.1F, -6.6F), 1.6F, 1.8F, .5F, .6F);
            for (int side = -1; side <= 1; side += 2) {
                int i = side + 4;
                if (whole(i, dust)) pen.hide(v(side * 2.9F, -5.2F, -4.5F), v(side * 3.4F, -2.3F, -4.7F), 2.6F, 1.1F, 1.3F, .7F, 14);
                if (whole(i + 1, dust)) pen.hide(v(side * 4.4F, -6.8F, -4), v(side * 4.7F, -3.2F, -.6F), .9F, 3.4F, .7F, 1.6F, 2);
                if (whole(i + 4, dust)) {
                    pen.bone(v(side * 3, -8, -3.4F), v(side * 4.6F, -10.6F, -1.6F), 2, 2.1F, 1.4F, 1.5F, 0, .5F);
                    if (whole(i + 7, dust)) pen.bone(v(side * 4.6F, -10.6F, -1.6F), v(side * 4.9F, -13.4F, 2.2F), 1.4F, 1.5F, .15F, .15F, .5F, 1);
                }
                if (whole(i + 9, dust)) pen.bone(v(side * 4.6F, -4.2F, -3.4F), v(side * 6.6F, -4.9F, .6F), 1.2F, 1.4F, .15F, .15F);
            }
        }
        // Its eyes, narrow, where his are; out as it leaves him.
        if (held <= 1) {
            Pen pen = new Pen(poses, buffers.getBuffer(RenderType.eyes(LIGHT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, true, null, Vec3.ZERO);
            for (int side = -1; side <= 1; side += 2) pen.spot(side * 2.2F, -4.5F, -5.14F, 1.15F, .42F);
        }
        poses.popPose();
    }
    /** Whether the {@code i}th piece of it is still there, {@code dust} of the way to none. */
    private static boolean whole(int i, float dust) { return dust <= 0 || Mth.frac(Mth.sin(i * 12.9898F + 3) * 4375.85F) > dust * 1.15F; }
    private static org.joml.Matrix4f part(PoseStack poses, ModelPart part) {
        poses.pushPose();
        part.translateAndRotate(poses);
        org.joml.Matrix4f at = new org.joml.Matrix4f(poses.last().pose());
        poses.popPose();
        return at;
    }

    private static float toward(float v, float to, float by) { return v < to ? Math.min(to, v + by) : Math.max(to, v - by); }
    private static int fade(float gone) { int s = Mth.clamp((int) (255 * (1 - gone)), 0, 255); return 0xFF000000 | s << 16 | s << 8 | s; }

    // ------------------------------------------------------------------
    // Arms
    // ------------------------------------------------------------------

    private void arm(Pen pen, ModelPart arm, boolean right, Worn w, int phase, Swing doing, float near) {
        float grown = Beats.ease(Beats.Ease.SNAP, w.claws), side = right ? -1 : 1;
        PoseStack p = pen.poses;
        p.pushPose();
        arm.translateAndRotate(p);
        // The arm's own box is off its pivot: work from its middle, outward along +x whichever arm it is.
        p.translate(side / 16F, 0, 0);
        p.scale(side, 1, 1);
        float top = Mth.lerp(Mth.clamp(w.hide, 0, 1), 3.2F, -2.2F);
        pen.hide(v(0, top, 0), v(0, 7, 0), 4.7F, 4.7F, 5.1F, 5.1F, 0);
        pen.hide(v(0, 6.6F, 0), v(0, 10.6F, 0), 5.1F, 5.1F, 4.6F, 4.7F, 9);
        // Fins down the outside of the forearm, each hooked back.
        for (int i = 0; i < 3; i++) {
            float y = 4 + i * 2.3F, l = (3.4F - i * .5F) * grown;
            pen.bone(v(2, y, .4F), v(2.2F + l * .7F, y - l, 1.4F), 1.1F, 1.5F, .2F, .3F);
        }
        // From the second part, plates over the shoulder; in the last they stand up off it.
        if (w.hide > .3F) for (int i = 0; i < 3; i++) {
            float k = Mth.clamp(w.hide - .3F, 0, 1.4F), l = (2.6F + 1.5F * i) * k;
            pen.bone(v(-.4F + 1.1F * i, -2 + i * 1.3F, 0), v(.6F + 1.5F * i + l * .6F, -2 + i * 1.3F - l * .8F, .8F), 3.4F - i * .5F, 3.6F - i * .4F, .4F, .5F);
        }
        // The hand: a block of knuckle, and four talons and a thumb out of it. They open as he winds up, and close to strike.
        float wide = switch (doing) { case IMPALE -> .35F; case GRAB, HAUL, COMMAND, TEAR, CATCH, SIPHON -> 1.5F; case HOLD -> .8F; default -> 1.05F + .35F * near; };
        float curl = switch (doing) { case IMPALE -> .3F; case GRAB, COMMAND, CATCH -> .4F; case HOLD -> 1.7F; default -> 1; };
        pen.hide(v(0, 10, 0), v(0, 12.6F, -.2F), 4.4F, 4.6F, 4.9F, 3.4F, 3);
        float size = grown * (1 + .06F * w.hide);
        for (int i = 0; i < 4; i++) {
            float x = (i - 1.5F), out = x * wide, length = (i == 0 || i == 3 ? .86F : 1) * size;
            Vector3f root = v(x * 1.15F, 12, -.4F), mid = v(root.x + out * 1.1F, root.y + 4.6F * length, root.z - 1.9F * length), tip = v(mid.x + out * .7F, mid.y + 4.6F * length, mid.z + (1.4F + 1.4F * curl) * length);
            pen.bone(root, mid, 1.5F, 1.7F, 1.15F, 1.35F, 0, .5F);
            pen.bone(mid, tip, 1.15F, 1.35F, .12F, .16F, .5F, 1);
        }
        Vector3f thumb = v(-2, 11, -1), bend = v(-3.3F * wide, 13.4F, -2.6F);
        pen.bone(thumb, bend, 1.3F, 1.4F, 1, 1.1F, 0, .5F);
        pen.bone(bend, v(bend.x + .9F, bend.y + 3.4F * size, bend.z - .4F), 1, 1.1F, .12F, .15F, .5F, 1);
        pen.mark(right ? Point.RIGHT_CLAW : Point.LEFT_CLAW, v(0, 20.5F, .4F));
        pen.mark(right ? Point.RIGHT_WRIST : Point.LEFT_WRIST, v(0, 10, 0));
        p.popPose();
    }

    // ------------------------------------------------------------------
    // Head and back
    // ------------------------------------------------------------------

    private void head(Pen pen, Worn w) {
        PoseStack p = pen.poses;
        p.pushPose();
        getParentModel().head.translateAndRotate(p);
        pen.mark(Point.MOUTH, v(0, -1.6F, -4.4F));
        float k = Beats.ease(Beats.Ease.SNAP, Mth.clamp(w.horns, 0, 1)), more = Mth.clamp(w.horns - 1, 0, 1), l = k * (1 + .45F * more);
        if (k > .02F) for (int side = -1; side <= 1; side += 2) {
            p.pushPose();
            p.scale(side, 1, 1);
            Vector3f a = v(3.3F, -7.2F, -.6F), b = v(3.3F + 2.1F * l, -7.2F - 2.6F * l, -.6F + 2.4F * l), c = v(3.3F + 2.9F * l, -7.2F - 4.3F * l, -.6F + 6 * l), d = v(3.3F + 2.2F * l, -7.2F - 7.2F * l, -.6F + 9 * l);
            pen.bone(a, b, 2.5F, 2.7F, 2, 2.2F, 0, .35F);
            pen.bone(b, c, 2, 2.2F, 1.4F, 1.5F, .35F, .7F);
            pen.bone(c, d, 1.4F, 1.5F, .15F, .15F, .7F, 1);
            // In the last part a second pair along the jaw, and its hide up the side of his face.
            if (more > .02F) {
                pen.bone(v(4.1F, -2.6F, .6F), v(4.1F + 2.2F * more, -2.2F - 1.2F * more, .6F + 4 * more), 1.7F, 1.9F, .15F, .2F);
                pen.bone(v(4, -5, 1.4F), v(4 + 1.6F * more, -5 - 1.4F * more, 1.4F + 3.4F * more), 1.4F, 1.6F, .15F, .2F);
                pen.hide(v(3.9F, -5.6F, 1.2F), v(3.9F, 0, 1.6F), .8F, 4.6F * more, .8F, 5.4F * more, 5);
            }
            p.popPose();
        }
        p.popPose();
    }

    private void back(Pen pen, Worn w) {
        PoseStack p = pen.poses;
        p.pushPose();
        getParentModel().body.translateAndRotate(p);
        pen.mark(Point.CHEST, v(0, 3.4F, -2.4F));
        float k = Mth.clamp(w.hide, 0, 1), more = Mth.clamp(w.hide - 1, 0, 1);
        // Spines down his back, tallest between the shoulders.
        if (k > .02F) for (int i = 0; i < 5; i++) {
            float l = (3.6F - .5F * i) * k * (1 + .35F * more), y = .8F + i * 2.5F;
            pen.bone(v(0, y, 2), v(0, y - l * .45F, 2 + l), 1.5F, 1.9F, .15F, .2F);
        }
        // The light in him, through his coat: from the breastbone out in the second part, everywhere in the last.
        if (pen.glow && k > .02F) {
            float wide = Mth.lerp(more, 3.6F, 8.7F), high = Mth.lerp(more, 5, 12.4F), y = Mth.lerp(more, 1, -.2F);
            pen.flat(v(-wide / 2, y, -2.62F), v(wide / 2, y, -2.62F), v(wide / 2, y + high, -2.62F), v(-wide / 2, y + high, -2.62F), 3, 2, wide, high);
            if (more > .02F) pen.flat(v(wide / 2, y, 2.62F), v(-wide / 2, y, 2.62F), v(-wide / 2, y + high, 2.62F), v(wide / 2, y + high, 2.62F), 14, 5, wide, high);
        }
        p.popPose();
    }

    /** His eyes. */
    private void eyes(PoseStack poses, MultiBufferSource buffers, float lit, int phase, boolean echo) {
        poses.pushPose();
        getParentModel().head.translateAndRotate(poses);
        VertexConsumer out = buffers.getBuffer(RenderType.eyes(LIGHT));
        int s = Mth.clamp((int) (255 * Mth.clamp(lit + .3F, 0, 1) * (echo ? .6F : 1)), 0, 255);
        Pen pen = new Pen(poses, out, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | s << 16 | s << 8 | s, true, null, Vec3.ZERO);
        float grown = .18F * (phase - 1);
        // The hottest texel of the light's own texture, over the whole eye.
        for (int side = -1; side <= 1; side += 2) pen.spot(side * 2, -4.5F, -4.08F, 1 + grown, .5F + grown);
        poses.popPose();
    }

    // ------------------------------------------------------------------
    // The tail
    // ------------------------------------------------------------------

    private static final int LINKS = 11;
    private static final float LINK = 5.2F;

    private void tail(Pen pen, SylarEntity body, Worn w, Swing doing, int windup, float t, float now, InheritanceView duel) {
        PoseStack p = pen.poses;
        // It grows from the end of his spine, but hangs from the hips: bending over does not lift it.
        p.pushPose();
        Vector3f root = under(getParentModel().body, v(0, 11, 1.6F));
        float grown = Beats.ease(Beats.Ease.SMOOTH, w.claws);
        // The blow: coiled up against the turn, then flung out straight and low, as long as it reaches.
        float coil = 0, whip = 0, hang = 0, wrap = 0, straight = 0, stretch = 1;
        switch (doing) {
            case TAIL -> {
                coil = Beats.move(t, 0, windup * .6F, Beats.Ease.SNAP) * (1 - Beats.move(t, windup - 4, windup, Beats.Ease.DRIVE));
                whip = Beats.move(t, windup - 4, windup, Beats.Ease.DRIVE) * (1 - Beats.move(t, windup + 7, windup + 14, Beats.Ease.SMOOTH));
                stretch = Mth.lerp(whip, 1, (float) (reach(body, 5.4) * 16 / .9375 / (LINKS * LINK)));
            }
            case KNEEL, COCOON -> wrap = Beats.move(t, 0, 12, Beats.Ease.SMOOTH);
            case HOVER, RISE, TUMBLE -> hang = Beats.move(t, 0, 10, Beats.Ease.SMOOTH);
            case DIVE -> { hang = 1 - Beats.move(t, windup, windup + 3, Beats.Ease.SMOOTH); straight = 1 - hang; }
            case IMPALE, GRAB, POUNCE -> straight = Beats.move(t, windup - 4, windup, Beats.Ease.DRIVE) * (1 - Beats.move(t, windup + 6, windup + 14, Beats.Ease.SMOOTH)) * .8F;
            default -> { }
        }
        float down = 0, side = 0;
        Vector3f at = root;
        float size = 1 + .12F * w.hide;
        Vector3f middle = null;
        double floor = floor(body);
        for (int i = 0; i < LINKS; i++) {
            float k = i / (float) (LINKS - 1);
            // Down off his hips, along just over the ground, and up at its end.
            float drop = Mth.lerp(k, 62, -34) - 24 * k * Mth.sin(now * .05F);
            drop = Mth.lerp(whip, drop, i < 3 ? 48 : i < 5 ? 6 : 0);
            drop = Mth.lerp(coil, drop, Mth.lerp(k, 50, -52));
            drop = Mth.lerp(hang, drop, 74 - 40 * k + 12 * Mth.sin(now * .13F - k * 3));
            drop = Mth.lerp(straight, drop, 8 - 10 * k);
            drop = Mth.lerp(wrap, drop, i < 2 ? 58 : 2);
            float sway = 26 * k * Mth.sin(now * .09F - k * 3.4F) - w.lag * 1.1F * k;
            sway = Mth.lerp(whip, sway, 34 * k * k);
            sway = Mth.lerp(coil, sway, -165 * k);
            sway = Mth.lerp(wrap, sway, 190 * k);
            sway = Mth.lerp(straight, sway, 7 * Mth.sin(now * .5F - k * 4));
            down = drop * Mth.DEG_TO_RAD; side = sway * Mth.DEG_TO_RAD;
            float length = LINK * stretch * grown;
            Vector3f to = v(at.x + Mth.sin(side) * Mth.cos(down) * length, at.y + Mth.sin(down) * length, at.z + Mth.cos(side) * Mth.cos(down) * length);
            // However low he bends, it lies along the ground and not through it.
            for (int up = 0; up < 11 && pen.under(to, floor + .16); up++) {
                down -= 14 * Mth.DEG_TO_RAD;
                to = v(at.x + Mth.sin(side) * Mth.cos(down) * length, at.y + Mth.sin(down) * length, at.z + Mth.cos(side) * Mth.cos(down) * length);
            }
            float w0 = Mth.lerp((float) Math.pow(k, .8), 4.2F, 1.3F) * size, w1 = Mth.lerp((float) Math.pow((i + 1F) / LINKS, .8), 4.2F, 1.2F) * size;
            pen.hide(at, to, w0, w0 * .92F, w1, w1 * .92F, i * 5);
            // A spine on each link, and a blade on the last.
            Vector3f mid = v((at.x + to.x) / 2, (at.y + to.y) / 2, (at.z + to.z) / 2);
            float l = (2.6F - 1.3F * k) * grown * size;
            pen.bone(mid, v(mid.x, mid.y - l - w0 * .4F, mid.z + l * .6F), 1.1F, 1.4F, .15F, .2F);
            if (i == LINKS / 2) middle = to;
            at = to;
        }
        Vector3f way = v(Mth.sin(side) * Mth.cos(down), Mth.sin(down), Mth.cos(side) * Mth.cos(down));
        Vector3f tip = v(at.x + way.x * 7 * grown, at.y + way.y * 7 * grown, at.z + way.z * 7 * grown), wide = v(way.z * 2.4F, 0, -way.x * 2.4F);
        Vector3f waist = v(at.x + way.x * 2.4F, at.y + way.y * 2.4F, at.z + way.z * 2.4F);
        pen.bone(at, waist, 1.3F, 1.3F, 4.4F * grown, 1.1F, 0, .4F);
        pen.bone(waist, tip, 4.4F * grown, 1.1F, .2F, .2F, .4F, 1);
        pen.mark(Point.TAIL, tip);
        pen.mark(Point.TAIL_IN, middle);
        p.popPose();
    }

    /** The ground under him, or far below if he is over none. */
    private static double floor(SylarEntity body) {
        Vec3 at = body.getPosition(1).add(0, .6, 0);
        var hit = body.level().clip(new net.minecraft.world.level.ClipContext(at, at.add(0, -6, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, body));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? -1e6 : hit.getLocation().y;
    }

    /** How far the blow being made reaches, from the mark it was given (or {@code or}, if nobody drew one). */
    private static double reach(SylarEntity body, double or) { return DragonWing.reach(body.getId(), or); }

    /** Where a point of {@code part} is in the whole model's own frame. */
    private static Vector3f under(ModelPart part, Vector3f p) {
        return p.rotate(new org.joml.Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot)).add(part.x, part.y, part.z);
    }

    // ------------------------------------------------------------------
    // The wings
    // ------------------------------------------------------------------

    private void wing(Pen pen, SylarEntity body, Worn w, int side, Swing doing, int windup, float t, float now, InheritanceView duel) {
        DragonWing.Pose pose = DragonWing.of(doing, windup, t, now, duel, body.getId());
        // Out of his back: they come folded small and wet, and throw themselves open too far before they settle.
        float grown = w.wings;
        if (grown < 1) pose = pose.grown(grown);
        PoseStack p = pen.poses;
        p.pushPose();
        Vector3f root = under(getParentModel().body, v(side * 1.8F, 2.4F, 1.9F));
        p.translate(root.x / 16, root.y / 16, root.z / 16);
        // They go with his shoulders, but not all the way over when he folds.
        var bodyPart = getParentModel().body;
        p.mulPose(new org.joml.Quaternionf().slerp(new org.joml.Quaternionf().rotationZYX(bodyPart.zRot, bodyPart.yRot, bodyPart.xRot), .5F));
        p.scale(side, 1, 1);
        DragonWing.Bones b = DragonWing.bones(pose);
        float s = pose.size();
        pen.hide(b.root(), b.elbow(), 3.6F * s, 3.4F * s, 2.7F * s, 2.6F * s, 0);
        pen.hide(b.elbow(), b.wrist(), 2.8F * s, 2.7F * s, 2 * s, 2 * s, 11);
        // The hook at the wrist.
        Vector3f up = new Vector3f(b.wrist()).sub(b.elbow()).normalize();
        Vector3f hook = new Vector3f(b.wrist()).add(up.x * 1.5F * s, -4.6F * s, up.z * 1.5F * s - 1.2F * s);
        pen.bone(b.wrist(), hook, 1.8F * s, 1.8F * s, .15F, .15F);
        for (int i = 0; i < 3; i++) {
            Vector3f knuckle = b.finger(i, .5F), tip = b.finger(i, 1);
            pen.hide(b.wrist(), knuckle, 1.7F * s, 1.6F * s, 1.2F * s, 1.1F * s, 4 + i * 7);
            pen.bone(knuckle, tip, 1.2F * s, 1.1F * s, .25F * s, .25F * s, .2F, 1);
        }
        // The skin between them: finger to finger, and the last back to his side.
        boolean torn = duel.has(InheritanceView.TORN);
        for (int i = 0; i < 3; i++) pen.skin(b, i, torn, pose.billow());
        pen.mark(side < 0 ? Point.RIGHT_WING : Point.LEFT_WING, b.finger(0, 1));
        pen.mark(side < 0 ? Point.RIGHT_WING_IN : Point.LEFT_WING_IN, b.wrist());
        p.popPose();
    }

    private static Vector3f v(float x, float y, float z) { return new Vector3f(x, y, z); }

    // ------------------------------------------------------------------
    // The pen
    // ------------------------------------------------------------------

    /** Draws tapered boxes and skin in model pixels, in the hide's texture or the light's (they are laid out alike). */
    private static final class Pen {
        final PoseStack poses;
        final VertexConsumer out;
        final int light, overlay, colour;
        final boolean glow;
        final Vec3[] marks;
        final Vec3 camera;
        Pen(PoseStack poses, VertexConsumer out, int light, int overlay, int colour, boolean glow, Vec3[] marks, Vec3 camera) {
            this.poses = poses; this.out = out; this.light = light; this.overlay = overlay; this.colour = colour; this.glow = glow; this.marks = marks; this.camera = camera;
        }

        /** Keeps where a point of the frame being drawn is in the world. */
        void mark(Point point, Vector3f at) {
            if (marks == null || at == null) return;
            Vector3f p = poses.last().pose().transformPosition(at.x / 16, at.y / 16, at.z / 16, new Vector3f());
            marks[point.ordinal()] = camera.add(p.x, p.y, p.z);
        }

        /** Whether a point of the frame being drawn is lower than {@code y} in the world. */
        boolean under(Vector3f at, double y) {
            return camera.y + poses.last().pose().transformPosition(at.x / 16, at.y / 16, at.z / 16, new Vector3f()).y < y;
        }

        void corner(Vector3f p, float u, float v, Vector3f n) {
            out.addVertex(poses.last(), p.x / 16, p.y / 16, p.z / 16).setColor(colour).setUv(u / 64, v / 64).setOverlay(overlay).setLight(light).setNormal(poses.last(), n.x, n.y, n.z);
        }
        private void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u0, float v0, float u1, float v1) {
            Vector3f n = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b));
            if (n.lengthSquared() < 1e-9F) n.set(0, 1, 0); else n.normalize();
            corner(a, u0, v0, n); corner(b, u1, v0, n); corner(c, u1, v1, n); corner(d, u0, v1, n);
        }

        /** A length of hide from {@code a} to {@code b}: {@code w} across and {@code d} deep at each end. */
        void hide(Vector3f a, Vector3f b, float w0, float d0, float w1, float d1, int from) { box(a, b, w0, d0, w1, d1, from % 24, from * 3 % 20, false, 0, 1); }
        /** A length of bone, its root dark and its point pale; or only from {@code k0} to {@code k1} of one. The light only touches its root. */
        void bone(Vector3f a, Vector3f b, float w0, float d0, float w1, float d1) { bone(a, b, w0, d0, w1, d1, 0, 1); }
        void bone(Vector3f a, Vector3f b, float w0, float d0, float w1, float d1, float k0, float k1) { box(a, b, w0, d0, w1, d1, 32, 0, true, k0, k1); }

        private void box(Vector3f a, Vector3f b, float w0, float d0, float w1, float d1, float u, float v, boolean bone, float k0, float k1) {
            Vector3f way = new Vector3f(b).sub(a);
            float length = way.length();
            if (length < .01F) return;
            way.div(length);
            Vector3f side = Math.abs(way.y) > .8F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(way);
            side.sub(new Vector3f(way).mul(side.dot(way))).normalize();
            Vector3f deep = new Vector3f(way).cross(side);
            if (glow) { float puff = bone ? 0 : .06F; w0 += puff; d0 += puff; w1 += puff; d1 += puff; }
            Vector3f[] p = new Vector3f[8];
            for (int i = 0; i < 4; i++) {
                float sx = i == 0 || i == 3 ? -.5F : .5F, sz = i < 2 ? -.5F : .5F;
                p[i] = new Vector3f(a).add(new Vector3f(side).mul(sx * w0)).add(new Vector3f(deep).mul(sz * d0));
                p[i + 4] = new Vector3f(b).add(new Vector3f(side).mul(sx * w1)).add(new Vector3f(deep).mul(sz * d1));
            }
            float down = bone ? 31 : Math.min(12, length), v0 = v + (bone ? k0 * 31 : 0), v1 = v + (bone ? k1 * 31 : down);
            for (int i = 0; i < 4; i++) {
                int j = (i + 1) % 4;
                float across = Mth.clamp(p[i].distance(p[j]), 1, 6), at = u + (bone ? i * 7 : i * 5 % 8);
                face(p[i], p[j], p[j + 4], p[i + 4], at, v0, at + across, v1);
            }
            face(p[0], p[1], p[2], p[3], u, v0, u + 3, v0 + 3);
            face(p[4], p[5], p[6], p[7], u, v1 - 1, u + 1, v1);
        }

        /** A flat piece of the hide's own patch (its light, over his coat). */
        void flat(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u, float v, float w, float h) { face(a, b, c, d, u, v, u + w, v + h); }
        /** The hottest spot of the light, stretched over a small rectangle facing forward. */
        void spot(float x, float y, float z, float w, float h) {
            face(new Vector3f(x - w, y - h, z), new Vector3f(x + w, y - h, z), new Vector3f(x + w, y + h, z), new Vector3f(x - w, y + h, z), 5.4F, 9.6F, 5.6F, 9.8F);
        }

        /** Skin between finger {@code i} and the next (after the last, his side), scalloped at its edge; ragged once torn. */
        void skin(DragonWing.Bones b, int i, boolean torn, float billow) {
            int across = 5, down = 5;
            Vector3f[][] p = new Vector3f[across + 1][down + 1];
            for (int x = 0; x <= across; x++) {
                float u = x / (float) across, edge = 1 - (torn ? .34F + .22F * Mth.sin(u * 9 + i * 2.1F) : .2F) * Mth.sin(u * Mth.PI);
                for (int y = 0; y <= down; y++) p[x][y] = b.skin(i, u, y / (float) down * edge, billow);
            }
            for (int x = 0; x < across; x++) for (int y = 0; y < down; y++) {
                float u0 = i * 16 + x * 16F / across, u1 = i * 16 + (x + 1) * 16F / across, v0 = 32.2F + y * 31.6F / down, v1 = 32.2F + (y + 1) * 31.6F / down;
                face(p[x][y], p[x + 1][y], p[x + 1][y + 1], p[x][y + 1], u0, v0, u1, v1);
            }
        }
    }
}
