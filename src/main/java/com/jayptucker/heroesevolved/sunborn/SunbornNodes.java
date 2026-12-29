package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/** What the four branches of Sunborn's tree do: the moves that go on a key, and the passives that watch the world. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SunbornNodes {
    public static final int HALO_TICKS = 160, SUN_WALK = 70, PASS = 30;
    public static final double SHARE_RANGE = 18, PROMINENCE_RANGE = 32;

    private SunbornNodes() {}

    static boolean canUse(ServerPlayer p, String node) {
        return switch (node) {
            case "searing_point", "prominence" -> { boolean any = StyleHits.aimed(p, PROMINENCE_RANGE, 1.4) != null; if (!any) say(p, "sunborn.heroesevolved.no_foe"); yield any; }
            case "share_the_sun" -> {
                ServerPlayer friend = friend(p);
                if (friend == null) { say(p, "sunborn.heroesevolved.no_friend"); yield false; }
                boolean any = Daylight.DAYLIGHT.of(p) >= 5;
                if (!any) say(p, "sunborn.heroesevolved.too_dim");
                yield any;
            }
            case "sun_walk" -> { boolean flying = Soaring.riding(p, Soaring.Kind.SUN); if (!flying) say(p, "sunborn.heroesevolved.not_flying"); yield flying; }
            default -> true;
        };
    }

    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "light_step" -> lightStep(p);
            case "sun_dogs" -> { Casts.stop(p, Dogs.class); Casts.start(new Dogs(p)); yield true; }
            case "sun_lamp" -> lamp(p);
            case "searing_point" -> { Casts.start(new Sear(p, StyleHits.aimed(p, PROMINENCE_RANGE, 1.4))); yield true; }
            case "sun_shield" -> { if (!Casts.stop(p, Shield.class)) Casts.start(new Shield(p)); yield true; }
            case "share_the_sun" -> share(p);
            case "dawn" -> { Casts.stop(p, Dawn.class); Casts.start(new Dawn(p)); yield true; }
            case "prominence" -> { Casts.start(new Prominence(p, StyleHits.aimed(p, PROMINENCE_RANGE, 1.4))); yield true; }
            case "sun_walk" -> walk(p);
            default -> false;
        };
    }

    // ---- Marks and halos

    private record Mark(LivingEntity body, long until) {}
    private static final class Halo { LivingEntity body; int count; long until; }
    private static final Map<UUID, Mark> MARKS = new HashMap<>();
    private static final Map<UUID, Halo> HALOS = new HashMap<>();
    private static final Map<UUID, Long> GLOWING = new HashMap<>();

    /** The foe this player's light goes to when it is bent: the last one they shot or held a beam on. */
    static void mark(ServerPlayer p, LivingEntity foe) { MARKS.put(p.getUUID(), new Mark(foe, foe.level().getGameTime() + 200)); }
    static LivingEntity mark(ServerPlayer p) {
        Mark m = MARKS.get(p.getUUID());
        return m != null && m.body.isAlive() && m.body.level() == p.level() && p.level().getGameTime() < m.until ? m.body : null;
    }

    static boolean haloed(LivingEntity t) { Halo h = HALOS.get(t.getUUID()); return h != null && h.body == t && t.level().getGameTime() < h.until; }

    /** Halo Rounds: each shot leaves a ring of light on a foe, and the third bursts them all. */
    static void halo(ServerPlayer p, LivingEntity t) {
        Halo h = HALOS.computeIfAbsent(t.getUUID(), id -> new Halo());
        if (h.body != t || t.level().getGameTime() >= h.until) h.count = 0;
        h.body = t; h.count++; h.until = t.level().getGameTime() + HALO_TICKS;
        if (h.count < 3) { show(p, Piece.SUN_HALO, Casts.centre(t), Casts.centre(t).add(0, 1, 0), t.getBbWidth(), t, h.count); return; }
        HALOS.remove(t.getUUID());
        Vec3 at = Casts.centre(t);
        show(p, Piece.SUN_HALO_BURST, at, at.add(0, 1, 0), 2.6, t);
        sound(p, at, SoundEvents.FIREWORK_ROCKET_TWINKLE, .8F, 1.5F);
        for (LivingEntity foe : StyleHits.foes(p, at, 2.8)) {
            Casts.hurt(p, foe, damage(p, foe == t ? 4 : 2));
            if (foe != t) Casts.move(foe, foe.position().subtract(at).normalize().scale(.35).add(0, .15, 0));
        }
    }

    /** Afterglow: the blinded stay lit and take more from the light. */
    static void afterglow(ServerPlayer p, LivingEntity t, int ticks) { GLOWING.put(t.getUUID(), t.level().getGameTime() + ticks); }
    static boolean marked(ServerPlayer p, LivingEntity t) { Long until = GLOWING.get(t.getUUID()); return until != null && t.level().getGameTime() < until; }

    // ---- Real light: invisible light blocks, only ever in empty air, and always taken away again

    private record Lit(ServerLevel level, BlockPos at) {}
    private static final Map<Lit, Long> LIGHTS = new HashMap<>();

    /** Whether the light at {@code at} is one of these. */
    public static boolean lights(ServerLevel level, BlockPos at) { return LIGHTS.containsKey(new Lit(level, at)); }
    public static void lightBlock(ServerLevel level, Vec3 at, int ticks, int bright) {
        BlockPos pos = BlockPos.containing(at);
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) return;
        Lit key = new Lit(level, pos.immutable());
        long until = level.getGameTime() + ticks;
        if (LIGHTS.containsKey(key)) {
            LIGHTS.merge(key, until, Math::max);
            BlockState lit = level.getBlockState(pos);
            if (lit.is(Blocks.LIGHT) && lit.getValue(LightBlock.LEVEL) < bright) level.setBlock(pos, lit.setValue(LightBlock.LEVEL, bright), 3);
            return;
        }
        if (LIGHTS.size() > 200 || !level.getBlockState(pos).isAir()) return;
        level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, bright), 3);
        LIGHTS.put(key, until);
    }

    private static void out(Lit lit) {
        if (lit.level.getBlockState(lit.at).is(Blocks.LIGHT)) lit.level.setBlock(lit.at, Blocks.AIR.defaultBlockState(), 3);
    }

    /** A hanging light: a flare, or ({@code lamp}) a Sun Lamp, under which nothing spawns and the undead sear. */
    private static final class Hanging extends Casts.Cast {
        final Vec3 at; final double radius; final int ticks; final boolean lamp;
        /** A Shade's hand has closed on it. */
        boolean snuffed;
        Hanging(ServerPlayer p, Vec3 at, double radius, int ticks, boolean lamp) { super(p, NewPowers.SUNBORN); this.at = at; this.radius = radius; this.ticks = ticks; this.lamp = lamp; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age % 20 == 1) {
                lightBlock(level, at, 30, 15);
                // A wide light is a few of them: one block of light reaches fifteen and fades all the way.
                if (radius > 10) for (int i = 0; i < 6; i++) lightBlock(level, at.add(Math.cos(i * Math.PI / 3) * radius * .6, 0, Math.sin(i * Math.PI / 3) * radius * .6), 30, 14);
            }
            if (lamp && age % 40 == 1) show(p, Piece.SUN_LAMP, at, at.add(0, -1, 0), radius, null, age);
            if (lamp && age % 20 == 0) sear(p, at.add(0, -2, 0), radius, 1.5);
            return age < ticks && !snuffed;
        }
    }
    /** Puts out the hung light nearest {@code at}, if one hangs within two blocks of it; where it hung, or null. */
    public static Vec3 snuff(ServerLevel level, Vec3 at) {
        Hanging near = null;
        for (Hanging h : Casts.all(Hanging.class)) if (h.level == level && !h.snuffed && h.at.distanceToSqr(at) < 4 && (near == null || h.at.distanceToSqr(at) < near.at.distanceToSqr(at))) near = h;
        if (near == null) return null;
        near.snuffed = true;
        Vec3 hung = near.at;
        double wide = near.radius * near.radius + 4;
        LIGHTS.keySet().removeIf(l -> { if (l.level != level || Vec3.atCenterOf(l.at).distanceToSqr(hung) > wide) return false; out(l); return true; });
        return hung;
    }

    /** Whose light hangs at {@code lamp}, or null. */
    public static @org.jetbrains.annotations.Nullable ServerPlayer hung(ServerLevel level, Vec3 lamp) {
        for (Hanging h : Casts.all(Hanging.class)) if (h.level == level && !h.snuffed && h.at.distanceTo(lamp) < (h.radius > 10 ? h.radius * .6 : 0) + 1.5) return h.p;
        return null;
    }

    static void light(ServerPlayer p, Vec3 at, double radius, int ticks, boolean lamp) { Casts.start(new Hanging(p, at, radius, ticks, lamp)); }

    /** Sunlight on the undead: it hurts them and sets nothing alight. */
    private static void sear(ServerPlayer p, Vec3 at, double radius, double damage) {
        for (LivingEntity t : StyleHits.foes(p, at, radius)) if (undead(t)) {
            Casts.hurt(p, t, damage(p, damage));
            show(p, Piece.SUN_SEARED, Casts.centre(t), Casts.centre(t).add(0, 1, 0), t.getBbWidth(), t);
        }
    }

    private static boolean lamp(ServerPlayer p) {
        Vec3 at = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 10).subtract(p.getLookAngle().scale(.6));
        // It hangs above where you point, clear of heads.
        Vec3 up = StyleOps.ground(p.serverLevel(), at).add(0, 4.5, 0);
        if (up.y < at.y) up = at;
        if (!StyleHits.exposed(p, at, up)) up = at;
        List<Hanging> mine = Casts.all(Hanging.class).stream().filter(h -> h.p == p && h.lamp).toList();
        if (mine.size() >= 2) mine.getFirst().stop();
        pose(p, ArmPose.SUN_THROW, 14);
        light(p, up, LAMP_RADIUS, LAMP_TICKS, true);
        sound(p, up, SoundEvents.BEACON_ACTIVATE, .8F, 1.4F);
        return true;
    }

    /** Lamps keep monsters from spawning under them. */
    @SubscribeEvent public static void spawning(MobSpawnEvent.PositionCheck event) {
        if (!(event.getEntity() instanceof Enemy)) return;
        for (Hanging h : Casts.all(Hanging.class)) if (h.lamp && event.getEntity().level() == h.level
                && new Vec3(event.getX(), event.getY(), event.getZ()).distanceToSqr(h.at) < h.radius * h.radius * 1.4
                && event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.NATURAL) { event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL); return; }
    }

    /** A pool of standing sunlight: the undead in it are seared, and Daybreak's weakens whoever fights there. */
    private static final class Pool extends Casts.Cast {
        final Vec3 at; final double radius; final int ticks;
        Pool(ServerPlayer p, Vec3 at, double radius, int ticks) { super(p, NewPowers.SUNBORN); this.at = at; this.radius = radius; this.ticks = ticks; stands(Piece.SUN_POOL, at, ticks); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age == 1) show(p, Piece.SUN_POOL, at, at.add(0, 1, 0), radius, null, ticks);
            if (age % 20 == 1) lightBlock(level, at.add(0, 1.2, 0), 30, 15);
            if (age % 10 == 0) {
                sear(p, at.add(0, 1, 0), radius, 1.6);
                for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), radius)) if (t instanceof Enemy && !undead(t)) StyleOps.effect(t, MobEffects.WEAKNESS, 30, 0);
            }
            return age < ticks;
        }
    }
    static void pool(ServerPlayer p, Vec3 at, double radius, int ticks) { Casts.start(new Pool(p, at, radius, ticks)); }

    // ---- Gunslinger

    /** Light Step: light the whole way, through whoever is in it, and they are left blinking. */
    private static boolean lightStep(ServerPlayer p) {
        Vec3 from = p.position(), to = SunshotStyle.STYLE.step(p, p.getLookAngle(), LIGHT_STEP), way = to.subtract(from);
        Press.dodge(p, null);
        for (LivingEntity t : StyleHits.foes(p, from.lerp(to, .5), way.length() * .5 + 2)) {
            var box = t.getBoundingBox().inflate(.7);
            if (!box.contains(from) && box.clip(from.add(0, .9, 0), to.add(0, .9, 0)).isEmpty()) continue;
            Casts.hurt(p, t, damage(p, 3));
            Flash.blind(p, t, 50);
        }
        return true;
    }

    private static final class Dogs extends Casts.Cast {
        Dogs(ServerPlayer p) {
            super(p, NewPowers.SUNBORN);
            flag(p, DOGS, true);
            pose(p, ArmPose.SUN_CALL, 16);
            sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .8F, 1.7F);
        }
        @Override protected boolean tick() { return age < DOGS_TICKS; }
        @Override protected void end() { flag(p, DOGS, false); }
    }
    static boolean dogs(ServerPlayer p) { return Casts.running(p, Dogs.class) != null; }
    /** Where a mock sun rides: off the {@code side} shoulder. */
    static Vec3 dog(ServerPlayer p, int side) { return p.position().add(StyleHits.right(StyleHits.level(p)).scale(side * 1.15)).add(0, 2.05, 0); }

    // ---- Lens

    /** Searing Point: a ring on a foe that tightens while they are in your sight, and bursts as it closes. */
    private static final class Sear extends Casts.Cast {
        private final LivingEntity foe;
        private int seen, lost;
        Sear(ServerPlayer p, LivingEntity foe) { super(p, NewPowers.SUNBORN); this.foe = foe; pose(p, ArmPose.SUN_STEER, 16); mark(p, foe); sound(p, foe.position(), SoundEvents.BEACON_ACTIVATE, .7F, 1.9F); }
        @Override protected boolean tick() {
            if (foe == null || !foe.isAlive() || foe.level() != level) return false;
            Vec3 at = Casts.centre(foe), to = at.subtract(p.getEyePosition());
            boolean sees = to.normalize().dot(p.getLookAngle()) > .6 && StyleHits.exposed(p, p.getEyePosition(), at);
            if (sees) { seen++; lost = 0; } else if (++lost > 30) { show(p, Piece.SUN_SEAR, at, at, foe.getBbWidth(), foe, -1); return false; }
            if (age % 3 == 1) show(p, Piece.SUN_SEAR, at, at.add(0, 1, 0), Math.max(1.2, foe.getBbWidth() * 1.4), foe, seen * 100 / SEAR_CLOSES);
            if (seen % 12 == 0 && sees) sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .9F + seen / (float) SEAR_CLOSES);
            if (seen < SEAR_CLOSES) return true;
            show(p, Piece.SUN_HALO_BURST, at, at.add(0, 1, 0), 3.4, foe);
            sound(p, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2F, 1.1F);
            shake(p, at, 16, .25F, 6);
            for (LivingEntity t : StyleHits.foes(p, at, 3)) Casts.hurt(p, t, damage(p, t == foe ? 10 : 4));
            return false;
        }
    }

    // ---- Daylight

    /** Sun Shield: a disc of light before you. Light, fire and lightning are drunk by it; arrows stop dead. */
    static final class Shield extends Casts.Cast {
        Shield(ServerPlayer p) { super(p, NewPowers.SUNBORN); flag(p, SHIELD, true); pose(p, ArmPose.SUN_SHIELD, SHIELD_TICKS); sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .9F, 1.5F); }
        @Override protected boolean tick() {
            Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(1.1));
            for (Projectile shot : Shots.near(p, at, 5)) {
                Vec3 met = Shots.meets(shot, at, 1.5);
                if (met == null || shot.getDeltaMovement().normalize().dot(p.getLookAngle()) > 0) continue;
                shot.setPos(met);
                if (shot.isOnFire() || shot instanceof net.minecraft.world.entity.projectile.AbstractHurtingProjectile) { shot.discard(); drink(6); }
                else { shot.setDeltaMovement(p.getLookAngle().multiply(.05, 0, .05).add(0, -.05, 0)); shot.hurtMarked = true; }
                Light.strike(p, met, p.getLookAngle(), .8, null);
                sound(p, met, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.4F);
            }
            return age < SHIELD_TICKS;
        }
        void drink(double light) { Daylight.DAYLIGHT.give(p, light, true); sound(p, p.position(), SoundEvents.BEACON_AMBIENT, 1, 2); }
        @Override protected void end() { flag(p, SHIELD, false); com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p); }
    }

    /** Whether their Sun Shield is up, and light it has drunk that wasn't a blow (a Mirage's lie, {@code mirage/MirageReactions}). */
    public static boolean shielding(ServerPlayer p) { return Casts.running(p, Shield.class) != null; }
    public static void drinks(ServerPlayer p, double light) { Shield shield = Casts.running(p, Shield.class); if (shield != null) shield.drink(light); }

    static ServerPlayer friend(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        return Casts.friends(p, p.position(), SHARE_RANGE, false).stream().filter(f -> f instanceof ServerPlayer && Casts.centre(f).subtract(eye).normalize().dot(p.getLookAngle()) > .5)
                .map(f -> (ServerPlayer) f).max(Comparator.comparingDouble(f -> Casts.centre(f).subtract(eye).normalize().dot(p.getLookAngle()))).orElse(null);
    }

    /** Share the Sun: saved light crosses to a friend and is stamina when it gets there. */
    private static boolean share(ServerPlayer p) {
        ServerPlayer friend = friend(p);
        if (friend == null) return false;
        double light = Math.min(30, Daylight.DAYLIGHT.of(p));
        if (!Daylight.DAYLIGHT.surging(p)) Daylight.DAYLIGHT.spend(p, light);
        pose(p, ArmPose.SUN_GIVE, 20);
        Vec3 hand = hand(p, true);
        int ticks = Math.max(6, (int) (hand.distanceTo(Casts.centre(friend)) * .8));
        show(p, Piece.SUN_SHARE, hand, Casts.centre(friend), 1, friend, ticks);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.4F);
        Casts.start(Flash.later(p, ticks, () -> {
            if (!friend.isAlive()) return;
            PlayerEnergyService.restore(friend, light);
            sound(p, friend.position(), SoundEvents.BEACON_POWER_SELECT, .6F, 1.8F);
        }));
        return true;
    }

    /** Dawn: morning light where you stand, or ({@code midsummer}) wherever you go. */
    static final class Dawn extends Casts.Cast {
        private Vec3 at;
        private final boolean follows;
        Dawn(ServerPlayer p) {
            super(p, NewPowers.SUNBORN);
            at = StyleOps.ground(level, p.position().add(0, .3, 0)); follows = has(p, "midsummer");
            pose(p, ArmPose.SUN_CALL, 20);
            show(p, Piece.SUN_DAWN, at, at.add(0, 1, 0), DAWN_RADIUS, follows ? p : null, DAWN_TICKS);
            stands(Piece.SUN_DAWN, at, DAWN_TICKS);
            sound(p, at, SoundEvents.BEACON_ACTIVATE, 1, 1.3F);
        }
        boolean covers(LivingEntity t) { return t.level() == level && t.position().distanceToSqr(at) < DAWN_RADIUS * DAWN_RADIUS; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (follows) at = p.position();
            if (age % 10 != 1) return age < DAWN_TICKS;
            lightBlock(level, at.add(0, 1.5, 0), 16, 14);
            for (LivingEntity f : Casts.friends(p, at, DAWN_RADIUS, true)) {
                if (f instanceof ServerPlayer friend) PlayerEnergyService.restore(friend, 1.5);
                StyleOps.effect(f, MobEffects.NIGHT_VISION, 230, 0);
            }
            return age < DAWN_TICKS;
        }
    }

    /** Whether this player stands in light that counts as the sun: a Midsummer dawn, or a Long Day. */
    static boolean lit(ServerPlayer p) {
        for (Dawn d : Casts.all(Dawn.class)) if (d.follows && (d.p == p || com.jayptucker.heroesevolved.team.Allies.allied(d.p, p)) && d.covers(p)) return true;
        return SunbornUltimates.day(p);
    }

    // ---- Corona

    /** Prominence: a great loop of light that comes down on a far foe, and from there on the next. */
    private static final class Prominence extends Casts.Cast {
        private final Set<UUID> struck = new HashSet<>();
        private LivingEntity foe;
        private Vec3 from, to;
        private int left = 3, landsAt = 6 + PROMINENCE_FLIGHT;
        Prominence(ServerPlayer p, LivingEntity foe) { super(p, NewPowers.SUNBORN); this.foe = foe; pose(p, ArmPose.SUN_THROW, 18); sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .8F, 1.2F); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age < 6) return true;
            if (age == 6) leap(hand(p, true));
            if (age < landsAt) return true;
            for (LivingEntity t : StyleHits.foes(p, to, 2.4)) { Casts.hurt(p, t, damage(p, (t == foe ? 8 : 4) * (left == 3 ? 1 : .75))); Casts.move(t, new Vec3(0, .3, 0)); struck.add(t.getUUID()); }
            show(p, Piece.SUN_HALO_BURST, to, to.add(0, 1, 0), 2.6, null);
            sound(p, to, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1, 1.2F);
            if (--left <= 0) return false;
            foe = StyleHits.foes(p, to, 11).stream().filter(t -> !struck.contains(t.getUUID())).min(Comparator.comparingDouble(t -> t.distanceToSqr(to))).orElse(null);
            if (foe == null) return false;
            leap(to);
            return true;
        }
        private void leap(Vec3 start) {
            from = start; to = Casts.centre(foe); landsAt = age + PROMINENCE_FLIGHT;
            show(p, Piece.SUN_PROMINENCE, from, to, 1, null, PROMINENCE_FLIGHT);
        }
    }

    /** Sun Walk: a streak of light, three times as fast, through whoever is in the way. */
    private static boolean walk(ServerPlayer p) {
        if (!Soaring.boost(p, SUN_WALK)) return false;
        flag(p, STREAK, true);
        show(p, Piece.SUN_TAKEOFF, p.position(), p.position().add(p.getLookAngle()), 1.8, p);
        sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_3.value(), 1, 1.6F);
        Casts.start(new Casts.Cast(p, NewPowers.SUNBORN) {
            private final Set<UUID> passed = new HashSet<>();
            private Vec3 was = p.position();
            @Override protected boolean tick() {
                Vec3 now = p.position();
                for (LivingEntity t : StyleHits.foes(p, was.lerp(now, .5), was.distanceTo(now) * .5 + 2)) {
                    var box = t.getBoundingBox().inflate(1.2);
                    if (passed.contains(t.getUUID()) || !box.contains(now) && box.clip(was, now).isEmpty()) continue;
                    passed.add(t.getUUID());
                    Casts.hurt(p, t, damage(p, 3));
                    Flash.blind(p, t, 60);
                }
                was = now;
                return age < SUN_WALK && Soaring.boosted(p);
            }
            @Override protected void end() { flag(p, STREAK, false); }
        });
        return true;
    }

    /** Coronal Rain: Zenith's spent light falls on whoever is marked. */
    static void rain(ServerPlayer p) {
        List<LivingEntity> foes = new ArrayList<>(StyleHits.foes(p, p.position(), 24).stream().filter(t -> haloed(t) || marked(p, t) || mark(p) == t).toList());
        if (foes.isEmpty()) return;
        for (int i = 0; i < 8; i++) {
            LivingEntity foe = foes.get(i % foes.size());
            int n = i;
            Casts.start(Flash.later(p, 4 + i * 4, () -> {
                if (!foe.isAlive()) return;
                Vec3 from = Casts.centre(foe).add(Math.cos(n * 2.4) * 3, 11, Math.sin(n * 2.4) * 3);
                Light.fire(p, from, foe, new Light.Shot(3, 20, 0, .4, false, false, false));
            }));
        }
    }

    // ---- The world

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (var it = LIGHTS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            // One in an unloaded chunk waits until the chunk is back.
            if (e.getKey().level.getGameTime() < e.getValue() || !e.getKey().level.isLoaded(e.getKey().at)) continue;
            it.remove();
            out(e.getKey());
        }
        if (now % 20 != 0) return;
        HALOS.values().removeIf(h -> !h.body.isAlive() || h.body.level().getGameTime() >= h.until);
        GLOWING.values().removeIf(until -> now > until + 1200);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) lantern(p);
    }

    /** Lantern: by night the veins light the ground, and friends beside you see clearly. */
    static void lantern(ServerPlayer p) {
        boolean on = NewPowers.wields(p, NewPowers.SUNBORN) && has(p, "lantern") && p.isAlive() && Daylight.DAYLIGHT.of(p) > 1
                && !(p.serverLevel().isDay() && p.serverLevel().canSeeSky(p.blockPosition()));
        flag(p, LANTERN, on);
        if (!on) return;
        lightBlock(p.serverLevel(), p.position().add(0, 1.2, 0), 24, 11);
        for (LivingEntity f : Casts.friends(p, p.position(), 10, false)) StyleOps.effect(f, MobEffects.NIGHT_VISION, 230, 0);
    }

    /** Too bright to hide: Zenith by day or night, and a lit flyer after dark. */
    @SubscribeEvent public static void seen(LivingEvent.LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (Daylight.DAYLIGHT.surging(p) || Soaring.riding(p, Soaring.Kind.SUN) && !p.serverLevel().isDay()) event.modifyVisibility(2);
    }

    @SubscribeEvent public static void struck(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NewPowers.wields(p, NewPowers.SUNBORN)) return;
        boolean light = event.getSource().is(DamageTypeTags.IS_FIRE) || event.getSource().is(DamageTypeTags.IS_LIGHTNING);
        SecondDawn dawn = com.jayptucker.heroesevolved.expansion.Signatures.get(SecondDawn.MECHANIC, p);
        if (dawn != null && light && dawn.drink(event.getAmount())) { event.setCanceled(true); return; }
        Shield shield = Casts.running(p, Shield.class);
        Vec3 from = event.getSource().getSourcePosition();
        if (shield != null && (from == null ? light : from.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) > .3)) {
            if (light) { shield.drink(Math.min(20, event.getAmount() * 2)); event.setCanceled(true); return; }
            if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) { event.setCanceled(true); return; }
        }
        // Photosphere: striking a body that bright costs you your eyes.
        if (Daylight.DAYLIGHT.surging(p) && has(p, "photosphere") && event.getSource().getEntity() instanceof LivingEntity by && Casts.foe(p, by)
                && !com.jayptucker.heroesevolved.newpower.Captives.is(by, com.jayptucker.heroesevolved.newpower.Captives.How.BLIND)) Flash.blind(p, by, 60);
    }

    static void forget(ServerPlayer p) { MARKS.remove(p.getUUID()); }

    /** Server stopping: every light goes out, wherever it is, before the world is saved. */
    static void clear() {
        List<Lit> lit = List.copyOf(LIGHTS.keySet());
        LIGHTS.clear();
        lit.forEach(SunbornNodes::out);
        MARKS.clear(); HALOS.clear(); GLOWING.clear();
    }
}
