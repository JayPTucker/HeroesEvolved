package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.assembly.AssemblyGeometry;
import com.jayptucker.heroesevolved.assembly.BitKind;
import com.jayptucker.heroesevolved.assembly.Chips;
import com.jayptucker.heroesevolved.assembly.MachineKind;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientWorks;
import com.jayptucker.heroesevolved.client.effects.setpiece.AssemblyShapes.Doing;
import com.jayptucker.heroesevolved.client.effects.setpiece.AssemblyShapes.Frame;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.WorkPayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AssemblyShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * What of Matter Assembly's is there for as long as it's there: every piece and machine anybody has out ({@link ClientWorks}), the Matter
 * going round whoever carries it, and the Big Machine round whoever's in it. What only happens once is {@link AssemblyArt} and
 * {@link AssemblyActs}.
 */
final class AssemblyWorks {
    private static final String POWER = ModAbilities.MATTER_ASSEMBLY_ID.getPath();
    private AssemblyWorks() {}

    static float clock(Canvas c) { return c.tick() % 24000 + c.tickPartial(); }

    /** Whether anybody has anything of theirs standing about, or any Matter going round them. */
    static boolean live() { return !ClientWorks.all().isEmpty() || ClientReserves.any(POWER); }
    static void drawLive(Canvas c) {
        for (ClientWorks.Shown s : ClientWorks.all()) {
            Vec3 at = s.at(c.partial);
            if (at.distanceToSqr(c.camera()) > (s.turned() == 2 ? 240 * 240 : 110 * 110)) continue;
            work(c, s, at);
        }
        if (!ClientReserves.any(POWER)) return;
        for (ClientReserves.Held h : ClientReserves.drawn(POWER)) {
            if (!(c.level.getEntity(h.entity) instanceof LivingEntity body) || !body.isAlive() || body.position().distanceToSqr(c.camera()) > 64 * 64) continue;
            if (h.flag(Chips.WALKING)) suit(c, body, h);
            if (!body.isInvisible()) orbit(c, body, h);
        }
    }

    // ------------------------------------------------------------------ their Matter

    /** A chip: a bit of amber that isn't anything yet. */
    static void chip(Canvas c, Vec3 at, float turn, float size, float alpha) {
        if (alpha < .02F) return;
        if (c.glow()) c.glow(at, size * 2.6F, HONEY, .15F * alpha);
        if (c.solid()) c.box(at, size * alpha, size * .65F * alpha, size * .5F * alpha, turn, turn * .7F, 0, AMBER, 1);
    }
    /**
     * It goes round them, and anybody can count it: one ring, two from Level 10, three from 20. In your own eyes the chips that would
     * pass through the view aren't drawn. From 20, every so often, two of them touch, turn into something, and think better of it.
     */
    private static void orbit(Canvas c, LivingEntity body, ClientReserves.Held h) {
        if (c.soft()) return;
        Minecraft mc = Minecraft.getInstance();
        boolean self = body == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
        float clock = clock(c), partial = h.shown - Mth.floor(h.shown);
        int n = Math.min(40, Mth.ceil(h.shown)), rings = h.capacity >= 40 ? 3 : h.capacity >= 32 ? 2 : 1;
        Vec3 feet = body.getPosition(c.partial);
        double y = body.isCrouching() ? .92 : 1.15;
        float idea = rings == 3 && n > 30 ? clock % 260 : 1000;
        for (int i = 0; i < n; i++) {
            int j = i % rings, each = Mth.ceil(n / (float) rings);
            float g = (i / rings) / (float) each * TAU + clock * .05F * (j % 2 == 1 ? -1 : 1), r = .72F + .13F * j, tilt = j == 0 ? .25F : j == 1 ? -.4F : .1F;
            Vec3 at = feet.add(Mth.cos(g) * r, y + .12 * (j - 1) * (rings - 1) * .5 + Mth.sin(g + j) * r * tilt, Mth.sin(g) * r);
            if (self && at.distanceToSqr(c.camera()) < .8) continue;
            if (i == 0 && idea < 34) {
                float k = smooth(0, 7, idea) * (1 - smooth(27, 34, idea));
                MachineKind[] all = MachineKind.values();
                new AssemblyShapes(c).sized(at, .13F * k).machine(all[(int) (hash(body.getId(), (int) (clock / 260)) * all.length) % all.length], Frame.of(at, clock * 4), Doing.NOTHING);
                continue;
            }
            chip(c, at, i * 5.1F + clock * .13F, .052F, i == n - 1 && partial > .02F ? partial : 1);
        }
        // One of each, folded, at their belt; and with nothing left, there's still the rule in their pocket.
        if (self || h.flag(Chips.WALKING)) return;
        Frame hip = Frame.of(feet.add(0, body.isCrouching() ? .62 : .78, 0), Mth.rotLerp(c.partial, body.yBodyRotO, body.yBodyRot));
        AssemblyShapes a = new AssemblyShapes(c);
        if (rings > 1) for (int i = 0; i < 5; i++) { float g = -1.15F + i * .575F; a.folded(hip.yaw(-g).on(.17 + .1 * Math.abs(Math.sin(g)), 0, 0).yaw(HALF).roll(.2F), .34); }
        if (n == 0) for (int i = 0; i < 3; i++) a.box(hip.on(-.17, .08 + .05 * i, .09).roll(i % 2 == 0 ? .35F : -.35F), .012, .025, .11, i % 2 == 0 ? HONEY : AMBER);
    }

    // ------------------------------------------------------------------ one of their things

    private static float look(Frame f, Vec3 at) { Vec3 d = at.subtract(f.p()); return (float) -Math.atan2(d.dot(f.z()), d.dot(f.x())); }

    private static void work(Canvas c, ClientWorks.Shown s, Vec3 at) {
        float partial = c.partial, clock = clock(c) + s.id * 7 % 97, gone = s.gone(partial), e = s.age(partial) - AssemblyGeometry.FLIES;
        AssemblyShapes a = new AssemblyShapes(c);
        Frame f = Frame.of(at, s.yaw(partial));
        if (s.ghost()) {
            a.ghost((s.flag(WorkPayload.REFUSED) ? .22F : .8F) * (.85F + .15F * Mth.sin(clock * .5F)));
            shape(a, s, f, clock, partial);
            return;
        }
        // It's still on its way from their hand. What it's to be put to is still there.
        if (e < 0 && !s.flag(WorkPayload.FOLDED)) { if (s.from != null) lone(a, s, s.from, f, clock, partial); return; }
        float size = s.turned() != 0 || s.flag(WorkPayload.ROLLING) || s.flag(WorkPayload.FOLDED) || s.flag(WorkPayload.SHOULDER) ? 1 : s.machine != null && s.from != null ? opens(e + 1.5F, AssemblyGeometry.OPENS) : opens(e, AssemblyGeometry.OPENS);
        if (gone >= 0) {
            size *= 1 - smooth(0, s.broken ? 3 : 7, gone);
            if (s.broken) burst(c, at.add(0, .6, 0), gone, s.machine != null ? 14 : 7, s.id);
            if (size < .02F) return;
        }
        if (s.flag(WorkPayload.UNSEEN)) a.ghost(.3F); else if (s.flag(WorkPayload.MENDING)) a.ghost(.55F);
        if (size < .999F || size > 1.001F) a.sized(at.add(0, .6, 0), size);
        shape(a, s, f, clock, partial);
        if (s.machine == null) return;
        // The moment they do.
        if (gone < 0) { clack(c, at.add(0, .7, 0), e - 2, 1); clack(c, at.add(0, .7, 0), s.doubled(partial) - AssemblyGeometry.FLIES, .8F); }
    }

    private static void shape(AssemblyShapes a, ClientWorks.Shown s, Frame f, float clock, float partial) {
        switch (s.turned()) {
            case 1 -> { a.lift(f, Math.max(0, f.p().y - s.aim().y), s.turn(partial)); return; }
            case 4 -> { a.scarecrow(f, clock); return; }
            default -> {}
        }
        if (s.machine == null) { lone(a, s, s.bit, f, clock, partial); return; }
        boolean up = s.flag(WorkPayload.CLIMBS);
        if (up) f = f.on(.35, .2, 0).pitch(HALF);
        Vec3 out = Vec3.ZERO;
        float went = s.went(partial), look = 0, tip = 0, k = 0, idle = .5F * Mth.sin(clock * .03F);
        boolean aims = s.aim().lengthSqr() > 1e-4;
        switch (s.machine) {
            case CHOPPER -> k = went < AssemblyGeometry.CHOP_LANDS ? sq(went / AssemblyGeometry.CHOP_LANDS) : 1 - smooth(9, 34, went);
            case KICKER -> k = s.turn(partial) > .01F ? -.09F * s.turn(partial) : went < 2 ? went / 2 : 1 - smooth(4, 15, went);
            case SNAPPER -> k = went < 2 ? went / 2 : 1 - smooth(AssemblyGeometry.HOLDS, AssemblyGeometry.HOLDS + 14, went);
            case RUNAWAY -> k = s.flag(WorkPayload.ROLLING) ? Mth.clamp(went / AssemblyGeometry.RUN_TICKS, 0, 1) : 0;
            case SHUTTER -> {
                float in = went < 1 ? went : 1 - smooth(9, 24, went);
                if (aims && went < 24) { Vec3 d = s.aim().subtract(f.at(0, 1.02, 0)); out = new Vec3(d.dot(f.x()), d.y, d.dot(f.z())).scale(in); look = Mth.lerp(in, idle, Mth.clamp(look(f, s.aim()), -1.4F, 1.4F)); } else look = idle;
            }
            case FLINGER -> { k = went < AssemblyGeometry.FLING_LANDS ? sq(went / AssemblyGeometry.FLING_LANDS) : 1 - smooth(9, 32, went); if (aims) look = look(f, s.aim()); }
            case THROWER -> {
                float in = went < 1 ? went : 1 - smooth(24, 50, went);
                k = 1 - smooth(1, 14, went);
                if (aims) {
                    Vec3 d = s.aim().subtract(f.at(0, 1.12, 0));
                    float to = look(f, s.aim());
                    look = Mth.lerp(in, idle * 1.6F, to);
                    tip = in * (float) Math.atan2(d.y, d.horizontalDistance());
                } else look = idle * 1.6F;
            }
            case ERRAND -> { k = went < 40 ? 1 - smooth(26, 40, went) : 0; look = idle; }
            default -> {}
        }
        a.machine(s.machine, f, new Doing(k, s.rolled(partial), look, tip, clock, out));
        if (s.third != null && s.doubled(partial) > AssemblyGeometry.FLIES) a.small(s.third, third(s.machine, f), clock * .1F);
    }
    private static float sq(float v) { return v * v; }
    /** Where a third piece goes on each of them. */
    private static Frame third(MachineKind kind, Frame f) {
        return switch (kind) {
            case CHOPPER -> f.on(0, 2.78, 0);
            case KICKER -> f.on(-1.02, .06, 0);
            case SNAPPER -> f.on(-.55, .1, 0);
            case CART -> f.on(-.78, .56, 0);
            case RUNAWAY -> f.on(0, .62, -.34);
            case SAW -> f.on(0, .52, -.18);
            case SHUTTER -> f.on(-.12, .06, 0);
            case FLINGER -> f.on(-.44, .12, 0);
            case THROWER -> f.on(0, .28, 0);
            case ERRAND -> f.on(-.02, 1, 0);
        };
    }

    private static void lone(AssemblyShapes a, ClientWorks.Shown s, BitKind bit, Frame f, float clock, float partial) {
        if (s.flag(WorkPayload.FOLDED)) {
            // It's lying where it fell, and it would like picking up.
            a.folded(f.on(0, .2 + .04 * Math.sin(clock * .12F), 0).yaw(clock * .04F).pitch(.5F), 1.15);
            a.pin(f.on(0, .06, 0), .05);
            return;
        }
        float went = s.went(partial);
        switch (bit) {
            case PLATE -> {
                boolean flat = s.flag(WorkPayload.FLAT);
                a.pane(f.on(flat ? .5 * 0 : 0, flat ? .5 : 1, 0), flat ? AssemblyGeometry.PLATE * .5 : .5, flat ? .5 : 1, Math.max(1, s.size) * .5, flat);
            }
            case BLADE -> { if (s.flag(WorkPayload.HUNG)) a.blade(f.on(-.35, .4, 0).pitch(PI).on(-.5, 0, 0), 1.5, .13); else a.set(f); }
            case SPRING -> {
                a.spring(f, went < 24 ? pop(went) : 0, Math.clamp(s.size, 1, 3));
                if (s.flag(WorkPayload.LANDS)) AssemblyActs.arc(a.canvas(), f.p().add(0, .4, 0), s.aim(), clock, .7F);
            }
            case WHEEL -> { if (s.flag(WorkPayload.ROLLING)) a.wheel(f.on(0, .5, 0), .46, s.rolled(partial) / .46F); else a.turning(f, clock * .16F); }
            case EYE -> {
                float open = blink(clock), look = s.aim().lengthSqr() > 1e-4 ? look(f, s.aim()) : clock * .035F;
                if (s.flag(WorkPayload.SHOULDER)) a.eye(f.on(0, .05 * Math.sin(clock * .1F), 0), .15, open);
                else if (s.turned() == 2) { a.stalk(f, .6, clock * .05F, 1); lamp(a.canvas(), f.p().add(0, .78, 0), clock * .05F); }
                else if (s.flag(WorkPayload.HUNG)) a.hanging(f, look, clock * .9F, open);
                else { a.stalk(f, .57, look, open); if (s.flag(WorkPayload.GUARD)) { a.box(f, 0, 1.12, 0, .24, .03, .24, RESIN); a.box(f, 0, 1.17, 0, .12, .03, .12, RESIN); } }
            }
        }
    }
    /** The light at the top: two beams going round, a long way. */
    private static void lamp(Canvas c, Vec3 at, float turn) {
        if (c.solid()) return;
        for (int s = 0; s < 2; s++) {
            Vec3 way = new Vec3(Math.cos(turn) * (s == 0 ? 1 : -1), -.03, Math.sin(turn) * (s == 0 ? -1 : 1));
            if (c.glow()) { c.line(at, at.add(way.scale(46)), 1.5F, HONEY, .3F, 0); c.line(at, at.add(way.scale(26)), .5F, SPARK, .5F, 0); }
        }
        if (c.glow()) { c.glow(at, 2.4F, HONEY, .55F); c.glow(at, .8F, SPARK, .8F); }
    }

    /** The moment two of them lock. */
    static void clack(Canvas c, Vec3 at, float e, float size) {
        if (e < 0 || e > 14 || c.solid()) return;
        float out = 1 - e / 14;
        for (int i = 0; i < 9; i++) {
            float g = i * TAU / 9 + .2F;
            Vec3 d = new Vec3(Math.cos(g) * .75, Math.sin(g), Math.cos(g) * .5 - Math.sin(g) * .3).normalize();
            double r = size * (.35 + .1 * e);
            if (c.glow()) c.line(at.add(d.scale(r)), at.add(d.scale(r + size * .45 * out)), .05F * size, SPARK, out, 0);
            else c.line(at.add(d.scale(r)), at.add(d.scale(r + size * .45 * out)), .1F * size, DEEP, .5F * out, 0);
        }
        if (c.glow()) c.glow(at, .9F * size, SPARK, .8F * Math.max(0, 1 - e / 7));
    }
    /** It's broken: bits. */
    static void burst(Canvas c, Vec3 at, float e, int n, int seed) {
        float out = 1 - e / ClientWorks.GOING;
        if (out <= 0) return;
        for (int i = 0; i < n; i++) {
            Vec3 d = new Vec3(hash(seed, i) - .5, hash(seed, i + 40) * .7 - .1, hash(seed, i + 80) - .5).normalize();
            chip(c, at.add(d.scale(.25 + .16 * e)).add(0, -.012 * e * e, 0), i + e * .4F, .11F, out);
        }
    }

    // ------------------------------------------------------------------ the Big Machine

    /**
     * Everything they had out, built round them, and it's got legs. It walks as they walk: a leg either side, a frame up their back, a
     * hammer for a right arm and a saw for a left, and an eye on top that looks where they do. In your own eyes there's only the arms.
     */
    private static void suit(Canvas c, LivingEntity body, ClientReserves.Held h) {
        Minecraft mc = Minecraft.getInstance();
        boolean self = body == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
        float partial = c.partial, t = h.since(Chips.WALKING, partial), in = smooth(5, 16, t);
        if (in <= .01F) return;
        float speed = Math.min(1, body.walkAnimation.speed(partial)), step = body.walkAnimation.position(partial) * .6662F, clock = clock(c);
        ArmPose pose = ClientArmPoseState.get(body.getId());
        float age = pose == null ? 99 : ClientArmPoseState.ageTicks(body.getId());
        float right = pose == ArmPose.MATTER_FIST_RIGHT ? strike(age) : pose == ArmPose.MATTER_BIG_LEAP ? strike(age - 10) : pose == ArmPose.MATTER_BIG_VOLLEY || pose == ArmPose.MATTER_BIG_CHARGE ? .55F * Math.min(1, age / 4) : 0;
        float left = pose == ArmPose.MATTER_FIST_LEFT ? strike(age) : pose == ArmPose.MATTER_BIG_LEAP ? strike(age - 10) : pose == ArmPose.MATTER_BIG_VOLLEY || pose == ArmPose.MATTER_BIG_CHARGE ? .55F * Math.min(1, age / 4) : 0;
        float yaw = self ? body.getViewYRot(partial) : Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot);
        Vec3 feet = body.getPosition(partial);
        double hip = 1.12 + .05 * Math.abs(Math.sin(step)) * speed - .5 * (1 - in);
        AssemblyShapes a = new AssemblyShapes(c);
        if (in < 1) a.sized(feet.add(0, 1.4, 0), .4F + .6F * in);
        Frame f = Frame.of(feet.add(0, hip, 0), yaw);
        if (!self) {
            for (int s = -1; s <= 1; s += 2) {
                float g = .62F * Mth.cos(step) * speed * -s;
                boolean air = !body.onGround();
                // The foot that's coming forward is picked up; the other one's got all of it on it.
                double up = air ? 0 : .22 * speed * Math.max(0, Mth.sin(step) * s);
                Frame leg = f.on(0, up, s * .58).pitch(g + (air ? .35F * s : 0));
                a.pin(leg, .15);
                a.coil(leg.on(0, -.62, 0), .58, .17, 3);
                Frame shin = leg.on(0, -.62, 0).pitch(-g * .8F);
                a.pin(shin, .1);
                a.box(shin, 0, -.2, 0, .08, .22, .1, HONEY);
                a.floor(shin.on(.1, -.42, 0), .27, .38);
                a.plate(f.on(.02, .3, s * .62).yaw(HALF), .36, .32);
                a.box(f, -.42, .95, s * .5, .06, .95, .06, AMBER);
            }
            a.box(f, 0, .02, 0, .3, .05, .62, DEEP);
            a.plate(f.on(-.45, .75, 0), .44, .5);
            a.box(f, -.42, 1.88, 0, .06, .06, .6, HONEY);
            a.pin(f.on(-.4, 1.9, 0), .11);
            a.eye(f.on(-.3, 2.22, 0).yaw((float) -Math.toRadians(Mth.wrapDegrees(body.getViewYRot(partial) - yaw))).pitch((float) -Math.toRadians(body.getViewXRot(partial)) * .6F), .26, blink(clock));
            // How much of everything there is in it.
            for (int i = 0; i < Math.min(8, h.growth + 3); i++) a.small(BitKind.values()[i % 5], f.on(-.55, .35 + .4 * (i / 2), (i % 2 == 0 ? .28 : -.28)).yaw(PI), clock * .2F);
        }
        double shoulder = self ? .28 : 1.3;
        float swing = .16F * Mth.sin(step) * speed;
        Frame r = f.on(self ? .15 : -.1, shoulder, self ? .78 : .86).yaw(self ? .14F : 0).pitch(Mth.lerp(right, self ? -.35F : -.75F, self ? .22F : .1F) + (right > 0 ? 0 : swing) + wind(pose, ArmPose.MATTER_FIST_RIGHT, age)),
                l = f.on(self ? .15 : -.1, shoulder, self ? -.78 : -.86).yaw(self ? -.14F : 0).pitch(Mth.lerp(left, self ? -.35F : -.75F, self ? .22F : .1F) - (left > 0 ? 0 : swing) + wind(pose, ArmPose.MATTER_FIST_LEFT, age));
        // Each arm's on a spring, and that's what's behind a blow.
        double far = self ? .55 : .8;
        if (!self) for (int s = 0; s < 2; s++) { a.pin(s == 0 ? r : l, .17); if ((s == 0 ? right : left) > .05F) a.coil((s == 0 ? r : l).pitch(-HALF), far * (s == 0 ? right : left) + .1, .12, 4); }
        r = r.on(far * right, 0, 0); l = l.on(far * left, 0, 0);
        for (Frame g : new Frame[]{r, l}) { if (!self) a.pin(g, .15); a.box(g, .55, 0, 0, .55, .07, .07, HONEY); a.box(g, .3, 0, 0, .2, .1, .1, AMBER); }
        // The hammer, and the saw, going round.
        a.box(r, 1.2, 0, 0, .22, .36, .25, AMBER); a.box(r, 1.2, 0, 0, .25, .09, .28, RESIN); a.box(r, 1.43, 0, 0, .03, .3, .2, SPARK);
        a.wheel(l.on(1.22, 0, 0), .33, clock * (left > 0 ? 1.6F : .4F), .05, true);
    }
    /** Back first, then all of it on the tick it lands, and slowly home. */
    private static float strike(float t) { return t < 1.5F ? 0 : t < 4 ? sq((t - 1.5F) / 2.5F) : t > 14 || t < 0 ? 0 : 1 - smooth(6, 14, t); }
    private static float wind(ArmPose pose, ArmPose mine, float t) { return pose == mine ? .6F * smooth(0, 1.5F, t) * (1 - smooth(1.5F, 3.5F, t)) : 0; }
}
