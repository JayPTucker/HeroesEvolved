package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The first town for admins (the console's "First town" row; {@code /heroesevolved firsttown ...}): where it is and who has
 * been there, going to it and to the barn, the rooms under the lab shown or hidden, and the lab's kitchen wall broken,
 * patched or whole.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FirstTownAdmin {
    public static final String ROW = "firsttown";
    public static final String[] STARTS = {"Go to the town", "Go to the barn", "Open what is under the lab", "Hide it again",
            "Break the kitchen wall", "Patch the kitchen wall", "Make the kitchen wall whole", "Selected hasn't been there yet", "Unlock the general store", "Lock the general store"};
    private static final String[] WORDS = {"go", "barn", "open", "hide", "break", "patch", "mend", "forget", "unlock", "lock"};

    private FirstTownAdmin() {}

    public static String status(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null) return "This server has no new world.";
        TownPlan plan = FirstTown.plan(world);
        if (plan == null) return FirstTown.wanted(world) ? "Not chosen yet: it is while the first players are on their way."
                : "This world has none: somebody had landed, or Guynorman had a home, before there was one.";
        FirstTown.Data d = FirstTown.Data.of(world);
        return "Its bell is at " + FirstTown.bell(world).toShortString() + "; " + d.arrived.size() + " player(s) have been there. Under the lab: " + (d.found ? "open" : "hidden and sealed") + ". General store: " + (d.shopOpen ? "open" : "locked") + ". Barn: "
                + (d.barn == null ? "no fit place for one" : "at " + d.barn.door().toShortString() + (d.barnUp ? "" : ", not up yet (it is once players are in the new world)")) + ".";
    }
    public static boolean chosen(MinecraftServer server) { ServerLevel world = NewWorld.world(server); return world != null && FirstTown.plan(world) != null; }

    /** Button {@code variant} of {@link #STARTS}, for {@code p} where it is about somebody. */
    public static String start(MinecraftServer server, @Nullable ServerPlayer p, int variant) {
        ServerLevel world = NewWorld.world(server);
        if (world == null || FirstTown.plan(world) == null) return status(server);
        if (p == null && (variant < 2 || variant == 7)) return "Select an online player.";
        return switch (variant) {
            case 0 -> go(p, world, FirstTown.bell(world).offset(3, 0, 3), "in the first town");
            case 1 -> {
                List<BlockPos> door = FirstTown.marked(world, "barn_arrive");
                yield door.isEmpty() ? "There is no barn in this world." : go(p, world, door.getFirst(), "at the barn");
            }
            case 2, 3 -> {
                boolean open = variant == 2;
                FirstTown.found(world, open);
                yield open ? "The rooms under the lab can be seen, dug into and walked into now. (Hide it again seals them.)" : "The rooms under the lab are hidden and sealed again.";
            }
            case 4, 5, 6 -> LabWall.set(world, variant == 4 ? LabWall.State.HOLE : variant == 5 ? LabWall.State.PATCHED : LabWall.State.WHOLE)
                    ? "The kitchen wall is " + (variant == 4 ? "broken open." : variant == 5 ? "patched, with the sheet over it." : "whole.") : "Nobody is near the lab, so it isn't loaded: go there first.";
            case 8, 9 -> {
                FirstTown.openShop(world, variant == 8);
                yield variant == 8 ? "The general store's doors open now. (Nobody is behind the counter until the story puts somebody there.)" : "The general store is locked.";
            }
            default -> {
                FirstTown.Data d = FirstTown.Data.of(world);
                boolean had = d.arrived.remove(p.getUUID());
                d.setDirty();
                TownAhead.tell(p);
                yield p.getGameProfile().getName() + (had ? " hasn't been to the town now: the tracker leads there again (until they stand in it)." : " hadn't been there anyway.");
            }
        };
    }

    private static String go(ServerPlayer p, ServerLevel world, BlockPos to, String where) { return LandFirst.go(p, world, to, () -> goNow(p, world, to, where)); }
    private static String goNow(ServerPlayer p, ServerLevel world, BlockPos to, String where) {
        Vec3 at = NewWorld.ground(world, to);
        NewWorld.moving(p, () -> { p.teleportTo(world, at.x, at.y, at.z, p.getYRot(), 0); if (p.level() == world) p.absMoveTo(at.x, at.y, at.z); });
        return p.getGameProfile().getName() + " is " + where + ".";
    }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> town = Commands.literal(ROW).then(Commands.literal("status").executes(c -> reply(c.getSource(), status(c.getSource().getServer()))));
        for (int i = 0; i < WORDS.length; i++) {
            int variant = i;
            boolean who = i < 2 || i == 7;
            var word = Commands.literal(WORDS[i]).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), who ? c.getSource().getPlayerOrException() : null, ROW, variant)));
            if (who) word.then(Commands.argument("target", EntityArgument.player()).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "target"), ROW, variant))));
            town.then(word);
        }
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2)).then(town));
    }
    private static int reply(CommandSourceStack source, String text) { source.sendSuccess(() -> Component.literal(text), false); return 1; }
}
