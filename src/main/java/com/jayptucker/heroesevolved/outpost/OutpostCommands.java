package com.jayptucker.heroesevolved.outpost;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.flare.SunStrike;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The Bureau of Meridian Survey for admins, under {@code /heroesevolved meridian} (the console's "Relay stations and
 * Noonday" row runs the same lines): {@code status}; {@code goto relay|noonday}: to the nearest one of the world you are
 * in; {@code countdown status|found [player]|in <hours>|clear}; {@code standdown}: the guards forget everyone.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OutpostCommands {
    private OutpostCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("meridian")
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), FlareWatch.status(c.getSource().getServer()))))
                        .then(Commands.literal("standdown").executes(c -> reply(c.getSource(), standDown(c.getSource().getServer()))))
                        .then(Commands.literal("sun")
                                .then(Commands.literal("strike").executes(c -> reply(c.getSource(), SunStrike.now(c.getSource().getServer()))))
                                .then(Commands.literal("whole").executes(c -> reply(c.getSource(), SunStrike.undo(c.getSource().getServer())))))
                        .then(Commands.literal("goto")
                                .then(Commands.literal("relay").executes(c -> reply(c.getSource(), go(c.getSource().getPlayerOrException(), OutpostStructure.RELAY))))
                                .then(Commands.literal("noonday").executes(c -> reply(c.getSource(), go(c.getSource().getPlayerOrException(), OutpostStructure.NOONDAY)))))
                        .then(Commands.literal("countdown")
                                .then(Commands.literal("status").executes(c -> reply(c.getSource(), FlareWatch.status(c.getSource().getServer()))))
                                .then(Commands.literal("found").executes(c -> reply(c.getSource(), found(c.getSource().getPlayerOrException())))
                                        .then(Commands.argument("player", EntityArgument.player()).executes(c -> reply(c.getSource(), found(EntityArgument.getPlayer(c, "player"))))))
                                .then(Commands.literal("in").then(Commands.argument("hours", DoubleArgumentType.doubleArg(0, 24 * 365)).executes(c ->
                                        reply(c.getSource(), FlareWatch.hitsIn(c.getSource().getServer(), Math.round(DoubleArgumentType.getDouble(c, "hours") * 3_600_000L))))))
                                .then(Commands.literal("clear").executes(c -> reply(c.getSource(), FlareWatch.clear(c.getSource().getServer())))))));
    }

    /** {@code p} finds the readings, wherever they are. */
    public static String found(ServerPlayer p) {
        FlareWatch.found(p);
        return p.getGameProfile().getName() + " and their team know. " + FlareWatch.status(p.getServer());
    }

    public static String standDown(net.minecraft.server.MinecraftServer server) {
        return "The guards forget " + Meridian.standDown(server) + " player(s); every gun is holstered.";
    }

    /** Takes {@code p} to the nearest {@code which} of the world they are in, a little way outside it. */
    public static String go(ServerPlayer p, ResourceKey<Structure> which) {
        BlockPos at = OutpostStructure.nearest(p.serverLevel(), which, p.blockPosition());
        if (at == null) return "None within reach of here. Only the new world has them (New world, Visit goes there with nothing taken).";
        ServerLevel level = p.serverLevel();
        BlockPos to = new BlockPos(at.getX() + 48, 0, at.getZ() + 48);
        return LandFirst.go(p, level, to, () -> goNow(p, level, which, at, to));
    }
    private static String goNow(ServerPlayer p, ServerLevel level, ResourceKey<Structure> which, BlockPos at, BlockPos to) {
        int x = to.getX(), z = to.getZ();
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        p.teleportTo(level, x + .5, y, z + .5, 135, 0);
        return p.getGameProfile().getName() + " is near the " + (which == OutpostStructure.NOONDAY ? "Noonday" : "relay station") + " round " + at.getX() + ", " + at.getZ() + ", to their north-west.";
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
