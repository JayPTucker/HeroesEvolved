package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.overgrowth.PushingUpDaisies;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shade.ShadeService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Stay Put: a foe's own shadow gets hold of it. Tapped, hands climb out of it and keep its legs where they are; held, they
 * pull it down into the ground. A great hand catches a fall; on the run everyone whose shadow you tread on is held; hands
 * can be left waiting in any shadow; and after a dodge the attacker's own shadow has its arm.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class StayPut {
    /** A grip: whose, and which way the shadow lay when it closed. Move the light and it lets go. */
    private record Grip(ServerPlayer p, LivingEntity body, Vec3 lay, long until) {}
    private static final Map<UUID, Grip> GRIPS = new HashMap<>();
    private static final Map<UUID, Long> ARMS = new HashMap<>();

    private StayPut() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> {
                LivingEntity friend = falling(p);
                Casts.start(new Catch(p, friend == null ? p : friend));
                return true;
            }
            case SPRINT -> { Casts.start(new Tread(p)); return true; }
            case SNEAK -> {
                Vec3 at = aimedGround(p, LIGHT_RANGE);
                boolean shade = !Shadows.lit(p.level(), at) || p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(LIGHT_RANGE), t -> t != p && Shadows.fall(t).lies() && Shadows.fall(t).off(at) < .9).size() > 0;
                if (!shade) { say(p, "shade.heroesevolved.no_shade"); return false; }
                Shadows.Way way = Shadows.walk(p.level(), Shadows.fall(p).foot(), at, level(p), weight(p), DARK);
                if (!way.got() || way.lit() > stretch(p)) { short_(p, at); return false; }
                Casts.start(new Snare(p, at));
                return true;
            }
            default -> {}
        }
        LivingEntity foe = how == Press.DODGE ? Press.evaded(p) : null;
        if (foe == null && com.jayptucker.heroesevolved.combat.StyleHits.aimed(p, DARK, .6) == null && LookUp.press(p)) return true;
        if (foe == null) foe = aimed(p, DARK);
        if (foe == null) foe = LookUp.under(p);
        if (foe == null) { say(p, "shade.heroesevolved.nobody"); return false; }
        Shadows.Way way = reach(p, foe);
        if (way == null) { short_(p, Shadows.fall(foe).foot()); return false; }
        if (how == Press.DODGE) { arm(p, foe, 40); return true; }
        Casts.start(new Hold(p, foe, way));
        return true;
    }

    // ---- Being held

    /**
     * Its own shadow holds it for {@code ticks}. A boss isn't held: the hands drag at its feet. Catching holds anyone who
     * comes near enough to help. In a room lit from every side the shadows are thin, and in the hard light of the flare
     * they are black: half as long, twice as long.
     */
    static boolean hold(ServerPlayer p, LivingEntity t, int ticks, @Nullable Vec3 lay) {
        if (!Casts.foe(p, t)) return false;
        if (Casts.boss(t)) { drag(p, t, 20); return false; }
        ticks = (int) (ticks * ShadeNodes.thickness(p.level(), t.position()));
        if (t instanceof ServerPlayer) ticks = Math.min(ticks, 30);
        Captives.Captive c = Captives.hold(p, t, Captives.How.ROOTED, ticks);
        if (c == null) return false;
        GRIPS.put(t.getUUID(), new Grip(p, t, lay == null ? Shadows.fall(t).along() : lay, p.serverLevel().getGameTime() + ticks));
        Marks.GRIPPED.on(t, 1, ticks);
        show(p, Piece.SHADE_GRIP, Shadows.fall(t).foot(), t.position().add(0, 1, 0), 1, t, ticks);
        sound(p, t.position(), SoundEvents.WOOL_PLACE, 1, .5F);
        if (!t.onGround()) Casts.start(new Down(p, t, ticks));
        return true;
    }

    /** The hands drag at its feet: its next step or swing comes late. */
    static void drag(ServerPlayer p, LivingEntity t, int ticks) {
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(20, ticks), 3, false, false, true), p);
        ARMS.put(t.getUUID(), t.level().getGameTime() + Math.min(20, ticks));
        show(p, Piece.SHADE_GRIP, Shadows.fall(t).foot(), t.position().add(0, 1, 0), .8, t, 24);
        Marks.GRIPPED.on(t, .6, 24);
    }

    /** Its arm is caught by its own shadow: it can walk, but it can't strike. */
    static void arm(ServerPlayer p, LivingEntity t, int ticks) {
        pose(p, ArmPose.SHADE_CATCH_ARM, 14);
        if (t instanceof ServerPlayer) ticks = Math.min(ticks, 30);
        ARMS.put(t.getUUID(), t.level().getGameTime() + (Casts.boss(t) ? 20 : ticks));
        Marks.ARMED.on(t, 1, ticks);
        show(p, Piece.SHADE_ARM, Shadows.fall(t).foot(), Casts.centre(t), 1, t, ticks);
        sound(p, t.position(), SoundEvents.WOOL_PLACE, 1, .7F);
        if (unseen(p, t)) Umbra.UMBRA.glow(p, .1);
    }

    static void letGo(LivingEntity t) { Grip g = GRIPS.remove(t.getUUID()); if (g != null) { Captives.free(t, g.p); Marks.GRIPPED.off(t); } }

    @SubscribeEvent
    public static void strike(LivingIncomingDamageEvent event) {
        if (ARMS.isEmpty() || !(event.getSource().getDirectEntity() instanceof LivingEntity by)) return;
        Long until = ARMS.get(by.getUUID());
        if (until != null && by.level().getGameTime() < until) event.setCanceled(true);
    }

    static void tick(MinecraftServer server) {
        if (!ARMS.isEmpty()) ARMS.values().removeIf(until -> server.overworld().getGameTime() > until + 5);
        if (GRIPS.isEmpty()) return;
        for (Grip g : List.copyOf(GRIPS.values())) {
            long now = g.body.level().getGameTime();
            if (!g.body.isAlive() || now >= g.until || !Captives.bound(g.body)) { GRIPS.remove(g.body.getUUID(), g); continue; }
            if (now % 4 != 0) continue;
            // The foe's own shadow does the holding: swing it round, or light the ground until there is none, and it lets go.
            Shadows.Fall fall = Shadows.fall(g.body);
            if (fall.lies() && fall.along().dot(g.lay) < .1) { letGo(g.body); show(g.p, Piece.SHADE_SHUT, fall.foot(), fall.foot().add(0, 1, 0), .8, null); }
        }
    }

    // ---- The moves

    /** Hands climb out of its shadow. Kept held, they pull. */
    static final class Hold extends Casts.Cast {
        private final LivingEntity foe;
        private final Shadows.Way way;
        private final int touch;
        private final Umbra.Away shadow;
        private double deep;
        private boolean got, pulled;

        Hold(ServerPlayer p, LivingEntity foe, Shadows.Way way) {
            super(p, NewPowers.SHADE);
            this.foe = foe; this.way = way;
            touch = ShadeGeometry.touch(way.total());
            shadow = Umbra.UMBRA.take(p, way.end());
            pose(p, ArmPose.SHADE_GRAB, touch + 8);
            show(p, Piece.SHADE_HAND, way.points().getFirst(), way.end(), 1, p, p.getId());
        }

        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != level) return false;
            if (age < touch) return true;
            if (!got) {
                if (Shadows.fall(foe).off(way.end()) > HALF + 1.4 + foe.getBbWidth() * .4) { show(p, Piece.SHADE_SHUT, way.end(), way.end().add(0, 1, 0), .8, null); return false; }
                got = true;
                boolean unseen = unseen(p, foe);
                double bare = shadow == null && !Umbra.UMBRA.surging(p) ? Umbra.BARE : 1;
                boolean held = hold(p, foe, (int) (HELD * bare), null);
                if (unseen) Umbra.UMBRA.glow(p, .13);
                blow(p, foe, damage(p, 1), behind(foe.position(), foe.getYHeadRot(), .8));
                if (has(p, "catching")) Casts.start(new Catching(p, foe));
                if (!held) return false;
                if (has(p, "down_you_go") && !(foe instanceof ServerPlayer)) { Casts.start(new Swallow(p, foe)); return false; }
                return Press.held(p, Move.STAY_PUT.key) || age < Press.HOLD;
            }
            if (age < Math.max(touch, Press.HOLD)) return true;
            if (!Press.held(p, Move.STAY_PUT.key) || !Captives.bound(foe)) { spat(); return false; }
            if (!pulled) { pulled = true; pose(p, ArmPose.SHADE_PULL, 200); flag(p, SINKING, true); }
            OverexertionService.drain(p, .16);
            boolean person = foe instanceof ServerPlayer, dark = !Shadows.lit(level, foe.position());
            // To the knees, the waist, the neck; only in the dark, and never a player, right under.
            deep = Math.min(person ? .5 : dark ? 1.15 : .82, deep + .02 * Umbra.UMBRA.strength(p));
            Captives.hold(p, foe, deep > .4 && !person ? Captives.How.HELD : Captives.How.ROOTED, 12);
            GRIPS.put(foe.getUUID(), new Grip(p, foe, Shadows.fall(foe).along(), level.getGameTime() + 12));
            if (age % 4 == 0) Marks.SUNK.on(foe, deep, 12);
            // Right under, among a friend's roots: they are the tree's now.
            if (deep >= 1 && PushingUpDaisies.under(p, foe)) { GRIPS.remove(foe.getUUID()); deep = 0; return false; }
            if (age % 10 == 0) { sound(p, foe.position(), SoundEvents.WOOL_STEP, .6F, .5F); if (deep > .3) Casts.hurt(p, foe, damage(p, .55)); }
            return !person || age - touch < 30;
        }

        /** Coughed up: the ground gives it back all at once. */
        private void spat() {
            if (deep < .15 || !foe.isAlive()) return;
            Marks.SUNK.off(foe);
            letGo(foe);
            show(p, Piece.SHADE_SPAT, foe.position(), foe.position().add(0, 1, 0), deep, foe);
            Casts.move(foe, new Vec3(0, .35 + deep * .45, 0));
            blow(p, foe, damage(p, 5) * deep, foe.position().add(0, -1, 0));
            sound(p, foe.position(), SoundEvents.WARDEN_SONIC_CHARGE, .5F, 1.8F);
        }
        @Override protected void end() {
            flag(p, SINKING, false);
            if (deep > 0) { Marks.SUNK.off(foe); if (foe.isAlive()) letGo(foe); }
            Umbra.UMBRA.done(p, shadow, foe.level() == level ? foe.position() : way.end());
        }
    }

    /** Down You Go: straight under in one pull, and up again two seconds later, upside down. */
    private static final class Swallow extends Casts.Cast {
        private final LivingEntity foe;
        Swallow(ServerPlayer p, LivingEntity foe) { super(p, NewPowers.SHADE); this.foe = foe; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != level) return false;
            if (age == 16 && PushingUpDaisies.under(p, foe)) { GRIPS.remove(foe.getUUID()); return false; }
            if (age < 48) { Captives.hold(p, foe, Captives.How.HELD, 6); if (age % 4 == 1) Marks.SUNK.on(foe, Math.min(1.3, age * .14), 12); return true; }
            Marks.SUNK.off(foe); letGo(foe);
            show(p, Piece.SHADE_SPAT, foe.position(), foe.position().add(0, 1, 0), 1.3, foe);
            Casts.hurl(p, foe, new Vec3(0, .85, 0), damage(p, 3));
            blow(p, foe, damage(p, 6), foe.position().add(0, -1, 0));
            return false;
        }
        @Override protected void end() { Marks.SUNK.off(foe); }
    }

    /** Catching: anyone who comes near enough to help is held as well. */
    private static final class Catching extends Casts.Cast {
        private final LivingEntity first;
        private final Set<UUID> got = new HashSet<>();
        Catching(ServerPlayer p, LivingEntity first) { super(p, NewPowers.SHADE); this.first = first; got.add(first.getUUID()); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (!first.isAlive() || !Captives.bound(first) || got.size() > 5) return false;
            if (age % 5 == 0) for (LivingEntity t : StyleHits.foes(p, first.position(), 2.8)) if (got.add(t.getUUID())) {
                show(p, Piece.SHADE_HAND, first.position(), Shadows.fall(t).foot(), .5, null, p.getId());
                hold(p, t, 40, null);
            }
            return age < 100;
        }
    }

    /** What flies has a shadow on the ground too: the hands climb up to it and bring it down. */
    private static final class Down extends Casts.Cast {
        private final LivingEntity foe;
        private final int ticks;
        Down(ServerPlayer p, LivingEntity foe, int ticks) {
            super(p, NewPowers.SHADE);
            this.foe = foe; this.ticks = ticks;
            show(p, Piece.SHADE_PULL, Shadows.fall(foe).foot(), foe.position(), 1, foe, ticks);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.onGround() || !Captives.bound(foe)) return false;
            StyleMotion.push(foe, Shadows.fall(foe).foot().subtract(foe.position()).normalize().scale(.55));
            foe.resetFallDistance();
            return age < ticks;
        }
    }

    /** Everyone whose shadow they tread on, up to four. */
    private static final class Tread extends Casts.Cast {
        private final Set<UUID> got = new HashSet<>();
        private final Umbra.Away shadow;
        Tread(ServerPlayer p) { super(p, NewPowers.SHADE); shadow = Umbra.UMBRA.take(p, p.position()); pose(p, ArmPose.SHADE_TREAD, 30); flag(p, SINKING, true); }
        @Override protected boolean tick() {
            for (LivingEntity t : StyleHits.foes(p, p.position(), 9)) {
                if (got.size() >= 4 || got.contains(t.getUUID()) || Shadows.fall(t).off(p.position()) > HALF + .7 && t.distanceToSqr(p) > 4) continue;
                got.add(t.getUUID());
                hold(p, t, HELD, null);
                Umbra.UMBRA.glow(p, .05);
            }
            return age < 40 && got.size() < 4;
        }
        @Override protected void end() { flag(p, SINKING, false); Umbra.UMBRA.done(p, shadow, p.position()); }
    }

    /** Hands left waiting in a shadow. */
    static final class Snare extends Casts.Cast {
        final Vec3 at;
        private final Umbra.Away shadow;
        Snare(ServerPlayer p, Vec3 at) {
            super(p, NewPowers.SHADE);
            this.at = at;
            shadow = Umbra.UMBRA.take(p, at);
            pose(p, ArmPose.SHADE_SET, 18);
            show(p, Piece.SHADE_HAND, Shadows.fall(p).foot(), at, .8, p, p.getId());
            show(p, Piece.SHADE_SNARE, at, at.add(0, 1, 0), 1, null, p.getId());
            stands(Piece.SHADE_SNARE, at, SNARE);
            sound(p, at, SoundEvents.WOOL_PLACE, .5F, .5F);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age < 10) return true;
            if (age % 2 == 0) for (LivingEntity t : StyleHits.foes(p, at.add(0, .5, 0), 1.7)) {
                hold(p, t, HELD, null);
                blow(p, t, damage(p, 2), at.add(0, -1, 0));
                Umbra.UMBRA.glow(p, .13);
                say(p, "shade.heroesevolved.snared");
                return false;
            }
            return age < SNARE;
        }
        @Override protected void end() { Umbra.UMBRA.done(p, shadow, at); }
    }

    // ---- The great hand

    private static @Nullable LivingEntity falling(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double most = .93;
        for (LivingEntity f : Casts.friends(p, p.position(), CATCH, false)) {
            if (f.onGround() || f.getDeltaMovement().y > -.3) continue;
            double k = Casts.centre(f).subtract(eye).normalize().dot(look);
            if (k > most) { most = k; best = f; }
        }
        return best;
    }

    /** Up out of the shadow below, and down again gently with whoever it was in the palm. */
    private static final class Catch extends Casts.Cast {
        private final LivingEntity body;
        private final Umbra.Away shadow;
        Catch(ServerPlayer p, LivingEntity body) {
            super(p, NewPowers.SHADE);
            this.body = body;
            shadow = Umbra.UMBRA.take(p, body.position());
            pose(p, ArmPose.SHADE_CATCH, 30);
            show(p, Piece.SHADE_PALM, Shadows.fall(body).foot(), body.position(), 1, body);
            sound(p, body.position(), SoundEvents.PHANTOM_FLAP, 1, .5F);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (!body.isAlive() || body.level() != level || body.onGround() || body.isInWater()) return false;
            Vec3 v = body.getDeltaMovement(), foot = Shadows.fall(body).foot();
            double high = body.getY() - foot.y;
            // It takes the weight at once, then lowers them, slower the nearer the ground.
            StyleMotion.push(body, new Vec3(v.x * .8, Math.max(v.y, -Math.clamp(high * .09, .16, .62)), v.z * .8));
            body.resetFallDistance();
            if (body instanceof ServerPlayer f) StyleMotion.cushion(f, 40);
            return age < 80;
        }
        @Override protected void end() { if (body instanceof ServerPlayer f) StyleMotion.cushion(f, 40); Umbra.UMBRA.done(p, shadow, body.position()); }
    }

    static boolean friend(ServerPlayer p, LivingEntity t) { return t == p || Allies.allied(p, t); }
    static void forget(ServerPlayer p) { GRIPS.values().removeIf(g -> g.p == p || g.body == p); ARMS.remove(p.getUUID()); }
    static void clear() { GRIPS.clear(); ARMS.clear(); }
}
