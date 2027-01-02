package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * People asleep in stasis pods: Noonday's, in the cold room and under its tower ({@code reborn/ColdRoom}, {@code reborn/Undercroft}).
 * A sleeper is a {@link com.jayptucker.heroesevolved.story.actor.CivilianEntity} with no will (no AI, so it never moves, falls or
 * is pushed), never hurt, silent, and tagged so it is found again and never spoken to. No event counts, picks or moves one
 * ({@link com.jayptucker.heroesevolved.village.Villagers#inStasis}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PodSleepers {
    /** On every body in a pod. */
    public static final String TAG = "heroesevolved_pod_sleeper";

    private PodSleepers() {}

    /** The space inside pod {@code base}. */
    private static AABB inside(BlockPos base) { return new AABB(base).expandTowards(0, 1, 0).deflate(0.05); }

    /** Whoever is sealed in the pod at {@code base} (none if its chunk's entities aren't loaded). */
    public static List<Mob> in(ServerLevel level, BlockPos base) {
        return level.getEntitiesOfClass(Mob.class, inside(base), v -> v.getTags().contains(TAG));
    }

    /** Whether someone is sealed in the pod at {@code base}. */
    public static boolean occupied(ServerLevel level, BlockPos base) { return !in(level, base).isEmpty(); }

    /** Nothing lingers on a body in stasis: no potion, poison, glow or radiation an event would put on it. */
    @SubscribeEvent
    public static void noEffects(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (com.jayptucker.heroesevolved.village.Villagers.inStasis(event.getEntity()))
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    /** Nor does lightning make a witch of one. */
    @SubscribeEvent
    public static void noChange(net.neoforged.neoforge.event.entity.living.LivingConversionEvent.Pre event) {
        if (com.jayptucker.heroesevolved.village.Villagers.inStasis(event.getEntity())) event.setCanceled(true);
    }

    /** Nobody trades with, or leads off, the sleeping. */
    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!event.getTarget().getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void interactAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!event.getTarget().getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }
}
