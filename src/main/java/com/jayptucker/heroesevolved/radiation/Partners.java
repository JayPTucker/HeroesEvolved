package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.electro.Rungs;
import com.jayptucker.heroesevolved.hydro.Waters;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Two friends who can do something with it. <b>Cooling Tower:</b> standing in a friend's water takes forty off them, and it all goes up
 * as steam, which scalds every foe in it and hides the two of them. <b>Power Station:</b> a friend of Electrokinesis, sneaking with a
 * hand on their back, takes what they can't use, and it comes out as lightning. Neither is a combo: nobody presses anything for it.
 */
final class Partners {
    private static final int COOLS = 40, STEAM = 60, WAIT = 200;
    private static final double HAND = 2.2, ARC = 8, CLOUD = 4.5;
    private static final Map<UUID, Long> COOLED = new HashMap<>();
    private Partners() {}

    static void tick(ServerPlayer p) {
        long now = Reserve.now(p);
        if (Core.in(p) < COOLS || Core.pinned(p)) return;
        if (now % 5 == 1 && now - COOLED.getOrDefault(p.getUUID(), -1000L) > WAIT) tower(p, now);
        if (now % 10 == 4) station(p);
    }
    private static void tower(ServerPlayer p, long now) {
        Waters.Body water = Waters.near(p.serverLevel(), p.position(), 1.6);
        if (water == null || water.owner == p || !water.away() || !RadiationMoves.friend(p, water.owner)) return;
        COOLED.put(p.getUUID(), now);
        Core.pay(p, COOLS);
        Vec3 at = p.position();
        RadiationMoves.say(p, "radiation.heroesevolved.cooling_tower");
        RadiationMoves.sound(p, at, SoundEvents.FIRE_EXTINGUISH, 1.4F, .6F);
        for (ServerPlayer hid : new ServerPlayer[]{p, water.owner}) if (hid.distanceToSqr(at) < 144) hid.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, STEAM, 0, false, false));
        Casts.start(new RadiationMoves.Out(p) {
            @Override protected boolean tick() {
                if (age % 2 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + .8, at.z, 8, CLOUD * .4, .7, CLOUD * .4, .02);
                if (age % 20 == 5) for (LivingEntity t : Vents.round(p, at, CLOUD)) Vents.hurt(p, t, 2.5);
                return age < STEAM;
            }
        });
    }
    private static void station(ServerPlayer p) {
        for (LivingEntity f : Casts.friends(p, p.position(), HAND + 1, false)) {
            if (!(f instanceof ServerPlayer friend) || !friend.isShiftKeyDown() || friend.distanceTo(p) > HAND || !NewPowers.wields(friend, ModAbilities.ELECTROKINESIS_ID)
                    || p.getBoundingBox().getCenter().subtract(friend.getEyePosition()).normalize().dot(friend.getLookAngle()) < .7) continue;
            Core.pay(p, 6);
            Rungs.RUNGS.give(friend, .5, true);
            Rungs.RUNGS.sync(friend, true);
            RadiationMoves.show(p, Piece.RAD_DRAW, p.getBoundingBox().getCenter(), friend.position().add(0, 1.2, 0), 1, friend, 2);
            LivingEntity foe = StyleHits.foes(friend, friend.position().add(0, 1, 0), ARC).stream().filter(t -> StyleHits.exposed(friend, friend.getEyePosition(), t.getBoundingBox().getCenter()))
                    .min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(friend))).orElse(null);
            if (foe == null) continue;
            StyleHits.hurt(friend, foe, 3);
            RadiationMoves.show(friend, Piece.ELECTRO_ARC, friend.position().add(0, 1.2, 0), foe.getBoundingBox().getCenter(), 1, friend);
            RadiationMoves.sound(friend, foe.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, .35F, 1.8F);
        }
    }
    static void forget(ServerPlayer p) { COOLED.remove(p.getUUID()); }
    static void clear() { COOLED.clear(); }
}
