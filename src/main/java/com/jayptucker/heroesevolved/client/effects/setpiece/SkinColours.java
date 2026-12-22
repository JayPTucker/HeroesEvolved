package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;

/**
 * A body in pieces: {@link #COUNT} places over a player's shape and the colour their own skin has at each, so what breaks
 * apart and comes together is them, not a stand-in's palette. The skin is read back once and kept.
 */
final class SkinColours {
    static final int COUNT = 72;
    private static final Map<ResourceLocation, float[][]> SKINS = new HashMap<>();
    private static final float[] PLAIN = {.5F, .52F, .6F};

    /** One piece's place on a body facing +z: to its left, up from the feet, ahead; and the skin's pixel there. */
    private record Spot(float x, float y, float z, int u, int v) {}
    private static final Spot[] SPOTS = new Spot[COUNT];
    static {
        for (int i = 0; i < COUNT; i++) {
            float a = hash(911, i), b = hash(912, i), front = hash(913, i) < .62F ? 1 : -1;
            int part = i % 9;
            if (part < 1 || part == 5) SPOTS[i] = new Spot((a - .5F) * .46F, 1.42F + .44F * b, .22F * front, (front > 0 ? 8 : 24) + (int) (a * 7.9F), 8 + (int) ((1 - b) * 7.9F));
            else if (part < 4) SPOTS[i] = new Spot((a - .5F) * .46F, .74F + .64F * b, .12F * front, (front > 0 ? 20 : 32) + (int) (a * 7.9F), 20 + (int) ((1 - b) * 11.9F));
            else if (part < 7) { int side = part == 4 ? 1 : -1; SPOTS[i] = new Spot(side * (.27F + .16F * a), .74F + .62F * b, .11F * front, (side < 0 ? 44 : 36) + (int) (a * 3.9F), (side < 0 ? 20 : 52) + (int) ((1 - b) * 11.9F)); }
            else { int side = part == 7 ? 1 : -1; SPOTS[i] = new Spot(side * (.03F + .18F * a), .02F + .7F * b, .1F * front, (side < 0 ? 4 : 20) + (int) (a * 3.9F), (side < 0 ? 20 : 52) + (int) ((1 - b) * 11.9F)); }
        }
    }

    private SkinColours() {}

    /** Where piece {@code i} of a body {@code tall} blocks high belongs, its feet at {@code feet}, facing {@code yaw}. */
    static Vec3 at(Vec3 feet, float yaw, double tall, int i) {
        Spot s = SPOTS[Math.floorMod(i, COUNT)];
        double k = tall / 1.8, r = Math.toRadians(yaw), cos = Math.cos(r), sin = Math.sin(r);
        return feet.add((s.x * cos - s.z * sin) * k, s.y * k, (s.x * sin + s.z * cos) * k);
    }

    static float[] of(LivingEntity body, int i) {
        if (!(body instanceof AbstractClientPlayer player)) return PLAIN;
        float[][] all = SKINS.computeIfAbsent(player.getSkin().texture(), SkinColours::read);
        return all.length == 0 ? PLAIN : all[Math.floorMod(i, COUNT)];
    }

    private static float[][] read(ResourceLocation skin) {
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(skin);
            GlStateManager._bindTexture(texture.getId());
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w < 64 || h < 32 || w > 1024 || h > 1024) return new float[0][];
            float[][] out = new float[COUNT][];
            try (NativeImage image = new NativeImage(w, h, false)) {
                image.downloadTexture(0, false);
                int k = w / 64;
                for (int i = 0; i < COUNT; i++) {
                    Spot s = SPOTS[i];
                    // An old half-height skin has no left limbs of its own.
                    int v = s.v >= h / k ? s.v - 32 : s.v, u = s.v >= h / k ? (s.u >= 32 ? 44 + (s.u & 3) : 4 + (s.u & 3)) : s.u;
                    int c = image.getPixelRGBA(u * k + k / 2, v * k + k / 2);
                    out[i] = new float[]{(c & 255) / 255F, (c >> 8 & 255) / 255F, (c >> 16 & 255) / 255F};
                }
            }
            return out;
        } catch (RuntimeException failed) {
            HeroesEvolved.LOGGER.debug("Couldn't read a skin's colours", failed);
            return new float[0][];
        } finally { GlStateManager._bindTexture(bound); }
    }
}
