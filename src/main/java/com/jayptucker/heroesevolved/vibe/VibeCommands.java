package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Vibe's admin controls for The Way Back (the Commands tab finds them under {@code /heroesevolved}):
 * {@code vibe wayback status [targets]} reports each player's last death and what the way back would do from where
 * they stand (the exit it would find, or why it can't); {@code vibe wayback death <pos> [targets]} sets their last
 * death to a spot in the source's world, to test from; {@code vibe wayback forget [targets]} clears it (as if they had
 * never died); {@code vibe wayback open [targets]} picks Where You Fell on their wheel and holds Breach for them, paid
 * and cooled down as their own hold would be. For visions: {@code vibe vision trigger [targets]} gives each the vision
 * they would have now (skipping the wait and the chance), and {@code vibe vision status [targets]} says what their last
 * one left: where a held Breach would come out, for how long, and whether there's room round them to open one. For
 * traces: {@code vibe history status [pos]} lists what players did to the blocks round a spot (as a read there shows
 * it), {@code vibe history clear [pos]} makes that chunk forget, and {@code vibe owner [targets]} says whose each held
 * thing was first.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class VibeCommands {
    private VibeCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("vibe").then(Commands.literal("wayback")
                        .then(Commands.literal("status")
                                .executes(c -> status(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> status(c.getSource(), EntityArgument.getPlayers(c, "targets")))))
                        .then(Commands.literal("death").then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> death(c.getSource(), List.of(c.getSource().getPlayerOrException()),
                                        BlockPosArgument.getBlockPos(c, "pos")))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> death(c.getSource(), EntityArgument.getPlayers(c, "targets"),
                                                BlockPosArgument.getBlockPos(c, "pos"))))))
                        .then(Commands.literal("forget")
                                .executes(c -> forget(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> forget(c.getSource(), EntityArgument.getPlayers(c, "targets")))))
                        .then(Commands.literal("open")
                                .executes(c -> open(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> open(c.getSource(), EntityArgument.getPlayers(c, "targets"))))))
                        .then(Commands.literal("vision")
                                .then(Commands.literal("status")
                                        .executes(c -> visionStatus(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .executes(c -> visionStatus(c.getSource(), EntityArgument.getPlayers(c, "targets")))))
                                .then(Commands.literal("trigger")
                                        .executes(c -> visionTrigger(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .executes(c -> visionTrigger(c.getSource(), EntityArgument.getPlayers(c, "targets"))))))
                        .then(Commands.literal("history")
                                .then(Commands.literal("status")
                                        .executes(c -> history(c.getSource(), BlockPos.containing(c.getSource().getPosition())))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(c -> history(c.getSource(), BlockPosArgument.getBlockPos(c, "pos")))))
                                .then(Commands.literal("clear")
                                        .executes(c -> clearHistory(c.getSource(), BlockPos.containing(c.getSource().getPosition())))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(c -> clearHistory(c.getSource(), BlockPosArgument.getBlockPos(c, "pos"))))))
                        .then(Commands.literal("owner")
                                .executes(c -> owner(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> owner(c.getSource(), EntityArgument.getPlayers(c, "targets")))))));
    }

    /** What players did to the blocks round {@code pos}, as a read there would show it (everyone's, the reader's too). */
    private static int history(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(pos);
        List<BlockMemory.Change> changes = BlockMemory.near(level, net.minecraft.world.phys.Vec3.atCenterOf(pos),
                BlockMemory.TOUCH_RADIUS, null);
        int kept = BlockMemory.count(level, chunk);
        source.sendSuccess(() -> Component.literal("Chunk " + chunk + " remembers " + kept + " of " + BlockMemory.CAP
                + " changes (kept " + BlockMemory.KEEP / 24000 + " days). Near " + pos.toShortString() + ": " + changes.size() + "."), false);
        long now = level.getGameTime();
        for (BlockMemory.Change change : changes.subList(0, Math.min(10, changes.size()))) {
            Component line = Component.literal("  " + change.box().getCenter().toString().replace("(", "").replace(")", "") + ": ")
                    .append(BlockMemory.line(change, now));
            source.sendSuccess(() -> line, false);
        }
        return changes.size();
    }

    private static int clearHistory(CommandSourceStack source, BlockPos pos) {
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(pos);
        int had = BlockMemory.count(source.getLevel(), chunk);
        BlockMemory.clear(source.getLevel(), chunk);
        source.sendSuccess(() -> Component.literal("Chunk " + chunk + " forgot " + had + " block changes."), true);
        return had;
    }

    /** Whose each player's held things were first (what Shift + Read the Vibe would follow). */
    private static int owner(CommandSourceStack source, Collection<ServerPlayer> targets) {
        for (ServerPlayer player : targets)
            for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
                net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
                if (stack.isEmpty()) continue;
                Belongings.Owner owner = Belongings.owner(stack);
                String said = owner != null ? "first belonged to " + owner.name()
                        : Belongings.personal(stack) ? "belongs to nobody yet" : "stacks, so it keeps no owner";
                Component line = Component.literal(name(player) + "'s ").append(stack.getHoverName()).append(" " + said + ".");
                source.sendSuccess(() -> line, false);
            }
        return targets.size();
    }

    /** What each player's last vision left: where a held Breach would open, for how long, and if there's room to. */
    private static int visionStatus(CommandSourceStack source, Collection<ServerPlayer> targets) {
        for (ServerPlayer player : targets) {
            Component line = Component.literal(name(player) + ": ").append(VibeVisions.status(player));
            source.sendSuccess(() -> line, false);
        }
        return targets.size();
    }

    /** Each player has the vision they would have now, skipping the wait and the chance (only if there is one to have). */
    private static int visionTrigger(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int had = 0;
        for (ServerPlayer player : targets) {
            if (VibeVisions.trigger(player)) had++;
            else source.sendFailure(Component.literal(name(player) + " has no vision to have now (a native viber, with an ally "
                    + VibeVisions.ALLY_NEAREST + "+ blocks off below three hearts, or a village in trouble or about to be)."));
        }
        int done = had;
        if (done > 0) source.sendSuccess(() -> Component.literal("A vision takes " + done + " player" + (done == 1 ? "." : "s.")), true);
        return had;
    }

    private static String name(ServerPlayer player) { return player.getGameProfile().getName(); }

    private static int status(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int shown = 0;
        for (ServerPlayer player : targets) {
            VibeFrequencies.Frequency death = WayBack.frequency(player);
            String where = death == null ? "no death recorded"
                    : "died at " + BlockPos.containing(death.feet()).toShortString() + " in " + death.dimension();
            String refused = WayBack.refusal(player);
            // Refusals go as the player's own lang keys, so the admin reads exactly what the player is told.
            Component verdict;
            if (refused != null) {
                verdict = Component.translatable("vibe.heroesevolved." + refused);
            } else {
                ServerLevel world = WayBack.world(player, death);
                if (!BreachGround.loaded(world, death.feet())) {
                    verdict = Component.literal("That place isn't loaded; a hold would load it first.");
                } else {
                    VibeBreaches.Mouth exit = WayBack.exit(player, world, death);
                    verdict = exit == null ? Component.translatable("vibe.heroesevolved.way_back.no_ground")
                            : WayBack.protectedAt(player, exit) ? Component.translatable("vibe.heroesevolved.way_back.protected")
                            : Component.literal("It would open at " + BlockPos.containing(exit.feet()).toShortString()
                                    + String.format(", %.1f blocks from the death spot.", exit.feet().distanceTo(death.feet())));
                }
            }
            String level = WayBack.unlocked(player) ? "unlocked" : "locked until Power Level " + WayBack.LEVEL;
            Component line = Component.literal(name(player) + " (" + level + "): " + where + ". ").append(verdict);
            source.sendSuccess(() -> line, false);
            shown++;
        }
        return shown;
    }

    private static int death(CommandSourceStack source, Collection<ServerPlayer> targets, BlockPos pos) {
        GlobalPos at = GlobalPos.of(source.getLevel().dimension(), pos);
        for (ServerPlayer player : targets) player.setLastDeathLocation(Optional.of(at));
        int count = targets.size();
        source.sendSuccess(() -> Component.literal("Last death set to " + pos.toShortString() + " in "
                + at.dimension().location() + " for " + count + " player" + (count == 1 ? "." : "s.")), true);
        return count;
    }

    private static int forget(CommandSourceStack source, Collection<ServerPlayer> targets) {
        for (ServerPlayer player : targets) player.setLastDeathLocation(Optional.empty());
        int count = targets.size();
        source.sendSuccess(() -> Component.literal("Last death cleared for " + count + " player" + (count == 1 ? "." : "s.")), true);
        return count;
    }

    private static int open(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int opened = 0;
        for (ServerPlayer player : targets) {
            if (!WayBack.unlocked(player)) {
                source.sendFailure(Component.literal(name(player) + " has no Way Back (a native viber from Power Level "
                        + WayBack.LEVEL + ")."));
                continue;
            }
            if (VibeBreaches.pickAndHold(player, VibeFrequencies.DEATH)) opened++;
            else source.sendFailure(Component.literal(name(player) + ": the way back didn't open (they were told why)."));
        }
        int done = opened;
        if (done > 0) source.sendSuccess(() -> Component.literal("The way back is opening for " + done
                + " player" + (done == 1 ? "." : "s.") + " Their Breach key closes it."), true);
        return opened;
    }
}
