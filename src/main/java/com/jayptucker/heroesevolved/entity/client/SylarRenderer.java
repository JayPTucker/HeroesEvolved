package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.BodyMotion;
import com.jayptucker.heroesevolved.story.actor.ActorMotion;
import com.jayptucker.heroesevolved.story.actor.SwordMotion;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.endgame.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Human silhouette, dark coat, watchmaker's hands. How he holds himself says what is coming: one hand out to draw on a
 * case, both hands to shape something wide, arms raised for a big move, crouched to strike low, one hand up holding
 * someone in the air, reeling from a broken concentration, and kneeling when he is spent, down or dying.
 */
public final class SylarRenderer extends HumanoidMobRenderer<SylarEntity, PlayerModel<SylarEntity>> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/sylar.png");

    public SylarRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false) {
            /** His legs cut at the knee, for a kneel (KneeLeg); how far each shin folds back in the frame being drawn. */
            private final KneeLeg rightKnee = KneeLeg.right(), leftKnee = KneeLeg.left();
            private float rightFold, leftFold;

            @Override public void setupAnim(SylarEntity entity, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
                super.setupAnim(entity, limbSwing, limbAmount, age, yaw, pitch);
                if (sword != null) { fight(sword); return; }
                float kneel = kneel(entity, age);
                // On one knee: the right thigh out in front with its shin straight down to the foot, the left knee on the
                // ground with its shin flat behind (the renderer drops the whole body to put it there).
                rightFold = KNEE_RIGHT * kneel;
                leftFold = KNEE_LEFT * kneel;
                switch (entity.castPose()) {
                    case RUPTURE -> {
                        float t=EndClientState.age(age-(int)age),open=Mth.clamp(t/EndGeometry.RUPTURE_TICK,0,1);
                        body.xRot=-.12F-.13F*open;head.xRot=-.45F-.35F*open;
                        rightArm.xRot=-.5F;leftArm.xRot=-.5F;rightArm.zRot=.45F+open*.5F;leftArm.zRot=-.45F-open*.5F;
                        rightLeg.zRot=.08F;leftLeg.zRot=-.08F;
                    }
                    case ONE_HAND -> { rightArm.xRot = -1.5F; rightArm.yRot = -.1F; }
                    case TWO_HANDS -> { rightArm.xRot = -1.45F; leftArm.xRot = -1.45F; rightArm.yRot = -.25F; leftArm.yRot = .25F; }
                    case RAISED -> { rightArm.xRot = -2.9F; leftArm.xRot = -2.9F; rightArm.zRot = .25F; leftArm.zRot = -.25F; }
                    case CROUCH -> { rightArm.xRot = -.4F; leftArm.xRot = -.4F; rightArm.zRot = .6F; leftArm.zRot = -.6F; body.xRot = .45F; head.y = 3; }
                    // Holding someone up in the air: one arm high, fingers spread; the other hand at his temple, studying.
                    case HOLD -> {
                        rightArm.xRot = -2.5F; rightArm.yRot = -.2F; rightArm.zRot = .1F;
                        leftArm.xRot = -2.1F; leftArm.yRot = .9F; leftArm.zRot = -.3F;
                        head.xRot = -.45F;
                    }
                    // A broken concentration: he reels back, a hand at his eye.
                    case STAGGER -> {
                        float sway = Mth.sin(age * .45F) * .12F;
                        leftArm.xRot = -2.2F; leftArm.yRot = .55F; rightArm.xRot = -.9F; rightArm.yRot = -.75F;
                        body.xRot = -.18F + sway * .5F; head.xRot = -.35F; head.zRot = sway;
                    }
                    // His death (endgame/LastCut, on LastCutGeometry's beats): run through from the front, he folds over
                    // the blade with a gasp, arms flung out and back (clear of the blade, for the lens); then looks down at it.
                    case IMPALED -> {
                        float t=cut(age),jolt=Mth.clamp((t-LastCutGeometry.THRUST)/3F,0,1),look=Mth.clamp((t-LastCutGeometry.LOOK_DOWN)/6F,0,1);
                        float shake=Mth.sin(age*2.3F)*.03F*(1-look);
                        body.xRot=.22F*jolt;head.xRot=Mth.lerp(look,-.35F*jolt,.55F)+shake;
                        rightArm.xRot=FLUNG*jolt+shake;leftArm.xRot=(FLUNG-.15F)*jolt-shake;rightArm.zRot=FLUNG_OUT*jolt;leftArm.zRot=-(FLUNG_OUT-.15F)*jolt;
                    }
                    // One hand closed on the blade from below, the arm across under it before his chest: straight ahead, his claws
                    // would reach past the guard and hide the hands on it. It is the arm away from the lens; the near one
                    // stays out, claws spread, so the film sees the steel heat. He looks up at whoever holds it as it does.
                    case GRAB -> {
                        float t=cut(age),close=Mth.clamp((t-LastCutGeometry.GRAB)/5F,0,1),up=Mth.clamp((t-LastCutGeometry.HEAT-8)/10F,0,1);
                        float shake=Mth.sin(age*2.9F)*.04F*Mth.clamp((t-LastCutGeometry.HEAT)/40F,0,1);
                        body.xRot=.18F;head.xRot=Mth.lerp(up,.55F,-.05F);
                        close=close*close*(3-2*close);
                        boolean right=!LastCutClient.seenFromHisRight();
                        var far=right?rightArm:leftArm;var near=right?leftArm:rightArm;
                        float side=right?1:-1,farFrom=right?0:.15F,nearFrom=.15F-farFrom;
                        far.xRot=Mth.lerp(close,FLUNG-farFrom,-.72F)+shake;far.yRot=-.97F*side*close;far.zRot=(FLUNG_OUT-farFrom)*side*(1-close);
                        near.xRot=Mth.lerp(close,FLUNG-nearFrom,.1F)-shake*2;near.yRot=0;near.zRot=-Mth.lerp(close,FLUNG_OUT-nearFrom,.55F)*side;
                    }
                    // Rocked back by the burst, his hands open and smoking; the cracks run through him and he goes down.
                    case CRACKING -> {
                        float t=cut(age),rock=Mth.clamp((10-LastCutGeometry.burst(t))/10F,0,1),crack=LastCutGeometry.cracked(t);
                        float sink=Mth.clamp((t-LastCutGeometry.CRACKED+4)/(LastCutGeometry.KNELT-LastCutGeometry.CRACKED+4F),0,1);
                        float shake=Mth.sin(age*3.3F)*.05F*crack*(1-sink);
                        body.xRot=-.22F*rock+.2F*sink;head.xRot=Mth.lerp(crack,-.4F*rock+.35F,-.45F)*(1-sink)+.3F*sink+shake;
                        rightArm.xRot=Mth.lerp(sink,-.9F+.4F*rock,-.75F)+shake;leftArm.xRot=Mth.lerp(sink,-.9F+.4F*rock,.3F)-shake;
                        rightArm.yRot=-.35F*(1-sink);leftArm.yRot=.35F*(1-sink);rightArm.zRot=.35F+(.15F-.35F)*sink;leftArm.zRot=-.35F+(-.2F+.35F)*sink;
                        rightLeg.xRot=KNEE_FRONT*sink;rightLeg.z=-1*sink;leftLeg.xRot=KNEE_BACK*sink;leftLeg.z=.5F*sink;
                    }
                    // Spent, down or dying: on one knee (the right foot planted, the left knee and shin on the ground),
                    // a forearm across the raised knee, the other hand hanging.
                    case KNEEL -> {
                        // His head hangs, but for Peter and Claire: he lifts his face to them (endgame/Reckoning).
                        body.xRot = .2F; head.xRot = Mth.lerp(LastCutClient.faceUp(age - (int) age), .3F, -.38F);
                        rightArm.xRot = -.75F; rightArm.zRot = .15F; leftArm.xRot = .3F; leftArm.zRot = -.2F;
                        rightLeg.xRot = KNEE_FRONT; rightLeg.z = -1;
                        leftLeg.xRot = KNEE_BACK; leftLeg.z = .5F;
                    }
                    default -> { return; }
                }
                rightSleeve.copyFrom(rightArm); leftSleeve.copyFrom(leftArm); jacket.copyFrom(body); hat.copyFrom(head);
                rightPants.copyFrom(rightLeg); leftPants.copyFrom(leftLeg);
            }

            /** In the frozen city: the whole body from {@link SwordMotion}'s frame, bent on the shared rig as the actors' are. */
            private void fight(float[] f) {
                limb(rightArm, f, ActorMotion.RIGHT_ARM, f[ActorMotion.ARMS]);
                limb(leftArm, f, ActorMotion.LEFT_ARM, f[ActorMotion.ARMS]);
                limb(rightLeg, f, ActorMotion.RIGHT_LEG, f[ActorMotion.LEGS]);
                limb(leftLeg, f, ActorMotion.LEFT_LEG, f[ActorMotion.LEGS]);
                head.xRot += f[ActorMotion.HEAD];
                head.yRot += f[ActorMotion.HEAD + 1];
                BodyMotion.bend(this, ActorMotion.body(f));
                rightFold = f[ActorMotion.KNEES];
                leftFold = f[ActorMotion.KNEES + 1];
            }

            private void limb(net.minecraft.client.model.geom.ModelPart part, float[] f, int at, float weight) {
                part.xRot = Mth.lerp(weight, part.xRot, f[at]);
                part.yRot = Mth.lerp(weight, part.yRot, f[at + 1]);
                part.zRot = Mth.lerp(weight, part.zRot, f[at + 2]);
            }

            /** A folded leg is drawn as thigh and shin in place of the straight one (and its trouser layer with it). */
            @Override public void renderToBuffer(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, int light, int overlay, int color) {
                boolean right = rightFold > .01F, left = leftFold > .01F;
                rightLeg.visible = rightPants.visible = !right;
                leftLeg.visible = leftPants.visible = !left;
                // A second of him made again (endgame/Inheritance's echo) is him, seen through.
                if (echo) color = net.minecraft.util.FastColor.ARGB32.multiply(color, (int) (Dragonskin.ECHO * 255) << 24 | Dragonskin.ECHO_TINT);
                super.renderToBuffer(pose, buffer, light, overlay, color);
                rightLeg.visible = rightPants.visible = leftLeg.visible = leftPants.visible = true;
                if (right) rightKnee.render(rightLeg, rightPants, rightFold, pose, buffer, light, overlay, color);
                if (left) leftKnee.render(leftLeg, leftPants, leftFold, pose, buffer, light, overlay, color);
            }
        }, .45F);
        addLayer(new Dragonskin(this));
        addLayer(new RenderLayer<SylarEntity,PlayerModel<SylarEntity>>(this){
            @Override public void render(PoseStack poses,MultiBufferSource buffers,int light,SylarEntity entity,float swing,float amount,float partial,float age,float yaw,float pitch){
                if(!entity.inheritance()||EndClientState.view().stage()!=EndBattle.VICTORY)return;
                float t=EndClientState.age(partial),cut=LastCutClient.beats(t+LastCutClient.before());
                // His death (2.0 part one): the light breaks through him as the burst cracks him (LastCutGeometry.CRACK),
                // runs all through him by the time he kneels, leaks through his last words (his face still his own for them), and
                // hole pulls him in, until it swallows him.
                if(cut<LastCutGeometry.CRACK||t>=EndGeometry.SWALLOWED)return;
                int frame=t<0?Math.min(1,(int)(LastCutGeometry.cracked(cut)*2)):1+EndGeometry.splits(t);
                getParentModel().renderToBuffer(poses,buffers.getBuffer(RenderType.eyes(rupture(frame))),15728880,OverlayTexture.NO_OVERLAY,-1);
                float glow=t<0?0:glow(t,com.jayptucker.heroesevolved.client.VisualComfort.reduceFlashing());
                if(glow<=.01F)return;
                // Violet, and white with the last of it.
                float white=Mth.clamp((t-EndGeometry.IMPLODES)/(EndGeometry.HOLE_OPEN-EndGeometry.IMPLODES),0,1);
                getParentModel().renderToBuffer(poses,buffers.getBuffer(RenderType.eyes(LIGHT)),15728880,OverlayTexture.NO_OVERLAY,
                        net.minecraft.util.FastColor.ARGB32.colorFromFloat(1,glow*Mth.lerp(white,.62F,1),glow*Mth.lerp(white,.3F,.94F),glow));
            }
        });
    }

    private static final ResourceLocation LIGHT=ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID,"textures/entity/sylar_rupture_light.png");
    /** How far he has split (tools/generate-rupture.py): 0 and 1 as he cracks, and one more for every one of {@link EndGeometry#SPLITS}. */
    private static ResourceLocation rupture(int frame){
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID,"textures/entity/sylar_rupture_"+frame+".png");
    }

    /**
     * How much of the light in him shows through all of him, 0 to 1: more of it from the first split on, coming and going with his breath, over him in
     * one go at every split (less of a flash with reduced flashing), and nothing but it as he goes into the middle of himself.
     */
    private static float glow(float a,boolean comfort){
        float in=Mth.clamp((a-EndGeometry.IMPLODES+2)/14F,0,1),up=Mth.clamp((a-GripGeometry.RISE_FROM)/90F,0,1);
        float base=(.05F+.012F*EndGeometry.splits(a)+.13F*up)*(1+.4F*Mth.sin(a*.19F)),since=EndGeometry.sinceSplit(a);
        if(a<EndGeometry.SPLITS[0])base*=.5F;
        float flash=since<0||since>12?0:(comfort?.18F:.42F)*(1-since/12)*(1-since/12);
        return Math.max(Math.min(1,base+flash),in*in);
    }

    /**
     * How far down onto one knee he is, 0 to 1: all the way in KNEEL, sinking as the cracks take him in CRACKING
     * (LastCutGeometry's beats). Its thighs are set in the poses below; this folds the shins and drops the body.
     */
    private static float kneel(SylarEntity entity, float age) {
        return switch (entity.castPose()) {
            case KNEEL -> 1;
            case CRACKING -> Mth.clamp((cut(age) - LastCutGeometry.CRACKED + 4) / (LastCutGeometry.KNELT - LastCutGeometry.CRACKED + 4F), 0, 1);
            default -> 0;
        };
    }

    /**
     * A full kneel, worked out on the 6-pixel thigh and shin with the ground 24 pixels under the hips' pivot: the front
     * (right) thigh reaches forward almost level ({@code KNEE_FRONT}) and its shin folds straight down under it to the
     * foot; the back (left) thigh hangs nearly straight ({@code KNEE_BACK}) and its shin folds flat behind. The whole
     * body drops {@code KNEE_DROP} pixels to put that knee, and that foot, on the ground. The story actors' sum
     * (docs/agents/story-and-scenes.md, "Actors have knees"): the back knee nearly straight down puts the hips 6 cos b + 2
     * = 8 pixels up, so the front thigh is acos((8 - 6) / 6) forward and the drop the rest of 12.
     */
    /** Run through: how far back and how far out his arms are flung, until he brings them in on the blade. */
    private static final float FLUNG = .4F, FLUNG_OUT = 1.05F;
    private static final float KNEE_FRONT = -1.23F, KNEE_BACK = -.1F, KNEE_RIGHT = 1.23F, KNEE_LEFT = 1.65F, KNEE_DROP = 4;

    /** The frame of his sword fighting being drawn (story/actor/SwordMotion), or null: worked out in {@link #render}, read by the model. */
    private static float[] sword;
    /** Whether that frame is his death's instead (story/actor/RuptureMotion): nothing of a swing's own turns. */
    private static boolean dying;

    /** Whether he is splitting himself (endgame/InheritanceCopies), and in another of the places than the one being drawn. */
    private static boolean away;
    /**
     * Read off the clocks on the ground, which all of the places share: each body's own swing begins when its own packet
     * comes, a tick apart from the next one's, and there would be two of him for that tick, or none.
     */
    private static boolean elsewhere(SylarEntity entity, float partial) {
        if (entity.places() == 0) return false;
        for (var clock : com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.running(com.jayptucker.heroesevolved.styles.Piece.INHERIT_COPY))
            if ((clock.seed() & 255) == entity.place() << 4) return !InheritanceGeometry.there(clock.age(partial), entity.place(), entity.places());
        return !InheritanceGeometry.there(entity.swingAge(partial), entity.place(), entity.places());
    }

    /** Whether what is being drawn is a second of him made again, not him. */
    private static boolean echo;

    /** His wings and the Dragon behind him are far bigger than he is: he is drawn whenever they might be seen. */
    @Override public boolean shouldRender(SylarEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return entity.inheritance() && EndClientState.view().stage() == EndBattle.SYLAR || super.shouldRender(entity, frustum, x, y, z);
    }
    /** (Nor does he leave his shadow behind in a place he is not in: it is drawn right after {@link #render}.) */
    @Override protected float getShadowRadius(SylarEntity entity) { return away ? 0 : super.getShadowRadius(entity); }
    @Override protected RenderType getRenderType(SylarEntity entity, boolean visible, boolean translucent, boolean glowing) {
        return visible && entity.again() ? RenderType.entityTranslucent(SKIN) : super.getRenderType(entity, visible, translucent, glowing);
    }

    /** A spin turns all of him, not just his waist; a dive lays him out along it, about his hips. */
    @Override protected void setupRotations(SylarEntity entity, PoseStack pose, float bob, float bodyYaw, float partial, float scale) {
        super.setupRotations(entity, pose, bob, bodyYaw, partial, scale);
        if (sword == null || dying) return;
        float round = SwordMotion.spin(SwordMotion.swing(entity.swing()), SwordMotion.windup(entity.swing()), entity.swingAge(partial));
        if (round != 0) pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(round));
        float lies = SwordMotion.pitch(SwordMotion.swing(entity.swing()), SwordMotion.windup(entity.swing()), entity.swingAge(partial));
        if (lies != 0) {
            pose.translate(0, .8, 0);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-lies));
            pose.translate(0, -.8, 0);
        }
    }

    /** Kneeling, the whole body drops so the knee is on the ground and the front foot flat (the model hangs from the hips). */
    @Override public void render(SylarEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean end = entity.inheritance() && (entity.again() || EndClientState.view().stage() == EndBattle.SYLAR);
        echo = end && entity.again();
        if (end && !echo && !entity.copy()) {
            InheritanceView duel = EndClientState.view().duel();
            if (GhostDragon.here(duel)) GhostDragon.draw(entity, duel, partial, pose, buffers); else GhostDragon.gone();
        }
        away = elsewhere(entity, partial);
        if (away) return;
        // (Gone into the middle of himself: he is the hole now, however long the server still has a body in it. He stood there whole again for it.)
        if (entity.inheritance() && EndClientState.view().stage() >= EndBattle.VICTORY && EndClientState.age(partial) >= EndGeometry.HOLE_OPEN) return;
        // (Before the fight he has only one thing of these to do: taking the charge out of their suits, endgame/FreeEnergy.)
        boolean reveal = entity.inheritance() && EndClientState.view().stage() == EndBattle.CHANGE;
        // (And anywhere, getting out of a trap: story/sylar/Unbound. With nothing of ours to play it answers null.)
        sword = entity.frozenCity() || end || reveal || !entity.inheritance() ? SwordMotion.blend(entity.lastSwing(), entity.lastSwingAge(partial), entity.swing(), entity.swingAge(partial)) : null;
        float[] death = sword == null ? death(entity, partial) : null;
        dying = death != null;
        if (dying) sword = death;
        // Into the middle of himself.
        float size = dying ? com.jayptucker.heroesevolved.endgame.GripGeometry.size(EndClientState.age(partial)) : 1;
        if (size < 1) {
            pose.pushPose();
            pose.translate(0, 1.1, 0);
            pose.scale(size, size, size);
            pose.translate(0, -1.1, 0);
        }
        float kneel = sword != null ? sword[ActorMotion.DROP] * 16 / KNEE_DROP : kneel(entity, entity.tickCount + partial);
        pose.pushPose();
        if (kneel > 0) pose.translate(0, -KNEE_DROP / 16F * kneel * entity.getScale(), 0);
        super.render(entity, yaw, partial, pose, buffers, light);
        pose.popPose();
        if (size < 1) pose.popPose();
    }

    /** His body through what Peter and Claire bring him and on up into his hole, on the film's clocks; null for one of the poses here. */
    private static float[] death(SylarEntity entity, float partial) {
        if (!entity.inheritance() || EndClientState.view().stage() != EndBattle.VICTORY) return null;
        var film = LastCutClient.cut();
        float a = EndClientState.age(partial), t = a + LastCutClient.before();
        if (film == null) return null;
        // How it would have ended first, and how it goes the second time (endgame/UndoneGeometry).
        float[] undone = com.jayptucker.heroesevolved.client.hole.UndoneFilm.sylar(partial);
        if (undone != null) return undone;
        return com.jayptucker.heroesevolved.story.actor.RuptureMotion.frame(film.company().cast(), LastCutClient.beats(t), a, t - film.over(), LastCutClient.faceUp(partial), film.parting() > 0 ? t - film.parts() : 0);
    }

    /** Ticks since his last hit landed on the last cut's own clock, from the victory's, {@code age}'s fraction its partial tick. */
    private static float cut(float age) {
        return LastCutClient.beats(EndClientState.age(age - (int) age) + LastCutClient.before());
    }

    @Override public ResourceLocation getTextureLocation(SylarEntity entity) { return SKIN; }
    @Override protected boolean shouldShowName(SylarEntity entity) { return false; }
}
