package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Turnabout, the surge of {@link Umbra}: the shadow stands up twice as tall, and its owner lies down where it was. It
 * reaches twice as far, takes no shadows for a move, and blows go straight through it; whoever thinks to look down at the
 * dark shape on the ground can hit that. After eight seconds it stops listening, and then it runs ({@link Runaway}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Turnabout {
    private static final Set<UUID> WARNED = new HashSet<>();

    private Turnabout() {}

    public static boolean on(ServerPlayer p) { return Umbra.UMBRA.surging(p); }

    static void started(ServerPlayer p) {
        WARNED.remove(p.getUUID());
        Umbra.UMBRA.allHome(p);
        ShadeService.pose(p, ArmPose.SHADE_TURNABOUT, ShadeGeometry.STANDS_UP + 8);
        ShadeService.show(p, Piece.SHADE_STANDS, p.position(), p.position().add(p.getLookAngle()), 1, p);
        ShadeService.sound(p, p.position(), SoundEvents.WARDEN_EMERGE, .5F, 1.7F);
        ShadeService.sound(p, p.position(), SoundEvents.WOOL_BREAK, 1.4F, .4F);
        ShadeService.shake(p, p.position(), 12, .25F, 12);
    }

    /** Two seconds before it stops listening: the last chance to lay it down for nothing. */
    static void restless(ServerPlayer p) {
        if (ShadeService.has(p, "on_good_terms")) return;
        ShadeService.say(p, "shade.heroesevolved.restless");
        ShadeService.sound(p, p.position(), SoundEvents.WOOL_STEP, .8F, .5F);
    }

    static void tick(ServerPlayer p, int over) {
        if (over <= 0) return;
        if (WARNED.add(p.getUUID())) {
            ShadeService.say(p, ShadeService.has(p, "on_good_terms") ? "shade.heroesevolved.lies_down" : "shade.heroesevolved.not_listening");
            ShadeService.sound(p, p.position(), SoundEvents.WARDEN_AGITATED, .4F, 1.6F);
        }
        // It has begun to do as it likes: a reach of its own at whoever is nearest, now and then.
        if (over % 26 == 13) for (LivingEntity t : Underhand.near(p, p.position(), 5, 1)) {
            ShadeService.show(p, Piece.SHADE_RISE, ShadeGeometry.behind(t.position(), t.getYHeadRot(), .8), t.position(), .8, t);
            ShadeService.blow(p, t, ShadeService.damage(p, 2), t.position().add(1, 0, 0));
        }
    }

    static void ended(ServerPlayer p) { WARNED.remove(p.getUUID()); }

    /** Blows pass through the one standing. Only somebody who looks down finds the one lying at its feet. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void through(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Umbra.UMBRA.surging(p) || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Entity by = event.getSource().getEntity();
        if (by == null) return;
        boolean down = by instanceof Player other ? other.getXRot() > 28 : Casts.boss((LivingEntity) (by instanceof LivingEntity l ? l : p)) ? p.getRandom().nextFloat() < .5F : p.getRandom().nextFloat() < .25F;
        if (down) return;
        event.setCanceled(true);
        ShadeService.show(p, Piece.SHADE_THROUGH, p.position().add(0, 2, 0), p.position().add(0, 2, 0).add(p.position().subtract(by.position()).normalize()), 1, p);
        ShadeService.sound(p, p.position(), SoundEvents.PHANTOM_FLAP, .5F, .7F);
    }

    static void clear() { WARNED.clear(); }
}
