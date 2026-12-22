package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.NoteBlockEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/** What the four branches of Redshift's tree do: the moves that go on a key, the passives the other classes ask about, and the hidden techniques. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RedshiftNodes {
    public static final int DOPPLER_TICKS = 200, HIDDEN_TICKS = 80, CLOSE = 10;
    public static final double THERE = 48, TAKES = 9, ESCAPES = 20;

    private static final class State {
        long closeAt = -1000, missedAt = -1000, seesUntil = -1000, hidesUntil = -1000, photoAt = -1000, noteAt = -1000, bossAt = -10_000, loadedUntil = -1000;
        int skips;
        boolean grounded = true;
        final Set<UUID> carried = new HashSet<>();
    }
    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Turned to face the light, and thrown off their stroke: until when. */
    private record Turned(LivingEntity body, float yaw, long until) {}
    private static final Map<UUID, Turned> TURNED = new HashMap<>();
    private static final Map<UUID, Long> OFF = new HashMap<>();
    /** Notes played lately, for whoever runs past them. */
    private record Note(BlockPos at, long when) {}
    private static final java.util.ArrayDeque<Note> NOTES = new java.util.ArrayDeque<>();

    private RedshiftNodes() {}

    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), id -> new State()); }
    static void find(ServerPlayer p, String technique) { Techniques.find(p, NewPowers.REDSHIFT, technique); }

    // ---- The moves on a key

    static boolean canUse(ServerPlayer p, String node) {
        if (IMAGES.spent(p)) { say(p, "redshift.heroesevolved.still_behind"); return false; }
        return switch (node) {
            case "there_and_back" -> { boolean any = friend(p) != null; if (!any) say(p, "redshift.heroesevolved.nobody_there"); yield any; }
            case "take_the_speed" -> { boolean any = moving(p) != null; if (!any) say(p, "redshift.heroesevolved.nothing_moving"); yield any; }
            default -> true;
        };
    }

    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "doppler" -> {
                state(p).seesUntil = Reserve.now(p) + DOPPLER_TICKS;
                flag(p, SEEING, true);
                pose(p, ArmPose.RS_DOPPLER, 16);
                show(p, Piece.RS_DOPPLER, p.position().add(0, 1, 0), p.position().add(0, 2, 0), RedshiftGeometry.DOPPLER, p);
                sound(p, p.position(), RedshiftSounds.COMING, 1, 1.5F);
                yield true;
            }
            case "there_and_back" -> { Entity to = friend(p); if (to != null) Casts.start(new There(p, to)); yield to != null; }
            case "take_the_speed" -> { Entity from = moving(p); if (from != null) take(p, from); yield from != null; }
            case "escape_velocity" -> { Casts.start(new Escape(p)); yield true; }
            case "out_of_sight" -> {
                state(p).hidesUntil = Reserve.now(p) + HIDDEN_TICKS;
                pose(p, ArmPose.RS_VANISH, 12);
                show(p, Piece.RS_VANISH, p.position().add(0, 1, 0), p.position().add(0, 1, 0).add(Run.way(p)), 1, p);
                sound(p, p.position(), RedshiftSounds.PAST_RED, .7F, 1.5F);
                flag(p, UNSEEN, true);
                LateLight.turn(p);
                yield true;
            }
            default -> false;
        };
    }

    /** A friend, a villager or something dropped, that they are looking at. */
    private static Entity friend(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Entity best = null;
        double score = .985;
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(THERE), e -> e instanceof ItemEntity || e instanceof AbstractVillager || e instanceof LivingEntity t && Allies.allied(p, t))) {
            Vec3 d = e.getBoundingBox().getCenter().subtract(eye);
            double dot = d.normalize().dot(look) + Math.min(.02, .15 / Math.max(1, d.length()));
            if (d.length() > THERE || dot < score || !StyleHits.exposed(p, eye, e.getBoundingBox().getCenter().add(0, .1, 0))) continue;
            best = e; score = dot;
        }
        return best;
    }

    /** There and Back: to them, and back with them where they stood. */
    private static final class There extends Pass {
        private final Entity to;
        private final Vec3 start;
        private boolean carrying;
        There(ServerPlayer p, Entity to) {
            super(p);
            this.to = to; start = p.position();
            Vec3 d = to.position().subtract(start).multiply(1, 0, 1);
            Vec3 by = to.position().subtract(d.lengthSqr() < 1 ? Vec3.ZERO : d.normalize().scale(.9));
            Paths.Path path = Paths.walk(p, List.of(by), false, .5);
            if (path.blocked && path.at(path.length()).distanceTo(by) > 1.5) { Paths.Path over = Paths.walk(p, List.of(start.add(0, .3, 0), by.add(0, .3, 0)), true, .5); if (over.length() > path.length()) path = over; }
            if (path.length() < .8) path = Paths.walk(p, List.of(p.position().add(0, .02, 0)), true, .5);
            run(path, 3.6, false);
            pose(p, ArmPose.RS_LINE, ticks + 5);
            sound(p, start, RedshiftSounds.PASS, 1, 1);
        }
        @Override protected void went(int t, double a, double b) {
            if (!carrying || to.isRemoved()) return;
            Vec3 at = path.at(b).subtract(path.way(b).scale(.5));
            if (to instanceof ServerPlayer friend) { PowerCombos.glide(friend, path.at(a), at); StyleMotion.cushion(friend, 40); }
            else { to.teleportTo(at.x, at.y + .1, at.z); to.setDeltaMovement(Vec3.ZERO); }
            to.resetFallDistance();
        }
        @Override protected boolean arrived() {
            if (!carrying && !to.isRemoved() && to.distanceToSqr(p) < 16) {
                carrying = true;
                if (to instanceof LivingEntity t) { Captives.free(t); t.stopRiding(); }
                Road road = Run.of(p).road;
                java.util.ArrayList<Vec3> back = new java.util.ArrayList<>();
                for (double s = road.length() - .8; s > road.tail() && road.at(s).distanceToSqr(start) > .8; s -= .8) back.add(road.at(s));
                back.add(start);
                run(Paths.walk(p, here(), back, true, .8), 3.2, false);
                pose(p, ArmPose.RS_CARRYING, ticks + 5);
                sound(p, p.position(), RedshiftSounds.PASS, 1, .85F);
                return true;
            }
            if (carrying && to instanceof ServerPlayer friend) { say(friend, "redshift.heroesevolved.brought"); PowerCombos.still(friend); }
            if (carrying && to instanceof ItemEntity item) { item.setNoPickUpDelay(); item.playerTouch(p); }
            if (carrying) counted(p);
            DeadStop.still(p);
            return false;
        }
    }

    /** Whatever in reach is moving: a shot, a body at a charge, a friend who is falling. */
    private static Entity moving(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Entity best = null;
        double score = .75;
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(TAKES), e -> !(e instanceof LateLight) && speed(e) > .12 && !(e instanceof LivingEntity t && Casts.boss(t)))) {
            double dot = e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) + Math.min(.4, speed(e) * .2);
            if (dot > score) { best = e; score = dot; }
        }
        return best;
    }
    private static double speed(Entity e) {
        Vec3 v = e instanceof ServerPlayer o ? new Vec3(o.getX() - o.xo, o.fallDistance > 1 ? -.6 : 0, o.getZ() - o.zo) : e.getDeltaMovement();
        return e.onGround() ? v.horizontalDistance() : v.length();
    }
    private static void take(ServerPlayer p, Entity from) {
        double had = speed(from);
        pose(p, ArmPose.RS_TAKE, 13);
        show(p, Piece.RS_TAKE, from.getBoundingBox().getCenter(), hand(p, true), Math.clamp(from.getBbWidth(), .4, 1.6), p);
        sound(p, from.position(), RedshiftSounds.STOP, .9F, 1.5F);
        StyleMotion.push(from, Vec3.ZERO);
        from.resetFallDistance();
        if (from instanceof Projectile shot) { com.jayptucker.heroesevolved.time.ProjectileTimeService.deflected(shot); if (Shots.hostile(p, shot)) counted(p); }
        else if (from instanceof ServerPlayer friend && Allies.allied(p, friend)) StyleMotion.cushion(friend, 60);
        else if (from instanceof LivingEntity t && Casts.foe(p, t)) daze(p, t, 24);
        Run.extra(p);
        Run.gain(p, Math.clamp(had * .6, .25, .8));
        leave(p);
    }
    private static void leave(ServerPlayer p) { Vec3 v = Run.way(p); StyleMotion.push(p, v.scale(.6).add(0, .02, 0)); }

    /** Three laps on the spot and straight up, out of anything that has hold of them. */
    private static final class Escape extends Casts.Cast {
        private static final int LAPS = 11;
        private Vec3 at;
        private double top;
        Escape(ServerPlayer p) {
            super(p, NewPowers.REDSHIFT);
            at = p.position();
            slip();
            pose(p, ArmPose.RS_ESCAPE, LAPS + 20);
            show(p, Piece.RS_ESCAPE, at, at.add(0, ESCAPES, 0), 1, p, LAPS);
            sound(p, at, RedshiftSounds.SWING, 1.1F, 1);
            Run.extra(p);
        }
        private void slip() {
            Captives.free(p);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN); p.removeEffect(MobEffects.LEVITATION);
            p.stopRiding();
            p.makeStuckInBlock(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), new Vec3(1, 1, 1));
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            slip();
            StyleMotion.cushion(p, 100);
            if (age <= LAPS) {
                for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), 2.4)) if (age % 4 == 0) {
                    strike(p, t, damage(p, 2), at.add(0, 1, 0));
                    Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.6).add(0, .2, 0));
                }
                if (age == LAPS) {
                    Vec3 up = com.jayptucker.heroesevolved.speed.SpeedService.swept(p, new Vec3(0, ESCAPES, 0));
                    top = up.y - p.getY();
                    at = p.position();
                    sound(p, at, RedshiftSounds.FRONT, 1.1F, 1.3F);
                    shake(p, at, 10, .3F, 6);
                }
                return true;
            }
            int n = 9, t = age - LAPS;
            double a = 1 - Math.pow(1 - (t - 1) / (double) n, 2), b = 1 - Math.pow(1 - t / (double) n, 2);
            PowerCombos.glide(p, at.add(0, top * a, 0), at.add(0, top * b, 0));
            Run.of(p).road.step(at.add(0, top * b, 0), p.yBodyRot, 0, 1, false);
            Run.laid(p, at.add(0, top * b, 0), new Vec3(0, 1, 0));
            if (t < n) return true;
            StyleMotion.push(p, StyleHits.level(p).scale(.45).add(0, .1, 0));
            Run.of(p).last = p.position();
            return false;
        }
    }

    // ---- What a pass and an arrival leave behind

    static void passed(ServerPlayer p, LivingEntity t) { if (state(p).hidesUntil > Reserve.now(p)) seen(p); }
    /** Turned away, toward the light behind its runner, and kept so for {@code ticks}. */
    static void turn(ServerPlayer p, LivingEntity t, int ticks) {
        Road road = Run.road(p);
        Vec3 light = road == null || road.empty() ? t.position().add(t.position().subtract(p.position())) : road.at(Math.max(road.tail(), road.length() - 5));
        Vec3 to = light.distanceToSqr(t.position()) < 1 ? t.position().subtract(t.getLookAngle()) : light;
        face(t, to);
        TURNED.put(t.getUUID(), new Turned(t, t.getYRot(), Reserve.now(p) + ticks));
    }
    /** Off their stroke: no blow of theirs lands. */
    static void daze(ServerPlayer p, LivingEntity t, int ticks) {
        t.stopUsingItem();
        if (t instanceof Creeper c && c.getSwellDir() > 0) c.setSwellDir(-1);
        OFF.put(t.getUUID(), Reserve.now(p) + ticks);
        if (!Casts.boss(t)) Captives.hold(p, t, Captives.How.HELD, ticks);
    }
    /** Off their feet. */
    static void fell(ServerPlayer p, LivingEntity t, int ticks) {
        if (Casts.boss(t)) return;
        daze(p, t, ticks);
        show(p, Piece.RS_FELLED, t.position(), t.position().add(0, 1, 0), Math.clamp(t.getBbWidth(), .5, 1.6), t, ticks);
    }
    /** A foe's own swing went through an image. */
    static void struck(ServerPlayer p, Road road, Road.Image image, LivingEntity by) {
        image.struck = true;
        LateLight.wiser(by);
        long now = Reserve.now(p);
        if (now - state(p).missedAt < 5) return;
        state(p).missedAt = now;
        missed(p, image.light, by.position());
        sound(p, road.at(image.s), RedshiftSounds.LATE, .7F, .95F + p.getRandom().nextFloat() * .15F);
        if (has(p, "already_gone")) stumble(p, by);
    }
    static void stumble(ServerPlayer p, LivingEntity by) {
        if (OFF.getOrDefault(by.getUUID(), 0L) > Reserve.now(p)) return;
        daze(p, by, 20);
        Casts.move(by, by.getLookAngle().multiply(1, 0, 1).normalize().scale(.42).add(0, .12, 0));
    }
    /** Something of theirs touched somebody. Running Start spends itself on the first. */
    static void touched(ServerPlayer p, LivingEntity t, Vec3 way) {
        seen(p);
        if (!flagged(p, LOADED)) return;
        flag(p, LOADED, false);
        Run.of(p).ran = 0;
        Vec3 out = Run.way(p);
        Casts.hurl(p, t, out.scale(1.55).add(0, .38, 0), damage(p, 5));
        sound(p, t.position(), RedshiftSounds.FRONT, 1, 1.15F);
        shake(p, t.position(), 10, .3F, 6);
    }
    /** Their light went through {@code t}: Beaten to It breaks whatever it was about to do. */
    static void arrived(ServerPlayer p, LivingEntity t, Arrival.Kind kind) {
        if (!has(p, "beaten_to_it")) return;
        State s = state(p);
        long now = Reserve.now(p);
        if (Casts.boss(t)) { if (now - s.bossAt < 600) return; s.bossAt = now; }
        daze(p, t, 20);
        if (t instanceof Mob m) m.getNavigation().stop();
        show(p, Piece.RS_BROKEN, Casts.centre(t).add(0, t.getBbHeight() * .3, 0), Casts.centre(t).add(0, 2, 0), Math.clamp(t.getBbWidth(), .5, 2), t);
    }
    /** Figure of Eight: swung round one, then the other, and they are drawn together behind, head to head. */
    static void eight(ServerPlayer p, LivingEntity a, LivingEntity b) {
        if (!has(p, "figure_of_eight") || !a.isAlive() || !b.isAlive() || a.distanceToSqr(b) > 144) return;
        Casts.start(new Casts.Cast(p, NewPowers.REDSHIFT) {
            { show(p, Piece.RS_PULL, a.position(), b.position(), 1, a); show(p, Piece.RS_PULL, b.position(), a.position(), 1, b); }
            @Override protected boolean tick() {
                if (!a.isAlive() || !b.isAlive() || age > 16) return false;
                Vec3 d = b.position().subtract(a.position());
                if (d.horizontalDistance() < (a.getBbWidth() + b.getBbWidth()) * .5 + .7) {
                    for (LivingEntity t : List.of(a, b)) { strike(p, t, damage(p, 4), Casts.centre(t == a ? b : a)); fell(p, t, 30); }
                    sound(p, a.position(), RedshiftSounds.HOME, 1, 1.1F);
                    return false;
                }
                Vec3 v = d.normalize().scale(Math.min(1.1, .3 + age * .12));
                Casts.move(a, v.add(0, .08, 0)); Casts.move(b, v.scale(-1).add(0, .08, 0));
                return true;
            }
        });
    }
    /** A friend run home along an open road. */
    static void delivered(ServerPlayer p, LivingEntity t) { if (t != p) counted(p); }
    /** At top speed the flames can't keep up: they stay on the light, for whoever it runs through. */
    static void outOfTheFire(ServerPlayer p, Road.Image i) {
        i.burning = true;
        p.clearFire();
        find(p, "out_of_the_fire");
    }

    private static void seen(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null || s.hidesUntil < Reserve.now(p)) return;
        s.hidesUntil = -1000;
        flag(p, UNSEEN, false);
    }

    // ---- Each tick

    static void tick(ServerPlayer p) {
        State s = state(p);
        long now = Reserve.now(p);
        if (flagged(p, SEEING) && now > s.seesUntil) flag(p, SEEING, false);
        // Only Out of Sight's own end: a signature or a Super that hides them says itself when they are back.
        if (s.hidesUntil > 0 && now > s.hidesUntil) {
            s.hidesUntil = -1000;
            if (!flagged(p, EXPOSED) && Casts.running(p, LongWayRound.Gone.class) == null && !com.jayptucker.heroesevolved.combat.Ultimates.running(p)) flag(p, UNSEEN, false);
        }
        Road road = Run.road(p);
        if (road != null && !road.images.isEmpty() && now % 10 == 0 && has(p, "tailwind")) tailwind(p, road);
        if (road != null && road.length() - road.tail() > 2 && has(p, "carried_off")) carriedOff(p, s, road);
        if (has(p, "close_pass")) closePass(p, s, now);
        if (Run.running(p)) {
            if (flagged(p, LOADED)) for (LivingEntity t : StyleHits.foes(p, p.position().add(0, .9, 0), 1.3)) { strike(p, t, damage(p, 2.4), p.position().subtract(Run.way(p)).add(0, 1, 0)); break; }
            if (Run.flatOut(p)) {
                if (now % 5 == 0) { passingNote(p, s, now); photoFinish(p, s, now); }
                ownArrow(p, s, now);
            }
        }
        skim(p, s);
        if (now % 40 == 0) { TURNED.values().removeIf(t -> t.until < now); OFF.values().removeIf(t -> t < now); while (!NOTES.isEmpty() && now - NOTES.peekFirst().when > 40) NOTES.removeFirst(); }
    }

    private static void tailwind(ServerPlayer p, Road road) {
        for (LivingEntity t : Casts.friends(p, p.position(), 40, false)) {
            double[] off = new double[1];
            road.near(t.position(), road.tail(), off);
            if (off[0] < 2.6) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 1, true, false, true));
        }
    }
    /** A shot that crosses the road goes off along it, away from its runner. */
    private static void carriedOff(ServerPlayer p, State s, Road road) {
        for (Projectile shot : p.serverLevel().getEntitiesOfClass(Projectile.class, road.bounds().inflate(1.5), x -> Shots.hostile(p, x) && !s.carried.contains(x.getUUID()))) {
            double[] off = new double[1];
            double at = road.near(shot.position().subtract(0, 1, 0), road.tail(), off);
            if (off[0] > 1.35 || at >= road.length() - .2) continue;
            s.carried.add(shot.getUUID());
            if (s.carried.size() > 200) s.carried.clear();
            Shots.turn(shot, road.way(at).scale(-1).add(0, .04, 0), p);
            com.jayptucker.heroesevolved.time.ProjectileTimeService.deflected(shot);
            show(p, Piece.RS_TURN, shot.position(), shot.position().subtract(road.way(at)), .6, null);
            sound(p, shot.position(), RedshiftSounds.LATE, .6F, 1.3F);
        }
    }
    /** What misses them by less than a block leaves them an image, and nothing can touch them for half a second. */
    private static void closePass(ServerPlayer p, State s, long now) {
        if (now - s.closeAt < 24) return;
        AABB body = p.getBoundingBox();
        boolean close = false;
        for (Projectile shot : Shots.near(p, p.position().add(0, 1, 0), 4)) {
            Vec3 a = shot.position(), b = a.add(shot.getDeltaMovement());
            if (body.inflate(.95).clip(a, b).isPresent() && body.inflate(.12).clip(a, b.add(shot.getDeltaMovement().scale(2))).isEmpty()) close = true;
        }
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, body.inflate(4), m -> m instanceof Enemy && m.swinging && m.swingTime == 1))
            if (p.hurtTime == 0 && body.distanceToSqr(m.position().add(0, 1, 0)) < 9) close = true;
        if (!close) return;
        s.closeAt = now;
        Run.extra(p);
        StyleMotion.evade(p, CLOSE);
        show(p, Piece.RS_LATE, p.position().add(0, 1, 0), p.position().add(0, 1, 0).add(StyleHits.right(Run.way(p))), .8, p);
        sound(p, p.position(), RedshiftSounds.READY, .6F, 1.6F);
    }

    // ---- Hidden techniques

    /** Skim: jump at top speed as they come onto water, and they skip across it like a flat stone. */
    private static void skim(ServerPlayer p, State s) {
        if (p.onGround()) { s.grounded = true; if (!p.level().getFluidState(p.getOnPos()).is(FluidTags.WATER)) s.skips = 0; return; }
        if (s.skips > 6 || p.isShiftKeyDown() || !Run.flatOut(p)) return;
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - .55, p.getZ());
        if (p.getY() >= p.yo - .02 || !p.level().getFluidState(under).is(FluidTags.WATER) || p.isInWater()) return;
        s.skips++;
        Vec3 way = Run.way(p);
        StyleMotion.push(p, way.scale(Math.max(1.1, Run.speed(p) * 1.06)).add(0, .5 - .04 * s.skips, 0));
        Run.gain(p, .1);
        show(p, Piece.RS_SKIP, new Vec3(p.getX(), under.getY() + .92, p.getZ()), p.position().add(way), 1, null);
        sound(p, p.position(), net.minecraft.sounds.SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .5F, 1.5F);
        if (s.skips >= 2) find(p, "skim");
    }
    /** Run past something that is sounding: the note bends, and what hears it goes looking where they were. */
    private static void passingNote(ServerPlayer p, State s, long now) {
        if (now - s.noteAt < 60) return;
        BlockPos by = NOTES.stream().filter(n -> now - n.when < 40 && n.at.distSqr(p.blockPosition()) < 16).map(Note::at).findFirst().orElse(null);
        if (by == null) for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-3, -1, -3), p.blockPosition().offset(3, 3, 3))) {
            var e = p.level().getBlockEntity(b);
            if (e instanceof BellBlockEntity bell && bell.shaking || e instanceof JukeboxBlockEntity box && box.getSongPlayer().isPlaying()) { by = b.immutable(); break; }
        }
        if (by == null) return;
        s.noteAt = now;
        sound(p, Vec3.atCenterOf(by), RedshiftSounds.PASS, 1.4F, .6F);
        show(p, Piece.RS_NOTE, Vec3.atCenterOf(by), Vec3.atCenterOf(by).add(Run.way(p)), 1.2, null);
        Road road = Run.road(p);
        Vec3 was = road == null ? p.position() : road.at(Math.max(road.tail(), road.length() - 30));
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m instanceof Enemy && !Casts.boss(m))) {
            m.setTarget(null);
            m.getNavigation().moveTo(was.x, was.y, was.z, 1.1);
        }
        find(p, "passing_note");
    }
    /** Another runner at the same place at the same moment: both have every image out at once. */
    private static void photoFinish(ServerPlayer p, State s, long now) {
        if (now - s.photoAt < 400) return;
        for (ServerPlayer other : p.serverLevel().getPlayers(o -> o != p && o.distanceToSqr(p) < 4 && NewPowers.wields(o, NewPowers.REDSHIFT) && Run.flatOut(o))) {
            for (ServerPlayer one : List.of(p, other)) {
                state(one).photoAt = now;
                Road road = Run.road(one);
                int most = (int) IMAGES.capacity(one);
                road.images.clear();
                for (int i = most - 1; i >= 0; i--) road.leave(Math.min(road.length() - road.tail(), i * 1.8), 1);
                show(one, Piece.RS_SHUTTER, one.position().add(0, 1, 0), one.position().add(0, 1, 0).add(Run.way(one)), 1.6, one);
                sound(one, one.position(), RedshiftSounds.SHUTTER, 1, 1);
                find(one, "photo_finish");
            }
            return;
        }
    }
    /** Shoot, outrun the arrow, and be standing in front of it: it is in their hand, teal with speed. */
    private static void ownArrow(ServerPlayer p, State s, long now) {
        for (AbstractArrow arrow : p.serverLevel().getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(2), a -> a.getOwner() == p && a.tickCount > 5 && a.getDeltaMovement().lengthSqr() > .3)) {
            if (arrow.getDeltaMovement().normalize().dot(p.position().add(0, 1, 0).subtract(arrow.position()).normalize()) < 0 && arrow.distanceToSqr(p) > 1) continue;
            if (arrow.pickup == AbstractArrow.Pickup.ALLOWED) p.getInventory().add(arrow.getPickupItemStackOrigin().copyWithCount(1));
            show(p, Piece.RS_TAKE, arrow.position(), hand(p, true), .6, p);
            arrow.discard();
            s.loadedUntil = now + 200;
            sound(p, p.position(), RedshiftSounds.READY, .8F, 1.7F);
            say(p, "redshift.heroesevolved.caught");
            find(p, "beat_your_own_arrow");
            return;
        }
    }

    // ---- What the world tells them

    /** Let Go: whatever leaves their hand on the run leaves it at their speed; the shot after a caught arrow, at twice its own. */
    @SubscribeEvent
    public static void thrown(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof Projectile shot) || !(event.getLevel() instanceof net.minecraft.server.level.ServerLevel)
                || !(shot.getOwner() instanceof ServerPlayer p) || Run.road(p) == null || !NewPowers.wields(p, NewPowers.REDSHIFT) || shot.tickCount > 0) return;
        Vec3 v = shot.getDeltaMovement();
        if (v.lengthSqr() < 1e-4) return;
        State s = state(p);
        double more = 0;
        if (has(p, "let_go") && Run.running(p)) more = Math.max(0, Run.speed(p) * Math.max(0, v.normalize().dot(Run.way(p)))) * 1.2;
        double times = Reserve.now(p) < s.loadedUntil ? 2 : 1;
        if (times > 1) s.loadedUntil = -1000;
        if (more > .05 || times > 1) { shot.setDeltaMovement(v.scale(times).add(v.normalize().scale(more))); shot.hurtMarked = true; }
    }
    /** Who is turned away or thrown off their stroke lands nothing with their hands. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blow(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (OFF.isEmpty() || !(source.getDirectEntity() instanceof LivingEntity by) || event.getEntity().level().isClientSide) return;
        Long until = OFF.get(by.getUUID());
        if (until != null && by.level().getServer() != null && by.level().getServer().overworld().getGameTime() < until) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void turned(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (TURNED.isEmpty() || !(event.getEntity() instanceof Mob m) || m.level().isClientSide) return;
        Turned t = TURNED.get(m.getUUID());
        if (t == null || t.body != m) return;
        if (m.level().getServer().overworld().getGameTime() >= t.until) { TURNED.remove(m.getUUID()); return; }
        m.setYRot(t.yaw); m.setYBodyRot(t.yaw); m.setYHeadRot(t.yaw);
        m.getNavigation().stop();
    }
    @SubscribeEvent public static void note(NoteBlockEvent.Play event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) { NOTES.addLast(new Note(event.getPos().immutable(), level.getServer().overworld().getGameTime())); if (NOTES.size() > 32) NOTES.removeFirst(); }
    }
    /** Time Enough: in held light and past red, their hands keep up with their feet. */
    static boolean quick(ServerPlayer p) { return Run.road(p) != null && (IMAGES.surging(p) || SlowLight.held(p)) && has(p, "time_enough"); }
    @SubscribeEvent public static void mines(PlayerEvent.BreakSpeed event) { if (event.getEntity() instanceof ServerPlayer p && quick(p)) event.setNewSpeed(event.getNewSpeed() * 5); }
    @SubscribeEvent public static void uses(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof ServerPlayer p && quick(p) && event.getDuration() > 5) event.setDuration(event.getDuration() - 4);
    }

    static void forget(ServerPlayer p) { STATES.remove(p.getUUID()); Orbit.forget(p); PassingStyle.letGo(p); }
    static void clear() { STATES.clear(); TURNED.clear(); OFF.clear(); NOTES.clear(); }
}
