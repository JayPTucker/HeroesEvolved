package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.overgrowth.PushingUpDaisies;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shade.ShadeService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Go Under: down into your own shadow, and up out of any it touches. Tap to come up behind whoever you look at (or in the
 * shade you look at), hold to stay flat, and in the air you fall into the shadow on the ground below, however far. On the
 * run you go under the whole crowd's feet; sneaking you ride in somebody's shadow; after a dodge you come up behind whoever
 * struck at you.
 */
public final class GoUnder {
    /** Come Up Swinging: how many more times they can go straight down again, and until when. */
    private static final Map<UUID, int[]> SWINGS = new HashMap<>();

    private GoUnder() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Casts.running(p, Go.class) != null || LookUp.pinned(p)) return false;
        if (com.jayptucker.heroesevolved.entropy.MothEaten.holed(p)) { say(p, "shade.heroesevolved.holed_in"); return false; }
        Vec3 from = p.position();
        switch (how) {
            case SNEAK -> {
                Entity host = body(p, STEP);
                if (host == null) { say(p, "shade.heroesevolved.nobody"); return false; }
                Shadows.Way way = reach(p, host);
                if (way == null) { short_(p, Shadows.fall(host).foot()); return false; }
                Casts.start(new Go(p, how, host, way));
            }
            case DODGE -> {
                LivingEntity foe = Press.evaded(p);
                if (foe == null) foe = aimed(p, 12);
                if (foe == null) { Casts.start(new Go(p, Press.TAP, null, null)); break; }
                Shadows.Way way = reach(p, foe);
                if (way == null) { short_(p, Shadows.fall(foe).foot()); return false; }
                Casts.start(new Go(p, how, foe, way));
            }
            default -> Casts.start(new Go(p, how, null, null));
        }
        sound(p, from, SoundEvents.WOOL_BREAK, .8F, .5F);
        return true;
    }

    /** Pressed again while under: up and out of the shadow they ride in, or the other keys, from below. */
    static boolean again(ServerPlayer p, Move move) {
        Go go = Casts.running(p, Go.class);
        if (go == null) return Under.carried(p);
        if (move == Move.GO_UNDER) { go.out = true; return true; }
        // From below your shadow can still take hold, or close over a light; it can't strike.
        if (move == Move.STAY_PUT || move == Move.LIGHTS_OUT) return false;
        if (move == Move.UNDERHAND) { go.swing = true; go.out = true; return true; }
        return true;
    }

    /** Whoever is looked at: a body, a boat, a cart. */
    static @Nullable Entity body(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), end = aim(p, range);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1.5), e -> !e.isSpectator() && e.isPickable() && e != p.getVehicle(), .5F);
        if (hit != null) return hit.getEntity();
        Vec3 at = aim(p, range);
        return p.serverLevel().getEntities(p, new AABB(at, at).inflate(6), e -> e.isPickable() && !e.isSpectator() && (Shadows.fall(e).off(at) < 1 || e.position().distanceToSqr(at) < 3))
                .stream().min(Comparator.comparingDouble(e -> e.position().distanceToSqr(at))).orElse(null);
    }

    /** One going under, from the first bend of the knees to standing somewhere else. */
    static final class Go extends Casts.Cast {
        private final Press how;
        private @Nullable Entity target;
        private @Nullable Shadows.Way way;
        private Under.State under;
        private Umbra.Away shadow;
        private int arrive = -1, rose = -1;
        private double breath;
        private boolean flat, riding, road;
        boolean out, swing;
        private final List<UUID> passed = new ArrayList<>();
        /** Mobs of theirs that came along: nothing hides them but they turn up. */
        private final List<Mob> pets = new ArrayList<>();

        Go(ServerPlayer p, Press how, @Nullable Entity target, @Nullable Shadows.Way way) {
            super(p, NewPowers.SHADE);
            this.how = how; this.target = target; this.way = way;
            under = Under.begin(p, Under.Mode.DROP);
            shadow = swings(p) ? null : Umbra.UMBRA.take(p, p.position());
            breath = has(p, "long_breath") ? LONG_BREATH : BREATH;
            pose(p, how == Press.SPRINT ? ArmPose.SHADE_DIVE : ArmPose.SHADE_DROP, DROP + 4);
            Vec3 at = Shadows.fall(p).foot();
            show(p, Piece.SHADE_HOLE, at, at.add(0, 1, 0), 1, p);
            if (has(p, "long_breath") && how != Press.SNEAK) friends(p, 3.2, 1);
        }

        /** Friends who go under with them: each is in the state too, riding in this shadow. */
        void friends(ServerPlayer p, double radius, int most) {
            int n = 0;
            for (LivingEntity f : Casts.friends(p, p.position(), radius, false)) {
                if (n >= most) break;
                if (f instanceof ServerPlayer friend && !Under.is(friend)) { Under.ride(friend, p, true); n++; }
                else if (f instanceof Mob mob) { pets.add(mob); n++; }
            }
        }

        /** The key that keeps them down: Follow Me Down has one of its own, and letting go of that is what brings everyone up. */
        String key = Move.GO_UNDER.key;
        private boolean held() { return Press.held(p, key); }

        @Override protected boolean tick() {
            if (Under.of(p) != under) return false;
            if (rose >= 0) return true;
            if (arrive >= 0) return travelling();
            if (age < DROP) return true;
            if (age == DROP && PushingUpDaisies.roots(p, p.position())) { Under.up(p, null); return false; }
            if (riding) return ride();
            if (flat) return lie();
            switch (how) {
                case SNEAK -> { riding = true; com.jayptucker.heroesevolved.duplication.Reactions.door(p, target); Under.ride(p, target, false); flag(p, SINKING, false); pose(p, ArmPose.SHADE_UNDER, 40); return true; }
                case DODGE -> { return go(way, 3); }
                case AIR -> {
                    Shadows.Fall fall = Shadows.drop(level, p.position(), 1.8, false);
                    Vec3 foot = fall.foot();
                    double g = Shadows.ground(level, foot.x, foot.y, foot.z, .6, .6);
                    if (Double.isNaN(g) || foot.y > p.getY() + 1) { Under.up(p, null); say(p, "shade.heroesevolved.no_ground"); return false; }
                    int ticks = Math.clamp((int) (p.getY() - foot.y) / 6, 4, 16);
                    Under.turn(under, Under.Mode.WAY, foot, ticks);
                    arrive = age + ticks; way = new Shadows.Way(List.of(p.position(), foot), 0, p.getY() - foot.y, true);
                    show(p, Piece.SHADE_FALL, p.position(), foot, 1, p);
                    return true;
                }
                case SPRINT -> {
                    Vec3 look = StyleHits.level(p);
                    way = Shadows.toward(p, p.position().add(look.scale(8.5)), ShadeService.level(p), 99, 0, 10);
                    under(way);
                    return go(way, 9);
                }
                default -> {
                    if (held() && age < Press.HOLD) return true;
                    if (held()) { lieDown(); return true; }
                    return step();
                }
            }
        }

        /** A tap: up out of the shadow of whoever they look at, or the shade they look at. */
        private boolean step() {
            // An enemy's late image: its shadow leads to them.
            Shadows.Way road = HoldThatPose.leads(p);
            if (road != null) { target = HoldThatPose.runner(p); way = road; return go(road, 0); }
            Entity body = body(p, STEP);
            if (body != null) {
                Shadows.Way to = ShadeService.reach(p, body);
                if (to != null) { target = body; way = to; return go(to, 0); }
            }
            Vec3 at = body == null ? aimedGround(p, STEP) : Shadows.fall(body).foot();
            // Anybody's shadow there is as good as shade; else the nearest dark to where they look.
            LivingEntity near = level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(8), t -> t != p && t.isAlive() && Shadows.fall(t).lies() && Shadows.fall(t).off(at) < 1.1)
                    .stream().min(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).orElse(null);
            if (near != null) { Shadows.Way to = ShadeService.reach(p, near); if (to != null) { target = near; way = to; return go(to, 0); } }
            Vec3 dark = body != null ? null : !Shadows.lit(level, at) ? at : Shadows.dark(level, at, 3);
            Shadows.Way to = dark == null ? null : Shadows.walk(level, Shadows.fall(p).foot(), dark, ShadeService.level(p), weight(p), DARK);
            if (to != null && to.got() && to.lit() <= stretch(p)) { way = to; return go(to, 0); }
            if (dark == null) say(p, "shade.heroesevolved.no_shade"); else short_(p, at);
            Umbra.UMBRA.done(p, shadow, p.position()); shadow = null;
            Under.rise(p, p.position(), COME_UP); rose = age;
            pose(p, ArmPose.SHADE_COME_UP, COME_UP + 5);
            return true;
        }

        private boolean go(Shadows.Way way, int ticks) {
            if (ticks == 0) ticks = Math.clamp((int) Math.round(way.total() / 3.4), 3, 9);
            Under.turn(under, Under.Mode.WAY, way.end(), ticks);
            arrive = age + ticks;
            show(p, Piece.SHADE_SLIP, way.points().getFirst(), way.end(), ticks / 10.0, p);
            return true;
        }

        private boolean travelling() {
            if (age < arrive) {
                double k = 1 - (arrive - age) / (double) Math.max(1, under.ticks);
                // Nobody tells the server where a body underground is but this (its own client goes the same way).
                p.setPos(way.at(k));
                return true;
            }
            if (how == Press.AIR && held() && !out) { p.setPos(way.end()); lieDown(); arrive = -1; return true; }
            arrive();
            return true;
        }

        /** There: a hole opens behind whoever it is, and a moment later they are standing in it. */
        private void arrive() {
            Vec3 at = way == null ? p.position() : way.end();
            float yaw = p.getYRot();
            LivingEntity foe = target instanceof LivingEntity t && t.isAlive() ? t : null;
            if (target != null) {
                Vec3 back = behind(target.position(), target.getYHeadRot(), .9 + target.getBbWidth() * .5);
                double g = Shadows.ground(level, back.x, target.getY(), back.z, 1.2, 1.6);
                at = Double.isNaN(g) ? Shadows.fall(target).foot() : new Vec3(back.x, g, back.z);
                Vec3 to = target.position().subtract(at);
                yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            }
            if (!Under.rise(p, at, COME_UP) && !Under.rise(p, null, COME_UP)) { Under.up(p, null); return; }
            if (target != null) p.teleportTo(level, p.getX(), p.getY(), p.getZ(), yaw, Math.clamp(p.getXRot(), -20, 25));
            com.jayptucker.heroesevolved.duplication.Reactions.door(p, target);
            rose = age;
            pose(p, how == Press.SPRINT ? ArmPose.SHADE_COME_UP_RUN : ArmPose.SHADE_COME_UP, COME_UP + 5);
            if (how == Press.SPRINT) StyleMotion.push(p, StyleHits.level(p).scale(.75).add(0, .12, 0));
            Umbra.UMBRA.done(p, shadow, under.entered); shadow = null;
            for (Mob pet : pets) if (pet.isAlive()) pet.teleportTo(p.getX(), p.getY(), p.getZ());
            ShadeNodes.cameUp(p);
            if (foe != null && Casts.foe(p, foe)) {
                if (unseen(p, foe)) Umbra.UMBRA.glow(p, .1);
                if (foe instanceof Mob mob && mob.getTarget() == p && !Casts.boss(foe)) mob.setTarget(null);
                if (has(p, "come_up_swinging") || swing) { LivingEntity t = foe; Casts.start(later(p, COME_UP, () -> swing(p, t))); }
            } else if (swing) Casts.start(later(p, COME_UP, () -> { LivingEntity t = aimed(p, 4); if (t != null) swing(p, t); }));
            if (has(p, "come_up_swinging")) again(p);
        }

        /** Under the whole crowd's feet: every one of them loses sight of where they were. */
        private void under(Shadows.Way way) {
            for (LivingEntity t : StyleHits.foes(p, p.position().lerp(way.end(), .5), 7)) {
                if (new Shadows.Fall(way.points().getFirst(), way.end(), Shadows.fall(p).light(), true).off(t.position()) > 1.3 || passed.contains(t.getUUID())) continue;
                passed.add(t.getUUID());
                if (t instanceof Mob mob && mob.getTarget() == p && !Casts.boss(t)) mob.setTarget(null);
                t.setDeltaMovement(t.getDeltaMovement().scale(.2));
                Umbra.UMBRA.glow(p, .05);
            }
        }

        private void lieDown() {
            flat = true;
            Vec3 light = null;
            if (ShadeService.level(p) >= EVENING) {
                Shadows.Fall own = Shadows.fall(p);
                boolean low = Shadows.low(level) && own.light().kind() != Shadows.Kind.LAMP && own.light().kind() != Shadows.Kind.NONE;
                boolean lamp = own.light().kind() == Shadows.Kind.LAMP && own.light().lamp() != null && own.light().lamp().distanceTo(p.position()) < 6;
                Vec3 away = own.light().away(p.position());
                if ((low || lamp) && StyleHits.level(p).dot(away) > .85) light = away.scale(low ? ROAD : ROAD_LAMP);
            }
            if (light != null) {
                // The Evening Road: the whole length of it, in one breath, over whatever lies in the way.
                Shadows.Way along = Shadows.walk(level, Shadows.fall(p).foot(), p.position().add(light), 30, 0, light.length() * 1.6);
                if (along.points().size() > 24) {
                    road = true; way = along;
                    int ticks = Math.clamp((int) (along.total() / 3.2), 10, 70);
                    show(p, Piece.SHADE_ROAD, along.points().getFirst(), along.end(), ticks / 40.0, p);
                    Under.turn(under, Under.Mode.WAY, along.end(), ticks);
                    arrive = age + ticks;
                    say(p, "shade.heroesevolved.evening_road");
                    return;
                }
            }
            Under.turn(under, Under.Mode.FLAT, p.position(), 0);
            ShadeNodes.wentFlat(p);
        }

        private boolean lie() {
            if (!held() || out) { rise(); return true; }
            Vec3 at = Crawl.spot(p.position(), under.face);
            boolean lit = Shadows.lit(level, at);
            OverexertionService.drain(p, lit ? .2 : .11);
            if (lit && !Umbra.UMBRA.surging(p)) { if (--breath <= 0) { say(p, "shade.heroesevolved.out_of_breath"); Under.up(p, p.position()); rose = age; return true; } }
            else breath = Math.min(has(p, "long_breath") ? LONG_BREATH : BREATH, breath + 1);
            under.breath = breath;
            if (age % 16 == 0 && under.speed > .1) sound(p, p.position(), SoundEvents.WOOL_STEP, .12F, .5F);
            return true;
        }

        private boolean ride() {
            if (target == null || Under.host(p) == null) { return Under.is(p); }
            boolean hostile = target instanceof ServerPlayer foe && !Allies.allied(p, foe);
            if (out || hostile && age > RIDE_PLAYER) {
                way = null;
                if (hostile && age > RIDE_PLAYER) say(p, "shade.heroesevolved.out_of_breath");
                arrive();
                return true;
            }
            OverexertionService.drain(p, .06);
            return true;
        }

        private void rise() {
            if (!Under.rise(p, null, COME_UP)) {
                // No room to stand: a shadow under a door. It waits until there is, and they can crawl on.
                if (age % 20 == 0) say(p, "shade.heroesevolved.no_room");
                if (out || age % 5 == 0 && !held()) { if (++stuck > 12) { Under.up(p, null); rose = age; } }
                return;
            }
            rose = age;
            pose(p, ArmPose.SHADE_COME_UP, COME_UP + 5);
            Umbra.UMBRA.done(p, shadow, p.position()); shadow = null;
            for (Mob pet : pets) if (pet.isAlive()) pet.teleportTo(p.getX(), p.getY(), p.getZ());
            ShadeNodes.cameUp(p);
            if (swing || has(p, "come_up_swinging")) Casts.start(later(p, COME_UP, () -> { LivingEntity t = aimed(p, 4); if (t != null) swing(p, t); }));
        }
        private int stuck;

        @Override protected void end() {
            Umbra.UMBRA.done(p, shadow, p.position());
            if (rose < 0 && Under.of(p) == under) Under.up(p, null);
        }
        @Override protected boolean loose() { return rose >= 0; }
    }

    // ---- Come Up Swinging

    /** Out of the ground, and the fist with it. */
    private static void swing(ServerPlayer p, LivingEntity t) {
        if (!t.isAlive() || t.level() != p.level() || t.distanceToSqr(p) > 20) return;
        pose(p, ArmPose.SHADE_BOTH, 10);
        show(p, Piece.SHADE_SWING, p.position(), t.position(), 1, p);
        blow(p, t, damage(p, 3), p.position());
        Casts.move(t, StyleHits.level(p).scale(.35).add(0, .3, 0));
    }
    /** Three times running, without a wait or a shadow for it. */
    private static void again(ServerPlayer p) {
        int[] s = SWINGS.get(p.getUUID());
        long now = p.level().getGameTime();
        if (s == null || now > s[1]) s = new int[]{2, 0};
        else s[0]--;
        s[1] = (int) now + 50;
        SWINGS.put(p.getUUID(), s);
        if (s[0] > 0) com.jayptucker.heroesevolved.cooldown.CooldownService.reset(p, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, Move.GO_UNDER.key));
    }
    private static boolean swings(ServerPlayer p) {
        int[] s = SWINGS.get(p.getUUID());
        return s != null && has(p, "come_up_swinging") && s[0] > 0 && p.level().getGameTime() <= s[1];
    }
    static void forget(ServerPlayer p) { SWINGS.remove(p.getUUID()); }

    /** Whoever they rode with has gone to another world, and they with them: still down there. */
    static void on(ServerPlayer p, Entity host) { Press.forget(p); Casts.start(new Go(p, Press.SNEAK, host, null)); }

    /** Follow Me Down: everyone with them goes too. */
    static boolean together(ServerPlayer p) {
        if (Under.is(p) || Casts.running(p, Go.class) != null) return false;
        Go go = Casts.start(new Go(p, Press.TAP, null, null));
        go.key = "shade_follow_me_down";
        go.friends(p, 8, 8);
        return true;
    }
}
