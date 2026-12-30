package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cryo.CryoGeometry;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.cryo.Still;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.network.StillPayload;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cryokinesis's rule for anyone who isn't a player: a gifted mob stops a blow halfway and leaves it standing. It turns to follow
 * whoever it is meant for until {@link #FIXED}, then keeps that way, and at {@link #WAITS} the ice breaks and the blow goes on. Sent
 * and drawn as a player's is ({@link StillPayload}), so the streak in the ice always says where it will go.
 *
 * <p>Getting out of it: step to one side once it has stopped turning. Make the mob reel, or freeze it, and all of it melts. After a
 * cold snap its next hit from close by is caught the same way ({@link #guard}): whoever swung it had better move.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobStill {
    /** When it stops turning, when it goes, how long a cold snap waits for a blow, and how many one mob can have standing. */
    public static final int FIXED = 14, WAITS = 26, GUARD = 80, MOST = 4;

    private static final class Hung {
        final int id; final GiftedMob owner; final ServerLevel level; final LivingEntity meant; final float hurt; final Vec3 at;
        Vec3 way; int age;
        Hung(int id, GiftedMob owner, LivingEntity meant, Vec3 at, Vec3 way, float hurt) { this.id = id; this.owner = owner; this.level = owner.level(); this.meant = meant; this.at = at; this.way = way; this.hurt = hurt; }
    }
    private static final List<Hung> ALL = new ArrayList<>();
    private static final Map<UUID, Long> GUARDS = new HashMap<>();
    /** A player's own count up from one ({@code cryo/Stills}); these count down. */
    private static int next = -1;

    private MobStill() {}

    public static int count() { return ALL.size(); }
    public static int of(GiftedMob g) { return (int) ALL.stream().filter(s -> s.owner == g).count(); }

    /** A blow left standing beside {@code foe}, a step and a half off, on the side {@code turn} radians round from the mob. */
    static void hang(GiftedMob g, LivingEntity foe, double turn, float hurt) {
        Vec3 from = MobMoves.flat(g.mob.position().subtract(foe.position())).yRot((float) turn);
        Vec3 at = foe.position().add(from.scale(2.2 + foe.getBbWidth() * .5));
        // Not inside a wall: nearer the mob, then.
        if (!g.level().noCollision(new AABB(at, at).inflate(.3, 0, .3).expandTowards(0, 1.6, 0))) at = foe.position().lerp(g.mob.position(), .5);
        stand(g, foe, at, hurt);
    }
    private static void stand(GiftedMob g, LivingEntity meant, Vec3 at, float hurt) {
        if (of(g) >= MOST) return;
        Hung s = new Hung(next--, g, meant, at, MobMoves.flat(meant.position().subtract(at)), hurt);
        ALL.add(s);
        tell(s, WAITS);
        MobMoves.sound(s.level, at, SoundEvents.GLASS_PLACE, 1, .9F);
    }
    /** For a while the next blow it is dealt from close by is caught instead of felt. */
    static void guard(GiftedMob g) { GUARDS.put(g.mob.getUUID(), g.level().getGameTime() + GUARD); }

    private static void tell(Hung s, int left) {
        PacketDistributor.sendToPlayersTrackingEntity(s.owner.mob, new StillPayload(s.id, s.owner.mob.getId(), Still.Kind.BLOW.ordinal() | Still.Act.SWING.ordinal() << 3, -1, s.at, s.way,
                (float) CryoGeometry.SWING / CryoGeometry.SWINGING, 1.1F, 1.9F, left));
    }
    /** All of it melted, for the console. */
    public static int dropAll() { int n = ALL.size(); for (Hung s : ALL) tell(s, 0); ALL.clear(); GUARDS.clear(); return n; }

    private static boolean holds(GiftedMob g, ServerLevel level) {
        var mob = g.mob;
        return mob.isAlive() && !mob.isRemoved() && mob.level() == level && !g.staggered() && !Dampening.dampened(mob) && !GuardianDown.down(mob) && !CryoService.isFrozen(mob);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (Hung s : List.copyOf(ALL)) {
            if (s.level.getServer() != event.getServer() || TimeStopService.isStopped(s.owner.mob)) continue;
            if (!holds(s.owner, s.level)) { ALL.remove(s); tell(s, 0); continue; }
            s.age++;
            if (s.age < FIXED && s.meant.isAlive() && s.meant.level() == s.level) { Vec3 to = MobMoves.flat(s.meant.position().subtract(s.at)); if (s.way.dot(to) < .998) { s.way = to; tell(s, WAITS - s.age); } }
            if (s.age == FIXED) MobMoves.sound(s.level, s.at, SoundEvents.GLASS_HIT, .9F, 1.8F);
            if (s.age < WAITS) continue;
            ALL.remove(s);
            tell(s, -1);
            MobMoves.sound(s.level, s.at, SoundEvents.GLASS_BREAK, 1, .8F);
            Vec3 end = s.at.add(s.way.scale(CryoGeometry.SWING));
            for (LivingEntity foe : MobMoves.foes(s.owner, s.at.lerp(end, .5), CryoGeometry.SWING)) {
                Vec3 to = foe.position().subtract(s.at);
                double along = Math.clamp(to.dot(s.way), 0, CryoGeometry.SWING);
                if (Math.abs(to.y) > 1.9 || to.subtract(s.way.scale(along)).horizontalDistance() > CryoGeometry.SWING_WIDTH * .5 + foe.getBbWidth() * .5) continue;
                MobMoves.hurt(s.owner, foe, s.hurt);
                MobMoves.push(foe, s.way.scale(.6).add(0, .3, 0));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void damage(LivingIncomingDamageEvent event) {
        if (GUARDS.isEmpty() || event.getAmount() <= 0 || event.getEntity().level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        LivingEntity hit = event.getEntity();
        Long until = GUARDS.get(hit.getUUID());
        if (until == null) return;
        if (hit.level().getGameTime() > until) { GUARDS.remove(hit.getUUID()); return; }
        GiftedMob g = GiftedMobs.of(hit);
        if (g == null || !(event.getSource().getEntity() instanceof LivingEntity from) || event.getSource().getDirectEntity() != from || from.distanceTo(hit) > 6 || !holds(g, g.level())) return;
        GUARDS.remove(hit.getUUID());
        event.setCanceled(true);
        stand(g, from, hit.position().add(MobMoves.flat(from.position().subtract(hit.position())).scale(.8)), Math.min(CryoGeometry.CAP, event.getAmount()));
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { ALL.clear(); GUARDS.clear(); }
}
