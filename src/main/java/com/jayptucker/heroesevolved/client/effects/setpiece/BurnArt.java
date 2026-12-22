package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.render.FreefallPoseRenderer;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * What the fall into the new world burns (newworld/Burning), one piece at a time on the falling body: embers eat across
 * it for {@link NewWorldGeometry#BURN_GONE} ticks, it goes in one hot flash as the server takes it off them, and it comes
 * away as plates of its own colour with burning edges, that char and thin to ash as the air strips them up the tail.
 * Shapes and embers, never flames. The pack smoulders the same way, all ash, until they strike.
 */
final class BurnArt {
    private static final float[] CHAR = rgb(0x1C1613), ASH = rgb(0xA49C94), PALE_ASH = rgb(0xD2CCC4), HOT = rgb(0xFF7A1E), WHITE_HOT = rgb(0xFFE2A8);
    /** The colour of an item's picture, by item: what its plates are made of. */
    private static final Map<Item, float[]> COLOURS = new HashMap<>();

    private BurnArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof Player p)) return;
        int part = a.seed() & 7;
        Item item = BuiltInRegistries.ITEM.byId(a.seed() >>> 3);
        float[] own = part >= 4 || item == Items.AIR ? ASH : colour(item);
        float gone = part >= 4 ? 4 : NewWorldGeometry.BURN_GONE, comfort = VisualComfort.reduceFlashing() ? .5F : 1;
        int seed = 7001 + part * 389;
        // The embers eating across it, more and larger until it goes.
        if (t < gone + 3) {
            float k = Math.min(1, t / gone);
            int specks = (int) (6 + 40 * k);
            for (int i = 0; i < specks; i++) {
                Vec3 at = on(p, c.partial(), part, hash(seed, i), hash(seed, i + 300), hash(seed, i + 600), 1.04F);
                float pulse = .6F + .4F * sin(c.time() * .9F + i * 2.1F);
                float s = (.018F + .034F * hash(seed, i + 900)) * (.5F + k);
                if (c.solid()) c.box(at, s, s, s, i, i * .7F, 0, mix(HOT, WHITE_HOT, k * pulse), 1);
                if (c.glow()) c.glow(at, s * 5, HOT, .5F * pulse * k * comfort);
            }
        }
        // It goes: one hot breath of light.
        float since = t - gone;
        if (c.glow() && since > -2 && since < 6) {
            float f = since < 0 ? (since + 2) / 2 : 1 - since / 6;
            Vec3 at = on(p, c.partial(), part, .5F, .5F, .5F, 0);
            c.glow(at, 1.1F, HOT, .75F * f * comfort);
            c.glow(at, .5F, WHITE_HOT, .8F * f * comfort);
        }
        if (since < 0) return;
        // Its plates, stripped off and carried up past them, charring as they go; then flakes of ash after them.
        int plates = part >= 4 ? 0 : 38;
        for (int i = 0; i < plates; i++) {
            float age = since - 9 * hash(seed, i + 1200), life = 20 + 12 * hash(seed, i + 1300);
            if (age < 0 || age > life) continue;
            float k = age / life;
            Vec3 at = rise(p, c.partial(), part, seed, i, age);
            float s = (.08F + .08F * hash(seed, i + 1400)) * (1 - .7F * k * k);
            float heat = 1 - Mth.clamp(age / 13, 0, 1);
            // A burning edge under the plate: the tail's glare behind them would swallow a glow alone.
            if (c.solid() && heat > .1F) c.box(at, s * 1.18F, s * .12F, s * (.6F + .5F * hash(seed, i + 1500)) * 1.18F, i + age * .24F, i * 2 + age * .31F, age * .17F, mix(HOT, WHITE_HOT, heat * .5F), 1);
            if (c.solid()) c.box(at, s, s * .22F, s * (.6F + .5F * hash(seed, i + 1500)), i + age * .24F, i * 2 + age * .31F, age * .17F,
                    k < .3F ? mix(own, CHAR, k / .3F) : mix(CHAR, ASH, (k - .3F) / .7F * .6F), 1);
            if (heat > 0 && c.glow()) c.glow(at, s * 3.4F, HOT, .8F * heat * comfort);
        }
        int flakes = part >= 4 ? 130 : 60;
        float over = part >= 4 ? 44 : 16;
        for (int i = 0; i < flakes; i++) {
            float age = since - over * hash(seed, i + 2000), life = 14 + 14 * hash(seed, i + 2100);
            if (age < 0 || age > life) continue;
            float k = age / life;
            Vec3 at = rise(p, c.partial(), part, seed + 53, i, age);
            float s = (.026F + .04F * hash(seed, i + 2200)) * (1 - k * .6F);
            boolean ember = hash(seed, i + 2300) < .3F && k < .5F;
            if (c.solid()) c.box(at, s, s * .3F, s, i + age * .4F, i + age * .5F, 0, ember ? HOT : mix(CHAR, ASH, hash(seed, i + 2400)), 1);
            if (ember && c.glow()) c.glow(at, s * 4, HOT, .7F * (1 - k * 2) * comfort);
        }
        // The dust of it, thin behind the flakes.
        if (c.soft() && since < over + 20) {
            float f = Math.min(1, since / 5) * (1 - Mth.clamp((since - over) / 20, 0, 1));
            Vec3 from = on(p, c.partial(), part, .5F, .5F, .5F, 0);
            int n = 10;
            Vec3[] points = new Vec3[n + 1];
            float[] width = new float[n + 1], alpha = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float q = i / (float) n;
                points[i] = from.add(.3F * q * sin(c.time() * .5F + q * 5 + part), q * 7, .3F * q * cos(c.time() * .43F + q * 4 + part));
                width[i] = .16F + .5F * q;
                alpha[i] = .34F * f * sin(Mth.PI * Math.min(1, q * .92F + .08F));
            }
            c.ribbon(points, width, ASH, alpha);
        }
    }

    /** Where bit {@code i} is, {@code age} ticks after it left the body: up the way they came, swung out by the air. */
    private static Vec3 rise(Player p, float partial, int part, int seed, int i, float age) {
        Vec3 from = on(p, partial, part, hash(seed, i + 100), hash(seed, i + 200), hash(seed, i + 400), 1.05F);
        double speed = Math.max(.25, -p.getDeltaMovement().y) * (.28 + .2 * hash(seed, i + 500));
        float turn = hash(seed, i + 700) * Mth.TWO_PI + age * .13F, out = .035F * age * (.5F + hash(seed, i + 800));
        // It hangs about them a moment before the air has it: torn straight off, it was out of the picture in three ticks.
        float caught = Math.min(1, age / 15);
        return from.add(cos(turn) * out, speed * age * (.05 + .95 * caught * caught), sin(turn) * out);
    }

    /**
     * A point of what is worn on part {@code part}, turned as the falling body is (render/FreefallPoseRenderer): {@code u},
     * {@code v}, {@code w} in 0..1 choose it, pushed out to the surface ({@code skin} 1) or left at its middle (0).
     */
    static Vec3 on(Player p, float partial, int part, float u, float v, float w, float skin) {
        FreefallPoseRenderer.Stance s = FreefallPoseRenderer.stance(p, partial);
        // Right, up, forward from the feet, standing: the middle of the part and half its size.
        float r = 0, up, f = 0, hr = .15F, hu, hf = .16F;
        boolean right = u < .5F;
        switch (part) {
            case 0, 1 -> {
                // Down whichever leg it is, from the hip.
                float down = part == 0 ? .62F : .3F;
                float x = s == null ? 0 : right ? s.rightLegX() : s.leftLegX(), z = s == null ? 0 : right ? s.rightLegZ() : s.leftLegZ();
                float side = right ? .12F : -.12F;
                r = skin == 0 ? 0 : side + down * sin(z) * cos(x);
                up = .75F - down * cos(z) * cos(x);
                f = -down * sin(x);
                hu = part == 0 ? .16F : .3F;
                u = right ? u * 2 : u * 2 - 1;
            }
            case 2 -> { up = 1.12F; hr = .36F; hu = .38F; hf = .19F; }
            case 3 -> { up = 1.68F; hr = .29F; hu = .29F; hf = .29F; }
            default -> { up = 1.05F; f = -.2F; hr = .3F; hu = .34F; hf = .14F; }
        }
        if (skin > 0) {
            // Out to the nearest face of the box, so it sits on it and not in it.
            float a = u * 2 - 1, b = v * 2 - 1, d = w * 2 - 1, most = Math.max(Math.abs(a), Math.max(Math.abs(b), Math.abs(d)));
            float k = most < .01F ? 0 : skin / most;
            r += a * k * hr; up += b * k * hu; f += d * k * hf;
        }
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD, middle = .9F;
        Vector3f at = new Vector3f(-r, up - middle, f);
        if (s != null) at.rotateX(s.pitch() * Mth.DEG_TO_RAD).rotateZ(s.roll() * Mth.DEG_TO_RAD);
        at.rotateY(-yaw);
        return p.getPosition(partial).add(at.x, at.y + middle, at.z);
    }

    /** The middle colour of {@code item}'s picture. */
    private static float[] colour(Item item) {
        return COLOURS.computeIfAbsent(item, i -> {
            try {
                SpriteContents contents = Minecraft.getInstance().getItemRenderer().getModel(new ItemStack(i), null, null, 0)
                        .getParticleIcon(net.neoforged.neoforge.client.model.data.ModelData.EMPTY).contents();
                NativeImage image = contents.getOriginalImage();
                double r = 0, g = 0, b = 0, n = 0;
                for (int y = 0; y < contents.height(); y++) for (int x = 0; x < contents.width(); x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    if (abgr >>> 24 < 128) continue;
                    r += abgr & 255; g += abgr >> 8 & 255; b += abgr >> 16 & 255; n++;
                }
                return n == 0 ? ASH : new float[]{(float) (r / n / 255), (float) (g / n / 255), (float) (b / n / 255)};
            } catch (RuntimeException e) { return ASH; }
        });
    }
}
