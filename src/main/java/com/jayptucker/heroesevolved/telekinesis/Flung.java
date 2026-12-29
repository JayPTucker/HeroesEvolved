package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;

/**
 * Whatever a far hand has let go of, for as long as it's still on its way: somebody, or something. It hurts what it hits. Bowling, it
 * hurts everybody on the way as well; on a string, it comes back to the hand; with Carom, a body that meets a wall comes off it at
 * whoever's nearest. A body driven straight down lands as hard as it's sent, and nothing's added for the fall.
 */
public final class Flung {
    /** How long after it leaves the hand it's still theirs. */
    private static final int BODY = 55, THING = 60, BACK_BY = 26;
    private static final class Flight {
        final ServerPlayer p; final ServerLevel level; final Entity what; final float damage; final boolean down;
        final Set<UUID> struck = new HashSet<>();
        int age; int lasts; boolean bowls, string, rebounded, back;
        /** What to do with it when it gets there. */
        ItemStack stack = ItemStack.EMPTY;
        /** How hard whatever it lands on or in is hit as well. */
        double splash;
        Flight(ServerPlayer p, Entity what, float damage, boolean down, int lasts) { this.p = p; level = p.serverLevel(); this.what = what; this.damage = damage; this.down = down; this.lasts = lasts; }
    }
    private static final List<Flight> ALL = new ArrayList<>();
    private Flung() {}

    /** Somebody, off that way. What they hit, a wall or a neighbour, is as hard as {@code damage}. */
    static void body(ServerPlayer p, LivingEntity t, Vec3 velocity, float damage) {
        ALL.removeIf(f -> f.what == t);
        TelekinesisService.setVelocity(t, velocity);
        Flight f = new Flight(p, t, damage, false, BODY);
        f.bowls = KineticSkills.has(p, KineticSkills.BOWLING);
        f.string = KineticSkills.has(p, KineticSkills.ON_A_STRING);
        ALL.add(f);
    }
    /** Straight down, for {@code damage}, and {@code splash} blocks of whoever's round where they land feel some of it. */
    static void down(ServerPlayer p, LivingEntity t, double speed, float damage, double splash) {
        ALL.removeIf(f -> f.what == t);
        TelekinesisService.setVelocity(t, new Vec3(0, -speed, 0));
        Flight f = new Flight(p, t, damage, true, 45);
        f.splash = splash;
        ALL.add(f);
    }
    /** A thing, off that way. An item's hand is still open for it, if it's on a string. */
    static void thing(ServerPlayer p, Entity e, Vec3 velocity, float damage) {
        ALL.removeIf(f -> f.what == e);
        TelekinesisService.setVelocity(e, velocity);
        Flight f = new Flight(p, e, damage, false, THING);
        f.bowls = KineticSkills.has(p, KineticSkills.BOWLING);
        f.string = KineticSkills.has(p, KineticSkills.ON_A_STRING);
        if (e instanceof ItemEntity item) f.stack = item.getItem();
        ALL.add(f);
    }
    /** A bottle that breaks where it lands, as if they'd thrown it. */
    static void bottle(ServerPlayer p, Vec3 from, ItemStack potion, Vec3 velocity) {
        ThrownPotion thrown = new ThrownPotion(p.serverLevel(), p);
        thrown.setItem(potion.copyWithCount(1));
        thrown.setPos(from);
        thrown.setDeltaMovement(velocity);
        p.serverLevel().addFreshEntity(thrown);
    }

    public static boolean driven(Entity e) { return ALL.stream().anyMatch(f -> f.down && f.what == e); }
    public static boolean flying(Entity e) { return ALL.stream().anyMatch(f -> f.what == e); }
    static void forget(ServerPlayer p) { ALL.removeIf(f -> f.p == p); }
    static void clear() { ALL.clear(); }

    static void tick() { for (Flight f : List.copyOf(ALL)) if (ALL.contains(f) && !tick(f)) ALL.remove(f); }
    private static boolean tick(Flight f) {
        Entity e = f.what;
        if (!e.isAlive() || e.level() != f.level || f.p.isRemoved() || f.p.level() != f.level || ++f.age > f.lasts || FarHands.on(e) != null) return false;
        if (f.back) return comesBack(f);
        LivingEntity body = e instanceof LivingEntity t ? t : null;
        Vec3 going = e.getDeltaMovement();
        if (f.down) {
            if (!e.onGround() && !e.verticalCollision && !e.isInWater()) { e.resetFallDistance(); return true; }
            lands(f, body);
            return false;
        }
        if (body != null && f.age > 1 && body.horizontalCollision) { wall(f, body, going); return f.string && back(f) || ALL.stream().anyMatch(o -> o != f && o.what == e); }
        if (going.lengthSqr() > .06) meets(f, going);
        if (!e.isAlive()) return false;
        boolean spent = f.age > 4 && (e.onGround() || e.isInWater() || going.lengthSqr() < .06);
        if (f.string && (spent || f.age > BACK_BY)) return back(f);
        // An item that's finished with is only an item again.
        return !spent || body != null && going.lengthSqr() > .04;
    }
    /** Into the ground, or whatever's in the way of it. */
    private static void lands(Flight f, LivingEntity t) {
        t.resetFallDistance();
        StyleHits.hurt(f.p, t, f.damage);
        TelekinesisService.setVelocity(t, new Vec3(0, -.1, 0));
        Vec3 at = t.position();
        impact(f.level, at.add(0, .1, 0), new Vec3(0, 1, 0), 2.4);
        StyleHits.sound(f.p, at, SoundEvents.ANVIL_LAND, .5F, .8F);
        CameraShakePayload.sendAround(f.level, at, 12, .3F, 6);
        if (f.splash > 0) for (LivingEntity near : StyleHits.foes(f.p, at, f.splash)) if (near != t) { StyleHits.hurt(f.p, near, f.damage * .5F); StyleHits.away(near, at, new Vec3(0, 0, 1), .8, .3); }
    }
    /** Into something that isn't going to move. */
    private static void wall(Flight f, LivingEntity t, Vec3 going) {
        ServerPlayer p = f.p;
        boolean friend = Allies.allied(p, t);
        Vec3 at = Casts.centre(t), in = going.lengthSqr() < .01 ? p.getLookAngle() : going.normalize();
        impact(f.level, at.add(in.scale(t.getBbWidth() * .5)), in.reverse(), 1.5);
        StyleHits.sound(p, at, SoundEvents.ANVIL_LAND, .5F, .9F);
        if (friend) { t.resetFallDistance(); return; }
        if (Casts.foe(p, t)) StyleHits.hurt(p, t, f.damage);
        if (!t.isAlive() || f.rebounded || !KineticSkills.has(p, KineticSkills.CAROM)) return;
        // Off it, at whoever's nearest. Once.
        StyleHits.foes(p, at, 8).stream().filter(o -> o != t && StyleHits.exposed(p, at, Casts.centre(o))).min(Comparator.comparingDouble(o -> o.distanceToSqr(t))).ifPresent(o -> {
            TelekinesisService.setVelocity(t, Casts.centre(o).subtract(at).normalize().scale(1.9).add(0, .15, 0));
            Flight on = new Flight(p, t, f.damage * .7F, false, 30);
            on.rebounded = true; on.bowls = true; on.string = f.string;
            ALL.add(on);
        });
    }
    /** Whoever's in the way of it. */
    private static void meets(Flight f, Vec3 going) {
        ServerPlayer p = f.p;
        Entity e = f.what;
        Vec3 from = e.getBoundingBox().getCenter(), to = from.add(going);
        double wide = e instanceof ItemEntity ? .4 : .3;
        for (LivingEntity t : f.level.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().expandTowards(going).inflate(wide), t -> t != e && t != p && Casts.foe(p, t) && FarHands.on(t) == null && !e.hasIndirectPassenger(t))) {
            if (e instanceof ItemEntity && t.getBoundingBox().inflate(wide).clip(from, to).isEmpty() && !t.getBoundingBox().inflate(wide).contains(from)) continue;
            if (!f.struck.add(t.getUUID())) continue;
            // The first of them has all of it. After that, only a ball that's bowling's got anything left.
            float damage = f.struck.size() == 1 ? f.damage : f.damage * .7F;
            Vec3 at = Casts.centre(t);
            if (!f.stack.isEmpty() && f.stack.isDamageableItem()) Wields.lands(p, t, f.stack, damage);
            else StyleHits.hurt(p, t, damage);
            // A pot of paint's as good as anything, but it's somebody's head that stops it.
            StyleHits.shove(t, going.normalize().scale(Math.min(1.3, .35 + going.length() * .3)).add(0, .22, 0));
            if (e instanceof LivingEntity body && Casts.foe(p, body)) StyleHits.hurt(p, body, f.damage * .5F);
            if (e instanceof ItemEntity item) { if (f.stack.isEmpty()) { item.discard(); return; } item.setItem(f.stack); }
            impact(f.level, at, going.normalize().reverse(), Math.max(.8, t.getBbWidth() * 1.3));
            StyleHits.sound(p, at, e instanceof ItemEntity ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .9F);
            if (!f.bowls) {
                TelekinesisService.setVelocity(e, e instanceof VehicleEntity ? going.scale(.5) : new Vec3(going.x * -.08, .16, going.z * -.08));
                if (f.string) f.age = Math.max(f.age, BACK_BY);
                f.lasts = Math.min(f.lasts, f.age + 6);
                return;
            }
        }
    }
    /** The other end of the string. */
    private static boolean back(Flight f) {
        if (f.damage <= 0) return false;
        f.back = true; f.age = 0; f.lasts = 40;
        return true;
    }
    private static boolean comesBack(Flight f) {
        Entity e = f.what;
        Vec3 to = KineticMoves.hand(f.p).subtract(e.getBoundingBox().getCenter());
        boolean there = to.length() < (e instanceof LivingEntity ? 4 : 2);
        if (there) {
            FarHand h = FarHands.free(f.p);
            if (h != null) {
                if (e instanceof LivingEntity) pairFresh(f);
                FarHands.take(f.p, e, false);
            }
            return false;
        }
        TelekinesisService.setVelocity(e, TelekinesisService.safeVelocity(e, to.normalize().scale(Math.min(1.5, to.length() * .4)).add(0, .06, 0)));
        e.resetFallDistance();
        return true;
    }
    /** On a string they never got away in the first place. */
    private static void pairFresh(Flight f) { FarHands.pair(f.p).wriggled.remove(f.what.getUUID()); }

    static void impact(ServerLevel level, Vec3 at, Vec3 normal, double size) { TelekinesisService.show(level, Piece.KINETIC_IMPACT, at, at.add(normal), (float) size, null, -1); }
    /** Their head's still ringing. */
    static void reels(ServerPlayer p, LivingEntity t, int ticks) {
        if (!t.isAlive() || Casts.boss(t)) ticks = Math.min(ticks, 10);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 3, false, false, true), p);
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1, false, false, true), p);
    }
}
