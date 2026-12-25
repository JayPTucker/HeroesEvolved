package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.events.WorldEvent;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The new world's nights for admins (the console's "Nights" row; {@code /heroesevolved nights ...}): who is out there, and any of it now. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NightsAdmin {
    public static final String ROW = "nights";
    public static final String[] STARTS = {"The Endborn come for selected's group", "The same, as on the first night", "Tomas comes to warn them", "One watches selected from far off",
            "A monster with an old power near selected", "Give selected a piece of fallen light", "Give selected the button", "The first visit is still to come, or is behind them"};
    private static final String[] WORDS = {"come", "first", "tomas", "watcher", "light", "piece", "button", "again"};
    private static final int AGAIN = 7;
    /** Whether button {@code variant} needs somebody selected. */
    public static boolean about(int variant) { return variant != AGAIN; }

    private NightsAdmin() {}

    public static String status(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null) return "This server has no new world.";
        NightsData d = NightsData.get(server);
        long day = Days.today(world);
        List<String> now = new ArrayList<>();
        Nights.HUNTS.forEach(h -> now.add(h.describe()));
        if (!Nights.WATCHERS.isEmpty()) now.add(Nights.WATCHERS.size() + " watching from far off");
        if (Felt.playing()) now.add("The First feels one of them wake");
        if (Tomas.here()) now.add("Tomas is waiting to be spoken to");
        long lit = GiftedMobs.all().stream().filter(g -> g.gift().origin() == Gift.Origin.FALLEN).count();
        if (lit > 0) now.add(lit + " monster(s) with an old power");
        String first = d.first < 0 ? "The first visit is still to come (" + (Nights.due(world) ? "the next dry night" : "not before the story, or the world, is far enough") + ")." + (d.felt >= 0 ? " The First has felt one of them wake."
                : Sleepers.anyWoke(server) ? " Before it the First feels that a power has woken." : " No new power has woken in anybody yet, which is what brings them.")
                : "They first came on day " + d.first + ", and last on day " + d.lastHunt + ".";
        String tonight = d.first < 0 || d.day != day ? "" : " Tonight: " + switch (d.tonight) {
            case HUNT -> "they come at about " + at(d.hour);
            case WATCHER -> "one watches from far off, from about " + at(d.hour);
            case NOTHING -> "nothing";
        } + (world.isRaining() ? ", but it is raining, so nobody does" : "") + ".";
        return (now.isEmpty() ? "Nobody is out there now. " : String.join("; ", now) + ". ") + first + tonight + " Old powers that have come back in a monster: " + (d.woken.isEmpty() ? "none" : d.woken.size()) + "."
                + (WorldEvent.NIGHTS.on(world) ? "" : " The Endborn's nights are switched off in this world.") + (WorldEvent.FALLEN_LIGHT.on(world) ? "" : " Fallen light is switched off in this world.");
    }
    /** The hour of the day as a clock says it. */
    private static String at(int hour) { int m = (hour + 6_000) % 24_000 * 60 / 1_000; return String.format(java.util.Locale.ROOT, "%d:%02d", m / 60, m % 60); }

    /** Whether anything is out there. */
    public static boolean out() { return !Nights.HUNTS.isEmpty() || !Nights.WATCHERS.isEmpty() || Tomas.here() || Felt.playing(); }

    /** Tomas, if he is waiting to be spoken to. */
    public static net.minecraft.world.entity.@Nullable Entity tomas() { return Tomas.he(); }

    public static String start(MinecraftServer server, @Nullable ServerPlayer p, int variant) {
        ServerLevel world = NewWorld.world(server);
        if (world == null) return status(server);
        if (variant == AGAIN) {
            boolean behind = NightsData.get(server).first < 0;
            Nights.first(server, behind);
            return behind ? "They have been here once: from now on it is about one dry night in three." : "The first visit is still to come, with the First's scene (if a new power has woken) and Tomas before it.";
        }
        if (p == null) return "Select a player.";
        String who = p.getGameProfile().getName();
        if (variant == 5) { give(p, new ItemStack(ModItems.FALLEN_LIGHT.get())); return who + " has a piece of fallen light."; }
        if (variant == 6) { give(p, new ItemStack(ModItems.DRIFT_BUTTON.get())); return who + " has the button."; }
        if (p.level() != world) return who + " isn't in the new world.";
        List<ServerPlayer> group = Nights.groups(world).stream().filter(g -> g.contains(p)).findFirst().orElse(List.of(p));
        String nowhere = "There is nowhere near " + who + " for anybody to stand: try open ground.";
        return switch (variant) {
            case 0, 1 -> Nights.of(p) != null ? "They have come for " + who + " already." : Nights.begin(world, group, variant == 1) ? "It goes quiet round " + who + "." + (Nights.dark(Nights.hour(world)) ? "" : " (They leave by day: make it night.)") : nowhere;
            case 2 -> Tomas.here() ? "He is out there already." : Tomas.begin(world, group) ? "He is waiting for " + who + "." : nowhere;
            case 3 -> Watcher.begin(world, group) ? "One of them is looking at " + who + "'s group." : nowhere + " (None of them watches a town.)";
            default -> { Mob mob = FallenLight.spawn(world, group, null); yield mob == null ? nowhere : mob.getName().getString() + " is at " + mob.blockPosition().toShortString() + "."; }
        };
    }
    /** Everything out there goes, the monsters with old powers too. */
    public static String stop(MinecraftServer server) {
        int n = Nights.stop();
        for (var g : GiftedMobs.all()) if (FallenLight.is(g.mob())) { g.mob().discard(); n++; }
        return n == 0 ? "Nobody is out there." : "They are gone.";
    }
    private static void give(ServerPlayer p, ItemStack stack) { if (!p.getInventory().add(stack)) p.drop(stack, false); }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        Predicate<CommandSourceStack> may = source -> source.hasPermission(2);
        var row = Commands.literal(ROW).then(Commands.literal("status").executes(c -> reply(c.getSource(), status(c.getSource().getServer()))))
                .then(Commands.literal("stop").executes(c -> reply(c.getSource(), AdminEvents.cancel(c.getSource().getServer(), null, ROW))));
        for (int i = 0; i < WORDS.length; i++) {
            int variant = i;
            row.then(about(i) ? Commands.literal(WORDS[i]).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), ROW, variant)))
                    .then(Commands.argument("player", EntityArgument.player()).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "player"), ROW, variant))))
                    : Commands.literal(WORDS[i]).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, ROW, variant))));
        }
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(may).then(row));
    }
    private static int reply(CommandSourceStack source, String text) { source.sendSuccess(() -> Component.literal(text), false); return 1; }
}
