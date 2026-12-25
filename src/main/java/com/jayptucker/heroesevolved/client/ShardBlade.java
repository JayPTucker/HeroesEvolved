package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sword.Katana;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingMotion;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingService;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The pieces of Hiro's blade in a Worldwalker: in the skin where they went in, with the silver it healed in and the violet
 * cracks of Fracture; and in the hand, held a finger's width apart, as the blade. On Hiro's own hilt they hang further
 * apart, and a stroke flings them further still; nothing ever closes them ({@link #onHilt}). The blade is drawn in Hiro's sword's own
 * model space (up the blade +y, the cutting edge +z) through the same hand, wrist and first-person matrices as the sword
 * itself ({@link SwordBackLayer}, {@link KatanaClient}), so it is held and turned exactly as the sword is. A shard out in
 * the world is missing from its tip and leaves a violet scar in the skin: the sword is the gauge.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ShardBlade extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final float PX = 1 / 16F;
    private static final int STEEL = 0xD6E0F2, STEEL_D = 0x808CA6, BRIGHT = 0xF5FAFF, PALE = 0xCCD9FF, VIOLET = 0xA86BFF, VIOLET_D = 0x6633BF;

    // ---- Where the shards sit in the skin, in a limb's own pixels: {front, up, out}, on the face named.

    private enum Face { OUT, FRONT, BACK }
    private enum Part { ARM, OFF_ARM, BODY }
    private record Slot(Part part, Face face, float[] a, float[] b) {}
    private record Mend(int count, Part part, Face face, float[][] points) {}

    private static final List<Slot> SLOTS = List.of(
            new Slot(Part.ARM, Face.OUT, new float[]{.3F, -9.4F}, new float[]{-.3F, -5.8F}),
            new Slot(Part.ARM, Face.FRONT, new float[]{-.3F, -9.6F}, new float[]{.4F, -6.4F}),
            new Slot(Part.BODY, Face.FRONT, new float[]{-.5F, 21.6F}, new float[]{-2.1F, 17.8F}),
            new Slot(Part.ARM, Face.OUT, new float[]{.2F, -2.8F}, new float[]{-.2F, .9F}),
            new Slot(Part.BODY, Face.FRONT, new float[]{.9F, 23.2F}, new float[]{3.6F, 22}),
            new Slot(Part.BODY, Face.FRONT, new float[]{-1.2F, 23.2F}, new float[]{-3.7F, 22}),
            new Slot(Part.OFF_ARM, Face.OUT, new float[]{.3F, -9.1F}, new float[]{-.2F, -5.6F}),
            new Slot(Part.BODY, Face.BACK, new float[]{1, 21.6F}, new float[]{2.6F, 18.8F}),
            new Slot(Part.BODY, Face.BACK, new float[]{-1, 21.6F}, new float[]{-2.6F, 18.8F}));

    /** Where the skin healed in silver, like a broken cup mended with metal, by how many shards there are. */
    private static final List<Mend> MENDS = List.of(
            new Mend(3, Part.ARM, Face.OUT, new float[][]{{-.3F, -5.8F}, {.5F, -4.6F}, {-.2F, -3.2F}}),
            new Mend(3, Part.ARM, Face.FRONT, new float[][]{{.4F, -6.4F}, {1.2F, -5.2F}, {.3F, -4.1F}, {.9F, -3}}),
            new Mend(3, Part.BODY, Face.FRONT, new float[][]{{-.5F, 21.6F}, {.5F, 22.4F}, {.2F, 22.9F}}),
            new Mend(3, Part.BODY, Face.FRONT, new float[][]{{-2.1F, 17.8F}, {-1.2F, 16.6F}, {-2.2F, 15.4F}}),
            new Mend(3, Part.BODY, Face.FRONT, new float[][]{{-1.5F, 19.4F}, {.4F, 18.9F}, {1.1F, 17.7F}}),
            new Mend(5, Part.ARM, Face.OUT, new float[][]{{-.2F, .9F}, {.6F, 1.5F}, {.1F, 1.9F}}),
            new Mend(5, Part.BODY, Face.FRONT, new float[][]{{.9F, 23.2F}, {.2F, 22.5F}, {-.5F, 21.6F}}),
            new Mend(7, Part.BODY, Face.FRONT, new float[][]{{-1.2F, 23.2F}, {-1, 22.3F}, {-.5F, 21.6F}}),
            new Mend(7, Part.OFF_ARM, Face.OUT, new float[][]{{-.2F, -5.6F}, {.5F, -4.2F}, {.1F, -2.8F}, {-.5F, -1.2F}}),
            new Mend(9, Part.BODY, Face.BACK, new float[][]{{1, 21.6F}, {.2F, 22.6F}, {-1, 21.6F}}),
            new Mend(9, Part.BODY, Face.BACK, new float[][]{{2.6F, 18.8F}, {1.4F, 17}, {2, 15.2F}}),
            new Mend(9, Part.BODY, Face.BACK, new float[][]{{-2.6F, 18.8F}, {-1.6F, 17.2F}, {-2.4F, 15.6F}}));

    // ---- The blade in the hand

    /** Milliseconds the pieces take to come together, and to fall apart again. */
    private static final float GATHER = 110, LEAVE = 180;
    /** Milliseconds a first-person sword takes into a move. */
    private static final int INTO = 70;
    private static final float BACK = 4;

    /** The wrist of a body holding the blade, blended like its limbs, and how much of the blade is together. */
    private static final class Grip {
        final Blend blend = new Blend();
        final Quaternionf turn = new Quaternionf(), left = new Quaternionf();
        float together;
        /** The last thing in this hand was the bare hilt, as a key: no pieces of it are left to fall apart. */
        boolean key;
        long at = -1;
    }
    private static final Map<Integer, Grip> GRIPS = new HashMap<>();

    // First person: the blade as last drawn, and what the move showing began from.
    private static final Matrix4f shown = new Matrix4f(), from = new Matrix4f();
    private static long shownAt = -1000, key, since;

    private final boolean slim;

    private ShardBlade(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) { super(parent); this.slim = slim; }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new ShardBlade(renderer, skin == PlayerSkin.Model.SLIM));
    }

    static ClientReserves.Held held(LivingEntity body) { return body instanceof AbstractClientPlayer ? ClientReserves.get(body.getId(), "worldwalking") : null; }

    /** Whether the shards are a blade in this body's main hand now: drawn with the hand free, or in the middle of a cut. */
    static boolean holds(LivingEntity body) {
        ClientReserves.Held held = held(body);
        if (held == null || Katana.is(body.getMainHandItem()) || held.flag(WorldwalkingService.PIECES)) return false;
        ArmPose pose = ClientArmPoseState.get(body.getId());
        if (pose != null && WorldwalkingMotion.sword(pose)) return true;
        // On the hilt they stay for as long as that is held.
        if (held.flag(WorldwalkingService.ON_HILT)) return hilt(body) && (pose == null || !WorldwalkingMotion.handOpen(pose));
        return held.flag(WorldwalkingService.DRAWN) && body.getMainHandItem().isEmpty() && (pose == null || !WorldwalkingMotion.handOpen(pose));
    }

    private static boolean hilt(LivingEntity body) { return body.getMainHandItem().is(ModItems.HIRO_SWORD_SHARDS.get()); }

    /** At rest with the blade drawn: the sword arm carries it as it would Hiro's sword ({@link PowerArmPoses}). */
    static boolean resting(LivingEntity body) { return ClientArmPoseState.get(body.getId()) == null && holds(body); }

    /** Whether what this body's main hand holds is put by while it cuts, so vanilla leaves it out ({@code mixin/FistsHandItemMixin}). */
    public static boolean takes(LivingEntity body, ItemStack stack, HumanoidArm arm) {
        return !stack.isEmpty() && arm == body.getMainArm() && !Katana.is(stack) && holds(body);
    }

    /** Whether anything is drawn on this player's own hands, so vanilla's empty arm is drawn through us. */
    static boolean shows(AbstractClientPlayer player) { return held(player) != null; }

    /** Once a frame for each body drawn: brings the pieces together or lets them go. */
    private static Grip grip(LivingEntity body) {
        Grip grip = GRIPS.computeIfAbsent(body.getId(), id -> new Grip());
        long now = ClientArmPoseState.now(body.getId());
        float passed = grip.at < 0 || now < grip.at || now - grip.at > 2000 ? 0 : now - grip.at;
        grip.at = now;
        boolean holds = holds(body);
        if (holds) { ArmPose pose = ClientArmPoseState.get(body.getId()); grip.key = pose != null && WorldwalkingMotion.key(pose); }
        grip.together = Math.clamp(grip.together + (holds ? passed / GATHER : -passed / LEAVE), 0, 1);
        if (grip.key) grip.together = holds ? 1 : 0;
        return grip;
    }

    /** The wrist now: a move's, or straight, as Hiro's sword is carried, brought over from whatever was before. */
    private static Quaternionf wrist(LivingEntity body, Grip grip) {
        int id = body.getId();
        ArmPose pose = ClientArmPoseState.get(id);
        boolean sword = pose != null && WorldwalkingMotion.sword(pose);
        float side = WorldwalkingPoses.side(body);
        Quaternionf target = sword ? KatanaMotion.frame(WorldwalkingMotion.shape(pose, ClientArmPoseState.ageTicks(id)), side, true).wrist() : new Quaternionf();
        long now = ClientArmPoseState.now(id);
        if (grip.blend.changes(sword ? ClientArmPoseState.key(id) : -7, now, sword ? ClientArmPoseState.began(id) : now, sword ? BodyMotion.STRIKE : BodyMotion.REST, !sword)) {
            if (grip.blend.stale()) grip.left.identity();
            else grip.left.set(grip.turn).mul(new Quaternionf(target).conjugate());
            if (grip.left.w < 0) grip.left.set(-grip.left.x, -grip.left.y, -grip.left.z, -grip.left.w);
        }
        grip.turn.set(new Quaternionf().slerp(grip.left, grip.blend.left(now)).mul(target));
        return new Quaternionf(grip.turn);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partial, float age, float headYaw, float headPitch) {
        ClientReserves.Held held = held(player);
        if (held == null) { GRIPS.remove(player.getId()); return; }
        if (player.isInvisible() || IrisLink.shadowPass()) return;
        Grip grip = grip(player);
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        boolean right = player.getMainArm() == HumanoidArm.RIGHT, chest = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        float off = chest ? 1.12F : .31F, t = time(partial);
        skin(pose, buffers, light, right ? model.rightArm : model.leftArm, Part.ARM, right ? -1 : 1, slim, off, held, grip.together, t);
        skin(pose, buffers, light, right ? model.leftArm : model.rightArm, Part.OFF_ARM, right ? 1 : -1, slim, off, held, grip.together, t);
        skin(pose, buffers, light, model.body, Part.BODY, right ? -1 : 1, slim, off, held, grip.together, t);
        if (grip.together <= 0) return;

        float main = right ? 1 : -1;
        Matrix4f at = SwordBackLayer.hand(model, player.getMainArm(), main).mul(KatanaMotion.held(wrist(player, grip)));
        pose.pushPose();
        pose.scale(PX, PX, PX);
        pose.pushPose();
        pose.mulPose(at);
        blade(pose, buffers, light, player, held, grip.together, partial);
        pose.popPose();
        ArmPose playing = ClientArmPoseState.get(player.getId());
        if (playing != null && WorldwalkingMotion.cut(playing)) {
            float cut = ClientArmPoseState.ageTicks(player.getId()), still = BodyRig.standing(player) ? 1 - Math.clamp(limbSwingAmount, 0, 1) : 0;
            boolean free = player.getOffhandItem().isEmpty();
            Matrix4f fix = new Matrix4f(at).mul(plain(playing, cut, main, still, free).invert());
            trail(pose, buffers, playing, cut, a -> new Matrix4f(fix).mul(plain(playing, a, main, still, free)), held, 1);
        }
        pose.popPose();
    }

    /** The blade in the hand at an age of a cut, in the model's pixels, from the motion alone. */
    private static Matrix4f plain(ArmPose move, float age, float main, float still, boolean free) {
        BodyPose body = WorldwalkingMotion.body(move, age).grounded(still);
        return SwordBackLayer.inBody(body, KatanaMotion.frame(WorldwalkingMotion.shape(move, age), main, free), main);
    }

    private static float time(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() % 24000 + partial;
    }

    // ------------------------------------------------------------------
    // In the skin
    // ------------------------------------------------------------------

    /** One of your own hands, its pose already set on {@code arm} and {@code pose} where it was drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm which, ModelPart arm, float partial) {
        ClientReserves.Held held = held(player);
        if (held == null || IrisLink.shadowPass()) return;
        Grip grip = GRIPS.get(player.getId());
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        skin(pose, buffers, light, arm, which == player.getMainArm() ? Part.ARM : Part.OFF_ARM, which == HumanoidArm.RIGHT ? -1 : 1, slim, .31F, held, grip == null ? 0 : grip.together, time(partial));
    }

    private static Vector3f place(Part part, Face face, float[] p, float side, boolean slim, float off) {
        if (part == Part.BODY) {
            // Up is measured from the feet there; "out" runs toward the wearer's right.
            float z = (face == Face.FRONT ? -1 : 1) * (2 + off);
            return new Vector3f(side * p[0], 24 - p[1], z);
        }
        float half = slim ? 1.5F : 2, centre = slim ? .5F : 1;
        return face == Face.OUT ? new Vector3f(side * (centre + half + off), -p[1], -p[0]) : new Vector3f(side * (centre + p[0] * half / 2), -p[1], -(2 + off));
    }
    private static Vector3f out(Part part, Face face, float side) {
        return face == Face.OUT ? new Vector3f(side, 0, 0) : new Vector3f(0, 0, face == Face.FRONT ? -1 : 1);
    }

    private static void skin(PoseStack pose, MultiBufferSource buffers, int light, ModelPart part, Part which, float side, boolean slim, float off,
                             ClientReserves.Held held, float drawn, float t) {
        if (!part.visible) return;
        int n = Math.round(held.capacity), away = Math.round(held.away);
        pose.pushPose();
        part.translateAndRotate(pose);
        pose.scale(PX, PX, PX);
        Pen pen = new Pen(pose, buffers, bright(light));
        float cracked = Integer.bitCount(away >> 9 & 511) / (float) Math.max(1, n), beat = held.since(WorldwalkingService.LISTENING, 0) > 0 ? .5F + .5F * Mth.sin(t * .4F) : 0;
        float ring = held.surging() ? 1 : cracked >= 1 ? .7F : 0;
        for (Mend m : MENDS) if (m.part == which && m.count <= n) {
            Vector3f normal = out(which, m.face, side);
            Vector3f[] p = new Vector3f[m.points.length];
            for (int i = 0; i < p.length; i++) p[i] = place(which, m.face, m.points[i], side, slim, off);
            pen.band(p, normal, .5F, .004F, STEEL_D, .9F, .9F);
            pen.band(p, normal, .3F, .02F, STEEL, 1, 1);
            if (Math.max(beat, ring) > .01F) pen.glowBand(p, normal, .9F, VIOLET, .7F * Math.max(beat, ring));
        }
        for (int i = 0; i < Math.min(n, SLOTS.size()); i++) {
            Slot s = SLOTS.get(i);
            if (s.part != which) continue;
            Vector3f normal = out(which, s.face, side), a = place(which, s.face, s.a, side, slim, off), b = place(which, s.face, s.b, side, slim, off);
            boolean gone = (away >> i & 1) != 0, broken = (away >> 9 + i & 1) != 0;
            float left = gone ? 0 : 1 - drawn;
            Vector3f d = new Vector3f(b).sub(a), f = new Vector3f(d).normalize(), x = new Vector3f(normal).cross(f);
            if (broken || held.surging()) for (int k = 0; k < 4; k++) pen.crack(k % 2 == 0 ? b : a, new Vector3f(f).mul(k % 2 == 0 ? 1 : -1), normal, k > 1 ? .55F : -.3F, (k > 1 ? .55F : .8F) * (.6F + .5F * cracked), i * 7 + k);
            Vector3f mid = new Vector3f(a).fma(.4F, d);
            // The wound is always there; the steel closes over it when it is home.
            pen.kite(a, b, mid, f, x, normal, .95F, .5F, .012F, VIOLET_D, VIOLET_D, .85F);
            if (left > .02F) {
                Vector3f a2 = new Vector3f(mid).lerp(a, left), b2 = new Vector3f(mid).lerp(b, left);
                pen.kite(a2, b2, mid, f, x, normal, .67F * left, 0, .03F, STEEL, mix(STEEL, STEEL_D, .55F), 1);
            }
            float glint = .15F * (float) Math.pow(Math.max(0, Mth.sin(t * .09F + i * 2.4F)), 4) + ring * (.35F + .35F * Mth.sin(t * 1.9F + i * 1.3F));
            if (left < 1) { pen.glow(mid, 1.7F, VIOLET, .55F * (1 - left)); pen.glow(mid, .7F, BRIGHT, .45F * (1 - left)); }
            pen.glow(a, .95F, VIOLET, .6F * left); pen.glow(b, .95F, VIOLET, .6F * left);
            if (glint > .02F) { pen.glow(mid, 3.5F, BRIGHT, glint * left); pen.glow(mid, 6, VIOLET, .5F * glint); }
        }
        pose.popPose();
    }

    /** Steel and silver catch what little light there is: never darker than a torch's edge. */
    private static int bright(int light) { return LightTexture.pack(Math.max(7, LightTexture.block(light)), LightTexture.sky(light)); }

    // ------------------------------------------------------------------
    // In the hand
    // ------------------------------------------------------------------

    /** How long the blade is with every shard home, in the sword model's sixteenths. */
    private static float length(int n) { return n >= 9 ? 26 : n >= 7 ? 23.5F : n >= 5 ? 20 : 15; }
    /** Up the blade: where it starts over the fist, and with the hilt under it. */
    private static final float START = 5.4F, ON_HILT = 8.6F;
    /** On the hilt: how long each piece is, and how far it hangs from the next at rest. */
    private static final float PIECE = 2, APART = 1.85F;
    private static float length(float apart) { return WorldwalkingGeometry.PLACES * PIECE + (WorldwalkingGeometry.PLACES - 1) * apart; }

    /** The spine of the blade at {@code s} (0 at the hand, 1 at the tip), curving away from the edge, and how wide it is there. */
    private static Vector3f spine(float s, float length, float start) { return new Vector3f(8, start + s * length, 7.1F - 1.3F * s * s); }
    private static float width(float s, int n) { return (n >= 7 ? 2.2F : 2) * (1 - .38F * s); }

    /** The blade in {@code pose}'s space, the sword model's own; {@code k} how much of it has come together. */
    private static void blade(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, ClientReserves.Held held, float k, float partial) {
        ArmPose playing = ClientArmPoseState.get(body.getId());
        if (playing != null && WorldwalkingMotion.key(playing)) key(pose, buffers, light, body, playing, ClientArmPoseState.ageTicks(body.getId()));
        else if (held.flag(WorldwalkingService.ON_HILT)) onHilt(pose, buffers, light, body, held, Math.round(held.away), playing, ClientArmPoseState.ageTicks(body.getId()), partial);
        else blade(pose, buffers, light, held, Math.round(held.away), k, partial);
    }
    /** The hilt alone, and the light in the broken end of it while it is in the lock. */
    private static void key(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, ArmPose playing, float age) {
        KatanaClient.draw(body, shards(), pose, buffers, light);
        float in = playing == ArmPose.WW_KEY_HELD ? 1 : playing == ArmPose.WW_KEY_PULL ? 1 - Beats.move(age, 0, 8, Beats.Ease.SMOOTH) : Beats.move(age, 0, WorldwalkingGeometry.KEY_IN, Beats.Ease.SMOOTH);
        Pen pen = new Pen(pose, buffers, bright(light));
        pen.glow(new Vector3f(8, 8.6F, 8), 4.2F, VIOLET, .7F * in); pen.glow(new Vector3f(8, 9, 8), 1.5F, BRIGHT, .85F * in);
    }

    /**
     * The blade in the hand of another of {@code body} ({@link SelfFigure}), every shard in it and none cracked, with the
     * path its edge has left: {@code pose} is the model's own space, and {@code model} is posed at {@code age} of {@code cut}.
     */
    static void figure(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer body, PlayerModel<?> model, ArmPose cut, float age, float partial) {
        ClientReserves.Held held = held(body);
        if (held == null) return;
        float main = WorldwalkingPoses.side(body);
        Matrix4f at = SwordBackLayer.hand(model, body.getMainArm(), main).mul(KatanaMotion.held(KatanaMotion.frame(WorldwalkingMotion.shape(cut, age), main, true).wrist()));
        pose.pushPose();
        pose.scale(PX, PX, PX);
        pose.pushPose();
        pose.mulPose(at);
        if (held.flag(WorldwalkingService.ON_HILT)) onHilt(pose, buffers, light, body, held, 0, cut, age, partial);
        else blade(pose, buffers, light, held, 0, 1, partial);
        pose.popPose();
        trail(pose, buffers, cut, age, a -> plain(cut, a, main, 1, true), held, 1);
        pose.popPose();
    }
    private static void blade(PoseStack pose, MultiBufferSource buffers, int light, ClientReserves.Held held, int away, float k, float partial) {
        int n = Math.round(held.capacity), lost = Integer.bitCount(away & 511), cracks = Integer.bitCount(away >> 9 & 511);
        float t = time(partial), length = length(n), surge = held.surging() ? 1 : 0, gap = .95F / length;
        Pen pen = new Pen(pose, buffers, bright(light));
        for (int i = 0; i < n; i++) {
            float home = Beats.ease(Beats.Ease.SMOOTH, Math.clamp(k * (1 + .5F) - .5F * i / n, 0, 1));
            float s0 = i / (float) n + (i > 0 ? gap / 2 : 0), s1 = (i + 1) / (float) n - gap / 2;
            boolean tip = i == n - 1;
            if (i >= n - lost) {
                if (i == n - lost) { Vector3f p = spine(s0, length, START).add(0, 0, width(s0, n) * .4F); pen.glow(p, 2.6F, VIOLET, .75F * k); pen.glow(p, .8F, BRIGHT, .75F * k); }
                continue;
            }
            if (home <= .01F) continue;
            Vector3f b0 = spine(s0, length, START), b1 = spine(s1, length, START);
            float w0 = width(s0, n), w1 = tip ? .2F : width(s1, n);
            Vector3f middle = new Vector3f(b0).lerp(b1, .5F).add(0, 0, w0 / 2);
            pose.pushPose();
            if (home < 1) comes(pose, middle, i, 1 - home);
            // Held apart, never quite still.
            else pose.translate(0, .1F * Mth.sin(t * .13F + i * 1.7F), 0);
            Pen here = new Pen(pose, buffers, bright(light));
            here.steel(b0, b1, w0, w1, 0, 0);
            cracks(here, b0, b1, w0, w1, i, cracks / (float) n);
            pose.popPose();
            // Violet light in every gap, and along the edge.
            if (i > 0 && home > .5F) {
                Vector3f g = spine(i / (float) n, length, START).add(0, 0, width(i / (float) n, n) * .45F);
                pen.glow(g, 1.9F * (1 + .4F * surge), VIOLET, (.8F + .2F * Mth.sin(t * .3F + i)) * home); pen.glow(g, .75F, BRIGHT, .8F * home);
            }
            pen.glow(middle, 2.6F * (1 + .5F * surge), surge > 0 ? BRIGHT : PALE, (.18F + .35F * surge) * home);
        }
    }
    /** On its way in it comes up from the wrist, turning. */
    private static void comes(PoseStack pose, Vector3f middle, int i, float out) {
        float h = i * 2.39996F, size = 1 - .6F * out;
        pose.translate(Mth.sin(h) * 5 * out, -(middle.y - 1) * out, Mth.cos(h) * 5 * out);
        pose.translate(middle.x, middle.y, middle.z);
        pose.mulPose(new Quaternionf().rotateAxis(out * 3, Mth.cos(h), .4F, Mth.sin(h)));
        pose.scale(size, size, size);
        pose.translate(-middle.x, -middle.y, -middle.z);
    }
    private static void cracks(Pen here, Vector3f b0, Vector3f b1, float w0, float w1, int i, float cracked) {
        if (cracked <= 0) return;
        int many = (int) (cracked * 2.6F + .5F * hash(i, 7));
        for (int j = 0; j < many; j++) here.fracture(b0, b1, w0, w1, .15F + .7F * hash(i * 7 + j, 11), hash(i, j + 5), hash(i, j + 9));
    }

    /**
     * The pieces on Hiro's hilt: each in the place it had in the blade and apart from the next, a little askew, broken ends
     * and all, with the light of the gap between them. They never touch: one that comes to its place is stopped short of the
     * piece before and thrown back. A place nobody has found the piece for is empty, and so is the tip while it stands in the
     * ground somewhere.
     */
    private static void onHilt(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, ClientReserves.Held held, int away, ArmPose playing, float age, float partial) {
        KatanaClient.draw(body, shards(), pose, buffers, light);
        Pen pen = new Pen(pose, buffers, bright(light));
        int n = WorldwalkingGeometry.PLACES, steel = Math.round(held.capacity), cracks = Integer.bitCount(away >> 9 & 511);
        float t = time(partial), surge = held.surging() ? 1 : 0, spread = playing == null ? 1 : WorldwalkingMotion.spread(playing, age), apart = APART * spread, length = length(apart), lit = 1 + .25F * (spread - 1);
        boolean before = false;
        for (int i = 0; i < n; i++) {
            float at = ON_HILT + i * (PIECE + apart), s0 = i * (PIECE + apart) / length, s1 = s0 + PIECE / length, home = 1, shy = 0;
            boolean tip = i == n - 1;
            if (playing == ArmPose.WW_SWORD_OUT) {
                // Out of the chest each comes on its own beat, and they go back the same way.
                float lock = age - WorldwalkingGeometry.pieceIn(i);
                home = Beats.ease(Beats.Ease.SMOOTH, Math.clamp((lock + 3.2F) / 3.2F, 0, 1));
                if (i > 0) shy = (apart - .25F) * (lock < .4F ? 1 : (float) (Math.exp(-(lock - .4F) * 1.5F) * Math.cos((lock - .4F) * 1.9F)));
                if (lock > -.6F && lock < 4) { Vector3f p = spine(s0, length, ON_HILT).add(0, -shy, 1); pen.glow(p, 5, BRIGHT, .9F * (1 - Math.abs(lock) / 4)); pen.glow(p, 8.5F, VIOLET, .6F * (1 - Math.abs(lock) / 4)); }
            } else if (playing == ArmPose.WW_SWORD_BACK) home = 1 - Beats.ease(Beats.Ease.SMOOTH, Math.clamp((age - 4 - (n - 1 - i) * 1.1F) / 3, 0, 1));
            if (WorldwalkingGeometry.missing(i, steel) || tip && held.flag(WorldwalkingService.PLANTED)) {
                // Nothing there but a point of the light it would have closed.
                Vector3f p = spine((s0 + s1) / 2, length, ON_HILT).add(0, 0, width(s0, n) * .5F);
                float a = home * (.6F + .25F * Mth.sin(t * .16F + i));
                pen.glow(p, 1.7F, VIOLET, .7F * a); pen.glow(p, .5F, BRIGHT, .8F * a);
                before = false;
                continue;
            }
            if (home <= .01F) { before = false; continue; }
            Vector3f b0 = spine(s0, length, ON_HILT), b1 = spine(s1, length, ON_HILT);
            float w0 = width(s0, n), w1 = tip ? .2F : width(s1, n);
            Vector3f middle = new Vector3f(b0).lerp(b1, .5F).add(0, 0, w0 / 2);
            pose.pushPose();
            if (home < 1) comes(pose, middle, i, 1 - home);
            // Out of true with the ones beside it, and never quite still.
            float drift = t * .07F + i * 2.1F;
            pose.translate(middle.x + .9F * (hash(i, 21) - .5F) + .09F * Mth.sin(drift), middle.y - shy + .14F * Mth.sin(drift * 1.3F), middle.z + 1.1F * (hash(i, 22) - .5F) + .08F * Mth.cos(drift * .9F));
            pose.mulPose(new Quaternionf().rotationXYZ(.36F * (hash(i, 23) - .5F) + .025F * Mth.sin(drift * .8F), .5F * (hash(i, 24) - .5F), .24F * (hash(i, 25) - .5F)));
            pose.translate(-middle.x, -middle.y, -middle.z);
            Pen here = new Pen(pose, buffers, bright(light));
            here.steel(b0, b1, w0, w1, i == 0 ? 0 : 1.5F * (hash(i, 26) - .5F), tip ? 0 : 1.5F * (hash(i + 1, 26) - .5F));
            cracks(here, b0, b1, w0, w1, i, cracks / (float) Math.max(1, steel));
            pose.popPose();
            if (before && home > .5F) {
                Vector3f g = spine(s0 - apart / 2 / length, length, ON_HILT).add(0, -shy / 2, width(s0, n) * .45F);
                pen.glow(g, 1.5F * lit * (1 + .4F * surge), VIOLET, (.75F + .2F * Mth.sin(t * .3F + i)) * home); pen.glow(g, .55F * lit, BRIGHT, .75F * home);
            }
            pen.glow(middle, 2.4F * (1 + .5F * surge), surge > 0 ? BRIGHT : PALE, (.16F + .35F * surge) * home);
            before = true;
        }
        pen.glow(new Vector3f(8, 7.9F, 8), 3.2F, VIOLET, .45F); pen.glow(new Vector3f(8, 8.2F, 8), 1.1F, BRIGHT, .5F);
    }

    /** Made when first asked for: this class loads before there are any items. */
    private static ItemStack hilt;
    private static ItemStack shards() { return hilt == null ? hilt = new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()) : hilt; }

    /**
     * The path the edge leaves through the air: a pale sheet and a violet one over it, brightest at the point. {@code at} gives
     * the blade's matrix at any age of the cut, in {@code pose}'s space.
     */
    private static void trail(PoseStack pose, MultiBufferSource buffers, ArmPose cut, float age, Function<Float, Matrix4f> at, ClientReserves.Held held, float strength) {
        float lasts = cut == ArmPose.WW_ONE_CUT || cut == ArmPose.WW_WORLDCUT ? 3.5F : 2.2F, begin = WorldwalkingMotion.begins(cut) + .2F, end = WorldwalkingMotion.ends(cut);
        float from = Math.max(begin, age - lasts), to = Math.min(age, end);
        if (strength <= 0 || to - from < .02F) return;
        Pen pen = new Pen(pose, buffers, LightTexture.FULL_BRIGHT);
        if (held.flag(WorldwalkingService.ON_HILT)) { trails(pen, cut, age, at, held, strength, from, to, lasts); return; }
        int n = Math.round(held.capacity), have = Math.max(1, n - Integer.bitCount(Math.round(held.away) & 511)), steps = Math.clamp((int) Math.ceil((to - from) / .05F), 2, 60);
        float length = length(n), tip = have / (float) n;
        Vector3f[][] rows = new Vector3f[steps + 1][];
        float[] a = new float[steps + 1];
        for (int i = 0; i <= steps; i++) {
            float when = from + (to - from) * i / steps;
            Matrix4f blade = at.apply(when);
            rows[i] = new Vector3f[]{edge(blade, .3F * tip, length, START, n), edge(blade, .82F * tip, length, START, n), edge(blade, tip, length, START, n)};
            a[i] = (1 - Beats.between(age - when, 0, lasts)) * strength; a[i] *= a[i];
        }
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < steps; i++) {
            Vector3f[] p = rows[i], q = rows[i + 1];
            boolean light = pass == 1;
            pen.sheet(light, p[0], p[1], q[1], q[0], light ? VIOLET : PALE, 0, (light ? .55F : .16F) * a[i], (light ? .55F : .16F) * a[i + 1], 0);
            pen.sheet(light, p[1], p[2], q[2], q[1], light ? VIOLET : BRIGHT, (light ? .55F : .16F) * a[i], .8F * a[i], .8F * a[i + 1], (light ? .55F : .16F) * a[i + 1]);
        }
    }
    /** The same for the pieces on the hilt: a path for each of them, side by side, and clear air between. */
    private static void trails(Pen pen, ArmPose cut, float age, Function<Float, Matrix4f> at, ClientReserves.Held held, float strength, float from, float to, float lasts) {
        int n = WorldwalkingGeometry.PLACES, steel = Math.round(held.capacity), steps = Math.clamp((int) Math.ceil((to - from) / .05F), 3, 60);
        Vector3f[][] in = new Vector3f[steps + 1][n], out = new Vector3f[steps + 1][n];
        float[] a = new float[steps + 1];
        for (int i = 0; i <= steps; i++) {
            float when = from + (to - from) * i / steps, apart = APART * WorldwalkingMotion.spread(cut, when), length = length(apart);
            Matrix4f blade = at.apply(when);
            for (int j = 0; j < n; j++) {
                float s = j * (PIECE + apart) / length;
                in[i][j] = edge(blade, s, length, ON_HILT, n); out[i][j] = edge(blade, s + PIECE / length, length, ON_HILT, n);
            }
            a[i] = (1 - Beats.between(age - when, 0, lasts)) * strength; a[i] *= a[i];
        }
        for (int j = 0; j < n; j++) {
            if (WorldwalkingGeometry.missing(j, steel) || j == n - 1 && held.flag(WorldwalkingService.PLANTED)) continue;
            float k = .45F + .55F * j / (n - 1);
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < steps; i++) {
                boolean light = pass == 1;
                pen.sheet(light, in[i][j], out[i][j], out[i + 1][j], in[i + 1][j], light ? VIOLET : BRIGHT, .25F * k * a[i], .85F * k * a[i], .85F * k * a[i + 1], .25F * k * a[i + 1]);
            }
        }
    }
    private static Vector3f edge(Matrix4f blade, float s, float length, float start, int n) { return blade.transformPosition(spine(s, length, start).add(0, 0, width(s, n) * (s > .97F ? .3F : 1))); }

    // ------------------------------------------------------------------
    // In first person
    // ------------------------------------------------------------------

    /** Whether your own main hand is the blade's this frame ({@code events/FirstPersonArmEvents}). */
    public static boolean firstPerson(AbstractClientPlayer player) { return holds(player) || GRIPS.containsKey(player.getId()) && GRIPS.get(player.getId()).together > 0 && player.getMainHandItem().isEmpty() && held(player) != null; }

    /** A gesture that carries the blade, or the blade waiting in the fist: draws the sword arm, the blade and the hand under it. */
    public static void first(RenderHandEvent event, AbstractClientPlayer player) {
        ClientReserves.Held held = held(player);
        if (held == null) return;
        Grip grip = grip(player);
        int id = player.getId();
        ArmPose pose = ClientArmPoseState.get(id);
        boolean sword = pose != null && WorldwalkingMotion.sword(pose);
        float age = ClientArmPoseState.ageTicks(id), side = WorldwalkingPoses.side(player), partial = event.getPartialTick();
        long now = ClientArmPoseState.now(id);
        // The hilt by itself goes back to where the game holds it.
        Matrix4f idle = sword && WorldwalkingMotion.key(pose) ? KatanaMotion.idle(side, 0) : KatanaMotion.eyeSword(waiting(player.tickCount + partial), side);
        long source = sword ? ClientArmPoseState.key(id) : -7;
        if (source != key) {
            key = source;
            since = now;
            from.set(now - shownAt >= 0 && now - shownAt < 150 ? shown : idle);
        }
        KatanaMotion.Eye eye = sword ? WorldwalkingMotion.eye(pose, age) : null;
        Matrix4f target = sword ? KatanaMotion.eyeSword(eye, side) : idle;
        float into = Beats.ease(Beats.Ease.SMOOTH, Mth.clamp((now - since) / (float) (sword ? INTO : INTO * 4), 0, 1));
        float left = (float) (ClientArmPoseState.remainingTicks(id));
        float back = sword && !held.flag(WorldwalkingService.CHOOSING) && !held.flag(WorldwalkingService.GUARDING) ? 1 - Beats.ease(Beats.Ease.SMOOTH, Math.clamp(left / BACK, 0, 1)) : 0;
        Matrix4f blade = KatanaMotion.mix(KatanaMotion.mix(from, target, into), idle, back);
        shown.set(blade);
        shownAt = now;

        PoseStack stack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        KatanaClient.arm(stack, buffers, light, player, player.getMainArm(), KatanaMotion.eyeArm(blade, side, false, 1));
        if (sword && eye.grip() > 0 && player.getOffhandItem().isEmpty())
            KatanaClient.arm(stack, buffers, light, player, player.getMainArm().getOpposite(), KatanaMotion.eyeArm(blade, side, true, eye.grip() * into * (1 - back)));
        stack.pushPose();
        stack.mulPose(blade);
        blade(stack, buffers, light, player, held, grip.together, partial);
        stack.popPose();
        if (sword && WorldwalkingMotion.cut(pose)) {
            Matrix4f fix = new Matrix4f(blade).mul(new Matrix4f(target).invert());
            trail(stack, buffers, pose, age, a -> new Matrix4f(fix).mul(KatanaMotion.eyeSword(WorldwalkingMotion.eye(pose, a), side)), held, 1 - back);
        }
    }

    /** The blade waiting, as you see it: low at the side, its point up and ahead, breathing. */
    private static KatanaMotion.Eye waiting(float t) { return KatanaMotion.see(.44, -.40 + .006 * Mth.sin(t * .09F), .80, 50 + .8 * Mth.sin(t * .09F), -6, 0); }

    // ------------------------------------------------------------------
    // The pen
    // ------------------------------------------------------------------

    private static float hash(int seed, int i) { return com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash(seed, i); }
    private static int mix(int a, int b, float k) {
        int r = (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255), l = (int) Mth.lerp(k, a & 255, b & 255);
        return r << 16 | g << 8 | l;
    }

    /** Lit steel, dark violet under it, and light, in whatever space {@code pose} is; glows turn to an eye at its origin's root. */
    private static final class Pen {
        private final PoseStack.Pose at;
        private final MultiBufferSource buffers;
        private final int light;
        private final float scale;

        Pen(PoseStack pose, MultiBufferSource buffers, int light) {
            at = pose.last().copy();
            this.buffers = buffers;
            this.light = light;
            scale = at.pose().getColumn(1, new Vector3f()).length();
        }

        private static Vector3f lift(Vector3f p, Vector3f normal, float by) { return new Vector3f(p).fma(by * 2, normal); }

        private void corner(VertexConsumer out, Vector3f p, int col, float a, Vector3f n, int light) {
            out.addVertex(at, p.x, p.y, p.z).setColor(col >> 16 & 255, col >> 8 & 255, col & 255, Math.clamp(Math.round(a * 255), 0, 255)).setUv(.5F, .5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, n.x, n.y, n.z);
        }
        private void face(VertexConsumer out, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int col, float alpha, Vector3f n) {
            corner(out, a, col, alpha, n, light); corner(out, b, col, alpha, n, light); corner(out, c, col, alpha, n, light); corner(out, d, col, alpha, n, light);
        }
        private VertexConsumer solid() { return buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)); }
        private VertexConsumer soft() { return buffers.getBuffer(RenderType.entityTranslucent(WHITE)); }

        /** One piece of the blade: a flat back half, a bevel to a sharp edge, the two ends and the spine. {@code k0} and {@code k1}: how much higher its ends are broken at the edge than at the back. */
        void steel(Vector3f b0, Vector3f b1, float w0, float w1, float k0, float k1) {
            VertexConsumer out = solid();
            float th = .34F, r = .46F;
            Vector3f e0 = new Vector3f(b0).add(0, k0, w0), e1 = new Vector3f(b1).add(0, w1 < .5F ? .9F : k1, w1);
            for (int s = -1; s <= 1; s += 2) {
                Vector3f p0 = new Vector3f(b0).add(s * th, 0, 0), p1 = new Vector3f(b1).add(s * th * (w1 < .5F ? .3F : 1), 0, 0);
                Vector3f r0 = new Vector3f(b0).add(s * th, k0 * r, w0 * r), r1 = new Vector3f(b1).add(s * th * (w1 < .5F ? .3F : 1), w1 < .5F ? 0 : k1 * r, w1 * r);
                face(out, p0, r0, r1, p1, STEEL, 1, new Vector3f(s, 0, 0));
                face(out, r0, e0, e1, r1, BRIGHT, 1, new Vector3f(s * .92F, .25F, .3F));
            }
            face(out, new Vector3f(b0).add(-th, 0, 0), new Vector3f(b0).add(th, 0, 0), new Vector3f(b1).add(w1 < .5F ? .1F : th, 0, 0), new Vector3f(b1).add(w1 < .5F ? -.1F : -th, 0, 0), STEEL_D, 1, new Vector3f(0, 0, -1));
            for (int end = 0; end < 2; end++) {
                Vector3f b = end == 0 ? b0 : b1, e = end == 0 ? e0 : e1;
                float w = end == 0 ? w0 : w1;
                if (w < .5F) continue;
                face(out, new Vector3f(b).add(-th, 0, 0), new Vector3f(b).add(th, 0, 0), e, new Vector3f(b).add(0, (end == 0 ? k0 : k1) * .8F, w * .8F), VIOLET, 1, new Vector3f(0, end == 0 ? -1 : 1, 0));
            }
            // The edge is light.
            for (int s = -1; s <= 1; s += 2) sheet(true, new Vector3f(b0).add(s * (th + .04F), 0, w0 * .5F), new Vector3f(e0).add(0, 0, .06F), new Vector3f(e1).add(0, 0, .06F), new Vector3f(b1).add(s * (th + .04F), 0, w1 * .5F), PALE, 0, .5F, .5F, 0);
        }

        /** A crack across a piece, from the edge toward the back, on both faces. */
        void fracture(Vector3f b0, Vector3f b1, float w0, float w1, float q, float lean, float bend) {
            float w = Mth.lerp(q, w0, w1), h = b1.y - b0.y, wide = .2F;
            Vector3f back = new Vector3f(b0).lerp(b1, q);
            for (int s = -1; s <= 1; s += 2) {
                Vector3f e = new Vector3f(back).add(s * .14F, 0, w * .98F), m = new Vector3f(back).add(s * .4F, h * .12F * (bend - .5F) + .3F, w * .5F), b = new Vector3f(back).add(s * .4F, h * .5F * (lean - .5F), 0);
                Vector3f up = new Vector3f(0, wide, 0);
                sheet(true, new Vector3f(e).sub(up), new Vector3f(e).add(up), new Vector3f(m).add(up), new Vector3f(m).sub(up), BRIGHT, .95F, .95F, .8F, .8F);
                sheet(true, new Vector3f(m).sub(up), new Vector3f(m).add(up), new Vector3f(b).add(0, .05F, 0), new Vector3f(b).sub(0, .05F, 0), BRIGHT, .8F, .8F, .1F, .1F);
                glow(m, 1.5F, VIOLET, .6F);
            }
        }

        /** A shard's outline on the skin: a kite from {@code a} to {@code b}, its two long sides in two tones. */
        void kite(Vector3f a, Vector3f b, Vector3f mid, Vector3f f, Vector3f x, Vector3f normal, float half, float longer, float up, int one, int two, float alpha) {
            Vector3f p = lift(new Vector3f(a).fma(-longer, f), normal, up), q = lift(new Vector3f(b).fma(longer, f), normal, up);
            Vector3f l = lift(new Vector3f(mid).fma(half, x), normal, up), r = lift(new Vector3f(mid).fma(-half, x), normal, up);
            VertexConsumer out = alpha < 1 ? soft() : solid();
            face(out, p, l, q, q, one, alpha, normal);
            face(out, p, q, r, r, two, alpha, normal);
        }

        /** A flat band along points on the skin. */
        void band(Vector3f[] p, Vector3f normal, float width, float up, int col, float from, float to) {
            VertexConsumer out = solid();
            Vector3f[][] e = edges(p, normal, width / 2, up);
            for (int i = 0; i + 1 < p.length; i++) face(out, e[i][0], e[i][1], e[i + 1][1], e[i + 1][0], col, Mth.lerp(i / (float) p.length, from, to), normal);
        }
        void glowBand(Vector3f[] p, Vector3f normal, float width, int col, float a) {
            Vector3f[][] e = edges(p, normal, width / 2, .05F);
            for (int i = 0; i + 1 < p.length; i++) {
                Vector3f m0 = lift(p[i], normal, .05F), m1 = lift(p[i + 1], normal, .05F);
                sheet(true, e[i][0], m0, m1, e[i + 1][0], col, 0, a, a, 0);
                sheet(true, m0, e[i][1], e[i + 1][1], m1, col, a, 0, 0, a);
            }
        }
        private static Vector3f[][] edges(Vector3f[] p, Vector3f normal, float half, float up) {
            Vector3f[][] out = new Vector3f[p.length][];
            for (int i = 0; i < p.length; i++) {
                Vector3f x = new Vector3f(p[Math.min(p.length - 1, i + 1)]).sub(p[Math.max(0, i - 1)]).cross(normal).normalize(half);
                out[i] = new Vector3f[]{lift(new Vector3f(p[i]).add(x), normal, up), lift(new Vector3f(p[i]).sub(x), normal, up)};
            }
            return out;
        }

        /** Fracture: a violet crack running off a shard's end along the skin. */
        void crack(Vector3f end, Vector3f way, Vector3f normal, float turn, float seg, int seed) {
            Vector3f side = new Vector3f(normal).cross(way), p = new Vector3f(end);
            Vector3f[] pts = new Vector3f[6];
            pts[0] = new Vector3f(p);
            for (int i = 0; i < 5; i++) {
                turn += .8F * (hash(seed, i) - .5F);
                p.fma(Mth.cos(turn) * seg, way).fma(Mth.sin(turn) * seg, side);
                pts[i + 1] = new Vector3f(p);
            }
            for (int i = 0; i < 5; i++) {
                float a0 = 1 - i / 6F, a1 = 1 - (i + 1) / 6F;
                Vector3f x = new Vector3f(pts[i + 1]).sub(pts[i]).cross(normal).normalize(), l0 = lift(pts[i], normal, .02F), l1 = lift(pts[i + 1], normal, .02F);
                face(solid(), new Vector3f(l0).fma(.17F * a0, x), new Vector3f(l0).fma(-.17F * a0, x), new Vector3f(l1).fma(-.17F * a1, x), new Vector3f(l1).fma(.17F * a1, x), VIOLET_D, 1, normal);
                for (int s = -1; s <= 1; s += 2) sheet(true, lift(l0, normal, .02F), new Vector3f(l0).fma(s * .6F * a0, x), new Vector3f(l1).fma(s * .6F * a1, x), lift(l1, normal, .02F), VIOLET, .8F * a0, 0, 0, .8F * a1);
            }
        }

        /** A quad of light ({@code light}) or of pale air, its strength given at each corner. */
        void sheet(boolean light, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int col, float ka, float kb, float kc, float kd) {
            VertexConsumer out = buffers.getBuffer(light ? Light.GLOW : Light.AIR);
            Matrix4f m = at.pose();
            put(out, m, a, col, ka); put(out, m, b, col, kb); put(out, m, c, col, kc);
            put(out, m, a, col, ka); put(out, m, c, col, kc); put(out, m, d, col, kd);
        }
        private static void put(VertexConsumer out, Matrix4f m, Vector3f p, int col, float a) {
            out.addVertex(m, p.x, p.y, p.z).setColor(col >> 16 & 255, col >> 8 & 255, col & 255, Math.clamp(Math.round(a * 255), 0, 255));
        }

        /** A round light, turned to the eye. */
        void glow(Vector3f centre, float radius, int col, float a) {
            if (a <= .004F) return;
            Vector3f p = at.pose().transformPosition(new Vector3f(centre)), view = p.lengthSquared() < 1e-6 ? new Vector3f(0, 0, 1) : new Vector3f(p).normalize();
            Vector3f x = new Vector3f(view).cross(Math.abs(view.y) > .95F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize(), y = new Vector3f(x).cross(view);
            VertexConsumer out = buffers.getBuffer(Light.GLOW);
            int r = col >> 16 & 255, g = col >> 8 & 255, b = col & 255, k = Math.clamp(Math.round(a * 255), 0, 255), h = Math.clamp(Math.round(a * 74), 0, 255);
            float R = radius * scale;
            for (int i = 0; i < 12; i++) {
                float t0 = i * Mth.TWO_PI / 12, t1 = (i + 1) * Mth.TWO_PI / 12, c0 = Mth.cos(t0), s0 = Mth.sin(t0), c1 = Mth.cos(t1), s1 = Mth.sin(t1);
                spot(out, p, x, y, 0, 0, r, g, b, k); spot(out, p, x, y, c0 * R * .42F, s0 * R * .42F, r, g, b, h); spot(out, p, x, y, c1 * R * .42F, s1 * R * .42F, r, g, b, h);
                spot(out, p, x, y, c0 * R * .42F, s0 * R * .42F, r, g, b, h); spot(out, p, x, y, c0 * R, s0 * R, r, g, b, 0); spot(out, p, x, y, c1 * R, s1 * R, r, g, b, 0);
                spot(out, p, x, y, c0 * R * .42F, s0 * R * .42F, r, g, b, h); spot(out, p, x, y, c1 * R, s1 * R, r, g, b, 0); spot(out, p, x, y, c1 * R * .42F, s1 * R * .42F, r, g, b, h);
            }
        }
        private static void spot(VertexConsumer out, Vector3f p, Vector3f x, Vector3f y, float u, float v, int r, int g, int b, int a) {
            out.addVertex(p.x + x.x * u + y.x * v, p.y + x.y * u + y.y * v, p.z + x.z * u + y.z * v).setColor(r, g, b, a);
        }
    }

    /** Light added to what is behind it, and pale air over it: both seen from either side, never in the depth buffer. */
    private static final class Light extends RenderType {
        static final RenderType GLOW = type("_shard_light", LIGHTNING_TRANSPARENCY), AIR = type("_shard_air", TRANSLUCENT_TRANSPARENCY);

        private static RenderType type(String name, TransparencyStateShard blend) {
            return create(HeroesEvolved.MOD_ID + name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLES, 1536, false, false,
                    CompositeState.builder().setShaderState(new RenderStateShard.ShaderStateShard(EffectShaders::positionColor))
                            .setTransparencyState(blend).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
        private Light(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
