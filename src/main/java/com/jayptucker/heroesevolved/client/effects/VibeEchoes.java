package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Read the Vibe's replayed blows, as ghosts of the real creatures: each {@code VIBE_ECHO} piece is one body (its type in
 * the seed, the living creature in the entity id if it is still about), drawn with its own model and skin, see-through
 * and cold blue, flickering. The attacker leans in and swings at its victim; the victim flinches back, flashing red. A
 * power used ({@code VibeSight.USE_SCALE} and up in the scale) is its user in that power's colour, throwing a hand out
 * along the way they aimed.
 * Stand-ins are created per type (a player's from their profile), never added to the level, and cached.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class VibeEchoes {
    private static final Map<EntityType<?>, LivingEntity> STANDS = new HashMap<>();
    /**
     * Stand-ins for one creature still about, keyed by its entity id, with its look copied in each frame (its synced
     * data: an MCA person's face, skin, clothes and hair, a sheep's coat, a villager's job). Null for one that can't be
     * copied: it is drawn from the stand-in for its type instead.
     */
    private static final Map<Integer, LivingEntity> COPIES = new HashMap<>();
    private static final Map<UUID, RemotePlayer> PLAYERS = new HashMap<>();
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();
    /**
     * How each echo's body looked when it was remembered ({@code EchoLookPayload}), by where the echo stands: a player's
     * profile and the armour and items they had then (Trello #287). Kept a minute, the longest a read plays.
     */
    private record Look(UUID profile, String name, java.util.List<net.minecraft.world.item.ItemStack> gear, long until) {}
    private static final Map<Vec3, Look> LOOKS = new HashMap<>();

    public static void look(com.jayptucker.heroesevolved.network.EchoLookPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || payload.gear().size() < 6) return;
        long now = mc.level.getGameTime();
        LOOKS.values().removeIf(l -> l.until < now);
        if (LOOKS.size() > 256) LOOKS.clear();
        LOOKS.put(payload.at(), new Look(payload.profile(), payload.name(), payload.gear(), now + 1200));
    }

    /** What {@code stand} wears and holds as the echo {@code a} remembers it, or null to read it off the living body. */
    private static Likeness.Gear remembered(SetPieceClient.Active a, LivingEntity stand) {
        Look look = LOOKS.get(a.origin());
        if (look == null) return null;
        var g = look.gear;
        return new Likeness.Gear(g.get(0), g.get(1), g.get(2), g.get(3), g.get(4), g.get(5),
                net.minecraft.world.entity.HumanoidArm.RIGHT, stand, null);
    }
    private static final UUID NOBODY = new UUID(0, 0);
    private static ClientLevel world;
    private static MultiBufferSource.BufferSource buffers;

    private VibeEchoes() {}

    private static LivingEntity stand(ClientLevel level, SetPieceClient.Active a) {
        if (world != level) {
            STANDS.clear();
            PLAYERS.clear();
            COPIES.clear();
            LOOKS.clear();
            world = level;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.byId(a.seed());
        if (type == null || BROKEN.contains(type)) return null;
        if (type == EntityType.PLAYER) {
            Entity live = a.entity() >= 0 ? level.getEntity(a.entity()) : null;
            Look look = LOOKS.get(a.origin());
            // Someone who has gone is still themselves: the profile was kept with the memory.
            GameProfile profile = live instanceof AbstractClientPlayer player ? player.getGameProfile()
                    : look != null && !look.profile.equals(com.jayptucker.heroesevolved.network.EchoLookPayload.NOBODY)
                    ? new GameProfile(look.profile, look.name) : new GameProfile(NOBODY, "");
            return PLAYERS.computeIfAbsent(profile.getId(), id -> new RemotePlayer(level, profile));
        }
        Entity live = a.entity() >= 0 ? level.getEntity(a.entity()) : null;
        // A creature still about is drawn as itself: no two of MCA's people look alike, and a copy is the creature.
        if (live instanceof LivingEntity source && source.getType() == type) {
            LivingEntity copy = COPIES.get(source.getId());
            if (copy == null && !COPIES.containsKey(source.getId())) COPIES.put(source.getId(), copy = make(level, type));
            if (copy != null && lookOf(source, copy)) return copy;
        }
        LivingEntity stand = STANDS.get(type);
        if (stand == null && !STANDS.containsKey(type)) STANDS.put(type, stand = make(level, type));
        // Copy what changes the look: a baby, a sheared sheep's coat isn't worth it, but size is.
        if (stand instanceof net.minecraft.world.entity.AgeableMob ageable && live instanceof net.minecraft.world.entity.AgeableMob source)
            ageable.setAge(source.getAge());
        return stand;
    }

    private static LivingEntity make(ClientLevel level, EntityType<?> type) {
        try {
            return type.create(level) instanceof LivingEntity living ? living : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /** Gives {@code copy} the look {@code source} has now; false (and never again for it) if its data won't take. */
    private static boolean lookOf(LivingEntity source, LivingEntity copy) {
        try {
            var values = source.getEntityData().getNonDefaultValues();
            if (values != null) copy.getEntityData().assignValues(values);
            return true;
        } catch (RuntimeException broken) {
            COPIES.put(source.getId(), null);
            HeroesEvolved.LOGGER.debug("Could not copy the look of {} for a Vibe echo", source.getType(), broken);
            return false;
        }
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        // Not in Iris's shadow pass, which fires this event again with the shadow's matrices.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || com.jayptucker.heroesevolved.compat.iris.IrisLink.shadowPass()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var echoes = SetPieceClient.running(Piece.VIBE_ECHO);
        if (echoes.isEmpty()) {
            COPIES.clear();
            return;
        }
        if (buffers == null) buffers = MultiBufferSource.immediate(new ByteBufferBuilder(64 * 1024));
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 camera = event.getCamera().getPosition();
        for (var a : echoes) {
            float t = a.age(partial);
            // A block's echo (a seed below zero) is drawn by VibeArt, not as a creature.
            if (t < 0 || t > Piece.VIBE_ECHO.ticks || a.seed() < 0) continue;
            LivingEntity stand = stand(mc.level, a);
            if (stand == null) continue;
            try {
                ghost(mc, stand, a, t, partial, camera, event);
            } catch (RuntimeException broken) {
                // A mob whose model needs state a stand-in lacks: leave it out rather than break the frame.
                BROKEN.add(stand.getType());
                HeroesEvolved.LOGGER.warn("Could not draw a Vibe echo of {}", stand.getType(), broken);
            }
        }
        buffers.endBatch();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void ghost(Minecraft mc, LivingEntity stand, SetPieceClient.Active a, float t, float partial, Vec3 camera,
                              RenderLevelStageEvent event) {
        if (!(mc.getEntityRenderDispatcher().getRenderer(stand) instanceof LivingEntityRenderer renderer)) return;
        boolean cast = a.scale() >= com.jayptucker.heroesevolved.vibe.VibeSight.USE_SCALE - .5F;
        boolean attacker = !cast && a.scale() >= .8F;
        int power = cast ? com.jayptucker.heroesevolved.mimicry.MimicColors.color(
                Math.round(a.scale() - com.jayptucker.heroesevolved.vibe.VibeSight.USE_SCALE)) : 0;
        float height = stand.getBbHeight();
        Vec3 aim = a.target().subtract(a.origin());
        Vec3 toward = aim.multiply(1, 0, 1);
        toward = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
        // The attacker leans in as it strikes; the victim is knocked back a step when the blow lands.
        float lunge = attacker ? smooth((t - 2) / 6) * (1 - smooth((t - 10) / 8)) : 0;
        float recoil = attacker ? 0 : smooth((t - 8) / 3) * (1 - smooth((t - 15) / 10));
        Vec3 feet = a.origin().subtract(0, height * .5, 0).add(toward.scale(.4 * lunge - .45 * recoil));
        if (feet.distanceToSqr(camera) > 64 * 64 || !event.getFrustum().isVisible(
                new AABB(feet.add(-1, 0, -1), feet.add(1, height, 1)))) return;
        stand.setPos(feet);
        stand.setYRot(yaw);
        stand.yRotO = yaw;
        stand.yBodyRot = stand.yBodyRotO = yaw;
        stand.yHeadRot = stand.yHeadRotO = yaw;
        // A user looks where they aimed.
        float pitch = cast && aim.lengthSqr() > 1e-4 ? (float) -Math.toDegrees(Math.asin(Mth.clamp(aim.normalize().y, -1, 1))) : 0;
        stand.setXRot(cast ? Mth.clamp(pitch, -60, 60) : attacker ? 8 : -12 * recoil);
        stand.xRotO = stand.getXRot();
        var model = renderer.getModel();
        model.attackTime = attacker ? Mth.clamp((t - 4) / 6, 0, 1) : 0;
        model.riding = false;
        model.young = stand.isBaby();
        // The renderer's own model is shared with the real creatures, and a mob's arm poses aren't reset each frame: the
        // held pose is put back once the echo is drawn.
        Entity source = a.entity() >= 0 ? mc.level.getEntity(a.entity()) : null;
        HumanoidModel<?> humanoid = model instanceof HumanoidModel<?> h ? h : null;
        HumanoidModel.ArmPose left = humanoid == null ? null : humanoid.leftArmPose, right = humanoid == null ? null : humanoid.rightArmPose;
        try {
            if (humanoid != null && source instanceof LivingEntity live) Likeness.hold(humanoid, live);
            model.prepareMobModel(stand, 0, 0, partial);
            model.setupAnim(stand, 0, 0, t, 0, stand.getXRot());
            if (cast && humanoid != null) {
                // The hand thrown out along the aim as the power goes, then lowered.
                float raise = smooth((t - 2) / 5) * (1 - smooth((t - 18) / 8));
                float reach = (float) Math.toRadians(-90 + pitch);
                humanoid.rightArm.xRot = Mth.lerp(raise, humanoid.rightArm.xRot, reach);
                humanoid.rightArm.yRot = Mth.lerp(raise, humanoid.rightArm.yRot, -.1F);
                humanoid.rightArm.zRot = Mth.lerp(raise, humanoid.rightArm.zRot, 0);
            }
            ResourceLocation texture = renderer.getTextureLocation(stand);
            float fade = fade(t, Piece.VIBE_ECHO.ticks, 3, 10);
            float flicker = .62F + .2F * Mth.sin(t * 1.3F + a.seed()) + .12F * Mth.sin(t * 3.1F);
            if (hash((int) t * 31 + a.seed()) < .08F) flicker *= .3F;
            int alpha = Mth.clamp((int) (fade * flicker * 170), 0, 255);
            if (alpha <= 2) return;
            boolean hurt = !attacker && !cast && t >= 8 && t < 13;
            int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(hurt));
            PoseStack pose = new PoseStack();
            pose.translate(feet.x - camera.x, feet.y - camera.y, feet.z - camera.z);
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            pose.scale(-1, -1, 1);
            if (stand instanceof AbstractClientPlayer) pose.scale(.9375F, .9375F, .9375F);
            pose.translate(0, -1.501, 0);
            int light = 0xF000F0;
            // A user in their power's colour, paled toward the memory's blue-white.
            int tint = cast ? mix(power, 0xDCE6FF, .35F) : attacker ? 0x8C96FF : 0x8CC8FF;
            // In its armour and holding its weapon (what the creature wears now, if it is still about): a copy is the creature.
            // Gear first, so its depth hides the body it covers.
            // What they wore and held when it happened (kept with the memory), else what the living body wears now.
            Likeness.Gear gear = remembered(a, stand);
            if (gear == null && source instanceof LivingEntity live) gear = Likeness.gear(live);
            if (humanoid != null && gear != null)
                Likeness.draw(humanoid, stand instanceof AbstractClientPlayer player && player.getSkin().model() == PlayerSkin.Model.SLIM,
                        gear, pose, buffers, light, alpha / 255F, tint);
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), light, overlay, alpha << 24 | tint);
            // A cold glow over it, so it reads as a memory and not a creature standing there.
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(texture)), light, OverlayTexture.NO_OVERLAY,
                    (int) (alpha * .55F) << 24 | (cast ? mix(power, 0x000000, .55F) : attacker ? 0x3A3CA8 : 0x2C66B0));
        } finally {
            if (humanoid != null) { humanoid.leftArmPose = left; humanoid.rightArmPose = right; }
        }
    }

    /** {@code a} moved toward {@code b} by {@code f}, per channel. */
    private static int mix(int a, int b, float f) {
        int r = (int) Mth.lerp(f, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(f, a >> 8 & 255, b >> 8 & 255),
                bl = (int) Mth.lerp(f, a & 255, b & 255);
        return r << 16 | g << 8 | bl;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float fade(float age, float life, float in, float out) {
        if (age < 0 || age >= life) return 0;
        return (in > 0 ? smooth(age / in) : 1) * (out > 0 ? 1 - smooth((age - (life - out)) / out) : 1);
    }

    private static float hash(int i) {
        int x = i * 0x27D4EB2D ^ 0x5BD1E995;
        x ^= x >>> 15;
        x *= 0x2C1B3C6D;
        x ^= x >>> 12;
        return (x & 0xFFFFFF) / (float) 0x1000000;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        STANDS.clear();
        PLAYERS.clear();
        COPIES.clear();
        BROKEN.clear();
        world = null;
    }
}
