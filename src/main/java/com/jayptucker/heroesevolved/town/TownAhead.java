package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildFalls;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * The way to the first town ({@link FirstTown}) for everyone who hasn't been there: each player's game is told where it is
 * (the clouds they fall through, the tracker's distance, the lamp on the dome: {@code client/town/FirstTownClient}), and
 * they have arrived once they stand in it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TownAhead {
    /** Blocks round a lot or a street that are the town already. */
    private static final int EDGE = 6;

    private TownAhead() {}

    /** Tells {@code p}'s game what it needs to know. */
    public static void tell(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        ServerLevel world = server == null ? null : NewWorld.world(server);
        PacketDistributor.sendToPlayer(p, world == null ? TownAheadPayload.NOWHERE : of(world, p));
    }
    public static void tellAll(MinecraftServer server) { server.getPlayerList().getPlayers().forEach(TownAhead::tell); }

    static TownAheadPayload of(ServerLevel world, ServerPlayer p) {
        TownAheadPayload.Place town = place(world);
        return town == null ? TownAheadPayload.NOWHERE : new TownAheadPayload(Optional.of(town), FirstTown.arrived(world, p.getUUID()));
    }

    /** The first town as every player's game knows it, or null in a world without one. */
    public static TownAheadPayload.@Nullable Place place(ServerLevel world) {
        TownPlan plan = FirstTown.plan(world);
        Observatory.Dome dome = plan == null ? null : Observatory.in(plan);
        if (dome == null) return null;
        int[] lamp = LabGeometry.LAMP, table = LabGeometry.TABLE;
        return new TownAheadPayload.Place(FirstTown.bell(world), dome.cell(lamp[0], lamp[1], lamp[2]), dome.cell(table[0], table[1], table[2]), !FirstTown.found(world), com.jayptucker.heroesevolved.reborn.Aftermath.dark(world.getServer()),
                TownGround.lamps(plan).stream().limit(TownAheadPayload.Place.MOST_LIGHTS).toList());
    }

    /** What {@code p} remembers of the town as they get up at {@code from}, with the way to it, or null: there is none, or they know it already. */
    public static @Nullable Component remembered(ServerPlayer p, ServerLevel world, Vec3 from) {
        BlockPos bell = FirstTown.bell(world);
        return bell == null || FirstTown.arrived(world, p.getUUID()) ? null
                : Component.translatable("newworld.heroesevolved.town", BuildFalls.way(from, Vec3.atCenterOf(bell)));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) return;
        ServerLevel world = NewWorld.world(event.getServer());
        if (world != null) arrivals(world);
    }

    /** Whoever stands in the town for the first time has reached it. */
    static void arrivals(ServerLevel world) {
        TownPlan plan = FirstTown.plan(world);
        if (plan == null) return;
        for (ServerPlayer p : world.players()) {
            if (p.isSpectator() || FirstTown.arrived(world, p.getUUID()) || com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(p)
                    || com.jayptucker.heroesevolved.newworld.Landfall.falling(p) || !FirstTown.in(plan, p.blockPosition(), EDGE)) continue;
            FirstTown.arrive(world, p.getUUID());
            tell(p);
            com.jayptucker.heroesevolved.reborn.Reborn.caughtUp(p);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) tell(p); }
}
