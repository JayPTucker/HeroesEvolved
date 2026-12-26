package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.town.Observatory;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Locale;

/**
 * Turning the flare for admins, under {@code /heroesevolved turning} (the console's "Turning the flare" row runs the same
 * lines): {@code status}; {@code goto}: to Guynorman; {@code plan}: he has read the papers; {@code power}: the nearest mast has its Forge Energy; {@code mast}, {@code masts}:
 * the nearest one, or all that are needed, turned; {@code start}: to Noonday's ring, and the dome goes up; {@code next}:
 * his next phase, his end, the rings full; {@code push}: past him; {@code cast <move>}; {@code stop}; {@code reset}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TurningCommands {
    private TurningCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var cast = Commands.literal("cast");
        for (NoonMoves.Move move : NoonMoves.Move.values()) cast.then(Commands.literal(move.name().toLowerCase(Locale.ROOT))
                .executes(c -> reply(c.getSource(), NoonFight.castNow(move) ? "He starts it now." : "The Director isn't fighting anyone just now.")));
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("turning")
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), status(c.getSource().getServer()))))
                        .then(Commands.literal("goto").executes(c -> reply(c.getSource(), visit(c.getSource().getPlayerOrException()))))
                        .then(Commands.literal("plan").executes(c -> reply(c.getSource(), plan(c.getSource().getServer()))))
                        .then(Commands.literal("power").executes(c -> reply(c.getSource(), power(c.getSource().getPlayerOrException()))))
                        .then(Commands.literal("mast").executes(c -> reply(c.getSource(), mast(c.getSource().getPlayerOrException()))))
                        .then(Commands.literal("masts").executes(c -> reply(c.getSource(), masts(c.getSource().getServer()))))
                        .then(Commands.literal("start").executes(c -> reply(c.getSource(), start(c.getSource().getPlayerOrException(), false))))
                        .then(Commands.literal("push").executes(c -> reply(c.getSource(), start(c.getSource().getPlayerOrException(), true))))
                        .then(Commands.literal("next").executes(c -> reply(c.getSource(), NoonFight.next())))
                        .then(cast)
                        .then(Commands.literal("stop").executes(c -> reply(c.getSource(), stop())))
                        .then(Commands.literal("reset").executes(c -> reply(c.getSource(), reset(c.getSource().getServer()))))));
    }

    private static int reply(CommandSourceStack source, String line) { source.sendSuccess(() -> Component.literal(line), true); return 1; }

    public static String status(MinecraftServer server) {
        TurningData data = TurningData.get(server);
        if (FlareWatch.turned(server)) return "The flare is turned." + (NoonFight.now() == null ? "" : " " + NoonFight.status());
        StringBuilder begun = new StringBuilder();
        data.charge.forEach((foot, share) -> begun.append(". The mast at ").append(foot.toShortString()).append(" is ").append(Math.round(share * 100)).append("% there"));
        return (data.plan ? "Guynorman has his plan. " : "Guynorman hasn't seen the papers. ") + "Masts turned: " + data.masts.size() + " of " + Masts.NEEDED + begun
                + ". The Director: " + (data.beaten > 0 ? "beaten" : "not met") + ". " + NoonFight.status();
    }

    /** Takes {@code p} to Guynorman, or to the nearest observatory, which becomes his once they are there ({@code Neighbour.settle}). */
    public static String visit(ServerPlayer p) {
        ServerLevel world = NewWorld.world(p.server);
        if (world == null) return "There is no new world on this server.";
        TurningData data = TurningData.get(p.server);
        BlockPos near = p.serverLevel() == world ? p.blockPosition() : world.getSharedSpawnPos();
        Observatory.Dome dome = data.home != null ? data.home : Observatory.nearest(world, near);
        if (dome == null) return "No observatory within reach of there.";
        if (data.home == null) { data.hint = dome; data.setDirty(); }
        BlockPos at = dome.cell(13, 1, 9);
        return LandFirst.go(p, world, at, () -> visitNow(p, world, at));
    }
    private static String visitNow(ServerPlayer p, ServerLevel world, BlockPos at) {
        p.teleportTo(world, at.getX() + .5, at.getY(), at.getZ() + .5, 180, 0);
        return "Took " + p.getGameProfile().getName() + " to Guynorman's observatory at " + at.toShortString() + ".";
    }

    /** The readings are found and Guynorman has read them. */
    public static String plan(MinecraftServer server) {
        TurningData data = TurningData.get(server);
        data.plan = true;
        data.setDirty();
        return "Guynorman has his plan: the masts can be turned.";
    }

    /** Fills the nearest mast nobody has turned with Forge Energy: what is left is the players' powers. */
    public static String power(ServerPlayer p) {
        ServerLevel world = NewWorld.world(p.server);
        if (world == null) return "There is no new world on this server.";
        plan(p.server);
        var site = Masts.nearest(world, p.serverLevel() == world ? p.blockPosition() : world.getSharedSpawnPos());
        if (site == null) return "No relay station within reach.";
        BlockPos foot = Masts.foot(site);
        return LandFirst.go(p, world, foot, foot, "The mast at " + foot.toShortString() + " is filled", () -> powerNow(world, foot));
    }
    private static String powerNow(ServerLevel world, BlockPos foot) {
        world.getChunk(foot);
        MastSocket.Entity socket = Masts.socket(world, foot);
        if (socket == null) return "The mast at " + foot.toShortString() + " has no socket.";
        if (socket.powered()) return "The mast at " + foot.toShortString() + " has its Forge Energy already.";
        socket.energy().set(socket.energy().getMaxEnergyStored());
        return "The mast at " + foot.toShortString() + " has its Forge Energy. Any power used at its foot fills its coil.";
    }

    /** Puts {@code who} at the foot of the nearest mast nobody has turned. Null, or why it can't. */
    public static @org.jetbrains.annotations.Nullable String foot(List<ServerPlayer> who) {
        ServerPlayer lead = who.getFirst();
        ServerLevel world = NewWorld.world(lead.server);
        if (world == null) return "There is no new world on this server.";
        var site = Masts.nearest(world, lead.serverLevel() == world ? lead.blockPosition() : world.getSharedSpawnPos());
        if (site == null) return "No relay station within reach.";
        BlockPos foot = Masts.foot(site);
        if (!LandFirst.made(world, List.of(foot), 8)) return LandFirst.MAKING;
        // (Its legs, its cabin and its fence stand round it.)
        List<BlockPos> spots = NewWorld.round(world, foot, 4);
        if (spots.isEmpty()) spots.add(site.cell(12, 1, 8));
        for (int i = 0; i < who.size(); i++) {
            BlockPos to = spots.get(i % spots.size());
            com.jayptucker.heroesevolved.cutscene.Cutscenes.place(who.get(i), world, Vec3.atBottomCenterOf(to), (float) Math.toDegrees(Math.atan2(to.getX() - foot.getX(), foot.getZ() - to.getZ())), 0);
        }
        return null;
    }
    /** Turns the nearest mast nobody has. */
    public static String mast(ServerPlayer p) {
        ServerLevel world = NewWorld.world(p.server);
        if (world == null) return "There is no new world on this server.";
        plan(p.server);
        var site = Masts.nearest(world, p.serverLevel() == world ? p.blockPosition() : world.getSharedSpawnPos());
        if (site == null) return "No relay station within reach.";
        BlockPos foot = Masts.foot(site);
        return LandFirst.go(p, world, foot, foot, "The mast at " + foot.toShortString() + " is turned", () -> {
            Masts.charge(world, foot, Masts.FULL, List.of(p));
            return "Turned the mast at " + foot.toShortString() + ". " + status(p.server);
        });
    }

    /** Turns as many as are needed, wherever they are. */
    public static String masts(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null) return "There is no new world on this server.";
        plan(server);
        TurningData data = TurningData.get(server);
        BlockPos near = world.players().isEmpty() ? world.getSharedSpawnPos() : world.players().getFirst().blockPosition();
        while (data.masts.size() < Masts.NEEDED) {
            var site = Masts.nearest(world, near);
            if (site == null) return "Only " + data.masts.size() + " relay station(s) within reach.";
            data.masts.add(Masts.foot(site));
        }
        data.setDirty();
        Turning.sync(server);
        return "All " + Masts.NEEDED + " masts are turned.";
    }

    /** Takes {@code p} to the ring, by day, and begins, whatever has been done: with him, or from the push. */
    public static String start(ServerPlayer p, boolean push) {
        ServerLevel world = NewWorld.world(p.server);
        if (world == null) return "There is no new world on this server.";
        var site = Turning.noonday(world, p.serverLevel() == world ? p.blockPosition() : world.getSharedSpawnPos());
        if (site == null) return "Noonday isn't within reach of there.";
        boolean turned = FlareWatch.turned(p.server);
        if (push && turned) return "The flare is turned already: reset it first.";
        // Everything of the yard has to be there before anyone fights on it.
        BlockPos yard = BlockPos.containing(NoonGeometry.centre(site));
        return LandFirst.go(p, world, yard.offset(-YARD, 0, -YARD), yard.offset(YARD, 0, YARD), () -> startNow(p, push));
    }
    /** How far round its middle Noonday's yard is made before they are put in it. */
    private static final int YARD = 24;
    /** {@link #start}, on land that is made (or that a preview's one player waits for). */
    public static String startNow(ServerPlayer p, boolean push) {
        ServerLevel world = NewWorld.world(p.server);
        var site = world == null ? null : Turning.noonday(world, p.serverLevel() == world ? p.blockPosition() : world.getSharedSpawnPos());
        if (site == null) return "Noonday isn't within reach of there.";
        boolean turned = FlareWatch.turned(p.server);
        if (!turned) masts(p.server);
        TurningData data = TurningData.get(p.server);
        if (!turned && !push && data.beaten > 0) { data.beaten = 0; data.setDirty(); }
        if (push && data.beaten == 0) { data.beaten = 1; data.setDirty(); }
        long day = world.getDayTime() % 24_000;
        if (day > 9_000) world.setDayTime(world.getDayTime() - day + 24_000 + 4_000);
        Vec3 at = NoonGeometry.centre(site);
        world.getChunkAt(BlockPos.containing(at));
        p.teleportTo(world, at.x, at.y, at.z, p.getYRot(), 0);
        NoonFight.begin(world, site, List.of(p), turned ? NoonFight.Why.AGAIN : NoonFight.Why.TURNING);
        return "The dome is going up at Noonday, " + BlockPos.containing(at).toShortString() + (push ? ", past the Director." : ".");
    }

    public static String stop() {
        if (NoonFight.now() == null) return "Nothing is happening at Noonday.";
        NoonFight.stop();
        return "The dome is down and everything of it is gone.";
    }

    /** Forgets all of it: Guynorman's plan, the masts, the Director. The countdown is its own ({@code FlareWatch}). */
    public static String reset(MinecraftServer server) {
        NoonFight.stop();
        TurningData.get(server).clear();
        Turning.sync(server);
        return "The masts listen again, Guynorman has read nothing, and nobody has met the Director. (The countdown is in \"Relay stations and Noonday\".)";
    }
}
