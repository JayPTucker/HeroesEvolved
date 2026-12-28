package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.guynorman.GuyThing.Kind;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What each of Guynorman's acts does (docs/guynorman.md): when he picks it, what it leaves standing about, whom it hits. Every place is fixed as
 * its mark begins to fill, and every time is the sketches' own, by {@link #when}: a slower party gets the same act, stretched before its blow.
 */
final class GuyMoves {
    private GuyMoves() {}

    // ------------------------------------------------------------------
    // What next
    // ------------------------------------------------------------------

    static @Nullable GuyAct choose(GuyFight f, ServerPlayer to) {
        Vec3 him = f.him.position(), at = to.position();
        double far = GuyGeometry.flat(at, him);
        boolean time = !f.gone(GuyBlade.TIME);
        int hanging = (int) f.things.stream().filter(t -> hangs(f, t)).count(), near = (int) f.targets().stream().filter(p -> GuyGeometry.flat(p.position(), him) < 6.5).count();
        // Whoever has got under the arm or behind it is put back in front of it.
        boolean under = f.targets().stream().anyMatch(p -> GuyGeometry.flat(p.position(), him) < GuyGeometry.SLAM_NEAR - .3 && Math.abs(p.getY() - him.y) < 3);
        if (under && ready(f, GuyAct.SHOVE, 70)) return GuyAct.SHOVE;
        if (time && hanging >= GuyGeometry.HANGING) return GuyAct.CLOSE;
        if (at.y - him.y > 3 || far > 12) {
            if (time && ready(f, GuyAct.HURL, 80)) return GuyAct.HURL;
            if (f.part == 3 && ready(f, GuyAct.HAUL, 40) && Math.abs(at.y - him.y) < 3) return GuyAct.HAUL;
        }
        if (f.off(at) > 25) return null;
        // (At the mast he wants his hand free: he only hits.)
        boolean whole = f.kite == null;
        if (whole && !f.lit() && !f.gone(GuyBlade.LIFT) && ready(f, GuyAct.YARD, 560)) return GuyAct.YARD;
        if (f.part == 3 && time && ready(f, GuyAct.STILL, 340)) return GuyAct.STILL;
        if (f.part >= 2 && !f.gone(GuyBlade.COLD) && far < 10 && ready(f, GuyAct.COLD, 380)) return GuyAct.COLD;
        if (whole && !f.gone(GuyBlade.VOLT) && far > 2.5 && ready(f, GuyAct.RODS, 420)) return GuyAct.RODS;
        if (far > 3 && far < 6.2 && ready(f, GuyAct.SWEEP, near > 1 ? 110 : 170)) return GuyAct.SWEEP;
        if (far > 7 && f.part == 3 && ready(f, GuyAct.HAUL, 60)) return GuyAct.HAUL;
        if (time && hanging == 2 && ready(f, GuyAct.CLOSE, 200) && f.level.random.nextInt(3) == 0) return GuyAct.CLOSE;
        return far < GuyGeometry.SLAM_FAR + 1.6 ? GuyAct.SLAM : null;
    }
    /** Whether it is {@code every} ticks since he last did that; and in the first seconds of a part he only uses the arm. */
    static boolean ready(GuyFight f, GuyAct act, int every) { return f.clock - f.last.getOrDefault(act, act.held() ? -every + 160 : -every) >= every; }

    // ------------------------------------------------------------------
    // It begins
    // ------------------------------------------------------------------

    static void begin(GuyFight f, GuyAct act, ServerPlayer to) {
        GuyEntity g = f.him;
        f.target = to;
        f.last.put(act, f.clock);
        Vec3 him = g.position(), at = f.ground(GuyAnswers.aimed(f, to));
        long now = f.time();
        int w = f.paced(act.lands);
        switch (act) {
            case SLAM -> {
                Vec3 way = GuyFight.flat(at.subtract(him), him.add(GuyGeometry.ahead(Vec3.ZERO, g.getYRot(), 1, 0)).subtract(him));
                double far = Math.clamp(GuyGeometry.flat(at, him), GuyGeometry.SLAM_NEAR, GuyGeometry.SLAM_FAR + 1.4);
                Vec3 aim = f.ground(new Vec3(him.x + way.x * far, Math.min(at.y, him.y + 1.5), him.z + way.z * far));
                f.to(act, w, aim);
                f.add(new GuyThing(Kind.BLOW, 0, aim, g.getYRot(), now, now + w, 0, 0, f.gone(GuyBlade.TIME) ? 1 : 0, List.of()));
                f.sound(him, SoundEvents.WARDEN_ATTACK_IMPACT, 1.2F, .5F);
            }
            case CLOSE -> {
                f.to(act, w, null);
                int n = 0;
                for (GuyThing t : List.copyOf(f.things)) if (hangs(f, t)) { f.put(t.again(now + w)); gone(f, t.id()); n++; }
                f.landed = n;
                f.sound(him.add(0, 3, 0), SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, .5F);
            }
            case SWEEP -> {
                f.to(act, w, null);
                f.add(new GuyThing(Kind.SWEEP, 0, him, g.getYRot(), now, now + w, f.gone(GuyBlade.TIME) ? 0 : now + w + 57, 0, 0, List.of()));
            }
            case YARD -> {
                f.to(act, w, null);
                f.sound(him, SoundEvents.WARDEN_DIG, 2, .7F);
            }
            case RODS -> {
                f.to(act, w, at);
                f.add(new GuyThing(Kind.RODS, 0, at, g.getYRot(), now, now + w, 0, 0, 0, List.of(him.add(0, 4, 0), new Vec3(when(f, GuyGeometry.ROD_FIRST), 0, 0))));
            }
            case COLD -> {
                f.to(act, w, null);
                List<Vec3> rows = new ArrayList<>();
                Vec3 row = him;
                for (int i = 0; i < GuyGeometry.COLD_ROWS; i++) {
                    Vec3 next = GuyGeometry.ahead(him, g.getYRot(), 1.95 + i * GuyGeometry.COLD_ROW, 0);
                    row = f.ground(new Vec3(next.x, row.y, next.z));
                    rows.add(row);
                }
                f.add(new GuyThing(Kind.FROST, 0, him, g.getYRot(), now, now + w, 0, 0, 0, List.copyOf(rows)));
                f.sound(him, SoundEvents.POWDER_SNOW_STEP, 2, .5F);
            }
            case STILL -> {
                f.to(act, w, at);
                List<Vec3> spots = new ArrayList<>(List.of(at));
                for (ServerPlayer p : f.targets()) { Vec3 q = f.ground(p.position()); if (spots.size() < GuyGeometry.PATCHES && spots.stream().allMatch(s -> GuyGeometry.flat(s, q) > 2 * GuyGeometry.PATCH)) spots.add(q); }
                for (int i = 0; spots.size() < GuyGeometry.PATCHES && i < 12; i++) {
                    double a = f.level.random.nextDouble() * Math.PI * 2;
                    Vec3 q = f.ground(at.add(Math.cos(a) * 5, 0, Math.sin(a) * 5));
                    if (GuyGeometry.flat(q, f.centre) < GuyGeometry.GROUND && Math.abs(q.y - at.y) < 1.5 && spots.stream().allMatch(s -> GuyGeometry.flat(s, q) > 2 * GuyGeometry.PATCH)) spots.add(q);
                }
                for (Vec3 s : spots) f.add(new GuyThing(Kind.PATCH, 0, s, g.getYRot(), now, now + w, 0, 0, 0, List.of()));
                // (The arm can't reach further than it can.)
                Vec3 way = GuyFight.flat(at.subtract(him), new Vec3(0, 0, 1));
                double far = Math.clamp(GuyGeometry.flat(at, him), GuyGeometry.SLAM_NEAR, GuyGeometry.SLAM_FAR + 1.4);
                f.aim = new Vec3(him.x + way.x * far, at.y, him.z + way.z * far);
                g.act(act, w, f.aim);
            }
            case HURL -> {
                f.to(act, w, at);
                f.add(new GuyThing(Kind.FIST, 0, at, g.getYRot(), now, now + w, 0, 0, 0, List.of(him.add(0, 6, 0))));
                f.sound(him, SoundEvents.WARDEN_SONIC_CHARGE, 1.4F, 1.6F);
            }
            case HAUL -> {
                Vec3 way = GuyFight.flat(at.subtract(him), new Vec3(0, 0, 1));
                f.to(act, w, f.ground(him.add(way.scale(Math.min(GuyGeometry.HAUL, Math.max(1, GuyGeometry.flat(at, him) - 3))).add(way.yRot(-.5F).scale(1.2)))));
            }
            default -> f.to(act, w, null);
        }
        if (act.blade != null && act != GuyAct.CLOSE && act != GuyAct.HURL && !f.gone(act.blade)) f.lights = f.clock + GuyGeometry.LIGHTS;
    }

    /** The tick of this act that is {@code design} in the sketches: stretched before its blow, the same after it. */
    static int when(GuyFight f, int design) { int lands = f.act.lands; return design <= lands ? Math.round(design * (float) f.windup / Math.max(1, lands)) : design - lands + f.windup; }

    // ------------------------------------------------------------------
    // While it goes on
    // ------------------------------------------------------------------

    static void tick(GuyFight f) {
        GuyAct act = f.act;
        GuyEntity g = f.him;
        int age = f.age(), w = f.windup;
        if (f.errand != null && f.errand.runs(act)) { f.errand.tick(act, age); return; }
        if (f.kite != null && act == GuyAct.WINDS) { f.kite.tick(age); return; }
        if (f.night != null && act == GuyAct.WINDS) { f.night.tick(age); return; }
        if (f.lights == f.clock) lit(f, act.blade);
        if (age == (act == GuyAct.RODS ? when(f, GuyGeometry.ROD_FIRST) : w) && act != GuyAct.GROW) unlit(f);
        switch (act) {
            case SLAM -> {
                if (age < 14) { aims(f, 9); if (GuyGeometry.flat(f.aim, g.position()) > GuyGeometry.SLAM_FAR) f.walks(f.aim, .14); }
            }
            case STILL -> {
                if (age > w && age < when(f, 60)) aims(f, 7);
                if (age == when(f, GuyGeometry.PATCH_LANDS) - 24)
                    f.add(new GuyThing(Kind.BLOW, 0, f.ground(f.aim), g.getYRot(), f.time(), f.time() + 24, 0, 0, 0, List.of()));
            }
            case CLOSE -> {
                if (age == w) { f.sound(g.position().add(0, 3, 0), SoundEvents.WARDEN_ATTACK_IMPACT, 2, .5F); f.last.put(GuyAct.CLOSE, f.clock); }
                if (age == act.length(w) - 6 && f.landed >= GuyGeometry.HANGING) { f.to(GuyAct.SPENT, 0, null); return; }
            }
            case YARD -> { if (age == w) rises(f); }
            case SHOVE -> {
                if (age != w) break;
                f.sound(g.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2, .5F);
                for (ServerPlayer p : f.targets()) if (GuyGeometry.flat(p.position(), g.position()) <= GuyGeometry.SHOVE && Math.abs(p.getY() - g.getY()) < 3) {
                    f.hit(p, GuyGeometry.SHOVE_HURT, false);
                    GuyFight.push(p, GuyFight.flat(p.position().subtract(g.position()), new Vec3(0, 0, 1)).scale(1.35).add(0, .38, 0));
                }
            }
            case HAUL -> {
                aims(f, 6);
                int from = when(f, GuyGeometry.HAUL_FROM), to = when(f, GuyGeometry.HAUL_TO);
                if (age == w) { f.sound(f.aim, SoundEvents.WARDEN_DIG, 2, .8F); CameraShakePayload.sendAround(f.level, f.aim, 20, .2F, 5); }
                double left = GuyGeometry.flat(f.aim, g.position()) - 2.6;
                if (age >= from && age < to && left > 0) f.walks(f.aim, Math.min(GuyGeometry.HAUL * 1.4 / (to - from), left));
            }
            case SPLIT -> { if (age >= GuyGeometry.SPLIT_CLOSES) { f.closes(); return; } }
            case GROW -> { if (age == w) { unlit(f); f.shut(); } }
            case WEDGED -> { if (age % 20 == 10) f.sound(g.arm(), SoundEvents.CHAIN_PLACE, 1.4F, .5F); }
            case DOWN -> { return; }
            default -> {}
        }
        if (f.act == act && age >= act.length(w)) f.rests();
    }
    /** He turns so that what he aims at is a little to his right, where the arm is. */
    private static void aims(GuyFight f, float most) {
        if (f.aim == null) return;
        float want = GuyFight.yaw(f.him.position(), f.aim) - 11.5F;
        f.him.face(f.him.getYRot() + Math.clamp(net.minecraft.util.Mth.wrapDegrees(want - f.him.getYRot()), -most, most));
    }

    /** The yard comes up: eight pieces of it, over everybody. */
    private static void rises(GuyFight f) {
        long began = f.time() - f.windup;
        List<ServerPlayer> in = f.targets();
        for (int i = 0; i < GuyGeometry.SLABS.length; i++) {
            Vec3 from = f.ground(GuyGeometry.ahead(f.him.position(), f.him.getYRot(), GuyGeometry.SLABS[i][0], GuyGeometry.SLABS[i][1]));
            f.add(new GuyThing(Kind.SLAB, 0, from, f.him.getYRot(), f.time(), began + when(f, GuyGeometry.drops(i)), 0, 0, i, List.of(from)));
        }
        f.sound(f.him.position(), SoundEvents.ROOTED_DIRT_BREAK, 3, .5F);
        f.sound(f.him.position(), SoundEvents.WARDEN_EMERGE, 1.4F, 1.2F);
        CameraShakePayload.sendAround(f.level, f.him.position(), 28, .3F, 12);
        // One of the yard's own bars comes loose with it: something for whoever has nothing else to hold the split open with.
        if (!in.isEmpty() && f.level.getEntitiesOfClass(ItemEntity.class, f.him.getBoundingBox().inflate(GuyGeometry.GROUND), e -> e.getItem().is(Items.IRON_BARS)).size() < 2) {
            Vec3 at = GuyGeometry.ahead(f.him.position(), f.him.getYRot(), GuyGeometry.SLABS[0][0], GuyGeometry.SLABS[0][1]);
            ItemEntity bar = new ItemEntity(f.level, at.x, at.y + 1, at.z, new ItemStack(Items.IRON_BARS));
            bar.setDefaultPickUpDelay();
            f.level.addFreshEntity(bar);
        }
    }

    // ------------------------------------------------------------------
    // What stands about
    // ------------------------------------------------------------------

    /** Whether it is a blow that has landed once, and will again when he closes his hand. */
    static boolean hangs(GuyFight f, GuyThing t) { return t.kind() == Kind.BLOW && t.seed() == 0 && t.again() == 0 && t.over() == 0 && t.lands() < f.time(); }

    /** One that has landed already hangs at {@code at}. */
    static void hang(GuyFight f, Vec3 at) {
        GuyThing t = f.add(new GuyThing(Kind.BLOW, 0, at, f.him.getYRot(), f.time() - GuyAct.SLAM.lands, f.time() - 1, 0, 0, 0, List.of()));
        put(f, GuyPiece.Of.FIST, t.id(), 0, GuyGeometry.BLADE_HEALTH, at.add(0, 2.4, 0));
    }

    static void things(GuyFight f) {
        long now = f.time();
        for (GuyPiece p : f.pieces) if (p.of() == GuyPiece.Of.BLADE) p.middle(f.him.blade(p.blade()));
        for (GuyThing t : List.copyOf(f.things)) {
            if (t.over() != 0) { if (now - t.over() > 24) f.remove(t.id()); continue; }
            switch (t.kind()) {
                case BLOW -> blow(f, t, now);
                case SWEEP -> sweep(f, t, now);
                case SLAB -> slab(f, t, now);
                case RODS -> rods(f, t, now);
                case FROST -> frost(f, t, now);
                case PATCH -> {
                    if (now == t.lands()) {
                        f.sound(t.at(), SoundEvents.AMETHYST_BLOCK_RESONATE, 2, .5F);
                        for (ServerPlayer p : f.targets()) if (GuyGeometry.flat(p.position(), t.at()) <= GuyGeometry.PATCH && Math.abs(p.getY() - t.at().y) < 2.4) f.hold(p, GuyGeometry.PATCH_HOLDS, 0);
                    }
                    if (now >= t.lands() + GuyGeometry.PATCH_HOLDS) f.put(t.over(now));
                }
                case FIST -> {
                    if (now == t.lands() && t.seed() == 1) back(f, t);
                    else if (now == t.lands()) round(f, t.at(), GuyGeometry.HURL, GuyGeometry.HURL_HURT, false);
                    if (now >= t.lands() + 20) f.remove(t.id());
                }
                case HELD -> {}
            }
        }
        f.hits.keySet().removeIf(id -> f.thing(id) == null);
    }

    private static void blow(GuyFight f, GuyThing t, long now) {
        if (now == t.lands()) {
            round(f, t.at(), GuyGeometry.SLAM, GuyGeometry.SLAM_HURT, false);
            if (t.seed() == 0) put(f, GuyPiece.Of.FIST, t.id(), 0, GuyGeometry.BLADE_HEALTH, t.at().add(0, 2.4, 0));
        }
        if (t.again() != 0 && now == t.again()) round(f, t.at(), GuyGeometry.SLAM, GuyGeometry.TWICE_HURT, true);
        if (t.again() != 0 ? now > t.again() + GuyGeometry.BROKEN_GROUND : t.seed() == 1 && now > t.lands() + GuyGeometry.BROKEN_GROUND) f.remove(t.id());
        else if (t.again() == 0 && t.seed() == 0 && now > t.lands() + GuyGeometry.HANGS) undone(f, t.id());
    }
    /** A blow comes down there: on everybody in its circle, and what it breaks flies. */
    private static void round(GuyFight f, Vec3 at, double wide, float hurt, boolean twice) {
        f.sound(at, SoundEvents.WARDEN_ATTACK_IMPACT, 2.5F, twice ? .5F : .7F);
        f.sound(at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, twice ? .5F : .62F);
        f.sound(at, SoundEvents.DEEPSLATE_BREAK, 3, .5F);
        if (twice) f.sound(at, SoundEvents.AMETHYST_CLUSTER_BREAK, 2, .5F);
        CameraShakePayload.sendAround(f.level, at, 26, twice ? .45F : .32F, twice ? 9 : 6);
        GuyAnswers.struck(f, at, wide, hurt);
        for (ServerPlayer p : f.targets()) {
            if (GuyGeometry.flat(p.position(), at) > wide || p.getY() - at.y > 2.6 || p.getY() - at.y < -2 || GuyAnswers.spared(f, p)) continue;
            f.hit(p, hurt, true);
            Vec3 out = GuyFight.flat(p.position().subtract(at), GuyFight.flat(p.position().subtract(f.him.position()), new Vec3(0, 0, 1)));
            // (Whoever is braced for it isn't knocked down.)
            boolean braced = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) >= .6;
            if (!braced) GuyFight.push(p, out.scale(twice ? 1 : .55).add(0, twice ? .55 : .32, 0));
        }
    }

    private static void sweep(GuyFight f, GuyThing t, long now) {
        int in = (int) (now - t.lands()), swing = GuyGeometry.SWEEP_ENDS - GuyGeometry.SWEEP_STARTS;
        if (in == 0) f.sound(t.at(), SoundEvents.PLAYER_ATTACK_SWEEP, 3, .4F);
        Set<UUID> hit = f.hits.computeIfAbsent(t.id(), k -> new HashSet<>());
        if (in >= 0 && in <= swing) {
            double arm = GuyMotion.sweeps(GuyGeometry.SWEEP_STARTS + in);
            for (ServerPlayer p : f.targets()) if (!hit.contains(p.getUUID()) && GuyGeometry.swept(t.at(), t.yaw(), p.position()) && GuyGeometry.round(t.at(), t.yaw(), p.position()) >= arm) struck(f, t, p, hit, 1);
            if (in == swing) hit.clear();
            return;
        }
        if (in < 0) return;
        if (t.again() == 0) { if (in > swing + 10) f.remove(t.id()); return; }
        int back = (int) (now - t.again());
        if (back == -10) f.sound(t.at(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.6F, .7F);
        if (back < 0) {
            // It blocks nobody, and it cuts.
            if (in % 8 == 0) for (ServerPlayer p : f.targets()) if (GuyGeometry.swept(t.at(), t.yaw(), p.position()) && Math.abs(GuyGeometry.flat(p.position(), t.at()) - GuyGeometry.SWEEP_MID) < .5) f.hit(p, GuyGeometry.WALL_HURT, false);
            return;
        }
        if (back == 0) { f.sound(t.at(), SoundEvents.PLAYER_ATTACK_SWEEP, 3, .6F); f.sound(t.at(), SoundEvents.AMETHYST_CLUSTER_BREAK, 2, .7F); }
        double gone = 1 - back / (double) GuyGeometry.SWEEP_BACK;
        if (back <= GuyGeometry.SWEEP_BACK)
            for (ServerPlayer p : f.targets()) if (!hit.contains(p.getUUID()) && GuyGeometry.swept(t.at(), t.yaw(), p.position()) && GuyGeometry.along(GuyGeometry.round(t.at(), t.yaw(), p.position())) >= gone) struck(f, t, p, hit, -1);
        if (back > GuyGeometry.SWEEP_BACK + 10) f.remove(t.id());
    }
    private static void struck(GuyFight f, GuyThing t, ServerPlayer p, Set<UUID> hit, int way) {
        hit.add(p.getUUID());
        if (GuyAnswers.spared(f, p)) {
            // (Turned aside by its iron, it is gone for everybody.)
            if (BossLocks.has(p, NewPowers.AURORA)) undone(f, t.id());
            return;
        }
        f.hit(p, GuyGeometry.SWEEP_HURT, false);
        Vec3 out = GuyFight.flat(p.position().subtract(t.at()), new Vec3(0, 0, 1));
        GuyFight.push(p, out.yRot((float) (way * Math.PI / 2)).scale(.9).add(out.scale(.4)).add(0, .32, 0));
    }

    private static void slab(GuyFight f, GuyThing t, long now) {
        int left = (int) (t.lands() - now);
        if (now - t.born() >= GuyGeometry.SLAB_CHASES - GuyGeometry.SLAB_LIFTS && left > GuyGeometry.SLAB_STOPS && (now + t.seed()) % 2 == 0) {
            List<Vec3> in = GuyAnswers.places(f);
            if (!in.isEmpty()) {
                Vec3 to = in.get(t.seed() % in.size()), way = to.subtract(t.at());
                double far = Math.hypot(way.x, way.z), step = Math.min(.62, far * .3);
                if (far > .05) f.put(t.at(f.ground(t.at().add(way.x / far * step, 0, way.z / far * step))));
            }
        }
        if (left == 0) {
            f.sound(t.at(), SoundEvents.DEEPSLATE_BRICKS_BREAK, 3, .5F);
            f.sound(t.at(), SoundEvents.ANVIL_LAND, .7F, .5F);
            CameraShakePayload.sendAround(f.level, t.at(), 20, .25F, 5);
            GuyAnswers.struck(f, t.at(), GuyGeometry.SLAB, GuyGeometry.SLAB_HURT);
            for (ServerPlayer p : f.targets()) if (GuyGeometry.flat(p.position(), t.at()) <= GuyGeometry.SLAB && Math.abs(p.getY() - t.at().y) < 3 && !GuyAnswers.spared(f, p)) {
                f.hit(p, GuyGeometry.SLAB_HURT, true);
                GuyFight.push(p, GuyFight.flat(p.position().subtract(t.at()), new Vec3(0, 0, 1)).scale(.6).add(0, .3, 0));
            }
        }
        if (left < -100) f.remove(t.id());
    }

    private static void rods(GuyFight f, GuyThing t, long now) {
        long began = t.born();
        int first = (int) t.spots().get(1).x;
        for (int i = 0; i < GuyGeometry.RODS; i++) {
            long lands = began + first + (long) i * GuyGeometry.ROD_EVERY + GuyGeometry.ROD_FLIES;
            if (now != lands) continue;
            Vec3 at = f.ground(GuyGeometry.rod(t.at(), t.yaw(), i));
            f.sound(at, SoundEvents.TRIDENT_HIT_GROUND, 2.5F, .5F);
            put(f, GuyPiece.Of.ROD, t.id(), i, 8, at.add(0, 1, 0));
        }
        if (now > began + first + 24 && now < t.lands() && (t.lands() - now) % 8 == 0) f.sound(t.at(), SoundEvents.BEACON_AMBIENT, 1.4F, .6F + .9F * (1 - (t.lands() - now) / 60F));
        if (now == t.lands()) {
            gone(f, t.id());
            if (t.seed() != 0) {
                f.sound(f.him.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 2, 1.2F);
                f.costs(null, GuyGeometry.CIRCUIT_COSTS);
                if (f.stage == GuyFight.Stage.FIGHT && f.act == GuyAct.RODS) f.to(GuyAct.SHOCKED, 0, null);
            } else {
                f.sound(t.at(), SoundEvents.LIGHTNING_BOLT_IMPACT, 3, .8F);
                for (ServerPlayer p : f.targets()) if (GuyGeometry.between(t.at(), t.yaw(), p.position()) && !GuyAnswers.spared(f, p)) { f.hit(p, GuyGeometry.CIRCUIT_HURT, true); if (p.isAlive()) f.hold(p, 16, 2); }
            }
        }
        if (now > t.lands() + 46) f.remove(t.id());
    }
    /** One of the four lies on its side: there is a gap in the circuit. */
    static void toppled(GuyFight f, GuyPiece piece) {
        GuyThing t = f.thing(piece.thing);
        if (t == null) return;
        f.put(t.seed(t.seed() | 1 << piece.part).again(f.time()));
        f.sound(piece.position(), SoundEvents.ANVIL_LAND, 1.6F, 1.3F);
    }

    private static void frost(GuyFight f, GuyThing t, long now) {
        int rows = t.spots().size();
        for (int i = 0; i < rows; i++) {
            int in = (int) (now - t.lands() - (long) i * GuyGeometry.COLD_EVERY);
            if (in != 0 && in != GuyGeometry.COLD_SPIKES) continue;
            Vec3 row = t.spots().get(i);
            if (in == 0) {
                f.sound(row, SoundEvents.GLASS_PLACE, 1.6F, .5F + .04F * i);
                GuyPiece front = null;
                for (GuyPiece p : f.pieces) if (p.of() == GuyPiece.Of.COLD && p.thing == t.id()) front = p;
                if (front == null) put(f, GuyPiece.Of.COLD, t.id(), 0, 14, row.add(0, .8, 0)); else front.middle(row.add(0, .8, 0));
                if (i == rows - 1) gone(f, t.id());
            }
            for (ServerPlayer p : f.targets()) {
                Vec3 own = GuyRig.own(row, t.yaw(), p.position()).scale(1 / 16D);
                if (Math.abs(own.z) > GuyGeometry.COLD_ROW * .5 + .25 || Math.abs(own.x) > GuyGeometry.COLD_HALF || own.y > .7 || own.y < -1) continue;
                if (in == 0 && !f.held(p)) { f.hit(p, GuyGeometry.COLD_HURT, false); if (p.isAlive()) f.hold(p, GuyGeometry.COLD_HOLDS, 1); }
                else if (in != 0) f.hit(p, GuyGeometry.SPIKE_HURT, false);
            }
        }
        if (now > t.lands() + (long) rows * GuyGeometry.COLD_EVERY + 50) f.put(t.over(now));
    }

    // ------------------------------------------------------------------
    // Undoing it
    // ------------------------------------------------------------------

    /** It comes to nothing. */
    static void undone(GuyFight f, int id) {
        GuyThing t = f.thing(id);
        gone(f, id);
        if (t != null && t.over() == 0) f.put(t.over(f.time()));
    }
    /** A fist of his that hung goes through a cut, and comes out of it at him. */
    static void sent(GuyFight f, GuyPiece piece) {
        long now = f.time();
        f.add(new GuyThing(Kind.FIST, 0, f.him.position(), f.him.getYRot(), now, now + GuyGeometry.SENT, 0, 0, 1, List.of(piece.position().add(0, 1, 0))));
        f.sound(piece.position(), SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.4F, .7F);
    }
    private static void back(GuyFight f, GuyThing t) {
        f.sound(f.him.position(), SoundEvents.WARDEN_ATTACK_IMPACT, 2.5F, .6F);
        f.sound(f.him.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 2, .5F);
        CameraShakePayload.sendAround(f.level, f.him.position(), 24, .3F, 6);
        if (f.stage == GuyFight.Stage.FIGHT) f.costs(null, GuyGeometry.FIST_COSTS);
    }
    /** What he has up in the air falls where it hangs, on him. */
    static void dropped(GuyFight f) {
        long now = f.time();
        for (GuyThing t : List.copyOf(f.things)) if (t.kind() == Kind.SLAB && t.lands() > now) {
            // (Round his own feet, whichever way each of them goes.)
            double a = t.seed() * Math.PI / 4;
            f.put(new GuyThing(Kind.SLAB, t.id(), f.ground(f.him.position().add(Math.cos(a) * 1.6, 0, Math.sin(a) * 1.6)), t.yaw(), t.born(), now + 6 + t.seed(), now, 0, t.seed(), List.of(t.spots().get(0), t.at())));
        }
    }
    /** Whatever he was in the middle of ends here: a mark that was still filling, the yard, the blades in the ground, the cold. */
    static void lets(GuyFight f) {
        long now = f.time();
        if (f.act == GuyAct.YARD) dropped(f);
        for (GuyThing t : List.copyOf(f.things)) switch (t.kind()) {
            case BLOW -> { if (now < t.lands()) undone(f, t.id()); else if (t.again() > now) f.put(t.again(0)); }
            case SWEEP -> { if (now < t.lands()) undone(f, t.id()); }
            case RODS, FIST, PATCH -> { if (now < t.lands() && !(t.kind() == Kind.FIST && t.seed() == 1)) undone(f, t.id()); }
            case FROST -> undone(f, t.id());
            default -> {}
        }
        unlit(f);
    }

    // ------------------------------------------------------------------
    // What can be struck
    // ------------------------------------------------------------------

    static void lit(GuyFight f, @Nullable GuyBlade blade) { if (blade != null && !f.gone(blade)) put(f, GuyPiece.Of.BLADE, -1, blade.ordinal(), GuyGeometry.BLADE_HEALTH, f.him.blade(blade)); }
    static void unlit(GuyFight f) { gone(f, -1); f.lights = -1; }
    private static void put(GuyFight f, GuyPiece.Of of, int thing, int part, float health, Vec3 at) {
        GuyPiece p = GuyPiece.put(f, of, thing, part, health * BossScaling.lockScale(f.weight), at);
        if (p != null) f.pieces.add(p);
    }
    /** Nothing of {@code thing} can be struck any more. */
    private static void gone(GuyFight f, int thing) {
        for (GuyPiece p : List.copyOf(f.pieces)) if (p.thing == thing) { f.pieces.remove(p); if (!p.isRemoved()) p.discard(); }
    }
}
