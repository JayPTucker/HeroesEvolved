package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.turning.DirectorEntity;
import com.jayptucker.heroesevolved.turning.NoonMoves;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * An old man who has stood straight all his life: one hand behind his back, the Noon Glass upright beside him like a
 * walking stick. Every move is made with the staff: his arm carries it and his wrist keeps it at the angle the pose asks
 * for ({@link Pose#staff}, degrees up from pointing straight ahead), so the light always has a glass to leave from. Where
 * the glass really is in the frame being drawn is left on him ({@link DirectorEntity#seen}) for {@code NoonArt}.
 */
public final class DirectorRenderer extends MobRenderer<DirectorEntity, PlayerModel<DirectorEntity>> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/director.png");
    private static final float KNEE_FRONT = -1.23F, KNEE_BACK = -.1F, KNEE_RIGHT = 1.23F, KNEE_LEFT = 1.65F, KNEE_DROP = 4;
    /** The staff against its model in anyone else's hand: he carries it full length. */
    private static final float LONG = 1.4F;
    /** The item's own turn in the hand (tools/generate-director.py, "display") and how far up the staff the glass is, in model units. */
    private static final float TURN = 50, GLASS = 18.4F, ITEM = 1.1F;

    /** What he looks like at a moment: arms (x, y, z), the staff's angle, his body and head, and how far down on one knee. */
    private static final class Pose {
        float rx = -.7F, ry, rz = .06F, lx = .55F, ly = .35F, lz = .12F, staff = 90, bx, by, hx, hz, kneel, step;
        Pose with(Pose o, float k) {
            Pose p = new Pose();
            p.rx = Mth.lerp(k, rx, o.rx); p.ry = Mth.lerp(k, ry, o.ry); p.rz = Mth.lerp(k, rz, o.rz);
            p.lx = Mth.lerp(k, lx, o.lx); p.ly = Mth.lerp(k, ly, o.ly); p.lz = Mth.lerp(k, lz, o.lz);
            p.staff = Mth.lerp(k, staff, o.staff); p.bx = Mth.lerp(k, bx, o.bx); p.by = Mth.lerp(k, by, o.by);
            p.hx = Mth.lerp(k, hx, o.hx); p.hz = Mth.lerp(k, hz, o.hz); p.kneel = Mth.lerp(k, kneel, o.kneel); p.step = Mth.lerp(k, step, o.step);
            return p;
        }
    }
    private static Pose pose(float rx, float ry, float rz, float lx, float ly, float lz, float staff, float bx, float by, float hx, float step) {
        Pose p = new Pose();
        p.rx = rx; p.ry = ry; p.rz = rz; p.lx = lx; p.ly = ly; p.lz = lz; p.staff = staff; p.bx = bx; p.by = by; p.hx = hx; p.step = step;
        return p;
    }
    private static float smooth(float a, float b, float x) { float k = Mth.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }

    private static final Pose STAND = new Pose(),
            WIND_RIGHT = pose(-1.35F, 1.05F, .1F, -.5F, .3F, -.35F, 35, .04F, .55F, 0, .3F), CUT_LEFT = pose(-1.25F, -1.05F, 0, .5F, 0, -.5F, 12, .12F, -.6F, .05F, .45F),
            CUT_RIGHT = pose(-1.35F, 1.2F, .15F, -.3F, 0, -.6F, 14, .1F, .6F, .05F, -.4F),
            DRAWN = pose(.75F, .15F, .1F, -1.2F, .15F, 0, 8, -.08F, .5F, -.05F, -.45F), LUNGE = pose(-1.5F, -.15F, 0, .8F, .1F, -.35F, 3, .22F, -.4F, -.15F, .75F),
            LEVEL = pose(-1.25F, -.25F, 0, -1.2F, .55F, 0, 16, .06F, .15F, 0, .35F), SPENT_LEVEL = pose(-1.6F, -.1F, 0, -1.3F, .5F, 0, 40, -.12F, .1F, -.1F, .4F),
            CATCH = pose(-2.35F, .1F, .1F, -1.35F, .1F, 0, 78, -.1F, .1F, -.35F, .2F), THROW = pose(-1.1F, 0, 0, .35F, 0, -.3F, 30, .2F, -.15F, .15F, .5F),
            HIDE = pose(-1.45F, .15F, .05F, -2.15F, .75F, 0, 84, -.05F, .1F, .45F, .15F), OPEN = pose(-1.75F, .3F, .2F, -2.25F, .85F, 0, 80, -.12F, .15F, .5F, .2F),
            LOW = pose(-1, 0, 0, -1, 0, 0, 92, .22F, 0, .35F, .15F), HIGH = pose(-2.85F, 0, .12F, -2.85F, 0, -.12F, 90, -.14F, 0, -.6F, .1F), DOWN = pose(-.85F, 0, 0, -.35F, 0, -.75F, 88, .3F, 0, .3F, .4F),
            POUR = pose(-1.5F, -.2F, 0, -1.55F, .6F, 0, 34, .05F, .12F, .02F, .3F),
            REEL = pose(-1, .55F, .3F, -2.2F, .6F, 0, 62, -.25F, .2F, -.4F, -.3F), KNEEL = pose(-1.25F, -.1F, 0, .15F, 0, -.15F, 90, .22F, 0, .4F, 0),
            CALL_UP = pose(-2.5F, .2F, .2F, -.4F, 0, -1, 90, -.12F, 0, -.25F, .1F), CALL_DOWN = pose(-.95F, 0, .05F, -.6F, 0, -1.35F, 90, .08F, 0, -.1F, .25F);
    static { KNEEL.kneel = 1; }

    /** Where every move puts him {@code t} ticks in, its blow at {@code w}. */
    private static Pose at(DirectorEntity d, float partial) {
        float t = d.moveAge(partial), w = Math.max(1, d.windup());
        NoonMoves.Move move = d.move();
        if (move != null) {
            float strike = smooth(w - 3, w, t), back = smooth(w + 6, w + 18, t);
            return switch (move) {
                case SWEEP -> STAND.with(WIND_RIGHT, smooth(0, w - 5, t)).with(CUT_LEFT, strike);
                case BACKSWEEP -> CUT_LEFT.with(CUT_RIGHT, strike);
                case THRUST -> CUT_RIGHT.with(DRAWN, smooth(0, w - 6, t)).with(LUNGE, strike).with(STAND, smooth(w + 8, w + 18, t));
                case LINE -> STAND.with(LEVEL, smooth(0, 8, t)).with(SPENT_LEVEL, smooth(w - 1, w + 2, t)).with(STAND, back);
                case FOCUS -> STAND.with(CATCH, smooth(0, 9, t)).with(THROW, strike).with(STAND, back);
                case FLASH -> STAND.with(HIDE, smooth(0, 10, t)).with(OPEN, strike).with(STAND, back);
                case NOON -> STAND.with(LOW, smooth(0, 14, t)).with(HIGH, smooth(16, 40, t)).with(DOWN, smooth(w - 4, w, t));
                case WICK -> STAND.with(LEVEL, smooth(0, 8, t)).with(POUR, smooth(w - 8, w, t));
            };
        }
        return switch (d.state()) {
            case DirectorEntity.REELING -> { Pose p = STAND.with(REEL, smooth(0, 3, t)); p.hz = Mth.sin(t * .45F) * .12F; yield p; }
            case DirectorEntity.SPENT -> DOWN.with(KNEEL, smooth(0, 6, t));
            case DirectorEntity.KNEELING -> { Pose p = STAND.with(REEL, smooth(0, 3, t)).with(KNEEL, smooth(10, 20, t)); p.hx += .25F * smooth(50, 64, t); yield p; }
            case DirectorEntity.CALLING -> STAND.with(CALL_UP, smooth(0, 9, t)).with(CALL_DOWN, smooth(11, 14, t)).with(STAND, smooth(36, 48, t));
            default -> STAND;
        };
    }

    public DirectorRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false) {
            private final KneeLeg rightKnee = KneeLeg.right(), leftKnee = KneeLeg.left();
            private float rightFold, leftFold;

            @Override public void setupAnim(DirectorEntity d, float swing, float amount, float age, float yaw, float pitch) {
                float light = Math.min(amount, .55F);
                super.setupAnim(d, swing, light, age, yaw, pitch);
                Pose p = at(d, age - d.tickCount);
                boolean still = d.move() == null && d.state() == DirectorEntity.STANDING;
                // Walking, the staff is set down with every other step.
                float tap = still ? Mth.sin(swing * .6662F) * light : 0, breath = Mth.sin(age * .07F) * .025F;
                rightArm.xRot = p.rx + tap * .3F + breath; rightArm.yRot = p.ry; rightArm.zRot = p.rz;
                leftArm.xRot = p.lx + breath; leftArm.yRot = p.ly; leftArm.zRot = p.lz;
                body.xRot = p.bx; body.yRot = p.by * .5F;
                // The shoulders go round with the body, as they do when a player swings.
                rightArm.z = Mth.sin(body.yRot) * 5; rightArm.x = -Mth.cos(body.yRot) * 5;
                leftArm.z = -Mth.sin(body.yRot) * 5; leftArm.x = Mth.cos(body.yRot) * 5;
                head.xRot = still ? head.xRot : p.hx + head.xRot * .3F; head.zRot = p.hz;
                rightLeg.xRot = rightLeg.xRot * (1 - Math.abs(p.step)) + p.step * .55F; leftLeg.xRot = leftLeg.xRot * (1 - Math.abs(p.step)) - p.step * .55F;
                rightFold = KNEE_RIGHT * p.kneel; leftFold = KNEE_LEFT * p.kneel;
                if (p.kneel > 0) {
                    rightLeg.xRot = Mth.lerp(p.kneel, rightLeg.xRot, KNEE_FRONT); rightLeg.z = -p.kneel;
                    leftLeg.xRot = Mth.lerp(p.kneel, leftLeg.xRot, KNEE_BACK); leftLeg.z = .5F * p.kneel;
                }
                rightSleeve.copyFrom(rightArm); leftSleeve.copyFrom(leftArm); jacket.copyFrom(body); hat.copyFrom(head);
                rightPants.copyFrom(rightLeg); leftPants.copyFrom(leftLeg);
            }

            @Override public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
                boolean right = rightFold > .01F, left = leftFold > .01F;
                rightLeg.visible = rightPants.visible = !right;
                leftLeg.visible = leftPants.visible = !left;
                super.renderToBuffer(pose, buffer, light, overlay, color);
                rightLeg.visible = rightPants.visible = leftLeg.visible = leftPants.visible = true;
                if (right) rightKnee.render(rightLeg, rightPants, rightFold, pose, buffer, light, overlay, color);
                if (left) leftKnee.render(leftLeg, leftPants, leftFold, pose, buffer, light, overlay, color);
            }
        }, .5F);
        addLayer(new Staff(this, context.getItemInHandRenderer()));
    }

    /** The Noon Glass in his right hand, turned at the wrist to the angle his pose asks for. */
    private static final class Staff extends RenderLayer<DirectorEntity, PlayerModel<DirectorEntity>> {
        private final ItemInHandRenderer items;
        Staff(RenderLayerParent<DirectorEntity, PlayerModel<DirectorEntity>> parent, ItemInHandRenderer items) { super(parent); this.items = items; }

        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, DirectorEntity d, float swing, float amount, float partial, float age, float yaw, float pitch) {
            var stack = d.getMainHandItem();
            if (stack.isEmpty()) return;
            Pose p = at(d, partial);
            pose.pushPose();
            getParentModel().translateToHand(HumanoidArm.RIGHT, pose);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(1 / 16F, .125F, -.625F);
            // The staff stands at the arm's lift, plus the item's own turn, plus this: arm down is 0, straight ahead 90.
            float lift = (float) Math.toDegrees(-p.rx) - (float) Math.toDegrees(p.bx) * .5F;
            pose.mulPose(Axis.XP.rotationDegrees(p.staff - lift - TURN));
            pose.scale(LONG, LONG, LONG);
            items.renderItem(d, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light);
            pose.mulPose(Axis.XP.rotationDegrees(TURN));
            Vector3f at = pose.last().pose().transformPosition(new Vector3f(0, GLASS / 16 * ITEM, 0));
            Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            d.see(new Vec3(at.x + camera.x, at.y + camera.y, at.z + camera.z));
            pose.popPose();
        }
    }

    @Override protected void scale(DirectorEntity d, PoseStack pose, float partial) { pose.scale(.96F, .96F, .96F); }

    @Override public void render(DirectorEntity d, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float kneel = at(d, partial).kneel;
        pose.pushPose();
        pose.translate(0, -KNEE_DROP / 16F * kneel, 0);
        super.render(d, yaw, partial, pose, buffers, light);
        pose.popPose();
    }

    @Override public ResourceLocation getTextureLocation(DirectorEntity d) { return SKIN; }
    @Override protected boolean shouldShowName(DirectorEntity d) { return false; }
}
