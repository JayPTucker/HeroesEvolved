package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.reborn.QuestWalls;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Force fields for admins (the console's "Force fields" row; {@code /heroesevolved fields ...}): what stands where, and any of it up or down now. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FieldsAdmin {
    public static final String ROW = "fields";
    public static final String[] STARTS = {"Give selected a generator and its coils", "Give selected a full one, level 5", "Bring down the wall nearest selected", "Bring down every player's wall", "Every broken wall can stand again",
            "The ship's wall: torn, or whole again", "Noonday's wall: torn, or whole again"};
    private static final String[] WORDS = {"give", "full", "down", "alldown", "mend", "ship", "noonday"};
    /** How far off "nearest" looks. */
    private static final double NEAR = 160;

    private FieldsAdmin() {}

    /** Whether button {@code variant} needs somebody selected. */
    private static boolean about(int variant) { return variant < 3; }

    public static String status(MinecraftServer server) {
        List<ForceFieldGeneratorBlockEntity> all = GeneratorField.generators();
        List<String> said = new ArrayList<>();
        for (ForceFieldGeneratorBlockEntity g : all.stream().limit(5).toList()) {
            String burnt = g.field() == null ? null : g.field().burning();
            said.add((g.ownerName().isEmpty() ? "Nobody" : g.ownerName()) + "'s at " + g.getBlockPos().toShortString() + ": level " + g.fieldLevel() + ", " + FieldGeometry.radius(g.reach()) + " blocks, "
                    + (g.down() > 0 ? "broken for " + g.down() / 20 + " s more" : g.doing().name().toLowerCase(java.util.Locale.ROOT) + (burnt == null ? "" : ", " + burnt)));
        }
        return (all.isEmpty() ? "No generator is in a loaded chunk." : all.size() + " generator(s) in loaded chunks. " + String.join("; ", said) + (all.size() > said.size() ? "; and others" : "") + ".")
                + " The ship's wall: " + QuestWalls.SHIP.describe(server) + ". Noonday's wall: " + QuestWalls.NOONDAY.describe(server) + ".";
    }
    /** Whether any wall stands. */
    public static boolean any() { return Fields.all().stream().anyMatch(ForceField::standing); }

    public static String start(MinecraftServer server, @Nullable ServerPlayer p, int variant) {
        if (p == null && about(variant)) return "Select an online player.";
        String who = p == null ? "" : p.getGameProfile().getName();
        return switch (variant) {
            case 0 -> {
                int coils = 0;
                for (int n = 2; n <= FieldGeometry.LEVELS; n++) coils += FieldGeometry.coils(n);
                give(p, new ItemStack(ModItems.FORCE_FIELD_GENERATOR.get()));
                give(p, new ItemStack(ModItems.FIELD_COIL.get(), coils));
                yield who + " has a Force Field Generator and the " + coils + " Field Coils it can take. (It is empty: it needs RF.)";
            }
            case 1 -> {
                ItemStack full = new ItemStack(ModItems.FORCE_FIELD_GENERATOR.get());
                full.set(ModItems.FIELD_LEVEL.get(), FieldGeometry.LEVELS);
                full.set(ModItems.STORED_ENERGY.get(), FieldGeometry.battery(FieldGeometry.LEVELS));
                give(p, full);
                yield who + " has a full generator, level " + FieldGeometry.LEVELS + ".";
            }
            case 2 -> {
                GeneratorField near = GeneratorField.generators().stream().map(ForceFieldGeneratorBlockEntity::field).filter(f -> f != null && f.standing() && f.level() == p.level() && Math.abs(f.shape().off(p.position())) < NEAR)
                        .min(Comparator.comparingDouble(f -> Math.abs(f.shape().off(p.position())))).orElse(null);
                if (near == null) yield "No player's wall stands within " + (int) NEAR + " blocks of " + who + ".";
                down(near, p);
                yield "The wall round " + near.at().toShortString() + " is down for " + FieldGeometry.downMinutes(near.generator().fieldLevel()) + " minutes, as if the beam had broken it.";
            }
            case 3 -> {
                int n = 0;
                for (ForceFieldGeneratorBlockEntity g : GeneratorField.generators()) if (g.field() != null && g.field().standing()) { down(g.field(), null); n++; }
                yield n + " wall(s) brought down. Each stands again by itself, as after the beam.";
            }
            case 4 -> {
                int n = 0;
                for (ForceFieldGeneratorBlockEntity g : GeneratorField.generators()) if (g.down() > 0) { g.mended(); n++; }
                yield n + " broken wall(s) can stand again now.";
            }
            case 5, 6 -> {
                QuestWalls.Wall wall = variant == 5 ? QuestWalls.SHIP : QuestWalls.NOONDAY;
                boolean torn = !wall.torn(server);
                wall.torn(server, torn);
                StoryField f = StoryField.of(wall);
                if (torn && f != null) f.tear(f.shape().crown());
                yield (variant == 5 ? "The ship's wall: " : "Noonday's wall: ") + wall.describe(server) + "." + (torn == wall.torn(server) ? "" : " (Chapter One is past it: go back to before it to have it whole.)");
            }
            default -> "Nothing to do.";
        };
    }
    private static void down(GeneratorField f, @Nullable ServerPlayer near) {
        f.tear(near == null ? f.shape().crown() : f.shape().surface(near.getEyePosition(), 0));
        f.generator().broken();
    }
    private static void give(ServerPlayer p, ItemStack stack) { if (!p.getInventory().add(stack)) p.drop(stack, false); }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var row = Commands.literal(ROW).then(Commands.literal("status").executes(c -> reply(c.getSource(), status(c.getSource().getServer()))));
        for (int i = 0; i < WORDS.length; i++) {
            int variant = i;
            row.then(about(i) ? Commands.literal(WORDS[i]).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), ROW, variant)))
                    .then(Commands.argument("player", EntityArgument.player()).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "player"), ROW, variant))))
                    : Commands.literal(WORDS[i]).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, ROW, variant))));
        }
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2)).then(row));
    }
    private static int reply(CommandSourceStack source, String text) { source.sendSuccess(() -> Component.literal(text), false); return 1; }
}
