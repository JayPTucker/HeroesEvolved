package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Everybody a spring has thrown, whoever's it was in: a pad's own, a Kicker's, a Flinger's arm. Friends land softly; foes count as up in
 * the air till they're down, which the Overwound care about; and with Second Bounce there's another one waiting where they come down.
 */
public final class Throws {
    /** In the air because of us, till then; softly landed, till then; and not to be thrown again before then. */
    private static final Map<Entity, Long> AIRBORNE = new WeakHashMap<>(), OVERWOUND = new WeakHashMap<>(), CUSHIONED = new WeakHashMap<>(), REARM = new WeakHashMap<>();
    static final int REARMS = 12;
    /** Somebody who'll meet another one where they come down. */
    private static final class Again {
        final ServerPlayer owner; final LivingEntity who; final Vec3 along; final double high; int left; long since;
        Again(ServerPlayer owner, LivingEntity who, Vec3 along, double high, int left) { this.owner = owner; this.who = who; this.along = along; this.high = high; this.left = left; since = who.level().getGameTime(); }
    }
    private static final List<Again> AGAIN = new ArrayList<>();

    private Throws() {}

    private static long now(Entity e) { return e.level().getGameTime(); }
    /** Whether {@code e} is up in the air because an assembler threw it there. */
    public static boolean airborne(Entity e) { return AIRBORNE.getOrDefault(e, -1000L) >= now(e) && !(e.onGround() && AIRBORNE.get(e) - now(e) < AssemblyGeometry.AIRBORNE_TICKS - 4); }
    /** What everything that hits it is worth, while it's up there. */
    static float harder(Entity e) { return OVERWOUND.getOrDefault(e, -1000L) >= now(e) && !e.onGround() ? AssemblyGeometry.OVERWOUND : 1; }
    static boolean cushioned(Entity e) { return CUSHIONED.getOrDefault(e, -1000L) >= now(e); }
    static boolean ready(Entity e) { return REARM.getOrDefault(e, -1000L) <= now(e); }
    static void cushion(Entity e, int ticks) { CUSHIONED.put(e, now(e) + ticks); }

    /** A friend steps on one by themselves; crouching, they've said no. */
    static boolean friend(ServerPlayer owner, LivingEntity e) { return e == owner || Allies.allied(owner, e); }
    /** Whether one of theirs may throw this body now. */
    static boolean may(ServerPlayer owner, LivingEntity e) {
        if (!e.isAlive() || e.isSpectator() || e.isPassenger() || !ready(e) || e instanceof net.minecraft.world.entity.player.Player q && q.getAbilities().flying) return false;
        return friend(owner, e) ? !e.isShiftKeyDown() : Casts.foe(owner, e);
    }

    /** Straight up, a foe. */
    static void up(ServerPlayer owner, LivingEntity t, double high) {
        boolean wound = AssemblySkills.has(owner, AssemblySkills.OVERWOUND);
        if (Casts.boss(t)) return;
        Captives.free(t);
        if (wound) high *= 2;
        double up = AssemblyGeometry.upFor(high) * (1 - Math.min(.8, t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)));
        off(owner, t, new Vec3(0, up, 0), AssemblyGeometry.aloft(up, 0));
        if (wound) OVERWOUND.put(t, now(t) + AssemblyGeometry.aloft(up, 0) + 4);
        if (AssemblySkills.has(owner, AssemblySkills.SECOND_BOUNCE)) again(owner, t, Vec3.ZERO, high);
    }
    /** Along, and down again {@code far} off: friends softly. */
    static void along(ServerPlayer owner, LivingEntity t, Vec3 way, double far, double high) {
        to(owner, t, t.position().add(way.multiply(1, 0, 1).normalize().scale(far)), high);
        if (AssemblySkills.has(owner, AssemblySkills.SECOND_BOUNCE)) again(owner, t, way.multiply(1, 0, 1).normalize().scale(far * .7), high);
    }
    /** To land there. */
    static void to(ServerPlayer owner, LivingEntity t, Vec3 there, double high) {
        boolean friend = friend(owner, t);
        if (!friend && Casts.boss(t)) return;
        Captives.free(t);
        if (AssemblySkills.has(owner, AssemblySkills.OVERWOUND)) { high *= 2; if (!friend) OVERWOUND.put(t, now(t) + 60); }
        Vec3 v = AssemblyGeometry.lob(t.position(), there, high, t instanceof ServerPlayer);
        int ticks = AssemblyGeometry.aloft(v.y, there.y - t.getY());
        off(owner, t, v, ticks);
        if (friend) cushion(t, ticks + 60);
    }
    private static void off(ServerPlayer owner, LivingEntity t, Vec3 v, int ticks) {
        REARM.put(t, now(t) + REARMS);
        if (!friend(owner, t)) AIRBORNE.put(t, now(t) + Math.max(AssemblyGeometry.AIRBORNE_TICKS, ticks));
        StyleMotion.push(t, v);
        t.hasImpulse = true;
        t.resetFallDistance();
        if (t instanceof ServerPlayer q) StyleMotion.cushion(q, friend(owner, t) ? ticks + 60 : 0);
        ServerLevel level = (ServerLevel) t.level();
        AssemblyMoves.show(level, Piece.MATTER_LAUNCH, t.position(), t.position().add(v), friend(owner, t) ? 1 : 2, t);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, .8F, 1.35F);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, .8F, 1.7F);
    }

    private static void again(ServerPlayer owner, LivingEntity t, Vec3 along, double high) {
        if (AGAIN.stream().noneMatch(a -> a.who == t)) AGAIN.add(new Again(owner, t, along, high, 2));
    }
    static void tick() {
        AGAIN.removeIf(a -> {
            long gone = now(a.who) - a.since;
            if (!a.who.isAlive() || a.who.level() != a.owner.level() || a.left <= 0 || gone > 160) return true;
            if (gone < 5 || !a.who.onGround()) return false;
            if (friend(a.owner, a.who) && a.who.isShiftKeyDown()) return true;
            a.left--; a.since = now(a.who);
            double up = AssemblyGeometry.upFor(a.high * .8);
            AssemblyMoves.show(a.owner, Piece.MATTER_BOUNCED, a.who.position(), a.who.position().add(0, 1, 0), 1, null);
            if (a.along == Vec3.ZERO) off(a.owner, a.who, new Vec3(0, up, 0), AssemblyGeometry.aloft(up, 0));
            else {
                Vec3 v = AssemblyGeometry.lob(a.who.position(), a.who.position().add(a.along), a.high * .8, a.who instanceof ServerPlayer);
                off(a.owner, a.who, v, AssemblyGeometry.aloft(v.y, 0));
                if (friend(a.owner, a.who)) cushion(a.who, 100);
            }
            if (!friend(a.owner, a.who)) StyleHits.hurt(a.owner, a.who, 2);
            return a.left <= 0;
        });
    }
    static void prune(long now) {
        AIRBORNE.values().removeIf(until -> until < now - 40); OVERWOUND.values().removeIf(until -> until < now);
        CUSHIONED.values().removeIf(until -> until < now); REARM.values().removeIf(until -> until < now);
    }
    static void forget(ServerPlayer p) { AGAIN.removeIf(a -> a.owner == p || a.who == p); }
    static void clear() { AIRBORNE.clear(); OVERWOUND.clear(); CUSHIONED.clear(); REARM.clear(); AGAIN.clear(); }
}
