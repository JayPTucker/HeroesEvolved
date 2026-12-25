package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.hole.DriftFilm;
import com.jayptucker.heroesevolved.flare.Starfield;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.endgame.hole.DriftGeometry.*;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.clamp;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * Space as someone adrift in it sees it (client/hole/DriftFilm; endgame/hole/DriftGeometry), on a
 * {@link SpaceStage}: the stars, a river of them and of glowing gas across the sky, a far galaxy; pieces of the End that came through
 * with them (real blocks) turning slowly close by; everyone's builds from the old world, further off ({@link BuildArt#adrift}); the sun, and what strikes it ({@link DriftSunArt}); then space itself splitting like glass down one long line, a white light
 * behind it, the pieces of night bursting out of the way, and everything there running into the rift with them. The light is a sunny day's: white, with the new
 * world's sky at its edges.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class DriftArt {
    private static final float[] STAR = rgb(0xDCE6FF), WHITE = rgb(0xFFFFFF), WARM = rgb(0xFFF1CF), SKY = rgb(0x8FD0FF),
            NIGHT = rgb(0x0C0A20), VIOLET = rgb(0x6A48C8), BLUE = rgb(0x2E63B8), ROSE = rgb(0xA8457F);
    private static final float[][] STONE = {rgb(0xDDDFA5), rgb(0xC9CB90), rgb(0xEDEFC0), rgb(0xB9BB82)};
    /** The river of stars lies square to this. */
    private static final Vec3 POLE = new Vec3(.42, .86, -.28).normalize(), ALONG = POLE.cross(new Vec3(0, 0, 1)).normalize(), ACROSS = POLE.cross(ALONG);
    private static final int ROWS = 18, SHARDS = 40, PIECES = 20, DUST = 220, STARS = 1500, RIVER = 900;

    private DriftArt() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float t = DriftFilm.t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t >= 0) SpaceStage.stage(event, eye(t), lens(t), t, net.minecraft.client.renderer.LightTexture.pack(Math.round(clamp(12 + 6 * open(t), 0, 15)), 0), c -> draw(c, t));
    }

    private static void draw(Canvas c, float t) {
        sky(c, t, pulled(t), new Vec3(0, 0, -1));
        DriftSunArt.draw(c, t);
        BuildArt.adrift(c, t);
        pieces(c, t);
        rift(c, t);
    }

    /**
     * The far sky: never nearer, however far they float; its stars drawn out into lines, {@code pull} (0 to 1) along
     * {@code way}, as something takes them. (The fall into the End is through it too: {@link PlungeArt}.)
     */
    static void sky(Canvas c, float t, float pull, Vec3 way) {
        if (!c.glow()) return;
        Vec3 eye = c.camera();
        // The river: gas in many small clouds, warm at its heart, blue and rose at its edges.
        for (int i = 0; i < 230; i++) {
            float a = i * TWO_PI / 230 + .1F * hash(913, i), off = (hash(911, i) + hash(912, i) - 1) * .34F, q = Math.abs(off) / .34F;
            // Colour runs along it in long stretches, not blob by blob.
            float hue = .5F + .5F * sin(a * 2 + 1) + .25F * (hash(910, i) - .5F);
            c.glow(eye.add(river(a, off).scale(2900)), 260 + 520 * hash(914, i) * hash(909, i), mix(mix(BLUE, VIOLET, clamp(hue * 2, 0, 1)), ROSE, clamp(hue * 2 - 1, 0, 1)),
                    (.05F + .13F * hash(915, i)) * (1.25F - q));
        }
        for (int i = 0; i < STARS + RIVER; i++) {
            boolean free = i < STARS;
            Vec3 dir = free ? Starfield.dir(i) : river(hash(916, i) * TWO_PI, (hash(917, i) + hash(918, i) + hash(919, i) - 1.5F) * .2F);
            float bright = free ? Starfield.bright(i) * (i < 260 ? 1 : .5F) : .18F + .4F * hash(920, i) * hash(922, i);
            float[] tint = i % 7 == 0 ? mix(STAR, WARM, .8F) : i % 5 == 0 ? mix(STAR, SKY, .6F) : STAR;
            star(c, eye, dir, 4.5F + (free && i < 260 ? 15 : 8) * bright, tint, Math.min(1, .35F + bright));
            if (free && pull > .02F && dir.dot(way) < .6) c.line(eye.add(dir.scale(3000)), eye.add(dir.add(way.scale(.55 * pull * pull)).normalize().scale(3000)), 6, STAR, .8F * bright * pull, 0);
        }
        // A galaxy, a long way off, tilted.
        Vec3 heart = eye.add(new Vec3(-.62, .2, .55).normalize().scale(2700)), u = new Vec3(.75, .25, .6).normalize(), v = new Vec3(-.2, .5, .1);
        c.glow(heart, 190, WARM, .5F);
        c.glow(heart, 60, WHITE, .8F);
        for (int i = 0; i < 110; i++) {
            float q = (i / 2) / 55F, a = q * 7.5F + (i & 1) * (float) Math.PI + t * .0006F, r = 40 + 420 * q;
            Vec3 at = heart.add(u.scale(cos(a) * r)).add(v.scale(sin(a) * r)).add((hash(921, i) - .5) * 50, (hash(923, i) - .5) * 50, 0);
            c.glow(at, 34 + 50 * hash(925, i), i % 4 == 0 ? ROSE : mix(BLUE, STAR, .5F), .34F * (1 - .7F * q));
        }
    }

    /** A way along the river of stars, {@code a} round it and {@code off} to its side. */
    private static Vec3 river(float a, float off) {
        return ALONG.scale(cos(a)).add(ACROSS.scale(sin(a))).add(POLE.scale(off + .05 * sin(a * 3) + .03 * sin(a * 7 + 1))).normalize();
    }

    /** One star: a point of light with four faint arms. */
    private static void star(Canvas c, Vec3 eye, Vec3 dir, float size, float[] tint, float alpha) {
        Vec3 at = eye.add(dir.scale(3000)), side = (Math.abs(dir.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(dir).normalize().scale(size), up = dir.cross(side);
        Vec3[] tips = {at.add(side), at.add(up), at.subtract(side), at.subtract(up)};
        for (int i = 0; i < 4; i++) c.tri(at, tips[i], tips[(i + 1) & 3], tint, alpha, 0, 0);
    }

    /** What came through with them: pieces of the End's island and its dust, turning; first into the light. */
    private static void pieces(Canvas c, float t) {
        if (!c.solid()) return;
        float pull = pulled(t), lit = Math.min(1, open(t));
        for (int i = 0; i < PIECES; i++) {
            float a = (i + .8F * hash(931, i)) * TWO_PI * .381966F * 1.6F, r = 3.6F + 7 * hash(933, i), size = .13F + .3F * hash(935, i) * (.5F + hash(937, i));
            Vec3 home = new Vec3(cos(a) * r, sin(a) * r * .75 + .1 * sin(t * .03F + i), -20 + 41 * hash(939, i));
            // Nothing hangs between them and the sun, or Earth, or somebody's build.
            double away = home.length();
            if (home.dot(SUN) > .93 * away || home.dot(EARTH) > .965 * away || BuildArt.hidden(home, size * 2.6)) continue;
            Vec3 at = gone(home, pull, .35F + .5F * hash(941, i));
            if (at == null || at.distanceToSqr(c.camera()) < 5) continue;
            float yaw = t * (.008F + .014F * hash(943, i)) * (1 + 3 * pull) + i, tilt = t * (.006F + .012F * hash(945, i)) + i * 2, roll = i;
            var turn = new org.joml.Quaternionf().rotationY(-yaw).rotateX(tilt).rotateZ(roll);
            boolean pillar = i % 4 == 3;
            // Whole blocks still holding together, and one or two broken off beside them.
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                int n = i * 27 + (x + 1) * 9 + (y + 1) * 3 + z + 1, far = Math.abs(x) + Math.abs(y) + Math.abs(z);
                if (far > 0 && hash(947, n) > (far == 1 ? .62F : far == 2 ? .3F : .08F)) continue;
                float loose = far > 1 ? 1.25F : 1, s = size * (far > 1 ? .8F : 1);
                var off = turn.transform(new org.joml.Vector3f(x, y, z).mul(2 * size * loose));
                c.block((pillar ? hash(949, n) < .2F ? net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN : net.minecraft.world.level.block.Blocks.OBSIDIAN
                        : net.minecraft.world.level.block.Blocks.END_STONE).defaultBlockState(), at.add(off.x, off.y, off.z), s, s, s, yaw, tilt, roll);
            }
        }
        for (int i = 0; i < DUST; i++) {
            Vec3 home = new Vec3(hash(961, i) * 22 - 11 + .3 * sin(t * .02F + i), hash(963, i) * 16 - 8, hash(965, i) * 46 - 20);
            if (home.x * home.x + home.y * home.y < 1.2) continue;
            Vec3 at = gone(home, pull, .1F + .5F * hash(967, i));
            if (at == null || at.distanceToSqr(c.camera()) < 1.4) continue;
            float s = .012F + .03F * hash(969, i);
            c.box(at, s, s, s, t * .04F + i, t * .03F + i, i, mix(i % 4 == 0 ? VIOLET : STONE[i % 4], WHITE, .4F * lit), 1);
        }
    }

    /** Where something that floats at {@code home} is once the rift has pulled {@code pull}: it goes ahead of them; null once in. */
    private static Vec3 gone(Vec3 home, float pull, float slow) {
        float k = clamp(pull / slow, 0, 1);
        return k >= 1 ? null : home.lerp(RIFT, Math.pow(k, 2.2));
    }

    // ------------------------------------------------------------------
    // The rift
    // ------------------------------------------------------------------

    /** The line it splits along, at {@code y} (-1 its foot, 1 its head): never quite straight. */
    private static float seam(int row) { return row <= 0 || row >= ROWS ? 0 : (hash(971, row) - .5F) * 1.5F + .5F * sin(row * .8F); }

    private static void rift(Canvas c, float t) {
        float cracked = cracked(t), tall = tall(t), wide = open(t);
        if (cracked <= 0) return;
        float comfort = VisualComfort.reduceFlashing() ? .55F : 1, since = t - OPEN;
        Vec3[] left = new Vec3[ROWS + 1], right = new Vec3[ROWS + 1], inLeft = new Vec3[ROWS + 1], inRight = new Vec3[ROWS + 1], line = new Vec3[ROWS + 1];
        for (int i = 0; i <= ROWS; i++) {
            float y = i * 2F / ROWS - 1, w = WIDE * wide * (1 - (float) Math.pow(Math.abs(y), 1.7)), mid = seam(i) * Math.max(cracked, tall);
            line[i] = RIFT.add(mid, y * HIGH * Math.max(cracked * .85F, tall), 0);
            left[i] = line[i].add(-w * (.7F + .6F * hash(973, i)), 0, 0);
            right[i] = line[i].add(w * (.7F + .6F * hash(975, i)), 0, 0);
            float inner = Math.max(.4F, 1 - .5F / Math.max(.5F, w));
            inLeft[i] = line[i].lerp(left[i], inner);
            inRight[i] = line[i].lerp(right[i], inner);
        }
        if (c.solid() && wide > 0) {
            // What lies through it: nothing but light, the new sky's blue at its edge.
            float[] edge = mix(SKY, WHITE, .3F);
            for (int i = 0; i < ROWS; i++) {
                strip(c, inLeft, inRight, i, WHITE);
                strip(c, left, inLeft, i, edge);
                strip(c, inRight, right, i, edge);
            }
            shards(c, since, tall, false);
        }
        if (!c.glow()) return;
        // The light it lets through, all down its length.
        float leak = Math.max(cracked * .5F * (1 + .15F * sin(t * 1.3F)), wide > 0 ? .6F + .5F * wide : 0);
        for (int i = 1; i < ROWS; i += 2) {
            float mid = 1 - Math.abs(i * 2F / ROWS - 1) * .6F;
            c.glow(line[i].add(0, 0, .3), 7 * leak * mid, SKY, .3F * leak * comfort);
            c.glow(line[i].add(0, 0, .3), 3 * leak * mid, WHITE, .34F * leak * comfort);
        }
        cracks(c, line, cracked, wide);
        if (wide <= 0) return;
        for (Vec3[] rim : new Vec3[][]{left, right}) {
            c.ribbon(rim, .5F, SKY, .8F * comfort, .8F * comfort);
            c.ribbon(rim, .16F, WHITE, 1, 1);
        }
        float pull = pulled(t);
        c.glow(RIFT.add(0, 0, .5), 30 + 40 * pull, WARM, (.26F + .3F * pull) * comfort);
        c.glow(RIFT.add(0, 0, .5), 60, SKY, .13F * comfort);
        // Shafts of it, thrown past them from all down its length.
        for (int i = 0; i < 24; i++) {
            Vec3 from = line[2 + (int) (hash(980, i) * (ROWS - 4))].add(0, 0, -.2);
            float a = hash(981, i) * TWO_PI + since * .006F * (i % 2 == 0 ? 1 : -1), far = (12 + 30 * hash(983, i)) * Math.min(1.2F, tall);
            Vec3 dir = new Vec3(cos(a), .6 * sin(a), -.25 - .9 * hash(985, i)).normalize();
            c.line(from, from.add(dir.scale(far)), .3F + 1.1F * hash(987, i), i % 3 == 0 ? SKY : WARM, .3F * comfort * (.7F + .3F * sin(since * .4F + i)), 0);
        }
        shards(c, since, tall, true);
    }

    /** The band between two edges from row {@code i} to the next. */
    private static void strip(Canvas c, Vec3[] one, Vec3[] two, int i, float[] tint) {
        c.tri(one[i], two[i], two[i + 1], tint, 1, 1, 1);
        c.tri(one[i], two[i + 1], one[i + 1], tint, 1, 1, 1);
    }

    /** The long split, and the cracks running out from it on both sides, forking; each blow runs them all farther. */
    private static void cracks(Canvas c, Vec3[] line, float cracked, float wide) {
        if (wide <= 0) {
            c.ribbon(line, .6F, SKY, .55F, .55F);
            c.ribbon(line, .16F, WHITE, 1, 1);
        }
        for (int i = 0; i < 16; i++) {
            int row = 2 + (int) (hash(1001, i) * (ROWS - 3));
            int side = i % 2 == 0 ? 1 : -1;
            float length = (2.2F + 5.5F * hash(1003, i)) * cracked * (1 + .35F * Math.min(1, wide)), rise = (hash(1005, i) - .5F) * 1.5F;
            Vec3 from = line[row].add(side * wide * WIDE * .5, 0, -.1);
            Vec3[] run = new Vec3[6];
            for (int j = 0; j < 6; j++) {
                float q = j / 5F;
                run[j] = from.add(side * length * q, length * (rise * q + (j == 0 ? 0 : .22F * (hash(1007, i * 9 + j) - .5F))), -.3 * q);
            }
            c.ribbon(run, .34F, SKY, .5F, 0);
            c.ribbon(run, .1F, WHITE, 1, .15F);
            for (int fork = 2; fork <= 4; fork += 2) {
                float up = hash(1009, i * 5 + fork) < .5F ? -1 : 1, far = length * (.2F + .25F * hash(1013, i * 5 + fork));
                Vec3 bent = run[fork].add(side * far * .4, up * far * .5, 0);
                c.ribbon(new Vec3[]{run[fork], bent, bent.add(side * far * .6, up * far * .25, 0)}, .07F, WHITE, .8F, 0);
            }
        }
    }

    /** Pieces of the night it broke through: flung out past them, turning, their edges alight; then drawn back in. */
    private static void shards(Canvas c, float since, float tall, boolean edges) {
        for (int i = 0; i < SHARDS; i++) {
            float a = hash(1021, i) * TWO_PI, r = .2F + .8F * hash(1023, i), life = since / (26 + 16 * hash(1025, i));
            if (life >= 1) continue;
            // A third of them go right by whoever it caught looking the other way.
            boolean by = i % 3 == 0;
            float out = (1 - (float) Math.exp(-since / 7)) * (5 + 13 * hash(1027, i)) * (by ? 4 : 1), size = (.45F + 1.1F * hash(1029, i)) * (1 - life * life);
            Vec3 at = RIFT.add(cos(a) * (WIDE * .5F * r + out * .6), sin(a) * (HIGH * r * tall + out * .3), -out * (.4 + .9 * hash(1031, i))).add(by ? new Vec3(cos(a) * 3, sin(a) * 2, 0) : Vec3.ZERO);
            if (at.distanceToSqr(c.camera()) < 6) continue;
            float spin = since * (.09F + .16F * hash(1033, i)) + i, tip = since * (.07F + .1F * hash(1035, i)) + i * 2;
            Vec3 u = new Vec3(cos(spin), sin(spin) * cos(tip), sin(spin) * sin(tip)), v = new Vec3(-sin(spin) * cos(tip), cos(spin), .4 * sin(tip)).normalize();
            Vec3 p0 = at.add(u.scale(size)), p1 = at.add(v.scale(size * (.5 + .5 * hash(1037, i)))), p2 = at.subtract(u.scale(size * (.4 + .5 * hash(1039, i)))),
                    p3 = at.subtract(v.scale(size * .7));
            if (edges) c.ribbon(new Vec3[]{p0, p1, p2, p3, p0}, .07F, SKY, .9F * (1 - life), .9F * (1 - life));
            else {
                c.tri(p0, p1, p2, NIGHT, 1, 1, 1);
                c.tri(p0, p2, p3, mix(NIGHT, VIOLET, .15F), 1, 1, 1);
            }
        }
    }
}
