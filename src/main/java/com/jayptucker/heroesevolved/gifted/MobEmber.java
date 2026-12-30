package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.pyro.PyroGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pyrokinesis's rule for anyone who isn't a player: a gifted mob, a renegade, Peter. It breathes in, and the foe it had set
 * alight goes dark; {@link #WAITS} ticks later it breathes out, and they burst, on them and on everyone standing near. Drawn by
 * the players' own art ({@code pyro/Embers}), so black cracks with red in them mean the same thing here.
 *
 * <p>Getting out of it: get wet, stand still and sneak for a second, get out of its sight or {@link #REACH} away, or make it
 * reel. And whatever they do, stepping away from their friends keeps it to one.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobEmber {
    /** From the breath in to the breath out, and how far that second breath carries. */
    public static final int WAITS = 50;
    public static final double REACH = 16;

    private static final class Ember {
        final GiftedMob owner; final LivingEntity body; final ServerLevel level; final float damage;
        int age, patted;
        Ember(GiftedMob owner, LivingEntity body, float damage) { this.owner = owner; this.body = body; this.level = owner.level(); this.damage = damage; }
    }
    private static final Map<UUID, Ember> DARK = new LinkedHashMap<>();

    private MobEmber() {}

    public static boolean dark(LivingEntity body) { return DARK.containsKey(body.getUUID()); }
    public static int count() { return DARK.size(); }

    /** Breathe in: {@code body}'s fire is out, and waiting. False if it wasn't burning, or something put it out for good. */
    static boolean starve(GiftedMob g, LivingEntity body, float damage) {
        if (!body.isAlive() || !body.isOnFire() || dark(body) || com.jayptucker.heroesevolved.pyro.Embers.dark(body) != null || body.fireImmune()) return false;
        body.clearFire();
        if (body.isInWaterOrBubble() || Elements.doused(body)) return false;
        Ember e = new Ember(g, body, damage);
        DARK.put(body.getUUID(), e);
        SetPiecePayload.send(e.level, Piece.PYRO_STARVE, MobMoves.chest(body), MobMoves.hand(g.mob), body.getBbHeight(), g.mob);
        shown(e);
        MobMoves.sound(e.level, body.position(), SoundEvents.FIRE_EXTINGUISH, .9F, .6F);
        return true;
    }

    private static void shown(Ember e) {
        SetPiecePayload.sendSeeded(e.level, Piece.PYRO_DARK, e.body.position(), new Vec3(e.age, WAITS, WAITS + 10), e.body.getBbHeight(), e.body, 0, 0);
    }

    /** Breathe out: they burst, and so does whoever else of this one's was dark in it. False if they weren't dark. */
    static boolean open(GiftedMob g, LivingEntity body) {
        Ember e = DARK.get(body.getUUID());
        if (e == null || e.owner != g) return false;
        DARK.remove(body.getUUID());
        Vec3 at = body.position();
        SetPiecePayload.send(e.level, Piece.PYRO_BACKDRAFT, at, at.add(0, 1, 0), (float) PyroGeometry.BURST_RADIUS, null);
        MobMoves.sound(e.level, at, SoundEvents.GENERIC_EXPLODE.value(), .9F, 1.05F);
        CameraShakePayload.sendAround(e.level, at, 12, .35F, 6);
        MobMoves.hurt(g, body, e.damage);
        for (LivingEntity t : MobMoves.foes(g, at, PyroGeometry.BURST_RADIUS)) {
            if (t == body) continue;
            MobMoves.hurt(g, t, e.damage * .6F);
            MobMoves.push(t, MobMoves.flat(t.position().subtract(at)).scale(.6).add(0, .35, 0));
            if (dark(t)) g.later(PyroGeometry.LINK, () -> open(g, t));
        }
        return true;
    }

    private static void out(Ember e) {
        DARK.remove(e.body.getUUID(), e);
        SetPiecePayload.send(e.level, Piece.PYRO_OUT, e.body.position(), MobMoves.chest(e.body), e.body.getBbHeight(), null);
        MobMoves.sound(e.level, e.body.position(), SoundEvents.FIRE_EXTINGUISH, .4F, 1.5F);
    }
    /** All of it simply out, for the console. */
    public static int dropAll() { int n = DARK.size(); for (Ember e : List.copyOf(DARK.values())) out(e); return n; }

    private static boolean holds(Ember e) {
        var mob = e.owner.mob;
        return mob.isAlive() && !mob.isRemoved() && mob.level() == e.level && !e.owner.staggered() && !Dampening.dampened(mob) && !GuardianDown.down(mob)
                && !com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(mob) && mob.distanceToSqr(e.body) <= REACH * REACH;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (Ember e : List.copyOf(DARK.values())) {
            if (e.level.getServer() != event.getServer() || DARK.get(e.body.getUUID()) != e) continue;
            if (!e.body.isAlive() || e.body.isRemoved() || e.body.level() != e.level) { DARK.remove(e.body.getUUID()); continue; }
            if (TimeStopService.isStopped(e.owner.mob) || TimeStopService.isStopped(e.body)) continue;
            if (!holds(e) || e.body.isInWaterOrBubble() || Elements.doused(e.body)) { out(e); continue; }
            e.age++;
            e.body.clearFire();
            if (e.body.isSprinting()) e.body.setSprinting(false);
            boolean still = e.body instanceof Player && e.body.isShiftKeyDown() && e.body.getDeltaMovement().horizontalDistanceSqr() < .002;
            e.patted = still ? e.patted + 1 : 0;
            if (e.patted >= PyroGeometry.PAT_OUT) { out(e); continue; }
            if (e.age % (e.age < WAITS / 2 ? 10 : 5) == 0) MobMoves.sound(e.level, e.body.position(), SoundEvents.FLINTANDSTEEL_USE, .4F, 1.7F);
            if (e.age % 10 == 0) shown(e);
            if (e.age < WAITS) continue;
            // The breath out has to reach them.
            if (!e.owner.mob.hasLineOfSight(e.body)) { out(e); continue; }
            Vec3 from = MobMoves.hand(e.owner.mob);
            SetPiecePayload.send(e.level, Piece.PYRO_PUFF, from, MobMoves.chest(e.body), 1, e.owner.mob);
            open(e.owner, e.body);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { DARK.clear(); }
}
