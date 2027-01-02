package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildGeometry;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.reborn.DoorFilm;
import com.jayptucker.heroesevolved.client.reborn.DoorFilm.Sky;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.render.FreefallPoseRenderer;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;

/**
 * The last thing in Chapter One ({@code client/reborn/DoorFilm}, on {@link com.jayptucker.heroesevolved.reborn.TowerGeometry}'s
 * beats): the sky breaking, a long way off, and somebody falling out of it. The sky cracks like glass, twice, and then it is torn
 * open from top to bottom, on the dark that they all fell through: stars in it, and far in, the hole's hot light. Pieces of the
 * sky itself come down out of it, blue on the side that was the sky. Then a person comes out of it and down across the whole sky
 * at forty-five degrees, burning, just as the builds from the old world come down ({@link BuildArt#burning}, on
 * {@link BuildGeometry#at}'s way), and falling just as the players fell ({@link FreefallPoseRenderer}). It closes after them,
 * and a long way off they strike.
 *
 * <p><b>It is Claire, in her own body, no bigger than anybody is at that distance, and in her cheerleader's clothes</b> (the user: "Use her model
 * and the falling animation", "she needs to be in her cheerleader skin"; a dark shape in her place "looks so bad"). Only how far off she is keeps anybody from being sure, so nothing here names her: no name over
 * her, no word, no subtitle (docs/volume-two-chapter-one.md).</p>
 *
 * <p>Everything is measured in degrees as the lens sees it ({@link Sky#at}), so it looks the same however far this player sees.
 * Palette: {@code LandfallArt}'s violet, pearl and white; {@code HoleArt}'s gold, for the one light in there; and {@link BuildArt}'s fire.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SkyRiftArt {
    private static final float[] VIOLET = rgb(0x9C78FF), PALE = rgb(0xCDB8FF), WHITE = rgb(0xFFF8FF), DEEP = rgb(0x2C1660), DARK = rgb(0x06030E), HOT = rgb(0xFFD08A), SOOT = rgb(0x5A524E), ASHES = rgb(0x9A918A);
    private static final int ROWS = 26, BRANCHES = 15, SHARDS = 46, STARS = 80;
    /** Half of how wide it stands open, in degrees, and how far it leans. */
    private static final float WIDE = 2.4F, LEANS = .17F;
    /** How much nearer upright she falls than somebody going straight down, as she isn't; and how far she is turned to the lens. */
    private static final float LEANS_BACK = 22, TURNED = 32;
    /** How big the fire round her is, for one that would just cover her. She herself is as big as anybody is, that far off ("way too large", said Jay of three times that), so it is the fire that shows where to look. */
    private static final float BURNS = 1.7F;
    /** How many ticks before she strikes she braces for it. */
    private static final int BRACES = 13;
    /** What was torn loose with them, and burns off them on the way. */
    private static final BlockState[] CAME_WITH = {Blocks.END_STONE.defaultBlockState(), Blocks.END_STONE_BRICKS.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState(), Blocks.END_STONE.defaultBlockState(), Blocks.PURPUR_BLOCK.defaultBlockState()};

    private SkyRiftArt() {}

    static void draw(Canvas c, Sky s, float t) {
        if (t < CRACKS || t > DOOR_END) return;
        Sky there = s.aside(RIFT_ROUND);
        rift(c, there, t);
        shards(c, there, t - TEARS);
        if (t < SOMEONE) return;
        left(c, s, t);
        if (t < LOST) somebody(c, s, t); else strikes(c, s, t - LOST);
    }

    // =====================================================================================================
    // Where it breaks
    // =====================================================================================================

    /** The line it breaks along, {@code y} from -1 at its foot to 1 at its head: never quite straight. In degrees to the right. */
    private static float seam(float y) {
        float row = (y + 1) * ROWS / 2;
        int i = Mth.floor(row);
        return LEANS * y * RIFT_HALF + Mth.lerp(row - i, jag(i), jag(i + 1));
    }
    private static float jag(int i) { return i <= 0 || i >= ROWS ? 0 : (hash(2203, i) - .5F) * .95F + .22F * Mth.sin(i * .9F); }

    private static void rift(Canvas c, Sky s, float t) {
        float cracked = cracked(t), open = torn(t), d = (float) s.degree(), healed = smooth(HEALS + 14, HEALS + 40, t), comfort = VisualComfort.reduceFlashing() ? .5F : 1;
        Vec3[] line = new Vec3[ROWS + 1], left = new Vec3[ROWS + 1], right = new Vec3[ROWS + 1];
        float[] fine = new float[ROWS + 1], haze = new float[ROWS + 1], lit = new float[ROWS + 1], wide = new float[ROWS + 1];
        for (int i = 0; i <= ROWS; i++) {
            // It runs up and down from its middle, as far as it has cracked.
            float y = (i * 2F / ROWS - 1) * cracked, u = seam(y), v = RIFT_UP + y * RIFT_HALF;
            wide[i] = WIDE * open * (1 - (float) Math.pow(Math.abs(y), 1.8)) * (.72F + .56F * hash(2207, i));
            line[i] = s.at(u, v, 0);
            left[i] = s.at(u - wide[i], v, 0);
            right[i] = s.at(u + wide[i] * (.8F + .4F * hash(2209, i)), v, 0);
            float tip = unit((1 - Math.abs(i * 2F / ROWS - 1)) * 4);
            fine[i] = d * (.1F + .07F * hash(2211, i));
            haze[i] = d * .34F;
            lit[i] = tip * (1 - healed);
        }
        if (c.solid() && open > .01F) {
            // The dark in there: black, and violet only where the light at its edges gets into it.
            float[][] band = {DARK, DARK, mix(DARK, DEEP, .55F), mix(DEEP, VIOLET, .28F)};
            float[] at = {0, .5F, .78F, .93F, 1};
            for (Vec3[] rim : new Vec3[][] {left, right}) for (int b = 0; b < 4; b++) for (int i = 0; i < ROWS; i++) {
                Vec3 p0 = line[i].lerp(rim[i], at[b]), p1 = line[i].lerp(rim[i], at[b + 1]), p2 = line[i + 1].lerp(rim[i + 1], at[b + 1]), p3 = line[i + 1].lerp(rim[i + 1], at[b]);
                c.tri(p0, p1, p2, band[b], 1, 1, 1);
                c.tri(p0, p2, p3, band[b], 1, 1, 1);
            }
        }
        // Stars, a long way in; and one light, that is not a star.
        if (c.glow() && open > .05F) for (int i = 0; i < STARS; i++) {
            float y = hash(2213, i) * 1.8F - .9F;
            int row = Mth.clamp((int) ((y + 1) * ROWS / 2), 0, ROWS);
            float off = (hash(2215, i) * 2 - 1) * .86F, u = seam(y) + off * wide[row];
            c.glow(s.at(u, RIFT_UP + y * RIFT_HALF, .25), d * (.05F + .09F * hash(2217, i) * hash(2219, i)), i % 5 == 0 ? VIOLET : WHITE, unit(open * 1.4F - .2F) * (.55F + .45F * Mth.sin(t * .21F + i * 1.9F)));
        }
        if (open > .3F) Radiance.glow(c, s.at(seam(-.1F) + .1, RIFT_UP - .1 * RIFT_HALF, .25), d * 1.5F * open, HOT, .55F * open, .16F, .7F, .37F);
        // Its light on the air round it, and out through it in shafts.
        float flash = t < TEARS ? 0 : (float) Math.exp(-(t - TEARS) / 7) * comfort, struck = (float) (Math.exp(-(t - CRACKS) / 5) * .5 + (t < WORSE ? 0 : Math.exp(-(t - WORSE) / 6))) * comfort;
        // (All of that is behind the dark, which hides where it starts.)
        Vec3 heart = s.at(seam(0), RIFT_UP, -.5);
        if (c.soft()) for (int i = -2; i <= 2; i++) {
            // The day goes out of the sky round it.
            float y = i * .34F;
            c.disc(s.at(seam(y), RIFT_UP + y * RIFT_HALF, -.8 - .1 * i), s.ahead(), d * (8.5F - 1.2F * Math.abs(i)) * (.35F + .65F * Math.min(1, open)), DEEP, .15F * (.4F * cracked + .6F * Math.min(1, open)) * (1 - healed), 0);
        }
        Radiance.glow(c, heart, d * (5 + 8 * open + 9 * flash), VIOLET, .1F * cracked * (1 - healed) + .24F * open + .4F * flash + .2F * struck, .03F, .7F, .61F);
        if (open > .02F) for (int side = -1; side <= 1; side += 2) {
            Vec3 aim = s.ahead().cross(UP).scale(side).add(0, -.22, 0).normalize();
            Radiance.rays(c, heart, aim, d * .8F, d * (12 + 9 * flash), 1.25F, PALE, (.17F * Math.min(1, open) + .4F * flash), 9, .8F, side * .7F + 1.3F);
        }
        // The air it goes through bends, once, all the way out to the edges of the picture.
        float out = (t - TEARS) / 30;
        if (out > 0 && out < 1) Refraction.halo(c, heart, d * (2 + 34 * AuroraShapes.easeOut(out)), d * (1.5F + 3 * out), .9F * (1 - out), .12F, .16F * comfort, 1 - out);
        // The crack itself, or, once it is open, the two edges of it.
        if (open < .06F) {
            Radiance.plasma(c, line, haze, scaled(lit, .5F), VIOLET, .35F, .3F, .4F);
            Radiance.plasma(c, line, fine, lit, WHITE, .15F, 1, .8F);
        } else for (Vec3[] rim : new Vec3[][] {left, right}) {
            Radiance.plasma(c, rim, haze, scaled(lit, .75F), VIOLET, .45F, .4F, rim == left ? .3F : .7F);
            Radiance.plasma(c, rim, fine, lit, WHITE, .2F, 1, rim == left ? .1F : .9F);
        }
        branches(c, s, t, cracked, open, 1 - smooth(TEARS + 16, HEALS + 10, t));
    }

    /** The cracks out of it on both sides, forking, longer at every blow: they go as it settles. */
    private static void branches(Canvas c, Sky s, float t, float cracked, float open, float left) {
        if (left <= .01F) return;
        float d = (float) s.degree();
        for (int i = 0; i < BRANCHES; i++) {
            float y = (hash(2221, i) * 1.7F - .85F);
            if (Math.abs(y) > cracked) continue;
            int side = i % 2 == 0 ? 1 : -1, n = 6;
            float far = (1.6F + 5.2F * hash(2223, i) * hash(2225, i)) * (cracked - .25F + .35F * Math.min(1, open)), rise = (hash(2227, i) - .5F) * 1.7F + .4F * y, from = seam(y) + side * WIDE * open * (1 - y * y) * .8F;
            if (far <= .1F) continue;
            Vec3[] run = new Vec3[n];
            float[] w = new float[n], a = new float[n];
            for (int j = 0; j < n; j++) {
                float q = j / (n - 1F), off = j == 0 ? 0 : (hash(2229, i * 9 + j) - .5F) * .5F * far;
                run[j] = s.at(from + side * far * q - off * rise * .3F, RIFT_UP + y * RIFT_HALF + far * rise * q + off * .55F, .05);
                w[j] = d * (.1F - .06F * q);
                a[j] = left * (1 - q * q) * .95F;
            }
            Radiance.plasma(c, run, w, a, i % 3 == 0 ? PALE : WHITE, .12F, .9F, i * .37F);
            // And out of that, once.
            int fork = 2 + i % 3;
            float up = hash(2231, i) < .5F ? -1 : 1, on = far * (.3F + .3F * hash(2233, i));
            Vec3 right = s.right().scale(side * on * d), high = UP.scale(up * on * d);
            Radiance.plasma(c, new Vec3[] {run[fork], run[fork].add(right.scale(.35)).add(high.scale(.5)), run[fork].add(right.scale(1.05)).add(high.scale(.72))}, new float[] {d * .06F, d * .045F, d * .02F},
                    new float[] {left * .7F, left * .55F, 0}, PALE, .1F, .8F, i * .61F);
        }
    }
    private static float[] scaled(float[] a, float k) { float[] out = new float[a.length]; for (int i = 0; i < a.length; i++) out[i] = a[i] * k; return out; }

    // =====================================================================================================
    // Pieces of the sky
    // =====================================================================================================

    /** What stood there until it broke: thin pieces, the colour the sky is, turning as they come down, bright where they catch the light. */
    private static void shards(Canvas c, Sky s, float age) {
        if (age <= 0 || age > 80 || c.soft()) return;
        float d = (float) s.degree();
        Vec3 sky = ((net.minecraft.client.multiplayer.ClientLevel) c.level).getSkyColor(c.camera(), c.partial());
        float[] blue = {(float) sky.x, (float) sky.y, (float) sky.z};
        for (int i = 0; i < SHARDS; i++) {
            float life = 44 + 34 * hash(2241, i), k = age / life;
            if (k >= 1) continue;
            float y = hash(2243, i) * 1.8F - .9F, a = hash(2245, i) * Mth.TWO_PI, thrown = (1 - (float) Math.exp(-age / 9)) * (1 + 5.5F * hash(2247, i) * hash(2249, i));
            float u = seam(y) + (hash(2251, i) * 2 - 1) * WIDE * (1 - y * y) + thrown * Mth.cos(a), v = RIFT_UP + y * RIFT_HALF + thrown * .5F * Mth.sin(a) - .0042F * age * age * (.7F + .6F * hash(2253, i));
            float size = d * (.2F + .85F * hash(2255, i) * hash(2257, i)) * (1 - k * k * k), spin = age * (.05F + .11F * hash(2259, i)) + i, tip = age * (.06F + .1F * hash(2261, i)) + i * 2.3F;
            Vec3 at = s.at(u, v, .4 + 2 * hash(2263, i)), one = s.right().scale(Mth.cos(spin)).add(UP.scale(Mth.sin(spin) * Mth.cos(tip))).add(s.ahead().scale(Mth.sin(spin) * Mth.sin(tip))),
                    two = s.right().scale(-Mth.sin(spin) * Mth.cos(tip)).add(UP.scale(Mth.cos(spin))).add(s.ahead().scale(.5 * Mth.sin(tip))).normalize();
            Vec3 p0 = at.add(one.scale(size)), p1 = at.add(two.scale(size * (.45 + .5 * hash(2265, i)))), p2 = at.subtract(one.scale(size * (.4 + .5 * hash(2267, i)))), p3 = at.subtract(two.scale(size * .75));
            // How squarely it faces the rift's light: a glint, twice a turn.
            float glint = (float) Math.pow(Math.abs(Mth.sin(spin + tip * .5F)), 9);
            if (c.solid()) {
                c.tri(p0, p1, p2, mix(blue, WHITE, .1F + .75F * glint), 1, 1, 1);
                c.tri(p0, p2, p3, mix(mix(blue, DEEP, .22F), WHITE, .6F * glint), 1, 1, 1);
            } else c.ribbon(new Vec3[] {p0, p1, p2, p3, p0}, d * .035F, PALE, .75F * (1 - k), .75F * (1 - k));
        }
    }

    // =====================================================================================================
    // Somebody
    // =====================================================================================================

    private static Vec3 from(Sky s) { return s.at(RIFT_ROUND, FALLS_FROM, 0); }
    private static Vec3 land(Sky s) { return s.at(lands(s.falls()), s.falls(), 0); }

    /** On fire, as a house of theirs would be: all of it behind {@link #her}. */
    private static void somebody(Canvas c, Sky s, float t) {
        float down = down(t), b = BURNS, in = smooth(0, .05F, down);
        Vec3 from = from(s), land = land(s), way = land.subtract(from).normalize(), at = BuildGeometry.at(from, land, down);
        // By day fire alone is washed out against the sky: under it, the same again that isn't only light.
        if (c.soft()) {
            // It has a round head, in front of her, and is ragged behind.
            int nose = 4, n = 24;
            Vec3[] path = new Vec3[n + 1];
            float[] wide = new float[n + 1], core = new float[n + 1], a = new float[n + 1], hot = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float q = Math.max(0, (i - nose) / (float) (n - nose)), round = (float) Math.toRadians(Math.max(0, nose - i) * 21.5), lick = 1 + .22F * Mth.sin(c.time() * 1.3F + i * 2.1F) * q;
                path[i] = i < nose ? at.add(way.scale(1.15 * b * Mth.sin(round))) : BuildGeometry.at(from, land, Math.max(0, down - .3F * q)).add(0, .22 * b * q * Mth.sin(c.time() * .7F + q * 9), 0);
                wide[i] = b * Mth.cos(round) * (1.35F - 1F * q) * lick;
                core[i] = b * Mth.cos(round) * (.95F - .85F * q) * lick;
                a[i] = in * .95F * (1 - q) * (1 - .5F * q);
                hot[i] = in * (1 - q) * (1 - q);
            }
            c.ribbon(path, wide, BuildArt.FIRE, a);
            c.ribbon(path, core, HOT, hot);
        }
        Radiance.glow(c, at.add(way.scale(.35 * b)), b * 4.2F, BuildArt.FIRE, .5F * in, .12F, .6F, .3F);
        BuildArt.burning(c, new BuildArt.Burning(to -> { Vec3 p = BuildGeometry.at(from, land, to); return new double[] {p.x, p.y, p.z, b}; }, way, 1.05F, 1.8F, .3F, 7919, .13F,
                i -> CAME_WITH[Math.floorMod(i, CAME_WITH.length)]), down);
    }

    private static @Nullable StoryActorEntity her;
    private static @Nullable FreefallPoseRenderer.Stance falls;

    /** How {@code actor} falls, while it is her and she is being drawn; null for anybody else. */
    public static @Nullable FreefallPoseRenderer.Stance stance(StoryActorEntity actor) { return actor == her ? falls : null; }

    /** Her: her own model, falling as the players did. Drawn with the world's other bodies, so that the fire comes after and behind her, and the land hides her. */
    @SubscribeEvent public static void her(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Sky s = DoorFilm.sky();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), t = s == null ? -1 : DoorFilm.t(partial), age = t - SOMEONE;
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.level == null) { her = null; return; }
        if (age < 0 || t >= LOST) return;
        if (her == null || her.level() != mc.level) {
            her = new StoryActorEntity(ModEntities.STORY_ACTOR.get(), mc.level);
            // (Never a number that somebody real has.)
            her.setId(-7213);
            her.role(StoryActorEntity.Role.CLAIRE);
            her.unnamed = true;
        }
        Vec3 from = from(s), land = land(s), way = land.subtract(from).normalize();
        // (Out of the depth of it: small at first, and then her own size.)
        float b = .3F + .7F * smooth(0, 9, age), brace = smooth(0, 1, (t - (LOST - BRACES)) / (BRACES - 3F));
        // (In front of the fire, straight towards the lens: that changes nothing else about how she looks.)
        Vec3 at = BuildGeometry.at(from, land, down(t)).subtract(event.getCamera().getPosition());
        at = at.subtract(at.normalize().scale(3 * BURNS));
        Vec3 faces = way.multiply(1, 0, 1).normalize().scale(Math.cos(Math.toRadians(TURNED))).add(s.ahead().scale(-Math.sin(Math.toRadians(TURNED))));
        float yaw = (float) Math.toDegrees(Math.atan2(-faces.x, faces.z)), still = smooth(FreefallPoseRenderer.TUMBLE * .5F, FreefallPoseRenderer.TUMBLE, age) * (1 - brace);
        FreefallPoseRenderer.Stance f = FreefallPoseRenderer.shape(age, brace);
        falls = new FreefallPoseRenderer.Stance(f.pitch() - LEANS_BACK * still, f.roll(), f.rightArmX(), f.rightArmY(), f.rightArmZ(), f.leftArmX(), f.leftArmY(), f.leftArmZ(), f.rightLegX(), f.rightLegZ(), f.leftLegX(), f.leftLegZ(), f.headX());
        her.yBodyRot = her.yBodyRotO = her.yHeadRot = her.yHeadRotO = yaw;
        her.setYRot(yaw); her.yRotO = yaw;
        PoseStack pose = new PoseStack();
        pose.translate(at.x, at.y, at.z);
        pose.scale(b, b, b);
        pose.translate(0, -.9, 0);
        FreefallPoseRenderer.turn(pose, falls, yaw);
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        var dispatcher = mc.getEntityRenderDispatcher();
        var buffers = mc.renderBuffers().bufferSource();
        buffers.endBatch();
        dispatcher.setRenderShadow(false);
        try {
            // She burns: no fog hides her.
            RenderSystem.setShaderFogStart(Float.MAX_VALUE);
            RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
            // Lit by the fire she is in, from under her, and from this side: she is no shadow against it.
            RenderSystem.setShaderLights(way.toVector3f(), at.normalize().scale(-1).toVector3f());
            Careful.draw(her, pose, buffers, to -> dispatcher.render(her, 0, 0, 0, yaw, partial, pose, to, LightTexture.FULL_BRIGHT));
            buffers.endBatch();
        } finally {
            dispatcher.setRenderShadow(true);
            if (mc.level.effects().constantAmbientLight()) Lighting.setupNetherLevel(); else Lighting.setupLevel();
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
        }
    }

    /** The line of smoke they leave across the sky, thin where it is new, wide and pale where it is old; it hangs there after them. */
    private static void left(Canvas c, Sky s, float t) {
        if (!c.soft()) return;
        Vec3 from = from(s), land = land(s);
        float d = (float) s.degree(), down = Math.min(1, down(t));
        int n = 28;
        Vec3[] path = new Vec3[n + 1];
        float[] wide = new float[n + 1], a = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float to = down * i / n, old = (down(t) - to) * (LOST - SOMEONE), drift = Mth.sin(i * 1.7F) * .1F + Mth.sin(i * .6F + 2) * .16F;
            path[i] = BuildGeometry.at(from, land, to).add(0, d * (drift * Math.min(1, old / 40) + .006 * old), 0);
            wide[i] = d * (.3F + .02F * Math.min(old, 60));
            a[i] = .5F * smooth(0, 6, old) * (1 - .75F * smooth(20, 90, old)) * smooth(0, .12F, to);
        }
        c.ribbon(path, wide, SOOT, a);
        for (int i = 0; i <= n; i++) { path[i] = path[i].add(0, wide[i] * .35, 0); wide[i] *= .6F; a[i] *= .7F; }
        c.ribbon(path, wide, ASHES, a);
    }

    /** They strike: a flash behind the land, what it throws up, and smoke standing over the place. */
    private static void strikes(Canvas c, Sky s, float age) {
        float d = (float) s.degree(), comfort = VisualComfort.reduceFlashing() ? .5F : 1, flash = (float) Math.exp(-age / 5) * comfort, burns = (float) Math.exp(-age / 30);
        Vec3 land = land(s);
        Radiance.glow(c, land.add(0, .8 * d, 0), d * (5 + 12 * flash), BuildArt.FIRE, 1F * flash + .4F * burns, .1F, .6F, .5F);
        Radiance.glow(c, land.add(0, .5 * d, 0), d * (1.8F + 6 * flash), HOT, 1.2F * flash + .25F * burns, .3F, .5F, .2F);
        if (c.solid()) for (int i = 0; i < 40; i++) {
            float side = (hash(2301, i) + hash(2303, i) - .82F) * .17F, lift = .1F + .16F * hash(2305, i), v = lift * age - .0042F * age * age;
            if (v < -1) continue;
            float size = d * (.07F + .1F * hash(2307, i)), spin = age * (.15F + .2F * hash(2309, i));
            c.block(CAME_WITH[i % CAME_WITH.length], land.add(s.right().scale(side * age * d)).add(0, v * d, 0), size, size, size, spin, spin * .8F, i);
        }
        if (c.soft()) for (int i = 0; i < 34; i++) {
            float late = i * .5F, own = age - late;
            if (own <= 0) continue;
            float up = AuroraShapes.easeOut(Math.min(1, own / 50)), tall = hash(2315, i), size = d * (.3F + .85F * up) * (.65F + .7F * hash(2311, i)) * (1.15F - .45F * tall);
            Vec3 p = land.add(s.right().scale(d * (hash(2313, i) - .42F) * (1 + 4.4F * up * (1 - .6F * tall)))).add(0, d * (up * (.4F + 5.4F * tall) - .3F), 0);
            c.cloud(p, size, size * .8F, size, i % 7, i + own * .01F, .8F * smooth(0, 5, own), Shades.smoke(c, mix(SOOT, ASHES, .3F + .7F * up), .8F * (1 - up) * (1 - up)));
        }
    }
}
