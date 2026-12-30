package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Arc Flash, worn on the body: while an electrokinetic is the circuit, a thin field of current hugs the model, the way a
 * charged creeper wears its swirl, but in Electro's own blue-white. It is our own texture (thin jagged filaments,
 * {@code tools/GenerateElectroTextures.java}), scrolled in two passes that drift against each other so the current
 * crawls every way rather than sliding one way, added to the body's light so it never hides the skin. Small arcs crawl
 * over the limbs and round their corners, and jump from hand to hand.
 *
 * <ul>
 *   <li><b>How much:</b> going into the bolt and out of it ({@code electro/LivingBolt}), and in Arc Flash ({@link ClientReserves}): it comes in as the arc is dragged open and pulses for as
 *   long as it lasts, wilder once it has turned on them. What they carry the rest of the time is the rungs on their back
 *   ({@code client/effects/setpiece/CircuitArt}).</li>
 *   <li><b>Where:</b> drawn from the parts of the model as posed this frame (vanilla, the body rig's bends and the
 *   fighting styles' whole-body turns), so field and arcs follow every pose. A part under a helmet, chestplate or boots
 *   wears the field just outside the armour instead.</li>
 *   <li><b>First person:</b> the same field on the hands the player sees, both the power gestures'
 *   ({@code events/FirstPersonArmEvents}) and vanilla's idle arm, in camera space, with fewer, smaller arcs.</li>
 *   <li><b>Shader packs:</b> skipped in Iris's shadow pass (it would land in the shadow map from the sun's camera); the
 *   arcs draw with the lightning render type, which a pack keeps full bright, and are lifted as other glows are
 *   ({@link EffectShaders#lift()}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ElectroChargeField {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/electro_field.png");
    private static final ModelLayerLocation SKIN_WIDE = layer("skin_wide"), SKIN_SLIM = layer("skin_slim"),
            ARMOUR_WIDE = layer("armour_wide"), ARMOUR_SLIM = layer("armour_slim"),
            HAND_WIDE = layer("hand_wide"), HAND_SLIM = layer("hand_slim");
    /**
     * How far the field stands off the skin, in model pixels: just outside the hat and jacket (0.5 and 0.25), a thin
     * shell where the charged creeper's stands off two. Over armour (whose outer layer is 1.0), just outside that.
     */
    static final float SKIN = .6F, ARMOUR = 1.2F;
    /**
     * A first-person arm's shell: just outside the sleeve (0.25), and never armour's (vanilla draws no armour on that
     * arm). Its near end is a hand's breadth from the eye, where the body's 0.6 swelled into a pale band beside the arm.
     */
    static final float HAND = .32F;
    /** Electro's palette (ElectroArt's): indigo, blue, ion, core. */
    private static final int BLUE = 0x5588FF, ION = 0x84D5FF, CORE = 0xEAF5FF;
    /** Full-bright light: the field is light, not a surface lit by the world. */
    private static final int LIT = 0xF000F0;

    /** The shells, made from the baked layers when renderers are built (one per arm width and inflation). */
    private static PlayerModel<AbstractClientPlayer> skinWide, skinSlim, armourWide, armourSlim, handWide, handSlim;

    private ElectroChargeField() {}

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "electro_field"), name);
    }

    @SubscribeEvent
    public static void definitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SKIN_WIDE, () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(SKIN), false), 64, 64));
        event.registerLayerDefinition(SKIN_SLIM, () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(SKIN), true), 64, 64));
        event.registerLayerDefinition(ARMOUR_WIDE, () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(ARMOUR), false), 64, 64));
        event.registerLayerDefinition(ARMOUR_SLIM, () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(ARMOUR), true), 64, 64));
        event.registerLayerDefinition(HAND_WIDE, () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(HAND), false), 64, 64));
        event.registerLayerDefinition(HAND_SLIM, () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(HAND), true), 64, 64));
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        var context = event.getContext();
        skinWide = new PlayerModel<>(context.bakeLayer(SKIN_WIDE), false);
        skinSlim = new PlayerModel<>(context.bakeLayer(SKIN_SLIM), true);
        armourWide = new PlayerModel<>(context.bakeLayer(ARMOUR_WIDE), false);
        armourSlim = new PlayerModel<>(context.bakeLayer(ARMOUR_SLIM), true);
        handWide = new PlayerModel<>(context.bakeLayer(HAND_WIDE), false);
        handSlim = new PlayerModel<>(context.bakeLayer(HAND_SLIM), true);
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer)
                renderer.addLayer(new Field(renderer, skin == PlayerSkin.Model.SLIM));
    }

    // ------------------------------------------------------------------
    // How bright, how lively
    // ------------------------------------------------------------------

    /** How far into Arc Flash this body is, 0 to 1. */
    private static float share(AbstractClientPlayer player, float partial) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), "electrokinesis");
        if (held == null) return 0;
        // Coming apart into a bolt, and the current still on them for a moment after they are back.
        float apart = com.jayptucker.heroesevolved.network.ClientArmPoseState.get(player.getId()) == com.jayptucker.heroesevolved.ability.ArmPose.ELECTRO_BECOME
                ? Math.clamp(com.jayptucker.heroesevolved.network.ClientArmPoseState.ageTicks(player.getId()) / 6F, 0, 1) : held.eased(com.jayptucker.heroesevolved.electro.ElectroMoves.RIDING, partial);
        return Math.max(apart, held.surging() ? Math.clamp(held.lit(partial), .05F, 1) : 0);
    }

    /** The field's brightness this frame (the vertex colour of an added-light pass), or 0 for none. */
    static float glow(int entity, float share, float partial) {
        if (share <= 0) return 0;
        float now = now(partial);
        ClientReserves.Held held = ClientReserves.get(entity);
        float burn = held == null ? 0 : held.burn(partial);
        float glow = share * (.34F + .06F * Mth.sin(now * .32F) + burn * .16F * Mth.sin(now * 1.1F));
        // A crackle in the brightness, re-struck every other tick: livelier the more is stored.
        glow *= 1 - share * .22F + share * .3F * hash(entity, (int) (now / 2));
        // Under a shader pack the shell is lit like a mob and washes out in daylight: the same lift the set pieces get.
        return glow * EffectShaders.lift();
    }

    /** How many arcs to strike at once and how likely each is: none as it comes in, a few at full. */
    private static int slots(float share) { return share >= .9F ? 4 : share >= .5F ? 3 : 2; }

    private static float chance(float share) { return Math.clamp((share - .1F) * .95F, 0, .85F); }

    private static float now(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : (level.getGameTime() % 240000) + partial;
    }

    /** A steady hash of two ints, 0 to 1. */
    static float hash(int a, int b) {
        int h = a * 0x27D4EB2D ^ b * 0x165667B1;
        h ^= h >>> 15; h *= 0x85EBCA6B; h ^= h >>> 13; h *= 0xC2B2AE35; h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    /** The two scrolling passes: offsets that drift on out-of-step waves (never one diagonal), faster when fuller. */
    private static RenderType pass(int which, float age, float share) {
        float f = age * (.7F + 1.3F * share);
        float u = which == 0 ? .5F * Mth.sin(f * .021F) + .25F * Mth.sin(f * .053F)
                : -.45F * Mth.sin(f * .016F + 2) + .3F * Mth.cos(f * .047F);
        float v = which == 0 ? .5F * Mth.cos(f * .017F) + .25F * Mth.sin(f * .041F + 1)
                : .5F * Mth.sin(f * .024F + .7F) - .25F * Mth.cos(f * .035F);
        return RenderType.energySwirl(TEXTURE, u - Mth.floor(u), v - Mth.floor(v));
    }

    private static int grey(float v) {
        int c = Math.round(255 * Mth.clamp(v, 0, 1));
        return 0xFF000000 | c << 16 | c << 8 | c;
    }

    // ------------------------------------------------------------------
    // The body
    // ------------------------------------------------------------------

    /** The layer every player renderer wears. */
    private static final class Field extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private final boolean slim;

        Field(PlayerRenderer renderer, boolean slim) {
            super(renderer);
            this.slim = slim;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing,
                           float amount, float partial, float age, float yaw, float pitch) {
            if (player.isInvisible() || IrisLink.shadowPass()) return;
            float share = share(player, partial), glow = glow(player.getId(), share, partial);
            if (glow <= 0) return;
            PlayerModel<AbstractClientPlayer> body = getParentModel();
            ModelPart[] drawn = parts(body);
            ModelPart[] shell = new ModelPart[drawn.length];
            float[] inflation = new float[drawn.length];
            for (int i = 0; i < drawn.length; i++) {
                boolean armoured = armoured(player, i);
                PlayerModel<AbstractClientPlayer> model = armoured ? (slim ? armourSlim : armourWide) : (slim ? skinSlim : skinWide);
                shell[i] = parts(model)[i];
                shell[i].copyFrom(drawn[i]);
                shell[i].visible = drawn[i].visible;
                inflation[i] = armoured ? ARMOUR : SKIN;
            }
            for (int pass = 0; pass < 2; pass++) {
                VertexConsumer out = buffers.getBuffer(pass(pass, age, share));
                int color = grey(glow * (pass == 0 ? 1 : .62F));
                for (ModelPart part : shell) if (part.visible) part.render(pose, out, LIT, OverlayTexture.NO_OVERLAY, color);
            }
            Arcs.body(pose, buffers, player, drawn, inflation, slim, share, share >= .9F, partial);
        }
    }

    /** The same thin shell over {@code body} as posed now, in one flat colour, for another power's light ({@link SunVeins}). */
    static void shell(AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> body, boolean slim, PoseStack pose, VertexConsumer out, int color) {
        ModelPart[] drawn = parts(body);
        for (int i = 0; i < drawn.length; i++) {
            ModelPart part = parts(armoured(player, i) ? (slim ? armourSlim : armourWide) : (slim ? skinSlim : skinWide))[i];
            part.copyFrom(drawn[i]);
            part.visible = drawn[i].visible;
            if (part.visible) part.render(pose, out, LIT, OverlayTexture.NO_OVERLAY, color);
        }
    }

    /** Head, body, right arm, left arm, right leg, left leg. */
    private static ModelPart[] parts(PlayerModel<?> model) {
        return new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
    }

    /** Whether the part at {@code index} (as {@link #parts}) is under armour's outer layer: helmet, chestplate or boots. */
    private static boolean armoured(AbstractClientPlayer player, int index) {
        EquipmentSlot slot = switch (index) {
            case 0 -> EquipmentSlot.HEAD;
            case 1, 2, 3 -> EquipmentSlot.CHEST;
            default -> EquipmentSlot.FEET;
        };
        return !player.getItemBySlot(slot).isEmpty();
    }

    // ------------------------------------------------------------------
    // First person
    // ------------------------------------------------------------------

    /**
     * The field on a first-person arm the power gestures drew ({@code FirstPersonArmEvents}), its pose already set and
     * {@code pose} where it was drawn.
     */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, HumanoidArm side,
                                      ModelPart arm, float partial) {
        if (IrisLink.shadowPass()) return;
        // Close to the camera and large on screen: dimmer than on a body seen from outside.
        float share = share(player, partial), glow = glow(player.getId(), share, partial) * .7F;
        if (glow <= 0) return;
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        PlayerModel<AbstractClientPlayer> model = slim ? handSlim : handWide;
        if (model == null) return;
        ModelPart shell = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        shell.copyFrom(arm);
        shell.visible = true;
        float age = player.tickCount + partial;
        // Under a shader pack the shell is left off this arm: the pack's hand pass drew its lines as holes through the
        // arm (the grass behind showing in the field's shape). The arcs, in the lightning type, still draw true.
        if (!IrisLink.shadersOn())
            for (int pass = 0; pass < 2; pass++)
                shell.render(pose, buffers.getBuffer(pass(pass, age, share)), LIT, OverlayTexture.NO_OVERLAY, grey(glow * (pass == 0 ? 1 : .62F)));
        Arcs.firstPerson(pose, buffers, player, side, shell, HAND, slim, share, share >= .9F, partial);
    }

    /** After both first-person arms are drawn: an arc between the two hands now and then. */
    public static void firstPersonHands(MultiBufferSource buffers, AbstractClientPlayer player, float partial) {
        float share = share(player, partial);
        if (share <= 0 || IrisLink.shadowPass()) return;
        Arcs.betweenFirstPersonHands(buffers, player, share, share >= .9F, partial);
    }

    /** Vanilla's own first-person arm (an empty hand, no power gesture): drawn as vanilla would, then the field (or {@link SunVeins}) on it. */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    public static final class Hands {
        private static boolean drawing;

        private Hands() {}

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void arm(RenderArmEvent event) {
            AbstractClientPlayer player = event.getPlayer();
            if (drawing || player.isInvisible()) return;
            float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            if (share(player, partial) <= 0 && !SunVeins.shows(player) && !VibeBands.shows(player) && !ShardBlade.shows(player)
                    && !ChalkArms.shows(player)
                    && !BarkSkin.shows(player) && !StonePlates.shows(player) && !RimeBands.shows(player)
                    && !com.jayptucker.heroesevolved.render.LastDayGrimeLayer.shows(player)
                    && !com.jayptucker.heroesevolved.client.aged.AgeLayer.shows(player)) return;
            if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
            event.setCanceled(true);
            drawing = true;
            try {
                // Vanilla sets the arm's pose and draws the skin; the field then goes on over the arm it posed.
                boolean right = event.getArm() == HumanoidArm.RIGHT;
                if (right) renderer.renderRightHand(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player);
                else renderer.renderLeftHand(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player);
                ModelPart arm = right ? renderer.getModel().rightArm : renderer.getModel().leftArm;
                // The dirt and blood of the fall lie on the skin, under everything a power puts there.
                com.jayptucker.heroesevolved.render.LastDayGrimeLayer.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player, event.getArm(), arm,
                        right ? renderer.getModel().rightSleeve : renderer.getModel().leftSleeve, partial);
                firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), player, event.getArm(), arm, partial);
                SunVeins.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), player, event.getArm(), arm, partial);
                VibeBands.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), player, event.getArm(), arm, partial);
                ShardBlade.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player, event.getArm(), arm, partial);
                ChalkArms.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player, event.getArm(), arm, partial);
                StonePlates.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player, event.getArm(), arm, partial);
                RimeBands.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player, event.getArm(), arm, partial);
                BarkSkin.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player, event.getArm(), arm, partial);
                com.jayptucker.heroesevolved.client.aged.AgeLayer.firstPersonArm(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player, event.getArm(), arm, partial, true);
            } finally {
                drawing = false;
            }
        }
    }

    // ------------------------------------------------------------------
    // The arcs
    // ------------------------------------------------------------------

    /**
     * Small arcs on a charged body, drawn as camera-facing strokes in Electro's palette (a blue halo, an ion channel, a
     * white core) with the lightning render type. Every arc is worked out from the parts as posed this frame, in the
     * pose's own space (camera at the origin), so it rides on the body whatever it is doing. Each lives two ticks and the
     * next strikes elsewhere; the slots are staggered so they never all change at once.
     */
    static final class Arcs {
        /** Where each first-person hand was drawn this frame (camera space), for the arc between them. */
        private static final Vector3f[] HANDS = {new Vector3f(), new Vector3f()};
        private static final long[] HAND_FRAME = {-1, -1};
        /**
         * First-person half-widths per block from the eye: about 5 and 7 screen pixels for the ion body at 1080p and
         * a 70-degree view (a hand is 0.3 to 0.8 blocks away, where the body's widths would be a band across the view).
         */
        private static final float FIRST_PERSON_CRAWL = .0035F, FIRST_PERSON_LEAP = .005F;
        private static long frame;

        private Arcs() {}

        /** Part boxes in their own pixels (x, y, z min, then max), as PlayerModel builds them; arms by width. */
        private static float[] box(int part, boolean slim) {
            return switch (part) {
                case 0 -> new float[] {-4, -8, -4, 4, 0, 4};
                case 1 -> new float[] {-4, 0, -2, 4, 12, 2};
                case 2 -> slim ? new float[] {-2, -2, -2, 1, 10, 2} : new float[] {-3, -2, -2, 1, 10, 2};
                case 3 -> slim ? new float[] {-1, -2, -2, 2, 10, 2} : new float[] {-1, -2, -2, 3, 10, 2};
                default -> new float[] {-2, 0, -2, 2, 12, 2};
            };
        }

        /** The fingertips of an arm, in the arm's pixels: the middle of the bottom of its box. */
        private static Vector3f tip(int part, boolean slim) {
            float[] b = box(part, slim);
            return new Vector3f((b[0] + b[3]) / 2, b[4], (b[2] + b[5]) / 2);
        }

        static void body(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, ModelPart[] parts,
                         float[] inflation, boolean slim, float share, boolean full, float partial) {
            float chance = chance(share);
            if (chance <= 0 && !full) return;
            Matrix4f[] at = new Matrix4f[parts.length];
            for (int i = 0; i < parts.length; i++) {
                pose.pushPose();
                parts[i].translateAndRotate(pose);
                at[i] = new Matrix4f(pose.last().pose());
                pose.popPose();
            }
            Matrix4f root = pose.last().pose();
            VertexConsumer out = buffers.getBuffer(EffectShaders.lightning());
            float now = now(partial);
            int id = player.getId(), slots = slots(share);
            for (int k = 0; k < slots; k++) {
                int window = (int) ((now + k * 2F / slots) / 2);
                int seed = id * 7919 + window * 131 + k * 17;
                if (hash(seed, 0) >= chance) continue;
                float life = ((now + k * 2F / slots) / 2) - window;
                float alpha = (1 - .55F * life) * (.55F + .45F * share);
                float kind = hash(seed, 1);
                if (kind < (full ? .3F : .16F)) {
                    // From one palm to the other, bowed out in front of the body.
                    Vector3f right = at[2].transformPosition(px(tip(2, slim)), new Vector3f());
                    Vector3f left = at[3].transformPosition(px(tip(3, slim)), new Vector3f());
                    Vector3f ahead = root.transformDirection(new Vector3f(0, 0, -1)).normalize();
                    leap(out, right, left, ahead, alpha, seed, full, 0);
                    continue;
                }
                int part = pick(hash(seed, 2));
                if (!parts[part].visible) continue;
                Vector3f[] path = crawl(part, slim, inflation[part], seed, part >= 2 && part <= 3 && hash(seed, 9) < .3F);
                for (Vector3f point : path) at[part].transformPosition(point);
                stroke(out, path, full ? .03F : .024F, alpha, 0);
            }
        }

        static void firstPerson(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, HumanoidArm side,
                                ModelPart arm, float inflation, boolean slim, float share, boolean full, float partial) {
            int part = side == HumanoidArm.RIGHT ? 2 : 3;
            pose.pushPose();
            arm.translateAndRotate(pose);
            Matrix4f at = new Matrix4f(pose.last().pose());
            pose.popPose();
            // Remember where this hand is, for an arc to the other one.
            long frameNow = frame(partial);
            at.transformPosition(px(tip(part, slim)), HANDS[part - 2]);
            HAND_FRAME[part - 2] = frameNow;
            float chance = chance(share) * .7F;
            if (chance <= 0) return;
            VertexConsumer out = buffers.getBuffer(EffectShaders.lightning());
            float now = now(partial);
            int slots = full ? 2 : 1;
            for (int k = 0; k < slots; k++) {
                int window = (int) ((now + k) / 2);
                int seed = player.getId() * 3571 + part * 977 + window * 131 + k * 17;
                if (hash(seed, 0) >= chance) continue;
                float life = ((now + k) / 2) - window;
                Vector3f[] path = crawl(part, slim, inflation, seed, hash(seed, 9) < .45F);
                for (Vector3f point : path) at.transformPosition(point);
                stroke(out, path, .018F, (1 - .55F * life) * (.5F + .4F * share), FIRST_PERSON_CRAWL);
            }
        }

        static void betweenFirstPersonHands(MultiBufferSource buffers, AbstractClientPlayer player, float share, boolean full,
                                            float partial) {
            long frameNow = frame(partial);
            if (HAND_FRAME[0] != frameNow || HAND_FRAME[1] != frameNow) return;
            float now = now(partial);
            int window = (int) (now / 3);
            int seed = player.getId() * 6151 + window * 37;
            if (hash(seed, 0) >= chance(share) * (full ? 1.1F : .6F)) return;
            float life = now / 3 - window;
            // In the view, "ahead" is away from the camera: bow the arc out in front of the palms.
            leap(buffers.getBuffer(EffectShaders.lightning()), HANDS[0], HANDS[1], new Vector3f(0, 0, -1),
                    (1 - .5F * life) * (.55F + .4F * share), seed, full, FIRST_PERSON_LEAP);
        }

        /** A counter that changes every frame and only then (the partial tick alone repeats across frames). */
        private static long frame(float partial) {
            return Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() * 1000 + (long) (partial * 999);
        }

        /** Arms most, then legs, body and head. */
        private static int pick(float roll) {
            if (roll < .17F) return 2;
            if (roll < .34F) return 3;
            if (roll < .48F) return 4;
            if (roll < .62F) return 5;
            if (roll < .87F) return 1;
            return 0;
        }

        private static Vector3f px(Vector3f pixels) { return new Vector3f(pixels).div(16); }

        /**
         * An arc crawling over one part: a short walk round the box's sides and along its length, arching a little off
         * the field in the middle, turning the corners as it goes. {@code spark} sends it off the fingertips instead.
         * Points are in the part's own space, in blocks.
         */
        private static Vector3f[] crawl(int part, boolean slim, float inflation, int seed, boolean spark) {
            float[] b = box(part, slim);
            int n = 6;
            Vector3f[] path = new Vector3f[n];
            if (spark) {
                // From the fingertips, out past the hand: a short spark that dies in the air.
                Vector3f tip = tip(part, slim);
                float angle = Mth.TWO_PI * hash(seed, 3), reach = 2.2F + 2.4F * hash(seed, 4);
                for (int i = 0; i < n; i++) {
                    float u = i / (n - 1F), wobble = (hash(seed, 20 + i) - .5F) * 1.1F * Mth.sin(Mth.PI * u);
                    path[i] = px(new Vector3f(tip.x + (Mth.cos(angle) * 1.6F + wobble) * u, tip.y + inflation + reach * u,
                            tip.z + (Mth.sin(angle) * 1.6F - wobble) * u));
                }
                return path;
            }
            float w = b[3] - b[0], d = b[5] - b[2], h = b[4] - b[1];
            float perimeter = 2 * (w + d);
            float p0 = perimeter * hash(seed, 3);
            float dp = (hash(seed, 4) < .5F ? -1 : 1) * (.8F + 3.4F * hash(seed, 5));
            float run = part == 0 ? 1 + 2.5F * hash(seed, 6) : 2 + 4 * hash(seed, 6);
            float y0 = b[1] + h * (.1F + .8F * hash(seed, 7));
            float dy = (hash(seed, 8) < .5F ? -1 : 1) * run;
            if (y0 + dy < b[1] + .3F || y0 + dy > b[4] - .3F) dy = -dy;
            for (int i = 0; i < n; i++) {
                float u = i / (n - 1F), bow = Mth.sin(Mth.PI * u);
                float p = p0 + dp * u + (hash(seed, 20 + i) - .5F) * 1.2F * bow;
                float y = Mth.clamp(y0 + dy * u + (hash(seed, 40 + i) - .5F) * .9F * bow, b[1] + .2F, b[4] - .2F);
                float out = inflation + .2F + .45F * bow * hash(seed, 60 + i);
                path[i] = px(around(b, p, y, out));
            }
            return path;
        }

        /** A point on the box's sides, {@code p} pixels round them from the front-left corner, pushed out by {@code out}. */
        private static Vector3f around(float[] b, float p, float y, float out) {
            float x0 = b[0] - out, x1 = b[3] + out, z0 = b[2] - out, z1 = b[5] + out;
            float w = x1 - x0, d = z1 - z0, perimeter = 2 * (w + d);
            // Measured on the box as pushed out, so a walk keeps its length whatever the inflation.
            p = ((p * perimeter / (2 * (b[3] - b[0] + b[5] - b[2]))) % perimeter + perimeter) % perimeter;
            if (p < w) return new Vector3f(x0 + p, y, z0);
            p -= w;
            if (p < d) return new Vector3f(x1, y, z0 + p);
            p -= d;
            if (p < w) return new Vector3f(x1 - p, y, z1);
            p -= w;
            return new Vector3f(x0, y, z1 - p);
        }

        /** An arc leaping from one palm to the other, bowed out along {@code ahead} so it goes round the body. */
        private static void leap(VertexConsumer out, Vector3f from, Vector3f to, Vector3f ahead, float alpha, int seed, boolean full,
                                 float near) {
            float span = from.distance(to);
            if (span < .12F || span > 1.7F) return;
            int n = 9;
            Vector3f[] path = new Vector3f[n];
            Vector3f across = new Vector3f(to).sub(from);
            Vector3f side = new Vector3f(across).cross(ahead);
            if (side.lengthSquared() < 1e-6F) side.set(0, 1, 0);
            side.normalize();
            float bow = .1F + .22F * Math.min(1, span) + .06F * hash(seed, 2);
            float jag = .035F + .03F * span;
            for (int i = 0; i < n; i++) {
                float u = i / (n - 1F), arch = Mth.sin(Mth.PI * u);
                path[i] = new Vector3f(from).lerp(to, u).add(new Vector3f(ahead).mul(bow * arch))
                        .add(new Vector3f(side).mul((hash(seed, 10 + i) - .5F) * 2 * jag * arch))
                        .add(new Vector3f(ahead).mul((hash(seed, 30 + i) - .5F) * jag * arch));
            }
            stroke(out, path, full ? .03F : .024F, alpha, near);
        }

        /**
         * Electro's three-layer channel as camera-facing strips: a blue halo, an ion body and a white core. {@code near},
         * when above 0, caps the half-width at that much per block from the camera, so an arc on a first-person hand
         * (a few tenths of a block from the eye) stays a thread on screen instead of a pale band across the view.
         */
        private static void stroke(VertexConsumer out, Vector3f[] path, float width, float alpha, float near) {
            alpha *= EffectShaders.lift();
            strip(out, path, width * 2.4F, near * 2.4F, BLUE, alpha * .32F);
            strip(out, path, width, near, ION, alpha * .62F);
            strip(out, path, width * .38F, near * .38F, CORE, alpha * .95F);
        }

        /** One strip along {@code path}, tapering at both ends, facing the camera (at the origin of this space). */
        private static void strip(VertexConsumer out, Vector3f[] path, float width, float near, int rgb, float alpha) {
            int n = path.length;
            if (n < 2 || alpha < .01F) return;
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255, a = Math.round(255 * Mth.clamp(alpha, 0, 1));
            Vector3f[] side = new Vector3f[n];
            for (int i = 0; i < n; i++) {
                Vector3f along = new Vector3f(path[Math.min(n - 1, i + 1)]).sub(path[Math.max(0, i - 1)]);
                Vector3f s = along.cross(path[i], new Vector3f());
                if (s.lengthSquared() < 1e-10F) s.set(0, 1, 0);
                float u = i / (n - 1F);
                float w = near > 0 ? Math.min(width, near * path[i].length()) : width;
                side[i] = s.normalize(w * (.3F + .7F * Mth.sin(Mth.PI * Math.min(1, .15F + .85F * u))));
            }
            for (int i = 0; i < n - 1; i++) {
                Vector3f p = path[i], q = path[i + 1], sp = side[i], sq = side[i + 1];
                // Both windings: whichever faces the camera is drawn.
                quad(out, p.x - sp.x, p.y - sp.y, p.z - sp.z, p.x + sp.x, p.y + sp.y, p.z + sp.z,
                        q.x + sq.x, q.y + sq.y, q.z + sq.z, q.x - sq.x, q.y - sq.y, q.z - sq.z, r, g, b, a);
                quad(out, q.x - sq.x, q.y - sq.y, q.z - sq.z, q.x + sq.x, q.y + sq.y, q.z + sq.z,
                        p.x + sp.x, p.y + sp.y, p.z + sp.z, p.x - sp.x, p.y - sp.y, p.z - sp.z, r, g, b, a);
            }
        }

        private static void quad(VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1,
                                 float x2, float y2, float z2, float x3, float y3, float z3, int r, int g, int b, int a) {
            out.addVertex(x0, y0, z0).setColor(r, g, b, a);
            out.addVertex(x1, y1, z1).setColor(r, g, b, a);
            out.addVertex(x2, y2, z2).setColor(r, g, b, a);
            out.addVertex(x3, y3, z3).setColor(r, g, b, a);
        }
    }
}
