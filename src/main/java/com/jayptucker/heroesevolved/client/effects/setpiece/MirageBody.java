package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientAirWalk;
import com.jayptucker.heroesevolved.client.ClientLies;
import com.jayptucker.heroesevolved.client.ClientLies.Told;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.aged.AgedTiles;
import com.jayptucker.heroesevolved.client.effects.setpiece.LieSkin.Beast;
import com.jayptucker.heroesevolved.client.effects.setpiece.LieSkin.Pool;
import com.jayptucker.heroesevolved.client.effects.setpiece.LieSkin.Shown;
import com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.Box;
import com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.Cut;
import com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.Stand;
import com.jayptucker.heroesevolved.mirage.AirPath;
import com.jayptucker.heroesevolved.mirage.MirageGeometry;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.*;
import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * What lasts as long as the server says it does: every lie that is out ({@link ClientLies}), as its own side sees it (sliced,
 * wavering, standing in a pool of sky) or as a foe does (just a wolf); the Mirage's own body, whose slices never quite
 * line up ({@link #sliced}); and the ground that goes on past its edge ({@link ClientAirWalk}).
 */
public final class MirageBody {
    private MirageBody() {}

    static boolean live() { return ClientLies.any() || ClientReserves.any("mirage") || !ClientAirWalk.friends().isEmpty(); }

    /** The game's own models and blocks asked for in the solid pass: they draw through render types of their own, after its mesh. */
    private static final List<BodyCopies.Drawing> SKINS = new ArrayList<>();

    static void drawLive(Canvas c) {
        float t = clock(c);
        if (c.solid()) SKINS.clear();
        for (Told l : List.copyOf(ClientLies.all())) {
            if (l.at(c.partial).distanceToSqr(c.camera()) > 110 * 110) continue;
            lie(c, l, t);
        }
        for (Held held : ClientReserves.drawn("mirage")) if (c.level.getEntity(held.entity) instanceof LivingEntity body && body.isAlive() && !body.isSpectator() && !body.isInvisible() && !ConjureArt.self(body) && body.position().distanceToSqr(c.camera()) < 64 * 64) bearer(c, held, body, t);
        walked(c, t);
        if (c.solid() && !SKINS.isEmpty()) {
            List<BodyCopies.Drawing> all = List.copyOf(SKINS);
            BodyCopies.figure((pose, buffers) -> { for (BodyCopies.Drawing d : all) d.draw(pose, buffers); });
        }
    }

    // =====================================================================================================
    // Lies
    // =====================================================================================================

    private static void lie(Canvas c, Told l, float t) {
        switch (l.shape) {
            case WOLF -> { for (int i = 0; i < (l.is(PACK) ? 3 : 1); i++) wolf(c, l, i, t); }
            case DOG -> wolf(c, l, 0, t);
            case CATTLE -> cattle(c, l, t);
            case WINGS -> wings(c, l, t);
            case HISS, STEPPING -> { if (l.ours()) heard(c, l.at(c.partial), l.shape == Shape.HISS ? .9 : 1.7, l.age(c.partial), t, sure(c, l), left(c, l)); gathers(c, l, l.at(c.partial), l.shape == Shape.HISS ? 1.6 : 2.4); }
            case RUDE -> { if (l.ours() && l.on() instanceof LivingEntity on) heard(c, l.body(c.partial).add(0, on.getBbHeight() * .5 + .25, 0), .5, l.age(c.partial), t, sure(c, l), left(c, l)); }
            case SNAKE -> snake(c, l, t);
            case ANVIL -> anvil(c, l, t);
            case BLAME -> blame(c, l, t);
            case ARROW -> arrow(c, l, t);
            case GIANT -> giant(c, l, t);
            case HAND -> hand(c, l, t);
            case PIT -> pit(c, l, t);
            case DOOR -> door(c, l, t);
            case WALL, HOUSE, HILL, GROUND, OASIS, IMAGE -> built(c, l, t);
            case LAVA -> lava(c, l, t);
            case TOWN -> town(c, l, t);
        }
        if (l.mine() && l.is(DRIVEN) && !l.gone() && !c.solid() && c.level.getEntity(l.owner) instanceof LivingEntity me && l.shape != Shape.HOUSE) {
            // The look it is driven by.
            Vec3 from = me.getEyePosition(c.partial).subtract(0, .25, 0), to = l.at(c.partial).add(0, .6, 0);
            for (int i = 0; i < 9; i++) { float u = (i / 9F + t * .012F) % 1, k = Mth.sin(Mth.PI * u); slit(c, from.lerp(to, u).add(0, .7 * k, 0), .2 + .16 * k, .055, mix(DAWN, ROSE, sure(c, l)), .75F * k * smooth(.08F, .25F, u)); }
        }
    }

    /** 0 to 1: how sure they are of it, for the colours; whole once it's true. */
    private static float sure(Canvas c, Told l) { return l.trueFor(c.partial) >= 0 ? 1 : unit(l.belief(c.partial) / STEPS); }
    /** How much of it is still here once it has gone. */
    private static float left(Canvas c, Told l) { float g = l.gone(c.partial); return g < 0 ? 1 : 1 - smooth(8, 24, g); }

    /** How its slices stand ({@link MirageShapes#stand}). */
    private static Stand stance(Canvas c, Told l, Vec3 at, double high, double slice) {
        Stand o = new Stand();
        float age = l.age(c.partial), gone = l.gone(c.partial);
        o.high = high; o.slice = slice; o.side = side(c, at);
        o.theirs = !l.ours(); o.belief = l.ours() ? sure(c, l) : 1; o.truth = l.ours() ? l.trueFor(c.partial) : -1;
        o.made = age < 22 ? age : -1;
        if (gone >= 0) { if ((l.how & LiePayload.TAKEN) != 0) o.back = gone; else o.gone = gone; }
        return o;
    }
    /** What lies under it: the pool, for those who know; its shadow, for everybody, once it is true. */
    private static void under(Canvas c, Told l, Vec3 at, double wide, double deep, float lay, double shade, float t) {
        float age = l.age(c.partial), gone = l.gone(c.partial), tr = l.trueFor(c.partial), b = sure(c, l);
        float here = smooth(0, 7, age) * (gone < 0 ? 1 : 1 - smooth(12, 27, gone));
        if (l.ours() || gone >= 0) {
            float k = l.ours() ? 1 : .6F * smooth(0, 4, gone), grow = (.4F + .6F * here) * (gone > 0 ? 1 + .03F * gone : 1);
            pool(c, at, wide * grow, deep * grow, here * k, t, gone < 0 ? b : b * (1 - smooth(0, 9, gone)), lay);
        }
        if (tr >= 0) shadow(c, at, shade * (2.2 - 1.2 * smooth(0, 7, tr)), smooth(0, 6, tr) * (gone < 0 ? 1 : 1 - smooth(0, 5, gone)));
        if (l.is(SHADED) && tr < 0) shadow(c, at, shade, .8F * here);
    }
    private static Pool pooled(Canvas c, Told l, Vec3 at, double wide, double deep, float lay, float t) {
        float gone = l.gone(c.partial);
        return !l.ours() ? null : Pool.of(c, at, wide, deep, lay, smooth(4, 12, l.age(c.partial)) * (gone < 0 ? 1 : 1 - smooth(0, 4, gone)), t);
    }
    /** Where the word has been said and the thing is only a sound: its shadow, and something starting to be there. */
    private static void gathers(Canvas c, Told l, Vec3 at, double r) {
        float tr = l.trueFor(c.partial);
        if (tr < 0 || l.gone()) return;
        float k = smooth(0, SHADOW, tr) * (1 - smooth(SHADOW, SHADOW + 3, tr));
        shadow(c, at, r * (1.5 - .5 * smooth(0, SHADOW, tr)), k);
        flash(c, at.add(0, .5, 0), .5 + .1 * tr, WARM, .5F * k);
    }

    // ---- Beasts

    private static ResourceLocation coat(Canvas c, Told l) {
        if (l.kept instanceof ResourceLocation coat) return coat;
        ResourceLocation coat = LieSkin.coat(c.level, l.at(1));
        l.kept = coat;
        return coat;
    }
    /** One beast, whole: under it, its own model cut, and what glows at the cuts. */
    private static void beast(Canvas c, Told l, Beast b, ResourceLocation coat, double high, double wide, double deep, float t, double ground) {
        Vec3 foot = new Vec3(b.at().x, ground, b.at().z);
        under(c, l, foot, wide, deep, b.yaw(), Math.max(wide, deep) * .62, t);
        if (c.soft()) return;
        Stand o = stance(c, l, b.at(), high, .1 * b.size());
        o.amp = .1 * Math.sqrt(b.size()); o.spread = .8 * b.size(); o.part = .8 * b.size();
        Cut[] cuts = stand(o, t);
        float light = EntropyShapes.light(c, b.at().add(0, .5, 0));
        edges(c, LieSkin.boxes(b), b.at().y, o.slice, cuts, light);
        if (!c.solid()) return;
        Pool pool = pooled(c, l, foot, wide, deep, b.yaw(), t);
        SKINS.add((pose, buffers) -> LieSkin.beast(c, b, coat, cuts, o.slice, pool, pose, buffers));
    }

    private static void wolf(Canvas c, Told l, int i, float t) {
        float size = l.is(BIG) ? 2.5F : 1.35F, yaw = l.yaw(c.partial), tr = l.trueFor(c.partial), age = l.age(c.partial);
        Vec3 at = l.at(c.partial).add(packed(i, yaw));
        if (i > 0) at = new Vec3(at.x, EntropyShapes.floor(c, at.add(0, .6, 0), 3), at.z);
        double ground = at.y;
        double pace = l.pace();
        float gait = unit((float) (pace / .22)), run = (float) (l.trod(c.partial) * 2.6 / size) + i * 1.7F;
        float crouch = Mth.lerp(gait, .45F + .3F * sure(c, l) + .08F * Mth.sin(t * .12F + i), .25F), tip = 0, shake = .06F * Mth.sin(t * .16F + i * 2);
        if (l.shape == Shape.DOG) { crouch = .12F + .3F * unit(l.belief(c.partial)); shake *= 1.6F; }
        // Its one true bite: it springs at whoever is nearest, hangs on by its teeth, and drops back.
        if (tr >= 0 && l.to() instanceof LivingEntity prey) {
            Vec3 p = prey.getPosition(c.partial), back = at.subtract(p).multiply(1, 0, 1);
            back = back.lengthSqr() < .01 ? ahead(yaw).scale(-1) : back.normalize();
            if (i > 0) back = back.yRot(i == 1 ? .9F : -.9F);
            Vec3 end = p.add(back.scale(.55 * size + prey.getBbWidth() * .5));
            float k = unit((tr - SHADOW + 5) / 5), off = unit((tr - SHADOW - 6) / 7);
            double high = Math.min(.9, prey.getBbHeight() * .28);
            if (tr < SHADOW) { crouch = Mth.lerp(smooth(0, 3, tr), crouch, 1); at = at.lerp(end, k).add(0, high * Math.sin(Math.PI * .62 * k), 0); }
            else { at = end.lerp(at, smooth(10, 16, tr - SHADOW) * .4).add(0, high * .95 * (1 - off * off), 0); crouch = .25F + .4F * smooth(12, 18, tr - SHADOW); shake = tr < SHADOW + 9 ? .3F * Mth.sin(tr * 1.4F) : shake; }
            yaw = Mth.rotLerp(smooth(0, 3, tr), yaw, MirageShapes.yaw(p.subtract(at)));
            tip = tr < SHADOW - 5 ? 0 : .5F * (1 - off) * Math.min(1, k * 2);
            gait = tr >= SHADOW - 5 && off < 1 ? 1 - off : 0; run = 1.3F;
        }
        if (age < 12) crouch = Math.max(crouch, .7F * (1 - age / 12));
        beast(c, l, new Beast(false, at, yaw, size, run, gait, crouch, tip, shake), coat(c, l), 1.05 * size, .6 * size, .85 * size, t, ground);
    }

    private static void cattle(Canvas c, Told l, float t) {
        float yaw = l.yaw(c.partial), tr = l.trueFor(c.partial), gait = unit((float) (l.pace() / .2) + .25F);
        Vec3 middle = l.at(c.partial);
        for (int i = 0; i < HERD; i++) {
            Vec3 at = middle.add(herd(i, yaw)), low = new Vec3(at.x, EntropyShapes.floor(c, at.add(0, 1.4, 0), 4), at.z);
            if (Math.abs(low.y - middle.y) > 2.6) low = new Vec3(at.x, middle.y, at.z);
            float run = (float) (l.trod(c.partial) * 2.1) + i * 1.3F, size = .92F + .22F * hash(l.seed, i);
            Vec3 hop = low.add(0, .1 * Math.abs(Mth.sin(run * .5F)) * gait, 0);
            beast(c, l, new Beast(true, hop, yaw + 5 * Mth.sin(i * 2.1F + t * .08F), size, run, gait, .6F + .3F * hash(l.seed + 1, i) + (tr >= 0 ? .2F : 0), 0, .05F * Mth.sin(run)), LieSkin.HIDE, 1.5 * size, .65, 1.05, t, low.y);
        }
        // The dust they'd raise: a lie raises none, so this is only for those who know they are running, and for everyone once it's so.
        if (c.soft() && (l.ours() || tr >= 0) && !l.gone()) for (int i = 0; i < 14; i++) {
            float e = (t * .9F + i * 4.3F) % 22;
            Vec3 p = middle.add(ahead(yaw).scale(-2.2 - .16 * e - i % 5 * .5)).add(right(ahead(yaw)).scale((i % 2 == 0 ? -1 : 1) * (.8 + i % 4 * .8)));
            c.glow(p.add(0, .25 + .05 * e, 0), .5F + .07F * e, DIRT, (tr >= 0 ? .34F : .16F) * (1 - e / 22) * gait);
        }
    }

    private static void wings(Canvas c, Told l, float t) {
        float age = l.age(c.partial), tr = l.trueFor(c.partial), yaw = l.yaw(c.partial), flap = .22F + .42F * Mth.sin(t * .36F), claws = 0, tip = 0;
        Vec3 over = l.at(c.partial), at = swoop(over, yaw, Math.min(age, SWOOP * 1.9)), ahead = ahead(yaw);
        if (tr >= 0 && l.to() instanceof LivingEntity prey) {
            // It has a shadow now, and it only wants the one.
            Vec3 from = swoop(over, yaw, age - tr), end = prey.getPosition(0).add(0, prey.getBbHeight() + .5, 0);
            Vec3 way = norm(end.subtract(from).multiply(1, 0, 1));
            if (tr < SHADOW) at = from.lerp(end, easeIn(tr / SHADOW) * .4 + .6 * tr / SHADOW);
            else { float e = tr - SHADOW; at = over(l, end).add(way.scale(.5 * e)).add(0, 4.6 * easeOut(e / 22), 0); }
            if (tr < SHADOW) l.kept = end;
            yaw = Mth.rotLerp(smooth(0, 4, tr), yaw, MirageShapes.yaw(way)); claws = smooth(2, 7, tr); tip = tr > SHADOW ? .3F : -.2F; flap = .2F + .6F * Mth.sin(t * .6F);
        } else if (age > SWOOP * .5) tip = .25F;
        double floor = EntropyShapes.floor(c, new Vec3(at.x, Math.min(at.y, over.y + 2), at.z), 8);
        under(c, l, new Vec3(at.x, floor, at.z), 1.7, 1.2, yaw, 1.6, t);
        Stand o = stance(c, l, at, 2.4, .17);
        o.climb = 3; o.spread = 1.6; o.part = 1.6;
        cut(c, MirageThings.wings(at, yaw, 2.6, flap, claws, tip), at.y - .9, o.slice, stand(o, t), EntropyShapes.light(c, at), false, null);
    }
    private static Vec3 over(Told l, Vec3 at) { return l.kept instanceof Vec3 was ? was : at; }

    // ---- On a body

    /** The arm they strike with, from the shoulder to the hand: a player's own, or where most things that stand on two legs keep one. */
    private static Vec3[] arm(Canvas c, LivingEntity body) {
        BodyTrace.follow(body);
        BodyTrace.Limbs limbs = BodyTrace.of(body);
        if (limbs != null) return new Vec3[]{limbs.shoulder[0], limbs.hand[0]};
        float yaw = Mth.rotLerp(c.partial, body.yBodyRotO, body.yBodyRot);
        Vec3 at = body.getPosition(c.partial), f = ahead(yaw), s = right(f);
        double h = body.getBbHeight(), w = body.getBbWidth() * .5;
        Vec3 shoulder = at.add(0, h * .72, 0).add(s.scale(w * 1.05));
        return new Vec3[]{shoulder, shoulder.add(f.scale(h * .33)).add(0, -h * .05, 0)};
    }
    private static void snake(Canvas c, Told l, float t) {
        if (!(l.on() instanceof LivingEntity on) || c.soft()) return;
        Vec3[] arm = arm(c, on);
        float tr = l.trueFor(c.partial), jaw = tr >= 0 ? smooth(2, 7, tr) : .5F + .5F * Mth.sin(t * .5F);
        Vec3 face = on.getEyePosition(c.partial), low = arm[0].y < arm[1].y ? arm[0] : arm[1];
        if (tr > SHADOW - 3) face = face.lerp(arm[1], .3 * Mth.sin(tr));
        Stand o = stance(c, l, arm[1], 1.3, .07);
        o.amp = .05; o.spread = .5; o.part = .5;
        cut(c, MirageThings.snake(arm[0], arm[1], face, t, jaw, .1 + .09 * Math.min(1.4, on.getBbWidth())), low.y - .25, o.slice, stand(o, t), EntropyShapes.light(c, arm[1]), false, null);
    }
    /** Over somebody's head, on nothing. Said to be true, it comes down. */
    private static void anvil(Canvas c, Told l, float t) {
        Vec3 at = l.at(c.partial);
        float tr = l.trueFor(c.partial), age = l.age(c.partial);
        double up = tr < 0 ? 3.4 + .06 * Math.sin(t * .1) : 3.4 * (1 - easeIn(tr / SHADOW));
        under(c, l, at, .75, .75, 0, .6, t);
        Vec3 p = at.add(0, up, 0);
        Stand o = stance(c, l, p, 1, .1);
        o.spread = .7;
        cut(c, MirageThings.anvil(p, l.yaw(c.partial)), p.y, o.slice, stand(o, t), EntropyShapes.light(c, p), false, null);
        if (l.ours() && tr < 0) slit(c, p.add(0, 1.15, 0), .3, .06, SAND, .5F * smooth(4, 12, age) * left(c, l));
    }

    /** An arm that never moved, striking somebody it never struck. Only its maker's side sees the slices; the rest saw it happen. */
    private static void blame(Canvas c, Told l, float t) {
        if (!l.ours() || !(l.on() instanceof LivingEntity on)) return;
        Entity to = l.to();
        float age = l.age(c.partial), tr = l.trueFor(c.partial), b = sure(c, l), gone = l.gone(c.partial), k = smooth(0, 6, age) * (gone < 0 ? 1 : 1 - smooth(0, 8, gone));
        if (k <= .02F) return;
        Vec3 shoulder = arm(c, on)[0], mark = to == null ? shoulder.add(ahead(on.getYRot())) : to.getPosition(c.partial).add(0, to.getBbHeight() * .7, 0);
        // It draws back, and goes, over and over, for as long as anybody is telling it.
        float turn = tr >= 0 ? tr : age < 14 ? age - 3 : (age - 14) % 34, hit = SHADOW, wind = smooth(0, 5, turn), go = smooth(hit - 3, hit, turn), back = smooth(hit + 3, hit + 12, turn);
        Vec3 aim = norm(mark.subtract(shoulder)), up = norm(UP.scale(1.1).subtract(aim.scale(.35))), d = norm(aim.scale(.35 + .65 * go).add(up.scale((wind - go) * 1.4)).add(0, -.5 * (1 - wind) - .4 * back, 0));
        double reach = on.getBbHeight() * .36, w = Math.max(.1, on.getBbWidth() * .17);
        List<Box> boxes = new ArrayList<>();
        double[] m = along(d);
        float[] cloth = mix(SAND, on.getType() == net.minecraft.world.entity.EntityType.PLAYER ? rgb(0x8A7B66) : rgb(0x7D8A5C), .55F);
        MirageThings.add(boxes, shoulder.add(d.scale(reach * .5)), reach * .5, w, w, m, cloth); MirageThings.add(boxes, shoulder.add(d.scale(reach * 1.12)), w * 1.1, w * 1.08, w * 1.08, m, MirageThings.times(cloth, 1.2F));
        Stand o = stance(c, l, shoulder, 1.4, .075);
        o.amp = .085; o.made = -1; o.gone = -1; o.belief = b;
        Cut[] cuts = stand(o, t * 1.3F);
        for (int i = 0; i < cuts.length; i++) { double q = (i % 2 == 0 ? -1 : 1) * .8 * (1 - k); cuts[i].x += o.side.x * q; cuts[i].z += o.side.z * q; cuts[i].share = Math.max(cuts[i].share, .18F * (1 - b)); cuts[i].alpha = k; if (tr < 0) cuts[i].cap = .5F; }
        cut(c, boxes, shoulder.y - .7, o.slice, cuts, EntropyShapes.light(c, shoulder), false, null);
        if (turn > hit - 1 && turn < hit + 11 && to != null) struck(c, mark.subtract(aim.scale(.3)), aim, turn - hit + 1, said(b), 1);
    }

    /** An arrow nobody shot, in somebody it never hit. Everybody sees that. */
    private static void arrow(Canvas c, Told l, float t) {
        if (!(l.on() instanceof LivingEntity on)) return;
        float age = l.age(c.partial), tr = l.trueFor(c.partial), come = unit(age / 5);
        Vec3 in = on.getPosition(c.partial).add(0, on.getBbHeight() * .68, 0), from = l.to() == null ? in.add(ahead(on.getYRot()).scale(6)).add(0, 3, 0) : l.to().getPosition(c.partial).add(0, l.to().getBbHeight() * .8, 0);
        Vec3 way = norm(in.subtract(from).multiply(1, .6, 1).subtract(0, .25, 0)), at = in.subtract(way.scale(on.getBbWidth() * .3 + 7 * (1 - come)));
        if (come >= 1) at = at.add(0, .02 * Math.exp(-.3 * (age - 5)) * Math.sin(age * 2.6), 0);
        Stand o = stance(c, l, at, .5, .05);
        o.amp = .05; o.spread = .3; o.part = .3; o.made = -1;
        cut(c, MirageThings.arrow(at, way, rgb(0x8A6A3F)), at.y - .2, o.slice, stand(o, t), EntropyShapes.light(c, at), false, null);
        if (l.ours() && age < 26) struck(c, in, way, age - 5, said(sure(c, l)), .8F);
        if (tr >= 0) flash(c, at, .4, ROSE, .6F * (1 - smooth(0, 10, tr)));
    }

    // ---- The giant

    private static void giant(Canvas c, Told l, float t) {
        float age = l.age(c.partial), gone = l.gone(c.partial), tr = l.trueFor(c.partial), yaw = l.yaw(c.partial), b = sure(c, l);
        double tall = MirageGeometry.tall(l.state), k = tall / 2.5, high = tall;
        Vec3 at = l.at(c.partial);
        float show = tr >= 0 ? 1 : (float) shown(Math.max(0, l.belief(c.partial))) * smooth(0, 9, age), here = unit(show * 4) * (gone < 0 ? 1 : 1 - smooth(8, 22, gone));
        // Under a roof there is only as much of it as there's room for.
        float room = l.way.y > .5 ? unit((float) (l.way.y / tall)) : 1;
        if (show <= .01F || gone > 26) return;
        if (l.ours() || gone >= 0) pool(c, at, .3 * k * (.4 + .6 * here), .3 * k * (.4 + .6 * here), here * (l.ours() ? 1 : .6F), t, b, yaw);
        if (tr >= 0) {
            Vec3 stamp = MirageGeometry.stamp(at, yaw, l.state);
            shadow(c, stamp, MirageGeometry.boot(l.state) * (1.6 - .6 * smooth(0, SHADOW, tr)), smooth(0, 6, tr) * (1 - smooth(0, 6, gone)));
            shadow(c, at, .22 * k, .7F * smooth(0, 6, tr) * (1 - smooth(0, 6, gone)));
        }
        MirageThings.Stance s = new MirageThings.Stance();
        double going = unit((float) (l.pace() / .05)), walk = l.trod(c.partial) / MirageGeometry.stride(l.state) * Math.PI;
        s.legR = .5 * Math.sin(walk) * going; s.legL = -s.legR; s.kneeR = .5 * Math.max(0, Math.cos(walk)) * going; s.kneeL = .5 * Math.max(0, -Math.cos(walk)) * going;
        s.lean = .1 + .03 * Math.sin(t * .06) + .05 * going; s.look = .38 + .06 * Math.sin(t * .045); s.spreadR = .3 + .04 * Math.sin(t * .07); s.spreadL = .3 - .04 * Math.sin(t * .07);
        s.raiseR = .15 - .35 * Math.sin(walk) * going; s.raiseL = .15 + .35 * Math.sin(walk) * going;
        if (tr >= 0) {
            // The boot goes up; and it comes down.
            double up = smooth(0, 4.5F, tr) * (1 - smooth(5, SHADOW, tr)), down = smooth(5, SHADOW, tr);
            s.legR = 1.15 * up + .48 * down; s.kneeR = 1.1 * up + .1 * down; s.legL = -.12 * down; s.kneeL = 0;
            s.raiseR = .5 * up + .3 * down; s.raiseL = .5 * up + .3 * down; s.spreadR = .5 + .5 * up; s.spreadL = .5 + .5 * up; s.lean = -.08 * up + .24 * down; s.look = .55;
        }
        if (c.soft()) { if (tr < 0 && gone < 0) haze(c, l, at, show, room, k, high, t); return; }
        double slice = .055 * k;
        int n = (int) Math.ceil(high / slice) + 3, most = (int) (n * room);
        Vec3 side = side(c, at);
        Cut[] cuts = new Cut[n];
        for (int i = 0; i < n; i++) {
            Cut q = cuts[i] = new Cut();
            float u = (i + .5F) / n, w = tr >= 0 ? 0 : smooth(show - .13F, show + .02F, u);
            if (u > show + .02F && tr < 0 || i > most) continue;
            q.there = true; q.alpha = 1; q.tint = l.ours() ? said(b) : DAWN;
            double off = .07 * k * w * waver(i, t);
            q.x = side.x * off; q.z = side.z * off; q.share = (l.ours() ? .24F : .3F) * w; q.cap = w > .04F ? .5F : 0;
            if (gone >= 0) {
                double e = Math.max(0, gone - 1 - (1 - u) * 5), y = u * high, drop = Math.min(y, .006 * high * e * e), apart = (i % 2 == 0 ? -1 : 1) * easeOut(gone / 10) * k * (.1 + .22 * hash(17, i));
                if (drop >= y - .02 && gone > 4) { q.there = false; continue; }
                q.x = side.x * apart; q.z = side.z * apart; q.y = -drop; q.cap = .5F; q.share = .3F * smooth(0, 6, gone); q.tint = mix(ROSE, SAND, smooth(0, 6, gone));
            } else if (tr >= 0 && tr < 12) { float e = (u * 9 - tr * 1.6F + 1) / 1.6F; q.glow = .5F * (float) Math.exp(-e * e) + .1F * fade(tr, 12, 1, 8); }
        }
        cut(c, MirageThings.giant(at, yaw, k, s), at.y, slice, cuts, EntropyShapes.light(c, at.add(0, 2, 0)), false, null);
        if (tr < 0 && gone < 0) haze(c, l, at, show, room, k, high, t);
    }
    /** Above as much of it as they believe, there's only hot air. */
    private static void haze(Canvas c, Told l, Vec3 at, float show, float room, double k, double high, float t) {
        if (show < .97F && show < room) heat(c, at.add(0, high * show - .1 * k, 0), .34 * k, .34 * k, .9F, t, l.ours() ? mix(DAWN, SAND, .3F) : DAWN, 7);
    }

    private static void hand(Canvas c, Told l, float t) {
        float tr = l.trueFor(c.partial), age = l.age(c.partial), gone = l.gone(c.partial), b = sure(c, l);
        Vec3 at = l.at(c.partial);
        double k = l.is(LONG) ? 11 : 8.5, up = tr < 0 ? hangs(b * STEPS, age) + .12 * Math.sin(t * .09) : (5.5 - 2.2) * (1 - easeIn(tr / SHADOW));
        under(c, l, at, 2.2, 2.2, l.yaw(c.partial), 2.6, t);
        // Where it isn't true yet, the way out is still drawn: it only presses on the ground it will come down on.
        if (tr < 0 && gone < 0 && !c.solid()) c.ring(at.add(0, .05, 0), 2.6F, .14F, l.ours() ? said(b) : DAWN, (c.soft() ? .4F : .22F) * smooth(4, 12, age));
        Vec3 p = at.add(0, up, 0);
        Stand o = stance(c, l, p, .9 * k, .05 * k);
        o.amp = .03 * k; o.spread = .3 * k; o.part = .3 * k; o.climb = 10;
        Cut[] cuts = stand(o, t);
        // Its sleeve goes up into nothing.
        for (int i = 0; i < cuts.length; i++) { float u = i / (float) cuts.length; if (u > .72F) { double w = .05 * k * smooth(.72F, 1, u) * waver(i, t); cuts[i].x += o.side.x * w; cuts[i].z += o.side.z * w; cuts[i].share = Math.max(cuts[i].share, .5F * smooth(.72F, 1, u)); } }
        if (cuts.length > 0) cuts[cuts.length - 1].there = false;
        cut(c, MirageThings.hand(p, l.yaw(c.partial), k, tr < 0 ? .12F : -.05F), p.y - .02, o.slice, cuts, EntropyShapes.light(c, p), false, null);
        if (gone < 0) heat(c, p.subtract(ahead(l.yaw(c.partial)).scale(.7 * k)).add(0, .62 * k, 0), .2 * k, .25 * k, .7F, t, DAWN, 5);
    }

    // ---- Pictures made of blocks

    private static final class Picture { final LiePayload.Blocks of; final Shown shown; final Vec3 low, high; final List<Box> boxes = new ArrayList<>(), water = new ArrayList<>();
        Picture(Canvas c, LiePayload.Blocks of) {
            this.of = of;
            Map<BlockPos, BlockState> all = new HashMap<>();
            double x0 = 1e9, y0 = 1e9, z0 = 1e9, x1 = -1e9, y1 = -1e9, z1 = -1e9;
            for (int i = 0; i < of.places().size(); i++) {
                BlockPos at = of.corner().offset(of.places().get(i));
                BlockState s = of.states().get(i);
                all.put(at, s);
                x0 = Math.min(x0, at.getX()); y0 = Math.min(y0, at.getY()); z0 = Math.min(z0, at.getZ()); x1 = Math.max(x1, at.getX() + 1); y1 = Math.max(y1, at.getY() + 1); z1 = Math.max(z1, at.getZ() + 1);
                Vec3 mid = Vec3.atCenterOf(at);
                if (!s.getFluidState().isEmpty()) water.add(new Box(mid.x, mid.y, mid.z, .5, .5, .5, null, rgb(0x3F62C4)));
                else if (!s.isAir()) boxes.add(new Box(mid.x, mid.y, mid.z, .5, .5, .5, null, rgb(AgedTiles.colour(s, at))));
            }
            shown = new Shown(c.level, all); low = new Vec3(x0, y0, z0); high = new Vec3(x1, y1, z1);
        }
        boolean holds(Vec3 p) { return p.x > low.x && p.y > low.y - .5 && p.z > low.z && p.x < high.x && p.y < high.y && p.z < high.z; }
    }
    private static Picture picture(Canvas c, Told l) {
        if (l.kept instanceof Picture p && p.of == l.blocks) return p;
        Picture p = new Picture(c, l.blocks);
        l.kept = p;
        return p;
    }

    private static void built(Canvas c, Told l, float t) {
        if (l.blocks.places().isEmpty()) return;
        Picture p = picture(c, l);
        float age = l.age(c.partial), tr = l.trueFor(c.partial), gone = l.gone(c.partial), b = sure(c, l);
        Vec3 mid = p.low.add(p.high).scale(.5), foot = new Vec3(mid.x, l.at(c.partial).y, mid.z);
        double high = p.high.y - p.low.y, half = Math.max(p.high.x - p.low.x, p.high.z - p.low.z) * .5;
        boolean flat = l.shape == Shape.GROUND || l.shape == Shape.OASIS;
        if (!flat) {
            boolean alongX = p.high.x - p.low.x >= p.high.z - p.low.z;
            double thin = Math.min(p.high.x - p.low.x, p.high.z - p.low.z) * .5;
            under(c, l, foot, half + .5, thin + .45, alongX ? 0 : 90, half * .9, t);
        } else if (l.ours() && l.shape == Shape.GROUND) pool(c, new Vec3(mid.x, p.high.y, mid.z), half + .3, half + .3, .5F * left(c, l) * smooth(0, 7, age), t, b, 0);
        Stand o = stance(c, l, mid, high, high > 1.5 ? .34 : .25);
        o.spread = 2; o.amp = .16; o.climb = 8; o.slide = 7; o.part = 1.6;
        Cut[] cuts = stand(o, t);
        // Its own side can always see past it. Once it stands there for good, it is as solid to them, from outside.
        boolean clear = l.ours() && gone < 0 && (tr < 0 || p.holds(c.camera()));
        if (l.shape == Shape.WALL && tr >= 0 && gone < 0) { falling(c, l, p, tr, t); return; }
        if (c.solid()) {
            Pool pool = flat || p.shown.blocks.size() > 60 ? null : pooled(c, l, foot, half + .4, 1.4, 0, t);
            boolean still = age >= 22 && gone < 0 && (!l.ours() || tr >= 12);
            SKINS.add((pose, buffers) -> LieSkin.blocks(c, p.shown, still ? null : cuts, o.slice, clear ? tr >= 0 ? .5F : .42F : 0, pool, pose, buffers));
        } else if (l.ours()) cut(c, p.boxes, p.low.y, o.slice, cuts, 1, true, null);
        for (Box w : p.water) water(c, w, l, smooth(3, 12, age) * left(c, l), t);
        // The level they believe it up to, drawn once across its face.
        if (c.glow() && clear && b > .02F && b < 1 && !flat) heat(c, foot.add(0, b * high, 0), half, .12, .5F, t, ROSE, 1);
    }
    /** A wall come true goes over on whoever there are more of. */
    private static void falling(Canvas c, Told l, Picture p, float tr, float t) {
        Vec3 way = l.way.lengthSqr() < .01 ? ahead(l.yaw(c.partial)) : norm(l.way), foot = new Vec3((p.low.x + p.high.x) * .5, p.low.y, (p.low.z + p.high.z) * .5).add(way.scale(.5));
        float lean = 1.52F * easeIn((tr - 1) / (SHADOW - 1)) - (tr > SHADOW ? .05F * Mth.sin((tr - SHADOW) * 1.2F) * Math.max(0, 1 - (tr - SHADOW) / 8) : 0);
        float yaw = MirageShapes.yaw(way);
        if (!c.solid()) return;
        double cos = Math.cos(lean), sin = Math.sin(lean);
        for (var e : p.shown.blocks.entrySet()) {
            Vec3 d = Vec3.atCenterOf(e.getKey()).subtract(foot);
            double along = d.dot(way), up = d.y, a = along * cos + up * sin, h = up * cos - along * sin;
            Vec3 at = foot.add(d.subtract(way.scale(along)).subtract(0, up, 0)).add(way.scale(a)).add(0, Math.max(h, .5 * Math.abs(cos)), 0);
            c.block(e.getValue(), at, .5F, .5F, .5F, (float) Math.toRadians(yaw), lean, 0);
        }
    }
    private static void water(Canvas c, Box w, Told l, float k, float t) {
        if (c.solid() || k <= .01F) return;
        double y = w.y() + .44;
        Vec3 a = new Vec3(w.x() - .5, y, w.z() - .5), b = a.add(1, 0, 0), d = a.add(1, 0, 1), e = a.add(0, 0, 1);
        float ripple = .5F + .5F * Mth.sin((float) (w.x() * 1.7 + w.z() * 1.1) + t * .12F);
        float[] col = c.soft() ? mix(rgb(0x2F57B8), rgb(0x6C9BE8), .35F * ripple) : WHITE;
        float al = (c.soft() ? l.ours() ? .55F : .8F : .05F + .08F * ripple) * k;
        c.tri(a, b, d, col, al, al, al); c.tri(a, d, e, col, al, al, al);
    }

    // ---- A pit, and a doorway

    private static final float[] SOIL = rgb(0x6E4E34), ROCK = rgb(0x6F6C69);

    private static void pit(Canvas c, Told l, float t) {
        float age = l.age(c.partial), gone = l.gone(c.partial), tr = l.trueFor(c.partial), b = sure(c, l);
        Vec3 at = l.at(c.partial);
        double wide = PIT + .7;
        if (l.ours() || gone >= 0) pool(c, at.add(0, .02, 0), wide, wide, .5F * smooth(0, 7, age) * left(c, l) * (l.ours() ? 1 : .6F), t, b, 0);
        // It opens from the middle, and closes the same way.
        double r = (PIT + .8) * easeOut(age / 9) * (gone < 0 ? 1 : 1 - smooth(0, 10, gone));
        if (c.glow() || r < .3 || (l.ours() && tr < 0 && gone < 0) == c.solid()) return;
        Map<Integer, Set<Long>> levels = new HashMap<>();
        for (BlockPos place : l.blocks.places()) { BlockPos p = l.blocks.corner().offset(place); levels.computeIfAbsent(p.getY(), y -> new HashSet<>()).add(BlockPos.asLong(p.getX(), 0, p.getZ())); }
        for (var level : levels.entrySet()) {
            Vec3 o = new Vec3(at.x, level.getKey() + 1, at.z);
            LieHole hole = new LieHole(c, o, new Vec3(1, 0, 0), new Vec3(0, 0, 1), UP);
            if (!hole.seen()) continue;
            hole.alpha = c.solid() ? 1 : .62F; hole.lift = c.solid() ? .012 : .05;
            Set<Long> cells = level.getValue();
            for (long cell : cells) {
                double u0 = BlockPos.getX(cell) - o.x, v0 = BlockPos.getZ(cell) - o.z, u1 = u0 + 1, v1 = v0 + 1;
                if (l.ours() && tr < 0) { double w = .08 * waver((float) v0, t) * (1 - b); u0 += w; u1 += w; }
                u0 = Math.max(u0, -r); u1 = Math.min(u1, r); v0 = Math.max(v0, -r); v1 = Math.min(v1, r);
                if (u1 > u0 && v1 > v0) hole.open.add(new double[]{u0, v0, u1, v1});
            }
            int fine = at.distanceToSqr(c.camera()) > 16 * 16 ? 2 : 4, deep = 5;
            double q = 1.0 / fine;
            float light = EntropyShapes.light(c, at.add(0, .5, 0));
            // Floor first, then its walls: from any one place none of them hides another.
            for (long cell : cells) {
                double u = BlockPos.getX(cell) - o.x, v = BlockPos.getZ(cell) - o.z;
                hole.face(u, v, deep, u + 1, v, deep, u + 1, v + 1, deep, u, v + 1, deep, new float[]{.03F, .025F, .03F});
            }
            for (long cell : cells) for (Direction side : Direction.Plane.HORIZONTAL) {
                int x = BlockPos.getX(cell), z = BlockPos.getZ(cell);
                if (cells.contains(BlockPos.asLong(x + side.getStepX(), 0, z + side.getStepZ()))) continue;
                boolean alongU = side.getAxis() == Direction.Axis.X;
                double wall = alongU ? x - o.x + (side.getStepX() > 0 ? 1 : 0) : z - o.z + (side.getStepZ() > 0 ? 1 : 0), run = alongU ? z - o.z : x - o.x;
                if (!hole.faces(alongU, wall, alongU ? -side.getStepX() : -side.getStepZ())) continue;
                for (int j = 0; j < deep * fine; j++) for (int i = 0; i < fine; i++) {
                    double d0 = j * q, d1 = d0 + q, a0 = run + i * q, a1 = a0 + q;
                    int seed = x * 31 + z * 17 + side.ordinal() * 7 + (int) d0 * 131;
                    float shade = (float) Math.pow(1 - d0 / (deep + .4), 1.5) * light * (alongU ? .72F : .86F) * (.82F + .34F * hash(seed, i * 16 + j));
                    float[] col = MirageThings.times(d0 < 2.2 + hash(seed, 99) ? SOIL : ROCK, shade);
                    if (alongU) hole.face(wall, a0, d0, wall, a1, d0, wall, a1, d1, wall, a0, d1, col); else hole.face(a0, wall, d0, a1, wall, d0, a1, wall, d1, a0, wall, d1, col);
                }
            }
        }
    }

    private static void door(Canvas c, Told l, float t) {
        float age = l.age(c.partial), gone = l.gone(c.partial), k = smooth(0, 7, age) * (gone < 0 ? 1 : 1 - smooth(0, 9, gone)), b = sure(c, l);
        if (k <= .02F) return;
        Vec3 out = ahead(l.yaw(c.partial)), across = right(out), at = l.at(c.partial).subtract(out.scale(.5));
        boolean solid = !l.ours() && gone < 0 && age > 7;
        LieHole hole = new LieHole(c, at, across, UP, out);
        if (hole.seen() && !c.glow() && c.solid() == solid) {
            hole.alpha = solid ? 1 : .88F * k; hole.lift = .015;
            for (int i = 0; i < 8; i++) { double w = l.ours() ? .07 * waver(i, t) * (1 - b) : 0; hole.open.add(new double[]{-.44 * k + w, i * .25, .44 * k + w, i * .25 + .25}); }
            float light = EntropyShapes.light(c, at.add(out.scale(.5)).add(0, 1, 0));
            float[] boards = rgb(0x9A7B4A), stone = rgb(0x77736E), lamp = {1, .84F, .56F};
            double deep = 5;
            hole.face(-.5, 0, deep, .5, 0, deep, .5, 2, deep, -.5, 2, deep, new float[]{.62F, .46F, .26F});
            hole.face(-.22, .5, deep - .01, .22, .5, deep - .01, .22, 1.25, deep - .01, -.22, 1.25, deep - .01, lamp);
            for (int j = 0; j < deep * 4; j++) {
                double d0 = j * .25, d1 = d0 + .25;
                // It is lit from its far end, so it draws the eye in.
                float lit = Math.max(light * (1 - .3F * (float) d0), .28F + .62F * (float) (d0 / deep));
                for (int i = 0; i < 4; i++) {
                    double a0 = -.5 + i * .25, a1 = a0 + .25;
                    hole.face(a0, 0, d0, a1, 0, d0, a1, 0, d1, a0, 0, d1, MirageThings.times(boards, lit * (.8F + .3F * hash(j, i))));
                    hole.face(a0, 2, d0, a1, 2, d0, a1, 2, d1, a0, 2, d1, MirageThings.times(stone, lit * .5F));
                }
                for (int i = 0; i < 8; i++) for (int s = -1; s <= 1; s += 2) if (hole.faces(true, s * .5, -s)) hole.face(s * .5, i * .25, d0, s * .5, i * .25 + .25, d0, s * .5, i * .25 + .25, d1, s * .5, i * .25, d1, MirageThings.times(i < 3 ? stone : boards, lit * .74F * (.8F + .3F * hash(j * 9 + s, i))));
            }
        }
        // The frame it's painted with.
        double[] m = MirageThings.turned(l.yaw(c.partial));
        float[] post = rgb(0x5B4327);
        List<Box> frame = new ArrayList<>();
        for (int s = -1; s <= 1; s += 2) MirageThings.add(frame, at.add(across.scale(s * .47)).add(0, 1, 0), .03, 1, .05, m, post);
        MirageThings.add(frame, at.add(0, 1.97, 0), .03, .05, .52, m, post);
        Stand o = stance(c, l, at, 2, .25);
        o.side = across; o.amp = .07; o.spread = .5; o.part = .5;
        cut(c, frame, at.y, o.slice, stand(o, t), EntropyShapes.light(c, at.add(out.scale(.5)).add(0, 1, 0)), false, null);
        if (l.ours() && c.glow()) for (int j = 0; j < 8; j++) { Vec3 p = at.add(out.scale(.05)).add(0, .13 + j * .25, 0).add(across.scale(.1 * waver(j, t) * (1 - b))); c.line(p.subtract(across.scale(.44)), p.add(across.scale(.44)), .05F, said(b), .3F * k, .3F * k); }
    }

    // ---- Over everything: lava, and the town

    /** The ground as it lies there, a column at a time. */
    private static final class Floor { final List<double[]> tops = new ArrayList<>(); long at; }

    private static Floor floor(Canvas c, Told l) {
        long now = c.level.getGameTime();
        if (l.kept instanceof Floor f && now - f.at < 40) return f;
        Floor f = new Floor();
        f.at = now;
        Vec3 mid = l.at(1);
        int far = (int) LAVA_WIDE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
            double r = Math.hypot(x, z);
            if (r > far) continue;
            for (int y = 3; y >= -5; y--) {
                p.set(mid.x + x, mid.y + y, mid.z + z);
                BlockState s = c.level.getBlockState(p);
                var shape = s.getCollisionShape(c.level, p);
                if (shape.isEmpty()) { if (!s.getFluidState().isEmpty()) break; continue; }
                BlockState above = c.level.getBlockState(p.above());
                if (above.isSolidRender(c.level, p.above())) break;
                f.tops.add(new double[]{p.getX(), p.getY() + shape.max(Direction.Axis.Y), p.getZ(), r});
                // What stands up off the floor is out of it.
                break;
            }
        }
        l.kept = f;
        return f;
    }

    private static void lava(Canvas c, Told l, float t) {
        float age = l.age(c.partial), tr = l.trueFor(c.partial), gone = l.gone(c.partial), b = sure(c, l), hot = tr < 0 ? 0 : smooth(0, SHADOW, tr);
        double r = (LAVA_WIDE + .4) * easeOut(age / 18) * (gone < 0 ? 1 : 1 - smooth(2, 24, gone));
        float a = gone < 0 ? 1 : 1 - smooth(10, 26, gone);
        if (r < .3 || a <= .02F) return;
        Vec3 mid = l.at(c.partial);
        boolean mine = l.ours();
        Floor f = floor(c, l);
        if (c.solid()) {
            TextureAtlasSprite lava = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ResourceLocation.withDefaultNamespace("block/lava_still"));
            for (double[] top : f.tops) {
                float edge = (float) (r - top[3] + .1 * Math.sin(Math.atan2(top[2] - mid.z, top[0] - mid.x) * 7 + t * .1)), k = smooth(-.35F, .35F, edge);
                if (k <= .02F) continue;
                double slide = mine ? .12 * (1 - .7 * b) * waver((float) Math.floorMod((int) top[2], 64), t) * (1 - hot) : 0, y = top[1] + .03 + .16 * hot * (1 + Math.sin(top[0] * 1.3 + top[2] * .9 + t * .5));
                float x0 = (float) (top[0] + slide - c.cx), y0 = (float) (y - c.cy), z0 = (float) (top[2] - c.cz), al = (mine ? .5F + .18F * b + .3F * hot : .97F) * k * a, lit = (mine ? .92F : 1) * (.9F + .1F * hot);
                double dx = x0 + .5, dz = z0 + .5;
                LieSkin.laid(TextureAtlas.LOCATION_BLOCKS, new float[]{x0, y0, z0, x0, y0, z0 + 1, x0 + 1, y0, z0 + 1, x0 + 1, y0, z0}, new float[]{lava.getU0(), lava.getV0(), lava.getU0(), lava.getV1(), lava.getU1(), lava.getV1(), lava.getU1(), lava.getV0()},
                        lit, lit, lit, new float[]{al, al, al, al}, dx * dx + y0 * y0 + dz * dz);
            }
            return;
        }
        // Where it ends, and what it belches.
        if (mine) for (int i = 0; i < 64; i++) {
            Vec3 p = rim(c, f, mid, r, i, t), q = rim(c, f, mid, r, i + 1, t);
            if (Math.abs(p.y - q.y) < 1.1) c.line(p, q, .16F, said(b), (c.soft() ? .7F : .35F) * a, (c.soft() ? .7F : .35F) * a);
        }
        float[] spark = rgb(0xFFC648);
        if (c.glow() && !f.tops.isEmpty()) for (int i = 0; i < 18; i++) {
            float clock = t * .7F + i * 5.3F, e = clock % 20;
            double[] top = f.tops.get((int) (hash(81 + (int) (clock / 20), i) * (f.tops.size() - 1)));
            if (top[3] > r - 1) continue;
            Vec3 p = new Vec3(top[0] + .5, top[1] + .06, top[2] + .5);
            if (e < 12) c.disc(p, UP, .06F + .026F * e, spark, .6F * a * smooth(0, 4, e), .12F * a); else c.glow(p.add(0, .02 * e, 0), .2F, spark, .5F * a * (20 - e) / 8);
        }
        if (tr >= 0) {
            for (int i = 0; i < 7; i++) { double q = i * 2.4; Vec3 p = mid.add(Math.cos(q) * r * .55, .4, Math.sin(q) * r * .55); c.glow(p, 5, rgb(0xF07A18), (c.glow() ? .3F : 0) * hot * a); }
            for (int i = 0; i < 9; i++) { double[] top = f.tops.isEmpty() ? null : f.tops.get((int) (hash(l.seed, i) * (f.tops.size() - 1))); if (top != null && top[3] < r) rise(c, new Vec3(top[0] + .5, top[1], top[2] + .5), .9, 1.6, tr - SHADOW + hash(l.seed + 1, i) * 3, l.seed + i); }
        }
    }
    private static Vec3 rim(Canvas c, Floor f, Vec3 mid, double r, int i, float t) {
        double a = i / 64.0 * Math.PI * 2, q = r + .1 * Math.sin(a * 7 + t * .1) + .06 * Math.sin(a * 11 - t * .14);
        Vec3 p = new Vec3(mid.x + Math.cos(a) * q, mid.y + .05, mid.z + Math.sin(a) * q);
        double best = 4, y = mid.y;
        for (double[] top : f.tops) { double d = Math.abs(top[0] + .5 - p.x) + Math.abs(top[2] + .5 - p.z); if (d < best) { best = d; y = top[1]; } }
        return new Vec3(p.x, y + .06, p.z);
    }

    /** The place its maker stands in, as this client has it: five level slices of it, each a model of its own. */
    private static final class Town { final OldLandView.Piece[] slices = new OldLandView.Piece[SLICES]; int high; void close() { for (var s : slices) if (s != null) s.close(); } }
    private static final int SLICES = 5, DEEP = 3;

    private static Town captured(Told l) {
        if (l.kept instanceof Town t) return t;
        Town town = new Town();
        ClientLevel level = Minecraft.getInstance().level;
        BlockPos mid = BlockPos.containing(l.at(1).add(l.way));
        int far = (int) TOWN_WIDE, size = far * 2 + 1, air = Block.getId(Blocks.AIR.defaultBlockState());
        for (int i = 0; i < SLICES; i++) {
            // Its blocks are read where they are, and kept from the slice's own corner, which is where it is hung by.
            BlockPos corner = mid.offset(-far, -2 + i * DEEP, -far);
            int[] states = new int[size * DEEP * size];
            byte[] light = new byte[states.length];
            boolean any = false;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = 0; x < size; x++) for (int y = 0; y < DEEP; y++) for (int z = 0; z < size; z++) {
                int at = BreachSnapshot.index(x, y, z, DEEP, size);
                p.set(corner.getX() + x, corner.getY() + y, corner.getZ() + z);
                double r = Math.hypot(x - far, z - far);
                BlockState s = r > far + .3 ? Blocks.AIR.defaultBlockState() : level.getBlockState(p);
                states[at] = s.isAir() ? air : Block.getId(s);
                any |= !s.isAir();
                light[at] = (byte) (Math.max(s.canOcclude() ? 0 : level.getBrightness(LightLayer.SKY, p), 0) << 4 | level.getBrightness(LightLayer.BLOCK, p));
            }
            if (!any) continue;
            BreachSnapshot snapshot = new BreachSnapshot(BlockPos.ZERO, size, DEEP, size, states, light, sky(level.getSkyColor(Vec3.atCenterOf(mid), 1)), level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getId(level.getBiome(mid).value()), 0x3F76E4);
            town.slices[i] = OldLandView.model(snapshot, level);
            town.slices[i].real = true;
            town.high = Math.max(town.high, (i + 1) * DEEP);
        }
        l.kept = town;
        l.letGo = town::close;
        return town;
    }

    private static int sky(Vec3 v) { return (int) (v.x * 255) << 16 | (int) (v.y * 255) << 8 | (int) (v.z * 255); }

    private static void town(Canvas c, Told l, float t) {
        float age = l.age(c.partial), tr = l.trueFor(c.partial), gone = l.gone(c.partial), b = sure(c, l);
        Vec3 at = l.at(c.partial);
        float here = smooth(4, 26, age), down = tr < 0 ? 0 : easeIn((tr - TOWN_SHADOW + 9) / 9);
        double hangs = TOWN_HIGH + 2.5 + .2 * Math.sin(t * .05), top = tr < 0 ? hangs : Mth.lerp(down, hangs, captured(l).high - 1.4);
        Vec3 sky = at.add(0, top, 0);
        // It has no shadow. Then it has one.
        if (tr >= 0) shadow(c, at, TOWN_WIDE * (.35 + .65 * smooth(0, TOWN_SHADOW, tr)), smooth(0, 12, tr) * (gone < 0 ? 1 : 1 - smooth(0, 12, gone)));
        if (tr >= 0 && tr < TOWN_SHADOW + 4 && !c.solid()) c.ring(at.add(0, .06, 0), (float) TOWN_WIDE, .22F, c.soft() ? ROSE_D : ROSE, (c.soft() ? .6F : .45F) * smooth(0, 6, tr) * (1 - smooth(TOWN_SHADOW, TOWN_SHADOW + 4, tr)));
        // The pale sky it hangs in, on the side that is up for it.
        if (gone < 0 && down < .5F) { pool(c, sky.add(0, .3, 0), TOWN_WIDE + 1.6, TOWN_WIDE + 1.6, .8F * here * (1 - 2 * down), t, l.ours() ? b : 0, 0); heat(c, sky.subtract(0, 3, 0), TOWN_WIDE * 1.1, 4, .55F * here, t, DAWN, 6); }
        if (tr > TOWN_SHADOW) { land(c, at.add(0, 1, 0), new Vec3(1, 0, 0), tr - TOWN_SHADOW, 4, l.seed); land(c, at.add(0, 1, 0), new Vec3(-1, 0, .3), tr - TOWN_SHADOW, 4, l.seed + 9); chips(c, at.add(0, .3, 0), UP, tr - TOWN_SHADOW, 34, 3, l.seed); }
        if (!c.solid()) return;
        Town town = captured(l);
        for (OldLandView.Piece piece : town.slices) if (piece != null) OldLandView.upload(piece);
        int far = (int) TOWN_WIDE;
        SKINS.add((pose, buffers) -> {
            if (buffers instanceof MultiBufferSource.BufferSource own) own.endBatch();
            Vec3 side = side(c, sky);
            for (int i = 0; i < SLICES; i++) {
                OldLandView.Piece piece = town.slices[i];
                if (piece == null || piece.layers == null) continue;
                // The ground it stands on is the highest of it; each slice comes in from its own side, lowest last.
                float in = easeOut((age - 4 - i * 3) / 14), w = l.ours() && tr < 0 ? (.12F + .3F * (1 - b)) * waver(i * 1.7F, t) : 0;
                if (in <= .01F) continue;
                double off = (i % 2 == 0 ? -1 : 1) * 14 * (1 - in) + w, drop = 0;
                if (gone >= 0) { off += (i % 2 == 0 ? -1 : 1) * easeOut(gone / 14) * 5; drop = Math.max(0, gone - i * 2) * .22 * Math.max(0, gone - i * 2) * .3; if (drop > town.high) continue; }
                // What is crushed when it comes down is the roofs.
                double y = top - i * DEEP - drop;
                float lit = tr < 0 ? 1 : .92F;
                Matrix4f m = new Matrix4f().translation((float) (sky.x - c.cx + side.x * off), (float) (at.y + y - c.cy), (float) (sky.z - c.cz + side.z * off)).rotateX(Mth.PI).translate(-far - .5F, 0, -far - .5F);
                OldLandView.model(Minecraft.getInstance(), piece, m, l.ours() && tr < 0 ? mix(new float[]{lit, lit, lit}, new float[]{1, .9F, .84F}, .5F) : new float[]{lit, lit, lit});
            }
        });
    }

    // =====================================================================================================
    // The Mirage
    // =====================================================================================================

    /** Which slices of a body are a shimmer each, from the shins to the crown: the first three at shin, waist and brow. */
    private static final int[] ORDER = {1, 6, 11, 4, 9, 2, 7, 10, 3};

    /** How a Mirage's own slices stand now, or null when they all line up. */
    private static Cut[] slices(LivingEntity body, Held h, Vec3 side, float t) {
        float n = h.spent() ? 0 : h.shown, on = h.surging() ? 1 : 0;
        if (n <= .02F && on == 0) return null;
        Cut[] out = new Cut[13];
        for (int i = 0; i < out.length; i++) { Cut s = out[i] = new Cut(); s.there = true; s.alpha = 1; s.tint = SAND; }
        double size = body.getScale();
        for (int j = 0; j < ORDER.length; j++) {
            float k = Math.max(on, Math.clamp(n - j, 0, 1));
            Cut s = out[ORDER[j]];
            double d = (n > 5 ? .07 : .095) * (1 + 1.1 * on) * k * waver(ORDER[j] * 1.3F + 2, t * (1.15F + on)) * size;
            s.x = side.x * d; s.z = side.z * d; s.share = (n > 5 ? .1F : .15F) * k + .12F * on;
            if (on > 0) s.tint = DAWN;
        }
        return out;
    }

    /**
     * A Mirage's own drawing, cut in slices that don't quite line up, with what is seen of them in the pool at their feet
     * (from Level 10). Asked by {@code mixin/MirageSliceMixin} as the level draws each body; everybody can see it.
     */
    public static MultiBufferSource sliced(Entity entity, float partial, MultiBufferSource buffers) {
        Held h = entity instanceof LivingEntity ? ClientReserves.get(entity.getId(), "mirage") : null;
        if (h == null || entity.isInvisible() || ShadeOutline.taking() || com.jayptucker.heroesevolved.compat.iris.IrisLink.shadowPass()) return buffers;
        LivingEntity body = (LivingEntity) entity;
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition(), at = body.getPosition(partial);
        if (at.distanceToSqr(eye) > 48 * 48) return buffers;
        double x = eye.x - at.x, z = eye.z - at.z, far = Math.hypot(x, z);
        float t = body.level().getGameTime() % 24000 + partial;
        Cut[] cuts = slices(body, h, far < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-z / far, 0, x / far), t);
        float day = mc.level == null ? 1 : Mth.clamp(mc.level.getSkyDarken(partial), .2F, 1);
        Pool pool = null;
        if (h.growth >= 1 && body.onGround() && !h.spent() && eye.y - at.y > .3 && at.distanceToSqr(eye) < 24 * 24) {
            Vec3 f = ahead(0);
            double r = wide(h);
            pool = new Pool(at.x - eye.x, at.y + .036 - eye.y, at.z - eye.z, r, r, f.x, f.z, .9F, t);
        }
        if (cuts == null && pool == null) return buffers;
        return LieSkin.body(buffers, cuts, at.y - eye.y, SLICE * body.getScale(), pool, day);
    }
    private static double wide(Held h) { return h.growth >= 3 ? 1.4 : h.growth >= 2 ? 1.25 : h.growth >= 1 ? 1.1 : .7; }

    /** The pool they stand in, the air off their shoulders, and over a great one a town no bigger than a crown. */
    private static void bearer(Canvas c, Held h, LivingEntity body, float t) {
        if (c.solid()) return;
        Vec3 at = body.getPosition(c.partial);
        float k = h.spent() ? .25F : 1, b = 0;
        if (body.onGround()) pool(c, at.add(0, .004, 0), wide(h) * (.55 + .45 * Math.min(1, h.shown / 3)), wide(h) * (.55 + .45 * Math.min(1, h.shown / 3)), .8F * k, t, b, 0);
        double tall = body.getBbHeight();
        if (h.growth >= 2 && !h.spent()) { heat(c, at.add(0, tall * .66, 0), .5, tall * .75, .55F, t, DAWN, 5); heat(c, at.add(0, tall * .75, 0), .34, tall * .55, .4F, t + 30, SAND, 3); }
        if (h.surging()) { heat(c, at, .8, tall * 1.25, .85F, t * 2, DAWN, 8); pool(c, at.add(0, .008, 0), 2.1, 2.1, .6F, t * 1.6F, .8F, 0); }
        if (h.growth >= 3 && !h.spent() && !(body == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson())) crown(c, at.add(0, tall + 1.15, 0), t, h.surging() ? 1.3F : 1);
    }
    /** From Level 30: a whole town over their head, upside down. */
    private static void crown(Canvas c, Vec3 at, float t, float a) {
        double turn = t * .012, cos = Math.cos(turn), sin = Math.sin(turn), s = .088, base = at.y + .02 * Math.sin(t * .09);
        Mirror map = p -> { double x = p[0], y = p[1], z = p[2] + .4; p[0] = at.x + (x * cos - z * sin) * s; p[1] = base - y * s; p[2] = at.z + (x * sin + z * cos) * s; };
        Vec3 side = side(c, at);
        int n = 18;
        Cut[] cuts = new Cut[n];
        for (int i = 0; i < n; i++) { Cut q = cuts[i] = new Cut(); q.there = true; q.tint = DAWN; q.alpha = Math.min(1, .8F * a); q.share = .3F; double d = .028 * waver(i, t); q.x = side.x * d; q.z = side.z * d; if (c.glow()) q.glow = 0; }
        if (c.soft()) cut(c, MirageThings.town(), base - n * .05, .05, cuts, Math.max(.6F, EntropyShapes.light(c, at)), true, map);
        pool(c, new Vec3(at.x, base, at.z), .66, .44, .5F * a, t, 0, (float) Math.toDegrees(turn));
    }

    // ---- The ground goes on

    private static BlockState ground = Blocks.GRASS_BLOCK.defaultBlockState();
    private static int tint = -1;

    private static void walked(Canvas c, float t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (c.solid() && mc.player.onGround()) {
            BlockPos under = mc.player.getOnPos();
            BlockState s = c.level.getBlockState(under);
            // The last real ground is what the rest of it is made of.
            if (s.isSolidRender(c.level, under)) { ground = s; tint = mc.getBlockColors().getColor(s, c.level, under, 0); }
        }
        long now = c.level.getGameTime();
        AirPath own = ClientAirWalk.own();
        for (AirPath.Tile tile : own.tiles()) tile(c, new Vec3(tile.x, tile.y, tile.z), now - tile.at + c.partial, t, own.on() ? 1 : .5F);
        for (var steps : ClientAirWalk.friends().values()) for (ClientAirWalk.Step s : steps) tile(c, s.at(), 0, t, .75F * smooth(0, 6, now - s.since() + c.partial) * smooth(0, 20, s.until() - now - c.partial));
    }
    /** One cell of it: the ground there would be, in level strips that don't quite line up, over pale sky. */
    private static void tile(Canvas c, Vec3 at, float since, float t, float k) {
        k *= 1 - smooth(50, FOOTSTEPS, since);
        if (k <= .02F || at.distanceToSqr(c.camera()) > 48 * 48) return;
        double y = at.y + .01;
        if (c.solid()) {
            Minecraft mc = Minecraft.getInstance();
            var quads = mc.getBlockRenderer().getBlockModel(ground).getQuads(ground, Direction.UP, net.minecraft.util.RandomSource.create(42));
            TextureAtlasSprite face = quads.isEmpty() ? mc.getBlockRenderer().getBlockModelShaper().getParticleIcon(ground) : quads.getFirst().getSprite();
            float light = .3F + .7F * EntropyShapes.light(c, at.add(.5, .5, .5));
            float[] col = tint == -1 || !quads.isEmpty() && !quads.getFirst().isTinted() ? new float[]{light, light, light} : MirageThings.times(rgb(tint & 0xFFFFFF), light);
            int n = 4;
            for (int i = 0; i < n; i++) {
                double off = .07 * waver((float) (at.z % 32) * n + i, t);
                float x0 = (float) (at.x + off - c.cx), x1 = x0 + 1, z0 = (float) (at.z + i / (double) n - c.cz), z1 = z0 + 1F / n, h = (float) (y - c.cy), v0 = face.getV(i / (float) n), v1 = face.getV((i + 1F) / n), a = .62F * k;
                LieSkin.laid(TextureAtlas.LOCATION_BLOCKS, new float[]{x0, h, z0, x0, h, z1, x1, h, z1, x1, h, z0}, new float[]{face.getU0(), v0, face.getU0(), v1, face.getU1(), v1, face.getU1(), v0}, col[0], col[1], col[2], new float[]{a, a, a, a}, x0 * x0 + h * h + z0 * z0);
            }
            return;
        }
        slit(c, at.add(.5, -.06, .5), .62, .07, c.soft() ? DAWN : SAND, .5F * k);
        // Where somebody has just stepped, a small patch of sky.
        if (since > 0 && since < 26) pool(c, at.add(.5, .02, .5), .3 + .012 * since, .22 + .01 * since, k * (1 - since / 26), t, 0, 0);
    }
}
