package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.client.hole.WoundLayer;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.jayptucker.heroesevolved.endgame.LastCutGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Sylar's last cut (endgame/LastCut; the beats and places are LastCutGeometry's, read by the server too), drawn live
 * from what this client knows of it ({@link LastCutClient}), in one palette: Space-Time's gold for the blink, steel for
 * the blade, a forge's colours as it heats (dull red, orange, white), the burst's white, and blood. The stabber folds out
 * of where they stood and into the spot before him (a rush's streak, for anyone else); the blade is drawn from their
 * fists through his chest and out of his back, its point glinting; held in his hands it heats from the guard out, sparks
 * spitting off it; then it bursts off the hilt: a flash, a ring on the blade's own plane, the blade's pieces flying, most
 * of them into the one who held it (where {@link WoundLayer} keeps them), sparks, smoke and blood. They trail its smoke
 * over backward, and raise the ground's own dust and chips where they come down on it and slide. The light inside him
 * glows through as he cracks.
 */
public final class LastCutArt {
    static final float[] GOLD = Canvas.rgb(0xFFD27A), AMBER = Canvas.rgb(0xE8A43C), PALE = Canvas.rgb(0xFFF4DE),
            STEEL = Canvas.rgb(0xC9D0DA), DULL = Canvas.rgb(0x7A1A10), RED = Canvas.rgb(0xE0331A), ORANGE = Canvas.rgb(0xFF8A2A),
            WHITE = Canvas.rgb(0xFFF7E4), BLOOD = Canvas.rgb(0x6E0B0B), DARK = Canvas.rgb(0x3A0606), VIOLET = Canvas.rgb(0xB18AFF),
            SMOKE = Canvas.rgb(0x4A4440);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** How many pieces the blade bursts into, and how many of them go into the one who held it. */
    static final int PIECES = 16, INTO = 7;

    private LastCutArt() {}

    static boolean live() { return LastCutClient.cut() != null && LastCutClient.t(0) >= -LastCutClient.cut().lead() && LastCutClient.t(0) < LastCutClient.cut().words() + LastCutClient.cut().pair() + 700; }

    static void drawLive(Canvas c) {
        LastCutPayload cut = LastCutClient.cut();
        if (cut == null) return;
        float t = LastCutClient.t(c.partial);
        if (t < -cut.lead()) return;
        Vec3 s = cut.ground(), f = cut.facing();
        float comfort = VisualComfort.reduceFlashing() ? .5F : 1;
        if (cut.lead() == 0 && t < GATHERED && c.glow()) gathering(c, s, t, comfort);
        if (cut.lead() > 0 && t < BLINK_OUT) UndoneArt.draw(c, cut, t + cut.lead(), comfort);
        if (cut.lead() > 0) UndoneArt.later(c, cut, t + cut.lead(), comfort);
        if (cut.stabber() >= 0) {
            crossing(c, cut, t, comfort);
            if (!cut.blade().isEmpty() && t >= THRUST - 2 && t < BLAST) blade(c, cut, s, f, t, comfort);
            // (In slow motion, as LastCutGeometry has it.)
            float since = com.jayptucker.heroesevolved.endgame.LastCutGeometry.burst(t);
            if (since >= 0 && since < 40) burst(c, cut, s, f, since, comfort);
            if (since >= 0 && since < AIRBORNE + 6) wake(c, cut, s, f, since, comfort);
            if (since >= AIRBORNE && t < cut.over()) landing(c, cut, f, since - AIRBORNE, 1 - clamp((t - cut.over() + 30) / 30, 0, 1));
        }
        // The light inside him, through the cracks, until the hole has him.
        Entity sylar = LastCutClient.sylar();
        float beat = cut.cut(t), cracked = cracked(beat);
        if (sylar != null && cracked > 0) GripArt.draw(c, cut, t, beat, sylar.getPosition(c.partial));
        if (sylar != null && cracked > 0 && c.glow()) {
            // (Down on his knee, unless Peter has him up off the ground; and up again for the wave.)
            boolean knee = beat >= KNELT && !cut.company().cast().peter();
            Vec3 chest = sylar.getPosition(c.partial).add(0, knee ? lerp(clamp((t - cut.after() - 6) / 18, 0, 1), .95, 1.25) : 1.25, 0);
            float pulse = .75F + .25F * sin(c.time() * .21F);
            c.glow(chest, .6F + 1.1F * cracked * pulse, VIOLET, .28F * cracked * comfort);
            c.glow(chest, .3F + .4F * cracked, PALE, .22F * cracked * pulse * comfort);
        }
    }

    // ------------------------------------------------------------------
    // Arriving
    // ------------------------------------------------------------------

    /**
     * He has pulled everyone to the island's heart: a clock face on the ground, drawn in to his feet as he comes out of
     * the air over it, and a seam closing behind each of them.
     */
    private static void gathering(Canvas c, Vec3 s, float t, float comfort) {
        float k = clamp(t / DOWN, 0, 1), in = 1 - (1 - k) * (1 - k), fade = 1 - clamp((t - DOWN) / (GATHERED - DOWN), 0, 1);
        float radius = 11 - 9.6F * in;
        Vec3 floor = s.add(0, .06, 0);
        c.ring(floor, UP, radius, .1F, 0, TWO_PI, GOLD, .85F * fade);
        c.ring(floor, UP, radius * .82F, .05F, 0, TWO_PI, AMBER, .6F * fade);
        for (int i = 0; i < 12; i++) c.spoke(floor, UP, i * TWO_PI / 12 - in * 1.4F, radius * .84F, radius * .97F, .07F, PALE, .8F * fade);
        // Its hands, run back to the hour.
        c.spoke(floor, UP, -in * TWO_PI * 1.5F, .1F, radius * .7F, .06F, GOLD, .8F * fade);
        c.spoke(floor, UP, -in * TWO_PI * .25F, .1F, radius * .45F, .09F, GOLD, .8F * fade);
        // (Two ticks in: this client has them where they were put down by then.)
        for (Entity e : LastCutClient.gathered()) seam(c, e.getPosition(c.partial), t - 2, comfort);
    }

    /** Out of where they stood and into the spot before him: a fold of gold for a blink, a streak for a rush. */
    private static void crossing(Canvas c, LastCutPayload cut, float t, float comfort) {
        if (!c.glow() || t < BLINK_OUT - 1 || t > BLINK_IN + 10) return;
        Vec3 from = cut.left(), to = front(cut.ground(), cut.facing());
        if (cut.blink()) {
            seam(c, from, t - BLINK_OUT, comfort);
            seam(c, to, t - (BLINK_IN - 1), comfort);
        } else {
            // The rush: a streak from where they were to him, thinning behind.
            float k = clamp((t - BLINK_OUT) / (BLINK_IN - BLINK_OUT), 0, 1), fade = 1 - clamp((t - BLINK_IN) / 8, 0, 1);
            Vec3 head = from.lerp(to, k);
            for (int i = 0; i < 3; i++) {
                Vec3 lift = new Vec3(0, .5 + .45 * i, 0);
                c.line(from.add(lift), head.add(lift), .12F - .03F * i, PALE, 0, .7F * fade * comfort);
            }
            if (t >= BLINK_IN) c.ring(to.add(0, .05, 0), UP, .4F + 1.6F * (1 - fade), .08F, 0, TWO_PI, PALE, .7F * fade);
        }
    }

    /** A seam of gold the height of a body that splits open and shuts, a clock-face ring on the ground under it. */
    static void seam(Canvas c, Vec3 at, float age, float comfort) {
        if (!c.glow() || age < 0 || age > 10) return;
        float open = sin(clamp(age / 10, 0, 1) * PI);
        c.line(at.add(0, .05, 0), at.add(0, 2.05, 0), .04F + .38F * open, GOLD, .9F * open * comfort, .9F * open * comfort);
        c.line(at.add(0, .3, 0), at.add(0, 1.8, 0), .02F + .12F * open, WHITE, open * comfort, open * comfort);
        c.ring(at.add(0, .04, 0), UP, .5F + .7F * open, .05F, 0, TWO_PI, AMBER, .8F * open);
        for (int i = 0; i < 12; i++) c.spoke(at.add(0, .04, 0), UP, i * TWO_PI / 12 + age * .2F, .9F + .4F * open, 1.05F + .5F * open, .04F, GOLD, .7F * open);
        c.glow(at.add(0, 1, 0), 1.4F * open, GOLD, .45F * open * comfort);
    }

    // ------------------------------------------------------------------
    // The blade
    // ------------------------------------------------------------------

    /** The blade from their fists through his chest, glinting out of his back, heating in his hands. */
    private static void blade(Canvas c, LastCutPayload cut, Vec3 s, Vec3 f, float t, float comfort) {
        Vec3 along = along(f);
        // (Their fists are put on it wherever it is: BodyMotion, by LastCutClient.fists.)
        Vec3 grip = grip(s, f, t);
        steel(c, cut, s, f, t);
        if (!c.glow()) return;
        Vec3 tip = grip.add(along.scale(BLADE));
        // The point out of his back as it goes in.
        float gleam = Math.max(0, 1 - abs(t - THRUST - 1) / 6);
        if (gleam > 0) {
            c.glow(tip, .5F + .5F * gleam, WHITE, .8F * gleam * comfort);
            c.line(tip.subtract(along.scale(.25)), tip.add(along.scale(.06)), .05F, WHITE, 0, gleam * comfort);
        }
        float heat = heat(t);
        if (heat <= 0) return;
        // Heating from where his hands hold it, out to the guard and the point: dull red, orange, white.
        float[] col = heat < .5F ? Canvas.mix(DULL, RED, heat * 2) : heat < .85F ? Canvas.mix(RED, ORANGE, (heat - .5F) / .35F)
                : Canvas.mix(ORANGE, WHITE, (heat - .85F) / .15F);
        Vec3 from = grip.add(along.scale(.12));
        c.line(from, tip, .06F + .04F * heat, col, .5F + .5F * heat, (.3F + .7F * heat) * heat);
        c.line(from, tip, .02F + .03F * heat, heat > .7F ? WHITE : ORANGE, heat * comfort, heat * .6F * comfort);
        Vec3 mid = from.lerp(tip, .45);
        c.glow(mid, .35F + .9F * heat, col, .5F * heat * comfort);
        // Sparks spitting off it as it nears the burst.
        if (heat > .45F) {
            int tick = (int) t;
            for (int i = 0; i < 4; i++) {
                float h = Canvas.hash(tick * 7 + i, 4401), life = (t - tick) + Canvas.hash(tick * 7 + i, 4403) * .4F;
                if (h > heat) continue;
                Vec3 on = from.lerp(tip, Canvas.hash(tick * 7 + i, 4405));
                Vec3 dir = new Vec3(Canvas.hash(i, tick) - .5, .3 + Canvas.hash(i + 9, tick), Canvas.hash(i + 3, tick) - .5).normalize();
                c.line(on.add(dir.scale(.05 + life * .3)), on.add(dir.scale(.2 + life * .5)), .025F, ORANGE, heat * comfort, 0);
            }
        }
    }

    /** The blade itself in him, for him standing at {@code s} and whoever holds it out along {@code f}. */
    static void steel(Canvas c, LastCutPayload cut, Vec3 s, Vec3 f, float t) { steel(c, cut.blade(), grip(s, f, t), along(f), f.cross(UP).normalize()); }
    /** {@code blade} held at {@code grip}, its point {@code along} from there, flat to whoever looks at it along {@code across}. */
    static void steel(Canvas c, net.minecraft.world.item.ItemStack blade, Vec3 grip, Vec3 along, Vec3 across) {
        if (!c.solid() || blade.isEmpty()) return;
        boolean hiro = blade.is(ModItems.HIRO_SWORD.get());
        // Up its own length is along the blade, and its broad side to the lens, whichever way they stand.
        Vec3 edge = across.cross(along);
        Quaternionf turn = new Quaternionf().setFromNormalized(new org.joml.Matrix3f(across.toVector3f(), along.toVector3f(), edge.toVector3f()));
        if (hiro) {
            // Its own model with its grip in the fists, as held (client/effects/intro/LastDayCinematic.sword), edge down.
            c.item(blade, grip, turn, .9F * .9375F, new Vector3f(0, .5F - 3 / 16F, 0), ItemDisplayContext.NONE, false);
        } else {
            // A flat sword's blade runs corner to corner across its picture: turned so that line is the blade.
            turn.rotateY(PI / 2).rotateZ(PI / 4);
            c.item(blade, grip, turn, .85F, new Vector3f(.5F - 3.5F / 16, .5F - 3.5F / 16, 0), ItemDisplayContext.NONE, false);
        }
    }

    // ------------------------------------------------------------------
    // The burst
    // ------------------------------------------------------------------

    /** It bursts off the hilt, {@code age} ticks ago. */
    private static void burst(Canvas c, LastCutPayload cut, Vec3 s, Vec3 f, float age, float comfort) {
        Vec3 along = along(f), at = snap(s, f);
        float fade = 1 - clamp(age / 14, 0, 1);
        if (c.glow()) {
            // The flash is over in a blink even slowed; what is left of it stays clear of the ground, where a wide glow
            // held for a second showed a straight edge.
            float flash = 1 - clamp(age / 1.6F, 0, 1);
            if (flash > 0) c.glow(at, 1 + 2.5F * flash, WHITE, flash * comfort);
            c.glow(at, .3F + .6F * fade, WHITE, fade * fade * comfort);
            c.glow(at, .95F, ORANGE, .55F * fade * comfort);
            // A ring on the blade's own plane, and one flat on the ground under it.
            float k = clamp(age / 9, 0, 1);
            c.ring(at, along, .3F + 3.6F * (1 - (1 - k) * (1 - k)), .1F * (1 - k) + .02F, 0, TWO_PI, PALE, (1 - k) * comfort);
            c.ring(s.add(0, .06, 0), UP, 1 + 5 * k, .08F * (1 - k), 0, TWO_PI, ORANGE, .6F * (1 - k) * comfort);
            // Sparks out of it in every direction.
            for (int i = 0; i < 22; i++) {
                Vec3 dir = new Vec3(Canvas.hash(i, 5101) - .5, Canvas.hash(i, 5103) - .35, Canvas.hash(i, 5105) - .5).normalize();
                float sp = .35F + .5F * Canvas.hash(i, 5107), life = 1 - clamp(age / (6 + 8 * Canvas.hash(i, 5109)), 0, 1);
                if (life <= 0) continue;
                Vec3 head = at.add(dir.scale(sp * age)).add(0, -.02 * age * age, 0);
                c.line(head.subtract(dir.scale(.25 + .3 * life)), head, .03F, Canvas.mix(ORANGE, WHITE, life), 0, life * comfort);
            }
        }
        if (c.soft() && age < 30) {
            // Smoke off the burst, rising and spreading, on the side away from his face.
            for (int i = 0; i < 4; i++) {
                float k = clamp(age / 30, 0, 1);
                Vec3 p = at.add(f.scale(.2 + .9 * k)).add((Canvas.hash(i, 5201) - .5) * 1.4 * k, .3 + 1.2 * k, (Canvas.hash(i, 5203) - .5) * 1.4 * k);
                c.cloud(p, .25F + .45F * k, .2F + .35F * k, .25F + .45F * k, i, k, .3F * (1 - k), Shades.smoke(c, SMOKE, 0));
            }
        }
        Entity held = LastCutClient.stabber();
        Vec3 into = held != null ? held.getPosition(c.partial).add(0, 1.1, 0).subtract(f.scale(.12)) : at.add(f.scale(2));
        // The blade's pieces: most into the one who held it, in two ticks; the rest thrown out and falling, cooling.
        for (int i = 0; i < PIECES; i++) {
            float len = .12F + .2F * Canvas.hash(i, 5301);
            Vec3 p, dir;
            if (i < INTO) {
                float k = clamp(age / 2, 0, 1);
                if (k >= 1) continue;
                Vec3 to = into.add((Canvas.hash(i, 5303) - .5) * .35, (Canvas.hash(i, 5305) - .5) * .5, (Canvas.hash(i, 5307) - .5) * .35);
                Vec3 start = at.add(along.scale(.1 + .4 * Canvas.hash(i, 5309)));
                p = start.lerp(to, k);
                dir = to.subtract(start).normalize();
            } else {
                Vec3 out = new Vec3(Canvas.hash(i, 5311) - .5, Canvas.hash(i, 5313) * .8, Canvas.hash(i, 5315) - .5).normalize();
                float sp = .18F + .2F * Canvas.hash(i, 5317);
                p = at.add(out.scale(sp * age)).add(0, -.04 * age * age, 0);
                if (p.y < s.y + .05) p = new Vec3(p.x, s.y + .05, p.z);
                dir = new Vec3(Math.cos(age * .4 + i), Math.sin(age * .3 + i * 2), Math.sin(age * .4 + i)).normalize();
            }
            float hot = 1 - clamp(age / 24, 0, 1);
            if (c.solid()) c.shard(p.subtract(dir.scale(len / 2)), p.add(dir.scale(len / 2)), .035F, 3, age * .3F + i, STEEL, 1);
            if (c.glow() && hot > 0) c.line(p.subtract(dir.scale(len / 2)), p.add(dir.scale(len / 2)), .05F, ORANGE, hot * .8F * comfort, hot * .8F * comfort);
        }
        // Blood from them as the pieces go in, thrown back with them.
        if ((c.solid() || c.soft()) && age >= 1 && age < 12) {
            for (int i = 0; i < 10; i++) {
                float k = (age - 1) / 11;
                Vec3 out = f.scale(.6 + .5 * Canvas.hash(i, 5401)).add((Canvas.hash(i, 5403) - .5) * .8, .2 + .4 * Canvas.hash(i, 5405), (Canvas.hash(i, 5407) - .5) * .8);
                Vec3 p = into.add(out.scale(k * 1.6)).add(0, -.9 * k * k, 0);
                float size = .03F + .03F * Canvas.hash(i, 5409);
                if (c.solid()) c.box(p, size, size, size, i, age * .2F, i * .5F, i % 3 == 0 ? DARK : BLOOD, 1);
            }
        }
    }

    // ------------------------------------------------------------------
    // The one it throws
    // ------------------------------------------------------------------

    /** How far behind them, in ticks, the smoke off their chest still hangs, and how many puffs of it there are. */
    private static final float TRAIL = 5.5F;
    private static final int PUFFS = 9;

    /** Smoke and cooling sparks off the steel in their chest, strung out along the way they were thrown. */
    private static void wake(Canvas c, LastCutPayload cut, Vec3 s, Vec3 f, float age, float comfort) {
        Vec3 from = front(s, f);
        float gone = 1 - clamp((age - AIRBORNE) / 6, 0, 1);
        if (c.soft()) {
            for (int i = 0; i < PUFFS; i++) {
                // Each puff is left where they were when it came off them, and swells and thins there.
                float old = (i + .5F) * TRAIL / PUFFS, then = age - old;
                if (then <= .4F || then > AIRBORNE) continue;
                float k = old / TRAIL, size = .1F + .22F * k;
                Vec3 p = flying(from, cut.down(), then).add((Canvas.hash(i, 5501) - .5) * .3, .1 * old * .4, (Canvas.hash(i, 5503) - .5) * .3);
                c.cloud(p, size, size, size, i, k + i, .34F * (1 - k) * gone, Shades.smoke(c, SMOKE, .5F * (1 - k)));
            }
        }
        if (c.glow() && age < AIRBORNE) {
            // Three streaks of it, hot at the body.
            for (int i = 0; i < 3; i++) {
                float back = 1.1F + .5F * i, hot = 1 - clamp(age / AIRBORNE, 0, 1);
                Vec3 off = new Vec3((Canvas.hash(i, 5511) - .5) * .35, (Canvas.hash(i, 5513) - .5) * .4, (Canvas.hash(i, 5515) - .5) * .35);
                Vec3 head = flying(from, cut.down(), age).add(off), tail = flying(from, cut.down(), Math.max(0, age - back)).add(off);
                c.line(tail, head, .035F, Canvas.mix(RED, ORANGE, hot), 0, (.25F + .55F * hot) * comfort);
            }
        }
    }

    /** Where their chest is {@code age} ticks of their own into the throw. */
    private static Vec3 flying(Vec3 from, Vec3 down, float age) { return com.jayptucker.heroesevolved.endgame.LastCutGeometry.flown(from, down, age).add(0, 1, 0); }

    /** The ground they come down on, {@code age} ticks ago: dust thrown out from under them, chips of it kicked on ahead, a furrow behind them that stays. */
    private static void landing(Canvas c, LastCutPayload cut, Vec3 f, float age, float left) {
        Vec3 down = cut.down(), land = cut.land(), across = f.cross(UP).normalize();
        net.minecraft.core.BlockPos under = net.minecraft.core.BlockPos.containing(down.x, down.y - .1, down.z);
        int ground = c.level.getBlockState(under).getMapColor(c.level, under).col;
        // (Nothing under them after all: the island's own pale stone.)
        float[] base = ground == 0 ? Canvas.rgb(0xD9D7A0) : Canvas.rgb(ground), dust = Canvas.mix(base, WHITE, .25F);
        // Their shoulders are a body's length on from their feet; that is what hits, and what digs.
        Vec3 hit = down.add(f.scale(.75)), now = slid(down, land, age).add(f.scale(.75));
        if (c.soft()) {
            float k = clamp(age / 16, 0, 1), out = 1 - (1 - k) * (1 - k);
            if (k < 1) for (int i = 0; i < 12; i++) {
                float a = i * TWO_PI / 12 + Canvas.hash(i, 5601), r = .3F + (.9F + .7F * Canvas.hash(i, 5603)) * out, size = .14F + .3F * out;
                Vec3 p = hit.add(f.scale(cos(a) * r + .5 * out)).add(across.scale(sin(a) * r)).add(0, .1 + .28 * out * Canvas.hash(i, 5605), 0);
                c.cloud(p, size, size * .7F, size, i, k * .6F + i, .5F * (1 - k), Shades.smoke(c, dust, 0));
            }
            // And rolled up on both sides of them all the way along the slide.
            for (int i = 0; i < 8; i++) {
                float at = 1 + i * 1.3F, since = age - at;
                if (since < 0 || since > 14 || down.distanceToSqr(land) < .2) continue;
                float j = since / 14, size = .1F + .24F * j;
                Vec3 p = slid(down, land, at).add(f.scale(.75)).add(across.scale((i % 2 == 0 ? 1 : -1) * (.3 + .5 * j))).add(0, .08 + .3 * j, 0);
                c.cloud(p, size, size * .75F, size, i + 20, j + i, .42F * (1 - j), Shades.smoke(c, dust, 0));
            }
            // The furrow: three scuffs of darker ground from where they hit to where they lie.
            if (left > 0 && down.distanceToSqr(land) > .2) for (int i = -1; i <= 1; i++) {
                Vec3 side = across.scale(i * .17 + .03 * i * i), half = across.scale(i == 0 ? .07 : .045), up = new Vec3(0, .015, 0);
                Vec3 a = hit.add(side).add(up).add(f.scale(.12 * i * i)), b = now.add(side).add(up);
                float[] scuff = Canvas.mix(base, SMOKE, .65F);
                c.tri(a, b.add(half), b.subtract(half), scuff, 0, .5F * left, .5F * left);
            }
        }
        if (c.solid() && age < 22) {
            // Chips of it, on ahead and out to the sides, tumbling, then lying there until they are gone.
            for (int i = 0; i < 14; i++) {
                float sp = .1F + .16F * Canvas.hash(i, 5611), side = (Canvas.hash(i, 5613) - .5F) * .2F, rise = .14F + .16F * Canvas.hash(i, 5615);
                float land1 = rise / .022F, fly = Math.min(age, land1), size = (.03F + .035F * Canvas.hash(i, 5617)) * (1 - clamp((age - 16) / 6, 0, 1));
                Vec3 p = hit.add(f.scale(sp * fly)).add(across.scale(side * fly)).add(0, .04 + rise * fly - .022 * fly * fly, 0);
                c.box(p, size, size, size, i + fly * .5F, i * 2 + fly * .7F, fly * .3F, i % 3 == 0 ? Canvas.mix(base, SMOKE, .35F) : base, 1);
            }
        }
        if (c.glow() && age < 7) {
            float k = age / 7;
            c.ring(hit.add(0, .05, 0), UP, .4F + 1.9F * (1 - (1 - k) * (1 - k)), .07F * (1 - k) + .01F, 0, TWO_PI, dust, .5F * (1 - k));
        }
    }
}
