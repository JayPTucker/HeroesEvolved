package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.Doorway;
import com.jayptucker.heroesevolved.worldwalking.ShopDoor;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingArt.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingShapes.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * The door of Peter's shop, standing where a Worldwalker turned Hiro's hilt ({@code worldwalking/ShopDoor}). The shards in
 * them light and pull: a seam is cut in the air by the lines from chest and arm, and as the hand turns, the seam is turned
 * with it from a slit into a doorway. The pane across it breaks, and the shop's own door is there behind it, posts, lamp-lit
 * glass, bell and all; its leaf swings out on the side it is hung in the shop. What is seen through it is {@code BreachViewClient}'s.
 */
final class WorldwalkingDoorArt {
    private static final float[] LAMP = {1, .76F, .42F}, GOLD = {1, .8F, .3F};
    private static final Set<Piece> AFTER = Set.of(Piece.WW_SHOP_DOOR, Piece.WW_SHOP_SHUT);
    /** The face of the closed leaf, this side of the doorway's middle; and how far round it opens. */
    private static final double FACE = -.2, OPENS = Math.toRadians(98);
    /** Points down each edge of the seam. */
    private static final int EDGE = 20;

    private static final BlockState POST = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), BEAM = POST.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
            LOWER = Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT),
            UPPER = LOWER.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
    private static ItemStack bell;

    private WorldwalkingDoorArt() {}

    /** Where the doorway stands: {@link #at} counts to the left of whoever goes in, up, and in. */
    private record Frame(Vec3 sill, Vec3 in, Vec3 left, float yaw) {
        static Frame of(Active a) {
            Vec3 in = a.facing();
            return new Frame(a.origin(), in, new Vec3(in.z, 0, -in.x), (float) Math.atan2(-in.x, in.z));
        }
        Vec3 at(double x, double y, double z) { return sill.add(left.scale(x)).add(0, y, 0).add(in.scale(z)); }
    }

    static void draw(Canvas c, Active a, float t) {
        Frame f = Frame.of(a);
        boolean whole = a.scale() < ShopDoor.LIGHT;
        switch (a.piece()) {
            case WW_SHOP_KEY -> { if (!SetPieceClient.superseded(a, AFTER, c.tick())) key(c, a, f, t); }
            case WW_SHOP_DOOR -> {
                // Told again every few ticks with the age it has: the last word is the one drawn, and it goes on from the one before.
                if (SetPieceClient.superseded(a, Piece.WW_SHOP_SHUT, c.tick()) || SetPieceClient.retold(a)) return;
                door(c, f, whole, a.seed() + t);
            }
            case WW_SHOP_SHUT -> shut(c, f, whole, t, a.seed());
            default -> {}
        }
    }

    // ---- Turning it

    private static void key(Canvas c, Active a, Frame f, float t) {
        float gone = smooth(Piece.WW_SHOP_KEY.ticks - 12, Piece.WW_SHOP_KEY.ticks - 4, t), there = 1 - gone;
        if (there <= 0) return;
        float cut = easeOut((t - 1) / (KEY_DRAWS - 1)) * there, open = smooth(KEY_TURNS - .5F, KEY_TURNED, t) * there, now = clock(c);
        Entity who = c.level == null ? null : c.level.getEntity(a.seed());
        if (who instanceof LivingEntity body) pull(c, f, body, t, there * (1 - smooth(KEY_TURNED + 2, KEY_TURNED + 8, t)));
        slit(c, f, cut, open, t, there);
        if (!c.glow()) return;
        // Where the hilt goes in, and the turn of it.
        Vec3 lock = f.at(0, 1, FACE - .04);
        float in = smooth(KEY_IN - 1, KEY_IN + 1, t) * there * (1 - .75F * open), flash = Math.max(0, 1 - Math.abs(t - KEY_IN - .5F) / 3) * there, turn = HALF_PI * smooth(KEY_TURNS, KEY_TURNED, t);
        Vec3 bar = f.left().scale(-Math.sin(turn)).add(0, Math.cos(turn), 0).scale(.17 + .1 * open);
        c.ribbon(new Vec3[]{lock.subtract(bar), lock, lock.add(bar)}, new float[]{.01F, .045F, .01F}, WHITE, new float[]{.4F * in, in, .4F * in});
        c.ribbon(new Vec3[]{lock.subtract(bar), lock, lock.add(bar)}, new float[]{.05F, .13F, .05F}, VIOLET, new float[]{.2F * in, .8F * in, .2F * in});
        c.ring(lock, f.in(), .16F + .02F * sin(now * .5F), .035F, 0, TWO_PI, PALE, .6F * in);
        c.glow(lock, .5F + .5F * flash, WHITE, .75F * flash); c.glow(lock, .9F, VIOLET, .45F * in + .4F * flash);
        foot(c, f.at(0, 0, FACE - .1), .9F, .6F * cut);
    }

    /** The shards in the chest and the sword arm light, and lines run from them to the seam and draw tight. */
    private static void pull(Canvas c, Frame f, LivingEntity body, float t, float a) {
        if (c.solid() || a <= .01F) return;
        boolean self = ConjureArt.self(body);
        Vec3 chest = body.getPosition(c.partial).add(0, body.getBbHeight() * (self ? .55 : .7), 0), hand = ConjureArt.hand(c, body, true);
        float tight = smooth(2, KEY_IN, t), shake = .012F * sin(t * 2.7F) * tight;
        for (int i = 0; i < 6; i++) {
            float on = smooth(i * .8F, i * .8F + 3, t) * a;
            if (on <= .01F) continue;
            boolean arm = i % 3 == 1;
            Vec3 from = arm ? hand : chest.add(f.left().scale(.12 * (i - 2.5))).add(0, .07 * (i % 2 == 0 ? 1 : -1), 0), to = f.at(0, .12 + 1.76 * ((i * 3 + 1) % 6) / 5.0, FACE);
            Vec3 slack = from.lerp(to, .5).add(f.left().scale((i % 2 == 0 ? .5 : -.5) * (1 - tight) + shake)).add(0, .35 * (1 - tight), 0);
            float head = unit((t - i * .8F) / 3.2F);
            Vec3[] p = new Vec3[9];
            float[] w = new float[9], thin = new float[9], al = new float[9];
            for (int j = 0; j < 9; j++) {
                float k = head * j / 8F;
                p[j] = bez(from, slack, to, k);
                // Seen from behind your own eyes they start out of sight, not across the whole view.
                float near = smooth(self ? .55F : 0, self ? 1.3F : .2F, (float) p[j].distanceTo(c.camera()));
                w[j] = .05F; thin[j] = .012F; al[j] = on * near * (.55F + .45F * k);
            }
            if (c.soft()) c.ribbon(p, scaled(w, .7F), VIOLET_D, scaled(al, .5F));
            else {
                c.ribbon(p, w, VIOLET, scaled(al, .8F)); c.ribbon(p, thin, WHITE, al);
                float run = (t * .09F + i * .37F) % 1;
                Vec3 g = bez(from, slack, to, run * head);
                c.glow(g, .1F, WHITE, .8F * on * smooth(.6F, 1.4F, (float) g.distanceTo(c.camera())));
                if (!self && !arm) c.glow(from, .22F, VIOLET, .5F * on);
            }
        }
    }

    /**
     * The seam and what it is turned into: {@code cut} of its height is there, and it is {@code open} from a slit (0) to the
     * whole doorway (1), with the air across it bright as a pane.
     */
    private static void slit(Canvas c, Frame f, float cut, float open, float t, float a) {
        if (c.solid() || cut <= .01F) return;
        double p = 2 + 14 * open, wide = .035 * cut + (Doorway.WIDTH - .035) * open;
        Vec3[] l = new Vec3[EDGE + 1], r = new Vec3[EDGE + 1];
        for (int i = 0; i <= EDGE; i++) {
            double v = Math.sin(Math.PI / 2 * (2.0 * i / EDGE - 1)), x = wide * Math.pow(Math.max(0, 1 - Math.pow(Math.abs(v), p)), 1 / p), y = Doorway.HEIGHT * (1 + v * cut);
            l[i] = f.at(x, y, FACE); r[i] = f.at(-x, y, FACE);
        }
        float wait = smooth(KEY_TURNED, KEY_TURNED + 6, t), beat = .85F + .15F * sin(t * .35F);
        if (c.soft()) {
            float pane = a * (.6F - .25F * open) * beat;
            for (int i = 0; i < EDGE; i++) quad(c, l[i], r[i], r[i + 1], l[i + 1], PALE, pane, pane, pane, pane);
            for (Vec3[] e : new Vec3[][]{l, r}) c.ribbon(e, .05F, VIOLET_D, .85F * a, .85F * a);
            return;
        }
        for (Vec3[] e : new Vec3[][]{l, r}) { c.ribbon(e, .11F, VIOLET, .8F * a * beat, .8F * a * beat); c.ribbon(e, .026F, WHITE, a, a); }
        // A light goes across it while nobody has answered; and there is a lamp behind it.
        float sweep = (t * .045F) % 1;
        for (int i = 1; i < EDGE; i++) {
            float k = Math.max(0, 1 - Math.abs(i / (float) EDGE - sweep) * 5) * open * a;
            quad(c, l[i], r[i], r[i + 1], l[i + 1], PALE, .3F * k, .3F * k, .3F * k, .3F * k);
        }
        c.glow(f.at(0, 1.1, FACE + .1), 1.1F, LAMP, .4F * wait * a * beat);
    }

    // ---- Standing

    private static void door(Canvas c, Frame f, boolean whole, float age) {
        float open = (float) leaf(age), come = 1 - smooth(0, 9, age);
        if (whole) {
            frame(c, f, open, clock(c));
            lamp(c, f, open);
        }
        rim(c, f, whole, .55F + .45F * come, clock(c));
        if (come > 0) burst(c, f, age, 5);
    }

    /** The shop's own door and what it hangs in, of the blocks it is made of there. */
    private static void frame(Canvas c, Frame f, float open, float now) {
        if (c.soft()) {
            // The light over the door.
            quad(c, f.at(.5, 2.13, -.1), f.at(-.5, 2.13, -.1), f.at(-.5, 2.5, -.1), f.at(.5, 2.5, -.1), LAMP, .5F, .5F, .5F, .5F);
            return;
        }
        if (!c.solid()) return;
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 2; i++) c.block(POST, f.at(.6 * side, .665 + 1.33 * i, -.1), .1F, .665F, .13F, f.yaw(), 0, 0);
        c.block(BEAM, f.at(0, 2.07, -.1), .5F, .07F, .11F, f.yaw(), 0, 0);
        c.block(BEAM, f.at(0, 2.58, -.1), .5F, .08F, .12F, f.yaw(), 0, 0);
        double turn = open * OPENS, cs = Math.cos(turn), sn = Math.sin(turn), x = .5 - .5 * cs - .5 * sn, z = FACE - .5 * sn + .5 * cs;
        c.block(LOWER, f.at(x, .5, z), .5F, .5F, .5F, f.yaw() + (float) turn, 0, 0);
        c.block(UPPER, f.at(x, 1.5, z), .5F, .5F, .5F, f.yaw() + (float) turn, 0, 0);
        // The bell on its inside, still going.
        if (bell == null) bell = new ItemStack(Items.BELL);
        double bx = -.5, bz = .26, dx = .5 + bx * cs - bz * sn, dz = FACE + bx * sn + bz * cs;
        float ring = .5F * sin(now * 1.1F) * smooth(0, .3F, open) * (1 - smooth(.97F, 1, open));
        c.item(bell, f.at(dx, 1.78, dz), new Quaternionf().rotateY(-f.yaw() - (float) turn).rotateZ(ring), .42F, new Vector3f(0, -.35F, 0), ItemDisplayContext.FIXED, false);
    }

    /** The shop's lamplight, out over the ground before it. */
    private static void lamp(Canvas c, Frame f, float open) {
        if (!c.glow() || open <= .02F) return;
        float a = unit(open) * (.5F - .32F * c.daylight), far = 2.6F;
        Vec3 l = f.at(.5, .03, -.12), r = f.at(-.5, .03, -.12), fl = f.at(1.1, .03, -far), fr = f.at(-1.1, .03, -far);
        quad(c, r, l, fl, fr, LAMP, a, a, 0, 0);
        c.glow(f.at(0, 2.31, -.1), .55F, LAMP, .5F * (1 - .6F * c.daylight));
        c.glow(f.at(0, 1.1, .02), 1, LAMP, .16F * unit(open));
    }

    /** The light it was cut with, still round its edge: round the frame out there, and round the opening itself in the shop, whose wall it is in. */
    private static void rim(Canvas c, Frame f, boolean whole, float a, float now) {
        if (c.solid() || a <= .01F) return;
        double w = whole ? Doorway.WIDTH + .22 : .47, h = whole ? 2.7 : 1.97, z = whole ? -.1 : .05;
        Vec3[] p = {f.at(w, 0, z), f.at(w, h * .5, z), f.at(w, h, z), f.at(0, h, z), f.at(-w, h, z), f.at(-w, h * .5, z), f.at(-w, 0, z)};
        if (c.soft()) { c.ribbon(p, .05F, VIOLET_D, .6F * a, .6F * a); return; }
        float beat = .85F + .15F * sin(now * .31F);
        c.ribbon(p, .15F, VIOLET, .75F * a * beat, .75F * a * beat);
        c.ribbon(p, .03F, WHITE, .8F * a, .8F * a);
        for (int i = 0; i < p.length; i += 2) if (i != 3) c.glow(p[i], .16F, WHITE, .5F * a);
        for (int side = -1; side <= 1; side += 2) foot(c, f.at(w * side, 0, z), .55F, .5F * a);
    }

    /** The pane that was across it, in pieces. */
    private static void burst(Canvas c, Frame f, float age, int seed) {
        Vec3 out = f.in().reverse();
        for (int i = 0; i < 3; i++) shatter(c, f.at(0, .4 + .65 * i, FACE - .06), out, .42F, age, seed + i * 17, BREAKING);
        if (!c.glow()) return;
        c.glow(f.at(0, 1, FACE - .1), 1.7F, WHITE, .6F * (1 - unit(age / 4))); c.glow(f.at(0, 1, FACE - .1), 2.4F, VIOLET, .5F * (1 - unit(age / 9)));
    }

    // ---- Gone

    /** The leaf goes to with a bang, and door and doorway are glass, and then a line, and then nothing. */
    private static void shut(Canvas c, Frame f, boolean whole, float t, int seed) {
        float closing = unit(t / 3), gone = t - 3.5F;
        if (gone < 0) {
            if (whole) frame(c, f, 1 - closing * closing, clock(c));
            // Nothing is behind it any more: the air across it is only bright.
            if (c.soft()) quad(c, f.at(.5, 0, 0), f.at(-.5, 0, 0), f.at(-.5, 2, 0), f.at(.5, 2, 0), PALE, .8F, .8F, .8F, .8F);
            rim(c, f, whole, 1, clock(c));
            return;
        }
        burst(c, f, gone, seed + 90);
        float in = easeOut(gone / 6), a = 1 - smooth(5, 11, gone);
        if (a > .01F) slit(c, f, 1 - .8F * smooth(5, 11, gone), 1 - in, KEY_TURNED, a);
        snap(c, f.at(0, 1, FACE), 1.4F, gone - 9, seed + 3, 1);
    }
}
