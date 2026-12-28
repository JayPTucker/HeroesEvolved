package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.BodyMotion;
import com.jayptucker.heroesevolved.client.effects.intro.ButterflyFilm;
import com.jayptucker.heroesevolved.client.effects.intro.IntroScene;
import com.jayptucker.heroesevolved.story.actor.ActorMotion;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.wither.WitherGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Map;

/**
 * Noah, Claire, Peter, Ted, Sylar and the Last Day's neighbours. One player-shaped model, a skin per role, and a pose per
 * beat of a scene, moved on the shared rig ({@link ActorMotion}): Claire's hands held out to her father, Ted on his knees
 * with his arms out and shaking, Peter's wind-up and blow, Sylar's grip and hurl, Guynorman pinned under the stone. Ted burns from the inside (an emissive layer), and in the Time vision Peter and Ted are not
 * drawn while the explosion stands where they were: they come back as time runs back past the flash.
 */
public final class StoryActorRenderer extends HumanoidMobRenderer<StoryActorEntity, PlayerModel<StoryActorEntity>> {
    private static final ResourceLocation[] SKINS = new ResourceLocation[Role.values().length];
    private static final ResourceLocation TED_GLOW = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/ted_sprague_glow.png"), ASLEEP = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/claire_asleep.png");

    static {
        for (Role role : Role.values())
            SKINS[role.ordinal()] = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + switch (role) {
                case NOAH -> "noah_bennet";
                case CLAIRE -> "claire_bennet";
                case PETER -> "peter_petrelli";
                case TED -> "ted_sprague";
                case SYLAR -> "sylar";
                case TRAVELER -> "peter_petrelli";   // never used: a traveler wears its player's own skin
                case GUYNORMAN -> "guynorman";
                case THERESA -> "theresa";
                case PETER_WORN -> "peter_worn";
                case CLAIRE_REFUGE -> "claire_refuge";
                case CLAIRE_FALLEN -> "claire_fallen";
                case CLAIRE_MENDED -> "claire_mended";
                case PETER_BANDAGED -> "peter_bandaged";
                case PETER_MENDING -> "mending_clothes";
                case LILY -> "lily";
                case LILY_BARE -> "lily_bare";
                case PETER_OLD -> "peter_old";
                case HUGH -> "civilian/civilian_06";
                case NELL -> "civilian/civilian_" + com.jayptucker.heroesevolved.story.actor.CivilianEntity.NELL;
            } + ".png");
    }

    /** The two arm widths: most actors' model, and the slim one Claire and some doubles are drawn on. */
    private final PlayerModel<StoryActorEntity> wide, slim;

    public StoryActorRenderer(EntityRendererProvider.Context context) {
        super(context, null, .5F);
        model = wide = posedModel(context, false);
        slim = posedModel(context, true);
        // Dust and blood on the Last Day's neighbours once the wave has gone over them.
        addLayer(com.jayptucker.heroesevolved.render.LastDayGrimeLayer.actors(this));
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, StoryActorEntity actor, float limbSwing,
                                         float limbAmount, float partial, float age, float yaw, float pitch) {
                if (actor.role() != Role.TED || actor.isInvisible()) return;
                // He burns from the inside, brightest when he is about to go.
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(TED_GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY);
            }
        });
        // Peter and Claire as the black hole tears their powers out of them (endgame/Reckoning), as a player's body lights.
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, StoryActorEntity actor, float limbSwing,
                                         float limbAmount, float partial, float age, float yaw, float pitch) {
                com.jayptucker.heroesevolved.render.TornPowerLayer.light(getParentModel(), pose, buffers, actor, partial, age);
            }
        });
        // Hugh's cap, wherever it is on him.
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, StoryActorEntity actor, float limbSwing,
                                         float limbAmount, float partial, float age, float yaw, float pitch) {
                if (actor.role() != Role.HUGH || actor.cap == StoryActorEntity.Cap.OFF || actor.isInvisible()) return;
                pose.pushPose();
                if (actor.cap == StoryActorEntity.Cap.ON) { getParentModel().head.translateAndRotate(pose); HughsCap.worn(pose, buffers, light); }
                else { getParentModel().rightArm.translateAndRotate(pose); HughsCap.held(pose, buffers, light); }
                pose.popPose();
            }
        });
        // Where the right hand and the belly were drawn, for a scene that has to fit something to them.
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, StoryActorEntity actor, float limbSwing,
                                         float limbAmount, float partial, float age, float yaw, float pitch) {
                if (feet == null) return;
                Matrix4f back = new Matrix4f(feet).invert();
                pose.pushPose();
                getParentModel().translateToHand(net.minecraft.world.entity.HumanoidArm.RIGHT, pose);
                Vector3f hand = new Matrix4f(back).mul(pose.last().pose()).transformPosition(new Vector3f(-.0625F, .6F, 0));
                pose.popPose();
                pose.pushPose();
                getParentModel().body.translateAndRotate(pose);
                Vector3f belly = new Matrix4f(back).mul(pose.last().pose()).transformPosition(new Vector3f(0, .5F, 0));
                pose.popPose();
                ANCHORS.put(actor, new net.minecraft.world.phys.Vec3[] {
                        new net.minecraft.world.phys.Vec3(hand.x, hand.y, hand.z), new net.minecraft.world.phys.Vec3(belly.x, belly.y, belly.z)});
            }
        });
    }

    /** The pose at an actor's feet as {@link #render} began (the dispatcher's move to it), so a layer can measure from them. */
    private Matrix4f feet;
    /** Each actor's right palm and the middle of its belly in the frame last drawn: from its feet, in blocks, world axes. */
    private static final Map<StoryActorEntity, net.minecraft.world.phys.Vec3[]> ANCHORS = new java.util.WeakHashMap<>();

    /**
     * Where {@code actor}'s right palm was in the frame last drawn, from its feet (null if it hasn't been drawn): a scene
     * that puts something in its hand (the Last Day's sword, drawn along the line it has to take) reads it here.
     */
    public static net.minecraft.world.phys.Vec3 palm(StoryActorEntity actor) {
        var at = ANCHORS.get(actor);
        return at == null ? null : at[0];
    }

    /** Where the middle of {@code actor}'s belly was in the frame last drawn, from its feet (null if it hasn't been drawn). */
    public static net.minecraft.world.phys.Vec3 belly(StoryActorEntity actor) {
        var at = ANCHORS.get(actor);
        return at == null ? null : at[1];
    }

    /**
     * A player model, wide- or slim-armed, that takes the actors' poses: the whole body on the shared rig
     * ({@link ActorMotion}), blended in from the pose before.
     */
    private PlayerModel<StoryActorEntity> posedModel(EntityRendererProvider.Context context, boolean slimArms) {
        return new PlayerModel<>(context.bakeLayer(slimArms ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slimArms) {
            /** Each leg cut at the knee, for a frame that folds it; how far each folds in the frame being drawn. */
            private final KneeLeg rightKnee = KneeLeg.right(), leftKnee = KneeLeg.left();
            private float rightFold, leftFold;

            @Override public void setupAnim(StoryActorEntity entity, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
                super.setupAnim(entity, limbSwing, limbAmount, age, yaw, pitch);
                rightFold = leftFold = 0;
                // (A child's head is big for the rest of her: as she was drawn at the window, entity/client/TrainRiders.)
                float big = entity.role() == Role.NELL ? 1.18F : 1;
                head.xScale = head.yScale = head.zScale = hat.xScale = hat.yScale = hat.zScale = big;
                // Out of a hole in the sky, as the players fell (client/effects/setpiece/SkyRiftArt).
                var falls = com.jayptucker.heroesevolved.client.effects.setpiece.SkyRiftArt.stance(entity);
                if (falls != null) { com.jayptucker.heroesevolved.render.FreefallPoseRenderer.limbs(this, falls); jacket.copyFrom(body); return; }
                float[] f = frame;
                if (f == null) return;
                float arms = f[ActorMotion.ARMS], legs = f[ActorMotion.LEGS];
                float lookX = head.xRot, lookY = head.yRot;
                limb(rightArm, f, ActorMotion.RIGHT_ARM, arms, f[ActorMotion.AIM_RIGHT] * lookX, f[ActorMotion.AIM_RIGHT] * lookY);
                limb(leftArm, f, ActorMotion.LEFT_ARM, arms, f[ActorMotion.AIM_LEFT] * lookX, f[ActorMotion.AIM_LEFT] * lookY);
                limb(rightLeg, f, ActorMotion.RIGHT_LEG, legs, 0, 0);
                limb(leftLeg, f, ActorMotion.LEFT_LEG, legs, 0, 0);
                // Stretched along the pull, the whole body already has the look's tilt: added to the nod as well, it turned
                // Claire's face to the ground instead of back to Peter.
                head.xRot = f[ActorMotion.HEAD] + lookX * (1 - stretched(entity, age - entity.tickCount));
                head.yRot += f[ActorMotion.HEAD + 1];
                rightSleeve.copyFrom(rightArm); leftSleeve.copyFrom(leftArm); jacket.copyFrom(body); hat.copyFrom(head);
                rightPants.copyFrom(rightLeg); leftPants.copyFrom(leftLeg);
                // The waist, hips and feet on the rig: the same bend a player's gestures get.
                BodyMotion.bend(this, ActorMotion.body(f));
                rightFold = f[ActorMotion.KNEES] * legs;
                leftFold = f[ActorMotion.KNEES + 1] * legs;
            }

            /** A folded leg is drawn as thigh and shin in place of the straight one (and its trouser layer with it). */
            @Override public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
                // Fading in and out of the world: what they wear and hold first, then the skin (Likeness' order), all see-through.
                if (ghost != null) {
                    com.jayptucker.heroesevolved.client.effects.Likeness.draw(this, slimArms, ghost.gear(), pose, ghost.buffers(), light, ghost.alpha(), ghost.tint());
                    buffer = ghost.faded().getBuffer(ghost.skin());
                }
                boolean right = rightFold > .01F, left = leftFold > .01F;
                rightLeg.visible = rightPants.visible = !right;
                leftLeg.visible = leftPants.visible = !left;
                super.renderToBuffer(pose, buffer, light, overlay, color);
                rightLeg.visible = rightPants.visible = leftLeg.visible = leftPants.visible = true;
                if (right) rightKnee.render(rightLeg, rightPants, rightFold, pose, buffer, light, overlay, color);
                if (left) leftKnee.render(leftLeg, leftPants, leftFold, pose, buffer, light, overlay, color);
            }

            /** A limb {@code weight} of the way from vanilla's own angles to the frame's, plus the look for an aimed arm. */
            private void limb(net.minecraft.client.model.geom.ModelPart part, float[] f, int at, float weight, float lookX, float lookY) {
                if (weight <= 0) return;
                part.xRot = Mth.lerp(weight, part.xRot, f[at] + lookX);
                part.yRot = Mth.lerp(weight, part.yRot, f[at + 1] + lookY);
                part.zRot = Mth.lerp(weight, part.zRot, f[at + 2]);
            }
        };
    }

    /** The frame of motion for the actor being drawn, worked out in {@link #render} and read by the model's pose. */
    private float[] frame;

    @Override public void render(StoryActorEntity actor, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Role role = actor.role();
        // Claire's, Lily's and Theresa's skins are drawn for slim arms, and a double of a player has that player's; everyone else is wide.
        model = role == Role.CLAIRE || role == Role.CLAIRE_REFUGE || role == Role.CLAIRE_FALLEN || role == Role.CLAIRE_MENDED || role == Role.LILY || role == Role.LILY_BARE || role == Role.THERESA
                || role == Role.TRAVELER && skin(actor).model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? slim : wide;
        model.rightArm.visible = model.rightSleeve.visible = !actor.armHeld;
        // In the Time vision, nobody at ground zero is drawn while the explosion stands where they were.
        if (role != Role.NOAH && role != Role.CLAIRE && IntroScene.isVision() && !IntroScene.isStill() && TimeIntroService.isCity(actor.level())
                && IntroScene.t(partial) >= 0) return;
        frame = ActorMotion.blend(actor.previousPose, actor.previousAge, actor.shownPose, age(actor, partial));
        // In the ending that is undone the film has them (client/hole/UndoneFilm).
        float[] film = com.jayptucker.heroesevolved.client.hole.UndoneFilm.company(actor.getId(), partial);
        // (Time hangs as Guynorman clears his table, and his arms with it.)
        if (film == null) film = com.jayptucker.heroesevolved.client.reborn.SupperFilm.body(actor, partial);
        if (film != null) frame = film;
        feet = new Matrix4f(pose.last().pose());
        pose.pushPose();
        // Kneeling or sitting: the model hangs from the hips, so the whole body drops.
        if (frame != null && frame[ActorMotion.DROP] != 0) pose.translate(0, -frame[ActorMotion.DROP] * actor.getScale(), 0);
        // Somebody between the lens and all of that light is only a shape in it (client/reborn/DoorFilm).
        float dark = com.jayptucker.heroesevolved.client.reborn.DoorFilm.shadow(actor, partial);
        if (dark > .01F) buffers = com.jayptucker.heroesevolved.client.effects.Likeness.faded(buffers, 1, net.minecraft.util.FastColor.ARGB32.lerp(dark, 0xFFFFFFFF, 0xFF140C06));
        if (ButterflyFilm.later(actor)) later(actor, yaw, partial, pose, buffers, light);
        else super.render(actor, yaw, partial, pose, buffers, light);
        pose.popPose();
        frame = null;
        feet = null;
    }

    /** In somebody's arms: drawn where those are, not where the server has them, which is a few ticks behind (at a run, a yard). */
    @Override public net.minecraft.world.phys.Vec3 getRenderOffset(StoryActorEntity actor, float partial) {
        Carried.Hold hold = Carried.in(actor, partial);
        return hold == null ? super.getRenderOffset(actor, partial) : hold.feet().subtract(actor.getPosition(partial)).scale(hold.k());
    }

    /** How far {@code actor} has gone over from upright to stretched out in the air along the pull, 0 to 1. */
    private static float stretched(StoryActorEntity actor, float partial) {
        if (actor.pose() != StoryActorEntity.Pose.HELD && actor.pose() != StoryActorEntity.Pose.LEAP) return 0;
        float over = Mth.clamp(age(actor, partial) / ActorMotion.OVER, 0, 1);
        return over * over * (3 - 2 * over);
    }

    /** How long {@code actor} has been in its pose, less what the slow motion of Sylar's death's film has held it back by. */
    private static float age(StoryActorEntity actor, float partial) {
        return com.jayptucker.heroesevolved.client.hole.LastCutClient.slowed(actor.poseAge(partial), partial);
    }

    /** One see-through drawing of a body: what it wears, how solid it is and its colour, and the buffers it goes to. */
    private record Ghost(com.jayptucker.heroesevolved.client.effects.Likeness.Gear gear, MultiBufferSource buffers, MultiBufferSource faded,
                         RenderType skin, float alpha, int tint) {}
    private Ghost ghost;

    /**
     * The player's later self (time/wayback/WayBackButterfly), as much of them as is here: their own skin, armour and what
     * they hold (a copy of a player is the player, {@code Likeness}). Solid while they are; as they go they come apart
     * into two pale copies that slide off to either side and shiver.
     */
    private void later(StoryActorEntity actor, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        actor.unnamed = true;
        float here = ButterflyFilm.presence(partial);
        if (here <= .01F) return;
        var player = actor.doubleOf().map(actor.level()::getPlayerByUUID).orElse(null);
        var gear = player == null ? null : com.jayptucker.heroesevolved.client.effects.Likeness.gear(player);
        // Their hands are empty: the sword in them would stand across the hands they look down at, and one is held out.
        if (gear != null) gear = new com.jayptucker.heroesevolved.client.effects.Likeness.Gear(gear.head(), gear.chest(), gear.legs(), gear.feet(),
                net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.item.ItemStack.EMPTY, gear.mainArm(), gear.wearer(), gear.conjured());
        float gone = 1 - here, age = actor.tickCount + partial;
        if (gone > .05F) {
            for (int side = -1; side <= 1; side += 2) {
                double slide = side * (.08 + .42 * gone) + .05 * Mth.sin(age * 2.3F + side);
                pose.pushPose();
                pose.translate(slide, .04 * Mth.sin(age * 1.7F * side), side * .1 * gone);
                faded(actor, yaw, partial, pose, buffers, light, gear, here * .34F, side < 0 ? 0xA98CFF : 0xCFC4FF);
                pose.popPose();
            }
        }
        faded(actor, yaw, partial, pose, buffers, light, gear, (float) Math.pow(here, .7), 0xFFFFFF);
    }

    private void faded(StoryActorEntity actor, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light,
                       com.jayptucker.heroesevolved.client.effects.Likeness.Gear gear, float alpha, int tint) {
        var faded = com.jayptucker.heroesevolved.client.effects.Likeness.faded(buffers, alpha, tint);
        ghost = new Ghost(gear, buffers, faded, model.renderType(getTextureLocation(actor)), alpha, tint);
        try {
            super.render(actor, yaw, partial, pose, faded, light);
        } finally {
            ghost = null;
        }
    }

    /** Someone half gone hardly darkens the ground. */
    /** Claire in the Wither's vault has her cage's light, so she can be seen in it (a shader pack left her a black shape between lit bars). */
    private static boolean caged(StoryActorEntity actor) { return actor.role() == Role.CLAIRE && actor.level().dimension() == WitherGeometry.DIMENSION; }
    @Override protected int getBlockLightLevel(StoryActorEntity actor, BlockPos at) {
        return caged(actor) ? Math.max(WitherGeometry.CLAIRE_LIGHT, super.getBlockLightLevel(actor, at)) : super.getBlockLightLevel(actor, at);
    }
    @Override protected int getSkyLightLevel(StoryActorEntity actor, BlockPos at) {
        return caged(actor) ? Math.max(WitherGeometry.CLAIRE_LIGHT, super.getSkyLightLevel(actor, at)) : super.getSkyLightLevel(actor, at);
    }

    @Override protected float getShadowRadius(StoryActorEntity actor) {
        if (Carried.in(actor, 1) != null) return 0;
        return super.getShadowRadius(actor) * (ButterflyFilm.later(actor) ? ButterflyFilm.presence(0) : 1);
    }

    /**
     * Player-sized, as a player is drawn (the player renderer's own 15/16): a mob's renderer draws the model two blocks
     * tall, and Claire's head came out through the lid of her pod.
     */
    @Override protected void scale(StoryActorEntity actor, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }

    /** In the air: lie along the line of flight (as an elytra flyer does), or spin end over end when thrown. */
    @Override protected void setupRotations(StoryActorEntity actor, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
        Carried.Hold hold = Carried.in(actor, partial);
        if (hold != null) {
            super.setupRotations(actor, pose, bob, Mth.rotLerp(hold.k(), yBodyRot, hold.yaw()), partial, scale);
            if (hold.wide() < 1) pose.scale(Math.max(.01F, hold.wide()), 1, Math.max(.01F, hold.wide()));
            pose.translate(0, Carried.HIPS, 0);
            pose.mulPose(com.mojang.math.Axis.XP.rotation(Carried.LAID_BACK * hold.k()));
            pose.translate(0, -Carried.HIPS, 0);
            return;
        }
        super.setupRotations(actor, pose, bob, yBodyRot, partial, scale);
        // Laid on the back (smashed into the road, lifted out of it); one lying in vanilla's sleeping pose already is.
        float laid = frame == null || actor.hasPose(net.minecraft.world.entity.Pose.SLEEPING) ? 0 : frame[ActorMotion.LAID];
        if (laid > 0) {
            pose.translate(0, 0.9 - 0.78 * laid, 0);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90 * laid));
            pose.translate(0, -0.9, 0);
            return;
        }
        switch (actor.pose()) {
            case FLY -> {
                pose.translate(0, 0.9, 0);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90 - actor.getViewXRot(partial)));
                pose.translate(0, -0.9, 0);
            }
            // Off their feet into it: over from upright to stretched along the pull, head at the end they are turned to.
            case HELD, LEAP -> {
                float over = stretched(actor, partial);
                pose.translate(0, 0.9, 0);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees((-90 - actor.getViewXRot(partial)) * over));
                pose.translate(0, -0.9, 0);
            }
            case TUMBLE -> {
                float spin = (actor.tickCount + partial) * 38;
                pose.translate(0, 0.9, 0);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(spin));
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(spin * 0.4F));
                pose.translate(0, -0.9, 0);
            }
            default -> { }
        }
    }

    @Override public ResourceLocation getTextureLocation(StoryActorEntity actor) {
        if (actor.role() == Role.TRAVELER) return skin(actor).texture();
        if (actor.role() == Role.CLAIRE_MENDED && actor.shownPose == StoryActorEntity.Pose.CURLED) return ASLEEP;
        return SKINS[actor.role().ordinal()];
    }

    /** A double's skin: its player's, as this client knows it (or that player's default skin). */
    private static net.minecraft.client.resources.PlayerSkin skin(StoryActorEntity actor) {
        java.util.UUID id = actor.doubleOf().orElse(actor.getUUID());
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(id);
        return info != null ? info.getSkin() : net.minecraft.client.resources.DefaultPlayerSkin.get(id);
    }

    /** Only a double shows a name over its head: the time traveler's own. */
    @Override protected boolean shouldShowName(StoryActorEntity actor) { return actor.role() == Role.TRAVELER && !actor.isInvisible() && !actor.unnamed; }
}
