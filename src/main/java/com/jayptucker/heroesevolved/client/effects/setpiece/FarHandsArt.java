package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientFarHands;
import com.jayptucker.heroesevolved.client.ClientFarHands.Hands;
import com.jayptucker.heroesevolved.client.ClientFarHands.Shown;
import com.jayptucker.heroesevolved.client.effects.setpiece.FarHandShape.Pose;
import com.jayptucker.heroesevolved.network.FarHandsPayload;
import com.jayptucker.heroesevolved.telekinesis.FarHand.Doing;
import com.jayptucker.heroesevolved.telekinesis.KineticGeometry;
import com.jayptucker.heroesevolved.telekinesis.Uses;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * The hands at a telekinetic's shoulders, and whatever's in them ({@link ClientFarHands} says what that is and what they're doing with it). Where
 * one goes is worked out here from the same numbers as the server's: a sword's edge arrives on the tick it hurts, and a hand's round whoever it's
 * got hold of wherever they are now.
 */
final class FarHandsArt {
    private FarHandsArt() {}
    static boolean live() { return ClientFarHands.live(); }

    /** Whose, now: where their feet are, which way they face, and which of their sides is the right one. */
    private record Owner(Player p, Hands hands, Vec3 feet, Vec3 ahead, Vec3 across, float yaw, float pitch, int right) {}

    static void draw(Canvas c) {
        for (Hands hands : ClientFarHands.all()) {
            if (!(c.level.getEntity(hands.owner) instanceof Player p) || p.isInvisibleTo(Minecraft.getInstance().player)) continue;
            // Only just come up out of the ground, and not by their shoulders yet.
            SetPieceClient.Active wakes = SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.KINETIC_WAKE, hands.owner);
            if (wakes != null && wakes.seed() == hands.owner && wakes.age(c.partial) < KineticArt.WOKEN) continue;
            Vec3 feet = p.getPosition(c.partial);
            float yaw = p.getViewYRot(c.partial);
            Vec3 f = KineticGeometry.ahead(yaw);
            Owner o = new Owner(p, hands, feet, f, across(f), yaw, p.getViewXRot(c.partial), p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1);
            float there = hands.there(c.partial);
            if (hands.spent) { limp(c, o, there); continue; }
            for (Shown h : hands.all) one(c, o, h, there);
            if (c.glow() && there > 0) busy(c, o);
        }
        if (!c.solid()) mark(c);
    }

    /** How much of one there is to see, and how well. */
    private static float seen(int level) { return level >= 20 ? .95F : level >= 10 ? .8F : .55F + .02F * level; }
    private static float arm(int level) { return level >= 20 ? 2 : level >= 10 ? 1 : 0; }

    private static void one(Canvas c, Owner o, Shown h, float there) {
        float age = h.age(c.partial), changed = h.changed(c.partial), side = side(h.slot) * o.right;
        boolean away = h.doing == Doing.AWAY;
        Pose to = away ? h.drawn == null ? null : h.drawn.by(o.feet) : where(c, o, h, age);
        if (to == null) return;
        float in = switch (h.doing) { case TAKES, GUARDS -> 3; case SWINGS, CATCHES, LETS_GO -> 2; case GOES, POURS -> 6; default -> 7; };
        Pose now = h.from == null || away ? to : h.from.by(o.feet).to(to, smooth(0, in, changed));
        if (c.glow()) h.drawn = now.by(o.feet.scale(-1));
        float alpha = there * (h.empty() ? seen(o.hands.level) : Math.max(.8F, seen(o.hands.level)));
        if (away) alpha *= 1 - smooth(0, 3, changed);
        else if (h.from == null) alpha *= smooth(0, 5, changed);
        // Out where they're looking, or a long way behind something: never right in their own eyes.
        double near = now.at().distanceTo(c.camera());
        alpha *= clamp((float) (near - .35 - now.size() * .5) * 2, 0, 1);
        float grip = h.empty() && !h.flag(FarHandsPayload.SECOND) ? 0 : h.doing == Doing.TAKES ? smooth(2, 5, age) : 1;
        if (h.empty() && h.doing == Doing.WAITS && !h.flag(FarHandsPayload.SECOND)) idle(c, o, h, now, side, alpha);
        else FarHandShape.draw(c, now, (int) side, alpha, grip, arm(o.hands.level));
        if (!h.stack.isEmpty() && there > .2F) holds(c, o, h, now, age, there);
    }

    /** By their shoulder with nothing on: they fidget. One of them drums its fingers, and then the other one does. */
    private static void idle(Canvas c, Owner o, Shown h, Pose now, float side, float alpha) {
        float[] fingers = null;
        if (o.hands.level >= 10) {
            float t = (float) (c.now() % 24000) + h.slot * 170, beat = t % 320;
            fingers = new float[4];
            for (int i = 0; i < 4; i++) fingers[i] = .24F + .05F * i + (beat < 60 ? .55F * Math.max(0, sin(beat * .42F - i * .9F)) * fade(beat, 60, 6, 6) : .04F * sin(t * .07F + i));
        }
        FarHandShape.draw(c, now, (int) side, alpha, 0, arm(o.hands.level), fingers, .25F);
    }
    /** They won't come: both of them just hang there. */
    private static void limp(Canvas c, Owner o, float there) {
        float t = o.hands.spent(c.partial), down = smooth(0, 8, t);
        for (int i = 0; i < HANDS; i++) {
            Vec3 at = rest(o.p, o.feet, o.yaw, i).subtract(0, .55 * down, 0);
            float sway = .12F * sin((float) (c.now() % 24000) * .09F + i);
            Vec3 along = new Vec3(o.ahead.x * sway, -1, o.ahead.z * sway).lerp(UP, 1 - down);
            FarHandShape.draw(c, new Pose(at, o.ahead, along.lengthSqr() < .01 ? o.ahead : along, .35F, SIZE * .9F), side(i) * o.right, .5F * seen(o.hands.level) * there, 0, arm(o.hands.level));
        }
    }
    /** While a far one's at work their own fingers are too, a little. */
    private static void busy(Canvas c, Owner o) {
        int n = o.hands.busy();
        if (n == 0) return;
        float k = .26F + .08F * sin((float) (c.now() % 24000) * .5F);
        c.glow(KineticArt.hand(c, o.p, .62), .13F, FarHandShape.PALE, k);
        if (n > 1 && !own(o)) c.glow(com.jayptucker.heroesevolved.motion.BodyAnchors.mainShoulder(o.p, c.partial, false).add(o.p.getViewVector(c.partial).scale(.6)), .13F, FarHandShape.PALE, k);
    }

    // =====================================================================================================
    // Where it is
    // =====================================================================================================

    private static Vec3 middle(Entity e, float partial) { return e.getPosition(partial).add(0, e.getBbHeight() * .5, 0); }

    private static Pose where(Canvas c, Owner o, Shown h, float age) {
        int side = side(h.slot) * o.right;
        Vec3 out = o.across.scale(side);
        if (h.flag(FarHandsPayload.SECOND)) {
            Shown first = o.hands.all.stream().filter(q -> q != h && q.flag(FarHandsPayload.BOTH) && !q.flag(FarHandsPayload.SECOND) && !q.empty()).findFirst().orElse(null);
            if (first == null) return resting(c, o, h);
            if (first.body < 0) return pulls(c, o, first);
            Entity e = c.level.getEntity(first.body);
            return e == null ? resting(c, o, h) : FarHandShape.round(middle(e, c.partial), out, o.ahead, e.getBbWidth(), e.getBbHeight(), .5);
        }
        if (h.body >= 0) {
            Entity e = c.level.getEntity(h.body);
            if (e == null) return resting(c, o, h);
            float shut = h.doing == Doing.TAKES ? .02F + .55F * smooth(1.5F, REACHES + 1, age) : .57F;
            return FarHandShape.round(middle(e, c.partial), out, o.ahead, e.getBbWidth(), e.getBbHeight(), shut);
        }
        if (h.doing == Doing.LETS_GO) { Pose was = h.from == null ? resting(c, o, h) : h.from.by(o.feet); return was.curl(.02F).to(resting(c, o, h), smooth(3, 7, age)); }
        if (h.stack.isEmpty()) return empty(c, o, h, age);
        return holding(c, o, h, age);
    }
    private static Pose resting(Canvas c, Owner o, Shown h) {
        int side = side(h.slot) * o.right;
        Vec3 feet = o.feet, f = o.ahead;
        // A hand they've been lent is at the shoulder of whoever's got it.
        if (h.lent >= 0 && c.level.getEntity(h.lent) instanceof LivingEntity t) {
            f = KineticGeometry.ahead(t.getViewYRot(c.partial));
            Vec3 at = t.getPosition(c.partial).add(across(f).scale(.9)).add(0, t.getBbHeight() * .8, 0);
            return new Pose(at.add(0, .05 * sin((float) (c.now() % 24000) * .08F), 0), f, new Vec3(0, 1, 0), .15F, SIZE * 1.2F);
        }
        Vec3 out = across(f).scale(side);
        float t = (float) (c.now() % 24000) * .08F + h.slot * 2.1F;
        Vec3 at = o.p.isCrouching() ? rest(o.p, feet, o.yaw, h.slot).subtract(0, .1, 0) : rest(o.p, feet, o.yaw, h.slot);
        return new Pose(at.add(0, .045 * sin(t), 0), f.subtract(out.scale(.25)), new Vec3(0, 1, 0).add(out.scale(.14 + .03 * sin(t * .7F))).add(f.scale(.1)), .3F, SIZE);
    }
    private static Pose empty(Canvas c, Owner o, Shown h, float age) {
        Pose rest = resting(c, o, h);
        return switch (h.doing) {
            case CATCHES -> FarHandShape.flat(h.to(c.partial), h.to(c.partial).subtract(h.lent >= 0 && c.level.getEntity(h.lent) != null ? middle(c.level.getEntity(h.lent), c.partial) : o.feet.add(0, 1, 0)), .6).to(rest, smooth(7, 12, age));
            // Out to it, round it, and back.
            case TAKES -> { Vec3 to = h.to(c.partial), way = to.subtract(rest.at()); yield FarHandShape.track(age, new FarHandShape.Key(0, 1, rest), FarHandShape.key(REACHES, REACHES, to, o.ahead, way, .05, .5), new FarHandShape.Key(10, 5, rest)); }
            case GOES -> new Pose(h.to(c.partial), o.ahead, UP, .1F, .6F);
            default -> rest;
        };
    }

    // =====================================================================================================
    // With something in it
    // =====================================================================================================

    /** How a thing's held: up, and with its edge that way. */
    private record Way(Vec3 fist, Vec3 up, Vec3 edge) {}
    private static Vec3 square(Vec3 edge, Vec3 up) { Vec3 e = edge.subtract(up.scale(edge.dot(up))); return e.lengthSqr() < 1e-4 ? across(up) : e.normalize(); }

    private static Vec3 home(Canvas c, Owner o, Shown h) {
        if (h.flag(FarHandsPayload.LEFT)) return h.to(c.partial);
        if (h.lent >= 0) return resting(c, o, h).at();
        Vec3 at = carry(o.p, o.feet, o.yaw, o.pitch, h.slot).add(0, .03 * sin((float) (c.now() % 24000) * .09F + h.slot * 2), 0);
        // In their own eyes it hangs further out: a shield at arm's length was a quarter of the view.
        return own(o) ? at.add(o.ahead.scale(.8)).add(o.across.scale(.75 * side(h.slot) * o.right)).subtract(0, .15, 0) : at;
    }
    private static boolean own(Owner o) { Minecraft mc = Minecraft.getInstance(); return o.p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON; }
    private static Vec3 facing(Canvas c, Owner o, Shown h) { return h.lent >= 0 && c.level.getEntity(h.lent) != null ? KineticGeometry.ahead(c.level.getEntity(h.lent).getViewYRot(c.partial)) : o.ahead; }

    private static Pose holding(Canvas c, Owner o, Shown h, float age) {
        Uses use = Uses.of(h.stack);
        Vec3 home = home(c, o, h), f = facing(c, o, h);
        switch (use) {
            case SHIELD -> {
                Vec3 way = h.doing == Doing.GUARDS ? h.to(c.partial) : f;
                way = way.multiply(1, 0, 1).lengthSqr() < 1e-4 ? f : way.multiply(1, 0, 1).normalize();
                Vec3 at = home;
                if (h.doing == Doing.GUARDS) { Entity who = h.on >= 0 ? c.level.getEntity(h.on) : o.p; at = guard(middle(who == null ? o.p : who, c.partial), way, h.slot); }
                return new Pose(at.subtract(way.scale(.16)), way, UP, .18F, .62F);
            }
            case BUCKET -> {
                boolean pours = h.doing == Doing.POURS;
                float tip = pours ? smooth(1, 5, age) * (1 - smooth(10, 14, age)) : 0;
                Vec3 at = pours ? h.to(c.partial) : home;
                return new Pose(at, f, UP.reverse().lerp(f.reverse().add(0, .4, 0), tip), .8F, .5F);
            }
            case THING, POTION, LIT, VEHICLE -> {
                Vec3 at = h.doing == Doing.GOES ? h.to(c.partial) : h.doing == Doing.TAKES ? took(c, h, home, age) : home;
                return new Pose(at.subtract(0, .16, 0), UP, f, .38F, .5F);
            }
            default -> {
                Way w = way(c, o, h, age, use);
                return FarHandShape.wields(w.fist, w.up, w.edge, .52);
            }
        }
    }
    /** From where it was lying, to where they'll carry it. */
    private static Vec3 took(Canvas c, Shown h, Vec3 home, float age) { return h.to(c.partial).lerp(home, smooth(REACHES, 9, age)); }

    private static Way way(Canvas c, Owner o, Shown h, float age, Uses use) {
        Vec3 home = home(c, o, h), f = facing(c, o, h);
        if (use == Uses.LIGHT) {
            Vec3 at = h.doing == Doing.GOES ? h.to(c.partial) : h.doing == Doing.TAKES ? took(c, h, home, age) : home;
            return new Way(at, UP.add(f.scale(.12)).normalize(), square(f, UP));
        }
        if (use == Uses.BOW) {
            // Held out sideways on to whoever it's for, and the other hand has the string.
            Vec3 aim = o.p.getViewVector(c.partial);
            Vec3 at = home.add(f.scale(.35));
            return new Way(at, square(UP, aim), aim);
        }
        Vec3 up = f.scale(.55).add(0, .84, 0).normalize();
        if (h.doing == Doing.GOES) return new Way(h.to(c.partial), up, square(f, up));
        if (h.doing == Doing.TAKES) return new Way(took(c, h, home, age), up, square(f, up));
        if (h.doing != Doing.SWINGS) return new Way(home, up, square(f, up));
        return swung(c, home, up, h.on >= 0 ? c.level.getEntity(h.on) : null, h.to(c.partial), age, h.slot + (int) (h.age(0) - age), f);
    }
    /** Back over its shoulder on the way there, right through whoever that is as it lands, and home. */
    private static Way swung(Canvas c, Vec3 home, Vec3 rest, Entity on, Vec3 to, float age, int odd, Vec3 f) {
        Vec3 at = on != null ? middle(on, c.partial) : to, way = at.subtract(home).multiply(1, 0, 1);
        Vec3 g = way.lengthSqr() < .01 ? f : way.normalize(), over = UP.scale(.8).add(across(g).scale(.6 * ((odd & 1) == 0 ? 1 : -1)));
        double from = -.7, through = 2.1, turn = age < SWING_HIT - 2.5F ? Mth.lerp(smooth(0, SWING_HIT - 2.5F, age), .58, from) : age < SWING_HIT + 1.5F ? Mth.lerp(smooth(SWING_HIT - 2.5F, SWING_HIT + 1.5F, age), from, through) : Mth.lerp(smooth(SWING_HIT + 3, SWING, age), through, .58);
        Vec3 up = over.scale(Math.cos(turn)).add(g.scale(Math.sin(turn))).normalize(), edge = g.scale(Math.cos(turn)).subtract(over.scale(Math.sin(turn)));
        float back = smooth(SWING_HIT + 3, SWING, age);
        up = up.lerp(rest, back).normalize();
        Vec3 fist = home.lerp(at.subtract(g.scale(.75)).add(0, .1, 0), swingOut(age));
        return new Way(fist, up, square(edge.lerp(f, back), up));
    }
    /** The other hand, on the string. */
    private static Pose pulls(Canvas c, Owner o, Shown bow) {
        Way w = way(c, o, bow, bow.age(c.partial), Uses.BOW);
        Vec3 at = w.fist.subtract(w.edge.scale(.24 + .5 * drawn(bow, c.partial)));
        return new Pose(at.add(w.edge.scale(-.1)), w.edge, w.up.cross(w.edge), .8F, .46F);
    }
    private static float drawn(Shown bow, float partial) { return bow.doing == Doing.PULLS ? smooth(0, DRAW, bow.age(partial)) : 0; }

    /** The thing itself. */
    private static void holds(Canvas c, Owner o, Shown h, Pose now, float age, float there) {
        Uses use = Uses.of(h.stack);
        ItemStack stack = h.stack;
        if (use == Uses.SHIELD) {
            Vec3 way = now.face();
            item(c, stack, now.at().add(way.scale(.13)), way.cross(UP).reverse(), UP, way, 1, .5F, .5F, .5F);
            return;
        }
        if (use == Uses.BUCKET) {
            Vec3 up = now.along().reverse();
            item(c, stack, now.at().subtract(up.scale(.14)), up.cross(now.face()), up, now.face(), .8F, 0, -.35F, 0);
            return;
        }
        if (use == Uses.WEAPON || use == Uses.TOOL || use == Uses.BOW || use == Uses.LIGHT) {
            Vec3 edge = now.face(), up = edge.cross(now.along()).reverse().normalize();
            Vec3 at = now.at().add(edge.scale(.1 * now.size()));
            if (use == Uses.LIGHT) {
                if (stack.getItem() instanceof BlockItem b) block(c, b.getBlock().defaultBlockState(), at.add(up.scale(.2)), h, .85F);
                Vec3 flame = at.add(up.scale(stack.is(Items.TORCH) || stack.is(Items.SOUL_TORCH) || stack.is(Items.REDSTONE_TORCH) ? .38 : .2));
                float[] warm = stack.is(Items.SOUL_TORCH) || stack.is(Items.SOUL_LANTERN) ? rgb(0x7FD8E8) : stack.is(Items.REDSTONE_TORCH) ? rgb(0xE84A30) : rgb(0xFFC070);
                if (c.glow()) { c.glow(flame, .3F, warm, .5F * there); c.glow(flame, 1.5F, warm, .13F * there); }
                Radiance.lamp(c, flame, 6, warm, .3F * there, false, 0, h.slot);
                return;
            }
            boolean flat = stack.is(Items.TRIDENT);
            // A tool's picture has it leaning: its handle's in one corner, and the working end's in the other.
            Vec3 x = up.subtract(edge).scale(Math.sqrt(.5)), y = up.add(edge).scale(Math.sqrt(.5));
            // A bow's leans the same way, and what's held is the middle of the wood.
            float grip = use == Uses.BOW ? .2F : .33F;
            if (c.solid()) c.item(stack, at, turn(x, y, x.cross(y)), use == Uses.BOW ? .9F : 1, new Vector3f(grip, use == Uses.BOW ? -grip : grip, 0), flat ? ItemDisplayContext.FIXED : ItemDisplayContext.NONE, false);
            if (use == Uses.BOW && !c.solid()) string(c, at, up, edge, drawn(h, c.partial), there);
            if (h.doing == Doing.SWINGS && !c.solid()) smear(c, o, h, age, there);
            return;
        }
        // Anything else sits in the palm of it, and now and then it's tossed up and caught.
        float t = (float) (c.now() % 24000) + h.slot * 90, toss = h.doing == Doing.WAITS ? t % 180 : 180, up = toss < 16 ? 4 * (toss / 16) * (1 - toss / 16) * .5F : 0;
        Vec3 at = now.at().add(now.face().scale(.2 + up));
        if (stack.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().isSolidRender(c.level, net.minecraft.core.BlockPos.ZERO)) block(c, b.getBlock().defaultBlockState(), at.add(0, .06, 0), h, .36F);
        else { Vec3 z = now.along().reverse(); item(c, stack, at.add(0, .1, 0), UP.cross(z).normalize(), UP, z, .55F, 0, 0, 0); }
    }
    private static Quaternionf turn(Vec3 x, Vec3 y, Vec3 z) {
        return new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f((float) x.x, (float) x.y, (float) x.z), new Vector3f((float) y.x, (float) y.y, (float) y.z), new Vector3f((float) z.x, (float) z.y, (float) z.z)));
    }
    private static void item(Canvas c, ItemStack stack, Vec3 at, Vec3 x, Vec3 y, Vec3 z, float size, float ox, float oy, float oz) {
        if (!c.solid()) return;
        Vec3 zz = z.normalize(), xx = y.cross(zz).normalize(), yy = zz.cross(xx);
        c.item(stack, at, turn(xx, yy, zz), size, new Vector3f(ox, oy, oz), ItemDisplayContext.NONE, false);
    }
    private static void block(Canvas c, BlockState state, Vec3 at, Shown h, float size) { if (c.solid()) c.block(state, at, size * .5F, size * .5F, size * .5F, h.slot * .6F, 0, 0); }

    /** A bow's string, back as far as it's been pulled, and the arrow on it. */
    private static void string(Canvas c, Vec3 at, Vec3 up, Vec3 aim, float k, float there) {
        Vec3 nock = at.subtract(aim.scale(.24 + .5 * k)), a = at.add(up.scale(.5)).subtract(aim.scale(.24)), b = at.subtract(up.scale(.5)).subtract(aim.scale(.24));
        c.ribbon(new Vec3[]{a, nock, b}, .022F, FarHandShape.BONE, .9F * there, .9F * there);
        if (k > .02F) c.line(nock, at.add(aim.scale(.45)), .035F, FarHandShape.BONE, .95F * there, .95F * there);
    }
    /** Where the end of it has just been. */
    private static void smear(Canvas c, Owner o, Shown h, float age, float there) {
        if (age < 1.5F || age > SWING_HIT + 4) return;
        int n = 9;
        Vec3[] tips = new Vec3[n];
        float[] wide = new float[n], alpha = new float[n];
        float out = 1 - smooth(SWING_HIT + 1, SWING_HIT + 4, age);
        for (int i = 0; i < n; i++) {
            float back = Math.max(.2F, age - (n - 1 - i) * .3F);
            Way w = way(c, o, h, back, Uses.WEAPON);
            tips[i] = w.fist.add(w.up.scale(.75));
            float k = i / (n - 1F);
            wide[i] = .5F * k; alpha[i] = (c.soft() ? .5F : .4F) * k * out * there;
        }
        c.ribbon(tips, wide, FarHandShape.PALE, alpha);
    }

    /** Bone: where the last thing they took is going, if they let go of it now. Only they see it. */
    private static void mark(Canvas c) {
        Player p = Minecraft.getInstance().player;
        Hands hands = p == null ? null : ClientFarHands.of(p);
        if (hands == null || hands.spent || hands.all.stream().allMatch(Shown::empty)) return;
        Vec3 eye = p.getEyePosition(c.partial), look = p.getViewVector(c.partial);
        BlockHitResult hit = c.level.clip(new ClipContext(eye, eye.add(look.scale(GRIP_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) return;
        Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal()), at = hit.getLocation().add(n.scale(.03));
        float far = (float) at.distanceTo(eye), a = smooth(3, 6, far) * .5F;
        if (a <= 0) return;
        float r = .28F + far * .012F;
        c.ring(at, n, r, .05F, 0, TWO_PI, FarHandShape.BONE, a);
        if (c.soft()) c.disc(at, n, r, FarHandShape.BONE, a * .15F, a * .3F);
    }
}
