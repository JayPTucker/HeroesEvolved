package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.client.hole.TriesFilm;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Like;
import com.jayptucker.heroesevolved.entropy.Place;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the fire did to them, and the years, every other time they tried ({@link TriesFilm}): burns on their skin and clothes, raw at
 * the edges and black in the middle, on the side of them that was toward it; and on some of them the hair and the beard gone white.
 * Laid over their own skin by where each pixel is on the body, as {@link SearedArmor} is over what they wear, so it is there on
 * any skin at all.
 */
final class ScorchedSkin {
    private ScorchedSkin() {}

    private static final Map<SearedArmor.Key, SearedArmor.Paint> PAINTS = new LinkedHashMap<>();
    private static final int FLUSHED = 0xC4604A, RAW = 0x9C2E20, RAW_D = 0x7A2018, CHAR = 0x1D1310, CHAR_L = 0x3A2620, WHITE = 0xDCD8CE, HOLLOW = 0x3A2230;

    /** Over the skin of {@code e}, if they are one of them (from {@link AgeLayer}). */
    static void draw(LivingEntity e, Model model, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light) {
        Like like = TriesFilm.like(e);
        if (like == null || like.skin() <= 0 && !like.grey() && like.tired() <= 0) return;
        SearedArmor.shown(e, model, false, () -> SearedArmor.skin(PAINTS, e, model, texture, 1, pose, buffers, light, (p, i) -> pixel(p.map, i, p.base[i] & 0xFFFFFF, like)));
    }

    private static int pixel(BodyMap map, int i, int base, Like like) {
        int out = base;
        boolean on = false;
        if (like.grey() && white(map, i)) { out = Ageing.mix(base, Ageing.dim(WHITE, .62F + .55F * Ageing.light(base) + .1F * map.h1[i]), .88F); on = true; }
        // Hollow under the eyes, and red at the rims of them.
        float x = Math.abs(map.x[i]), y = map.y[i];
        if (like.tired() > 0 && map.place[i] == Place.HEAD.ordinal() && map.z[i] < -.21F && x > .04F && x < .2F && y > 1.575F && y < 1.7F) {
            out = Ageing.mix(out, y > 1.64F ? FLUSHED : HOLLOW, (y > 1.64F ? .22F : .62F - .1F * map.h1[i]) * like.tired());
            on = true;
        }
        // (Of the hair there is always more left than of the skin: it is what tells how long it has been.)
        float b = burnt(map, i, like) - (like.grey() && white(map, i) ? .16F : 0);
        if (b > 0) {
            float h2 = map.h2[i];
            if (b < .1F) out = Ageing.mix(out, FLUSHED, .3F + 3.5F * b);
            else if (b < .34F) out = Ageing.mix(out, Ageing.mix(RAW, RAW_D, h2), .82F);
            // Black, with the raw still showing where it has cracked.
            else out = map.h3[i] > .86F ? RAW : Ageing.mix(CHAR, CHAR_L, h2);
            on = true;
        }
        return on ? Ageing.abgr(out, 255) : 0;
    }

    /** How deep a spot is burnt, 0 and below not at all. */
    private static float burnt(BodyMap map, int i, Like like) {
        if (like.skin() <= 0) return 0;
        float x = map.x[i] * (like.side() == 1 ? -1 : 1), y = map.y[i], z = map.z[i];
        // Most of it on one side, and before them; and round the eyes there is always enough left to know them by.
        float to = .5F + 1.15F * x - 1.1F * z, eyes = z < -.2F && Math.abs(map.x[i]) < .19F && y > 1.62F && y < 1.76F ? .5F : 0;
        return 1.02F * like.skin() - .74F * (1 - map.mottle[i]) - .3F * (1 - Mth.clamp(to, 0, 1)) - .1F * map.h1[i] - eyes + map.wob[i] * .5F;
    }

    /** Where hair is, whatever is painted there: over the top of the head, down the back and the sides of it; and a beard. */
    private static boolean white(BodyMap map, int i) {
        if (map.place[i] != Place.HEAD.ordinal()) return false;
        float x = Math.abs(map.x[i]), y = map.y[i], z = map.z[i];
        boolean front = z < -.21F, hair = front ? y > 1.87F : y > 1.7F + .12F * map.h1[i] || z > .12F;
        boolean beard = y < 1.625F && z < .02F && !(front && x < .07F && y > 1.56F);
        return hair || beard;
    }

    static void tick() { SearedArmor.forget(PAINTS); }
}
