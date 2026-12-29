package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/** The admin console's Shapeshifting row: who has whose parts on, one of everything, Menagerie, everyone they could meet, and their own bodies back. */
public final class ShapeAdmin {
    public static final String[] STARTS = {"Selected: four parts from four creatures, for 20 seconds", "Selected: Menagerie, for 8 seconds", "Selected: has met every creature there is"};
    /** For each place, somebody everyone has heard of. */
    private static final List<EntityType<?>> FOUR = List.of(EntityType.IRON_GOLEM, EntityType.RABBIT, EntityType.TURTLE, EntityType.WOLF);
    private ShapeAdmin() {}
    private static long wearing(MinecraftServer server) { return server.getPlayerList().getPlayers().stream().filter(p -> !Parts.PARTS.all(p).isEmpty()).count(); }
    public static boolean active(MinecraftServer server) { return wearing(server) > 0; }
    public static String status(MinecraftServer server) {
        int n = server.getPlayerList().getPlayers().stream().mapToInt(p -> Parts.PARTS.all(p).size()).sum(); long who = wearing(server);
        return n == 0 ? "Everybody's all their own." : n + (n == 1 ? " part is somebody else's, on " : " parts are somebody else's, on ") + who + (who == 1 ? " player." : " players.");
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.SHAPESHIFTING_ID)) return name + " hasn't got Shapeshifting: give it to them first.";
        return switch (variant) {
            case 0 -> {
                Parts.PARTS.dropAll(target);
                // Lent, so neither their Level nor how much there's room for comes into it.
                for (Slot slot : Slot.ALL) {
                    ShapeshiftForm form = ShapeshiftForm.of(FOUR.get(slot.ordinal()));
                    PartKind kind = PartKind.of(ShapeshiftForms.example(target.serverLevel(), form.type()), slot);
                    if (kind != null) Parts.PARTS.lend(target, form, kind, 400);
                }
                yield name + " has a golem's arm, a rabbit's legs, a turtle's shell and a wolf's head, for 20 seconds.";
            }
            case 1 -> Parts.PARTS.surge(target, true) ? name + ": Menagerie, for 8 seconds. Then they're a chicken." : name + " already has it, or is still a chicken.";
            default -> {
                int n = 0;
                for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE)
                    if (type != EntityType.PLAYER && DefaultAttributes.hasSupplier(type) && !Bestiary.knows(target, type) && Bestiary.meet(target, ShapeshiftForm.of(type))) n++;
                yield name + " has met " + n + " more creatures. What each gives still waits for their Level.";
            }
        };
    }
    public static String reset(MinecraftServer server) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) { n += Parts.PARTS.all(p).size(); Parts.PARTS.dropAll(p); }
        return "Took back " + n + (n == 1 ? " part." : " parts.");
    }
}
