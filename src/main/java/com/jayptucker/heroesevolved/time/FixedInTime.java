package com.jayptucker.heroesevolved.time;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What a rewind leaves as it is (December 2026): bosses, and everything their fights and the story's scenes are made of.
 * They are too heavy in time, as Take It Back and Trade Places already said: a rewind never records, reloads, re-creates
 * or un-makes them, never puts back the ground a fight stands on, and never reaches back past a fight's end.
 *
 * <p>Why: a rewind put back only an entity's saved data. A boss's phase, bar, party, arena and moves live in its fight's
 * own classes, so a reloaded boss had its old health and its new phase; one that had died or been carried off came back
 * as an inert copy nobody ran (a Sylar that never fought, a Dragon whose fight still held the old body, a Riftwing that
 * crashed the server on its first tick); one born since was simply deleted (Inheritance Sylar un-made counted as killed,
 * a free win). The Dragon's eight parts are entities of the Dragon's type, so each rewind near it made eight more
 * Dragons. One question here, asked by {@link TimeRewindEntities} (capture, births, un-making),
 * {@link TimeRewindBlocks} (a fight's ground) and {@link TimeRewindService} (where a rewind may reach).</p>
 */
public final class FixedInTime {
    private FixedInTime() {}

    // ------------------------------------------------------------------
    // Entities
    // ------------------------------------------------------------------

    /** Is this entity out of a rewind's reach: never recorded, reloaded, re-created or un-made? */
    public static boolean entity(Entity e) {
        if (e instanceof Player) return false;
        // A multipart body's parts are the body's, never entities of their own (an Ender Dragon's are Dragons by type).
        if (e instanceof net.neoforged.neoforge.entity.PartEntity<?>) return true;
        // A shot is its shooter's: a boss's skulls, bolts and globs stay with the boss; a player's come back to them.
        if (e instanceof Projectile shot) {
            Entity owner = shot.getOwner();
            return owner != null && !(owner instanceof Projectile) && entity(owner);
        }
        if (loose(e)) return false;
        // The worlds that are a fight's or a scene's own: everything in them but what players brought, dropped or threw.
        if (scene(e.level().dimension())) return true;
        if (e instanceof LivingEntity living && com.jayptucker.heroesevolved.telepathy.TelepathySkills.boss(living)) return true;
        // The fights' own creatures and props, wherever they are.
        if (e instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity
                || e instanceof com.jayptucker.heroesevolved.story.actor.CivilianEntity
                || e instanceof com.jayptucker.heroesevolved.endgame.Riftwing
                || e instanceof com.jayptucker.heroesevolved.endgame.SealboundEntity
                || e instanceof com.jayptucker.heroesevolved.dungeon.EndbornEntity endborn && endborn.kept()
                || e.getTags().contains(com.jayptucker.heroesevolved.story.sylar.SylarEntity.ECHO)
                || e.getPersistentData().getBoolean(com.jayptucker.heroesevolved.wither.WitherMoves.BROOD)) return true;
        // The End's crystals are its Dragon's: they mend it.
        return e instanceof EndCrystal && e.level().dimension() == Level.END;
    }

    /** What a rewind always puts back, even in a scene's own world: what was dropped, lost, knocked loose or lit. */
    private static boolean loose(Entity e) {
        return e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof FallingBlockEntity || e instanceof PrimedTnt;
    }

    /**
     * A world that belongs to a fight or a scene: the Frozen City (the Last Day, the vision, the way back), Sylar's hall,
     * Level Five, the Wither's Ossuary and the Asylum. Their people and props are run by their scenes, not by their saves.
     */
    public static boolean scene(ResourceKey<Level> dimension) {
        return dimension.equals(com.jayptucker.heroesevolved.time.intro.TimeIntroService.DIMENSION)
                || dimension.equals(com.jayptucker.heroesevolved.story.sylar.SylarGeometry.DIMENSION)
                || dimension.equals(com.jayptucker.heroesevolved.story.sylar.LevelFive.DIMENSION)
                || dimension.equals(com.jayptucker.heroesevolved.wither.WitherGeometry.DIMENSION)
                || dimension.equals(com.jayptucker.heroesevolved.asylum.Asylum.DIMENSION);
    }

    // ------------------------------------------------------------------
    // Ground
    // ------------------------------------------------------------------

    /**
     * Is this block a fight's own ground, which a rewind leaves as it is? The End's arena while its finale is on, until
     * its scenery is put away (the Seal's altars, the refuge, what the Dragon and Sylar tore up). The Ossuary, Sylar's hall and Level Five already
     * refuse every break, which a rewind's put-back asks too ({@code WorldMutationPolicy.canEdit}).
     */
    public static boolean ground(ServerLevel level, BlockPos pos) {
        return level.dimension() == Level.END && com.jayptucker.heroesevolved.endgame.EndBattle.current() != null
                && com.jayptucker.heroesevolved.endgame.EndBattle.inArena(pos.getCenter());
    }

    // ------------------------------------------------------------------
    // Where a rewind may reach
    // ------------------------------------------------------------------

    /**
     * A fight's end: where (a world, a centre, a reach), when, and who fought it. A rewind from or into that place, or by
     * anyone who fought it, can't reach before it.
     */
    private record Settled(ResourceKey<Level> dimension, Vec3 center, double reach, long time, Component what, java.util.Set<UUID> who) {}
    private static final List<Settled> SETTLED = new ArrayList<>();
    /** Long enough for the longest rewind (a speedster's minute), as the block journals keep. */
    private static final long KEEP = TimeRewindBlocks.LONGEST_RETENTION_TICKS + 40;

    /**
     * A fight ended here now: its boss fell, it was lost, or it was called off. A rewind can no longer reach back across
     * it from anywhere within {@code reach} of {@code center}, nor land there, and none of {@code who} (its fighters) can
     * rewind across it anywhere: its prizes (in their packs), its losses and its next fight are settled. {@code what}
     * names it for the refusal (the boss's name).
     */
    public static void settle(ServerLevel level, Vec3 center, double reach, Component what, java.util.Collection<UUID> who) {
        long now = level.getServer().overworld().getGameTime();
        SETTLED.removeIf(s -> now - s.time > KEEP);
        SETTLED.add(new Settled(level.dimension(), center, reach, now, what, java.util.Set.copyOf(who)));
    }

    /** For a whole world (the Ossuary, Sylar's hall): its fight ended. */
    public static void settle(ServerLevel level, Component what, java.util.Collection<UUID> who) {
        settle(level, Vec3.ZERO, Double.POSITIVE_INFINITY, what, who);
    }

    /**
     * Why a rewind for {@code player} to {@code time}, when they stood at {@code then} in {@code thenWorld}, can't happen,
     * or null if it can. It can't cross a settled fight, and it can't carry anyone into or out of a scene's world (only a
     * death undone carries them back into a fight that still runs).
     */
    public static Component refusal(ServerPlayer player, long time, ResourceKey<Level> thenWorld, Vec3 then, boolean undoingDeath) {
        for (Settled s : SETTLED) {
            if (s.time <= time) continue;
            if (s.who.contains(player.getUUID()) || near(s, player.level().dimension(), player.position()) || near(s, thenWorld, then))
                return Component.translatable("message.heroesevolved.rewind.settled", s.what);
        }
        ResourceKey<Level> now = player.level().dimension();
        if (!now.equals(thenWorld) && (scene(now) || scene(thenWorld))) {
            if (!(undoingDeath && running(player.getServer(), thenWorld)))
                return Component.translatable("message.heroesevolved.rewind.scene");
        }
        return null;
    }

    private static boolean near(Settled s, ResourceKey<Level> dimension, Vec3 at) {
        return s.dimension.equals(dimension) && (Double.isInfinite(s.reach) || s.center.distanceToSqr(at) <= s.reach * s.reach);
    }

    /** Can a death in {@code level} be undone? Anywhere but a scene's world, unless the fight there still runs. */
    public static boolean undoable(ServerLevel level) {
        return !scene(level.dimension()) || running(level.getServer(), level.dimension());
    }

    /** Is the fight in this scene's world still going, so a death there can be undone back into it? */
    private static boolean running(MinecraftServer server, ResourceKey<Level> world) {
        if (world.equals(com.jayptucker.heroesevolved.wither.WitherGeometry.DIMENSION)) {
            var boss = com.jayptucker.heroesevolved.wither.WitherArena.boss();
            return boss != null && boss.isAlive() && !boss.dying();
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Waiting for a death to be undone
    // ------------------------------------------------------------------

    /**
     * Could {@code id}'s death still be undone (the death screen's fifteen seconds, or a rewind on its way)? A fight
     * holds its outcome while it can: it doesn't count them gone, doesn't call itself abandoned or lost, and its boss
     * doesn't heal as if nobody were fighting.
     */
    public static boolean returning(UUID id) {
        return TimeRewindService.deathPending(id) || RewindTravel.travelling(id);
    }

    /** Is anyone in {@code ids} on their way back from a death? */
    public static boolean anyReturning(Iterable<UUID> ids) {
        for (UUID id : ids) if (returning(id)) return true;
        return false;
    }

    /**
     * A rewind has just put {@code p} back (every landing ends in {@code TimeRewindEntities.restorePlayer}). Dying made a
     * new player object and the fights held the old one: the Wither's cage takes them back as the body they have now.
     * The End's finale and Sylar's duel take back anyone standing in them on their own next tick.
     */
    public static void landed(ServerPlayer p) {
        com.jayptucker.heroesevolved.wither.WitherArena.landed(p);
    }

    public static void clear() { SETTLED.clear(); }
}
