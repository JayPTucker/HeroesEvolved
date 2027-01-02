package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerWipe;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

/**
 * The crossing (docs/the-new-world.md): the black hole lets someone go into the new world. Their power is torn out of
 * them (kept on record with the Mastery they had in it, never usable), what was in their ender chest stays behind with
 * the old world, the bed or anchor they woke at there is forgotten, and they come out of the sky over a spot of their
 * own, round the first town and well apart ({@link LandingSpots}), and fall ({@link Landfall}). Only what they carry comes with them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Crossing {
    private Crossing() {}

    /**
     * Whoever goes from one world to another stands on nothing yet. Minecraft remembers the block somebody stood on by its place alone, and asks the
     * world they are in now for the block at that place before they first move: land nobody is near, made while the whole server waits. (It waited
     * a minute behind everything four landings were having made, and all four were timed out.)
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void changedWorld(PlayerEvent.PlayerChangedDimensionEvent event) { event.getEntity().mainSupportingBlockPos = Optional.empty(); }

    /**
     * {@code p} crosses now. {@code how}: "sylar", "walked", "late", "newcomer", "began" or "admin"; {@code mode} the game mode to come down
     * in (survival if none, or if it was spectator); {@code debris}: pieces of the End come down round them after they
     * strike (everyone the hole took). False if there is no new world to cross into.
     */
    public static boolean cross(ServerPlayer p, String how, @Nullable GameType mode, boolean debris) { return cross(p, how, mode, debris, false); }

    /**
     * The console's jump along the story ({@code admin/AdminJump}): {@code p} has crossed and stands at their landing. What a
     * crossing leaves behind is left behind, on record as always; but there is no fall, so nothing they carry burns and
     * nothing comes down after them.
     */
    public static boolean quietly(ServerPlayer p) { return cross(p, "admin", p.gameMode.getGameModeForPlayer(), false, true); }

    private static boolean cross(ServerPlayer p, String how, @Nullable GameType mode, boolean debris, boolean stands) {
        MinecraftServer server = p.getServer();
        ServerLevel world = server == null ? null : NewWorld.world(server);
        if (world == null) {
            HeroesEvolved.LOGGER.error("{} can't cross: this server has no new world (heroesevolved:new_world)", p.getGameProfile().getName());
            return false;
        }
        NewWorldData data = NewWorldData.get(server);
        // (Asked while they still have the power.)
        if ("admin".equals(how)) com.jayptucker.heroesevolved.endgame.BladeWounds.sent(p);
        NewWorldData.Crossed before = data.crossed(p.getUUID());
        if (before != null) return again(p, world, data, before, mode, debris, stands);
        // What stays behind: the power (on record, with its Mastery), and the ender chest.
        ResourceLocation power = PlayerAbilityService.getData(p).assignedPower().map(Map.Entry::getKey).orElse(null);
        long mastery = power == null ? 0 : p.getData(ModDataAttachments.PLAYER_PROGRESSION).mastery();
        ListTag chest = p.getEnderChestInventory().createTag(p.registryAccess());
        p.getEnderChestInventory().clearContent();
        if (power != null) {
            com.jayptucker.heroesevolved.dungeon.DungeonData.lose(p);
            PowerWipe.strip(p);
            PlayerPowerSyncService.sync(p);
        }
        // Worldwalking: where they slept is what their first cut will open on, and the shards are whoever's had Space-Time.
        com.jayptucker.heroesevolved.worldwalking.Bearer.crossed(p, power);
        if ("began".equals(how) && com.jayptucker.heroesevolved.worldwalking.Bearer.began(p)) {
            // What is left of Hiro's sword is theirs, in their hands and in them.
            p.getInventory().add(com.jayptucker.heroesevolved.time.TimeCrack.shards());
            com.jayptucker.heroesevolved.endgame.BladeWounds.began(p);
        }
        // The bed or anchor they woke at in the old world means nothing now.
        p.setRespawnPosition(Level.OVERWORLD, null, 0, false, false);
        NewWorld.sunny(p);
        BlockPos landing = LandingAhead.take(p, world);
        data.cross(p.getUUID(), new NewWorldData.Crossed(p.getGameProfile().getName(), server.overworld().getGameTime(), System.currentTimeMillis(),
                how, power, mastery, chest, landing, false, new ListTag(), false));
        down(p, world, landing, mode, debris, stands);
        HeroesEvolved.LOGGER.info("{} crosses into the new world ({}{}), coming down at {} {}", p.getGameProfile().getName(), how,
                power == null ? ", with no power" : ", leaving " + power, landing.getX(), landing.getZ());
        return true;
    }

    /**
     * Someone who has crossed already, taken again (an admin had put them back in the End): down they come, with all they
     * have now. The record of what they first left behind is the only copy of it, so it stays as it is.
     */
    private static boolean again(ServerPlayer p, ServerLevel world, NewWorldData data, NewWorldData.Crossed before, @Nullable GameType mode, boolean debris, boolean stands) {
        NewWorld.sunny(p);
        BlockPos landing = LandingAhead.take(p, world);
        data.cross(p.getUUID(), before.again(landing));
        down(p, world, landing, mode, debris, stands);
        HeroesEvolved.LOGGER.info("{} falls into the new world again, coming down at {} {}", p.getGameProfile().getName(), landing.getX(), landing.getZ());
        return true;
    }

    /** Out of the sky over {@code landing}, or on the ground there at once if the fall's cutscene is off ({@code stands}: with no fall at all). */
    private static void down(ServerPlayer p, ServerLevel world, BlockPos landing, @Nullable GameType mode, boolean debris, boolean stands) {
        GameType as = mode == null || mode == GameType.SPECTATOR ? GameType.SURVIVAL : mode;
        if (stands) Landfall.setDown(p, world, landing, as);
        else if (Cutscenes.on(Cutscene.FALL)) {
            drop(p, world, landing, as);
            Landfall.begin(p, world, landing, debris);
        } else Landfall.land(p, world, landing, as, debris);
    }

    /** Someone joining for the first time after the End was won: they come down into the new world, with nothing. */
    public static boolean newcomer(ServerPlayer p) {
        // The old world's waking in the bunker never comes for them.
        p.setData(ModDataAttachments.BUNKER_AWOKEN, true);
        return cross(p, "newcomer", p.gameMode.getGameModeForPlayer(), false);
    }

    /** Someone comes into a world that begins with the fall ({@link Beginning}): as one of those the black hole took, though nobody saw it take them. */
    static boolean began(ServerPlayer p) { return cross(p, "began", p.gameMode.getGameModeForPlayer(), true); }

    /**
     * Out of the sky over {@code landing}: the ground there is made (its chunk), they are put {@link NewWorldGeometry#FALL_FROM}
     * over it, and as far again as they fall in their own eyes first ({@link NewWorldGeometry#EYES_DROP}), and thrown down.
     */
    static void drop(ServerPlayer p, ServerLevel world, BlockPos landing, GameType mode) {
        world.getChunk(landing);
        Vec3 ground = NewWorld.ground(world, landing);
        double y = ground.y + NewWorldGeometry.FALL_FROM + NewWorldGeometry.EYES_DROP;
        p.stopRiding();
        p.ejectPassengers();
        // And put there outright: a fake player's (a test's, another mod's) connection ignores the teleport (EndBattle.place).
        NewWorld.moving(p, () -> { p.teleportTo(world, ground.x, y, ground.z, p.getYRot(), 70); if (p.level() == world) p.absMoveTo(ground.x, y, ground.z, p.getYRot(), 70); });
        if (p.gameMode.getGameModeForPlayer() != mode) p.setGameMode(mode);
        p.fallDistance = 0;
        p.setDeltaMovement(0, -NewWorldGeometry.THROWN, 0);
        p.hurtMarked = true;
    }
}
