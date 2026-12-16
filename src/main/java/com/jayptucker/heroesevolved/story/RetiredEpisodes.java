package com.jayptucker.heroesevolved.story;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.expansion.FacilityData;
import com.jayptucker.heroesevolved.expansion.FacilityData.ReturnPoint;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.night.NightThreeData;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The Hourglass Annex, the Avenue at 6:14 and Night Three were retired, and nothing can start them now. What they changed
 * stays in the save: {@link AvenueData#grayNeverSaw()} and {@link NightThreeData#podKept()} still decide which powers
 * Sylar may take, and their books are still valid finds. This class only brings home anyone whose save still puts them
 * inside one of them, by the return ticket saved before they crossed (or to world spawn), on login and respawn. Their two
 * dimensions stay registered so such a save loads there, instead of at the same coordinates in the Overworld.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RetiredEpisodes {
    public static final ResourceKey<Level> ANNEX = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "unwritten_annex"));
    public static final ResourceKey<Level> NIGHT_THREE = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "night_three"));

    private RetiredEpisodes() {}

    /** Whether {@code level} is one of the retired episodes' own dimensions. */
    public static boolean inside(Level level) {
        return level.dimension().equals(ANNEX) || level.dimension().equals(NIGHT_THREE);
    }

    // Before the vision's own login check (TimeIntroService), which would send an avenue runner to spawn.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) recover(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) recover(player);
    }

    /** Spends any ticket the player still holds and, if they are still inside an episode, takes them home by it. */
    public static boolean recover(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return false;
        FacilityData annex = FacilityData.get(server);
        AvenueData avenue = AvenueData.get(server);
        NightThreeData night = NightThreeData.get(server);
        ReturnPoint fromAnnex = annex.visitors.remove(player.getUUID());
        ReturnPoint fromAvenue = avenue.tickets.remove(player.getUUID());
        ReturnPoint fromNight = night.tickets.remove(player.getUUID());
        if (fromAnnex != null) annex.setDirty();
        if (fromAvenue != null) avenue.setDirty();
        if (fromNight != null) night.setDirty();
        // The avenue was played in the vision's city, which other scenes still use: only its own runners are sent home here.
        boolean stranded = inside(player.level()) || fromAvenue != null && TimeIntroService.isCity(player.level());
        if (!stranded) return false;
        player.removeEffect(ModItems.TRANQUILIZED); // Night Three's darts.
        ReturnPoint ticket = fromAnnex != null ? fromAnnex : fromNight != null ? fromNight : fromAvenue;
        returnTo(player, ticket);
        return true;
    }

    /** Back to the present: the saved ticket, or world spawn when it is missing, blocked or itself in the past. */
    public static void returnTo(ServerPlayer p, ReturnPoint point) {
        ServerLevel level = point == null ? p.getServer().overworld()
                : p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, point.dimension()));
        boolean past = level != null && (inside(level) || TimeIntroService.isCity(level));
        if (level == null || past) { level = p.getServer().overworld(); point = null; }
        Vec3 dest = point == null ? Vec3.atBottomCenterOf(level.getSharedSpawnPos()) : new Vec3(point.x(), point.y(), point.z());
        if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(dest))) dest = Vec3.atBottomCenterOf(level.getSharedSpawnPos());
        level.getChunk(BlockPos.containing(dest));
        var bounds = p.getBoundingBox().move(dest.subtract(p.position()));
        if (!level.getWorldBorder().isWithinBounds(bounds) || !level.noCollision(p, bounds)) dest = Vec3.atBottomCenterOf(level.getSharedSpawnPos());
        p.teleportTo(level, dest.x, dest.y, dest.z, point == null ? 0 : point.yaw(), point == null ? 0 : point.pitch());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
    }
}
